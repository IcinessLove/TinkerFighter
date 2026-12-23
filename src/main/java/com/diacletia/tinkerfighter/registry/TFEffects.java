package com.diacletia.tinkerfighter.registry;

import com.diacletia.tinkerfighter.content.effect.BleedingEffect;
import com.diacletia.tinkerfighter.content.effect.CooldownEffect;
import com.diacletia.tinkerfighter.content.effect.TFMobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraftforge.registries.RegistryObject;

import static com.diacletia.tinkerfighter.registry.TFRegisters.MOB_EFFECTS;

/** 状态效果。图标在 textures/mob_effect/，由匠魂自带的效果图标重新着色得到 */
public final class TFEffects
{
    /** 狮心：每级 +1 护甲值（原版按 amplifier + 1 自动缩放） */
    public static final RegistryObject<TFMobEffect> LIONHEART = MOB_EFFECTS.register("lionheart", () ->
            (TFMobEffect) new TFMobEffect(MobEffectCategory.BENEFICIAL, 0xE8B23A, true)
                    .addAttributeModifier(Attributes.ARMOR, "c1e0b7a2-5f3d-4b8e-9a61-2d7f4e8c3b19", 1.0, Operation.ADDITION));
    /** 破抗：研槽叠满 2 层磨痕后 3 秒，受到直接近战物理伤害时每级降低 2 点有效保护（在 TFProtection 里结算） */
    public static final RegistryObject<TFMobEffect> ARMOR_BREAK = MOB_EFFECTS.register("armor_break", () ->
            new TFMobEffect(MobEffectCategory.HARMFUL, 0x5EC28A, true));
    /** 流血：高碳钢护甲转化的延迟伤害 */
    public static final RegistryObject<BleedingEffect> BLEEDING = MOB_EFFECTS.register("bleeding", BleedingEffect::new);

    /* 冷却（牛奶无法清除）。盔甲冷却显示在 HUD 上，武器冷却只画在武器图标上 */

    /** 速振冷却 */
    public static final RegistryObject<CooldownEffect> SPEED_VIBRATION_COOLDOWN = MOB_EFFECTS.register("speed_vibration_cooldown", () -> new CooldownEffect(0x8CA9BC, false));
    /** 凋零之心冷却 */
    public static final RegistryObject<CooldownEffect> WITHER_HEART_COOLDOWN = MOB_EFFECTS.register("wither_heart_cooldown", () -> new CooldownEffect(0x57515D, false));
    /** 咒术护身：脱战恢复倒计时 */
    public static final RegistryObject<CooldownEffect> HEX_WARD_RECHARGE = MOB_EFFECTS.register("hex_ward_recharge", () -> new CooldownEffect(0x8494CC, false));
    /** 咒刃近战冷却 */
    public static final RegistryObject<CooldownEffect> HEX_BLADE_COOLDOWN = MOB_EFFECTS.register("hex_blade_cooldown", () -> new CooldownEffect(0x6170B6, true));
    /** 咒刃箭矢冷却 */
    public static final RegistryObject<CooldownEffect> HEX_BLADE_RANGED_COOLDOWN = MOB_EFFECTS.register("hex_blade_ranged_cooldown", () -> new CooldownEffect(0x6170B6, true));
    /** 借势冷却（盾牌 / 层板盔甲，显示在 HUD） */
    public static final RegistryObject<CooldownEffect> LEVERAGE_COOLDOWN = MOB_EFFECTS.register("leverage_cooldown", () -> new CooldownEffect(0x3FA7A0, false));
    /** 影步冷却（黏液靴，显示在 HUD） */
    public static final RegistryObject<CooldownEffect> SHADOW_STEP_COOLDOWN = MOB_EFFECTS.register("shadow_step_cooldown", () -> new CooldownEffect(0x8A4FC4, false));
    /** 顺势一击内置冷却（所有带此特性的工具共用） */
    public static final RegistryObject<CooldownEffect> FOLLOW_THROUGH_COOLDOWN = MOB_EFFECTS.register("follow_through_cooldown", () -> new CooldownEffect(0x9B7FD6, true));
    /** 迅刃内置冷却 */
    public static final RegistryObject<CooldownEffect> SWIFT_EDGE_COOLDOWN = MOB_EFFECTS.register("swift_edge_cooldown", () -> new CooldownEffect(0x8CA9BC, true));

    /* 匠魂位移技能的冷却（见 AbilityCooldown），画在带该技能的工具图标上 */

    public static final RegistryObject<CooldownEffect> BONKING_COOLDOWN = MOB_EFFECTS.register("bonking_cooldown", () -> new CooldownEffect(0xB0743C, true));
    public static final RegistryObject<CooldownEffect> FLINGING_COOLDOWN = MOB_EFFECTS.register("flinging_cooldown", () -> new CooldownEffect(0x6FB24F, true));
    public static final RegistryObject<CooldownEffect> SPRINGING_COOLDOWN = MOB_EFFECTS.register("springing_cooldown", () -> new CooldownEffect(0x58A7D6, true));
    public static final RegistryObject<CooldownEffect> WARPING_COOLDOWN = MOB_EFFECTS.register("warping_cooldown", () -> new CooldownEffect(0x7B3FB4, true));
    public static final RegistryObject<CooldownEffect> GRAPPLE_COOLDOWN = MOB_EFFECTS.register("grapple_cooldown", () -> new CooldownEffect(0x8C8C8C, true));
    public static final RegistryObject<CooldownEffect> ENDERPORTING_COOLDOWN = MOB_EFFECTS.register("enderporting_cooldown", () -> new CooldownEffect(0x2E8B7A, true));

    /* 匠魂流体技能的冷却（见 AbilityCooldown） */

    public static final RegistryObject<CooldownEffect> SLURPING_COOLDOWN = MOB_EFFECTS.register("slurping_cooldown", () -> new CooldownEffect(0xF98648, true));
    public static final RegistryObject<CooldownEffect> SPITTING_COOLDOWN = MOB_EFFECTS.register("spitting_cooldown", () -> new CooldownEffect(0xC8A26B, true));
    public static final RegistryObject<CooldownEffect> SPILLING_COOLDOWN = MOB_EFFECTS.register("spilling_cooldown", () -> new CooldownEffect(0x4F8FD6, true));
    public static final RegistryObject<CooldownEffect> WETTING_COOLDOWN = MOB_EFFECTS.register("wetting_cooldown", () -> new CooldownEffect(0x6FB8E0, true));
    /** 坚守（玛玉灵护甲）的内置冷却 */
    public static final RegistryObject<CooldownEffect> WARDED_COOLDOWN = MOB_EFFECTS.register("warded_cooldown", () -> new CooldownEffect(0x9261CC, true));
    /* 玻璃弹药（迸射）的冷却，手里剑、投斧、箭各算各的 */
    public static final RegistryObject<CooldownEffect> GLASS_SHURIKEN_COOLDOWN = MOB_EFFECTS.register("glass_shuriken_cooldown", () -> new CooldownEffect(0xB5DCE3, true));
    public static final RegistryObject<CooldownEffect> GLASS_THROWING_AXE_COOLDOWN = MOB_EFFECTS.register("glass_throwing_axe_cooldown", () -> new CooldownEffect(0xB5DCE3, true));
    public static final RegistryObject<CooldownEffect> GLASS_ARROW_COOLDOWN = MOB_EFFECTS.register("glass_arrow_cooldown", () -> new CooldownEffect(0xB5DCE3, true));

    private TFEffects() {}

    static void init() {}
}
