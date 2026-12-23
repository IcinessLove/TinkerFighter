package com.diacletia.tinkerfighter.content.modifier;

import com.diacletia.tinkerfighter.TinkerFighter;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.LongTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.TooltipFlag;
import slimeknights.mantle.client.TooltipKey;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.armor.ModifyDamageModifierHook;
import slimeknights.tconstruct.library.modifiers.modules.capacity.OverslimeModule;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.context.EquipmentContext;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;

import javax.annotation.Nullable;
import java.util.List;

/** 每件护甲独立消耗自己的黏液覆层，冷却随物品保存。 */
public class SlimeGuardModifier extends TFModifier implements ModifyDamageModifierHook
{
    private static final ResourceLocation READY_AT = TinkerFighter.getResource("slime_guard_ready_at");
    private static final int COOLDOWN_TICKS = 60;
    private static final int COST = 5;

    @Override
    protected void registerHooks(ModuleHookMap.Builder hookBuilder)
    {
        super.registerHooks(hookBuilder);
        // 匠魂在 LivingDamageEvent 中调用该钩子，此时护甲、保护、抗性和吸收生命均已结算。
        hookBuilder.addHook(this, ModifierHooks.MODIFY_DAMAGE);
    }

    @Override
    public int getPriority()
    {
        // 优先使用无需消耗覆层的坚守（50），再按剩余伤害扣费。
        return 25;
    }

    @Override
    public float modifyDamageTaken(IToolStackView tool, ModifierEntry modifier, EquipmentContext context,
                                   EquipmentSlot slotType, DamageSource source, float amount, boolean isDirectDamage)
    {
        var level = context.getEntity().level();
        if (level.isClientSide || amount <= 0 || slotType.getType() != EquipmentSlot.Type.ARMOR
                || tool.isBroken() || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY))
        {
            return amount;
        }

        var data = tool.getPersistentData();
        long now = level.getGameTime();
        if (now < data.get(READY_AT, CompoundTag::getLong))
        {
            return amount;
        }

        // 只购买用得上的整档，每 5 点最多挡 1 点。覆层不足一档时不扣费、不开冷却。
        var slime = OverslimeModule.INSTANCE;
        int steps = Math.min(Math.min(modifier.getLevel(), slime.getAmount(tool) / COST), (int) Math.ceil(amount));
        if (steps <= 0)
        {
            return amount;
        }
        slime.removeAmount(tool, steps * COST);
        data.put(READY_AT, LongTag.valueOf(now + COOLDOWN_TICKS));
        return Math.max(0, amount - steps);
    }

    @Override
    public void addTooltip(IToolStackView tool, ModifierEntry modifier, @Nullable Player player,
                           List<Component> tooltip, TooltipKey key, TooltipFlag flag)
    {
        int levels = modifier.getLevel();
        tooltip.add(applyStyle(Component.translatable("modifier.tinkerfighter.slime_guard.stat", COST * levels, levels)));
    }
}
