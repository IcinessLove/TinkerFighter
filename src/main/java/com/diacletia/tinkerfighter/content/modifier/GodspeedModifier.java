package com.diacletia.tinkerfighter.content.modifier;

import com.diacletia.tinkerfighter.library.TFUtil;
import com.diacletia.tinkerfighter.registry.TFModifiers;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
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
 * 神行（锁链·黏液靴绑带）：骑乘的生物移速 +(10 + 10 × 等级)%（马、猪、炽足兽、骆驼等用移速属性的坐骑；船和矿车不是生物）。
 * <p>
 * 服务端每 tick 给有乘客的生物结算一个临时移速修饰（取乘客里最高的等级），没有乘客或乘客脱下靴子后移除。
 * 坐骑由骑手的客户端模拟移动，修饰会随原版属性同步发给客户端。
 */
public class GodspeedModifier extends TFModifier
{
    public static final float BASE = 0.10f;
    public static final float PER_LEVEL = 0.10f;
    public static final UUID MODIFIER_ID = UUID.fromString("5b0f3c6e-2a8d-4f71-b9c4-7e1d6a2f8c35");

    @Override
    public void addTooltip(IToolStackView tool, ModifierEntry modifier, @Nullable Player player, List<Component> tooltip, TooltipKey key, TooltipFlag flag)
    {
        tooltip.add(modifier.getModifier().applyStyle(Component.translatable("modifier.tinkerfighter.godspeed.stat", Math.round(bonus(modifier.getLevel()) * 100))));
    }

    public static double bonus(int level)
    {
        return level > 0 ? BASE + PER_LEVEL * level : 0;
    }

    /** 坐骑每 tick（服务端）：按乘客的靴子更新移速修饰 */
    public static void updateMount(LivingEntity mount)
    {
        AttributeInstance speed = mount.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed == null || (!mount.isVehicle() && speed.getModifier(MODIFIER_ID) == null))
        {
            return;
        }
        int level = 0;
        for (Entity passenger : mount.getPassengers())
        {
            if (passenger instanceof LivingEntity rider)
            {
                level = Math.max(level, TFUtil.armorLevel(rider, EquipmentSlot.FEET, TFModifiers.GODSPEED.getId()));
            }
        }
        TFUtil.setTransientModifier(mount, Attributes.MOVEMENT_SPEED, MODIFIER_ID, "tinkerfighter.godspeed", bonus(level), AttributeModifier.Operation.MULTIPLY_BASE);
    }
}
