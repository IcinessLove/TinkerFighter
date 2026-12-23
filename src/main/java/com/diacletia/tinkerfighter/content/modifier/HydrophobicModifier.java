package com.diacletia.tinkerfighter.content.modifier;

import com.diacletia.tinkerfighter.library.TFUtil;
import com.diacletia.tinkerfighter.registry.TFModifiers;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.UUID;

public class HydrophobicModifier extends TFModifier
{
    private static final UUID SPEED = UUID.fromString("fdabb12b-23e6-45d6-a12a-bb60b8547d4b");

    public static boolean canWalk(Entity entity)
    {
        return entity instanceof LivingEntity living && !living.isShiftKeyDown()
                && TFUtil.totalArmorLevel(living, TFModifiers.HYDROPHOBIC.getId()) > 0;
    }

    private static boolean surface(BlockState state)
    {
        return state.is(Blocks.WATER) || state.is(Blocks.ICE) || state.is(Blocks.PACKED_ICE)
                || state.is(Blocks.BLUE_ICE) || state.is(Blocks.SNOW) || state.is(Blocks.POWDER_SNOW)
                || state.is(Blocks.SNOW_BLOCK);
    }

    public static void updateSpeed(LivingEntity living)
    {
        if (!living.getAttributes().hasAttribute(Attributes.MOVEMENT_SPEED)) return;
        // 水面、薄雪的碰撞顶面位于方块内部。整块冰雪则在脚下一个方块。
        BlockPos pos = BlockPos.containing(living.getX(), living.getY() - 0.001, living.getZ());
        boolean active = living.onGround() && (surface(living.level().getBlockState(pos))
                || living.level().getBlockState(living.blockPosition()).is(Blocks.SNOW));
        int level = active ? TFUtil.totalArmorLevel(living, TFModifiers.HYDROPHOBIC.getId()) : 0;
        TFUtil.setTransientModifier(living, Attributes.MOVEMENT_SPEED, SPEED, "tinkerfighter.hydrophobic",
                0.15 * level, AttributeModifier.Operation.MULTIPLY_TOTAL);
    }
}
