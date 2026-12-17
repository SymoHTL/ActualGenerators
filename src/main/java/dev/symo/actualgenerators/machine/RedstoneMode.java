package dev.symo.actualgenerators.machine;

/**
 * When a machine is allowed to run relative to the redstone signal it receives. Three, and no
 * "off" (Symo, 2026-12-17: "what is redstone mode off? i dont think any mod has that"): a pad's
 * action is switched off with its own button and a machine is stopped with a lever. A save that
 * still holds the fourth reads as {@link #ALWAYS}.
 */
public enum RedstoneMode {
    /** Redstone is ignored entirely. */
    ALWAYS,
    /** Runs only while powered. */
    WITH_SIGNAL,
    /** Runs only while unpowered. */
    WITHOUT_SIGNAL;

    private static final RedstoneMode[] VALUES = values();

    public boolean canRun(boolean powered) {
        return switch (this) {
            case ALWAYS -> true;
            case WITH_SIGNAL -> powered;
            case WITHOUT_SIGNAL -> !powered;
        };
    }

    public RedstoneMode next() {
        return VALUES[(ordinal() + 1) % VALUES.length];
    }

    /** The one before: what a right click on a button that cycles gives. */
    public RedstoneMode previous() {
        return VALUES[(ordinal() + VALUES.length - 1) % VALUES.length];
    }

    public static RedstoneMode byOrdinal(int ordinal) {
        return ordinal >= 0 && ordinal < VALUES.length ? VALUES[ordinal] : ALWAYS;
    }
}
