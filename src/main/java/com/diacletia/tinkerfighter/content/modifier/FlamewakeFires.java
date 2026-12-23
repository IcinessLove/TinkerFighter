package com.diacletia.tinkerfighter.content.modifier;

import com.diacletia.tinkerfighter.TinkerFighter;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * 火焰尾流及匠魂战斗产生的限时地火（沿用旧存档，按维度保存）：位置 → 熄灭的游戏时间。
 * 每个世界每刻结束时移除到期的火；到期时区块没加载就等加载后再灭；那格已经不是火（原版规则下先烧完了、被打掉了）就只删记录。
 */
@Mod.EventBusSubscriber(modid = TinkerFighter.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public class FlamewakeFires extends SavedData
{
    private static final String NAME = "tinkerfighter_flamewake_fires";

    private final Map<Long, Long> fires = new HashMap<>();

    public static FlamewakeFires get(ServerLevel level)
    {
        return level.getDataStorage().computeIfAbsent(FlamewakeFires::load, FlamewakeFires::new, NAME);
    }

    /** 只在成功点火时检查规则。火焰尾流走原本独立的 60～100 刻计时。 */
    public static void trackCombatFire(Level level, BlockPos pos)
    {
        if (level instanceof ServerLevel server && !server.getGameRules().getBoolean(GameRules.RULE_DOFIRETICK)
                && server.getBlockState(pos).getBlock() instanceof BaseFireBlock)
        {
            get(server).add(pos, server.getGameTime() + 100 + server.random.nextInt(61));
        }
    }

    /** 旧火被扑灭后在同一位置重新点火，不继承旧火的倒计时。 */
    public void forget(BlockPos pos)
    {
        if (fires.remove(pos.asLong()) != null) setDirty();
    }

    public void add(BlockPos pos, long expireTime)
    {
        fires.put(pos.asLong(), expireTime);
        setDirty();
    }

    /** 这一格记下的熄灭时间；没有记录为 -1 */
    public long expireTime(BlockPos pos)
    {
        return fires.getOrDefault(pos.asLong(), -1L);
    }

    @SubscribeEvent
    public static void onLevelTick(TickEvent.LevelTickEvent event)
    {
        if (event.phase == TickEvent.Phase.END && event.level instanceof ServerLevel level)
        {
            get(level).extinguish(level);
        }
    }

    private void extinguish(ServerLevel level)
    {
        if (fires.isEmpty())
        {
            return;
        }
        long now = level.getGameTime();
        Iterator<Map.Entry<Long, Long>> iterator = fires.entrySet().iterator();
        while (iterator.hasNext())
        {
            Map.Entry<Long, Long> entry = iterator.next();
            if (entry.getValue() > now) continue;
            BlockPos pos = BlockPos.of(entry.getKey());
            if (!level.isLoaded(pos))
            {
                continue;
            }
            if (level.getBlockState(pos).getBlock() instanceof BaseFireBlock)
            {
                level.removeBlock(pos, false);
            }
            iterator.remove();
            setDirty();
        }
    }

    private static FlamewakeFires load(CompoundTag tag)
    {
        FlamewakeFires data = new FlamewakeFires();
        ListTag list = tag.getList("fires", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++)
        {
            CompoundTag entry = list.getCompound(i);
            data.fires.put(entry.getLong("pos"), entry.getLong("expire"));
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag)
    {
        ListTag list = new ListTag();
        fires.forEach((pos, expire) -> {
            CompoundTag entry = new CompoundTag();
            entry.putLong("pos", pos);
            entry.putLong("expire", expire);
            list.add(entry);
        });
        tag.put("fires", list);
        return tag;
    }
}
