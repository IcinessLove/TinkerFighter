package com.diacletia.tinkerfighter.gametest;

import com.diacletia.tinkerfighter.TinkerFighter;
import com.diacletia.tinkerfighter.content.effect.BleedingEffect;
import com.diacletia.tinkerfighter.content.modifier.VirulenceModifier;
import com.diacletia.tinkerfighter.library.TFMaterialIds;
import com.diacletia.tinkerfighter.registry.TFEffects;
import com.diacletia.tinkerfighter.registry.TFModifiers;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.registries.ForgeRegistries;
import slimeknights.tconstruct.library.materials.definition.MaterialId;
import slimeknights.tconstruct.library.materials.definition.MaterialVariant;
import slimeknights.tconstruct.library.materials.definition.MaterialVariantId;
import slimeknights.tconstruct.library.tools.item.IModifiable;
import slimeknights.tconstruct.library.tools.nbt.MaterialNBT;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;
import slimeknights.tconstruct.tools.TinkerTools;
import slimeknights.tconstruct.tools.data.material.MaterialIds;

import java.util.List;

@GameTestHolder(TinkerFighter.MOD_ID)
@PrefixGameTestTemplate(false)
public final class VirulenceTests
{
    private static MaterialVariant part(MaterialId id)
    {
        return MaterialVariant.of((MaterialVariantId)id);
    }

    private static ItemStack shield()
    {
        net.minecraft.world.item.Item shield = TinkerTools.plateShield.get();
        return ToolStack.createTool(shield, ((IModifiable)shield).getToolDefinition(),
                MaterialNBT.of(part(TFMaterialIds.TOXIC_BONE), part(MaterialIds.iron))).createStack();
    }

    private static void expect(GameTestHelper helper, LivingEntity wearer, MobEffect type, int ticks, int amplifier)
    {
        var effect = wearer.getEffect(type);
        helper.assertTrue(effect != null && effect.getAmplifier() == amplifier && effect.getDuration() == ticks,
                "expected " + type + " amp " + amplifier + " duration " + ticks + ", got " + effect);
    }

    @GameTest(template = "empty")
    public static void virulenceShield(GameTestHelper helper)
    {
        var wearer = helper.spawn(EntityType.PIG, new BlockPos(1, 1, 1));
        var offhand = shield();
        wearer.setItemSlot(EquipmentSlot.OFFHAND, offhand);
        helper.assertTrue(VirulenceModifier.coreCount(wearer) == 1, "offhand shield contributes one core");
        for (var toxin : List.of(MobEffects.POISON, MobEffects.WITHER))
        {
            wearer.addEffect(new MobEffectInstance(toxin, 75, 0));
            expect(helper, wearer, toxin, 75, 1);
            wearer.addEffect(new MobEffectInstance(toxin, 200, 6));
            wearer.addEffect(new MobEffectInstance(toxin, 20, 0));
            expect(helper, wearer, toxin, 200, 6);
            wearer.removeEffect(toxin);
        }
        wearer.setItemSlot(EquipmentSlot.MAINHAND, shield());
        helper.assertTrue(VirulenceModifier.coreCount(wearer) == 2, "both hands contribute");
        wearer.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        wearer.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
        wearer.addEffect(new MobEffectInstance(MobEffects.POISON, 60, 0));
        expect(helper, wearer, MobEffects.POISON, 60, 0);
        helper.succeed();
    }

    private static void equipLaminar(GameTestHelper helper, LivingEntity wearer)
    {
        var iron = part(MaterialIds.iron);
        var leather = part(new MaterialId("tconstruct:leather"));
        var parts = MaterialNBT.of(iron, iron, part(TFMaterialIds.TOXIC_BONE), leather, leather);
        for (var slot : List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET))
        {
            String piece = switch (slot)
            {
                case HEAD -> "helmet";
                case CHEST -> "chestplate";
                case LEGS -> "leggings";
                default -> "boots";
            };
            var item = ForgeRegistries.ITEMS.getValue(new ResourceLocation("tinkers_things", "laminar_" + piece));
            var tool = ToolStack.createTool(item, ((IModifiable)item).getToolDefinition(), parts);
            helper.assertTrue(tool.getModifierLevel(TFModifiers.VIRULENCE.getId()) == 1, "laminar core: " + piece);
            wearer.setItemSlot(slot, tool.createStack());
        }
    }

    @GameTest(template = "empty")
    public static void virulenceLaminar(GameTestHelper helper)
    {
        if (!ModList.get().isLoaded("tinkers_things"))
        {
            helper.succeed();
            return;
        }
        var pig = helper.spawn(EntityType.PIG, new BlockPos(1, 1, 1));
        equipLaminar(helper, pig);
        helper.assertTrue(VirulenceModifier.coreCount(pig) == 4, "four laminar cores guarantee conversion");
        var incoming = new MobEffectInstance(MobEffects.WEAKNESS, 87, 3, true, false, false);
        pig.addEffect(incoming);
        expect(helper, pig, MobEffects.POISON, 87, 1);
        var poison = pig.getEffect(MobEffects.POISON);
        helper.assertTrue(!pig.hasEffect(MobEffects.WEAKNESS) && poison.isAmbient() && !poison.isVisible() && !poison.showIcon(),
                "replace the debuff and preserve visibility");
        pig.addEffect(new MobEffectInstance(TFEffects.WITHER_HEART_COOLDOWN.get(), 80));
        pig.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 40));
        expect(helper, pig, TFEffects.WITHER_HEART_COOLDOWN.get(), 80, 0);
        expect(helper, pig, MobEffects.MOVEMENT_SPEED, 40, 0);

        pig.removeEffect(MobEffects.POISON);
        BleedingEffect.addBleed(pig, 3, null);
        helper.assertTrue(pig.hasEffect(MobEffects.POISON) && !pig.hasEffect(TFEffects.BLEEDING.get())
                && BleedingEffect.getPool(pig) == 0, "converted bleeding cannot leave a damage pool");
        var second = helper.spawn(EntityType.PIG, new BlockPos(1, 1, 2));
        BleedingEffect.addBleed(second, 2, null);
        equipLaminar(helper, second);
        BleedingEffect.addBleed(second, 4, null);
        helper.assertTrue(second.hasEffect(MobEffects.POISON) && second.hasEffect(TFEffects.BLEEDING.get())
                && BleedingEffect.getPool(second) == 2, "converted extension must preserve only the old bleed pool");

        var zombie = helper.spawn(EntityType.ZOMBIE, new BlockPos(2, 1, 1));
        equipLaminar(helper, zombie);
        zombie.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60));
        helper.assertTrue(!zombie.hasEffect(MobEffects.POISON) && !zombie.hasEffect(MobEffects.MOVEMENT_SLOWDOWN),
                "converted debuffs must respect poison immunity");
        helper.succeed();
    }
}
