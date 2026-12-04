package com.diacletia.tinkerfighter.content.block;

import com.diacletia.tinkerfighter.TinkerFighter;
import com.diacletia.tinkerfighter.registry.TFBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;

import javax.annotation.Nullable;

/**
 * 树脂采集器：每秒处理一次。
 * <ol>
 *   <li>每 5 秒复查一次活树条件（同一株树的采集器共用结果）；区块没加载时暂停，不改进度</li>
 *   <li>正下方要有能接收这种胶液的容器（任何从上方接收流体的储罐，比如匠魂的量器）</li>
 *   <li>先把本轮剩余的胶液装进容器，装完了才继续推进进度；每满 10 秒产出一轮（普通树 5mB，2×2 大云杉 10mB）</li>
 * </ol>
 * 进度按游戏时间推进、每次最多补 1 秒，所以多个采集器不会叠加产速，离线也不补发。
 */
public class ResinCollectorBlockEntity extends BlockEntity
{
    public static final int ROUND_TICKS = 200;
    public static final int CHECK_INTERVAL = 100;
    private static final int STEP = 20;

    public enum Status
    {
        CHECKING("checking"), COLLECTING("collecting"), TREE_INVALID("tree_invalid"), NO_CONTAINER("no_container"),
        CONTAINER_FULL("container_full"), PAUSED("paused");

        private final String key;

        Status(String key)
        {
            this.key = key;
        }

        public Component message()
        {
            return Component.translatable(TinkerFighter.key("block", "resin_collector.status." + key));
        }
    }

    private Status status = Status.CHECKING;
    /** 上次检查找到的树根（只在内存里，重新加载后先重新检查） */
    private long root;
    private boolean hasRoot;

    public ResinCollectorBlockEntity(BlockPos pos, BlockState state)
    {
        super(TFBlocks.RESIN_COLLECTOR_ENTITY.get(), pos, state);
    }

    public Status status()
    {
        return status;
    }

    public static void serverTick(net.minecraft.world.level.Level level, BlockPos pos, BlockState state, ResinCollectorBlockEntity collector)
    {
        if (level instanceof ServerLevel server && (level.getGameTime() + pos.asLong()) % STEP == 0)
        {
            collector.process(server, pos, state);
        }
    }

    /** 处理一次（测试里也直接调用） */
    public void process(ServerLevel level, BlockPos pos, BlockState state)
    {
        long time = level.getGameTime();
        ResinTreeData data = ResinTreeData.get(level);
        ResinTreeData.Tree tree = hasRoot ? data.tree(root) : null;

        // 1. 活树检查（5 秒内同一株树检查过就复用）
        if (tree == null || time - tree.lastCheck >= CHECK_INTERVAL)
        {
            ResinTrees.Scan scan = ResinTrees.scan(level, pos.relative(state.getValue(ResinCollectorBlock.FACING)));
            if (scan.state() == ResinTrees.State.UNLOADED)
            {
                status = Status.PAUSED;
                return;
            }
            if (scan.state() == ResinTrees.State.INVALID)
            {
                if (hasRoot)
                {
                    data.invalidate(root, time);
                }
                status = Status.TREE_INVALID;
                return;
            }
            if (hasRoot && root != scan.root())
            {
                data.invalidate(root, time);
            }
            root = scan.root();
            hasRoot = true;
            tree = data.tree(root);
            tree.valid = true;
            tree.big = scan.big();
            tree.species = scan.species();
            tree.lastCheck = time;
        }
        if (!tree.valid || tree.species == null)
        {
            status = Status.TREE_INVALID;
            return;
        }

        // 2. 出液端
        IFluidHandler outlet = outlet(level, pos);
        if (outlet == null)
        {
            status = Status.NO_CONTAINER;
            return;
        }
        if (outlet.fill(new FluidStack(tree.species.fluid(), 1), IFluidHandler.FluidAction.SIMULATE) <= 0)
        {
            status = Status.CONTAINER_FULL;
            return;
        }

        // 3. 先输出本轮剩余，再推进进度
        deliver(data, tree, outlet);
        long elapsed = tree.lastAdvance == Long.MIN_VALUE ? 0 : Math.min(STEP, time - tree.lastAdvance);
        tree.lastAdvance = time;
        if (tree.pending == 0 && elapsed > 0)
        {
            tree.progress += (int) elapsed;
            if (tree.progress >= ROUND_TICKS)
            {
                tree.progress -= ROUND_TICKS;
                tree.pending += tree.species.amountPerRound(tree.big);
                deliver(data, tree, outlet);
            }
            data.setDirty();
        }
        status = Status.COLLECTING;
    }

    private static void deliver(ResinTreeData data, ResinTreeData.Tree tree, IFluidHandler outlet)
    {
        if (tree.pending > 0)
        {
            int filled = outlet.fill(new FluidStack(tree.species.fluid(), tree.pending), IFluidHandler.FluidAction.EXECUTE);
            if (filled > 0)
            {
                tree.pending -= filled;
                data.setDirty();
            }
        }
    }

    @Nullable
    private static IFluidHandler outlet(ServerLevel level, BlockPos pos)
    {
        BlockEntity below = level.getBlockEntity(pos.below());
        return below == null ? null : below.getCapability(ForgeCapabilities.FLUID_HANDLER, Direction.UP).resolve().orElse(null);
    }
}
