package com.diacletia.tinkerfighter.content.modifier;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import slimeknights.mantle.data.loadable.record.RecordLoadable;
import slimeknights.tconstruct.library.json.LevelingValue;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.modules.ModifierModule;
import slimeknights.tconstruct.library.modifiers.modules.armor.ArmorWalkRadiusModule;
import slimeknights.tconstruct.library.tools.helper.ToolDamageUtil;
import slimeknights.tconstruct.library.tools.item.IModifiable;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;

/**
 * 限时的火焰尾流（模块类型 tinkerfighter:timed_fire_walker，替换覆盖的 tconstruct:flamewake 词条 JSON 里的匠魂模块，参数相同）。
 * 和匠魂一样在脚边放原版火（灵魂沙土上是灵魂火），另外记下每一格火，3~5 秒后由 {@link FlamewakeFires} 移除，
 * 不看 doFireTick、下雨、地面（地狱岩、岩浆块上本来永远不灭）。原版规则让它更早熄灭时照常熄灭；它蔓延出去的火不算，按原版规则。
 */
public record TimedFireWalkerModule(LevelingValue radius) implements ModifierModule, ArmorWalkRadiusModule<Void>
{
    /** 火的存在时间：60~100 刻（3~5 秒），每格随机 */
    public static final int MIN_TICKS = 60;
    public static final int MAX_TICKS = 100;

    public static final RecordLoadable<TimedFireWalkerModule> LOADER = RecordLoadable.create(
            LevelingValue.LOADABLE.requiredField("radius", TimedFireWalkerModule::radius), TimedFireWalkerModule::new);

    @Override
    public RecordLoadable<TimedFireWalkerModule> getLoader()
    {
        return LOADER;
    }

    @Override
    public float getRadius(IToolStackView tool, ModifierEntry modifier)
    {
        return radius.compute(modifier.getEffectiveLevel() + tool.getVolatileData().getInt(IModifiable.EXPANDED));
    }

    @Override
    public boolean walkOn(IToolStackView tool, ModifierEntry entry, LivingEntity living, Level world, BlockPos target, BlockPos.MutableBlockPos mutable, Void context)
    {
        if (BaseFireBlock.canBePlacedAt(world, target, living.getDirection()))
        {
            world.playSound((Player) null, target, SoundEvents.FLINTANDSTEEL_USE, SoundSource.BLOCKS, 1.0F, world.random.nextFloat() * 0.4F + 0.8F);
            if (world.setBlock(target, BaseFireBlock.getState(world, target), 11) && world instanceof ServerLevel server)
            {
                FlamewakeFires.get(server).add(target, server.getGameTime() + MIN_TICKS + server.random.nextInt(MAX_TICKS - MIN_TICKS + 1));
            }
            ToolDamageUtil.damageAnimated(tool, 1, living, EquipmentSlot.FEET, entry.getId());
        }
        return tool.isBroken();
    }
}
