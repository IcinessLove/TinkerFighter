package com.diacletia.tinkerfighter.mixin;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import slimeknights.tconstruct.library.materials.stats.IMaterialStats;
import slimeknights.tconstruct.library.materials.stats.MaterialStatsId;
import slimeknights.tconstruct.library.materials.stats.MaterialStatsManager;
import slimeknights.tconstruct.tools.stats.GripMaterialStats;
import slimeknights.tconstruct.tools.stats.LimbMaterialStats;

@Mixin(value = MaterialStatsManager.class, remap = false)
public abstract class MaterialStatsManagerMixin
{
    // 数据包保留原值。只在解析合并后的材料数据时减半，客户端收包及工具重建直接用调整后的数值。
    @Inject(method = "deserializeMaterialStatsFromContent", at = @At("RETURN"), cancellable = true, require = 1)
    private void tinkerfighter$halveAccuracyPenalties(CallbackInfoReturnable<Map<MaterialStatsId, IMaterialStats>> result)
    {
        var stats = result.getReturnValue();
        Map<MaterialStatsId, IMaterialStats> adjusted = null;
        if (stats.get(LimbMaterialStats.ID) instanceof LimbMaterialStats limb && limb.accuracy() < 0)
        {
            adjusted = new LinkedHashMap<>(stats);
            adjusted.put(LimbMaterialStats.ID, new LimbMaterialStats(
                    limb.durability(), limb.drawSpeed(), limb.velocity(), limb.accuracy() * 0.5f));
        }
        if (stats.get(GripMaterialStats.ID) instanceof GripMaterialStats grip && grip.accuracy() < 0)
        {
            if (adjusted == null) adjusted = new LinkedHashMap<>(stats);
            adjusted.put(GripMaterialStats.ID, new GripMaterialStats(
                    grip.durability(), grip.accuracy() * 0.5f, grip.meleeDamage()));
        }
        if (adjusted != null) result.setReturnValue(Collections.unmodifiableMap(adjusted));
    }
}
