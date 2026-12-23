package com.diacletia.tinkerfighter.data;

import com.diacletia.tinkerfighter.TinkerFighter;
import com.diacletia.tinkerfighter.registry.TFBlocks;
import com.diacletia.tinkerfighter.registry.TFItems;
import com.diacletia.tinkerfighter.registry.TFOres;
import net.minecraft.data.loot.BlockLootSubProvider;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.registries.ForgeRegistries;
import slimeknights.mantle.registration.object.MetalItemObject;

import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/** 方块掉落：全部掉落自身 */
public class TFBlockLootProvider extends BlockLootSubProvider
{
    public TFBlockLootProvider()
    {
        super(Set.of(), FeatureFlags.REGISTRY.allFlags());
    }

    @Override
    protected void generate()
    {
        for (MetalItemObject metal : new MetalItemObject[] {TFItems.WITHERED, TFItems.XENO_BRONZE, TFItems.CLAY_COATED_STEEL,
                TFItems.HIGH_CARBON_STEEL, TFItems.HIGH_SPEED_STEEL, TFItems.TUNGSTEN_STEEL, TFItems.SONIC_STEEL,
                TFItems.BRASS, TFItems.SOUL_GOLD, TFItems.EMPEROR_SLIME})
        {
            dropSelf(metal.get());
        }
        dropSelf(TFItems.CARBORUNDUM_BLOCK.get());
        dropSelf(TFItems.JIZHU_BLOCK.get());
        dropSelf(TFItems.SOULWOOD_PLANKS.get());
        dropSelf(TFItems.GLUED_PLANKS.get());
        dropSelf(TFItems.RESIN_PLANKS.get());
        dropSelf(TFItems.INDUCED_PLANKS.get());

        for (MetalItemObject metal : TFOres.METALS)
        {
            dropSelf(metal.get());
        }
        // 粗铅锌矿、粗镍红土和原版矿石一样受时运影响，精准采集掉矿石方块本身；含锡重砂挖出来就是它自己
        add(TFOres.LEAD_ZINC_SANDSTONE_ORE.get(), block -> createOreDrop(block, TFOres.RAW_LEAD_ZINC.get()));
        add(TFOres.LEAD_ZINC_RED_SANDSTONE_ORE.get(), block -> createOreDrop(block, TFOres.RAW_LEAD_ZINC.get()));
        add(TFOres.NICKEL_LATERITE.get(), block -> createOreDrop(block, TFOres.RAW_NICKEL_LATERITE.get()));
        dropSelf(TFOres.TIN_HEAVY_SAND.get());
        dropSelf(TFBlocks.RESIN_COLLECTOR.get());
    }

    @Override
    protected Iterable<Block> getKnownBlocks()
    {
        // 只统计有掉落的方块（流体方块不需要掉落表）
        return ForgeRegistries.BLOCKS.getValues().stream()
                .filter(block -> TinkerFighter.MOD_ID.equals(Objects.requireNonNull(ForgeRegistries.BLOCKS.getKey(block)).getNamespace()))
                .filter(block -> block.asItem() != net.minecraft.world.item.Items.AIR)
                .collect(Collectors.toList());
    }
}
