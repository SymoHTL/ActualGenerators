package dev.symo.actualgenerators.gametest;

import com.mojang.logging.LogUtils;
import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.datagen.ModGameTestStructureProvider;
import dev.symo.actualgenerators.logistics.EnergyInjectorBlockEntity;
import dev.symo.actualgenerators.logistics.LinkNetworkManager;
import dev.symo.actualgenerators.logistics.LinkPortBlockEntity;
import dev.symo.actualgenerators.logistics.PortChannel;
import dev.symo.actualgenerators.logistics.PortFace;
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
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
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
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

import static dev.symo.actualgenerators.gametest.LinkPortTests.ITEMS;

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
 */
@EventBusSubscriber(modid = ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class PipeBenchmark {
    /** Set by the {@code -Pbench} run in build.gradle. */
    static final String SWITCH = "actualgenerators.bench";
    private static final String NAMESPACE = ModGameTestStructureProvider.BENCH_NAMESPACE;
    private static final String HALL = ModGameTestStructureProvider.HALL;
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
    private static final double STANDS_OUT = 3;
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
        if (Boolean.getBoolean(SWITCH)) {
            event.register(PipeBenchmark.class);
        }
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
        Run run = new Run(helper, Hall.raise(helper), rig);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, false, ServerTickEvent.Pre.class, run.listener);
        helper.runAtTickTime(run.length() + 20, () -> {
            NeoForge.EVENT_BUS.unregister(run.listener);
            run.report();
            if (!run.over) {
                helper.fail(rig.mover() + ": the run was not over when its last tick had passed");
            }
            if (!run.wrong.isEmpty()) {
                helper.fail(rig.mover() + ": " + String.join("; ", run.wrong));
            }
            helper.succeed();
        });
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
     * the mover stands on, so a pipe or a port block there has a barrel north and south of it.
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
            helper.killAllEntitiesOfClass(ItemEntity.class);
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
    }

    private static final class Samples {
        final long[] nanos;
        final long[] bytes;
        final long[] cpuNanos;
        int count;
        long drawn;
        long arrived;
        long arrivedWarmingUp;

        Samples(int ticks) {
            nanos = new long[ticks];
            bytes = new long[ticks];
            cpuNanos = new long[ticks];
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

    /** One mover's run: its steps in order, one server tick at a time. */
    private static final class Run {
        final GameTestHelper helper;
        final Hall hall;
        final Rig rig;
        final List<Step> steps = new ArrayList<>();
        final List<Closed> closed = new ArrayList<>();
        final List<String> rows = new ArrayList<>();
        final List<String> wrong = new ArrayList<>();
        final Counters counters = new Counters();
        final Consumer<ServerTickEvent.Pre> listener = event -> tick();

        int index;
        int calls;
        Samples samples;
        boolean begun;
        boolean over;

        boolean windowOpen;
        boolean windowTimed;
        Step windowStep;
        long windowStart;
        long windowBytes;
        long windowCpu;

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
            steps.add(new Step(BEFORE, null, Load.NONE, false, settled ? WARMUP : SETTLE, TICKS, null));
            steps.add(new Step(BEFORE, null, Load.NONE, true, WARMUP, TICKS, null));
            settled = true;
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

        int length() {
            int length = 2;
            for (Step step : steps) {
                length += step.warmup() + step.ticks();
            }
            return length;
        }

        private void tick() {
            if (over) {
                return;
            }
            long now = System.nanoTime();
            long bytes = counters.allocated();
            long cpu = counters.cpu();
            try {
                advance(now, bytes, cpu);
            } catch (Throwable thrown) {
                // An exception out of a tick event takes the server down, and the rows with it.
                LOGGER.error("[bench] {} stopped", rig.mover(), thrown);
                wrong.add("stopped at step " + index + " (" + steps.get(Math.min(index, steps.size() - 1)).name() + "): " + thrown);
                finish();
            }
        }

        private void advance(long now, long bytes, long cpu) {
            if (windowOpen) {
                Moved moved = hall.moved(windowStep.load());
                if (windowTimed) {
                    samples.nanos[samples.count] = now - windowStart;
                    samples.bytes[samples.count] = bytes - windowBytes;
                    samples.cpuNanos[samples.count] = cpu - windowCpu;
                    samples.count++;
                    samples.drawn += moved.drawn();
                    samples.arrived += moved.arrived();
                } else {
                    samples.arrivedWarmingUp += moved.arrived();
                }
                windowOpen = false;
                if (samples.count == windowStep.ticks()) {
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
            calls++;
            if (timed) {
                pace();
            }
            windowStep = step;
            windowTimed = timed;
            windowOpen = true;
            windowBytes = counters.allocated();
            windowCpu = counters.cpu();
            windowStart = System.nanoTime();
            if (step.notifying()) {
                hall.notifyAll(hall.stores);
            }
        }

        private void pace() {
            long left = windowStart + PERIOD_NANOS - System.nanoTime();
            if (left > 0) {
                try {
                    Thread.sleep(left / 1_000_000, (int) (left % 1_000_000));
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                }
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
            StringBuilder row = new StringBuilder(String.format(Locale.ROOT,
                    "[bench] mover=%s step=%s load=%s ticks=%d mean_us=%.1f median_us=%.1f p95_us=%.1f p99_us=%.1f max_us=%.1f"
                            + " over_50ms=%d",
                    rig.mover(), step.name(), load(step), samples.count, mean, samples.at(0.5) / 1_000.0,
                    samples.at(0.95) / 1_000.0, samples.at(0.99) / 1_000.0, samples.at(1) / 1_000.0,
                    samples.longerThan(LONG_TICK_NANOS)));
            row.append(counters.allocated() < 0 ? " alloc_kb=NOT_MEASURED"
                    : String.format(Locale.ROOT, " alloc_kb=%.1f", samples.mean(samples.bytes) / 1_024));
            row.append(counters.cpu() < 0 ? " cpu_all_us=NOT_MEASURED"
                    : String.format(Locale.ROOT, " cpu_all_us=%.1f", samples.mean(samples.cpuNanos) / 1_000));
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

        void report() {
            write();
            Path file = FMLPaths.GAMEDIR.get().resolve("bench").resolve("pipes-" + RUN_STAMP + ".txt");
            try {
                Files.createDirectories(file.getParent());
                Files.write(file, rows, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
                LOGGER.info("[bench] {}: {} rows in {}", rig.mover(), rows.size(), file);
            } catch (IOException thrown) {
                LOGGER.warn("[bench] the rows of {} are in the log only: {}", rig.mover(), thrown.toString());
            }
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

    /** A click of a player's main hand on one face of a block. */
    private static void click(GameTestHelper helper, ServerPlayer player, ItemStack stack, BlockPos on, Direction face,
                              boolean crouching) {
        ServerLevel level = helper.getLevel();
        BlockPos clicked = helper.absolutePos(on);
        Vec3 stance = Vec3.atBottomCenterOf(clicked).relative(face, 2);
        player.moveTo(stance.x, stance.y, stance.z, face.getOpposite().toYRot(), 0);
        player.setShiftKeyDown(crouching);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(clicked).relative(face, 0.5), face, clicked, false);
        try {
            player.gameMode.useItemOn(player, level, stack, InteractionHand.MAIN_HAND, hit);
        } catch (RuntimeException thrown) {
            // As in CompatTests.place: a click that dies leaves the level collecting block snapshots.
            level.captureBlockSnapshots = false;
            level.capturedBlockSnapshots.clear();
            throw new GameTestAssertException("a click with " + stack.getItem() + " on " + on + " threw " + thrown);
        }
    }

    /**
     * Ours: a port block on the line with a pad on each barrel beside it, one network, items on
     * channel 0, sources only give and receivers only take. Placed and linked through the calls
     * the stress gate uses ({@code LinkPortTests.threeHundredPadsAndFiftyPushersStayCheap}).
     */
    static final class Pads implements Rig {
        private static final List<BlockPos> INJECTORS = List.of(new BlockPos(0, 2, 0), new BlockPos(0, 2, 7));
        private final List<PortFace> senders = new ArrayList<>();
        private final List<PortFace> takers = new ArrayList<>();
        private final List<EnergyInjectorBlockEntity> injectors = new ArrayList<>();
        @Nullable UUID network;
        private @Nullable LinkNetworkManager manager;

        @Override
        public String mover() {
            return "pads";
        }

        @Override
        public List<Setting> settings() {
            return List.of(Setting.BEST, Setting.MATCHED, Setting.BARE);
        }

        @Override
        public void build(Hall hall) {
            GameTestHelper helper = hall.helper;
            LinkNetworkManager manager = LinkPortTests.manager(helper);
            this.manager = manager;
            for (Store store : hall.stores) {
                LinkPortTests.pad(helper, store.mover(), store.toStore());
                if (!(helper.getBlockEntity(store.mover()) instanceof LinkPortBlockEntity port)
                        || port.face(store.toStore()) == null) {
                    throw new GameTestAssertException("the rig: no pad at " + store.mover() + " towards " + store.toStore());
                }
                PortFace face = port.face(store.toStore());
                network = manager.join(face, network);
                (store.source() ? senders : takers).add(face);
            }
            manager.setChannelKind(network, ITEMS, TransferKind.ITEM, true);
            for (PortFace sender : senders) {
                sender.link(ITEMS, TransferKind.ITEM).setRole(false, true);
            }
            for (PortFace taker : takers) {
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
            for (List<PortFace> pads : List.of(senders, takers)) {
                for (PortFace pad : pads) {
                    pad.upgradeHandler().setStackInSlot(PortFace.SLOT_TIER, tier.copy());
                    PortChannel link = pad.link(ITEMS, TransferKind.ITEM);
                    // At or past the ceiling an amount goes back to following the tier. An item pad
                    // sends at most every few ticks, so "matched" is the same RATE: a stack a tick
                    // carried in one send per wait.
                    link.setAmount(setting == Setting.MATCHED && pads == senders
                            ? MATCHED_AMOUNT * pad.delayFloor(TransferKind.ITEM) : Integer.MAX_VALUE);
                    link.setDelay(0);
                }
            }
        }

        @Override
        public String rate(Setting setting) {
            PortChannel link = senders.getFirst().link(ITEMS, TransferKind.ITEM);
            String tier = senders.getFirst().upgradeHandler().getStackInSlot(PortFace.SLOT_TIER).isEmpty()
                    ? "no tier" : "ultimate tier";
            // Read off the network: the bench world's station runs this rig in every spread.
            String spread = manager == null ? "?" : manager.channelDistribution(network, ITEMS, TransferKind.ITEM)
                    .name().toLowerCase(Locale.ROOT).replace('_', ' ');
            return link.amount() + " a send, a send every " + link.delayTicks() + " ticks, " + spread + ", " + tier;
        }

        @Override
        public double nominalPerTick(Setting setting) {
            PortChannel link = senders.getFirst().link(ITEMS, TransferKind.ITEM);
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
                LinkPortTests.manager(helper).delete(network, LinkPortTests.testPlayer(helper, "bench", 2));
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
        private static final String PIPE = "de.maxhenkel.pipez.blocks.PipeBlock";
        private static final String UPGRADES = "de.maxhenkel.pipez.blocks.tileentity.UpgradeTileEntity";
        private static final String ITEM_TYPE = "de.maxhenkel.pipez.blocks.tileentity.types.ItemPipeType";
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
                click(helper, player, new ItemStack(pipe), spot.below(), Direction.UP, true);
                if (!helper.getBlockState(spot).is(pipe)) {
                    throw new GameTestAssertException("the rig: no pipe at " + spot + ", there is " + helper.getBlockState(spot));
                }
            }
            try {
                itemType = CompatTests.foreign(ITEM_TYPE).getField("INSTANCE").get(null);
            } catch (ReflectiveOperationException thrown) {
                throw new GameTestAssertException("no " + ITEM_TYPE + ".INSTANCE: another version of the mod?");
            }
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
            Object spread = spread(setting == Setting.BARE ? "ROUND_ROBIN" : "NEAREST");
            for (Store store : hall.sources) {
                BlockEntity pipe = hall.helper.getBlockEntity(store.mover());
                CompatTests.call(UPGRADES, pipe, "setUpgradeItem", store.toStore(), upgrade.copy());
                CompatTests.call(UPGRADES, pipe, "setDistribution", store.toStore(), itemType, spread);
            }
        }

        @SuppressWarnings({"unchecked", "rawtypes"})
        private static Object spread(String name) {
            return Enum.valueOf((Class) CompatTests.foreign(SPREAD), name);
        }

        private int read(String what) {
            Store store = hall.sources.getFirst();
            BlockEntity pipe = hall.helper.getBlockEntity(store.mover());
            return (Integer) CompatTests.call(ITEM_TYPE, itemType, what, pipe, store.toStore());
        }

        @Override
        public String rate(Setting setting) {
            return read("getRate") + " a pull, a pull every " + read("getSpeed") + " ticks, "
                    + (setting == Setting.BARE ? "round robin, no upgrade (as placed)" : "nearest first, Ultimate Upgrade");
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
        private static final String NODE = BASE + "entity.LogisticsNodeEntity";
        private static final String REGISTRY = BASE + "data.NetworkRegistry";
        private static final String NETWORK = BASE + "data.LogisticsNetwork";
        private static final String CHANNEL = BASE + "data.ChannelData";
        private static final String UPGRADES = BASE + "upgrade.NodeUpgradeData";
        /** Warm-up ticks after which a rig that has moved nothing has its sources and receivers the wrong way round. */
        private static final int LOOK_AT = 60;
        private final List<Entity> nodes = new ArrayList<>();
        private @Nullable Hall hall;
        private @Nullable Object registry;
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
            Item nodeItem = CompatTests.item("logisticsnetworks:logistics_node");
            Class<?> nodeType = CompatTests.foreign(NODE);
            CompatTests.aProfileCacheAsOnARealServer(level.getServer());
            ServerPlayer player = CompatTests.aPlayerWhoCanBeToldThings(helper);
            for (Store store : hall.stores) {
                click(helper, player, new ItemStack(nodeItem), store.at(), store.toStore().getOpposite(), true);
                BlockPos at = helper.absolutePos(store.at());
                List<Entity> here = level.getEntities((Entity) null, new AABB(at).inflate(0.5),
                        entity -> nodeType.isInstance(entity) && at.equals(CompatTests.call(NODE, entity, "getAttachedPos")));
                if (here.size() != 1) {
                    throw new GameTestAssertException("the rig: " + here.size() + " nodes on the barrel at " + store.at()
                            + " after a crouching click with the node item");
                }
                nodes.add(here.getFirst());
            }
            registry = CompatTests.call(REGISTRY, null, "get", level);
            Object made = CompatTests.call(REGISTRY, registry, "createNetwork", "bench", player.getUUID());
            network = (UUID) CompatTests.call(NETWORK, made, "getId");
            for (Entity node : nodes) {
                CompatTests.call(NODE, node, "setNetworkId", network);
                CompatTests.call(NODE, node, "setNetworkName", CompatTests.call(NETWORK, made, "getName"));
                CompatTests.call(NODE, node, "setNetworkColor", CompatTests.call(NETWORK, made, "getColor"));
                CompatTests.call(REGISTRY, registry, "addNodeToNetwork", network, node.getUUID());
            }
            LOGGER.info("[bench] rig logisticsnetworks: {} nodes on one network", nodes.size());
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
            CompatTests.call(REGISTRY, registry, "invalidateNetwork", network);
        }

        @SuppressWarnings({"unchecked", "rawtypes"})
        private static Object constant(String type, String name) {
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
            for (Entity node : nodes) {
                node.discard();
            }
            if (registry != null && network != null) {
                CompatTests.call(REGISTRY, registry, "deleteNetwork", network);
            }
        }
    }
}
