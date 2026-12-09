package dev.symo.actualgenerators.bench;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.logging.LogUtils;
import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.client.SparkAutoProfiler;
import dev.symo.actualgenerators.gametest.BenchStations;
import dev.symo.actualgenerators.gametest.BenchStations.Station;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * The bench world: {@code ./gradlew runClient -Pbench} opens a flat world made for the run, builds
 * the stations of {@link BenchStations} in it one after another, flies the player to a fixed
 * place in front of each and times four hundred ticks of the server and every frame drawn
 * meanwhile. One {@code [bench]} row a phase, in the log and in {@code bench/world-<stamp>.txt}
 * under the game directory. Afterwards the stations stand and the player is free.
 *
 * <p>Dev only, three times over: nothing here does anything without the system property the
 * Gradle run sets, nothing in a production environment, and the package is not in the released
 * jar. It builds without asking any permission, which is why it builds only in a level it made
 * itself and marked ({@link #MARKER}); in any other world its commands refuse.
 *
 * <p>The server's time for a tick is taken from the end of this class's handler of
 * {@code ServerTickEvent.Pre}, which runs first, to its handler of {@code ServerTickEvent.Post},
 * which runs last. The station's upkeep runs before that clock starts. What the server does
 * between two ticks is outside it; the pipe benchmark times from tick to tick and includes that.
 */
@EventBusSubscriber(modid = ActualGenerators.MODID)
public final class BenchWorld {
    /** Set by the {@code -Pbench} client run in build.gradle. */
    public static final String SWITCH = "actualgenerators.benchworld";
    public static final boolean ON = Boolean.getBoolean(SWITCH) && !FMLEnvironment.production;
    static final String LEVEL = "ag_bench";
    /** A file in the level's directory that says this code made it. */
    static final String MARKER = "actualgenerators-bench.marker";
    static final long SEED = 20261208L;

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH.mm.ss");
    /** Blocks between two stops: further than a player sees or simulates, so one stop is alone. */
    private static final int APART = 512;
    /** Ticks of one measurement. */
    private static final int WINDOW = 400;
    /** Ticks a stop's chunks get to arrive before it is given up. */
    private static final int TRAVEL_LIMIT = 600;
    /** Ticks between the chunks being there and the build: the client draws what it was sent first. */
    private static final int LANDING = 100;
    /** Ticks between the player landing in the world and the tour. */
    private static final int START_DELAY = 100;
    /** How near a player has to be for the stop last visited to be kept running. */
    private static final int NEAR = 128;

    private static List<Station> stops = List.of();
    /** Whether the running server's level is one this code made. */
    private static boolean ours;
    /** Whether it was made for this very start, which is when the tour starts by itself. */
    private static boolean fresh;
    private static @Nullable Run run;
    private static @Nullable Station tended;
    private static List<ChunkPos> tendedChunks = List.of();
    private static int startIn = -1;
    private static @Nullable UUID starter;
    private static boolean timing;
    private static long tickStarted;
    private static final long[] SAMPLES = new long[WINDOW];
    private static int sampled;

    private BenchWorld() {
    }

    private enum Stage { LEAVE, TRAVEL, LAND, SETTLE, MEASURE }

    /** One order: a route of stops, measured or only visited. */
    private static final class Run {
        final UUID player;
        final List<Station> route;
        final boolean measure;
        final @Nullable Path file;
        boolean unwritten;
        int at;
        Stage stage = Stage.LEAVE;
        int wait;
        int phase;
        int rows;
        int ok;
        int invalid;
        int notRun;
        BlockPos origin = BlockPos.ZERO;
        List<ChunkPos> chunks = List.of();
        Vec3 spot = Vec3.ZERO;
        float yaw;
        float pitch;
        boolean moved;
        boolean hologram;

        Run(UUID player, List<Station> route, boolean measure, @Nullable Path file) {
            this.player = player;
            this.route = route;
            this.measure = measure;
            this.file = file;
        }

        /** A line of the run: into the log, and into the file when there is one. */
        void say(String line) {
            LOGGER.info(line);
            if (file == null || unwritten) {
                return;
            }
            try {
                Files.createDirectories(file.getParent());
                Files.writeString(file, line + System.lineSeparator(), StandardCharsets.UTF_8,
                        StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            } catch (IOException thrown) {
                unwritten = true;
                LOGGER.error("[bench] {} cannot be written; the rows are in the log only", file, thrown);
            }
        }
    }

    // ------------------------------------------------------------------ the events

    @SubscribeEvent
    public static void commands(RegisterCommandsEvent event) {
        if (!ON) {
            return;
        }
        event.getDispatcher().register(Commands.literal("bench")
                .requires(source -> source.hasPermission(2))
                .then(Commands.literal("tour").executes(context -> order(context, null, true)))
                .then(Commands.literal("run").then(stop().executes(context ->
                        order(context, StringArgumentType.getString(context, "stop"), true))))
                .then(Commands.literal("go").then(stop().executes(context ->
                        order(context, StringArgumentType.getString(context, "stop"), false))))
                .then(Commands.literal("stop").executes(BenchWorld::halt)));
    }

    private static RequiredArgumentBuilder<CommandSourceStack, String> stop() {
        return Commands.argument("stop", StringArgumentType.word()).suggests((context, builder) ->
                SharedSuggestionProvider.suggest(stops.stream().map(Station::name), builder));
    }

    @SubscribeEvent
    public static void starting(ServerAboutToStartEvent event) {
        if (!ON) {
            return;
        }
        MinecraftServer server = event.getServer();
        boolean made = BenchBridge.created;
        BenchBridge.created = false;
        ours = false;
        fresh = false;
        // The directory is what the client's half looks for and deletes, so the directory is the level.
        Path root = server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
        if (root.getFileName() == null || !root.getFileName().toString().equals(LEVEL)) {
            return;
        }
        Path marker = root.resolve(MARKER);
        if (made) {
            try {
                Files.writeString(marker, "Made by Actual Generators' bench world (runClient -Pbench)."
                        + " The next bench run deletes this level." + System.lineSeparator(), StandardCharsets.UTF_8);
                fresh = true;
            } catch (IOException thrown) {
                LOGGER.error("[bench] NOT_RUN the level could not be marked as the bench world's own ({})", marker, thrown);
            }
        }
        ours = Files.exists(marker);
        stops = ours ? BenchStations.all() : List.of();
        if (!ours) {
            LOGGER.warn("[bench] a level named {} that this code did not make: nothing is built in it", LEVEL);
        }
    }

    @SubscribeEvent
    public static void joined(PlayerEvent.PlayerLoggedInEvent event) {
        if (!ON || !fresh || !(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        // Once: the tour belongs to the start that made the level.
        fresh = false;
        starter = player.getUUID();
        startIn = START_DELAY;
    }

    @SubscribeEvent
    public static void stopping(ServerStoppingEvent event) {
        if (!ON) {
            return;
        }
        Run going = run;
        if (going != null) {
            finish(event.getServer(), going, "the world was left");
        }
        stops = List.of();
        tended = null;
        tendedChunks = List.of();
        ours = false;
        fresh = false;
        startIn = -1;
        starter = null;
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void before(ServerTickEvent.Pre event) {
        if (!ON || !ours) {
            return;
        }
        step(event.getServer());
        // The last statement: everything above is the harness and is not the tick's time.
        tickStarted = System.nanoTime();
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void after(ServerTickEvent.Post event) {
        if (!ON || !timing) {
            return;
        }
        long took = System.nanoTime() - tickStarted;
        if (sampled < WINDOW) {
            SAMPLES[sampled++] = took;
        }
    }

    // ------------------------------------------------------------------ the commands

    private static int order(CommandContext<CommandSourceStack> context, @Nullable String name, boolean measure)
            throws CommandSyntaxException {
        CommandSourceStack source = context.getSource();
        ServerPlayer player = source.getPlayerOrException();
        if (!ours) {
            source.sendFailure(Component.literal("bench: this is not the world the bench run made, and it builds nowhere else"));
            return 0;
        }
        if (run != null) {
            source.sendFailure(Component.literal("bench: a run is going; /bench stop ends it"));
            return 0;
        }
        List<Station> route = stops;
        if (name != null) {
            Station one = stops.stream().filter(station -> station.name().equals(name)).findFirst().orElse(null);
            if (one == null) {
                source.sendFailure(Component.literal("bench: no stop is called " + name));
                return 0;
            }
            route = List.of(one);
        }
        begin(source.getServer(), player, route, measure);
        return 1;
    }

    private static int halt(CommandContext<CommandSourceStack> context) {
        Run going = run;
        if (going == null) {
            context.getSource().sendFailure(Component.literal("bench: nothing is running"));
            return 0;
        }
        finish(context.getSource().getServer(), going, "stopped by /bench stop");
        return 1;
    }

    // ------------------------------------------------------------------ a run

    private static void begin(MinecraftServer server, ServerPlayer player, List<Station> route, boolean measure) {
        ServerLevel level = server.overworld();
        Path file = measure
                ? FMLPaths.GAMEDIR.get().resolve("bench").resolve("world-" + STAMP.format(LocalDateTime.now()) + ".txt")
                : null;
        Run going = new Run(player.getUUID(), List.copyOf(route), measure, file);
        run = going;
        if (!measure) {
            return;
        }
        level.setDayTime(6000);
        level.setWeatherParameters(999_999, 0, false, false);
        long recipes = server.getRecipeManager().getRecipes().stream()
                .filter(recipe -> recipe.id().getNamespace().equals(ActualGenerators.MODID)).count();
        int legs = route.stream().mapToInt(station -> station.phases().size()).sum();
        going.say(String.format(Locale.ROOT, "[bench] world run: mod %s among %d mods, spark profiler %s, %d stops,"
                        + " %d measurements of %d ticks, %d recipes of ours loaded",
                ModList.get().getModContainerById(ActualGenerators.MODID)
                        .map(mod -> mod.getModInfo().getVersion().toString()).orElse("?"),
                ModList.get().size(),
                ModList.get().isLoaded("spark") && !Boolean.getBoolean(SparkAutoProfiler.OFF) ? "ON (it is in every row)" : "off",
                route.size(), legs, WINDOW, recipes));
        if (recipes == 0) {
            // A world without the mod's data has machines with nothing to work on: every row would be a lie.
            finish(server, going, "the mod's data is not loaded in this world");
            return;
        }
        player.sendSystemMessage(Component.literal("bench: " + legs + " measurements at " + route.size()
                + " stops. Hands off the mouse and keyboard until it says it is over."));
    }

    private static void step(MinecraftServer server) {
        if (startIn > 0 && --startIn == 0) {
            ServerPlayer first = starter == null ? null : server.getPlayerList().getPlayer(starter);
            if (first != null && run == null) {
                begin(server, first, stops, true);
            }
        }
        Run going = run;
        if (going == null) {
            tend(server);
            return;
        }
        ServerPlayer player = server.getPlayerList().getPlayer(going.player);
        if (player == null) {
            finish(server, going, "the player left");
            return;
        }
        ServerLevel level = server.overworld();
        Station station = going.route.get(going.at);
        switch (going.stage) {
            case LEAVE -> leave(going, level, player, station);
            case TRAVEL -> travel(server, going, level, player, station);
            case LAND -> land(server, going, level, player, station);
            case SETTLE -> settle(server, going, player, station);
            case MEASURE -> measure(server, going, player, station);
        }
    }

    /** Sends the player to the stop's viewpoint: north of it, above it, looking at its middle. */
    private static void leave(Run going, ServerLevel level, ServerPlayer player, Station station) {
        int x = stops.indexOf(station) * APART;
        BlockPos standing = station.origin();
        if (standing == null) {
            // The ground can only be read off a chunk that is there.
            level.getChunk(x >> 4, 0);
            standing = BenchStations.groundOrigin(level, x, 0);
        }
        Vec3i claim = station.claim();
        going.origin = standing;
        going.chunks = BenchStations.chunksOver(standing, claim, 0);
        going.phase = 0;
        double back = Mth.clamp(0.75 * Math.max(claim.getX(), claim.getY()) + 6, 12, 96);
        double targetX = standing.getX() + claim.getX() / 2.0;
        double targetY = standing.getY() + 1 + claim.getY() / 2.0;
        double targetZ = standing.getZ() + claim.getZ() / 2.0;
        double eyeY = standing.getY() + 4 + claim.getY() * 0.6;
        double z = standing.getZ() - back;
        going.spot = new Vec3(targetX, eyeY - player.getEyeHeight(), z);
        going.yaw = 0;
        going.pitch = (float) Math.toDegrees(Math.atan2(eyeY - targetY, targetZ - z));
        hold(going, level, player);
        going.wait = 0;
        going.stage = Stage.TRAVEL;
    }

    private static void travel(MinecraftServer server, Run going, ServerLevel level, ServerPlayer player, Station station) {
        hold(going, level, player);
        ChunkPos waiting = BenchStations.notTicking(level, going.chunks);
        if (waiting != null) {
            if (++going.wait > TRAVEL_LIMIT) {
                skip(server, going, station, "chunk " + waiting + " of it was not ticking after " + TRAVEL_LIMIT + " ticks");
            }
            return;
        }
        going.wait = LANDING;
        going.stage = Stage.LAND;
    }

    private static void land(MinecraftServer server, Run going, ServerLevel level, ServerPlayer player, Station station) {
        hold(going, level, player);
        if (--going.wait > 0) {
            return;
        }
        String missing = station.unavailable();
        boolean built = false;
        if (missing == null) {
            try {
                if (going.measure && station.standing()) {
                    // A measured visit gets a rig nobody has run yet.
                    station.remove();
                }
                if (!station.standing()) {
                    station.build(level, going.origin);
                    built = true;
                }
            } catch (RuntimeException thrown) {
                LOGGER.error("[bench] stop {} could not be built", station.name(), thrown);
                missing = "the rig: " + thrown.getMessage();
            }
        }
        if (missing != null) {
            skip(server, going, station, missing);
            return;
        }
        tended = station;
        tendedChunks = going.chunks;
        if (going.measure) {
            enter(going, level, player, station);
            return;
        }
        if (built) {
            station.enter(station.phases().get(0));
        }
        player.sendSystemMessage(Component.literal("bench: at " + station.name() + "; it runs while you are near it"));
        advance(server, going, player);
    }

    private static void enter(Run going, ServerLevel level, ServerPlayer player, Station station) {
        String phase = station.phases().get(going.phase);
        station.enter(phase);
        player.setItemInHand(InteractionHand.MAIN_HAND, station.held(phase).copy());
        BenchStations.Hologram hologram = station.hologram(phase);
        BenchBridge.hologram = hologram;
        going.hologram = hologram != null;
        hold(going, level, player);
        going.wait = station.settleTicks();
        going.stage = Stage.SETTLE;
    }

    private static void settle(MinecraftServer server, Run going, ServerPlayer player, Station station) {
        station.upkeep();
        hold(going, server.overworld(), player);
        if (--going.wait > 0) {
            return;
        }
        station.open();
        BenchBridge.open();
        // Nothing is saved and no chunk is unloaded while a window is open; an autosave that falls
        // into it is skipped by the game and comes five minutes later.
        server.getAllLevels().forEach(each -> each.noSave = true);
        sampled = 0;
        timing = true;
        going.moved = false;
        going.stage = Stage.MEASURE;
    }

    private static void measure(MinecraftServer server, Run going, ServerPlayer player, Station station) {
        station.upkeep();
        if (strayed(going, player)) {
            going.moved = true;
        }
        if (sampled < WINDOW) {
            return;
        }
        BenchBridge.Frames frames = close(server);
        row(going, station, frames);
        if (++going.phase < station.phases().size()) {
            enter(going, server.overworld(), player, station);
            return;
        }
        advance(server, going, player);
    }

    private static BenchBridge.Frames close(MinecraftServer server) {
        timing = false;
        server.getAllLevels().forEach(each -> each.noSave = false);
        return BenchBridge.close();
    }

    /** The row of one window. Everything in it is read while the station still stands. */
    private static void row(Run going, Station station, BenchBridge.Frames frames) {
        List<String> why = new ArrayList<>();
        String wrong = station.wrong();
        if (wrong != null) {
            why.add(wrong);
        }
        if (going.moved) {
            why.add("the player moved or turned");
        }
        if (frames.count() == 0) {
            why.add("no frame was drawn");
        }
        if (frames.screenOpen()) {
            why.add("a screen was open");
        }
        if (frames.paused()) {
            why.add("the game was paused");
        }
        if (frames.unfocused()) {
            why.add("the window was not in front");
        }
        if (going.hologram && !BenchBridge.hologramShown) {
            why.add("the hologram was not on");
        }
        long[] sorted = Arrays.copyOf(SAMPLES, sampled);
        Arrays.sort(sorted);
        double sum = 0;
        for (long sample : sorted) {
            sum += sample;
        }
        int count = Math.max(1, sorted.length);
        double mean = sum / count / 1000.0;
        double median = sorted.length == 0 ? 0 : sorted[sorted.length / 2] / 1000.0;
        double high = sorted.length == 0 ? 0 : sorted[Math.min(sorted.length - 1, (int) Math.ceil(sorted.length * 0.99) - 1)] / 1000.0;
        double max = sorted.length == 0 ? 0 : sorted[sorted.length - 1] / 1000.0;
        going.say(String.format(Locale.ROOT, "[bench] stop=%s phase=%s ticks=%d server_us mean=%.1f median=%.1f p99=%.1f max=%.1f"
                        + " frames=%d fps=%.1f frame_ms mean=%.2f worst1pct=%.2f max=%.2f render_ms mean=%.2f window=%dx%d"
                        + " did=\"%s\" verdict=%s",
                station.name(), station.phases().get(going.phase), sorted.length, mean, median, high, max,
                frames.count(), frames.perSecond(), frames.meanMs(), frames.worstPercentMs(), frames.maxMs(),
                frames.renderMeanMs(), frames.width(), frames.height(), station.did(),
                why.isEmpty() ? "ok" : "INVALID \"" + String.join("; ", why) + "\""));
        going.rows++;
        if (why.isEmpty()) {
            going.ok++;
        } else {
            going.invalid++;
        }
    }

    /** Gives up a stop: a row for each of its phases that says it was not run, and on to the next. */
    private static void skip(MinecraftServer server, Run going, Station station, String reason) {
        if (going.measure) {
            for (String phase : station.phases()) {
                notRun(going, station, phase, reason);
            }
        }
        ServerPlayer player = server.getPlayerList().getPlayer(going.player);
        if (player != null) {
            if (!going.measure) {
                player.sendSystemMessage(Component.literal("bench: " + station.name() + " is not there: " + reason));
            }
            advance(server, going, player);
        } else {
            finish(server, going, "the player left");
        }
    }

    private static void notRun(Run going, Station station, String phase, String reason) {
        going.say("[bench] stop=" + station.name() + " phase=" + phase + " NOT_RUN " + reason);
        going.rows++;
        going.notRun++;
    }

    /** On to the next stop, or the end. */
    private static void advance(MinecraftServer server, Run going, ServerPlayer player) {
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        BenchBridge.hologram = null;
        going.hologram = false;
        going.phase = 0;
        if (++going.at < going.route.size()) {
            going.stage = Stage.LEAVE;
            return;
        }
        finish(server, going, null);
    }

    /** Ends a run. With a reason it ended early, and every measurement still owed says so in a row. */
    private static void finish(MinecraftServer server, Run going, @Nullable String reason) {
        if (timing) {
            close(server);
        }
        BenchBridge.hologram = null;
        run = null;
        if (!going.measure) {
            return;
        }
        if (reason != null) {
            boolean under = going.stage == Stage.SETTLE || going.stage == Stage.MEASURE;
            for (int at = going.at; at < going.route.size(); at++) {
                Station station = going.route.get(at);
                for (int phase = at == going.at && under ? going.phase : 0; phase < station.phases().size(); phase++) {
                    notRun(going, station, station.phases().get(phase), reason);
                }
            }
        }
        String over = String.format(Locale.ROOT, "[bench] run over%s: rows=%d ok=%d invalid=%d not_run=%d file=%s",
                reason == null ? "" : " (" + reason + ")", going.rows, going.ok, going.invalid, going.notRun,
                going.file == null || going.unwritten ? "NOT WRITTEN, the rows are in the log" : going.file);
        going.say(over);
        ServerPlayer player = server.getPlayerList().getPlayer(going.player);
        if (player != null) {
            player.sendSystemMessage(Component.literal(over));
            player.sendSystemMessage(Component.literal("bench: the stops stand. /bench go <stop> visits one, /bench run <stop> measures it again."));
        }
    }

    // ------------------------------------------------------------------ the player and the stop they are at

    /** Keeps the player flying at the viewpoint. Not called while a window is open: there a move is only noted. */
    private static void hold(Run going, ServerLevel level, ServerPlayer player) {
        if (!player.getAbilities().flying) {
            // A client drops flying the tick it stands on the ground, and says so; in the air it sticks.
            player.getAbilities().mayfly = true;
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
        }
        if (player.level() != level || strayed(going, player)) {
            player.teleportTo(level, going.spot.x, going.spot.y, going.spot.z, going.yaw, going.pitch);
        }
    }

    private static boolean strayed(Run going, ServerPlayer player) {
        return player.position().distanceToSqr(going.spot) > 0.25
                || Math.abs(Mth.wrapDegrees(player.getYRot() - going.yaw)) > 1
                || Math.abs(player.getXRot() - going.pitch) > 1;
    }

    /** Between runs: the stop last visited is kept running while somebody is near enough to see it. */
    private static void tend(MinecraftServer server) {
        Station station = tended;
        if (station == null || !station.standing()) {
            return;
        }
        BlockPos origin = station.origin();
        if (origin == null) {
            return;
        }
        ServerLevel level = server.overworld();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (player.level() == level && player.blockPosition().closerThan(origin, NEAR)) {
                if (BenchStations.notTicking(level, tendedChunks) == null) {
                    station.upkeep();
                }
                return;
            }
        }
    }
}
