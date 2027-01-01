package dev.symo.actualgenerators.world;

import dev.symo.actualgenerators.config.ServerConfig;

/**
 * How much of the world the machines that work an area may change in one tick: one of them {@code maxWorkPerTick}
 * places or mobs, all of them together {@code maxWorkPerTickOfAll}, and what is over waits for the next tick. Both
 * are settings, to be tuned to the upgrades and to what the server can carry.
 * The first is a little more than the best upgrades and the last tier take at once, so as shipped it holds back only
 * a Harvester at plants many blocks tall (bamboo) and an Arc Pylon in a crowd, and else a pack that raises them.
 *
 * <p>Nobody is served first: where there is too little for all, each gets the same share, by how many had something to do in
 * the tick before. Else the machines that tick last would wait for ever. Server thread only.
 */
public final class WorldWork {
    private static int tick = -1;
    private static int asking;
    private static int askedBefore;
    private static int left;

    private WorldWork() {
    }

    /** What a machine that has something to do may do in this tick. Each asks once a tick. */
    public static int share(int now) {
        int all = ServerConfig.valueOr(ServerConfig.AREA_MAX_WORK_OF_ALL, 512);
        if (now != tick) {
            askedBefore = now == tick + 1 ? asking : 0;
            asking = 0;
            left = all;
            tick = now;
        }
        asking++;
        return shareOf(ServerConfig.valueOr(ServerConfig.AREA_MAX_WORK_PER_TICK, 128), all, askedBefore, left);
    }

    /** One block or mob less for the rest of the tick. */
    static void done() {
        left--;
    }

    /**
     * @param one  the most for one machine
     * @param all  the most for all of them
     * @param asked how many had something to do in the tick before: what each of them wanted is not known
     * @param left what this tick still has: more of them than in the tick before may ask, and the last of those wait for the next
     */
    public static int shareOf(int one, int all, int asked, int left) {
        int each = all / Math.max(1, asked);
        // More machines than work: one block each, or the last ones never get any. So that many machines do more than all may.
        return each <= 1 ? 1 : Math.min(Math.min(one, each), left);
    }
}
