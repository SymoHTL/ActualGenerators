package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.machine.BeamSpeed;
import dev.symo.actualgenerators.machine.HeardMachines;
import dev.symo.actualgenerators.machine.MachineBlock;
import dev.symo.actualgenerators.machine.MachineBlockEntity;
import dev.symo.actualgenerators.machine.UpgradeType;
import dev.symo.actualgenerators.machine.WorkSound;
import dev.symo.actualgenerators.processing.BeamCourse;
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
 * What a Particle Collider is seen to do: light racing in the tube, and only on the beam tubes, then the
 * burst of the collision and its shockwave. The client only draws what these classes write, so the light
 * is asked here what it is made of.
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

    /** @param shown each corner's opacity times its red, which goes on rising where the opacity is whole */
    private record Quad(Vector3f[] corners, float[] alphas, float[] shown) {
        private Vector3f middle() {
            Vector3f sum = new Vector3f();
            for (Vector3f corner : corners) {
                sum.add(corner);
            }
            return sum.div(4);
        }
    }

    private record Face(BlockPos block, Direction side) {
    }

    private static final class Quads implements LightQuads {
        private final List<Quad> all = new ArrayList<>();
        private final List<Vector3f> corners = new ArrayList<>();
        private final List<Float> alphas = new ArrayList<>();
        private final List<Float> shown = new ArrayList<>();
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
            shown.add(alpha * red);
            if (corners.size() == 4) {
                all.add(new Quad(corners.toArray(Vector3f[]::new), new float[]{alphas.get(0), alphas.get(1), alphas.get(2), alphas.get(3)},
                        new float[]{shown.get(0), shown.get(1), shown.get(2), shown.get(3)}));
                corners.clear();
                alphas.clear();
                shown.clear();
            }
        }
    }

    /** A ring whose particle has been this fast for a good while, a share of the speed of light. */
    private static Moment lit(RingLight ring, double phase, double speed) {
        return new Moment(phase, LONG_AGO, ring.round(), speed, 1, LONG_AGO, 1, 1, 1);
    }

    /** A ring that is lit evenly all the way round. */
    private static Moment even(RingLight ring) {
        return lit(ring, 0, 1);
    }

    /**
     * Every size of ring facing every way: a closed ring of light lies on every face of the tube that can
     * be seen and on nothing else, right before it and never inside another block of the machine.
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
                ring.write(RingLight.over(quads, facing, shape.across()), even(ring), LIFT);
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
                        helper.assertTrue(part == Part.TUBE, what + ": the light at " + near + " lies on " + part);
                        helper.assertTrue(controller.partAt(min, max, before) == null, what + ": the light at " + near + " is behind "
                                + controller.partAt(min, max, before));
                        lit.add(new Face(behind, face));
                    }
                }
                for (BlockPos pos : BlockPos.betweenClosed(min, max)) {
                    Part part = controller.partAt(min, max, pos);
                    boolean shines = part == Part.TUBE;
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

    /** What a ring says of one particle from rest into its collision, in a batch of so many ticks: its speed is the batch's own ({@link BeamCourse}). */
    static final class Ride {
        final int stop;
        final RingLight ring;
        final BeamShow show;
        final double round;
        /** The share of the speed of light it is asked for, and the ticks until it has it and they collide. */
        final double top;
        final int ticks;
        private final double[] speeds;
        int tick;

        Ride(int stop, double top, int ticks) {
            this.stop = stop;
            this.top = top;
            this.ticks = ticks;
            ring = RingLight.of(stop);
            round = ring.round();
            show = new BeamShow(round);
            speeds = new double[ticks + 1];
            int work = Math.ceilDiv(MachineBlockEntity.WHOLE_OPERATION, ticks);
            for (int tick = 1; tick <= ticks; tick++) {
                speeds[tick] = BeamCourse.next(speeds[tick - 1], top, (tick - 1) * (long) work / (double) MachineBlockEntity.WHOLE_OPERATION,
                        Math.min(1, tick * (long) work / (double) MachineBlockEntity.WHOLE_OPERATION));
            }
        }

        /** Every ring with every speed a recipe or the slider asks for, in the shortest batch with a ride, in what upgrades make of the recipes and in as long as one takes. */
        static List<Ride> all() {
            List<Ride> rides = new ArrayList<>();
            for (int stop = MIN_STOP; stop <= MAX_STOP; stop++) {
                for (double tev : new double[]{1, 2, 7, 14, 100, 10_000, ParticleColliderBlockEntity.sliderTop(MAX_STOP)}) {
                    double top = BeamSpeed.ofLight(tev);
                    for (int ticks : new int[]{ParticleColliderBlockEntity.RIDE_TICKS, 57, 100, 133, 400, (int) Math.round(top / BeamSpeed.FASTEST * BeamSpeed.TICKS_TO_THE_FASTEST)}) {
                        rides.add(new Ride(stop, top, ticks));
                    }
                }
            }
            return rides;
        }

        double speed(int ticks) {
            return speeds[Math.clamp(ticks, 0, speeds.length - 1)];
        }

        private BeamNews news(BeamNews.What what) {
            int in = WorkSound.BEAT_TICKS;
            while (in > 1 && speed(tick + in - 1) == speed(tick + WorkSound.BEAT_TICKS)) {
                in--;
            }
            return new BeamNews((float) speed(tick), (float) speed(tick + WorkSound.BEAT_TICKS), in, what);
        }

        /** What is said in this tick, and the tick, for somebody who has flashes hidden or has not. */
        void step(boolean calm) {
            if (tick == ticks) {
                show.hear(news(BeamNews.What.COLLISION), () -> calm ? BeamLight.Flashes.FAINT : 1F);
            } else if (tick % WorkSound.BEAT_TICKS == 0) {
                show.hear(news(BeamNews.What.NOTHING), () -> 1F);
            }
            show.tick(calm);
            tick++;
        }

        void step() {
            step(false);
        }

        /** So many ticks after the collision with nothing more to collide, or after the power was gone at {@code from}: it is at rest after 240. */
        void coast(int since, double from, boolean calm) {
            if (since % WorkSound.BEAT_TICKS == 0) {
                show.hear(new BeamNews((float) (from * Math.max(0, 1 - since / 240.0)), (float) (from * Math.max(0, 1 - (since + WorkSound.BEAT_TICKS) / 240.0)),
                        WorkSound.BEAT_TICKS, BeamNews.What.NOTHING), () -> 1F);
            }
            show.tick(calm);
        }

        /** The brightest place of the tube less its darkest, without a collision's wave. */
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
            return "a batch of " + ticks + " ticks at " + BeamSpeed.reading(top) + " thousandths of the speed of light in a ring of " + Math.round(round) + " blocks";
        }
    }

    /** From here on a moving light is told from the ring, by the brightness of a place from 0 to 1. */
    private static final double TOLD_APART = 0.3;

    /**
     * There is one light in a ring, at every speed at which one is told from the rest, and what is
     * written of it lies where it is and has been.
     */
    @GameTest(template = EMPTY)
    public static void oneLightRacesInTheTube(GameTestHelper helper) {
        int looked = 0;
        int written = 0;
        for (Ride ride : Ride.all()) {
            for (int tick = 0; tick < ride.ticks; tick++) {
                ride.step();
                Moment now = ride.show.at(0.5F);
                if (tick % 3 != 0 || ride.contrast(now) < TOLD_APART) {
                    continue;
                }
                looked++;
                String when = " after " + tick + " ticks in " + ride;
                int tube = lights(ride.round, place -> BeamLight.tube(place, now));
                helper.assertTrue(tube == 1, tube + " lights are in the tube" + when);
                Quads quads = new Quads();
                ride.ring.write(quads, now, LIFT);
                for (Quad quad : quads.all) {
                    float bright = 0;
                    for (float alpha : quad.alphas()) {
                        bright = Math.max(bright, alpha);
                    }
                    if (bright < 0.75F) {
                        continue;
                    }
                    // As bright as that is only the beam itself, where it is brighter than six tenths.
                    written++;
                    Vector3f middle = quad.middle().setComponent(1, 1.5F);
                    boolean there = false;
                    for (double behind = -1.5; behind < ride.round && !there; behind += 0.25) {
                        there = BeamLight.tube(now.phase() - behind, now) > 0.55F && ride.ring.at(now.phase() - behind).distance(middle) < 1.3F;
                    }
                    helper.assertTrue(there, "a light is written at " + middle + " and the light is " + now.phase() + " blocks from the detector" + when);
                }
            }
        }
        helper.assertTrue(looked > 500 && written > 500, "looked at " + looked + " moments and " + written + " bright pieces of light");
        helper.succeed();
    }

    /**
     * Every particle comes out of the detector: until it has gone round once nothing of its light is on
     * the way it has not been yet, and what is seen first of it is right beside the detector's box. So it
     * is again for the one after a collision.
     */
    @GameTest(template = EMPTY)
    public static void everyLightStartsInTheDetector(GameTestHelper helper) {
        int firstRounds = 0;
        for (Ride ride : Ride.all()) {
            int lot = ride.ticks;
            double gone = BeamLight.DOOR;
            boolean seen = false;
            for (int tick = 0; tick < 2 * lot + 1; tick++) {
                if (tick == lot + 1) {
                    ride.tick = 0;
                    gone = BeamLight.DOOR;
                    seen = false;
                }
                ride.step();
                Moment now = ride.show.at(1);
                double pace = BeamLight.pace(now.speed());
                if (tick == lot) {
                    continue;
                }
                gone += pace;
                // The way it has not been yet, less a block for what a light shines ahead.
                for (double place = gone + BeamLight.AHEAD + 1; place < ride.round; place += 0.25) {
                    float bright = BeamLight.tube(place, now);
                    helper.assertTrue(bright == 0, "a light that has come " + gone + " blocks from the detector is seen " + place + " blocks from it, " + bright + " bright, after "
                            + tick + " ticks in " + ride);
                    firstRounds++;
                }
                if (!seen && now.light() > 0.05F) {
                    seen = true;
                    helper.assertTrue(now.phase() < BeamLight.DOOR + 1.5 * Math.max(1, pace), "a light is first seen " + now.phase() + " blocks from the detector, after " + tick + " ticks in " + ride);
                }
            }
            helper.assertTrue(seen, "the rig: a light is seen in " + ride);
        }
        helper.assertTrue(firstRounds > 10_000, "the rig: only " + firstRounds + " looks at the way a light has not been yet");
        BeamShow passerBy = new BeamShow(40);
        passerBy.hear(new BeamNews(0.95F, 0.95F, WorkSound.BEAT_TICKS, BeamNews.What.NOTHING), () -> 1F);
        passerBy.tick(false);
        helper.assertTrue(passerBy.at(1).even(), "who comes by right before a collision sees no lit ring, but a light that starts");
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
     * The light shows the particle's speed and nothing else: as many blocks a second as light goes metres, divided by 130,000, in every ring and whatever the
     * ring is doing. So it comes round more often in a small one. Neither news nor anything else makes it jump or go faster.
     */
    @GameTest(template = EMPTY)
    public static void theLightGoesByTheSpeedAndByNothingElse(GameTestHelper helper) {
        double atLight = 299_792_458 / 130_000.0 / 20;
        int ticks = 0;
        for (Ride ride : Ride.all()) {
            double speed = 0;
            for (int tick = 0; tick < ride.ticks; tick++) {
                double left = ride.show.at(1).phase();
                ride.step();
                String when = " after " + tick + " ticks in " + ride;
                Moment before = ride.show.at(0);
                Moment now = ride.show.at(1);
                helper.assertTrue(apart(left, before.phase(), ride.round) < 1.0E-3 || tick == 0, "the light jumps from " + left + " to " + before.phase() + when);
                helper.assertTrue(Math.abs(now.speed() - ride.speed(tick + 1)) < 0.004, "the light goes as at " + now.speed() + " of the speed of light, and the particle has "
                        + ride.speed(tick + 1) + when);
                helper.assertTrue(now.speed() >= speed - 1.0E-6, "the light gets slower, from " + speed + " to " + now.speed() + when);
                double went = now.came() - before.came();
                helper.assertTrue(Math.abs(went - atLight * now.speed()) < 1.0E-3, "the light goes " + went + " blocks in a tick at " + now.speed() + " of the speed of light and not "
                        + atLight * now.speed() + when);
                helper.assertTrue(apart(now.phase(), before.phase() + went, ride.round) < 1.0E-3, "the light is at " + now.phase() + " after " + went + " blocks from " + before.phase() + when);
                speed = now.speed();
                ticks++;
            }
        }
        helper.assertTrue(ticks > 10_000, "the rig: a light was looked at for " + ticks + " ticks");
        // Times a second round each of the rings at the speed of light, as they are told and near enough.
        double[] rounds = {56, 35, 24.7};
        for (int stop = MIN_STOP; stop <= MAX_STOP; stop++) {
            double round = RingLight.of(stop).round();
            double times = 20 * atLight / round;
            ActualGenerators.LOGGER.info("[light] the way round ring {} is {} blocks, and at the speed of light it is gone {} times a second", stop, round, times);
            helper.assertTrue(Math.abs(BeamLight.rounds(1, round) - times) < 1.0E-6 && Math.abs(times / rounds[stop - 1] - 1) < 0.06, "ring " + stop + " is gone round " + times
                    + " times a second at the speed of light, and not " + rounds[stop - 1]);
        }
        helper.succeed();
    }

    private static double apart(double one, double other, double round) {
        double off = Mth.positiveModulo(one - other, round);
        return Math.min(off, round - off);
    }

    /**
     * A lit ring that is held, by a signal or for want of power, opens into the one light again, which slows down; let go it is lit all over once more if it was before.
     * Its dark places come and go without a jump, whenever it is held. What of that flashes is for {@link BeamFlashTests}.
     */
    @GameTest(template = EMPTY)
    public static void aHeldRingOpensIntoOneLightAgain(GameTestHelper helper) {
        int held = 236;
        int lit = 0;
        for (int stop = MIN_STOP; stop <= MAX_STOP; stop++) {
            for (double tev : new double[]{1, 2, 14, ParticleColliderBlockEntity.sliderTop(MAX_STOP)}) {
                for (int lot : new int[]{100, 400, 1200}) {
                    for (double at : new double[]{0.7, 0.9, 0.99}) {
                        Ride ride = new Ride(stop, BeamSpeed.ofLight(tev), lot);
                        int from = (int) (at * lot);
                        double fast = ride.speed(from);
                        boolean even = BeamLight.rounds(fast, ride.round) >= BeamLight.EVEN + 0.1;
                        int beats = 0;
                        double most = 0;
                        boolean closes = false;
                        float darkest = 0;
                        for (int tick = 0; tick < from + 2 * held + 100; tick++) {
                            String when = " after " + tick + " ticks, held after " + from + " in " + ride;
                            if (tick < from) {
                                ride.step();
                            } else {
                                // It loses what it has in twelve seconds and gets it back as fast; the batch waits all the while.
                                int now = tick - from;
                                if (now % WorkSound.BEAT_TICKS == 0) {
                                    beats++;
                                    ride.show.hear(new BeamNews((float) heldAt(now, held, fast), (float) heldAt(now + WorkSound.BEAT_TICKS, held, fast),
                                            WorkSound.BEAT_TICKS, BeamNews.What.NOTHING), () -> 1F);
                                }
                                ride.show.tick(false);
                            }
                            float before = darkest;
                            darkest = 1;
                            for (double place = 0; place < ride.round; place += 0.5) {
                                darkest = Math.min(darkest, RingLight.tube(place, ride.show.at(1)));
                            }
                            helper.assertTrue(tick < from || Math.abs(darkest - before) < 0.25F, "the darkest place goes from " + before + " to " + darkest + " in a tick" + when);
                            if (tick >= from && tick < from + 2 * held) {
                                most = Math.max(most, ride.contrast(ride.show.at(1)));
                            } else if (tick >= from) {
                                closes |= ride.show.at(1).even();
                            }
                        }
                        helper.assertTrue(most > 0.8, "a held ring stays lit all over, by " + most + " from its darkest place to its brightest, held after " + from + " in " + ride);
                        helper.assertTrue(closes || !even, "let go it is not lit evenly again, held after " + from + " in " + ride);
                        lit += even ? 1 : 0;
                        helper.assertTrue(beats > 5, "the rig: it is told of it " + beats + " times");
                    }
                }
            }
        }
        helper.assertTrue(lit >= 6, "the rig: " + lit + " rings were lit evenly when they were held");
        helper.succeed();
    }

    private static double heldAt(int ticks, int held, double top) {
        double lost = Math.min(ticks, Math.max(0, 2 * held - ticks)) / 240.0;
        return top * (1 - Math.min(1, lost));
    }

    // ------------------------------------------------------------------ what is painted on the tube

    /**
     * The lit ring is whole, with no spots: every face of the tube that is seen is painted from end to end and
     * across all of its glass, and no place of it is brighter or darker than the next, at the joints of two
     * pieces as anywhere. Under the arches of the magnets it is not seen: it lies on the beam tubes only.
     */
    @GameTest(template = EMPTY)
    public static void aLitRingIsEven(GameTestHelper helper) {
        for (int stop = MIN_STOP; stop <= MAX_STOP; stop++) {
            PlantShape shape = PlantShape.ring(stop);
            Quads quads = new Quads();
            RingLight.of(stop).write(quads, even(RingLight.of(stop)), LIFT);
            Map<Face, Float> painted = new HashMap<>();
            float darkest = 1;
            float brightest = 0;
            for (Quad quad : quads.all) {
                Vector3f out = normal(quad);
                Vector3f[] at = quad.corners();
                Vector3f middle = quad.middle();
                painted.merge(new Face(BlockPos.containing(new Vec3(new Vector3f(middle).fma(-0.3F, out))), Direction.getNearest(out.x, out.y, out.z)),
                        new Vector3f(at[2]).sub(at[0]).cross(new Vector3f(at[3]).sub(at[1])).length() / 2, Float::sum);
                float strongest = 0;
                float weakest = 1;
                for (float shown : quad.shown()) {
                    strongest = Math.max(strongest, shown);
                    weakest = Math.min(weakest, shown);
                }
                // The beam in the middle is as strong at one end of a piece as at the other; the glass beside it fades to its edge.
                if (weakest > 0.5F) {
                    darkest = Math.min(darkest, weakest);
                    brightest = Math.max(brightest, strongest);
                }
            }
            String what = "the light of the ring " + shape.across() + " blocks across";
            ActualGenerators.LOGGER.info("[light] {}: its beam from {} to {} on {} faces", what, darkest, brightest, painted.size());
            helper.assertTrue(brightest > 0.99F && darkest > 0.99F * brightest, what + " goes from " + darkest + " to " + brightest);
            painted.forEach((face, area) -> {
                BlockPos pos = face.block();
                // Seen from above a bend is a quarter of a ring round one corner of its block.
                boolean bend = face.side() == Direction.UP && area < 0.8F;
                boolean turns = shape.partAt(pos.getX() - 1, 1, pos.getZ()) != shape.partAt(pos.getX() + 1, 1, pos.getZ())
                        || shape.partAt(pos.getX(), 1, pos.getZ() - 1) != shape.partAt(pos.getX(), 1, pos.getZ() + 1);
                float whole = 14 / 16F * (bend && turns ? Mth.HALF_PI / 2 : 1);
                helper.assertTrue(area > 0.96F * whole && area < 1.02F * whole, what + " covers " + area + " of the " + face.side() + " of the tube at " + pos + " and not " + whole);
            });
        }
        helper.succeed();
    }

    /** A ring at rest is dark; one whose beam falls is seen to slow down and goes out with it; one nothing is heard of goes out too. */
    @GameTest(template = EMPTY)
    public static void aRingIsLitAsLongAsItRuns(GameTestHelper helper) {
        BeamShow show = new BeamShow(RingLight.of(2).round());
        show.tick(false);
        helper.assertTrue(show.at(0.5F).dark(), "a ring that never ran is dark");
        BeamNews full = new BeamNews(0.875F, 0.875F, 1, BeamNews.What.NOTHING);
        show.hear(full, () -> 1F);
        show.tick(false);
        show.tick(false);
        helper.assertTrue(show.at(0).light() == 1, "a running one is lit");
        // Held: a fall over 240 ticks, told every 40.
        int fall = 240;
        double pace = show.at(0).rounds();
        int dark = 0;
        for (int tick = 0; tick < fall + 40; tick++) {
            if (tick % WorkSound.BEAT_TICKS == 0 && tick < fall) {
                show.hear(new BeamNews(0.875F * (fall - tick) / fall, 0.875F * (fall - tick - 40) / fall, 40, BeamNews.What.NOTHING), () -> 1F);
            }
            show.tick(false);
            Moment now = show.at(0);
            helper.assertTrue(now.rounds() <= pace + 1.0E-6, "it only gets slower: " + now.rounds() + " after " + pace);
            pace = now.rounds();
            helper.assertTrue(tick < 230 ? now.light() == 1 : tick < fall + 10 || now.dark(), "light of " + now.light() + " after " + tick + " ticks of falling");
            dark += now.dark() ? 1 : 0;
        }
        helper.assertTrue(dark > 25 && show.over(), "with its beam its light is gone");
        show.hear(full, () -> 1F);
        for (int tick = 0; tick <= HeardMachines.QUIET_AFTER + 10; tick++) {
            show.tick(false);
            helper.assertTrue(show.at(1).light() == 1 || tick >= HeardMachines.QUIET_AFTER, "it is not lit " + tick + " ticks after the last news");
        }
        helper.assertTrue(show.at(0).dark() && show.over(), "nothing is heard of it any more, and it is dark");
        // A collision leaves the light where it is and is seen for less than the second to the next one.
        show.hear(full, () -> 1F);
        for (int tick = 0; tick < 17; tick++) {
            show.tick(false);
        }
        double left = show.at(0).phase();
        show.hear(new BeamNews(0.875F, 0.875F, 1, BeamNews.What.COLLISION), () -> 0.25F);
        Moment hit = show.at(0);
        helper.assertTrue(hit.phase() == left && hit.sinceHit() == 0 && hit.collides() && hit.flash() == 0.25F, "a collision: " + hit);
        for (int tick = 0; tick < WorkSound.STRIKE_TICKS - 1; tick++) {
            show.tick(false);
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
        CollisionLight.write(quads, eye, across, ring, new Moment(0, LONG_AGO, ring.round(), 1, 1, ticks, 1, 1, 1), LIFT);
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
                // Rounds a second. The one before the last is as near to an even ring as it gets while the light is still told apart.
                for (double rounds : new double[]{0.5, 2, 2.9, 3, 8, 19.9, 20}) {
                    double speed = rounds / BeamLight.rounds(1, ring.round());
                    for (double phase = 0; phase < ring.round(); phase += 3.7) {
                        for (int since = -1; since < 20; since += since < 0 ? 1 : 3) {
                            Moment moment = new Moment(phase, LONG_AGO, ring.round(), speed, 1, since < 0 ? LONG_AGO : since, 1, 1, 1);
                            Quads quads = new Quads();
                            ring.write(quads, moment, LIFT);
                            int light = quads.all.size();
                            CollisionLight.write(quads, eye, shape.across(), ring, moment, LIFT);
                            helper.assertTrue(quads.wrong.isEmpty() && quads.corners.isEmpty(), "seen from " + eye + " at " + moment + ": " + quads.wrong);
                            helper.assertTrue(quads.all.size() > light == (since >= 0 && since < CollisionLight.TICKS), "a collision is seen at " + moment);
                            most.merge(moment.even() ? "lit evenly" : "one light", light, Math::max);
                            most.merge("colliding", quads.all.size(), Math::max);
                        }
                    }
                }
            }
            ActualGenerators.LOGGER.info("[light] quads at most of a ring {} blocks across: {}, written in {} microseconds with its light in it", shape.across(), most, micros(ring));
            helper.assertTrue(Math.max(most.get("lit evenly"), most.get("one light")) <= 750 && most.get("colliding") <= 1100,
                    "quads of a ring " + shape.across() + " across: " + most);
        }
        helper.succeed();
    }

    /** What writing a ring takes, once it is warm. For the log: no machine is promised it. */
    private static long micros(RingLight ring) {
        Moment moment = lit(ring, 5, 10 / BeamLight.rounds(1, ring.round()));
        long from = 0;
        for (int frame = 0; frame < 400; frame++) {
            from = frame == 200 ? System.nanoTime() : from;
            ring.write((x, y, z, red, green, blue, alpha) -> {
            }, moment, LIFT);
        }
        return (System.nanoTime() - from) / 200_000;
    }

    /**
     * Those who see a ring are told what those who hear it hear, in the same tick: the speed with each beat, and the collision, in which the other particle is let in. What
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
        BeamNews[] last = new BeamNews[1];
        int[] heard = new int[2];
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
                    BeamNews.What what = hums > heard[0] ? BeamNews.What.NOTHING : hits > heard[1] ? BeamNews.What.COLLISION : null;
                    if (in != hits) {
                        wrong.add(in + " particles were let in at " + hits + " collisions");
                    }
                    if ((what != null) != (ring.shown() != last[0])) {
                        wrong.add(what + " was heard and " + ring.shown() + " told after " + last[0]);
                    } else if (what != null) {
                        seen.add(ring.shown().what());
                        if (ring.shown().what() != what) {
                            wrong.add(what + " was heard and " + ring.shown() + " told");
                        }
                        // The rig runs a tick after the machine, or in the same.
                        if (Math.abs(ring.shown().now() * BeamSpeed.LIGHT - ring.particle().now()) > 2) {
                            wrong.add(ring.shown() + " was told at " + ring.particle());
                        }
                        comes.clear();
                        comes.put(now + ring.shown().in(), ring.shown().soon() * (double) BeamSpeed.LIGHT);
                    }
                    Double soon = comes.remove(now);
                    if (soon != null && hits < 2 && ring.particle().insertion() > 0 && Math.abs(soon - ring.particle().now()) > 2) {
                        wrong.add("it was told to be at " + soon + " now, and is " + ring.particle());
                    }
                    quiet[0] = ring.shown() == last[0] ? quiet[0] + 1 : 0;
                    last[0] = ring.shown();
                    heard[0] = hums;
                    heard[1] = hits;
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
