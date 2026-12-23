package com.diacletia.tinkerfighter.mixin;

import com.diacletia.tinkerfighter.library.LaminarArmor;
import java.util.List;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;
import slimeknights.tconstruct.tables.client.inventory.ToolTableScreen;

@Mixin(value = ToolTableScreen.class, remap = false)
public abstract class LaminarToolTableScreenMixin
{
    @Redirect(method = {"updateModifierPanel"}, require = 2, at = @At(value = "INVOKE",
            target = "Lslimeknights/tconstruct/library/tools/nbt/ToolStack;getModifierList()Ljava/util/List;"))
    private List<ModifierEntry> tinkerfighter$liningLast(ToolStack tool)
    {
        return LaminarArmor.displayOrder(tool);
    }
}
