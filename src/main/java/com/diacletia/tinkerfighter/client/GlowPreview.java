package com.diacletia.tinkerfighter.client;

import com.diacletia.tinkerfighter.TinkerFighter;
import com.diacletia.tinkerfighter.content.modifier.InscriptionTraits;
import com.diacletia.tinkerfighter.library.Inscription;
import com.diacletia.tinkerfighter.library.InscriptionGlow;
import com.diacletia.tinkerfighter.registry.TFModifiers;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.Difficulty;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.level.DataPackConfig;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.ScreenEvent;
import org.joml.Matrix4f;
import slimeknights.tconstruct.tools.TinkerTools;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * 开发用：-Dtinkerfighter.glowPreview=<目录>（./gradlew runClient -PglowPreview=<目录>，客户端整个在这个目录里运行）时，
 * 自动建一个超平坦临时世界，进去后把一组带铭文青铜的工具按 0 ~ 10 档渲染出来
 * （左边物品栏视角；右边展示框视角，大工具用大贴图，按最暗的光照画，看自发光），
 * 隔一会儿截几张图看闪烁，存到目录里后退出游戏。
 */
public final class GlowPreview
{
    private GlowPreview() {}

    public static final String PROPERTY = "tinkerfighter.glowPreview";
    private static final int[] STEPS = {0, 2, 4, 6, 8, 10};
    /** 硬玉藏锋的几行：每列是蓄势开始后经过的刻数（-1 = 没在蓄势），每帧按当前游戏刻重建，阶段固定不变 */
    private static final long[] EDGE_ELAPSED = {-1, 0, 15, 29, 32, 60};
    private static final int SHOTS = 4;
    private static final long SHOT_INTERVAL_MS = 230;

    private static List<List<ItemStack>> rows;
    private static boolean worldStarted;
    private static int readyFrames;
    private static long nextShot;
    private static int shots;

    public static boolean enabled()
    {
        String dir = System.getProperty(PROPERTY);
        return dir != null && !dir.isBlank();
    }

    /** 工具定义、材料要进了世界才有（服务端数据包同步过来），所以先建一个超平坦的临时世界 */
    public static void onTitle(ScreenEvent.Render.Post event)
    {
        Minecraft mc = Minecraft.getInstance();
        // 新目录第一次启动会先进无障碍引导画面，也从那里开始
        boolean start = event.getScreen() instanceof TitleScreen || event.getScreen() instanceof net.minecraft.client.gui.screens.AccessibilityOnboardingScreen;
        if (worldStarted || !start || mc.getOverlay() != null)
        {
            return;
        }
        worldStarted = true;
        mc.options.pauseOnLostFocus = false;
        mc.options.onboardAccessibility = false;
        GameRules rules = new GameRules();
        rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
        LevelSettings settings = new LevelSettings("glow_preview_" + System.currentTimeMillis(), GameType.CREATIVE, false, Difficulty.PEACEFUL, true, rules,
                new WorldDataConfiguration(new DataPackConfig(List.of("vanilla", "mod_resources"), List.of()), FeatureFlags.DEFAULT_FLAGS));
        mc.createWorldOpenFlows().createFreshLevel(settings.levelName(), settings, new WorldOptions(0, false, false),
                registries -> registries.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions());
    }

    public static void onGui(RenderGuiEvent.Post event)
    {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || shots >= SHOTS)
        {
            return;
        }
        if (rows == null)
        {
            rows = buildRows(mc.level.getGameTime());
            describe(mc);
        }
        GuiGraphics graphics = event.getGuiGraphics();
        List<List<ItemStack>> all = new ArrayList<>(rows);
        all.addAll(edgeRows(mc.level.getGameTime()));
        if (readyFrames == 0)
        {
            describeEdge(mc, all.subList(rows.size(), all.size()));
        }
        draw(mc, graphics, all);
        // 等资源和动画稳定后再截
        if (++readyFrames < 100 || System.currentTimeMillis() < nextShot)
        {
            return;
        }
        nextShot = System.currentTimeMillis() + SHOT_INTERVAL_MS;
        Path dir = Path.of(System.getProperty(PROPERTY));
        try (NativeImage image = Screenshot.takeScreenshot(mc.getMainRenderTarget()))
        {
            Files.createDirectories(dir);
            image.writeToFile(dir.resolve("glow_preview_" + shots + ".png"));
        }
        catch (IOException e)
        {
            TinkerFighter.LOGGER.error("Glow preview: could not save", e);
        }
        shots++;
        if (shots >= SHOTS)
        {
            TinkerFighter.LOGGER.info("Glow preview: saved {} shots to {}", SHOTS, dir.toAbsolutePath());
            mc.stop();
        }
    }

    private static void draw(Minecraft mc, GuiGraphics graphics, List<List<ItemStack>> rows)
    {
        double guiScale = mc.getWindow().getGuiScale();
        int width = mc.getWindow().getWidth();
        int height = mc.getWindow().getHeight();
        PoseStack pose = graphics.pose();
        pose.pushPose();
        pose.translate(0, 0, 400);
        pose.scale((float) (1 / guiScale), (float) (1 / guiScale), 1);
        graphics.fill(0, 0, width, height, 0xFF1E1E26);
        int columns = STEPS.length * 2;
        float cell = Math.min(width / (columns + 0.5f), height / (float) rows.size());
        float size = cell * 0.85f;
        for (int row = 0; row < rows.size(); row++)
        {
            List<ItemStack> stacks = rows.get(row);
            for (int i = 0; i < stacks.size(); i++)
            {
                ItemStack stack = stacks.get(i);
                float y = row * cell + (cell - size) / 2;
                // 左：物品栏
                float x = i * cell + (cell - size) / 2;
                pose.pushPose();
                pose.translate(x, y, 0);
                pose.scale(size / 16, size / 16, 1);
                graphics.renderItem(stack, 0, 0);
                pose.popPose();
                // 右：展示框（匠魂大工具在非物品栏视角用大贴图），光照取最暗，只有自发光的部分是亮的
                float fx = (STEPS.length + 0.5f + i) * cell + cell / 2;
                pose.pushPose();
                pose.translate(fx, y + size / 2, 150);
                pose.mulPoseMatrix(new Matrix4f().scaling(1, -1, 1));
                pose.scale(size, size, size);
                Lighting.setupForFlatItems();
                mc.getItemRenderer().renderStatic(stack, ItemDisplayContext.FIXED, LightTexture.pack(0, 0), OverlayTexture.NO_OVERLAY, pose, graphics.bufferSource(), mc.level, 0);
                graphics.flush();
                Lighting.setupFor3DItems();
                pose.popPose();
            }
        }
        graphics.flush();
        pose.popPose();
    }

    /** 日志里写出每行最高档那把工具的各部件档位、镐的 model map 里有没有发光层，截图不对时对照 */
    private static void describe(Minecraft mc)
    {
        var map = slimeknights.tconstruct.library.client.modifiers.ModifierModelMapManager.INSTANCE.getModelsForTool(
                material -> mc.getModelManager().getAtlas(material.atlasLocation()).getSprite(material.texture()),
                List.of(new net.minecraft.resources.ResourceLocation("tconstruct", "pickaxe")));
        TinkerFighter.LOGGER.info("Glow preview: pickaxe constant models {}", map.constant());
        for (List<ItemStack> row : rows)
        {
            ItemStack stack = row.get(row.size() - 1);
            var tool = slimeknights.tconstruct.library.tools.nbt.ToolStack.from(stack);
            StringBuilder steps = new StringBuilder();
            for (int i = 0; i < tool.getMaterials().size(); i++)
            {
                Inscription inscription = InscriptionGlow.of(tool.getMaterial(i).getId());
                steps.append(' ').append(tool.getMaterial(i).getVariant()).append('=').append(inscription == null ? "-" : InscriptionGlow.step(tool, inscription, mc.level.getGameTime()));
            }
            Object key = null;
            for (var model : map.constant().values())
            {
                if (model instanceof InscriptionGlowModel glow)
                {
                    key = glow.getCacheKey(tool, slimeknights.tconstruct.library.modifiers.ModifierEntry.EMPTY);
                }
            }
            TinkerFighter.LOGGER.info("Glow preview: {} broken={} modifiers={}{} pickaxeKey={}", stack.getItem(), tool.isBroken(), tool.getModifierList(), steps, key);
        }
    }

    /** 日志里写出藏锋几行的外观阶段（模型缓存键） */
    private static void describeEdge(Minecraft mc, List<List<ItemStack>> edgeRows)
    {
        var map = slimeknights.tconstruct.library.client.modifiers.ModifierModelMapManager.INSTANCE.getModelsForTool(
                material -> mc.getModelManager().getAtlas(material.atlasLocation()).getSprite(material.texture()),
                List.of(new net.minecraft.resources.ResourceLocation("tconstruct", "sword")));
        for (List<ItemStack> row : edgeRows)
        {
            StringBuilder keys = new StringBuilder();
            for (ItemStack stack : row)
            {
                var tool = slimeknights.tconstruct.library.tools.nbt.ToolStack.from(stack);
                Object key = null;
                for (var model : map.constant().values())
                {
                    if (model instanceof ConcealedEdgeModel edge)
                    {
                        key = edge.getCacheKey(tool, slimeknights.tconstruct.library.modifiers.ModifierEntry.EMPTY);
                    }
                }
                keys.append(' ').append(key);
            }
            TinkerFighter.LOGGER.info("Glow preview: concealed edge {} sword-map keys{}", row.get(0).getItem(), keys);
        }
    }

    /** 硬玉藏锋：剑、镐、长弓、弩，按 EDGE_ELAPSED 写下蓄势开始的游戏刻 */
    private static List<List<ItemStack>> edgeRows(long now)
    {
        String jadeite = com.diacletia.tinkerfighter.library.TFMaterialIds.JADEITE.toString();
        String wood = "tconstruct:wood";
        String string = "tconstruct:string";
        List<List<ItemStack>> result = new ArrayList<>();
        result.add(edgeRow(now, TinkerTools.sword.get(), jadeite, wood, wood));
        result.add(edgeRow(now, TinkerTools.pickaxe.get(), jadeite, jadeite, wood));
        result.add(edgeRow(now, TinkerTools.longbow.get(), jadeite, jadeite, jadeite, string));
        result.add(edgeRow(now, TinkerTools.crossbow.get(), jadeite, jadeite, string));
        return result;
    }

    private static List<ItemStack> edgeRow(long now, Item item, String... materials)
    {
        List<ItemStack> stacks = new ArrayList<>();
        for (long elapsed : EDGE_ELAPSED)
        {
            ItemStack stack = new ItemStack(item);
            CompoundTag tag = stack.getOrCreateTag();
            ListTag list = new ListTag();
            for (String material : materials)
            {
                list.add(StringTag.valueOf(material));
            }
            tag.put("tic_materials", list);
            ListTag modifiers = new ListTag();
            CompoundTag entry = new CompoundTag();
            entry.putString("name", TFModifiers.CONCEALED_EDGE.getId().toString());
            entry.putInt("level", 1);
            modifiers.add(entry);
            tag.put("tic_modifiers", modifiers);
            CompoundTag data = new CompoundTag();
            if (elapsed >= 0)
            {
                data.putLong(com.diacletia.tinkerfighter.content.modifier.ConcealedEdgeModifier.SINCE.toString(), now - elapsed);
            }
            tag.put("tic_persistent", data);
            stacks.add(stack);
        }
        return stacks;
    }

    /** 每行一种工具、每列一个档位：余威充能 = 10 × 档位（记录时间放在以后，不流失），拓荒直接写档位，共鸣、见闻换算到最接近的档位 */
    private static List<List<ItemStack>> buildRows(long now)
    {
        String war = Inscription.WAR.material().toString();
        String exploration = Inscription.EXPLORATION.material().toString();
        String emotion = Inscription.EMOTION.material().toString();
        String creature = Inscription.CREATURE.material().toString();
        List<List<ItemStack>> result = new ArrayList<>();
        result.add(row(now, TinkerTools.pickaxe.get(), war, exploration, exploration));
        result.add(row(now, TinkerTools.sword.get(), war, exploration, exploration));
        result.add(row(now, TinkerTools.sledgeHammer.get(), war, exploration, war, war));
        result.add(row(now, TinkerTools.broadAxe.get(), emotion, creature, exploration, exploration));
        result.add(row(now, TinkerTools.longbow.get(), exploration, exploration, exploration, "tconstruct:string"));
        result.add(row(now, TinkerTools.crossbow.get(), exploration, exploration, "tconstruct:string"));
        return result;
    }

    private static List<ItemStack> row(long now, Item item, String... materials)
    {
        List<ItemStack> stacks = new ArrayList<>();
        for (int step : STEPS)
        {
            ItemStack stack = new ItemStack(item);
            CompoundTag tag = stack.getOrCreateTag();
            ListTag list = new ListTag();
            for (String material : materials)
            {
                list.add(StringTag.valueOf(material));
            }
            tag.put("tic_materials", list);
            ListTag modifiers = new ListTag();
            for (var modifier : List.of(TFModifiers.LINGERING_MIGHT, TFModifiers.PIONEER, TFModifiers.CHORUS, TFModifiers.BESTIARY))
            {
                CompoundTag entry = new CompoundTag();
                entry.putString("name", modifier.getId().toString());
                entry.putInt("level", 1);
                modifiers.add(entry);
            }
            tag.put("tic_modifiers", modifiers);
            CompoundTag data = new CompoundTag();
            data.putFloat(InscriptionTraits.LingeringMight.CHARGE.toString(), step * 10);
            data.putLong(InscriptionTraits.LingeringMight.TIME.toString(), now + 1_000_000);
            data.putInt(InscriptionGlow.PIONEER_STEP.toString(), step);
            // 共鸣 1 级封顶 8 人、见闻 1 级封顶 12 种：换算到最接近的档位
            data.putInt(InscriptionGlow.CHORUS_HOLDERS.toString(), Math.round(step * 0.8f));
            StringBuilder record = new StringBuilder();
            for (int i = 0; i < Math.round(step * 1.2f); i++)
            {
                record.append(i == 0 ? "" : ",").append("mob").append(i);
            }
            data.putString(InscriptionTraits.Bestiary.RECORD.toString(), record.toString());
            tag.put("tic_persistent", data);
            stacks.add(stack);
        }
        return stacks;
    }
}
