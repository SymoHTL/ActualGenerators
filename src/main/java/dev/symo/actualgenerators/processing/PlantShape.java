package dev.symo.actualgenerators.processing;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Where every block of a Growth Chamber, a Drilling Rig, a Particle Collider and a Resonance
 * Crusher goes, at each of their three stops: an upright vessel, a tapered derrick, arches over a
 * tube, and a tuning fork.
 * {@code NewMachineTests.everyShapeHasTheBlocksOfItsSheet} holds this to its counts.
 *
 * <p>Coordinates are local to the box: {@code x} from the left of somebody looking at the
 * controller, {@code y} up from the floor, {@code z} from the controller's wall to the back; the
 * controller is in the middle of the front of the floor, like every multiblock's.
 * {@link #partAt(BlockPos, Direction, BlockPos)} turns them into the world for a controller facing
 * any way. A spot that is not in {@link #partAt} belongs to nobody: anything may stand there.
 *
 * <p>Twelve shapes, the largest of some six hundred blocks, each worked out once and kept.
 */
public final class PlantShape {
    /** What a spot of a shape holds. */
    public enum Part {
        /** The machine's casing, a hatch, or the controller. */
        CASING,
        /** The chamber's windows. */
        GLASS,
        /** The derrick's legs and beams. */
        FRAME,
        /** The string of pipe down the middle of the derrick. */
        PIPE,
        /** The collider's arches. */
        MAGNET,
        /** The way the beam goes. */
        TUBE,
        /** The strip round the box the beams meet in. */
        DETECTOR,
        /** The course of coil at the foot of each prong of the fork. */
        COIL,
        /** Has to be empty. */
        INSIDE
    }

    /**
     * One size of the fork.
     *
     * @param across from one prong's outside to the other's
     * @param deep   from front to back
     * @param beam   how high the beam is that the prongs stand on
     * @param prong  how wide a prong is
     * @param prongs how high the prongs are over the beam
     */
    private record Fork(int across, int deep, int beam, int prong, int prongs, int operations) {
    }

    private static final Fork[] FORK_SIZES = {null,
            new Fork(3, 1, 1, 1, 3, 9), new Fork(5, 1, 1, 1, 6, 45), new Fork(7, 3, 2, 2, 9, 175)};

    /** Blocks from the middle of the ring to the middle of the tube, by stop. */
    private static final int[] RADIUS = {0, 6, 10, 14};
    /** The box the beams meet in is this many blocks every way: one of room, and its walls. */
    static final int MEETING = 3;

    private static final PlantShape[] CHAMBERS = new PlantShape[ChemicalPlantBlockEntity.MAX_STOP + 1];
    private static final PlantShape[] RIGS = new PlantShape[ChemicalPlantBlockEntity.MAX_STOP + 1];
    private static final PlantShape[] RINGS = new PlantShape[ChemicalPlantBlockEntity.MAX_STOP + 1];
    private static final PlantShape[] FORKS = new PlantShape[FORK_SIZES.length];

    private final int across;
    private final int tall;
    private final int deep;
    private final int operations;
    private final Map<Integer, Part> parts;

    private PlantShape(int across, int tall, int deep, int operations, Map<Integer, Part> parts) {
        this.across = across;
        this.tall = tall;
        this.deep = deep;
        this.operations = operations;
        this.parts = Map.copyOf(parts);
    }

    public int across() {
        return across;
    }

    public int tall() {
        return tall;
    }

    public int deep() {
        return deep;
    }

    /** Operations at a time, before upgrades. */
    public int operations() {
        return operations;
    }

    /** What stands at a spot, or null where the shape has nothing. */
    public Part partAt(int x, int y, int z) {
        return x < 0 || y < 0 || z < 0 || x >= across || y >= tall || z >= deep ? null : parts.get(key(x, y, z));
    }

    /** What stands at a place of the world, round a controller that looks this way, or null where the shape has nothing. */
    public Part partAt(BlockPos controller, Direction facing, BlockPos pos) {
        Direction back = facing.getOpposite();
        Direction right = facing.getClockWise();
        int dx = pos.getX() - controller.getX();
        int dz = pos.getZ() - controller.getZ();
        return partAt(dx * right.getStepX() + dz * right.getStepZ() + across / 2, pos.getY() - controller.getY(),
                dx * back.getStepX() + dz * back.getStepZ());
    }

    private static int key(int x, int y, int z) {
        return x << 16 | y << 8 | z;
    }

    // ------------------------------------------------------------------ the chamber

    /**
     * A vessel standing up, rounder the larger it is, a strip of glass up the middle of every
     * side. It holds as many operations as it has blocks of room.
     */
    public static PlantShape chamber(int stop) {
        if (CHAMBERS[stop] == null) {
            CHAMBERS[stop] = vessel(stop);
        }
        return CHAMBERS[stop];
    }

    private static PlantShape vessel(int stop) {
        int side = 2 * stop + 1;
        int tall = 2 * stop + 2;
        int cut = stop - 1;
        Map<Integer, Part> parts = new HashMap<>();
        int room = 0;
        for (int x = 0; x < side; x++) {
            for (int z = 0; z < side; z++) {
                int fromSide = Math.min(x, side - 1 - x);
                int fromFront = Math.min(z, side - 1 - z);
                if (fromSide + fromFront < cut) {
                    continue;
                }
                boolean wall = Math.min(fromSide, fromFront) == 0 || fromSide + fromFront == cut;
                for (int y = 0; y < tall; y++) {
                    boolean end = y == 0 || y == tall - 1;
                    if (!wall && !end) {
                        parts.put(key(x, y, z), Part.INSIDE);
                        room++;
                    } else {
                        parts.put(key(x, y, z), !end && (x == stop || z == stop) ? Part.GLASS : Part.CASING);
                    }
                }
            }
        }
        return new PlantShape(side, tall, side, room, parts);
    }

    // ------------------------------------------------------------------ the fork

    /**
     * A tuning fork on the ground: a beam of casing from side to side, and a prong on each end of it that begins with a
     * course of coil and is casing above. What is crushed hangs between the prongs, so that gap is empty.
     */
    public static PlantShape fork(int stop) {
        if (FORKS[stop] == null) {
            FORKS[stop] = tuningFork(FORK_SIZES[stop]);
        }
        return FORKS[stop];
    }

    private static PlantShape tuningFork(Fork size) {
        int tall = size.beam() + size.prongs();
        Map<Integer, Part> parts = new HashMap<>();
        for (int x = 0; x < size.across(); x++) {
            boolean prong = x < size.prong() || x >= size.across() - size.prong();
            for (int z = 0; z < size.deep(); z++) {
                for (int y = 0; y < tall; y++) {
                    parts.put(key(x, y, z), y < size.beam() ? Part.CASING : !prong ? Part.INSIDE : y == size.beam() ? Part.COIL : Part.CASING);
                }
            }
        }
        return new PlantShape(size.across(), tall, size.deep(), size.operations(), parts);
    }

    /** The lowest course of the gap between a fork's prongs: where the coils are. */
    public static int overTheBeam(int stop) {
        return FORK_SIZES[stop].beam();
    }

    /** Blocks between a fork's prongs. */
    public static int betweenTheProngs(int stop) {
        return FORK_SIZES[stop].across() - 2 * FORK_SIZES[stop].prong();
    }

    // ------------------------------------------------------------------ the rig

    /**
     * An oil derrick: a floor of casing, storeys of two courses of legs and one of beams all
     * round, each narrower than the one below, a crown of casing, and the pipe down the middle.
     */
    public static PlantShape rig(int stop) {
        if (RIGS[stop] == null) {
            RIGS[stop] = derrick(stop);
        }
        return RIGS[stop];
    }

    private static PlantShape derrick(int stop) {
        int base = 2 * stop + 3;
        int middle = base / 2;
        Map<Integer, Part> parts = new HashMap<>();
        for (int x = 0; x < base; x++) {
            for (int z = 0; z < base; z++) {
                parts.put(key(x, 0, z), Part.CASING);
            }
        }
        int y = 1;
        for (int width = base; width >= 3; width -= 2) {
            int half = width / 2;
            for (int course = 0; course < 3; course++, y++) {
                boolean beams = course == 2;
                for (int x = -half; x <= half; x++) {
                    for (int z = -half; z <= half; z++) {
                        boolean leg = Math.abs(x) == half && Math.abs(z) == half;
                        boolean beam = Math.max(Math.abs(x), Math.abs(z)) == half;
                        // The beams carry the legs of the storey above, a block further in.
                        boolean carries = width > 3 && Math.abs(x) == half - 1 && Math.abs(z) == half - 1;
                        if (leg || beams && (beam || carries)) {
                            parts.put(key(middle + x, y, middle + z), Part.FRAME);
                        }
                    }
                }
            }
        }
        for (int d = -1; d <= 1; d++) {
            // The crown stands on two beams across the top of the last storey.
            parts.put(key(middle + d, y - 1, middle), Part.FRAME);
            parts.put(key(middle, y - 1, middle + d), Part.FRAME);
            for (int z = -1; z <= 1; z++) {
                parts.put(key(middle + d, y, middle + z), Part.CASING);
            }
        }
        for (int down = 0; down < y; down++) {
            parts.put(key(middle, down, middle), Part.PIPE);
        }
        return new PlantShape(base, y + 1, base, stop * stop, parts);
    }

    // ------------------------------------------------------------------ the ring

    /**
     * A glass tube on a floor of casing with magnets arched over it, round to a box at the front
     * where the beams meet: an arch every third block of a straight, and on the slants a bend of
     * three with three of tube between. The box is as high as the arches and as deep, of casing
     * with a strip of detector up its front, over its top and down its back. It is kept small
     * beside the ring; it was once five blocks every way.
     */
    public static PlantShape ring(int stop) {
        if (RINGS[stop] == null) {
            RINGS[stop] = collider(stop);
        }
        return RINGS[stop];
    }

    private static PlantShape collider(int stop) {
        int radius = RADIUS[stop];
        int across = 2 * radius + 3;
        int deep = 2 * radius + 3;
        Set<Integer> way = way(radius);
        Map<Integer, Part> parts = new HashMap<>();
        for (int cell : way) {
            put(parts, radius, wayX(cell), 0, wayZ(cell), Part.CASING);
            put(parts, radius, wayX(cell), 1, wayZ(cell), Part.TUBE);
        }
        for (int cell : way) {
            int x = wayX(cell);
            int z = wayZ(cell);
            int ax = Math.abs(x);
            int az = Math.abs(z);
            boolean arch = Math.max(ax, az) == radius ? Math.min(ax, az) % 3 == 0 : archOnSlant(ax - az);
            if (!arch) {
                continue;
            }
            put(parts, radius, x, 2, z, Part.MAGNET);
            int[][] beside = {{x + 1, z}, {x - 1, z}, {x, z + 1}, {x, z - 1}};
            for (int[] spot : beside) {
                if (!way.contains(wayKey(spot[0], spot[1]))) {
                    for (int y = 0; y < 3; y++) {
                        put(parts, radius, spot[0], y, spot[1], Part.MAGNET);
                    }
                }
            }
        }
        // The box the beams meet in stands across the front of the ring, instead of what was there.
        int half = MEETING / 2;
        for (int x = -half; x <= half; x++) {
            for (int z = radius - half; z <= radius + half; z++) {
                for (int y = 0; y < MEETING; y++) {
                    put(parts, radius, x, y, z, y == 0 || x != 0 ? Part.CASING
                            : y == half && z == radius ? Part.INSIDE : Part.DETECTOR);
                }
            }
        }
        put(parts, radius, -half, 1, radius, Part.TUBE);
        put(parts, radius, half, 1, radius, Part.TUBE);
        return new PlantShape(across, MEETING, deep, stop * stop, parts);
    }

    private static boolean archOnSlant(int along) {
        int step = Math.floorMod(along, 6);
        return step <= 1 || step == 5;
    }

    /** Local to the box from the ring's own middle, where {@code z} runs to the front. */
    private static void put(Map<Integer, Part> parts, int radius, int x, int y, int z, Part part) {
        parts.put(key(x + radius + 1, y, radius + 1 - z), part);
    }

    /** The beam's way round: a rounded octagon one block wide, every block of it touching the next. */
    private static Set<Integer> way(int radius) {
        int flat = (int) Math.rint(radius * 0.42);
        int cut = radius + flat;
        Set<Integer> cells = new HashSet<>();
        for (int x = -radius; x <= radius; x++) {
            for (int z = -radius; z <= radius; z++) {
                int ax = Math.abs(x);
                int az = Math.abs(z);
                boolean straight = ax == radius && az <= flat || az == radius && ax <= flat;
                boolean slant = ax < radius && az < radius && ax >= flat && az >= flat && (ax + az == cut || ax + az == cut - 1);
                if (straight || slant) {
                    cells.add(wayKey(x, z));
                }
            }
        }
        return cells;
    }

    private static int wayKey(int x, int z) {
        return (x + 64) << 8 | (z + 64);
    }

    private static int wayX(int key) {
        return (key >> 8) - 64;
    }

    private static int wayZ(int key) {
        return (key & 255) - 64;
    }
}
