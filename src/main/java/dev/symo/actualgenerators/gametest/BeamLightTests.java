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
import dev.symo.actualgenerators.processing.CollisionLight.Track;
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

    private record Quad(Vector3f[] corners, float[] alphas) {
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
            if (corners.size() == 4) {
                all.add(new Quad(corners.toArray(Vector3f[]::new), new float[]{alphas.get(0), alphas.get(1), alphas.get(2), alphas.get(3)}));
                corners.clear();
                alphas.clear();
            }
        }
    }

    private static Moment running(RingLight ring, double phase, double speed) {
        return new Moment(phase, ring.round(), BeamLight.pace(speed), 1, true, LONG_AGO, LONG_AGO, 1, 1, 0);
    }

    private static double top(int stop) {
        return BeamSpeed.ofLight(ParticleColliderBlockEntity.topAt(stop));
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
                ring.faces(RingLight.over(quads, facing, shape.across()), running(ring, 0, top(stop)), LIFT);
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
     * The bunches go through the tube and through nothing else, without a jump and once round; both are in the middle of the detector at the
     * same time, and meet once more right across the ring.
     */
    @GameTest(template = EMPTY)
    public static void theBunchesStayInTheTubeAndMeetInTheDetector(GameTestHelper helper) {
        for (int stop = MIN_STOP; stop <= MAX_STOP; stop++) {
            PlantShape shape = PlantShape.ring(stop);
            RingLight ring = RingLight.of(stop);
            String what = "the ring " + shape.across() + " blocks across";
            helper.assertTrue(ring.at(0).distance(CollisionLight.middle(shape.across())) < 1.0E-3F, what + " starts in the detector, not at " + ring.at(0));
            helper.assertTrue(shape.partAt(shape.across() / 2, 2, 1) == Part.DETECTOR, "the detector is above the middle of its box");
            Set<BlockPos> passed = new HashSet<>();
            double step = 0.05;
            for (double place = 0; place < ring.round(); place += step) {
                Vector3f one = ring.at(place);
                Vector3f other = ring.at(-place);
                BlockPos block = BlockPos.containing(new Vec3(one));
                Part part = shape.partAt(block.getX(), block.getY(), block.getZ());
                helper.assertTrue(part == Part.TUBE || part == Part.INSIDE, what + ": after " + place + " blocks a bunch is in " + part + " at " + one);
                passed.add(block);
                float went = one.distance(ring.at(place + step));
                helper.assertTrue(went > 0.9 * step && went < 1.1 * step, what + ": a bunch goes " + went + " in a step of " + step + " at " + one);
                helper.assertTrue(Math.abs(one.x + other.x - shape.across()) < 1.0E-2F && Math.abs(one.z - other.z) < 1.0E-2F,
                        what + ": one bunch is at " + one + " and the other at " + other);
            }
            Vector3f across = ring.at(ring.round() / 2);
            helper.assertTrue(Math.abs(across.x - shape.across() / 2.0F) < 1.0E-2F && across.z > shape.deep() - 2, what + ": they meet again at " + across);
            long tube = BlockPos.betweenClosedStream(0, 1, 0, shape.across() - 1, 1, shape.deep() - 1)
                    .filter(pos -> shape.partAt(pos.getX(), 1, pos.getZ()) == Part.TUBE).count();
            helper.assertValueEqual((long) passed.size(), tube + 1, what + ": blocks passed, the inside of the detector's box among them");
        }
        helper.succeed();
    }

    /**
     * Slow, they are two lights and the ring between them is dark; the faster, the nearer to one band; at the ring's top speed it is one.
     * No spot flashes more than three times a second at any speed: by then the band has no dark place left.
     */
    @GameTest(template = EMPTY)
    public static void theFasterTheNearerToOneBandOfLight(GameTestHelper helper) {
        for (int stop = MIN_STOP; stop <= MAX_STOP; stop++) {
            double round = RingLight.of(stop).round();
            float before = 0;
            for (int thousandth = 0; thousandth <= 1000; thousandth += 5) {
                double pace = BeamLight.pace(thousandth / 1000.0);
                float darkest = 1;
                float brightest = 0;
                for (double place = 0; place < round; place += 0.25) {
                    float tube = BeamLight.tube(place, round / 4, round, pace);
                    float magnet = BeamLight.magnet(place, round / 4, round, pace);
                    helper.assertTrue(tube >= 0 && tube <= 1 && magnet >= 0 && magnet <= 1, "brightness of " + tube + " and " + magnet);
                    darkest = Math.min(darkest, tube);
                    brightest = Math.max(brightest, tube);
                }
                String what = "at " + thousandth + " thousandths of light's speed on a way of " + round;
                double passes = BeamLight.passes(pace, round);
                helper.assertTrue(passes <= 3 || brightest - darkest < 1.0E-4F, what + " a spot is passed " + passes
                        + " times a second and goes from " + darkest + " to " + brightest);
                float closed = BeamLight.closure(pace, round);
                helper.assertTrue(closed >= before, what + " it is less of a band than slower");
                before = closed;
                if (thousandth <= 200) {
                    helper.assertTrue(darkest < 0.01F && brightest > 0.8F, what + " two bunches are seen: " + darkest + " to " + brightest);
                }
            }
            helper.assertTrue(BeamLight.closure(BeamLight.pace(top(stop)), round) >= 1, "at its top speed the ring of " + round + " blocks is one band");
        }
        helper.assertTrue(BeamLight.strength(0) == 0, "nothing is seen of a particle at rest");
        helper.succeed();
    }

    /** A ring at rest is dark; one whose beam falls is seen to slow down and goes out with it; one nothing is heard of goes out too. */
    @GameTest(template = EMPTY)
    public static void aRingIsLitAsLongAsItRuns(GameTestHelper helper) {
        BeamShow show = new BeamShow(RingLight.of(2).round());
        show.tick();
        helper.assertTrue(show.at(0.5F).dark(), "a ring that never ran is dark");
        BeamNews full = new BeamNews(0.875F, 0.875F, 1, true, BeamNews.What.NOTHING);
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
                show.hear(new BeamNews(0.875F * (fall - tick) / fall, 0.875F * (fall - tick - 40) / fall, 40, false, BeamNews.What.NOTHING), () -> 1F);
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
        // A collision brings both bunches into the detector and is seen for less than the second to the next one.
        show.hear(full, () -> 1F);
        for (int tick = 0; tick < 17; tick++) {
            show.tick();
        }
        show.hear(new BeamNews(0.875F, 0.875F, 1, false, BeamNews.What.COLLISION), () -> 0.25F);
        Moment hit = show.at(0);
        helper.assertTrue(hit.phase() == 0 && hit.sinceHit() == 0 && hit.collides() && hit.flash() == 0.25F, "a collision: " + hit);
        for (int tick = 0; tick < WorkSound.STRIKE_TICKS - 1; tick++) {
            show.tick();
        }
        helper.assertTrue(!show.at(0).collides(), "and it is over before the next can come");
        helper.succeed();
    }

    /**
     */
    @GameTest(template = EMPTY)
    public static void aCollisionIsCalm(GameTestHelper helper) {
        int collisions = 2000;
        int all = 0;
        int near = 0;
        int warm = 0;
        int curled = 0;
        for (int hit = 1; hit <= collisions; hit++) {
            List<Track> tracks = CollisionLight.tracks(hit);
            helper.assertTrue(tracks.size() >= 5 && tracks.size() <= 8, "collision " + hit + " has " + tracks.size() + " tracks");
            helper.assertTrue(tracks.equals(CollisionLight.tracks(hit)), "collision " + hit + " is another one in the next frame");
            for (Track track : tracks) {
                helper.assertTrue(track.length() > 2 && track.length() <= 6, "collision " + hit + ": a track goes " + track.length() + " blocks");
                near += track.length() <= 4 ? 1 : 0;
            }
            all += tracks.size();
            long warmOnes = tracks.stream().filter(Track::warm).count();
            long curls = tracks.stream().filter(track -> track.bend() > 2).count();
            helper.assertTrue(warmOnes <= 1 && curls <= 1, "collision " + hit + " has " + warmOnes + " warm tracks and " + curls + " that curl");
            warm += (int) warmOnes;
            curled += (int) curls;
        }
        helper.assertTrue(near >= 0.6 * all, "of " + all + " tracks " + near + " end within 4 blocks");
        helper.assertTrue(warm > 0 && warm < 0.4 * collisions, "of " + collisions + " collisions " + warm + " have a warm track");
        helper.assertTrue(curled > 0 && curled < 0.3 * collisions, "of " + collisions + " collisions " + curled + " have a track that curls");
        for (float ticks = 0; ticks < CollisionLight.TICKS; ticks += 0.25F) {
            helper.assertTrue(CollisionLight.flash(ticks) < 1.5F, "the flash is " + CollisionLight.flash(ticks) + " blocks to every side after "
                    + ticks + " ticks, and the detector 1.5");
        }

        // And the same of what is drawn: from the front, where a track lies as it is.
        int across = PlantShape.ring(1).across();
        RingLight ring = RingLight.of(1);
        Vector3f middle = CollisionLight.middle(across);
        int most = 0;
        for (int hit = 1; hit <= 200; hit++) {
            for (int ticks = 0; ticks < CollisionLight.TICKS; ticks++) {
                Quads quads = new Quads();
                Moment moment = new Moment(0, ring.round(), BeamLight.pace(top(1)), 1, true, LONG_AGO, ticks, 1, 1, hit);
                CollisionLight.write(quads, new Vector3f(middle.x, middle.y, -40), across, ring, moment, LIFT);
                most = Math.max(most, quads.all.size());
                for (Quad quad : quads.all) {
                    for (Vector3f corner : quad.corners()) {
                        helper.assertTrue(Math.hypot(corner.x - middle.x, corner.y - middle.y) < 7.5 && corner.y > 0,
                                "collision " + hit + " is seen at " + corner + " after " + ticks + " ticks");
                    }
                }
            }
        }
        ActualGenerators.LOGGER.info("[light] quads at most of a collision by itself: {}", most);
        helper.assertTrue(most <= 400, "a collision by itself is " + most + " quads");
        helper.succeed();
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
                // The one before the last is as near to one band as it gets while the bunches are still told apart.
                double nearly = Math.sqrt(2.9 / BeamLight.passes(BeamLight.pace(1), ring.round()));
                for (double speed : new double[]{0.02, 0.1, 0.3, 0.45, nearly, top(stop)}) {
                    for (double phase = 0; phase < ring.round(); phase += 3.7) {
                        for (int since = -1; since < 20; since += since < 0 ? 1 : 3) {
                            Moment moment = new Moment(phase, ring.round(), BeamLight.pace(speed), 1, true, phase, since < 0 ? LONG_AGO : since, 1, 1, stop);
                            Quads quads = new Quads();
                            ring.write(quads, eye, moment, LIFT);
                            int light = quads.all.size();
                            CollisionLight.write(quads, eye, shape.across(), ring, moment, LIFT);
                            helper.assertTrue(quads.wrong.isEmpty() && quads.corners.isEmpty(), "seen from " + eye + " at " + moment + ": " + quads.wrong);
                            helper.assertTrue(quads.all.size() > light == (since >= 0 && since < CollisionLight.TICKS), "a collision is seen at " + moment);
                            most.merge(BeamLight.closure(moment.pace(), ring.round()) >= 1 ? "one band" : "two bunches", light, Math::max);
                            most.merge("colliding", quads.all.size(), Math::max);
                        }
                    }
                }
            }
            ActualGenerators.LOGGER.info("[light] quads at most of a ring {} blocks across: {}", shape.across(), most);
            helper.assertTrue(Math.max(most.get("one band"), most.get("two bunches")) <= 1600 && most.get("colliding") <= 1900,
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
