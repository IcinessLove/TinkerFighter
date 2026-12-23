package com.diacletia.tinkerfighter.content.modifier;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.TooltipFlag;
import slimeknights.mantle.client.TooltipKey;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;

import javax.annotation.Nullable;
import java.util.List;

/**
 * 至坚（金刚砂·护甲）：每级格挡 0.5 点有来源的伤害，在护甲与魔咒减伤之前结算（在 TFCombatEvents 里全身合计）；
 * 没有下限：只要是有来源的伤害，可以一直挡到 0。
 * 金刚砂的近战是研槽（{@link GrooveModifier}），箭头是刻痕（{@link NotchModifier}）。
 */
public class AdamantModifier extends TFModifier
{
    /** 护甲格挡：每级 0.5 点，最多挡到 0 */
    public static float block(float damage, int level)
    {
        return Math.max(0, damage - 0.5f * level);
    }

    @Override
    public void addTooltip(IToolStackView tool, ModifierEntry modifier, @Nullable Player player, List<Component> tooltip, TooltipKey tooltipKey, TooltipFlag tooltipFlag)
    {
        tooltip.add(modifier.getModifier().applyStyle(Component.translatable("modifier.tinkerfighter.adamant.armor_stat", HexBladeModifier.fmt(0.5f * modifier.getLevel()))));
    }
}
