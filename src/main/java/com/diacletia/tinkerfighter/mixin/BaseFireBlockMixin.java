package com.diacletia.tinkerfighter.mixin;

import com.diacletia.tinkerfighter.content.modifier.FlamewakeFires;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BaseFireBlock.class)
public abstract class BaseFireBlockMixin
{
    // 重放时先撤销该位置以前的记录。匠魂火焰在放置成功后再登记本次计时。
    @Inject(method = "onPlace(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Z)V",
            at = @At("HEAD"), require = 1)
    private void tinkerfighter$forgetPreviousFire(BlockState state, Level level, BlockPos pos, BlockState oldState,
                                                   boolean moving, CallbackInfo ci)
    {
        if (level instanceof ServerLevel server && !oldState.is(state.getBlock()))
        {
            FlamewakeFires.get(server).forget(pos);
        }
    }
}
