package com.diacletia.tinkerfighter.mixin;

import com.diacletia.tinkerfighter.library.OffhandMelee;
import net.minecraft.world.damagesource.DamageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(DamageSource.class)
public abstract class DamageSourceMixin implements OffhandMelee
{
    @Unique private boolean tinkerfighter$offhandMelee;
    @Unique private float tinkerfighter$meleeCooldown = -1;

    @Override
    public void tinkerfighter$setMeleeContext(boolean offhand, float cooldown)
    {
        tinkerfighter$offhandMelee = offhand;
        tinkerfighter$meleeCooldown = cooldown;
    }

    @Override
    public boolean tinkerfighter$isOffhandMelee()
    {
        return tinkerfighter$offhandMelee;
    }

    @Override
    public float tinkerfighter$meleeCooldown()
    {
        return tinkerfighter$meleeCooldown;
    }
}
