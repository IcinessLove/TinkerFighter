package com.diacletia.tinkerfighter.content.modifier;

import net.minecraft.network.chat.Component;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.TooltipFlag;
import slimeknights.mantle.client.TooltipKey;
import slimeknights.mantle.data.predicate.damage.DamageSourcePredicate;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.armor.ProtectionModifierHook;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.context.EquipmentContext;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;
import slimeknights.tconstruct.library.utils.Util;

import javax.annotation.Nullable;
import java.util.List;

/** 烈焰之骨·火障：盾牌基底在手持的盾或身穿的层板盔甲上都能生效，着火时每级提供 10% 保护抗性。 */
public class FlameBarrierModifier extends TFModifier implements ProtectionModifierHook
{
    private static final float PROTECTION = 2.5f; // 每点保护减伤 4%

    @Override
    protected void registerHooks(ModuleHookMap.Builder hookBuilder)
    {
        super.registerHooks(hookBuilder);
        hookBuilder.addHook(this, ModifierHooks.PROTECTION);
    }

    @Override
    public float getProtectionModifier(IToolStackView tool, ModifierEntry modifier, EquipmentContext context, EquipmentSlot slotType, DamageSource source, float protection)
    {
        if (DamageSourcePredicate.CAN_PROTECT.matches(source))
        {
            protection += PROTECTION * ConductingModifier.burningLevel(context.getEntity(), modifier);
        }
        return protection;
    }

    @Override
    public void addTooltip(IToolStackView tool, ModifierEntry modifier, @Nullable Player player, List<Component> tooltip, TooltipKey tooltipKey, TooltipFlag tooltipFlag)
    {
        float percent = PROTECTION * 4 * modifier.getEffectiveLevel();
        tooltip.add(applyStyle(Component.translatable("modifier.tinkerfighter.flame_barrier.stat",
                Util.COMMA_FORMAT.format(percent) + "%", Util.COMMA_FORMAT.format(percent / 2) + "%")));
    }
}
