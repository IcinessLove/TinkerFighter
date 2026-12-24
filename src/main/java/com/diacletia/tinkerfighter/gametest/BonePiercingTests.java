package com.diacletia.tinkerfighter.gametest;

import com.diacletia.tinkerfighter.TinkerFighter;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ArmorItem;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import slimeknights.tconstruct.common.TinkerDamageTypes;
import slimeknights.tconstruct.common.TinkerTags;
import slimeknights.tconstruct.library.materials.MaterialRegistry;
import slimeknights.tconstruct.library.materials.definition.MaterialVariant;
import slimeknights.tconstruct.library.materials.definition.MaterialVariantId;
import slimeknights.tconstruct.library.materials.stats.MaterialStatsId;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.tools.context.ToolAttackContext;
import slimeknights.tconstruct.library.tools.nbt.MaterialNBT;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;
import slimeknights.tconstruct.library.tools.stat.ToolStats;
import slimeknights.tconstruct.tools.TinkerModifiers;
import slimeknights.tconstruct.tools.TinkerTools;
import slimeknights.tconstruct.tools.data.ModifierIds;
import slimeknights.tconstruct.tools.data.material.MaterialIds;
import slimeknights.tconstruct.tools.stats.GripMaterialStats;
import slimeknights.tconstruct.tools.stats.HandleMaterialStats;
import slimeknights.tconstruct.tools.stats.HeadMaterialStats;
import slimeknights.tconstruct.tools.stats.LimbMaterialStats;
import slimeknights.tconstruct.tools.stats.RepairStats;
import slimeknights.tconstruct.tools.stats.SkullStats;
import slimeknights.tconstruct.tools.stats.StatlessMaterialStats;

import java.util.Set;

@GameTestHolder(TinkerFighter.MOD_ID)
@PrefixGameTestTemplate(false)
public final class BonePiercingTests
{
    private static void checkTraits(GameTestHelper helper, MaterialStatsId stat, ModifierId... ids)
    {
        var traits = MaterialRegistry.getInstance().getTraits(MaterialIds.bone, stat);
        var expected = Set.of(ids);
        helper.assertTrue(traits.size() == expected.size()
                        && traits.stream().allMatch(trait -> trait.getLevel() == 1 && expected.contains(trait.getId())),
                "unexpected bone traits for " + stat + ": " + traits);
    }

    private static ToolStack hammer()
    {
        var bone = MaterialVariant.of((MaterialVariantId) MaterialIds.bone);
        var item = TinkerTools.veinHammer.get();
        return ToolStack.createTool(item, item.getToolDefinition(), MaterialNBT.of(bone, bone, bone, bone));
    }

    @GameTest(template = "empty")
    public static void bonePartTraits(GameTestHelper helper)
    {
        var piercing = TinkerModifiers.piercing.getId();
        checkTraits(helper, HeadMaterialStats.ID, piercing);
        checkTraits(helper, HandleMaterialStats.ID, piercing);
        checkTraits(helper, StatlessMaterialStats.BINDING.getIdentifier(), piercing);
        checkTraits(helper, GripMaterialStats.ID, ModifierIds.pierce);
        checkTraits(helper, LimbMaterialStats.ID, ModifierIds.pierce);
        checkTraits(helper, RepairStats.RIBCAGE.getId(), ModifierIds.pierce);
        checkTraits(helper, StatlessMaterialStats.ARROW_SHAFT.getIdentifier(), ModifierIds.spike, ModifierIds.cheap);
        checkTraits(helper, StatlessMaterialStats.SHIELD_CORE.getIdentifier(), ModifierIds.piercingGuard);
        checkTraits(helper, SkullStats.ID, TinkerModifiers.strongBones.getId(), ModifierIds.skeletonDisguise);

        var tool = hammer();
        helper.assertTrue(tool.getModifierLevel(ModifierIds.pierce) == 2 && tool.getModifierLevel(piercing) == 4,
                "bone hammer needs Pierce II and Piercing IV");
        tool.addModifier(ModifierIds.pierce, 3);
        helper.assertTrue(tool.getModifierLevel(ModifierIds.pierce) == 5 && tool.getModifierLevel(piercing) == 4,
                "upgraded hammer needs Pierce V and Piercing IV");
        // 3 基础 + 1.25 骨头 + 2.5 穿甲 − 2 穿刺，再乘 1.25。这里不含玩家自身的 1 点攻击。
        helper.assertTrue(tool.getMultiplier(ToolStats.ATTACK_DAMAGE) == 1.25f
                        && tool.getStats().get(ToolStats.ATTACK_DAMAGE) == 5.9375f,
                "unexpected bone hammer attack " + tool.getStats().get(ToolStats.ATTACK_DAMAGE));
        helper.succeed();
    }

    private static LivingEntity target(GameTestHelper helper, int x, int protection)
    {
        var item = TinkerTools.plateArmor.get(ArmorItem.Type.CHESTPLATE);
        var iron = MaterialVariant.of((MaterialVariantId) MaterialIds.iron);
        var armor = ToolStack.createTool(item, item.getToolDefinition(), MaterialNBT.of(iron, iron));
        if (protection > 0) armor.addModifier(ModifierIds.meleeProtection, protection);
        var target = helper.spawn(EntityType.PIG, new BlockPos(x, 1, 1));
        target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);
        target.setHealth(100);
        target.setItemSlot(EquipmentSlot.CHEST, armor.createStack());
        return target;
    }

    private static float loss(LivingEntity target, DamageSource source)
    {
        target.invulnerableTime = 0;
        float before = target.getHealth();
        target.hurt(source, 5);
        return before - target.getHealth();
    }

    @GameTest(template = "empty")
    public static void piercingMeleeProtection(GameTestHelper helper)
    {
        var attacker = helper.makeMockPlayer();
        var baseline = target(helper, 0, 0);
        var protectedTarget = target(helper, 1, 3);
        helper.runAfterDelay(2, () -> {
            var source = TinkerDamageTypes.source(helper.getLevel().registryAccess(), TinkerDamageTypes.PIERCING, attacker);
            helper.assertTrue(source.is(DamageTypeTags.BYPASSES_ARMOR)
                            && !source.is(TinkerTags.DamageTypes.MELEE_PROTECTION) && !source.is(TinkerTags.DamageTypes.IS_MELEE),
                    "piercing changed unrelated damage tags");
            var melee = attacker.damageSources().playerAttack(attacker);
            float normal = loss(baseline, melee);
            helper.assertTrue(normal > 0 && normal < 5 && Math.abs(loss(protectedTarget, melee) - normal * 0.76f) < 0.0001f,
                    "ordinary melee protection changed");
            helper.assertTrue(loss(protectedTarget, attacker.damageSources().indirectMagic(attacker, attacker)) == 5,
                    "melee protection affected magic");
            // 直接调用穿刺的命中钩子，保留物理段的无敌时间，验证独立的 5 点穿刺完整吃到近保 III。
            var tool = hammer();
            var piercing = tool.getModifier(TinkerModifiers.piercing.getId());
            for (var target : new LivingEntity[]{baseline, protectedTarget})
            {
                var context = ToolAttackContext.attacker(attacker).target(target).cooldown(1).build();
                float before = target.getHealth();
                int invulnerable = target.invulnerableTime;
                TinkerModifiers.piercing.get().afterMeleeHit(tool, piercing, context, 1);
                float expected = target == baseline ? 5 : 3.8f;
                helper.assertTrue(Math.abs(before - target.getHealth() - expected) < 0.0001f
                                && target.invulnerableTime == invulnerable,
                        "piercing loss " + (before - target.getHealth()) + ", expected " + expected);
            }
            helper.succeed();
        });
    }
}
