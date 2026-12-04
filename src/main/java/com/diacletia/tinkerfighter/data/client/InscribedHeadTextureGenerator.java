package com.diacletia.tinkerfighter.data.client;

import com.diacletia.tinkerfighter.library.Inscription;
import net.minecraft.data.CachedOutput;
import net.minecraft.data.PackOutput;
import net.minecraftforge.common.data.ExistingFileHelper;
import slimeknights.tconstruct.library.client.data.GenericTextureGenerator;
import slimeknights.tconstruct.library.client.data.material.AbstractMaterialSpriteProvider;
import slimeknights.tconstruct.library.client.data.material.AbstractPartSpriteProvider;
import slimeknights.tconstruct.library.client.data.material.MaterialPartTextureGenerator;
import slimeknights.tconstruct.library.client.data.util.DataGenSpriteReader;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * 铭文青铜的头部（和锭）贴图：用匠魂自己的生成函数按青铜调色生成，保存前刻上对应类别的铭文。
 */
public class InscribedHeadTextureGenerator extends GenericTextureGenerator
{
    private final AbstractPartSpriteProvider parts;
    private final AbstractMaterialSpriteProvider materials;

    public InscribedHeadTextureGenerator(PackOutput output, ExistingFileHelper existingFileHelper, AbstractPartSpriteProvider parts, AbstractMaterialSpriteProvider materials)
    {
        super(output, existingFileHelper, MaterialPartTextureGenerator.FOLDER);
        this.parts = parts;
        this.materials = materials;
    }

    @Override
    public String getName()
    {
        return "TinkerFighter Inscribed Bronze Heads";
    }

    @Override
    public CompletableFuture<?> run(CachedOutput cache)
    {
        DataGenSpriteReader reader = new DataGenSpriteReader(existingFileHelper, MaterialPartTextureGenerator.FOLDER);
        List<CompletableFuture<?>> futures = new ArrayList<>();
        for (AbstractPartSpriteProvider.PartSpriteInfo part : parts.getSprites())
        {
            for (AbstractMaterialSpriteProvider.MaterialSpriteInfo material : materials.getMaterials().values())
            {
                if (part.getStatTypes().stream().noneMatch(material::supportStatType))
                {
                    continue;
                }
                Inscription inscription = InscribedBronzeSprites.inscriptionOf(material.getTexture());
                MaterialPartTextureGenerator.generateSprite(reader, material, part, MaterialPartTextureGenerator.outputPath(part, material),
                        (path, image) -> {
                            InscribedBronzeSprites.stamp(image, inscription);
                            futures.add(saveImage(cache, path, image));
                        },
                        (path, meta) -> futures.add(saveMetadata(cache, path, meta)));
            }
        }
        parts.cleanCache();
        return CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new));
    }
}
