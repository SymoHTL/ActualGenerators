package dev.symo.actualgenerators.machine;

import dev.symo.actualgenerators.Numbers;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.List;

/**
 * How fast the particle in a Particle Collider goes, how fast it has to go for the other one to be let in, and how far its batch is:
 * what the window's gauge, Jade and the third line say. The recipes, the config and the slider's stops are in TeV, the energy the
 * particles have when they collide, and {@link #ofLight} turns those into a share of the speed of light.
 *
 * <p>There is one scale: every ring speeds its particle up by as much in a tick, and {@link #FASTEST} takes {@link #TICKS_TO_THE_FASTEST} ticks. So
 * the speed of a recipe is the ticks it takes on that scale. Darmstadtium has the one it was first made at: nickel shot at lead at a tenth of
 * the speed of light.
 *
 * <p>A speed is read in thousandths of the speed of light and never as the whole of it.
 *
 * <p>The words are made here, so that the window and Jade say the same and a gametest reads what both say.
 *
 * @param now       the particle's speed, a {@link #reading}
 * @param insertion the speed the batch in the ring lets the other one in at; nought with no batch in work
 * @param way       how far the gauge is lit, in thousandths: as far as the batch is, and all of it when the particle has that speed
 */
public record BeamSpeed(int now, int insertion, int way) {
    /** The speed of light in thousandths, which no reading reaches. */
    public static final int LIGHT = 1000;
    /** All of a gauge. */
    public static final int FULL = 1000;
    private static final int PLACES = 3;
    /** The share of the speed of light the fastest particles have, and the ticks a ring without an upgrade takes to get one there. */
    public static final double FASTEST = 0.99;
    public static final int TICKS_TO_THE_FASTEST = 6000;
    /** So many TeV are as fast as a ring gets a particle in so many ticks; between two of them every ten times as many TeV are as much faster. */
    private static final double[] TEV = {1, 2, 7, 14, 12.2e15};
    private static final int[] TICKS = {400, 625, 800, 1200, TICKS_TO_THE_FASTEST};

    /** @param way how far the batch is, from nought to one: no gauge is full a moment sooner */
    public BeamSpeed(int now, int insertion, double way) {
        this(now, insertion, way >= 1 ? FULL : (int) Math.clamp(Math.round(way * FULL), 0, FULL - 1));
    }

    /** The share of the speed of light a ring gets a particle to in so many ticks. */
    public static double after(double ticks) {
        return FASTEST * Math.clamp(ticks / TICKS_TO_THE_FASTEST, 0.0, 1.0);
    }

    /** The share of the speed of light a particle has at this many TeV: 1 is 0.066, 2 are 0.103, 7 are 0.132, 14 are 0.198 and the most there is 0.99. */
    public static double ofLight(double tev) {
        if (tev <= TEV[0]) {
            return tev > 0 ? after(TICKS[0]) * tev / TEV[0] : 0;
        }
        for (int point = 1; point < TEV.length; point++) {
            if (tev < TEV[point]) {
                return after(Mth.lerp(Math.log(tev / TEV[point - 1]) / Math.log(TEV[point] / TEV[point - 1]), TICKS[point - 1], TICKS[point]));
            }
        }
        return FASTEST;
    }

    /** The other way round: how many TeV a particle has at this share of the speed of light. */
    public static double tevAt(double share) {
        double ticks = TICKS_TO_THE_FASTEST * share / FASTEST;
        if (ticks <= TICKS[0]) {
            return ticks > 0 ? TEV[0] * ticks / TICKS[0] : 0;
        }
        for (int point = 1; point < TEV.length; point++) {
            if (ticks < TICKS[point]) {
                return TEV[point - 1] * Math.pow(TEV[point] / TEV[point - 1], (ticks - TICKS[point - 1]) / (TICKS[point] - TICKS[point - 1]));
            }
        }
        return TEV[TEV.length - 1];
    }

    /** What is read of a particle this fast, as a share of the speed of light: that in thousandths, and never the whole. */
    public static int reading(double share) {
        return (int) Math.clamp(Math.round(share * LIGHT), 0, LIGHT - 1);
    }

    /** "0.875 c". */
    public static MutableComponent text(int reading) {
        return Component.translatable("gui.actualgenerators.collider.of_light", Numbers.sent(Math.clamp(reading, 0, LIGHT - 1) / (double) LIGHT, PLACES));
    }

    /** How fast two particles are that collide at so many TeV. */
    public static MutableComponent textAt(long tev) {
        return text(reading(ofLight(tev)));
    }

    /** "0.132 c (7 TeV)": the same with the energy the slider has for it. */
    public static MutableComponent collision(long tev) {
        return Component.translatable("gui.actualgenerators.collider.of_light_and_tev", textAt(tev), tev(tev));
    }

    /** With all the digits of that, for a tooltip. */
    public static MutableComponent collisionInFull(long tev) {
        return Component.translatable("gui.actualgenerators.collider.of_light_and_tev", textAt(tev), tevInFull(tev));
    }

    /** "7 TeV", "12.2P TeV": in the three figures other large amounts are written in, so that every window says the same of a speed. */
    public static MutableComponent tev(long tev) {
        // As text, for it never gets longer than this: a plain number would be measured at the millions others can come to.
        return Component.translatable("gui.actualgenerators.collider.tev", Component.literal(Numbers.scaled(tev)));
    }

    /** All its digits. */
    public static MutableComponent tevInFull(long tev) {
        return Component.translatable("gui.actualgenerators.collider.tev", Numbers.sent(tev));
    }

    /** How much of the gauge is lit. */
    public double share() {
        return way / (double) FULL;
    }

    public static MutableComponent speedLine(int reading) {
        return Component.translatable("gui.actualgenerators.collider.speed", text(reading));
    }

    public static MutableComponent insertionLine(int reading) {
        return Component.translatable("gui.actualgenerators.collider.insertion", text(reading));
    }

    /** What the gauge says when it is pointed at; {@code top} the ring's fastest in TeV. */
    public List<Component> explained(long top) {
        List<Component> lines = new ArrayList<>();
        lines.add(speedLine(now));
        if (insertion > 0) {
            lines.add(insertionLine(insertion));
        }
        lines.add(Component.translatable("gui.actualgenerators.collider.top", collision(top)));
        return lines;
    }
}
