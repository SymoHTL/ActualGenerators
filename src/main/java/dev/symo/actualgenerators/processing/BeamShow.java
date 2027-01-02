package dev.symo.actualgenerators.processing;

import dev.symo.actualgenerators.machine.HeardMachines;
import net.minecraft.util.Mth;

import java.util.function.Supplier;

/**
 * What one Particle Collider's light is doing, from tick to tick, on what the server last said of it ({@link BeamNews}): how fast it goes and
 * what of the ring is lit go by the particle's speed then, and by nothing else. Where it is adds up tick by tick and is never worked out of a speed
 * and a time, so nothing that changes its pace makes it jump. Without a class of the client in it, so that a gametest
 * can watch it: a ring at rest shows nothing, one that is held slows down with its particle, and one nothing is heard of any more goes out.
 */
public final class BeamShow {
    /** As long as its hum is heard without news, and no longer. */
    private static final int SILENCE = HeardMachines.QUIET_AFTER;
    /** The light is there at once and goes out over this share of itself a tick. */
    private static final float FADE = 0.14F;
    private static final int LONG_AGO = 1 << 20;
    private static final int A_SECOND = 20;
    /** A light so faint is at rest still, and comes out of the detector when it is seen. */
    private static final float UNSEEN = 0.01F;

    private final double round;
    private BeamNews news = new BeamNews(0, 0, 1, BeamNews.What.NOTHING);
    private int heard;
    private double phase;
    /** Blocks it has gone since it was in the detector; who comes by a ring that runs sees a light that has been round. */
    private double came = LONG_AGO;
    private double speed;
    private double speedBefore;
    private double pace;
    /** Who looks has the game's flashes hidden. */
    private boolean calm;
    private float light;
    private float lightBefore;
    private int sinceHit = LONG_AGO;
    /** Ticks since the light as it is shown came by so often that it flashes as much as it may. */
    private int sinceBusy = LONG_AGO;
    private float flash;
    private float waves;
    private float shake;

    /** @param round blocks once round the ring */
    public BeamShow(double round) {
        this.round = round;
    }

    /**
     * What a frame shows.
     *
     * @param phase    where the light is, in blocks from the detector
     * @param came     blocks it has gone since it was in the detector: nothing of it is further behind
     * @param speed    the particle's share of the speed of light
     * @param light    how strong all of the ring's light is
     * @param sinceHit ticks since the last particle was let in and they collided
     * @param flash    how bright the detector may flash at that
     * @param waves    how bright what runs out from there may be
     * @param shake    what of its shake is left
     */
    public record Moment(double phase, double came, double round, double speed, float light, double sinceHit, float flash, float waves, float shake) {
        /** How often a second the light comes round, whoever looks. */
        public double rounds() {
            return BeamLight.rounds(speed, round);
        }

        /** Whether it has come by there on its way out of the detector. */
        boolean hasBeen(double behind) {
            return behind <= came + 1.0E-6;
        }

        /** All of the ring is lit alike, and no light is seen to come by any more. */
        public boolean even() {
            return rounds() >= BeamLight.EVEN && hasBeen(round);
        }

        public boolean collides() {
            return sinceHit < CollisionLight.TICKS;
        }

        public boolean dark() {
            return light <= 0 && !collides();
        }
    }

    /** @param flashShare how bright a collision may flash just now ({@link BeamLight.Flashes}); asked only for a collision */
    public void hear(BeamNews said, Supplier<Float> flashShare) {
        boolean anew = said.now() < 0.5 * news.speedAfter(heard);
        news = said;
        heard = 0;
        if (said.what() == BeamNews.What.COLLISION) {
            // The light goes on from where it is: put into the detector, it would come by every place once more than its speed says.
            shake = BeamLight.shakeAfter(sinceHit);
            flash = flashShare.get();
            waves = sinceBusy < A_SECOND ? Math.min(flash, BeamLight.HUSHED) : flash;
            sinceHit = 0;
            // What becomes of the ring now the next beat says: lots at full speed follow one another without a dip in its light.
            return;
        }
        if (anew) {
            // The next particle, from rest: nothing of the last one's light is left, and its own comes up with its speed.
            light = lightBefore = 0;
            speed = speedBefore = said.now();
            pace = BeamLight.pace(speed, round, calm);
        }
        if (anew || BeamLight.strength(BeamLight.rounds(said.now(), round)) < UNSEEN) {
            phase = came = BeamLight.DOOR;
        }
    }

    /** @param calm whether who looks has the game's flashes hidden: it is the same light then, and goes round once a second at most */
    public void tick(boolean calm) {
        this.calm = calm;
        phase = (phase + pace) % round;
        came += pace;
        heard++;
        speedBefore = speed;
        speed = news.speedAfter(heard);
        double paceBefore = pace;
        pace = BeamLight.pace(speed, round, calm);
        boolean busy = BeamLight.busy(A_SECOND * pace / round, A_SECOND * A_SECOND * (pace - paceBefore) / round);
        sinceBusy = busy ? 0 : Math.min(LONG_AGO, sinceBusy + 1);
        lightBefore = light;
        float wanted = heard > SILENCE ? 0 : BeamLight.strength(BeamLight.rounds(speed, round));
        light = Math.max(wanted, light - FADE);
        sinceHit = Math.min(LONG_AGO, sinceHit + 1);
    }

    /** What is seen {@code partial} of a tick after the last one. */
    public Moment at(float partial) {
        return new Moment((phase + pace * partial) % round, came + pace * partial, round, Mth.lerp(partial, speedBefore, speed),
                Mth.lerp(partial, lightBefore, light), sinceHit + partial, flash, waves, shake);
    }

    /** Nothing is seen of it and nothing will be without news. */
    public boolean over() {
        return heard > SILENCE && light <= 0 && lightBefore <= 0 && sinceHit >= CollisionLight.TICKS;
    }
}
