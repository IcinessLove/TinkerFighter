package com.diacletia.tinkerfighter.mixin;

import com.diacletia.tinkerfighter.library.TFArmorFormula;
import net.minecraft.world.damagesource.CombatRules;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 原版实际扣血、匠魂保护和破抗预计算都从这里正算护甲。 */
@Mixin(CombatRules.class)
public abstract class CombatRulesMixin
{
    @Inject(method = "getDamageAfterAbsorb(FFF)F", at = @At("HEAD"), cancellable = true, require = 1)
    private static void tinkerfighter$afterArmor(float damage, float armor, float toughness, CallbackInfoReturnable<Float> result)
    {
        if (TFArmorFormula.enabled())
        {
            result.setReturnValue(TFArmorFormula.afterArmor(damage, armor, toughness));
        }
    }
}
