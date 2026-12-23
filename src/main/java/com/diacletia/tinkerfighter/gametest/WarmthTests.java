package com.diacletia.tinkerfighter.gametest;

import com.diacletia.tinkerfighter.TinkerFighter;
import com.diacletia.tinkerfighter.content.modifier.CappedFreezingAttackModule;
import com.diacletia.tinkerfighter.registry.TFModifiers;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler.FluidAction;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import slimeknights.tconstruct.fluids.TinkerFluids;
import slimeknights.tconstruct.library.materials.definition.MaterialVariant;
import slimeknights.tconstruct.library.materials.definition.MaterialVariantId;
import slimeknights.tconstruct.library.modifiers.fluid.FluidEffectContext;
import slimeknights.tconstruct.library.modifiers.fluid.FluidEffectManager;
import slimeknights.tconstruct.library.tools.nbt.MaterialNBT;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;
import slimeknights.tconstruct.tools.TinkerTools;
import slimeknights.tconstruct.tools.data.material.MaterialIds;

@GameTestHolder(TinkerFighter.MOD_ID)
@PrefixGameTestTemplate(false)
public class WarmthTests
{
    private static Pig equip(GameTestHelper helper, int pieces)
    {
        Pig target = helper.spawn(EntityType.PIG, new BlockPos(1, 1, 1));
        target.setNoAi(true);
        target.setNoGravity(true);
        target.tickCount = 1; // 逐步推进 aiStep，避开每 40 刻的冻伤判定。
        var iron = MaterialVariant.of((MaterialVariantId)MaterialIds.iron);
        for (int i = 0; i < pieces; i++)
        {
            ArmorItem.Type type = ArmorItem.Type.values()[i];
            var item = TinkerTools.plateArmor.get(type);
            var armor = ToolStack.createTool(item, item.getToolDefinition(), MaterialNBT.of(iron, iron));
            armor.addModifier(TFModifiers.WARMTH, 1);
            target.setItemSlot(type.getSlot(), armor.createStack());
        }
        helper.assertTrue(target.canFreeze(), "Warmth should not grant freeze immunity");
        return target;
    }

    private static int thawUntil(LivingEntity target, int threshold)
    {
        int ticks = 0;
        while (target.getTicksFrozen() > threshold && ticks < 250)
        {
            target.aiStep();
            ticks++;
        }
        return ticks;
    }

    @GameTest(template = "empty")
    public static void warmthCombatAndSnow(GameTestHelper helper)
    {
        int[] combatTicks = {160, 96, 58, 35, 21};
        int[] residualTicks = {70, 42, 26, 16, 10};
        for (int pieces = 0; pieces <= 4; pieces++)
        {
            Pig target = equip(helper, pieces);
            int required = target.getTicksRequiredToFreeze();
            // 近战、箭矢与反击共用的入口。每次 +2 秒，最多 8 秒，减时只在解冻时生效。
            for (int i = 0; i < 6; i++) CappedFreezingAttackModule.stack(target, 2, 8);
            helper.assertTrue(target.getTicksFrozen() == required + 320, "changed freeze cap");
            int ticks = thawUntil(target, required);
            helper.assertTrue(ticks == combatTicks[pieces], "combat thaw with " + pieces + " pieces took " + ticks);

            target.setTicksFrozen(required - 1);
            target.setIsInPowderSnow(true);
            target.aiStep();
            helper.assertTrue(target.getTicksFrozen() == required, "Warmth changed natural buildup");
            target.setIsInPowderSnow(false);
            ticks = thawUntil(target, 0);
            helper.assertTrue(ticks == residualTicks[pieces], "powder snow thaw with " + pieces + " pieces took " + ticks);
            target.discard();
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void warmthFluidAndTravelers(GameTestHelper helper)
    {
        var target = equip(helper, 1);
        var snow = TinkerFluids.powderedSnow.get();
        var effects = FluidEffectManager.INSTANCE.find(snow);
        var ctx = FluidEffectContext.builder(helper.getLevel()).user(helper.makeMockPlayer()).target(target, target);
        var charge = new FluidStack(snow, effects.getAmount(snow));
        effects.applyToEntity(charge, 1, ctx, FluidAction.EXECUTE);
        int required = target.getTicksRequiredToFreeze();
        helper.assertTrue(target.getTicksFrozen() == required + 80, "expected one powdered snow application");
        helper.assertTrue(thawUntil(target, required) == 24, "two seconds should thaw in 1.2s");
        target.setTicksFrozen(0);
        target.setItemSlot(EquipmentSlot.FEET, new ItemStack(TinkerTools.travelersGear.get(ArmorItem.Type.BOOTS)));
        helper.assertTrue(!target.canFreeze(), "travelers gear must remain immune");
        effects.applyToEntity(charge, 1, ctx, FluidAction.EXECUTE);
        helper.assertTrue(target.getTicksFrozen() == 0, "powdered snow bypassed travelers immunity");
        helper.succeed();
    }
}
