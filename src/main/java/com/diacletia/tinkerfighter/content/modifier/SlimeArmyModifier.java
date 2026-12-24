package com.diacletia.tinkerfighter.content.modifier;

import com.diacletia.tinkerfighter.TinkerFighter;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler.FluidAction;
import slimeknights.tconstruct.fluids.TinkerFluids;
import slimeknights.tconstruct.library.materials.definition.MaterialId;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.fluid.FluidEffectContext;
import slimeknights.tconstruct.library.modifiers.fluid.FluidEffectManager;
import slimeknights.tconstruct.library.modifiers.hook.combat.MeleeHitModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.combat.MonsterMeleeHitModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.ranged.ProjectileHitModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.ranged.ProjectileLaunchModifierHook;
import slimeknights.tconstruct.library.modifiers.modules.capacity.OverslimeModule;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.context.ToolAttackContext;
import slimeknights.tconstruct.library.tools.helper.ModifierUtil;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;
import slimeknights.tconstruct.library.tools.nbt.ModDataNBT;
import slimeknights.tconstruct.library.tools.nbt.ModifierNBT;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;
import slimeknights.tconstruct.tools.data.material.MaterialIds;
import slimeknights.tconstruct.tools.modifiers.ability.fluid.UseFluidOnHitModifier;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.UUID;

/** 统帅史莱姆【黏液军队】。每个可用黏液部件按装配顺序入队，实际命中时才扣发射工具的黏液覆层。 */
public final class SlimeArmyModifier extends TFModifier implements MeleeHitModifierHook, MonsterMeleeHitModifierHook.RedirectAfter,
        ProjectileLaunchModifierHook, ProjectileHitModifierHook
{
    private static final ResourceLocation ROTATION = TinkerFighter.getResource("slime_army_rotation");
    private static final ResourceLocation LAUNCHER = TinkerFighter.getResource("slime_army_launcher");
    private static final String COOLDOWNS = "tinkerfighter.slime_army_cooldowns";
    private static final int COOLDOWN = 180;
    private record Ally(Fluid fluid, String key) {}

    @Override
    protected void registerHooks(ModuleHookMap.Builder hooks)
    {
        super.registerHooks(hooks);
        hooks.addHook(this, ModifierHooks.MELEE_HIT, ModifierHooks.MONSTER_MELEE_HIT, ModifierHooks.PROJECTILE_LAUNCH, ModifierHooks.PROJECTILE_HIT);
    }

    @Nullable
    private static Fluid molten(MaterialId id)
    {
        if (id.equals(MaterialIds.slimesteel)) return TinkerFluids.moltenSlimesteel.get();
        if (id.equals(MaterialIds.queensSlime)) return TinkerFluids.moltenQueensSlime.get();
        if (id.equals(MaterialIds.cinderslime)) return TinkerFluids.moltenCinderslime.get();
        if (id.equals(MaterialIds.knightslime)) return TinkerFluids.moltenKnightslime.get();
        return null;
    }

    private static void trigger(IToolStackView tool, int level, LivingEntity attacker, LivingEntity target,
                                @Nullable Projectile projectile, @Nullable EntityHitResult hit)
    {
        var slime = OverslimeModule.INSTANCE;
        int cost = Math.min(level, slime.getAmount(tool));
        if (cost <= 0) return;

        long now = attacker.level().getGameTime();
        var data = tool.getPersistentData();
        CompoundTag state = data.get(ROTATION, CompoundTag::getCompound);
        if (state.getLong("next") > now) return;

        List<Ally> allies = new ArrayList<>(4);
        var counts = new HashMap<MaterialId, Integer>();
        for (var part : tool.getMaterials())
        {
            MaterialId id = part.getId();
            Fluid fluid = molten(id);
            if (fluid == null) continue;
            // 第一件沿用旧存档中的材料名，重复部件按同材质出现顺序单独计时。
            int number = counts.merge(id, 1, Integer::sum);
            allies.add(new Ally(fluid, number == 1 ? id.getPath() : id.getPath() + "#" + number));
        }
        if (allies.isEmpty()) return;

        int index = 0;
        for (int i = 0; i < allies.size(); i++)
        {
            if (allies.get(i).key().equals(state.getString("last")))
            {
                index = (i + 1) % allies.size();
                break;
            }
        }
        // 同一玩家跨武器共享同材质、同序号部件的 9 秒冷却，跳过尚在冷却的部件。
        var cooldowns = attacker.getPersistentData().getCompound(COOLDOWNS);
        int ready = 0;
        while (ready < allies.size() && cooldowns.getLong(allies.get(index).key()) > now)
        {
            index = (index + 1) % allies.size();
            ready++;
        }
        if (ready == allies.size()) return;
        Ally ally = allies.get(index);
        Fluid fluid = ally.fluid();
        var effects = FluidEffectManager.INSTANCE.find(fluid);
        if (!effects.hasEntityEffects()) return;
        // 只有军队召出的黏钢按半级喷溅结算。覆层费用和轮转仍按原规则。
        float strength = fluid == TinkerFluids.moltenSlimesteel.get() ? cost * 0.5f : cost;
        int amount = (int) Math.ceil(effects.getAmount(fluid) * strength);
        if (amount <= 0) return;
        // 跟匠魂喷溅、迸射共用流体效果。只为这次命中构造流体，不读写真实储罐和弹药。
        var charge = new FluidStack(fluid, amount);
        var context = FluidEffectContext.builder(attacker.level()).user(attacker).projectile(projectile);
        if (hit != null) context.location(hit.getLocation());
        var entity = context.target(hit == null ? target : hit.getEntity(), target);
        if (effects.applyToEntity(charge, strength, entity, FluidAction.EXECUTE) <= 0) return;

        slime.removeAmount(tool, cost);
        state.putLong("next", now + COOLDOWN / allies.size());
        cooldowns.putLong(ally.key(), now + COOLDOWN);
        attacker.getPersistentData().put(COOLDOWNS, cooldowns);
        state.putString("last", ally.key());
        data.put(ROTATION, state);
        if (hit == null) UseFluidOnHitModifier.spawnParticles(target, charge);
        else if (projectile != null) projectile.playSound(SoundEvents.GLASS_BREAK, 1f, 1f);
    }

    @Override
    public void afterMeleeHit(IToolStackView tool, ModifierEntry modifier, ToolAttackContext context, float damageDealt)
    {
        var attacker = context.getAttacker();
        var target = context.getLivingTarget();
        if (target != null && damageDealt > 0 && context.isFullyCharged() && !attacker.level().isClientSide)
            trigger(tool, modifier.getLevel(), attacker, target, context.getProjectile(), null);
    }

    @Override
    public void onProjectileLaunch(IToolStackView tool, ModifierEntry modifier, LivingEntity shooter, Projectile projectile,
                                   @Nullable AbstractArrow arrow, ModDataNBT persistentData, boolean primary)
    {
        if (shooter.level().isClientSide) return;
        var data = tool.getPersistentData();
        if (!data.contains(LAUNCHER)) data.putString(LAUNCHER, UUID.randomUUID().toString());
        persistentData.putString(LAUNCHER, data.getString(LAUNCHER));
    }

    @Nullable
    private ToolStack match(ItemStack stack, String launcher)
    {
        if (stack.isEmpty() || ModifierUtil.getModifierLevel(stack, getId()) == 0) return null;
        var tool = ToolStack.from(stack);
        return launcher.equals(tool.getPersistentData().getString(LAUNCHER)) ? tool : null;
    }

    @Nullable
    private ToolStack findLauncher(LivingEntity shooter, String launcher)
    {
        for (var stack : shooter.getHandSlots())
        {
            var match = match(stack, launcher);
            if (match != null) return match;
        }
        if (shooter instanceof Player player)
        {
            for (var stack : player.getInventory().items)
            {
                var match = match(stack, launcher);
                if (match != null) return match;
            }
        }
        return null;
    }

    @Override
    public boolean onProjectileHitEntity(ModifierNBT modifiers, ModDataNBT persistentData, ModifierEntry modifier, Projectile projectile,
                                         EntityHitResult hit, @Nullable LivingEntity attacker, @Nullable LivingEntity target)
    {
        if (attacker == null || target == null || attacker.level().isClientSide) return false;
        String launcher = persistentData.getString(LAUNCHER);
        if (launcher.isEmpty()) return false;
        // 同一把弓弩的多支箭共用工具上的轮转；换手、收回背包后仍能找到，丢弃后不再免费触发。
        var tool = findLauncher(attacker, launcher);
        if (tool != null) trigger(tool, Math.min(modifier.getLevel(), tool.getModifierLevel(getId())), attacker, target, projectile, hit);
        return false;
    }
}
