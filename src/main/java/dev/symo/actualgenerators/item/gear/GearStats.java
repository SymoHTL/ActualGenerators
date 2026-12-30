package dev.symo.actualgenerators.item.gear;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.config.ServerConfig;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.level.block.Block;

import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/** What a crystal makes of a tool, out of the server config. A grade is the crystal's place, the Lead one nought. */
public final class GearStats {
    private static final String[] DIGS_AS = {"minecraft:iron", "minecraft:diamond", "minecraft:diamond", "minecraft:netherite", "minecraft:netherite"};
    /** What {@code gear.digsAs} names and nobody knows: said once. */
    private static final Set<String> UNKNOWN = ConcurrentHashMap.newKeySet();
    private static final double[] SPEED = {10, 18, 26, 36, 50};
    private static final double[] DRILL_HIT = {3, 4, 4, 5, 5};
    private static final double[] CUTTER_HIT = {8, 8, 8, 9, 9};
    private static final double[] CASTER_DAMAGE = {8, 12, 16, 20, 26};
    private static final int[] CASTER_JUMPS = {3, 5, 6, 8, 10};
    private static final int[] CASTER_REACH = {24, 32, 40, 48, 64};
    private static final double[] ARMOUR = {15, 20, 20, 20, 24};
    private static final double[] TOUGHNESS = {0, 8, 10, 12, 16};
    private static final double[] STANDS_FIRM = {0, 0, 0.2, 0.4, 0.6};
    private static final double[] BLOCKS = {0.40, 0.55, 0.65, 0.80, 0.95};
    /** By {@link #PIECES}. */
    private static final double[] PIECE_SHARES = {15, 40, 30, 15};
    private static final List<ArmorItem.Type> PIECES = List.of(ArmorItem.Type.HELMET, ArmorItem.Type.CHESTPLATE,
            ArmorItem.Type.LEGGINGS, ArmorItem.Type.BOOTS);
    private static final double[] SERVO_SPEEDS = {0.6, 0.7, 0.8, 0.9, 1.0};
    private static final int[] TOOL_SLOTS = {1, 2, 3, 4, 5};

    /** The game's base of {@code Attributes.ATTACK_SPEED}. */
    private static final double PLAYER_HITS_PER_SECOND = 4;

    private GearStats() {
    }

    /** The blocks a tool of this grade digs without getting anything, as the game's own tool materials say it. */
    static TagKey<Block> tooHard(int grade) {
        return TagKey.create(Registries.BLOCK, incorrectFor(digsAs(grade)));
    }

    /** The game's tool material this grade digs like. */
    static ResourceLocation digsAs(int grade) {
        String own = DIGS_AS[Math.clamp(grade, 0, DIGS_AS.length - 1)];
        String like = own;
        try {
            List<? extends String> set = ServerConfig.GEAR_DIGS_AS.get();
            if (!set.isEmpty()) {
                like = set.get(Math.clamp(grade, 0, set.size() - 1));
            }
        } catch (IllegalStateException notLoadedYet) {
            // The defaults stand until it is.
        }
        ResourceLocation name = like.equals(own) ? null : ResourceLocation.tryParse(like);
        if (name != null && isKnown(TagKey.create(Registries.BLOCK, incorrectFor(name)))) {
            return name;
        }
        // A material nobody knows has no block that is too hard for it: a tool like that dug everything.
        if (!like.equals(own) && isKnown(BlockTags.INCORRECT_FOR_IRON_TOOL) && UNKNOWN.add(like)) {
            ActualGenerators.LOGGER.warn("gear.digsAs names \"{}\", which is no tool material here: that grade digs like {}", like, own);
        }
        return ResourceLocation.parse(own);
    }

    private static ResourceLocation incorrectFor(ResourceLocation material) {
        return material.withPath(path -> "incorrect_for_" + path + "_tool");
    }

    private static boolean isKnown(TagKey<Block> tag) {
        return BuiltInRegistries.BLOCK.getTag(tag).isPresent();
    }

    static float digSpeed(int grade, Set<GearModule> on) {
        return (float) (ServerConfig.tierValue(ServerConfig.GEAR_SPEED, grade, SPEED) * boost(on));
    }

    /** What a Booster makes of anything a tool digs fast. */
    static float boost(Set<GearModule> on) {
        return on.contains(GearModule.BOOSTER) ? (float) boosterSpeed() : 1;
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

    static int neighbourHardness() {
        return ServerConfig.valueOr(ServerConfig.GEAR_NEIGHBOUR_HARDNESS, 3);
    }

    static int veinBlocks(Set<GearModule> on) {
        return on.contains(GearModule.WIDE_FIELD) ? wideFieldVein() : ServerConfig.valueOr(ServerConfig.GEAR_VEIN_BLOCKS, 64);
    }

    /** How far to each side of the block it hits the drill digs where it digs a face. */
    static int faceReach(Set<GearModule> on) {
        return on.contains(GearModule.WIDE_FIELD) ? wideFieldWidth() / 2 : 1;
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

    public static float casterDamage(int grade, Set<GearModule> on) {
        return (float) (ServerConfig.tierValue(ServerConfig.GEAR_CASTER_DAMAGE, grade, CASTER_DAMAGE)
                * (on.contains(GearModule.FOCUS) ? focusDamage() : 1) * (on.contains(GearModule.LIVE_EDGE) ? liveEdgeDamage() : 1));
    }

    public static int casterJumps(int grade, Set<GearModule> on) {
        return on.contains(GearModule.FOCUS) ? 0 : Math.max(0, ServerConfig.tierValue(ServerConfig.GEAR_CASTER_JUMPS, grade, CASTER_JUMPS))
                + (on.contains(GearModule.WIDE_FIELD) ? wideFieldJumps() : 0) + (on.contains(GearModule.LIVE_EDGE) ? liveEdgeTargets() : 0);
    }

    public static int casterReach(int grade) {
        return Math.clamp(ServerConfig.tierValue(ServerConfig.GEAR_CASTER_REACH, grade, CASTER_REACH), 1, 256);
    }

    static int casterTicks(Set<GearModule> on) {
        return on.contains(GearModule.BOOSTER) ? boosterCasterTicks() : ServerConfig.valueOr(ServerConfig.GEAR_CASTER_TICKS, 20);
    }

    static float casterJumpKeeps() {
        return ServerConfig.valueOr(ServerConfig.GEAR_CASTER_JUMP_KEEPS, 800) / 1000.0F;
    }

    static int casterJumpBlocks(Set<GearModule> on) {
        return on.contains(GearModule.WIDE_FIELD) ? wideFieldJumpBlocks() : ServerConfig.valueOr(ServerConfig.GEAR_CASTER_JUMP_BLOCKS, 8);
    }

    // ---- the tools' modules

    static int toolSlots(int grade) {
        return ServerConfig.tierValue(ServerConfig.GEAR_TOOL_SLOTS, grade, TOOL_SLOTS);
    }

    static double boosterSpeed() {
        return ServerConfig.valueOr(ServerConfig.GEAR_BOOSTER_SPEED, 1500) / 1000.0;
    }

    static int boosterCasterTicks() {
        return ServerConfig.valueOr(ServerConfig.GEAR_BOOSTER_CASTER_TICKS, 12);
    }

    static int boosterCosts() {
        return ServerConfig.valueOr(ServerConfig.GEAR_BOOSTER_COSTS, 50);
    }

    /** Always odd: the block that is hit is the middle. */
    public static int wideFieldWidth() {
        return (ServerConfig.valueOr(ServerConfig.GEAR_WIDE_FIELD_BLOCKS, 5) - 1) / 2 * 2 + 1;
    }

    public static int wideFieldVein() {
        return ServerConfig.valueOr(ServerConfig.GEAR_WIDE_FIELD_VEIN, 128);
    }

    public static int wideFieldJumps() {
        return ServerConfig.valueOr(ServerConfig.GEAR_WIDE_FIELD_JUMPS, 3);
    }

    static int wideFieldJumpBlocks() {
        return ServerConfig.valueOr(ServerConfig.GEAR_WIDE_FIELD_JUMP_BLOCKS, 12);
    }

    static int wideFieldCosts() {
        return ServerConfig.valueOr(ServerConfig.GEAR_WIDE_FIELD_COSTS, 50);
    }

    public static int liveEdgeTargets() {
        return ServerConfig.valueOr(ServerConfig.GEAR_LIVE_EDGE_TARGETS, 3);
    }

    public static double liveEdgeDamage() {
        return ServerConfig.valueOr(ServerConfig.GEAR_LIVE_EDGE_DAMAGE, 1250) / 1000.0;
    }

    static int liveEdgeCosts() {
        return ServerConfig.valueOr(ServerConfig.GEAR_LIVE_EDGE_COSTS, 50);
    }

    static double focusDamage() {
        return ServerConfig.valueOr(ServerConfig.GEAR_FOCUS_DAMAGE, 2000) / 1000.0;
    }

    static int focusCosts() {
        return ServerConfig.valueOr(ServerConfig.GEAR_FOCUS_COSTS, 50);
    }

    public static int stunTicks() {
        return ServerConfig.valueOr(ServerConfig.GEAR_STUN_TICKS, 40);
    }

    /** Per cent of its buffer an Energy Injector keeps for its pads when an Uplink charges a tool out of it. */
    public static int uplinkLeaves() {
        return ServerConfig.valueOr(ServerConfig.GEAR_UPLINK_LEAVES, 10);
    }

    // ---- the suit

    public static double armour(int grade) {
        return ServerConfig.tierValue(ServerConfig.GEAR_SUIT_ARMOUR, grade, ARMOUR);
    }

    public static double toughness(int grade) {
        return ServerConfig.tierValue(ServerConfig.GEAR_SUIT_TOUGHNESS, grade, TOUGHNESS);
    }

    public static double standsFirm(int grade) {
        return ServerConfig.tierValue(ServerConfig.GEAR_SUIT_STANDS_FIRM, grade, STANDS_FIRM);
    }

    /** How much of any damage the whole suit takes off, after its armour. */
    public static double blocks(int grade) {
        return Math.clamp(ServerConfig.tierValue(ServerConfig.GEAR_SUIT_BLOCKS, grade, BLOCKS), 0, 1);
    }

    /** What one piece of the suit does of that, the four together being the whole. */
    static double shareOf(ArmorItem.Type piece) {
        double all = 0;
        for (ArmorItem.Type each : PIECES) {
            all += pieceShare(each);
        }
        return all <= 0 ? 0 : pieceShare(piece) / all;
    }

    private static double pieceShare(ArmorItem.Type piece) {
        int place = PIECES.indexOf(piece);
        return place < 0 ? 0 : Math.max(0, ServerConfig.tierValue(ServerConfig.GEAR_SUIT_PIECES, place, PIECE_SHARES));
    }

    /** What the Servo adds to a walk or a sprint with its slider for it at the top. */
    public static double servoSpeed(int grade) {
        return Math.max(0, ServerConfig.tierValue(ServerConfig.GEAR_SERVO_SPEEDS, grade, SERVO_SPEEDS));
    }

    /** Blocks on top of the player's own 0.6: at 0.5 a whole block is a step, and what lies on it. */
    static double servoStep() {
        return ServerConfig.valueOr(ServerConfig.GEAR_SERVO_STEP, 500) / 1000.0;
    }

    /** The half hearts its wearer is left with when the Undying Module saves them. */
    public static int undyingHealth() {
        return ServerConfig.valueOr(ServerConfig.GEAR_UNDYING_HEALTH, 8);
    }

    /** How long it rests after that. */
    public static int undyingRestTicks() {
        return ServerConfig.valueOr(ServerConfig.GEAR_UNDYING_REST_TICKS, 1200);
    }

    public static int longReachBlocks() {
        return ServerConfig.valueOr(ServerConfig.GEAR_LONG_REACH_BLOCKS, 3);
    }

    /** How much faster one swims with Fins: 1 is twice as fast. */
    static double finsSpeed() {
        return ServerConfig.valueOr(ServerConfig.GEAR_FINS_SPEED, 1000) / 1000.0;
    }

    /** The highest its slider goes, in blocks one can jump on to. */
    public static int springBlocks() {
        return ServerConfig.valueOr(ServerConfig.GEAR_SPRING_BLOCKS, 4);
    }
}
