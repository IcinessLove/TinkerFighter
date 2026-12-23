package com.diacletia.tinkerfighter.event;

import com.diacletia.tinkerfighter.TinkerFighter;
import com.diacletia.tinkerfighter.content.modifier.BackstepModifier;
import com.diacletia.tinkerfighter.content.modifier.CarriedAttributeModule;
import com.diacletia.tinkerfighter.content.modifier.EarthStrideModifier;
import com.diacletia.tinkerfighter.content.modifier.FollowThroughModifier;
import com.diacletia.tinkerfighter.content.modifier.GodspeedModifier;
import com.diacletia.tinkerfighter.content.modifier.MoonwalkModifier;
import com.diacletia.tinkerfighter.content.modifier.ShadowStepModifier;
import com.diacletia.tinkerfighter.content.modifier.WheatScentModifier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * 移动类特性：黏液靴绑带（神行、大地之行、太空步、后撤步、影步、麦香）、顺势一击（切换武器）和殷钢稳固的背包负重。
 * 规则都在各自的强化类里，这里只负责转发事件，并区分只能在客户端（玩家自己的移动）或服务端生效的部分。
 */
@Mod.EventBusSubscriber(modid = TinkerFighter.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class TFMovementEvents
{
    private TFMovementEvents() {}

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event)
    {
        if (event.phase != TickEvent.Phase.END)
        {
            return;
        }
        Player player = event.player;
        // 两端都记：服务端决定伤害，客户端决定暴击粒子
        FollowThroughModifier.onPlayerTickEnd(player);
        if (player.level().isClientSide)
        {
            // 玩家自己的移动由本地客户端模拟
            if (player.isLocalPlayer())
            {
                MoonwalkModifier.applyAirControl(player);
                BackstepModifier.applyBackstep(player);
            }
        }
        else
        {
            EarthStrideModifier.onPlayerTick(player);
            ShadowStepModifier.onPlayerTick(player);
        }
    }

    /** 神行：坐骑的移速修饰；殷钢的稳固：背包里的减速和加重力（都在服务端，随属性同步给客户端） */
    @SubscribeEvent
    public static void onLivingTick(LivingEvent.LivingTickEvent event)
    {
        LivingEntity entity = event.getEntity();
        if (!entity.level().isClientSide)
        {
            GodspeedModifier.updateMount(entity);
            if (entity.tickCount % CarriedAttributeModule.INTERVAL == 0)
            {
                CarriedAttributeModule.update(entity);
            }
        }
    }

    /** 麦香：动物"看"手持食物的玩家时放大可见度，相当于放大吸引范围 */
    @SubscribeEvent
    public static void onVisibility(LivingEvent.LivingVisibilityEvent event)
    {
        double multiplier = WheatScentModifier.visibilityMultiplier(event.getEntity(), event.getLookingEntity());
        if (multiplier != 1)
        {
            event.modifyVisibility(multiplier);
        }
    }
}
