package com.diacletia.tinkerfighter.content.modifier;

import com.diacletia.tinkerfighter.TinkerFighter;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.TooltipFlag;
import slimeknights.mantle.client.TooltipKey;
import slimeknights.mantle.data.loadable.primitive.FloatLoadable;
import slimeknights.mantle.data.loadable.primitive.IntLoadable;
import slimeknights.mantle.data.loadable.record.RecordLoadable;
import slimeknights.tconstruct.common.TinkerEffect;
import slimeknights.tconstruct.library.json.LevelingInt;
import slimeknights.tconstruct.library.json.LevelingValue;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.armor.ModifyDamageModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.display.TooltipModifierHook;
import slimeknights.tconstruct.library.modifiers.modules.ModifierModule;
import slimeknights.tconstruct.library.modifiers.modules.technical.SlotInChargeModule;
import slimeknights.tconstruct.library.module.HookProvider;
import slimeknights.tconstruct.library.module.ModuleHook;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.capability.TinkerDataCapability;
import slimeknights.tconstruct.library.tools.context.EquipmentContext;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;
import slimeknights.tconstruct.tools.TinkerModifiers;
import slimeknights.tconstruct.tools.stats.ToolType;

import javax.annotation.Nullable;
import java.util.List;

/**
 * 复现（黑色科林斯青铜的护甲特性，匠魂 tconstruct:recurrent_protection）重写，模块类型 tinkerfighter:recurrent_protection。
 * 匠魂的模块把"每级重复挡 1 点伤害"写死在代码里，所以覆盖匠魂的 recurrent_protection.json，整个换成这个模块。
 * <ul>
 *   <li>受伤时先按身上的「重复」减伤：每级重复挡 absorb（每级特性 0.2，全身等级相加），最多 max_absorb（1，即匠魂原版的数值）。</li>
 *   <li>再把剩下伤害的 percent（40%）取整作为新的重复等级，最高 max_level（10）级，持续 duration（固定 5 秒）。</li>
 *   <li>全身只结算一次（匠魂的 SlotInCharge：由一件盔甲代表全身等级之和）；无视无敌时间的伤害（虚空、/kill）不算。</li>
 * </ul>
 * 匠魂原版：伤害的 50% 转成重复，每级挡 1 点伤害，没有等级上限，持续 5 秒 × 全身等级。
 */
public record RecurrentProtectionModule(LevelingValue percent, LevelingValue absorb, float maxAbsorb, int maxLevel, LevelingInt duration)
        implements ModifierModule, ModifyDamageModifierHook, TooltipModifierHook
{
    public static final RecordLoadable<RecurrentProtectionModule> LOADER = RecordLoadable.create(
            LevelingValue.LOADABLE.requiredField("percent", RecurrentProtectionModule::percent),
            LevelingValue.LOADABLE.requiredField("absorb", RecurrentProtectionModule::absorb),
            FloatLoadable.FROM_ZERO.requiredField("max_absorb", RecurrentProtectionModule::maxAbsorb),
            IntLoadable.FROM_ONE.requiredField("max_level", RecurrentProtectionModule::maxLevel),
            LevelingInt.LOADABLE.requiredField("duration", RecurrentProtectionModule::duration),
            RecurrentProtectionModule::new);
    private static final List<ModuleHook<?>> DEFAULT_HOOKS = HookProvider.<RecurrentProtectionModule>defaultHooks(
            ModifierHooks.MODIFY_HURT, ModifierHooks.TOOLTIP);
    private static final TinkerDataCapability.TinkerDataKey<SlotInChargeModule.SlotInCharge> SLOT_KEY =
            TinkerDataCapability.TinkerDataKey.of(TinkerFighter.getResource("recurrent_protection"));
    private static final Component ABSORB = Component.translatable("modifier.tinkerfighter.recurrent_protection.absorb");

    @Override
    public RecordLoadable<RecurrentProtectionModule> getLoader()
    {
        return LOADER;
    }

    @Override
    public List<ModuleHook<?>> getDefaultHooks()
    {
        return DEFAULT_HOOKS;
    }

    @Override
    public void addModules(ModuleHookMap.Builder builder)
    {
        builder.addModule(new SlotInChargeModule(SLOT_KEY));
    }

    /** 每级重复挡多少伤害 */
    public float absorbPerLevel(int level)
    {
        return Math.min(maxAbsorb, absorb.compute(level));
    }

    /** 匠魂的「重复」状态效果 */
    public static MobEffect effect()
    {
        return TinkerModifiers.momentumEffect.get(ToolType.ARMOR);
    }

    @Override
    public float modifyDamageTaken(IToolStackView tool, ModifierEntry modifier, EquipmentContext context, EquipmentSlot slotType, DamageSource source, float amount, boolean isDirectDamage)
    {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY))
        {
            return amount;
        }
        int level = SlotInChargeModule.getLevel(context.getTinkerData(), SLOT_KEY, slotType);
        if (level <= 0)
        {
            return amount;
        }
        LivingEntity entity = context.getEntity();
        MobEffect effect = effect();
        amount = Math.max(0, amount - TinkerEffect.getLevel(entity, effect) * absorbPerLevel(level));
        int stacks = Math.min(maxLevel, (int) (percent.compute(level) * amount));
        if (stacks > 0)
        {
            entity.addEffect(new MobEffectInstance(effect, duration.compute(level), stacks - 1, false, false, true));
        }
        return amount;
    }

    @Override
    public void addTooltip(IToolStackView tool, ModifierEntry modifier, @Nullable Player player, List<Component> tooltip, TooltipKey tooltipKey, TooltipFlag tooltipFlag)
    {
        int level = modifier.getLevel();
        TooltipModifierHook.addFlatBoost(modifier.getModifier(), ABSORB, absorbPerLevel(level), tooltip);
        tooltip.add(modifier.getModifier().applyStyle(Component.translatable("modifier.tinkerfighter.recurrent_protection.stat",
                Math.round(percent.compute(level) * 100), maxLevel, String.format("%.1f", duration.compute(level) / 20f), String.format("%.2f", maxAbsorb))));
    }
}
