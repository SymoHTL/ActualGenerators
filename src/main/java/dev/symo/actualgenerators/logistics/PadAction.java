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
     * The mode a link starts with. Out waits for a signal at the pad's block, Push stops while
     * one reaches it and In takes no notice of redstone. Out started stopped BY a signal until
     * 2026-12-19, the agent's reading of "Out and Push are defaulted to redstone off" (Symo,
     * 2026-12-15); his word of 2026-12-18: "pad output redstone should default to needs a
     * signal". He named Out; Push keeps its start until he names it.
     * On the redstone kind nothing takes notice: a sender that waited for a signal at its block
     * would never send the signal it is there to read.
     */
    public RedstoneMode startsWith(TransferKind kind) {
        if (this == IN || kind == TransferKind.REDSTONE) {
            return RedstoneMode.ALWAYS;
        }
        return this == OUT ? RedstoneMode.WITH_SIGNAL : RedstoneMode.WITHOUT_SIGNAL;
    }
}
