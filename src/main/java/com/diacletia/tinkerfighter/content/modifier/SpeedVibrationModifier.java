package com.diacletia.tinkerfighter.content.modifier;

import com.diacletia.tinkerfighter.library.OffhandMelee;
import com.diacletia.tinkerfighter.library.TFCooldowns;
import com.diacletia.tinkerfighter.library.TFUtil;
import com.diacletia.tinkerfighter.registry.TFEffects;
import com.diacletia.tinkerfighter.registry.TFModifiers;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.TooltipFlag;
import slimeknights.mantle.client.TooltipKey;
import slimeknights.tconstruct.common.TinkerDamageTypes;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;
import slimeknights.tconstruct.library.utils.Util;

import javax.annotation.Nullable;
import java.util.List;

public final class SpeedVibrationModifier extends TFModifier
{
    /** 全身共用 1 + 3 / 等级 秒，不足一刻向上取整。 */
    public static int cooldownTicks(int totalLevel)
    {
        return totalLevel <= 0 ? 0 : 20 + (int) Math.ceil(60.0 / totalLevel);
    }

    /** 格挡和无敌帧筛选后，只为实际拆分的命中启动冷却。 */
    public static boolean trySplit(LivingEntity victim, DamageSource source, float amount)
    {
        if (amount <= 0 || victim.level().isClientSide || source.is(DamageTypeTags.BYPASSES_ARMOR)
                || source.is(TinkerDamageTypes.BLEEDING))
        {
            return false;
        }
        var cooldown = TFEffects.SPEED_VIBRATION_COOLDOWN.get();
        if (!TFCooldowns.isReady(victim, cooldown))
        {
            return false;
        }
        int level = TFUtil.totalArmorLevel(victim, TFModifiers.SPEED_VIBRATION.getId());
        if (level <= 0)
        {
            return false;
        }
        if (source.getDirectEntity() instanceof Player player && (source instanceof OffhandMelee hit && hit.tinkerfighter$isOffhandMelee()
                || source.is(DamageTypes.PLAYER_ATTACK) && TmmChargeCompat.isOffhandStrike(player, victim.getId())))
        {
            return false;
        }
        // 两段受击均可触发其他词条，先进入冷却，避免连锁伤害再次拆分。
        TFCooldowns.start(victim, cooldown, cooldownTicks(level));
        return !TFCooldowns.isReady(victim, cooldown);
    }

    @Override
    public void addTooltip(IToolStackView tool, ModifierEntry modifier, @Nullable Player player, List<Component> tooltip, TooltipKey key, TooltipFlag flag)
    {
        if (!key.isShiftOrUnknown()) return;
        tooltip.add(applyStyle(Component.translatable("modifier.tinkerfighter.speed_vibration.stat",
                Util.COMMA_FORMAT.format(cooldownTicks(modifier.getLevel()) / 20f))));
        if (player != null)
        {
            int total = TFUtil.totalArmorLevel(player, modifier.getId());
            if (total > 0)
            {
                tooltip.add(applyStyle(Component.translatable("modifier.tinkerfighter.speed_vibration.equipped",
                        total, Util.COMMA_FORMAT.format(cooldownTicks(total) / 20f))));
            }
            tooltip.add(TFCooldowns.tooltipLine(player, TFEffects.SPEED_VIBRATION_COOLDOWN.get(), null));
        }
    }
}
