package dev.symo.actualgenerators.bench;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.gametest.BenchStations;
import dev.symo.actualgenerators.gametest.ShowroomFactory;
import dev.symo.actualgenerators.gametest.ShowroomHole;
import dev.symo.actualgenerators.gametest.ShowroomMiner;
import dev.symo.actualgenerators.gametest.ShowroomStations;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.logging.LogUtils;
import dev.symo.actualgenerators.hole.BlackHoles;
import dev.symo.actualgenerators.registry.ModItems;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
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
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * The showroom: {@code ./gradlew runClient -Pshowroom} makes a normal world of its own on every
 * launch ({@link ShowroomClient} deletes the last one and makes it again from the same seed) with
 * a base in it where every machine of the mod stands and runs as a player's base runs: fed from
 * chests and emptied into one through ONE pad network, every multiblock with a hatch of every
 * kind it takes ({@link ShowroomStations.Base}), and the Geothermal Tap in a room at the bottom
 * of the world on a chunk's heat pocket, its power on the same network
 * ({@link ShowroomStations.Tap}). Round the base stand the other sites, each on a place of its own
 * ({@link ShowroomStations#sites}): the five plants, the machines that work an area, the three
 * stores and the other mods' rigs on the base's power, the chunk miner that a lever starts
 * ({@link ShowroomMiner}), the ring that makes a black hole of itself and is laid anew at the push of a button
 * ({@link ShowroomHole}), and south of all of them the Factory
 * ({@link ShowroomFactory}), a second base in five halls that feed each other, with a path to it.
 * The gametest {@code theShowroomRunsOnItsOwn} builds the same sites and sees every machine work
 * with nothing of ours helping; {@code theShowroomsModsRunOnTheirOwn} ({@code -Pcompat}) builds
 * those that need other mods as well.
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
 * <p>Cost: nothing a tick of its own once the sites with a last step are finished; the machines
 * cost what they cost in any base. Until then, a look a tick at whether the few chunks of each of
 * the three tick, which they do once the player is near, and five ticks later its last step
 * ({@link BenchStations.Station#finish}). Once a launch the ground is flattened (every column of the
 * area cleared down to the floor, some 54,000 of them) and the tap's room cut, a few seconds of the
 * "loading" screen.
 */
@EventBusSubscriber(modid = ActualGenerators.MODID)
public final class Showroom {
    /** Set by the {@code -Pshowroom} client run in build.gradle. */
    public static final String SWITCH = "actualgenerators.showroom";
    public static final boolean ON = Boolean.getBoolean(SWITCH) && !FMLEnvironment.production;
    /** Set by {@code -Pshowroom=frames}: the frames of every place are counted by themselves, and the client closes. */
    static final boolean FRAMES = ON && Boolean.getBoolean(SWITCH + ".frames");
    static final String LEVEL = "ag_showroom";
    /** A file in the level's directory that says this code made it, with the places {@code /showroom go} goes to. */
    static final String MARKER = "actualgenerators-showroom.marker";

    private static final String BASE = "base";
    private static final String TAP = "tap";
    /** Ticks the chunks of a site tick before its last step: what was built has ticked once. */
    private static final int FINISH_AFTER = 5;
    /** Ticks from the player's arrival to the first place that is measured by itself. */
    private static final int BEFORE_FRAMES = 200;
    /** From the spawn to the base's front. */
    private static final int FRONT = 10;
    /** How far from the base the tap's chunk is looked for, in chunks. */
    private static final int SEARCH = 8;
    /** Flattened ground round the base, and the ring beyond it where no fluid is left standing. */
    private static final int BORDER = 6;
    private static final int RING = 3;
    /** One stone of the path in so many is a lamp. */
    private static final int PATH_LAMPS = 11;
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
    /** Every place is measured: the client's half closes the game. */
    static volatile boolean measured;

    /** Who the frames are counted for by themselves, and the ticks until then. */
    private static @Nullable UUID measures;
    private static int untilFrames;
    private static boolean ours;
    private static boolean fresh;
    private static @Nullable Path markerFile;
    /** Said to the first player who joins: what stands, where, and what could not be built. */
    private static final List<String> NEWS = new ArrayList<>();
    private static @Nullable Place landing;
    /** The sites that have a last step, built and waiting for it. */
    private static final List<Unfinished> UNFINISHED = new ArrayList<>();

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

        Area moved(int x, int z) {
            return new Area(minX + x, minZ + z, maxX + x, maxZ + z);
        }

        boolean holds(int x, int z) {
            return x >= minX && x <= maxX && z >= minZ && z <= maxZ;
        }

        boolean meets(Area other) {
            return minX <= other.maxX && maxX >= other.minX && minZ <= other.maxZ && maxZ >= other.minZ;
        }
    }

    /** The path's legs, from the base's corner: along its front, between it and the stores, between the mods area and the plants. */
    private static final List<Area> PATH = List.of(new Area(20, -5, 42, -4), new Area(41, -3, 42, 22), new Area(28, 21, 40, 22),
            new Area(28, 23, 30, 61));

    /** A site waiting for its last step: its chunks, and the ticks they still have to tick. */
    private static final class Unfinished {
        private final ShowroomStations.Site site;
        private final List<ChunkPos> chunks;
        private int in = FINISH_AFTER;

        private Unfinished(ShowroomStations.Site site, List<ChunkPos> chunks) {
            this.site = site;
            this.chunks = chunks;
        }

        /** Counts a tick of its chunks; whether it is done with, for better or worse. */
        private boolean tick(MinecraftServer server) {
            if (BenchStations.notTicking(server.overworld(), chunks) != null) {
                in = FINISH_AFTER;
                return false;
            }
            if (--in > 0) {
                return false;
            }
            try {
                site.station().finish();
                LOGGER.info("[showroom] finished: {}", site.name());
            } catch (RuntimeException thrown) {
                LOGGER.error("[showroom] NOT_RUN {} could not be finished", site.name(), thrown);
                server.getPlayerList().broadcastSystemMessage(Component.literal(
                        "showroom: " + site.name() + " could not be finished: " + thrown.getMessage()), false);
            }
            return true;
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

        ShowroomFrames.Stop stop(String name) {
            return new ShowroomFrames.Stop(name, x, y, z, yaw, pitch);
        }
    }

    // ------------------------------------------------------------------ the events

    @SubscribeEvent
    public static void commands(RegisterCommandsEvent event) {
        if (!ON) {
            return;
        }
        event.getDispatcher().register(command());
    }

    /** {@code /showroom}, all of it. */
    public static LiteralArgumentBuilder<CommandSourceStack> command() {
        return Commands.literal("showroom")
                .requires(source -> source.hasPermission(2))
                .then(Commands.literal("go").then(Commands.argument("place", StringArgumentType.word())
                        .suggests((context, builder) -> SharedSuggestionProvider.suggest(places(), builder))
                        .executes(context -> go(context, StringArgumentType.getString(context, "place")))))
                .then(Commands.literal("hole").executes(Showroom::hole))
                .then(Commands.literal("rebuild").executes(Showroom::rebuild))
                .then(Commands.literal("frames").executes(Showroom::frames));
    }

    /**
     * The ring for a black hole once more, on its own ground. In the next tick: what asks for it may be the block with the button, which is laid
     * anew with everything else.
     */
    private static int rebuild(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        MinecraftServer server = source.getServer();
        Place place = ours && markerFile != null ? Place.read(read(markerFile).getProperty(ShowroomHole.PLACE)) : null;
        if (place == null) {
            source.sendFailure(Component.literal("showroom: no ring for a black hole stands in this world"));
            return 0;
        }
        server.tell(new TickTask(server.getTickCount() + 1, () -> {
            try {
                again(server.overworld(), new ShowroomHole().originFrom(BlockPos.containing(place.x(), place.y(), place.z())));
                server.getPlayerList().broadcastSystemMessage(Component.literal("showroom: the ring for a black hole stands again"), false);
            } catch (RuntimeException thrown) {
                LOGGER.error("[showroom] NOT_RUN the ring for a black hole could not be laid again", thrown);
                server.getPlayerList().broadcastSystemMessage(Component.literal(
                        "showroom: the ring for a black hole could not be laid again: " + thrown.getMessage()), false);
            }
        }));
        return 1;
    }

    /** Lays the ring for a black hole at the corner where one stood: what is left of that, its hole and what that ate of the ground are gone first. */
    public static ShowroomHole again(ServerLevel level, BlockPos origin) {
        ShowroomHole ring = new ShowroomHole();
        ring.build(level, origin);
        return ring;
    }

    private static final double HOLE_AHEAD = 24;

    /** A black hole where the player looks, with all it takes to catch it: how one begins without a collider that makes it. */
    private static int hole(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        ServerLevel level = player.serverLevel();
        Vec3 middle = BlockPos.containing(player.getEyePosition().add(player.getLookAngle().scale(HOLE_AHEAD))).getCenter();
        Component no = BlackHoles.mayOpen(level, middle, player.getUUID());
        if (no != null) {
            context.getSource().sendFailure(no);
            return 0;
        }
        for (ItemStack tool : List.of(ModItems.CONTAINMENT_CELL.toStack(), ModItems.SLINGSHOT.toStack(), ModItems.COMPOUND_PEBBLE.toStack(64))) {
            player.getInventory().placeItemBackInInventory(tool);
        }
        BlackHoles.born(level, middle, new BoundingBox(BlockPos.containing(middle)), player.getUUID());
        return 1;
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
        ServerLevel level = event.getServer().overworld();
        BlockPos spawn = level.getSharedSpawnPos();
        level.setDefaultSpawnPos(new BlockPos(spawn.getX(), build(level, spawn, level.getMinBuildHeight()).floor() + 1, spawn.getZ()), 0);
    }

    /**
     * The build as a launch does it, for the gametest that wants every site to stand; the test takes the stations down
     * again. The floor lies no lower than {@code lowest}: a flat world has no ground for a site that digs.
     */
    public static Laid lay(ServerLevel level, BlockPos spawn, int lowest) {
        Laid laid = build(level, spawn, lowest);
        // A site that digs one chunk of the world lies nearer to the base or further off, wherever the spawn is in its chunk.
        BlockPos origin = laid.base().origin();
        for (int x = 0; origin != null && x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                for (String crossing : crossings(laid.base(), laid.sites(), origin.offset(x, 0, z))) {
                    if (!laid.missing().contains(crossing)) {
                        laid.missing().add(crossing);
                    }
                }
            }
        }
        forget();
        return laid;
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
        if (FRAMES) {
            measures = player.getUUID();
            untilFrames = BEFORE_FRAMES;
        }
    }

    @SubscribeEvent
    public static void stopping(ServerStoppingEvent event) {
        if (ON) {
            forget();
        }
    }

    /** The last step of the sites that wait for it, once their chunks tick, and the frames a player asked for: else nothing is looked at. */
    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        if (!ON) {
            return;
        }
        UNFINISHED.removeIf(waiting -> waiting.tick(event.getServer()));
        // A build of ours may stand where nothing ticks yet, and only waits for its ore.
        if (measures != null && UNFINISHED.stream().noneMatch(waiting -> waiting.site.amongMods()) && --untilFrames <= 0) {
            ServerPlayer player = event.getServer().getPlayerList().getPlayer(measures);
            measures = null;
            if (player != null) {
                frames(player, () -> measured = true);
            }
        }
        ShowroomFrames.tick(event.getServer());
    }

    private static void forget() {
        UNFINISHED.clear();
        ShowroomFrames.forget();
        ours = false;
        fresh = false;
        markerFile = null;
        NEWS.clear();
        landing = null;
        measures = null;
    }

    // ------------------------------------------------------------------ the build

    /** What a build laid, what of it does not stand and why, the y of the ground it was laid on, and the room over that ground. */
    public record Laid(ShowroomStations.Base base, ShowroomStations.Tap tap, List<ShowroomStations.Site> sites,
                       List<String> missing, int floor, AABB room) {
    }

    /**
     * Flattens the ground south of the spawn and builds the base on it, finds the nearest chunk
     * with a heat pocket, cuts the tap's room at the bottom of the world in it, builds the tap and
     * a ladder up to the ground, then every other site and the path to the Factory.
     */
    private static Laid build(ServerLevel level, BlockPos spawn, int lowest) {
        long started = System.nanoTime();
        ShowroomStations.Base base = new ShowroomStations.Base();
        ShowroomStations.Tap tap = new ShowroomStations.Tap(base);
        List<ShowroomStations.Site> sites = ShowroomStations.sites(base, new ShowroomFactory());
        Vec3i baseSize = base.claim();
        int left = spawn.getX() - baseSize.getX() / 2;
        int front = spawn.getZ() + FRONT;
        BlockPos baseColumn = new BlockPos(left, 0, front);
        Area built = Area.of(baseColumn, baseSize);
        for (ShowroomStations.Site site : sites) {
            if (site.station().unavailable() == null) {
                Area area = areaOf(site, baseColumn);
                built = built.with(area.minX(), area.minZ()).with(area.maxX(), area.maxZ());
            }
        }

        int bottom = level.getMinBuildHeight() + 3;
        List<Area> dug = sites.stream().filter(site -> site.station().digs()).map(site -> areaOf(site, baseColumn)).toList();
        ChunkPos pocket = pocket(level, Area.of(baseColumn, baseSize), built, dug, tap.claim(), spawn);
        BlockPos tapOrigin = pocket == null ? null : ShowroomStations.tapOrigin(pocket, bottom);
        Area ground = built.with(spawn.getX(), spawn.getZ());
        if (tapOrigin != null) {
            BlockPos shaft = shaftColumn(tapOrigin);
            ground = ground.with(shaft.getX(), shaft.getZ());
        }
        ground = ground.grown(BORDER);
        Set<ChunkPos> changedChunks = chunks(ground.grown(RING));
        load(level, ground.grown(RING));
        int floor = Math.max(measure(level, ground), lowest);
        long changed = flatten(level, ground, floor);
        landing = new Place(spawn.getX() + 0.5, floor + 1, spawn.getZ() + 0.5, 0, 15, false);

        Properties places = new Properties();
        BlockPos baseOrigin = new BlockPos(left, floor - 1, front);
        List<String> missing = new ArrayList<>(crossings(base, sites, baseOrigin));
        if (tapOrigin != null && dug.stream().anyMatch(tapRoom(tapOrigin, tap.claim())::meets)) {
            missing.add("the Geothermal Tap's room lies under a site that digs");
        }
        try {
            base.build(level, baseOrigin);
            BlockPos view = baseOrigin.offset(base.viewpoint());
            places.setProperty(BASE, new Place(view.getX() + 0.5, view.getY(), view.getZ() + 0.5, 0, 30, true).write());
            NEWS.add("showroom: the base stands ten blocks south of you, every machine of the mod on one pad network"
                    + " called " + ShowroomStations.NETWORK + "; nothing feeds it but its chests.");
        } catch (RuntimeException thrown) {
            LOGGER.error("[showroom] NOT_RUN the base could not be built", thrown);
            NEWS.add("showroom: the base could not be built: " + thrown.getMessage());
            missing.add("the base: " + thrown.getMessage());
        }

        if (tapOrigin == null) {
            LOGGER.error("[showroom] NOT_RUN no chunk within {} of the base has a heat pocket: no Geothermal Tap", SEARCH);
            NEWS.add("showroom: no chunk near the base has a heat pocket, so the Geothermal Tap is not built.");
            missing.add("the Geothermal Tap: no heat pocket");
        } else if (base.network() == null) {
            NEWS.add("showroom: the Geothermal Tap is not built either: it sends its power to the base's network.");
        } else {
            Area room = tapRoom(tapOrigin, tap.claim());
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
                missing.add("the Geothermal Tap: " + thrown.getMessage());
            }
        }
        List<String> notBuilt = new ArrayList<>();
        for (ShowroomStations.Site site : sites) {
            String why = base.network() == null ? "it needs the base" : site.station().unavailable();
            if (why == null) {
                why = put(level, site, baseOrigin, places);
            }
            if (why != null) {
                LOGGER.error("[showroom] NOT_RUN {} is not built: {}", site.name(), why);
                NEWS.add("showroom: " + site.name() + " could not be built: " + why);
                notBuilt.add(site.place());
                missing.add(site.name() + ": " + why);
            }
        }
        path(level, baseOrigin);
        NEWS.add("showroom: the Factory south of everything is a whole base in five halls that feed each other; follow the grey"
                + " path, or /showroom go warehouse, ore, farm, workshop or power.");
        if (markerFile != null) {
            write(markerFile, places);
        }
        holdUntilLit(level, changedChunks, started);
        LOGGER.info("[showroom] built: base {} at {}, tap {} at {}, {} of {} other sites{}; floor y {}, {} blocks of ground changed; {} ms",
                base.standing() ? "standing" : "NOT standing", baseOrigin.toShortString(),
                tap.standing() ? "standing" : "NOT standing", tapOrigin == null ? "-" : tapOrigin.toShortString(),
                sites.size() - notBuilt.size(), sites.size(), notBuilt.isEmpty() ? "" : ", NOT standing: " + String.join(", ", notBuilt),
                floor, changed, (System.nanoTime() - started) / 1_000_000);
        return new Laid(base, tap, sites, missing, floor, room(level, ground, floor));
    }

    /** Every two sites that want one column, and every stone of the path that would lie in a site. */
    private static List<String> crossings(ShowroomStations.Base base, List<ShowroomStations.Site> sites, BlockPos baseOrigin) {
        Map<String, Area> areas = new LinkedHashMap<>();
        areas.put("the base", Area.of(baseOrigin, base.claim()));
        sites.forEach(site -> areas.put(site.name(), areaOf(site, baseOrigin)));
        List<String> crossings = new ArrayList<>();
        List<String> names = List.copyOf(areas.keySet());
        for (int one = 0; one < names.size(); one++) {
            Area area = areas.get(names.get(one));
            for (String other : names.subList(one + 1, names.size())) {
                if (area.meets(areas.get(other))) {
                    crossings.add(names.get(one) + " and " + other + " stand on one piece of ground");
                }
            }
            if (PATH.stream().anyMatch(leg -> leg.moved(baseOrigin.getX(), baseOrigin.getZ()).meets(area))) {
                crossings.add("the path runs through " + names.get(one));
            }
        }
        crossings.forEach(crossing -> LOGGER.error("[showroom] {}", crossing));
        return crossings;
    }

    private static Area areaOf(ShowroomStations.Site site, BlockPos baseOrigin) {
        return Area.of(site.beside().apply(baseOrigin), site.station().claim());
    }

    /** Builds a site, says so and keeps its place for the command; hands back why it could not be built, or null. */
    private static @Nullable String put(ServerLevel level, ShowroomStations.Site site, BlockPos baseOrigin, Properties places) {
        BlockPos origin = site.beside().apply(baseOrigin);
        try {
            site.station().build(level, origin);
        } catch (RuntimeException thrown) {
            LOGGER.error("[showroom] {} threw", site.name(), thrown);
            return thrown.getMessage();
        }
        BlockPos view = origin.offset(site.station().viewpoint());
        places.setProperty(site.place(), new Place(view.getX() + 0.5, view.getY(), view.getZ() + 0.5, site.yaw(),
                site.station().viewPitch(), true).write());
        if (site.news() != null) {
            NEWS.add("showroom: " + site.news() + " (/showroom go " + site.place() + ").");
        }
        if (site.station().finishes()) {
            UNFINISHED.add(new Unfinished(site, List.copyOf(chunks(areaOf(site, baseOrigin)))));
        }
        return null;
    }

    /**
     * From where the player lands along the base's front, between the base and the stores, and between
     * the mods area and the plants to the Factory's first street; a sign where it begins.
     */
    private static void path(ServerLevel level, BlockPos baseOrigin) {
        int stone = 0;
        for (Area leg : PATH) {
            for (int x = leg.minX(); x <= leg.maxX(); x++) {
                for (int z = leg.minZ(); z <= leg.maxZ(); z++) {
                    level.setBlock(baseOrigin.offset(x, 1, z), (stone++ % PATH_LAMPS == 0 ? Blocks.SEA_LANTERN
                            : Blocks.POLISHED_ANDESITE).defaultBlockState(), QUIET);
                }
            }
        }
        ShowroomStations.sign(level, baseOrigin.offset(20, 2, -3), 8, "The Factory:", "a whole base", "where all works", "together. Follow");
    }

    /**
     * The chunk nearest the base whose heat pocket the tap can stand on, and whose ladder comes up
     * neither among the sites nor on the spawn; never one whose room would lie under a site that digs.
     */
    private static @Nullable ChunkPos pocket(ServerLevel level, Area base, Area built, List<Area> dug, Vec3i tap, BlockPos spawn) {
        int middleX = (base.minX() + base.maxX()) / 2;
        int middleZ = (base.minZ() + base.maxZ()) / 2;
        ChunkPos centre = new ChunkPos(new BlockPos(middleX, 0, middleZ));
        Area kept = built.grown(2).with(spawn.getX(), spawn.getZ());
        List<ChunkPos> candidates = new ArrayList<>();
        for (int dx = -SEARCH; dx <= SEARCH; dx++) {
            for (int dz = -SEARCH; dz <= SEARCH; dz++) {
                candidates.add(new ChunkPos(centre.x + dx, centre.z + dz));
            }
        }
        candidates.sort((one, two) -> Integer.compare(one.distanceSquared(centre), two.distanceSquared(centre)));
        for (ChunkPos chunk : candidates) {
            BlockPos origin = ShowroomStations.tapOrigin(chunk, 0);
            BlockPos shaft = shaftColumn(origin);
            if (dug.stream().anyMatch(tapRoom(origin, tap)::meets)) {
                continue;
            }
            if (Math.abs(shaft.getX() - spawn.getX()) <= 1 && Math.abs(shaft.getZ() - spawn.getZ()) <= 1) {
                continue;
            }
            if (!kept.holds(shaft.getX(), shaft.getZ()) && ShowroomStations.hasPocket(level, chunk)) {
                return chunk;
            }
        }
        return null;
    }

    /** The ground the tap's room lies under, its walls in. */
    private static Area tapRoom(BlockPos tapOrigin, Vec3i claim) {
        return Area.of(tapOrigin, claim).grown(2);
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
        // The animals the world was made with, which stand where a block is to be placed by hand, and
        // what a cleared chest or a broken crop dropped.
        level.getEntities((Entity) null, room(level, area, floor), entity -> !(entity instanceof Player)).forEach(Entity::discard);
        return changed;
    }

    /** Everything over the ground, from the soil up. */
    private static AABB room(ServerLevel level, Area area, int floor) {
        return new AABB(area.minX(), floor - SOIL, area.minZ(), area.maxX() + 1, level.getMaxBuildHeight(), area.maxZ() + 1);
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

    /** The places there are in this world, as the build wrote them down. */
    private static List<String> places() {
        return markerFile == null ? List.of() : read(markerFile).stringPropertyNames().stream().sorted().toList();
    }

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
                    + String.join(" or ", places())));
            return 0;
        }
        place.put(player, source.getServer().overworld());
        ShowroomFrames.at(player, place.stop(name));
        return 1;
    }

    /** Goes to every place in turn and says how many frames a second are drawn there. */
    private static int frames(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        CommandSourceStack source = context.getSource();
        ServerPlayer player = source.getPlayerOrException();
        if (!ours || markerFile == null) {
            source.sendFailure(Component.literal("showroom: this is not a world the showroom made"));
            return 0;
        }
        return frames(player, () -> {
        });
    }

    private static int frames(ServerPlayer player, Runnable then) {
        Properties written = read(markerFile);
        Map<String, Place> stops = new TreeMap<>();
        for (String name : written.stringPropertyNames()) {
            Place place = Place.read(written.getProperty(name));
            if (place != null) {
                stops.put(name, place);
            }
        }
        player.sendSystemMessage(Component.literal(String.format(Locale.ROOT, "showroom: %d places, %d seconds. Leave the mouse and the keys alone.",
                stops.size(), stops.size() * (ShowroomFrames.SETTLE + ShowroomFrames.MEASURE) / 20)));
        ShowroomFrames.everywhere(player, stops.entrySet().stream().map(stop -> stop.getValue().stop(stop.getKey())).toList(),
                (who, name) -> stops.get(name).put(who, who.getServer().overworld()), then);
        return stops.size();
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
