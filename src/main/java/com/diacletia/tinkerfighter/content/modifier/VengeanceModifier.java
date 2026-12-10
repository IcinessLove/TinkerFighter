package com.diacletia.tinkerfighter.content.modifier;

import com.diacletia.tinkerfighter.TinkerFighter;
import com.diacletia.tinkerfighter.registry.TFModifiers;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import slimeknights.mantle.client.TooltipKey;
import slimeknights.tconstruct.common.TinkerTags;
import slimeknights.tconstruct.library.modifiers.Modifier;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.build.ModifierRemovalHook;
import slimeknights.tconstruct.library.modifiers.hook.combat.MeleeDamageModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.interaction.InventoryTickModifierHook;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.context.ToolAttackContext;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;
import slimeknights.tconstruct.library.tools.nbt.ModDataNBT;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;

import javax.annotation.Nullable;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 复仇（灵魂金·头部 / 手柄）：武器打造出来起，记下锻造者之后最近 5 次被谁杀死（玩家按 UUID，其他生物按实体种类，
 * 同一来源可占多条）。用这把武器攻击时，每条与目标匹配的记录使伤害 +5% × 复仇等级，各条相加，乘以本次的基础攻击。
 * <p>
 * 死亡记录统一存在 {@link VengeanceLedger}（每个玩家一份），武器只在持久数据里记下锻造者和打造时的死亡次数（起点），
 * 所以放在箱子里的武器同样能记下锻造者之后的死亡。锻造者在工匠站 / 工匠砧取出成品时确定；
 * 没有锻造者的复仇武器（创造模式、指令给予、浇铸台换部件做出来的）由第一个拿在背包里的玩家当锻造者。
 * 换部件使武器失去复仇时清除锻造者和起点；之后再换回灵魂金部件，按重新打造算，从这一刻起重新记录。
 * <p>
 * 提示框里的仇人列表来自持久数据里的副本：服务端每秒刷新一次背包里武器的副本，客户端只用来显示。
 */
public class VengeanceModifier extends TFModifier implements MeleeDamageModifierHook, InventoryTickModifierHook, ModifierRemovalHook
{
    public static final float BONUS_PER_RECORD = 0.05f;
    /** 工具持久数据：锻造者 UUID、打造时锻造者的死亡次数（起点）、仇人列表的显示副本 */
    public static final ResourceLocation FORGER = TinkerFighter.getResource("vengeance_forger");
    public static final ResourceLocation SINCE = TinkerFighter.getResource("vengeance_since");
    public static final ResourceLocation RECORDS = TinkerFighter.getResource("vengeance_records");
    private static final int REFRESH_TICKS = 20;

    @Override
    protected void registerHooks(ModuleHookMap.Builder hookBuilder)
    {
        super.registerHooks(hookBuilder);
        hookBuilder.addHook(this, ModifierHooks.MELEE_DAMAGE, ModifierHooks.INVENTORY_TICK, ModifierHooks.REMOVE);
    }

    /* 锻造者与记录 */

    @Nullable
    public static UUID forger(IToolStackView tool)
    {
        ModDataNBT data = tool.getPersistentData();
        return data.contains(FORGER, Tag.TAG_INT_ARRAY) ? data.get(FORGER, CompoundTag::getUUID) : null;
    }

    /** 把这把武器的锻造者设为 player，起点为此刻的死亡次数 */
    public static void forge(IToolStackView tool, UUID player, MinecraftServer server)
    {
        ModDataNBT data = tool.getPersistentData();
        data.put(FORGER, NbtUtils.createUUID(player));
        data.put(SINCE, LongTag.valueOf(VengeanceLedger.get(server).count(player)));
        data.remove(RECORDS);
    }

    /** 这把武器当前的仇人记录（按时间从旧到新），没有锻造者时为空 */
    public static List<VengeanceLedger.Entry> records(IToolStackView tool, MinecraftServer server)
    {
        UUID forger = forger(tool);
        if (forger == null)
        {
            return List.of();
        }
        return VengeanceLedger.get(server).since(forger, tool.getPersistentData().get(SINCE, CompoundTag::getLong));
    }

    /** 攻击 target 时的伤害百分比加成：匹配的记录条数 × 5% × 等级 */
    public static float bonus(IToolStackView tool, int level, Entity target, MinecraftServer server)
    {
        String key = VengeanceLedger.key(target);
        int matches = 0;
        for (VengeanceLedger.Entry entry : records(tool, server))
        {
            if (entry.key().equals(key))
            {
                matches++;
            }
        }
        return BONUS_PER_RECORD * level * matches;
    }

    /**
     * 锻造者死亡：凶手优先取伤害来源的实体（弹射物为射手），来源不是生物时取原版的击杀归属
     * （5 秒内打过他的玩家优先，其次是生物）；自己打死自己不记
     */
    public static void onPlayerDeath(ServerPlayer player, DamageSource source)
    {
        Entity attacker = source.getEntity();
        if (attacker == player)
        {
            return;
        }
        LivingEntity killer = attacker instanceof LivingEntity living ? living : player.getKillCredit();
        if (killer == null || killer == player)
        {
            return;
        }
        VengeanceLedger.get(player.server).record(player.getUUID(), VengeanceLedger.key(killer), VengeanceLedger.name(killer));
    }

    /** 工匠站 / 工匠砧取出成品：带复仇且还没有锻造者的武器，取出的玩家就是锻造者 */
    public static void onCrafted(Player player, ItemStack result)
    {
        MinecraftServer server = player.getServer();
        if (!player.level().isClientSide && server != null && result.is(TinkerTags.Items.MODIFIABLE))
        {
            ToolStack tool = ToolStack.from(result);
            if (tool.getModifierLevel(TFModifiers.VENGEANCE.getId()) > 0 && forger(tool) == null)
            {
                forge(tool, player.getUUID(), server);
            }
        }
    }

    /* 钩子 */

    @Override
    public float getMeleeDamage(IToolStackView tool, ModifierEntry modifier, ToolAttackContext context, float baseDamage, float damage)
    {
        MinecraftServer server = context.getAttacker().level().getServer();
        Entity target = context.getLivingTarget() != null ? context.getLivingTarget() : context.getTarget();
        if (server == null || context.getAttacker().level().isClientSide)
        {
            return damage;
        }
        return damage + baseDamage * bonus(tool, modifier.getLevel(), target, server);
    }

    @Override
    public void onInventoryTick(IToolStackView tool, ModifierEntry modifier, Level world, LivingEntity holder, int itemSlot, boolean isSelected, boolean isCorrectSlot, ItemStack stack)
    {
        MinecraftServer server = world.getServer();
        if (world.isClientSide || server == null || !(holder instanceof Player player))
        {
            return;
        }
        if (forger(tool) == null)
        {
            forge(tool, player.getUUID(), server);
        }
        if (holder.tickCount % REFRESH_TICKS == 0)
        {
            ListTag copy = new ListTag();
            for (VengeanceLedger.Entry entry : records(tool, server))
            {
                CompoundTag saved = new CompoundTag();
                saved.putString("key", entry.key());
                saved.putString("name", Component.Serializer.toJson(entry.name()));
                copy.add(saved);
            }
            ModDataNBT data = tool.getPersistentData();
            if (!copy.equals(data.getList(RECORDS, Tag.TAG_COMPOUND)))
            {
                data.put(RECORDS, copy);
            }
        }
    }

    @Nullable
    @Override
    public Component onRemoved(IToolStackView tool, Modifier modifier)
    {
        ModDataNBT data = tool.getPersistentData();
        data.remove(FORGER);
        data.remove(SINCE);
        data.remove(RECORDS);
        return null;
    }

    @Override
    public void addTooltip(IToolStackView tool, ModifierEntry modifier, @Nullable Player player, List<Component> tooltip, TooltipKey key, TooltipFlag flag)
    {
        tooltip.add(modifier.getModifier().applyStyle(Component.translatable("modifier.tinkerfighter.vengeance.stat",
                Math.round(BONUS_PER_RECORD * modifier.getLevel() * 100))));
        // 同一来源合并为"名字 ×条数"，按第一次出现的先后排列
        Map<String, Component> names = new LinkedHashMap<>();
        Map<String, Integer> counts = new LinkedHashMap<>();
        ListTag records = tool.getPersistentData().getList(RECORDS, Tag.TAG_COMPOUND);
        for (int i = 0; i < records.size(); i++)
        {
            CompoundTag record = records.getCompound(i);
            String source = record.getString("key");
            Component name = Component.Serializer.fromJson(record.getString("name"));
            names.putIfAbsent(source, name == null ? Component.literal(source) : name);
            counts.merge(source, 1, Integer::sum);
        }
        if (names.isEmpty())
        {
            tooltip.add(modifier.getModifier().applyStyle(Component.translatable("modifier.tinkerfighter.vengeance.none")));
            return;
        }
        MutableComponent list = Component.empty();
        boolean first = true;
        for (Map.Entry<String, Component> entry : names.entrySet())
        {
            if (!first)
            {
                list.append(Component.translatable("modifier.tinkerfighter.vengeance.separator"));
            }
            first = false;
            int count = counts.get(entry.getKey());
            list.append(count > 1 ? Component.translatable("modifier.tinkerfighter.vengeance.count", entry.getValue(), count) : entry.getValue());
        }
        tooltip.add(modifier.getModifier().applyStyle(Component.translatable("modifier.tinkerfighter.vengeance.records", list)));
    }
}
