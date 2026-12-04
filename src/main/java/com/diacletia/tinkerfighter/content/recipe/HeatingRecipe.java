package com.diacletia.tinkerfighter.content.recipe;

import com.diacletia.tinkerfighter.registry.TFItems;
import com.google.gson.JsonObject;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.BlastingRecipe;
import net.minecraft.world.item.crafting.CookingBookCategory;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.SmeltingRecipe;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;

/**
 * 加热配方。熔炉版继承 SmeltingRecipe、高炉版继承 BlastingRecipe，
 * 这样其他模组按原版类型查找熔炉配方（JEI、自动冶炼等）时不会出现类型转换错误。
 * 具体逻辑见 {@link HeatingLogic}。
 */
public final class HeatingRecipe
{
    private HeatingRecipe() {}

    /** 两种加热配方的共同接口，便于测试与判断 */
    public interface Heating
    {
        HeatingLogic logic();
    }

    @FunctionalInterface
    public interface Factory<T extends AbstractCookingRecipe & Heating>
    {
        T create(RecipeSerializer<?> serializer, ResourceLocation id, HeatingLogic logic, float experience, int cookingTime);
    }

    /** 熔炉加热 */
    public static class Smelting extends SmeltingRecipe implements Heating
    {
        private final HeatingLogic logic;
        private final RecipeSerializer<?> serializer;

        public Smelting(RecipeSerializer<?> serializer, ResourceLocation id, HeatingLogic logic, float experience, int cookingTime)
        {
            super(id, "", CookingBookCategory.MISC, logic.displayIngredient(), new ItemStack(TFItems.HOT_ITEM.get()), experience, cookingTime);
            this.logic = logic;
            this.serializer = serializer;
        }

        @Override
        public HeatingLogic logic()
        {
            return logic;
        }

        @Override
        public boolean matches(Container inv, Level level)
        {
            return logic.matches(inv);
        }

        @Override
        public ItemStack assemble(Container inv, RegistryAccess access)
        {
            return logic.assemble(inv);
        }

        @Override
        public boolean isSpecial()
        {
            return logic.isSpecial();
        }

        @Override
        public RecipeSerializer<?> getSerializer()
        {
            return serializer;
        }
    }

    /** 高炉加热 */
    public static class Blasting extends BlastingRecipe implements Heating
    {
        private final HeatingLogic logic;
        private final RecipeSerializer<?> serializer;

        public Blasting(RecipeSerializer<?> serializer, ResourceLocation id, HeatingLogic logic, float experience, int cookingTime)
        {
            super(id, "", CookingBookCategory.MISC, logic.displayIngredient(), new ItemStack(TFItems.HOT_ITEM.get()), experience, cookingTime);
            this.logic = logic;
            this.serializer = serializer;
        }

        @Override
        public HeatingLogic logic()
        {
            return logic;
        }

        @Override
        public boolean matches(Container inv, Level level)
        {
            return logic.matches(inv);
        }

        @Override
        public ItemStack assemble(Container inv, RegistryAccess access)
        {
            return logic.assemble(inv);
        }

        @Override
        public boolean isSpecial()
        {
            return logic.isSpecial();
        }

        @Override
        public RecipeSerializer<?> getSerializer()
        {
            return serializer;
        }
    }

    public static class Serializer<T extends AbstractCookingRecipe & Heating> implements RecipeSerializer<T>
    {
        private final Factory<T> factory;
        private final int defaultCookingTime;

        public Serializer(Factory<T> factory, int defaultCookingTime)
        {
            this.factory = factory;
            this.defaultCookingTime = defaultCookingTime;
        }

        @Override
        public T fromJson(ResourceLocation id, JsonObject json)
        {
            HeatingLogic logic = HeatingLogic.fromJson(json);
            float experience = GsonHelper.getAsFloat(json, "experience", 0.1f);
            int cookingTime = GsonHelper.getAsInt(json, "cookingtime", defaultCookingTime);
            return factory.create(this, id, logic, experience, cookingTime);
        }

        @Nullable
        @Override
        public T fromNetwork(ResourceLocation id, FriendlyByteBuf buffer)
        {
            HeatingLogic logic = HeatingLogic.fromNetwork(buffer);
            float experience = buffer.readFloat();
            int cookingTime = buffer.readVarInt();
            return factory.create(this, id, logic, experience, cookingTime);
        }

        @Override
        public void toNetwork(FriendlyByteBuf buffer, T recipe)
        {
            recipe.logic().toNetwork(buffer);
            buffer.writeFloat(recipe.getExperience());
            buffer.writeVarInt(recipe.getCookingTime());
        }
    }
}
