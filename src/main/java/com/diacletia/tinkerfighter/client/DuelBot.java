package com.diacletia.tinkerfighter.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.AccessibilityOnboardingScreen;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.fml.loading.FMLPaths;
import slimeknights.tconstruct.library.tools.item.IModifiable;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * 开发用：-Dtinkerfighter.duelBot=&lt;服务器地址&gt;（./gradlew runClient -PduelClient=&lt;目录&gt; -PduelName=&lt;名字&gt; -PduelServer=&lt;地址&gt;）时，
 * 客户端自己连上本地专用服务器，看向最近的另一名玩家，手持匠魂工具、在 3 格内且蓄满就攻击（走正常的客户端攻击流程，发包给服务器），死了就重生。
 * 每秒记一次客户端这边看到的自己：生命、移速、状态效果，用来和服务端的记录对照同步。
 * 被服务器断开后把记录写进运行目录的 tinkerfighter_duel_client.txt 并退出游戏。配合服务端的 {@link com.diacletia.tinkerfighter.dev.DuelHarness}。
 */
public final class DuelBot
{
    private DuelBot() {}

    public static final String PROPERTY = "tinkerfighter.duelBot";
    private static final String LOG = "tinkerfighter_duel_client.txt";

    private static boolean joined;
    private static boolean finished;
    private static int waitTicks;
    private static int idleTicks;
    private static int playTicks;
    private static int attacks;
    private static final List<String> lines = new ArrayList<>();

    public static boolean enabled()
    {
        return System.getProperty(PROPERTY) != null;
    }

    public static void onClientTick(TickEvent.ClientTickEvent event)
    {
        if (event.phase != TickEvent.Phase.END || finished)
        {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null)
        {
            if (!joined && ++idleTicks > 5 * 60 * 20)
            {
                finish(mc, "5 分钟内没能进服，放弃");
                return;
            }
            if (mc.screen instanceof DisconnectedScreen)
            {
                if (joined)
                {
                    finish(mc, "被服务器断开");
                    return;
                }
                // 服务器还没开好：过一会儿重连
                if (++waitTicks >= 100)
                {
                    waitTicks = 0;
                    connect(mc);
                }
            }
            else if (mc.screen instanceof TitleScreen || mc.screen instanceof AccessibilityOnboardingScreen)
            {
                if (++waitTicks >= 40)
                {
                    waitTicks = 0;
                    connect(mc);
                }
            }
            return;
        }
        if (!joined)
        {
            joined = true;
            note("进服：" + player.getName().getString());
        }
        playTicks++;
        if (player.isDeadOrDying())
        {
            if (mc.screen instanceof DeathScreen)
            {
                player.respawn();
                mc.setScreen(null);
                note("死亡，重生");
            }
            return;
        }
        if (mc.screen != null)
        {
            mc.setScreen(null);
        }
        AbstractClientPlayer target = mc.level.players().stream()
                .filter(other -> other != player && other.isAlive())
                .min(Comparator.comparingDouble(other -> other.distanceToSqr(player)))
                .orElse(null);
        if (target != null)
        {
            double dx = target.getX() - player.getX();
            double dy = target.getEyeY() - player.getEyeY();
            double dz = target.getZ() - player.getZ();
            float yaw = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90;
            float pitch = (float) -(Mth.atan2(dy, Math.sqrt(dx * dx + dz * dz)) * Mth.RAD_TO_DEG);
            player.setYRot(yaw);
            player.setYHeadRot(yaw);
            player.setXRot(pitch);
            boolean armed = player.getMainHandItem().getItem() instanceof IModifiable;
            if (armed && player.distanceTo(target) <= 3.0 && player.getAttackStrengthScale(0.5f) >= 1 && mc.gameMode != null)
            {
                mc.gameMode.attack(player, target);
                player.swing(InteractionHand.MAIN_HAND);
                attacks++;
            }
        }
        if (playTicks % 20 == 0)
        {
            note("状态 " + player.getName().getString() + "（客户端）生命 " + String.format(Locale.ROOT, "%.2f", player.getHealth())
                    + "，移速 " + String.format(Locale.ROOT, "%.4f", player.getAttributeValue(Attributes.MOVEMENT_SPEED))
                    + "，效果 " + effects(player.getActiveEffects()) + "，已攻击 " + attacks + " 次");
        }
    }

    private static void connect(Minecraft mc)
    {
        String address = System.getProperty(PROPERTY);
        note("连接 " + address);
        ConnectScreen.startConnecting(new TitleScreen(), mc, ServerAddress.parseString(address), new ServerData("duel", address, false), false);
    }

    private static String effects(java.util.Collection<MobEffectInstance> effects)
    {
        if (effects.isEmpty())
        {
            return "无";
        }
        return effects.stream()
                .sorted(Comparator.comparing(e -> String.valueOf(BuiltInRegistries.MOB_EFFECT.getKey(e.getEffect()))))
                .map(e -> BuiltInRegistries.MOB_EFFECT.getKey(e.getEffect()) + " " + (e.getAmplifier() + 1) + "级/"
                        + (e.isInfiniteDuration() ? "∞" : String.format(Locale.ROOT, "%.2f", e.getDuration() / 20f) + "s"))
                .collect(Collectors.joining("、"));
    }

    private static void note(String text)
    {
        lines.add(String.format(Locale.ROOT, "[%tT.%<tL] %s", System.currentTimeMillis(), text));
    }

    private static void finish(Minecraft mc, String reason)
    {
        finished = true;
        note(reason + "，共攻击 " + attacks + " 次");
        try
        {
            Files.write(FMLPaths.GAMEDIR.get().resolve(LOG), lines, StandardCharsets.UTF_8);
        }
        catch (IOException e)
        {
            com.diacletia.tinkerfighter.TinkerFighter.LOGGER.error("Failed to write duel client log", e);
        }
        mc.stop();
    }
}
