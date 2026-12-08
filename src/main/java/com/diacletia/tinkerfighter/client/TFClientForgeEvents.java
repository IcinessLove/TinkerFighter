package com.diacletia.tinkerfighter.client;

import com.diacletia.tinkerfighter.TinkerFighter;
import com.diacletia.tinkerfighter.library.MobilityAbility;
import net.minecraft.client.gui.screens.Screen;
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

    /**
     * 末影传送是匠魂的代码词条，没法像其他位移技能那样在词条里加提示，
     * 这里在 Shift 提示（匠魂显示属性的那一页）末尾补上冷却时长和剩余时间。
     */
    @SubscribeEvent
    public static void onItemTooltip(ItemTooltipEvent event)
    {
        ItemStack stack = event.getItemStack();
        if (stack.getItem() instanceof IModifiable && Screen.hasShiftDown())
        {
            ToolStack tool = ToolStack.from(stack);
            ModifierEntry entry = tool.getModifiers().getEntry(MobilityAbility.ENDERPORTING.id());
            if (entry.getLevel() > 0)
            {
                MobilityAbility.ENDERPORTING.addTooltip(tool, entry, event.getEntity(), event.getToolTip());
            }
        }
    }
}
