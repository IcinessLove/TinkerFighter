package com.diacletia.tinkerfighter.mixin;

import com.diacletia.tinkerfighter.content.modifier.FlamewakeFires;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import slimeknights.tconstruct.library.modifiers.fluid.block.PlaceBlockFluidEffect;

@Mixin(value = PlaceBlockFluidEffect.class, remap = false)
public abstract class FluidFireMixin
{
    // 只拦截实际放置。流体可以重置旧火的 AGE，放置返回成功也不一定是新火。
    @Redirect(method = "placeNonBlockItem", at = @At(value = "INVOKE", remap = true,
            target = "Lnet/minecraft/world/level/Level;setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)Z"),
            require = 1, allow = 1)
    private boolean tinkerfighter$trackFluidFire(Level level, BlockPos pos, BlockState state, int flags)
    {
        boolean newFire = state.getBlock() instanceof BaseFireBlock
                && !(level.getBlockState(pos).getBlock() instanceof BaseFireBlock);
        boolean placed = level.setBlock(pos, state, flags);
        if (placed && newFire) FlamewakeFires.trackCombatFire(level, pos);
        return placed;
    }
}
