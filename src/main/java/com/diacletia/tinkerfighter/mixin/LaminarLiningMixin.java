package com.diacletia.tinkerfighter.mixin;

import com.diacletia.tinkerfighter.library.LaminarArmor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import slimeknights.tconstruct.library.materials.definition.MaterialVariant;
import slimeknights.tconstruct.library.materials.definition.MaterialVariantId;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;

@Mixin(value = ToolStack.class, remap = false)
public abstract class LaminarLiningMixin
{
    // 工匠砧按材料 ID 换件，浇铸台按材料对象换件。两条路径都在校验和重建属性前一次替换两处。
    @Inject(method = "replaceMaterial(ILslimeknights/tconstruct/library/materials/definition/MaterialVariantId;)V",
            at = @At("HEAD"), cancellable = true, require = 1)
    private void tinkerfighter$replacePairById(int index, MaterialVariantId id, CallbackInfo ci)
    {
        if (index == 3 || index == 4) tinkerfighter$replacePair(index, MaterialVariant.of(id), ci);
    }

    @Inject(method = "replaceMaterial(ILslimeknights/tconstruct/library/materials/definition/MaterialVariant;)V",
            at = @At("HEAD"), cancellable = true, require = 1)
    private void tinkerfighter$replacePair(int index, MaterialVariant material, CallbackInfo ci)
    {
        if (index != 3 && index != 4) return;
        var tool = (ToolStack)(Object)this;
        if (LaminarArmor.matches(tool.getDefinition().getId()) && tool.getMaterials().size() == 5)
        {
            tool.setMaterials(tool.getMaterials().replaceMaterial(3, material).replaceMaterial(4, material));
            ci.cancel();
        }
    }
}
