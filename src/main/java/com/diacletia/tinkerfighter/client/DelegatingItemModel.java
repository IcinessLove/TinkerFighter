package com.diacletia.tinkerfighter.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.model.BakedModelWrapper;

import javax.annotation.Nullable;
import java.util.function.UnaryOperator;

/**
 * 代理模型：渲染时换成另一个物品的模型（热的物品显示原物品，前体部件显示前体材质的部件）。
 * 被代理的物品如果还是本模组的包装物品，会继续递归解析。
 */
public class DelegatingItemModel extends BakedModelWrapper<BakedModel>
{
    private final ItemOverrides overrides;

    public DelegatingItemModel(BakedModel fallback, UnaryOperator<ItemStack> delegate)
    {
        super(fallback);
        this.overrides = new ItemOverrides()
        {
            @Nullable
            @Override
            public BakedModel resolve(BakedModel model, ItemStack stack, @Nullable ClientLevel level, @Nullable LivingEntity entity, int seed)
            {
                ItemStack inner = delegate.apply(stack);
                if (inner.isEmpty() || inner.getItem() == stack.getItem() && inner.getTag() == stack.getTag())
                {
                    return fallback;
                }
                return Minecraft.getInstance().getItemRenderer().getModel(inner, level, entity, seed);
            }
        };
    }

    @Override
    public ItemOverrides getOverrides()
    {
        return overrides;
    }
}
