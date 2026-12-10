package com.diacletia.tinkerfighter.gametest;

import com.diacletia.tinkerfighter.TinkerFighter;
import com.diacletia.tinkerfighter.content.item.HotItem;
import com.diacletia.tinkerfighter.content.item.PrecursorPartItem;
import com.diacletia.tinkerfighter.content.modifier.BracedModifier;
import com.diacletia.tinkerfighter.content.modifier.BrittleModifier;
import com.diacletia.tinkerfighter.content.modifier.SolderModifier;
import com.diacletia.tinkerfighter.content.modifier.VengeanceLedger;
import com.diacletia.tinkerfighter.content.modifier.VengeanceModifier;
import com.diacletia.tinkerfighter.content.recipe.HeatingRecipe;
import com.diacletia.tinkerfighter.content.recipe.PrecursorCastingRecipe;
import com.diacletia.tinkerfighter.library.InscriptionGlow;
import com.diacletia.tinkerfighter.library.MobilityAbility;
import com.diacletia.tinkerfighter.library.TFCooldowns;
import com.diacletia.tinkerfighter.library.TFMaterialIds;
import com.diacletia.tinkerfighter.registry.TFEffects;
import com.diacletia.tinkerfighter.registry.TFFluids;
import com.diacletia.tinkerfighter.registry.TFOres;
import com.diacletia.tinkerfighter.registry.TFItems;
import com.diacletia.tinkerfighter.registry.TFModifiers;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.material.Fluid;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import slimeknights.tconstruct.fluids.TinkerFluids;
import slimeknights.tconstruct.library.materials.IMaterialRegistry;
import slimeknights.tconstruct.library.materials.MaterialRegistry;
import slimeknights.tconstruct.library.materials.definition.IMaterial;
import slimeknights.tconstruct.library.materials.definition.MaterialId;
import slimeknights.tconstruct.library.materials.definition.MaterialVariant;
import slimeknights.tconstruct.library.materials.definition.MaterialVariantId;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.recipe.TinkerRecipeTypes;
import slimeknights.tconstruct.library.recipe.casting.ICastingContainer;
import slimeknights.tconstruct.library.recipe.casting.ICastingRecipe;
import slimeknights.tconstruct.library.tools.SlotType;
import slimeknights.tconstruct.library.tools.helper.ModifierUtil;
import slimeknights.tconstruct.library.tools.helper.ToolDamageUtil;
import slimeknights.tconstruct.library.tools.item.IModifiable;
import slimeknights.tconstruct.library.tools.nbt.MaterialNBT;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;
import slimeknights.tconstruct.library.tools.part.IMaterialItem;
import slimeknights.tconstruct.tools.TinkerToolParts;
import slimeknights.tconstruct.tools.TinkerTools;
import slimeknights.tconstruct.tools.data.material.MaterialIds;
import slimeknights.tconstruct.tools.stats.HeadMaterialStats;
import slimeknights.tconstruct.tools.stats.PlatingMaterialStats;

import javax.annotation.Nullable;
import java.util.List;
import java.util.Optional;

/**
 * 自动测试：开发客户端里 /test runall，或者 gradlew runGameTestServer。
 * 覆盖材料加载、淬火流程（加热 → 淬火 / 冷却）、前体浇铸、凋零之心、狮心、坚守与吸收护盾、至坚格挡、研槽 / 刻痕 / 破抗、粘稠灵魂 / 锁链 / 魂灵木 / 积竹箭杆、共振蓄力、刃口值、硬化。
 */
@GameTestHolder(TinkerFighter.MOD_ID)
@PrefixGameTestTemplate(false)
public final class TinkerFighterTests
{
    /** data/tinkerfighter/structures/empty.nbt */
    private static final String TEMPLATE = "empty";

    private TinkerFighterTests() {}

    private static void report(GameTestHelper helper, @Nullable String error)
    {
        if (error == null)
        {
            helper.succeed();
        }
        else
        {
            helper.fail(error);
        }
    }

    /* 材料 */

    @GameTest(template = TEMPLATE)
    public static void materialsLoaded(GameTestHelper helper)
    {
        IMaterialRegistry registry = MaterialRegistry.getInstance();
        for (MaterialId id : List.of(TFMaterialIds.LIQUID_WITHER, TFMaterialIds.WITHERED, TFMaterialIds.XENO_BRONZE, TFMaterialIds.CARBORUNDUM,
                TFMaterialIds.CLAY_COATED_STEEL, TFMaterialIds.HIGH_CARBON_STEEL, TFMaterialIds.HIGH_SPEED_STEEL, TFMaterialIds.JIZHU, TFMaterialIds.SONIC_STEEL,
                TFMaterialIds.VISCOUS_SOUL, TFMaterialIds.CHAIN, TFMaterialIds.SOULWOOD, TFMaterialIds.EARTH_GRASS_ROPE, TFMaterialIds.SKY_GRASS_ROPE,
                TFMaterialIds.ICHOR_GRASS_ROPE, TFMaterialIds.ENDER_GRASS_ROPE, TFMaterialIds.WHEAT))
        {
            if (registry.getMaterial(id) == IMaterial.UNKNOWN)
            {
                helper.fail("material not loaded: " + id);
                return;
            }
        }
        if (registry.getMaterialStats(TFMaterialIds.CARBORUNDUM, HeadMaterialStats.ID).map(s -> ((HeadMaterialStats) s).durability()).orElse(0) != 2000)
        {
            helper.fail("carborundum head durability should be 2000");
            return;
        }
        boolean hexWard = registry.getTraits(TFMaterialIds.XENO_BRONZE, PlatingMaterialStats.CHESTPLATE.getId()).stream()
                .anyMatch(entry -> entry.getId().equals(TFModifiers.HEX_WARD.getId()));
        report(helper, hexWard ? null : "xeno bronze plating should have hex ward");
    }

    /** 凋零骷髅头只能熔成液化凋零：匠魂原来的牛奶配方已被覆盖 */
    /** 改过设计稿的数值：高碳钢头 2.75 / 手柄 -5% 攻速，高速钢手柄 +5% 攻速，覆土钢头 2.5 */
    @GameTest(template = TEMPLATE)
    public static void tunedStats(GameTestHelper helper)
    {
        IMaterialRegistry registry = MaterialRegistry.getInstance();
        StringBuilder log = new StringBuilder();
        java.util.function.BiConsumer<MaterialId, Float> handleSpeed = (material, expected) -> {
            float actual = registry.<slimeknights.tconstruct.tools.stats.HandleMaterialStats>getMaterialStats(material, slimeknights.tconstruct.tools.stats.HandleMaterialStats.ID)
                    .map(slimeknights.tconstruct.tools.stats.HandleMaterialStats::meleeSpeed).orElse(Float.NaN);
            if (Math.abs(actual - expected) > 1e-4) log.append(material.getPath()).append(" handle speed ").append(actual).append(" (expected ").append(expected).append(") ");
        };
        java.util.function.BiConsumer<MaterialId, Float> headAttack = (material, expected) -> {
            float actual = registry.<HeadMaterialStats>getMaterialStats(material, HeadMaterialStats.ID).map(HeadMaterialStats::attack).orElse(Float.NaN);
            if (Math.abs(actual - expected) > 1e-4) log.append(material.getPath()).append(" head attack ").append(actual).append(" (expected ").append(expected).append(") ");
        };
        handleSpeed.accept(TFMaterialIds.HIGH_CARBON_STEEL, -0.05f);
        handleSpeed.accept(TFMaterialIds.HIGH_SPEED_STEEL, 0.05f);
        headAttack.accept(TFMaterialIds.HIGH_CARBON_STEEL, 2.75f);
        headAttack.accept(TFMaterialIds.CLAY_COATED_STEEL, 2.5f);
        report(helper, log.isEmpty() ? null : log.toString());
    }

    @GameTest(template = TEMPLATE)
    public static void witherSkullMelting(GameTestHelper helper)
    {
        ItemStack skull = new ItemStack(net.minecraft.world.item.Items.WITHER_SKELETON_SKULL);
        List<String> outputs = new java.util.ArrayList<>();
        for (var recipe : helper.getLevel().getRecipeManager().getAllRecipesFor(TinkerRecipeTypes.MELTING.get()))
        {
            if (recipe instanceof slimeknights.tconstruct.library.recipe.melting.MeltingRecipe melting && melting.getInput().test(skull))
            {
                outputs.add(net.minecraftforge.registries.ForgeRegistries.FLUIDS.getKey(melting.getOutput().getFluid()) + "@" + melting.getTemperature());
            }
        }
        boolean ok = outputs.size() == 1 && outputs.get(0).equals(com.diacletia.tinkerfighter.registry.TFFluids.LIQUID_WITHER.getId() + "@1300");
        report(helper, ok ? null : "wither skeleton skull melting recipes: " + outputs);
    }

    /* 松脂、金合欢胶、液化凋零、粘稠灵魂的黏液球：forge:slimeballs 和各自的 forge:slimeball/xxx；浇铸台不用铸模浇 250mB 得到 1 个；熔化 1 个得到 250mB，温度 = 液体温度 - 300 */

    @GameTest(template = TEMPLATE)
    public static void slimeballs(GameTestHelper helper)
    {
        Level level = helper.getLevel();
        StringBuilder log = new StringBuilder();
        for (var entry : List.of(
                java.util.Map.entry(TFItems.PINE_RESIN_BALL.get(), TFFluids.PINE_RESIN.get()),
                java.util.Map.entry(TFItems.ACACIA_GUM_BALL.get(), TFFluids.ACACIA_GUM.get()),
                java.util.Map.entry(TFItems.LIQUID_WITHER_BALL.get(), TFFluids.LIQUID_WITHER.get()),
                java.util.Map.entry(TFItems.VISCOUS_SOUL_BALL.get(), TFFluids.VISCOUS_SOUL.get())))
        {
            ItemStack ball = new ItemStack(entry.getKey());
            String name = net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(entry.getKey()).getPath();
            String type = name.substring(0, name.length() - "_ball".length());
            log.append(name).append(':').append(ball.is(net.minecraftforge.common.Tags.Items.SLIMEBALLS)).append(',')
                    .append(ball.is(net.minecraft.tags.ItemTags.create(new net.minecraft.resources.ResourceLocation("forge", "slimeball/" + type)))).append(',');
            ICastingContainer inv = container(ItemStack.EMPTY, entry.getValue());
            log.append(level.getRecipeManager().getRecipeFor(TinkerRecipeTypes.CASTING_TABLE.get(), inv, level)
                    .map(recipe -> (recipe.assemble(inv, level.registryAccess()).getItem() == entry.getKey()) + "/" + recipe.getFluidAmount(inv)).orElse("none"));
            for (var recipe : level.getRecipeManager().getAllRecipesFor(TinkerRecipeTypes.MELTING.get()))
            {
                if (recipe instanceof slimeknights.tconstruct.library.recipe.melting.MeltingRecipe melting && melting.getInput().test(ball))
                {
                    log.append(',').append(net.minecraftforge.registries.ForgeRegistries.FLUIDS.getKey(melting.getOutput().getFluid()).getPath())
                            .append(melting.getOutput().getAmount()).append('@').append(melting.getTemperature());
                }
            }
            log.append(' ');
        }
        String expected = "pine_resin_ball:true,true,true/250,pine_resin250@0 acacia_gum_ball:true,true,true/250,acacia_gum250@0 "
                + "liquid_wither_ball:true,true,true/250,liquid_wither250@1300 viscous_soul_ball:true,true,true/250,viscous_soul250@700 ";
        report(helper, log.toString().equals(expected) ? null : "got " + log);
    }

    /*
     * 熔融玫瑰金的流体效果改成每级 90mB（覆盖 tconstruct:molten_rose_gold）：按咕噜 1 级喝一口（强度 1），
     * 罐里够时扣 90mB、伤害吸收 II 加 8 点；只剩 45mB 时按比例扣 45mB（吸收仍是 8 点，只是时间减半）；熔融金不变，扣 10mB
     */

    @GameTest(template = TEMPLATE)
    public static void roseGoldFluidCost(GameTestHelper helper)
    {
        var manager = slimeknights.tconstruct.library.modifiers.fluid.FluidEffectManager.INSTANCE;
        StringBuilder log = new StringBuilder();
        java.util.function.BiConsumer<Fluid, Integer> drink = (fluid, amount) -> {
            net.minecraft.world.entity.player.Player player = helper.makeMockPlayer();
            var effects = manager.find(fluid);
            int consumed = effects.applyToEntity(new net.minecraftforge.fluids.FluidStack(fluid, amount), 1.0f,
                    slimeknights.tconstruct.library.modifiers.fluid.FluidEffectContext.builder(helper.getLevel()).user(player, player).target(player),
                    net.minecraftforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
            log.append(effects.getAmount(fluid)).append('/').append(consumed).append('/').append((int) player.getAbsorptionAmount()).append(' ');
        };
        drink.accept(TinkerFluids.moltenRoseGold.get(), 1000);
        drink.accept(TinkerFluids.moltenRoseGold.get(), 45);
        drink.accept(TinkerFluids.moltenGold.get(), 1000);
        report(helper, log.toString().equals("90/90/8 90/45/8 10/10/0 ") ? null : "got " + log);
    }

    /* 加热 */

    @GameTest(template = TEMPLATE)
    public static void heatingPigIronPart(GameTestHelper helper)
    {
        Level level = helper.getLevel();
        ItemStack pigIronHead = TinkerToolParts.pickHead.get().withMaterial(MaterialIds.pigIron);
        for (RecipeType<? extends AbstractCookingRecipe> type : List.of(RecipeType.SMELTING, RecipeType.BLASTING))
        {
            SimpleContainer furnace = new SimpleContainer(pigIronHead.copy(), ItemStack.EMPTY, ItemStack.EMPTY);
            Optional<? extends AbstractCookingRecipe> recipe = level.getRecipeManager().getRecipeFor(type, furnace, level);
            if (recipe.isEmpty() || !(recipe.get() instanceof HeatingRecipe.Heating))
            {
                helper.fail(type + " found no heating recipe for a pig iron pick head");
                return;
            }
            ItemStack hot = recipe.get().assemble(furnace, level.registryAccess());
            if (!hot.is(TFItems.HOT_ITEM.get()))
            {
                helper.fail("heating should produce a hot item, got " + hot);
                return;
            }
            String original = materialOf(HotItem.getOriginal(hot));
            String result = materialOf(HotItem.getResult(hot));
            if (!original.equals(MaterialIds.pigIron.toString()) || !result.equals(TFMaterialIds.HIGH_CARBON_STEEL.toString()))
            {
                helper.fail("hot pick head: expected pig_iron -> high_carbon_steel, got " + original + " -> " + result);
                return;
            }
        }
        // 已经是高碳钢的部件不能再加热
        SimpleContainer hcSteel = new SimpleContainer(TinkerToolParts.pickHead.get().withMaterial(TFMaterialIds.HIGH_CARBON_STEEL), ItemStack.EMPTY, ItemStack.EMPTY);
        boolean reheats = level.getRecipeManager().getRecipeFor(RecipeType.SMELTING, hcSteel, level)
                .filter(r -> r instanceof HeatingRecipe.Heating).isPresent();
        report(helper, reheats ? "high carbon steel part should not match a heating recipe" : null);
    }

    @GameTest(template = TEMPLATE)
    public static void heatingIngot(GameTestHelper helper)
    {
        Level level = helper.getLevel();
        Item pigIron = net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(new net.minecraft.resources.ResourceLocation("tconstruct", "pig_iron_ingot"));
        SimpleContainer furnace = new SimpleContainer(new ItemStack(pigIron), ItemStack.EMPTY, ItemStack.EMPTY);
        ItemStack hot = level.getRecipeManager().getRecipeFor(RecipeType.SMELTING, furnace, level)
                .map(r -> r.assemble(furnace, level.registryAccess())).orElse(ItemStack.EMPTY);
        report(helper, HotItem.getResult(hot).is(TFItems.HIGH_CARBON_STEEL.getIngot()) ? null : "pig iron ingot should heat into hot ingot -> high carbon steel, got " + hot);
    }

    /* 前体浇铸 */

    @GameTest(template = TEMPLATE)
    public static void precursorCasting(GameTestHelper helper)
    {
        Level level = helper.getLevel();
        ItemStack ironHead = TinkerToolParts.pickHead.get().withMaterial(MaterialIds.iron);
        ICastingContainer inv = container(ironHead, TinkerFluids.moltenClay.get());
        Optional<ICastingRecipe> recipe = level.getRecipeManager().getRecipeFor(TinkerRecipeTypes.CASTING_TABLE.get(), inv, level);
        if (recipe.isEmpty() || !(recipe.get() instanceof PrecursorCastingRecipe))
        {
            helper.fail("molten clay on an iron pick head resolved to " + recipe.map(r -> r.getId().toString()).orElse("nothing"));
            return;
        }
        if (recipe.get().getFluidAmount(inv) != 500)
        {
            helper.fail("pick head (cost 2) should take 500mB clay, got " + recipe.get().getFluidAmount(inv));
            return;
        }
        ItemStack precursor = recipe.get().assemble(inv, level.registryAccess());
        if (!precursor.is(TFItems.PRECURSOR_PART.get()) || !materialOf(PrecursorPartItem.getResult(precursor)).equals(TFMaterialIds.CLAY_COATED_STEEL.toString()))
        {
            helper.fail("expected a clay-coated steel precursor, got " + precursor);
            return;
        }
        // 前体部件放进熔炉 → 热的前体 → 淬火得到覆土钢部件
        SimpleContainer furnace = new SimpleContainer(precursor, ItemStack.EMPTY, ItemStack.EMPTY);
        ItemStack hot = level.getRecipeManager().getRecipeFor(RecipeType.SMELTING, furnace, level)
                .map(r -> r.assemble(furnace, level.registryAccess())).orElse(ItemStack.EMPTY);
        if (!HotItem.getOriginal(hot).is(TFItems.PRECURSOR_PART.get()) || !materialOf(HotItem.getResult(hot)).equals(TFMaterialIds.CLAY_COATED_STEEL.toString()))
        {
            helper.fail("heating a precursor should give hot precursor -> clay coated steel part, got " + hot);
            return;
        }
        // 高速钢前体：灵浆浇钢部件 / 钢锭；高碳钢不再是原料
        ICastingContainer steelHead = container(TinkerToolParts.pickHead.get().withMaterial(MaterialIds.steel), TinkerFluids.ichor.get());
        ItemStack hssPrecursor = level.getRecipeManager().getRecipeFor(TinkerRecipeTypes.CASTING_TABLE.get(), steelHead, level)
                .filter(r -> r instanceof PrecursorCastingRecipe).map(r -> r.assemble(steelHead, level.registryAccess())).orElse(ItemStack.EMPTY);
        boolean partOk = hssPrecursor.is(TFItems.PRECURSOR_PART.get()) && materialOf(PrecursorPartItem.getResult(hssPrecursor)).equals(TFMaterialIds.HIGH_SPEED_STEEL.toString());
        ICastingContainer hcHead = container(TinkerToolParts.pickHead.get().withMaterial(TFMaterialIds.HIGH_CARBON_STEEL), TinkerFluids.ichor.get());
        boolean hcRejected = level.getRecipeManager().getRecipeFor(TinkerRecipeTypes.CASTING_TABLE.get(), hcHead, level).isEmpty();
        ICastingContainer steelIngot = container(new ItemStack(slimeknights.tconstruct.shared.TinkerMaterials.steel.getIngot()), TinkerFluids.ichor.get());
        ItemStack ingotResult = level.getRecipeManager().getRecipeFor(TinkerRecipeTypes.CASTING_TABLE.get(), steelIngot, level)
                .map(r -> r.assemble(steelIngot, level.registryAccess())).orElse(ItemStack.EMPTY);
        boolean ingotOk = ingotResult.is(TFItems.HIGH_SPEED_STEEL_PRECURSOR_INGOT.get());
        report(helper, partOk && hcRejected && ingotOk ? null : "ichor on steel pick head -> " + hssPrecursor + ", on high carbon steel head rejected " + hcRejected + ", on steel ingot -> " + ingotResult);
    }

    /** 积竹柲块：乳漆浇竹板，浇铸盆冷却 60 秒 */
    @GameTest(template = TEMPLATE)
    public static void jizhuCooling(GameTestHelper helper)
    {
        Level level = helper.getLevel();
        ICastingContainer inv = container(new ItemStack(net.minecraft.world.item.Items.BAMBOO_PLANKS), com.diacletia.tinkerfighter.registry.TFFluids.MILK_LACQUER.get());
        Optional<ICastingRecipe> recipe = level.getRecipeManager().getRecipeFor(TinkerRecipeTypes.CASTING_BASIN.get(), inv, level);
        if (recipe.isEmpty() || !recipe.get().assemble(inv, level.registryAccess()).is(TFItems.JIZHU_BLOCK.asItem()))
        {
            helper.fail("milk lacquer on bamboo planks should make a jizhu block");
            return;
        }
        int ticks = recipe.get().getCoolingTime(inv);
        report(helper, ticks == 60 * 20 ? null : "jizhu cooling should be 1200 ticks, got " + ticks);
    }

    /* 淬火与冷却（在世界里） */

    @GameTest(template = TEMPLATE, timeoutTicks = 60)
    public static void quenchInCauldron(GameTestHelper helper)
    {
        BlockPos cauldron = new BlockPos(0, 1, 0);
        helper.setBlock(cauldron, Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3));
        ItemStack result = TinkerToolParts.pickHead.get().withMaterial(TFMaterialIds.HIGH_CARBON_STEEL);
        ItemStack hot = HotItem.create(TinkerToolParts.pickHead.get().withMaterial(MaterialIds.pigIron), result, helper.getLevel().getGameTime() + HotItem.HOT_TICKS);
        BlockPos absolute = helper.absolutePos(cauldron);
        ItemEntity entity = new ItemEntity(helper.getLevel(), absolute.getX() + 0.5, absolute.getY() + 0.5, absolute.getZ() + 0.5, hot);
        entity.setDeltaMovement(0, 0, 0);
        helper.getLevel().addFreshEntity(entity);
        helper.succeedWhen(() -> {
            helper.assertTrue(materialOf(entity.getItem()).equals(TFMaterialIds.HIGH_CARBON_STEEL.toString()), "item was not quenched: " + entity.getItem());
            helper.assertBlockProperty(cauldron, LayeredCauldronBlock.LEVEL, 2);
        });
    }

    @GameTest(template = TEMPLATE, timeoutTicks = 40)
    public static void coolsBack(GameTestHelper helper)
    {
        ItemStack original = TinkerToolParts.pickHead.get().withMaterial(MaterialIds.pigIron);
        ItemStack hot = HotItem.create(original, TinkerToolParts.pickHead.get().withMaterial(TFMaterialIds.HIGH_CARBON_STEEL), helper.getLevel().getGameTime() - 1);
        BlockPos absolute = helper.absolutePos(new BlockPos(0, 1, 0));
        ItemEntity entity = new ItemEntity(helper.getLevel(), absolute.getX() + 0.5, absolute.getY() + 0.5, absolute.getZ() + 0.5, hot);
        helper.getLevel().addFreshEntity(entity);
        helper.succeedWhen(() -> helper.assertTrue(materialOf(entity.getItem()).equals(MaterialIds.pigIron.toString()), "hot item did not cool back: " + entity.getItem()));
    }

    /* 凋零之心 */

    @GameTest(template = TEMPLATE)
    public static void witherHeart(GameTestHelper helper)
    {
        Pig pig = helper.spawn(EntityType.PIG, new BlockPos(0, 1, 0));
        Item chestplate = TinkerTools.slimesuit.get(ArmorItem.Type.CHESTPLATE);
        ToolStack armor = ToolStack.createTool(chestplate, ((IModifiable) chestplate).getToolDefinition(), MaterialNBT.of(MaterialVariant.of((MaterialVariantId) TFMaterialIds.JADEITE), MaterialVariant.of((MaterialVariantId) TFMaterialIds.LIQUID_WITHER)));
        if (armor.getModifierLevel(TFModifiers.WITHER_HEART.getId()) <= 0)
        {
            helper.fail("liquid wither slime chestplate has no wither heart trait");
            return;
        }
        pig.setItemSlot(EquipmentSlot.CHEST, armor.createStack());
        pig.hurt(helper.getLevel().damageSources().generic(), 1000);
        if (!pig.isAlive() || !pig.hasEffect(TFEffects.WITHER_HEART_COOLDOWN.get()))
        {
            helper.fail("wither heart should negate the first lethal hit");
            return;
        }
        // 冷却 160 / 全身等级和 秒
        int level = com.diacletia.tinkerfighter.library.TFUtil.totalArmorLevel(pig, TFModifiers.WITHER_HEART.getId());
        int cooldown = pig.getEffect(TFEffects.WITHER_HEART_COOLDOWN.get()).getDuration();
        if (cooldown != Math.round(160 * 20f / level))
        {
            helper.fail("wither heart cooldown at level " + level + " is " + cooldown + " ticks, expected " + Math.round(160 * 20f / level));
            return;
        }
        pig.invulnerableTime = 0;
        pig.hurt(helper.getLevel().damageSources().generic(), 1000);
        report(helper, pig.isAlive() ? "wither heart should be on cooldown for the second hit" : null);
    }

    /* 至坚（护甲）：护甲与魔咒之前格挡，格挡后不低于 1，不超过 1 的伤害不格挡 */

    @GameTest(template = TEMPLATE)
    public static void adamantBlock(GameTestHelper helper)
    {
        Pig pig = helper.spawn(EntityType.PIG, new BlockPos(0, 1, 0));
        Pig attacker = helper.spawn(EntityType.PIG, new BlockPos(1, 1, 0));
        Item chestplate = TinkerTools.plateArmor.get(ArmorItem.Type.CHESTPLATE);
        ToolStack armor = ToolStack.createTool(chestplate, ((IModifiable) chestplate).getToolDefinition(),
                MaterialNBT.of(MaterialVariant.of((MaterialVariantId) TFMaterialIds.CARBORUNDUM), MaterialVariant.of((MaterialVariantId) MaterialIds.iron)));
        int level = armor.getModifierLevel(TFModifiers.ADAMANT.getId());
        if (level <= 0)
        {
            helper.fail("carborundum chestplate has no adamant trait");
            return;
        }
        pig.setItemSlot(EquipmentSlot.CHEST, armor.createStack());
        var sources = helper.getLevel().damageSources();
        float big = hurtAmount(pig, sources.mobAttack(attacker), 5);
        float small = hurtAmount(pig, sources.mobAttack(attacker), 1 + 0.25f * level);
        float tiny = hurtAmount(pig, sources.mobAttack(attacker), 0.8f);
        float sourceless = hurtAmount(pig, sources.generic(), 5);
        boolean ok = Math.abs(big - (5 - 0.5f * level)) < 1e-4 && Math.abs(small - 1) < 1e-4 && Math.abs(tiny - 0.8f) < 1e-4 && sourceless == 5;
        report(helper, ok ? null : "adamant level " + level + ": 5 -> " + big + ", " + (1 + 0.25f * level) + " -> " + small + ", 0.8 -> " + tiny + ", no source 5 -> " + sourceless);
    }

    /** 只跑至坚的格挡监听，看护甲减伤之前的伤害被改成多少 */
    private static float hurtAmount(Pig pig, net.minecraft.world.damagesource.DamageSource source, float amount)
    {
        var event = new net.minecraftforge.event.entity.living.LivingHurtEvent(pig, source, amount);
        com.diacletia.tinkerfighter.event.TFCombatEvents.onAdamantBlock(event);
        return event.getAmount();
    }

    /* 共振（弓）：魔法伤害乘以蓄力时间比例 */

    @GameTest(template = TEMPLATE)
    public static void resonanceDraw(GameTestHelper helper)
    {
        ToolStack tool = sword(TFMaterialIds.SONIC_STEEL);
        ModifierEntry entry = tool.getModifier(TFModifiers.RESONANCE.getId());
        if (entry.getLevel() <= 0)
        {
            helper.fail("sonic steel sword has no resonance trait");
            return;
        }
        tool.getPersistentData().putInt(slimeknights.tconstruct.library.modifiers.hook.interaction.GeneralInteractionModifierHook.KEY_DRAWTIME, 20);
        float half = com.diacletia.tinkerfighter.content.modifier.ResonanceModifier.drawRatio(tool, 10);
        float over = com.diacletia.tinkerfighter.content.modifier.ResonanceModifier.drawRatio(tool, 40);
        if (Math.abs(half - 0.5f) > 1e-4 || over != 1)
        {
            helper.fail("draw ratio: 10/20 ticks -> " + half + ", 40/20 ticks -> " + over);
            return;
        }
        Pig shooter = helper.spawn(EntityType.PIG, new BlockPos(2, 1, 0));
        float halfDrawn = resonanceDamage(helper, shooter, entry, 0.5f, new BlockPos(0, 1, 0));
        float unrecorded = resonanceDamage(helper, shooter, entry, -1, new BlockPos(1, 1, 0));
        // 目标有速度 II（2 级）：满蓄 0.25 × 等级 × 2
        float full = 0.25f * entry.getLevel() * 2;
        boolean ok = Math.abs(halfDrawn - full / 2) < 1e-4 && Math.abs(unrecorded - full) < 1e-4;
        report(helper, ok ? null : "resonance damage: half draw " + halfDrawn + ", no record " + unrecorded + ", full should be " + full);
    }

    /** 给一只带速度 II 的猪触发共振的弹射物命中，返回它掉的血；charge < 0 表示箭上没有蓄力记录 */
    private static float resonanceDamage(GameTestHelper helper, Pig shooter, ModifierEntry entry, float charge, BlockPos pos)
    {
        Pig target = helper.spawn(EntityType.PIG, pos);
        target.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.MOVEMENT_SPEED, 200, 1));
        var arrow = new net.minecraft.world.entity.projectile.Arrow(helper.getLevel(), shooter);
        var data = new slimeknights.tconstruct.library.tools.nbt.ModDataNBT();
        if (charge >= 0)
        {
            data.putFloat(com.diacletia.tinkerfighter.content.modifier.ResonanceModifier.CHARGE, charge);
        }
        float before = target.getHealth();
        TFModifiers.RESONANCE.get().onProjectileHitEntity(slimeknights.tconstruct.library.tools.nbt.ModifierNBT.EMPTY, data, entry, arrow,
                new net.minecraft.world.phys.EntityHitResult(target), shooter, target);
        return before - target.getHealth();
    }

    /* 回弹：每级 25%（盔甲 + 手持合计），每次让来源的挖掘疲劳等级 +1 */

    private static final int RECOIL_TRIALS = 4000;
    private static final net.minecraft.world.effect.MobEffect FATIGUE = net.minecraft.world.effect.MobEffects.DIG_SLOWDOWN;

    /** 不依赖其他模组：叠加规则，以及手持板盾的等级计算 */
    @GameTest(template = TEMPLATE)
    public static void recoilStacking(GameTestHelper helper)
    {
        Pig victim = helper.spawn(EntityType.PIG, new BlockPos(0, 1, 0));
        Pig attacker = helper.spawn(EntityType.PIG, new BlockPos(1, 1, 0));
        StringBuilder levels = new StringBuilder();
        for (int i = 0; i < 3; i++)
        {
            com.diacletia.tinkerfighter.event.TFCombatEvents.applyRecoil(attacker, victim);
            var fatigue = attacker.getEffect(FATIGUE);
            levels.append(fatigue == null ? "none" : (fatigue.getAmplifier() + 1) + "@" + fatigue.getDuration()).append(' ');
        }
        // 已经有别处来的挖掘疲劳 I（10 秒）：变成 II，剩余时间 +0.5 秒
        Pig fatigued = helper.spawn(EntityType.PIG, new BlockPos(2, 1, 0));
        fatigued.addEffect(new net.minecraft.world.effect.MobEffectInstance(FATIGUE, 200, 0));
        com.diacletia.tinkerfighter.event.TFCombatEvents.applyRecoil(fatigued, victim);
        var existing = fatigued.getEffect(FATIGUE);
        String fromExisting = existing == null ? "none" : (existing.getAmplifier() + 1) + "@" + existing.getDuration();
        int noShield = com.diacletia.tinkerfighter.event.TFCombatEvents.recoilLevel(victim);
        ItemStack shield = jizhuShield();
        victim.setItemSlot(EquipmentSlot.OFFHAND, shield.copy());
        int oneShield = com.diacletia.tinkerfighter.event.TFCombatEvents.recoilLevel(victim);
        victim.setItemSlot(EquipmentSlot.MAINHAND, shield.copy());
        int twoShields = com.diacletia.tinkerfighter.event.TFCombatEvents.recoilLevel(victim);
        // 同一刻内连续触发：3 秒 I → II 剩 3.5 秒 → III 剩 4 秒
        boolean ok = levels.toString().equals("1@60 2@70 3@80 ") && fromExisting.equals("2@210")
                && noShield == 0 && oneShield == 1 && twoShields == 2;
        report(helper, ok ? null : "fatigue level@ticks after 3 procs: " + levels + "; existing I@200 -> " + fromExisting
                + "; recoil level none/offhand/both hands: " + noShield + "/" + oneShield + "/" + twoShields);
    }

    /** Tinkers' Things 层板盔甲（盾牌基底为积竹柲）的实际受击测试；没装 Tinkers' Things 时跳过 */
    @GameTest(template = TEMPLATE)
    public static void recoilLaminarArmor(GameTestHelper helper)
    {
        if (!net.minecraftforge.fml.ModList.get().isLoaded("tinkers_things"))
        {
            helper.succeed();
            return;
        }
        MaterialVariant iron = MaterialVariant.of((MaterialVariantId) MaterialIds.iron);
        MaterialVariant jizhu = MaterialVariant.of((MaterialVariantId) TFMaterialIds.JIZHU);
        Pig armored = helper.spawn(EntityType.PIG, new BlockPos(0, 1, 0));
        Pig twoPieces = helper.spawn(EntityType.PIG, new BlockPos(0, 1, 2));
        int traitLevels = 0;
        for (EquipmentSlot slot : List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET))
        {
            String piece = switch (slot) { case HEAD -> "helmet"; case CHEST -> "chestplate"; case LEGS -> "leggings"; default -> "boots"; };
            Item item = net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(new net.minecraft.resources.ResourceLocation("tinkers_things", "laminar_" + piece));
            if (!(item instanceof IModifiable modifiable))
            {
                helper.fail("tinkers_things:laminar_" + piece + " is not a tinker tool: " + item);
                return;
            }
            ToolStack tool = ToolStack.createTool(item, modifiable.getToolDefinition(), MaterialNBT.of(iron, iron, jizhu));
            traitLevels += tool.getModifierLevel(TFModifiers.RECOIL.getId());
            armored.setItemSlot(slot, tool.createStack());
            if (slot == EquipmentSlot.HEAD || slot == EquipmentSlot.CHEST)
            {
                twoPieces.setItemSlot(slot, tool.createStack());
            }
        }
        // 对照：只在副手拿积竹柲基底的匠魂板盾
        Pig shielded = helper.spawn(EntityType.PIG, new BlockPos(1, 1, 0));
        shielded.setItemSlot(EquipmentSlot.OFFHAND, jizhuShield());

        Pig attacker = helper.spawn(EntityType.PIG, new BlockPos(2, 1, 0));
        int fourProcs = recoilTrials(helper, armored, attacker);
        int twoProcs = recoilTrials(helper, twoPieces, attacker);
        int shieldProcs = recoilTrials(helper, shielded, attacker);
        // 四件套必定触发，同一刻连打三下应为挖掘疲劳 III、剩 4 秒
        attacker.removeEffect(FATIGUE);
        for (int i = 0; i < 3; i++)
        {
            hitOnce(helper, armored, attacker);
        }
        var fatigue = attacker.getEffect(FATIGUE);
        int stacked = fatigue == null ? 0 : fatigue.getAmplifier() + 1;
        int stackedTicks = fatigue == null ? 0 : fatigue.getDuration();
        String summary = "recoil levels on 4 laminar pieces: " + traitLevels + "; procs per " + RECOIL_TRIALS + " hits: 4 pieces " + fourProcs
                + ", 2 pieces " + twoProcs + ", offhand plate shield " + shieldProcs + "; fatigue after 3 hits on 4 pieces: level " + stacked + ", " + stackedTicks + " ticks";
        System.out.println("[recoilLaminarArmor] " + summary);
        // 2 件 50%、1 件 25%：放宽到约 ±7 个标准差，避免随机误报
        boolean ok = traitLevels == 4 && fourProcs == RECOIL_TRIALS && Math.abs(twoProcs - RECOIL_TRIALS / 2) < 220
                && Math.abs(shieldProcs - RECOIL_TRIALS / 4) < 200 && stacked == 3 && stackedTicks == 80;
        report(helper, ok ? null : summary);
    }

    private static ItemStack jizhuShield()
    {
        Item plateShield = TinkerTools.plateShield.get();
        return ToolStack.createTool(plateShield, ((IModifiable) plateShield).getToolDefinition(),
                MaterialNBT.of(MaterialVariant.of((MaterialVariantId) TFMaterialIds.JIZHU))).createStack();
    }

    /** 攻击一下（清掉回弹的 0.5 秒间隔和无敌帧，补满血） */
    private static void hitOnce(GameTestHelper helper, Pig victim, Pig attacker)
    {
        victim.getPersistentData().remove("tinkerfighter.recoil_cooldown");
        victim.invulnerableTime = 0;
        victim.setHealth(victim.getMaxHealth());
        victim.hurt(helper.getLevel().damageSources().mobAttack(attacker), 1);
    }

    /** 让 attacker 反复攻击 victim，数它获得 3 秒挖掘疲劳 I 的次数（每次攻击前清掉挖掘疲劳） */
    private static int recoilTrials(GameTestHelper helper, Pig victim, Pig attacker)
    {
        int procs = 0;
        for (int i = 0; i < RECOIL_TRIALS; i++)
        {
            attacker.removeEffect(FATIGUE);
            hitOnce(helper, victim, attacker);
            var fatigue = attacker.getEffect(FATIGUE);
            if (fatigue != null && fatigue.getAmplifier() == 0 && fatigue.getDuration() == 60)
            {
                procs++;
            }
        }
        return procs;
    }

    /* 迅刃：急迫等级 = 当前急迫等级 + mdl，持续 5 秒；原来更长的急迫在结束后恢复 */

    @GameTest(template = TEMPLATE, timeoutTicks = 200)
    public static void swiftEdgeHaste(GameTestHelper helper)
    {
        var haste = net.minecraft.world.effect.MobEffects.DIG_SPEED;
        Pig fresh = helper.spawn(EntityType.PIG, new BlockPos(0, 1, 0));
        Pig beacon = helper.spawn(EntityType.PIG, new BlockPos(1, 1, 0));
        // 没有急迫：mdl 1 → 急迫 I；冷却中再触发不变
        com.diacletia.tinkerfighter.content.modifier.SwiftEdgeModifier.trigger(fresh, 1);
        com.diacletia.tinkerfighter.content.modifier.SwiftEdgeModifier.trigger(fresh, 1);
        var first = fresh.getEffect(haste);
        // 已有 20 秒急迫 II（像信标）：mdl 2 → 急迫 IV 持续 5 秒
        beacon.addEffect(new net.minecraft.world.effect.MobEffectInstance(haste, 400, 1));
        com.diacletia.tinkerfighter.content.modifier.SwiftEdgeModifier.trigger(beacon, 2);
        var stacked = beacon.getEffect(haste);
        String now = describe(first) + " / " + describe(stacked);
        if (!now.equals("I@100 / IV@100"))
        {
            helper.fail("haste right after triggering (fresh / on top of haste II): " + now);
            return;
        }
        // 5 秒后急迫 IV 结束，原来的急迫 II 恢复
        helper.runAfterDelay(110, () -> {
            var restored = beacon.getEffect(haste);
            boolean ok = restored != null && restored.getAmplifier() == 1 && restored.getDuration() > 250 && fresh.getEffect(haste) == null;
            report(helper, ok ? null : "after 5 seconds: beacon pig " + describe(restored) + ", fresh pig " + describe(fresh.getEffect(haste)));
        });
    }

    private static String describe(@Nullable net.minecraft.world.effect.MobEffectInstance effect)
    {
        return effect == null ? "none" : java.util.List.of("I", "II", "III", "IV", "V", "VI").get(Math.min(effect.getAmplifier(), 5)) + "@" + effect.getDuration();
    }

    /* 狮心：每次叠加 mdl 层，最高 mdl×5 层，每层 +0.5 护甲值，刷新为 10 秒 */

    @GameTest(template = TEMPLATE)
    public static void lionheartStacking(GameTestHelper helper)
    {
        var lionheart = TFEffects.LIONHEART.get();
        var armor = net.minecraft.world.entity.ai.attributes.Attributes.ARMOR;
        Pig two = helper.spawn(EntityType.PIG, new BlockPos(0, 1, 0));
        Pig one = helper.spawn(EntityType.PIG, new BlockPos(1, 1, 0));
        StringBuilder log = new StringBuilder();
        // mdl 2：2 → 4 → … → 10 层封顶，再打一下仍是 10 层
        for (int i = 0; i < 6; i++)
        {
            com.diacletia.tinkerfighter.content.modifier.LionheartModifier.stack(two, 2);
            log.append(two.getEffect(lionheart).getAmplifier() + 1).append('/').append(two.getAttributeValue(armor)).append(' ');
        }
        // 用 mdl 1 的工具打一下：上限只有 5，但不会把 10 层降下来
        com.diacletia.tinkerfighter.content.modifier.LionheartModifier.stack(two, 1);
        log.append("| ").append(two.getEffect(lionheart).getAmplifier() + 1).append(' ');
        // mdl 1：6 次封顶 5 层 = 2.5 护甲，持续 10 秒
        for (int i = 0; i < 6; i++)
        {
            com.diacletia.tinkerfighter.content.modifier.LionheartModifier.stack(one, 1);
        }
        var effect = one.getEffect(lionheart);
        log.append("| ").append(effect.getAmplifier() + 1).append('/').append(one.getAttributeValue(armor)).append('@').append(effect.getDuration());
        String expected = "2/1.0 4/2.0 6/3.0 8/4.0 10/5.0 10/5.0 | 10 | 5/2.5@200";
        report(helper, log.toString().equals(expected) ? null : "stacks/armor: " + log + " (expected " + expected + ")");
    }

    /* 坚守（玛玉灵护甲，匠魂自带）：原版先用吸收护盾抵扣，匠魂在 LivingDamageEvent 里才减伤，所以只减超出护盾的部分：
       实际损失 = 护盾 + max(超出部分 - 等级, 1)（超出部分本身不到 1 时不变） */

    @GameTest(template = TEMPLATE, timeoutTicks = 40)
    public static void wardedAbsorption(GameTestHelper helper)
    {
        Pig pig = helper.spawn(EntityType.PIG, new BlockPos(0, 1, 0));
        Pig attacker = helper.spawn(EntityType.PIG, new BlockPos(1, 1, 0));
        ModifierId warded = new ModifierId("tconstruct", "warded");
        float levels = 0;
        for (ArmorItem.Type type : ArmorItem.Type.values())
        {
            Item item = TinkerTools.plateArmor.get(type);
            ToolStack armor = ToolStack.createTool(item, ((IModifiable) item).getToolDefinition(),
                    MaterialNBT.of(MaterialVariant.of((MaterialVariantId) MaterialIds.manyullyn), MaterialVariant.of((MaterialVariantId) MaterialIds.iron)));
            levels += armor.getModifier(warded).getEffectiveLevel();
            pig.setItemSlot(type.getSlot(), armor.createStack());
        }
        float total = levels;
        helper.runAfterDelay(2, () -> {
            StringBuilder log = new StringBuilder("warded level " + total + ", armor " + pig.getArmorValue());
            boolean ok = total > 0;
            for (float dealt : new float[] {10, 14, 18})
            {
                pig.setHealth(pig.getMaxHealth());
                pig.setAbsorptionAmount(4);
                pig.invulnerableTime = 0;
                float afterArmor = net.minecraft.world.damagesource.CombatRules.getDamageAfterAbsorb(dealt, pig.getArmorValue(),
                        (float) pig.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR_TOUGHNESS));
                pig.hurt(helper.getLevel().damageSources().mobAttack(attacker), dealt);
                float lostAbsorption = 4 - pig.getAbsorptionAmount();
                float lostHealth = pig.getMaxHealth() - pig.getHealth();
                float excess = afterArmor - 4;
                float expected = Math.min(Math.max(excess - total, 1), excess);
                ok &= Math.abs(lostAbsorption - 4) < 1e-3 && Math.abs(lostHealth - expected) < 1e-3;
                log.append(" | ").append(dealt).append(" (after armor ").append(afterArmor).append("): absorption -").append(lostAbsorption)
                        .append(", health -").append(lostHealth).append(", expected -").append(expected);
            }
            report(helper, ok ? null : log.toString());
        });
    }

    /* 粘稠灵魂、锁链、魂灵木、积竹箭杆：配方和部件 */

    @GameTest(template = TEMPLATE)
    public static void newMaterialRecipes(GameTestHelper helper)
    {
        Level level = helper.getLevel();
        StringBuilder errors = new StringBuilder();
        for (String id : List.of("smeltery/alloys/viscous_soul", "smeltery/melting/crying_obsidian", "smeltery/casting/soulwood_planks",
                "tools/materials/chain", "tools/materials/soulwood", "tools/materials/composite/soulwood", "tools/materials/casting/viscous_soul"))
        {
            if (level.getRecipeManager().byKey(TinkerFighter.getResource(id)).isEmpty())
            {
                errors.append("missing recipe ").append(id).append("; ");
            }
        }
        // 诡异木盾牌基底浇熔融哭泣黑曜石 → 魂灵木盾牌基底
        ItemStack warpedCore = TinkerToolParts.shieldCore.get().withMaterial(MaterialIds.warped);
        ICastingContainer coreInv = container(warpedCore, TFFluids.MOLTEN_CRYING_OBSIDIAN.get());
        ItemStack soulwoodCore = level.getRecipeManager().getRecipeFor(TinkerRecipeTypes.CASTING_TABLE.get(), coreInv, level)
                .map(r -> r.assemble(coreInv, level.registryAccess())).orElse(ItemStack.EMPTY);
        if (!soulwoodCore.is(TinkerToolParts.shieldCore.get()) || !materialOf(soulwoodCore).equals(TFMaterialIds.SOULWOOD.toString()))
        {
            errors.append("warped shield core + molten crying obsidian -> ").append(soulwoodCore).append("; ");
        }
        // 部件限制：魂灵木只有盾牌基底和手柄，锁链只有绑定结和绑带，积竹多了箭杆
        if (!TinkerToolParts.shieldCore.get().canUseMaterial(TFMaterialIds.SOULWOOD) || !TinkerToolParts.toolHandle.get().canUseMaterial(TFMaterialIds.SOULWOOD)
                || TinkerToolParts.pickHead.get().canUseMaterial(TFMaterialIds.SOULWOOD))
        {
            errors.append("soulwood should make shield cores and handles only; ");
        }
        if (!TinkerToolParts.toolBinding.get().canUseMaterial(TFMaterialIds.CHAIN) || !TinkerToolParts.laces.get().canUseMaterial(TFMaterialIds.CHAIN)
                || TinkerToolParts.pickHead.get().canUseMaterial(TFMaterialIds.CHAIN))
        {
            errors.append("chain should make bindings and laces only; ");
        }
        if (!TinkerToolParts.arrowShaft.get().canUseMaterial(TFMaterialIds.JIZHU))
        {
            errors.append("jizhu should make arrow shafts; ");
        }
        // 词条落到对应的工具上
        ItemStack boots = slimeArmor(ArmorItem.Type.BOOTS, MaterialIds.skyslimeVine);
        if (ModifierUtil.getModifierLevel(boots, TFModifiers.MEMORY.getId()) <= 0)
        {
            errors.append("viscous soul slime boots should have memory; ");
        }
        if (ModifierUtil.getModifierLevel(soulwoodShield(), TFModifiers.LEVERAGE.getId()) <= 0)
        {
            errors.append("soulwood plate shield should have leverage; ");
        }
        if (!com.diacletia.tinkerfighter.content.modifier.ResilientModifier.isResilientArrow(arrowStack(TFMaterialIds.JIZHU)))
        {
            errors.append("jizhu arrow should have resilient; ");
        }
        report(helper, errors.isEmpty() ? null : errors.toString());
    }

    /* 记忆：第二次起击退 -40%，每次只触发一件，冷却 4 秒；还手后忘掉 */

    @GameTest(template = TEMPLATE)
    public static void memoryKnockback(GameTestHelper helper)
    {
        Pig wearer = helper.spawn(EntityType.PIG, new BlockPos(0, 1, 0));
        Pig attacker = helper.spawn(EntityType.PIG, new BlockPos(2, 1, 0));
        wearer.setItemSlot(EquipmentSlot.FEET, slimeArmor(ArmorItem.Type.BOOTS, MaterialIds.skyslimeVine));
        wearer.setItemSlot(EquipmentSlot.LEGS, slimeArmor(ArmorItem.Type.LEGGINGS, MaterialIds.shulker));
        int levels = com.diacletia.tinkerfighter.content.modifier.MemoryModifier.level(wearer, EquipmentSlot.FEET)
                + com.diacletia.tinkerfighter.content.modifier.MemoryModifier.level(wearer, EquipmentSlot.LEGS);
        if (levels != 2)
        {
            helper.fail("two viscous soul pieces should give memory 1 each, got total " + levels);
            return;
        }
        // 第 1 下记住；第 2、3 下各触发一件；第 4 下两件都在冷却
        float[] knockback = new float[4];
        for (int i = 0; i < 4; i++)
        {
            knockback[i] = knockbackFrom(helper, wearer, attacker);
        }
        float base = knockback[0];
        boolean pattern = base > 0.1f && near(knockback[1], base * 0.6f) && near(knockback[2], base * 0.6f) && near(knockback[3], base);
        long bootsCooldown = com.diacletia.tinkerfighter.content.modifier.MemoryModifier.cooldownLeft(wearer, EquipmentSlot.FEET);
        long legsCooldown = com.diacletia.tinkerfighter.content.modifier.MemoryModifier.cooldownLeft(wearer, EquipmentSlot.LEGS);
        // 还手：被打一下后打回去，它的下一击不再减免
        Pig avenger = helper.spawn(EntityType.PIG, new BlockPos(0, 1, 2));
        avenger.setItemSlot(EquipmentSlot.FEET, slimeArmor(ArmorItem.Type.BOOTS, MaterialIds.skyslimeVine));
        knockbackFrom(helper, avenger, attacker);
        attacker.invulnerableTime = 0;
        attacker.hurt(helper.getLevel().damageSources().mobAttack(avenger), 1);
        float afterRevenge = knockbackFrom(helper, avenger, attacker);
        boolean ok = pattern && bootsCooldown == 80 && legsCooldown == 80 && near(afterRevenge, base);
        report(helper, ok ? null : String.format("knockback %.3f %.3f %.3f %.3f (expected x, 0.6x, 0.6x, x), cooldowns %d/%d, after hitting back %.3f",
                knockback[0], knockback[1], knockback[2], knockback[3], bootsCooldown, legsCooldown, afterRevenge));
    }

    /** 清空速度、无敌帧，再被 attacker 打一下，返回水平击退速度 */
    private static float knockbackFrom(GameTestHelper helper, Pig victim, net.minecraft.world.entity.LivingEntity attacker)
    {
        victim.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
        victim.invulnerableTime = 0;
        victim.setHealth(victim.getMaxHealth());
        victim.hurt(helper.getLevel().damageSources().mobAttack(attacker), 1);
        net.minecraft.world.phys.Vec3 motion = victim.getDeltaMovement();
        return (float) Math.sqrt(motion.x * motion.x + motion.z * motion.z);
    }

    private static boolean near(float a, float b)
    {
        return Math.abs(a - b) < 1e-3f;
    }

    /* 截弦：拉弓被打断 4 刻，3 秒内同一目标只触发一次 */

    @GameTest(template = TEMPLATE, timeoutTicks = 40)
    public static void cutStringDelay(GameTestHelper helper)
    {
        Pig cut = helper.spawn(EntityType.PIG, new BlockPos(0, 1, 0));
        Pig control = helper.spawn(EntityType.PIG, new BlockPos(2, 1, 0));
        Pig idle = helper.spawn(EntityType.PIG, new BlockPos(4, 1, 0));
        for (Pig archer : List.of(cut, control))
        {
            archer.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(net.minecraft.world.item.Items.BOW));
            archer.startUsingItem(net.minecraft.world.InteractionHand.MAIN_HAND);
        }
        boolean first = com.diacletia.tinkerfighter.content.modifier.CutStringModifier.tryCut(cut);
        boolean again = com.diacletia.tinkerfighter.content.modifier.CutStringModifier.tryCut(cut);
        boolean notDrawing = com.diacletia.tinkerfighter.content.modifier.CutStringModifier.tryCut(idle);
        if (!first || again || notDrawing)
        {
            helper.fail("cut first " + first + ", again within 3 s " + again + ", on a target not drawing " + notDrawing);
            return;
        }
        helper.runAfterDelay(5, () -> {
            int behind = control.getTicksUsingItem() - cut.getTicksUsingItem();
            report(helper, cut.isUsingItem() && behind == 4 ? null : "drawing " + cut.isUsingItem() + ", ticks behind the control " + behind + " (expected 4)");
        });
    }

    /* 借势：格挡 → 10 刻内满蓄力反击命中 → 下一 tick 攻击计时 +N，冷却 4 秒 */

    @GameTest(template = TEMPLATE, timeoutTicks = 60)
    public static void leverageCounter(GameTestHelper helper)
    {
        net.minecraft.world.entity.player.Player player = shieldedPlayer(helper, soulwoodShield());
        int reduction = com.diacletia.tinkerfighter.content.modifier.LeverageModifier.reductionTicks(player);
        int expected = 2;
        // 有 Tinkers' Things 时再穿两件魂灵木基底的层板盔甲：每件 +1 刻
        if (net.minecraftforge.fml.ModList.get().isLoaded("tinkers_things"))
        {
            for (String piece : List.of("helmet", "boots"))
            {
                Item item = net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(new net.minecraft.resources.ResourceLocation("tinkers_things", "laminar_" + piece));
                MaterialVariant iron = MaterialVariant.of((MaterialVariantId) MaterialIds.iron);
                ToolStack tool = ToolStack.createTool(item, ((IModifiable) item).getToolDefinition(), MaterialNBT.of(iron, iron, MaterialVariant.of((MaterialVariantId) TFMaterialIds.SOULWOOD)));
                player.setItemSlot(piece.equals("helmet") ? EquipmentSlot.HEAD : EquipmentSlot.FEET, tool.createStack());
            }
            reduction = com.diacletia.tinkerfighter.content.modifier.LeverageModifier.reductionTicks(player);
            expected = 4;
        }
        if (reduction != expected)
        {
            StringBuilder pieces = new StringBuilder();
            for (EquipmentSlot slot : List.of(EquipmentSlot.HEAD, EquipmentSlot.FEET))
            {
                ItemStack worn = player.getItemBySlot(slot);
                pieces.append(slot.getName()).append(": ").append(worn).append(" armor tag ").append(worn.is(slimeknights.tconstruct.common.TinkerTags.Items.ARMOR))
                        .append(" leverage ").append(ModifierUtil.getModifierLevel(worn, TFModifiers.LEVERAGE.getId()))
                        .append(" modifiers ").append(ToolStack.from(worn).getModifierList()).append("; ");
            }
            helper.fail("reduction ticks " + reduction + ", expected " + expected + "; armor total " + com.diacletia.tinkerfighter.library.TFUtil.totalArmorLevel(player, TFModifiers.LEVERAGE.getId())
                    + ", using " + player.getUseItem() + " (" + ModifierUtil.getModifierLevel(player.getUseItem(), TFModifiers.LEVERAGE.getId()) + "); " + pieces);
            return;
        }
        // 普通盾牌 + 没有魂灵木：不触发
        net.minecraft.world.entity.player.Player plain = shieldedPlayer(helper, new ItemStack(net.minecraft.world.item.Items.SHIELD));
        if (com.diacletia.tinkerfighter.content.modifier.LeverageModifier.reductionTicks(plain) != 0)
        {
            helper.fail("a vanilla shield alone should give no reduction");
            return;
        }
        // 完整流程
        int finalExpected = expected;
        com.diacletia.tinkerfighter.content.modifier.LeverageModifier.setAttackStrengthTicker(player, 0);
        String counter = counter(player, 1f);
        com.diacletia.tinkerfighter.content.modifier.LeverageModifier.onPlayerTickStart(player);
        int ticker = com.diacletia.tinkerfighter.content.modifier.LeverageModifier.attackStrengthTicker(player);
        boolean cooling = !com.diacletia.tinkerfighter.library.TFCooldowns.isReady(player, TFEffects.LEVERAGE_COOLDOWN.get());
        String duringCooldown = counter(player, 1f);
        // 蓄力不满不触发
        String weak = counter(shieldedPlayer(helper, soulwoodShield()), 0.5f);
        if (!counter.equals("hit") || ticker != finalExpected || !cooling || !duringCooldown.equals("miss") || !weak.equals("miss"))
        {
            helper.fail("counter " + counter + ", attack ticker " + ticker + " (expected " + finalExpected + "), cooling " + cooling
                    + ", during cooldown " + duringCooldown + ", half charge " + weak);
            return;
        }
        // 10 刻窗口：第 10 刻还算，第 11 刻不算
        net.minecraft.world.entity.player.Player onTime = shieldedPlayer(helper, soulwoodShield());
        net.minecraft.world.entity.player.Player late = shieldedPlayer(helper, soulwoodShield());
        com.diacletia.tinkerfighter.content.modifier.LeverageModifier.onBlock(onTime);
        com.diacletia.tinkerfighter.content.modifier.LeverageModifier.onBlock(late);
        helper.runAfterDelay(10, () -> {
            String inWindow = attackOnly(onTime);
            helper.runAfterDelay(1, () -> {
                String outOfWindow = attackOnly(late);
                report(helper, inWindow.equals("hit") && outOfWindow.equals("miss") ? null : "after 10 ticks " + inWindow + ", after 11 ticks " + outOfWindow);
            });
        });
    }

    /** 格挡 + 攻击 + 命中，同一刻完成 */
    private static String counter(net.minecraft.world.entity.player.Player player, float charge)
    {
        com.diacletia.tinkerfighter.content.modifier.LeverageModifier.onBlock(player);
        com.diacletia.tinkerfighter.content.modifier.LeverageModifier.onAttack(player, charge);
        return com.diacletia.tinkerfighter.content.modifier.LeverageModifier.onHit(player) ? "hit" : "miss";
    }

    /** 只做攻击 + 命中（格挡在之前完成） */
    private static String attackOnly(net.minecraft.world.entity.player.Player player)
    {
        com.diacletia.tinkerfighter.content.modifier.LeverageModifier.onAttack(player, 1f);
        return com.diacletia.tinkerfighter.content.modifier.LeverageModifier.onHit(player) ? "hit" : "miss";
    }

    /** 副手举着盾的模拟玩家 */
    private static net.minecraft.world.entity.player.Player shieldedPlayer(GameTestHelper helper, ItemStack shield)
    {
        net.minecraft.world.entity.player.Player player = helper.makeMockPlayer();
        player.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, shield);
        // 和右键一样走物品自己的 use：匠魂盾牌的使用时长由它的格挡强化在 use 里设置，直接 startUsingItem 不会生效
        player.getItemInHand(net.minecraft.world.InteractionHand.OFF_HAND).use(helper.getLevel(), player, net.minecraft.world.InteractionHand.OFF_HAND);
        return player;
    }

    /*
     * 稳架：脚踏地面、没疾跑、连续举盾 15 刻后架稳；架稳时盾被禁用（100 刻）→ 只禁用 80 刻；
     * 疾跑或离地时重新计数；普通盾牌不算；每件浸脂木基底的层板盔甲再 -5%，合计最多 -30%
     */

    @GameTest(template = TEMPLATE)
    public static void bracedShield(GameTestHelper helper)
    {
        Item plateShield = TinkerTools.plateShield.get();
        net.minecraft.world.entity.player.Player player = bracingPlayer(helper, shieldWithCore(TFMaterialIds.RESIN_WOOD));
        if (ModifierUtil.getModifierLevel(player.getUseItem(), TFModifiers.BRACED.getId()) <= 0 || player.getUseItem().getItem() != plateShield)
        {
            helper.fail("the resin wood plate shield should be in use with braced: " + player.getUseItem() + " " + ToolStack.from(player.getUseItem()).getModifierList());
            return;
        }
        braceTicks(player, BracedModifier.BRACE_TICKS - 1);
        float early = BracedModifier.reduction(player);
        braceTicks(player, 1);
        float braced = BracedModifier.reduction(player);
        // 禁用流程：格挡 → 原版加 100 刻冷却 → 这一刻结束时缩短
        BracedModifier.onBlock(player);
        player.getCooldowns().addCooldown(plateShield, 100);
        BracedModifier.onServerTickEnd();
        int disabled = cooldownTotal(player.getCooldowns(), plateShield);
        // 盾已经在冷却中：不再缩短
        BracedModifier.onBlock(player);
        BracedModifier.onServerTickEnd();
        int again = cooldownTotal(player.getCooldowns(), plateShield);
        // 没被禁用的格挡：什么都不做
        net.minecraft.world.entity.player.Player blockedOnly = bracingPlayer(helper, shieldWithCore(TFMaterialIds.RESIN_WOOD));
        braceTicks(blockedOnly, BracedModifier.BRACE_TICKS);
        BracedModifier.onBlock(blockedOnly);
        BracedModifier.onServerTickEnd();
        boolean blockedCooling = blockedOnly.getCooldowns().isOnCooldown(plateShield);
        // 疾跑一刻：重新计数
        net.minecraft.world.entity.player.Player sprinter = bracingPlayer(helper, shieldWithCore(TFMaterialIds.RESIN_WOOD));
        braceTicks(sprinter, BracedModifier.BRACE_TICKS);
        sprinter.setSprinting(true);
        braceTicks(sprinter, 1);
        sprinter.setSprinting(false);
        braceTicks(sprinter, BracedModifier.BRACE_TICKS - 1);
        float afterSprint = BracedModifier.reduction(sprinter);
        // 离地：当下就不算架稳
        net.minecraft.world.entity.player.Player jumper = bracingPlayer(helper, shieldWithCore(TFMaterialIds.RESIN_WOOD));
        braceTicks(jumper, BracedModifier.BRACE_TICKS);
        jumper.setOnGround(false);
        float airborne = BracedModifier.reduction(jumper);
        // 普通盾牌 / 其他基底
        net.minecraft.world.entity.player.Player vanilla = bracingPlayer(helper, new ItemStack(net.minecraft.world.item.Items.SHIELD));
        braceTicks(vanilla, BracedModifier.BRACE_TICKS);
        net.minecraft.world.entity.player.Player soulwood = bracingPlayer(helper, soulwoodShield());
        braceTicks(soulwood, BracedModifier.BRACE_TICKS);
        float others = BracedModifier.reduction(vanilla) + BracedModifier.reduction(soulwood);
        if (!near(early, 0) || !near(braced, 0.20f) || disabled != 80 || again != 80 || blockedCooling || !near(afterSprint, 0) || !near(airborne, 0) || !near(others, 0))
        {
            helper.fail("before 15 ticks " + early + ", braced " + braced + ", disabled for " + disabled + " (expected 80), again " + again
                    + ", cooling without a disable " + blockedCooling + ", after a sprint " + afterSprint + ", airborne " + airborne + ", vanilla/soulwood " + others);
            return;
        }
        // 有 Tinkers' Things 时：一件浸脂木基底的层板盔甲 -25%，四件封顶 -30%；只穿盔甲、拿普通盾牌不起作用
        if (net.minecraftforge.fml.ModList.get().isLoaded("tinkers_things"))
        {
            net.minecraft.world.entity.player.Player onePiece = bracingPlayer(helper, shieldWithCore(TFMaterialIds.RESIN_WOOD));
            net.minecraft.world.entity.player.Player fourPieces = bracingPlayer(helper, shieldWithCore(TFMaterialIds.RESIN_WOOD));
            net.minecraft.world.entity.player.Player armorOnly = bracingPlayer(helper, new ItemStack(net.minecraft.world.item.Items.SHIELD));
            MaterialVariant iron = MaterialVariant.of((MaterialVariantId) MaterialIds.iron);
            for (EquipmentSlot slot : List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET))
            {
                String piece = switch (slot) { case HEAD -> "helmet"; case CHEST -> "chestplate"; case LEGS -> "leggings"; default -> "boots"; };
                Item item = net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(new net.minecraft.resources.ResourceLocation("tinkers_things", "laminar_" + piece));
                ItemStack armor = ToolStack.createTool(item, ((IModifiable) item).getToolDefinition(), MaterialNBT.of(iron, iron, MaterialVariant.of((MaterialVariantId) TFMaterialIds.RESIN_WOOD))).createStack();
                if (slot == EquipmentSlot.HEAD)
                {
                    onePiece.setItemSlot(slot, armor.copy());
                }
                fourPieces.setItemSlot(slot, armor.copy());
                armorOnly.setItemSlot(slot, armor.copy());
            }
            for (net.minecraft.world.entity.player.Player each : List.of(onePiece, fourPieces, armorOnly))
            {
                braceTicks(each, BracedModifier.BRACE_TICKS);
            }
            float one = BracedModifier.reduction(onePiece);
            float four = BracedModifier.reduction(fourPieces);
            float alone = BracedModifier.reduction(armorOnly);
            BracedModifier.onBlock(fourPieces);
            fourPieces.getCooldowns().addCooldown(plateShield, 100);
            BracedModifier.onServerTickEnd();
            int capped = cooldownTotal(fourPieces.getCooldowns(), plateShield);
            if (!near(one, 0.25f) || !near(four, 0.30f) || !near(alone, 0) || capped != 70)
            {
                helper.fail("one laminar piece " + one + ", four " + four + " (disabled for " + capped + ", expected 70), armor with a vanilla shield " + alone);
                return;
            }
        }
        helper.succeed();
    }

    /** 站在地上、没疾跑、副手举着盾的模拟玩家 */
    private static net.minecraft.world.entity.player.Player bracingPlayer(GameTestHelper helper, ItemStack shield)
    {
        net.minecraft.world.entity.player.Player player = shieldedPlayer(helper, shield);
        player.setOnGround(true);
        player.setSprinting(false);
        return player;
    }

    private static void braceTicks(net.minecraft.world.entity.player.Player player, int ticks)
    {
        for (int i = 0; i < ticks; i++)
        {
            BracedModifier.onPlayerTick(player);
        }
    }

    /** 物品冷却的总长（刻），没有冷却时为 0 */
    private static int cooldownTotal(net.minecraft.world.item.ItemCooldowns cooldowns, Item item)
    {
        float now = cooldowns.getCooldownPercent(item, 0);
        float later = cooldowns.getCooldownPercent(item, 1);
        return now <= later ? 0 : Math.round(1 / (now - later));
    }

    /* 积竹箭杆：箭伤按与目标的相对速度结算；穿透时每次重新按新的相对速度算 */

    @GameTest(template = TEMPLATE)
    public static void resilientArrow(GameTestHelper helper)
    {
        net.minecraft.world.phys.Vec3 flight = new net.minecraft.world.phys.Vec3(2, 0, 0);
        float toward = com.diacletia.tinkerfighter.content.modifier.ResilientModifier.relativeSpeedRatio(flight, new net.minecraft.world.phys.Vec3(-0.5, 0, 0));
        float away = com.diacletia.tinkerfighter.content.modifier.ResilientModifier.relativeSpeedRatio(flight, new net.minecraft.world.phys.Vec3(0.5, 0, 0));
        float still = com.diacletia.tinkerfighter.content.modifier.ResilientModifier.relativeSpeedRatio(flight, net.minecraft.world.phys.Vec3.ZERO);
        if (!near(toward, 1.25f) || !near(away, 0.75f) || !near(still, 1f))
        {
            helper.fail("ratios toward/away/still: " + toward + " / " + away + " / " + still);
            return;
        }
        if (com.diacletia.tinkerfighter.content.modifier.ResilientModifier.isResilientArrow(arrowStack(MaterialIds.wood)))
        {
            helper.fail("a wooden-shaft arrow should not have resilient");
            return;
        }
        Pig shooter = helper.spawn(EntityType.PIG, new BlockPos(0, 1, 0));
        Pig target = helper.spawn(EntityType.PIG, new BlockPos(3, 1, 0));
        slimeknights.tconstruct.tools.entity.ModifiableArrow arrow = new slimeknights.tconstruct.tools.entity.ModifiableArrow(helper.getLevel(), shooter);
        arrow.onCreate(arrowStack(TFMaterialIds.JIZHU), shooter);
        arrow.setDeltaMovement(flight);
        arrow.setBaseDamage(4);
        slimeknights.tconstruct.library.tools.nbt.ModDataNBT data = new slimeknights.tconstruct.library.tools.nbt.ModDataNBT();
        ModifierEntry entry = new ModifierEntry(TFModifiers.RESILIENT.get(), 1);
        // 目标迎着箭跑（每刻 -0.5 格）：4 × 1.25 = 5
        moveTarget(target, -0.5);
        TFModifiers.RESILIENT.get().onProjectileHitEntity(slimeknights.tconstruct.library.tools.nbt.ModifierNBT.EMPTY, data, entry, arrow,
                new net.minecraft.world.phys.EntityHitResult(target), shooter, target);
        double first = arrow.getBaseDamage();
        // 穿透后打到背着箭跑的目标：按原始 4 × 0.75 = 3，不是 5 × 0.75
        moveTarget(target, 0.5);
        TFModifiers.RESILIENT.get().onProjectileHitEntity(slimeknights.tconstruct.library.tools.nbt.ModifierNBT.EMPTY, data, entry, arrow,
                new net.minecraft.world.phys.EntityHitResult(target), shooter, target);
        double second = arrow.getBaseDamage();
        report(helper, Math.abs(first - 5) < 1e-3 && Math.abs(second - 3) < 1e-3 ? null : "base damage after hits: " + first + " then " + second + " (expected 5 then 3)");
    }

    /** 让目标这一刻的位置差为 dx（服务端非玩家实体的速度按本刻位置差算） */
    private static void moveTarget(Pig target, double dx)
    {
        target.xo = target.getX() - dx;
        target.yo = target.getY();
        target.zo = target.getZ();
    }

    private static ItemStack slimeArmor(ArmorItem.Type type, MaterialId frame)
    {
        Item item = TinkerTools.slimesuit.get(type);
        return ToolStack.createTool(item, ((IModifiable) item).getToolDefinition(),
                MaterialNBT.of(MaterialVariant.of((MaterialVariantId) frame), MaterialVariant.of((MaterialVariantId) TFMaterialIds.VISCOUS_SOUL))).createStack();
    }

    private static ItemStack soulwoodShield()
    {
        return shieldWithCore(TFMaterialIds.SOULWOOD);
    }

    /** 指定盾牌基底的匠魂镶板盾牌 */
    private static ItemStack shieldWithCore(MaterialId core)
    {
        Item plateShield = TinkerTools.plateShield.get();
        return ToolStack.createTool(plateShield, ((IModifiable) plateShield).getToolDefinition(),
                MaterialNBT.of(MaterialVariant.of((MaterialVariantId) core))).createStack();
    }

    /** 燧石箭头 + 指定箭杆 + 羽毛箭羽 */
    private static ItemStack arrowStack(MaterialId shaft)
    {
        Item arrow = TinkerTools.arrow.get();
        return ToolStack.createTool(arrow, ((IModifiable) arrow).getToolDefinition(), MaterialNBT.of(MaterialVariant.of((MaterialVariantId) MaterialIds.flint),
                MaterialVariant.of((MaterialVariantId) shaft), MaterialVariant.of((MaterialVariantId) MaterialIds.feather))).createStack();
    }

    /* 破抗：有效保护 = 附魔 + 匠魂保护之和，先按上限截断再减，最低 0 */

    @GameTest(template = TEMPLATE, timeoutTicks = 40)
    public static void armorBreakProtection(GameTestHelper helper)
    {
        net.minecraft.world.entity.player.Player attacker = helper.makeMockPlayer();
        // 三件保护 X 的铁甲：保护 30 点，超过 20 点的上限 → 破抗 3 级后按 20 - 3 = 17 结算（不是 min(27, 20) = 20）
        Pig capped = helper.spawn(EntityType.PIG, new BlockPos(0, 1, 0));
        equipProtected(capped, EquipmentSlot.CHEST, net.minecraft.world.item.Items.IRON_CHESTPLATE, 10);
        equipProtected(capped, EquipmentSlot.LEGS, net.minecraft.world.item.Items.IRON_LEGGINGS, 10);
        equipProtected(capped, EquipmentSlot.FEET, net.minecraft.world.item.Items.IRON_BOOTS, 10);
        // 一件保护 IV：4 点，破抗 6 级时最低降到 0
        Pig light = helper.spawn(EntityType.PIG, new BlockPos(2, 1, 0));
        equipProtected(light, EquipmentSlot.CHEST, net.minecraft.world.item.Items.IRON_CHESTPLATE, 4);
        // 匠魂板甲 + 匠魂的保护强化：保护点数来自匠魂的保护钩子
        Pig tinker = helper.spawn(EntityType.PIG, new BlockPos(4, 1, 0));
        Item chestplate = TinkerTools.plateArmor.get(ArmorItem.Type.CHESTPLATE);
        ToolStack armor = ToolStack.createTool(chestplate, ((IModifiable) chestplate).getToolDefinition(),
                MaterialNBT.of(MaterialVariant.of((MaterialVariantId) MaterialIds.iron), MaterialVariant.of((MaterialVariantId) MaterialIds.iron)));
        armor.addModifier(slimeknights.tconstruct.tools.data.ModifierIds.protection, 3);
        tinker.setItemSlot(EquipmentSlot.CHEST, armor.createStack());
        // 等一刻让盔甲的护甲值生效
        helper.runAfterDelay(2, () -> {
            net.minecraft.world.damagesource.DamageSource source = helper.getLevel().damageSources().playerAttack(attacker);
            var tinkerProtection = com.diacletia.tinkerfighter.library.TFProtection.of(tinker, source);
            StringBuilder errors = new StringBuilder();
            protectionCase(helper, capped, attacker, 3, 17, errors);
            protectionCase(helper, light, attacker, 6, 0, errors);
            if (tinkerProtection.total() <= 0)
            {
                errors.append("tinker chestplate with protection 3 should give protection points; ");
            }
            protectionCase(helper, tinker, attacker, 2, tinkerProtection.reduced(2), errors);
            report(helper, errors.isEmpty() ? null : errors.toString());
        });
    }

    private static void equipProtected(Pig pig, EquipmentSlot slot, Item item, int protection)
    {
        ItemStack stack = new ItemStack(item);
        stack.enchant(net.minecraft.world.item.enchantment.Enchantments.ALL_DAMAGE_PROTECTION, protection);
        pig.setItemSlot(slot, stack);
    }

    /** 同一下伤害先不带破抗、再带 reduction 级破抗各打一次，和"护甲后 × (1 - 有效保护 / 25)"对照 */
    private static void protectionCase(GameTestHelper helper, Pig victim, net.minecraft.world.entity.player.Player attacker, int reduction, float expectedEffective, StringBuilder errors)
    {
        net.minecraft.world.damagesource.DamageSource source = helper.getLevel().damageSources().playerAttack(attacker);
        float damage = 6;
        float afterArmor = net.minecraft.world.damagesource.CombatRules.getDamageAfterAbsorb(damage, victim.getArmorValue(),
                (float) victim.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR_TOUGHNESS));
        float plainEffective = com.diacletia.tinkerfighter.library.TFProtection.of(victim, source).effective();
        float plain = hurtLoss(victim, source, damage);
        victim.addEffect(new net.minecraft.world.effect.MobEffectInstance(TFEffects.ARMOR_BREAK.get(), 60, reduction - 1));
        float broken = hurtLoss(victim, source, damage);
        victim.removeEffect(TFEffects.ARMOR_BREAK.get());
        float plainExpected = afterArmor * (1 - plainEffective / 25);
        float brokenExpected = afterArmor * (1 - expectedEffective / 25);
        if (Math.abs(plain - plainExpected) > 0.01f || Math.abs(broken - brokenExpected) > 0.01f)
        {
            errors.append(String.format("protection %.2f (armor %d): plain %.3f vs %.3f, break %d %.3f vs %.3f; ",
                    plainEffective, victim.getArmorValue(), plain, plainExpected, reduction, broken, brokenExpected));
        }
    }

    private static float hurtLoss(Pig victim, net.minecraft.world.damagesource.DamageSource source, float damage)
    {
        victim.setHealth(victim.getMaxHealth());
        victim.invulnerableTime = 0;
        victim.hurt(source, damage);
        return victim.getMaxHealth() - victim.getHealth();
    }

    /* 研槽 / 刻痕：磨痕不是状态效果，满 3 层破抗（这一击就减保护），刻痕叠 mdl 层，4 秒过期 */

    @GameTest(template = TEMPLATE, timeoutTicks = 120)
    public static void grooveMarks(GameTestHelper helper)
    {
        net.minecraft.world.entity.player.Player attacker = helper.makeMockPlayer();
        attacker.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, sword(TFMaterialIds.CARBORUNDUM).createStack());
        int level = com.diacletia.tinkerfighter.content.modifier.GrooveModifier.weaponLevel(attacker);
        if (level <= 0)
        {
            helper.fail("carborundum sword has no groove");
            return;
        }
        Pig target = helper.spawn(EntityType.PIG, new BlockPos(0, 1, 0));
        equipProtected(target, EquipmentSlot.CHEST, net.minecraft.world.item.Items.IRON_CHESTPLATE, 10);
        equipProtected(target, EquipmentSlot.LEGS, net.minecraft.world.item.Items.IRON_LEGGINGS, 10);
        Pig shot = helper.spawn(EntityType.PIG, new BlockPos(2, 1, 0));
        Pig fading = helper.spawn(EntityType.PIG, new BlockPos(4, 1, 0));
        helper.runAfterDelay(2, () -> {
            net.minecraft.world.damagesource.DamageSource source = helper.getLevel().damageSources().playerAttack(attacker);
            float afterArmor = net.minecraft.world.damagesource.CombatRules.getDamageAfterAbsorb(4, target.getArmorValue(), 0);
            StringBuilder log = new StringBuilder();
            float[] loss = new float[3];
            for (int i = 0; i < 3; i++)
            {
                loss[i] = hurtLoss(target, source, 4);
                log.append(com.diacletia.tinkerfighter.content.modifier.GrooveModifier.marks(target)).append('/').append(target.getActiveEffects().size()).append(' ');
            }
            var effect = target.getEffect(TFEffects.ARMOR_BREAK.get());
            // 保护 20 点（上限）；第 3 下触发破抗，这一下就按 20 - level 结算
            boolean damageOk = near(loss[0], afterArmor * (1 - 20 / 25f)) && near(loss[1], loss[0])
                    && Math.abs(loss[2] - afterArmor * (1 - (20 - level) / 25f)) < 0.01f;
            if (!log.toString().equals("1/0 2/0 0/1 ") || effect == null || effect.getAmplifier() != level - 1 || effect.getDuration() != 60 || !damageOk)
            {
                helper.fail("marks/effects " + log + "break " + effect + ", losses " + loss[0] + " " + loss[1] + " " + loss[2] + " (groove " + level + ")");
                return;
            }
            // 刻痕：金刚砂箭头的箭命中叠 mdl 层，之后研槽近战补满触发
            ItemStack arrowItem = arrowWithHead(TFMaterialIds.CARBORUNDUM);
            int notch = ModifierUtil.getModifierLevel(arrowItem, TFModifiers.NOTCH.getId());
            slimeknights.tconstruct.tools.entity.ModifiableArrow arrow = new slimeknights.tconstruct.tools.entity.ModifiableArrow(helper.getLevel(), attacker);
            arrow.onCreate(arrowItem, attacker);
            TFModifiers.NOTCH.get().onProjectileHitEntity(slimeknights.tconstruct.library.tools.nbt.ModifierNBT.EMPTY, new slimeknights.tconstruct.library.tools.nbt.ModDataNBT(),
                    new ModifierEntry(TFModifiers.NOTCH.get(), notch), arrow, new net.minecraft.world.phys.EntityHitResult(shot), attacker, shot);
            int afterArrow = com.diacletia.tinkerfighter.content.modifier.GrooveModifier.marks(shot);
            int meleeHits = 0;
            while (shot.getEffect(TFEffects.ARMOR_BREAK.get()) == null && meleeHits < 5)
            {
                hurtLoss(shot, source, 1);
                meleeHits++;
            }
            if (notch <= 0 || afterArrow != notch || meleeHits != Math.max(1, 3 - notch))
            {
                helper.fail("notch " + notch + ": marks after the arrow " + afterArrow + ", melee hits to break " + meleeHits);
                return;
            }
            // 4 秒不再叠就清零
            hurtLoss(fading, source, 1);
            int before = com.diacletia.tinkerfighter.content.modifier.GrooveModifier.marks(fading);
            helper.runAfterDelay(81, () -> {
                int after = com.diacletia.tinkerfighter.content.modifier.GrooveModifier.marks(fading);
                report(helper, before == 1 && after == 0 ? null : "marks before " + before + ", 4 seconds later " + after);
            });
        });
    }

    /** 指定箭头 + 木箭杆 + 羽毛箭羽 */
    private static ItemStack arrowWithHead(MaterialId head)
    {
        Item arrow = TinkerTools.arrow.get();
        return ToolStack.createTool(arrow, ((IModifiable) arrow).getToolDefinition(), MaterialNBT.of(MaterialVariant.of((MaterialVariantId) head),
                MaterialVariant.of((MaterialVariantId) MaterialIds.wood), MaterialVariant.of((MaterialVariantId) MaterialIds.feather))).createStack();
    }

    /* 刃口值 */

    @GameTest(template = TEMPLATE)
    public static void brittleEdge(GameTestHelper helper)
    {
        ToolStack sword = sword(TFMaterialIds.HIGH_CARBON_STEEL);
        ModifierId brittle = TFModifiers.BRITTLE.getId();
        int level = sword.getModifierLevel(brittle);
        if (level <= 0)
        {
            helper.fail("high carbon steel sword has no brittle trait");
            return;
        }
        int max = BrittleModifier.maxEdge(level);
        if (BrittleModifier.edge(sword, level) != max)
        {
            helper.fail("a new sword should have full edge");
            return;
        }
        ItemStack stack = sword.createStack();
        ToolDamageUtil.damage(ToolStack.from(stack), 5, null, stack);
        ToolStack damaged = ToolStack.from(stack);
        if (damaged.getDamage() != 5 || BrittleModifier.edge(damaged, level) != max - 1)
        {
            helper.fail("losing durability once should cost 1 edge; damage " + damaged.getDamage() + ", edge " + BrittleModifier.edge(damaged, level));
            return;
        }
        // 修补 5 点：先补满 1 点刃口，剩下 4 点才补到耐久上
        damaged.setDamage(0);
        Pig holder = helper.spawn(EntityType.PIG, new BlockPos(0, 1, 0));
        ModifierEntry entry = damaged.getModifier(brittle);
        TFModifiers.BRITTLE.get().onInventoryTick(ToolStack.from(stack), entry, helper.getLevel(), holder, 0, false, true, stack);
        ToolStack repaired = ToolStack.from(stack);
        boolean ok = repaired.getDamage() == 1 && BrittleModifier.edge(repaired, level) == max;
        report(helper, ok ? null : "repair should restore edge first; damage " + repaired.getDamage() + ", edge " + BrittleModifier.edge(repaired, level));
    }

    /* 硬玉（匠魂 3.12 材料，本模组追加部件属性） */

    @GameTest(template = TEMPLATE)
    public static void jadeite(GameTestHelper helper)
    {
        IMaterialRegistry registry = MaterialRegistry.getInstance();
        MaterialId jadeite = TFMaterialIds.JADEITE;
        int head = registry.getMaterialStats(jadeite, HeadMaterialStats.ID).map(s -> ((HeadMaterialStats) s).durability()).orElse(0);
        boolean ribcage = registry.getMaterialStats(jadeite, new slimeknights.tconstruct.library.materials.stats.MaterialStatsId("tconstruct", "ribcage")).isPresent();
        // 头部、手柄、弓臂、弓把换成藏锋，黏液肋架保留匠魂的贪婪
        var ribcageId = new slimeknights.tconstruct.library.materials.stats.MaterialStatsId("tconstruct", "ribcage");
        boolean insatiable = registry.getTraits(jadeite, ribcageId).stream().anyMatch(e -> e.getId().toString().equals("tconstruct:insatiable"))
                && List.of(HeadMaterialStats.ID, slimeknights.tconstruct.tools.stats.HandleMaterialStats.ID, slimeknights.tconstruct.tools.stats.LimbMaterialStats.ID, slimeknights.tconstruct.tools.stats.GripMaterialStats.ID)
                        .stream().allMatch(stat -> registry.getTraits(jadeite, stat).stream().map(e -> e.getId()).toList().equals(List.of(TFModifiers.CONCEALED_EDGE.getId())));
        var casting = slimeknights.tconstruct.library.recipe.casting.material.MaterialCastingLookup.getCastingFluid(com.diacletia.tinkerfighter.registry.TFFluids.MOLTEN_JADEITE.get());
        boolean castsJadeite = casting.getOutput().getId().equals(jadeite)
                && casting.getFluidAmount(com.diacletia.tinkerfighter.registry.TFFluids.MOLTEN_JADEITE.get()) == 100;
        boolean alloy = helper.getLevel().getRecipeManager().byKey(TinkerFighter.getResource("smeltery/alloys/molten_jadeite")).isPresent();
        report(helper, head == 825 && ribcage && insatiable && castsJadeite && alloy ? null
                : "jadeite: head " + head + ", ribcage kept " + ribcage + ", insatiable " + insatiable + ", casting " + castsJadeite + ", alloy " + alloy);
    }

    /* JEI 淬火页的展示数据 */

    @GameTest(template = TEMPLATE)
    public static void jeiQuenchingDisplays(GameTestHelper helper)
    {
        var displays = com.diacletia.tinkerfighter.compat.jei.QuenchingRecipes.build(helper.getLevel().getRecipeManager(), helper.getLevel().registryAccess());
        // 3 种锭 + 生铁部件 + 两种前体部件
        long precursorPages = displays.stream().filter(d -> d.inputs().get(0).is(TFItems.PRECURSOR_PART.get())).count();
        var hcParts = displays.stream().filter(d -> d.inputs().get(0).getItem() instanceof slimeknights.tconstruct.library.tools.part.IToolPart).findFirst();
        boolean linked = displays.stream().allMatch(d -> d.inputs().size() == d.hots().size() && d.hots().size() == d.outputs().size());
        boolean ok = displays.size() == 6 && precursorPages == 2 && linked && hcParts.isPresent()
                && hcParts.get().inputs().size() > 5 && materialOf(hcParts.get().outputs().get(0)).equals(TFMaterialIds.HIGH_CARBON_STEEL.toString());
        report(helper, ok ? null : "quenching displays: " + displays.size() + " pages, " + precursorPages + " precursor pages, linked " + linked
                + ", parts " + hcParts.map(d -> d.inputs().size()).orElse(0));
    }

    /* 冷却遮罩 */

    @GameTest(template = TEMPLATE)
    public static void cooldownOverlay(GameTestHelper helper)
    {
        net.minecraft.world.entity.player.Player player = helper.makeMockPlayer();
        ItemStack xeno = sword(TFMaterialIds.XENO_BRONZE).createStack();
        ItemStack hss = sword(TFMaterialIds.HIGH_SPEED_STEEL).createStack();
        ItemStack iron = sword(MaterialIds.iron).createStack();
        if (com.diacletia.tinkerfighter.library.TFCooldowns.overlayFraction(player, xeno) != 0)
        {
            helper.fail("no cooldown should mean no overlay");
            return;
        }
        com.diacletia.tinkerfighter.library.TFCooldowns.start(player, TFEffects.HEX_BLADE_COOLDOWN.get(),
                com.diacletia.tinkerfighter.library.TFCooldowns.hexBladeMelee(ToolStack.from(xeno)));
        com.diacletia.tinkerfighter.library.TFCooldowns.start(player, TFEffects.SWIFT_EDGE_COOLDOWN.get(), com.diacletia.tinkerfighter.library.TFCooldowns.SWIFT_EDGE_TICKS / 2);
        float hexBlade = com.diacletia.tinkerfighter.library.TFCooldowns.overlayFraction(player, xeno);
        float swiftEdge = com.diacletia.tinkerfighter.library.TFCooldowns.overlayFraction(player, hss);
        float none = com.diacletia.tinkerfighter.library.TFCooldowns.overlayFraction(player, iron);
        boolean ok = hexBlade > 0.99f && Math.abs(swiftEdge - 0.5f) < 0.01f && none == 0;
        report(helper, ok ? null : "overlay fractions: hex blade " + hexBlade + ", swift edge " + swiftEdge + ", iron " + none);
    }

    /* 硬化 */

    @GameTest(template = TEMPLATE)
    public static void hardeningSlots(GameTestHelper helper)
    {
        ToolStack iron = sword(MaterialIds.iron);
        ToolStack clay = sword(TFMaterialIds.CLAY_COATED_STEEL);
        int level = clay.getModifierLevel(TFModifiers.HARDENING.getId());
        int difference = iron.getFreeSlots(SlotType.UPGRADE) - clay.getFreeSlots(SlotType.UPGRADE);
        report(helper, level > 0 && difference == level ? null : "hardening level " + level + " should remove that many upgrade slots, removed " + difference);
    }

    /* 工具方法 */

    private static String materialOf(ItemStack stack)
    {
        return IMaterialItem.getMaterialFromStack(stack).getId().toString();
    }

    /** 匠魂的剑：剑刃 + 两个木手柄 */
    /* 黏液靴绑带（锁链 / 四种草绳 / 小麦）与魂灵木手柄：配方、部件、特性、数值 */

    @GameTest(template = TEMPLATE)
    public static void lacesMaterials(GameTestHelper helper)
    {
        Level level = helper.getLevel();
        StringBuilder errors = new StringBuilder();
        // 草绳：9 个同色黏液草丛铺满（灵浆草绳用黏血草丛）
        Object[][] ropes = {
                {"earth_grass_rope", TFItems.EARTH_GRASS_ROPE.get(), slimeknights.tconstruct.world.block.FoliageType.EARTH},
                {"sky_grass_rope", TFItems.SKY_GRASS_ROPE.get(), slimeknights.tconstruct.world.block.FoliageType.SKY},
                {"ichor_grass_rope", TFItems.ICHOR_GRASS_ROPE.get(), slimeknights.tconstruct.world.block.FoliageType.BLOOD},
                {"ender_grass_rope", TFItems.ENDER_GRASS_ROPE.get(), slimeknights.tconstruct.world.block.FoliageType.ENDER}};
        for (Object[] rope : ropes)
        {
            var recipe = level.getRecipeManager().byKey(TinkerFighter.getResource("common/materials/" + rope[0])).orElse(null);
            ItemStack grass = new ItemStack(slimeknights.tconstruct.world.TinkerWorld.slimeTallGrass.get((slimeknights.tconstruct.world.block.FoliageType) rope[2]));
            if (!(recipe instanceof net.minecraft.world.item.crafting.ShapedRecipe shaped) || shaped.getIngredients().size() != 9
                    || !shaped.getIngredients().stream().allMatch(ingredient -> ingredient.test(grass)) || !shaped.getResultItem(level.registryAccess()).is((Item) rope[1]))
            {
                errors.append("rope recipe ").append(rope[0]).append(" is not 9 x ").append(grass).append("; ");
            }
            if (level.getRecipeManager().byKey(TinkerFighter.getResource("tools/materials/" + rope[0])).isEmpty())
            {
                errors.append("missing material recipe for ").append(rope[0]).append("; ");
            }
        }
        if (level.getRecipeManager().byKey(TinkerFighter.getResource("tools/materials/wheat")).isEmpty())
        {
            errors.append("missing material recipe for wheat; ");
        }
        // 每种绑带材料只能做绑带，穿上后有对应特性
        Object[][] laces = {
                {TFMaterialIds.CHAIN, TFModifiers.GODSPEED.getId()},
                {TFMaterialIds.EARTH_GRASS_ROPE, TFModifiers.EARTH_STRIDE.getId()},
                {TFMaterialIds.SKY_GRASS_ROPE, TFModifiers.MOONWALK.getId()},
                {TFMaterialIds.ICHOR_GRASS_ROPE, TFModifiers.BACKSTEP.getId()},
                {TFMaterialIds.ENDER_GRASS_ROPE, TFModifiers.SHADOW_STEP.getId()},
                {TFMaterialIds.WHEAT, TFModifiers.WHEAT_SCENT.getId()}};
        for (Object[] lace : laces)
        {
            MaterialId material = (MaterialId) lace[0];
            if (!TinkerToolParts.laces.get().canUseMaterial(material))
            {
                errors.append(material).append(" should make laces; ");
            }
            if (!material.equals(TFMaterialIds.CHAIN) && TinkerToolParts.toolBinding.get().canUseMaterial(material))
            {
                errors.append(material).append(" should only make laces; ");
            }
            ItemStack boots = lacedBoots(material);
            if (ModifierUtil.getModifierLevel(boots, (ModifierId) lace[1]) != 1)
            {
                errors.append(material).append(" laces should give ").append(lace[1]).append(", got ").append(ToolStack.from(boots).getModifierList()).append("; ");
            }
        }
        // 锁链绑定结仍然只有截弦，不会带上神行
        ToolStack pick = ToolStack.createTool(TinkerTools.pickaxe.get(), TinkerTools.pickaxe.get().getToolDefinition(), MaterialNBT.of(MaterialVariant.of((MaterialVariantId) MaterialIds.iron),
                MaterialVariant.of((MaterialVariantId) MaterialIds.wood), MaterialVariant.of((MaterialVariantId) TFMaterialIds.CHAIN)));
        if (pick.getModifierLevel(TFModifiers.CUT_STRING.getId()) != 1 || pick.getModifierLevel(TFModifiers.GODSPEED.getId()) != 0)
        {
            errors.append("chain binding traits: ").append(pick.getModifierList()).append("; ");
        }
        // 魂灵木手柄：+15% 耐久、+10% 攻击、+5% 攻速、+15% 挖掘速度，带顺势一击；盾牌仍是借势
        var handle = MaterialRegistry.getInstance().getMaterialStats(TFMaterialIds.SOULWOOD, slimeknights.tconstruct.tools.stats.HandleMaterialStats.ID);
        if (handle.isEmpty() || !(handle.get() instanceof slimeknights.tconstruct.tools.stats.HandleMaterialStats stats)
                || !near(stats.durability(), 0.15f) || !near(stats.attackDamage(), 0.10f) || !near(stats.meleeSpeed(), 0.05f) || !near(stats.miningSpeed(), 0.15f))
        {
            errors.append("soulwood handle stats ").append(handle).append("; ");
        }
        ItemStack soulwoodSword = soulwoodHandleSword();
        if (ModifierUtil.getModifierLevel(soulwoodSword, TFModifiers.FOLLOW_THROUGH.getId()) <= 0 || ModifierUtil.getModifierLevel(soulwoodSword, TFModifiers.LEVERAGE.getId()) != 0)
        {
            errors.append("soulwood handle traits: ").append(ToolStack.from(soulwoodSword).getModifierList()).append("; ");
        }
        if (ModifierUtil.getModifierLevel(soulwoodShield(), TFModifiers.FOLLOW_THROUGH.getId()) != 0)
        {
            errors.append("soulwood shield should not have follow through; ");
        }
        report(helper, errors.isEmpty() ? null : errors.toString());
    }

    /** 指定绑带 + 大地黏液 */
    private static ItemStack lacedBoots(MaterialId laces)
    {
        Item boots = TinkerTools.slimesuit.get(ArmorItem.Type.BOOTS);
        return ToolStack.createTool(boots, ((IModifiable) boots).getToolDefinition(),
                MaterialNBT.of(MaterialVariant.of((MaterialVariantId) laces), MaterialVariant.of((MaterialVariantId) MaterialIds.earthslime))).createStack();
    }

    /** 铁刃 + 魂灵木护手 + 魂灵木手柄 */
    private static ItemStack soulwoodHandleSword()
    {
        Item item = TinkerTools.sword.get();
        return ToolStack.createTool(item, ((IModifiable) item).getToolDefinition(), MaterialNBT.of(MaterialVariant.of((MaterialVariantId) MaterialIds.iron),
                MaterialVariant.of((MaterialVariantId) TFMaterialIds.SOULWOOD), MaterialVariant.of((MaterialVariantId) TFMaterialIds.SOULWOOD))).createStack();
    }

    /* 神行：乘客穿着锁链绑带时坐骑移速 +20%（1 级），下车后移除 */

    @GameTest(template = TEMPLATE)
    public static void godspeedMount(GameTestHelper helper)
    {
        Pig mount = helper.spawn(EntityType.PIG, new BlockPos(1, 1, 1));
        Pig rider = helper.spawn(EntityType.PIG, new BlockPos(1, 2, 1));
        rider.setItemSlot(EquipmentSlot.FEET, lacedBoots(TFMaterialIds.CHAIN));
        var speed = mount.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
        double base = speed.getValue();
        rider.startRiding(mount, true);
        com.diacletia.tinkerfighter.content.modifier.GodspeedModifier.updateMount(mount);
        double riding = speed.getValue();
        rider.stopRiding();
        com.diacletia.tinkerfighter.content.modifier.GodspeedModifier.updateMount(mount);
        double after = speed.getValue();
        // 没穿靴子的乘客不加速
        rider.setItemSlot(EquipmentSlot.FEET, ItemStack.EMPTY);
        rider.startRiding(mount, true);
        com.diacletia.tinkerfighter.content.modifier.GodspeedModifier.updateMount(mount);
        double bare = speed.getValue();
        boolean ok = Math.abs(riding - base * 1.2) < 1e-6 && Math.abs(after - base) < 1e-6 && Math.abs(bare - base) < 1e-6;
        report(helper, ok ? null : String.format("mount speed base %.4f, riding %.4f (expected %.4f), after dismount %.4f, bare rider %.4f", base, riding, base * 1.2, after, bare));
    }

    /* 大地之行：疾跑 3 秒线性升到 +15%（1 级，按 1% 取整），停止疾跑立即清零 */

    @GameTest(template = TEMPLATE)
    public static void earthStrideRamp(GameTestHelper helper)
    {
        net.minecraft.world.entity.player.Player player = helper.makeMockPlayer();
        player.setItemSlot(EquipmentSlot.FEET, lacedBoots(TFMaterialIds.EARTH_GRASS_ROPE));
        var speed = player.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
        java.util.UUID id = com.diacletia.tinkerfighter.content.modifier.EarthStrideModifier.MODIFIER_ID;
        player.setSprinting(true);
        StringBuilder log = new StringBuilder();
        for (int tick = 1; tick <= 70; tick++)
        {
            com.diacletia.tinkerfighter.content.modifier.EarthStrideModifier.onPlayerTick(player);
            if (tick == 1 || tick == 30 || tick == 60 || tick == 70)
            {
                var modifier = speed.getModifier(id);
                log.append(tick).append(':').append(modifier == null ? 0 : modifier.getAmount()).append(' ');
            }
        }
        player.setSprinting(false);
        com.diacletia.tinkerfighter.content.modifier.EarthStrideModifier.onPlayerTick(player);
        boolean cleared = speed.getModifier(id) == null;
        // 1 刻 0.15 / 60 → 0；30 刻 0.075 → 0.08；60 刻起 0.15
        report(helper, log.toString().equals("1:0.0 30:0.08 60:0.15 70:0.15 ") && cleared ? null : "speed bonus by tick " + log + "cleared after stopping " + cleared);
    }

    /* 太空步 / 后撤步：按移动输入补加速度；条件不满足时不动 */

    @GameTest(template = TEMPLATE)
    public static void moonwalkAndBackstep(GameTestHelper helper)
    {
        StringBuilder errors = new StringBuilder();
        net.minecraft.world.entity.player.Player sky = helper.makeMockPlayer();
        sky.setItemSlot(EquipmentSlot.FEET, lacedBoots(TFMaterialIds.SKY_GRASS_ROPE));
        sky.setYRot(0);
        sky.zza = 1;
        // 下落：向前（+z）多 0.02 × 35%
        sky.setOnGround(false);
        sky.setDeltaMovement(0, -0.3, 0);
        boolean falling = com.diacletia.tinkerfighter.content.modifier.MoonwalkModifier.applyAirControl(sky);
        double fallingZ = sky.getDeltaMovement().z;
        // 上升中、在地面上都不加
        sky.setDeltaMovement(0, 0.3, 0);
        boolean rising = com.diacletia.tinkerfighter.content.modifier.MoonwalkModifier.applyAirControl(sky);
        sky.setOnGround(true);
        sky.setDeltaMovement(0, -0.1, 0);
        boolean grounded = com.diacletia.tinkerfighter.content.modifier.MoonwalkModifier.applyAirControl(sky);
        if (!falling || Math.abs(fallingZ - 0.02 * 0.35) > 1e-6 || rising || grounded)
        {
            errors.append(String.format("moonwalk: falling %s z %.5f (expected %.5f), rising %s, grounded %s; ", falling, fallingZ, 0.02 * 0.35, rising, grounded));
        }

        net.minecraft.world.entity.player.Player ichor = helper.makeMockPlayer();
        ichor.setItemSlot(EquipmentSlot.FEET, lacedBoots(TFMaterialIds.ICHOR_GRASS_ROPE));
        ichor.setPos(helper.absoluteVec(new net.minecraft.world.phys.Vec3(1.5, 1, 1.5)));
        ichor.setYRot(0);
        ichor.setSpeed(0.1f);
        ichor.setOnGround(true);
        ichor.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
        // 后退（-z）：多 地面加速度 × 10%
        ichor.zza = -1;
        boolean back = com.diacletia.tinkerfighter.content.modifier.BackstepModifier.applyBackstep(ichor);
        double backZ = ichor.getDeltaMovement().z;
        double expected = -com.diacletia.tinkerfighter.content.modifier.BackstepModifier.groundAcceleration(ichor) * 0.10;
        // 向前走不加
        ichor.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
        ichor.zza = 1;
        boolean forward = com.diacletia.tinkerfighter.content.modifier.BackstepModifier.applyBackstep(ichor);
        if (!back || Math.abs(backZ - expected) > 1e-6 || expected >= 0 || forward)
        {
            errors.append(String.format("backstep: back %s z %.5f (expected %.5f), forward %s; ", back, backZ, expected, forward));
        }
        report(helper, errors.isEmpty() ? null : errors.toString());
    }

    /* 影步：掉出世界底部时回到最后的落脚点，冷却 120 秒（1 级）期间不再触发 */

    @GameTest(template = TEMPLATE)
    public static void shadowStepVoid(GameTestHelper helper)
    {
        net.minecraft.world.entity.player.Player player = helper.makeMockPlayer();
        player.setItemSlot(EquipmentSlot.FEET, lacedBoots(TFMaterialIds.ENDER_GRASS_ROPE));
        net.minecraft.world.phys.Vec3 ground = helper.absoluteVec(new net.minecraft.world.phys.Vec3(1.5, 1, 1.5));
        player.setPos(ground);
        player.setOnGround(true);
        com.diacletia.tinkerfighter.content.modifier.ShadowStepModifier.onPlayerTick(player);
        // 走到边上掉下去：还在世界内不触发
        int bottom = helper.getLevel().getMinBuildHeight();
        player.setOnGround(false);
        player.setPos(ground.x + 3, bottom + 5, ground.z);
        boolean above = com.diacletia.tinkerfighter.content.modifier.ShadowStepModifier.onPlayerTick(player);
        player.setPos(ground.x + 3, bottom - 1, ground.z);
        player.setDeltaMovement(0, -2, 0);
        player.fallDistance = 80;
        boolean rescued = com.diacletia.tinkerfighter.content.modifier.ShadowStepModifier.onPlayerTick(player);
        boolean back = player.position().distanceTo(ground) < 1e-6 && player.getDeltaMovement().lengthSqr() == 0 && player.fallDistance == 0;
        int cooldown = com.diacletia.tinkerfighter.library.TFCooldowns.remaining(player, TFEffects.SHADOW_STEP_COOLDOWN.get());
        // 冷却中再掉一次：不救
        player.setOnGround(false);
        player.setPos(ground.x, bottom - 1, ground.z);
        boolean again = com.diacletia.tinkerfighter.content.modifier.ShadowStepModifier.onPlayerTick(player);
        boolean ok = !above && rescued && back && cooldown == 120 * 20 && !again;
        report(helper, ok ? null : "above " + above + ", rescued " + rescued + " at " + player.position() + " (back " + back + "), cooldown " + cooldown + ", again " + again);
    }

    /* 麦香：手持小麦时，牛被吸引的范围从 10 格变成 14 格（1 级）；不拿食物、没穿靴子都不变 */

    @GameTest(template = TEMPLATE)
    public static void wheatScentTempt(GameTestHelper helper)
    {
        net.minecraft.world.entity.animal.Cow cow = helper.spawn(EntityType.COW, new BlockPos(1, 1, 1));
        net.minecraft.world.entity.player.Player player = helper.makeMockPlayer();
        net.minecraft.world.entity.ai.targeting.TargetingConditions tempt = net.minecraft.world.entity.ai.targeting.TargetingConditions.forNonCombat().range(10).ignoreLineOfSight();
        player.setPos(cow.getX() + 12.5, cow.getY(), cow.getZ());
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(net.minecraft.world.item.Items.WHEAT));
        boolean bare = tempt.test(cow, player);
        player.setItemSlot(EquipmentSlot.FEET, lacedBoots(TFMaterialIds.WHEAT));
        boolean scented = tempt.test(cow, player);
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(net.minecraft.world.item.Items.CARROT));
        boolean wrongFood = tempt.test(cow, player);
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(net.minecraft.world.item.Items.WHEAT));
        player.setPos(cow.getX() + 14.5, cow.getY(), cow.getZ());
        boolean tooFar = tempt.test(cow, player);
        report(helper, !bare && scented && !wrongFood && !tooFar ? null : "12.5 blocks: no boots " + bare + ", wheat " + scented + ", carrot " + wrongFood + "; 14.5 blocks: " + tooFar);
    }

    /*
     * 顺势一击（2 级，门槛 50% 蓄力）：从没有此特性的物品切过来后的第一击按满蓄力算并进入冷却；
     * 第二击、从另一把带此特性的工具切过来、冷却中、蓄力不够都不算，且第一击不论成没成都用掉这次机会；
     * 本来就满蓄力时不进冷却；同一刻先切换再攻击也算切换
     */

    @GameTest(template = TEMPLATE)
    public static void followThroughRules(GameTestHelper helper)
    {
        net.minecraft.world.entity.player.Player player = helper.makeMockPlayer();
        ItemStack sword = soulwoodHandleSword();
        ItemStack otherTraitSword = soulwoodHandleSword();
        ItemStack iron = new ItemStack(net.minecraft.world.item.Items.IRON_SWORD);
        int level = ModifierUtil.getModifierLevel(sword, TFModifiers.FOLLOW_THROUGH.getId());
        holdMainHand(player, sword);
        int delay = net.minecraft.util.Mth.ceil(player.getCurrentItemAttackStrengthDelay());
        int partial = Math.round(delay * 0.6f);
        int low = Math.round(delay * 0.3f);
        com.diacletia.tinkerfighter.content.effect.CooldownEffect cooldown = TFEffects.FOLLOW_THROUGH_COOLDOWN.get();
        StringBuilder log = new StringBuilder();
        // 1. 空手切过来，60%：满蓄力，进入冷却（红线：切过来后显示在 50%，打出后消失）
        followThroughSwitch(player, ItemStack.EMPTY, sword);
        float lineArmed = com.diacletia.tinkerfighter.content.modifier.FollowThroughModifier.indicatorThreshold(player);
        log.append(followThroughAttack(player, partial)).append(' ');
        float lineUsed = com.diacletia.tinkerfighter.content.modifier.FollowThroughModifier.indicatorThreshold(player);
        int length = com.diacletia.tinkerfighter.library.TFCooldowns.remaining(player, cooldown);
        player.removeEffect(cooldown);
        // 2. 接着再打一下：不算
        log.append(followThroughAttack(player, partial)).append(' ');
        // 3. 从铁剑切过来：算
        followThroughSwitch(player, iron, sword);
        log.append(followThroughAttack(player, partial)).append(' ');
        player.removeEffect(cooldown);
        // 4. 从另一把带此特性的剑切过来：不算
        followThroughSwitch(player, otherTraitSword, sword);
        log.append(followThroughAttack(player, partial)).append(' ');
        // 5. 冷却中切过来：不算，而且用掉了（冷却中不显示红线）
        com.diacletia.tinkerfighter.library.TFCooldowns.start(player, cooldown, 40);
        followThroughSwitch(player, ItemStack.EMPTY, sword);
        float lineCooling = com.diacletia.tinkerfighter.content.modifier.FollowThroughModifier.indicatorThreshold(player);
        log.append(followThroughAttack(player, partial)).append(' ');
        player.removeEffect(cooldown);
        log.append(followThroughAttack(player, partial)).append(' ');
        // 6. 蓄力 30% 不够：不算，而且用掉了
        followThroughSwitch(player, ItemStack.EMPTY, sword);
        log.append(followThroughAttack(player, low)).append(' ');
        log.append(followThroughAttack(player, partial)).append(' ');
        // 7. 本来就满蓄力：满蓄力，不进冷却
        followThroughSwitch(player, ItemStack.EMPTY, sword);
        log.append(followThroughAttack(player, delay)).append(' ');
        // 8. 同一刻先切换再攻击（tick 结束还没记下切换）：算；之后的 tick 结束不会再补一次
        holdMainHand(player, ItemStack.EMPTY);
        com.diacletia.tinkerfighter.content.modifier.FollowThroughModifier.onPlayerTickEnd(player);
        holdMainHand(player, sword);
        log.append(followThroughAttack(player, partial)).append(' ');
        player.removeEffect(cooldown);
        com.diacletia.tinkerfighter.content.modifier.FollowThroughModifier.onPlayerTickEnd(player);
        log.append(followThroughAttack(player, partial)).append(' ');
        String expected = "Fc - Fc - -c - - - F Fc - ";
        boolean lines = lineArmed == 0.5f && lineUsed < 0 && lineCooling < 0;
        boolean ok = level == 2 && length == com.diacletia.tinkerfighter.content.modifier.FollowThroughModifier.COOLDOWN_TICKS && expected.contentEquals(log) && lines;
        report(helper, ok ? null : "level " + level + ", cooldown " + length + ", got \"" + log + "\", expected \"" + expected + "\""
                + ", red line armed " + lineArmed + " / after hit " + lineUsed + " / cooling " + lineCooling);
    }

    /** 主手拿 from 过一刻，再换成 to 过一刻（模拟玩家不会自己 tick） */
    private static void followThroughSwitch(net.minecraft.world.entity.player.Player player, ItemStack from, ItemStack to)
    {
        holdMainHand(player, from);
        com.diacletia.tinkerfighter.content.modifier.FollowThroughModifier.onPlayerTickEnd(player);
        holdMainHand(player, to);
        com.diacletia.tinkerfighter.content.modifier.FollowThroughModifier.onPlayerTickEnd(player);
    }

    /** 把攻击计时设成 ticker，走一次顺势一击的攻击判定；返回 F = 满蓄力 / - = 不满，后跟 c = 冷却中 */
    private static String followThroughAttack(net.minecraft.world.entity.player.Player player, int ticker)
    {
        com.diacletia.tinkerfighter.content.modifier.LeverageModifier.setAttackStrengthTicker(player, ticker);
        com.diacletia.tinkerfighter.content.modifier.FollowThroughModifier.onAttack(player);
        return (player.getAttackStrengthScale(0.5f) >= 1 ? "F" : "-")
                + (com.diacletia.tinkerfighter.library.TFCooldowns.isReady(player, TFEffects.FOLLOW_THROUGH_COOLDOWN.get()) ? "" : "c");
    }

    /* 顺势一击走真实攻击：切换后首击 60% 蓄力的伤害和满蓄力相同，之后的 60% 明显更低 */

    @GameTest(template = TEMPLATE)
    public static void followThroughRealHit(GameTestHelper helper)
    {
        net.minecraft.world.entity.player.Player player = helper.makeMockPlayer();
        ItemStack sword = soulwoodHandleSword();
        followThroughSwitch(player, ItemStack.EMPTY, sword);
        int delay = net.minecraft.util.Mth.ceil(player.getCurrentItemAttackStrengthDelay());
        int partial = Math.round(delay * 0.6f);
        float first = followThroughStrike(helper, player, partial);
        boolean cooling = !com.diacletia.tinkerfighter.library.TFCooldowns.isReady(player, TFEffects.FOLLOW_THROUGH_COOLDOWN.get());
        player.removeEffect(TFEffects.FOLLOW_THROUGH_COOLDOWN.get());
        float second = followThroughStrike(helper, player, partial);
        float full = followThroughStrike(helper, player, delay);
        boolean ok = second > 0 && second < full - 0.5f && Math.abs(first - full) < 0.01f && cooling;
        report(helper, ok ? null : "first hit at 60%: " + first + ", second hit at 60%: " + second + ", full charge: " + full + ", cooldown started " + cooling);
    }

    /** 攻击计时设成 ticker，用主手物品真实攻击一只新生成的僵尸，返回它掉的血（之后移除，免得被后面的横扫打到） */
    private static float followThroughStrike(GameTestHelper helper, net.minecraft.world.entity.player.Player player, int ticker)
    {
        net.minecraft.world.entity.monster.Zombie target = helper.spawn(EntityType.ZOMBIE, new BlockPos(1, 1, 1));
        com.diacletia.tinkerfighter.content.modifier.LeverageModifier.setAttackStrengthTicker(player, ticker);
        player.attack(target);
        float lost = target.getMaxHealth() - target.getHealth();
        target.discard();
        return lost;
    }

    /* 咒术护身：脱战后补满伤害吸收；虚空伤害重新开始脱战计时，不会再补（否则掉进虚空死不了） */

    @GameTest(template = TEMPLATE)
    public static void hexWardVoid(GameTestHelper helper)
    {
        net.minecraft.world.entity.player.Player player = helper.makeMockPlayer();
        Item chestplate = TinkerTools.plateArmor.get(ArmorItem.Type.CHESTPLATE);
        player.setItemSlot(EquipmentSlot.CHEST, ToolStack.createTool(chestplate, ((IModifiable) chestplate).getToolDefinition(),
                MaterialNBT.of(MaterialVariant.of((MaterialVariantId) TFMaterialIds.XENO_BRONZE), MaterialVariant.of((MaterialVariantId) MaterialIds.iron))).createStack());
        // 很久没打架
        player.getPersistentData().putLong("tinkerfighter.last_combat", helper.getLevel().getGameTime() - 100000);
        net.minecraftforge.event.TickEvent.PlayerTickEvent tick = new net.minecraftforge.event.TickEvent.PlayerTickEvent(net.minecraftforge.event.TickEvent.Phase.END, player);
        com.diacletia.tinkerfighter.event.TFCombatEvents.onPlayerTick(tick);
        float charged = player.getAbsorptionAmount();
        player.hurt(player.damageSources().fellOutOfWorld(), 4);
        float hit = player.getAbsorptionAmount();
        com.diacletia.tinkerfighter.event.TFCombatEvents.onPlayerTick(tick);
        float after = player.getAbsorptionAmount();
        boolean recharging = !com.diacletia.tinkerfighter.library.TFCooldowns.isReady(player, TFEffects.HEX_WARD_RECHARGE.get());
        boolean ok = charged == 4 && hit < charged && after == hit && recharging;
        report(helper, ok ? null : "absorption out of combat " + charged + ", after void damage " + hit + ", next check " + after + ", recharge shown " + recharging);
    }

    /*
     * 咒术护身的恢复倒计时：可以补满时受到任何伤害都先补满、吃掉这次伤害、开始倒计时；
     * 倒计时中，战斗和虚空伤害重新开始倒计时，其他环境伤害不续上
     */

    @GameTest(template = TEMPLATE)
    public static void hexWardDamageTypes(GameTestHelper helper)
    {
        net.minecraft.world.entity.player.Player attacker = helper.makeMockPlayer();
        java.util.Map<String, java.util.function.Function<net.minecraft.world.entity.player.Player, net.minecraft.world.damagesource.DamageSource>> sources = new java.util.LinkedHashMap<>();
        sources.put("lava", p -> p.damageSources().lava());
        sources.put("drown", p -> p.damageSources().drown());
        sources.put("in_fire", p -> p.damageSources().inFire());
        sources.put("on_fire", p -> p.damageSources().onFire());
        sources.put("hot_floor", p -> p.damageSources().hotFloor());
        sources.put("in_wall", p -> p.damageSources().inWall());
        sources.put("freeze", p -> p.damageSources().freeze());
        sources.put("starve", p -> p.damageSources().starve());
        sources.put("cactus", p -> p.damageSources().cactus());
        sources.put("fall", p -> p.damageSources().fall());
        sources.put("wither", p -> p.damageSources().wither());
        sources.put("border", p -> p.damageSources().outOfBorder());
        sources.put("void", p -> p.damageSources().fellOutOfWorld());
        sources.put("player", p -> p.damageSources().playerAttack(attacker));
        StringBuilder log = new StringBuilder();
        sources.forEach((name, source) -> log.append(name).append(':').append(hexWardCase(helper, source, true)).append('/').append(hexWardCase(helper, source, false)).append(' '));
        String expected = "lava:S/K drown:S/K in_fire:S/K on_fire:S/K hot_floor:S/K in_wall:S/K freeze:S/K starve:S/K cactus:S/K fall:S/K wither:S/K border:S/K void:S/S player:S/S ";
        report(helper, expected.contentEquals(log) ? null : "got \"" + log + "\", expected \"" + expected + "\"");
    }

    /**
     * 新的模拟玩家穿异晶铜胸甲（咒术护身 1 级，伤害吸收 0，倒计时 380 刻）：ready = 很久没打架，否则倒计时还剩 280 刻。
     * 受到 4 点伤害后返回 S = 倒计时重新开始 / K = 倒计时没变；ready 时掉了血（没先补满）再加 "!"
     */
    private static String hexWardCase(GameTestHelper helper, java.util.function.Function<net.minecraft.world.entity.player.Player, net.minecraft.world.damagesource.DamageSource> source, boolean ready)
    {
        net.minecraft.world.entity.player.Player player = helper.makeMockPlayer();
        Item chestplate = TinkerTools.plateArmor.get(ArmorItem.Type.CHESTPLATE);
        player.setItemSlot(EquipmentSlot.CHEST, ToolStack.createTool(chestplate, ((IModifiable) chestplate).getToolDefinition(),
                MaterialNBT.of(MaterialVariant.of((MaterialVariantId) TFMaterialIds.XENO_BRONZE), MaterialVariant.of((MaterialVariantId) MaterialIds.iron))).createStack());
        long now = helper.getLevel().getGameTime();
        long start = ready ? now - 100000 : now - 100;
        player.getPersistentData().putLong("tinkerfighter.last_combat", start);
        player.hurt(source.apply(player), 4);
        long last = player.getPersistentData().getLong("tinkerfighter.last_combat");
        String tag = last == now ? "S" : last == start ? "K" : "?";
        return ready && player.getHealth() < player.getMaxHealth() ? tag + "!" : tag;
    }

    /*
     * 奶酪部件：匠魂奶酪的弓弦、绑带换成本模组的开胃；吃掉时随机移除的候选里多了咒刃、迅刃、顺势一击的冷却，
     * 不包括咒术护身和其他冷却；牛奶、直接吃奶酪都移除不了这些冷却
     */

    @GameTest(template = TEMPLATE)
    public static void cheeseSavory(GameTestHelper helper)
    {
        IMaterialRegistry registry = MaterialRegistry.getInstance();
        StringBuilder errors = new StringBuilder();
        for (slimeknights.tconstruct.library.materials.stats.MaterialStatsId stat : List.of(
                slimeknights.tconstruct.tools.stats.StatlessMaterialStats.BOWSTRING.getIdentifier(), slimeknights.tconstruct.tools.stats.RepairStats.LACES.getId()))
        {
            List<slimeknights.tconstruct.library.modifiers.ModifierEntry> traits = registry.getTraits(MaterialIds.cheese, stat);
            boolean ours = traits.stream().anyMatch(entry -> entry.getId().equals(TFModifiers.SAVORY));
            boolean tinkers = traits.stream().anyMatch(entry -> entry.getId().equals(slimeknights.tconstruct.tools.data.ModifierIds.savory));
            if (!ours || tinkers)
            {
                errors.append(stat).append(" traits ").append(traits).append("; ");
            }
        }
        ToolStack boots = ToolStack.from(lacedBoots(MaterialIds.cheese));
        if (boots.getModifierLevel(TFModifiers.SAVORY) != 1)
        {
            errors.append("cheese laced boots modifiers ").append(boots.getModifierList()).append("; ");
        }
        // 每种情况只挂一个效果，吃一口看它还在不在
        net.minecraft.world.effect.MobEffect[] effects = {
                TFEffects.HEX_BLADE_COOLDOWN.get(), TFEffects.HEX_BLADE_RANGED_COOLDOWN.get(), TFEffects.SWIFT_EDGE_COOLDOWN.get(), TFEffects.FOLLOW_THROUGH_COOLDOWN.get(),
                net.minecraft.world.effect.MobEffects.POISON, TFEffects.HEX_WARD_RECHARGE.get(), TFEffects.LEVERAGE_COOLDOWN.get(), TFEffects.SHADOW_STEP_COOLDOWN.get()};
        boolean[] removable = {true, true, true, true, true, false, false, false};
        for (int i = 0; i < effects.length; i++)
        {
            net.minecraft.world.entity.player.Player player = helper.makeMockPlayer();
            player.addEffect(new net.minecraft.world.effect.MobEffectInstance(effects[i], 200));
            for (slimeknights.tconstruct.library.modifiers.ModifierEntry entry : boots.getModifierList())
            {
                entry.getHook(slimeknights.tconstruct.library.modifiers.ModifierHooks.EDIBLE_EFFECT).onToolEaten(boots, entry, player, EquipmentSlot.FEET, 1, 0.4f, new java.util.ArrayList<>());
            }
            if (player.hasEffect(effects[i]) == removable[i])
            {
                errors.append("eating cheese boots with ").append(effects[i].getDescriptionId()).append(removable[i] ? " kept it; " : " removed it; ");
            }
        }
        // 牛奶和直接吃奶酪：武器冷却都还在
        net.minecraft.world.entity.player.Player milk = helper.makeMockPlayer();
        milk.addEffect(new net.minecraft.world.effect.MobEffectInstance(TFEffects.SWIFT_EDGE_COOLDOWN.get(), 200));
        milk.curePotionEffects(new ItemStack(net.minecraft.world.item.Items.MILK_BUCKET));
        slimeknights.tconstruct.shared.item.CheeseItem.removeRandomEffect(milk);
        if (!milk.hasEffect(TFEffects.SWIFT_EDGE_COOLDOWN.get()))
        {
            errors.append("milk or plain cheese removed the swift edge cooldown; ");
        }
        report(helper, errors.isEmpty() ? null : errors.toString());
    }

    /*
     * 矿床提炼：熔化的主产物、副产物（熔铸炉）和最低温度，水洗（铸造盆浇水），焙烧；
     * 有了锡锭以后，匠魂的青铜合金配方和青铜材料自动启用
     */

    @GameTest(template = TEMPLATE)
    public static void oreProcessing(GameTestHelper helper)
    {
        net.minecraft.server.level.ServerLevel level = helper.getLevel();
        StringBuilder melting = new StringBuilder();
        for (net.minecraft.world.level.ItemLike input : List.of(TFOres.RAW_LEAD_ZINC, TFOres.LEAD_CONCENTRATE, TFOres.WASHED_HEAVY_SAND,
                TFOres.RAW_NICKEL_LATERITE, TFOres.NICKEL_CONCENTRATE, TFOres.LEAD_ZINC_RED_SANDSTONE_ORE))
        {
            ItemStack stack = new ItemStack(input);
            melting.append(net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(stack.getItem()).getPath()).append('=');
            for (var recipe : level.getRecipeManager().getAllRecipesFor(TinkerRecipeTypes.MELTING.get()))
            {
                if (recipe instanceof slimeknights.tconstruct.library.recipe.melting.MeltingRecipe meltingRecipe && meltingRecipe.getInput().test(stack))
                {
                    StringBuilder fluids = new StringBuilder();
                    for (List<net.minecraftforge.fluids.FluidStack> output : meltingRecipe.getOutputWithByproducts())
                    {
                        net.minecraftforge.fluids.FluidStack fluid = output.get(0);
                        fluids.append(fluids.isEmpty() ? "" : "+").append(net.minecraftforge.registries.ForgeRegistries.FLUIDS.getKey(fluid.getFluid()).getPath()).append(fluid.getAmount());
                    }
                    melting.append(fluids).append('@').append(meltingRecipe.getTemperature());
                }
            }
            melting.append(' ');
        }
        String expectedMelting = "raw_lead_zinc=molten_zinc90+molten_lead30@420 lead_concentrate=molten_lead30@330 washed_heavy_sand=molten_tin60+molten_iron10@800 "
                + "raw_nickel_laterite=molten_iron90+molten_nickel30@950 nickel_concentrate=molten_nickel30@950 lead_zinc_red_sandstone_ore=molten_zinc90+molten_lead30@420 ";
        StringBuilder errors = new StringBuilder();
        if (!expectedMelting.contentEquals(melting))
        {
            errors.append("melting \"").append(melting).append("\"; ");
        }
        // 水洗：铸造盆里放矿料、浇水
        String[][] washing = {{"raw_lead_zinc", "lead_concentrate"}, {"tin_heavy_sand", "washed_heavy_sand"}, {"roasted_laterite", "nickel_concentrate"}};
        for (String[] pair : washing)
        {
            ItemStack input = new ItemStack(net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(TinkerFighter.getResource(pair[0])));
            ICastingContainer inv = container(input, net.minecraft.world.level.material.Fluids.WATER);
            String result = level.getRecipeManager().getRecipeFor(TinkerRecipeTypes.CASTING_BASIN.get(), inv, level)
                    .map(recipe -> net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(recipe.assemble(inv, level.registryAccess()).getItem()).getPath()
                            + "/" + recipe.getFluidAmount(inv) + "/" + recipe.isConsumed(inv)).orElse("none");
            if (!result.equals(pair[1] + "/250/true"))
            {
                errors.append("washing ").append(pair[0]).append(" -> ").append(result).append("; ");
            }
        }
        // 焙烧：熔炉 200 刻、高炉 100 刻
        for (RecipeType<? extends net.minecraft.world.item.crafting.AbstractCookingRecipe> type : List.of(RecipeType.SMELTING, RecipeType.BLASTING))
        {
            SimpleContainer furnace = new SimpleContainer(new ItemStack(TFOres.RAW_NICKEL_LATERITE));
            var recipe = level.getRecipeManager().getRecipeFor(type, furnace, level);
            if (recipe.isEmpty() || !recipe.get().getResultItem(level.registryAccess()).is(TFOres.ROASTED_LATERITE.get())
                    || recipe.get().getCookingTime() != (type == RecipeType.SMELTING ? 200 : 100))
            {
                errors.append("roasting ").append(type).append("; ");
            }
        }
        // 匠魂的青铜合金与青铜材料
        boolean tinTagged = new ItemStack(TFOres.TIN.getIngot()).is(net.minecraft.tags.ItemTags.create(new net.minecraft.resources.ResourceLocation("forge", "ingots/tin")));
        boolean bronzeAlloy = level.getRecipeManager().byKey(new net.minecraft.resources.ResourceLocation("tconstruct", "smeltery/alloys/molten_bronze")).isPresent();
        boolean bronzeMaterial = MaterialRegistry.getInstance().getMaterial(MaterialIds.bronze) != slimeknights.tconstruct.library.materials.definition.IMaterial.UNKNOWN;
        if (!tinTagged || !bronzeAlloy || !bronzeMaterial)
        {
            errors.append("tin tag ").append(tinTagged).append(", bronze alloy ").append(bronzeAlloy).append(", bronze material ").append(bronzeMaterial).append("; ");
        }
        report(helper, errors.isEmpty() ? null : errors.toString());
    }

    /* 矿层特征（水平矿层模式）：只替换砂岩，不碰上面的沙子 */

    @GameTest(template = TEMPLATE)
    public static void depositLayer(GameTestHelper helper)
    {
        net.minecraft.server.level.ServerLevel level = helper.getLevel();
        BlockPos origin = helper.absolutePos(new BlockPos(1, 3, 1));
        int reach = 13;
        for (int dx = -reach; dx <= reach; dx++)
        {
            for (int dz = -reach; dz <= reach; dz++)
            {
                level.setBlock(origin.offset(dx, 0, dz), Blocks.SANDSTONE.defaultBlockState(), 2);
                level.setBlock(origin.offset(dx, 1, dz), Blocks.SAND.defaultBlockState(), 2);
            }
        }
        net.minecraft.world.level.block.state.BlockState ore = TFOres.LEAD_ZINC_SANDSTONE_ORE.get().defaultBlockState();
        var config = new com.diacletia.tinkerfighter.world.DepositConfiguration("lead_zinc", com.diacletia.tinkerfighter.world.DepositConfiguration.Mode.LAYER,
                0, 0, 2, 1.0f, List.of(net.minecraft.world.level.levelgen.feature.configurations.OreConfiguration.target(
                        new net.minecraft.world.level.levelgen.structure.templatesystem.BlockMatchTest(Blocks.SANDSTONE), ore)), Optional.empty());
        boolean placed = com.diacletia.tinkerfighter.registry.TFWorldgen.DEPOSIT.get().place(config, level, level.getChunkSource().getGenerator(),
                net.minecraft.util.RandomSource.create(42), origin);
        int ores = 0;
        int strayOres = 0;
        for (int dx = -reach; dx <= reach; dx++)
        {
            for (int dz = -reach; dz <= reach; dz++)
            {
                for (int dy = -2; dy <= 1; dy++)
                {
                    if (level.getBlockState(origin.offset(dx, dy, dz)).is(ore.getBlock()))
                    {
                        if (dy == 0)
                        {
                            ores++;
                        }
                        else
                        {
                            strayOres++;
                        }
                    }
                }
                level.setBlock(origin.offset(dx, 0, dz), Blocks.AIR.defaultBlockState(), 2);
                level.setBlock(origin.offset(dx, 1, dz), Blocks.AIR.defaultBlockState(), 2);
            }
        }
        report(helper, placed && ores >= 6 && strayOres == 0 ? null : "placed " + placed + ", ores in sandstone " + ores + ", outside sandstone " + strayOres);
    }

    /*
     * 树脂采集器的活树判断：普通云杉、2×2 大云杉、斜着长的金合欢都算；没有土壤、只有玩家放置的树叶、树干太矮都不算；
     * 只能装在树根起第 1、2 层的去皮树干上
     */

    @GameTest(template = TEMPLATE)
    public static void resinTreeScan(GameTestHelper helper)
    {
        net.minecraft.server.level.ServerLevel level = helper.getLevel();
        BlockPos base = helper.absolutePos(new BlockPos(1, 3, 1));
        StringBuilder log = new StringBuilder();
        Object[][] cases = {
                {"spruce", false, false, 5, Blocks.DIRT},
                {"big_spruce", true, false, 5, Blocks.PODZOL},
                {"on_stone", false, false, 5, Blocks.STONE},
                {"placed_leaves", false, true, 5, Blocks.DIRT},
                {"short", false, false, 3, Blocks.DIRT}};
        for (Object[] c : cases)
        {
            buildSpruce(level, base, (boolean) c[1], (boolean) c[2], (int) c[3], (Block) c[4]);
            var scan = com.diacletia.tinkerfighter.content.block.ResinTrees.scan(level, base);
            log.append(c[0]).append('=').append(scan.state()).append(scan.big() ? "/big" : "").append(' ');
            clearArea(level, base, 4, 8);
        }
        // 金合欢：树干逐层斜着长
        BlockPos[] acaciaTrunk = {base, base.above(), base.offset(1, 2, 1), base.offset(1, 3, 1)};
        level.setBlock(base.below(), Blocks.GRASS_BLOCK.defaultBlockState(), 2);
        level.setBlock(base, Blocks.STRIPPED_ACACIA_LOG.defaultBlockState(), 2);
        for (int i = 1; i < acaciaTrunk.length; i++)
        {
            level.setBlock(acaciaTrunk[i], Blocks.ACACIA_LOG.defaultBlockState(), 2);
        }
        BlockPos top = acaciaTrunk[3];
        BlockState acaciaLeaf = Blocks.ACACIA_LEAVES.defaultBlockState().setValue(net.minecraft.world.level.block.LeavesBlock.DISTANCE, 1);
        for (BlockPos leaf : new BlockPos[] {top.north(), top.south(), top.east(), top.west(), top.above(), top.above().north(), top.above().south(), top.above().east(), top.above().west()})
        {
            level.setBlock(leaf, acaciaLeaf, 2);
        }
        var acacia = com.diacletia.tinkerfighter.content.block.ResinTrees.scan(level, base);
        log.append("acacia=").append(acacia.state()).append(acacia.species() == com.diacletia.tinkerfighter.content.block.ResinTrees.Species.ACACIA ? "" : "?").append(' ');
        clearArea(level, base, 4, 8);
        // 安装位置：第 1、2 层可以，第 3 层不行；没去皮不行
        buildSpruce(level, base, false, false, 5, Blocks.DIRT);
        level.setBlock(base.above(), Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState(), 2);
        level.setBlock(base.above(2), Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState(), 2);
        log.append("install=").append(com.diacletia.tinkerfighter.content.block.ResinTrees.canInstallOn(level, base))
                .append(com.diacletia.tinkerfighter.content.block.ResinTrees.canInstallOn(level, base.above()))
                .append(com.diacletia.tinkerfighter.content.block.ResinTrees.canInstallOn(level, base.above(2)))
                .append(com.diacletia.tinkerfighter.content.block.ResinTrees.canInstallOn(level, base.above(3)));
        clearArea(level, base, 4, 8);
        String expected = "spruce=VALID big_spruce=VALID/big on_stone=INVALID placed_leaves=INVALID short=INVALID acacia=VALID install=truetruefalsefalse";
        report(helper, expected.contentEquals(log) ? null : "got \"" + log + "\", expected \"" + expected + "\"");
    }

    /* 树脂采集器实际运行：10 秒后正下方的焦黑燃料量器收到 5mB 松脂；没有容器的采集器显示"缺少容器" */

    @GameTest(template = TEMPLATE, batch = "resin_collector", timeoutTicks = 400)
    public static void resinCollectorRuns(GameTestHelper helper)
    {
        net.minecraft.server.level.ServerLevel level = helper.getLevel();
        BlockPos base = helper.absolutePos(new BlockPos(3, 3, 3));
        BlockPos lonely = helper.absolutePos(new BlockPos(10, 3, 3));
        // 测试结构放在地下（y ≈ -57），模板只有 1×1×1，两棵树都搭在模板外：附近有天然岩浆时会流进来冲掉采集器，先把周围的流体封成石头
        sealFluids(level, base, 7);
        sealFluids(level, lonely, 7);
        // 生产进度按树根位置存进世界数据：上次在同一位置没跑完的测试会留下进度，先清掉
        var trees = com.diacletia.tinkerfighter.content.block.ResinTreeData.get(level);
        for (BlockPos site : List.of(base, lonely))
        {
            for (int dy = -1; dy <= 1; dy++)
            {
                trees.invalidate(site.above(dy).asLong(), level.getGameTime());
            }
        }
        buildSpruce(level, base, false, false, 5, Blocks.DIRT);
        buildSpruce(level, lonely, false, false, 5, Blocks.DIRT);
        Block gauge = net.minecraftforge.registries.ForgeRegistries.BLOCKS.getValue(new net.minecraft.resources.ResourceLocation("tconstruct", "seared_fuel_gauge"));
        BlockPos collector = base.west();
        BlockPos lonelyCollector = lonely.west();
        level.setBlock(collector.below(), gauge.defaultBlockState(), 3);
        BlockState tap = com.diacletia.tinkerfighter.registry.TFBlocks.RESIN_COLLECTOR.get().defaultBlockState()
                .setValue(com.diacletia.tinkerfighter.content.block.ResinCollectorBlock.FACING, net.minecraft.core.Direction.EAST);
        level.setBlock(collector, tap, 3);
        level.setBlock(lonelyCollector, tap, 3);
        helper.runAfterDelay(250, () -> {
            var tank = level.getBlockEntity(collector.below()).getCapability(net.minecraftforge.common.capabilities.ForgeCapabilities.FLUID_HANDLER, net.minecraft.core.Direction.UP).resolve().orElseThrow();
            net.minecraftforge.fluids.FluidStack fluid = tank.getFluidInTank(0);
            if (!(level.getBlockEntity(collector) instanceof com.diacletia.tinkerfighter.content.block.ResinCollectorBlockEntity tapEntity)
                    || !(level.getBlockEntity(lonelyCollector) instanceof com.diacletia.tinkerfighter.content.block.ResinCollectorBlockEntity lonelyEntity))
            {
                helper.fail("collector " + level.getBlockState(collector) + " / " + level.getBlockEntity(collector) + " behind " + level.getBlockState(base)
                        + "; lonely " + level.getBlockState(lonelyCollector) + " / " + level.getBlockEntity(lonelyCollector) + " behind " + level.getBlockState(lonely)
                        + "; positions " + collector + " " + lonelyCollector);
                return;
            }
            var status = tapEntity.status();
            var lonelyStatus = lonelyEntity.status();
            boolean ok = fluid.getFluid() == TFFluids.PINE_RESIN.get() && fluid.getAmount() == 5
                    && status == com.diacletia.tinkerfighter.content.block.ResinCollectorBlockEntity.Status.COLLECTING
                    && lonelyStatus == com.diacletia.tinkerfighter.content.block.ResinCollectorBlockEntity.Status.NO_CONTAINER;
            level.setBlock(collector, Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(lonelyCollector, Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(collector.below(), Blocks.AIR.defaultBlockState(), 3);
            clearArea(level, base, 4, 8);
            clearArea(level, lonely, 4, 8);
            report(helper, ok ? null : "gauge holds " + fluid.getAmount() + " mB of " + net.minecraftforge.registries.ForgeRegistries.FLUIDS.getKey(fluid.getFluid())
                    + ", status " + status + ", collector without container " + lonelyStatus);
        });
    }

    /**
     * 一棵云杉：soil 上 height 层树干（最底层去皮），树冠是贴着最上面两层树干的一圈树叶加顶上一块；
     * big = 2×2 四柱。树叶 distance = 1，不会在测试期间腐烂
     */
    private static void buildSpruce(net.minecraft.server.level.ServerLevel level, BlockPos base, boolean big, boolean persistentLeaves, int height, Block soil)
    {
        List<BlockPos> columns = big ? List.of(base, base.east(), base.south(), base.south().east()) : List.of(base);
        BlockState leaf = Blocks.SPRUCE_LEAVES.defaultBlockState().setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT, persistentLeaves)
                .setValue(net.minecraft.world.level.block.LeavesBlock.DISTANCE, 1);
        for (BlockPos column : columns)
        {
            level.setBlock(column.below(), soil.defaultBlockState(), 2);
            for (int y = 0; y < height; y++)
            {
                level.setBlock(column.above(y), (y == 0 ? Blocks.STRIPPED_SPRUCE_LOG : Blocks.SPRUCE_LOG).defaultBlockState(), 2);
            }
        }
        for (BlockPos column : columns)
        {
            for (int y = Math.max(1, height - 2); y < height; y++)
            {
                for (net.minecraft.core.Direction side : net.minecraft.core.Direction.Plane.HORIZONTAL)
                {
                    BlockPos pos = column.above(y).relative(side);
                    if (!columns.contains(pos.below(y)))
                    {
                        level.setBlock(pos, leaf, 2);
                    }
                }
            }
            level.setBlock(column.above(height), leaf, 2);
        }
    }

    /** 把 base 周围 ±radius（竖直方向 -3 ~ +10）的流体方块（岩浆、水）换成石头 */
    private static void sealFluids(net.minecraft.server.level.ServerLevel level, BlockPos base, int radius)
    {
        for (BlockPos pos : BlockPos.betweenClosed(base.offset(-radius, -3, -radius), base.offset(radius, 10, radius)))
        {
            if (!level.getFluidState(pos).isEmpty())
            {
                level.setBlock(pos, Blocks.STONE.defaultBlockState(), 2);
            }
        }
    }

    /** 清掉 base 周围 ±radius、从 base 下一格到 height 格高的方块 */
    private static void clearArea(net.minecraft.server.level.ServerLevel level, BlockPos base, int radius, int height)
    {
        for (BlockPos pos : BlockPos.betweenClosed(base.offset(-radius, -1, -radius), base.offset(radius, height, radius)))
        {
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
        }
    }

    /* 树脂、树胶材料：材料与特性加载，胶合木板 / 浸脂木板 / 蕨编束的浇铸，木质部件的定时复合浇铸（木质镐头浇不了） */

    @GameTest(template = TEMPLATE)
    public static void resinMaterials(GameTestHelper helper)
    {
        net.minecraft.server.level.ServerLevel level = helper.getLevel();
        IMaterialRegistry registry = MaterialRegistry.getInstance();
        StringBuilder errors = new StringBuilder();
        Object[][] traits = {
                {TFMaterialIds.AMBER, slimeknights.tconstruct.tools.stats.SlimeStats.ID, TFModifiers.STILL_FRAME.getId()},
                {TFMaterialIds.GLUED_WOOD, slimeknights.tconstruct.tools.stats.LimbMaterialStats.ID, TFModifiers.MONOLITHIC.getId()},
                {TFMaterialIds.FERN_BUNDLE, slimeknights.tconstruct.tools.stats.StatlessMaterialStats.BINDING.getIdentifier(), TFModifiers.EFFORTLESS.getId()},
                {TFMaterialIds.RESIN_WOOD, slimeknights.tconstruct.tools.stats.GripMaterialStats.ID, TFModifiers.STEADY_GRIP.getId()},
                {TFMaterialIds.GLUED_WOOD, slimeknights.tconstruct.tools.stats.StatlessMaterialStats.SHIELD_CORE.getIdentifier(), TFModifiers.MONOLITHIC.getId()},
                {TFMaterialIds.RESIN_WOOD, slimeknights.tconstruct.tools.stats.StatlessMaterialStats.SHIELD_CORE.getIdentifier(), TFModifiers.BRACED.getId()}};
        for (Object[] row : traits)
        {
            var statsId = (slimeknights.tconstruct.library.materials.stats.MaterialStatsId) row[1];
            var traitList = registry.getTraits((MaterialId) row[0], statsId);
            if (traitList.stream().noneMatch(entry -> entry.getId().equals(row[2])))
            {
                errors.append(row[0]).append(" ").append(row[1]).append(" traits ").append(traitList).append("; ");
            }
            if (registry.getMaterialStats((MaterialId) row[0], statsId).isEmpty())
            {
                errors.append(row[0]).append(" has no ").append(row[1]).append(" stats; ");
            }
        }
        // 浇铸盆：木板 + 胶液
        Object[][] basin = {{net.minecraft.world.item.Items.OAK_PLANKS, TFFluids.ACACIA_GUM.get(), "glued_planks", 1200}, {net.minecraft.world.item.Items.SPRUCE_PLANKS, TFFluids.PINE_RESIN.get(), "resin_planks", 1200}};
        for (Object[] row : basin)
        {
            ICastingContainer inv = container(new ItemStack((Item) row[0]), (Fluid) row[1]);
            String result = level.getRecipeManager().getRecipeFor(TinkerRecipeTypes.CASTING_BASIN.get(), inv, level)
                    .map(recipe -> net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(recipe.assemble(inv, level.registryAccess()).getItem()).getPath()
                            + "/" + recipe.getFluidAmount(inv) + "/" + recipe.getCoolingTime(inv)).orElse("none");
            if (!result.equals(row[2] + "/250/" + row[3]))
            {
                errors.append("basin ").append(row[2]).append(" -> ").append(result).append("; ");
            }
        }
        // 浇铸台：蕨束前体 + 100mB 松脂；木质手柄 + 胶液 → 胶合木手柄；木质镐头浇不了
        ICastingContainer fern = container(new ItemStack(TFItems.FERN_BUNDLE_PRECURSOR), TFFluids.PINE_RESIN.get());
        String fernResult = level.getRecipeManager().getRecipeFor(TinkerRecipeTypes.CASTING_TABLE.get(), fern, level)
                .map(recipe -> net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(recipe.assemble(fern, level.registryAccess()).getItem()).getPath()
                        + "/" + recipe.getFluidAmount(fern)).orElse("none");
        if (!fernResult.equals("fern_bundle/100"))
        {
            errors.append("fern bundle -> ").append(fernResult).append("; ");
        }
        ItemStack woodHandle = TinkerToolParts.toolHandle.get().withMaterial(MaterialIds.wood);
        ICastingContainer handle = container(woodHandle, TFFluids.ACACIA_GUM.get());
        String handleResult = level.getRecipeManager().getRecipeFor(TinkerRecipeTypes.CASTING_TABLE.get(), handle, level)
                .map(recipe -> TinkerToolParts.toolHandle.get().getMaterial(recipe.assemble(handle, level.registryAccess())).getId() + "/" + recipe.getFluidAmount(handle)
                        + "/" + recipe.getCoolingTime(handle)).orElse("none");
        if (!handleResult.equals(TFMaterialIds.GLUED_WOOD + "/250/1200"))
        {
            errors.append("wood handle + acacia gum -> ").append(handleResult).append("; ");
        }
        // 木质盾牌基底（4 份材料）+ 松脂 → 浸脂木盾牌基底，1000mB、60 秒；胶合木同理
        var shieldCore = (slimeknights.tconstruct.library.tools.part.IMaterialItem) net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(new net.minecraft.resources.ResourceLocation("tconstruct", "shield_core"));
        for (Object[] row : new Object[][] {{TFFluids.PINE_RESIN.get(), TFMaterialIds.RESIN_WOOD}, {TFFluids.ACACIA_GUM.get(), TFMaterialIds.GLUED_WOOD}})
        {
            ICastingContainer core = container(shieldCore.withMaterial(MaterialIds.wood), (Fluid) row[0]);
            String coreResult = level.getRecipeManager().getRecipeFor(TinkerRecipeTypes.CASTING_TABLE.get(), core, level)
                    .map(recipe -> shieldCore.getMaterial(recipe.assemble(core, level.registryAccess())).getId() + "/" + recipe.getFluidAmount(core)
                            + "/" + recipe.getCoolingTime(core)).orElse("none");
            if (!coreResult.equals(row[1] + "/1000/1200"))
            {
                errors.append("wood shield core + ").append(row[0]).append(" -> ").append(coreResult).append("; ");
            }
        }
        ItemStack woodHead = TinkerToolParts.pickHead.get().withMaterial(MaterialIds.wood);
        if (level.getRecipeManager().getRecipeFor(TinkerRecipeTypes.CASTING_TABLE.get(), container(woodHead, TFFluids.ACACIA_GUM.get()), level).isPresent())
        {
            errors.append("wood pick head should not take acacia gum; ");
        }
        report(helper, errors.isEmpty() ? null : errors.toString());
    }

    /*
     * 一体成型：固化时挑出等级最高的词条并记下，之后它的等级 + mdl，不给升级槽：
     * 铁镐（磁吸 II）→ 磁吸 III；剑（两个胶合木柄）+ 锋利 III → 锋利 V；固化后再加更高的强化，目标不变；
     * 拆掉目标后加成消失；无槽位强化不参与挑选；并列时取提示里排在最前的；旧版本固化的工具没有记录时按同样规则挑；
     * 固化后换部件被校验拒绝；固化配方只接受一格胶合木板
     */

    @GameTest(template = TEMPLATE)
    public static void monolithicBoost(GameTestHelper helper)
    {
        StringBuilder log = new StringBuilder();
        MaterialVariant iron = MaterialVariant.of((MaterialVariantId) MaterialIds.iron);
        MaterialVariant glued = MaterialVariant.of((MaterialVariantId) TFMaterialIds.GLUED_WOOD);
        Item pickaxe = TinkerTools.pickaxe.get();
        Item sword = TinkerTools.sword.get();
        var upgrade = slimeknights.tconstruct.library.tools.SlotType.UPGRADE;
        var cured = TFModifiers.CURED.get();
        java.util.function.BiFunction<Item, MaterialNBT, ToolStack> make = (item, materials) -> ToolStack.createTool(item, ((IModifiable) item).getToolDefinition(), materials);
        var sharpness = slimeknights.tconstruct.tools.data.ModifierIds.sharpness;
        var magnetic = slimeknights.tconstruct.tools.data.ModifierIds.magnetic;
        // 铁镐：铁头 + 铁绑定 = 磁吸 II，一个胶合木柄
        ToolStack pick = make.apply(pickaxe, MaterialNBT.of(iron, glued, iron));
        int pickBefore = pick.getModifierLevel(magnetic);
        int pickSlots = pick.getFreeSlots(upgrade);
        com.diacletia.tinkerfighter.content.modifier.CuredModifier.cure(pick, cured);
        log.append("pick:").append(pick.getPersistentData().getString(com.diacletia.tinkerfighter.content.modifier.MonolithicModifier.TARGET))
                .append('=').append(pickBefore).append("->").append(pick.getModifierLevel(magnetic))
                .append(",+").append(pick.getFreeSlots(upgrade) - pickSlots).append(' ');
        // 固化后换镐头：校验拒绝
        pick.replaceMaterial(0, MaterialVariantId.create(MaterialIds.cobalt, ""));
        log.append("swap:").append(pick.tryValidate() != null).append(' ');
        // 剑：两个胶合木柄（一体成型 II）+ 锋利 III
        ToolStack blade = make.apply(sword, MaterialNBT.of(iron, glued, glued));
        blade.addModifier(sharpness, 3);
        int bladeSlots = blade.getFreeSlots(upgrade);
        com.diacletia.tinkerfighter.content.modifier.CuredModifier.cure(blade, cured);
        log.append("sword:").append(blade.getPersistentData().getString(com.diacletia.tinkerfighter.content.modifier.MonolithicModifier.TARGET))
                .append("=3->").append(blade.getModifierLevel(sharpness)).append(",+").append(blade.getFreeSlots(upgrade) - bladeSlots).append(' ');
        // 固化后再加 4 级亡灵杀手：目标还是锋利
        blade.addModifier(slimeknights.tconstruct.tools.data.ModifierIds.smite, 4);
        log.append("later:smite").append(blade.getModifierLevel(slimeknights.tconstruct.tools.data.ModifierIds.smite))
                .append(",sharp").append(blade.getModifierLevel(sharpness)).append(' ');
        // 拆掉锋利：加成消失，不转给亡灵杀手
        blade.removeModifier(sharpness, 3);
        log.append("removed:").append(blade.getModifierLevel(sharpness)).append(",smite").append(blade.getModifierLevel(slimeknights.tconstruct.tools.data.ModifierIds.smite)).append(' ');
        // 无槽位强化（世界绑定）等级再高也不选
        ToolStack bound = make.apply(pickaxe, MaterialNBT.of(iron, glued, iron));
        bound.addModifier(slimeknights.tconstruct.tools.data.ModifierIds.worldbound, 5);
        log.append("slotless:").append(com.diacletia.tinkerfighter.content.modifier.MonolithicModifier.pickTarget(bound)).append(' ');
        // 并列：钴镐头（轻盈 I）+ 胶合木柄 + 铜绑定，取提示里排在最前的那个
        ToolStack tie = make.apply(pickaxe, MaterialNBT.of(MaterialVariant.of((MaterialVariantId) MaterialIds.cobalt), glued, MaterialVariant.of((MaterialVariantId) MaterialIds.copper)));
        String tieList = tie.getModifierList().toString();
        log.append("tie:").append(com.diacletia.tinkerfighter.content.modifier.MonolithicModifier.pickTarget(tie)).append(' ');
        // 旧版本固化的工具：没有记录，按同样规则挑
        ToolStack legacy = make.apply(sword, MaterialNBT.of(iron, glued, glued));
        legacy.addModifier(sharpness, 2);
        com.diacletia.tinkerfighter.content.modifier.CuredModifier.cure(legacy, cured);
        legacy.getPersistentData().remove(com.diacletia.tinkerfighter.content.modifier.MonolithicModifier.TARGET);
        legacy.rebuildStats();
        log.append("legacy:").append(legacy.getModifierLevel(sharpness)).append(' ');
        // 固化配方：只放一格胶合木板时匹配，多放别的东西不匹配
        ToolStack uncured = make.apply(pickaxe, MaterialNBT.of(iron, glued, iron));
        var curing = new com.diacletia.tinkerfighter.content.recipe.CuringRecipe(TinkerFighter.getResource("test_curing"), net.minecraft.world.item.crafting.Ingredient.of(TFItems.GLUED_PLANKS));
        log.append("recipe:").append(curing.matches(tinkerStation(uncured.createStack(), new ItemStack(TFItems.GLUED_PLANKS)), helper.getLevel()))
                .append(curing.matches(tinkerStation(uncured.createStack(), new ItemStack(TFItems.GLUED_PLANKS), new ItemStack(net.minecraft.world.item.Items.STICK)), helper.getLevel()));
        String expected = "pick:tconstruct:magnetic=2->3,+0 swap:true sword:tconstruct:sharpness=3->5,+0 later:smite4,sharp5 removed:0,smite4 "
                + "slotless:tconstruct:magnetic tie:tconstruct:lightweight legacy:4 recipe:truefalse";
        report(helper, expected.contentEquals(log) ? null : "got \"" + log + "\", expected \"" + expected + "\"; tie list " + tieList);
    }

    /** 只读的工匠站容器：工具 + 若干输入格 */
    private static slimeknights.tconstruct.library.recipe.tinkerstation.ITinkerStationContainer tinkerStation(ItemStack tool, ItemStack... inputs)
    {
        return new slimeknights.tconstruct.library.recipe.tinkerstation.ITinkerStationContainer()
        {
            @Override
            public ItemStack getTinkerableStack()
            {
                return tool;
            }

            @Override
            public ItemStack getInput(int index)
            {
                return index < inputs.length ? inputs[index] : ItemStack.EMPTY;
            }

            @Override
            public int getInputCount()
            {
                return 5;
            }

            @Nullable
            @Override
            public slimeknights.tconstruct.library.recipe.material.MaterialRecipe getInputMaterial(int index)
            {
                return null;
            }
        };
    }

    /* 定格：琥珀黏液靴 +(1 + 1) 护甲，回血 × 0.8 */

    @GameTest(template = TEMPLATE)
    public static void stillFrame(GameTestHelper helper)
    {
        Item boots = TinkerTools.slimesuit.get(ArmorItem.Type.BOOTS);
        ToolStack amber = ToolStack.createTool(boots, ((IModifiable) boots).getToolDefinition(),
                MaterialNBT.of(MaterialVariant.of((MaterialVariantId) MaterialIds.vine), MaterialVariant.of((MaterialVariantId) TFMaterialIds.AMBER)));
        ToolStack earth = ToolStack.createTool(boots, ((IModifiable) boots).getToolDefinition(),
                MaterialNBT.of(MaterialVariant.of((MaterialVariantId) MaterialIds.vine), MaterialVariant.of((MaterialVariantId) MaterialIds.earthslime)));
        float armorBonus = amber.getStats().get(slimeknights.tconstruct.library.tools.stat.ToolStats.ARMOR) - earth.getStats().get(slimeknights.tconstruct.library.tools.stat.ToolStats.ARMOR);
        net.minecraft.world.entity.player.Player player = helper.makeMockPlayer();
        player.setItemSlot(EquipmentSlot.FEET, amber.createStack());
        player.setHealth(5);
        player.heal(10);
        float healed = player.getHealth() - 5;
        boolean ok = amber.getModifierLevel(TFModifiers.STILL_FRAME.getId()) == 1 && Math.abs(armorBonus - 2) < 0.01f && Math.abs(healed - 8) < 0.01f;
        report(helper, ok ? null : "still frame level " + amber.getModifierLevel(TFModifiers.STILL_FRAME.getId()) + ", armor bonus " + armorBonus + ", healed " + healed + " of 10");
    }

    /* 省力：蕨编束手柄 + 绑定结（2 级）的镐，近战一次只消耗 70% 的饥饿度 */

    @GameTest(template = TEMPLATE)
    public static void effortless(GameTestHelper helper)
    {
        Item pickaxe = TinkerTools.pickaxe.get();
        MaterialVariant fern = MaterialVariant.of((MaterialVariantId) TFMaterialIds.FERN_BUNDLE);
        ToolStack tool = ToolStack.createTool(pickaxe, ((IModifiable) pickaxe).getToolDefinition(),
                MaterialNBT.of(MaterialVariant.of((MaterialVariantId) MaterialIds.iron), fern, fern));
        net.minecraft.world.entity.player.Player player = helper.makeMockPlayer();
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, tool.createStack());
        com.diacletia.tinkerfighter.content.modifier.EffortlessModifier.refund(player, com.diacletia.tinkerfighter.content.modifier.EffortlessModifier.ATTACK_EXHAUSTION);
        player.causeFoodExhaustion(com.diacletia.tinkerfighter.content.modifier.EffortlessModifier.ATTACK_EXHAUSTION);
        float exhaustion = player.getFoodData().getExhaustionLevel();
        boolean ok = tool.getModifierLevel(TFModifiers.EFFORTLESS.getId()) == 2 && Math.abs(exhaustion - 0.07f) < 0.0001f;
        report(helper, ok ? null : "effortless level " + tool.getModifierLevel(TFModifiers.EFFORTLESS.getId()) + ", exhaustion after one attack " + exhaustion);
    }

    /* 稳握：浸脂木手柄 + 护手（2 级）的剑满蓄力站稳时，水平击退 -30%，竖直击退不变；疾跑时不生效 */

    @GameTest(template = TEMPLATE)
    public static void steadyGrip(GameTestHelper helper)
    {
        Item sword = TinkerTools.sword.get();
        MaterialVariant resin = MaterialVariant.of((MaterialVariantId) TFMaterialIds.RESIN_WOOD);
        ItemStack stack = ToolStack.createTool(sword, ((IModifiable) sword).getToolDefinition(),
                MaterialNBT.of(MaterialVariant.of((MaterialVariantId) MaterialIds.iron), resin, resin)).createStack();
        double[] steady = knockbackWith(helper, stack, false);
        double[] sprinting = knockbackWith(helper, stack, true);
        double[] plain = knockbackWith(helper, ItemStack.EMPTY, false);
        boolean ok = Math.abs(steady[0] - plain[0] * 0.7) < 1e-6 && Math.abs(steady[1] - plain[1]) < 1e-6 && Math.abs(sprinting[0] - plain[0]) < 1e-6;
        report(helper, ok ? null : String.format("horizontal/vertical knockback: steady %.4f/%.4f, sprinting %.4f, bare hand %.4f/%.4f", steady[0], steady[1], sprinting[0], plain[0], plain[1]));
    }

    /** 站在地面上、攻击蓄满的模拟玩家受到 0.4 的击退，返回 {水平速度, 竖直速度} */
    private static double[] knockbackWith(GameTestHelper helper, ItemStack held, boolean sprinting)
    {
        net.minecraft.world.entity.player.Player player = helper.makeMockPlayer();
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, held);
        player.setOnGround(true);
        player.setSprinting(sprinting);
        com.diacletia.tinkerfighter.content.modifier.LeverageModifier.setAttackStrengthTicker(player, 100);
        player.knockback(0.4, 1, 0);
        var motion = player.getDeltaMovement();
        return new double[] {Math.abs(motion.x), motion.y};
    }

    /*
     * 铭文青铜：五种材料各有自己的铭文词条；空白沙子 / 红沙铸模 + 同类陶片压出铭文砂模（陶片不消耗），
     * 砂模 + 90mB 熔融青铜 → 铭文青铜锭（砂模消耗），铭文锭回炉得 90mB 熔融青铜
     */

    @GameTest(template = TEMPLATE)
    public static void inscribedBronze(GameTestHelper helper)
    {
        net.minecraft.server.level.ServerLevel level = helper.getLevel();
        IMaterialRegistry registry = MaterialRegistry.getInstance();
        StringBuilder errors = new StringBuilder();
        var traits = java.util.Map.of(com.diacletia.tinkerfighter.library.Inscription.PRODUCTION, TFModifiers.SUCCESSION.getId(),
                com.diacletia.tinkerfighter.library.Inscription.WAR, TFModifiers.LINGERING_MIGHT.getId(),
                com.diacletia.tinkerfighter.library.Inscription.EMOTION, TFModifiers.CHORUS.getId(),
                com.diacletia.tinkerfighter.library.Inscription.CREATURE, TFModifiers.BESTIARY.getId(),
                com.diacletia.tinkerfighter.library.Inscription.EXPLORATION, TFModifiers.PIONEER.getId());
        Item blankSand = net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(new net.minecraft.resources.ResourceLocation("tconstruct", "blank_sand_cast"));
        Item blankRedSand = net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(new net.minecraft.resources.ResourceLocation("tconstruct", "blank_red_sand_cast"));
        for (var inscription : com.diacletia.tinkerfighter.library.Inscription.values())
        {
            var head = registry.getTraits(inscription.material(), slimeknights.tconstruct.tools.stats.HeadMaterialStats.ID);
            if (head.stream().noneMatch(entry -> entry.getId().equals(traits.get(inscription))))
            {
                errors.append(inscription).append(" traits ").append(head).append("; ");
            }
            // 每一片同类陶片，在沙子和红沙铸模上都压得出这类砂模
            Item cast = TFItems.INSCRIBED_SAND_CASTS.get(inscription).get();
            for (var sherd : inscription.sherdItems())
            {
                for (Item blank : new Item[] {blankSand, blankRedSand})
                {
                    ItemStack material = new ItemStack(blank);
                    ItemStack pattern = new ItemStack(net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(sherd));
                    var molding = new slimeknights.tconstruct.library.recipe.molding.IMoldingContainer()
                    {
                        @Override
                        public ItemStack getMaterial()
                        {
                            return material;
                        }

                        @Override
                        public ItemStack getPattern()
                        {
                            return pattern;
                        }

                        @Override
                        public ItemStack getItem(int index)
                        {
                            return index == 0 ? material : pattern;
                        }

                        @Override
                        public int getContainerSize()
                        {
                            return 2;
                        }

                        @Override
                        public boolean isEmpty()
                        {
                            return false;
                        }
                    };
                    var recipe = level.getRecipeManager().getRecipeFor(TinkerRecipeTypes.MOLDING_TABLE.get(), molding, level);
                    if (recipe.isEmpty() || !recipe.get().assemble(molding, level.registryAccess()).is(cast) || recipe.get().isPatternConsumed())
                    {
                        errors.append(sherd.getPath()).append(" on ").append(blank).append(" -> ")
                                .append(recipe.map(r -> r.assemble(molding, level.registryAccess()).toString()).orElse("none")).append("; ");
                    }
                }
            }
            // 浇锭、回炉
            ICastingContainer inv = container(new ItemStack(cast), TinkerFluids.moltenBronze.get());
            String casting = level.getRecipeManager().getRecipeFor(TinkerRecipeTypes.CASTING_TABLE.get(), inv, level)
                    .map(recipe -> net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(recipe.assemble(inv, level.registryAccess()).getItem()).getPath()
                            + "/" + recipe.getFluidAmount(inv) + "/" + recipe.isConsumed(inv)).orElse("none");
            if (!casting.equals("inscribed_bronze_ingot_" + inscription.getName() + "/90/true"))
            {
                errors.append("casting ").append(inscription).append(" -> ").append(casting).append("; ");
            }
            ItemStack ingot = new ItemStack(TFItems.INSCRIBED_BRONZE_INGOTS.get(inscription));
            boolean melts = level.getRecipeManager().getAllRecipesFor(TinkerRecipeTypes.MELTING.get()).stream()
                    .anyMatch(recipe -> recipe instanceof slimeknights.tconstruct.library.recipe.melting.MeltingRecipe melting && melting.getInput().test(ingot)
                            && melting.getOutput().getFluid() == TinkerFluids.moltenBronze.get() && melting.getOutput().getAmount() == 90);
            if (!melts)
            {
                errors.append(inscription).append(" ingot does not melt into 90mB bronze; ");
            }
        }
        report(helper, errors.isEmpty() ? null : errors.toString());
    }

    /* 铭文词条：连作的同种资源、见闻的记录上限、余威的充能流失、共鸣的攻速修饰、拓荒的活动系数与移速修饰 */

    @GameTest(template = TEMPLATE)
    public static void inscriptionTraits(GameTestHelper helper)
    {
        net.minecraft.server.level.ServerLevel level = helper.getLevel();
        StringBuilder log = new StringBuilder();
        // 连作：铁矿周围 3 块深板岩铁矿 + 1 块石头 → 3 层；铅锌矿两种底色算同种
        BlockPos center = helper.absolutePos(new BlockPos(1, 3, 1));
        level.setBlock(center, Blocks.IRON_ORE.defaultBlockState(), 2);
        level.setBlock(center.east(), Blocks.DEEPSLATE_IRON_ORE.defaultBlockState(), 2);
        level.setBlock(center.west(), Blocks.DEEPSLATE_IRON_ORE.defaultBlockState(), 2);
        level.setBlock(center.above(), Blocks.DEEPSLATE_IRON_ORE.defaultBlockState(), 2);
        level.setBlock(center.below(), Blocks.STONE.defaultBlockState(), 2);
        log.append("succession=").append(com.diacletia.tinkerfighter.content.modifier.InscriptionTraits.Succession.layers(level, center, level.getBlockState(center), 1))
                .append('/').append(com.diacletia.tinkerfighter.content.modifier.InscriptionTraits.Succession.layers(level, center, level.getBlockState(center), 4));
        for (BlockPos pos : List.of(center, center.east(), center.west(), center.above(), center.below()))
        {
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
        }
        boolean sameLeadZinc = com.diacletia.tinkerfighter.content.modifier.InscriptionTraits.Succession.resourceKind(TFOres.LEAD_ZINC_SANDSTONE_ORE.get().defaultBlockState())
                .equals(com.diacletia.tinkerfighter.content.modifier.InscriptionTraits.Succession.resourceKind(TFOres.LEAD_ZINC_RED_SANDSTONE_ORE.get().defaultBlockState()));
        log.append(" leadzinc=").append(sameLeadZinc);
        // 见闻：13 种生物（含一次重复）→ 1 级封顶 12%
        Item sword = TinkerTools.sword.get();
        MaterialVariant creature = MaterialVariant.of((MaterialVariantId) com.diacletia.tinkerfighter.library.Inscription.CREATURE.material());
        MaterialVariant iron = MaterialVariant.of((MaterialVariantId) MaterialIds.iron);
        ItemStack bestiary = ToolStack.createTool(sword, ((IModifiable) sword).getToolDefinition(), MaterialNBT.of(creature, iron, iron)).createStack();
        String[] mobs = {"zombie", "skeleton", "spider", "creeper", "pig", "cow", "sheep", "chicken", "wolf", "fox", "bee", "slime", "zombie", "witch"};
        for (String mob : mobs)
        {
            com.diacletia.tinkerfighter.content.modifier.InscriptionTraits.Bestiary.record(bestiary, new net.minecraft.resources.ResourceLocation(mob));
        }
        ToolStack bestiaryTool = ToolStack.from(bestiary);
        log.append(" bestiary=").append(com.diacletia.tinkerfighter.content.modifier.InscriptionTraits.Bestiary.recorded(bestiaryTool).size()).append('/')
                .append(Math.round(com.diacletia.tinkerfighter.content.modifier.InscriptionTraits.Bestiary.bonus(bestiaryTool, 1) * 100));
        // 余威：击杀 +40，5 秒后流失 25 → 15，再击杀 → 55
        ItemStack might = ToolStack.createTool(sword, ((IModifiable) sword).getToolDefinition(),
                MaterialNBT.of(MaterialVariant.of((MaterialVariantId) com.diacletia.tinkerfighter.library.Inscription.WAR.material()), iron, iron)).createStack();
        com.diacletia.tinkerfighter.content.modifier.InscriptionTraits.LingeringMight.onKill(might, 1000);
        float afterFive = com.diacletia.tinkerfighter.content.modifier.InscriptionTraits.LingeringMight.charge(ToolStack.from(might), 1100);
        com.diacletia.tinkerfighter.content.modifier.InscriptionTraits.LingeringMight.onKill(might, 1100);
        log.append(" might=").append(Math.round(afterFive)).append('/')
                .append(Math.round(com.diacletia.tinkerfighter.content.modifier.InscriptionTraits.LingeringMight.charge(ToolStack.from(might), 1100)));
        // 共鸣：3 人持有，1 级工具 → 主手攻速 +3%；20 人时 1 级封顶 8 人
        net.minecraft.world.entity.player.Player player = helper.makeMockPlayer();
        ItemStack chorus = ToolStack.createTool(sword, ((IModifiable) sword).getToolDefinition(),
                MaterialNBT.of(MaterialVariant.of((MaterialVariantId) com.diacletia.tinkerfighter.library.Inscription.EMOTION.material()), iron, iron)).createStack();
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, chorus);
        int holders = com.diacletia.tinkerfighter.content.modifier.InscriptionTraits.Chorus.holders;
        com.diacletia.tinkerfighter.content.modifier.InscriptionTraits.Chorus.holders = 3;
        com.diacletia.tinkerfighter.event.TFInscriptionEvents.updateModifiers(player);
        double attackSpeed = com.diacletia.tinkerfighter.content.modifier.InscriptionModifier.modifierAmount(player, net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_SPEED,
                com.diacletia.tinkerfighter.content.modifier.InscriptionTraits.Chorus.ATTACK_SPEED_ID);
        com.diacletia.tinkerfighter.content.modifier.InscriptionTraits.Chorus.holders = 20;
        int capped = com.diacletia.tinkerfighter.content.modifier.InscriptionTraits.Chorus.counted(1);
        com.diacletia.tinkerfighter.content.modifier.InscriptionTraits.Chorus.holders = holders;
        log.append(" chorus=").append(Math.round(attackSpeed * 100)).append('/').append(capped);
        // 拓荒：区块累计 15 分钟 → 系数 0.5；三个拓荒部件按 2 级算 → 移速 +6%
        ItemStack pioneer = ToolStack.createTool(sword, ((IModifiable) sword).getToolDefinition(),
                MaterialNBT.of(MaterialVariant.of((MaterialVariantId) com.diacletia.tinkerfighter.library.Inscription.EXPLORATION.material()),
                        MaterialVariant.of((MaterialVariantId) com.diacletia.tinkerfighter.library.Inscription.EXPLORATION.material()),
                        MaterialVariant.of((MaterialVariantId) com.diacletia.tinkerfighter.library.Inscription.EXPLORATION.material()))).createStack();
        net.minecraft.world.entity.player.Player explorer = helper.makeMockPlayer();
        explorer.setPos(helper.absoluteVec(new net.minecraft.world.phys.Vec3(0.5, 2, 0.5)));
        com.diacletia.tinkerfighter.world.ChunkActivityData.get(level).add(explorer.chunkPosition(), 15 * 60 * 20 - com.diacletia.tinkerfighter.world.ChunkActivityData.activity(explorer));
        explorer.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, pioneer);
        com.diacletia.tinkerfighter.event.TFInscriptionEvents.updateModifiers(explorer);
        double movement = com.diacletia.tinkerfighter.content.modifier.InscriptionModifier.modifierAmount(explorer, net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED,
                com.diacletia.tinkerfighter.content.modifier.InscriptionTraits.Pioneer.MOVEMENT_ID);
        log.append(" pioneer=").append(ToolStack.from(pioneer).getModifierLevel(TFModifiers.PIONEER.getId())).append('/').append(Math.round(movement * 1000));
        String expected = "succession=3/12 leadzinc=true bestiary=13/12 might=15/55 chorus=3/8 pioneer=3/60";
        report(helper, expected.contentEquals(log) ? null : "got \"" + log + "\", expected \"" + expected + "\"");
    }

    /* 铭文青铜的红光：四个词条的档位换算，服务端写进背包工具的显示数据，生成的 modifier model map 和蒙版贴图齐全 */

    @GameTest(template = TEMPLATE)
    public static void inscriptionGlow(GameTestHelper helper)
    {
        StringBuilder log = new StringBuilder();
        Item sword = TinkerTools.sword.get();
        MaterialVariant iron = MaterialVariant.of((MaterialVariantId) MaterialIds.iron);
        java.util.function.Function<com.diacletia.tinkerfighter.library.Inscription, ItemStack> make = inscription -> ToolStack.createTool(sword, ((IModifiable) sword).getToolDefinition(),
                MaterialNBT.of(MaterialVariant.of((MaterialVariantId) inscription.material()), iron, iron)).createStack();
        // 余威：击杀 +40 → 4 档；4 秒后流失到 20 → 2 档
        ItemStack might = make.apply(com.diacletia.tinkerfighter.library.Inscription.WAR);
        com.diacletia.tinkerfighter.content.modifier.InscriptionTraits.LingeringMight.onKill(might, 1000);
        log.append("might=").append(InscriptionGlow.step(ToolStack.from(might), com.diacletia.tinkerfighter.library.Inscription.WAR, 1000)).append('/')
                .append(InscriptionGlow.step(ToolStack.from(might), com.diacletia.tinkerfighter.library.Inscription.WAR, 1080));
        // 见闻：3 种（含一次重复）→ 3/12 → 3 档
        ItemStack bestiary = make.apply(com.diacletia.tinkerfighter.library.Inscription.CREATURE);
        for (String mob : new String[] {"zombie", "skeleton", "zombie", "spider"})
        {
            com.diacletia.tinkerfighter.content.modifier.InscriptionTraits.Bestiary.record(bestiary, new net.minecraft.resources.ResourceLocation(mob));
        }
        log.append(" bestiary=").append(com.diacletia.tinkerfighter.content.modifier.InscriptionTraits.Bestiary.count(ToolStack.from(bestiary))).append('/')
                .append(InscriptionGlow.step(ToolStack.from(bestiary), com.diacletia.tinkerfighter.library.Inscription.CREATURE, 0));
        // 共鸣、拓荒：服务端写进背包（主手、副手）；2 人 → 2/8 → 3 档；区块完全没探索 → 10 档
        net.minecraft.world.entity.player.Player player = helper.makeMockPlayer();
        ItemStack chorus = make.apply(com.diacletia.tinkerfighter.library.Inscription.EMOTION);
        ItemStack pioneer = make.apply(com.diacletia.tinkerfighter.library.Inscription.EXPLORATION);
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, chorus);
        player.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, pioneer);
        int before = InscriptionGlow.step(ToolStack.from(chorus), com.diacletia.tinkerfighter.library.Inscription.EMOTION, 0);
        InscriptionGlow.updateDisplay(player, 2, InscriptionGlow.toStep(com.diacletia.tinkerfighter.content.modifier.InscriptionTraits.Pioneer.coefficient(0)));
        log.append(" chorus=").append(before).append('/')
                .append(InscriptionGlow.step(ToolStack.from(player.getMainHandItem()), com.diacletia.tinkerfighter.library.Inscription.EMOTION, 0));
        log.append(" pioneer=").append(InscriptionGlow.step(ToolStack.from(player.getOffhandItem()), com.diacletia.tinkerfighter.library.Inscription.EXPLORATION, 0));
        // 探索到最后一点点还有 1 档，完全探索 0 档
        log.append(" steps=").append(InscriptionGlow.toStep(com.diacletia.tinkerfighter.content.modifier.InscriptionTraits.Pioneer.coefficient(
                        com.diacletia.tinkerfighter.content.modifier.InscriptionTraits.Pioneer.FULL_DECAY_TICKS - 20))).append('/')
                .append(InscriptionGlow.toStep(com.diacletia.tinkerfighter.content.modifier.InscriptionTraits.Pioneer.coefficient(
                        com.diacletia.tinkerfighter.content.modifier.InscriptionTraits.Pioneer.FULL_DECAY_TICKS)));
        // 连作不发光
        log.append(" production=").append(InscriptionGlow.step(ToolStack.from(make.apply(com.diacletia.tinkerfighter.library.Inscription.PRODUCTION)),
                com.diacletia.tinkerfighter.library.Inscription.PRODUCTION, 0));
        String expected = "might=4/2 bestiary=3/3 chorus=0/3 pioneer=10 steps=1/0 production=0";
        String error = expected.contentEquals(log) ? null : "got \"" + log + "\", expected \"" + expected + "\"";
        // 资源：匠魂每个工具模型的 map 里有发光层，列出的每张蒙版（头部四类）连同动画信息都存在
        if (error == null)
        {
            error = checkGlowResources();
        }
        report(helper, error);
    }

    @Nullable
    private static String checkGlowResources()
    {
        var mod = net.minecraftforge.fml.ModList.get().getModFileById(TinkerFighter.MOD_ID).getFile();
        java.nio.file.Path maps = mod.findResource("assets", "tconstruct", "tinkering", "modifiers", "sprites");
        int count = 0;
        try (var files = java.nio.file.Files.walk(maps))
        {
            for (java.nio.file.Path file : files.filter(path -> path.toString().endsWith(".json")).toList())
            {
                count++;
                com.google.gson.JsonObject glow;
                com.google.gson.JsonObject edge;
                try (var reader = java.nio.file.Files.newBufferedReader(file))
                {
                    var constant = com.google.gson.JsonParser.parseReader(reader).getAsJsonObject().getAsJsonObject("constant");
                    glow = constant.getAsJsonObject("tinkerfighter:inscription_glow");
                    edge = constant.getAsJsonObject("tinkerfighter:concealed_edge");
                }
                if (glow == null || !"tinkerfighter:inscription_glow".equals(glow.get("type").getAsString()))
                {
                    return file + " has no glow layer";
                }
                // 藏锋外观：和红光同一批部件位，蒙版不带动画
                if (edge == null || !"tinkerfighter:concealed_edge".equals(edge.get("type").getAsString()) || edge.getAsJsonArray("parts").size() != glow.getAsJsonArray("parts").size())
                {
                    return file + " has no matching concealed edge layer";
                }
                for (var element : edge.getAsJsonArray("parts"))
                {
                    for (String key : new String[] {"texture", "large"})
                    {
                        if (element.getAsJsonObject().has(key))
                        {
                            var texture = new net.minecraft.resources.ResourceLocation(element.getAsJsonObject().get(key).getAsString());
                            if (!java.nio.file.Files.exists(mod.findResource(("assets/" + texture.getNamespace() + "/textures/" + texture.getPath() + ".png").split("/"))))
                            {
                                return file + " points at missing edge mask " + texture;
                            }
                        }
                    }
                }
                for (var element : glow.getAsJsonArray("parts"))
                {
                    var part = element.getAsJsonObject();
                    boolean inscribed = part.has("inscribed") && part.get("inscribed").getAsBoolean();
                    for (String key : new String[] {"texture", "large"})
                    {
                        if (!part.has(key))
                        {
                            continue;
                        }
                        var texture = new net.minecraft.resources.ResourceLocation(part.get(key).getAsString());
                        List<String> suffixes = inscribed ? List.of("_war", "_creature", "_emotion", "_exploration") : List.of("");
                        for (String suffix : suffixes)
                        {
                            String path = "textures/" + texture.getPath() + suffix + ".png";
                            for (String file2 : new String[] {path, path + ".mcmeta"})
                            {
                                if (!java.nio.file.Files.exists(mod.findResource(("assets/" + texture.getNamespace() + "/" + file2).split("/"))))
                                {
                                    return file + " points at missing " + texture.getNamespace() + ":" + file2;
                                }
                            }
                        }
                    }
                }
            }
        }
        catch (java.io.IOException | RuntimeException e)
        {
            return "glow resources: " + e;
        }
        for (String required : new String[] {"pickaxe.json", "sledge_hammer.json", "longbow/1.json", "crossbow.json"})
        {
            if (!java.nio.file.Files.exists(maps.resolve(required)))
            {
                return "missing glow map " + required;
            }
        }
        return count < 30 ? "only " + count + " glow maps" : null;
    }

    /* 冰玉、诱导木、硬玉【藏锋】（第五期）：材料数值、词条、铸造盆、浇铸台复合浇铸和部件制作台配方 */

    @GameTest(template = TEMPLATE)
    public static void jadeMaterials(GameTestHelper helper)
    {
        net.minecraft.server.level.ServerLevel level = helper.getLevel();
        IMaterialRegistry registry = MaterialRegistry.getInstance();
        StringBuilder errors = new StringBuilder();
        var iceHead = registry.getMaterialStats(TFMaterialIds.ICE_JADE, HeadMaterialStats.ID).map(s -> (HeadMaterialStats) s).orElse(null);
        if (iceHead == null || iceHead.durability() != 720 || iceHead.miningSpeed() != 6.0f || iceHead.attack() != 2.5f || iceHead.tier() != net.minecraft.world.item.Tiers.DIAMOND)
        {
            errors.append("ice jade head ").append(iceHead).append("; ");
        }
        var limb = registry.getMaterialStats(TFMaterialIds.ICE_JADE, slimeknights.tconstruct.tools.stats.LimbMaterialStats.ID).map(s -> (slimeknights.tconstruct.tools.stats.LimbMaterialStats) s).orElse(null);
        if (limb == null || limb.durability() != 720 || limb.drawSpeed() != 0 || limb.velocity() != -0.05f || limb.accuracy() != 0.10f)
        {
            errors.append("ice jade limb ").append(limb).append("; ");
        }
        var grip = registry.getMaterialStats(TFMaterialIds.ICE_JADE, slimeknights.tconstruct.tools.stats.GripMaterialStats.ID).map(s -> (slimeknights.tconstruct.tools.stats.GripMaterialStats) s).orElse(null);
        if (grip == null || grip.durability() != 0.10f || grip.accuracy() != 0.05f || grip.meleeDamage() != 2.5f)
        {
            errors.append("ice jade grip ").append(grip).append("; ");
        }
        var handle = registry.<slimeknights.tconstruct.tools.stats.HandleMaterialStats>getMaterialStats(
                TFMaterialIds.ICE_JADE, slimeknights.tconstruct.tools.stats.HandleMaterialStats.ID).orElse(null);
        if (handle == null || !near(handle.durability(), 0.10f) || !near(handle.attackDamage(), 0.20f)
                || !near(handle.meleeSpeed(), -0.15f) || !near(handle.miningSpeed(), 0f))
        {
            errors.append("ice jade handle ").append(handle).append("; ");
        }
        var woodHead = registry.getMaterialStats(TFMaterialIds.INDUCED_WOOD, HeadMaterialStats.ID).map(s -> (HeadMaterialStats) s).orElse(null);
        if (woodHead == null || woodHead.durability() != 60 || woodHead.miningSpeed() != 1.0f || woodHead.attack() != 1.75f || woodHead.tier() != net.minecraft.world.item.Tiers.WOOD
                || registry.getMaterialStats(TFMaterialIds.INDUCED_WOOD, slimeknights.tconstruct.tools.stats.HandleMaterialStats.ID).isPresent())
        {
            errors.append("induced wood head ").append(woodHead).append(" (head only); ");
        }
        for (var stat : List.of(HeadMaterialStats.ID, slimeknights.tconstruct.tools.stats.HandleMaterialStats.ID, slimeknights.tconstruct.tools.stats.LimbMaterialStats.ID, slimeknights.tconstruct.tools.stats.GripMaterialStats.ID))
        {
            var traits = registry.getTraits(TFMaterialIds.ICE_JADE, stat).stream().map(ModifierEntry::getId).toList();
            if (!traits.equals(List.of(TFModifiers.FROST_CRACK.getId())))
            {
                errors.append("ice jade ").append(stat).append(" traits ").append(traits).append("; ");
            }
        }
        var woodTraits = registry.getTraits(TFMaterialIds.INDUCED_WOOD, HeadMaterialStats.ID).stream().map(ModifierEntry::getId).toList();
        if (!woodTraits.equals(List.of(TFModifiers.MATCHMAKER.getId())))
        {
            errors.append("induced wood traits ").append(woodTraits).append("; ");
        }
        // 铸造盆：浮冰 + 100mB 熔融绿宝石（68 刻，普通冰不行），木板 + 1000mB 蘑菇汤（按匠魂公式 111 刻）
        Object[][] basin = {{new ItemStack(net.minecraft.world.item.Items.PACKED_ICE), TinkerFluids.moltenEmerald.get(), "ice_jade/100/68"},
                {new ItemStack(net.minecraft.world.item.Items.ICE), TinkerFluids.moltenEmerald.get(), "none"},
                {new ItemStack(net.minecraft.world.item.Items.BIRCH_PLANKS), TinkerFluids.mushroomStew.get(), "induced_planks/1000/111"}};
        for (Object[] row : basin)
        {
            ICastingContainer inv = container((ItemStack) row[0], (Fluid) row[1]);
            String result = level.getRecipeManager().getRecipeFor(TinkerRecipeTypes.CASTING_BASIN.get(), inv, level)
                    .map(recipe -> net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(recipe.assemble(inv, level.registryAccess()).getItem()).getPath()
                            + "/" + recipe.getFluidAmount(inv) + "/" + recipe.getCoolingTime(inv)
                            + (recipe.isConsumed() ? "" : "/kept")).orElse("none");
            if (!result.equals(row[2]))
            {
                errors.append("basin ").append(row[0]).append(" -> ").append(result).append("; ");
            }
        }
        // 浇铸台：木质（橡木）头部部件直接浇蘑菇汤，每份 1000mB → 诱导木部件；冷却按匠魂公式随用量增长；手柄没有诱导木属性，浇不了
        MaterialVariantId oak = MaterialVariantId.create(MaterialIds.wood, "oak");
        Object[][] table = {{TinkerToolParts.pickHead.get(), "2000/157"}, {TinkerToolParts.hammerHead.get(), "8000/314"}, {TinkerToolParts.toolHandle.get(), "none"}};
        for (Object[] row : table)
        {
            slimeknights.tconstruct.library.tools.part.IToolPart part = (slimeknights.tconstruct.library.tools.part.IToolPart) row[0];
            ICastingContainer inv = container(part.withMaterial(oak), TinkerFluids.mushroomStew.get());
            String result = level.getRecipeManager().getRecipeFor(TinkerRecipeTypes.CASTING_TABLE.get(), inv, level)
                    .map(recipe -> {
                        ItemStack out = recipe.assemble(inv, level.registryAccess());
                        return (out.getItem() == part.asItem() && part.getMaterial(out).getId().equals(TFMaterialIds.INDUCED_WOOD) ? "" : "wrong " + out + " ")
                                + recipe.getFluidAmount(inv) + "/" + recipe.getCoolingTime(inv);
                    }).orElse("none");
            if (!result.equals(row[1]))
            {
                errors.append("table oak ").append(part.asItem()).append(" + stew -> ").append(result).append("; ");
            }
        }
        for (String name : List.of("ice_jade", "induced_wood"))
        {
            if (level.getRecipeManager().byKey(TinkerFighter.getResource("tools/materials/" + name)).isEmpty())
            {
                errors.append("no part builder recipe for ").append(name).append("; ");
            }
        }
        report(helper, errors.isEmpty() ? null : errors.toString());
    }

    /* 黄铜 III：头部 / 手柄 / 绑定结 / 弓臂 / 弓把属性和钎料；黄铜锭挂 forge:ingots/brass，匠魂的铜锌合金、熔融黄铜浇锭、铸模浇部件都可用 */

    @GameTest(template = TEMPLATE)
    public static void brassMaterial(GameTestHelper helper)
    {
        net.minecraft.server.level.ServerLevel level = helper.getLevel();
        IMaterialRegistry registry = MaterialRegistry.getInstance();
        StringBuilder errors = new StringBuilder();
        if (registry.getMaterial(TFMaterialIds.BRASS).getTier() != 3)
        {
            errors.append("brass tier ").append(registry.getMaterial(TFMaterialIds.BRASS).getTier()).append("; ");
        }
        var head = registry.getMaterialStats(TFMaterialIds.BRASS, HeadMaterialStats.ID).map(s -> (HeadMaterialStats) s).orElse(null);
        if (head == null || head.durability() != 520 || !near(head.miningSpeed(), 7.0f) || !near(head.attack(), 1.75f) || head.tier() != net.minecraft.world.item.Tiers.DIAMOND)
        {
            errors.append("brass head ").append(head).append("; ");
        }
        var handle = registry.<slimeknights.tconstruct.tools.stats.HandleMaterialStats>getMaterialStats(
                TFMaterialIds.BRASS, slimeknights.tconstruct.tools.stats.HandleMaterialStats.ID).orElse(null);
        if (handle == null || !near(handle.durability(), 0.20f) || !near(handle.attackDamage(), -0.10f)
                || !near(handle.meleeSpeed(), 0f) || !near(handle.miningSpeed(), 0.20f))
        {
            errors.append("brass handle ").append(handle).append("; ");
        }
        var limb = registry.getMaterialStats(TFMaterialIds.BRASS, slimeknights.tconstruct.tools.stats.LimbMaterialStats.ID).map(s -> (slimeknights.tconstruct.tools.stats.LimbMaterialStats) s).orElse(null);
        if (limb == null || limb.durability() != 520 || !near(limb.drawSpeed(), 0.05f) || !near(limb.velocity(), -0.10f) || !near(limb.accuracy(), 0.15f))
        {
            errors.append("brass limb ").append(limb).append("; ");
        }
        var grip = registry.getMaterialStats(TFMaterialIds.BRASS, slimeknights.tconstruct.tools.stats.GripMaterialStats.ID).map(s -> (slimeknights.tconstruct.tools.stats.GripMaterialStats) s).orElse(null);
        if (grip == null || !near(grip.durability(), 0.10f) || !near(grip.accuracy(), 0.20f) || !near(grip.meleeDamage(), 1.75f))
        {
            errors.append("brass grip ").append(grip).append("; ");
        }
        var binding = slimeknights.tconstruct.tools.stats.StatlessMaterialStats.BINDING.getIdentifier();
        if (registry.getMaterialStats(TFMaterialIds.BRASS, binding).isEmpty())
        {
            errors.append("brass should have a binding; ");
        }
        for (var stat : List.of(HeadMaterialStats.ID, slimeknights.tconstruct.tools.stats.HandleMaterialStats.ID, binding,
                slimeknights.tconstruct.tools.stats.LimbMaterialStats.ID, slimeknights.tconstruct.tools.stats.GripMaterialStats.ID))
        {
            var traits = registry.getTraits(TFMaterialIds.BRASS, stat).stream().map(ModifierEntry::getId).toList();
            if (!traits.equals(List.of(TFModifiers.SOLDER.getId())))
            {
                errors.append("brass ").append(stat).append(" traits ").append(traits).append("; ");
            }
        }
        // 锭的标签、匠魂的铜锌合金
        if (!new ItemStack(TFItems.BRASS.getIngot()).is(net.minecraft.tags.ItemTags.create(new net.minecraft.resources.ResourceLocation("forge", "ingots/brass"))))
        {
            errors.append("brass ingot is not in forge:ingots/brass; ");
        }
        if (level.getRecipeManager().byKey(new net.minecraft.resources.ResourceLocation("tconstruct", "smeltery/alloys/molten_brass")).isEmpty())
        {
            errors.append("tconstruct brass alloy is not loaded; ");
        }
        // 熔融黄铜：锭铸模 → 黄铜锭（90mB），镐头铸模 → 黄铜镐头（180mB）
        ICastingContainer ingot = container(new ItemStack(slimeknights.tconstruct.smeltery.TinkerSmeltery.ingotCast.get()), TinkerFluids.moltenBrass.get());
        String ingotResult = level.getRecipeManager().getRecipeFor(TinkerRecipeTypes.CASTING_TABLE.get(), ingot, level)
                .map(recipe -> net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(recipe.assemble(ingot, level.registryAccess()).getItem()) + "/" + recipe.getFluidAmount(ingot)).orElse("none");
        if (!ingotResult.equals(TinkerFighter.getResource("brass_ingot") + "/90"))
        {
            errors.append("ingot cast + molten brass -> ").append(ingotResult).append("; ");
        }
        ICastingContainer pickHead = container(new ItemStack(slimeknights.tconstruct.smeltery.TinkerSmeltery.pickHeadCast.get()), TinkerFluids.moltenBrass.get());
        String headResult = level.getRecipeManager().getRecipeFor(TinkerRecipeTypes.CASTING_TABLE.get(), pickHead, level)
                .map(recipe -> TinkerToolParts.pickHead.get().getMaterial(recipe.assemble(pickHead, level.registryAccess())).getId() + "/" + recipe.getFluidAmount(pickHead)).orElse("none");
        if (!headResult.equals(TFMaterialIds.BRASS + "/180"))
        {
            errors.append("pick head cast + molten brass -> ").append(headResult).append("; ");
        }
        // 黄铜锭 = 1 份黄铜（修理用）
        ItemStack ingotStack = new ItemStack(TFItems.BRASS.getIngot());
        String material = level.getRecipeManager().getRecipeFor(TinkerRecipeTypes.MATERIAL.get(), (slimeknights.mantle.recipe.container.ISingleStackContainer) () -> ingotStack, level)
                .map(recipe -> recipe.getMaterial().getId() + "/" + recipe.getValue() + "/" + recipe.getNeeded()).orElse("none");
        if (!material.equals(TFMaterialIds.BRASS + "/1/1"))
        {
            errors.append("brass ingot material -> ").append(material).append("; ");
        }
        report(helper, errors.isEmpty() ? null : errors.toString());
    }

    /*
     * 钎料：黄铜镐头 + 黄铜手柄（钎料 II，20%）在工匠站上用红石加急速（每级 45 个），服务端这一刻结束时返还：
     * 一格 64 个 → 用掉 45、返还 9，剩 28；一格正好 45 个 → 用光后 9 个放回原格；
     * 22 + 64 分两格 → 合计用掉 45、按合计返还 9（逐格取整只有 8），叠进还有红石的那格；
     * 原格被别的东西占了 → 进背包；没有钎料的铁镐不返还（剩 19）；比例 10% / 级，封顶 50%
     */

    @GameTest(template = TEMPLATE, timeoutTicks = 40)
    public static void solderRefund(GameTestHelper helper)
    {
        if (SolderModifier.percent(1) != 10 || SolderModifier.percent(5) != 50 || SolderModifier.percent(8) != 50)
        {
            helper.fail("percent 1/5/8: " + SolderModifier.percent(1) + "/" + SolderModifier.percent(5) + "/" + SolderModifier.percent(8));
            return;
        }
        MaterialVariant brass = MaterialVariant.of((MaterialVariantId) TFMaterialIds.BRASS);
        MaterialVariant iron = MaterialVariant.of((MaterialVariantId) MaterialIds.iron);
        Item pickaxe = TinkerTools.pickaxe.get();
        ItemStack brassPick = ToolStack.createTool(pickaxe, ((IModifiable) pickaxe).getToolDefinition(), MaterialNBT.of(brass, brass, iron)).createStack();
        ItemStack ironPick = ToolStack.createTool(pickaxe, ((IModifiable) pickaxe).getToolDefinition(), MaterialNBT.of(iron, iron, iron)).createStack();
        int solder = ModifierUtil.getModifierLevel(brassPick, TFModifiers.SOLDER.getId());
        // 镐头、手柄、绑定结全是黄铜：钎料 III
        int allBrass = ModifierUtil.getModifierLevel(ToolStack.createTool(pickaxe, ((IModifiable) pickaxe).getToolDefinition(), MaterialNBT.of(brass, brass, brass)).createStack(), TFModifiers.SOLDER.getId());
        if (solder != 2 || allBrass != 3)
        {
            helper.fail("brass head + handle should give solder II (got " + solder + "), an all-brass pickaxe III (got " + allBrass + ")");
            return;
        }
        Item redstone = net.minecraft.world.item.Items.REDSTONE;
        StationCraft full = craftAtStation(helper, new BlockPos(0, 1, 0), brassPick, new ItemStack(redstone, 64));
        StationCraft exact = craftAtStation(helper, new BlockPos(1, 1, 0), brassPick, new ItemStack(redstone, 45));
        StationCraft split = craftAtStation(helper, new BlockPos(2, 1, 0), brassPick, new ItemStack(redstone, 22), new ItemStack(redstone, 64));
        StationCraft plain = craftAtStation(helper, new BlockPos(0, 1, 1), ironPick, new ItemStack(redstone, 64));
        StationCraft blocked = craftAtStation(helper, new BlockPos(1, 1, 1), brassPick, new ItemStack(redstone, 45));
        for (StationCraft craft : List.of(full, exact, split, plain, blocked))
        {
            if (craft.result().isEmpty() || ModifierUtil.getModifierLevel(craft.result(), slimeknights.tconstruct.tools.data.ModifierIds.haste) != 1)
            {
                helper.fail("haste was not added: " + craft.result() + " " + (craft.result().isEmpty() ? "" : ToolStack.from(craft.result()).getModifierList()));
                return;
            }
        }
        // 匠魂当场扣掉 45 个，返还要等这一刻结束
        String before = redstoneIn(full.station());
        // 原来那格被占：返还进背包
        blocked.station().setItem(1, new ItemStack(net.minecraft.world.item.Items.STICK));
        helper.runAfterDelay(1, () -> {
            String after = redstoneIn(full.station()) + " " + redstoneIn(exact.station()) + " " + redstoneIn(split.station()) + " " + redstoneIn(plain.station());
            int backpack = blocked.player().getInventory().countItem(redstone);
            String expected = "28 9 0,50 19";
            report(helper, before.equals("19") && after.equals(expected) && backpack == 9 && blocked.station().getItem(1).is(net.minecraft.world.item.Items.STICK) ? null
                    : "right after crafting " + before + " (expected 19), after the tick \"" + after + "\" (expected \"" + expected + "\"), backpack " + backpack + " (expected 9)");
        });
    }

    private record StationCraft(slimeknights.tconstruct.tables.block.entity.table.TinkerStationBlockEntity station, net.minecraft.world.entity.player.Player player, ItemStack result) {}

    /** 放一个工匠站，模拟玩家打开它、放好工具和材料、取出成品 */
    private static StationCraft craftAtStation(GameTestHelper helper, BlockPos pos, ItemStack tool, ItemStack... inputs)
    {
        helper.setBlock(pos, slimeknights.tconstruct.tables.TinkerTables.tinkerStation.get());
        var station = (slimeknights.tconstruct.tables.block.entity.table.TinkerStationBlockEntity) helper.getBlockEntity(pos);
        net.minecraft.world.entity.player.Player player = helper.makeMockPlayer();
        player.containerMenu = new slimeknights.tconstruct.tables.menu.TinkerStationContainerMenu(1, player.getInventory(), station);
        station.setItem(0, tool.copy());
        for (int i = 0; i < inputs.length; i++)
        {
            station.setItem(i + 1, inputs[i].copy());
        }
        ItemStack result = station.calcResult(player);
        if (!result.isEmpty())
        {
            station.onCraft(player, result, 1);
        }
        return new StationCraft(station, player, result);
    }

    /** 各输入格里的红石数，逗号分隔，末尾的空格省略 */
    private static String redstoneIn(slimeknights.tconstruct.tables.block.entity.table.TinkerStationBlockEntity station)
    {
        List<String> counts = new java.util.ArrayList<>();
        for (int i = 0; i < station.getInputCount(); i++)
        {
            ItemStack stack = station.getItem(i + 1);
            counts.add(String.valueOf(stack.is(net.minecraft.world.item.Items.REDSTONE) ? stack.getCount() : 0));
        }
        while (counts.size() > 1 && counts.get(counts.size() - 1).equals("0"))
        {
            counts.remove(counts.size() - 1);
        }
        return String.join(",", counts);
    }

    /* 灵魂金 III：头部 / 手柄属性和复仇；熔融金 90 + 粘稠灵魂 250 → 180（800 度）；锭 / 粒 / 块熔铸，铸模浇部件，锭 = 1 份材料 */

    @GameTest(template = TEMPLATE)
    public static void soulGoldMaterial(GameTestHelper helper)
    {
        net.minecraft.server.level.ServerLevel level = helper.getLevel();
        IMaterialRegistry registry = MaterialRegistry.getInstance();
        StringBuilder errors = new StringBuilder();
        if (registry.getMaterial(TFMaterialIds.SOUL_GOLD).getTier() != 3)
        {
            errors.append("soul gold tier ").append(registry.getMaterial(TFMaterialIds.SOUL_GOLD).getTier()).append("; ");
        }
        var head = registry.getMaterialStats(TFMaterialIds.SOUL_GOLD, HeadMaterialStats.ID).map(s -> (HeadMaterialStats) s).orElse(null);
        if (head == null || head.durability() != 350 || !near(head.miningSpeed(), 6.0f) || !near(head.attack(), 2.5f) || head.tier() != net.minecraft.world.item.Tiers.IRON)
        {
            errors.append("soul gold head ").append(head).append("; ");
        }
        var handle = registry.<slimeknights.tconstruct.tools.stats.HandleMaterialStats>getMaterialStats(
                TFMaterialIds.SOUL_GOLD, slimeknights.tconstruct.tools.stats.HandleMaterialStats.ID).orElse(null);
        if (handle == null || !near(handle.durability(), -0.20f) || !near(handle.attackDamage(), 0f)
                || !near(handle.meleeSpeed(), 0.10f) || !near(handle.miningSpeed(), -0.10f))
        {
            errors.append("soul gold handle ").append(handle).append("; ");
        }
        for (var stat : List.of(slimeknights.tconstruct.tools.stats.StatlessMaterialStats.BINDING.getIdentifier(),
                slimeknights.tconstruct.tools.stats.LimbMaterialStats.ID, slimeknights.tconstruct.tools.stats.GripMaterialStats.ID))
        {
            if (registry.getMaterialStats(TFMaterialIds.SOUL_GOLD, stat).isPresent())
            {
                errors.append("soul gold should not have ").append(stat).append("; ");
            }
        }
        for (var stat : List.of(HeadMaterialStats.ID, slimeknights.tconstruct.tools.stats.HandleMaterialStats.ID))
        {
            var traits = registry.getTraits(TFMaterialIds.SOUL_GOLD, stat).stream().map(ModifierEntry::getId).toList();
            if (!traits.equals(List.of(TFModifiers.VENGEANCE.getId())))
            {
                errors.append("soul gold ").append(stat).append(" traits ").append(traits).append("; ");
            }
        }
        if (!new ItemStack(TFItems.SOUL_GOLD.getIngot()).is(net.minecraft.tags.ItemTags.create(new net.minecraft.resources.ResourceLocation("forge", "ingots/soul_gold"))))
        {
            errors.append("soul gold ingot is not in forge:ingots/soul_gold; ");
        }
        // 合金：输出量 @ 温度，输入按名字排序
        var alloy = level.getRecipeManager().byKey(TinkerFighter.getResource("smeltery/alloys/molten_soul_gold")).orElse(null);
        String alloyText = alloy instanceof slimeknights.tconstruct.library.recipe.alloying.AlloyRecipe recipe
                ? net.minecraftforge.registries.ForgeRegistries.FLUIDS.getKey(recipe.getOutput().getFluid()).getPath() + recipe.getOutput().getAmount() + "@" + recipe.getTemperature() + " "
                        + recipe.getInputs().stream().map(input -> {
                            var fluid = input.fluid().getFluids().get(0);
                            return net.minecraftforge.registries.ForgeRegistries.FLUIDS.getKey(fluid.getFluid()).getPath() + fluid.getAmount();
                        }).sorted().toList()
                : "none";
        if (!alloyText.equals("molten_soul_gold180@800 [molten_gold90, viscous_soul250]"))
        {
            errors.append("alloy ").append(alloyText).append("; ");
        }
        // 熔融灵魂金：锭铸模 → 灵魂金锭（90mB），镐头铸模 → 灵魂金镐头（180mB）；锭熔化回 90mB，800 度
        ICastingContainer ingot = container(new ItemStack(slimeknights.tconstruct.smeltery.TinkerSmeltery.ingotCast.get()), TFFluids.MOLTEN_SOUL_GOLD.get());
        String ingotResult = level.getRecipeManager().getRecipeFor(TinkerRecipeTypes.CASTING_TABLE.get(), ingot, level)
                .map(recipe -> net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(recipe.assemble(ingot, level.registryAccess()).getItem()) + "/" + recipe.getFluidAmount(ingot)).orElse("none");
        if (!ingotResult.equals(TinkerFighter.getResource("soul_gold_ingot") + "/90"))
        {
            errors.append("ingot cast + molten soul gold -> ").append(ingotResult).append("; ");
        }
        ICastingContainer pickHead = container(new ItemStack(slimeknights.tconstruct.smeltery.TinkerSmeltery.pickHeadCast.get()), TFFluids.MOLTEN_SOUL_GOLD.get());
        String headResult = level.getRecipeManager().getRecipeFor(TinkerRecipeTypes.CASTING_TABLE.get(), pickHead, level)
                .map(recipe -> TinkerToolParts.pickHead.get().getMaterial(recipe.assemble(pickHead, level.registryAccess())).getId() + "/" + recipe.getFluidAmount(pickHead)).orElse("none");
        if (!headResult.equals(TFMaterialIds.SOUL_GOLD + "/180"))
        {
            errors.append("pick head cast + molten soul gold -> ").append(headResult).append("; ");
        }
        ItemStack ingotStack = new ItemStack(TFItems.SOUL_GOLD.getIngot());
        List<String> melting = new java.util.ArrayList<>();
        for (var recipe : level.getRecipeManager().getAllRecipesFor(TinkerRecipeTypes.MELTING.get()))
        {
            if (recipe instanceof slimeknights.tconstruct.library.recipe.melting.MeltingRecipe melt && melt.getInput().test(ingotStack))
            {
                melting.add(net.minecraftforge.registries.ForgeRegistries.FLUIDS.getKey(melt.getOutput().getFluid()).getPath() + melt.getOutput().getAmount() + "@" + melt.getTemperature());
            }
        }
        if (!melting.equals(List.of("molten_soul_gold90@800")))
        {
            errors.append("ingot melting ").append(melting).append("; ");
        }
        String material = level.getRecipeManager().getRecipeFor(TinkerRecipeTypes.MATERIAL.get(), (slimeknights.mantle.recipe.container.ISingleStackContainer) () -> ingotStack, level)
                .map(recipe -> recipe.getMaterial().getId() + "/" + recipe.getValue() + "/" + recipe.getNeeded()).orElse("none");
        if (!material.equals(TFMaterialIds.SOUL_GOLD + "/1/1"))
        {
            errors.append("soul gold ingot material -> ").append(material).append("; ");
        }
        report(helper, errors.isEmpty() ? null : errors.toString());
    }

    /*
     * 复仇：灵魂金镐头 + 灵魂金手柄 + 铁绑定结 = 复仇 II。
     * ① 打造前的 1 次死亡不算；打造后 6 次死亡只留最近 5 条（僵尸、B、B、骷髅、B）：对 B +30%、僵尸 +10%、骷髅 +10%、苦力怕 0；
     *    第 4 次之后才打造的第二把只有之后的 2 条（骷髅、B）：对 B +10%、僵尸 0
     * ② 死亡事件：来源是僵尸 → 记僵尸；摔死但刚被骷髅打过 → 按原版击杀归属记骷髅；自杀（即使刚被骷髅打过）、无人归属的摔死不记
     * ③ 工匠站取出成品：取出的玩家成为锻造者、起点 0；已有锻造者的武器加强化后不变
     * ④ 换掉灵魂金镐头仍有复仇 I，记录保留（对 B +15%）；再换掉手柄失去复仇，锻造者和起点清除
     * ⑤ 拿在背包里：刷新提示框用的 5 条记录副本；没有锻造者的复仇武器由持有者当锻造者
     */

    @GameTest(template = TEMPLATE, timeoutTicks = 40)
    public static void vengeance(GameTestHelper helper)
    {
        net.minecraft.server.level.ServerLevel level = helper.getLevel();
        net.minecraft.server.MinecraftServer server = level.getServer();
        VengeanceLedger ledger = VengeanceLedger.get(server);
        ModifierId vengeance = TFModifiers.VENGEANCE.getId();
        MaterialVariant soulGold = MaterialVariant.of((MaterialVariantId) TFMaterialIds.SOUL_GOLD);
        MaterialVariant iron = MaterialVariant.of((MaterialVariantId) MaterialIds.iron);
        Item pickaxe = TinkerTools.pickaxe.get();
        java.util.function.Supplier<ToolStack> newTool = () -> ToolStack.createTool(pickaxe, ((IModifiable) pickaxe).getToolDefinition(), MaterialNBT.of(soulGold, soulGold, iron));
        java.util.function.BiFunction<ToolStack, net.minecraft.world.entity.Entity, Integer> percent =
                (tool, target) -> Math.round(100 * VengeanceModifier.bonus(tool, tool.getModifierLevel(vengeance), target, server));
        StringBuilder log = new StringBuilder();

        // ① 记录、挤出、起点、伤害加成
        ToolStack first = newTool.get();
        ToolStack second = newTool.get();
        log.append(first.getModifierLevel(vengeance)).append(' ');
        java.util.UUID forger = java.util.UUID.randomUUID();
        net.minecraft.world.entity.player.Player enemy = helper.makeMockPlayer();
        net.minecraft.world.entity.Entity zombie = EntityType.ZOMBIE.create(level);
        net.minecraft.world.entity.Entity skeleton = EntityType.SKELETON.create(level);
        net.minecraft.world.entity.Entity creeper = EntityType.CREEPER.create(level);
        java.util.function.Consumer<net.minecraft.world.entity.Entity> kill = killer -> ledger.record(forger, VengeanceLedger.key(killer), VengeanceLedger.name(killer));
        kill.accept(enemy);
        VengeanceModifier.forge(first, forger, server);
        List.of(enemy, zombie, enemy, enemy).forEach(kill);
        VengeanceModifier.forge(second, forger, server);
        List.of(skeleton, enemy).forEach(kill);
        log.append(VengeanceModifier.records(first, server).size()).append(':').append(percent.apply(first, enemy)).append(',').append(percent.apply(first, zombie))
                .append(',').append(percent.apply(first, skeleton)).append(',').append(percent.apply(first, creeper)).append(' ')
                .append(VengeanceModifier.records(second, server).size()).append(':').append(percent.apply(second, enemy)).append(',').append(percent.apply(second, zombie)).append(' ');

        // ② 死亡事件
        net.minecraftforge.common.util.FakePlayer victim = net.minecraftforge.common.util.FakePlayerFactory.get(level,
                new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "tf_vengeance_victim"));
        ToolStack third = newTool.get();
        VengeanceModifier.forge(third, victim.getUUID(), server);
        net.minecraft.world.entity.monster.Zombie zombieMob = EntityType.ZOMBIE.create(level);
        net.minecraft.world.entity.monster.Skeleton skeletonMob = EntityType.SKELETON.create(level);
        var bus = net.minecraftforge.common.MinecraftForge.EVENT_BUS;
        bus.post(new net.minecraftforge.event.entity.living.LivingDeathEvent(victim, level.damageSources().mobAttack(zombieMob)));
        victim.setLastHurtByMob(skeletonMob);
        bus.post(new net.minecraftforge.event.entity.living.LivingDeathEvent(victim, level.damageSources().fall()));
        // 自杀：即使刚被骷髅打过也不记
        bus.post(new net.minecraftforge.event.entity.living.LivingDeathEvent(victim, level.damageSources().playerAttack(victim)));
        victim.setLastHurtByMob(null);
        bus.post(new net.minecraftforge.event.entity.living.LivingDeathEvent(victim, level.damageSources().fall()));
        log.append(String.join(",", VengeanceModifier.records(third, server).stream().map(VengeanceLedger.Entry::key).toList())).append(' ');

        // ③ 工匠站取出成品
        StationCraft crafted = craftAtStation(helper, new BlockPos(0, 1, 0), newTool.get().createStack(), new ItemStack(net.minecraft.world.item.Items.REDSTONE, 45));
        ToolStack craftedTool = ToolStack.from(crafted.result());
        log.append(crafted.player().getUUID().equals(VengeanceModifier.forger(craftedTool))).append(',')
                .append(craftedTool.getPersistentData().get(VengeanceModifier.SINCE, net.minecraft.nbt.CompoundTag::getLong)).append(' ');
        StationCraft upgraded = craftAtStation(helper, new BlockPos(1, 1, 0), first.createStack(), new ItemStack(net.minecraft.world.item.Items.REDSTONE, 45));
        log.append(forger.equals(VengeanceModifier.forger(ToolStack.from(upgraded.result())))).append(' ');

        // ④ 换部件
        StationCraft swapHead = craftAtStation(helper, new BlockPos(2, 1, 0), first.createStack(), TinkerToolParts.pickHead.get().withMaterial(MaterialIds.iron));
        ToolStack halfSwapped = ToolStack.from(swapHead.result());
        log.append(halfSwapped.getModifierLevel(vengeance)).append(',').append(forger.equals(VengeanceModifier.forger(halfSwapped))).append(',')
                .append(VengeanceModifier.records(halfSwapped, server).size()).append(',').append(percent.apply(halfSwapped, enemy)).append(' ');
        StationCraft swapHandle = craftAtStation(helper, new BlockPos(0, 1, 1), swapHead.result(), TinkerToolParts.toolHandle.get().withMaterial(MaterialIds.iron));
        ToolStack plain = ToolStack.from(swapHandle.result());
        log.append(plain.getModifierLevel(vengeance)).append(',').append(VengeanceModifier.forger(plain) == null).append(',')
                .append(plain.getPersistentData().contains(VengeanceModifier.SINCE)).append(' ');

        // ⑤ 背包刻
        net.minecraft.world.entity.player.Player holder = helper.makeMockPlayer();
        ItemStack held = first.createStack();
        held.inventoryTick(level, holder, 0, true);
        log.append(ToolStack.from(held).getPersistentData().getList(VengeanceModifier.RECORDS, net.minecraft.nbt.Tag.TAG_COMPOUND).size()).append(' ');
        ItemStack unforged = newTool.get().createStack();
        unforged.inventoryTick(level, holder, 1, false);
        log.append(holder.getUUID().equals(VengeanceModifier.forger(ToolStack.from(unforged)))).append(' ');

        String expected = "2 5:30,10,10,0 2:10,0 minecraft:zombie,minecraft:skeleton true,0 true 1,true,5,15 0,true,false 5 true ";
        report(helper, log.toString().equals(expected) ? null : "got \"" + log + "\", expected \"" + expected + "\"");
    }

    /*
     * 文字颜色（mantle/colors.json）：本模组每个材料（含两个变体）和每个词条都有颜色，
     * 否则工匠大百科的页面标题、工具提示里的名字会是默认色；也不留没有对应材料 / 词条的键
     */

    @GameTest(template = TEMPLATE)
    public static void textColors(GameTestHelper helper)
    {
        var mod = net.minecraftforge.fml.ModList.get().getModFileById(TinkerFighter.MOD_ID).getFile();
        java.util.Map<String, String> colors = new java.util.HashMap<>();
        try (var reader = java.nio.file.Files.newBufferedReader(mod.findResource("assets", TinkerFighter.MOD_ID, "mantle", "colors.json")))
        {
            flattenColors("", com.google.gson.JsonParser.parseReader(reader).getAsJsonObject(), colors);
        }
        catch (Exception e)
        {
            report(helper, "cannot read colors.json: " + e);
            return;
        }
        StringBuilder errors = new StringBuilder();
        java.util.Set<String> expected = new java.util.TreeSet<>();
        // 材料按定义文件列（联动材料如黑钢只在装了对应模组时才加载，但颜色要先备好）
        try (var files = java.nio.file.Files.list(mod.findResource("data", TinkerFighter.MOD_ID, "tinkering", "materials", "definition")))
        {
            files.map(path -> path.getFileName().toString()).filter(name -> name.endsWith(".json"))
                    .forEach(name -> expected.add("material." + TinkerFighter.MOD_ID + "." + name.substring(0, name.length() - 5)));
        }
        catch (Exception e)
        {
            report(helper, "cannot list material definitions: " + e);
            return;
        }
        MaterialRegistry.getInstance().getAllMaterials().stream().map(material -> material.getIdentifier())
                .filter(id -> id.getNamespace().equals(TinkerFighter.MOD_ID))
                .forEach(id -> expected.add("material." + id.getNamespace() + "." + id.getPath()));
        for (MaterialVariantId variant : List.of(TFMaterialIds.CLAY_COATED_STEEL_UNHEATED, TFMaterialIds.HIGH_SPEED_STEEL_PRECURSOR))
        {
            net.minecraft.resources.ResourceLocation location = variant.getLocation('.');
            expected.add("material." + location.getNamespace() + "." + location.getPath());
        }
        slimeknights.tconstruct.library.modifiers.ModifierManager.INSTANCE.getAllValues().map(modifier -> modifier.getId())
                .filter(id -> id.getNamespace().equals(TinkerFighter.MOD_ID))
                .forEach(id -> expected.add("modifier." + id.getNamespace() + "." + id.getPath()));
        if (expected.size() < 70)
        {
            errors.append("only ").append(expected.size()).append(" materials and modifiers found; ");
        }
        for (String key : expected)
        {
            String color = colors.get(key);
            if (color == null)
            {
                errors.append("no color for ").append(key).append("; ");
            }
            else if (!color.matches("#[0-9A-Fa-f]{6}"))
            {
                errors.append(key).append(" color ").append(color).append("; ");
            }
        }
        for (String key : colors.keySet())
        {
            if (!expected.contains(key))
            {
                errors.append("stale color key ").append(key).append("; ");
            }
        }
        report(helper, errors.isEmpty() ? null : errors.toString());
    }

    /** 和 Mantle 读 colors.json 的方式一样：嵌套对象的键用 "." 连起来，null 是分组注释 */
    private static void flattenColors(String prefix, com.google.gson.JsonObject json, java.util.Map<String, String> out)
    {
        for (var entry : json.entrySet())
        {
            String key = prefix.isEmpty() ? entry.getKey() : prefix + "." + entry.getKey();
            if (entry.getValue().isJsonObject())
            {
                flattenColors(key, entry.getValue().getAsJsonObject(), out);
            }
            else if (entry.getValue().isJsonPrimitive())
            {
                out.put(key, entry.getValue().getAsString());
            }
        }
    }

    /* 催情：满蓄力命中可繁殖的生物，剩余交配冷却减半（1 级）；不满蓄力不算，幼崽的成长时间不变 */

    @GameTest(template = TEMPLATE)
    public static void matchmaker(GameTestHelper helper)
    {
        net.minecraft.world.entity.player.Player player = helper.makeMockPlayer();
        Item pickaxe = TinkerTools.pickaxe.get();
        MaterialVariant wood = MaterialVariant.of((MaterialVariantId) MaterialIds.wood);
        ItemStack stack = ToolStack.createTool(pickaxe, ((IModifiable) pickaxe).getToolDefinition(),
                MaterialNBT.of(MaterialVariant.of((MaterialVariantId) TFMaterialIds.INDUCED_WOOD), wood, wood)).createStack();
        holdMainHand(player, stack);
        int level = ModifierUtil.getModifierLevel(stack, TFModifiers.MATCHMAKER.getId());
        net.minecraft.world.entity.animal.Cow cow = helper.spawn(EntityType.COW, new BlockPos(1, 1, 1));
        cow.setAge(6000);
        StringBuilder log = new StringBuilder();
        strikeAt(player, cow, 100);
        log.append(cow.getAge()).append(' ');
        strikeAt(player, cow, 3);
        log.append(cow.getAge()).append(' ');
        strikeAt(player, cow, 100);
        log.append(cow.getAge()).append(' ');
        net.minecraft.world.entity.animal.Cow calf = helper.spawn(EntityType.COW, new BlockPos(2, 1, 1));
        calf.setAge(-24000);
        strikeAt(player, calf, 100);
        log.append(calf.getAge());
        String expected = "3000 3000 1500 -24000";
        report(helper, level == 1 && expected.contentEquals(log) ? null : "matchmaker level " + level + ": ages \"" + log + "\", expected \"" + expected + "\"");
    }

    /** 攻击计时设成 ticker，用主手物品真实攻击一次（先去掉目标的无敌帧） */
    private static void strikeAt(net.minecraft.world.entity.player.Player player, net.minecraft.world.entity.LivingEntity target, int ticker)
    {
        target.invulnerableTime = 0;
        com.diacletia.tinkerfighter.content.modifier.LeverageModifier.setAttackStrengthTicker(player, ticker);
        player.attack(target);
    }

    /*
     * 凝裂的时间线（伤害倍率，1 级 = ×1.2）：开纹 → 未发亮时再命中只重新留纹 → 发亮后碎冰 → 伤害为 0 的命中不算 →
     * 别的玩家、没有凝裂的武器都碎不了 → 起跳让冰纹提前发亮、30 刻后消融 → 箭按发射工具的等级碎冰 → 消融后重新开纹；
     * 最后用真实攻击确认碎冰那一下的伤害 ×1.2
     */

    @GameTest(template = TEMPLATE, timeoutTicks = 200)
    public static void frostCrack(GameTestHelper helper)
    {
        net.minecraft.world.entity.player.Player player = helper.makeMockPlayer();
        net.minecraft.world.entity.player.Player other = helper.makeMockPlayer();
        ItemStack blade = sword(TFMaterialIds.ICE_JADE).createStack();
        holdMainHand(player, blade);
        holdMainHand(other, sword(TFMaterialIds.ICE_JADE).createStack());
        int level = ModifierUtil.getModifierLevel(blade, TFModifiers.FROST_CRACK.getId());
        net.minecraft.world.entity.monster.Zombie target = helper.spawn(EntityType.ZOMBIE, new BlockPos(1, 1, 1));
        net.minecraft.world.entity.monster.Zombie real = helper.spawn(EntityType.ZOMBIE, new BlockPos(3, 1, 1));
        // 时间线有 110 多刻：别让僵尸走出测试区（实体被卸载后冰纹会被清掉）
        target.setNoAi(true);
        real.setNoAi(true);
        var melee = player.damageSources().playerAttack(player);
        var otherMelee = other.damageSources().playerAttack(other);
        long start = helper.getLevel().getGameTime();
        StringBuilder log = new StringBuilder();
        float[] realHits = new float[2];
        java.util.function.BiConsumer<Long, Runnable> at = (tick, step) -> helper.runAfterDelay(tick, () -> {
            log.append(helper.getLevel().getGameTime() - start).append(':');
            step.run();
            log.append(' ');
        });
        java.util.function.BiFunction<net.minecraft.world.damagesource.DamageSource, Float, String> hit = (source, amount) -> {
            float result = com.diacletia.tinkerfighter.content.modifier.FrostCrackModifier.onHurt(target, source, amount);
            return amount <= 0 ? String.valueOf(result) : String.format("%.1f", result / amount);
        };
        at.accept(0L, () -> {
            log.append(hit.apply(melee, 10f));
            realHits[0] = realStrike(player, real);
        });
        at.accept(10L, () -> log.append(hit.apply(melee, 10f)));
        // 第 10 刻重新留纹：第 40 刻发亮
        at.accept(39L, () -> log.append(hit.apply(otherMelee, 10f)));
        at.accept(40L, () -> {
            log.append(hit.apply(melee, 0f));
            holdMainHand(player, new ItemStack(net.minecraft.world.item.Items.IRON_SWORD));
            log.append(',').append(hit.apply(melee, 10f));
            holdMainHand(player, blade);
            realHits[1] = realStrike(player, real);
        });
        at.accept(41L, () -> log.append(hit.apply(melee, 10f)).append(',').append(hit.apply(melee, 10f)));
        // 第 41 刻碎冰后又留纹（第 71 刻才发亮）；第 50 刻起跳，立即发亮，第 80 刻消融
        at.accept(50L, () -> {
            com.diacletia.tinkerfighter.content.modifier.FrostCrackModifier.onJump(target);
            var arrow = new net.minecraft.world.entity.projectile.Arrow(helper.getLevel(), player);
            com.diacletia.tinkerfighter.content.modifier.FrostCrackModifier.markArrow(arrow, 3);
            log.append(hit.apply(player.damageSources().arrow(arrow, player), 10f));
        });
        at.accept(51L, () -> log.append(hit.apply(melee, 10f)));
        // 第 51 刻留纹，第 81 刻发亮；第 82 刻起跳不改变已发亮的冰纹（第 111 刻消融）
        at.accept(82L, () -> com.diacletia.tinkerfighter.content.modifier.FrostCrackModifier.onJump(target));
        at.accept(110L, () -> log.append(com.diacletia.tinkerfighter.content.modifier.FrostCrackModifier.mark(target, player.getUUID()) != null));
        at.accept(111L, () -> log.append(com.diacletia.tinkerfighter.content.modifier.FrostCrackModifier.mark(target, player.getUUID()) != null)
                .append(',').append(hit.apply(melee, 10f)));
        helper.runAfterDelay(115, () -> {
            String expected = "0:1.0 10:1.0 39:1.0 40:0.0,1.0 41:1.2,1.0 50:1.6 51:1.0 82: 110:true 111:true,1.0 ";
            boolean realOk = realHits[0] > 0 && Math.abs(realHits[1] / realHits[0] - 1.2f) < 0.02f;
            // 第 111 刻冰纹已过期：mark() 不清理过期的冰纹，命中时才按过期处理（重新留纹，倍率 1.0）
            report(helper, level == 1 && expected.contentEquals(log) && realOk ? null
                    : "frost crack level " + level + ": got \"" + log + "\", expected \"" + expected + "\"; real hits " + realHits[0] + " -> " + realHits[1]);
        });
    }

    /** 满蓄力真实攻击一次，返回目标掉的血 */
    private static float realStrike(net.minecraft.world.entity.player.Player player, net.minecraft.world.entity.LivingEntity target)
    {
        float before = target.getHealth();
        strikeAt(player, target, 100);
        return before - target.getHealth();
    }

    /*
     * 藏锋：满蓄力持握 30 刻就绪并写下外观标记；换同名的另一把剑从 0 重新计时、清掉旧剑的标记；挥击清空；
     * 就绪的一击伤害 +2 × 等级 × 攻击倍率、击退 +0.20；弩装填后同样计时，就绪后同一刻射出的箭都带加成，命中时加到箭的伤害上
     */

    @GameTest(template = TEMPLATE)
    public static void concealedEdge(GameTestHelper helper)
    {
        net.minecraft.world.entity.player.Player player = helper.makeMockPlayer();
        ToolStack firstTool = sword(TFMaterialIds.JADEITE);
        ItemStack first = firstTool.createStack();
        ItemStack second = sword(TFMaterialIds.JADEITE).createStack();
        int level = ModifierUtil.getModifierLevel(first, TFModifiers.CONCEALED_EDGE.getId());
        StringBuilder log = new StringBuilder();
        holdMainHand(player, first);
        com.diacletia.tinkerfighter.content.modifier.LeverageModifier.setAttackStrengthTicker(player, 100);
        log.append(holdFor(player, 29)).append(' ');
        boolean marked = com.diacletia.tinkerfighter.content.modifier.ConcealedEdgeModifier.hasDisplay(first);
        log.append(holdFor(player, 1)).append(' ');
        holdMainHand(player, second);
        log.append(holdFor(player, 1)).append(' ');
        boolean moved = !com.diacletia.tinkerfighter.content.modifier.ConcealedEdgeModifier.hasDisplay(first)
                && com.diacletia.tinkerfighter.content.modifier.ConcealedEdgeModifier.hasDisplay(second);
        log.append(holdFor(player, 29)).append(' ');
        com.diacletia.tinkerfighter.content.modifier.LeverageModifier.setAttackStrengthTicker(player, 0);
        log.append(holdFor(player, 1)).append(' ');
        boolean swungClear = !com.diacletia.tinkerfighter.content.modifier.ConcealedEdgeModifier.hasDisplay(second);
        // 真实攻击：就绪的一击和普通满蓄力一击（各打一只新猪）
        holdMainHand(player, first);
        com.diacletia.tinkerfighter.content.modifier.LeverageModifier.setAttackStrengthTicker(player, 100);
        holdFor(player, 30);
        Pig readyPig = sturdyPig(helper, new BlockPos(1, 1, 1));
        float readyDamage = realStrike(player, readyPig);
        double readyPush = readyPig.getDeltaMovement().horizontalDistance();
        log.append(holdFor(player, 0)).append(' ');
        Pig plainPig = sturdyPig(helper, new BlockPos(2, 1, 1));
        float plainDamage = realStrike(player, plainPig);
        double plainPush = plainPig.getDeltaMovement().horizontalDistance();
        float bonus = 2 * level * firstTool.getMultiplier(slimeknights.tconstruct.library.tools.stat.ToolStats.ATTACK_DAMAGE);
        boolean hitOk = Math.abs(readyDamage - plainDamage - bonus) < 1e-3 && Math.abs(plainPush - 0.4) < 1e-3 && Math.abs(readyPush - 0.6) < 1e-3;
        // 弩：没装填不计时；装填后 30 刻就绪，同一刻射出的两支箭都带加成，之后的箭没有
        Item crossbowItem = TinkerTools.crossbow.get();
        ItemStack crossbow = ToolStack.createTool(crossbowItem, ((IModifiable) crossbowItem).getToolDefinition(),
                MaterialNBT.of(MaterialVariant.of((MaterialVariantId) TFMaterialIds.JADEITE), MaterialVariant.of((MaterialVariantId) MaterialIds.wood),
                        MaterialVariant.of((MaterialVariantId) MaterialIds.string))).createStack();
        holdMainHand(player, crossbow);
        log.append(holdFor(player, 30)).append(' ');
        ToolStack.from(crossbow).getPersistentData().put(slimeknights.tconstruct.library.tools.item.ranged.ModifiableCrossbowItem.KEY_CROSSBOW_AMMO,
                new ItemStack(net.minecraft.world.item.Items.ARROW).save(new net.minecraft.nbt.CompoundTag()));
        log.append(holdFor(player, 30)).append(' ');
        ToolStack crossbowTool = ToolStack.from(crossbow);
        ModifierEntry entry = crossbowTool.getModifier(TFModifiers.CONCEALED_EDGE.getId());
        var edge = TFModifiers.CONCEALED_EDGE.get();
        var key = com.diacletia.tinkerfighter.content.modifier.ConcealedEdgeModifier.ARROW_BONUS;
        var arrow = new net.minecraft.world.entity.projectile.Arrow(helper.getLevel(), player);
        var data = new slimeknights.tconstruct.library.tools.nbt.ModDataNBT();
        var data2 = new slimeknights.tconstruct.library.tools.nbt.ModDataNBT();
        var data3 = new slimeknights.tconstruct.library.tools.nbt.ModDataNBT();
        edge.onProjectileLaunch(crossbowTool, entry, player, arrow, arrow, data, true);
        edge.onProjectileLaunch(crossbowTool, entry, player, arrow, arrow, data2, false);
        log.append(holdFor(player, 0)).append(' ');
        helper.runAfterDelay(1, () -> edge.onProjectileLaunch(crossbowTool, entry, player, arrow, arrow, data3, true));
        Pig shot = helper.spawn(EntityType.PIG, new BlockPos(3, 1, 1));
        double baseBefore = arrow.getBaseDamage();
        edge.onProjectileHitEntity(slimeknights.tconstruct.library.tools.nbt.ModifierNBT.EMPTY, data, entry, arrow, new net.minecraft.world.phys.EntityHitResult(shot), player, shot);
        double added = (arrow.getBaseDamage() - baseBefore) * Math.max(arrow.getDeltaMovement().length(), 0.1);
        float knock = com.diacletia.tinkerfighter.content.modifier.ConcealedEdgeModifier.knockbackBonus(shot);
        float knockAgain = com.diacletia.tinkerfighter.content.modifier.ConcealedEdgeModifier.knockbackBonus(shot);
        boolean arrowOk = data2.getFloat(key) == 2 * entry.getLevel() && !data.contains(key) && Math.abs(added - 2 * entry.getLevel()) < 1e-4 && knock == 0.2f && knockAgain == 0;
        // 外观阶段：蓄势 1~10、闪光 11~18、保持 19
        int[] stages = {com.diacletia.tinkerfighter.content.modifier.ConcealedEdgeModifier.displayStage(com.diacletia.tinkerfighter.content.modifier.ConcealedEdgeModifier.NOT_HOLDING, 50),
                com.diacletia.tinkerfighter.content.modifier.ConcealedEdgeModifier.displayStage(100, 100),
                com.diacletia.tinkerfighter.content.modifier.ConcealedEdgeModifier.displayStage(100, 129),
                com.diacletia.tinkerfighter.content.modifier.ConcealedEdgeModifier.displayStage(100, 130),
                com.diacletia.tinkerfighter.content.modifier.ConcealedEdgeModifier.displayStage(100, 137),
                com.diacletia.tinkerfighter.content.modifier.ConcealedEdgeModifier.displayStage(100, 138),
                com.diacletia.tinkerfighter.content.modifier.ConcealedEdgeModifier.displayStage(100, 5000)};
        boolean stagesOk = java.util.Arrays.equals(stages, new int[] {0, 1, 10, 11, 18, 19, 19});
        helper.runAfterDelay(2, () -> {
            String expected = "29- 30R 1- 30R 0- 0- 0- 30R 0- ";
            boolean ok = level == 1 && entry.getLevel() == 1 && expected.contentEquals(log) && marked && moved && swungClear && hitOk && arrowOk && stagesOk
                    && !data3.contains(key);
            report(helper, ok ? null : "concealed edge levels " + level + "/" + entry.getLevel() + ": got \"" + log + "\", expected \"" + expected + "\""
                    + ", marked " + marked + ", moved " + moved + ", swing cleared " + swungClear
                    + String.format(", damage %.3f vs %.3f (bonus %.3f), push %.4f vs %.4f", readyDamage, plainDamage, bonus, readyPush, plainPush)
                    + ", arrow bonus " + data2.getFloat(key) + "/" + data.contains(key) + "/" + added + ", knockback " + knock + "/" + knockAgain
                    + ", late arrow " + data3.contains(key) + ", stages " + java.util.Arrays.toString(stages));
        });
    }

    /*
     * 斩杀的惩罚（黑钢要装灾变才加载，这里给铁剑加上斩杀）：没打死 → 挖掘疲劳 II 4 秒；已有时等级 +2、重新计时；
     * 打死不罚；同一刻两支箭只罚一次；别的来源的挖掘疲劳也 +2；等级封顶 127（一个字节）；被挡下的攻击（目标无敌）也算没打死
     */

    @GameTest(template = TEMPLATE)
    public static void executePenalty(GameTestHelper helper)
    {
        net.minecraft.world.entity.player.Player player = helper.makeMockPlayer();
        ToolStack tool = sword(MaterialIds.iron);
        tool.addModifier(TFModifiers.EXECUTE.getId(), 1);
        ItemStack stack = tool.createStack();
        holdMainHand(player, stack);
        ModifierEntry entry = ToolStack.from(stack).getModifier(TFModifiers.EXECUTE.getId());
        var fatigue = net.minecraft.world.effect.MobEffects.DIG_SLOWDOWN;
        Pig sturdy = sturdyPig(helper, new BlockPos(1, 1, 1));
        Pig weak = helper.spawn(EntityType.PIG, new BlockPos(3, 1, 1));
        StringBuilder log = new StringBuilder();
        Runnable record = () -> {
            var effect = player.getEffect(fatigue);
            log.append(effect == null ? "none" : effect.getAmplifier() + "/" + effect.getDuration()).append(' ');
        };
        float[] health = new float[2];
        helper.runAfterDelay(0, () -> strikeAt(player, sturdy, 100));
        helper.runAfterDelay(1, () -> {
            record.run();
            strikeAt(player, sturdy, 100);
        });
        helper.runAfterDelay(2, () -> {
            record.run();
            player.removeEffect(fatigue);
            weak.setHealth(1);
            strikeAt(player, weak, 100);
        });
        helper.runAfterDelay(3, () -> {
            record.run();
            for (int i = 0; i < 2; i++)
            {
                var arrow = new net.minecraft.world.entity.projectile.Arrow(helper.getLevel(), player);
                TFModifiers.EXECUTE.get().onProjectileHitEntity(slimeknights.tconstruct.library.tools.nbt.ModifierNBT.EMPTY,
                        new slimeknights.tconstruct.library.tools.nbt.ModDataNBT(), entry, arrow, new net.minecraft.world.phys.EntityHitResult(sturdy), player, sturdy);
            }
        });
        helper.runAfterDelay(4, () -> {
            record.run();
            player.removeEffect(fatigue);
            player.addEffect(new net.minecraft.world.effect.MobEffectInstance(fatigue, 6000, 2));
            strikeAt(player, sturdy, 100);
        });
        helper.runAfterDelay(5, () -> {
            record.run();
            player.removeEffect(fatigue);
            player.addEffect(new net.minecraft.world.effect.MobEffectInstance(fatigue, 10, 126));
            strikeAt(player, sturdy, 100);
        });
        helper.runAfterDelay(6, () -> {
            record.run();
            player.removeEffect(fatigue);
            sturdy.setInvulnerable(true);
            health[0] = sturdy.getHealth();
            strikeAt(player, sturdy, 100);
            health[1] = sturdy.getHealth();
        });
        helper.runAfterDelay(7, () -> {
            record.run();
            String expected = "1/80 3/80 none 1/80 4/80 127/80 1/80 ";
            boolean ok = expected.contentEquals(log) && !weak.isAlive() && health[0] == health[1] && health[0] < 100;
            report(helper, ok ? null : "execute penalty: got \"" + log + "\", expected \"" + expected + "\"; weak pig alive " + weak.isAlive()
                    + ", blocked hit health " + health[0] + " -> " + health[1]);
        });
    }

    /** 100 点生命的猪（伤害对比时不会被打死） */
    private static Pig sturdyPig(GameTestHelper helper, BlockPos pos)
    {
        Pig pig = helper.spawn(EntityType.PIG, pos);
        java.util.Objects.requireNonNull(pig.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH)).setBaseValue(100);
        pig.setHealth(100);
        return pig;
    }

    /** 模拟 ticks 个玩家 tick 结束，返回 "已持握刻数" + "R"（就绪）或 "-" */
    private static String holdFor(net.minecraft.world.entity.player.Player player, int ticks)
    {
        for (int i = 0; i < ticks; i++)
        {
            com.diacletia.tinkerfighter.content.modifier.ConcealedEdgeModifier.onPlayerTickEnd(player);
        }
        return com.diacletia.tinkerfighter.content.modifier.ConcealedEdgeModifier.holdTicks(player)
                + (com.diacletia.tinkerfighter.content.modifier.ConcealedEdgeModifier.isReady(player) ? "R" : "-");
    }

    /** 模拟玩家不会 tick，换主手物品时手动换上物品的属性修饰（攻击力、攻速） */
    private static void holdMainHand(net.minecraft.world.entity.player.Player player, ItemStack stack)
    {
        player.getAttributes().removeAttributeModifiers(player.getMainHandItem().getAttributeModifiers(EquipmentSlot.MAINHAND));
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, stack);
        player.getAttributes().addTransientAttributeModifiers(stack.getAttributeModifiers(EquipmentSlot.MAINHAND));
    }

    private static ToolStack sword(MaterialId blade)
    {
        Item item = TinkerTools.sword.get();
        MaterialNBT materials = MaterialNBT.of(MaterialVariant.of((MaterialVariantId) blade), MaterialVariant.of((MaterialVariantId) MaterialIds.wood), MaterialVariant.of((MaterialVariantId) MaterialIds.wood));
        return ToolStack.createTool(item, ((IModifiable) item).getToolDefinition(), materials);
    }

    /*
     * 匠魂位移技能冷却：基础秒数 / 拉弓速度，成功时开始；冷却中拦下右键 / 头盔快捷键；
     * 抓钩冷却中抛出的只是普通鱼钩；末影传送换位时不算目标的冷却
     */

    @GameTest(template = TEMPLATE)
    public static void mobilityCooldowns(GameTestHelper helper)
    {
        StringBuilder log = new StringBuilder();
        var right = slimeknights.tconstruct.library.modifiers.hook.interaction.InteractionSource.RIGHT_CLICK;
        var hand = net.minecraft.world.InteractionHand.MAIN_HAND;
        var interactHook = slimeknights.tconstruct.library.modifiers.ModifierHooks.GENERAL_INTERACT;
        var armorHook = slimeknights.tconstruct.library.modifiers.ModifierHooks.ARMOR_INTERACT;
        MaterialVariant iron = MaterialVariant.of((MaterialVariantId) MaterialIds.iron);
        Item pickaxe = TinkerTools.pickaxe.get();
        // 弹弓类：铁镐（没有拉弓速度，按 1 算）上加这个技能和另一个弹弓技能
        for (MobilityAbility ability : List.of(MobilityAbility.BONKING, MobilityAbility.FLINGING, MobilityAbility.SPRINGING, MobilityAbility.WARPING))
        {
            net.minecraft.world.entity.player.Player player = helper.makeMockPlayer();
            ToolStack tool = ToolStack.createTool(pickaxe, ((IModifiable) pickaxe).getToolDefinition(), MaterialNBT.of(iron, iron, iron));
            ModifierId otherId = ability == MobilityAbility.BONKING ? MobilityAbility.FLINGING.id() : MobilityAbility.BONKING.id();
            tool.addModifier(ability.id(), 1);
            tool.addModifier(otherId, 1);
            ModifierEntry entry = tool.getModifiers().getEntry(ability.id());
            ModifierEntry other = tool.getModifiers().getEntry(otherId);
            var before = entry.getHook(interactHook).onToolUse(tool, entry, player, hand, right);
            // 另一个技能弹出：不算这个技能的冷却
            slimeknights.tconstruct.library.modifiers.hook.special.sling.SlingLaunchModifierHook.afterSlingLaunch(tool, player, player, other, 1, 1, net.minecraft.world.phys.Vec3.ZERO);
            boolean stillReady = ability.isReady(player);
            slimeknights.tconstruct.library.modifiers.hook.special.sling.SlingLaunchModifierHook.afterSlingLaunch(tool, player, player, entry, 1, 1, net.minecraft.world.phys.Vec3.ZERO);
            int ticks = TFCooldowns.remaining(player, ability.effect());
            var during = entry.getHook(interactHook).onToolUse(tool, entry, player, hand, right);
            boolean helmet = entry.getHook(armorHook).startInteract(tool, entry, player, EquipmentSlot.HEAD, slimeknights.mantle.client.TooltipKey.NORMAL);
            float overlay = TFCooldowns.overlayFraction(player, tool.createStack());
            log.append(ability.id().getPath()).append(':').append(before).append(',').append(stillReady).append(',').append(ticks)
                    .append(',').append(during).append(',').append(helmet).append(',').append(overlay).append(' ');
        }

        // 抓钩：钓鱼竿（快速装填 II 改了拉弓速度）
        net.minecraft.world.entity.player.Player angler = helper.makeMockPlayer();
        Item rodItem = TinkerTools.fishingRod.get();
        ToolStack rod = ToolStack.createTool(rodItem, ((IModifiable) rodItem).getToolDefinition(), MaterialNBT.of(MaterialVariant.of((MaterialVariantId) MaterialIds.wood),
                MaterialVariant.of((MaterialVariantId) MaterialIds.string), MaterialVariant.of((MaterialVariantId) MaterialIds.flint)));
        rod.addModifier(MobilityAbility.GRAPPLE.id(), 1);
        rod.addModifier(slimeknights.tconstruct.tools.data.ModifierIds.quickCharge, 2);
        float draw = rod.getStats().get(slimeknights.tconstruct.library.tools.stat.ToolStats.DRAW_SPEED);
        ModifierEntry grapple = rod.getModifiers().getEntry(MobilityAbility.GRAPPLE.id());
        var first = new slimeknights.tconstruct.tools.entity.CombatFishingHook(angler, helper.getLevel(), 0, 0, 1, 0);
        first.setGrapple(slimeknights.tconstruct.tools.entity.CombatFishingHook.GrappleType.DASH);
        grapple.getHook(slimeknights.tconstruct.library.modifiers.ModifierHooks.PROJECTILE_LAUNCH).onProjectileLaunch(rod, grapple, angler, first, null, new slimeknights.tconstruct.library.tools.nbt.ModDataNBT(), true);
        String ready = com.diacletia.tinkerfighter.content.modifier.GrappleCooldownModule.READY;
        boolean flagged = first.getPersistentData().getBoolean(ready) && isGrapple(first);
        // 挂在方块上收竿：开始冷却
        grapple.getHook(slimeknights.tconstruct.library.modifiers.ModifierHooks.LAUNCHER_HIT).onLauncherHitBlock(rod, grapple, first, angler, BlockPos.ZERO);
        int grappleTicks = TFCooldowns.remaining(angler, MobilityAbility.GRAPPLE.effect());
        // 已经拉过的钩子：收竿前去掉抓钩
        angler.fishing = first;
        com.diacletia.tinkerfighter.content.modifier.GrappleCooldownModule.beforeRetrieve(angler);
        boolean spentGrapple = isGrapple(first);
        // 冷却中抛出的钩子：没有抓钩，也没有标记
        var second = new slimeknights.tconstruct.tools.entity.CombatFishingHook(angler, helper.getLevel(), 0, 0, 1, 0);
        second.setGrapple(slimeknights.tconstruct.tools.entity.CombatFishingHook.GrappleType.DASH);
        grapple.getHook(slimeknights.tconstruct.library.modifiers.ModifierHooks.PROJECTILE_LAUNCH).onProjectileLaunch(rod, grapple, angler, second, null, new slimeknights.tconstruct.library.tools.nbt.ModDataNBT(), true);
        log.append("grapple:").append(flagged).append(',').append(Math.abs(draw - 1) > 1e-3).append(',').append(grappleTicks == Math.round(300 / draw))
                .append(',').append(spentGrapple).append(',').append(isGrapple(second) || second.getPersistentData().contains(ready)).append(' ');

        // 末影传送：使用者传送开始冷却；紧接着目标被送回使用者原位置不算目标的冷却；冷却中取消
        net.minecraft.world.entity.player.Player user = helper.makeMockPlayer();
        user.setPos(helper.absoluteVec(new net.minecraft.world.phys.Vec3(1.5, 1, 1.5)));
        Pig pig = helper.spawn(EntityType.PIG, new BlockPos(3, 1, 3));
        ModifierEntry ender = new ModifierEntry(MobilityAbility.ENDERPORTING.id(), 1);
        net.minecraft.world.phys.Vec3 from = user.position();
        boolean userFirst = enderport(user, pig.position(), ender);
        int enderTicks = TFCooldowns.remaining(user, MobilityAbility.ENDERPORTING.effect());
        boolean swap = enderport(pig, from.add(0, -1, 0), ender);
        boolean pigReady = MobilityAbility.ENDERPORTING.isReady(pig);
        boolean userAgain = enderport(user, pig.position(), ender);
        // 别的词条发的同类事件不管
        boolean otherModifier = enderport(user, pig.position(), new ModifierEntry(slimeknights.tconstruct.tools.data.ModifierIds.enderclearance, 1));
        // 猪自己传送（落点不是谁的原位置）：照常算猪的冷却
        boolean pigOwn = enderport(pig, from.add(4, 0, 4), ender);
        boolean pigCooling = !MobilityAbility.ENDERPORTING.isReady(pig);
        // 冷却按手里带末影传送的工具的拉弓速度算
        ToolStack enderRod = rod.copy();
        enderRod.addModifier(MobilityAbility.ENDERPORTING.id(), 1);
        user.setItemInHand(hand, enderRod.createStack());
        boolean drawFromHand = Math.abs(com.diacletia.tinkerfighter.event.MobilityCooldownEvents.enderportingDrawSpeed(user) - draw) < 1e-6;
        log.append("ender:").append(userFirst).append(',').append(enderTicks).append(',').append(swap).append(pigReady).append(',').append(userAgain)
                .append(',').append(otherModifier).append(',').append(pigOwn).append(pigCooling).append(',').append(drawFromHand);

        String expected = "bonking:SUCCESS,true,200,CONSUME,true,1.0 flinging:SUCCESS,true,300,CONSUME,true,1.0 "
                + "springing:SUCCESS,true,400,CONSUME,true,1.0 warping:SUCCESS,true,400,CONSUME,true,1.0 "
                + "grapple:true,true,true,false,false ender:true,600,truetrue,false,true,truetrue,true";
        report(helper, log.toString().equals(expected) ? null : "got " + log + " (rod draw speed " + draw + ")");
    }

    /*
     * 冰冻每次叠 2 秒（+80）、上限 4 + 4 × 等级 秒（覆盖 tconstruct:freezing）。冰冻 III 剑：上限 16 秒 = 140 + 640 = 780；
     * 第一刀先补到完全冻结 140 再加 80 = 220，第二刀 300；740 时再砍封顶 780、再砍仍 780；已经冻得更久（2000）时不缩短；
     * 箭：III 两支 220 → 300；I 级（上限 460）打到 600 的目标不缩短，打到 400 的目标封顶 460；
     * 护甲反击（胸甲、护腿各 7 级，概率 105% 必定触发，上限 32 秒 = 1420）：两件各叠 2 秒 → 300；1400 时两件都触发也只到 1420
     */

    @GameTest(template = TEMPLATE)
    public static void freezingCapped(GameTestHelper helper)
    {
        ModifierId freezing = new ModifierId("tconstruct", "freezing");
        net.minecraft.world.entity.player.Player player = helper.makeMockPlayer();
        ToolStack tool = sword(MaterialIds.iron);
        tool.addModifier(freezing, 3);
        ItemStack stack = tool.createStack();
        holdMainHand(player, stack);
        ModifierEntry entry = ToolStack.from(stack).getModifier(freezing);
        ToolStack weak = sword(MaterialIds.iron);
        weak.addModifier(freezing, 1);
        ModifierEntry weakEntry = ToolStack.from(weak.createStack()).getModifier(freezing);
        Pig target = sturdyPig(helper, new BlockPos(1, 1, 1));
        Pig defender = sturdyPig(helper, new BlockPos(4, 1, 1));
        for (ArmorItem.Type type : new ArmorItem.Type[] {ArmorItem.Type.CHESTPLATE, ArmorItem.Type.LEGGINGS})
        {
            Item item = TinkerTools.plateArmor.get(type);
            ToolStack armor = ToolStack.createTool(item, ((IModifiable) item).getToolDefinition(),
                    MaterialNBT.of(MaterialVariant.of((MaterialVariantId) MaterialIds.iron), MaterialVariant.of((MaterialVariantId) MaterialIds.iron)));
            armor.addModifier(freezing, 7);
            defender.setItemSlot(type.getSlot(), armor.createStack());
        }
        helper.runAfterDelay(1, () -> {
            StringBuilder log = new StringBuilder();
            Runnable strike = () -> {
                strikeAt(player, target, 100);
                log.append(target.getTicksFrozen()).append(' ');
            };
            strike.run();
            strike.run();
            target.setTicksFrozen(740);
            strike.run();
            strike.run();
            target.setTicksFrozen(2000);
            strike.run();

            var projectileHook = entry.getModifier().getHook(slimeknights.tconstruct.library.modifiers.ModifierHooks.PROJECTILE_HIT);
            java.util.function.Consumer<ModifierEntry> shoot = level -> {
                var arrow = new net.minecraft.world.entity.projectile.Arrow(helper.getLevel(), player);
                projectileHook.onProjectileHitEntity(slimeknights.tconstruct.library.tools.nbt.ModifierNBT.EMPTY,
                        new slimeknights.tconstruct.library.tools.nbt.ModDataNBT(), level, arrow, new net.minecraft.world.phys.EntityHitResult(target), player, target);
            };
            target.setTicksFrozen(0);
            shoot.accept(entry);
            shoot.accept(entry);
            log.append(target.getTicksFrozen()).append(' ');
            target.setTicksFrozen(600);
            shoot.accept(weakEntry);
            log.append(target.getTicksFrozen()).append(' ');
            target.setTicksFrozen(400);
            shoot.accept(weakEntry);
            log.append(target.getTicksFrozen()).append(' ');

            player.setTicksFrozen(0);
            defender.invulnerableTime = 0;
            defender.hurt(helper.getLevel().damageSources().playerAttack(player), 1);
            log.append(player.getTicksFrozen()).append(' ');
            player.setTicksFrozen(1400);
            defender.invulnerableTime = 0;
            defender.hurt(helper.getLevel().damageSources().playerAttack(player), 1);
            log.append(player.getTicksFrozen());
            report(helper, log.toString().equals("220 300 780 780 2000 300 600 460 300 1420") ? null : "got " + log);
        });
    }

    private static boolean isGrapple(slimeknights.tconstruct.tools.entity.CombatFishingHook hook)
    {
        try
        {
            var method = slimeknights.tconstruct.tools.entity.CombatFishingHook.class.getDeclaredMethod("isGrapple");
            method.setAccessible(true);
            return (boolean) method.invoke(hook);
        }
        catch (ReflectiveOperationException e)
        {
            throw new IllegalStateException(e);
        }
    }

    /** 发一次末影传送事件，返回是否没被取消 */
    @SuppressWarnings("deprecation")
    private static boolean enderport(net.minecraft.world.entity.Entity entity, net.minecraft.world.phys.Vec3 target, ModifierEntry modifier)
    {
        var event = new slimeknights.tconstruct.library.events.teleport.EnderportingTeleportEvent(entity, target.x, target.y, target.z, modifier);
        return !net.minecraftforge.common.MinecraftForge.EVENT_BUS.post(event);
    }

    private static ICastingContainer container(ItemStack stack, Fluid fluid)
    {
        return new ICastingContainer()
        {
            @Override
            public Fluid getFluid()
            {
                return fluid;
            }

            @Override
            public ItemStack getStack()
            {
                return stack;
            }
        };
    }
}
