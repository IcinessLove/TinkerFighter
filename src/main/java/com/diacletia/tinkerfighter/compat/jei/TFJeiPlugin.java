package com.diacletia.tinkerfighter.compat.jei;

import com.diacletia.tinkerfighter.TinkerFighter;
import com.diacletia.tinkerfighter.content.item.HotItem;
import com.diacletia.tinkerfighter.content.item.PrecursorPartItem;
import com.diacletia.tinkerfighter.content.recipe.HeatingLogic;
import com.diacletia.tinkerfighter.content.recipe.HeatingRecipe;
import com.diacletia.tinkerfighter.content.recipe.PrecursorCastingRecipe;
import com.diacletia.tinkerfighter.registry.TFItems;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.ingredients.subtypes.IIngredientSubtypeInterpreter;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.registration.ISubtypeRegistration;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.BlastingRecipe;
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
import java.util.List;

/**
 * JEI 兼容（JEI 是可选依赖，这个类只会被 JEI 加载）：
 * <ul>
 *   <li>"淬火"页：原物品 → 熔炉 → 热的物品 → 水炼药锅 → 产物；</li>
 *   <li>前体浇铸（铁部件 + 熔融黏土等）由 {@link PrecursorCastingRecipe} 展开后出现在匠魂自己的浇铸台页；</li>
 *   <li>加热配方从原版熔炉 / 高炉页隐藏，通用的"热的物品""前体部件"从物品列表隐藏。</li>
 * </ul>
 */
@JeiPlugin
public class TFJeiPlugin implements IModPlugin
{
    public static final RecipeType<QuenchingRecipe> QUENCHING = RecipeType.create(TinkerFighter.MOD_ID, "quenching", QuenchingRecipe.class);

    @Override
    public ResourceLocation getPluginUid()
    {
        return TinkerFighter.getResource("jei");
    }

    /** 让 JEI 按内部记录的部件区分不同的前体 / 热的物品，点击它们才能找到对应配方 */
    @Override
    public void registerItemSubtypes(ISubtypeRegistration registration)
    {
        registration.registerSubtypeInterpreter(TFItems.PRECURSOR_PART.get(), (stack, context) -> describe(PrecursorPartItem.getResult(stack)));
        registration.registerSubtypeInterpreter(TFItems.HOT_ITEM.get(), (stack, context) -> describe(HotItem.getOriginal(stack)));
    }

    private static String describe(ItemStack inner)
    {
        if (inner.isEmpty())
        {
            return IIngredientSubtypeInterpreter.NONE;
        }
        String item = String.valueOf(ForgeRegistries.ITEMS.getKey(inner.getItem()));
        return inner.getItem() instanceof IMaterialItem ? item + "/" + IMaterialItem.getMaterialFromStack(inner) : item;
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration)
    {
        registration.addRecipeCategories(new QuenchingCategory(registration.getJeiHelpers().getGuiHelper()));
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration)
    {
        registration.addRecipeCatalysts(QUENCHING, Items.FURNACE, Items.BLAST_FURNACE, Items.CAULDRON);
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration)
    {
        ClientLevel level = Minecraft.getInstance().level;
        if (level != null)
        {
            registration.addRecipes(QUENCHING, QuenchingRecipes.build(level.getRecipeManager(), level.registryAccess()));
        }
    }

    @Override
    public void onRuntimeAvailable(IJeiRuntime runtime)
    {
        ClientLevel level = Minecraft.getInstance().level;
        if (level != null)
        {
            RecipeManager manager = level.getRecipeManager();
            List<SmeltingRecipe> smelting = manager.getAllRecipesFor(net.minecraft.world.item.crafting.RecipeType.SMELTING).stream()
                    .filter(recipe -> recipe instanceof HeatingRecipe.Heating).toList();
            List<BlastingRecipe> blasting = manager.getAllRecipesFor(net.minecraft.world.item.crafting.RecipeType.BLASTING).stream()
                    .filter(recipe -> recipe instanceof HeatingRecipe.Heating).toList();
            runtime.getRecipeManager().hideRecipes(RecipeTypes.SMELTING, smelting);
            runtime.getRecipeManager().hideRecipes(RecipeTypes.BLASTING, blasting);
        }
        runtime.getIngredientManager().removeIngredientsAtRuntime(VanillaTypes.ITEM_STACK,
                List.of(new ItemStack(TFItems.HOT_ITEM.get()), new ItemStack(TFItems.PRECURSOR_PART.get())));
    }
}
