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
 * 流血（高碳钢护甲【脆硬】）：把一部分伤害存进"血池"，之后每秒结算 1 点，直到血池耗尽。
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
        float pool = data.getFloat(POOL) + amount;
        data.putFloat(POOL, pool);
        if (attacker != null)
        {
            data.putUUID(SOURCE, attacker.getUUID());
        }
        int duration = (int) Math.ceil(pool / DAMAGE_PER_TICK) * INTERVAL + 1;
        MobEffectInstance current = target.getEffect(TFEffects.BLEEDING.get());
        if (current == null || current.getDuration() < duration)
        {
            target.addEffect(new MobEffectInstance(TFEffects.BLEEDING.get(), duration, 0, false, true, true));
        }
    }

    public static float getPool(LivingEntity target)
    {
        return target.getPersistentData().getFloat(POOL);
    }

    @Override
    public boolean isDurationEffectTick(int duration, int amplifier)
    {
        return duration > 0 && duration % INTERVAL == 0;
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
