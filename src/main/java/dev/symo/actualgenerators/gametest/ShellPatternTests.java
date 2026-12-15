package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.machine.multiblock.ShellPattern;
import dev.symo.actualgenerators.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.Arrays;
import java.util.Map;

/**
 * The look of a formed wall: which middle tile a shell block wears and which heating coils glow
 * ({@link ShellPattern}). The candidate sheet Symo picked from is drawn by a copy of the same
 * lines in {@code art/mockups/generate_shell_variants.py}; both are pinned here to positions the
 * Java ran in jshell on 2026-12-09, the script by its {@code check()} against the same table.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class ShellPatternTests {
    private static final String EMPTY = "empty";

    /** The casing's and the deck's shares: what every wall wore before a block could say its own. */
    private static final int[] CASING_SHARES = {55, 17, 12, 10, 6};

    /** Position -> the tile the old {@code ConnectedCasingModel.middleFor} picked (jshell, five middles). */
    private static final Map<BlockPos, Integer> OLD_PICKS = Map.of(
            new BlockPos(0, 0, 0), 0,
            new BlockPos(1, 64, -3), 0,
            new BlockPos(-5, 70, 12), 1,
            new BlockPos(100, -20, -100), 3,
            new BlockPos(-30000000, 319, 29999999), 2,
            new BlockPos(7, 8, 9), 0,
            new BlockPos(3, 65, 0), 3,
            new BlockPos(12, -64, -7), 1);

    /** Position -> whether a coil there glows, the rule run in jshell (the script's JAVA_GLOWS). */
    private static final Map<BlockPos, Boolean> GLOWS = Map.ofEntries(
            Map.entry(new BlockPos(0, 0, 0), true),
            Map.entry(new BlockPos(1, 64, -3), true),
            Map.entry(new BlockPos(-5, 70, 12), false),
            Map.entry(new BlockPos(100, -20, -100), false),
            Map.entry(new BlockPos(-30000000, 319, 29999999), false),
            Map.entry(new BlockPos(7, 8, 9), true),
            Map.entry(new BlockPos(3, 65, 0), true),
            Map.entry(new BlockPos(12, -64, -7), true),
            Map.entry(new BlockPos(-1, 66, 0), false),
            Map.entry(new BlockPos(-2, 66, 0), false),
            Map.entry(new BlockPos(-3, 66, 0), false),
            Map.entry(new BlockPos(4, 67, -1), false),
            Map.entry(new BlockPos(5, 67, -1), false),
            Map.entry(new BlockPos(-17, 64, -9), false),
            Map.entry(new BlockPos(250, 90, -251), true),
            Map.entry(new BlockPos(6, 64, 0), false),
            Map.entry(new BlockPos(2, 71, 0), false),
            Map.entry(new BlockPos(3, 71, 0), false),
            Map.entry(new BlockPos(-8, -30, 40), false),
            Map.entry(new BlockPos(40, 72, -40), false),
            Map.entry(new BlockPos(-12, 64, -7), true),
            Map.entry(new BlockPos(-9, -50, 0), true),
            Map.entry(new BlockPos(-11, 64, -7), true),
            Map.entry(new BlockPos(-10, 64, -7), true));

    private ShellPatternTests() {
    }

    @GameTest(template = EMPTY)
    public static void aWallWearsTheTilesTheSheetShowed(GameTestHelper helper) {
        OLD_PICKS.forEach((pos, tile) -> {
            int got = ShellPattern.middleFor(pos, CASING_SHARES);
            helper.assertTrue(got == tile, "the casing at " + pos.toShortString() + " wears tile " + got
                    + " where it always wore " + tile);
        });
        GLOWS.forEach((pos, glows) -> helper.assertTrue(ShellPattern.glows(pos) == glows,
                "a coil at " + pos.toShortString() + (glows ? " is dark where the sheet's rule lights it" : " glows where the sheet's rule leaves it dark")));
        helper.succeed();
    }

    /**
     * The Distillation Tray wears its detail tiles in the lowest of its courses only (Symo,
     * 2026-12-09: "everything but only on the bottom most layer otherwise the plain one only"):
     * in nine columns of a tray, a casing and a tray, the lower tray wears its rolled tile and the
     * upper one the plain tile, where a block without the flag would wear its roll. Shares of
     * one and 99 make the roll almost never the plain tile, so the upper trays' plain tile is
     * the flag's doing; at least one column is checked where it is not the roll's.
     */
    @GameTest(template = EMPTY)
    public static void aTrayWearsItsDetailsOnItsLowestCourseOnly(GameTestHelper helper) {
        int[] shares = {1, 99};
        BlockState tray = ModBlocks.DISTILLATION_TRAY.get().defaultBlockState();
        for (int x = 0; x < 3; x++) {
            for (int z = 0; z < 3; z++) {
                helper.setBlock(new BlockPos(x, 0, z), tray);
                helper.setBlock(new BlockPos(x, 1, z), ModBlocks.MACHINE_CASING.get());
                helper.setBlock(new BlockPos(x, 2, z), tray);
            }
        }
        int telling = 0;
        for (int x = 0; x < 3; x++) {
            for (int z = 0; z < 3; z++) {
                BlockPos lower = helper.absolutePos(new BlockPos(x, 0, z));
                BlockPos upper = helper.absolutePos(new BlockPos(x, 2, z));
                helper.assertValueEqual(ShellPattern.middleFor(helper.getLevel(), lower, tray, shares, true),
                        ShellPattern.middleFor(lower, shares), "the lowest tray at " + lower.toShortString() + " wears its roll");
                helper.assertValueEqual(ShellPattern.middleFor(helper.getLevel(), upper, tray, shares, true), 0,
                        "the tray above it at " + upper.toShortString() + " wears the plain tile");
                helper.assertValueEqual(ShellPattern.middleFor(helper.getLevel(), upper, tray, shares, false),
                        ShellPattern.middleFor(upper, shares), "and without the flag would wear its roll");
                telling += ShellPattern.middleFor(upper, shares) != 0 ? 1 : 0;
            }
        }
        helper.assertTrue(telling > 0, "some upper tray's roll is not the plain tile, so the flag was seen at work");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void everyTileIsWornAboutAsOftenAsItsShare(GameTestHelper helper) {
        for (int[] shares : new int[][]{CASING_SHARES, {90, 3, 3, 1, 3}, {70, 10, 8, 7, 5}, {60, 15, 15, 10}, {70, 12, 10, 8}}) {
            int[] worn = new int[shares.length];
            int total = 0;
            for (int x = -20; x < 20; x++) {
                for (int y = 40; y < 80; y++) {
                    for (int z = -20; z < 20; z++) {
                        worn[ShellPattern.middleFor(new BlockPos(x, y, z), shares)]++;
                        total++;
                    }
                }
            }
            for (int tile = 0; tile < shares.length; tile++) {
                double percent = 100.0 * worn[tile] / total;
                helper.assertTrue(Math.abs(percent - shares[tile]) <= 1.0, "with the shares " + Arrays.toString(shares)
                        + " tile " + tile + " is worn by " + String.format("%.2f", percent) + " % of the blocks, not about " + shares[tile]);
            }
        }
        helper.assertTrue(ShellPattern.wrongShares(new int[]{90, 3, 3, 1, 3}, 4) == null, "the Tesla coil's shares are refused");
        helper.assertTrue(ShellPattern.wrongShares(new int[]{90, 3, 3, 1, 4}, 4) != null, "shares adding up to 101 are taken");
        helper.assertTrue(ShellPattern.wrongShares(new int[]{97, 3, 0, 0, 0}, 4) != null, "shares that give a tile nothing are taken");
        helper.assertTrue(ShellPattern.wrongShares(new int[]{90, 10}, 4) != null, "two shares for five tiles are taken");
        helper.succeed();
    }

    /**
     * Symo, 2026-12-09: "the hot turns need to groups together". Along every course of a long
     * wall, on x and on z, no coil glows alone between two dark ones, and about the share of
     * coils glows.
     */
    @GameTest(template = EMPTY)
    public static void glowingCoilsComeInRunsNeverOneByOne(GameTestHelper helper) {
        int glowing = 0;
        int total = 0;
        for (int y = -64; y < 320; y += 7) {
            for (boolean alongX : new boolean[]{true, false}) {
                boolean[] lit = new boolean[121];
                for (int i = 0; i < lit.length; i++) {
                    int along = i - 60;
                    lit[i] = ShellPattern.glows(alongX ? new BlockPos(along, y, 5) : new BlockPos(5, y, along));
                    glowing += lit[i] ? 1 : 0;
                    total++;
                }
                for (int i = 1; i < lit.length - 1; i++) {
                    if (lit[i] && !lit[i - 1] && !lit[i + 1]) {
                        int along = i - 60;
                        helper.fail("a coil glows alone at " + (alongX ? along + ", " + y + ", 5" : "5, " + y + ", " + along));
                    }
                }
            }
        }
        double percent = 100.0 * glowing / total;
        helper.assertTrue(Math.abs(percent - ShellPattern.GLOW_SHARE) <= 5.0,
                String.format("%.1f", percent) + " % of the coils glow, not about " + ShellPattern.GLOW_SHARE);
        helper.succeed();
    }
}
