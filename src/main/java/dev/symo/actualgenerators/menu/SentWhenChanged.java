package dev.symo.actualgenerators.menu;

/**
 * When a window's list goes to the one who has it open: once it is opened, then at most every {@link #EVERY} ticks and only
 * where it changed, and after a click with the next look, or with the next tick's where one went in this.
 */
final class SentWhenChanged {
    /** The least time between two lists to one open window. */
    private static final int EVERY = 10;

    private boolean sent;
    private int change;
    private long at;
    private boolean soon;

    /** A click shows what it did. */
    void soon() {
        soon = true;
    }

    /**
     * Whether it is to be sent now; where it is, the next is counted from here.
     *
     * @param changes a number that is another one after every change of the list
     */
    boolean isDue(long now, int changes) {
        if (sent && (changes == change || (soon ? now == at : now - at < EVERY))) {
            return false;
        }
        sent = true;
        soon = false;
        change = changes;
        at = now;
        return true;
    }
}
