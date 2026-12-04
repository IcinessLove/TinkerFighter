package com.diacletia.tinkerfighter.content.modifier;

import com.diacletia.tinkerfighter.registry.TFModifiers;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import slimeknights.mantle.client.TooltipKey;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.tools.helper.ModifierUtil;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;

import javax.annotation.Nullable;
import java.util.List;

/**
 * 省力（蕨编束·手柄 / 绑定结）：用这件工具挖掘方块、近战攻击时，这些操作的饥饿消耗 -15% × mdl（最多 -60%）。
 * 原版挖一块消耗 0.005、近战一次 0.1 饥饿度；在动作发生前先退还相应的比例。不影响疾跑、跳跃、自然回血。
 */
public class EffortlessModifier extends TFModifier
{
    /** 原版：破坏一个方块的饥饿消耗 */
    public static final float MINING_EXHAUSTION = 0.005f;
    /** 原版：近战攻击一次的饥饿消耗 */
    public static final float ATTACK_EXHAUSTION = 0.1f;

    @Override
    public void addTooltip(IToolStackView tool, ModifierEntry modifier, @Nullable Player player, List<Component> tooltip, TooltipKey key, TooltipFlag flag)
    {
        tooltip.add(modifier.getModifier().applyStyle(Component.translatable("modifier.tinkerfighter.effortless.stat", Math.round(reduction(modifier.getLevel()) * 100))));
    }

    public static float reduction(int level)
    {
        return Math.min(0.6f, 0.15f * level);
    }

    /** 主手工具有省力时，提前退还这次动作的一部分饥饿消耗 */
    public static void refund(Player player, float exhaustion)
    {
        if (player.level().isClientSide || player.getAbilities().invulnerable)
        {
            return;
        }
        ItemStack tool = player.getMainHandItem();
        int level = ModifierUtil.getModifierLevel(tool, TFModifiers.EFFORTLESS.getId());
        if (level > 0)
        {
            player.getFoodData().addExhaustion(-exhaustion * reduction(level));
        }
    }
}
