package dev.symo.actualgenerators.machine;

import dev.symo.actualgenerators.Numbers;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import java.util.ArrayList;
import java.util.List;

/**
 * How fast the particle in a Particle Collider goes and how fast it has to go before it is let in, as a share of the speed of
 * light: what the window's gauge, Jade and the third line say. The recipes, the config and the slider say TeV, the energy the
 * particles have when they collide, and {@link #ofLight} turns those into it.
 *
 * <p>A speed is sent as a {@link #reading}: thousandths of the speed of light up to 0.999, and past that one more for every
 * further nine behind its comma, so that what is almost light does not read the same from there on.
 *
 * <p>The words are made here, so that the window and Jade say the same and a gametest reads what both say.
 *
 * @param now       the particle's speed, a {@link #reading}
 * @param insertion the speed the batch in the ring lets it in at; nought with no batch in work
 * @param inserted  whether this batch has let it in: from then on it is on its way into the collision
 */
public record BeamSpeed(int now, int insertion, boolean inserted) {
    /** The speed of light in thousandths, which no reading up to 0.999 reaches and no gauge ever shows. */
    public static final int LIGHT = 1000;
    private static final int PLACES = 3;
    /** As many nines as there is room for beside the gauge; all of them stand in its tooltip. */
    private static final int NINES_IN_SHORT = 7;
    /** More than any recipe can ask for: a number out of a broken save is not worth more. */
    private static final double MOST = Long.MAX_VALUE;

    /** The share of the speed of light a particle has at this many TeV: 2 are 0.667, 7 are 0.875, 14 are 0.933, and none is the whole. */
    public static double ofLight(double tev) {
        return tev <= 0 ? 0 : tev / (tev + 1);
    }

    /** The other way round: how many TeV a particle has at this share of the speed of light. */
    public static double tevAt(double share) {
        double less = Math.min(share, Math.nextDown(1.0));
        return less > 0 ? less / (1 - less) : 0;
    }

    public static int thousandths(double share) {
        return (int) Math.clamp(Math.round(share * LIGHT), 0, LIGHT - 1);
    }

    /** What is read of a particle at this many TeV. It grows with the speed, so two readings compare as two speeds do. */
    public static int reading(double tev) {
        int thousandths = thousandths(ofLight(tev));
        int nines = 0;
        for (double ten = 10 * LIGHT; Math.min(tev, MOST) + 1 >= ten; ten *= 10) {
            nines++;
        }
        return thousandths + nines;
    }

    /** "0.875 c", and "0.99999 c" with every nine it has. */
    public static MutableComponent text(int reading) {
        return text(reading, Integer.MAX_VALUE);
    }

    /** The same where there is little room: no more than seven nines, and a mark where there are more. */
    public static MutableComponent shortText(int reading) {
        return text(reading, NINES_IN_SHORT - PLACES);
    }

    private static MutableComponent text(int reading, int most) {
        int nines = Math.max(0, reading - (LIGHT - 1));
        MutableComponent share = Numbers.sent(Math.min(reading, LIGHT - 1) / (double) LIGHT, PLACES);
        if (nines > 0) {
            share.append("9".repeat(Math.min(nines, most)) + (nines > most ? "\u2026" : ""));
        }
        return Component.translatable("gui.actualgenerators.collider.of_light", share);
    }

    /** "7 TeV", in full however many digits it has. */
    public static MutableComponent tev(long tev) {
        return Component.translatable("gui.actualgenerators.collider.tev", Numbers.sent(tev));
    }

    /** Whether it is on its way into the collision: let in, and as fast as it has to stay. */
    public boolean collides() {
        return inserted && now >= insertion;
    }

    /** How much of a gauge is lit whose end is the speed of light. */
    public double share() {
        return shareOf(now);
    }

    /** Where a reading stands on that gauge. */
    public static double shareOf(int reading) {
        return Math.min(reading, LIGHT - 1) / (double) LIGHT;
    }

    public MutableComponent speedLine() {
        return Component.translatable("gui.actualgenerators.collider.speed", text(now));
    }

    public static MutableComponent insertionLine(int reading) {
        return Component.translatable("gui.actualgenerators.collider.insertion", text(reading));
    }

    /** What the gauge says when it is pointed at, the plain facts first: {@code collidesIn} seconds, {@code top} the ring's fastest in TeV. */
    public List<Component> explained(int collidesIn, long top) {
        List<Component> lines = new ArrayList<>();
        lines.add(speedLine());
        if (insertion > 0) {
            lines.add(insertionLine(insertion));
        }
        if (collides()) {
            lines.add(Component.translatable("gui.actualgenerators.collider.collides_in", Numbers.sent(collidesIn)));
        }
        lines.add(Component.translatable("gui.actualgenerators.collider.top", tev(top)));
        return lines;
    }
}
