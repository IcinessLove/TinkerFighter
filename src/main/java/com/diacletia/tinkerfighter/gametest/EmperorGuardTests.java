package com.diacletia.tinkerfighter.gametest;

import com.diacletia.tinkerfighter.TinkerFighter;
import com.diacletia.tinkerfighter.library.TFMaterialIds;
import com.diacletia.tinkerfighter.registry.TFModifiers;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.registries.ForgeRegistries;
import slimeknights.tconstruct.library.materials.definition.MaterialId;
import slimeknights.tconstruct.library.materials.definition.MaterialVariant;
import slimeknights.tconstruct.library.materials.definition.MaterialVariantId;
import slimeknights.tconstruct.library.modifiers.modules.capacity.OverslimeModule;
import slimeknights.tconstruct.library.tools.item.IModifiable;
import slimeknights.tconstruct.library.tools.nbt.MaterialNBT;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;
import slimeknights.tconstruct.tools.TinkerTools;
import slimeknights.tconstruct.tools.data.material.MaterialIds;

import java.util.UUID;

@GameTestHolder(TinkerFighter.MOD_ID)
@PrefixGameTestTemplate(false)
public final class EmperorGuardTests
{
    private static MaterialVariant material(MaterialId id)
    {
        return MaterialVariant.of((MaterialVariantId)id);
    }

    private static ItemStack equip(GameTestHelper helper, LivingEntity wearer, EquipmentSlot slot, Item item,
                                   MaterialNBT materials, int expectedLevel, int slime)
    {
        var armor = ToolStack.createTool(item, ((IModifiable)item).getToolDefinition(), materials);
        helper.assertTrue(armor.getModifierLevel(TFModifiers.SLIME_GUARD.getId()) == expectedLevel,
                "slime guard level " + armor.getModifierList());
        helper.assertTrue(OverslimeModule.getCapacity(armor) >= slime, "insufficient overslime capacity");
        OverslimeModule.INSTANCE.setAmountRaw(armor.getPersistentData(), slime);
        var stack = armor.createStack();
        wearer.setItemSlot(slot, stack);
        return stack;
    }

    private static int remaining(ItemStack armor)
    {
        return OverslimeModule.INSTANCE.getAmount(ToolStack.from(armor));
    }

    /** 直接给定护甲、保护与吸收生命结算后的伤害，不混入装备常规掉耐久造成的覆层消耗。 */
    private static float finalDamage(LivingEntity wearer, float amount)
    {
        var event = new LivingDamageEvent(wearer, wearer.damageSources().generic(), amount);
        MinecraftForge.EVENT_BUS.post(event);
        return event.getAmount();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void slimeGuardCooldown(GameTestHelper helper)
    {
        var pig = helper.spawn(EntityType.PIG, new BlockPos(1, 1, 1));
        pig.setNoAi(true);
        var emperor = material(TFMaterialIds.EMPEROR_SLIME);
        var chest = equip(helper, pig, EquipmentSlot.CHEST, TinkerTools.plateArmor.get(ArmorItem.Type.CHESTPLATE),
                MaterialNBT.of(emperor, material(MaterialIds.iron)), 1, 15);
        pig.setAbsorptionAmount(1);
        pig.hurt(pig.damageSources().magic(), 1);
        helper.assertTrue(pig.getAbsorptionAmount() == 0 && remaining(chest) == 15, "absorption must be spent before slime");
        helper.assertTrue(finalDamage(pig, 0) == 0 && remaining(chest) == 15, "zero damage should cost nothing");
        helper.assertTrue(finalDamage(pig, 3) == 2 && remaining(chest) == 14, "level I spends one to block one");
        helper.assertTrue(finalDamage(pig, 3) == 3 && remaining(chest) == 14, "no second proc in the same tick");
        var helmet = equip(helper, pig, EquipmentSlot.HEAD, TinkerTools.plateArmor.get(ArmorItem.Type.HELMET),
                MaterialNBT.of(emperor, material(MaterialIds.iron)), 1, 1);
        helper.assertTrue(finalDamage(pig, 3) == 2 && remaining(helmet) == 0, "per-piece cooldown");
        var copy = chest.copy();
        pig.setItemSlot(EquipmentSlot.CHEST, copy);
        helper.runAfterDelay(59, () -> helper.assertTrue(finalDamage(pig, 4) == 4 && remaining(copy) == 14,
                "cooldown must survive swapping until tick 60"));
        helper.runAfterDelay(60, () ->
        {
            float health = pig.getHealth();
            pig.setAbsorptionAmount(1);
            pig.hurt(pig.damageSources().magic(), 4);
            helper.assertTrue(pig.getHealth() == health - 2 && remaining(copy) == 13,
                    "tick 60: absorption and guard should each block one point of magic damage");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void slimeGuardKeepsNormalArmorWear(GameTestHelper helper)
    {
        // Forge FakePlayer 免疫伤害，这里需要走 Player 的真实盔甲磨损流程。
        var wearer = new Player(helper.getLevel(), helper.absolutePos(new BlockPos(1, 1, 1)), 0,
                new GameProfile(UUID.randomUUID(), "GuardWear"))
        {
            @Override public boolean isSpectator() { return false; }
            @Override public boolean isCreative() { return false; }
            @Override public boolean isLocalPlayer() { return true; }
        };
        var chest = equip(helper, wearer, EquipmentSlot.CHEST, TinkerTools.plateArmor.get(ArmorItem.Type.CHESTPLATE),
                MaterialNBT.of(material(TFMaterialIds.EMPEROR_SLIME), material(MaterialIds.iron)), 1, 15);
        var source = wearer.damageSources().mobAttack(helper.spawn(EntityType.PIG, new BlockPos(2, 1, 1)));
        // 相同的物理伤害，第二次处于冷却中。两次都扣正常磨损，首次额外扣一点。
        wearer.hurt(source, 8);
        int firstCost = 15 - remaining(chest);
        wearer.invulnerableTime = 0;
        wearer.hurt(source, 8);
        int normalWear = 15 - firstCost - remaining(chest);
        helper.assertTrue(normalWear > 0 && firstCost == normalWear + 1,
                "expected normal wear plus one guard charge, got " + firstCost + " then " + normalWear);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void slimeGuardLaminar(GameTestHelper helper)
    {
        if (!ModList.get().isLoaded("tinkers_things"))
        {
            helper.succeed();
            return;
        }
        var pig = helper.spawn(EntityType.PIG, new BlockPos(1, 1, 1));
        pig.setNoAi(true);
        var emperor = material(TFMaterialIds.EMPEROR_SLIME);
        var leather = material(new MaterialId("tconstruct:leather"));
        var parts = MaterialNBT.of(emperor, emperor, material(MaterialIds.wood), leather, leather);
        Item item = ForgeRegistries.ITEMS.getValue(new ResourceLocation("tinkers_things", "laminar_chestplate"));
        var full = equip(helper, pig, EquipmentSlot.CHEST, item, parts, 2, 15);
        helper.assertTrue(finalDamage(pig, 4) == 2 && remaining(full) == 13, "two plating levels spend two");
        var small = equip(helper, pig, EquipmentSlot.CHEST, item, parts, 2, 15);
        helper.assertTrue(finalDamage(pig, 0.5f) == 0 && remaining(small) == 14, "do not waste a second charge");
        var partial = equip(helper, pig, EquipmentSlot.CHEST, item, parts, 2, 1);
        helper.assertTrue(finalDamage(pig, 3) == 2 && remaining(partial) == 0, "only one affordable charge");
        var empty = equip(helper, pig, EquipmentSlot.CHEST, item, parts, 2, 0);
        helper.assertTrue(finalDamage(pig, 3) == 3 && remaining(empty) == 0, "no guard with no overslime");
        OverslimeModule.INSTANCE.setAmountRaw(ToolStack.from(empty).getPersistentData(), 1);
        helper.assertTrue(finalDamage(pig, 3) == 2 && remaining(empty) == 0, "failed guard must not start cooldown");
        helper.succeed();
    }
}
