package com.diacletia.tinkerfighter.library;

import com.diacletia.tinkerfighter.content.modifier.FollowThroughModifier;
import com.diacletia.tinkerfighter.content.modifier.LeverageModifier;
import com.diacletia.tinkerfighter.content.modifier.ShadowStepModifier;
import com.diacletia.tinkerfighter.content.modifier.SpeedVibrationModifier;
import com.diacletia.tinkerfighter.TinkerFighter;
import com.diacletia.tinkerfighter.content.effect.CooldownEffect;
import com.diacletia.tinkerfighter.registry.TFEffects;
import com.diacletia.tinkerfighter.registry.TFModifiers;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import slimeknights.tconstruct.common.TinkerTags;
import slimeknights.tconstruct.library.tools.helper.ModifierUtil;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;
import slimeknights.tconstruct.library.tools.stat.ToolStats;

import javax.annotation.Nullable;

/**
 * 特性冷却：用状态效果计时（自动同步到客户端），并计算物品图标上冷却遮罩的比例。
 */
public final class TFCooldowns
{
    private TFCooldowns() {}

    /** 奶酪部件（本模组的「开胃」）被吃掉时也能随机移除的武器冷却：咒刃（近战 / 箭矢）、迅刃、顺势一击 */
    public static boolean isCheeseCurable(MobEffect effect)
    {
        return effect == TFEffects.HEX_BLADE_COOLDOWN.get() || effect == TFEffects.HEX_BLADE_RANGED_COOLDOWN.get()
                || effect == TFEffects.SWIFT_EDGE_COOLDOWN.get() || effect == TFEffects.FOLLOW_THROUGH_COOLDOWN.get();
    }

    public static boolean isReady(LivingEntity entity, CooldownEffect effect)
    {
        return !entity.hasEffect(effect);
    }

    public static int remaining(LivingEntity entity, CooldownEffect effect)
    {
        MobEffectInstance instance = entity.getEffect(effect);
        return instance == null ? 0 : instance.getDuration();
    }

    public static void start(LivingEntity entity, CooldownEffect effect, int ticks)
    {
        if (ticks > 0)
        {
            // 粒子关闭；HUD 图标是否显示由效果本身决定
            entity.addEffect(new MobEffectInstance(effect, ticks, 0, false, false, !effect.isHidden()));
        }
    }

    /* 各特性的冷却总长 */

    public static int hexBladeMelee(IToolStackView tool)
    {
        return Math.round(200f / Math.max(tool.getStats().get(ToolStats.ATTACK_SPEED), 0.1f));
    }

    public static int hexBladeRanged(float drawSpeed)
    {
        return Math.round(200f / Math.max(drawSpeed, 0.1f));
    }

    /** 凋零之心冷却 = WITHER_HEART_SECONDS / 全身等级和 秒 */
    public static final float WITHER_HEART_SECONDS = 160;

    public static int witherHeart(int totalLevel)
    {
        return Math.round(WITHER_HEART_SECONDS * 20 / Math.max(1, totalLevel));
    }

    public static int hexWardDelay(int totalLevel)
    {
        return Math.max(0, 20 - totalLevel) * 20;
    }

    /**
     * 物品图标的冷却遮罩比例（0 = 无冷却，1 = 刚进入冷却）。一件物品有多个冷却特性时取最大值。
     * 只读取客户端已同步的效果和物品 NBT，客户端每帧调用。
     */
    public static float overlayFraction(Player player, ItemStack stack)
    {
        float fraction = 0;
        if (ModifierUtil.getModifierLevel(stack, TFModifiers.HEX_BLADE.getId()) > 0)
        {
            int melee = remaining(player, TFEffects.HEX_BLADE_COOLDOWN.get());
            if (melee > 0 && stack.is(TinkerTags.Items.MELEE))
            {
                fraction = Math.max(fraction, melee / (float) hexBladeMelee(ToolStack.from(stack)));
            }
            int ranged = remaining(player, TFEffects.HEX_BLADE_RANGED_COOLDOWN.get());
            if (ranged > 0 && stack.is(TinkerTags.Items.RANGED))
            {
                fraction = Math.max(fraction, ranged / (float) hexBladeRanged(ToolStack.from(stack).getStats().get(ToolStats.DRAW_SPEED)));
            }
        }
        int swiftEdge = ModifierUtil.getModifierLevel(stack, TFModifiers.SWIFT_EDGE.getId());
        if (swiftEdge > 0)
        {
            int left = remaining(player, TFEffects.SWIFT_EDGE_COOLDOWN.get());
            if (left > 0)
            {
                // 冷却可能是另一把攻速不同的武器触发的，遮罩最多盖满
                fraction = Math.max(fraction, Math.min(1, left / (float) com.diacletia.tinkerfighter.content.modifier.SwiftEdgeModifier.cooldownTicks(ToolStack.from(stack), swiftEdge)));
            }
        }
        if (ModifierUtil.getModifierLevel(stack, TFModifiers.FOLLOW_THROUGH.getId()) > 0)
        {
            fraction = Math.max(fraction, remaining(player, TFEffects.FOLLOW_THROUGH_COOLDOWN.get()) / (float) FollowThroughModifier.COOLDOWN_TICKS);
        }
        int vibration = ModifierUtil.getModifierLevel(stack, TFModifiers.SPEED_VIBRATION.getId());
        if (vibration > 0)
        {
            int left = remaining(player, TFEffects.SPEED_VIBRATION_COOLDOWN.get());
            if (left > 0)
            {
                int total = TFUtil.totalArmorLevel(player, TFModifiers.SPEED_VIBRATION.getId());
                fraction = Math.max(fraction, left / (float) SpeedVibrationModifier.cooldownTicks(total > 0 ? total : vibration));
            }
        }
        if (ModifierUtil.getModifierLevel(stack, TFModifiers.WITHER_HEART.getId()) > 0)
        {
            int left = remaining(player, TFEffects.WITHER_HEART_COOLDOWN.get());
            if (left > 0)
            {
                fraction = Math.max(fraction, left / (float) witherHeart(TFUtil.totalArmorLevel(player, TFModifiers.WITHER_HEART.getId())));
            }
        }
        if (ModifierUtil.getModifierLevel(stack, TFModifiers.LEVERAGE.getId()) > 0)
        {
            fraction = Math.max(fraction, remaining(player, TFEffects.LEVERAGE_COOLDOWN.get()) / (float) LeverageModifier.COOLDOWN_TICKS);
        }
        int shadowStep = ModifierUtil.getModifierLevel(stack, TFModifiers.SHADOW_STEP.getId());
        if (shadowStep > 0)
        {
            fraction = Math.max(fraction, remaining(player, TFEffects.SHADOW_STEP_COOLDOWN.get()) / (float) ShadowStepModifier.cooldownTicks(shadowStep));
        }
        if (ModifierUtil.getModifierLevel(stack, TFModifiers.HEX_WARD.getId()) > 0)
        {
            int left = remaining(player, TFEffects.HEX_WARD_RECHARGE.get());
            int total = hexWardDelay(TFUtil.totalArmorLevel(player, TFModifiers.HEX_WARD.getId()));
            if (left > 0 && total > 0)
            {
                fraction = Math.max(fraction, left / (float) total);
            }
        }
        // 匠魂的位移、流体技能
        for (AbilityCooldown ability : AbilityCooldown.values())
        {
            fraction = Math.max(fraction, ability.overlayFraction(player, stack));
        }
        return Math.min(1, fraction);
    }

    /**
     * Shift 提示框里的冷却行：剩余 x 秒 / 就绪
     * @param prefix 区分同一特性的多个冷却（近战 / 箭矢），可为 null
     */
    public static Component tooltipLine(@Nullable Player player, CooldownEffect effect, @Nullable String prefix)
    {
        String base = TinkerFighter.key("tooltip", "cooldown." + (prefix == null ? "" : prefix + "."));
        int left = player == null ? 0 : remaining(player, effect);
        MutableComponent line = left > 0
                ? Component.translatable(base + "remaining", String.format("%.1f", left / 20f)).withStyle(ChatFormatting.GRAY)
                : Component.translatable(base + "ready").withStyle(ChatFormatting.GREEN);
        return line;
    }
}
