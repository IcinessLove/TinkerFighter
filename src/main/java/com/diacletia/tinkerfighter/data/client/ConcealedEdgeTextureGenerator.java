package com.diacletia.tinkerfighter.data.client;

import com.diacletia.tinkerfighter.TinkerFighter;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.data.CachedOutput;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.common.data.ExistingFileHelper;
import slimeknights.tconstruct.library.client.data.GenericTextureGenerator;
import slimeknights.tconstruct.library.client.data.material.AbstractPartSpriteProvider;
import slimeknights.tconstruct.library.client.data.material.MaterialPartTextureGenerator;
import slimeknights.tconstruct.library.client.data.util.DataGenSpriteReader;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * 硬玉【藏锋】蓄势外观的蒙版（白色 + 透明度，颜色和强弱由 {@link com.diacletia.tinkerfighter.client.ConcealedEdgeModel} 按阶段给）：
 * 匠魂工具模型里每个能放头部、手柄、绑定结、弓臂、弓把的部件贴图各一张，覆盖整个部件，原图越亮的像素越亮；不带动画。
 */
public class ConcealedEdgeTextureGenerator extends GenericTextureGenerator
{
    private final AbstractPartSpriteProvider parts;

    public ConcealedEdgeTextureGenerator(PackOutput output, ExistingFileHelper existingFileHelper, AbstractPartSpriteProvider parts)
    {
        super(output, existingFileHelper, MaterialPartTextureGenerator.FOLDER);
        this.parts = parts;
    }

    @Override
    public String getName()
    {
        return "TinkerFighter Concealed Edge Masks";
    }

    /** 蒙版位置：部件贴图 tconstruct:item/tool/x/y → tinkerfighter:item/edge/tconstruct/tool/x/y */
    public static ResourceLocation edgeTexture(ResourceLocation part)
    {
        String path = part.getPath().startsWith("item/") ? part.getPath().substring("item/".length()) : part.getPath();
        return TinkerFighter.getResource("item/edge/" + part.getNamespace() + "/" + path);
    }

    @Override
    public CompletableFuture<?> run(CachedOutput cache)
    {
        DataGenSpriteReader reader = new DataGenSpriteReader(existingFileHelper, MaterialPartTextureGenerator.FOLDER);
        List<CompletableFuture<?>> futures = new ArrayList<>();
        for (ResourceLocation sprite : InscriptionGlowMapProvider.scan(parts).sprites().keySet())
        {
            NativeImage base;
            try
            {
                base = reader.read(sprite);
            }
            catch (IOException e)
            {
                throw new UncheckedIOException("Missing part sprite " + sprite, e);
            }
            reader.track(base);
            NativeImage mask = mask(base);
            reader.track(mask);
            futures.add(saveImage(cache, edgeTexture(sprite), mask));
        }
        parts.cleanCache();
        return CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new)).thenRun(reader::closeAll);
    }

    /** 整个部件：原图越亮的像素越不透明，轮廓暗处也带一点 */
    static NativeImage mask(NativeImage part)
    {
        int width = part.getWidth();
        int height = part.getHeight();
        double brightest = 1;
        for (int y = 0; y < height; y++)
        {
            for (int x = 0; x < width; x++)
            {
                if (InscribedBronzeSprites.opaque(part, x, y))
                {
                    brightest = Math.max(brightest, InscribedBronzeSprites.luminance(part.getPixelRGBA(x, y)));
                }
            }
        }
        NativeImage out = new NativeImage(width, height, true);
        for (int y = 0; y < height; y++)
        {
            for (int x = 0; x < width; x++)
            {
                int pixel = 0;
                if (InscribedBronzeSprites.opaque(part, x, y))
                {
                    double light = InscribedBronzeSprites.luminance(part.getPixelRGBA(x, y)) / brightest;
                    int alpha = (int) Math.round(80 + 175 * light);
                    // NativeImage 像素是 ABGR
                    pixel = alpha << 24 | 0xFFFFFF;
                }
                out.setPixelRGBA(x, y, pixel);
            }
        }
        return out;
    }
}
