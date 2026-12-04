package com.diacletia.tinkerfighter.content.modifier;

import com.diacletia.tinkerfighter.TinkerFighter;
import com.diacletia.tinkerfighter.library.TFUtil;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.EntityHitResult;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.combat.MeleeDamageModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.ranged.ProjectileHitModifierHook;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.context.ToolAttackContext;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;
import slimeknights.tconstruct.library.tools.nbt.ModDataNBT;
import slimeknights.tconstruct.library.tools.nbt.ModifierNBT;

import javax.annotation.Nullable;

/** 斩杀（黑钢）：近战额外造成 目标已损生命 × 4.5% × mdl，远程 × 6% × mdl */
public class ExecuteModifier extends TFModifier implements MeleeDamageModifierHook, ProjectileHitModifierHook
{
    private static final ResourceLocation APPLIED = TinkerFighter.getResource("execute_applied");

    @Override
    protected void registerHooks(ModuleHookMap.Builder hookBuilder)
    {
        super.registerHooks(hookBuilder);
        hookBuilder.addHook(this, ModifierHooks.MELEE_DAMAGE, ModifierHooks.PROJECTILE_HIT);
    }

    private static float missingHealth(LivingEntity target)
    {
        return Math.max(0, target.getMaxHealth() - target.getHealth());
    }

    @Override
    public float getMeleeDamage(IToolStackView tool, ModifierEntry modifier, ToolAttackContext context, float baseDamage, float damage)
    {
        LivingEntity target = context.getLivingTarget();
        if (target == null)
        {
            return damage;
        }
        return damage + missingHealth(target) * 0.045f * modifier.getLevel();
    }

    @Override
    public boolean onProjectileHitEntity(ModifierNBT modifiers, ModDataNBT persistentData, ModifierEntry modifier, Projectile projectile, EntityHitResult hit, @Nullable LivingEntity attacker, @Nullable LivingEntity target)
    {
        if (target != null && projectile instanceof AbstractArrow arrow && !persistentData.getBoolean(APPLIED))
        {
            persistentData.putBoolean(APPLIED, true);
            TFUtil.addArrowDamage(arrow, missingHealth(target) * 0.06f * modifier.getLevel());
        }
        return false;
    }
}
