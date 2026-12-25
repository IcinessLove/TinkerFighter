package com.diacletia.tinkerfighter.data.client;

import com.diacletia.tinkerfighter.TinkerFighter;
import slimeknights.tconstruct.library.client.data.material.AbstractPartSpriteProvider;
import slimeknights.tconstruct.library.materials.stats.MaterialStatsId;

/**
 * 匠魂没有粒和宝石的灰度底图，这里补上两张（由匠魂的 hollow_nugget / hollow_gem 转成 6 阶灰度），黏液球同理（由碧空黏液球转成），
 * 让 MaterialPartTextureGenerator 用材料调色板染色。
 */
public class TFPartSpriteProvider extends AbstractPartSpriteProvider
{
    /** 仅用于贴图生成的"属性类型"：需要粒贴图的材料声明它 */
    public static final MaterialStatsId NUGGET = new MaterialStatsId(TinkerFighter.MOD_ID, "nugget");
    /** 需要宝石贴图的材料声明它 */
    public static final MaterialStatsId GEM = new MaterialStatsId(TinkerFighter.MOD_ID, "gem");
    /** 竹漆复合方块（积竹柲块）：侧面竹篾 + 缠丝箍，端面漆层 / 篾环 / 木芯，底图为手绘灰度 */
    public static final MaterialStatsId LACQUER_BLOCK = new MaterialStatsId(TinkerFighter.MOD_ID, "lacquer_block");
    /** 木板方块（魂灵木板），底图为手绘灰度 */
    public static final MaterialStatsId PLANKS = new MaterialStatsId(TinkerFighter.MOD_ID, "planks");
    /** 草绳物品，底图为手绘灰度 */
    public static final MaterialStatsId ROPE = new MaterialStatsId(TinkerFighter.MOD_ID, "rope");
    /** 黏液球物品，底图由匠魂的碧空黏液球按亮度转成灰度 */
    public static final MaterialStatsId SLIMEBALL = new MaterialStatsId(TinkerFighter.MOD_ID, "slimeball");
    /** 骨头物品，底图为手绘的带毒滴骨节。 */
    public static final MaterialStatsId BONE = new MaterialStatsId(TinkerFighter.MOD_ID, "bone");
    public static final MaterialStatsId HIDE = new MaterialStatsId(TinkerFighter.MOD_ID, "hide");
    public static final MaterialStatsId TIMBER = new MaterialStatsId(TinkerFighter.MOD_ID, "timber");

    public TFPartSpriteProvider()
    {
        super(TinkerFighter.MOD_ID);
    }

    @Override
    public String getName()
    {
        return "TinkerFighter Item Sprites";
    }

    @Override
    protected void addAllSpites()
    {
        addTexture("item/generator/nugget", NUGGET);
        addTexture("item/generator/gem", GEM);
        addTexture("block/generator/jizhu_side", LACQUER_BLOCK);
        addTexture("block/generator/jizhu_end", LACQUER_BLOCK);
        addTexture("block/generator/planks", PLANKS);
        addTexture("item/generator/rope", ROPE);
        addTexture("item/generator/slimeball", SLIMEBALL);
        addTexture("item/generator/bone", BONE);
        addTexture("item/generator/hide", HIDE);
        addTexture("item/generator/timber", TIMBER);
    }
}
