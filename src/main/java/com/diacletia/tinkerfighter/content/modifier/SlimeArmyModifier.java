package com.diacletia.tinkerfighter.content.modifier;

import com.diacletia.tinkerfighter.TinkerFighter;
import com.diacletia.tinkerfighter.library.SlimeArmyScale;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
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
import slimeknights.tconstruct.library.tools.stat.ToolStats;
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
    private static final ResourceLocation GREATSWORD = new ResourceLocation("tinkersmastermind", "greatsword");
    private static final String COOLDOWNS = "tinkerfighter.slime_army_cooldowns";
    private static final int BASE_COOLDOWN = 180;
    private record Ally(Fluid fluid, String key) {}

    /** 只存在于本次近战流体结算中。保留流体原始等级，避免同时放大半径、击退及燃烧。 */
    public static final class BlastCharge extends FluidStack
    {
        public final float damageScale;

        private BlastCharge(Fluid fluid, int amount, float damageScale)
        {
            super(fluid, amount);
            this.damageScale = damageScale;
        }
    }

    private static int blastCooldown(IToolStackView tool)
    {
        float speed = tool.getStats().get(ToolStats.ATTACK_SPEED);
        // 取工具面板值，不受药水及骑士史莱姆的临时持握加速影响。
        return Mth.clamp((int)Math.round(BASE_COOLDOWN / Math.sqrt(Math.max(0.01f, speed))), 140, 200);
    }

    private static float blastScale(IToolStackView tool, float skill)
    {
        // 匠魂的条件伤害系数含绿宝石，军队爆炸只取基础系数。
        float weapon = tool.getMultiplier(ToolStats.ATTACK_DAMAGE) / emeraldBonusScale(tool);
        float base = Mth.clamp(1 + (weapon - 1) * 0.5f, 1, 1.35f);
        if (skill > 1f && GREATSWORD.equals(tool.getDefinition().getId()))
        {
            // TMM 大剑增伤段为 1～2 倍。将整段线性映射到普攻爆炸～2 倍，避免提前封顶。
            return Mth.clampedLerp(base, 2f, skill - 1f);
        }
        // 低系数武器只在增伤招式中完整继承系数，例如居合 0.8 × 2。普攻仍保留 1 倍下限。
        if (skill > 1f && weapon < 1f) return weapon * skill;
        return base * skill;
    }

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
                                @Nullable Projectile projectile, @Nullable EntityHitResult hit, float skill)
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
        // 同一玩家跨武器共享同材质、同序号部件的到期时间，换手不重算已开始的冷却。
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
        boolean steel = fluid == TinkerFluids.moltenSlimesteel.get();
        boolean meleeBlast = !steel && projectile == null && hit == null;
        float strength = steel ? cost * 0.5f : cost;
        int amount = (int) Math.ceil(effects.getAmount(fluid) * strength);
        if (amount <= 0) return;
        // 跟匠魂喷溅、迸射共用流体效果。只为这次命中构造流体，不读写真实储罐和弹药。
        FluidStack charge = meleeBlast ? new BlastCharge(fluid, amount, blastScale(tool, skill)) : new FluidStack(fluid, amount);
        var context = FluidEffectContext.builder(attacker.level()).user(attacker).projectile(projectile);
        if (hit != null) context.location(hit.getLocation());
        var entity = context.target(hit == null ? target : hit.getEntity(), target);
        if (effects.applyToEntity(charge, strength, entity, FluidAction.EXECUTE) <= 0) return;

        slime.removeAmount(tool, cost);
        int cooldown = meleeBlast ? blastCooldown(tool) : BASE_COOLDOWN;
        state.putLong("next", now + Math.round((float)cooldown / allies.size()));
        cooldowns.putLong(ally.key(), now + cooldown);
        attacker.getPersistentData().put(COOLDOWNS, cooldowns);
        state.putString("last", ally.key());
        data.put(ROTATION, state);
        if (hit == null) UseFluidOnHitModifier.spawnParticles(target, charge);
        else if (projectile != null) projectile.playSound(SoundEvents.GLASS_BREAK, 1f, 1f);
    }

    @Override
    public float beforeMeleeHit(IToolStackView tool, ModifierEntry modifier, ToolAttackContext context,
                                float damage, float baseKnockback, float knockback)
    {
        // TMM 先设置目标和倍率，物理段结算时就将其清空。只保存到这次攻击上下文上。
        var player = context.getPlayerAttacker();
        if (player != null && !player.level().isClientSide && !context.isProjectile() && context.isFullyCharged())
            ((SlimeArmyScale)context).tinkerfighter$setArmyScale(TmmChargeCompat.skillBonus(player, context.getTarget().getId()));
        return knockback;
    }

    @Override
    public void afterMeleeHit(IToolStackView tool, ModifierEntry modifier, ToolAttackContext context, float damageDealt)
    {
        var attacker = context.getAttacker();
        var target = context.getLivingTarget();
        if (target != null && damageDealt > 0 && context.isFullyCharged() && !attacker.level().isClientSide)
            trigger(tool, modifier.getLevel(), attacker, target, context.getProjectile(), null,
                    ((SlimeArmyScale)context).tinkerfighter$getArmyScale());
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
        if (tool != null) trigger(tool, Math.min(modifier.getLevel(), tool.getModifierLevel(getId())), attacker, target, projectile, hit, 1);
        return false;
    }
}
