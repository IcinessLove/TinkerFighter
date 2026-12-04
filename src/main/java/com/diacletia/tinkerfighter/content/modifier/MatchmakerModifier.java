package com.diacletia.tinkerfighter.content.modifier;

import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.TooltipFlag;
import slimeknights.mantle.client.TooltipKey;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.combat.MeleeHitModifierHook;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.context.ToolAttackContext;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;

import javax.annotation.Nullable;
import java.util.List;

/**
 * 催情（诱导木·头部）：满蓄力近战命中可繁殖的生物（动物、村民等）时，剩余的交配冷却 × 0.5^mdl
 * （1 级 -50%，2 级 -75%）。幼年生物的成长时间不变。
 */
public class MatchmakerModifier extends TFModifier implements MeleeHitModifierHook
{
    @Override
    protected void registerHooks(ModuleHookMap.Builder hookBuilder)
    {
        super.registerHooks(hookBuilder);
        hookBuilder.addHook(this, ModifierHooks.MELEE_HIT);
    }

    /** 剩余交配冷却的倍率 */
    public static double remaining(int level)
    {
        return Math.pow(0.5, level);
    }

    @Override
    public void addTooltip(IToolStackView tool, ModifierEntry modifier, @Nullable Player player, List<Component> tooltip, TooltipKey key, TooltipFlag flag)
    {
        tooltip.add(modifier.getModifier().applyStyle(Component.translatable("modifier.tinkerfighter.matchmaker.stat", Math.round((1 - remaining(modifier.getLevel())) * 100))));
    }

    @Override
    public void afterMeleeHit(IToolStackView tool, ModifierEntry modifier, ToolAttackContext context, float damageDealt)
    {
        if (context.getCooldown() >= 1 && context.getTarget() instanceof AgeableMob mob && !mob.level().isClientSide && mob.getAge() > 0)
        {
            mob.setAge(Mth.floor(mob.getAge() * remaining(modifier.getLevel())));
        }
    }
}
