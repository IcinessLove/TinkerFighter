package com.diacletia.tinkerfighter.content.effect;

import com.diacletia.tinkerfighter.registry.TFEffects;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import slimeknights.tconstruct.common.TinkerDamageTypes;
import slimeknights.tconstruct.library.tools.helper.ToolAttackUtil;

import javax.annotation.Nullable;
import java.util.UUID;

/**
 * 流血（高碳钢护甲【脆硬】）：把一部分伤害存进"血池"，1 秒后首次结算，此后每秒最多扣 1 点。
 * 血池存放在实体的持久数据里，效果本身只负责计时与显示；牛奶无法清除。
 */
public class BleedingEffect extends TFMobEffect
{
    private static final String POOL = "tinkerfighter.bleed_pool";
    private static final String SOURCE = "tinkerfighter.bleed_source";
    /** 每次结算的伤害 */
    private static final float DAMAGE_PER_TICK = 1.0f;
    private static final int INTERVAL = 20;

    public BleedingEffect()
    {
        super(MobEffectCategory.HARMFUL, 0x8A0303, false);
    }

    /** 把 amount 点伤害加入目标的血池 */
    public static void addBleed(LivingEntity target, float amount, @Nullable Entity attacker)
    {
        if (amount <= 0 || target.level().isClientSide)
        {
            return;
        }
        CompoundTag data = target.getPersistentData();
        MobEffectInstance current = target.getEffect(TFEffects.BLEEDING.get());
        float previous = data.getFloat(POOL);
        float pool = previous + amount;
        // 新血池等满一秒。追加伤害只延长尾部，下一跳仍按原定时间结算。
        int next = INTERVAL;
        if (previous > 0 && current != null && current.getDuration() > 0)
        {
            next = (current.getDuration() - 1) % INTERVAL + 1;
        }
        int hits = (int) Math.ceil(pool / DAMAGE_PER_TICK);
        int duration = next + (hits - 1) * INTERVAL;
        if (current == null || current.getDuration() < duration)
        {
            target.addEffect(new MobEffectInstance(TFEffects.BLEEDING.get(), duration, 0, false, true, true));
            // 极毒可能将本次流血转为中毒，免疫也可能阻止效果。未实际挂上或续期时保留原有血池。
            MobEffectInstance applied = target.getEffect(TFEffects.BLEEDING.get());
            if (applied == null || applied.getDuration() < duration)
            {
                return;
            }
        }
        data.putFloat(POOL, pool);
        if (attacker != null)
        {
            data.putUUID(SOURCE, attacker.getUUID());
        }
    }

    /** 提前结算至多 ticks 跳，保留未结算部分的来源和距下一跳的时间。 */
    public static float consume(LivingEntity target, int ticks)
    {
        if (ticks <= 0) return 0;
        MobEffectInstance current = target.getEffect(TFEffects.BLEEDING.get());
        float pool = getPool(target);
        if (current == null || pool <= 0) return 0;
        float amount = Math.min(pool, ticks * DAMAGE_PER_TICK);
        if (amount >= pool)
        {
            if (!target.removeEffect(current.getEffect())) return 0;
            clear(target);
        }
        else
        {
            int left = current.getDuration() - ticks * INTERVAL;
            if (!current.isInfiniteDuration())
            {
                if (left <= 0) return 0;
                var next = new MobEffectInstance(current.getEffect(), left, current.getAmplifier(),
                        current.isAmbient(), current.isVisible(), current.showIcon());
                target.forceAddEffect(next, null);
                if (target.getEffect(current.getEffect()) != next) return 0;
            }
            target.getPersistentData().putFloat(POOL, pool - amount);
        }
        return amount;
    }

    public static float getPool(LivingEntity target)
    {
        return target.getPersistentData().getFloat(POOL);
    }

    @Override
    public boolean isDurationEffectTick(int duration, int amplifier)
    {
        // 原版先检查本刻效果，再将时长减一。剩余 41、21、1 刻时扣血，最后一跳后效果到期。
        return duration > 0 && duration % INTERVAL == 1;
    }

    @Override
    public void applyEffectTick(LivingEntity target, int amplifier)
    {
        if (!(target.level() instanceof ServerLevel level))
        {
            return;
        }
        CompoundTag data = target.getPersistentData();
        float pool = data.getFloat(POOL);
        if (pool <= 0)
        {
            return;
        }
        float damage = Math.min(DAMAGE_PER_TICK, pool);
        pool -= damage;
        if (pool <= 0.001f)
        {
            data.remove(POOL);
        }
        else
        {
            data.putFloat(POOL, pool);
        }

        Entity attacker = data.hasUUID(SOURCE) ? level.getEntity(data.getUUID(SOURCE)) : null;
        DamageSource source = TinkerDamageTypes.source(level.registryAccess(), TinkerDamageTypes.BLEEDING, attacker instanceof LivingEntity living ? living : null);
        int hurtTime = target.invulnerableTime;
        ToolAttackUtil.attackEntitySecondary(source, damage, target, target, true);
        target.invulnerableTime = hurtTime;
        level.sendParticles(ParticleTypes.DAMAGE_INDICATOR, target.getX(), target.getY(0.5), target.getZ(), 1, 0.1, 0, 0.1, 0.2);
    }

    /** 效果被移除（到期、指令）时清空血池 */
    public static void clear(LivingEntity target)
    {
        target.getPersistentData().remove(POOL);
        target.getPersistentData().remove(SOURCE);
    }
}
