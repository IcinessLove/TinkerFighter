package com.diacletia.tinkerfighter.registry;

import com.diacletia.tinkerfighter.TinkerFighter;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.pathfinder.BlockPathTypes;
import net.minecraftforge.common.SoundActions;
import net.minecraftforge.fluids.FluidType;
import net.minecraftforge.fluids.ForgeFlowingFluid;
import slimeknights.mantle.registration.object.FlowingFluidObject;

import java.util.List;

import static com.diacletia.tinkerfighter.registry.TFRegisters.FLUIDS;

/**
 * 流体。匠魂约定：配方温度 = 流体温度 - 300，所以这里的温度都比设计稿的"熔化温度"高 300。
 */
public final class TFFluids
{
    /** 液化凋零：1300 度熔化凋零骷髅头得到，视为黏液 */
    public static final FlowingFluidObject<ForgeFlowingFluid> LIQUID_WITHER = FLUIDS.register("liquid_wither")
            .type(cool("liquid_wither").temperature(1600).density(1600).viscosity(1600))
            .bucket().block(MapColor.COLOR_BLACK, 0).commonTag().flowing();
    /** 乳漆：大地黏液 + 牛奶 1:1，350 度 */
    public static final FlowingFluidObject<ForgeFlowingFluid> MILK_LACQUER = FLUIDS.register("milk_lacquer")
            .type(cool("milk_lacquer").temperature(650).density(1400).viscosity(2400))
            .bucket().block(MapColor.TERRACOTTA_RED, 0).commonTag().flowing();

    /** 松脂：树脂采集器从活云杉采集，琥珀色，常温 */
    public static final FlowingFluidObject<ForgeFlowingFluid> PINE_RESIN = FLUIDS.register("pine_resin")
            .type(cool("pine_resin").temperature(300).density(1100).viscosity(3000))
            .bucket().block(MapColor.COLOR_ORANGE, 0).commonTag().flowing();
    /** 金合欢胶：树脂采集器从活金合欢采集，浅黄色，常温 */
    public static final FlowingFluidObject<ForgeFlowingFluid> ACACIA_GUM = FLUIDS.register("acacia_gum")
            .type(cool("acacia_gum").temperature(300).density(1100).viscosity(2500))
            .bucket().block(MapColor.COLOR_YELLOW, 0).commonTag().flowing();

    public static final FlowingFluidObject<ForgeFlowingFluid> MOLTEN_WITHERED = molten("molten_withered", 1800, MapColor.COLOR_BLACK);
    public static final FlowingFluidObject<ForgeFlowingFluid> MOLTEN_XENO_BRONZE = molten("molten_xeno_bronze", 1450, MapColor.COLOR_PURPLE);
    public static final FlowingFluidObject<ForgeFlowingFluid> MOLTEN_CARBORUNDUM = molten("molten_carborundum", 1750, MapColor.COLOR_GREEN);
    public static final FlowingFluidObject<ForgeFlowingFluid> MOLTEN_CLAY_COATED_STEEL = molten("molten_clay_coated_steel", 1300, MapColor.TERRACOTTA_GRAY);
    public static final FlowingFluidObject<ForgeFlowingFluid> MOLTEN_HIGH_CARBON_STEEL = molten("molten_high_carbon_steel", 1550, MapColor.COLOR_GRAY);
    public static final FlowingFluidObject<ForgeFlowingFluid> MOLTEN_EMPEROR_SLIME = molten("molten_emperor_slime", 1500, MapColor.COLOR_PURPLE);
    public static final FlowingFluidObject<ForgeFlowingFluid> MOLTEN_HIGH_SPEED_STEEL = molten("molten_high_speed_steel", 1700, MapColor.COLOR_LIGHT_BLUE);
    public static final FlowingFluidObject<ForgeFlowingFluid> MOLTEN_TUNGSTEN_STEEL = molten("molten_tungsten_steel", 1500, MapColor.COLOR_GRAY);
    /** 声波钢：1000 度熔融 */
    public static final FlowingFluidObject<ForgeFlowingFluid> MOLTEN_SONIC_STEEL = molten("molten_sonic_steel", 1300, MapColor.COLOR_CYAN);
    /** 黑钢：950 度熔融 */
    public static final FlowingFluidObject<ForgeFlowingFluid> MOLTEN_BLACK_STEEL = molten("molten_black_steel", 1250, MapColor.COLOR_BLACK);

    /** 粘稠灵魂：液态灵魂 1000 + 毒液 100 + 焦黑熔石 1000 → 1000，700 度合金；视为黏液，浇黏液盔甲每份 250mB */
    public static final FlowingFluidObject<ForgeFlowingFluid> VISCOUS_SOUL = FLUIDS.register("viscous_soul")
            .type(cool("viscous_soul").temperature(1000).density(2500).viscosity(4000))
            .bucket().block(MapColor.COLOR_BROWN, 0).commonTag().flowing();
    /** 熔融哭泣黑曜石：1450 度熔化哭泣黑曜石，每块 1000mB */
    public static final FlowingFluidObject<ForgeFlowingFluid> MOLTEN_CRYING_OBSIDIAN = molten("molten_crying_obsidian", 1750, MapColor.COLOR_PURPLE);

    /** 熔融硬玉：烈焰血 + 熔融绿宝石 1470 度合金；浇铸部件时每份 100mB */
    public static final FlowingFluidObject<ForgeFlowingFluid> MOLTEN_JADEITE = molten("molten_jadeite", 1770, MapColor.EMERALD);
    /** 熔融灵魂金：熔融金 90 + 焦黑石 250 + 毒液 50 → 180，800 度合金 */
    public static final FlowingFluidObject<ForgeFlowingFluid> MOLTEN_SOUL_GOLD = molten("molten_soul_gold", 1100, MapColor.GOLD);

    /** 熔融金属（有桶、forge:molten_xxx 标签），用于熔化/浇铸/提示框 */
    public static final List<FlowingFluidObject<ForgeFlowingFluid>> MOLTEN_METALS = List.of(
            MOLTEN_WITHERED, MOLTEN_XENO_BRONZE, MOLTEN_CLAY_COATED_STEEL, MOLTEN_HIGH_CARBON_STEEL,
            MOLTEN_HIGH_SPEED_STEEL, MOLTEN_TUNGSTEN_STEEL, MOLTEN_SONIC_STEEL, MOLTEN_BLACK_STEEL,
            MOLTEN_SOUL_GOLD, MOLTEN_EMPEROR_SLIME);

    private TFFluids() {}

    static void init() {}

    private static FlowingFluidObject<ForgeFlowingFluid> molten(String name, int temperature, MapColor color)
    {
        return FLUIDS.register(name)
                .levelDecreasePerBlock(3).slopeFindDistance(3).tickRate(30)
                .type(hot(name).temperature(temperature).lightLevel(12))
                .burningBlock(color, 12, 10, 6f)
                .bucket().commonTag().flowing();
    }

    private static FluidType.Properties hot(String name)
    {
        return FluidType.Properties.create().density(2000).viscosity(10000).temperature(1000)
                .descriptionId(TinkerFighter.makeDescriptionId("fluid", name))
                .sound(SoundActions.BUCKET_FILL, SoundEvents.BUCKET_FILL_LAVA)
                .sound(SoundActions.BUCKET_EMPTY, SoundEvents.BUCKET_EMPTY_LAVA)
                .motionScale(0.0023333333333333335D)
                .canSwim(false).canDrown(false)
                .pathType(BlockPathTypes.LAVA).adjacentPathType(null);
    }

    private static FluidType.Properties cool(String name)
    {
        return FluidType.Properties.create()
                .descriptionId(TinkerFighter.makeDescriptionId("fluid", name))
                .sound(SoundActions.BUCKET_FILL, SoundEvents.BUCKET_FILL)
                .sound(SoundActions.BUCKET_EMPTY, SoundEvents.BUCKET_EMPTY);
    }
}
