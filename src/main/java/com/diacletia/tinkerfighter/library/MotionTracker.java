package com.diacletia.tinkerfighter.library;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 服务端的实体速度（格/刻）。
 * 玩家的移动由客户端上报，服务端的 deltaMovement 不可靠，所以在每个玩家 tick 末尾按位置差记录；
 * 其他实体在服务端正常模拟，直接用本刻的位置差。
 */
public final class MotionTracker
{
    private static final Map<UUID, Vec3> LAST_POSITION = new HashMap<>();
    private static final Map<UUID, Vec3> VELOCITY = new HashMap<>();

    private MotionTracker() {}

    /** 每个服务端玩家 tick 末尾调用 */
    public static void update(Player player)
    {
        Vec3 position = player.position();
        Vec3 last = LAST_POSITION.put(player.getUUID(), position);
        VELOCITY.put(player.getUUID(), last == null ? Vec3.ZERO : position.subtract(last));
    }

    public static void forget(Player player)
    {
        LAST_POSITION.remove(player.getUUID());
        VELOCITY.remove(player.getUUID());
    }

    public static Vec3 velocity(Entity entity)
    {
        if (entity instanceof Player)
        {
            return VELOCITY.getOrDefault(entity.getUUID(), Vec3.ZERO);
        }
        return new Vec3(entity.getX() - entity.xo, entity.getY() - entity.yo, entity.getZ() - entity.zo);
    }
}
