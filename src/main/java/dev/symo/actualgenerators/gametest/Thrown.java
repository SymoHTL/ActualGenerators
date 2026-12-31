package dev.symo.actualgenerators.gametest;

import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;

/**
 * What a player does while another mod throws: the game catches it where it catches what a packet throws, and the rig
 * catches it here, in one place. All tests of a run share one level. While an item is used, NeoForge notes the blocks
 * that are set instead of telling their neighbours, and stops that only where the use came back: one that threw left
 * it on until somebody placed the next block, and a pad of the test beside it never heard of its redstone (2026-12-31).
 * Gate: {@code checkRigsFailTheirOwnTest}.
 */
final class Thrown {
    private Thrown() {
    }

    /** @return whether it threw what a rig throws, a {@link GameTestAssertException} */
    static boolean by(GameTestHelper helper, Runnable action) {
        try {
            action.run();
            return false;
        } catch (GameTestAssertException wanted) {
            return true;
        } finally {
            ServerLevel level = helper.getLevel();
            level.captureBlockSnapshots = false;
            level.capturedBlockSnapshots.clear();
        }
    }
}
