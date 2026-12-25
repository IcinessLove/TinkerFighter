package com.diacletia.tinkerfighter.registry;

import com.diacletia.tinkerfighter.TinkerFighter;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.RegistryObject;
import slimeknights.mantle.registration.object.MetalItemObject;

import static com.diacletia.tinkerfighter.registry.TFRegisters.CREATIVE_TABS;

/** 创造标签页。用本模组材料做的匠魂部件/工具会自动出现在匠魂自己的标签页里 */
public final class TFCreativeTabs
{
    public static final RegistryObject<CreativeModeTab> MAIN = CREATIVE_TABS.register("main", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup." + TinkerFighter.MOD_ID))
            .icon(() -> new ItemStack(TFItems.HIGH_SPEED_STEEL.getIngot()))
            .displayItems((params, output) -> {
                for (MetalItemObject metal : new MetalItemObject[] {TFItems.WITHERED, TFItems.XENO_BRONZE, TFItems.CLAY_COATED_STEEL,
                        TFItems.HIGH_CARBON_STEEL, TFItems.HIGH_SPEED_STEEL, TFItems.TUNGSTEN_STEEL, TFItems.SONIC_STEEL,
                        TFItems.BRASS, TFItems.SOUL_GOLD, TFItems.EMPEROR_SLIME})
                {
                    output.accept(metal.getIngot());
                    output.accept(metal.getNugget());
                    output.accept(metal.get());
                }
                // 矿床：矿石、选矿中间产物、四种金属
                TFOres.ORE_BLOCKS.forEach(output::accept);
                TFOres.ORE_ITEMS.forEach(output::accept);
                for (MetalItemObject metal : TFOres.METALS)
                {
                    output.accept(metal.getIngot());
                    output.accept(metal.getNugget());
                    output.accept(metal.get());
                }
                output.accept(TFBlocks.RESIN_COLLECTOR);
                output.accept(TFItems.GLUED_PLANKS);
                output.accept(TFItems.RESIN_PLANKS);
                output.accept(TFItems.INDUCED_PLANKS);
                output.accept(TFItems.FERN_BUNDLE_PRECURSOR);
                output.accept(TFItems.FERN_BUNDLE);
                output.accept(TFFluids.PINE_RESIN);
                output.accept(TFFluids.ACACIA_GUM);
                output.accept(TFItems.PINE_RESIN_BALL);
                output.accept(TFItems.ACACIA_GUM_BALL);
                for (var inscription : com.diacletia.tinkerfighter.library.Inscription.values())
                {
                    output.accept(TFItems.INSCRIBED_SAND_CASTS.get(inscription));
                    output.accept(TFItems.INSCRIBED_RED_SAND_CASTS.get(inscription));
                    output.accept(TFItems.INSCRIBED_BRONZE_INGOTS.get(inscription));
                }
                output.accept(TFItems.ICE_JADE);
                output.accept(TFItems.ANCIENT_HIDE);
                output.accept(TFItems.ROTTEN_HIDE);
                output.accept(TFItems.PRISMARINE_COPPER_INGOT);
                output.accept(TFItems.GLOW_WOOD);
                output.accept(TFItems.TOXIC_BONE);
                output.accept(TFItems.JINGLIULI_INGOT);
                output.accept(TFItems.CARBORUNDUM);
                output.accept(TFItems.CARBORUNDUM_BLOCK);
                output.accept(TFItems.JIZHU_BLOCK);
                output.accept(TFItems.SOULWOOD_PLANKS);
                output.accept(TFItems.SILK_WRAPPED_JEWEL);
                output.accept(TFItems.GRASS_ROPE);
                output.accept(TFItems.EARTH_GRASS_ROPE);
                output.accept(TFItems.SKY_GRASS_ROPE);
                output.accept(TFItems.ICHOR_GRASS_ROPE);
                output.accept(TFItems.ENDER_GRASS_ROPE);
                output.accept(TFItems.UNHEATED_CLAY_COATED_STEEL_INGOT);
                output.accept(TFItems.HIGH_SPEED_STEEL_PRECURSOR_INGOT);
                output.accept(TFItems.TUNGSTEN_STEEL_PRECURSOR_INGOT);
                output.accept(TFItems.POWDER_SNOW_BOTTLE);
                output.accept(TFFluids.LIQUID_WITHER);
                output.accept(TFItems.LIQUID_WITHER_BALL);
                output.accept(TFFluids.MILK_LACQUER);
                output.accept(TFFluids.VISCOUS_SOUL);
                output.accept(TFItems.VISCOUS_SOUL_BALL);
                output.accept(TFFluids.MOLTEN_CRYING_OBSIDIAN);
                output.accept(TFFluids.MOLTEN_CARBORUNDUM);
                output.accept(TFFluids.MOLTEN_JADEITE);
                TFFluids.MOLTEN_METALS.forEach(output::accept);
            })
            .build());

    private TFCreativeTabs() {}

    static void init() {}
}
