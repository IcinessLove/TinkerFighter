package com.diacletia.tinkerfighter.data.tag;

import com.diacletia.tinkerfighter.TinkerFighter;
import com.diacletia.tinkerfighter.registry.TFBlocks;
import com.diacletia.tinkerfighter.registry.TFItems;
import com.diacletia.tinkerfighter.registry.TFOres;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.common.Tags;
import net.minecraftforge.common.data.BlockTagsProvider;
import net.minecraftforge.common.data.ExistingFileHelper;
import slimeknights.mantle.registration.object.MetalItemObject;

import javax.annotation.Nullable;
import java.util.concurrent.CompletableFuture;

public class TFBlockTagProvider extends BlockTagsProvider
{
    public TFBlockTagProvider(PackOutput output, CompletableFuture<HolderLookup.Provider> lookupProvider, @Nullable ExistingFileHelper existingFileHelper)
    {
        super(output, lookupProvider, TinkerFighter.MOD_ID, existingFileHelper);
    }

    public static TagKey<Block> forge(String path)
    {
        return BlockTags.create(new ResourceLocation("forge", path));
    }

    @Override
    protected void addTags(HolderLookup.Provider provider)
    {
        for (MetalItemObject metal : new MetalItemObject[] {TFItems.WITHERED, TFItems.XENO_BRONZE, TFItems.CLAY_COATED_STEEL,
                TFItems.HIGH_CARBON_STEEL, TFItems.HIGH_SPEED_STEEL, TFItems.TUNGSTEN_STEEL, TFItems.SONIC_STEEL,
                TFItems.BRASS, TFItems.SOUL_GOLD, TFItems.EMPEROR_SLIME})
        {
            tag(metal.getBlockTag()).add(metal.get());
            tag(Tags.Blocks.STORAGE_BLOCKS).addTag(metal.getBlockTag());
            tag(BlockTags.MINEABLE_WITH_PICKAXE).add(metal.get());
            tag(BlockTags.NEEDS_IRON_TOOL).add(metal.get());
            tag(BlockTags.BEACON_BASE_BLOCKS).add(metal.get());
        }
        TagKey<Block> carborundum = forge("storage_blocks/carborundum");
        tag(carborundum).add(TFItems.CARBORUNDUM_BLOCK.get());
        tag(Tags.Blocks.STORAGE_BLOCKS).addTag(carborundum);
        tag(BlockTags.MINEABLE_WITH_PICKAXE).add(TFItems.CARBORUNDUM_BLOCK.get());
        tag(BlockTags.NEEDS_DIAMOND_TOOL).add(TFItems.CARBORUNDUM_BLOCK.get());
        tag(BlockTags.BEACON_BASE_BLOCKS).add(TFItems.CARBORUNDUM_BLOCK.get());

        tag(BlockTags.MINEABLE_WITH_AXE).add(TFItems.JIZHU_BLOCK.get(), TFItems.SOULWOOD_PLANKS.get(), TFBlocks.RESIN_COLLECTOR.get(),
                TFItems.GLUED_PLANKS.get(), TFItems.RESIN_PLANKS.get(), TFItems.INDUCED_PLANKS.get());

        // 矿床：锡锌铅镍块；铅锌砂岩矿要石镐（和铜矿一样），重砂、红土用铲子
        for (MetalItemObject metal : TFOres.METALS)
        {
            tag(metal.getBlockTag()).add(metal.get());
            tag(Tags.Blocks.STORAGE_BLOCKS).addTag(metal.getBlockTag());
            tag(BlockTags.MINEABLE_WITH_PICKAXE).add(metal.get());
            tag(BlockTags.NEEDS_STONE_TOOL).add(metal.get());
        }
        tag(BlockTags.MINEABLE_WITH_PICKAXE).add(TFOres.LEAD_ZINC_SANDSTONE_ORE.get(), TFOres.LEAD_ZINC_RED_SANDSTONE_ORE.get());
        tag(BlockTags.NEEDS_STONE_TOOL).add(TFOres.LEAD_ZINC_SANDSTONE_ORE.get(), TFOres.LEAD_ZINC_RED_SANDSTONE_ORE.get());
        tag(BlockTags.MINEABLE_WITH_SHOVEL).add(TFOres.TIN_HEAVY_SAND.get(), TFOres.NICKEL_LATERITE.get());

        // 灾变的黑钢块（可选）
        tag(forge("storage_blocks/black_steel")).addOptional(new ResourceLocation("cataclysm", "black_steel_block"));
    }
}
