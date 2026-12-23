package com.diacletia.tinkerfighter.content.modifier;

import com.diacletia.tinkerfighter.TinkerFighter;
import com.diacletia.tinkerfighter.library.TFUtil;
import com.diacletia.tinkerfighter.registry.TFModifiers;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.LongTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.phys.EntityHitResult;
import slimeknights.mantle.client.TooltipKey;
import slimeknights.tconstruct.common.TinkerTags;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.combat.MeleeDamageModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.ranged.ProjectileHitModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.ranged.ProjectileLaunchModifierHook;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.context.ToolAttackContext;
import slimeknights.tconstruct.library.tools.helper.ModifierUtil;
import slimeknights.tconstruct.library.tools.helper.ToolDamageUtil;
import slimeknights.tconstruct.library.tools.item.ranged.ModifiableBowItem;
import slimeknights.tconstruct.library.tools.item.ranged.ModifiableCrossbowItem;
import slimeknights.tconstruct.library.tools.item.ranged.ModifiableLauncherItem;
import slimeknights.tconstruct.library.tools.nbt.IModDataView;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;
import slimeknights.tconstruct.library.tools.nbt.ModDataNBT;
import slimeknights.tconstruct.library.tools.nbt.ModifierNBT;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;
import slimeknights.tconstruct.library.tools.stat.ToolStats;

import javax.annotation.Nullable;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * 藏锋（匠魂硬玉·头部 / 手柄 / 弓臂 / 弓把）：蓄力满后连续持握 1.5 秒（30 刻）没有出手，下一次攻击附加
 * 2 × mdl 点条件伤害（近战再乘出手武器的条件伤害系数），并给目标这一次的击退额外 +0.20 力度（各级相同，受击退抗性影响）。
 * <p>
 * 计时在服务端每个玩家 tick 结束时进行，"蓄力满"的含义：
 * <ul>
 *     <li>近战：主手工具攻击冷却达到 100%，TMM 蓄力时按技能保留的普攻进度计时；</li>
 *     <li>弓：正在拉弓且已经拉满（拉弓刻数 ≥ 匠魂存在弓上的拉满刻数）；</li>
 *     <li>弩：主手（主手不是藏锋工具时看副手）的弩已装填。</li>
 * </ul>
 * 计时绑定在这一件物品（同一个 ItemStack 对象）和它所在的格子上：换到另一件同名工具时原版不重置攻击冷却，
 * 但藏锋从第 0 刻重新计时；切走、条件中断（挥击会重置攻击冷却，松弦、发射会结束拉弓 / 清空弩）都清空进度。
 * 近战在 AttackEntityEvent（匠魂结算伤害之前）判断是否就绪并消耗；挥空也会重置攻击冷却，于是同样清空；
 * 拿着装好的弩挥击时，按攻击计时变小判断挥过手，同样清空。
 * 弓弩在发射钩子里判断是否就绪，就绪时把加成存在这次射出的每支箭上（多重射击同一刻射出的都算），命中时计入箭的伤害。
 * <p>
 * 外观：开始计时时在工具持久数据里写下开始的游戏刻（{@link #SINCE}），客户端据此让硬玉部件逐渐变亮、第 30 刻闪光，
 * 之后保持明亮直到出手；中断时移除。这样整个蓄势过程只改两次物品 NBT。
 */
public class ConcealedEdgeModifier extends TFModifier implements MeleeDamageModifierHook, ProjectileLaunchModifierHook, ProjectileHitModifierHook
{
    public static final int HOLD_TICKS = 30;
    public static final float DAMAGE_PER_LEVEL = 2f;
    public static final float KNOCKBACK = 0.20f;
    /** 工具持久数据：本轮蓄势开始的游戏刻（只用于显示） */
    public static final ResourceLocation SINCE = TinkerFighter.getResource("concealed_since");
    /** 弹射物数据：就绪时射出的箭带的伤害加成 */
    public static final ResourceLocation ARROW_BONUS = TinkerFighter.getResource("concealed_bonus");
    /** 外观：蓄势期间的档数、就绪闪光的刻数 */
    public static final int DISPLAY_CHARGE_STEPS = 10;
    public static final int DISPLAY_FLASH_TICKS = 8;
    /** 副手的格子编号 */
    private static final int OFFHAND_SLOT = Inventory.SLOT_OFFHAND;

    private static final ResourceLocation SMASHING = new ResourceLocation("tinkersmastermind", "is_smashing");
    private static final Map<Player, State> STATES = new WeakHashMap<>();
    /** 这一刻要追加击退的目标（藏锋近战命中、藏锋箭命中时记下，目标的下一次击退用掉） */
    private static final Map<LivingEntity, Long> PENDING_KNOCKBACK = new WeakHashMap<>();

    /** 每个玩家的蓄势状态（只在服务端） */
    private static final class State
    {
        /** 正在计时的物品和它的格子 */
        @Nullable
        ItemStack stack;
        int slot = -1;
        /** 已经连续满蓄力的刻数 */
        int ticks;
        /** 打出藏锋近战的那一刻（同一次攻击的横扫等也算） */
        long strikeTick = Long.MIN_VALUE;
        /** 射出藏锋箭的那一刻（多重射击的其余箭也算） */
        long fireTick = Long.MIN_VALUE;
        /** 上一 tick 结束时的攻击计时，变小说明挥击过（服务端收到挥手包会重置攻击计时） */
        int lastTicker;
        boolean charging;
        boolean waveReady;
    }

    /** 当前要计时的物品：没有藏锋工具时为 null */
    private record Held(ItemStack stack, int slot, boolean charged) {}

    @Override
    protected void registerHooks(ModuleHookMap.Builder hookBuilder)
    {
        super.registerHooks(hookBuilder);
        hookBuilder.addHook(this, ModifierHooks.MELEE_DAMAGE, ModifierHooks.PROJECTILE_LAUNCH, ModifierHooks.PROJECTILE_HIT);
    }

    @Override
    public void addTooltip(IToolStackView tool, ModifierEntry modifier, @Nullable Player player, List<Component> tooltip, TooltipKey key, TooltipFlag flag)
    {
        float damage = DAMAGE_PER_LEVEL * modifier.getLevel();
        if (!(tool.getItem() instanceof ModifiableLauncherItem))
        {
            damage *= tool.getMultiplier(ToolStats.ATTACK_DAMAGE);
        }
        tooltip.add(modifier.getModifier().applyStyle(Component.translatable("modifier.tinkerfighter.concealed_edge.stat",
                Math.round(damage * 100) / 100f, KNOCKBACK)));
    }

    /* 计时 */

    private static boolean has(ItemStack stack)
    {
        return !stack.isEmpty() && stack.is(TinkerTags.Items.MODIFIABLE) && !ToolDamageUtil.isBroken(stack)
                && ModifierUtil.getModifierLevel(stack, TFModifiers.CONCEALED_EDGE.getId()) > 0;
    }

    private static int slot(Player player, InteractionHand hand)
    {
        return hand == InteractionHand.MAIN_HAND ? player.getInventory().selected : OFFHAND_SLOT;
    }

    /** 弩已装填 */
    public static boolean isLoaded(ItemStack crossbow)
    {
        return ToolStack.from(crossbow).getPersistentData().contains(ModifiableCrossbowItem.KEY_CROSSBOW_AMMO, Tag.TAG_COMPOUND);
    }

    @Nullable
    private static Held held(Player player)
    {
        // 正在拉的弓（主手或副手）
        if (player.isUsingItem())
        {
            InteractionHand hand = player.getUsedItemHand();
            ItemStack using = player.getItemInHand(hand);
            if (using.getItem() instanceof ModifiableBowItem && has(using))
            {
                return new Held(using, slot(player, hand), ResonanceModifier.drawRatio(ToolStack.from(using), player.getTicksUsingItem()) >= 1);
            }
        }
        ItemStack main = player.getMainHandItem();
        if (has(main))
        {
            boolean charged;
            if (main.getItem() instanceof ModifiableCrossbowItem)
            {
                charged = !player.isUsingItem() && isLoaded(main);
            }
            else if (main.getItem() instanceof ModifiableLauncherItem)
            {
                // 没在拉的弓
                charged = false;
            }
            else
            {
                charged = player.getAttackStrengthScale(0) >= 1;
            }
            return new Held(main, slot(player, InteractionHand.MAIN_HAND), charged);
        }
        ItemStack off = player.getOffhandItem();
        if (off.getItem() instanceof ModifiableCrossbowItem && has(off))
        {
            return new Held(off, OFFHAND_SLOT, !player.isUsingItem() && isLoaded(off));
        }
        return null;
    }

    /** 服务端玩家 tick 结束：推进或清空计时 */
    public static void onPlayerTickEnd(Player player)
    {
        if (player.level().isClientSide)
        {
            return;
        }
        State state = STATES.get(player);
        Held held = held(player);
        if (held == null && state == null)
        {
            return;
        }
        if (state == null)
        {
            state = new State();
            STATES.put(player, state);
        }
        if (held == null || held.stack != state.stack || held.slot != state.slot)
        {
            clearProgress(state);
            state.charging = false;
            state.waveReady = false;
            state.lastTicker = 0;
            state.strikeTick = Long.MIN_VALUE;
            state.stack = held == null ? null : held.stack;
            state.slot = held == null ? -1 : held.slot;
        }
        if (held == null)
        {
            STATES.remove(player);
            return;
        }
        // 弩不看攻击冷却，挥击要单独检测；近战的挥击本来就会让攻击冷却不满
        int ticker = LeverageModifier.attackStrengthTicker(player);
        boolean charged = held.charged;
        if (!(held.stack.getItem() instanceof ModifiableLauncherItem))
        {
            var clock = TmmChargeCompat.read(player);
            // 松手到突进/落地出刀之间只保留快照，不能趁位移补足 30 刻。
            if (clock.mode() == TmmChargeCompat.Mode.WAVE)
            {
                state.waveReady |= state.ticks >= HOLD_TICKS;
                clearProgress(state);
                return;
            }
            state.waveReady = false;
            if (clock.mode() == TmmChargeCompat.Mode.PENDING)
            {
                // 不让尚未就绪的部件在位移途中继续变亮。
                if (state.ticks < HOLD_TICKS) clearProgress(state);
                return;
            }
            boolean charging = clock.mode() == TmmChargeCompat.Mode.CHARGING;
            if (charging)
            {
                ticker = clock.attackTicks();
                charged = ticker >= player.getCurrentItemAttackStrengthDelay();
            }
            else if (state.charging || clock.mode() == TmmChargeCompat.Mode.LOCKED)
            {
                // 取消、挥空或进入收招，不能把技能中的进度带到下一击。
                charged = false;
            }
            state.charging = charging;
        }
        boolean swung = ticker < state.lastTicker;
        state.lastTicker = ticker;
        if (charged && !swung)
        {
            if (state.ticks == 0)
            {
                ToolStack.from(held.stack).getPersistentData().put(SINCE, LongTag.valueOf(player.level().getGameTime()));
            }
            state.ticks = Math.min(state.ticks + 1, 1_000_000);
        }
        else
        {
            clearProgress(state);
        }
        // 上次关服或掉落时没来得及清掉的显示标记
        if (state.ticks == 0 && hasDisplay(held.stack))
        {
            clearDisplay(held.stack);
        }
    }

    /** 清空进度和外观标记（物品还在原来的对象上，挪到别处也能清掉） */
    private static void clearProgress(State state)
    {
        state.ticks = 0;
        if (state.stack != null && hasDisplay(state.stack))
        {
            clearDisplay(state.stack);
        }
    }

    public static boolean hasDisplay(ItemStack stack)
    {
        return !stack.isEmpty() && stack.is(TinkerTags.Items.MODIFIABLE) && ToolStack.from(stack).getPersistentData().contains(SINCE, Tag.TAG_LONG);
    }

    public static void clearDisplay(ItemStack stack)
    {
        if (!stack.isEmpty() && stack.is(TinkerTags.Items.MODIFIABLE))
        {
            ModDataNBT data = ToolStack.from(stack).getPersistentData();
            if (data.contains(SINCE))
            {
                data.remove(SINCE);
            }
        }
    }

    /** 已连续满蓄力的刻数（测试和显示用） */
    public static int holdTicks(Player player)
    {
        State state = STATES.get(player);
        return state == null ? 0 : state.ticks;
    }

    public static boolean isReady(Player player)
    {
        return holdTicks(player) >= HOLD_TICKS;
    }

    /** 外观用：没有在蓄势 */
    public static final long NOT_HOLDING = Long.MIN_VALUE;

    /** 外观用：本轮蓄势开始的游戏刻，没有在蓄势时为 {@link #NOT_HOLDING} */
    public static long since(IModDataView data)
    {
        return data.contains(SINCE, Tag.TAG_LONG) ? data.get(SINCE, CompoundTag::getLong) : NOT_HOLDING;
    }

    /**
     * 外观阶段：0 不画；1~10 蓄势（越来越亮）；11~18 就绪闪光；19 就绪后保持
     * @param since 本轮蓄势开始的游戏刻，{@link #NOT_HOLDING} 表示没有在蓄势
     */
    public static int displayStage(long since, long now)
    {
        if (since == NOT_HOLDING)
        {
            return 0;
        }
        long elapsed = Math.max(0, now - since);
        if (elapsed < HOLD_TICKS)
        {
            return 1 + (int) (elapsed * DISPLAY_CHARGE_STEPS / HOLD_TICKS);
        }
        elapsed -= HOLD_TICKS;
        if (elapsed < DISPLAY_FLASH_TICKS)
        {
            return DISPLAY_CHARGE_STEPS + 1 + (int) elapsed;
        }
        return DISPLAY_CHARGE_STEPS + DISPLAY_FLASH_TICKS + 1;
    }

    /* 近战 */

    /** 玩家攻击实体（AttackEntityEvent，匠魂结算伤害之前）：就绪就标记这一次攻击为藏锋攻击，并消耗 */
    public static void onAttack(Player player)
    {
        if (player.level().isClientSide)
        {
            return;
        }
        State state = STATES.get(player);
        if (state == null || state.stack != player.getMainHandItem() || state.slot != player.getInventory().selected)
        {
            return;
        }
        // 拿着弓弩打人也会消耗，但不算藏锋近战；没就绪的攻击清掉标记，免得同一刻的下一次攻击沾到加成
        boolean strike = state.ticks >= HOLD_TICKS && !(state.stack.getItem() instanceof ModifiableLauncherItem);
        state.strikeTick = strike ? player.level().getGameTime() : Long.MIN_VALUE;
        clearProgress(state);
    }

    @Override
    public float getMeleeDamage(IToolStackView tool, ModifierEntry modifier, ToolAttackContext context, float baseDamage, float damage)
    {
        if (context.getAttacker() instanceof Player player && !player.level().isClientSide)
        {
            State state = STATES.get(player);
            long now = player.level().getGameTime();
            if (state == null || state.stack != player.getMainHandItem() || state.slot != player.getInventory().selected
                    || context.getHand() != InteractionHand.MAIN_HAND) return damage;
            // TMM 锤击直接调用匠魂额外攻击，没有 AttackEntityEvent。按同一击的所有目标共享加成。
            if (state.ticks >= HOLD_TICKS && tool.getPersistentData().getBoolean(SMASHING))
            {
                onAttack(player);
            }
            // 近距离剑气可能在首个玩家 tick 末尾读取飞行状态之前就命中。
            boolean wave = (state.waveReady || state.ticks >= HOLD_TICKS) && TmmChargeCompat.isWaveHit(player);
            if (wave)
            {
                state.waveReady = true;
                clearProgress(state);
            }
            if (wave || state.strikeTick == now)
            {
                LivingEntity target = context.getLivingTarget();
                if (target != null)
                {
                    PENDING_KNOCKBACK.put(target, now);
                }
                return damage + DAMAGE_PER_LEVEL * modifier.getLevel() * tool.getMultiplier(ToolStats.ATTACK_DAMAGE);
            }
        }
        return damage;
    }

    /* 弓弩 */

    @Override
    public void onProjectileLaunch(IToolStackView tool, ModifierEntry modifier, LivingEntity shooter, Projectile projectile, @Nullable AbstractArrow arrow, ModDataNBT persistentData, boolean primary)
    {
        if (!(shooter instanceof Player player) || player.level().isClientSide)
        {
            return;
        }
        State state = STATES.get(player);
        if (state == null)
        {
            return;
        }
        long now = player.level().getGameTime();
        if (state.ticks >= HOLD_TICKS || state.fireTick == now)
        {
            state.fireTick = now;
            if (arrow != null)
            {
                persistentData.putFloat(ARROW_BONUS, DAMAGE_PER_LEVEL * modifier.getLevel());
            }
        }
        clearProgress(state);
    }

    @Override
    public boolean onProjectileHitEntity(ModifierNBT modifiers, ModDataNBT persistentData, ModifierEntry modifier, Projectile projectile, EntityHitResult hit, @Nullable LivingEntity attacker, @Nullable LivingEntity target)
    {
        if (target != null && projectile instanceof AbstractArrow arrow && !projectile.level().isClientSide && persistentData.contains(ARROW_BONUS, Tag.TAG_FLOAT))
        {
            // 只加一次：穿透的箭保留已经加上的基础伤害，但只有第一个目标追加击退
            TFUtil.addArrowDamage(arrow, persistentData.getFloat(ARROW_BONUS));
            persistentData.remove(ARROW_BONUS);
            PENDING_KNOCKBACK.put(target, projectile.level().getGameTime());
        }
        return false;
    }

    /* 击退 */

    /** LivingKnockBackEvent（在击退抗性之前）：这一刻被藏锋命中的目标，第一次击退 +0.20 力度 */
    public static float knockbackBonus(LivingEntity target)
    {
        if (target.level().isClientSide)
        {
            return 0;
        }
        Long tick = PENDING_KNOCKBACK.remove(target);
        return tick != null && tick == target.level().getGameTime() ? KNOCKBACK : 0;
    }
}
