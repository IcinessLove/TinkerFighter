package com.diacletia.tinkerfighter.client;

import com.diacletia.tinkerfighter.TinkerFighter;
import com.diacletia.tinkerfighter.content.item.HotItem;
import com.diacletia.tinkerfighter.content.item.PrecursorPartItem;
import com.diacletia.tinkerfighter.registry.TFFluids;
import com.diacletia.tinkerfighter.registry.TFItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;
import net.minecraftforge.client.event.RegisterColorHandlersEvent;
import slimeknights.tconstruct.library.client.modifiers.model.ModifierModel;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.client.event.RegisterItemDecorationsEvent;
import net.minecraftforge.client.model.DynamicFluidContainerModel;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.client.IItemDecorator;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import com.diacletia.tinkerfighter.library.TFCooldowns;
import slimeknights.tconstruct.library.tools.item.IModifiable;
import slimeknights.mantle.registration.object.FluidObject;

import java.util.Map;
import java.util.function.UnaryOperator;

/** 客户端 MOD 总线事件 */
@Mod.EventBusSubscriber(modid = TinkerFighter.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class TFClientEvents
{
    private TFClientEvents() {}

    @SubscribeEvent
    public static void clientSetup(FMLClientSetupEvent event)
    {
        HotItem.clientGameTime = () -> {
            var level = Minecraft.getInstance().level;
            return level == null ? 0L : level.getGameTime();
        };
        if (GlowPreview.enabled())
        {
            net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(GlowPreview::onTitle);
            net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(GlowPreview::onGui);
        }
        if (DuelBot.enabled())
        {
            net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(DuelBot::onClientTick);
        }
    }

    /** 铭文青铜红光的模型类型：要在匠魂第一次读取 modifier model map 之前登记，这个事件在资源加载前触发 */
    @SubscribeEvent
    public static void registerReloadListeners(RegisterClientReloadListenersEvent event)
    {
        ModifierModel.LOADER.register(InscriptionGlowModel.ID, InscriptionGlowModel.LOADER);
        ModifierModel.LOADER.register(ConcealedEdgeModel.ID, ConcealedEdgeModel.LOADER);
    }

    @SubscribeEvent
    public static void registerItemColors(RegisterColorHandlersEvent.Item event)
    {
        // 两色共用同一套铭文图案，红砂模单独着色。
        for (var cast : TFItems.INSCRIBED_RED_SAND_CASTS.values())
        {
            event.register((stack, layer) -> 0xFFE38A50, cast.get());
        }
        DynamicFluidContainerModel.Colors colors = new DynamicFluidContainerModel.Colors();
        for (FluidObject<?> fluid : TFFluids.MOLTEN_METALS)
        {
            event.register(colors, fluid.asItem());
        }
        event.register(colors, TFFluids.MOLTEN_CARBORUNDUM.asItem(), TFFluids.MOLTEN_JADEITE.asItem(), TFFluids.LIQUID_WITHER.asItem(), TFFluids.MILK_LACQUER.asItem());
    }

    /** 顺势一击：在原版攻击指示器（准星下 / 快捷栏旁）上画红线 */
    @SubscribeEvent
    public static void registerOverlays(RegisterGuiOverlaysEvent event)
    {
        event.registerAbove(VanillaGuiOverlay.CROSSHAIR.id(), "follow_through_crosshair", FollowThroughIndicator::renderCrosshair);
        event.registerAbove(VanillaGuiOverlay.HOTBAR.id(), "follow_through_hotbar", FollowThroughIndicator::renderHotbar);
    }

    /** 热的物品、前体部件改用代理模型 */
    @SubscribeEvent
    public static void modifyBakingResult(ModelEvent.ModifyBakingResult event)
    {
        Map<net.minecraft.resources.ResourceLocation, BakedModel> models = event.getModels();
        wrap(models, "hot_item", HotItem::getOriginal);
        wrap(models, "precursor_part", PrecursorPartItem::getDisplayStack);
    }

    private static void wrap(Map<net.minecraft.resources.ResourceLocation, BakedModel> models, String item, UnaryOperator<ItemStack> delegate)
    {
        ModelResourceLocation location = new ModelResourceLocation(TinkerFighter.getResource(item), "inventory");
        BakedModel original = models.get(location);
        if (original != null)
        {
            models.put(location, new DelegatingItemModel(original, delegate));
        }
    }

    /** 热的物品在物品栏里盖一层橙红色 */
    @SubscribeEvent
    public static void registerDecorations(RegisterItemDecorationsEvent event)
    {
        event.register(TFItems.HOT_ITEM.get(), (graphics, font, stack, x, y) -> {
            graphics.fill(RenderType.guiOverlay(), x, y, x + 16, y + 16, 0x50FF4A10);
            return false;
        });

        // 带冷却特性的匠魂工具 / 盔甲：和原版末影珍珠一样，从下往上画剩余冷却
        IItemDecorator cooldown = (graphics, font, stack, x, y) -> {
            Player player = Minecraft.getInstance().player;
            if (player != null)
            {
                float fraction = TFCooldowns.overlayFraction(player, stack);
                if (fraction > 0)
                {
                    int top = y + Mth.floor(16 * (1 - fraction));
                    graphics.fill(RenderType.guiOverlay(), x, top, x + 16, y + 16, 0x7FFFFFFF);
                }
            }
            return false;
        };
        for (Item item : ForgeRegistries.ITEMS)
        {
            if (item instanceof IModifiable)
            {
                event.register(item, cooldown);
            }
        }
    }
}
