package com.diacletia.tinkerfighter.event;

import com.diacletia.tinkerfighter.TinkerFighter;
import com.diacletia.tinkerfighter.content.modifier.ConcealedEdgeModifier;
import com.diacletia.tinkerfighter.content.modifier.FrostCrackModifier;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.item.ItemTossEvent;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.living.LivingKnockBackEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * 硬玉【藏锋】和冰玉【凝裂】的事件转发；规则都在各自的强化类里。
 */
@Mod.EventBusSubscriber(modid = TinkerFighter.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class TFJadeEvents
{
    private TFJadeEvents() {}

    /* 藏锋 */

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event)
    {
        if (event.phase == TickEvent.Phase.END && event.side.isServer())
        {
            ConcealedEdgeModifier.onPlayerTickEnd(event.player);
        }
    }

    @SubscribeEvent
    public static void onAttack(AttackEntityEvent event)
    {
        ConcealedEdgeModifier.onAttack(event.getEntity());
    }

    /** 在记忆（NORMAL，按倍率缩放击退）之前加上，和本次击退一起结算 */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onKnockBack(LivingKnockBackEvent event)
    {
        float bonus = ConcealedEdgeModifier.knockbackBonus(event.getEntity());
        if (bonus > 0)
        {
            event.setStrength(event.getStrength() + bonus);
        }
    }

    /** 外观标记只在手上计时时有意义：扔出、死亡掉落、重新进服时清掉 */
    @SubscribeEvent
    public static void onToss(ItemTossEvent event)
    {
        ConcealedEdgeModifier.clearDisplay(event.getEntity().getItem());
    }

    @SubscribeEvent
    public static void onDrops(LivingDropsEvent event)
    {
        if (event.getEntity() instanceof Player)
        {
            for (ItemEntity drop : event.getDrops())
            {
                ConcealedEdgeModifier.clearDisplay(drop.getItem());
            }
        }
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event)
    {
        var inventory = event.getEntity().getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++)
        {
            ItemStack stack = inventory.getItem(i);
            if (ConcealedEdgeModifier.hasDisplay(stack))
            {
                ConcealedEdgeModifier.clearDisplay(stack);
            }
        }
    }

    /* 凝裂 */

    /** 在至坚（NORMAL）和匠魂折算保护（LOW）之前乘上碎冰加成 */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onHurt(LivingHurtEvent event)
    {
        float amount = FrostCrackModifier.onHurt(event.getEntity(), event.getSource(), event.getAmount());
        if (amount != event.getAmount())
        {
            event.setAmount(amount);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void beforeAttack(AttackEntityEvent event)
    {
        FrostCrackModifier.beforeAttack(event.getEntity(), event.getTarget());
    }

    @SubscribeEvent
    public static void onArrowJoin(EntityJoinLevelEvent event)
    {
        if (!event.getLevel().isClientSide && !event.loadedFromDisk()
                && event.getEntity() instanceof AbstractArrow arrow && arrow.getOwner() instanceof Player player)
        {
            FrostCrackModifier.onArrowJoin(arrow, player);
        }
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event)
    {
        if (event.phase == TickEvent.Phase.END)
        {
            FrostCrackModifier.onServerTick(event.getServer());
        }
    }
}
