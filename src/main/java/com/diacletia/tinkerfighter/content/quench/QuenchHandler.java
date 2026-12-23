package com.diacletia.tinkerfighter.content.quench;

import com.diacletia.tinkerfighter.content.item.HotItem;
import com.diacletia.tinkerfighter.registry.TFItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.cauldron.CauldronInteraction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;

/** 淬火：热的物品放进装水或细雪的炼药锅（右键或丢进去），消耗一格水 / 一级细雪，变成淬火产物 */
public final class QuenchHandler
{
    private QuenchHandler() {}

    public static void registerCauldronInteraction()
    {
        CauldronInteraction.WATER.put(TFItems.HOT_ITEM.get(), QuenchHandler::cauldronQuench);
        CauldronInteraction.POWDER_SNOW.put(TFItems.HOT_ITEM.get(), QuenchHandler::cauldronQuench);
        // 细雪瓶：桶只能装满 3 级的细雪炼药锅，1 ~ 2 级的只能用瓶子一级一级装走
        CauldronInteraction.POWDER_SNOW.put(Items.GLASS_BOTTLE, QuenchHandler::fillSnowBottle);
        CauldronInteraction.POWDER_SNOW.put(TFItems.POWDER_SNOW_BOTTLE.get(), QuenchHandler::pourSnowBottle);
        CauldronInteraction.EMPTY.put(TFItems.POWDER_SNOW_BOTTLE.get(), QuenchHandler::pourSnowBottle);
    }

    /** 空玻璃瓶右键细雪炼药锅：装走一级细雪，1 级时装完变回空炼药锅 */
    public static InteractionResult fillSnowBottle(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, ItemStack stack)
    {
        if (!level.isClientSide)
        {
            Item used = stack.getItem();
            player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player, new ItemStack(TFItems.POWDER_SNOW_BOTTLE.get())));
            player.awardStat(Stats.USE_CAULDRON);
            player.awardStat(Stats.ITEM_USED.get(used));
            LayeredCauldronBlock.lowerFillLevel(state, level, pos);
            level.playSound(null, pos, SoundEvents.BUCKET_FILL_POWDER_SNOW, SoundSource.BLOCKS, 1.0f, 1.0f);
            level.gameEvent(null, GameEvent.FLUID_PICKUP, pos);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** 细雪瓶倒回炼药锅：空锅变 1 级细雪，细雪锅加一级（满 3 级不能倒），还回空玻璃瓶 */
    public static InteractionResult pourSnowBottle(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, ItemStack stack)
    {
        BlockState filled;
        if (state.is(Blocks.POWDER_SNOW_CAULDRON))
        {
            if (state.getValue(LayeredCauldronBlock.LEVEL) >= LayeredCauldronBlock.MAX_FILL_LEVEL)
            {
                return InteractionResult.PASS;
            }
            filled = state.cycle(LayeredCauldronBlock.LEVEL);
        }
        else
        {
            filled = Blocks.POWDER_SNOW_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, LayeredCauldronBlock.MIN_FILL_LEVEL);
        }
        if (!level.isClientSide)
        {
            Item used = stack.getItem();
            player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player, new ItemStack(Items.GLASS_BOTTLE)));
            player.awardStat(Stats.USE_CAULDRON);
            player.awardStat(Stats.ITEM_USED.get(used));
            level.setBlockAndUpdate(pos, filled);
            level.playSound(null, pos, SoundEvents.BUCKET_EMPTY_POWDER_SNOW, SoundSource.BLOCKS, 1.0f, 1.0f);
            level.gameEvent(null, GameEvent.FLUID_PLACE, pos);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    private static InteractionResult cauldronQuench(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, ItemStack stack)
    {
        if (HotItem.isCooled(stack, level) || HotItem.getResult(stack).isEmpty())
        {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide)
        {
            player.setItemInHand(hand, quenchResult(stack));
            player.awardStat(Stats.USE_CAULDRON);
            consumeLevel(state, level, pos);
            playEffects(level, pos);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** 能淬火的炼药锅：装水或细雪（两种都是分层炼药锅，1 ~ 3 级） */
    public static boolean isQuenchCauldron(BlockState state)
    {
        return (state.is(Blocks.WATER_CAULDRON) || state.is(Blocks.POWDER_SNOW_CAULDRON)) && state.getValue(LayeredCauldronBlock.LEVEL) > 0;
    }

    public static ItemStack quenchResult(ItemStack hot)
    {
        ItemStack result = HotItem.getResult(hot);
        result.setCount(result.getCount() * hot.getCount());
        return result;
    }

    /** 消耗一格水 / 一级细雪，用完变回空炼药锅 */
    public static void consumeLevel(BlockState state, Level level, BlockPos pos)
    {
        LayeredCauldronBlock.lowerFillLevel(state, level, pos);
    }

    public static void playEffects(Level level, BlockPos pos)
    {
        level.playSound(null, pos, SoundEvents.LAVA_EXTINGUISH, SoundSource.BLOCKS, 1.0f, 1.0f);
        if (level instanceof ServerLevel server)
        {
            server.sendParticles(ParticleTypes.CLOUD, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 12, 0.25, 0.15, 0.25, 0.02);
            server.sendParticles(ParticleTypes.LARGE_SMOKE, pos.getX() + 0.5, pos.getY() + 0.9, pos.getZ() + 0.5, 4, 0.2, 0.1, 0.2, 0.01);
        }
    }
}
