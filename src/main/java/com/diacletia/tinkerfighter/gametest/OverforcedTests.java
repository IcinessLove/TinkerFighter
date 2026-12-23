package com.diacletia.tinkerfighter.gametest;

import com.diacletia.tinkerfighter.TinkerFighter;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import slimeknights.tconstruct.library.materials.definition.MaterialId;
import slimeknights.tconstruct.library.materials.definition.MaterialVariant;
import slimeknights.tconstruct.library.materials.definition.MaterialVariantId;
import slimeknights.tconstruct.library.modifiers.modules.capacity.OverslimeModule;
import slimeknights.tconstruct.library.tools.item.IModifiable;
import slimeknights.tconstruct.library.tools.nbt.MaterialNBT;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;
import slimeknights.tconstruct.library.tools.stat.ToolStats;
import slimeknights.tconstruct.tables.TinkerTables;
import slimeknights.tconstruct.tables.block.entity.table.TinkerStationBlockEntity;
import slimeknights.tconstruct.tables.menu.TinkerStationContainerMenu;
import slimeknights.tconstruct.tools.TinkerModifiers;
import slimeknights.tconstruct.tools.TinkerTools;
import slimeknights.tconstruct.tools.data.ModifierIds;
import slimeknights.tconstruct.tools.data.material.MaterialIds;

@GameTestHolder(TinkerFighter.MOD_ID)
@PrefixGameTestTemplate(false)
public final class OverforcedTests
{
    private static ToolStack tool(Item item, MaterialId head, int parts)
    {
        var material = MaterialVariant.of((MaterialVariantId) head);
        var iron = MaterialVariant.of((MaterialVariantId) MaterialIds.iron);
        var materials = switch (parts)
        {
            case 2 -> MaterialNBT.of(material, iron);
            case 3 -> MaterialNBT.of(material, iron, iron);
            default -> MaterialNBT.of(material, iron, iron, iron);
        };
        return ToolStack.createTool(item, ((IModifiable) item).getToolDefinition(), materials);
    }

    private static void checkCapacity(GameTestHelper helper, ToolStack tool, int expected)
    {
        int actual = OverslimeModule.getCapacity(tool);
        helper.assertTrue(actual == expected, tool.getItem() + " expected overslime capacity " + expected + ", got " + actual);
    }

    @GameTest(template = "empty")
    public static void overforcedCapacity(GameTestHelper helper)
    {
        // 余烬黏液自带覆层，黏钢另有基础加成和乘区。两者都不能放大固定部分。
        var dagger = tool(TinkerTools.dagger.get(), MaterialIds.cinderslime, 2);
        var sword = tool(TinkerTools.sword.get(), MaterialIds.iron, 3);
        var cleaver = tool(TinkerTools.cleaver.get(), MaterialIds.slimesteel, 4);
        for (int level = 0; level <= 5; level++)
        {
            if (level > 0)
            {
                for (var tool : new ToolStack[]{dagger, sword, cleaver}) tool.addModifier(ModifierIds.overforced, 1);
            }
            checkCapacity(helper, dagger, (int) ((50 + 75 * level) * 0.75f) + 100 * level);
            checkCapacity(helper, sword, (int) (75 * level * 1.1f) + 100 * level);
            checkCapacity(helper, cleaver, (int) ((75 + 75 * level) * 1.5f * 3.5f) + 100 * level);
        }
        var stats = cleaver.getStats();
        cleaver.rebuildStats();
        helper.assertTrue(stats.equals(cleaver.getStats()), "rebuilding a tool must not stack capacity");
        cleaver.removeModifier(ModifierIds.overforced, 5);
        checkCapacity(helper, cleaver, 393);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void overforcedProgress(GameTestHelper helper)
    {
        var pos = new BlockPos(1, 1, 1);
        helper.setBlock(pos, TinkerTables.tinkerStation.get());
        var station = (TinkerStationBlockEntity) helper.getBlockEntity(pos);
        var player = helper.makeMockPlayer();
        player.containerMenu = new TinkerStationContainerMenu(1, player.getInventory(), station);
        var dagger = tool(TinkerTools.dagger.get(), MaterialIds.cinderslime, 2);
        float durability = dagger.getStats().get(ToolStats.DURABILITY);
        var slime = OverslimeModule.INSTANCE;
        slime.setAmountRaw(dagger.getPersistentData(), 10);
        for (int plates = 1; plates <= 4; plates++)
        {
            station.setItem(0, dagger.createStack());
            station.setItem(1, new ItemStack(TinkerModifiers.slimesteelReinforcement.get()));
            var result = station.calcResult(player);
            helper.assertTrue(!result.isEmpty(), "missing reinforcement recipe at " + plates);
            station.onCraft(player, result, 1);
            dagger = ToolStack.from(result);
            checkCapacity(helper, dagger, (int) ((50 + 75 * plates / 4f) * 0.75f) + 25 * plates);
            helper.assertTrue(slime.getAmount(dagger) == 10 && dagger.getStats().get(ToolStats.DURABILITY) == durability,
                    "capacity upgrade changed stored overslime or durability");
        }
        helper.succeed();
    }
}
