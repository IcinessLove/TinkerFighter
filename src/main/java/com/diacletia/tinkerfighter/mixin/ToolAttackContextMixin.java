package com.diacletia.tinkerfighter.mixin;

import com.diacletia.tinkerfighter.library.OffhandMelee;
import com.diacletia.tinkerfighter.library.SlimeArmyScale;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import slimeknights.tconstruct.library.tools.context.ToolAttackContext;
import slimeknights.tconstruct.tools.entity.ThrownTool;

@Mixin(value = ToolAttackContext.class, remap = false)
public abstract class ToolAttackContextMixin implements SlimeArmyScale
{
    @Unique private float tinkerfighter$armyScale = 1f;

    @Override
    public void tinkerfighter$setArmyScale(float scale)
    {
        tinkerfighter$armyScale = scale;
    }

    @Override
    public float tinkerfighter$getArmyScale()
    {
        return tinkerfighter$armyScale;
    }

    // 匠魂和 TMM 的副手近战都由此创建伤害源。挥手动画可能在伤害结算之后才开始。
    @Inject(method = "makeDamageSource", at = @At("RETURN"), require = 1)
    private void tinkerfighter$recordMeleeContext(CallbackInfoReturnable<DamageSource> cir)
    {
        ToolAttackContext context = (ToolAttackContext) (Object) this;
        if (context.getPlayerAttacker() != null && (!context.isProjectile() || context.getProjectile() instanceof ThrownTool))
        {
            // TMM 锁条技能和匠魂投掷均由上下文提供真实蓄力，投掷不属于副手近战。
            ((OffhandMelee) cir.getReturnValue()).tinkerfighter$setMeleeContext(
                    !context.isProjectile() && context.getHand() == InteractionHand.OFF_HAND, context.getCooldown());
        }
    }
}
