package com.diacletia.tinkerfighter.mixin;

import com.diacletia.tinkerfighter.content.modifier.ResonanceModifier;
import com.diacletia.tinkerfighter.content.modifier.SteadyStateModifier;
import com.diacletia.tinkerfighter.content.modifier.StitchingModifier;
import com.diacletia.tinkerfighter.content.modifier.WaveDampingModifier;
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
    private static void tinkerfighter$afterDamage(LivingEntity victim, DamageSource source, float amount,
                                                 CallbackInfoReturnable<Float> result)
    {
        float damage = result.getReturnValueF();
        if (damage <= 0 || victim.level().isClientSide) return;
        if (source instanceof ResonanceModifier.ResonanceDamage hit && hit.appliesTo(victim)
                && TFCombatEvents.preventLethalDamage(victim, source, damage))
        {
            result.setReturnValue(0f);
            return;
        }

        // 统一在格挡和取消伤害之后检查，确保本次新获得的保护不会反过来减免本次伤害。
        SteadyStateModifier.afterDamage(victim, source);
        StitchingModifier.afterDamage(victim, source);
        WaveDampingModifier.afterDamage(victim, source);
    }
}
