package com.diacletia.tinkerfighter.content.modifier;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import slimeknights.mantle.data.loadable.record.RecordLoadable;
import slimeknights.mantle.data.predicate.IJsonPredicate;
import slimeknights.tconstruct.library.json.LevelingValue;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.modules.util.ModifierCondition;
import slimeknights.tconstruct.library.tools.context.EquipmentContext;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;
import slimeknights.tconstruct.tools.modules.armor.CounterModule;

/**
 * 匠魂冰冻的护甲反击部分（模块类型 tinkerfighter:freezing_counter），替换覆盖的 tconstruct:freezing 里的
 * tconstruct:freezing_counter。
 * <p>
 * 概率、举盾格挡时等级翻倍（只影响概率）、耗耐久照匠魂；每次触发给攻击者叠 constant_seconds（+ random_seconds 随机）秒，
 * 最多叠到 max_seconds 秒（见 {@link CappedFreezingAttackModule#stack}）。上限按这件护甲的冰冻等级算，举盾时不翻倍。
 * 多件护甲各自判定、各自叠加，每件按自己的上限。
 */
public record CappedFreezingCounterModule(LevelingValue chance, LevelingValue constant, LevelingValue random, LevelingValue maxTime, int durabilityUsage,
                                          IJsonPredicate<LivingEntity> defender, IJsonPredicate<LivingEntity> attacker,
                                          ModifierCondition<IToolStackView> condition) implements CounterModule
{
    public static final RecordLoadable<CappedFreezingCounterModule> LOADER = RecordLoadable.create(
            CounterModule.CHANCE_FIELD,
            LevelingValue.LOADABLE.defaultField("constant_seconds", LevelingValue.ZERO, CappedFreezingCounterModule::constant),
            LevelingValue.LOADABLE.defaultField("random_seconds", LevelingValue.ZERO, CappedFreezingCounterModule::random),
            LevelingValue.LOADABLE.requiredField("max_seconds", CappedFreezingCounterModule::maxTime),
            CounterModule.DURABILITY_FIELD, CounterModule.DEFENDER_FIELD, CounterModule.ATTACKER_FIELD, ModifierCondition.TOOL_FIELD,
            CappedFreezingCounterModule::new);

    @Override
    public RecordLoadable<CappedFreezingCounterModule> getLoader()
    {
        return LOADER;
    }

    @Override
    public boolean canApply(Entity target)
    {
        return target.canFreeze();
    }

    @Override
    public void applyEffect(IToolStackView tool, ModifierEntry modifier, float value, EquipmentContext context, Entity attacker, DamageSource source, float damageDealt)
    {
        CappedFreezingAttackModule.stack(attacker, value, maxTime.compute(modifier.getEffectiveLevel()));
        attacker.clearFire();
    }
}
