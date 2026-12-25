package com.diacletia.tinkerfighter.content.modifier;

import com.diacletia.tinkerfighter.registry.TFModifiers;
import net.minecraft.network.chat.Component;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.TooltipFlag;
import slimeknights.mantle.client.TooltipKey;
import slimeknights.mantle.data.predicate.damage.DamageSourcePredicate;
import slimeknights.tconstruct.common.TinkerDamageTypes;
import slimeknights.tconstruct.common.TinkerTags;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.armor.ProtectionModifierHook;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.context.EquipmentContext;
import slimeknights.tconstruct.library.tools.helper.ModifierUtil;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;
import slimeknights.tconstruct.library.utils.Util;

import javax.annotation.Nullable;
import java.util.List;

/** 康铜·稳态。有效攻击结算后开启全身共用的保护时间，连续受击只刷新时长。 */
public class SteadyStateModifier extends TFModifier implements ProtectionModifierHook
{
    private static final String UNTIL = "tinkerfighter.steady_state_until";
    private static final int DURATION = 40;
    private static final int PERCENT_PER_LEVEL = 3;

    @Override
    protected void registerHooks(ModuleHookMap.Builder hookBuilder)
    {
        super.registerHooks(hookBuilder);
        hookBuilder.addHook(this, ModifierHooks.PROTECTION);
    }

    public static void afterDamage(LivingEntity victim, DamageSource source)
    {
        // 流血可保留原攻击者，不能靠它持续刷新。环境伤害、自己及同队攻击也不能开启稳态。
        if (!(source.getEntity() instanceof LivingEntity attacker) || attacker == victim || victim.isAlliedTo(attacker)
                || source.is(TinkerDamageTypes.BLEEDING) || source.is(DamageTypes.WITHER)
                || source.is(DamageTypes.ON_FIRE) || source.is(DamageTypes.MAGIC)) return;
        for (var entry : new EquipmentContext(victim).iterateArmor())
        {
            if (entry.modifier().getId().equals(TFModifiers.STEADY_STATE.getId()))
            {
                victim.getPersistentData().putLong(UNTIL, victim.level().getGameTime() + DURATION);
                return;
            }
        }
    }

    @Override
    public float getProtectionModifier(IToolStackView tool, ModifierEntry modifier, EquipmentContext context,
                                       EquipmentSlot slotType, DamageSource source, float protection)
    {
        if (tool.hasTag(TinkerTags.Items.ARMOR) && ModifierUtil.validArmorSlot(tool, slotType)
                && context.getEntity().getPersistentData().getLong(UNTIL) > context.getLevel().getGameTime()
                && DamageSourcePredicate.CAN_PROTECT.matches(source))
        {
            protection += modifier.getEffectiveLevel() * PERCENT_PER_LEVEL / 4f;
        }
        return protection;
    }

    @Override
    public void addTooltip(IToolStackView tool, ModifierEntry modifier, @Nullable Player player,
                           List<Component> tooltip, TooltipKey key, TooltipFlag flag)
    {
        tooltip.add(applyStyle(Component.translatable("modifier.tinkerfighter.steady_state.stat",
                Util.COMMA_FORMAT.format(PERCENT_PER_LEVEL * modifier.getEffectiveLevel()) + "%")));
    }
}
