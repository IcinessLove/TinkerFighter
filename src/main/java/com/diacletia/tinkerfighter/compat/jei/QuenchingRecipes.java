package com.diacletia.tinkerfighter.compat.jei;

import com.diacletia.tinkerfighter.content.item.HotItem;
import com.diacletia.tinkerfighter.content.item.PrecursorPartItem;
import com.diacletia.tinkerfighter.content.recipe.HeatingLogic;
import com.diacletia.tinkerfighter.content.recipe.HeatingRecipe;
import com.diacletia.tinkerfighter.content.recipe.PrecursorCastingRecipe;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.SmeltingRecipe;
import net.minecraftforge.registries.ForgeRegistries;
import slimeknights.tconstruct.library.materials.definition.MaterialId;
import slimeknights.tconstruct.library.recipe.TinkerRecipeTypes;
import slimeknights.tconstruct.library.recipe.casting.ICastingRecipe;
import slimeknights.tconstruct.library.recipe.casting.IDisplayableCastingRecipe;
import slimeknights.tconstruct.library.tools.part.IMaterialItem;
import slimeknights.tconstruct.library.tools.part.IToolPart;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** 生成 JEI 淬火页的展示数据。不引用任何 JEI 类，没装 JEI 时也能安全加载（测试会直接调用） */
public final class QuenchingRecipes
{
    private QuenchingRecipes() {}

    /** 从熔炉加热配方生成淬火页的展示（高炉配方内容相同，不重复展示） */
    public static List<QuenchingRecipe> build(RecipeManager manager, RegistryAccess access)
    {
        List<QuenchingRecipe> result = new ArrayList<>();
        for (SmeltingRecipe recipe : manager.getAllRecipesFor(net.minecraft.world.item.crafting.RecipeType.SMELTING))
        {
            if (!(recipe instanceof HeatingRecipe.Heating heating))
            {
                continue;
            }
            HeatingLogic logic = heating.logic();
            Builder builder = new Builder();
            switch (logic.mode())
            {
                case ITEM ->
                {
                    for (ItemStack input : logic.input().getItems())
                    {
                        builder.add(input.copyWithCount(1), logic.output().copy());
                    }
                    builder.addTo(result, recipe.getId());
                }
                case MATERIAL ->
                {
                    MaterialId from = logic.inputMaterial();
                    MaterialId to = logic.outputMaterial();
                    if (from != null && to != null)
                    {
                        for (Item item : ForgeRegistries.ITEMS)
                        {
                            if (item instanceof IToolPart part && part.canUseMaterial(from) && part.canUseMaterial(to))
                            {
                                builder.add(part.withMaterial(from), part.withMaterial(to));
                            }
                        }
                    }
                    builder.addTo(result, recipe.getId());
                }
                case PRECURSOR ->
                {
                    if (logic.outputMaterial() != null)
                    {
                        // 钨钢用原生浇铸台配方，金属铸模和砂模会产出同一部件，每个部件只轮播一次。
                        Set<Item> parts = new HashSet<>();
                        for (ICastingRecipe casting : manager.getAllRecipesFor(TinkerRecipeTypes.CASTING_TABLE.get()))
                        {
                            ItemStack input = casting.getResultItem(access);
                            ItemStack output = logic.quenchResult(input);
                            if (output != null && output.getItem() instanceof IMaterialItem && parts.add(output.getItem()))
                            {
                                builder.add(input.copyWithCount(1), output);
                            }
                        }
                        builder.addTo(result, recipe.getId());
                        continue;
                    }
                    // 每条前体浇铸配方单独一页：待加热的覆土钢部件 / 高速钢前体部件
                    for (ICastingRecipe casting : manager.getAllRecipesFor(TinkerRecipeTypes.CASTING_TABLE.get()))
                    {
                        if (casting instanceof PrecursorCastingRecipe precursor)
                        {
                            Builder perMaterial = new Builder();
                            for (IDisplayableCastingRecipe display : precursor.getRecipes(access))
                            {
                                ItemStack part = display.getOutput();
                                perMaterial.add(part, PrecursorPartItem.getResult(part));
                            }
                            perMaterial.addTo(result, new ResourceLocation(recipe.getId().getNamespace(), recipe.getId().getPath() + "/" + precursor.getId().getPath()));
                        }
                    }
                }
            }
        }
        return result;
    }

    private static class Builder
    {
        private final List<ItemStack> inputs = new ArrayList<>();
        private final List<ItemStack> hots = new ArrayList<>();
        private final List<ItemStack> outputs = new ArrayList<>();

        void add(ItemStack input, ItemStack output)
        {
            inputs.add(input);
            hots.add(HotItem.create(input, output, 0));
            outputs.add(output);
        }

        void addTo(List<QuenchingRecipe> list, ResourceLocation id)
        {
            if (!inputs.isEmpty())
            {
                list.add(new QuenchingRecipe(id, List.copyOf(inputs), List.copyOf(hots), List.copyOf(outputs),
                        PrecursorPartItem.isTungstenSteel(inputs.get(0))));
            }
        }
    }
}
