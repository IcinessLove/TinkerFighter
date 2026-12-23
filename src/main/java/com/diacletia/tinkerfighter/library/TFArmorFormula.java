package com.diacletia.tinkerfighter.library;

import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.GameRules;
import net.minecraftforge.server.ServerLifecycleHooks;

/** 仅替换护甲这一层。保护、抗性提升、伤害吸收及绕甲判定仍由原流程处理。 */
public final class TFArmorFormula
{
    public static final String RULE_NAME = "tfLinearArmor";
    private static GameRules.Key<GameRules.BooleanValue> linearArmor;

    private TFArmorFormula() {}

    public static void register()
    {
        linearArmor = GameRules.register(RULE_NAME, GameRules.Category.PLAYER, GameRules.BooleanValue.create(true));
    }

    /** 原版和匠魂的静态算式都没有世界参数。只在服务端结算线程读取当前存档的规则。 */
    public static boolean enabled()
    {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        return server != null && server.isSameThread() && linearArmor != null && server.getGameRules().getBoolean(linearArmor);
    }

    public static float afterArmor(float damage, float armor, float toughness)
    {
        if (damage <= 0 || armor <= 0)
        {
            return Math.max(0, damage);
        }
        double divisor = 2 + toughness / 4.0;
        double effective = Math.max(armor * 0.2, armor - damage / divisor);
        return (float) (damage * 5.0 / (effective + 5));
    }

    /**
     * 设甲后伤害为 y，韧性除数为 k。正算取两条递增伤害曲线的较小值，
     * 反算就取各分支反函数的较大值。这样在等效护甲降到 20% 的拐点两边都成立。
     */
    public static float beforeArmor(float damage, float armor, float toughness)
    {
        if (damage <= 0 || armor <= 0)
        {
            return Math.max(0, damage);
        }
        double divisor = 2 + toughness / 4.0;
        double floorBranch = damage * (5 + armor * 0.2) / 5;
        double toughnessBranch = damage * (5.0 + armor) / (5 + damage / divisor);
        return (float) Math.min(Float.MAX_VALUE, Math.max(floorBranch, toughnessBranch));
    }
}
