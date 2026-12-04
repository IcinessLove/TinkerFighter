package com.diacletia.tinkerfighter.world;

import com.diacletia.tinkerfighter.TFConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.OreConfiguration;
import net.minecraft.world.level.levelgen.structure.templatesystem.RuleTest;

/**
 * 断续的薄矿层：一个随机朝向的扁椭圆，按 {@link DepositConfiguration.Mode} 决定每一列的高度，
 * 只替换配置里列出的方块。矿层半径从配置文件读（{@link TFConfig.Deposit#veinRadius}）。
 */
public class DepositFeature extends Feature<DepositConfiguration>
{
    /** 往下穿过覆盖层时最多找几格 */
    private static final int MAX_COVER_DEPTH = 8;

    public DepositFeature()
    {
        super(DepositConfiguration.CODEC);
    }

    @Override
    public boolean place(FeaturePlaceContext<DepositConfiguration> context)
    {
        DepositConfiguration config = context.config();
        TFConfig.Deposit deposit = TFConfig.deposit(config.deposit());
        if (deposit == null || !deposit.enabled.get())
        {
            return false;
        }
        WorldGenLevel level = context.level();
        RandomSource random = context.random();
        BlockPos origin = context.origin();

        int radius = deposit.veinRadius.get();
        // 长轴取半径的 60% ~ 100%，短轴取 35% ~ 70%：拉长的透镜状矿层
        double longAxis = Math.max(1, radius * (0.6 + 0.4 * random.nextDouble()));
        double shortAxis = Math.max(1, radius * (0.35 + 0.35 * random.nextDouble()));
        double angle = random.nextDouble() * Math.PI;
        double cos = Math.cos(angle);
        double sin = Math.sin(angle);
        int thickness = 1 + random.nextInt(config.maxThickness());
        int depth = config.minDepth() + random.nextInt(Math.max(1, config.maxDepth() - config.minDepth() + 1));
        long noiseSeed = random.nextLong();

        int reach = (int) Math.ceil(longAxis) + 1;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int placed = 0;
        for (int dx = -reach; dx <= reach; dx++)
        {
            for (int dz = -reach; dz <= reach; dz++)
            {
                double u = (dx * cos + dz * sin) / longAxis;
                double v = (-dx * sin + dz * cos) / shortAxis;
                double distance = u * u + v * v;
                if (distance > 1)
                {
                    continue;
                }
                int x = origin.getX() + dx;
                int z = origin.getZ() + dz;
                // 断续：按 2×2 格一组取值噪声，越靠边越容易断开
                if (noise(noiseSeed, x >> 1, z >> 1) > config.coverage() * (1.15 - 0.4 * distance))
                {
                    continue;
                }
                int top = columnTop(level, config, origin, x, z, depth, pos, random);
                if (top == Integer.MIN_VALUE)
                {
                    continue;
                }
                for (int t = 0; t < thickness; t++)
                {
                    pos.set(x, top - t, z);
                    if (!level.ensureCanWrite(pos))
                    {
                        continue;
                    }
                    BlockState current = level.getBlockState(pos);
                    for (OreConfiguration.TargetBlockState target : config.targets())
                    {
                        if (target.target.test(current, random))
                        {
                            level.setBlock(pos, target.state, 2);
                            placed++;
                            break;
                        }
                    }
                }
            }
        }
        return placed > 0;
    }

    /** 这一列矿层顶面的高度；这一列不生成时返回 Integer.MIN_VALUE */
    private static int columnTop(WorldGenLevel level, DepositConfiguration config, BlockPos origin, int x, int z, int depth, BlockPos.MutableBlockPos pos, RandomSource random)
    {
        return switch (config.mode())
        {
            case LAYER -> origin.getY();
            case SURFACE -> level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z) - 1 - depth;
            case FLOOR -> level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z) - 1 - depth;
            case BELOW_COVER ->
            {
                RuleTest cover = config.cover().orElse(null);
                if (cover == null)
                {
                    yield Integer.MIN_VALUE;
                }
                int y = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z) - 1;
                int steps = 0;
                while (steps < MAX_COVER_DEPTH && cover.test(level.getBlockState(pos.set(x, y, z)), random))
                {
                    y--;
                    steps++;
                }
                yield steps == 0 || steps == MAX_COVER_DEPTH ? Integer.MIN_VALUE : y - depth;
            }
        };
    }

    /** 0 ~ 1 的确定性哈希噪声 */
    private static double noise(long seed, int x, int z)
    {
        long h = seed ^ (x * 0x9E3779B97F4A7C15L) ^ (z * 0xC2B2AE3D27D4EB4FL);
        h = (h ^ (h >>> 33)) * 0xFF51AFD7ED558CCDL;
        h = (h ^ (h >>> 33)) * 0xC4CEB9FE1A85EC53L;
        h ^= h >>> 33;
        return (h >>> 11) * 0x1.0p-53;
    }
}
