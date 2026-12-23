package com.diacletia.tinkerfighter.content.modifier;

import com.diacletia.tinkerfighter.registry.TFModifiers;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import slimeknights.mantle.inventory.BaseContainerMenu;
import slimeknights.tconstruct.library.tools.definition.module.material.ToolPartsHook;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;
import slimeknights.tconstruct.tables.TinkerTables;
import slimeknights.tconstruct.tables.block.entity.inventory.TinkerStationContainerWrapper;
import slimeknights.tconstruct.tables.block.entity.table.TinkerStationBlockEntity;
import slimeknights.tconstruct.tables.recipe.TinkerStationPartSwapping;
import slimeknights.tconstruct.tools.stats.StatlessMaterialStats;

/** 活结只在砧上取出换件成品时返还旧件。匠魂此时还未扣除输入。 */
public final class LooseKnotModifier extends TFModifier
{
    public static void onCrafted(Player player, ItemStack result, Container inventory)
    {
        if (player.level().isClientSide || !(inventory instanceof TinkerStationContainerWrapper wrapper)
                || !(player.containerMenu instanceof BaseContainerMenu<?> menu)
                || !(menu.getTile() instanceof TinkerStationBlockEntity station)
                || wrapper.getTinkerableStack() != station.getItem(0)) return;

        ItemStack recovered = recoveredPart(station, result);
        if (!recovered.isEmpty()) player.getInventory().placeItemBackInInventory(recovered);
    }

    /** 换头配方默认会修理工具。返还旧件时取消该修理，避免两件轮换无限修理。 */
    public static void preserveDamage(TinkerStationBlockEntity station, ItemStack result)
    {
        if (recoveredPart(station, result).isEmpty()) return;
        int damage = ToolStack.from(station.getItem(0)).getDamage();
        var output = ToolStack.from(result);
        if (output.getDamage() < damage) output.setDamage(damage);
    }

    private static ItemStack recoveredPart(TinkerStationBlockEntity station, ItemStack result)
    {
        if (result.isEmpty() || !(station.getLastRecipe() instanceof TinkerStationPartSwapping)
                || !station.getItem(0).is(result.getItem())) return ItemStack.EMPTY;
        var block = station.getBlockState().getBlock();
        if (block != TinkerTables.tinkersAnvil.get() && block != TinkerTables.scorchedAnvil.get()) return ItemStack.EMPTY;

        var before = ToolStack.from(station.getItem(0));
        if (before.getModifierLevel(TFModifiers.LOOSE_KNOT.getId()) <= 0
                || before.getModifierLevel(TFModifiers.CURED.getId()) > 0) return ItemStack.EMPTY;

        // 按材料实际变化的位置找旧件，兼容两个同类手柄。只接受单个部件的替换。
        var parts = ToolPartsHook.parts(before.getDefinition());
        var oldMaterials = before.getMaterials();
        var newMaterials = ToolStack.from(result).getMaterials();
        if (oldMaterials.size() != newMaterials.size()) return ItemStack.EMPTY;
        int changed = -1;
        for (int i = 0; i < oldMaterials.size(); i++)
        {
            if (oldMaterials.get(i).getVariant().equals(newMaterials.get(i).getVariant())) continue;
            if (changed >= 0 || i >= parts.size()) return ItemStack.EMPTY;
            changed = i;
        }
        if (changed < 0) return ItemStack.EMPTY;
        var part = parts.get(changed);
        if (part.getStatType().equals(StatlessMaterialStats.BINDING.getIdentifier())) return ItemStack.EMPTY;
        return part.withMaterial(oldMaterials.get(changed).getVariant());
    }
}
