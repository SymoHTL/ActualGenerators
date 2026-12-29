package dev.symo.actualgenerators.menu;

/**
 * Draws a number that comes in steps as one that moves. The server tells a window its numbers once a tick, and less often
 * where a machine works more slowly, while the screen is drawn three to twelve times in between: drawn as told, a bar
 * stands and jumps. Here it takes as long to reach a number as the numbers lie apart, so it is a step behind the truth at
 * most and never ahead of it, and it stands when the number does. Nothing is sent for it.
 */
public final class Glide {
    /** A number that stood for longer than this was a machine that stood: that says nothing of how fast it goes on. */
    private static final long LONGEST_STEP = 1_000;
    /** A level that turns by more than this at once has been changed by a hand, and shows it at once. */
    private static final double LEAP = 0.25;

    private final boolean restarts;
    private final long longest;
    private boolean told;
    private double from;
    private double truth;
    private long toldAt;
    /** How long a step takes; 0 until two are known, so a window that opens shows what it is told and grows no bar. */
    private long step;

    private Glide(boolean restarts, long longest) {
        this.restarts = restarts;
        this.longest = longest;
    }

    /** For work that begins again from nought: a lower number is a new batch, and is there at once. */
    public static Glide ofWork() {
        return new Glide(true, LONGEST_STEP);
    }

    /** For a level that rises and falls: what is stored, how warm a machine has run. */
    public static Glide ofLevel() {
        return new Glide(false, LONGEST_STEP / 5);
    }

    /** Where to draw it. Asked every frame, with the number as the menu has it now. */
    public double at(double now, long millis) {
        if (!told) {
            told = true;
            from = truth = now;
            toldAt = millis;
            return now;
        }
        if (now != truth) {
            double shown = shown(millis);
            boolean atOnce = step == 0 || (restarts ? now < truth : Math.abs(now - truth) > LEAP);
            long took = Math.max(1, millis - toldAt);
            if (took <= LONGEST_STEP) {
                // The mean of the last few: a tick is not on the dot, and a frame sees it late.
                step = Math.min(longest, step == 0 ? took : (step + took + 1) / 2);
            }
            from = atOnce ? now : shown;
            truth = now;
            toldAt = millis;
        }
        return shown(millis);
    }

    private double shown(long millis) {
        return step == 0 ? truth : from + (truth - from) * Math.clamp((millis - toldAt) / (double) step, 0.0, 1.0);
    }
}
