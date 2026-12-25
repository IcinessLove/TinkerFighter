package com.diacletia.tinkerfighter.library;

import com.diacletia.tinkerfighter.TinkerFighter;
import slimeknights.tconstruct.library.materials.definition.MaterialId;
import slimeknights.tconstruct.library.materials.definition.MaterialVariantId;

/** 本模组的匠魂材料 ID */
public final class TFMaterialIds
{
    /** 液化凋零：黏液盔甲材料（tconstruct:slime 属性） */
    public static final MaterialId LIQUID_WITHER = id("liquid_wither");
    /** 凋零锭 IV：液化凋零浇在黑色科林斯青铜上 */
    public static final MaterialId WITHERED = id("withered");
    /** 异晶铜 III：熔融末影浇在紫水晶青铜上 */
    public static final MaterialId XENO_BRONZE = id("xeno_bronze");
    /** 金刚砂 IV：钻石 + 石英合金，宝石 */
    public static final MaterialId CARBORUNDUM = id("carborundum");
    /** 覆土钢 III：铁 + 黏土，加热后淬火 */
    public static final MaterialId CLAY_COATED_STEEL = id("clay_coated_steel");
    /** 高碳钢 III：生铁加热后淬火 */
    public static final MaterialId HIGH_CARBON_STEEL = id("high_carbon_steel");
    /** 丝绢 III，杂物未安装时提供旅行者的衬里属性。 */
    public static final MaterialId SILKY_CLOTH = id("silky_cloth");
    public static final MaterialId ROTTEN_HIDE = id("rotten_hide");
    public static final MaterialId PRISMARINE_COPPER = id("prismarine_copper");
    public static final MaterialId GLOW_WOOD = id("glow_wood");
    /** 钨钢 V：钢系合金，前体在普通熔炉中加热 60 秒后淬火 */
    public static final MaterialId TUNGSTEN_STEEL = id("tungsten_steel");
    public static final MaterialId TOXIC_BONE = id("toxic_bone");
    public static final MaterialId EMPEROR_SLIME = id("emperor_slime");
    /** 高速钢 IV：灵浆浇在高碳钢上，加热后淬火 */
    public static final MaterialId HIGH_SPEED_STEEL = id("high_speed_steel");
    /** 积竹柲 III：乳漆浇在竹板上 */
    public static final MaterialId JIZHU = id("jizhu");
    /** 声波钢 III：黏钢浇在回响碎片上 */
    public static final MaterialId SONIC_STEEL = id("sonic_steel");
    /** 黑钢 II：灾变联动 */
    public static final MaterialId BLACK_STEEL = id("black_steel");
    /** 粘稠灵魂：黏液盔甲材料（tconstruct:slime 属性），液态灵魂 + 毒液 + 焦黑熔石合金 */
    public static final MaterialId VISCOUS_SOUL = id("viscous_soul");
    /** 锁链：部件制作台用原版锁链制作，只有绑定结 */
    public static final MaterialId CHAIN = id("chain");
    /** 荷叶 I：锁链基底 */
    public static final MaterialId LILY_PAD = id("lily_pad");
    /** 魂灵木：熔融哭泣黑曜石浇在诡异木板上，盾牌基底 + 手柄 */
    public static final MaterialId SOULWOOD = id("soulwood");

    /* 黏液靴绑带（tconstruct:laces）材料：草绳由 9 个黏液草丛合成，部件制作台 1 根 = 1 份 */

    /** 大地黏液草绳：大地黏液草丛 */
    public static final MaterialId EARTH_GRASS_ROPE = id("earth_grass_rope");
    /** 碧空粘液草绳：碧空黏液草丛 */
    public static final MaterialId SKY_GRASS_ROPE = id("sky_grass_rope");
    /** 灵浆草绳：黏血草丛 */
    public static final MaterialId ICHOR_GRASS_ROPE = id("ichor_grass_rope");
    /** 末影粘液草绳：末影黏液草丛 */
    public static final MaterialId ENDER_GRASS_ROPE = id("ender_grass_rope");
    /** 小麦：原版小麦直接在部件制作台使用 */
    public static final MaterialId WHEAT = id("wheat");

    /* 树脂、树胶材料（第三期） */

    /** 琥珀：松脂浇进黏液装备的黏液材料（tconstruct:slime 属性） */
    public static final MaterialId AMBER = id("amber");
    /** 胶合木 I：金合欢胶浇木板 / 木质部件，手柄、坚韧手柄、弓把、弓臂 */
    public static final MaterialId GLUED_WOOD = id("glued_wood");
    /** 蕨编束 I：蕨束前体浇松脂，手柄、绑定结 */
    public static final MaterialId FERN_BUNDLE = id("fern_bundle");
    /** 浸脂木 I：松脂浇木板 / 木质手柄、弓把，手柄、弓把 */
    public static final MaterialId RESIN_WOOD = id("resin_wood");
    /** 诱导木 I：木板浇 1000mB 蘑菇汤，只有头部 */
    public static final MaterialId INDUCED_WOOD = id("induced_wood");
    /** 冰玉 III：铸造盆里的普通冰浇 100mB 熔融绿宝石，头部、手柄、弓臂、弓把 */
    public static final MaterialId ICE_JADE = id("ice_jade");
    /** 净琉璃 IV：下界之星浇 100mB 熔融石英得到净琉璃锭，头部、手柄、绑定结、弓臂、弓把、锁链基底 */
    public static final MaterialId JINGLIULI = id("jingliuli");

    /** 黄铜 III：匠魂自带的熔融黄铜（铜 + 锌），头部、手柄、绑定结、弓臂、弓把 */
    public static final MaterialId BRASS = id("brass");
    /** 灵魂金 III：熔融金 + 粘稠灵魂合金，头部、手柄 */
    public static final MaterialId SOUL_GOLD = id("soul_gold");

    /** 硬玉：匠魂 3.12 自带的材料（原本只用于黏液骨架），本模组追加头部 / 手柄 / 弓臂 / 弓把属性 */
    public static final MaterialId JADEITE = new MaterialId("tconstruct", "jadeite");

    /** 仅用于渲染的变体：前体部件（不可组装）的外观 */
    public static final MaterialVariantId CLAY_COATED_STEEL_UNHEATED = MaterialVariantId.create(CLAY_COATED_STEEL, "unheated");
    public static final MaterialVariantId TUNGSTEN_STEEL_PRECURSOR = MaterialVariantId.create(TUNGSTEN_STEEL, "precursor");
    public static final MaterialVariantId HIGH_SPEED_STEEL_PRECURSOR = MaterialVariantId.create(HIGH_SPEED_STEEL, "precursor");

    private TFMaterialIds() {}

    private static MaterialId id(String name)
    {
        return new MaterialId(TinkerFighter.MOD_ID, name);
    }
}
