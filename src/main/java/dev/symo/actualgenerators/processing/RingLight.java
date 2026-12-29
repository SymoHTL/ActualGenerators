package dev.symo.actualgenerators.processing;

import dev.symo.actualgenerators.processing.BeamShow.Moment;
import dev.symo.actualgenerators.processing.BehindBox.Blocks;
import dev.symo.actualgenerators.processing.PlantShape.Part;
import dev.symo.actualgenerators.world.LightQuads;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 *
 * <p>The tube goes round the slants of the ring in steps, a bend a block. The line does not: it runs through the middle of the steps, or
 * its glow would lie over itself in every bend.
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
    /** Half as wide as the beam, as the glass it lights up, and as the glow round it. */
    private static final float CORE = 2 / 16F;
    private static final float GLASS = 7 / 16F;
    private static final float GLOW = 1.6F;
    /**
     * How many blocks the beam is moved to the eye, so that neither the tube nor the magnets round it hide it: that far where the eye looks across
     * it, and much further where it looks along a row of them, but no more than {@link #MOST_FORWARD} and that share of the way.
     */
    private static final float FORWARD = 2.6F;
    private static final float MOST_FORWARD = 8;
    private static final float MOST_OF_THE_WAY = 0.6F;
    /** Blocks before the side of the detector's box in which the glow goes out. The beam itself goes into it. */
    private static final float SOFT = 0.6F;
    /** The steps of a slant are two bends long, and so many places in them are looked at for the middle of the tube round them. */
    private static final double STEPS = Math.PI / 2;
    private static final int LOOKS = 16;
    private static final float BEAM_HEIGHT = 1.5F;
    private static final float DARK = 0.012F;
    static final Vector3f UP = new Vector3f(0, 1, 0);

    /** The box the beams meet in, and the blocks of the tube and of the first magnet on both sides of it, which hide a side of it from where the eye is beside it. */
    private final Blocks box;
    private final List<Blocks> besideBox = new ArrayList<>();
    private final double round;
    /** Tube by tube along the way: {@link #FINE} cuts for each and one at the end, which is the first again. */
    private final Cut[] line;
    private final List<Stretch> tube = new ArrayList<>();
    private final List<Plate> magnets = new ArrayList<>();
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
     * One face of a block of tube that is seen: at each of the places across it the edge of the glass, the beam and the other edge.
     */
    private record Stretch(Direction face, boolean bend, double from, double length, Vector3f[][] rows) {
    }

    /** One face of a magnet or of the detector, as high as the blocks of its kind that stand on each other. */
    private record Plate(Direction face, double place, Vector3f[] corners) {
    }

    private RingLight(PlantShape shape) {
        BlockPos start = new BlockPos(shape.across() / 2, 1, 1);
        int half = PlantShape.MEETING / 2;
        box = blocks(start.offset(-half, -half, -half), start.offset(half, half, half));
        for (int off = 1; off <= 2; off++) {
            besideBox(shape, start.getX() - half - off);
            besideBox(shape, start.getX() + half + off);
        }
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
                plates(shape, x, z, way);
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

    // ------------------------------------------------------------------ worked out once

    private static Blocks blocks(BlockPos min, BlockPos max) {
        return new Blocks(new Vector3f(min.getX(), min.getY(), min.getZ()), new Vector3f(max.getX() + 1, max.getY() + 1, max.getZ() + 1));
    }

    /** The blocks before one side of the box, all of one {@code x}, in as few pieces as they go into when each is laid along the ground first. */
    private void besideBox(PlantShape shape, int x) {
        int tall = shape.tall();
        // A magnet stands out by one behind the box, and hides its side from the middle of the ring.
        int deep = PlantShape.MEETING + 1;
        boolean[][] laid = new boolean[tall][deep];
        for (int y = 0; y < tall; y++) {
            for (int z = 0; z < deep; z++) {
                if (laid[y][z] || shape.partAt(x, y, z) == null) {
                    continue;
                }
                int far = z + 1;
                while (far < deep && !laid[y][far] && shape.partAt(x, y, far) != null) {
                    far++;
                }
                int high = y + 1;
                while (high < tall && whole(shape, x, high, z, far)) {
                    high++;
                }
                for (int up = y; up < high; up++) {
                    Arrays.fill(laid[up], z, far, true);
                }
                besideBox.add(blocks(new BlockPos(x, y, z), new BlockPos(x, high - 1, far - 1)));
            }
        }
    }

    private static boolean whole(PlantShape shape, int x, int y, int from, int to) {
        boolean whole = true;
        for (int z = from; z < to; z++) {
            whole &= shape.partAt(x, y, z) != null;
        }
        return whole;
    }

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
        return new Vector3f[]{new Vector3f(middle).fma(-GLASS, side), middle, new Vector3f(middle).fma(GLASS, side)};
    }

    private void plates(PlantShape shape, int x, int z, List<Bend> way) {
        for (int y = 0; y < shape.tall(); y++) {
            Part part = shape.partAt(x, y, z);
            if (part != Part.MAGNET && part != Part.DETECTOR) {
                continue;
            }
            BlockPos block = new BlockPos(x, y, z);
            double place = 0;
            int nearest = Integer.MAX_VALUE;
            for (int i = 0; i < way.size(); i++) {
                int off = Math.abs(way.get(i).block().getX() - x) + Math.abs(way.get(i).block().getZ() - z);
                if (off < nearest) {
                    nearest = off;
                    place = line[i * FINE + FINE / 2].place();
                }
            }
            for (Direction face : Direction.values()) {
                boolean upright = face.getAxis().isHorizontal();
                if (!open(shape, block, face) || upright && goesOn(shape, block.below(), face, part)) {
                    continue;
                }
                int high = 1;
                while (upright && goesOn(shape, block.above(high), face, part)) {
                    high++;
                }
                (part == Part.MAGNET ? magnets : detector).add(new Plate(face, place, corners(block, face, high)));
            }
        }
    }

    private static boolean goesOn(PlantShape shape, BlockPos pos, Direction face, Part part) {
        return shape.partAt(pos.getX(), pos.getY(), pos.getZ()) == part && open(shape, pos, face);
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
     * Writes what is seen in this moment, but for the collision.
     *
     * @param eye  where it is looked at from, in the shape's own places
     * @param lift how far before its face a light lies: more from far off, where the game knows depths less well
     */
    public void write(LightQuads to, Vector3f eye, Moment moment, float lift) {
        if (moment.light() <= 0) {
            return;
        }
        faces(to, moment, lift);
        glow(to, eye, moment);
    }

    /** What lies on the blocks. */
    public void faces(LightQuads to, Moment moment, float lift) {
        for (Stretch stretch : tube) {
            write(to, stretch, moment, lift);
        }
        plates(to, magnets, moment, lift);
        plates(to, detector, moment, lift);
    }

    /** What stands in the air before them. */
    private void glow(LightQuads to, Vector3f eye, Moment moment) {
        BehindBox behind = new BehindBox(to, eye, box, besideBox);
        Seen here = null;
        for (int block = 0; block + FINE < line.length; block += FINE) {
            int step = FINE / cut(line[block + FINE / 2].place(), moment);
            for (int cut = block; cut < block + FINE; cut += step) {
                here = here == null ? seen(line[cut], eye, moment, null) : here;
                Seen there = seen(line[cut + step], eye, moment, here.side());
                if (here.bright() > DARK || there.bright() > DARK) {
                    here.glow(behind, there, GLOW);
                    here.glow(behind, there, -GLOW);
                    here.beam(behind, there);
                }
                here = there;
            }
        }
        float apart = moment.light() * (1 - moment.laid(moment.round()));
        if (apart > DARK) {
            head(behind, eye, moment.phase(), apart, moment.letIn());
        }
    }

    /**
     * What is seen of the line at one cut: a soft band that turns to the eye, bright in its middle and nothing at its edges, and the beam in it.
     *
     * @param at    drawn before its place, towards the eye
     * @param by    which share of the way there
     * @param side  across the line as the eye sees it, a block there as long as it is at its place
     * @param round how much of it is seen: little where the line runs away from the eye, which would look at the band from its end
     */
    private record Seen(Vector3f at, float by, Vector3f side, float bright, float round) {
        private void glow(BehindBox to, Seen there, float half) {
            glow(to, 0, 0.44F * bright * round);
            there.glow(to, 0, 0.44F * there.bright * there.round);
            there.glow(to, half, 0);
            glow(to, half, 0);
        }

        private void glow(BehindBox to, float off, float alpha) {
            to.corner(by, SOFT, at.x + side.x * off, at.y + side.y * off, at.z + side.z * off, 0.32F, 0.72F, 1, alpha);
        }

        private void beam(BehindBox to, Seen there) {
            beam(to, -CORE);
            there.beam(to, -CORE);
            there.beam(to, CORE);
            beam(to, CORE);
        }

        private void beam(BehindBox to, float off) {
            to.corner(by, 0, at.x + side.x * off, at.y + side.y * off, at.z + side.z * off, 0.55F + 0.45F * bright, 0.88F + 0.12F * bright, 1,
                    Math.min(1, 1.2F * bright) * round);
        }
    }

    /** @param last across the cut before, or null: the side does not turn over between two cuts, or the piece would be a bow tie */
    private static Seen seen(Cut cut, Vector3f eye, Moment moment, @Nullable Vector3f last) {
        float by = forward(cut, eye);
        Vector3f side = aside(cut.middle(), cut.along(), eye).mul(1 - by);
        if (last != null && side.dot(last) < 0) {
            side.negate();
        }
        return new Seen(new Vector3f(cut.middle()).lerp(eye, by), by, side, tube(cut.place(), moment),
                BeamLight.smooth(0, 0.3, across(cut, eye)));
    }

    /** 1 where the eye looks across the line, 0 where it looks along it. */
    private static float across(Cut cut, Vector3f eye) {
        Vector3f look = new Vector3f(eye).sub(cut.middle());
        float far = look.length();
        return far < 1.0E-3F ? 0 : look.cross(cut.along()).length() / far;
    }

    /** Which share of the way to the eye the light is moved there. It is drawn smaller by as much, to look as large as it is. */
    private static float forward(Cut cut, Vector3f eye) {
        float across = Math.max(across(cut, eye), 0.1F);
        float blocks = Math.min(MOST_FORWARD, FORWARD / (across * across * across));
        return Math.min(MOST_OF_THE_WAY, blocks / Math.max(cut.middle().distance(eye), 1.0E-3F));
    }

    /** The round light at the head of it. */
    private void head(BehindBox behind, Vector3f eye, double place, float bright, float letIn) {
        Cut here = cutAt(place);
        float by = forward(here, eye);
        LightQuads to = behind.nearer(by, SOFT);
        Vector3f middle = new Vector3f(here.middle()).lerp(eye, by);
        CollisionLight.disc(to, middle, eye, (1 - by) * (2.5F + 0.6F * letIn), 0.34F, 0.78F, 1, 0.62F * bright);
        CollisionLight.disc(to, middle, eye, (1 - by) * (0.7F + 0.3F * letIn), 1, 1, 1, 0.92F * bright);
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

    private static void plates(LightQuads to, List<Plate> plates, Moment moment, float lift) {
        for (Plate plate : plates) {
            float bright = magnet(plate.place(), moment);
            if (bright > DARK) {
                plate(to, plate, lift, 0.16F + 0.24F * bright, 0.62F + 0.22F * bright, 1, 0.72F * bright);
            }
        }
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

    /** What the insertion's wave adds to what is there. */
    private static float lit(float bright, double place, Moment moment) {
        float held = (0.8F + 0.2F * moment.letIn()) * bright;
        return 1 - (1 - held) * (1 - BeamLight.wave(Mth.positiveModulo(place, moment.round()), moment.round(), moment.sinceWave()));
    }

    /** How bright the tube is at a place, all of it: the light, the band and the insertion's wave. */
    public static float tube(double place, Moment moment) {
        return moment.light() * lit(BeamLight.tube(place, moment), place, moment);
    }

    /** The same of a magnet there. */
    public static float magnet(double place, Moment moment) {
        return moment.light() * lit(BeamLight.magnet(place, moment), place, moment);
    }

    /** How many pieces a block is drawn in: as many as it has where the light is, one where it hardly changes along it. */
    private static int cut(double middle, Moment moment) {
        if (moment.closed()) {
            return 1;
        }
        double near = Math.min(BeamLight.tail(moment.pace()), 3) + 1;
        return Mth.positiveModulo(moment.phase() - middle + 1.5, moment.round()) < near + 1.5 ? FINE : 1;
    }

    private static void write(LightQuads to, Stretch stretch, Moment moment, float lift) {
        int cuts = cut(stretch.from() + stretch.length() / 2, moment);
        // A bend seen from above is round however evenly it is lit.
        int step = FINE / (stretch.bend() ? Math.max(cuts, 2) : cuts);
        float bright = tube(stretch.from(), moment);
        for (int cut = 0; cut < FINE; cut += step) {
            float then = tube(stretch.from() + stretch.length() * (cut + step) / FINE, moment);
            if (bright > DARK || then > DARK) {
                Vector3f[] here = stretch.rows()[cut];
                Vector3f[] there = stretch.rows()[cut + step];
                for (int edge = 0; edge <= 2; edge += 2) {
                    glass(to, here[edge], stretch.face(), lift, bright, 0.10F);
                    glass(to, there[edge], stretch.face(), lift, then, 0.10F);
                    glass(to, there[1], stretch.face(), lift, then, 0.50F);
                    glass(to, here[1], stretch.face(), lift, bright, 0.50F);
                }
            }
            bright = then;
        }
    }

    private static void glass(LightQuads to, Vector3f at, Direction face, float lift, float bright, float share) {
        corner(to, at, face, lift, 0.22F + 0.35F * bright, 0.66F + 0.20F * bright, 1, share * bright);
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

    /** Across a line, as the eye sees it. */
    static Vector3f aside(Vector3f at, Vector3f along, Vector3f eye) {
        return aside(at, along, eye, UP);
    }

    /** @param otherwise what it is where the eye looks along the line, and nothing is across it */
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

    /** A place counted from the corner of the controller's block, in the shape's own places. */
    public static Vector3f inShape(Vector3f place, Direction facing, int across) {
        Direction right = facing.getClockWise();
        Direction back = facing.getOpposite();
        float x = place.x - 0.5F;
        float z = place.z - 0.5F;
        return new Vector3f(x * right.getStepX() + z * right.getStepZ() + across / 2.0F, place.y, x * back.getStepX() + z * back.getStepZ() + 0.5F);
    }
}
