package com.diacletia.tinkerfighter.gametest;

import com.diacletia.tinkerfighter.TinkerFighter;
import com.diacletia.tinkerfighter.library.TFMaterialIds;
import com.diacletia.tinkerfighter.registry.TFItems;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.registries.ForgeRegistries;
import slimeknights.tconstruct.library.materials.definition.MaterialVariant;
import slimeknights.tconstruct.library.materials.definition.MaterialVariantId;
import slimeknights.tconstruct.library.modifiers.modules.capacity.OverslimeModule;
import slimeknights.tconstruct.library.recipe.partbuilder.Pattern;
import slimeknights.tconstruct.library.tools.helper.ToolBuildHandler;
import slimeknights.tconstruct.library.tools.nbt.MaterialNBT;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;
import slimeknights.tconstruct.tables.block.entity.table.PartBuilderBlockEntity;
import slimeknights.tconstruct.tools.TinkerToolParts;
import slimeknights.tconstruct.tools.TinkerTools;
import slimeknights.tconstruct.tools.data.ModifierIds;
import slimeknights.tconstruct.tools.data.material.MaterialIds;

@GameTestHolder(TinkerFighter.MOD_ID)
@PrefixGameTestTemplate(false)
public final class InitialOverslimeTests
{
    @GameTest(template = "empty")
    public static void onlyNewArmyToolsReceiveOverslime(GameTestHelper helper)
    {
        var emperor = MaterialVariant.of((MaterialVariantId)TFMaterialIds.EMPEROR_SLIME);
        var knight = MaterialVariant.of((MaterialVariantId)MaterialIds.knightslime);
        var iron = MaterialVariant.of((MaterialVariantId)MaterialIds.iron);
        var slime = OverslimeModule.INSTANCE;
        var blade = ToolStack.from(ToolBuildHandler.buildItemFromMaterials(TinkerTools.cleaver.get(),
                MaterialNBT.of(emperor, emperor, emperor, knight)));
        helper.assertTrue(slime.getAmount(blade) == 50, "three commanders share one initial fill");
        var dagger = ToolStack.from(ToolBuildHandler.buildItemFromMaterials(TinkerTools.dagger.get(),
                MaterialNBT.of(emperor, knight)));
        helper.assertTrue(slime.getAmount(dagger) == Math.min(50, OverslimeModule.getCapacity(dagger)), "capacity limit");
        var chest = ToolStack.from(ToolBuildHandler.buildItemFromMaterials(TinkerTools.plateArmor.get(ArmorItem.Type.CHESTPLATE),
                MaterialNBT.of(emperor, iron)));
        helper.assertTrue(slime.getAmount(chest) == 0, "guard armor has no free charge");
        var bow = ToolStack.from(ToolBuildHandler.buildItemFromMaterials(TinkerTools.longbow.get(),
                MaterialNBT.of(emperor, knight, emperor, MaterialVariant.of((MaterialVariantId)MaterialIds.string))));
        helper.assertTrue(slime.getAmount(bow) == 50, "launcher receives the same initial fill");
        slime.setAmountRaw(blade.getPersistentData(), 0);
        blade = ToolStack.from(blade.createStack());
        blade.addModifier(ModifierIds.sharpness, 1);
        blade.setDamage(10);
        blade.setDamage(0);
        blade.replaceMaterial(0, iron);
        blade.replaceMaterial(0, emperor);
        blade.rebuildStats();
        helper.assertTrue(slime.getAmount(blade) == 0, "repair, modifiers and part swaps cannot refill");
        var plain = ToolStack.from(ToolBuildHandler.buildItemFromMaterials(TinkerTools.dagger.get(), MaterialNBT.of(iron, iron)));
        plain.replaceMaterial(0, emperor);
        helper.assertTrue(slime.getAmount(plain) == 0, "adding an emperor part later cannot refill");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void prismarineCopperPlatingInPartBuilder(GameTestHelper helper)
    {
        var pos = new BlockPos(1, 1, 1);
        var builder = ForgeRegistries.BLOCKS.getValue(new ResourceLocation("tconstruct", "part_builder"));
        var pattern = ForgeRegistries.ITEMS.getValue(new ResourceLocation("tconstruct", "pattern"));
        helper.setBlock(pos, builder);
        var table = (PartBuilderBlockEntity)helper.getBlockEntity(pos);
        var player = helper.makeMockPlayer();
        for (var slot : ArmorItem.Type.values())
        {
            int cost = switch (slot) {
                case HELMET -> 3;
                case CHESTPLATE -> 6;
                case LEGGINGS -> 5;
                case BOOTS -> 2;
            };
            var part = TinkerToolParts.plating.get(slot);
            table.setItem(PartBuilderBlockEntity.PATTERN_SLOT, new ItemStack(pattern));
            table.setItem(PartBuilderBlockEntity.MATERIAL_SLOT, new ItemStack(TFItems.PRISMARINE_COPPER_INGOT, cost));
            table.selectRecipe(new Pattern(ForgeRegistries.ITEMS.getKey(part).toString()));
            var result = table.calcResult(player);
            helper.assertTrue(result.is(part) && part.getMaterial(result).equals(TFMaterialIds.PRISMARINE_COPPER),
                    "part builder " + slot + " got " + result + " " + result.getTag() + " choices " + table.getSortedButtons());
            table.onCraft(player, result, 1);
            helper.assertTrue(table.getItem(PartBuilderBlockEntity.MATERIAL_SLOT).isEmpty(), "wrong plating cost " + slot);
        }
        helper.succeed();
    }
}
