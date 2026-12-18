package dev.symo.actualgenerators.logistics;

import dev.symo.actualgenerators.machine.RedstoneMode;
import dev.symo.actualgenerators.machine.TransferKind;

/**
 * The three things a pad does on a channel. Each has its own switch on a {@link PadChannel} and
 * its own redstone mode, so a signal can hold a pad's sending while it goes on receiving.
 */
public enum PadAction {
    /** Receives out of the channel into the block behind the pad. */
    IN,
    /** The timed pull out of the block behind the pad into the channel. */
    OUT,
    /** What the block behind the pad pushes into it, sent on at once. */
    PUSH;

    private static final PadAction[] VALUES = values();

    public static PadAction byOrdinal(int ordinal) {
        return VALUES[Math.floorMod(ordinal, VALUES.length)];
    }

    /**
     */
    public RedstoneMode startsWith(TransferKind kind) {
        if (this == IN || kind == TransferKind.REDSTONE) {
            return RedstoneMode.ALWAYS;
        }
        return this == OUT ? RedstoneMode.WITH_SIGNAL : RedstoneMode.WITHOUT_SIGNAL;
    }
}
