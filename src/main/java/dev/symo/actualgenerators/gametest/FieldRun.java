package dev.symo.actualgenerators.gametest;

import com.mojang.logging.LogUtils;
import dev.symo.actualgenerators.gametest.PipeBenchmark.Clock;
import dev.symo.actualgenerators.gametest.PipeBenchmark.Samples;
import dev.symo.actualgenerators.gametest.TypicalBaseBenchmark.Added;
import it.unimi.dsi.fastutil.longs.Long2LongMap;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Supplier;
import java.util.function.ToDoubleFunction;

/**
 * The rounds of a benchmark over a field of a thousand of something: the field alone, each mover on it, the field alone
 * again, {@link #ROUNDS} times after a round of practice nobody times. What a mover adds is the server's tick with it less
 * the middle of the field alone before it and after it, once a round. {@link PairsBenchmark}, {@link InterfaceBenchmark}
 * and {@link MachinesBenchmark} say what stands in the field, what it does and what is counted.
 *
 * <p>Nothing here asserts a time. What is no measurement fails instead: a row whose rounds lie too far apart, one with
 * nobody at work that says somebody adds something, a baseline that is not the first one's.
 *
 * @param <M> a mover
 * @param <R> what a row is of
 * @param <T> what is counted in one step
 */
abstract class FieldRun<M extends FieldRun.AnyMover, R extends FieldRun.AnyRow, T> implements PipeBenchmark.Timed {
    static final int ROUNDS = 3;
    /** Not timed, as any before it: the code of the server and of every mover is compiled in it. */
    static final int PRACTICE_ROUND = 0;
    private static final int PRACTICE = 500;
    /** The game's own wait between two saves of one chunk, in milliseconds. */
    private static final long SAVED_EVERY = 10_000;
    /** Ticks before the timing begins at which the field is saved, so that the disk is done with it. */
    private static final int SAVED_BEFORE = 100;
    /** Past the end of any step: the game's own save of the world is asked for by the run and never happens in a timed tick. */
    private static final int NO_AUTOSAVE = 100_000;
    private static final double TICK_US = 50_000;
    private static final Logger LOGGER = LogUtils.getLogger();

    interface AnyMover {
        String name();

        /** False for one that stands for nobody. */
        default boolean works() {
            return true;
        }

        /** FE paid so far by all of it. */
        default long paid() {
            return 0;
        }

        /** How many things it has put by for later, which nobody takes out again for hours. */
        default long kept() {
            return 0;
        }

        /** Drops them, between two ticks: the warm-up runs many times faster than a server does and would fill the memory with them. */
        default void forget() {
        }
    }

    interface AnyRow {
        String load();

        String setting();

        /** Somebody stands in the field and their game is told what a client is told. */
        default boolean near() {
            return false;
        }

        default String named() {
            return setting() + " " + load() + (near() ? " with somebody near" : "");
        }
    }

    /**
     * @param mover which of the run's movers stands there, below nought for the field alone
     * @param build whether it is laid in this step, {@code refit} whether it is set anew in it
     * @param ticks how many of its ticks are timed, after the warm-up
     */
    record Step<R>(int round, int mover, R row, boolean build, boolean refit, int warmup, int ticks) {
        boolean bare() {
            return mover < 0;
        }
    }

    /**
     * A step that has run, with what was counted in it.
     *
     * @param longest nanoseconds of the longest tick between the change and the timing: what it costs once to lay it, or to begin or end its work
     */
    record Closed<R, T>(Step<R> step, Samples samples, long paid, long kept, long longest, T counted) {
    }

    final ServerLevel level;
    final List<String> wrong = new ArrayList<>();
    private final String scenario;
    private final String server;
    private final List<Supplier<M>> movers;
    private final List<String> names;
    private final List<R> program;
    private final List<R> baselines;
    /** The ticks in which what stands there is changed, and those after them before anything is timed. */
    private final int change;
    private final int settle;
    private final Clock clock = new Clock();
    private final PipeBenchmark.Watch watch;
    /** The same with somebody near, who is one of the things that tick. */
    private final PipeBenchmark.Watch watchNear;
    private final List<Step<R>> steps = new ArrayList<>();
    private final List<Closed<R, T>> closed = new ArrayList<>();
    private final List<String> rows = new ArrayList<>();
    /** What a mover is set to, read off it while it stands, by its number and setting. */
    private final Map<String, String> rates = new HashMap<>();
    private long opened;
    private long longest;
    /** Milliseconds the server thread stood still for one save of the world, by mover and setting. */
    private final Map<String, List<Double>> saves = new HashMap<>();
    private final Field autosave = field(MinecraftServer.class, "ticksUntilAutosave");
    private final Field saveCooldowns = field(ChunkMap.class, "chunkSaveCooldowns");
    @Nullable M mover;
    /** Ticks since the run began. */
    long turn;
    private int index;
    private int calls;
    private long paidBefore;
    private long keptBefore;
    private Samples samples = new Samples(0);
    private boolean over;
    private boolean written;

    /**
     * @param server    what the server has to itself, one word for the rows
     * @param program   the rows of every mover, in the order it does them
     * @param baselines what the field alone does in each round
     */
    FieldRun(ServerLevel level, String scenario, String server, List<Supplier<M>> movers, List<R> program, List<R> baselines, int change, int settle) {
        this.level = level;
        this.scenario = scenario;
        this.server = server;
        this.movers = movers;
        this.program = program;
        this.baselines = baselines;
        this.change = change;
        this.settle = settle;
        names = movers.stream().map(mover -> mover.get().name()).toList();
        watch = new PipeBenchmark.Watch(level);
        watchNear = new PipeBenchmark.Watch(level);
        for (int round = PRACTICE_ROUND + 1 - practiceRounds(); round <= ROUNDS; round++) {
            baseline(round);
            for (int next = 0; next < movers.size(); next++) {
                int mover = Math.floorMod(next + round, movers.size());
                R standing = null;
                for (R row : program) {
                    if (can(movers.get(mover).get(), row)) {
                        boolean build = standing == null || laidAnew(movers.get(mover).get(), standing, row);
                        add(round, mover, row, build, build || !row.setting().equals(standing.setting()));
                        standing = row;
                    }
                }
            }
        }
        baseline(ROUNDS + 1);
        samples = new Samples(steps.getFirst().ticks());
    }

    static Field field(Class<?> of, String name) {
        try {
            Field field = of.getDeclaredField(name);
            field.setAccessible(true);
            return field;
        } catch (ReflectiveOperationException | RuntimeException thrown) {
            throw new GameTestAssertException("the rig: no " + of.getSimpleName() + "." + name + ": " + thrown);
        }
    }

    private void baseline(int round) {
        for (R row : baselines) {
            add(round, -1, row, false, false);
        }
    }

    private void add(int round, int mover, R row, boolean build, boolean refit) {
        boolean practice = round <= PRACTICE_ROUND;
        int quiet = !practice ? settle(row) : steps.isEmpty() ? PipeBenchmark.settle(practice()) : Math.max(practice(), settle(row));
        steps.add(new Step<>(round, mover, row, build, refit, change + quiet, practice ? 0 : ticks(row)));
    }

    // ------------------------------------------------------------------ what a field says of itself

    /** Ticks of a row that are timed. */
    abstract int ticks(R row);

    /** The row of the field alone this one is held against. */
    abstract R bare(R row);

    /** Whether the mover is taken down between those two of its rows and laid again. */
    boolean laidAnew(M mover, R standing, R row) {
        return false;
    }

    /** Ticks after a change before that row is timed. */
    int settle(R row) {
        return settle;
    }

    /**
     * Rounds nobody times. With a second one, what was compiled for one mover alone and is compiled again when the next comes
     * has settled too.
     */
    int practiceRounds() {
        return 1;
    }

    /** Ticks of each row in them. */
    int practice() {
        return PRACTICE;
    }

    /**
     * Whether the memory is tidied before each row, the field alone as well. What was just laid lies in it wherever there was
     * room, and that is another place in every round; on a server that has run for hours it has been moved together long ago.
     */
    boolean tidied() {
        return false;
    }

    /** Whether the mover can be set to that, and what a row that is not there says instead. */
    boolean can(M mover, R row) {
        return true;
    }

    String cannot(R row) {
        return "it cannot do that";
    }

    /** Every chunk something of the field stands in, in no order a place in it would follow from. */
    abstract List<ChunkPos> chunks();

    /** Before anything is changed: the mover of this step is there, and none of it is laid. */
    void enter(Step<R> step) {
    }

    /** One tick of the change, counted from nought. */
    abstract void change(Step<R> step, int call);

    /** The last tick before the timing. */
    void look(Step<R> step) {
    }

    /** The counting begins. */
    abstract void open(Step<R> step);

    /** Between two ticks, outside the time: what the rig does for itself. {@code changed}: the change is over. */
    abstract void between(Step<R> step, boolean changed);

    /** At the start of a tick, inside the time and in the field alone as well: what other blocks would do. */
    void within(Step<R> step) {
    }

    /** The counting ends: what was counted, and into {@link #wrong} why it is no measurement of what its row is named for. */
    abstract T close(Step<R> step, String named);

    /** What the mover that stands there is set to, read back from it. */
    abstract String rate();

    /** The columns past the times. */
    abstract String columns(R row, List<Closed<R, T>> with, long ticks);

    /** Whether one save of the world is timed after that row. */
    abstract boolean saved(R row);

    /** How many of something the field is made of, for the cost of one. */
    abstract int count();

    /** Things that arrived in those steps, for the cost of a thousand. */
    abstract long arrived(List<Closed<R, T>> with);

    abstract void remove(M mover);

    abstract void clear();

    // ------------------------------------------------------------------ the run

    @Override
    public int length() {
        return 2 + steps.stream().mapToInt(step -> step.warmup() + step.ticks()).sum();
    }

    @Override
    public boolean over() {
        return over;
    }

    @Override
    public List<String> wrong() {
        return wrong;
    }

    List<String> names() {
        return names;
    }

    private String named(Step<R> step) {
        return (step.bare() ? "nobody" : names.get(step.mover())) + " " + step.row().named() + ", round " + step.round();
    }

    @Override
    public void tick() {
        if (over) {
            return;
        }
        Clock.Reading now = clock.read();
        if (calls <= steps.get(index).warmup()) {
            longest = Math.max(longest, now.nanos() - opened);
        }
        try {
            advance(now);
        } catch (Throwable thrown) {
            // An exception out of a tick event takes the server down, and the rows with it.
            LOGGER.error("[bench] {} stopped", mover(), thrown);
            wrong.add("stopped at " + named(steps.get(Math.min(index, steps.size() - 1))) + ": " + thrown);
            finish();
        }
    }

    private void advance(Clock.Reading now) throws IllegalAccessException {
        Step<R> step = steps.get(index);
        if (clock.close(now, samples) && calls == step.warmup() + step.ticks()) {
            end(step);
            if (++index == steps.size()) {
                finish();
                return;
            }
            calls = 0;
            step = steps.get(index);
            samples = new Samples(step.ticks());
        }
        if (calls == 0) {
            begin(step);
        }
        if (calls < change) {
            change(step, calls);
        }
        if (calls == step.warmup() - 1) {
            (step.row().near() ? watchNear : watch).look(named(step), step.bare(), wrong);
            look(step);
        }
        if (calls == step.warmup() - SAVED_BEFORE) {
            saveField();
            if (mover != null) {
                mover.forget();
            }
            if (tidied() && step.ticks() > 0) {
                System.gc();
            }
        }
        if (calls == step.warmup()) {
            spreadSaves();
            open(step);
            paidBefore = mover == null ? 0 : mover.paid();
            keptBefore = mover == null ? 0 : mover.kept();
            clock.begin();
        }
        between(step, calls >= change);
        boolean timed = calls >= step.warmup();
        calls++;
        turn++;
        if (calls == 1) {
            longest = 0;
        }
        clock.open(timed);
        opened = System.nanoTime();
        within(step);
    }

    private void begin(Step<R> step) throws IllegalAccessException {
        autosave.setInt(level.getServer(), NO_AUTOSAVE);
        if (mover != null && (step.bare() || step.build())) {
            takeDown();
        }
        if (step.build()) {
            mover = movers.get(step.mover()).get();
        }
        if (mover != null) {
            mover.forget();
        }
        enter(step);
    }

    private static String key(int mover, String setting) {
        return mover + " " + setting;
    }

    private void end(Step<R> step) throws IllegalAccessException {
        if (step.ticks() == 0) {
            return;
        }
        clock.end(samples);
        long paid = mover == null ? 0 : mover.paid() - paidBefore;
        long kept = mover == null ? 0 : mover.kept() - keptBefore;
        closed.add(new Closed<>(step, samples, paid, kept, longest, close(step, named(step))));
        if (mover != null) {
            rates.computeIfAbsent(key(step.mover(), step.row().setting()), key -> rate());
        }
        if (saved(step.row())) {
            saves.computeIfAbsent(key(step.mover(), step.row().setting()), key -> new ArrayList<>()).add(save());
        }
        // With what was counted in it: rounds whose times lie apart have done the same or they have not.
        LOGGER.info("[bench-step] {}: {} ticks, {} us a tick, the longest before them {} ms, {} FE paid, {}", named(step), samples.count,
                String.format(Locale.ROOT, "%.1f", samples.mean(samples.nanos) / 1_000), longest / 1_000_000, paid, closed.getLast().counted());
    }

    private Long2LongMap saveCooldowns() throws IllegalAccessException {
        return (Long2LongMap) saveCooldowns.get(level.getChunkSource().chunkMap);
    }

    /**
     * What the last change left unsaved is written before the timing begins. The warm-up runs faster than
     * the clock, so without this the chunks changed in it were saved in the timed ticks of whatever row came next: twelve
     * milliseconds in one tick of a row in which nothing happens, and none in its baseline.
     */
    private void saveField() throws IllegalAccessException {
        saveCooldowns().clear();
        level.getChunkSource().save(false);
    }

    /**
     * A chunk something happens in is saved every ten seconds, the chunks of a world that has run for a while each at a
     * time of its own. So many a tick are saved in the timed ticks as in such a world, and in the baseline too.
     */
    private void spreadSaves() throws IllegalAccessException {
        long now = System.currentTimeMillis();
        List<ChunkPos> chunks = chunks();
        for (int chunk = 0; chunk < chunks.size(); chunk++) {
            saveCooldowns().put(chunks.get(chunk).toLong(), now + SAVED_EVERY * (chunk + 1) / (chunks.size() + 1));
        }
    }

    /**
     * One save of the world as the game does it every five minutes, with every chunk of the field changed since the last:
     * how long the server thread stands still for it. No chunk is left out for having been saved a moment ago.
     */
    private double save() throws IllegalAccessException {
        chunks().forEach(chunk -> level.getChunk(chunk.x, chunk.z).setUnsaved(true));
        saveCooldowns().clear();
        long start = System.nanoTime();
        level.getServer().saveAllChunks(true, false, false);
        return (System.nanoTime() - start) / 1_000_000.0;
    }

    // ------------------------------------------------------------------ the rows

    private static double mean(Samples samples) {
        return samples.mean(samples.nanos) / 1_000;
    }

    private static double middle(Samples samples) {
        return samples.at(0.5) / 1_000.0;
    }

    private List<Closed<R, T>> closed(int mover, R row) {
        return closed.stream().filter(step -> step.step().mover() == mover && step.step().row().equals(row)).toList();
    }

    private void write() {
        if (written) {
            return;
        }
        written = true;
        for (R row : baselines) {
            List<Closed<R, T>> without = closed(-1, row);
            if (!without.isEmpty()) {
                rows.add(begun("nobody", "baseline", row, without) + " each_round_us=\""
                        + Added.each(without.stream().map(step -> mean(step.samples())).toList()) + '"' + saves(-1, row));
            }
        }
        for (int mover = 0; mover < movers.size(); mover++) {
            for (R row : program) {
                List<Closed<R, T>> with = closed(mover, row);
                if (!can(movers.get(mover).get(), row)) {
                    rows.add(String.format(Locale.ROOT, "[bench] mover=%s scenario=%s setting=%s load=%s NOT_RUN: %s",
                            names.get(mover), scenario, row.setting(), row.load(), cannot(row)));
                } else if (!with.isEmpty()) {
                    rows.add(row(mover, row, with));
                }
            }
        }
        rows.forEach(LOGGER::info);
    }

    private String begun(String name, String setting, R row, List<Closed<R, T>> rounds) {
        return String.format(Locale.ROOT, "[bench] mover=%s scenario=%s server=%s setting=%s load=%s near=%s ", name, scenario,
                server, setting, row.load(), row.near() ? "yes" : "no")
                + clock.columns(Samples.together(rounds.stream().map(Closed::samples).toList()));
    }

    private String saves(int mover, R row) {
        List<Double> took = saved(row) ? saves.get(key(mover, row.setting())) : null;
        return took == null ? "" : " save_ms=\"" + Added.each(took) + '"';
    }

    /** What the mover adds, once a round, against the middle of the field alone before it and after it. */
    private Added added(R row, List<Closed<R, T>> with, ToDoubleFunction<Samples> reading) {
        Map<Integer, Samples> bare = new HashMap<>();
        closed(-1, bare(row)).forEach(step -> bare.put(step.step().round(), step.samples()));
        List<Double> rounds = new ArrayList<>();
        for (Closed<R, T> step : with) {
            Samples before = bare.get(step.step().round());
            Samples after = bare.get(step.step().round() + 1);
            if (before != null && after != null) {
                rounds.add(reading.applyAsDouble(step.samples()) - (reading.applyAsDouble(before) + reading.applyAsDouble(after)) / 2);
            }
        }
        return new Added(rounds);
    }

    private String row(int mover, R row, List<Closed<R, T>> with) {
        StringBuilder text = new StringBuilder(begun(names.get(mover), row.setting(), row, with));
        boolean works = movers.get(mover).get().works();
        Added added = added(row, with, FieldRun::mean);
        Added middle = added(row, with, FieldRun::middle);
        long ticks = with.stream().mapToLong(step -> step.samples().count).sum();
        long arrived = arrived(with);
        if (added.rounds().size() < ROUNDS) {
            text.append(" above_baseline_us=NOT_MEASURED noise_us=NOT_MEASURED");
            wrong.add(names.get(mover) + " " + row.named() + ": " + added.rounds().size() + " of " + ROUNDS + " rounds were measured");
        } else {
            double baseline = mean(Samples.together(closed(-1, bare(row)).stream().map(Closed::samples).toList()));
            boolean told = added.told(baseline);
            text.append(String.format(Locale.ROOT, " baseline_us=%.1f above_baseline_us=%.1f noise_us=%.1f told_from_noise=%s"
                            + " share_of_tick=%.2f%% each_round_us=\"%s\" median_above_us=%.1f median_noise_us=%.1f a_build_us=%.3f", baseline,
                    added.middle(), added.noise(), told ? "yes" : "no", added.middle() / TICK_US * 100, added.each(),
                    middle.middle(), middle.noise(), added.middle() / count()));
            if (arrived > 0) {
                text.append(String.format(Locale.ROOT, " per_1000_items_us=%.1f", added.middle() * ticks / arrived * 1_000));
            }
            if (!told && added.noise() > TypicalBaseBenchmark.RESTLESS * baseline) {
                wrong.add(String.format(Locale.ROOT, "%s %s: what the mover adds lies %.1f us apart from round to round (%s) over a "
                                + "baseline of %.1f us: the computer was too busy to measure on", names.get(mover), row.named(), 2 * added.noise(),
                        added.each(), baseline));
            } else if (!works && told) {
                wrong.add(String.format(Locale.ROOT, "%s: nobody adds %.1f us (%s), so the rounds' two halves differ in more than "
                        + "the mover", row.named(), added.middle(), added.each()));
            }
        }
        if (!works) {
            return text + saves(mover, row);
        }
        text.append(columns(row, with, ticks));
        long paid = with.stream().mapToLong(Closed::paid).sum();
        if (paid > 0 && arrived > 0) {
            text.append(String.format(Locale.ROOT, " fe_an_item=%.1f", paid / (double) arrived));
        }
        long kept = with.stream().mapToLong(Closed::kept).sum();
        if (kept > 0) {
            text.append(String.format(Locale.ROOT, " kept_a_tick=%.1f", kept / (double) ticks));
        }
        text.append(" longest_tick_").append(with.getFirst().step().refit() ? "after_laying" : "before").append("_ms=\"")
                .append(Added.each(with.stream().map(step -> step.longest() / 1_000_000.0).toList())).append('"');
        return text.append(saves(mover, row)).append(" rate=\"").append(rates.get(key(mover, row.setting()))).append('"').toString();
    }

    private void takeDown() {
        if (mover != null) {
            M gone = mover;
            mover = null;
            remove(gone);
            gone.forget();
            PipeBenchmark.Watch.sweep(level);
        }
    }

    private void finish() {
        over = true;
        try {
            takeDown();
            clear();
        } catch (Throwable thrown) {
            LOGGER.error("[bench] {} could not be taken down", mover(), thrown);
            wrong.add("the rig could not be taken down: " + thrown);
        }
        write();
    }

    @Override
    public void report() {
        write();
        PipeBenchmark.keep(mover(), rows);
    }
}
