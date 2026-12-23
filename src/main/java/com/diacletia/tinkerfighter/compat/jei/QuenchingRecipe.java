package com.diacletia.tinkerfighter.compat.jei;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * JEI"淬火"页的一条展示：原物品 → 热的物品 → 淬火产物。
 * 三个列表等长、一一对应（同一配方覆盖多种部件时会同步轮播）。
 */
public record QuenchingRecipe(ResourceLocation id, List<ItemStack> inputs, List<ItemStack> hots, List<ItemStack> outputs, boolean tungstenSteel)
{
}
