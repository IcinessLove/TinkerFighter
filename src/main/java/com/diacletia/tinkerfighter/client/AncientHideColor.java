package com.diacletia.tinkerfighter.client;

import com.diacletia.tinkerfighter.TinkerFighter;
import com.diacletia.tinkerfighter.registry.TFItems;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterColorHandlersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = TinkerFighter.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class AncientHideColor
{
    private AncientHideColor() {}

    @SubscribeEvent
    public static void register(RegisterColorHandlersEvent.Item event)
    {
        event.register((stack, layer) -> 0xFF8796B2, TFItems.ANCIENT_HIDE.get());
    }
}
