package com.diacletia.tinkerfighter;

import com.diacletia.tinkerfighter.content.modifier.CarriedAttributeModule;
import com.diacletia.tinkerfighter.content.modifier.CheeseCureModule;
import com.diacletia.tinkerfighter.content.modifier.DurabilityStatBoostModule;
import com.diacletia.tinkerfighter.content.modifier.GlassAmmoCooldownModule;
import com.diacletia.tinkerfighter.content.modifier.GrappleCooldownModule;
import com.diacletia.tinkerfighter.content.modifier.CappedFreezingAttackModule;
import com.diacletia.tinkerfighter.content.modifier.CappedFreezingCounterModule;
import com.diacletia.tinkerfighter.content.modifier.RecurrentProtectionModule;
import com.diacletia.tinkerfighter.content.modifier.SlingCooldownModule;
import com.diacletia.tinkerfighter.content.modifier.SlurpingCooldownModule;
import com.diacletia.tinkerfighter.content.modifier.SpillingCooldownModule;
import com.diacletia.tinkerfighter.content.modifier.SpittingCooldownModule;
import com.diacletia.tinkerfighter.content.modifier.TimedFireWalkerModule;
import com.diacletia.tinkerfighter.content.modifier.ValiantTooltipModule;
import com.diacletia.tinkerfighter.content.modifier.WardedCooldownModule;
import com.diacletia.tinkerfighter.content.quench.QuenchHandler;
import com.diacletia.tinkerfighter.data.TFDataGenerators;
import com.diacletia.tinkerfighter.library.TFArmorFormula;
import com.diacletia.tinkerfighter.network.TFNetwork;
import com.diacletia.tinkerfighter.registry.TFRegisters;
import com.mojang.logging.LogUtils;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.RegisterEvent;
import slimeknights.tconstruct.library.modifiers.modules.ModifierModule;
import org.slf4j.Logger;

/**
 * 匠魂竞技场：匠魂数值水平的 PVP 向附属。
 * 新材料 10 种、淬火配方（熔炉加热 → 10 秒内放进水炼药锅）、13 个材料特性。
 */
@Mod(TinkerFighter.MOD_ID)
public class TinkerFighter
{
    public static final String MOD_ID = "tinkerfighter";
    public static final Logger LOGGER = LogUtils.getLogger();

    public TinkerFighter()
    {
        IEventBus modEventBus = FMLJavaModLoadingContext.get().getModEventBus();
        TFRegisters.register(modEventBus);
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, TFConfig.SPEC);
        // 版本隔离：客户端和服务端的发行版本必须完全一致才能连接
        TFNetwork.init(ModLoadingContext.get().getActiveContainer().getModInfo().getVersion().toString());
        modEventBus.addListener(this::commonSetup);
        modEventBus.addListener(this::registerSerializers);
        modEventBus.addListener(TFDataGenerators::gatherData);
    }

    private void commonSetup(final FMLCommonSetupEvent event)
    {
        // 炼药锅交互表不是线程安全的，放到主线程注册
        event.enqueueWork(QuenchHandler::registerCauldronInteraction);
        event.enqueueWork(TFArmorFormula::register);
    }

    /** 匠魂的数据驱动模块类型（和匠魂一样，在注册配方序列化器时登记一次） */
    private void registerSerializers(RegisterEvent event)
    {
        if (event.getRegistryKey() == Registries.RECIPE_SERIALIZER)
        {
            ModifierModule.LOADER.register(getResource("edible_cure_random_effect"), CheeseCureModule.LOADER);
            ModifierModule.LOADER.register(getResource("valiant_tooltip"), ValiantTooltipModule.LOADER);
            // 匠魂位移技能的冷却，加在覆盖的匠魂词条 JSON 里（见 AbilityCooldown）
            ModifierModule.LOADER.register(getResource("sling_cooldown"), SlingCooldownModule.LOADER);
            ModifierModule.LOADER.register(getResource("grapple_cooldown"), GrappleCooldownModule.LOADER);
            // 匠魂流体技能的冷却：替换覆盖的匠魂词条 JSON 里的咕噜、喷洒、喷溅模块；迸射后面加玻璃弹药冷却
            ModifierModule.LOADER.register(getResource("slurping"), SlurpingCooldownModule.LOADER);
            ModifierModule.LOADER.register(getResource("spitting"), SpittingCooldownModule.LOADER);
            ModifierModule.LOADER.register(getResource("spilling"), SpillingCooldownModule.LOADER);
            ModifierModule.LOADER.register(getResource("glass_ammo_cooldown"), GlassAmmoCooldownModule.LOADER);
            // 火焰尾流放的火 3~5 秒后熄灭，替换覆盖的 tconstruct:flamewake 词条 JSON 里的匠魂模块
            ModifierModule.LOADER.register(getResource("timed_fire_walker"), TimedFireWalkerModule.LOADER);
            // 坚守（玛玉灵护甲）加 5 秒内置冷却，替换覆盖的 tconstruct:warded 词条 JSON 里的匠魂模块
            ModifierModule.LOADER.register(getResource("warded"), WardedCooldownModule.LOADER);
            // 黑色科林斯青铜的复现：每级重复挡 0.2 × 全身等级（最多 1），最高 10 级，固定 5 秒
            ModifierModule.LOADER.register(getResource("recurrent_protection"), RecurrentProtectionModule.LOADER);
            // 殷钢的稳固：减速和加重力放在背包里就生效；攻击加成随最大耐久变化
            ModifierModule.LOADER.register(getResource("carried_attribute"), CarriedAttributeModule.LOADER);
            ModifierModule.LOADER.register(getResource("durability_stat_boost"), DurabilityStatBoostModule.LOADER);
            // 匠魂冰冻改成每次叠 2 秒、按等级封顶，用在覆盖的 tconstruct:freezing 词条 JSON 里
            ModifierModule.LOADER.register(getResource("freezing_attack"), CappedFreezingAttackModule.LOADER);
            ModifierModule.LOADER.register(getResource("freezing_counter"), CappedFreezingCounterModule.LOADER);
        }
    }

    public static ResourceLocation getResource(String name)
    {
        return new ResourceLocation(MOD_ID, name);
    }

    public static String makeDescriptionId(String type, String name)
    {
        return type + "." + MOD_ID + "." + name;
    }

    /** 本模组的翻译键，例如 key("tooltip", "hot.cooling") = tooltip.tinkerfighter.hot.cooling */
    public static String key(String type, String path)
    {
        return type + "." + MOD_ID + "." + path;
    }
}
