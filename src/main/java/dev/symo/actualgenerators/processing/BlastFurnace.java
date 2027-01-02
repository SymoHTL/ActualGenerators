package dev.symo.actualgenerators.processing;

/** What both blast furnaces have: the switch between their own recipes and plain smelting ({@link PlainSmelting}). */
public interface BlastFurnace {
    BlastMode mode();

    /** A lot under way ends as what it began as; the next one goes by this. */
    void setMode(BlastMode mode);
}
