package dev.symo.actualgenerators.processing;

import dev.symo.actualgenerators.processing.BeamShow.Moment;
import dev.symo.actualgenerators.processing.PlantShape.Part;
import dev.symo.actualgenerators.world.LightQuads;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * The light in the tube of a Particle Collider ({@link BeamShow}), as quads on the tube's glass and nowhere else. It
 * starts at the housing of the detector. It lies on the faces of the tube that are seen, bright along the middle and
 * fainter to the edges of the glass. The magnets, the box of the detector and whatever else stands before the tube
 * hide it as they hide the tube itself, since it is drawn where it is.
 *
 * <p>It is not a line of light in the air before all of it, which an earlier version drew.
 *
 * <p>Where all of it goes is worked out once for each of the three sizes of ring and kept: a structure of another size is another of
 * them. In the places of {@link PlantShape}, which {@link #over} turns into the world for a controller facing any way.
 *
 * <p>Without a class of the client in it: {@code BeamLightTests} asks what it is made of.
 */
public final class RingLight {
    private static final RingLight[] RINGS = new RingLight[ChemicalPlantBlockEntity.MAX_STOP + 1];
    /** Pieces a block of tube is cut into where the light is, for it to be as round as it is. */
    private static final int FINE = 4;
    /** Half as wide as the beam, and as the glass it lights up. */
    private static final float CORE = 1.5F / 16F;
    private static final float GLASS = 7 / 16F;
    /** The steps of a slant are two bends long, and so many places in them are looked at for the middle of the tube round them. */
    private static final double STEPS = Math.PI / 2;
    private static final int LOOKS = 16;
    private static final float BEAM_HEIGHT = 1.5F;
    private static final float DARK = 0.012F;
    static final Vector3f UP = new Vector3f(0, 1, 0);

    private final double round;
    private final Vector3f middle;
    /** Tube by tube along the way: {@link #FINE} cuts for each and one at the end, which is the first again. */
    private final Cut[] line;
    private final List<Stretch> tube = new ArrayList<>();
    private final List<Plate> detector = new ArrayList<>();

    /** One block of the way as it is laid: where the tube comes in and where it goes out. */
    private record Bend(BlockPos block, Direction in, Direction out) {
        private double length() {
            return in == out ? 1 : Math.PI / 4;
        }

        /** The middle of the tube after a share of the block: a quarter of a circle round the corner of a bend. */
        private Vector3f middle(float share) {
            Vector3f center = new Vector3f(block.getX() + 0.5F, BEAM_HEIGHT, block.getZ() + 0.5F);
            float turn = share * Mth.HALF_PI;
            return in == out ? center.fma(share - 0.5F, in.step())
                    : center.fma(-0.5F + 0.5F * Mth.sin(turn), in.step()).fma(0.5F - 0.5F * Mth.cos(turn), out.step());
        }

        private Vector3f along(float share) {
            float turn = share * Mth.HALF_PI;
            return in == out ? in.step() : new Vector3f(in.step()).mul(Mth.cos(turn)).fma(Mth.sin(turn), out.step());
        }
    }

    /** A place on the line of light, where it is and which way it goes there. */
    private record Cut(double place, Vector3f middle, Vector3f along) {
    }

    /**
     * One face of a block of tube that is seen: at each of its cuts the edge of the glass, both sides of the beam and the other edge.
     */
    private record Stretch(Direction face, boolean bend, double from, double length, Vector3f[][] rows) {
    }

    /** One face of the detector, as high as the blocks of it that stand on each other. */
    private record Plate(Direction face, Vector3f[] corners) {
    }

    private RingLight(PlantShape shape) {
        middle = new Vector3f(shape.across(), shape.tall(), shape.deep()).mul(0.5F);
        BlockPos start = new BlockPos(shape.across() / 2, 1, 1);
        List<Bend> way = new ArrayList<>();
        BlockPos at = start;
        Direction going = Direction.EAST;
        do {
            Direction next = next(shape, at, going);
            way.add(new Bend(at, going, next));
            at = at.relative(next);
            going = next;
        } while (!at.equals(start));
        line = line(way);
        round = line[line.length - 1].place() - line[0].place();
        for (int i = 0; i < way.size(); i++) {
            double from = line[i * FINE].place();
            add(shape, way.get(i), from, line[(i + 1) * FINE].place() - from);
        }
        for (int x = 0; x < shape.across(); x++) {
            for (int z = 0; z < shape.deep(); z++) {
                plates(shape, x, z);
            }
        }
    }

    /** The middle of the tube with its steps smoothed out, and how far each place of it is from the middle of the first block. */
    private static Cut[] line(List<Bend> way) {
        Cut[] line = new Cut[way.size() * FINE + 1];
        double all = way.stream().mapToDouble(Bend::length).sum();
        double laid = 0;
        double place = 0;
        for (int i = 0; i < line.length; i++) {
            Bend bend = way.get(i / FINE % way.size());
            double here = laid + bend.length() * (i % FINE) / FINE;
            Vector3f middle = smooth(way, all, here);
            place += i == 0 ? 0 : middle.distance(line[i - 1].middle());
            line[i] = new Cut(place, middle, smooth(way, all, here + 0.1).sub(smooth(way, all, here - 0.1)).normalize());
            laid += i % FINE == FINE - 1 ? bend.length() : 0;
        }
        double first = line[FINE / 2].place();
        for (int i = 0; i < line.length; i++) {
            line[i] = new Cut(line[i].place() - first, line[i].middle(), line[i].along());
        }
        return line;
    }

    /** The middle of the tube round a place, that which is near counting for more: over two steps of a slant they cancel out. */
    private static Vector3f smooth(List<Bend> way, double all, double place) {
        Vector3f sum = new Vector3f();
        for (int look = 1 - LOOKS; look < LOOKS; look++) {
            sum.fma((LOOKS - Math.abs(look)) / (float) (LOOKS * LOOKS), laid(way, Mth.positiveModulo(place + look * STEPS / LOOKS, all)));
        }
        return sum;
    }

    private static Vector3f laid(List<Bend> way, double place) {
        double left = place;
        for (Bend bend : way) {
            if (left < bend.length()) {
                return bend.middle((float) (left / bend.length()));
            }
            left -= bend.length();
        }
        return way.getFirst().middle(0);
    }

    public static RingLight of(int stop) {
        if (RINGS[stop] == null) {
            RINGS[stop] = new RingLight(PlantShape.ring(stop));
        }
        return RINGS[stop];
    }

    /** Blocks once round, along the beam. */
    public double round() {
        return round;
    }

    /** The middle of the whole structure, where its sound has its place. */
    Vector3f middle() {
        return middle;
    }

    // ------------------------------------------------------------------ worked out once

    private static boolean beam(PlantShape shape, BlockPos pos) {
        Part part = shape.partAt(pos.getX(), pos.getY(), pos.getZ());
        return part == Part.TUBE || part == Part.INSIDE && pos.getY() == 1;
    }

    private static Direction next(PlantShape shape, BlockPos at, Direction going) {
        for (Direction way : new Direction[]{going, going.getClockWise(), going.getCounterClockWise()}) {
            if (beam(shape, at.relative(way))) {
                return way;
            }
        }
        throw new IllegalStateException("The beam ends at " + at);
    }

    /** Nothing of the machine stands before that face. */
    private static boolean open(PlantShape shape, BlockPos pos, Direction face) {
        BlockPos before = pos.relative(face);
        return before.getY() >= 0 && shape.partAt(before.getX(), before.getY(), before.getZ()) == null;
    }

    private void add(PlantShape shape, Bend bend, double from, double length) {
        BlockPos block = bend.block();
        if (shape.partAt(block.getX(), 1, block.getZ()) != Part.TUBE) {
            return;
        }
        Direction in = bend.in();
        Direction out = bend.out();
        if (open(shape, block, Direction.UP)) {
            Vector3f[][] rows = new Vector3f[FINE + 1][];
            for (int cut = 0; cut <= FINE; cut++) {
                float share = cut / (float) FINE;
                rows[cut] = across(bend.middle(share).setComponent(1, 2), bend.along(share).cross(0, 1, 0));
            }
            tube.add(new Stretch(Direction.UP, in != out, from, length, rows));
        }
        if (in == out) {
            side(shape, block, in.getClockWise(), in, from, length);
            side(shape, block, in.getCounterClockWise(), in, from, length);
        } else {
            // Round the outside of a bend: along the way in, and then along the way out.
            side(shape, block, out.getOpposite(), in, from, length / 2);
            side(shape, block, in, out, from + length / 2, length / 2);
        }
    }

    private void side(PlantShape shape, BlockPos block, Direction face, Direction along, double from, double length) {
        if (!open(shape, block, face)) {
            return;
        }
        Vector3f[][] rows = new Vector3f[FINE + 1][];
        Vector3f middle = new Vector3f(block.getX() + 0.5F, BEAM_HEIGHT, block.getZ() + 0.5F).fma(0.5F, face.step());
        for (int cut = 0; cut <= FINE; cut++) {
            rows[cut] = across(new Vector3f(middle).fma(cut / (float) FINE - 0.5F, along.step()), new Vector3f(0, 1, 0));
        }
        tube.add(new Stretch(face, false, from, length, rows));
    }

    private static Vector3f[] across(Vector3f middle, Vector3f side) {
        return new Vector3f[]{new Vector3f(middle).fma(-GLASS, side), new Vector3f(middle).fma(-CORE, side), new Vector3f(middle).fma(CORE, side),
                new Vector3f(middle).fma(GLASS, side)};
    }

    private void plates(PlantShape shape, int x, int z) {
        for (int y = 0; y < shape.tall(); y++) {
            if (shape.partAt(x, y, z) != Part.DETECTOR) {
                continue;
            }
            BlockPos block = new BlockPos(x, y, z);
            for (Direction face : Direction.values()) {
                boolean upright = face.getAxis().isHorizontal();
                if (!open(shape, block, face) || upright && goesOn(shape, block.below(), face)) {
                    continue;
                }
                int high = 1;
                while (upright && goesOn(shape, block.above(high), face)) {
                    high++;
                }
                detector.add(new Plate(face, corners(block, face, high)));
            }
        }
    }

    private static boolean goesOn(PlantShape shape, BlockPos pos, Direction face) {
        return shape.partAt(pos.getX(), pos.getY(), pos.getZ()) == Part.DETECTOR && open(shape, pos, face);
    }

    private static Vector3f[] corners(BlockPos block, Direction face, int high) {
        Vector3f middle = new Vector3f(block.getX() + 0.5F, block.getY() + 0.5F * high, block.getZ() + 0.5F);
        boolean upright = face.getAxis().isHorizontal();
        middle.fma(0.5F, face.step());
        Vector3f one = upright ? face.getClockWise().step().mul(0.5F) : new Vector3f(0.5F, 0, 0);
        Vector3f other = upright ? new Vector3f(0, 0.5F * high, 0) : new Vector3f(0, 0, 0.5F);
        return new Vector3f[]{new Vector3f(middle).sub(one).sub(other), new Vector3f(middle).add(one).sub(other),
                new Vector3f(middle).add(one).add(other), new Vector3f(middle).sub(one).add(other)};
    }

    // ------------------------------------------------------------------ written every frame

    /**
     * Writes what is seen in the tube in this moment.
     *
     * @param lift how far before its face a light lies: more from far off, where the game knows depths less well
     */
    public void write(LightQuads to, Moment moment, float lift) {
        if (moment.dark()) {
            return;
        }
        for (Stretch stretch : tube) {
            write(to, stretch, moment, lift);
        }
    }

    /** Where the light is so many blocks from the detector, in the shape's own places. */
    public Vector3f at(double place) {
        return cutAt(place).middle();
    }

    private Cut cutAt(double place) {
        double off = line[0].place() + Mth.positiveModulo(place - line[0].place(), round);
        int cut = 1;
        while (cut < line.length - 1 && line[cut].place() < off) {
            cut++;
        }
        Cut before = line[cut - 1];
        Cut after = line[cut];
        float share = (float) ((off - before.place()) / (after.place() - before.place()));
        return new Cut(off, new Vector3f(before.middle()).lerp(after.middle(), share), new Vector3f(before.along()).lerp(after.along(), share).normalize());
    }

    /** Every face of the detector in one colour: the flash of a collision. */
    void detector(LightQuads to, float lift, float red, float green, float blue, float alpha) {
        detector.forEach(plate -> plate(to, plate, 2 * lift, red, green, blue, alpha));
    }

    private static void plate(LightQuads to, Plate plate, float lift, float red, float green, float blue, float alpha) {
        for (Vector3f corner : plate.corners()) {
            corner(to, corner, plate.face(), lift, red, green, blue, alpha);
        }
    }

    /** How bright the wave is at a place that a collision sends round the ring. */
    public static float wave(double place, Moment moment) {
        return moment.waves() * BeamLight.wave(Mth.positiveModulo(place, moment.round()), moment.round(), moment.sinceHit());
    }

    /** How bright the tube is at a place, all of it: the light, what stays lit behind it and the wave, which runs through a dark ring as well. */
    public static float tube(double place, Moment moment) {
        return 1 - (1 - moment.light() * BeamLight.tube(place, moment)) * (1 - wave(place, moment));
    }

    /** How many pieces a block is drawn in: as many as it has where the light is, one where it hardly changes along it. */
    private static int cut(double middle, Moment moment) {
        if (moment.even()) {
            return 1;
        }
        double near = Math.min(BeamLight.tail(moment), 3) + 1;
        return Mth.positiveModulo(moment.phase() - middle + 1.5, moment.round()) < near + 1.5 ? FINE : 1;
    }

    private static void write(LightQuads to, Stretch stretch, Moment moment, float lift) {
        int cuts = cut(stretch.from() + stretch.length() / 2, moment);
        // A bend seen from above is round however evenly it is lit.
        int step = stretch.bend() ? 1 : FINE / cuts;
        float bright = tube(stretch.from(), moment);
        float wave = wave(stretch.from(), moment);
        for (int cut = 0; cut < FINE; cut += step) {
            double place = stretch.from() + stretch.length() * (cut + step) / FINE;
            float then = tube(place, moment);
            float waveThen = wave(place, moment);
            if (bright > DARK || then > DARK) {
                Vector3f[] here = stretch.rows()[cut];
                Vector3f[] there = stretch.rows()[cut + step];
                for (int edge = 0; edge <= 3; edge += 3) {
                    int inner = edge == 0 ? 1 : 2;
                    glass(to, here[edge], stretch.face(), lift, bright, atTheEdge(wave));
                    glass(to, there[edge], stretch.face(), lift, then, atTheEdge(waveThen));
                    glass(to, there[inner], stretch.face(), lift, then, atTheBeam(waveThen));
                    glass(to, here[inner], stretch.face(), lift, bright, atTheBeam(wave));
                }
                beam(to, here[1], stretch.face(), lift, bright);
                beam(to, there[1], stretch.face(), lift, then);
                beam(to, there[2], stretch.face(), lift, then);
                beam(to, here[2], stretch.face(), lift, bright);
            }
            bright = then;
            wave = waveThen;
        }
    }

    /** How much of the glass's own look is gone at its edge: a collision's wave fills it up to there, or it would not be seen in a ring that is lit all over. */
    public static float atTheEdge(float wave) {
        return 0.22F + 0.50F * wave;
    }

    /** The same beside the beam. */
    public static float atTheBeam(float wave) {
        return 0.72F + 0.28F * wave;
    }

    /** @param share {@link #atTheEdge} or {@link #atTheBeam} */
    public static void glass(LightQuads to, Vector3f at, Direction face, float lift, float bright, float share) {
        corner(to, at, face, lift, 0.22F + 0.35F * bright, 0.66F + 0.20F * bright, 1, share * bright);
    }

    public static void beam(LightQuads to, Vector3f at, Direction face, float lift, float bright) {
        corner(to, at, face, lift, 0.50F + 0.50F * bright, 0.84F + 0.16F * bright, 1, Math.min(1, 1.15F * bright));
    }

    private static void corner(LightQuads to, Vector3f at, Direction face, float lift, float red, float green, float blue, float alpha) {
        to.corner(at.x + face.getStepX() * lift, at.y + face.getStepY() * lift, at.z + face.getStepZ() * lift, red, green, blue, alpha);
    }

    /** Moved towards the eye, but never past it. */
    static Vector3f forward(Vector3f from, Vector3f eye, float by) {
        Vector3f way = new Vector3f(eye).sub(from);
        float far = way.length();
        return far < 1.0E-3F ? new Vector3f(from) : way.mul(Math.min(by, 0.4F * far) / far).add(from);
    }

    /**
     * Across a line, as the eye sees it.
     *
     * @param otherwise what it is where the eye looks along the line, and nothing is across it
     */
    static Vector3f aside(Vector3f at, Vector3f along, Vector3f eye, Vector3f otherwise) {
        Vector3f side = new Vector3f(eye).sub(at).cross(along);
        float length = side.length();
        return length < 1.0E-3F ? new Vector3f(otherwise) : side.div(length);
    }

    // ------------------------------------------------------------------ into the world and back

    /** Writes what is given in the shape's places into the world, counted from the corner of the controller's block. */
    public static LightQuads over(LightQuads world, Direction facing, int across) {
        Direction right = facing.getClockWise();
        Direction back = facing.getOpposite();
        float middle = across / 2.0F;
        return (x, y, z, red, green, blue, alpha) -> world.corner(
                0.5F + right.getStepX() * (x - middle) + back.getStepX() * (z - 0.5F), y,
                0.5F + right.getStepZ() * (x - middle) + back.getStepZ() * (z - 0.5F), red, green, blue, alpha);
    }

    /** One of the shape's own places, counted from the corner of the controller's block. */
    public static Vector3f inWorld(Vector3f place, Direction facing, int across) {
        Vector3f world = new Vector3f();
        over((x, y, z, red, green, blue, alpha) -> world.set(x, y, z), facing, across).corner(place.x, place.y, place.z, 0, 0, 0, 0);
        return world;
    }

    /** A place counted from the corner of the controller's block, in the shape's own places. */
    public static Vector3f inShape(Vector3f place, Direction facing, int across) {
        Direction right = facing.getClockWise();
        Direction back = facing.getOpposite();
        float x = place.x - 0.5F;
        float z = place.z - 0.5F;
        return new Vector3f(x * right.getStepX() + z * right.getStepZ() + across / 2.0F, place.y, x * back.getStepX() + z * back.getStepZ() + 0.5F);
    }
}
