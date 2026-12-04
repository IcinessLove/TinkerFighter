package com.diacletia.tinkerfighter.content.recipe;

import com.diacletia.tinkerfighter.content.modifier.CuredModifier;
import com.diacletia.tinkerfighter.registry.TFModifiers;
import com.diacletia.tinkerfighter.registry.TFRecipeSerializers;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;
import slimeknights.mantle.data.loadable.common.IngredientLoadable;
import slimeknights.mantle.data.loadable.field.ContextKey;
import slimeknights.mantle.data.loadable.record.RecordLoadable;
import slimeknights.tconstruct.common.TinkerTags;
import slimeknights.tconstruct.library.recipe.RecipeResult;
import slimeknights.tconstruct.library.recipe.tinkerstation.ITinkerStationContainer;
import slimeknights.tconstruct.library.recipe.tinkerstation.ITinkerStationRecipe;
import slimeknights.tconstruct.library.tools.nbt.LazyToolStack;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;

/**
 * 固化（工匠站 / 工匠砧）：含胶合木部件、还没固化的工具 + 1 个胶合木板 → 已固化的工具。
 * 消耗木板，不占升级槽和能力槽；已固化的工具不能再次固化。
 */
public class CuringRecipe implements ITinkerStationRecipe
{
    public static final RecordLoadable<CuringRecipe> LOADER = RecordLoadable.create(
            ContextKey.ID.requiredField(),
            IngredientLoadable.DISALLOW_EMPTY.requiredField("input", r -> r.input),
            CuringRecipe::new);

    private final ResourceLocation id;
    private final Ingredient input;

    public CuringRecipe(ResourceLocation id, Ingredient input)
    {
        this.id = id;
        this.input = input;
    }

    @Override
    public boolean matches(ITinkerStationContainer inv, Level level)
    {
        ItemStack tool = inv.getTinkerableStack();
        if (!tool.is(TinkerTags.Items.MODIFIABLE))
        {
            return false;
        }
        ToolStack stack = ToolStack.from(tool);
        if (stack.getModifierLevel(TFModifiers.MONOLITHIC.getId()) <= 0)
        {
            return false;
        }
        // 只放一格胶合木板，其他格子空着
        boolean found = false;
        for (int i = 0; i < inv.getInputCount(); i++)
        {
            ItemStack stackInput = inv.getInput(i);
            if (stackInput.isEmpty())
            {
                continue;
            }
            if (found || !input.test(stackInput))
            {
                return false;
            }
            found = true;
        }
        return found;
    }

    @Override
    public RecipeResult<LazyToolStack> getValidatedResult(ITinkerStationContainer inv, RegistryAccess access)
    {
        ToolStack tool = inv.getTinkerable().copy();
        if (tool.getModifierLevel(TFModifiers.CURED.getId()) > 0)
        {
            return RecipeResult.failure(Component.translatable("modifier.tinkerfighter.cured.already"));
        }
        CuredModifier.cure(tool, TFModifiers.CURED.get());
        Component error = tool.tryValidate();
        if (error != null)
        {
            return RecipeResult.failure(error);
        }
        return ITinkerStationRecipe.success(tool, inv);
    }

    @Override
    public ResourceLocation getId()
    {
        return id;
    }

    @Override
    public RecipeSerializer<?> getSerializer()
    {
        return TFRecipeSerializers.CURING.get();
    }
}
