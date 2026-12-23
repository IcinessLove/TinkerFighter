package com.diacletia.tinkerfighter.client;

import com.diacletia.tinkerfighter.TinkerFighter;
import com.diacletia.tinkerfighter.content.item.PrecursorPartItem;
import com.diacletia.tinkerfighter.library.AbilityCooldown;
import com.diacletia.tinkerfighter.registry.TFItems;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.tools.item.IModifiable;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;

/** 客户端、Forge 总线上的事件 */
@Mod.EventBusSubscriber(modid = TinkerFighter.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class TFClientForgeEvents
{
    private TFClientForgeEvents() {}

    @SubscribeEvent
    public static void onItemTooltip(ItemTooltipEvent event)
    {
        ItemStack stack = event.getItemStack();
        if (stack.is(slimeknights.tconstruct.tools.TinkerModifiers.silkyCloth.get()))
        {
            event.getToolTip().add(Component.translatable("tooltip.tinkerfighter.silk_lining").withStyle(ChatFormatting.GRAY));
            if (net.minecraftforge.fml.ModList.get().isLoaded("tinkers_things"))
            {
                event.getToolTip().add(Component.translatable("tooltip.tinkerfighter.silk_lining.laminar").withStyle(ChatFormatting.GRAY));
            }
            return;
        }
        if (stack.is(TFItems.SILK_WRAPPED_JEWEL.get()))
        {
            event.getToolTip().add(Component.translatable("item.tinkerfighter.silk_wrapped_jewel.tooltip").withStyle(ChatFormatting.GRAY));
            return;
        }
        if (stack.is(TFItems.TUNGSTEN_STEEL_PRECURSOR_INGOT.get()))
        {
            event.getToolTip().add(PrecursorPartItem.heatingHint(stack));
            return;
        }
        // 末影传送是匠魂的代码词条，在 Shift 提示末尾补上冷却时长和剩余时间。
        if (stack.getItem() instanceof IModifiable && Screen.hasShiftDown())
        {
            ToolStack tool = ToolStack.from(stack);
            ModifierEntry entry = tool.getModifiers().getEntry(AbilityCooldown.ENDERPORTING.id());
            if (entry.getLevel() > 0)
            {
                AbilityCooldown.ENDERPORTING.addTooltip(tool, entry, event.getEntity(), event.getToolTip());
            }
        }
    }
}
