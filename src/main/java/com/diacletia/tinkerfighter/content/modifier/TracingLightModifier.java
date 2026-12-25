package com.diacletia.tinkerfighter.content.modifier;

import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.phys.EntityHitResult;
import slimeknights.mantle.client.TooltipKey;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.combat.MeleeHitModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.combat.MonsterMeleeHitModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.ranged.ProjectileHitModifierHook;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.context.ToolAttackContext;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;
import slimeknights.tconstruct.library.tools.nbt.ModDataNBT;
import slimeknights.tconstruct.library.tools.nbt.ModifierNBT;

import javax.annotation.Nullable;
import java.util.List;

/** 夜光木【追光】。满蓄近战和弹射物命中使目标发光，相同等级只刷新时长。 */
public final class TracingLightModifier extends TFModifier implements MeleeHitModifierHook,
        MonsterMeleeHitModifierHook.RedirectAfter, ProjectileHitModifierHook
{
    @Override
    protected void registerHooks(ModuleHookMap.Builder hooks)
    {
        super.registerHooks(hooks);
        hooks.addHook(this, ModifierHooks.MELEE_HIT, ModifierHooks.MONSTER_MELEE_HIT, ModifierHooks.PROJECTILE_HIT);
    }

    private static int seconds(ModifierEntry modifier)
    {
        return 2 * Math.min(2, modifier.getLevel());
    }

    private static void mark(@Nullable LivingEntity attacker, @Nullable LivingEntity target, ModifierEntry modifier)
    {
        if (target != null && attacker != target && target.isAlive() && !target.level().isClientSide)
            target.addEffect(new MobEffectInstance(MobEffects.GLOWING, seconds(modifier) * 20), attacker);
    }

    @Override
    public void afterMeleeHit(IToolStackView tool, ModifierEntry modifier, ToolAttackContext context, float damageDealt)
    {
        // 匠魂投掷工具也走近战钩子，按弹射物命中处理。
        if (damageDealt > 0 && (context.isProjectile() || context.isFullyCharged()))
            mark(context.getAttacker(), context.getLivingTarget(), modifier);
    }

    @Override
    public boolean onProjectileHitEntity(ModifierNBT modifiers, ModDataNBT data, ModifierEntry modifier, Projectile projectile,
                                         EntityHitResult hit, @Nullable LivingEntity attacker, @Nullable LivingEntity target)
    {
        mark(attacker, target, modifier);
        return false;
    }

    @Override
    public void addTooltip(IToolStackView tool, ModifierEntry modifier, @Nullable Player player, List<Component> tooltip,
                           TooltipKey key, TooltipFlag flag)
    {
        tooltip.add(applyStyle(Component.translatable("modifier.tinkerfighter.tracing_light.stat", seconds(modifier))));
    }
}
