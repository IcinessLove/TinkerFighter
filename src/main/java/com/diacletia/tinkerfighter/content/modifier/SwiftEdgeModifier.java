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

import javax.annotation.Nullable;
import java.util.List;

/**
 * 迅刃（高速钢·近战）：命中目标或破坏方块后，急迫等级变为 当前急迫等级 + mdl，持续 5 秒，内置冷却 10 秒。
 * 冷却比持续时间长，所以只会叠在别的来源（比如信标）给的急迫上；那个急迫更长时，原版会在 5 秒后恢复它。
 */
public class SwiftEdgeModifier extends TFModifier implements MeleeHitModifierHook, BlockBreakModifierHook
{
    private static final int DURATION = 5 * 20;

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
            trigger(context.getAttacker(), modifier.getLevel());
        }
    }

    @Override
    public void afterBlockBreak(IToolStackView tool, ModifierEntry modifier, ToolHarvestContext context)
    {
        trigger(context.getLiving(), modifier.getLevel());
    }

    public static void trigger(LivingEntity entity, int level)
    {
        if (!entity.level().isClientSide && TFCooldowns.isReady(entity, TFEffects.SWIFT_EDGE_COOLDOWN.get()))
        {
            int amplifier = hasteAmplifier(entity.getEffect(MobEffects.DIG_SPEED), level);
            entity.addEffect(new MobEffectInstance(MobEffects.DIG_SPEED, DURATION, amplifier, false, true, true));
            TFCooldowns.start(entity, TFEffects.SWIFT_EDGE_COOLDOWN.get(), TFCooldowns.SWIFT_EDGE_TICKS);
        }
    }

    /** 新的急迫等级 = 当前急迫等级 + mdl；返回 amplifier（比等级小 1），127 是存档能存下的最高值 */
    public static int hasteAmplifier(@Nullable MobEffectInstance current, int level)
    {
        int currentLevel = current == null ? 0 : current.getAmplifier() + 1;
        return Math.min(currentLevel + level - 1, 127);
    }

    @Override
    public void addTooltip(IToolStackView tool, ModifierEntry modifier, @Nullable Player player, List<Component> tooltip, TooltipKey tooltipKey, TooltipFlag tooltipFlag)
    {
        tooltip.add(TFCooldowns.tooltipLine(player, TFEffects.SWIFT_EDGE_COOLDOWN.get(), null));
    }
}
