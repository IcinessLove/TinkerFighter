package com.diacletia.tinkerfighter.world;

import it.unimi.dsi.fastutil.longs.Long2IntMap;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * 每个区块累计的玩家活动时间（刻，按维度保存），给拓荒算活动系数用：
 * 每秒给每个在线玩家（旁观者除外）所在的区块 +20 刻，多人共用同一区块的记录。
 */
public class ChunkActivityData extends SavedData
{
    private static final String NAME = "tinkerfighter_chunk_activity";
    /** 超过 30 分钟就不再累计（系数已经是 0） */
    private static final int CAP = 30 * 60 * 20;

    private final Long2IntMap activity = new Long2IntOpenHashMap();

    public static ChunkActivityData get(ServerLevel level)
    {
        return level.getDataStorage().computeIfAbsent(ChunkActivityData::load, ChunkActivityData::new, NAME);
    }

    /** 实体所在区块的累计活动时间；客户端返回 0 */
    public static int activity(Entity entity)
    {
        if (entity.level() instanceof ServerLevel level)
        {
            return get(level).activity.get(ChunkPos.asLong(entity.blockPosition()));
        }
        return 0;
    }

    public void add(ChunkPos pos, int ticks)
    {
        long key = pos.toLong();
        int current = activity.get(key);
        if (current < CAP)
        {
            activity.put(key, Math.min(CAP, current + ticks));
            setDirty();
        }
    }

    private static ChunkActivityData load(CompoundTag tag)
    {
        ChunkActivityData data = new ChunkActivityData();
        long[] keys = tag.getLongArray("chunks");
        int[] values = tag.getIntArray("ticks");
        for (int i = 0; i < Math.min(keys.length, values.length); i++)
        {
            data.activity.put(keys[i], values[i]);
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag)
    {
        long[] keys = new long[activity.size()];
        int[] values = new int[activity.size()];
        int i = 0;
        for (Long2IntMap.Entry entry : activity.long2IntEntrySet())
        {
            keys[i] = entry.getLongKey();
            values[i] = entry.getIntValue();
            i++;
        }
        tag.putLongArray("chunks", keys);
        tag.putIntArray("ticks", values);
        return tag;
    }
}
