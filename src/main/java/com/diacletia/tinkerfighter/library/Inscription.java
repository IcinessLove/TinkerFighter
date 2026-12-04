package com.diacletia.tinkerfighter.library;

import com.diacletia.tinkerfighter.TinkerFighter;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import slimeknights.tconstruct.library.materials.definition.MaterialId;

import java.util.List;

/**
 * 铭文青铜的五类铭文（设计稿"陶片分类"）：同类任意一片纹样陶片都能压出该类铭文砂模。
 * 每类对应一种材料（沿用匠魂青铜的部件属性）和一个铭文词条。
 */
public enum Inscription
{
    /** 生产：垂钓、佳酿、采矿、麦捆 → 连作 */
    PRODUCTION("production", List.of("angler", "brewer", "miner", "sheaf")),
    /** 战争：弓箭、利刃、头颅、烈焰 → 余威 */
    WAR("war", List.of("archer", "blade", "skull", "burn")),
    /** 情绪：心碎、悲恸、爱心、举臂 → 共鸣 */
    EMOTION("emotion", List.of("heartbreak", "mourner", "heart", "arms_up")),
    /** 生物：狼嚎、危机、嗅探、挚友 → 见闻 */
    CREATURE("creature", List.of("howl", "danger", "sniffer", "friend")),
    /** 探索：探险、树荫、富饶、珍宝 → 拓荒 */
    EXPLORATION("exploration", List.of("explorer", "shelter", "plenty", "prize"));

    private final String name;
    private final List<String> sherds;
    private final MaterialId material;
    private final TagKey<Item> sherdTag;

    Inscription(String name, List<String> sherds)
    {
        this.name = name;
        this.sherds = sherds;
        this.material = new MaterialId(TinkerFighter.MOD_ID, "inscribed_bronze_" + name);
        this.sherdTag = ItemTags.create(TinkerFighter.getResource("sherds/" + name));
    }

    public String getName()
    {
        return name;
    }

    public MaterialId material()
    {
        return material;
    }

    /** 能压出这类铭文砂模的陶片（tinkerfighter:sherds/xxx） */
    public TagKey<Item> sherdTag()
    {
        return sherdTag;
    }

    /** 原版陶片的物品 ID */
    public List<ResourceLocation> sherdItems()
    {
        return sherds.stream().map(sherd -> new ResourceLocation(sherd + "_pottery_sherd")).toList();
    }
}
