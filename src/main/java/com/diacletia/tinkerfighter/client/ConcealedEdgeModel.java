package com.diacletia.tinkerfighter.client;

import com.diacletia.tinkerfighter.TinkerFighter;
import com.diacletia.tinkerfighter.content.modifier.ConcealedEdgeModifier;
import com.diacletia.tinkerfighter.library.TFMaterialIds;
import com.mojang.math.Transformation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.Material;
import net.minecraft.resources.ResourceLocation;
import slimeknights.mantle.client.model.util.MantleItemLayerModel;
import slimeknights.mantle.data.loadable.Loadables;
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
 * 硬玉【藏锋】蓄势的外观（工具模型的常驻层，和铭文红光写在同一批 modifier model map 的 constant 里）：
 * 服务端开始计时时在工具上记下开始的游戏刻，客户端据此给每个硬玉部件叠一层自发光的淡玉色蒙版：
 * 持握的 1.5 秒里由弱变强，第 30 刻白光一闪，之后保持明亮直到出手。没有在蓄势、工具损坏时不画。
 */
public record ConcealedEdgeModel(List<Part> parts) implements ModifierModel
{
    public static final ResourceLocation ID = TinkerFighter.getResource("concealed_edge");
    private static final int CHARGE_STEPS = ConcealedEdgeModifier.DISPLAY_CHARGE_STEPS;
    private static final int FLASH_TICKS = ConcealedEdgeModifier.DISPLAY_FLASH_TICKS;

    /**
     * @param index   部件在工具材料表里的位置
     * @param texture 蒙版贴图
     * @param large   大工具手持时用的蒙版，没有就是 null
     */
    public record Part(int index, ResourceLocation texture, @Nullable ResourceLocation large)
    {
        public static final RecordLoadable<Part> LOADABLE = RecordLoadable.create(
                IntLoadable.FROM_ZERO.requiredField("index", Part::index),
                Loadables.RESOURCE_LOCATION.requiredField("texture", Part::texture),
                Loadables.RESOURCE_LOCATION.nullableField("large", Part::large),
                Part::new);
    }

    public static final RecordLoadable<ConcealedEdgeModel> LOADER = RecordLoadable.create(
            Part.LOADABLE.list(1).requiredField("parts", ConcealedEdgeModel::parts), ConcealedEdgeModel::new);

    @Override
    public RecordLoadable<ConcealedEdgeModel> getLoader()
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

    private static boolean isJadeite(IToolStackView tool, Part part)
    {
        return part.index < tool.getMaterials().size() && TFMaterialIds.JADEITE.equals(tool.getMaterial(part.index).getId());
    }

    private int stage(IToolStackView tool)
    {
        if (tool.isBroken())
        {
            return 0;
        }
        int stage = ConcealedEdgeModifier.displayStage(ConcealedEdgeModifier.since(tool.getPersistentData()), gameTime());
        if (stage == 0)
        {
            return 0;
        }
        for (Part part : parts)
        {
            if (isJadeite(tool, part))
            {
                return stage;
            }
        }
        return 0;
    }

    /** 阶段就是缓存键（材料已经在匠魂自己的缓存键里）；不画时返回 null */
    @Nullable
    @Override
    public Object getCacheKey(IToolStackView tool, ModifierEntry entry)
    {
        int stage = stage(tool);
        return stage == 0 ? null : stage;
    }

    @Override
    public void addQuads(IToolStackView tool, ModifierEntry entry, Function<Material, TextureAtlasSprite> spriteGetter, Transformation transforms,
                         boolean isLarge, int startTintIndex, Consumer<Collection<BakedQuad>> quadConsumer, @Nullable ItemLayerPixels pixels)
    {
        int stage = stage(tool);
        if (stage == 0)
        {
            return;
        }
        int color = color(stage);
        for (Part part : parts)
        {
            ResourceLocation texture = isLarge ? part.large : part.texture;
            if (texture == null || !isJadeite(tool, part))
            {
                continue;
            }
            TextureAtlasSprite sprite = spriteGetter.apply(ModifierModel.blockAtlas(texture));
            if (sprite == null || MissingTextureAtlasSprite.getLocation().equals(sprite.contents().name()))
            {
                continue;
            }
            quadConsumer.accept(MantleItemLayerModel.getQuadsForSprite(color, -1, sprite, transforms, 15, pixels));
        }
    }

    /** 蓄势时淡玉色由弱到强；闪光先近乎纯白再回落；就绪后保持中等亮度（ARGB） */
    public static int color(int stage)
    {
        float alpha;
        float white;
        if (stage <= CHARGE_STEPS)
        {
            float t = stage / (float) CHARGE_STEPS;
            alpha = 0.12f + 0.43f * t;
            white = 0.2f * t;
        }
        else if (stage <= CHARGE_STEPS + FLASH_TICKS)
        {
            float t = (stage - CHARGE_STEPS - 1) / (float) (FLASH_TICKS - 1);
            alpha = 0.95f - 0.35f * t;
            white = 1 - 0.8f * t;
        }
        else
        {
            alpha = 0.60f;
            white = 0.2f;
        }
        // 淡玉色 (180, 255, 210) 向白色过渡
        int red = Math.round(180 + 75 * white);
        int green = 255;
        int blue = Math.round(210 + 45 * white);
        return Math.round(255 * alpha) << 24 | red << 16 | green << 8 | blue;
    }
}
