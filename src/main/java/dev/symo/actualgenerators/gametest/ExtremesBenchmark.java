package dev.symo.actualgenerators.gametest;

import com.mojang.logging.LogUtils;
import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.gametest.PipeBenchmark.Clock;
import dev.symo.actualgenerators.gametest.PipeBenchmark.Samples;
import dev.symo.actualgenerators.machine.Halt;
import dev.symo.actualgenerators.machine.MachineBlockEntity;
import dev.symo.actualgenerators.machine.RedstoneMode;
import dev.symo.actualgenerators.processing.ResonanceCrusherBlockEntity;
import dev.symo.actualgenerators.storage.LayeredTank;
import dev.symo.actualgenerators.world.ArcPylonBlockEntity;
import dev.symo.actualgenerators.world.HarvesterBlockEntity;
import dev.symo.actualgenerators.world.PumpBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * What a machine of ours costs where it has the most to do, for the mod is built to perform at the
 * extremes of a modded game: {@code ./gradlew runGameTestServer -Pbench=extremes:farm}
 * (or crushers, mobs, lake). The builds are the showroom's own.
 *
 * <p>Each is timed at rest first and then at work. Where other things work beside our machine there is a phase between the two
 * in which the harness does our machine's work, which costs none, so that the last less the one before it is ours: the field of
 * {@link ExtremeFarm} that grows, the room of {@link ExtremeMobFarm} that fills. What a tick made stands beside each.
 *
 * <p>Of the mob farm that difference is not ours alone: what the harness takes is gone in the tick it came, and what the pylon strikes
 * lived until then and lies dying for a second, all of which the game ticks. It is the most the pylon can have cost.
 *
 * <p>Nothing here asserts a time. A run fails when it is no measurement: a crop that is gone, a field that does not grow, a machine
 * that did not do what its build is made for.
 */
@EventBusSubscriber(modid = ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class ExtremesBenchmark {
    /** The scenario's name, in {@code -Pbench=extremes} and in every row. */
    static final String EXTREMES = "extremes";
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final int ROUNDS = 3;
    private static final int TICKS = 500;
    /** Until the crops of a field left alone are all ripe, and until an Overclock Upgrade is warm. */
    private static final int WARMUP = 1_200;
    /** Until a build that has come to rest is at rest. */
    private static final int CALM = 200;
    private static final int NO_AUTOSAVE = 100_000;
    private static final int TIMEOUT = 60_000;
    private static final long SLOW = 50_000_000;
    /** What a machine has to do of the work its build is made for, or the row is none of it. */
    private static final double NEARLY_ALL = 0.95;
    /** A store stands a tick after it is laid, and is filled then. */
    private static final int STORES_STAND = 5;

    private ExtremesBenchmark() {
    }

    @SubscribeEvent
    public static void register(RegisterGameTestsEvent event) {
        String wanted = PipeBenchmark.wanted();
        for (Method test : ExtremesBenchmark.class.getDeclaredMethods()) {
            if (test.isAnnotationPresent(GameTest.class)
                    && (wanted.equals(EXTREMES) || wanted.equalsIgnoreCase(EXTREMES + ":" + test.getName()))) {
                event.register(test);
            }
        }
    }

    @GameTest(templateNamespace = PipeBenchmark.NAMESPACE, template = PipeBenchmark.HALL, batch = "extremesFarm", timeoutTicks = TIMEOUT)
    public static void farm(GameTestHelper helper) {
        PipeBenchmark.drive(helper, new Run("farm", new Farm(helper, new ExtremeFarm())));
    }

    @GameTest(templateNamespace = PipeBenchmark.NAMESPACE, template = PipeBenchmark.HALL, batch = "extremesCrushers", timeoutTicks = TIMEOUT)
    public static void crushers(GameTestHelper helper) {
        PipeBenchmark.drive(helper, new Run("crushers", new Crushers(helper, new ExtremeCrushers())));
    }

    @GameTest(templateNamespace = PipeBenchmark.NAMESPACE, template = PipeBenchmark.HALL, batch = "extremesMobs", timeoutTicks = TIMEOUT)
    public static void mobs(GameTestHelper helper) {
        PipeBenchmark.drive(helper, new Run("mobs", new Mobs(helper, new ExtremeMobFarm())));
    }

    @GameTest(templateNamespace = PipeBenchmark.NAMESPACE, template = PipeBenchmark.HALL, batch = "extremesLake", timeoutTicks = TIMEOUT)
    public static void lake(GameTestHelper helper) {
        PipeBenchmark.drive(helper, new Run("lake", new Lake(helper, new ExtremeLake())));
    }

    /** What a build does while it is timed: its lever pulled or as it was laid, and the ticks before the first that counts. */
    private record Phase(String word, boolean pulled, int warmup) {
        static final Phase AT_REST = new Phase("at_rest", false, CALM);
    }

    /** One build as the benchmark sees it. */
    private abstract static class Subject<B extends ExtremeBuild> {
        private static final int CHUNK = 39;
        private static final int HELD = 8;
        final ServerLevel level;
        final B build;
        final HeldChunks held;
        private final Map<String, Long> totals = new LinkedHashMap<>();
        private boolean pulled;

        Subject(GameTestHelper helper, B build) {
            this.build = build;
            level = helper.getLevel();
            held = new HeldChunks(helper, CHUNK, CHUNK);
            held.hold(HELD);
            Vec3i size = build.claim();
            BlockPos centre = new ChunkPos(CHUNK, CHUNK).getMiddleBlockPosition(0);
            int ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING, centre.getX(), centre.getZ());
            build.withoutSource();
            build.build(level, new BlockPos(centre.getX() - size.getX() / 2, ground - 2, centre.getZ() - size.getZ() / 2));
        }

        abstract List<Phase> phases();

        /** The machines whose reasons for standing still are counted. */
        abstract List<? extends MachineBlockEntity> machines();

        void enter(Phase phase) {
            if (pulled != phase.pulled()) {
                LogicPadTests.rightClick(build.helper(), LogicPadTests.testPlayer(build.helper(), "bench", 2), build.lever(), false);
                pulled = !pulled;
            }
        }

        /** Between two ticks, where the clock stands still: counts what the last one did, and throws where that is no measurement. */
        abstract void look(Phase phase);

        /** What a tick of a round came to, by the names in {@link #totals}; what is wrong with it, or null. */
        abstract @Nullable String wrong(Phase phase, Map<String, Double> aTick);

        /** So much more of something than before. */
        final void add(String name, long more) {
            totals.merge(name, more, Long::sum);
        }

        /** What a store holds now; what comes out of one is counted below nought. */
        final void holds(String name, long now) {
            totals.put(name, now);
        }

        final Map<String, Long> totals() {
            holds("fe_per_tick", -build.vault().vault().held());
            return Map.copyOf(totals);
        }
    }

    private static final class Farm extends Subject<ExtremeFarm> {
        /** The lever on, the Harvester held: the harness takes what is ripe. */
        private static final Phase GROWING = new Phase("growing", true, WARMUP);
        private static final Phase HARVESTED = new Phase("harvested", true, WARMUP);
        private final List<BlockPos> crops;
        private final HarvesterBlockEntity harvester;
        private final int[] ages;

        Farm(GameTestHelper helper, ExtremeFarm farm) {
            super(helper, farm);
            harvester = farm.harvester();
            crops = farm.crops().stream().map(farm.helper()::absolutePos).toList();
            ages = new int[crops.size()];
        }

        @Override
        List<Phase> phases() {
            return List.of(new Phase(Phase.AT_REST.word(), false, WARMUP), GROWING, HARVESTED);
        }

        @Override
        List<HarvesterBlockEntity> machines() {
            return List.of(harvester);
        }

        @Override
        void enter(Phase phase) {
            super.enter(phase);
            // While the lever is on, held by the very signal that lets it run.
            harvester.setRedstoneMode(phase == GROWING ? RedstoneMode.WITHOUT_SIGNAL : RedstoneMode.WITH_SIGNAL);
        }

        /** The crops taken since the last look, each younger than it was; the harness takes the ripe ones itself when it is its turn. */
        @Override
        void look(Phase phase) {
            int taken = 0;
            int ripe = 0;
            for (int index = 0; index < ages.length; index++) {
                BlockState state = level.getBlockState(crops.get(index));
                if (!(state.getBlock() instanceof CropBlock crop)) {
                    throw new GameTestAssertException("the crop at " + crops.get(index) + " is gone");
                }
                int age = crop.getAge(state);
                if (age < ages[index]) {
                    taken++;
                }
                if (crop.isMaxAge(state)) {
                    ripe++;
                    if (phase == GROWING) {
                        level.setBlock(crops.get(index), crop.getStateForAge(0), Block.UPDATE_ALL);
                        age = 0;
                        taken++;
                    }
                }
                ages[index] = age;
            }
            add("crops_per_tick", taken);
            add("ripe_left", ripe);
            holds("items_per_tick", build.depot().depot().held());
        }

        @Override
        @Nullable String wrong(Phase phase, Map<String, Double> aTick) {
            double taken = aTick.get("crops_per_tick");
            if (phase.pulled() ? taken == 0 : taken > 0) {
                return taken + " crops taken a tick";
            }
            return phase == HARVESTED && aTick.get("items_per_tick") == 0 ? "nothing of what was harvested has arrived in the Depot" : null;
        }
    }

    private static final class Crushers extends Subject<ExtremeCrushers> {
        private static final Phase CRUSHING = new Phase("crushing", true, WARMUP);
        private final List<ResonanceCrusherBlockEntity> crushers;

        Crushers(GameTestHelper helper, ExtremeCrushers wall) {
            super(helper, wall);
            crushers = wall.crushers();
        }

        @Override
        List<Phase> phases() {
            return List.of(Phase.AT_REST, CRUSHING);
        }

        @Override
        List<ResonanceCrusherBlockEntity> machines() {
            return crushers;
        }

        @Override
        void look(Phase phase) {
            holds("ore_per_tick", -build.ore().depot().held());
            holds("items_per_tick", build.dust().depot().held());
        }

        @Override
        @Nullable String wrong(Phase phase, Map<String, Double> aTick) {
            double dust = aTick.get("items_per_tick");
            // Two of an ore at the least; a pad sends every few ticks, so a round may begin or end between two sends.
            int due = 2 * ExtremeCrushers.COLUMNS * ExtremeCrushers.ROWS * ExtremeCrushers.ORE_EACH;
            return phase.pulled() ? dust < due * NEARLY_ALL ? dust + " dust a tick and not " + due : null : dust > 0 ? dust + " dust a tick" : null;
        }
    }

    private static final class Mobs extends Subject<ExtremeMobFarm> {
        /** The lamps out, the Arc Pylon held: the harness takes each mob away in the tick it came. */
        private static final Phase SPAWNING = new Phase("spawning", true, CALM);
        private static final Phase STRUCK = new Phase("struck", true, WARMUP);
        /** Mobs a tick: with fewer the room is no room full of spawners. */
        private static final int FEWEST = 5;
        private final ArcPylonBlockEntity pylon;

        Mobs(GameTestHelper helper, ExtremeMobFarm farm) {
            super(helper, farm);
            pylon = farm.pylon();
        }

        @Override
        List<Phase> phases() {
            return List.of(Phase.AT_REST, SPAWNING, STRUCK);
        }

        @Override
        List<ArcPylonBlockEntity> machines() {
            return List.of(pylon);
        }

        @Override
        void enter(Phase phase) {
            super.enter(phase);
            pylon.setRedstoneMode(phase == SPAWNING ? RedstoneMode.WITH_SIGNAL : RedstoneMode.WITHOUT_SIGNAL);
        }

        /** One that died falls over for a second, and its first tick of that is the one after the arc. */
        @Override
        void look(Phase phase) {
            int gone = 0;
            int alive = 0;
            for (Mob mob : build.mobs()) {
                if (phase != STRUCK) {
                    mob.discard();
                    gone++;
                } else if (mob.isAlive()) {
                    alive++;
                } else if (mob.deathTime == 1) {
                    gone++;
                }
            }
            add("mobs_per_tick", gone);
            add("mobs_left", alive);
            holds("items_per_tick", build.depot().depot().held());
            holds("mb_per_tick", build.tank().tank().held());
        }

        @Override
        @Nullable String wrong(Phase phase, Map<String, Double> aTick) {
            double mobs = aTick.get("mobs_per_tick");
            if (phase.pulled() ? mobs < FEWEST : mobs > 0) {
                return mobs + " mobs a tick";
            }
            return phase == STRUCK && (aTick.get("items_per_tick") == 0 || aTick.get("mb_per_tick") == 0)
                    ? "no loot or no experience has arrived" : null;
        }
    }

    /** The harness pours back what the Pump took, or the lake would be dry before the Pump is warm. */
    private static final class Lake extends Subject<ExtremeLake> {
        private static final Phase DRAINING = new Phase("draining", true, WARMUP);
        private final PumpBlockEntity pump;

        Lake(GameTestHelper helper, ExtremeLake lake) {
            super(helper, lake);
            pump = lake.pump();
        }

        @Override
        List<Phase> phases() {
            return List.of(Phase.AT_REST, DRAINING);
        }

        @Override
        List<PumpBlockEntity> machines() {
            return List.of(pump);
        }

        /** What the last round brought goes out of the tank before the next, or it is full in the end. Not at the very start: nothing stands yet. */
        @Override
        void enter(Phase phase) {
            super.enter(phase);
            if (!phase.pulled()) {
                return;
            }
            LayeredTank tank = build.tank().tank().tank();
            while (!tank.drain(Integer.MAX_VALUE, IFluidHandler.FluidAction.EXECUTE).isEmpty()) {
                // A long's worth goes out by ints.
            }
        }

        @Override
        void look(Phase phase) {
            add("buckets_per_tick", build.pourBack(build.helper()));
            holds("mb_per_tick", build.tank().tank().held());
        }

        @Override
        @Nullable String wrong(Phase phase, Map<String, Double> aTick) {
            double buckets = aTick.get("buckets_per_tick");
            if (phase.pulled() ? buckets < ExtremeLake.BUCKETS * NEARLY_ALL : buckets > 0) {
                return buckets + " buckets a tick" + (phase.pulled() ? " and not " + ExtremeLake.BUCKETS : "");
            }
            return phase.pulled() && aTick.get("mb_per_tick") < ExtremeLake.BUCKETS * 1_000 * NEARLY_ALL
                    ? "only " + aTick.get("mb_per_tick") + " mB of lava a tick have arrived" : null;
        }
    }

    /** What was counted in the timed ticks of a phase, all rounds together. */
    private static final class Counted {
        final List<Samples> samples = new ArrayList<>();
        final Map<String, Double> made = new LinkedHashMap<>();
        long packets;
        long ticks;
        final Map<Halt, Integer> halts = new EnumMap<>(Halt.class);
    }

    private static final class Run implements PipeBenchmark.Timed {
        private record Step(int round, Phase phase) {
        }

        private final String name;
        private final Subject<?> subject;
        private final Clock clock = new Clock();
        private final PairsBenchmark.Watcher near;
        private final List<Step> steps = new ArrayList<>();
        private final Map<Phase, Counted> counted = new LinkedHashMap<>();
        private final List<String> rows = new ArrayList<>();
        private final List<String> wrong = new ArrayList<>();
        private final Field autosave;
        private final int settle = PipeBenchmark.settle(WARMUP);
        private int index;
        private int calls;
        private Samples samples = new Samples(TICKS);
        private final Map<Halt, Integer> halts = new EnumMap<>(Halt.class);
        private Map<String, Long> before = Map.of();
        private long packetsBefore;
        private boolean over;
        private boolean written;

        Run(String name, Subject<?> subject) {
            this.name = name;
            this.subject = subject;
            ExtremeBuild build = subject.build;
            near = new PairsBenchmark.Watcher(subject.level, Vec3.atCenterOf(build.helper().absolutePos(build.viewpoint()))
                    .add(0, build.claim().getY(), 0), false);
            // A round nobody times comes first: the code of every mod is compiled in it.
            for (int round = 0; round <= ROUNDS; round++) {
                for (Phase phase : subject.phases()) {
                    steps.add(new Step(round, phase));
                }
            }
            try {
                autosave = MinecraftServer.class.getDeclaredField("ticksUntilAutosave");
                autosave.setAccessible(true);
            } catch (ReflectiveOperationException | RuntimeException thrown) {
                throw new GameTestAssertException("the rig: no MinecraftServer.ticksUntilAutosave: " + thrown);
            }
        }

        @Override
        public String mover() {
            return name;
        }

        @Override
        public int length() {
            return 10 + settle + steps.stream().mapToInt(step -> step.phase().warmup() + TICKS + 1).sum();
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
        public void tick() {
            if (over) {
                return;
            }
            Clock.Reading now = clock.read();
            try {
                advance(now);
            } catch (Throwable thrown) {
                // An exception out of a tick event takes the server down, and the rows with it.
                LOGGER.error("[bench] {} stopped", mover(), thrown);
                wrong.add("stopped at " + steps.get(Math.min(index, steps.size() - 1)) + " tick " + calls + ": " + thrown);
                finish();
            }
        }

        private int warmup() {
            return index == 0 ? settle : steps.get(index).phase().warmup();
        }

        private void advance(Clock.Reading now) throws IllegalAccessException {
            Step step = steps.get(index);
            clock.close(now, samples);
            if (index == 0 && calls == STORES_STAND) {
                if (subject.build.finishes()) {
                    subject.build.finish();
                }
            }
            if (index > 0 || calls > STORES_STAND) {
                subject.look(step.phase());
            }
            if (calls > warmup()) {
                subject.machines().forEach(machine -> halts.merge(machine.halt(), 1, Integer::sum));
            }
            if (calls == warmup() + TICKS) {
                close(step);
                if (++index == steps.size()) {
                    finish();
                    return;
                }
                step = steps.get(index);
                calls = 0;
                samples = new Samples(TICKS);
            }
            if (calls == 0) {
                autosave.setInt(subject.level.getServer(), NO_AUTOSAVE);
                subject.enter(step.phase());
            }
            if (calls == warmup()) {
                String fault = index == 0 ? subject.build.wrong() : null;
                if (fault != null) {
                    throw new GameTestAssertException(fault);
                }
                halts.clear();
                before = subject.totals();
                packetsBefore = near.packets();
                clock.begin();
            }
            near.tick();
            boolean timed = calls >= warmup();
            calls++;
            clock.open(timed);
        }

        private void close(Step step) {
            clock.end(samples);
            Map<String, Double> aTick = new TreeMap<>();
            subject.totals().forEach((what, now) -> aTick.put(what, (now - before.get(what)) / (double) TICKS));
            long left = subject.build.vault().vault().held();
            LOGGER.info("[bench-step] {} {} round {}: {} us a tick, {}, {} FE left in the vault, {}", name, step.phase().word(), step.round(),
                    String.format(Locale.ROOT, "%.0f", samples.mean(samples.nanos) / 1_000), made(aTick), left, shares(halts));
            if (step.round() == 0) {
                return;
            }
            Counted all = counted.computeIfAbsent(step.phase(), phase -> new Counted());
            all.samples.add(samples);
            aTick.forEach((what, each) -> all.made.merge(what, each / ROUNDS, Double::sum));
            all.packets += near.packets() - packetsBefore;
            all.ticks += TICKS;
            halts.forEach((halt, times) -> all.halts.merge(halt, times, Integer::sum));
            String fault = subject.wrong(step.phase(), aTick);
            if (fault != null) {
                wrong.add(step.phase().word() + " round " + step.round() + ": " + fault);
            }
            if (left == 0) {
                wrong.add("the Flux Vault is empty after " + step.phase().word() + " round " + step.round());
            }
        }

        private static String made(Map<String, Double> aTick) {
            return aTick.entrySet().stream().map(each -> String.format(Locale.ROOT, "%s=%.2f", each.getKey(), each.getValue()))
                    .collect(Collectors.joining(" "));
        }

        /** In how many of a hundred looks a machine stood for a reason, the most of them first. */
        private static String shares(Map<Halt, Integer> halts) {
            double all = halts.values().stream().mapToInt(Integer::intValue).sum();
            return halts.entrySet().stream().sorted(Map.Entry.<Halt, Integer>comparingByValue().reversed())
                    .map(each -> (each.getKey() == Halt.NONE ? "at_work" : each.getKey().name().toLowerCase(Locale.ROOT)) + "="
                            + Math.round(each.getValue() * 100 / all) + "%").collect(Collectors.joining(","));
        }

        private String row(Phase phase, Counted all) {
            Samples together = Samples.together(all.samples);
            List<String> rounds = all.samples.stream().map(each -> String.format(Locale.ROOT, "%.0f", each.mean(each.nanos) / 1_000)).toList();
            return String.format(Locale.ROOT, "[bench] scenario=%s build=%s phase=%s ticks=%d mean_us=%.1f rounds_us=%s p50_us=%.1f p99_us=%.1f max_us=%.1f"
                            + " over_50ms=%d machines=%d %s packets_per_tick=%.1f alloc_kb=%.0f halts=%s",
                    EXTREMES, name, phase.word(), together.count, together.mean(together.nanos) / 1_000, String.join("/", rounds), together.at(0.5) / 1_000.0,
                    together.at(0.99) / 1_000.0, together.at(1) / 1_000.0, together.longerThan(SLOW), subject.machines().size(), made(all.made),
                    all.packets / (double) all.ticks, together.mean(together.bytes) / 1_024, shares(all.halts));
        }

        private void finish() {
            over = true;
            counted.forEach((phase, all) -> rows.add(row(phase, all)));
            try {
                near.leave();
                subject.build.remove();
                subject.held.letGo();
            } catch (Throwable thrown) {
                LOGGER.error("[bench] {} could not be taken down", mover(), thrown);
                wrong.add("the rig could not be taken down: " + thrown);
            }
            wrong.forEach(each -> LOGGER.error("[bench] {} is no measurement: {}", mover(), each));
            write();
        }

        private void write() {
            if (!written) {
                written = true;
                rows.forEach(row -> LOGGER.info("{}", row));
            }
        }

        @Override
        public void report() {
            write();
            PipeBenchmark.keep(EXTREMES + "-" + mover(), rows);
        }
    }
}
