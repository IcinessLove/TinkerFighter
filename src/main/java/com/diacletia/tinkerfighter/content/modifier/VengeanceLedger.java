package com.diacletia.tinkerfighter.content.modifier;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 复仇的仇人记录（保存在主世界）：每个玩家被玩家或生物杀死的总次数，以及最近 5 次的凶手。
 * 武器打造时记下锻造者和这一刻的总次数（起点），之后的死亡记录就是这把武器的仇；
 * 只保留最近 5 条，所以武器的记录 = 起点之后、仍在最近 5 条里的那些。武器放在箱子里也不影响记录。
 */
public class VengeanceLedger extends SavedData
{
    public static final int MAX_RECORDS = 5;
    private static final String NAME = "tinkerfighter_vengeance";

    private final Map<UUID, Victim> victims = new HashMap<>();

    /** 一条记录：第几次死亡（从 0 起）、凶手的键（玩家 "player:UUID"，其他生物为实体种类 ID）、凶手的显示名 */
    public record Entry(long index, String key, Component name) {}

    private static class Victim
    {
        long count;
        final Deque<Entry> recent = new ArrayDeque<>();
    }

    public static VengeanceLedger get(MinecraftServer server)
    {
        return server.overworld().getDataStorage().computeIfAbsent(VengeanceLedger::load, VengeanceLedger::new, NAME);
    }

    /** 凶手 / 攻击目标的键：玩家按 UUID 区分，其他生物按实体种类 */
    public static String key(Entity entity)
    {
        if (entity instanceof Player player)
        {
            return "player:" + player.getUUID();
        }
        return EntityType.getKey(entity.getType()).toString();
    }

    /** 记录时显示的名字：玩家用玩家名，其他生物用种类名（不用命名牌名字，和按种类区分一致） */
    public static Component name(Entity entity)
    {
        return entity instanceof Player player ? Component.literal(player.getGameProfile().getName()) : entity.getType().getDescription();
    }

    /** 到目前为止记过的死亡次数（含已经被挤掉的），武器打造时记下作为起点 */
    public long count(UUID victim)
    {
        Victim data = victims.get(victim);
        return data == null ? 0 : data.count;
    }

    public void record(UUID victim, String key, Component name)
    {
        Victim data = victims.computeIfAbsent(victim, id -> new Victim());
        data.recent.addLast(new Entry(data.count, key, name));
        data.count++;
        while (data.recent.size() > MAX_RECORDS)
        {
            data.recent.removeFirst();
        }
        setDirty();
    }

    /** 起点之后的记录（最多 5 条），按时间从旧到新 */
    public List<Entry> since(UUID victim, long since)
    {
        Victim data = victims.get(victim);
        List<Entry> list = new ArrayList<>();
        if (data != null)
        {
            for (Entry entry : data.recent)
            {
                if (entry.index() >= since)
                {
                    list.add(entry);
                }
            }
        }
        return list;
    }

    private static VengeanceLedger load(CompoundTag tag)
    {
        VengeanceLedger ledger = new VengeanceLedger();
        ListTag list = tag.getList("victims", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++)
        {
            CompoundTag entry = list.getCompound(i);
            if (!entry.hasUUID("id"))
            {
                continue;
            }
            Victim victim = ledger.victims.computeIfAbsent(entry.getUUID("id"), id -> new Victim());
            victim.count = entry.getLong("count");
            ListTag records = entry.getList("recent", Tag.TAG_COMPOUND);
            for (int j = 0; j < records.size(); j++)
            {
                CompoundTag record = records.getCompound(j);
                Component name = Component.Serializer.fromJson(record.getString("name"));
                victim.recent.addLast(new Entry(record.getLong("index"), record.getString("key"), name == null ? Component.literal(record.getString("key")) : name));
            }
        }
        return ledger;
    }

    @Override
    public CompoundTag save(CompoundTag tag)
    {
        ListTag list = new ListTag();
        victims.forEach((id, victim) -> {
            CompoundTag entry = new CompoundTag();
            entry.putUUID("id", id);
            entry.putLong("count", victim.count);
            ListTag records = new ListTag();
            for (Entry record : victim.recent)
            {
                CompoundTag saved = new CompoundTag();
                saved.putLong("index", record.index());
                saved.putString("key", record.key());
                saved.putString("name", Component.Serializer.toJson(record.name()));
                records.add(saved);
            }
            entry.put("recent", records);
            list.add(entry);
        });
        tag.put("victims", list);
        return tag;
    }
}
