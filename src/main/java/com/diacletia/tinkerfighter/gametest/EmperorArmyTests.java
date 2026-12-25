package com.diacletia.tinkerfighter.gametest;

import com.diacletia.tinkerfighter.TinkerFighter;
import com.diacletia.tinkerfighter.library.AbilityCooldown;
import com.diacletia.tinkerfighter.library.TFMaterialIds;
import com.diacletia.tinkerfighter.registry.TFModifiers;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.CombatRules;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler.FluidAction;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.registries.ForgeRegistries;
import slimeknights.tconstruct.fluids.TinkerFluids;
import slimeknights.tconstruct.library.materials.definition.MaterialId;
import slimeknights.tconstruct.library.materials.definition.MaterialVariant;
import slimeknights.tconstruct.library.materials.definition.MaterialVariantId;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.fluid.FluidEffectContext;
import slimeknights.tconstruct.library.modifiers.fluid.FluidEffectManager;
import slimeknights.tconstruct.library.modifiers.modules.capacity.OverslimeModule;
import slimeknights.tconstruct.library.tools.capability.fluid.ToolTankHelper;
import slimeknights.tconstruct.library.tools.context.ToolAttackContext;
import slimeknights.tconstruct.library.tools.helper.ToolAttackUtil;
import slimeknights.tconstruct.library.tools.helper.ToolBuildHandler;
import slimeknights.tconstruct.library.tools.item.IModifiable;
import slimeknights.tconstruct.library.tools.nbt.MaterialNBT;
import slimeknights.tconstruct.library.tools.nbt.ModDataNBT;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;
import slimeknights.tconstruct.library.tools.stat.ToolStats;
import slimeknights.tconstruct.tools.TinkerTools;
import slimeknights.tconstruct.tools.data.ModifierIds;
import slimeknights.tconstruct.tools.data.material.MaterialIds;

import java.util.List;
import java.util.UUID;

@GameTestHolder(TinkerFighter.MOD_ID)
@PrefixGameTestTemplate(false)
public class EmperorArmyTests
{
    private static final ResourceLocation ROTATION = TinkerFighter.getResource("slime_army_rotation");
    private static final String COOLDOWNS = "tinkerfighter.slime_army_cooldowns";
    private static final OverslimeModule SLIME = OverslimeModule.INSTANCE;

    private static MaterialVariant part(MaterialId material)
    {
        return MaterialVariant.of((MaterialVariantId)material);
    }

    static Pig target(GameTestHelper helper)
    {
        // 这些是真实爆炸。让目标远离测试结构，避免黏钢及余烬黏液破坏邻近测试的方块。
        var target = helper.spawn(EntityType.PIG, new BlockPos(1, 1, 1));
        target.setNoGravity(true);
        target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);
        target.setHealth(100);
        // 测试结构的绝对高度随世界变化。爆炸先计算遮挡再破坏方块，必须让目标从一开始就处于空场。
        target.setPos(target.getX(), helper.getLevel().getMaxBuildHeight() + 30.5, target.getZ());
        return target;
    }

    private static void strike(ToolStack tool, Player player, LivingEntity target, float charge, float damage)
    {
        var entry = tool.getModifier(TFModifiers.SLIME_ARMY.getId());
        var context = new ToolAttackContext(player, player, InteractionHand.MAIN_HAND, target, target, false, charge, false);
        entry.getHook(ModifierHooks.MELEE_HIT).afterMeleeHit(tool, entry, context, damage);
    }

    @GameTest(template = "empty")
    public static void emperorArmyMelee(GameTestHelper helper)
    {
        var player = helper.makeMockPlayer();
        var emperor = part(TFMaterialIds.EMPEROR_SLIME);
        var sword = TinkerTools.sword.get();
        var knight = part(MaterialIds.knightslime);
        var blade = ToolStack.createTool(sword, sword.getToolDefinition(), MaterialNBT.of(emperor, emperor, knight));
        var victim = target(helper);
        helper.assertTrue(blade.getModifierLevel(TFModifiers.SLIME_ARMY.getId()) == 2, "two emperor parts");
        SLIME.setAmountRaw(blade.getPersistentData(), 0);
        strike(blade, player, victim, 1, 4);
        SLIME.setAmountRaw(blade.getPersistentData(), 1);
        strike(blade, player, victim, 0.5f, 4);
        strike(blade, player, victim, 1, 0);
        helper.assertTrue(SLIME.getAmount(blade) == 1 && !blade.getPersistentData().contains(ROTATION),
                "empty or uncharged or no damage cannot proc");
        strike(blade, player, victim, 1, 4);
        var now = player.level().getGameTime();
        var state = blade.getPersistentData().get(ROTATION, CompoundTag::getCompound);
        helper.assertTrue(SLIME.getAmount(blade) == 0 && state.getLong("next") == now + 140
                && player.getPersistentData().getCompound(COOLDOWNS).getLong("knightslime") == now + 140
                && state.getString("last").equals("knightslime"), "one level with partial overslime " + state);

        var cleaver = TinkerTools.cleaver.get();
        var mixed = ToolStack.createTool(cleaver, cleaver.getToolDefinition(), MaterialNBT.of(emperor, knight,
                part(MaterialIds.queensSlime), part(MaterialIds.queensSlime)));
        mixed.addModifier(AbilityCooldown.SPILLING.id(), 1);
        var tank = ToolTankHelper.TANK_HELPER;
        tank.setFluid(mixed, new FluidStack(TinkerFluids.moltenGold.get(), 500));
        SLIME.setAmountRaw(mixed.getPersistentData(), 4);
        strike(mixed, player, victim, 1, 4);
        var rotation = mixed.getPersistentData().get(ROTATION, CompoundTag::getCompound);
        long period = Math.round(180 / Math.sqrt(mixed.getStats().get(ToolStats.ATTACK_SPEED)));
        helper.assertTrue(rotation.getString("last").equals("queens_slime") && rotation.getLong("next") == now + Math.round(period / 3f),
                "skip previous weapon's knight, count both queen parts " + rotation);
        strike(mixed, player, victim, 1, 4);
        helper.assertTrue(SLIME.getAmount(mixed) == 3 && tank.getFluid(mixed).getAmount() == 500
                && AbilityCooldown.SPILLING.isReady(player), "same-tick repeat, tank or normal spilling cooldown");
        // 仅将工具间隔提前到期。第一件皇后仍在冷却，第二件应能独立触发。
        rotation.putLong("next", now);
        mixed.getPersistentData().put(ROTATION, rotation);
        var nextVictim = target(helper);
        strike(mixed, player, nextVictim, 1, 4);
        rotation = mixed.getPersistentData().get(ROTATION, CompoundTag::getCompound);
        var cooldowns = player.getPersistentData().getCompound(COOLDOWNS);
        helper.assertTrue(SLIME.getAmount(mixed) == 2 && rotation.getString("last").equals("queens_slime#2")
                && cooldowns.getLong("queens_slime") == now + period && cooldowns.getLong("queens_slime#2") == now + period,
                "each queen part must have its own speed-based cooldown " + rotation);
        rotation.putLong("next", now);
        mixed.getPersistentData().put(ROTATION, rotation);
        strike(mixed, player, nextVictim, 1, 4);
        helper.assertTrue(SLIME.getAmount(mixed) == 2, "all three parts are on cooldown");
        cooldowns.putLong("knightslime", now);
        strike(mixed, player, nextVictim, 1, 4);
        helper.assertTrue(SLIME.getAmount(mixed) == 1
                && mixed.getPersistentData().get(ROTATION, CompoundTag::getCompound).getString("last").equals("knightslime"),
                "round robin after cooldown");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void emperorArmyTwinSlimesteel(GameTestHelper helper)
    {
        var player = helper.makeMockPlayer();
        var steel = part(MaterialIds.slimesteel);
        var sword = TinkerTools.sword.get();
        var tool = ToolStack.createTool(sword, sword.getToolDefinition(),
                MaterialNBT.of(steel, part(TFMaterialIds.EMPEROR_SLIME), steel));
        SLIME.setAmountRaw(tool.getPersistentData(), 4);
        var victim = target(helper);
        victim.setNoAi(true);
        // 不改冷却数据，直接在两次 90 刻间隔的边界前后攻击。
        helper.runAfterDelay(1, () -> {
            strike(tool, player, victim, 1, 4);
            var state = tool.getPersistentData().get(ROTATION, CompoundTag::getCompound);
            helper.assertTrue(SLIME.getAmount(tool) == 3 && state.getString("last").equals("slimesteel")
                    && state.getLong("next") == player.level().getGameTime() + 90, "first steel " + state);
        });
        helper.runAfterDelay(90, () -> {
            strike(tool, player, victim, 1, 4);
            helper.assertTrue(SLIME.getAmount(tool) == 3, "89 ticks is too early");
        });
        helper.runAfterDelay(91, () -> {
            strike(tool, player, victim, 1, 4);
            var state = tool.getPersistentData().get(ROTATION, CompoundTag::getCompound);
            helper.assertTrue(SLIME.getAmount(tool) == 2 && state.getString("last").equals("slimesteel#2"),
                    "second steel at 90 ticks " + state);
        });
        helper.runAfterDelay(180, () -> {
            strike(tool, player, victim, 1, 4);
            helper.assertTrue(SLIME.getAmount(tool) == 2, "179 ticks is too early");
        });
        helper.runAfterDelay(181, () -> {
            strike(tool, player, victim, 1, 4);
            var state = tool.getPersistentData().get(ROTATION, CompoundTag::getCompound);
            helper.assertTrue(SLIME.getAmount(tool) == 1 && state.getString("last").equals("slimesteel"),
                    "first steel ready again at 180 ticks " + state);
            victim.discard();
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void emperorArmySharedPartCooldown(GameTestHelper helper)
    {
        var player = helper.makeMockPlayer();
        var emperor = part(TFMaterialIds.EMPEROR_SLIME);
        var steel = part(MaterialIds.slimesteel);
        var victim = target(helper);
        long now = player.level().getGameTime();
        // 模拟旧存档的同名冷却。弓的第一件黏钢应跳过，第二件仍可触发。
        var cooldowns = new CompoundTag();
        cooldowns.putLong("slimesteel", now + 50);
        player.getPersistentData().put(COOLDOWNS, cooldowns);
        var bow = TinkerTools.longbow.get();
        var built = ToolStack.createTool(bow, bow.getToolDefinition(), MaterialNBT.of(emperor, steel, steel, part(MaterialIds.string)));
        SLIME.setAmountRaw(built.getPersistentData(), 3);
        var stack = built.createStack();
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        var tool = ToolStack.from(stack);
        var entry = tool.getModifier(TFModifiers.SLIME_ARMY.getId());
        var arrow = new Arrow(helper.getLevel(), player);
        var tag = new ModDataNBT();
        entry.getHook(ModifierHooks.PROJECTILE_LAUNCH).onProjectileLaunch(tool, entry, player, arrow, arrow, tag, true);
        entry.getHook(ModifierHooks.PROJECTILE_HIT).onProjectileHitEntity(tool.getModifiers(), tag, entry, arrow,
                new EntityHitResult(victim), player, victim);
        var reloaded = ToolStack.from(stack);
        var state = reloaded.getPersistentData().get(ROTATION, CompoundTag::getCompound);
        helper.assertTrue(SLIME.getAmount(reloaded) == 2 && state.getString("last").equals("slimesteel#2")
                && state.getLong("next") == now + 90 && cooldowns.getLong("slimesteel") == now + 50
                && cooldowns.getLong("slimesteel#2") == now + 180, "duplicate bow parts " + state);

        var sword = TinkerTools.sword.get();
        var blade = ToolStack.createTool(sword, sword.getToolDefinition(), MaterialNBT.of(steel, steel, emperor));
        SLIME.setAmountRaw(blade.getPersistentData(), 3);
        strike(blade, player, victim, 1, 4);
        helper.assertTrue(SLIME.getAmount(blade) == 3 && !blade.getPersistentData().contains(ROTATION),
                "switching weapons must not reset either steel cooldown");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void emperorArmyLongbowImpact(GameTestHelper helper)
    {
        checkLongbow(helper, MaterialIds.knightslime, 15);
        checkLongbow(helper, MaterialIds.queensSlime, 12);
        checkLongbow(helper, MaterialIds.cinderslime, 12);
        helper.succeed();
    }

    private static void checkLongbow(GameTestHelper helper, MaterialId ally, int expected)
    {
        var player = helper.makeMockPlayer();
        var victim = target(helper);
        var level = helper.getLevel();
        player.setPos(victim.getX(), victim.getY(), victim.getZ() - 4);
        var bow = TinkerTools.longbow.get();
        var emperor = part(TFMaterialIds.EMPEROR_SLIME);
        var built = ToolStack.createTool(bow, bow.getToolDefinition(), MaterialNBT.of(emperor,
                part(ally), emperor, part(MaterialIds.string)));
        SLIME.setAmountRaw(built.getPersistentData(), 20);
        var stack = built.createStack();
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(net.minecraft.world.item.Items.ARROW, 5));
        // 发射走长弓实际使用流程，让匠魂将词条与发射器标记传到箭上，再通过 Forge 命中事件结算。
        bow.use(level, player, InteractionHand.MAIN_HAND);
        bow.releaseUsing(stack, level, player, stack.getUseDuration() - 40);
        var arrow = level.getEntitiesOfClass(Arrow.class, player.getBoundingBox().inflate(3), a -> a.getOwner() == player)
                .stream().findFirst().orElseThrow(() -> new IllegalStateException("longbow did not shoot a vanilla arrow"));
        var tool = ToolStack.from(stack);
        int afterLaunch = SLIME.getAmount(tool);
        float health = victim.getHealth();
        boolean cancelled = net.minecraftforge.event.ForgeEventFactory.onProjectileImpact(arrow, new EntityHitResult(victim));
        int afterImpact = SLIME.getAmount(ToolStack.from(stack));
        helper.assertTrue(!cancelled && afterImpact == afterLaunch - 2 && health - victim.getHealth() == expected,
                "longbow impact " + ally + ": cancelled " + cancelled + " overslime " + afterLaunch + " -> " + afterImpact
                        + " health " + health + " -> " + victim.getHealth());
        arrow.discard();
        victim.discard();
    }

    /** 实际普攻会同时扣除武器伤害，这里只记录命中该目标的爆炸部分。 */
    public static final class BlastTrace
    {
        private final LivingEntity victim;
        private float damage;

        BlastTrace(LivingEntity victim)
        {
            this.victim = victim;
        }

        @SubscribeEvent
        public void onDamage(LivingDamageEvent event)
        {
            if (event.getEntity() == victim && event.getSource().is(DamageTypeTags.IS_EXPLOSION))
                damage += event.getAmount();
        }
    }

    @GameTest(template = "empty")
    public static void emperorArmyExplosionDamage(GameTestHelper helper)
    {
        // 基础爆心伤害先取整，只有近战军队再按武器倍率缩放。
        checkBlasts(helper, MaterialIds.knightslime, TinkerFluids.moltenKnightslime.get(), 8, 15);
        checkBlasts(helper, MaterialIds.queensSlime, TinkerFluids.moltenQueensSlime.get(), 6, 12);
        checkBlasts(helper, MaterialIds.cinderslime, TinkerFluids.moltenCinderslime.get(), 6, 12);
        helper.succeed();
    }

    private static void checkBlasts(GameTestHelper helper, MaterialId ally, Fluid fluid, int first, int second)
    {
        var player = helper.makeMockPlayer();
        var victim = target(helper);
        var trace = new BlastTrace(victim);
        MinecraftForge.EVENT_BUS.register(trace);
        try
        {
            var emperor = part(TFMaterialIds.EMPEROR_SLIME);
            var cleaver = TinkerTools.cleaver.get();
            var blade = ToolStack.createTool(cleaver, cleaver.getToolDefinition(), MaterialNBT.of(emperor, emperor, part(ally), part(ally)));
            float factor = (1 + blade.getMultiplier(ToolStats.ATTACK_DAMAGE)) / 2;
            blade.addModifier(ModifierIds.emerald, 1);
            SLIME.setAmountRaw(blade.getPersistentData(), 20);
            player.setItemInHand(InteractionHand.MAIN_HAND, blade.createStack());
            var context = ToolAttackContext.attacker(player).target(victim).cooldown(1).baseDamage(4).build();
            ToolAttackUtil.performAttack(ToolStack.from(player.getMainHandItem()), context);
            helper.assertTrue(Math.abs(trace.damage - second * factor) < 0.001f,
                    ally + " melee army II explosion with emerald " + trace.damage + " expected " + second * factor);

            // 使用普通流体入口，分别检查喷溅、玻璃箭头的弹体上下文以及方块爆炸。
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            var effects = FluidEffectManager.INSTANCE.find(fluid);
            int unit = effects.getAmount(fluid);
            var arrow = new Arrow(helper.getLevel(), player);
            for (int level = 1; level <= 2; level++)
            {
                int expected = level == 1 ? first : second;
                int amount = level * unit;
                float before = victim.getHealth();
                var splash = FluidEffectContext.builder(helper.getLevel()).user(player).target(victim, victim);
                effects.applyToEntity(new FluidStack(fluid, amount), level, splash, FluidAction.EXECUTE);
                helper.assertTrue(Math.abs(before - victim.getHealth() - expected) < 0.001f, ally + " splash " + level + " damage " + (before - victim.getHealth()));
                before = victim.getHealth();
                var projectile = FluidEffectContext.builder(helper.getLevel()).user(player).projectile(arrow)
                        .location(victim.position()).target(victim, victim);
                effects.applyToEntity(new FluidStack(fluid, amount), level, projectile, FluidAction.EXECUTE);
                helper.assertTrue(Math.abs(before - victim.getHealth() - expected) < 0.001f, ally + " arrow " + level + " damage " + (before - victim.getHealth()));
                before = victim.getHealth();
                var hit = new BlockHitResult(victim.position(), Direction.UP, victim.blockPosition().below(), false);
                var block = FluidEffectContext.builder(helper.getLevel()).user(player).block(hit);
                effects.applyToBlock(new FluidStack(fluid, amount), level, block, FluidAction.EXECUTE);
                helper.assertTrue(Math.abs(before - victim.getHealth() - expected) < 0.001f, ally + " block " + level + " damage " + (before - victim.getHealth()));
            }
        }
        finally
        {
            MinecraftForge.EVENT_BUS.unregister(trace);
            victim.discard();
        }
    }

    @GameTest(template = "empty")
    public static void emperorArmyLightWeaponNormalHit(GameTestHelper helper)
    {
        var player = helper.makeMockPlayer();
        var victim = target(helper);
        var dagger = TinkerTools.dagger.get();
        var tool = ToolStack.createTool(dagger, dagger.getToolDefinition(),
                MaterialNBT.of(part(TFMaterialIds.EMPEROR_SLIME), part(MaterialIds.knightslime)));
        helper.assertTrue(tool.getMultiplier(ToolStats.ATTACK_DAMAGE) < 1, "expected a light weapon");
        strike(tool, player, victim, 1, 4);
        helper.assertTrue(Math.abs(100 - victim.getHealth() - 8) < 0.001f, "normal hit must keep full base blast");
        victim.discard();
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void emperorArmySlowBlade(GameTestHelper helper)
    {
        var player = helper.makeMockPlayer();
        var victim = target(helper);
        victim.getAttribute(Attributes.ARMOR).setBaseValue(20);
        victim.getAttribute(Attributes.ARMOR_TOUGHNESS).setBaseValue(12);
        var emperor = part(TFMaterialIds.EMPEROR_SLIME);
        var axe = TinkerTools.broadAxe.get();
        var tool = ToolStack.createTool(axe, axe.getToolDefinition(),
                MaterialNBT.of(emperor, emperor, emperor, part(MaterialIds.knightslime)));
        SLIME.setAmountRaw(tool.getPersistentData(), 20);
        strike(tool, player, victim, 1, 4);
        var state = tool.getPersistentData().get(ROTATION, CompoundTag::getCompound);
        long expiry = player.level().getGameTime() + 200;
        helper.assertTrue(state.getLong("next") == expiry && SLIME.getAmount(tool) == 17
                        && player.getPersistentData().getCompound(COOLDOWNS).getLong("knightslime") == expiry,
                "slow axe must cap at 10 seconds and still cost 3 " + state);
        float expected = CombatRules.getDamageAfterAbsorb(22 * 1.325f, 20, 12);
        helper.assertTrue(Math.abs(100 - victim.getHealth() - expected) < 0.001f,
                "scale must apply before armor, expected " + expected + " got " + (100 - victim.getHealth()));
        victim.discard();
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void emperorArmySkillBonus(GameTestHelper helper) throws ReflectiveOperationException
    {
        if (ModList.get().isLoaded("tinkersmastermind"))
        {
            // 复用 TMM 蓄力劈和居合实际分发路径。未装武士刀时，借用劈刀验证居合的范围攻击。
            var cleaver = TinkerTools.cleaver.get();
            checkSkill(helper, cleaver, false, 1.5f, 22 * 1.15f * 1.5f, false);
            if (ModList.get().isLoaded("tinkers_katanas"))
            {
                var katana = ForgeRegistries.ITEMS.getValue(new ResourceLocation("tinkers_katanas", "katana"));
                helper.assertTrue(katana instanceof IModifiable, "Tinkers' Katanas is loaded but its katana is missing");
                checkSkill(helper, (IModifiable)katana, true, 2f, 35.2f, false);
                checkSkill(helper, (IModifiable)katana, true, 2f, 35.2f, true);
            }
            else checkSkill(helper, cleaver, true, 2f, 22 * 1.15f * 2f, false);
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void emperorArmyGreatsword(GameTestHelper helper) throws ReflectiveOperationException
    {
        if (ModList.get().isLoaded("tinkersmastermind"))
        {
            var item = ForgeRegistries.ITEMS.getValue(new ResourceLocation("tinkersmastermind", "greatsword"));
            helper.assertTrue(item instanceof IModifiable, "TMM greatsword missing");
            // 骑士爆炸 III 基础 22，TMM 大剑的实际直击倍率依次为 1、1.5、2。
            checkSkill(helper, (IModifiable)item, false, 1f, 27.5f, false);
            checkSkill(helper, (IModifiable)item, false, 1.5f, 35.75f, false);
            checkSkill(helper, (IModifiable)item, false, 2f, 44f, false);
        }
        helper.succeed();
    }

    private static void checkSkill(GameTestHelper helper, IModifiable weapon, boolean area, float skill,
                                   float expected, boolean armored) throws ReflectiveOperationException
    {
        var player = new FakePlayer(helper.getLevel(), new GameProfile(UUID.randomUUID(), "ArmySkill"));
        player.setGameMode(GameType.SURVIVAL);
        var victim = target(helper);
        player.setPos(victim.getX() - 2, victim.getY(), victim.getZ());
        player.setOnGround(true);
        var emperor = part(TFMaterialIds.EMPEROR_SLIME);
        boolean greatsword = weapon.getToolDefinition().getId().equals(new ResourceLocation("tinkersmastermind", "greatsword"));
        var knight = part(MaterialIds.knightslime);
        var stack = ToolBuildHandler.buildItemFromMaterials(weapon, greatsword
                ? MaterialNBT.of(emperor, emperor, emperor, knight, knight)
                : MaterialNBT.of(emperor, emperor, armored ? knight : emperor, knight));
        // 隔离普攻磨损，只测掌控 II 和军队 III 主动消耗的覆层。
        if (greatsword) stack.getOrCreateTag().putBoolean("Unbreakable", true);
        var tool = ToolStack.from(stack);
        if (armored)
        {
            // 两统帅两骑士，首部件特性均衡，配穿甲 III。穿甲在本刀直伤和爆炸前生效。
            tool.getPersistentData().putString(ModifierIds.rebalanced, "traits");
            tool.addModifier(ModifierIds.rebalanced, 1);
            tool.addModifier(ModifierIds.pierce, 3);
            helper.assertTrue(tool.getModifierLevel(TFModifiers.SLIME_ARMY.getId()) == 3
                    && tool.getModifierLevel(ModifierIds.overwield) == 2, "expected Slime Army III and Overwield II");
            victim.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.NETHERITE_HELMET));
            victim.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.NETHERITE_CHESTPLATE));
            victim.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.NETHERITE_LEGGINGS));
            victim.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.NETHERITE_BOOTS));
            victim.tick();
            helper.assertTrue(victim.getArmorValue() == 20 && victim.getAttributeValue(Attributes.ARMOR_TOUGHNESS) == 12,
                    "netherite target missing armor attributes");
        }
        SLIME.setAmountRaw(tool.getPersistentData(), 20);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        player.getAttributes().addTransientAttributeModifiers(stack.getAttributeModifiers(EquipmentSlot.MAINHAND));
        float attack = (float)player.getAttributeValue(Attributes.ATTACK_DAMAGE);
        String combat = "net.qiuyu.tinkersmastermind.combat.";
        Class<?> stateType = Class.forName(combat + "ActionState");
        Class<?> dispatcher = Class.forName(combat + "ActionDispatcher");
        Class<?> charge = Class.forName(combat + "ChargeAttackModule");
        Class<?> input = Class.forName(combat + "ChargeAttackModule$Input");
        Object state = stateType.getMethod("get", Player.class).invoke(null, player);
        helper.assertTrue(state != null, "TMM player state missing");
        stateType.getMethod("setAttackStrength", Player.class, float.class).invoke(null, player, 1f);
        Object module = charge.getMethod("find", ItemStack.class, input)
                .invoke(null, stack, input.getField(area ? "RIGHT" : "LEFT").get(null));
        if (!area || weapon != TinkerTools.cleaver.get())
        {
            helper.assertTrue(module != null, "TMM charge module missing for " + stack.getItem());
            float ticks = (float)charge.getMethod("fullTime", Player.class).invoke(module, player);
            // 大剑在第 34、64 刻提升直击倍率，继续蓄力增加剑气，直击倍率保持 2。
            if (greatsword && skill < 2f) ticks = skill == 1f ? 33f : 34f;
            float actual = (float)charge.getMethod("releaseDamage", Player.class, float.class).invoke(module, player, ticks);
            helper.assertTrue(Math.abs(actual - skill) < 0.001f, "unexpected charge multiplier " + actual);
            skill = actual;
        }
        var trace = new BlastTrace(victim);
        MinecraftForge.EVENT_BUS.register(trace);
        try
        {
            if (area)
            {
                var hitAll = dispatcher.getDeclaredMethod("hitAll", ServerPlayer.class, stateType, List.class,
                        float.class, float.class, float.class, charge, boolean.class);
                hitAll.setAccessible(true);
                hitAll.invoke(null, player, state, List.of(victim), skill, 1f, 0f, module, true);
            }
            else
            {
                var strike = dispatcher.getDeclaredMethod("strike", ServerPlayer.class, stateType, float.class,
                        Entity.class, Class.forName(combat + "WeaponMove$MoveEffect"));
                strike.setAccessible(true);
                strike.invoke(null, player, state, skill, victim, null);
            }
            if (greatsword)
            {
                float direct = 100 - victim.getHealth() - trace.damage;
                helper.assertTrue(Math.abs(direct - attack * skill) < 0.001f, "greatsword physical damage " + direct);
                int remaining = SLIME.getAmount(ToolStack.from(stack));
                helper.assertTrue(remaining == 20 - 2 - 3, "expected Overwield II + Army III, remaining " + remaining);
            }
            if (armored)
            {
                helper.assertTrue(victim.getArmorValue() == 17, "pierce III did not apply");
                expected = CombatRules.getDamageAfterAbsorb(expected, 17, 12);
                float direct = CombatRules.getDamageAfterAbsorb(attack * skill, 17, 12);
                TinkerFighter.LOGGER.info("Netherite, Pierce III, physical {}, blast {}, total {}", direct, trace.damage, 100 - victim.getHealth());
                helper.assertTrue(Math.abs(100 - victim.getHealth() - direct - expected) < 0.001f,
                        "unexpected total after netherite armor " + (100 - victim.getHealth()));
            }
            TinkerFighter.LOGGER.info("Slime Army test, {} skill x{} dealt {} explosion damage",
                    ForgeRegistries.ITEMS.getKey(stack.getItem()), skill, trace.damage);
            helper.assertTrue(Math.abs(trace.damage - expected) < 0.001f,
                    "TMM skill x" + skill + " expected " + expected + " blast got " + trace.damage + " hp " + victim.getHealth());
        }
        finally
        {
            MinecraftForge.EVENT_BUS.unregister(trace);
            victim.discard();
        }
    }

    @GameTest(template = "empty")
    public static void emperorSlimesteelArrow(GameTestHelper helper)
    {
        var player = helper.makeMockPlayer();
        var bow = TinkerTools.longbow.get();
        var emperor = part(TFMaterialIds.EMPEROR_SLIME);
        var built = ToolStack.createTool(bow, bow.getToolDefinition(), MaterialNBT.of(emperor,
                part(MaterialIds.slimesteel), emperor, part(MaterialIds.string)));
        SLIME.setAmountRaw(built.getPersistentData(), 5);
        var stack = built.createStack();
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        var tool = ToolStack.from(stack);
        var entry = tool.getModifier(TFModifiers.SLIME_ARMY.getId());
        var arrow = new Arrow(helper.getLevel(), player);
        var tag = new ModDataNBT();
        entry.getHook(ModifierHooks.PROJECTILE_LAUNCH).onProjectileLaunch(tool, entry, player, arrow, arrow, tag, true);
        var victim = target(helper);
        victim.setDeltaMovement(0, 0, 0);
        entry.getHook(ModifierHooks.PROJECTILE_HIT).onProjectileHitEntity(tool.getModifiers(), tag, entry, arrow,
                new EntityHitResult(victim), player, victim);
        double speed = victim.getDeltaMovement().length();
        helper.assertTrue(Math.abs(speed - 1.0) < 0.001 && SLIME.getAmount(ToolStack.from(stack)) == 3,
                "expected army II arrow to push at 1.0 for 2 overslime, got " + speed + " overslime " + SLIME.getAmount(ToolStack.from(stack))
                        + " seen " + net.minecraft.world.level.Explosion.getSeenPercent(victim.position(), victim) + " near "
                        + helper.getLevel().getEntities((net.minecraft.world.entity.Entity)null, victim.getBoundingBox().inflate(1)).contains(victim));
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void emperorArmyRanged(GameTestHelper helper)
    {
        var player = helper.makeMockPlayer();
        var bow = TinkerTools.longbow.get();
        var emperor = part(TFMaterialIds.EMPEROR_SLIME);
        var built = ToolStack.createTool(bow, bow.getToolDefinition(), MaterialNBT.of(emperor,
                part(MaterialIds.cinderslime), emperor, part(MaterialIds.string)));
        SLIME.setAmountRaw(built.getPersistentData(), 5);
        var stack = built.createStack();
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        var tool = ToolStack.from(stack);
        var entry = tool.getModifier(TFModifiers.SLIME_ARMY.getId());
        helper.assertTrue(entry.getLevel() == 2, "bow army level");
        var launch = entry.getHook(ModifierHooks.PROJECTILE_LAUNCH);
        var impact = entry.getHook(ModifierHooks.PROJECTILE_HIT);
        var arrows = new Arrow[]{new Arrow(helper.getLevel(), player), new Arrow(helper.getLevel(), player)};
        var tags = new ModDataNBT[]{new ModDataNBT(), new ModDataNBT()};
        for (int i = 0; i < 2; i++)
            launch.onProjectileLaunch(tool, entry, player, arrows[i], arrows[i], tags[i], i == 0);
        helper.assertTrue(SLIME.getAmount(tool) == 5, "a miss does not consume overslime");
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        var victim = target(helper);
        impact.onProjectileHitEntity(tool.getModifiers(), tags[0], entry, arrows[0], new EntityHitResult(victim), player, victim);
        helper.assertTrue(SLIME.getAmount(tool) == 5 && !tool.getPersistentData().contains(ROTATION), "discarded launcher");
        player.getInventory().setItem(8, stack);
        for (int i = 0; i < 2; i++)
            helper.assertTrue(!impact.onProjectileHitEntity(tool.getModifiers(), tags[i], entry, arrows[i],
                    new EntityHitResult(victim), player, victim), "army must not consume the normal projectile hit");
        var reloaded = ToolStack.from(stack);
        helper.assertTrue(SLIME.getAmount(reloaded) == 3
                && reloaded.getPersistentData().get(ROTATION, CompoundTag::getCompound).getLong("next") == player.level().getGameTime() + 180
                && reloaded.getPersistentData().get(ROTATION, CompoundTag::getCompound).getString("last").equals("cinderslime"),
                "multishot should consume two once, even after moving to inventory");
        helper.succeed();
    }
}
