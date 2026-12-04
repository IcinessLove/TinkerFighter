package com.diacletia.tinkerfighter.content.recipe;

import com.diacletia.tinkerfighter.content.item.PrecursorPartItem;
import com.diacletia.tinkerfighter.registry.TFItems;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;
import slimeknights.mantle.data.loadable.field.ContextKey;
import slimeknights.mantle.data.loadable.primitive.IntLoadable;
import slimeknights.mantle.data.loadable.record.RecordLoadable;
import slimeknights.mantle.recipe.helper.LoadableRecipeSerializer;
import slimeknights.mantle.recipe.helper.TypeAwareRecipeSerializer;
import slimeknights.mantle.recipe.ingredient.FluidIngredient;
import slimeknights.tconstruct.library.materials.definition.MaterialVariantId;
import slimeknights.tconstruct.library.recipe.casting.AbstractCastingRecipe;
import slimeknights.tconstruct.library.recipe.casting.ICastingContainer;
import slimeknights.tconstruct.library.recipe.casting.ICastingRecipe;
import slimeknights.tconstruct.library.recipe.casting.material.MaterialCastingLookup;
import slimeknights.tconstruct.library.tools.part.IToolPart;
import slimeknights.tconstruct.library.tools.part.IMaterialItem;
import slimeknights.tconstruct.library.recipe.casting.DisplayCastingRecipe;
import slimeknights.tconstruct.library.recipe.casting.IDisplayableCastingRecipe;
import slimeknights.mantle.recipe.IMultiRecipe;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import net.minecraftforge.fluids.FluidStack;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

/**
 * 前体浇铸（浇铸台）：把 input 材料的部件放在铸模位，浇入流体，得到不可组装的前体部件。
 * 例：铁部件 + 熔融黏土 → 待加热的覆土钢部件；高碳钢部件 + 灵浆 → 高速钢前体部件。
 * 用量 = amount_per_unit × 部件造价。
 */
public class PrecursorCastingRecipe extends AbstractCastingRecipe implements IMultiRecipe<IDisplayableCastingRecipe>
{
    public static final RecordLoadable<PrecursorCastingRecipe> LOADER = RecordLoadable.create(
            LoadableRecipeSerializer.TYPED_SERIALIZER.requiredField(), ContextKey.ID.requiredField(), LoadableRecipeSerializer.RECIPE_GROUP,
            FluidIngredient.LOADABLE.requiredField("fluid", r -> r.fluid),
            IntLoadable.FROM_ONE.requiredField("amount_per_unit", r -> r.amountPerUnit),
            IntLoadable.FROM_ZERO.requiredField("temperature", r -> r.temperature),
            MaterialVariantId.LOADABLE.requiredField("input", r -> r.input),
            MaterialVariantId.LOADABLE.requiredField("output", r -> r.output),
            MaterialVariantId.LOADABLE.requiredField("display", r -> r.display),
            PrecursorCastingRecipe::new);

    private final TypeAwareRecipeSerializer<?> serializer;
    private final FluidIngredient fluid;
    private final int amountPerUnit;
    private final int temperature;
    private final MaterialVariantId input;
    private final MaterialVariantId output;
    private final MaterialVariantId display;
    /** JEI 展示用：每种可用的部件一条，懒加载 */
    @Nullable
    private List<IDisplayableCastingRecipe> displayRecipes;

    public PrecursorCastingRecipe(TypeAwareRecipeSerializer<?> serializer, ResourceLocation id, String group, FluidIngredient fluid, int amountPerUnit,
                                  int temperature, MaterialVariantId input, MaterialVariantId output, MaterialVariantId display)
    {
        // 部件放在铸模位并被消耗，产物出现在输出位
        super(serializer.getType(), id, group, Ingredient.EMPTY, true, false);
        this.serializer = serializer;
        this.fluid = fluid;
        this.amountPerUnit = amountPerUnit;
        this.temperature = temperature;
        this.input = input;
        this.output = output;
        this.display = display;
    }

    @Override
    public boolean matches(ICastingContainer inv, Level level)
    {
        ItemStack stack = inv.getStack();
        if (!(stack.getItem() instanceof IToolPart part) || MaterialCastingLookup.getItemCost(part) <= 0 || !fluid.test(inv.getFluid()))
        {
            return false;
        }
        return part.getMaterial(stack).getId().equals(input.getId()) && part.canUseMaterial(output.getId());
    }

    @Override
    public ItemStack assemble(ICastingContainer inv, RegistryAccess access)
    {
        IToolPart part = (IToolPart) inv.getStack().getItem();
        return PrecursorPartItem.create(part.withMaterial(output), display);
    }

    @Override
    public ItemStack getResultItem(RegistryAccess access)
    {
        return new ItemStack(TFItems.PRECURSOR_PART.get());
    }

    @Override
    public int getFluidAmount(ICastingContainer inv)
    {
        if (inv.getStack().getItem() instanceof IToolPart part)
        {
            return amountPerUnit * MaterialCastingLookup.getItemCost(part);
        }
        return 0;
    }

    @Override
    public int getCoolingTime(ICastingContainer inv)
    {
        return ICastingRecipe.calcCoolingTime(temperature, getFluidAmount(inv));
    }

    /**
     * 匠魂的 JEI 插件会把实现了 IMultiRecipe 的浇铸配方展开，显示在浇铸台页里：
     * 原材料部件（作为被消耗的铸模）+ 流体 → 前体部件。
     */
    @Override
    public List<IDisplayableCastingRecipe> getRecipes(RegistryAccess access)
    {
        if (displayRecipes == null)
        {
            List<IDisplayableCastingRecipe> recipes = new ArrayList<>();
            for (Object2IntMap.Entry<IMaterialItem> entry : MaterialCastingLookup.getAllItemCosts())
            {
                if (entry.getKey() instanceof IToolPart part && part.canUseMaterial(input.getId()) && part.canUseMaterial(output.getId()))
                {
                    int amount = amountPerUnit * entry.getIntValue();
                    List<FluidStack> fluids = fluid.getFluids().stream().map(stack -> new FluidStack(stack, amount)).toList();
                    ItemStack precursor = PrecursorPartItem.create(part.withMaterial(output), display);
                    recipes.add(new DisplayCastingRecipe(getId(), getType(), List.of(part.withMaterial(input)), fluids, precursor,
                            ICastingRecipe.calcCoolingTime(temperature, amount), true));
                }
            }
            displayRecipes = List.copyOf(recipes);
        }
        return displayRecipes;
    }

    @Override
    public RecipeSerializer<?> getSerializer()
    {
        return serializer;
    }
}
