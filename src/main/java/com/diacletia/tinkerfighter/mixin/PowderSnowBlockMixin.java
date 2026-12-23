package com.diacletia.tinkerfighter.mixin;

import com.diacletia.tinkerfighter.content.modifier.HydrophobicModifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.PowderSnowBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PowderSnowBlock.class)
public abstract class PowderSnowBlockMixin
{
    @Inject(method = "canEntityWalkOnPowderSnow(Lnet/minecraft/world/entity/Entity;)Z", at = @At("HEAD"), cancellable = true, require = 1)
    private static void tinkerfighter$walkOnSnow(Entity entity, CallbackInfoReturnable<Boolean> result)
    {
        if (HydrophobicModifier.canWalk(entity)) result.setReturnValue(true);
    }
}
