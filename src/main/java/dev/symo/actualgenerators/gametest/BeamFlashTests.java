package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.gametest.BeamLightTests.Ride;
import dev.symo.actualgenerators.machine.BeamSpeed;
import dev.symo.actualgenerators.machine.WorkSound;
import dev.symo.actualgenerators.processing.BeamLight;
import dev.symo.actualgenerators.processing.BeamNews;
import dev.symo.actualgenerators.processing.BeamShow;
import dev.symo.actualgenerators.processing.BeamShow.Moment;
import dev.symo.actualgenerators.processing.CollisionLight;
import dev.symo.actualgenerators.processing.ParticleColliderBlockEntity;
import dev.symo.actualgenerators.processing.RingLight;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicInteger;

import static dev.symo.actualgenerators.processing.ChemicalPlantBlockEntity.MAX_STOP;
import static dev.symo.actualgenerators.processing.ChemicalPlantBlockEntity.MIN_STOP;

/**
 * How often a place of a Particle Collider's ring flashes. Flashes can bring on a fit, and the measure held to be safe is the one of the web's guidelines for
 * that (WCAG 2.3.1): three in any second at most, where a flash is a pair of opposite changes of a tenth and more of the most light a screen gives,
 * with the darker end of them under 0.8 of it. So what the ring is made of is worked out here as a screen shows it, a 240th of a second at a time.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class BeamFlashTests {
    private static final String EMPTY = "empty";
    /** What a change is a flash from on, and the light from which on nothing is one. */
    private static final float CHANGE = 0.1F;
    private static final float BRIGHT = 0.8F;
    private static final int MOST = 3;
    private static final int A_SECOND = 20;
    /** Looks a tick: 240 a second. */
    private static final int LOOKS = 12;
    private static final double LONG_AGO = 10_000;
    /** What may stand behind the light: how bright a grey, as it is written and not as it shines. */
    private static final float[] GROUNDS = {0, 0.25F, 0.5F, 0.75F, 1};

    private BeamFlashTests() {
    }

    // ------------------------------------------------------------------ as a screen shows it

    /** The light of what is written as so much of all a screen gives, 0 to 1, in steps fine enough for a thousandth of it. */
    private static final float[] SHINES = new float[4097];

    static {
        for (int i = 0; i < SHINES.length; i++) {
            double written = i / (double) (SHINES.length - 1);
            SHINES[i] = (float) (written <= 0.04045 ? written / 12.92 : Math.pow((written + 0.055) / 1.055, 2.4));
        }
    }

    private static float shines(float written) {
        return SHINES[(int) (Math.clamp(written, 0.0F, 1.0F) * (SHINES.length - 1) + 0.5F)];
    }

    /** One colour drawn over another, as the game draws a light. */
    private static final class Screen {
        private float red;
        private float green;
        private float blue;

        private Screen on(float ground) {
            red = green = blue = ground;
            return this;
        }

        private void draw(float red, float green, float blue, float alpha) {
            this.red += (red - this.red) * alpha;
            this.green += (green - this.green) * alpha;
            this.blue += (blue - this.blue) * alpha;
        }

        /** The beam in the middle of the tube. */
        private Screen beam(float bright) {
            RingLight.beam((x, y, z, red, green, blue, alpha) -> draw(red, green, blue, alpha), ORIGIN, Direction.UP, 0, bright);
            return this;
        }

        /** The glass right beside it. */
        private Screen glass(float bright, float wave) {
            RingLight.glass((x, y, z, red, green, blue, alpha) -> draw(red, green, blue, alpha), ORIGIN, Direction.UP, 0, bright, RingLight.atTheBeam(wave));
            return this;
        }

        /** The line of a collision's wave, with so much of it left there. */
        private Screen line(float alpha) {
            draw(0.86F, 0.97F, 1, alpha);
            return this;
        }

        /** Relative luminance. */
        private float light() {
            return 0.2126F * shines(red) + 0.7152F * shines(green) + 0.0722F * shines(blue);
        }
    }

    private static final Vector3f ORIGIN = new Vector3f();

    /** Counts the flashes of one place. */
    private static final class Flicker {
        private final double[] turns = new double[2 * MOST + 2];
        private int turned;
        private float low = Float.MAX_VALUE;
        private float high = -Float.MAX_VALUE;
        /** 1 after it got brighter, -1 after it got darker, 0 before either. */
        private int way;

        /** @return how many there were in the second up to now, asked when one is over and else 0 */
        private int next(double tick, float light) {
            if (way <= 0) {
                low = Math.min(low, light);
                if (light - low >= CHANGE && low < BRIGHT) {
                    way = 1;
                    high = light;
                    return turned(tick);
                }
            }
            if (way >= 0) {
                high = Math.max(high, light);
                if (high - light >= CHANGE && light < BRIGHT) {
                    way = -1;
                    low = light;
                    return turned(tick);
                }
            }
            return 0;
        }

        private int turned(double tick) {
            turns[turned++ % turns.length] = tick;
            int within = 0;
            for (int turn = 0; turn < Math.min(turned, turns.length); turn++) {
                within += turns[turn] > tick - A_SECOND ? 1 : 0;
            }
            return within / 2;
        }
    }

    // ------------------------------------------------------------------ never more than three a second

    /** What comes after the collision of a ride. */
    private enum Then {
        NEXT, COAST, HELD
    }

    /**
     * No place of a ring flashes more than three times in any second: in every ring, with the game's flashes shown and hidden, over whole climbs as short and as
     * long as they get, with the collision, its wave in the tube and the line of its shock wave before it, and then the next particle from rest, a
     * ring that runs down and one that is held again and again.
     */
    @GameTest(template = EMPTY)
    public static void noPlaceFlashesMoreThanThreeTimesASecond(GameTestHelper helper) {
        List<Watch> watches = new ArrayList<>();
        for (int stop = MIN_STOP; stop <= MAX_STOP; stop++) {
            double whole = BeamLight.rounds(1, RingLight.of(stop).round());
            for (boolean calm : new boolean[]{false, true}) {
                for (Then then : Then.values()) {
                    for (long tev : new long[]{1, 2, 7, 14, 100, ParticleColliderBlockEntity.sliderTop(MAX_STOP)}) {
                        double top = BeamSpeed.ofLight(tev);
                        int ticks = (int) Math.round(top / BeamSpeed.FASTEST * BeamSpeed.TICKS_TO_THE_FASTEST);
                        for (int lasts : new int[]{ParticleColliderBlockEntity.RIDE_TICKS, Math.ceilDiv(ticks, 9), Math.ceilDiv(ticks, 3), ticks}) {
                            watches.add(new Watch(stop, top, lasts, calm, then));
                        }
                    }
                    // So many rounds a second at the collision: the looks go over into each other there, and it comes on top of the light's own.
                    for (double rounds : new double[]{0.8, 1, 1.5, 1.9, 2, 2.1, 2.3, 2.5, 2.7, 2.9, 3, 3.2, 4, 7, 19, 20}) {
                        for (int lasts : new int[]{45, 210}) {
                            watches.add(new Watch(stop, rounds / whole, lasts, calm, then));
                        }
                    }
                }
            }
        }
        AtomicInteger most = new AtomicInteger();
        List<String> wrong = watches.parallelStream().map(watch -> watch.look(most)).filter(Objects::nonNull).sorted().toList();
        ActualGenerators.LOGGER.info("[flash] {} rides, at most {} flashes in a second at one place", watches.size(), most.get());
        wrong.stream().limit(12).forEach(line -> ActualGenerators.LOGGER.info("[flash] {}", line));
        helper.assertTrue(wrong.isEmpty(), wrong.size() + " of " + watches.size() + " rides flash too often: " + wrong.stream().limit(3).toList());
        helper.assertTrue(most.get() >= 2, "the rig: a light that passes is a flash, and " + most + " were counted");
        helper.succeed();
    }

    /** One ride and somebody who looks at every place of its ring. */
    private record Watch(int stop, double top, int ticks, boolean calm, Then then) {
        private String look(AtomicInteger most) {
            Ride ride = new Ride(stop, top, ticks);
            Eye eye = new Eye(ride.round, ticks > 1000 ? 3 : 1);
            String what = ride + (calm ? " with the flashes hidden, then " : ", then ") + then;
            int tick = 0;
            for (; tick <= ticks; tick++) {
                ride.step(calm);
                String wrong = eye.look(ride.show, tick, most);
                if (wrong != null) {
                    return wrong + " of " + what;
                }
            }
            int more = then == Then.NEXT ? Math.min(ticks, 200) : 300;
            ride.tick = 0;
            for (int after = 0; after < more; after++) {
                switch (then) {
                    case NEXT -> ride.step(calm);
                    case COAST -> ride.coast(after, top, calm);
                    case HELD -> {
                        // Three seconds without power, and driven back within two, as the machine does it.
                        int since = after % 100;
                        if (since < 60) {
                            ride.coast(since, top, calm);
                        } else {
                            if (since == 60) {
                                ride.show.hear(new BeamNews((float) (0.75 * top), (float) top, WorkSound.BEAT_TICKS, BeamNews.What.NOTHING), () -> 1F);
                            }
                            ride.show.tick(calm);
                        }
                    }
                }
                String wrong = eye.look(ride.show, tick + after, most);
                if (wrong != null) {
                    return wrong + " of " + what;
                }
            }
            return null;
        }
    }

    /** Looks at every place of a ring, at the beam and at the glass beside it, and at the detector's flash. */
    private static final class Eye {
        private static final float[] BEHIND = {0.1F, 0.5F, 0.9F};
        private final double round;
        private final double[] places;
        private final Flicker[][] seen;
        private final Flicker flash = new Flicker();
        private final Screen screen = new Screen();

        private Eye(double round, double apart) {
            this.round = round;
            places = new double[(int) ((round - 2 * BeamLight.DOOR) / apart)];
            seen = new Flicker[places.length][2 * BEHIND.length];
            for (int place = 0; place < places.length; place++) {
                places[place] = BeamLight.DOOR + (place + 0.5) * apart;
                for (int one = 0; one < seen[place].length; one++) {
                    seen[place][one] = new Flicker();
                }
            }
        }

        private String look(BeamShow show, int tick, AtomicInteger most) {
            for (int part = 0; part < LOOKS; part++) {
                Moment now = show.at(part / (float) LOOKS);
                double at = tick + part / (double) LOOKS;
                for (int place = 0; place < places.length; place++) {
                    float bright = RingLight.tube(places[place], now);
                    float wave = RingLight.wave(places[place], now);
                    float line = line(places[place], now);
                    for (int one = 0; one < seen[place].length; one++) {
                        screen.on(BEHIND[one / 2]);
                        int flashes = seen[place][one].next(at, (one % 2 == 0 ? screen.beam(bright) : screen.glass(bright, wave)).line(line).light());
                        if (flashes > 0) {
                            most.accumulateAndGet(flashes, Math::max);
                            if (flashes > MOST) {
                                return flashes + " flashes in the second up to tick " + tick + " " + places[place] + " blocks from the detector, the " + (one % 2 == 0 ? "beam" : "glass")
                                        + " over " + BEHIND[one / 2] + ", at " + now.rounds() + " rounds a second," + " in a ring";
                            }
                        }
                    }
                }
                float struck = now.collides() ? 0.95F * CollisionLight.bright(now.sinceHit()) * now.flash() : 0;
                screen.on(BEHIND[0]).draw(1, 1, 1, struck);
                if (flash.next(at, screen.light()) > MOST) {
                    return "the detector flashes too often in the second up to tick " + tick;
                }
            }
            return null;
        }

        /** What of the upright wave's line is before a place of the tube: it runs along that, as far as it reaches. */
        private float line(double place, Moment now) {
            if (!now.collides()) {
                return 0;
            }
            double off = Math.abs(Math.min(place, round - place) - CollisionLight.wave(now.sinceHit())) / CollisionLight.WAVE_WIDTH;
            return off >= 1 ? 0 : (float) ((1 - off) * CollisionLight.strength(now.sinceHit()) * now.waves());
        }
    }

    /** A pack's recipes may be so short that a ring collides every second, and keeps its speed: no place flashes more than three times a second then either. */
    @GameTest(template = EMPTY)
    public static void aRingThatCollidesEverySecondIsSafeAsWell(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        AtomicInteger most = new AtomicInteger();
        for (int stop = MIN_STOP; stop <= MAX_STOP; stop++) {
            double round = RingLight.of(stop).round();
            for (boolean calm : new boolean[]{false, true}) {
                for (double rounds : new double[]{0.3, 0.7, 1, 1.3, 1.5, 1.7, 1.9, 2, 2.1, 2.4, 2.6, 2.9, 3, 3.5, 5, 10, 19, 20, 24}) {
                    double speed = rounds / BeamLight.rounds(1, round);
                    BeamShow show = new BeamShow(round);
                    Eye eye = new Eye(round, 1);
                    String found = null;
                    for (int tick = 0; tick < 200 && found == null; tick++) {
                        if (tick % WorkSound.STRIKE_TICKS == 0) {
                            BeamNews.What what = tick == 0 ? BeamNews.What.NOTHING : BeamNews.What.COLLISION;
                            show.hear(new BeamNews((float) speed, (float) speed, 1, what), () -> calm ? BeamLight.Flashes.FAINT : 1F);
                        }
                        show.tick(calm);
                        found = eye.look(show, tick, most);
                    }
                    if (found != null) {
                        wrong.add(found + " of " + Math.round(round) + " blocks that collides every second" + (calm ? " with the flashes hidden" : ""));
                    }
                }
            }
        }
        helper.assertTrue(wrong.isEmpty(), wrong.size() + " rings flash too often: " + wrong.stream().limit(3).toList());
        helper.succeed();
    }

    // ------------------------------------------------------------------ what is seen at a speed

    private static Moment lit(double round, double phase, double rounds) {
        return new Moment(phase, LONG_AGO, round, rounds / BeamLight.rounds(1, round), 1, LONG_AGO, 1, 1, 1);
    }

    /**
     * What is seen goes by how often a second the light comes by, the same in every ring: up to twice it is one light and the ring is dark behind it, from three
     * times on no place changes by as much as a flash from one pass to the next and the ring gets the brighter the faster it goes, and from twenty
     * times on all of it is lit, evenly and fully. Between two and three the dark fills up, without a step.
     */
    @GameTest(template = EMPTY)
    public static void theRingFillsUpAsTheLightGetsFaster(GameTestHelper helper) {
        Screen screen = new Screen();
        float most = 0;
        for (int stop = MIN_STOP; stop <= MAX_STOP; stop++) {
            double round = RingLight.of(stop).round();
            float before = 0;
            for (int part = 5; part <= 2450; part++) {
                double rounds = part / 100.0;
                String when = " at " + rounds + " rounds a second in a ring of " + Math.round(round) + " blocks";
                float darkest = 1;
                float brightest = 0;
                for (double phase = 0; phase < round; phase += 0.25) {
                    float bright = RingLight.tube(round / 2, lit(round, phase, rounds));
                    darkest = Math.min(darkest, bright);
                    brightest = Math.max(brightest, bright);
                }
                helper.assertTrue(rounds > 2 || darkest == 0 && (brightest > 0.9F || rounds < 0.3), "one light in a dark ring goes from " + darkest + " to " + brightest + when);
                helper.assertTrue(darkest >= before && darkest - before < 0.02F, "the ring behind the light is " + darkest + " bright and was " + before + " a hundredth of a round slower" + when);
                helper.assertTrue(rounds <= 3 || rounds > 20 || darkest > before, "the ring gets no brighter" + when);
                helper.assertTrue(rounds < 20 || darkest == 1 && brightest == 1, "the ring is not lit all over, from " + darkest + " to " + brightest + when);
                before = darkest;
                if (rounds >= 3) {
                    for (float ground : GROUNDS) {
                        float beam = Math.abs(screen.on(ground).beam(brightest).light() - screen.on(ground).beam(darkest).light());
                        float glass = Math.abs(screen.on(ground).glass(brightest, 0).light() - screen.on(ground).glass(darkest, 0).light());
                        most = Math.max(most, Math.max(beam, glass));
                        helper.assertTrue(beam < CHANGE && glass < CHANGE, "a place over " + ground + " changes by " + beam + " in the beam and " + glass + " beside it" + when);
                    }
                }
            }
        }
        ActualGenerators.LOGGER.info("[flash] from three rounds a second on a place changes by {} at most", most);
        // 0.8 of the speed of light in the largest ring.
        helper.assertTrue(Math.abs(20 / BeamLight.rounds(1, RingLight.of(MAX_STOP).round()) - 0.8) < 0.02, "the largest ring is lit evenly from "
                + 20 / BeamLight.rounds(1, RingLight.of(MAX_STOP).round()) + " of the speed of light on");
        helper.succeed();
    }

    /**
     * With the game's flashes hidden it is the same picture, lit as the real speed says, but the light goes round once a second at most. Switched over while it
     * runs, again and again, it goes on from where it is.
     */
    @GameTest(template = EMPTY)
    public static void hiddenFlashesSlowTheLightAndNothingElse(GameTestHelper helper) {
        int slowed = 0;
        for (Ride shown : Ride.all()) {
            Ride hidden = new Ride(shown.stop, shown.top, shown.ticks);
            Ride switched = new Ride(shown.stop, shown.top, shown.ticks);
            for (int tick = 0; tick < shown.ticks; tick++) {
                shown.step(false);
                hidden.step(true);
                boolean calm = tick / 7 % 2 == 0;
                Moment left = switched.show.at(1);
                switched.step(calm);
                String when = ", " + tick + " ticks into " + shown;
                Moment one = shown.show.at(1);
                Moment other = hidden.show.at(1);
                helper.assertTrue(one.speed() == other.speed() && one.light() == other.light() && BeamLight.behind(one.rounds()) == BeamLight.behind(other.rounds()),
                        "with the flashes hidden it is lit as " + other + " and not as " + one + when);
                double went = other.came() - hidden.show.at(0).came();
                helper.assertTrue(20 * went / shown.round <= 1 + 1.0E-6, "with the flashes hidden the light comes round " + 20 * went / shown.round + " times a second" + when);
                helper.assertTrue(Math.abs(20 * went / shown.round - Math.min(1, other.rounds())) < 1.0E-3, "with the flashes hidden a slow light goes "
                        + 20 * went / shown.round + " rounds a second and not " + other.rounds() + when);
                slowed += one.rounds() > 1 ? 1 : 0;
                double jump = Mth.positiveModulo(switched.show.at(0).phase() - left.phase() + 1, shown.round) - 1;
                helper.assertTrue(Math.abs(jump) < 1.0E-3 || tick == 0, "the light jumps " + jump + " blocks when the flashes are switched" + when);
                double goes = switched.show.at(1).came() - switched.show.at(0).came();
                helper.assertTrue(Math.abs(goes - (calm ? went : one.came() - shown.show.at(0).came())) < 1.0E-3, "switched over it goes " + goes + " blocks a tick" + when);
            }
        }
        helper.assertTrue(slowed > 5000, "the rig: a light was slowed down for " + slowed + " ticks");
        helper.succeed();
    }
}
