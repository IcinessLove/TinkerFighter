package com.diacletia.tinkerfighter.registry;

import com.diacletia.tinkerfighter.TinkerFighter;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraftforge.event.AddPackFindersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.resource.PathPackResources;

/** 将联动配方和材料定义放在模组默认数据之后。 */
@Mod.EventBusSubscriber(modid = TinkerFighter.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class TFRecipeOverrides
{
    private TFRecipeOverrides() {}

    @SubscribeEvent
    public static void register(AddPackFindersEvent event)
    {
        if (event.getPackType() != PackType.SERVER_DATA) return;
        addPack(event, "recipe_overrides", "material_overrides");
        if (ModList.get().isLoaded("tinkers_things")) addPack(event, "laminar", "tinkers_things_overrides");
    }

    private static void addPack(AddPackFindersEvent event, String folder, String name)
    {
        var path = ModList.get().getModFileById(TinkerFighter.MOD_ID).getFile().findResource("builtin", folder);
        String id = TinkerFighter.MOD_ID + ":" + name;
        Pack.ResourcesSupplier supplier = key -> new PathPackResources(key, true, path);
        var info = Pack.readPackInfo(id, supplier);
        if (info == null) return;
        var pack = Pack.create(id, Component.literal("TinkerFighter " + name), true, supplier, info,
                PackType.SERVER_DATA, Pack.Position.TOP, true, PackSource.BUILT_IN);
        event.addRepositorySource(consumer -> consumer.accept(pack));
    }
}
