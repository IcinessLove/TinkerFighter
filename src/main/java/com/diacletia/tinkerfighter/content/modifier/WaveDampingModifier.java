package com.diacletia.tinkerfighter.content.modifier;

import com.diacletia.tinkerfighter.TinkerFighter;
import com.diacletia.tinkerfighter.library.TFUtil;
import com.diacletia.tinkerfighter.registry.TFModifiers;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.TooltipFlag;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import slimeknights.mantle.client.TooltipKey;
import slimeknights.mantle.data.predicate.damage.DamageSourcePredicate;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.armor.ProtectionModifierHook;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.context.EquipmentContext;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;

import javax.annotation.Nullable;
import java.util.List;
import java.util.UUID;

/** 海晶铜【消波】。每级增加一点弹射物保护，受到弹射物伤害后短暂加速。 */
@Mod.EventBusSubscriber(modid = TinkerFighter.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class WaveDampingModifier extends TFModifier implements ProtectionModifierHook
{
    private static final UUID SPEED = UUID.fromString("a7de50cf-f13e-4dd6-b3ed-e31297210d9b");
    private static final String UNTIL = "tinkerfighter.wave_damping_until";

    @Override
    protected void registerHooks(ModuleHookMap.Builder hooks)
    {
        super.registerHooks(hooks);
        hooks.addHook(this, ModifierHooks.PROTECTION);
    }

    @Override
    public float getProtectionModifier(IToolStackView tool, ModifierEntry modifier, EquipmentContext context,
                                       EquipmentSlot slot, DamageSource source, float protection)
    {
        if (slot.getType() == EquipmentSlot.Type.ARMOR && !tool.isBroken()
                && source.is(DamageTypeTags.IS_PROJECTILE) && DamageSourcePredicate.CAN_PROTECT.matches(source))
            return protection + modifier.getLevel();
        return protection;
    }

    private static void speed(LivingEntity wearer, int level)
    {
        TFUtil.setTransientModifier(wearer, Attributes.MOVEMENT_SPEED, SPEED, "tinkerfighter.wave_damping",
                0.03 * level, AttributeModifier.Operation.MULTIPLY_TOTAL);
    }

    public static void afterDamage(LivingEntity victim, DamageSource source)
    {
        if (!source.is(DamageTypeTags.IS_PROJECTILE)) return;
        int level = TFUtil.totalArmorLevel(victim, TFModifiers.WAVE_DAMPING.getId());
        if (level <= 0) return;
        // 同一 UUID 只刷新移速及截止时间，多重射击不会叠乘。
        speed(victim, level);
        victim.getPersistentData().putLong(UNTIL, victim.level().getGameTime() + 40);
    }

    @SubscribeEvent
    public static void onTick(LivingEvent.LivingTickEvent event)
    {
        var wearer = event.getEntity();
        if (wearer.level().isClientSide) return;
        var data = wearer.getPersistentData();
        if (!data.contains(UNTIL) || wearer.level().getGameTime() < data.getLong(UNTIL)) return;
        data.remove(UNTIL);
        speed(wearer, 0);
    }

    @Override
    public void addTooltip(IToolStackView tool, ModifierEntry modifier, @Nullable Player player, List<Component> tooltip,
                           TooltipKey key, TooltipFlag flag)
    {
        int level = modifier.getLevel();
        tooltip.add(applyStyle(Component.translatable("modifier.tinkerfighter.wave_damping.stat", 4 * level + "%", 3 * level + "%")));
    }
}
