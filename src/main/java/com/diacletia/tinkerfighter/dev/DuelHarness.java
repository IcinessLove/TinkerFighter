package com.diacletia.tinkerfighter.dev;

import com.diacletia.tinkerfighter.TinkerFighter;
import com.diacletia.tinkerfighter.content.modifier.DispelModifier;
import com.diacletia.tinkerfighter.library.TFMaterialIds;
import com.diacletia.tinkerfighter.registry.TFModifiers;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetCarriedItemPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.dedicated.DedicatedServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.living.MobEffectEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLPaths;
import slimeknights.tconstruct.library.materials.definition.MaterialId;
import slimeknights.tconstruct.library.materials.definition.MaterialVariant;
import slimeknights.tconstruct.library.materials.definition.MaterialVariantId;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.tools.item.IModifiable;
import slimeknights.tconstruct.library.tools.nbt.MaterialNBT;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;
import slimeknights.tconstruct.tools.TinkerTools;
import slimeknights.tconstruct.tools.data.material.MaterialIds;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * 开发用：本地专用服务器上两名真实玩家对打，检查净琉璃【驱散】、复现、狮心等在联机下的触发顺序和结果。
 * <p>
 * 专用服务器的运行目录里有 tinkerfighter_duel.txt（内容为对打秒数）时启用：等两名玩家进服，
 * 给双方穿四件板甲：黑色科林斯青铜镀层（复现：被打获得「重复」）+ 净琉璃锁链基底（驱散：被打削自己的减益，全身 4 级）；
 * 发净琉璃剑（先进服的三个部件都是净琉璃，驱散 III，并带狮心；后进服的剑刃和手柄是净琉璃，驱散 II）。
 * 每 5 秒给双方力量 I、抗性提升 I、生命恢复 I、速度 I，以及缓慢 I、虚弱 I（减益，盔甲该削）和匠魂的传送冷却（冷却，不该削）。
 * 玩家由客户端的 {@link com.diacletia.tinkerfighter.client.DuelBot} 操控：看向对方、蓄满就砍。
 * <p>
 * 按发生顺序记录每次攻击、受伤（护甲前 / 复现等处理后 / 实际扣血）、状态效果的获得与移除，以及每次驱散的前后，
 * 并逐次核对驱散：武器削目标 min(等级, 增益级数和) 级增益，盔甲削自己 min(全身等级, 减益级数和) 级减益（冷却不算），
 * 剩下的效果和按规则独立推算的一致。生命低于 12 时回满，饱食度保持满。
 * 结束后把记录写进 tinkerfighter_duel_results.txt，删掉触发文件，踢出玩家并关服。
 */
@Mod.EventBusSubscriber(modid = TinkerFighter.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class DuelHarness
{
    private DuelHarness() {}

    private static final String TRIGGER = "tinkerfighter_duel.txt";
    private static final String RESULTS = "tinkerfighter_duel_results.txt";
    /** 两人都进服后等多少刻再开始（让客户端加载完） */
    private static final int SETUP_DELAY = 60;
    private static final float HEAL_BELOW = 12;

    private static boolean active;
    private static MinecraftServer server;
    private static int combatTicks = 60 * 20;
    private static final List<UUID> players = new ArrayList<>();
    /** -1：还没凑齐两人；之后每刻 +1，到 SETUP_DELAY 时布置，之后是对打 */
    private static int tick = -1;
    private static int finishTick = -1;
    /** 等玩家进服的刻数，超过 5 分钟就放弃 */
    private static int waiting;
    private static int sequence;
    private static long lastLoggedTick = -1;
    private static final List<String> lines = new ArrayList<>();

    private static int weaponDispels, armorDispels, mismatches, removedBuffLevels, removedDebuffLevels, heals, teleports, hurts;
    private static final Map<String, Integer> armorLevels = new HashMap<>();
    private static final Map<String, Integer> meleeHits = new HashMap<>();

    private static final Map<String, String> NAMES = Map.ofEntries(
            Map.entry("minecraft:strength", "力量"), Map.entry("minecraft:resistance", "抗性提升"),
            Map.entry("minecraft:regeneration", "生命恢复"), Map.entry("minecraft:speed", "速度"),
            Map.entry("minecraft:slowness", "缓慢"), Map.entry("tconstruct:momentum_armor", "重复"),
            Map.entry("tinkerfighter:lionheart", "狮心"), Map.entry("minecraft:weakness", "虚弱"),
            Map.entry("tconstruct:teleport_cooldown", "传送冷却"));

    private static boolean combat()
    {
        return active && tick >= SETUP_DELAY && finishTick < 0;
    }

    // ---------------------------------------------------------------- 生命周期

    @SubscribeEvent
    public static void onStarted(ServerStartedEvent event)
    {
        Path trigger = FMLPaths.GAMEDIR.get().resolve(TRIGGER);
        if (!(event.getServer() instanceof DedicatedServer) || !Files.exists(trigger))
        {
            return;
        }
        active = true;
        server = event.getServer();
        try
        {
            String text = Files.readString(trigger, StandardCharsets.UTF_8).trim();
            if (!text.isEmpty())
            {
                combatTicks = Integer.parseInt(text) * 20;
            }
        }
        catch (IOException | NumberFormatException ignored) {}
        GameRules rules = server.getGameRules();
        rules.getRule(GameRules.RULE_DAYLIGHT).set(false, server);
        rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, server);
        rules.getRule(GameRules.RULE_WEATHER_CYCLE).set(false, server);
        rules.getRule(GameRules.RULE_KEEPINVENTORY).set(true, server);
        rules.getRule(GameRules.RULE_NATURAL_REGENERATION).set(false, server);
        server.overworld().setDayTime(6000);
        DispelModifier.tracer = DuelHarness::onDispel;
        note("服务器就绪，等两名玩家进服；对打 " + combatTicks / 20 + " 秒");
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event)
    {
        if (!active || !(event.getEntity() instanceof ServerPlayer player))
        {
            return;
        }
        note(name(player) + " 进服");
        if (!players.contains(player.getUUID()) && players.size() < 2)
        {
            players.add(player.getUUID());
            if (players.size() == 2)
            {
                tick = 0;
            }
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event)
    {
        if (active && finishTick < 0 && players.contains(event.getEntity().getUUID()))
        {
            note(name(event.getEntity()) + " 掉线");
            if (tick >= 0)
            {
                finish("有玩家掉线，提前结束");
            }
        }
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ServerTickEvent event)
    {
        if (!active || event.phase != TickEvent.Phase.END)
        {
            return;
        }
        if (finishTick >= 0)
        {
            if (++finishTick == 40)
            {
                server.halt(false);
            }
            return;
        }
        if (tick < 0)
        {
            if (++waiting > 5 * 60 * 20)
            {
                finish("5 分钟内没凑齐两名玩家，放弃");
            }
            return;
        }
        tick++;
        ServerPlayer a = server.getPlayerList().getPlayer(players.get(0));
        ServerPlayer b = server.getPlayerList().getPlayer(players.get(1));
        if (a == null || b == null)
        {
            return;
        }
        if (tick == SETUP_DELAY)
        {
            setup(a, b);
            return;
        }
        if (tick < SETUP_DELAY)
        {
            return;
        }
        int t = tick - SETUP_DELAY;
        double distance = a.distanceTo(b);
        if (distance > 3.2 || distance < 1.2)
        {
            place(a, b);
            teleports++;
        }
        if (t % 100 == 0)
        {
            buffs(a);
            buffs(b);
        }
        for (ServerPlayer player : List.of(a, b))
        {
            player.getFoodData().setFoodLevel(20);
            if (player.isAlive() && player.getHealth() < HEAL_BELOW)
            {
                heals++;
                note(name(player) + " 生命 " + fmt(player.getHealth()) + "，回满");
                player.setHealth(player.getMaxHealth());
            }
        }
        if (t % 20 == 0)
        {
            for (ServerPlayer player : List.of(a, b))
            {
                note("状态 " + name(player) + "（服务端）生命 " + fmt(player.getHealth()) + "，移速 " + String.format(Locale.ROOT, "%.4f", player.getAttributeValue(Attributes.MOVEMENT_SPEED))
                        + "，效果 " + effects(player.getActiveEffects()));
            }
        }
        if (t >= combatTicks)
        {
            finish("对打结束");
        }
    }

    // ---------------------------------------------------------------- 布置

    private static MaterialVariant material(MaterialId id)
    {
        return MaterialVariant.of((MaterialVariantId) id);
    }

    /** parts：剑上有几个部件用净琉璃（剑刃 → 手柄 → 护手的顺序），驱散等级等于这个数 */
    private static ItemStack jingliuliSword(int parts, boolean lionheart)
    {
        Item item = TinkerTools.sword.get();
        MaterialVariant[] materials = new MaterialVariant[3];
        for (int i = 0; i < 3; i++)
        {
            materials[i] = material(i < parts ? TFMaterialIds.JINGLIULI : MaterialIds.wood);
        }
        ToolStack tool = ToolStack.createTool(item, ((IModifiable) item).getToolDefinition(), MaterialNBT.of(materials));
        if (lionheart)
        {
            tool.addModifier(TFModifiers.LIONHEART.getId(), 1);
        }
        return tool.createStack();
    }

    private static ItemStack armor(ArmorItem.Type type)
    {
        Item item = TinkerTools.plateArmor.get(type);
        return ToolStack.createTool(item, ((IModifiable) item).getToolDefinition(),
                MaterialNBT.of(material(MaterialIds.hepatizon), material(TFMaterialIds.JINGLIULI))).createStack();
    }

    private static void setup(ServerPlayer a, ServerPlayer b)
    {
        for (ServerPlayer player : List.of(a, b))
        {
            player.setGameMode(GameType.SURVIVAL);
            player.getInventory().clearContent();
            player.removeAllEffects();
            for (ArmorItem.Type type : ArmorItem.Type.values())
            {
                player.setItemSlot(type.getSlot(), armor(type));
            }
            player.getInventory().setItem(0, jingliuliSword(player == a ? 3 : 2, player == a));
            player.getInventory().selected = 0;
            player.connection.send(new ClientboundSetCarriedItemPacket(0));
            player.setHealth(player.getMaxHealth());
        }
        place(a, b);
        buffs(a);
        buffs(b);
        ToolStack armor = ToolStack.from(a.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST));
        note("布置完成：" + name(a) + " 剑驱散 " + ToolStack.from(a.getMainHandItem()).getModifierLevel(TFModifiers.DISPEL.getId())
                + " + 狮心；" + name(b) + " 剑驱散 " + ToolStack.from(b.getMainHandItem()).getModifierLevel(TFModifiers.DISPEL.getId())
                + "；双方四件板甲（黑色科林斯青铜镀层 + 净琉璃锁链基底），每件复现 " + armor.getModifierLevel(new ModifierId("tconstruct", "recurrent_protection"))
                + " 级、驱散 " + armor.getModifierLevel(TFModifiers.DISPEL.getId()) + " 级");
        note("开始对打");
    }

    private static void place(ServerPlayer a, ServerPlayer b)
    {
        ServerLevel level = server.overworld();
        double y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, 0, 0);
        a.teleportTo(level, 0.5, y, 0.5, 0, 0);
        b.teleportTo(level, 0.5, y, 2.5, 180, 0);
    }

    private static void buffs(ServerPlayer player)
    {
        player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 600, 0));
        player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 600, 0));
        player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 600, 0));
        player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 600, 0));
        player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 600, 0));
        player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 600, 0));
        MobEffect teleportCooldown = BuiltInRegistries.MOB_EFFECT.get(new ResourceLocation("tconstruct", "teleport_cooldown"));
        if (teleportCooldown != null)
        {
            player.addEffect(new MobEffectInstance(teleportCooldown, 600, 0));
        }
    }

    // ---------------------------------------------------------------- 记录

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onAttack(LivingAttackEvent event)
    {
        if (combat() && event.getEntity() instanceof ServerPlayer target)
        {
            note("攻击 " + source(event.getSource()) + " → " + name(target) + "，伤害 " + fmt(event.getAmount())
                    + (target.invulnerableTime > 10 ? "（无敌时间中）" : ""));
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onHurtFirst(LivingHurtEvent event)
    {
        if (combat() && event.getEntity() instanceof ServerPlayer target)
        {
            hurts++;
            note("  受伤（护甲前）" + name(target) + " " + fmt(event.getAmount()) + "，此时效果 " + effects(target.getActiveEffects()));
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onHurtLast(LivingHurtEvent event)
    {
        if (combat() && event.getEntity() instanceof ServerPlayer target)
        {
            note("  受伤（复现等处理后）" + name(target) + " " + fmt(event.getAmount()));
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDamage(LivingDamageEvent event)
    {
        if (combat() && event.getEntity() instanceof ServerPlayer target)
        {
            note("  实际扣血 " + name(target) + " " + fmt(event.getAmount()) + "（扣前生命 " + fmt(target.getHealth()) + "）");
            DamageSource source = event.getSource();
            if (source.getDirectEntity() instanceof ServerPlayer attacker && source.getEntity() == attacker && source.is(net.minecraft.world.damagesource.DamageTypes.PLAYER_ATTACK))
            {
                meleeHits.merge(name(attacker), 1, Integer::sum);
            }
        }
    }

    @SubscribeEvent
    public static void onEffectAdded(MobEffectEvent.Added event)
    {
        if (combat() && event.getEntity() instanceof ServerPlayer player)
        {
            MobEffectInstance old = event.getOldEffectInstance();
            MobEffectInstance added = event.getEffectInstance();
            note("  效果 " + name(player) + " 获得 " + effect(added) + (old == null ? "" : "（原有 " + effect(old) + "）"));
        }
    }

    @SubscribeEvent
    public static void onEffectRemoved(MobEffectEvent.Remove event)
    {
        if (combat() && event.getEntity() instanceof ServerPlayer player && event.getEffectInstance() != null)
        {
            note("  效果 " + name(player) + " 移除 " + effect(event.getEffectInstance()));
        }
    }

    @SubscribeEvent
    public static void onEffectExpired(MobEffectEvent.Expired event)
    {
        if (combat() && event.getEntity() instanceof ServerPlayer player && event.getEffectInstance() != null)
        {
            note("  效果 " + name(player) + " 到期 " + effect(event.getEffectInstance()));
        }
    }

    // ---------------------------------------------------------------- 驱散核对

    private static void onDispel(LivingEntity target, @javax.annotation.Nullable LivingEntity source, int levels, boolean buffs, List<MobEffectInstance> before, List<MobEffectInstance> after)
    {
        if (!combat())
        {
            return;
        }
        java.util.function.Predicate<MobEffectInstance> filter = buffs ? DuelHarness::isBuff : DuelHarness::isDebuff;
        int matchingBefore = levels(before, filter);
        int matchingAfter = levels(after, filter);
        List<String> problems = new ArrayList<>();
        int expectedRemoved = Math.min(levels, matchingBefore);
        if (matchingBefore - matchingAfter != expectedRemoved)
        {
            problems.add("应削 " + expectedRemoved + " 级，实际削 " + (matchingBefore - matchingAfter) + " 级");
        }
        String expectedAfter = effects(expectDispel(before, levels, filter));
        String actualAfter = effects(after);
        if (!expectedAfter.equals(actualAfter))
        {
            problems.add("驱散后应为 " + expectedAfter);
        }
        if (buffs)
        {
            weaponDispels++;
            removedBuffLevels += matchingBefore - matchingAfter;
        }
        else
        {
            armorDispels++;
            removedDebuffLevels += matchingBefore - matchingAfter;
            armorLevels.merge(name(target) + " " + levels + "级", 1, Integer::sum);
        }
        note("  驱散（" + (buffs ? "武器，削目标增益" : "盔甲，削自己减益") + "）" + (source == null ? "?" : name(source)) + " → " + name(target)
                + "：等级 " + levels + "；驱散前 " + effects(before) + "；驱散后 " + actualAfter
                + (problems.isEmpty() ? "；核对一致" : "；不一致：" + String.join("，", problems)));
        if (!problems.isEmpty())
        {
            mismatches++;
        }
    }

    private static boolean isBuff(MobEffectInstance effect)
    {
        return effect.getEffect().getCategory() == MobEffectCategory.BENEFICIAL;
    }

    /** 独立判断：HARMFUL 且注册名里没有 cooldown（匠魂的传送冷却是 HARMFUL） */
    private static boolean isDebuff(MobEffectInstance effect)
    {
        return effect.getEffect().getCategory() == MobEffectCategory.HARMFUL && !id(effect.getEffect()).contains("cooldown");
    }

    private static int levels(List<MobEffectInstance> effects, java.util.function.Predicate<MobEffectInstance> filter)
    {
        return effects.stream().filter(filter).mapToInt(e -> e.getAmplifier() + 1).sum();
    }

    /** 按规则独立推算驱散后的效果：从最高级的开始一共削 levels 级，同级先削剩余时间长的 */
    private static List<MobEffectInstance> expectDispel(List<MobEffectInstance> before, int levels, java.util.function.Predicate<MobEffectInstance> filter)
    {
        List<MobEffectInstance> matching = before.stream().filter(filter)
                .sorted(Comparator.comparingInt((MobEffectInstance e) -> -e.getAmplifier())
                        .thenComparingInt(e -> e.isInfiniteDuration() ? Integer.MIN_VALUE : -e.getDuration())
                        .thenComparing(e -> id(e.getEffect())))
                .toList();
        List<MobEffectInstance> result = new ArrayList<>(before.stream().filter(filter.negate()).toList());
        int left = levels;
        for (MobEffectInstance effect : matching)
        {
            int have = effect.getAmplifier() + 1;
            int cut = Math.min(left, have);
            left -= cut;
            if (cut < have)
            {
                result.add(new MobEffectInstance(effect.getEffect(), effect.getDuration(), effect.getAmplifier() - cut));
            }
        }
        return result;
    }

    // ---------------------------------------------------------------- 输出

    private static void note(String text)
    {
        long now = server == null ? 0 : server.getTickCount();
        if (now != lastLoggedTick)
        {
            lastLoggedTick = now;
            sequence = 0;
        }
        lines.add(String.format(Locale.ROOT, "[%d %tT.%<tL #%d] %s", now, System.currentTimeMillis(), ++sequence, text));
    }

    private static void finish(String reason)
    {
        note(reason);
        DispelModifier.tracer = null;
        List<String> out = new ArrayList<>();
        out.add("== 本地对打结果 ==");
        out.add("对打 " + Math.max(0, tick - SETUP_DELAY) / 20 + " 秒；近战命中（实际扣血）" + meleeHits);
        out.add("受伤事件 " + hurts + " 次；武器驱散 " + weaponDispels + " 次（共削增益 " + removedBuffLevels + " 级），盔甲驱散 " + armorDispels + " 次（共削减益 " + removedDebuffLevels
                + " 级，按等级 " + armorLevels + "）；核对不一致 " + mismatches + " 次；回满生命 " + heals + " 次，拉回原位 " + teleports + " 次");
        out.add("");
        out.addAll(lines);
        try
        {
            Files.write(FMLPaths.GAMEDIR.get().resolve(RESULTS), out, StandardCharsets.UTF_8);
            Files.deleteIfExists(FMLPaths.GAMEDIR.get().resolve(TRIGGER));
        }
        catch (IOException e)
        {
            TinkerFighter.LOGGER.error("Failed to write duel results", e);
        }
        for (UUID id : players)
        {
            ServerPlayer player = server.getPlayerList().getPlayer(id);
            if (player != null)
            {
                player.connection.disconnect(Component.literal("duel finished"));
            }
        }
        finishTick = 0;
    }

    private static String name(net.minecraft.world.entity.Entity entity)
    {
        return entity.getName().getString();
    }

    private static String source(DamageSource source)
    {
        String type = source.typeHolder().unwrapKey().map(key -> key.location().getPath()).orElse("?");
        return (source.getEntity() == null ? "" : name(source.getEntity()) + " ") + type;
    }

    private static String id(MobEffect effect)
    {
        ResourceLocation key = BuiltInRegistries.MOB_EFFECT.getKey(effect);
        return String.valueOf(key);
    }

    private static String effect(MobEffectInstance instance)
    {
        String id = id(instance.getEffect());
        String label = NAMES.getOrDefault(id, id);
        return label + " " + (instance.getAmplifier() + 1) + "级/" + (instance.isInfiniteDuration() ? "∞" : fmt(instance.getDuration() / 20f) + "s");
    }

    private static String effects(java.util.Collection<MobEffectInstance> effects)
    {
        if (effects.isEmpty())
        {
            return "无";
        }
        return effects.stream().sorted(Comparator.comparing(e -> id(e.getEffect()))).map(DuelHarness::effect).collect(Collectors.joining("、"));
    }

    private static String fmt(float value)
    {
        return String.format(Locale.ROOT, "%.2f", value);
    }
}
