package com.diacletia.tinkerfighter.content.modifier;

import slimeknights.tconstruct.common.TinkerTags;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.build.ToolStatsModifierHook;
import slimeknights.tconstruct.library.tools.stat.ModifierStatsBuilder;
import slimeknights.tconstruct.library.modifiers.hook.build.VolatileDataModifierHook;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.SlotType;
import slimeknights.tconstruct.library.tools.nbt.IToolContext;
import slimeknights.tconstruct.library.tools.nbt.ToolDataNBT;
import slimeknights.tconstruct.library.tools.stat.ToolStats;

/**
 * 硬化（覆土钢），每级：
 * 近战/挖掘：-1 升级槽，头部 +0.5 攻击力、+0.5 挖掘速度；
 * 远程：-1 升级槽，+0.25 弹射物力量；
 * 护甲：-1 防御槽，+0.5 护甲值。
 */
public class HardeningModifier extends TFModifier implements VolatileDataModifierHook, ToolStatsModifierHook
{
    @Override
    protected void registerHooks(ModuleHookMap.Builder hookBuilder)
    {
        super.registerHooks(hookBuilder);
        hookBuilder.addHook(this, ModifierHooks.VOLATILE_DATA, ModifierHooks.TOOL_STATS);
    }

    @Override
    public void addVolatileData(IToolContext context, ModifierEntry modifier, ToolDataNBT volatileData)
    {
        if (context.hasTag(TinkerTags.Items.ARMOR))
        {
            volatileData.addSlots(SlotType.DEFENSE, -modifier.getLevel());
        }
        else
        {
            volatileData.addSlots(SlotType.UPGRADE, -modifier.getLevel());
        }
    }

    @Override
    public void addToolStats(IToolContext context, ModifierEntry modifier, ModifierStatsBuilder builder)
    {
        int level = modifier.getLevel();
        if (context.hasTag(TinkerTags.Items.ARMOR))
        {
            ToolStats.ARMOR.add(builder, 0.5 * level);
        }
        else if (context.hasTag(TinkerTags.Items.LAUNCHERS))
        {
            ToolStats.PROJECTILE_DAMAGE.add(builder, 0.25 * level);
        }
        else
        {
            ToolStats.ATTACK_DAMAGE.add(builder, 0.5 * level);
            ToolStats.MINING_SPEED.add(builder, 0.5 * level);
        }
    }
}
