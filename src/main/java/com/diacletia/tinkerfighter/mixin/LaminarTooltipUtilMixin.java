package com.diacletia.tinkerfighter.mixin;

import com.diacletia.tinkerfighter.library.LaminarArmor;
import java.util.List;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;
import slimeknights.tconstruct.library.tools.helper.TooltipUtil;

@Mixin(value = TooltipUtil.class, remap = false)
public abstract class LaminarTooltipUtilMixin
{
    @Redirect(method = {"addModifierNames", "getArmorStats"}, require = 2, at = @At(value = "INVOKE",
            target = "Lslimeknights/tconstruct/library/tools/nbt/IToolStackView;getModifierList()Ljava/util/List;"))
    private static List<ModifierEntry> tinkerfighter$liningLast(IToolStackView tool)
    {
        return LaminarArmor.displayOrder(tool);
    }
}
