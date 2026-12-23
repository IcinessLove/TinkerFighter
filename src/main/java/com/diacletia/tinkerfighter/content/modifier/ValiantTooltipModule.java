package com.diacletia.tinkerfighter.content.modifier;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.TooltipFlag;
import slimeknights.mantle.client.TooltipKey;
import slimeknights.mantle.data.loadable.record.RecordLoadable;
import slimeknights.mantle.data.loadable.record.SingletonLoader;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.display.TooltipModifierHook;
import slimeknights.tconstruct.library.modifiers.modules.ModifierModule;
import slimeknights.tconstruct.library.module.HookProvider;
import slimeknights.tconstruct.library.module.ModuleHook;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;
import slimeknights.tconstruct.library.tools.stat.ToolStats;
import slimeknights.tconstruct.library.utils.Util;
import slimeknights.tconstruct.tools.data.ModifierIds;

import javax.annotation.Nullable;
import java.util.List;

/** 勇烈的目标韧性在查看工具时未知，保留为变量，其他因子按当前工具计算。 */
public enum ValiantTooltipModule implements ModifierModule, TooltipModifierHook
{
    INSTANCE;

    public static final RecordLoadable<ValiantTooltipModule> LOADER = new SingletonLoader<>(INSTANCE);
    private static final List<ModuleHook<?>> HOOKS = HookProvider.<ValiantTooltipModule>defaultHooks(ModifierHooks.TOOLTIP);
    private static final String PREFIX = "modifier.tinkerfighter.valiant.";

    @Override
    public RecordLoadable<ValiantTooltipModule> getLoader()
    {
        return LOADER;
    }

    @Override
    public List<ModuleHook<?>> getDefaultHooks()
    {
        return HOOKS;
    }

    @Override
    public void addTooltip(IToolStackView tool, ModifierEntry entry, @Nullable Player player, List<Component> tooltip,
                           TooltipKey key, TooltipFlag flag)
    {
        if (!key.isShiftOrUnknown()) return;
        boolean melee = ToolStats.ATTACK_DAMAGE.supports(tool.getItem());
        boolean ranged = ToolStats.PROJECTILE_DAMAGE.supports(tool.getItem());
        if (!melee && !ranged) return;

        var modifier = entry.getModifier();
        float level = entry.getEffectiveLevel();
        if (melee)
        {
            // 与 valiant.json 中的 $multiplier 一致。绿宝石的 ×1.25 已包含在条件伤害系数中。
            float factor = 2.8f * level * tool.getMultiplier(ToolStats.ATTACK_DAMAGE);
            tooltip.add(modifier.applyStyle(Component.translatable(PREFIX + "melee", Util.COMMA_FORMAT.format(factor))));
        }
        if (ranged)
        {
            float factor = 1.4f * level * tool.getMultiplier(ToolStats.PROJECTILE_DAMAGE);
            tooltip.add(modifier.applyStyle(Component.translatable(PREFIX + "power", Util.COMMA_FORMAT.format(factor))));
        }
        boolean emerald = melee && tool.getModifierLevel(ModifierIds.emerald) > 0;
        tooltip.add(Component.translatable(PREFIX + (emerald ? "toughness_emerald" : "toughness"))
                .withStyle(net.minecraft.ChatFormatting.GRAY));
    }
}
