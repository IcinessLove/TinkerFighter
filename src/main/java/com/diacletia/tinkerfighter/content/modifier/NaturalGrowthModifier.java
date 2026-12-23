package com.diacletia.tinkerfighter.content.modifier;

import com.diacletia.tinkerfighter.library.TFUtil;
import com.diacletia.tinkerfighter.registry.TFModifiers;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodData;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.GameRules;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;
import slimeknights.mantle.client.TooltipKey;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;

import javax.annotation.Nullable;
import java.lang.reflect.Field;
import java.util.List;

/** 自然生长（海龟壳·锁链基底）：每级让消耗食物的自然回血加快 15%，全身相加。 */
public class NaturalGrowthModifier extends TFModifier
{
    private static final int PERCENT_PER_LEVEL = 15;
    private static final String PROGRESS = "tinkerfighter.natural_growth";
    private static final Field FOOD_TICK_TIMER = ObfuscationReflectionHelper.findField(FoodData.class, "f_38699_");

    @Override
    public void addTooltip(IToolStackView tool, ModifierEntry modifier, @Nullable Player player, List<Component> tooltip, TooltipKey key, TooltipFlag flag)
    {
        tooltip.add(modifier.getModifier().applyStyle(Component.translatable("modifier.tinkerfighter.natural_growth.stat",
                PERCENT_PER_LEVEL * modifier.getLevel())));
    }

    /** 在服务端 FoodData.tick 前推进计时。回血量、饥饿消耗、治疗事件都由原版处理。 */
    public static void onPlayerTickStart(Player player)
    {
        FoodData food = player.getFoodData();
        CompoundTag data = player.getPersistentData();
        if (!player.isHurt() || food.getFoodLevel() < 18
                || !player.level().getGameRules().getBoolean(GameRules.RULE_NATURAL_REGENERATION))
        {
            data.remove(PROGRESS);
            return;
        }
        int level = TFUtil.totalArmorLevel(player, TFModifiers.NATURAL_GROWTH.getId());
        if (level == 0)
        {
            data.remove(PROGRESS);
            return;
        }
        // 按百分之一刻累计，保留到下一次回血的余数，避免每次取整使加速幅度失真。
        int progress = data.getInt(PROGRESS) + PERCENT_PER_LEVEL * level;
        if (progress >= 100)
        {
            int interval = food.getFoodLevel() >= 20 && food.getSaturationLevel() > 0 ? 10 : 80;
            try
            {
                int timer = FOOD_TICK_TIMER.getInt(food);
                // 原版接下来还会自己加 1 刻，达到间隔后计时器归零。
                int ticks = Math.min(progress / 100, Math.max(0, interval - 1 - timer));
                FOOD_TICK_TIMER.setInt(food, timer + ticks);
                progress -= 100 * ticks;
            }
            catch (IllegalAccessException e)
            {
                throw new IllegalStateException(e);
            }
        }
        data.putInt(PROGRESS, progress);
    }
}
