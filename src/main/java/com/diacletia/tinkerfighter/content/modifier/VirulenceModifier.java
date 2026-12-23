package com.diacletia.tinkerfighter.content.modifier;

import com.diacletia.tinkerfighter.registry.TFModifiers;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import slimeknights.tconstruct.common.TinkerTags;
import slimeknights.tconstruct.library.tools.helper.ModifierUtil;
import slimeknights.tconstruct.library.tools.helper.ToolDamageUtil;

/** 极毒：每个有效盾牌基底提供 25% 转化率，中毒和凋零最低为 II 级。 */
public final class VirulenceModifier extends TFModifier
{
    private static boolean active(ItemStack stack)
    {
        return !stack.isEmpty() && stack.is(TinkerTags.Items.MODIFIABLE) && !ToolDamageUtil.isBroken(stack)
                && ModifierUtil.getModifierLevel(stack, TFModifiers.VIRULENCE.getId()) > 0;
    }

    /** 同一件装备上的词条即使被额外提升等级，仍然只算一份基底。 */
    public static int coreCount(LivingEntity wearer)
    {
        int count = 0;
        for (ItemStack stack : wearer.getArmorSlots())
        {
            if (stack.is(TinkerTags.Items.ARMOR) && active(stack)) count++;
        }
        for (ItemStack stack : wearer.getHandSlots())
        {
            if (stack.is(TinkerTags.Items.SHIELDS) && active(stack)) count++;
        }
        return count;
    }

    public static MobEffectInstance incoming(LivingEntity wearer, MobEffectInstance effect)
    {
        if (wearer.level().isClientSide || !DispelModifier.isDebuff(effect)) return effect;
        var type = effect.getEffect();
        boolean toxin = type == MobEffects.POISON || type == MobEffects.WITHER;
        if (toxin && effect.getAmplifier() >= 1) return effect;

        int count = coreCount(wearer);
        if (count == 0) return effect;
        if (!toxin)
        {
            if (count < 4 && wearer.getRandom().nextInt(4) >= count) return effect;
            // 不把本来就免疫的减益变成中毒。转换后仍由 addEffect 检查中毒免疫。
            if (!wearer.canBeAffected(effect)) return effect;
        }
        return new MobEffectInstance(toxin ? type : MobEffects.POISON, effect.getDuration(), 1,
                effect.isAmbient(), effect.isVisible(), effect.showIcon());
    }
}
