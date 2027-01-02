package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.gametest.BeamLightTests.Ride;
import dev.symo.actualgenerators.machine.BeamSpeed;
import dev.symo.actualgenerators.machine.multiblock.MultiblockPlan;
import dev.symo.actualgenerators.processing.BeamHum;
import dev.symo.actualgenerators.processing.BeamLight;
import dev.symo.actualgenerators.processing.BeamNews;
import dev.symo.actualgenerators.processing.BeamShow;
import dev.symo.actualgenerators.processing.BeamShow.Moment;
import dev.symo.actualgenerators.processing.ParticleColliderBlockEntity;
import dev.symo.actualgenerators.processing.PlantShape;
import dev.symo.actualgenerators.processing.RingLight;
import dev.symo.actualgenerators.recipe.ChemicalRecipe;
import dev.symo.actualgenerators.registry.ModBlocks;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.util.Mth;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Vector3f;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static dev.symo.actualgenerators.processing.ChemicalPlantBlockEntity.MAX_STOP;
import static dev.symo.actualgenerators.processing.ChemicalPlantBlockEntity.MIN_STOP;

/**
 * What the hum of a Particle Collider does to an ear. The client plays what {@link BeamHum.Played} comes to, tick by tick, so it is listened to here, from every place
 * somebody may stand at. Loudness that swings a few times a second makes a head hurt, and a step of it is a knock.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class BeamHumTests {
    private static final String EMPTY = "empty";
    /** Of the hum's whole loudness: what one ear gets louder or softer by in a tick at most. */
    private static final float MOST_A_TICK = 0.04F;
    /** What an ear hears it swing by at most once the light comes by once a second. */
    private static final float STEADY = 0.02F;

    private BeamHumTests() {
    }

    /** At the controller, beside the ring and far from it, inside it near the detector, in its middle, and a step from the tube. */
    private static List<Vector3f> ears(int stop) {
        PlantShape shape = PlantShape.ring(stop);
        float middle = shape.across() / 2F;
        return List.of(new Vector3f(middle + 1, 1.62F, -3), new Vector3f(shape.across() + 6, 1.62F, shape.deep() / 2F), new Vector3f(-25, 12, -18), new Vector3f(middle, 1.62F, 5),
                new Vector3f(middle, 1.62F, shape.deep() / 2F), new Vector3f(shape.across() + 1, 1.62F, shape.deep() / 2F));
    }

    /** One who listens, and what both ears hear of it at each tick, looking along either way through the ring. */
    private static final class Listener {
        private static final int WINDOW = 20;
        private final RingLight ring;
        private final Vector3f middle;
        private final Vector3f ear;
        private final BeamHum.Played played = new BeamHum.Played(ParticleColliderBlockEntity.SLOWEST_PITCH);
        private final float[][] last = new float[WINDOW][];
        private int heard;
        private float step;

        private Listener(int stop, Vector3f ear) {
            ring = RingLight.of(stop);
            PlantShape shape = PlantShape.ring(stop);
            middle = new Vector3f(shape.across(), shape.tall(), shape.deep()).mul(0.5F);
            this.ear = ear;
        }

        private BeamHum listen(Moment now) {
            BeamHum hum = BeamHum.of(ring, now, ear);
            played.follow(hum.pitch(), hum.swell(), new Vector3f(hum.from()).sub(middle));
            Vector3f way = new Vector3f(middle).add(played.off()).sub(ear);
            float far = Math.max(1.0E-3F, way.length());
            // A sound right beside an ear is all in it, one before or above the head half in each.
            float[] both = new float[]{one(way.x / far), one(-way.x / far), one(way.z / far), one(-way.z / far)};
            float[] before = heard == 0 ? both : last[(heard - 1) % WINDOW];
            step = 0;
            for (int ear = 0; ear < both.length; ear++) {
                step = Math.max(step, Math.abs(both[ear] - before[ear]));
            }
            last[heard++ % WINDOW] = both;
            return hum;
        }

        private float one(float side) {
            return played.swell() * Mth.sqrt((1 + side) / 2);
        }

        /** How far the loudness in one ear went up and down in the last second. */
        private float swing() {
            float most = 0;
            for (int ear = 0; heard >= WINDOW && ear < 4; ear++) {
                float loudest = 0;
                float softest = 1;
                for (float[] then : last) {
                    loudest = Math.max(loudest, then[ear]);
                    softest = Math.min(softest, then[ear]);
                }
                most = Math.max(most, loudest - softest);
            }
            return most;
        }
    }

    /**
     * Whole rides into the collision, the start of the next one and a ring that is held, heard from everywhere: in no tick does one ear get louder or softer by more than a few
     * hundredths of the whole, and from the moment the light comes by once a second nothing swings any more.
     */
    @GameTest(template = EMPTY)
    public static void theHumNeverKnocksAndNeverBeats(GameTestHelper helper) {
        float most = 0;
        float swing = 0;
        int listened = 0;
        for (Ride whole : Ride.all()) {
            for (Vector3f ear : ears(whole.stop)) {
                Ride ride = new Ride(whole.stop, whole.top, whole.ticks);
                Listener listener = new Listener(ride.stop, ear);
                int fast = 0;
                for (int tick = 0; tick <= ride.ticks + 100; tick++) {
                    if (tick == ride.ticks + 1) {
                        ride.tick = 0;
                    }
                    ride.step();
                    Moment now = ride.show.at(1);
                    listener.listen(now);
                    String when = ", heard from " + ear + " at " + now.speed() + " of the speed of light, " + tick + " ticks into " + ride;
                    most = Math.max(most, listener.step);
                    helper.assertTrue(listener.step <= MOST_A_TICK, "an ear hears the hum change by " + listener.step + " in a tick" + when);
                    fast = now.rounds() >= 1 ? fast + 1 : 0;
                    if (fast > 2 * Listener.WINDOW) {
                        swing = Math.max(swing, listener.swing());
                        helper.assertTrue(listener.swing() <= STEADY, "the hum swings by " + listener.swing() + when);
                        listened++;
                    }
                }
            }
        }
        ActualGenerators.LOGGER.info("[hum] one ear hears it change by {} in a tick at most, and swing by {} with a light that comes by once a second and more", most, swing);
        helper.assertTrue(listened > 5000, "the rig: a fast light was listened to for " + listened + " ticks");
        helper.succeed();
    }

    /**
     * A ring that stays at one speed, each speed there is: nothing in its hum goes up and down once a second or more often, and slower than that it is one soft swell a round.
     */
    @GameTest(template = EMPTY)
    public static void aSteadyRingHasASteadyHum(GameTestHelper helper) {
        float deepest = 0;
        for (int stop = MIN_STOP; stop <= MAX_STOP; stop++) {
            for (Vector3f ear : ears(stop)) {
                for (double rounds : new double[]{0.03, 0.05, 0.08, 0.1, 0.15, 0.2, 0.25, 0.3, 0.4, 0.5, 0.6, 0.7, 0.8, 0.9, 0.95, 1, 1.2, 1.5, 2, 2.5, 3, 5, 10, 20, 24}) {
                    double speed = rounds / BeamLight.rounds(1, RingLight.of(stop).round());
                    BeamShow show = new BeamShow(RingLight.of(stop).round());
                    Listener listener = new Listener(stop, ear);
                    int turns = 0;
                    float end = 1;
                    boolean rising = true;
                    int all = (int) Math.min(4000, 60 + 5 * 20 / rounds);
                    for (int tick = 0; tick < all; tick++) {
                        if (tick % 40 == 0) {
                            show.hear(new BeamNews((float) speed, (float) speed, 40, BeamNews.What.NOTHING), () -> 1F);
                        }
                        show.tick(false);
                        listener.listen(show.at(1));
                        float swell = listener.played.swell();
                        if (rising ? swell > end : swell < end) {
                            end = swell;
                        } else if (Math.abs(swell - end) > 0.05F) {
                            turns += tick > 60 ? 1 : 0;
                            rising = !rising;
                            end = swell;
                        }
                        deepest = Math.max(deepest, 1 - swell);
                        String when = ", heard from " + ear + " at " + speed + " of the speed of light in a ring of " + show.at(0).round() + " blocks";
                        helper.assertTrue(listener.step <= MOST_A_TICK, "an ear hears the hum change by " + listener.step + " in a tick" + when);
                        helper.assertTrue(rounds < 1 || tick < 60 || listener.swing() <= STEADY, "the hum swings by " + listener.swing() + " " + rounds + " times a second" + when);
                    }
                    // Louder and softer once a round, and the one it was in when the counting began.
                    helper.assertTrue(turns <= 2 * 5 + 2, "the hum turns " + turns + " times in five rounds, heard from " + ear + " at " + speed);
                }
            }
        }
        helper.assertTrue(deepest > 0.4F, "the rig: a slow light is heard coming by, and not by " + deepest);
        helper.succeed();
    }

    /**
     * What is heard of a ring is what is seen of it: the swell of a slow light is loudest when that is nearest to the ear, and the tone goes by its speed alone, the
     * same in every ring: from the lowest at rest to two octaves above it, by the root of the speed.
     */
    @GameTest(template = EMPTY)
    public static void theHumGoesWithTheLight(GameTestHelper helper) {
        int swells = 0;
        for (int stop = MIN_STOP; stop <= MAX_STOP; stop++) {
            RingLight ring = RingLight.of(stop);
            double round = ring.round();
            for (Vector3f ear : ears(stop)) {
                double nearest = 0;
                double farthest = 0;
                for (double place = 0; place < round; place += 0.1) {
                    nearest = ring.at(place).distance(ear) < ring.at(nearest).distance(ear) ? place : nearest;
                    farthest = ring.at(place).distance(ear) > ring.at(farthest).distance(ear) ? place : farthest;
                }
                for (double rounds : new double[]{0.003, 0.02, 0.07, 0.18, 0.35}) {
                    double speed = rounds / BeamLight.rounds(1, round);
                    BeamHum near = BeamHum.of(ring, lit(ring, nearest, speed), ear);
                    BeamHum far = BeamHum.of(ring, lit(ring, farthest, speed), ear);
                    helper.assertTrue(near.swell() > 0.999F, "the hum is " + near.swell() + " loud with the light beside " + ear);
                    helper.assertTrue(far.swell() < near.swell() && far.swell() >= 0.5F, "the hum is " + far.swell() + " loud with the light farthest from " + ear);
                    swells += far.swell() < 0.7F ? 1 : 0;
                    helper.assertTrue(near.from().distance(ring.at(nearest)) < far.from().distance(ring.at(nearest)), "the hum does not come from the light's side, heard from " + ear);
                }
            }
        }
        helper.assertTrue(swells > 30, "the rig: only " + swells + " swells were heard");
        for (Ride ride : Ride.all()) {
            Listener listener = new Listener(ride.stop, ears(ride.stop).getFirst());
            for (int tick = 0; tick < ride.ticks; tick++) {
                ride.step();
                Moment now = ride.show.at(1);
                listener.listen(now);
                helper.assertTrue(Math.abs(listener.played.pitch() - tone(now.speed())) < 1.0E-3, "at " + now.speed() + " of the speed of light the hum is as high as "
                        + listener.played.pitch() + " and not " + tone(now.speed()) + ", " + tick + " ticks into " + ride);
            }
        }
        helper.succeed();
    }

    /** What a ring is heard at with a particle this fast: the whole range the game plays, and the root of the speed in it. */
    private static double tone(double speed) {
        return Math.min(2, 0.5 + 1.5 * Math.sqrt(speed / 0.99));
    }

    /**
     * Every recipe in every ring that is fast enough for it, with no upgrade and with all of them, twice in a row: the hum goes up in every tick from rest to the collision, is what
     * the particle's speed makes it in each of them, and is the same in every ring. Right after a collision it is on its way down for a second at most. With nothing
     * more to collide it goes down the way it came up.
     */
    @GameTest(template = EMPTY)
    public static void everyRecipeIsHeardSpinningUpOverItsWholeBatch(GameTestHelper helper) {
        List<MultiblockPlan> rings = MultiblockPlan.of(ModBlocks.plant(ChemicalRecipe.Kind.COLLIDING)).sizes();
        helper.assertValueEqual(rings.size(), MAX_STOP, "the rig: sizes of the ring");
        int rides = 0;
        int shortest = Integer.MAX_VALUE;
        for (RecipeHolder<ChemicalRecipe> holder : helper.getLevel().getRecipeManager().getAllRecipesFor(ChemicalRecipe.Kind.COLLIDING.type())) {
            ChemicalRecipe recipe = holder.value();
            double top = BeamSpeed.ofLight(recipe.beam());
            Map<Integer, float[]> elsewhere = new HashMap<>();
            for (int stop = MIN_STOP; stop <= MAX_STOP; stop++) {
                if (recipe.beam() > ParticleColliderBlockEntity.sliderTop(stop)) {
                    continue;
                }
                int bare = rings.get(stop - 1).bare().figures(MultiblockPlan.choice(recipe)).ticks();
                for (int times : new int[]{1, 3, 9}) {
                    int ticks = Math.ceilDiv(bare, times);
                    Ride ride = new Ride(stop, top, ticks);
                    Listener listener = new Listener(stop, ears(stop).getFirst());
                    shortest = Math.min(shortest, ticks);
                    rides++;
                    for (int batch = 1; batch <= 2; batch++) {
                        String what = "batch " + batch + " of " + holder.id().getPath() + ", " + ride;
                        ride.tick = 0;
                        float[] pitches = new float[ticks + 1];
                        pitches[0] = batch == 1 ? ParticleColliderBlockEntity.SLOWEST_PITCH : 2;
                        boolean caught = batch == 1;
                        for (int tick = 1; tick <= ticks; tick++) {
                            ride.step();
                            listener.listen(ride.show.at(1));
                            float pitch = pitches[tick] = listener.played.pitch();
                            caught |= pitch <= tone(ride.speed(tick)) + 1.0E-3;
                            helper.assertTrue(caught || tick < 20 && pitch < pitches[tick - 1], what + ": a second after the last collision the hum is still on its way down, at " + pitch);
                            helper.assertTrue(pitch >= tone(ride.speed(tick - 1)) - 1.0E-3 && (!caught || pitch <= tone(ride.speed(tick)) + 1.0E-3), what + ": in tick " + tick
                                    + " the hum is as high as " + pitch + " and the particle's speed makes it " + tone(ride.speed(tick)));
                            helper.assertTrue(!caught || pitch > pitches[tick - 1] || pitches[tick - 1] > tone(ride.speed(tick - 1)) + 1.0E-3, what + ": the hum stands at " + pitch
                                    + " in tick " + tick);
                        }
                        helper.assertTrue(Math.abs(pitches[ticks] - tone(0.99 * bare / 6000)) < 1.0E-3, what + ": at the collision the hum is as high as " + pitches[ticks] + " and not "
                                + tone(0.99 * bare / 6000));
                        float[] other = batch == 1 ? elsewhere.putIfAbsent(ticks, pitches) : null;
                        helper.assertTrue(other == null || Arrays.equals(other, pitches), what + ": another ring sounds different");
                        // The collision itself.
                        ride.step();
                        listener.listen(ride.show.at(1));
                    }
                    for (int since = 0; since < 240; since++) {
                        ride.coast(since, top, false);
                        listener.listen(ride.show.at(1));
                        double wanted = tone(ride.show.at(1).speed());
                        helper.assertTrue(Math.abs(listener.played.pitch() - wanted) < 0.03, holder.id().getPath() + ", " + ride + ": running down the hum is as high as "
                                + listener.played.pitch() + " after " + since + " ticks, and the speed makes it " + wanted);
                    }
                }
            }
        }
        ActualGenerators.LOGGER.info("[hum] {} recipes in their rings are heard spinning up, the shortest in {} ticks", rides, shortest);
        helper.assertTrue(rides > 45 && shortest >= ParticleColliderBlockEntity.RIDE_TICKS, "the rig: " + rides + " rides, the shortest of " + shortest + " ticks");
        helper.succeed();
    }

    private static Moment lit(RingLight ring, double phase, double speed) {
        return new Moment(phase, 10_000, ring.round(), speed, 1, 10_000, 1, 1, 1);
    }
}
