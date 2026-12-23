package com.diacletia.tinkerfighter.mixin;

import com.diacletia.tinkerfighter.content.modifier.HydrophobicModifier;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.EntityCollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LiquidBlock.class)
public abstract class LiquidBlockMixin
{
    @Inject(method = "getCollisionShape(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/phys/shapes/CollisionContext;)Lnet/minecraft/world/phys/shapes/VoxelShape;", at = @At("HEAD"), cancellable = true, require = 1)
    private void tinkerfighter$walkOnWater(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context,
                                              CallbackInfoReturnable<VoxelShape> result)
    {
        if (state.is(Blocks.WATER) && context instanceof EntityCollisionContext entity
                && !world.getBlockState(pos.above()).is(Blocks.WATER) && HydrophobicModifier.canWalk(entity.getEntity()))
        {
            VoxelShape surface = Block.box(0, 0, 0, 16, 16 * state.getFluidState().getOwnHeight(), 16);
            if (context.isAbove(surface, pos, false)) result.setReturnValue(surface);
        }
    }
}
