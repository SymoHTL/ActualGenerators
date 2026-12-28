package dev.symo.actualgenerators.processing;

import dev.symo.actualgenerators.machine.HeardMachines;

import java.util.function.Supplier;

/**
 * What one Particle Collider's light is doing, from tick to tick, on what the server last said of it ({@link BeamNews}). Without a class
 * of the client in it, so that a gametest can watch it: a ring at rest shows nothing, one that is held fades as its beam falls, and one
 * nothing is heard of any more goes out.
 */
public final class BeamShow {
    /** As long as its hum is heard without news, and no longer. */
    private static final int SILENCE = HeardMachines.QUIET_AFTER;
    /** The light is there at once and goes out over this share of itself a tick. */
    private static final float FADE = 0.14F;
    private static final int LONG_AGO = 1 << 20;

    private final double round;
    private BeamNews news = new BeamNews(0, 0, 1, false, BeamNews.What.NOTHING);
    private int heard;
    private boolean inserted;
    private double phase;
    private double pace;
    private float light;
    private float lightBefore;
    private int sinceInsertion = LONG_AGO;
    private int sinceHit = LONG_AGO;
    private int seed;
    private float flash;
    private float shake;

    /** @param round blocks once round the ring */
    public BeamShow(double round) {
        this.round = round;
    }

    /**
     * What a frame shows.
     *
     * @param phase      where the first bunch is, in blocks from the detector; the second is as far the other way
     * @param light      how strong all of the ring's light is
     * @param sinceWave  ticks since a particle was let in
     * @param sinceHit   ticks since the last collision
     * @param flash      how bright that one may be
     * @param shake      what of its shake is left
     * @param seed       which of the endless number of collisions it was
     */
    public record Moment(double phase, double round, double pace, float light, boolean inserted, double sinceWave, double sinceHit,
                         float flash, float shake, int seed) {
        public boolean collides() {
            return sinceHit < CollisionLight.TICKS;
        }

        public boolean dark() {
            return light <= 0 && !collides();
        }
    }

    /** @param flashShare how bright a collision may flash just now ({@link BeamLight.Flashes}); asked only for a collision */
    public void hear(BeamNews said, Supplier<Float> flashShare) {
        news = said;
        heard = 0;
        pace = BeamLight.pace(said.now());
        if (said.what() == BeamNews.What.COLLISION) {
            // Both bunches are in the detector now, and nobody sees the jump behind the flash.
            phase = 0;
            shake = BeamLight.shakeAfter(sinceHit);
            flash = flashShare.get();
            sinceHit = 0;
            seed++;
            // What becomes of the ring now the next beat says: lots at full speed follow one another without a dip in its light.
            return;
        }
        inserted = said.inserted();
        if (said.what() == BeamNews.What.INSERTION) {
            sinceInsertion = 0;
        }
    }

    public void tick() {
        phase = (phase + pace) % round;
        heard++;
        double speed = news.speedAfter(heard);
        pace = BeamLight.pace(speed);
        lightBefore = light;
        float wanted = heard > SILENCE ? 0 : BeamLight.strength(speed);
        light = Math.max(wanted, light - FADE);
        sinceInsertion = Math.min(LONG_AGO, sinceInsertion + 1);
        sinceHit = Math.min(LONG_AGO, sinceHit + 1);
    }

    /** What is seen {@code partial} of a tick after the last one. */
    public Moment at(float partial) {
        return new Moment((phase + pace * partial) % round, round, pace, lightBefore + (light - lightBefore) * partial, inserted,
                sinceInsertion + partial, sinceHit + partial, flash, shake, seed);
    }

    /** Nothing is seen of it and nothing will be without news. */
    public boolean over() {
        return heard > SILENCE && light <= 0 && lightBefore <= 0 && sinceHit >= CollisionLight.TICKS;
    }
}
