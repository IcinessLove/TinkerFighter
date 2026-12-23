package com.diacletia.tinkerfighter.content.modifier;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.TooltipFlag;
import slimeknights.mantle.client.TooltipKey;
import slimeknights.mantle.data.loadable.primitive.EnumLoadable;
import slimeknights.mantle.data.loadable.primitive.FloatLoadable;
import slimeknights.mantle.data.loadable.record.RecordLoadable;
import slimeknights.tconstruct.library.json.LevelingValue;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.build.ToolStatsModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.display.TooltipModifierHook;
import slimeknights.tconstruct.library.modifiers.modules.ModifierModule;
import slimeknights.tconstruct.library.modifiers.modules.build.StatBoostModule.StatOperation;
import slimeknights.tconstruct.library.modifiers.modules.util.ModifierCondition;
import slimeknights.tconstruct.library.module.HookProvider;
import slimeknights.tconstruct.library.module.ModuleHook;
import slimeknights.tconstruct.library.tools.definition.module.ToolHooks;
import slimeknights.tconstruct.library.tools.nbt.IToolContext;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;
import slimeknights.tconstruct.library.tools.stat.INumericToolStat;
import slimeknights.tconstruct.library.tools.stat.ModifierStatsBuilder;
import slimeknights.tconstruct.library.tools.stat.ToolStats;

import javax.annotation.Nullable;
import java.text.DecimalFormat;
import java.util.List;

/**
 * 随工具最大耐久变化的属性加成（模块类型 tinkerfighter:durability_stat_boost），用来改殷钢的稳固（匠魂 tconstruct:solid）的攻击加成。
 * 加成 = (最大耐久 / 耐久系数 / per_durability) ^ exponent × (flat + each_level × 等级)，按 operation 作用在属性上，运算和匠魂 tconstruct:stat_boost 相同。
 * exponent 默认 1（线性）。稳固用 per_durability = 16、exponent = 0.5、flat = 0.01，即 √(最大耐久 / 耐久系数) / 4 × 1%，不随等级；
 * multiply_base 直接乘攻击白值；稳固的等级改为每级 +500 耐久，由另一个 stat_boost 模块加。
 * <ul>
 *   <li>最大耐久：工具最终的最大耐久，材料、工具类型和所有强化、特性都算上，取整方式和工具显示的耐久一样。</li>
 *   <li>耐久系数：工具的耐久倍率，主要来自工具类型（剑 1.1、劈刀 3.5、匕首 0.75 等）。最大耐久除以它，长工具不会因为耐久倍率高就多拿加成。</li>
 *   <li>不受词条先后影响：另起一个属性构建器，把工具类型和全部词条的属性先算一遍来取最大耐久。
 *       这次预算里这种模块自己不加成，避免递归；它本身不改耐久，所以不影响结果。</li>
 *   <li>工具提示显示当前加成（随最大耐久变化，百分比保留两位小数；匠魂自带的格式只到整数，3.15% 会显示成 3%），
 *       属性名用 modifier.&lt;词条命名空间&gt;.&lt;词条&gt;.&lt;属性&gt; 翻译键。</li>
 * </ul>
 */
public record DurabilityStatBoostModule(INumericToolStat<?> stat, StatOperation operation, float perDurability, float exponent, LevelingValue amount,
                                        ModifierCondition<IToolContext> condition)
        implements ModifierModule, ToolStatsModifierHook, TooltipModifierHook, ModifierCondition.ConditionalModule<IToolContext>
{
    public static final RecordLoadable<DurabilityStatBoostModule> LOADER = RecordLoadable.create(
            ToolStats.NUMERIC_LOADER.requiredField("stat", DurabilityStatBoostModule::stat),
            new EnumLoadable<>(StatOperation.class).requiredField("operation", DurabilityStatBoostModule::operation),
            FloatLoadable.min(1).requiredField("per_durability", DurabilityStatBoostModule::perDurability),
            FloatLoadable.FROM_ZERO.defaultField("exponent", 1f, DurabilityStatBoostModule::exponent),
            LevelingValue.LOADABLE.directField(DurabilityStatBoostModule::amount),
            ModifierCondition.CONTEXT_FIELD,
            DurabilityStatBoostModule::new);
    private static final List<ModuleHook<?>> DEFAULT_HOOKS = HookProvider.<DurabilityStatBoostModule>defaultHooks(ModifierHooks.TOOL_STATS, ModifierHooks.TOOLTIP);
    /** 提示里的百分比：两位小数，带正负号 */
    private static final DecimalFormat PERCENT_FORMAT = new DecimalFormat("+#.##%;-#.##%");
    /** 正在预算最大耐久：这期间这种模块不加成 */
    private static final ThreadLocal<Boolean> MEASURING = ThreadLocal.withInitial(() -> false);

    @Override
    public RecordLoadable<DurabilityStatBoostModule> getLoader()
    {
        return LOADER;
    }

    @Override
    public List<ModuleHook<?>> getDefaultHooks()
    {
        return DEFAULT_HOOKS;
    }

    /** 加成数值：(最大耐久 / 耐久系数 / per_durability) ^ exponent × (flat + each_level × 等级) */
    public float bonus(float durabilityOverMultiplier, ModifierEntry modifier)
    {
        float ratio = durabilityOverMultiplier / perDurability;
        float scale = exponent == 1 ? ratio : (float) Math.pow(ratio, exponent);
        return scale * amount.compute(modifier.getEffectiveLevel());
    }

    @Override
    public void addToolStats(IToolContext context, ModifierEntry modifier, ModifierStatsBuilder builder)
    {
        if (MEASURING.get() || !condition.matches(context, modifier) || !stat.supports(context.getItem()))
        {
            return;
        }
        float value = bonus(durabilityOverMultiplier(context), modifier);
        if (value != 0)
        {
            operation.apply(builder, stat, value);
        }
    }

    /** 动态复算工具和词条属性。只操作独立的构建器，不改成品。 */
    static ModifierStatsBuilder measureStats(IToolContext context)
    {
        ModifierStatsBuilder scratch = ModifierStatsBuilder.builder();
        MEASURING.set(true);
        try
        {
            context.getHook(ToolHooks.TOOL_STATS).addToolStats(context, scratch);
            for (ModifierEntry entry : context.getModifierList())
            {
                entry.getHook(ModifierHooks.TOOL_STATS).addToolStats(context, entry, scratch);
            }
        }
        finally
        {
            MEASURING.set(false);
        }
        return scratch;
    }

    /** 稳固按工具类型倍率折算，保留原有的强化收益。 */
    public static float durabilityOverMultiplier(IToolContext context)
    {
        ModifierStatsBuilder scratch = measureStats(context);
        // 和工具显示的最大耐久一样：先夹到范围内，再取整
        int durability = ToolStats.DURABILITY.clamp(scratch.getStat(ToolStats.DURABILITY)).intValue();
        float multiplier = scratch.getMultiplier(ToolStats.DURABILITY);
        return multiplier > 0 ? durability / multiplier : 0;
    }

    /** 已经建好属性的工具：直接用它的最大耐久和耐久倍率 */
    public static float durabilityOverMultiplier(IToolStackView tool)
    {
        float multiplier = tool.getMultiplier(ToolStats.DURABILITY);
        return multiplier > 0 ? tool.getStats().getInt(ToolStats.DURABILITY) / multiplier : 0;
    }

    @Override
    public void addTooltip(IToolStackView tool, ModifierEntry modifier, @Nullable Player player, List<Component> tooltip, TooltipKey tooltipKey, TooltipFlag tooltipFlag)
    {
        if (!condition.matches(tool, modifier) || !stat.supports(tool.getItem()))
        {
            return;
        }
        float value = bonus(durabilityOverMultiplier(tool), modifier);
        if (value != 0)
        {
            Component name = TooltipModifierHook.statName(modifier.getModifier(), stat);
            if (operation == StatOperation.ADD)
            {
                TooltipModifierHook.addFlatBoost(modifier.getModifier(), name, value, tooltip);
            }
            else
            {
                tooltip.add(modifier.getModifier().applyStyle(Component.literal(PERCENT_FORMAT.format(value) + " ").append(name)));
            }
        }
    }
}
