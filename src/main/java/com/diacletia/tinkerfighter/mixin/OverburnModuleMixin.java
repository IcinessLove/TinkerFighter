package com.diacletia.tinkerfighter.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import slimeknights.tconstruct.tools.modules.OverburnModule;

@Mixin(value = OverburnModule.class, remap = false)
public abstract class OverburnModuleMixin
{
    // 匠魂 3.12.1 把 5 << (6 - 等级) 存在局部变量 10。
    // 回复判定和燃料持续时间共用此间隔，保留每份燃料的回复次数。
    @ModifyVariable(method = "onInventoryTick", at = @At("STORE"), index = 10, require = 1, allow = 1)
    private int tinkerfighter$overburnInterval(int interval)
    {
        return switch (interval)
        {
            case 160 -> 80; // I
            case 80 -> 60;  // II
            default -> interval;
        };
    }

    // 只改变过燃交给覆层模块的基础回复量。黏液增效和容量上限由匠魂统一处理。
    @ModifyArg(method = "onInventoryTick", at = @At(value = "INVOKE",
            target = "Lslimeknights/tconstruct/library/modifiers/modules/capacity/OverslimeModule;addAmount(Lslimeknights/tconstruct/library/tools/nbt/IToolStackView;I)V"),
            index = 1, require = 1, allow = 1)
    private int tinkerfighter$overburnAmount(int amount)
    {
        return 5;
    }
}
