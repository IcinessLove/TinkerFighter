package com.diacletia.tinkerfighter.gametest;

import com.diacletia.tinkerfighter.TinkerFighter;
import com.diacletia.tinkerfighter.registry.TFItems;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.TransientCraftingContainer;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingRecipe;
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
import slimeknights.tconstruct.tools.TinkerModifiers;
import slimeknights.tconstruct.tools.TinkerTools;
import slimeknights.tconstruct.tools.data.material.MaterialIds;

@GameTestHolder(TinkerFighter.MOD_ID)
@PrefixGameTestTemplate(false)
public class TreasureTests
{
    private static final ModifierId TREASURE = new ModifierId(TinkerFighter.MOD_ID, "treasure");

    @GameTest(template = "empty")
    public static void silkWrappedJewelRecipe(GameTestHelper helper)
    {
        var level = helper.getLevel();
        var id = TinkerFighter.getResource("common/silk_wrapped_jewel");
        var recipe = (CraftingRecipe)level.getRecipeManager().byKey(id).orElseThrow();
        var menu = new AbstractContainerMenu(null, 0)
        {
            @Override public ItemStack quickMoveStack(Player player, int slot) { return ItemStack.EMPTY; }
            @Override public boolean stillValid(Player player) { return true; }
        };
        var grid = new TransientCraftingContainer(menu, 3, 3);
        var cloth = TinkerModifiers.silkyCloth.get();
        grid.setItem(4, new ItemStack(Items.EMERALD));
        for (int slot : new int[]{1, 3, 5, 7})
            grid.setItem(slot, new ItemStack(cloth));
        helper.assertTrue(recipe.matches(grid, level), "four silky cloth in a cross around an emerald should match");
        var result = recipe.assemble(grid, level.registryAccess());
        helper.assertTrue(result.is(TFItems.SILK_WRAPPED_JEWEL.get()) && result.getCount() == 1, "expected one jewel");

        grid.setItem(1, ItemStack.EMPTY);
        helper.assertTrue(!recipe.matches(grid, level), "three silky cloth should not suffice");
        grid.setItem(0, new ItemStack(cloth));
        helper.assertTrue(!recipe.matches(grid, level), "a corner cannot replace the top cloth");
        grid.setItem(0, ItemStack.EMPTY);
        grid.setItem(1, new ItemStack(Items.EMERALD));
        grid.setItem(4, new ItemStack(cloth));
        helper.assertTrue(!recipe.matches(grid, level), "emerald must be in the center");

        grid.setItem(4, new ItemStack(Items.EMERALD));
        grid.setItem(1, new ItemStack(cloth));
        for (int slot : new int[]{0, 2, 6, 8})
            grid.setItem(slot, new ItemStack(cloth));
        helper.assertTrue(!recipe.matches(grid, level), "old eight-cloth recipe must not match");
        helper.succeed();
    }

    private static void applyJewel(GameTestHelper helper, BlockPos pos, ToolStack original)
    {
        var id = TinkerFighter.getResource("tools/modifiers/slotless/treasure");
        var recipe = helper.getLevel().getRecipeManager().byKey(id).orElseThrow();
        helper.setBlock(pos, TinkerTables.tinkerStation.get());
        var station = (TinkerStationBlockEntity)helper.getBlockEntity(pos);
        var player = helper.makeMockPlayer();
        player.containerMenu = new TinkerStationContainerMenu(1, player.getInventory(), station);
        var jewel = TFItems.SILK_WRAPPED_JEWEL.get();
        station.setItem(0, original.createStack());
        station.setItem(1, new ItemStack(jewel));
        var result = station.calcResult(player);
        helper.assertTrue(!result.isEmpty() && station.getLastRecipe() == recipe, "station should match treasure on " + original.getItem());
        station.onCraft(player, result, 1);
        helper.assertTrue(station.getItem(1).isEmpty(), "station must consume the jewel");
        var upgraded = ToolStack.from(result);
        helper.assertTrue(result.is(original.getItem()) && upgraded.getModifierLevel(TREASURE) == 1, "missing treasure I");
        helper.assertTrue(upgraded.getFreeSlots(SlotType.UPGRADE) == original.getFreeSlots(SlotType.UPGRADE) + 1,
                "treasure must add one upgrade slot");
        for (var type : new SlotType[]{SlotType.ABILITY, SlotType.DEFENSE, SlotType.SOUL})
            helper.assertTrue(upgraded.getFreeSlots(type) == original.getFreeSlots(type), "treasure changed " + type);

        station.setItem(0, result.copy());
        station.setItem(1, new ItemStack(jewel));
        helper.assertTrue(station.calcResult(player).isEmpty() && station.getItem(1).is(jewel),
                "a second jewel must be rejected and kept");
    }

    @GameTest(template = "empty")
    public static void treasureStation(GameTestHelper helper)
    {
        var iron = MaterialVariant.of((MaterialVariantId)MaterialIds.iron);
        var sword = TinkerTools.sword.get();
        var blade = ToolStack.createTool(sword, sword.getToolDefinition(), MaterialNBT.of(iron, iron, iron));
        // 工具没有剩余升级槽时也应能镶嵌。胸甲另外验证原有槽位保留。
        blade.getPersistentData().addSlots(SlotType.UPGRADE, -blade.getFreeSlots(SlotType.UPGRADE));
        helper.assertTrue(blade.getFreeSlots(SlotType.UPGRADE) == 0, "test requires no free upgrade slots");
        applyJewel(helper, new BlockPos(0, 1, 0), blade);
        Item chest = TinkerTools.plateArmor.get(ArmorItem.Type.CHESTPLATE);
        var armor = ToolStack.createTool(chest, ((IModifiable)chest).getToolDefinition(), MaterialNBT.of(iron, iron));
        applyJewel(helper, new BlockPos(1, 1, 0), armor);
        helper.succeed();
    }
}
