package com.diacletia.tinkerfighter.content.modifier;

import com.diacletia.tinkerfighter.registry.TFEffects;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.combat.MeleeHitModifierHook;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.context.ToolAttackContext;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;

/** 满蓄力普通攻击造成伤害时，同时刷新目标的凋零和自身的狮心。 */
public class LionheartModifier extends TFModifier implements MeleeHitModifierHook
{
    @Override
    protected void registerHooks(ModuleHookMap.Builder hooks)
    {
        super.registerHooks(hooks);
        hooks.addHook(this, ModifierHooks.MELEE_HIT);
    }

    @Override
    public void afterMeleeHit(IToolStackView tool, ModifierEntry modifier, ToolAttackContext context, float damageDealt)
    {
        var player = context.getPlayerAttacker();
        if (player == null || player.level().isClientSide || damageDealt <= 0
                || !context.isFullyCharged() || context.isExtraAttack()) return;

        player.addEffect(new MobEffectInstance(TFEffects.LIONHEART.get(), 60, Math.min(128, 2 * modifier.getLevel()) - 1));
        var target = context.getLivingTarget();
        if (target != null && target != player && target.isAlive())
        {
            target.addEffect(new MobEffectInstance(MobEffects.WITHER, 40, modifier.getLevel() - 1), player);
        }
    }
}
