package com.diacletia.tinkerfighter.gametest;

import com.diacletia.tinkerfighter.TinkerFighter;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.registries.ForgeRegistries;
import slimeknights.tconstruct.library.recipe.alloying.AlloyRecipe;
import slimeknights.tconstruct.library.recipe.alloying.IMutableAlloyTank;

@GameTestHolder(TinkerFighter.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ObsidianAlloyTests
{
    @GameTest(template = "empty")
    public static void obsidianConsumesWater(GameTestHelper helper)
    {
        var id = new ResourceLocation("tconstruct", "smeltery/alloys/molten_obsidian");
        var recipe = (AlloyRecipe) helper.getLevel().getRecipeManager().byKey(id).orElseThrow();
        FluidStack water = new FluidStack(Fluids.WATER, 249);
        FluidStack lava = new FluidStack(Fluids.LAVA, 1000);
        var tank = new IMutableAlloyTank()
        {
            private FluidStack output = FluidStack.EMPTY;

            @Override public int getTemperature() { return 1000; }
            @Override public int getTanks() { return 2; }
            @Override public FluidStack getFluidInTank(int index) { return index == 0 ? water : lava; }
            @Override public boolean canFit(FluidStack fluid, int removed) { return true; }

            @Override
            public FluidStack drain(int index, FluidStack requested)
            {
                FluidStack source = getFluidInTank(index);
                helper.assertTrue(source.containsFluid(requested), "Invalid alloy drain");
                source.shrink(requested.getAmount());
                return requested;
            }

            @Override
            public int fill(FluidStack fluid)
            {
                output = fluid.copy();
                return fluid.getAmount();
            }
        };
        helper.assertTrue(recipe.getTemperature() == 1000 && !recipe.canPerform(tank), "249 mB water must not be enough");
        water.grow(1);
        helper.assertTrue(recipe.canPerform(tank), "250 mB water and sufficient lava should enable the recipe");
        recipe.performRecipe(tank);
        helper.assertTrue(water.isEmpty() && lava.getAmount() == 500 && !recipe.canPerform(tank),
                "Each batch must drain 250 mB water and 500 mB lava");
        helper.assertTrue(tank.output.getAmount() == 500 && new ResourceLocation("tconstruct", "molten_obsidian")
                .equals(ForgeRegistries.FLUIDS.getKey(tank.output.getFluid())), "Expected 500 mB molten obsidian");
        helper.succeed();
    }
}
