package com.diacletia.tinkerfighter.data.recipe;

import com.google.gson.JsonObject;
import net.minecraft.data.recipes.FinishedRecipe;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.RecipeSerializer;

import javax.annotation.Nullable;
import java.util.function.Consumer;

/** 直接写 JSON 的配方输出，用于本模组的自定义配方类型 */
public record JsonRecipe(ResourceLocation id, RecipeSerializer<?> serializer, Consumer<JsonObject> writer) implements FinishedRecipe
{
    @Override
    public void serializeRecipeData(JsonObject json)
    {
        writer.accept(json);
    }

    @Override
    public ResourceLocation getId()
    {
        return id;
    }

    @Override
    public RecipeSerializer<?> getType()
    {
        return serializer;
    }

    @Nullable
    @Override
    public JsonObject serializeAdvancement()
    {
        return null;
    }

    @Nullable
    @Override
    public ResourceLocation getAdvancementId()
    {
        return null;
    }
}
