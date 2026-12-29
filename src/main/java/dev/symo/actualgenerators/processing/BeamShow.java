package dev.symo.actualgenerators.processing;

import dev.symo.actualgenerators.machine.HeardMachines;
import net.minecraft.util.Mth;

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
    /** How fast a band opens into the one light again and closes after that, as a share of the way it came to it, a tick. */
    private static final double OPENING = 0.02;
    /** Below this share of the speed it was let in at the light is no band any more: the ring is held, or short of power. */
    private static final double HOLDS = 0.97;
    private static final int LONG_AGO = 1 << 20;
    /** A light so faint is at rest still, and comes out of the detector when it is seen. */
    private static final float UNSEEN = 0.01F;

    private final double round;
    private BeamNews news = new BeamNews(0, 0, 1, false, 0, BeamNews.What.NOTHING);
    private int heard;
    private double phase;
    /** Blocks it has gone since it came out of the detector; who comes by a ring that runs sees a light that has been round. */
    private double came = LONG_AGO;
    private double pace;
    private double paceBefore;
    /** The speed it had when it was let in. */
    private double speedLetIn;
    /** Ticks from the insertion to the collision, as they were said with the insertion; nought for one nobody here has seen, and after it. */
    private int way;
    private float letIn;
    private float letInBefore;
    private double share;
    private double shareBefore;
    private double lays;
    private double glide;
    private float light;
    private float lightBefore;
    private int sinceInsertion = LONG_AGO;
    private int sinceHit = LONG_AGO;
    private float flash;
    private float shake;

    /** @param round blocks once round the ring */
    public BeamShow(double round) {
        this.round = round;
    }

    /**
     * What a frame shows.
     *
     * @param phase      where the light is, in blocks from the detector
     * @param came       blocks it has gone since it came out of the detector: nothing of it is further behind
     * @param pace       blocks it goes in a tick
     * @param share      share of the way from the insertion to the collision, nought before the insertion
     * @param lays       share of it that the light takes once round
     * @param light      how strong all of the ring's light is
     * @param letIn      0 before the insertion, 1 a few ticks after it
     * @param glide      where the brighter place of the closed band is
     * @param sinceWave  ticks since a particle was let in
     * @param sinceHit   ticks since the last collision
     * @param flash      how bright that one may be
     * @param shake      what of its shake is left
     */
    public record Moment(double phase, double came, double round, double pace, double share, double lays, float light, float letIn, double glide,
                         double sinceWave, double sinceHit, float flash, float shake) {
        /** How much of a band there is so many blocks behind the light, 0 to 1: as much as it left there when it came by, and nothing where it has not been. */
        public float laid(double behind) {
            return hasBeen(behind) ? BeamLight.laid(share - lays * behind / round) : 0;
        }

        /** Whether it has come by there on its way out of the detector. */
        boolean hasBeen(double behind) {
            return behind <= came + 1.0E-6;
        }

        /** The light has gone once round leaving all there is of it: it is one band, and nothing of it is seen to move. */
        public boolean closed() {
            return laid(round) >= 1;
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
            // The light is in the detector now, and nobody sees the jump behind the flash. The band it left lies there until the next particle.
            phase = 0;
            way = 0;
            shake = BeamLight.shakeAfter(sinceHit);
            flash = flashShare.get();
            sinceHit = 0;
            // What becomes of the ring now the next beat says: lots at full speed follow one another without a dip in its light.
            return;
        }
        if (anew) {
            // The next particle, from rest: nothing of the last one's band is left.
            pace = paceBefore = BeamLight.pace(said.now(), round);
            letIn = letInBefore = 0;
            share = shareBefore = 0;
        }
        if (anew || BeamLight.strength(said.now()) < UNSEEN) {
            phase = came = 0;
        }
        if (said.what() == BeamNews.What.INSERTION) {
            sinceInsertion = 0;
            way = said.left();
        } else if (!said.inserted()) {
            way = 0;
        }
    }

    public void tick() {
        phase = (phase + pace) % round;
        came += pace;
        glide = (glide + BeamLight.glide(round)) % round;
        heard++;
        double speed = news.speedAfter(heard);
        paceBefore = pace;
        letInBefore = letIn;
        shareBefore = share;
        pace = quicker(speed);
        lightBefore = light;
        float wanted = heard > SILENCE ? 0 : BeamLight.strength(speed);
        light = Math.max(wanted, light - FADE);
        sinceInsertion = Math.min(LONG_AGO, sinceInsertion + 1);
        sinceHit = Math.min(LONG_AGO, sinceHit + 1);
    }

    /**
     * What a pace looks like on the way into the collision: a step quicker from the insertion on, and then faster and faster while it lays the
     * band behind it, round by round. It eases into both and out of them, and goes with the speed all the while: a ring that loses its power opens again.
     */
    private double quicker(double speed) {
        boolean inserted = news.what() == BeamNews.What.COLLISION ? letIn > 0 : news.inserted();
        letIn = Math.clamp(letIn + (inserted ? 1F : -1F) / BeamLight.QUICKER_TICKS, 0, 1);
        speedLetIn = inserted ? Math.max(speedLetIn, speed) : share > 0 ? speedLetIn : speed;
        lay(!inserted || speed < HOLDS * speedLetIn ? 0 : way > 0 ? 1 - Math.max(0, news.left() - heard) / (double) way : 1);
        double quick = 1 + (BeamLight.QUICKER - 1) * BeamLight.smooth(0, 1, letIn);
        double paceLetIn = BeamLight.pace(speedLetIn, round);
        double most = paceLetIn > 0 ? Math.max(BeamLight.fastest(round) / paceLetIn, quick) : quick;
        return BeamLight.pace(speed, round) * Mth.lerp(BeamLight.laid(share) * BeamLight.haste(sinceInsertion), quick, most);
    }

    /**
     * The share of the way that is behind it, and nought for a ring that is held. One who comes by after the insertion does not know how long it is ago, and
     * sees the band; in a ring that is lit already the band comes and goes without a jump, round by round.
     */
    private void lay(double gone) {
        double usual = way > 0 ? 1.0 / way : 0;
        double before = share;
        share = light <= 0 ? gone : Math.clamp(gone, Math.min(share, BeamLight.RACES + lays) - OPENING, share + Math.max(usual, OPENING));
        double once = Math.min(BeamLight.LAYS, round / Math.max(pace, 0.1) * (way == 0 || gone > share + OPENING ? OPENING : usual));
        lays = before <= 0 ? once : Math.clamp(once, lays - OPENING, lays + OPENING);
    }

    /** What is seen {@code partial} of a tick after the last one. */
    public Moment at(float partial) {
        return new Moment((phase + pace * partial) % round, came + pace * partial, round, Mth.lerp(partial, paceBefore, pace),
                Mth.lerp(partial, shareBefore, share), lays, Mth.lerp(partial, lightBefore, light), Mth.lerp(partial, letInBefore, letIn),
                glide + BeamLight.glide(round) * partial, sinceInsertion + partial, sinceHit + partial, flash, shake);
    }

    /** Nothing is seen of it and nothing will be without news. */
    public boolean over() {
        return heard > SILENCE && light <= 0 && lightBefore <= 0 && sinceHit >= CollisionLight.TICKS;
    }
}
