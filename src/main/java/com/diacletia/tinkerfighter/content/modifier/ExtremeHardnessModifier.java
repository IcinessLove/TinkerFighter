package com.diacletia.tinkerfighter.content.modifier;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.TooltipFlag;
import slimeknights.mantle.client.TooltipKey;
import slimeknights.tconstruct.common.TinkerTags;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.build.ToolStatsModifierHook;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.nbt.IToolContext;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;
import slimeknights.tconstruct.library.tools.stat.ModifierStatsBuilder;
import slimeknights.tconstruct.library.tools.stat.ToolStats;
import slimeknights.tconstruct.tools.data.ModifierIds;

import javax.annotation.Nullable;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/** 钨钢【极硬】。弓弩也属于近战武器，优先按发射器处理，不能同时享受锋利加成。 */
public final class ExtremeHardnessModifier extends TFModifier implements ToolStatsModifierHook
{
    private static final float PER_SHARPNESS = 0.25f;
    private static final float POWER = 0.6f;
    private static final float DRAW_PENALTY = 0.1f;

    @Override
    protected void registerHooks(ModuleHookMap.Builder hooks)
    {
        super.registerHooks(hooks);
        hooks.addHook(this, ModifierHooks.TOOL_STATS);
    }

    private static float bonus(IToolContext tool, int level)
    {
        // 读取重建时的有效锋利，保留未凑满一级的石英进度，也计入工具自带的等级。
        return PER_SHARPNESS * level * tool.getModifier(ModifierIds.sharpness).getEffectiveLevel();
    }

    @Override
    public void addToolStats(IToolContext tool, ModifierEntry modifier, ModifierStatsBuilder builder)
    {
        int level = modifier.getLevel();
        if (tool.hasTag(TinkerTags.Items.LAUNCHERS))
        {
            ToolStats.PROJECTILE_DAMAGE.add(builder, POWER * level);
            ToolStats.DRAW_SPEED.add(builder, -DRAW_PENALTY * level);
        }
        else if (tool.hasTag(TinkerTags.Items.MELEE_WEAPON))
        {
            // 与匠魂锋利使用同一个加算区，后续倍率由工具属性系统统一结算。
            ToolStats.ATTACK_DAMAGE.add(builder, bonus(tool, level));
        }
    }

    private static String format(float value)
    {
        return BigDecimal.valueOf(value).setScale(3, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
    }

    @Override
    public void addTooltip(IToolStackView tool, ModifierEntry modifier, @Nullable Player player, List<Component> tooltip,
                           TooltipKey key, TooltipFlag flag)
    {
        if (!key.isShiftOrUnknown()) return;
        int level = modifier.getLevel();
        if (tool.hasTag(TinkerTags.Items.LAUNCHERS))
        {
            tooltip.add(applyStyle(Component.translatable("modifier.tinkerfighter.extreme_hardness.ranged_stat",
                    format(POWER * level), format(DRAW_PENALTY * level))));
        }
        else if (tool.hasTag(TinkerTags.Items.MELEE_WEAPON))
        {
            tooltip.add(applyStyle(Component.translatable("modifier.tinkerfighter.extreme_hardness.melee_stat",
                    format(PER_SHARPNESS * level), format(bonus(tool, level)))));
        }
    }
}
