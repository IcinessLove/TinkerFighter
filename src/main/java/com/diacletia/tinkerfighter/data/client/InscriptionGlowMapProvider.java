package com.diacletia.tinkerfighter.data.client;

import com.diacletia.tinkerfighter.TinkerFighter;
import com.diacletia.tinkerfighter.client.ConcealedEdgeModel;
import com.diacletia.tinkerfighter.client.InscriptionGlowModel;
import com.diacletia.tinkerfighter.data.client.InscriptionGlowTextureGenerator.Kind;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.data.CachedOutput;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraftforge.fml.ModList;
import slimeknights.mantle.data.GenericDataProvider;
import slimeknights.tconstruct.library.client.data.material.AbstractPartSpriteProvider;
import slimeknights.tconstruct.library.client.data.material.AbstractPartSpriteProvider.PartSpriteInfo;

import javax.annotation.Nullable;
import java.io.IOException;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;

/**
 * 给匠魂每个工具模型的 modifier model map 加一个常驻的 {@link InscriptionGlowModel}：
 * 读匠魂自带的工具模型（loader 为 tconstruct:tool 的），把能用铭文青铜的部件位（头部、手柄、绑定结、弓臂、弓把）连同贴图列进去。
 * 拉弓、格挡等各帧模型的第一张 map 各不相同，各自写一份，这样发光跟着部件贴图一起换帧；损坏模型不写。
 * 文件和匠魂的同名 map 按键合并，不影响原有的强化贴图。
 * 同一批部件位也写给硬玉【藏锋】的蓄势外观 {@link ConcealedEdgeModel}（只在部件是硬玉时画，蒙版见 {@link ConcealedEdgeTextureGenerator}）。
 */
public class InscriptionGlowMapProvider extends GenericDataProvider
{
    private final AbstractPartSpriteProvider parts;

    public InscriptionGlowMapProvider(PackOutput output, AbstractPartSpriteProvider parts)
    {
        super(output, PackOutput.Target.RESOURCE_PACK, "tinkering/modifiers/sprites");
        this.parts = parts;
    }

    @Override
    public String getName()
    {
        return "TinkerFighter Inscription Glow Model Maps";
    }

    /**
     * 扫描结果
     * @param maps     第一张 map → 发光部件列表
     * @param edgeMaps 第一张 map → 藏锋外观的部件列表（部件位和发光的相同）
     * @param sprites  列表里用到的部件贴图（只给这些做蒙版）
     */
    public record Scan(Map<ResourceLocation, JsonArray> maps, Map<ResourceLocation, JsonArray> edgeMaps, Map<ResourceLocation, Kind> sprites) {}

    /** 读匠魂的工具模型，找出各模型能发光的部件位 */
    public static Scan scan(AbstractPartSpriteProvider parts)
    {
        Map<ResourceLocation, Kind> kinds = new HashMap<>();
        for (PartSpriteInfo part : parts.getSprites())
        {
            Kind kind = InscriptionGlowTextureGenerator.kind(part.getStatTypes());
            if (kind != null)
            {
                kinds.put(part.getPath(), kind);
            }
        }
        // 同一张 map 被多个模型共用时（弩、战镐的烟花火箭模型只换了弓弦）只保留第一份
        Map<ResourceLocation, JsonArray> maps = new TreeMap<>();
        Map<ResourceLocation, JsonArray> edgeMaps = new TreeMap<>();
        Map<ResourceLocation, Kind> used = new TreeMap<>();
        Path root = ModList.get().getModFileById("tconstruct").getFile().findResource("assets", "tconstruct", "models", "item");
        try (Stream<Path> files = Files.walk(root))
        {
            for (Path file : files.filter(path -> path.toString().endsWith(".json")).sorted().toList())
            {
                JsonObject model;
                try (Reader reader = Files.newBufferedReader(file))
                {
                    model = JsonParser.parseReader(reader).getAsJsonObject();
                }
                if (!"tconstruct:tool".equals(GsonHelper.getAsString(model, "loader", "")) || !model.has("modifier_maps"))
                {
                    continue;
                }
                ResourceLocation map = new ResourceLocation(model.getAsJsonArray("modifier_maps").get(0).getAsString());
                if (map.getPath().contains("broken") || maps.containsKey(map))
                {
                    continue;
                }
                JsonArray edgeParts = new JsonArray();
                JsonArray glowParts = glowParts(model, kinds, used, edgeParts);
                if (!glowParts.isEmpty())
                {
                    maps.put(map, glowParts);
                    edgeMaps.put(map, edgeParts);
                }
            }
        }
        catch (IOException e)
        {
            throw new UncheckedIOException(e);
        }
        return new Scan(maps, edgeMaps, used);
    }

    @Override
    public CompletableFuture<?> run(CachedOutput cache)
    {
        Scan scan = scan(parts);
        Map<ResourceLocation, JsonArray> maps = scan.maps();
        List<CompletableFuture<?>> futures = new ArrayList<>();
        maps.forEach((map, glowParts) -> {
            JsonObject glow = new JsonObject();
            glow.addProperty("type", InscriptionGlowModel.ID.toString());
            glow.add("parts", glowParts);
            JsonObject edge = new JsonObject();
            edge.addProperty("type", ConcealedEdgeModel.ID.toString());
            edge.add("parts", scan.edgeMaps().get(map));
            JsonObject constant = new JsonObject();
            constant.add(InscriptionGlowModel.ID.toString(), glow);
            constant.add(ConcealedEdgeModel.ID.toString(), edge);
            JsonObject json = new JsonObject();
            json.add("constant", constant);
            futures.add(saveJson(cache, map, json));
        });
        TinkerFighter.LOGGER.info("Inscription glow: {} tool model maps", maps.size());
        return allOf(futures);
    }

    /** 这个工具模型里会发光的部件位；同时把藏锋外观的同一批部件位填进 edge */
    private static JsonArray glowParts(JsonObject model, Map<ResourceLocation, Kind> kinds, Map<ResourceLocation, Kind> used, JsonArray edge)
    {
        JsonArray result = new JsonArray();
        JsonObject textures = GsonHelper.getAsJsonObject(model, "textures", new JsonObject());
        boolean large = GsonHelper.getAsBoolean(model, "large", false);
        for (JsonElement element : GsonHelper.getAsJsonArray(model, "parts", new JsonArray()))
        {
            JsonObject part = element.getAsJsonObject();
            if (!part.has("index"))
            {
                continue;
            }
            String name = GsonHelper.getAsString(part, "name");
            ResourceLocation small = partSprite(textures, name);
            Kind kind = small == null ? null : kinds.get(small);
            if (kind == null)
            {
                continue;
            }
            used.put(small, kind);
            JsonObject entry = new JsonObject();
            JsonObject edgeEntry = new JsonObject();
            entry.addProperty("index", GsonHelper.getAsInt(part, "index"));
            edgeEntry.addProperty("index", GsonHelper.getAsInt(part, "index"));
            entry.addProperty("texture", InscriptionGlowTextureGenerator.glowTexture(small, null).toString());
            edgeEntry.addProperty("texture", ConcealedEdgeTextureGenerator.edgeTexture(small).toString());
            ResourceLocation largeSprite = large ? partSprite(textures, "large_" + name) : null;
            if (largeSprite != null && kinds.get(largeSprite) == kind)
            {
                used.put(largeSprite, kind);
                entry.addProperty("large", InscriptionGlowTextureGenerator.glowTexture(largeSprite, null).toString());
                edgeEntry.addProperty("large", ConcealedEdgeTextureGenerator.edgeTexture(largeSprite).toString());
            }
            edge.add(edgeEntry);
            if (kind == Kind.HEAD)
            {
                entry.addProperty("inscribed", true);
            }
            result.add(entry);
        }
        return result;
    }

    /** 模型里这个名字的贴图（和部件贴图同名，如 tconstruct:item/tool/pickaxe/head） */
    @Nullable
    private static ResourceLocation partSprite(JsonObject textures, String name)
    {
        String texture = GsonHelper.getAsString(textures, name, null);
        return texture == null ? null : ResourceLocation.tryParse(texture);
    }
}
