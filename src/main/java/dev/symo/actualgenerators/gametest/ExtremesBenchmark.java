package dev.symo.actualgenerators.gametest;

import com.mojang.logging.LogUtils;
import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.gametest.PipeBenchmark.Clock;
import dev.symo.actualgenerators.gametest.PipeBenchmark.Samples;
import dev.symo.actualgenerators.machine.Halt;
import dev.symo.actualgenerators.machine.RedstoneMode;
import dev.symo.actualgenerators.world.HarvesterBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.slf4j.Logger;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

/**
 *
 * <p>{@link ExtremeFarm}: the field is timed with every crop ripe, then with the harness taking what ripens between two ticks,
 * which costs none, and then with the Harvester and its pad. The third less the second is ours, as far as as many crops grow in
 * both; the rest is what the other mods' growing costs. How many crops a tick are taken stands beside each.
 *
 * <p>Nothing here asserts a time. A run fails when it is no measurement: a crop that is gone, a field that does not grow.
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
    private static final int NO_AUTOSAVE = 100_000;
    private static final int TIMEOUT = 60_000;
    private static final long SLOW = 50_000_000;

    private ExtremesBenchmark() {
    }

    @SubscribeEvent
    public static void register(RegisterGameTestsEvent event) {
        String wanted = PipeBenchmark.wanted();
        if (wanted.equals(EXTREMES) || wanted.startsWith(EXTREMES + ":")) {
            event.register(ExtremesBenchmark.class);
        }
    }

    @GameTest(templateNamespace = PipeBenchmark.NAMESPACE, template = PipeBenchmark.HALL, batch = "extremesFarm", timeoutTicks = TIMEOUT)
    public static void extremesFarm(GameTestHelper helper) {
        PipeBenchmark.drive(helper, new Run(new Farm(helper)));
    }

    /** What the field does while it is timed. */
    private enum Phase {
        /** The lever off, every crop ripe. */
        AT_REST("at_rest"),
        /** The lever on, the Harvester held: the harness takes what is ripe. */
        GROWING("growing"),
        HARVESTED("harvested");

        final String word;

        Phase(String word) {
            this.word = word;
        }
    }

    private static final class Farm {
        private static final int CHUNK = 39;
        private static final int HELD = 8;
        final ServerLevel level;
        final ExtremeFarm station = new ExtremeFarm();
        final HeldChunks held;
        private final List<BlockPos> crops = new ArrayList<>();
        private final HarvesterBlockEntity harvester;
        private int[] ages;
        private boolean on;

        Farm(GameTestHelper helper) {
            level = helper.getLevel();
            held = new HeldChunks(helper, CHUNK, CHUNK);
            held.hold(HELD);
            Vec3i size = station.claim();
            BlockPos centre = new ChunkPos(CHUNK, CHUNK).getMiddleBlockPosition(0);
            int ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING, centre.getX(), centre.getZ());
            station.build(level, new BlockPos(centre.getX() - size.getX() / 2, ground - 2, centre.getZ() - size.getZ() / 2));
            harvester = station.harvester();
            station.crops().forEach(crop -> crops.add(station.helper().absolutePos(crop)));
            ages = new int[crops.size()];
        }

        void enter(Phase phase) {
            if (on == (phase == Phase.AT_REST)) {
                LogicPadTests.rightClick(station.helper(), LogicPadTests.testPlayer(station.helper(), "bench", 2), station.lever(), false);
                on = !on;
            }
            // While the lever is on, held by the very signal that lets it run.
            harvester.setRedstoneMode(phase == Phase.GROWING ? RedstoneMode.WITHOUT_SIGNAL : RedstoneMode.WITH_SIGNAL);
        }

        /** Why the Harvester stands; {@link Halt#NONE} while it is at work. */
        void stand(Map<Halt, Integer> halts) {
            halts.merge(harvester.halt(), 1, Integer::sum);
        }

        /** The crops taken since the last look, each younger than it was; the harness takes the ripe ones itself when it is its turn. */
        Look look(boolean takes) {
            int taken = 0;
            int ripe = 0;
            int gone = 0;
            for (int index = 0; index < ages.length; index++) {
                BlockState state = level.getBlockState(crops.get(index));
                if (!(state.getBlock() instanceof CropBlock crop)) {
                    gone++;
                    continue;
                }
                int age = crop.getAge(state);
                if (age < ages[index]) {
                    taken++;
                }
                if (crop.isMaxAge(state)) {
                    ripe++;
                    if (takes) {
                        level.setBlock(crops.get(index), crop.getStateForAge(0), Block.UPDATE_ALL);
                        age = 0;
                        taken++;
                    }
                }
                ages[index] = age;
            }
            return new Look(taken, ripe, gone);
        }
    }

    private record Look(int taken, int ripe, int gone) {
    }

    /** What was counted in the timed ticks of a phase, all rounds together. */
    private static final class Counted {
        final List<Samples> samples = new ArrayList<>();
        long taken;
        long ripe;
        long stored;
        long power;
        long packets;
        long ticks;
        final Map<Halt, Integer> halts = new EnumMap<>(Halt.class);
    }

    private static final class Run implements PipeBenchmark.Timed {
        private record Step(int round, Phase phase) {
        }

        private final Farm farm;
        private final Clock clock = new Clock();
        private final PairsBenchmark.Watcher near;
        private final List<Step> steps = new ArrayList<>();
        private final Map<Phase, Counted> counted = new EnumMap<>(Phase.class);
        private final List<String> rows = new ArrayList<>();
        private final List<String> wrong = new ArrayList<>();
        private final Field autosave;
        private final int settle = PipeBenchmark.settle(WARMUP);
        private int index;
        private int calls;
        private Samples samples = new Samples(TICKS);
        private final Map<Halt, Integer> halts = new EnumMap<>(Halt.class);
        private long taken;
        private long ripe;
        private long storedBefore;
        private long powerBefore;
        private long packetsBefore;
        private boolean over;
        private boolean written;

        Run(Farm farm) {
            this.farm = farm;
            Vec3i size = farm.station.claim();
            near = new PairsBenchmark.Watcher(farm.level, Vec3.atCenterOf(farm.station.helper().absolutePos(farm.station.viewpoint()))
                    .add(0, size.getY(), 0), false);
            // A round nobody times comes first: the code of every mod is compiled in it.
            for (int round = 0; round <= ROUNDS; round++) {
                for (Phase phase : Phase.values()) {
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
            return "farm";
        }

        @Override
        public int length() {
            return 10 + settle + steps.size() * (WARMUP + TICKS + 1);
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
            return index == 0 ? settle : WARMUP;
        }

        private void advance(Clock.Reading now) throws IllegalAccessException {
            Step step = steps.get(index);
            clock.close(now, samples);
            Look look = farm.look(step.phase() == Phase.GROWING);
            if (calls > warmup()) {
                taken += look.taken();
                ripe += look.ripe();
                farm.stand(halts);
                if (look.gone() > 0) {
                    throw new GameTestAssertException(look.gone() + " crops are gone");
                }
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
                autosave.setInt(farm.level.getServer(), NO_AUTOSAVE);
                farm.enter(step.phase());
            }
            if (calls == warmup()) {
                String fault = index == 0 ? farm.station.wrong() : null;
                if (fault != null) {
                    throw new GameTestAssertException(fault);
                }
                taken = 0;
                ripe = 0;
                halts.clear();
                storedBefore = farm.station.depot().depot().held();
                powerBefore = farm.station.vault().vault().held();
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
            long stored = farm.station.depot().depot().held() - storedBefore;
            long power = powerBefore - farm.station.vault().vault().held();
            LOGGER.info("[bench-step] farm {} round {}: {} us a tick, {} crops a tick, {} ripe at the end of one, {} FE left in the vault, Harvester {}",
                    step.phase().word, step.round(), String.format(Locale.ROOT, "%.0f", samples.mean(samples.nanos) / 1_000),
                    String.format(Locale.ROOT, "%.2f", taken / (double) TICKS), ripe / TICKS, farm.station.vault().vault().held(), shares(halts));
            if (step.round() == 0) {
                return;
            }
            Counted all = counted.computeIfAbsent(step.phase(), phase -> new Counted());
            all.samples.add(samples);
            all.taken += taken;
            all.ripe += ripe;
            all.stored += stored;
            all.power += power;
            all.packets += near.packets() - packetsBefore;
            all.ticks += TICKS;
            halts.forEach((halt, times) -> all.halts.merge(halt, times, Integer::sum));
            if (step.phase() == Phase.AT_REST ? taken > 0 : taken == 0) {
                wrong.add(step.phase().word + " round " + step.round() + ": " + taken + " crops taken");
            }
            if (step.phase() == Phase.HARVESTED && stored == 0) {
                wrong.add("nothing of what was harvested has arrived in the Depot");
            }
            if (farm.station.vault().vault().held() == 0) {
                wrong.add("the Flux Vault is empty after " + step.phase().word + " round " + step.round());
            }
        }

        /** In how many of a hundred looks the Harvester stood for a reason, the most of them first. */
        private static String shares(Map<Halt, Integer> halts) {
            double all = halts.values().stream().mapToInt(Integer::intValue).sum();
            return halts.entrySet().stream().sorted(Map.Entry.<Halt, Integer>comparingByValue().reversed())
                    .map(each -> (each.getKey() == Halt.NONE ? "at_work" : each.getKey().name().toLowerCase(Locale.ROOT)) + "="
                            + Math.round(each.getValue() * 100 / all) + "%").collect(Collectors.joining(","));
        }

        private String row(Phase phase, Counted all) {
            Samples together = Samples.together(all.samples);
            double ticks = all.ticks;
            List<String> rounds = all.samples.stream().map(each -> String.format(Locale.ROOT, "%.0f", each.mean(each.nanos) / 1_000)).toList();
            return String.format(Locale.ROOT, "[bench] scenario=%s build=farm phase=%s ticks=%d mean_us=%.1f rounds_us=%s p50_us=%.1f p99_us=%.1f max_us=%.1f"
                            + " over_50ms=%d crops=%d crops_per_tick=%.2f ripe_left=%.1f items_per_tick=%.1f fe_per_tick=%.0f packets_per_tick=%.1f alloc_kb=%.0f harvester=%s",
                    EXTREMES, phase.word, together.count, together.mean(together.nanos) / 1_000, String.join("/", rounds), together.at(0.5) / 1_000.0,
                    together.at(0.99) / 1_000.0, together.at(1) / 1_000.0, together.longerThan(SLOW), farm.crops.size(), all.taken / ticks,
                    all.ripe / ticks, all.stored / ticks, all.power / ticks, all.packets / ticks, together.mean(together.bytes) / 1_024, shares(all.halts));
        }

        private void finish() {
            over = true;
            counted.forEach((phase, all) -> rows.add(row(phase, all)));
            try {
                near.leave();
                farm.station.remove();
                farm.held.letGo();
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
