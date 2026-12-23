package com.diacletia.tinkerfighter.content.modifier;

import com.diacletia.tinkerfighter.TinkerFighter;
import com.diacletia.tinkerfighter.content.effect.CooldownEffect;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.phys.EntityHitResult;
import slimeknights.mantle.client.TooltipKey;
import slimeknights.tconstruct.common.TinkerTags;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.armor.ModifyDamageModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.combat.MeleeHitModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.ranged.ProjectileHitModifierHook;
import slimeknights.tconstruct.library.modifiers.modules.technical.SlotInChargeModule;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.capability.TinkerDataCapability;
import slimeknights.tconstruct.library.tools.context.EquipmentContext;
import slimeknights.tconstruct.library.tools.context.ToolAttackContext;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;
import slimeknights.tconstruct.library.tools.nbt.ModDataNBT;
import slimeknights.tconstruct.library.tools.nbt.ModifierNBT;

import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.MobEffectEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.Predicate;

/**
 * 驱散（净琉璃）：
 * <ul>
 *   <li>武器：满蓄力命中时一共削掉目标 mdl 级增益（BENEFICIAL，包括匠魂那些牛奶清除不了的，如重复）。
 *       近战是蓄力条超过 90%（匠魂的 isFullyCharged，和原版暴击、横扫同一门槛）且造成了伤害；
 *       远程是暴击箭（匠魂弓拉满才射出暴击箭，弩射出的箭都是暴击箭），和斩杀同一规则。
 *       满蓄力的这一击结算期间，目标获得不了任何增益（复现的重复等被打时获得的增益），驱散只削目标原有的增益。</li>
 *   <li>盔甲（锁链基底）：被生物的伤害命中时（近战、弹射物、法术等，荆棘和自己造成的不算），
 *       一共削掉自己 mdl 级减益（HARMFUL），全身等级相加、只结算一次；冷却类效果不算。</li>
 * </ul>
 * 削法见 {@link #dispel}：从等级最高的开始，不够就移除它、接着削下一个，削剩的保留剩余时间。
 */
public class DispelModifier extends TFModifier implements MeleeHitModifierHook, ProjectileHitModifierHook, ModifyDamageModifierHook
{
    private static final TinkerDataCapability.TinkerDataKey<SlotInChargeModule.SlotInCharge> SLOT_KEY =
            TinkerDataCapability.TinkerDataKey.of(TinkerFighter.getResource("dispel"));

    /** 开发用（本地对打测试）：每次驱散后回调，平时为 null */
    @Nullable
    public static Tracer tracer;

    public interface Tracer
    {
        /** buffs 为 true 是武器驱散目标的增益，false 是盔甲驱散自己的减益 */
        void onDispel(LivingEntity target, @Nullable LivingEntity source, int levels, boolean buffs, List<MobEffectInstance> before, List<MobEffectInstance> after);
    }

    /**
     * 正在被满蓄力的驱散武器命中的目标：这一击结算期间不能获得增益（只在服务端）。
     * 近战从匠魂的 beforeMeleeHit 到 afterMeleeHit / failedMeleeHit；箭在命中钩子里登记，伤害紧接着在同一刻结算，这一刻结束时清掉。
     */
    private static final Set<LivingEntity> SEALED = Collections.newSetFromMap(new WeakHashMap<>());

    /** 这一击结算期间是否禁止目标获得增益（开发、测试用） */
    public static boolean isSealed(LivingEntity entity)
    {
        return SEALED.contains(entity);
    }

    @Override
    protected void registerHooks(ModuleHookMap.Builder hookBuilder)
    {
        super.registerHooks(hookBuilder);
        hookBuilder.addHook(this, ModifierHooks.MELEE_HIT, ModifierHooks.PROJECTILE_HIT, ModifierHooks.MODIFY_HURT);
        // 只算盔甲槽：匠魂默认把手持的工具（tconstruct:modifiable/held，包括剑）也算进全身等级，手里的净琉璃剑会让盔甲多削
        hookBuilder.addModule(new SlotInChargeModule(SLOT_KEY, null));
    }

    /** 增益：BENEFICIAL 类，包括匠魂牛奶清除不了的 */
    public static boolean isBuff(MobEffectInstance effect)
    {
        return effect.getEffect().getCategory() == MobEffectCategory.BENEFICIAL;
    }

    /** 减益：HARMFUL 类，冷却类效果除外 */
    public static boolean isDebuff(MobEffectInstance effect)
    {
        return effect.getEffect().getCategory() == MobEffectCategory.HARMFUL && !isCooldown(effect.getEffect());
    }

    /** 冷却类：本模组的冷却效果，以及注册名里带 cooldown / recharge 的（匠魂的传送、火球冷却是 HARMFUL） */
    public static boolean isCooldown(MobEffect effect)
    {
        if (effect instanceof CooldownEffect)
        {
            return true;
        }
        ResourceLocation id = BuiltInRegistries.MOB_EFFECT.getKey(effect);
        return id != null && (id.getPath().contains("cooldown") || id.getPath().contains("recharge"));
    }

    /** 同级先削剩余时间长的（无限时长最长），再按注册名排，结果固定 */
    private static final Comparator<MobEffectInstance> DISPEL_ORDER = Comparator
            .comparingInt(MobEffectInstance::getAmplifier).reversed()
            .thenComparing(Comparator.comparingInt((MobEffectInstance effect) -> effect.isInfiniteDuration() ? Integer.MAX_VALUE : effect.getDuration()).reversed())
            .thenComparing(effect -> String.valueOf(BuiltInRegistries.MOB_EFFECT.getKey(effect.getEffect())));

    /**
     * 一共削掉目标 levels 级符合条件的效果：从等级最高的开始削，不够 levels 级就移除它、接着削下一个；剩余时间不变。
     * 被削的效果下面藏着的、更弱更长的同种效果（原版的隐藏层）一并去掉，不会在之后恢复。
     * 返回实际削掉的级数。
     */
    public static int dispel(LivingEntity target, int levels, Predicate<MobEffectInstance> filter)
    {
        List<MobEffectInstance> matching = new ArrayList<>();
        for (MobEffectInstance effect : target.getActiveEffects())
        {
            if (filter.test(effect))
            {
                matching.add(effect);
            }
        }
        matching.sort(DISPEL_ORDER);
        int left = levels;
        for (MobEffectInstance effect : matching)
        {
            if (left <= 0)
            {
                break;
            }
            int have = effect.getAmplifier() + 1;
            if (have <= left)
            {
                if (target.removeEffect(effect.getEffect()))
                {
                    left -= have;
                }
            }
            else
            {
                MobEffectInstance lowered = new MobEffectInstance(effect.getEffect(), effect.getDuration(), effect.getAmplifier() - left,
                        effect.isAmbient(), effect.isVisible(), effect.showIcon());
                if (target.removeEffect(effect.getEffect()))
                {
                    target.addEffect(lowered);
                    left = 0;
                }
            }
        }
        return levels - left;
    }

    private static void dispelTraced(LivingEntity target, @Nullable LivingEntity source, int levels, boolean buffs)
    {
        Tracer trace = tracer;
        List<MobEffectInstance> before = trace == null ? List.of() : copyEffects(target);
        dispel(target, levels, buffs ? DispelModifier::isBuff : DispelModifier::isDebuff);
        if (trace != null)
        {
            trace.onDispel(target, source, levels, buffs, before, copyEffects(target));
        }
    }

    public static List<MobEffectInstance> copyEffects(LivingEntity entity)
    {
        List<MobEffectInstance> copy = new ArrayList<>();
        for (MobEffectInstance effect : entity.getActiveEffects())
        {
            copy.add(new MobEffectInstance(effect));
        }
        return copy;
    }

    @Override
    public float beforeMeleeHit(IToolStackView tool, ModifierEntry modifier, ToolAttackContext context, float damage, float baseKnockback, float knockback)
    {
        LivingEntity target = context.getLivingTarget();
        if (target != null && context.isFullyCharged() && !target.level().isClientSide)
        {
            SEALED.add(target);
        }
        return knockback;
    }

    @Override
    public void afterMeleeHit(IToolStackView tool, ModifierEntry modifier, ToolAttackContext context, float damageDealt)
    {
        LivingEntity target = context.getLivingTarget();
        if (target != null)
        {
            SEALED.remove(target);
            if (damageDealt > 0 && context.isFullyCharged() && target.isAlive() && !target.level().isClientSide)
            {
                dispelTraced(target, context.getAttacker(), modifier.getLevel(), true);
            }
        }
    }

    @Override
    public void failedMeleeHit(IToolStackView tool, ModifierEntry modifier, ToolAttackContext context, float damageAttempted)
    {
        LivingEntity target = context.getLivingTarget();
        if (target != null)
        {
            SEALED.remove(target);
        }
    }

    @Override
    public boolean onProjectileHitEntity(ModifierNBT modifiers, ModDataNBT persistentData, ModifierEntry modifier, Projectile projectile, EntityHitResult hit, @Nullable LivingEntity attacker, @Nullable LivingEntity target)
    {
        // 满蓄力才驱散：只认暴击箭
        if (target != null && projectile instanceof AbstractArrow arrow && arrow.isCritArrow() && target.isAlive() && !target.level().isClientSide)
        {
            // 匠魂在箭造成伤害之前调用这个钩子：先削原有的增益，再封住这支箭的伤害结算期间获得的增益
            dispelTraced(target, attacker, modifier.getLevel(), true);
            SEALED.add(target);
        }
        return false;
    }

    @Mod.EventBusSubscriber(modid = TinkerFighter.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
    public static final class Events
    {
        private Events() {}

        /** 被满蓄力的驱散武器命中、这一击还在结算时，拒绝任何增益（包括升级已有的增益） */
        @SubscribeEvent
        public static void onApplicable(MobEffectEvent.Applicable event)
        {
            if (!SEALED.isEmpty() && event.getEffectInstance().getEffect().getCategory() == MobEffectCategory.BENEFICIAL && SEALED.contains(event.getEntity()))
            {
                event.setResult(Event.Result.DENY);
            }
        }

        @SubscribeEvent
        public static void onDispelServerTick(TickEvent.ServerTickEvent event)
        {
            if (event.phase == TickEvent.Phase.END)
            {
                SEALED.clear();
            }
        }
    }

    /** 被生物的伤害命中：有攻击者、不是自己、不是荆棘 */
    public static boolean isHitByMob(LivingEntity entity, DamageSource source)
    {
        return source.getEntity() != null && source.getEntity() != entity && !source.is(DamageTypeTags.AVOIDS_GUARDIAN_THORNS);
    }

    @Override
    public float modifyDamageTaken(IToolStackView tool, ModifierEntry modifier, EquipmentContext context, EquipmentSlot slotType, DamageSource source, float amount, boolean isDirectDamage)
    {
        LivingEntity entity = context.getEntity();
        if (amount > 0 && !entity.level().isClientSide && isHitByMob(entity, source))
        {
            // 全身只结算一次：由一件盔甲代表全身等级之和
            int level = SlotInChargeModule.getLevel(context.getTinkerData(), SLOT_KEY, slotType);
            if (level > 0)
            {
                dispelTraced(entity, source.getEntity() instanceof LivingEntity living ? living : null, level, false);
            }
        }
        return amount;
    }

    @Override
    public void addTooltip(IToolStackView tool, ModifierEntry modifier, @Nullable Player player, List<Component> tooltip, TooltipKey tooltipKey, TooltipFlag tooltipFlag)
    {
        boolean armor = tool.hasTag(TinkerTags.Items.ARMOR);
        tooltip.add(modifier.getModifier().applyStyle(Component.translatable(
                armor ? "modifier.tinkerfighter.dispel.debuffs" : "modifier.tinkerfighter.dispel.buffs", modifier.getLevel())));
    }
}
