package com.diacletia.tinkerfighter.registry;

import com.diacletia.tinkerfighter.content.block.ResinCollectorBlock;
import com.diacletia.tinkerfighter.content.block.ResinCollectorBlockEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.registries.RegistryObject;
import slimeknights.mantle.registration.object.ItemObject;

import static com.diacletia.tinkerfighter.registry.TFRegisters.BLOCKS;
import static com.diacletia.tinkerfighter.registry.TFRegisters.BLOCK_ENTITIES;

/** 功能方块 */
public final class TFBlocks
{
    /** 树脂采集器：装在去皮云杉 / 金合欢树干侧面，向正下方的量器输出松脂 / 金合欢胶 */
    public static final ItemObject<ResinCollectorBlock> RESIN_COLLECTOR = BLOCKS.register("resin_collector",
            () -> new ResinCollectorBlock(BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(1.5f).sound(SoundType.WOOD).noOcclusion()),
            block -> new BlockItem(block, new Item.Properties()));
    @SuppressWarnings("DataFlowIssue")
    public static final RegistryObject<BlockEntityType<ResinCollectorBlockEntity>> RESIN_COLLECTOR_ENTITY = BLOCK_ENTITIES.register("resin_collector",
            () -> BlockEntityType.Builder.of(ResinCollectorBlockEntity::new, RESIN_COLLECTOR.get()).build(null));

    private TFBlocks() {}

    static void init() {}
}
