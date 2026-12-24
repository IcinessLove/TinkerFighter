package com.diacletia.tinkerfighter.mixin;

import com.diacletia.tinkerfighter.content.modifier.ResonanceModifier;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import slimeknights.tconstruct.tools.logic.ToolEvents;

@Mixin(value = ToolEvents.class, remap = false)
public abstract class ResonanceProtectionMixin
{
    // 匠魂 3.12 的两条分支分别在 MODIFY_HURT（含重复格挡）之后和无匠魂护甲时检查 CAN_PROTECT。
    // 第 6 个局部槽保存待减免伤害。后续保护反算会读此值，无需反算时则直接沿用事件值。
    @ModifyVariable(method = "livingHurt", index = 6, require = 2, allow = 2,
            at = @At(value = "FIELD", target = "Lslimeknights/mantle/data/predicate/damage/DamageSourcePredicate;CAN_PROTECT:Lslimeknights/mantle/data/predicate/damage/DamageSourcePredicate;"))
    private static float tinkerfighter$capBeforeProtection(float amount, LivingHurtEvent event)
    {
        if (event.getSource() instanceof ResonanceModifier.ResonanceDamage hit && hit.appliesTo(event.getEntity()))
        {
            amount = Math.min(amount, hit.cap);
            event.setAmount(amount);
        }
        return amount;
    }
}
