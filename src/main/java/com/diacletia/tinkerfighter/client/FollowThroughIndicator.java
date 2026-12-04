package com.diacletia.tinkerfighter.client;

import com.diacletia.tinkerfighter.content.modifier.FollowThroughModifier;
import net.minecraft.client.AttackIndicatorStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraftforge.client.gui.overlay.ForgeGui;

import javax.annotation.Nullable;

/**
 * 顺势一击的蓄力条红线：画在原版攻击指示器上，蓄力越过红线后打出的切换后首击按满蓄力算。
 * 首击打出后、冷却中都不画。位置和原版 Gui.renderCrosshair / renderHotbar 里的攻击指示器一致。
 */
public final class FollowThroughIndicator
{
    private static final int COLOR = 0xFFE5322D;

    private FollowThroughIndicator() {}

    /** 准星下方的横条：16 × 4，从左往右填 (int)(蓄力 × 17) 列 */
    public static void renderCrosshair(ForgeGui gui, GuiGraphics graphics, float partialTick, int width, int height)
    {
        Minecraft minecraft = gui.getMinecraft();
        Options options = minecraft.options;
        if (options.hideGui || !options.getCameraType().isFirstPerson() || options.attackIndicator().get() != AttackIndicatorStatus.CROSSHAIR)
        {
            return;
        }
        LocalPlayer player = minecraft.player;
        // 调试界面打开时原版改画坐标轴，不画攻击指示器
        if (player == null || options.renderDebug && !player.isReducedDebugInfo() && !options.reducedDebugInfo().get())
        {
            return;
        }
        float threshold = threshold(player);
        if (threshold >= 0)
        {
            int left = width / 2 - 8;
            int top = height / 2 - 7 + 16;
            // 蓄力正好到门槛时填满的是 [0, floor(门槛 × 17)) 列，红线画在紧接着的那一列
            int x = left + Mth.clamp(Mth.floor(threshold * 17), 0, 15);
            graphics.fill(x, top - 1, x + 1, top + 5, COLOR);
        }
    }

    /** 快捷栏旁的竖条：18 × 18，从下往上填 (int)(蓄力 × 19) 行；在副手一侧 */
    public static void renderHotbar(ForgeGui gui, GuiGraphics graphics, float partialTick, int width, int height)
    {
        Minecraft minecraft = gui.getMinecraft();
        if (minecraft.options.hideGui || minecraft.options.attackIndicator().get() != AttackIndicatorStatus.HOTBAR)
        {
            return;
        }
        LocalPlayer player = minecraft.player;
        float threshold = threshold(player);
        if (threshold >= 0)
        {
            int center = width / 2;
            int left = player.getMainArm().getOpposite() == HumanoidArm.RIGHT ? center - 91 - 22 : center + 91 + 6;
            int top = height - 20;
            int y = top + 17 - Mth.clamp(Mth.floor(threshold * 19), 0, 17);
            graphics.fill(left, y, left + 18, y + 1, COLOR);
        }
    }

    /** 红线位置（0~1），不画时返回 -1。原版只在没蓄满时画蓄力条 */
    private static float threshold(@Nullable LocalPlayer player)
    {
        if (player == null || player.getAttackStrengthScale(0) >= 1)
        {
            return -1;
        }
        return FollowThroughModifier.indicatorThreshold(player);
    }
}
