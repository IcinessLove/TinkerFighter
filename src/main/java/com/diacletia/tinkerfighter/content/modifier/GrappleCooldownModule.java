package com.diacletia.tinkerfighter.content.modifier;

import com.diacletia.tinkerfighter.TinkerFighter;
import com.diacletia.tinkerfighter.library.MobilityAbility;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.TooltipFlag;
import slimeknights.mantle.client.TooltipKey;
import slimeknights.mantle.data.loadable.record.RecordLoadable;
import slimeknights.mantle.data.loadable.record.SingletonLoader;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.display.TooltipModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.ranged.LauncherHitModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.ranged.ProjectileLaunchModifierHook;
import slimeknights.tconstruct.library.modifiers.modules.ModifierModule;
import slimeknights.tconstruct.library.module.HookProvider;
import slimeknights.tconstruct.library.module.ModuleHook;
import slimeknights.tconstruct.library.tools.helper.ModifierUtil;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;
import slimeknights.tconstruct.library.tools.nbt.ModDataNBT;
import slimeknights.tconstruct.tools.TinkerToolActions;
import slimeknights.tconstruct.tools.entity.CombatFishingHook;

import javax.annotation.Nullable;
import java.util.List;

/**
 * 钓鱼竿抓钩的冷却（模块类型 tinkerfighter:grapple_cooldown），放在匠魂的抓钩词条 JSON 里。
 * <ul>
 *   <li>抛竿时在冷却中：这枚钩子去掉抓钩，只是普通鱼钩（照样能钓鱼、能打人）。</li>
 *   <li>真正把人拉过去时开始冷却：钩子挂在方块上收竿时；带钻头攻击的抓钩命中生物时。</li>
 *   <li>一枚钩子只拉一次：钻头钩命中生物拉过一次后，再收竿就不再拉（见 {@link #beforeRetrieve}）。</li>
 * </ul>
 */
public enum GrappleCooldownModule implements ModifierModule, ProjectileLaunchModifierHook, LauncherHitModifierHook, TooltipModifierHook
{
    INSTANCE;

    /** 钩子上的标记：true = 还能拉一次；false = 已经拉过（冷却已开始）；没有 = 抛出时就没有抓钩 */
    public static final String READY = TinkerFighter.getResource("grapple_ready").toString();

    public static final RecordLoadable<GrappleCooldownModule> LOADER = new SingletonLoader<>(INSTANCE);
    private static final List<ModuleHook<?>> DEFAULT_HOOKS = HookProvider.<GrappleCooldownModule>defaultHooks(
            ModifierHooks.PROJECTILE_LAUNCH, ModifierHooks.LAUNCHER_HIT, ModifierHooks.TOOLTIP);

    @Override
    public RecordLoadable<GrappleCooldownModule> getLoader()
    {
        return LOADER;
    }

    @Override
    public List<ModuleHook<?>> getDefaultHooks()
    {
        return DEFAULT_HOOKS;
    }

    /** 匠魂在设好抓钩类型之后、把钩子放进世界之前调用 */
    @Override
    public void onProjectileLaunch(IToolStackView tool, ModifierEntry modifier, LivingEntity shooter, Projectile projectile, @Nullable AbstractArrow arrow, ModDataNBT persistentData, boolean primary)
    {
        if (projectile instanceof CombatFishingHook hook && !shooter.level().isClientSide)
        {
            if (MobilityAbility.GRAPPLE.isReady(shooter))
            {
                hook.getPersistentData().putBoolean(READY, true);
            }
            else
            {
                hook.setGrapple(CombatFishingHook.GrappleType.NONE);
            }
        }
    }

    /** 收竿时钩子挂在方块上（匠魂这时刚把人拉过去） */
    @Override
    public void onLauncherHitBlock(IToolStackView tool, ModifierEntry modifier, Projectile projectile, LivingEntity owner, BlockPos target)
    {
        pulled(tool, projectile, owner);
    }

    /** 钻头抓钩命中生物（匠魂接着就把人拉过去） */
    @Override
    public void onLauncherHitEntity(IToolStackView tool, ModifierEntry modifier, Projectile projectile, LivingEntity attacker, Entity target, @Nullable LivingEntity livingTarget, float damageDealt)
    {
        if (ModifierUtil.canPerformAction(tool, TinkerToolActions.DRILL_ATTACK))
        {
            pulled(tool, projectile, attacker);
        }
    }

    private static void pulled(IToolStackView tool, Projectile projectile, LivingEntity owner)
    {
        CompoundTag data = projectile.getPersistentData();
        if (data.getBoolean(READY))
        {
            data.putBoolean(READY, false);
            MobilityAbility.GRAPPLE.start(owner, MobilityAbility.GRAPPLE.ticks(tool));
        }
    }

    /** 收竿前（右键物品事件）：已经拉过一次的钩子去掉抓钩，免得挂到方块上再拉一次 */
    public static void beforeRetrieve(Player player)
    {
        if (player.fishing instanceof CombatFishingHook hook)
        {
            CompoundTag data = hook.getPersistentData();
            if (data.contains(READY) && !data.getBoolean(READY))
            {
                hook.setGrapple(CombatFishingHook.GrappleType.NONE);
            }
        }
    }

    @Override
    public void addTooltip(IToolStackView tool, ModifierEntry modifier, @Nullable Player player, List<Component> tooltip, TooltipKey tooltipKey, TooltipFlag tooltipFlag)
    {
        MobilityAbility.GRAPPLE.addTooltip(tool, modifier, player, tooltip);
    }
}
