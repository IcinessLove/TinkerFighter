package com.diacletia.tinkerfighter.library;

/** 玩家主副手共用同一种伤害类型，将实际出手信息保存在本次近战的伤害源上。 */
public interface OffhandMelee
{
    void tinkerfighter$setMeleeContext(boolean offhand, float cooldown);

    boolean tinkerfighter$isOffhandMelee();

    /** 匠魂出手时的攻击冷却比例。原版或未记录的伤害源返回 -1。 */
    float tinkerfighter$meleeCooldown();
}
