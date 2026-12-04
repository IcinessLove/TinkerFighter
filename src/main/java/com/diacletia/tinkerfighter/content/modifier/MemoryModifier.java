package com.diacletia.tinkerfighter.content.modifier;

import com.diacletia.tinkerfighter.registry.TFModifiers;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import slimeknights.tconstruct.common.TinkerTags;
import slimeknights.tconstruct.library.tools.helper.ModifierUtil;
import slimeknights.tconstruct.library.tools.helper.ToolDamageUtil;

/**
 * 记忆（粘稠灵魂·黏液盔甲）：受到攻击时记住来源 2 × mdl 秒。期间没对它造成伤害的话，
 * 受到它的下一次伤害击退 -40%，随后这一件进入 4 秒冷却。
 * 每件独立判定、独立冷却，等级不相加；同一次受击只触发一件（按 靴子 → 护腿 → 胸甲 → 头盔 的顺序找第一件）。
 * 状态记在穿戴者的持久数据里：每件一项 {attacker, until, cooldown}。
 */
public class MemoryModifier extends StatTooltipModifier
{
    public static final float KNOCKBACK_MULTIPLIER = 0.6f;
    public static final int COOLDOWN_TICKS = 4 * 20;
    private static final String KEY = "tinkerfighter.memory";
    private static final String KNOCKBACK_TICK = "tinkerfighter.memory_knockback";
    private static final EquipmentSlot[] SLOTS = {EquipmentSlot.FEET, EquipmentSlot.LEGS, EquipmentSlot.CHEST, EquipmentSlot.HEAD};

    public MemoryModifier()
    {
        super("modifier.tinkerfighter.memory.stat", level -> new Object[] {memorySeconds(level)});
    }

    public static int memorySeconds(int level)
    {
        return 2 * level;
    }

    /** 这一格穿着的（未损坏的）匠魂盔甲上记忆的等级 */
    public static int level(LivingEntity entity, EquipmentSlot slot)
    {
        ItemStack stack = entity.getItemBySlot(slot);
        if (stack.isEmpty() || !stack.is(TinkerTags.Items.ARMOR) || ToolDamageUtil.isBroken(stack))
        {
            return 0;
        }
        return ModifierUtil.getModifierLevel(stack, TFModifiers.MEMORY.getId());
    }

    /**
     * 穿戴者受到 attacker 的伤害。先找一件记着它、还没过期、不在冷却的 → 本次击退 -40%，这件进入冷却；
     * 然后其余不在冷却的件都记住它（刷新为 2 × 各自等级 秒）。
     * @return 这次是否触发了击退减免
     */
    public static boolean onHurtBy(LivingEntity wearer, LivingEntity attacker)
    {
        long now = wearer.level().getGameTime();
        CompoundTag data = wearer.getPersistentData();
        CompoundTag all = data.getCompound(KEY);
        String id = attacker.getStringUUID();
        boolean triggered = false;
        boolean any = false;
        for (EquipmentSlot slot : SLOTS)
        {
            int level = level(wearer, slot);
            if (level <= 0)
            {
                continue;
            }
            any = true;
            CompoundTag piece = all.getCompound(slot.getName());
            boolean ready = piece.getLong("cooldown") <= now;
            if (!ready)
            {
                continue;
            }
            if (!triggered && id.equals(piece.getString("attacker")) && piece.getLong("until") >= now)
            {
                triggered = true;
                piece.putLong("cooldown", now + COOLDOWN_TICKS);
                piece.remove("attacker");
                piece.remove("until");
            }
            else
            {
                piece.putString("attacker", id);
                piece.putLong("until", now + memorySeconds(level) * 20L);
            }
            all.put(slot.getName(), piece);
        }
        if (any)
        {
            data.put(KEY, all);
        }
        // 只对这一次受击生效：同一刻里后来没触发的受击要清掉标记
        if (triggered)
        {
            data.putLong(KNOCKBACK_TICK, now);
        }
        else
        {
            data.remove(KNOCKBACK_TICK);
        }
        return triggered;
    }

    /** 穿戴者对 target 造成了伤害：所有记着 target 的件都忘掉它 */
    public static void onDealtDamage(LivingEntity wearer, Entity target)
    {
        CompoundTag data = wearer.getPersistentData();
        if (!data.contains(KEY))
        {
            return;
        }
        CompoundTag all = data.getCompound(KEY);
        String id = target.getStringUUID();
        for (String slot : all.getAllKeys())
        {
            CompoundTag piece = all.getCompound(slot);
            if (id.equals(piece.getString("attacker")))
            {
                piece.remove("attacker");
                piece.remove("until");
            }
        }
    }

    /** 本刻受到的击退倍率：本刻触发过记忆时为 0.6（原版击退和攻击者附加的击退都在同一刻） */
    public static float knockbackMultiplier(LivingEntity entity)
    {
        CompoundTag data = entity.getPersistentData();
        return data.contains(KNOCKBACK_TICK) && data.getLong(KNOCKBACK_TICK) == entity.level().getGameTime() ? KNOCKBACK_MULTIPLIER : 1;
    }

    /** 测试用：这一件剩余的冷却刻数 */
    public static long cooldownLeft(LivingEntity entity, EquipmentSlot slot)
    {
        long until = entity.getPersistentData().getCompound(KEY).getCompound(slot.getName()).getLong("cooldown");
        return Math.max(0, until - entity.level().getGameTime());
    }
}
