package dev.symo.actualgenerators.bench;

import com.mojang.logging.LogUtils;
import dev.symo.actualgenerators.ActualGenerators;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.client.gui.screens.AccessibilityOnboardingScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.storage.LevelStorageSource;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.slf4j.Logger;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.OptionalLong;

/**
 * The client's half of the showroom ({@link Showroom}): from the title screen it makes the
 * showroom's level through the game's own world-creation call, the same every launch. The level
 * the last launch made is deleted first and made again from its seed, so the ground and the ores
 * stay where they were and the base stands fresh. A normal world (the first time a random seed),
 * structures and the ores of every mod in the run; creative, cheats on. The player's options are
 * not touched, and nothing is typed or clicked for the player.
 *
 * <p>A level of that name that carries no marker was not made here: it is left alone, nothing is
 * opened, and the title screen says so.
 */
@EventBusSubscriber(modid = ActualGenerators.MODID, value = Dist.CLIENT)
public final class ShowroomClient {
    private static final Logger LOGGER = LogUtils.getLogger();

    private static boolean started;

    private ShowroomClient() {
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        if (!Showroom.ON || BenchWorld.ON) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (Showroom.measured) {
            Showroom.measured = false;
            LOGGER.info("[showroom] every place is measured, the client closes");
            minecraft.stop();
        }
        if (started) {
            return;
        }
        if (minecraft.level != null || minecraft.getOverlay() != null || !minecraft.isGameLoadFinished()
                || !(minecraft.screen instanceof TitleScreen || minecraft.screen instanceof AccessibilityOnboardingScreen)) {
            return;
        }
        started = true;
        whoDraws(minecraft);
        open(minecraft);
    }

    /**
     * Whether Sodium draws, by what it has put into the game's renderer: on 2026-12-28 the loader's table named it, and nothing of
     * it but its launcher was there.
     */
    private static void whoDraws(Minecraft minecraft) {
        BenchBridge.sodiumDraws = Arrays.stream(LevelRenderer.class.getInterfaces()).anyMatch(type -> type.getName().contains(".sodium."));
        if (BenchBridge.sodiumDraws) {
            LOGGER.info("[showroom] Sodium draws the world");
        } else {
            LOGGER.warn("[showroom] Sodium does NOT draw the world: its frames are the game's own renderer's and compare with no pack's");
            SystemToast.add(minecraft.getToasts(), SystemToast.SystemToastId.PERIODIC_NOTIFICATION,
                    Component.literal("Showroom: without Sodium"), Component.literal("Its frames compare with no pack's."));
        }
    }

    private static void open(Minecraft minecraft) {
        LevelStorageSource saves = minecraft.getLevelSource();
        long seed = WorldOptions.randomSeed();
        if (saves.levelExists(Showroom.LEVEL)) {
            Path root = saves.getLevelPath(Showroom.LEVEL);
            if (!Files.exists(root.resolve(Showroom.MARKER))) {
                refuse(minecraft, "a world named " + Showroom.LEVEL + " exists here that the showroom did not make; it is left alone");
                return;
            }
            OptionalLong kept = seed(root.resolve(LevelResource.LEVEL_DATA_FILE.getId()));
            if (kept.isEmpty()) {
                refuse(minecraft, "the last showroom's seed cannot be read; delete the world " + Showroom.LEVEL + " to start over");
                return;
            }
            seed = kept.getAsLong();
            try (LevelStorageSource.LevelStorageAccess access = saves.createAccess(Showroom.LEVEL)) {
                access.deleteLevel();
            } catch (IOException thrown) {
                LOGGER.error("[showroom] NOT_RUN the last showroom cannot be deleted", thrown);
                refuse(minecraft, "the last showroom cannot be deleted: " + thrown.getMessage());
                return;
            }
            LOGGER.info("[showroom] deleted the last {}, making it again from seed {}", Showroom.LEVEL, seed);
        } else {
            LOGGER.info("[showroom] making {} from the new seed {}", Showroom.LEVEL, seed);
        }
        LevelSettings settings = new LevelSettings(Showroom.LEVEL, GameType.CREATIVE, false, Difficulty.NORMAL, true,
                new GameRules(), WorldDataConfiguration.DEFAULT);
        Showroom.created = true;
        minecraft.createWorldOpenFlows().createFreshLevel(Showroom.LEVEL, settings,
                new WorldOptions(seed, true, false),
                registries -> registries.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.NORMAL)
                        .value().createWorldDimensions(),
                minecraft.screen);
    }

    /** The seed a level was made from, out of its level.dat. */
    private static OptionalLong seed(Path levelDat) {
        try {
            CompoundTag root = NbtIo.readCompressed(levelDat, NbtAccounter.unlimitedHeap());
            CompoundTag settings = root.getCompound("Data").getCompound("WorldGenSettings");
            if (settings.contains("seed", Tag.TAG_ANY_NUMERIC)) {
                return OptionalLong.of(settings.getLong("seed"));
            }
            LOGGER.error("[showroom] {} names no seed", levelDat);
        } catch (IOException | RuntimeException thrown) {
            LOGGER.error("[showroom] {} cannot be read", levelDat, thrown);
        }
        return OptionalLong.empty();
    }

    /** Said where it is seen: the log, and a toast on the title screen. */
    private static void refuse(Minecraft minecraft, String reason) {
        LOGGER.error("[showroom] NOT_RUN {}", reason);
        SystemToast.add(minecraft.getToasts(), SystemToast.SystemToastId.WORLD_ACCESS_FAILURE,
                Component.literal("Showroom: not opened"), Component.literal(reason));
    }
}
