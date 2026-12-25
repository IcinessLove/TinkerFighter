package com.diacletia.tinkerfighter.content.modifier;

import com.diacletia.tinkerfighter.TinkerFighter;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.fml.ModList;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * 只读 TMM 的服务端技能时钟、本次攻击和副手追击目标。它的 Player mixin 在锁定期间始终返回 0%。
 * 不改玩家冷却，不替 TMM 解除锁定。未安装或旧版没有该时钟时沿用原版判定。
 */
final class TmmChargeCompat
{
    enum Mode { NORMAL, CHARGING, PENDING, WAVE, LOCKED }
    record Clock(Mode mode, int attackTicks) {}

    private static final Clock NORMAL = new Clock(Mode.NORMAL, 0);
    private static final Clock PENDING = new Clock(Mode.PENDING, 0);
    private static final Clock WAVE = new Clock(Mode.WAVE, 0);
    private static final Clock LOCKED = new Clock(Mode.LOCKED, 0);
    private static final String COMBAT = "net.qiuyu.tinkersmastermind.combat.";
    private static TmmChargeCompat access = load();

    private final Method recovery, heldBy, actions;
    private final Field phase, start, saved, delayedCharge, waves, qiStrike;
    private Field offhandStrikeTarget;
    private Field active, hitTarget, hitDamage;

    private static Field field(Class<?> type, String name) throws ReflectiveOperationException
    {
        Field field = type.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }

    private TmmChargeCompat() throws ReflectiveOperationException
    {
        Class<?> clock = Class.forName(COMBAT + "AttackRecovery");
        recovery = clock.getMethod("of", Player.class);
        phase = field(clock, "phase");
        heldBy = clock.getMethod("heldBy", Player.class, phase.getType());
        start = field(clock, "start");
        saved = field(clock, "saved");
        Class<?> state = Class.forName(COMBAT + "ActionState");
        actions = state.getMethod("get", Player.class);
        delayedCharge = field(state, "delayedCharge");
        waves = field(state, "swordQi");
        qiStrike = field(state, "qiStrike");
        try
        {
            offhandStrikeTarget = field(state, "offhandStrikeTarget");
        }
        catch (ReflectiveOperationException | RuntimeException ignored)
        {
            // 旧版没有副手追击时，仍可使用技能时钟。
        }
        try
        {
            Field current = field(state, "active");
            hitTarget = field(current.getType(), "targetId");
            hitDamage = field(current.getType(), "damage");
            active = current;
        }
        catch (ReflectiveOperationException | RuntimeException ignored)
        {
            // 有些版本不提供 ActiveHit，保留武器自身倍率。
        }
    }

    private static TmmChargeCompat load()
    {
        if (ModList.get().isLoaded("tinkersmastermind"))
        {
            try
            {
                return new TmmChargeCompat();
            }
            catch (ClassNotFoundException ignored)
            {
                // 旧版没有普攻锁。
            }
            catch (ReflectiveOperationException | RuntimeException | LinkageError e)
            {
                TinkerFighter.LOGGER.warn("TMM attack clock unavailable, using vanilla cooldown for Concealed Edge", e);
            }
        }
        return null;
    }

    static Clock read(Player player)
    {
        if (access != null)
        {
            try
            {
                return access.clock(player);
            }
            catch (ReflectiveOperationException | RuntimeException | LinkageError e)
            {
                access = null;
                TinkerFighter.LOGGER.warn("Could not read TMM attack clock, reverting to vanilla cooldown", e);
            }
        }
        return NORMAL;
    }

    /** TMM 在 LivingHurtEvent 中读取并清空 ActiveHit，需在本次主伤害前读取。 */
    static float skillBonus(Player player, int targetId)
    {
        if (access == null || access.active == null) return 1;
        try
        {
            Object state = access.actions.invoke(null, player);
            Object hit = state == null ? null : access.active.get(state);
            if (hit == null || access.hitTarget.getInt(hit) != targetId) return 1;
            float scale = access.hitDamage.getFloat(hit);
            // 仅继承招式增伤。暴击及双持副击的衰减由 TMM 处理物理段。
            return scale > 1 && Float.isFinite(scale) ? scale : 1;
        }
        catch (ReflectiveOperationException | RuntimeException | LinkageError e)
        {
            access.active = null;
            TinkerFighter.LOGGER.warn("Could not read TMM active hit for Slime Army", e);
            return 1;
        }
    }

    /** TMM 的原版武器副手追击直接创建 playerAttack，只有结算期间会记录这个目标。 */
    static boolean isOffhandStrike(Player player, int targetId)
    {
        if (access == null || access.offhandStrikeTarget == null) return false;
        try
        {
            Object state = access.actions.invoke(null, player);
            return state != null && access.offhandStrikeTarget.getInt(state) == targetId;
        }
        catch (ReflectiveOperationException | RuntimeException | LinkageError e)
        {
            access.offhandStrikeTarget = null;
            TinkerFighter.LOGGER.warn("Could not read TMM offhand strike target", e);
            return false;
        }
    }

    /** 剑气使用匠魂的近战结算，但不发布 AttackEntityEvent。 */
    static boolean isWaveHit(Player player)
    {
        if (access == null) return false;
        try
        {
            Object state = access.actions.invoke(null, player);
            return state != null && access.qiStrike.getBoolean(state);
        }
        catch (ReflectiveOperationException | RuntimeException | LinkageError e)
        {
            access = null;
            TinkerFighter.LOGGER.warn("Could not read TMM sword wave state, reverting to vanilla cooldown", e);
            return false;
        }
    }

    private Clock clock(Player player) throws ReflectiveOperationException
    {
        Object clock = recovery.invoke(null, player);
        Enum<?> current = (Enum<?>) phase.get(clock);
        if (current == null || !player.isAlive() || player.isSpectator()) return LOCKED;
        return switch (current.name())
        {
            case "FREE" -> NORMAL;
            case "LEFT", "RIGHT", "SMASH", "LEAP" -> {
                if (!(boolean) heldBy.invoke(clock, player, current)) yield LOCKED;
                // 与 AttackRecovery.release(..., true) 相同，用开始时的原版进度加经过的时间。
                int elapsed = Math.max(0, player.tickCount - start.getInt(clock));
                yield new Clock(Mode.CHARGING, saved.getInt(clock) + elapsed);
            }
            case "PLUNGE" -> PENDING;
            case "FINISH" -> {
                // 突进居合松手就进入收招，实际攻击却要等突进结束。
                Object state = actions.invoke(null, player);
                if (state == null) yield LOCKED;
                if (delayedCharge.get(state) != null) yield PENDING;
                yield ((java.util.List<?>) waves.get(state)).isEmpty() ? LOCKED : WAVE;
            }
            default -> LOCKED;
        };
    }
}
