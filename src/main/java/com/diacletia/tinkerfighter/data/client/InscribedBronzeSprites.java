package com.diacletia.tinkerfighter.data.client;

import com.diacletia.tinkerfighter.library.Inscription;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.resources.ResourceLocation;
import slimeknights.tconstruct.library.client.data.material.AbstractMaterialSpriteProvider;
import slimeknights.tconstruct.library.client.data.spritetransformer.ISpriteTransformer;
import slimeknights.tconstruct.library.materials.stats.MaterialStatsId;
import slimeknights.tconstruct.tools.data.material.MaterialIds;
import slimeknights.tconstruct.tools.data.sprite.TinkerMaterialSpriteProvider;
import slimeknights.tconstruct.tools.data.sprite.TinkerPartSpriteProvider;
import slimeknights.tconstruct.tools.stats.GripMaterialStats;
import slimeknights.tconstruct.tools.stats.HandleMaterialStats;
import slimeknights.tconstruct.tools.stats.HeadMaterialStats;
import slimeknights.tconstruct.tools.stats.LimbMaterialStats;
import slimeknights.tconstruct.tools.stats.StatlessMaterialStats;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * 铭文青铜的部件贴图：颜色直接用匠魂青铜的调色（不改颜色），靠头部和锭上刻的铭文区分。
 * {@link #BODY} 交给匠魂的部件贴图生成器（手柄、绑定结、弓臂、弓把、修复工具）；
 * {@link #HEAD} 交给 {@link InscribedHeadTextureGenerator}（头部和锭，生成后刻上铭文）。
 */
public class InscribedBronzeSprites extends AbstractMaterialSpriteProvider
{
    public static final Set<MaterialStatsId> BODY_STATS = Set.of(HandleMaterialStats.ID, StatlessMaterialStats.BINDING.getIdentifier(),
            LimbMaterialStats.ID, GripMaterialStats.ID, StatlessMaterialStats.REPAIR_KIT.getIdentifier());
    public static final Set<MaterialStatsId> HEAD_STATS = Set.of(HeadMaterialStats.ID, TinkerPartSpriteProvider.INGOT);

    public static final InscribedBronzeSprites BODY = new InscribedBronzeSprites("TinkerFighter Inscribed Bronze Parts", BODY_STATS);
    public static final InscribedBronzeSprites HEAD = new InscribedBronzeSprites("TinkerFighter Inscribed Bronze Heads", HEAD_STATS);

    private final String name;
    private final Set<MaterialStatsId> stats;
    private Map<ResourceLocation, MaterialSpriteInfo> materials;

    private InscribedBronzeSprites(String name, Set<MaterialStatsId> stats)
    {
        this.name = name;
        this.stats = stats;
    }

    @Override
    public String getName()
    {
        return name;
    }

    @Override
    protected void addAllMaterials() {}

    @Override
    public Map<ResourceLocation, MaterialSpriteInfo> getMaterials()
    {
        if (materials == null)
        {
            ISpriteTransformer bronze = new TinkerMaterialSpriteProvider().getMaterialInfo(MaterialIds.bronze).getTransformer();
            materials = new LinkedHashMap<>();
            for (Inscription inscription : Inscription.values())
            {
                materials.put(inscription.material(), new MaterialSpriteInfo(inscription.material(), new String[] {"metal"}, bronze, stats, false));
            }
        }
        return materials;
    }

    @Override
    public MaterialSpriteInfo getMaterialInfo(ResourceLocation id)
    {
        return getMaterials().get(id);
    }

    /** 由贴图的材料 ID 找铭文类别 */
    public static Inscription inscriptionOf(ResourceLocation material)
    {
        for (Inscription inscription : Inscription.values())
        {
            if (inscription.material().equals(material))
            {
                return inscription;
            }
        }
        throw new IllegalArgumentException("Not an inscribed bronze material: " + material);
    }

    /** 五类铭文的刻纹（1 = 刻下去的像素）：5×5 放得下时用大图案，窄的头部用 3×3 */
    public static String[] glyph(Inscription inscription, boolean small)
    {
        return switch (inscription)
        {
            // 麦捆
            case PRODUCTION -> small ? new String[] {"1.1", ".1.", ".1."} : new String[] {"1.1.1", ".111.", "..1..", "..1..", ".1.1."};
            // 交叉双刃
            case WAR -> small ? new String[] {"1.1", ".1.", "1.1"} : new String[] {"1...1", ".1.1.", "..1..", ".1.1.", "1...1"};
            // 爱心
            case EMOTION -> small ? new String[] {"1.1", "111", ".1."} : new String[] {".1.1.", "11111", "11111", ".111.", "..1.."};
            // 爪印
            case CREATURE -> small ? new String[] {"1.1", "...", ".1."} : new String[] {"1.1.1", ".....", ".111.", ".111.", "..1.."};
            // 罗盘十字
            case EXPLORATION -> small ? new String[] {".1.", "1.1", ".1."} : new String[] {"..1..", "..1..", "11.11", "..1..", "..1.."};
        };
    }

    /** 在不透明区域里找离重心最近、能完整放下图案的位置，把刻纹像素压暗 */
    public static void stamp(NativeImage image, Inscription inscription)
    {
        for (int[] pixel : glyphPixels(image, inscription))
        {
            image.setPixelRGBA(pixel[0], pixel[1], darken(image.getPixelRGBA(pixel[0], pixel[1])));
        }
    }

    /** 刻纹落在哪些像素上（{@link #stamp} 和红光蒙版共用，位置完全一致） */
    public static java.util.List<int[]> glyphPixels(NativeImage image, Inscription inscription)
    {
        java.util.List<int[]> result = new java.util.ArrayList<>();
        int width = image.getWidth();
        int height = image.getHeight();
        double cx = 0;
        double cy = 0;
        int count = 0;
        for (int y = 0; y < height; y++)
        {
            for (int x = 0; x < width; x++)
            {
                if (opaque(image, x, y))
                {
                    cx += x;
                    cy += y;
                    count++;
                }
            }
        }
        if (count == 0)
        {
            return result;
        }
        cx /= count;
        cy /= count;
        double[] brightness = new double[count];
        int index = 0;
        for (int y = 0; y < height; y++)
        {
            for (int x = 0; x < width; x++)
            {
                if (opaque(image, x, y))
                {
                    brightness[index++] = luminance(image.getPixelRGBA(x, y));
                }
            }
        }
        java.util.Arrays.sort(brightness);
        double median = brightness[count / 2];
        for (boolean small : new boolean[] {false, true})
        {
            String[] glyph = glyph(inscription, small);
            int size = glyph.length;
            int bestX = -1;
            int bestY = -1;
            double best = Double.MAX_VALUE;
            for (int y0 = 0; y0 + size <= height; y0++)
            {
                for (int x0 = 0; x0 + size <= width; x0++)
                {
                    if (fits(image, x0, y0, glyph, median))
                    {
                        double dx = x0 + (size - 1) / 2.0 - cx;
                        double dy = y0 + (size - 1) / 2.0 - cy;
                        double distance = dx * dx + dy * dy;
                        if (distance < best)
                        {
                            best = distance;
                            bestX = x0;
                            bestY = y0;
                        }
                    }
                }
            }
            if (bestX >= 0)
            {
                for (int y = 0; y < size; y++)
                {
                    for (int x = 0; x < size; x++)
                    {
                        if (glyph[y].charAt(x) == '1')
                        {
                            result.add(new int[] {bestX + x, bestY + y});
                        }
                    }
                }
                return result;
            }
        }
        dots(image, inscription, cx, cy, median, result);
        return result;
    }

    /**
     * 头部太细、连 3×3 图案都放不下时（镐头、剑刃）：按类别刻 1 ~ 5 个点（生产 1、战争 2、情绪 3、生物 4、探索 5），
     * 从离重心最近的不透明像素开始，点与点之间至少隔一格
     */
    private static void dots(NativeImage image, Inscription inscription, double cx, double cy, double median, java.util.List<int[]> result)
    {
        java.util.List<int[]> pixels = new java.util.ArrayList<>();
        for (int y = 0; y < image.getHeight(); y++)
        {
            for (int x = 0; x < image.getWidth(); x++)
            {
                if (opaque(image, x, y))
                {
                    pixels.add(new int[] {x, y});
                }
            }
        }
        // 只刻在偏亮的像素上（轮廓本来就暗，压暗了看不出来）
        pixels.removeIf(p -> luminance(image.getPixelRGBA(p[0], p[1])) < median);
        pixels.sort(java.util.Comparator.comparingDouble(p -> (p[0] - cx) * (p[0] - cx) + (p[1] - cy) * (p[1] - cy)));
        java.util.List<int[]> dots = new java.util.ArrayList<>();
        for (int[] pixel : pixels)
        {
            if (dots.size() > inscription.ordinal())
            {
                break;
            }
            if (dots.stream().allMatch(dot -> Math.max(Math.abs(dot[0] - pixel[0]), Math.abs(dot[1] - pixel[1])) >= 2))
            {
                dots.add(pixel);
                result.add(pixel);
            }
        }
    }

    /** 图案里刻下去的像素都落在不透明、偏亮（不低于亮度中位数）的像素上，空白格不限 */
    private static boolean fits(NativeImage image, int x0, int y0, String[] glyph, double median)
    {
        for (int y = 0; y < glyph.length; y++)
        {
            for (int x = 0; x < glyph.length; x++)
            {
                if (glyph[y].charAt(x) == '1' && (!opaque(image, x0 + x, y0 + y) || luminance(image.getPixelRGBA(x0 + x, y0 + y)) < median))
                {
                    return false;
                }
            }
        }
        return true;
    }

    public static boolean opaque(NativeImage image, int x, int y)
    {
        return (image.getPixelRGBA(x, y) >>> 24) > 0;
    }

    public static double luminance(int abgr)
    {
        return 0.299 * (abgr & 0xFF) + 0.587 * ((abgr >> 8) & 0xFF) + 0.114 * ((abgr >> 16) & 0xFF);
    }

    /** 像素是 ABGR；保留透明度，三个颜色通道乘 0.45 */
    private static int darken(int abgr)
    {
        int a = abgr >>> 24;
        int b = (int) (((abgr >> 16) & 0xFF) * 0.45);
        int g = (int) (((abgr >> 8) & 0xFF) * 0.45);
        int r = (int) ((abgr & 0xFF) * 0.45);
        return (a << 24) | (b << 16) | (g << 8) | r;
    }
}
