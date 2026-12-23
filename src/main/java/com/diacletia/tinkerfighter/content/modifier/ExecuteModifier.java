package com.diacletia.tinkerfighter.content.modifier;

import com.diacletia.tinkerfighter.TinkerFighter;
import com.diacletia.tinkerfighter.library.TFUtil;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.EntityHitResult;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.combat.MeleeDamageModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.combat.MeleeHitModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.ranged.ProjectileHitModifierHook;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.context.ToolAttackContext;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;
import slimeknights.tconstruct.library.tools.nbt.ModDataNBT;
import slimeknights.tconstruct.library.tools.nbt.ModifierNBT;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * 斩杀（黑钢）：近战额外造成 目标已损生命 × 4.5% × mdl，远程 × 6% × mdl。
 * 只有满蓄力的攻击才触发（追加伤害和惩罚都是）：近战蓄力条超过 90%（匠魂的 isFullyCharged，和原版暴击、横扫同一门槛）；
 * 远程是暴击箭（匠魂弓拉满才射出暴击箭，弩射出的箭都是暴击箭）。没满蓄力的攻击既不追加伤害，也不受惩罚。
 * 惩罚：满蓄力的攻击没有击杀目标（包括被盾牌挡下、目标处于无敌时间）时，攻击者获得 4 秒挖掘疲劳 II；
 * 已有挖掘疲劳（任何来源）时等级 +2、重新计时 4 秒。原版会把更长的旧效果（如远古守卫者的）藏起来，到期后恢复。
 * 近战只算主目标（横扫、范围攻击的附带目标不算）；每个攻击者每刻最多结算一次（多重射击、穿透箭只罚一次），
 * 在服务端这一刻结束时看本刻命中过的目标是否都已死亡。
 */
public class ExecuteModifier extends TFModifier implements MeleeDamageModifierHook, MeleeHitModifierHook, ProjectileHitModifierHook
{
    private static final ResourceLocation APPLIED = TinkerFighter.getResource("execute_applied");
    /** 惩罚持续 4 秒 */
    public static final int PENALTY_TICKS = 80;
    /** 没有挖掘疲劳时给 II 级 */
    public static final int PENALTY_AMPLIFIER = 1;
    /** 已有时等级 +2 */
    public static final int PENALTY_STACK = 2;
    /** 效果等级在存档和网络包里是一个字节 */
    private static final int MAX_AMPLIFIER = 127;

    /** 本刻用斩杀武器攻击过的目标，按攻击者分组；这一刻结束时清空 */
    private static final Map<LivingEntity, List<LivingEntity>> PENDING = new WeakHashMap<>();

    @Override
    protected void registerHooks(ModuleHookMap.Builder hookBuilder)
    {
        super.registerHooks(hookBuilder);
        hookBuilder.addHook(this, ModifierHooks.MELEE_DAMAGE, ModifierHooks.MELEE_HIT, ModifierHooks.PROJECTILE_HIT);
    }

    private static float missingHealth(LivingEntity target)
    {
        return Math.max(0, target.getMaxHealth() - target.getHealth());
    }

    @Override
    public float getMeleeDamage(IToolStackView tool, ModifierEntry modifier, ToolAttackContext context, float baseDamage, float damage)
    {
        LivingEntity target = context.getLivingTarget();
        if (target == null || !context.isFullyCharged())
        {
            return damage;
        }
        return damage + missingHealth(target) * 0.045f * modifier.getLevel();
    }

    @Override
    public void afterMeleeHit(IToolStackView tool, ModifierEntry modifier, ToolAttackContext context, float damageDealt)
    {
        if (!context.isExtraAttack() && context.isFullyCharged())
        {
            noteAttack(context.getAttacker(), context.getLivingTarget());
        }
    }

    @Override
    public void failedMeleeHit(IToolStackView tool, ModifierEntry modifier, ToolAttackContext context, float damageAttempted)
    {
        if (!context.isExtraAttack() && context.isFullyCharged())
        {
            noteAttack(context.getAttacker(), context.getLivingTarget());
        }
    }

    @Override
    public boolean onProjectileHitEntity(ModifierNBT modifiers, ModDataNBT persistentData, ModifierEntry modifier, Projectile projectile, EntityHitResult hit, @Nullable LivingEntity attacker, @Nullable LivingEntity target)
    {
        if (target != null && projectile instanceof AbstractArrow arrow && arrow.isCritArrow())
        {
            if (!persistentData.getBoolean(APPLIED))
            {
                persistentData.putBoolean(APPLIED, true);
                TFUtil.addArrowDamage(arrow, missingHealth(target) * 0.06f * modifier.getLevel());
            }
            noteAttack(attacker, target);
        }
        return false;
    }

    /** 记下这次攻击；伤害在这一刻之内结算完，刻末再看目标死没死 */
    private static void noteAttack(@Nullable LivingEntity attacker, @Nullable LivingEntity target)
    {
        if (attacker != null && target != null && target != attacker && !attacker.level().isClientSide)
        {
            PENDING.computeIfAbsent(attacker, key -> new ArrayList<>()).add(target);
        }
    }

    /** 服务端每刻结束时调用 */
    public static void onServerTickEnd()
    {
        if (PENDING.isEmpty())
        {
            return;
        }
        List<Map.Entry<LivingEntity, List<LivingEntity>>> entries = new ArrayList<>(PENDING.entrySet());
        PENDING.clear();
        for (Map.Entry<LivingEntity, List<LivingEntity>> entry : entries)
        {
            LivingEntity attacker = entry.getKey();
            if (attacker.isAlive() && entry.getValue().stream().anyMatch(LivingEntity::isAlive))
            {
                punish(attacker);
            }
        }
    }

    /** 挖掘疲劳 II 4 秒；已有时等级 +2、重新计时 4 秒 */
    public static void punish(LivingEntity attacker)
    {
        MobEffectInstance current = attacker.getEffect(MobEffects.DIG_SLOWDOWN);
        int amplifier = current == null ? PENALTY_AMPLIFIER : Math.min(current.getAmplifier() + PENALTY_STACK, MAX_AMPLIFIER);
        attacker.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN, PENALTY_TICKS, amplifier));
    }
}
