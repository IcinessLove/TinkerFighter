package com.diacletia.tinkerfighter.gametest;

import com.diacletia.tinkerfighter.TinkerFighter;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.CriticalHitEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import slimeknights.tconstruct.library.tools.context.ToolAttackContext;
import slimeknights.tconstruct.tools.TinkerTools;

@GameTestHolder(TinkerFighter.MOD_ID)
@PrefixGameTestTemplate(false)
public class JavelinJumpTests
{
    private static ToolAttackContext.Builder attack(Player player, LivingEntity target, InteractionHand hand)
    {
        return ToolAttackContext.attacker(player).target(target).hand(hand).baseDamage(8f).cooldown(1f);
    }

    private static void check(GameTestHelper helper, ToolAttackContext hit, float expected, String label)
    {
        helper.assertTrue(hit.getCriticalModifier() == expected && hit.isCritical() == (expected > 1f)
                && hit.isFullyCharged() && hit.getBaseDamage() == 8f,
                label + " expected " + expected + ", got " + hit.getCriticalModifier());
    }

    @GameTest(template = "empty")
    public static void javelinJumpHands(GameTestHelper helper)
    {
        var player = helper.makeMockPlayer();
        var target = EntityType.PIG.create(helper.getLevel());
        player.setOnGround(false);
        player.fallDistance = 1f;
        for (InteractionHand hand : InteractionHand.values())
        {
            var other = hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
            player.setItemInHand(hand, new ItemStack(TinkerTools.javelin.get()));
            player.setItemInHand(other, new ItemStack(TinkerTools.cleaver.get()));
            check(helper, attack(player, target, hand).build(), 1f, "falling javelin " + hand);
            check(helper, attack(player, target, other).build(), 1.5f, "falling cleaver " + other);
            check(helper, attack(player, target, hand).projectile(new Arrow(helper.getLevel(), player)).build(), 1f, "throw");
        }
        helper.succeed();
    }

    // 在不依赖 TMM 的测试服上，模拟其对疾跑跳劈调用 Forge ALLOW 的路径。
    public static final class SprintCrit
    {
        private final Player player;
        private int calls;

        SprintCrit(Player player)
        {
            this.player = player;
        }

        @SubscribeEvent
        public void grant(CriticalHitEvent event)
        {
            if (event.getEntity() == player && !event.isVanillaCritical())
            {
                calls++;
                event.setResult(Event.Result.ALLOW);
                event.setDamageModifier(1.5f);
            }
        }
    }

    @GameTest(template = "empty")
    public static void javelinSprintJump(GameTestHelper helper)
    {
        var player = helper.makeMockPlayer();
        var target = EntityType.PIG.create(helper.getLevel());
        var hand = InteractionHand.MAIN_HAND;
        player.setItemInHand(hand, new ItemStack(TinkerTools.javelin.get()));
        player.setOnGround(true);
        check(helper, attack(player, target, hand).build(), 1f, "ground thrust");
        var crit = new SprintCrit(player);
        MinecraftForge.EVENT_BUS.register(crit);
        try
        {
            player.setSprinting(true);
            player.setOnGround(false);
            player.fallDistance = 1f;
            check(helper, attack(player, target, hand).build(), 1f, "sprint jump");
            helper.assertTrue(crit.calls == 1, "expected the sprint critical event to run");
            player.setOnGround(true);
            player.fallDistance = 0f;
            check(helper, attack(player, target, hand).build(), 1.5f, "unrelated ground bonus");
        }
        finally
        {
            MinecraftForge.EVENT_BUS.unregister(crit);
        }
        helper.succeed();
    }
}
