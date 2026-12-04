package com.diacletia.tinkerfighter.content.modifier;

import com.diacletia.tinkerfighter.TinkerFighter;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import slimeknights.tconstruct.library.materials.definition.MaterialVariant;
import slimeknights.tconstruct.library.modifiers.Modifier;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.build.ModifierRemovalHook;
import slimeknights.tconstruct.library.modifiers.hook.build.ValidateModifierHook;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;

import javax.annotation.Nullable;
import java.util.stream.Collectors;

/**
 * 已固化：胶合木工具在工匠站 / 工匠砧里和 1 个胶合木板组合后加上（见 CuringRecipe），不占槽位；同时记下一体成型要提升的词条。
 * 固化时记下全部部件的材料；之后任何改变部件的操作（工匠站换部件、浇铸台换部件）都会被校验拒绝，
 * 这个强化本身也不能被拆除。拆解成独立部件时随整件工具一起消失。
 */
public class CuredModifier extends Modifier implements ValidateModifierHook, ModifierRemovalHook
{
    public static final ResourceLocation PARTS = TinkerFighter.getResource("cured_parts");

    @Override
    protected void registerHooks(ModuleHookMap.Builder hookBuilder)
    {
        super.registerHooks(hookBuilder);
        hookBuilder.addHook(this, ModifierHooks.VALIDATE, ModifierHooks.REMOVE);
    }

    /** 固化：记下一体成型要提升的词条（此刻等级最高的），加上这个强化，并记下当前的部件材料 */
    public static void cure(ToolStack tool, Modifier cured)
    {
        var target = MonolithicModifier.pickTarget(tool);
        tool.getPersistentData().putString(MonolithicModifier.TARGET, target == null ? "" : target.toString());
        tool.addModifier(cured.getId(), 1);
        tool.getPersistentData().putString(PARTS, parts(tool));
    }

    private static String parts(IToolStackView tool)
    {
        return tool.getMaterials().getList().stream().map(MaterialVariant::getVariant).map(Object::toString).collect(Collectors.joining(","));
    }

    @Nullable
    @Override
    public Component validate(IToolStackView tool, ModifierEntry modifier)
    {
        String recorded = tool.getPersistentData().getString(PARTS);
        if (!recorded.isEmpty() && !recorded.equals(parts(tool)))
        {
            return Component.translatable("modifier.tinkerfighter.cured.no_swap");
        }
        return null;
    }

    @Nullable
    @Override
    public Component onRemoved(IToolStackView tool, Modifier modifier)
    {
        return Component.translatable("modifier.tinkerfighter.cured.no_remove");
    }
}
