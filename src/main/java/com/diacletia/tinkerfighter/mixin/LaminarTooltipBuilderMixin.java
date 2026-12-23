package com.diacletia.tinkerfighter.mixin;

import com.diacletia.tinkerfighter.library.LaminarArmor;
import java.util.List;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;
import slimeknights.tconstruct.library.tools.helper.TooltipBuilder;

@Mixin(value = TooltipBuilder.class, remap = false)
public abstract class LaminarTooltipBuilderMixin
{
    // 仅按名称匹配时，Mixin 只会选取一个重载，导致客户端首次构建物品提示时注入失败。
    @Redirect(method = {
            "addModifierInfo(ZLnet/minecraft/core/RegistryAccess;)Lslimeknights/tconstruct/library/tools/helper/TooltipBuilder;",
            "addModifierInfo(Lslimeknights/tconstruct/library/modifiers/util/ModifierTooltip;Lnet/minecraft/core/RegistryAccess;)Lslimeknights/tconstruct/library/tools/helper/TooltipBuilder;"
    }, require = 2, at = @At(value = "INVOKE",
            target = "Lslimeknights/tconstruct/library/tools/nbt/IToolStackView;getModifierList()Ljava/util/List;"))
    private List<ModifierEntry> tinkerfighter$liningLast(IToolStackView tool)
    {
        return LaminarArmor.displayOrder(tool);
    }
}
