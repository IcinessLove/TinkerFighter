package com.diacletia.tinkerfighter.data.recipe;

import com.diacletia.tinkerfighter.TinkerFighter;
import com.diacletia.tinkerfighter.content.item.PrecursorPartItem;
import com.diacletia.tinkerfighter.content.recipe.HeatingLogic;
import com.diacletia.tinkerfighter.registry.TFFluids;
import com.diacletia.tinkerfighter.registry.TFBlocks;
import com.diacletia.tinkerfighter.registry.TFItems;
import com.diacletia.tinkerfighter.registry.TFOres;
import com.diacletia.tinkerfighter.registry.TFRecipeSerializers;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.minecraft.data.PackOutput;
import net.minecraft.data.recipes.FinishedRecipe;
import net.minecraft.data.recipes.RecipeCategory;
import net.minecraft.data.recipes.RecipeProvider;
import net.minecraft.data.recipes.ShapedRecipeBuilder;
import net.minecraft.data.recipes.ShapelessRecipeBuilder;
import net.minecraft.data.recipes.SimpleCookingRecipeBuilder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.common.ForgeMod;
import net.minecraftforge.common.Tags;
import net.minecraftforge.common.crafting.conditions.IConditionBuilder;
import net.minecraftforge.fluids.FluidType;
import net.minecraftforge.registries.ForgeRegistries;
import slimeknights.mantle.recipe.data.ICommonRecipeHelper;
import slimeknights.mantle.recipe.ingredient.FluidIngredient;
import slimeknights.mantle.recipe.helper.ItemOutput;
import slimeknights.tconstruct.library.recipe.partbuilder.ItemPartRecipeBuilder;
import slimeknights.mantle.registration.object.MetalItemObject;
import slimeknights.tconstruct.fluids.TinkerFluids;
import slimeknights.tconstruct.library.data.recipe.IMaterialRecipeHelper;
import slimeknights.tconstruct.common.TinkerTags;
import slimeknights.tconstruct.library.data.recipe.ISmelteryRecipeHelper;
import slimeknights.tconstruct.library.materials.definition.MaterialId;
import slimeknights.tconstruct.library.materials.definition.MaterialVariantId;
import slimeknights.tconstruct.library.recipe.FluidValues;
import slimeknights.tconstruct.library.recipe.alloying.AlloyRecipeBuilder;
import slimeknights.tconstruct.library.recipe.casting.ItemCastingRecipeBuilder;
import slimeknights.tconstruct.library.recipe.casting.material.MaterialFluidRecipeBuilder;
import slimeknights.tconstruct.library.recipe.melting.MaterialMeltingRecipeBuilder;
import slimeknights.tconstruct.library.recipe.molding.MoldingRecipeBuilder;
import slimeknights.tconstruct.library.recipe.melting.MeltingRecipeBuilder;
import slimeknights.tconstruct.shared.TinkerMaterials;
import slimeknights.tconstruct.shared.TinkerCommons;
import slimeknights.tconstruct.smeltery.TinkerSmeltery;
import slimeknights.tconstruct.library.tools.part.IMaterialItem;
import slimeknights.tconstruct.tools.TinkerToolParts;
import slimeknights.tconstruct.tools.data.material.MaterialIds;
import slimeknights.tconstruct.world.TinkerWorld;
import slimeknights.tconstruct.world.block.FoliageType;

import javax.annotation.Nullable;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.stream.Stream;

import static com.diacletia.tinkerfighter.library.TFMaterialIds.*;

/**
 * 全部配方：锭粒块合成、冶炼炉（熔化 / 浇铸 / 合金）、材料、复合浇铸，以及淬火流程（前体浇铸 + 熔炉加热）。
 */
public class TFRecipeProvider extends RecipeProvider implements IConditionBuilder, ICommonRecipeHelper, IMaterialRecipeHelper, ISmelteryRecipeHelper
{
    public TFRecipeProvider(PackOutput packOutput)
    {
        super(packOutput);
    }

    @Override
    public String getModId()
    {
        return TinkerFighter.MOD_ID;
    }

    @Override
    protected void buildRecipes(Consumer<FinishedRecipe> consumer)
    {
        addCraftingRecipes(consumer);
        addSmelteryRecipes(consumer);
        addMaterialRecipes(consumer);
        addQuenchingRecipes(consumer);
        addOreProcessingRecipes(consumer);
        addResinRecipes(consumer);
        addSlimeballRecipes(consumer);
        addInscribedBronzeRecipes(consumer);
    }

    /**
     * 松脂、金合欢胶、液化凋零、粘稠灵魂的黏液球：同匠魂的黏液球，浇铸台不用铸模浇 250mB 得到 1 个（冷却按匠魂公式），
     * 熔化 1 个（按 forge:slimeball/xxx 匹配）得到 250mB，熔化温度 = 液体温度 - 300
     */
    private void addSlimeballRecipes(Consumer<FinishedRecipe> consumer)
    {
        slimeball(consumer, "pine_resin", TFItems.PINE_RESIN_BALL, TFFluids.PINE_RESIN);
        slimeball(consumer, "acacia_gum", TFItems.ACACIA_GUM_BALL, TFFluids.ACACIA_GUM);
        slimeball(consumer, "liquid_wither", TFItems.LIQUID_WITHER_BALL, TFFluids.LIQUID_WITHER);
        slimeball(consumer, "viscous_soul", TFItems.VISCOUS_SOUL_BALL, TFFluids.VISCOUS_SOUL);
    }

    private void slimeball(Consumer<FinishedRecipe> consumer, String name, net.minecraft.world.level.ItemLike ball,
                           slimeknights.mantle.registration.object.FluidObject<?> fluid)
    {
        ItemCastingRecipeBuilder.tableRecipe(ball)
                .setFluidAndTime(fluid, FluidValues.SLIMEBALL)
                .save(consumer, location("smeltery/casting/slimeball/" + name));
        MeltingRecipeBuilder.melting(Ingredient.of(forgeItem("slimeball/" + name)), fluid, FluidValues.SLIMEBALL, 1.0f)
                .save(consumer, location("smeltery/melting/slimeball/" + name));
    }

    private static TagKey<Item> forgeItem(String path)
    {
        return ItemTags.create(new ResourceLocation("forge", path));
    }

    private void addCraftingRecipes(Consumer<FinishedRecipe> consumer)
    {
        String folder = "common/materials/";
        for (MetalItemObject metal : new MetalItemObject[] {TFItems.WITHERED, TFItems.XENO_BRONZE, TFItems.CLAY_COATED_STEEL,
                TFItems.HIGH_CARBON_STEEL, TFItems.HIGH_SPEED_STEEL, TFItems.SONIC_STEEL, TFItems.BRASS, TFItems.SOUL_GOLD, TFItems.EMPEROR_SLIME, TFItems.TUNGSTEN_STEEL})
        {
            metalCrafting(consumer, metal, folder);
        }
        for (MetalItemObject metal : TFOres.METALS)
        {
            metalCrafting(consumer, metal, folder);
        }
        packingRecipe(consumer, RecipeCategory.MISC, "block", TFItems.CARBORUNDUM_BLOCK, "gem", TFItems.CARBORUNDUM, folder + "carborundum/");

        // 树脂采集器：3 个任意木板 + 1 个铜锭，无序
        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, TFBlocks.RESIN_COLLECTOR)
                .requires(ItemTags.PLANKS).requires(ItemTags.PLANKS).requires(ItemTags.PLANKS)
                .requires(Tags.Items.INGOTS_COPPER)
                .unlockedBy("has_copper", has(Tags.Items.INGOTS_COPPER))
                .save(consumer, location("common/resin_collector"));

        // 草绳：9 个同色黏液草丛铺满工作台（灵浆草绳用下界的黏血草丛）
        grassRope(consumer, TFItems.EARTH_GRASS_ROPE.get(), FoliageType.EARTH, folder);
        grassRope(consumer, TFItems.SKY_GRASS_ROPE.get(), FoliageType.SKY, folder);
        grassRope(consumer, TFItems.ICHOR_GRASS_ROPE.get(), FoliageType.BLOOD, folder);
        grassRope(consumer, TFItems.ENDER_GRASS_ROPE.get(), FoliageType.ENDER, folder);
        // 普通草绳：9 个草（原版的矮草丛）铺满工作台
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, TFItems.GRASS_ROPE)
                .define('#', Items.GRASS)
                .pattern("###")
                .pattern("###")
                .pattern("###")
                .unlockedBy("has_grass", has(Items.GRASS))
                .save(consumer, location("common/grass_rope"));
        // 普通草绳和其他三种黏液草绳都能当消耗型铸模，每根浇 2250mB 目标黏液。
        grassRopeCasting(consumer, TFItems.EARTH_GRASS_ROPE.get(), TinkerFluids.earthSlime);
        grassRopeCasting(consumer, TFItems.SKY_GRASS_ROPE.get(), TinkerFluids.skySlime);
        grassRopeCasting(consumer, TFItems.ICHOR_GRASS_ROPE.get(), TinkerFluids.ichor);
        grassRopeCasting(consumer, TFItems.ENDER_GRASS_ROPE.get(), TinkerFluids.enderSlime);
    }

    private void grassRopeCasting(Consumer<FinishedRecipe> consumer, Item rope, slimeknights.mantle.registration.object.FluidObject<?> slime)
    {
        Item[] casts = Stream.of(TFItems.GRASS_ROPE.get(), TFItems.EARTH_GRASS_ROPE.get(), TFItems.SKY_GRASS_ROPE.get(),
                        TFItems.ICHOR_GRASS_ROPE.get(), TFItems.ENDER_GRASS_ROPE.get())
                .filter(input -> input != rope).toArray(Item[]::new);
        ItemCastingRecipeBuilder.tableRecipe(rope)
                .setCast(Ingredient.of(casts), true)
                .setFluidAndTime(slime, FluidValues.SLIME_BLOCK)
                .save(consumer, location("smeltery/casting/grass_rope/" + Objects.requireNonNull(ForgeRegistries.ITEMS.getKey(rope)).getPath()));
    }

    private void grassRope(Consumer<FinishedRecipe> consumer, Item rope, FoliageType grass, String folder)
    {
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, rope)
                .define('#', TinkerWorld.slimeTallGrass.get(grass))
                .pattern("###")
                .pattern("###")
                .pattern("###")
                .unlockedBy("has_grass", has(TinkerWorld.slimeTallGrass.get(grass)))
                .save(consumer, location(folder + Objects.requireNonNull(ForgeRegistries.ITEMS.getKey(rope)).getPath()));
    }

    private void addSmelteryRecipes(Consumer<FinishedRecipe> consumer)
    {
        String melting = "smeltery/melting/metal";
        String casting = "smeltery/casting/metal";
        for (var fluid : TFFluids.MOLTEN_METALS)
        {
            // 钨钢只能浇成前体，通用金属配方会直接浇出成品锭、粒、块。
            if (fluid == TFFluids.MOLTEN_TUNGSTEN_STEEL) continue;
            var builder = molten(consumer, fluid).meltingFolder(melting).castingFolder(casting);
            // 黑钢的锭、粒、块来自灾变，标签为空时这些配方不加载
            if (fluid == TFFluids.MOLTEN_BLACK_STEEL)
            {
                builder.optional();
            }
            builder.metal();
        }
        molten(consumer, TFFluids.MOLTEN_CARBORUNDUM).meltingFolder("smeltery/melting/gem").castingFolder("smeltery/casting/gem").gem(9);

        // 合金：金刚砂 1450 度（钻石 100 + 石英 100 → 100）；乳漆 350 度（大地黏液 : 牛奶 = 1 : 1，得到等量）
        AlloyRecipeBuilder.alloy(TFFluids.MOLTEN_CARBORUNDUM, FluidValues.GEM)
                .addInput(TinkerFluids.moltenDiamond.ingredient(FluidValues.GEM))
                .addInput(TinkerFluids.moltenQuartz.ingredient(FluidValues.GEM))
                .save(consumer, location("smeltery/alloys/molten_carborundum"));
        // 熔融硬玉 1470 度：烈焰血 100 + 熔融绿宝石 100 → 100
        AlloyRecipeBuilder.alloy(TFFluids.MOLTEN_JADEITE, FluidValues.GEM)
                .addInput(TinkerFluids.blazingBlood.ingredient(FluidValues.GEM))
                .addInput(TinkerFluids.moltenEmerald.ingredient(FluidValues.GEM))
                .save(consumer, location("smeltery/alloys/molten_jadeite"));
        // 粘稠灵魂 700 度：液态灵魂 1000 + 毒液 100 + 焦黑熔石 1000 → 1000
        AlloyRecipeBuilder.alloy(TFFluids.VISCOUS_SOUL, 1000)
                .addInput(TinkerFluids.liquidSoul.ingredient(1000))
                .addInput(TinkerFluids.venom.ingredient(100))
                .addInput(TinkerFluids.searedStone.ingredient(1000))
                .save(consumer, location("smeltery/alloys/viscous_soul"));
        AlloyRecipeBuilder.alloy(TFFluids.MOLTEN_TUNGSTEN_STEEL, 2 * FluidValues.INGOT)
                .addInput(TinkerFluids.moltenDebris.ingredient(FluidValues.INGOT))
                .addInput(TinkerFluids.moltenSteel.ingredient(FluidValues.INGOT))
                .addInput(TFFluids.MOLTEN_HIGH_CARBON_STEEL.ingredient(FluidValues.INGOT))
                .addInput(TFFluids.MOLTEN_HIGH_SPEED_STEEL.ingredient(FluidValues.INGOT))
                .save(consumer, location("smeltery/alloys/molten_tungsten_steel"));
        // 统帅史莱姆：大地、碧空、末影、灵浆各一球和一锭金合成两锭。
        AlloyRecipeBuilder.alloy(TFFluids.MOLTEN_EMPEROR_SLIME, 2 * FluidValues.INGOT)
                .addInput(TinkerFluids.earthSlime.ingredient(FluidValues.SLIMEBALL))
                .addInput(TinkerFluids.skySlime.ingredient(FluidValues.SLIMEBALL))
                .addInput(TinkerFluids.enderSlime.ingredient(FluidValues.SLIMEBALL))
                .addInput(TinkerFluids.ichor.ingredient(FluidValues.SLIMEBALL))
                .addInput(TinkerFluids.moltenGold.ingredient(FluidValues.INGOT))
                .save(consumer, location("smeltery/alloys/molten_emperor_slime"));
        // 熔融灵魂金 800 度：熔融金 90 + 焦黑石 250 + 毒液 50 → 180
        AlloyRecipeBuilder.alloy(TFFluids.MOLTEN_SOUL_GOLD, FluidValues.INGOT * 2)
                .addInput(TinkerFluids.moltenGold.ingredient(FluidValues.INGOT))
                .addInput(TinkerFluids.searedStone.ingredient(250))
                .addInput(TinkerFluids.venom.ingredient(25 * 2))
                .save(consumer, location("smeltery/alloys/molten_soul_gold"));
        AlloyRecipeBuilder.alloy(TFFluids.MILK_LACQUER, FluidValues.SLIMEBALL * 2)
                .addInput(TinkerFluids.earthSlime.ingredient(FluidValues.SLIMEBALL))
                .addInput(Tags.Fluids.MILK, FluidValues.SLIMEBALL)
                .save(consumer, location("smeltery/alloys/milk_lacquer"));

        // 液化凋零：1300 度熔化凋零骷髅头得到 50mB（匠魂原来的"凋零骷髅头 → 牛奶"见 data/tconstruct 下的覆盖文件）
        MeltingRecipeBuilder.melting(Ingredient.of(Items.WITHER_SKELETON_SKULL), TFFluids.LIQUID_WITHER, 50, 1.0f)
                .save(consumer, location("smeltery/melting/wither_skeleton_skull"));

        // 熔融哭泣黑曜石：1450 度熔化哭泣黑曜石，每块 1000mB
        MeltingRecipeBuilder.melting(Ingredient.of(Items.CRYING_OBSIDIAN), TFFluids.MOLTEN_CRYING_OBSIDIAN, 1000, 1.0f)
                .save(consumer, location("smeltery/melting/crying_obsidian"));

        // 奶酪熔化回牛奶：和匠魂浇铸用量相同，奶酪锭 250mB、奶酪块 1000mB
        MeltingRecipeBuilder.melting(Ingredient.of(TinkerCommons.cheeseIngot), ForgeMod.MILK.get(), FluidType.BUCKET_VOLUME / 4)
                .save(consumer, location("smeltery/melting/milk/cheese_ingot"));
        MeltingRecipeBuilder.melting(Ingredient.of(TinkerCommons.cheeseBlock), ForgeMod.MILK.get(), FluidType.BUCKET_VOLUME)
                .save(consumer, location("smeltery/melting/milk/cheese_block"));

        String folder = "smeltery/casting/";
        // 一桶细雪直接浇进空浇铸盆，凝成一块冰。
        ItemCastingRecipeBuilder.basinRecipe(Items.ICE)
                .setFluidAndTime(TinkerFluids.powderedSnow, FluidType.BUCKET_VOLUME)
                .save(consumer, location(folder + "ice"));
        // 魂灵木板：诡异木板 + 1000mB 熔融哭泣黑曜石（浇铸盆）
        ItemCastingRecipeBuilder.basinRecipe(TFItems.SOULWOOD_PLANKS)
                .setFluidAndTime(TFFluids.MOLTEN_CRYING_OBSIDIAN, 1000)
                .setCast(Items.WARPED_PLANKS, true)
                .save(consumer, location(folder + "soulwood_planks"));
        ItemCastingRecipeBuilder.tableRecipe(TFItems.TOXIC_BONE)
                .setFluidAndTime(TFFluids.LIQUID_WITHER, 125)
                .setCast(TinkerMaterials.venombone, true)
                .save(consumer, location(folder + "toxic_bone"));
        // 凋零锭：黑色科林斯青铜锭 + 100mB 液化凋零
        ItemCastingRecipeBuilder.tableRecipe(TFItems.WITHERED.getIngot())
                .setFluidAndTime(TFFluids.LIQUID_WITHER, 100)
                .setCast(forgeItem("ingots/hepatizon"), true)
                .save(consumer, location(folder + "withered_ingot"));
        // 异晶铜锭：紫水晶青铜锭 + 100mB 熔融末影
        ItemCastingRecipeBuilder.tableRecipe(TFItems.XENO_BRONZE.getIngot())
                .setFluidAndTime(TinkerFluids.moltenEnder, 100)
                .setCast(forgeItem("ingots/amethyst_bronze"), true)
                .save(consumer, location(folder + "xeno_bronze_ingot"));
        // 声波钢锭：回响碎片 + 90mB 熔融黏钢
        ItemCastingRecipeBuilder.tableRecipe(TFItems.SONIC_STEEL.getIngot())
                .setFluidAndTime(TinkerFluids.moltenSlimesteel, FluidValues.INGOT)
                .setCast(Items.ECHO_SHARD, true)
                .save(consumer, location(folder + "sonic_steel_ingot"));
        // 积竹柲块：竹板 + 1000mB 乳漆（浇铸盆），冷却 60 秒
        ItemCastingRecipeBuilder.basinRecipe(TFItems.JIZHU_BLOCK)
                .setFluidAndTime(TFFluids.MILK_LACQUER, 1000)
                .setCoolingTime(60 * 20)
                .setCast(Items.BAMBOO_PLANKS, true)
                .save(consumer, location(folder + "jizhu_block"));
        // 待加热的覆土钢锭：铁锭 + 250mB 熔融黏土
        ItemCastingRecipeBuilder.tableRecipe(TFItems.UNHEATED_CLAY_COATED_STEEL_INGOT)
                .setFluidAndTime(TinkerFluids.moltenClay, FluidValues.BRICK)
                .setCast(Tags.Items.INGOTS_IRON, true)
                .save(consumer, location(folder + "unheated_clay_coated_steel_ingot"));
        // 高速钢前体锭：钢锭 + 250mB 灵浆
        ItemCastingRecipeBuilder.tableRecipe(TFItems.HIGH_SPEED_STEEL_PRECURSOR_INGOT)
                .setFluidAndTime(TinkerFluids.ichor, FluidValues.SLIMEBALL)
                .setCast(forgeItem("ingots/steel"), true)
                .save(consumer, location(folder + "high_speed_steel_precursor_ingot"));
    }

    private void addMaterialRecipes(Consumer<FinishedRecipe> consumer)
    {
        String folder = "tools/materials/";
        metalMaterialRecipe(consumer, WITHERED, folder, "withered", false);
        metalMaterialRecipe(consumer, XENO_BRONZE, folder, "xeno_bronze", false);
        metalMaterialRecipe(consumer, CLAY_COATED_STEEL, folder, "clay_coated_steel", false);
        metalMaterialRecipe(consumer, HIGH_CARBON_STEEL, folder, "high_carbon_steel", false);
        metalMaterialRecipe(consumer, EMPEROR_SLIME, folder, "emperor_slime", false);
        metalMaterialRecipe(consumer, TUNGSTEN_STEEL, folder, "tungsten_steel", false);
        metalMaterialRecipe(consumer, HIGH_SPEED_STEEL, folder, "high_speed_steel", false);
        metalMaterialRecipe(consumer, SONIC_STEEL, folder, "sonic_steel", false);
        metalMaterialRecipe(consumer, BRASS, folder, "brass", false);
        metalMaterialRecipe(consumer, SOUL_GOLD, folder, "soul_gold", false);
        metalMaterialRecipe(consumer, BLACK_STEEL, folder, "black_steel", true);
        materialRecipe(consumer, CARBORUNDUM, Ingredient.of(forgeItem("gems/carborundum")), 1, 1, folder + "carborundum/gem");
        materialRecipe(consumer, CARBORUNDUM, Ingredient.of(forgeItem("storage_blocks/carborundum")), 9, 1, folder + "carborundum/block");
        materialRecipe(consumer, JIZHU, Ingredient.of(TFItems.JIZHU_BLOCK), 1, 1, folder + "jizhu");
        materialRecipe(consumer, CHAIN, Ingredient.of(Items.CHAIN), 1, 1, folder + "chain");
        materialRecipe(consumer, LILY_PAD, Ingredient.of(Items.LILY_PAD), 1, 1, folder + "lily_pad");
        // 前期材料均可在 2×2 合成栏加工，单件对应一份部件材料。
        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, TFItems.ROTTEN_HIDE)
                .requires(Items.ROTTEN_FLESH, 2)
                .unlockedBy("has_rotten_flesh", has(Items.ROTTEN_FLESH))
                .save(consumer, location("common/rotten_hide"));
        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, TFItems.PRISMARINE_COPPER_INGOT, 2)
                .requires(Items.PRISMARINE_CRYSTALS, 2).requires(Items.COPPER_INGOT, 2)
                .unlockedBy("has_prismarine_crystals", has(Items.PRISMARINE_CRYSTALS))
                .save(consumer, location("common/prismarine_copper_ingot"));
        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, TFItems.GLOW_WOOD)
                .requires(Items.GLOWSTONE_DUST).requires(ItemTags.PLANKS)
                .unlockedBy("has_glowstone_dust", has(Items.GLOWSTONE_DUST))
                .save(consumer, location("common/glow_wood"));
        materialRecipe(consumer, ROTTEN_HIDE, Ingredient.of(TFItems.ROTTEN_HIDE), 1, 1, folder + "rotten_hide");
        materialRecipe(consumer, PRISMARINE_COPPER, Ingredient.of(TFItems.PRISMARINE_COPPER_INGOT), 1, 1, folder + "prismarine_copper");
        materialRecipe(consumer, GLOW_WOOD, Ingredient.of(TFItems.GLOW_WOOD), 1, 1, folder + "glow_wood");
        // 匠魂的同图案配方只能用石料制作铸模。单独匹配海晶铜，防止开放其他金属的冷加工。
        for (var slot : ArmorItem.Type.values())
        {
            var plating = TinkerToolParts.plating.get(slot);
            var pattern = ForgeRegistries.ITEMS.getKey(plating);
            int cost = switch (slot) {
                case HELMET -> 3;
                case CHESTPLATE -> 6;
                case LEGGINGS -> 5;
                case BOOTS -> 2;
            };
            // datagen 期间材料表尚未加载，必须显式写入输出的 Material。
            var result = plating.setMaterialForced(new ItemStack(plating), PRISMARINE_COPPER);
            ItemPartRecipeBuilder.item(pattern, ItemOutput.fromStack(result))
                    .material(PRISMARINE_COPPER, cost)
                    .save(consumer, location("tools/parts/builder/prismarine_copper/" + pattern.getPath()));
        }
        materialRecipe(consumer, SOULWOOD, Ingredient.of(TFItems.SOULWOOD_PLANKS), 1, 1, folder + "soulwood");
        materialRecipe(consumer, EARTH_GRASS_ROPE, Ingredient.of(TFItems.EARTH_GRASS_ROPE), 1, 1, folder + "earth_grass_rope");
        materialRecipe(consumer, SKY_GRASS_ROPE, Ingredient.of(TFItems.SKY_GRASS_ROPE), 1, 1, folder + "sky_grass_rope");
        materialRecipe(consumer, ICHOR_GRASS_ROPE, Ingredient.of(TFItems.ICHOR_GRASS_ROPE), 1, 1, folder + "ichor_grass_rope");
        materialRecipe(consumer, ENDER_GRASS_ROPE, Ingredient.of(TFItems.ENDER_GRASS_ROPE), 1, 1, folder + "ender_grass_rope");
        materialRecipe(consumer, WHEAT, Ingredient.of(Items.WHEAT), 1, 1, folder + "wheat");

        // 部件熔化与用铸模直接浇铸部件（每种材料都有独立的熔融液）
        materialMeltingCasting(consumer, WITHERED, TFFluids.MOLTEN_WITHERED, folder);
        materialMeltingCasting(consumer, XENO_BRONZE, TFFluids.MOLTEN_XENO_BRONZE, folder);
        materialMeltingCasting(consumer, CLAY_COATED_STEEL, TFFluids.MOLTEN_CLAY_COATED_STEEL, folder);
        materialMeltingCasting(consumer, HIGH_CARBON_STEEL, TFFluids.MOLTEN_HIGH_CARBON_STEEL, folder);
        materialMeltingCasting(consumer, EMPEROR_SLIME, TFFluids.MOLTEN_EMPEROR_SLIME, folder);
        materialMeltingCasting(consumer, HIGH_SPEED_STEEL, TFFluids.MOLTEN_HIGH_SPEED_STEEL, folder);
        materialMeltingCasting(consumer, SONIC_STEEL, TFFluids.MOLTEN_SONIC_STEEL, folder);
        // 黄铜用匠魂自带的熔融黄铜（锭 / 粒 / 块的熔铸和铜 + 锌合金配方由匠魂提供，有了 forge:ingots/brass 就启用）
        materialMeltingCasting(consumer, BRASS, TinkerFluids.moltenBrass, folder);
        materialMeltingCasting(consumer, SOUL_GOLD, TFFluids.MOLTEN_SOUL_GOLD, folder);
        materialMeltingCasting(consumer, CARBORUNDUM, TFFluids.MOLTEN_CARBORUNDUM, FluidValues.GEM, folder);
        compatMeltingCasting(consumer, BLACK_STEEL, TFFluids.MOLTEN_BLACK_STEEL, folder);
        // 硬玉：每份材料 100mB，可用铸模直接浇铸部件，部件熔化回熔融硬玉
        materialMeltingCasting(consumer, JADEITE, TFFluids.MOLTEN_JADEITE, FluidValues.GEM, folder);

        // 液化凋零作为黏液材料：浇铸盆里浇黏液盔甲时每份材料 50mB（一个凋零骷髅头）
        MaterialFluidRecipeBuilder.material(LIQUID_WITHER)
                .setFluid(TFFluids.LIQUID_WITHER.getLocalTag(), 50)
                .setTemperature(1300)
                .save(consumer, location(folder + "casting/liquid_wither"));

        // 复合浇铸：每份材料 100mB
        materialComposite(consumer, MaterialIds.hepatizon, WITHERED, TFFluids.LIQUID_WITHER, 100, folder);
        materialComposite(consumer, MaterialIds.amethystBronze, XENO_BRONZE, TinkerFluids.moltenEnder, 100, folder);
        // 魂灵木：诡异木部件 + 每份 1000mB 熔融哭泣黑曜石（魂灵木只有盾牌基底，其他部件浇不了）
        materialComposite(consumer, MaterialIds.warped, SOULWOOD, TFFluids.MOLTEN_CRYING_OBSIDIAN, 1000, folder);

        // 粘稠灵魂作为黏液材料：浇黏液盔甲时每份 250mB（和匠魂的黏液一样）
        MaterialFluidRecipeBuilder.material(VISCOUS_SOUL)
                .setFluid(TFFluids.VISCOUS_SOUL.getLocalTag(), FluidValues.SLIMEBALL)
                .setTemperature(700)
                .save(consumer, location(folder + "casting/viscous_soul"));
    }

    /**
     * 矿床提炼（设计稿"提炼配方"表）：水洗用铸造盆（放 1 份矿料、浇 250mB 水），焙烧用熔炉 / 高炉，
     * 熔化是固定产量；副产物只有熔铸炉会产出，熔化炉和冶炼炉只出主产物。
     * 锭、粒、块的熔化与浇铸用匠魂自带的配方（有了 forge:ingots/xxx 标签就会启用）。
     */
    private void addOreProcessingRecipes(Consumer<FinishedRecipe> consumer)
    {
        String folder = "smeltery/ore_processing/";
        // 水洗
        washing(consumer, TFOres.RAW_LEAD_ZINC, TFOres.LEAD_CONCENTRATE, 5, folder + "washing/lead_concentrate");
        washing(consumer, TFOres.TIN_HEAVY_SAND, TFOres.WASHED_HEAVY_SAND, 3, folder + "washing/washed_heavy_sand");
        washing(consumer, TFOres.ROASTED_LATERITE, TFOres.NICKEL_CONCENTRATE, 5, folder + "washing/nickel_concentrate");
        // 焙烧：熔炉 10 秒、高炉 5 秒
        SimpleCookingRecipeBuilder.smelting(Ingredient.of(TFOres.RAW_NICKEL_LATERITE), RecipeCategory.MISC, TFOres.ROASTED_LATERITE, 0.1f, 200)
                .unlockedBy("has_laterite", has(TFOres.RAW_NICKEL_LATERITE)).save(consumer, location(folder + "roasting/roasted_laterite_smelting"));
        SimpleCookingRecipeBuilder.blasting(Ingredient.of(TFOres.RAW_NICKEL_LATERITE), RecipeCategory.MISC, TFOres.ROASTED_LATERITE, 0.1f, 100)
                .unlockedBy("has_laterite", has(TFOres.RAW_NICKEL_LATERITE)).save(consumer, location(folder + "roasting/roasted_laterite_blasting"));
        // 熔化（每份入炉料）；精准采集到的矿石方块按 1 份原矿算
        oreMelting(consumer, Ingredient.of(TFOres.RAW_LEAD_ZINC, TFOres.LEAD_ZINC_SANDSTONE_ORE, TFOres.LEAD_ZINC_RED_SANDSTONE_ORE),
                "zinc", 90, "lead", 30, 420, 50, folder + "melting/raw_lead_zinc");
        oreMelting(consumer, Ingredient.of(TFOres.LEAD_CONCENTRATE), "lead", 30, null, 0, 330, 30, folder + "melting/lead_concentrate");
        oreMelting(consumer, Ingredient.of(TFOres.WASHED_HEAVY_SAND), "tin", 60, "iron", 10, 800, 50, folder + "melting/washed_heavy_sand");
        oreMelting(consumer, Ingredient.of(TFOres.RAW_NICKEL_LATERITE, TFOres.NICKEL_LATERITE),
                "iron", 90, "nickel", 30, 950, 70, folder + "melting/raw_nickel_laterite");
        oreMelting(consumer, Ingredient.of(TFOres.NICKEL_CONCENTRATE), "nickel", 30, null, 0, 950, 50, folder + "melting/nickel_concentrate");
    }

    /**
     * 树脂、树胶材料：
     * 胶合木板 = 木板 + 250mB 金合欢胶（浇铸盆，60 秒）；浸脂木板 = 木板 + 250mB 松脂（60 秒）；
     * 木质部件直接浇（每份材料同样的量，都是 60 秒）；蕨束前体 = 2 蕨 + 1 木棍，浇 100mB 松脂（5 秒）得到蕨编束；
     * 松脂作为黏液材料浇黏液装备得到琥珀，每份 250mB；胶合木工具 + 胶合木板在工匠站里固化。
     */
    private void addResinRecipes(Consumer<FinishedRecipe> consumer)
    {
        String folder = "tools/materials/";
        ItemCastingRecipeBuilder.basinRecipe(TFItems.GLUED_PLANKS)
                .setFluid(TFFluids.ACACIA_GUM.getLocalTag(), FluidValues.SLIMEBALL)
                .setCoolingTime(60 * 20)
                .setCast(ItemTags.PLANKS, true)
                .save(consumer, location("smeltery/casting/glued_planks"));
        ItemCastingRecipeBuilder.basinRecipe(TFItems.RESIN_PLANKS)
                .setFluid(TFFluids.PINE_RESIN.getLocalTag(), FluidValues.SLIMEBALL)
                .setCoolingTime(60 * 20)
                .setCast(ItemTags.PLANKS, true)
                .save(consumer, location("smeltery/casting/resin_planks"));
        timedComposite(consumer, TFFluids.ACACIA_GUM.getLocalTag(), 60, GLUED_WOOD, folder + "composite/glued_wood");
        timedComposite(consumer, TFFluids.PINE_RESIN.getLocalTag(), 60, RESIN_WOOD, folder + "composite/resin_wood");

        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, TFItems.FERN_BUNDLE_PRECURSOR)
                .requires(Items.FERN).requires(Items.FERN).requires(Tags.Items.RODS_WOODEN)
                .unlockedBy("has_fern", has(Items.FERN))
                .save(consumer, location("common/fern_bundle_precursor"));
        ItemCastingRecipeBuilder.tableRecipe(TFItems.FERN_BUNDLE)
                .setFluid(TFFluids.PINE_RESIN.getLocalTag(), 100)
                .setCoolingTime(5 * 20)
                .setCast(TFItems.FERN_BUNDLE_PRECURSOR, true)
                .save(consumer, location("smeltery/casting/fern_bundle"));

        materialRecipe(consumer, GLUED_WOOD, Ingredient.of(TFItems.GLUED_PLANKS), 1, 1, folder + "glued_wood");
        materialRecipe(consumer, RESIN_WOOD, Ingredient.of(TFItems.RESIN_PLANKS), 1, 1, folder + "resin_wood");

        // 冰玉：铸造盆里放 1 块普通冰（消耗），浇 100mB 熔融绿宝石，冷却 68 刻
        ItemCastingRecipeBuilder.basinRecipe(TFItems.ICE_JADE)
                .setFluid(TinkerFluids.moltenEmerald.getLocalTag(), FluidValues.GEM)
                .setCoolingTime(68)
                .setCast(Items.ICE, true)
                .save(consumer, location("smeltery/casting/ice_jade"));
        materialRecipe(consumer, TOXIC_BONE, Ingredient.of(TFItems.TOXIC_BONE), 1, 1, folder + "toxic_bone");
        materialRecipe(consumer, ICE_JADE, Ingredient.of(TFItems.ICE_JADE), 1, 1, folder + "ice_jade");
        // 净琉璃锭：浇铸台上放 1 颗下界之星（消耗），浇 100mB（1 颗石英）熔融石英；冷却时间按匠魂的公式算
        ItemCastingRecipeBuilder.tableRecipe(TFItems.JINGLIULI_INGOT)
                .setFluidAndTime(TinkerFluids.moltenQuartz, FluidValues.GEM)
                .setCast(Items.NETHER_STAR, true)
                .save(consumer, location("smeltery/casting/jingliuli_ingot"));
        materialRecipe(consumer, JINGLIULI, Ingredient.of(TFItems.JINGLIULI_INGOT), 1, 1, folder + "jingliuli");
        // 诱导木：铸造盆里放 1 块木板（消耗），浇 1000mB 蘑菇汤；冷却时间按匠魂的公式由蘑菇汤的温度和用量算出
        ItemCastingRecipeBuilder.basinRecipe(TFItems.INDUCED_PLANKS)
                .setFluidAndTime(TinkerFluids.mushroomStew, 1000)
                .setCast(ItemTags.PLANKS, true)
                .save(consumer, location("smeltery/casting/induced_planks"));
        materialRecipe(consumer, INDUCED_WOOD, Ingredient.of(TFItems.INDUCED_PLANKS), 1, 1, folder + "induced_wood");
        // 木质部件直接浇：浇铸台上放木头部件，每份材料浇 1000mB 蘑菇汤（和木板同比例），冷却同样按匠魂公式；诱导木只有头部，所以只有头部部件能浇
        materialComposite(consumer, MaterialIds.wood, INDUCED_WOOD, TinkerFluids.mushroomStew, 1000, folder);
        materialRecipe(consumer, FERN_BUNDLE, Ingredient.of(TFItems.FERN_BUNDLE), 1, 1, folder + "fern_bundle");
        MaterialFluidRecipeBuilder.material(AMBER)
                .setFluid(TFFluids.PINE_RESIN.getLocalTag(), FluidValues.SLIMEBALL)
                .setTemperature(50)
                .save(consumer, location(folder + "casting/amber"));

        consumer.accept(new JsonRecipe(location("tinker_station/curing"), TFRecipeSerializers.CURING.get(),
                json -> json.add("input", Ingredient.of(TFItems.GLUED_PLANKS).toJson())));
    }

    /**
     * 铭文青铜：沙子 / 红沙铸模 + 同类任意纹样陶片在铸造台上压印 → 铭文砂模（陶片退回）；
     * 铭文砂模 + 90mB 熔融青铜 → 铭文青铜锭（砂模消耗）；铭文青铜锭只能在部件制作台做成对应铭文的部件；
     * 铭文锭和铭文部件回炉都按普通青铜算（每份 90mB）。往普通部件铸模里浇青铜仍然得到普通青铜部件。
     */
    private void addInscribedBronzeRecipes(Consumer<FinishedRecipe> consumer)
    {
        String folder = "tools/materials/inscribed_bronze/";
        for (com.diacletia.tinkerfighter.library.Inscription inscription : com.diacletia.tinkerfighter.library.Inscription.values())
        {
            String name = inscription.getName();
            Item cast = TFItems.INSCRIBED_SAND_CASTS.get(inscription).get();
            Item ingot = TFItems.INSCRIBED_BRONZE_INGOTS.get(inscription).get();
            Item redCast = TFItems.INSCRIBED_RED_SAND_CASTS.get(inscription).get();
            MoldingRecipeBuilder.moldingTable(cast)
                    .setMaterial(TinkerTags.Items.SAND_CASTS)
                    .setPattern(inscription.sherdTag(), false)
                    .save(consumer, location("smeltery/casts/inscribed/" + name));
            MoldingRecipeBuilder.moldingTable(redCast)
                    .setMaterial(TinkerTags.Items.RED_SAND_CASTS)
                    .setPattern(inscription.sherdTag(), false)
                    .save(consumer, location("smeltery/casts/inscribed/red_sand/" + name));
            ItemCastingRecipeBuilder.tableRecipe(ingot)
                    .setFluidAndTime(TinkerFluids.moltenBronze, FluidValues.INGOT)
                    .setCast(Ingredient.of(cast, redCast), true)
                    .save(consumer, location("smeltery/casting/inscribed_bronze/" + name));
            MeltingRecipeBuilder.melting(Ingredient.of(ingot), TinkerFluids.moltenBronze, FluidValues.INGOT, 1.0f)
                    .save(consumer, location("smeltery/melting/inscribed_bronze/" + name));
            materialRecipe(consumer, inscription.material(), Ingredient.of(ingot), 1, 1, folder + name);
            materialMelting(consumer, inscription.material(), TinkerFluids.moltenBronze, FluidValues.INGOT, folder);
        }
    }

    /** 木质部件 + 每份 250mB 流体 → output 材料的同一种部件，固定冷却 seconds 秒 */
    private void timedComposite(Consumer<FinishedRecipe> consumer, TagKey<net.minecraft.world.level.material.Fluid> fluid, int seconds, MaterialId output, String name)
    {
        consumer.accept(new JsonRecipe(location(name), TFRecipeSerializers.TIMED_COMPOSITE_CASTING.get(), json -> {
            json.add("fluid", FluidIngredient.LOADABLE.serialize(FluidIngredient.of(fluid, FluidValues.SLIMEBALL)));
            json.addProperty("amount_per_unit", FluidValues.SLIMEBALL);
            json.addProperty("cooling_time", seconds * 20);
            json.addProperty("input", MaterialIds.wood.toString());
            json.addProperty("output", output.toString());
        }));
    }

    /** 水洗：铸造盆里放 1 份矿料，浇 250mB 水，seconds 秒后取出 1 份精矿（矿料被消耗） */
    private void washing(Consumer<FinishedRecipe> consumer, ItemLike input, ItemLike output, int seconds, String name)
    {
        ItemCastingRecipeBuilder.basinRecipe(output)
                .setFluid(Fluids.WATER, FluidValues.BOTTLE)
                .setCoolingTime(seconds * 20)
                .setCast(input, true)
                .save(consumer, location(name));
    }

    /** 固定产量的熔化：result / byproduct 是 forge:molten_xxx 的金属名；副产物只在熔铸炉产出 */
    private void oreMelting(Consumer<FinishedRecipe> consumer, Ingredient input, String metal, int amount, @Nullable String byproduct, int byproductAmount,
                            int temperature, int time, String name)
    {
        consumer.accept(new JsonRecipe(location(name), TinkerSmeltery.meltingSerializer.get(), json -> {
            json.add("ingredient", input.toJson());
            json.add("result", moltenTag(metal, amount));
            if (byproduct != null)
            {
                JsonArray byproducts = new JsonArray();
                byproducts.add(moltenTag(byproduct, byproductAmount));
                json.add("byproducts", byproducts);
            }
            json.addProperty("temperature", temperature);
            json.addProperty("time", time);
        }));
    }

    private static JsonObject moltenTag(String metal, int amount)
    {
        JsonObject output = new JsonObject();
        output.addProperty("tag", "forge:molten_" + metal);
        output.addProperty("amount", amount);
        return output;
    }

    /** 淬火流程：前体浇铸 + 熔炉/高炉加热（加热后 10 秒内放进装水的炼药锅） */
    private void addQuenchingRecipes(Consumer<FinishedRecipe> consumer)
    {
        addTungstenRecipes(consumer);
        // 铁部件 + 熔融黏土（每份 250mB）→ 待加热的覆土钢部件
        precursorCasting(consumer, "clay_coated_steel", TinkerFluids.moltenClay.ingredient(1), FluidValues.BRICK, 450,
                MaterialIds.iron, CLAY_COATED_STEEL, CLAY_COATED_STEEL_UNHEATED);
        // 钢部件 + 灵浆（每份 250mB）→ 高速钢前体部件
        precursorCasting(consumer, "high_speed_steel", TinkerFluids.ichor.ingredient(1), FluidValues.SLIMEBALL, 700,
                MaterialIds.steel, HIGH_SPEED_STEEL, HIGH_SPEED_STEEL_PRECURSOR);

        for (boolean blast : new boolean[] {false, true})
        {
            RecipeSerializer<?> serializer = blast ? TFRecipeSerializers.BLAST_HEATING.get() : TFRecipeSerializers.HEATING.get();
            String folder = blast ? "quenching/blasting/" : "quenching/smelting/";
            heatItem(consumer, serializer, folder + "high_carbon_steel_ingot", Ingredient.of(forgeItem("ingots/pig_iron")), TFItems.HIGH_CARBON_STEEL.getIngot());
            heatItem(consumer, serializer, folder + "clay_coated_steel_ingot", Ingredient.of(TFItems.UNHEATED_CLAY_COATED_STEEL_INGOT), TFItems.CLAY_COATED_STEEL.getIngot());
            heatItem(consumer, serializer, folder + "high_speed_steel_ingot", Ingredient.of(TFItems.HIGH_SPEED_STEEL_PRECURSOR_INGOT), TFItems.HIGH_SPEED_STEEL.getIngot());
            heatMaterial(consumer, serializer, folder + "high_carbon_steel_part", MaterialIds.pigIron, HIGH_CARBON_STEEL);
            consumer.accept(new JsonRecipe(location(folder + "precursor_part"), serializer,
                    json -> json.addProperty("mode", HeatingLogic.Mode.PRECURSOR.serializedName())));
        }
    }

    /** 单独提供熔化与前体浇铸。不能注册成品部件的 material_fluid，否则重铸和浇铸会绕过 60 秒加热。 */
    private void addTungstenRecipes(Consumer<FinishedRecipe> consumer)
    {
        var fluid = TFFluids.MOLTEN_TUNGSTEN_STEEL;
        String melting = "smeltery/melting/metal/tungsten_steel/";
        MeltingRecipeBuilder.melting(Ingredient.of(forgeItem("ingots/tungsten_steel")), fluid, FluidValues.INGOT, 1f)
                .save(consumer, location(melting + "ingot"));
        MeltingRecipeBuilder.melting(Ingredient.of(forgeItem("nuggets/tungsten_steel")), fluid, FluidValues.INGOT / 9, 1f / 3)
                .save(consumer, location(melting + "nugget"));
        MeltingRecipeBuilder.melting(Ingredient.of(forgeItem("storage_blocks/tungsten_steel")), fluid, FluidValues.INGOT * 9, 3f)
                .save(consumer, location(melting + "block"));
        MaterialMeltingRecipeBuilder.material(TUNGSTEN_STEEL, fluid, FluidValues.INGOT)
                .save(consumer, location("tools/materials/melting/tungsten_steel"));

        // 单位数与匠魂部件铸模一致。先封装最终部件，淬火前工匠站只会看到前体物品。
        tungstenCast(consumer, "ingot", 1, new ItemStack(TFItems.TUNGSTEN_STEEL_PRECURSOR_INGOT));
        tungstenPart(consumer, TinkerToolParts.toolHandle.get(), 1);
        tungstenPart(consumer, TinkerToolParts.toolBinding.get(), 1);
        tungstenPart(consumer, TinkerToolParts.smallBlade.get(), 2);
        tungstenPart(consumer, TinkerToolParts.smallAxeHead.get(), 2);
        tungstenPart(consumer, TinkerToolParts.adzeHead.get(), 2);
        tungstenPart(consumer, TinkerToolParts.pickHead.get(), 2);
        tungstenPart(consumer, TinkerToolParts.bowLimb.get(), 2);
        tungstenPart(consumer, TinkerToolParts.bowGrip.get(), 2);
        tungstenPart(consumer, TinkerToolParts.repairKit.get(), 2);
        tungstenPart(consumer, TinkerToolParts.toughBinding.get(), 3);
        tungstenPart(consumer, TinkerToolParts.toughHandle.get(), 3);
        tungstenPart(consumer, TinkerToolParts.largePlate.get(), 4);
        tungstenPart(consumer, TinkerToolParts.broadBlade.get(), 8);
        tungstenPart(consumer, TinkerToolParts.broadAxeHead.get(), 8);
        tungstenPart(consumer, TinkerToolParts.hammerHead.get(), 8);

        for (boolean ingot : new boolean[]{false, true})
        {
            var mode = ingot ? HeatingLogic.Mode.ITEM : HeatingLogic.Mode.PRECURSOR;
            var id = location("quenching/smelting/tungsten_steel_" + (ingot ? "ingot" : "part"));
            consumer.accept(new JsonRecipe(id, TFRecipeSerializers.HEATING.get(), json -> {
                json.addProperty("mode", mode.serializedName());
                json.addProperty("output_material", TUNGSTEN_STEEL.toString());
                json.addProperty("cookingtime", 60 * 20);
                if (ingot)
                {
                    json.add("ingredient", Ingredient.of(TFItems.TUNGSTEN_STEEL_PRECURSOR_INGOT).toJson());
                    JsonObject result = new JsonObject();
                    result.addProperty("item", location("tungsten_steel_ingot").toString());
                    json.add("result", result);
                }
            }));
        }
    }

    private void tungstenPart(Consumer<FinishedRecipe> consumer, IMaterialItem part, int units)
    {
        ItemStack result = part.setMaterialForced(new ItemStack(part.asItem()), TUNGSTEN_STEEL);
        String name = Objects.requireNonNull(ForgeRegistries.ITEMS.getKey(result.getItem())).getPath();
        tungstenCast(consumer, name, units, PrecursorPartItem.create(result, TUNGSTEN_STEEL_PRECURSOR));
    }

    private void tungstenCast(Consumer<FinishedRecipe> consumer, String name, int units, ItemStack output)
    {
        for (boolean singleUse : new boolean[]{false, true})
        {
            String cast = "casts/" + (singleUse ? "single_use/" : "multi_use/") + name;
            ItemCastingRecipeBuilder.tableRecipe(ItemOutput.fromStack(output))
                    .setFluidAndTime(TFFluids.MOLTEN_TUNGSTEN_STEEL, units * FluidValues.INGOT)
                    .setCast(ItemTags.create(new ResourceLocation("tconstruct", cast)), singleUse)
                    .save(consumer, location("quenching/casting/tungsten_steel/" + name + (singleUse ? "_sand" : "_gold")));
        }
    }

    private void precursorCasting(Consumer<FinishedRecipe> consumer, String name, FluidIngredient fluid, int amountPerUnit, int temperature,
                                  MaterialVariantId input, MaterialVariantId output, MaterialVariantId display)
    {
        consumer.accept(new JsonRecipe(location("quenching/casting/" + name), TFRecipeSerializers.PRECURSOR_CASTING.get(), json -> {
            json.add("fluid", FluidIngredient.LOADABLE.serialize(fluid));
            json.addProperty("amount_per_unit", amountPerUnit);
            json.addProperty("temperature", temperature);
            json.addProperty("input", input.toString());
            json.addProperty("output", output.toString());
            json.addProperty("display", display.toString());
        }));
    }

    private void heatItem(Consumer<FinishedRecipe> consumer, RecipeSerializer<?> serializer, String name, Ingredient input, Item result)
    {
        consumer.accept(new JsonRecipe(location(name), serializer, json -> {
            json.addProperty("mode", HeatingLogic.Mode.ITEM.serializedName());
            json.add("ingredient", input.toJson());
            JsonObject resultJson = new JsonObject();
            resultJson.addProperty("item", Objects.requireNonNull(ForgeRegistries.ITEMS.getKey(result)).toString());
            json.add("result", resultJson);
        }));
    }

    private void heatMaterial(Consumer<FinishedRecipe> consumer, RecipeSerializer<?> serializer, String name, MaterialId input, MaterialId output)
    {
        consumer.accept(new JsonRecipe(location(name), serializer, json -> {
            json.addProperty("mode", HeatingLogic.Mode.MATERIAL.serializedName());
            json.addProperty("input_material", input.toString());
            json.addProperty("output_material", output.toString());
        }));
    }
}
