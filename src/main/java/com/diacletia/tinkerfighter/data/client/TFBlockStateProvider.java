package com.diacletia.tinkerfighter.data.client;

import com.diacletia.tinkerfighter.TinkerFighter;
import com.diacletia.tinkerfighter.registry.TFFluids;
import com.diacletia.tinkerfighter.registry.TFItems;
import com.diacletia.tinkerfighter.registry.TFOres;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.client.model.generators.BlockStateProvider;
import net.minecraftforge.client.model.generators.ModelFile;
import net.minecraft.server.packs.PackType;
import net.minecraftforge.common.data.ExistingFileHelper;
import net.minecraftforge.registries.ForgeRegistries;
import slimeknights.mantle.registration.object.FlowingFluidObject;

import java.util.Objects;

/** 方块状态与模型。贴图是匠魂 block/storage/fallback 用各材料调色板染色后的结果 */
public class TFBlockStateProvider extends BlockStateProvider
{
    private final ExistingFileHelper existingFileHelper;

    public TFBlockStateProvider(PackOutput output, ExistingFileHelper existingFileHelper)
    {
        super(output, TinkerFighter.MOD_ID, existingFileHelper);
        this.existingFileHelper = existingFileHelper;
    }

    @Override
    protected void registerStatesAndModels()
    {
        storage(TFItems.WITHERED.get(), "withered");
        storage(TFItems.XENO_BRONZE.get(), "xeno_bronze");
        storage(TFItems.EMPEROR_SLIME.get(), "emperor_slime");
        storage(TFItems.CLAY_COATED_STEEL.get(), "clay_coated_steel");
        storage(TFItems.HIGH_CARBON_STEEL.get(), "high_carbon_steel");
        storage(TFItems.HIGH_SPEED_STEEL.get(), "high_speed_steel");
        storage(TFItems.TUNGSTEN_STEEL.get(), "tungsten_steel");
        storage(TFItems.SONIC_STEEL.get(), "sonic_steel");
        storage(TFItems.BRASS.get(), "brass");
        storage(TFItems.SOUL_GOLD.get(), "soul_gold");
        storage(TFItems.CARBORUNDUM_BLOCK.get(), "carborundum");
        lacquered(TFItems.JIZHU_BLOCK.get(), "jizhu");
        planks(TFItems.SOULWOOD_PLANKS.get(), "soulwood");
        planks(TFItems.GLUED_PLANKS.get(), "glued_wood");
        planks(TFItems.RESIN_PLANKS.get(), "resin_wood");
        planks(TFItems.INDUCED_PLANKS.get(), "induced_wood");

        // 矿床：金属块、矿石（砂岩矿石按砂岩的顶 / 侧 / 底面）
        storage(TFOres.TIN.get(), "tin");
        storage(TFOres.ZINC.get(), "zinc");
        storage(TFOres.LEAD.get(), "lead");
        storage(TFOres.NICKEL.get(), "nickel");
        sandstoneOre(TFOres.LEAD_ZINC_SANDSTONE_ORE.get());
        sandstoneOre(TFOres.LEAD_ZINC_RED_SANDSTONE_ORE.get());
        simpleBlockWithItem(TFOres.TIN_HEAVY_SAND.get(), cubeAll(TFOres.TIN_HEAVY_SAND.get()));
        simpleBlockWithItem(TFOres.NICKEL_LATERITE.get(), cubeAll(TFOres.NICKEL_LATERITE.get()));

        ModelFile fluidModel = models().getExistingFile(new ResourceLocation("tconstruct", "block/fluid"));
        for (FlowingFluidObject<?> fluid : TFFluids.MOLTEN_METALS)
        {
            simpleBlock(fluid.getBlock(), fluidModel);
        }
        simpleBlock(TFFluids.MOLTEN_CARBORUNDUM.getBlock(), fluidModel);
        simpleBlock(TFFluids.MOLTEN_JADEITE.getBlock(), fluidModel);
        simpleBlock(TFFluids.LIQUID_WITHER.getBlock(), fluidModel);
        simpleBlock(TFFluids.MILK_LACQUER.getBlock(), fluidModel);
        simpleBlock(TFFluids.VISCOUS_SOUL.getBlock(), fluidModel);
        simpleBlock(TFFluids.MOLTEN_CRYING_OBSIDIAN.getBlock(), fluidModel);
        simpleBlock(TFFluids.PINE_RESIN.getBlock(), fluidModel);
        simpleBlock(TFFluids.ACACIA_GUM.getBlock(), fluidModel);
    }

    /** 砂岩矿石：侧面 / 顶面 / 底面各一张手绘贴图 */
    private void sandstoneOre(Block block)
    {
        String name = Objects.requireNonNull(ForgeRegistries.BLOCKS.getKey(block)).getPath();
        ResourceLocation base = TinkerFighter.getResource("block/" + name);
        simpleBlockWithItem(block, models().cubeBottomTop(name, base, base.withSuffix("_bottom"), base.withSuffix("_top")));
    }

    /** 竹漆复合方块：柱状模型，侧面和端面分别用各自的贴图 */
    private void lacquered(Block block, String material)
    {
        String name = Objects.requireNonNull(ForgeRegistries.BLOCKS.getKey(block)).getPath();
        String suffix = "_" + TinkerFighter.MOD_ID + "_" + material;
        ResourceLocation side = TinkerFighter.getResource("block/generator/jizhu_side" + suffix);
        ResourceLocation end = TinkerFighter.getResource("block/generator/jizhu_end" + suffix);
        existingFileHelper.trackGenerated(side, PackType.CLIENT_RESOURCES, ".png", "textures");
        existingFileHelper.trackGenerated(end, PackType.CLIENT_RESOURCES, ".png", "textures");
        simpleBlockWithItem(block, models().cubeColumn(name, side, end));
    }

    /** 木板：六面同一张由灰度底图生成的贴图 */
    private void planks(Block block, String material)
    {
        String name = Objects.requireNonNull(ForgeRegistries.BLOCKS.getKey(block)).getPath();
        ResourceLocation texture = TinkerFighter.getResource("block/generator/planks_" + TinkerFighter.MOD_ID + "_" + material);
        existingFileHelper.trackGenerated(texture, PackType.CLIENT_RESOURCES, ".png", "textures");
        simpleBlockWithItem(block, models().cubeAll(name, texture));
    }

    private void storage(Block block, String material)
    {
        String name = Objects.requireNonNull(ForgeRegistries.BLOCKS.getKey(block)).getPath();
        ResourceLocation texture = new ResourceLocation("tconstruct", "block/storage/fallback_" + TinkerFighter.MOD_ID + "_" + material);
        // 匠魂的贴图生成器不会登记生成的文件，这里手动登记，避免模型校验报"贴图不存在"
        existingFileHelper.trackGenerated(texture, PackType.CLIENT_RESOURCES, ".png", "textures");
        simpleBlockWithItem(block, models().cubeAll(name, texture));
    }
}
