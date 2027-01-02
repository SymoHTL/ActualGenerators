package dev.symo.actualgenerators.generator;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.jetbrains.annotations.Nullable;

/**
 * Where every block of a Tesla Array goes, for a given stop of its one size slider.
 *
 * <p>A hexagonal floor of Polymer Decking with the controller in its edge; in the middle a coil
 * that grows with the slider, standing on a plinth two blocks wider than itself; from the second
 * stop, six satellites round it at the hexagon's corners. Every tower is a ROD rather than a post
 * — the corners of its square are cut off, so three across is a plus and eleven across is very
 * nearly a circle — and a rod is a winding round a core: Tesla Coil on the outside, copper up the
 * middle, and the top ring is Capacitance Cages, which is the toroid.
 *
 * <p>Coordinates here are LOCAL and flat: {@code (x, z)} measured from the middle of the floor,
 * with the hexagon's corners east and west. {@link #rotate} turns them into world offsets for a
 * controller facing any way, so a player may build it in any direction.
 *
 * <p>The layouts are worked out once per size and kept ({@link #layout}), because there are five
 * of them and the biggest is eight thousand blocks: nothing here should be recomputed in a walk.
 */
public final class TeslaShape {
    public static final int MIN_SIZE = 1;
    public static final int MAX_SIZE = 5;

    private static final Layout[] CACHE = new Layout[MAX_SIZE + 1];

    private TeslaShape() {
    }

    /** What a position in the structure holds. */
    public enum Part {
        /** Nothing: not part of the structure. */
        NONE,
        /** The floor: Polymer Decking, or a hatch, or the controller. */
        DECK,
        /** The outside of a rod: Tesla Coil. */
        COIL,
        /** The inside of a rod: any copper block. */
        CORE,
        /** The ring at the top of a rod: Capacitance Cage. */
        CAGE
    }

    /** One column of a tower: how many blocks of it there are, and whether it is winding or core. */
    private record Column(int coils, boolean cage, boolean shell) {
    }

    /** One tower: where its middle stands and how much coil is in it, for the sky check. */
    public record Rod(int x, int z, int top, int coils) {
    }

    /** Everything about one stop of the slider, worked out once. */
    public static final class Layout {
        private final int size;
        private final int radius;
        private final Set<Long> floor;
        /**
         * The same floor and the towers on it, by their place in the square round the hexagon. A look at a box asks for every position
         * of it, fifty-seven thousand at the last stop, and a map asked that often was twenty milliseconds of one tick.
         */
        private final boolean[] decked;
        private final @Nullable Column[] towers;
        private final List<Rod> rods;
        private final int coils;

        private Layout(int size, int radius, Set<Long> floor, Map<Long, Column> towers, List<Rod> rods) {
            this.size = size;
            this.radius = radius;
            this.floor = floor;
            this.decked = new boolean[across() * across()];
            this.towers = new Column[across() * across()];
            for (int x = -radius; x <= radius; x++) {
                for (int z = -radius; z <= radius; z++) {
                    decked[place(x, z)] = floor.contains(key(x, z));
                    this.towers[place(x, z)] = towers.get(key(x, z));
                }
            }
            this.rods = List.copyOf(rods);
            this.coils = towers.values().stream().mapToInt(column -> column.shell() ? column.coils() : 0).sum();
        }

        public int size() {
            return size;
        }

        /**
         * Blocks from the middle to the point of the hexagon, and to the side of the square an array is kept and found by. No block of
         * the deck stands on the point itself: it would stick out alone ({@link TeslaShape#inHexagon}).
         */
        public int radius() {
            return radius;
        }

        /** How far the floor reaches straight back from the controller, which stands on a flat wall. */
        public int apothem() {
            return apothemOf(radius);
        }

        /** The side of that square. Arrays that stand in a world are saved with it and told apart by it, so it never changes. */
        public int across() {
            return 2 * radius + 1;
        }

        /** How wide the deck is, from tip to tip: what a player is told. */
        public int wide() {
            return across() - 2;
        }

        /** Floor, coils and the cage ring: the whole thing from the decking up. */
        public int height() {
            return centreCoils(size) + 2;
        }

        /** Every tower, for the sky check and the rating. */
        public List<Rod> rods() {
            return rods;
        }

        /** Coil blocks in the whole structure: what the array is paid for. */
        public int coils() {
            return coils;
        }

        public boolean isFloor(int x, int z) {
            int place = place(x, z);
            return place >= 0 && decked[place];
        }

        /** Where a column stands in those lists, or less than 0 outside the square. */
        private int place(int x, int z) {
            return Math.max(Math.abs(x), Math.abs(z)) > radius ? -1 : (x + radius) * across() + z + radius;
        }

        public Iterable<Long> floorCells() {
            return floor;
        }

        /** What stands at a local position, {@code y} counted from the floor. */
        public Part partAt(int x, int y, int z) {
            if (y == 0) {
                return isFloor(x, z) ? Part.DECK : Part.NONE;
            }
            int place = place(x, z);
            Column column = place < 0 ? null : towers[place];
            if (column == null || y > column.coils() + (column.cage() ? 1 : 0)) {
                return Part.NONE;
            }
            if (y == column.coils() + 1) {
                return Part.CAGE;
            }
            return column.shell() ? Part.COIL : Part.CORE;
        }
    }

    // ------------------------------------------------------------------ the numbers

    /** The coil in the middle: three across at the smallest, eleven at the biggest. */
    public static int centreSide(int size) {
        return 2 * size + 1;
    }

    /** Size three is the array's old twenty-four coils and a cage, exactly. */
    public static int centreCoils(int size) {
        return 8 * size;
    }

    /** Never one across: a field of 1x1 posts is what this shape replaced. */
    public static int satelliteSide(int size) {
        return size <= 3 ? 3 : 5;
    }

    /** Two thirds of the middle, so the middle is plainly the machine and these frame it. */
    public static int satelliteCoils(int size) {
        return centreCoils(size) * 2 / 3;
    }

    /** The smallest build is the middle coil alone. */
    public static boolean hasSatellites(int size) {
        return size >= 2;
    }

    private static int ringRadius(int size) {
        return centreSide(size) / 2 + satelliteSide(size) / 2 + 3 + size;
    }

    private static int floorRadius(int size) {
        if (!hasSatellites(size)) {
            return centreSide(size) / 2 + 3;
        }
        return ringRadius(size) + satelliteSide(size) / 2 + 1;
    }

    private static int apothemOf(int radius) {
        return (int) Math.floor(radius * Math.sqrt(3) / 2);
    }

    /** The size whose square is this many blocks across, or 0 for none: every size has its own. */
    public static int sizeAcross(int across) {
        for (int size = MIN_SIZE; size <= MAX_SIZE; size++) {
            if (layout(size).across() == across) {
                return size;
            }
        }
        return 0;
    }

    // ------------------------------------------------------------------ the shape

    public static Layout layout(int size) {
        int clamped = Math.clamp(size, MIN_SIZE, MAX_SIZE);
        Layout cached = CACHE[clamped];
        if (cached != null) {
            return cached;
        }
        Layout built = compute(clamped);
        CACHE[clamped] = built;
        return built;
    }

    private static Layout compute(int size) {
        int radius = floorRadius(size);
        Set<Long> floor = new HashSet<>();
        for (int x = -radius; x <= radius; x++) {
            for (int z = -radius; z <= radius; z++) {
                if (inHexagon(x, z, radius)) {
                    floor.add(key(x, z));
                }
            }
        }
        Map<Long, Column> towers = new HashMap<>();
        List<Rod> rods = new ArrayList<>();
        // The plinth first and the coil over it second, so the two read as one tower on a wider
        // foot. Its winding is the middle rod's: a roof over the rod darkens the foot with it.
        int plinth = rod(towers, rods, 0, 0, centreSide(size) + 2, centreCoils(size) / 3, false, 0);
        rod(towers, rods, 0, 0, centreSide(size), centreCoils(size), true, plinth);
        if (hasSatellites(size)) {
            // The six corners of a hexagon, by halves and mirrors and never by an angle. Half of an
            // odd ring is cut toward the middle: rounded from a cosine it landed a block further out
            // on three corners than on the fourth, and at the fifth stop that stood three coil
            // columns past the edge of the deck (TeslaArrayTests,
            // everyRodStandsOnTheDeckAndTheShapeIsItsOwnMirrorImage).
            int ring = ringRadius(size);
            int half = ring / 2;
            int rise = (int) Math.round(ring * Math.sqrt(3) / 2);
            int[][] corners = {{ring, 0}, {half, rise}, {-half, rise}, {-ring, 0}, {-half, -rise}, {half, -rise}};
            for (int[] corner : corners) {
                rod(towers, rods, corner[0], corner[1], satelliteSide(size), satelliteCoils(size), true, 0);
            }
        }
        return new Layout(size, radius, Set.copyOf(floor), towers, rods);
    }

    /**
     * One rod: coil round the outside, copper up the middle, cages round the top.
     *
     * <p>Returns the coil blocks it laid, which is what the rod is paid for. A capped rod joins
     * the sky check with those plus {@code carried}, the winding of whatever it was laid over;
     * the sum over every rod is therefore the whole structure's coil, which is what the readout
     * and the efficiency both count on.
     */
    private static int rod(Map<Long, Column> towers, List<Rod> rods, int cx, int cz, int side,
                           int coils, boolean capped, int carried) {
        Set<Long> cells = rodCells(cx, cz, side);
        int shellCoils = 0;
        for (long cell : cells) {
            boolean shell = isShell(cells, cell);
            towers.put(cell, new Column(coils, capped && shell, shell));
            if (shell) {
                shellCoils += coils;
            }
        }
        if (capped) {
            rods.add(new Rod(cx, cz, coils + 1, shellCoils + carried));
        }
        return shellCoils;
    }

    /** A round rod on a square grid: the corners of its bounding square are cut off. */
    private static Set<Long> rodCells(int cx, int cz, int side) {
        int half = side / 2;
        double limit = (side / 2.0 - 0.2) * (side / 2.0 - 0.2);
        Set<Long> cells = new HashSet<>();
        for (int x = -half; x <= half; x++) {
            for (int z = -half; z <= half; z++) {
                if (x * x + z * z <= limit) {
                    cells.add(key(cx + x, cz + z));
                }
            }
        }
        return cells;
    }

    /** A rod is a winding round a core: a cell with a neighbour outside the rod is the winding. */
    private static boolean isShell(Set<Long> cells, long cell) {
        int x = (int) (cell >> 32);
        int z = (int) cell;
        return !cells.contains(key(x + 1, z)) || !cells.contains(key(x - 1, z))
                || !cells.contains(key(x, z + 1)) || !cells.contains(key(x, z - 1));
    }

    /**
     * A flat-top hexagon: corners east and west, flat walls north and south. Each corner ends in the three blocks beside its point; on
     * the point there would be one by itself. Gate: {@code TeslaArrayTests.noBlockOfTheDeckSticksOutAlone}.
     */
    private static boolean inHexagon(int x, int z, int radius) {
        double apothem = radius * Math.sqrt(3) / 2;
        if (Math.abs(x) >= radius || Math.abs(z) > apothem) {
            return false;
        }
        if (Math.abs(x) <= radius / 2.0) {
            return true;
        }
        return Math.abs(z) <= apothem * (radius - Math.abs(x)) / (radius / 2.0);
    }

    // ------------------------------------------------------------------ local to world

    public static long key(int x, int z) {
        return ((long) x << 32) ^ (z & 0xFFFFFFFFL);
    }

    public static int keyX(long key) {
        return (int) (key >> 32);
    }

    public static int keyZ(long key) {
        return (int) key;
    }

    /**
     * A local offset in world blocks, for a controller looking {@code facing}.
     *
     * <p>Local +x runs to the controller's right and local +z runs away behind it, so the flat
     * wall the controller stands in is the near one whichever way the array was built.
     */
    public static BlockPos rotate(int x, int z, Direction facing) {
        Direction right = facing.getClockWise();
        Direction back = facing.getOpposite();
        return BlockPos.ZERO.relative(right, x).relative(back, z);
    }

    /**
     * The same the other way: where a world offset from the middle lands on the local grid.
     *
     * <p>Right and back are unit axes at right angles, so the dot product with each of them IS
     * the inverse of {@link #rotate}. Written by hand it was wrong for three facings out of four.
     */
    public static int localX(int dx, int dz, Direction facing) {
        Direction right = facing.getClockWise();
        return dx * right.getStepX() + dz * right.getStepZ();
    }

    public static int localZ(int dx, int dz, Direction facing) {
        Direction back = facing.getOpposite();
        return dx * back.getStepX() + dz * back.getStepZ();
    }
}
