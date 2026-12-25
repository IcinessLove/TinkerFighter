package com.diacletia.tinkerfighter.data.client;

import com.diacletia.tinkerfighter.TinkerFighter;
import com.diacletia.tinkerfighter.registry.TFFluids;
import com.diacletia.tinkerfighter.registry.TFItems;
import com.diacletia.tinkerfighter.registry.TFOres;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraftforge.client.model.generators.ItemModelProvider;
import net.minecraftforge.client.model.generators.ModelFile;
import net.minecraftforge.client.model.generators.loaders.DynamicFluidContainerModelBuilder;
import net.minecraftforge.common.data.ExistingFileHelper;
import net.minecraftforge.registries.ForgeRegistries;
import slimeknights.mantle.registration.object.FluidObject;
import slimeknights.mantle.registration.object.MetalItemObject;

import java.util.Objects;

/** 物品模型；贴图全部来自匠魂底图 + 材料调色板的生成结果 */
public class TFItemModelProvider extends ItemModelProvider
{
    private static final String MOD = TinkerFighter.MOD_ID;

    public TFItemModelProvider(PackOutput output, ExistingFileHelper existingFileHelper)
    {
        super(output, MOD, existingFileHelper);
    }

    @Override
    protected void registerModels()
    {
        metal(TFItems.WITHERED, "withered");
        metal(TFItems.XENO_BRONZE, "xeno_bronze");
        metal(TFItems.EMPEROR_SLIME, "emperor_slime");
        metal(TFItems.CLAY_COATED_STEEL, "clay_coated_steel");
        metal(TFItems.HIGH_CARBON_STEEL, "high_carbon_steel");
        metal(TFItems.HIGH_SPEED_STEEL, "high_speed_steel");
        metal(TFItems.TUNGSTEN_STEEL, "tungsten_steel");
        metal(TFItems.SONIC_STEEL, "sonic_steel");
        metal(TFItems.BRASS, "brass");
        metal(TFItems.SOUL_GOLD, "soul_gold");
        metal(TFOres.TIN, "tin");
        metal(TFOres.ZINC, "zinc");
        metal(TFOres.LEAD, "lead");
        metal(TFOres.NICKEL, "nickel");
        for (var item : TFOres.ORE_ITEMS)
        {
            generated(item.get(), new ResourceLocation(MOD, "item/" + name(item.get())));
        }
        generated(TFItems.CARBORUNDUM.get(), new ResourceLocation(MOD, "item/generator/gem_" + MOD + "_carborundum"));
        generated(TFItems.ICE_JADE.get(), new ResourceLocation(MOD, "item/generator/gem_" + MOD + "_ice_jade"));
        generated(TFItems.TOXIC_BONE.get(), new ResourceLocation(MOD, "item/generator/bone_" + MOD + "_toxic_bone"));
        generated(TFItems.ROTTEN_HIDE.get(), new ResourceLocation(MOD, "item/generator/hide_" + MOD + "_rotten_hide"));
        generated(TFItems.GLOW_WOOD.get(), new ResourceLocation(MOD, "item/generator/timber_" + MOD + "_glow_wood"));
        generated(TFItems.PRISMARINE_COPPER_INGOT.get(), ingot("prismarine_copper"));
        generated(TFItems.JINGLIULI_INGOT.get(), ingot("jingliuli"));
        for (var inscription : com.diacletia.tinkerfighter.library.Inscription.values())
        {
            ResourceLocation sandCast = new ResourceLocation(MOD, "item/inscribed_sand_cast_" + inscription.getName());
            generated(TFItems.INSCRIBED_SAND_CASTS.get(inscription).get(), sandCast);
            generated(TFItems.INSCRIBED_RED_SAND_CASTS.get(inscription).get(), sandCast);
            generated(TFItems.INSCRIBED_BRONZE_INGOTS.get(inscription).get(), ingot("inscribed_bronze_" + inscription.getName()));
        }
        generated(TFItems.FERN_BUNDLE_PRECURSOR.get(), new ResourceLocation(MOD, "item/fern_bundle_precursor"));
        generated(TFItems.FERN_BUNDLE.get(), new ResourceLocation(MOD, "item/fern_bundle"));
        generated(TFItems.GRASS_ROPE.get(), rope("grass"));
        generated(TFItems.EARTH_GRASS_ROPE.get(), rope("earth_grass_rope"));
        generated(TFItems.SKY_GRASS_ROPE.get(), rope("sky_grass_rope"));
        generated(TFItems.ICHOR_GRASS_ROPE.get(), rope("ichor_grass_rope"));
        generated(TFItems.ENDER_GRASS_ROPE.get(), rope("ender_grass_rope"));
        generated(TFItems.PINE_RESIN_BALL.get(), slimeball("pine_resin"));
        generated(TFItems.ACACIA_GUM_BALL.get(), slimeball("acacia_gum"));
        generated(TFItems.LIQUID_WITHER_BALL.get(), slimeball("liquid_wither"));
        generated(TFItems.VISCOUS_SOUL_BALL.get(), slimeball("viscous_soul"));
        generated(TFItems.UNHEATED_CLAY_COATED_STEEL_INGOT.get(), ingot("clay_coated_steel_unheated"));
        generated(TFItems.HIGH_SPEED_STEEL_PRECURSOR_INGOT.get(), ingot("high_speed_steel_precursor"));
        generated(TFItems.TUNGSTEN_STEEL_PRECURSOR_INGOT.get(), ingot("tungsten_steel_precursor"));
        generated(TFItems.POWDER_SNOW_BOTTLE.get(), new ResourceLocation(MOD, "item/powder_snow_bottle"));
        // 运行时会被代理模型替换，这里只是占位
        generated(TFItems.HOT_ITEM.get(), new ResourceLocation("tconstruct", "item/tool/parts/ingot"));
        generated(TFItems.PRECURSOR_PART.get(), new ResourceLocation("tconstruct", "item/tool/parts/ingot"));

        for (FluidObject<?> fluid : TFFluids.MOLTEN_METALS)
        {
            bucket(fluid);
        }
        bucket(TFFluids.MOLTEN_CARBORUNDUM);
        bucket(TFFluids.MOLTEN_JADEITE);
        bucket(TFFluids.LIQUID_WITHER);
        bucket(TFFluids.MILK_LACQUER);
        bucket(TFFluids.VISCOUS_SOUL);
        bucket(TFFluids.MOLTEN_CRYING_OBSIDIAN);
        bucket(TFFluids.PINE_RESIN);
        bucket(TFFluids.ACACIA_GUM);
    }

    private static ResourceLocation ingot(String material)
    {
        return new ResourceLocation("tconstruct", "item/tool/parts/ingot_" + MOD + "_" + material);
    }

    private static ResourceLocation rope(String material)
    {
        return new ResourceLocation(MOD, "item/generator/rope_" + MOD + "_" + material);
    }

    private static ResourceLocation slimeball(String palette)
    {
        return new ResourceLocation(MOD, "item/generator/slimeball_" + MOD + "_" + palette);
    }

    private void metal(MetalItemObject metal, String material)
    {
        generated(metal.getIngot(), ingot(material));
        generated(metal.getNugget(), new ResourceLocation(MOD, "item/generator/nugget_" + MOD + "_" + material));
    }

    private void generated(Item item, ResourceLocation texture)
    {
        // 贴图由匠魂的生成器产出但不会自动登记，这里手动登记（对已存在的贴图无副作用）
        existingFileHelper.trackGenerated(texture, TEXTURE);
        getBuilder(name(item)).parent(new ModelFile.UncheckedModelFile("item/generated")).texture("layer0", texture);
    }

    private void bucket(FluidObject<?> fluid)
    {
        getBuilder(name(fluid.asItem()))
                .parent(new ModelFile.UncheckedModelFile("forge:item/bucket_drip"))
                .customLoader(DynamicFluidContainerModelBuilder::begin)
                .fluid(fluid.get());
    }

    private static String name(Item item)
    {
        return Objects.requireNonNull(ForgeRegistries.ITEMS.getKey(item)).getPath();
    }
}
