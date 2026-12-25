package com.diacletia.tinkerfighter.mixin;

import com.diacletia.tinkerfighter.registry.TFModifiers;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import slimeknights.tconstruct.library.modifiers.modules.capacity.OverslimeModule;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;

/** 只在组装新工具时填充。加载存档、替换部件、维修和强化都只重算已有工具。 */
@Mixin(value = ToolStack.class, remap = false)
public abstract class InitialOverslimeMixin
{
    @Inject(method = "createTool", at = @At("RETURN"))
    private static void tinkerfighter$initialOverslime(CallbackInfoReturnable<ToolStack> result)
    {
        var tool = result.getReturnValue();
        if (tool.getModifierLevel(TFModifiers.SLIME_ARMY.getId()) <= 0) return;
        var slime = OverslimeModule.INSTANCE;
        int initial = Math.min(50, OverslimeModule.getCapacity(tool));
        if (initial > slime.getAmount(tool))
            slime.setAmountRaw(tool.getPersistentData(), initial);
    }
}
