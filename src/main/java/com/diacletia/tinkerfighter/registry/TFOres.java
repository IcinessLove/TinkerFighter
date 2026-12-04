package com.diacletia.tinkerfighter.registry;

import net.minecraft.core.BlockPos;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import slimeknights.mantle.registration.object.ItemObject;
import slimeknights.mantle.registration.object.MetalItemObject;

import java.util.List;
import java.util.function.Function;

import static com.diacletia.tinkerfighter.registry.TFRegisters.BLOCKS;
import static com.diacletia.tinkerfighter.registry.TFRegisters.ITEMS;

/**
 * 新矿床：铅锌砂岩矿（沙漠 / 恶地）、含锡重砂（河床）、含镍红土矿（稀树草原 / 老龄针叶林），
 * 以及提炼出的四种金属。熔融液用匠魂自带的 molten_tin / zinc / lead / nickel。
 */
public final class TFOres
{
    private static final Item.Properties PROPS = new Item.Properties();
    private static final Function<Block, ? extends BlockItem> BLOCK_ITEM = block -> new BlockItem(block, PROPS);

    // 金属：锭 / 粒 / 块，自带 forge:ingots/xxx 等标签键；有了它们，匠魂的青铜、黄铜、白镴、殷钢、康铜、镍铬硅合金配方就会启用
    public static final MetalItemObject TIN = BLOCKS.registerMetal("tin", metal(MapColor.COLOR_LIGHT_GRAY), BLOCK_ITEM, PROPS);
    public static final MetalItemObject ZINC = BLOCKS.registerMetal("zinc", metal(MapColor.COLOR_LIGHT_BLUE), BLOCK_ITEM, PROPS);
    public static final MetalItemObject LEAD = BLOCKS.registerMetal("lead", metal(MapColor.COLOR_PURPLE), BLOCK_ITEM, PROPS);
    public static final MetalItemObject NICKEL = BLOCKS.registerMetal("nickel", metal(MapColor.SAND), BLOCK_ITEM, PROPS);
    public static final List<MetalItemObject> METALS = List.of(TIN, ZINC, LEAD, NICKEL);

    // 矿石方块
    /** 铅锌砂岩矿（沙漠浅层砂岩）：镐，掉粗铅锌矿 */
    public static final ItemObject<Block> LEAD_ZINC_SANDSTONE_ORE = BLOCKS.register("lead_zinc_sandstone_ore",
            () -> new Block(sandstoneOre(MapColor.SAND)), BLOCK_ITEM);
    /** 铅锌砂岩矿（恶地，红砂岩底色） */
    public static final ItemObject<Block> LEAD_ZINC_RED_SANDSTONE_ORE = BLOCKS.register("lead_zinc_red_sandstone_ore",
            () -> new Block(sandstoneOre(MapColor.COLOR_ORANGE)), BLOCK_ITEM);
    /** 含锡重砂（河床砂砾）：铲子，会下落，挖出来就是它自己，可直接水洗 */
    public static final ItemObject<Block> TIN_HEAVY_SAND = BLOCKS.register("tin_heavy_sand",
            () -> new FallingBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GRAY).instrument(NoteBlockInstrument.SNARE)
                    .strength(0.7f).sound(SoundType.GRAVEL))
            {
                @Override
                public int getDustColor(BlockState state, BlockGetter level, BlockPos pos)
                {
                    return 0xFF4A4540;
                }
            }, BLOCK_ITEM);
    /** 含镍红土矿（稀树草原 / 老龄针叶林的浅层矿土）：铲子，掉粗镍红土 */
    public static final ItemObject<Block> NICKEL_LATERITE = BLOCKS.register("nickel_laterite",
            () -> new Block(BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_RED).strength(0.8f).sound(SoundType.ROOTED_DIRT)), BLOCK_ITEM);
    public static final List<ItemObject<Block>> ORE_BLOCKS = List.of(LEAD_ZINC_SANDSTONE_ORE, LEAD_ZINC_RED_SANDSTONE_ORE, TIN_HEAVY_SAND, NICKEL_LATERITE);

    // 原矿与选矿中间产物
    /** 粗铅锌矿：直接入炉得锌（熔铸炉另得铅），水洗得铅精矿 */
    public static final ItemObject<Item> RAW_LEAD_ZINC = ITEMS.register("raw_lead_zinc", PROPS);
    /** 铅精矿：粗铅锌矿在铸造盆里浇 250mB 水洗出 */
    public static final ItemObject<Item> LEAD_CONCENTRATE = ITEMS.register("lead_concentrate", PROPS);
    /** 淘洗重砂：含锡重砂在铸造盆里浇 250mB 水洗出 */
    public static final ItemObject<Item> WASHED_HEAVY_SAND = ITEMS.register("washed_heavy_sand", PROPS);
    /** 粗镍红土：直接入炉得铁（熔铸炉另得镍），熔炉焙烧得焙烧红土 */
    public static final ItemObject<Item> RAW_NICKEL_LATERITE = ITEMS.register("raw_nickel_laterite", PROPS);
    /** 焙烧红土：粗镍红土焙烧而成，水洗得镍精矿 */
    public static final ItemObject<Item> ROASTED_LATERITE = ITEMS.register("roasted_laterite", PROPS);
    /** 镍精矿：焙烧红土在铸造盆里浇 250mB 水洗出 */
    public static final ItemObject<Item> NICKEL_CONCENTRATE = ITEMS.register("nickel_concentrate", PROPS);
    public static final List<ItemObject<Item>> ORE_ITEMS = List.of(RAW_LEAD_ZINC, LEAD_CONCENTRATE, WASHED_HEAVY_SAND, RAW_NICKEL_LATERITE, ROASTED_LATERITE, NICKEL_CONCENTRATE);

    private TFOres() {}

    static void init() {}

    private static BlockBehaviour.Properties sandstoneOre(MapColor color)
    {
        return BlockBehaviour.Properties.of().mapColor(color).instrument(NoteBlockInstrument.BASEDRUM)
                .requiresCorrectToolForDrops().strength(1.6f, 3.0f).sound(SoundType.STONE);
    }

    private static BlockBehaviour.Properties metal(MapColor color)
    {
        return BlockBehaviour.Properties.of().mapColor(color).sound(SoundType.METAL).instrument(NoteBlockInstrument.IRON_XYLOPHONE)
                .requiresCorrectToolForDrops().strength(5.0f, 6.0f);
    }
}
