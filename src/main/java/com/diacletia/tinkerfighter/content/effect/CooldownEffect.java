package com.diacletia.tinkerfighter.content.effect;

import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraftforge.client.extensions.common.IClientMobEffectExtensions;

import java.util.function.Consumer;

/**
 * 特性冷却：用状态效果记录冷却，服务端会自动同步给玩家自己的客户端，
 * 客户端据此在物品图标上画冷却遮罩、在 Shift 提示里显示剩余时间。牛奶无法清除。
 * hidden = true 时不在 HUD 和背包效果栏显示（武器冷却已经画在武器图标上）。
 */
public class CooldownEffect extends TFMobEffect
{
    private final boolean hidden;

    public CooldownEffect(int color, boolean hidden)
    {
        super(MobEffectCategory.NEUTRAL, color, false);
        this.hidden = hidden;
    }

    public boolean isHidden()
    {
        return hidden;
    }

    @Override
    public void initializeClient(Consumer<IClientMobEffectExtensions> consumer)
    {
        if (hidden)
        {
            consumer.accept(new IClientMobEffectExtensions()
            {
                @Override
                public boolean isVisibleInInventory(MobEffectInstance instance)
                {
                    return false;
                }

                @Override
                public boolean isVisibleInGui(MobEffectInstance instance)
                {
                    return false;
                }
            });
        }
    }
}
