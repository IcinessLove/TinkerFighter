package com.diacletia.tinkerfighter.data.tag;

import com.diacletia.tinkerfighter.TinkerFighter;
import com.diacletia.tinkerfighter.registry.TFItems;
import com.diacletia.tinkerfighter.registry.TFOres;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.minecraft.data.tags.ItemTagsProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.common.Tags;
import net.minecraftforge.common.data.ExistingFileHelper;
import slimeknights.tconstruct.common.TinkerTags;
import slimeknights.mantle.registration.object.MetalItemObject;

import javax.annotation.Nullable;
import java.util.concurrent.CompletableFuture;

/** 物品标签：匠魂的材料、熔化、浇铸配方都按 forge:ingots/xxx 之类的标签匹配 */
public class TFItemTagProvider extends ItemTagsProvider
{
    public TFItemTagProvider(PackOutput output, CompletableFuture<HolderLookup.Provider> lookupProvider, CompletableFuture<TagLookup<Block>> blockTags, @Nullable ExistingFileHelper existingFileHelper)
    {
        super(output, lookupProvider, blockTags, TinkerFighter.MOD_ID, existingFileHelper);
    }

    private static TagKey<Item> forge(String path)
    {
        return ItemTags.create(new ResourceLocation("forge", path));
    }

    @Override
    protected void addTags(HolderLookup.Provider provider)
    {
        for (MetalItemObject metal : new MetalItemObject[] {TFItems.WITHERED, TFItems.XENO_BRONZE, TFItems.CLAY_COATED_STEEL,
                TFItems.HIGH_CARBON_STEEL, TFItems.HIGH_SPEED_STEEL, TFItems.TUNGSTEN_STEEL, TFItems.SONIC_STEEL,
                TFItems.BRASS, TFItems.SOUL_GOLD, TFItems.EMPEROR_SLIME})
        {
            tag(metal.getIngotTag()).add(metal.getIngot());
            tag(metal.getNuggetTag()).add(metal.getNugget());
            copy(metal.getBlockTag(), metal.getBlockItemTag());
            tag(Tags.Items.INGOTS).addTag(metal.getIngotTag());
            tag(Tags.Items.NUGGETS).addTag(metal.getNuggetTag());
            tag(Tags.Items.STORAGE_BLOCKS).addTag(metal.getBlockItemTag());
            tag(ItemTags.BEACON_PAYMENT_ITEMS).addTag(metal.getIngotTag());
        }

        // 锡锌铅镍：只挂锭 / 粒 / 块标签（不挂 forge:ores、raw_materials，免得匠魂的通用矿石配方抢先处理复合矿）
        for (MetalItemObject metal : TFOres.METALS)
        {
            tag(metal.getIngotTag()).add(metal.getIngot());
            tag(metal.getNuggetTag()).add(metal.getNugget());
            copy(metal.getBlockTag(), metal.getBlockItemTag());
            tag(Tags.Items.INGOTS).addTag(metal.getIngotTag());
            tag(Tags.Items.NUGGETS).addTag(metal.getNuggetTag());
            tag(Tags.Items.STORAGE_BLOCKS).addTag(metal.getBlockItemTag());
        }

        // 铭文青铜：同类的纹样陶片
        for (com.diacletia.tinkerfighter.library.Inscription inscription : com.diacletia.tinkerfighter.library.Inscription.values())
        {
            // 匠魂的空手还原和再次压印都依据砂色标签查找配方。
            Item sand = TFItems.INSCRIBED_SAND_CASTS.get(inscription).get();
            Item redSand = TFItems.INSCRIBED_RED_SAND_CASTS.get(inscription).get();
            tag(TinkerTags.Items.SAND_CASTS).add(sand);
            tag(TinkerTags.Items.RED_SAND_CASTS).add(redSand);
            tag(TinkerTags.Items.SINGLE_USE_CASTS).add(sand, redSand);
            for (ResourceLocation sherd : inscription.sherdItems())
            {
                // 不存在的物品 ID 会被默认注册表解析为空气，导致空手收模时误触发压印。
                Item pattern = net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(sherd);
                if (pattern == null || pattern == net.minecraft.world.item.Items.AIR)
                {
                    throw new IllegalStateException("Unknown pottery sherd " + sherd);
                }
                tag(inscription.sherdTag()).add(pattern);
            }
        }

        TagKey<Item> gem = forge("gems/carborundum");
        tag(gem).add(TFItems.CARBORUNDUM.get());
        tag(Tags.Items.GEMS).addTag(gem);
        copy(TFBlockTagProvider.forge("storage_blocks/carborundum"), forge("storage_blocks/carborundum"));
        tag(Tags.Items.STORAGE_BLOCKS).addTag(forge("storage_blocks/carborundum"));

        // 黏液球：各自的 forge:slimeball/xxx（熔化配方按它匹配），并算作通用黏液球
        for (var ball : java.util.List.of(java.util.Map.entry("pine_resin", TFItems.PINE_RESIN_BALL), java.util.Map.entry("acacia_gum", TFItems.ACACIA_GUM_BALL),
                java.util.Map.entry("liquid_wither", TFItems.LIQUID_WITHER_BALL), java.util.Map.entry("viscous_soul", TFItems.VISCOUS_SOUL_BALL)))
        {
            TagKey<Item> tag = forge("slimeball/" + ball.getKey());
            tag(tag).add(ball.getValue().get());
            tag(Tags.Items.SLIMEBALLS).addTag(tag);
        }

        // 灾变黑钢（可选）
        tag(forge("ingots/black_steel")).addOptional(new ResourceLocation("cataclysm", "black_steel_ingot"));
        tag(forge("nuggets/black_steel")).addOptional(new ResourceLocation("cataclysm", "black_steel_nugget"));
        copy(TFBlockTagProvider.forge("storage_blocks/black_steel"), forge("storage_blocks/black_steel"));
    }
}
