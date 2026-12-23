package com.diacletia.tinkerfighter.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.modules.capacity.OverslimeModule;
import slimeknights.tconstruct.library.tools.nbt.StatsNBT;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;
import slimeknights.tconstruct.library.tools.stat.IToolStat;
import slimeknights.tconstruct.tools.data.ModifierIds;

@Mixin(value = ToolStack.class, remap = false)
public abstract class OverforcedCapacityMixin
{
    // 匠魂在构建覆层属性的最后一步乘耐久系数。原有每级 75 点照常计算，
    // 固定部分只加到本轮新建的属性上，避免重复重建时累加或受到黏钢倍率影响。
    @ModifyArg(method = "rebuildStats", at = @At(value = "INVOKE",
            target = "Lslimeknights/tconstruct/library/tools/nbt/ToolStack;setStats(Lslimeknights/tconstruct/library/tools/nbt/StatsNBT;)V"),
            index = 0, require = 1, allow = 1)
    private StatsNBT tinkerfighter$addOverforcedCapacity(StatsNBT stats)
    {
        var capacity = OverslimeModule.OVERSLIME_STAT;
        if (!stats.hasStat(capacity)) return stats;
        ModifierEntry entry = ((ToolStack) (Object) this).getModifier(ModifierIds.overforced);
        if (entry == null || entry.getLevel() <= 0) return stats;

        StatsNBT.Builder result = StatsNBT.builder();
        for (IToolStat<?> stat : stats.getContainedStats())
        {
            if (stat != capacity) tinkerfighter$copyStat(result, stats, stat);
        }
        // 支持累积强化，每投入四分之一级就额外获得 25 点容量。
        result.set(capacity, stats.get(capacity) + 100f * entry.getEffectiveLevel());
        return result.build();
    }

    @Unique
    private static <T> void tinkerfighter$copyStat(StatsNBT.Builder result, StatsNBT original, IToolStat<T> stat)
    {
        result.set(stat, original.get(stat));
    }
}
