package com.diacletia.tinkerfighter.content.modifier;

import com.diacletia.tinkerfighter.registry.TFModifiers;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Container;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraftforge.common.Tags;
import slimeknights.tconstruct.shared.TinkerCommons;
import slimeknights.tconstruct.shared.block.SlimeType;
import slimeknights.tconstruct.world.TinkerWorld;
import slimeknights.mantle.client.TooltipKey;
import slimeknights.mantle.inventory.BaseContainerMenu;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.recipe.material.MaterialRecipe;
import slimeknights.tconstruct.library.recipe.modifiers.adding.IModifierRecipe;
import slimeknights.tconstruct.library.recipe.modifiers.adding.IncrementalModifierRecipe;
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
 * 钎料（黄铜）：在工匠站 / 工匠砧上加强化时，基础返还 20%，每级再加 10%，最多 80%。
 * 材料块折为单体，合并同种材料并扣除配方找零后，再按比例向下取整。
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
    public static final int BASE_PERCENT = 20;
    public static final int PERCENT_PER_LEVEL = 10;
    public static final int MAX_PERCENT = 80;

    /** 这一刻要返还的材料 */
    private static final List<Refund> PENDING = new ArrayList<>();

    /** @param slots 这种物品原来所在的输入格（0 起） */
    private record Refund(Player player, TinkerStationBlockEntity station, ItemStack stack, List<Integer> slots) {}

    public static int percent(int level)
    {
        return level <= 0 ? 0 : Math.min(MAX_PERCENT, BASE_PERCENT + PERCENT_PER_LEVEL * level);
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

    /** 每件输入对应的单体。只拆明确的材料块，不把任意建筑方块或强化水晶当作原料。 */
    private static ItemStack units(ItemStack input)
    {
        if (input.is(Tags.Items.STORAGE_BLOCKS_QUARTZ)) return new ItemStack(Items.QUARTZ, 4);
        if (input.is(Tags.Items.STORAGE_BLOCKS_REDSTONE)) return new ItemStack(Items.REDSTONE, 9);
        if (input.is(Tags.Items.STORAGE_BLOCKS_LAPIS)) return new ItemStack(Items.LAPIS_LAZULI, 9);
        if (input.is(Tags.Items.STORAGE_BLOCKS_COAL)) return new ItemStack(Items.COAL, 9);
        if (input.is(Tags.Items.STORAGE_BLOCKS_AMETHYST)) return new ItemStack(Items.AMETHYST_SHARD, 4);
        if (input.is(Tags.Items.STORAGE_BLOCKS_DIAMOND)) return new ItemStack(Items.DIAMOND, 9);
        if (input.is(Tags.Items.STORAGE_BLOCKS_EMERALD)) return new ItemStack(Items.EMERALD, 9);
        if (input.is(Tags.Items.STORAGE_BLOCKS_COPPER)) return new ItemStack(Items.COPPER_INGOT, 9);
        if (input.is(Tags.Items.STORAGE_BLOCKS_IRON)) return new ItemStack(Items.IRON_INGOT, 9);
        if (input.is(Tags.Items.STORAGE_BLOCKS_GOLD)) return new ItemStack(Items.GOLD_INGOT, 9);
        if (input.is(Tags.Items.STORAGE_BLOCKS_NETHERITE)) return new ItemStack(Items.NETHERITE_INGOT, 9);
        if (!(input.getItem() instanceof BlockItem)) return input.copyWithCount(1);
        if (input.is(Items.GLOWSTONE)) return new ItemStack(Items.GLOWSTONE_DUST, 4);
        if (input.is(Items.PRISMARINE)) return new ItemStack(Items.PRISMARINE_SHARD, 4);
        if (input.is(Items.PRISMARINE_BRICKS)) return new ItemStack(Items.PRISMARINE_SHARD, 9);
        if (input.is(Items.CLAY)) return new ItemStack(Items.CLAY_BALL, 4);
        if (input.is(Items.SNOW_BLOCK)) return new ItemStack(Items.SNOWBALL, 4);
        if (input.is(Items.MAGMA_BLOCK)) return new ItemStack(Items.MAGMA_CREAM, 4);
        for (SlimeType type : SlimeType.values())
        {
            if (input.is(TinkerWorld.slime.get(type).asItem())) return new ItemStack(TinkerCommons.slimeball.get(type), 9);
            if (input.is(TinkerWorld.congealedSlime.get(type).asItem())) return new ItemStack(TinkerCommons.slimeball.get(type), 4);
        }
        for (var crystal : List.of(TinkerWorld.earthGeode, TinkerWorld.skyGeode, TinkerWorld.ichorGeode, TinkerWorld.enderGeode))
        {
            if (input.is(crystal.getBlock().asItem())) return new ItemStack(crystal.get(), 4);
        }
        return input.copyWithCount(1);
    }

    /** 用配方对输入格的副本跑一遍扣材料，按单体合计实际用量。 */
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
            ItemStack unit = units(before);
            used *= unit.getCount();
            int index = -1;
            for (int j = 0; j < consumed.size(); j++)
            {
                if (ItemStack.isSameItemSameTags(consumed.get(j).stack(), unit))
                {
                    index = j;
                    break;
                }
            }
            if (index < 0)
            {
                List<Integer> slots = new ArrayList<>();
                slots.add(i);
                consumed.add(new Consumed(unit.copyWithCount(1), used, slots));
            }
            else
            {
                Consumed old = consumed.get(index);
                old.slots().add(i);
                consumed.set(index, new Consumed(old.stack(), old.count() + used, old.slots()));
            }
        }
        // 增量配方有时会把最后一块中多余的单体直接交给玩家，不能再次参与返还。
        if (recipe instanceof IncrementalModifierRecipe && !simulated.change.isEmpty())
        {
            consumed.replaceAll(entry -> {
                int count = entry.count();
                for (ItemStack change : simulated.change)
                {
                    if (ItemStack.isSameItemSameTags(entry.stack(), change)) count -= change.getCount();
                }
                return new Consumed(entry.stack(), count, entry.slots());
            });
            consumed.removeIf(entry -> entry.count() <= 0);
        }
        return consumed;
    }

    /** 只修改副本并记录配方找零，实际发放由匠魂完成。 */
    private static final class Simulated implements IMutableTinkerStationContainer
    {
        private final ITinkerStationContainer original;
        private final ItemStack tool;
        private final ItemStack[] inputs;
        private final List<ItemStack> change = new ArrayList<>();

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
        public void giveItem(ItemStack stack)
        {
            if (!stack.isEmpty()) change.add(stack.copy());
        }
    }
}
