package com.diacletia.tinkerfighter.library;

import com.diacletia.tinkerfighter.content.effect.CooldownEffect;
import com.diacletia.tinkerfighter.registry.TFEffects;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.RegistryObject;
import slimeknights.tconstruct.TConstruct;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.tools.helper.ModifierUtil;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;
import slimeknights.tconstruct.library.tools.stat.ToolStats;
import slimeknights.tconstruct.tools.data.ModifierIds;

import javax.annotation.Nullable;
import java.util.List;

/**
 * 匠魂的位移类技能冷却：冷却 = 基础秒数 / 工具的拉弓速度，按玩家（实体）计时，同一技能换一件工具也在冷却中。
 * <ul>
 *   <li>重击、腾跃、飞跃、折跃：见 SlingCooldownModule，成功弹出后开始冷却；冷却中右键 / 头盔快捷键不会开始蓄力。</li>
 *   <li>抓钩：见 GrappleCooldownModule，真正把人拉过去时开始冷却；冷却中抛出的钩子只是普通鱼钩。</li>
 *   <li>末影传送：见 MobilityCooldownEvents#onEnderporting，传送成功时开始冷却；冷却中不传送（攻击、挖掘、箭矢照常）。</li>
 * </ul>
 * 前五个是覆盖匠魂的词条 JSON（data/tconstruct/tinkering/modifiers）加进去的模块；末影传送是匠魂的代码词条，只能用事件。
 */
public enum MobilityAbility
{
    BONKING(ModifierIds.bonking, 10, TFEffects.BONKING_COOLDOWN),
    FLINGING(ModifierIds.flinging, 15, TFEffects.FLINGING_COOLDOWN),
    SPRINGING(ModifierIds.springing, 20, TFEffects.SPRINGING_COOLDOWN),
    WARPING(ModifierIds.warping, 20, TFEffects.WARPING_COOLDOWN),
    GRAPPLE(ModifierIds.grapple, 15, TFEffects.GRAPPLE_COOLDOWN),
    ENDERPORTING(new ModifierId(TConstruct.MOD_ID, "enderporting"), 30, TFEffects.ENDERPORTING_COOLDOWN);

    private final ModifierId id;
    private final int baseSeconds;
    private final RegistryObject<CooldownEffect> effect;

    MobilityAbility(ModifierId id, int baseSeconds, RegistryObject<CooldownEffect> effect)
    {
        this.id = id;
        this.baseSeconds = baseSeconds;
        this.effect = effect;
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

    @Nullable
    public static MobilityAbility byId(ModifierId id)
    {
        for (MobilityAbility ability : values())
        {
            if (ability.id.equals(id))
            {
                return ability;
            }
        }
        return null;
    }

    /** 冷却总长（刻）= 基础秒数 × 20 / 拉弓速度；没有拉弓速度的工具按 1 算 */
    public int ticks(float drawSpeed)
    {
        return Math.max(1, Math.round(baseSeconds * 20f / Math.max(drawSpeed, 0.1f)));
    }

    public int ticks(IToolStackView tool)
    {
        return ticks(tool.getStats().get(ToolStats.DRAW_SPEED));
    }

    public boolean isReady(LivingEntity entity)
    {
        return TFCooldowns.isReady(entity, effect());
    }

    public void start(LivingEntity entity, int ticks)
    {
        TFCooldowns.start(entity, effect(), ticks);
    }

    /** 物品图标上的冷却遮罩比例；这件物品没有这个技能时为 0 */
    public float overlayFraction(Player player, ItemStack stack)
    {
        if (ModifierUtil.getModifierLevel(stack, id) <= 0)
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
