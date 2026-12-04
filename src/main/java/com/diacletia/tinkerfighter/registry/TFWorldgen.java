package com.diacletia.tinkerfighter.registry;

import com.diacletia.tinkerfighter.world.DepositConfiguration;
import com.diacletia.tinkerfighter.world.DepositCountPlacement;
import com.diacletia.tinkerfighter.world.DepositFeature;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.placement.PlacementModifierType;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

import static com.diacletia.tinkerfighter.TinkerFighter.MOD_ID;

/**
 * 世界生成：矿层特征和按配置计数的放置修饰器。
 * 具体的矿床在 data/tinkerfighter/worldgen（configured_feature / placed_feature）和 forge/biome_modifier 里。
 */
public final class TFWorldgen
{
    public static final DeferredRegister<Feature<?>> FEATURES = DeferredRegister.create(Registries.FEATURE, MOD_ID);
    public static final DeferredRegister<PlacementModifierType<?>> PLACEMENT_TYPES = DeferredRegister.create(Registries.PLACEMENT_MODIFIER_TYPE, MOD_ID);

    public static final RegistryObject<Feature<DepositConfiguration>> DEPOSIT = FEATURES.register("deposit", DepositFeature::new);
    public static final RegistryObject<PlacementModifierType<DepositCountPlacement>> DEPOSIT_COUNT = PLACEMENT_TYPES.register("deposit_count", () -> () -> DepositCountPlacement.CODEC);

    private TFWorldgen() {}

    static void register(IEventBus modEventBus)
    {
        FEATURES.register(modEventBus);
        PLACEMENT_TYPES.register(modEventBus);
    }
}
