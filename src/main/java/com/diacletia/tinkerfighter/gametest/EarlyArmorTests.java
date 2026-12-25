package com.diacletia.tinkerfighter.gametest;

import com.diacletia.tinkerfighter.TinkerFighter;
import com.diacletia.tinkerfighter.library.TFProtection;
import com.diacletia.tinkerfighter.registry.TFModifiers;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.damagesource.CombatRules;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ArmorItem;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import slimeknights.tconstruct.common.TinkerDamageTypes;
import slimeknights.tconstruct.library.materials.definition.MaterialId;
import slimeknights.tconstruct.library.materials.definition.MaterialVariant;
import slimeknights.tconstruct.library.materials.definition.MaterialVariantId;
import slimeknights.tconstruct.library.tools.item.IModifiable;
import slimeknights.tconstruct.library.tools.nbt.MaterialNBT;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;
import slimeknights.tconstruct.tools.TinkerTools;
import slimeknights.tconstruct.tools.data.ModifierIds;
import slimeknights.tconstruct.tools.data.material.MaterialIds;

@GameTestHolder(TinkerFighter.MOD_ID)
@PrefixGameTestTemplate(false)
public final class EarlyArmorTests
{
    private static MaterialVariant part(MaterialId material)
    {
        return MaterialVariant.of((MaterialVariantId) material);
    }

    private static LivingEntity wearer(GameTestHelper helper)
    {
        var pig = helper.spawn(EntityType.PIG, new BlockPos(1, 1, 1));
        pig.setNoAi(true);
        pig.getAttribute(Attributes.MAX_HEALTH).setBaseValue(40);
        pig.setHealth(40);
        return pig;
    }

    private static void suit(LivingEntity wearer, MaterialId plates, MaterialId maille, int extraSteady)
    {
        for (var type : ArmorItem.Type.values())
        {
            var item = TinkerTools.plateArmor.get(type);
            var armor = ToolStack.createTool(item, ((IModifiable) item).getToolDefinition(),
                    MaterialNBT.of(part(plates), part(maille)));
            if (extraSteady > 0) armor.addModifier(TFModifiers.STEADY_STATE.getId(), extraSteady);
            wearer.setItemSlot(type.getSlot(), armor.createStack());
        }
    }

    private static void check(GameTestHelper helper, double actual, double expected, String label)
    {
        helper.assertTrue(Math.abs(actual - expected) < 0.001, label + " expected " + expected + " got " + actual);
    }

    private static float reduction(LivingEntity wearer, DamageSource source)
    {
        return 4 * TFProtection.of(wearer, source).effective();
    }

    private static float hit(LivingEntity wearer, DamageSource source)
    {
        wearer.invulnerableTime = 0;
        float before = wearer.getHealth();
        wearer.hurt(source, 12);
        return before - wearer.getHealth();
    }

    @GameTest(template = "empty")
    public static void earlyArmorToolsUnchanged(GameTestHelper helper)
    {
        var sword = TinkerTools.sword.get();
        var pewter = part(MaterialIds.pewter);
        var constantan = part(MaterialIds.constantan);
        var blade = ToolStack.createTool(sword, sword.getToolDefinition(), MaterialNBT.of(pewter, constantan, constantan));
        check(helper, blade.getModifierLevel(ModifierIds.raging), 1, "pewter sword");
        check(helper, blade.getModifierLevel(ModifierIds.temperate), 2, "constantan sword");
        check(helper, blade.getModifierLevel(TFModifiers.PEWTER_GUARD.getId()), 0, "weapon cannot guard");
        check(helper, blade.getModifierLevel(TFModifiers.STEADY_STATE.getId()), 0, "weapon cannot trigger steady state");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void pewterGuardRatio(GameTestHelper helper)
    {
        var target = wearer(helper);
        var source = target.damageSources().playerAttack(helper.makeMockPlayer());
        suit(target, MaterialIds.pewter, MaterialIds.bronze, 0);
        target.setAbsorptionAmount(15);
        for (int[] point : new int[][] {{40, 0}, {30, 0}, {25, 8}, {20, 16}, {10, 32}, {1, 32}})
        {
            target.setHealth(point[0]);
            check(helper, reduction(target, source), point[1], "pewter at " + point[0] + "/40");
        }
        suit(target, MaterialIds.pewter, MaterialIds.pewter, 0);
        check(helper, reduction(target, source), 48, "eight levels share one cap");
        target.setHealth(20);
        check(helper, reduction(target, source), 32, "cap applies after health scaling");
        check(helper, reduction(target, target.damageSources().fellOutOfWorld()), 0, "void bypasses guard");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void steadyStateDuration(GameTestHelper helper)
    {
        var target = wearer(helper);
        var attacker = helper.makeMockPlayer();
        var first = target.damageSources().playerAttack(attacker);
        var second = target.damageSources().playerAttack(helper.makeMockPlayer());
        suit(target, MaterialIds.constantan, MaterialIds.constantan, 2);
        helper.runAfterDelay(2, () -> {
            check(helper, target.getArmorValue(), 14, "constantan armor");
            check(helper, target.getAttributeValue(Attributes.ARMOR_TOUGHNESS), 8, "constantan toughness");
            check(helper, target.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE), 0.2, "constantan knockback resistance");
            target.setAbsorptionAmount(20);
            check(helper, hit(target, first), 0, "absorbed attack");
            check(helper, reduction(target, first), 0, "absorbed attack must not trigger steady state");
            target.setAbsorptionAmount(0);
            float raw = CombatRules.getDamageAfterAbsorb(12, 14, 8);
            check(helper, hit(target, first), raw, "opening hit");
            check(helper, reduction(target, second), 48, "sixteen levels and another attacker");
            check(helper, hit(target, second), raw * 0.52f, "active protection on another attack");
            check(helper, reduction(target, first), 48, "repeated hits do not stack");
        });
        helper.runAfterDelay(20, () -> hit(target, second));
        helper.runAfterDelay(43, () -> {
            check(helper, reduction(target, first), 48, "second hit refreshed duration");
            hit(target, TinkerDamageTypes.source(helper.getLevel().registryAccess(), TinkerDamageTypes.BLEEDING, attacker));
        });
        helper.runAfterDelay(59, () -> check(helper, reduction(target, first), 48, "active after 39 ticks"));
        helper.runAfterDelay(60, () -> {
            check(helper, reduction(target, first), 0, "bleeding did not refresh duration");
            hit(target, target.damageSources().generic());
            check(helper, reduction(target, first), 0, "environment cannot activate steady state");
            helper.succeed();
        });
    }
}
