package com.diacletia.tinkerfighter.content.modifier;

import com.diacletia.tinkerfighter.TinkerFighter;
import com.diacletia.tinkerfighter.library.TFMaterialIds;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import slimeknights.mantle.client.TooltipKey;
import slimeknights.tconstruct.common.TinkerTags;
import slimeknights.tconstruct.library.materials.MaterialRegistry;
import slimeknights.tconstruct.library.materials.definition.MaterialId;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.behavior.ToolDamageModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.combat.MeleeDamageModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.interaction.InventoryTickModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.behavior.MaterialRepairModifierHook;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.context.ToolAttackContext;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;
import slimeknights.tconstruct.library.tools.nbt.ModDataNBT;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;
import slimeknights.tconstruct.tools.data.material.MaterialIds;
import slimeknights.tconstruct.tools.stats.HeadMaterialStats;

import javax.annotation.Nullable;
import java.util.List;
import java.util.Set;

/**
 * 脆硬（高碳钢）
 * 近战：武器获得 mdl × 15 点刃口值，工具真正掉耐久时 -1（被过载黏液、坚固等抵消时不减），
 * 每点提供 1% 伤害加成。修补时优先补刃口值（1 刃口 = 1 耐久），铁、钢、生铁、高碳钢锭都能修补。
 * 护甲：转化流血的效果在 TFCombatEvents 中全身合计结算。
 */
public class BrittleModifier extends TFModifier implements ToolDamageModifierHook, MeleeDamageModifierHook, InventoryTickModifierHook, MaterialRepairModifierHook
{
    /** 已损失的刃口值；没有记录时刃口是满的 */
    private static final ResourceLocation EDGE_LOST = TinkerFighter.getResource("edge_lost");
    /** 上次看到的耐久损伤，用来发现修补 */
    private static final ResourceLocation DAMAGE_REF = TinkerFighter.getResource("edge_damage_ref");
    private static final int EDGE_PER_LEVEL = 15;
    private static final Set<MaterialId> REPAIR_MATERIALS = Set.of(MaterialIds.iron, MaterialIds.steel, MaterialIds.pigIron, TFMaterialIds.HIGH_CARBON_STEEL);

    @Override
    protected void registerHooks(ModuleHookMap.Builder hookBuilder)
    {
        super.registerHooks(hookBuilder);
        hookBuilder.addHook(this, ModifierHooks.TOOL_DAMAGE, ModifierHooks.MELEE_DAMAGE, ModifierHooks.INVENTORY_TICK, ModifierHooks.MATERIAL_REPAIR);
    }

    /** 最后执行，拿到的已经是坚固、过载黏液等处理后的真实耐久损耗 */
    @Override
    public int getPriority()
    {
        return 10;
    }

    private static boolean hasEdge(IToolStackView tool)
    {
        return !tool.hasTag(TinkerTags.Items.ARMOR);
    }

    public static int maxEdge(int level)
    {
        return level * EDGE_PER_LEVEL;
    }

    public static int edge(IToolStackView tool, int level)
    {
        return Math.max(0, maxEdge(level) - tool.getPersistentData().getInt(EDGE_LOST));
    }

    @Override
    public int onDamageTool(IToolStackView tool, ModifierEntry modifier, int amount, @Nullable LivingEntity holder)
    {
        if (amount > 0 && hasEdge(tool))
        {
            ModDataNBT data = tool.getPersistentData();
            int lost = data.getInt(EDGE_LOST);
            if (lost < maxEdge(modifier.getLevel()))
            {
                data.putInt(EDGE_LOST, lost + 1);
            }
            data.putInt(DAMAGE_REF, tool.getDamage() + amount);
        }
        return amount;
    }

    @Override
    public float getMeleeDamage(IToolStackView tool, ModifierEntry modifier, ToolAttackContext context, float baseDamage, float damage)
    {
        if (!hasEdge(tool))
        {
            return damage;
        }
        return damage + baseDamage * 0.01f * edge(tool, modifier.getLevel());
    }

    /**
     * 发现耐久变少（被修补）时，把修补量优先换成刃口值：
     * 恢复 r 点刃口，就把耐久损伤加回 r。任何修补方式都按此结算。
     */
    @Override
    public void onInventoryTick(IToolStackView view, ModifierEntry modifier, Level world, LivingEntity holder, int itemSlot, boolean isSelected, boolean isCorrectSlot, ItemStack stack)
    {
        if (world.isClientSide || !hasEdge(view) || holder.tickCount % 10 != 0)
        {
            return;
        }
        ToolStack tool = ToolStack.from(stack);
        ModDataNBT data = tool.getPersistentData();
        int damage = tool.getDamage();
        if (!data.contains(DAMAGE_REF, net.minecraft.nbt.Tag.TAG_ANY_NUMERIC))
        {
            data.putInt(DAMAGE_REF, damage);
            return;
        }
        int ref = data.getInt(DAMAGE_REF);
        if (damage < ref)
        {
            int repaired = ref - damage;
            int lost = data.getInt(EDGE_LOST);
            int restore = Math.min(repaired, lost);
            if (restore > 0)
            {
                data.putInt(EDGE_LOST, lost - restore);
                tool.setDamage(damage + restore);
                damage += restore;
            }
            data.putInt(DAMAGE_REF, damage);
        }
        else if (damage > ref)
        {
            data.putInt(DAMAGE_REF, damage);
        }
    }

    @Override
    public boolean isRepairMaterial(IToolStackView tool, ModifierEntry modifier, MaterialId material)
    {
        return hasEdge(tool) && REPAIR_MATERIALS.contains(material);
    }

    @Override
    public float getRepairAmount(IToolStackView tool, ModifierEntry modifier, MaterialId material)
    {
        if (!isRepairMaterial(tool, modifier, material))
        {
            return 0;
        }
        // 按高碳钢头部耐久折算，用铁/钢/生铁修补和用高碳钢一样
        return MaterialRegistry.getInstance().getMaterialStats(TFMaterialIds.HIGH_CARBON_STEEL, HeadMaterialStats.ID)
                .map(stats -> stats instanceof HeadMaterialStats head ? (float) head.durability() : 500f)
                .orElse(500f);
    }

    @Override
    public void addTooltip(IToolStackView tool, ModifierEntry modifier, @Nullable Player player, List<Component> tooltip, TooltipKey tooltipKey, TooltipFlag tooltipFlag)
    {
        if (hasEdge(tool))
        {
            int level = modifier.getLevel();
            int edge = edge(tool, level);
            tooltip.add(modifier.getModifier().applyStyle(Component.translatable("modifier.tinkerfighter.brittle.edge", edge, maxEdge(level), edge)));
        }
        else
        {
            float fraction = 0.06f * modifier.getLevel() * 100;
            tooltip.add(modifier.getModifier().applyStyle(Component.translatable("modifier.tinkerfighter.brittle.armor_stat", HexBladeModifier.fmt(fraction))));
        }
    }
}
