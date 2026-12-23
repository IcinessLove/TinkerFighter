package com.diacletia.tinkerfighter.content.modifier;

import com.diacletia.tinkerfighter.library.AbilityCooldown;
import net.minecraft.network.chat.Component;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.TooltipFlag;
import slimeknights.mantle.client.TooltipKey;
import slimeknights.mantle.data.loadable.record.RecordLoadable;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.armor.ModifyDamageModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.display.TooltipModifierHook;
import slimeknights.tconstruct.library.modifiers.modules.ModifierModule;
import slimeknights.tconstruct.library.modifiers.modules.armor.AdjustDamageModule;
import slimeknights.tconstruct.library.module.HookProvider;
import slimeknights.tconstruct.library.module.ModuleHook;
import slimeknights.tconstruct.library.tools.context.EquipmentContext;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;

import javax.annotation.Nullable;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * 坚守（玛玉灵的护甲特性，匠魂 tconstruct:warded）加 5 秒内置冷却（模块类型 tinkerfighter:warded）。
 * 覆盖匠魂的 warded.json，把匠魂的 adjust_damage 模块换成这个模块，参数照抄（减伤公式、满血条件、伤害类型都不变）。
 * <ul>
 *   <li>这次伤害真的被坚守减少了才算触发，按玩家（实体）开始冷却，见 {@link AbilityCooldown#WARDED}。</li>
 *   <li>冷却中所有带坚守的盔甲都不减伤；换上别的坚守装备不会刷新冷却，也不会绕过冷却。</li>
 *   <li>同一段伤害里的几件盔甲各自结算，速振的下一段重新检查冷却。</li>
 * </ul>
 */
public record WardedCooldownModule(AdjustDamageModule damage) implements ModifierModule, ModifyDamageModifierHook, TooltipModifierHook
{
    public static final RecordLoadable<WardedCooldownModule> LOADER = RecordLoadable.create(
            AdjustDamageModule.LOADER.directField(WardedCooldownModule::damage), WardedCooldownModule::new);
    private static final List<ModuleHook<?>> DEFAULT_HOOKS = HookProvider.<WardedCooldownModule>defaultHooks(
            ModifierHooks.MODIFY_DAMAGE, ModifierHooks.TOOLTIP);

    /** 匠魂为每次 LivingDamageEvent 新建一个上下文，同一段伤害的各件装备共用它。 */
    private static final Map<EquipmentContext, Trigger> TRIGGERS = new WeakHashMap<>();

    private record Trigger(long tick, DamageSource source) {}

    @Override
    public RecordLoadable<WardedCooldownModule> getLoader()
    {
        return LOADER;
    }

    @Override
    public List<ModuleHook<?>> getDefaultHooks()
    {
        return DEFAULT_HOOKS;
    }

    @Override
    public float modifyDamageTaken(IToolStackView tool, ModifierEntry modifier, EquipmentContext context, EquipmentSlot slotType, DamageSource source, float amount, boolean isDirectDamage)
    {
        LivingEntity entity = context.getEntity();
        AbilityCooldown ability = AbilityCooldown.WARDED;
        boolean ready = ability.isReady(entity);
        if (!ready)
        {
            Trigger trigger = TRIGGERS.get(context);
            if (trigger == null || trigger.source != source || trigger.tick != entity.level().getGameTime())
            {
                return amount;
            }
        }
        float result = damage.modifyDamageTaken(tool, modifier, context, slotType, source, amount, isDirectDamage);
        if (ready && result < amount && !entity.level().isClientSide)
        {
            ability.start(entity, ability.ticks(tool));
            TRIGGERS.put(context, new Trigger(entity.level().getGameTime(), source));
        }
        return result;
    }

    @Override
    public void addTooltip(IToolStackView tool, ModifierEntry modifier, @Nullable Player player, List<Component> tooltip, TooltipKey tooltipKey, TooltipFlag tooltipFlag)
    {
        damage.addTooltip(tool, modifier, player, tooltip, tooltipKey, tooltipFlag);
        AbilityCooldown.WARDED.addTooltip(tool, modifier, player, tooltip);
    }
}
