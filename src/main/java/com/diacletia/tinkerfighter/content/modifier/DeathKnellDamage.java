package com.diacletia.tinkerfighter.content.modifier;

import com.diacletia.tinkerfighter.content.effect.BleedingEffect;
import com.diacletia.tinkerfighter.library.TFUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import slimeknights.tconstruct.shared.TinkerEffects;

import javax.annotation.Nullable;

/** 每次命中分别提前结算三类持续伤害，合并为一次间接魔法伤害。 */
public enum DeathKnellDamage
{
    MELEE, PROJECTILE;

    static float conversion(float attackMultiplier)
    {
        return 0.5f * attackMultiplier;
    }

    static int ticksPerHit(int level)
    {
        return 1 + level;
    }

    /** 仅对霰弹枪记录同一轮、同一目标已实际结算的跳数。 */
    static final class VolleyUsage
    {
        int poison, wither, bleed;
    }

    private static int available(int limit, int spent)
    {
        return Mth.clamp(2 * limit - spent, 0, limit);
    }

    private static int consume(LivingEntity target, MobEffect effect, int interval, int limit)
    {
        if (limit <= 0) return 0;
        MobEffectInstance active = target.getEffect(effect);
        if (active == null) return 0;
        if (active.isInfiniteDuration()) return limit;

        // 原版中毒和凋零随等级加快，匠魂流血固定每 20 刻一跳。
        int period = effect == TinkerEffects.bleeding.get() ? interval : Math.max(1, interval >> Mth.clamp(active.getAmplifier(), 0, 6));
        int ticks = Math.min(limit, active.getDuration() / period);
        if (ticks <= 0) return 0;

        // 扣整段间隔，保留原有相位和隐藏层。forceAddEffect 同步缩短的持续时间，
        // 不再走 addEffect 的极毒转化、魔法保护减时等首次施加逻辑。
        int left = active.getDuration() - period * ticks;
        CompoundTag data = active.save(new CompoundTag());
        if (left > 0) data.putInt("Duration", left);
        else if (data.contains("HiddenEffect")) data = data.getCompound("HiddenEffect");
        else return target.removeEffect(effect) ? ticks : 0;

        MobEffectInstance shortened = MobEffectInstance.load(data);
        if (shortened == null) return 0;
        target.forceAddEffect(shortened, null);
        return target.getEffect(effect) == shortened ? ticks : 0;
    }

    public void detonate(LivingEntity target, LivingEntity attacker, int level, float attackMultiplier, float charge)
    {
        detonate(target, attacker, level, attackMultiplier, charge, null);
    }

    void detonate(LivingEntity target, LivingEntity attacker, int level, float attackMultiplier, float charge,
                  @Nullable Projectile projectile)
    {
        if (target.level().isClientSide || !target.isAlive() || level <= 0 || charge <= 0 || attackMultiplier <= 0) return;
        int limit = ticksPerHit(level);
        VolleyUsage used = projectile == null ? null : ShotgunModifier.usage(projectile, target);
        int poison = consume(target, MobEffects.POISON, 25, used == null ? limit : available(limit, used.poison));
        int wither = consume(target, MobEffects.WITHER, 40, used == null ? limit : available(limit, used.wither));
        int bleedLimit = used == null ? limit : available(limit, used.bleed);
        int bleed = consume(target, TinkerEffects.bleeding.get(), 20, bleedLimit);
        // 割裂和脆硬共用流血额度。血池最后不足一点的伤害按实际数值结算。
        float pool = BleedingEffect.consume(target, bleedLimit - bleed);
        if (used != null)
        {
            used.poison += poison;
            used.wither += wither;
            used.bleed += bleed + Mth.ceil(pool);
        }

        float damage = (poison + wither + bleed + pool) * conversion(attackMultiplier) * Mth.clamp(charge, 0, 1);
        if (damage <= 0) return;
        var previous = target.getLastDamageSource();
        TFUtil.magicDamage(target, attacker, damage);
        if (used != null) ShotgunModifier.afterDetonation(projectile, previous, target.getLastDamageSource());
    }
}
