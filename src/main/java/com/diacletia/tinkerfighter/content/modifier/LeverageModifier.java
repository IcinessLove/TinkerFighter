package com.diacletia.tinkerfighter.content.modifier;

import com.diacletia.tinkerfighter.library.TFCooldowns;
import com.diacletia.tinkerfighter.library.TFUtil;
import com.diacletia.tinkerfighter.registry.TFEffects;
import com.diacletia.tinkerfighter.registry.TFModifiers;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;
import slimeknights.mantle.client.TooltipKey;
import slimeknights.tconstruct.common.TinkerTags;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.tools.helper.ModifierUtil;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;

import javax.annotation.Nullable;
import java.lang.reflect.Field;
import java.util.List;

/**
 * 借势（魂灵木·盾牌基底 / 层板盔甲基底）：用任何盾牌格挡成功后 10 刻内，放下盾并以主手满蓄力反击命中，
 * 则这次攻击后的回复时间缩短（举着的魂灵木盾牌每级 2 刻 + 穿着的魂灵木层板盔甲每级 1 刻），冷却 4 秒。
 * <p>
 * Forge 把原版的"重置攻击冷却"挪到了 Player.attack 的末尾，所以命中时只记下要缩短的刻数，
 * 在玩家下一次 tick 开始时（原版自增攻击计时之前）再加到攻击计时上。
 * 只改服务端的攻击计时：伤害按服务端结算，客户端准星下的冷却条不会同步变短。
 */
public class LeverageModifier extends TFModifier
{
    public static final int WINDOW_TICKS = 10;
    public static final int SHIELD_TICKS = 2;
    public static final int ARMOR_TICKS = 1;
    public static final int COOLDOWN_TICKS = 4 * 20;
    /** 满蓄力：和匠魂、原版暴击一样按 0.9 算 */
    public static final float FULL_CHARGE = 0.9f;

    private static final String BLOCK_TIME = "tinkerfighter.leverage_block";
    private static final String BLOCK_TICKS = "tinkerfighter.leverage_ticks";
    private static final String PENDING = "tinkerfighter.leverage_pending";
    private static final String APPLY = "tinkerfighter.leverage_apply";
    /** LivingEntity.attackStrengthTicker */
    private static final Field ATTACK_STRENGTH_TICKER = ObfuscationReflectionHelper.findField(LivingEntity.class, "f_20922_");

    @Override
    public void addTooltip(IToolStackView tool, ModifierEntry modifier, @Nullable Player player, List<Component> tooltip, TooltipKey key, TooltipFlag flag)
    {
        int ticks = modifier.getLevel() * (tool.hasTag(TinkerTags.Items.WORN_ARMOR) ? ARMOR_TICKS : SHIELD_TICKS);
        tooltip.add(modifier.getModifier().applyStyle(Component.translatable("modifier.tinkerfighter.leverage.stat", ticks)));
        tooltip.add(TFCooldowns.tooltipLine(player, TFEffects.LEVERAGE_COOLDOWN.get(), null));
    }

    /** 格挡这一刻能缩短的刻数：正在举着的盾牌（不论是不是匠魂的）+ 身上的层板盔甲 */
    public static int reductionTicks(LivingEntity entity)
    {
        int ticks = 0;
        ItemStack shield = entity.getUseItem();
        if (!shield.isEmpty() && !shield.is(TinkerTags.Items.WORN_ARMOR))
        {
            ticks += SHIELD_TICKS * ModifierUtil.getModifierLevel(shield, TFModifiers.LEVERAGE.getId());
        }
        return ticks + ARMOR_TICKS * TFUtil.totalArmorLevel(entity, TFModifiers.LEVERAGE.getId());
    }

    /** 盾牌格挡成功（ShieldBlockEvent）：记下格挡时间和可缩短的刻数 */
    public static void onBlock(Player player)
    {
        if (player.level().isClientSide || !TFCooldowns.isReady(player, TFEffects.LEVERAGE_COOLDOWN.get()))
        {
            return;
        }
        int ticks = reductionTicks(player);
        if (ticks > 0)
        {
            CompoundTag data = player.getPersistentData();
            data.putLong(BLOCK_TIME, player.level().getGameTime());
            data.putInt(BLOCK_TICKS, ticks);
        }
    }

    /** 玩家发起攻击（AttackEntityEvent，此时攻击冷却还没重置）：格挡后 10 刻内且满蓄力，标记这一刻的攻击 */
    public static void onAttack(Player player, float charge)
    {
        CompoundTag data = player.getPersistentData();
        if (player.level().isClientSide || !data.contains(BLOCK_TIME) || charge < FULL_CHARGE)
        {
            return;
        }
        long now = player.level().getGameTime();
        if (now - data.getLong(BLOCK_TIME) <= WINDOW_TICKS && TFCooldowns.isReady(player, TFEffects.LEVERAGE_COOLDOWN.get()))
        {
            data.putLong(PENDING, now);
        }
    }

    /** 这一刻标记过的攻击命中了目标：记下下一 tick 要缩短的刻数，进入冷却 */
    public static boolean onHit(Player player)
    {
        CompoundTag data = player.getPersistentData();
        if (!data.contains(PENDING) || data.getLong(PENDING) != player.level().getGameTime())
        {
            return false;
        }
        data.putInt(APPLY, data.getInt(BLOCK_TICKS));
        data.remove(PENDING);
        data.remove(BLOCK_TIME);
        data.remove(BLOCK_TICKS);
        TFCooldowns.start(player, TFEffects.LEVERAGE_COOLDOWN.get(), COOLDOWN_TICKS);
        return true;
    }

    /** 玩家 tick 开始（原版自增攻击计时之前）：攻击后的重置已经完成，在这里补上缩短的刻数 */
    public static void onPlayerTickStart(Player player)
    {
        CompoundTag data = player.getPersistentData();
        int ticks = data.getInt(APPLY);
        if (ticks > 0)
        {
            data.remove(APPLY);
            setAttackStrengthTicker(player, attackStrengthTicker(player) + ticks);
        }
    }

    public static int attackStrengthTicker(LivingEntity entity)
    {
        try
        {
            return ATTACK_STRENGTH_TICKER.getInt(entity);
        }
        catch (IllegalAccessException e)
        {
            throw new IllegalStateException(e);
        }
    }

    public static void setAttackStrengthTicker(LivingEntity entity, int ticks)
    {
        try
        {
            ATTACK_STRENGTH_TICKER.setInt(entity, ticks);
        }
        catch (IllegalAccessException e)
        {
            throw new IllegalStateException(e);
        }
    }
}
