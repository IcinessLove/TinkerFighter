package com.diacletia.tinkerfighter.mixin;

import com.diacletia.tinkerfighter.content.modifier.ShotgunModifier;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(AbstractArrow.class)
public abstract class AbstractArrowMixin
{
    @Redirect(method = "onHitEntity(Lnet/minecraft/world/phys/EntityHitResult;)V", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/Entity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"), require = 1)
    private boolean tinkerfighter$shotgun(Entity victim, DamageSource source, float damage)
    {
        return ShotgunModifier.hurt((AbstractArrow)(Object)this, victim, source, damage);
    }
}
