package com.diacletia.tinkerfighter.content.modifier;

import com.diacletia.tinkerfighter.registry.TFModifiers;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Container;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import slimeknights.mantle.client.TooltipKey;
import slimeknights.mantle.inventory.BaseContainerMenu;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.recipe.material.MaterialRecipe;
import slimeknights.tconstruct.library.recipe.modifiers.adding.IModifierRecipe;
import slimeknights.tconstruct.library.recipe.tinkerstation.IMutableTinkerStationContainer;
import slimeknights.tconstruct.library.recipe.tinkerstation.ITinkerStationContainer;
import slimeknights.tconstruct.library.recipe.tinkerstation.ITinkerStationRecipe;
import slimeknights.tconstruct.library.tools.helper.ModifierUtil;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;
import slimeknights.tconstruct.library.tools.nbt.LazyToolStack;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;
import slimeknights.tconstruct.tables.block.entity.inventory.TinkerStationContainerWrapper;
import slimeknights.tconstruct.tables.block.entity.table.TinkerStationBlockEntity;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

/**
 * 钎料（黄铜）：在工匠站 / 工匠砧上给这件工具加强化时，每级返还 10% 的强化材料，最多 50%。
 * 同一种物品先合计这次用掉的数量，再按比例向下取整。
 * <p>
 * 返还的材料留在工匠台上：先叠进装着同种物品的输入格，再放回原来装它、现在空了的输入格；
 * 还放不下的进背包，背包满了掉在地上。
 * <p>
 * 匠魂在 ItemCraftedEvent 之后才扣材料（recipe.updateInputs），之后没有事件：
 * 在事件里用当前配方对输入格的副本跑一遍 updateInputs，算出这次实际用掉多少，服务端这一刻结束时再放回去。
 * 修理、换部件等不是强化配方的操作不返还。
 */
public class SolderModifier extends TFModifier
{
    public static final int PERCENT_PER_LEVEL = 10;
    public static final int MAX_PERCENT = 50;

    /** 这一刻要返还的材料 */
    private static final List<Refund> PENDING = new ArrayList<>();

    /** @param slots 这种物品原来所在的输入格（0 起） */
    private record Refund(Player player, TinkerStationBlockEntity station, ItemStack stack, List<Integer> slots) {}

    public static int percent(int level)
    {
        return Math.max(0, Math.min(MAX_PERCENT, PERCENT_PER_LEVEL * level));
    }

    @Override
    public void addTooltip(IToolStackView tool, ModifierEntry modifier, @Nullable Player player, List<Component> tooltip, TooltipKey key, TooltipFlag flag)
    {
        tooltip.add(modifier.getModifier().applyStyle(Component.translatable("modifier.tinkerfighter.solder.stat", percent(modifier.getLevel()))));
    }

    /** 工匠站 / 工匠砧取出成品（ItemCraftedEvent，匠魂扣材料之前） */
    public static void onCrafted(Player player, ItemStack result, Container inventory)
    {
        if (player.level().isClientSide || !(inventory instanceof TinkerStationContainerWrapper wrapper)
                || !(player.containerMenu instanceof BaseContainerMenu<?> menu) || !(menu.getTile() instanceof TinkerStationBlockEntity station))
        {
            return;
        }
        int percent = percent(ModifierUtil.getModifierLevel(result, TFModifiers.SOLDER.getId()));
        ITinkerStationRecipe recipe = station.getLastRecipe();
        if (percent <= 0 || !(recipe instanceof IModifierRecipe))
        {
            return;
        }
        for (Consumed consumed : consumed(recipe, wrapper, result))
        {
            int count = consumed.count() * percent / 100;
            if (count > 0)
            {
                PENDING.add(new Refund(player, station, consumed.stack().copyWithCount(count), consumed.slots()));
            }
        }
    }

    /** 服务端每刻结束：把这一刻记下的材料放回去 */
    public static void onServerTickEnd()
    {
        if (PENDING.isEmpty())
        {
            return;
        }
        List<Refund> refunds = new ArrayList<>(PENDING);
        PENDING.clear();
        for (Refund refund : refunds)
        {
            ItemStack left = refund.stack().copy();
            TinkerStationBlockEntity station = refund.station();
            boolean stationValid = !station.isRemoved() && station.getLevel() != null;
            if (stationValid)
            {
                left = returnToStation(station, left, refund.slots());
            }
            if (left.isEmpty())
            {
                continue;
            }
            Player player = refund.player();
            if (player.isAlive() && !player.isRemoved())
            {
                // 背包满了会掉在玩家脚下
                player.getInventory().placeItemBackInInventory(left);
            }
            else if (stationValid)
            {
                BlockPos pos = station.getBlockPos();
                Containers.dropItemStack(station.getLevel(), pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5, left);
            }
        }
    }

    /** 放回工匠台的输入格，返回放不下的部分 */
    public static ItemStack returnToStation(TinkerStationBlockEntity station, ItemStack stack, List<Integer> originalSlots)
    {
        int limit = Math.min(stack.getMaxStackSize(), station.getMaxStackSize());
        // 先叠进装着同种物品的格子
        for (int i = 0; i < station.getInputCount() && !stack.isEmpty(); i++)
        {
            ItemStack current = station.getItem(i + 1);
            if (!current.isEmpty() && ItemStack.isSameItemSameTags(current, stack) && current.getCount() < limit)
            {
                int moved = Math.min(stack.getCount(), limit - current.getCount());
                station.setItem(i + 1, current.copyWithCount(current.getCount() + moved));
                stack.shrink(moved);
            }
        }
        // 再放回原来装它、现在空了的格子
        for (int i : originalSlots)
        {
            if (stack.isEmpty())
            {
                break;
            }
            if (i < station.getInputCount() && station.getItem(i + 1).isEmpty())
            {
                int moved = Math.min(stack.getCount(), limit);
                station.setItem(i + 1, stack.copyWithCount(moved));
                stack.shrink(moved);
            }
        }
        return stack;
    }

    /** 这次合成用掉的一种物品：合计数量和它原来所在的输入格 */
    public record Consumed(ItemStack stack, int count, List<Integer> slots) {}

    /** 用配方对输入格的副本跑一遍扣材料，按物品合计用掉的数量 */
    public static List<Consumed> consumed(ITinkerStationRecipe recipe, ITinkerStationContainer inventory, ItemStack result)
    {
        Simulated simulated = new Simulated(inventory);
        recipe.updateInputs(LazyToolStack.from(result), simulated, true);
        List<Consumed> consumed = new ArrayList<>();
        for (int i = 0; i < simulated.inputs.length; i++)
        {
            ItemStack before = inventory.getInput(i);
            if (before.isEmpty())
            {
                continue;
            }
            ItemStack after = simulated.inputs[i];
            int used = ItemStack.isSameItemSameTags(before, after) ? before.getCount() - after.getCount() : before.getCount();
            if (used <= 0)
            {
                continue;
            }
            int index = -1;
            for (int j = 0; j < consumed.size(); j++)
            {
                if (ItemStack.isSameItemSameTags(consumed.get(j).stack(), before))
                {
                    index = j;
                    break;
                }
            }
            if (index < 0)
            {
                List<Integer> slots = new ArrayList<>();
                slots.add(i);
                consumed.add(new Consumed(before.copyWithCount(1), used, slots));
            }
            else
            {
                Consumed old = consumed.get(index);
                old.slots().add(i);
                consumed.set(index, new Consumed(old.stack(), old.count() + used, old.slots()));
            }
        }
        return consumed;
    }

    /** 输入格的副本：扣材料只改副本，交还的容器物品（空桶等）直接丢弃 */
    private static final class Simulated implements IMutableTinkerStationContainer
    {
        private final ITinkerStationContainer original;
        private final ItemStack tool;
        private final ItemStack[] inputs;

        private Simulated(ITinkerStationContainer original)
        {
            this.original = original;
            this.tool = original.getTinkerableStack().copy();
            this.inputs = new ItemStack[original.getInputCount()];
            for (int i = 0; i < inputs.length; i++)
            {
                inputs[i] = original.getInput(i).copy();
            }
        }

        @Override
        public ItemStack getTinkerableStack()
        {
            return tool;
        }

        @Override
        public ToolStack getTinkerable()
        {
            return ToolStack.from(tool);
        }

        @Override
        public ItemStack getInput(int index)
        {
            return index >= 0 && index < inputs.length ? inputs[index] : ItemStack.EMPTY;
        }

        @Override
        public int getInputCount()
        {
            return inputs.length;
        }

        @Nullable
        @Override
        public MaterialRecipe getInputMaterial(int index)
        {
            return original.getInputMaterial(index);
        }

        @Override
        public void setInput(int index, ItemStack stack)
        {
            if (index >= 0 && index < inputs.length)
            {
                inputs[index] = stack;
            }
        }

        @Override
        public void giveItem(ItemStack stack) {}
    }
}
