package com.diacletia.tinkerfighter.content.modifier;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.UseAnim;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.combat.MeleeHitModifierHook;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.context.ToolAttackContext;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;

/**
 * 截弦（锁链·绑定结）：满蓄力命中正在拉弓、装弩的目标时，使这一次拉弓或装填延后 4 刻；同一目标 3 秒内最多一次。
 * 命中时只把延迟挂在目标身上，目标下一次使用物品的 tick（LivingEntityUseItemEvent.Tick）再加到剩余使用时间里；
 * 目标在那之前松手或换物品，挂起的延迟作废。
 */
public class CutStringModifier extends TFModifier implements MeleeHitModifierHook
{
    public static final int DELAY_TICKS = 4;
    public static final int COOLDOWN_TICKS = 3 * 20;
    private static final String PENDING = "tinkerfighter.cut_string_delay";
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
        if (damageDealt > 0 && target != null && context.isFullyCharged())
        {
            tryCut(target);
        }
    }

    /** 目标正在拉弓或装弩 */
    public static boolean isDrawing(LivingEntity target)
    {
        if (!target.isUsingItem())
        {
            return false;
        }
        UseAnim animation = target.getUseItem().getUseAnimation();
        return animation == UseAnim.BOW || animation == UseAnim.CROSSBOW;
    }

    /** @return 是否挂上了延迟（不在拉弓、或者在 3 秒冷却内时返回 false） */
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
        data.putInt(PENDING, data.getInt(PENDING) + DELAY_TICKS);
        return true;
    }

    /** 目标使用物品的这一刻：把挂起的延迟加到剩余使用时间上 */
    public static int applyPending(LivingEntity entity, int remaining)
    {
        CompoundTag data = entity.getPersistentData();
        int pending = data.getInt(PENDING);
        if (pending <= 0)
        {
            return remaining;
        }
        data.remove(PENDING);
        return remaining + pending;
    }

    /** 开始 / 停止 / 完成使用物品时，挂起的延迟作废 */
    public static void clearPending(LivingEntity entity)
    {
        entity.getPersistentData().remove(PENDING);
    }
}
