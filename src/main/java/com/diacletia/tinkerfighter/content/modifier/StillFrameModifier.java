package com.diacletia.tinkerfighter.content.modifier;

import com.diacletia.tinkerfighter.library.TFUtil;
import com.diacletia.tinkerfighter.registry.TFModifiers;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.TooltipFlag;
import slimeknights.mantle.client.TooltipKey;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.build.ToolStatsModifierHook;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.nbt.IToolContext;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;
import slimeknights.tconstruct.library.tools.stat.ModifierStatsBuilder;
import slimeknights.tconstruct.library.tools.stat.ToolStats;

import javax.annotation.Nullable;
import java.util.List;

/**
 * 定格（琥珀·黏液装备）：本件 +(1 + mdl) 护甲值（不加韧性、击退抗性）；
 * 穿戴者受到的生命恢复 × (1 - (10% + 10% × mdl))，每件按自己的等级算，多件之间相乘。
 * 减疗作用于一切经过 heal() 的回血（自然回血、生命恢复、治疗药水、吸血），伤害吸收不受影响。
 */
public class StillFrameModifier extends TFModifier implements ToolStatsModifierHook
{
    @Override
    protected void registerHooks(ModuleHookMap.Builder hookBuilder)
    {
        super.registerHooks(hookBuilder);
        hookBuilder.addHook(this, ModifierHooks.TOOL_STATS);
    }

    @Override
    public void addToolStats(IToolContext context, ModifierEntry modifier, ModifierStatsBuilder builder)
    {
        ToolStats.ARMOR.add(builder, 1 + modifier.getLevel());
    }

    @Override
    public void addTooltip(IToolStackView tool, ModifierEntry modifier, @Nullable Player player, List<Component> tooltip, TooltipKey key, TooltipFlag flag)
    {
        tooltip.add(modifier.getModifier().applyStyle(Component.translatable("modifier.tinkerfighter.still_frame.stat",
                Math.round((1 - healMultiplier(modifier.getLevel())) * 100))));
    }

    /** 一件的生命恢复倍率 */
    public static float healMultiplier(int level)
    {
        return Math.max(0, 1 - (0.1f + 0.1f * level));
    }

    /** 全身的生命恢复倍率（各件相乘） */
    public static float healMultiplier(LivingEntity entity)
    {
        float multiplier = 1;
        for (int level : TFUtil.armorLevels(entity, TFModifiers.STILL_FRAME.getId()))
        {
            multiplier *= healMultiplier(level);
        }
        return multiplier;
    }
}
