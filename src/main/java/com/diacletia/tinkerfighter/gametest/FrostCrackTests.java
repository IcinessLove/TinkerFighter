package com.diacletia.tinkerfighter.gametest;

import com.diacletia.tinkerfighter.TinkerFighter;
import com.diacletia.tinkerfighter.content.modifier.FrostCrackModifier;
import com.diacletia.tinkerfighter.content.modifier.LeverageModifier;
import com.diacletia.tinkerfighter.library.OffhandMelee;
import com.diacletia.tinkerfighter.library.TFMaterialIds;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import slimeknights.tconstruct.library.materials.definition.MaterialId;
import slimeknights.tconstruct.library.materials.definition.MaterialVariant;
import slimeknights.tconstruct.library.materials.definition.MaterialVariantId;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.tools.context.ToolAttackContext;
import slimeknights.tconstruct.library.tools.nbt.MaterialNBT;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;
import slimeknights.tconstruct.library.tools.stat.ToolStats;
import slimeknights.tconstruct.tools.TinkerTools;
import slimeknights.tconstruct.tools.data.material.MaterialIds;
import slimeknights.tconstruct.tools.entity.ThrownTool;

import java.util.ArrayList;
import java.util.List;

@GameTestHolder(TinkerFighter.MOD_ID)
@PrefixGameTestTemplate(false)
public final class FrostCrackTests
{
    private static MaterialVariant part(MaterialId id)
    {
        return MaterialVariant.of((MaterialVariantId) id);
    }

    private static ToolStack sword(MaterialId material)
    {
        var item = TinkerTools.sword.get();
        var part = part(material);
        return ToolStack.createTool(item, item.getToolDefinition(), MaterialNBT.of(part, part, part));
    }

    private static DamageSource melee(Player player, LivingEntity target, InteractionHand hand, float charge)
    {
        return ToolAttackContext.attacker(player).target(target).hand(hand).cooldown(charge).build().makeDamageSource();
    }

    private static void check(GameTestHelper helper, LivingEntity target, DamageSource source, float expected)
    {
        float amount = FrostCrackModifier.onHurt(target, source, 10);
        helper.assertTrue(Math.abs(amount - expected) < 0.0001f, "frost damage " + amount + ", expected " + expected);
    }

    @GameTest(template = "empty")
    public static void frostCrackHands(GameTestHelper helper)
    {
        var player = helper.makeMockPlayer();
        var target = helper.spawn(EntityType.PIG, new BlockPos(1, 1, 1));
        var ice = sword(TFMaterialIds.ICE_JADE);
        player.setItemInHand(InteractionHand.MAIN_HAND, sword(MaterialIds.wood).createStack());
        player.setItemInHand(InteractionHand.OFF_HAND, ice.createStack());
        var owner = player.getUUID();
        // 副手半蓄也能留纹。速振在原伤害源上第二次调用不能自碎。
        var first = melee(player, target, InteractionHand.OFF_HAND, 0.5f);
        check(helper, target, first, 10);
        check(helper, target, first, 10);
        var mark = FrostCrackModifier.mark(target, owner);
        int duration = Math.round(24f / ice.getStats().get(ToolStats.ATTACK_SPEED));
        long now = target.level().getGameTime();
        helper.assertTrue(mark != null && mark.level() == 3 && mark.isLit(now) && mark.isLit(now + duration - 1)
                && !mark.isLit(now + duration), "offhand mark level or lifetime");
        helper.assertTrue(FrostCrackModifier.window(2) == 12 && FrostCrackModifier.window(0) == 24
                && FrostCrackModifier.window(100) == 1, "attack speed scaling");
        var other = helper.makeMockPlayer();
        check(helper, target, melee(other, target, InteractionHand.MAIN_HAND, 1), 10);
        check(helper, target, player.damageSources().indirectMagic(player, player), 10);
        LeverageModifier.setAttackStrengthTicker(player, 100);
        check(helper, target, melee(player, target, InteractionHand.MAIN_HAND, 0.9f), 10);
        check(helper, target, melee(player, target, InteractionHand.OFF_HAND, 0.4f), 10);
        helper.assertTrue(FrostCrackModifier.mark(target, owner) == mark, "partial hit changed an active mark");
        // TMM 技能可显式提供满蓄攻击上下文，即便玩家此时的主手冷却已锁到零。
        player.resetAttackStrengthTicker();
        var main = melee(player, target, InteractionHand.MAIN_HAND, 1);
        check(helper, target, main, 12.4f);
        helper.assertTrue(FrostCrackModifier.mark(target, owner) == null, "shatter did not consume mark");
        check(helper, target, melee(player, target, InteractionHand.MAIN_HAND, 1), 10);
        helper.assertTrue(FrostCrackModifier.mark(target, owner) == null, "main hand borrowed offhand ice");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void frostCrackHammer(GameTestHelper helper)
    {
        var player = helper.makeMockPlayer();
        var target = helper.spawn(EntityType.PIG, new BlockPos(1, 1, 1));
        var item = TinkerTools.veinHammer.get();
        var ice = part(TFMaterialIds.ICE_JADE);
        var hammer = ToolStack.createTool(item, item.getToolDefinition(), MaterialNBT.of(ice, ice, part(MaterialIds.bone), ice));
        hammer.addModifier(new ModifierId("tconstruct", "dual_wielding"), 1);
        player.setItemInHand(InteractionHand.MAIN_HAND, sword(MaterialIds.wood).createStack());

        // 矿脉锤第三槽用骨头坚韧绑定结，其他部件用冰玉。主手碎冰时凝裂 III 加 24%，特性均衡升到 IV 后加 32%。
        player.setItemInHand(InteractionHand.OFF_HAND, hammer.createStack());
        check(helper, target, melee(player, target, InteractionHand.OFF_HAND, 1), 10);
        check(helper, target, melee(player, target, InteractionHand.MAIN_HAND, 1), 12.4f);
        var rebalanced = new ModifierId("tconstruct", "rebalanced");
        hammer.getPersistentData().putString(rebalanced, "traits");
        hammer.addModifier(rebalanced, 1);
        player.setItemInHand(InteractionHand.OFF_HAND, hammer.createStack());
        check(helper, target, melee(player, target, InteractionHand.OFF_HAND, 1), 10);
        check(helper, target, melee(player, target, InteractionHand.MAIN_HAND, 1), 13.2f);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void frostCrackVanilla(GameTestHelper helper)
    {
        var player = helper.makeMockPlayer();
        var target = helper.spawn(EntityType.PIG, new BlockPos(1, 1, 1));
        var blade = new ItemStack(Items.IRON_SWORD);
        player.setItemInHand(InteractionHand.MAIN_HAND, blade);
        player.getAttributes().addTransientAttributeModifiers(blade.getAttributeModifiers(EquipmentSlot.MAINHAND));
        var arrow = new Arrow(helper.getLevel(), player);
        FrostCrackModifier.markArrow(arrow, 2, 1);
        check(helper, target, player.damageSources().arrow(arrow, player), 10);
        float before = target.getHealth();
        LeverageModifier.setAttackStrengthTicker(player, 100);
        player.attack(target);
        helper.assertTrue(Math.abs(before - target.getHealth() - 6.96f) < 0.0001f,
                "full vanilla iron sword must shatter level II after the attack bar resets, got " + (before - target.getHealth()));
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void frostCrackArrows(GameTestHelper helper)
    {
        var player = helper.makeMockPlayer();
        var target = helper.spawn(EntityType.PIG, new BlockPos(1, 1, 1));
        var first = new Arrow(helper.getLevel(), player);
        var side = new Arrow(helper.getLevel(), player);
        for (var arrow : List.of(first, side))
        {
            arrow.setShotFromCrossbow(true);
            FrostCrackModifier.markArrow(arrow, 2, 2);
            FrostCrackModifier.onArrowJoin(arrow, player);
        }
        check(helper, target, player.damageSources().arrow(first, player), 10);
        var mark = FrostCrackModifier.mark(target, player.getUUID());
        helper.assertTrue(mark != null && mark.expireAt() - mark.createdAt() == 12, "arrow speed snapshot");
        helper.runAfterDelay(1, () -> {
            check(helper, target, player.damageSources().arrow(side, player), 10);
            var weak = new Arrow(helper.getLevel(), player);
            FrostCrackModifier.onArrowJoin(weak, player);
            weak.setCritArrow(true);
            check(helper, target, player.damageSources().arrow(weak, player), 10);
            helper.assertTrue(FrostCrackModifier.mark(target, player.getUUID()) == mark, "same volley or half draw consumed ice");
            helper.runAfterDelay(1, () -> {
                var full = new Arrow(helper.getLevel(), player);
                full.setCritArrow(true);
                FrostCrackModifier.onArrowJoin(full, player);
                full.setCritArrow(false);
                check(helper, target, player.damageSources().arrow(full, player), 11.6f);
                helper.assertTrue(FrostCrackModifier.mark(target, player.getUUID()) == null, "plain full arrow did not shatter");
                helper.succeed();
            });
        });
    }

    /** 直接调用匠魂标枪的实体命中入口，验证攻击上下文、伤害源和副手恢复。 */
    private static final class ThrownJavelin extends ThrownTool
    {
        private ThrownJavelin(Player player, ToolStack tool, float charge)
        {
            super(player.level(), player, tool.createStack(), charge, 1, 1);
        }

        private void strike(LivingEntity victim)
        {
            victim.invulnerableTime = 0;
            onHitEntity(new EntityHitResult(victim));
        }
    }

    private static ToolStack javelin(MaterialId material)
    {
        var item = TinkerTools.javelin.get();
        var part = part(material);
        return ToolStack.createTool(item, item.getToolDefinition(), MaterialNBT.of(part, part, part, part));
    }

    @GameTest(template = "empty")
    public static void frostCrackThrownTool(GameTestHelper helper)
    {
        var player = helper.makeMockPlayer();
        var target = helper.spawn(EntityType.PIG, new BlockPos(1, 1, 1));
        target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);
        target.setHealth(100);
        var plain = javelin(MaterialIds.wood);
        var ice = javelin(TFMaterialIds.ICE_JADE);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD));
        float hp = target.getHealth();
        new ThrownJavelin(player, plain, 1).strike(target);
        float baseline = hp - target.getHealth();
        helper.assertTrue(baseline > 0, "javelin dealt no damage");
        new ThrownJavelin(player, ice, 1).strike(target);
        var mark = FrostCrackModifier.mark(target, player.getUUID());
        helper.assertTrue(mark != null && mark.level() == 4 && mark.expireAt() - mark.createdAt()
                == FrostCrackModifier.window(ice.getStats().get(ToolStats.ATTACK_SPEED)), "thrown ice mark");
        LeverageModifier.setAttackStrengthTicker(player, 100);
        new ThrownJavelin(player, plain, 0.5f).strike(target);
        helper.assertTrue(FrostCrackModifier.mark(target, player.getUUID()) == mark, "half throw consumed ice");
        player.resetAttackStrengthTicker();
        hp = target.getHealth();
        new ThrownJavelin(player, plain, 1).strike(target);
        helper.assertTrue(Math.abs(hp - target.getHealth() - baseline * 1.32f) < 0.0001f
                && FrostCrackModifier.mark(target, player.getUUID()) == null, "full throw did not shatter ice IV");
        helper.assertTrue(target.getLastDamageSource() instanceof OffhandMelee hit && !hit.tinkerfighter$isOffhandMelee()
                && player.getOffhandItem().is(Items.SHIELD), "throw counted as offhand melee or replaced shield");
        helper.succeed();
    }

    public static final class Trace
    {
        private final DamageSource source;
        private final List<Float> hits = new ArrayList<>();

        private Trace(DamageSource source)
        {
            this.source = source;
        }

        @SubscribeEvent
        public void onHurt(LivingHurtEvent event)
        {
            if (event.getSource() == source) hits.add(event.getAmount());
        }
    }

    @GameTest(template = "empty")
    public static void frostCrackVibration(GameTestHelper helper)
    {
        var player = helper.makeMockPlayer();
        var target = helper.spawn(EntityType.PIG, new BlockPos(1, 1, 1));
        var item = TinkerTools.plateArmor.get(ArmorItem.Type.CHESTPLATE);
        var steel = part(TFMaterialIds.HIGH_SPEED_STEEL);
        var armor = ToolStack.createTool(item, item.getToolDefinition(), MaterialNBT.of(steel, steel));
        target.setItemSlot(EquipmentSlot.CHEST, armor.createStack());
        helper.runAfterDelay(2, () -> {
            player.setItemInHand(InteractionHand.MAIN_HAND, sword(TFMaterialIds.ICE_JADE).createStack());
            check(helper, target, melee(player, target, InteractionHand.MAIN_HAND, 1), 10);
            var source = melee(player, target, InteractionHand.MAIN_HAND, 1);
            var trace = new Trace(source);
            MinecraftForge.EVENT_BUS.register(trace);
            try
            {
                target.hurt(source, 10);
            }
            finally
            {
                MinecraftForge.EVENT_BUS.unregister(trace);
            }
            helper.assertTrue(trace.hits.size() == 2 && trace.hits.stream().allMatch(hit -> Math.abs(hit - 6.2f) < 0.0001f),
                    "split damage " + trace.hits);
            helper.assertTrue(FrostCrackModifier.mark(target, player.getUUID()) == null, "split hit reapplied ice");
            helper.succeed();
        });
    }
}
