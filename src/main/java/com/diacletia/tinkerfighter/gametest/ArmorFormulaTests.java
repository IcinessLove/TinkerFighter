package com.diacletia.tinkerfighter.gametest;

import com.diacletia.tinkerfighter.TinkerFighter;
import com.diacletia.tinkerfighter.content.modifier.SpeedVibrationModifier;
import com.diacletia.tinkerfighter.library.TFCooldowns;
import com.diacletia.tinkerfighter.library.TFArmorFormula;
import com.diacletia.tinkerfighter.library.TFMaterialIds;
import com.diacletia.tinkerfighter.library.TFProtection;
import com.diacletia.tinkerfighter.registry.TFEffects;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.serialization.Dynamic;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.damagesource.CombatRules;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameRules;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import slimeknights.tconstruct.library.materials.definition.MaterialVariant;
import slimeknights.tconstruct.library.materials.definition.MaterialVariantId;
import slimeknights.tconstruct.library.tools.helper.ArmorUtil;
import slimeknights.tconstruct.library.tools.item.IModifiable;
import slimeknights.tconstruct.library.tools.nbt.MaterialNBT;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;
import slimeknights.tconstruct.tools.TinkerTools;
import slimeknights.tconstruct.tools.data.ModifierIds;

@GameTestHolder(TinkerFighter.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ArmorFormulaTests
{
    private static void check(GameTestHelper helper, float actual, double expected, String label)
    {
        helper.assertTrue(Math.abs(actual - expected) <= Math.max(0.0001, Math.abs(expected) * 1e-5),
                label + ": expected " + expected + ", got " + actual);
    }

    @GameTest(template = "empty")
    public static void armorInverse(GameTestHelper helper)
    {
        int[] delays = {0, 80, 50, 40, 35, 32, 30, 29, 28};
        for (int level = 0; level < delays.length; level++)
        {
            check(helper, SpeedVibrationModifier.cooldownTicks(level), delays[level], "speed vibration " + level);
        }
        for (int armor = 0; armor <= 30; armor++)
        {
            for (float toughness : new float[] {0, 1.5f, 8, 12, 20})
            {
                float boundary = armor * 0.8f * (2 + toughness / 4);
                for (float raw : new float[] {0, 0.01f, 4, 16, 64, 200, 1000, boundary * .999f, boundary, boundary * 1.001f})
                {
                    float result = TFArmorFormula.afterArmor(raw, armor, toughness);
                    check(helper, TFArmorFormula.beforeArmor(result, armor, toughness), raw, "inverse " + armor + "/" + toughness);
                }
            }
        }
        check(helper, TFArmorFormula.afterArmor(12, 20, 8), 60.0 / 22, "17 effective armor");
        check(helper, TFArmorFormula.afterArmor(4, 30, 8), 20.0 / 34, "no 20-point effective armor cap");
        check(helper, TFArmorFormula.afterArmor(90, 20, 8), 50, "20% armor floor");
        helper.succeed();
    }

    private static int command(MinecraftServer server, String suffix)
    {
        try
        {
            return server.getCommands().getDispatcher().execute("gamerule " + TFArmorFormula.RULE_NAME + suffix,
                    server.createCommandSourceStack().withSuppressedOutput());
        }
        catch (CommandSyntaxException e)
        {
            throw new IllegalStateException(e);
        }
    }

    @GameTest(template = "empty")
    public static void armorFormulaDefault(GameTestHelper helper)
    {
        var saved = new GameRules().createTag();
        helper.assertTrue("true".equals(saved.getString(TFArmorFormula.RULE_NAME)), "new worlds should use linear armor");
        for (String value : new String[]{"false", "true"})
        {
            saved.putString(TFArmorFormula.RULE_NAME, value);
            var loaded = new GameRules(new Dynamic<>(NbtOps.INSTANCE, saved));
            helper.assertTrue(value.equals(loaded.createTag().getString(TFArmorFormula.RULE_NAME)),
                    "loading a saved armor rule must preserve " + value);
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void armorFormulaSwitch(GameTestHelper helper)
    {
        var level = helper.getLevel();
        var server = level.getServer();
        var source = level.damageSources().playerAttack(helper.makeMockPlayer());
        Pig pig = helper.spawn(EntityType.PIG, new BlockPos(1, 1, 1));
        pig.setNoAi(true);
        pig.getAttribute(Attributes.MAX_HEALTH).setBaseValue(400);
        pig.getAttribute(Attributes.ARMOR).setBaseValue(8);
        var speed = MaterialVariant.of((MaterialVariantId) TFMaterialIds.HIGH_SPEED_STEEL);
        for (ArmorItem.Type type : ArmorItem.Type.values())
        {
            if (type != ArmorItem.Type.HELMET)
            {
                var item = TinkerTools.plateArmor.get(type);
                var armor = ToolStack.createTool(item, ((IModifiable) item).getToolDefinition(), MaterialNBT.of(speed, speed));
                armor.addModifier(ModifierIds.protection, 1);
                pig.setItemSlot(type.getSlot(), armor.createStack());
            }
        }
        ItemStack helmet = new ItemStack(Items.DIAMOND_HELMET);
        helmet.enchant(Enchantments.ALL_DAMAGE_PROTECTION, 4);
        pig.setItemSlot(EquipmentSlot.HEAD, helmet);

        helper.runAfterDelay(2, () -> {
            boolean previous = TFArmorFormula.enabled();
            // 同一刻完成全部切换并还原，避免影响存档或其他并行测试。
            try
            {
                float bypass = -1;
                for (boolean linear : new boolean[] {false, true, false})
                {
                    command(server, " " + linear);
                    helper.assertTrue(command(server, "") == (linear ? 1 : 0) && TFArmorFormula.enabled() == linear, "rule switch");
                    check(helper, CombatRules.getDamageAfterAbsorb(12, 20, 8), linear ? 60.0 / 22 : 3.84, "live armor");
                    check(helper, ArmorUtil.getDamageBeforeArmorAbsorb(linear ? 60f / 22 : 3.84f, 20, 8), 12, "live inverse");
                    float magic = loss(pig, level.damageSources().magic(), 12, false);
                    if (bypass >= 0)
                    {
                        check(helper, magic, bypass, "magic bypass");
                    }
                    bypass = magic;
                    var protection = TFProtection.of(pig, source);
                    helper.assertTrue(protection.vanilla() == 4 && protection.effective() > 4, "mixed protection missing");
                    for (int breakLevel : new int[] {0, 1, 3, 10})
                    {
                        if (breakLevel > 0)
                        {
                            pig.addEffect(new MobEffectInstance(TFEffects.ARMOR_BREAK.get(), 60, breakLevel - 1));
                        }
                        for (boolean split : new boolean[] {false, true})
                        {
                            int hits = split ? 2 : 1;
                            for (int raw : new int[] {12, 40, 200})
                            {
                                float armor = pig.getArmorValue();
                                float toughness = (float) pig.getAttributeValue(Attributes.ARMOR_TOUGHNESS);
                                double points = Math.max(armor * 0.2, armor - (raw / hits) / (2 + toughness / 4.0));
                                double after = linear ? raw * 5 / (5 + points) : raw * (1 - Math.min(points, 20) / 25);
                                double expected = after * (1 - Math.max(0, protection.effective() - 2 * breakLevel) / 25.0);
                                check(helper, loss(pig, source, raw, split), expected,
                                        "linear=" + linear + " break=" + breakLevel + " hits=" + hits + " raw=" + raw);
                            }
                        }
                        pig.removeEffect(TFEffects.ARMOR_BREAK.get());
                    }
                }
            }
            finally
            {
                command(server, " " + previous);
            }
            helper.succeed();
        });
    }

    private static float loss(Pig target, DamageSource source, float amount, boolean split)
    {
        target.setHealth(target.getMaxHealth());
        target.invulnerableTime = 0;
        var cooldown = TFEffects.SPEED_VIBRATION_COOLDOWN.get();
        target.removeEffect(cooldown);
        if (!split) TFCooldowns.start(target, cooldown, 100);
        target.hurt(source, amount);
        return target.getMaxHealth() - target.getHealth();
    }
}
