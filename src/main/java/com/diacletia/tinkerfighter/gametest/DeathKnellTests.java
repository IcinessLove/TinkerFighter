package com.diacletia.tinkerfighter.gametest;

import com.diacletia.tinkerfighter.TinkerFighter;
import com.diacletia.tinkerfighter.content.modifier.ShotgunModifier;
import com.diacletia.tinkerfighter.library.TFMaterialIds;
import com.diacletia.tinkerfighter.registry.TFModifiers;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import slimeknights.mantle.client.TooltipKey;
import slimeknights.tconstruct.library.materials.definition.MaterialId;
import slimeknights.tconstruct.library.materials.definition.MaterialVariant;
import slimeknights.tconstruct.library.materials.definition.MaterialVariantId;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.interaction.GeneralInteractionModifierHook;
import slimeknights.tconstruct.library.tools.context.ToolAttackContext;
import slimeknights.tconstruct.library.tools.item.ranged.ModifiableCrossbowItem;
import slimeknights.tconstruct.library.tools.nbt.MaterialNBT;
import slimeknights.tconstruct.library.tools.nbt.ModDataNBT;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;
import slimeknights.tconstruct.library.tools.stat.ToolStats;
import slimeknights.tconstruct.tools.TinkerTools;
import slimeknights.tconstruct.tools.data.ModifierIds;
import slimeknights.tconstruct.tools.data.material.MaterialIds;

import java.util.ArrayList;

@GameTestHolder(TinkerFighter.MOD_ID)
@PrefixGameTestTemplate(false)
public class DeathKnellTests
{
    private static MaterialVariant part(MaterialId id)
    {
        return MaterialVariant.of((MaterialVariantId)id);
    }

    private static ToolStack sword()
    {
        var item = TinkerTools.sword.get();
        return ToolStack.createTool(item, item.getToolDefinition(),
                MaterialNBT.of(part(TFMaterialIds.TOXIC_BONE), part(MaterialIds.wood), part(MaterialIds.wood)));
    }

    private static void strike(ToolStack tool, LivingEntity attacker, LivingEntity target, float charge, float damage)
    {
        var entry = tool.getModifier(TFModifiers.DEATH_KNELL.getId());
        var context = ToolAttackContext.attacker(attacker).target(target).cooldown(charge).baseDamage(damage).build();
        entry.getHook(ModifierHooks.MELEE_HIT).afterMeleeHit(tool, entry, context, damage);
    }

    private static void assertStats(GameTestHelper helper, ToolStack tool, String suffix, String rate, int ticks, float damage)
    {
        var entry = tool.getModifier(TFModifiers.DEATH_KNELL.getId());
        String cap = slimeknights.tconstruct.library.utils.Util.COMMA_FORMAT.format(damage);
        var lines = new ArrayList<Component>();
        entry.getHook(ModifierHooks.TOOLTIP).addTooltip(tool, entry, null, lines, TooltipKey.SHIFT, TooltipFlag.Default.NORMAL);
        helper.assertTrue(lines.stream().anyMatch(text -> text.getContents() instanceof TranslatableContents line
                        && line.getKey().equals("modifier.tinkerfighter.death_knell." + suffix)
                        && java.util.Arrays.equals(line.getArgs(), rate == null
                        ? new Object[]{ticks, cap} : new Object[]{rate, ticks, cap})),
                "expected " + suffix + " " + rate + " / " + cap + ", got " + lines);
    }

    @GameTest(template = "empty")
    public static void deathKnellShiftStats(GameTestHelper helper)
    {
        var bone = part(TFMaterialIds.TOXIC_BONE);
        var wood = part(MaterialIds.wood);
        var item = TinkerTools.cleaver.get();
        var cleaver = ToolStack.createTool(item, item.getToolDefinition(), MaterialNBT.of(bone, wood, wood, bone));
        assertStats(helper, sword(), "stat", "50%", 2, 1);
        assertStats(helper, cleaver, "stat", "75%", 3, 2.25f);
        cleaver.addModifier(ModifierIds.emerald, 1);
        assertStats(helper, cleaver, "stat", "93.75%", 3, 2.8125f);
        var ranged = TinkerTools.crossbow.get();
        var bow = ToolStack.createTool(ranged, ranged.getToolDefinition(), MaterialNBT.of(bone, wood, part(MaterialIds.string)));
        assertStats(helper, bow, "stat", "50%", 2, 1);
        assertStats(helper, bow, "ranged_stat", "50%", 2, 1);
        bow.addModifier(ModifierIds.emerald, 1);
        assertStats(helper, bow, "ranged_stat", "62.5%", 2, 1.25f);
        bow.addModifier(ModifierIds.multishot, 1);
        bow.addModifier(TFModifiers.SHOTGUN.getId(), 1);
        assertStats(helper, bow, "volley_stat", null, 4, 2.5f);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void deathKnellMeleeScaling(GameTestHelper helper)
    {
        var attacker = helper.makeMockPlayer();
        var target = helper.spawn(EntityType.IRON_GOLEM, new BlockPos(1, 1, 1));
        var item = TinkerTools.cleaver.get();
        var wood = part(MaterialIds.wood);
        var cleaver = ToolStack.createTool(item, item.getToolDefinition(),
                MaterialNBT.of(part(TFMaterialIds.TOXIC_BONE), wood, wood, wood));
        for (var tool : new ToolStack[]{sword(), cleaver})
        {
            for (boolean emerald : new boolean[]{false, true})
            {
                if (emerald) tool.addModifier(ModifierIds.emerald, 1);
                float scale = (tool == cleaver ? 1.5f : 1) * (emerald ? 1.25f : 1);
                helper.assertTrue(tool.getMultiplier(ToolStats.ATTACK_DAMAGE) == scale, "wrong attack multiplier for " + tool.getItem());
                target.addEffect(new MobEffectInstance(MobEffects.POISON, 100));
                float before = target.getHealth();
                strike(tool, attacker, target, 1, 1);
                helper.assertTrue(before - target.getHealth() == scale && target.getEffect(MobEffects.POISON).getDuration() == 50,
                        "first hit must scale by attack multiplier once");
                strike(tool, attacker, target, 1, 1);
                helper.assertTrue(before - target.getHealth() == 2 * scale && !target.hasEffect(MobEffects.POISON),
                        "second hit should spend the remaining ticks immediately");
            }
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void deathKnellRefreshAndRepeat(GameTestHelper helper)
    {
        var attacker = helper.makeMockPlayer();
        var target = helper.spawn(EntityType.IRON_GOLEM, new BlockPos(1, 1, 1));
        var item = TinkerTools.cleaver.get();
        var bone = part(TFMaterialIds.TOXIC_BONE);
        var wood = part(MaterialIds.wood);
        var tool = ToolStack.createTool(item, item.getToolDefinition(), MaterialNBT.of(wood, wood, bone, bone));
        tool.addModifier(ModifierIds.emerald, 1);
        for (int i = 0; i < 3; i++)
        {
            float before = target.getHealth();
            target.addEffect(new MobEffectInstance(MobEffects.POISON, 60, 1));
            target.addEffect(new MobEffectInstance(MobEffects.WITHER, 80));
            strike(tool, attacker, target, 1, 1);
            helper.assertTrue(before - target.getHealth() == 5 * 0.9375f
                    && target.getEffect(MobEffects.POISON).getDuration() == 24 && !target.hasEffect(MobEffects.WITHER),
                    "three poison and two wither ticks per hit after refresh");
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void deathKnellValidHit(GameTestHelper helper)
    {
        var tool = sword();
        var player = helper.makeMockPlayer();
        var target = helper.spawn(EntityType.PIG, new BlockPos(2, 1, 1));
        target.addEffect(new MobEffectInstance(MobEffects.POISON, 50));
        strike(tool, player, target, 0.5f, 1);
        strike(tool, player, target, 1, 0);
        helper.assertTrue(target.getEffect(MobEffects.POISON).getDuration() == 50, "invalid hits consumed poison");
        strike(tool, player, target, 1, 1);
        helper.assertTrue(!target.hasEffect(MobEffects.POISON), "first valid hit should detonate");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void deathKnellHalfDraw(GameTestHelper helper)
    {
        var shooter = new Wolf(EntityType.WOLF, helper.getLevel()) {
            @Override public boolean isUsingItem() { return true; }
            @Override public int getTicksUsingItem() { return 10; }
        };
        var item = TinkerTools.longbow.get();
        var wood = part(MaterialIds.wood);
        var bow = ToolStack.createTool(item, item.getToolDefinition(),
                MaterialNBT.of(part(TFMaterialIds.TOXIC_BONE), wood, wood, part(MaterialIds.string)));
        helper.assertTrue(bow.getMultiplier(ToolStats.ATTACK_DAMAGE) == 1, "plain longbow multiplier");
        bow.addModifier(ModifierIds.emerald, 1);
        bow.getPersistentData().putInt(GeneralInteractionModifierHook.KEY_DRAWTIME, 20);
        var entry = bow.getModifier(TFModifiers.DEATH_KNELL.getId());
        var victim = helper.spawn(EntityType.PIG, new BlockPos(1, 1, 1));
        var arrow = new Arrow(helper.getLevel(), shooter);
        var data = new ModDataNBT();
        entry.getHook(ModifierHooks.PROJECTILE_LAUNCH).onProjectileLaunch(bow, entry, shooter, arrow, arrow, data, true);
        var hook = entry.getHook(ModifierHooks.PROJECTILE_HIT);
        var hit = new EntityHitResult(victim);
        for (int i = 0; i < 2; i++)
            helper.assertTrue(!hook.onProjectileHitEntity(bow.getModifiers(), data, entry, arrow, hit, shooter, victim),
                    "normal projectile hit must not be cancelled");
        victim.addEffect(new MobEffectInstance(MobEffects.POISON, 110));
        helper.runAfterDelay(2, () -> {
            helper.assertTrue(victim.hasEffect(MobEffects.POISON) && victim.getHealth() == 9.375f,
                    "duplicate hook should deal 0.625 once at half draw, got " + (10 - victim.getHealth()));
            helper.succeed();
        });
    }

    private static java.util.List<AbstractArrow> fire(GameTestHelper helper, LivingEntity shooter, boolean emerald)
    {
        var item = TinkerTools.crossbow.get();
        var bow = ToolStack.createTool(item, item.getToolDefinition(),
                MaterialNBT.of(part(TFMaterialIds.TOXIC_BONE), part(MaterialIds.wood), part(MaterialIds.string)));
        if (emerald) bow.addModifier(ModifierIds.emerald, 1);
        bow.addModifier(ModifierIds.multishot, 1);
        bow.addModifier(TFModifiers.SHOTGUN.getId(), 1);
        var pos = helper.absolutePos(new BlockPos(2, 1, 2));
        shooter.setPos(pos.getX(), pos.getY(), pos.getZ());
        var ammo = new ItemStack(Items.ARROW, 3).save(new CompoundTag());
        ModifiableCrossbowItem.fireCrossbow(bow, shooter, false, InteractionHand.MAIN_HAND, ammo);
        var arrows = helper.getLevel().getEntitiesOfClass(AbstractArrow.class, shooter.getBoundingBox().inflate(3),
                arrow -> arrow.isAlive() && arrow.getOwner() == shooter);
        helper.assertTrue(arrows.size() == 3, "expected three arrows");
        arrows.sort(java.util.Comparator.comparing(arrow -> arrow.getPersistentData().getBoolean("tinkerfighter.shotgun_side")));
        for (var arrow : arrows)
        {
            arrow.setPos(pos.getX(), pos.getY() + 10, pos.getZ());
            arrow.setNoGravity(true);
            arrow.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
        }
        helper.runAfterDelay(4, () -> arrows.forEach(AbstractArrow::discard));
        return arrows;
    }

    private static void impact(GameTestHelper helper, AbstractArrow arrow, LivingEntity target)
    {
        boolean cancelled = net.minecraftforge.event.ForgeEventFactory.onProjectileImpact(arrow, new EntityHitResult(target));
        helper.assertTrue(!cancelled, "death knell must not cancel the original arrow hit");
    }

    @GameTest(template = "empty")
    public static void deathKnellShotgun(GameTestHelper helper)
    {
        var shooter = helper.makeMockPlayer();
        var target = helper.spawn(EntityType.COW, new BlockPos(1, 1, 3));
        var other = helper.spawn(EntityType.COW, new BlockPos(2, 1, 3));
        target.addEffect(new MobEffectInstance(MobEffects.POISON, 410));
        other.addEffect(new MobEffectInstance(MobEffects.POISON, 410));
        var arrows = fire(helper, shooter, true);
        for (var arrow : arrows)
        {
            impact(helper, arrow, target);
            impact(helper, arrow, other);
        }
        for (var arrow : fire(helper, shooter, false)) impact(helper, arrow, target);
        helper.runAfterDelay(2, () -> {
            helper.assertTrue(target.getHealth() == 5.5f && other.getHealth() == 7.5f,
                    "each target and each volley get four ticks independently, got " + target.getHealth() + "/" + other.getHealth());
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void deathKnellGlassArrow(GameTestHelper helper)
    {
        var shooter = helper.makeMockPlayer();
        var target = helper.spawn(EntityType.IRON_GOLEM, new BlockPos(1, 1, 3));
        var arrows = fire(helper, shooter, false);
        var main = arrows.get(0);
        var side = arrows.get(1);
        var unrelated = fire(helper, shooter, false).get(1);
        var cold = net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DAMAGE_TYPE,
                new net.minecraft.resources.ResourceLocation("tconstruct", "fluid_cold_ranged"));
        var type = helper.getLevel().registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.DAMAGE_TYPE)
                .getHolderOrThrow(cold);
        helper.assertTrue(ShotgunModifier.hurt(main, target, shooter.damageSources().arrow(main, shooter), 2), "first arrow");
        float before = target.getHealth();
        for (var arrow : new AbstractArrow[]{side, unrelated})
        {
            var fluid = new net.minecraft.world.damagesource.DamageSource(type, arrow, shooter);
            slimeknights.tconstruct.library.tools.helper.ToolAttackUtil.hurtNoInvulnerableTime(target, target, fluid, 1);
            boolean hit = ShotgunModifier.hurt(arrow, target, shooter.damageSources().arrow(arrow, shooter), 2);
            helper.assertTrue(hit == (arrow == side), "glass arrow should only inherit i-frame bypass from its own volley");
        }
        helper.assertTrue(before - target.getHealth() == 3 && target.invulnerableTime == 20,
                "two cold hits and half direct damage from one side arrow, got " + (before - target.getHealth()));
        helper.succeed();
    }

    // 必须保持三箭间没有其他伤害。相邻测试的流体范围伤害会按设计中断同轮连射。
    @GameTest(template = "empty", batch = "death_knell_split_volley")
    public static void deathKnellSplitVolley(GameTestHelper helper)
    {
        var shooter = helper.makeMockPlayer();
        var target = helper.spawn(EntityType.IRON_GOLEM, new BlockPos(1, 1, 3));
        var arrows = fire(helper, shooter, false);
        target.addEffect(new MobEffectInstance(MobEffects.POISON, 419));
        target.addEffect(new MobEffectInstance(MobEffects.WITHER, 56));
        float before = target.getHealth();
        for (int i = 0; i < 3; i++)
        {
            int index = i;
            helper.runAfterDelay(1 + i, () -> {
                if (index == 2) target.addEffect(new MobEffectInstance(MobEffects.WITHER, 219));
                var arrow = arrows.get(index);
                impact(helper, arrow, target);
                var previous = target.getLastDamageSource();
                helper.assertTrue(ShotgunModifier.hurt(arrow, target, shooter.damageSources().arrow(arrow, shooter), 2),
                        "prior detonation blocked arrow " + index + ", previous=" + previous
                                + ", health=" + target.getHealth() + ", i-frames=" + target.invulnerableTime);
                helper.assertTrue(!target.hurt(shooter.damageSources().playerAttack(shooter), 0.25f),
                        "unrelated hit bypassed i-frames");
            });
        }
        helper.runAfterDelay(5, () -> {
            // 直伤 2 + 1 + 1，中毒 2 + 2 + 0 跳，凋零 1 + 0 + 2 跳。
            helper.assertTrue(before - target.getHealth() == 7.5f && target.invulnerableTime > 10,
                    "split volley should deal 4 direct and 3.5 magic, got " + (before - target.getHealth()));
            helper.succeed();
        });
    }
}
