package dev.symo.actualgenerators.stats;

/** How far back a graph goes. Each is {@link Series#COLUMNS} columns, so a longer one has wider columns and not more of them. */
public enum Range {
    MINUTE(1),
    TEN_MINUTES(10),
    HOUR(60),
    TEN_HOURS(600);

    private static final Range[] VALUES = values();

    private final int columnSeconds;

    Range(int columnSeconds) {
        this.columnSeconds = columnSeconds;
    }

    /** Seconds one column stands for. */
    public int columnSeconds() {
        return columnSeconds;
    }

    public static Range byOrdinal(int ordinal) {
        return VALUES[Math.floorMod(ordinal, VALUES.length)];
    }
}
