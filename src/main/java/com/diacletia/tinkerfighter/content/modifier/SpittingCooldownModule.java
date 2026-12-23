package com.diacletia.tinkerfighter.content.modifier;

import com.diacletia.tinkerfighter.library.AbilityCooldown;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import slimeknights.mantle.client.TooltipKey;
import slimeknights.mantle.data.loadable.record.RecordLoadable;
import slimeknights.tconstruct.library.json.LevelingInt;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.display.TooltipModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.interaction.GeneralInteractionModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.interaction.InteractionSource;
import slimeknights.tconstruct.library.modifiers.hook.interaction.InventoryTickModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.interaction.KeybindInteractModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.ranged.ProjectileLaunchModifierHook;
import slimeknights.tconstruct.library.modifiers.modules.ModifierModule;
import slimeknights.tconstruct.library.module.HookProvider;
import slimeknights.tconstruct.library.module.ModuleHook;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;
import slimeknights.tconstruct.library.tools.nbt.ModDataNBT;
import slimeknights.tconstruct.tools.entity.FluidEffectProjectile;
import slimeknights.tconstruct.tools.modules.interaction.SpittingModule;

import javax.annotation.Nullable;
import java.util.List;

/**
 * 带冷却的喷洒（模块类型 tinkerfighter:spitting，替换覆盖的 tconstruct:spitting 词条 JSON 里的匠魂喷洒模块，参数相同）。
 * 喷的逻辑全交给匠魂的模块，这里只在前后把关：
 * <ul>
 *   <li>真的喷出了流体弹时开始冷却：5 秒 / 拉弓速度（没有拉弓速度的工具、头盔按 1 算）。
 *       匠魂每喷出一发都会调用工具词条的发射钩子，借此知道这次有没有喷出来（蓄力太短、流体不够时不喷，也不进冷却）。</li>
 *   <li>冷却中右键 / 头盔快捷键不开始蓄力（右键让给别的词条）。</li>
 * </ul>
 */
public record SpittingCooldownModule(SpittingModule spitting) implements ModifierModule, GeneralInteractionModifierHook, KeybindInteractModifierHook,
        InventoryTickModifierHook, ProjectileLaunchModifierHook, TooltipModifierHook
{
    private static final AbilityCooldown ABILITY = AbilityCooldown.SPITTING;
    public static final RecordLoadable<SpittingCooldownModule> LOADER = RecordLoadable.create(
            LevelingInt.LOADABLE.requiredField("shots", module -> module.spitting.shots()),
            shots -> new SpittingCooldownModule(new SpittingModule(shots)));
    private static final List<ModuleHook<?>> DEFAULT_HOOKS = HookProvider.<SpittingCooldownModule>defaultHooks(
            ModifierHooks.GENERAL_INTERACT, ModifierHooks.ARMOR_INTERACT, ModifierHooks.INVENTORY_TICK, ModifierHooks.PROJECTILE_LAUNCH, ModifierHooks.TOOLTIP);

    /* 正在替匠魂喷的那一次（只在服务端线程上，喷完就复位）：期间发射的流体弹算作喷出 */
    private static boolean capturing;
    private static boolean captured;

    @Override
    public RecordLoadable<SpittingCooldownModule> getLoader()
    {
        return LOADER;
    }

    @Override
    public List<ModuleHook<?>> getDefaultHooks()
    {
        return DEFAULT_HOOKS;
    }

    /** 让匠魂喷，喷出了流体弹就开始冷却（只在服务端调用） */
    private static void spit(IToolStackView tool, LivingEntity entity, Runnable action)
    {
        capturing = true;
        captured = false;
        try
        {
            action.run();
        }
        finally
        {
            capturing = false;
        }
        if (captured)
        {
            ABILITY.start(entity, ABILITY.ticks(tool));
        }
    }

    @Override
    public void onProjectileLaunch(IToolStackView tool, ModifierEntry modifier, LivingEntity shooter, Projectile projectile, @Nullable AbstractArrow arrow, ModDataNBT persistentData, boolean primary)
    {
        if (capturing && projectile instanceof FluidEffectProjectile && !shooter.level().isClientSide)
        {
            captured = true;
        }
    }

    @Override
    public InteractionResult onToolUse(IToolStackView tool, ModifierEntry modifier, Player player, InteractionHand hand, InteractionSource source)
    {
        if (source == InteractionSource.RIGHT_CLICK && !ABILITY.isReady(player))
        {
            return InteractionResult.PASS;
        }
        return spitting.onToolUse(tool, modifier, player, hand, source);
    }

    @Override
    public int getUseDuration(IToolStackView tool, ModifierEntry modifier)
    {
        return spitting.getUseDuration(tool, modifier);
    }

    @Override
    public UseAnim getUseAction(IToolStackView tool, ModifierEntry modifier)
    {
        return spitting.getUseAction(tool, modifier);
    }

    @Override
    public void onStoppedUsing(IToolStackView tool, ModifierEntry modifier, LivingEntity entity, int timeLeft)
    {
        if (entity.level().isClientSide)
        {
            spitting.onStoppedUsing(tool, modifier, entity, timeLeft);
        }
        // 蓄力途中进入了冷却（别的喷洒工具刚喷过）：这次不喷
        else if (ABILITY.isReady(entity))
        {
            spit(tool, entity, () -> spitting.onStoppedUsing(tool, modifier, entity, timeLeft));
        }
    }

    @Override
    public boolean startInteract(IToolStackView tool, ModifierEntry modifier, Player player, EquipmentSlot slot, TooltipKey keyModifier)
    {
        return ABILITY.isReady(player) && spitting.startInteract(tool, modifier, player, slot, keyModifier);
    }

    /** 头盔：松开快捷键时喷 */
    @Override
    public void stopInteract(IToolStackView tool, ModifierEntry modifier, Player player, EquipmentSlot slot, int chargeTime, ModifierEntry activeModifier)
    {
        if (modifier == activeModifier && chargeTime > 0 && !player.level().isClientSide)
        {
            if (ABILITY.isReady(player))
            {
                spit(tool, player, () -> spitting.stopInteract(tool, modifier, player, slot, chargeTime, activeModifier));
            }
            else
            {
                tool.getPersistentData().remove(modifier.getId());
            }
            return;
        }
        spitting.stopInteract(tool, modifier, player, slot, chargeTime, activeModifier);
    }

    @Override
    public void onInventoryTick(IToolStackView tool, ModifierEntry modifier, Level world, LivingEntity holder, int itemSlot, boolean isSelected, boolean isCorrectSlot, ItemStack stack)
    {
        spitting.onInventoryTick(tool, modifier, world, holder, itemSlot, isSelected, isCorrectSlot, stack);
    }

    @Override
    public void addTooltip(IToolStackView tool, ModifierEntry modifier, @Nullable Player player, List<Component> tooltip, TooltipKey tooltipKey, TooltipFlag tooltipFlag)
    {
        ABILITY.addTooltip(tool, modifier, player, tooltip);
    }
}
