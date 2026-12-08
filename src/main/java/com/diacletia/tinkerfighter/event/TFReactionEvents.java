package com.diacletia.tinkerfighter.event;

import com.diacletia.tinkerfighter.TinkerFighter;
import com.diacletia.tinkerfighter.content.modifier.BracedModifier;
import com.diacletia.tinkerfighter.content.modifier.CutStringModifier;
import com.diacletia.tinkerfighter.content.modifier.FollowThroughModifier;
import com.diacletia.tinkerfighter.content.modifier.GrooveModifier;
import com.diacletia.tinkerfighter.content.modifier.LeverageModifier;
import com.diacletia.tinkerfighter.content.modifier.MemoryModifier;
import com.diacletia.tinkerfighter.library.TFProtection;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingEntityUseItemEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.living.LivingKnockBackEvent;
import net.minecraftforge.event.entity.living.ShieldBlockEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * 应对型特性：记忆（击退）、截弦（拖慢拉弓）、借势（格挡反击）、顺势一击（切换后首击），以及研槽 / 刻痕的磨痕与破抗。
 * 规则和状态都在各自的强化类里，这里只负责把原版 / Forge 事件转给它们。
 */
@Mod.EventBusSubscriber(modid = TinkerFighter.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class TFReactionEvents
{
    private TFReactionEvents() {}

    /* 受伤：记忆的记住 / 触发 / 还手，借势的反击命中 */

    @SubscribeEvent
    public static void onLivingHurt(LivingHurtEvent event)
    {
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide)
        {
            return;
        }
        DamageSource source = event.getSource();
        if (source.getEntity() instanceof LivingEntity attacker && attacker != victim)
        {
            MemoryModifier.onHurtBy(victim, attacker);
            MemoryModifier.onDealtDamage(attacker, victim);
            if (attacker instanceof Player player && source.getDirectEntity() == player)
            {
                LeverageModifier.onHit(player);
            }
        }
    }

    /** 研槽：直接近战命中叠磨痕，满 3 层破抗；在匠魂（LOW）折算保护之前，让触发破抗的这一击也能减保护 */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onGrooveHit(LivingHurtEvent event)
    {
        LivingEntity victim = event.getEntity();
        if (!victim.level().isClientSide && TFProtection.isDirectMelee(event.getSource()) && event.getSource().getEntity() instanceof LivingEntity attacker)
        {
            GrooveModifier.onMeleeHit(attacker, victim);
        }
    }

    /** 破抗：直接近战物理伤害的有效保护降低；放在最后，匠魂已经把保护折算进伤害 */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onArmorBreak(LivingHurtEvent event)
    {
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide || !TFProtection.isDirectMelee(event.getSource()))
        {
            return;
        }
        int reduction = GrooveModifier.breakReduction(victim);
        if (reduction > 0)
        {
            event.setAmount(TFProtection.withReducedProtection(victim, event.getSource(), event.getAmount(), reduction));
        }
    }

    @SubscribeEvent
    public static void onKnockBack(LivingKnockBackEvent event)
    {
        float multiplier = MemoryModifier.knockbackMultiplier(event.getEntity());
        if (multiplier < 1)
        {
            event.setStrength(event.getStrength() * multiplier);
        }
    }

    /*
     * 借势：格挡 → 攻击（攻击冷却还没重置，蓄力准确）→ 命中 → 下一 tick 补上缩短的刻数。
     * 稳架：格挡时记下能缩短多少，这一刻结束时盾若被禁用就改短（见 TFCombatEvents#onServerTick）
     */

    @SubscribeEvent
    public static void onShieldBlock(ShieldBlockEvent event)
    {
        if (event.getEntity() instanceof Player player)
        {
            LeverageModifier.onBlock(player);
            BracedModifier.onBlock(player);
        }
    }

    @SubscribeEvent
    public static void onAttack(AttackEntityEvent event)
    {
        Player player = event.getEntity();
        // 顺势一击先把补刀的蓄力提到满，借势等后面读蓄力的都按满蓄力算
        FollowThroughModifier.onAttack(player);
        LeverageModifier.onAttack(player, player.getAttackStrengthScale(0.5f));
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event)
    {
        if (event.phase == TickEvent.Phase.START && event.side.isServer())
        {
            LeverageModifier.onPlayerTickStart(event.player);
        }
        // 稳架：站稳举盾的连续刻数
        if (event.phase == TickEvent.Phase.END && event.side.isServer())
        {
            BracedModifier.onPlayerTick(event.player);
        }
    }

    /* 截弦：挂起的延迟在目标下一次使用物品的 tick 加上 */

    @SubscribeEvent
    public static void onUseTick(LivingEntityUseItemEvent.Tick event)
    {
        if (!event.getEntity().level().isClientSide)
        {
            event.setDuration(CutStringModifier.applyPending(event.getEntity(), event.getDuration()));
        }
    }

    @SubscribeEvent
    public static void onUseStart(LivingEntityUseItemEvent.Start event)
    {
        CutStringModifier.clearPending(event.getEntity());
    }

    @SubscribeEvent
    public static void onUseStop(LivingEntityUseItemEvent.Stop event)
    {
        CutStringModifier.clearPending(event.getEntity());
    }

    @SubscribeEvent
    public static void onUseFinish(LivingEntityUseItemEvent.Finish event)
    {
        CutStringModifier.clearPending(event.getEntity());
    }
}
