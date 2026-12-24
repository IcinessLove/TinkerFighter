package com.diacletia.tinkerfighter.gametest;

import com.diacletia.tinkerfighter.TinkerFighter;
import com.diacletia.tinkerfighter.content.modifier.GrooveModifier;
import com.diacletia.tinkerfighter.content.modifier.RecurrentProtectionModule;
import com.diacletia.tinkerfighter.library.TFCooldowns;
import com.diacletia.tinkerfighter.library.TFMaterialIds;
import com.diacletia.tinkerfighter.registry.TFEffects;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.CombatRules;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import slimeknights.tconstruct.library.materials.definition.MaterialId;
import slimeknights.tconstruct.library.materials.definition.MaterialVariant;
import slimeknights.tconstruct.library.materials.definition.MaterialVariantId;
import slimeknights.tconstruct.library.tools.context.ToolAttackContext;
import slimeknights.tconstruct.library.tools.helper.ToolAttackUtil;
import slimeknights.tconstruct.library.tools.item.IModifiable;
import slimeknights.tconstruct.library.tools.nbt.MaterialNBT;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;
import slimeknights.tconstruct.tools.TinkerTools;
import slimeknights.tconstruct.tools.data.material.MaterialIds;

import java.util.ArrayList;
import java.util.List;

@GameTestHolder(TinkerFighter.MOD_ID)
@PrefixGameTestTemplate(false)
public final class SpeedVibrationTests
{
    private static void equip(LivingEntity target, MaterialId helmet)
    {
        for (ArmorItem.Type type : ArmorItem.Type.values())
        {
            var material = MaterialVariant.of((MaterialVariantId) (type == ArmorItem.Type.HELMET ? helmet : TFMaterialIds.HIGH_SPEED_STEEL));
            Item item = TinkerTools.plateArmor.get(type);
            ToolStack armor = ToolStack.createTool(item, ((IModifiable) item).getToolDefinition(), MaterialNBT.of(material, material));
            target.setItemSlot(type.getSlot(), armor.createStack());
        }
    }

    /** 只在测试的同步 hurt 调用期间监听，直接核对两段的来源、顺序及护甲前后事件。 */
    public static final class Trace
    {
        private final LivingEntity target;
        private final DamageSource source;
        private final List<String> events = new ArrayList<>();
        private final boolean cancelSecond;
        private int attacks;

        Trace(LivingEntity target, DamageSource source, boolean cancelSecond)
        {
            this.target = target;
            this.source = source;
            this.cancelSecond = cancelSecond;
        }

        @SubscribeEvent(priority = EventPriority.HIGHEST)
        public void attack(LivingAttackEvent event)
        {
            if (event.getEntity() == target && event.getSource() == source)
            {
                events.add("attack");
                if (++attacks == 2 && cancelSecond)
                {
                    event.setCanceled(true);
                }
            }
        }

        @SubscribeEvent(priority = EventPriority.HIGHEST)
        public void hurt(LivingHurtEvent event)
        {
            if (event.getEntity() == target && event.getSource() == source)
            {
                events.add("hurt " + event.getAmount());
            }
        }

        @SubscribeEvent
        public void damage(LivingDamageEvent event)
        {
            if (event.getEntity() == target && event.getSource() == source)
            {
                events.add("damage");
            }
        }
    }

    private static void hit(GameTestHelper helper, LivingEntity target, DamageSource source, float amount,
                            boolean cancelSecond, String... expected)
    {
        Trace trace = new Trace(target, source, cancelSecond);
        MinecraftForge.EVENT_BUS.register(trace);
        try
        {
            target.hurt(source, amount);
        }
        finally
        {
            MinecraftForge.EVENT_BUS.unregister(trace);
        }
        helper.assertTrue(trace.events.equals(List.of(expected)), "expected " + List.of(expected) + ", got " + trace.events);
    }

    @GameTest(template = "empty")
    public static void vibrationFrames(GameTestHelper helper)
    {
        Pig pig = helper.spawn(EntityType.PIG, new BlockPos(1, 1, 1));
        pig.setNoAi(true);
        pig.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);
        pig.setHealth(100);
        equip(pig, TFMaterialIds.CARBORUNDUM);
        var source = helper.getLevel().damageSources().playerAttack(helper.makeMockPlayer());
        helper.runAfterDelay(2, () -> {
            hit(helper, pig, source, 16, false, "attack", "hurt 8.0", "damage", "attack", "hurt 8.0", "damage");
            helper.assertTrue(pig.invulnerableTime == 20, "initial invulnerability changed");
            // 至坚 II 每段各挡 1，再各自经过护甲。
            checkLoss(helper, pig, 2 * afterArmor(pig, 7));
            helper.runAfterDelay(1, () -> {
                helper.assertTrue(pig.invulnerableTime == 19, "next tick invulnerability changed: " + pig.invulnerableTime);
                hit(helper, pig, source, 15, false, "attack");
                hit(helper, pig, source, 22, false, "attack", "hurt 6.0", "damage");
                helper.assertTrue(pig.invulnerableTime == 19, "a stronger follow-up reset the cooldown");
                checkLoss(helper, pig, 2 * afterArmor(pig, 7) + afterArmor(pig, 5));
                hit(helper, pig, source, 22, false, "attack");
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty")
    public static void vibrationPlayer(GameTestHelper helper)
    {
        var player = helper.makeMockPlayer();
        equip(player, TFMaterialIds.HIGH_SPEED_STEEL);
        var source = helper.getLevel().damageSources().playerAttack(helper.makeMockPlayer());
        var cooldown = TFEffects.SPEED_VIBRATION_COOLDOWN.get();
        hit(helper, player, helper.getLevel().damageSources().magic(), 2, false, "attack", "hurt 2.0", "damage");
        helper.assertTrue(TFCooldowns.isReady(player, cooldown), "magic used the cooldown");
        player.invulnerableTime = 0;
        hit(helper, player, source, 2, false, "attack", "hurt 1.0", "damage", "attack", "hurt 1.0", "damage");
        helper.assertTrue(TFCooldowns.remaining(player, cooldown) == 28, "level VIII cooldown");
        helper.assertTrue(TFCooldowns.overlayFraction(player, player.getItemBySlot(EquipmentSlot.CHEST)) == 1f, "missing cooldown overlay");
        player.invulnerableTime = 0;
        hit(helper, player, source, 6, false, "attack", "hurt 6.0", "damage");
        player.invulnerableTime = 0;
        player.removeEffect(cooldown);
        hit(helper, player, source, 6, true, "attack", "hurt 3.0", "damage", "attack");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void vibrationCooldown(GameTestHelper helper)
    {
        Pig pig = helper.spawn(EntityType.PIG, new BlockPos(1, 1, 1));
        pig.setNoAi(true);
        pig.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);
        pig.setHealth(100);
        equip(pig, TFMaterialIds.HIGH_SPEED_STEEL);
        var source = helper.getLevel().damageSources().mobAttack(helper.spawn(EntityType.PIG, new BlockPos(2, 1, 1)));
        var cooldown = TFEffects.SPEED_VIBRATION_COOLDOWN.get();
        helper.runAtTickTime(2, () -> {
            hit(helper, pig, source, 8, false, "attack", "hurt 4.0", "damage", "attack", "hurt 4.0", "damage");
            equip(pig, MaterialIds.iron);
            helper.assertTrue(TFCooldowns.remaining(pig, cooldown) == 28, "gear swap changed the active cooldown");
        });
        helper.runAtTickTime(29, () -> {
            helper.assertTrue(TFCooldowns.remaining(pig, cooldown) == 1, "incorrect cooldown before expiry");
            hit(helper, pig, source, 4, false, "attack", "hurt 4.0", "damage");
        });
        helper.runAtTickTime(30, () -> {
            // 冷却结束后追击，只有超过上一击的 2 点差额拆分。
            hit(helper, pig, source, 6, false, "attack", "hurt 1.0", "damage", "attack", "hurt 1.0", "damage");
            helper.assertTrue(TFCooldowns.remaining(pig, cooldown) == 30, "new attack did not use level VI");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void vibrationOffhand(GameTestHelper helper)
    {
        var attacker = helper.makeMockPlayer();
        var target = helper.makeMockPlayer();
        equip(target, TFMaterialIds.HIGH_SPEED_STEEL);
        var iron = MaterialVariant.of((MaterialVariantId) MaterialIds.iron);
        var item = TinkerTools.veinHammer.get();
        var hammer = ToolStack.createTool(item, item.getToolDefinition(), MaterialNBT.of(iron, iron, iron, iron));
        attacker.setItemInHand(InteractionHand.OFF_HAND, hammer.createStack());
        var offhand = ToolAttackContext.attacker(attacker).target(target).slot(EquipmentSlot.OFFHAND, InteractionHand.OFF_HAND)
                .cooldown(1).baseDamage(4).build();
        var cooldown = TFEffects.SPEED_VIBRATION_COOLDOWN.get();
        float before = target.getHealth();
        ToolAttackUtil.performAttack(hammer, offhand);
        helper.assertTrue(target.getHealth() < before && TFCooldowns.isReady(target, cooldown), "offhand hammer must hit without splitting");
        var main = ToolAttackContext.attacker(attacker).target(target).cooldown(1).baseDamage(12).build();
        target.invulnerableTime = 0;
        hit(helper, target, main.makeDamageSource(), 12, false, "attack", "hurt 6.0", "damage", "attack", "hurt 6.0", "damage");
        helper.assertTrue(TFCooldowns.remaining(target, cooldown) == 28, "main hand did not trigger after offhand");
        target.removeEffect(cooldown);
        target.invulnerableTime = 0;
        var arrow = EntityType.ARROW.create(helper.getLevel());
        arrow.setOwner(attacker);
        var ranged = ToolAttackContext.attacker(attacker).target(target).slot(EquipmentSlot.OFFHAND, InteractionHand.OFF_HAND)
                .projectile(arrow).cooldown(1).baseDamage(4).build();
        hit(helper, target, ranged.makeDamageSource(), 4, false, "attack", "hurt 2.0", "damage", "attack", "hurt 2.0", "damage");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void vibrationRecurrent(GameTestHelper helper)
    {
        Pig pig = helper.spawn(EntityType.PIG, new BlockPos(1, 1, 1));
        pig.setNoAi(true);
        equip(pig, MaterialIds.hepatizon);
        var attacker = helper.makeMockPlayer();
        Item sword = TinkerTools.sword.get();
        var wood = MaterialVariant.of((MaterialVariantId) MaterialIds.wood);
        var grit = MaterialVariant.of((MaterialVariantId) TFMaterialIds.CARBORUNDUM);
        attacker.setItemInHand(InteractionHand.MAIN_HAND, ToolStack.createTool(sword,
                ((IModifiable) sword).getToolDefinition(), MaterialNBT.of(grit, wood, wood)).createStack());
        var source = helper.getLevel().damageSources().playerAttack(attacker);
        helper.runAfterDelay(2, () -> {
            hit(helper, pig, source, 16, false, "attack", "hurt 8.0", "damage", "attack", "hurt 8.0", "damage");
            // 复现 II：第一段给重复 III，第二段当场减 3 × 0.4。
            var effect = pig.getEffect(RecurrentProtectionModule.effect());
            helper.assertTrue(effect != null && effect.getAmplifier() == 2, "expected three recurrent stacks");
            helper.assertTrue(GrooveModifier.marks(pig) == 0 && GrooveModifier.breakReduction(pig) == 1,
                    "the second vibration hit must consume both marks and apply Groove I");
            checkLoss(helper, pig, afterArmor(pig, 8) + afterArmor(pig, 6.8f));
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void vibrationLethal(GameTestHelper helper)
    {
        Pig pig = helper.spawn(EntityType.PIG, new BlockPos(1, 1, 1));
        equip(pig, TFMaterialIds.HIGH_SPEED_STEEL);
        pig.setHealth(1);
        var source = helper.getLevel().damageSources().playerAttack(helper.makeMockPlayer());
        hit(helper, pig, source, 20, false, "attack", "hurt 10.0", "damage");
        helper.assertTrue(pig.isDeadOrDying(), "expected first half to kill");
        helper.succeed();
    }

    private static float afterArmor(LivingEntity target, float amount)
    {
        return CombatRules.getDamageAfterAbsorb(amount, target.getArmorValue(), (float) target.getAttributeValue(Attributes.ARMOR_TOUGHNESS));
    }

    private static void checkLoss(GameTestHelper helper, LivingEntity target, float expected)
    {
        float loss = target.getMaxHealth() - target.getHealth();
        helper.assertTrue(Math.abs(loss - expected) < 1e-3, "expected loss " + expected + ", got " + loss);
    }
}
