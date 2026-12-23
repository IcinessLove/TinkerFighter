package com.diacletia.tinkerfighter.event;

import com.diacletia.tinkerfighter.TinkerFighter;
import com.diacletia.tinkerfighter.content.modifier.EffortlessModifier;
import com.diacletia.tinkerfighter.content.modifier.HydrophobicModifier;
import net.minecraftforge.event.entity.living.LivingEvent;
import com.diacletia.tinkerfighter.content.modifier.NaturalGrowthModifier;
import com.diacletia.tinkerfighter.content.modifier.LooseKnotModifier;
import com.diacletia.tinkerfighter.content.modifier.SolderModifier;
import com.diacletia.tinkerfighter.content.modifier.SteadyGripModifier;
import com.diacletia.tinkerfighter.content.modifier.StillFrameModifier;
import com.diacletia.tinkerfighter.content.modifier.VengeanceModifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingHealEvent;
import net.minecraftforge.event.entity.living.LivingKnockBackEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * 树脂、树胶材料的词条：定格（减疗）、省力（退还饥饿消耗）、稳握（减水平击退）；黄铜的钎料（返还强化材料）；
 * 灵魂金的复仇（确定锻造者、记录锻造者的死亡），海龟壳的自然生长（加速自然回血）。
 */
@Mod.EventBusSubscriber(modid = TinkerFighter.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class TFMaterialEvents
{
    private TFMaterialEvents() {}

    @SubscribeEvent
    public static void onLivingTick(LivingEvent.LivingTickEvent event)
    {
        if (!event.getEntity().level().isClientSide)
        {
            HydrophobicModifier.updateSpeed(event.getEntity());
        }
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event)
    {
        if (event.phase == TickEvent.Phase.START && event.side.isServer())
        {
            NaturalGrowthModifier.onPlayerTickStart(event.player);
        }
    }

    /** 定格：生命恢复按全身各件相乘减少 */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onHeal(LivingHealEvent event)
    {
        if (event.getEntity().level().isClientSide)
        {
            return;
        }
        float multiplier = StillFrameModifier.healMultiplier(event.getEntity());
        if (multiplier < 1)
        {
            event.setAmount(event.getAmount() * multiplier);
        }
    }

    /** 钎料：工匠站 / 工匠砧加强化时（匠魂扣材料之前）算出要返还的材料，这一刻结束时放回工匠台 */
    @SubscribeEvent
    public static void onCrafted(PlayerEvent.ItemCraftedEvent event)
    {
        LooseKnotModifier.onCrafted(event.getEntity(), event.getCrafting(), event.getInventory());
        SolderModifier.onCrafted(event.getEntity(), event.getCrafting(), event.getInventory());
        VengeanceModifier.onCrafted(event.getEntity(), event.getCrafting());
    }

    /** 复仇：玩家被玩家或生物杀死时记下凶手；放在最后，被其他模组取消的死亡不算 */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDeath(LivingDeathEvent event)
    {
        if (!event.isCanceled() && event.getEntity() instanceof ServerPlayer player)
        {
            VengeanceModifier.onPlayerDeath(player, event.getSource());
        }
    }

    /** 省力：破坏方块前退还一部分挖掘的饥饿消耗 */
    @SubscribeEvent
    public static void onBreak(BlockEvent.BreakEvent event)
    {
        EffortlessModifier.refund(event.getPlayer(), EffortlessModifier.MINING_EXHAUSTION);
    }

    /** 省力：近战攻击前退还一部分攻击的饥饿消耗 */
    @SubscribeEvent
    public static void onAttack(AttackEntityEvent event)
    {
        EffortlessModifier.refund(event.getEntity(), EffortlessModifier.ATTACK_EXHAUSTION);
    }

    /** 稳握：放在其他击退修正（记忆等）之后，按原版算法重新施加击退，只减水平部分 */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onKnockback(LivingKnockBackEvent event)
    {
        if (event.isCanceled() || !(event.getEntity() instanceof Player player) || player.level().isClientSide)
        {
            return;
        }
        float reduction = SteadyGripModifier.activeReduction(player);
        if (reduction > 0)
        {
            event.setCanceled(true);
            SteadyGripModifier.applyKnockback(player, event.getStrength(), event.getRatioX(), event.getRatioZ(), reduction);
        }
    }
}
