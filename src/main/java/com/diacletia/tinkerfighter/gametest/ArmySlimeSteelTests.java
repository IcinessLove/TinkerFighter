package com.diacletia.tinkerfighter.gametest;

import com.diacletia.tinkerfighter.TinkerFighter;
import com.diacletia.tinkerfighter.library.TFMaterialIds;
import com.diacletia.tinkerfighter.registry.TFModifiers;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler.FluidAction;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import slimeknights.tconstruct.fluids.TinkerFluids;
import slimeknights.tconstruct.library.materials.definition.MaterialVariant;
import slimeknights.tconstruct.library.materials.definition.MaterialVariantId;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.fluid.FluidEffectContext;
import slimeknights.tconstruct.library.modifiers.fluid.FluidEffectManager;
import slimeknights.tconstruct.library.modifiers.modules.capacity.OverslimeModule;
import slimeknights.tconstruct.library.tools.context.ToolAttackContext;
import slimeknights.tconstruct.library.tools.nbt.MaterialNBT;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;
import slimeknights.tconstruct.tools.TinkerTools;
import slimeknights.tconstruct.tools.data.material.MaterialIds;

@GameTestHolder(TinkerFighter.MOD_ID)
@PrefixGameTestTemplate(false)
public class ArmySlimeSteelTests
{
    private static void checkArmy(GameTestHelper helper, LivingEntity target, int level, int available, int cost, double speed)
    {
        var player = helper.makeMockPlayer();
        var emperor = MaterialVariant.of((MaterialVariantId)TFMaterialIds.EMPEROR_SLIME);
        var steel = MaterialVariant.of((MaterialVariantId)MaterialIds.slimesteel);
        var item = TinkerTools.cleaver.get();
        var tool = ToolStack.createTool(item, item.getToolDefinition(),
                MaterialNBT.of(emperor, level >= 2 ? emperor : steel, level >= 3 ? emperor : steel, steel));
        var army = TFModifiers.SLIME_ARMY.getId();
        // 劈刀上保留黏钢部件，第四级用附加词条模拟。
        if (level == 4) tool.addModifier(army, 1);
        var entry = tool.getModifier(army);
        helper.assertTrue(entry.getLevel() == level, "wrong army level " + entry.getLevel());
        var slime = OverslimeModule.INSTANCE;
        slime.setAmountRaw(tool.getPersistentData(), available);
        var context = new ToolAttackContext(player, player, InteractionHand.MAIN_HAND, target, target, false, 1, false);
        target.setDeltaMovement(Vec3.ZERO);
        entry.getHook(ModifierHooks.MELEE_HIT).afterMeleeHit(tool, entry, context, 4);
        double actual = target.getDeltaMovement().length();
        helper.assertTrue(Math.abs(actual - speed) < 0.001,
                "army " + level + " with " + available + " overslime: expected push " + speed + ", got " + actual);
        var state = tool.getPersistentData().get(TinkerFighter.getResource("slime_army_rotation"), CompoundTag::getCompound);
        long now = helper.getLevel().getGameTime();
        int steelParts = Math.max(1, 4 - level);
        helper.assertTrue(slime.getAmount(tool) == available - cost && state.getLong("next") == now + 180 / steelParts
                && player.getPersistentData().getCompound("tinkerfighter.slime_army_cooldowns").getLong("slimesteel") == now + 180,
                "army " + level + " changed overslime cost or cooldown: " + state);
    }

    @GameTest(template = "empty")
    public static void armySlimesteelMelee(GameTestHelper helper)
    {
        // 同一空中目标，同一刻逐次清零速度，避开地形遮挡和附近测试中的生物。
        var target = EmperorArmyTests.target(helper);
        try
        {
            var fluid = TinkerFluids.moltenSlimesteel.get();
            var effects = FluidEffectManager.INSTANCE.find(fluid);
            var context = FluidEffectContext.builder(helper.getLevel()).user(helper.makeMockPlayer()).target(target, target);
            var stack = new FluidStack(fluid, 2 * effects.getAmount(fluid));
            target.setDeltaMovement(Vec3.ZERO);
            int used = effects.applyToEntity(stack, 2, context, FluidAction.EXECUTE);
            double speed = target.getDeltaMovement().length();
            helper.assertTrue(Math.abs(speed - 2) < 0.001, "ordinary slimesteel II should still push at 2, got " + speed
                    + " used " + used + " at " + context.getLocation() + " mob " + target.position() + " seen "
                    + net.minecraft.world.level.Explosion.getSeenPercent(context.getLocation(), target) + " near "
                    + helper.getLevel().getEntities((net.minecraft.world.entity.Entity)null, target.getBoundingBox().inflate(1)).contains(target)
                    + " ignores " + target.ignoreExplosion() + " effects " + effects.entityEffects());

            checkArmy(helper, target, 1, 6, 1, 0.5);
            checkArmy(helper, target, 2, 6, 2, 1);
            checkArmy(helper, target, 3, 6, 3, 1.5);
            checkArmy(helper, target, 4, 6, 4, 2);
            checkArmy(helper, target, 4, 2, 2, 1);
            checkArmy(helper, target, 4, 1, 1, 0.5);
        }
        finally
        {
            target.discard();
        }
        helper.succeed();
    }
}
