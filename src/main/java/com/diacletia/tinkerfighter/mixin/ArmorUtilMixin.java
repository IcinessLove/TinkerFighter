package com.diacletia.tinkerfighter.mixin;

import com.diacletia.tinkerfighter.library.TFArmorFormula;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import slimeknights.tconstruct.library.tools.helper.ArmorUtil;

/** 匠魂 getDamageForEvent 与本模组破抗共用这一步反算。保护点数的正反算保持不变。 */
@Mixin(value = ArmorUtil.class, remap = false)
public abstract class ArmorUtilMixin
{
    @Inject(method = "getDamageBeforeArmorAbsorb(FFF)F", at = @At("HEAD"), cancellable = true, require = 1)
    private static void tinkerfighter$beforeArmor(float damage, float armor, float toughness, CallbackInfoReturnable<Float> result)
    {
        if (TFArmorFormula.enabled())
        {
            result.setReturnValue(TFArmorFormula.beforeArmor(damage, armor, toughness));
        }
    }
}
