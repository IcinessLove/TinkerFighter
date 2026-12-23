package com.diacletia.tinkerfighter.gametest;

import com.diacletia.tinkerfighter.TinkerFighter;
import com.diacletia.tinkerfighter.library.Inscription;
import com.diacletia.tinkerfighter.registry.TFItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.registries.ForgeRegistries;
import slimeknights.tconstruct.smeltery.TinkerSmeltery;
import slimeknights.tconstruct.smeltery.block.entity.CastingBlockEntity;

@GameTestHolder(TinkerFighter.MOD_ID)
@PrefixGameTestTemplate(false)
public final class InscribedMoldTests
{
    @GameTest(template = "empty")
    public static void inscribedSandPickup(GameTestHelper helper)
    {
        checkTable(helper, new BlockPos(0, 1, 0), TinkerSmeltery.searedTable.get(), false);
        checkTable(helper, new BlockPos(2, 1, 0), TinkerSmeltery.scorchedTable.get(), false);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void inscribedRedSandPickup(GameTestHelper helper)
    {
        checkTable(helper, new BlockPos(0, 1, 0), TinkerSmeltery.searedTable.get(), true);
        checkTable(helper, new BlockPos(2, 1, 0), TinkerSmeltery.scorchedTable.get(), true);
        helper.succeed();
    }

    /** 只发给玩家一个空白铸模。全程只切换快捷栏、右键方块，依次重压五类铭文。 */
    private static void checkTable(GameTestHelper helper, BlockPos pos, Block block, boolean red)
    {
        helper.setBlock(pos, block);
        var table = (CastingBlockEntity)helper.getBlockEntity(pos);
        var player = helper.makeMockPlayer();
        var center = Vec3.atCenterOf(helper.absolutePos(pos));
        player.setPos(center.x, center.y + 1, center.z);
        var inventory = player.getInventory();
        Item blank = red ? TinkerSmeltery.blankRedSandCast.get() : TinkerSmeltery.blankSandCast.get();
        var molds = red ? TFItems.INSCRIBED_RED_SAND_CASTS : TFItems.INSCRIBED_SAND_CASTS;
        inventory.setItem(0, new ItemStack(blank));
        for (var type : Inscription.values())
        {
            var sherd = ForgeRegistries.ITEMS.getValue(type.sherdItems().get(0));
            inventory.setItem(type.ordinal() + 1, new ItemStack(sherd));
        }

        for (var type : Inscription.values())
        {
            String step = block + " / " + blank + " / " + type;
            int slot = type.ordinal() + 1;
            var sherd = inventory.getItem(slot).copy();
            helper.assertTrue(!sherd.isEmpty() && sherd.is(type.sherdTag()), "missing sherd for " + step);
            inventory.selected = 0;
            click(helper, pos, player);
            helper.assertTrue(player.getMainHandItem().isEmpty() && ItemStack.matches(table.getItem(0), new ItemStack(blank)),
                    "blank mold was not deposited: " + step);

            inventory.selected = slot;
            click(helper, pos, player);
            var mold = new ItemStack(molds.get(type).get());
            helper.assertTrue(player.getMainHandItem().isEmpty() && ItemStack.matches(table.getItem(0), mold)
                    && ItemStack.matches(table.getItem(1), sherd), "expected mold and reusable sherd: " + step);

            // 第一次空手点击先拿走陶片。切回放入铸模时腾出的空槽，再空手点击才会还原空白铸模。
            click(helper, pos, player);
            helper.assertTrue(ItemStack.matches(player.getMainHandItem(), sherd) && table.getItem(1).isEmpty()
                    && ItemStack.matches(table.getItem(0), mold), "sherd was not returned intact: " + step);
            inventory.selected = 0;
            helper.assertTrue(player.getMainHandItem().isEmpty(), "expected empty hand before pickup: " + step);
            click(helper, pos, player);
            helper.assertTrue(ItemStack.matches(player.getMainHandItem(), new ItemStack(blank)) && table.getItem(0).isEmpty() && table.getItem(1).isEmpty(),
                    "pickup must recover the original sand color exactly once: " + step + " hand " + player.getMainHandItem()
                            + " slots " + table.getItem(0) + " / " + table.getItem(1) + " tags " + mold.getTags().toList());
            int count = 0;
            for (int i = 0; i < inventory.getContainerSize(); i++) count += inventory.getItem(i).getCount();
            helper.assertTrue(count == 1 + Inscription.values().length && helper.getLevel().getEntitiesOfClass(
                    ItemEntity.class, new AABB(helper.absolutePos(pos)).inflate(1)).isEmpty(), "duplicated or lost items: " + step);
        }

        // 收回来的砂模还能重新压成匠魂自带的锭铸模。
        click(helper, pos, player);
        inventory.setItem(0, new ItemStack(net.minecraft.world.item.Items.IRON_INGOT));
        click(helper, pos, player);
        var ingotCast = ForgeRegistries.ITEMS.getValue(new net.minecraft.resources.ResourceLocation("tconstruct",
                red ? "ingot_red_sand_cast" : "ingot_sand_cast"));
        helper.assertTrue(table.getItem(0).is(ingotCast) && table.getItem(1).is(net.minecraft.world.item.Items.IRON_INGOT),
                "recovered sand did not accept iron ingot on " + block);
    }

    private static void click(GameTestHelper helper, BlockPos pos, Player player)
    {
        var absolute = helper.absolutePos(pos);
        var hit = new BlockHitResult(Vec3.atCenterOf(absolute), Direction.UP, absolute, false);
        var result = helper.getBlockState(pos).use(helper.getLevel(), player, InteractionHand.MAIN_HAND, hit);
        helper.assertTrue(result.consumesAction(), "casting table ignored right click at " + absolute);
    }
}
