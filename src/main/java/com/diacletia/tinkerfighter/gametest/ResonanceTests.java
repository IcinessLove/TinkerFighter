package com.diacletia.tinkerfighter.gametest;

import com.diacletia.tinkerfighter.TinkerFighter;
import com.diacletia.tinkerfighter.content.modifier.RecurrentProtectionModule;
import com.diacletia.tinkerfighter.library.TFMaterialIds;
import com.diacletia.tinkerfighter.library.TFUtil;
import com.diacletia.tinkerfighter.registry.TFEffects;
import com.diacletia.tinkerfighter.registry.TFModifiers;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import slimeknights.tconstruct.library.materials.definition.MaterialId;
import slimeknights.tconstruct.library.materials.definition.MaterialVariant;
import slimeknights.tconstruct.library.materials.definition.MaterialVariantId;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.tools.context.ToolAttackContext;
import slimeknights.tconstruct.library.tools.nbt.MaterialNBT;
import slimeknights.tconstruct.library.tools.nbt.ModDataNBT;
import slimeknights.tconstruct.library.tools.nbt.ModifierNBT;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;
import slimeknights.tconstruct.library.tools.stat.ToolStats;
import slimeknights.tconstruct.tools.TinkerTools;
import slimeknights.tconstruct.tools.data.ModifierIds;
import slimeknights.tconstruct.tools.data.material.MaterialIds;

@GameTestHolder(TinkerFighter.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ResonanceTests
{
    private static MaterialVariant part(MaterialId id)
    {
        return MaterialVariant.of((MaterialVariantId) id);
    }

    private static ToolStack sword()
    {
        var item = TinkerTools.sword.get();
        var wood = part(MaterialIds.wood);
        return ToolStack.createTool(item, item.getToolDefinition(), MaterialNBT.of(part(TFMaterialIds.SONIC_STEEL), wood, wood));
    }

    private static void hit(GameTestHelper helper, ToolStack tool, LivingEntity victim, float charge, float expected)
    {
        var attacker = helper.makeMockPlayer();
        var ctx = ToolAttackContext.attacker(attacker).target(victim).cooldown(charge).build();
        float before = victim.getHealth();
        var entry = tool.getModifier(TFModifiers.RESONANCE.getId());
        TFModifiers.RESONANCE.get().afterMeleeHit(tool, entry, ctx, 1);
        float loss = before - victim.getHealth();
        helper.assertTrue(Math.abs(loss - expected) < 0.0001f, "resonance health loss " + loss + ", expected " + expected);
    }

    private static void speed(LivingEntity victim, int level)
    {
        victim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 200, level - 1));
    }

    @GameTest(template = "empty")
    public static void resonanceWeaponCap(GameTestHelper helper)
    {
        var target = helper.makeMockPlayer();
        var tool = sword();
        speed(target, 16);
        hit(helper, tool, target, 1, 1.5f);
        hit(helper, tool, target, 0.25f, 1);
        tool.addModifier(ModifierIds.emerald, 1);
        hit(helper, tool, target, 1, 1.875f);

        var item = TinkerTools.cleaver.get();
        var sonic = part(TFMaterialIds.SONIC_STEEL);
        var wood = part(MaterialIds.wood);
        var cleaver = ToolStack.createTool(item, item.getToolDefinition(), MaterialNBT.of(sonic, wood, wood, sonic));
        // 数据包可改武器倍率。原版劈刀 1.5，TMM 的劈刀 1.3。共振 II 预期分别是 4.5 和 3.9。
        float cap = 3 * cleaver.getMultiplier(ToolStats.ATTACK_DAMAGE);
        hit(helper, cleaver, target, 1, cap);
        cleaver.addModifier(ModifierIds.emerald, 1);
        hit(helper, cleaver, target, 1, cap * 1.25f);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void resonanceAfterRecurrent(GameTestHelper helper)
    {
        var item = TinkerTools.plateArmor.get(ArmorItem.Type.CHESTPLATE);
        var iron = part(MaterialIds.iron);
        var armor = ToolStack.createTool(item, item.getToolDefinition(), MaterialNBT.of(iron, iron));
        armor.addModifier(new ModifierId("tconstruct", "recurrent_protection"), 5);
        var victims = new LivingEntity[3];
        for (int i = 0; i < victims.length; i++)
        {
            victims[i] = helper.spawn(EntityType.PIG, new BlockPos(i, 1, 1));
            victims[i].setItemSlot(EquipmentSlot.CHEST, armor.createStack().copy());
        }
        helper.runAfterDelay(2, () -> {
            for (int i = 0; i < victims.length; i++)
            {
                // 重复 I 既是一个状态等级，又会抵扣 1 点。原始 1、2、3 先变为 0、1、2，再封顶。
                var victim = victims[i];
                speed(victim, 3 + 4 * i);
                victim.addEffect(new MobEffectInstance(RecurrentProtectionModule.effect(), 100));
                hit(helper, sword(), victim, 1, Math.min(i, 1.5f));
            }
            helper.succeed();
        });
    }

    public static final class LateBlock
    {
        private final LivingEntity target;
        private float raw;

        private LateBlock(LivingEntity target)
        {
            this.target = target;
        }

        @SubscribeEvent(priority = EventPriority.LOWEST)
        public void onDamage(LivingDamageEvent event)
        {
            if (event.getEntity() == target && event.getSource().is(DamageTypes.INDIRECT_MAGIC))
            {
                raw = event.getAmount();
                event.setAmount(Math.max(0, raw - 1));
            }
        }
    }

    @GameTest(template = "empty")
    public static void resonanceFinalDamageOrder(GameTestHelper helper)
    {
        var victim = helper.spawn(EntityType.PIG, new BlockPos(1, 1, 1));
        speed(victim, 19);
        victim.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 200));
        victim.setAbsorptionAmount(1);
        var guard = new LateBlock(victim);
        MinecraftForge.EVENT_BUS.register(guard);
        try
        {
            // 5 原伤 × 80% - 1 黄心 - 1 末段格挡 = 2，再封顶为 1.5。
            hit(helper, sword(), victim, 1, 1.5f);
            helper.assertTrue(Math.abs(guard.raw - 3) < 0.0001f && victim.getAbsorptionAmount() == 0,
                    "mitigation order, LOWEST saw " + guard.raw);
        }
        finally
        {
            MinecraftForge.EVENT_BUS.unregister(guard);
        }
        victim.removeAllEffects();
        var before = victim.getHealth();
        TFUtil.magicDamage(victim, helper.makeMockPlayer(), 4);
        helper.assertTrue(Math.abs(before - victim.getHealth() - 4) < 0.0001f, "ordinary magic was capped");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void resonanceBeforeWitherHeart(GameTestHelper helper)
    {
        var victim = helper.spawn(EntityType.PIG, new BlockPos(1, 1, 1));
        var item = TinkerTools.slimesuit.get(ArmorItem.Type.CHESTPLATE);
        var armor = ToolStack.createTool(item, item.getToolDefinition(),
                MaterialNBT.of(part(TFMaterialIds.JADEITE), part(TFMaterialIds.LIQUID_WITHER)));
        victim.setItemSlot(EquipmentSlot.CHEST, armor.createStack());
        speed(victim, 24);
        victim.setHealth(2);
        hit(helper, sword(), victim, 1, 1.5f);
        helper.assertTrue(!victim.hasEffect(TFEffects.WITHER_HEART_COOLDOWN.get()), "surviving cap consumed wither heart");
        hit(helper, sword(), victim, 1, 0);
        helper.assertTrue(victim.hasEffect(TFEffects.WITHER_HEART_COOLDOWN.get()), "lethal resonance missed wither heart");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void resonanceArrowSnapshot(GameTestHelper helper)
    {
        var shooter = helper.makeMockPlayer();
        var target = helper.spawn(EntityType.PIG, new BlockPos(1, 1, 1));
        speed(target, 24);
        var bow = TinkerTools.longbow.get();
        var wood = part(MaterialIds.wood);
        var tool = ToolStack.createTool(bow, bow.getToolDefinition(),
                MaterialNBT.of(part(TFMaterialIds.SONIC_STEEL), wood, wood, part(MaterialIds.string)));
        tool.addModifier(ModifierIds.emerald, 1);
        var entry = tool.getModifier(TFModifiers.RESONANCE.getId());
        var arrow = new Arrow(helper.getLevel(), shooter);
        var data = new ModDataNBT();
        var resonance = TFModifiers.RESONANCE.get();
        resonance.onProjectileLaunch(tool, entry, shooter, arrow, arrow, data, true);
        shooter.setItemSlot(EquipmentSlot.MAINHAND, sword().createStack());
        for (var recorded : new boolean[]{true, false})
        {
            float before = target.getHealth();
            resonance.onProjectileHitEntity(ModifierNBT.EMPTY, recorded ? data : new ModDataNBT(), entry, arrow,
                    new EntityHitResult(target), shooter, target);
            float loss = before - target.getHealth();
            helper.assertTrue(Math.abs(loss - (recorded ? 1.875f : 1.5f)) < 0.0001f, "arrow cap " + loss + " recorded=" + recorded);
        }
        helper.succeed();
    }
}
