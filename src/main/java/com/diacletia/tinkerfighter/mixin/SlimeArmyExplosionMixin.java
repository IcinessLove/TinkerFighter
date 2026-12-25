package com.diacletia.tinkerfighter.mixin;

import com.diacletia.tinkerfighter.library.SlimeArmyScale;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import slimeknights.tconstruct.library.utils.CustomExplosion;

@Mixin(value = CustomExplosion.class, remap = false)
public abstract class SlimeArmyExplosionMixin implements SlimeArmyScale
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

    // 流体爆炸固定走无敌帧豁免分支。在距离、遮挡和取整之后、护甲之前仅缩放伤害。
    @ModifyArg(method = "damageAndPushEntities", at = @At(value = "INVOKE",
            target = "Lslimeknights/tconstruct/library/tools/helper/ToolAttackUtil;hurtNoInvulnerableTime(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/damagesource/DamageSource;F)Z"),
            index = 2, require = 1, allow = 1)
    private float tinkerfighter$scaleArmyDamage(float amount)
    {
        return amount * tinkerfighter$armyScale;
    }
}
