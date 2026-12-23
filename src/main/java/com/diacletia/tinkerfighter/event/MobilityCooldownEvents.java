package com.diacletia.tinkerfighter.event;

import com.diacletia.tinkerfighter.TinkerFighter;
import com.diacletia.tinkerfighter.content.modifier.GrappleCooldownModule;
import com.diacletia.tinkerfighter.library.AbilityCooldown;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import slimeknights.tconstruct.library.events.teleport.EnderportingTeleportEvent;
import slimeknights.tconstruct.library.events.teleport.SlingModifierTeleportEvent;
import slimeknights.tconstruct.library.tools.helper.ModifierUtil;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;
import slimeknights.tconstruct.library.tools.stat.ToolStats;

import javax.annotation.Nullable;
import java.util.UUID;

/**
 * 匠魂位移技能冷却里靠事件实现的部分：末影传送（匠魂的代码词条，没法往 JSON 里加模块）、折跃传送前的检查、抓钩收竿前的检查。
 * 其余见 {@link AbilityCooldown}。
 */
@Mod.EventBusSubscriber(modid = TinkerFighter.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class MobilityCooldownEvents
{
    /*
     * 末影传送命中生物时是"交换位置"：先传送使用者，紧接着把目标送回使用者原来的位置（落点可能低 1 格）。
     * 第二次传送不该查目标自己的冷却，用"同一刻、另一个实体、落点正好是使用者原位置"认出它。
     */
    @Nullable
    private static UUID swapUser;
    @Nullable
    private static Vec3 swapFrom;
    private static long swapTick;

    private MobilityCooldownEvents() {}

    /** 优先级最低：别的模组取消了的传送不算冷却 */
    @SuppressWarnings("deprecation")
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onEnderporting(EnderportingTeleportEvent event)
    {
        if (AbilityCooldown.ENDERPORTING.id().equals(event.getModifier().getId()) && event.getEntity() instanceof LivingEntity living
                && !living.level().isClientSide && !allowEnderporting(living, event.getTargetX(), event.getTargetY(), event.getTargetZ()))
        {
            event.setCanceled(true);
        }
    }

    /*
     * 折跃真正传送前（匠魂发的弹弓传送事件）：冷却中取消。
     * 头盔快捷键（末影人头颅铸的黏液头盔自带折跃）只靠拦"开始蓄力"拦不住：
     * 匠魂照样记下按键时刻，松开时不管蓄力有没有真正开始都调用折跃，蓄力时长没记下来时还会按满蓄力算。
     * 冷却照旧在传送成功后开始（见 SlingCooldownModule）。
     */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onSlingTeleport(SlingModifierTeleportEvent event)
    {
        AbilityCooldown ability = AbilityCooldown.byId(event.getModifier().getId());
        if (ability != null && event.getEntity() instanceof LivingEntity living && !living.level().isClientSide && !ability.isReady(living))
        {
            event.setCanceled(true);
        }
    }

    /** 这次末影传送能不能发生；能发生且是使用者本人时开始冷却 */
    public static boolean allowEnderporting(LivingEntity living, double x, double y, double z)
    {
        long now = living.level().getGameTime();
        boolean swapTarget = swapFrom != null && swapTick == now && !living.getUUID().equals(swapUser)
                && Math.abs(x - swapFrom.x) < 1e-6 && Math.abs(z - swapFrom.z) < 1e-6
                && (Math.abs(y - swapFrom.y) < 1e-6 || Math.abs(y - (swapFrom.y - 1)) < 1e-6);
        swapUser = null;
        swapFrom = null;
        if (swapTarget)
        {
            return true;
        }
        AbilityCooldown ability = AbilityCooldown.ENDERPORTING;
        if (!ability.isReady(living))
        {
            return false;
        }
        ability.start(living, ability.ticks(enderportingDrawSpeed(living)));
        swapUser = living.getUUID();
        swapFrom = living.position();
        swapTick = now;
        return true;
    }

    /** 冷却按手里带末影传送的工具（主手优先）的拉弓速度算；箭飞行途中换掉了弓就按 1 算 */
    public static float enderportingDrawSpeed(LivingEntity living)
    {
        for (InteractionHand hand : InteractionHand.values())
        {
            ItemStack stack = living.getItemInHand(hand);
            if (ModifierUtil.getModifierLevel(stack, AbilityCooldown.ENDERPORTING.id()) > 0)
            {
                return ToolStack.from(stack).getStats().get(ToolStats.DRAW_SPEED);
            }
        }
        return 1;
    }

    /** 右键物品先于匠魂的收竿逻辑 */
    @SubscribeEvent
    public static void onRightClickItem(PlayerInteractEvent.RightClickItem event)
    {
        if (!event.getLevel().isClientSide)
        {
            GrappleCooldownModule.beforeRetrieve(event.getEntity());
        }
    }
}
