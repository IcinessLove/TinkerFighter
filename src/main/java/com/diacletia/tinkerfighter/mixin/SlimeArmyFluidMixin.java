package com.diacletia.tinkerfighter.mixin;

import com.diacletia.tinkerfighter.content.modifier.SlimeArmyModifier;
import com.diacletia.tinkerfighter.library.SlimeArmyScale;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler.FluidAction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import slimeknights.tconstruct.library.modifiers.fluid.EffectLevel;
import slimeknights.tconstruct.library.modifiers.fluid.FluidEffectContext;
import slimeknights.tconstruct.library.modifiers.fluid.general.ExplosionFluidEffect;
import slimeknights.tconstruct.library.utils.CustomExplosion;

@Mixin(value = ExplosionFluidEffect.class, remap = false)
public abstract class SlimeArmyFluidMixin
{
    // 喷溅、玻璃箭头和嵌套触发的其他爆炸不持有这个临时流体实例。
    @Redirect(method = "apply", at = @At(value = "INVOKE",
            target = "Lslimeknights/tconstruct/library/utils/CustomExplosion;handleServer()V"),
            require = 1, allow = 1)
    private void tinkerfighter$applyArmyScale(CustomExplosion explosion, FluidStack fluid, EffectLevel level,
                                             FluidEffectContext context, FluidAction action)
    {
        if (fluid instanceof SlimeArmyModifier.BlastCharge charge)
            ((SlimeArmyScale)explosion).tinkerfighter$setArmyScale(charge.damageScale);
        explosion.handleServer();
    }
}
