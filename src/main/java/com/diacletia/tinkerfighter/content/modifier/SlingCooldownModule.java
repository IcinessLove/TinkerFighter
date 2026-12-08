package com.diacletia.tinkerfighter.content.modifier;

import com.diacletia.tinkerfighter.library.MobilityAbility;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.phys.Vec3;
import slimeknights.mantle.client.TooltipKey;
import slimeknights.mantle.data.loadable.record.RecordLoadable;
import slimeknights.mantle.data.loadable.record.SingletonLoader;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.display.TooltipModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.interaction.GeneralInteractionModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.interaction.InteractionSource;
import slimeknights.tconstruct.library.modifiers.hook.interaction.KeybindInteractModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.special.sling.SlingLaunchModifierHook;
import slimeknights.tconstruct.library.modifiers.modules.ModifierModule;
import slimeknights.tconstruct.library.module.HookProvider;
import slimeknights.tconstruct.library.module.ModuleHook;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;

import javax.annotation.Nullable;
import java.util.List;

/**
 * 重击、腾跃、飞跃、折跃的冷却（模块类型 tinkerfighter:sling_cooldown），放在匠魂这几个词条 JSON 里、排在弹弓模块前面。
 * 哪个技能、冷却多久由所在词条决定（见 {@link MobilityAbility}）。
 * <ul>
 *   <li>成功弹出（匠魂调用弹出后钩子）时开始冷却，没打中、没找到落点不算。</li>
 *   <li>冷却中右键直接吞掉这次右键，不开始蓄力；头盔快捷键同理。</li>
 * </ul>
 */
public enum SlingCooldownModule implements ModifierModule, GeneralInteractionModifierHook, KeybindInteractModifierHook, SlingLaunchModifierHook, TooltipModifierHook
{
    INSTANCE;

    public static final RecordLoadable<SlingCooldownModule> LOADER = new SingletonLoader<>(INSTANCE);
    private static final List<ModuleHook<?>> DEFAULT_HOOKS = HookProvider.<SlingCooldownModule>defaultHooks(
            ModifierHooks.GENERAL_INTERACT, ModifierHooks.ARMOR_INTERACT, ModifierHooks.SLING_LAUNCH, ModifierHooks.TOOLTIP);

    @Override
    public RecordLoadable<SlingCooldownModule> getLoader()
    {
        return LOADER;
    }

    @Override
    public List<ModuleHook<?>> getDefaultHooks()
    {
        return DEFAULT_HOOKS;
    }

    private static boolean coolingDown(IToolStackView tool, ModifierEntry modifier, LivingEntity entity)
    {
        MobilityAbility ability = MobilityAbility.byId(modifier.getId());
        return ability != null && !tool.isBroken() && !ability.isReady(entity);
    }

    /** 同一词条里匠魂只认第一个"消耗了这次右键"的模块，所以冷却中返回 CONSUME，弹弓模块就不会开始蓄力 */
    @Override
    public InteractionResult onToolUse(IToolStackView tool, ModifierEntry modifier, Player player, InteractionHand hand, InteractionSource source)
    {
        return source == InteractionSource.RIGHT_CLICK && coolingDown(tool, modifier, player) ? InteractionResult.CONSUME : InteractionResult.PASS;
    }

    @Override
    public boolean startInteract(IToolStackView tool, ModifierEntry modifier, Player player, EquipmentSlot slot, TooltipKey keyModifier)
    {
        return keyModifier == TooltipKey.NORMAL && coolingDown(tool, modifier, player);
    }

    /** 工具上每个词条都会收到任何一次弹出，只处理自己这个技能的 */
    @Override
    public void afterSlingLaunch(IToolStackView tool, ModifierEntry modifier, LivingEntity holder, LivingEntity target, ModifierEntry slingSource, float force, float multiplier, Vec3 angle)
    {
        MobilityAbility ability = MobilityAbility.byId(modifier.getId());
        if (ability != null && slingSource.getId().equals(modifier.getId()) && !holder.level().isClientSide)
        {
            ability.start(holder, ability.ticks(tool));
        }
    }

    @Override
    public void addTooltip(IToolStackView tool, ModifierEntry modifier, @Nullable Player player, List<Component> tooltip, TooltipKey tooltipKey, TooltipFlag tooltipFlag)
    {
        MobilityAbility ability = MobilityAbility.byId(modifier.getId());
        if (ability != null)
        {
            ability.addTooltip(tool, modifier, player, tooltip);
        }
    }
}
