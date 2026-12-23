package com.diacletia.tinkerfighter.mixin;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import slimeknights.tconstruct.library.tools.context.ToolAttackContext;
import slimeknights.tconstruct.tools.TinkerTools;

@Mixin(value = ToolAttackContext.Builder.class, remap = false)
public abstract class JavelinJumpMixin
{
    @Shadow @Final private LivingEntity attacker;
    @Shadow private InteractionHand hand;
    @Shadow private float cooldown;

    // build() 先把暴击倍率初始化为 1，第二次写入才是本次近战的判定结果。
    // 此时已包含 TMM 给疾跑跳劈补的暴击，还没选择音效、结算脆硬等词条。
    // 投掷和额外攻击跳过这次写入。按实际出手的手判断，避免误伤另一把武器。
    @ModifyVariable(method = "build", at = @At(value = "STORE", ordinal = 1), ordinal = 0, require = 1, allow = 1)
    private float tinkerfighter$javelinJump(float critical)
    {
        if (critical > 1f && cooldown > 0.9f && attacker instanceof Player && attacker.fallDistance > 0 && !attacker.onGround()
                && attacker.getItemInHand(hand).is(TinkerTools.javelin.get()))
        {
            return 1f;
        }
        return critical;
    }
}
