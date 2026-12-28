package dev.symo.actualgenerators.menu;

/**
 * The arithmetic of every scrollbar: how long its thumb is, where it stands, and which line a pull or a click in the
 * track leads to. Told in lines, so a list and a page of text scroll alike.
 *
 * @param height how high the track is
 * @param total  the lines there are
 * @param shown  the lines in sight
 */
public record ScrollTrack(int height, int total, int shown) {
    /** A thumb no smaller than anything else there is to press. */
    private static final int SMALLEST_THUMB = 12;

    /** The first line shown at the list's end; 0 for a list that fits, which has no bar. */
    public int last() {
        return Math.max(0, total - shown);
    }

    public int thumb() {
        return Math.clamp((long) height * shown / Math.max(1, total), Math.min(SMALLEST_THUMB, height), height);
    }

    private double room() {
        return Math.max(1, height - thumb());
    }

    /** How far down the track the thumb starts, with this line the first shown. */
    public double top(int first) {
        return last() == 0 ? 0 : room() * Math.clamp(first, 0, last()) / last();
    }

    /** The same while it is pulled: under the pointer to the pixel, not from line to line. */
    public double pulledTop(int from, double by) {
        return Math.clamp(top(from) + by, 0.0, room());
    }

    /** The first line shown once a thumb that stood at {@code from} is pulled this many pixels down. */
    public int pulled(int from, double by) {
        return (int) Math.clamp(Math.round(from + by * last() / room()), 0, last());
    }

    /** The first line shown after a click so far down the track: a page towards it, and the same on the thumb itself. */
    public int paged(int first, double at) {
        double top = top(first);
        int page = Math.max(1, shown);
        return Math.clamp(at < top ? (long) first - page : at >= top + thumb() ? (long) first + page : first, 0, last());
    }
}
