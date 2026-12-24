package dev.symo.actualgenerators.bench;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.gametest.BenchStations;
import dev.symo.actualgenerators.gametest.ShowroomMods;
import dev.symo.actualgenerators.gametest.ShowroomPlants;
import dev.symo.actualgenerators.gametest.ShowroomStations;
import dev.symo.actualgenerators.gametest.ShowroomStores;
import dev.symo.actualgenerators.gametest.ShowroomWorld;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.logging.LogUtils;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

/**
 * The showroom: {@code ./gradlew runClient -Pshowroom} makes a normal world of its own on every
 * launch ({@link ShowroomClient} deletes the last one and makes it again from the same seed) with
 * a base in it where every machine of the mod stands and runs as a player's base runs: fed from
 * chests and emptied into one through ONE pad network, every multiblock with a hatch of every
 * kind it takes ({@link ShowroomStations.Base}), and the Geothermal Tap in a room at the bottom
 * of the world on a chunk's heat pocket, its power on the same network
 * ({@link ShowroomStations.Tap}). South-east of the base the five plants run on its power
 * ({@link ShowroomPlants}), and west of it stand the machines that work an area ({@link ShowroomWorld});
 * east of it stand the three stores ({@link ShowroomStores}).
 * The gametest {@code theShowroomRunsOnItsOwn} builds the same five and
 * sees every machine of them work with nothing of ours helping. South of the base, the other
 * mods' rigs of the click list stand on the base's power and stock ({@link ShowroomMods}); the
 * {@code -Pcompat} gametest {@code theShowroomsModsRunOnTheirOwn} builds all three and also pulls
 * the Create rig's lever and runs both AE2 jobs.
 *
 * <p>Everything is laid while the server starts, before the first tick and so before the client
 * joins, and every chunk the build changed is held loaded until the light engine has worked it
 * out, its first send to the client waiting for that light ({@link #holdUntilLit}). The first
 * showroom laid its machines after the player landed, and its ground and the tap's room stayed
 * dark in patches: a chunk let go before its light was worked out is saved with the old light
 * and loads with it again.
 *
 * <p>Dev only, as the bench world is ({@link BenchWorld}): nothing without the system property the
 * Gradle run sets, nothing in production, and the package is not in the released jar. It builds
 * without asking anybody, which is why it builds only in a level the client made for it that same
 * launch and marked ({@link #MARKER}); in any other world its command refuses.
 *
 * <p>Cost: nothing a tick of its own once the mods area is finished; the machines cost what they
 * cost in any base. Until then, a look a tick at whether its few chunks tick, which they do once
 * the player is in the world, and five ticks later its last step ({@link ShowroomMods#finish}).
 * Once a launch the ground is flattened (every column of the area cleared down to the floor) and
 * the room cut, a few seconds of the "loading" screen.
 */
@EventBusSubscriber(modid = ActualGenerators.MODID)
public final class Showroom {
    /** Set by the {@code -Pshowroom} client run in build.gradle. */
    public static final String SWITCH = "actualgenerators.showroom";
    public static final boolean ON = Boolean.getBoolean(SWITCH) && !FMLEnvironment.production;
    static final String LEVEL = "ag_showroom";
    /** A file in the level's directory that says this code made it, with the places {@code /showroom go} goes to. */
    static final String MARKER = "actualgenerators-showroom.marker";

    private static final String BASE = "base";
    private static final String TAP = "tap";
    private static final String PLANTS = "plants";
    private static final String WORLD = "world";
    private static final String STORES = "stores";
    private static final String MODS = "mods";
    private static final List<String> PLACES = List.of(BASE, TAP, PLANTS, WORLD, STORES, MODS);
    /** Ticks the mods area's chunks tick before its last step: the other mods' blocks have ticked once. */
    private static final int FINISH_AFTER = 5;
    /** From the spawn to the base's front. */
    private static final int FRONT = 10;
    /** How far from the base the tap's chunk is looked for, in chunks. */
    private static final int SEARCH = 8;
    /** Flattened ground round the base, and the ring beyond it where no fluid is left standing. */
    private static final int BORDER = 6;
    private static final int RING = 3;
    /** Solid soil kept under the floor. */
    private static final int SOIL = 4;
    /** The floor never lies higher than this above the sea, whatever the ground at the spawn. */
    private static final int HIGHEST_FLOOR = 40;
    /** No neighbour told, no shape updated: a cleared hill does not set the lake beside it flowing. */
    private static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
    /** Holds a chunk the build changed until its light is worked out; never saved, gone with the server. */
    private static final TicketType<ChunkPos> LIGHTING = TicketType.create("actualgenerators_showroom",
            Comparator.comparingLong(ChunkPos::toLong));

    private static final Logger LOGGER = LogUtils.getLogger();

    /** Set by the client's half as it creates the level, taken by the server that starts next. */
    static volatile boolean created;

    private static boolean ours;
    private static boolean fresh;
    private static @Nullable Path markerFile;
    /** Said to the first player who joins: what stands, where, and what could not be built. */
    private static final List<String> NEWS = new ArrayList<>();
    private static @Nullable Place landing;
    /** The mods area, built and waiting for its last step; its chunks, and the ticks still to wait. */
    private static @Nullable ShowroomMods unfinished;
    private static List<ChunkPos> unfinishedChunks = List.of();
    private static int finishIn;

    private Showroom() {
    }

    /** A rectangle of columns, both corners in. */
    private record Area(int minX, int minZ, int maxX, int maxZ) {
        static Area of(BlockPos corner, Vec3i size) {
            return new Area(corner.getX(), corner.getZ(), corner.getX() + size.getX() - 1, corner.getZ() + size.getZ() - 1);
        }

        Area grown(int by) {
            return new Area(minX - by, minZ - by, maxX + by, maxZ + by);
        }

        Area with(int x, int z) {
            return new Area(Math.min(minX, x), Math.min(minZ, z), Math.max(maxX, x), Math.max(maxZ, z));
        }

        boolean holds(int x, int z) {
            return x >= minX && x <= maxX && z >= minZ && z <= maxZ;
        }
    }

    /** Where {@code /showroom go} puts a player, and which way they look. */
    private record Place(double x, double y, double z, float yaw, float pitch, boolean fly) {
        String write() {
            return String.format(Locale.ROOT, "%.1f,%.1f,%.1f,%.1f,%.1f,%b", x, y, z, yaw, pitch, fly);
        }

        static @Nullable Place read(@Nullable String text) {
            if (text == null) {
                return null;
            }
            String[] parts = text.split(",");
            if (parts.length != 6) {
                return null;
            }
            try {
                return new Place(Double.parseDouble(parts[0]), Double.parseDouble(parts[1]), Double.parseDouble(parts[2]),
                        Float.parseFloat(parts[3]), Float.parseFloat(parts[4]), Boolean.parseBoolean(parts[5]));
            } catch (NumberFormatException thrown) {
                return null;
            }
        }

        void put(ServerPlayer player, ServerLevel level) {
            if (fly && (player.isCreative() || player.isSpectator())) {
                player.getAbilities().flying = true;
                player.onUpdateAbilities();
            }
            player.teleportTo(level, x, y, z, yaw, pitch);
        }
    }

    // ------------------------------------------------------------------ the events

    @SubscribeEvent
    public static void commands(RegisterCommandsEvent event) {
        if (!ON) {
            return;
        }
        event.getDispatcher().register(Commands.literal("showroom")
                .requires(source -> source.hasPermission(2))
                .then(Commands.literal("go").then(Commands.argument("place", StringArgumentType.word())
                        .suggests((context, builder) -> SharedSuggestionProvider.suggest(PLACES, builder))
                        .executes(context -> go(context, StringArgumentType.getString(context, "place"))))));
    }

    @SubscribeEvent
    public static void starting(ServerAboutToStartEvent event) {
        if (!ON) {
            return;
        }
        forget();
        boolean made = created;
        created = false;
        Path root = event.getServer().getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
        if (root.getFileName() == null || !root.getFileName().toString().equals(LEVEL)) {
            return;
        }
        Path marker = root.resolve(MARKER);
        markerFile = marker;
        if (made) {
            if (write(marker, new Properties())) {
                fresh = true;
            }
        }
        ours = Files.exists(marker);
        if (!ours) {
            LOGGER.warn("[showroom] a level named {} that this code did not make: nothing is built in it", LEVEL);
        }
    }

    /** Before the first tick: the client has not joined yet, so every chunk it gets is the built one. */
    @SubscribeEvent
    public static void started(ServerStartedEvent event) {
        if (!ON || !fresh) {
            return;
        }
        fresh = false;
        build(event.getServer());
    }

    @SubscribeEvent
    public static void joined(PlayerEvent.PlayerLoggedInEvent event) {
        if (!ON || !ours || landing == null || !(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        // The level was made for this launch: its first player is put where the base is seen.
        landing.put(player, player.serverLevel().getServer().overworld());
        landing = null;
        NEWS.forEach(line -> player.sendSystemMessage(Component.literal(line)));
        NEWS.clear();
    }

    @SubscribeEvent
    public static void stopping(ServerStoppingEvent event) {
        if (ON) {
            forget();
        }
    }

    /** The mods area's last step, once its chunks tick: then nothing more is looked at. */
    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        ShowroomMods mods = unfinished;
        if (!ON || mods == null) {
            return;
        }
        if (BenchStations.notTicking(event.getServer().overworld(), unfinishedChunks) != null) {
            finishIn = FINISH_AFTER;
            return;
        }
        if (--finishIn > 0) {
            return;
        }
        unfinished = null;
        unfinishedChunks = List.of();
        try {
            mods.finish();
            LOGGER.info("[showroom] the mods area is finished");
        } catch (RuntimeException thrown) {
            LOGGER.error("[showroom] NOT_RUN the mods area could not be finished", thrown);
            event.getServer().getPlayerList().broadcastSystemMessage(
                    Component.literal("showroom: the mods area could not be finished: " + thrown.getMessage()), false);
        }
    }

    private static void forget() {
        unfinished = null;
        unfinishedChunks = List.of();
        ours = false;
        fresh = false;
        markerFile = null;
        NEWS.clear();
        landing = null;
    }

    // ------------------------------------------------------------------ the build

    /**
     * Flattens the ground south of the spawn and builds the base on it, finds the nearest chunk
     * with a heat pocket, cuts the tap's room at the bottom of the world in it, builds the tap and
     * a ladder up to the ground, and builds the mods area south of the base.
     */
    private static void build(MinecraftServer server) {
        ServerLevel level = server.overworld();
        long started = System.nanoTime();
        ShowroomStations.Base base = new ShowroomStations.Base();
        ShowroomStations.Tap tap = new ShowroomStations.Tap(base);
        BlockPos spawn = level.getSharedSpawnPos();
        Vec3i baseSize = base.claim();
        int left = spawn.getX() - baseSize.getX() / 2;
        int front = spawn.getZ() + FRONT;
        Area baseArea = Area.of(new BlockPos(left, 0, front), baseSize);
        ShowroomPlants plants = new ShowroomPlants(base);
        Area plantsArea = Area.of(ShowroomPlants.originBeside(new BlockPos(left, 0, front), baseSize), plants.claim());
        ShowroomMods mods = new ShowroomMods(base);
        String modsMissing = mods.unavailable();
        Area modsArea = Area.of(ShowroomMods.originBeside(new BlockPos(left, 0, front), baseSize), mods.claim());
        ShowroomWorld world = new ShowroomWorld(base);
        Area worldArea = Area.of(ShowroomWorld.originBeside(new BlockPos(left, 0, front)), world.claim());
        ShowroomStores stores = new ShowroomStores(base);
        Area storesArea = Area.of(ShowroomStores.originBeside(new BlockPos(left, 0, front), baseSize), stores.claim());
        Area withPlants = baseArea.with(plantsArea.minX(), plantsArea.minZ()).with(plantsArea.maxX(), plantsArea.maxZ())
                .with(worldArea.minX(), worldArea.minZ()).with(worldArea.maxX(), worldArea.maxZ())
                .with(storesArea.minX(), storesArea.minZ()).with(storesArea.maxX(), storesArea.maxZ());
        Area built = modsMissing != null ? withPlants
                : withPlants.with(modsArea.minX(), modsArea.minZ()).with(modsArea.maxX(), modsArea.maxZ());

        int bottom = level.getMinBuildHeight() + 3;
        ChunkPos pocket = pocket(level, built, spawn);
        BlockPos tapOrigin = pocket == null ? null : ShowroomStations.tapOrigin(pocket, bottom);
        Area ground = built.with(spawn.getX(), spawn.getZ());
        if (tapOrigin != null) {
            BlockPos shaft = shaftColumn(tapOrigin);
            ground = ground.with(shaft.getX(), shaft.getZ());
        }
        ground = ground.grown(BORDER);
        Set<ChunkPos> changedChunks = chunks(ground.grown(RING));
        load(level, ground.grown(RING));
        int floor = measure(level, ground);
        long changed = flatten(level, ground, floor);
        level.setDefaultSpawnPos(new BlockPos(spawn.getX(), floor + 1, spawn.getZ()), 0);
        landing = new Place(spawn.getX() + 0.5, floor + 1, spawn.getZ() + 0.5, 0, 15, false);

        Properties places = new Properties();
        BlockPos baseOrigin = new BlockPos(left, floor - 1, front);
        try {
            base.build(level, baseOrigin);
            BlockPos view = baseOrigin.offset(base.viewpoint());
            places.setProperty(BASE, new Place(view.getX() + 0.5, view.getY(), view.getZ() + 0.5, 0, 30, true).write());
            NEWS.add("showroom: the base stands ten blocks south of you, every machine of the mod on one pad network"
                    + " called " + ShowroomStations.NETWORK + "; nothing feeds it but its chests.");
        } catch (RuntimeException thrown) {
            LOGGER.error("[showroom] NOT_RUN the base could not be built", thrown);
            NEWS.add("showroom: the base could not be built: " + thrown.getMessage());
        }

        if (tapOrigin == null) {
            LOGGER.error("[showroom] NOT_RUN no chunk within {} of the base has a heat pocket: no Geothermal Tap", SEARCH);
            NEWS.add("showroom: no chunk near the base has a heat pocket, so the Geothermal Tap is not built.");
        } else if (base.network() == null) {
            NEWS.add("showroom: the Geothermal Tap is not built either: it sends its power to the base's network.");
        } else {
            Area room = Area.of(tapOrigin, tap.claim()).grown(2);
            changedChunks.addAll(chunks(room));
            load(level, room);
            carve(level, tapOrigin, tap.claim());
            try {
                tap.build(level, tapOrigin);
                BlockPos view = tapOrigin.offset(tap.viewpoint());
                places.setProperty(TAP, new Place(view.getX() + 0.5, view.getY(), view.getZ() + 0.5, 180, 20, false).write());
                BlockPos shaft = shaftColumn(tapOrigin);
                shaft(level, tapOrigin, tap.claim(), floor);
                NEWS.add(String.format(Locale.ROOT, "showroom: the Geothermal Tap is at the bottom of the world, down the"
                        + " ladder at %d %d (/showroom go tap).", shaft.getX(), shaft.getZ()));
            } catch (RuntimeException thrown) {
                LOGGER.error("[showroom] NOT_RUN the Geothermal Tap could not be built", thrown);
                NEWS.add("showroom: the Geothermal Tap could not be built: " + thrown.getMessage());
            }
        }
        if (base.network() == null) {
            NEWS.add("showroom: the plants are not built either: they run on the base's power.");
        } else {
            BlockPos plantsOrigin = ShowroomPlants.originBeside(baseOrigin, baseSize);
            try {
                plants.build(level, plantsOrigin);
                BlockPos view = plantsOrigin.offset(plants.viewpoint());
                places.setProperty(PLANTS, new Place(view.getX() + 0.5, view.getY(), view.getZ() + 0.5, 180, 30, true).write());
                NEWS.add("showroom: the five plants stand south-east of the base, the Growth Chamber, the Drilling Rig and the"
                        + " Particle Collider among them (/showroom go plants).");
            } catch (RuntimeException thrown) {
                LOGGER.error("[showroom] NOT_RUN the plants could not be built", thrown);
                NEWS.add("showroom: the plants could not be built: " + thrown.getMessage());
            }
        }
        if (base.network() == null) {
            NEWS.add("showroom: the machines that work an area are not built either: they stand on the base's network.");
        } else {
            BlockPos worldOrigin = ShowroomWorld.originBeside(baseOrigin);
            try {
                world.build(level, worldOrigin);
                BlockPos view = worldOrigin.offset(world.viewpoint());
                places.setProperty(WORLD, new Place(view.getX() + 0.5, view.getY(), view.getZ() + 0.5, 0, 30, true).write());
                NEWS.add("showroom: the Block Shifter, the Harvester and the Arc Pylon stand west of the base (/showroom go world);"
                        + " the Pump is among the plants.");
            } catch (RuntimeException thrown) {
                LOGGER.error("[showroom] NOT_RUN the machines that work an area could not be built", thrown);
                NEWS.add("showroom: the machines that work an area could not be built: " + thrown.getMessage());
            }
        }
        if (base.network() == null) {
            NEWS.add("showroom: the stores are not built either: they stand on the base's network.");
        } else {
            BlockPos storesOrigin = ShowroomStores.originBeside(baseOrigin, baseSize);
            try {
                stores.build(level, storesOrigin);
                BlockPos view = storesOrigin.offset(stores.viewpoint());
                places.setProperty(STORES, new Place(view.getX() + 0.5, view.getY(), view.getZ() + 0.5, 0, 30, true).write());
                NEWS.add("showroom: the Flux Vault, the Stratum Tank and the Depot stand east of the base (/showroom go stores).");
            } catch (RuntimeException thrown) {
                LOGGER.error("[showroom] NOT_RUN the stores could not be built", thrown);
                NEWS.add("showroom: the stores could not be built: " + thrown.getMessage());
            }
        }
        if (modsMissing != null) {
            LOGGER.error("[showroom] NOT_RUN the mods area {}", modsMissing);
            NEWS.add("showroom: the other mods' rigs are not built: the area " + modsMissing + ".");
        } else if (base.network() == null) {
            NEWS.add("showroom: the other mods' rigs are not built either: they run on the base's network.");
        } else {
            BlockPos modsOrigin = ShowroomMods.originBeside(baseOrigin, baseSize);
            try {
                mods.build(level, modsOrigin);
                BlockPos view = modsOrigin.offset(mods.viewpoint());
                places.setProperty(MODS, new Place(view.getX() + 0.5, view.getY(), view.getZ() + 0.5, 180, 30, true).write());
                unfinished = mods;
                unfinishedChunks = List.copyOf(chunks(modsArea));
                finishIn = FINISH_AFTER;
                NEWS.add("showroom: the other mods' rigs stand south of the base, on its power and stock"
                        + " (/showroom go mods); a sign at each says what to look at.");
            } catch (RuntimeException thrown) {
                LOGGER.error("[showroom] NOT_RUN the mods area could not be built", thrown);
                NEWS.add("showroom: the other mods' rigs could not be built: " + thrown.getMessage());
            }
        }
        if (markerFile != null) {
            write(markerFile, places);
        }
        holdUntilLit(level, changedChunks, started);
        LOGGER.info("[showroom] built: base {} at {}, tap {} at {}, plants {}, world machines {}, stores {}, mods area {}; floor y {}, {} blocks of ground changed; {} ms",
                base.standing() ? "standing" : "NOT standing", baseOrigin.toShortString(),
                tap.standing() ? "standing" : "NOT standing", tapOrigin == null ? "-" : tapOrigin.toShortString(),
                plants.standing() ? "standing" : "NOT standing", world.standing() ? "standing" : "NOT standing",
                stores.standing() ? "standing" : "NOT standing", mods.standing() ? "standing" : "NOT standing", floor, changed, (System.nanoTime() - started) / 1_000_000);
    }

    /**
     * The chunk nearest the base whose heat pocket the tap can stand on, and whose ladder comes up
     * neither in the base nor on the spawn.
     */
    private static @Nullable ChunkPos pocket(ServerLevel level, Area base, BlockPos spawn) {
        int middleX = (base.minX() + base.maxX()) / 2;
        int middleZ = (base.minZ() + base.maxZ()) / 2;
        ChunkPos centre = new ChunkPos(new BlockPos(middleX, 0, middleZ));
        Area kept = base.grown(2).with(spawn.getX(), spawn.getZ());
        List<ChunkPos> candidates = new ArrayList<>();
        for (int dx = -SEARCH; dx <= SEARCH; dx++) {
            for (int dz = -SEARCH; dz <= SEARCH; dz++) {
                candidates.add(new ChunkPos(centre.x + dx, centre.z + dz));
            }
        }
        candidates.sort((one, two) -> Integer.compare(one.distanceSquared(centre), two.distanceSquared(centre)));
        for (ChunkPos chunk : candidates) {
            BlockPos shaft = shaftColumn(ShowroomStations.tapOrigin(chunk, 0));
            if (Math.abs(shaft.getX() - spawn.getX()) <= 1 && Math.abs(shaft.getZ() - spawn.getZ()) <= 1) {
                continue;
            }
            if (!kept.holds(shaft.getX(), shaft.getZ()) && ShowroomStations.hasPocket(level, chunk)) {
                return chunk;
            }
        }
        return null;
    }

    /** The ladder's column: on the walkway in front of the tap's room. */
    private static BlockPos shaftColumn(BlockPos tapOrigin) {
        return new BlockPos(tapOrigin.getX() + 1, tapOrigin.getY(), tapOrigin.getZ() - 1);
    }

    /** The floor: the middle height of the ground, never under the sea's surface nor far above it. */
    private static int measure(ServerLevel level, Area area) {
        List<Integer> tops = new ArrayList<>();
        for (int x = area.minX(); x <= area.maxX(); x += 4) {
            for (int z = area.minZ(); z <= area.maxZ(); z += 4) {
                tops.add(level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1);
            }
        }
        Collections.sort(tops);
        return Mth.clamp(tops.get(tops.size() / 2), level.getSeaLevel(), level.getSeaLevel() + HIGHEST_FLOOR);
    }

    /** Every chunk an area touches. */
    private static Set<ChunkPos> chunks(Area area) {
        Set<ChunkPos> chunks = new LinkedHashSet<>();
        for (int x = area.minX() >> 4; x <= area.maxX() >> 4; x++) {
            for (int z = area.minZ() >> 4; z <= area.maxZ() >> 4; z++) {
                chunks.add(new ChunkPos(x, z));
            }
        }
        return chunks;
    }

    /** Loads (and generates) every chunk an area touches. */
    private static void load(ServerLevel level, Area area) {
        chunks(area).forEach(chunk -> level.getChunk(chunk.x, chunk.z));
    }

    /**
     * Keeps every chunk the build changed loaded until the light engine has gone through the light
     * checks the build queued in it, and makes its first send to a client wait for that light (the
     * game's own {@code waitForLightBeforeSending}, what {@code /place} does). Unheld, a chunk
     * nobody stands in is let go a tick later and saved with the light it had before the build.
     */
    private static void holdUntilLit(ServerLevel level, Set<ChunkPos> chunks, long started) {
        ServerChunkCache cache = level.getChunkSource();
        List<CompletableFuture<?>> lit = new ArrayList<>();
        for (ChunkPos chunk : chunks) {
            cache.addRegionTicket(LIGHTING, chunk, 0, chunk);
            cache.chunkMap.waitForLightBeforeSending(chunk, 0);
            lit.add(cache.getLightEngine().waitForPendingTasks(chunk.x, chunk.z));
        }
        CompletableFuture.allOf(lit.toArray(CompletableFuture[]::new)).whenComplete((done, thrown) ->
                level.getServer().execute(() -> {
                    chunks.forEach(chunk -> cache.removeRegionTicket(LIGHTING, chunk, 0, chunk));
                    LOGGER.info("[showroom] the light of {} chunks worked out {} ms after the build began",
                            chunks.size(), (System.nanoTime() - started) / 1_000_000);
                }));
    }

    /**
     * Everything above the floor cleared, soil under it where there was none, grass on it; in a ring
     * round it every fluid from the soil up turned to stone, so no lake or river runs in.
     */
    private static long flatten(ServerLevel level, Area area, int floor) {
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        BlockState air = Blocks.AIR.defaultBlockState();
        long changed = 0;
        for (int x = area.minX(); x <= area.maxX(); x++) {
            for (int z = area.minZ(); z <= area.maxZ(); z++) {
                int top = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1;
                for (int y = top; y > floor; y--) {
                    at.set(x, y, z);
                    if (!level.getBlockState(at).isAir()) {
                        level.setBlock(at, air, QUIET);
                        changed++;
                    }
                }
                for (int y = floor - SOIL; y < floor; y++) {
                    at.set(x, y, z);
                    BlockState state = level.getBlockState(at);
                    if (!state.getFluidState().isEmpty() || !state.isCollisionShapeFullBlock(level, at)) {
                        level.setBlock(at, Blocks.DIRT.defaultBlockState(), QUIET);
                        changed++;
                    }
                }
                at.set(x, floor, z);
                level.setBlock(at, Blocks.GRASS_BLOCK.defaultBlockState(), QUIET);
                changed++;
            }
        }
        Area ring = area.grown(RING);
        for (int x = ring.minX(); x <= ring.maxX(); x++) {
            for (int z = ring.minZ(); z <= ring.maxZ(); z++) {
                if (area.holds(x, z)) {
                    continue;
                }
                int top = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1;
                for (int y = floor - SOIL; y <= top; y++) {
                    at.set(x, y, z);
                    if (!level.getFluidState(at).isEmpty()) {
                        level.setBlock(at, Blocks.STONE.defaultBlockState(), QUIET);
                        changed++;
                    }
                }
            }
        }
        // What a cleared chest or a broken crop dropped.
        level.getEntitiesOfClass(ItemEntity.class, new AABB(area.minX(), floor - SOIL, area.minZ(),
                area.maxX() + 1, level.getMaxBuildHeight(), area.maxZ() + 1)).forEach(Entity::discard);
        return changed;
    }

    /**
     * The tap's room: a walkway round its box, deepslate walls, floor and ceiling (whatever lava or
     * water the deep holds stays outside them), glowstone in the ceiling every fourth block so
     * nothing spawns in it.
     */
    private static void carve(ServerLevel level, BlockPos origin, Vec3i claim) {
        int floorY = origin.getY() + 1;
        int top = floorY + claim.getY() + 1;
        int ceiling = top + 1;
        int x0 = origin.getX() - 2;
        int x1 = origin.getX() + claim.getX() + 1;
        int z0 = origin.getZ() - 2;
        int z1 = origin.getZ() + claim.getZ() + 1;
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                boolean wall = x == x0 || x == x1 || z == z0 || z == z1;
                level.setBlock(at.set(x, floorY, z), Blocks.POLISHED_DEEPSLATE.defaultBlockState(), QUIET);
                for (int y = floorY + 1; y <= top; y++) {
                    level.setBlock(at.set(x, y, z), wall ? Blocks.DEEPSLATE_BRICKS.defaultBlockState()
                            : Blocks.AIR.defaultBlockState(), QUIET);
                }
                boolean lamp = !wall && Math.floorMod(x - origin.getX(), 4) == 1 && Math.floorMod(z - origin.getZ(), 4) == 1;
                level.setBlock(at.set(x, ceiling, z), lamp ? Blocks.GLOWSTONE.defaultBlockState()
                        : Blocks.DEEPSLATE_TILES.defaultBlockState(), QUIET);
            }
        }
    }

    /** A ladder from the tap's walkway up to the ground, in a shaft of stone bricks. */
    private static void shaft(ServerLevel level, BlockPos origin, Vec3i claim, int floor) {
        BlockPos column = shaftColumn(origin);
        int x = column.getX();
        int z = column.getZ();
        int firstAir = origin.getY() + 2;
        int ceiling = origin.getY() + claim.getY() + 3;
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int y = ceiling; y <= floor; y++) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (dx != 0 || dz != 0) {
                        level.setBlock(at.set(x + dx, y, z + dz), Blocks.STONE_BRICKS.defaultBlockState(), QUIET);
                    }
                }
            }
        }
        // Each rung leans on the block north of it: the room's north wall below, the shaft above.
        BlockState rung = Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.SOUTH);
        for (int y = firstAir; y <= floor; y++) {
            level.setBlock(at.set(x, y, z), rung, QUIET);
        }
    }

    // ------------------------------------------------------------------ the command

    private static int go(CommandContext<CommandSourceStack> context, String name) throws CommandSyntaxException {
        CommandSourceStack source = context.getSource();
        ServerPlayer player = source.getPlayerOrException();
        if (!ours || markerFile == null) {
            source.sendFailure(Component.literal("showroom: this is not a world the showroom made"));
            return 0;
        }
        Place place = Place.read(read(markerFile).getProperty(name));
        if (place == null) {
            source.sendFailure(Component.literal("showroom: there is no " + name + " in this world; "
                    + String.join(" or ", PLACES)));
            return 0;
        }
        place.put(player, source.getServer().overworld());
        return 1;
    }

    // ------------------------------------------------------------------ the marker

    private static Properties read(Path file) {
        Properties read = new Properties();
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            read.load(reader);
        } catch (IOException thrown) {
            LOGGER.error("[showroom] {} cannot be read", file, thrown);
        }
        return read;
    }

    private static boolean write(Path file, Properties places) {
        try (Writer writer = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
            places.store(writer, "Made by Actual Generators' showroom (runClient -Pshowroom), deleted and made again on"
                    + " every launch; the places /showroom go goes to");
            return true;
        } catch (IOException thrown) {
            LOGGER.error("[showroom] NOT_RUN {} cannot be written", file, thrown);
            return false;
        }
    }
}
