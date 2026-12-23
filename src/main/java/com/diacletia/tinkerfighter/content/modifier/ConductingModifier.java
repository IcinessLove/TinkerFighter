package com.diacletia.tinkerfighter.content.modifier;

import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.TooltipFlag;
import slimeknights.mantle.client.TooltipKey;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.build.ConditionalStatModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.combat.MeleeDamageModifierHook;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.context.ToolAttackContext;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;
import slimeknights.tconstruct.library.tools.stat.FloatToolStat;
import slimeknights.tconstruct.library.tools.stat.ToolStats;
import slimeknights.tconstruct.library.utils.Util;

import javax.annotation.Nullable;
import java.util.List;

/** 烈焰之骨·传导：沿用匠魂传导的结算顺序和乘算方式，着火时立即获得每级 20% 伤害。 */
public class ConductingModifier extends TFModifier implements MeleeDamageModifierHook, ConditionalStatModifierHook
{
    private static final float BONUS = 0.20f;

    @Override
    protected void registerHooks(ModuleHookMap.Builder hookBuilder)
    {
        super.registerHooks(hookBuilder);
        hookBuilder.addHook(this, ModifierHooks.MELEE_DAMAGE, ModifierHooks.MONSTER_MELEE_DAMAGE, ModifierHooks.CONDITIONAL_STAT);
    }

    @Override
    public int getPriority()
    {
        return 90;
    }

    /** 传导和火障都只看自身是否着火，有抗火时折半。 */
    static float burningLevel(LivingEntity entity, ModifierEntry modifier)
    {
        if (!entity.isOnFire())
        {
            return 0;
        }
        return modifier.getEffectiveLevel() * (entity.hasEffect(MobEffects.FIRE_RESISTANCE) ? 0.5f : 1f);
    }

    @Override
    public float getMeleeDamage(IToolStackView tool, ModifierEntry modifier, ToolAttackContext context, float baseDamage, float damage)
    {
        return damage * (1 + BONUS * emeraldBonusScale(tool) * burningLevel(context.getAttacker(), modifier));
    }

    @Override
    public float modifyStat(IToolStackView tool, ModifierEntry modifier, LivingEntity entity, FloatToolStat stat, float baseValue, float multiplier)
    {
        return stat == ToolStats.PROJECTILE_DAMAGE ? baseValue * (1 + BONUS * emeraldBonusScale(tool) * burningLevel(entity, modifier)) : baseValue;
    }

    @Override
    public void addTooltip(IToolStackView tool, ModifierEntry modifier, @Nullable Player player, List<Component> tooltip, TooltipKey tooltipKey, TooltipFlag tooltipFlag)
    {
        float percent = BONUS * 100 * emeraldBonusScale(tool) * modifier.getEffectiveLevel();
        tooltip.add(applyStyle(Component.translatable("modifier.tinkerfighter.conducting.stat",
                Util.COMMA_FORMAT.format(percent) + "%", Util.COMMA_FORMAT.format(percent / 2) + "%")));
    }
}
