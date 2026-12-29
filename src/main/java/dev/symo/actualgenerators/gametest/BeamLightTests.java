package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.machine.BeamSpeed;
import dev.symo.actualgenerators.machine.HeardMachines;
import dev.symo.actualgenerators.machine.MachineBlock;
import dev.symo.actualgenerators.machine.UpgradeType;
import dev.symo.actualgenerators.machine.WorkSound;
import dev.symo.actualgenerators.processing.BeamLight;
import dev.symo.actualgenerators.processing.BeamNews;
import dev.symo.actualgenerators.processing.BeamShow;
import dev.symo.actualgenerators.processing.BeamShow.Moment;
import dev.symo.actualgenerators.processing.CollisionLight;
import dev.symo.actualgenerators.processing.ParticleColliderBlockEntity;
import dev.symo.actualgenerators.processing.PlantShape;
import dev.symo.actualgenerators.processing.PlantShape.Part;
import dev.symo.actualgenerators.processing.RingLight;
import dev.symo.actualgenerators.recipe.ChemicalRecipe;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.registry.ModSounds;
import dev.symo.actualgenerators.world.LightQuads;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Vector3f;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.DoubleUnaryOperator;

import static dev.symo.actualgenerators.processing.ChemicalPlantBlockEntity.MAX_STOP;
import static dev.symo.actualgenerators.processing.ChemicalPlantBlockEntity.MIN_STOP;

/**
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class BeamLightTests {
    private static final String EMPTY = "empty";
    private static final String FIELD = "field";
    private static final BlockPos CORNER = new BlockPos(1, 1, 1);
    private static final float LIFT = 0.02F;
    private static final double LONG_AGO = 10_000;

    private BeamLightTests() {
    }

    /** @param lumas how bright a colour is by itself, as an eye takes it */
    private record Quad(Vector3f[] corners, float[] alphas, float[] lumas) {
        private Vector3f middle() {
            Vector3f sum = new Vector3f();
            for (Vector3f corner : corners) {
                sum.add(corner);
            }
            return sum.div(4);
        }

        /** Whether a look may meet it: it passes its middle no farther off than its corners are. */
        private boolean near(Vector3f eye, Vector3f look) {
            float x = 0;
            float y = 0;
            float z = 0;
            for (Vector3f corner : corners) {
                x += corner.x / 4;
                y += corner.y / 4;
                z += corner.z / 4;
            }
            float wide = 0;
            for (Vector3f corner : corners) {
                wide = Math.max(wide, corner.distanceSquared(x, y, z));
            }
            x -= eye.x;
            y -= eye.y;
            z -= eye.z;
            float passed = x * look.x + y * look.y + z * look.z;
            return x * x + y * y + z * z - passed * passed <= wide + 1.0E-3F;
        }
    }

    private record Face(BlockPos block, Direction side) {
    }

    private static final class Quads implements LightQuads {
        private final List<Quad> all = new ArrayList<>();
        private final List<Vector3f> corners = new ArrayList<>();
        private final List<Float> alphas = new ArrayList<>();
        private final List<Float> lumas = new ArrayList<>();
        private final List<String> wrong = new ArrayList<>();

        @Override
        public void corner(float x, float y, float z, float red, float green, float blue, float alpha) {
            for (float share : new float[]{red, green, blue, alpha}) {
                if (!(share >= 0 && share <= 1)) {
                    wrong.add("a colour of " + share);
                }
            }
            if (!Float.isFinite(x + y + z)) {
                wrong.add("a corner at " + x + " " + y + " " + z);
            }
            corners.add(new Vector3f(x, y, z));
            alphas.add(alpha);
            lumas.add(0.2126F * red + 0.7152F * green + 0.0722F * blue);
            if (corners.size() == 4) {
                all.add(new Quad(corners.toArray(Vector3f[]::new), new float[]{alphas.get(0), alphas.get(1), alphas.get(2), alphas.get(3)},
                        new float[]{lumas.get(0), lumas.get(1), lumas.get(2), lumas.get(3)}));
                corners.clear();
                alphas.clear();
                lumas.clear();
            }
        }
    }

    /** @param share of the way from the insertion to the collision, {@code lays} of it once round */
    private static Moment lit(RingLight ring, double phase, double pace, double share, double lays) {
        return new Moment(phase, ring.round(), pace, share, lays, 1, 1, 0, LONG_AGO, LONG_AGO, 1, 1);
    }

    /** A ring that is one band of light. */
    private static Moment closed(RingLight ring) {
        return lit(ring, 0, BeamLight.fastest(ring.round()), 1, 0.1);
    }

    /**
     * Every size of ring facing every way: a closed ring of light lies on every block of tube, magnet and detector that can be seen and
     * on nothing else, right before a face of it and never inside another block of the machine.
     */
    @GameTest(template = EMPTY)
    public static void theLightLiesOnEveryRingFacingEveryWay(GameTestHelper helper) {
        for (int stop = MIN_STOP; stop <= MAX_STOP; stop++) {
            PlantShape shape = PlantShape.ring(stop);
            RingLight ring = RingLight.of(stop);
            for (Direction facing : Direction.Plane.HORIZONTAL) {
                String what = shape.across() + " blocks across, facing " + facing;
                BlockPos at = new BlockPos(100, 60, -200);
                ParticleColliderBlockEntity controller = new ParticleColliderBlockEntity(at,
                        ModBlocks.PARTICLE_COLLIDER.get().defaultBlockState().setValue(MachineBlock.FACING, facing));
                BlockPos one = at.relative(facing.getClockWise(), shape.across() / 2);
                BlockPos other = at.relative(facing.getCounterClockWise(), shape.across() / 2).relative(facing.getOpposite(), shape.deep() - 1);
                BlockPos min = new BlockPos(Math.min(one.getX(), other.getX()), at.getY(), Math.min(one.getZ(), other.getZ()));
                BlockPos max = new BlockPos(Math.max(one.getX(), other.getX()), at.getY() + shape.tall() - 1, Math.max(one.getZ(), other.getZ()));

                Quads quads = new Quads();
                ring.faces(RingLight.over(quads, facing, shape.across()), closed(ring), LIFT);
                Set<Face> lit = new HashSet<>();
                for (Quad quad : quads.all) {
                    Vector3f middle = quad.middle();
                    Vector3f out = normal(quad);
                    helper.assertTrue(out != null, what + ": no face is flat like the light at " + middle);
                    Direction face = Direction.getNearest(out.x, out.y, out.z);
                    for (Vector3f corner : quad.corners()) {
                        // As good as the corner, but inside the light and not on the edge of a block.
                        Vector3f near = new Vector3f(corner).lerp(middle, 0.02F);
                        BlockPos behind = at.offset(BlockPos.containing(new Vec3(new Vector3f(near).fma(-0.3F, out))));
                        BlockPos before = at.offset(BlockPos.containing(new Vec3(new Vector3f(near).fma(0.3F, out))));
                        Part part = controller.partAt(min, max, behind);
                        helper.assertTrue(part == Part.TUBE || part == Part.MAGNET || part == Part.DETECTOR,
                                what + ": the light at " + near + " lies on " + part);
                        helper.assertTrue(controller.partAt(min, max, before) == null, what + ": the light at " + near + " is behind "
                                + controller.partAt(min, max, before));
                        lit.add(new Face(behind, face));
                    }
                    // A plate over three blocks has no corner on the middle one.
                    lit.add(new Face(at.offset(BlockPos.containing(new Vec3(middle.fma(-0.3F, out)))), face));
                }
                for (BlockPos pos : BlockPos.betweenClosed(min, max)) {
                    Part part = controller.partAt(min, max, pos);
                    boolean shines = part == Part.TUBE || part == Part.MAGNET || part == Part.DETECTOR;
                    for (Direction face : Direction.values()) {
                        boolean seen = !(face == Direction.DOWN && pos.getY() == min.getY()) && controller.partAt(min, max, pos.relative(face)) == null;
                        helper.assertValueEqual(lit.contains(new Face(pos.immutable(), face)), shines && seen,
                                what + ": light on the " + face + " of the " + part + " at " + pos.subtract(at));
                    }
                }
            }
        }
        helper.succeed();
    }

    /** Which way a light on a face looks: along the one axis it has no width in, away from the whole number it lies beside. */
    private static Vector3f normal(Quad quad) {
        for (int axis = 0; axis < 3; axis++) {
            float first = quad.corners()[0].get(axis);
            boolean flat = true;
            for (Vector3f corner : quad.corners()) {
                flat &= Math.abs(corner.get(axis) - first) < 1.0E-4F;
            }
            float off = first - Math.round(first);
            if (flat && Math.abs(Math.abs(off) - LIFT) < 1.0E-3F) {
                return new Vector3f().setComponent(axis, Math.signum(off));
            }
        }
        return null;
    }

    /**
     * The light goes through the tube and through nothing else, without a jump and once round, from the middle of the detector and right across
     * the ring. Where the tube goes in steps it runs through the middle of them and does not swing with every bend.
     */
    @GameTest(template = EMPTY)
    public static void theLightStaysInTheTubeAndLeavesTheDetector(GameTestHelper helper) {
        for (int stop = MIN_STOP; stop <= MAX_STOP; stop++) {
            PlantShape shape = PlantShape.ring(stop);
            RingLight ring = RingLight.of(stop);
            String what = "the ring " + shape.across() + " blocks across";
            helper.assertTrue(ring.at(0).distance(CollisionLight.middle(shape.across())) < 1.0E-3F, what + " starts in the detector, not at " + ring.at(0));
            helper.assertTrue(shape.partAt(shape.across() / 2, 2, 1) == Part.DETECTOR, "the detector is above the middle of its box");
            Set<BlockPos> passed = new HashSet<>();
            double step = 0.05;
            double turned = 0;
            for (double place = 0; place < ring.round(); place += step) {
                Vector3f one = ring.at(place);
                BlockPos block = BlockPos.containing(new Vec3(one));
                Part part = shape.partAt(block.getX(), block.getY(), block.getZ());
                helper.assertTrue(part == Part.TUBE || part == Part.INSIDE, what + ": after " + place + " blocks the light is in " + part + " at " + one);
                passed.add(block);
                Vector3f way = ring.at(place + step).sub(one);
                helper.assertTrue(way.length() > 0.9 * step && way.length() < 1.1 * step, what + ": the light goes " + way.length() + " in a step of " + step + " at " + one);
                turned += Math.toDegrees(way.angle(ring.at(place + 2 * step).sub(ring.at(place + step))));
            }
            helper.assertTrue(turned < 400, what + ": the light turns by " + turned + " degrees on its way round and not by one circle");
            Vector3f across = ring.at(ring.round() / 2);
            helper.assertTrue(Math.abs(across.x - shape.across() / 2.0F) < 1.0E-2F && across.z > shape.deep() - 2, what + ": half its way is at " + across);
            long tube = BlockPos.betweenClosedStream(0, 1, 0, shape.across() - 1, 1, shape.deep() - 1)
                    .filter(pos -> shape.partAt(pos.getX(), 1, pos.getZ()) == Part.TUBE).count();
            helper.assertValueEqual((long) passed.size(), tube + 1, what + ": blocks passed, the inside of the detector's box among them");
        }
        helper.succeed();
    }

    // ------------------------------------------------------------------ a ride, from rest into the collision

    /** What a ring says of one particle: so many ticks to the speed it is let in at, and so many from there to the collision. */
    private static final class Ride {
        private final RingLight ring;
        private final BeamShow show;
        private final double round;
        private final double top;
        private final int climb;
        private final int way;
        private int tick;

        private Ride(int stop, int beam, int climb, int way) {
            ring = RingLight.of(stop);
            round = ring.round();
            show = new BeamShow(round);
            top = BeamSpeed.ofLight(beam);
            this.climb = climb;
            this.way = way;
        }

        /** Every ring with every speed it can let a particle in at, for the shortest batch with a ride, what upgrades and rings make of the recipes, and a cold ring. */
        private static List<Ride> all() {
            List<Ride> rides = new ArrayList<>();
            for (int stop = MIN_STOP; stop <= MAX_STOP; stop++) {
                for (int beam = MIN_STOP; beam <= stop; beam++) {
                    for (int ticks : new int[]{ParticleColliderBlockEntity.RIDE_TICKS, 57, 100, 133, 400, 1200}) {
                        rides.add(new Ride(stop, ParticleColliderBlockEntity.topAt(beam), ticks / 2, ticks - ticks / 2));
                    }
                    rides.add(new Ride(stop, ParticleColliderBlockEntity.topAt(beam), 1200, 400));
                }
            }
            return rides;
        }

        private double speed(int ticks) {
            return ticks < 0 ? 0 : top * Math.min(1, ticks / (double) climb);
        }

        private BeamNews news(BeamNews.What what) {
            int in = WorkSound.BEAT_TICKS;
            while (in > 1 && speed(tick + in - 1) == speed(tick + WorkSound.BEAT_TICKS)) {
                in--;
            }
            return new BeamNews((float) speed(tick), (float) speed(tick + WorkSound.BEAT_TICKS), in, tick >= climb, climb + way - tick, what);
        }

        /** What is said in this tick, and the tick. */
        private void step() {
            if (tick == climb + way) {
                show.hear(news(BeamNews.What.COLLISION), () -> 1F);
            } else if (tick % WorkSound.BEAT_TICKS == 0) {
                show.hear(news(BeamNews.What.NOTHING), () -> 1F);
            }
            if (tick == climb) {
                show.hear(news(BeamNews.What.INSERTION), () -> 1F);
            }
            show.tick();
            tick++;
        }

        /** The brightest place of the tube less its darkest, without the insertion's wave. */
        private double contrast(Moment now) {
            double darkest = 1;
            double brightest = 0;
            for (double place = 0; place < round; place += 0.5) {
                double bright = now.light() * BeamLight.tube(place, now);
                darkest = Math.min(darkest, bright);
                brightest = Math.max(brightest, bright);
            }
            return brightest - darkest;
        }

        @Override
        public String toString() {
            return "a ring of " + Math.round(round) + " blocks, " + climb + " ticks to " + BeamSpeed.thousandths(top) + " thousandths and " + way + " to the collision";
        }
    }

    /** From here on a moving light is told from the ring, by the brightness of a place from 0 to 1. */
    private static final double TOLD_APART = 0.3;

    /**
     */
    @GameTest(template = EMPTY)
    public static void oneLightRacesInTheTube(GameTestHelper helper) {
        int looked = 0;
        int underTheBox = 0;
        for (Ride ride : Ride.all()) {
            for (int tick = 0; tick < ride.climb + ride.way; tick++) {
                ride.step();
                Moment now = ride.show.at(0.5F);
                if (tick % 7 != 0 || ride.contrast(now) < TOLD_APART) {
                    continue;
                }
                looked++;
                String when = " after " + tick + " ticks in " + ride;
                int tube = lights(ride.round, place -> BeamLight.tube(place, now));
                int magnets = lights(ride.round, place -> BeamLight.magnet(place, now));
                helper.assertTrue(tube == 1, tube + " lights are in the tube" + when);
                helper.assertTrue(magnets == 1, magnets + " places of the ring have lit magnets" + when);
                Quads quads = new Quads();
                Vector3f head = ride.ring.at(now.phase());
                ride.ring.write(quads, new Vector3f(head).add(0.1F, 12, 0.1F), now, LIFT);
                Map<Vector3f, Integer> middles = new HashMap<>();
                for (Quad quad : quads.all) {
                    // Of a round light a quad has the middle and three places on its edge, and of nothing else.
                    Vector3f[] at = quad.corners();
                    float wide = at[0].distance(at[1]);
                    if (quad.alphas()[0] > 0 && quad.alphas()[1] + quad.alphas()[2] + quad.alphas()[3] == 0
                            && Math.abs(at[0].distance(at[2]) - wide) < 0.01F * wide && Math.abs(at[0].distance(at[3]) - wide) < 0.01F * wide) {
                        middles.merge(at[0], 1, Integer::sum);
                    }
                }
                // A whole one is eight quads and more.
                middles.values().removeIf(pieces -> pieces < 8);
                int heads = middles.size();
                // Its edge is up to 3.1 blocks from its middle, and the box as wide as three.
                boolean under = head.distance(ride.ring.at(0)) < 1.5 * Math.sqrt(2) + 3.1;
                underTheBox += under ? 1 : 0;
                helper.assertTrue(heads == 1 || under && heads == 0, heads + " round lights are seen" + when);
            }
        }
        helper.assertTrue(looked > 500 && underTheBox < looked / 3, "looked at " + looked + " moments, and in " + underTheBox + " the light is under the box");
        helper.succeed();
    }

    /** How many places on the way round are brighter than half between the darkest and the brightest, each as far as it goes. */
    private static int lights(double round, DoubleUnaryOperator bright) {
        int steps = (int) (round * 8);
        double[] at = new double[steps];
        double darkest = 1;
        double brightest = 0;
        for (int step = 0; step < steps; step++) {
            at[step] = bright.applyAsDouble(step * round / steps);
            darkest = Math.min(darkest, at[step]);
            brightest = Math.max(brightest, at[step]);
        }
        double half = (darkest + brightest) / 2;
        int lights = 0;
        for (int step = 0; step < steps; step++) {
            lights += at[step] > half && at[Math.floorMod(step - 1, steps)] <= half ? 1 : 0;
        }
        return lights;
    }

    /**
     * Inserting the other element makes the light faster: by a quarter and more within half a second,
     * eased and never a jump in place, neither by the insertion nor by any news.
     */
    @GameTest(template = EMPTY)
    public static void fromTheInsertionOnTheLightIsQuicker(GameTestHelper helper) {
        for (Ride ride : Ride.all()) {
            double before = 0;
            double pace = 0;
            for (int tick = 0; tick < ride.climb + ride.way; tick++) {
                double left = ride.show.at(1).phase();
                ride.step();
                String when = " after " + tick + " ticks in " + ride;
                helper.assertTrue(apart(left, ride.show.at(0).phase(), ride.round) < 1.0E-3, "the light jumps from " + left + " to " + ride.show.at(0).phase() + when);
                double now = ride.show.at(1).pace();
                double went = ride.show.at(1).phase() - ride.show.at(0).phase();
                helper.assertTrue(Math.abs(Mth.positiveModulo(went, ride.round) - now) < 1.0E-3, "the light goes " + went + " blocks at a pace of " + now + when);
                helper.assertTrue(now >= pace - 1.0E-6, "the light gets slower, from " + pace + " to " + now + when);
                helper.assertTrue(now - pace < 0.12 * BeamLight.fastest(ride.round), "the light goes " + pace + " blocks a tick and then " + now + when);
                pace = now;
                if (tick == ride.climb - 1) {
                    before = now;
                } else if (tick == ride.climb + Math.min(10, ride.way / 3)) {
                    double quicker = now / before;
                    helper.assertTrue(quicker > 1.25, "after the insertion the light is " + quicker + " times as fast as before it" + when);
                    // Without a batch so short that it is a band by then.
                    helper.assertTrue(ride.way < 200 || quicker < 1.5, "a bit quicker is not " + quicker + " times" + when);
                }
            }
        }
        helper.succeed();
    }

    private static double apart(double one, double other, double round) {
        double off = Mth.positiveModulo(one - other, round);
        return Math.min(off, round - off);
    }

    /**
     * The light is seen moving around for a good while before it shines everywhere: for about two thirds
     * of the way from rest to the collision and more, however long that is, and it is a band before it
     * gets there.
     */
    @GameTest(template = EMPTY)
    public static void theLightIsSeenMovingForMostOfItsWay(GameTestHelper helper) {
        for (Ride ride : Ride.all()) {
            int all = ride.climb + ride.way;
            int last = 0;
            int closed = 0;
            for (int tick = 0; tick < all; tick++) {
                ride.step();
                Moment now = ride.show.at(0);
                if (ride.contrast(now) >= TOLD_APART) {
                    helper.assertTrue(tick - last <= 1 + all / 50 || last == 0, "the light is gone from tick " + last + " to " + tick + " in " + ride);
                    last = tick;
                }
                closed += now.closed() ? 1 : 0;
            }
            // The way up of a cold ring is as long as it is, and so is what comes after it.
            helper.assertTrue(last >= ride.climb + 0.3 * ride.way, "a moving light is seen for " + last + " of " + all + " ticks in " + ride);
            helper.assertTrue(closed >= 0.1 * ride.way && closed <= 0.6 * ride.way, "the ring is one band for " + closed + " of " + all + " ticks in " + ride);
        }
        helper.succeed();
    }

    /**
     * No spot of a ring lights up more than three times in any second, which is the most that is held to be safe: over a whole ride with its insertion, the next one
     * from rest and a ring that runs down after it. A tenth of all its light and more is a flash; the hit itself is {@link BeamLight.Flashes}'.
     */
    @GameTest(template = EMPTY)
    public static void noSpotLightsUpMoreThanThreeTimesASecond(GameTestHelper helper) {
        int[] most = new int[2];
        for (Ride ride : Ride.all()) {
            int lot = ride.climb + ride.way;
            int all = 2 * lot + 1;
            int spots = 12;
            Flicker[][] flicker = new Flicker[2][spots];
            for (int spot = 0; spot < spots; spot++) {
                flicker[0][spot] = new Flicker();
                flicker[1][spot] = new Flicker();
            }
            int parts = 4;
            for (int tick = 0; tick < all + 300; tick++) {
                if (tick <= all) {
                    // The next particle is at rest right after the hit, and its hum begins anew.
                    ride.tick = tick == lot + 1 ? 0 : ride.tick;
                    ride.step();
                } else {
                    if ((tick - all) % WorkSound.BEAT_TICKS == 1) {
                        // Nothing more to collide: it slows down over 240 ticks.
                        int fallen = tick - all;
                        ride.show.hear(new BeamNews((float) ride.top * Math.max(0, 1 - fallen / 240F), (float) ride.top * Math.max(0, 1 - (fallen + 40) / 240F),
                                WorkSound.BEAT_TICKS, false, 0, BeamNews.What.NOTHING), () -> 1F);
                    }
                    ride.show.tick();
                }
                for (int part = 0; part < parts; part++) {
                    Moment now = ride.show.at(part / (float) parts);
                    for (int spot = 0; spot < spots; spot++) {
                        double place = (spot + 0.5) * ride.round / spots;
                        for (int kind = 0; kind < 2; kind++) {
                            int flashes = flicker[kind][spot].next(tick + part / (double) parts, kind == 0 ? RingLight.tube(place, now) : RingLight.magnet(place, now));
                            most[kind] = Math.max(most[kind], flashes);
                            helper.assertTrue(flashes <= 3, (kind == 0 ? "the tube" : "a magnet") + " " + place + " blocks from the detector lights up " + flashes
                                    + " times in a second, " + tick + " ticks into " + ride);
                        }
                    }
                }
            }
        }
        ActualGenerators.LOGGER.info("[light] flashes at most in a second: {} at a spot of the tube, {} of a magnet", most[0], most[1]);
        helper.assertTrue(most[0] >= 2 && most[1] >= 2, "the rig: a light that passes is a flash, and " + most[0] + " and " + most[1] + " were counted");
        helper.succeed();
    }

    /**
     * A ring that is held after the insertion, by a signal or for want of power, opens into the one light again, which slows down; let go it becomes a band
     * once more. Nothing of it jumps and no spot flashes too often, whenever it is held.
     */
    @GameTest(template = EMPTY)
    public static void aHeldRingOpensIntoOneLightAgain(GameTestHelper helper) {
        int held = 200;
        for (int stop = MIN_STOP; stop <= MAX_STOP; stop++) {
            for (int way : new int[]{60, 200, 600}) {
                for (double at : new double[]{0.1, 0.35, 0.8}) {
                    Ride ride = new Ride(stop, ParticleColliderBlockEntity.topAt(stop), way, way);
                    Flicker[] flicker = new Flicker[12];
                    for (int spot = 0; spot < flicker.length; spot++) {
                        flicker[spot] = new Flicker();
                    }
                    int from = way + (int) (at * way);
                    int beats = 0;
                    double most = 0;
                    int closes = -1;
                    float darkest = 0;
                    for (int tick = 0; tick < from + 2 * held + 100; tick++) {
                        String when = " after " + tick + " ticks, held after " + from + " in " + ride;
                        if (tick < from) {
                            ride.step();
                        } else {
                            // It loses a fifth of its speed a second and gets it back as fast; the batch waits all the while.
                            int now = tick - from;
                            if (now % WorkSound.BEAT_TICKS == 0) {
                                beats++;
                                ride.show.hear(new BeamNews((float) heldAt(now, held, ride.top), (float) heldAt(now + WorkSound.BEAT_TICKS, held, ride.top),
                                        WorkSound.BEAT_TICKS, true, way - (int) (at * way), BeamNews.What.NOTHING), () -> 1F);
                            }
                            ride.show.tick();
                        }
                        float before = darkest;
                        darkest = 1;
                        for (double place = 0; place < ride.round; place += 0.5) {
                            darkest = Math.min(darkest, RingLight.tube(place, ride.show.at(1)));
                        }
                        helper.assertTrue(tick < from || Math.abs(darkest - before) < 0.25F, "the darkest place goes from " + before + " to " + darkest + " in a tick" + when);
                        if (tick >= from && tick < from + 2 * held) {
                            most = Math.max(most, ride.contrast(ride.show.at(1)));
                        } else if (tick >= from && ride.show.at(1).closed() && closes < 0) {
                            closes = tick;
                        }
                        for (int part = 0; part < 4; part++) {
                            Moment now = ride.show.at(part / 4F);
                            for (int spot = 0; spot < flicker.length; spot++) {
                                int flashes = flicker[spot].next(tick + part / 4.0, RingLight.tube((spot + 0.5) * ride.round / flicker.length, now));
                                helper.assertTrue(flashes <= 3, "spot " + spot + " lights up " + flashes + " times in a second" + when);
                            }
                        }
                    }
                    helper.assertTrue(most > 0.8, "a held ring stays a band, by " + most + " from its darkest place to its brightest, held after " + from + " in " + ride);
                    helper.assertTrue(at < 0.8 || closes > 0, "let go it gets to be no band again, held after " + from + " in " + ride);
                    helper.assertTrue(beats > 5, "the rig: it is told of it " + beats + " times");
                }
            }
        }
        helper.succeed();
    }

    private static double heldAt(int ticks, int held, double top) {
        double lost = Math.min(ticks, Math.max(0, 2 * held - ticks)) / 240.0;
        return top * (1 - Math.min(1, lost));
    }

    /** Counts how often a light gets a tenth of all there is brighter after it got as much darker. */
    private static final class Flicker {
        private final ArrayDeque<Double> flashes = new ArrayDeque<>();
        private double end;
        private boolean rising;

        private int next(double tick, double bright) {
            if (rising ? bright > end : bright < end) {
                end = bright;
            } else if (Math.abs(bright - end) >= 0.1) {
                rising = !rising;
                end = bright;
                if (rising) {
                    flashes.add(tick);
                }
            }
            while (!flashes.isEmpty() && flashes.peek() <= tick - 20) {
                flashes.poll();
            }
            return flashes.size();
        }
    }

    /**
     * On its way into the collision the light leaves more and more of itself behind, until what it left goes all the way round: at first it is one light on a dark
     * ring, at last no place is darker than the next, and between them no spot gets brighter but when the light comes by.
     */
    @GameTest(template = EMPTY)
    public static void theFasterTheNearerToOneBandOfLight(GameTestHelper helper) {
        for (int stop = MIN_STOP; stop <= MAX_STOP; stop++) {
            RingLight ring = RingLight.of(stop);
            double round = ring.round();
            for (double lays : new double[]{0.02, 0.1, 0.4}) {
                float before = 0;
                for (int part = 0; part <= 100; part++) {
                    Moment now = lit(ring, round / 4, 3, part / 100.0, lays);
                    float darkest = 1;
                    float brightest = 0;
                    float step = 0;
                    for (double place = 0; place < round; place += 0.25) {
                        float tube = BeamLight.tube(place, now);
                        float magnet = BeamLight.magnet(place, now);
                        helper.assertTrue(tube >= 0 && tube <= 1 && magnet >= 0 && magnet <= 1, "brightness of " + tube + " and " + magnet);
                        darkest = Math.min(darkest, tube);
                        brightest = Math.max(brightest, tube);
                        step = Math.max(step, Math.abs(tube - BeamLight.tube(place + 0.25, now)));
                    }
                    String what = "after " + part + " hundredths of the way from the insertion on a way round of " + round;
                    helper.assertTrue(darkest >= before - 1.0E-3, what + " it is less of a band than before, " + darkest + " after " + before);
                    before = darkest;
                    if (now.closed()) {
                        helper.assertTrue(step < 0.01F && brightest - darkest < 0.15F, what + " the band goes from " + darkest + " to " + brightest + ", by " + step
                                + " in a quarter of a block");
                    } else if (part == 0) {
                        helper.assertTrue(darkest < 0.01F && brightest > 0.8F, what + " one light is seen: " + darkest + " to " + brightest);
                    }
                }
                helper.assertTrue(closed(ring).closed() && before > 0.75, "the ring of " + round + " blocks gets to be one band, not " + before);
                // One spot, from one pass of the light to the next: what it left there stays or fades.
                double place = round / 2;
                float last = 1;
                for (int part = 1; part < 100; part++) {
                    double gone = part / 100.0;
                    float bright = BeamLight.tube(place, lit(ring, place + gone * (round - 1), 3, 0.1 + gone * lays, lays));
                    helper.assertTrue(bright < last + 0.02, "with " + lays + " of the way a round a spot gets brighter by itself, from " + last + " to " + bright + ", " + part
                            + " hundredths of a round after the light came by");
                    last = Math.min(last, bright);
                }
            }
        }
        helper.assertTrue(BeamLight.strength(0) == 0, "nothing is seen of a particle at rest");
        helper.succeed();
    }

    // ------------------------------------------------------------------ what an eye sees of the line

    /**
     */
    @GameTest(template = EMPTY)
    public static void theBandIsEven(GameTestHelper helper) {
        for (int stop = MIN_STOP; stop <= MAX_STOP; stop++) {
            PlantShape shape = PlantShape.ring(stop);
            RingLight ring = RingLight.of(stop);
            float middle = shape.across() / 2F;
            Map<String, Vector3f> eyes = new TreeMap<>(Map.of("above", new Vector3f(middle, 1.2F * shape.deep(), shape.deep() / 2F),
                    "a hill", new Vector3f(middle + 4, 7, -7), "the middle", new Vector3f(middle - 1, 1.62F, middle - 1),
                    "the ground before it", new Vector3f(middle + 2.5F, 1.62F, -6), "forty blocks off", new Vector3f(middle + 14, 9, -38)));
            eyes.forEach((from, eye) -> {
                Quads quads = new Quads();
                ring.write(quads, eye, closed(ring), LIFT);
                double step = 0.1;
                double largest = 0;
                double where = 0;
                double darkest = 1;
                double brightest = 0;
                int looked = 0;
                int hidden = 0;
                double last = Double.NaN;
                // Beside the joints and never right on one, where a look may meet both pieces or neither.
                for (double place = 0.0317; place < ring.round(); place += step) {
                    double bright = seen(shape, ring, quads.all, eye, place);
                    if (!Double.isNaN(bright)) {
                        looked++;
                        darkest = Math.min(darkest, bright);
                        brightest = Math.max(brightest, bright);
                        if (!Double.isNaN(last) && Math.abs(bright - last) > largest) {
                            largest = Math.abs(bright - last);
                            where = place;
                        }
                    } else if (inTheBox(shape, first(shape, eye, new Vector3f(ring.at(place)).sub(eye).normalize(), eye.distance(ring.at(place))).block())) {
                        hidden++;
                    }
                    last = bright;
                }
                String what = "from " + from + " the band of the ring " + shape.across() + " blocks across";
                ActualGenerators.LOGGER.info("[light] {}: {} to {}, by {} at most in a tenth of a block, {} looks and {} at the detector's box", what, darkest, brightest, largest, looked, hidden);
                helper.assertTrue(looked + hidden > 5 / step && looked > 2 / step, what + " is looked at in " + looked + " places only, and the detector's box hides " + hidden);
                helper.assertTrue(largest < 0.05, what + " is brighter by " + largest + " from one place to the next, " + where + " blocks from the detector");
                helper.assertTrue(darkest > 0.8 * brightest, what + " goes from " + darkest + " to " + brightest);
            });
        }
        helper.succeed();
    }

    /**
     * How bright the line is at a place, seen from there: every light on the look to it that no block hides, laid over each other as they are drawn. No number where
     * the look goes along the line more than across it, or where the detector's box or another part of the ring stands before it.
     */
    private static double seen(PlantShape shape, RingLight ring, List<Quad> quads, Vector3f eye, double place) {
        Vector3f at = ring.at(place);
        Vector3f look = new Vector3f(at).sub(eye);
        float far = look.length();
        look.div(far);
        Vector3f along = ring.at(place + 0.1).sub(ring.at(place - 0.1)).normalize();
        if (new Vector3f(look).cross(along).length() < 0.6F) {
            return Double.NaN;
        }
        Met met = first(shape, eye, look, far);
        float open = met.far();
        if (inTheBox(shape, met.block()) || far - open > 7) {
            return Double.NaN;
        }
        double bright = 0;
        for (Quad quad : quads) {
            for (int[] half : new int[][]{{0, 1, 2}, {2, 3, 0}}) {
                double[] hit = hit(quad, half, eye, look);
                if (hit != null && hit[0] < open) {
                    bright += hit[1] * (hit[2] - bright);
                    break;
                }
            }
        }
        return bright;
    }

    /** How far off a look meets one half of a quad, and its strength and brightness there; null if it does not. */
    private static double[] hit(Quad quad, int[] half, Vector3f eye, Vector3f look) {
        Vector3f a = quad.corners()[half[0]];
        Vector3f one = new Vector3f(quad.corners()[half[1]]).sub(a);
        Vector3f other = new Vector3f(quad.corners()[half[2]]).sub(a);
        Vector3f across = new Vector3f(look).cross(other);
        float size = one.dot(across);
        if (Math.abs(size) < 1.0E-7F) {
            return null;
        }
        Vector3f from = new Vector3f(eye).sub(a);
        float u = from.dot(across) / size;
        Vector3f turned = from.cross(one);
        float v = look.dot(turned) / size;
        float far = other.dot(turned) / size;
        if (u < 0 || v < 0 || u + v > 1 || far <= 0) {
            return null;
        }
        float w = 1 - u - v;
        return new double[]{far, w * quad.alphas()[half[0]] + u * quad.alphas()[half[1]] + v * quad.alphas()[half[2]],
                w * quad.lumas()[half[0]] + u * quad.lumas()[half[1]] + v * quad.lumas()[half[2]]};
    }

    /**
     */
    @GameTest(template = EMPTY)
    public static void theDetectorsBoxStandsBeforeTheLight(GameTestHelper helper) {
        int behind = 0;
        int beside = 0;
        int overArches = 0;
        int ontoTheBox = 0;
        int whereItGoesIn = 0;
        for (int stop = MIN_STOP; stop <= MAX_STOP; stop++) {
            PlantShape shape = PlantShape.ring(stop);
            RingLight ring = RingLight.of(stop);
            for (BlockPos pos : BlockPos.betweenClosed(shape.across() / 2 - 1, 0, 0, shape.across() / 2 + 1, 2, 2)) {
                helper.assertTrue(shape.partAt(pos.getX(), pos.getY(), pos.getZ()) != null, "the box is whole, and has nothing at " + pos);
            }
            for (Vector3f eye : eyes(shape)) {
                String from = "seen from " + eye + " on the ring " + shape.across() + " blocks across, ";
                List<Quad> band = inTheAir(helper, ring, eye, closed(ring));
                for (double place = 0.0317; place < ring.round(); place += place < 8 || place > ring.round() - 8 ? 0.05 : 0.4) {
                    Vector3f at = ring.at(place);
                    float far = at.distance(eye);
                    Vector3f look = new Vector3f(at).sub(eye).div(far);
                    Met met = first(shape, eye, look, far);
                    Boolean box = theBoxIsMet(shape, eye, at, far);
                    if (box == null) {
                        continue;
                    }
                    if (box) {
                        behind++;
                        float bright = strength(band, eye, look, Float.MAX_VALUE);
                        helper.assertTrue(bright < NOTHING || lightBefore(ring, -1, eye, look, met.far()), from + "the band is drawn " + bright
                                + " strong before the detector's box, and is behind it " + place + " blocks from its middle");
                        continue;
                    }
                    Vector3f along = ring.at(place + 0.1).sub(ring.at(place - 0.1)).normalize();
                    // Of a block that is far before its place, or right before the eye, the light does not get out.
                    if (look.cross(along, new Vector3f()).length() < 0.6F || far - met.far() > 2.5F || met.far() < 0.45F * far) {
                        continue;
                    }
                    beside++;
                    boolean arch = met.block() != null && shape.partAt(met.block().getX(), met.block().getY(), met.block().getZ()) == Part.MAGNET;
                    overArches += arch && at.distance(ring.at(0)) < 6 ? 1 : 0;
                    float bright = strength(band, eye, look, met.far());
                    helper.assertTrue(bright > 0.6F, from + "the band is " + bright + " strong " + place + " blocks from the middle of the detector" + (arch ? ", over an arch" : "")
                            + ", and the box is not before it");
                }
                // Where the band goes into a side of the box its glow has gone out, and does not end in a line on it. The smallest ring bends before that already.
                for (int side = -1; stop > MIN_STOP && side <= 1; side += 2) {
                    Vector3f into = ring.at(0).add(side * 1.5F, 0, 0);
                    Vector3f across = new Vector3f(eye).sub(into).cross(1, 0, 0).normalize();
                    for (float off : new float[]{-1, -0.6F, 0.6F, 1}) {
                        Vector3f spot = new Vector3f(into).fma(off, across);
                        if (!Boolean.TRUE.equals(theBoxIsMet(shape, eye, spot, spot.distance(eye) + 1))) {
                            continue;
                        }
                        Vector3f look = spot.add(side * 0.02F, 0, 0).sub(eye).normalize();
                        if (first(shape, eye, look, 1000).block() != null && side * (eye.x - into.x) > 0.5F) {
                            whereItGoesIn++;
                            float bright = strength(band, eye, look, Float.MAX_VALUE);
                            helper.assertTrue(bright < 0.08F, from + "the glow is still " + bright + " strong where the band goes into the box, " + off + " blocks from its middle");
                        }
                    }
                }
                // Every look onto the box, whatever is lit.
                for (double phase : new double[]{-1, 0, 1.2, 2.3, 4, ring.round() - 1.9, ring.round() - 3.2, ring.round() / 2}) {
                    List<Quad> light = phase < 0 ? band : inTheAir(helper, ring, eye, lit(ring, phase, BeamLight.fastest(ring.round()) / 2, phase > 3 ? 0 : -1, 0.1));
                    for (Vector3f spot : onTheBox(shape, eye)) {
                        float far = spot.distance(eye);
                        if (!Boolean.TRUE.equals(theBoxIsMet(shape, eye, spot, far + 0.05F))) {
                            continue;
                        }
                        ontoTheBox++;
                        Vector3f look = new Vector3f(spot).sub(eye).div(far);
                        float bright = strength(light, eye, look, Float.MAX_VALUE);
                        helper.assertTrue(bright < NOTHING || lightBefore(ring, phase, eye, look, far), from + "the detector's box is lit " + bright + " strong at " + spot
                                + (phase < 0 ? " by the band" : " by the light " + phase + " blocks from its middle") + ", and none of it is before the box there");
                    }
                }
            }
        }
        ActualGenerators.LOGGER.info("[light] looks at the line behind the box {}, beside it {}, over an arch next to it {}, onto the box {}, where it goes in {}",
                behind, beside, overArches, ontoTheBox, whereItGoesIn);
        helper.assertTrue(behind > 1000 && beside > 1000 && overArches > 1000 && ontoTheBox > 1000 && whereItGoesIn >= 20, "the rig: " + behind + " looks behind the box, " + beside + " beside it, "
                + overArches + " over an arch next to it, " + ontoTheBox + " onto it and " + whereItGoesIn + " where the band goes in");
        helper.succeed();
    }

    /** Less than one step of a colour on the screen. */
    private static final float NOTHING = 0.004F;

    /** Every way round the ring and the box, from the ground, a hill and high up; right at the box, and from inside the ring. None in a block. */
    private static List<Vector3f> eyes(PlantShape shape) {
        float middle = shape.across() / 2F;
        List<Vector3f> eyes = new ArrayList<>();
        for (float high : new float[]{1.62F, 5, 14}) {
            for (int turn = 0; turn < 360; turn += 24) {
                float x = Mth.sin((turn + 5) * Mth.DEG_TO_RAD);
                float z = Mth.cos((turn + 5) * Mth.DEG_TO_RAD);
                eyes.add(new Vector3f(middle + 5 * x, high, 1.5F + 5 * z));
                eyes.add(new Vector3f(middle + (middle + 7) * x, high, middle + (middle + 7) * z));
            }
        }
        // As near as a player's eye comes to a wall, over the box and under its top, and where one face of it is seen from its edge.
        for (Vector3f near : new Vector3f[]{new Vector3f(0, 1.62F, -0.3F), new Vector3f(1.2F, 2.7F, -0.3F), new Vector3f(-1.8F, 1.62F, -0.3F), new Vector3f(1.51F, 1.62F, -4),
                new Vector3f(1.8F, 2.8F, 2.2F), new Vector3f(0.4F, 1.62F, 3.3F), new Vector3f(4, 1.62F, 8), new Vector3f(-2.3F, 2.2F, 5.5F), new Vector3f(2.6F, 4, -0.5F), new Vector3f(-2.6F, 4.5F, 3), new Vector3f(2.2F, 5, 1.6F), new Vector3f(-2.3F, 1.7F, -2.5F), new Vector3f(0.3F, 4.62F, 1.2F), new Vector3f(1.4F, 3.3F, 0.2F), new Vector3f(-3, 4.62F, 1.5F),
                new Vector3f(0, 3.01F, -3)}) {
            eyes.add(near.add(middle, 0, 0));
        }
        eyes.removeIf(eye -> shape.partAt(Mth.floor(eye.x), Mth.floor(eye.y), Mth.floor(eye.z)) != null);
        return eyes;
    }

    /** What is drawn in the air before the blocks, and not on their faces. */
    private static List<Quad> inTheAir(GameTestHelper helper, RingLight ring, Vector3f eye, Moment moment) {
        Quads faces = new Quads();
        ring.faces(faces, moment, LIFT);
        Quads all = new Quads();
        ring.write(all, eye, moment, LIFT);
        helper.assertTrue(all.wrong.isEmpty() && all.corners.isEmpty(), "seen from " + eye + " at " + moment + ": " + all.wrong);
        return all.all.subList(faces.all.size(), all.all.size());
    }

    /**
     * Whether light may be seen on a look before it meets the box: a place of the line, or the head of the light at {@code phase} blocks, is as near as its glow
     * is wide and is met sooner.
     */
    private static boolean lightBefore(RingLight ring, double phase, Vector3f eye, Vector3f look, float met) {
        if (phase >= 0 && before(ring.at(phase), 3.1F, eye, look, met)) {
            return true;
        }
        for (double place = 0; place < ring.round(); place += 0.2) {
            if (before(ring.at(place), 1.65F, eye, look, met)) {
                return true;
            }
        }
        return false;
    }

    private static boolean before(Vector3f light, float wide, Vector3f eye, Vector3f look, float met) {
        Vector3f there = light.sub(eye);
        float far = there.lengthSquared();
        float passed = there.dot(look);
        // It lies in the plane through the place that looks to the eye, and that is met here, but for the bend between two cuts of it.
        return passed > 0 && there.fma(-passed, look).length() < wide && far / passed < met + 0.15F;
    }

    /** How much of what is behind it a light covers on a look, up to so far from the eye. */
    private static float strength(List<Quad> quads, Vector3f eye, Vector3f look, float until) {
        float left = 1;
        for (Quad quad : quads) {
            if (!quad.near(eye, look)) {
                continue;
            }
            for (int[] half : new int[][]{{0, 1, 2}, {2, 3, 0}}) {
                double[] hit = hit(quad, half, eye, look);
                if (hit != null && hit[0] < until) {
                    left *= 1 - (float) hit[1];
                    break;
                }
            }
        }
        return 1 - left;
    }

    /** The first block of a ring on a look and how far off it is met; none, and as far as was looked, where nothing stands before that. */
    private record Met(BlockPos block, float far) {
    }

    private static Met first(PlantShape shape, Vector3f eye, Vector3f look, float far) {
        float off = 0;
        while (off < far) {
            BlockPos block = BlockPos.containing(new Vec3(new Vector3f(eye).fma(off + 1.0E-4F, look)));
            if (shape.partAt(block.getX(), block.getY(), block.getZ()) != null) {
                return new Met(block, off);
            }
            float next = Float.MAX_VALUE;
            for (int axis = 0; axis < 3; axis++) {
                float way = look.get(axis);
                int wall = block.get(Direction.Axis.VALUES[axis]) + (way > 0 ? 1 : 0);
                next = way == 0 ? next : Math.min(next, (wall - eye.get(axis)) / way);
            }
            off = Math.max(next, off + 1.0E-4F);
        }
        return new Met(null, far);
    }

    /** Whether the box of the detector is the first thing on the look to a place; null where a look a hair beside it meets something else. */
    private static Boolean theBoxIsMet(PlantShape shape, Vector3f eye, Vector3f at, float far) {
        Vector3f side = new Vector3f(at).sub(eye).cross(0.31F, 0.95F, 0.07F).normalize(0.03F);
        Vector3f up = new Vector3f(at).sub(eye).cross(side).normalize(0.03F);
        Boolean all = null;
        for (Vector3f off : new Vector3f[]{new Vector3f(), side, up, new Vector3f(side).negate(), new Vector3f(up).negate()}) {
            BlockPos block = first(shape, eye, new Vector3f(at).add(off).sub(eye).normalize(), far).block();
            boolean box = inTheBox(shape, block);
            if (all != null && all != box) {
                return null;
            }
            all = box;
        }
        return all;
    }

    private static boolean inTheBox(PlantShape shape, BlockPos block) {
        return block != null && Math.abs(block.getX() - shape.across() / 2) <= 1 && block.getZ() <= 2;
    }

    /** Places on the faces of the box that look to the eye, up to a twentieth of a block from their edges. */
    private static List<Vector3f> onTheBox(PlantShape shape, Vector3f eye) {
        Vector3f min = new Vector3f(shape.across() / 2F - 1.5F, 0, 0);
        List<Vector3f> spots = new ArrayList<>();
        for (int axis = 0; axis < 3; axis++) {
            float off = eye.get(axis) - min.get(axis);
            for (int spot = 0; (off < 0 || off > 3) && spot < 81; spot++) {
                spots.add(new Vector3f(min).add(new Vector3f().setComponent(axis, off < 0 ? 0 : 3).setComponent((axis + 1) % 3, 0.05F + 2.9F * (spot % 9) / 8)
                        .setComponent((axis + 2) % 3, 0.05F + 2.9F * (spot / 9) / 8)));
            }
        }
        return spots;
    }

    /** A ring at rest is dark; one whose beam falls is seen to slow down and goes out with it; one nothing is heard of goes out too. */
    @GameTest(template = EMPTY)
    public static void aRingIsLitAsLongAsItRuns(GameTestHelper helper) {
        BeamShow show = new BeamShow(RingLight.of(2).round());
        show.tick();
        helper.assertTrue(show.at(0.5F).dark(), "a ring that never ran is dark");
        BeamNews full = new BeamNews(0.875F, 0.875F, 1, true, 0, BeamNews.What.NOTHING);
        show.hear(full, () -> 1F);
        show.tick();
        show.tick();
        helper.assertTrue(show.at(0).light() == 1, "a running one is lit");
        // Held: a fall over 240 ticks, told every 40.
        int fall = 240;
        double pace = show.at(0).pace();
        int dark = 0;
        for (int tick = 0; tick < fall + 40; tick++) {
            if (tick % WorkSound.BEAT_TICKS == 0 && tick < fall) {
                show.hear(new BeamNews(0.875F * (fall - tick) / fall, 0.875F * (fall - tick - 40) / fall, 40, false, 0, BeamNews.What.NOTHING), () -> 1F);
            }
            show.tick();
            Moment now = show.at(0);
            helper.assertTrue(now.pace() <= pace + 1.0E-6, "it only gets slower: " + now.pace() + " after " + pace);
            pace = now.pace();
            helper.assertTrue(tick < 180 ? now.light() == 1 : tick < fall || now.dark(), "light of " + now.light() + " after " + tick + " ticks of falling");
            dark += now.dark() ? 1 : 0;
        }
        helper.assertTrue(dark > 30 && show.over(), "with its beam its light is gone");
        show.hear(full, () -> 1F);
        for (int tick = 0; tick <= HeardMachines.QUIET_AFTER + 10; tick++) {
            show.tick();
            helper.assertTrue(show.at(1).light() == 1 || tick >= HeardMachines.QUIET_AFTER, "it is not lit " + tick + " ticks after the last news");
        }
        helper.assertTrue(show.at(0).dark() && show.over(), "nothing is heard of it any more, and it is dark");
        // A collision brings the light into the detector and is seen for less than the second to the next one.
        show.hear(full, () -> 1F);
        for (int tick = 0; tick < 17; tick++) {
            show.tick();
        }
        show.hear(new BeamNews(0.875F, 0.875F, 1, false, 0, BeamNews.What.COLLISION), () -> 0.25F);
        Moment hit = show.at(0);
        helper.assertTrue(hit.phase() == 0 && hit.sinceHit() == 0 && hit.collides() && hit.flash() == 0.25F, "a collision: " + hit);
        for (int tick = 0; tick < WorkSound.STRIKE_TICKS - 1; tick++) {
            show.tick();
        }
        helper.assertTrue(!show.at(0).collides(), "and it is over before the next can come");
        helper.succeed();
    }

    /**
     * What is seen of a collision is a small flash and two thin waves that run out together, one level and
     * one upright along the tube, and nothing else, no lines among them. They are round, never bright, soon
     * gone, and as wide seen along their own plane as from before it.
     */
    @GameTest(template = EMPTY)
    public static void aCollisionIsCalm(GameTestHelper helper) {
        RingLight ring = RingLight.of(1);
        int across = PlantShape.ring(1).across();
        Vector3f middle = CollisionLight.middle(across);
        Vector3f tube = ring.at(1).sub(ring.at(-1)).normalize();
        Vector3f beside = new Vector3f(tube).cross(0, 1, 0);
        helper.assertTrue(CollisionLight.TICKS >= 8 && CollisionLight.TICKS <= 12, "a collision is seen for " + CollisionLight.TICKS + " ticks");

        Vector3f front = new Vector3f(middle).fma(beside.z < 0 ? 12 : -12, beside);
        float height = Float.NaN;
        float far = 0;
        float strong = 0.7F;
        int most = 0;
        for (float ticks = 0; ticks < CollisionLight.TICKS; ticks += 0.5F) {
            String when = " after " + ticks + " ticks";
            helper.assertTrue(CollisionLight.flash(ticks) < 1.5F, "the flash is " + CollisionLight.flash(ticks) + " blocks to every side" + when
                    + ", and the detector 1.5");
            float wide = CollisionLight.wave(ticks);
            helper.assertTrue(wide > far && wide <= 7, "the waves are " + wide + " blocks out" + when + ", and were " + far);
            far = wide;
            boolean[] level = new boolean[360];
            boolean[] upright = new boolean[360];
            float strongest = 0;
            List<Quad> quads = collision(helper, ring, across, front, ticks);
            for (Quad quad : quads) {
                Vector3f one = quad.corners()[0];
                Vector3f next = quad.corners()[1];
                // Where the eye sees it on the upright plane along the tube.
                Vector3f oneSeen = onto(one, front, middle, beside);
                Vector3f nextSeen = onto(next, front, middle, beside);
                boolean flat = Math.abs(one.y - next.y) < 1.0E-4F && Math.abs(Math.hypot(one.x - middle.x, one.z - middle.z) - wide) < 0.01;
                if (flat || Math.abs(oneSeen.distance(middle) - wide) < 0.01 && Math.abs(nextSeen.distance(middle) - wide) < 0.01) {
                    double from = flat ? Math.atan2(one.z - middle.z, one.x - middle.x) : Math.atan2(oneSeen.y - middle.y, oneSeen.sub(middle).dot(tube));
                    double to = flat ? Math.atan2(next.z - middle.z, next.x - middle.x) : Math.atan2(nextSeen.y - middle.y, nextSeen.sub(middle).dot(tube));
                    double turn = Mth.wrapDegrees(Math.toDegrees(to - from));
                    helper.assertTrue(Math.abs(turn) < 6, "a wave has a corner of " + turn + " degrees");
                    for (double at = 0; at <= 1; at += 0.1) {
                        (flat ? level : upright)[Mth.positiveModulo((int) Math.round(Math.toDegrees(from) + at * turn), 360)] = true;
                    }
                    height = flat ? one.y : height;
                    strongest = Math.max(strongest, Math.max(quad.alphas()[0], quad.alphas()[1]));
                } else {
                    for (Vector3f corner : quad.corners()) {
                        helper.assertTrue(CollisionLight.flash(ticks) > 0 && corner.distance(middle) < 3, "a collision is seen at " + corner + when
                                + ", and its waves are " + wide + " blocks from " + middle);
                    }
                }
            }
            for (int degree = 0; degree < 360; degree++) {
                boolean overGround = middle.y + wide * Math.sin(Math.toRadians(degree)) > 0.5;
                helper.assertTrue(level[degree], "the level wave is not seen at " + degree + " degrees" + when);
                helper.assertTrue(upright[degree] || !overGround, "the upright wave is not seen at " + degree + " degrees" + when);
            }
            helper.assertTrue(strongest > 0 && strongest < strong, "the waves are as strong as " + strongest + when + ", and were " + strong);
            strong = strongest;
            most = Math.max(most, quads.size());
        }
        helper.assertTrue(height > 0 && height < middle.y, "the level wave runs " + height + " blocks over the ground");
        ActualGenerators.LOGGER.info("[light] quads at most of a collision by itself: {}", most);
        helper.assertTrue(most <= 320, "a collision by itself is " + most + " quads");

        // Along the plane of the one, along the plane of the other, a hair beside each, from the front and from above.
        for (Vector3f eye : List.of(new Vector3f(middle.x, height, -8), new Vector3f(middle.x, height + 0.01F, -8), new Vector3f(middle).fma(-9, tube).add(0, 3, 0),
                new Vector3f(middle).fma(-9, tube).add(0, 3, 0.01F), front, new Vector3f(middle).add(0, 12, 0))) {
            List<Quad> quads = collision(helper, ring, across, eye, 6);
            helper.assertTrue(CollisionLight.flash(6) == 0 && !quads.isEmpty(), "only the waves are seen after 6 ticks");
            for (Quad quad : quads) {
                Vector3f[] corners = quad.corners();
                Vector3f first = new Vector3f(corners[3]).sub(corners[0]);
                Vector3f second = new Vector3f(corners[2]).sub(corners[1]);
                Vector3f look = new Vector3f(corners[0]).sub(eye).normalize();
                float seen = new Vector3f(first).cross(look).length();
                helper.assertTrue(seen > 0.1F && seen < 0.2F, "half a wave's line is " + seen + " blocks wide, seen from " + eye + " at " + corners[0]);
                helper.assertTrue(first.dot(second) >= 0, "a wave's line is twisted, seen from " + eye + " at " + corners[0]);
            }
        }
        helper.succeed();
    }

    /** All that is drawn of a collision by itself. */
    private static List<Quad> collision(GameTestHelper helper, RingLight ring, int across, Vector3f eye, float ticks) {
        Quads quads = new Quads();
        CollisionLight.write(quads, eye, across, ring, new Moment(0, ring.round(), BeamLight.fastest(ring.round()), 1, 0.1, 1, 1, 0, LONG_AGO, ticks, 1, 1), LIFT);
        helper.assertTrue(quads.wrong.isEmpty() && quads.corners.isEmpty(), "seen from " + eye + " after " + ticks + " ticks: " + quads.wrong);
        return quads.all;
    }

    /** Where the look from the eye through a place meets the plane through the middle. */
    private static Vector3f onto(Vector3f place, Vector3f eye, Vector3f middle, Vector3f across) {
        Vector3f look = new Vector3f(place).sub(eye);
        return new Vector3f(eye).fma(new Vector3f(middle).sub(eye).dot(across) / look.dot(across), look);
    }

    /** However many rings a client sees: at most two full flashes in any second, and what comes between is a quarter as bright. */
    @GameTest(template = EMPTY)
    public static void noMoreThanTwoFullFlashesASecond(GameTestHelper helper) {
        RandomSource random = helper.getLevel().getRandom();
        for (int rings = 1; rings <= 12; rings++) {
            BeamLight.Flashes flashes = new BeamLight.Flashes();
            int[] next = new int[rings];
            for (int ring = 0; ring < rings; ring++) {
                next[ring] = random.nextInt(20);
            }
            List<Integer> full = new ArrayList<>();
            for (int tick = 0; tick < 600; tick++) {
                for (int ring = 0; ring < rings; ring++) {
                    if (tick == next[ring]) {
                        next[ring] = tick + WorkSound.STRIKE_TICKS + random.nextInt(5);
                        float bright = flashes.next(tick);
                        helper.assertTrue(bright == 1 || bright <= 0.25F, "a flash of " + bright);
                        if (bright == 1) {
                            full.add(tick);
                        }
                    }
                }
            }
            for (int third = 2; third < full.size(); third++) {
                helper.assertTrue(full.get(third) - full.get(third - 2) >= 20, rings + " rings: three full flashes in a second, at "
                        + full.subList(third - 2, third + 1));
            }
            helper.assertTrue(rings > 2 || full.size() > 20 * rings, "one ring, and two, flash as they strike: " + full.size());
        }
        helper.succeed();
    }

    /** Under half a degree and half a second, gone at sixteen blocks, and less the sooner it comes again. */
    @GameTest(template = EMPTY)
    public static void theShakeIsLightAndShortAndNear(GameTestHelper helper) {
        for (double blocks = 0; blocks < 40; blocks += 0.5) {
            for (double ticks = 0; ticks < 40; ticks += 0.25) {
                double off = BeamLight.shake(ticks, blocks);
                helper.assertTrue(off >= 0 && off <= 0.5, "the camera is " + off + " degrees off");
                helper.assertTrue(off == 0 || ticks < 10 && blocks < 16, "it shakes " + blocks + " blocks off after " + ticks + " ticks");
                helper.assertTrue(BeamLight.shake(ticks, blocks + 0.5) <= off, "farther off it shakes no more");
            }
        }
        helper.assertTrue(BeamLight.shake(0, 2) > 0.2, "near it is felt");
        helper.assertTrue(BeamLight.shakeAfter(20) <= 1 / 3F + 1.0E-6F && BeamLight.shakeAfter(1000) == 1, "a collision a second shakes a third as much");
        helper.succeed();
    }

    /**
     * Whatever a ring shows and wherever it is looked at from: whole quads, real places, colours that are colours, and no more of them than
     * the cost line says. The numbers go into the log.
     */
    @GameTest(template = EMPTY)
    public static void theLightIsWholeAndCostsWhatItSays(GameTestHelper helper) {
        for (int stop = MIN_STOP; stop <= MAX_STOP; stop++) {
            PlantShape shape = PlantShape.ring(stop);
            RingLight ring = RingLight.of(stop);
            Map<String, Integer> most = new TreeMap<>();
            List<Vector3f> eyes = List.of(new Vector3f(shape.across() / 2F, 1.6F, -4), new Vector3f(shape.across() / 2F, 1.5F, 1.5F),
                    new Vector3f(-20, 30, 50), new Vector3f(shape.across() / 2F, 20, shape.deep() / 2F), new Vector3f(ring.at(5)));
            for (Vector3f eye : eyes) {
                // The one before the last is as near to one band as it gets while the light is still told apart.
                for (double share : new double[]{-1, -0.5, 0, 0.15, 0.3, 0.52, 1}) {
                    for (double phase = 0; phase < ring.round(); phase += 3.7) {
                        for (int since = -1; since < 20; since += since < 0 ? 1 : 3) {
                            Moment moment = new Moment(phase, ring.round(), (share < 0 ? 0.6 + 0.5 * share : 1) * BeamLight.fastest(ring.round()), share, 0.1, 1, 1, phase, phase,
                                    since < 0 ? LONG_AGO : since, 1, 1);
                            Quads quads = new Quads();
                            ring.write(quads, eye, moment, LIFT);
                            int light = quads.all.size();
                            CollisionLight.write(quads, eye, shape.across(), ring, moment, LIFT);
                            helper.assertTrue(quads.wrong.isEmpty() && quads.corners.isEmpty(), "seen from " + eye + " at " + moment + ": " + quads.wrong);
                            helper.assertTrue(quads.all.size() > light == (since >= 0 && since < CollisionLight.TICKS), "a collision is seen at " + moment);
                            most.merge(moment.closed() ? "one band" : "one light", light, Math::max);
                            most.merge("colliding", quads.all.size(), Math::max);
                        }
                    }
                }
            }
            ActualGenerators.LOGGER.info("[light] quads at most of a ring {} blocks across: {}", shape.across(), most);
            helper.assertTrue(Math.max(most.get("one band"), most.get("one light")) <= 1300 && most.get("colliding") <= 1600,
                    "quads of a ring " + shape.across() + " across: " + most);
        }
        helper.succeed();
    }

    /**
     * Those who see a ring are told what those who hear it hear, in the same tick: the speed with each beat, the insertion, the collision. What
     * they are told of the speed to come is what comes. After the last lot it is told down to rest, and then nothing more.
     */
    @GameTest(template = FIELD, timeoutTicks = 1500)
    public static void theLightIsToldOfWithTheSound(GameTestHelper helper) {
        BlockPos controller = MultiblockRigs.plantController(CORNER, ChemicalRecipe.Kind.COLLIDING, 1);
        MultiblockRigs.PlantHatches hatches = MultiblockRigs.PlantHatches.of(CORNER, ChemicalRecipe.Kind.COLLIDING, 1);
        SoundTests.Ear ear = new SoundTests.Ear(helper);
        Set<BeamNews.What> seen = new HashSet<>();
        List<String> wrong = new ArrayList<>();
        Map<Long, Double> comes = new HashMap<>();
        List<Long> hitsAt = new ArrayList<>();
        BeamNews[] last = new BeamNews[1];
        int[] heard = new int[3];
        int[] quiet = {0};
        helper.startSequence()
                .thenExecute(() -> NewMachineTests.build(helper, CORNER, ChemicalRecipe.Kind.COLLIDING, 1, true))
                .thenExecuteAfter(2, () -> {
                    NewMachineTests.ring(helper, controller).upgradeInventory().setStackInSlot(UpgradeType.SPEED.ordinal(),
                            new ItemStack(ModItems.SPEED_UPGRADE.get()));
                    NewMachineTests.put(helper, hatches.itemIn(), NewMachineTests.item("lead_ingot"), 2);
                    NewMachineTests.put(helper, hatches.itemIn(), NewMachineTests.item("nickel_ingot"), 2);
                })
                .thenWaitUntil(() -> {
                    ParticleColliderBlockEntity ring = NewMachineTests.ring(helper, controller);
                    NewMachineTests.power(helper, controller);
                    long now = helper.getLevel().getGameTime();
                    int hums = ear.count(controller, ModSounds.COLLIDER_BEAM.getId());
                    int in = ear.count(controller, ModSounds.COLLIDER_INSERT.getId());
                    int hits = ear.count(controller, ModSounds.COLLIDER_STRIKE.getId());
                    BeamNews.What what = hums > heard[0] ? BeamNews.What.NOTHING : hits > heard[2] ? BeamNews.What.COLLISION
                            : in > heard[1] ? BeamNews.What.INSERTION : null;
                    if ((what != null) != (ring.shown() != last[0])) {
                        wrong.add(what + " was heard and " + ring.shown() + " told after " + last[0]);
                    } else if (what != null) {
                        seen.add(ring.shown().what());
                        if (ring.shown().what() != what) {
                            wrong.add(what + " was heard and " + ring.shown() + " told");
                        }
                        // The rig runs a tick after the machine, or in the same: a thousandth of a lot off.
                        if (Math.abs(ring.shown().now() * BeamSpeed.LIGHT - ring.particle().now()) > 12) {
                            wrong.add(ring.shown() + " was told at " + ring.particle());
                        }
                        if (what == BeamNews.What.INSERTION) {
                            hitsAt.add(now + ring.shown().left());
                        } else if (what == BeamNews.What.COLLISION && (hitsAt.size() != hits || Math.abs(hitsAt.getLast() - now) > 1)) {
                            wrong.add("collision " + hits + " is in tick " + now + " and was told for " + hitsAt);
                        }
                        comes.clear();
                        comes.put(now + ring.shown().in(), ring.shown().soon() * (double) BeamSpeed.LIGHT);
                    }
                    Double soon = comes.remove(now);
                    if (soon != null && hits < 2 && ring.particle().insertion() > 0 && Math.abs(soon - ring.particle().now()) > 12) {
                        wrong.add("it was told to be at " + soon + " now, and is " + ring.particle());
                    }
                    quiet[0] = ring.shown() == last[0] ? quiet[0] + 1 : 0;
                    last[0] = ring.shown();
                    heard[0] = hums;
                    heard[1] = in;
                    heard[2] = hits;
                    helper.assertTrue(wrong.isEmpty(), "the light: " + wrong);
                    helper.assertTrue(hits == 2 && ring.particle().now() == 0 && quiet[0] > 2 * WorkSound.BEAT_TICKS, "two batches and the way to rest");
                })
                .thenExecute(() -> {
                    ear.close();
                    helper.assertValueEqual(seen, Set.of(BeamNews.What.values()), "what was told");
                    helper.assertTrue(last[0].soon() == 0, "the last it is told of is its rest: " + last[0]);
                })
                .thenSucceed();
    }
}
