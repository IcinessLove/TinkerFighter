package com.diacletia.tinkerfighter.content.modifier;

import com.diacletia.tinkerfighter.library.TFUtil;
import com.diacletia.tinkerfighter.registry.TFModifiers;
import net.minecraft.core.BlockPos;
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
 * 后撤步（灵浆草绳·黏液靴绑带）：站在地面上主动后退（按住后退键，斜后方也算）时移速 +(5 + 5 × 等级)%。
 * <p>
 * 原版地面加速度 = 移速 × 0.216 / 方块摩擦³；每 tick 按移动输入把多出来的那部分加速度加到速度上，稳态速度正好按比例变大。
 * 只在客户端生效（玩家移动由客户端模拟）。
 */
public class BackstepModifier extends TFModifier
{
    public static final float BASE = 0.05f;
    public static final float PER_LEVEL = 0.05f;

    @Override
    public void addTooltip(IToolStackView tool, ModifierEntry modifier, @Nullable Player player, List<Component> tooltip, TooltipKey key, TooltipFlag flag)
    {
        tooltip.add(modifier.getModifier().applyStyle(Component.translatable("modifier.tinkerfighter.backstep.stat", Math.round(bonus(modifier.getLevel()) * 100))));
    }

    public static float bonus(int level)
    {
        return level > 0 ? BASE + PER_LEVEL * level : 0;
    }

    /** 原版的地面加速度（LivingEntity.getFrictionInfluencedSpeed） */
    public static float groundAcceleration(Player player)
    {
        BlockPos below = BlockPos.containing(player.getX(), player.getBoundingBox().minY - 0.5000001, player.getZ());
        float friction = player.level().getBlockState(below).getFriction(player.level(), below, player);
        return player.getSpeed() * (0.21600002f / (friction * friction * friction));
    }

    /** 玩家 tick 结束时调用；返回是否加了速度 */
    public static boolean applyBackstep(Player player)
    {
        int level = TFUtil.armorLevel(player, EquipmentSlot.FEET, TFModifiers.BACKSTEP.getId());
        if (level <= 0 || !player.onGround() || player.zza >= 0 || player.isPassenger() || player.getAbilities().flying || player.isInWater() || player.isInLava())
        {
            return false;
        }
        player.moveRelative(groundAcceleration(player) * bonus(level), new Vec3(player.xxa, 0, player.zza));
        return true;
    }
}
