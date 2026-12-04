package com.diacletia.tinkerfighter.content.modifier;

import com.diacletia.tinkerfighter.library.TFCooldowns;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import slimeknights.mantle.data.loadable.record.RecordLoadable;
import slimeknights.mantle.data.loadable.record.SingletonLoader;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.interaction.EdibleEffectHook;
import slimeknights.tconstruct.library.modifiers.modules.ModifierModule;
import slimeknights.tconstruct.library.module.HookProvider;
import slimeknights.tconstruct.library.module.ModuleHook;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;

import java.util.List;

/**
 * 本模组「开胃」的食用效果（模块类型 tinkerfighter:edible_cure_random_effect）：
 * 和匠魂奶酪一样随机移除一个牛奶能清除的状态效果，候选里另外加上咒刃（近战 / 箭矢）、迅刃、顺势一击的冷却。
 * <p>
 * 只用在奶酪部件（弓弦、黏液靴绑带）被吃掉时；直接吃奶酪、奶酪块仍走匠魂自己的逻辑，不能移除这些冷却。
 * 全程不给冷却加"牛奶能治"，所以牛奶在任何时候都移除不了它们。
 */
public enum CheeseCureModule implements ModifierModule, EdibleEffectHook
{
    INSTANCE;

    public static final RecordLoadable<CheeseCureModule> LOADER = new SingletonLoader<>(INSTANCE);
    private static final List<ModuleHook<?>> DEFAULT_HOOKS = HookProvider.<CheeseCureModule>defaultHooks(ModifierHooks.EDIBLE_EFFECT);

    @Override
    public RecordLoadable<CheeseCureModule> getLoader()
    {
        return LOADER;
    }

    @Override
    public List<ModuleHook<?>> getDefaultHooks()
    {
        return DEFAULT_HOOKS;
    }

    @Override
    public void onToolEaten(IToolStackView tool, ModifierEntry modifier, Player player, EquipmentSlot slot, int hunger, float saturation, List<ItemStack> stacks)
    {
        removeRandomEffect(player);
    }

    /** 从"牛奶能清除的效果 + 奶酪部件能清除的冷却"里随机移除一个 */
    public static void removeRandomEffect(LivingEntity entity)
    {
        if (entity.level().isClientSide)
        {
            return;
        }
        List<MobEffect> candidates = entity.getActiveEffects().stream()
                .filter(instance -> instance.getCurativeItems().stream().anyMatch(stack -> stack.is(Items.MILK_BUCKET))
                        || TFCooldowns.isCheeseCurable(instance.getEffect()))
                .map(MobEffectInstance::getEffect)
                .toList();
        if (!candidates.isEmpty())
        {
            entity.removeEffect(candidates.get(entity.getRandom().nextInt(candidates.size())));
        }
    }
}
