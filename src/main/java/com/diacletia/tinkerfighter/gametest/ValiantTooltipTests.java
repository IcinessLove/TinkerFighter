package com.diacletia.tinkerfighter.gametest;

import com.diacletia.tinkerfighter.TinkerFighter;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.TooltipFlag;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import slimeknights.mantle.client.TooltipKey;
import slimeknights.tconstruct.library.materials.definition.MaterialId;
import slimeknights.tconstruct.library.materials.definition.MaterialVariant;
import slimeknights.tconstruct.library.materials.definition.MaterialVariantId;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.tools.context.ToolAttackContext;
import slimeknights.tconstruct.library.tools.nbt.MaterialNBT;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;
import slimeknights.tconstruct.library.utils.Util;
import slimeknights.tconstruct.tools.TinkerTools;
import slimeknights.tconstruct.tools.data.ModifierIds;
import slimeknights.tconstruct.tools.data.material.MaterialIds;

import java.util.ArrayList;
import java.util.List;

@GameTestHolder(TinkerFighter.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ValiantTooltipTests
{
    private static MaterialVariant part(MaterialId id)
    {
        return MaterialVariant.of((MaterialVariantId)id);
    }

    private static List<TranslatableContents> lines(ToolStack tool, TooltipKey key)
    {
        var entry = tool.getModifier(ModifierIds.valiant);
        var lines = new ArrayList<Component>();
        entry.getHook(ModifierHooks.TOOLTIP).addTooltip(tool, entry, null, lines, key, TooltipFlag.Default.NORMAL);
        return lines.stream().map(Component::getContents)
                .filter(TranslatableContents.class::isInstance).map(TranslatableContents.class::cast)
                .filter(line -> line.getKey().startsWith("modifier.tinkerfighter.valiant.")).toList();
    }

    private static void check(GameTestHelper helper, ToolStack tool, String stat, float factor, boolean emerald)
    {
        var lines = lines(tool, TooltipKey.SHIFT);
        String value = Util.COMMA_FORMAT.format(factor);
        helper.assertTrue(lines.stream().filter(line -> line.getKey().endsWith("." + stat)
                        && line.getArgs().length == 1 && value.equals(line.getArgs()[0])).count() == 1,
                "expected a single " + stat + " coefficient " + value + ", got " + lines);
        helper.assertTrue(lines.stream().anyMatch(line -> line.getKey().endsWith(".toughness_emerald")) == emerald,
                "wrong emerald note " + lines);
        helper.assertTrue(lines(tool, TooltipKey.NORMAL).isEmpty(), "formula on normal hover");
    }

    @GameTest(template = "empty")
    public static void valiantMeleeTooltip(GameTestHelper helper)
    {
        var knight = part(MaterialIds.knightmetal);
        var wood = part(MaterialIds.wood);
        var sword = TinkerTools.sword.get();
        var cleaver = TinkerTools.cleaver.get();
        var one = ToolStack.createTool(sword, sword.getToolDefinition(), MaterialNBT.of(knight, wood, wood));
        var two = ToolStack.createTool(cleaver, cleaver.getToolDefinition(), MaterialNBT.of(knight, wood, wood, knight));
        var target = helper.spawn(EntityType.PIG, new BlockPos(1, 1, 1));
        target.getAttribute(Attributes.ARMOR_TOUGHNESS).setBaseValue(15);
        var context = ToolAttackContext.attacker(helper.makeMockPlayer()).target(target).cooldown(1f).build();
        for (var tool : new ToolStack[]{one, two})
        {
            for (boolean emerald : new boolean[]{false, true})
            {
                if (emerald) tool.addModifier(ModifierIds.emerald, 1);
                float factor = (tool == one ? 2.8f : 8.4f) * (emerald ? 1.25f : 1f);
                check(helper, tool, "melee", factor, emerald);
                var entry = tool.getModifier(ModifierIds.valiant);
                float damage = entry.getHook(ModifierHooks.MELEE_DAMAGE).getMeleeDamage(tool, entry, context, 8, 10);
                helper.assertTrue(Math.abs(damage - 10 - factor * 15 / 21) < 0.0001f,
                        "valiant tooltip disagrees with melee damage " + damage);
            }
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void valiantPowerTooltip(GameTestHelper helper)
    {
        var knight = part(MaterialIds.knightmetal);
        var bow = TinkerTools.longbow.get();
        var tool = ToolStack.createTool(bow, bow.getToolDefinition(),
                MaterialNBT.of(knight, knight, knight, part(MaterialIds.string)));
        check(helper, tool, "power", 4.2f, false);
        tool.addModifier(ModifierIds.emerald, 1);
        check(helper, tool, "power", 4.2f, slimeknights.tconstruct.library.tools.stat.ToolStats.ATTACK_DAMAGE.supports(bow));
        helper.succeed();
    }
}
