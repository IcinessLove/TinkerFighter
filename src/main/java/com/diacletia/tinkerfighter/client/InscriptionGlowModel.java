package com.diacletia.tinkerfighter.client;

import com.diacletia.tinkerfighter.TinkerFighter;
import com.diacletia.tinkerfighter.library.Inscription;
import com.diacletia.tinkerfighter.library.InscriptionGlow;
import com.mojang.math.Transformation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.Material;
import net.minecraft.resources.ResourceLocation;
import slimeknights.mantle.client.model.util.MantleItemLayerModel;
import slimeknights.mantle.data.loadable.Loadables;
import slimeknights.mantle.data.loadable.primitive.BooleanLoadable;
import slimeknights.mantle.data.loadable.primitive.IntLoadable;
import slimeknights.mantle.data.loadable.record.RecordLoadable;
import slimeknights.mantle.util.ItemLayerPixels;
import slimeknights.tconstruct.library.client.modifiers.model.ModifierModel;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;

import javax.annotation.Nullable;
import java.util.Collection;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * 铭文青铜的红光（工具模型的常驻层，写在各工具的 modifier model map 的 constant 里）：
 * 每个列出的部件位如果是会发光的铭文青铜，就按对应词条的档位叠一层自发光的红色蒙版。
 * 头部蒙版只覆盖刻下的符文（外加一圈弱光），手柄、绑定结、弓臂、弓把蒙版覆盖整个部件（亮处更亮）；
 * 蒙版贴图带动画，做出自然的闪烁。损坏的工具不发光。
 */
public record InscriptionGlowModel(List<Part> parts) implements ModifierModel
{
    public static final ResourceLocation ID = TinkerFighter.getResource("inscription_glow");

    /**
     * @param index     部件在工具材料表里的位置
     * @param texture   蒙版贴图；inscribed 为 true 时实际贴图是 texture_类别
     * @param large     大工具手持时用的蒙版，没有就是 null
     * @param inscribed 头部（按铭文类别各有一张）还是普通部件（各类共用一张）
     */
    public record Part(int index, ResourceLocation texture, @Nullable ResourceLocation large, boolean inscribed)
    {
        public static final RecordLoadable<Part> LOADABLE = RecordLoadable.create(
                IntLoadable.FROM_ZERO.requiredField("index", Part::index),
                Loadables.RESOURCE_LOCATION.requiredField("texture", Part::texture),
                Loadables.RESOURCE_LOCATION.nullableField("large", Part::large),
                BooleanLoadable.INSTANCE.defaultField("inscribed", false, Part::inscribed),
                Part::new);
    }

    public static final RecordLoadable<InscriptionGlowModel> LOADER = RecordLoadable.create(
            Part.LOADABLE.list(1).requiredField("parts", InscriptionGlowModel::parts), InscriptionGlowModel::new);

    @Override
    public RecordLoadable<InscriptionGlowModel> getLoader()
    {
        return LOADER;
    }

    @Override
    public void validate(Function<Material, TextureAtlasSprite> spriteGetter) {}

    private static long gameTime()
    {
        var level = Minecraft.getInstance().level;
        return level == null ? 0 : level.getGameTime();
    }

    /** 该部件位现在的档位，不发光为 0 */
    private static int step(IToolStackView tool, Part part, long time)
    {
        if (part.index >= tool.getMaterials().size())
        {
            return 0;
        }
        Inscription inscription = InscriptionGlow.of(tool.getMaterial(part.index).getId());
        return inscription == null ? 0 : InscriptionGlow.step(tool, inscription, time);
    }

    /** 各部件档位拼成的缓存键：档位变了才重新烘焙；完全不发光时返回 null（和没有这一层一样） */
    @Nullable
    @Override
    public Object getCacheKey(IToolStackView tool, ModifierEntry entry)
    {
        if (tool.isBroken())
        {
            return null;
        }
        long time = gameTime();
        long key = 0;
        boolean glowing = false;
        for (Part part : parts)
        {
            int step = step(tool, part, time);
            glowing |= step > 0;
            key = key * (InscriptionGlow.STEPS + 1) + step;
        }
        return glowing ? key : null;
    }

    @Override
    public void addQuads(IToolStackView tool, ModifierEntry entry, Function<Material, TextureAtlasSprite> spriteGetter, Transformation transforms,
                         boolean isLarge, int startTintIndex, Consumer<Collection<BakedQuad>> quadConsumer, @Nullable ItemLayerPixels pixels)
    {
        if (tool.isBroken())
        {
            return;
        }
        long time = gameTime();
        for (Part part : parts)
        {
            int step = step(tool, part, time);
            ResourceLocation texture = isLarge ? part.large : part.texture;
            if (step == 0 || texture == null)
            {
                continue;
            }
            if (part.inscribed)
            {
                Inscription inscription = InscriptionGlow.of(tool.getMaterial(part.index).getId());
                texture = texture.withSuffix("_" + inscription.getName());
            }
            TextureAtlasSprite sprite = spriteGetter.apply(ModifierModel.blockAtlas(texture));
            if (sprite == null || MissingTextureAtlasSprite.getLocation().equals(sprite.contents().name()))
            {
                continue;
            }
            quadConsumer.accept(MantleItemLayerModel.getQuadsForSprite(color(step), -1, sprite, transforms, 15, pixels));
        }
    }

    /** 档位越高越亮、越不透明，颜色从暗红过渡到亮红（ARGB）；绿蓝分量压低，叠在青铜上也不会显成橙色 */
    public static int color(int step)
    {
        float t = step / (float) InscriptionGlow.STEPS;
        int alpha = Math.round(255 * (0.30f + 0.70f * t));
        int red = Math.round(200 + 55 * t);
        int green = Math.round(22 + 38 * t);
        int blue = Math.round(22 + 22 * t);
        return alpha << 24 | red << 16 | green << 8 | blue;
    }
}
