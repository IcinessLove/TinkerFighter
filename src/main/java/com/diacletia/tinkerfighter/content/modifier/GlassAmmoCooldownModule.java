package com.diacletia.tinkerfighter.content.modifier;

import com.diacletia.tinkerfighter.TinkerFighter;
import com.diacletia.tinkerfighter.library.AbilityCooldown;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import slimeknights.mantle.client.TooltipKey;
import slimeknights.mantle.data.loadable.record.RecordLoadable;
import slimeknights.mantle.data.loadable.record.SingletonLoader;
import slimeknights.tconstruct.TConstruct;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.display.TooltipModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.ranged.ProjectileFuseModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.ranged.ProjectileHitModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.ranged.ProjectileLaunchModifierHook;
import slimeknights.tconstruct.library.modifiers.modules.ModifierModule;
import slimeknights.tconstruct.library.module.HookProvider;
import slimeknights.tconstruct.library.module.ModuleHook;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;
import slimeknights.tconstruct.library.tools.nbt.ModDataNBT;
import slimeknights.tconstruct.library.tools.nbt.ModifierNBT;

import javax.annotation.Nullable;
import java.util.List;

/**
 * 玻璃弹药（带迸射的手里剑、投斧、箭）的冷却（模块类型 tinkerfighter:glass_ammo_cooldown），
 * 放在覆盖的 tconstruct:smashing 词条 JSON 里、排在匠魂迸射模块后面。
 * <ul>
 *   <li>匠魂射出时把弹药里的流体量记在弹体上，命中时流体生效就扣掉（用完清除）。这里射出时记下流体量，
 *       每次命中（生物、方块、引信到时）后看它少没少，少了就是流体生效了，给射手开始这种弹药的冷却（固定 5 秒）。</li>
 *   <li>手里剑、投斧、箭各算各的；冷却中这种玻璃弹药扔不出去 / 射不出去，见 FluidCooldownEvents。</li>
 * </ul>
 */
public enum GlassAmmoCooldownModule implements ModifierModule, ProjectileLaunchModifierHook.NoShooter, ProjectileHitModifierHook, ProjectileFuseModifierHook, TooltipModifierHook
{
    INSTANCE;

    /** 匠魂迸射记在弹体上的剩余流体量 */
    private static final ResourceLocation SMASHING_AMOUNT = TConstruct.getResource("smashing_amount");
    /** 上次看到的流体量（射出时 / 上一次生效后） */
    private static final ResourceLocation LAST_AMOUNT = TinkerFighter.getResource("smashing_amount");
    /** 哪种玻璃弹药（{@link AbilityCooldown} 的名字） */
    private static final ResourceLocation KIND = TinkerFighter.getResource("glass_ammo");

    public static final RecordLoadable<GlassAmmoCooldownModule> LOADER = new SingletonLoader<>(INSTANCE);
    private static final List<ModuleHook<?>> DEFAULT_HOOKS = HookProvider.<GlassAmmoCooldownModule>defaultHooks(
            ModifierHooks.PROJECTILE_LAUNCH, ModifierHooks.PROJECTILE_SHOT, ModifierHooks.PROJECTILE_HIT, ModifierHooks.PROJECTILE_FUSE, ModifierHooks.TOOLTIP);

    @Override
    public RecordLoadable<GlassAmmoCooldownModule> getLoader()
    {
        return LOADER;
    }

    @Override
    public List<ModuleHook<?>> getDefaultHooks()
    {
        return DEFAULT_HOOKS;
    }

    /** 匠魂迸射刚把流体记到弹体上 */
    @Override
    public void onProjectileShoot(IToolStackView tool, ModifierEntry modifier, @Nullable LivingEntity shooter, ItemStack ammo, Projectile projectile,
                                  @Nullable AbstractArrow arrow, ModDataNBT persistentData, boolean primary)
    {
        AbilityCooldown kind = AbilityCooldown.glassAmmo(tool.getItem());
        int amount = persistentData.getInt(SMASHING_AMOUNT);
        if (kind != null && amount > 0)
        {
            persistentData.putInt(LAST_AMOUNT, amount);
            persistentData.putString(KIND, kind.name());
        }
    }

    @Override
    public boolean onProjectileHitEntity(ModifierNBT modifiers, ModDataNBT persistentData, ModifierEntry modifier, Projectile projectile, EntityHitResult hit,
                                         @Nullable LivingEntity attacker, @Nullable LivingEntity target, boolean notBlocked)
    {
        afterHit(persistentData, projectile, attacker);
        return false;
    }

    @Override
    public void onProjectileHitBlock(ModifierNBT modifiers, ModDataNBT persistentData, ModifierEntry modifier, Projectile projectile, BlockHitResult hit, @Nullable LivingEntity attacker)
    {
        afterHit(persistentData, projectile, attacker);
    }

    @Override
    public void onProjectileFuseFinish(ModifierNBT modifiers, ModDataNBT persistentData, ModifierEntry modifier, ItemStack ammo, Projectile projectile, @Nullable AbstractArrow arrow)
    {
        afterHit(persistentData, projectile, null);
    }

    /** 匠魂迸射处理完这次命中之后：流体少了就开始冷却 */
    private static void afterHit(ModDataNBT data, Projectile projectile, @Nullable LivingEntity attacker)
    {
        if (projectile.level().isClientSide || !data.contains(KIND, Tag.TAG_STRING))
        {
            return;
        }
        int now = data.getInt(SMASHING_AMOUNT);
        if (now >= data.getInt(LAST_AMOUNT))
        {
            return;
        }
        data.putInt(LAST_AMOUNT, now);
        LivingEntity owner = attacker != null ? attacker : projectile.getOwner() instanceof LivingEntity living ? living : null;
        AbilityCooldown kind = kind(data.getString(KIND));
        if (owner != null && kind != null)
        {
            kind.start(owner, kind.ticks(1));
        }
    }

    @Nullable
    private static AbilityCooldown kind(String name)
    {
        for (AbilityCooldown ability : AbilityCooldown.values())
        {
            if (ability.name().equals(name))
            {
                return ability;
            }
        }
        return null;
    }

    @Override
    public void addTooltip(IToolStackView tool, ModifierEntry modifier, @Nullable Player player, List<Component> tooltip, TooltipKey tooltipKey, TooltipFlag tooltipFlag)
    {
        AbilityCooldown kind = AbilityCooldown.glassAmmo(tool.getItem());
        if (kind != null)
        {
            kind.addTooltip(tool, modifier, player, tooltip);
        }
    }
}
