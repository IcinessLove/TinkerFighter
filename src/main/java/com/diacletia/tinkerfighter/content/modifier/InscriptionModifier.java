package com.diacletia.tinkerfighter.content.modifier;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraft.core.Direction;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.combat.MeleeDamageModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.mining.BreakSpeedModifierHook;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.context.ToolAttackContext;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;
import slimeknights.tconstruct.library.tools.stat.ToolStats;

import java.util.UUID;

/**
 * 铭文词条的公共部分：按百分比提高近战攻击伤害和挖掘速度。
 * 同一工具上几个铭文的近战百分比各自乘以本次武器的基础物理攻击再相加（设计稿"各百分比相加后作用于基础物理攻击"）；
 * 挖掘速度按工具的挖掘速度属性乘百分比，再乘匠魂给的效果倍率（急迫、水下等）。
 */
public abstract class InscriptionModifier extends TFModifier implements MeleeDamageModifierHook, BreakSpeedModifierHook
{
    @Override
    protected void registerHooks(ModuleHookMap.Builder hookBuilder)
    {
        super.registerHooks(hookBuilder);
        hookBuilder.addHook(this, ModifierHooks.MELEE_DAMAGE, ModifierHooks.BREAK_SPEED);
    }

    /** 这次近战的伤害百分比加成 */
    protected float meleeBonus(IToolStackView tool, ModifierEntry modifier, ToolAttackContext context)
    {
        return 0;
    }

    /** 这次挖掘的速度百分比加成 */
    protected float miningBonus(IToolStackView tool, ModifierEntry modifier, PlayerEvent.BreakSpeed event)
    {
        return 0;
    }

    @Override
    public float getMeleeDamage(IToolStackView tool, ModifierEntry modifier, ToolAttackContext context, float baseDamage, float damage)
    {
        return damage + baseDamage * meleeBonus(tool, modifier, context);
    }

    @Override
    public void onBreakSpeed(IToolStackView tool, ModifierEntry modifier, PlayerEvent.BreakSpeed event, Direction sideHit, boolean isEffective, float miningSpeedModifier)
    {
        if (isEffective)
        {
            float bonus = miningBonus(tool, modifier, event);
            if (bonus > 0)
            {
                event.setNewSpeed(event.getNewSpeed() + tool.getStats().get(ToolStats.MINING_SPEED) * bonus * miningSpeedModifier);
            }
        }
    }

    /** 读玩家身上某个临时属性修饰的数值（服务端算好后同步到客户端，用来让两端的挖掘速度一致） */
    public static double modifierAmount(LivingEntity entity, Attribute attribute, UUID id)
    {
        AttributeInstance instance = entity.getAttribute(attribute);
        AttributeModifier modifier = instance == null ? null : instance.getModifier(id);
        return modifier == null ? 0 : modifier.getAmount();
    }
}
