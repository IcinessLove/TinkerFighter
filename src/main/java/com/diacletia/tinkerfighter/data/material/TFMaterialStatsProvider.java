package com.diacletia.tinkerfighter.data.material;

import net.minecraft.data.PackOutput;
import slimeknights.tconstruct.library.data.material.AbstractMaterialDataProvider;
import slimeknights.tconstruct.library.data.material.AbstractMaterialStatsDataProvider;
import slimeknights.tconstruct.library.materials.definition.MaterialId;
import slimeknights.tconstruct.tools.data.material.MaterialIds;
import slimeknights.tconstruct.tools.stats.GripMaterialStats;
import slimeknights.tconstruct.tools.stats.HandleMaterialStats;
import slimeknights.tconstruct.tools.stats.HeadMaterialStats;
import slimeknights.tconstruct.tools.stats.LimbMaterialStats;
import slimeknights.tconstruct.tools.stats.PlatingMaterialStats;
import slimeknights.tconstruct.tools.stats.RepairStats;
import slimeknights.tconstruct.tools.stats.SlimeStats;
import slimeknights.tconstruct.tools.stats.StatlessMaterialStats;

import com.diacletia.tinkerfighter.library.Inscription;

import static com.diacletia.tinkerfighter.library.TFMaterialIds.*;
import static net.minecraft.world.item.Tiers.DIAMOND;
import static net.minecraft.world.item.Tiers.GOLD;
import static net.minecraft.world.item.Tiers.IRON;
import static net.minecraft.world.item.Tiers.NETHERITE;
import static net.minecraft.world.item.Tiers.STONE;
import static net.minecraft.world.item.Tiers.WOOD;

/**
 * 材料数值，全部取自设计稿。
 * 手柄的百分比写成倍率（+10% = 1.1）；盔甲耐久按 头/胸/腿/靴 分别给出，盾牌耐久按匠魂惯例取胸甲 × 1.125。
 * 击退抗性：匠魂提示框把数值 ×10 显示，设计稿的"0.5"对应这里的 0.05。
 */
public class TFMaterialStatsProvider extends AbstractMaterialStatsDataProvider
{
    public TFMaterialStatsProvider(PackOutput packOutput, AbstractMaterialDataProvider materials)
    {
        super(packOutput, materials);
    }

    @Override
    protected void addMaterialStats()
    {
        // 液化凋零：黏液盔甲
        addMaterialStats(LIQUID_WITHER, new SlimeStats(300, 0));

        // 凋零锭 IV
        addMaterialStats(WITHERED,
                new HeadMaterialStats(1500, 9.0f, NETHERITE, 3.5f),
                handle(1.10f, 1.00f, 1.10f, 1.10f),
                StatlessMaterialStats.BINDING);

        addMaterialStats(SILKY_CLOTH, StatlessMaterialStats.CUIRASS);
        addMaterialStats(ROTTEN_HIDE, StatlessMaterialStats.CUIRASS);
        armor(PRISMARINE_COPPER, new int[] {220, 320, 300, 260}, new float[] {2, 5, 4, 2}, 1f, 0.05f);
        addMaterialStats(GLOW_WOOD, handle(0.90f, 1.00f, 1.05f, 1.05f),
                StatlessMaterialStats.BINDING, new GripMaterialStats(-0.10f, 0f, 0f));
        addMaterialStats(MaterialIds.constantan,
                new PlatingMaterialStats(PlatingMaterialStats.CHESTPLATE, 400, 6, 2f, 0.05f),
                new PlatingMaterialStats(PlatingMaterialStats.BOOTS, 325, 2, 2f, 0.05f));
        // 钨钢 V
        addMaterialStats(TUNGSTEN_STEEL,
                new HeadMaterialStats(1650, 9f, NETHERITE, 4f),
                handle(1.20f, 1.25f, 1.00f, 1.00f),
                StatlessMaterialStats.BINDING,
                new LimbMaterialStats(1650, 0.05f, 0.15f, 0.00f),
                new GripMaterialStats(0.20f, 0.15f, 4f));

        // 致毒之骨 V：保留三次命中的速度优势，直伤让位给催命。
        addMaterialStats(TOXIC_BONE,
                new HeadMaterialStats(800, 7.5f, NETHERITE, 3.0f),
                handle(0.90f, 1.05f, 1.20f, 1.00f),
                StatlessMaterialStats.BINDING,
                new LimbMaterialStats(800, 0.20f, 0.00f, 0.05f),
                new GripMaterialStats(-0.10f, 0.10f, 3.0f),
                StatlessMaterialStats.SHIELD_CORE);

        // 统帅史莱姆 V
        addMaterialStats(EMPEROR_SLIME,
                new HeadMaterialStats(1500, 8.5f, NETHERITE, 3.75f),
                handle(1.10f, 1.15f, 1.10f, 1.10f),
                StatlessMaterialStats.BINDING,
                new LimbMaterialStats(1500, 0.10f, 0.10f, 0.05f),
                new GripMaterialStats(0.15f, 0.10f, 3.75f));
        armor(EMPEROR_SLIME, new int[] {495, 720, 675, 585}, new float[] {2, 7, 5, 2}, 2f, 0.05f);

        // 异晶铜 III
        addMaterialStats(XENO_BRONZE,
                new HeadMaterialStats(600, 6.0f, DIAMOND, 1.75f),
                handle(0.90f, 1.05f, 1.05f, 1.10f),
                StatlessMaterialStats.BINDING,
                new LimbMaterialStats(600, -0.15f, 0.15f, 0f),
                new GripMaterialStats(-0.10f, 0.20f, 1.75f));
        armor(XENO_BRONZE, new int[] {388, 448, 420, 404}, new float[] {2, 6, 5, 2}, 2f, 0f);

        // 金刚砂 IV（宝石）
        addMaterialStats(CARBORUNDUM,
                new HeadMaterialStats(2000, 10.0f, NETHERITE, 3.0f),
                handle(1.20f, 1.15f, 1.00f, 1.20f),
                StatlessMaterialStats.BINDING,
                StatlessMaterialStats.ARROW_HEAD);
        armor(CARBORUNDUM, new int[] {540, 690, 650, 605}, new float[] {2, 7, 5, 2}, 1f, 0f);

        // 覆土钢 III
        addMaterialStats(CLAY_COATED_STEEL,
                new HeadMaterialStats(500, 7.0f, DIAMOND, 2.5f),
                handle(1.15f, 1.10f, 1.00f, 1.10f),
                StatlessMaterialStats.BINDING,
                new LimbMaterialStats(500, -0.15f, 0.10f, 0f),
                new GripMaterialStats(0.10f, 0f, 2.5f));
        armor(CLAY_COATED_STEEL, new int[] {200, 320, 280, 220}, new float[] {2, 5, 4, 2}, 1f, 0f);

        // 高碳钢 III
        addMaterialStats(HIGH_CARBON_STEEL,
                new HeadMaterialStats(500, 8.0f, DIAMOND, 3.0f),
                handle(1.00f, 1.20f, 0.95f, 1.20f),
                StatlessMaterialStats.BINDING);
        armor(HIGH_CARBON_STEEL, new int[] {250, 350, 320, 280}, new float[] {2, 7, 5, 2}, 0f, 0.05f);

        // 高速钢 IV
        addMaterialStats(HIGH_SPEED_STEEL,
                new HeadMaterialStats(1000, 8.0f, DIAMOND, 3.25f),
                handle(1.00f, 1.15f, 1.05f, 1.20f),
                StatlessMaterialStats.BINDING);
        armor(HIGH_SPEED_STEEL, new int[] {300, 400, 470, 330}, new float[] {2, 7, 5, 2}, 2f, 0.05f);

        // 积竹柲 III：远程数值设计稿未给出，参照匠魂竹子按 III 级上调
        addMaterialStats(JIZHU,
                new HeadMaterialStats(300, 2.0f, STONE, 1.25f),
                handle(1.40f, 1.20f, 0.95f, 0.90f),
                StatlessMaterialStats.BINDING,
                new LimbMaterialStats(300, 0.10f, 0f, 0f),
                new GripMaterialStats(0.20f, 0.10f, 1.25f),
                StatlessMaterialStats.SHIELD_CORE,
                StatlessMaterialStats.ARROW_SHAFT);

        // 声波钢 III
        addMaterialStats(SONIC_STEEL,
                new HeadMaterialStats(1000, 6.0f, DIAMOND, 2.5f),
                handle(1.10f, 1.00f, 1.15f, 1.10f),
                StatlessMaterialStats.BINDING,
                new LimbMaterialStats(1000, 0.10f, -0.05f, 0.10f),
                new GripMaterialStats(0.10f, 0f, 2.5f));
        // 声波钢和高速钢头部耐久都是 1000，沿用相同的护甲耐久。
        armor(SONIC_STEEL, new int[] {300, 400, 470, 330}, new float[] {2, 7, 5, 2}, 2f, 0f);

        // 仙人掌保留匠魂原有的弓臂、弓把、箭杆和盾牌基底。
        addMaterialStats(MaterialIds.cactus,
                new HeadMaterialStats(100, 2.0f, WOOD, 1.75f),
                handle(0.90f, 1.15f, 0.90f, 0.80f),
                StatlessMaterialStats.BINDING);
        addMaterialStats(LILY_PAD, StatlessMaterialStats.MAILLE, StatlessMaterialStats.CUIRASS);

        // 硬玉（匠魂 3.12 材料）：追加的属性会和匠魂自带的黏液骨架属性合并
        addMaterialStats(JADEITE,
                new HeadMaterialStats(825, 5.5f, DIAMOND, 2.75f),
                handle(1.20f, 1.10f, 0.90f, 0.90f),
                new LimbMaterialStats(825, -0.15f, -0.05f, 0.15f),
                new GripMaterialStats(0.20f, 0.10f, 2.75f));

        // 殷钢（匠魂材料）：头部耐久 630 → 800，其余照抄匠魂；和匠魂自带的属性按字段合并
        addMaterialStats(MaterialIds.invar, new HeadMaterialStats(800, 5.5f, DIAMOND, 2.5f));
        // 纳瓦特尔、玛玉灵（匠魂材料）：手柄攻击加成 +25% → +20%、+20% → +25%，耐久、攻速、挖掘速度照抄匠魂；
        // 纳瓦特尔头部攻击 3.0 → 2.5，耐久、挖掘速度、挖掘等级照抄匠魂（弓把近战伤害仍是 3.0）
        addMaterialStats(MaterialIds.nahuatl,
                new HeadMaterialStats(350, 4.5f, DIAMOND, 2.5f),
                handle(0.90f, 1.20f, 0.90f, 1.00f));
        addMaterialStats(MaterialIds.manyullyn, handle(1.10f, 1.25f, 0.95f, 0.90f));

        // 骑士史莱姆只改手柄攻击，耐久 -5%、攻速和挖速 +15% 沿用匠魂。
        addMaterialStats(MaterialIds.knightslime, handle(0.95f, 1.05f, 1.15f, 1.15f));

        // 冰玉 III：头部、手柄、弓臂、弓把
        addMaterialStats(ICE_JADE,
                new HeadMaterialStats(720, 6.0f, DIAMOND, 2.5f),
                handle(1.10f, 1.20f, 0.85f, 1.00f),
                new LimbMaterialStats(720, 0f, -0.05f, 0.10f),
                new GripMaterialStats(0.10f, 0.05f, 2.5f));
        // 净琉璃 IV：头部、手柄、绑定结、弓臂、弓把、锁链基底
        // 弓把的耐久在匠魂里是百分比，跟手柄一样 -40%；200 点耐久给弓臂；弓把近战伤害按匠魂惯例等于头部攻击
        addMaterialStats(JINGLIULI,
                new HeadMaterialStats(200, 6.0f, GOLD, 3.5f),
                handle(0.60f, 1.20f, 1.00f, 1.10f),
                StatlessMaterialStats.BINDING,
                new LimbMaterialStats(200, -0.10f, 0.10f, 0.05f),
                new GripMaterialStats(-0.40f, 0.15f, 3.5f),
                StatlessMaterialStats.MAILLE);
        // 诱导木 I：只有头部
        addMaterialStats(INDUCED_WOOD, new HeadMaterialStats(60, 1.0f, WOOD, 1.75f));
        // 黄铜 III：头部、手柄、绑定结、弓臂、弓把
        addMaterialStats(BRASS,
                new HeadMaterialStats(520, 7.0f, DIAMOND, 1.75f),
                handle(1.20f, 0.90f, 1.00f, 1.20f),
                StatlessMaterialStats.BINDING,
                new LimbMaterialStats(520, 0.05f, -0.10f, 0.15f),
                new GripMaterialStats(0.10f, 0.20f, 1.75f));
        // 灵魂金 III：头部、手柄
        addMaterialStats(SOUL_GOLD,
                new HeadMaterialStats(350, 6.0f, IRON, 2.5f),
                handle(0.80f, 1.00f, 1.10f, 0.90f));

        // 黑钢 II：一切与匠魂铁相同
        addMaterialStats(BLACK_STEEL,
                new HeadMaterialStats(250, 6.0f, IRON, 2.0f),
                handle(1.10f, 1.00f, 1.00f, 1.00f),
                StatlessMaterialStats.BINDING,
                new LimbMaterialStats(250, -0.2f, 0.1f, 0f),
                new GripMaterialStats(0.1f, 0f, 2.0f));
        armor(BLACK_STEEL, new int[] {165, 240, 225, 195}, new float[] {2, 5, 4, 2}, 0f, 0f);

        // 粘稠灵魂：黏液盔甲（设计稿没给数值：耐久 200、黏液覆层 100，介于大地黏液和灵浆之间）
        addMaterialStats(VISCOUS_SOUL, new SlimeStats(200, 100));
        // 锁链：绑定结 + 黏液靴绑带（绑带只有修复量：一个锁链修复多少耐久，取匠魂铁的 250）
        addMaterialStats(CHAIN, StatlessMaterialStats.BINDING, RepairStats.laces(250));
        // 魂灵木：盾牌基底（层板盔甲的第三个部件也是盾牌基底）+ 手柄
        addMaterialStats(SOULWOOD, StatlessMaterialStats.SHIELD_CORE, handle(1.15f, 1.10f, 1.05f, 1.15f));

        // 黏液靴绑带材料（设计稿没给修复量，参照匠魂的藤蔓 75~180、线 140）
        // 琥珀：黏液材料，耐久 150、黏液覆层 0
        addMaterialStats(AMBER, new SlimeStats(150, 0));
        // 胶合木：手柄同普通木柄；弓把 -10% 耐久、-0.05 精确度；弓臂 60 耐久、-0.10 拉弓速度、-0.05 初速度；盾牌基底（无数值）
        addMaterialStats(GLUED_WOOD,
                handle(1.00f, 1.00f, 1.00f, 1.00f),
                new GripMaterialStats(-0.10f, -0.05f, 0f),
                new LimbMaterialStats(60, -0.10f, -0.05f, 0f),
                StatlessMaterialStats.SHIELD_CORE);
        // 蕨编束：手柄 +10% 耐久；绑定结只提供词条
        addMaterialStats(FERN_BUNDLE, handle(1.10f, 1.00f, 1.00f, 1.00f), StatlessMaterialStats.BINDING);
        // 浸脂木：手柄 +20% 耐久；弓把 +20% 耐久、+0.05 精确度；盾牌基底（无数值）
        addMaterialStats(RESIN_WOOD, handle(1.20f, 1.00f, 1.00f, 1.00f), new GripMaterialStats(0.20f, 0.05f, 0f), StatlessMaterialStats.SHIELD_CORE);
        // 铭文青铜：沿用匠魂青铜的工具部件属性（头部、手柄、绑定结、弓臂、弓把；铭文词条只对工具有意义，不做盔甲）
        for (Inscription inscription : Inscription.values())
        {
            addMaterialStats(inscription.material(),
                    new HeadMaterialStats(760, 6.5f, DIAMOND, 2.25f),
                    handle(1.10f, 1.00f, 1.00f, 1.05f),
                    StatlessMaterialStats.BINDING,
                    new LimbMaterialStats(760, -0.10f, 0.15f, -0.10f),
                    new GripMaterialStats(0.10f, 0f, 2.25f));
        }
        addMaterialStats(EARTH_GRASS_ROPE, RepairStats.laces(120));
        addMaterialStats(SKY_GRASS_ROPE, RepairStats.laces(150));
        addMaterialStats(ICHOR_GRASS_ROPE, RepairStats.laces(165));
        addMaterialStats(ENDER_GRASS_ROPE, RepairStats.laces(180));
        addMaterialStats(WHEAT, RepairStats.laces(60));
    }

    /** 手柄倍率：耐久、攻击伤害、攻击速度、挖掘速度 */
    private static HandleMaterialStats handle(float durability, float attackDamage, float attackSpeed, float miningSpeed)
    {
        return HandleMaterialStats.multipliers().durability(durability).attackDamage(attackDamage).attackSpeed(attackSpeed).miningSpeed(miningSpeed).build();
    }

    /**
     * 盔甲：durability / armor 依次为 头盔、胸甲、护腿、靴子；同时生成盾牌镀层与锁链甲（无数值）
     */
    private void armor(MaterialId material, int[] durability, float[] armor, float toughness, float knockbackResistance)
    {
        int shield = Math.round(durability[1] * 1.125f);
        addMaterialStats(material,
                new PlatingMaterialStats(PlatingMaterialStats.HELMET, durability[0], armor[0], toughness, knockbackResistance),
                new PlatingMaterialStats(PlatingMaterialStats.CHESTPLATE, durability[1], armor[1], toughness, knockbackResistance),
                new PlatingMaterialStats(PlatingMaterialStats.LEGGINGS, durability[2], armor[2], toughness, knockbackResistance),
                new PlatingMaterialStats(PlatingMaterialStats.BOOTS, durability[3], armor[3], toughness, knockbackResistance),
                new PlatingMaterialStats(PlatingMaterialStats.SHIELD, shield, 0, toughness, knockbackResistance),
                StatlessMaterialStats.MAILLE);
    }

    @Override
    public String getName()
    {
        return "TinkerFighter Material Stats";
    }
}
