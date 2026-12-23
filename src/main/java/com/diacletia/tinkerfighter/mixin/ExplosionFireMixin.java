package com.diacletia.tinkerfighter.mixin;

import com.diacletia.tinkerfighter.content.modifier.FlamewakeFires;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import slimeknights.tconstruct.library.utils.CustomExplosion;

@Mixin(Explosion.class)
public abstract class ExplosionFireMixin
{
    // 匠魂沿用原版的爆炸落火逻辑。只记录实际点燃的空气格，保留范围内原有的火。
    @Redirect(method = "finalizeExplosion(Z)V", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/Level;setBlockAndUpdate(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)Z"),
            require = 1, allow = 1)
    private boolean tinkerfighter$trackExplosionFire(Level level, BlockPos pos, BlockState state)
    {
        boolean placed = level.setBlockAndUpdate(pos, state);
        if (placed && (Object)this instanceof CustomExplosion)
        {
            FlamewakeFires.trackCombatFire(level, pos);
        }
        return placed;
    }
}
