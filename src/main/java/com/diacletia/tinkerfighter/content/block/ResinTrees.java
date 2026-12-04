package com.diacletia.tinkerfighter.content.block;

import com.diacletia.tinkerfighter.registry.TFFluids;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;

import javax.annotation.Nullable;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;
import java.util.function.Supplier;

/**
 * 树脂采集器的活树判断（设计稿"活树判断"）：
 * <ul>
 *   <li>从安装位置的树干出发，沿同树种原木 / 木（去皮与否都算）找到整株树干；云杉按六向相连，金合欢允许逐层斜着长和分叉（26 邻接）</li>
 *   <li>最低一层树干下面是能种树苗的土壤（minecraft:dirt 标签），树干至少 4 层高</li>
 *   <li>从树干连出去至少 8 块同树种、非玩家放置（persistent = false）的树叶</li>
 *   <li>根部有 4 柱以上的云杉算 2×2 大云杉</li>
 * </ul>
 * 只读已加载的区块；碰到未加载的位置时返回 {@link Scan#UNLOADED}，不主动加载。
 */
public final class ResinTrees
{
    /** 树干搜索范围：水平 ±10 格、向下 4 格、向上 40 格，最多 256 块 */
    private static final int HORIZONTAL_RANGE = 10;
    private static final int MAX_TRUNK = 256;
    private static final int MIN_TRUNK_LAYERS = 4;
    private static final int MIN_LEAVES = 8;
    /** 树叶离树干最多几步（和原版树叶腐烂距离一致） */
    private static final int LEAF_REACH = 6;

    public enum Species
    {
        SPRUCE(BlockTags.SPRUCE_LOGS, Blocks.SPRUCE_LEAVES, Blocks.STRIPPED_SPRUCE_LOG, Blocks.STRIPPED_SPRUCE_WOOD, TFFluids.PINE_RESIN::get),
        ACACIA(BlockTags.ACACIA_LOGS, Blocks.ACACIA_LEAVES, Blocks.STRIPPED_ACACIA_LOG, Blocks.STRIPPED_ACACIA_WOOD, TFFluids.ACACIA_GUM::get);

        final TagKey<Block> logs;
        final Block leaves;
        final Block strippedLog;
        final Block strippedWood;
        private final Supplier<Fluid> fluid;

        Species(TagKey<Block> logs, Block leaves, Block strippedLog, Block strippedWood, Supplier<Fluid> fluid)
        {
            this.logs = logs;
            this.leaves = leaves;
            this.strippedLog = strippedLog;
            this.strippedWood = strippedWood;
            this.fluid = fluid;
        }

        public Fluid fluid()
        {
            return fluid.get();
        }

        /** 每轮（10 秒）产量 */
        public int amountPerRound(boolean big)
        {
            return big ? 10 : 5;
        }

        @Nullable
        static Species ofTrunk(BlockState state)
        {
            for (Species species : values())
            {
                if (state.is(species.logs))
                {
                    return species;
                }
            }
            return null;
        }

        @Nullable
        static Species ofStripped(BlockState state)
        {
            for (Species species : values())
            {
                if (state.is(species.strippedLog) || state.is(species.strippedWood))
                {
                    return species;
                }
            }
            return null;
        }
    }

    /**
     * 一次活树检查的结果。
     * @param root 根部位置（大云杉取四柱里 x、z 最小的一柱），作为整株树的编号
     */
    public record Scan(State state, long root, @Nullable Species species, boolean big)
    {
        public static final Scan UNLOADED = new Scan(State.UNLOADED, 0, null, false);
        public static final Scan INVALID = new Scan(State.INVALID, 0, null, false);
    }

    public enum State { VALID, INVALID, UNLOADED }

    private ResinTrees() {}

    /** 采集器能不能装在这块方块上：去皮的云杉 / 金合欢原木或木，且在树根起第 1 或第 2 层 */
    public static boolean canInstallOn(Level level, BlockPos trunk)
    {
        Species species = Species.ofStripped(level.getBlockState(trunk));
        if (species == null)
        {
            return false;
        }
        BlockState below = level.getBlockState(trunk.below());
        if (isSoil(below))
        {
            return true;
        }
        return below.is(species.logs) && isSoil(level.getBlockState(trunk.below(2)));
    }

    private static boolean isSoil(BlockState state)
    {
        return state.is(BlockTags.DIRT);
    }

    /** 从安装位置的树干出发检查整株树 */
    public static Scan scan(Level level, BlockPos start)
    {
        if (!level.isLoaded(start))
        {
            return Scan.UNLOADED;
        }
        Species species = Species.ofTrunk(level.getBlockState(start));
        if (species == null)
        {
            return Scan.INVALID;
        }
        // 1. 树干
        Set<BlockPos> trunk = new HashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        trunk.add(start);
        queue.add(start);
        int minY = start.getY();
        int maxY = start.getY();
        while (!queue.isEmpty())
        {
            BlockPos pos = queue.poll();
            for (BlockPos next : neighbours(pos, species == Species.ACACIA))
            {
                if (trunk.contains(next) || Math.abs(next.getX() - start.getX()) > HORIZONTAL_RANGE || Math.abs(next.getZ() - start.getZ()) > HORIZONTAL_RANGE
                        || next.getY() < start.getY() - 4 || next.getY() > start.getY() + 40)
                {
                    continue;
                }
                if (!level.isLoaded(next))
                {
                    return Scan.UNLOADED;
                }
                if (level.getBlockState(next).is(species.logs))
                {
                    if (trunk.size() >= MAX_TRUNK)
                    {
                        return Scan.INVALID;
                    }
                    trunk.add(next);
                    queue.add(next);
                    minY = Math.min(minY, next.getY());
                    maxY = Math.max(maxY, next.getY());
                }
            }
        }
        // 2. 根部：最低一层树干下面是土壤
        BlockPos root = null;
        int rootColumns = 0;
        for (BlockPos pos : trunk)
        {
            if (pos.getY() == minY && isSoil(level.getBlockState(pos.below())))
            {
                rootColumns++;
                if (root == null || pos.getX() < root.getX() || pos.getX() == root.getX() && pos.getZ() < root.getZ())
                {
                    root = pos;
                }
            }
        }
        if (root == null || maxY - minY + 1 < MIN_TRUNK_LAYERS || start.getY() - minY > 1)
        {
            return Scan.INVALID;
        }
        // 3. 树冠：从树干连出去的天然树叶
        if (countLeaves(level, trunk, species) < MIN_LEAVES)
        {
            return Scan.INVALID;
        }
        return new Scan(State.VALID, root.asLong(), species, species == Species.SPRUCE && rootColumns >= 4);
    }

    private static int countLeaves(Level level, Set<BlockPos> trunk, Species species)
    {
        Set<BlockPos> seen = new HashSet<>();
        ArrayDeque<BlockPos> frontier = new ArrayDeque<>();
        for (BlockPos log : trunk)
        {
            for (BlockPos next : neighbours(log, false))
            {
                if (seen.add(next) && isNaturalLeaf(level, next, species))
                {
                    frontier.add(next);
                }
            }
        }
        int count = frontier.size();
        for (int step = 1; step < LEAF_REACH && count < MIN_LEAVES && !frontier.isEmpty(); step++)
        {
            ArrayDeque<BlockPos> nextFrontier = new ArrayDeque<>();
            for (BlockPos leaf : frontier)
            {
                for (BlockPos next : neighbours(leaf, false))
                {
                    if (seen.add(next) && isNaturalLeaf(level, next, species))
                    {
                        nextFrontier.add(next);
                    }
                }
            }
            count += nextFrontier.size();
            frontier = nextFrontier;
        }
        return count;
    }

    private static boolean isNaturalLeaf(Level level, BlockPos pos, Species species)
    {
        if (!level.isLoaded(pos))
        {
            return false;
        }
        BlockState state = level.getBlockState(pos);
        return state.is(species.leaves) && !state.getValue(LeavesBlock.PERSISTENT);
    }

    private static BlockPos[] neighbours(BlockPos pos, boolean diagonal)
    {
        if (!diagonal)
        {
            return new BlockPos[] {pos.above(), pos.below(), pos.north(), pos.south(), pos.east(), pos.west()};
        }
        BlockPos[] result = new BlockPos[26];
        int i = 0;
        for (int dx = -1; dx <= 1; dx++)
        {
            for (int dy = -1; dy <= 1; dy++)
            {
                for (int dz = -1; dz <= 1; dz++)
                {
                    if (dx != 0 || dy != 0 || dz != 0)
                    {
                        result[i++] = pos.offset(dx, dy, dz);
                    }
                }
            }
        }
        return result;
    }
}
