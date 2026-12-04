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
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.state.BlockState;

/** 淬火：热的物品放进装水的炼药锅，消耗一格水，变成淬火产物 */
public final class QuenchHandler
{
    private QuenchHandler() {}

    public static void registerCauldronInteraction()
    {
        CauldronInteraction.WATER.put(TFItems.HOT_ITEM.get(), QuenchHandler::cauldronQuench);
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
            consumeWater(state, level, pos);
            playEffects(level, pos);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    public static boolean isWaterCauldron(BlockState state)
    {
        return state.is(Blocks.WATER_CAULDRON) && state.getValue(LayeredCauldronBlock.LEVEL) > 0;
    }

    public static ItemStack quenchResult(ItemStack hot)
    {
        ItemStack result = HotItem.getResult(hot);
        result.setCount(result.getCount() * hot.getCount());
        return result;
    }

    public static void consumeWater(BlockState state, Level level, BlockPos pos)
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
