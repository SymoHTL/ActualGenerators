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
 * The light in the tube and on the magnets of a Particle Collider ({@link BeamShow}), as quads. The blocks are solid, so it lies just
 * before the faces that are seen, along the painted beam, and a wide soft glow of it stands towards the eye.
 *
 * <p>Where all of it goes is worked out once for each of the three sizes of ring and kept: a structure of another size is another of
 * them. In the places of {@link PlantShape}, which {@link #over} turns into the world for a controller facing any way.
 *
 * <p>Without a class of the client in it: {@code BeamLightTests} asks what it is made of.
 */
public final class RingLight {
    private static final RingLight[] RINGS = new RingLight[ChemicalPlantBlockEntity.MAX_STOP + 1];
    /** Pieces a block of tube is cut into where a bunch is, for its light to be as round as it is. */
    private static final int FINE = 4;
    /** Half as wide as the painted beam, as the glass it lights up, and as the glow before all of it. */
    private static final float CORE = 2 / 16F;
    private static final float GLASS = 7 / 16F;
    private static final float GLOW = 1.6F;
    /** How far the glow is moved to the eye, so that neither the tube nor the magnets over it hide it, and how far what is right in the tube. */
    private static final float GLOW_FORWARD = 2.1F;
    private static final float CORE_FORWARD = 0.85F;
    private static final float BEAM_HEIGHT = 1.5F;
    private static final float DARK = 0.012F;
    static final Vector3f UP = new Vector3f(0, 1, 0);

    private final double round;
    private final List<Stretch> tube = new ArrayList<>();
    private final List<Way> way = new ArrayList<>();
    private final List<Plate> magnets = new ArrayList<>();
    private final List<Plate> detector = new ArrayList<>();

    /** One block of the way: the beam's middle line at {@link #FINE} + 1 places, three numbers each, and its direction there. */
    private record Way(double from, double length, Vector3f[] middle, Vector3f[] along) {
    }

    /**
     * One face of a block of tube that is seen: at each of the places the four corners across it, from the edge of the glass over the painted
     * beam to the other edge.
     */
    private record Stretch(BlockPos block, Direction face, double from, double length, Vector3f[][] rows) {
    }

    /** One face of a magnet or of the detector, as high as the blocks of its kind that stand on each other. */
    private record Plate(BlockPos block, Direction face, double place, Vector3f[] corners) {
    }

    private RingLight(PlantShape shape) {
        BlockPos start = new BlockPos(shape.across() / 2, 1, 1);
        List<BlockPos> blocks = new ArrayList<>();
        BlockPos at = start;
        Direction going = Direction.EAST;
        double place = 0;
        List<double[]> places = new ArrayList<>();
        do {
            Direction next = next(shape, at, going);
            double length = next == going ? 1 : Math.PI / 4;
            // The way is counted from the middle of the first block, and it is a straight one.
            add(shape, at, going, next, place - 0.5, length);
            blocks.add(at);
            places.add(new double[]{place - 0.5 + length / 2});
            place += length;
            at = at.relative(next);
            going = next;
        } while (!at.equals(start));
        round = place;
        for (int x = 0; x < shape.across(); x++) {
            for (int z = 0; z < shape.deep(); z++) {
                plates(shape, x, z, blocks, places);
            }
        }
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

    private void add(PlantShape shape, BlockPos block, Direction in, Direction out, double from, double length) {
        Vector3f[] middle = new Vector3f[FINE + 1];
        Vector3f[] along = new Vector3f[FINE + 1];
        Vector3f center = new Vector3f(block.getX() + 0.5F, BEAM_HEIGHT, block.getZ() + 0.5F);
        Vector3f before = in.step();
        Vector3f after = out.step();
        for (int cut = 0; cut <= FINE; cut++) {
            float share = cut / (float) FINE;
            if (in == out) {
                middle[cut] = new Vector3f(center).fma(share - 0.5F, before);
                along[cut] = before;
            } else {
                // A quarter of a circle round the corner between the way in and the way out.
                float turn = share * Mth.HALF_PI;
                middle[cut] = new Vector3f(center).fma(-0.5F + 0.5F * Mth.sin(turn), before).fma(0.5F - 0.5F * Mth.cos(turn), after);
                along[cut] = new Vector3f(before).mul(Mth.cos(turn)).fma(Mth.sin(turn), after);
            }
        }
        way.add(new Way(from, length, middle, along));
        if (shape.partAt(block.getX(), 1, block.getZ()) != Part.TUBE) {
            return;
        }
        if (open(shape, block, Direction.UP)) {
            Vector3f[][] rows = new Vector3f[FINE + 1][];
            for (int cut = 0; cut <= FINE; cut++) {
                Vector3f side = new Vector3f(along[cut]).cross(0, 1, 0);
                rows[cut] = across(new Vector3f(middle[cut].x, 2, middle[cut].z), side);
            }
            tube.add(new Stretch(block, Direction.UP, from, length, rows));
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
        tube.add(new Stretch(block, face, from, length, rows));
    }

    private static Vector3f[] across(Vector3f middle, Vector3f side) {
        return new Vector3f[]{new Vector3f(middle).fma(-GLASS, side), new Vector3f(middle).fma(-CORE, side),
                new Vector3f(middle).fma(CORE, side), new Vector3f(middle).fma(GLASS, side)};
    }

    private void plates(PlantShape shape, int x, int z, List<BlockPos> blocks, List<double[]> places) {
        for (int y = 0; y < shape.tall(); y++) {
            Part part = shape.partAt(x, y, z);
            if (part != Part.MAGNET && part != Part.DETECTOR) {
                continue;
            }
            BlockPos block = new BlockPos(x, y, z);
            double place = 0;
            int nearest = Integer.MAX_VALUE;
            for (int i = 0; i < blocks.size(); i++) {
                int off = Math.abs(blocks.get(i).getX() - x) + Math.abs(blocks.get(i).getZ() - z);
                if (off < nearest) {
                    nearest = off;
                    place = places.get(i)[0];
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
                (part == Part.MAGNET ? magnets : detector).add(new Plate(block, face, place, corners(block, face, high)));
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
        for (Way piece : way) {
            glow(to, eye, piece, moment);
        }
        float apart = moment.light() * (1 - BeamLight.closure(moment.pace(), moment.round()));
        if (apart > DARK) {
            head(to, eye, moment.phase(), apart, moment.inserted());
            head(to, eye, round - moment.phase(), apart, moment.inserted());
        }
    }

    /** The round light of a bunch by itself. */
    private void head(LightQuads to, Vector3f eye, double place, float bright, boolean inserted) {
        Vector3f middle = at(place);
        CollisionLight.disc(to, forward(middle, eye, GLOW_FORWARD), eye, inserted ? 2.8F : 2.5F, 0.34F, 0.78F, 1, 0.62F * bright);
        CollisionLight.disc(to, forward(middle, eye, CORE_FORWARD), eye, inserted ? 0.9F : 0.7F, 1, 1, 1, 0.92F * bright);
    }

    /** Where the beam is so many blocks from the detector, in the shape's own places. */
    public Vector3f at(double place) {
        for (Way piece : way) {
            double off = Mth.positiveModulo(place - piece.from(), round);
            if (off < piece.length()) {
                double cuts = off / piece.length() * FINE;
                int cut = Math.min(FINE - 1, (int) cuts);
                return new Vector3f(piece.middle()[cut]).lerp(piece.middle()[cut + 1], (float) (cuts - cut));
            }
        }
        // The last of the way and its beginning are the same place but for the last digit of a sum.
        return new Vector3f(way.getFirst().middle()[0]);
    }

    private static void plates(LightQuads to, List<Plate> plates, Moment moment, float lift) {
        for (Plate plate : plates) {
            float bright = moment.light() * lit(BeamLight.magnet(plate.place(), moment.phase(), moment.round(), moment.pace()), plate.place(), moment);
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
        float held = moment.inserted() ? bright : 0.8F * bright;
        return 1 - (1 - held) * (1 - BeamLight.wave(Mth.positiveModulo(place, moment.round()), moment.round(), moment.sinceWave()));
    }

    private static float tube(double place, Moment moment) {
        return moment.light() * lit(BeamLight.tube(place, moment.phase(), moment.round(), moment.pace()), place, moment);
    }

    /** How many pieces a block is drawn in: as many as it has where a bunch is, one where the light hardly changes along it. */
    private static int cut(double middle, Moment moment) {
        if (BeamLight.closure(moment.pace(), moment.round()) >= 1) {
            return 1;
        }
        double near = Math.min(BeamLight.tail(moment.pace()), 3) + 1;
        double one = Mth.positiveModulo(moment.phase() - middle + 1.5, moment.round());
        double other = Mth.positiveModulo(moment.phase() + middle + 1.5, moment.round());
        return Math.min(one, other) < near + 1.5 ? FINE : 1;
    }

    private static void write(LightQuads to, Stretch stretch, Moment moment, float lift) {
        int cuts = cut(stretch.from() + stretch.length() / 2, moment);
        // A bend seen from above is round however evenly it is lit.
        int step = FINE / (stretch.face() == Direction.UP && stretch.length() < 1 ? Math.max(cuts, 2) : cuts);
        float bright = tube(stretch.from(), moment);
        for (int cut = 0; cut < FINE; cut += step) {
            float then = tube(stretch.from() + stretch.length() * (cut + step) / FINE, moment);
            if (bright > DARK || then > DARK) {
                Vector3f[] here = stretch.rows()[cut];
                Vector3f[] there = stretch.rows()[cut + step];
                strip(to, stretch.face(), lift, here, there, 0, bright, then, 0.10F, 0.62F);
                strip(to, stretch.face(), lift, here, there, 1, bright, then, 1, 1);
                strip(to, stretch.face(), lift, here, there, 2, bright, then, 0.62F, 0.10F);
            }
            bright = then;
        }
    }

    /** One of the three strips a face is lit in: glass, beam, glass. */
    private static void strip(LightQuads to, Direction face, float lift, Vector3f[] here, Vector3f[] there, int strip, float bright, float then,
                              float one, float other) {
        boolean beam = strip == 1;
        lit(to, here[strip], face, lift, beam, bright, one);
        lit(to, there[strip], face, lift, beam, then, one);
        lit(to, there[strip + 1], face, lift, beam, then, other);
        lit(to, here[strip + 1], face, lift, beam, bright, other);
    }

    private static void lit(LightQuads to, Vector3f at, Direction face, float lift, boolean beam, float bright, float share) {
        if (beam) {
            corner(to, at, face, lift, 0.55F + 0.45F * bright, 0.88F + 0.12F * bright, 1, share * Math.min(1, 1.5F * bright));
        } else {
            corner(to, at, face, lift, 0.22F + 0.35F * bright, 0.66F + 0.20F * bright, 1, share * bright);
        }
    }

    private static void corner(LightQuads to, Vector3f at, Direction face, float lift, float red, float green, float blue, float alpha) {
        to.corner(at.x + face.getStepX() * lift, at.y + face.getStepY() * lift, at.z + face.getStepZ() * lift, red, green, blue, alpha);
    }

    /** A soft band along the beam that turns to the eye, bright in its middle and nothing at its edges. */
    private static void glow(LightQuads to, Vector3f eye, Way piece, Moment moment) {
        int step = FINE / cut(piece.from() + piece.length() / 2, moment);
        float bright = tube(piece.from(), moment);
        for (int cut = 0; cut < FINE; cut += step) {
            float then = tube(piece.from() + piece.length() * (cut + step) / FINE, moment);
            if (bright > DARK || then > DARK) {
                Vector3f here = forward(piece.middle()[cut], eye);
                Vector3f there = forward(piece.middle()[cut + step], eye);
                Vector3f side = aside(piece.middle()[cut], piece.along()[cut], eye);
                Vector3f sideThere = aside(piece.middle()[cut + step], piece.along()[cut + step], eye);
                for (int half = -1; half <= 1; half += 2) {
                    halo(to, here, side, 0, 0.44F * bright * seenAcross(piece, cut, eye));
                    halo(to, there, sideThere, 0, 0.44F * then * seenAcross(piece, cut + step, eye));
                    halo(to, there, sideThere, half * GLOW, 0);
                    halo(to, here, side, half * GLOW, 0);
                }
            }
            bright = then;
        }
    }

    /** All of a glow where the beam runs across the view, none where it runs away from the eye: there the band would be seen from its end. */
    private static float seenAcross(Way piece, int cut, Vector3f eye) {
        Vector3f look = new Vector3f(eye).sub(piece.middle()[cut]);
        float far = look.lengthSquared();
        return far < 1.0E-3F ? 0 : Math.min(1, look.cross(piece.along()[cut]).lengthSquared() / far);
    }

    private static void halo(LightQuads to, Vector3f at, Vector3f side, float off, float alpha) {
        to.corner(at.x + side.x * off, at.y + side.y * off, at.z + side.z * off, 0.32F, 0.72F, 1, alpha);
    }

    /** Moved towards the eye, but never past it. */
    static Vector3f forward(Vector3f from, Vector3f eye) {
        return forward(from, eye, GLOW_FORWARD);
    }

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
