package com.diacletia.tinkerfighter.gametest;

import com.diacletia.tinkerfighter.TinkerFighter;
import com.diacletia.tinkerfighter.content.modifier.FlamewakeFires;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FireBlock;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler.FluidAction;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import slimeknights.tconstruct.fluids.TinkerFluids;
import slimeknights.tconstruct.library.modifiers.fluid.FluidEffectContext;
import slimeknights.tconstruct.library.modifiers.fluid.FluidEffectManager;

@GameTestHolder(TinkerFighter.MOD_ID)
@PrefixGameTestTemplate(false)
public class TimedFluidFireTests
{
    private static void splash(GameTestHelper helper, Player player, Fluid fluid, BlockPos pos, FluidAction action)
    {
        var hit = new BlockHitResult(Vec3.atBottomCenterOf(pos), Direction.UP, pos.below(), false);
        var context = FluidEffectContext.builder(helper.getLevel()).user(player).block(hit);
        var effects = FluidEffectManager.INSTANCE.find(fluid);
        var stack = new FluidStack(fluid, effects.getAmount(fluid));
        helper.assertTrue(effects.applyToBlock(stack, 1, context, action) > 0, "fluid effect did not apply: " + fluid);
    }

    private static void checkFire(GameTestHelper helper, BlockPos pos, boolean timed)
    {
        var level = helper.getLevel();
        helper.assertTrue(level.getBlockState(pos).is(Blocks.FIRE), "expected fire at " + pos);
        long expiry = FlamewakeFires.get(level).expireTime(pos);
        long ticks = expiry - level.getGameTime();
        helper.assertTrue(timed ? ticks >= 100 && ticks <= 160 : expiry == -1,
                "unexpected fire deadline at " + pos + ": " + expiry + ", timed=" + timed);
    }

    @GameTest(template = "empty")
    public static void timedCombatFluidFires(GameTestHelper helper)
    {
        var level = helper.getLevel();
        var rule = level.getGameRules().getRule(GameRules.RULE_DOFIRETICK);
        boolean initial = rule.get();
        // 高空独立平台，避免爆炸伤害或击退相邻测试的生物。
        var center = helper.absolutePos(new BlockPos(2, 18, 2));
        var area = BlockPos.betweenClosed(center.offset(-2, 0, -2), center.offset(2, 0, 2));
        var player = helper.makeMockPlayer();
        var lava = center.west();
        var old = center.east();
        try
        {
            for (var pos : area) level.setBlockAndUpdate(pos.below(), Blocks.BEDROCK.defaultBlockState());
            for (boolean fireTick : new boolean[]{true, false})
            {
                rule.set(fireTick, level.getServer());
                level.setBlockAndUpdate(old, Blocks.FIRE.defaultBlockState().setValue(FireBlock.AGE, 5));
                // 把熔岩泼到已有的火上，不能把旧火变成战斗地火。
                var oldHit = new BlockHitResult(Vec3.atBottomCenterOf(old), Direction.UP, old.below(), false);
                var oldCtx = FluidEffectContext.builder(level).user(player).block(oldHit);
                FluidEffectManager.INSTANCE.find(Fluids.LAVA).applyToBlock(new FluidStack(Fluids.LAVA, 50), 1, oldCtx, FluidAction.EXECUTE);
                checkFire(helper, old, false);
                splash(helper, player, Fluids.LAVA, lava, FluidAction.SIMULATE);
                helper.assertTrue(level.isEmptyBlock(lava) && FlamewakeFires.get(level).expireTime(lava) == -1,
                        "simulating lava must not place or schedule fire");
                splash(helper, player, Fluids.LAVA, lava, FluidAction.EXECUTE);
                checkFire(helper, lava, !fireTick);

                // 原版爆炸随机点燃空气格。只在这轮完全没起火时重试。
                int count = 0;
                for (int attempt = 0; attempt < 12 && count == 0; attempt++)
                {
                    splash(helper, player, TinkerFluids.moltenQueensSlime.get(), center, FluidAction.EXECUTE);
                    for (var pos : area)
                    {
                        if (pos.equals(old) || pos.equals(lava) || !level.getBlockState(pos).is(Blocks.FIRE)) continue;
                        checkFire(helper, pos, !fireTick);
                        count++;
                    }
                }
                helper.assertTrue(count > 0, "no fire from molten queen's slime explosion");
                rule.set(!fireTick, level.getServer());
                checkFire(helper, old, false);
                checkFire(helper, lava, !fireTick);
                for (var pos : area) level.removeBlock(pos, false);
            }
        }
        finally
        {
            rule.set(initial, level.getServer());
            for (var pos : area)
            {
                level.removeBlock(pos, false);
                level.removeBlock(pos.below(), false);
            }
        }
        helper.succeed();
    }
}
