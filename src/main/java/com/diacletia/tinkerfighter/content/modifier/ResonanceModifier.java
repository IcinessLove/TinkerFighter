package com.diacletia.tinkerfighter.content.modifier;

import com.diacletia.tinkerfighter.TinkerFighter;
import com.diacletia.tinkerfighter.library.TFUtil;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.phys.EntityHitResult;
import slimeknights.mantle.client.TooltipKey;
import slimeknights.mantle.data.predicate.damage.DamageSourcePredicate;
import slimeknights.tconstruct.common.TinkerTags;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.armor.ProtectionModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.combat.MeleeHitModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.interaction.GeneralInteractionModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.ranged.ProjectileHitModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.ranged.ProjectileLaunchModifierHook;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.context.EquipmentContext;
import slimeknights.tconstruct.library.tools.context.ToolAttackContext;
import slimeknights.tconstruct.library.tools.item.ranged.ModifiableBowItem;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;
import slimeknights.tconstruct.library.tools.nbt.ModDataNBT;
import slimeknights.tconstruct.library.tools.nbt.ModifierNBT;
import slimeknights.tconstruct.library.utils.Util;

import javax.annotation.Nullable;
import java.util.List;

/**
 * 共振（声波钢）：命中时额外造成 0.25 × mdl × x 点魔法伤害，x 为目标身上所有状态效果的等级之和。
 * 近战乘以这一击的蓄力比例（攻击冷却条，满蓄为 1）；弓射出的弹射物乘以本次发射的蓄力时间比例（拉弓刻数 / 拉满所需刻数，满蓄为 1）。
 * 伤害来源是攻击者本人（间接魔法，来源和直接实体都是攻击的玩家 / 射手），击杀算在他头上。
 * 护甲：每级共振使自身每级减益提供 1% 保护抗性，全身和其他保护相加后由匠魂统一按上限截断。
 */
public class ResonanceModifier extends TFModifier implements MeleeHitModifierHook, ProjectileLaunchModifierHook, ProjectileHitModifierHook, ProtectionModifierHook
{
    /** 存在弹射物上的蓄力比例 */
    public static final ResourceLocation CHARGE = TinkerFighter.getResource("resonance_charge");

    @Override
    protected void registerHooks(ModuleHookMap.Builder hookBuilder)
    {
        super.registerHooks(hookBuilder);
        hookBuilder.addHook(this, ModifierHooks.MELEE_HIT, ModifierHooks.PROJECTILE_LAUNCH, ModifierHooks.PROJECTILE_HIT, ModifierHooks.PROTECTION);
    }

    private static int effectLevels(LivingEntity target, boolean debuffsOnly)
    {
        int total = 0;
        for (MobEffectInstance effect : target.getActiveEffects())
        {
            if (!debuffsOnly || DispelModifier.isDebuff(effect))
            {
                total += effect.getAmplifier() + 1;
            }
        }
        return total;
    }

    private static void resonate(LivingEntity target, LivingEntity attacker, int level, float scale)
    {
        if (!attacker.level().isClientSide)
        {
            TFUtil.magicDamage(target, attacker, 0.25f * level * effectLevels(target, false) * scale);
        }
    }

    @Override
    public float getProtectionModifier(IToolStackView tool, ModifierEntry modifier, EquipmentContext context, EquipmentSlot slotType, DamageSource source, float protection)
    {
        // 匠魂也会遍历手里的武器。只有护甲和盾牌参与防御，1 点保护 = 4%。
        if (tool.hasTag(TinkerTags.Items.ARMOR) && DamageSourcePredicate.CAN_PROTECT.matches(source))
        {
            protection += 0.25f * modifier.getEffectiveLevel() * effectLevels(context.getEntity(), true);
        }
        return protection;
    }

    @Override
    public void addTooltip(IToolStackView tool, ModifierEntry modifier, @Nullable Player player, List<Component> tooltip, TooltipKey tooltipKey, TooltipFlag tooltipFlag)
    {
        if (tool.hasTag(TinkerTags.Items.ARMOR))
        {
            tooltip.add(applyStyle(Component.translatable("modifier.tinkerfighter.resonance.armor_stat",
                    Util.COMMA_FORMAT.format(modifier.getEffectiveLevel()) + "%")));
        }
    }

    /**
     * 本次发射的蓄力时间比例：匠魂的弓在松手时调用发射钩子，此时射手仍处于"使用中"，
     * 拉弓刻数和匠魂自己算蓄力用的是同一个值。弩和其他发射方式没有拉弓过程，视为满蓄。
     */
    public static float drawRatio(IToolStackView tool, LivingEntity shooter)
    {
        if (tool.getItem() instanceof ModifiableBowItem && shooter.isUsingItem())
        {
            return drawRatio(tool, shooter.getTicksUsingItem());
        }
        return 1;
    }

    /** 拉弓刻数 / 拉满所需刻数（匠魂开始拉弓时存在工具上），最多为 1 */
    public static float drawRatio(IToolStackView tool, int ticksUsed)
    {
        int drawtime = tool.getPersistentData().getInt(GeneralInteractionModifierHook.KEY_DRAWTIME);
        return drawtime > 0 ? Mth.clamp(ticksUsed / (float) drawtime, 0, 1) : 1;
    }

    @Override
    public void afterMeleeHit(IToolStackView tool, ModifierEntry modifier, ToolAttackContext context, float damageDealt)
    {
        LivingEntity target = context.getLivingTarget();
        if (target != null && damageDealt > 0)
        {
            // 蓄力比例：匠魂记下的攻击冷却条（0 ~ 1），和弓的拉弓比例一样线性缩放
            resonate(target, context.getAttacker(), modifier.getLevel(), Mth.clamp(context.getCooldown(), 0, 1));
        }
    }

    @Override
    public void onProjectileLaunch(IToolStackView tool, ModifierEntry modifier, LivingEntity shooter, Projectile projectile, @Nullable AbstractArrow arrow, ModDataNBT persistentData, boolean primary)
    {
        persistentData.putFloat(CHARGE, drawRatio(tool, shooter));
    }

    @Override
    public boolean onProjectileHitEntity(ModifierNBT modifiers, ModDataNBT persistentData, ModifierEntry modifier, Projectile projectile, EntityHitResult hit, @Nullable LivingEntity attacker, @Nullable LivingEntity target)
    {
        if (attacker != null && target != null)
        {
            // 没有记录（比如本次改动前射出的箭）时按满蓄算
            float charge = persistentData.contains(CHARGE, Tag.TAG_FLOAT) ? persistentData.getFloat(CHARGE) : 1;
            resonate(target, attacker, modifier.getLevel(), charge);
        }
        return false;
    }
}
