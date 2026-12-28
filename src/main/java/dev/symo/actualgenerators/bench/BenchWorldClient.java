package dev.symo.actualgenerators.bench;

import com.mojang.logging.LogUtils;
import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.client.MultiblockPreview;
import dev.symo.actualgenerators.gametest.BenchStations;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.client.gui.screens.AccessibilityOnboardingScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.tutorial.TutorialSteps;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.level.storage.LevelStorageSource;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

import java.io.IOException;
import java.nio.file.Files;
import java.util.List;

/**
 * The client's half of the bench world ({@link BenchWorld}): from the title screen it makes the
 * level and enters it, it reports every frame it draws to {@link BenchBridge}, and it switches a
 * controller's hologram on when a stop asks for one. Nothing is typed or clicked for the player:
 * the level is made through the game's own world-creation call.
 *
 * <p>The level is made new for every launch. An older one is deleted first, and only if it
 * carries the marker this code wrote into it; a level of that name without the marker is left
 * alone and the run does not start.
 *
 * <p>A frame's time is from the start of one frame to the start of the next, so it holds
 * everything: the game's tick when one falls into it, the draw, the swap. Its render time is the
 * draw alone ({@code RenderFrameEvent.Pre} to {@code Post}), without the swap.
 */
@EventBusSubscriber(modid = ActualGenerators.MODID, value = Dist.CLIENT)
public final class BenchWorldClient {
    private static final Logger LOGGER = LogUtils.getLogger();
    /** Chunks the client draws and the server simulates: the same on every machine, whatever its options file says. */
    private static final int DISTANCE = 12;
    /** The slider's top, which the game reads as no limit. */
    private static final int NO_FRAME_LIMIT = 260;

    private static boolean started;
    private static long frameStarted;
    /** From the start of the frame before to the start of the one being drawn; 0 while there was none before. */
    private static long interval;
    private static @Nullable BlockPos shown;

    private BenchWorldClient() {
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        if (!BenchWorld.ON) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (started) {
            hologram(minecraft);
            return;
        }
        if (minecraft.level != null || minecraft.getOverlay() != null || !minecraft.isGameLoadFinished()
                || !(minecraft.screen instanceof TitleScreen || minecraft.screen instanceof AccessibilityOnboardingScreen)) {
            return;
        }
        started = true;
        create(minecraft);
    }

    @SubscribeEvent
    public static void frameStarts(RenderFrameEvent.Pre event) {
        if (!BenchWorld.ON && !Showroom.ON) {
            return;
        }
        long now = System.nanoTime();
        interval = frameStarted == 0 ? 0 : now - frameStarted;
        frameStarted = now;
    }

    @SubscribeEvent
    public static void frameEnds(RenderFrameEvent.Post event) {
        if (!BenchWorld.ON && !Showroom.ON || interval == 0) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        BenchBridge.frame(interval, System.nanoTime() - frameStarted, minecraft.screen != null, minecraft.isPaused(),
                minecraft.isWindowActive(), minecraft.getWindow().getWidth(), minecraft.getWindow().getHeight());
    }

    /** Sets the options a measurement needs, for this launch only, and makes the level. */
    private static void create(Minecraft minecraft) {
        Options options = minecraft.options;
        options.enableVsync().set(false);
        options.framerateLimit().set(NO_FRAME_LIMIT);
        options.renderDistance().set(DISTANCE);
        options.simulationDistance().set(DISTANCE);
        options.pauseOnLostFocus = false;
        options.tutorialStep = TutorialSteps.NONE;
        options.onboardAccessibility = false;

        LevelStorageSource saves = minecraft.getLevelSource();
        if (saves.levelExists(BenchWorld.LEVEL)) {
            if (!Files.exists(saves.getLevelPath(BenchWorld.LEVEL).resolve(BenchWorld.MARKER))) {
                refuse(minecraft, "a world named " + BenchWorld.LEVEL + " exists here that this code did not make; it is left alone", null);
                return;
            }
            try (LevelStorageSource.LevelStorageAccess access = saves.createAccess(BenchWorld.LEVEL)) {
                access.deleteLevel();
            } catch (IOException thrown) {
                refuse(minecraft, "the bench world of the last run could not be deleted", thrown);
                return;
            }
        }

        // The gametest server's world, which is what the stations are proved in: no mobs of the
        // game's own, no weather of the game's own, and a sun that stands still.
        GameRules rules = new GameRules();
        for (GameRules.Key<GameRules.BooleanValue> off : List.of(GameRules.RULE_DAYLIGHT, GameRules.RULE_WEATHER_CYCLE,
                GameRules.RULE_DOMOBSPAWNING, GameRules.RULE_DO_TRADER_SPAWNING, GameRules.RULE_DO_PATROL_SPAWNING,
                GameRules.RULE_DOINSOMNIA, GameRules.RULE_ANNOUNCE_ADVANCEMENTS)) {
            rules.getRule(off).set(false, null);
        }
        LevelSettings settings = new LevelSettings(BenchWorld.LEVEL, GameType.CREATIVE, false, Difficulty.NORMAL, true,
                rules, WorldDataConfiguration.DEFAULT);
        BenchBridge.created = true;
        // No structures: the flat preset lays villages otherwise, and a village is not the same twice.
        minecraft.createWorldOpenFlows().createFreshLevel(BenchWorld.LEVEL, settings, new WorldOptions(BenchWorld.SEED, false, false),
                registries -> registries.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT)
                        .value().createWorldDimensions(),
                minecraft.screen);
    }

    /** A run that does not start says so where it is seen: the log, and a toast on the title screen. */
    private static void refuse(Minecraft minecraft, String reason, @Nullable Exception thrown) {
        if (thrown == null) {
            LOGGER.error("[bench] NOT_RUN {}", reason);
        } else {
            LOGGER.error("[bench] NOT_RUN {}", reason, thrown);
        }
        SystemToast.add(minecraft.getToasts(), SystemToast.SystemToastId.WORLD_ACCESS_FAILURE,
                Component.literal("Bench world: not run"), Component.literal(reason));
    }

    /** Switches on the hologram the server's half asks for, and says whether it is on. */
    private static void hologram(Minecraft minecraft) {
        BenchStations.Hologram wanted = minecraft.level == null ? null : BenchBridge.hologram;
        if (wanted == null) {
            if (shown != null) {
                MultiblockPreview.hide(shown);
                shown = null;
            }
            BenchBridge.hologramShown = false;
            return;
        }
        MultiblockPreview.Size size = new MultiblockPreview.Size(wanted.width(), wanted.height(), wanted.depth());
        // The renderer drops a preview whose controller it cannot find or whose structure stands. So
        // "on" is one that was still there after the frames since the last tick, not one just asked for.
        boolean kept = size.equals(MultiblockPreview.shown(wanted.controller()));
        if (!kept) {
            MultiblockPreview.show(wanted.controller(), size);
        }
        shown = wanted.controller();
        BenchBridge.hologramShown = kept;
    }
}
