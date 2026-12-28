package dev.symo.actualgenerators.machine.multiblock;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;

/**
 * How one face of a formed shell block is put together: its rim along every edge the wall ends at,
 * two pixels wide, the wall's plate along every edge it goes on over, and its own middle between
 * them. The client's {@code ConnectedCasingModel} bakes these pieces; they stand here and not in the
 * client so that a gametest can lay out a whole standing multiblock and read every pixel's origin.
 *
 * <p>A wall goes on over an edge where a formed block stands past it, and where one stands in front
 * of that place: the wall turns an inside corner there and runs on along the other face (the rounded
 * vessel of a Growth Chamber is made of them). Where a wall goes on over both edges of a corner and
 * not over the corner itself, as on a lid with its corners cut off, the two rims of the blocks beside
 * it meet in that corner, and it is drawn from the rim too.
 */
public final class ShellFace {
    /** How many pixels of a face its rim is wide. */
    public static final int RIM = 2;
    public static final int SIZE = 16;

    /**
     * How much further along a rim is read where it runs on past the block's border and has no corner
     * there. Along the top and the foot half a block, after which bolts and bricks come again; up a
     * side only its own width, because a band across the foot of a block belongs at the foot.
     */
    private static final int ALONG_U = SIZE / 2;
    private static final int ALONG_V = RIM;

    private static final int CORNERS_FROM = 4;
    private static final int BITS_A_FACE = 8;
    private static final int FACE_MASK = (1 << BITS_A_FACE) - 1;
    private static final int[] BANDS = {0, RIM, SIZE - RIM, SIZE};

    /** Per face, what lies past the texture's u-min, u-max, v-min and v-max edges. */
    private static final Direction[][] EDGES = new Direction[Direction.values().length][];
    /** Every way a face can be laid, by {@link #index}. */
    private static final List<List<Piece>> LAID = new ArrayList<>();
    private static final int[] INDEX = new int[1 << BITS_A_FACE];

    /**
     * A part of a face, in pixels of the face, cut out of the block's own picture with its rim, out
     * of the block's middle, or, being neither, out of the plate its wall runs on with.
     *
     * @param alongU how much further along the picture it is cut out: a rim that runs on past the
     *               block's border has no corner there, and is a piece of the rim beside it once more
     */
    public record Piece(int u0, int v0, int u1, int v1, boolean rim, boolean middle, int alongU, int alongV) {
    }

    static {
        EDGES[Direction.DOWN.ordinal()] = new Direction[]{Direction.WEST, Direction.EAST, Direction.SOUTH, Direction.NORTH};
        EDGES[Direction.UP.ordinal()] = new Direction[]{Direction.WEST, Direction.EAST, Direction.NORTH, Direction.SOUTH};
        EDGES[Direction.NORTH.ordinal()] = new Direction[]{Direction.EAST, Direction.WEST, Direction.UP, Direction.DOWN};
        EDGES[Direction.SOUTH.ordinal()] = new Direction[]{Direction.WEST, Direction.EAST, Direction.UP, Direction.DOWN};
        EDGES[Direction.WEST.ordinal()] = new Direction[]{Direction.NORTH, Direction.SOUTH, Direction.UP, Direction.DOWN};
        EDGES[Direction.EAST.ordinal()] = new Direction[]{Direction.SOUTH, Direction.NORTH, Direction.UP, Direction.DOWN};
        for (int way = 0; way < INDEX.length; way++) {
            INDEX[way] = -1;
            boolean possible = true;
            for (int corner = 0; corner < 4; corner++) {
                boolean bothGoOn = (way >> corner % 2 & 1) == 1 && (way >> 2 + corner / 2 & 1) == 1;
                possible &= bothGoOn || (way >> CORNERS_FROM + corner & 1) == 0;
            }
            if (possible) {
                INDEX[way] = LAID.size();
                LAID.add(laid(way));
            }
        }
    }

    private ShellFace() {
    }

    /** The direction past one edge of a face's texture: 0 u-min, 1 u-max, 2 v-min, 3 v-max. */
    public static Direction edge(Direction face, int edge) {
        return EDGES[face.ordinal()][edge];
    }

    /** How many ways there are for the edges and corners of a face to be. */
    public static int ways() {
        return LAID.size();
    }

    /** The pieces of a face laid in one of the {@link #ways()}. */
    public static List<Piece> pieces(int way) {
        return LAID.get(way);
    }

    /** One face's way out of all six of {@link #ways(BlockGetter, BlockPos, BlockState, boolean, boolean)}. */
    public static int way(long ways, Direction face) {
        return Math.max(0, INDEX[(int) (ways >> face.ordinal() * BITS_A_FACE) & FACE_MASK]);
    }

    /**
     * How the six faces of a block lie in the walls round it, packed for the model's data. Read once
     * when the block's chunk section is built: the six blocks round it, and for a face that is seen up
     * to four more where the wall is flat and at most eight more round its ends. Never past the 26
     * round the block.
     *
     * @param ownSurface whether it joins its own kind alone: the glasses, the Flux Rack, the Crate
     * @param folds      whether its wall runs on round an inside corner: not a block with holes, whose
     *                   rim is a leg or a beam and belongs there
     */
    public static long ways(BlockGetter level, BlockPos pos, BlockState state, boolean ownSurface, boolean folds) {
        Around around = new Around(level, pos, state, ownSurface, folds);
        long ways = 0;
        for (Direction face : Direction.values()) {
            BlockPos before = pos.relative(face);
            if (!level.getBlockState(before).isSolidRender(level, before)) {
                ways |= (long) around.way(face) << face.ordinal() * BITS_A_FACE;
            }
        }
        return ways;
    }

    /** Whether a wall goes on from a block into the one beside it. */
    private static boolean joins(BlockState state, BlockState beside, boolean ownSurface) {
        if (!beside.hasProperty(MultiblockCasingBlock.FORMED) || !beside.getValue(MultiblockCasingBlock.FORMED)) {
            return false;
        }
        return !ownSurface || state.getValue(MultiblockCasingBlock.FORMED)
                && state.getBlock() instanceof MultiblockCasingBlock own && own.surface() != null
                && beside.getBlock() instanceof MultiblockCasingBlock casing && own.surface().equals(casing.surface());
    }

    /** The blocks round one, each asked for at most once. */
    private static final class Around {
        private final BlockGetter level;
        private final BlockPos pos;
        private final BlockState state;
        private final boolean ownSurface;
        private final boolean folds;
        private int asked;
        private int joined;

        Around(BlockGetter level, BlockPos pos, BlockState state, boolean ownSurface, boolean folds) {
            this.level = level;
            this.pos = pos;
            this.state = state;
            this.ownSurface = ownSurface;
            this.folds = folds;
        }

        int way(Direction face) {
            Direction[] edges = EDGES[face.ordinal()];
            int way = 0;
            for (int edge = 0; edge < edges.length; edge++) {
                Direction past = edges[edge];
                way |= goesOn(face, past.getStepX(), past.getStepY(), past.getStepZ()) ? 1 << edge : 0;
            }
            for (int corner = 0; corner < 4; corner++) {
                Direction u = edges[corner % 2];
                Direction v = edges[2 + corner / 2];
                if ((way >> corner % 2 & 1) == 1 && (way >> 2 + corner / 2 & 1) == 1
                        && !goesOn(face, u.getStepX() + v.getStepX(), u.getStepY() + v.getStepY(), u.getStepZ() + v.getStepZ())) {
                    way |= 1 << CORNERS_FROM + corner;
                }
            }
            return way;
        }

        /** Whether the wall a face lies in goes on at a place beside it, there or in front of it. */
        private boolean goesOn(Direction face, int x, int y, int z) {
            return joinedAt(x, y, z) || folds && joinedAt(x + face.getStepX(), y + face.getStepY(), z + face.getStepZ());
        }

        private boolean joinedAt(int x, int y, int z) {
            int bit = 1 << (x + 1) * 9 + (y + 1) * 3 + z + 1;
            if ((asked & bit) == 0) {
                asked |= bit;
                if (joins(state, level.getBlockState(pos.offset(x, y, z)), ownSurface)) {
                    joined |= bit;
                }
            }
            return (joined & bit) != 0;
        }
    }

    private static List<Piece> laid(int way) {
        List<Piece> pieces = new ArrayList<>();
        for (int bu = 0; bu < 3; bu++) {
            for (int bv = 0; bv < 3; bv++) {
                boolean middleU = bu == 1;
                boolean middleV = bv == 1;
                boolean endsU = !middleU && (way >> bu / 2 & 1) == 0;
                boolean endsV = !middleV && (way >> 2 + bv / 2 & 1) == 0;
                boolean corner = !middleU && !middleV;
                if (corner && (way >> CORNERS_FROM + bu / 2 + bv & 1) == 1) {
                    insideCorner(pieces, bu / 2, bv / 2);
                    continue;
                }
                // The rim of the u edge runs on along v, that of the v edge along u.
                int alongU = corner && endsV && !endsU ? bu == 0 ? ALONG_U : -ALONG_U : 0;
                int alongV = corner && endsU && !endsV ? bv == 0 ? ALONG_V : -ALONG_V : 0;
                pieces.add(new Piece(BANDS[bu], BANDS[bv], BANDS[bu + 1], BANDS[bv + 1], endsU || endsV, middleU && middleV, alongU, alongV));
            }
        }
        return List.copyOf(pieces);
    }

    /**
     * The corner a wall goes on past on both sides and not beyond: the rim that comes down one edge
     * of the blocks beside it turns there and goes out along the other. Its inner line is the inner
     * line of both, its last pixel the outermost of the picture.
     */
    private static void insideCorner(List<Piece> pieces, int cu, int cv) {
        int outerU = cu * (SIZE - 1);
        int outerV = cv * (SIZE - 1);
        int innerU = cu == 0 ? 1 : SIZE - 2;
        int innerV = cv == 0 ? 1 : SIZE - 2;
        int fromV = cv * (SIZE - RIM);
        pieces.add(new Piece(innerU, fromV, innerU + 1, fromV + RIM, true, false, 0, cv == 0 ? ALONG_V : -ALONG_V));
        pieces.add(new Piece(outerU, innerV, outerU + 1, innerV + 1, true, false, cu == 0 ? ALONG_U : -ALONG_U, 0));
        pieces.add(new Piece(outerU, outerV, outerU + 1, outerV + 1, true, false, 0, 0));
    }
}
