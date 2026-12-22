package dev.symo.actualgenerators.machine;

/**
 * The kinds of thing that cross a face: the three a machine is configured for, and two that only
 * a Logic Pad carries, a redstone level and another mod's chemicals.
 *
 * <p>Every machine carries a configuration for all three material kinds even if it has no
 * inventory or tanks — that keeps configuration copy/paste between different machines lossless.
 * Machine code walks {@link #material()} and never sees the other two; the pad's channels walk
 * {@link #all()}, and a window lists them in {@link #listed()}'s order.
 *
 * <p>Saves keep a kind by its ordinal and a channel's kinds as bits by ordinal: a new kind goes on
 * the END, whatever place a window gives it.
 */
public enum TransferKind {
    ITEM,
    FLUID,
    ENERGY,
    /** A redstone level, 0 to 15, read off one block and put into another. Nothing is moved. */
    REDSTONE,
    /**
     * Another mod's chemicals (Mekanism's gases, infuse types, slurries, pigments), in millibuckets.
     * The pads' only, and there only while a mod that has them is
     * ({@link dev.symo.actualgenerators.logistics.Chemicals#present()}).
     */
    CHEMICAL;

    private static final TransferKind[] VALUES = values();
    private static final TransferKind[] MATERIAL = {ITEM, FLUID, ENERGY};
    private static final TransferKind[] MOVED = {ITEM, FLUID, CHEMICAL, ENERGY};
    private static final TransferKind[] LISTED = {ITEM, FLUID, CHEMICAL, ENERGY, REDSTONE};

    public static TransferKind[] all() {
        return VALUES;
    }

    /** The kinds a machine face is configured for. */
    public static TransferKind[] material() {
        return MATERIAL;
    }

    /** The kinds a pad moves on its clock: everything but redstone, which is read and not moved. */
    public static TransferKind[] moved() {
        return MOVED;
    }

    /** Every kind in the order a player reads them. */
    public static TransferKind[] listed() {
        return LISTED;
    }

    /** Whether the kind is counted in millibuckets: a number of it is written in mB and B, and a step is a bucket. */
    public boolean inMillibuckets() {
        return this == FLUID || this == CHEMICAL;
    }

    public static TransferKind byOrdinal(int ordinal) {
        return ordinal >= 0 && ordinal < VALUES.length ? VALUES[ordinal] : ITEM;
    }
}
