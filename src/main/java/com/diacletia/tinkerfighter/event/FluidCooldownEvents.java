package com.diacletia.tinkerfighter.event;

import com.diacletia.tinkerfighter.TinkerFighter;
import com.diacletia.tinkerfighter.library.AbilityCooldown;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraftforge.event.entity.living.LivingGetProjectileEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import slimeknights.tconstruct.common.TinkerTags;
import slimeknights.tconstruct.library.tools.helper.ModifierUtil;

import java.util.function.Predicate;

/**
 * 匠魂流体技能冷却里靠事件实现的部分（其余见 {@link AbilityCooldown}）：
 * <ul>
 *   <li>玻璃手里剑、玻璃投斧冷却中扔不出去；带喷溅的钓鱼竿冷却中甩不出去（已经甩出去的照样能收回来）。</li>
 *   <li>玻璃箭冷却中射不出去：弓 / 弩找箭时跳过它，改用背包里下一组能用的箭，没有就拉不开弓。</li>
 * </ul>
 * 两边都判断（冷却效果会同步到客户端），客户端不会先放出动作。
 */
@Mod.EventBusSubscriber(modid = TinkerFighter.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class FluidCooldownEvents
{
    private FluidCooldownEvents() {}

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onRightClickItem(PlayerInteractEvent.RightClickItem event)
    {
        if (blocksUse(event.getEntity(), event.getItemStack()))
        {
            // 和原版物品冷却一样返回 PASS：另一只手照样能用
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.PASS);
        }
    }

    /** 冷却中不能右键使用的物品：玻璃手里剑 / 投斧；带喷溅、还没甩出去的钓鱼竿 */
    public static boolean blocksUse(Player player, ItemStack stack)
    {
        AbilityCooldown glass = AbilityCooldown.glassAmmo(stack);
        if (glass != null)
        {
            return glass != AbilityCooldown.GLASS_ARROW && !glass.isReady(player);
        }
        return player.fishing == null && stack.is(TinkerTags.Items.FISHING_RODS)
                && ModifierUtil.getModifierLevel(stack, AbilityCooldown.SPILLING.id()) > 0 && !AbilityCooldown.SPILLING.isReady(player);
    }

    /** 原版和匠魂的弓、弩找到的箭最后都经过这个事件 */
    @SubscribeEvent
    public static void onGetProjectile(LivingGetProjectileEvent event)
    {
        if (event.getEntity() instanceof Player player && arrowCooling(player, event.getProjectileItemStack()))
        {
            event.setProjectileItemStack(otherAmmo(player, event.getProjectileWeaponItemStack()));
        }
    }

    private static boolean arrowCooling(Player player, ItemStack stack)
    {
        return AbilityCooldown.glassAmmo(stack) == AbilityCooldown.GLASS_ARROW && !AbilityCooldown.GLASS_ARROW.isReady(player);
    }

    /** 按原版 Player#getProjectile 的顺序（副手、主手，再背包）找箭，跳过冷却中的玻璃箭；创造模式找不到时给普通箭 */
    public static ItemStack otherAmmo(Player player, ItemStack weapon)
    {
        if (weapon.getItem() instanceof ProjectileWeaponItem launcher)
        {
            Predicate<ItemStack> held = launcher.getSupportedHeldProjectiles();
            for (InteractionHand hand : new InteractionHand[] {InteractionHand.OFF_HAND, InteractionHand.MAIN_HAND})
            {
                ItemStack stack = player.getItemInHand(hand);
                if (held.test(stack) && !arrowCooling(player, stack))
                {
                    return stack;
                }
            }
            Predicate<ItemStack> supported = launcher.getAllSupportedProjectiles();
            Inventory inventory = player.getInventory();
            for (int i = 0; i < inventory.getContainerSize(); i++)
            {
                ItemStack stack = inventory.getItem(i);
                if (supported.test(stack) && !arrowCooling(player, stack))
                {
                    return stack;
                }
            }
        }
        return player.getAbilities().instabuild ? new ItemStack(Items.ARROW) : ItemStack.EMPTY;
    }
}
