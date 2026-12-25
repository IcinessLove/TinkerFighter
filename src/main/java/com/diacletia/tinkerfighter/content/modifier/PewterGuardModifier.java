package com.diacletia.tinkerfighter.content.modifier;

import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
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

/** 白镴·关键保护。按受击前的生命比例计算，吸收生命不参与。 */
public class PewterGuardModifier extends TFModifier implements ProtectionModifierHook
{
    private static final float POINTS_PER_LEVEL = 2f; // 每点保护对应 4%
    private static final float MAX_POINTS = 12f;

    @Override
    protected void registerHooks(ModuleHookMap.Builder hookBuilder)
    {
        super.registerHooks(hookBuilder);
        hookBuilder.addHook(this, ModifierHooks.PROTECTION);
    }

    @Override
    public float getProtectionModifier(IToolStackView tool, ModifierEntry modifier, EquipmentContext context,
                                       EquipmentSlot slotType, DamageSource source, float protection)
    {
        if (!DamageSourcePredicate.CAN_PROTECT.matches(source)) return protection;
        var wearer = context.getEntity();
        float ratio = wearer.getHealth() / wearer.getMaxHealth();
        if (ratio >= 0.75f) return protection;
        float perLevel = POINTS_PER_LEVEL * Mth.clamp((0.75f - ratio) / 0.5f, 0f, 1f);

        // 匠魂逐件调用保护钩子。只在第一件有效白镴上汇总，单独限制本词条的贡献。
        float levels = 0;
        for (var entry : context.iterateArmor())
        {
            if (entry.modifier().getModifier() != this) continue;
            if (levels == 0 && entry.slot() != slotType) return protection;
            levels += entry.modifier().getEffectiveLevel();
        }
        return protection + Math.min(MAX_POINTS, perLevel * levels);
    }

    @Override
    public void addTooltip(IToolStackView tool, ModifierEntry modifier, @Nullable Player player,
                           List<Component> tooltip, TooltipKey key, TooltipFlag flag)
    {
        float max = Math.min(MAX_POINTS, POINTS_PER_LEVEL * modifier.getEffectiveLevel());
        tooltip.add(applyStyle(Component.translatable("modifier.tinkerfighter.pewter_guard.stat",
                Util.COMMA_FORMAT.format(4 * max) + "%")));
    }
}
