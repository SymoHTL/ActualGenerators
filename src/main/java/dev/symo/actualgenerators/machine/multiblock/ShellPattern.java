package dev.symo.actualgenerators.machine.multiblock;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.Mth;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Predicate;

/**
 * Which tile a formed shell block wears in the middle of its faces, and whether a heating coil
 * glows: both a hash of the block's position, so a wall is never a grid of one motif and nothing
 * is saved, synced or ticked for it. And which wall a hatch is rimmed as, from the blocks round it. The client's {@code ConnectedCasingModel} asks this class
 * when a chunk is built; it lives outside the client so the gametests can pin it.
 *
 * <p>The candidate sheet's script ({@code art/mockups/generate_shell_variants.py}, {@code pick()}
 * and {@code hot()}) is a copy of these lines, and both are pinned to the same table of
 * positions, the script by its {@code check()} and this class by {@code ShellPatternTests}, so
 * the sheet Symo picked from is what the game draws.
 */
public final class ShellPattern {
    /** Of a hundred cells of a coil course, how many glow. */
    public static final int GLOW_SHARE = 30;
    /** How many blocks of a course a cell is, picked per course, so the runs are of two to four. */
    private static final int[] CELL_LENGTHS = {2, 3, 4};
    /** Salts a course's hash, so its cell length is not the roll of a block of it. */
    private static final int COURSE_SALT = 0x6A09E667;

    /** A formed block that is none of the walls asked for; what {@code List.indexOf} says of it. */
    private static final int NO_WALL = -1;
    /** Nothing formed. */
    private static final int NOTHING = -2;

    /** Where a hatch looks for its wall: in its own course, then all round. */
    private static final List<Predicate<Direction>> COURSE_FIRST = List.of(Direction.Plane.HORIZONTAL, direction -> true);

    private ShellPattern() {
    }

    /** A position's roll, 0 to 99: the old {@code ConnectedCasingModel.middleFor} hash, kept so no wall changes its look. */
    public static int roll(int x, int y, int z) {
        long packed = BlockPos.asLong(x, y, z);
        return Math.floorMod(Mth.murmurHash3Mixer((int) (packed ^ (packed >>> 32))), 100);
    }

    /**
     * The middle tile a block at {@code pos} wears: 0 the plain tile, 1 and up a detail tile, each
     * picked for about as many blocks in a hundred as {@code shares} gives it (the plain tile's
     * share first). No shares, or one, is the plain tile everywhere.
     */
    public static int middleFor(BlockPos pos, int[] shares) {
        if (shares.length <= 1) {
            return 0;
        }
        int left = roll(pos.getX(), pos.getY(), pos.getZ());
        for (int tile = 0; tile < shares.length; tile++) {
            left -= shares[tile];
            if (left < 0) {
                return tile;
            }
        }
        return 0;
    }

    /**
     * The middle tile of a block whose details belong to the lowest of its courses only: the
     * plain tile wherever the same block stands two below, since its courses come every second
     * one (the Distillation Tray; Symo, 2026-12-09: "everything but only on the bottom most layer
     * otherwise the plain one only"); on the lowest course, {@link #middleFor(BlockPos, int[])}.
     */
    public static int middleFor(BlockGetter level, BlockPos pos, BlockState state, int[] shares, boolean lowestCourseOnly) {
        if (lowestCourseOnly && level.getBlockState(pos.below(2)).is(state.getBlock())) {
            return 0;
        }
        return middleFor(pos, shares);
    }

    /**
     * Whether a heating coil at {@code pos} glows. A course (its y) is cut into cells of two,
     * three or four blocks along x and z, the length and where the cuts fall picked by the
     * course; a cell glows on its roll, so glowing coils come in runs along a wall, never one
     * by one in the middle of it.
     */
    public static boolean glows(BlockPos pos) {
        int course = Mth.murmurHash3Mixer(pos.getY() ^ COURSE_SALT);
        int length = CELL_LENGTHS[Math.floorMod(course, CELL_LENGTHS.length)];
        int offset = (course >>> 8) % length;
        return roll(Math.floorDiv(pos.getX() + offset, length), pos.getY(), Math.floorDiv(pos.getZ() + offset, length)) < GLOW_SHARE;
    }

    /**
     * The wall a formed hatch at {@code pos} is let into, by its place in {@code walls}, the
     * surfaces its model has a plate and a rim for: the hatch is rimmed as a block of that wall is,
     * on every side, whatever stands past it. Until 2026-12-23 each side took the plate of what
     * stood there, and Machine Casing for the structure's edge, a controller, a Detector or a second
     * hatch, so a hatch in the collider's brown box had a grey edge.
     *
     * <p>A wall is laid in courses, so the blocks beside the hatch say it, or those beside them
     * where a controller or another hatch stands next to it; the blocks above and below only when
     * the course says nothing. Never more than two blocks from its own. The first of {@code walls}
     * when there is none at all.
     */
    public static int wallOf(BlockGetter level, BlockPos pos, List<String> walls) {
        int[] votes = new int[walls.size()];
        for (Predicate<Direction> course : COURSE_FIRST) {
            List<BlockPos> further = new ArrayList<>();
            for (Direction direction : Direction.values()) {
                if (course.test(direction)) {
                    BlockPos next = pos.relative(direction);
                    int wall = standing(level.getBlockState(next), walls);
                    if (wall >= 0) {
                        votes[wall]++;
                    } else if (wall == NO_WALL) {
                        further.add(next);
                    }
                }
            }
            if (most(votes) < 0) {
                for (BlockPos next : further) {
                    for (Direction direction : Direction.values()) {
                        int wall = course.test(direction) ? standing(level.getBlockState(next.relative(direction)), walls) : NOTHING;
                        if (wall >= 0) {
                            votes[wall]++;
                        }
                    }
                }
            }
            if (most(votes) >= 0) {
                break;
            }
        }
        return Math.max(most(votes), 0);
    }

    private static int standing(BlockState state, List<String> walls) {
        if (!state.hasProperty(MultiblockCasingBlock.FORMED) || !state.getValue(MultiblockCasingBlock.FORMED)) {
            return NOTHING;
        }
        String surface = state.getBlock() instanceof MultiblockCasingBlock casing ? casing.surface() : null;
        return surface == null ? NO_WALL : walls.indexOf(surface);
    }

    /** The wall most of the blocks are, or -1 when none is one. */
    private static int most(int[] votes) {
        int most = -1;
        for (int wall = 0; wall < votes.length; wall++) {
            if (votes[wall] > (most < 0 ? 0 : votes[most])) {
                most = wall;
            }
        }
        return most;
    }

    /**
     * A connected model's shares: none when it names no {@code variants}, otherwise its
     * {@code shares}, one for the plain tile and one a detail tile, each above nought, adding up
     * to a hundred. Anything else is refused, so a model the sheet did not mean is never drawn.
     */
    public static int[] shares(JsonObject model) {
        int variants = GsonHelper.getAsInt(model, "variants", 0);
        if (variants <= 0) {
            if (model.has("shares")) {
                throw new JsonParseException("shares without variants");
            }
            return new int[0];
        }
        JsonArray list = GsonHelper.getAsJsonArray(model, "shares");
        int[] shares = new int[list.size()];
        for (int i = 0; i < shares.length; i++) {
            shares[i] = list.get(i).getAsInt();
        }
        String wrong = wrongShares(shares, variants);
        if (wrong != null) {
            throw new JsonParseException(wrong);
        }
        return shares;
    }

    /** What is wrong with {@code shares} for a block with that many detail tiles, or null. */
    public static String wrongShares(int[] shares, int variants) {
        if (shares.length != variants + 1) {
            return "shares " + Arrays.toString(shares) + " are not one for the plain tile and one for each of " + variants + " detail tiles";
        }
        if (Arrays.stream(shares).anyMatch(share -> share <= 0)) {
            return "shares " + Arrays.toString(shares) + " give a tile nothing";
        }
        if (Arrays.stream(shares).sum() != 100) {
            return "shares " + Arrays.toString(shares) + " do not add up to a hundred";
        }
        return null;
    }
}
