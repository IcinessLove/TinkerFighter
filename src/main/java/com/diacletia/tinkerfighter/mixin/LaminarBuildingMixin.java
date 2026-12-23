package com.diacletia.tinkerfighter.mixin;

import com.diacletia.tinkerfighter.library.LaminarArmor;
import net.minecraft.core.RegistryAccess;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import slimeknights.tconstruct.library.recipe.RecipeResult;
import slimeknights.tconstruct.library.tools.nbt.LazyToolStack;
import slimeknights.tconstruct.library.recipe.material.MaterialRecipeCache;
import slimeknights.tconstruct.library.recipe.tinkerstation.ITinkerStationContainer;
import slimeknights.tconstruct.library.recipe.tinkerstation.building.ToolBuildingRecipe;
import slimeknights.tconstruct.library.tools.definition.ToolDefinition;
import slimeknights.tconstruct.library.tools.nbt.MaterialNBT;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;

@Mixin(value = ToolBuildingRecipe.class, remap = false)
public abstract class LaminarBuildingMixin
{
    // 只放入一张衬里时也匹配到本配方，让工匠砧走下方的报错分支。
    @Inject(method = "matches(Lslimeknights/tconstruct/library/recipe/tinkerstation/ITinkerStationContainer;Lnet/minecraft/world/level/Level;)Z",
            at = @At("HEAD"), cancellable = true, require = 1)
    private void tinkerfighter$missingLining(ITinkerStationContainer station, Level level, CallbackInfoReturnable<Boolean> result)
    {
        var recipe = (ToolBuildingRecipe)(Object)this;
        if (!LaminarArmor.matches(recipe.getOutput().getToolDefinition().getId())
                || station.getInputCount() != 5 || !station.getTinkerableStack().isEmpty()) return;
        if (station.getInput(3).isEmpty() == station.getInput(4).isEmpty()) return;
        var parts = recipe.getToolParts();
        if (parts.size() != 3) return;
        for (int i = 0; i < 3; i++)
        {
            if (!station.getInput(i).is(parts.get(i).asItem())) return;
        }
        result.setReturnValue(true);
    }

    @Inject(method = "getValidatedResult", at = @At("HEAD"), cancellable = true, require = 1)
    private void tinkerfighter$checkLining(ITinkerStationContainer station, RegistryAccess access,
                                            CallbackInfoReturnable<RecipeResult<LazyToolStack>> result)
    {
        var recipe = (ToolBuildingRecipe)(Object)this;
        if (!LaminarArmor.matches(recipe.getOutput().getToolDefinition().getId())) return;
        var first = MaterialRecipeCache.findRecipe(station.getInput(3));
        var second = MaterialRecipeCache.findRecipe(station.getInput(4));
        if (station.getInput(3).isEmpty() || station.getInput(4).isEmpty()
                || !first.getMaterial().sameVariant(second.getMaterial().getVariant()))
            result.setReturnValue(RecipeResult.failure("recipe.tinkerfighter.laminar_pair"));
    }

    // 匠魂的 extra_materials 只能填固定值。两处衬里按各自实际输入生成，保留羊毛颜色等材料变体。
    @Redirect(method = "getValidatedResult", require = 1, at = @At(value = "INVOKE",
            target = "Lslimeknights/tconstruct/library/tools/nbt/ToolStack;createTool(Lnet/minecraft/world/item/Item;Lslimeknights/tconstruct/library/tools/definition/ToolDefinition;Lslimeknights/tconstruct/library/tools/nbt/MaterialNBT;)Lslimeknights/tconstruct/library/tools/nbt/ToolStack;"))
    private ToolStack tinkerfighter$buildLining(Item item, ToolDefinition definition, MaterialNBT parts,
                                               ITinkerStationContainer station, RegistryAccess access)
    {
        if (LaminarArmor.matches(definition.getId()) && parts.size() == 5)
        {
            for (int index = 3; index <= 4; index++)
            {
                var material = MaterialRecipeCache.findRecipe(station.getInput(index)).getMaterial();
                parts = parts.replaceMaterial(index, material);
            }
        }
        return ToolStack.createTool(item, definition, parts);
    }
}
