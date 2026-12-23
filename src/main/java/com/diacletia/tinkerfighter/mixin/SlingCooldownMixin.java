package com.diacletia.tinkerfighter.mixin;

import com.diacletia.tinkerfighter.content.modifier.SlingCooldownModule;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;
import slimeknights.tconstruct.tools.modules.interaction.sling.SlingKnockbackModule;
import slimeknights.tconstruct.tools.modules.interaction.sling.SlingLeapModule;
import slimeknights.tconstruct.tools.modules.interaction.sling.SlingTeleportModule;

import javax.annotation.Nullable;

@Mixin(value = {SlingLeapModule.class, SlingTeleportModule.class, SlingKnockbackModule.class}, remap = false)
public abstract class SlingCooldownMixin
{
    // 松手时匠魂会通知所有弹弓词条。activeModifier 可能是 TMM 的格挡或居合，冷却要查即将生效的词条。
    // 在双端执行位移、攻击或扣耐久之前拦截，保留同次松手的其他技能。
    @Inject(method = "sling", at = @At("HEAD"), cancellable = true, require = 1)
    private void tinkerfighter$checkSlingCooldown(IToolStackView tool, ModifierEntry modifier, LivingEntity holder,
                                                 int chargeTime, @Nullable ModifierEntry activeModifier, CallbackInfo ci)
    {
        if (SlingCooldownModule.coolingDown(modifier, holder)) ci.cancel();
    }
}
