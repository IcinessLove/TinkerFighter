package com.diacletia.tinkerfighter.gametest;

import com.diacletia.tinkerfighter.TinkerFighter;
import com.diacletia.tinkerfighter.content.modifier.FlamewakeFires;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(TinkerFighter.MOD_ID)
@PrefixGameTestTemplate(false)
public class CombatFireTests
{
    @GameTest(template = "empty", timeoutTicks = 190)
    public static void combatFireLifetime(GameTestHelper helper)
    {
        var level = helper.getLevel();
        var fires = FlamewakeFires.get(level);
        var rule = level.getGameRules().getRule(GameRules.RULE_DOFIRETICK);
        boolean previous = rule.get();
        BlockPos normal = helper.absolutePos(new BlockPos(1, 1, 1));
        BlockPos soul = helper.absolutePos(new BlockPos(2, 1, 1));
        BlockPos relit = helper.absolutePos(new BlockPos(1, 1, 2));
        BlockPos replaced = helper.absolutePos(new BlockPos(2, 1, 2));
        try
        {
            rule.set(false, level.getServer());
            for (BlockPos pos : new BlockPos[]{normal, soul, relit, replaced})
            {
                level.setBlockAndUpdate(pos.below(), (pos.equals(soul) ? Blocks.SOUL_SOIL : Blocks.NETHERRACK).defaultBlockState());
                level.setBlockAndUpdate(pos, BaseFireBlock.getState(level, pos));
                helper.assertTrue(fires.expireTime(pos) < 0, "plain fire was timed");
                FlamewakeFires.trackCombatFire(level, pos);
                long ticks = fires.expireTime(pos) - level.getGameTime();
                helper.assertTrue(ticks >= 100 && ticks <= 160, "wrong lifetime " + ticks);
            }
            level.removeBlock(relit, false);
            level.setBlockAndUpdate(relit, BaseFireBlock.getState(level, relit));
            level.setBlockAndUpdate(replaced, Blocks.STONE.defaultBlockState());
            helper.assertTrue(fires.expireTime(relit) == -1, "manual relight inherited old timer");
            var saved = fires.save(new CompoundTag()).getList("fires", Tag.TAG_COMPOUND);
            helper.assertTrue(saved.stream().anyMatch(entry -> ((CompoundTag)entry).getLong("pos") == soul.asLong()
                    && ((CompoundTag)entry).getLong("expire") == fires.expireTime(soul)), "missing saved timer");
        }
        finally
        {
            rule.set(previous, level.getServer());
        }

        helper.runAfterDelay(99, () -> helper.assertTrue(level.getBlockState(normal).is(Blocks.FIRE)
                && level.getBlockState(soul).is(Blocks.SOUL_FIRE), "combat fire removed too soon"));
        helper.runAfterDelay(162, () -> {
            helper.assertTrue(level.isEmptyBlock(normal) && level.isEmptyBlock(soul)
                    && fires.expireTime(normal) == -1 && fires.expireTime(soul) == -1, "expired fire remains");
            helper.assertTrue(level.getBlockState(relit).is(Blocks.FIRE)
                    && level.getBlockState(replaced).is(Blocks.STONE) && fires.expireTime(replaced) == -1,
                    "manual fire or replacement block removed");
            helper.succeed();
        });
    }
}
