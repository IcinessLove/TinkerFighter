package com.diacletia.tinkerfighter.library;

import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import slimeknights.tconstruct.common.TinkerTags;
import slimeknights.tconstruct.library.materials.MaterialRegistry;
import slimeknights.tconstruct.library.materials.definition.MaterialVariant;
import slimeknights.tconstruct.library.materials.stats.MaterialStatsId;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.tools.context.ToolAttackContext;
import slimeknights.tconstruct.library.tools.definition.module.material.ToolMaterialHook;
import slimeknights.tconstruct.library.tools.helper.ModifierUtil;
import slimeknights.tconstruct.library.tools.helper.ToolAttackUtil;
import slimeknights.tconstruct.library.tools.helper.ToolDamageUtil;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;
import slimeknights.tconstruct.library.tools.stat.ToolStats;
import slimeknights.tconstruct.tools.stats.HeadMaterialStats;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** 特性共用的小工具 */
public final class TFUtil
{
    private static final EquipmentSlot[] ARMOR_SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

    private TFUtil() {}

    /** 每件（未损坏的）匠魂盔甲上该强化的等级 */
    public static List<Integer> armorLevels(LivingEntity entity, ModifierId modifier)
    {
        List<Integer> levels = new ArrayList<>(4);
        for (EquipmentSlot slot : ARMOR_SLOTS)
        {
            ItemStack stack = entity.getItemBySlot(slot);
            if (!stack.isEmpty() && stack.is(TinkerTags.Items.ARMOR) && !ToolDamageUtil.isBroken(stack))
            {
                int level = ModifierUtil.getModifierLevel(stack, modifier);
                if (level > 0)
                {
                    levels.add(level);
                }
            }
        }
        return levels;
    }

    /** 全身总和 */
    public static int totalArmorLevel(LivingEntity entity, ModifierId modifier)
    {
        int total = 0;
        for (int level : armorLevels(entity, modifier))
        {
            total += level;
        }
        return total;
    }

    /** 取最高一件 */
    public static int maxArmorLevel(LivingEntity entity, ModifierId modifier)
    {
        int max = 0;
        for (int level : armorLevels(entity, modifier))
        {
            max = Math.max(max, level);
        }
        return max;
    }

    /** 某个部位（未损坏的）匠魂盔甲上该强化的等级；黏液靴绑带的特性用 FEET */
    public static int armorLevel(LivingEntity entity, EquipmentSlot slot, ModifierId modifier)
    {
        ItemStack stack = entity.getItemBySlot(slot);
        if (stack.isEmpty() || !stack.is(TinkerTags.Items.ARMOR) || ToolDamageUtil.isBroken(stack))
        {
            return 0;
        }
        return ModifierUtil.getModifierLevel(stack, modifier);
    }

    /**
     * 维护一个临时属性修饰：amount 为 0 时移除，数值变了才重新添加（避免每 tick 都触发属性同步）。
     * 不保存到存档，由调用方每 tick 重新结算。
     */
    public static void setTransientModifier(LivingEntity entity, Attribute attribute, UUID id, String name, double amount, AttributeModifier.Operation operation)
    {
        AttributeInstance instance = entity.getAttribute(attribute);
        if (instance == null)
        {
            return;
        }
        AttributeModifier current = instance.getModifier(id);
        if (current != null)
        {
            if (current.getAmount() == amount && current.getOperation() == operation)
            {
                return;
            }
            instance.removeModifier(id);
        }
        if (amount != 0)
        {
            instance.addTransientModifier(new AttributeModifier(id, name, amount, operation));
        }
    }

    /** 匠魂在近战伤害钩子之后乘的蓄力系数（与原版一致） */
    public static float chargeScale(float cooldown)
    {
        return cooldown < 1 ? 0.2f + cooldown * cooldown * 0.8f : 1f;
    }

    /** 武器攻击系数 = 工具类型攻击倍率 × 蓄力比例 */
    public static float attackCoefficient(IToolStackView tool, ToolAttackContext context)
    {
        return tool.getMultiplier(ToolStats.ATTACK_DAMAGE) * context.getCooldown();
    }

    /**
     * 在近战伤害钩子里加一段"最终伤害"：匠魂随后会再乘一次蓄力系数，这里预先除掉，
     * 保证公式里已经包含的蓄力比例不被重复计算。
     */
    public static float addFinalMeleeDamage(float damage, float bonus, ToolAttackContext context)
    {
        if (bonus <= 0)
        {
            return damage;
        }
        return damage + bonus / chargeScale(context.getCooldown());
    }

    /** 头部部件材料的攻击力；没有头部时退回工具的基础攻击 */
    public static float headAttack(IToolStackView tool)
    {
        List<MaterialStatsId> statTypes = ToolMaterialHook.stats(tool.getDefinition());
        int count = Math.min(statTypes.size(), tool.getMaterials().size());
        for (int i = 0; i < count; i++)
        {
            if (statTypes.get(i).equals(HeadMaterialStats.ID))
            {
                MaterialVariant material = tool.getMaterial(i);
                var stats = MaterialRegistry.getInstance().getMaterialStats(material.getId(), HeadMaterialStats.ID);
                if (stats.isPresent() && stats.get() instanceof HeadMaterialStats head)
                {
                    return head.attack();
                }
            }
        }
        float multiplier = tool.getMultiplier(ToolStats.ATTACK_DAMAGE);
        return multiplier > 0 ? tool.getStats().get(ToolStats.ATTACK_DAMAGE) / multiplier : 0;
    }

    /** 魔法伤害（无视护甲），绕过无敌帧并在之后还原，不影响随后的主伤害 */
    public static void magicDamage(LivingEntity target, LivingEntity attacker, float amount)
    {
        if (amount > 0 && target.isAlive())
        {
            ToolAttackUtil.hurtNoInvulnerableTime(target, target, target.damageSources().indirectMagic(attacker, attacker), amount);
        }
    }

    /** 给箭加一段固定伤害（箭的最终伤害 = 基础伤害 × 速度） */
    public static void addArrowDamage(AbstractArrow arrow, float bonus)
    {
        if (bonus > 0)
        {
            double speed = Math.max(arrow.getDeltaMovement().length(), 0.1);
            arrow.setBaseDamage(arrow.getBaseDamage() + bonus / speed);
        }
    }
}
