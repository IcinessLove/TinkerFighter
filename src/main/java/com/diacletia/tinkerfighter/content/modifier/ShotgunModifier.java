package com.diacletia.tinkerfighter.content.modifier;

import com.diacletia.tinkerfighter.TinkerFighter;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.ranged.ProjectileLaunchModifierHook;
import slimeknights.tconstruct.library.modifiers.modules.build.ModifierRequirementsModule;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;
import slimeknights.tconstruct.library.tools.nbt.ModDataNBT;
import slimeknights.tconstruct.tools.data.ModifierIds;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

public class ShotgunModifier extends TFModifier implements ProjectileLaunchModifierHook
{
    private static final String VOLLEY = "tinkerfighter.shotgun";
    private static final String SIDE = "tinkerfighter.shotgun_side";

    // 匠魂 fireCrossbow 每次反序列化一份弹药栈，循环中所有箭共享它，主箭在中间发射。
    private static final Map<ItemStack, Volley> VOLLEYS = new WeakHashMap<>();
    private static final Map<Projectile, Volley> IN_FLIGHT = new WeakHashMap<>();
    private static final Map<DamageSource, UUID> FOLLOW_UPS = new WeakHashMap<>();

    // 弹药栈或任一箭仍在使用时保留轮次。计数只持有目标 UUID，不保留实体。
    private static final class Volley
    {
        final UUID id = UUID.randomUUID();
        final Map<UUID, DeathKnellDamage.VolleyUsage> targets = new HashMap<>();
    }

    @Nullable
    static DeathKnellDamage.VolleyUsage usage(Projectile projectile, LivingEntity target)
    {
        Volley volley = IN_FLIGHT.get(projectile);
        return volley == null ? null : volley.targets.computeIfAbsent(target.getUUID(), id -> new DeathKnellDamage.VolleyUsage());
    }

    private static boolean fromVolley(@Nullable DamageSource source, UUID id, @Nullable AbstractArrow current)
    {
        if (source == null) return false;
        if (source.getDirectEntity() instanceof AbstractArrow other && !isFluid(source))
        {
            var tag = other.getPersistentData();
            return other != current && tag.hasUUID(VOLLEY) && id.equals(tag.getUUID(VOLLEY));
        }
        return id.equals(FOLLOW_UPS.get(source));
    }

    private static boolean isFluid(DamageSource source)
    {
        return source.getMsgId().startsWith("tconstruct.fluid.");
    }

    @Mod.EventBusSubscriber(modid = TinkerFighter.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
    public static final class Events
    {
        private Events() {}

        // 玻璃箭头先结算流体伤害，随后才结算箭伤。流体只能延续此前同轮命中的资格。
        @SubscribeEvent
        public static void onGlassArrowDamage(LivingAttackEvent event)
        {
            DamageSource source = event.getSource();
            if (event.getEntity().level().isClientSide || !(source.getDirectEntity() instanceof AbstractArrow arrow)
                    || !isFluid(source)) return;
            Volley volley = IN_FLIGHT.get(arrow);
            if (volley != null && fromVolley(event.getEntity().getLastDamageSource(), volley.id, arrow))
                FOLLOW_UPS.put(source, volley.id);
        }
    }

    // 刻末催命会覆盖上次箭伤的来源。只延续同轮箭伤已有的穿透资格，不越过其他攻击。
    static void afterDetonation(Projectile projectile, @Nullable DamageSource before, @Nullable DamageSource after)
    {
        Volley volley = IN_FLIGHT.get(projectile);
        if (volley != null && after != null && before != after && fromVolley(before, volley.id, null)
                && after.is(DamageTypes.INDIRECT_MAGIC))
            FOLLOW_UPS.put(after, volley.id);
    }

    @Override
    protected void registerHooks(ModuleHookMap.Builder hooks)
    {
        super.registerHooks(hooks);
        hooks.addModule(ModifierRequirementsModule.builder().requireModifier(ModifierIds.multishot, 1)
                .translationKey("modifier.tinkerfighter.shotgun.requirements").build());
        hooks.addHook(this, ModifierHooks.PROJECTILE_LAUNCH);
    }

    @Override
    public void onProjectileLaunch(IToolStackView tool, ModifierEntry modifier, LivingEntity shooter, ItemStack ammo,
                                   Projectile projectile, @Nullable AbstractArrow arrow, ModDataNBT data, boolean primary)
    {
        if (arrow == null || shooter.level().isClientSide || ammo.isEmpty() || tool.getModifierLevel(ModifierIds.multishot) == 0) return;
        var tag = arrow.getPersistentData();
        Volley volley = VOLLEYS.computeIfAbsent(ammo, stack -> new Volley());
        tag.putUUID(VOLLEY, volley.id);
        IN_FLIGHT.put(arrow, volley);
        tag.putBoolean(SIDE, !primary);
    }

    @Override
    public void onProjectileLaunch(IToolStackView tool, ModifierEntry modifier, LivingEntity shooter,
                                   Projectile projectile, @Nullable AbstractArrow arrow, ModDataNBT data, boolean primary)
    {
        // 无弹药栈的发射钩子不能区分不同轮次，匠魂弩使用上面的带弹药栈重载。
    }

    /** 在箭伤取整和暴击之后、护甲之前减半。只允许同一轮的另一支箭穿过上一次命中的保护。 */
    public static boolean hurt(AbstractArrow arrow, Entity target, DamageSource source, float amount)
    {
        var tag = arrow.getPersistentData();
        if (!tag.hasUUID(VOLLEY)) return target.hurt(source, amount);
        if (tag.getBoolean(SIDE)) amount *= 0.5f;
        if (!(target instanceof LivingEntity living) || living.invulnerableTime <= 10) return target.hurt(source, amount);
        DamageSource previous = living.getLastDamageSource();
        if (fromVolley(previous, tag.getUUID(VOLLEY), arrow))
        {
            int saved = living.invulnerableTime;
            living.invulnerableTime = 0;
            try
            {
                return living.hurt(source, amount);
            }
            finally
            {
                // 正常命中已生成新无敌帧。被格挡、取消或异常时也不能丢掉旧保护。
                living.invulnerableTime = Math.max(saved, living.invulnerableTime);
            }
        }
        return target.hurt(source, amount);
    }
}
