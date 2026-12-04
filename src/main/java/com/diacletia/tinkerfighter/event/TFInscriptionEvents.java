package com.diacletia.tinkerfighter.event;

import com.diacletia.tinkerfighter.TinkerFighter;
import com.diacletia.tinkerfighter.content.modifier.InscriptionTraits;
import com.diacletia.tinkerfighter.library.InscriptionGlow;
import com.diacletia.tinkerfighter.library.TFUtil;
import com.diacletia.tinkerfighter.registry.TFModifiers;
import com.diacletia.tinkerfighter.world.ChunkActivityData;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;
import slimeknights.tconstruct.library.modifiers.util.StaticModifier;
import slimeknights.tconstruct.library.tools.helper.ModifierUtil;

/**
 * 铭文词条的世界侧逻辑：每秒统计共鸣人数、累计区块活动时间、更新共鸣攻速 / 拓荒移速修饰；
 * 击杀时给见闻、余威记账；拓荒的物理吸血。
 */
@Mod.EventBusSubscriber(modid = TinkerFighter.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class TFInscriptionEvents
{
    private TFInscriptionEvents() {}

    private static int level(ItemStack stack, StaticModifier<?> modifier)
    {
        return stack.isEmpty() ? 0 : ModifierUtil.getModifierLevel(stack, modifier.getId());
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event)
    {
        MinecraftServer server = event.getServer();
        if (event.phase != TickEvent.Phase.END || server == null || server.getTickCount() % 20 != 0)
        {
            return;
        }
        int holders = 0;
        for (ServerPlayer player : server.getPlayerList().getPlayers())
        {
            if (level(player.getMainHandItem(), TFModifiers.CHORUS) > 0 || level(player.getOffhandItem(), TFModifiers.CHORUS) > 0)
            {
                holders++;
            }
        }
        InscriptionTraits.Chorus.holders = holders;
        for (ServerPlayer player : server.getPlayerList().getPlayers())
        {
            if (!player.isSpectator())
            {
                ChunkActivityData.get(player.serverLevel()).add(player.chunkPosition(), 20);
            }
            updateModifiers(player);
            InscriptionGlow.updateDisplay(player, holders,
                    InscriptionGlow.toStep(InscriptionTraits.Pioneer.coefficient(ChunkActivityData.activity(player))));
        }
    }

    /** 共鸣：主手工具的攻击速度 +1% × 人数；拓荒：移动速度 +6% × 等级 × 活动系数 */
    public static void updateModifiers(Player player)
    {
        ItemStack main = player.getMainHandItem();
        int chorus = level(main, TFModifiers.CHORUS);
        TFUtil.setTransientModifier(player, Attributes.ATTACK_SPEED, InscriptionTraits.Chorus.ATTACK_SPEED_ID, "tinkerfighter.chorus",
                chorus > 0 ? 0.01 * InscriptionTraits.Chorus.counted(chorus) : 0, AttributeModifier.Operation.MULTIPLY_TOTAL);
        int pioneer = level(main, TFModifiers.PIONEER);
        double speed = pioneer > 0 ? 0.06 * InscriptionTraits.Pioneer.countedLevel(pioneer) * InscriptionTraits.Pioneer.coefficient(ChunkActivityData.activity(player)) : 0;
        TFUtil.setTransientModifier(player, Attributes.MOVEMENT_SPEED, InscriptionTraits.Pioneer.MOVEMENT_ID, "tinkerfighter.pioneer",
                Math.round(speed * 1000) / 1000.0, AttributeModifier.Operation.MULTIPLY_BASE);
    }

    /** 见闻、余威：近战或带标记的弹射物完成的击杀，记到射手 / 攻击者主手的工具上 */
    @SubscribeEvent
    public static void onDeath(LivingDeathEvent event)
    {
        DamageSource source = event.getSource();
        if (!(source.getEntity() instanceof Player player) || player.level().isClientSide)
        {
            return;
        }
        Entity direct = source.getDirectEntity();
        boolean credited = direct == player || direct instanceof Projectile projectile && projectile.getPersistentData().getBoolean(InscriptionTraits.KILL_CREDIT);
        if (!credited)
        {
            return;
        }
        ItemStack weapon = player.getMainHandItem();
        if (level(weapon, TFModifiers.BESTIARY) > 0)
        {
            InscriptionTraits.Bestiary.record(weapon, ForgeRegistries.ENTITY_TYPES.getKey(event.getEntity().getType()));
        }
        if (level(weapon, TFModifiers.LINGERING_MIGHT) > 0)
        {
            InscriptionTraits.LingeringMight.onKill(weapon, player.level().getGameTime());
        }
    }

    /** 拓荒：按实际扣掉的生命值（护甲、伤害吸收、过量伤害都已扣除）吸血 */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDamage(LivingDamageEvent event)
    {
        DamageSource source = event.getSource();
        if (event.isCanceled() || !(source.getEntity() instanceof Player player) || player.level().isClientSide)
        {
            return;
        }
        float actual = Math.min(event.getAmount(), event.getEntity().getHealth());
        if (actual <= 0)
        {
            return;
        }
        float lifesteal = 0;
        Entity direct = source.getDirectEntity();
        if (direct == player && source.is(DamageTypes.PLAYER_ATTACK))
        {
            int pioneer = level(player.getMainHandItem(), TFModifiers.PIONEER);
            if (pioneer > 0)
            {
                lifesteal = 0.03f * InscriptionTraits.Pioneer.countedLevel(pioneer) * InscriptionTraits.Pioneer.coefficient(ChunkActivityData.activity(player));
            }
        }
        else if (direct instanceof Projectile projectile && source.is(DamageTypeTags.IS_PROJECTILE))
        {
            lifesteal = projectile.getPersistentData().getFloat(InscriptionTraits.Pioneer.PROJECTILE_LIFESTEAL);
        }
        if (lifesteal > 0)
        {
            player.heal(actual * lifesteal);
        }
    }
}
