package com.diacletia.tinkerfighter.content.modifier;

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
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.Blocks;
import slimeknights.mantle.client.TooltipKey;
import slimeknights.tconstruct.common.TinkerTags;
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

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

/**
 * 凝裂（冰玉·头部 / 手柄 / 弓臂 / 弓把）：攻击命中实体时留下冰纹，等待期和发亮期各为 30 / 留纹武器攻速 刻。
 * 发亮期间同一玩家再用凝裂工具命中同一目标会击碎冰纹，这一击的物理伤害 ×（1 + 20% × 这一击的凝裂等级），在护甲和保护之前结算。
 * <ul>
 *     <li>目标主动起跳（LivingJumpEvent，被击退腾空不算）时，未发亮的冰纹立即发亮，持续一个发亮期；已发亮的照原倒计时。</li>
 *     <li>命中未发亮的冰纹：普通伤害，从这一击重新留纹。碎冰消耗冰纹，下一次有效命中才再留纹。</li>
 *     <li>挥空、完全被格挡（伤害为 0）不留纹、不刷新、不碎冰。冰纹按 玩家 × 目标 记录，切换武器后仍在。</li>
 *     <li>近战看主手的近战工具；箭在发射时记下发射工具的等级，命中时按当时的冰纹状态判断。</li>
 * </ul>
 * 冰纹只在服务端记录；冰纹的雪花只发给留纹的玩家，发亮时给他一声提示，碎冰的声音和冰屑所有人都能看到。
 */
public class FrostCrackModifier extends TFModifier implements ProjectileLaunchModifierHook
{
    private static final String ARROW_WINDOW = "tinkerfighter.frost_window";

    public static int window(float speed)
    {
        return speed > 0 ? Math.max(1, Math.round(30f / speed)) : 30;
    }

    public static final float BONUS_PER_LEVEL = 0.20f;
    /** 箭的实体持久数据：发射工具的凝裂等级 */
    private static final String ARROW_LEVEL = "tinkerfighter.frost_crack";

    /** 目标 → 留纹玩家 → 冰纹 */
    private static final Map<LivingEntity, Map<UUID, Mark>> MARKS = new WeakHashMap<>();

    /** 一道冰纹：发亮和消融的游戏刻 */
    public static final class Mark
    {
        long litAt;
        long expireAt;
        boolean chimed;

        Mark(long litAt, long expireAt)
        {
            this.litAt = litAt;
            this.expireAt = expireAt;
        }

        public boolean isLit(long now)
        {
            return now >= litAt && now < expireAt;
        }
    }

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

    /** 主手（未损坏的）近战工具上的凝裂等级 */
    public static int weaponLevel(LivingEntity attacker)
    {
        ItemStack weapon = attacker.getMainHandItem();
        if (weapon.isEmpty() || !weapon.is(TinkerTags.Items.MELEE) || ToolDamageUtil.isBroken(weapon))
        {
            return 0;
        }
        return ModifierUtil.getModifierLevel(weapon, TFModifiers.FROST_CRACK.getId());
    }

    /** 这次伤害的凝裂等级：直接近战看主手武器，箭看发射时记下的等级；其他伤害为 0 */
    public static int hitLevel(DamageSource source)
    {
        if (TFProtection.isDirectMelee(source) && source.getEntity() instanceof LivingEntity attacker)
        {
            return weaponLevel(attacker);
        }
        if (source.getDirectEntity() instanceof AbstractArrow arrow && arrow.getPersistentData().contains(ARROW_LEVEL))
        {
            return arrow.getPersistentData().getInt(ARROW_LEVEL);
        }
        return 0;
    }

    @Nullable
    public static Mark mark(LivingEntity target, UUID owner)
    {
        Map<UUID, Mark> marks = MARKS.get(target);
        return marks == null ? null : marks.get(owner);
    }

    /**
     * LivingHurtEvent（护甲与保护之前）：玩家用凝裂工具有效命中时留纹，命中发亮的冰纹时碎冰。
     * @return 结算后的伤害
     */
    public static float onHurt(LivingEntity target, DamageSource source, float amount)
    {
        if (amount <= 0 || target.level().isClientSide || !(source.getEntity() instanceof Player player) || player == target)
        {
            return amount;
        }
        int level = hitLevel(source);
        if (level <= 0)
        {
            return amount;
        }
        long now = target.level().getGameTime();
        Map<UUID, Mark> marks = MARKS.computeIfAbsent(target, t -> new HashMap<>());
        Mark mark = marks.get(player.getUUID());
        if (mark != null && mark.isLit(now))
        {
            marks.remove(player.getUUID());
            shatterEffects(target);
            return amount * (1 + BONUS_PER_LEVEL * level);
        }
        int duration = source.getDirectEntity() instanceof AbstractArrow arrow
                ? arrow.getPersistentData().getInt(ARROW_WINDOW)
                : window(ToolStack.from(player.getMainHandItem()).getStats().get(ToolStats.ATTACK_SPEED));
        if (duration <= 0) duration = 30; // 更新前已射出的箭
        marks.put(player.getUUID(), new Mark(now + duration, now + 2L * duration));
        return amount;
    }

    /** 目标主动起跳：未发亮的冰纹立即发亮，保留完整发亮期 */
    public static void onJump(LivingEntity target)
    {
        Map<UUID, Mark> marks = MARKS.get(target);
        if (marks == null || target.level().isClientSide)
        {
            return;
        }
        long now = target.level().getGameTime();
        for (Mark mark : marks.values())
        {
            if (now < mark.litAt && now < mark.expireAt)
            {
                mark.expireAt = now + (mark.expireAt - mark.litAt);
                mark.litAt = now;
            }
        }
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

    /** 服务端每刻：清掉消融的冰纹，发亮时提示留纹的玩家，给他看冰纹的雪花 */
    public static void onServerTick(MinecraftServer server)
    {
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
                boolean lit = mark.isLit(now);
                if (lit && !mark.chimed)
                {
                    mark.chimed = true;
                    owner.playNotifySound(SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.0f, 1.7f);
                }
                if ((now + target.getId()) % (lit ? 3 : 6) == 0)
                {
                    double y = target.getY() + target.getBbHeight() * 0.6;
                    double spread = target.getBbWidth() * 0.35;
                    level.sendParticles(owner, ParticleTypes.SNOWFLAKE, true, target.getX(), y, target.getZ(), lit ? 3 : 1, spread, target.getBbHeight() * 0.25, spread, 0.0);
                    if (lit)
                    {
                        level.sendParticles(owner, ParticleTypes.SCRAPE, true, target.getX(), y, target.getZ(), 2, spread, target.getBbHeight() * 0.25, spread, 0.0);
                    }
                }
            }
            if (entry.getValue().isEmpty())
            {
                targets.remove();
            }
        }
    }
}
