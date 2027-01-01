package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.gametest.FieldRigs.Site;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * The ground plan of a field whose thousand blocks one mover serves: ten corridors a block wide, each with a row of fifty
 * blocks on either side that have their backs to it, and two blocks to walk in behind every row. What serves them goes
 * into the corridor, as somebody lays a pipe behind a wall of chests: one block of pipe for two of them. A trunk through
 * the middle joins the corridors, five from either side, and between its two ends there is room for what they lead to.
 *
 * <pre>
 *   ##...##.|.##...##     #  one of the thousand
 *   --------+--------     -  the corridor, | the trunk
 *   ##...##.|.##...##
 *           |             two blocks to walk in, which only the trunk crosses
 * </pre>
 */
final class Corridors {
    static final int COUNT = 1_000;
    /** The corridors, half of them on either side of the middle. */
    static final int LINES = 10;
    private static final int APART = 4;
    /** The first and the last of the blocks of a row, counted from the trunk: none of them touches it. */
    private static final int NEAR = 2;
    private static final int FAR = NEAR + COUNT / LINES / 4 - 1;
    /** Every chunk with something in it and rings round it do all a chunk does, as round a player. */
    private static final int HELD = 6;
    private static final int CHUNK = 39;

    /**
     * One of the thousand.
     *
     * @param back the way to the corridor
     */
    record Place(int index, int line, BlockPos at, Direction back) {
        /** The block of the corridor it has its back to. */
        BlockPos mover() {
            return at.relative(back);
        }
    }

    final Site site;
    final ServerLevel level;
    final BlockPos middle;
    final List<Place> places = new ArrayList<>();
    /** Every chunk with something in it, in no order a place in the field would follow from. */
    final List<ChunkPos> chunks;
    private final HeldChunks held;
    private final int first;

    /** @param first blocks from the middle to the first corridor on either side */
    Corridors(GameTestHelper helper, int first) {
        this.first = first;
        level = helper.getLevel();
        held = new HeldChunks(helper, CHUNK, CHUNK);
        held.hold(HELD);
        site = Site.of(helper);
        BlockPos centre = new ChunkPos(CHUNK, CHUNK).getMiddleBlockPosition(0);
        middle = centre.atY(level.getHeight(Heightmap.Types.MOTION_BLOCKING, centre.getX(), centre.getZ()));
        for (int line = 0; line < LINES; line++) {
            for (int along = -FAR; along <= FAR; along++) {
                if (Math.abs(along) >= NEAR) {
                    places.add(new Place(places.size(), line, cross(line).offset(along, 0, -1), Direction.SOUTH));
                    places.add(new Place(places.size(), line, cross(line).offset(along, 0, 1), Direction.NORTH));
                }
            }
        }
        chunks = new ArrayList<>(places.stream().map(place -> new ChunkPos(place.at())).distinct().toList());
        ChunkPos inTheMiddle = new ChunkPos(middle);
        if (!chunks.contains(inTheMiddle)) {
            chunks.add(inTheMiddle);
        }
        Collections.shuffle(chunks, new Random(COUNT));
    }

    /** Where that corridor meets the trunk. */
    BlockPos cross(int line) {
        int half = LINES / 2;
        return middle.south(line < half ? -first - APART * (half - 1 - line) : first + APART * (line - half));
    }

    /** The blocks of that corridor from the trunk outwards. */
    List<BlockPos> corridor(int line) {
        List<BlockPos> blocks = new ArrayList<>(List.of(cross(line)));
        for (int along = 1; along <= FAR; along++) {
            blocks.add(cross(line).east(along));
            blocks.add(cross(line).west(along));
        }
        return blocks;
    }

    /** The trunk to one side of the middle, from {@code end} blocks off it to the last corridor. */
    List<BlockPos> trunk(Direction side, int end) {
        List<BlockPos> blocks = new ArrayList<>();
        for (int away = end; away <= first + APART * (LINES / 2 - 1); away++) {
            blocks.add(middle.relative(side, away));
        }
        return blocks;
    }

    /** The corridors on one side of the middle. */
    static List<Integer> lines(Direction side) {
        return side == Direction.NORTH ? List.of(0, 1, 2, 3, 4) : List.of(5, 6, 7, 8, 9);
    }

    /** Trunk and corridors on one side of the middle, each block once and each beside one that comes before it. */
    List<BlockPos> tree(Direction side, int end) {
        List<BlockPos> blocks = trunk(side, end);
        for (int line : lines(side)) {
            corridor(line).stream().filter(block -> !blocks.contains(block)).forEach(blocks::add);
        }
        return blocks;
    }

    /** A chest that is no half of another one, whatever stands beside it. */
    static ChestBlockEntity chest(ServerLevel level, BlockPos at, Direction front) {
        level.setBlock(at, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, front), Block.UPDATE_ALL);
        if (level.getBlockState(at).getValue(ChestBlock.TYPE) != ChestType.SINGLE || !(level.getBlockEntity(at) instanceof ChestBlockEntity chest)) {
            throw new GameTestAssertException("the rig: no single chest at " + at);
        }
        return chest;
    }

    static long held(NonNullList<ItemStack> chest) {
        long held = 0;
        for (ItemStack stack : chest) {
            held += stack.getCount();
        }
        return held;
    }

    void letGo() {
        PipeBenchmark.Watch.sweep(level);
        held.letGo();
    }
}
