package com.diacletia.tinkerfighter.content.modifier;

import com.diacletia.tinkerfighter.library.TFUtil;
import com.diacletia.tinkerfighter.registry.TFModifiers;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemCooldowns;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraftforge.common.ToolActions;
import slimeknights.mantle.client.TooltipKey;
import slimeknights.tconstruct.common.TinkerTags;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.tools.helper.ModifierUtil;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;

import javax.annotation.Nullable;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * 稳架（浸脂木·盾牌基底，盾牌和层板盔甲的第三个部件都是盾牌基底）：
 * 脚踏地面、没在疾跑，连续举着带稳架的盾 15 刻后架稳。架稳时一次攻击禁用了这面盾，本次禁用时间 -20%；
 * 身上每件带稳架的盔甲（浸脂木基底的层板盔甲）再 -5%，合计最多 -30%。盔甲上的稳架单独不起作用。
 * <p>
 * 原版禁用盾牌是给盾牌物品加一段物品冷却（玩家用斧头、怪物用斧头都是 100 刻），没有事件能改时长：
 * 格挡时（ShieldBlockEvent）记下这一刻能缩短多少，服务端这一刻结束时如果盾刚进入冷却，就按比例改短。
 */
public class BracedModifier extends TFModifier
{
    public static final int BRACE_TICKS = 15;
    public static final float SHIELD_REDUCTION = 0.20f;
    public static final float ARMOR_REDUCTION = 0.05f;
    public static final float MAX_REDUCTION = 0.30f;

    /** 满足架盾条件的连续刻数（只在服务端记） */
    private static final Map<Player, Integer> HELD = new WeakHashMap<>();
    /** 这一刻格挡过、盾还没进冷却的玩家 */
    private static final Map<Player, Pending> PENDING = new WeakHashMap<>();

    private record Pending(Item shield, float reduction) {}

    @Override
    public void addTooltip(IToolStackView tool, ModifierEntry modifier, @Nullable Player player, List<Component> tooltip, TooltipKey key, TooltipFlag flag)
    {
        if (tool.hasTag(TinkerTags.Items.WORN_ARMOR))
        {
            tooltip.add(modifier.getModifier().applyStyle(Component.translatable("modifier.tinkerfighter.braced.stat.armor",
                    Math.round(ARMOR_REDUCTION * 100), Math.round(MAX_REDUCTION * 100))));
        }
        else
        {
            tooltip.add(modifier.getModifier().applyStyle(Component.translatable("modifier.tinkerfighter.braced.stat.shield",
                    BRACE_TICKS, Math.round(SHIELD_REDUCTION * 100))));
        }
    }

    /** 架盾条件：脚踏地面、没在疾跑、正举着带稳架的盾 */
    private static boolean bracing(Player player)
    {
        if (!player.onGround() || player.isSprinting() || !player.isUsingItem())
        {
            return false;
        }
        ItemStack shield = player.getUseItem();
        return shield.canPerformAction(ToolActions.SHIELD_BLOCK) && ModifierUtil.getModifierLevel(shield, TFModifiers.BRACED.getId()) > 0;
    }

    /** 服务端玩家 tick 结束：满足条件就累计，不满足就清零 */
    public static void onPlayerTick(Player player)
    {
        if (bracing(player))
        {
            HELD.merge(player, 1, Integer::sum);
        }
        else
        {
            HELD.remove(player);
        }
    }

    public static boolean isBraced(Player player)
    {
        return HELD.getOrDefault(player, 0) >= BRACE_TICKS && bracing(player);
    }

    /** 这一刻盾被禁用的话，禁用时间缩短的比例；没架稳为 0 */
    public static float reduction(Player player)
    {
        if (!isBraced(player))
        {
            return 0;
        }
        int pieces = TFUtil.armorLevels(player, TFModifiers.BRACED.getId()).size();
        return Math.min(MAX_REDUCTION, SHIELD_REDUCTION + ARMOR_REDUCTION * pieces);
    }

    /** 盾牌格挡成功（ShieldBlockEvent，在原版判断禁用之前） */
    public static void onBlock(Player player)
    {
        if (player.level().isClientSide)
        {
            return;
        }
        float reduction = reduction(player);
        Item shield = player.getUseItem().getItem();
        if (reduction > 0 && !player.getCooldowns().isOnCooldown(shield))
        {
            PENDING.put(player, new Pending(shield, reduction));
        }
    }

    /** 服务端每刻结束：这一刻格挡时盾被禁用了，就按比例缩短 */
    public static void onServerTickEnd()
    {
        if (!PENDING.isEmpty())
        {
            PENDING.forEach((player, pending) -> shorten(player.getCooldowns(), pending.shield(), pending.reduction()));
            PENDING.clear();
        }
    }

    /**
     * 把物品冷却缩短"总长 × reduction"刻。原版不公开冷却的总长和剩余刻数，
     * 用两个不同的 partialTick 读冷却比例：比例(0) - 比例(1) = 1 / 总长，比例(0) × 总长 = 剩余刻数。
     */
    public static void shorten(ItemCooldowns cooldowns, Item item, float reduction)
    {
        float now = cooldowns.getCooldownPercent(item, 0);
        float later = cooldowns.getCooldownPercent(item, 1);
        if (now <= 0 || now <= later)
        {
            return;
        }
        float total = 1 / (now - later);
        int shortened = Math.round(now * total) - Math.round(total * reduction);
        if (shortened > 0)
        {
            cooldowns.addCooldown(item, shortened);
        }
        else
        {
            cooldowns.removeCooldown(item);
        }
    }
}
