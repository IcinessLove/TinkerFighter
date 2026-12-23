package com.diacletia.tinkerfighter.library;

import com.diacletia.tinkerfighter.content.effect.CooldownEffect;
import com.diacletia.tinkerfighter.registry.TFEffects;
import com.diacletia.tinkerfighter.registry.TFModifiers;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.RegistryObject;
import slimeknights.tconstruct.TConstruct;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.tools.helper.ModifierUtil;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;
import slimeknights.tconstruct.library.tools.stat.FloatToolStat;
import slimeknights.tconstruct.library.tools.stat.ToolStats;
import slimeknights.tconstruct.tools.TinkerTools;
import slimeknights.tconstruct.tools.data.ModifierIds;

import javax.annotation.Nullable;
import java.util.List;
import java.util.function.Supplier;

/**
 * 匠魂技能的冷却：按玩家（实体）计时，同一技能换一件工具也在冷却中。
 * 冷却 = 基础秒数，或基础秒数 / 工具的拉弓速度、攻击速度（没有这项属性的工具按 1 算）。
 * <ul>
 *   <li>重击、腾跃、飞跃、折跃：见 SlingCooldownModule，成功弹出后开始冷却；冷却中右键 / 头盔快捷键不会开始蓄力。</li>
 *   <li>抓钩：见 GrappleCooldownModule，真正把人拉过去时开始冷却；冷却中抛出的钩子只是普通鱼钩。</li>
 *   <li>末影传送：见 MobilityCooldownEvents#onEnderporting，传送成功时开始冷却；冷却中不传送（攻击、挖掘、箭矢照常）。</li>
 *   <li>咕噜、喷洒、喷溅：见 SlurpingCooldownModule、SpittingCooldownModule、SpillingCooldownModule，流体真正生效时开始冷却；
 *       冷却中咕噜、喷洒用不了，喷溅不喷流体（攻击照常），带喷溅的钓鱼竿甩不出去。</li>
 *   <li>润湿：本模组自己的润湿（CooledWettingModifier，替换了匠魂润湿的配方），打湿自己后开始冷却。</li>
 *   <li>坚守（玛玉灵护甲）：见 WardedCooldownModule，真的减了伤才开始冷却；冷却中所有坚守盔甲都不减伤，换装备不刷新。</li>
 *   <li>玻璃手里剑、投斧、箭（迸射）：见 GlassAmmoCooldownModule，命中时流体生效才开始冷却，三种各算各的；
 *       冷却中这种玻璃弹药扔不出去 / 射不出去（见 FluidCooldownEvents）。</li>
 * </ul>
 * 除润湿外都是覆盖匠魂的词条 JSON（data/tconstruct/tinkering/modifiers）加进去的模块；末影传送是匠魂的代码词条，只能用事件。
 */
public enum AbilityCooldown
{
    BONKING(ModifierIds.bonking, 10, ToolStats.DRAW_SPEED, TFEffects.BONKING_COOLDOWN),
    FLINGING(ModifierIds.flinging, 15, ToolStats.DRAW_SPEED, TFEffects.FLINGING_COOLDOWN),
    SPRINGING(ModifierIds.springing, 20, ToolStats.DRAW_SPEED, TFEffects.SPRINGING_COOLDOWN),
    WARPING(ModifierIds.warping, 20, ToolStats.DRAW_SPEED, TFEffects.WARPING_COOLDOWN),
    GRAPPLE(ModifierIds.grapple, 15, ToolStats.DRAW_SPEED, TFEffects.GRAPPLE_COOLDOWN),
    ENDERPORTING(new ModifierId(TConstruct.MOD_ID, "enderporting"), 30, ToolStats.DRAW_SPEED, TFEffects.ENDERPORTING_COOLDOWN),
    SLURPING(ModifierIds.slurping, 5, null, TFEffects.SLURPING_COOLDOWN),
    SPITTING(ModifierIds.spitting, 5, ToolStats.DRAW_SPEED, TFEffects.SPITTING_COOLDOWN),
    SPILLING(ModifierIds.spilling, 5, ToolStats.ATTACK_SPEED, TFEffects.SPILLING_COOLDOWN),
    WETTING(TFModifiers.WETTING.getId(), 5, null, TFEffects.WETTING_COOLDOWN),
    WARDED(new ModifierId(TConstruct.MOD_ID, "warded"), 5, null, TFEffects.WARDED_COOLDOWN),
    GLASS_SHURIKEN(ModifierIds.smashing, 5, TFEffects.GLASS_SHURIKEN_COOLDOWN, TinkerTools.shuriken),
    GLASS_THROWING_AXE(ModifierIds.smashing, 5, TFEffects.GLASS_THROWING_AXE_COOLDOWN, TinkerTools.throwingAxe),
    GLASS_ARROW(ModifierIds.smashing, 5, TFEffects.GLASS_ARROW_COOLDOWN, TinkerTools.arrow);

    private final ModifierId id;
    private final int baseSeconds;
    /** 冷却按这项属性缩短；null = 固定秒数 */
    @Nullable
    private final FloatToolStat stat;
    private final RegistryObject<CooldownEffect> effect;
    /** 只对这种物品生效（玻璃弹药按种类分开）；null = 带这个词条的任何工具 */
    @Nullable
    private final Supplier<? extends Item> item;

    AbilityCooldown(ModifierId id, int baseSeconds, @Nullable FloatToolStat stat, RegistryObject<CooldownEffect> effect)
    {
        this(id, baseSeconds, stat, effect, null);
    }

    AbilityCooldown(ModifierId id, int baseSeconds, RegistryObject<CooldownEffect> effect, Supplier<? extends Item> item)
    {
        this(id, baseSeconds, null, effect, item);
    }

    AbilityCooldown(ModifierId id, int baseSeconds, @Nullable FloatToolStat stat, RegistryObject<CooldownEffect> effect, @Nullable Supplier<? extends Item> item)
    {
        this.id = id;
        this.baseSeconds = baseSeconds;
        this.stat = stat;
        this.effect = effect;
        this.item = item;
    }

    public ModifierId id()
    {
        return id;
    }

    public int baseSeconds()
    {
        return baseSeconds;
    }

    public CooldownEffect effect()
    {
        return effect.get();
    }

    /** 词条对应的技能（玻璃弹药三种共用迸射词条，不从这里找，见 {@link #glassAmmo}） */
    @Nullable
    public static AbilityCooldown byId(ModifierId id)
    {
        for (AbilityCooldown ability : values())
        {
            if (ability.item == null && ability.id.equals(id))
            {
                return ability;
            }
        }
        return null;
    }

    /** 这种物品是哪种玻璃弹药（手里剑 / 投斧 / 箭）；别的物品为 null */
    @Nullable
    public static AbilityCooldown glassAmmo(Item item)
    {
        for (AbilityCooldown ability : values())
        {
            if (ability.item != null && ability.item.get() == item)
            {
                return ability;
            }
        }
        return null;
    }

    /** 这件物品是不是玻璃弹药（带迸射的手里剑 / 投斧 / 箭），是的话是哪种 */
    @Nullable
    public static AbilityCooldown glassAmmo(ItemStack stack)
    {
        AbilityCooldown ability = glassAmmo(stack.getItem());
        return ability != null && ModifierUtil.getModifierLevel(stack, ability.id) > 0 ? ability : null;
    }

    /** 冷却总长（刻）= 基础秒数 × 20 / 属性值；固定秒数的技能不看属性 */
    public int ticks(float statValue)
    {
        return stat == null ? baseSeconds * 20 : Math.max(1, Math.round(baseSeconds * 20f / Math.max(statValue, 0.1f)));
    }

    public int ticks(IToolStackView tool)
    {
        return ticks(stat == null ? 1 : tool.getStats().get(stat));
    }

    public boolean isReady(LivingEntity entity)
    {
        return TFCooldowns.isReady(entity, effect());
    }

    public void start(LivingEntity entity, int ticks)
    {
        TFCooldowns.start(entity, effect(), ticks);
    }

    /** 这件物品会不会受这个冷却影响（画遮罩用） */
    public boolean appliesTo(ItemStack stack)
    {
        return (item == null || stack.is(item.get())) && ModifierUtil.getModifierLevel(stack, id) > 0;
    }

    /** 物品图标上的冷却遮罩比例；这件物品没有这个技能时为 0 */
    public float overlayFraction(Player player, ItemStack stack)
    {
        if (!appliesTo(stack))
        {
            return 0;
        }
        int left = TFCooldowns.remaining(player, effect());
        return left > 0 ? left / (float) ticks(ToolStack.from(stack)) : 0;
    }

    /** Shift 提示：「重击冷却：x 秒」+ 剩余 / 就绪 */
    public void addTooltip(IToolStackView tool, ModifierEntry modifier, @Nullable Player player, List<Component> tooltip)
    {
        tooltip.add(modifier.getModifier().applyStyle(Component.translatable("modifier.tinkerfighter.mobility_cooldown.stat",
                modifier.getModifier().getDisplayName(), String.format("%.1f", ticks(tool) / 20f))));
        tooltip.add(TFCooldowns.tooltipLine(player, effect(), null));
    }
}
