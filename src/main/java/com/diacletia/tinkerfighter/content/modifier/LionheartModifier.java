package com.diacletia.tinkerfighter.content.modifier;

import com.diacletia.tinkerfighter.registry.TFEffects;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.combat.MeleeHitModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.mining.BlockBreakModifierHook;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.context.ToolAttackContext;
import slimeknights.tconstruct.library.tools.context.ToolHarvestContext;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;

/** 狮心（凋零锭·近战）：每次攻击命中或挖掘成功叠加 mdl 层狮心并刷新为 10 秒，最高 mdl×5 层，每层 +0.5 护甲值 */
public class LionheartModifier extends TFModifier implements MeleeHitModifierHook, BlockBreakModifierHook
{
    private static final int DURATION = 10 * 20;
    public static final int MAX_STACKS_PER_LEVEL = 5;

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
            stack(context.getAttacker(), modifier.getLevel());
        }
    }

    @Override
    public void afterBlockBreak(IToolStackView tool, ModifierEntry modifier, ToolHarvestContext context)
    {
        stack(context.getLiving(), modifier.getLevel());
    }

    /** 叠加 level 层，刷新为 10 秒，最高 level×5 层（狮心等级 = 层数） */
    public static void stack(LivingEntity entity, int level)
    {
        MobEffectInstance current = entity.getEffect(TFEffects.LIONHEART.get());
        int next = nextStacks(current == null ? 0 : current.getAmplifier() + 1, level);
        entity.addEffect(new MobEffectInstance(TFEffects.LIONHEART.get(), DURATION, next - 1, false, true, true));
    }

    public static int maxStacks(int level)
    {
        return Math.min(level * MAX_STACKS_PER_LEVEL, 128);
    }

    /** 已有层数来自上限更高的工具时，结果可能比已有层数低；这时原版 addEffect 保留原来更高的效果，不会降层 */
    public static int nextStacks(int stacks, int level)
    {
        return Math.min(stacks + level, maxStacks(level));
    }
}
