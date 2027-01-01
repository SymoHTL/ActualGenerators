package dev.symo.actualgenerators.gametest;

import com.mojang.logging.LogUtils;
import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.datagen.ModGameTestStructureProvider;
import dev.symo.actualgenerators.logistics.Distribution;
import dev.symo.actualgenerators.logistics.EnergyInjectorBlockEntity;
import dev.symo.actualgenerators.logistics.LinkNetworkManager;
import dev.symo.actualgenerators.logistics.LogicPadBlockEntity;
import dev.symo.actualgenerators.logistics.PadAction;
import dev.symo.actualgenerators.logistics.PadChannel;
import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.machine.RedstoneMode;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.Consumer;

import static dev.symo.actualgenerators.gametest.LogicPadTests.ITEMS;

/**
 * The same job done by three movers, and what each costs the server: our pads, Pipez's item pipes
 * and Logistics Network's nodes, {@code ./gradlew runGameTestServer -Pbench}. Fifty barrels that
 * are always full feed two hundred and fifty that are always empty, in a hall with nothing else
 * in it and no other test on the server.
 *
 * <p>What is timed is the whole server tick, from the end of this class's own tick handler to the
 * start of its next call: whatever a mover does, wherever in the tick it does it (a block entity,
 * an entity, a tick event, a queued task), is inside. The barrels are refilled and emptied inside
 * the handler, which is outside. The hall without a mover is the baseline, taken before the mover
 * is built and again when it is gone; a row is what the mover adds to the middle of the two, and
 * half of how far they lie apart is the row's noise. {@code knowledge/pipe-benchmark.md} has the
 * method and how to read a row.
 *
 * <p>Nothing here asserts a number. A row that is not a measurement fails instead: a mover that
 * moved nothing, a "matched" row whose mover did not do the job the row is named for or whose
 * cost does not stand out of the baseline's wander, pads that lost or made an item.
 *
 * <p>This is a load no base has: one kind of item, no filters, everything at once. What a base
 * looks like is {@link TypicalBaseBenchmark}, and a thousand small builds of two chests are
 * {@link PairsBenchmark}, and a factory that crafts for AE2 is {@link CellsBenchmark}, and a field at its largest is {@link ExtremesBenchmark}, all timed by the same {@link Clock}.
 */
@EventBusSubscriber(modid = ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class PipeBenchmark {
    /** Set by the {@code -Pbench} run in build.gradle. */
    static final String SWITCH = "actualgenerators.bench";
    /**
     * Which scenario that run is for: {@link #MOVERS}, {@link TypicalBaseBenchmark#TYPICAL}, {@link #ALL} for both of these,
     * or {@link PairsBenchmark#PAIRS}, {@link CellsBenchmark#CELLS} or {@link ExtremesBenchmark#EXTREMES}, which have mods beside them that these do not.
     */
    private static final String SCENARIO = "actualgenerators.benchScenario";
    private static final String MOVERS = "movers";
    private static final String ALL = "all";
    static final String NAMESPACE = ModGameTestStructureProvider.BENCH_NAMESPACE;
    static final String HALL = ModGameTestStructureProvider.HALL;
    private static final Logger LOGGER = LogUtils.getLogger();

    private static final int STACK = 64;
    /** Every sixth barrel gives, the other five take: fifty and two hundred and fifty. */
    private static final int EVERY = 6;
    private static final int STORES = 300;
    /** What a barrel holds, which is the most any mover can take out of one in a tick. */
    private static final int BARREL = 27 * STACK;
    /** A send every tick of a whole stack from each source: the job of the "matched" rows. */
    static final int MATCHED_AMOUNT = STACK;

    /** Ticks nobody times before a row: the first row of a mover is the first time its code runs. */
    private static final int FIRST_WARMUP = 300;
    private static final int WARMUP = 100;
    private static final int TICKS = 400;
    /** A timed tick starts no sooner than this after the one before, as on a server that is keeping up. */
    private static final long PERIOD_NANOS = 50_000_000L;
    /**
     * Ticks before the first baseline of the first mover: the server's own tick is compiled over
     * its first thousands of calls, and a baseline taken in the middle of that reads twice what
     * the same tick costs a minute later (the first run of this class had 415 us under the mover
     * that happened to go first and 206 us under the other two).
     */
    private static final int SETTLE = 6_000;
    /** The baseline once more, when the mover is gone. */
    private static final int CLOSING_TICKS = 200;
    /**
     * The matched row must stand this many times above its noise. The second run of this class
     * had baselines of 144 to 228 us minutes apart with nothing in the hall but the barrels, and
     * failed two movers on a rule that allowed the baseline a quarter of itself: the wander is the
     * machine's, so it is measured and printed, and only a row that drowns in it fails.
     */
    static final double STANDS_OUT = 3;
    /** A tick this long is a tick the server skips: the count of them is its own column. */
    private static final long LONG_TICK_NANOS = 50_000_000L;
    private static final int TIMEOUT = 16_000;
    /** A "matched" row counts when its mover moved this share of the job. */
    static final double HELD = 0.9;
    /** Whether a run in this JVM has had its {@link #SETTLE}. */
    private static boolean settled;

    private static final String RUN_STAMP = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HH.mm.ss"));

    private PipeBenchmark() {
    }

    @SubscribeEvent
    public static void register(RegisterGameTestsEvent event) {
        for (Method test : PipeBenchmark.class.getDeclaredMethods()) {
            if (test.isAnnotationPresent(GameTest.class) && runs(MOVERS, test.getName())) {
                event.register(test);
            }
        }
    }

    /** The scenario this run was asked for as it was written behind {@code -Pbench=}, and nothing where this is no benchmark run. */
    static String wanted() {
        return Boolean.getBoolean(SWITCH) ? System.getProperty(SCENARIO, MOVERS) : "";
    }

    /** Whether this is a benchmark run and that scenario is in it. */
    static boolean runs(String scenario) {
        String wanted = System.getProperty(SCENARIO, MOVERS);
        return Boolean.getBoolean(SWITCH) && (wanted.equals(scenario) || wanted.equals(ALL));
    }

    /** The same for one mover of it, which {@code <scenario>:<mover>} runs on a server of its own. */
    static boolean runs(String scenario, String mover) {
        return runs(scenario) || Boolean.getBoolean(SWITCH)
                && System.getProperty(SCENARIO, MOVERS).equalsIgnoreCase(scenario + ":" + mover);
    }

    // A batch each: batches run one after another, so no mover is ever timed beside another.

    @GameTest(templateNamespace = NAMESPACE, template = HALL, batch = "benchPads", timeoutTicks = TIMEOUT)
    public static void pads(GameTestHelper helper) {
        start(helper, new Pads());
    }

    @GameTest(templateNamespace = NAMESPACE, template = HALL, batch = "benchPipez", timeoutTicks = TIMEOUT)
    public static void pipez(GameTestHelper helper) {
        start(helper, new Pipez());
    }

    @GameTest(templateNamespace = NAMESPACE, template = HALL, batch = "benchLogisticsNetwork", timeoutTicks = TIMEOUT)
    public static void logisticsNetwork(GameTestHelper helper) {
        start(helper, new LogisticsNetwork());
    }

    private static void start(GameTestHelper helper, Rig rig) {
        drive(helper, new Run(helper, Hall.raise(helper), rig));
    }

    /** A mover's run as the test that holds it sees it. */
    interface Timed {
        String mover();

        /** Server ticks from its first to its last. */
        int length();

        /** One server tick of it, called before anything else in the tick. */
        void tick();

        boolean over();

        /** What makes a row of it no measurement, each a sentence. */
        List<String> wrong();

        /** Its rows, to the log if they are not there yet, and to the file. */
        void report();
    }

    private static final int MOST_LETTERS = 900;

    static void drive(GameTestHelper helper, Timed run) {
        Consumer<ServerTickEvent.Pre> listener = event -> run.tick();
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, false, ServerTickEvent.Pre.class, listener);
        helper.runAtTickTime(run.length() + 20, () -> {
            NeoForge.EVENT_BUS.unregister(listener);
            run.report();
            if (!run.over()) {
                helper.fail(run.mover() + ": the run was not over when its last tick had passed");
            }
            if (!run.wrong().isEmpty()) {
                run.wrong().forEach(why -> LOGGER.error("[bench-wrong] {}: {}", run.mover(), why));
                String all = run.mover() + ": " + run.wrong().size() + " times no measurement: " + String.join("; ", run.wrong());
                // The game writes a failure into a book, and a page over its length ends the server.
                helper.fail(all.length() <= MOST_LETTERS ? all : all.substring(0, MOST_LETTERS) + " ... (all of it stands in the log)");
            }
            helper.succeed();
        });
    }

    /** The warm-up of a run's first step: {@link #SETTLE} for the first run of the JVM, and that many for the others. */
    static int settle(int otherwise) {
        int warmup = settled ? otherwise : SETTLE;
        settled = true;
        return warmup;
    }

    // ------------------------------------------------------------------ the job

    /** What stands behind the movers while a row is timed. */
    enum Load {
        /** No mover yet; the barrels as in {@link #FLOWING}. */
        NONE,
        /** The sources are full and the receivers empty at the start of every tick. */
        FLOWING,
        /**
         * The receivers of the first wall are full and those of the second empty: a factory that
         * is filling up, where half the sources have every near store full and room only far away.
         */
        HALF,
        /** The receivers are full: a factory that has backed up. */
        BLOCKED,
        /** The sources are empty: a factory with nothing to do. */
        DRY
    }

    /** How a mover is set up for a row. */
    enum Setting {
        /** As a player has it after placing and switching it on, nothing upgraded. */
        BARE,
        /** A stack from each source every tick, each send to the nearest receiver: the same job for all three. */
        MATCHED,
        /** The most its best upgrade moves, each send to the nearest receiver. */
        BEST
    }

    record Step(String name, @Nullable Setting setting, Load load, boolean notifying, int warmup, int ticks,
                        @Nullable Runnable before) {
        boolean closing() {
            return name.equals(AFTER);
        }
    }

    private static final String BEFORE = "baseline";
    private static final String AFTER = "baseline_after";

    record Moved(long drawn, long arrived) {
    }

    record Store(BlockPos at, BlockPos mover, Direction toStore, boolean source, BarrelBlockEntity barrel,
                         NonNullList<ItemStack> items) {
    }

    /**
     * Three hundred barrels in two walls, four high. Between the two rows of a wall runs the line
     * the mover stands on, so a pipe or a pad block there has a barrel north and south of it.
     */
    static final class Hall {
        private static final int[] LINES = {2, 5};
        private static final int FIRST_X = 3;
        private static final int LAST_X = 22;
        private static final int FIRST_Y = 2;
        private static final int LAST_Y = 5;

        private final GameTestHelper helper;
        final List<Store> stores = new ArrayList<>();
        private final List<Store> sources = new ArrayList<>();
        private final List<Store> receivers = new ArrayList<>();
        /** The receivers of the first wall, which {@link Load#HALF} keeps full, and the others. */
        private final List<Store> near = new ArrayList<>();
        private final List<Store> far = new ArrayList<>();

        private Hall(GameTestHelper helper) {
            this.helper = helper;
        }

        static Hall raise(GameTestHelper helper) {
            java.lang.reflect.Field items;
            try {
                // The list itself, so the harness can refill a barrel without telling anyone: what a
                // mover does when it IS told is timed, and is told inside the window (notifyAll).
                items = BarrelBlockEntity.class.getDeclaredField("items");
                items.setAccessible(true);
            } catch (ReflectiveOperationException | RuntimeException thrown) {
                throw new GameTestAssertException("the rig: a barrel's item list cannot be reached: " + thrown);
            }
            Hall hall = new Hall(helper);
            for (int line : LINES) {
                for (int y = FIRST_Y; y <= LAST_Y; y++) {
                    for (int x = FIRST_X; x <= LAST_X; x++) {
                        for (Direction side : List.of(Direction.NORTH, Direction.SOUTH)) {
                            if (hall.stores.size() == STORES) {
                                continue;
                            }
                            BlockPos mover = new BlockPos(x, y, line);
                            BlockPos at = mover.relative(side);
                            helper.setBlock(at, Blocks.BARREL);
                            if (!(helper.getBlockEntity(at) instanceof BarrelBlockEntity barrel)) {
                                throw new GameTestAssertException("the rig: no barrel at " + at);
                            }
                            NonNullList<ItemStack> list;
                            try {
                                @SuppressWarnings("unchecked")
                                NonNullList<ItemStack> read = (NonNullList<ItemStack>) items.get(barrel);
                                list = read;
                            } catch (IllegalAccessException thrown) {
                                throw new GameTestAssertException("the rig: a barrel's item list cannot be read: " + thrown);
                            }
                            Store store = new Store(at, mover, side, hall.stores.size() % EVERY == 0, barrel, list);
                            hall.stores.add(store);
                            (store.source() ? hall.sources : hall.receivers).add(store);
                            if (!store.source()) {
                                (line == LINES[0] ? hall.near : hall.far).add(store);
                            }
                        }
                    }
                }
            }
            if (hall.stores.size() != STORES) {
                throw new GameTestAssertException("the rig: " + hall.stores.size() + " barrels, not " + STORES);
            }
            hall.restore(Load.NONE);
            return hall;
        }

        /** Where a mover stands, bottom course first, each place once. */
        Set<BlockPos> line() {
            Set<BlockPos> line = new LinkedHashSet<>();
            for (int y = FIRST_Y; y <= LAST_Y; y++) {
                for (Store store : stores) {
                    if (store.mover().getY() == y) {
                        line.add(store.mover());
                    }
                }
            }
            return line;
        }

        /** What left the sources and what reached the receivers since the last {@link #restore} of that load. */
        Moved moved(Load load) {
            long drawn = 0;
            long arrived = 0;
            if (load != Load.DRY) {
                for (Store store : sources) {
                    for (ItemStack stack : store.items()) {
                        drawn += STACK - stack.getCount();
                    }
                }
            }
            if (load != Load.BLOCKED) {
                // What HALF keeps full was put there by the harness, not by the mover.
                for (Store store : load == Load.HALF ? far : receivers) {
                    for (ItemStack stack : store.items()) {
                        arrived += stack.getCount();
                    }
                }
            }
            return new Moved(drawn, arrived);
        }

        /** Puts every barrel back to what the load says it holds at the start of a tick. Tells nobody. */
        void restore(Load load) {
            for (Store store : sources) {
                fill(store.items(), load != Load.DRY);
            }
            for (Store store : near) {
                fill(store.items(), load == Load.BLOCKED || load == Load.HALF);
            }
            for (Store store : far) {
                fill(store.items(), load == Load.BLOCKED);
            }
        }

        private static void fill(NonNullList<ItemStack> items, boolean full) {
            for (int slot = 0; slot < items.size(); slot++) {
                ItemStack stack = items.get(slot);
                if (full) {
                    if (stack.getCount() != STACK || !stack.is(Items.COBBLESTONE)) {
                        items.set(slot, new ItemStack(Items.COBBLESTONE, STACK));
                    }
                } else if (!stack.isEmpty()) {
                    items.set(slot, ItemStack.EMPTY);
                }
            }
        }

        /** Every barrel says it changed, once, as a machine whose contents changed does. */
        void notifyAll(List<Store> which) {
            for (Store store : which) {
                store.barrel().setChanged();
            }
        }

        void clear() {
            restore(Load.DRY);
            for (Store store : receivers) {
                fill(store.items(), false);
            }
            for (Store store : stores) {
                helper.setBlock(store.at(), Blocks.AIR);
            }
            Watch.sweep(helper.getLevel());
        }
    }

    // ------------------------------------------------------------------ what else ticks

    /**
     * What ticks in the level beside the server's own work. A furnace that is taken away pays its
     * experience out in orbs and a pad or a pipe drops its upgrades: a hundred and six orbs of one base
     * cost the next one 150 us a tick for five minutes, and seventy-eight stacks on the floor made a
     * baseline read 300 us too dear.
     */
    private record Census(Map<String, Integer> entities, int blockEntities, int scheduled) {
        private static final java.lang.reflect.Field TICKERS = tickers();

        private static java.lang.reflect.Field tickers() {
            try {
                java.lang.reflect.Field tickers = Level.class.getDeclaredField("blockEntityTickers");
                tickers.setAccessible(true);
                return tickers;
            } catch (ReflectiveOperationException | RuntimeException thrown) {
                throw new GameTestAssertException("the rig: a level's ticking block entities cannot be counted: " + thrown);
            }
        }

        static Census of(ServerLevel level) {
            Map<String, Integer> entities = new TreeMap<>();
            for (Entity entity : level.getAllEntities()) {
                entities.merge(litter(entity) ? "litter: " + entity.getName().getString() : entity.getType().toShortString(), 1, Integer::sum);
            }
            try {
                return new Census(entities, ((List<?>) TICKERS.get(level)).size(),
                        level.getBlockTicks().count() + level.getFluidTicks().count());
            } catch (IllegalAccessException thrown) {
                throw new GameTestAssertException("the rig: a level's ticking block entities cannot be counted: " + thrown);
            }
        }

        static boolean litter(Entity entity) {
            return entity instanceof ItemEntity || entity instanceof ExperienceOrb;
        }

        @Override
        public String toString() {
            return "entities " + entities + ", " + blockEntities + " ticking block entities, " + scheduled + " scheduled ticks";
        }
    }

    /** Whether what is timed is the rig and nothing that was left lying about. */
    static final class Watch {
        private final ServerLevel level;
        private @Nullable Census bare;

        Watch(ServerLevel level) {
            this.level = level;
            sweep(level);
        }

        /** Takes away what lies on the ground, wherever in the level it is. */
        static void sweep(ServerLevel level) {
            List<Entity> litter = new ArrayList<>();
            level.getAllEntities().forEach(entity -> {
                if (Census.litter(entity)) {
                    litter.add(entity);
                }
            });
            if (!litter.isEmpty()) {
                LOGGER.info("[bench-step] swept away: {}", Census.of(level));
                litter.forEach(Entity::discard);
            }
        }

        /** As a row's timing begins: nothing lies about, and every baseline has what the first one had. */
        void look(String row, boolean baseline, List<String> wrong) {
            Census now = Census.of(level);
            if (now.entities().keySet().stream().anyMatch(kind -> kind.startsWith("litter"))) {
                wrong.add(row + ": things lie about and are timed with the rest: " + now);
            }
            if (baseline && bare == null) {
                bare = now;
                LOGGER.info("[bench-step] what ticks without a mover: {}", now);
            } else if (baseline && !now.equals(bare)) {
                wrong.add(row + ": this baseline has " + now + ", the first one had " + bare);
            }
        }
    }

    // ------------------------------------------------------------------ the clock

    /** What the server thread allocated and what the whole process burned; either may be missing on a JVM. */
    private static final class Counters {
        private final long thread = Thread.currentThread().threadId();
        private @Nullable Object threads;
        private @Nullable Object system;

        Counters() {
            try {
                threads = Sun.threads();
                system = Sun.system();
            } catch (Throwable thrown) {
                LOGGER.warn("[bench] no com.sun.management on this JVM: allocation and process CPU are NOT MEASURED", thrown);
            }
        }

        long allocated() {
            return threads == null ? -1 : Sun.allocated(threads, thread);
        }

        long cpu() {
            return system == null ? -1 : Sun.cpu(system);
        }

        /** How busy the whole computer was since the last call, 0 to 1; below 0 where that cannot be told. */
        double load() {
            return system == null ? -1 : Sun.load(system);
        }
    }

    /** Kept apart so that a JVM without these classes fails here, inside a try, and nowhere else. */
    private static final class Sun {
        static Object threads() {
            return (com.sun.management.ThreadMXBean) ManagementFactory.getThreadMXBean();
        }

        static Object system() {
            return (com.sun.management.OperatingSystemMXBean) ManagementFactory.getOperatingSystemMXBean();
        }

        static long allocated(Object threads, long thread) {
            return ((com.sun.management.ThreadMXBean) threads).getThreadAllocatedBytes(thread);
        }

        static long cpu(Object system) {
            return ((com.sun.management.OperatingSystemMXBean) system).getProcessCpuTime();
        }

        static double load(Object system) {
            return ((com.sun.management.OperatingSystemMXBean) system).getCpuLoad();
        }
    }

    /** The timed ticks of one row. */
    static final class Samples {
        final long[] nanos;
        final long[] bytes;
        final long[] cpuNanos;
        int count;
        long drawn;
        long arrived;
        long arrivedWarmingUp;
        /** How busy the whole computer was while these ticks ran, 0 to 1. */
        double load = -1;

        Samples(int ticks) {
            nanos = new long[ticks];
            bytes = new long[ticks];
            cpuNanos = new long[ticks];
        }

        /** The ticks of several stretches as one row's. */
        static Samples together(List<Samples> parts) {
            Samples all = new Samples(parts.stream().mapToInt(part -> part.count).sum());
            double busy = 0;
            for (Samples part : parts) {
                for (int index = 0; index < part.count; index++) {
                    all.add(part.nanos[index], part.bytes[index], part.cpuNanos[index]);
                }
                busy += part.load * part.count;
            }
            all.load = all.count == 0 ? -1 : busy / all.count;
            return all;
        }

        private void add(long nanos, long bytes, long cpuNanos) {
            this.nanos[count] = nanos;
            this.bytes[count] = bytes;
            this.cpuNanos[count] = cpuNanos;
            count++;
        }

        double mean(long[] values) {
            double sum = 0;
            for (int index = 0; index < count; index++) {
                sum += values[index];
            }
            return count == 0 ? 0 : sum / count;
        }

        int longerThan(long limit) {
            int longer = 0;
            for (int index = 0; index < count; index++) {
                if (nanos[index] > limit) {
                    longer++;
                }
            }
            return longer;
        }

        /** The value that share of the ticks stayed at or under. */
        long at(double share) {
            long[] sorted = Arrays.copyOf(nanos, count);
            Arrays.sort(sorted);
            return count == 0 ? 0 : sorted[Math.clamp((int) Math.ceil(count * share) - 1, 0, count - 1)];
        }
    }

    /**
     * The window between two calls of a tick handler: everything the server did in that tick and
     * nothing the handler does itself. The handler calls {@link #read} first of all, hands that to
     * {@link #close}, does its own work, and calls {@link #open} last.
     */
    static final class Clock {
        private final Counters counters = new Counters();
        private boolean open;
        private boolean timed;
        private long start;
        private long bytes;
        private long cpu;

        record Reading(long nanos, long bytes, long cpu) {
        }

        Reading read() {
            long nanos = System.nanoTime();
            long allocated = counters.allocated();
            return new Reading(nanos, allocated, counters.cpu());
        }

        /** Ends the window that is open, writing it down if it was timed. False: none was open. */
        boolean close(Reading now, Samples samples) {
            if (!open) {
                return false;
            }
            open = false;
            if (timed) {
                samples.add(now.nanos() - start, now.bytes() - bytes, now.cpu() - cpu);
            }
            return true;
        }

        /** The timing of these samples begins with the next window. */
        void begin() {
            counters.load();
        }

        /** These samples are complete. */
        void end(Samples samples) {
            samples.load = counters.load();
        }

        /** Whether the window closed last was a timed one. */
        boolean timed() {
            return timed;
        }

        /** A timed window waits until {@link #PERIOD_NANOS} after the last one began. */
        void open(boolean timed) {
            if (timed) {
                pace();
            }
            this.timed = timed;
            open = true;
            bytes = counters.allocated();
            cpu = counters.cpu();
            start = System.nanoTime();
        }

        private void pace() {
            long left = start + PERIOD_NANOS - System.nanoTime();
            if (left > 0) {
                try {
                    Thread.sleep(left / 1_000_000, (int) (left % 1_000_000));
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                }
            }
        }

        /** The columns every row has. */
        String columns(Samples samples) {
            String row = String.format(Locale.ROOT, "ticks=%d mean_us=%.1f median_us=%.1f p95_us=%.1f p99_us=%.1f max_us=%.1f"
                            + " over_50ms=%d", samples.count, samples.mean(samples.nanos) / 1_000, samples.at(0.5) / 1_000.0,
                    samples.at(0.95) / 1_000.0, samples.at(0.99) / 1_000.0, samples.at(1) / 1_000.0,
                    samples.longerThan(LONG_TICK_NANOS));
            row += counters.allocated() < 0 ? " alloc_kb=NOT_MEASURED"
                    : String.format(Locale.ROOT, " alloc_kb=%.1f", samples.mean(samples.bytes) / 1_024);
            row += counters.cpu() < 0 ? " cpu_all_us=NOT_MEASURED"
                    : String.format(Locale.ROOT, " cpu_all_us=%.1f", samples.mean(samples.cpuNanos) / 1_000);
            return row + (samples.load < 0 ? " computer_busy=NOT_MEASURED"
                    : String.format(Locale.ROOT, " computer_busy=%.0f%%", samples.load * 100));
        }
    }

    /** The rows of a run into the file of this JVM, beside the log. */
    static void keep(String mover, List<String> rows) {
        Path file = FMLPaths.GAMEDIR.get().resolve("bench").resolve("pipes-" + RUN_STAMP + ".txt");
        try {
            Files.createDirectories(file.getParent());
            Files.write(file, rows, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            LOGGER.info("[bench] {}: {} rows in {}", mover, rows.size(), file);
        } catch (IOException thrown) {
            LOGGER.warn("[bench] the rows of {} are in the log only: {}", mover, thrown.toString());
        }
    }

    /** One mover's run: its steps in order, one server tick at a time. */
    private static final class Run implements Timed {
        final GameTestHelper helper;
        final Hall hall;
        final Rig rig;
        final List<Step> steps = new ArrayList<>();
        final List<Closed> closed = new ArrayList<>();
        final List<String> rows = new ArrayList<>();
        final List<String> wrong = new ArrayList<>();
        final Clock clock = new Clock();
        final Watch watch;

        int index;
        int calls;
        Samples samples;
        boolean begun;
        boolean over;

        Step windowStep;

        double stillMean = Double.NaN;
        double notifyingMean = Double.NaN;
        double stillAfter = Double.NaN;
        double notifyingAfter = Double.NaN;
        boolean rigStands;
        boolean written;

        Run(GameTestHelper helper, Hall hall, Rig rig) {
            this.helper = helper;
            this.hall = hall;
            this.rig = rig;
            watch = new Watch(helper.getLevel());
            steps.add(new Step(BEFORE, null, Load.NONE, false, settle(WARMUP), TICKS, null));
            steps.add(new Step(BEFORE, null, Load.NONE, true, WARMUP, TICKS, null));
            boolean first = true;
            for (Setting setting : rig.settings()) {
                boolean build = first;
                steps.add(new Step(name(setting), setting, Load.FLOWING, true, first ? FIRST_WARMUP : WARMUP, TICKS, () -> {
                    if (build) {
                        rigStands = true;
                        rig.build(hall);
                    }
                    rig.set(hall, setting);
                }));
                if (setting == Setting.MATCHED) {
                    steps.add(new Step(name(setting), setting, Load.HALF, true, WARMUP, TICKS, null));
                    steps.add(new Step(name(setting), setting, Load.BLOCKED, false, WARMUP, TICKS, null));
                    steps.add(new Step(name(setting), setting, Load.DRY, false, WARMUP, TICKS, null));
                }
                first = false;
            }
            steps.add(new Step(AFTER, null, Load.NONE, false, WARMUP, CLOSING_TICKS, this::takeDown));
            steps.add(new Step(AFTER, null, Load.NONE, true, WARMUP, CLOSING_TICKS, null));
            samples = new Samples(steps.getFirst().ticks());
        }

        private static String name(Setting setting) {
            return setting.name().toLowerCase(Locale.ROOT);
        }

        @Override
        public String mover() {
            return rig.mover();
        }

        @Override
        public boolean over() {
            return over;
        }

        @Override
        public List<String> wrong() {
            return wrong;
        }

        @Override
        public int length() {
            int length = 2;
            for (Step step : steps) {
                length += step.warmup() + step.ticks();
            }
            return length;
        }

        @Override
        public void tick() {
            if (over) {
                return;
            }
            Clock.Reading now = clock.read();
            try {
                advance(now);
            } catch (Throwable thrown) {
                // An exception out of a tick event takes the server down, and the rows with it.
                LOGGER.error("[bench] {} stopped", rig.mover(), thrown);
                wrong.add("stopped at step " + index + " (" + steps.get(Math.min(index, steps.size() - 1)).name() + "): " + thrown);
                finish();
            }
        }

        private void advance(Clock.Reading now) {
            if (clock.close(now, samples)) {
                Moved moved = hall.moved(windowStep.load());
                if (clock.timed()) {
                    samples.drawn += moved.drawn();
                    samples.arrived += moved.arrived();
                } else {
                    samples.arrivedWarmingUp += moved.arrived();
                }
                if (samples.count == windowStep.ticks()) {
                    clock.end(samples);
                    close(windowStep);
                    index++;
                    calls = 0;
                    begun = false;
                    if (index == steps.size()) {
                        finish();
                        return;
                    }
                    samples = new Samples(steps.get(index).ticks());
                }
            }
            Step step = steps.get(index);
            if (!begun) {
                begun = true;
                if (step.before() != null) {
                    step.before().run();
                }
            }
            if (calls < step.warmup()) {
                rig.lookAgain(hall, step, calls, samples.arrivedWarmingUp);
            }
            hall.restore(step.load());
            rig.feed();
            boolean timed = calls >= step.warmup();
            if (calls == step.warmup()) {
                watch.look(step.name() + " " + load(step), step.setting() == null, wrong);
                clock.begin();
            }
            calls++;
            windowStep = step;
            clock.open(timed);
            if (step.notifying()) {
                hall.notifyAll(hall.stores);
            }
        }

        /** A step that has run. It becomes a row at the end, when the baseline is known from both sides. */
        private record Closed(Step step, Samples samples, String rate, double nominal) {
        }

        private void close(Step step) {
            double mean = samples.mean(samples.nanos) / 1_000;
            boolean mover = step.setting() != null;
            // What a source is set to is read while the rig stands; the row is written after it is gone.
            boolean moves = mover && (step.load() == Load.FLOWING || step.load() == Load.HALF);
            closed.add(new Closed(step, samples, mover ? rig.rate(step.setting()) : "",
                    moves ? rig.nominalPerTick(step.setting()) : 0));
            if (mover) {
                judge(step);
            } else if (step.closing()) {
                if (step.notifying()) {
                    notifyingAfter = mean;
                } else {
                    stillAfter = mean;
                }
            } else if (step.notifying()) {
                notifyingMean = mean;
            } else {
                stillMean = mean;
            }
            LOGGER.info("[bench-step] {} {} {}: {} ticks, {} us a tick", rig.mover(), step.name(), load(step), samples.count,
                    String.format(Locale.ROOT, "%.1f", mean));
        }

        private static String load(Step step) {
            return step.setting() == null ? (step.notifying() ? "notifying" : "still") : step.load().name().toLowerCase(Locale.ROOT);
        }

        /** Whether the step just closed did what its row is named for. */
        private void judge(Step step) {
            String row = step.name() + " " + load(step);
            double perTick = samples.arrived / (double) samples.count;
            double nominal = rig.nominalPerTick(step.setting());
            // HALF is held to "moved something" only: how much of the job a mover still does when
            // its near stores are full is what that row is for.
            if ((step.load() == Load.FLOWING || step.load() == Load.HALF) && samples.arrived == 0) {
                wrong.add(row + ": moved nothing in " + samples.count + " ticks, so its time is the time of doing nothing");
            } else if (step.load() == Load.FLOWING && step.setting() == Setting.MATCHED && perTick < HELD * nominal) {
                wrong.add(String.format(Locale.ROOT, "%s: moved %.1f a tick where the job is %.1f, so it is not the matched job",
                        row, perTick, nominal));
            }
            if (rig.conserves() && step.load() != Load.DRY && samples.drawn != samples.arrived) {
                wrong.add(row + ": " + samples.drawn + " left the sources and " + samples.arrived + " reached the receivers");
            }
        }

        /** Every step that ran as a row, once. A run that stopped early has rows without a closing baseline, and says so. */
        private void write() {
            if (written) {
                return;
            }
            written = true;
            for (Closed step : closed) {
                String row = row(step.step(), step.samples(), step.rate(), step.nominal());
                rows.add(row);
                LOGGER.info(row);
            }
        }

        private String row(Step step, Samples samples, String rate, double nominal) {
            double mean = samples.mean(samples.nanos) / 1_000;
            boolean mover = step.setting() != null;
            StringBuilder row = new StringBuilder(String.format(Locale.ROOT, "[bench] mover=%s step=%s load=%s ",
                    rig.mover(), step.name(), load(step))).append(clock.columns(samples));
            double opening = step.notifying() ? notifyingMean : stillMean;
            double closing = step.notifying() ? notifyingAfter : stillAfter;
            if (!mover) {
                if (step.closing()) {
                    row.append(String.format(Locale.ROOT, " mean_before_us=%.1f drift_us=%.1f", opening, mean - opening));
                }
                return row.toString();
            }
            // The baseline wanders while a run goes. A row stands on the middle of its two ends,
            // and half of how far they lie apart is how well the row is known.
            boolean bracketed = !Double.isNaN(closing);
            double baseline = bracketed ? (opening + closing) / 2 : opening;
            double noise = Math.abs(opening - closing) / 2;
            double above = mean - baseline;
            double perTick = samples.arrived / (double) samples.count;
            row.append(String.format(Locale.ROOT, " baseline_us=%.1f above_baseline_us=%.1f", baseline, above));
            row.append(bracketed ? String.format(Locale.ROOT, " noise_us=%.1f", noise) : " noise_us=NOT_MEASURED");
            row.append(String.format(Locale.ROOT, " items_per_tick=%.1f nominal_per_tick=%.1f", perTick, nominal));
            row.append(perTick > 0 ? String.format(Locale.ROOT, " us_per_1000_items=%.2f", above / perTick * 1_000)
                    : " us_per_1000_items=-");
            row.append(String.format(Locale.ROOT, " drawn=%d arrived=%d rate=\"%s\"", samples.drawn, samples.arrived, rate));
            if (bracketed && step.setting() == Setting.MATCHED && step.load() == Load.FLOWING && above < STANDS_OUT * noise) {
                wrong.add(String.format(Locale.ROOT, "matched flowing: %.1f us above a baseline that moved by %.1f us from one end "
                        + "of the run to the other, so what the mover costs is not told from the baseline's wander",
                        above, 2 * noise));
            }
            return row.toString();
        }

        private void takeDown() {
            if (rigStands) {
                rigStands = false;
                rig.remove(hall);
                Watch.sweep(helper.getLevel());
            }
        }

        private void finish() {
            over = true;
            try {
                takeDown();
                hall.clear();
            } catch (Throwable thrown) {
                LOGGER.error("[bench] {} could not be taken down", rig.mover(), thrown);
                wrong.add("the rig could not be taken down: " + thrown);
            }
            write();
        }

        @Override
        public void report() {
            write();
            keep(rig.mover(), rows);
        }
    }

    // ------------------------------------------------------------------ the movers

    interface Rig {
        String mover();

        /** The rows it has, in the order they are run: the heaviest first, so the code is warm for the rest. */
        List<Setting> settings();

        /** Everything a player places and links, on the barrels that already stand. */
        void build(Hall hall);

        void set(Hall hall, Setting setting);

        /** What a source is set to under that setting, read back from what stands where the mod lets it be read. */
        String rate(Setting setting);

        double nominalPerTick(Setting setting);

        /** What the player's power plant does, outside the window. */
        default void feed() {
        }

        /** A look during warm-up at whether the rig does anything at all. */
        default void lookAgain(Hall hall, Step step, int call, long arrivedSoFar) {
        }

        /** Whether an item that leaves a source must be in a receiver by the end of the same tick. */
        default boolean conserves() {
            return false;
        }

        void remove(Hall hall);
    }

    /**
     * Ours: a pad block on the line with a pad on each barrel beside it, one network, items on
     * channel 0, sources only give and receivers only take. Placed and linked through the calls
     * the stress gate uses ({@code LogicPadTests.threeHundredPadsAndFiftyPushersStayCheap}).
     */
    static final class Pads implements Rig {
        private static final List<BlockPos> INJECTORS = List.of(new BlockPos(0, 2, 0), new BlockPos(0, 2, 7));
        private final List<PadFace> senders = new ArrayList<>();
        private final List<PadFace> takers = new ArrayList<>();
        private final List<EnergyInjectorBlockEntity> injectors = new ArrayList<>();
        @Nullable UUID network;

        @Override
        public String mover() {
            return "pads";
        }

        /** Every sender's spread: the bench world's station runs this rig once in each. */
        void spread(Distribution spread) {
            for (PadFace sender : senders) {
                sender.link(ITEMS, TransferKind.ITEM).setDistribution(spread);
            }
        }

        @Override
        public List<Setting> settings() {
            return List.of(Setting.BEST, Setting.MATCHED, Setting.BARE);
        }

        @Override
        public void build(Hall hall) {
            GameTestHelper helper = hall.helper;
            LinkNetworkManager manager = LogicPadTests.manager(helper);
            for (Store store : hall.stores) {
                LogicPadTests.pad(helper, store.mover(), store.toStore());
                if (!(helper.getBlockEntity(store.mover()) instanceof LogicPadBlockEntity padBlock)
                        || padBlock.face(store.toStore()) == null) {
                    throw new GameTestAssertException("the rig: no pad at " + store.mover() + " towards " + store.toStore());
                }
                PadFace face = padBlock.face(store.toStore());
                network = manager.join(face, network);
                (store.source() ? senders : takers).add(face);
            }
            for (PadFace sender : senders) {
                sender.link(ITEMS, TransferKind.ITEM).setRole(false, true);
                sender.link(ITEMS, TransferKind.ITEM).setRedstoneMode(PadAction.OUT, RedstoneMode.ALWAYS);
            }
            for (PadFace taker : takers) {
                taker.link(ITEMS, TransferKind.ITEM).setRole(true, false);
            }
            // Two, because the fastest row spends more in a tick than one injector holds.
            for (BlockPos spot : INJECTORS) {
                helper.setBlock(spot, ModBlocks.ENERGY_INJECTOR.get());
                if (!(helper.getBlockEntity(spot) instanceof EnergyInjectorBlockEntity injector)) {
                    throw new GameTestAssertException("the rig: no injector at " + spot);
                }
                manager.joinInjector(injector, network);
                injectors.add(injector);
            }
            LOGGER.info("[bench] rig pads: {} senders, {} receivers, {} injectors, one network", senders.size(),
                    takers.size(), injectors.size());
        }

        @Override
        public void set(Hall hall, Setting setting) {
            ItemStack tier = setting == Setting.BARE ? ItemStack.EMPTY : ModItems.ULTIMATE_TIER_UPGRADE.toStack();
            for (List<PadFace> pads : List.of(senders, takers)) {
                for (PadFace pad : pads) {
                    pad.upgradeHandler().setStackInSlot(PadFace.SLOT_TIER, tier.copy());
                    PadChannel link = pad.link(ITEMS, TransferKind.ITEM);
                    // At or past the ceiling an amount goes back to following the tier. An item pad
                    // sends at most every few ticks, so "matched" is the same RATE: a stack a tick
                    // carried in one send per wait.
                    link.setAmount(setting == Setting.MATCHED && pads == senders
                            ? MATCHED_AMOUNT * pad.delayStart(TransferKind.ITEM) : Integer.MAX_VALUE);
                    link.setDelay(pad.delayStart(TransferKind.ITEM));
                }
            }
        }

        @Override
        public String rate(Setting setting) {
            PadChannel link = senders.getFirst().link(ITEMS, TransferKind.ITEM);
            String tier = senders.getFirst().upgradeHandler().getStackInSlot(PadFace.SLOT_TIER).isEmpty()
                    ? "no tier" : "ultimate tier";
            // Read off a sender: the bench world's station runs this rig in every spread.
            String spread = link.distribution(PadAction.OUT).name().toLowerCase(Locale.ROOT).replace('_', ' ');
            return link.amount() + " a send, a send every " + link.delayTicks() + " ticks, " + spread + ", " + tier;
        }

        @Override
        public double nominalPerTick(Setting setting) {
            PadChannel link = senders.getFirst().link(ITEMS, TransferKind.ITEM);
            return senders.size() * (double) Math.min(link.amount(), BARREL) / link.delayTicks();
        }

        @Override
        public void feed() {
            for (EnergyInjectorBlockEntity injector : injectors) {
                injector.energyStorage().setEnergy(injector.energyStorage().capacity());
            }
        }

        @Override
        public boolean conserves() {
            return true;
        }

        @Override
        public void remove(Hall hall) {
            GameTestHelper helper = hall.helper;
            for (BlockPos spot : hall.line()) {
                helper.setBlock(spot, Blocks.AIR);
            }
            for (BlockPos spot : INJECTORS) {
                helper.setBlock(spot, Blocks.AIR);
            }
            if (network != null) {
                LogicPadTests.manager(helper).delete(network, LogicPadTests.testPlayer(helper, "bench", 2));
            }
        }
    }

    /**
     * Pipez: an item pipe on every place of the line, laid by a player's clicks from the floor up,
     * the two walls joined by a run of pipe that touches no barrel. A pipe's side towards a source
     * is set to extract through the block's own setter (in the game that is the wrench), and the
     * upgrade and the spread through the pipe's (in the game, its window).
     */
    static final class Pipez implements Rig {
        static final String PIPE = "de.maxhenkel.pipez.blocks.PipeBlock";
        static final String UPGRADES = "de.maxhenkel.pipez.blocks.tileentity.UpgradeTileEntity";
        static final String ITEM_TYPE = "de.maxhenkel.pipez.blocks.tileentity.types.ItemPipeType";
        private static final String SPREAD = UPGRADES + "$Distribution";
        /** From the first wall's line round the end of the hall to the second's, clear of every barrel. */
        private static final List<BlockPos> JOIN = List.of(new BlockPos(2, 2, 2), new BlockPos(1, 2, 2),
                new BlockPos(1, 2, 3), new BlockPos(1, 2, 4), new BlockPos(1, 2, 5), new BlockPos(2, 2, 5));
        private final List<BlockPos> pipes = new ArrayList<>();
        private @Nullable Hall hall;
        private @Nullable Object itemType;

        @Override
        public String mover() {
            return "pipez";
        }

        /** Its best upgrade moves a stack a tick, which IS the matched job: one row for both. */
        @Override
        public List<Setting> settings() {
            return List.of(Setting.MATCHED, Setting.BARE);
        }

        @Override
        public void build(Hall hall) {
            this.hall = hall;
            GameTestHelper helper = hall.helper;
            ServerLevel level = helper.getLevel();
            Block pipe = CompatTests.block("pipez:item_pipe");
            CompatTests.aProfileCacheAsOnARealServer(level.getServer());
            ServerPlayer player = CompatTests.aPlayerWhoCanBeToldThings(helper);
            pipes.addAll(JOIN);
            pipes.addAll(hall.line());
            pipes.sort((a, b) -> Integer.compare(a.getY(), b.getY()));
            for (BlockPos spot : pipes) {
                // On the floor, or on the pipe below it; crouching, or a pipe that is clicked opens.
                CompatTests.click(helper, player, new ItemStack(pipe), spot.below(), Direction.UP, true);
                if (!helper.getBlockState(spot).is(pipe)) {
                    throw new GameTestAssertException("the rig: no pipe at " + spot + ", there is " + helper.getBlockState(spot));
                }
            }
            itemType = itemType();
            int connected = 0;
            for (Store store : hall.stores) {
                BlockPos at = helper.absolutePos(store.mover());
                if (store.source()) {
                    CompatTests.call(PIPE, pipe, "setExtracting", level, at, store.toStore(), true);
                    if (!Boolean.TRUE.equals(CompatTests.call(PIPE, pipe, "isExtracting", level, at, store.toStore()))) {
                        throw new GameTestAssertException("the rig: the pipe at " + store.mover() + " does not extract");
                    }
                }
                if (Boolean.TRUE.equals(CompatTests.call(PIPE, pipe, "isConnected", level, at, store.toStore()))) {
                    connected++;
                }
            }
            if (connected != hall.stores.size()) {
                throw new GameTestAssertException("the rig: " + connected + " of " + hall.stores.size() + " barrels have a pipe on them");
            }
            LOGGER.info("[bench] rig pipez: {} pipes, {} sides extracting, {} barrels connected", pipes.size(),
                    hall.sources.size(), connected);
        }

        @Override
        public void set(Hall hall, Setting setting) {
            ItemStack upgrade = setting == Setting.BARE ? ItemStack.EMPTY
                    : new ItemStack(CompatTests.item("pipez:ultimate_upgrade"));
            for (Store store : hall.sources) {
                BlockEntity pipe = hall.helper.getBlockEntity(store.mover());
                // The spread is left alone: a pipe sends to the nearest, and one without an upgrade can do nothing else.
                CompatTests.call(UPGRADES, pipe, "setUpgradeItem", store.toStore(), upgrade.copy());
            }
        }

        static Object itemType() {
            try {
                return CompatTests.foreign(ITEM_TYPE).getField("INSTANCE").get(null);
            } catch (ReflectiveOperationException thrown) {
                throw new GameTestAssertException("no " + ITEM_TYPE + ".INSTANCE: another version of the mod?");
            }
        }

        @SuppressWarnings({"unchecked", "rawtypes"})
        static Object spread(String name) {
            return Enum.valueOf((Class) CompatTests.foreign(SPREAD), name);
        }

        /** Where a pulling side sends to, in the mod's own word. */
        static String spreadAt(BlockEntity pipe, Direction side, Object itemType) {
            return String.valueOf(CompatTests.call(UPGRADES, pipe, "getDistribution", side, itemType))
                    .toLowerCase(Locale.ROOT).replace('_', ' ');
        }

        private int read(String what) {
            Store store = hall.sources.getFirst();
            BlockEntity pipe = hall.helper.getBlockEntity(store.mover());
            return (Integer) CompatTests.call(ITEM_TYPE, itemType, what, pipe, store.toStore());
        }

        @Override
        public String rate(Setting setting) {
            Store store = hall.sources.getFirst();
            return read("getRate") + " a pull, a pull every " + read("getSpeed") + " ticks, "
                    + spreadAt(hall.helper.getBlockEntity(store.mover()), store.toStore(), itemType)
                    + (setting == Setting.BARE ? ", no upgrade (as placed)" : ", Ultimate Upgrade");
        }

        @Override
        public double nominalPerTick(Setting setting) {
            return hall.sources.size() * (double) Math.min(read("getRate"), BARREL) / read("getSpeed");
        }

        @Override
        public void remove(Hall hall) {
            for (BlockPos spot : pipes) {
                hall.helper.setBlock(spot, Blocks.AIR);
            }
        }
    }

    /**
     * Logistics Network: a node on every barrel, put there by a player's crouching click with the
     * node item, all on one network, channel 0 switched on for items. Joining the network, the
     * channel's settings and the upgrade go through the calls the mod's own window makes.
     */
    static final class LogisticsNetwork implements Rig {
        private static final String BASE = "me.almana.logisticsnetworks.";
        static final String NODE = BASE + "entity.LogisticsNodeEntity";
        private static final String REGISTRY = BASE + "data.NetworkRegistry";
        private static final String NETWORK = BASE + "data.LogisticsNetwork";
        static final String CHANNEL = BASE + "data.ChannelData";
        static final String UPGRADES = BASE + "upgrade.NodeUpgradeData";
        /** Warm-up ticks after which a rig that has moved nothing has its sources and receivers the wrong way round. */
        private static final int LOOK_AT = 60;
        private final List<Entity> nodes = new ArrayList<>();
        private @Nullable Hall hall;
        private @Nullable UUID network;
        private @Nullable Setting standing;
        /** Which of the mod's two modes takes OUT of the block a node is on; found by looking, not assumed. */
        private String giving = "EXPORT";
        private boolean turned;

        @Override
        public String mover() {
            return "logisticsnetworks";
        }

        @Override
        public List<Setting> settings() {
            return List.of(Setting.BEST, Setting.MATCHED, Setting.BARE);
        }

        @Override
        public void build(Hall hall) {
            this.hall = hall;
            GameTestHelper helper = hall.helper;
            ServerLevel level = helper.getLevel();
            CompatTests.aProfileCacheAsOnARealServer(level.getServer());
            ServerPlayer player = CompatTests.aPlayerWhoCanBeToldThings(helper);
            for (Store store : hall.stores) {
                nodes.add(node(helper, player, store.at(), store.toStore().getOpposite()));
            }
            network = join(level, player.getUUID(), nodes);
            LOGGER.info("[bench] rig logisticsnetworks: {} nodes on one network", nodes.size());
        }

        /** A node on that block, put there by the player's crouching click on one of its faces. */
        static Entity node(GameTestHelper helper, ServerPlayer player, BlockPos on, Direction face) {
            Class<?> nodeType = CompatTests.foreign(NODE);
            CompatTests.click(helper, player, new ItemStack(CompatTests.item("logisticsnetworks:logistics_node")), on, face, true);
            BlockPos at = helper.absolutePos(on);
            List<Entity> here = helper.getLevel().getEntities((Entity) null, new AABB(at).inflate(0.5),
                    entity -> nodeType.isInstance(entity) && at.equals(CompatTests.call(NODE, entity, "getAttachedPos")));
            if (here.size() != 1) {
                throw new GameTestAssertException("the rig: " + here.size() + " nodes on the block at " + on
                        + " after a crouching click with the node item");
            }
            return here.getFirst();
        }

        /** A new network with all of those nodes on it. */
        static UUID join(ServerLevel level, UUID owner, List<Entity> nodes) {
            Object registry = registry(level);
            Object made = CompatTests.call(REGISTRY, registry, "createNetwork", "bench", owner);
            UUID network = (UUID) CompatTests.call(NETWORK, made, "getId");
            for (Entity node : nodes) {
                CompatTests.call(NODE, node, "setNetworkId", network);
                CompatTests.call(NODE, node, "setNetworkName", CompatTests.call(NETWORK, made, "getName"));
                CompatTests.call(NODE, node, "setNetworkColor", CompatTests.call(NETWORK, made, "getColor"));
                CompatTests.call(REGISTRY, registry, "addNodeToNetwork", network, node.getUUID());
            }
            return network;
        }

        private static Object registry(ServerLevel level) {
            return CompatTests.call(REGISTRY, null, "get", level);
        }

        /** The channels of its nodes were set to something else: what the mod's window says after a change. */
        static void changed(ServerLevel level, UUID network) {
            CompatTests.call(REGISTRY, registry(level), "invalidateNetwork", network);
        }

        static void takeDown(ServerLevel level, @Nullable UUID network, List<Entity> nodes) {
            for (Entity node : nodes) {
                node.discard();
            }
            if (network != null) {
                CompatTests.call(REGISTRY, registry(level), "deleteNetwork", network);
            }
        }

        @Override
        public void set(Hall hall, Setting setting) {
            standing = setting;
            ItemStack upgrade = switch (setting) {
                case BARE -> ItemStack.EMPTY;
                // The cheapest upgrade that lets a channel send every tick, and the dearest.
                case MATCHED -> new ItemStack(CompatTests.item("logisticsnetworks:diamond_upgrade"));
                case BEST -> new ItemStack(CompatTests.item("logisticsnetworks:netherite_upgrade"));
            };
            // As placed a channel moves 8 every 20 ticks; 10,000 is the netherite upgrade's ceiling.
            int batch = switch (setting) {
                case BARE -> 8;
                case MATCHED -> MATCHED_AMOUNT;
                case BEST -> 10_000;
            };
            int delay = setting == Setting.BARE ? 20 : 1;
            Object items = constant("data.ChannelType", "ITEM");
            Object spread = constant("data.DistributionMode", setting == Setting.BARE ? "PRIORITY" : "NEAREST_FIRST");
            Object gives = constant("data.ChannelMode", giving);
            Object takes = constant("data.ChannelMode", giving.equals("EXPORT") ? "IMPORT" : "EXPORT");
            for (int index = 0; index < nodes.size(); index++) {
                Entity node = nodes.get(index);
                CompatTests.call(NODE, node, "setUpgradeItem", 0, upgrade.copy());
                Object channel = CompatTests.call(NODE, node, "getChannel", 0);
                CompatTests.call(CHANNEL, channel, "setEnabled", true);
                CompatTests.call(CHANNEL, channel, "setType", items);
                CompatTests.call(CHANNEL, channel, "setMode", hall.stores.get(index).source() ? gives : takes);
                CompatTests.call(CHANNEL, channel, "setBatchSize", batch);
                CompatTests.call(CHANNEL, channel, "setTickDelay", delay);
                CompatTests.call(CHANNEL, channel, "setDistributionMode", spread);
            }
            changed(hall.helper.getLevel(), network);
        }

        @SuppressWarnings({"unchecked", "rawtypes"})
        static Object constant(String type, String name) {
            return Enum.valueOf((Class) CompatTests.foreign(BASE + type), name);
        }

        @Override
        public void lookAgain(Hall hall, Step step, int call, long arrivedSoFar) {
            if (!turned && step.load() == Load.FLOWING && call == LOOK_AT && arrivedSoFar == 0) {
                turned = true;
                giving = "IMPORT";
                set(hall, standing);
                LOGGER.info("[bench] rig logisticsnetworks: nothing moved in {} ticks with the sources on EXPORT; "
                        + "they are on IMPORT now", LOOK_AT);
            }
        }

        private Object source() {
            for (int index = 0; index < nodes.size(); index++) {
                if (hall.stores.get(index).source()) {
                    return CompatTests.call(NODE, nodes.get(index), "getChannel", 0);
                }
            }
            throw new GameTestAssertException("the rig: no source");
        }

        @Override
        public String rate(Setting setting) {
            Object channel = source();
            Object tier = CompatTests.call(UPGRADES, null, "getUpgradeTier", nodes.getFirst());
            return CompatTests.call(CHANNEL, channel, "getBatchSize") + " a send, a send every "
                    + CompatTests.call(CHANNEL, channel, "getTickDelay") + " ticks, "
                    + String.valueOf(CompatTests.call(CHANNEL, channel, "getDistributionMode")).toLowerCase(Locale.ROOT)
                    + ", upgrade tier " + tier + ", sources on " + giving;
        }

        @Override
        public double nominalPerTick(Setting setting) {
            Object channel = source();
            int batch = (Integer) CompatTests.call(CHANNEL, channel, "getBatchSize");
            int delay = (Integer) CompatTests.call(CHANNEL, channel, "getTickDelay");
            return hall.sources.size() * (double) Math.min(batch, BARREL) / Math.max(1, delay);
        }

        @Override
        public void remove(Hall hall) {
            takeDown(hall.helper.getLevel(), network, nodes);
        }
    }
}
