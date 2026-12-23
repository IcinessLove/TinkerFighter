package com.diacletia.tinkerfighter.mixin;

import com.diacletia.tinkerfighter.library.OffhandMelee;
import net.minecraft.world.damagesource.DamageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(DamageSource.class)
public abstract class DamageSourceMixin implements OffhandMelee
{
    @Unique private boolean tinkerfighter$offhandMelee;

    @Override
    public void tinkerfighter$markOffhandMelee()
    {
        tinkerfighter$offhandMelee = true;
    }

    @Override
    public boolean tinkerfighter$isOffhandMelee()
    {
        return tinkerfighter$offhandMelee;
    }
}
