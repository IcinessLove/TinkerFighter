package com.diacletia.tinkerfighter.data.client;

import com.diacletia.tinkerfighter.TinkerFighter;
import com.diacletia.tinkerfighter.library.Inscription;
import com.diacletia.tinkerfighter.library.InscriptionGlow;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.data.CachedOutput;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.common.data.ExistingFileHelper;
import slimeknights.tconstruct.library.client.data.GenericTextureGenerator;
import slimeknights.tconstruct.library.client.data.material.AbstractPartSpriteProvider;
import slimeknights.tconstruct.library.client.data.material.AbstractPartSpriteProvider.PartSpriteInfo;
import slimeknights.tconstruct.library.client.data.material.MaterialPartTextureGenerator;
import slimeknights.tconstruct.library.client.data.util.DataGenSpriteReader;
import slimeknights.tconstruct.library.materials.stats.MaterialStatsId;
import slimeknights.tconstruct.tools.stats.GripMaterialStats;
import slimeknights.tconstruct.tools.stats.HandleMaterialStats;
import slimeknights.tconstruct.tools.stats.HeadMaterialStats;
import slimeknights.tconstruct.tools.stats.LimbMaterialStats;
import slimeknights.tconstruct.tools.stats.StatlessMaterialStats;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

/**
 * 铭文青铜红光的蒙版贴图（白色 + 透明度，颜色和强弱由模型按档位给）：
 * 头部按类别各一张，只亮刻下的符文像素，外加贴着符文的一圈弱光；
 * 手柄、绑定结、弓臂、弓把各类共用一张，整个部件都亮，原图越亮的像素越亮。
 * 每张都是 {@link #FRAMES} 帧的插值动画，整体明暗按一串不规则的数起伏，每个像素再带一点相位差，看起来像在自然闪烁。
 */
public class InscriptionGlowTextureGenerator extends GenericTextureGenerator
{
    public static final int FRAMES = 12;
    public static final int FRAME_TIME = 2;
    /** 每帧的整体亮度（循环一遍 24 刻） */
    private static final float[] FLICKER = {1.00f, 0.82f, 0.93f, 0.70f, 0.88f, 1.00f, 0.76f, 0.62f, 0.85f, 0.97f, 0.72f, 0.90f};
    private static final Set<MaterialStatsId> BODY = Set.of(HandleMaterialStats.ID, StatlessMaterialStats.BINDING.getIdentifier(), LimbMaterialStats.ID, GripMaterialStats.ID);

    public enum Kind { HEAD, BODY }

    private final AbstractPartSpriteProvider parts;

    public InscriptionGlowTextureGenerator(PackOutput output, ExistingFileHelper existingFileHelper, AbstractPartSpriteProvider parts)
    {
        super(output, existingFileHelper, MaterialPartTextureGenerator.FOLDER);
        this.parts = parts;
    }

    @Override
    public String getName()
    {
        return "TinkerFighter Inscription Glow Masks";
    }

    /** 这张部件贴图要哪种蒙版；铭文青铜做不了的部件返回 null */
    @Nullable
    public static Kind kind(Set<MaterialStatsId> stats)
    {
        if (stats.contains(HeadMaterialStats.ID))
        {
            return Kind.HEAD;
        }
        return stats.stream().anyMatch(BODY::contains) ? Kind.BODY : null;
    }

    /** 蒙版位置：部件贴图 tconstruct:item/tool/x/y → tinkerfighter:item/glow/tconstruct/tool/x/y，头部再加 _类别 */
    public static ResourceLocation glowTexture(ResourceLocation part, @Nullable Inscription inscription)
    {
        String path = part.getPath().startsWith("item/") ? part.getPath().substring("item/".length()) : part.getPath();
        return TinkerFighter.getResource("item/glow/" + part.getNamespace() + "/" + path + (inscription == null ? "" : "_" + inscription.getName()));
    }

    /** 会发光的铭文（生产铭文的连作不发光） */
    public static List<Inscription> glowing()
    {
        return java.util.Arrays.stream(Inscription.values()).filter(inscription -> InscriptionGlow.trait(inscription) != null).toList();
    }

    @Override
    public CompletableFuture<?> run(CachedOutput cache)
    {
        DataGenSpriteReader reader = new DataGenSpriteReader(existingFileHelper, MaterialPartTextureGenerator.FOLDER);
        List<CompletableFuture<?>> futures = new ArrayList<>();
        JsonObject meta = new JsonObject();
        JsonObject animation = new JsonObject();
        animation.addProperty("frametime", FRAME_TIME);
        animation.addProperty("interpolate", true);
        meta.add("animation", animation);
        // 只给工具模型实际用到的部件贴图做（损坏模型、部件物品本身都不用）
        Map<ResourceLocation, Kind> used = InscriptionGlowMapProvider.scan(parts).sprites();
        for (PartSpriteInfo part : parts.getSprites())
        {
            Kind kind = used.get(part.getPath());
            if (kind == null)
            {
                continue;
            }
            for (Inscription inscription : kind == Kind.HEAD ? glowing() : List.of(Inscription.WAR))
            {
                var sprites = kind == Kind.HEAD ? InscribedBronzeSprites.HEAD : InscribedBronzeSprites.BODY;
                ResourceLocation output = glowTexture(part.getPath(), kind == Kind.HEAD ? inscription : null);
                MaterialPartTextureGenerator.generateSprite(reader, sprites.getMaterialInfo(inscription.material()), part, output,
                        (path, image) -> {
                            NativeImage mask = kind == Kind.HEAD ? headMask(image, InscribedBronzeSprites.glyphPixels(image, inscription)) : bodyMask(image);
                            reader.track(mask);
                            futures.add(saveImage(cache, output, mask));
                            futures.add(saveMetadata(cache, output, meta));
                        },
                        (path, json) -> {});
            }
        }
        parts.cleanCache();
        return CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new)).thenRun(reader::closeAll);
    }

    /** 符文像素全亮（白），贴着符文的部件像素一圈弱光（淡红） */
    static NativeImage headMask(NativeImage part, List<int[]> glyph)
    {
        int width = part.getWidth();
        int height = part.getHeight();
        boolean[] rune = new boolean[width * height];
        for (int[] pixel : glyph)
        {
            rune[pixel[1] * width + pixel[0]] = true;
        }
        int[] alpha = new int[width * height];
        int[] rgb = new int[width * height];
        for (int y = 0; y < height; y++)
        {
            for (int x = 0; x < width; x++)
            {
                int i = y * width + x;
                if (rune[i])
                {
                    alpha[i] = 255;
                    rgb[i] = 0xFFFFFF;
                }
                else if (InscribedBronzeSprites.opaque(part, x, y) && touches(rune, width, height, x, y))
                {
                    alpha[i] = 85;
                    rgb[i] = 0xFFAA96;
                }
            }
        }
        return animate(width, height, alpha, rgb);
    }

    /** 整个部件：原图越亮的像素越亮，轮廓暗处只带一点 */
    static NativeImage bodyMask(NativeImage part)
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
        int[] alpha = new int[width * height];
        int[] rgb = new int[width * height];
        for (int y = 0; y < height; y++)
        {
            for (int x = 0; x < width; x++)
            {
                if (InscribedBronzeSprites.opaque(part, x, y))
                {
                    double light = InscribedBronzeSprites.luminance(part.getPixelRGBA(x, y)) / brightest;
                    alpha[y * width + x] = (int) Math.round(45 + 145 * light);
                    rgb[y * width + x] = 0xFFFFFF;
                }
            }
        }
        return animate(width, height, alpha, rgb);
    }

    private static boolean touches(boolean[] rune, int width, int height, int x, int y)
    {
        return x > 0 && rune[y * width + x - 1] || x + 1 < width && rune[y * width + x + 1]
                || y > 0 && rune[(y - 1) * width + x] || y + 1 < height && rune[(y + 1) * width + x];
    }

    /** 竖排 FRAMES 帧：整体按 FLICKER 起伏，每个像素再按自己的相位轻微浮动 */
    private static NativeImage animate(int width, int height, int[] alpha, int[] rgb)
    {
        NativeImage out = new NativeImage(width, height * FRAMES, true);
        for (int frame = 0; frame < FRAMES; frame++)
        {
            for (int y = 0; y < height; y++)
            {
                for (int x = 0; x < width; x++)
                {
                    int i = y * width + x;
                    int a = 0;
                    if (alpha[i] > 0)
                    {
                        double phase = ((x * 73856093) ^ (y * 19349663)) % 1000 / 1000.0;
                        double wobble = 0.88 + 0.12 * Math.sin(2 * Math.PI * (frame / (double) FRAMES + phase));
                        a = (int) Math.round(Math.max(0, Math.min(255, alpha[i] * FLICKER[frame] * wobble)));
                    }
                    int r = (rgb[i] >> 16) & 0xFF;
                    int g = (rgb[i] >> 8) & 0xFF;
                    int b = rgb[i] & 0xFF;
                    // NativeImage 像素是 ABGR
                    out.setPixelRGBA(x, frame * height + y, a == 0 ? 0 : a << 24 | b << 16 | g << 8 | r);
                }
            }
        }
        return out;
    }
}
