package com.diacletia.tinkerfighter.gametest;

import com.diacletia.tinkerfighter.TinkerFighter;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import slimeknights.tconstruct.library.materials.definition.MaterialVariant;
import slimeknights.tconstruct.library.materials.definition.MaterialVariantId;
import slimeknights.tconstruct.library.tools.SlotType;
import slimeknights.tconstruct.library.tools.nbt.MaterialNBT;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;
import slimeknights.tconstruct.library.tools.stat.ToolStats;
import slimeknights.tconstruct.tables.TinkerTables;
import slimeknights.tconstruct.tables.block.entity.table.TinkerStationBlockEntity;
import slimeknights.tconstruct.tables.menu.TinkerStationContainerMenu;
import slimeknights.tconstruct.tools.TinkerTools;
import slimeknights.tconstruct.tools.data.ModifierIds;
import slimeknights.tconstruct.tools.data.material.MaterialIds;

@GameTestHolder(TinkerFighter.MOD_ID)
@PrefixGameTestTemplate(false)
public final class SwiftstrikeTests
{
    private static ToolStack sword()
    {
        var iron = MaterialVariant.of((MaterialVariantId) MaterialIds.iron);
        var item = TinkerTools.sword.get();
        return ToolStack.createTool(item, item.getToolDefinition(), MaterialNBT.of(iron, iron, iron));
    }

    private static ToolStack apply(GameTestHelper helper, TinkerStationBlockEntity station, Player player,
                                   ToolStack tool, ItemStack input, float level, float baseSpeed, int slots)
    {
        station.setItem(0, tool.createStack());
        station.setItem(1, input);
        var result = station.calcResult(player);
        helper.assertTrue(!result.isEmpty(), "no swiftstrike recipe at level " + level);
        station.onCraft(player, result, 1);
        var upgraded = ToolStack.from(result);
        helper.assertTrue(station.getItem(1).isEmpty(), "wrong amethyst cost at level " + level);
        helper.assertTrue(Math.abs(upgraded.getModifier(ModifierIds.swiftstrike).getEffectiveLevel() - level) < 0.0001f,
                "incorrect swiftstrike progress at level " + level);
        helper.assertTrue(Math.abs(upgraded.getStats().get(ToolStats.ATTACK_SPEED) - baseSpeed * (1 + 0.08f * level)) < 0.0001f,
                "wrong attack speed at level " + level);
        helper.assertTrue(upgraded.getFreeSlots(SlotType.UPGRADE) == slots, "wrong upgrade slot cost at level " + level);
        return upgraded;
    }

    @GameTest(template = "empty")
    public static void swiftstrikeAmethyst(GameTestHelper helper)
    {
        var pos = new BlockPos(1, 1, 1);
        helper.setBlock(pos, TinkerTables.tinkerStation.get());
        var station = (TinkerStationBlockEntity) helper.getBlockEntity(pos);
        var player = helper.makeMockPlayer();
        player.containerMenu = new TinkerStationContainerMenu(1, player.getInventory(), station);

        var tool = sword();
        var base = tool.getStats().get(ToolStats.ATTACK_SPEED);
        // 预留第六个槽，确认超限是等级限制而非缺少升级槽。
        tool.getPersistentData().addSlots(SlotType.UPGRADE, 6 - tool.getFreeSlots(SlotType.UPGRADE));
        tool = apply(helper, station, player, tool, new ItemStack(Items.AMETHYST_SHARD, 15), 15f / 16, base, 5);
        tool = apply(helper, station, player, tool, new ItemStack(Items.AMETHYST_BLOCK), 1, base, 5);
        helper.assertTrue(player.getInventory().countItem(Items.AMETHYST_SHARD) == 3, "block must return three shards");
        tool = apply(helper, station, player, tool, new ItemStack(Items.AMETHYST_BLOCK, 4), 2, base, 4);
        for (int level = 3; level <= 5; level++)
            tool = apply(helper, station, player, tool, new ItemStack(Items.AMETHYST_SHARD, 16), level, base, 6 - level);
        station.setItem(0, tool.createStack());
        for (var input : new ItemStack[]{new ItemStack(Items.AMETHYST_SHARD, 16), new ItemStack(Items.AMETHYST_BLOCK, 4)})
        {
            station.setItem(1, input);
            helper.assertTrue(station.calcResult(player).isEmpty(), "swiftstrike VI must be rejected");
        }

        // 旧版半级进度切换到新配方，补交半级材料时不额外消耗升级槽。
        var legacy = sword();
        legacy.addModifierAmount(ModifierIds.swiftstrike, 36, 72);
        legacy.getPersistentData().addSlots(SlotType.UPGRADE, -1);
        apply(helper, station, player, legacy, new ItemStack(Items.AMETHYST_SHARD, 8), 1, base, legacy.getFreeSlots(SlotType.UPGRADE));
        helper.succeed();
    }
}
