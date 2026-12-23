package com.diacletia.tinkerfighter.content.modifier;

import com.diacletia.tinkerfighter.TinkerFighter;
import com.diacletia.tinkerfighter.library.TFMaterialIds;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import slimeknights.mantle.client.TooltipKey;
import slimeknights.tconstruct.common.TinkerTags;
import slimeknights.tconstruct.library.materials.MaterialRegistry;
import slimeknights.tconstruct.library.materials.definition.MaterialId;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.behavior.ToolDurabilityChangedHook;
import slimeknights.tconstruct.library.modifiers.hook.build.VolatileDataModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.combat.MeleeDamageModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.interaction.InventoryTickModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.behavior.MaterialRepairModifierHook;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.context.ToolAttackContext;
import slimeknights.tconstruct.library.tools.nbt.IToolContext;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;
import slimeknights.tconstruct.library.tools.nbt.ToolDataNBT;
import slimeknights.tconstruct.library.tools.nbt.ModDataNBT;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;
import slimeknights.tconstruct.library.tools.stat.ToolStats;
import slimeknights.tconstruct.tools.data.material.MaterialIds;
import slimeknights.tconstruct.tools.stats.HeadMaterialStats;

import javax.annotation.Nullable;
import java.util.List;
import java.util.Set;

/**
 * 高碳钢·脆硬。
 * 近战：武器获得 mdl × 15 点刃口值，每次实际掉耐久按 1 / 耐久倍率判定是否失去 1 点。
 * 每点提供 1% 伤害加成。修补时优先补刃口值（1 刃口 = 1 耐久），铁、钢、生铁、高碳钢锭都能修补。
 * 护甲：转化流血的效果在 TFCombatEvents 中全身合计结算。
 */
public class BrittleModifier extends TFModifier implements VolatileDataModifierHook, ToolDurabilityChangedHook, MeleeDamageModifierHook, InventoryTickModifierHook, MaterialRepairModifierHook
{
    /** 已损失的刃口值；没有记录时刃口是满的 */
    private static final ResourceLocation EDGE_LOST = TinkerFighter.getResource("edge_lost");
    /** 上次看到的耐久损伤，用来发现修补 */
    private static final ResourceLocation DAMAGE_REF = TinkerFighter.getResource("edge_damage_ref");
    private static final ResourceLocation EDGE_CHANCE = TinkerFighter.getResource("edge_wear_chance");
    private static final int EDGE_PER_LEVEL = 15;
    private static final int EDGE_PER_INGOT = 10;
    private static final Set<MaterialId> REPAIR_MATERIALS = Set.of(MaterialIds.iron, MaterialIds.steel, MaterialIds.pigIron, TFMaterialIds.HIGH_CARBON_STEEL);

    @Override
    protected void registerHooks(ModuleHookMap.Builder hookBuilder)
    {
        super.registerHooks(hookBuilder);
        hookBuilder.addHook(this, ModifierHooks.VOLATILE_DATA);
        hookBuilder.addHook(this, ModifierHooks.DURABILITY_CHANGED, ModifierHooks.MELEE_DAMAGE, ModifierHooks.INVENTORY_TICK, ModifierHooks.MATERIAL_REPAIR);
    }

    private static boolean hasEdge(IToolContext tool)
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

    /**
     * getMultiplier 只记录 multiplyAll。手柄通过 percent、绿宝石等通过 multiply 参与耐久计算。
     * 在副本中对比增加固定耐久前后的未取整数值，得到所有倍率的乘积。
     * 取 1024 作为差值基准以降低浮点误差。原有的头部耐久、钻石等固定加值会相消。
     */
    private static float computeWearChance(IToolContext context)
    {
        var stats = DurabilityStatBoostModule.measureStats(context);
        float before = stats.getStat(ToolStats.DURABILITY);
        final float step = 1024f;
        ToolStats.DURABILITY.add(stats, step);
        float factor = (stats.getStat(ToolStats.DURABILITY) - before) / step;
        return 1f / Math.max(1f, factor);
    }

    @Override
    public void addVolatileData(IToolContext context, ModifierEntry modifier, ToolDataNBT volatileData)
    {
        if (hasEdge(context)) volatileData.putFloat(EDGE_CHANCE, computeWearChance(context));
    }

    public static float wearChance(IToolStackView tool)
    {
        // 部件或强化更改时，匠魂会重建临时数据。旧版工具首次重建前直接复算。
        var data = tool.getVolatileData();
        return data.contains(EDGE_CHANCE) ? data.getFloat(EDGE_CHANCE) : computeWearChance(tool);
    }

    /** 在匠魂实际扣耐久后判定，每次最多损失 1 点。护甲和被覆层抵消的损耗不参与。 */
    @Override
    public void afterDamageTool(IToolStackView tool, ModifierEntry modifier, int amount,
                                @Nullable LivingEntity holder, ItemStack stack)
    {
        if (amount <= 0 || !hasEdge(tool) || (holder != null && holder.level().isClientSide)) return;

        ModDataNBT data = tool.getPersistentData();
        data.putInt(DAMAGE_REF, tool.getDamage());
        int max = maxEdge(modifier.getLevel());
        int lost = Math.min(max, data.getInt(EDGE_LOST));
        if (lost < max && RANDOM.nextFloat() < wearChance(tool))
        {
            // 铁粒只补本次实际掉的 1 点。已有缺口不追扣，同次也不再扣铁锭。
            if (holder instanceof Player player && consumeIron(player, Items.IRON_NUGGET))
            {
                data.putInt(EDGE_LOST, lost);
                return;
            }
            lost++;
        }
        // 缺铁时保留缺口，后续实际损耗再尝试。只处理当前工具，不从背包里被动扣铁。
        if (lost >= EDGE_PER_INGOT && holder instanceof Player player && consumeIron(player, Items.IRON_INGOT))
        {
            lost -= EDGE_PER_INGOT;
        }
        data.putInt(EDGE_LOST, lost);
    }

    private static boolean consumeIron(Player player, Item iron)
    {
        for (ItemStack stack : player.getInventory().items)
        {
            if (stack.is(iron))
            {
                stack.shrink(1);
                player.getInventory().setChanged();
                return true;
            }
        }
        return false;
    }

    /**
     * 每点刃口 +1% 伤害，也吃暴击：匠魂的暴击只给白值加 (暴击倍率 - 1) 倍，词条加的伤害不乘暴击，
     * 所以这里直接把刃口加成乘上本次的暴击倍率（不暴击时为 1）。
     */
    @Override
    public float getMeleeDamage(IToolStackView tool, ModifierEntry modifier, ToolAttackContext context, float baseDamage, float damage)
    {
        if (!hasEdge(tool))
        {
            return damage;
        }
        return damage + baseDamage * 0.01f * edge(tool, modifier.getLevel()) * context.getCriticalModifier();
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
            tooltip.add(applyStyle(Component.translatable("modifier.tinkerfighter.brittle.edge", edge, maxEdge(level), edge)));
            tooltip.add(applyStyle(Component.translatable("modifier.tinkerfighter.brittle.wear", HexBladeModifier.fmt(100f * wearChance(tool)), EDGE_PER_INGOT)));
        }
        else
        {
            float fraction = 0.06f * modifier.getLevel() * 100;
            tooltip.add(modifier.getModifier().applyStyle(Component.translatable("modifier.tinkerfighter.brittle.armor_stat", HexBladeModifier.fmt(fraction))));
        }
    }
}
