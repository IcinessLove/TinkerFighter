package com.diacletia.tinkerfighter.data.material;

import net.minecraft.data.PackOutput;
import net.minecraftforge.common.crafting.conditions.ModLoadedCondition;
import slimeknights.tconstruct.library.data.material.AbstractMaterialDataProvider;

import com.diacletia.tinkerfighter.library.Inscription;

import static com.diacletia.tinkerfighter.library.TFMaterialIds.*;

/** 材料定义：等级、排序、能否在部件制作台用物品直接制作 */
public class TFMaterialDataProvider extends AbstractMaterialDataProvider
{
    public TFMaterialDataProvider(PackOutput packOutput)
    {
        super(packOutput);
    }

    @Override
    protected void addMaterials()
    {
        addMaterial(LIQUID_WITHER, 4, ORDER_SPECIAL, false);
        addMaterial(WITHERED, 4, ORDER_WEAPON, false);
        addMaterial(XENO_BRONZE, 3, ORDER_SPECIAL, false);
        addMaterial(CARBORUNDUM, 4, ORDER_WEAPON, false);
        addMaterial(CLAY_COATED_STEEL, 3, ORDER_GENERAL, false);
        addMaterial(HIGH_CARBON_STEEL, 3, ORDER_WEAPON, false);
        // 杂物已有同一物品的完整材料定义，不能再注册第二条材料配方。
        addMaterial(SILKY_CLOTH, 3, ORDER_COMPAT, true, false,
                new net.minecraftforge.common.crafting.conditions.NotCondition(new ModLoadedCondition("tinkers_things")));
        addMaterial(TUNGSTEN_STEEL, 5, ORDER_WEAPON, false);
        addMaterial(TOXIC_BONE, 5, ORDER_WEAPON, true);
        addMaterial(EMPEROR_SLIME, 5, ORDER_SPECIAL, false);
        addMaterial(HIGH_SPEED_STEEL, 4, ORDER_HARVEST, false);
        // 积竹柲块在部件制作台使用，1 块 = 1 份材料
        addMaterial(JIZHU, 3, ORDER_BINDING, true);
        addMaterial(SONIC_STEEL, 3, ORDER_SPECIAL, false);
        // 粘稠灵魂：黏液盔甲材料，和液化凋零一样只能浇铸
        addMaterial(VISCOUS_SOUL, 3, ORDER_SPECIAL, false);
        // 锁链：部件制作台直接用原版锁链，1 个 = 1 份，只有绑定结
        addMaterial(CHAIN, 2, ORDER_BINDING, true);
        addMaterial(LILY_PAD, 1, ORDER_BINDING, true);
        addMaterial(ROTTEN_HIDE, 1, ORDER_BINDING, true);
        addMaterial(PRISMARINE_COPPER, 2, ORDER_GENERAL, true);
        addMaterial(GLOW_WOOD, 1, ORDER_GENERAL, true);
        // 魂灵木：部件制作台用魂灵木板，1 块 = 1 份，盾牌基底 + 手柄
        addMaterial(SOULWOOD, 3, ORDER_SPECIAL, true);
        // 黏液靴绑带：草绳 / 小麦在部件制作台使用，1 个 = 1 份
        addMaterial(EARTH_GRASS_ROPE, 1, ORDER_BINDING, true);
        addMaterial(SKY_GRASS_ROPE, 2, ORDER_BINDING, true);
        addMaterial(ICHOR_GRASS_ROPE, 3, ORDER_BINDING, true);
        addMaterial(ENDER_GRASS_ROPE, 4, ORDER_BINDING, true);
        addMaterial(WHEAT, 0, ORDER_BINDING, true);
        // 树脂、树胶材料（第三期）
        addMaterial(AMBER, 1, ORDER_SPECIAL, false);
        addMaterial(GLUED_WOOD, 1, ORDER_GENERAL, true);
        addMaterial(FERN_BUNDLE, 1, ORDER_HARVEST, true);
        addMaterial(RESIN_WOOD, 1, ORDER_GENERAL, true);
        // 冰玉 III、诱导木 I（第五期）：冰玉、诱导木板在部件制作台使用，1 个 = 1 份
        addMaterial(ICE_JADE, 3, ORDER_WEAPON, true);
        addMaterial(INDUCED_WOOD, 1, ORDER_SPECIAL, true);
        // 净琉璃 IV：净琉璃锭在部件制作台使用，1 锭 = 1 份；不能熔化
        addMaterial(JINGLIULI, 4, ORDER_SPECIAL, true);
        // 黄铜 III：熔融黄铜用匠魂自带的；和匠魂的金属一样部件只能浇铸，锭用来修理
        addMaterial(BRASS, 3, ORDER_GENERAL, false);
        // 灵魂金 III：同样只能浇铸部件，锭用来修理
        addMaterial(SOUL_GOLD, 3, ORDER_WEAPON, false);
        // 铭文青铜：五类铭文各一种材料，III 级（同青铜），铭文青铜锭在部件制作台使用，1 锭 = 1 份
        for (Inscription inscription : Inscription.values())
        {
            addMaterial(inscription.material(), 3, ORDER_GENERAL, true);
        }
        // 灾变联动：未安装灾变时不加载
        addMaterial(BLACK_STEEL, 2, ORDER_COMPAT, false, false, new ModLoadedCondition("cataclysm"));
    }

    @Override
    public String getName()
    {
        return "TinkerFighter Materials";
    }
}
