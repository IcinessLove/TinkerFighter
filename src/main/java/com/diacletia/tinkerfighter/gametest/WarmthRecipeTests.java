package com.diacletia.tinkerfighter.gametest;

import com.diacletia.tinkerfighter.TinkerFighter;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import slimeknights.tconstruct.library.materials.definition.MaterialVariant;
import slimeknights.tconstruct.library.materials.definition.MaterialVariantId;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.tools.SlotType;
import slimeknights.tconstruct.library.tools.item.IModifiable;
import slimeknights.tconstruct.library.tools.nbt.MaterialNBT;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;
import slimeknights.tconstruct.tables.TinkerTables;
import slimeknights.tconstruct.tables.block.entity.table.TinkerStationBlockEntity;
import slimeknights.tconstruct.tables.menu.TinkerStationContainerMenu;
import slimeknights.tconstruct.tools.TinkerTools;
import slimeknights.tconstruct.tools.data.material.MaterialIds;

@GameTestHolder(TinkerFighter.MOD_ID)
@PrefixGameTestTemplate(false)
public class WarmthRecipeTests
{
    private static final ModifierId WARMTH = new ModifierId(TinkerFighter.MOD_ID, "warmth");

    @GameTest(template = "empty")
    public static void warmthStation(GameTestHelper helper)
    {
        var id = TinkerFighter.getResource("tools/modifiers/ability/warmth");
        var recipe = helper.getLevel().getRecipeManager().byKey(id).orElseThrow();
        var pos = new BlockPos(1, 1, 1);
        helper.setBlock(pos, TinkerTables.tinkerStation.get());
        var station = (TinkerStationBlockEntity)helper.getBlockEntity(pos);
        var player = helper.makeMockPlayer();
        player.containerMenu = new TinkerStationContainerMenu(1, player.getInventory(), station);

        var iron = MaterialVariant.of((MaterialVariantId)MaterialIds.iron);
        var sword = TinkerTools.sword.get();
        var blade = ToolStack.createTool(sword, sword.getToolDefinition(), MaterialNBT.of(iron, iron, iron));
        station.setItem(0, blade.createStack());
        station.setItem(1, new ItemStack(Items.BLUE_WOOL, 12));
        station.setItem(2, new ItemStack(Items.LEATHER, 4));
        helper.assertTrue(station.calcResult(player).isEmpty(), "warmth should not apply to swords");

        Item chest = TinkerTools.plateArmor.get(ArmorItem.Type.CHESTPLATE);
        var armor = ToolStack.createTool(chest, ((IModifiable)chest).getToolDefinition(), MaterialNBT.of(iron, iron));
        armor.getPersistentData().addSlots(SlotType.ABILITY, -armor.getFreeSlots(SlotType.ABILITY));
        station.setItem(0, armor.createStack());
        helper.assertTrue(station.calcResult(player).isEmpty(), "warmth needs an ability slot");

        // 保留第二个能力槽，确认重复强化是被等级上限拦住的。
        armor.getPersistentData().addSlots(SlotType.ABILITY, 2);
        station.setItem(0, armor.createStack());
        station.setItem(1, new ItemStack(Items.BLUE_WOOL, 11));
        helper.assertTrue(station.calcResult(player).isEmpty(), "eleven wool should not suffice");
        station.setItem(1, new ItemStack(Items.BLUE_WOOL, 12));
        station.setItem(2, new ItemStack(Items.LEATHER, 3));
        helper.assertTrue(station.calcResult(player).isEmpty(), "three leather should not suffice");
        station.setItem(2, new ItemStack(Items.LEATHER, 4));
        var result = station.calcResult(player);
        helper.assertTrue(result.is(chest) && station.getLastRecipe() == recipe, "warmth should accept dyed wool on plate armor");
        station.onCraft(player, result, 1);
        helper.assertTrue(station.getItem(1).isEmpty() && station.getItem(2).isEmpty(), "warmth must consume 12 wool and 4 leather");
        var upgraded = ToolStack.from(result);
        helper.assertTrue(upgraded.getModifierLevel(WARMTH) == 1 && upgraded.getFreeSlots(SlotType.ABILITY) == 1,
                "warmth I should cost exactly one ability slot");
        for (var type : new SlotType[]{SlotType.UPGRADE, SlotType.DEFENSE, SlotType.SOUL})
            helper.assertTrue(upgraded.getFreeSlots(type) == armor.getFreeSlots(type), "warmth changed " + type);

        station.setItem(0, result.copy());
        station.setItem(1, new ItemStack(Items.WHITE_WOOL, 12));
        station.setItem(2, new ItemStack(Items.LEATHER, 4));
        helper.assertTrue(station.calcResult(player).isEmpty() && station.getItem(1).getCount() == 12
                && station.getItem(2).getCount() == 4, "a second warmth must be rejected without consuming ingredients");
        helper.succeed();
    }
}
