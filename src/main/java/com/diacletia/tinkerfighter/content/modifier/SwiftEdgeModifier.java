package com.diacletia.tinkerfighter.content.modifier;

import com.diacletia.tinkerfighter.library.TFCooldowns;
import com.diacletia.tinkerfighter.registry.TFEffects;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.TooltipFlag;
import slimeknights.mantle.client.TooltipKey;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.combat.MeleeHitModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.mining.BlockBreakModifierHook;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.context.ToolAttackContext;
import slimeknights.tconstruct.library.tools.context.ToolHarvestContext;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;
import slimeknights.tconstruct.library.tools.stat.ToolStats;

import javax.annotation.Nullable;
import java.util.List;

/**
 * 迅刃（高速钢·近战 / 挖掘）：命中目标或破坏方块后，获得急迫 IV，持续 2 × mdl 秒；
 * 急迫结束后再冷却 8 / 武器攻速 秒。冷却从触发时开始算，总长 = 持续时间 + 8 / 攻速 秒，期间不会再次触发。
 * 已有急迫时按原版规则合并：更高等级的保留；更低等级但更长的，在急迫 IV 结束后恢复。
 */
public class SwiftEdgeModifier extends TFModifier implements MeleeHitModifierHook, BlockBreakModifierHook
{
    /** 急迫 IV */
    public static final int HASTE_AMPLIFIER = 3;
    /** 急迫结束后的冷却 = 8 秒 / 攻速 */
    private static final float COOLDOWN_SECONDS = 8;

    @Override
    protected void registerHooks(ModuleHookMap.Builder hookBuilder)
    {
        super.registerHooks(hookBuilder);
        hookBuilder.addHook(this, ModifierHooks.MELEE_HIT, ModifierHooks.BLOCK_BREAK);
    }

    @Override
    public void afterMeleeHit(IToolStackView tool, ModifierEntry modifier, ToolAttackContext context, float damageDealt)
    {
        if (damageDealt > 0)
        {
            trigger(context.getAttacker(), tool, modifier.getLevel());
        }
    }

    @Override
    public void afterBlockBreak(IToolStackView tool, ModifierEntry modifier, ToolHarvestContext context)
    {
        trigger(context.getLiving(), tool, modifier.getLevel());
    }

    /** 急迫持续时间（刻）：2 × mdl 秒 */
    public static int durationTicks(int level)
    {
        return 2 * 20 * level;
    }

    /** 从触发起算的冷却（刻）：急迫持续时间 + 8 / 攻速 秒（没有攻速属性的工具按 1 算） */
    public static int cooldownTicks(IToolStackView tool, int level)
    {
        float speed = Math.max(tool.getStats().get(ToolStats.ATTACK_SPEED), 0.1f);
        return durationTicks(level) + Math.round(COOLDOWN_SECONDS * 20 / speed);
    }

    public static void trigger(LivingEntity entity, IToolStackView tool, int level)
    {
        if (!entity.level().isClientSide && TFCooldowns.isReady(entity, TFEffects.SWIFT_EDGE_COOLDOWN.get()))
        {
            entity.addEffect(new MobEffectInstance(MobEffects.DIG_SPEED, durationTicks(level), HASTE_AMPLIFIER, false, true, true));
            TFCooldowns.start(entity, TFEffects.SWIFT_EDGE_COOLDOWN.get(), cooldownTicks(tool, level));
        }
    }

    @Override
    public void addTooltip(IToolStackView tool, ModifierEntry modifier, @Nullable Player player, List<Component> tooltip, TooltipKey tooltipKey, TooltipFlag tooltipFlag)
    {
        int level = modifier.getLevel();
        int after = cooldownTicks(tool, level) - durationTicks(level);
        tooltip.add(modifier.getModifier().applyStyle(Component.translatable("modifier.tinkerfighter.swift_edge.stat",
                String.format("%.1f", durationTicks(level) / 20f), String.format("%.1f", after / 20f))));
        tooltip.add(TFCooldowns.tooltipLine(player, TFEffects.SWIFT_EDGE_COOLDOWN.get(), null));
    }
}
