package com.diacletia.tinkerfighter.gametest;

import com.diacletia.tinkerfighter.TinkerFighter;
import com.diacletia.tinkerfighter.library.AbilityCooldown;
import com.diacletia.tinkerfighter.library.TFCooldowns;
import com.mojang.authlib.GameProfile;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import slimeknights.tconstruct.library.materials.definition.MaterialVariant;
import slimeknights.tconstruct.library.materials.definition.MaterialVariantId;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.tools.nbt.MaterialNBT;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;
import slimeknights.tconstruct.tools.TinkerTools;
import slimeknights.tconstruct.tools.data.ModifierIds;
import slimeknights.tconstruct.tools.data.material.MaterialIds;

import java.util.List;
import java.util.UUID;

@GameTestHolder(TinkerFighter.MOD_ID)
@PrefixGameTestTemplate(false)
public final class SlingCooldownTests
{
    // 模拟格挡等其他技能占用右键后，匠魂仍将松手广播给弹弓模块。刻意不调用弹弓的起手钩子。
    @GameTest(template = "empty")
    public static void releaseOtherSkill(GameTestHelper helper)
    {
        var iron = MaterialVariant.of((MaterialVariantId) MaterialIds.iron);
        var item = TinkerTools.pickaxe.get();
        helper.setBlock(1, 1, 1, Blocks.STONE);
        for (var ability : List.of(AbilityCooldown.FLINGING, AbilityCooldown.SPRINGING, AbilityCooldown.WARPING, AbilityCooldown.BONKING))
        {
            var player = new FakePlayer(helper.getLevel(), new GameProfile(UUID.randomUUID(), "SlingTest"));
            player.setGameMode(GameType.SURVIVAL);
            player.setPos(helper.absoluteVec(new Vec3(1.5, 2, 1.5)));
            player.setOnGround(true);
            player.setYRot(0);
            player.setXRot(ability == AbilityCooldown.FLINGING ? 85 : 0);
            var tool = ToolStack.createTool(item, item.getToolDefinition(), MaterialNBT.of(iron, iron, iron));
            tool.addModifier(ModifierIds.blocking, 1);
            tool.addModifier(ability.id(), 1);
            player.setItemInHand(InteractionHand.MAIN_HAND, tool.createStack());
            var held = ToolStack.from(player.getMainHandItem());
            var sling = held.getModifiers().getEntry(ability.id());
            var guard = held.getModifiers().getEntry(ModifierIds.blocking);
            Runnable release = () -> sling.getHook(ModifierHooks.TOOL_USING)
                    .beforeReleaseUsing(held, sling, player, 72000, 71940, guard);
            var target = helper.spawn(EntityType.COW, 1, 2, 3);
            target.setNoAi(true);
            float hp = target.getHealth();
            ability.start(player, 73);
            release.run();
            release.run();
            helper.assertTrue(player.getDeltaMovement().lengthSqr() == 0 && target.getDeltaMovement().lengthSqr() == 0
                            && target.getHealth() == hp && held.getDamage() == 0 && TFCooldowns.remaining(player, ability.effect()) == 73,
                    ability + " leaked movement, damage, durability cost or cooldown refresh");
            player.removeEffect(ability.effect());
            release.run();
            helper.assertTrue(TFCooldowns.remaining(player, ability.effect()) == ability.ticks(held) && held.getDamage() > 0,
                    ability + " did not launch after cooldown");
            if (ability == AbilityCooldown.BONKING)
                helper.assertTrue(target.getHealth() < hp || target.getDeltaMovement().lengthSqr() > 0, "bonk missed");
            if (ability == AbilityCooldown.SPRINGING || ability == AbilityCooldown.FLINGING)
                helper.assertTrue(player.getDeltaMovement().lengthSqr() > 0, ability + " failed to push");
            target.discard();
        }
        helper.succeed();
    }
}
