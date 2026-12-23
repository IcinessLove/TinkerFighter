package com.diacletia.tinkerfighter.mixin;

import com.diacletia.tinkerfighter.content.modifier.LooseKnotModifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import slimeknights.tconstruct.tables.block.entity.table.TinkerStationBlockEntity;

@Mixin(value = TinkerStationBlockEntity.class, remap = false)
public abstract class TinkerStationBlockEntityMixin
{
    // 预览和实际取出使用同一份结果，避免快速移动时先把已修复的工具放入背包。
    @Inject(method = "calcResult", at = @At("RETURN"), require = 1)
    private void tinkerfighter$preserveDamage(Player player, CallbackInfoReturnable<ItemStack> result)
    {
        LooseKnotModifier.preserveDamage((TinkerStationBlockEntity)(Object)this, result.getReturnValue());
    }
}
