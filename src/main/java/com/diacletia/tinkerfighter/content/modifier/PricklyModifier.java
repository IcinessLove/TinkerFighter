package com.diacletia.tinkerfighter.content.modifier;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.TooltipFlag;
import slimeknights.mantle.client.TooltipKey;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.combat.MeleeDamageModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.combat.MeleeHitModifierHook;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.context.ToolAttackContext;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;
import slimeknights.tconstruct.library.tools.stat.ToolStats;

import javax.annotation.Nullable;
import java.util.List;

/** 扎手（仙人掌·头部、手柄、绑定结）：每级 +1.5 条件伤害，每次近战出手直接扣除每级 1 点生命，最低留 1 点。 */
public class PricklyModifier extends TFModifier implements MeleeDamageModifierHook, MeleeHitModifierHook
{
    @Override
    protected void registerHooks(ModuleHookMap.Builder hookBuilder)
    {
        super.registerHooks(hookBuilder);
        hookBuilder.addHook(this, ModifierHooks.MELEE_DAMAGE, ModifierHooks.MELEE_HIT);
    }

    private static float bonus(IToolStackView tool, ModifierEntry modifier)
    {
        return 1.5f * modifier.getLevel() * tool.getMultiplier(ToolStats.ATTACK_DAMAGE);
    }

    @Override
    public float getMeleeDamage(IToolStackView tool, ModifierEntry modifier, ToolAttackContext context, float baseDamage, float damage)
    {
        return context.isProjectile() ? damage : damage + bonus(tool, modifier);
    }

    @Override
    public float beforeMeleeHit(IToolStackView tool, ModifierEntry modifier, ToolAttackContext context, float damage, float baseKnockback, float knockback)
    {
        // 在目标判定格挡之前结算。横扫等附加攻击同样受益，但不重复扣血。
        LivingEntity attacker = context.getAttacker();
        if (!attacker.level().isClientSide && !context.isProjectile() && !context.isExtraAttack()
                && attacker.getHealth() > 1 && !(attacker instanceof Player player && player.getAbilities().invulnerable))
        {
            attacker.setHealth(Math.max(1f, attacker.getHealth() - modifier.getLevel()));
        }
        return knockback;
    }

    @Override
    public void addTooltip(IToolStackView tool, ModifierEntry modifier, @Nullable Player player, List<Component> tooltip, TooltipKey key, TooltipFlag flag)
    {
        tooltip.add(modifier.getModifier().applyStyle(Component.translatable("modifier.tinkerfighter.prickly.stat",
                Math.round(bonus(tool, modifier) * 100) / 100f, modifier.getLevel())));
    }
}
