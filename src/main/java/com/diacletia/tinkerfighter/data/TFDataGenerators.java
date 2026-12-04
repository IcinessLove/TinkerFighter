package com.diacletia.tinkerfighter.data;

import com.diacletia.tinkerfighter.data.client.InscribedBronzeSprites;
import com.diacletia.tinkerfighter.data.client.InscribedHeadTextureGenerator;
import com.diacletia.tinkerfighter.data.client.ConcealedEdgeTextureGenerator;
import com.diacletia.tinkerfighter.data.client.InscriptionGlowMapProvider;
import com.diacletia.tinkerfighter.data.client.InscriptionGlowTextureGenerator;
import com.diacletia.tinkerfighter.data.client.TFBlockStateProvider;
import com.diacletia.tinkerfighter.data.client.TFFluidTextureProvider;
import com.diacletia.tinkerfighter.data.client.TFItemModelProvider;
import com.diacletia.tinkerfighter.data.client.TFPartSpriteProvider;
import com.diacletia.tinkerfighter.data.material.TFMaterialDataProvider;
import com.diacletia.tinkerfighter.data.material.TFMaterialRenderInfoProvider;
import com.diacletia.tinkerfighter.data.material.TFMaterialSpriteProvider;
import com.diacletia.tinkerfighter.data.material.TFMaterialStatsProvider;
import com.diacletia.tinkerfighter.data.material.TFMaterialTraitsProvider;
import com.diacletia.tinkerfighter.data.recipe.TFRecipeProvider;
import com.diacletia.tinkerfighter.data.tag.TFBlockTagProvider;
import com.diacletia.tinkerfighter.data.tag.TFFluidTagProvider;
import com.diacletia.tinkerfighter.data.tag.TFItemTagProvider;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.DataGenerator;
import net.minecraft.data.PackOutput;
import net.minecraft.data.loot.LootTableProvider;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraftforge.common.data.ExistingFileHelper;
import net.minecraftforge.data.event.GatherDataEvent;
import slimeknights.tconstruct.library.client.data.material.MaterialPartTextureGenerator;
import slimeknights.tconstruct.tools.data.sprite.TinkerPartSpriteProvider;

import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

/** 数据生成入口（gradlew runData），输出到 src/generated/resources */
public final class TFDataGenerators
{
    private TFDataGenerators() {}

    public static void gatherData(GatherDataEvent event)
    {
        DataGenerator generator = event.getGenerator();
        PackOutput packOutput = generator.getPackOutput();
        ExistingFileHelper existingFileHelper = event.getExistingFileHelper();
        CompletableFuture<HolderLookup.Provider> lookupProvider = event.getLookupProvider();
        boolean server = event.includeServer();
        boolean client = event.includeClient();

        // 材料
        TFMaterialDataProvider materials = new TFMaterialDataProvider(packOutput);
        generator.addProvider(server, materials);
        generator.addProvider(server, new TFMaterialStatsProvider(packOutput, materials));
        generator.addProvider(server, new TFMaterialTraitsProvider(packOutput, materials));

        // 配方、标签、掉落
        generator.addProvider(server, new TFRecipeProvider(packOutput));
        TFBlockTagProvider blockTags = new TFBlockTagProvider(packOutput, lookupProvider, existingFileHelper);
        generator.addProvider(server, blockTags);
        generator.addProvider(server, new TFItemTagProvider(packOutput, lookupProvider, blockTags.contentsGetter(), existingFileHelper));
        generator.addProvider(server, new TFFluidTagProvider(packOutput, lookupProvider, existingFileHelper));
        generator.addProvider(server, new LootTableProvider(packOutput, Set.of(), List.of(
                new LootTableProvider.SubProviderEntry(TFBlockLootProvider::new, LootContextParamSets.BLOCK))));

        // 客户端：先生成贴图（模型生成时要校验贴图存在），再生成模型
        TFMaterialSpriteProvider materialSprites = new TFMaterialSpriteProvider();
        generator.addProvider(client, new TFMaterialRenderInfoProvider(packOutput, materialSprites, existingFileHelper));
        generator.addProvider(client, new MaterialPartTextureGenerator(packOutput, existingFileHelper, new TinkerPartSpriteProvider(), materialSprites));
        generator.addProvider(client, new MaterialPartTextureGenerator(packOutput, existingFileHelper, new TFPartSpriteProvider(), materialSprites));
        // 铭文青铜：手柄等部件照常生成，头部和锭生成后刻上铭文
        generator.addProvider(client, new MaterialPartTextureGenerator(packOutput, existingFileHelper, new TinkerPartSpriteProvider(), InscribedBronzeSprites.BODY));
        generator.addProvider(client, new InscribedHeadTextureGenerator(packOutput, existingFileHelper, new TinkerPartSpriteProvider(), InscribedBronzeSprites.HEAD));
        // 铭文青铜的红光：闪烁的蒙版贴图 + 各工具模型的常驻发光层
        generator.addProvider(client, new InscriptionGlowTextureGenerator(packOutput, existingFileHelper, new TinkerPartSpriteProvider()));
        generator.addProvider(client, new InscriptionGlowMapProvider(packOutput, new TinkerPartSpriteProvider()));
        generator.addProvider(client, new ConcealedEdgeTextureGenerator(packOutput, existingFileHelper, new TinkerPartSpriteProvider()));
        generator.addProvider(client, new TFFluidTextureProvider(packOutput));
        generator.addProvider(client, new TFBlockStateProvider(packOutput, existingFileHelper));
        generator.addProvider(client, new TFItemModelProvider(packOutput, existingFileHelper));
    }
}
