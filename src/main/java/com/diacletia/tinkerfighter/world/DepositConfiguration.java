package com.diacletia.tinkerfighter.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.levelgen.feature.configurations.FeatureConfiguration;
import net.minecraft.world.level.levelgen.feature.configurations.OreConfiguration;
import net.minecraft.world.level.levelgen.structure.templatesystem.RuleTest;

import java.util.List;
import java.util.Optional;

/**
 * 矿层特征的配置（worldgen/configured_feature 里的 config）。
 *
 * @param deposit      对应的矿床（lead_zinc / tin / nickel），矿层大小和开关从配置文件读
 * @param mode         矿层怎么跟地形走，见 {@link Mode}
 * @param minDepth     surface / floor / below_cover 模式：矿层顶面在参照面以下的最小深度
 * @param maxDepth     同上，最大深度（每个矿层随机取一次）
 * @param maxThickness 矿层厚度上限（每个矿层随机 1 ~ 该值）
 * @param coverage     矿层内被替换的比例（其余地方断开，形成断续的薄矿层）
 * @param targets      可以被替换的方块 → 替换成的矿石
 * @param cover        below_cover 模式：覆盖层（例如红砂），矿层生成在覆盖层与下伏地层的交界处
 */
public record DepositConfiguration(String deposit, Mode mode, int minDepth, int maxDepth, int maxThickness, float coverage,
                                   List<OreConfiguration.TargetBlockState> targets, Optional<RuleTest> cover) implements FeatureConfiguration
{
    public static final Codec<DepositConfiguration> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.STRING.fieldOf("deposit").forGetter(DepositConfiguration::deposit),
            Mode.CODEC.fieldOf("mode").forGetter(DepositConfiguration::mode),
            Codec.intRange(0, 16).optionalFieldOf("min_depth", 0).forGetter(DepositConfiguration::minDepth),
            Codec.intRange(0, 16).optionalFieldOf("max_depth", 0).forGetter(DepositConfiguration::maxDepth),
            Codec.intRange(1, 4).optionalFieldOf("max_thickness", 1).forGetter(DepositConfiguration::maxThickness),
            Codec.floatRange(0, 1).optionalFieldOf("coverage", 0.75f).forGetter(DepositConfiguration::coverage),
            Codec.list(OreConfiguration.TargetBlockState.CODEC).fieldOf("targets").forGetter(DepositConfiguration::targets),
            RuleTest.CODEC.optionalFieldOf("cover").forGetter(DepositConfiguration::cover)
    ).apply(instance, DepositConfiguration::new));

    public enum Mode implements StringRepresentable
    {
        /** 水平矿层，高度取放置点（沿同一层位横向延伸，地形起伏处在坡面露头） */
        LAYER("layer"),
        /** 贴着地表（WORLD_SURFACE_WG 高度图）往下 min_depth ~ max_depth 格 */
        SURFACE("surface"),
        /** 贴着水底（OCEAN_FLOOR_WG 高度图）往下 min_depth ~ max_depth 格 */
        FLOOR("floor"),
        /** 从地表往下穿过覆盖层，在覆盖层下面第一格（再往下 min_depth ~ max_depth 格）生成 */
        BELOW_COVER("below_cover");

        public static final Codec<Mode> CODEC = StringRepresentable.fromEnum(Mode::values);

        private final String name;

        Mode(String name)
        {
            this.name = name;
        }

        @Override
        public String getSerializedName()
        {
            return name;
        }
    }
}
