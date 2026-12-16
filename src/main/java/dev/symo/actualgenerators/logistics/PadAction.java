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
     * The mode a link starts with. Out and Push stop while a signal reaches the pad and In takes
     * no notice of redstone (Symo, 2026-12-15: "Out and Push are defaulted to redstone off").
     * On the redstone kind nothing takes notice: a sender that waited for no signal at its block
     * would never send the signal it is there to read.
     */
    public RedstoneMode startsWith(TransferKind kind) {
        return this == IN || kind == TransferKind.REDSTONE ? RedstoneMode.ALWAYS : RedstoneMode.WITHOUT_SIGNAL;
    }
}
