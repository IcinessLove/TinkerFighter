package com.diacletia.tinkerfighter.library;

import com.diacletia.tinkerfighter.TinkerFighter;
import com.diacletia.tinkerfighter.content.modifier.InscriptionTraits;
import com.diacletia.tinkerfighter.registry.TFModifiers;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import slimeknights.tconstruct.library.materials.definition.MaterialId;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.tools.helper.ModifierUtil;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;
import slimeknights.tconstruct.library.tools.nbt.ModDataNBT;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;

import javax.annotation.Nullable;
import java.util.List;

/**
 * 铭文青铜的红光：余威、见闻、共鸣、拓荒的触发程度换算成 0 ~ {@link #STEPS} 档，档位越高符文（或部件本身）越亮。
 * 余威（充能）、见闻（已记录的生物种数）直接读工具上已有的数据；
 * 共鸣人数、拓荒所在区块的档位由服务端每秒写进玩家背包里这两种工具的持久数据（变了才写），
 * 跟着物品同步到自己和周围玩家的客户端。持久数据变化不会让匠魂工具重播换手动画。
 */
public final class InscriptionGlow
{
    private InscriptionGlow() {}

    public static final int STEPS = 10;
    /** 共鸣：全服持有人数 */
    public static final ResourceLocation CHORUS_HOLDERS = TinkerFighter.getResource("glow_chorus");
    /** 拓荒：所在区块的档位（0 ~ STEPS） */
    public static final ResourceLocation PIONEER_STEP = TinkerFighter.getResource("glow_pioneer");

    /** 这类铭文会发光的词条；生产铭文（连作）不发光 */
    @Nullable
    public static ModifierId trait(Inscription inscription)
    {
        return switch (inscription)
        {
            case WAR -> TFModifiers.LINGERING_MIGHT.getId();
            case CREATURE -> TFModifiers.BESTIARY.getId();
            case EMOTION -> TFModifiers.CHORUS.getId();
            case EXPLORATION -> TFModifiers.PIONEER.getId();
            case PRODUCTION -> null;
        };
    }

    /** 由材料找铭文类别；不是铭文青铜时返回 null */
    @Nullable
    public static Inscription of(MaterialId material)
    {
        for (Inscription inscription : Inscription.values())
        {
            if (inscription.material().equals(material))
            {
                return inscription;
            }
        }
        return null;
    }

    /** 触发程度 0 ~ 1 */
    public static float fraction(IToolStackView tool, Inscription inscription, long gameTime)
    {
        ModifierId trait = trait(inscription);
        int level = trait == null ? 0 : tool.getModifierLevel(trait);
        if (level <= 0)
        {
            return 0;
        }
        return switch (inscription)
        {
            case WAR -> InscriptionTraits.LingeringMight.charge(tool, gameTime) / InscriptionTraits.LingeringMight.MAX;
            case CREATURE -> Math.min(1, InscriptionTraits.Bestiary.count(tool) / (12f * level));
            case EMOTION -> Math.min(1, tool.getPersistentData().getInt(CHORUS_HOLDERS) / (8f * level));
            case EXPLORATION -> Mth.clamp(tool.getPersistentData().getInt(PIONEER_STEP), 0, STEPS) / (float) STEPS;
            case PRODUCTION -> 0;
        };
    }

    /** 档位：只要有一点就至少 1 档 */
    public static int step(IToolStackView tool, Inscription inscription, long gameTime)
    {
        return toStep(fraction(tool, inscription, gameTime));
    }

    public static int toStep(float fraction)
    {
        return fraction <= 0 ? 0 : Mth.clamp(Mth.ceil(fraction * STEPS - 1e-4f), 1, STEPS);
    }

    /** 服务端每秒：把共鸣人数、所在区块的拓荒档位写进玩家背包（含副手）里带这两个词条的工具 */
    public static void updateDisplay(Player player, int holders, int pioneerStep)
    {
        Inventory inventory = player.getInventory();
        for (List<ItemStack> list : List.of(inventory.items, inventory.offhand))
        {
            for (ItemStack stack : list)
            {
                if (stack.isEmpty())
                {
                    continue;
                }
                boolean chorus = ModifierUtil.getModifierLevel(stack, TFModifiers.CHORUS.getId()) > 0;
                boolean pioneer = ModifierUtil.getModifierLevel(stack, TFModifiers.PIONEER.getId()) > 0;
                if (!chorus && !pioneer)
                {
                    continue;
                }
                ModDataNBT data = ToolStack.from(stack).getPersistentData();
                if (chorus && data.getInt(CHORUS_HOLDERS) != holders)
                {
                    data.putInt(CHORUS_HOLDERS, holders);
                }
                if (pioneer && data.getInt(PIONEER_STEP) != pioneerStep)
                {
                    data.putInt(PIONEER_STEP, pioneerStep);
                }
            }
        }
    }
}
