package com.diacletia.tinkerfighter.content.modifier;

import com.diacletia.tinkerfighter.library.AbilityCooldown;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.TooltipFlag;
import net.minecraftforge.common.ToolActions;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler.FluidAction;
import slimeknights.mantle.client.TooltipKey;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.fluid.FluidEffectContext;
import slimeknights.tconstruct.library.modifiers.fluid.FluidEffectManager;
import slimeknights.tconstruct.library.modifiers.fluid.FluidEffects;
import slimeknights.tconstruct.library.modifiers.hook.display.TooltipModifierHook;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.capability.fluid.ToolTankHelper;
import slimeknights.tconstruct.library.tools.context.EquipmentContext;
import slimeknights.tconstruct.library.tools.helper.ModifierUtil;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;
import slimeknights.tconstruct.library.utils.Util;
import slimeknights.tconstruct.tools.modifiers.ability.fluid.WettingModifier;

import javax.annotation.Nullable;
import java.util.List;

/**
 * 本模组的润湿（tinkerfighter:wetting）：和匠魂的润湿一样，受伤时有几率用储罐里的流体打湿自己（每级 25%，格挡中的盾牌翻倍），
 * 打湿成功后进入 5 秒内置冷却，冷却中不触发。
 * 匠魂的润湿是代码词条，没法往 JSON 里加冷却，所以覆盖了匠魂润湿的强化 / 拆解配方，改成产出这个词条（见 data/tconstruct/recipes）。
 * 已经装着匠魂润湿的旧装备不受影响。
 */
public class CooledWettingModifier extends WettingModifier implements TooltipModifierHook
{
    private static final AbilityCooldown ABILITY = AbilityCooldown.WETTING;

    @Override
    protected void registerHooks(ModuleHookMap.Builder hookBuilder)
    {
        super.registerHooks(hookBuilder);
        hookBuilder.addHook(this, ModifierHooks.TOOLTIP);
    }

    @Override
    public float modifyDamageTaken(IToolStackView tool, ModifierEntry modifier, EquipmentContext context, EquipmentSlot slotType, DamageSource source, float amount, boolean isDirectDamage)
    {
        LivingEntity self = context.getEntity();
        if (!source.is(DamageTypeTags.BYPASSES_EFFECTS) && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) && source.getEntity() != self
                && ABILITY.isReady(self) && wet(tool, modifier, self, slotType, source))
        {
            ABILITY.start(self, ABILITY.ticks(tool));
        }
        return amount;
    }

    /** 匠魂润湿打湿自己的逻辑（UseFluidOnHitModifier#useFluid），返回流体有没有生效 */
    private boolean wet(IToolStackView tool, ModifierEntry modifier, LivingEntity self, EquipmentSlot slotType, DamageSource source)
    {
        float level = modifier.getEffectiveLevel();
        if (isBlocking(tool, slotType, self))
        {
            level *= 2;
        }
        if (self.getRandom().nextFloat() >= 0.25f * level)
        {
            return false;
        }
        FluidStack fluid = ToolTankHelper.TANK_HELPER.getFluid(tool);
        if (fluid.isEmpty())
        {
            return false;
        }
        FluidEffects effects = FluidEffectManager.INSTANCE.find(fluid.getFluid());
        if (!effects.hasEffects())
        {
            return false;
        }
        Player player = self instanceof Player p ? p : null;
        FluidEffectContext.Entity fluidContext = createContext(self, player, source.getEntity());
        int consumed = effects.applyToEntity(fluid, 1, fluidContext, FluidAction.EXECUTE);
        if (consumed <= 0)
        {
            return false;
        }
        spawnParticles(fluidContext.getTarget(), fluid);
        if (ModifierUtil.consumesResources(player))
        {
            fluid.shrink(consumed);
            ToolTankHelper.TANK_HELPER.setFluid(tool, fluid);
        }
        return true;
    }

    /** 和匠魂反击类词条一样：盾牌举起 5 刻以上才算格挡 */
    private static boolean isBlocking(IToolStackView tool, EquipmentSlot slotType, LivingEntity holder)
    {
        return slotType.getType() == EquipmentSlot.Type.HAND && holder.isUsingItem() && Util.getSlotType(holder.getUsedItemHand()) == slotType
                && ModifierUtil.canPerformAction(tool, ToolActions.SHIELD_BLOCK)
                && holder.getItemBySlot(slotType).getUseDuration() - holder.getUseItemRemainingTicks() >= 5;
    }

    @Override
    public void addTooltip(IToolStackView tool, ModifierEntry modifier, @Nullable Player player, List<Component> tooltip, TooltipKey tooltipKey, TooltipFlag tooltipFlag)
    {
        ABILITY.addTooltip(tool, modifier, player, tooltip);
    }
}
