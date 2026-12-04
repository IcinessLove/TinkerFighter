package com.diacletia.tinkerfighter.world;

import com.diacletia.tinkerfighter.TinkerFighter;
import com.diacletia.tinkerfighter.registry.TFOres;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraftforge.common.Tags;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * 矿床统计，用来校准生成频率：/tinkerfighter orestats &lt;每个产区抽样区块数&gt; &lt;随机抽样区块数&gt; &lt;抽样半径（格）&gt;。
 * <p>
 * 先用群系源（不生成区块）在世界出生点周围找各产区的区块，再只生成抽中的区块并数矿石方块，
 * 按设计稿的提炼表折算成可回收的锭：铅锌矿 1 块 = 锌 1 锭 + 铅 1/3 锭（熔铸炉），重砂 1 块 = 锡 2/3 锭，
 * 红土 1 块 = 镍 1/3 锭 + 铁 1 锭（熔铸炉）。不算时运。
 * <p>
 * 自动模式：服务器启动时如果运行目录里有 tinkerfighter_orestats.txt（内容同命令的三个参数），
 * 就自动统计主世界，把结果追加到 tinkerfighter_orestats_results.txt，删掉触发文件后关服。
 */
@Mod.EventBusSubscriber(modid = TinkerFighter.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class OreStatistics
{
    private static final String TRIGGER = "tinkerfighter_orestats.txt";
    private static final String RESULTS = "tinkerfighter_orestats_results.txt";
    private static final int MAX_CANDIDATES = 400_000;

    private static final ResourceKey<Biome> OLD_GROWTH_PINE = ResourceKey.create(Registries.BIOME, new ResourceLocation("old_growth_pine_taiga"));
    private static final ResourceKey<Biome> OLD_GROWTH_SPRUCE = ResourceKey.create(Registries.BIOME, new ResourceLocation("old_growth_spruce_taiga"));

    /** 抽样区块按区块中心的群系分类 */
    private enum Region
    {
        DESERT("沙漠"), BADLANDS("恶地"), RIVER("河流"), SAVANNA("稀树草原"), OLD_GROWTH_TAIGA("老龄针叶林"), OTHER("其他");

        final String label;

        Region(String label)
        {
            this.label = label;
        }
    }

    /** 一个抽样区块里各矿石的方块数 */
    private record Sample(Region region, int leadZinc, int tin, int nickel) {}

    private OreStatistics() {}

    @SubscribeEvent
    public static void registerCommands(RegisterCommandsEvent event)
    {
        event.getDispatcher().register(Commands.literal(TinkerFighter.MOD_ID)
                .requires(source -> source.hasPermission(2))
                .then(Commands.literal("orestats")
                        .then(Commands.argument("per_region", IntegerArgumentType.integer(0, 5000))
                                .then(Commands.argument("random", IntegerArgumentType.integer(0, 20000))
                                        .then(Commands.argument("spread", IntegerArgumentType.integer(256, 1_000_000))
                                                .executes(context -> {
                                                    CommandSourceStack source = context.getSource();
                                                    String report = run(source.getServer().overworld(), IntegerArgumentType.getInteger(context, "per_region"),
                                                            IntegerArgumentType.getInteger(context, "random"), IntegerArgumentType.getInteger(context, "spread"));
                                                    for (String line : report.split("\n"))
                                                    {
                                                        source.sendSuccess(() -> Component.literal(line), false);
                                                    }
                                                    return 1;
                                                }))))));
    }

    @SubscribeEvent
    public static void onServerStarted(ServerStartedEvent event)
    {
        MinecraftServer server = event.getServer();
        Path trigger = server.getServerDirectory().toPath().resolve(TRIGGER);
        if (!Files.exists(trigger))
        {
            return;
        }
        try
        {
            String[] args = Files.readString(trigger, StandardCharsets.UTF_8).trim().split("\\s+");
            String report = run(server.overworld(), Integer.parseInt(args[0]), Integer.parseInt(args[1]), Integer.parseInt(args[2]));
            Files.writeString(server.getServerDirectory().toPath().resolve(RESULTS), report + "\n", StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            Files.delete(trigger);
            TinkerFighter.LOGGER.info("Ore statistics written to {}", RESULTS);
        }
        catch (IOException | RuntimeException e)
        {
            TinkerFighter.LOGGER.error("Ore statistics failed", e);
        }
        server.halt(false);
    }

    /** 抽样、生成、计数，返回报告文本 */
    public static String run(ServerLevel level, int perRegion, int randomCount, int spread)
    {
        long start = System.currentTimeMillis();
        BlockPos spawn = level.getSharedSpawnPos();
        RandomSource random = RandomSource.create(level.getSeed() ^ 0x5DEECE66DL);
        BiomeSource biomes = level.getChunkSource().getGenerator().getBiomeSource();
        Climate.Sampler sampler = level.getChunkSource().randomState().sampler();

        // 1. 用群系源挑区块（不生成）
        Map<Region, Set<Long>> byRegion = new EnumMap<>(Region.class);
        for (Region region : Region.values())
        {
            byRegion.put(region, new LinkedHashSet<>());
        }
        Set<Long> randomChunks = new LinkedHashSet<>();
        Map<Long, Region> regionOf = new java.util.HashMap<>();
        for (int i = 0; i < MAX_CANDIDATES; i++)
        {
            int x = spawn.getX() + random.nextInt(2 * spread + 1) - spread;
            int z = spawn.getZ() + random.nextInt(2 * spread + 1) - spread;
            int cx = x >> 4;
            int cz = z >> 4;
            long key = (((long) cx) << 32) | (cz & 0xFFFFFFFFL);
            Region region = regionOf.computeIfAbsent(key, k -> classify(biomes.getNoiseBiome(QuartPos.fromBlock(cx * 16 + 8), QuartPos.fromBlock(64),
                    QuartPos.fromBlock(cz * 16 + 8), sampler)));
            if (randomChunks.size() < randomCount)
            {
                randomChunks.add(key);
            }
            Set<Long> chunks = byRegion.get(region);
            if (region != Region.OTHER && chunks.size() < perRegion)
            {
                chunks.add(key);
            }
            boolean full = randomChunks.size() >= randomCount;
            for (Region r : Region.values())
            {
                full &= r == Region.OTHER || byRegion.get(r).size() >= perRegion;
            }
            if (full)
            {
                break;
            }
        }

        // 2. 生成并计数（同一区块只数一次）
        Map<Long, Sample> counted = new java.util.HashMap<>();
        Set<Long> all = new LinkedHashSet<>(randomChunks);
        byRegion.values().forEach(all::addAll);
        for (long key : all)
        {
            counted.put(key, count(level, (int) (key >> 32), (int) key, regionOf.get(key)));
        }

        // 3. 报告
        StringBuilder report = new StringBuilder();
        report.append(String.format(Locale.ROOT, "== seed %d, spread %d, %d chunks generated in %.1f s ==%n",
                level.getSeed(), spread, all.size(), (System.currentTimeMillis() - start) / 1000.0));
        List<Sample> randomSamples = new ArrayList<>();
        randomChunks.forEach(key -> randomSamples.add(counted.get(key)));
        Map<Region, Integer> share = new EnumMap<>(Region.class);
        for (Sample sample : randomSamples)
        {
            share.merge(sample.region(), 1, Integer::sum);
        }
        report.append("随机抽样区块的产区占比：");
        for (Region region : Region.values())
        {
            report.append(String.format(Locale.ROOT, " %s %.1f%%", region.label, 100.0 * share.getOrDefault(region, 0) / Math.max(1, randomSamples.size())));
        }
        report.append('\n');
        for (Region region : Region.values())
        {
            if (region == Region.OTHER)
            {
                continue;
            }
            List<Sample> samples = new ArrayList<>();
            byRegion.get(region).forEach(key -> samples.add(counted.get(key)));
            report.append(String.format(Locale.ROOT, "%s（%d 个区块）每百区块：%s%n", region.label, samples.size(), ingots(samples)));
        }
        report.append(String.format(Locale.ROOT, "整张地图（随机 %d 个区块）每百区块：%s%n", randomSamples.size(), ingots(randomSamples)));
        return report.toString().trim();
    }

    /** 每百区块可回收的锭数 */
    private static String ingots(List<Sample> samples)
    {
        if (samples.isEmpty())
        {
            return "无样本";
        }
        double n = samples.size() / 100.0;
        double leadZinc = samples.stream().mapToInt(Sample::leadZinc).sum() / n;
        double tin = samples.stream().mapToInt(Sample::tin).sum() / n;
        double nickel = samples.stream().mapToInt(Sample::nickel).sum() / n;
        return String.format(Locale.ROOT, "锌 %.1f 铅 %.1f（铅锌矿 %.0f 块）；锡 %.1f（重砂 %.0f 块）；镍 %.1f 铁 %.1f（红土 %.0f 块）",
                leadZinc, leadZinc / 3, leadZinc, tin * 2 / 3, tin, nickel / 3, nickel, nickel);
    }

    private static Region classify(Holder<Biome> biome)
    {
        if (biome.is(Tags.Biomes.IS_DESERT))
        {
            return Region.DESERT;
        }
        if (biome.is(BiomeTags.IS_BADLANDS))
        {
            return Region.BADLANDS;
        }
        if (biome.is(BiomeTags.IS_RIVER))
        {
            return Region.RIVER;
        }
        if (biome.is(BiomeTags.IS_SAVANNA))
        {
            return Region.SAVANNA;
        }
        if (biome.is(OLD_GROWTH_PINE) || biome.is(OLD_GROWTH_SPRUCE))
        {
            return Region.OLD_GROWTH_TAIGA;
        }
        return Region.OTHER;
    }

    private static Sample count(ServerLevel level, int cx, int cz, Region region)
    {
        LevelChunk chunk = level.getChunk(cx, cz);
        Block leadZinc = TFOres.LEAD_ZINC_SANDSTONE_ORE.get();
        Block leadZincRed = TFOres.LEAD_ZINC_RED_SANDSTONE_ORE.get();
        Block tin = TFOres.TIN_HEAVY_SAND.get();
        Block nickel = TFOres.NICKEL_LATERITE.get();
        int[] counts = new int[3];
        for (LevelChunkSection section : chunk.getSections())
        {
            if (section.hasOnlyAir() || !section.maybeHas(state -> state.is(leadZinc) || state.is(leadZincRed) || state.is(tin) || state.is(nickel)))
            {
                continue;
            }
            for (int y = 0; y < 16; y++)
            {
                for (int z = 0; z < 16; z++)
                {
                    for (int x = 0; x < 16; x++)
                    {
                        BlockState state = section.getBlockState(x, y, z);
                        if (state.is(leadZinc) || state.is(leadZincRed))
                        {
                            counts[0]++;
                        }
                        else if (state.is(tin))
                        {
                            counts[1]++;
                        }
                        else if (state.is(nickel))
                        {
                            counts[2]++;
                        }
                    }
                }
            }
        }
        return new Sample(region, counts[0], counts[1], counts[2]);
    }
}
