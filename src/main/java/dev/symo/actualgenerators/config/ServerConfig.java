package dev.symo.actualgenerators.config;

import dev.symo.actualgenerators.machine.MachineItemHandler;
import dev.symo.actualgenerators.machine.MachineTier;
import dev.symo.actualgenerators.machine.MachineTuning;
import dev.symo.actualgenerators.storage.StorageRing;
import dev.symo.actualgenerators.storage.StoreBlockEntity;
import net.neoforged.neoforge.common.ModConfigSpec;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Server-side balance configuration. Every number a pack maintainer might want to move lives
 * here rather than in code.
 *
 * <p>{@link #tuning()} caches the derived {@link MachineTuning} because machines ask for it
 * every tick; {@link #invalidate()} drops the cache when the config is loaded or reloaded.
 */
public final class ServerConfig {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    public static final ModConfigSpec.DoubleValue SPEED_PER_UPGRADE;
    public static final ModConfigSpec.IntValue MAX_SPEED_UPGRADES;
    public static final ModConfigSpec.DoubleValue OVERCLOCK_PER_UPGRADE;
    public static final ModConfigSpec.IntValue MAX_OVERCLOCK_UPGRADES;
    public static final ModConfigSpec.DoubleValue ENERGY_EXPONENT;
    public static final ModConfigSpec.DoubleValue CAPACITY_PER_ENERGY_UPGRADE;
    public static final ModConfigSpec.DoubleValue TRANSFER_PER_ENERGY_UPGRADE;
    public static final ModConfigSpec.IntValue MAX_ENERGY_UPGRADES;
    public static final ModConfigSpec.IntValue BATCH_PER_STACK_UPGRADE;
    public static final ModConfigSpec.IntValue MAX_STACK_UPGRADES;
    public static final ModConfigSpec.IntValue SLOT_OPERATIONS;
    public static final ModConfigSpec.ConfigValue<List<? extends Number>> MACHINE_TIER_SPEED_MULTIPLIER;
    public static final ModConfigSpec.ConfigValue<List<? extends Number>> MACHINE_TIER_BATCH_MULTIPLIER;
    public static final ModConfigSpec.DoubleValue GENERATOR_SPEED_PENALTY;
    public static final ModConfigSpec.DoubleValue GENERATOR_WARMUP_FLOOR;
    public static final ModConfigSpec.IntValue OVERCLOCK_RAMP_TICKS;
    public static final ModConfigSpec.IntValue OVERCLOCK_DECAY_TICKS;
    public static final ModConfigSpec.IntValue AUTO_IO_INTERVAL_TICKS;
    public static final ModConfigSpec.IntValue IDLE_RECHECK_TICKS;

    public static final ModConfigSpec.IntValue CORROSION_CELL_FE_PER_TICK;
    public static final ModConfigSpec.IntValue CORROSION_CELL_TICKS_PER_STAGE;
    public static final ModConfigSpec.LongValue CORROSION_CELL_CAPACITY;
    public static final ModConfigSpec.IntValue CORROSION_CELL_TRANSFER;

    public static final ModConfigSpec.IntValue HYDROSTATIC_FE_PER_COLUMN_BLOCK;
    public static final ModConfigSpec.IntValue HYDROSTATIC_MAX_COLUMN;
    public static final ModConfigSpec.IntValue HYDROSTATIC_COLUMN_RECHECK_TICKS;
    public static final ModConfigSpec.LongValue HYDROSTATIC_CAPACITY;
    public static final ModConfigSpec.IntValue HYDROSTATIC_TRANSFER;

    public static final ModConfigSpec.IntValue PHOTOVORE_FE_PER_LIGHT_LEVEL;
    public static final ModConfigSpec.IntValue PHOTOVORE_RICH_PERMILLE;
    public static final ModConfigSpec.IntValue PHOTOVORE_PRECIOUS_PERMILLE;
    public static final ModConfigSpec.IntValue PHOTOVORE_RADIUS;
    public static final ModConfigSpec.IntValue PHOTOVORE_GRAZE_TICKS;
    public static final ModConfigSpec.IntValue PHOTOVORE_SCAN_INTERVAL_TICKS;
    public static final ModConfigSpec.LongValue PHOTOVORE_CAPACITY;
    public static final ModConfigSpec.IntValue PHOTOVORE_TRANSFER;

    public static final ModConfigSpec.IntValue IMPACT_DYNAMO_FE_PER_BLOCK_FALLEN;
    public static final ModConfigSpec.IntValue IMPACT_DYNAMO_MAX_FALL_DISTANCE;
    public static final ModConfigSpec.IntValue IMPACT_DYNAMO_WARM_TICKS;
    public static final ModConfigSpec.LongValue IMPACT_DYNAMO_CAPACITY;
    public static final ModConfigSpec.IntValue IMPACT_DYNAMO_TRANSFER;

    public static final ModConfigSpec.IntValue SPAWNER_SIPHON_FE_PER_SPAWN;
    public static final ModConfigSpec.IntValue SPAWNER_SIPHON_SAMPLE_INTERVAL_TICKS;
    public static final ModConfigSpec.LongValue SPAWNER_SIPHON_CAPACITY;
    public static final ModConfigSpec.IntValue SPAWNER_SIPHON_TRANSFER;

    public static final ModConfigSpec.IntValue COMBUSTOR_FE_PER_ENCHANTMENT_LEVEL;
    public static final ModConfigSpec.IntValue COMBUSTOR_TICKS_PER_ITEM;
    public static final ModConfigSpec.LongValue COMBUSTOR_CAPACITY;
    public static final ModConfigSpec.IntValue COMBUSTOR_TRANSFER;

    public static final ModConfigSpec.IntValue CORIUM_DAMAGE;
    public static final ModConfigSpec.IntValue CRUDE_FURNACE_MIN_HEIGHT;
    public static final ModConfigSpec.IntValue CRUDE_FURNACE_MAX_HEIGHT;
    public static final ModConfigSpec.IntValue CRUDE_FURNACE_FUEL_TICKS_PER_ITEM;
    public static final ModConfigSpec.IntValue CRUDE_FURNACE_HEAT;
    public static final ModConfigSpec.IntValue CRUDE_FURNACE_SMELTING_TICKS;
    public static final ModConfigSpec.LongValue EBF_CAPACITY;
    public static final ModConfigSpec.IntValue EBF_ENERGY_PER_ITEM_TICK_PER_HEAT;
    public static final ModConfigSpec.IntValue EBF_ENERGY_TIER;
    public static final ModConfigSpec.IntValue EBF_COPPER_COIL_HEAT;
    public static final ModConfigSpec.IntValue EBF_CONSTANTAN_COIL_HEAT;
    public static final ModConfigSpec.IntValue EBF_SMELTING_TICKS;

    public static final ModConfigSpec.LongValue REFINERY_CAPACITY;
    public static final ModConfigSpec.IntValue REFINERY_ENERGY_PER_OPERATION_TICK;
    public static final ModConfigSpec.IntValue REFINERY_ENERGY_TIER;
    public static final ModConfigSpec.LongValue REACTOR_CAPACITY;
    public static final ModConfigSpec.IntValue REACTOR_ENERGY_PER_OPERATION_TICK;
    public static final ModConfigSpec.IntValue REACTOR_ENERGY_TIER;
    public static final ModConfigSpec.LongValue CHAMBER_CAPACITY;
    public static final ModConfigSpec.IntValue CHAMBER_ENERGY_TIER;
    public static final ModConfigSpec.IntValue CHAMBER_QUIET_RADIUS;
    public static final ModConfigSpec.IntValue CHAMBER_SHAKE_PERCENT;
    public static final ModConfigSpec.IntValue CHAMBER_SHAKE_INTERVAL;
    public static final ModConfigSpec.LongValue RIG_CAPACITY;
    public static final ModConfigSpec.IntValue RIG_ENERGY_TIER;
    public static final ModConfigSpec.IntValue RIG_TICKS_PER_BLOCK;
    public static final ModConfigSpec.ConfigValue<List<? extends Number>> RIG_ORE_SHARES;
    public static final ModConfigSpec.DoubleValue RIG_ORE_MAP_BONUS;
    public static final ModConfigSpec.LongValue COLLIDER_CAPACITY;
    public static final ModConfigSpec.IntValue COLLIDER_ENERGY_TIER;
    public static final ModConfigSpec.ConfigValue<List<? extends Number>> COLLIDER_BEAM_TOPS;
    public static final ModConfigSpec.LongValue COLLIDER_FULL_SPEED;
    public static final ModConfigSpec.IntValue COLLIDER_FULL_SPEED_ENERGY;
    public static final ModConfigSpec.IntValue COLLIDER_CLIMB_TICKS;
    public static final ModConfigSpec.IntValue COLLIDER_FALL_FACTOR;

    public static final ModConfigSpec.DoubleValue HOLE_BORN_SIZE;
    public static final ModConfigSpec.DoubleValue HOLE_SIZE_PER_THING;
    public static final ModConfigSpec.IntValue HOLE_SHRINK_TICKS;
    public static final ModConfigSpec.DoubleValue HOLE_FADE_SIZE;
    public static final ModConfigSpec.DoubleValue HOLE_SWALLOW_PER_PERCENT;
    public static final ModConfigSpec.IntValue HOLE_PILED_UP;
    public static final ModConfigSpec.IntValue HOLE_OVERFED;
    public static final ModConfigSpec.IntValue HOLE_REACH;
    public static final ModConfigSpec.IntValue HOLE_TICKS_PER_BLOCK;
    public static final ModConfigSpec.IntValue HOLE_APART;
    public static final ModConfigSpec.IntValue HOLE_PULL_RANGE;
    public static final ModConfigSpec.DoubleValue HOLE_PULL;
    public static final ModConfigSpec.IntValue HOLE_DAMAGE;
    public static final ModConfigSpec.LongValue CELL_ENERGY_PER_TICK;
    public static final ModConfigSpec.IntValue CELL_TICKS_HELD;
    public static final ModConfigSpec.DoubleValue CELL_HOLDS_AT_MOST;
    public static final ModConfigSpec.IntValue CELL_FED_PER_TICK;
    public static final ModConfigSpec.DoubleValue CELL_BREAKS_ABOVE;
    public static final ModConfigSpec.IntValue CELL_BREAK_TICKS;
    public static final ModConfigSpec.IntValue HOLE_REACH_BROKEN_OUT;
    public static final ModConfigSpec.DoubleValue PEBBLE_FALLS_IN;
    public static final ModConfigSpec.DoubleValue PEBBLE_SPLITS_NEAREST;
    public static final ModConfigSpec.DoubleValue PEBBLE_SPLITS_FARTHEST;
    public static final ModConfigSpec.DoubleValue PEBBLE_SPLITS_MOVE;
    public static final ModConfigSpec.DoubleValue PEBBLE_SPLITS_HALF;
    public static final ModConfigSpec.DoubleValue PEBBLE_SPLITS_HALF_PER_PERCENT;
    public static final ModConfigSpec.DoubleValue PEBBLE_GROWS;
    public static final ModConfigSpec.DoubleValue PEBBLE_SHRINKS_LEAST;
    public static final ModConfigSpec.DoubleValue PEBBLE_SHRINKS_MOST;
    public static final ModConfigSpec.IntValue SLINGSHOT_DRAW_TICKS;
    public static final ModConfigSpec.DoubleValue SLINGSHOT_SLOWEST;
    public static final ModConfigSpec.DoubleValue SLINGSHOT_FASTEST;
    public static final ModConfigSpec.DoubleValue PEBBLE_BENT;

    public static final ModConfigSpec.IntValue MULTIBLOCK_BUILD_PER_TICK;
    /** What a hatch of each grade lends the controller behind it, by tier ordinal. */
    public static final ModConfigSpec.ConfigValue<List<? extends Number>> HATCH_ENERGY_CAPACITY;
    public static final ModConfigSpec.ConfigValue<List<? extends Number>> HATCH_ITEM_SLOTS;
    public static final ModConfigSpec.ConfigValue<List<? extends Number>> HATCH_ITEMS_PER_SLOT;
    public static final ModConfigSpec.ConfigValue<List<? extends Number>> HATCH_FLUID_CAPACITY;
    private static final long[] HATCH_ENERGY = {0L, 16_000_000L, 128_000_000L, 1_024_000_000L, 8_192_000_000L, 65_536_000_000L};
    private static final int[] HATCH_SLOTS = {4, 6, 9, 12, 12, 12};
    private static final int[] HATCH_PER_SLOT = {64, 128, 256, 512, 1024, 2048};
    private static final int[] HATCH_FLUID = {8_000, 16_000, 64_000, 256_000, 1_024_000, 4_096_000};

    public static final ModConfigSpec.IntValue TESLA_FE_PER_COIL;
    public static final ModConfigSpec.IntValue TESLA_RAIN_PERMILLE;
    public static final ModConfigSpec.IntValue TESLA_STORM_PERMILLE;
    public static final ModConfigSpec.IntValue TESLA_SKY_INTERVAL;
    public static final ModConfigSpec.IntValue TESLA_SEED_WATER;
    public static final ModConfigSpec.LongValue TESLA_SEED_ENERGY;
    public static final ModConfigSpec.IntValue TESLA_SEED_SIZE;
    public static final ModConfigSpec.IntValue TESLA_SEED_COOLDOWN;
    public static final ModConfigSpec.IntValue TESLA_STORM_RADIUS_CHUNKS;
    public static final ModConfigSpec.IntValue TESLA_STORM_TICKS;
    public static final ModConfigSpec.LongValue TESLA_CAPACITY;

    public static final ModConfigSpec.IntValue GEOTHERMAL_FE_PER_TICK;
    public static final ModConfigSpec.IntValue GEOTHERMAL_FE_PER_TICK_AT_15;
    public static final ModConfigSpec.IntValue GEOTHERMAL_MAX_SIZE;
    public static final ModConfigSpec.IntValue GEOTHERMAL_FULL_DEPTH;
    public static final ModConfigSpec.IntValue GEOTHERMAL_REACH;
    public static final ModConfigSpec.IntValue GEOTHERMAL_POCKET_CHANCE;
    public static final ModConfigSpec.LongValue GEOTHERMAL_POCKET_MIN;
    public static final ModConfigSpec.LongValue GEOTHERMAL_POCKET_MAX;
    public static final ModConfigSpec.IntValue GEOTHERMAL_POCKET_REGEN;
    public static final ModConfigSpec.IntValue GEOTHERMAL_FE_PER_BRINE_MB;
    public static final ModConfigSpec.DoubleValue GEOTHERMAL_BRINE_AREA_POWER;
    public static final ModConfigSpec.LongValue GEOTHERMAL_CAPACITY;

    public static final ModConfigSpec.IntValue CRUSHER_FE_PER_TICK;
    public static final ModConfigSpec.IntValue CRUSHER_ENERGY_TIER;
    public static final ModConfigSpec.IntValue CRUSHER_TICKS;
    public static final ModConfigSpec.IntValue CRUSHER_CALIBRATION_MULTIPLIER;
    public static final ModConfigSpec.IntValue CRUSHER_BONUS_PERMILLE;
    public static final ModConfigSpec.IntValue CRUSHER_ORE_SAVING_PERMILLE;
    public static final ModConfigSpec.LongValue CRUSHER_CAPACITY;
    public static final ModConfigSpec.LongValue CRUSHER_CAPACITY_PER_OPERATION;
    public static final ModConfigSpec.IntValue CRUSHER_TRANSFER;

    public static final ModConfigSpec.ConfigValue<List<? extends Number>> AREA_EDGE_PER_TIER;
    public static final ModConfigSpec.ConfigValue<List<? extends Number>> AREA_AT_ONCE_PER_TIER;
    public static final ModConfigSpec.IntValue AREA_POSITIONS_PER_TICK;
    public static final ModConfigSpec.IntValue AREA_LOOK_AGAIN_TICKS;
    public static final ModConfigSpec.IntValue AREA_REFUSED_TICKS;
    public static final ModConfigSpec.IntValue AREA_COLLECT_TICKS;
    public static final ModConfigSpec.IntValue AREA_MAX_WORK_PER_TICK;
    public static final ModConfigSpec.IntValue AREA_MAX_WORK_OF_ALL;

    public static final ModConfigSpec.IntValue SHIFTER_ENERGY_TIER;
    public static final ModConfigSpec.IntValue SHIFTER_TICKS;
    public static final ModConfigSpec.IntValue SHIFTER_BASE_TICKS;
    public static final ModConfigSpec.IntValue SHIFTER_LEARN_MULTIPLIER;
    public static final ModConfigSpec.IntValue SHIFTER_BLOCKS_PER_BOOK;
    public static final ModConfigSpec.IntValue SHIFTER_BLOCKS_OF_A_BOOK;
    public static final ModConfigSpec.LongValue SHIFTER_CAPACITY;
    public static final ModConfigSpec.IntValue SHIFTER_TRANSFER;
    public static final ModConfigSpec.IntValue SHIFTER_TANK;

    public static final ModConfigSpec.IntValue HARVESTER_ENERGY_TIER;
    public static final ModConfigSpec.IntValue HARVESTER_TICKS;
    public static final ModConfigSpec.IntValue HARVESTER_BASE_TICKS;
    public static final ModConfigSpec.IntValue HARVESTER_TREE_BLOCKS_PER_TICK;
    public static final ModConfigSpec.IntValue HARVESTER_MOST_LOGS;
    public static final ModConfigSpec.LongValue HARVESTER_CAPACITY;
    public static final ModConfigSpec.IntValue HARVESTER_TRANSFER;

    public static final ModConfigSpec.IntValue PUMP_ENERGY_TIER;
    public static final ModConfigSpec.IntValue PUMP_TICKS;
    public static final ModConfigSpec.IntValue PUMP_BASE_TICKS;
    public static final ModConfigSpec.IntValue PUMP_TANK;
    public static final ModConfigSpec.IntValue PUMP_ENDLESS_SOURCES;
    public static final ModConfigSpec.LongValue PUMP_CAPACITY;
    public static final ModConfigSpec.IntValue PUMP_TRANSFER;

    public static final ModConfigSpec.IntValue PYLON_ENERGY_TIER;
    public static final ModConfigSpec.IntValue PYLON_TICKS;
    public static final ModConfigSpec.IntValue PYLON_BASE_TICKS;
    public static final ModConfigSpec.IntValue PYLON_DAMAGE;
    public static final ModConfigSpec.IntValue PYLON_KEPT_PER_JUMP;
    public static final ModConfigSpec.IntValue PYLON_MOBS_PER_ARC;
    public static final ModConfigSpec.IntValue PYLON_EXPERIENCE_MB;
    public static final ModConfigSpec.IntValue PYLON_TANK;
    public static final ModConfigSpec.LongValue PYLON_CAPACITY;
    public static final ModConfigSpec.IntValue PYLON_TRANSFER;

    public static final ModConfigSpec.DoubleValue STORE_LARGEST_SIZE_FACTOR;
    public static final ModConfigSpec.ConfigValue<List<? extends Number>> STORE_RING_FACTORS;
    public static final ModConfigSpec.IntValue VAULT_MAX_SIZE;
    public static final ModConfigSpec.IntValue VAULT_CRYSTAL_FACTOR;
    public static final ModConfigSpec.IntValue VAULT_CRYSTALS_PER_DOUBLING;
    public static final ModConfigSpec.IntValue TANK_MAX_SIZE;
    public static final ModConfigSpec.IntValue TANK_BUCKETS_PER_BLOCK;
    public static final ModConfigSpec.IntValue TANK_BLOCKS_PER_DOUBLING;
    public static final ModConfigSpec.IntValue TANK_FLUIDS;
    public static final ModConfigSpec.IntValue DEPOT_MAX_SIZE;
    public static final ModConfigSpec.IntValue DEPOT_CRATES_PER_DOUBLING;
    public static final ModConfigSpec.IntValue CRATE_ITEMS;

    public static final ModConfigSpec.LongValue SURGE_BANK_CAPACITY;
    public static final ModConfigSpec.IntValue SURGE_BANK_TRANSFER;
    public static final ModConfigSpec.IntValue SURGE_BANK_LEAK_PERMILLE;
    public static final ModConfigSpec.IntValue SURGE_BANK_LEAK_IDLE_TICKS;

    public static final ModConfigSpec.LongValue LEAD_FLUX_CRYSTAL_CAPACITY;
    public static final ModConfigSpec.IntValue LEAD_FLUX_CRYSTAL_TRANSFER;
    public static final ModConfigSpec.LongValue NICKEL_FLUX_CRYSTAL_CAPACITY;
    public static final ModConfigSpec.IntValue NICKEL_FLUX_CRYSTAL_TRANSFER;
    public static final ModConfigSpec.LongValue SILVER_FLUX_CRYSTAL_CAPACITY;
    public static final ModConfigSpec.IntValue SILVER_FLUX_CRYSTAL_TRANSFER;
    public static final ModConfigSpec.LongValue LITHIUM_FLUX_CRYSTAL_CAPACITY;
    public static final ModConfigSpec.IntValue LITHIUM_FLUX_CRYSTAL_TRANSFER;
    public static final ModConfigSpec.LongValue DARMSTADTIUM_FLUX_CRYSTAL_CAPACITY;
    public static final ModConfigSpec.IntValue DARMSTADTIUM_FLUX_CRYSTAL_TRANSFER;
    public static final ModConfigSpec.LongValue CRYSTAL_CHARGER_CAPACITY;
    public static final ModConfigSpec.IntValue CRYSTAL_CHARGER_TRANSFER;

    public static final ModConfigSpec.IntValue FLUX_COUPLER_INTERVAL;

    public static final ModConfigSpec.IntValue LINK_IDLE_INTERVAL_TICKS;
    public static final ModConfigSpec.ConfigValue<List<? extends Number>> LINK_TIER_ITEMS_PER_SECOND;
    public static final ModConfigSpec.ConfigValue<List<? extends Number>> LINK_TIER_MILLIBUCKETS_PER_TICK;
    public static final ModConfigSpec.ConfigValue<List<? extends Number>> LINK_TIER_ENERGY_PER_TICK;
    public static final ModConfigSpec.ConfigValue<List<? extends Number>> LINK_TIER_ITEM_DELAY_TICKS;
    public static final ModConfigSpec.ConfigValue<List<? extends Number>> LINK_TIER_DELAY_TICKS;
    public static final ModConfigSpec.ConfigValue<List<? extends Number>> LINK_TIER_SHORTEST_DELAY_TICKS;
    public static final ModConfigSpec.IntValue LINK_BASE_RANGE;
    public static final ModConfigSpec.IntValue LINK_AREA_BLOCKS;
    public static final ModConfigSpec.IntValue LINK_AREA_PADS;
    public static final ModConfigSpec.IntValue CARD_MACHINES;
    public static final ModConfigSpec.IntValue LINK_MAX_RANGE_UPGRADES;
    public static final ModConfigSpec.IntValue LINK_FE_PER_ITEM;
    public static final ModConfigSpec.IntValue LINK_FE_PER_BUCKET;
    public static final ModConfigSpec.IntValue LINK_FE_PERMILLE_OF_ENERGY;
    public static final ModConfigSpec.LongValue LINK_INJECTOR_CAPACITY;
    public static final ModConfigSpec.IntValue LINK_INJECTOR_TRANSFER;

    public static final ModConfigSpec.BooleanValue STATISTICS_ALWAYS;
    public static final ModConfigSpec.IntValue STATISTICS_THINGS;

    public static final ModConfigSpec.ConfigValue<List<? extends Number>> GEAR_SPEED;
    public static final ModConfigSpec.ConfigValue<List<? extends Number>> GEAR_CASTER_DAMAGE;
    public static final ModConfigSpec.ConfigValue<List<? extends Number>> GEAR_CASTER_JUMPS;
    public static final ModConfigSpec.ConfigValue<List<? extends Number>> GEAR_CASTER_REACH;
    public static final ModConfigSpec.ConfigValue<List<? extends Number>> GEAR_SUIT_ARMOUR;
    public static final ModConfigSpec.ConfigValue<List<? extends Number>> GEAR_SUIT_TOUGHNESS;
    public static final ModConfigSpec.ConfigValue<List<? extends Number>> GEAR_SUIT_STANDS_FIRM;
    public static final ModConfigSpec.ConfigValue<List<? extends Number>> GEAR_DRILL_HIT;
    public static final ModConfigSpec.ConfigValue<List<? extends Number>> GEAR_CUTTER_HIT;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> GEAR_DIGS_AS;
    public static final ModConfigSpec.IntValue GEAR_BLOCK_SHARE;
    public static final ModConfigSpec.IntValue GEAR_SHOT_SHARE;
    public static final ModConfigSpec.IntValue GEAR_DAMAGE_SHARE;
    public static final ModConfigSpec.IntValue GEAR_MODULE_SHARE;
    public static final ModConfigSpec.IntValue GEAR_FLIGHT_SHARE;
    public static final ModConfigSpec.IntValue GEAR_FALL_SHARE;
    public static final ModConfigSpec.IntValue GEAR_PULL_SHARE;
    public static final ModConfigSpec.IntValue GEAR_SMELT_SHARE;
    public static final ModConfigSpec.IntValue GEAR_SAPLING_SHARE;
    public static final ModConfigSpec.IntValue GEAR_STUN_SHARE;
    public static final ModConfigSpec.IntValue GEAR_FEED_SHARE;
    public static final ModConfigSpec.IntValue GEAR_CURE_SHARE;
    public static final ModConfigSpec.IntValue GEAR_UNDYING_SHARE;
    public static final ModConfigSpec.IntValue GEAR_REACH_SHARE;
    public static final ModConfigSpec.IntValue GEAR_HEAT_SHARE;
    public static final ModConfigSpec.IntValue GEAR_LEAP_SHARE;
    public static final ModConfigSpec.IntValue GEAR_HUSH_SHARE;
    public static final ModConfigSpec.ConfigValue<List<? extends Number>> GEAR_TOOL_SLOTS;
    public static final ModConfigSpec.IntValue GEAR_BOOSTER_SPEED;
    public static final ModConfigSpec.IntValue GEAR_BOOSTER_CASTER_TICKS;
    public static final ModConfigSpec.IntValue GEAR_BOOSTER_COSTS;
    public static final ModConfigSpec.IntValue GEAR_WIDE_FIELD_BLOCKS;
    public static final ModConfigSpec.IntValue GEAR_WIDE_FIELD_VEIN;
    public static final ModConfigSpec.IntValue GEAR_WIDE_FIELD_JUMPS;
    public static final ModConfigSpec.IntValue GEAR_WIDE_FIELD_JUMP_BLOCKS;
    public static final ModConfigSpec.IntValue GEAR_WIDE_FIELD_COSTS;
    public static final ModConfigSpec.IntValue GEAR_LIVE_EDGE_TARGETS;
    public static final ModConfigSpec.IntValue GEAR_LIVE_EDGE_DAMAGE;
    public static final ModConfigSpec.IntValue GEAR_LIVE_EDGE_COSTS;
    public static final ModConfigSpec.IntValue GEAR_FOCUS_DAMAGE;
    public static final ModConfigSpec.IntValue GEAR_FOCUS_COSTS;
    public static final ModConfigSpec.IntValue GEAR_STUN_TICKS;
    public static final ModConfigSpec.IntValue GEAR_UPLINK_LEAVES;
    public static final ModConfigSpec.IntValue GEAR_NEIGHBOUR_HARDNESS;
    public static final ModConfigSpec.IntValue GEAR_VEIN_BLOCKS;
    public static final ModConfigSpec.IntValue GEAR_TUNING_BLOCKS;
    public static final ModConfigSpec.IntValue GEAR_TUNING_GAIN;
    public static final ModConfigSpec.IntValue GEAR_CUTTER_MOST_LOGS;
    public static final ModConfigSpec.IntValue GEAR_CUTTER_BLOCKS_PER_TICK;
    public static final ModConfigSpec.IntValue GEAR_CASTER_TICKS;
    public static final ModConfigSpec.IntValue GEAR_CASTER_JUMP_KEEPS;
    public static final ModConfigSpec.IntValue GEAR_CASTER_JUMP_BLOCKS;
    public static final ModConfigSpec.ConfigValue<List<? extends Number>> GEAR_SUIT_BLOCKS;
    public static final ModConfigSpec.ConfigValue<List<? extends Number>> GEAR_SUIT_PIECES;
    public static final ModConfigSpec.ConfigValue<List<? extends Number>> GEAR_SERVO_SPEEDS;
    public static final ModConfigSpec.IntValue GEAR_SERVO_STEP;
    public static final ModConfigSpec.IntValue GEAR_UNDYING_HEALTH;
    public static final ModConfigSpec.IntValue GEAR_UNDYING_REST_TICKS;
    public static final ModConfigSpec.IntValue GEAR_LONG_REACH_BLOCKS;
    public static final ModConfigSpec.IntValue GEAR_FINS_SPEED;
    public static final ModConfigSpec.IntValue GEAR_SPRING_BLOCKS;
    public static final ModConfigSpec.IntValue GEAR_TUNING_KINDS;
    public static final ModConfigSpec.IntValue GEAR_ENCHANTABILITY;
    public static final ModConfigSpec.DoubleValue GEAR_DRILL_HITS_PER_SECOND;
    public static final ModConfigSpec.DoubleValue GEAR_CUTTER_HITS_PER_SECOND;

    public static final ModConfigSpec SPEC;

    public static final ModConfigSpec.ConfigValue<List<? extends Number>> ENERGY_TIER_PER_TICK;
    public static final ModConfigSpec.IntValue CRYSTAL_CHARGER_AT_ONCE;

    private static volatile MachineTuning cachedTuning;

    static {
        BUILDER.comment("Machine framework balance. These apply to every machine in the mod.")
                .push("machines");

        BUILDER.comment("Speed gained per speed upgrade, as a fraction of base speed.");
        SPEED_PER_UPGRADE = BUILDER.defineInRange("speedPerUpgrade", 0.5, 0.0, 16.0);

        BUILDER.comment("Speed upgrades counted before the ceiling is hit. Overclocks scale past this.");
        MAX_SPEED_UPGRADES = BUILDER.defineInRange("maxSpeedUpgrades", 4, 0, 64);

        BUILDER.comment("Extra speed a fully ramped-up machine gains per overclock upgrade.");
        OVERCLOCK_PER_UPGRADE = BUILDER.defineInRange("overclockPerUpgrade", 0.5, 0.0, 16.0);

        BUILDER.comment("Overclock upgrades counted.");
        MAX_OVERCLOCK_UPGRADES = BUILDER.defineInRange("maxOverclockUpgrades", 4, 0, 64);

        BUILDER.comment(
                "Exponent applied to the speed multiplier when computing FE/t.",
                "2.0 means running at 3x speed costs 9x the power. Values below 1 make speed free; don't.");
        ENERGY_EXPONENT = BUILDER.defineInRange("energyExponent", 2.0, 0.1, 8.0);

        BUILDER.comment(
                "Extra buffer capacity per energy upgrade, as a fraction of base capacity.");
        CAPACITY_PER_ENERGY_UPGRADE = BUILDER.defineInRange("capacityPerEnergyUpgrade", 0.5, 0.0, 64.0);

        BUILDER.comment(
                "Extra FE/t throughput per energy upgrade, as a fraction of the base rate.",
                "Higher than the capacity gain on purpose: a fitted machine's problem is getting the",
                "power in and out of it, not holding it, so four energy upgrades are nine times the",
                "throughput and three times the buffer.");
        TRANSFER_PER_ENERGY_UPGRADE = BUILDER.defineInRange("transferPerEnergyUpgrade", 2.0, 0.0, 64.0);

        BUILDER.comment(
                "Energy upgrades counted. A FULL SLOT takes the throughput cap off the machine",
                "entirely -- faces, hatches and item chargers all move whatever they are asked for,",
                "and only the buffer and the thing on the other end are left as limits. That is what",
                "the last upgrade is for: a player fits it when the face is the bottleneck, and no",
                "number would ever be the right answer to that.");
        MAX_ENERGY_UPGRADES = BUILDER.defineInRange("maxEnergyUpgrades", 16, 0, 64);

        BUILDER.comment(
                "Extra items processed per operation per stack upgrade.",
                "Batching is the cheap way to raise throughput: a machine resolves at most one",
                "operation per tick regardless of batch size, so a big batch costs the server no",
                "more than a small one. Energy cost scales linearly with batch size.");
        BATCH_PER_STACK_UPGRADE = BUILDER.defineInRange("batchPerStackUpgrade", 2, 1, 64);

        BUILDER.comment("Stack upgrades counted. This caps how much work one machine can do in a tick.");
        MAX_STACK_UPGRADES = BUILDER.defineInRange("maxStackUpgrades", 4, 0, 64);

        BUILDER.comment(
                "How many operations' worth a machine's input and output slots hold, rounded up to",
                "whole stacks. Slots grow with the batch, so a machine fed by a pattern provider is",
                "capped by its batch and nothing else; more here is more buffer, not more speed.");
        SLOT_OPERATIONS = BUILDER.defineInRange("slotOperations", 8, 2, 256);

        BUILDER.comment("No longer read: the machines that take a tier work an area, and world_machines says what it buys them.");
        MACHINE_TIER_SPEED_MULTIPLIER = BUILDER.<Number>defineList("tierSpeedMultiplier",
                List.of(1.0, 2.0, 4.0, 8.0, 12.0, 12.0), entry -> entry instanceof Number);

        BUILDER.comment("No longer read: world_machines.atOncePerTier says how much a machine with a tier takes at once.");
        MACHINE_TIER_BATCH_MULTIPLIER = BUILDER.<Number>defineList("tierBatchMultiplier",
                List.of(1, 1, 2, 2, 3, 6), entry -> entry instanceof Number);

        BUILDER.comment(
                "How much of a generator's yield per item is lost to running it fast.",
                "Generators cannot pay superlinearly for speed or overclocking would create energy,",
                "so speed raises their output sublinearly instead: faster burn, less total energy",
                "per item. 0 = speed is free, 1 = speed buys nothing. At 0.5, 9x speed yields 3x",
                "power while consuming fuel 9x as fast.");
        GENERATOR_SPEED_PENALTY = BUILDER.defineInRange("generatorSpeedPenalty", 0.5, 0.0, 1.0);

        BUILDER.comment(
                "What a warm-up generator makes when cold, as a fraction of its rating.",
                "Generators paid by the world rather than by fuel have no fuel to trade for speed,",
                "so their ramp climbs towards the rating instead of past it: at 0.5 a cold one makes",
                "half of what it is worth and one kept running makes all of it. 1.0 turns it off.");
        GENERATOR_WARMUP_FLOOR = BUILDER.defineInRange("generatorWarmupFloor", 0.5, 0.0, 1.0);

        BUILDER.comment("Ticks of continuous work needed to reach full overclock.");
        OVERCLOCK_RAMP_TICKS = BUILDER.defineInRange("overclockRampTicks", 1200, 1, 432000);

        BUILDER.comment(
                "Ticks for a full overclock to decay away once the machine has no work or no power.",
                "The ramp never resets between recipes -- only idling or losing power cools a machine down.");
        OVERCLOCK_DECAY_TICKS = BUILDER.defineInRange("overclockDecayTicks", 600, 1, 432000);

        BUILDER.comment("Ticks between automatic push/pull passes on configured faces.");
        AUTO_IO_INTERVAL_TICKS = BUILDER.defineInRange("autoIoIntervalTicks", 10, 1, 200);

        BUILDER.comment("Ticks an idle machine waits before looking for work again.");
        IDLE_RECHECK_TICKS = BUILDER.defineInRange("idleRecheckTicks", 20, 1, 200);

        BUILDER.pop();

        BUILDER.comment(
                "What the machines that make things draw. Each of them names its tier (energyTier in",
                "its own section), 1 the simplest to 5 the hardest, and draws that tier's FE a tick",
                "for one operation, bare: a multiblock draws it for every item of its batch, and speed,",
                "overclock and the batch scale on top.").push("energy_tiers");
        BUILDER.comment("FE a tick of one operation at tiers 1 to 5:");
        ENERGY_TIER_PER_TICK = BUILDER.<Number>defineList("energyPerTick",
                dev.symo.actualgenerators.machine.EnergyTier.shipped(), entry -> entry instanceof Number);

        BUILDER.pop();

        BUILDER.comment("Per-machine balance.").push("corrosion_cell");

        BUILDER.comment(
                "FE/t produced while oxidizing, before speed and batch scaling.",
                "A low trickle for a long time: the cell is a slow burner rather than a burst",
                "generator, so the copper it converts is worth a batch and the rate never is.",
                "Fully sped up and overclocked one still only makes about 33 x sqrt(9) = 99 FE/t,",
                "and only stack upgrades take it past that.");
        CORROSION_CELL_FE_PER_TICK = BUILDER.defineInRange("energyPerTick", 33, 0, 1_000_000);

        BUILDER.comment(
                "Ticks to advance one copper item by one oxidation stage, at base speed.",
                "This is what decides the value of the copper rather than the rate: at the defaults",
                "one stage is worth 33 x 1200 = 39,600 FE, and a block taken all the way from fresh",
                "to oxidized is worth three stages, 118,800 FE. Running the cell hot cuts that yield",
                "-- speed pays sublinearly for generators -- so patience is the efficient play.",
                "That is a full block. One made of less copper takes its share of the time and pays",
                "as much less, by the cheapest recipe there is for it: a quarter for Cut Copper.");
        CORROSION_CELL_TICKS_PER_STAGE = BUILDER.defineInRange("ticksPerStage", 1200, 1, 72000);

        BUILDER.comment("Internal FE buffer, before energy upgrades.");
        CORROSION_CELL_CAPACITY = BUILDER.defineInRange("capacity", 100_000L, 0L, Long.MAX_VALUE);

        BUILDER.comment("FE/t each face may move, before energy upgrades.");
        CORROSION_CELL_TRANSFER = BUILDER.defineInRange("transferRate", 1_000, 0, Integer.MAX_VALUE);

        BUILDER.pop();

        BUILDER.push("hydrostatic_generator");

        BUILDER.comment(
                "FE/t earned per water block in the column above the generator.",
                "This generator burns no fuel, so it takes no speed or overclock upgrades --",
                "its output is whatever the shaft you flooded is worth, and nothing else.");
        HYDROSTATIC_FE_PER_COLUMN_BLOCK = BUILDER.defineInRange("energyPerColumnBlock", 2, 0, 1_000_000);

        BUILDER.comment("Water blocks counted above the generator. Deeper than this pays nothing more.");
        HYDROSTATIC_MAX_COLUMN = BUILDER.defineInRange("maxColumn", 16, 1, 384);

        BUILDER.comment(
                "Ticks between re-measurements of the water column.",
                "Breaking or placing right above the generator is noticed immediately; this only",
                "bounds how long a change further up the shaft can go unnoticed.");
        HYDROSTATIC_COLUMN_RECHECK_TICKS = BUILDER.defineInRange("columnRecheckTicks", 40, 1, 6000);

        BUILDER.comment("Internal FE buffer, before energy upgrades.");
        HYDROSTATIC_CAPACITY = BUILDER.defineInRange("capacity", 20_000L, 0L, Long.MAX_VALUE);

        BUILDER.comment("FE/t each face may move, before energy upgrades.");
        HYDROSTATIC_TRANSFER = BUILDER.defineInRange("transferRate", 200, 0, Integer.MAX_VALUE);

        BUILDER.pop();

        BUILDER.push("photovore");

        BUILDER.comment(
                "FE earned per point of light in a block it eats, before what the block is worth.",
                "At the defaults a torch (light 14) is worth 8,400 FE.");
        PHOTOVORE_FE_PER_LIGHT_LEVEL = BUILDER.defineInRange("energyPerLightLevel", 600, 0, 1_000_000);

        BUILDER.comment(
                "What a block in actualgenerators:photovore_food/rich and .../precious is worth, in",
                "thousandths, over a plain light source. Light level alone cannot price food -- a torch",
                "and a block of glowstone are one light level apart and nothing like one recipe apart --",
                "so the ladder is two more block tags a datapack owns. Rich is what a player farms",
                "(glowstone, sea lanterns, shroomlight, end rods); precious is what they hunt (froglights).",
                "At the defaults a glowstone block is worth 36,000 FE and a froglight 108,000.");
        PHOTOVORE_RICH_PERMILLE = BUILDER.defineInRange("richPermille", 4_000, 1_000, 1_000_000);
        PHOTOVORE_PRECIOUS_PERMILLE = BUILDER.defineInRange("preciousPermille", 12_000, 1_000, 1_000_000);

        BUILDER.comment(
                "How far it reaches for light, in blocks. Raising this widens the periodic scan",
                "cubically, so it is the one number here with a real server cost.");
        PHOTOVORE_RADIUS = BUILDER.defineInRange("radius", 5, 1, 16);

        BUILDER.comment("Ticks to finish one meal, at base speed.");
        PHOTOVORE_GRAZE_TICKS = BUILDER.defineInRange("grazeTicks", 200, 1, 72000);

        BUILDER.comment(
                "Minimum ticks between searches for new light. Nothing tells a block that a torch",
                "went up six blocks away, so this is a poll -- but it only runs when the machine",
                "has run out of food and has room for power.");
        PHOTOVORE_SCAN_INTERVAL_TICKS = BUILDER.defineInRange("scanIntervalTicks", 200, 20, 72000);

        BUILDER.comment("Internal FE buffer, before energy upgrades. A meal lands in one lump, so it holds several.");
        PHOTOVORE_CAPACITY = BUILDER.defineInRange("capacity", 2_000_000L, 0L, Long.MAX_VALUE);

        BUILDER.comment("FE/t each face may move, before energy upgrades.");
        PHOTOVORE_TRANSFER = BUILDER.defineInRange("transferRate", 20_000, 0, Integer.MAX_VALUE);

        BUILDER.pop();

        BUILDER.push("impact_dynamo");

        BUILDER.comment(
                "FE earned per block of the drop, for every falling block that lands on the dynamo.",
                "At the defaults a sand block dropped down a full 64-block shaft is worth 2,560 FE,",
                "and the sand itself lands in the dynamo's buffer rather than being destroyed.");
        IMPACT_DYNAMO_FE_PER_BLOCK_FALLEN = BUILDER.defineInRange("energyPerBlockFallen", 40, 0, 1_000_000);

        BUILDER.comment("The longest drop that still pays. Anything further is free height, not free power.");
        IMPACT_DYNAMO_MAX_FALL_DISTANCE = BUILDER.defineInRange("maxFallDistance", 64, 1, 384);

        BUILDER.comment(
                "How long one landing counts as work, for the warm-up ramp.",
                "A dynamo fed more often than this stays warm and climbs towards its full rate;",
                "one that is fed slower cools back down between blocks.");
        IMPACT_DYNAMO_WARM_TICKS = BUILDER.defineInRange("warmTicksPerImpact", 40, 1, 72000);

        BUILDER.comment("Internal FE buffer, before energy upgrades.");
        IMPACT_DYNAMO_CAPACITY = BUILDER.defineInRange("capacity", 30_000L, 0L, Long.MAX_VALUE);

        BUILDER.comment("FE/t each face may move, before energy upgrades.");
        IMPACT_DYNAMO_TRANSFER = BUILDER.defineInRange("transferRate", 400, 0, Integer.MAX_VALUE);

        BUILDER.pop();

        BUILDER.push("spawner_siphon");

        BUILDER.comment(
                "FE earned for each spawn the siphon holds back.",
                "The rate is read from the spawner itself -- spawn count divided by its average",
                "delay -- so a vanilla spawner (4 mobs every 200-800 ticks) is worth 400 FE/t and a",
                "spawner another mod has upgraded pays more without any code here knowing about it:",
                "a fully modified Apotheosis spawner (16 mobs every 10 ticks) makes 80,000 FE/t.",
                "A spawner is a place a player found and cleared, and an upgraded one is a long bill",
                "of a modpack's own materials, so both ends of that are meant to be worth the trip.");
        SPAWNER_SIPHON_FE_PER_SPAWN = BUILDER.defineInRange("energyPerSpawn", 50_000, 0, 10_000_000);

        BUILDER.comment(
                "Ticks between readings of the attached spawner.",
                "Each reading also pushes the spawner's countdown back out of reach, so this doubles",
                "as how long a spawner would have to slip if the siphon stopped.");
        SPAWNER_SIPHON_SAMPLE_INTERVAL_TICKS = BUILDER.defineInRange("sampleIntervalTicks", 40, 1, 6000);

        BUILDER.comment("Internal FE buffer, before energy upgrades.");
        SPAWNER_SIPHON_CAPACITY = BUILDER.defineInRange("capacity", 2_000_000L, 0L, Long.MAX_VALUE);

        BUILDER.comment(
                "FE/t each face may move, before energy upgrades. It has to cover a spawner a mod",
                "has cranked up, or the siphon's own face is what caps it.");
        SPAWNER_SIPHON_TRANSFER = BUILDER.defineInRange("transferRate", 20_000, 0, Integer.MAX_VALUE);

        BUILDER.pop();

        BUILDER.push("enchantment_combustor");

        BUILDER.comment(
                "FE earned per level of enchantment burned off an item.",
                "At the defaults a Sharpness V book is worth 1,250,000 FE and the book comes back out",
                "blank. Levels are summed across every enchantment on the item, so a fully kitted",
                "tool pays for each of them -- a pickaxe with Efficiency V, Fortune III, Unbreaking III",
                "and Mending is worth 3,000,000.");
        COMBUSTOR_FE_PER_ENCHANTMENT_LEVEL = BUILDER.defineInRange("energyPerEnchantmentLevel", 250_000, 0, 100_000_000);

        BUILDER.comment("Ticks to strip one item, at base speed.");
        COMBUSTOR_TICKS_PER_ITEM = BUILDER.defineInRange("ticksPerItem", 1_000, 1, 72000);

        BUILDER.comment("Internal FE buffer, before energy upgrades.");
        COMBUSTOR_CAPACITY = BUILDER.defineInRange("capacity", 8_000_000L, 0L, Long.MAX_VALUE);

        BUILDER.comment("FE/t each face may move, before energy upgrades.");
        COMBUSTOR_TRANSFER = BUILDER.defineInRange("transferRate", 20_000, 0, Integer.MAX_VALUE);

        BUILDER.pop();

        BUILDER.push("multiblocks");
        BUILDER.comment(
                "How many blocks a controller lays a tick when a player presses Build. The blocks",
                "come out of that player's own inventory and nothing else is spent, so this is only",
                "how long they stand and watch: the biggest Tesla Array is eight thousand blocks,",
                "which is about half a minute at the default.");
        MULTIBLOCK_BUILD_PER_TICK = BUILDER.defineInRange("blocksPlacedPerTick", 16, 1, 256);

        BUILDER.comment(
                "What a hatch of each grade is, one entry per tier: plain, iron, gold, diamond, netherite,",
                "ultimate.",
                "An item hatch has this many slots (18 at most, what its window has room for) holding this many",
                "items each (8,192 at most); a fluid hatch's tank holds this many millibuckets; an energy hatch lends this much FE to the controller's buffer (the",
                "plain one nothing: the box is the grade and a hatch is a door). What is in the buffer",
                "stays when a hatch goes, so a rebuild or a broken hatch loses nothing.");
        HATCH_ENERGY_CAPACITY = BUILDER.<Number>defineList("hatchEnergyCapacity",
                List.of(0L, 16_000_000L, 128_000_000L, 1_024_000_000L, 8_192_000_000L, 65_536_000_000L), entry -> entry instanceof Number);
        HATCH_ITEM_SLOTS = BUILDER.<Number>defineList("hatchItemSlots",
                List.of(4, 6, 9, 12, 12, 12), entry -> entry instanceof Number);
        HATCH_ITEMS_PER_SLOT = BUILDER.<Number>defineList("hatchItemsPerSlot",
                List.of(64, 128, 256, 512, 1024, 2048), entry -> entry instanceof Number);
        HATCH_FLUID_CAPACITY = BUILDER.<Number>defineList("hatchFluidCapacity",
                List.of(8_000, 16_000, 64_000, 256_000, 1_024_000, 4_096_000), entry -> entry instanceof Number);

        BUILDER.pop();

        BUILDER.push("crude_blast_furnace");

        BUILDER.comment(
                "The shortest and tallest the 3x3 box may be. The blocks inside are the operations at a",
                "time, and the height is the draft: an operation takes the recipe's ticks times minHeight",
                "over the box's height, so a 4-tall runs a third faster than a 3-tall.");
        CRUDE_FURNACE_MIN_HEIGHT = BUILDER.defineInRange("minHeight", 3, 3, 15);
        CRUDE_FURNACE_MAX_HEIGHT = BUILDER.defineInRange("maxHeight", 4, 3, 15);

        BUILDER.comment(
                "Burn ticks an operation costs per item made, drawn from the fuel pool when it starts.",
                "A piece of coal is 1600 ticks, so 200 covers eight items. Nothing burns while it waits.");
        CRUDE_FURNACE_FUEL_TICKS_PER_ITEM = BUILDER.defineInRange("fuelTicksPerItem", 200, 1, 72000);

        BUILDER.comment(
                "The heat rank this furnace fires: blast smelting recipes with a heat up to this run here.",
                "Hotter ones wait for the Electric Blast Furnace.");
        CRUDE_FURNACE_HEAT = BUILDER.defineInRange("heat", 1, 1, 10);

        BUILDER.comment(
                "Set to Smelting, the furnace does what a plain furnace smelts, as many items at a time as it does",
                "operations. Ticks such a batch takes in the shortest box; a taller one is faster as above. Each item",
                "costs fuelTicksPerItem.");
        CRUDE_FURNACE_SMELTING_TICKS = BUILDER.defineInRange("smeltingTicks", 20, 1, 72000);

        BUILDER.pop();

        BUILDER.push("electric_blast_furnace");

        BUILDER.comment(
                "Internal FE buffer per block of interior. The interior is the batch, so a bigger furnace",
                "holds the same seconds of its own work.");
        EBF_CAPACITY = BUILDER.defineInRange("capacityPerInteriorBlock", 100_000L, 0L, Long.MAX_VALUE);

        BUILDER.comment("No longer read since the energy tiers (2026-12-15): energyTier sets what it draws.");
        EBF_ENERGY_PER_ITEM_TICK_PER_HEAT = BUILDER.defineInRange("energyPerItemTickPerHeat", 20, 1, 1_000_000);

        BUILDER.comment(
                "Its tier in energy_tiers. It draws the tier's FE a tick for every item of the batch on",
                "copper coils and more on hotter ones by the ratio of the heats; a hotter furnace runs a",
                "recipe faster by the same ratio, so an item costs the same whatever the coils.");
        EBF_ENERGY_TIER = BUILDER.defineInRange("energyTier", 3, 1, 5);

        BUILDER.comment(
                "The heat each grade of coil gives; the furnace runs at its worst coil's. Blast smelting",
                "recipes with a heat up to it run there. The Crude Blast Furnace fires heat 1.");
        EBF_COPPER_COIL_HEAT = BUILDER.defineInRange("copperCoilHeat", 2, 1, 10);
        EBF_CONSTANTAN_COIL_HEAT = BUILDER.defineInRange("constantanCoilHeat", 3, 1, 10);

        BUILDER.comment(
                "Set to Smelting, the furnace does what a plain furnace smelts, a batch of one kind at a time. Ticks such",
                "a batch takes at heat 1: a hotter furnace divides them by its heat. At the default an item costs 5,000 FE",
                "on copper coils.");
        EBF_SMELTING_TICKS = BUILDER.defineInRange("smeltingTicks", 20, 1, 72000);

        BUILDER.pop();

        BUILDER.push("refinery");

        BUILDER.comment(
                "Internal FE buffer per block of interior. The interior is the batch, so a bigger column",
                "holds the same seconds of its own work.");
        REFINERY_CAPACITY = BUILDER.defineInRange("capacityPerInteriorBlock", 400_000L, 0L, Long.MAX_VALUE);

        BUILDER.comment("No longer read since the energy tiers (2026-12-15): energyTier sets what it draws.");
        REFINERY_ENERGY_PER_OPERATION_TICK = BUILDER.defineInRange("energyPerOperationTick", 10, 1, 1_000_000);

        BUILDER.comment(
                "Its tier in energy_tiers: the tier's FE a tick for every operation in the batch. An",
                "operation's FE is that times its recipe's ticks, whatever the stop.");
        REFINERY_ENERGY_TIER = BUILDER.defineInRange("energyTier", 3, 1, 5);

        BUILDER.pop();

        BUILDER.push("chemical_reactor");

        BUILDER.comment("Internal FE buffer per block of interior.");
        REACTOR_CAPACITY = BUILDER.defineInRange("capacityPerInteriorBlock", 200_000L, 0L, Long.MAX_VALUE);

        BUILDER.comment("No longer read since the energy tiers (2026-12-15): energyTier sets what it draws.");
        REACTOR_ENERGY_PER_OPERATION_TICK = BUILDER.defineInRange("energyPerOperationTick", 20, 1, 1_000_000);

        BUILDER.comment(
                "Its tier in energy_tiers: the tier's FE a tick for every operation in the batch. An",
                "operation's FE is that times its recipe's ticks, whatever the stop.");
        REACTOR_ENERGY_TIER = BUILDER.defineInRange("energyTier", 3, 1, 5);

        BUILDER.pop();

        BUILDER.push("growth_chamber");

        BUILDER.comment("Internal FE buffer per operation the vessel holds.");
        CHAMBER_CAPACITY = BUILDER.defineInRange("capacityPerOperation", 4_000_000L, 0L, Long.MAX_VALUE);

        BUILDER.comment(
                "Its tier in energy_tiers: the tier's FE a tick for every operation at a time. An",
                "operation's FE is that times its recipe's ticks, whatever the stop.");
        CHAMBER_ENERGY_TIER = BUILDER.defineInRange("energyTier", 4, 1, 5);

        BUILDER.comment(
                "It wants quiet: a piston, an explosion, a falling block landing or a Drilling Rig at",
                "work within quietRadius blocks sets the growth back by shakePercent of the whole, at",
                "most once in shakeIntervalTicks. 0 in either of the first two and nothing disturbs it.");
        CHAMBER_QUIET_RADIUS = BUILDER.defineInRange("quietRadius", 16, 0, 16);
        CHAMBER_SHAKE_PERCENT = BUILDER.defineInRange("shakePercent", 10, 0, 100);
        CHAMBER_SHAKE_INTERVAL = BUILDER.defineInRange("shakeIntervalTicks", 100, 1, 72_000);

        BUILDER.pop();

        BUILDER.push("drilling_rig");

        BUILDER.comment("Internal FE buffer per operation at a time.");
        RIG_CAPACITY = BUILDER.defineInRange("capacityPerOperation", 4_000_000L, 0L, Long.MAX_VALUE);

        BUILDER.comment(
                "Its tier in energy_tiers: the tier's FE a tick for every operation at a time, drilling",
                "down and bringing ore up alike.");
        RIG_ENERGY_TIER = BUILDER.defineInRange("energyTier", 3, 1, 5);

        BUILDER.comment("Ticks a block of the way down to the bedrock takes, before speed upgrades.");
        RIG_TICKS_PER_BLOCK = BUILDER.defineInRange("ticksPerBlock", 20, 1, 72_000);

        BUILDER.comment(
                "How much of what a chunk gives is its first ore, its second and so on: as many ores a",
                "chunk as numbers here. Which ores there are to pick from, in which dimension and how",
                "often, is the drilling recipes' to say, which a data pack can change.");
        RIG_ORE_SHARES = BUILDER.<Number>defineList("oreShares",
                dev.symo.actualgenerators.processing.ChunkOres.shippedShares(), entry -> entry instanceof Number number && number.intValue() > 0);

        BUILDER.comment(
                "What one Ore Map in a rig adds to its ore's share, as a multiple of that share: 1 doubles",
                "it, a second map of the same ore adds as much again, 0 and maps do nothing.");
        RIG_ORE_MAP_BONUS = BUILDER.defineInRange("oreMapBonus", 1.0, 0.0, 100.0);

        BUILDER.pop();

        BUILDER.push("particle_collider");

        BUILDER.comment("Internal FE buffer per collision at a time.");
        COLLIDER_CAPACITY = BUILDER.defineInRange("capacityPerOperation", 100_000_000L, 0L, Long.MAX_VALUE);

        BUILDER.comment(
                "Its tier in energy_tiers: the tier's FE a tick for every collision at a time up to the small",
                "ring's top beam, and as many times that as the beam has more TeV, up to the large ring's top",
                "beam. Every ring takes as long for a recipe, so a collision costs the same on any ring.");
        COLLIDER_ENERGY_TIER = BUILDER.defineInRange("energyTier", 5, 1, 5);

        BUILDER.comment(
                "The fastest beam of the small, the middle and the large ring, in TeV. The game shows how",
                "fast that is, as a share of the speed of light: 1 TeV is 0.066, 2 are 0.103, 7 are 0.132,",
                "14 are 0.198 and 12,200,000,000,000,000 are 0.99.");
        COLLIDER_BEAM_TOPS = BUILDER.<Number>defineList("topBeam",
                dev.symo.actualgenerators.processing.ParticleColliderBlockEntity.shippedTops(), entry -> entry instanceof Number number && number.intValue() > 0);

        BUILDER.comment(
                "The far right of the large ring's slider, in TeV: what two particles need to make a black",
                "hole. Faster than its top beam takes no larger ring, only more power.");
        COLLIDER_FULL_SPEED = BUILDER.defineInRange("fullSpeed", 12_200_000_000_000_000L, 1L, Long.MAX_VALUE);

        BUILDER.comment(
                "FE a tick for one collision at that speed. Between the large ring's top beam and there, every",
                "ten times as many TeV cost the same number of times as much.");
        COLLIDER_FULL_SPEED_ENERGY = BUILDER.defineInRange("fullSpeedEnergy", 20_000_000, 1, Integer.MAX_VALUE);

        BUILDER.comment(
                "How fast a particle slows down in the ticks it is not paid for: it stands still after",
                "climbTicks / fallFactor ticks, and with a fallFactor of 0 it never slows down. How long it",
                "takes to speed up is the recipe's own time.");
        COLLIDER_CLIMB_TICKS = BUILDER.defineInRange("climbTicks", 1200, 1, 72_000);
        COLLIDER_FALL_FACTOR = BUILDER.defineInRange("fallFactor", 5, 0, 1000);

        BUILDER.pop();

        BUILDER.push("black_hole");

        BUILDER.comment("How large a black hole is when it is born, in per cent of the largest there is.");
        HOLE_BORN_SIZE = BUILDER.defineInRange("bornSize", 30.0, 0.1, 100.0);

        BUILDER.comment("What every block and every item it eats adds to its size, in per cent.");
        HOLE_SIZE_PER_THING = BUILDER.defineInRange("sizePerBlockOrItem", 0.02, 0.0, 100.0);

        BUILDER.comment("Ticks in which it loses one per cent by itself, loose or in a cell. Counted while its chunk is loaded, whoever is near.");
        HOLE_SHRINK_TICKS = BUILDER.defineInRange("ticksPerPercentLost", 72_000, 1, Integer.MAX_VALUE);

        BUILDER.comment("A black hole smaller than this, in per cent, fades away with a flash.");
        HOLE_FADE_SIZE = BUILDER.defineInRange("fadesBelow", 5.0, 0.0, 100.0);

        BUILDER.comment(
                "How many blocks or items it swallows in a tick for every per cent of its size. What it eats",
                "faster than that piles up.");
        HOLE_SWALLOW_PER_PERCENT = BUILDER.defineInRange("swallowedPerTickAndPercent", 0.25, 0.0, 1_000.0);

        BUILDER.comment("With more than this many blocks piled up it falls in on itself and is gone.");
        HOLE_PILED_UP = BUILDER.defineInRange("piledUpAtMost", 600, 1, 1_000_000);

        BUILDER.comment(
                "One of 100 % has no room left. Once more than this many items and blocks were thrown to it all the",
                "same, it falls in on itself and is gone.");
        HOLE_OVERFED = BUILDER.defineInRange("overfedAtMost", 256, 1, 1_000_000);

        BUILDER.comment("How many blocks from its middle a loose black hole eats, and never further.");
        HOLE_REACH = BUILDER.defineInRange("reach", 11, 2, 16);

        BUILDER.comment("Ticks in which a loose black hole eats one block further.");
        HOLE_TICKS_PER_BLOCK = BUILDER.defineInRange("ticksPerBlock", 40, 1, 72_000);

        BUILDER.comment("No black hole is made this many blocks from another one.");
        HOLE_APART = BUILDER.defineInRange("apart", 32, 0, 128);

        BUILDER.comment("How far a loose black hole pulls at items, mobs and players, in blocks.");
        HOLE_PULL_RANGE = BUILDER.defineInRange("pullRange", 24, 0, 64);

        BUILDER.comment(
                "How much faster each tick whatever is right beside it gets, in blocks a tick. Half as far as it",
                "pulls it is a quarter of that, and nothing at the end of its range. Gravity is 0.08.");
        HOLE_PULL = BUILDER.defineInRange("pull", 0.15, 0.0, 4.0);

        BUILDER.comment("The damage every 10 ticks to mobs and players that touch it.");
        HOLE_DAMAGE = BUILDER.defineInRange("damage", 1_000, 0, 1_000_000);

        BUILDER.comment("FE a Containment Cell takes every tick while it holds a black hole.");
        CELL_ENERGY_PER_TICK = BUILDER.defineInRange("cellEnergyPerTick", 2_000_000L, 0L, 1_000_000_000_000L);

        BUILDER.comment("For how many ticks a Containment Cell holds without power. It comes with that much and never holds more.");
        CELL_TICKS_HELD = BUILDER.defineInRange("cellTicksHeld", 12_000, 1, 1_728_000);

        BUILDER.comment("The largest black hole a Containment Cell can be put round, in per cent.");
        CELL_HOLDS_AT_MOST = BUILDER.defineInRange("cellHoldsAtMost", 80.0, 0.0, 100.0);

        BUILDER.comment("How many items a tick the Item Hatches of a Containment Cell feed to it. They never stop by themselves, however large it gets.");
        CELL_FED_PER_TICK = BUILDER.defineInRange("cellFedPerTick", 1, 1, 64);

        BUILDER.comment("A black hole larger than this, in per cent, breaks the force field of its cell.");
        CELL_BREAKS_ABOVE = BUILDER.defineInRange("cellBreaksAbove", 90.0, 0.0, 100.0);

        BUILDER.comment("After how many ticks above that size the force field is broken. Below it the field heals twice as fast.");
        CELL_BREAK_TICKS = BUILDER.defineInRange("cellBreakTicks", 200, 1, 72_000);

        BUILDER.comment("How many blocks from its middle a black hole that broke out of its cell eats at once.");
        HOLE_REACH_BROKEN_OUT = BUILDER.defineInRange("reachWhenBrokenOut", 3, 1, 16);

        BUILDER.comment("A pebble that comes nearer to the middle of a black hole than this falls in, in times the radius of the black ball.");
        PEBBLE_FALLS_IN = BUILDER.defineInRange("pebbleFallsInWithin", 1.9, 1.0, 32.0);

        BUILDER.comment(
                "How far from the middle a pebble splits is a number every black hole keeps to itself: somewhere between",
                "these two, in times the radius of the ball, and another one after every pebble that split.");
        PEBBLE_SPLITS_NEAREST = BUILDER.defineInRange("pebbleSplitsNearest", 2.8, 1.0, 32.0);
        PEBBLE_SPLITS_FARTHEST = BUILDER.defineInRange("pebbleSplitsFarthest", 6.0, 1.0, 32.0);

        BUILDER.comment("How far the new place is from the one before at the least, in times the radius.");
        PEBBLE_SPLITS_MOVE = BUILDER.defineInRange("pebbleSplitsMove", 0.8, 0.0, 32.0);

        BUILDER.comment("How far to either side of that place a pebble still splits, in times the radius, and what every per cent of size adds to it.");
        PEBBLE_SPLITS_HALF = BUILDER.defineInRange("pebbleSplitsHalf", 0.55, 0.0, 16.0);
        PEBBLE_SPLITS_HALF_PER_PERCENT = BUILDER.defineInRange("pebbleSplitsHalfPerPercent", 0.006, 0.0, 1.0);

        BUILDER.comment("What a pebble that falls in adds to the size of a black hole, in per cent.");
        PEBBLE_GROWS = BUILDER.defineInRange("pebbleEaten", 2.0, 0.0, 100.0);

        BUILDER.comment("What a pebble that splits takes off it, in per cent: at least this, and at most.");
        PEBBLE_SHRINKS_LEAST = BUILDER.defineInRange("pebbleSplitLeast", 3.0, 0.0, 100.0);
        PEBBLE_SHRINKS_MOST = BUILDER.defineInRange("pebbleSplitMost", 6.0, 0.0, 100.0);

        BUILDER.comment("How long the Slingshot is drawn until it is drawn all the way, in ticks.");
        SLINGSHOT_DRAW_TICKS = BUILDER.defineInRange("slingshotDrawTicks", 20, 1, 1_200);

        BUILDER.comment("How many blocks a tick what it shoots flies: hardly drawn, and drawn all the way.");
        SLINGSHOT_SLOWEST = BUILDER.defineInRange("slingshotSlowest", 0.5, 0.05, 4.0);
        SLINGSHOT_FASTEST = BUILDER.defineInRange("slingshotFastest", 1.6, 0.05, 4.0);

        BUILDER.comment("How strongly a black hole bends the way of what a Slingshot shot. More bends it more.");
        PEBBLE_BENT = BUILDER.defineInRange("pebbleBent", 2.0, 0.0, 16.0);

        BUILDER.pop();

        BUILDER.push("corium");
        BUILDER.comment(
                "What Corium takes off whatever lives and stands in it, a hit, in half hearts. Lava takes 4,",
                "twice a second, and Corium hits as often. It is fire damage like lava's: Fire Resistance",
                "stops all of it. Corium lights no block and does not meet water. 0 makes it harmless.");
        CORIUM_DAMAGE = BUILDER.defineInRange("damagePerHit", 40, 0, 10_000);
        BUILDER.pop();

        BUILDER.push("tesla_array");

        BUILDER.comment(
                "FE/t for every block of Tesla Coil in a rod whose top can see the sky, in clear",
                "weather, before the warm-up ramp. The coil in a rod is its winding:",
                "the outside of it, not the copper core, so a wider rod is worth its circumference",
                "rather than its area. At the defaults the five sizes make 56k, 512k, 960k, 2.56M",
                "and 3.4M FE/t, and twenty times that under a seeded storm.");
        TESLA_FE_PER_COIL = BUILDER.defineInRange("energyPerCoil", 1_000, 0, 10_000_000);

        BUILDER.comment(
                "What the weather over the field multiplies the rating by, in thousandths.",
                "A thunderstorm is the whole point of the array, so it is worth twenty times a clear",
                "sky: with cloud seeding a field can hold one over itself for half its cooldown, which",
                "is what makes the water and the FE a seeding costs worth spending. A natural storm",
                "over the world pays the same.");
        TESLA_RAIN_PERMILLE = BUILDER.defineInRange("rainPermille", 2_000, 0, 1_000_000);
        TESLA_STORM_PERMILLE = BUILDER.defineInRange("stormPermille", 20_000, 0, 1_000_000);

        BUILDER.comment("How often the array looks at what stands over its cages. A handful of lookups.");
        TESLA_SKY_INTERVAL = BUILDER.defineInRange("skyCheckIntervalTicks", 40, 1, 12_000);

        BUILDER.comment(
                "Cloud seeding: the water and the FE one storm costs, the size an array must be before",
                "it can seed at all, how long the array is held off afterwards, and how long the storm",
                "it makes lasts. The storm stands over the field and nowhere else, so it may last a",
                "good while: half the cooldown, which puts a seeded field at the storm rate half the",
                "time and leaves the other half to earn the FE for the next one.");
        TESLA_SEED_WATER = BUILDER.defineInRange("stormSeedWater", 64_000, 0, Integer.MAX_VALUE);
        TESLA_SEED_ENERGY = BUILDER.defineInRange("stormSeedEnergy", 10_000_000L, 0L, Long.MAX_VALUE);
        TESLA_SEED_SIZE = BUILDER.defineInRange("stormSeedSize", 3, 1, 5);
        TESLA_SEED_COOLDOWN = BUILDER.defineInRange("stormSeedCooldownTicks", 48_000, 0, 1_000_000);
        TESLA_STORM_TICKS = BUILDER.defineInRange("stormTicks", 24_000, 1, 1_000_000);

        BUILDER.comment(
                "How far the seeded storm reaches past the edge of the field, in chunks. Nothing",
                "outside it sees rain, hears thunder or is affected in any way.");
        TESLA_STORM_RADIUS_CHUNKS = BUILDER.defineInRange("stormRadiusChunks", 2, 0, 16);

        BUILDER.comment(
                "Internal FE buffer per coil block. It follows the structure, so a bigger array holds",
                "the same seconds of its own",
                "output: at the default, one second of a storm (energyPerCoil x the storm factor x 20",
                "ticks), twenty of a clear sky. The buffer of the smallest array allowed to seed must",
                "cover stormSeedEnergy or nothing can ever fire.");
        TESLA_CAPACITY = BUILDER.defineInRange("capacityPerCoil", 400_000L, 0L, Long.MAX_VALUE);

        BUILDER.pop();

        BUILDER.push("geothermal_tap");

        BUILDER.comment("No longer read since 2026-12-15: energyPerTickAt15x15 sets the rating.");
        GEOTHERMAL_FE_PER_TICK = BUILDER.defineInRange("energyPerTick", 300, 0, 1_000_000);

        BUILDER.comment(
                "FE/t of a 15x15 plate at full depth with heat in the pocket, before the warm-up ramp.",
                "Another plate makes this times (its blocks / 225) squared: a 5x5 makes an 81st of it,",
                "so a small tap starts a base and only a wide one runs it.");
        GEOTHERMAL_FE_PER_TICK_AT_15 = BUILDER.defineInRange("energyPerTickAt15x15", 67_500, 0, 100_000_000);

        BUILDER.comment("The widest the plate may be on a side. Odd, so the cap sits centered; an even value rounds down.");
        GEOTHERMAL_MAX_SIZE = BUILDER.defineInRange("maxSize", 15, 5, 31);

        BUILDER.comment(
                "How the rating falls off with height above the world floor: full within fullDepth",
                "blocks of it, nothing at reach blocks or more, a straight line between.");
        GEOTHERMAL_FULL_DEPTH = BUILDER.defineInRange("fullDepth", 8, 0, 384);
        GEOTHERMAL_REACH = BUILDER.defineInRange("reach", 48, 1, 384);

        BUILDER.comment(
                "The heat pocket under a chunk, rolled once per chunk from the world seed: the chance",
                "there is one at all, in percent, and the FE it holds when there is.");
        GEOTHERMAL_POCKET_CHANCE = BUILDER.defineInRange("pocketChancePercent", 60, 0, 100);
        GEOTHERMAL_POCKET_MIN = BUILDER.defineInRange("pocketMinEnergy", 2_000_000_000L, 0L, Long.MAX_VALUE);
        GEOTHERMAL_POCKET_MAX = BUILDER.defineInRange("pocketMaxEnergy", 8_000_000_000L, 0L, Long.MAX_VALUE);

        BUILDER.comment("FE a pocket regrows per tick, worked out when something draws on it. Nothing ticks.");
        GEOTHERMAL_POCKET_REGEN = BUILDER.defineInRange("pocketRegenPerTick", 250, 0, 1_000_000);

        BUILDER.comment(
                "FE a 15x15 plate makes per millibucket of Thermal Brine left in the fluid output hatches.",
                "Full hatches collect no more.");
        GEOTHERMAL_FE_PER_BRINE_MB = BUILDER.defineInRange("energyPerBrineMillibucket", 100_000, 1, Integer.MAX_VALUE);

        BUILDER.comment(
                "How the brine grows with the plate: another plate brings up that of a 15x15 times (its",
                "blocks / 225) to this power. 1 is by its area: a 5x5 brings up a 9th of the brine for an",
                "81st of the FE. 2 grows as the FE do, so every plate makes the same FE per millibucket,",
                "and at 0 every plate brings up the same.");
        GEOTHERMAL_BRINE_AREA_POWER = BUILDER.defineInRange("brineAreaPower", 1.0, 0.0, 4.0);

        BUILDER.comment("Internal FE buffer per block of plate.");
        GEOTHERMAL_CAPACITY = BUILDER.defineInRange("capacity", 40_000L, 0L, Long.MAX_VALUE);

        BUILDER.pop();

        BUILDER.push("resonance_crusher");

        BUILDER.comment("No longer read since the energy tiers (2026-12-15): energyTier sets what it draws.");
        CRUSHER_FE_PER_TICK = BUILDER.defineInRange("energyPerTick", 40, 0, 1_000_000);

        BUILDER.comment(
                "Its tier in energy_tiers: the tier's FE a tick while crushing, before speed and batch.",
                "Speed costs power superlinearly and batching costs it linearly, so a crusher run",
                "wide is far cheaper per item than one run fast -- which is the whole trade.");
        CRUSHER_ENERGY_TIER = BUILDER.defineInRange("energyTier", 1, 1, 5);

        BUILDER.comment("Ticks one operation takes at base speed, for recipes that do not set their own.");
        CRUSHER_TICKS = BUILDER.defineInRange("ticksPerOperation", 100, 1, 72000);

        BUILDER.comment(
                "How much longer the first run on an unfamiliar material takes.",
                "That run is the calibration: the crusher is working out what frequency the material",
                "rings at. It gives nothing extra, and it happens exactly once per material -- after that",
                "the frequency is written down, and a Config Card copies it to the next crusher.");
        CRUSHER_CALIBRATION_MULTIPLIER = BUILDER.defineInRange("calibrationMultiplier", 4, 1, 64);

        BUILDER.comment(
                "Permille chance, per item crushed, of shaking an extra one loose once tuned.",
                "This is what calibrating buys for everything that is no ore: at 250 a tuned crusher",
                "makes an extra item from every fourth. 0 makes tuning worth only the time it saves.",
                "Ores, raw ore and blocks of raw ore get tunedOreSavingPermille instead.");
        CRUSHER_BONUS_PERMILLE = BUILDER.defineInRange("tunedBonusPermille", 250, 0, 1000);

        BUILDER.comment(
                "Permille of its time, and so of its FE, that a tuned crusher saves on an ore, on raw ore",
                "and on a block of raw ore: every crushing recipe with \"ore\": true. Those give no extra",
                "item. At 250 a tuned crusher needs a quarter less for each.");
        CRUSHER_ORE_SAVING_PERMILLE = BUILDER.defineInRange("tunedOreSavingPermille", 250, 0, 900);

        BUILDER.comment(
                "Internal FE buffer for every ore of a batch (9, 45 or 175 by size), before energy upgrades",
                "and energy hatches.");
        CRUSHER_CAPACITY_PER_OPERATION = BUILDER.defineInRange("capacityPerOperation", 16_000L, 0L, Long.MAX_VALUE);

        BUILDER.comment("No longer read: the crusher is a multiblock, and capacityPerOperation sets its buffer.");
        CRUSHER_CAPACITY = BUILDER.defineInRange("capacity", 100_000L, 0L, Long.MAX_VALUE);

        BUILDER.comment("No longer read: FE comes in through the energy hatches.");
        CRUSHER_TRANSFER = BUILDER.defineInRange("transferRate", 1_000, 0, Integer.MAX_VALUE);

        BUILDER.pop();

        BUILDER.comment(
                "What the machines that work in the world around them have in common: the Block Shifter,",
                "the Harvester, the Pump and the Arc Pylon. Their tier upgrade buys reach and a larger batch;",
                "speed comes from the other upgrades alone.").push("world_machines");

        BUILDER.comment(
                "The longest edge of the area by tier (none, iron, gold, diamond, netherite, ultimate), and",
                "how many blocks from the machine its middle may be. The time a full look round takes",
                "grows with the cube of it.");
        AREA_EDGE_PER_TIER = BUILDER.<Number>defineList("areaEdgePerTier",
                List.of(5, 9, 13, 17, 25, 33), entry -> entry instanceof Number);

        BUILDER.comment(
                "How much one operation takes by tier (none, iron, gold, diamond, netherite, ultimate): so many",
                "blocks, plants, buckets or arcs, times what the Stack Upgrades make of it. Each of them is paid",
                "for, so twice as many draw twice the FE.");
        AREA_AT_ONCE_PER_TIER = BUILDER.<Number>defineList("atOncePerTier",
                List.of(1, 2, 4, 6, 10, 14), entry -> entry instanceof Number);

        BUILDER.comment("Blocks one machine may look at in a tick while it goes through its area.");
        AREA_POSITIONS_PER_TICK = BUILDER.defineInRange("positionsPerTick", 1024, 16, 65_536);

        BUILDER.comment(
                "Ticks before a machine that found nothing goes through its area again unasked. The game",
                "tells it about every block that changes and every plant that grows, so this is only for",
                "what a mod changes without a word. While that gives it work it looks sooner, every 20 ticks,",
                "and without a rest where one place in 64 it looks at gives it some.");
        AREA_LOOK_AGAIN_TICKS = BUILDER.defineInRange("lookAgainTicks", 600, 20, 72_000);

        BUILDER.comment("Ticks before a block a claim kept the machine from is asked about again.");
        AREA_REFUSED_TICKS = BUILDER.defineInRange("refusedAgainTicks", 1200, 20, 72_000);

        BUILDER.comment("Ticks between two looks of an Arc Pylon for what its dead dropped while its slots were full.");
        AREA_COLLECT_TICKS = BUILDER.defineInRange("collectTicks", 20, 1, 1200);

        BUILDER.comment(
                "Places one machine may change in one tick, and mobs a pylon may strike, whatever its",
                "upgrades; the rest of what it is at follows in the next ticks. A block taken, set or swapped,",
                "a crop cut and sown, a sapling, a source drained and its hole filled: one place each. The best",
                "upgrades come to 126 places a tick and 64 blocks of a tree, so as shipped this only spreads tall",
                "plants and the arcs over a crowd of mobs.",
                "Lower it for a server that lags, raise it with the upgrades.");
        AREA_MAX_WORK_PER_TICK = BUILDER.defineInRange("maxWorkPerTick", 128, 1, 65_536);

        BUILDER.comment(
                "The same for all of these machines on the server together. One machine gets no more of it than",
                "its even share among those that had something to do in the tick before, and at least one block:",
                "with more machines at work than this number they do more than it says.");
        AREA_MAX_WORK_OF_ALL = BUILDER.defineInRange("maxWorkPerTickOfAll", 512, 1, 1_048_576);

        BUILDER.pop();

        BUILDER.push("block_shifter");

        BUILDER.comment("Its tier in energy_tiers: the tier's FE a tick while it works, before speed and batch.");
        SHIFTER_ENERGY_TIER = BUILDER.defineInRange("energyTier", 1, 1, 5);

        BUILDER.comment("No longer read: baseTicks took its place.");
        SHIFTER_TICKS = BUILDER.defineInRange("ticksPerOperation", 10, 1, 72_000);

        BUILDER.comment(
                "Ticks one batch takes at base speed, once the machine knows its kind. The best upgrades are 9",
                "times as fast, so a number that 9 goes into loses nothing to rounding.");
        SHIFTER_BASE_TICKS = BUILDER.defineInRange("baseTicks", 9, 1, 72_000);

        BUILDER.comment("As how many blocks the first one of a kind counts: alone it takes that much longer.");
        SHIFTER_LEARN_MULTIPLIER = BUILDER.defineInRange("learnMultiplier", 4, 1, 64);

        BUILDER.comment("No longer read: blocksOfABook took its place.");
        SHIFTER_BLOCKS_PER_BOOK = BUILDER.defineInRange("blocksPerBook", 1024, 1, Integer.MAX_VALUE);

        BUILDER.comment("Blocks a Silk Touch or Fortune book in its slot is good for. With an Ultimate Tier Upgrade a book never wears out.");
        SHIFTER_BLOCKS_OF_A_BOOK = BUILDER.defineInRange("blocksOfABook", 14_336, 1, Integer.MAX_VALUE);

        BUILDER.comment("Internal FE buffer, before energy upgrades.");
        SHIFTER_CAPACITY = BUILDER.defineInRange("capacity", 100_000L, 0L, Long.MAX_VALUE);

        BUILDER.comment("FE/t each face may move, before energy upgrades.");
        SHIFTER_TRANSFER = BUILDER.defineInRange("transferRate", 1_000, 0, Integer.MAX_VALUE);

        BUILDER.comment("mB each of its two tanks holds, the one for fluids and the one for experience, before batch upgrades.");
        SHIFTER_TANK = BUILDER.defineInRange("tank", 16_000, 1_000, 16_000_000);

        BUILDER.pop();

        BUILDER.push("harvester");

        BUILDER.comment("Its tier in energy_tiers: the tier's FE a tick while it works, before speed and batch.");
        HARVESTER_ENERGY_TIER = BUILDER.defineInRange("energyTier", 1, 1, 5);

        BUILDER.comment("No longer read: baseTicks took its place.");
        HARVESTER_TICKS = BUILDER.defineInRange("ticksPerOperation", 10, 1, 72_000);

        BUILDER.comment(
                "Ticks one cut takes at base speed, a whole tree as much as a carrot. The best upgrades are 9",
                "times as fast, so a number that 9 goes into loses nothing to rounding.");
        HARVESTER_BASE_TICKS = BUILDER.defineInRange("baseTicks", 9, 1, 72_000);

        BUILDER.comment(
                "Blocks of a tree that come down in one tick, so a large one is spread over several. Never",
                "more than maxWorkPerTick.");
        HARVESTER_TREE_BLOCKS_PER_TICK = BUILDER.defineInRange("treeBlocksPerTick", 64, 1, 4096);

        BUILDER.comment("Logs one tree may have. Of trees grown into each other it takes this many at a time.");
        HARVESTER_MOST_LOGS = BUILDER.defineInRange("mostLogs", 1024, 1, 4096);

        BUILDER.comment("Internal FE buffer, before energy upgrades.");
        HARVESTER_CAPACITY = BUILDER.defineInRange("capacity", 100_000L, 0L, Long.MAX_VALUE);

        BUILDER.comment("FE/t each face may move, before energy upgrades.");
        HARVESTER_TRANSFER = BUILDER.defineInRange("transferRate", 1_000, 0, Integer.MAX_VALUE);

        BUILDER.pop();

        BUILDER.push("pump");

        BUILDER.comment("Its tier in energy_tiers: the tier's FE a tick while it works, before speed and batch.");
        PUMP_ENERGY_TIER = BUILDER.defineInRange("energyTier", 1, 1, 5);

        BUILDER.comment("No longer read: baseTicks took its place.");
        PUMP_TICKS = BUILDER.defineInRange("ticksPerOperation", 20, 1, 72_000);

        BUILDER.comment(
                "Ticks one batch of buckets takes at base speed. The best upgrades are 9 times as fast, so a",
                "number that 9 goes into loses nothing to rounding.");
        PUMP_BASE_TICKS = BUILDER.defineInRange("baseTicks", 18, 1, 72_000);

        BUILDER.comment("Millibuckets its tank holds, times its batch.");
        PUMP_TANK = BUILDER.defineInRange("tank", 16_000, 1_000, 16_000_000);

        BUILDER.comment(
                "Sources a pool that does not come back needs before the Pump setting draws from it and",
                "leaves it as it is: a lava lake of the Nether has more. 0 lets it draw only from sources",
                "that come back. Which fluids it goes for is the fluid tag endless_in_large_pools' to say:",
                "water and lava as shipped.");
        PUMP_ENDLESS_SOURCES = BUILDER.defineInRange("endlessPoolSources", 10_000, 0, 1_000_000);

        BUILDER.comment("Internal FE buffer, before energy upgrades.");
        PUMP_CAPACITY = BUILDER.defineInRange("capacity", 100_000L, 0L, Long.MAX_VALUE);

        BUILDER.comment("FE/t each face may move, before energy upgrades.");
        PUMP_TRANSFER = BUILDER.defineInRange("transferRate", 1_000, 0, Integer.MAX_VALUE);

        BUILDER.pop();

        BUILDER.push("arc_pylon");

        BUILDER.comment("Its tier in energy_tiers: the tier's FE a tick for every arc, before speed.");
        PYLON_ENERGY_TIER = BUILDER.defineInRange("energyTier", 2, 1, 5);

        BUILDER.comment("No longer read: baseTicks took its place.");
        PYLON_TICKS = BUILDER.defineInRange("ticksPerOperation", 20, 1, 72_000);

        BUILDER.comment(
                "Ticks one arc takes at base speed. The best upgrades are 9 times as fast, so a number that 9",
                "goes into loses nothing to rounding.");
        PYLON_BASE_TICKS = BUILDER.defineInRange("baseTicks", 18, 1, 72_000);

        BUILDER.comment("What an arc does to the first mob it strikes; 2 is one heart.");
        PYLON_DAMAGE = BUILDER.defineInRange("damage", 10, 1, 1_000_000);

        BUILDER.comment("What is left of an arc after every jump to the next mob, in thousandths.");
        PYLON_KEPT_PER_JUMP = BUILDER.defineInRange("keptPerJumpPermille", 800, 0, 1000);

        BUILDER.comment("Mobs one arc strikes at most.");
        PYLON_MOBS_PER_ARC = BUILDER.defineInRange("mobsPerArc", 8, 1, 256);

        BUILDER.comment("Millibuckets of Liquid Experience a point of experience becomes, and is drunk for.");
        PYLON_EXPERIENCE_MB = BUILDER.defineInRange("experienceMillibuckets", 20, 1, 1000);

        BUILDER.comment("Millibuckets its tank of Liquid Experience holds, times its batch.");
        PYLON_TANK = BUILDER.defineInRange("tank", 16_000, 1_000, 16_000_000);

        BUILDER.comment("Internal FE buffer, before energy upgrades.");
        PYLON_CAPACITY = BUILDER.defineInRange("capacity", 400_000L, 0L, Long.MAX_VALUE);

        BUILDER.comment("FE/t each face may move, before energy upgrades.");
        PYLON_TRANSFER = BUILDER.defineInRange("transferRate", 5_000, 0, Integer.MAX_VALUE);

        BUILDER.pop();

        BUILDER.push("stores");

        BUILDER.comment(
                "How much more each part of a Flux Vault, a Stratum Tank or a Depot nine blocks long holds than the same",
                "part on its own. A smaller one has its share of it: this number to the power of (blocks of space inside / 343),",
                "and a vault goes by its crystals / 1372. A larger one than nine has no more.");
        STORE_LARGEST_SIZE_FACTOR = BUILDER.defineInRange("largestSizeFactor", 20.0, 1.0, 1_000_000.0);

        BUILDER.comment(
                "How many times as much a store holds with a closed band of Storage Rings round its walls: steel, tungsten,",
                "darmstadtium, exotic matter. What comes to more than 9,223,372,036,854,775,807 stops there.");
        STORE_RING_FACTORS = BUILDER.<Number>defineList("ringFactors",
                StorageRing.shippedFactors(), entry -> entry instanceof Number number && number.doubleValue() >= 1);

        BUILDER.pop();

        BUILDER.push("flux_vault");

        BUILDER.comment("Longest side of a Flux Vault, walls included. An even number counts as the odd one below it.");
        VAULT_MAX_SIZE = BUILDER.defineInRange("maxSize", 9, 3, StoreBlockEntity.LONGEST);

        BUILDER.comment("What a crystal in a rack is worth in a vault, as a multiple of what it holds on its own.");
        VAULT_CRYSTAL_FACTOR = BUILDER.defineInRange("crystalFactor", 10, 1, 1_000_000);

        BUILDER.comment("No longer read: stores.largestSizeFactor took its place.");
        VAULT_CRYSTALS_PER_DOUBLING = BUILDER.defineInRange("crystalsPerDoubling", 200, 1, 1_000_000);

        BUILDER.pop();

        BUILDER.push("stratum_tank");

        BUILDER.comment("Longest side of a Stratum Tank, walls included. An even number counts as the odd one below it.");
        TANK_MAX_SIZE = BUILDER.defineInRange("maxSize", 9, 3, StoreBlockEntity.LONGEST);

        BUILDER.comment("Buckets every block of space inside holds, all fluids together, before the blocks beside it are counted.");
        TANK_BUCKETS_PER_BLOCK = BUILDER.defineInRange("bucketsPerBlock", 256, 1, 1_000_000);

        BUILDER.comment("No longer read: stores.largestSizeFactor took its place.");
        TANK_BLOCKS_PER_DOUBLING = BUILDER.defineInRange("blocksPerDoubling", 50, 1, 1_000_000);

        BUILDER.comment("Different fluids one tank takes.");
        TANK_FLUIDS = BUILDER.defineInRange("fluids", 8, 1, 8);

        BUILDER.pop();

        BUILDER.push("depot");

        BUILDER.comment("Longest side of a Depot, walls included. An even number counts as the odd one below it.");
        DEPOT_MAX_SIZE = BUILDER.defineInRange("maxSize", 9, 3, StoreBlockEntity.LONGEST);

        BUILDER.comment("No longer read: stores.largestSizeFactor took its place.");
        DEPOT_CRATES_PER_DOUBLING = BUILDER.defineInRange("cratesPerDoubling", 50, 1, 1_000_000);

        BUILDER.pop();

        BUILDER.push("crate");

        BUILDER.comment(
                "Items of one kind a Crate holds on its own; in a Depot it holds more (stores). For a metal",
                "that comes as nuggets, ingots and blocks this is the ingots, and nuggets and blocks count towards the same room.");
        CRATE_ITEMS = BUILDER.defineInRange("items", 65_536, 1, 1_000_000_000);

        BUILDER.pop();

        BUILDER.push("surge_bank");

        BUILDER.comment(
                "FE one bank holds, before energy upgrades.",
                "Banks that touch pool their charge, so a wall of them is worth this much each.");
        SURGE_BANK_CAPACITY = BUILDER.defineInRange("capacity", 4_000_000L, 0L, Long.MAX_VALUE);

        BUILDER.comment(
                "FE/t each face may move, before energy upgrades.",
                "Deliberately enormous next to a machine's own throughput: absorbing and covering",
                "a spike is the entire point of the block.");
        SURGE_BANK_TRANSFER = BUILDER.defineInRange("transferRate", 20_000, 0, Integer.MAX_VALUE);

        BUILDER.comment(
                "Permille of the stored charge a quiet bank loses each second.",
                "This is the trade for the size and the speed: a bank being used loses nothing, and",
                "one sitting on a full charge bleeds it away. At 2 a full default bank loses 8,000",
                "FE a second (400 FE/t) and halves in about six minutes. 0 turns the leak off entirely.");
        SURGE_BANK_LEAK_PERMILLE = BUILDER.defineInRange("leakPermillePerSecond", 2, 0, 1000);

        BUILDER.comment("Ticks a bank must go untouched before it starts leaking.");
        SURGE_BANK_LEAK_IDLE_TICKS = BUILDER.defineInRange("leakIdleTicks", 100, 1, 72000);

        BUILDER.pop();

        // The five Flux Crystals, a section each, four times the one before by default. Until
        // 2026-12-22 there were three, ten times a step from 5,000,000 FE, which scaled too fast:
        // a world whose file is older keeps those numbers.
        BUILDER.push("lead_flux_crystal");

        BUILDER.comment(
                "FE a single Lead Flux Crystal, the first of the five, holds when full.",
                "This is the size of one 'unit' of craftable energy, so it sets what a recipe that",
                "asks for a charged crystal is really asking a player to produce.");
        LEAD_FLUX_CRYSTAL_CAPACITY = BUILDER.defineInRange("capacity", 2_000_000L, 1L, Long.MAX_VALUE);

        BUILDER.comment(
                "FE/t a Lead Flux Crystal takes or gives through the standard item energy capability,",
                "that is, in another mod's charger or battery slot, and what a Flux Coupler drawing on",
                "one hands out before its energy upgrades. The Crystal Charger ignores this and uses",
                "its own throughput, which is what makes it the fast way.");
        LEAD_FLUX_CRYSTAL_TRANSFER = BUILDER.defineInRange("transferRate", 20_000, 0, Integer.MAX_VALUE);

        BUILDER.pop();

        BUILDER.push("nickel_flux_crystal");

        BUILDER.comment("FE a single Nickel Flux Crystal, the second of the five, holds when full.");
        NICKEL_FLUX_CRYSTAL_CAPACITY = BUILDER.defineInRange("capacity", 8_000_000L, 1L, Long.MAX_VALUE);

        BUILDER.comment("FE/t a Nickel Flux Crystal takes or gives; see lead_flux_crystal.transferRate.");
        NICKEL_FLUX_CRYSTAL_TRANSFER = BUILDER.defineInRange("transferRate", 80_000, 0, Integer.MAX_VALUE);

        BUILDER.pop();

        BUILDER.push("silver_flux_crystal");

        BUILDER.comment("FE a single Silver Flux Crystal, the third of the five, holds when full.");
        SILVER_FLUX_CRYSTAL_CAPACITY = BUILDER.defineInRange("capacity", 32_000_000L, 1L, Long.MAX_VALUE);

        BUILDER.comment("FE/t a Silver Flux Crystal takes or gives; see lead_flux_crystal.transferRate.");
        SILVER_FLUX_CRYSTAL_TRANSFER = BUILDER.defineInRange("transferRate", 320_000, 0, Integer.MAX_VALUE);

        BUILDER.pop();

        BUILDER.push("lithium_flux_crystal");

        BUILDER.comment("FE a single Lithium Flux Crystal, the fourth of the five, holds when full.");
        LITHIUM_FLUX_CRYSTAL_CAPACITY = BUILDER.defineInRange("capacity", 128_000_000L, 1L, Long.MAX_VALUE);

        BUILDER.comment("FE/t a Lithium Flux Crystal takes or gives; see lead_flux_crystal.transferRate.");
        LITHIUM_FLUX_CRYSTAL_TRANSFER = BUILDER.defineInRange("transferRate", 1_280_000, 0, Integer.MAX_VALUE);

        BUILDER.pop();

        BUILDER.push("darmstadtium_flux_crystal");

        BUILDER.comment("FE a single Darmstadtium Flux Crystal, the last of the five, holds when full.");
        DARMSTADTIUM_FLUX_CRYSTAL_CAPACITY = BUILDER.defineInRange("capacity", 512_000_000L, 1L, Long.MAX_VALUE);

        BUILDER.comment("FE/t a Darmstadtium Flux Crystal takes or gives; see lead_flux_crystal.transferRate.");
        DARMSTADTIUM_FLUX_CRYSTAL_TRANSFER = BUILDER.defineInRange("transferRate", 5_120_000, 0, Integer.MAX_VALUE);

        BUILDER.pop();

        BUILDER.push("crystal_charger");

        BUILDER.comment(
                "FE buffer, before energy upgrades.");
        CRYSTAL_CHARGER_CAPACITY = BUILDER.defineInRange("capacity", 16_000_000L, 0L, Long.MAX_VALUE);

        BUILDER.comment(
                "FE/t it moves in or out of crystals, before energy upgrades.",
                "This is the machine's whole speed: it neither converts nor loses anything, so the",
                "only thing upgrades buy here is throughput. At 100,000 a default Lead Flux Crystal",
                "fills in 20 ticks and a stack of 64 in about a minute; each kind above it takes four",
                "times as long as the one below.");
        CRYSTAL_CHARGER_TRANSFER = BUILDER.defineInRange("transferRate", 100_000, 0, Integer.MAX_VALUE);

        BUILDER.comment(
                "The most crystals it works on at once. It takes one while its rate is under a crystal a",
                "tick and as many as its rate covers past that, so only energy upgrades reach this.");
        CRYSTAL_CHARGER_AT_ONCE = BUILDER.defineInRange("crystalsAtOnce", 10, 1, 64);

        BUILDER.pop();

        BUILDER.push("flux_coupler");

        BUILDER.comment(
                "Ticks between passes. It moves a whole interval's worth each time, so this is",
                "how choppy the charging looks, not how fast it is. Raise it on a busy server.",
                "The Uplink module of the tools goes by it too.");
        FLUX_COUPLER_INTERVAL = BUILDER.defineInRange("intervalTicks", 20, 1, 1200);

        BUILDER.pop();

        BUILDER.comment(
                "The Tuning Drill, the Arc Cutter, the Arc Caster and the Arc Suit.",
                "The Flux Crystal in one decides how good it is, so every list here has one entry per",
                "crystal, the smallest first: Lead, Nickel, Silver, Lithium, Darmstadtium.")
                .push("gear");

        BUILDER.comment(
                "The game's tool material a drill or cutter digs like: \"minecraft:iron\" is the block tag",
                "minecraft:incorrect_for_iron_tool, and blocks in it do not drop.");
        GEAR_DIGS_AS = BUILDER.<String>defineList("digsAs", List.of("minecraft:iron", "minecraft:diamond",
                "minecraft:diamond", "minecraft:netherite", "minecraft:netherite"), entry -> entry instanceof String);

        BUILDER.comment(
                "How fast a drill or a cutter digs without an enchantment. The game's netherite tools have 9, and 35 with",
                "Efficiency V, which adds 26 to these too.");
        GEAR_SPEED = BUILDER.<Number>defineList("miningSpeed",
                List.of(10.0, 18.0, 26.0, 36.0, 50.0), entry -> entry instanceof Number);

        BUILDER.comment(
                "No longer used since 2026-12-29: miningSpeed took its place.");
        BUILDER.<Number>defineList("digSpeed",
                List.of(6.0, 8.0, 8.5, 9.0, 12.0), entry -> entry instanceof Number);

        BUILDER.comment(
                "Damage a hit with the drill adds to the player's own 1.");
        GEAR_DRILL_HIT = BUILDER.<Number>defineList("drillHit",
                List.of(3.0, 4.0, 4.0, 5.0, 5.0), entry -> entry instanceof Number);

        BUILDER.comment(
                "Damage a hit with the cutter adds to the player's own 1.");
        GEAR_CUTTER_HIT = BUILDER.<Number>defineList("cutterHit",
                List.of(8.0, 8.0, 8.0, 9.0, 9.0), entry -> entry instanceof Number);

        BUILDER.comment(
                "Full hits a second with the drill; the game's pickaxes have 1.2.");
        GEAR_DRILL_HITS_PER_SECOND = BUILDER.defineInRange("drillHitsPerSecond", 1.2, 0.1, 20.0);

        BUILDER.comment(
                "Full hits a second with the cutter; the game's better axes have 1.0.");
        GEAR_CUTTER_HITS_PER_SECOND = BUILDER.defineInRange("cutterHitsPerSecond", 1.0, 0.1, 20.0);

        BUILDER.comment(
                "What a block costs the drill and the cutter, in millionths of the most the crystal in it holds: at",
                "100 a full crystal digs 10,000 blocks, whichever it is. A hit with either costs the same, and so",
                "does a click with the cutter that strips, scrapes or shears.");
        GEAR_BLOCK_SHARE = BUILDER.defineInRange("blockShare", 100, 0, 1_000_000);

        BUILDER.comment(
                "No longer used since 2026-12-28: blockShare took its place.");
        BUILDER.defineInRange("energyPerBlock", 200, 0, Integer.MAX_VALUE);

        BUILDER.comment(
                "How many times as hard as the block that was hit a neighbor may be to come along in 3x3.");
        GEAR_NEIGHBOUR_HARDNESS = BUILDER.defineInRange("neighbourHardness", 3, 1, 1000);

        BUILDER.comment(
                "The most blocks of ore one swing takes out of a vein.");
        GEAR_VEIN_BLOCKS = BUILDER.defineInRange("veinBlocks", 64, 1, 512);

        BUILDER.comment(
                "Blocks of one kind a drill has to cut to be fully tuned to it.");
        GEAR_TUNING_BLOCKS = BUILDER.defineInRange("tuningBlocks", 1000, 1, 1000000);

        BUILDER.comment(
                "Permille of its speed a fully tuned drill gains on that block: 1000 is twice as fast.");
        GEAR_TUNING_GAIN = BUILDER.defineInRange("tuningGain", 1000, 0, 100000);

        BUILDER.comment(
                "Kinds of block a drill remembers; the one it cut least makes room for a new one.");
        GEAR_TUNING_KINDS = BUILDER.defineInRange("tuningKinds", 16, 1, 64);

        BUILDER.comment(
                "The most logs one cut takes down.");
        GEAR_CUTTER_MOST_LOGS = BUILDER.defineInRange("cutterMostLogs", 1024, 1, 4096);

        BUILDER.comment(
                "Logs, roots and leaves that all falling trees together lose in one tick. A tree of no more falls at once.");
        GEAR_CUTTER_BLOCKS_PER_TICK = BUILDER.defineInRange("cutterBlocksPerTick", 128, 1, 16_384);

        BUILDER.comment(
                "Damage the Arc Caster does to what it hits first.");
        GEAR_CASTER_DAMAGE = BUILDER.<Number>defineList("casterDamage",
                List.of(8.0, 12.0, 16.0, 20.0, 26.0), entry -> entry instanceof Number);

        BUILDER.comment(
                "Monsters an arc jumps on to after the first.");
        GEAR_CASTER_JUMPS = BUILDER.<Number>defineList("casterJumps",
                List.of(3, 5, 6, 8, 10), entry -> entry instanceof Number);

        BUILDER.comment(
                "How far the caster shoots, in blocks.");
        GEAR_CASTER_REACH = BUILDER.<Number>defineList("casterReach",
                List.of(24, 32, 40, 48, 64), entry -> entry instanceof Number);

        BUILDER.comment(
                "What a shot costs, hit or miss, in millionths of the most the crystal in the caster holds.");
        GEAR_SHOT_SHARE = BUILDER.defineInRange("shotShare", 1_000, 0, 1_000_000);

        BUILDER.comment(
                "No longer used since 2026-12-28: shotShare took its place.");
        BUILDER.defineInRange("casterEnergy", 2_000, 0, Integer.MAX_VALUE);

        BUILDER.comment(
                "Ticks between two shots.");
        GEAR_CASTER_TICKS = BUILDER.defineInRange("casterTicks", 20, 1, 1200);

        BUILDER.comment(
                "Permille of its damage an arc keeps at every jump.");
        GEAR_CASTER_JUMP_KEEPS = BUILDER.defineInRange("casterJumpKeeps", 800, 0, 1000);

        BUILDER.comment(
                "How far an arc jumps, in blocks.");
        GEAR_CASTER_JUMP_BLOCKS = BUILDER.defineInRange("casterJumpBlocks", 8, 1, 32);

        BUILDER.comment(
                "Armor the whole suit gives while it has charge. Without charge it is leather: 7.");
        GEAR_SUIT_ARMOUR = BUILDER.<Number>defineList("suitArmour",
                List.of(15, 20, 20, 20, 24), entry -> entry instanceof Number);

        BUILDER.comment(
                "Armor toughness the whole suit gives while it has charge.");
        GEAR_SUIT_TOUGHNESS = BUILDER.<Number>defineList("suitToughness",
                List.of(0.0, 8.0, 10.0, 12.0, 16.0), entry -> entry instanceof Number);

        BUILDER.comment(
                "How much of a knock the whole suit takes away while it has charge, 1.0 being all of it.");
        GEAR_SUIT_STANDS_FIRM = BUILDER.<Number>defineList("suitStandsFirm",
                List.of(0.0, 0.0, 0.2, 0.4, 0.6), entry -> entry instanceof Number);

        BUILDER.comment(
                "How much of any damage the whole suit takes off while it has charge, after its armor had its turn:",
                "1.0 is all of it. Fire, falls, explosions and magic are damage too; the void and /kill are not stopped.");
        GEAR_SUIT_BLOCKS = BUILDER.<Number>defineList("suitBlocks",
                List.of(0.40, 0.55, 0.65, 0.80, 0.95), entry -> entry instanceof Number);

        BUILDER.comment(
                "How much of that each piece does: helmet, chestplate, leggings, boots, out of what they are together.");
        GEAR_SUIT_PIECES = BUILDER.<Number>defineList("suitPieces",
                List.of(15, 40, 30, 15), entry -> entry instanceof Number);

        BUILDER.comment(
                "What a point of damage costs that the suit takes off, in millionths of the most its crystal holds.");
        GEAR_DAMAGE_SHARE = BUILDER.defineInRange("damageShare", 2_500, 0, 1_000_000);

        BUILDER.comment(
                "No longer used since 2026-12-28: damageShare took its place.");
        BUILDER.defineInRange("suitEnergyPerDamage", 5_000, 0, Integer.MAX_VALUE);

        BUILDER.comment(
                "What a tick of Night Vision, Water Breathing, Swiftness or Fins costs while it works, in millionths of the most the",
                "crystal holds. Swiftness set to less than all of its speed takes that much less.");
        GEAR_MODULE_SHARE = BUILDER.defineInRange("moduleShare", 10, 0, 1_000_000);

        BUILDER.comment(
                "No longer used since 2026-12-28: moduleShare took its place.");
        BUILDER.defineInRange("moduleEnergy", 20, 0, Integer.MAX_VALUE);

        BUILDER.comment(
                "What a tick in the air costs with the Flight module, in millionths of the most the crystal holds.");
        GEAR_FLIGHT_SHARE = BUILDER.defineInRange("flightShare", 40, 0, 1_000_000);

        BUILDER.comment(
                "No longer used since 2026-12-28: flightShare took its place.");
        BUILDER.defineInRange("flightEnergy", 500, 0, Integer.MAX_VALUE);

        BUILDER.comment(
                "What a block of a fall costs Feather Falling, past the ones that hurt nobody, in millionths of the most",
                "the crystal holds.");
        GEAR_FALL_SHARE = BUILDER.defineInRange("fallShare", 500, 0, 1_000_000);

        BUILDER.comment(
                "No longer used since 2026-12-28: fallShare took its place.");
        BUILDER.defineInRange("damperEnergy", 1_000, 0, Integer.MAX_VALUE);

        BUILDER.comment(
                "Speed the Swiftness Module adds to a walk or a sprint at the top of its slider for it: 1.0 is twice as fast.");
        GEAR_SERVO_SPEEDS = BUILDER.<Number>defineList("servoSpeeds",
                List.of(0.6, 0.7, 0.8, 0.9, 1.0), entry -> entry instanceof Number);

        BUILDER.comment(
                "No longer used since 2026-12-28: servoSpeeds took its place.");
        BUILDER.defineInRange("servoSpeed", 200, 0, 10000);

        BUILDER.comment(
                "Thousandths of a block the Swiftness Module adds to the step its wearer walks up; the player's own is 600.");
        GEAR_SERVO_STEP = BUILDER.defineInRange("servoStep", 500, 0, 10000);

        BUILDER.comment(
                "How well the tools and the suit take to an enchanting table; the game's iron tools have 14,",
                "its diamond ones 10.");
        GEAR_ENCHANTABILITY = BUILDER.defineInRange("enchantability", 14, 1, 1000);

        BUILDER.comment(
                "Slots for modules a tool has with each crystal, Lead to Darmstadtium, 5 at most and never more than there are",
                "modules for it, which is 4 for the Arc Cutter. What is in a slot that a smaller crystal does not open stays",
                "in it and does nothing.");
        GEAR_TOOL_SLOTS = BUILDER.<Number>defineList("toolSlots", List.of(1, 2, 3, 4, 5), entry -> entry instanceof Number);

        BUILDER.comment(
                "Permille of its speed a tool digs at with a Haste Module in it.");
        GEAR_BOOSTER_SPEED = BUILDER.defineInRange("boosterSpeed", 1500, 1000, 100_000);

        BUILDER.comment(
                "Ticks between two shots of the caster with a Haste Module in it.");
        GEAR_BOOSTER_CASTER_TICKS = BUILDER.defineInRange("boosterCasterTicks", 12, 1, 1200);

        BUILDER.comment(
                "Per cent on top of the price of a block, a hit and a shot with a Haste Module in the tool.");
        GEAR_BOOSTER_COSTS = BUILDER.defineInRange("boosterCosts", 50, 0, 1000);

        BUILDER.comment(
                "How wide the drill digs with an Area Module in it, where it digs 3x3 without. An even number counts as the odd one below it.");
        GEAR_WIDE_FIELD_BLOCKS = BUILDER.defineInRange("wideFieldBlocks", 5, 3, 9);

        BUILDER.comment(
                "Most blocks of a vein the drill takes with an Area Module in it.");
        GEAR_WIDE_FIELD_VEIN = BUILDER.defineInRange("wideFieldVein", 128, 1, 512);

        BUILDER.comment(
                "How many more monsters an arc of the caster jumps on to with an Area Module in it.");
        GEAR_WIDE_FIELD_JUMPS = BUILDER.defineInRange("wideFieldJumps", 3, 0, 32);

        BUILDER.comment(
                "How far an arc of the caster jumps with an Area Module in it, in blocks.");
        GEAR_WIDE_FIELD_JUMP_BLOCKS = BUILDER.defineInRange("wideFieldJumpBlocks", 12, 1, 32);

        BUILDER.comment(
                "Per cent on top of the price of a shot with an Area Module in the caster. The drill pays for the blocks it digs.");
        GEAR_WIDE_FIELD_COSTS = BUILDER.defineInRange("wideFieldCosts", 50, 0, 1000);

        BUILDER.comment(
                "How many more monsters an arc of the caster jumps on to with a Live Edge Module in it, on top of an Area Module's.");
        GEAR_LIVE_EDGE_TARGETS = BUILDER.defineInRange("liveEdgeTargets", 3, 0, 32);

        BUILDER.comment(
                "Permille of its damage an arc of the caster does with a Live Edge Module in it.");
        GEAR_LIVE_EDGE_DAMAGE = BUILDER.defineInRange("liveEdgeDamage", 1250, 1000, 100_000);

        BUILDER.comment(
                "Per cent on top of the price of a shot with a Live Edge Module in the caster.");
        GEAR_LIVE_EDGE_COSTS = BUILDER.defineInRange("liveEdgeCosts", 50, 0, 1000);

        BUILDER.comment(
                "No longer used since 2026-12-29: the Live Edge goes into the Arc Caster, and liveEdgeTargets says what it adds there.");
        BUILDER.defineInRange("liveEdgeJumps", 2, 0, 32);

        BUILDER.comment(
                "No longer used since 2026-12-29: the Live Edge goes into the Arc Caster, whose arc jumps as far as it does without.");
        BUILDER.defineInRange("liveEdgeBlocks", 4, 1, 32);

        BUILDER.comment(
                "No longer used since 2026-12-29: the Live Edge goes into the Arc Caster, and liveEdgeDamage says what it adds there.");
        BUILDER.defineInRange("liveEdgeKeeps", 500, 0, 1000);

        BUILDER.comment(
                "Permille of its damage an arc of the caster does with a Focus in it. It does not jump.");
        GEAR_FOCUS_DAMAGE = BUILDER.defineInRange("focusDamage", 2000, 1000, 100_000);

        BUILDER.comment(
                "Per cent on top of the price of a shot with a Focus in the caster.");
        GEAR_FOCUS_COSTS = BUILDER.defineInRange("focusCosts", 50, 0, 1000);

        BUILDER.comment(
                "Ticks the Stun module holds what the caster hits. Bosses and players are slowed for as long.");
        GEAR_STUN_TICKS = BUILDER.defineInRange("stunTicks", 40, 1, 1200);

        BUILDER.comment(
                "Per cent of its buffer an Energy Injector keeps for the pads of its network when an Uplink module",
                "charges a tool out of it. At 100 it gives a tool nothing. How fast one charges is the transferRate",
                "of the crystal in the tool, how often flux_coupler.intervalTicks.");
        GEAR_UPLINK_LEAVES = BUILDER.defineInRange("uplinkLeaves", 10, 0, 100);

        BUILDER.comment(
                "What a swing, a tree or a shot costs whose drops the Magnet brings, in millionths of the most the crystal holds.");
        GEAR_PULL_SHARE = BUILDER.defineInRange("pullShare", 50, 0, 1_000_000);

        BUILDER.comment(
                "What an item costs that the Smelting Module smelts, in millionths of the most the crystal holds.");
        GEAR_SMELT_SHARE = BUILDER.defineInRange("smeltShare", 50, 0, 1_000_000);

        BUILDER.comment(
                "What a sapling costs that the Replanting Module plants, in millionths of the most the crystal holds.");
        GEAR_SAPLING_SHARE = BUILDER.defineInRange("saplingShare", 100, 0, 1_000_000);

        BUILDER.comment(
                "No longer used since 2026-12-29: liveEdgeCosts took its place.");
        BUILDER.defineInRange("jumpShare", 200, 0, 1_000_000);

        BUILDER.comment(
                "What each one costs that the Stun module holds, in millionths of the most the crystal holds.");
        GEAR_STUN_SHARE = BUILDER.defineInRange("stunShare", 200, 0, 1_000_000);

        BUILDER.comment(
                "What a thing the Saturation Module eats costs, in millionths of the most the crystal in the chestplate holds.");
        GEAR_FEED_SHARE = BUILDER.defineInRange("feedShare", 200, 0, 1_000_000);

        BUILDER.comment(
                "What an effect costs that the Purification Module keeps off or takes off, in millionths of the most the crystal holds.",
                "One that comes again and again is paid once a second. Which effects those are says the tag actualgenerators:purified.");
        GEAR_CURE_SHARE = BUILDER.defineInRange("cureShare", 1_000, 0, 1_000_000);

        BUILDER.comment(
                "The half hearts the Undying Module leaves its wearer with after a hit that would have killed them.");
        GEAR_UNDYING_HEALTH = BUILDER.defineInRange("undyingHealth", 8, 1, 1024);

        BUILDER.comment(
                "Ticks after that until it saves the same player again, whichever chestplate it is in.");
        GEAR_UNDYING_REST_TICKS = BUILDER.defineInRange("undyingRestTicks", 1200, 0, 72_000);

        BUILDER.comment(
                "What it costs that the Undying Module saves its wearer, in millionths of the most the crystal holds: 250000 is a quarter.",
                "With less in the crystal it does nothing.");
        GEAR_UNDYING_SHARE = BUILDER.defineInRange("undyingShare", 250_000, 0, 1_000_000);

        BUILDER.comment(
                "No longer used since 2026-12-29: that module saves from death instead, and undyingHealth is what it leaves.");
        BUILDER.defineInRange("shieldPoints", 8, 1, 1024);

        BUILDER.comment(
                "No longer used since 2026-12-29: that module saves from death instead, and undyingRestTicks is how long it rests.");
        BUILDER.defineInRange("shieldTicks", 100, 0, 72_000);

        BUILDER.comment(
                "No longer used since 2026-12-29: that module saves from death instead, and undyingShare is what that costs.");
        BUILDER.defineInRange("shieldShare", 2_500, 0, 1_000_000);

        BUILDER.comment(
                "Blocks the Reach Module adds to how far its wearer builds and breaks, and to how far they hit and use mobs.");
        GEAR_LONG_REACH_BLOCKS = BUILDER.defineInRange("longReachBlocks", 3, 1, 32);

        BUILDER.comment(
                "What a block costs that is built or broken from beyond the wearer's own reach, and a hit or a use on a mob from",
                "there, in millionths of the most the crystal holds.");
        GEAR_REACH_SHARE = BUILDER.defineInRange("reachShare", 50, 0, 1_000_000);

        BUILDER.comment(
                "Permille Fins add to how fast their wearer swims: 1000 is twice as fast. What they take away, which is",
                "everything that slows a step or the digging, has no number.");
        GEAR_FINS_SPEED = BUILDER.defineInRange("finsSpeed", 1000, 0, 10_000);

        BUILDER.comment(
                "What a half heart of fire costs the Fire Resistance Module, in millionths of the most the crystal holds.");
        GEAR_HEAT_SHARE = BUILDER.defineInRange("heatShare", 500, 0, 1_000_000);

        BUILDER.comment(
                "The highest the slider of the Jump Boost Module goes, in blocks its wearer can jump on to; 1 is the game's own jump.");
        GEAR_SPRING_BLOCKS = BUILDER.defineInRange("springBlocks", 4, 1, 10);

        BUILDER.comment(
                "What each block costs that a jump is higher with the Jump Boost Module, in millionths of the most the crystal holds.");
        GEAR_LEAP_SHARE = BUILDER.defineInRange("leapShare", 100, 0, 1_000_000);

        BUILDER.comment(
                "What a step, a landing or a stroke costs that the Silencer Module swallows, in millionths of the most the crystal holds.");
        GEAR_HUSH_SHARE = BUILDER.defineInRange("hushShare", 20, 0, 1_000_000);

        BUILDER.pop();

        BUILDER.comment("Logic Pads: the wireless logistics network.").push("logic_pads");

        BUILDER.comment(
                "The most ticks a sending pad waits after a send that moved nothing, before it looks again;",
                "one whose own Delay is longer waits that.",
                "Nothing tells a pad that somebody put an item in a chest six hundred blocks away,",
                "so a pad with a source has to look. It looks again after its own Delay first, then",
                "after twice as long each time, up to this many ticks; the first thing it does move",
                "puts it back on its own Delay.",
                "Every sender waits for itself: one with nothing to move holds up no other.");
        LINK_IDLE_INTERVAL_TICKS = BUILDER.defineInRange("idleIntervalTicks", 40, 1, 1200);

        BUILDER.comment(
                "What a pad moves at its fastest, per tier of the pad: none, iron, gold, diamond,",
                "netherite, ultimate. A pad sends once every so many ticks (it starts with the delays",
                "below) and one send carries the rate times that wait, so a pad moves exactly this.",
                "The player may set a smaller send, a longer wait, and a shorter wait down to",
                "shortestDelayTicks below. A shorter wait carries a smaller send, never more.",
                "Items a second (a multiple of 20 is a whole number of items a tick):");
        LINK_TIER_ITEMS_PER_SECOND = BUILDER.<Number>defineList("itemsPerSecond",
                List.of(8, 40, 160, 640, 2_560, 10_240), entry -> entry instanceof Number);
        BUILDER.comment("Millibuckets a tick:");
        LINK_TIER_MILLIBUCKETS_PER_TICK = BUILDER.<Number>defineList("millibucketsPerTick",
                List.of(256, 1_024, 4_096, 16_384, 65_536, 262_144), entry -> entry instanceof Number);
        BUILDER.comment("FE a tick (at most 2147483647, what one call to a block can carry):");
        LINK_TIER_ENERGY_PER_TICK = BUILDER.<Number>defineList("energyPerTick",
                List.of(2_048, 32_768, 524_288, 8_388_608, 134_217_728, Integer.MAX_VALUE), entry -> entry instanceof Number);

        BUILDER.comment(
                "The wait between item sends a pad starts with, in ticks, per tier of the pad.",
                "Fewer, bigger sends cost the server less than many small ones. Never shorter than",
                "shortestDelayTicks below, whatever is set here. 1 to 1,200.");
        LINK_TIER_ITEM_DELAY_TICKS = BUILDER.<Number>defineList("itemDelayTicks",
                List.of(10, 5, 5, 5, 5, 5), entry -> entry instanceof Number);
        BUILDER.comment("The wait between fluid and energy sends a pad starts with, in ticks, per tier of the pad (1 to 1,200, as above).");
        LINK_TIER_DELAY_TICKS = BUILDER.<Number>defineList("delayTicks",
                List.of(10, 8, 5, 2, 1, 1), entry -> entry instanceof Number);
        BUILDER.comment(
                "The shortest wait between two sends a pad can be set to, in ticks, per tier of the pad,",
                "for items, fluids, chemicals and energy alike (1 to 1,200). The rate stays the same:",
                "a pad that waits longer sends more at once.");
        LINK_TIER_SHORTEST_DELAY_TICKS = BUILDER.<Number>defineList("shortestDelayTicks",
                List.of(20, 15, 10, 5, 1, 1), entry -> entry instanceof Number);

        BUILDER.comment(
                "How far a network's pads reach from its center with no Link Range Upgrade in its",
                "Energy Injectors, in blocks. Every Link Range Upgrade doubles it.");
        LINK_BASE_RANGE = BUILDER.defineInRange("baseRange", 16, 0, 30_000_000);

        BUILDER.comment(
                "Link Range Upgrades an Energy Injector takes. A full slot reaches the whole of the",
                "network's home dimension, whatever the doubling has come to; 21 doublings of 16",
                "are past the world border already. Other dimensions take the Unbound Link Card.");
        LINK_MAX_RANGE_UPGRADES = BUILDER.defineInRange("maxRangeUpgrades", 21, 1, 64);

        BUILDER.comment(
                "How many blocks the box between the two corners of a Config Card may have. It is read once",
                "when its window opens, so this is what one click may cost the server.");
        LINK_AREA_BLOCKS = BUILDER.defineInRange("areaBlocks", 32_768, 1, 1_048_576);

        BUILDER.comment("How many pads one press on Place or Take Off in that window sets up or takes off, sixteen a tick.");
        LINK_AREA_PADS = BUILDER.defineInRange("areaPads", 2_048, 1, 65_536);

        BUILDER.comment(
                "How many machines that touch each other a Config Card sets up with one press, sixteen a tick.",
                "They are looked at once when its window opens, so this is what one click may cost the server.");
        CARD_MACHINES = BUILDER.defineInRange("cardMachines", 256, 1, 4_096);

        BUILDER.comment(
                "FE an Energy Injector spends to move one item across a network.",
                "Wireless logistics is not free: every pass is paid for out of the injectors linked",
                "to that network, and one with no injector on it moves only FE, redstone and what a",
                "block itself pushes into a pad.",
                "At zero it costs nothing, though the injectors still have to hold some FE.");
        LINK_FE_PER_ITEM = BUILDER.defineInRange("energyPerItem", 10, 0, 1_000_000);

        BUILDER.comment("FE spent per bucket of fluid moved. Charged per millibucket, so a trickle still pays.");
        LINK_FE_PER_BUCKET = BUILDER.defineInRange("energyPerBucket", 10, 0, 1_000_000);

        BUILDER.comment("No longer read since 2026-12-15: moving energy across a network is free.");
        LINK_FE_PERMILLE_OF_ENERGY = BUILDER.defineInRange("energyTollPermille", 20, 0, 1000);

        BUILDER.comment("FE an Energy Injector holds.");
        LINK_INJECTOR_CAPACITY = BUILDER.defineInRange("injectorCapacity", 32_000_000L, 0L, Long.MAX_VALUE);

        BUILDER.comment(
                "FE/t an Energy Injector takes in. 2147483647 is no limit at all: whatever feeds it",
                "is the only cap.");
        LINK_INJECTOR_TRANSFER = BUILDER.defineInRange("injectorTransferRate", Integer.MAX_VALUE, 0, Integer.MAX_VALUE);

        BUILDER.pop();

        BUILDER.comment("What a network, an Energy Injector or a storage multiblock moves over time: the Statistics window.").push("statistics");

        BUILDER.comment(
                "false: something is counted only while somebody has its Statistics window (or a network's",
                "overview) open. true: everything is counted all the time, so the window shows up to ten hours",
                "at once. That costs a little on every send, and memory for every network and store there is.",
                "Nothing of it is saved: all of it is gone after a restart.");
        STATISTICS_ALWAYS = BUILDER.define("alwaysCount", false);

        BUILDER.comment(
                "How many different items one network or one Depot counts by name, and as many fluids and",
                "chemicals; pads eight times as many. What moved least is let go for another and counted",
                "among the others. One of them takes about 2 KB while it is counted.");
        STATISTICS_THINGS = BUILDER.defineInRange("thingsPerKind", 64, 8, 1024);

        BUILDER.pop();
        SPEC = BUILDER.build();
    }

    /** Three rows of six: what stands between a hatch's controller line and the player's inventory. */
    public static final int MOST_HATCH_SLOTS = 18;

    private ServerConfig() {
    }

    /**
     * The current machine tuning. Falls back to {@link MachineTuning#DEFAULT} when the config
     * has not loaded yet, which happens during datagen and early startup.
     */
    public static MachineTuning tuning() {
        MachineTuning tuning = cachedTuning;
        if (tuning == null) {
            tuning = read();
            cachedTuning = tuning;
        }
        return tuning;
    }

    public static void invalidate() {
        cachedTuning = null;
        generation++;
    }

    /** Counts the loads and reloads of this config; a value worked out from it is kept with the count it was worked out at. */
    private static volatile int generation;

    /** Which load of the config is in force: a cached answer stamped with an older one is stale. Never negative. */
    public static int generation() {
        return generation & Integer.MAX_VALUE;
    }

    private static MachineTuning read() {
        try {
            return new MachineTuning(
                    SPEED_PER_UPGRADE.get(),
                    MAX_SPEED_UPGRADES.get(),
                    OVERCLOCK_PER_UPGRADE.get(),
                    MAX_OVERCLOCK_UPGRADES.get(),
                    ENERGY_EXPONENT.get(),
                    CAPACITY_PER_ENERGY_UPGRADE.get(),
                    TRANSFER_PER_ENERGY_UPGRADE.get(),
                    MAX_ENERGY_UPGRADES.get(),
                    BATCH_PER_STACK_UPGRADE.get(),
                    MAX_STACK_UPGRADES.get(),
                    GENERATOR_SPEED_PENALTY.get(),
                    GENERATOR_WARMUP_FLOOR.get(),
                    OVERCLOCK_RAMP_TICKS.get(),
                    OVERCLOCK_DECAY_TICKS.get(),
                    STATISTICS_ALWAYS.get(),
                    STATISTICS_THINGS.get());
        } catch (IllegalStateException notLoadedYet) {
            return MachineTuning.DEFAULT;
        }
    }

    public static int autoIoIntervalTicks() {
        try {
            return AUTO_IO_INTERVAL_TICKS.get();
        } catch (IllegalStateException notLoadedYet) {
            return 10;
        }
    }

    /** What Corium takes off a living thing standing in it, a hit; lava takes 4. */
    public static int coriumDamage() {
        try {
            return CORIUM_DAMAGE.get();
        } catch (IllegalStateException notLoadedYet) {
            return 40;
        }
    }

    public static int idleRecheckTicks() {
        try {
            return IDLE_RECHECK_TICKS.get();
        } catch (IllegalStateException notLoadedYet) {
            return 20;
        }
    }

    /** Reads a machine value, falling back to its default before the config has loaded. */
    public static int valueOr(ModConfigSpec.IntValue value, int fallback) {
        try {
            return value.get();
        } catch (IllegalStateException notLoadedYet) {
            return fallback;
        }
    }

    /**
     * One tier's entry from a per-tier list, falling back before the config has loaded and clamping
     * to the last entry so a shortened list still answers for every tier.
     */
    public static int tierValue(ModConfigSpec.ConfigValue<List<? extends Number>> value, int tier, int[] fallback) {
        Number found = tierEntry(value, tier);
        return found != null ? whole(found) : fallback[Math.clamp(tier, 0, fallback.length - 1)];
    }

    public static double tierValue(ModConfigSpec.ConfigValue<List<? extends Number>> value, int tier, double[] fallback) {
        Number found = tierEntry(value, tier);
        return found != null ? found.doubleValue() : fallback[Math.clamp(tier, 0, fallback.length - 1)];
    }

    public static long tierValue(ModConfigSpec.ConfigValue<List<? extends Number>> value, int tier, long[] fallback) {
        Number found = tierEntry(value, tier);
        return found != null ? found.longValue() : fallback[Math.clamp(tier, 0, fallback.length - 1)];
    }

    /** A number of a list as an int: one too large for it is the largest there is, not a negative one. */
    private static int whole(Number number) {
        return Math.clamp(number.longValue(), Integer.MIN_VALUE, Integer.MAX_VALUE);
    }

    /** FE an energy hatch of this grade lends the controller's buffer. */
    public static long hatchEnergyCapacity(MachineTier tier) {
        return Math.max(0, tierValue(HATCH_ENERGY_CAPACITY, tier.ordinal(), HATCH_ENERGY));
    }

    /** Slots an item hatch of this grade has: no more than its window has room for. */
    public static int hatchItemSlots(MachineTier tier) {
        return Math.clamp(tierValue(HATCH_ITEM_SLOTS, tier.ordinal(), HATCH_SLOTS), 1, MOST_HATCH_SLOTS);
    }

    /** Items every slot of an item hatch of this grade holds. */
    public static int hatchItemsPerSlot(MachineTier tier) {
        return Math.clamp(tierValue(HATCH_ITEMS_PER_SLOT, tier.ordinal(), HATCH_PER_SLOT), 1, MachineItemHandler.MOST_PER_SLOT);
    }

    /** Millibuckets a fluid hatch of this grade holds. */
    public static int hatchFluidCapacity(MachineTier tier) {
        return Math.max(1, tierValue(HATCH_FLUID_CAPACITY, tier.ordinal(), HATCH_FLUID));
    }

    /** A whole list of numbers as ints, falling back before the config has loaded. */
    public static List<Integer> listOr(ModConfigSpec.ConfigValue<List<? extends Number>> value, List<Integer> fallback) {
        try {
            return value.get().stream().map(ServerConfig::whole).toList();
        } catch (IllegalStateException notLoadedYet) {
            return fallback;
        }
    }

    private static @Nullable Number tierEntry(ModConfigSpec.ConfigValue<List<? extends Number>> value, int tier) {
        try {
            List<? extends Number> list = value.get();
            return list.isEmpty() ? null : list.get(Math.clamp(tier, 0, list.size() - 1));
        } catch (IllegalStateException notLoadedYet) {
            return null;
        }
    }

    /** The same, for the amounts that are counted in longs rather than ints. */
    public static double valueOr(ModConfigSpec.DoubleValue value, double fallback) {
        try {
            return value.get();
        } catch (IllegalStateException notLoadedYet) {
            return fallback;
        }
    }

    public static long valueOr(ModConfigSpec.LongValue value, long fallback) {
        try {
            return value.get();
        } catch (IllegalStateException notLoadedYet) {
            return fallback;
        }
    }
}
