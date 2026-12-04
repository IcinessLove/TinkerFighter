package com.diacletia.tinkerfighter.content.modifier;

import com.diacletia.tinkerfighter.TinkerFighter;
import com.diacletia.tinkerfighter.library.MotionTracker;
import com.diacletia.tinkerfighter.library.TFUtil;
import com.diacletia.tinkerfighter.registry.TFModifiers;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.food.FoodData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import slimeknights.tconstruct.common.TinkerTags;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.combat.MeleeDamageModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.interaction.UsingToolModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.ranged.ProjectileHitModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.ranged.ProjectileLaunchModifierHook;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.context.ToolAttackContext;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;
import slimeknights.tconstruct.library.tools.helper.ModifierUtil;
import slimeknights.tconstruct.library.tools.nbt.ModDataNBT;
import slimeknights.tconstruct.library.tools.nbt.ModifierNBT;
import slimeknights.tconstruct.tools.entity.ModifiableArrow;

import javax.annotation.Nullable;

/**
 * 韧挺（积竹柲）
 * 近战：相对速度 > 4.2 格/秒时，额外造成 (相对速度 - 4.2) × 武器攻击系数 × 0.25 × mdl × √头部攻击力 点伤害；
 * 远程：拉弓时每 50 刻消耗 1 点饱食度，最多 5 + mdl × 2 点，每点让射出的弹射物力量 +0.1；
 * 箭杆：箭的伤害按"箭与目标的相对速度"而不是箭自己的速度结算。
 * 原版箭伤 = 基础伤害 × 箭速，所以命中前把基础伤害乘以 相对速度 / 箭速。
 * 匠魂的箭会把弓的强化和箭自己的强化合在一起，所以只有箭本身（箭杆）带韧挺时才生效，积竹弓射出的普通箭不受影响。
 */
public class ResilientModifier extends TFModifier implements MeleeDamageModifierHook, UsingToolModifierHook, ProjectileLaunchModifierHook, ProjectileHitModifierHook
{
    /** 这支箭当前已经乘上的相对速度比例；穿透时下一次命中先除掉它再乘新的 */
    private static final ResourceLocation ARROW_RATIO = TinkerFighter.getResource("resilient_arrow_ratio");
    /** 目标和箭同向同速时比例不低于 1%，避免把基础伤害乘成 0 后无法还原 */
    private static final float MIN_RATIO = 0.01f;
    private static final String DRAINED = "tinkerfighter.resilient_drained";
    private static final float SPEED_THRESHOLD = 4.2f;
    private static final int DRAIN_INTERVAL = 50;

    @Override
    protected void registerHooks(ModuleHookMap.Builder hookBuilder)
    {
        super.registerHooks(hookBuilder);
        hookBuilder.addHook(this, ModifierHooks.MELEE_DAMAGE, ModifierHooks.TOOL_USING, ModifierHooks.PROJECTILE_LAUNCH, ModifierHooks.PROJECTILE_HIT);
    }

    @Override
    public float getMeleeDamage(IToolStackView tool, ModifierEntry modifier, ToolAttackContext context, float baseDamage, float damage)
    {
        Entity target = context.getTarget();
        if (target == null || tool.hasTag(TinkerTags.Items.ARMOR))
        {
            return damage;
        }
        float speed = (float) MotionTracker.velocity(context.getAttacker()).subtract(MotionTracker.velocity(target)).length() * 20f;
        if (speed <= SPEED_THRESHOLD)
        {
            return damage;
        }
        float head = Math.max(0, TFUtil.headAttack(tool));
        float bonus = (speed-SPEED_THRESHOLD) * TFUtil.attackCoefficient(tool, context) * 0.25f * modifier.getLevel() * (float) Math.sqrt(head);
        return TFUtil.addFinalMeleeDamage(damage, bonus, context);
    }

    @Override
    public void onUsingTick(IToolStackView tool, ModifierEntry modifier, LivingEntity entity, int useDuration, int timeLeft, ModifierEntry activeModifier)
    {
        if (entity.level().isClientSide || !tool.hasTag(TinkerTags.Items.RANGED) || !(entity instanceof Player player))
        {
            return;
        }
        CompoundTag data = player.getPersistentData();
        int elapsed = useDuration - timeLeft;
        if (elapsed <= 1)
        {
            data.putInt(DRAINED, 0);
            return;
        }
        if (elapsed % DRAIN_INTERVAL != 0)
        {
            return;
        }
        int drained = data.getInt(DRAINED);
        if (drained >= 5 + 2 * modifier.getLevel())
        {
            return;
        }
        FoodData food = player.getFoodData();
        if (player.getAbilities().instabuild)
        {
            data.putInt(DRAINED, drained + 1);
        }
        else if (food.getFoodLevel() > 0)
        {
            food.setFoodLevel(food.getFoodLevel() - 1);
            data.putInt(DRAINED, drained + 1);
        }
    }

    @Override
    public void onProjectileLaunch(IToolStackView tool, ModifierEntry modifier, LivingEntity shooter, Projectile projectile, @Nullable AbstractArrow arrow, ModDataNBT persistentData, boolean primary)
    {
        if (arrow != null && tool.hasTag(TinkerTags.Items.RANGED))
        {
            int drained = shooter.getPersistentData().getInt(DRAINED);
            if (drained > 0)
            {
                arrow.setBaseDamage(arrow.getBaseDamage() + 0.1 * drained);
            }
        }
    }

    @Override
    public boolean onProjectileHitEntity(ModifierNBT modifiers, ModDataNBT persistentData, ModifierEntry modifier, Projectile projectile, EntityHitResult hit, @Nullable LivingEntity attacker, @Nullable LivingEntity target)
    {
        if (projectile instanceof ModifiableArrow arrow && !arrow.level().isClientSide && isResilientArrow(arrow.getPickupItem()))
        {
            float ratio = relativeSpeedRatio(arrow.getDeltaMovement(), MotionTracker.velocity(hit.getEntity()));
            float previous = persistentData.contains(ARROW_RATIO, Tag.TAG_FLOAT) ? persistentData.getFloat(ARROW_RATIO) : 1;
            arrow.setBaseDamage(arrow.getBaseDamage() / previous * ratio);
            persistentData.putFloat(ARROW_RATIO, ratio);
        }
        return false;
    }

    /** 箭本身（而不是射它的弓）带韧挺 */
    public static boolean isResilientArrow(ItemStack arrow)
    {
        return !arrow.isEmpty() && ModifierUtil.getModifierLevel(arrow, TFModifiers.RESILIENT.getId()) > 0;
    }

    /** 相对速度 / 箭速（单位都是 格/刻） */
    public static float relativeSpeedRatio(Vec3 arrowVelocity, Vec3 targetVelocity)
    {
        double speed = arrowVelocity.length();
        if (speed < 1e-4)
        {
            return 1;
        }
        return (float) Math.max(arrowVelocity.subtract(targetVelocity).length() / speed, MIN_RATIO);
    }
}
