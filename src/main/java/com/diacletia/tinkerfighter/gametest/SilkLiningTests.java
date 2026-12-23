package com.diacletia.tinkerfighter.gametest;

import com.diacletia.tinkerfighter.TinkerFighter;
import com.diacletia.tinkerfighter.library.TFMaterialIds;
import com.diacletia.tinkerfighter.registry.TFModifiers;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import slimeknights.tconstruct.library.tools.context.EquipmentChangeContext;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.TransientCraftingContainer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import slimeknights.tconstruct.library.materials.definition.MaterialId;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.recipe.material.MaterialRecipeCache;
import slimeknights.tconstruct.library.tools.SlotType;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;
import slimeknights.tconstruct.tables.TinkerTables;
import slimeknights.tconstruct.tables.block.entity.table.TinkerStationBlockEntity;
import slimeknights.tconstruct.tables.menu.TinkerStationContainerMenu;
import slimeknights.tconstruct.tools.TinkerModifiers;
import slimeknights.tconstruct.tools.data.material.MaterialIds;

import java.util.List;

@GameTestHolder(TinkerFighter.MOD_ID)
@PrefixGameTestTemplate(false)
public final class SilkLiningTests
{
    private record Piece(String recipe, EquipmentSlot slot, String pattern) {}
    private static final List<Piece> PIECES = List.of(
            new Piece("goggles", EquipmentSlot.HEAD, "l l" + "gcg" + "l l"),
            new Piece("chestplate", EquipmentSlot.CHEST, "lsl" + "lcl" + "lcl"),
            new Piece("pants", EquipmentSlot.LEGS, "lfl" + "c c" + "l l"),
            new Piece("boots", EquipmentSlot.FEET, "s s" + "lcl"));

    @GameTest(template = "empty")
    public static void lilyPadTravelerLining(GameTestHelper helper)
    {
        for (var piece : PIECES)
        {
            checkLilyPad(helper, ToolStack.from(craft(helper, piece, Items.LILY_PAD)));
            var level = helper.getLevel();
            helper.assertTrue(level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, grid(piece, Items.SCUTE), level).isEmpty(),
                    "scutes must not replace leather in " + piece.recipe());
            if (piece.slot() == EquipmentSlot.FEET)
            {
                var boots = craft(helper, piece, Items.LEATHER);
                checkLilyPad(helper, ToolStack.from(replaceBootLining(helper, boots, Items.LILY_PAD)));
            }
        }
        helper.succeed();
    }

    static void checkLilyPad(GameTestHelper helper, ToolStack armor)
    {
        helper.assertTrue(armor.getMaterial(armor.getMaterials().size() - 1).getId().equals(TFMaterialIds.LILY_PAD)
                        && armor.getModifierLevel(TFModifiers.HYDROPHOBIC.getId()) == 1,
                "expected one hydrophobic trait on " + armor.getItem() + ": " + armor.getModifierList());
    }

    @GameTest(template = "empty")
    public static void silkTravelerLining(GameTestHelper helper)
    {
        var cloth = TinkerModifiers.silkyCloth.get();
        var materialRecipe = MaterialRecipeCache.findRecipe(new ItemStack(cloth));
        helper.assertTrue(materialRecipe != null, "silky cloth has no material recipe");
        var silk = materialRecipe.getMaterial().getId();
        helper.assertTrue(silk.getPath().equals("silky_cloth") && (silk.getNamespace().equals("tinkers_things")
                || silk.getNamespace().equals(TinkerFighter.MOD_ID)), "unexpected silky cloth material: " + silk);
        boolean things = net.minecraftforge.fml.ModList.get().isLoaded("tinkers_things");
        helper.assertTrue(silk.getNamespace().equals(things ? "tinkers_things" : TinkerFighter.MOD_ID),
                "silk provider mismatch " + silk);
        long matches = helper.getLevel().getRecipeManager().getAllRecipesFor(slimeknights.tconstruct.library.recipe.TinkerRecipeTypes.MATERIAL.get())
                .stream().filter(recipe -> recipe.getIngredient().test(new ItemStack(cloth))).count();
        helper.assertTrue(matches == 1, "expected one material recipe for silk, got " + matches);
        System.out.println("[silkTravelerLining] using " + silk);
        var toxin = new ModifierId(silk.getNamespace(), "silkitoxin");

        Player wearer = helper.makeMockPlayer();
        float baseHealth = wearer.getMaxHealth();
        int equipped = 0;
        for (var piece : PIECES)
        {
            var leather = craft(helper, piece, Items.LEATHER);
            var crafted = craft(helper, piece, cloth);
            checkSilk(helper, piece, leather, crafted, silk, toxin);
            equip(wearer, piece.slot(), crafted, toxin);
            equipped++;
            helper.assertTrue(wearer.getMaxHealth() == baseHealth - 3 * equipped,
                    piece.recipe() + " maximum health after equipping " + equipped + " pieces: " + wearer.getMaxHealth());
            if (piece.slot() == EquipmentSlot.FEET)
            {
                var swapped = replaceBootLining(helper, leather.copy(), cloth);
                checkSilk(helper, piece, leather, swapped, silk, toxin);
            }
        }
        helper.succeed();
    }

    private static TransientCraftingContainer grid(Piece piece, Item lining)
    {
        var grid = new TransientCraftingContainer(new AbstractContainerMenu(null, 0)
        {
            @Override public ItemStack quickMoveStack(Player player, int slot) { return ItemStack.EMPTY; }
            @Override public boolean stillValid(Player player) { return true; }
        }, 3, 3);
        for (int slot = 0; slot < piece.pattern().length(); slot++)
        {
            var item = switch (piece.pattern().charAt(slot))
            {
                case 'l' -> lining;
                case 's' -> Items.STRING;
                case 'g' -> Items.GLASS_PANE;
                case 'c' -> Items.IRON_INGOT;
                case 'f' -> Items.FLINT;
                default -> Items.AIR;
            };
            if (item != Items.AIR) grid.setItem(slot, new ItemStack(item));
        }
        return grid;
    }

    private static ItemStack craft(GameTestHelper helper, Piece piece, Item lining)
    {
        var level = helper.getLevel();
        var grid = grid(piece, lining);
        var id = new ResourceLocation("tconstruct", "tools/armor/travelers/" + piece.recipe());
        var recipe = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, grid, level);
        helper.assertTrue(recipe.isPresent() && recipe.get().getId().equals(id), "expected " + id + " with " + lining);
        return recipe.orElseThrow().assemble(grid, level.registryAccess());
    }

    private static ItemStack replaceBootLining(GameTestHelper helper, ItemStack boots, Item lining)
    {
        var pos = new BlockPos(1, 1, 1);
        helper.setBlock(pos, TinkerTables.tinkerStation.get());
        var station = (TinkerStationBlockEntity)helper.getBlockEntity(pos);
        var player = helper.makeMockPlayer();
        player.containerMenu = new TinkerStationContainerMenu(1, player.getInventory(), station);
        station.setItem(0, boots);
        station.setItem(1, new ItemStack(lining, 2));
        var result = station.calcResult(player);
        helper.assertTrue(!result.isEmpty() && result.is(boots.getItem()), "station did not swap the boot lining");
        station.onCraft(player, result, 1);
        helper.assertTrue(station.getItem(1).isEmpty(), "boot lining should consume both pieces of " + lining);
        return result;
    }

    private static void checkSilk(GameTestHelper helper, Piece piece, ItemStack leather, ItemStack result,
                                  MaterialId silk, ModifierId toxin)
    {
        var control = ToolStack.from(leather);
        var armor = ToolStack.from(result);
        var name = piece.recipe() + " / " + silk;
        helper.assertTrue(result.is(leather.getItem()) && armor.getMaterial(0).getId().equals(MaterialIds.iron)
                && armor.getMaterial(1).getId().equals(silk), "wrong lining or plating: " + name);
        helper.assertTrue(armor.getModifierLevel(toxin) == 1 && control.getModifierLevel(toxin) == 0,
                "expected exactly one silkitoxin: " + name + " " + armor.getModifierList());
        helper.assertTrue(armor.getFreeSlots(SlotType.ABILITY) == control.getFreeSlots(SlotType.ABILITY) + 1,
                "expected one extra ability slot: " + name);
    }

    // 丝毒的生命上限在穿戴钩子中更新，不会写入物品本身的静态属性列表。
    static void equip(Player wearer, EquipmentSlot slot, ItemStack stack, ModifierId toxin)
    {
        var tool = ToolStack.from(stack);
        var entry = tool.getModifier(toxin);
        var change = new EquipmentChangeContext(wearer, slot, ItemStack.EMPTY, stack);
        wearer.setItemSlot(slot, stack);
        entry.getHook(ModifierHooks.EQUIPMENT_CHANGE).onEquip(tool, entry, change);
    }
}
