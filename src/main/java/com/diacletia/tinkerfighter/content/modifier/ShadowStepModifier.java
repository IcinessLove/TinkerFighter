package com.diacletia.tinkerfighter.content.modifier;

import com.diacletia.tinkerfighter.library.TFCooldowns;
import com.diacletia.tinkerfighter.library.TFUtil;
import com.diacletia.tinkerfighter.registry.TFEffects;
import com.diacletia.tinkerfighter.registry.TFModifiers;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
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
 * 影步（末影粘液草绳·黏液靴绑带）：掉出世界底部（低于最低建筑高度，还没开始受虚空伤害）时，
 * 传送回掉落前最后站在地面上的位置，之后冷却 30 + 90 / 等级 秒。
 * <p>
 * 穿着时服务端每 tick 记下站在地面上的位置（带维度）；冷却中、没有记录或记录不在当前维度时不触发。
 */
public class ShadowStepModifier extends TFModifier
{
    public static final float COOLDOWN_BASE_SECONDS = 30;
    public static final float COOLDOWN_SCALE_SECONDS = 90;
    private static final String LAST_GROUND = "tinkerfighter.shadow_step_ground";

    @Override
    public void addTooltip(IToolStackView tool, ModifierEntry modifier, @Nullable Player player, List<Component> tooltip, TooltipKey key, TooltipFlag flag)
    {
        tooltip.add(modifier.getModifier().applyStyle(Component.translatable("modifier.tinkerfighter.shadow_step.stat", String.format("%.0f", cooldownTicks(modifier.getLevel()) / 20f))));
        tooltip.add(TFCooldowns.tooltipLine(player, TFEffects.SHADOW_STEP_COOLDOWN.get(), null));
    }

    public static int cooldownTicks(int level)
    {
        return Math.round((COOLDOWN_BASE_SECONDS + COOLDOWN_SCALE_SECONDS / Math.max(1, level)) * 20);
    }

    /** 记下的最后落脚点；没有或不在当前维度时返回 null */
    @Nullable
    public static Vec3 lastGround(Player player)
    {
        CompoundTag data = player.getPersistentData();
        if (!data.contains(LAST_GROUND))
        {
            return null;
        }
        CompoundTag pos = data.getCompound(LAST_GROUND);
        if (!pos.getString("dimension").equals(player.level().dimension().location().toString()))
        {
            return null;
        }
        return new Vec3(pos.getDouble("x"), pos.getDouble("y"), pos.getDouble("z"));
    }

    /** 玩家每 tick（服务端）；返回这一 tick 是否传送了 */
    public static boolean onPlayerTick(Player player)
    {
        int level = TFUtil.armorLevel(player, EquipmentSlot.FEET, TFModifiers.SHADOW_STEP.getId());
        if (level <= 0)
        {
            return false;
        }
        CompoundTag data = player.getPersistentData();
        if (player.onGround() && !player.isPassenger())
        {
            if (!data.contains(LAST_GROUND))
            {
                data.put(LAST_GROUND, new CompoundTag());
            }
            CompoundTag pos = data.getCompound(LAST_GROUND);
            pos.putDouble("x", player.getX());
            pos.putDouble("y", player.getY());
            pos.putDouble("z", player.getZ());
            pos.putString("dimension", player.level().dimension().location().toString());
            return false;
        }
        if (player.getY() >= player.level().getMinBuildHeight() || !TFCooldowns.isReady(player, TFEffects.SHADOW_STEP_COOLDOWN.get()))
        {
            return false;
        }
        Vec3 target = lastGround(player);
        if (target == null)
        {
            return false;
        }
        player.stopRiding();
        if (player instanceof ServerPlayer serverPlayer)
        {
            serverPlayer.teleportTo(serverPlayer.serverLevel(), target.x, target.y, target.z, serverPlayer.getYRot(), serverPlayer.getXRot());
        }
        else
        {
            player.teleportTo(target.x, target.y, target.z);
        }
        player.setDeltaMovement(Vec3.ZERO);
        player.resetFallDistance();
        player.level().playSound(null, target.x, target.y, target.z, SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 1, 1);
        TFCooldowns.start(player, TFEffects.SHADOW_STEP_COOLDOWN.get(), cooldownTicks(level));
        return true;
    }
}
