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
 * 研槽（金刚砂·近战）：近战命中时给目标叠 1 层磨痕，持续时间刷新为 4 秒。叠到 2 层时清空磨痕，
 * 让目标破抗 3 秒：期间受到直接近战物理伤害时，每级研槽降低 2 点有效保护，最低为 0；触发破抗的这一击已经生效。
 * <p>
 * 磨痕记在目标的持久数据里（层数 + 到期时间），不是状态效果，所以不算进共振的状态效果等级；
 * 破抗是状态效果，等级与研槽相同。刻痕（金刚砂箭头）只叠磨痕，破抗由研槽的近战命中触发。
 * 命中在 LivingHurtEvent 里判定（打中才算，并且在匠魂折算保护之前），减保护见 TFProtection。
 */
public class GrooveModifier extends TFModifier
{
    public static final int MARKS_TO_BREAK = 2;
    /** 每点有效保护减伤 1/25，每级研槽降低 8 个百分点。 */
    private static final int PROTECTION_PER_LEVEL = 2;
    public static final int MARK_TICKS = 4 * 20;
    public static final int BREAK_TICKS = 3 * 20;
    private static final String MARKS = "tinkerfighter.scratch_marks";
    private static final String MARKS_UNTIL = "tinkerfighter.scratch_until";

    @Override
    public void addTooltip(IToolStackView tool, ModifierEntry modifier, @Nullable Player player, List<Component> tooltip, TooltipKey key, TooltipFlag flag)
    {
        int points = PROTECTION_PER_LEVEL * modifier.getLevel();
        tooltip.add(applyStyle(Component.translatable("modifier.tinkerfighter.groove.stat", points, points * 4)));
    }

    /** 目标当前的磨痕层数（过期即为 0） */
    public static int marks(LivingEntity target)
    {
        CompoundTag data = target.getPersistentData();
        return data.getLong(MARKS_UNTIL) >= target.level().getGameTime() ? data.getInt(MARKS) : 0;
    }

    /** 叠 count 层磨痕并把持续时间刷新为 4 秒，返回叠完后的层数 */
    public static int addMarks(LivingEntity target, int count)
    {
        int marks = marks(target) + count;
        CompoundTag data = target.getPersistentData();
        data.putInt(MARKS, marks);
        data.putLong(MARKS_UNTIL, target.level().getGameTime() + MARK_TICKS);
        return marks;
    }

    public static void clearMarks(LivingEntity target)
    {
        target.getPersistentData().remove(MARKS);
        target.getPersistentData().remove(MARKS_UNTIL);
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
     * 直接近战命中：叠 1 层，满 2 层时清空并让目标破抗（等级 = 研槽等级）。
     * @return 这一击是否触发了破抗
     */
    public static boolean onMeleeHit(LivingEntity attacker, LivingEntity target)
    {
        int level = weaponLevel(attacker);
        if (level <= 0 || target.level().isClientSide)
        {
            return false;
        }
        if (addMarks(target, 1) < MARKS_TO_BREAK)
        {
            return false;
        }
        clearMarks(target);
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
