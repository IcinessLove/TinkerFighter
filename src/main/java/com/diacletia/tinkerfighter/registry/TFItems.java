package com.diacletia.tinkerfighter.registry;

import com.diacletia.tinkerfighter.content.item.HotItem;
import com.diacletia.tinkerfighter.content.item.PrecursorPartItem;
import com.diacletia.tinkerfighter.library.Inscription;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import slimeknights.mantle.registration.object.ItemObject;
import slimeknights.mantle.registration.object.MetalItemObject;

import java.util.EnumMap;
import java.util.Map;
import java.util.function.Function;

import static com.diacletia.tinkerfighter.registry.TFRegisters.BLOCKS;
import static com.diacletia.tinkerfighter.registry.TFRegisters.ITEMS;

/** 物品与方块 */
public final class TFItems
{
    private static final Item.Properties PROPS = new Item.Properties();
    private static final Function<Block, ? extends BlockItem> BLOCK_ITEM = block -> new BlockItem(block, PROPS);

    // 金属：锭 / 粒 / 块，自带 forge:ingots/xxx 等标签键
    public static final MetalItemObject WITHERED = BLOCKS.registerMetal("withered", metal(MapColor.COLOR_BLACK), BLOCK_ITEM, PROPS);
    public static final MetalItemObject XENO_BRONZE = BLOCKS.registerMetal("xeno_bronze", metal(MapColor.COLOR_PURPLE), BLOCK_ITEM, PROPS);
    public static final MetalItemObject CLAY_COATED_STEEL = BLOCKS.registerMetal("clay_coated_steel", metal(MapColor.TERRACOTTA_GRAY), BLOCK_ITEM, PROPS);
    public static final MetalItemObject HIGH_CARBON_STEEL = BLOCKS.registerMetal("high_carbon_steel", metal(MapColor.COLOR_GRAY), BLOCK_ITEM, PROPS);
    public static final MetalItemObject HIGH_SPEED_STEEL = BLOCKS.registerMetal("high_speed_steel", metal(MapColor.COLOR_LIGHT_BLUE), BLOCK_ITEM, PROPS);
    public static final MetalItemObject SONIC_STEEL = BLOCKS.registerMetal("sonic_steel", metal(MapColor.COLOR_CYAN), BLOCK_ITEM, PROPS);
    /** 黄铜：用匠魂自带的熔融黄铜（铜 + 锌，605 度）；有了 forge:ingots/brass，匠魂的黄铜合金和锭 / 粒 / 块熔铸配方就会启用 */
    public static final MetalItemObject BRASS = BLOCKS.registerMetal("brass", metal(MapColor.GOLD), BLOCK_ITEM, PROPS);
    /** 灵魂金：熔融金 + 粘稠灵魂合金 */
    public static final MetalItemObject SOUL_GOLD = BLOCKS.registerMetal("soul_gold", metal(MapColor.GOLD), BLOCK_ITEM, PROPS);

    // 金刚砂：宝石 + 宝石块
    public static final ItemObject<Item> CARBORUNDUM = ITEMS.register("carborundum", PROPS);
    public static final ItemObject<Block> CARBORUNDUM_BLOCK = BLOCKS.register("carborundum_block",
            () -> new Block(metal(MapColor.COLOR_GREEN).sound(SoundType.AMETHYST)), BLOCK_ITEM);

    // 积竹柲块：部件制作台材料，1 块 = 1 份
    public static final ItemObject<Block> JIZHU_BLOCK = BLOCKS.register("jizhu_block",
            () -> new Block(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_RED).instrument(NoteBlockInstrument.BASS)
                    .strength(2.5f, 4.0f).sound(SoundType.BAMBOO_WOOD)), BLOCK_ITEM);

    // 魂灵木板：诡异木板浇 1000mB 熔融哭泣黑曜石，部件制作台材料，1 块 = 1 份
    public static final ItemObject<Block> SOULWOOD_PLANKS = BLOCKS.register("soulwood_planks",
            () -> new Block(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PURPLE).instrument(NoteBlockInstrument.BASS)
                    .strength(2.0f, 3.0f).sound(SoundType.NETHER_WOOD).lightLevel(state -> 4)), BLOCK_ITEM);

    // 胶合木板：木板浇 250mB 金合欢胶；浸脂木板：木板浇 250mB 松脂（部件制作台材料，1 块 = 1 份）
    public static final ItemObject<Block> GLUED_PLANKS = BLOCKS.register("glued_planks",
            () -> new Block(BlockBehaviour.Properties.of().mapColor(MapColor.SAND).instrument(NoteBlockInstrument.BASS)
                    .strength(2.0f, 3.0f).sound(SoundType.WOOD)), BLOCK_ITEM);
    public static final ItemObject<Block> RESIN_PLANKS = BLOCKS.register("resin_planks",
            () -> new Block(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_ORANGE).instrument(NoteBlockInstrument.BASS)
                    .strength(2.0f, 3.0f).sound(SoundType.WOOD)), BLOCK_ITEM);
    /** 诱导木板：木板浇 1000mB 蘑菇汤（部件制作台材料，1 块 = 1 份） */
    public static final ItemObject<Block> INDUCED_PLANKS = BLOCKS.register("induced_planks",
            () -> new Block(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BROWN).instrument(NoteBlockInstrument.BASS)
                    .strength(2.0f, 3.0f).sound(SoundType.WOOD)), BLOCK_ITEM);
    /** 冰玉：铸造盆里放一块浮冰，浇 100mB 熔融绿宝石（部件制作台材料，1 个 = 1 份） */
    public static final ItemObject<Item> ICE_JADE = ITEMS.register("ice_jade", PROPS);
    /** 蕨束前体：2 个蕨 + 1 根木棍无序合成，不可组装；浇 100mB 松脂得到蕨编束 */
    public static final ItemObject<Item> FERN_BUNDLE_PRECURSOR = ITEMS.register("fern_bundle_precursor", PROPS);
    /** 蕨编束：部件制作台材料，1 个 = 1 份 */
    public static final ItemObject<Item> FERN_BUNDLE = ITEMS.register("fern_bundle", PROPS);

    // 铭文青铜：空白沙子 / 红沙铸模用同类任意纹样陶片压印出铭文砂模，浇 90mB 熔融青铜得到对应类别的铭文青铜锭
    public static final Map<Inscription, ItemObject<Item>> INSCRIBED_SAND_CASTS = new EnumMap<>(Inscription.class);
    public static final Map<Inscription, ItemObject<Item>> INSCRIBED_BRONZE_INGOTS = new EnumMap<>(Inscription.class);

    static
    {
        for (Inscription inscription : Inscription.values())
        {
            INSCRIBED_SAND_CASTS.put(inscription, ITEMS.register("inscribed_sand_cast_" + inscription.getName(), PROPS));
            INSCRIBED_BRONZE_INGOTS.put(inscription, ITEMS.register("inscribed_bronze_ingot_" + inscription.getName(), PROPS));
        }
    }

    // 草绳：9 个黏液草丛合成，黏液靴绑带的材料，部件制作台 1 根 = 1 份
    public static final ItemObject<Item> EARTH_GRASS_ROPE = ITEMS.register("earth_grass_rope", PROPS);
    public static final ItemObject<Item> SKY_GRASS_ROPE = ITEMS.register("sky_grass_rope", PROPS);
    public static final ItemObject<Item> ICHOR_GRASS_ROPE = ITEMS.register("ichor_grass_rope", PROPS);
    public static final ItemObject<Item> ENDER_GRASS_ROPE = ITEMS.register("ender_grass_rope", PROPS);

    // 黏液球：每个 = 250mB 对应液体（同匠魂的黏液球），浇铸台不用铸模浇出，熔化回 250mB；挂 forge:slimeball/xxx 和 forge:slimeballs
    public static final ItemObject<Item> PINE_RESIN_BALL = ITEMS.register("pine_resin_ball", PROPS);
    public static final ItemObject<Item> ACACIA_GUM_BALL = ITEMS.register("acacia_gum_ball", PROPS);
    public static final ItemObject<Item> LIQUID_WITHER_BALL = ITEMS.register("liquid_wither_ball", PROPS);
    public static final ItemObject<Item> VISCOUS_SOUL_BALL = ITEMS.register("viscous_soul_ball", PROPS);

    // 淬火流程的中间产物
    /** 待加热的覆土钢锭：铁锭浇熔融黏土 */
    public static final ItemObject<Item> UNHEATED_CLAY_COATED_STEEL_INGOT = ITEMS.register("unheated_clay_coated_steel_ingot", PROPS);
    /** 高速钢前体锭：高碳钢锭浇灵浆 */
    public static final ItemObject<Item> HIGH_SPEED_STEEL_PRECURSOR_INGOT = ITEMS.register("high_speed_steel_precursor_ingot", PROPS);
    /** 热的 xx：熔炉加热后的物品，10 秒后冷却回原物品 */
    public static final ItemObject<HotItem> HOT_ITEM = ITEMS.register("hot_item", () -> new HotItem(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON).fireResistant()));
    /** 前体部件：不可组装，加热淬火后才是真正的部件 */
    public static final ItemObject<PrecursorPartItem> PRECURSOR_PART = ITEMS.register("precursor_part", () -> new PrecursorPartItem(new Item.Properties()));

    private TFItems() {}

    static void init() {}

    private static BlockBehaviour.Properties metal(MapColor color)
    {
        return BlockBehaviour.Properties.of()
                .mapColor(color)
                .sound(SoundType.METAL)
                .instrument(NoteBlockInstrument.IRON_XYLOPHONE)
                .requiresCorrectToolForDrops()
                .strength(5.0f, 6.0f);
    }
}
