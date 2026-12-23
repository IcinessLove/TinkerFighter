package com.diacletia.tinkerfighter.gametest;

import com.diacletia.tinkerfighter.TinkerFighter;
import com.diacletia.tinkerfighter.content.effect.BleedingEffect;
import com.diacletia.tinkerfighter.content.modifier.DeathKnellDamage;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import slimeknights.tconstruct.library.materials.definition.MaterialVariant;
import slimeknights.tconstruct.library.materials.definition.MaterialVariantId;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.tools.context.ToolAttackContext;
import slimeknights.tconstruct.library.tools.nbt.MaterialNBT;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;
import slimeknights.tconstruct.shared.TinkerEffects;
import slimeknights.tconstruct.tools.TinkerModifiers;
import slimeknights.tconstruct.tools.TinkerTools;
import slimeknights.tconstruct.tools.data.material.MaterialIds;

@GameTestHolder(TinkerFighter.MOD_ID)
@PrefixGameTestTemplate(false)
public class LaceratingTests
{
    private static ToolStack sword(int level)
    {
        var item = TinkerTools.sword.get();
        var nahuatl = MaterialVariant.of((MaterialVariantId)MaterialIds.nahuatl);
        var wood = MaterialVariant.of((MaterialVariantId)MaterialIds.wood);
        return ToolStack.createTool(item, item.getToolDefinition(), MaterialNBT.of(nahuatl, level == 2 ? nahuatl : wood, wood));
    }

    private static void hit(ToolStack tool, Player player, LivingEntity target, float charge)
    {
        var modifier = tool.getModifier(TinkerModifiers.lacerating.getId());
        var context = ToolAttackContext.attacker(player).target(target).cooldown(charge).baseDamage(1).build();
        modifier.getHook(ModifierHooks.MELEE_HIT).afterMeleeHit(tool, modifier, context, 1);
    }

    private static void check(GameTestHelper helper, LivingEntity target, int duration, int amplifier)
    {
        var active = target.getEffect(TinkerEffects.bleeding.get());
        helper.assertTrue(active != null && active.getDuration() == duration && active.getAmplifier() == amplifier,
                "expected bleeding " + duration + " ticks at amplifier " + amplifier + ", got " + active);
    }

    @GameTest(template = "empty")
    public static void laceratingRefresh(GameTestHelper helper)
    {
        var player = helper.makeMockPlayer();
        var bleeding = TinkerEffects.bleeding.get();
        for (int level = 1; level <= 2; level++)
        {
            var blade = sword(level);
            var target = helper.spawn(EntityType.PIG, new BlockPos(level, 1, 1));
            hit(blade, player, target, 0.5f);
            helper.assertTrue(!target.hasEffect(bleeding), "partial attack should not apply bleeding");
            hit(blade, player, target, 1);
            check(helper, target, level * 60 + 19, 0);

            // 脆硬另有独立血池。连续割裂只能刷新匠魂流血，不能累加催命的待结算伤害。
            BleedingEffect.addBleed(target, 1.5f, player);
            for (int i = 0; i < 5; i++) hit(blade, player, target, 1);
            check(helper, target, level * 60 + 19, 0);
            helper.assertTrue(BleedingEffect.getPool(target) == 1.5f, "lacerating changed the brittle bleed pool");
            float before = target.getHealth();
            DeathKnellDamage.MELEE.detonate(target, player, 1, 1, 1);
            check(helper, target, level * 60 + 19 - 40, 0);
            helper.assertTrue(before - target.getHealth() == 1f && BleedingEffect.getPool(target) == 1.5f,
                    "two lacerating ticks should exhaust the shared bleed allowance");
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void laceratingTickPhase(GameTestHelper helper)
    {
        var player = helper.makeMockPlayer();
        var bleeding = TinkerEffects.bleeding.get();
        for (int level = 1; level <= 2; level++)
        {
            var blade = sword(level);
            var target = helper.spawn(EntityType.PIG, new BlockPos(level, 1, 1));
            target.addEffect(new MobEffectInstance(bleeding, 25));
            hit(blade, player, target, 0.5f);
            check(helper, target, 25, 0);
            hit(blade, player, target, 1);
            int refreshed = level == 1 ? 65 : 125;
            check(helper, target, refreshed, 0);

            // 下一跳前每刻都命中，仍在剩余 60 / 120 刻时扣血。随后让真实效果自然耗尽。
            float start = target.getHealth();
            for (int remaining = refreshed; remaining > 0; remaining--)
            {
                if (remaining >= refreshed - 5) hit(blade, player, target, 1);
                check(helper, target, remaining, 0);
                float before = target.getHealth();
                target.getEffect(bleeding).tick(target, () -> {});
                if (target.invulnerableTime > 0) target.invulnerableTime--;
                helper.assertTrue(before - target.getHealth() == (remaining % 20 == 0 ? 1 : 0),
                        "wrong bleeding phase at " + remaining + " ticks remaining");
            }
            helper.assertTrue(start - target.getHealth() == 3 * level, "expected three damage ticks per level");
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void laceratingPreservesExistingBleeds(GameTestHelper helper)
    {
        var blade = sword(1);
        var player = helper.makeMockPlayer();
        var target = helper.spawn(EntityType.PIG, new BlockPos(1, 1, 1));
        var bleeding = TinkerEffects.bleeding.get();
        target.addEffect(new MobEffectInstance(bleeding, 117));
        hit(blade, player, target, 1);
        check(helper, target, 117, 0);
        target.removeEffect(bleeding);
        target.addEffect(new MobEffectInstance(bleeding, 25, 1));
        hit(blade, player, target, 1);
        check(helper, target, 25, 1);
        helper.succeed();
    }
}
