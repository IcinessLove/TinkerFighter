package com.diacletia.tinkerfighter.mixin;

import com.diacletia.tinkerfighter.library.OffhandMelee;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import slimeknights.tconstruct.library.tools.context.ToolAttackContext;

@Mixin(value = ToolAttackContext.class, remap = false)
public abstract class ToolAttackContextMixin
{
    // 匠魂和 TMM 的副手近战都由此创建伤害源。挥手动画可能在伤害结算之后才开始。
    @Inject(method = "makeDamageSource", at = @At("RETURN"), require = 1)
    private void tinkerfighter$recordOffhandMelee(CallbackInfoReturnable<DamageSource> cir)
    {
        ToolAttackContext context = (ToolAttackContext) (Object) this;
        if (context.getPlayerAttacker() != null && context.getHand() == InteractionHand.OFF_HAND && !context.isProjectile())
        {
            ((OffhandMelee) cir.getReturnValue()).tinkerfighter$markOffhandMelee();
        }
    }
}
