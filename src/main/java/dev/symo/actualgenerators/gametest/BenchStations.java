package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.gametest.PipeBenchmark.Hall;
import dev.symo.actualgenerators.gametest.PipeBenchmark.Load;
import dev.symo.actualgenerators.gametest.PipeBenchmark.Moved;
import dev.symo.actualgenerators.gametest.PipeBenchmark.Setting;
import dev.symo.actualgenerators.gametest.PipeBenchmark.Step;
import dev.symo.actualgenerators.gametest.PipeBenchmark.Store;
import dev.symo.actualgenerators.generator.GeothermalTapBlockEntity;
import dev.symo.actualgenerators.generator.HeatPockets;
import dev.symo.actualgenerators.generator.TeslaArrayBlockEntity;
import dev.symo.actualgenerators.generator.TeslaShape;
import dev.symo.actualgenerators.logistics.Distribution;
import dev.symo.actualgenerators.logistics.EnergyInjectorBlockEntity;
import dev.symo.actualgenerators.logistics.LinkNetworkManager;
import dev.symo.actualgenerators.logistics.LogicPadBlockEntity;
import dev.symo.actualgenerators.logistics.PadAction;
import dev.symo.actualgenerators.logistics.PadChannel;
import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.machine.MachineBlockEntity;
import dev.symo.actualgenerators.machine.MachineEnergyStorage;
import dev.symo.actualgenerators.machine.MachineTier;
import dev.symo.actualgenerators.machine.RedstoneMode;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.machine.multiblock.HatchBlock;
import dev.symo.actualgenerators.machine.multiblock.HatchBlockEntity;
import dev.symo.actualgenerators.machine.multiblock.HatchDirection;
import dev.symo.actualgenerators.machine.multiblock.HatchKind;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlock;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity.Extent;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity;
import dev.symo.actualgenerators.processing.ChemicalPlantBlockEntity;
import dev.symo.actualgenerators.processing.CrudeBlastFurnaceBlockEntity;
import dev.symo.actualgenerators.processing.ElectricBlastFurnaceBlockEntity;
import dev.symo.actualgenerators.processing.ResonanceCrusherBlockEntity;
import dev.symo.actualgenerators.recipe.ChemicalRecipe;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModFluids;
import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.storage.DepotStock;
import dev.symo.actualgenerators.storage.ItemFamily;
import dev.symo.actualgenerators.storage.FluidLayer;
import dev.symo.actualgenerators.storage.LayeredTank;
import dev.symo.actualgenerators.storage.StoreAddOn;
import dev.symo.actualgenerators.storage.StoreAddOnBlockEntity;
import dev.symo.actualgenerators.storage.StoreBlockEntity;
import com.mojang.logging.LogUtils;
import dev.symo.actualgenerators.hole.CellShape;
import dev.symo.actualgenerators.hole.ContainmentCellBlockEntity;
import dev.symo.actualgenerators.hole.HoleMass;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.gametest.framework.GameTestSequence;
import net.minecraft.gametest.framework.RetryOptions;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.StructureBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.StructureMode;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

/**
 * The stations of the bench world: the rigs of this suite, stood up in a real world.
 *
 * <p>A station is built through a test helper that belongs to no test ({@link #detached}), so it
 * calls the same builders the gametests call ({@link PipeBenchmark.Hall}, {@link MultiblockRigs},
 * {@link EnergyBalanceTests.Rig}) and cannot drift from what they check. The bench world
 * ({@code runClient -Pbench}, package {@code bench}, which is not in the released jar) flies a
 * player past each of them and times the server and the frames; {@link #prove} is the gate that
 * builds each one on the gametest server and fails by name when it does not do its job.
 *
 * <p>A station says for itself whether the window that was just timed is a measurement
 * ({@link Station#wrong}): one that stood there and moved nothing has no number worth a row.
 */
public final class BenchStations {
    public static final String BATCH = "benchStations";

    private static final Logger LOGGER = LogUtils.getLogger();
    /** Where the gate builds: far from every test of the suite, a station's slot apart. */
    static final int FAR_Z = 100_000;
    static final int FAR_STEP = 256;
    /** Chunks kept loaded round a station while it is proved, in blocks. */
    static final int MARGIN = 16;
    /** The first block of anything that stands ON the ground rather than in its top layer. */
    private static final BlockPos CORNER = new BlockPos(2, 2, 2);

    private BenchStations() {
    }

    /** What the client is asked to draw at a station: a controller's build hologram at a size. */
    public record Hologram(BlockPos controller, int width, int height, int depth) {
    }

    /** Every station, fresh, in the order the tour visits them. A station's place here is its slot. */
    public static List<Station> all() {
        return List.of(
                new Empty(),
                new PadsItems(),
                new PadsFluidEnergy(),
                new BlastFurnace(),
                new ElectricFurnace(),
                new Crusher(),
                new ChemicalPlant(ChemicalRecipe.Kind.REFINING),
                new ChemicalPlant(ChemicalRecipe.Kind.REACTING),
                new ChemicalPlant(ChemicalRecipe.Kind.GROWING),
                new ChemicalPlant(ChemicalRecipe.Kind.DRILLING),
                new ChemicalPlant(ChemicalRecipe.Kind.COLLIDING),
                new Tap(),
                new Array(),
                new Stored("flux_vault", HatchKind.ENERGY),
                new Stored("stratum_tank", HatchKind.FLUID),
                new Stored("depot", HatchKind.ITEM),
                new Cell(),
                new MachineHall(),
                new HologramStation(),
                new HallStation("pipez", "pipez", PipeBenchmark.Pipez::new, "matched"),
                new HallStation("logistics_network", "logisticsnetworks", PipeBenchmark.LogisticsNetwork::new, "matched"));
    }

    /**
     * Where a station's structure block goes at a column: in the ground, one below its top layer.
     * Position 1 above it is then that top layer, as in the suite's templates, and 2 the first air.
     * The column's chunk has to be loaded.
     */
    public static BlockPos groundOrigin(ServerLevel level, int x, int z) {
        return new BlockPos(x, level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 2, z);
    }

    /** Every chunk a station's room touches at a place, with a margin of blocks round it. */
    public static List<ChunkPos> chunksOver(BlockPos origin, Vec3i claim, int margin) {
        List<ChunkPos> chunks = new ArrayList<>();
        for (int x = (origin.getX() - margin) >> 4; x <= (origin.getX() + claim.getX() + margin) >> 4; x++) {
            for (int z = (origin.getZ() - margin) >> 4; z <= (origin.getZ() + claim.getZ() + margin) >> 4; z++) {
                chunks.add(new ChunkPos(x, z));
            }
        }
        return chunks;
    }

    /** The first of those chunks that is not there or not ticking yet, or null when all of them are. */
    public static @Nullable ChunkPos notTicking(ServerLevel level, List<ChunkPos> chunks) {
        for (ChunkPos chunk : chunks) {
            if (level.getChunkSource().getChunkNow(chunk.x, chunk.z) == null
                    || !level.isPositionEntityTicking(chunk.getMiddleBlockPosition(0))) {
                return chunk;
            }
        }
        return null;
    }

    /**
     * A test helper for a place in a world that no test owns. A real structure block marks the
     * place, because the helper asks it for its bounds; everything that waits on the test's own
     * clock ({@code runAtTickTime}, {@code onEachTick}, sequences) does nothing on this helper.
     */
    static GameTestHelper detached(ServerLevel level, BlockPos origin, String name, Vec3i size) {
        level.setBlock(origin, Blocks.STRUCTURE_BLOCK.defaultBlockState(), 3);
        if (!(level.getBlockEntity(origin) instanceof StructureBlockEntity marker)) {
            throw new GameTestAssertException("the rig: no structure block at " + origin);
        }
        marker.setMode(StructureMode.LOAD);
        marker.setStructureSize(size);
        // A creative player sees the box of a structure block in LOAD mode; a station is not a box.
        marker.setShowBoundingBox(false);
        GameTestInfo info = new GameTestInfo(
                new TestFunction("bench", name, name, 100, 0L, false, nobody -> {
                }), Rotation.NONE, level, RetryOptions.noRetries());
        try {
            Field place = GameTestInfo.class.getDeclaredField("structureBlockPos");
            place.setAccessible(true);
            place.set(info, origin.immutable());
        } catch (ReflectiveOperationException | RuntimeException thrown) {
            throw new GameTestAssertException("the rig: a test's place cannot be set: " + thrown);
        }
        return new GameTestHelper(info);
    }

    /**
     * The gate: builds the station far from every test, runs it through each of its phases and
     * fails with the station's own words when a phase was not a measurement. Whatever happens,
     * the station is taken down and its chunks let go before the test ends.
     */
    static void prove(GameTestHelper real, String name) {
        List<Station> stations = all();
        Station station = stations.stream().filter(one -> one.name().equals(name)).findFirst()
                .orElseThrow(() -> new GameTestAssertException("no station is called " + name));
        String missing = station.unavailable();
        if (missing != null) {
            real.fail(name + ": " + missing);
            return;
        }
        ServerLevel level = real.getLevel();
        Vec3i claim = station.claim();
        int x = stations.indexOf(station) * FAR_STEP;
        List<ChunkPos> chunks = chunksOver(new BlockPos(x, 0, FAR_Z), claim, MARGIN);
        boolean[] live = new boolean[1];
        Runnable end = () -> {
            live[0] = false;
            station.remove();
            chunks.forEach(chunk -> level.setChunkForced(chunk.x, chunk.z, false));
        };
        // A failure of any kind, a timeout included, still takes the station down.
        real.testInfo.addListener(new GameTestListener() {
            @Override
            public void testStructureLoaded(GameTestInfo test) {
            }

            @Override
            public void testPassed(GameTestInfo test, GameTestRunner runner) {
            }

            @Override
            public void testFailed(GameTestInfo test, GameTestRunner runner) {
                end.run();
            }

            @Override
            public void testAddedForRerun(GameTestInfo old, GameTestInfo next, GameTestRunner runner) {
            }
        });
        chunks.forEach(chunk -> level.setChunkForced(chunk.x, chunk.z, true));
        real.onEachTick(() -> {
            if (live[0]) {
                station.upkeep();
            }
        });
        GameTestSequence sequence = real.startSequence()
                .thenWaitUntil(() -> {
                    ChunkPos waiting = notTicking(level, chunks);
                    if (waiting != null) {
                        throw new GameTestAssertException(name + ": chunk " + waiting + " at the far place is not ticking");
                    }
                })
                .thenExecute(() -> {
                    station.build(level, groundOrigin(level, x, FAR_Z));
                    live[0] = true;
                });
        for (String phase : station.phases()) {
            sequence = sequence
                    .thenExecute(() -> station.enter(phase))
                    .thenIdle(station.settleTicks())
                    .thenExecute(station::open)
                    .thenIdle(station.proveTicks())
                    .thenExecute(() -> {
                        String wrong = station.wrong();
                        LOGGER.info("[bench] station {} phase {}: {}{}", name, phase, station.did(),
                                wrong == null ? "" : " -- NOT A MEASUREMENT: " + wrong);
                        if (wrong != null) {
                            throw new GameTestAssertException(name + " in phase " + phase + ": " + wrong);
                        }
                    });
        }
        sequence.thenExecute(end).thenSucceed();
    }

    // ------------------------------------------------------------------ a station

    /**
     * One stop of the tour. Built once and left standing; while the player is there its
     * {@link #upkeep} runs every tick, outside whatever is being timed, and does what the world
     * round a rig does: refills what was drawn, empties what arrived, feeds the power plant.
     */
    public abstract static class Station {
        private final String name;
        private final List<String> phases;
        private @Nullable GameTestHelper helper;
        private @Nullable BlockPos origin;
        private Vec3i claimed = Vec3i.ZERO;
        private @Nullable String broken;
        private String phase = "";
        private int age;

        Station(String name, String... phases) {
            this.name = name;
            this.phases = List.of(phases);
        }

        public final String name() {
            return name;
        }

        /** The ways it is run, each timed on its own, in order. */
        public final List<String> phases() {
            return phases;
        }

        /**
         * The room it needs, as a template's size: positions 0 to x-1 and 0 to z-1 across, 1 to
         * y up. Read from the config when asked, so a pack's largest multiblock is the one built.
         */
        public abstract Vec3i claim();

        /** Why it cannot be built in this run, or null. */
        public @Nullable String unavailable() {
            return null;
        }

        /** Whether {@link #finish} has anything to do: nobody calls it otherwise, the showroom no more than the tests. */
        public boolean finishes() {
            return false;
        }

        /** What waits until the blocks of other mods have ticked once, or until a store stands: run a few ticks after the build. */
        public void finish() {
        }

        /** Where a player gets it in view, from its corner: above its front, unless a station says otherwise. */
        public BlockPos viewpoint() {
            return new BlockPos(claim().getX() / 2, 8, -8);
        }

        /** How far down one looks from there, in degrees. */
        public float viewPitch() {
            return 30;
        }

        /** Whether it works under the ground it stands on: nothing else may lie below it then, and it needs that ground. */
        public boolean digs() {
            return false;
        }

        /** Ticks after {@link #enter} before a window is worth opening. */
        public int settleTicks() {
            return 100;
        }

        /** Ticks the gate watches a phase for. */
        public int proveTicks() {
            return 120;
        }

        public final void build(ServerLevel level, BlockPos origin) {
            if (helper != null) {
                throw new GameTestAssertException(name + " already stands");
            }
            this.origin = origin.immutable();
            claimed = claim();
            broken = null;
            age = 0;
            phase = "";
            helper = detached(level, origin, name, claimed);
            try {
                raise(helper);
            } catch (RuntimeException thrown) {
                remove();
                throw thrown;
            }
        }

        public final boolean standing() {
            return helper != null;
        }

        /** The corner of its room in the world, or null while nothing stands. */
        public final @Nullable BlockPos origin() {
            return origin;
        }

        /** Sets it up for a phase. */
        public final void enter(String phase) {
            this.phase = phase;
            guarded("entering " + phase, () -> begin(phase));
        }

        /** A window opens: what {@link #did} and {@link #wrong} say is counted from here. */
        public final void open() {
            guarded("opening a window", this::opened);
        }

        public final void upkeep() {
            if (helper == null || broken != null) {
                return;
            }
            guarded("its upkeep", () -> {
                tick();
                age++;
            });
        }

        /** What it did in the window, for the row. */
        public final String did() {
            if (helper == null) {
                return "nothing stands";
            }
            try {
                return report();
            } catch (RuntimeException thrown) {
                return "it could not be read: " + thrown;
            }
        }

        /** Why the window is not a measurement of this station, or null when it is one. */
        public final @Nullable String wrong() {
            if (helper == null) {
                return "it does not stand";
            }
            if (broken != null) {
                return broken;
            }
            try {
                return fault();
            } catch (RuntimeException thrown) {
                return "it could not be read: " + thrown;
            }
        }

        /** What the player holds in a phase. */
        public ItemStack held(String phase) {
            return ItemStack.EMPTY;
        }

        /** What the client draws in a phase, or null. */
        public @Nullable Hologram hologram(String phase) {
            return null;
        }

        /** Takes everything it built out of the world again; safe on one that does not stand. */
        public final void remove() {
            GameTestHelper gone = helper;
            if (gone == null) {
                return;
            }
            try {
                clear();
            } catch (RuntimeException thrown) {
                LOGGER.warn("[bench] station {}: its own clearing threw, the room is wiped all the same", name, thrown);
            }
            ServerLevel level = gone.getLevel();
            try {
                // Top course first, so nothing is left standing on air for a tick.
                for (int y = claimed.getY(); y >= 2; y--) {
                    for (int x = 0; x < claimed.getX(); x++) {
                        for (int z = 0; z < claimed.getZ(); z++) {
                            BlockPos at = gone.absolutePos(new BlockPos(x, y, z));
                            if (!level.getBlockState(at).isAir()) {
                                level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
                            }
                        }
                    }
                }
                gone.killAllEntitiesOfClass(ItemEntity.class);
            } catch (RuntimeException thrown) {
                LOGGER.warn("[bench] station {}: its room could not be wiped", name, thrown);
            }
            if (origin != null && level.getBlockState(origin).is(Blocks.STRUCTURE_BLOCK)) {
                level.setBlock(origin, Blocks.DIRT.defaultBlockState(), 3);
            }
            helper = null;
            origin = null;
        }

        private void guarded(String doing, Runnable body) {
            if (helper == null) {
                return;
            }
            try {
                body.run();
            } catch (RuntimeException thrown) {
                if (broken == null) {
                    broken = doing + " threw " + thrown;
                    LOGGER.error("[bench] station {} stopped: {}", name, doing, thrown);
                }
            }
        }

        final GameTestHelper helper() {
            if (helper == null) {
                throw new GameTestAssertException(name + " does not stand");
            }
            return helper;
        }

        final String phase() {
            return phase;
        }

        /** Ticks of upkeep since it was built. */
        final int age() {
            return age;
        }

        abstract void raise(GameTestHelper helper);

        void begin(String phase) {
        }

        void opened() {
        }

        void tick() {
        }

        abstract String report();

        abstract @Nullable String fault();

        /** What a wipe of its room would not undo: a network, entities. */
        void clear() {
        }
    }

    /** Why a controller's structure is not the largest it can be, or null. */
    private static @Nullable String notTheLargest(MultiblockControllerBlockEntity controller) {
        for (Extent extent : Extent.values()) {
            if (controller.standingSize(extent) != controller.maxSize(extent)) {
                return "its " + extent.name().toLowerCase(Locale.ROOT) + " is " + controller.standingSize(extent)
                        + ", the largest is " + controller.maxSize(extent);
            }
        }
        return null;
    }

    /**
     * Why a generator's window is not its rating, or null: a row that says FE a tick beside a
     * structure's size is read as what that size makes, so a window spent climbing to it, or one
     * the buffer could not hold, is not that row.
     */
    private static @Nullable String underItsRating(EnergyBalanceTests.Meter meter, int rating) {
        String clipped = meter.clipped();
        if (clipped != null) {
            return clipped;
        }
        if (meter.perTick() <= 0) {
            return "it made no power";
        }
        if (meter.perTick() < PipeBenchmark.HELD * rating) {
            return String.format(Locale.ROOT, "it made %,.0f FE a tick, under %.0f %% of its rating of %,d",
                    meter.perTick(), PipeBenchmark.HELD * 100, rating);
        }
        return null;
    }

    /**
     * For a rig that did not form: the first position of the box of this size that does not hold
     * what the controller's own shape asks for there. The words of a failure, never a verdict: the
     * controller's finder decides what stands, and this only says where to look.
     */
    private static String whereItBreaks(MultiblockControllerBlockEntity controller, int width, int height, int depth) {
        if (!(controller.getLevel() instanceof ServerLevel level)) {
            return "it is in no level";
        }
        BlockPos[] corners = controller.bounds(width, height, depth);
        BlockPos min = corners[0];
        BlockPos max = corners[1];
        for (BlockPos pos : BlockPos.betweenClosed(min, max)) {
            if (pos.equals(controller.getBlockPos())) {
                continue;
            }
            if (!level.isLoaded(pos)) {
                return pos.toShortString() + " is not loaded";
            }
            BlockState state = level.getBlockState(pos);
            MultiblockControllerBlockEntity.Requirement need = controller.requirementAt(min, max, pos);
            boolean fits = switch (need) {
                case SHELL -> state.is(controller.shellCasing())
                        || state.getBlock() instanceof HatchBlock hatch && controller.acceptsHatch(hatch.kind(), hatch.direction());
                case SPECIAL -> controller.specialAccepts(min, max, pos, state);
                case INTERIOR -> controller.interiorAccepts(pos, state);
                default -> true;
            };
            if (!fits) {
                return "at " + pos.toShortString() + " (" + pos.subtract(min).toShortString() + " from the box's low corner "
                        + min.toShortString() + ") stands " + BuiltInRegistries.BLOCK.getKey(state.getBlock())
                        + " where the shape wants " + need.name().toLowerCase(Locale.ROOT);
            }
        }
        return "every position of the box " + min.toShortString() + " to " + max.toShortString() + " holds what the shape wants";
    }

    // ------------------------------------------------------------------ nothing

    /** Flat ground and nothing on it: what the game costs here before the mod does anything. */
    private static final class Empty extends Station {
        Empty() {
            super("empty", "flat");
        }

        /**
         * The first stop of the tour, so the JIT and the chunk cache are still cold when it
         * lands: the first run read 1.00 ms here and 0.74 to 0.82 at the quiet stops after it.
         * Half a minute of settling makes the floor a floor.
         */
        @Override
        public int settleTicks() {
            return 600;
        }

        @Override
        public Vec3i claim() {
            return new Vec3i(16, 4, 16);
        }

        @Override
        void raise(GameTestHelper helper) {
        }

        @Override
        String report() {
            return "nothing built";
        }

        @Override
        @Nullable String fault() {
            return null;
        }
    }

    // ------------------------------------------------------------------ the hall of barrels

    /**
     * The pipe benchmark's hall and one of its movers on the matched job: a stack from each of
     * the fifty sources every tick. The barrels are put back and told so every tick, as there,
     * but from the upkeep, so here the telling is outside a timed window and there it is inside.
     */
    private static class HallStation extends Station {
        private static final Step FLOWING = new Step("station", Setting.MATCHED, Load.FLOWING, true, 0, 0, null);
        /** Ticks after the build in which a rig may look again at whether it moves anything at all. */
        private static final int LOOKS = 200;
        private final @Nullable String mod;
        private final Supplier<PipeBenchmark.Rig> maker;
        private @Nullable Hall hall;
        PipeBenchmark.Rig rig;
        private long job;
        private long drawn;
        private long arrived;
        private long everArrived;
        private int ticks;

        HallStation(String name, @Nullable String mod, Supplier<PipeBenchmark.Rig> maker, String... phases) {
            super(name, phases);
            this.mod = mod;
            this.maker = maker;
        }

        @Override
        public Vec3i claim() {
            return new Vec3i(24, 6, 8);
        }

        @Override
        public @Nullable String unavailable() {
            return mod == null || ModList.get().isLoaded(mod) ? null : "the mod " + mod + " is not in this run";
        }

        @Override
        public int settleTicks() {
            return 200;
        }

        @Override
        public int proveTicks() {
            return 200;
        }

        @Override
        void raise(GameTestHelper helper) {
            Hall raised = Hall.raise(helper);
            hall = raised;
            rig = maker.get();
            rig.build(raised);
            rig.set(raised, Setting.MATCHED);
            job = raised.stores.stream().filter(Store::source).count() * PipeBenchmark.MATCHED_AMOUNT;
            everArrived = 0;
        }

        @Override
        void opened() {
            drawn = 0;
            arrived = 0;
            ticks = 0;
        }

        @Override
        void tick() {
            Hall hall = this.hall;
            if (hall == null) {
                return;
            }
            Moved moved = hall.moved(Load.FLOWING);
            drawn += moved.drawn();
            arrived += moved.arrived();
            everArrived += moved.arrived();
            ticks++;
            if (age() < LOOKS) {
                rig.lookAgain(hall, FLOWING, age(), everArrived);
            }
            hall.restore(Load.FLOWING);
            rig.feed();
            hall.notifyAll(hall.stores);
        }

        /** Whether a phase has to hold the whole job, or only move and lose nothing. */
        boolean holdsTheJob(String phase) {
            return true;
        }

        @Override
        String report() {
            return String.format(Locale.ROOT, "%,.0f items a tick of %,d (%s)",
                    ticks == 0 ? 0.0 : (double) arrived / ticks, job, rig.rate(Setting.MATCHED));
        }

        @Override
        @Nullable String fault() {
            if (ticks == 0) {
                return "no tick of it was counted";
            }
            if (arrived == 0) {
                return "it moved nothing";
            }
            if (rig.conserves() && drawn != arrived) {
                return drawn + " items left the sources and " + arrived + " reached the receivers";
            }
            if (holdsTheJob(phase()) && arrived < PipeBenchmark.HELD * job * ticks) {
                return String.format(Locale.ROOT, "it moved %,.0f items a tick, under %.0f %% of the %,d its setting says",
                        (double) arrived / ticks, PipeBenchmark.HELD * 100, job);
            }
            return null;
        }

        @Override
        void clear() {
            Hall hall = this.hall;
            if (hall == null) {
                return;
            }
            this.hall = null;
            try {
                if (rig != null) {
                    rig.remove(hall);
                }
            } finally {
                hall.clear();
            }
        }
    }

    /** Ours, once per spread, and once more with a Linking Tool in the hand for the overlay. */
    private static final class PadsItems extends HallStation {
        private static final String OVERLAY = "overlay";

        PadsItems() {
            super("pads_items", null, PipeBenchmark.Pads::new, "nearest_first", "round_robin", "random", "even_split", OVERLAY);
        }

        private static Distribution spread(String phase) {
            return switch (phase) {
                case "round_robin" -> Distribution.ROUND_ROBIN;
                case "random" -> Distribution.RANDOM;
                case "even_split" -> Distribution.EVEN_SPLIT;
                default -> Distribution.NEAREST_FIRST;
            };
        }

        @Override
        void begin(String phase) {
            ((PipeBenchmark.Pads) rig).spread(spread(phase));
        }

        /** The other spreads share a send among the receivers and are not held to its full amount. */
        @Override
        boolean holdsTheJob(String phase) {
            return spread(phase) == Distribution.NEAREST_FIRST;
        }

        @Override
        public ItemStack held(String phase) {
            return phase.equals(OVERLAY) ? new ItemStack(ModItems.LINKING_TOOL.get()) : ItemStack.EMPTY;
        }

    }

    // ------------------------------------------------------------------ fluid and energy

    /**
     * Sixteen pairs of fluid hatches and sixteen pairs of Surge Banks, a pad on each, one network
     * with fluid on one channel and energy on another, and an injector that pays for it. The
     * sources are kept full and the receivers emptied and counted, every tick.
     */
    private static final class PadsFluidEnergy extends Station {
        private static final int PAIRS = 16;
        private static final int FLUID = 1;
        private static final int ENERGY = 2;
        private static final BlockPos INJECTOR = new BlockPos(0, 2, 0);
        private final List<HatchBlockEntity> wells = new ArrayList<>();
        private final List<HatchBlockEntity> basins = new ArrayList<>();
        private final List<MachineBlockEntity> charged = new ArrayList<>();
        private final List<MachineBlockEntity> drained = new ArrayList<>();
        private @Nullable EnergyInjectorBlockEntity injector;
        private @Nullable UUID network;
        private long fluid;
        private long energy;
        private int ticks;

        PadsFluidEnergy() {
            super("pads_fluid_energy", "flowing");
        }

        @Override
        public Vec3i claim() {
            return new Vec3i(PAIRS + 4, 4, 14);
        }

        @Override
        void raise(GameTestHelper helper) {
            LinkNetworkManager manager = LogicPadTests.manager(helper);
            Block well = ModBlocks.hatch(HatchKind.FLUID, HatchDirection.OUTPUT, MachineTier.NETHERITE).get();
            Block basin = ModBlocks.hatch(HatchKind.FLUID, HatchDirection.INPUT, MachineTier.NETHERITE).get();
            List<PadFace> fluidSenders = new ArrayList<>();
            List<PadFace> fluidTakers = new ArrayList<>();
            List<PadFace> energySenders = new ArrayList<>();
            List<PadFace> energyTakers = new ArrayList<>();
            for (int pair = 0; pair < PAIRS; pair++) {
                int x = 2 + pair;
                wells.add(hatch(helper, new BlockPos(x, 2, 1), well));
                fluidSenders.add(pad(helper, manager, new BlockPos(x, 2, 2), Direction.NORTH));
                fluidTakers.add(pad(helper, manager, new BlockPos(x, 2, 4), Direction.SOUTH));
                basins.add(hatch(helper, new BlockPos(x, 2, 5), basin));
                charged.add(bank(helper, new BlockPos(x, 2, 8)));
                energySenders.add(pad(helper, manager, new BlockPos(x, 2, 9), Direction.NORTH));
                energyTakers.add(pad(helper, manager, new BlockPos(x, 2, 11), Direction.SOUTH));
                drained.add(bank(helper, new BlockPos(x, 2, 12)));
            }
            carry(fluidSenders, FLUID, TransferKind.FLUID, false);
            carry(fluidTakers, FLUID, TransferKind.FLUID, true);
            carry(energySenders, ENERGY, TransferKind.ENERGY, false);
            carry(energyTakers, ENERGY, TransferKind.ENERGY, true);

            helper.setBlock(INJECTOR, ModBlocks.ENERGY_INJECTOR.get());
            if (!(helper.getBlockEntity(INJECTOR) instanceof EnergyInjectorBlockEntity placed)) {
                throw new GameTestAssertException("the rig: no injector at " + INJECTOR);
            }
            injector = placed;
            manager.joinInjector(placed, network);
            stock();
        }

        private static HatchBlockEntity hatch(GameTestHelper helper, BlockPos at, Block block) {
            helper.setBlock(at, block);
            return EnergyBalanceTests.at(helper, at, HatchBlockEntity.class);
        }

        /** A Surge Bank that gives and takes through every face and moves nothing by itself. */
        private static MachineBlockEntity bank(GameTestHelper helper, BlockPos at) {
            helper.setBlock(at, ModBlocks.SURGE_BANK.get());
            MachineBlockEntity bank = EnergyBalanceTests.at(helper, at, MachineBlockEntity.class);
            LogicPadTests.openEnergy(bank);
            bank.sideConfig().setAuto(TransferKind.ENERGY, true, false);
            bank.sideConfig().setAuto(TransferKind.ENERGY, false, false);
            return bank;
        }

        private PadFace pad(GameTestHelper helper, LinkNetworkManager manager, BlockPos at, Direction towards) {
            LogicPadTests.pad(helper, at, towards);
            PadFace face = EnergyBalanceTests.at(helper, at, LogicPadBlockEntity.class).face(towards);
            if (face == null) {
                throw new GameTestAssertException("the rig: no pad at " + at + " towards " + towards);
            }
            network = manager.join(face, network);
            return face;
        }

        /** Senders only give and receivers only take, as fast as a netherite pad goes. */
        private static void carry(List<PadFace> pads, int channel, TransferKind kind, boolean taking) {
            for (PadFace pad : pads) {
                pad.upgradeHandler().setStackInSlot(PadFace.SLOT_TIER, ModItems.NETHERITE_TIER_UPGRADE.toStack());
                PadChannel link = pad.link(channel, kind);
                link.setRole(taking, !taking);
                link.setRedstoneMode(PadAction.OUT, RedstoneMode.ALWAYS);
                // At or past the ceiling an amount follows the tier.
                link.setAmount(Integer.MAX_VALUE);
                link.setDelay(pad.delayStart(kind));
            }
        }

        /** Full sources, empty receivers, a paid injector; hands back what had arrived. */
        private long[] stock() {
            long water = 0;
            long charge = 0;
            for (HatchBlockEntity well : wells) {
                well.tank().fill(new FluidStack(Fluids.WATER, Integer.MAX_VALUE), IFluidHandler.FluidAction.EXECUTE);
            }
            for (HatchBlockEntity basin : basins) {
                water += basin.tank().drain(Integer.MAX_VALUE, IFluidHandler.FluidAction.EXECUTE).getAmount();
            }
            for (MachineBlockEntity bank : charged) {
                bank.energyStorage().setEnergy(bank.energyStorage().capacity());
                bank.setChanged();
            }
            for (MachineBlockEntity bank : drained) {
                charge += bank.energyStorage().stored();
                bank.energyStorage().setEnergy(0);
                bank.setChanged();
            }
            if (injector != null) {
                injector.energyStorage().setEnergy(injector.energyStorage().capacity());
            }
            return new long[]{water, charge};
        }

        @Override
        void begin(String phase) {
            LogicPadTests.manager(helper()).wake(network);
        }

        @Override
        void opened() {
            fluid = 0;
            energy = 0;
            ticks = 0;
        }

        @Override
        void tick() {
            long[] arrived = stock();
            fluid += arrived[0];
            energy += arrived[1];
            ticks++;
        }

        @Override
        String report() {
            return String.format(Locale.ROOT, "%,.0f mB a tick and %,.0f FE a tick over %d pairs each",
                    ticks == 0 ? 0.0 : (double) fluid / ticks, ticks == 0 ? 0.0 : (double) energy / ticks, PAIRS);
        }

        @Override
        @Nullable String fault() {
            if (ticks == 0) {
                return "no tick of it was counted";
            }
            if (fluid == 0) {
                return "no fluid reached a receiver";
            }
            if (energy == 0) {
                return "no energy reached a receiver";
            }
            return null;
        }

        @Override
        void clear() {
            wells.clear();
            basins.clear();
            charged.clear();
            drained.clear();
            injector = null;
            UUID gone = network;
            network = null;
            if (gone != null) {
                LogicPadTests.manager(helper()).delete(gone, LogicPadTests.testPlayer(helper(), "bench", 2));
            }
        }
    }

    // ------------------------------------------------------------------ the multiblocks, each at its largest

    /** The Crude Blast Furnace at its tallest, charged and emptied every tick. */
    private static final class BlastFurnace extends Station {
        private static final int HEIGHT = 4;
        private static final BlockPos INLET = CORNER.offset(0, 1, 1);
        private static final BlockPos OUTLET = CORNER.offset(2, 1, 1);
        private int ticks;
        private int worked;
        private int steel;

        BlastFurnace() {
            super("crude_blast_furnace", "smelting");
        }

        @Override
        public Vec3i claim() {
            return new Vec3i(7, HEIGHT + 2, 7);
        }

        @Override
        void raise(GameTestHelper helper) {
            MultiblockRigs.buildBox(helper, CORNER, ModBlocks.CRUDE_BLAST_FURNACE.get(),
                    ModBlocks.REFRACTORY_BRICKS.get(), 3, HEIGHT, 3, pos -> true);
            helper.setBlock(INLET, ModBlocks.ITEM_INPUT_HATCH.get());
            helper.setBlock(OUTLET, ModBlocks.ITEM_OUTPUT_HATCH.get());
        }

        private CrudeBlastFurnaceBlockEntity furnace() {
            return EnergyBalanceTests.at(helper(), MultiblockRigs.controllerPos(CORNER, 3), CrudeBlastFurnaceBlockEntity.class);
        }

        @Override
        void opened() {
            ticks = 0;
            worked = 0;
            steel = 0;
        }

        @Override
        void tick() {
            steel += EnergyBalanceTests.charge(helper(), INLET, OUTLET);
            ticks++;
            if (furnace().isWorking()) {
                worked++;
            }
        }

        @Override
        String report() {
            // An operation is three hundred ticks and more, so a window often ends between two.
            return String.format(Locale.ROOT, "working %d %% of the ticks, %d steel taken out, a batch of %d",
                    ticks == 0 ? 0 : 100 * worked / ticks, steel, furnace().maxBatch());
        }

        @Override
        @Nullable String fault() {
            CrudeBlastFurnaceBlockEntity furnace = furnace();
            if (!furnace.isFormed()) {
                return "the furnace is not formed";
            }
            String size = notTheLargest(furnace);
            if (size != null) {
                return size;
            }
            return worked > 0 ? null : "it never worked";
        }
    }

    /**
     * The Electric Blast Furnace at its largest stop on constantan coils with every upgrade in,
     * charged and emptied every tick, its buffer held at half: the most FE a tick of anything
     * of ours, smelting 1,575 steel a lot.
     */
    private static final class ElectricFurnace extends Station {
        private final EnergyBalanceTests.Meter meter = new EnergyBalanceTests.Meter();
        private @Nullable EnergyBalanceTests.Rig rig;

        ElectricFurnace() {
            super("electric_blast_furnace", "smelting");
        }

        @Override
        public Vec3i claim() {
            int across = ElectricBlastFurnaceBlockEntity.side(ElectricBlastFurnaceBlockEntity.MAX_STOP);
            return new Vec3i(across + 4, ElectricBlastFurnaceBlockEntity.tall(ElectricBlastFurnaceBlockEntity.MAX_STOP) + 2,
                    across + 4);
        }

        @Override
        void raise(GameTestHelper helper) {
            rig = EnergyBalanceTests.electricBlastFurnace(helper, CORNER, ElectricBlastFurnaceBlockEntity.MAX_STOP,
                    ModBlocks.CONSTANTAN_HEATING_COIL.get());
            rig.surround().run();
            EnergyBalanceTests.start(rig.machine(), rig.place(), true);
        }

        private ElectricBlastFurnaceBlockEntity furnace() {
            return (ElectricBlastFurnaceBlockEntity) java.util.Objects.requireNonNull(rig).machine().get();
        }

        @Override
        void opened() {
            meter.reset();
        }

        @Override
        void tick() {
            EnergyBalanceTests.run(furnace(), java.util.Objects.requireNonNull(rig).upkeep(), meter);
        }

        @Override
        String report() {
            return String.format(Locale.ROOT, "%,.0f FE/t, a lot of %d, busy %d %%",
                    -meter.perTick(), furnace().maxBatch(), meter.dutyPercent());
        }

        @Override
        @Nullable String fault() {
            ElectricBlastFurnaceBlockEntity furnace = furnace();
            if (!furnace.isFormed()) {
                return "the furnace is not formed";
            }
            if (furnace.stop() != ElectricBlastFurnaceBlockEntity.MAX_STOP) {
                return "its stop is " + furnace.stop() + ", the largest is " + ElectricBlastFurnaceBlockEntity.MAX_STOP;
            }
            String clipped = meter.clipped();
            if (clipped != null) {
                return clipped;
            }
            return meter.perTick() < 0 ? null : "it spent no power";
        }
    }

    /** The Resonance Crusher at its largest with every upgrade in, iron ore kept in its hatch and the dust taken out every tick. */
    private static final class Crusher extends Station {
        private final MultiblockRigs.Fork fork = new MultiblockRigs.Fork(CORNER, ResonanceCrusherBlockEntity.MAX_STOP);
        private final EnergyBalanceTests.Meter meter = new EnergyBalanceTests.Meter();
        private @Nullable EnergyBalanceTests.Rig rig;

        Crusher() {
            super("resonance_crusher", "crushing");
        }

        @Override
        public Vec3i claim() {
            BlockPos size = fork.far().subtract(CORNER);
            return new Vec3i(size.getX() + 5, size.getY() + 3, size.getZ() + 5);
        }

        @Override
        void raise(GameTestHelper helper) {
            rig = EnergyBalanceTests.resonanceCrusher(helper, CORNER, fork.stop());
            rig.surround().run();
            EnergyBalanceTests.start(rig.machine(), rig.place(), true);
        }

        private ResonanceCrusherBlockEntity crusher() {
            return (ResonanceCrusherBlockEntity) java.util.Objects.requireNonNull(rig).machine().get();
        }

        @Override
        void opened() {
            meter.reset();
        }

        @Override
        void tick() {
            EnergyBalanceTests.run(crusher(), java.util.Objects.requireNonNull(rig).upkeep(), meter);
        }

        @Override
        String report() {
            return String.format(Locale.ROOT, "%,.0f FE/t, a batch of %d, busy %d %%",
                    -meter.perTick(), crusher().maxBatch(), meter.dutyPercent());
        }

        @Override
        @Nullable String fault() {
            ResonanceCrusherBlockEntity crusher = crusher();
            if (!crusher.isFormed()) {
                return "the crusher is not formed";
            }
            if (crusher.stop() != ResonanceCrusherBlockEntity.MAX_STOP) {
                return "its stop is " + crusher.stop() + ", the largest is " + ResonanceCrusherBlockEntity.MAX_STOP;
            }
            String clipped = meter.clipped();
            if (clipped != null) {
                return clipped;
            }
            return meter.perTick() < 0 ? null : "it spent no power";
        }
    }

    /**
     * A chemical plant at its largest stop with every upgrade in, its inputs kept full and its
     * outputs emptied every tick, its buffer held at half: the Refinery making ethanol in lots of
     * 2,025, the Reactor Polymer in lots of 1,125, the chamber quartz in lots of 1,134, the rig
     * and the collider 81 at a time.
     */
    private static final class ChemicalPlant extends Station {
        private final EnergyBalanceTests.Meter meter = new EnergyBalanceTests.Meter();
        private final ChemicalRecipe.Kind kind;
        private @Nullable EnergyBalanceTests.Rig rig;

        ChemicalPlant(ChemicalRecipe.Kind kind) {
            super(BuiltInRegistries.BLOCK.getKey(ModBlocks.plant(kind)).getPath(), kind.name().toLowerCase(Locale.ROOT));
            this.kind = kind;
        }

        @Override
        public Vec3i claim() {
            int across = MultiblockRigs.plantSide(kind, ChemicalPlantBlockEntity.MAX_STOP);
            return new Vec3i(across + 4, MultiblockRigs.plantTall(kind, ChemicalPlantBlockEntity.MAX_STOP) + 2,
                    MultiblockRigs.plantDeep(kind, ChemicalPlantBlockEntity.MAX_STOP) + 4);
        }

        @Override
        void raise(GameTestHelper helper) {
            rig = EnergyBalanceTests.chemicalPlant(helper, CORNER, kind, ChemicalPlantBlockEntity.MAX_STOP);
            rig.surround().run();
            EnergyBalanceTests.start(rig.machine(), rig.place(), true);
            if (kind == ChemicalRecipe.Kind.DRILLING) {
                ShowroomPlants.maps(helper, CORNER, ChemicalPlantBlockEntity.MAX_STOP);
            }
        }

        private ChemicalPlantBlockEntity plant() {
            return (ChemicalPlantBlockEntity) java.util.Objects.requireNonNull(rig).machine().get();
        }

        @Override
        void opened() {
            meter.reset();
        }

        @Override
        void tick() {
            EnergyBalanceTests.run(plant(), java.util.Objects.requireNonNull(rig).upkeep(), meter);
        }

        @Override
        String report() {
            return String.format(Locale.ROOT, "%,.0f FE/t, a lot of %d, busy %d %%",
                    -meter.perTick(), plant().maxBatch(), meter.dutyPercent());
        }

        @Override
        @Nullable String fault() {
            ChemicalPlantBlockEntity plant = plant();
            if (!plant.isFormed()) {
                return "the plant is not formed";
            }
            if (plant.stop() != ChemicalPlantBlockEntity.MAX_STOP) {
                return "its stop is " + plant.stop() + ", the largest is " + ChemicalPlantBlockEntity.MAX_STOP;
            }
            String clipped = meter.clipped();
            if (clipped != null) {
                return clipped;
            }
            return meter.perTick() < 0 ? null : "it spent no power";
        }
    }

    /**
     * A store at its largest with everything inside it that goes in: a rack of the best crystals or
     * a Crate of its own kind in every spot, or as many fluids as the tank holds. Eight hatches in
     * the crown pull from what stands on them and eight in the floor push into what stands beside
     * them, all of the last tier, a Filter for its own kind in each that lets items or fluids out.
     */
    private static final class Stored extends Station {
        private static final int DOORS = 8;
        private static final int BEST_RUNG = 4;
        /** More of one kind than any store holds. */
        private static final long NEVER_REACHED = 1_000_000_000_000L;
        private final HatchKind kind;
        /** What stands at each hatch: refilled or emptied every tick, and how much that was. */
        private final List<LongSupplier> doors = new ArrayList<>();
        private final long[] passed = new long[2 * DOORS];
        private StoreRigs.@Nullable Store rig;
        private int ticks;

        Stored(String name, HatchKind kind) {
            super(name, "flowing");
            this.kind = kind;
        }

        private int size() {
            int most = switch (kind) {
                case ENERGY -> ServerConfig.valueOr(ServerConfig.VAULT_MAX_SIZE, 9);
                case FLUID -> ServerConfig.valueOr(ServerConfig.TANK_MAX_SIZE, 9);
                default -> ServerConfig.valueOr(ServerConfig.DEPOT_MAX_SIZE, 9);
            };
            return most % 2 == 0 ? most - 1 : most;
        }

        /** Half of what a Crate holds of an item. */
        private static int half() {
            return ServerConfig.valueOr(ServerConfig.CRATE_ITEMS, 65_536) / 2;
        }

        @Override
        public Vec3i claim() {
            return new Vec3i(size() + 4, size() + 4, size() + 4);
        }

        @Override
        void raise(GameTestHelper helper) {
            int size = size();
            StoreRigs.Store store = switch (kind) {
                case ENERGY -> StoreRigs.vault(helper, CORNER, size);
                case FLUID -> StoreRigs.tank(helper, CORNER, size);
                default -> StoreRigs.depot(helper, CORNER, size);
            };
            rig = store;
            List<ItemStack> items = kind == HatchKind.ITEM ? kinds(helper) : List.of();
            if (kind == HatchKind.ITEM) {
                store.with(StoreAddOn.COMPRESSION, StoreAddOn.CRAFTING);
            }
            if (kind != HatchKind.ENERGY) {
                // Asked at every stack that comes in, and never with anything to destroy.
                StoreAddOnBlockEntity voids = store.with(StoreAddOn.VOID).addOn(StoreAddOn.VOID);
                voids.filter().setStackInSlot(0, kind == HatchKind.FLUID ? StoreRigs.only(new FluidStack(FLUIDS.get().getFirst(), 1)) : StoreRigs.only(items.getFirst()));
                voids.setAbove(true);
                voids.setKeep(NEVER_REACHED);
            }
            int spot = 0;
            for (BlockPos at : store.inside()) {
                if (kind == HatchKind.ENERGY) {
                    StoreRigs.rack(helper, at, BEST_RUNG);
                } else if (kind == HatchKind.ITEM) {
                    StoreRigs.crate(helper, at, items.get(spot % items.size()), half());
                }
                spot++;
            }
            for (int door = 0; door < DOORS; door++) {
                // Two rows of the crown with a block between two hatches; every second block of the floor's two sides.
                int along = 1 + 2 * (door % 4);
                BlockPos in = CORNER.offset(along, size - 1, door < 4 ? 2 : 4);
                BlockPos out = CORNER.offset(door < 4 ? 0 : size - 1, 0, along);
                Direction away = door < 4 ? Direction.WEST : Direction.EAST;
                HatchBlockEntity from = PadsFluidEnergy.hatch(helper, in,
                        ModBlocks.hatch(kind, HatchDirection.INPUT, MachineTier.NETHERITE).get());
                HatchBlockEntity into = PadsFluidEnergy.hatch(helper, out,
                        ModBlocks.hatch(kind, HatchDirection.OUTPUT, MachineTier.NETHERITE).get());
                from.setAuto(true);
                into.setAuto(true);
                switch (kind) {
                    case ENERGY -> {
                        doors.add(charged(PadsFluidEnergy.bank(helper, in.above())));
                        doors.add(drained(PadsFluidEnergy.bank(helper, out.relative(away))));
                    }
                    case FLUID -> {
                        FluidStack fluid = new FluidStack(FLUIDS.get().get(door), 1);
                        into.filter().setStackInSlot(0, StoreRigs.only(fluid));
                        doors.add(well(helper, in.above(), fluid));
                        doors.add(basin(helper, out.relative(away)));
                    }
                    default -> {
                        into.filter().setStackInSlot(0, StoreRigs.only(items.get(door)));
                        doors.add(full(helper, in.above(), items.get(door)));
                        doors.add(emptied(helper, out.relative(away)));
                    }
                }
            }
            store.lay();
        }

        /** Water, lava, corium and the mod's chemicals: as many fluids as a tank takes. */
        private static final java.util.function.Supplier<List<Fluid>> FLUIDS = () -> {
            List<Fluid> fluids = new ArrayList<>(List.of(Fluids.WATER, Fluids.LAVA, ModFluids.CORIUM.get()));
            ModFluids.CHEMICALS.forEach(chemical -> fluids.add(chemical.source().get()));
            return fluids.subList(0, DOORS);
        };

        /** Items with no block or nugget of their own, a kind for every Crate as far as the game has them. */
        private static List<ItemStack> kinds(GameTestHelper helper) {
            List<ItemStack> kinds = BuiltInRegistries.ITEM.stream().filter(item -> item != Items.AIR && item.getDefaultMaxStackSize() == 64)
                    .map(ItemStack::new).filter(stack -> ItemFamily.of(helper.getLevel(), stack).forms().size() == 1).limit(1_000).toList();
            if (kinds.size() < DOORS) {
                throw new GameTestAssertException("the rig: only " + kinds.size() + " items stand alone");
            }
            return kinds;
        }

        private static LongSupplier charged(MachineBlockEntity bank) {
            return () -> {
                long room = bank.energyStorage().capacity() - bank.energyStorage().stored();
                bank.energyStorage().setEnergy(bank.energyStorage().capacity());
                return room;
            };
        }

        private static LongSupplier drained(MachineBlockEntity bank) {
            return () -> {
                long held = bank.energyStorage().stored();
                bank.energyStorage().setEnergy(0);
                return held;
            };
        }

        private static LongSupplier well(GameTestHelper helper, BlockPos at, FluidStack fluid) {
            HatchBlockEntity well = PadsFluidEnergy.hatch(helper, at,
                    ModBlocks.hatch(HatchKind.FLUID, HatchDirection.OUTPUT, MachineTier.NETHERITE).get());
            return () -> well.tank().fill(fluid.copyWithAmount(Integer.MAX_VALUE), IFluidHandler.FluidAction.EXECUTE);
        }

        private static LongSupplier basin(GameTestHelper helper, BlockPos at) {
            HatchBlockEntity basin = PadsFluidEnergy.hatch(helper, at,
                    ModBlocks.hatch(HatchKind.FLUID, HatchDirection.INPUT, MachineTier.NETHERITE).get());
            return () -> basin.tank().drain(Integer.MAX_VALUE, IFluidHandler.FluidAction.EXECUTE).getAmount();
        }

        private static LongSupplier full(GameTestHelper helper, BlockPos at, ItemStack item) {
            BarrelBlockEntity barrel = barrel(helper, at);
            return () -> {
                long put = 0;
                for (int slot = 0; slot < barrel.getContainerSize(); slot++) {
                    int room = item.getMaxStackSize() - barrel.getItem(slot).getCount();
                    if (room > 0) {
                        barrel.setItem(slot, item.copyWithCount(item.getMaxStackSize()));
                        put += room;
                    }
                }
                return put;
            };
        }

        private static LongSupplier emptied(GameTestHelper helper, BlockPos at) {
            BarrelBlockEntity barrel = barrel(helper, at);
            return () -> {
                long held = 0;
                for (int slot = 0; slot < barrel.getContainerSize(); slot++) {
                    held += barrel.removeItemNoUpdate(slot).getCount();
                }
                return held;
            };
        }

        private static BarrelBlockEntity barrel(GameTestHelper helper, BlockPos at) {
            helper.setBlock(at, Blocks.BARREL);
            return EnergyBalanceTests.at(helper, at, BarrelBlockEntity.class);
        }

        /** Half full of everything it holds: a hatch that brings more than its twin takes fills nothing up in a window. */
        private void hold() {
            StoreRigs.Store store = java.util.Objects.requireNonNull(rig);
            switch (kind) {
                case ENERGY -> {
                    MachineEnergyStorage charge = store.vault().energyStorage();
                    charge.setEnergy(charge.capacity() / 2);
                }
                case FLUID -> {
                    LayeredTank tank = store.tank().tank();
                    long each = tank.capacity() / 2 / DOORS;
                    tank.set(FLUIDS.get().stream().map(fluid -> new FluidLayer(new FluidStack(fluid, 1), each)).toList());
                }
                default -> {
                    DepotStock stock = store.depot().stock();
                    for (ItemStack item : kinds(helper()).subList(0, DOORS)) {
                        DepotStock.Holding holding = stock.holdingOf(item);
                        long over = (holding == null ? 0 : holding.count()) - half();
                        if (over > 0) {
                            stock.extract(holding, 0, (int) over, false);
                        } else {
                            stock.insert(item, (int) -over, false);
                        }
                    }
                }
            }
        }

        @Override
        void opened() {
            java.util.Arrays.fill(passed, 0);
            ticks = 0;
            hold();
            doors.forEach(LongSupplier::getAsLong);
        }

        @Override
        void tick() {
            for (int door = 0; door < doors.size(); door++) {
                passed[door] += doors.get(door).getAsLong();
            }
            ticks++;
        }

        private double perTick(int first) {
            long sum = 0;
            for (int door = first; door < passed.length; door += 2) {
                sum += passed[door];
            }
            return ticks == 0 ? 0 : (double) sum / ticks;
        }

        @Override
        String report() {
            String unit = switch (kind) {
                case ENERGY -> "FE";
                case FLUID -> "mB";
                default -> "items";
            };
            return String.format(Locale.ROOT, "%d wide: %,.0f %s a tick in through %d hatches, %,.0f %s a tick out through %d",
                    size(), perTick(0), unit, DOORS, perTick(1), unit, DOORS);
        }

        @Override
        @Nullable String fault() {
            StoreRigs.Store store = java.util.Objects.requireNonNull(rig);
            StoreBlockEntity standing = store.at(StoreBlockEntity.class);
            String size = notTheLargest(standing);
            if (size != null) {
                return size;
            }
            if (ticks == 0) {
                return "no tick of it was counted";
            }
            for (int door = 0; door < passed.length; door++) {
                if (passed[door] == 0) {
                    return "nothing passed through its " + (door % 2 == 0 ? "input" : "output") + " hatch " + door / 2;
                }
            }
            return null;
        }

        @Override
        void clear() {
            doors.clear();
            rig = null;
        }
    }

    /** The Geothermal Fissure Tap on the largest plate, every chunk under it kept hot. */
    private static final class Tap extends Station {
        private final EnergyBalanceTests.Meter meter = new EnergyBalanceTests.Meter();
        private List<ChunkPos> chunks = List.of();

        Tap() {
            super("geothermal_tap", "tapping");
        }

        private static int plate() {
            int size = Math.max(5, ServerConfig.valueOr(ServerConfig.GEOTHERMAL_MAX_SIZE, 15));
            return size % 2 == 0 ? size - 1 : size;
        }

        @Override
        public Vec3i claim() {
            return new Vec3i(plate() + 4, 5, plate() + 4);
        }

        @Override
        void raise(GameTestHelper helper) {
            int plate = plate();
            chunks = GeothermalTapBlockEntity.chunksOf(helper.absolutePos(CORNER),
                    helper.absolutePos(CORNER.offset(plate - 1, 0, plate - 1)));
            warm();
            MultiblockRigs.buildTap(helper, CORNER, plate, plate, pos -> true);
        }

        /** A pocket that never runs down: the row is the tap's rate, not a chunk's luck. */
        private void warm() {
            ServerLevel level = helper().getLevel();
            for (ChunkPos chunk : chunks) {
                HeatPockets.get(level).set(chunk, EnergyBalanceTests.POCKET, EnergyBalanceTests.POCKET, level.getGameTime());
            }
        }

        private GeothermalTapBlockEntity tap() {
            return EnergyBalanceTests.at(helper(), MultiblockRigs.tapPos(CORNER, plate(), plate()), GeothermalTapBlockEntity.class);
        }

        /** Warm from the first tick of the window, as the balance row is: the row is the rating, not the climb to it. */
        @Override
        void opened() {
            EnergyBalanceTests.prime(tap());
            meter.reset();
        }

        @Override
        void tick() {
            EnergyBalanceTests.run(tap(), this::warm, meter);
        }

        @Override
        String report() {
            GeothermalTapBlockEntity tap = tap();
            return String.format(Locale.ROOT, "%,.0f FE a tick, busy %d %%, %d plates over %d chunks",
                    meter.perTick(), meter.dutyPercent(), tap.plates(), tap.tappedChunks().size());
        }

        @Override
        @Nullable String fault() {
            GeothermalTapBlockEntity tap = tap();
            if (!tap.isFormed()) {
                return "the tap is not formed";
            }
            if (tap.plates() != plate() * plate()) {
                return "its plate is " + tap.plates() + " blocks, the largest is " + plate() * plate();
            }
            // The world rolls a pocket of its own for a chunk, and one of those carried a short run
            // with this station's never set: so the pocket is asked whose it is, not only the power.
            ServerLevel level = helper().getLevel();
            for (ChunkPos chunk : chunks) {
                long capacity = HeatPockets.get(level).capacity(level, chunk);
                if (capacity != EnergyBalanceTests.POCKET) {
                    return String.format(Locale.ROOT, "the pocket under chunk %d, %d holds %,d FE: the world's own, not the %,d this station keeps there",
                            chunk.x, chunk.z, capacity, EnergyBalanceTests.POCKET);
                }
            }
            return underItsRating(meter, tap.ratedEnergyPerTick());
        }
    }

    /** The Tesla Array at its largest size, under a clear sky and then under its own storm. */
    private static final class Array extends Station {
        private static final String STORM = "storm";
        private static final int SIZE = TeslaShape.MAX_SIZE;
        /**
         * Held empty, which reads right at any buffer a config gives: on the half pin a storm
         * tick has to fit half the buffer, and at the 25k a coil the array first had it did not.
         */
        private final EnergyBalanceTests.Meter meter = new EnergyBalanceTests.Meter(EnergyBalanceTests.Meter.Pin.EMPTY);

        Array() {
            super("tesla_array", "clear", STORM);
        }

        private static BlockPos centre() {
            int radius = TeslaShape.layout(SIZE).radius();
            return new BlockPos(radius + 2, 2, radius + 2);
        }

        @Override
        public Vec3i claim() {
            TeslaShape.Layout layout = TeslaShape.layout(SIZE);
            return new Vec3i(2 * layout.radius() + 5, layout.height() + 2, 2 * layout.radius() + 5);
        }

        @Override
        void raise(GameTestHelper helper) {
            TeslaShape.Layout layout = TeslaShape.layout(SIZE);
            int out = layout.radius() - 1;
            if (layout.partAt(out, 0, 0) != TeslaShape.Part.DECK) {
                throw new GameTestAssertException("the rig: no deck " + out + " east of the middle to put the water hatch in");
            }
            // A netherite fluid input hatch in the deck: a seeding's water is more than the plain one holds.
            BlockPos hatch = centre().east(out);
            MultiblockRigs.buildArray(helper, centre(), SIZE, pos -> !pos.equals(hatch));
            helper.setBlock(hatch, ModBlocks.hatch(HatchKind.FLUID, HatchDirection.INPUT, MachineTier.NETHERITE).get());
        }

        private TeslaArrayBlockEntity array() {
            return EnergyBalanceTests.at(helper(), MultiblockRigs.arrayPos(centre(), SIZE), TeslaArrayBlockEntity.class);
        }

        /** Warm from the first tick of the window, as the balance row is. */
        @Override
        void opened() {
            EnergyBalanceTests.prime(array());
            meter.reset();
        }

        @Override
        void tick() {
            TeslaArrayBlockEntity array = array();
            if (phase().equals(STORM) && array.isFormed() && !array.hasLocalStorm()) {
                EnergyBalanceTests.seed(array, helper().getLevel());
            }
            EnergyBalanceTests.run(array, () -> {
            }, meter);
        }

        @Override
        String report() {
            TeslaArrayBlockEntity array = array();
            return String.format(Locale.ROOT, "%,.0f FE a tick, size %d, %d coil blocks, %d under the sky, weather x%s%s",
                    meter.perTick(), array.size(), array.coils(), array.coilsWithSky(), array.weatherFactor(),
                    array.hasLocalStorm() ? ", its own storm overhead" : "");
        }

        @Override
        @Nullable String fault() {
            TeslaArrayBlockEntity array = array();
            if (!array.isFormed()) {
                return "the array is not formed: " + whereItBreaks(array, SIZE, 0, 0);
            }
            if (array.size() != SIZE) {
                return "it is size " + array.size() + ", the largest is " + SIZE;
            }
            if (array.coilsWithSky() != array.coils()) {
                return array.coilsWithSky() + " of its " + array.coils() + " coil blocks stand under the sky";
            }
            if (phase().equals(STORM) != array.hasLocalStorm()) {
                return phase().equals(STORM) ? "no storm stands over it" : "a storm stands over it";
            }
            return underItsRating(meter, array.ratedEnergyPerTick());
        }
    }

    // ------------------------------------------------------------------ a black hole

    /** A Containment Cell with a large hole in it, which nobody feeds and whose power never runs down: what holding one costs, and drawing it. */
    private static final class Cell extends Station {
        private static final double LARGE = 80;
        private static final BlockPos MIDDLE = CORNER.offset(CellShape.HALF, CellShape.HALF, CellShape.HALF);
        private long used;
        private int ticks;

        Cell() {
            super("containment_cell", "holding");
        }

        @Override
        public Vec3i claim() {
            return new Vec3i(CellShape.SIZE + 4, CellShape.SIZE + 4, CellShape.SIZE + 4);
        }

        @Override
        void raise(GameTestHelper helper) {
            HoleRigs.lay(helper.getLevel(), helper.absolutePos(MIDDLE), Direction.NORTH);
            cell().takeIn(new HoleMass(LARGE), new UUID(0, 1), ModItems.CONTAINMENT_CELL.toStack());
        }

        private ContainmentCellBlockEntity cell() {
            return EnergyBalanceTests.at(helper(), CellShape.controller(MIDDLE, Direction.NORTH), ContainmentCellBlockEntity.class);
        }

        @Override
        void opened() {
            used = 0;
            ticks = 0;
        }

        @Override
        void tick() {
            MachineEnergyStorage charge = cell().energyStorage();
            used += charge.capacity() - charge.stored();
            ticks++;
            charge.setEnergy(charge.capacity());
            cell().mass().resize(LARGE);
        }

        @Override
        String report() {
            return String.format(Locale.ROOT, "a hole of %.0f %%, %,.0f FE a tick", LARGE, ticks == 0 ? 0 : (double) used / ticks);
        }

        @Override
        @Nullable String fault() {
            return !cell().isFormed() ? "the cell is not whole" : !cell().holdsOne() ? "it let its hole go" : used == 0 ? "it used no power" : null;
        }

        /** Wiped block by block a cell lets its hole out, which would go on with the ground. */
        @Override
        void clear() {
            BlockPos min = CellShape.min(helper().absolutePos(MIDDLE));
            BlockPos.betweenClosed(min, min.offset(CellShape.SIZE - 1, CellShape.SIZE - 1, CellShape.SIZE - 1)).forEach(pos -> helper().getLevel().removeBlockEntity(pos));
        }
    }

    // ------------------------------------------------------------------ every single-block machine

    /**
     * Every machine and generator that works by itself, each on its own plot with everything it
     * needs kept stocked, every upgrade slot full and the top tier in. The Surge Bank and the
     * Impact Dynamo stand there too and do nothing: one is a buffer, the other is paid per landing.
     */
    private static final class MachineHall extends Station {
        private static final int APART = 10;
        private static final int WATER = 16;
        private final List<String> names = new ArrayList<>();
        private final List<EnergyBalanceTests.Rig> rigs = new ArrayList<>();
        private final List<EnergyBalanceTests.Meter> meters = new ArrayList<>();

        MachineHall() {
            super("machine_hall", "running");
        }

        private static BlockPos plot(int index) {
            return new BlockPos(4 + APART * index, 2, 4);
        }

        @Override
        public Vec3i claim() {
            return new Vec3i(4 + APART * 13, WATER + 4, 10);
        }

        @Override
        public int settleTicks() {
            return 200;
        }

        @Override
        public int proveTicks() {
            return 200;
        }

        private void add(String name, EnergyBalanceTests.Rig rig) {
            names.add(name);
            rigs.add(rig);
            meters.add(new EnergyBalanceTests.Meter());
        }

        @Override
        void raise(GameTestHelper helper) {
            add("corrosion_cell", EnergyBalanceTests.corrosionCell(helper, plot(0)));
            add("hydrostatic", EnergyBalanceTests.hydrostatic(helper, plot(1)));
            add("photovore", EnergyBalanceTests.photovore(helper, plot(2)));
            add("spawner_siphon", EnergyBalanceTests.spawnerSiphon(helper, plot(3), false));
            add("enchantment_combustor", EnergyBalanceTests.enchantmentCombustor(helper, plot(4)));
            add("crystal_charger", EnergyBalanceTests.crystalCharger(helper, plot(6)));
            add("block_shifter", WorldMachineRigs.blockShifter(helper, plot(9)));
            add("harvester", WorldMachineRigs.harvester(helper, plot(10), true));
            add("pump", WorldMachineRigs.pump(helper, plot(11), true));
            add("arc_pylon", WorldMachineRigs.arcPylon(helper, plot(12)));
            // The water column stands in a glass tube here; in its test the template's walls hold it.
            for (int y = 1; y <= WATER; y++) {
                for (Direction side : Direction.Plane.HORIZONTAL) {
                    helper.setBlock(plot(1).above(y).relative(side), Blocks.GLASS);
                }
            }
            for (EnergyBalanceTests.Rig rig : rigs) {
                rig.surround().run();
                EnergyBalanceTests.start(rig.machine(), rig.place(), true);
            }
            helper.setBlock(plot(7), ModBlocks.SURGE_BANK.get());
            helper.setBlock(plot(8), ModBlocks.IMPACT_DYNAMO.get());
        }

        @Override
        void opened() {
            meters.forEach(EnergyBalanceTests.Meter::reset);
        }

        @Override
        void tick() {
            for (int index = 0; index < rigs.size(); index++) {
                EnergyBalanceTests.Rig rig = rigs.get(index);
                EnergyBalanceTests.run(rig.machine().get(), rig.upkeep(), meters.get(index));
            }
        }

        @Override
        String report() {
            StringBuilder line = new StringBuilder();
            for (int index = 0; index < rigs.size(); index++) {
                line.append(index == 0 ? "" : ", ").append(String.format(Locale.ROOT, "%s %,.0f FE a tick busy %d %%",
                        names.get(index), meters.get(index).perTick(), meters.get(index).dutyPercent()));
            }
            return line + "; the Surge Bank and the Impact Dynamo stand idle";
        }

        @Override
        @Nullable String fault() {
            List<String> idle = new ArrayList<>();
            for (int index = 0; index < rigs.size(); index++) {
                if (meters.get(index).perTick() == 0 && meters.get(index).dutyPercent() == 0) {
                    idle.add(names.get(index));
                }
            }
            return idle.isEmpty() ? null : "these did nothing: " + String.join(", ", idle);
        }

        @Override
        void clear() {
            names.clear();
            rigs.clear();
            meters.clear();
        }
    }

    // ------------------------------------------------------------------ the build hologram

    /**
     * A lone Tesla Array controller with its size slider at the top: the largest hologram the mod
     * draws. The drawing is the client's; what the server can say is that the controller stands,
     * has nothing built round it and asks for the largest size.
     */
    private static final class HologramStation extends Station {
        private static final Set<Extent> ALL = Set.of(Extent.values());

        HologramStation() {
            super("hologram", "largest");
        }

        private static BlockPos place() {
            return new BlockPos(TeslaShape.layout(TeslaShape.MAX_SIZE).radius() + 2, 2, 2);
        }

        @Override
        public Vec3i claim() {
            TeslaShape.Layout layout = TeslaShape.layout(TeslaShape.MAX_SIZE);
            return new Vec3i(2 * layout.radius() + 5, layout.height() + 2, 2 * layout.radius() + 5);
        }

        @Override
        void raise(GameTestHelper helper) {
            helper.setBlock(place(), ModBlocks.TESLA_ARRAY.get().defaultBlockState()
                    .setValue(MultiblockControllerBlock.FACING, Direction.NORTH));
            MultiblockControllerBlockEntity controller = controller();
            for (Extent extent : controller.sliders()) {
                controller.setPreviewSize(extent, controller.sliderMax(extent));
            }
        }

        private MultiblockControllerBlockEntity controller() {
            return EnergyBalanceTests.at(helper(), place(), MultiblockControllerBlockEntity.class);
        }

        @Override
        public @Nullable Hologram hologram(String phase) {
            if (!standing()) {
                return null;
            }
            MultiblockControllerBlockEntity controller = controller();
            return new Hologram(helper().absolutePos(place()), controller.previewSize(Extent.WIDTH),
                    controller.previewSize(Extent.HEIGHT), controller.previewSize(Extent.DEPTH));
        }

        @Override
        String report() {
            MultiblockControllerBlockEntity controller = controller();
            return "a preview of " + controller.previewSize(Extent.WIDTH) + " x " + controller.previewSize(Extent.HEIGHT)
                    + " x " + controller.previewSize(Extent.DEPTH) + " asked for";
        }

        @Override
        @Nullable String fault() {
            MultiblockControllerBlockEntity controller = controller();
            if (controller.isFormed()) {
                return "the controller formed, so there is nothing left to preview";
            }
            for (Extent extent : controller.sliders()) {
                if (ALL.contains(extent) && controller.previewSize(extent) != controller.sliderMax(extent)) {
                    return "the preview's " + extent.name().toLowerCase(Locale.ROOT) + " is " + controller.previewSize(extent)
                            + ", the largest is " + controller.sliderMax(extent);
                }
            }
            return null;
        }
    }
}
