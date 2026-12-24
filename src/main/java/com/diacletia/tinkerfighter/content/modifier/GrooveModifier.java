package com.diacletia.tinkerfighter.content.modifier;

import com.diacletia.tinkerfighter.registry.TFEffects;
import com.diacletia.tinkerfighter.registry.TFModifiers;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import slimeknights.mantle.client.TooltipKey;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.tools.helper.ModifierLootingHandler;
import slimeknights.tconstruct.library.tools.helper.ModifierUtil;
import slimeknights.tconstruct.library.tools.helper.ToolDamageUtil;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;

import javax.annotation.Nullable;
import java.util.List;

/**
 * 研槽（金刚砂·近战）：首击在目标上记录本人的研槽等级。4 秒内再命中一次直接近战即可触发，
 * 换武器也沿用首击等级。破抗持续 3 秒，每级降低 1 点有效保护，最低为 0，触发这一击已经生效。
 * <p>
 * 磨痕按攻击者分别保存在目标的持久数据里，不计入共振。刻痕只叠层和刷新时间，
 * 只有箭头磨痕时仍需用研槽近战触发，按该次近战的研槽等级结算。
 * 命中在 LivingHurtEvent 里判定（打中才算，并且在匠魂折算保护之前），减保护见 TFProtection。
 */
public class GrooveModifier extends TFModifier
{
    public static final int MARKS_TO_BREAK = 2;
    /** 每点有效保护减伤 1/25，每级研槽降低 4 个百分点。 */
    private static final int PROTECTION_PER_LEVEL = 1;
    public static final int MARK_TICKS = 4 * 20;
    public static final int BREAK_TICKS = 3 * 20;
    private static final String MARKS = "tinkerfighter.groove_marks";
    private static final String UNOWNED = "unowned";

    @Override
    public void addTooltip(IToolStackView tool, ModifierEntry modifier, @Nullable Player player, List<Component> tooltip, TooltipKey key, TooltipFlag flag)
    {
        int points = PROTECTION_PER_LEVEL * modifier.getLevel();
        tooltip.add(applyStyle(Component.translatable("modifier.tinkerfighter.groove.stat", points, points * 4)));
    }

    /** 读写时一并清理过期的记录，避免多人交战时长期保留已经离场的攻击者。 */
    private static CompoundTag activeMarks(LivingEntity target)
    {
        CompoundTag data = target.getPersistentData();
        CompoundTag marks = data.getCompound(MARKS);
        long now = target.level().getGameTime();
        if (marks.getAllKeys().removeIf(key -> marks.getCompound(key).getLong("until") < now) && marks.isEmpty())
        {
            data.remove(MARKS);
        }
        return marks;
    }

    /** 仅用于检查目标身上的总层数，触发时只取攻击者自己的记录。 */
    public static int marks(LivingEntity target)
    {
        CompoundTag marks = activeMarks(target);
        return marks.getAllKeys().stream().mapToInt(key -> marks.getCompound(key).getInt("count")).sum();
    }

    private static void store(LivingEntity target, CompoundTag marks, String owner, CompoundTag mark)
    {
        mark.putLong("until", target.level().getGameTime() + MARK_TICKS);
        marks.put(owner, mark);
        target.getPersistentData().put(MARKS, marks);
    }

    /** 箭头只叠层，不覆盖已有的首刀等级。发射器等无主箭留下的磨痕仍可由研槽近战引爆。 */
    public static void addMarks(@Nullable LivingEntity attacker, LivingEntity target, int count)
    {
        CompoundTag marks = activeMarks(target);
        String owner = attacker == null ? UNOWNED : attacker.getStringUUID();
        CompoundTag mark = marks.getCompound(owner);
        mark.putInt("count", mark.getInt("count") + count);
        store(target, marks, owner, mark);
    }

    /** 匠魂在伤害结算期间把本击的攻击槽位写入战利品上下文，普通近战默认主手。 */
    public static int weaponLevel(LivingEntity attacker)
    {
        ItemStack weapon = attacker.getItemBySlot(ModifierLootingHandler.getLootingSlot(attacker));
        if (weapon.isEmpty() || ToolDamageUtil.isBroken(weapon))
        {
            return 0;
        }
        return ModifierUtil.getModifierLevel(weapon, TFModifiers.GROOVE.getId());
    }

    /**
     * 有首刀记录时只读取首刀等级。没有首刀记录时，必须由研槽武器起手或接续箭头。
     * @return 这一击是否触发了破抗
     */
    public static boolean onMeleeHit(LivingEntity attacker, LivingEntity target)
    {
        if (target.level().isClientSide)
        {
            return false;
        }
        int weapon = weaponLevel(attacker);
        if (weapon <= 0 && !target.getPersistentData().contains(MARKS))
        {
            return false;
        }
        CompoundTag marks = activeMarks(target);
        String owner = attacker.getStringUUID();
        CompoundTag mark = marks.getCompound(owner);
        int level = mark.contains("level") ? mark.getInt("level") : weapon;
        if (level <= 0)
        {
            return false;
        }
        if (mark.getInt("count") + 1 < MARKS_TO_BREAK && !marks.contains(UNOWNED))
        {
            mark.putInt("count", 1);
            mark.putInt("level", level);
            store(target, marks, owner, mark);
            return false;
        }
        if (mark.isEmpty()) marks.remove(UNOWNED);
        marks.remove(owner);
        if (marks.isEmpty()) target.getPersistentData().remove(MARKS);
        target.addEffect(new MobEffectInstance(TFEffects.ARMOR_BREAK.get(), BREAK_TICKS, level - 1, false, true, true), attacker);
        return true;
    }

    /** 破抗降低的保护点数（没有破抗时为 0） */
    public static int breakReduction(LivingEntity target)
    {
        MobEffectInstance effect = target.getEffect(TFEffects.ARMOR_BREAK.get());
        return effect == null ? 0 : (effect.getAmplifier() + 1) * PROTECTION_PER_LEVEL;
    }
}
