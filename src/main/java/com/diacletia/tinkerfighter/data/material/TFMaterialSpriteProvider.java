package com.diacletia.tinkerfighter.data.material;

import com.diacletia.tinkerfighter.TinkerFighter;
import com.diacletia.tinkerfighter.data.client.TFPartSpriteProvider;
import slimeknights.tconstruct.TConstruct;
import slimeknights.tconstruct.library.materials.definition.MaterialId;
import slimeknights.tconstruct.library.client.data.material.AbstractMaterialSpriteProvider;
import slimeknights.tconstruct.library.client.data.spritetransformer.GreyToColorMapping;
import slimeknights.tconstruct.tools.data.material.MaterialIds;
import slimeknights.tconstruct.tools.data.sprite.TinkerMaterialSpriteProvider;
import slimeknights.tconstruct.tools.data.sprite.TinkerPartSpriteProvider;
import slimeknights.tconstruct.tools.stats.GripMaterialStats;
import slimeknights.tconstruct.tools.stats.HandleMaterialStats;
import slimeknights.tconstruct.tools.stats.HeadMaterialStats;
import slimeknights.tconstruct.tools.stats.LimbMaterialStats;
import slimeknights.tconstruct.tools.stats.StatlessMaterialStats;

import static com.diacletia.tinkerfighter.library.TFMaterialIds.*;

/**
 * 材料调色板：runData 时用它把匠魂自带的灰度贴图染色，生成部件、工具、盔甲、锭、块等全部贴图。
 * 6 个色阶依次对应灰度 63 / 102 / 140 / 178 / 216 / 255。
 */
public class TFMaterialSpriteProvider extends AbstractMaterialSpriteProvider
{
    @Override
    public String getName()
    {
        return "TinkerFighter Materials";
    }

    @Override
    protected void addAllMaterials()
    {
        // 液化凋零：炭黑偏紫的黏液
        buildMaterial(LIQUID_WITHER).slime().statType(TFPartSpriteProvider.SLIMEBALL).fallbacks("slime")
                .colorMapper(palette(0xFF141216, 0xFF211E24, 0xFF2F2B33, 0xFF403B45, 0xFF57515D, 0xFF757080));
        // 凋零锭：黑底暗紫红高光
        buildMaterial(WITHERED).meleeHarvest().statType(TinkerPartSpriteProvider.INGOT, TinkerPartSpriteProvider.STORAGE_BLOCK, TFPartSpriteProvider.NUGGET)
                .fallbacks("metal")
                .colorMapper(palette(0xFF0D0B0E, 0xFF1B171C, 0xFF2C2530, 0xFF3E3443, 0xFF5C4B60, 0xFF8A7590));
        // 异晶铜：蓝紫色金属，高光带一点末影青（色相跨度控制在 50° 内，避免一张图里出现两种颜色）
        buildMaterial(XENO_BRONZE).meleeHarvest().ranged().armor().statType(TinkerPartSpriteProvider.INGOT, TinkerPartSpriteProvider.STORAGE_BLOCK, TFPartSpriteProvider.NUGGET)
                .fallbacks("metal")
                .colorMapper(palette(0xFF2E2760, 0xFF3D3780, 0xFF4D4E9E, 0xFF6170B6, 0xFF8494CC, 0xFFBCD6E4));
        // 统帅史莱姆：深紫底色，只有最亮的反光处呈浅金色。
        buildMaterial(EMPEROR_SLIME).meleeHarvest().ranged().armor().statType(TinkerPartSpriteProvider.INGOT, TinkerPartSpriteProvider.STORAGE_BLOCK, TFPartSpriteProvider.NUGGET)
                .fallbacks("metal")
                .colorMapper(palette(0xFF352056, 0xFF522E80, 0xFF7543AD, 0xFF9963CE, 0xFFC697ED, 0xFFFFE5A7));
        // 致毒之骨：骨节保留象牙白，裂隙里透出黄绿色毒液，暗部偏紫。
        buildMaterial(TOXIC_BONE).meleeHarvest().ranged().shieldCore().statType(TFPartSpriteProvider.BONE)
                .fallbacks("bone", "rock")
                .colorMapper(palette(0xFF403048, 0xFF715977, 0xFF789D38, 0xFFB7DF47, 0xFFE7E3C1, 0xFFFFFBE4));
        // 金刚砂：翠绿晶体；比匠魂海晶石更绿，阴影不压到近黑
        buildMaterial(CARBORUNDUM).meleeHarvest().armor().arrowHead().statType(TinkerPartSpriteProvider.STORAGE_BLOCK, TFPartSpriteProvider.GEM)
                .fallbacks("crystal", "metal")
                .colorMapper(palette(0xFF1B3D2B, 0xFF255438, 0xFF316D48, 0xFF40875A, 0xFF5EA676, 0xFF9FD4AE));
        // 覆土钢：带暖调的灰钢
        buildMaterial(CLAY_COATED_STEEL).meleeHarvest().ranged().armor().statType(TinkerPartSpriteProvider.INGOT, TinkerPartSpriteProvider.STORAGE_BLOCK, TFPartSpriteProvider.NUGGET)
                .fallbacks("metal")
                .colorMapper(palette(0xFF26221F, 0xFF3B3632, 0xFF55504A, 0xFF736D66, 0xFF98918A, 0xFFC9C3BB));
        // 待加热的覆土钢：糊着黏土的赭灰色
        buildMaterial(CLAY_COATED_STEEL_UNHEATED).variant().meleeHarvest().ranged().armor().statType(TinkerPartSpriteProvider.INGOT)
                .fallbacks("rock", "metal")
                .colorMapper(palette(0xFF3A2A22, 0xFF5A4234, 0xFF7A5B48, 0xFF94735F, 0xFFAE8F7B, 0xFFCBB2A0));
        // 高碳钢：发蓝的暗色钢
        buildMaterial(HIGH_CARBON_STEEL).meleeHarvest().armor().statType(TinkerPartSpriteProvider.INGOT, TinkerPartSpriteProvider.STORAGE_BLOCK, TFPartSpriteProvider.NUGGET)
                .fallbacks("metal")
                .colorMapper(palette(0xFF17191D, 0xFF25292F, 0xFF363C45, 0xFF4B535E, 0xFF69737F, 0xFF97A2AE));
        // 高速钢：明亮的银青色
        buildMaterial(HIGH_SPEED_STEEL).meleeHarvest().armor().statType(TinkerPartSpriteProvider.INGOT, TinkerPartSpriteProvider.STORAGE_BLOCK, TFPartSpriteProvider.NUGGET)
                .fallbacks("metal")
                .colorMapper(palette(0xFF1E2A33, 0xFF2F4150, 0xFF455D70, 0xFF617D92, 0xFF8CA9BC, 0xFFD2E6F0));
        // 高速钢前体：裹着灵浆的橙色
        buildMaterial(HIGH_SPEED_STEEL_PRECURSOR).variant().meleeHarvest().armor().statType(TinkerPartSpriteProvider.INGOT)
                .fallbacks("slime", "metal")
                .colorMapper(palette(0xFF3A1A0C, 0xFF5E2B12, 0xFF8A4219, 0xFFB45E22, 0xFFD9822F, 0xFFF7B860));
        // 钨钢：深蓝枪灰色，刃口呈冷银色
        buildMaterial(ROTTEN_HIDE).cuirass().statType(TFPartSpriteProvider.HIDE).fallbacks("leather", "cloth")
                .colorMapper(palette(0xFF452B28, 0xFF713C2D, 0xFF965139, 0xFFBE7953, 0xFFABAA58, 0xFFE7D284));
        buildMaterial(PRISMARINE_COPPER).armor().statType(TinkerPartSpriteProvider.INGOT).fallbacks("metal")
                .colorMapper(palette(0xFF253C44, 0xFF28605F, 0xFF35968C, 0xFF54CBBA, 0xFFA5E4C7, 0xFFFFDDAC));
        buildMaterial(GLOW_WOOD).statType(HandleMaterialStats.ID, GripMaterialStats.ID,
                        StatlessMaterialStats.BINDING.getIdentifier(), TFPartSpriteProvider.TIMBER).fallbacks("wood", "stick")
                .colorMapper(palette(0xFF573021, 0xFF894427, 0xFFC27331, 0xFFF4A93E, 0xFFFFDB65, 0xFFFFFAC9));
        buildMaterial(SILKY_CLOTH).cuirass().fallbacks("cloth")
                .colorMapper(palette(0xFF955653, 0xFFB37268, 0xFFD49384, 0xFFE5AEA0, 0xFFF5C7BC, 0xFFFFECE1));
        buildMaterial(TUNGSTEN_STEEL).meleeHarvest().ranged().statType(TinkerPartSpriteProvider.INGOT, TinkerPartSpriteProvider.STORAGE_BLOCK, TFPartSpriteProvider.NUGGET)
                .fallbacks("metal")
                .colorMapper(palette(0xFF111827, 0xFF202B41, 0xFF31415B, 0xFF4C6382, 0xFF8098BD, 0xFFDCEEFF));
        // 钨钢前体：炉热时的暗红至亮橙色
        buildMaterial(TUNGSTEN_STEEL_PRECURSOR).variant().meleeHarvest().ranged().statType(TinkerPartSpriteProvider.INGOT)
                .fallbacks("metal")
                .colorMapper(palette(0xFF321B20, 0xFF572122, 0xFF8C3220, 0xFFC65124, 0xFFEF863D, 0xFFFFD58A));
        // 积竹柲：深红黑色大漆
        buildMaterial(JIZHU).meleeHarvest().ranged().shieldCore().arrowShaft().statType(TFPartSpriteProvider.LACQUER_BLOCK)
                .fallbacks("wood", "stick")
                .colorMapper(palette(0xFF1A0907, 0xFF2E0F0B, 0xFF4A1812, 0xFF6B241A, 0xFF8F3826, 0xFFC2603D));
        // 声波钢：幽匿深青，高光降低饱和度，避免荧光感
        buildMaterial(SONIC_STEEL).meleeHarvest().ranged().armor().statType(TinkerPartSpriteProvider.INGOT, TinkerPartSpriteProvider.STORAGE_BLOCK, TFPartSpriteProvider.NUGGET)
                .fallbacks("metal")
                .colorMapper(palette(0xFF0E3540, 0xFF154A57, 0xFF1D6370, 0xFF2B7F89, 0xFF4AA1A6, 0xFF8FCFCB));
        // 只给新部件生成贴图，沿用仙人掌的纹理和匠魂自带的渲染信息。
        buildMaterial(MaterialIds.cactus).statType(HeadMaterialStats.ID, HandleMaterialStats.ID, StatlessMaterialStats.BINDING.getIdentifier())
                .fallbacks("wood", "stick")
                .transformer(TinkerMaterialSpriteProvider.transformerFromSprite(TConstruct.getResource("generator/cactus"), 0, 0));
        buildMaterial(LILY_PAD).maille().cuirass().fallbacks("vine")
                .colorMapper(palette(0xFF163C2C, 0xFF215337, 0xFF307143, 0xFF488E4C, 0xFF67AC58, 0xFFA7D986));
        // 硬玉：沿用匠魂自己的硬玉调色板，只补本模组新增部件类型的贴图（不写渲染信息，不覆盖匠魂的）
        buildMaterial(JADEITE).statType(HeadMaterialStats.ID, HandleMaterialStats.ID, LimbMaterialStats.ID, GripMaterialStats.ID)
                .fallbacks("crystal", "metal")
                .colorMapper(palette(0xFF009529, 0xFF00AA2C, 0xFF17DD62, 0xFF41F384, 0xFF82F6AD, 0xFFDBFFEB));
        // 冰玉：结着霜的浅青绿，高光近白；同时生成冰玉物品贴图（宝石形）
        // 黄铜：暖黄的铜锌合金，同时生成锭 / 粒 / 块贴图
        buildMaterial(BRASS).statType(HeadMaterialStats.ID, HandleMaterialStats.ID, StatlessMaterialStats.BINDING.getIdentifier(), LimbMaterialStats.ID, GripMaterialStats.ID,
                        TinkerPartSpriteProvider.INGOT, TinkerPartSpriteProvider.STORAGE_BLOCK, TFPartSpriteProvider.NUGGET)
                .fallbacks("metal")
                .colorMapper(palette(0xFF3F2C0C, 0xFF654812, 0xFF8C6A1C, 0xFFB38E2C, 0xFFD6B04A, 0xFFF3DE8E));
        // 灵魂金：被灵魂熏暗的旧金色，同时生成锭 / 粒 / 块贴图
        buildMaterial(SOUL_GOLD).statType(HeadMaterialStats.ID, HandleMaterialStats.ID,
                        TinkerPartSpriteProvider.INGOT, TinkerPartSpriteProvider.STORAGE_BLOCK, TFPartSpriteProvider.NUGGET)
                .fallbacks("metal")
                .colorMapper(palette(0xFF3A2D1A, 0xFF574426, 0xFF765D33, 0xFF977A42, 0xFFB89A56, 0xFFDCC99A));
        buildMaterial(ICE_JADE).statType(HeadMaterialStats.ID, HandleMaterialStats.ID, LimbMaterialStats.ID, GripMaterialStats.ID, TFPartSpriteProvider.GEM)
                .fallbacks("crystal", "metal")
                .colorMapper(palette(0xFF1C4A45, 0xFF2A675F, 0xFF3D8A80, 0xFF5DAEA2, 0xFF8FD3C7, 0xFFE0FAF4));
        // 净琉璃：取自下界之星的青白色，最亮处带一点星心的淡黄；同时生成净琉璃锭贴图
        buildMaterial(JINGLIULI).statType(HeadMaterialStats.ID, HandleMaterialStats.ID, StatlessMaterialStats.BINDING.getIdentifier(), LimbMaterialStats.ID, GripMaterialStats.ID,
                        TinkerPartSpriteProvider.INGOT)
                .maille()
                .fallbacks("crystal", "metal")
                .colorMapper(palette(0xFF3A4E50, 0xFF556B6B, 0xFF6E9494, 0xFF96B0B0, 0xFFC4D2D2, 0xFFF0F4DC));
        // 诱导木：吸饱蘑菇汤的红褐色木头，同时生成诱导木板方块贴图
        buildMaterial(INDUCED_WOOD).statType(HeadMaterialStats.ID, TFPartSpriteProvider.PLANKS).fallbacks("wood", "stick")
                .colorMapper(palette(0xFF36211A, 0xFF563629, 0xFF774D39, 0xFF98674E, 0xFFBA8669, 0xFFE0B596));
        // 黑钢：灰蓝黑
        // 粘稠灵魂：浑浊的灵魂褐色
        buildMaterial(VISCOUS_SOUL).slime().statType(TFPartSpriteProvider.SLIMEBALL).fallbacks("slime")
                .colorMapper(palette(0xFF34281E, 0xFF443428, 0xFF574333, 0xFF6D543F, 0xFF876A50, 0xFFB8A288));
        // 锁链：发蓝的铁灰
        buildMaterial(CHAIN).statType(StatlessMaterialStats.BINDING).laces().fallbacks("metal")
                .colorMapper(palette(0xFF2A2D36, 0xFF363A45, 0xFF454A57, 0xFF565C6B, 0xFF6C7384, 0xFFA3AAB8));
        // 魂灵木：浸透哭泣黑曜石的紫色
        buildMaterial(SOULWOOD).shieldCore().statType(HandleMaterialStats.ID, TFPartSpriteProvider.PLANKS).fallbacks("wood", "stick")
                .colorMapper(palette(0xFF22163A, 0xFF311F52, 0xFF43296E, 0xFF5A388F, 0xFF7550B3, 0xFFB9A2E0));
        // 草绳：四种黏液草丛的颜色，同时生成草绳物品贴图
        buildMaterial(EARTH_GRASS_ROPE).laces().statType(TFPartSpriteProvider.ROPE).fallbacks("vine")
                .colorMapper(palette(0xFF1F4A1A, 0xFF2D6A25, 0xFF3F8A30, 0xFF57A83F, 0xFF7CC75A, 0xFFB5E48C));
        buildMaterial(SKY_GRASS_ROPE).laces().statType(TFPartSpriteProvider.ROPE).fallbacks("vine")
                .colorMapper(palette(0xFF173E4C, 0xFF20596B, 0xFF2D768A, 0xFF4194A6, 0xFF64B5C3, 0xFFA6DDE3));
        buildMaterial(ICHOR_GRASS_ROPE).laces().statType(TFPartSpriteProvider.ROPE).fallbacks("vine")
                .colorMapper(palette(0xFF4A1410, 0xFF6B1F17, 0xFF8C2E1F, 0xFFAD432B, 0xFFCC633F, 0xFFEB9A6A));
        buildMaterial(ENDER_GRASS_ROPE).laces().statType(TFPartSpriteProvider.ROPE).fallbacks("vine")
                .colorMapper(palette(0xFF2E1647, 0xFF432066, 0xFF5A2E85, 0xFF7342A3, 0xFF9262C2, 0xFFC6A2E6));
        // 小麦：麦秆黄
        buildMaterial(WHEAT).laces().fallbacks("vine")
                .colorMapper(palette(0xFF5C4317, 0xFF7E5D20, 0xFFA07A2C, 0xFFBF963B, 0xFFDBB654, 0xFFF4DE8C));
        buildMaterial(BLACK_STEEL).meleeHarvest().ranged().armor()
                .fallbacks("metal")
                .colorMapper(palette(0xFF101013, 0xFF1C1C21, 0xFF2A2A31, 0xFF3A3A43, 0xFF50505B, 0xFF71717E));

        // 琥珀：透亮的橙金色黏液
        buildMaterial(AMBER).slime().fallbacks("slime")
                .colorMapper(palette(0xFF4A2205, 0xFF7A3B08, 0xFFA85A10, 0xFFD07F1C, 0xFFE8A53A, 0xFFF8D27A));
        // 胶合木：浅黄褐色的胶合板，同时生成胶合木板方块贴图
        buildMaterial(GLUED_WOOD).shieldCore().statType(HandleMaterialStats.ID, GripMaterialStats.ID, LimbMaterialStats.ID, TFPartSpriteProvider.PLANKS)
                .fallbacks("wood", "stick")
                .colorMapper(palette(0xFF4E3A1C, 0xFF6F5428, 0xFF927237, 0xFFB39248, 0xFFD0B062, 0xFFEBD596));
        // 蕨编束：蕨叶绿
        buildMaterial(FERN_BUNDLE).statType(HandleMaterialStats.ID, StatlessMaterialStats.BINDING.getIdentifier()).fallbacks("vine", "wood")
                .colorMapper(palette(0xFF1F3A12, 0xFF2D5219, 0xFF3E6B22, 0xFF548A2E, 0xFF6FA83E, 0xFFA2CF6A));
        // 浸脂木：油亮的深琥珀褐色，同时生成浸脂木板方块贴图
        buildMaterial(RESIN_WOOD).shieldCore().statType(HandleMaterialStats.ID, GripMaterialStats.ID, TFPartSpriteProvider.PLANKS).fallbacks("wood", "stick")
                .colorMapper(palette(0xFF2A1406, 0xFF46220B, 0xFF673512, 0xFF8B4C1B, 0xFFB06A2B, 0xFFDDA05A));

        // 松脂球、金合欢胶球（这两种液体没有同名材料，只生成黏液球贴图）：松脂同琥珀，金合欢胶按液体的浅黄色
        buildMaterial(new MaterialId(TinkerFighter.MOD_ID, "pine_resin")).statType(TFPartSpriteProvider.SLIMEBALL).fallbacks("slime")
                .colorMapper(palette(0xFF4A2205, 0xFF7A3B08, 0xFFA85A10, 0xFFD07F1C, 0xFFE8A53A, 0xFFF8D27A));
        buildMaterial(new MaterialId(TinkerFighter.MOD_ID, "acacia_gum")).statType(TFPartSpriteProvider.SLIMEBALL).fallbacks("slime")
                .colorMapper(palette(0xFF5A4716, 0xFF7E6626, 0xFFA38739, 0xFFC4A851, 0xFFE3CB6E, 0xFFF6EAB4));
        // 普通草绳（不是材料，只生成物品贴图）：比大地黏液草绳暗、偏橄榄的草绿
        buildMaterial(new MaterialId(TinkerFighter.MOD_ID, "grass")).statType(TFPartSpriteProvider.ROPE).fallbacks("vine")
                .colorMapper(palette(0xFF2A3D18, 0xFF3C5622, 0xFF51712D, 0xFF6A8E3A, 0xFF87AC4C, 0xFFC2D79A));

        // 矿床提炼出的四种金属：锡银白偏蓝、锌浅蓝灰、铅深蓝紫灰、镍淡黄银白
        metalSprites("tin", palette(0xFF3E4650, 0xFF5B6570, 0xFF7C8792, 0xFFA2ACB5, 0xFFC8D0D6, 0xFFEFF3F5));
        metalSprites("zinc", palette(0xFF3A4648, 0xFF57686B, 0xFF778A8D, 0xFF98ABAD, 0xFFBCCBCC, 0xFFE3ECEC));
        metalSprites("lead", palette(0xFF1F1E2B, 0xFF2E2D3F, 0xFF403F55, 0xFF55556E, 0xFF717391, 0xFF9DA0BC));
        metalSprites("nickel", palette(0xFF4A4636, 0xFF6B6650, 0xFF8E896C, 0xFFB1AC8E, 0xFFD2CEB2, 0xFFF0EEDC));
    }

    /** 只生成锭 / 粒 / 块贴图的金属（锡、锌、铅、镍不是本模组的工具材料） */
    private void metalSprites(String name, GreyToColorMapping palette)
    {
        buildMaterial(new MaterialId(TinkerFighter.MOD_ID, name))
                .statType(TinkerPartSpriteProvider.INGOT, TinkerPartSpriteProvider.STORAGE_BLOCK, TFPartSpriteProvider.NUGGET)
                .fallbacks("metal").colorMapper(palette);
    }

    private static GreyToColorMapping palette(int c63, int c102, int c140, int c178, int c216, int c255)
    {
        return GreyToColorMapping.builderFromBlack()
                .addARGB(63, c63)
                .addARGB(102, c102)
                .addARGB(140, c140)
                .addARGB(178, c178)
                .addARGB(216, c216)
                .addARGB(255, c255)
                .build();
    }
}
