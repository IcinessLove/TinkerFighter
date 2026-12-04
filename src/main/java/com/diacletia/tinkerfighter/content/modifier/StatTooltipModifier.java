package com.diacletia.tinkerfighter.content.modifier;

import com.diacletia.tinkerfighter.content.effect.CooldownEffect;
import com.diacletia.tinkerfighter.library.TFCooldowns;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.TooltipFlag;
import slimeknights.mantle.client.TooltipKey;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;

import javax.annotation.Nullable;
import java.util.List;
import java.util.function.IntFunction;
import java.util.function.Supplier;

/**
 * 效果完全由 TFCombatEvents 全身结算的特性（凋零之心、咒术护身、速振、回弹）。
 * 这里只负责在 Shift 提示里显示按本件等级算出的数值，以及（有冷却时）剩余冷却。
 */
public class StatTooltipModifier extends TFModifier
{
    private final String tooltipKey;
    private final IntFunction<Object[]> args;
    @Nullable
    private final Supplier<? extends CooldownEffect> cooldown;

    public StatTooltipModifier(String tooltipKey, IntFunction<Object[]> args, @Nullable Supplier<? extends CooldownEffect> cooldown)
    {
        this.tooltipKey = tooltipKey;
        this.args = args;
        this.cooldown = cooldown;
    }

    public StatTooltipModifier(String tooltipKey, IntFunction<Object[]> args)
    {
        this(tooltipKey, args, null);
    }

    @Override
    public void addTooltip(IToolStackView tool, ModifierEntry modifier, @Nullable Player player, List<Component> tooltip, TooltipKey key, TooltipFlag flag)
    {
        tooltip.add(modifier.getModifier().applyStyle(Component.translatable(tooltipKey, args.apply(modifier.getLevel()))));
        if (cooldown != null)
        {
            tooltip.add(TFCooldowns.tooltipLine(player, cooldown.get(), null));
        }
    }
}
