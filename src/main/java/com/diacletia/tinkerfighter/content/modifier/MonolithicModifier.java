package com.diacletia.tinkerfighter.content.modifier;

import com.diacletia.tinkerfighter.TinkerFighter;
import com.diacletia.tinkerfighter.library.LaminarArmor;
import com.diacletia.tinkerfighter.registry.TFModifiers;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.TooltipFlag;
import slimeknights.mantle.client.TooltipKey;
import slimeknights.tconstruct.common.TinkerTags;
import slimeknights.tconstruct.library.materials.MaterialRegistry;
import slimeknights.tconstruct.library.materials.stats.MaterialStatsId;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.modifiers.ModifierManager;
import slimeknights.tconstruct.library.modifiers.hook.build.ModifierTraitHook;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.definition.module.material.ToolMaterialHook;
import slimeknights.tconstruct.library.tools.nbt.IModDataView;
import slimeknights.tconstruct.library.tools.nbt.IToolContext;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;
import slimeknights.tconstruct.library.tools.nbt.MaterialNBT;

import javax.annotation.Nullable;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 一体成型（胶合木·手柄 / 坚韧手柄 / 弓把 / 弓臂 / 盾牌基底）：固化时挑出工具上等级最高的词条（强化、能力或材料特性），
 * 并列时取工具提示里排在最前的（匠魂按词条优先级排序，同优先级按添加先后），记在工具上；
 * 之后这个词条的等级 + mdl（mdl = 胶合木部件数）。不给升级槽。
 * 目标在固化时定下，之后再加强化也不变；目标被拆掉后加成随之消失（固化只能做一次，不会改选别的）。
 * 不参与挑选：一体成型本身、已固化、无槽位强化（匠魂 slotless 标签：书写、超载黏液、染色等）、
 * 不在提示里显示的强化、工具类型自带的特性。没固化时不加，见 {@link CuredModifier}。
 */
public class MonolithicModifier extends TFModifier implements ModifierTraitHook
{
    /** 固化时选中的词条 id；空字符串表示固化时没有可选的词条 */
    public static final ResourceLocation TARGET = TinkerFighter.getResource("monolithic_target");

    @Override
    protected void registerHooks(ModuleHookMap.Builder hookBuilder)
    {
        super.registerHooks(hookBuilder);
        hookBuilder.addHook(this, ModifierHooks.MODIFIER_TRAITS);
    }

    @Override
    public void addTraits(IToolContext context, ModifierEntry modifier, TraitBuilder builder, boolean firstEncounter)
    {
        if (context.getModifierLevel(TFModifiers.CURED.getId()) <= 0)
        {
            return;
        }
        ModifierId target = target(context);
        // 这里的 context 只含强化和材料特性（还没加上词条带来的词条），目标被拆掉后就不在里面了
        if (target != null && context.getModifiers().getLevel(target) > 0)
        {
            builder.add(new ModifierEntry(target, modifier.getLevel()));
        }
    }

    /**
     * 要提升的词条：固化时记下的那个。旧版本（0.2.x）固化的工具没有记录，按同样的规则从当前词条里挑。
     */
    @Nullable
    public static ModifierId target(IToolContext tool)
    {
        IModDataView data = tool.getPersistentData();
        if (!data.contains(TARGET, Tag.TAG_STRING))
        {
            return pickTarget(tool);
        }
        String id = data.getString(TARGET);
        return id.isEmpty() ? null : ModifierId.tryParse(id);
    }

    /** 挑出等级最高的词条，并列取列表里最前的；没有可选的词条时为 null */
    @Nullable
    public static ModifierId pickTarget(IToolContext tool)
    {
        // 层板与均衡一样指定第一块镶板，衬里即使叠到二级也不参与选取。
        if (LaminarArmor.matches(tool.getDefinition().getId()))
        {
            var stats = ToolMaterialHook.stats(tool.getDefinition());
            if (stats.isEmpty() || tool.getMaterials().isEmpty()) return null;
            for (var trait : MaterialRegistry.getInstance().getTraits(tool.getMaterials().get(0).getId(), stats.get(0)))
            {
                if (eligible(trait)) return trait.getId();
            }
            return null;
        }
        Set<ModifierId> candidates = new HashSet<>();
        tool.getUpgrades().getModifiers().forEach(entry -> candidates.add(entry.getId()));
        List<MaterialStatsId> stats = ToolMaterialHook.stats(tool.getDefinition());
        MaterialNBT materials = tool.getMaterials();
        for (int i = 0; i < stats.size() && i < materials.size(); i++)
        {
            MaterialRegistry.getInstance().getTraits(materials.get(i).getId(), stats.get(i)).forEach(entry -> candidates.add(entry.getId()));
        }
        ModifierEntry best = null;
        for (ModifierEntry entry : tool.getModifierList())
        {
            if (candidates.contains(entry.getId()) && eligible(entry) && (best == null || entry.getLevel() > best.getLevel()))
            {
                best = entry;
            }
        }
        return best == null ? null : best.getId();
    }

    private static boolean eligible(ModifierEntry entry)
    {
        ModifierId id = entry.getId();
        return entry.isBound() && !id.equals(TFModifiers.MONOLITHIC.getId()) && !id.equals(TFModifiers.CURED.getId())
                && entry.getModifier().shouldDisplay(false) && !ModifierManager.isInTag(id, TinkerTags.Modifiers.SLOTLESS);
    }

    @Override
    public void addTooltip(IToolStackView tool, ModifierEntry modifier, @Nullable Player player, List<Component> tooltip, TooltipKey key, TooltipFlag flag)
    {
        int bonus = modifier.getLevel();
        if (tool.getModifierLevel(TFModifiers.CURED.getId()) <= 0)
        {
            tooltip.add(modifier.getModifier().applyStyle(Component.translatable(
                    LaminarArmor.matches(tool.getDefinition().getId()) ? "modifier.tinkerfighter.monolithic.stat.laminar"
                            : "modifier.tinkerfighter.monolithic.stat.uncured", bonus)));
            return;
        }
        ModifierId target = target(tool);
        if (target != null && tool.getUpgrades().getLevel(target) + materialTraitLevel(tool, target) > 0)
        {
            tooltip.add(modifier.getModifier().applyStyle(Component.translatable("modifier.tinkerfighter.monolithic.stat",
                    ModifierManager.INSTANCE.get(target).getDisplayName(), bonus)));
        }
        else
        {
            tooltip.add(modifier.getModifier().applyStyle(Component.translatable("modifier.tinkerfighter.monolithic.stat.lost")));
        }
    }

    /** 材料特性里这个词条的等级（目标是材料特性时，部件锁定，不会被拆掉） */
    private static int materialTraitLevel(IToolStackView tool, ModifierId id)
    {
        int level = 0;
        List<MaterialStatsId> stats = ToolMaterialHook.stats(tool.getDefinition());
        MaterialNBT materials = tool.getMaterials();
        for (int i = 0; i < stats.size() && i < materials.size(); i++)
        {
            for (ModifierEntry entry : MaterialRegistry.getInstance().getTraits(materials.get(i).getId(), stats.get(i)))
            {
                if (entry.getId().equals(id))
                {
                    level += entry.getLevel();
                }
            }
        }
        return level;
    }
}
