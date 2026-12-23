package com.diacletia.tinkerfighter.mixin;

import com.diacletia.tinkerfighter.content.modifier.SpeedVibrationModifier;
import com.diacletia.tinkerfighter.library.TFUtil;
import com.diacletia.tinkerfighter.registry.TFModifiers;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.gen.Invoker;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.Slice;

@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin
{
    @Unique private int tinkerfighter$thawRemainder;

    // 只调整服务端自然解冻的 Math.max(0, frozen - 2)，不动雪中累积、装备免冻或战斗的叠加上限。
    @ModifyArg(method = "aiStep()V",
            slice = @Slice(from = @At(value = "CONSTANT", args = "stringValue=freezing")),
            at = @At(value = "INVOKE", target = "Ljava/lang/Math;max(II)I", remap = false),
            index = 1, require = 1, allow = 1)
    private int tinkerfighter$applyWarmth(int remaining)
    {
        if (remaining <= 0)
        {
            tinkerfighter$thawRemainder = 0;
            return remaining;
        }
        int pieces = TFUtil.armorLevels((LivingEntity)(Object)this, TFModifiers.WARMTH).size();
        if (pieces == 0)
        {
            tinkerfighter$thawRemainder = 0;
            return remaining;
        }
        // 每件剩下 3/5 的时间，解冻速度乘 5/3。以 3⁴ 为分母，保留每刻不足 1 点的进度。
        int units = 2 * 81;
        for (int i = 0; i < pieces; i++) units = units * 5 / 3;
        units += tinkerfighter$thawRemainder;
        int result = remaining + 2 - units / 81;
        tinkerfighter$thawRemainder = result > 0 ? units % 81 : 0;
        return result;
    }

    @Invoker("actuallyHurt")
    public abstract void tinkerfighter$actuallyHurt(DamageSource source, float amount);

    /**
     * hurt 已处理盾牌和无敌帧，两个调用点分别传入追击差额和普通命中的全额。
     * 两段都走实体自身的 actuallyHurt（包括玩家的实现），外层只更新一次
     * lastHurt、无敌时间、击退和死亡判定。不要重入 hurt 或重置无敌时间。
     */
    @Redirect(method = "hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;actuallyHurt(Lnet/minecraft/world/damagesource/DamageSource;F)V"),
            require = 2, allow = 2)
    private void tinkerfighter$splitHit(LivingEntity victim, DamageSource source, float amount)
    {
        if (!SpeedVibrationModifier.trySplit(victim, source, amount))
        {
            tinkerfighter$actuallyHurt(source, amount);
            return;
        }
        float half = amount * 0.5f;
        tinkerfighter$actuallyHurt(source, half);
        // 第一段的 LivingAttackEvent 在 hurt 入口已经发出。第二段重新检查攻击钩子和取消。
        if (victim.isAlive() && !MinecraftForge.EVENT_BUS.post(new LivingAttackEvent(victim, source, half)) && victim.isAlive())
        {
            tinkerfighter$actuallyHurt(source, half);
        }
    }
}
