package dev.symo.actualgenerators.gametest;

import com.electronwill.nightconfig.core.UnmodifiableConfig;
import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.config.ServerConfig;
import net.minecraft.gametest.framework.GameTestRegistry;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.RandomSource;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * The server config with its values at the ends of what it allows, for a gametest run started with
 * {@code -Pedges=lowest}, {@code -Pedges=highest} or {@code -Pedges=<seed>} (each value at one end, the other or what
 * it ships with, by the seed). A server owner may write any of them into the file, and a sum or a loop that was only
 * ever tried with the numbers we ship may overflow, divide by nothing or never end there. The random tests hold under
 * every config: what they ask for is that nothing is lost or made. The figures other tests ask for are the shipped
 * ones, so such a run plays the random tests and no other.
 *
 * <p>The values are set in memory for this one server and are never written to its file. Without the switch nothing
 * here does anything.
 */
@EventBusSubscriber(modid = ActualGenerators.MODID)
public final class ConfigAtItsEdge {

    private static final String EDGES = System.getProperty("actualgenerators.edges", "");
    /** What a list of numbers is filled with, from the lowest to the highest; the config says which of them it takes. */
    private static final List<Number> FILLS = List.of(-5, 0, 1, 2, 5, 64, 1_000, 1_000_000, Integer.MAX_VALUE, Long.MAX_VALUE);

    private static final long HANGS_MILLIS = 120_000;

    private ConfigAtItsEdge() {
    }

    /** Whether this server runs on such a config: then a rig may stand still, and only what is lost or made is asked. */
    public static boolean inUse() {
        return !EDGES.isEmpty();
    }

    /** The server makes its own copy of the list of tests right after it has read its data, long before the config. */
    @SubscribeEvent
    public static void onData(AddReloadListenerEvent event) {
        if (inUse()) {
            GameTestRegistry.getAllTestFunctions().removeIf(test -> !test.batchName().startsWith("random_"));
        }
    }

    /** Before anything of ours has read a value of it. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onLoad(ModConfigEvent.Loading event) {
        if (EDGES.isEmpty() || event.getConfig().getSpec() != ServerConfig.SPEC) {
            return;
        }
        List<String> set = new ArrayList<>();
        RandomSource random = EDGES.matches("\\d+") ? RandomSource.create(Long.parseLong(EDGES)) : null;
        Thread watch = new Thread(ConfigAtItsEdge::watch, "actualgenerators edges watch");
        watch.setDaemon(true);
        watch.start();
        walk("", ServerConfig.SPEC.getValues(), ServerConfig.SPEC.getSpec(), random, set);
        ActualGenerators.LOGGER.info("[edges] {}: {} values set: {}", EDGES, set.size(), String.join(", ", set));
    }

    /** Ends a server that has stood in one tick for two minutes, and says where: a loop without an end has no other word. */
    private static void watch() {
        int stoodAt = -1;
        try {
            while (true) {
                Thread.sleep(HANGS_MILLIS);
                MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
                if (server == null) {
                    continue;
                }
                if (server.getTickCount() == stoodAt) {
                    StringBuilder where = new StringBuilder();
                    for (StackTraceElement line : server.getRunningThread().getStackTrace()) {
                        where.append("\n    at ").append(line);
                    }
                    ActualGenerators.LOGGER.error("[edges] {}: the server has stood in tick {} for two minutes:{}", EDGES, stoodAt, where);
                    Runtime.getRuntime().halt(1);
                }
                stoodAt = server.getTickCount();
            }
        } catch (InterruptedException over) {
            Thread.currentThread().interrupt();
        }
    }

    private static void walk(String prefix, UnmodifiableConfig values, UnmodifiableConfig specs, RandomSource random,
            List<String> set) {
        for (Map.Entry<String, Object> entry : values.valueMap().entrySet()) {
            String key = prefix + entry.getKey();
            Object spec = specs.valueMap().get(entry.getKey());
            if (entry.getValue() instanceof ModConfigSpec.ConfigValue<?> value
                    && spec instanceof ModConfigSpec.ValueSpec limits) {
                Object end = end(limits, random);
                if (end != null) {
                    put(value, end);
                    set.add(key + "=" + end);
                }
            } else if (entry.getValue() instanceof UnmodifiableConfig level && spec instanceof UnmodifiableConfig below) {
                walk(key + ".", level, below, random, set);
            }
        }
    }

    /** The value {@code limits} allows at the end this run is about, or null to leave what it ships with. */
    private static Object end(ModConfigSpec.ValueSpec limits, RandomSource random) {
        int turn = random == null ? (EDGES.equals("lowest") ? 0 : 1) : random.nextInt(3);
        if (turn == 2) {
            return null;
        }
        ModConfigSpec.Range<?> range = limits.getRange();
        if (range != null) {
            return turn == 0 ? range.getMin() : range.getMax();
        }
        if (limits.getDefault() instanceof Boolean) {
            return turn == 1;
        }
        if (limits.getDefault() instanceof List<?> shipped && !shipped.isEmpty() && shipped.getFirst() instanceof Number) {
            List<Number> fits = FILLS.stream().filter(fill -> limits.test(List.of(fill))).toList();
            if (fits.isEmpty()) {
                return null;
            }
            if (random == null) {
                Number fill = turn == 0 ? fits.getFirst() : fits.getLast();
                return shipped.stream().<Number>map(ignored -> fill).toList();
            }
            // By a seed each number is at an end of its own, and the list may stop early: the last one then counts for the rest.
            List<Number> mixed = new ArrayList<>();
            for (int many = 1 + random.nextInt(shipped.size()); many > 0; many--) {
                mixed.add(random.nextBoolean() ? fits.getFirst() : fits.getLast());
            }
            return mixed;
        }
        return null;
    }

    @SuppressWarnings("unchecked")
    private static <T> void put(ModConfigSpec.ConfigValue<T> value, Object end) {
        value.set((T) end);
    }
}
