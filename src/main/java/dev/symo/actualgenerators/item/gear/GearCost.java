package dev.symo.actualgenerators.item.gear;

import dev.symo.actualgenerators.config.ServerConfig;

/**
 * What a tool or the Arc Suit takes FE for. Each costs a share of the most its crystal holds, so a full charge does
 * the same number of things with every crystal, and what a better crystal gives is that each of them is worth more.
 */
public enum GearCost {
    /** A block dug or felled, a hit, a click that strips or shears. */
    BLOCK,
    /** A shot of the Arc Caster. */
    SHOT,
    /** A point of damage the suit takes off. */
    DAMAGE,
    /** A tick of a Sight, a Breather, a Servo or Fins at work. */
    MODULE,
    /** A tick in the air. */
    FLIGHT,
    /** A block of a fall that would have hurt. */
    FALL,
    /** A swing, a tree or a shot whose drops the Magnet brings. */
    PULL,
    /** An item the Induction module smelts. */
    SMELT,
    /** A sapling the Seeder plants. */
    SAPLING,
    /** Somebody the Stun module holds. */
    STUN,
    /** A thing the Feeder eats. */
    FEED,
    /** An effect the Purifier keeps off or takes off. */
    CURE,
    /** A death the Undying Module prevents. */
    UNDYING,
    /** A block built or broken that only the Long Reach reaches, and a hit or a use on such a mob. */
    REACH,
    /** A half heart of fire the Heat Guard takes. */
    HEAT,
    /** A block a jump is higher with the Spring. */
    LEAP,
    /** A step the Soft Soles swallow. */
    HUSH;

    private static final long WHOLE = 1_000_000;

    /** In millionths of the most the crystal holds. */
    public int share() {
        return switch (this) {
            case BLOCK -> ServerConfig.valueOr(ServerConfig.GEAR_BLOCK_SHARE, 100);
            case SHOT -> ServerConfig.valueOr(ServerConfig.GEAR_SHOT_SHARE, 1_000);
            case DAMAGE -> ServerConfig.valueOr(ServerConfig.GEAR_DAMAGE_SHARE, 2_500);
            case MODULE -> ServerConfig.valueOr(ServerConfig.GEAR_MODULE_SHARE, 10);
            case FLIGHT -> ServerConfig.valueOr(ServerConfig.GEAR_FLIGHT_SHARE, 40);
            case FALL -> ServerConfig.valueOr(ServerConfig.GEAR_FALL_SHARE, 500);
            case PULL -> ServerConfig.valueOr(ServerConfig.GEAR_PULL_SHARE, 50);
            case SMELT -> ServerConfig.valueOr(ServerConfig.GEAR_SMELT_SHARE, 50);
            case SAPLING -> ServerConfig.valueOr(ServerConfig.GEAR_SAPLING_SHARE, 100);
            case STUN -> ServerConfig.valueOr(ServerConfig.GEAR_STUN_SHARE, 200);
            case FEED -> ServerConfig.valueOr(ServerConfig.GEAR_FEED_SHARE, 200);
            case CURE -> ServerConfig.valueOr(ServerConfig.GEAR_CURE_SHARE, 1_000);
            case UNDYING -> ServerConfig.valueOr(ServerConfig.GEAR_UNDYING_SHARE, 250_000);
            case REACH -> ServerConfig.valueOr(ServerConfig.GEAR_REACH_SHARE, 50);
            case HEAT -> ServerConfig.valueOr(ServerConfig.GEAR_HEAT_SHARE, 500);
            case LEAP -> ServerConfig.valueOr(ServerConfig.GEAR_LEAP_SHARE, 100);
            case HUSH -> ServerConfig.valueOr(ServerConfig.GEAR_HUSH_SHARE, 20);
        };
    }

    /** The FE it is out of a crystal that holds this much: never nothing for what has a price. */
    public long fe(long capacity) {
        long share = share();
        // In two parts: a crystal somebody's config made as large as a number gets is not multiplied past it.
        long fe = capacity / WHOLE * share + (capacity % WHOLE * share + WHOLE - 1) / WHOLE;
        return share > 0 && capacity > 0 ? Math.max(1, fe) : 0;
    }

    /** For how many ticks a full crystal pays this every tick. */
    public static double ticks(double share) {
        return WHOLE / share;
    }

    /** The same in per cent of the crystal, for a line of text. */
    public static double percent(double share) {
        return share / (WHOLE / 100.0);
    }
}
