package dev.symo.actualgenerators.bench;

import dev.symo.actualgenerators.gametest.BenchStations;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;

/**
 * What the two halves of the bench world say to each other. The integrated server and the client
 * are threads of one process, so this is a lock and two fields rather than packets: a packet
 * would be a part of the mod's protocol that exists for a dev tool.
 *
 * <p>Nothing here names a client class, so the server's half loads it wherever it runs.
 */
public final class BenchBridge {
    /** What the client drew while a window was open. Times are in milliseconds. */
    public record Frames(int count, double meanMs, double worstPercentMs, double maxMs, double renderMeanMs,
                         boolean screenOpen, boolean paused, boolean unfocused, int width, int height) {
        public double perSecond() {
            return meanMs <= 0 ? 0 : 1000.0 / meanMs;
        }
    }

    /**
     * Set by the client as it creates the bench level, taken by the server that starts next: only
     * a level made that way is marked, and only a marked level is ever deleted or built in.
     */
    static volatile boolean created;
    /** The hologram the server asks the client to draw, or null for none. */
    static volatile @Nullable BenchStations.Hologram hologram;
    /** The client's answer: whether the preview of that controller is switched on. */
    static volatile boolean hologramShown;
    /** Whether Sodium draws the world, set by the client as it starts: seen in the game's renderer, not read off the mod list. */
    static volatile boolean sodiumDraws;

    private static final Object LOCK = new Object();
    private static boolean open;
    private static long[] intervals = new long[8192];
    private static int count;
    private static long rendering;
    private static boolean screenOpen;
    private static boolean paused;
    private static boolean unfocused;
    private static int width;
    private static int height;

    private BenchBridge() {
    }

    /** The server opens a window: every frame from here to {@link #close} is counted. */
    static void open() {
        synchronized (LOCK) {
            open = true;
            count = 0;
            rendering = 0;
            screenOpen = false;
            paused = false;
            unfocused = false;
        }
    }

    /**
     * The client reports a frame it has finished.
     *
     * @param intervalNanos from the start of the frame before to the start of this one
     * @param renderNanos   from this frame's start to its end
     */
    public static void frame(long intervalNanos, long renderNanos, boolean screen, boolean pause, boolean focused, int w, int h) {
        synchronized (LOCK) {
            if (!open) {
                return;
            }
            if (count == intervals.length) {
                intervals = Arrays.copyOf(intervals, count * 2);
            }
            intervals[count++] = intervalNanos;
            rendering += renderNanos;
            screenOpen |= screen;
            paused |= pause;
            unfocused |= !focused;
            width = w;
            height = h;
        }
    }

    /** The server closes the window and takes what was counted. */
    static Frames close() {
        synchronized (LOCK) {
            open = false;
            if (count == 0) {
                return new Frames(0, 0, 0, 0, 0, screenOpen, paused, unfocused, width, height);
            }
            long[] sorted = Arrays.copyOf(intervals, count);
            Arrays.sort(sorted);
            long sum = 0;
            for (long interval : sorted) {
                sum += interval;
            }
            // The worst hundredth of the frames, averaged: one frame is an accident, a hundredth is a stutter.
            int tail = Math.max(1, count / 100);
            long worst = 0;
            for (int index = count - tail; index < count; index++) {
                worst += sorted[index];
            }
            return new Frames(count, sum / 1e6 / count, worst / 1e6 / tail, sorted[count - 1] / 1e6,
                    rendering / 1e6 / count, screenOpen, paused, unfocused, width, height);
        }
    }
}
