package com.diacletia.tinkerfighter.gametest;

import com.diacletia.tinkerfighter.TinkerFighter;
import com.diacletia.tinkerfighter.library.TFMaterialIds;
import com.diacletia.tinkerfighter.registry.TFModifiers;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.item.TooltipFlag;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import slimeknights.mantle.client.TooltipKey;
import slimeknights.tconstruct.library.materials.definition.MaterialId;
import slimeknights.tconstruct.library.materials.definition.MaterialVariant;
import slimeknights.tconstruct.library.materials.definition.MaterialVariantId;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.tools.nbt.MaterialNBT;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;
import slimeknights.tconstruct.library.tools.stat.ToolStats;
import slimeknights.tconstruct.tools.TinkerTools;
import slimeknights.tconstruct.tools.data.ModifierIds;
import slimeknights.tconstruct.tools.data.material.MaterialIds;

import java.util.ArrayList;

@GameTestHolder(TinkerFighter.MOD_ID)
@PrefixGameTestTemplate(false)
public class ExtremeHardnessTests
{
    private static MaterialVariant part(MaterialId id)
    {
        return MaterialVariant.of((MaterialVariantId)id);
    }

    private static void check(GameTestHelper helper, float actual, float expected, String label)
    {
        helper.assertTrue(Math.abs(actual - expected) < 0.0001f, label + " expected " + expected + ", got " + actual);
    }

    private static void tooltip(GameTestHelper helper, ToolStack tool, String suffix, String first, String second)
    {
        var entry = tool.getModifier(TFModifiers.EXTREME_HARDNESS.getId());
        var lines = new ArrayList<Component>();
        entry.getHook(ModifierHooks.TOOLTIP).addTooltip(tool, entry, null, lines, TooltipKey.SHIFT, TooltipFlag.Default.NORMAL);
        helper.assertTrue(lines.size() == 1 && lines.get(0).getContents() instanceof TranslatableContents line
                        && line.getKey().equals("modifier.tinkerfighter.extreme_hardness." + suffix)
                        && line.getArgs().length == 2 && first.equals(line.getArgs()[0]) && second.equals(line.getArgs()[1]),
                "expected " + suffix + " " + first + " / " + second + ", got " + lines);
    }

    @GameTest(template = "empty")
    public static void extremeHardnessSharpness(GameTestHelper helper)
    {
        var sword = TinkerTools.sword.get();
        var wood = part(MaterialIds.wood);
        var tool = ToolStack.createTool(sword, sword.getToolDefinition(),
                MaterialNBT.of(part(TFMaterialIds.TUNGSTEN_STEEL), wood, wood));
        var hard = TFModifiers.EXTREME_HARDNESS.getId();
        helper.assertTrue(tool.getModifierLevel(hard) == 1, "tungsten steel blade must grant Extreme Hardness I");
        var sharp = ModifierIds.sharpness;
        float base = tool.getStats().get(ToolStats.ATTACK_DAMAGE);
        tooltip(helper, tool, "melee_stat", "0.25", "0");

        tool.addModifierAmount(sharp, 12, 24);
        check(helper, tool.getStats().get(ToolStats.ATTACK_DAMAGE) - base, 0.5f, "half sharpness");
        tooltip(helper, tool, "melee_stat", "0.25", "0.125");
        tool.addModifierAmount(sharp, 12, 24);
        check(helper, tool.getStats().get(ToolStats.ATTACK_DAMAGE) - base, 1f, "completed sharpness");
        tool.addModifier(sharp, 2);
        check(helper, tool.getStats().get(ToolStats.ATTACK_DAMAGE) - base, 3f, "sharpness III");
        tool.addModifier(hard, 1);
        check(helper, tool.getStats().get(ToolStats.ATTACK_DAMAGE) - base, 3.75f, "sharpness III and extreme hardness II");
        tooltip(helper, tool, "melee_stat", "0.5", "1.5");
        tool.removeModifier(sharp, 3);
        check(helper, tool.getStats().get(ToolStats.ATTACK_DAMAGE), base, "removed sharpness");
        tooltip(helper, tool, "melee_stat", "0.5", "0");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void tungstenHandles(GameTestHelper helper)
    {
        var sword = TinkerTools.sword.get();
        var wood = part(MaterialIds.wood);
        var steel = part(TFMaterialIds.TUNGSTEN_STEEL);
        var baseline = ToolStack.createTool(sword, sword.getToolDefinition(), MaterialNBT.of(steel, wood, wood));
        var mixed = ToolStack.createTool(sword, sword.getToolDefinition(), MaterialNBT.of(steel, wood, steel));
        var full = ToolStack.createTool(sword, sword.getToolDefinition(), MaterialNBT.of(steel, steel, steel));
        float attack = baseline.getStats().get(ToolStats.ATTACK_DAMAGE);
        check(helper, mixed.getStats().get(ToolStats.ATTACK_DAMAGE), attack * 1.125f, "one half-weight tungsten handle");
        check(helper, full.getStats().get(ToolStats.ATTACK_DAMAGE), attack * 1.25f, "two tungsten handles");
        check(helper, full.getStats().get(ToolStats.ATTACK_SPEED), baseline.getStats().get(ToolStats.ATTACK_SPEED), "unchanged attack speed");
        mixed.addModifier(ModifierIds.sharpness, 5);
        check(helper, mixed.getStats().get(ToolStats.ATTACK_DAMAGE), (attack + 3.75f + 2.5f) * 1.125f, "Sharpness V with Extreme Hardness II");
        tooltip(helper, mixed, "melee_stat", "0.5", "2.5");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void extremeHardnessLaunchers(GameTestHelper helper)
    {
        var hard = TFModifiers.EXTREME_HARDNESS.getId();
        var wood = part(MaterialIds.wood);
        var string = part(MaterialIds.string);
        var steel = part(TFMaterialIds.TUNGSTEN_STEEL);
        for (boolean crossbow : new boolean[]{false, true})
        {
            var item = crossbow ? TinkerTools.crossbow.get() : TinkerTools.longbow.get();
            var actual = ToolStack.createTool(item, item.getToolDefinition(), crossbow
                    ? MaterialNBT.of(steel, wood, string) : MaterialNBT.of(steel, wood, wood, string));
            helper.assertTrue(actual.getModifierLevel(hard) == 1, "tungsten steel limb must grant Extreme Hardness I");
            tooltip(helper, actual, "ranged_stat", "0.6", "0.1");

            // 在同一把木弓弩上只增减词条，排除材料自身属性差异。
            var tool = ToolStack.createTool(item, item.getToolDefinition(), crossbow
                    ? MaterialNBT.of(wood, wood, string) : MaterialNBT.of(wood, wood, wood, string));
            tool.addModifier(ModifierIds.sharpness, 2);
            float melee = tool.getStats().get(ToolStats.ATTACK_DAMAGE);
            float power = tool.getStats().get(ToolStats.PROJECTILE_DAMAGE);
            float speed = tool.getStats().get(ToolStats.DRAW_SPEED);
            tool.addModifier(hard, 1);
            check(helper, tool.getStats().get(ToolStats.PROJECTILE_DAMAGE), power + 0.6f, "without Power");
            check(helper, tool.getStats().get(ToolStats.DRAW_SPEED), speed - 0.1f, "draw speed I");
            if (!crossbow)
            {
                tool.addModifier(ModifierIds.power, 1);
                power += 1;
            }
            tool.addModifier(hard, 1);
            check(helper, tool.getStats().get(ToolStats.PROJECTILE_DAMAGE), power + 1.2f, "power with extreme hardness II");
            check(helper, tool.getStats().get(ToolStats.DRAW_SPEED), speed - 0.2f, "draw speed II");
            check(helper, tool.getStats().get(ToolStats.ATTACK_DAMAGE), melee, "no extra melee sharpness on launcher");
            tooltip(helper, tool, "ranged_stat", "1.2", "0.2");
            tool.removeModifier(hard, 2);
            check(helper, tool.getStats().get(ToolStats.PROJECTILE_DAMAGE), power, "removed power bonus");
            check(helper, tool.getStats().get(ToolStats.DRAW_SPEED), speed, "removed draw penalty");
        }
        helper.succeed();
    }
}
