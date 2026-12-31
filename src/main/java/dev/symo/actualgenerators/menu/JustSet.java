package dev.symo.actualgenerators.menu;

/**
 * The step a slider was set to last. The server answers every step with the piece as it was after that one, so while a knob
 * goes over a row of steps the answers come late and one behind the other, and each would pull the knob back to where it was:
 * for {@link #MILLIS} it stands where it was put, and after that where the piece says.
 */
public final class JustSet<S> {
    public static final long MILLIS = 1000;

    private S slider;
    private int step;
    private long until;

    public void set(S slider, int step, long now) {
        this.slider = slider;
        this.step = step;
        until = now + MILLIS;
    }

    /** Where the slider stands. */
    public int stepOf(S slider, int said, long now) {
        return slider.equals(this.slider) && now < until ? step : said;
    }
}
