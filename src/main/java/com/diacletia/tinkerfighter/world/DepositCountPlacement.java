package com.diacletia.tinkerfighter.world;

import com.diacletia.tinkerfighter.TFConfig;
import com.diacletia.tinkerfighter.registry.TFWorldgen;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.placement.PlacementModifierType;
import net.minecraft.world.level.levelgen.placement.RepeatingPlacement;

/**
 * 按配置文件里的矿床频率决定每个区块尝试几次（小数部分按概率多一次），矿床关闭时为 0。
 * region = taiga 时用含镍红土矿的次产区频率。
 */
public class DepositCountPlacement extends RepeatingPlacement
{
    public static final Codec<DepositCountPlacement> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.STRING.fieldOf("deposit").forGetter(placement -> placement.deposit),
            Codec.STRING.optionalFieldOf("region", "main").forGetter(placement -> placement.region)
    ).apply(instance, DepositCountPlacement::new));

    private final String deposit;
    private final String region;

    public DepositCountPlacement(String deposit, String region)
    {
        this.deposit = deposit;
        this.region = region;
    }

    /** 每个区块平均尝试次数 */
    public static double frequency(String depositName, String region)
    {
        TFConfig.Deposit deposit = TFConfig.deposit(depositName);
        if (deposit == null || !deposit.enabled.get())
        {
            return 0;
        }
        return "taiga".equals(region) ? TFConfig.NICKEL_TAIGA_FREQUENCY.get() : deposit.frequency.get();
    }

    @Override
    protected int count(RandomSource random, BlockPos pos)
    {
        double frequency = frequency(deposit, region);
        int count = (int) frequency;
        if (random.nextDouble() < frequency - count)
        {
            count++;
        }
        return count;
    }

    @Override
    public PlacementModifierType<?> type()
    {
        return TFWorldgen.DEPOSIT_COUNT.get();
    }
}
