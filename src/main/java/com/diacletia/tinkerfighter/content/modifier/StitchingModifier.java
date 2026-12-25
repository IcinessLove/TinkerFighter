package com.diacletia.tinkerfighter.content.modifier;

import com.diacletia.tinkerfighter.TinkerFighter;
import com.diacletia.tinkerfighter.library.TFUtil;
import com.diacletia.tinkerfighter.registry.TFModifiers;
import net.minecraft.network.chat.Component;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.TooltipFlag;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import slimeknights.mantle.client.TooltipKey;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;
import slimeknights.tconstruct.library.utils.Util;

import javax.annotation.Nullable;
import java.util.List;

/** 腐革【缝合】。敌方伤害开启一次治疗，之后任何实际受伤都会重新计时。 */
@Mod.EventBusSubscriber(modid = TinkerFighter.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class StitchingModifier extends TFModifier
{
    private static final String DUE = "tinkerfighter.stitching_due";
    private static final String LEVEL = "tinkerfighter.stitching_level";
    private static final int DELAY = 120;

    /** 服务端经过全部格挡及吸收后仍有伤害时调用。 */
    public static void afterDamage(LivingEntity victim, DamageSource source)
    {
        var data = victim.getPersistentData();
        if (source.getEntity() instanceof LivingEntity attacker && attacker != victim
                && !victim.isAlliedTo(attacker) && !attacker.isAlliedTo(victim))
        {
            int level = TFUtil.totalArmorLevel(victim, TFModifiers.STITCHING.getId());
            if (level > 0) data.putInt(LEVEL, level);
            else data.remove(LEVEL);
        }
        if (data.contains(LEVEL)) data.putLong(DUE, victim.level().getGameTime() + DELAY);
        else data.remove(DUE);
    }

    @SubscribeEvent
    public static void onTick(LivingEvent.LivingTickEvent event)
    {
        var wearer = event.getEntity();
        if (wearer.level().isClientSide) return;
        var data = wearer.getPersistentData();
        if (!data.contains(DUE) || wearer.level().getGameTime() < data.getLong(DUE)) return;

        // 受击后临时换上更多腐革不能放大治疗。先清理，哪怕已满血或治疗被取消也只尝试一次。
        int level = Math.min(data.getInt(LEVEL), TFUtil.totalArmorLevel(wearer, TFModifiers.STITCHING.getId()));
        data.remove(DUE);
        data.remove(LEVEL);
        if (level > 0 && wearer.isAlive() && wearer.getHealth() < wearer.getMaxHealth()) wearer.heal(level);
    }

    @Override
    public void addTooltip(IToolStackView tool, ModifierEntry modifier, @Nullable Player player, List<Component> tooltip,
                           TooltipKey key, TooltipFlag flag)
    {
        tooltip.add(applyStyle(Component.translatable("modifier.tinkerfighter.stitching.stat",
                Util.COMMA_FORMAT.format(modifier.getLevel()))));
    }
}
