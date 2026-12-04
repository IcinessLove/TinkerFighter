package com.diacletia.tinkerfighter.content.modifier;

import com.diacletia.tinkerfighter.library.TFUtil;
import com.diacletia.tinkerfighter.registry.TFModifiers;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.TooltipFlag;
import slimeknights.mantle.client.TooltipKey;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;

import javax.annotation.Nullable;
import java.util.List;
import java.util.UUID;

/**
 * 大地之行（大地黏液草绳·黏液靴绑带）：连续疾跑的 3 秒内移速线性升到 +(10 + 5 × 等级)%，疾跑一中断就清零。
 * <p>
 * 服务端记疾跑时长，按 1% 取整更新临时移速修饰（减少同步包），修饰随原版属性同步到客户端。
 */
public class EarthStrideModifier extends TFModifier
{
    public static final int RAMP_TICKS = 3 * 20;
    public static final float BASE = 0.10f;
    public static final float PER_LEVEL = 0.05f;
    public static final UUID MODIFIER_ID = UUID.fromString("9e4a7d21-6c3b-4f05-a8e2-1b5d9c7f3a64");
    private static final String SPRINT_TICKS = "tinkerfighter.earth_stride_ticks";

    @Override
    public void addTooltip(IToolStackView tool, ModifierEntry modifier, @Nullable Player player, List<Component> tooltip, TooltipKey key, TooltipFlag flag)
    {
        tooltip.add(modifier.getModifier().applyStyle(Component.translatable("modifier.tinkerfighter.earth_stride.stat", Math.round(maxBonus(modifier.getLevel()) * 100))));
    }

    public static double maxBonus(int level)
    {
        return level > 0 ? BASE + PER_LEVEL * level : 0;
    }

    /** 疾跑 ticks 刻后的移速加成，按 1% 取整 */
    public static double bonus(int level, int ticks)
    {
        if (level <= 0 || ticks <= 0)
        {
            return 0;
        }
        return Math.round(maxBonus(level) * Math.min(ticks, RAMP_TICKS) / RAMP_TICKS * 100) / 100.0;
    }

    /** 玩家每 tick（服务端） */
    public static void onPlayerTick(Player player)
    {
        int level = TFUtil.armorLevel(player, EquipmentSlot.FEET, TFModifiers.EARTH_STRIDE.getId());
        CompoundTag data = player.getPersistentData();
        int ticks = level > 0 && player.isSprinting() ? Math.min(RAMP_TICKS, data.getInt(SPRINT_TICKS) + 1) : 0;
        if (ticks > 0)
        {
            data.putInt(SPRINT_TICKS, ticks);
        }
        else
        {
            data.remove(SPRINT_TICKS);
        }
        TFUtil.setTransientModifier(player, Attributes.MOVEMENT_SPEED, MODIFIER_ID, "tinkerfighter.earth_stride", bonus(level, ticks), AttributeModifier.Operation.MULTIPLY_BASE);
    }
}
