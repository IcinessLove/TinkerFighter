package com.diacletia.tinkerfighter.data.tag;

import com.diacletia.tinkerfighter.TinkerFighter;
import com.diacletia.tinkerfighter.registry.TFFluids;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.minecraft.data.tags.FluidTagsProvider;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.material.Fluid;
import net.minecraftforge.common.data.ExistingFileHelper;
import slimeknights.mantle.registration.object.FlowingFluidObject;
import slimeknights.tconstruct.common.TinkerTags;

import javax.annotation.Nullable;
import java.util.concurrent.CompletableFuture;

public class TFFluidTagProvider extends FluidTagsProvider
{
    public TFFluidTagProvider(PackOutput output, CompletableFuture<HolderLookup.Provider> lookupProvider, @Nullable ExistingFileHelper existingFileHelper)
    {
        super(output, lookupProvider, TinkerFighter.MOD_ID, existingFileHelper);
    }

    @Override
    protected void addTags(HolderLookup.Provider provider)
    {
        for (FlowingFluidObject<?> fluid : TFFluids.MOLTEN_METALS)
        {
            fluidTag(fluid);
            // 提示框按"锭 / 粒"显示
            tag(TinkerTags.Fluids.METAL_TOOLTIPS).addTag(fluid.getLocalTag());
        }
        fluidTag(TFFluids.MOLTEN_CARBORUNDUM);
        tag(TinkerTags.Fluids.LARGE_GEM_TOOLTIPS).addTag(TFFluids.MOLTEN_CARBORUNDUM.getLocalTag());
        fluidTag(TFFluids.MOLTEN_JADEITE);
        tag(TinkerTags.Fluids.LARGE_GEM_TOOLTIPS).addTag(TFFluids.MOLTEN_JADEITE.getLocalTag());
        fluidTag(TFFluids.LIQUID_WITHER);
        fluidTag(TFFluids.MILK_LACQUER);
        // 粘稠灵魂按"黏液球"（250mB）显示，熔融哭泣黑曜石按"块"（1000mB）显示
        fluidTag(TFFluids.VISCOUS_SOUL);
        tag(TinkerTags.Fluids.SLIME_TOOLTIPS).addTag(TFFluids.VISCOUS_SOUL.getLocalTag());
        // 松脂、金合欢胶按"黏液球"（250mB）显示，和每份材料的用量一致
        fluidTag(TFFluids.PINE_RESIN);
        tag(TinkerTags.Fluids.SLIME_TOOLTIPS).addTag(TFFluids.PINE_RESIN.getLocalTag());
        fluidTag(TFFluids.ACACIA_GUM);
        tag(TinkerTags.Fluids.SLIME_TOOLTIPS).addTag(TFFluids.ACACIA_GUM.getLocalTag());
        fluidTag(TFFluids.MOLTEN_CRYING_OBSIDIAN);
        tag(TinkerTags.Fluids.GLASS_TOOLTIPS).addTag(TFFluids.MOLTEN_CRYING_OBSIDIAN.getLocalTag());
    }

    private void fluidTag(FlowingFluidObject<?> fluid)
    {
        tag(fluid.getLocalTag()).add(fluid.getStill(), fluid.getFlowing());
        TagKey<Fluid> commonTag = fluid.getCommonTag();
        if (commonTag != null)
        {
            tag(commonTag).addTag(fluid.getLocalTag());
        }
    }
}
