package com.diacletia.tinkerfighter.content.modifier;

import com.diacletia.tinkerfighter.library.AbilityCooldown;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler.FluidAction;
import slimeknights.mantle.client.TooltipKey;
import slimeknights.mantle.data.loadable.record.RecordLoadable;
import slimeknights.tconstruct.common.TinkerTags;
import slimeknights.tconstruct.library.json.LevelingInt;
import slimeknights.tconstruct.library.json.LevelingValue;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.fluid.FluidEffectContext;
import slimeknights.tconstruct.library.modifiers.fluid.FluidEffectManager;
import slimeknights.tconstruct.library.modifiers.fluid.FluidEffects;
import slimeknights.tconstruct.library.modifiers.hook.armor.EquipmentChangeModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.display.TooltipModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.interaction.GeneralInteractionModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.interaction.InteractionSource;
import slimeknights.tconstruct.library.modifiers.hook.interaction.InventoryTickModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.interaction.KeybindInteractModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.interaction.UsingToolModifierHook;
import slimeknights.tconstruct.library.modifiers.modules.ModifierModule;
import slimeknights.tconstruct.library.module.HookProvider;
import slimeknights.tconstruct.library.module.ModuleHook;
import slimeknights.tconstruct.library.tools.capability.fluid.ToolTankHelper;
import slimeknights.tconstruct.library.tools.context.EquipmentChangeContext;
import slimeknights.tconstruct.library.tools.helper.ModifierUtil;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;
import slimeknights.tconstruct.library.tools.nbt.ModDataNBT;
import slimeknights.tconstruct.tools.modules.interaction.SlurpingModule;

import javax.annotation.Nullable;
import java.util.List;

/**
 * 带冷却的咕噜（模块类型 tinkerfighter:slurping，替换覆盖的 tconstruct:slurping 词条 JSON 里的匠魂咕噜模块，参数相同）。
 * 喝的逻辑全交给匠魂的模块，这里只在前后把关：
 * <ul>
 *   <li>喝完一口、流体真的生效时开始冷却（固定 5 秒）。</li>
 *   <li>冷却中右键 / 头盔快捷键不开始喝（右键让给别的词条）；格挡、拉弓时顺便喝的那一口也不喝。</li>
 * </ul>
 */
public record SlurpingCooldownModule(SlurpingModule slurping) implements ModifierModule, GeneralInteractionModifierHook, UsingToolModifierHook,
        KeybindInteractModifierHook, InventoryTickModifierHook, EquipmentChangeModifierHook, TooltipModifierHook
{
    private static final AbilityCooldown ABILITY = AbilityCooldown.SLURPING;
    public static final RecordLoadable<SlurpingCooldownModule> LOADER = RecordLoadable.create(
            LevelingValue.LOADABLE.requiredField("strength", module -> module.slurping.strength()),
            LevelingInt.LOADABLE.requiredField("duration", module -> module.slurping.duration()),
            (strength, duration) -> new SlurpingCooldownModule(new SlurpingModule(strength, duration)));
    private static final List<ModuleHook<?>> DEFAULT_HOOKS = HookProvider.<SlurpingCooldownModule>defaultHooks(
            ModifierHooks.GENERAL_INTERACT, ModifierHooks.TOOL_USING, ModifierHooks.ARMOR_INTERACT, ModifierHooks.INVENTORY_TICK,
            ModifierHooks.EQUIPMENT_CHANGE, ModifierHooks.TOOLTIP);

    @Override
    public RecordLoadable<SlurpingCooldownModule> getLoader()
    {
        return LOADER;
    }

    @Override
    public List<ModuleHook<?>> getDefaultHooks()
    {
        return DEFAULT_HOOKS;
    }

    /** 罐里的流体喝下去会不会生效（和匠魂喝之前的模拟一样） */
    private boolean willDrink(IToolStackView tool, ModifierEntry modifier, LivingEntity entity)
    {
        FluidStack fluid = ToolTankHelper.TANK_HELPER.getFluid(tool);
        if (fluid.isEmpty())
        {
            return false;
        }
        FluidEffects effects = FluidEffectManager.INSTANCE.find(fluid.getFluid());
        return effects.hasEntityEffects() && effects.applyToEntity(fluid, slurping.strength().compute(modifier),
                FluidEffectContext.builder(entity.level()).user(entity, ModifierUtil.asPlayer(entity)).target(entity), FluidAction.SIMULATE) > 0;
    }

    /** 让匠魂喝完这一口，喝之前判断会生效的话开始冷却 */
    private void drink(IToolStackView tool, ModifierEntry modifier, LivingEntity entity, Runnable finish)
    {
        boolean effective = willDrink(tool, modifier, entity);
        finish.run();
        if (effective && !entity.level().isClientSide)
        {
            ABILITY.start(entity, ABILITY.ticks(tool));
        }
    }

    @Override
    public InteractionResult onToolUse(IToolStackView tool, ModifierEntry modifier, Player player, InteractionHand hand, InteractionSource source)
    {
        if (source == InteractionSource.RIGHT_CLICK && !ABILITY.isReady(player))
        {
            return InteractionResult.PASS;
        }
        return slurping.onToolUse(tool, modifier, player, hand, source);
    }

    @Override
    public int getUseDuration(IToolStackView tool, ModifierEntry modifier)
    {
        return slurping.getUseDuration(tool, modifier);
    }

    @Override
    public UseAnim getUseAction(IToolStackView tool, ModifierEntry modifier)
    {
        return slurping.getUseAction(tool, modifier);
    }

    @Override
    public void onUsingTick(IToolStackView tool, ModifierEntry modifier, LivingEntity entity, int useDuration, int timeLeft, ModifierEntry activeModifier)
    {
        // 正在用别的词条（格挡、拉弓）时顺便喝：开始时打上标记，到时间喝完
        if (modifier != activeModifier)
        {
            int useTime = useDuration - timeLeft;
            if (useTime == 0 && !ABILITY.isReady(entity))
            {
                return;
            }
            if (useTime == slurping.getUseDuration(tool, modifier))
            {
                ModDataNBT data = tool.getPersistentData();
                if (!data.getBoolean(modifier.getId()))
                {
                    // 开始时在冷却中（或者罐里的东西喝了没用），这次不喝
                    return;
                }
                if (!ABILITY.isReady(entity))
                {
                    data.remove(modifier.getId());
                    return;
                }
                drink(tool, modifier, entity, () -> slurping.onUsingTick(tool, modifier, entity, useDuration, timeLeft, activeModifier));
                return;
            }
        }
        slurping.onUsingTick(tool, modifier, entity, useDuration, timeLeft, activeModifier);
    }

    @Override
    public void beforeReleaseUsing(IToolStackView tool, ModifierEntry modifier, LivingEntity entity, int useDuration, int timeLeft, ModifierEntry activeModifier)
    {
        if (useDuration - timeLeft == slurping.getUseDuration(tool, modifier))
        {
            if (!ABILITY.isReady(entity))
            {
                tool.getPersistentData().remove(modifier.getId());
                return;
            }
            drink(tool, modifier, entity, () -> slurping.beforeReleaseUsing(tool, modifier, entity, useDuration, timeLeft, activeModifier));
            return;
        }
        slurping.beforeReleaseUsing(tool, modifier, entity, useDuration, timeLeft, activeModifier);
    }

    @Override
    public boolean startInteract(IToolStackView tool, ModifierEntry modifier, Player player, EquipmentSlot slot, TooltipKey keyModifier)
    {
        return ABILITY.isReady(player) && slurping.startInteract(tool, modifier, player, slot, keyModifier);
    }

    @Override
    public void stopInteract(IToolStackView tool, ModifierEntry modifier, Player player, EquipmentSlot slot)
    {
        slurping.stopInteract(tool, modifier, player, slot);
    }

    /** 头盔：按下快捷键后到时间喝完 */
    @Override
    public void onInventoryTick(IToolStackView tool, ModifierEntry modifier, Level world, LivingEntity holder, int itemSlot, boolean isSelected, boolean isCorrectSlot, ItemStack stack)
    {
        if (isCorrectSlot && tool.hasTag(TinkerTags.Items.WORN_ARMOR))
        {
            ModDataNBT data = tool.getPersistentData();
            int finishTime = data.getInt(modifier.getId());
            if (finishTime > 0 && finishTime - holder.tickCount < 0)
            {
                if (!ABILITY.isReady(holder))
                {
                    data.remove(modifier.getId());
                    return;
                }
                drink(tool, modifier, holder, () -> slurping.onInventoryTick(tool, modifier, world, holder, itemSlot, isSelected, isCorrectSlot, stack));
                return;
            }
        }
        slurping.onInventoryTick(tool, modifier, world, holder, itemSlot, isSelected, isCorrectSlot, stack);
    }

    @Override
    public void onUnequip(IToolStackView tool, ModifierEntry modifier, EquipmentChangeContext context)
    {
        slurping.onUnequip(tool, modifier, context);
    }

    @Override
    public void addTooltip(IToolStackView tool, ModifierEntry modifier, @Nullable Player player, List<Component> tooltip, TooltipKey tooltipKey, TooltipFlag tooltipFlag)
    {
        ABILITY.addTooltip(tool, modifier, player, tooltip);
    }
}
