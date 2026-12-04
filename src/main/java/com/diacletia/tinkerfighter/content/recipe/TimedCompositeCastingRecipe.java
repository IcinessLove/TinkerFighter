package com.diacletia.tinkerfighter.content.recipe;

import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import net.minecraftforge.fluids.FluidStack;
import slimeknights.mantle.data.loadable.field.ContextKey;
import slimeknights.mantle.data.loadable.primitive.IntLoadable;
import slimeknights.mantle.data.loadable.record.RecordLoadable;
import slimeknights.mantle.recipe.IMultiRecipe;
import slimeknights.mantle.recipe.helper.LoadableRecipeSerializer;
import slimeknights.mantle.recipe.helper.TypeAwareRecipeSerializer;
import slimeknights.mantle.recipe.ingredient.FluidIngredient;
import slimeknights.tconstruct.library.materials.definition.MaterialVariantId;
import slimeknights.tconstruct.library.recipe.casting.AbstractCastingRecipe;
import slimeknights.tconstruct.library.recipe.casting.DisplayCastingRecipe;
import slimeknights.tconstruct.library.recipe.casting.ICastingContainer;
import slimeknights.tconstruct.library.recipe.casting.IDisplayableCastingRecipe;
import slimeknights.tconstruct.library.recipe.casting.material.MaterialCastingLookup;
import slimeknights.tconstruct.library.tools.part.IMaterialItem;
import slimeknights.tconstruct.library.tools.part.IToolPart;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

/**
 * 固定冷却时间的复合浇铸（浇铸台）：input 材料的部件放在铸模位，浇入 amount_per_unit × 部件造价 的流体，
 * cooling_time 刻后变成 output 材料的同一种部件（output 材料没有这种部件属性时不匹配）。
 * 匠魂自己的复合浇铸按流体温度算冷却时间，设计稿要求胶合木 60 秒、浸脂木 600 秒，所以单独写。
 */
public class TimedCompositeCastingRecipe extends AbstractCastingRecipe implements IMultiRecipe<IDisplayableCastingRecipe>
{
    public static final RecordLoadable<TimedCompositeCastingRecipe> LOADER = RecordLoadable.create(
            LoadableRecipeSerializer.TYPED_SERIALIZER.requiredField(), ContextKey.ID.requiredField(), LoadableRecipeSerializer.RECIPE_GROUP,
            FluidIngredient.LOADABLE.requiredField("fluid", r -> r.fluid),
            IntLoadable.FROM_ONE.requiredField("amount_per_unit", r -> r.amountPerUnit),
            IntLoadable.FROM_ONE.requiredField("cooling_time", r -> r.coolingTime),
            MaterialVariantId.LOADABLE.requiredField("input", r -> r.input),
            MaterialVariantId.LOADABLE.requiredField("output", r -> r.output),
            TimedCompositeCastingRecipe::new);

    private final TypeAwareRecipeSerializer<?> serializer;
    private final FluidIngredient fluid;
    private final int amountPerUnit;
    private final int coolingTime;
    private final MaterialVariantId input;
    private final MaterialVariantId output;
    @Nullable
    private List<IDisplayableCastingRecipe> displayRecipes;

    public TimedCompositeCastingRecipe(TypeAwareRecipeSerializer<?> serializer, ResourceLocation id, String group, FluidIngredient fluid, int amountPerUnit,
                                       int coolingTime, MaterialVariantId input, MaterialVariantId output)
    {
        super(serializer.getType(), id, group, Ingredient.EMPTY, true, false);
        this.serializer = serializer;
        this.fluid = fluid;
        this.amountPerUnit = amountPerUnit;
        this.coolingTime = coolingTime;
        this.input = input;
        this.output = output;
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
        return ((IToolPart) inv.getStack().getItem()).withMaterial(output);
    }

    @Override
    public ItemStack getResultItem(RegistryAccess access)
    {
        return ItemStack.EMPTY;
    }

    @Override
    public int getFluidAmount(ICastingContainer inv)
    {
        return inv.getStack().getItem() instanceof IToolPart part ? amountPerUnit * MaterialCastingLookup.getItemCost(part) : 0;
    }

    @Override
    public int getCoolingTime(ICastingContainer inv)
    {
        return coolingTime;
    }

    /** JEI：每种能用这两种材料的部件一条 */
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
                    recipes.add(new DisplayCastingRecipe(getId(), getType(), List.of(part.withMaterial(input)), fluids, part.withMaterial(output), coolingTime, true));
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
