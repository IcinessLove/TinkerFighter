package com.diacletia.tinkerfighter.gametest;

import com.diacletia.tinkerfighter.TinkerFighter;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import slimeknights.tconstruct.fluids.TinkerFluids;
import slimeknights.tconstruct.library.materials.definition.MaterialVariant;
import slimeknights.tconstruct.library.materials.definition.MaterialVariantId;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.modifiers.modules.capacity.OverslimeModule;
import slimeknights.tconstruct.library.recipe.alloying.AlloyRecipe;
import slimeknights.tconstruct.library.tools.capability.fluid.ToolTankHelper;
import slimeknights.tconstruct.library.tools.nbt.MaterialNBT;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;
import slimeknights.tconstruct.tools.TinkerTools;
import slimeknights.tconstruct.tools.data.ModifierIds;
import slimeknights.tconstruct.tools.data.material.MaterialIds;
import slimeknights.tconstruct.tools.modules.OvergrowthModule;

import java.util.Map;

@GameTestHolder(TinkerFighter.MOD_ID)
@PrefixGameTestTemplate(false)
public final class OverburnTests
{
    private static final int BASE = 5;
    private static final OverslimeModule SLIME = OverslimeModule.INSTANCE;
    private static final ModifierId OVERWORKED = new ModifierId("tconstruct", "overworked");

    private static ToolStack sword(int level)
    {
        var cinder = MaterialVariant.of((MaterialVariantId) MaterialIds.cinderslime);
        var iron = MaterialVariant.of((MaterialVariantId) MaterialIds.iron);
        var item = TinkerTools.sword.get();
        var tool = ToolStack.createTool(item, item.getToolDefinition(), MaterialNBT.of(cinder, iron, iron));
        if (level > 1) tool.addModifier(ModifierIds.overburn, level - 1);
        SLIME.setAmountRaw(tool.getPersistentData(), 0);
        return tool;
    }

    @GameTest(template = "empty")
    public static void overgrowthRecovery(GameTestHelper helper)
    {
        var iron = MaterialVariant.of((MaterialVariantId) MaterialIds.iron);
        var wood = MaterialVariant.of((MaterialVariantId) MaterialIds.slimewood);
        var item = TinkerTools.sword.get();
        var tool = ToolStack.createTool(item, item.getToolDefinition(), MaterialNBT.of(iron, iron, wood));
        var entry = tool.getModifier(ModifierIds.overgrowth);
        var growth = (OvergrowthModule) entry.getHook(ModifierHooks.INVENTORY_TICK);
        helper.assertTrue(entry.getLevel() == 1 && growth.chance().compute(entry) == 0.125f
                && growth.chance().compute(2) == 0.25f && growth.chance().compute(4) == 0.5f,
                "expected 12.5% overgrowth per level on slimewood");

        // 测试中叠到 VIII 消除随机性，验证每秒只回复一次及黏液增效的加成。
        tool.addModifier(ModifierIds.overgrowth, 7);
        entry = tool.getModifier(ModifierIds.overgrowth);
        SLIME.setAmountRaw(tool.getPersistentData(), 0);
        var player = helper.makeMockPlayer();
        var stack = tool.createStack();
        for (int tick = 1; tick <= 20; tick++)
        {
            player.tickCount = tick;
            growth.onInventoryTick(tool, entry, helper.getLevel(), player, 3, false, false, stack);
            helper.assertTrue(SLIME.getAmount(tool) == tick / 20, "unexpected overgrowth at tick " + tick);
        }
        tool.addModifier(OVERWORKED, 1);
        player.tickCount = 40;
        growth.onInventoryTick(tool, tool.getModifier(ModifierIds.overgrowth), helper.getLevel(), player, 3, false, false, stack);
        helper.assertTrue(SLIME.getAmount(tool) == 3, "Overworked I must double overgrowth recovery");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void cinderslimeAlloyCost(GameTestHelper helper)
    {
        var id = new ResourceLocation("tconstruct", "smeltery/alloys/molten_cinderslime");
        var alloy = (AlloyRecipe) helper.getLevel().getRecipeManager().byKey(id).orElseThrow();
        var inputs = Map.of(TinkerFluids.ichor.get(), 50, TinkerFluids.moltenGold.get(), 90, TinkerFluids.scorchedStone.get(), 250);
        helper.assertTrue(alloy.getTemperature() == 1050 && alloy.getInputs().size() == inputs.size()
                && alloy.getOutput().isFluidStackIdentical(new FluidStack(TinkerFluids.moltenCinderslime.get(), 180)),
                "expected two cinderslime ingots at 1050 degrees");
        inputs.forEach((fluid, amount) -> helper.assertTrue(alloy.getInputs().stream()
                .anyMatch(i -> i.fluid().test(fluid) && i.fluid().getAmount(fluid) == amount),
                "incorrect alloy input " + fluid + " expected " + amount));
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void overburnBuiltInTank(GameTestHelper helper)
    {
        var player = helper.makeMockPlayer();
        var tool = sword(1);
        var tank = ToolTankHelper.TANK_HELPER;
        helper.assertTrue(tool.getModifierLevel(ModifierIds.tank) == 0 && tool.getModifierLevel(ModifierIds.bucketing) == 0,
                "test sword must have no tank or bucketing upgrade");
        helper.assertTrue(tank.getCapacity(tool) == 1000 && tank.getFluid(tool).isEmpty()
                && tank.getCapacity(sword(2)) == 1000, "expected a fixed 1000 mB overburn tank");

        // Exercise the inventory right-click with a real lava bucket, without setting fluid NBT.
        var menu = player.inventoryMenu;
        var slot = menu.getSlot(9);
        slot.set(tool.createStack());
        menu.setCarried(new ItemStack(Items.LAVA_BUCKET));
        menu.clicked(9, 1, ClickType.PICKUP, player);
        var stack = slot.getItem();
        var loaded = ToolStack.from(stack);
        var fuel = tank.getFluid(loaded);
        helper.assertTrue(menu.getCarried().is(Items.BUCKET) && fuel.getFluid() == Fluids.LAVA && fuel.getAmount() == 1000,
                "bucket did not fill overburn tank, cursor " + menu.getCarried() + " fuel " + fuel.getAmount());

        var entry = loaded.getModifier(ModifierIds.overburn);
        player.tickCount = 80;
        entry.getHook(ModifierHooks.INVENTORY_TICK).onInventoryTick(loaded, entry, helper.getLevel(), player, 9, false, false, stack);
        helper.assertTrue(SLIME.getAmount(loaded) == BASE && tank.getFluid(loaded).getAmount() == 950,
                "overburn did not consume fuel from its built-in tank");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void overburnIntervals(GameTestHelper helper)
    {
        var player = helper.makeMockPlayer();
        var tank = ToolTankHelper.TANK_HELPER;
        int[] intervals = {80, 60, 40, 20, 10, 5, 5};
        for (int level = 1; level <= intervals.length; level++)
        {
            int period = intervals[level - 1];
            var tool = sword(level);
            var entry = tool.getModifier(ModifierIds.overburn);
            var hook = entry.getHook(ModifierHooks.INVENTORY_TICK);
            tank.setFluid(tool, new FluidStack(Fluids.LAVA, 1000));
            ItemStack stack = tool.createStack();
            for (int tick = 1; tick <= 2 * period; tick++)
            {
                player.tickCount = tick;
                hook.onInventoryTick(tool, entry, helper.getLevel(), player, 3, false, false, stack);
                helper.assertTrue(SLIME.getAmount(tool) == tick / period * BASE, "wrong recovery at level " + level + " tick " + tick);
            }
            helper.assertTrue(tank.getFluid(tool).getAmount() == 950, "expected one fuel batch");
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void overburnLimits(GameTestHelper helper)
    {
        var player = helper.makeMockPlayer();
        var tool = sword(1);
        tool.addModifier(OVERWORKED, 1);
        var entry = tool.getModifier(ModifierIds.overburn);
        var hook = entry.getHook(ModifierHooks.INVENTORY_TICK);
        var tank = ToolTankHelper.TANK_HELPER;
        var stack = tool.createStack();
        var level = helper.getLevel();
        player.tickCount = 80;
        hook.onInventoryTick(tool, entry, level, player, 3, false, false, stack);
        helper.assertTrue(SLIME.getAmount(tool) == 0, "empty tank restored overslime");
        int cap = OverslimeModule.getCapacity(tool);
        tank.setFluid(tool, new FluidStack(Fluids.LAVA, 1000));
        SLIME.setAmountRaw(tool.getPersistentData(), cap);
        player.tickCount = 160;
        hook.onInventoryTick(tool, entry, level, player, 3, false, false, stack);
        helper.assertTrue(tank.getFluid(tool).getAmount() == 1000, "full overslime consumed fuel");
        SLIME.setAmountRaw(tool.getPersistentData(), 0);
        player.tickCount = 240;
        hook.onInventoryTick(tool, entry, level, player, 3, false, false, stack);
        helper.assertTrue(SLIME.getAmount(tool) == 2 * BASE, "Overworked I must double recovery");
        SLIME.setAmountRaw(tool.getPersistentData(), cap - 1);
        player.tickCount = 320;
        hook.onInventoryTick(tool, entry, level, player, 3, false, false, stack);
        helper.assertTrue(SLIME.getAmount(tool) == cap, "overslime above capacity");
        helper.succeed();
    }
}
