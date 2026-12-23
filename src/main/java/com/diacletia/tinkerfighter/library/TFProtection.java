package com.diacletia.tinkerfighter.library;

import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.CombatRules;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import slimeknights.mantle.data.predicate.damage.DamageSourcePredicate;
import slimeknights.tconstruct.common.TinkerTags;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.armor.ProtectionModifierHook;
import slimeknights.tconstruct.library.tools.context.EquipmentContext;
import slimeknights.tconstruct.library.tools.context.EquipmentIterator;
import slimeknights.tconstruct.library.tools.helper.ArmorUtil;

/**
 * 有效保护，按匠魂 ToolEvents.livingHurt 的算法复刻：
 * 保护点数 = 原版保护类附魔 + 匠魂各件装备的保护钩子（保护、近战保护、特性里的抗性等，本来就是加和）；
 * 小型盔甲实体 ×4；最后限制在 [-20, 保护上限]，上限来自 tconstruct:generic.protection_cap 属性（无垠会提高它）。
 * 每点保护减伤 4%。
 */
public final class TFProtection
{
    private TFProtection() {}

    /**
     * @param vanilla 原版附魔给的点数（原版之后还会自己按 [0, 20] 再结算一次）
     * @param total   匠魂合计的保护点数（未截断）
     * @param cap     保护上限（点数）
     */
    public record Protection(float vanilla, float total, float cap)
    {
        /** 实际生效的保护点数 */
        public float effective()
        {
            return Mth.clamp(total, -20, cap);
        }

        /** 降低 reduction 点之后的有效保护：先按上限截断再减，最低为 0；本来就不为正时不变 */
        public float reduced(float reduction)
        {
            if (total <= 0 || reduction <= 0)
            {
                return effective();
            }
            return Math.max(0, Math.min(total, cap) - reduction);
        }
    }

    public static Protection of(LivingEntity entity, DamageSource source)
    {
        EquipmentContext context = new EquipmentContext(entity);
        boolean canProtect = DamageSourcePredicate.CAN_PROTECT.matches(source);
        float vanilla = canProtect ? EnchantmentHelper.getDamageProtection(entity.getArmorSlots(), source) : 0;
        float total = vanilla;
        if (context.hasModifiableArmor())
        {
            for (EquipmentIterator.EquipmentEntry entry : context.iterateTools())
            {
                ModifierEntry modifier = entry.modifier();
                total = modifier.getHook(ModifierHooks.PROTECTION).getProtectionModifier(entry.tool(), modifier, context, entry.slot(), source, total);
            }
        }
        if (canProtect && entity.getType().is(TinkerTags.EntityTypes.SMALL_ARMOR))
        {
            total *= 4;
        }
        float cap = total > 0 ? (float) ProtectionModifierHook.getProtectionCap(entity, context.getTinkerData()) : 20;
        return new Protection(vanilla, total, cap);
    }

    /** 直接近战物理伤害：攻击者亲手打的玩家攻击 / 生物攻击（不含弹射物、魔法、火焰、爆炸） */
    public static boolean isDirectMelee(DamageSource source)
    {
        Entity attacker = source.getEntity();
        return attacker != null && source.getDirectEntity() == attacker
                && (source.is(DamageTypes.PLAYER_ATTACK) || source.is(DamageTypes.MOB_ATTACK) || source.is(DamageTypes.MOB_ATTACK_NO_AGGRO));
    }

    /**
     * 让这次伤害按"有效保护降低 reduction 点"结算。在 LivingHurtEvent 最后（匠魂折算保护之后）调用，
     * amount 是此时事件里的伤害：原版之后还要过护甲和保护附魔，所以先算出原本的最终伤害，
     * 按保护的变化换算成新的最终伤害，再反推回事件里该填的数值（和匠魂自己的做法一样）。
     */
    public static float withReducedProtection(LivingEntity entity, DamageSource source, float amount, float reduction)
    {
        if (amount <= 0)
        {
            return amount;
        }
        Protection protection = of(entity, source);
        float before = protection.effective();
        float after = protection.reduced(reduction);
        if (after >= before)
        {
            return amount;
        }
        boolean armorApplies = !source.is(DamageTypeTags.BYPASSES_ARMOR);
        float armor = armorApplies ? entity.getArmorValue() : 0;
        float toughness = armorApplies ? (float) entity.getAttributeValue(Attributes.ARMOR_TOUGHNESS) : 0;
        float vanilla = source.is(DamageTypeTags.BYPASSES_ENCHANTMENTS) ? 0 : protection.vanilla();

        // 与 ArmorUtil.getDamageForEvent 一样，正算和反算都经由 tfLinearArmor 的两个注入点。
        float finalDamage = armor > 0 ? CombatRules.getDamageAfterAbsorb(amount, armor, toughness) : amount;
        finalDamage = ArmorUtil.getDamageAfterMagicAbsorb(finalDamage, vanilla);
        float desired = finalDamage * (1 - after / 25f) / (1 - before / 25f);

        float result = desired;
        if (vanilla > 0)
        {
            result = ArmorUtil.getDamageBeforeMagicAbsorb(result, vanilla);
        }
        if (armor > 0)
        {
            result = ArmorUtil.getDamageBeforeArmorAbsorb(result, armor, toughness);
        }
        return result;
    }
}
