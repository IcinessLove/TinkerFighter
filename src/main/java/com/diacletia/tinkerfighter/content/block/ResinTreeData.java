package com.diacletia.tinkerfighter.content.block;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.Map;

/**
 * 每株树的采集进度（按维度保存，键为根部位置）：同一株树的所有采集器共享进度和本轮剩余胶液，
 * 拆装采集器不会重新开始一轮，也不会多拿一轮。只保存进度和剩余胶液；活树检查结果只放在内存里，
 * 重新加载后会先检查树木再继续生产。
 */
public class ResinTreeData extends SavedData
{
    private static final String NAME = "tinkerfighter_resin_trees";

    private final Map<Long, Tree> trees = new HashMap<>();

    public static ResinTreeData get(ServerLevel level)
    {
        return level.getDataStorage().computeIfAbsent(ResinTreeData::load, ResinTreeData::new, NAME);
    }

    public Tree tree(long root)
    {
        return trees.computeIfAbsent(root, key -> new Tree());
    }

    /** 树失效：清除未完成的生产进度和本轮还没输出的胶液 */
    public void invalidate(long root, long time)
    {
        Tree tree = trees.get(root);
        if (tree != null)
        {
            tree.valid = false;
            tree.lastCheck = time;
            if (tree.progress != 0 || tree.pending != 0)
            {
                tree.progress = 0;
                tree.pending = 0;
                setDirty();
            }
        }
    }

    private static ResinTreeData load(CompoundTag tag)
    {
        ResinTreeData data = new ResinTreeData();
        ListTag list = tag.getList("trees", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++)
        {
            CompoundTag entry = list.getCompound(i);
            Tree tree = data.tree(entry.getLong("root"));
            tree.progress = entry.getInt("progress");
            tree.pending = entry.getInt("pending");
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag)
    {
        ListTag list = new ListTag();
        trees.forEach((root, tree) -> {
            if (tree.progress > 0 || tree.pending > 0)
            {
                CompoundTag entry = new CompoundTag();
                entry.putLong("root", root);
                entry.putInt("progress", tree.progress);
                entry.putInt("pending", tree.pending);
                list.add(entry);
            }
        });
        tag.put("trees", list);
        return tag;
    }

    /** 一株树 */
    public static class Tree
    {
        /** 当前一轮已经过的刻数（满 200 刻产出一轮） */
        int progress;
        /** 已经产出、还没装进容器的胶液（最多一轮） */
        int pending;
        // 以下只在内存里
        boolean valid;
        boolean big;
        ResinTrees.Species species;
        long lastCheck = Long.MIN_VALUE;
        long lastAdvance = Long.MIN_VALUE;
    }
}
