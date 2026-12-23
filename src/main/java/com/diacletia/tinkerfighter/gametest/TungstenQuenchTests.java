package com.diacletia.tinkerfighter.gametest;

import com.diacletia.tinkerfighter.TinkerFighter;
import com.diacletia.tinkerfighter.content.item.HotItem;
import com.diacletia.tinkerfighter.content.item.PrecursorPartItem;
import com.diacletia.tinkerfighter.library.TFMaterialIds;
import com.diacletia.tinkerfighter.registry.TFFluids;
import com.diacletia.tinkerfighter.registry.TFItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.FurnaceBlockEntity;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import slimeknights.tconstruct.library.recipe.TinkerRecipeTypes;
import slimeknights.tconstruct.library.recipe.casting.ICastingContainer;
import slimeknights.tconstruct.smeltery.TinkerSmeltery;
import slimeknights.tconstruct.tools.TinkerToolParts;

@GameTestHolder(TinkerFighter.MOD_ID)
@PrefixGameTestTemplate(false)
public final class TungstenQuenchTests
{
    @GameTest(template = "empty", timeoutTicks = 440)
    public static void tungstenIngotQuench(GameTestHelper helper)
    {
        var precursor = cast(helper, new ItemStack(TinkerSmeltery.ingotCast.get()));
        helper.assertTrue(precursor.is(TFItems.TUNGSTEN_STEEL_PRECURSOR_INGOT.get()), "expected a tungsten ingot precursor");
        checkHeating(helper, precursor, new ItemStack(TFItems.TUNGSTEN_STEEL.getIngot()), false);
    }

    @GameTest(template = "empty", timeoutTicks = 440)
    public static void tungstenPartQuench(GameTestHelper helper)
    {
        var precursor = cast(helper, new ItemStack(TinkerSmeltery.pickHeadCast.get()));
        var result = TinkerToolParts.pickHead.get().withMaterial(TFMaterialIds.TUNGSTEN_STEEL);
        helper.assertTrue(precursor.is(TFItems.PRECURSOR_PART.get()) && ItemStack.matches(PrecursorPartItem.getResult(precursor), result),
                "pick head must be wrapped as a tungsten precursor before quenching");
        checkHeating(helper, precursor, result, true);
    }

    @GameTest(template = "empty")
    public static void otherSteelHeatWindow(GameTestHelper helper)
    {
        var level = helper.getLevel();
        var pos = new BlockPos(0, 1, 0);
        helper.setBlock(pos, Blocks.FURNACE);
        var furnace = (FurnaceBlockEntity)helper.getBlockEntity(pos);
        for (var source : java.util.List.of(new ItemStack(TFItems.UNHEATED_CLAY_COATED_STEEL_INGOT.get()),
                new ItemStack(TFItems.HIGH_SPEED_STEEL_PRECURSOR_INGOT.get()),
                TinkerToolParts.pickHead.get().withMaterial(slimeknights.tconstruct.tools.data.material.MaterialIds.pigIron)))
        {
            furnace.setItem(0, source.copy());
            var recipe = level.getRecipeManager().getRecipeFor(RecipeType.SMELTING, furnace, level).orElseThrow();
            var hot = recipe.assemble(furnace, level.registryAccess());
            long now = level.getGameTime();
            helper.assertTrue(hot.is(TFItems.HOT_ITEM.get()) && HotItem.getRemaining(hot, now) == 200
                    && HotItem.getRemaining(hot, now + 199) == 1 && HotItem.getRemaining(hot, now + 200) == 0
                    && ItemStack.matches(HotItem.cooledStack(hot), source), "non-tungsten heat window changed for " + source);
        }
        helper.succeed();
    }

    private static ItemStack cast(GameTestHelper helper, ItemStack cast)
    {
        var level = helper.getLevel();
        var table = new ICastingContainer()
        {
            @Override public Fluid getFluid() { return TFFluids.MOLTEN_TUNGSTEN_STEEL.get(); }
            @Override public ItemStack getStack() { return cast; }
        };
        var recipe = level.getRecipeManager().getRecipeFor(TinkerRecipeTypes.CASTING_TABLE.get(), table, level).orElseThrow();
        return recipe.assemble(table, level.registryAccess());
    }

    private static void checkHeating(GameTestHelper helper, ItemStack precursor, ItemStack finished, boolean snow)
    {
        var level = helper.getLevel();
        var recipes = level.getRecipeManager();
        var simulated = new SimpleContainer(precursor.copy());
        helper.assertTrue(recipes.getRecipeFor(RecipeType.BLASTING, simulated, level).isEmpty(), "blast furnace accepted precursor");
        for (var shortcut : recipes.getRecipesFor(RecipeType.SMELTING, simulated, level))
        {
            helper.assertTrue(shortcut.assemble(simulated, level.registryAccess()).isEmpty(), "instant smelting via " + shortcut.getId());
        }

        var pos = new BlockPos(0, 1, 0);
        helper.setBlock(pos, Blocks.FURNACE);
        var furnace = (FurnaceBlockEntity)helper.getBlockEntity(pos);
        furnace.setItem(0, precursor.copy());
        furnace.setItem(1, new ItemStack(Items.COAL));
        var matches = recipes.getRecipesFor(RecipeType.SMELTING, furnace, level);
        helper.assertTrue(matches.size() == 1 && matches.get(0).getCookingTime() == 1200,
                "only the 60-second heating recipe should match " + precursor);

        // 单独推进真实熔炉，不改变世界时间。出炉后使用正常游戏刻验证热度窗口。
        var absolute = helper.absolutePos(pos);
        for (int tick = 1; tick < 1200; tick++)
        {
            AbstractFurnaceBlockEntity.serverTick(level, absolute, level.getBlockState(absolute), furnace);
        }
        helper.assertTrue(furnace.getItem(2).isEmpty() && ItemStack.matches(furnace.getItem(0), precursor), "heated before tick 1200");
        AbstractFurnaceBlockEntity.serverTick(level, absolute, level.getBlockState(absolute), furnace);
        var hot = furnace.removeItemNoUpdate(2);
        helper.assertTrue(furnace.getItem(0).isEmpty() && hot.is(TFItems.HOT_ITEM.get()) && hot.getCount() == 1
                && ItemStack.matches(HotItem.getOriginal(hot), precursor) && ItemStack.matches(HotItem.getResult(hot), finished),
                "wrong heating result on tick 1200: " + hot);
        helper.assertTrue(HotItem.getRemaining(hot, level.getGameTime()) == 400, "expected 20 seconds of heat");

        var cauldron = new BlockPos(2, 1, 0);
        var block = snow ? Blocks.POWDER_SNOW_CAULDRON : Blocks.WATER_CAULDRON;
        helper.setBlock(cauldron, block.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3));
        var player = helper.makeMockPlayer();
        helper.runAfterDelay(399, () -> {
            helper.assertTrue(HotItem.getRemaining(hot, level.getGameTime()) == 1, "incorrect last hot tick");
            player.setItemInHand(InteractionHand.MAIN_HAND, hot.copy());
            useCauldron(helper, cauldron, player);
            helper.assertTrue(ItemStack.matches(player.getMainHandItem(), finished), "wrong quench result at tick 399");
            helper.assertBlockProperty(cauldron, LayeredCauldronBlock.LEVEL, 2);
        });
        helper.runAfterDelay(400, () -> {
            helper.assertTrue(HotItem.isCooled(hot, level), "heat should expire 400 ticks after leaving the furnace");
            player.setItemInHand(InteractionHand.MAIN_HAND, hot);
            useCauldron(helper, cauldron, player);
            helper.assertBlockProperty(cauldron, LayeredCauldronBlock.LEVEL, 2);
            hot.getItem().inventoryTick(hot, level, player, 0, true);
            helper.assertTrue(ItemStack.matches(player.getMainHandItem(), precursor), "cooling must restore the exact precursor");
            helper.succeed();
        });
    }

    private static void useCauldron(GameTestHelper helper, BlockPos pos, Player player)
    {
        var absolute = helper.absolutePos(pos);
        var hit = new BlockHitResult(Vec3.atCenterOf(absolute), Direction.UP, absolute, false);
        helper.getBlockState(pos).use(helper.getLevel(), player, InteractionHand.MAIN_HAND, hit);
    }
}
