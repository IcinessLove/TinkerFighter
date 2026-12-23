package com.diacletia.tinkerfighter.content.modifier;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraftforge.common.Tags;
import slimeknights.mantle.client.TooltipKey;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.combat.MeleeHitModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.interaction.GeneralInteractionModifierHook;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.context.ToolAttackContext;
import slimeknights.tconstruct.library.tools.item.ranged.ModifiableBowItem;
import slimeknights.tconstruct.library.tools.item.ranged.ModifiableCrossbowItem;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;

import javax.annotation.Nullable;
import java.util.List;

/**
 * 截弦（锁链·绑定结）：满蓄力命中时，打断当前拉弓或装弩。同一目标 3 秒内最多一次。
 */
public class CutStringModifier extends TFModifier implements MeleeHitModifierHook
{
    public static final int COOLDOWN_TICKS = 3 * 20;
    private static final String COOLDOWN = "tinkerfighter.cut_string_cooldown";

    @Override
    protected void registerHooks(ModuleHookMap.Builder hookBuilder)
    {
        super.registerHooks(hookBuilder);
        hookBuilder.addHook(this, ModifierHooks.MELEE_HIT);
    }

    @Override
    public void afterMeleeHit(IToolStackView tool, ModifierEntry modifier, ToolAttackContext context, float damageDealt)
    {
        LivingEntity target = context.getLivingTarget();
        if (damageDealt > 0 && target != null && !context.isProjectile() && context.isFullyCharged())
        {
            tryCut(target);
        }
    }

    @Override
    public void addTooltip(IToolStackView tool, ModifierEntry modifier, @Nullable Player player, List<Component> tooltip, TooltipKey key, TooltipFlag flag)
    {
        tooltip.add(applyStyle(Component.translatable("modifier.tinkerfighter.cut_string.stat", COOLDOWN_TICKS / 20)));
    }

    /** 目标正在拉弓或装弩 */
    public static boolean isDrawing(LivingEntity target)
    {
        if (!target.isUsingItem())
        {
            return false;
        }
        ItemStack stack = target.getUseItem();
        // 匠魂带格挡的弓弩会显示 BLOCK 动画。拉弓或装弩才会记录蓄力时间，已装填的弩举起格挡时不打断。
        if (stack.getItem() instanceof ModifiableBowItem || stack.getItem() instanceof ModifiableCrossbowItem)
        {
            var data = ToolStack.from(stack).getPersistentData();
            return data.getInt(GeneralInteractionModifierHook.KEY_DRAWTIME) > 0
                    && data.getCompound(ModifiableCrossbowItem.KEY_CROSSBOW_AMMO).isEmpty();
        }
        return switch (stack.getUseAnimation())
        {
            case BOW -> stack.getItem() instanceof BowItem || stack.is(Tags.Items.TOOLS_BOWS);
            case CROSSBOW -> (stack.getItem() instanceof CrossbowItem || stack.is(Tags.Items.TOOLS_CROSSBOWS))
                    && !CrossbowItem.isCharged(stack);
            default -> false;
        };
    }

    /** @return 是否成功打断 */
    public static boolean tryCut(LivingEntity target)
    {
        if (target.level().isClientSide || !isDrawing(target))
        {
            return false;
        }
        long now = target.level().getGameTime();
        CompoundTag data = target.getPersistentData();
        if (data.contains(COOLDOWN) && data.getLong(COOLDOWN) > now)
        {
            return false;
        }
        data.putLong(COOLDOWN, now + COOLDOWN_TICKS);
        // 取消使用会同步到持弓玩家和旁观者。releaseUsingItem 会松弦射箭或完成装填。
        target.stopUsingItem();
        return true;
    }
}
