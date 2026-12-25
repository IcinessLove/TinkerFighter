package com.diacletia.tinkerfighter.data.material;

import net.minecraft.data.PackOutput;
import net.minecraftforge.common.data.ExistingFileHelper;
import slimeknights.tconstruct.library.client.data.material.AbstractMaterialRenderInfoProvider;
import slimeknights.tconstruct.library.client.data.material.AbstractMaterialSpriteProvider;

import javax.annotation.Nullable;

import static com.diacletia.tinkerfighter.library.TFMaterialIds.*;

/** 材料渲染信息：文字颜色、缺贴图时的回退 */
public class TFMaterialRenderInfoProvider extends AbstractMaterialRenderInfoProvider
{
    public TFMaterialRenderInfoProvider(PackOutput packOutput, @Nullable AbstractMaterialSpriteProvider materialSprites, @Nullable ExistingFileHelper existingFileHelper)
    {
        super(packOutput, materialSprites, existingFileHelper);
    }

    @Override
    protected void addMaterialRenderInfo()
    {
        buildRenderInfo(LIQUID_WITHER).color(0x57515D).fallbacks("slime");
        buildRenderInfo(WITHERED).color(0x5C4B60).fallbacks("metal");
        buildRenderInfo(XENO_BRONZE).color(0x8494CC).fallbacks("metal");
        buildRenderInfo(EMPEROR_SLIME).color(0xC697ED).fallbacks("metal");
        buildRenderInfo(TOXIC_BONE).color(0xB7DF47).fallbacks("bone", "rock");
        buildRenderInfo(CARBORUNDUM).color(0x5EA676).fallbacks("crystal", "metal");
        buildRenderInfo(CLAY_COATED_STEEL).color(0x98918A).fallbacks("metal");
        buildRenderInfo(CLAY_COATED_STEEL_UNHEATED).color(0xAE8F7B).fallbacks("rock", "metal");
        buildRenderInfo(HIGH_CARBON_STEEL).color(0x69737F).fallbacks("metal");
        buildRenderInfo(HIGH_SPEED_STEEL).color(0x8CA9BC).fallbacks("metal");
        buildRenderInfo(HIGH_SPEED_STEEL_PRECURSOR).color(0xD9822F).fallbacks("slime", "metal");
        buildRenderInfo(SILKY_CLOTH).color(0xF5C7BC).fallbacks("cloth");
        buildRenderInfo(ROTTEN_HIDE).color(0xBE7953).fallbacks("leather", "cloth");
        buildRenderInfo(PRISMARINE_COPPER).color(0x54CBBA).fallbacks("metal");
        buildRenderInfo(GLOW_WOOD).color(0xFFDB65).fallbacks("wood", "stick");
        buildRenderInfo(TUNGSTEN_STEEL).color(0x8098BD).fallbacks("metal");
        buildRenderInfo(TUNGSTEN_STEEL_PRECURSOR).color(0xEF863D).fallbacks("metal");
        buildRenderInfo(JIZHU).color(0x8F3826).fallbacks("wood", "stick");
        buildRenderInfo(SONIC_STEEL).color(0x4AA1A6).fallbacks("metal");
        buildRenderInfo(BLACK_STEEL).color(0x50505B).fallbacks("metal");
        buildRenderInfo(VISCOUS_SOUL).color(0x6D543F).fallbacks("slime");
        buildRenderInfo(CHAIN).color(0x565C6B).fallbacks("metal");
        buildRenderInfo(LILY_PAD).color(0x67AC58).fallbacks("vine");
        buildRenderInfo(SOULWOOD).color(0x5A388F).fallbacks("wood", "stick");
        buildRenderInfo(EARTH_GRASS_ROPE).color(0x57A83F).fallbacks("vine");
        buildRenderInfo(SKY_GRASS_ROPE).color(0x4194A6).fallbacks("vine");
        buildRenderInfo(ICHOR_GRASS_ROPE).color(0xCC633F).fallbacks("vine");
        buildRenderInfo(ENDER_GRASS_ROPE).color(0x9262C2).fallbacks("vine");
        buildRenderInfo(WHEAT).color(0xDBB654).fallbacks("vine");
        buildRenderInfo(AMBER).color(0xE8A53A).fallbacks("slime");
        // 铭文青铜：和匠魂青铜同色，靠刻纹区分
        for (com.diacletia.tinkerfighter.library.Inscription inscription : com.diacletia.tinkerfighter.library.Inscription.values())
        {
            buildRenderInfo(inscription.material()).color(0xD49765).fallbacks("metal");
        }
        buildRenderInfo(GLUED_WOOD).color(0xD0B062).fallbacks("wood", "stick");
        buildRenderInfo(FERN_BUNDLE).color(0x6FA83E).fallbacks("vine", "wood");
        buildRenderInfo(RESIN_WOOD).color(0xB06A2B).fallbacks("wood", "stick");
        buildRenderInfo(ICE_JADE).color(0x7CC9BA).fallbacks("crystal", "metal");
        buildRenderInfo(JINGLIULI).color(0xB9C9C9).fallbacks("crystal", "metal");
        buildRenderInfo(INDUCED_WOOD).color(0xBA8669).fallbacks("wood", "stick");
        buildRenderInfo(BRASS).color(0xD6B04A).fallbacks("metal");
        buildRenderInfo(SOUL_GOLD).color(0xB89A56).fallbacks("metal");
    }

    @Override
    public String getName()
    {
        return "TinkerFighter Material Render Info";
    }
}
