package com.diacletia.tinkerfighter.gametest;

import com.diacletia.tinkerfighter.TinkerFighter;
import com.diacletia.tinkerfighter.content.modifier.ConcealedEdgeModifier;
import com.diacletia.tinkerfighter.content.modifier.LeverageModifier;
import com.mojang.authlib.GameProfile;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.GameType;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.qiuyu.tinkersmastermind.combat.ActionDispatcher;
import net.qiuyu.tinkersmastermind.combat.AttackRecovery;
import net.qiuyu.tinkersmastermind.combat.QiEnergyModule;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import net.qiuyu.tinkersmastermind.combat.ChargeAttackModule;
import net.qiuyu.tinkersmastermind.combat.network.ChargePacket;
import slimeknights.tconstruct.library.materials.definition.MaterialId;
import slimeknights.tconstruct.library.materials.definition.MaterialVariant;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.registries.ForgeRegistries;
import slimeknights.tconstruct.library.tools.item.IModifiable;
import slimeknights.tconstruct.library.tools.nbt.MaterialNBT;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;
import slimeknights.tconstruct.tools.TinkerTools;

import java.util.UUID;

@GameTestHolder(TinkerFighter.MOD_ID)
@PrefixGameTestTemplate(false)
public final class TmmJadeTests
{
    private static FakePlayer armed(GameTestHelper helper, String skill)
    {
        var player = new FakePlayer(helper.getLevel(), new GameProfile(UUID.randomUUID(), "JadeTest"));
        player.setGameMode(GameType.SURVIVAL);
        var jade = MaterialVariant.of(new MaterialId("tconstruct:jadeite"), "");
        var iron = MaterialVariant.of(new MaterialId("tconstruct:iron"), "");
        var item = switch (skill) {
            case "sledge_whirl" -> TinkerTools.sledgeHammer.get();
            case "broad_axe_whirl" -> TinkerTools.broadAxe.get();
            default -> ForgeRegistries.ITEMS.getValue(new ResourceLocation("tinkers_katanas", "katana"));
        };
        var parts = MaterialNBT.of(jade, iron, iron, iron);
        var tool = ToolStack.createTool(item, ((IModifiable) item).getToolDefinition(), parts);
        // GameTest saves may load the Katanas pack after TMM's tool_traits pack.
        // Attach the same TMM module explicitly when the underlying tool definition lacks it.
        var id = new ModifierId("tinkersmastermind", skill);
        if (tool.getModifierLevel(id) == 0) tool.addModifier(id, 1);
        if (skill.equals("katana_qi")) QiEnergyModule.add(tool, 3);
        var stack = tool.createStack();
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        player.getAttributes().addTransientAttributeModifiers(stack.getAttributeModifiers(EquipmentSlot.MAINHAND));
        player.setOnGround(true);
        player.setYRot(0);
        player.setXRot(0);
        LeverageModifier.setAttackStrengthTicker(player, 100);
        return player;
    }

    private static void tick(FakePlayer player, int ticks)
    {
        for (int i = 0; i < ticks; i++)
        {
            player.tickCount++;
            ConcealedEdgeModifier.onPlayerTickEnd(player);
        }
    }

    @GameTest(template = "empty")
    public static void clock(GameTestHelper helper)
    {
        var p = armed(helper, "katana_iai");
        var clock = AttackRecovery.of(p);
        var right = AttackRecovery.Phase.RIGHT;
        tick(p, 15);
        clock.hold(p, right);
        tick(p, 14);
        helper.assertTrue(ConcealedEdgeModifier.holdTicks(p) == 29 && p.getAttackStrengthScale(0) == 0, "locked progress");
        tick(p, 1);
        helper.assertTrue(ConcealedEdgeModifier.isReady(p), "charge should finish pre-existing progress");
        clock.release(p, right, false);
        tick(p, 1);
        helper.assertTrue(ConcealedEdgeModifier.holdTicks(p) == 0, "cancelled charge leaked");
        LeverageModifier.setAttackStrengthTicker(p, 0);
        clock.hold(p, right);
        tick(p, (int)Math.ceil(p.getCurrentItemAttackStrengthDelay()) - 1);
        helper.assertTrue(ConcealedEdgeModifier.holdTicks(p) == 0, "started before cooldown");
        tick(p, 30);
        helper.assertTrue(ConcealedEdgeModifier.isReady(p), "fresh charge did not reach ready");
        p.setItemInHand(InteractionHand.MAIN_HAND, p.getMainHandItem().copy());
        tick(p, 1);
        helper.assertTrue(!ConcealedEdgeModifier.isReady(p), "same item swap inherited charge");
        helper.succeed();
    }

    private static float release(GameTestHelper helper, String skill, boolean dash, int pre)
    {
        var p = armed(helper, skill);
        var target = helper.spawn(EntityType.PIG, 1, 1, 1);
        var second = skill.endsWith("_whirl") ? helper.spawn(EntityType.PIG, 2, 1, 1) : null;
        if (second != null)
        {
            second.setNoAi(true);
            second.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200);
            second.setHealth(200);
        }
        target.setNoAi(true);
        target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200);
        target.setHealth(200);
        p.setPos(target.position().add(0, 0, -1.5));
        tick(p, pre);
        boolean wave = skill.equals("katana_qi");
        if (wave) p.setPos(target.position().add(0, 0, -5));
        boolean left = wave || skill.equals("sledge_whirl");
        p.setShiftKeyDown(left || dash);
        var charge = ChargeAttackModule.find(p.getMainHandItem(), left ? ChargeAttackModule.Input.LEFT : ChargeAttackModule.Input.RIGHT);
        helper.assertTrue(charge != null, "missing skill " + skill);
        if (left)
        {
            ActionDispatcher.handleCharge(p, new ChargePacket(ChargePacket.Action.START, -1, 0));
        }
        else
        {
            AttackRecovery.beginCharge(p, charge);
            ActionDispatcher.startRightCharge(p);
        }
        tick(p, 25);
        helper.assertTrue(p.getAttackStrengthScale(0) == 0 && ConcealedEdgeModifier.holdTicks(p) == pre + 25,
                "incorrect progress during " + skill + " " + ConcealedEdgeModifier.holdTicks(p));
        if (left)
        {
            ActionDispatcher.handleCharge(p, new ChargePacket(ChargePacket.Action.RELEASE, target.getId(), 25));
        }
        else
        {
            ActionDispatcher.releaseRightCharge(p, charge, 25);
        }
        if (dash || wave)
        {
            for (int i = 0; i < 12 && target.getHealth() == 200; i++)
            {
                p.tickCount++;
                ActionDispatcher.onPlayerTick(new TickEvent.PlayerTickEvent(TickEvent.Phase.END, p));
                ConcealedEdgeModifier.onPlayerTickEnd(p);
            }
        }
        float damage = 200 - target.getHealth();
        target.discard();
        if (second != null)
        {
            helper.assertTrue(Math.abs(200 - second.getHealth() - damage) < 0.001f,
                    skill + " secondary hit did not share damage " + damage + " vs " + (200 - second.getHealth()));
            second.discard();
        }
        tick(p, 1);
        helper.assertTrue(damage > 0 && ConcealedEdgeModifier.holdTicks(p) == 0, "miss or unconsumed " + skill + " " + damage);
        return damage;
    }

    @GameTest(template = "empty")
    public static void attacks(GameTestHelper helper)
    {
        for (String skill : new String[]{"katana_iai", "broad_axe_whirl", "sledge_whirl", "katana_qi"})
        {
            float plain = release(helper, skill, false, 4);
            float ready = release(helper, skill, false, 5);
            float precharged = release(helper, skill, false, 30);
            helper.assertTrue(ready > plain && Math.abs(ready - precharged) < 0.001f,
                    skill + " expected equal bonuses after 30 ticks and precharge, got " + plain + " / " + ready + " / " + precharged);
            TinkerFighter.LOGGER.info("Jade test {}: 29 ticks {}, 30 ticks {}, precharged {}", skill, plain, ready, precharged);
        }
        float plain = release(helper, "katana_iai", true, 4);
        float ready = release(helper, "katana_iai", true, 5);
        helper.assertTrue(ready > plain, "dash lost release snapshot " + plain + " / " + ready);
        helper.succeed();
    }
}
