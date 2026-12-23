package com.diacletia.tinkerfighter.mixin;

import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import slimeknights.tconstruct.shared.TinkerEffects;
import slimeknights.tconstruct.tools.modifiers.traits.melee.LaceratingModifier;

import javax.annotation.Nullable;

@Mixin(value = LaceratingModifier.class, remap = false)
public abstract class LaceratingModifierMixin
{
    // 近战、弹射物和反击共用这个方法。只改流血计时，仍由原版 addEffect 合并不同强度的状态。
    @Inject(method = "applyEffect(Lnet/minecraft/world/entity/LivingEntity;IILnet/minecraft/world/entity/Entity;)V",
            at = @At("HEAD"), cancellable = true, require = 1)
    private static void tinkerfighter$refreshBleed(LivingEntity target, int level, int looting, @Nullable Entity source, CallbackInfo ci)
    {
        var bleeding = TinkerEffects.bleeding.get();
        MobEffectInstance active = target.getEffect(bleeding);
        // 每级 3 次伤害。匠魂在剩余刻数为 20 的倍数时扣血，首击沿用原有的 19 刻偏移。
        // 刷新只保留到下一跳的进度，连续攻击不会把已经在倒计时的伤害推迟。
        int phase = active != null && active.getAmplifier() == looting && !active.isInfiniteDuration()
                ? active.getDuration() % 20 : 19;
        int duration = level * 3 * 20 + phase;
        target.addEffect(new MobEffectInstance(bleeding, duration, looting), source);
        ci.cancel();
    }
}
