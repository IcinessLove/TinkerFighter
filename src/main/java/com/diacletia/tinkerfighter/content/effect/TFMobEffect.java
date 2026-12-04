package com.diacletia.tinkerfighter.content.effect;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** MobEffect 的构造器是 protected，这里开放出来；curable = false 时牛奶无法清除 */
public class TFMobEffect extends MobEffect
{
    private final boolean curable;

    public TFMobEffect(MobEffectCategory category, int color, boolean curable)
    {
        super(category, color);
        this.curable = curable;
    }

    @Override
    public List<ItemStack> getCurativeItems()
    {
        return curable ? super.getCurativeItems() : new ArrayList<>();
    }
}
