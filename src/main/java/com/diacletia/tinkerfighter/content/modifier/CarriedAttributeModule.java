package com.diacletia.tinkerfighter.content.modifier;

import com.diacletia.tinkerfighter.TinkerFighter;
import com.diacletia.tinkerfighter.library.CarriedAttributeHook;
import com.diacletia.tinkerfighter.library.CarriedAttributeHook.Sink;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import slimeknights.mantle.client.TooltipKey;
import slimeknights.mantle.data.loadable.Loadables;
import slimeknights.mantle.data.loadable.record.RecordLoadable;
import slimeknights.tconstruct.library.json.LevelingValue;
import slimeknights.tconstruct.library.json.TinkerLoadables;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.display.TooltipModifierHook;
import slimeknights.tconstruct.library.modifiers.modules.ModifierModule;
import slimeknights.tconstruct.library.modifiers.modules.behavior.AttributeModule;
import slimeknights.tconstruct.library.modifiers.modules.util.ModifierCondition;
import slimeknights.tconstruct.library.module.HookProvider;
import slimeknights.tconstruct.library.module.ModuleHook;
import slimeknights.tconstruct.library.tools.item.IModifiable;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;

import javax.annotation.Nullable;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 放在背包里就生效的属性（模块类型 tinkerfighter:carried_attribute），用来改殷钢的稳固（匠魂 tconstruct:solid）的减速和加重力。
 * 匠魂原版的属性模块只在手持、穿戴的栏位生效；覆盖匠魂的 solid.json，把这两个属性模块换成这个模块，数值不变。
 * <ul>
 *   <li>玩家：背包里每一件没损坏的工具各算一份，快捷栏、盔甲栏、副手都在内；不是玩家的生物仍只算装备栏。</li>
 *   <li>同一属性、同一运算合成一个修饰符：add 和 multiply_base 相加，multiply_total 连乘，和原版每个栏位各一个修饰符的结果相同。</li>
 *   <li>服务端每 {@value #INTERVAL} 刻重算一次，属性照原版同步给客户端。</li>
 *   <li>字段照抄匠魂的 tconstruct:attribute，只是不要 slots；数值用 flat / each_level。</li>
 * </ul>
 */
public record CarriedAttributeModule(Attribute attribute, AttributeModifier.Operation operation, LevelingValue amount,
                                     AttributeModule.TooltipStyle tooltipStyle, ModifierCondition<IToolStackView> condition)
        implements ModifierModule, TooltipModifierHook, CarriedAttributeHook, ModifierCondition.ConditionalModule<IToolStackView>
{
    public static final ModuleHook<CarriedAttributeHook> HOOK = ModifierHooks.<CarriedAttributeHook>register(
            TinkerFighter.getResource("carried_attribute"), CarriedAttributeHook.class, CarriedAttributeModule::merge, (tool, modifier, sink) -> {});
    public static final RecordLoadable<CarriedAttributeModule> LOADER = RecordLoadable.create(
            Loadables.ATTRIBUTE.requiredField("attribute", CarriedAttributeModule::attribute),
            TinkerLoadables.OPERATION.requiredField("operation", CarriedAttributeModule::operation),
            LevelingValue.LOADABLE.directField(CarriedAttributeModule::amount),
            AttributeModule.TooltipStyle.LOADABLE.defaultField("tooltip_style", AttributeModule.TooltipStyle.ATTRIBUTE, CarriedAttributeModule::tooltipStyle),
            ModifierCondition.TOOL_FIELD,
            CarriedAttributeModule::new);
    private static final List<ModuleHook<?>> DEFAULT_HOOKS = HookProvider.<CarriedAttributeModule>defaultHooks(HOOK, ModifierHooks.TOOLTIP);

    /** 重算间隔（刻） */
    public static final int INTERVAL = 5;
    private static final String NAME = TinkerFighter.MOD_ID + ".carried";
    private static final String TOOLTIP_KEY = "tooltip." + TinkerFighter.MOD_ID + ".carried_attribute";
    /** 读到过的所有属性 + 运算：没有工具提供时要把修饰符摘掉 */
    private static final Set<Key> KEYS = ConcurrentHashMap.newKeySet();

    /** 一个属性 + 运算对应一个固定 UUID 的修饰符 */
    private record Key(Attribute attribute, AttributeModifier.Operation operation)
    {
        UUID uuid()
        {
            String name = NAME + "." + BuiltInRegistries.ATTRIBUTE.getKey(attribute) + "." + operation.name();
            return UUID.nameUUIDFromBytes(name.getBytes(StandardCharsets.UTF_8));
        }
    }

    public CarriedAttributeModule
    {
        KEYS.add(new Key(attribute, operation));
    }

    private static CarriedAttributeHook merge(Collection<CarriedAttributeHook> hooks)
    {
        return (tool, modifier, sink) -> {
            for (CarriedAttributeHook hook : hooks)
            {
                hook.addCarriedAttributes(tool, modifier, sink);
            }
        };
    }

    @Override
    public RecordLoadable<CarriedAttributeModule> getLoader()
    {
        return LOADER;
    }

    @Override
    public List<ModuleHook<?>> getDefaultHooks()
    {
        return DEFAULT_HOOKS;
    }

    @Override
    public void addCarriedAttributes(IToolStackView tool, ModifierEntry modifier, Sink sink)
    {
        if (condition.matches(tool, modifier))
        {
            float value = amount.compute(modifier);
            if (value != 0)
            {
                sink.accept(attribute, operation, value);
            }
        }
    }

    /** 和匠魂属性模块一样的提示，后面注明放在背包里就生效 */
    @Override
    public void addTooltip(IToolStackView tool, ModifierEntry modifier, @Nullable Player player, List<Component> tooltip, TooltipKey tooltipKey, TooltipFlag tooltipFlag)
    {
        if (tooltipStyle == AttributeModule.TooltipStyle.NONE || !condition.matches(tool, modifier))
        {
            return;
        }
        float value = amount.compute(modifier);
        if (value != 0)
        {
            List<Component> lines = new ArrayList<>();
            AttributeModule.addTooltip(modifier.getModifier(), attribute, operation, tooltipStyle, value, null, player, lines);
            for (Component line : lines)
            {
                tooltip.add(Component.translatable(TOOLTIP_KEY, line).withStyle(line.getStyle()));
            }
        }
    }

    /** 按实体现在带着的工具重设修饰符（服务端） */
    public static void update(LivingEntity entity)
    {
        if (KEYS.isEmpty())
        {
            return;
        }
        Map<Key, Double> totals = new HashMap<>();
        Sink sink = (attribute, operation, amount) -> totals.merge(new Key(attribute, operation), amount,
                operation == AttributeModifier.Operation.MULTIPLY_TOTAL ? (a, b) -> (1 + a) * (1 + b) - 1 : Double::sum);
        if (entity instanceof Player player)
        {
            Inventory inventory = player.getInventory();
            for (int i = 0; i < inventory.getContainerSize(); i++)
            {
                collect(inventory.getItem(i), sink);
            }
        }
        else
        {
            for (EquipmentSlot slot : EquipmentSlot.values())
            {
                collect(entity.getItemBySlot(slot), sink);
            }
        }
        for (Key key : KEYS)
        {
            AttributeInstance instance = entity.getAttribute(key.attribute());
            if (instance == null)
            {
                continue;
            }
            UUID uuid = key.uuid();
            AttributeModifier current = instance.getModifier(uuid);
            double total = totals.getOrDefault(key, 0d);
            if (total == 0)
            {
                if (current != null)
                {
                    instance.removeModifier(uuid);
                }
            }
            else if (current == null || current.getAmount() != total)
            {
                if (current != null)
                {
                    instance.removeModifier(uuid);
                }
                instance.addTransientModifier(new AttributeModifier(uuid, NAME, total, key.operation()));
            }
        }
    }

    /** 一件物品：匠魂工具、没损坏才算 */
    private static void collect(ItemStack stack, Sink sink)
    {
        if (stack.isEmpty() || !(stack.getItem() instanceof IModifiable))
        {
            return;
        }
        ToolStack tool = ToolStack.from(stack);
        if (tool.isBroken())
        {
            return;
        }
        for (ModifierEntry entry : tool.getModifierList())
        {
            entry.getHook(HOOK).addCarriedAttributes(tool, entry, sink);
        }
    }
}
