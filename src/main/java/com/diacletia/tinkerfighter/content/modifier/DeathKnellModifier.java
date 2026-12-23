package com.diacletia.tinkerfighter.content.modifier;

import com.diacletia.tinkerfighter.TinkerFighter;
import com.diacletia.tinkerfighter.registry.TFModifiers;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import slimeknights.mantle.client.TooltipKey;
import slimeknights.tconstruct.common.TinkerTags;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.combat.MeleeHitModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.combat.MonsterMeleeHitModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.ranged.ProjectileHitModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.ranged.ProjectileLaunchModifierHook;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.context.ToolAttackContext;
import slimeknights.tconstruct.library.tools.item.ranged.ModifiableLauncherItem;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;
import slimeknights.tconstruct.library.tools.nbt.ModDataNBT;
import slimeknights.tconstruct.library.tools.nbt.ModifierNBT;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;
import slimeknights.tconstruct.library.tools.stat.ToolStats;
import slimeknights.tconstruct.library.utils.Util;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

/** 催命：满蓄力近战与弹射物每次命中分别引爆中毒、凋零和流血。 */
public final class DeathKnellModifier extends TFModifier implements MeleeHitModifierHook, MonsterMeleeHitModifierHook.RedirectAfter,
        ProjectileLaunchModifierHook, ProjectileHitModifierHook
{
    private static final ResourceLocation CHARGE = TinkerFighter.getResource("death_knell_charge");
    private static final ResourceLocation MULTIPLIER = TinkerFighter.getResource("death_knell_multiplier");
    @Override
    protected void registerHooks(ModuleHookMap.Builder hooks)
    {
        super.registerHooks(hooks);
        hooks.addHook(this, ModifierHooks.MELEE_HIT, ModifierHooks.MONSTER_MELEE_HIT,
                ModifierHooks.PROJECTILE_LAUNCH, ModifierHooks.PROJECTILE_SHOT, ModifierHooks.PROJECTILE_HIT);
    }

    /** 匠魂按优先级从高到低遍历。等猛毒、流血等挂上本次命中的状态再结算。 */
    @Override
    public int getPriority()
    {
        return -100;
    }

    private static float attackMultiplier(IToolStackView tool)
    {
        float multiplier = tool.getMultiplier(ToolStats.ATTACK_DAMAGE);
        // 匠魂剑、劈刀及弓弩的条件攻击倍率已含绿宝石。只有不支持该属性的发射器会被匠魂跳过。
        if (tool.getItem() instanceof ModifiableLauncherItem && !ToolStats.ATTACK_DAMAGE.supports(tool.getItem()))
            multiplier *= emeraldBonusScale(tool);
        return multiplier;
    }

    @Override
    public void addTooltip(IToolStackView tool, ModifierEntry modifier, @Nullable Player player, List<Component> tooltip,
                           TooltipKey key, TooltipFlag flag)
    {
        if (!key.isShiftOrUnknown()) return;
        float multiplier = attackMultiplier(tool);
        boolean ranged = tool.hasTag(TinkerTags.Items.RANGED);
        if (!ranged || tool.hasTag(TinkerTags.Items.MELEE))
            addStats(tooltip, DeathKnellDamage.MELEE, modifier.getLevel(), multiplier);
        if (ranged)
        {
            addStats(tooltip, DeathKnellDamage.PROJECTILE, modifier.getLevel(), multiplier);
            if (tool.getModifierLevel(TFModifiers.SHOTGUN.getId()) > 0)
            {
                int jumps = 2 * DeathKnellDamage.ticksPerHit(modifier.getLevel());
                String cap = Util.COMMA_FORMAT.format(jumps * DeathKnellDamage.conversion(multiplier));
                tooltip.add(applyStyle(Component.translatable("modifier.tinkerfighter.death_knell.volley_stat", jumps, cap)));
            }
        }
    }

    private void addStats(List<Component> tooltip, DeathKnellDamage type, int level, float multiplier)
    {
        float factor = DeathKnellDamage.conversion(multiplier);
        int jumps = DeathKnellDamage.ticksPerHit(level);
        String rate = Util.COMMA_FORMAT.format(100f * factor) + "%";
        String cap = Util.COMMA_FORMAT.format(jumps * factor);
        String translation = type == DeathKnellDamage.PROJECTILE
                ? "modifier.tinkerfighter.death_knell.ranged_stat" : "modifier.tinkerfighter.death_knell.stat";
        tooltip.add(applyStyle(Component.translatable(translation, rate, jumps, cap)));
    }

    private static void hit(LivingEntity target, LivingEntity attacker, int level, float multiplier, float charge,
                            @Nullable Projectile projectile)
    {
        if (attacker.level().isClientSide || !target.isAlive() || attacker == target) return;
        if (projectile != null)
        {
            // 一支穿透箭对每个目标各计一次。投掷工具还可能走近战钩子，霰弹枪的不同箭则分别计数。
            String key = "tinkerfighter.death_knell." + target.getStringUUID();
            var tag = projectile.getPersistentData();
            if (tag.getBoolean(key)) return;
            tag.putBoolean(key, true);
        }

        if (projectile == null) DeathKnellDamage.MELEE.detonate(target, attacker, level, multiplier, charge);
        else Events.PENDING.add(() -> {
            if (target.isAlive()) DeathKnellDamage.PROJECTILE.detonate(target, attacker, level, multiplier, charge, projectile);
        });
    }

    @Override
    public void afterMeleeHit(IToolStackView tool, ModifierEntry modifier, ToolAttackContext context, float damageDealt)
    {
        var target = context.getLivingTarget();
        if (target == null || damageDealt <= 0 || context.isExtraAttack()) return;
        // 直接投掷的工具由 ThrownTool 发起附带弹体的近战攻击，蓄力已写在上下文里。
        if (context.isProjectile())
            hit(target, context.getAttacker(), modifier.getLevel(), attackMultiplier(tool), context.getCooldown(), context.getProjectile());
        else if (context.isFullyCharged())
            hit(target, context.getAttacker(), modifier.getLevel(), attackMultiplier(tool), 1, null);
    }

    @Override
    public void onProjectileLaunch(IToolStackView tool, ModifierEntry modifier, LivingEntity shooter, Projectile projectile,
                                   @Nullable AbstractArrow arrow, ModDataNBT data, boolean primary)
    {
        if (shooter.level().isClientSide) return;
        // 箭自身也可能带有催命。PROJECTILE_SHOT 传入的是弹药，此时读取射手正在使用的弓。
        var held = shooter.getUseItem();
        if (!(tool.getItem() instanceof ModifiableLauncherItem) && held.getItem() instanceof ModifiableLauncherItem)
            tool = ToolStack.from(held);
        float charge = held.getItem() instanceof BowItem ? Math.min(1f, shooter.getTicksUsingItem() / 20f)
                : ResonanceModifier.drawRatio(tool, shooter);
        data.putFloat(CHARGE, charge);
        // 发射后换手或更换装备不改变飞行中弹体的引爆倍率。
        data.putFloat(MULTIPLIER, attackMultiplier(tool));
    }

    @Override
    public boolean onProjectileHitEntity(ModifierNBT modifiers, ModDataNBT data, ModifierEntry modifier, Projectile projectile,
                                         EntityHitResult result, @Nullable LivingEntity attacker, @Nullable LivingEntity target)
    {
        if (target != null && attacker != null)
            hit(target, attacker, modifier.getLevel(), data.contains(MULTIPLIER) ? data.getFloat(MULTIPLIER) : 1,
                    data.contains(CHARGE) ? data.getFloat(CHARGE) : 1, projectile);
        return false;
    }

    @Mod.EventBusSubscriber(modid = TinkerFighter.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
    public static final class Events
    {
        private static final List<Runnable> PENDING = new ArrayList<>();

        private Events() {}

        /** 匠魂的弹体命中钩子早于箭伤。刻末再引爆，纳入箭附毒，并保留霰弹枪判断同轮箭伤所需的伤害来源。 */
        @SubscribeEvent
        public static void onDeathKnellServerTick(TickEvent.ServerTickEvent event)
        {
            if (event.phase != TickEvent.Phase.END || PENDING.isEmpty()) return;
            var pending = List.copyOf(PENDING);
            PENDING.clear();
            pending.forEach(Runnable::run);
        }
    }
}
