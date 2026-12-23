package com.diacletia.tinkerfighter.content.item;

import com.diacletia.tinkerfighter.TinkerFighter;
import com.diacletia.tinkerfighter.content.quench.QuenchHandler;
import com.diacletia.tinkerfighter.registry.TFItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.util.Mth;

import javax.annotation.Nullable;
import java.util.List;
import java.util.function.LongSupplier;

/**
 * 热的 xx：熔炉加热后得到，记录原物品与淬火产物。
 * 钨钢出炉后保持高温 20 秒，其他物品保持 10 秒。放进装水或细雪的炼药锅即可淬火。
 * 物品外观由客户端的代理模型直接借用原物品的模型。
 */
public class HotItem extends Item
{
    /** 加热完成后保持高温的时间（刻） */
    public static final int HOT_TICKS = 10 * 20;
    public static final int TUNGSTEN_HOT_TICKS = 20 * 20;
    private static final String TAG_ITEM = "Item";
    private static final String TAG_RESULT = "Result";
    private static final String TAG_COOL_AT = "CoolAt";
    /** 客户端世界时间，供耐久条显示剩余热度；服务端不会用到 */
    public static LongSupplier clientGameTime = () -> 0L;

    public HotItem(Properties properties)
    {
        super(properties);
    }

    /**
     * @param original 冷却后变回的物品
     * @param result   淬火后得到的物品
     * @param coolAt   冷却的游戏刻；0 表示首次被 tick 时才开始计时
     */
    public static ItemStack create(ItemStack original, ItemStack result, long coolAt)
    {
        ItemStack hot = new ItemStack(TFItems.HOT_ITEM.get());
        CompoundTag tag = hot.getOrCreateTag();
        tag.put(TAG_ITEM, original.save(new CompoundTag()));
        tag.put(TAG_RESULT, result.save(new CompoundTag()));
        tag.putLong(TAG_COOL_AT, coolAt);
        return hot;
    }

    public static ItemStack getOriginal(ItemStack hot)
    {
        CompoundTag tag = hot.getTag();
        return tag == null ? ItemStack.EMPTY : ItemStack.of(tag.getCompound(TAG_ITEM));
    }

    public static ItemStack getResult(ItemStack hot)
    {
        CompoundTag tag = hot.getTag();
        return tag == null ? ItemStack.EMPTY : ItemStack.of(tag.getCompound(TAG_RESULT));
    }

    public static int hotTicks(ItemStack original)
    {
        return PrecursorPartItem.isTungstenSteel(original) ? TUNGSTEN_HOT_TICKS : HOT_TICKS;
    }

    /** 剩余高温刻数，0 表示已经冷却 */
    public static int getRemaining(ItemStack hot, long gameTime)
    {
        CompoundTag tag = hot.getTag();
        if (tag == null)
        {
            return 0;
        }
        long coolAt = tag.getLong(TAG_COOL_AT);
        if (coolAt <= 0)
        {
            return hotTicks(getOriginal(hot));
        }
        return (int) Math.max(0, coolAt - gameTime);
    }

    public static boolean isCooled(ItemStack hot, Level level)
    {
        return getRemaining(hot, level.getGameTime()) <= 0;
    }

    /** 冷却后得到的物品（数量与热物品堆叠数相乘） */
    public static ItemStack cooledStack(ItemStack hot)
    {
        ItemStack original = getOriginal(hot);
        original.setCount(original.getCount() * hot.getCount());
        return original;
    }

    private static void startTimerIfNeeded(ItemStack stack, Level level)
    {
        CompoundTag tag = stack.getTag();
        if (tag != null && tag.getLong(TAG_COOL_AT) <= 0)
        {
            tag.putLong(TAG_COOL_AT, level.getGameTime() + hotTicks(getOriginal(stack)));
        }
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected)
    {
        if (level.isClientSide)
        {
            return;
        }
        startTimerIfNeeded(stack, level);
        if (isCooled(stack, level) && entity instanceof Player player)
        {
            replaceInInventory(player.getInventory(), stack, cooledStack(stack));
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.3f, 1.6f);
        }
    }

    /** inventoryTick 给的槽位号是分区内的序号，按引用查找更可靠 */
    private static void replaceInInventory(Inventory inventory, ItemStack target, ItemStack replacement)
    {
        for (NonNullList<ItemStack> list : List.of(inventory.items, inventory.armor, inventory.offhand))
        {
            for (int i = 0; i < list.size(); i++)
            {
                if (list.get(i) == target)
                {
                    list.set(i, replacement);
                    return;
                }
            }
        }
    }

    @Override
    public boolean onEntityItemUpdate(ItemStack stack, ItemEntity entity)
    {
        Level level = entity.level();
        if (level.isClientSide)
        {
            return false;
        }
        startTimerIfNeeded(stack, level);
        if (isCooled(stack, level))
        {
            entity.setItem(cooledStack(stack));
            return false;
        }
        // 丢进装水或细雪的炼药锅也能淬火
        BlockPos pos = entity.blockPosition();
        BlockState state = level.getBlockState(pos);
        if (QuenchHandler.isQuenchCauldron(state))
        {
            entity.setItem(QuenchHandler.quenchResult(stack));
            QuenchHandler.consumeLevel(state, level, pos);
            QuenchHandler.playEffects(level, pos);
        }
        return false;
    }

    @Override
    public Component getName(ItemStack stack)
    {
        ItemStack original = getOriginal(stack);
        if (original.isEmpty())
        {
            return super.getName(stack);
        }
        return Component.translatable(getDescriptionId() + ".format", original.getHoverName());
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag)
    {
        if (level != null)
        {
            int remaining = getRemaining(stack, level.getGameTime());
            tooltip.add(Component.translatable(TinkerFighter.key("tooltip", "hot.remaining"), String.format("%.1f", remaining / 20f)).withStyle(ChatFormatting.GOLD));
        }
        ItemStack result = getResult(stack);
        if (!result.isEmpty())
        {
            tooltip.add(Component.translatable(TinkerFighter.key("tooltip", "hot.quench"), result.getHoverName()).withStyle(ChatFormatting.GRAY));
        }
        ItemStack original = getOriginal(stack);
        if (!original.isEmpty())
        {
            tooltip.add(Component.translatable(TinkerFighter.key("tooltip", "hot.cools_into"), original.getHoverName()).withStyle(ChatFormatting.DARK_GRAY));
        }
    }

    @Override
    public boolean isBarVisible(ItemStack stack)
    {
        return true;
    }

    @Override
    public int getBarWidth(ItemStack stack)
    {
        return Mth.clamp(Math.round(13f * getRemaining(stack, clientGameTime.getAsLong()) / hotTicks(getOriginal(stack))), 0, 13);
    }

    @Override
    public int getBarColor(ItemStack stack)
    {
        return 0xFF7A1A;
    }
}
