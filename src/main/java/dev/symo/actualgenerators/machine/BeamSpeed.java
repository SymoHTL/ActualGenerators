package dev.symo.actualgenerators.machine;

import dev.symo.actualgenerators.Numbers;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import java.util.ArrayList;
import java.util.List;

/**
 * How fast the particle in a Particle Collider goes and how fast it has to go before it is let in, in thousandths of the
 * speed of light: the one unit a player reads, in the window, in Jade, on the recipe pages and in the guide. The recipes
 * and the config say TeV and only {@link #ofLight} turns those into it.
 *
 * <p>The words are made here, so that the window and Jade say the same and a gametest reads what both say.
 *
 * @param now       the particle's speed
 * @param insertion the speed the batch in the ring lets it in at; nought with no batch in work
 * @param inserted  whether this batch has let it in: from then on it is on its way into the collision
 */
public record BeamSpeed(int now, int insertion, boolean inserted) {
    /** The speed of light, which no reading ever says a particle has reached. */
    public static final int LIGHT = 1000;
    private static final int PLACES = 3;

    /** The share of the speed of light a particle has at this many TeV: 2 are 0.667, 7 are 0.875, 14 are 0.933, and none is the whole. */
    public static double ofLight(double tev) {
        return tev <= 0 ? 0 : tev / (tev + 1);
    }

    public static int thousandths(double share) {
        return (int) Math.clamp(Math.round(share * LIGHT), 0, LIGHT - 1);
    }

    /** "0.875 c". */
    public static MutableComponent text(int thousandths) {
        return Component.translatable("gui.actualgenerators.collider.of_light", Numbers.sent(thousandths / (double) LIGHT, PLACES));
    }

    /** The same for what a recipe or the config says in TeV. */
    public static MutableComponent textOf(int tev) {
        return text(thousandths(ofLight(tev)));
    }

    /** Whether it is on its way into the collision: let in, and as fast as it has to stay. */
    public boolean collides() {
        return inserted && now >= insertion;
    }

    /** How much of a gauge is lit whose end is the speed of light. */
    public double share() {
        return now / (double) LIGHT;
    }

    public MutableComponent speedLine() {
        return Component.translatable("gui.actualgenerators.collider.speed", text(now));
    }

    public static MutableComponent insertionLine(int thousandths) {
        return Component.translatable("gui.actualgenerators.collider.insertion", text(thousandths));
    }

    /** What the gauge says when it is pointed at, the plain facts first: {@code collidesIn} seconds, {@code top} the ring's fastest. */
    public List<Component> explained(int collidesIn, int top) {
        List<Component> lines = new ArrayList<>();
        lines.add(speedLine());
        if (insertion > 0) {
            lines.add(insertionLine(insertion));
        }
        if (collides()) {
            lines.add(Component.translatable("gui.actualgenerators.collider.collides_in", Numbers.sent(collidesIn)));
        }
        lines.add(Component.translatable("gui.actualgenerators.collider.top", text(top)));
        return lines;
    }
}
