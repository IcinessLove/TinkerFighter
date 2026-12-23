package com.diacletia.tinkerfighter.library;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import slimeknights.tconstruct.library.materials.MaterialRegistry;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.tools.definition.module.material.ToolMaterialHook;
import slimeknights.tconstruct.library.tools.nbt.IToolContext;

public final class LaminarArmor
{
    private LaminarArmor() {}

    public static boolean matches(ResourceLocation id)
    {
        return "tinkers_things".equals(id.getNamespace()) && switch (id.getPath())
        {
            case "laminar_helmet", "laminar_chestplate", "laminar_leggings", "laminar_boots" -> true;
            default -> false;
        };
    }

    // 两处衬里由第 4 个部件统一提供特性。只移动衬里独有的词条，不影响实际结算顺序。
    public static List<ModifierEntry> displayOrder(IToolContext tool)
    {
        var entries = tool.getModifierList();
        if (!matches(tool.getDefinition().getId())) return entries;
        var materials = tool.getMaterials();
        var stats = ToolMaterialHook.stats(tool.getDefinition());
        if (materials.size() < 5 || stats.size() < 5) return entries;
        var lining = new HashSet<ModifierId>();
        var registry = MaterialRegistry.getInstance();
        for (int i = 3; i >= 0; i--)
        {
            for (var trait : registry.getTraits(materials.get(i).getId(), stats.get(i)))
            {
                if (i == 3) lining.add(trait.getId());
                else lining.remove(trait.getId());
            }
        }
        tool.getUpgrades().getModifiers().forEach(entry -> lining.remove(entry.getId()));
        if (lining.isEmpty()) return entries;
        var ordered = new ArrayList<>(entries);
        ordered.sort(java.util.Comparator.comparing(entry -> lining.contains(entry.getId())));
        return ordered;
    }
}
