package com.diacletia.tinkerfighter.registry;

import com.diacletia.tinkerfighter.content.modifier.AdamantModifier;
import com.diacletia.tinkerfighter.content.modifier.HydrophobicModifier;
import com.diacletia.tinkerfighter.content.modifier.ShotgunModifier;
import com.diacletia.tinkerfighter.content.modifier.BackstepModifier;
import com.diacletia.tinkerfighter.content.modifier.BracedModifier;
import com.diacletia.tinkerfighter.content.modifier.BrittleModifier;
import com.diacletia.tinkerfighter.content.modifier.ConcealedEdgeModifier;
import com.diacletia.tinkerfighter.content.modifier.ConductingModifier;
import com.diacletia.tinkerfighter.content.modifier.DispelModifier;
import com.diacletia.tinkerfighter.content.modifier.CooledWettingModifier;
import com.diacletia.tinkerfighter.content.modifier.CuredModifier;
import com.diacletia.tinkerfighter.content.modifier.CutStringModifier;
import com.diacletia.tinkerfighter.content.modifier.EffortlessModifier;
import com.diacletia.tinkerfighter.content.modifier.FlameBarrierModifier;
import com.diacletia.tinkerfighter.content.modifier.FrostCrackModifier;
import com.diacletia.tinkerfighter.content.modifier.InscriptionTraits;
import com.diacletia.tinkerfighter.content.modifier.MatchmakerModifier;
import com.diacletia.tinkerfighter.content.modifier.MonolithicModifier;
import com.diacletia.tinkerfighter.content.modifier.SteadyGripModifier;
import com.diacletia.tinkerfighter.content.modifier.StillFrameModifier;
import com.diacletia.tinkerfighter.content.modifier.VengeanceModifier;
import com.diacletia.tinkerfighter.content.modifier.EarthStrideModifier;
import com.diacletia.tinkerfighter.content.modifier.FollowThroughModifier;
import com.diacletia.tinkerfighter.content.modifier.GodspeedModifier;
import com.diacletia.tinkerfighter.content.modifier.LeverageModifier;
import com.diacletia.tinkerfighter.content.modifier.MemoryModifier;
import com.diacletia.tinkerfighter.content.modifier.MoonwalkModifier;
import com.diacletia.tinkerfighter.content.modifier.NaturalGrowthModifier;
import com.diacletia.tinkerfighter.content.modifier.NotchModifier;
import com.diacletia.tinkerfighter.content.modifier.PricklyModifier;
import com.diacletia.tinkerfighter.content.modifier.ExecuteModifier;
import com.diacletia.tinkerfighter.content.modifier.GrooveModifier;
import com.diacletia.tinkerfighter.content.modifier.HardeningModifier;
import com.diacletia.tinkerfighter.content.modifier.HexBladeModifier;
import com.diacletia.tinkerfighter.content.modifier.LionheartModifier;
import com.diacletia.tinkerfighter.content.modifier.ResilientModifier;
import com.diacletia.tinkerfighter.content.modifier.ResonanceModifier;
import com.diacletia.tinkerfighter.content.modifier.ShadowStepModifier;
import com.diacletia.tinkerfighter.content.modifier.LooseKnotModifier;
import com.diacletia.tinkerfighter.content.modifier.SolderModifier;
import com.diacletia.tinkerfighter.content.modifier.SpeedVibrationModifier;
import com.diacletia.tinkerfighter.content.modifier.StatTooltipModifier;
import com.diacletia.tinkerfighter.content.modifier.ExtremeHardnessModifier;
import com.diacletia.tinkerfighter.content.modifier.DeathKnellModifier;
import com.diacletia.tinkerfighter.content.modifier.VirulenceModifier;
import com.diacletia.tinkerfighter.content.modifier.SlimeArmyModifier;
import com.diacletia.tinkerfighter.content.modifier.StitchingModifier;
import com.diacletia.tinkerfighter.content.modifier.WaveDampingModifier;
import com.diacletia.tinkerfighter.content.modifier.TracingLightModifier;
import com.diacletia.tinkerfighter.content.modifier.PewterGuardModifier;
import com.diacletia.tinkerfighter.content.modifier.SteadyStateModifier;
import com.diacletia.tinkerfighter.content.modifier.SlimeGuardModifier;
import com.diacletia.tinkerfighter.content.modifier.SwiftEdgeModifier;
import com.diacletia.tinkerfighter.content.modifier.WheatScentModifier;
import com.diacletia.tinkerfighter.library.TFCooldowns;
import com.diacletia.tinkerfighter.TinkerFighter;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.modifiers.util.StaticModifier;

import static com.diacletia.tinkerfighter.registry.TFRegisters.MODIFIERS;

/** 材料特性（同名特性在不同部件上的不同效果由同一个强化按工具类型区分） */
public final class TFModifiers
{
    /** 凋零之心（液化凋零·黏液盔甲）：致死伤害时免疫，冷却 160 / mdl 秒（全身合计） */
    public static final StaticModifier<StatTooltipModifier> WITHER_HEART = MODIFIERS.register("wither_heart",
            () -> new StatTooltipModifier("modifier.tinkerfighter.wither_heart.stat", level -> new Object[] {fmt(TFCooldowns.WITHER_HEART_SECONDS / level)}, TFEffects.WITHER_HEART_COOLDOWN));
    /** 狮心（凋零锭·近战） */
    public static final StaticModifier<LionheartModifier> LIONHEART = MODIFIERS.register("lionheart", LionheartModifier::new);
    /** 咒刃（异晶铜·近战/远程） */
    public static final StaticModifier<HexBladeModifier> HEX_BLADE = MODIFIERS.register("hex_blade", HexBladeModifier::new);
    /** 咒术护身（异晶铜·护甲）：mdl × 4 点伤害吸收（取最高一件），脱战 20 - mdl 秒后恢复（取全身总和） */
    public static final StaticModifier<StatTooltipModifier> HEX_WARD = MODIFIERS.register("hex_ward",
            () -> new StatTooltipModifier("modifier.tinkerfighter.hex_ward.stat", level -> new Object[] {level * 4}, TFEffects.HEX_WARD_RECHARGE));
    /** 至坚（金刚砂·护甲）：每级在护甲前格挡 0.5 点有来源伤害，最多挡到 0 */
    public static final StaticModifier<AdamantModifier> ADAMANT = MODIFIERS.register("adamant", AdamantModifier::new);
    /** 研槽（金刚砂·近战）：首击留痕，后续近战可换武器触发，按首击等级破抗。 */
    public static final StaticModifier<GrooveModifier> GROOVE = MODIFIERS.register("groove", GrooveModifier::new);
    /** 刻痕（金刚砂·箭头）：弹射物命中叠 mdl 层磨痕 */
    public static final StaticModifier<NotchModifier> NOTCH = MODIFIERS.register("notch", NotchModifier::new);
    /** 硬化（覆土钢·近战/远程/护甲） */
    public static final StaticModifier<HardeningModifier> HARDENING = MODIFIERS.register("hardening", HardeningModifier::new);
    /** 兼容 0.2.15 r2 未重建的旧武器，沿用脆硬的实现和刃口存档。 */
    public static final StaticModifier<BrittleModifier> QUENCHING = MODIFIERS.register("quenching", BrittleModifier::new);
    /** 脆硬（高碳钢·近战 / 护甲） */
    public static final StaticModifier<BrittleModifier> BRITTLE = MODIFIERS.register("brittle", BrittleModifier::new);
    public static final ModifierId WARMTH = new ModifierId(TinkerFighter.MOD_ID, "warmth");
    public static final ModifierId SILKITOXIN = new ModifierId(TinkerFighter.MOD_ID, "silkitoxin");
    public static final StaticModifier<ExtremeHardnessModifier> EXTREME_HARDNESS = MODIFIERS.register("extreme_hardness", ExtremeHardnessModifier::new);
    public static final StaticModifier<DeathKnellModifier> DEATH_KNELL = MODIFIERS.register("death_knell", DeathKnellModifier::new);
    public static final StaticModifier<VirulenceModifier> VIRULENCE = MODIFIERS.register("virulence", VirulenceModifier::new);
    public static final StaticModifier<SlimeArmyModifier> SLIME_ARMY = MODIFIERS.register("slime_army", SlimeArmyModifier::new);
    public static final StaticModifier<SlimeGuardModifier> SLIME_GUARD = MODIFIERS.register("slime_guard", SlimeGuardModifier::new);
    public static final StaticModifier<StitchingModifier> STITCHING = MODIFIERS.register("stitching", StitchingModifier::new);
    public static final StaticModifier<WaveDampingModifier> WAVE_DAMPING = MODIFIERS.register("wave_damping", WaveDampingModifier::new);
    public static final StaticModifier<TracingLightModifier> TRACING_LIGHT = MODIFIERS.register("tracing_light", TracingLightModifier::new);
    public static final StaticModifier<PewterGuardModifier> PEWTER_GUARD = MODIFIERS.register("pewter_guard", PewterGuardModifier::new);
    public static final StaticModifier<SteadyStateModifier> STEADY_STATE = MODIFIERS.register("steady_state", SteadyStateModifier::new);
    /** 迅刃（高速钢·近战） */
    public static final StaticModifier<SwiftEdgeModifier> SWIFT_EDGE = MODIFIERS.register("swift_edge", SwiftEdgeModifier::new);
    /** 速振（高速钢·护甲） */
    public static final StaticModifier<SpeedVibrationModifier> SPEED_VIBRATION = MODIFIERS.register("speed_vibration", SpeedVibrationModifier::new);
    /** 韧挺（积竹柲·近战/远程/箭杆） */
    public static final StaticModifier<ResilientModifier> RESILIENT = MODIFIERS.register("resilient", ResilientModifier::new);
    /** 回弹（积竹柲·盾牌基底 / 层板盔甲基底）：受击时每级 25% 概率让来源获得或叠加挖掘疲劳 */
    public static final StaticModifier<StatTooltipModifier> RECOIL = MODIFIERS.register("recoil",
            () -> new StatTooltipModifier("modifier.tinkerfighter.recoil.stat", level -> new Object[] {25 * level}));
    /** 共振（声波钢·近战/远程/护甲） */
    public static final StaticModifier<ResonanceModifier> RESONANCE = MODIFIERS.register("resonance", ResonanceModifier::new);
    /** 传导（烈焰之骨·近战/远程） */
    public static final StaticModifier<ConductingModifier> CONDUCTING = MODIFIERS.register("conducting", ConductingModifier::new);
    /** 火障（烈焰之骨·盾牌基底） */
    public static final StaticModifier<FlameBarrierModifier> FLAME_BARRIER = MODIFIERS.register("flame_barrier", FlameBarrierModifier::new);
    /** 扎手（仙人掌·头部/手柄/绑定结） */
    public static final StaticModifier<PricklyModifier> PRICKLY = MODIFIERS.register("prickly", PricklyModifier::new);
    /** 霰弹枪（弩）、疏水（荷叶）、自然生长（海龟壳） */
    public static final StaticModifier<ShotgunModifier> SHOTGUN = MODIFIERS.register("shotgun", ShotgunModifier::new);
    public static final StaticModifier<HydrophobicModifier> HYDROPHOBIC = MODIFIERS.register("hydrophobic", HydrophobicModifier::new);
    public static final StaticModifier<NaturalGrowthModifier> NATURAL_GROWTH = MODIFIERS.register("natural_growth", NaturalGrowthModifier::new);
    /** 斩杀（黑钢·近战/远程） */
    public static final StaticModifier<ExecuteModifier> EXECUTE = MODIFIERS.register("execute", ExecuteModifier::new);
    /** 记忆（粘稠灵魂·黏液盔甲）：记住来源 2 × mdl 秒，期间没还手则下一次来自它的伤害击退 -40% */
    public static final StaticModifier<MemoryModifier> MEMORY = MODIFIERS.register("memory", MemoryModifier::new);
    /** 截弦（锁链·绑定结）：满蓄力命中打断拉弓或装弩，同一目标冷却 3 秒 */
    public static final StaticModifier<CutStringModifier> CUT_STRING = MODIFIERS.register("cut_string", CutStringModifier::new);
    /** 借势（魂灵木·盾牌基底 / 层板盔甲基底）：格挡后 10 刻内满蓄反击，攻击回复时间缩短 */
    public static final StaticModifier<LeverageModifier> LEVERAGE = MODIFIERS.register("leverage", LeverageModifier::new);
    /** 顺势一击（魂灵木·手柄）：从没有此特性的物品切换过来时跳过 25% × mdl 的攻击冷却 */
    public static final StaticModifier<FollowThroughModifier> FOLLOW_THROUGH = MODIFIERS.register("follow_through", FollowThroughModifier::new);

    /* 黏液靴绑带（tconstruct:laces） */

    /** 神行（锁链）：骑乘的生物移速 +(10 + 10 × mdl)% */
    public static final StaticModifier<GodspeedModifier> GODSPEED = MODIFIERS.register("godspeed", GodspeedModifier::new);
    /** 大地之行（大地黏液草绳）：连续疾跑 3 秒移速线性升到 +(10 + 5 × mdl)% */
    public static final StaticModifier<EarthStrideModifier> EARTH_STRIDE = MODIFIERS.register("earth_stride", EarthStrideModifier::new);
    /** 太空步（碧空粘液草绳）：下落时空中操控加速度 +(20 + 15 × mdl)% */
    public static final StaticModifier<MoonwalkModifier> MOONWALK = MODIFIERS.register("moonwalk", MoonwalkModifier::new);
    /** 后撤步（灵浆草绳）：地面主动后退速度 +(5 + 5 × mdl)% */
    public static final StaticModifier<BackstepModifier> BACKSTEP = MODIFIERS.register("backstep", BackstepModifier::new);
    /** 影步（末影粘液草绳）：掉出世界底部时回到最后的落脚点，冷却 30 + 90 / mdl 秒 */
    public static final StaticModifier<ShadowStepModifier> SHADOW_STEP = MODIFIERS.register("shadow_step", ShadowStepModifier::new);
    /** 麦香（小麦）：手持食物时动物被吸引的范围 +4 × mdl 格 */
    public static final StaticModifier<WheatScentModifier> WHEAT_SCENT = MODIFIERS.register("wheat_scent", WheatScentModifier::new);
    /**
     * 开胃（匠魂奶酪·弓弦 / 绑带）：数据驱动，见 data/tinkerfighter/tinkering/modifiers/savory.json。
     * 照抄匠魂的开胃，只把食用时的随机移除换成 CheeseCureModule（候选里多了咒刃、迅刃、顺势一击的冷却）
     */
    public static final ModifierId SAVORY = new ModifierId(TinkerFighter.MOD_ID, "savory");

    /** 定格（琥珀·黏液装备）：+(1 + mdl) 护甲值，生命恢复 × (1 - 10% - 10% × mdl)，多件相乘 */
    public static final StaticModifier<StillFrameModifier> STILL_FRAME = MODIFIERS.register("still_frame", StillFrameModifier::new);
    /** 一体成型（胶合木·手柄 / 弓把 / 弓臂 / 盾牌基底）：固化后工具上等级最高的词条 + mdl */
    public static final StaticModifier<MonolithicModifier> MONOLITHIC = MODIFIERS.register("monolithic", MonolithicModifier::new);
    /** 已固化：胶合木工具与胶合木板组合后加上，之后不能更换任何部件 */
    public static final StaticModifier<CuredModifier> CURED = MODIFIERS.register("cured", CuredModifier::new);
    /** 省力（蕨编束·手柄 / 绑定结）：挖掘、近战的饥饿消耗 -15% × mdl，最多 -60% */
    public static final StaticModifier<EffortlessModifier> EFFORTLESS = MODIFIERS.register("effortless", EffortlessModifier::new);
    /** 稳握（浸脂木·手柄 / 弓把）：站稳持握时受到的水平击退 -15% × mdl，最多 -30% */
    public static final StaticModifier<SteadyGripModifier> STEADY_GRIP = MODIFIERS.register("steady_grip", SteadyGripModifier::new);
    /** 稳架（浸脂木·盾牌基底）：站稳举盾 15 刻后架稳，此时被破盾，禁用时间 -20%，每件稳架盔甲再 -5%，最多 -30% */
    public static final StaticModifier<BracedModifier> BRACED = MODIFIERS.register("braced", BracedModifier::new);

    /* 铭文青铜（第四期）：每类铭文一个词条 */

    /** 连作（生产铭文）：周围同种资源越多挖得越快，每块 1 层 × mdl，最多 12 层 */
    public static final StaticModifier<InscriptionTraits.Succession> SUCCESSION = MODIFIERS.register("succession", InscriptionTraits.Succession::new);
    /** 余威（战争铭文）：击杀充能，近战伤害 +(8% + 12% × mdl) × 充能 / 100 */
    public static final StaticModifier<InscriptionTraits.LingeringMight> LINGERING_MIGHT = MODIFIERS.register("lingering_might", InscriptionTraits.LingeringMight::new);
    /** 共鸣（情绪铭文）：全服持有共鸣工具的人数越多，近战伤害 / 攻速 / 弹射物初速度 / 挖速越高 */
    public static final StaticModifier<InscriptionTraits.Chorus> CHORUS = MODIFIERS.register("chorus", InscriptionTraits.Chorus::new);
    /** 见闻（生物铭文）：每击杀一种新生物，挖速与近战伤害 +1%，最多 12% × mdl */
    public static final StaticModifier<InscriptionTraits.Bestiary> BESTIARY = MODIFIERS.register("bestiary", InscriptionTraits.Bestiary::new);
    /** 拓荒（探索铭文）：在少有人活动的区块里移速、挖速、物理吸血更高 */
    public static final StaticModifier<InscriptionTraits.Pioneer> PIONEER = MODIFIERS.register("pioneer", InscriptionTraits.Pioneer::new);

    /* 硬玉、冰玉、诱导木（第五期） */

    /** 藏锋（匠魂硬玉·头部 / 手柄 / 弓臂 / 弓把）：满蓄力后持握 1.5 秒，下一击 +2 × mdl 条件伤害、+0.20 水平击退 */
    public static final StaticModifier<ConcealedEdgeModifier> CONCEALED_EDGE = MODIFIERS.register("concealed_edge", ConcealedEdgeModifier::new);
    /** 凝裂（冰玉）：命中立即留纹，跨武器满蓄力碎冰，每级增加 10% 甲前物理伤害。 */
    public static final StaticModifier<FrostCrackModifier> FROST_CRACK = MODIFIERS.register("frost_crack", FrostCrackModifier::new);
    /** 催情（诱导木·头部）：满蓄力命中动物，剩余繁殖冷却 × 0.5^mdl */
    public static final StaticModifier<MatchmakerModifier> MATCHMAKER = MODIFIERS.register("matchmaker", MatchmakerModifier::new);
    /** 驱散（净琉璃）：武器命中削目标 mdl 级增益（含牛奶清除不了的）；盔甲被生物命中时削自己 mdl 级减益（冷却除外） */
    public static final StaticModifier<DispelModifier> DISPEL = MODIFIERS.register("dispel", DispelModifier::new);

    /** 活结（远古兽皮）：在两种工匠砧换件时取回旧部件 */
    public static final StaticModifier<LooseKnotModifier> LOOSE_KNOT = MODIFIERS.register("loose_knot", LooseKnotModifier::new);

    /** 钎料（黄铜）：强化材料返还比例为 20% + 每级 10%，最多 80%，同种物品合计后向下取整 */
    public static final StaticModifier<SolderModifier> SOLDER = MODIFIERS.register("solder", SolderModifier::new);
    /** 复仇（灵魂金·头部 / 手柄）：记下锻造者最近 5 次被谁杀死，攻击匹配的目标时每条 +5% × mdl 伤害 */
    public static final StaticModifier<VengeanceModifier> VENGEANCE = MODIFIERS.register("vengeance", VengeanceModifier::new);

    /** 润湿（替换匠魂润湿的强化配方）：受伤时用储罐里的流体打湿自己，打湿后 5 秒内置冷却 */
    public static final StaticModifier<CooledWettingModifier> WETTING = MODIFIERS.register("wetting", CooledWettingModifier::new);

    private TFModifiers() {}

    static void init() {}

    private static String fmt(float value)
    {
        return String.format("%.1f", value);
    }
}
