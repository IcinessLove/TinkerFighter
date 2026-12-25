package com.diacletia.tinkerfighter.gametest;

import com.diacletia.tinkerfighter.TinkerFighter;
import com.diacletia.tinkerfighter.library.TFMaterialIds;
import com.diacletia.tinkerfighter.library.TFProtection;
import com.diacletia.tinkerfighter.registry.TFItems;
import com.diacletia.tinkerfighter.registry.TFModifiers;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.TransientCraftingContainer;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraftforge.common.ForgeHooks;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.registries.ForgeRegistries;
import slimeknights.tconstruct.library.materials.definition.MaterialId;
import slimeknights.tconstruct.library.materials.definition.MaterialVariant;
import slimeknights.tconstruct.library.materials.definition.MaterialVariantId;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.recipe.material.MaterialRecipeCache;
import slimeknights.tconstruct.library.tools.context.ToolAttackContext;
import slimeknights.tconstruct.library.tools.item.IModifiable;
import slimeknights.tconstruct.library.tools.nbt.MaterialNBT;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;
import slimeknights.tconstruct.tools.TinkerTools;
import slimeknights.tconstruct.tools.data.material.MaterialIds;

@GameTestHolder(TinkerFighter.MOD_ID)
@PrefixGameTestTemplate(false)
public final class EarlyMaterialTests
{
    private static MaterialVariant part(MaterialId id)
    {
        return MaterialVariant.of((MaterialVariantId) id);
    }

    private static ToolStack tool(Item item, MaterialVariant... materials)
    {
        return ToolStack.createTool(item, ((IModifiable) item).getToolDefinition(), MaterialNBT.of(materials));
    }

    private static Pig wearer(GameTestHelper helper)
    {
        var pig = helper.spawn(EntityType.PIG, new BlockPos(1, 1, 1));
        pig.setNoAi(true);
        pig.setNoGravity(true);
        return pig;
    }

    private static ItemStack craft(GameTestHelper helper, Item... items)
    {
        int width = items.length <= 4 ? 2 : 3;
        var grid = new TransientCraftingContainer(new AbstractContainerMenu(null, 0)
        {
            @Override public ItemStack quickMoveStack(Player player, int slot) { return ItemStack.EMPTY; }
            @Override public boolean stillValid(Player player) { return true; }
        }, width, width);
        for (int i = 0; i < items.length; i++) grid.setItem(i, new ItemStack(items[i]));
        var level = helper.getLevel();
        var recipe = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, grid, level);
        helper.assertTrue(recipe.isPresent(), "no crafting recipe for " + java.util.Arrays.toString(items));
        return recipe.orElseThrow().assemble(grid, level.registryAccess());
    }

    private static void checkMaterial(GameTestHelper helper, ItemStack result, Item item, int count, MaterialId material)
    {
        helper.assertTrue(result.is(item) && result.getCount() == count, "unexpected recipe output " + result);
        var recipe = MaterialRecipeCache.findRecipe(result);
        helper.assertTrue(recipe != null && recipe.getMaterial().getId().equals(material), "material recipe missing for " + material);
    }

    @GameTest(template = "empty")
    public static void earlyMaterialRecipes(GameTestHelper helper)
    {
        var hide = TFItems.ROTTEN_HIDE.get();
        checkMaterial(helper, craft(helper, Items.ROTTEN_FLESH, Items.ROTTEN_FLESH), hide, 1, TFMaterialIds.ROTTEN_HIDE);
        checkMaterial(helper, craft(helper, Items.PRISMARINE_CRYSTALS, Items.PRISMARINE_CRYSTALS,
                Items.COPPER_INGOT, Items.COPPER_INGOT), TFItems.PRISMARINE_COPPER_INGOT.get(), 2, TFMaterialIds.PRISMARINE_COPPER);
        checkMaterial(helper, craft(helper, Items.GLOWSTONE_DUST, Items.BIRCH_PLANKS), TFItems.GLOW_WOOD.get(), 1, TFMaterialIds.GLOW_WOOD);

        var boots = craft(helper, Items.STRING, Items.AIR, Items.STRING, hide, Items.IRON_INGOT, hide);
        helper.assertTrue(boots.is(TinkerTools.travelersGear.get(ArmorItem.Type.BOOTS))
                && ToolStack.from(boots).getModifierLevel(TFModifiers.STITCHING.getId()) == 1, "traveler boots lining " + boots);
        if (ModList.get().isLoaded("tinkers_things"))
        {
            var item = ForgeRegistries.ITEMS.getValue(new ResourceLocation("tinkers_things", "laminar_chestplate"));
            var leather = part(TFMaterialIds.ROTTEN_HIDE);
            var metal = part(MaterialIds.iron);
            var armor = tool(item, metal, metal, part(MaterialIds.wood), leather, leather);
            helper.assertTrue(armor.getModifierLevel(TFModifiers.STITCHING.getId()) == 1, "two hides must grant one level of stitching");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 285)
    public static void stitchingHealsOnceAfterLastDamage(GameTestHelper helper)
    {
        var pig = wearer(helper);
        pig.setHealth(5);
        for (var type : ArmorItem.Type.values())
        {
            var piece = tool(TinkerTools.travelersGear.get(type), part(MaterialIds.iron), part(TFMaterialIds.ROTTEN_HIDE));
            pig.setItemSlot(type.getSlot(), piece.createStack());
        }
        var sources = pig.damageSources();
        // 直接经过 Forge 的最终伤害结算，通过固定基准生命检测治疗。
        ForgeHooks.onLivingDamage(pig, sources.playerAttack(helper.makeMockPlayer()), 1);
        helper.runAfterDelay(20, () -> ForgeHooks.onLivingDamage(pig, sources.generic(), 1));
        helper.runAfterDelay(138, () -> helper.assertTrue(pig.getHealth() == 5, "later damage must postpone healing"));
        helper.runAfterDelay(142, () -> {
            helper.assertTrue(pig.getHealth() == 9, "four linings should heal four points, got " + pig.getHealth());
            // 猪没有近战攻击属性，用自施魔法检查自伤分支。
            ForgeHooks.onLivingDamage(pig, sources.indirectMagic(pig, pig), 1);
            ForgeHooks.onLivingDamage(pig, sources.generic(), 1);
        });
        helper.runAfterDelay(265, () -> {
            helper.assertTrue(pig.getHealth() == 9, "self and environmental damage must not rearm stitching");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 140)
    public static void stitchingAboveFourLevels(GameTestHelper helper)
    {
        var pig = wearer(helper);
        pig.setHealth(1);
        for (var type : ArmorItem.Type.values())
        {
            var piece = tool(TinkerTools.travelersGear.get(type), part(MaterialIds.iron), part(TFMaterialIds.ROTTEN_HIDE));
            piece.addModifier(TFModifiers.STITCHING.getId(), 1);
            pig.setItemSlot(type.getSlot(), piece.createStack());
        }
        ForgeHooks.onLivingDamage(pig, pig.damageSources().playerAttack(helper.makeMockPlayer()), 1);
        helper.runAfterDelay(122, () -> {
            helper.assertTrue(pig.getHealth() == 9, "eight levels should heal eight points, got " + pig.getHealth());
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 80)
    public static void prismarineCopperRefresh(GameTestHelper helper)
    {
        var pig = wearer(helper);
        var metal = part(TFMaterialIds.PRISMARINE_COPPER);
        var armor = tool(TinkerTools.plateArmor.get(ArmorItem.Type.CHESTPLATE), metal, metal);
        helper.assertTrue(armor.getModifierLevel(TFModifiers.WAVE_DAMPING.getId()) == 2, "plating and maille");
        pig.setItemSlot(EquipmentSlot.CHEST, armor.createStack());
        var attacker = helper.makeMockPlayer();
        var melee = pig.damageSources().playerAttack(attacker);
        var arrow = pig.damageSources().arrow(new Arrow(helper.getLevel(), attacker), attacker);
        helper.assertTrue(TFProtection.of(pig, arrow).total() == 2 && TFProtection.of(pig, melee).total() == 0,
                "eight percentage points of projectile protection only");
        double speed = pig.getAttributeValue(Attributes.MOVEMENT_SPEED);
        ForgeHooks.onLivingDamage(pig, melee, 1);
        ForgeHooks.onLivingDamage(pig, arrow, 0);
        helper.assertTrue(pig.getAttributeValue(Attributes.MOVEMENT_SPEED) == speed, "melee or blocked arrows must not boost speed");
        ForgeHooks.onLivingDamage(pig, arrow, 1);
        helper.assertTrue(Math.abs(pig.getAttributeValue(Attributes.MOVEMENT_SPEED) - speed * 1.06) < 0.00001, "speed on impact");
        helper.runAfterDelay(20, () -> ForgeHooks.onLivingDamage(pig, arrow, 1));
        helper.runAfterDelay(45, () -> helper.assertTrue(Math.abs(pig.getAttributeValue(Attributes.MOVEMENT_SPEED) - speed * 1.06) < 0.00001,
                "second hit should refresh the boost without stacking"));
        helper.runAfterDelay(62, () -> {
            helper.assertTrue(pig.getAttributeValue(Attributes.MOVEMENT_SPEED) == speed, "speed should expire after two seconds");
            helper.succeed();
        });
    }

    private static void strike(ToolStack tool, ToolAttackContext context, float damage)
    {
        var entry = tool.getModifier(TFModifiers.TRACING_LIGHT.getId());
        entry.getHook(ModifierHooks.MELEE_HIT).afterMeleeHit(tool, entry, context, damage);
    }

    @GameTest(template = "empty")
    public static void tracingLightHits(GameTestHelper helper)
    {
        var target = wearer(helper);
        var player = helper.makeMockPlayer();
        var glow = part(TFMaterialIds.GLOW_WOOD);
        var wood = part(MaterialIds.wood);
        var blade = tool(TinkerTools.sword.get(), part(MaterialIds.iron), glow, wood);
        var pick = tool(TinkerTools.pickaxe.get(), part(MaterialIds.iron), glow, glow);
        helper.assertTrue(blade.getModifierLevel(TFModifiers.TRACING_LIGHT.getId()) == 1
                && pick.getModifierLevel(TFModifiers.TRACING_LIGHT.getId()) == 2, "handle and binding traits");
        var full = ToolAttackContext.attacker(player).target(target).cooldown(1).build();
        strike(blade, ToolAttackContext.attacker(player).target(target).cooldown(0.5f).build(), 2);
        strike(blade, full, 0);
        helper.assertTrue(!target.hasEffect(MobEffects.GLOWING), "partial melee or blocked hit marked target");
        strike(blade, full, 2);
        helper.assertTrue(target.getEffect(MobEffects.GLOWING).getDuration() == 40, "level I should glow for two seconds");
        strike(pick, full, 2);
        helper.assertTrue(target.getEffect(MobEffects.GLOWING).getDuration() == 80, "level II should glow for four seconds");
        pick.addModifier(TFModifiers.TRACING_LIGHT.getId(), 1);
        strike(pick, full, 2);
        helper.assertTrue(target.getEffect(MobEffects.GLOWING).getDuration() == 80, "level III should still be capped at four seconds");
        target.removeEffect(MobEffects.GLOWING);
        strike(blade, ToolAttackContext.attacker(player).target(target).cooldown(0.3f)
                .projectile(new Arrow(helper.getLevel(), player)).build(), 2);
        helper.assertTrue(target.hasEffect(MobEffects.GLOWING), "thrown tools use the projectile rule");
        target.removeEffect(MobEffects.GLOWING);

        var bow = TinkerTools.longbow.get();
        var stack = tool(bow, wood, wood, glow, part(MaterialIds.string)).createStack();
        var level = helper.getLevel();
        player.setPos(target.getX(), target.getY(), target.getZ() - 2);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.ARROW, 5));
        bow.use(level, player, InteractionHand.MAIN_HAND);
        bow.releaseUsing(stack, level, player, stack.getUseDuration() - 40);
        var arrow = level.getEntitiesOfClass(Arrow.class, player.getBoundingBox().inflate(3), a -> a.getOwner() == player)
                .stream().findFirst().orElseThrow();
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        ForgeEventFactory.onProjectileImpact(arrow, new EntityHitResult(target));
        helper.assertTrue(target.hasEffect(MobEffects.GLOWING) && target.getEffect(MobEffects.GLOWING).getDuration() == 40,
                "longbow grip must mark even if the shooter changed hands");
        arrow.discard();
        helper.succeed();
    }
}
