package com.diacletia.tinkerfighter.content.modifier;

import com.diacletia.tinkerfighter.TinkerFighter;
import com.diacletia.tinkerfighter.library.TFCooldowns;
import com.diacletia.tinkerfighter.library.TFUtil;
import com.diacletia.tinkerfighter.registry.TFEffects;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.phys.EntityHitResult;
import slimeknights.mantle.client.TooltipKey;
import slimeknights.tconstruct.common.TinkerTags;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.combat.MeleeHitModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.ranged.ProjectileHitModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.ranged.ProjectileLaunchModifierHook;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.context.ToolAttackContext;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;
import slimeknights.tconstruct.library.tools.nbt.ModDataNBT;
import slimeknights.tconstruct.library.tools.nbt.ModifierNBT;
import slimeknights.tconstruct.library.tools.stat.ToolStats;

import javax.annotation.Nullable;
import java.util.List;

/**
 * 咒刃（异晶铜）
 * 近战：附带 1.25 × mdl × 武器攻击系数 点魔法伤害，冷却 200 / 武器攻速 刻；
 * 远程：箭命中额外 1.5 × mdl 点魔法伤害，冷却 200 / 拉弓速度 刻。
 * 冷却记在攻击者身上（状态效果），换武器不会重置，并同步给客户端显示在武器图标上。
 */
public class HexBladeModifier extends TFModifier implements MeleeHitModifierHook, ProjectileLaunchModifierHook, ProjectileHitModifierHook
{
    private static final ResourceLocation DRAW_SPEED = TinkerFighter.getResource("hex_blade_draw_speed");

    @Override
    protected void registerHooks(ModuleHookMap.Builder hookBuilder)
    {
        super.registerHooks(hookBuilder);
        hookBuilder.addHook(this, ModifierHooks.MELEE_HIT, ModifierHooks.PROJECTILE_LAUNCH, ModifierHooks.PROJECTILE_HIT);
    }

    @Override
    public void afterMeleeHit(IToolStackView tool, ModifierEntry modifier, ToolAttackContext context, float damageDealt)
    {
        LivingEntity target = context.getLivingTarget();
        LivingEntity attacker = context.getAttacker();
        if (target == null || damageDealt <= 0 || attacker.level().isClientSide
                || !TFCooldowns.isReady(attacker, TFEffects.HEX_BLADE_COOLDOWN.get()))
        {
            return;
        }
        float damage = 1.25f * modifier.getLevel() * TFUtil.attackCoefficient(tool, context);
        if (damage > 0)
        {
            TFUtil.magicDamage(target, attacker, damage);
            TFCooldowns.start(attacker, TFEffects.HEX_BLADE_COOLDOWN.get(), TFCooldowns.hexBladeMelee(tool));
        }
    }

    @Override
    public void onProjectileLaunch(IToolStackView tool, ModifierEntry modifier, LivingEntity shooter, Projectile projectile, @Nullable AbstractArrow arrow, ModDataNBT persistentData, boolean primary)
    {
        if (tool.hasTag(TinkerTags.Items.RANGED))
        {
            persistentData.putFloat(DRAW_SPEED, tool.getStats().get(ToolStats.DRAW_SPEED));
        }
    }

    @Override
    public boolean onProjectileHitEntity(ModifierNBT modifiers, ModDataNBT persistentData, ModifierEntry modifier, Projectile projectile, EntityHitResult hit, @Nullable LivingEntity attacker, @Nullable LivingEntity target)
    {
        if (attacker == null || target == null || attacker.level().isClientSide
                || !TFCooldowns.isReady(attacker, TFEffects.HEX_BLADE_RANGED_COOLDOWN.get()))
        {
            return false;
        }
        TFUtil.magicDamage(target, attacker, 1.5f * modifier.getLevel());
        float drawSpeed = persistentData.contains(DRAW_SPEED, CompoundTag.TAG_ANY_NUMERIC) ? persistentData.getFloat(DRAW_SPEED) : 1f;
        TFCooldowns.start(attacker, TFEffects.HEX_BLADE_RANGED_COOLDOWN.get(), TFCooldowns.hexBladeRanged(drawSpeed));
        return false;
    }

    @Override
    public void addTooltip(IToolStackView tool, ModifierEntry modifier, @Nullable Player player, List<Component> tooltip, TooltipKey tooltipKey, TooltipFlag tooltipFlag)
    {
        int level = modifier.getLevel();
        if (tool.hasTag(TinkerTags.Items.MELEE))
        {
            float damage = 1.25f * level * tool.getMultiplier(ToolStats.ATTACK_DAMAGE);
            float seconds = TFCooldowns.hexBladeMelee(tool) / 20f;
            tooltip.add(modifier.getModifier().applyStyle(Component.translatable("modifier.tinkerfighter.hex_blade.melee_stat", fmt(damage), fmt(seconds))));
            tooltip.add(TFCooldowns.tooltipLine(player, TFEffects.HEX_BLADE_COOLDOWN.get(), "melee"));
        }
        if (tool.hasTag(TinkerTags.Items.RANGED))
        {
            float seconds = TFCooldowns.hexBladeRanged(tool.getStats().get(ToolStats.DRAW_SPEED)) / 20f;
            tooltip.add(modifier.getModifier().applyStyle(Component.translatable("modifier.tinkerfighter.hex_blade.ranged_stat", fmt(1.5f * level), fmt(seconds))));
            tooltip.add(TFCooldowns.tooltipLine(player, TFEffects.HEX_BLADE_RANGED_COOLDOWN.get(), "ranged"));
        }
    }

    static String fmt(float value)
    {
        return String.format("%.2f", value);
    }
}
