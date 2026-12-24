package com.diacletia.tinkerfighter.mixin;

import com.diacletia.tinkerfighter.content.modifier.ResonanceModifier;
import com.diacletia.tinkerfighter.event.TFCombatEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.common.ForgeHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = ForgeHooks.class, remap = false)
public abstract class ResonanceDamageMixin
{
    // 上限已在保护前结算。等所有 LivingDamageEvent 监听器（包括 TMM 珊瑚护盾）结束后再判断致死。
    @Inject(method = "onLivingDamage", at = @At("RETURN"), cancellable = true, require = 1)
    private static void tinkerfighter$checkWitherHeart(LivingEntity victim, DamageSource source, float amount,
                                                      CallbackInfoReturnable<Float> result)
    {
        if (!(source instanceof ResonanceModifier.ResonanceDamage hit) || !hit.appliesTo(victim)) return;
        float damage = result.getReturnValueF();
        if (damage > 0 && TFCombatEvents.preventLethalDamage(victim, source, damage)) result.setReturnValue(0f);
    }
}
