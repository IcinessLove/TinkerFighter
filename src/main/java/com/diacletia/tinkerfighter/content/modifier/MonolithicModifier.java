package com.diacletia.tinkerfighter.content.modifier;

import com.diacletia.tinkerfighter.registry.TFModifiers;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.TooltipFlag;
import slimeknights.mantle.client.TooltipKey;
import slimeknights.tconstruct.library.materials.stats.MaterialStatsId;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.build.VolatileDataModifierHook;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.SlotType;
import slimeknights.tconstruct.library.tools.definition.ToolDefinition;
import slimeknights.tconstruct.library.tools.definition.module.material.ToolPartsHook;
import slimeknights.tconstruct.library.tools.nbt.IToolContext;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;
import slimeknights.tconstruct.library.tools.nbt.ToolDataNBT;
import slimeknights.tconstruct.library.tools.part.IToolPart;
import slimeknights.tconstruct.tools.stats.GripMaterialStats;
import slimeknights.tconstruct.tools.stats.HandleMaterialStats;
import slimeknights.tconstruct.tools.stats.LimbMaterialStats;

import javax.annotation.Nullable;
import java.util.List;
import java.util.Set;

/**
 * 一体成型（胶合木·手柄 / 坚韧手柄 / 弓把 / 弓臂）：工具固化后获得 2 × mdl - 1 个额外升级槽，mdl = 胶合木部件数；
 * 若工具只有一个能用胶合木的部件位（手柄、弓把、弓臂类，弓弦不算）且它是胶合木，改为 2 个。整件工具只结算一次。
 * 没固化时不给槽位，见 {@link CuredModifier}。
 */
public class MonolithicModifier extends TFModifier implements VolatileDataModifierHook
{
    private static final Set<MaterialStatsId> GLUED_PART_TYPES = Set.of(HandleMaterialStats.ID, GripMaterialStats.ID, LimbMaterialStats.ID);

    @Override
    protected void registerHooks(ModuleHookMap.Builder hookBuilder)
    {
        super.registerHooks(hookBuilder);
        hookBuilder.addHook(this, ModifierHooks.VOLATILE_DATA);
    }

    @Override
    public void addVolatileData(IToolContext context, ModifierEntry modifier, ToolDataNBT volatileData)
    {
        if (context.getModifierLevel(TFModifiers.CURED.getId()) > 0)
        {
            volatileData.addSlots(SlotType.UPGRADE, extraSlots(context.getDefinition(), modifier.getLevel()));
        }
    }

    @Override
    public void addTooltip(IToolStackView tool, ModifierEntry modifier, @Nullable Player player, List<Component> tooltip, TooltipKey key, TooltipFlag flag)
    {
        int slots = extraSlots(tool.getDefinition(), modifier.getLevel());
        boolean cured = tool.getModifierLevel(TFModifiers.CURED.getId()) > 0;
        tooltip.add(modifier.getModifier().applyStyle(Component.translatable("modifier.tinkerfighter.monolithic.stat" + (cured ? "" : ".uncured"), slots)));
    }

    /** 固化后额外的升级槽数 */
    public static int extraSlots(ToolDefinition definition, int gluedParts)
    {
        if (gluedParts <= 0)
        {
            return 0;
        }
        int eligible = 0;
        for (IToolPart part : ToolPartsHook.parts(definition))
        {
            if (GLUED_PART_TYPES.contains(part.getStatType()))
            {
                eligible++;
            }
        }
        return eligible == 1 && gluedParts == 1 ? 2 : 2 * gluedParts - 1;
    }
}
