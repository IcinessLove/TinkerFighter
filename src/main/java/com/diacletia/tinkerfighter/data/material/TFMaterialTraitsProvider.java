package com.diacletia.tinkerfighter.data.material;

import com.diacletia.tinkerfighter.library.Inscription;
import com.diacletia.tinkerfighter.registry.TFModifiers;
import net.minecraft.data.PackOutput;
import slimeknights.tconstruct.library.data.material.AbstractMaterialDataProvider;
import slimeknights.tconstruct.library.data.material.AbstractMaterialTraitDataProvider;
import slimeknights.tconstruct.tools.TinkerModifiers;
import slimeknights.tconstruct.tools.data.ModifierIds;
import slimeknights.tconstruct.tools.data.material.MaterialIds;
import slimeknights.tconstruct.tools.stats.GripMaterialStats;
import slimeknights.tconstruct.tools.stats.HandleMaterialStats;
import slimeknights.tconstruct.tools.stats.HeadMaterialStats;
import slimeknights.tconstruct.tools.stats.LimbMaterialStats;
import slimeknights.tconstruct.tools.stats.RepairStats;
import slimeknights.tconstruct.tools.stats.SlimeStats;
import slimeknights.tconstruct.tools.stats.StatlessMaterialStats;

import static com.diacletia.tinkerfighter.library.TFMaterialIds.*;
import static slimeknights.tconstruct.library.materials.MaterialRegistry.AMMO;
import static slimeknights.tconstruct.library.materials.MaterialRegistry.ARMOR;
import static slimeknights.tconstruct.library.materials.MaterialRegistry.MELEE_HARVEST;
import static slimeknights.tconstruct.library.materials.MaterialRegistry.RANGED;

/** 材料特性：default 作用于所有部件，perStat 覆盖某一类部件 */
public class TFMaterialTraitsProvider extends AbstractMaterialTraitDataProvider
{
    public TFMaterialTraitsProvider(PackOutput packOutput, AbstractMaterialDataProvider materials)
    {
        super(packOutput, materials);
    }

    @Override
    protected void addMaterialTraits()
    {
        addTraits(LIQUID_WITHER, SlimeStats.ID, TFModifiers.WITHER_HEART);

        addDefaultTraits(WITHERED, TFModifiers.LIONHEART);

        addTraits(XENO_BRONZE, MELEE_HARVEST, TFModifiers.HEX_BLADE);
        addTraits(XENO_BRONZE, RANGED, TFModifiers.HEX_BLADE);
        addTraits(XENO_BRONZE, ARMOR, TFModifiers.HEX_WARD);

        addTraits(CARBORUNDUM, MELEE_HARVEST, TFModifiers.GROOVE);
        addTraits(CARBORUNDUM, ARMOR, TFModifiers.ADAMANT);
        addTraits(CARBORUNDUM, AMMO, TFModifiers.NOTCH);

        addDefaultTraits(CLAY_COATED_STEEL, TFModifiers.HARDENING);

        addDefaultTraits(HIGH_CARBON_STEEL, TFModifiers.BRITTLE);

        addDefaultTraits(SILKY_CLOTH, TFModifiers.SILKITOXIN);
        addDefaultTraits(ROTTEN_HIDE, TFModifiers.STITCHING);
        addDefaultTraits(PRISMARINE_COPPER, TFModifiers.WAVE_DAMPING);
        addDefaultTraits(GLOW_WOOD, TFModifiers.TRACING_LIGHT);
        // 只覆盖防具，保留工具、远程等类别的匠魂词条。
        addTraits(MaterialIds.pewter, ARMOR, TFModifiers.PEWTER_GUARD);
        addTraits(MaterialIds.constantan, ARMOR, TFModifiers.STEADY_STATE);
        addDefaultTraits(TUNGSTEN_STEEL, TFModifiers.EXTREME_HARDNESS);
        addDefaultTraits(TOXIC_BONE, TFModifiers.DEATH_KNELL);
        addTraits(TOXIC_BONE, StatlessMaterialStats.SHIELD_CORE.getIdentifier(), TFModifiers.VIRULENCE);

        addDefaultTraits(EMPEROR_SLIME, TFModifiers.SLIME_ARMY, TinkerModifiers.overslime);
        addTraits(EMPEROR_SLIME, ARMOR, TFModifiers.SLIME_GUARD, TinkerModifiers.overslime);

        addTraits(HIGH_SPEED_STEEL, MELEE_HARVEST, TFModifiers.SWIFT_EDGE);
        addTraits(HIGH_SPEED_STEEL, ARMOR, TFModifiers.SPEED_VIBRATION);

        addTraits(JIZHU, MELEE_HARVEST, TFModifiers.RESILIENT);
        addTraits(JIZHU, RANGED, TFModifiers.RESILIENT);
        addTraits(JIZHU, StatlessMaterialStats.SHIELD_CORE.getIdentifier(), TFModifiers.RECOIL);
        addTraits(JIZHU, AMMO, TFModifiers.RESILIENT);

        addDefaultTraits(SONIC_STEEL, TFModifiers.RESONANCE);
        addDefaultTraits(LILY_PAD, TFModifiers.HYDROPHOBIC);
        addTraits(MaterialIds.turtle, StatlessMaterialStats.MAILLE.getIdentifier(), TFModifiers.NATURAL_GROWTH);
        // 仅工具头、手柄和绑定结改穿刺，弓臂、弓把和肋架继续沿用默认穿甲。
        addTraits(MaterialIds.bone, MELEE_HARVEST, TinkerModifiers.piercing);
        addTraits(MaterialIds.bone, StatlessMaterialStats.ARROW_SHAFT.getIdentifier(), ModifierIds.spike, ModifierIds.cheap);
        addTraits(MaterialIds.cactus, MELEE_HARVEST, TFModifiers.PRICKLY);
        // 只覆盖武器和盾芯，保留烈焰之骨箭杆、肋架的导热。
        addTraits(MaterialIds.blazingBone, MELEE_HARVEST, TFModifiers.CONDUCTING);
        addTraits(MaterialIds.blazingBone, RANGED, TFModifiers.CONDUCTING);
        addTraits(MaterialIds.blazingBone, StatlessMaterialStats.SHIELD_CORE.getIdentifier(), TFModifiers.FLAME_BARRIER);

        // 黑钢：近战/远程为斩杀，护甲沿用匠魂铁的弹射物保护
        addDefaultTraits(BLACK_STEEL, TFModifiers.EXECUTE);
        addTraits(BLACK_STEEL, ARMOR, ModifierIds.projectileProtection);

        addTraits(VISCOUS_SOUL, SlimeStats.ID, TFModifiers.MEMORY);

        // 树脂、树胶材料：胶合木只有一体成型（盾牌基底也是），不继承普通木材的词条
        addTraits(AMBER, SlimeStats.ID, TFModifiers.STILL_FRAME);
        addDefaultTraits(GLUED_WOOD, TFModifiers.MONOLITHIC);
        addDefaultTraits(FERN_BUNDLE, TFModifiers.EFFORTLESS);
        // 浸脂木：手柄、弓把是稳握，盾牌基底是稳架
        addDefaultTraits(RESIN_WOOD, TFModifiers.STEADY_GRIP);
        addTraits(RESIN_WOOD, StatlessMaterialStats.SHIELD_CORE.getIdentifier(), TFModifiers.BRACED);

        // 硬玉（匠魂材料）：头部、手柄、弓臂、弓把由贪婪换成藏锋；生成到 data/tconstruct/…/traits/jadeite.json，
        // 只写 perStat，和匠魂的 default（贪婪）合并，黏液肋架仍是贪婪
        addTraits(JADEITE, HeadMaterialStats.ID, TFModifiers.CONCEALED_EDGE);
        addTraits(JADEITE, HandleMaterialStats.ID, TFModifiers.CONCEALED_EDGE);
        addTraits(JADEITE, LimbMaterialStats.ID, TFModifiers.CONCEALED_EDGE);
        addTraits(JADEITE, GripMaterialStats.ID, TFModifiers.CONCEALED_EDGE);
        addDefaultTraits(ICE_JADE, TFModifiers.FROST_CRACK);
        // 净琉璃：武器部件和锁链基底都是驱散（武器削目标增益，盔甲削自己减益）
        addDefaultTraits(JINGLIULI, TFModifiers.DISPEL);
        addDefaultTraits(INDUCED_WOOD, TFModifiers.MATCHMAKER);
        addDefaultTraits(BRASS, TFModifiers.SOLDER);
        addDefaultTraits(SOUL_GOLD, TFModifiers.VENGEANCE);

        // 铭文青铜：每类铭文替换青铜原有的词条
        addDefaultTraits(Inscription.PRODUCTION.material(), TFModifiers.SUCCESSION);
        addDefaultTraits(Inscription.WAR.material(), TFModifiers.LINGERING_MIGHT);
        addDefaultTraits(Inscription.EMOTION.material(), TFModifiers.CHORUS);
        addDefaultTraits(Inscription.CREATURE.material(), TFModifiers.BESTIARY);
        addDefaultTraits(Inscription.EXPLORATION.material(), TFModifiers.PIONEER);

        // 匠魂的奶酪（弓弦、黏液靴绑带）：生成到 data/tconstruct/…/traits/cheese.json，盖过匠魂的 default，
        // 把匠魂的开胃换成本模组的开胃（食用时随机移除的效果里多了几个武器冷却）
        addDefaultTraits(MaterialIds.cheese, TFModifiers.SAVORY);
        addTraits(CHAIN, StatlessMaterialStats.BINDING.getIdentifier(), TFModifiers.CUT_STRING);
        addTraits(CHAIN, RepairStats.LACES.getId(), TFModifiers.GODSPEED);
        addTraits(SOULWOOD, StatlessMaterialStats.SHIELD_CORE.getIdentifier(), TFModifiers.LEVERAGE);
        addTraits(SOULWOOD, HandleMaterialStats.ID, TFModifiers.FOLLOW_THROUGH);

        // 黏液靴绑带
        addTraits(EARTH_GRASS_ROPE, RepairStats.LACES.getId(), TFModifiers.EARTH_STRIDE);
        addTraits(SKY_GRASS_ROPE, RepairStats.LACES.getId(), TFModifiers.MOONWALK);
        addTraits(ICHOR_GRASS_ROPE, RepairStats.LACES.getId(), TFModifiers.BACKSTEP);
        addTraits(ENDER_GRASS_ROPE, RepairStats.LACES.getId(), TFModifiers.SHADOW_STEP);
        addTraits(WHEAT, RepairStats.LACES.getId(), TFModifiers.WHEAT_SCENT);
    }

    @Override
    public String getName()
    {
        return "TinkerFighter Material Traits";
    }
}
