package com.diacletia.tinkerfighter.content.modifier;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.TooltipFlag;
import slimeknights.mantle.client.TooltipKey;
import slimeknights.tconstruct.library.modifiers.Modifier;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.display.TooltipModifierHook;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.item.ranged.ModifiableLauncherItem;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;
import slimeknights.tconstruct.library.tools.stat.ToolStats;

import javax.annotation.Nullable;
import java.util.List;

/**
 * 本模组特性的基类：自带一个提示框钩子，子类覆写 {@link #addTooltip} 即可显示当前数值。
 * 只靠事件实现效果的特性（盔甲全身结算等）直接用这个类做"标记"。
 */
public class TFModifier extends Modifier implements TooltipModifierHook
{
    /** 只放大额外百分比。直接乘攻击力的条件倍率会重复计算劈刀等武器自带的系数。 */
    protected static float emeraldBonusScale(IToolStackView tool)
    {
        return tool.getModifierLevel(slimeknights.tconstruct.tools.data.ModifierIds.emerald) > 0 ? 1.25f : 1f;
    }

    protected static float attackMultiplier(IToolStackView tool)
    {
        float multiplier = tool.getMultiplier(ToolStats.ATTACK_DAMAGE);
        // 匠魂剑、劈刀及弓弩的条件攻击倍率已含绿宝石。只有不支持该属性的发射器会被匠魂跳过。
        if (tool.getItem() instanceof ModifiableLauncherItem && !ToolStats.ATTACK_DAMAGE.supports(tool.getItem()))
            multiplier *= emeraldBonusScale(tool);
        return multiplier;
    }

    @Override
    protected void registerHooks(ModuleHookMap.Builder hookBuilder)
    {
        super.registerHooks(hookBuilder);
        hookBuilder.addHook(this, ModifierHooks.TOOLTIP);
    }

    @Override
    public void addTooltip(IToolStackView tool, ModifierEntry modifier, @Nullable Player player, List<Component> tooltip, TooltipKey tooltipKey, TooltipFlag tooltipFlag) {}
}
