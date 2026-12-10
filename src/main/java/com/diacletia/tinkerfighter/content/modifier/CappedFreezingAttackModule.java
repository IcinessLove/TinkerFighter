package com.diacletia.tinkerfighter.content.modifier;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.EntityHitResult;
import slimeknights.mantle.data.loadable.record.RecordLoadable;
import slimeknights.tconstruct.library.json.LevelingValue;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.combat.MeleeHitModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.combat.MonsterMeleeHitModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.ranged.ProjectileHitModifierHook;
import slimeknights.tconstruct.library.modifiers.modules.ModifierModule;
import slimeknights.tconstruct.library.module.HookProvider;
import slimeknights.tconstruct.library.module.ModuleHook;
import slimeknights.tconstruct.library.tools.context.ToolAttackContext;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;
import slimeknights.tconstruct.library.tools.nbt.ModDataNBT;
import slimeknights.tconstruct.library.tools.nbt.ModifierNBT;

import javax.annotation.Nullable;
import java.util.List;

/**
 * 匠魂冰冻的近战 / 箭矢部分（模块类型 tinkerfighter:freezing_attack），用在覆盖的 tconstruct:freezing 词条 JSON 里，
 * 替换匠魂的 tconstruct:freezing_attack。
 * <p>
 * 匠魂 3.12.1 每次命中把冰冻值设为 max(完全冻结, 当前) + 秒数 × 40，没有上限。这里改成每次命中叠 seconds 秒、
 * 最多叠到 max_seconds 秒（按这件工具的冰冻等级算），已经冻得更久时不动。照旧顺带灭火。
 * <p>
 * "秒"指完全冻结的时长：原版离开细雪后每刻解冻 2 点，冰冻值比完全冻结多 40 点就多冻 1 秒。
 */
public record CappedFreezingAttackModule(LevelingValue time, LevelingValue maxTime) implements ModifierModule, MeleeHitModifierHook, MonsterMeleeHitModifierHook.RedirectAfter, ProjectileHitModifierHook
{
    private static final List<ModuleHook<?>> DEFAULT_HOOKS = HookProvider.<CappedFreezingAttackModule>defaultHooks(
            ModifierHooks.MELEE_HIT, ModifierHooks.MONSTER_MELEE_HIT, ModifierHooks.PROJECTILE_HIT);
    public static final RecordLoadable<CappedFreezingAttackModule> LOADER = RecordLoadable.create(
            LevelingValue.LOADABLE.requiredField("seconds", CappedFreezingAttackModule::time),
            LevelingValue.LOADABLE.requiredField("max_seconds", CappedFreezingAttackModule::maxTime),
            CappedFreezingAttackModule::new);

    /**
     * 叠一次冰冻：先补到完全冻结，再加 seconds 秒，结果不超过 max_seconds 秒；
     * 已经超过上限（别的高等级来源冻的）时不缩短。
     */
    public static void stack(Entity target, float seconds, float maxSeconds)
    {
        int required = target.getTicksRequiredToFreeze();
        int current = target.getTicksFrozen();
        int cap = required + (int) (maxSeconds * 40);
        int stacked = Math.min(Math.max(required, current) + (int) (seconds * 40), cap);
        if (stacked > current)
        {
            target.setTicksFrozen(stacked);
        }
    }

    @Override
    public RecordLoadable<CappedFreezingAttackModule> getLoader()
    {
        return LOADER;
    }

    @Override
    public List<ModuleHook<?>> getDefaultHooks()
    {
        return DEFAULT_HOOKS;
    }

    private void freeze(ModifierEntry modifier, Entity target)
    {
        if (target.canFreeze())
        {
            float level = modifier.getEffectiveLevel();
            stack(target, time.compute(level), maxTime.compute(level));
            target.setRemainingFireTicks(0);
        }
    }

    @Override
    public void afterMeleeHit(IToolStackView tool, ModifierEntry modifier, ToolAttackContext context, float damageDealt)
    {
        freeze(modifier, context.getTarget());
    }

    @Override
    public boolean onProjectileHitEntity(ModifierNBT modifiers, ModDataNBT persistentData, ModifierEntry modifier, Projectile projectile,
                                         EntityHitResult hit, @Nullable LivingEntity attacker, @Nullable LivingEntity target)
    {
        freeze(modifier, hit.getEntity());
        return false;
    }
}
