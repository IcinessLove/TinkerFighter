package com.diacletia.tinkerfighter.content.modifier;

import com.diacletia.tinkerfighter.library.TFCooldowns;
import com.diacletia.tinkerfighter.registry.TFEffects;
import com.diacletia.tinkerfighter.registry.TFModifiers;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.TooltipFlag;
import slimeknights.mantle.client.TooltipKey;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.tools.helper.ModifierUtil;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;

import javax.annotation.Nullable;
import java.util.List;

/**
 * 顺势一击（魂灵木·手柄）：主手从没有此特性的物品（包括空手）切换到有此特性的工具后的第一次攻击，
 * 蓄力达到 1 - 25% × 等级 及以上时按满蓄力结算。打出这样的一击后进入 10 秒内置冷却，所有带此特性的工具共用。
 * <p>
 * 切换在 PlayerTickEvent END 里检测，记一个"待补刀"标记；"攻击"指命中实体的攻击（AttackEntityEvent），
 * 切换后的第一次攻击不论成没成都用掉它。同一刻里先切换再攻击时 tick 结束还没来得及记下切换，攻击时也按切换算。
 * 补刀时在 AttackEntityEvent 里（攻击计时还没重置，匠魂和原版都在这之后才读蓄力）把攻击计时提到满，
 * 这一击的伤害、暴击、横扫、击退以及其他看"满蓄力"的特性都按满蓄力算。本来就满蓄力的一击不进入冷却。
 * 两端各算一次：服务端决定伤害，客户端决定暴击粒子和蓄力条上的红线。冷却只在服务端开始，客户端按同步过来的冷却效果判断。
 * 蓄力进度本身不改：同种物品之间切换时原版照常共享蓄力进度，只是首击按满蓄力算。
 */
public class FollowThroughModifier extends TFModifier
{
    public static final float CHARGE_PER_LEVEL = 0.25f;
    /** 内置冷却（刻），所有带此特性的工具共用 */
    public static final int COOLDOWN_TICKS = 10 * 20;
    /** 上一 tick 结束时主手已经是有此特性的工具 */
    private static final String HELD = "tinkerfighter.follow_through_held";
    /** 切换过来后还没攻击过 */
    private static final String ARMED = "tinkerfighter.follow_through_armed";

    @Override
    public void addTooltip(IToolStackView tool, ModifierEntry modifier, @Nullable Player player, List<Component> tooltip, TooltipKey key, TooltipFlag flag)
    {
        tooltip.add(modifier.getModifier().applyStyle(Component.translatable("modifier.tinkerfighter.follow_through.stat", Math.round(chargeThreshold(modifier.getLevel()) * 100))));
        tooltip.add(TFCooldowns.tooltipLine(player, TFEffects.FOLLOW_THROUGH_COOLDOWN.get(), null));
    }

    /** 切换后首击按满蓄力算所需的最低蓄力（0~1） */
    public static float chargeThreshold(int level)
    {
        return Math.max(0, 1 - CHARGE_PER_LEVEL * level);
    }

    /** 玩家 tick 结束：记下主手是否刚从没有此特性的物品切到有此特性的工具 */
    public static void onPlayerTickEnd(Player player)
    {
        CompoundTag data = player.getPersistentData();
        if (ModifierUtil.getModifierLevel(player.getMainHandItem(), TFModifiers.FOLLOW_THROUGH.getId()) > 0)
        {
            if (!data.getBoolean(HELD))
            {
                data.putBoolean(ARMED, true);
            }
            data.putBoolean(HELD, true);
        }
        else
        {
            data.remove(HELD);
            data.remove(ARMED);
        }
    }

    /** 切换后的首击还没打出（同一刻里先切换、tick 结束还没记下时也算） */
    private static boolean isArmed(CompoundTag data)
    {
        return data.getBoolean(ARMED) || !data.getBoolean(HELD);
    }

    /** 蓄力条上的红线位置：主手有此特性、切换后首击还没打出、冷却就绪时返回门槛（0~1），否则返回 -1 */
    public static float indicatorThreshold(Player player)
    {
        int level = ModifierUtil.getModifierLevel(player.getMainHandItem(), TFModifiers.FOLLOW_THROUGH.getId());
        if (level <= 0 || !isArmed(player.getPersistentData()) || !TFCooldowns.isReady(player, TFEffects.FOLLOW_THROUGH_COOLDOWN.get()))
        {
            return -1;
        }
        return chargeThreshold(level);
    }

    /** 玩家攻击实体（AttackEntityEvent，攻击计时还没重置）：切换后的第一击，蓄力够了就提到满 */
    public static void onAttack(Player player)
    {
        int level = ModifierUtil.getModifierLevel(player.getMainHandItem(), TFModifiers.FOLLOW_THROUGH.getId());
        if (level <= 0)
        {
            return;
        }
        CompoundTag data = player.getPersistentData();
        boolean armed = isArmed(data);
        data.remove(ARMED);
        data.putBoolean(HELD, true);
        if (!armed || !TFCooldowns.isReady(player, TFEffects.FOLLOW_THROUGH_COOLDOWN.get()))
        {
            return;
        }
        float charge = player.getAttackStrengthScale(0.5f);
        if (charge < 1 && charge >= chargeThreshold(level))
        {
            LeverageModifier.setAttackStrengthTicker(player, Mth.ceil(player.getCurrentItemAttackStrengthDelay()));
            if (!player.level().isClientSide)
            {
                TFCooldowns.start(player, TFEffects.FOLLOW_THROUGH_COOLDOWN.get(), COOLDOWN_TICKS);
            }
        }
    }
}
