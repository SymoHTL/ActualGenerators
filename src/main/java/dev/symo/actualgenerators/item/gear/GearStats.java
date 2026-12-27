package dev.symo.actualgenerators.item.gear;

import dev.symo.actualgenerators.config.ServerConfig;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;

import java.util.List;

/** What a crystal makes of a tool, out of the server config. A grade is the crystal's place, the Lead one nought. */
public final class GearStats {
    private static final String[] DIGS_AS = {"minecraft:iron", "minecraft:diamond", "minecraft:diamond", "minecraft:netherite", "minecraft:netherite"};
    private static final double[] SPEED = {6, 8, 8.5, 9, 12};
    private static final double[] DRILL_HIT = {3, 4, 4, 5, 5};
    private static final double[] CUTTER_HIT = {8, 8, 8, 9, 9};
    private static final double[] CASTER_DAMAGE = {8, 12, 16, 20, 26};
    private static final int[] CASTER_JUMPS = {3, 5, 6, 8, 10};
    private static final int[] CASTER_REACH = {24, 32, 40, 48, 64};
    private static final double[] ARMOUR = {15, 20, 20, 20, 24};
    private static final double[] TOUGHNESS = {0, 8, 10, 12, 16};
    private static final double[] STANDS_FIRM = {0, 0, 0.2, 0.4, 0.6};

    /** The game's base of {@code Attributes.ATTACK_SPEED}. */
    private static final double PLAYER_HITS_PER_SECOND = 4;

    private GearStats() {
    }

    /** The blocks a tool of this grade digs without getting anything, as the game's own tool materials say it. */
    static TagKey<Block> tooHard(int grade) {
        String like = DIGS_AS[Math.clamp(grade, 0, DIGS_AS.length - 1)];
        try {
            List<? extends String> set = ServerConfig.GEAR_DIGS_AS.get();
            if (!set.isEmpty()) {
                like = set.get(Math.clamp(grade, 0, set.size() - 1));
            }
        } catch (IllegalStateException notLoadedYet) {
            // The defaults stand until it is.
        }
        ResourceLocation name = ResourceLocation.tryParse(like);
        if (name == null) {
            name = ResourceLocation.parse(DIGS_AS[0]);
        }
        return TagKey.create(Registries.BLOCK, name.withPath(path -> "incorrect_for_" + path + "_tool"));
    }

    static float digSpeed(int grade) {
        return (float) ServerConfig.tierValue(ServerConfig.GEAR_SPEED, grade, SPEED);
    }

    static double drillHit(int grade) {
        return ServerConfig.tierValue(ServerConfig.GEAR_DRILL_HIT, grade, DRILL_HIT);
    }

    static double cutterHit(int grade) {
        return ServerConfig.tierValue(ServerConfig.GEAR_CUTTER_HIT, grade, CUTTER_HIT);
    }

    /** What the drill adds to the player's own four full hits a second. */
    static double drillHitSpeed() {
        return ServerConfig.valueOr(ServerConfig.GEAR_DRILL_HITS_PER_SECOND, 1.2) - PLAYER_HITS_PER_SECOND;
    }

    static double cutterHitSpeed() {
        return ServerConfig.valueOr(ServerConfig.GEAR_CUTTER_HITS_PER_SECOND, 1.0) - PLAYER_HITS_PER_SECOND;
    }

    public static int enchantability() {
        return ServerConfig.valueOr(ServerConfig.GEAR_ENCHANTABILITY, 14);
    }

    public static int energyPerBlock() {
        return ServerConfig.valueOr(ServerConfig.GEAR_ENERGY_PER_BLOCK, 200);
    }

    static int neighbourHardness() {
        return ServerConfig.valueOr(ServerConfig.GEAR_NEIGHBOUR_HARDNESS, 3);
    }

    static int veinBlocks() {
        return ServerConfig.valueOr(ServerConfig.GEAR_VEIN_BLOCKS, 64);
    }

    public static int tuningBlocks() {
        return ServerConfig.valueOr(ServerConfig.GEAR_TUNING_BLOCKS, 1000);
    }

    static int tuningGain() {
        return ServerConfig.valueOr(ServerConfig.GEAR_TUNING_GAIN, 1000);
    }

    public static int tuningKinds() {
        return ServerConfig.valueOr(ServerConfig.GEAR_TUNING_KINDS, 16);
    }

    static int cutterMostLogs() {
        return ServerConfig.valueOr(ServerConfig.GEAR_CUTTER_MOST_LOGS, 1024);
    }

    public static int cutterBlocksPerTick() {
        return ServerConfig.valueOr(ServerConfig.GEAR_CUTTER_BLOCKS_PER_TICK, 128);
    }

    public static float casterDamage(int grade) {
        return (float) ServerConfig.tierValue(ServerConfig.GEAR_CASTER_DAMAGE, grade, CASTER_DAMAGE);
    }

    public static int casterJumps(int grade) {
        return Math.max(0, ServerConfig.tierValue(ServerConfig.GEAR_CASTER_JUMPS, grade, CASTER_JUMPS));
    }

    public static int casterReach(int grade) {
        return Math.clamp(ServerConfig.tierValue(ServerConfig.GEAR_CASTER_REACH, grade, CASTER_REACH), 1, 256);
    }

    public static int casterEnergy() {
        return ServerConfig.valueOr(ServerConfig.GEAR_CASTER_ENERGY, 2_000);
    }

    static int casterTicks() {
        return ServerConfig.valueOr(ServerConfig.GEAR_CASTER_TICKS, 20);
    }

    static float casterJumpKeeps() {
        return ServerConfig.valueOr(ServerConfig.GEAR_CASTER_JUMP_KEEPS, 800) / 1000.0F;
    }

    static int casterJumpBlocks() {
        return ServerConfig.valueOr(ServerConfig.GEAR_CASTER_JUMP_BLOCKS, 8);
    }

    public static double armour(int grade) {
        return ServerConfig.tierValue(ServerConfig.GEAR_SUIT_ARMOUR, grade, ARMOUR);
    }

    public static double toughness(int grade) {
        return ServerConfig.tierValue(ServerConfig.GEAR_SUIT_TOUGHNESS, grade, TOUGHNESS);
    }

    public static double standsFirm(int grade) {
        return ServerConfig.tierValue(ServerConfig.GEAR_SUIT_STANDS_FIRM, grade, STANDS_FIRM);
    }

    public static int energyPerDamage() {
        return ServerConfig.valueOr(ServerConfig.GEAR_SUIT_ENERGY_PER_DAMAGE, 5_000);
    }

    /** FE/t a module draws while it works. The Damper has no such rate: it pays by the block it takes. */
    public static int moduleEnergy(GearModule module) {
        return switch (module) {
            case FLIGHT -> ServerConfig.valueOr(ServerConfig.GEAR_FLIGHT_ENERGY, 500);
            case DAMPER -> 0;
            default -> ServerConfig.valueOr(ServerConfig.GEAR_MODULE_ENERGY, 20);
        };
    }

    public static int damperEnergy() {
        return ServerConfig.valueOr(ServerConfig.GEAR_DAMPER_ENERGY, 1_000);
    }

    static double servoSpeed() {
        return ServerConfig.valueOr(ServerConfig.GEAR_SERVO_SPEED, 200) / 1000.0;
    }

    /** Blocks on top of the player's own 0.6: at 0.5 a whole block is a step, and what lies on it. */
    static double servoStep() {
        return ServerConfig.valueOr(ServerConfig.GEAR_SERVO_STEP, 500) / 1000.0;
    }
}
