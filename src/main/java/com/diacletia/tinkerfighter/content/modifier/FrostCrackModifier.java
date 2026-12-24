package com.diacletia.tinkerfighter.content.modifier;

import com.diacletia.tinkerfighter.library.OffhandMelee;
import com.diacletia.tinkerfighter.library.TFProtection;
import com.diacletia.tinkerfighter.registry.TFModifiers;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.Blocks;
import slimeknights.mantle.client.TooltipKey;
import slimeknights.mantle.util.OffhandCooldownTracker;
import slimeknights.tconstruct.common.TinkerTags;
import slimeknights.tconstruct.common.TinkerDamageTypes;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.ranged.ProjectileLaunchModifierHook;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.helper.ModifierUtil;
import slimeknights.tconstruct.library.tools.helper.ToolDamageUtil;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;
import slimeknights.tconstruct.library.tools.nbt.ModDataNBT;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;
import slimeknights.tconstruct.library.tools.stat.ToolStats;
import slimeknights.tconstruct.tools.entity.ThrownTool;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;

/**
 * 冰纹按留纹玩家和目标记录，立即生效。命中可以留纹，满蓄力的后续近战、箭击或匠魂投掷才可碎冰。
 * 冰纹的等级和有效期取自留纹武器，切换武器或手别不会改变它们。
 */
public class FrostCrackModifier extends TFModifier implements ProjectileLaunchModifierHook
{
    private static final String ARROW_WINDOW = "tinkerfighter.frost_window";
    private static final String ARROW_LEVEL = "tinkerfighter.frost_crack";
    private static final String ARROW_FULL = "tinkerfighter.frost_full";
    public static final float BONUS_PER_LEVEL = 0.08f;

    public static int window(float speed)
    {
        return speed > 0 ? Math.max(1, Math.round(24f / speed)) : 24;
    }

    public record Mark(long createdAt, long expireAt, int level)
    {
        public boolean isLit(long now)
        {
            return now >= createdAt && now < expireAt;
        }
    }

    private static final Map<LivingEntity, Map<UUID, Mark>> MARKS = new WeakHashMap<>();

    private record Swing(int target, boolean full) {}
    private record Hit(int target, float multiplier) {}
    // 原版 attack 在扣血前会重置冷却。速振的两段使用同一伤害源和目标。
    private static final Map<Player, Swing> SWINGS = new IdentityHashMap<>();
    private static final Map<DamageSource, Hit> HITS = new IdentityHashMap<>();
    // 同一玩家在同一刻发射的多重射击共享目标集合，即便各箭到达的刻数不同。
    private static final Map<Player, Set<UUID>> FIRING = new IdentityHashMap<>();
    private static final Map<AbstractArrow, Set<UUID>> VOLLEYS = new WeakHashMap<>();

    @Override
    protected void registerHooks(ModuleHookMap.Builder hookBuilder)
    {
        super.registerHooks(hookBuilder);
        hookBuilder.addHook(this, ModifierHooks.PROJECTILE_LAUNCH);
    }

    @Override
    public void addTooltip(IToolStackView tool, ModifierEntry modifier, @Nullable Player player, List<Component> tooltip, TooltipKey key, TooltipFlag flag)
    {
        tooltip.add(modifier.getModifier().applyStyle(Component.translatable("modifier.tinkerfighter.frost_crack.stat", Math.round(BONUS_PER_LEVEL * modifier.getLevel() * 100))));
    }

    @Override
    public void onProjectileLaunch(IToolStackView tool, ModifierEntry modifier, LivingEntity shooter, Projectile projectile, @Nullable AbstractArrow arrow, ModDataNBT persistentData, boolean primary)
    {
        if (arrow != null)
        {
            markArrow(arrow, modifier.getLevel(), tool.getStats().get(ToolStats.ATTACK_SPEED));
        }
    }

    /** 记下发射工具的凝裂等级 */
    public static void markArrow(AbstractArrow arrow, int level, float speed)
    {
        arrow.getPersistentData().putInt(ARROW_LEVEL, level);
        arrow.getPersistentData().putInt(ARROW_WINDOW, window(speed));
    }

    /** 无凝裂的弓弩也要记下蓄力。匠魂和原版都在箭加入世界前设置满弓暴击和弩箭标记。 */
    public static void onArrowJoin(AbstractArrow arrow, Player shooter)
    {
        if (arrow instanceof ThrownTool) return;
        arrow.getPersistentData().putBoolean(ARROW_FULL, arrow.isCritArrow() || arrow.shotFromCrossbow());
        VOLLEYS.put(arrow, FIRING.computeIfAbsent(shooter, ignored -> new HashSet<>()));
    }

    public static void beforeAttack(Player player, Entity target)
    {
        if (!player.level().isClientSide && MARKS.containsKey(target))
        {
            SWINGS.put(player, new Swing(target.getId(), player.getAttackStrengthScale(0.5f) > 0.9f));
        }
    }

    @Nullable
    public static Mark mark(LivingEntity target, UUID owner)
    {
        Map<UUID, Mark> marks = MARKS.get(target);
        return marks == null ? null : marks.get(owner);
    }

    private static boolean fullMelee(Player player, LivingEntity target, DamageSource source, boolean offhand)
    {
        // 先读取匠魂与 TMM 传给本次攻击的冷却。不能在伤害事件里重读已清零的主手条。
        if (source instanceof OffhandMelee melee && melee.tinkerfighter$meleeCooldown() >= 0)
        {
            return melee.tinkerfighter$meleeCooldown() > 0.9f;
        }
        // TMM 剑刃大师使用原版副手时直接 hurt，随后才会重置 Mantle 的副手冷却。
        if (offhand) return OffhandCooldownTracker.getCooldown(player) > 0.9f;
        Swing swing = SWINGS.get(player);
        return swing != null && swing.target == target.getId() ? swing.full : player.getAttackStrengthScale(0.5f) > 0.9f;
    }

    /** LivingHurtEvent 中只处理独立的近战、箭矢和投掷物理段，排除穿刺、共振和流体等追加伤害。 */
    public static float onHurt(LivingEntity target, DamageSource source, float amount)
    {
        if (amount <= 0 || target.level().isClientSide || !(source.getEntity() instanceof Player player) || player == target)
        {
            return amount;
        }
        Hit prior = HITS.get(source);
        if (prior != null && prior.target == target.getId())
        {
            return amount * prior.multiplier;
        }

        UUID owner = player.getUUID();
        long now = target.level().getGameTime();
        Mark mark = mark(target, owner);
        boolean active = mark != null && mark.isLit(now);
        int level;
        int duration;
        if (source.is(DamageTypes.ARROW) && source.getDirectEntity() instanceof AbstractArrow arrow)
        {
            var tag = arrow.getPersistentData();
            level = tag.getInt(ARROW_LEVEL);
            if (!active && level <= 0) return amount;
            Set<UUID> targets = VOLLEYS.get(arrow);
            if (targets != null && !targets.add(target.getUUID())) return amount;
            boolean full = tag.contains(ARROW_FULL) ? tag.getBoolean(ARROW_FULL) : arrow.isCritArrow() || arrow.shotFromCrossbow();
            if (active && !full) return amount;
            duration = tag.getInt(ARROW_WINDOW);
            if (duration <= 0) duration = 24;
        }
        else if (source.getDirectEntity() instanceof ThrownTool thrown
                && (source.is(TinkerDamageTypes.THROWN_TOOL) || source.is(TinkerDamageTypes.MELEE_THROWN_TOOL)))
        {
            // 标枪离手后可切换武器。攻击上下文保存投掷蓄力，实体自身保存投出的工具。
            if (active)
            {
                if (!(source instanceof OffhandMelee hit) || hit.tinkerfighter$meleeCooldown() <= 0.9f) return amount;
                return shatter(target, source, owner, mark, amount);
            }
            var tool = ToolStack.from(thrown.getDisplayTool());
            level = tool.getModifierLevel(TFModifiers.FROST_CRACK.getId());
            if (level <= 0) return amount;
            duration = window(tool.getStats().get(ToolStats.ATTACK_SPEED));
        }
        else if (TFProtection.isDirectMelee(source))
        {
            boolean offhand = source instanceof OffhandMelee hit && hit.tinkerfighter$isOffhandMelee()
                    || TmmChargeCompat.isOffhandStrike(player, target.getId());
            if (active)
            {
                if (!fullMelee(player, target, source, offhand)) return amount;
                return shatter(target, source, owner, mark, amount);
            }
            ItemStack weapon = offhand ? player.getOffhandItem() : player.getMainHandItem();
            if (weapon.isEmpty() || !weapon.is(TinkerTags.Items.MELEE) || ToolDamageUtil.isBroken(weapon)) return amount;
            level = ModifierUtil.getModifierLevel(weapon, TFModifiers.FROST_CRACK.getId());
            if (level <= 0) return amount;
            duration = window(ToolStack.from(weapon).getStats().get(ToolStats.ATTACK_SPEED));
        }
        else return amount;

        if (active) return shatter(target, source, owner, mark, amount);
        MARKS.computeIfAbsent(target, ignored -> new HashMap<>()).put(owner, new Mark(now, now + duration, level));
        HITS.put(source, new Hit(target.getId(), 1));
        if (player instanceof ServerPlayer serverPlayer)
        {
            serverPlayer.playNotifySound(SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.0f, 1.7f);
        }
        return amount;
    }

    private static float shatter(LivingEntity target, DamageSource source, UUID owner, Mark mark, float amount)
    {
        MARKS.get(target).remove(owner);
        float multiplier = 1 + BONUS_PER_LEVEL * mark.level;
        HITS.put(source, new Hit(target.getId(), multiplier));
        shatterEffects(target);
        return amount * multiplier;
    }

    private static void shatterEffects(LivingEntity target)
    {
        if (target.level() instanceof ServerLevel level)
        {
            double y = target.getY() + target.getBbHeight() * 0.5;
            double spread = target.getBbWidth() * 0.4;
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.ICE.defaultBlockState()), target.getX(), y, target.getZ(), 28, spread, target.getBbHeight() * 0.3, spread, 0.15);
            level.sendParticles(ParticleTypes.SNOWFLAKE, target.getX(), y, target.getZ(), 10, spread, target.getBbHeight() * 0.3, spread, 0.05);
            level.playSound(null, target.getX(), y, target.getZ(), SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 0.9f, 1.35f);
        }
    }

    /** 每刻清理出手快照和消融的冰纹。只向留纹者显示目标上的冰纹。 */
    public static void onServerTick(MinecraftServer server)
    {
        SWINGS.clear();
        HITS.clear();
        FIRING.clear();
        if (MARKS.isEmpty())
        {
            return;
        }
        Iterator<Map.Entry<LivingEntity, Map<UUID, Mark>>> targets = MARKS.entrySet().iterator();
        while (targets.hasNext())
        {
            Map.Entry<LivingEntity, Map<UUID, Mark>> entry = targets.next();
            LivingEntity target = entry.getKey();
            if (target == null || target.isRemoved() || !target.isAlive() || !(target.level() instanceof ServerLevel level))
            {
                targets.remove();
                continue;
            }
            long now = level.getGameTime();
            Iterator<Map.Entry<UUID, Mark>> owners = entry.getValue().entrySet().iterator();
            while (owners.hasNext())
            {
                Map.Entry<UUID, Mark> owned = owners.next();
                Mark mark = owned.getValue();
                if (now >= mark.expireAt)
                {
                    owners.remove();
                    continue;
                }
                ServerPlayer owner = server.getPlayerList().getPlayer(owned.getKey());
                if (owner == null || owner.level() != level)
                {
                    continue;
                }
                if ((now + target.getId()) % 3 == 0)
                {
                    double y = target.getY() + target.getBbHeight() * 0.6;
                    double spread = target.getBbWidth() * 0.4;
                    level.sendParticles(owner, ParticleTypes.SNOWFLAKE, true, target.getX(), y, target.getZ(), 3, spread, target.getBbHeight() * 0.25, spread, 0.0);
                    level.sendParticles(owner, ParticleTypes.SCRAPE, true, target.getX(), y, target.getZ(), 2, spread, target.getBbHeight() * 0.25, spread, 0.0);
                }
            }
            if (entry.getValue().isEmpty())
            {
                targets.remove();
            }
        }
    }
}
