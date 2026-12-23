package com.diacletia.tinkerfighter.mixin;

import com.diacletia.tinkerfighter.content.modifier.VirulenceModifier;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(LivingEntity.class)
public abstract class VirulenceMixin
{
    // 只改本次 addEffect 的入参，不在 Applicable 事件中再加状态，保留来源、原版合并规则和免疫判定。
    @ModifyVariable(method = "addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z",
            at = @At("HEAD"), argsOnly = true, index = 1, require = 1)
    private MobEffectInstance tinkerfighter$virulence(MobEffectInstance incoming)
    {
        return VirulenceModifier.incoming((LivingEntity)(Object)this, incoming);
    }
}
