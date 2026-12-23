package com.diacletia.tinkerfighter.content.recipe;

import com.diacletia.tinkerfighter.registry.TFRecipeSerializers;
import java.util.List;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;
import slimeknights.mantle.data.loadable.common.IngredientLoadable;
import slimeknights.mantle.data.loadable.field.ContextKey;
import slimeknights.mantle.data.loadable.record.RecordLoadable;
import slimeknights.tconstruct.library.json.predicate.material.MaterialStatTypePredicate;
import slimeknights.tconstruct.library.materials.definition.MaterialVariantId;
import slimeknights.tconstruct.library.materials.stats.MaterialStatsId;
import slimeknights.tconstruct.library.recipe.RecipeResult;
import slimeknights.tconstruct.library.recipe.material.MaterialRecipe;
import slimeknights.tconstruct.library.recipe.material.MaterialRecipeCache;
import slimeknights.tconstruct.library.recipe.tinkerstation.IMutableTinkerStationContainer;
import slimeknights.tconstruct.library.recipe.tinkerstation.ITinkerStationContainer;
import slimeknights.tconstruct.library.recipe.tinkerstation.building.MaterialValueSwappingRecipe;
import slimeknights.tconstruct.library.tools.nbt.LazyToolStack;

public final class LaminarLiningRecipe extends MaterialValueSwappingRecipe
{
    public static final RecordLoadable<LaminarLiningRecipe> LOADER = RecordLoadable.create(
            ContextKey.ID.requiredField(),
            IngredientLoadable.DISALLOW_EMPTY.requiredField("tools", r -> r.tools),
            LaminarLiningRecipe::new);
    private static final MaterialStatTypePredicate LINING = new MaterialStatTypePredicate(new MaterialStatsId("tconstruct:cuirass"));

    private LaminarLiningRecipe(ResourceLocation id, Ingredient tools)
    {
        super(id, tools, 1, LINING, 2, new int[]{3}, List.of());
    }

    @Override
    public RecipeSerializer<?> getSerializer()
    {
        return TFRecipeSerializers.LAMINAR_LINING.get();
    }

    // 数量不足和混搭也进入校验，便于工匠砧显示具体原因。
    @Override
    public boolean matches(ITinkerStationContainer station, Level level)
    {
        if (!tools.test(station.getTinkerableStack())) return false;
        boolean found = false;
        for (int i = 0; i < station.getInputCount(); i++)
        {
            var stack = station.getInput(i);
            if (stack.isEmpty()) continue;
            var recipe = MaterialRecipeCache.findRecipe(stack);
            if (recipe == MaterialRecipe.EMPTY || recipe.getValue() != recipe.getNeeded()
                    || !LINING.matches(recipe.getMaterial().getVariant())) return false;
            found = true;
        }
        return found;
    }

    @Override
    public RecipeResult<LazyToolStack> getValidatedResult(ITinkerStationContainer station, RegistryAccess access)
    {
        MaterialVariantId material = null;
        int count = 0;
        for (int i = 0; i < station.getInputCount(); i++)
        {
            var stack = station.getInput(i);
            if (stack.isEmpty()) continue;
            var next = MaterialRecipeCache.findRecipe(stack).getMaterial().getVariant();
            if (material != null && !material.equals(next)) return RecipeResult.failure("recipe.tinkerfighter.laminar_pair");
            material = next;
            count += stack.getCount();
        }
        if (count < 2 || material == null) return RecipeResult.failure("recipe.tinkerfighter.laminar_pair");
        // 兼容旧版已经混搭的层板，选择不同的一侧作为换件起点。
        int index = station.getTinkerable().getMaterial(3).sameVariant(material) ? 4 : 3;
        return swapMaterial(station, material, index, 2);
    }

    @Override
    public void updateInputs(LazyToolStack result, IMutableTinkerStationContainer station, boolean isServer)
    {
        int left = 2;
        for (int i = 0; i < station.getInputCount() && left > 0; i++)
        {
            int used = Math.min(left, station.getInput(i).getCount());
            if (used > 0) station.shrinkInput(i, used);
            left -= used;
        }
    }
}
