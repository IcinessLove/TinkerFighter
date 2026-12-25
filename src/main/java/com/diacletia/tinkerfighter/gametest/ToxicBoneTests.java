package com.diacletia.tinkerfighter.gametest;

import com.diacletia.tinkerfighter.TinkerFighter;
import com.diacletia.tinkerfighter.content.effect.BleedingEffect;
import com.diacletia.tinkerfighter.content.modifier.DeathKnellDamage;
import com.diacletia.tinkerfighter.library.TFMaterialIds;
import com.diacletia.tinkerfighter.registry.TFEffects;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import slimeknights.tconstruct.library.materials.definition.MaterialVariant;
import slimeknights.tconstruct.library.materials.definition.MaterialVariantId;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.tools.context.ToolAttackContext;
import slimeknights.tconstruct.library.tools.nbt.MaterialNBT;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;
import slimeknights.tconstruct.library.tools.stat.ToolStats;
import slimeknights.tconstruct.shared.TinkerEffects;
import slimeknights.tconstruct.tools.TinkerTools;

@GameTestHolder(TinkerFighter.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ToxicBoneTests
{
    @GameTest(template = "empty")
    public static void lionheartFeedsDeathKnell(GameTestHelper helper)
    {
        var player = helper.makeMockPlayer();
        var target = helper.spawn(EntityType.PIG, new BlockPos(1, 1, 1));
        var item = TinkerTools.sword.get();
        var withered = MaterialVariant.of((MaterialVariantId)TFMaterialIds.WITHERED);
        var bone = MaterialVariant.of((MaterialVariantId)TFMaterialIds.TOXIC_BONE);
        var tool = ToolStack.createTool(item, item.getToolDefinition(), MaterialNBT.of(bone, withered, withered));
        var context = ToolAttackContext.attacker(player).target(target).cooldown(1).build();
        float health = target.getHealth();
        // 只执行命中后的词条。狮心 II 先挂 40 刻凋零 II，再由催命 I 结算两跳。
        for (var entry : tool.getModifiers())
            entry.getHook(ModifierHooks.MELEE_HIT).afterMeleeHit(tool, entry, context, 1);
        helper.assertTrue(!target.hasEffect(MobEffects.WITHER) && target.getHealth() == health - tool.getMultiplier(ToolStats.ATTACK_DAMAGE),
                "Death Knell I should consume two Wither II ticks on the same hit");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void brittleBleedTiming(GameTestHelper helper)
    {
        var pig = helper.spawn(EntityType.PIG, new BlockPos(1, 1, 1));
        pig.setNoAi(true);
        float hp = pig.getHealth();
        BleedingEffect.addBleed(pig, 1.25f, null);
        helper.runAfterDelay(8, () -> BleedingEffect.addBleed(pig, 1.5f, null));
        helper.runAfterDelay(19, () -> {
            helper.assertTrue(pig.getHealth() == hp, "bleeding before tick 20");
            BleedingEffect.addBleed(pig, 1, null);
        });
        helper.runAfterDelay(20, () -> helper.assertTrue(pig.getHealth() == hp - 1
                && BleedingEffect.getPool(pig) == 2.75f, "new damage shifted the first bleed tick"));
        helper.runAfterDelay(29, () -> helper.assertTrue(BleedingEffect.consume(pig, 1) == 1,
                "expected one early bleed tick"));
        helper.runAfterDelay(39, () -> helper.assertTrue(pig.getHealth() == hp - 1, "early second bleed tick"));
        helper.runAfterDelay(40, () -> helper.assertTrue(pig.getHealth() == hp - 2
                && BleedingEffect.getPool(pig) == 0.75f, "detonation shifted the second bleed tick"));
        helper.runAfterDelay(60, () -> {
            helper.assertTrue(pig.getHealth() == hp - 2.75f && !pig.hasEffect(TFEffects.BLEEDING.get())
                    && BleedingEffect.getPool(pig) == 0, "partial final bleed tick or expiry incorrect");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void deathKnellDamagePool(GameTestHelper helper)
    {
        var attacker = helper.makeMockPlayer();
        var target = helper.spawn(EntityType.COW, new BlockPos(1, 1, 1));
        float before = target.getHealth();
        target.addEffect(new MobEffectInstance(MobEffects.POISON, 23, 1));
        target.addEffect(new MobEffectInstance(MobEffects.WITHER, 41, 1));
        target.addEffect(new MobEffectInstance(TinkerEffects.bleeding.get(), 35, 2));
        target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100, 1));
        BleedingEffect.addBleed(target, 3.5f, attacker);
        target.invulnerableTime = 16;
        DeathKnellDamage.MELEE.detonate(target, attacker, 1, 1, 1);
        helper.assertTrue(before - target.getHealth() == 2.5f && target.invulnerableTime == 16,
                "expected one poison, two wither and two shared bleed ticks without changing i-frames");
        helper.assertTrue(target.getEffect(MobEffects.POISON).getDuration() == 11
                && target.getEffect(MobEffects.WITHER).getDuration() == 1
                && target.getEffect(TinkerEffects.bleeding.get()).getDuration() == 15
                && target.getEffect(TFEffects.BLEEDING.get()).getDuration() == 60
                && BleedingEffect.getPool(target) == 2.5f && target.hasEffect(MobEffects.WEAKNESS),
                "preserve partial intervals, unrelated effects and remaining bleed pool");
        DeathKnellDamage.MELEE.detonate(target, attacker, 1, 1, 1);
        helper.assertTrue(BleedingEffect.getPool(target) == 0.5f && before - target.getHealth() == 3.5f,
                "partial bleed pool");
        DeathKnellDamage.MELEE.detonate(target, attacker, 1, 1, 1);
        DeathKnellDamage.MELEE.detonate(target, attacker, 1, 1, 1);
        helper.assertTrue(before - target.getHealth() == 3.75f && !target.hasEffect(TFEffects.BLEEDING.get())
                && BleedingEffect.getPool(target) == 0, "fractional remainder should pay out exactly once");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void deathKnellConversionByLevel(GameTestHelper helper)
    {
        var attacker = helper.makeMockPlayer();
        var target = helper.spawn(EntityType.IRON_GOLEM, new BlockPos(1, 1, 1));
        for (int level = 1; level <= 5; level++)
        {
            float before = target.getHealth();
            target.addEffect(new MobEffectInstance(MobEffects.POISON, 551));
            target.addEffect(new MobEffectInstance(MobEffects.WITHER, 881));
            target.addEffect(new MobEffectInstance(TinkerEffects.bleeding.get(), 439));
            DeathKnellDamage.MELEE.detonate(target, attacker, level, 1.625f, 1);
            int ticks = level + 1;
            helper.assertTrue(before - target.getHealth() == 3 * ticks * 0.8125f
                    && target.getEffect(MobEffects.POISON).getDuration() == 551 - ticks * 25
                    && target.getEffect(MobEffects.WITHER).getDuration() == 881 - ticks * 40
                    && target.getEffect(TinkerEffects.bleeding.get()).getDuration() == 439 - ticks * 20,
                    "independent per-effect limits at level " + level);
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void deathKnellCapAndCharge(GameTestHelper helper)
    {
        var attacker = helper.makeMockPlayer();
        var target = helper.spawn(EntityType.IRON_GOLEM, new BlockPos(1, 1, 1));
        float before = target.getHealth();
        target.addEffect(new MobEffectInstance(MobEffects.POISON, 200, 3));
        DeathKnellDamage.PROJECTILE.detonate(target, attacker, 5, 1.875f, 0);
        helper.assertTrue(target.getEffect(MobEffects.POISON).getDuration() == 200 && before == target.getHealth(),
                "zero draw must not consume duration");
        DeathKnellDamage.PROJECTILE.detonate(target, attacker, 5, 1.875f, 0.5f);
        helper.assertTrue(before - target.getHealth() == 6 * 0.9375f * 0.5f
                && target.getEffect(MobEffects.POISON).getDuration() == 182, "half draw and poison IV");
        target.removeEffect(MobEffects.POISON);
        target.addEffect(new MobEffectInstance(MobEffects.WITHER, -1));
        before = target.getHealth();
        DeathKnellDamage.PROJECTILE.detonate(target, attacker, 2, 1, 2);
        helper.assertTrue(before - target.getHealth() == 1.5f && target.getEffect(MobEffects.WITHER).isInfiniteDuration(),
                "infinite wither must remain bounded at full draw");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void deathKnellHiddenEffect(GameTestHelper helper)
    {
        var target = helper.spawn(EntityType.PIG, new BlockPos(1, 1, 1));
        var attacker = helper.makeMockPlayer();
        target.addEffect(new MobEffectInstance(MobEffects.POISON, 201));
        target.addEffect(new MobEffectInstance(MobEffects.POISON, 36, 1));
        DeathKnellDamage.MELEE.detonate(target, attacker, 1, 1, 1);
        helper.assertTrue(target.getEffect(MobEffects.POISON).getDuration() == 12, "active poison phase");
        DeathKnellDamage.MELEE.detonate(target, attacker, 1, 1, 1);
        var hidden = target.getEffect(MobEffects.POISON);
        helper.assertTrue(hidden != null && hidden.getAmplifier() == 0 && hidden.getDuration() == 201,
                "restore hidden effect when the last active tick is consumed");
        helper.succeed();
    }
}
