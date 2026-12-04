package com.diacletia.tinkerfighter.content.modifier;

import com.diacletia.tinkerfighter.registry.TFModifiers;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.phys.Vec3;
import slimeknights.mantle.client.TooltipKey;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.tools.helper.ModifierUtil;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;

import javax.annotation.Nullable;
import java.util.List;

/**
 * 稳握（浸脂木·手柄 / 弓把）：受击前站在地面上且没在疾跑，并且主手的工具满足持握条件时，
 * 这一次新增的水平击退 -15% × mdl（最多 -30%），在击退抗性之后乘算；竖直击退和原有速度不变。
 * 持握条件：近战工具的实际攻击冷却 ≥ 90%（其他词条的"按满蓄力算"不算）；弓正在拉；弩正在装填（装好待射不算）。
 * mdl 只看主手工具，副手不参与。
 */
public class SteadyGripModifier extends TFModifier
{
    @Override
    public void addTooltip(IToolStackView tool, ModifierEntry modifier, @Nullable Player player, List<Component> tooltip, TooltipKey key, TooltipFlag flag)
    {
        tooltip.add(modifier.getModifier().applyStyle(Component.translatable("modifier.tinkerfighter.steady_grip.stat", Math.round(reduction(modifier.getLevel()) * 100))));
    }

    public static float reduction(int level)
    {
        return Math.min(0.3f, 0.15f * level);
    }

    /** 当前能减少多少水平击退（0 = 不生效） */
    public static float activeReduction(Player player)
    {
        if (!player.onGround() || player.isSprinting())
        {
            return 0;
        }
        ItemStack tool = player.getMainHandItem();
        int level = ModifierUtil.getModifierLevel(tool, TFModifiers.STEADY_GRIP.getId());
        if (level <= 0)
        {
            return 0;
        }
        boolean usingMain = player.isUsingItem() && player.getUsedItemHand() == InteractionHand.MAIN_HAND;
        UseAnim anim = tool.getUseAnimation();
        boolean holding;
        if (anim == UseAnim.BOW)
        {
            holding = usingMain;
        }
        else if (anim == UseAnim.CROSSBOW)
        {
            holding = usingMain && !CrossbowItem.isCharged(tool);
        }
        else
        {
            holding = player.getAttackStrengthScale(0.5f) >= 0.9f;
        }
        return holding ? reduction(level) : 0;
    }

    /**
     * 按原版 LivingEntity.knockback 的算法重新施加击退，只把水平部分乘以 (1 - reduction)。
     * @param strength 事件里的击退强度（击退抗性之前）
     */
    public static void applyKnockback(Player player, double strength, double ratioX, double ratioZ, float reduction)
    {
        strength *= 1.0 - player.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE);
        if (strength <= 0)
        {
            return;
        }
        player.hasImpulse = true;
        Vec3 motion = player.getDeltaMovement();
        Vec3 push = new Vec3(ratioX, 0, ratioZ).normalize().scale(strength * (1 - reduction));
        player.setDeltaMovement(motion.x / 2 - push.x, player.onGround() ? Math.min(0.4, motion.y / 2 + strength) : motion.y, motion.z / 2 - push.z);
    }
}
