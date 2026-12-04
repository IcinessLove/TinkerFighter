package com.diacletia.tinkerfighter.content.modifier;

import com.diacletia.tinkerfighter.TinkerFighter;
import com.diacletia.tinkerfighter.registry.TFOres;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.LongTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.Tags;
import net.minecraftforge.event.entity.player.PlayerEvent;
import slimeknights.mantle.client.TooltipKey;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.build.ConditionalStatModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.ranged.ProjectileLaunchModifierHook;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.context.ToolAttackContext;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;
import slimeknights.tconstruct.library.tools.nbt.ModDataNBT;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;
import slimeknights.tconstruct.library.tools.stat.FloatToolStat;
import slimeknights.tconstruct.library.tools.stat.ToolStats;

import javax.annotation.Nullable;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

/** 五个铭文词条 */
public final class InscriptionTraits
{
    private InscriptionTraits() {}

    /** 弹射物上的标记：由带余威 / 见闻的工具射出（击杀时给射手主手的这件工具记账） */
    public static final String KILL_CREDIT = "tinkerfighter.inscription_kill_credit";

    /**
     * 见闻（生物铭文）：这件工具每击杀一种此前没记录过的生物，挖掘速度与近战攻击伤害各 +1%，每项最多 12% × mdl。
     * 记录（实体类型）保存在工具上，同一种只记一次。
     */
    public static class Bestiary extends InscriptionModifier implements ProjectileLaunchModifierHook
    {
        public static final ResourceLocation RECORD = TinkerFighter.getResource("bestiary");

        @Override
        protected void registerHooks(ModuleHookMap.Builder hookBuilder)
        {
            super.registerHooks(hookBuilder);
            hookBuilder.addHook(this, ModifierHooks.PROJECTILE_LAUNCH);
        }

        public static List<String> recorded(IToolStackView tool)
        {
            String record = tool.getPersistentData().getString(RECORD);
            return record.isEmpty() ? List.of() : Arrays.asList(record.split(","));
        }

        /** 已记录的种数（不拆字符串，渲染时每帧都要算） */
        public static int count(IToolStackView tool)
        {
            String record = tool.getPersistentData().getString(RECORD);
            if (record.isEmpty())
            {
                return 0;
            }
            int count = 1;
            for (int i = 0; i < record.length(); i++)
            {
                if (record.charAt(i) == ',')
                {
                    count++;
                }
            }
            return count;
        }

        public static float bonus(IToolStackView tool, int level)
        {
            return 0.01f * Math.min(recorded(tool).size(), 12 * level);
        }

        /** 记下一种新生物 */
        public static void record(ItemStack stack, ResourceLocation type)
        {
            ToolStack tool = ToolStack.from(stack);
            List<String> recorded = recorded(tool);
            if (!recorded.contains(type.toString()))
            {
                tool.getPersistentData().putString(RECORD, recorded.isEmpty() ? type.toString() : String.join(",", recorded) + "," + type);
            }
        }

        @Override
        protected float meleeBonus(IToolStackView tool, ModifierEntry modifier, ToolAttackContext context)
        {
            return bonus(tool, modifier.getLevel());
        }

        @Override
        protected float miningBonus(IToolStackView tool, ModifierEntry modifier, PlayerEvent.BreakSpeed event)
        {
            return bonus(tool, modifier.getLevel());
        }

        @Override
        public void onProjectileLaunch(IToolStackView tool, ModifierEntry modifier, LivingEntity shooter, Projectile projectile, @Nullable AbstractArrow arrow, ModDataNBT persistentData, boolean primary)
        {
            projectile.getPersistentData().putBoolean(KILL_CREDIT, true);
        }

        @Override
        public void addTooltip(IToolStackView tool, ModifierEntry modifier, @Nullable Player player, List<Component> tooltip, TooltipKey key, TooltipFlag flag)
        {
            tooltip.add(modifier.getModifier().applyStyle(Component.translatable("modifier.tinkerfighter.bestiary.stat",
                    recorded(tool).size(), Math.round(bonus(tool, modifier.getLevel()) * 100))));
        }
    }

    /**
     * 余威（战争铭文）：这件工具每击杀一个生物 +40 充能（上限 100），按游戏时间每秒流失 5（收进背包也照样流失）；
     * 近战攻击伤害 +(8% + 12% × mdl) × 充能 / 100。近战或它射出的弹射物完成的击杀都算。
     */
    public static class LingeringMight extends InscriptionModifier implements ProjectileLaunchModifierHook
    {
        public static final ResourceLocation CHARGE = TinkerFighter.getResource("lingering_charge");
        public static final ResourceLocation TIME = TinkerFighter.getResource("lingering_time");
        public static final float PER_KILL = 40;
        public static final float MAX = 100;
        public static final float DECAY_PER_SECOND = 5;

        @Override
        protected void registerHooks(ModuleHookMap.Builder hookBuilder)
        {
            super.registerHooks(hookBuilder);
            hookBuilder.addHook(this, ModifierHooks.PROJECTILE_LAUNCH);
        }

        /** 当前充能（按上次记录的游戏时间算流失） */
        public static float charge(IToolStackView tool, long now)
        {
            float stored = tool.getPersistentData().getFloat(CHARGE);
            long time = tool.getPersistentData().get(TIME, CompoundTag::getLong);
            return Math.max(0, stored - DECAY_PER_SECOND * Math.max(0, now - time) / 20f);
        }

        public static void onKill(ItemStack stack, long now)
        {
            ToolStack tool = ToolStack.from(stack);
            tool.getPersistentData().putFloat(CHARGE, Math.min(MAX, charge(tool, now) + PER_KILL));
            tool.getPersistentData().put(TIME, LongTag.valueOf(now));
        }

        public static float maxBonus(int level)
        {
            return 0.08f + 0.12f * level;
        }

        @Override
        protected float meleeBonus(IToolStackView tool, ModifierEntry modifier, ToolAttackContext context)
        {
            return maxBonus(modifier.getLevel()) * charge(tool, context.getAttacker().level().getGameTime()) / MAX;
        }

        @Override
        public void onProjectileLaunch(IToolStackView tool, ModifierEntry modifier, LivingEntity shooter, Projectile projectile, @Nullable AbstractArrow arrow, ModDataNBT persistentData, boolean primary)
        {
            projectile.getPersistentData().putBoolean(KILL_CREDIT, true);
        }

        @Override
        public void addTooltip(IToolStackView tool, ModifierEntry modifier, @Nullable Player player, List<Component> tooltip, TooltipKey key, TooltipFlag flag)
        {
            float charge = player == null ? 0 : charge(tool, player.level().getGameTime());
            tooltip.add(modifier.getModifier().applyStyle(Component.translatable("modifier.tinkerfighter.lingering_might.stat",
                    Math.round(charge), Math.round(maxBonus(modifier.getLevel()) * charge))));
        }
    }

    /**
     * 共鸣（情绪铭文）：全服在线玩家里主手或副手拿着任意带共鸣工具的人数（含自己，不限队伍和维度，双持只算 1 人），
     * 每人给本件工具 +1% 近战攻击伤害、近战攻击速度、弹射物初速度、挖掘速度；人数按本件等级封顶，每级最多 8 人。
     * 人数每秒在服务端统计一次；攻击速度用主手工具对应的临时属性修饰，客户端据此算挖掘速度。
     */
    public static class Chorus extends InscriptionModifier implements ConditionalStatModifierHook
    {
        public static final UUID ATTACK_SPEED_ID = UUID.fromString("3c6a9b21-58e4-4d07-9f1a-7b2e6c48d913");
        /** 服务端每秒统计一次的持有人数 */
        public static int holders;

        @Override
        protected void registerHooks(ModuleHookMap.Builder hookBuilder)
        {
            super.registerHooks(hookBuilder);
            hookBuilder.addHook(this, ModifierHooks.CONDITIONAL_STAT);
        }

        public static int counted(int level)
        {
            return Math.min(holders, 8 * level);
        }

        @Override
        protected float meleeBonus(IToolStackView tool, ModifierEntry modifier, ToolAttackContext context)
        {
            return 0.01f * counted(modifier.getLevel());
        }

        /** 客户端不知道服务端的人数，挖掘速度改按同步过来的攻击速度修饰算（两端一致） */
        @Override
        protected float miningBonus(IToolStackView tool, ModifierEntry modifier, PlayerEvent.BreakSpeed event)
        {
            return (float) modifierAmount(event.getEntity(), Attributes.ATTACK_SPEED, ATTACK_SPEED_ID);
        }

        @Override
        public float modifyStat(IToolStackView tool, ModifierEntry modifier, LivingEntity living, FloatToolStat stat, float baseValue, float multiplier)
        {
            if (stat == ToolStats.VELOCITY && !living.level().isClientSide)
            {
                return baseValue * (1 + 0.01f * counted(modifier.getLevel()));
            }
            return baseValue;
        }

        @Override
        public void addTooltip(IToolStackView tool, ModifierEntry modifier, @Nullable Player player, List<Component> tooltip, TooltipKey key, TooltipFlag flag)
        {
            tooltip.add(modifier.getModifier().applyStyle(Component.translatable("modifier.tinkerfighter.chorus.stat", 8 * modifier.getLevel())));
        }
    }

    /**
     * 连作（生产铭文）：有效采掘矿石、原木这类成片资源时，数目标周围 3×3×3（不含目标）的同种资源，每块 1 层，最多 6 块；
     * 层数 × mdl，整件工具最多 12 层。每层 +max(1.1 × 工具固有挖速倍率, 3% × 工具挖掘速度) 挖掘速度。
     * 同种金属的石头 / 深板岩矿算同种（按 forge:ores/xxx），本模组三种矿床各算一种。
     */
    public static class Succession extends TFModifier implements slimeknights.tconstruct.library.modifiers.hook.mining.BreakSpeedModifierHook
    {
        public static final int MAX_NEIGHBOURS = 6;
        public static final int MAX_LAYERS = 12;

        @Override
        protected void registerHooks(ModuleHookMap.Builder hookBuilder)
        {
            super.registerHooks(hookBuilder);
            hookBuilder.addHook(this, ModifierHooks.BREAK_SPEED);
        }

        @Override
        public void onBreakSpeed(IToolStackView tool, ModifierEntry modifier, PlayerEvent.BreakSpeed event, net.minecraft.core.Direction sideHit, boolean isEffective, float miningSpeedModifier)
        {
            if (!isEffective || event.getPosition().isEmpty())
            {
                return;
            }
            int layers = layers(event.getEntity().level(), event.getPosition().get(), event.getState(), modifier.getLevel());
            if (layers > 0)
            {
                event.setNewSpeed(event.getNewSpeed() + layers * perLayer(tool) * miningSpeedModifier);
            }
        }

        public static float perLayer(IToolStackView tool)
        {
            return Math.max(1.1f * tool.getMultiplier(ToolStats.MINING_SPEED), 0.03f * tool.getStats().get(ToolStats.MINING_SPEED));
        }

        public static int layers(Level level, BlockPos pos, BlockState state, int modifierLevel)
        {
            Object kind = resourceKind(state);
            if (kind == null)
            {
                return 0;
            }
            int same = 0;
            for (BlockPos neighbour : BlockPos.betweenClosed(pos.offset(-1, -1, -1), pos.offset(1, 1, 1)))
            {
                if (same >= MAX_NEIGHBOURS)
                {
                    break;
                }
                if (!neighbour.equals(pos) && kind.equals(resourceKind(level.getBlockState(neighbour))))
                {
                    same++;
                }
            }
            return Math.min(MAX_LAYERS, same * modifierLevel);
        }

        /** 成片资源的"种类"；不是资源时返回 null */
        @Nullable
        public static Object resourceKind(BlockState state)
        {
            if (state.is(TFOres.LEAD_ZINC_SANDSTONE_ORE.get()) || state.is(TFOres.LEAD_ZINC_RED_SANDSTONE_ORE.get()))
            {
                return "lead_zinc";
            }
            if (state.is(TFOres.TIN_HEAVY_SAND.get()) || state.is(TFOres.NICKEL_LATERITE.get()))
            {
                return state.getBlock();
            }
            if (!state.is(Tags.Blocks.ORES) && !state.is(BlockTags.LOGS))
            {
                return null;
            }
            for (TagKey<Block> tag : state.getTags().toList())
            {
                ResourceLocation id = tag.location();
                if (id.getNamespace().equals("forge") && id.getPath().startsWith("ores/"))
                {
                    return id;
                }
                if (id.getNamespace().equals("minecraft") && id.getPath().endsWith("_logs") && !id.getPath().equals("logs_that_burn"))
                {
                    return id;
                }
            }
            return state.getBlock();
        }

        @Override
        public void addTooltip(IToolStackView tool, ModifierEntry modifier, @Nullable Player player, List<Component> tooltip, TooltipKey key, TooltipFlag flag)
        {
            tooltip.add(modifier.getModifier().applyStyle(Component.translatable("modifier.tinkerfighter.succession.stat",
                    Math.min(MAX_LAYERS, MAX_NEIGHBOURS * modifier.getLevel()), String.format("%.2f", perLayer(tool)))));
        }
    }

    /**
     * 拓荒（探索铭文）：主手持工具时读取所在区块累计的玩家活动时间，活动系数从 0 分钟的 100% 线性降到 30 分钟的 0%；
     * 每级（最多计 2 级）+6% 移动速度、+6% 挖掘速度、3% 物理吸血，都乘活动系数。
     * 吸血按这件工具的近战或弹射物实际扣掉的生命值算；近战取命中时的系数，弹射物取发射时的系数。
     */
    public static class Pioneer extends InscriptionModifier implements ProjectileLaunchModifierHook
    {
        public static final UUID MOVEMENT_ID = UUID.fromString("8f2d4c7a-3b19-4e6d-a5c0-61b9d2e7f048");
        public static final String PROJECTILE_LIFESTEAL = "tinkerfighter.pioneer_lifesteal";
        public static final int MAX_LEVEL = 2;
        public static final int FULL_DECAY_TICKS = 30 * 60 * 20;

        @Override
        protected void registerHooks(ModuleHookMap.Builder hookBuilder)
        {
            super.registerHooks(hookBuilder);
            hookBuilder.addHook(this, ModifierHooks.PROJECTILE_LAUNCH);
        }

        public static int countedLevel(int level)
        {
            return Math.min(MAX_LEVEL, level);
        }

        public static float coefficient(int activityTicks)
        {
            return Math.max(0, 1 - activityTicks / (float) FULL_DECAY_TICKS);
        }

        /** 挖掘速度和移动速度的加成相同：用同步到客户端的移动速度修饰，两端一致 */
        @Override
        protected float miningBonus(IToolStackView tool, ModifierEntry modifier, PlayerEvent.BreakSpeed event)
        {
            return (float) modifierAmount(event.getEntity(), Attributes.MOVEMENT_SPEED, MOVEMENT_ID);
        }

        @Override
        public void onProjectileLaunch(IToolStackView tool, ModifierEntry modifier, LivingEntity shooter, Projectile projectile, @Nullable AbstractArrow arrow, ModDataNBT persistentData, boolean primary)
        {
            if (!shooter.level().isClientSide)
            {
                float coefficient = coefficient(com.diacletia.tinkerfighter.world.ChunkActivityData.activity(shooter));
                projectile.getPersistentData().putFloat(PROJECTILE_LIFESTEAL, 0.03f * countedLevel(modifier.getLevel()) * coefficient);
            }
        }

        @Override
        public void addTooltip(IToolStackView tool, ModifierEntry modifier, @Nullable Player player, List<Component> tooltip, TooltipKey key, TooltipFlag flag)
        {
            int level = countedLevel(modifier.getLevel());
            tooltip.add(modifier.getModifier().applyStyle(Component.translatable("modifier.tinkerfighter.pioneer.stat", 6 * level, 3 * level)));
        }
    }
}
