package dev.symo.actualgenerators.gametest;

import com.mojang.logging.LogUtils;
import dev.symo.actualgenerators.gametest.ShowroomMiner.Digger;
import dev.symo.actualgenerators.storage.DepotStock;
import dev.symo.actualgenerators.world.AreaMachineBlockEntity;
import dev.symo.actualgenerators.world.PumpBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Predicate;

/**
 * The gate of the showroom's chunk miner ({@link ShowroomMiner}). The world of the tests is flat and four layers deep, so
 * it brings a hill of its own: stone over deepslate, dirt and grass on top, ores, gravel, a cave with a lake and a pocket
 * of lava, both half in the chunk and half in the rock beside it. The miner is laid on the hill as the showroom lays it
 * on its ground and then left alone: all a player does is click its lever, three times.
 */
final class ShowroomMinerProof {
    private static final Logger LOGGER = LogUtils.getLogger();
    /** The hill's height over the bedrock: that of a ground at y 65, a little over the sea, as the showroom's is. */
    private static final int LAYERS = 125;
    /** Rock left standing round the station's ground, and room over it that is looked at too. */
    private static final int ROUND = 3;
    private static final int OVER = 12;
    /** Ticks it is watched with the lever off, before and after. */
    private static final int WATCHED = 60;
    /** Ticks until what was on its way from a machine to the Depot lies there. */
    private static final int UNDERWAY = 60;
    /** So many chunks the miner's vault has to pay for at least. */
    private static final int VAULTS_WORTH = 10;
    /** What Fortune III makes of an ore is 2.2 on the average; a chunk's worth of them never makes so little by chance. */
    private static final double FORTUNE = 1.7;
    /** One jumps a block and a quarter, and not over a fence. */
    private static final double JUMP = 1.25;
    /**
     * Ticks over which its speed is measured, four operations of a Shifter that is not warm yet; and the share of the usual one that no
     * stretch between the first and the last may be under.
     */
    private static final int STRETCH = 12;
    private static final double EVEN = 0.6;
    private static final int ENOUGH = 6;

    private final GameTestHelper real;
    private final ServerLevel level;
    private final ShowroomMiner miner = new ShowroomMiner();
    private final BlockPos origin;
    private final List<ChunkPos> chunks;
    /** The hill and what stands on it, as it was before anybody pulled the lever. */
    private final BlockState[] before;
    private final BoundingBox watched;
    /** The tick each floor broke its first block, 0 for not yet. */
    private long[] began = new long[0];
    /** The first floor that did not wait for the one above it. A step that waits swallows what it throws, so this is asked for after it. */
    private @Nullable String early;
    /** Blocks dug in every {@link #STRETCH} ticks since the lever was pulled last, and how many stood at the end of the last one. */
    private final List<Integer> paces = new ArrayList<>();
    private int stood;
    private int leftStanding;
    private long lying;
    private long power;
    private long started;
    private long ticks;
    private long nanos;
    private long worst;
    private long idleNanos;

    private ShowroomMinerProof(GameTestHelper real, int x) {
        this.real = real;
        level = real.getLevel();
        BlockPos column = ShowroomMiner.originBeside(new BlockPos(x, 0, BenchStations.FAR_Z));
        // The station's own ground is the layer over its corner's.
        origin = column.atY(level.getMinBuildHeight() + ShowroomMiner.BEDROCK + LAYERS - 2);
        chunks = BenchStations.chunksOver(origin, miner.claim(), BenchStations.MARGIN);
        watched = BoundingBox.fromCorners(from().below(), to());
        before = new BlockState[watched.getXSpan() * watched.getYSpan() * watched.getZSpan()];
    }

    static void prove(GameTestHelper real, int x) {
        new ShowroomMinerProof(real, x).run();
    }

    private void run() {
        real.testInfo.addListener(new GameTestListener() {
            @Override
            public void testStructureLoaded(GameTestInfo test) {
            }

            @Override
            public void testPassed(GameTestInfo test, GameTestRunner runner) {
            }

            @Override
            public void testFailed(GameTestInfo test, GameTestRunner runner) {
                LOGGER.info("[showroom] at the failure: miner: {}", miner.did());
                end();
            }

            @Override
            public void testAddedForRerun(GameTestInfo old, GameTestInfo next, GameTestRunner runner) {
            }
        });
        chunks.forEach(chunk -> level.setChunkForced(chunk.x, chunk.z, true));
        real.startSequence()
                .thenWaitUntil(() -> {
                    ChunkPos waiting = BenchStations.notTicking(level, chunks);
                    if (waiting != null) {
                        throw new GameTestAssertException("the chunk miner: chunk " + waiting + " at the far place is not ticking");
                    }
                })
                .thenExecute(() -> {
                    hill(true);
                    miner.build(level, origin);
                    began = new long[ShowroomMiner.floorOf(miner.shifters().size() - 1) + 1];
                })
                .thenWaitUntil(() -> {
                    String wrong = miner.wrong();
                    if (wrong != null) {
                        throw new GameTestAssertException("the chunk miner: " + wrong);
                    }
                })
                .thenIdle(UNDERWAY)
                .thenExecute(() -> {
                    look();
                    assertTheAreasAreTheChunk();
                    assertNobodyFallsIn();
                })
                .thenExecuteFor(WATCHED, () -> idleNanos += lastTick())
                .thenExecute(() -> {
                    assertNothingRan();
                    power = power();
                    pull();
                })
                // Into the second floor, so that the pad at the Depot is what has to stop it.
                .thenWaitUntil(() -> digging(began.length < 2 || began[1] > 0 ? null : "floor 2 has not begun"))
                .thenExecute(this::pull)
                .thenExecute(this::assertFloorAfterFloor)
                .thenIdle(UNDERWAY)
                .thenExecute(() -> {
                    leftStanding = standing().size();
                    lying = miner.depot().depot().held();
                    real.assertTrue(lying > 0, "nothing of what was dug has arrived in the Depot");
                    real.assertTrue(leftStanding > 0, "the rig: the chunk was dug before the lever was pushed back");
                })
                .thenIdle(WATCHED)
                .thenExecute(() -> {
                    real.assertValueEqual(standing().size(), leftStanding, "blocks left in the chunk a while after the lever was pushed back");
                    real.assertValueEqual(miner.depot().depot().held(), lying, "what lies in the Depot a while after the lever was pushed back");
                    pull();
                })
                .thenWaitUntil(() -> {
                    Digger last = miner.shifters().getLast();
                    digging(at(new BlockPos(miner.holeTo().getX(), last.bottom(), miner.holeTo().getZ())).isAir() ? null
                            : "the last block of the chunk still stands");
                })
                .thenIdle(UNDERWAY)
                .thenWaitUntil(() -> {
                    List<BlockPos> left = standing();
                    if (!left.isEmpty()) {
                        throw new GameTestAssertException(left.size() + " blocks are left in the chunk, the first is " + at(left.getFirst()) + " at "
                                + left.getFirst().toShortString());
                    }
                    BlockPos dark = miner.darkSpot(miner.helper());
                    if (dark != null) {
                        throw new GameTestAssertException("the hole is dark at " + dark.toShortString());
                    }
                })
                .thenExecute(() -> {
                    row();
                    assertTheVaultPaysForIt();
                    assertFloorAfterFloor();
                    assertOneSpeed();
                    assertNothingElseChanged();
                    assertAllOfItLiesThere();
                    end();
                })
                .thenSucceed();
    }

    private void end() {
        miner.remove();
        hill(false);
        level.getEntitiesOfClass(ItemEntity.class, AABB.encapsulatingFullBlocks(from(), to())).forEach(ItemEntity::discard);
        chunks.forEach(chunk -> level.setChunkForced(chunk.x, chunk.z, false));
    }

    // ------------------------------------------------------------------ the hill

    private BlockPos from() {
        return new BlockPos(origin.getX() - ROUND, level.getMinBuildHeight() + ShowroomMiner.BEDROCK - 1, origin.getZ() - ROUND);
    }

    private BlockPos to() {
        return new BlockPos(origin.getX() + miner.claim().getX() + ROUND - 1, origin.getY() + 1 + OVER, origin.getZ() + miner.claim().getZ() + ROUND - 1);
    }

    /** Laid, or gone again; no neighbour is told, as when a world is made. */
    private void hill(boolean stands) {
        for (BlockPos at : BlockPos.betweenClosed(from(), to().atY(origin.getY() + 1))) {
            BlockState state = stands ? rock(at.subtract(origin).atY(at.getY() - from().getY() - 1)) : Blocks.AIR.defaultBlockState();
            level.setBlock(at, state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
    }

    /** What the hill is at a place: x and z from the station's corner, y the layers over the lowest one that is dug. */
    private static BlockState rock(BlockPos at) {
        int height = at.getY();
        if (height >= LAYERS - 3) {
            return (height == LAYERS - 1 ? Blocks.GRASS_BLOCK : Blocks.DIRT).defaultBlockState();
        }
        // Half of it west of the hole, under the Depot.
        if (within(at, 14, LAYERS / 2, 12, 8, 4, 5)) {
            return (height < LAYERS / 2 - 1 ? Blocks.WATER : Blocks.AIR).defaultBlockState();
        }
        // Half of it south of the hole.
        if (within(at, 22, 8, 20, 3, 2, 3)) {
            return Blocks.LAVA.defaultBlockState();
        }
        // Low in every floor, where a book would long be used up.
        if (height % 32 < 12 && height % 4 == 0 && Math.floorMod(at.getX(), 4) == 1 && Math.floorMod(at.getZ(), 4) == 1) {
            return Blocks.DIAMOND_ORE.defaultBlockState();
        }
        int kind = (int) Math.floorMod(Mth.getSeed(at.getX(), height, at.getZ()) >> 16, 100L);
        Block block = kind < 2 ? Blocks.COAL_ORE : kind < 4 ? Blocks.IRON_ORE : kind < 5 ? Blocks.REDSTONE_ORE : kind < 7 ? Blocks.GRAVEL
                : kind < 13 ? Blocks.ANDESITE : kind < 16 ? Blocks.TUFF : height < LAYERS / 3 ? Blocks.DEEPSLATE : Blocks.STONE;
        return block.defaultBlockState();
    }

    private static boolean within(BlockPos at, double x, double y, double z, double wide, double tall, double deep) {
        return Mth.square((at.getX() - x) / wide) + Mth.square((at.getY() - y) / tall) + Mth.square((at.getZ() - z) / deep) <= 1;
    }

    // ------------------------------------------------------------------ what a player does and sees

    private void pull() {
        started = level.getGameTime();
        paces.clear();
        stood = dry();
        LogicPadTests.rightClick(miner.helper(), LogicPadTests.testPlayer(miner.helper(), "showroom", 2), miner.lever(), false);
    }

    private long lastTick() {
        MinecraftServer server = level.getServer();
        long[] times = server.getTickTimesNanos();
        return times[Math.floorMod(server.getTickCount() - 1, times.length)];
    }

    private BlockState at(BlockPos pos) {
        return miner.helper().getBlockState(pos);
    }

    private long inTheDepot(Item item) {
        long found = 0;
        for (DepotStock.Holding holding : miner.depot().depot().stock().holdings()) {
            int form = holding.family().formOf(item.getDefaultInstance());
            if (form >= 0) {
                found += holding.count() / holding.family().unit(form);
            }
        }
        return found;
    }

    /** One tick of digging: counted, and no floor may begin before the colour of the one above lies in the Depot. */
    private void digging(@Nullable String waitsFor) {
        ticks++;
        long took = lastTick();
        nanos += took;
        // The first two are what this gate itself looked at before it clicked.
        worst = ticks > 2 ? Math.max(worst, took) : 0;
        if (ticks % STRETCH == 0) {
            int stands = dry();
            paces.add(stood - stands);
            stood = stands;
        }
        for (int floor = 0; floor < began.length; floor++) {
            int top = miner.shifters().get(floor * ShowroomMiner.SHIFTERS_A_FLOOR).top();
            BlockPos first = new BlockPos(miner.holeFrom().getX(), top, miner.holeFrom().getZ());
            if (began[floor] == 0 && at(first).isAir()) {
                began[floor] = ticks;
                Item colour = floor == 0 ? null : miner.colourOf(floor - 1);
                if (early == null && colour != null && inTheDepot(colour) == 0) {
                    early = "floor " + (floor + 1) + " began before the colour of the floor above it lay in the Depot";
                }
            }
        }
        if (waitsFor != null) {
            throw new GameTestAssertException(waitsFor + " " + (level.getGameTime() - started) + " ticks after the lever was pulled; "
                    + miner.depot().depot().held() + " items lie in the Depot");
        }
    }

    // ------------------------------------------------------------------ what has to hold

    private void assertFloorAfterFloor() {
        if (early != null) {
            throw new GameTestAssertException(early);
        }
    }

    /**
     * From the first stretch it dug in to the last but one, none is slow: the pit goes down at one speed, from floor to floor as well. How many stretches
     * that are hangs on the tick the lever was pulled in, eight or nine; fewer than {@link #ENOUGH} would say nothing about a speed.
     */
    private void assertOneSpeed() {
        int first = 0;
        while (first < paces.size() && paces.get(first) == 0) {
            first++;
        }
        List<Integer> dug = paces.subList(Math.min(first + 1, paces.size()), Math.max(first + 1, paces.size() - 1));
        real.assertTrue(dug.size() >= ENOUGH, "only " + dug.size() + " stretches of " + STRETCH + " ticks were dug in: " + paces);
        int usual = dug.stream().sorted().toList().get(dug.size() / 2);
        List<String> slow = new ArrayList<>();
        for (int i = 0; i < dug.size(); i++) {
            if (dug.get(i) < EVEN * usual) {
                slow.add(dug.get(i) + " in stretch " + (first + 1 + i));
            }
        }
        real.assertTrue(slow.isEmpty(), "the pit does not go down at one speed: usually " + usual + " blocks in " + STRETCH + " ticks, and " + slow.size()
                + " of " + dug.size() + " stretches are slow: " + slow.subList(0, Math.min(12, slow.size())));
    }

    /** Blocks of the chunk that still stand, without what is a fluid. */
    private int dry() {
        int found = 0;
        for (BlockPos at : BlockPos.betweenClosed(miner.holeFrom(), miner.holeTo())) {
            BlockState is = at(at);
            if (!is.isAir() && is.getFluidState().isEmpty()) {
                found++;
            }
        }
        return found;
    }

    private void look() {
        for (BlockPos at : BlockPos.betweenClosed(from().below(), to())) {
            before[place(at)] = level.getBlockState(at);
        }
    }

    private int place(BlockPos at) {
        return ((at.getY() - watched.minY()) * watched.getZSpan() + at.getZ() - watched.minZ()) * watched.getXSpan() + at.getX() - watched.minX();
    }

    /** What stood at a place in the world before anybody pulled the lever. */
    private BlockState before(BlockPos at) {
        return before[place(at)];
    }

    /** What of the chunk is still there, a fluid as well. */
    private List<BlockPos> standing() {
        List<BlockPos> left = new ArrayList<>();
        for (BlockPos at : BlockPos.betweenClosed(miner.holeFrom(), miner.holeTo())) {
            if (!at(at).isAir()) {
                left.add(at.immutable());
            }
        }
        return left;
    }

    private long power() {
        long held = miner.vault().vault().held();
        for (Digger digger : miner.shifters()) {
            held += miner.shifter(digger).energyStorage().stored();
        }
        for (Digger digger : miner.pumps()) {
            held += miner.pump(digger).energyStorage().stored();
        }
        return held;
    }

    /** Nothing fills the miner's vault, since a chunk is dug once: what that takes is next to nothing of what it holds. */
    private void assertTheVaultPaysForIt() {
        long took = power - power();
        real.assertTrue(took > 0 && took * VAULTS_WORTH < power, "the chunk took " + took + " of the " + power + " FE its Flux Vault and machines held, more than one in "
                + VAULTS_WORTH);
    }

    /** Every machine works in the one chunk, a Pump in all its columns, and between them the Shifters reach each block of it once. */
    private void assertTheAreasAreTheChunk() {
        BlockPos from = miner.helper().absolutePos(miner.holeFrom());
        BlockPos to = miner.helper().absolutePos(miner.holeTo());
        real.assertValueEqual(new ChunkPos(to), new ChunkPos(from), "the chunk of the hole's one corner and of the other");
        real.assertValueEqual(to.getX() - from.getX() + 1, 16, "how wide the hole is");
        BoundingBox hole = BoundingBox.fromCorners(from, to);
        List<AreaMachineBlockEntity> machines = new ArrayList<>();
        miner.shifters().forEach(digger -> machines.add(miner.shifter(digger)));
        for (BlockPos at : BlockPos.betweenClosed(from, to)) {
            long times = machines.stream().filter(shifter -> shifter.box().isInside(at)).count();
            real.assertTrue(times == 1, times + " Shifters dig " + at.toShortString());
        }
        miner.pumps().forEach(digger -> machines.add(miner.pump(digger)));
        for (AreaMachineBlockEntity machine : machines) {
            BoundingBox box = machine.box();
            boolean inside = box.minX() >= hole.minX() && box.maxX() <= hole.maxX() && box.minZ() >= hole.minZ() && box.maxZ() <= hole.maxZ();
            boolean wide = !(machine instanceof PumpBlockEntity) || box.getXSpan() == hole.getXSpan() && box.getZSpan() == hole.getZSpan();
            real.assertTrue(inside && wide && box.minY() >= hole.minY() && box.maxY() <= hole.maxY(), "the machine at " + machine.getBlockPos().toShortString()
                    + " works at " + box + " and not in the hole at " + hole);
        }
    }

    private void assertNothingRan() {
        for (BlockPos at : BlockPos.betweenClosed(miner.holeFrom(), miner.holeTo())) {
            BlockPos there = miner.helper().absolutePos(at);
            if (level.getBlockState(there) != before(there)) {
                throw new GameTestAssertException("before anybody pulled the lever " + before(there) + " at " + at.toShortString() + " was dug or drained");
            }
        }
        real.assertValueEqual(miner.depot().depot().held(), 0L, "what lies in the Depot before anybody pulled the lever");
        real.assertValueEqual(miner.tank().tank().held(), 0L, "what is in the tank before anybody pulled the lever");
    }

    private long was(Predicate<BlockState> what) {
        long found = 0;
        for (BlockPos at : BlockPos.betweenClosed(miner.holeFrom(), miner.holeTo())) {
            if (what.test(before(miner.helper().absolutePos(at)))) {
                found++;
            }
        }
        return found;
    }

    /** What was dug lies in the Depot, more of an ore than there were ores, and what was drained is in the tank. */
    private void assertAllOfItLiesThere() {
        for (Block whole : List.of(Blocks.ANDESITE, Blocks.TUFF)) {
            real.assertValueEqual(inTheDepot(whole.asItem()), was(state -> state.is(whole)), whole + " in the Depot, of what was in the chunk");
        }
        long ores = was(state -> state.is(Blocks.DIAMOND_ORE));
        long diamonds = inTheDepot(Items.DIAMOND);
        real.assertTrue(ores > 100 && diamonds > FORTUNE * ores, diamonds + " diamonds lie in the Depot from " + ores
                + " ores low in every floor: they were not dug with Fortune");
        for (Fluid fluid : List.of(Fluids.WATER, Fluids.LAVA)) {
            long sources = was(state -> state.getFluidState().isSourceOfType(fluid));
            long buckets = miner.tank().tank().tank().amountOf(new FluidStack(fluid, 1)) / 1000;
            real.assertTrue(sources > 10 && buckets >= sources, buckets + " buckets of " + fluid + " are in the tank from " + sources + " in the chunk");
        }
    }

    /** Outside of the chunk's own columns every block is the one that was there, a lake beside it as full as it was, and nothing lies about. */
    private void assertNothingElseChanged() {
        BoundingBox hole = BoundingBox.fromCorners(miner.helper().absolutePos(miner.holeFrom()), miner.helper().absolutePos(miner.holeTo()));
        List<String> changed = new ArrayList<>();
        int looked = 0;
        for (BlockPos at : BlockPos.betweenClosed(from().below(), to())) {
            if (hole.isInside(at)) {
                continue;
            }
            looked++;
            BlockState was = before(at);
            BlockState is = level.getBlockState(at);
            if (is.getBlock() != was.getBlock() || is.getFluidState().isSource() != was.getFluidState().isSource()) {
                changed.add(was + " at " + at.subtract(origin).toShortString() + " is " + is);
            }
        }
        real.assertTrue(looked > 0 && changed.isEmpty(), changed.size() + " blocks outside of the chunk are not what they were: "
                + changed.subList(0, Math.min(3, changed.size())));
        List<ItemEntity> lost = level.getEntitiesOfClass(ItemEntity.class, AABB.encapsulatingFullBlocks(from(), to()));
        real.assertTrue(lost.isEmpty(), lost.size() + " items lie about, the first is " + (lost.isEmpty() ? "" : lost.getFirst().getItem()));
    }

    /**
     * Whoever walks and jumps about the station gets onto the glass over the hole and never into the hole: every
     * place that is reached from in front of the lever, column by column.
     */
    private void assertNobodyFallsIn() {
        record Spot(int x, int z, double feet) {
        }
        BlockPos from = miner.lever().offset(-1, -1, 1);
        Deque<Spot> open = new ArrayDeque<>(List.of(new Spot(from.getX(), from.getZ(), from.getY())));
        Set<Spot> reached = new HashSet<>(open);
        boolean over = false;
        while (!open.isEmpty()) {
            Spot spot = open.poll();
            boolean hole = spot.x >= miner.holeFrom().getX() && spot.x <= miner.holeTo().getX() && spot.z >= miner.holeFrom().getZ() && spot.z <= miner.holeTo().getZ();
            // The chunk still stands there; once it is dug this is the way down.
            real.assertTrue(!hole || spot.feet > 2, "one walks into the hole at " + spot);
            over |= hole;
            for (int[] step : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                int x = spot.x + step[0];
                int z = spot.z + step[1];
                double feet = feet(x, z, spot.feet);
                Spot next = new Spot(x, z, feet);
                if (x >= 0 && z >= 0 && x < miner.claim().getX() && z < miner.claim().getZ() && !Double.isNaN(feet) && reached.add(next)) {
                    open.add(next);
                }
            }
        }
        real.assertTrue(over, "nobody gets onto the glass over the hole; " + reached.size() + " places are reached");
    }

    /** Where one stands who steps into a column from a height, or NaN when something is in the way. */
    private double feet(int x, int z, double from) {
        for (int y = Mth.floor(from + JUMP); y >= 0; y--) {
            VoxelShape shape = shape(new BlockPos(x, y, z));
            if (shape.isEmpty()) {
                continue;
            }
            double top = y + shape.max(net.minecraft.core.Direction.Axis.Y);
            boolean room = top <= from + JUMP;
            for (int above = Mth.ceil(top); above < Math.max(top, from) + 1.8; above++) {
                room &= shape(new BlockPos(x, above, z)).isEmpty();
            }
            return room ? top : Double.NaN;
        }
        return Double.NaN;
    }

    private VoxelShape shape(BlockPos at) {
        return at(at).getCollisionShape(level, miner.helper().absolutePos(at));
    }

    /** What it did and what that cost, for the showroom's page. */
    private void row() {
        long blocks = was(state -> !state.isAir() && state.getFluidState().isEmpty());
        LOGGER.info(String.format(Locale.ROOT, "[showroom] miner: %d layers, %,d blocks by %d Block Shifters and %d Pumps in %,d ticks with the lever on (%.1f minutes),"
                        + " %.2f blocks a tick; floors began at %s; %,d FE of %,d, %,.0f a block; %,d items of %d kinds; a tick %.2f ms, the worst %.1f, before the lever %.2f",
                miner.layers(), blocks, miner.shifters().size(), miner.pumps().size(), ticks, ticks / 1200.0, blocks / (double) ticks,
                Arrays.toString(began) + ", dug every " + STRETCH + " ticks " + paces, power - power(), power, (power - power()) / (double) blocks, miner.depot().depot().held(),
                miner.depot().depot().stock().holdings().size(), nanos / 1e6 / ticks, worst / 1e6, idleNanos / 1e6 / WATCHED));
    }
}
