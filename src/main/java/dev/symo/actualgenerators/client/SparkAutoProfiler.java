package dev.symo.actualgenerators.client;

import dev.symo.actualgenerators.ActualGenerators;
import net.minecraft.client.Minecraft;
import net.minecraft.client.server.IntegratedServer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.client.ClientCommandHandler;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/**
 * Profiles every play session of the dev client through spark, so one playtest can be compared with
 * the next number for number. A profiler is started a few seconds after the player lands in a world
 * (the loading hitches are not the playtest, and spark's client commands only arrive with the
 * server's command tree, after login) and stopped when the player leaves it; spark writes the
 * session to {@code run/config/spark/profile-<date>.sparkprofile}, which {@code tools/sparkreport.py}
 * reads and diffs. The render thread and the integrated server's thread are sampled, nothing else:
 * spark's Java sampler (async-profiler has no Windows build) stops every sampled thread for each
 * sample, and every worker thread sampled too would be a hitch of its own.
 * <p>
 * Nothing happens in a production build, and nothing without spark on the classpath: the commands
 * are strings, so the mod never compiles against it. The leaving is held until the file is on disk
 * (see {@link #onLogout}), so any way out of the world keeps its profile.
 */
@EventBusSubscriber(modid = ActualGenerators.MODID, value = Dist.CLIENT)
public final class SparkAutoProfiler {

    /**
     * A system property that leaves the session unprofiled. The bench world's run sets it
     * (build.gradle, {@code runClient -Pbench}): the sampler stops both threads that run times.
     */
    public static final String OFF = "actualgenerators.noprofile";
    /** Client ticks between landing in a world and the first sample. */
    private static final int START_DELAY_TICKS = 100;
    /** How long to keep asking for spark's commands before giving up on the session. */
    private static final int START_GIVE_UP_TICKS = 20 * 30;
    private static final String START = "sparkc profiler start --thread Render thread --thread Server thread";
    private static final String STOP = "sparkc profiler stop --save-to-file --comment ";
    /** The longest the leaving is held for spark to write the profile. */
    private static final long SAVE_WAIT_NANOS = 10_000_000_000L;
    /** How long after the file is there spark gets to say so before the player goes. */
    private static final long SETTLE_NANOS = 200_000_000L;
    private static final long LOOK_NANOS = 20_000_000L;

    /** Ticks until the profiler is asked to start; negative when nothing is pending. */
    private static int ticksUntilStart = -1;
    private static int ticksAsking;
    private static boolean running;
    private static String comment = "";

    private SparkAutoProfiler() {
    }

    private static boolean enabled() {
        return !FMLEnvironment.production && !Boolean.getBoolean(OFF) && ModList.get().isLoaded("spark");
    }

    @SubscribeEvent
    public static void onLogin(ClientPlayerNetworkEvent.LoggingIn event) {
        if (!enabled()) {
            return;
        }
        ticksUntilStart = START_DELAY_TICKS;
        ticksAsking = 0;
        comment = worldName();
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        if (ticksUntilStart < 0 || --ticksUntilStart > 0) {
            return;
        }
        if (Minecraft.getInstance().player != null && ClientCommandHandler.runCommand(START)) {
            running = true;
            ticksUntilStart = -1;
            ActualGenerators.LOGGER.info("[spark] profiling {}", comment);
            return;
        }
        // Not a client command yet: spark registers its commands when the server's command tree
        // arrives. Ask again next tick, for a while.
        if (++ticksAsking > START_GIVE_UP_TICKS) {
            ticksUntilStart = -1;
            ActualGenerators.LOGGER.warn("[spark] its client commands never arrived; no profile for {}", comment);
        } else {
            ticksUntilStart = 1;
        }
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        ticksUntilStart = -1;
        if (!running) {
            return;
        }
        running = false;
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || !ClientCommandHandler.runCommand(STOP + comment)) {
            ActualGenerators.LOGGER.warn("[spark] could not stop the profiler for {}", comment);
            return;
        }
        // spark stops and writes on its own thread, and every chat line it sends goes through the
        // client command source, which needs the player Minecraft.disconnect nulls as soon as this
        // event returns (the first session lost its file to that: "player is null" from spark's
        // worker, before the write). It also hops to this thread for the world statistics. So the
        // leaving is held here, serving its tasks, until the file is on disk and spark has had a
        // moment to say so, or ten seconds are up.
        int before = profileCount();
        long started = System.nanoTime();
        long[] next = {0L, 0L}; // the next look at the directory; when to let go once the file is there
        minecraft.managedBlock(() -> {
            long now = System.nanoTime();
            if (now - started > SAVE_WAIT_NANOS) {
                return true;
            }
            if (next[1] != 0L) {
                return now >= next[1];
            }
            if (now < next[0]) {
                return false;
            }
            next[0] = now + LOOK_NANOS;
            if (profileCount() > before) {
                next[1] = now + SETTLE_NANOS;
            }
            return false;
        });
        long millis = (System.nanoTime() - started) / 1_000_000L;
        if (profileCount() > before) {
            ActualGenerators.LOGGER.info("[spark] profile of {} written to config/spark, held {} ms", comment, millis);
        } else {
            ActualGenerators.LOGGER.warn("[spark] no profile of {} after {} ms", comment, millis);
        }
    }

    private static int profileCount() {
        String[] names = FMLPaths.CONFIGDIR.get().resolve("spark").toFile()
                .list((dir, name) -> name.startsWith("profile-") && name.endsWith(".sparkprofile"));
        return names == null ? 0 : names.length;
    }

    private static String worldName() {
        Minecraft minecraft = Minecraft.getInstance();
        IntegratedServer server = minecraft.getSingleplayerServer();
        if (server != null) {
            return server.getWorldData().getLevelName();
        }
        return minecraft.getCurrentServer() != null ? minecraft.getCurrentServer().ip : "multiplayer";
    }
}
