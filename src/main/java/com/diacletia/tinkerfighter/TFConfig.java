package com.diacletia.tinkerfighter;

import net.minecraftforge.common.ForgeConfigSpec;

import javax.annotation.Nullable;

/**
 * 通用配置（config/tinkerfighter-common.toml）。矿床生成在世界生成时读取，改动后对新生成的区块生效。
 */
public final class TFConfig
{
    public static final ForgeConfigSpec SPEC;

    public static final Deposit LEAD_ZINC;
    public static final Deposit TIN;
    public static final Deposit NICKEL;
    /** 含镍红土矿在老龄针叶林（次产区）的出现频率 */
    public static final ForgeConfigSpec.DoubleValue NICKEL_TAIGA_FREQUENCY;

    static
    {
        ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();
        builder.comment("矿床生成：frequency = 每个区块平均尝试生成的矿层数（可以小于 1），vein_radius = 矿层的水平半径（格）")
                .push("deposits");
        LEAD_ZINC = new Deposit(builder, "lead_zinc", "铅锌砂岩矿（沙漠浅层砂岩、恶地红砂之下）", 6, 0.10);
        TIN = new Deposit(builder, "tin", "含锡重砂（河床砂砾）", 4, 1.65);
        NICKEL = new Deposit(builder, "nickel", "含镍红土矿（frequency 为主产区稀树草原的频率）", 6, 0.33);
        builder.push("nickel");
        NICKEL_TAIGA_FREQUENCY = builder.comment("含镍红土矿在老龄松木 / 云杉针叶林（次产区）的出现频率")
                .defineInRange("taiga_frequency", 0.09, 0.0, 16.0);
        builder.pop(2);
        SPEC = builder.build();
    }

    private TFConfig() {}

    /** 按矿床名（lead_zinc / tin / nickel）取配置 */
    @Nullable
    public static Deposit deposit(String name)
    {
        return switch (name)
        {
            case "lead_zinc" -> LEAD_ZINC;
            case "tin" -> TIN;
            case "nickel" -> NICKEL;
            default -> null;
        };
    }

    /** 一种矿床的开关、矿层大小和出现频率 */
    public static final class Deposit
    {
        public final ForgeConfigSpec.BooleanValue enabled;
        public final ForgeConfigSpec.IntValue veinRadius;
        public final ForgeConfigSpec.DoubleValue frequency;

        private Deposit(ForgeConfigSpec.Builder builder, String name, String comment, int radius, double frequency)
        {
            builder.comment(comment).push(name);
            this.enabled = builder.comment("是否生成").define("enabled", true);
            this.veinRadius = builder.comment("矿层的水平半径（格）").defineInRange("vein_radius", radius, 1, 12);
            this.frequency = builder.comment("每个区块平均尝试生成的矿层数").defineInRange("frequency", frequency, 0.0, 16.0);
            builder.pop();
        }
    }
}
