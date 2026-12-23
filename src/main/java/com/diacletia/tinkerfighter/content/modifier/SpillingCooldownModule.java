package com.diacletia.tinkerfighter.content.modifier;

import com.diacletia.tinkerfighter.library.AbilityCooldown;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.TooltipFlag;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler.FluidAction;
import slimeknights.mantle.client.TooltipKey;
import slimeknights.mantle.data.loadable.record.RecordLoadable;
import slimeknights.tconstruct.library.json.LevelingValue;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.fluid.FluidEffectContext;
import slimeknights.tconstruct.library.modifiers.fluid.FluidEffectManager;
import slimeknights.tconstruct.library.modifiers.fluid.FluidEffects;
import slimeknights.tconstruct.library.modifiers.hook.combat.MeleeHitModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.combat.MonsterMeleeHitModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.display.TooltipModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.ranged.LauncherHitModifierHook;
import slimeknights.tconstruct.library.modifiers.modules.ModifierModule;
import slimeknights.tconstruct.library.modifiers.modules.util.ModifierCondition;
import slimeknights.tconstruct.library.module.HookProvider;
import slimeknights.tconstruct.library.module.ModuleHook;
import slimeknights.tconstruct.library.tools.capability.fluid.ToolTankHelper;
import slimeknights.tconstruct.library.tools.context.ToolAttackContext;
import slimeknights.tconstruct.library.tools.helper.ModifierUtil;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;
import slimeknights.tconstruct.tools.modules.combat.SpillingModule;

import javax.annotation.Nullable;
import java.util.List;

/**
 * 带冷却的喷溅（模块类型 tinkerfighter:spilling，替换覆盖的 tconstruct:spilling 词条 JSON 里的匠魂喷溅模块，参数相同）。
 * 玻璃钓鱼竿的喷溅特性也是这个词条。
 * <ul>
 *   <li>命中时流体真的喷到目标身上才开始冷却：5 秒 / 攻击速度（没有攻击速度的工具按 1 算）。</li>
 *   <li>冷却中照常攻击，只是不喷流体；带喷溅的钓鱼竿冷却中甩不出去（见 FluidCooldownEvents）。</li>
 * </ul>
 */
public record SpillingCooldownModule(SpillingModule spilling) implements ModifierModule, MeleeHitModifierHook, MonsterMeleeHitModifierHook.RedirectAfter,
        LauncherHitModifierHook, TooltipModifierHook, ModifierCondition.ConditionalModule<IToolStackView>
{
    private static final AbilityCooldown ABILITY = AbilityCooldown.SPILLING;
    public static final RecordLoadable<SpillingCooldownModule> LOADER = RecordLoadable.create(
            LevelingValue.LOADABLE.directField(module -> module.spilling.level()), ModifierCondition.TOOL_FIELD,
            (level, condition) -> new SpillingCooldownModule(new SpillingModule(level, condition)));
    private static final List<ModuleHook<?>> DEFAULT_HOOKS = HookProvider.<SpillingCooldownModule>defaultHooks(
            ModifierHooks.MELEE_HIT, ModifierHooks.MONSTER_MELEE_HIT, ModifierHooks.LAUNCHER_HIT, ModifierHooks.TOOLTIP);

    @Override
    public RecordLoadable<SpillingCooldownModule> getLoader()
    {
        return LOADER;
    }

    @Override
    public List<ModuleHook<?>> getDefaultHooks()
    {
        return DEFAULT_HOOKS;
    }

    @Override
    public ModifierCondition<IToolStackView> condition()
    {
        return spilling.condition();
    }

    /**
     * 让匠魂喷，流体生效了就开始冷却。会消耗流体时看罐里少没少；不消耗（创造模式）时按匠魂喷之前的模拟判断。
     */
    private void spill(IToolStackView tool, ModifierEntry modifier, LivingEntity attacker, @Nullable Player player, Entity target, @Nullable LivingEntity livingTarget,
                       @Nullable Projectile projectile, Runnable action)
    {
        if (!ABILITY.isReady(attacker))
        {
            return;
        }
        FluidStack before = ToolTankHelper.TANK_HELPER.getFluid(tool);
        boolean consumes = ModifierUtil.consumesResources(player);
        boolean simulated = !consumes && willSpill(tool, modifier, before, attacker, player, target, livingTarget, projectile);
        action.run();
        boolean spilled = consumes ? ToolTankHelper.TANK_HELPER.getFluid(tool).getAmount() < before.getAmount() : simulated;
        if (spilled && !attacker.level().isClientSide)
        {
            ABILITY.start(attacker, ABILITY.ticks(tool));
        }
    }

    private boolean willSpill(IToolStackView tool, ModifierEntry modifier, FluidStack fluid, LivingEntity attacker, @Nullable Player player, Entity target,
                              @Nullable LivingEntity livingTarget, @Nullable Projectile projectile)
    {
        if (fluid.isEmpty() || !spilling.condition().matches(tool, modifier))
        {
            return false;
        }
        FluidEffects effects = FluidEffectManager.INSTANCE.find(fluid.getFluid());
        return effects.hasEntityEffects() && effects.applyToEntity(fluid.copy(), spilling.level().compute(modifier.getEffectiveLevel()),
                FluidEffectContext.builder(attacker.level()).user(attacker, player).projectile(projectile).target(target, livingTarget), FluidAction.SIMULATE) > 0;
    }

    @Override
    public void afterMeleeHit(IToolStackView tool, ModifierEntry modifier, ToolAttackContext context, float damageDealt)
    {
        if (damageDealt > 0 && context.isFullyCharged())
        {
            spill(tool, modifier, context.getAttacker(), context.getPlayerAttacker(), context.getTarget(), context.getLivingTarget(), context.getProjectile(),
                    () -> spilling.afterMeleeHit(tool, modifier, context, damageDealt));
        }
    }

    @Override
    public void onLauncherHitEntity(IToolStackView tool, ModifierEntry modifier, Projectile projectile, LivingEntity attacker, Entity target, @Nullable LivingEntity livingTarget, float damageDealt)
    {
        if (damageDealt > 0)
        {
            spill(tool, modifier, attacker, ModifierUtil.asPlayer(attacker), target, livingTarget, projectile,
                    () -> spilling.onLauncherHitEntity(tool, modifier, projectile, attacker, target, livingTarget, damageDealt));
        }
    }

    @Override
    public void addTooltip(IToolStackView tool, ModifierEntry modifier, @Nullable Player player, List<Component> tooltip, TooltipKey tooltipKey, TooltipFlag tooltipFlag)
    {
        ABILITY.addTooltip(tool, modifier, player, tooltip);
    }
}
