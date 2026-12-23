package com.diacletia.tinkerfighter.data.client;

import com.diacletia.tinkerfighter.TinkerFighter;
import com.diacletia.tinkerfighter.registry.TFFluids;
import com.mojang.blaze3d.shaders.FogShape;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.data.PackOutput;
import slimeknights.mantle.fluid.texture.AbstractFluidTextureProvider;
import slimeknights.mantle.registration.object.FluidObject;

/** 流体贴图：全部借用匠魂的灰度流体贴图再着色 */
public class TFFluidTextureProvider extends AbstractFluidTextureProvider
{
    private static final ResourceLocation MOLTEN = new ResourceLocation("tconstruct", "fluid/molten/");
    private static final ResourceLocation LIQUID = new ResourceLocation("tconstruct", "fluid/liquid/");

    public TFFluidTextureProvider(PackOutput packOutput)
    {
        super(packOutput, TinkerFighter.MOD_ID);
    }

    @Override
    public void addTextures()
    {
        molten(TFFluids.MOLTEN_WITHERED, 0xFF3E3443);
        molten(TFFluids.MOLTEN_XENO_BRONZE, 0xFF6170B6);
        molten(TFFluids.MOLTEN_EMPEROR_SLIME, 0xFF9355D1);
        molten(TFFluids.MOLTEN_CARBORUNDUM, 0xFF40875A);
        molten(TFFluids.MOLTEN_JADEITE, 0xFF17DD62);
        molten(TFFluids.MOLTEN_CLAY_COATED_STEEL, 0xFF8A7F74);
        molten(TFFluids.MOLTEN_HIGH_CARBON_STEEL, 0xFF4B535E);
        molten(TFFluids.MOLTEN_HIGH_SPEED_STEEL, 0xFF8CA9BC);
        molten(TFFluids.MOLTEN_TUNGSTEN_STEEL, 0xFF6683A8);
        molten(TFFluids.MOLTEN_SONIC_STEEL, 0xFF2B7F89);
        molten(TFFluids.MOLTEN_BLACK_STEEL, 0xFF2A2A31);
        molten(TFFluids.MOLTEN_SOUL_GOLD, 0xFF977A42);
        liquid(TFFluids.LIQUID_WITHER, 0xFF2B2830);
        liquid(TFFluids.MILK_LACQUER, 0xFF9C4A35);
        liquid(TFFluids.VISCOUS_SOUL, 0xFF4D3A2B);
        liquid(TFFluids.PINE_RESIN, 0xFFC77A1A);
        liquid(TFFluids.ACACIA_GUM, 0xFFE3CB6E);
        molten(TFFluids.MOLTEN_CRYING_OBSIDIAN, 0xFF5A2A9C);
    }

    private void molten(FluidObject<?> fluid, int color)
    {
        texture(fluid).root(MOLTEN).still().flowing().camera().color(color)
                .calculateFogColor(true).fog(FogShape.SPHERE, 0.25f, 2);
    }

    private void liquid(FluidObject<?> fluid, int color)
    {
        texture(fluid).root(LIQUID).still().flowing().color(color)
                .calculateFogColor(true).fog(FogShape.SPHERE, 0.25f, 4);
    }

    @Override
    public String getName()
    {
        return "TinkerFighter Fluid Textures";
    }
}
