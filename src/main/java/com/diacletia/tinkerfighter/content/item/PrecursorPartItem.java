package com.diacletia.tinkerfighter.content.item;

import com.diacletia.tinkerfighter.TinkerFighter;
import com.diacletia.tinkerfighter.library.TFMaterialIds;
import com.diacletia.tinkerfighter.registry.TFItems;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import slimeknights.tconstruct.library.materials.definition.MaterialVariantId;
import slimeknights.tconstruct.library.tools.part.IMaterialItem;

import javax.annotation.Nullable;
import java.util.List;

/**
 * 前体部件（待加热的覆土钢部件、高速钢和钨钢前体部件）：不是匠魂部件，所以不能组装。
 * 内部存着淬火后的最终部件，外观用"前体"材料变体渲染。
 */
public class PrecursorPartItem extends Item
{
    private static final String TAG_PART = "Part";
    private static final String TAG_DISPLAY = "Display";

    public PrecursorPartItem(Properties properties)
    {
        super(properties);
    }

    /**
     * @param finalPart 淬火后得到的部件
     * @param display   渲染用的材料变体
     */
    public static ItemStack create(ItemStack finalPart, MaterialVariantId display)
    {
        ItemStack stack = new ItemStack(TFItems.PRECURSOR_PART.get());
        CompoundTag tag = stack.getOrCreateTag();
        tag.put(TAG_PART, finalPart.save(new CompoundTag()));
        tag.putString(TAG_DISPLAY, display.toString());
        return stack;
    }

    /** 淬火后得到的部件 */
    public static ItemStack getResult(ItemStack stack)
    {
        CompoundTag tag = stack.getTag();
        return tag == null ? ItemStack.EMPTY : ItemStack.of(tag.getCompound(TAG_PART));
    }

    /** 渲染用：最终部件换成前体材料变体 */
    public static ItemStack getDisplayStack(ItemStack stack)
    {
        ItemStack result = getResult(stack);
        CompoundTag tag = stack.getTag();
        if (tag != null && result.getItem() instanceof IMaterialItem materialItem)
        {
            MaterialVariantId display = MaterialVariantId.tryParse(tag.getString(TAG_DISPLAY));
            if (display != null)
            {
                return materialItem.setMaterialForced(result, display);
            }
        }
        return result;
    }

    private static String materialPath(ItemStack result)
    {
        return IMaterialItem.getMaterialFromStack(result).getId().getPath();
    }

    /** 钨钢前体锭和前体部件都只能用普通熔炉加热 60 秒。 */
    public static boolean isTungstenSteel(ItemStack stack)
    {
        if (stack.is(TFItems.TUNGSTEN_STEEL_PRECURSOR_INGOT.get()))
        {
            return true;
        }
        if (!(stack.getItem() instanceof PrecursorPartItem))
        {
            return false;
        }
        ItemStack result = getResult(stack);
        return result.getItem() instanceof IMaterialItem && TFMaterialIds.TUNGSTEN_STEEL.equals(IMaterialItem.getMaterialFromStack(result).getId());
    }

    public static Component heatingHint(ItemStack stack)
    {
        String key = isTungstenSteel(stack) ? "precursor.how_to.tungsten_steel" : "precursor.how_to";
        return Component.translatable(TinkerFighter.key("tooltip", key)).withStyle(ChatFormatting.GRAY);
    }

    @Override
    public Component getName(ItemStack stack)
    {
        ItemStack result = getResult(stack);
        if (result.isEmpty())
        {
            return super.getName(stack);
        }
        return Component.translatable(getDescriptionId() + "." + materialPath(result), result.getHoverName());
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag)
    {
        tooltip.add(Component.translatable(TinkerFighter.key("tooltip", "precursor.not_assemblable")).withStyle(ChatFormatting.RED));
        tooltip.add(heatingHint(stack));
    }
}
