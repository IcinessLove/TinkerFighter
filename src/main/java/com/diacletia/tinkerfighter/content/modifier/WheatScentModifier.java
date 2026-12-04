package com.diacletia.tinkerfighter.content.modifier;

import com.diacletia.tinkerfighter.library.TFUtil;
import com.diacletia.tinkerfighter.registry.TFModifiers;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.TooltipFlag;
import slimeknights.mantle.client.TooltipKey;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;

import javax.annotation.Nullable;
import java.util.List;

/**
 * 麦香（小麦·黏液靴绑带）：手持某种可繁殖动物的繁殖食物时，它被吸引的范围 +4 × 等级 格（原版 10 格）。
 * <p>
 * 原版的吸引（诱惑目标 / 诱惑传感器）按"10 格 × 玩家对它的可见度"判定，这里在该动物"看"玩家时放大可见度。
 * 敌对的可繁殖动物（疣猪兽）不受影响；受影响的动物也会在更远处注意到玩家（比如转头看玩家）。
 */
public class WheatScentModifier extends TFModifier
{
    public static final int TEMPT_RANGE = 10;
    public static final int RANGE_PER_LEVEL = 4;

    @Override
    public void addTooltip(IToolStackView tool, ModifierEntry modifier, @Nullable Player player, List<Component> tooltip, TooltipKey key, TooltipFlag flag)
    {
        tooltip.add(modifier.getModifier().applyStyle(Component.translatable("modifier.tinkerfighter.wheat_scent.stat", RANGE_PER_LEVEL * modifier.getLevel())));
    }

    /** looking 看 target 时的可见度倍率；不适用时为 1 */
    public static double visibilityMultiplier(LivingEntity target, @Nullable Entity looking)
    {
        if (!(looking instanceof Animal animal) || looking instanceof Enemy)
        {
            return 1;
        }
        int level = TFUtil.armorLevel(target, EquipmentSlot.FEET, TFModifiers.WHEAT_SCENT.getId());
        if (level <= 0 || !(animal.isFood(target.getMainHandItem()) || animal.isFood(target.getOffhandItem())))
        {
            return 1;
        }
        return (TEMPT_RANGE + RANGE_PER_LEVEL * level) / (double) TEMPT_RANGE;
    }
}
