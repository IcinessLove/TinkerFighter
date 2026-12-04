package com.diacletia.tinkerfighter.content.modifier;

import com.diacletia.tinkerfighter.library.TFUtil;
import com.diacletia.tinkerfighter.registry.TFModifiers;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.phys.Vec3;
import slimeknights.mantle.client.TooltipKey;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;

import javax.annotation.Nullable;
import java.util.List;

/**
 * 太空步（碧空粘液草绳·黏液靴绑带）：下落时（离地且竖直速度向下）空中水平操控的加速度 +(20 + 15 × 等级)%。
 * <p>
 * 原版玩家在空中的加速度是 0.02（疾跑时 0.026），每 tick 按当前的移动输入把多出来的那部分加速度加到速度上，
 * 下一 tick 和原版加速度一起结算，稳态速度正好按比例变大。
 * 玩家移动由客户端模拟，只在客户端生效（服务端的玩家没有移动输入）。鞘翅滑翔、创造飞行、水中、攀爬、骑乘时不生效。
 */
public class MoonwalkModifier extends TFModifier
{
    public static final float BASE = 0.20f;
    public static final float PER_LEVEL = 0.15f;

    @Override
    public void addTooltip(IToolStackView tool, ModifierEntry modifier, @Nullable Player player, List<Component> tooltip, TooltipKey key, TooltipFlag flag)
    {
        tooltip.add(modifier.getModifier().applyStyle(Component.translatable("modifier.tinkerfighter.moonwalk.stat", Math.round(bonus(modifier.getLevel()) * 100))));
    }

    public static float bonus(int level)
    {
        return level > 0 ? BASE + PER_LEVEL * level : 0;
    }

    /** 原版玩家（非飞行）的空中加速度 */
    public static float airAcceleration(Player player)
    {
        return player.isSprinting() ? 0.025999999f : 0.02f;
    }

    /** 玩家 tick 结束时调用；返回是否加了速度 */
    public static boolean applyAirControl(Player player)
    {
        int level = TFUtil.armorLevel(player, EquipmentSlot.FEET, TFModifiers.MOONWALK.getId());
        if (level <= 0 || player.onGround() || player.getDeltaMovement().y >= 0 || player.getAbilities().flying || player.isFallFlying()
                || player.isPassenger() || player.isInWater() || player.isInLava() || player.onClimbable() || player.isSpectator())
        {
            return false;
        }
        Vec3 input = new Vec3(player.xxa, 0, player.zza);
        if (input.lengthSqr() < 1.0E-7)
        {
            return false;
        }
        player.moveRelative(airAcceleration(player) * bonus(level), input);
        return true;
    }
}
