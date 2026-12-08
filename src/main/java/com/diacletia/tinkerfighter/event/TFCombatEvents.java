package com.diacletia.tinkerfighter.event;

import com.diacletia.tinkerfighter.TinkerFighter;
import com.diacletia.tinkerfighter.content.effect.BleedingEffect;
import com.diacletia.tinkerfighter.content.effect.CooldownEffect;
import com.diacletia.tinkerfighter.content.modifier.AdamantModifier;
import com.diacletia.tinkerfighter.content.modifier.BracedModifier;
import com.diacletia.tinkerfighter.content.modifier.SolderModifier;
import com.diacletia.tinkerfighter.content.modifier.ExecuteModifier;
import com.diacletia.tinkerfighter.library.TFCooldowns;
import com.diacletia.tinkerfighter.library.MotionTracker;
import com.diacletia.tinkerfighter.library.TFUtil;
import com.diacletia.tinkerfighter.registry.TFEffects;
import com.diacletia.tinkerfighter.registry.TFModifiers;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.CombatRules;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.living.MobEffectEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import slimeknights.tconstruct.common.TinkerDamageTypes;
import slimeknights.tconstruct.common.TinkerTags;
import slimeknights.tconstruct.library.tools.helper.ModifierUtil;
import slimeknights.tconstruct.library.tools.helper.ToolDamageUtil;

import java.util.List;

/**
 * 需要全身合计结算的盔甲特性，以及盾牌、战斗状态追踪：
 * 至坚 → 速振（护甲前）、脆硬（护甲与魔咒之后）、凋零之心（致死判定，最后执行）、
 * 咒术护身（脱战回复）、回弹（盾牌基底）。
 */
@Mod.EventBusSubscriber(modid = TinkerFighter.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class TFCombatEvents
{
    /** 最近一次战斗（造成或受到伤害）的游戏刻，供咒术护身判断脱战 */
    private static final String LAST_COMBAT = "tinkerfighter.last_combat";
    private static final String RECOIL_COOLDOWN = "tinkerfighter.recoil_cooldown";

    private TFCombatEvents() {}

    /* 护甲减伤之前 */

    /**
     * 至坚：每级格挡 0.5 点有来源的伤害，按护甲与魔咒减伤之前的数值结算，格挡后不低于 1。
     * 匠魂在 LOW 优先级里把保护类强化和保护魔咒折算进伤害，所以这里用 NORMAL，保证先于它执行。
     */
    @SubscribeEvent
    public static void onAdamantBlock(LivingHurtEvent event)
    {
        LivingEntity victim = event.getEntity();
        DamageSource source = event.getSource();
        if (victim.level().isClientSide || source.getEntity() == null || source.is(TinkerDamageTypes.BLEEDING))
        {
            return;
        }
        int level = TFUtil.totalArmorLevel(victim, TFModifiers.ADAMANT.getId());
        if (level > 0)
        {
            event.setAmount(AdamantModifier.block(event.getAmount(), level));
        }
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onLivingHurt(LivingHurtEvent event)
    {
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide)
        {
            return;
        }
        DamageSource source = event.getSource();
        long now = victim.level().getGameTime();
        if (victim instanceof Player player)
        {
            onHexWardHurt(player, source, now);
        }
        if (source.getEntity() instanceof Player attacker)
        {
            attacker.getPersistentData().putLong(LAST_COMBAT, now);
        }

        // 速振：按最高一件的等级判定概率，把伤害均分成两份分别过护甲
        if (!source.is(DamageTypeTags.BYPASSES_ARMOR) && event.getAmount() > 0)
        {
            int level = TFUtil.maxArmorLevel(victim, TFModifiers.SPEED_VIBRATION.getId());
            if (level > 0 && victim.getRandom().nextFloat() < 0.25f * level)
            {
                event.setAmount(splitDamage(victim, event.getAmount()));
            }
        }
    }

    /**
     * 求一个伤害值 d'，使原版护甲对 d' 的结算结果等于两份 d/2 分别结算之和。
     * 护甲对小伤害减免更多（韧性项），所以 d' ≤ d。
     */
    private static float splitDamage(LivingEntity victim, float damage)
    {
        float armor = victim.getArmorValue();
        float toughness = (float) victim.getAttributeValue(Attributes.ARMOR_TOUGHNESS);
        float target = 2 * CombatRules.getDamageAfterAbsorb(damage / 2, armor, toughness);
        float low = 0;
        float high = damage;
        for (int i = 0; i < 24; i++)
        {
            float mid = (low + high) / 2;
            if (CombatRules.getDamageAfterAbsorb(mid, armor, toughness) < target)
            {
                low = mid;
            }
            else
            {
                high = mid;
            }
        }
        return high;
    }

    /* 护甲与魔咒减伤之后 */

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onLivingDamage(LivingDamageEvent event)
    {
        LivingEntity victim = event.getEntity();
        DamageSource source = event.getSource();
        if (victim.level().isClientSide || source.is(TinkerDamageTypes.BLEEDING))
        {
            return;
        }
        float amount = event.getAmount();

        // 脆硬：每级 6%，不同护甲之间乘算，转化为等量的流血
        if (amount > 0)
        {
            List<Integer> levels = TFUtil.armorLevels(victim, TFModifiers.BRITTLE.getId());
            if (!levels.isEmpty())
            {
                float kept = 1;
                for (int level : levels)
                {
                    kept *= Math.max(0, 1 - 0.06f * level);
                }
                float bleed = amount * (1 - kept);
                amount -= bleed;
                BleedingEffect.addBleed(victim, bleed, source.getEntity());
            }
        }
        event.setAmount(amount);
    }

    /** 凋零之心：最后执行，确认伤害确实致死再触发 */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onLethalDamage(LivingDamageEvent event)
    {
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide || event.getAmount() < victim.getHealth()
                || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)
                || victim.hasEffect(TFEffects.WITHER_HEART_COOLDOWN.get()))
        {
            return;
        }
        int level = TFUtil.totalArmorLevel(victim, TFModifiers.WITHER_HEART.getId());
        if (level <= 0)
        {
            return;
        }
        event.setCanceled(true);
        TFCooldowns.start(victim, TFEffects.WITHER_HEART_COOLDOWN.get(), TFCooldowns.witherHeart(level));
        victim.level().playSound(null, victim.getX(), victim.getY(), victim.getZ(), SoundEvents.WITHER_SKELETON_HURT, SoundSource.PLAYERS, 1.0f, 0.6f);
        if (victim.level() instanceof ServerLevel server)
        {
            server.sendParticles(ParticleTypes.SOUL, victim.getX(), victim.getY(1.0), victim.getZ(), 16, 0.4, 0.5, 0.4, 0.02);
            server.sendParticles(ParticleTypes.LARGE_SMOKE, victim.getX(), victim.getY(0.5), victim.getZ(), 10, 0.3, 0.4, 0.3, 0.01);
        }
    }

    /*
     * 回弹：被攻击时，每级 25% 概率（穿着的盔甲和手里的匠魂工具合计，满 4 级必定触发），
     * 让来源获得 3 秒挖掘疲劳 I；已经有挖掘疲劳时改为等级 +1、剩余时间 +0.5 秒
     */

    @SubscribeEvent
    public static void onLivingAttack(LivingAttackEvent event)
    {
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide || !(event.getSource().getEntity() instanceof LivingEntity attacker) || attacker == victim)
        {
            return;
        }
        int level = recoilLevel(victim);
        if (level <= 0)
        {
            return;
        }
        // 无敌帧内的重复攻击只判定一次
        CompoundTag data = victim.getPersistentData();
        long now = victim.level().getGameTime();
        if (now < data.getLong(RECOIL_COOLDOWN))
        {
            return;
        }
        data.putLong(RECOIL_COOLDOWN, now + 10);
        if (victim.getRandom().nextFloat() < 0.25f * level)
        {
            applyRecoil(attacker, victim);
        }
    }

    /** 全身回弹等级：四个盔甲栏 + 主手 + 副手 */
    public static int recoilLevel(LivingEntity entity)
    {
        return TFUtil.totalArmorLevel(entity, TFModifiers.RECOIL.getId())
                + heldLevel(entity, InteractionHand.MAIN_HAND) + heldLevel(entity, InteractionHand.OFF_HAND);
    }

    /** 没有挖掘疲劳时给 3 秒挖掘疲劳 I */
    public static final int RECOIL_FIRST_TICKS = 3 * 20;
    /** 已有挖掘疲劳时，等级 +1，持续时间在剩余时间上加 0.5 秒（等级越高越难续上） */
    public static final int RECOIL_STACK_TICKS = 10;

    /** 回弹的挖掘疲劳：没有时 3 秒 I；已有（不管来源）时等级 +1、剩余时间 +0.5 秒，没有等级上限 */
    public static void applyRecoil(LivingEntity attacker, LivingEntity victim)
    {
        MobEffectInstance current = attacker.getEffect(MobEffects.DIG_SLOWDOWN);
        MobEffectInstance next;
        if (current == null)
        {
            next = new MobEffectInstance(MobEffects.DIG_SLOWDOWN, RECOIL_FIRST_TICKS, 0);
        }
        else
        {
            int duration = current.isInfiniteDuration() ? MobEffectInstance.INFINITE_DURATION : current.getDuration() + RECOIL_STACK_TICKS;
            // 存档里等级按字节保存，127 是能存下的最高值
            next = new MobEffectInstance(MobEffects.DIG_SLOWDOWN, duration, Math.min(current.getAmplifier() + 1, 127));
        }
        attacker.addEffect(next, victim);
    }

    /** 手里的匠魂工具（盾牌）上的回弹等级；盔甲栏的已经由 totalArmorLevel 算过，不会重复 */
    private static int heldLevel(LivingEntity entity, InteractionHand hand)
    {
        ItemStack stack = entity.getItemInHand(hand);
        if (stack.isEmpty() || !stack.is(TinkerTags.Items.MODIFIABLE) || ToolDamageUtil.isBroken(stack))
        {
            return 0;
        }
        return ModifierUtil.getModifierLevel(stack, TFModifiers.RECOIL.getId());
    }

    /* 咒术护身：脱战后补满伤害吸收 */

    /**
     * 受到伤害时更新咒术护身的恢复倒计时（LAST_COMBAT）：
     * <ul>
     *   <li>来自实体的伤害（战斗）和虚空伤害：每次都重新开始倒计时。
     *       虚空不这样的话，每 10 刻补满一次的吸收正好吃掉下一次虚空伤害（受击无敌期内每 10 刻才扣一次），掉进虚空也死不了。</li>
     *   <li>其他没有攻击者的伤害（岩浆、溺水、着火、窒息、冰冻、饥饿、仙人掌、凋零效果、世界边界、摔落……）：
     *       不在倒计时中才开始倒计时，倒计时中受到不续上。待在岩浆里时护身每轮倒计时结束补满一次，吃掉一次伤害后再进入倒计时。</li>
     * </ul>
     * 倒计时已经结束、但每 10 刻一次的补满还没轮到时，先补满再结算这次伤害（这次伤害之后才扣吸收）。
     * 没穿咒术护身时只记录战斗。
     */
    private static void onHexWardHurt(Player player, DamageSource source, long now)
    {
        CompoundTag data = player.getPersistentData();
        boolean combat = source.getEntity() != null || source.is(DamageTypes.FELL_OUT_OF_WORLD);
        int[] levels = hexWardLevels(player);
        boolean ready = levels != null && hexWardRemaining(player, levels[1], now) <= 0;
        if (ready)
        {
            topUpHexWard(player, levels[0]);
        }
        if (combat || ready)
        {
            data.putLong(LAST_COMBAT, now);
        }
        if (levels != null)
        {
            showHexWardRecharge(player, hexWardRemaining(player, levels[1], now));
        }
    }

    /** 全身咒术护身 {最高一件, 合计} 等级；没穿返回 null */
    @javax.annotation.Nullable
    private static int[] hexWardLevels(Player player)
    {
        List<Integer> levels = TFUtil.armorLevels(player, TFModifiers.HEX_WARD.getId());
        if (levels.isEmpty())
        {
            return null;
        }
        int max = 0;
        int total = 0;
        for (int level : levels)
        {
            max = Math.max(max, level);
            total += level;
        }
        return new int[] {max, total};
    }

    /** 恢复倒计时还剩多少刻（≤ 0 表示可以补满） */
    private static long hexWardRemaining(Player player, int totalLevel, long now)
    {
        return TFCooldowns.hexWardDelay(totalLevel) - (now - player.getPersistentData().getLong(LAST_COMBAT));
    }

    /** 把伤害吸收补到上限；不会覆盖更高的吸收（金苹果等） */
    private static void topUpHexWard(Player player, int maxLevel)
    {
        float cap = 4f * maxLevel;
        if (player.getAbsorptionAmount() < cap)
        {
            player.setAbsorptionAmount(cap);
            player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.8f, 1.2f);
        }
    }

    /** 用状态效果显示恢复倒计时（会同步到客户端，画在盔甲图标上）；偏差超过半秒才重设 */
    private static void showHexWardRecharge(Player player, long remaining)
    {
        if (remaining <= 0)
        {
            return;
        }
        CooldownEffect recharge = TFEffects.HEX_WARD_RECHARGE.get();
        if (Math.abs(TFCooldowns.remaining(player, recharge) - remaining) > 10)
        {
            player.removeEffect(recharge);
            TFCooldowns.start(player, recharge, (int) remaining);
        }
    }

    /* 斩杀的惩罚：这一刻打过但没打死目标的攻击者获得挖掘疲劳 */

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event)
    {
        if (event.phase == TickEvent.Phase.END)
        {
            ExecuteModifier.onServerTickEnd();
            BracedModifier.onServerTickEnd();
            SolderModifier.onServerTickEnd();
        }
    }

    /* 玩家 tick：咒术护身补满；同时记录玩家速度 */

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event)
    {
        Player player = event.player;
        if (event.phase != TickEvent.Phase.END || player.level().isClientSide)
        {
            return;
        }
        MotionTracker.update(player);
        if (player.tickCount % 10 != 0 || !player.isAlive())
        {
            return;
        }
        int[] levels = hexWardLevels(player);
        if (levels == null)
        {
            return;
        }
        long remaining = hexWardRemaining(player, levels[1], player.level().getGameTime());
        if (remaining > 0)
        {
            showHexWardRecharge(player, remaining);
        }
        else
        {
            topUpHexWard(player, levels[0]);
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event)
    {
        MotionTracker.forget(event.getEntity());
    }

    /* 流血效果结束时清空血池 */

    @SubscribeEvent
    public static void onEffectRemoved(MobEffectEvent.Remove event)
    {
        if (event.getEffect() == TFEffects.BLEEDING.get())
        {
            BleedingEffect.clear(event.getEntity());
        }
    }

    @SubscribeEvent
    public static void onEffectExpired(MobEffectEvent.Expired event)
    {
        MobEffectInstance instance = event.getEffectInstance();
        if (instance != null && instance.getEffect() == TFEffects.BLEEDING.get())
        {
            BleedingEffect.clear(event.getEntity());
        }
    }

    /** 供调试或其他特性使用：实体是否处于脱战状态 */
    public static boolean isOutOfCombat(Entity entity, long ticks)
    {
        return entity.level().getGameTime() - entity.getPersistentData().getLong(LAST_COMBAT) >= ticks;
    }
}
