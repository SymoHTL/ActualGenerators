package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.machine.AsPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

/** A block set for a player: nothing of it happened until everything of it may stand ({@link AsPlayer}). */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class AsPlayerTests {
    private static final String ARENA = "arena";
    private static final BlockPos SPOT = new BlockPos(5, 2, 5);
    private static final BlockState BED = Blocks.RED_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.SOUTH);

    private AsPlayerTests() {
    }

    /**
     * What a block does as soon as it is set, it does only where it may stand: a sponge the claim
     * refused had drunk the water beside it, and TNT it refused was lit by the redstone there.
     */
    @GameTest(template = ARENA)
    public static void aRefusedBlockHasDoneNothing(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = LogicPadTests.testPlayer(helper, "as-player");
        BlockPos at = helper.absolutePos(SPOT);
        helper.setBlock(SPOT.east(), Blocks.WATER);
        helper.setBlock(SPOT.west(), Blocks.REDSTONE_BLOCK);
        Runnable over = WorldMachineRigs.onPlace(helper, player, SPOT, event -> event.setCanceled(true));
        try {
            helper.assertTrue(!AsPlayer.place(level, player, at, Blocks.SPONGE.defaultBlockState()), "the claim refuses the sponge");
            helper.assertTrue(helper.getBlockState(SPOT.east()).is(Blocks.WATER), "a refused sponge drinks no water");
            helper.assertTrue(!AsPlayer.place(level, player, at, Blocks.TNT.defaultBlockState()), "the claim refuses the TNT");
            helper.assertValueEqual(level.getEntitiesOfClass(PrimedTnt.class, new AABB(at).inflate(3)).size(), 0, "lit TNT after a refusal");
            helper.assertTrue(helper.getBlockState(SPOT).isAir(), "nothing stands where the claim refused it");
        } finally {
            over.run();
        }
        helper.assertTrue(AsPlayer.place(level, player, at, Blocks.SPONGE.defaultBlockState()), "without the claim the sponge stands");
        helper.assertTrue(helper.getBlockState(SPOT).is(Blocks.WET_SPONGE), "and it drinks, not " + helper.getBlockState(SPOT));
        helper.succeed();
    }

    /** A claim that throws instead of answering has allowed nothing: the block stood there, asked about by nobody else and told to nobody. */
    @GameTest(template = ARENA)
    public static void aBlockAClaimThrewOverDoesNotStand(GameTestHelper helper) {
        ServerPlayer player = LogicPadTests.testPlayer(helper, "as-player-thrown");
        boolean threw = false;
        Runnable over = WorldMachineRigs.onPlace(helper, player, SPOT, event -> {
            throw new GameTestAssertException("a claim that throws, as the test wants it");
        });
        try {
            AsPlayer.place(helper.getLevel(), player, helper.absolutePos(SPOT), Blocks.BRICKS.defaultBlockState());
        } catch (GameTestAssertException wanted) {
            threw = true;
        } finally {
            over.run();
        }
        helper.assertTrue(threw, "the rig: the claim throws");
        helper.assertTrue(helper.getBlockState(SPOT).isAir(), "after a claim threw there stands " + helper.getBlockState(SPOT));
        helper.succeed();
    }

    /** A bed is asked about with its head: a claim that begins behind its foot refuses it, and neither half stands. */
    @GameTest(template = ARENA)
    public static void aBlockOfTwoPartsIsAskedAboutWhole(GameTestHelper helper) {
        ServerPlayer player = LogicPadTests.testPlayer(helper, "as-player-bed");
        BlockPos head = helper.absolutePos(SPOT.south());
        int[] parts = new int[1];
        Runnable over = WorldMachineRigs.onPlace(helper, player, SPOT, event -> {
            parts[0] = event instanceof BlockEvent.EntityMultiPlaceEvent both ? both.getReplacedBlockSnapshots().size() : 1;
            event.setCanceled(event instanceof BlockEvent.EntityMultiPlaceEvent both
                    && both.getReplacedBlockSnapshots().stream().anyMatch(before -> before.getPos().equals(head)));
        });
        try {
            helper.assertTrue(!placeBed(helper, player), "a bed whose head is in a claim is refused, asked about as " + parts[0]);
            nothingOfTheBed(helper);
        } finally {
            over.run();
        }
        helper.assertTrue(placeBed(helper, player), "without the claim it stands");
        helper.assertTrue(helper.getBlockState(SPOT).is(Blocks.RED_BED) && helper.getBlockState(SPOT.south()).is(Blocks.RED_BED),
                "both halves of it");
        helper.succeed();
    }

    /** The same over the edge of the world: the border runs between its two halves. */
    @GameTest(template = ARENA)
    public static void aBlockOfTwoPartsIsRefusedOverTheWorldsEdge(GameTestHelper helper) {
        ServerPlayer player = LogicPadTests.testPlayer(helper, "as-player-edge");
        BlockPos foot = helper.absolutePos(SPOT);
        WorldBorder border = helper.getLevel().getWorldBorder();
        double x = border.getCenterX();
        double z = border.getCenterZ();
        double size = border.getSize();
        try {
            border.setCenter(foot.getX(), foot.getZ() + 1 - 5);
            border.setSize(10);
            helper.assertTrue(border.isWithinBounds(foot) && !border.isWithinBounds(foot.south()), "the rig: the border runs through the bed");
            helper.assertTrue(!placeBed(helper, player), "a bed whose head is past the border is refused");
            nothingOfTheBed(helper);
        } finally {
            border.setSize(size);
            border.setCenter(x, z);
        }
        helper.succeed();
    }

    /** A click that is setting a block of its own may be what asks: what that has noted by then stays noted. */
    @GameTest(template = ARENA)
    public static void aPlacingInsideAnotherOneLeavesItsNotesAlone(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = LogicPadTests.testPlayer(helper, "as-player-inner");
        level.captureBlockSnapshots = true;
        try {
            helper.setBlock(SPOT.above(3), Blocks.STONE);
            List<BlockSnapshot> noted = List.copyOf(level.capturedBlockSnapshots);
            helper.assertValueEqual(noted.size(), 1, "the rig: blocks noted by the outer placing");
            helper.assertTrue(AsPlayer.place(level, player, helper.absolutePos(SPOT), Blocks.BRICKS.defaultBlockState()), "the inner block stands");
            helper.assertTrue(level.captureBlockSnapshots, "the outer placing still notes what it sets");
            helper.assertTrue(noted.equals(level.capturedBlockSnapshots), "and has its own list, not " + level.capturedBlockSnapshots.size() + " blocks");
        } finally {
            level.captureBlockSnapshots = false;
            level.capturedBlockSnapshots.clear();
        }
        helper.succeed();
    }

    private static boolean placeBed(GameTestHelper helper, ServerPlayer player) {
        ServerLevel level = helper.getLevel();
        BlockPos foot = helper.absolutePos(SPOT);
        return AsPlayer.place(level, player, foot, BED,
                () -> Blocks.RED_BED.setPlacedBy(level, foot, BED, player, new ItemStack(Items.RED_BED)));
    }

    private static void nothingOfTheBed(GameTestHelper helper) {
        helper.assertTrue(helper.getBlockState(SPOT).isAir(), "no foot of it stands");
        helper.assertTrue(helper.getBlockState(SPOT.south()).isAir(), "no head of it stands");
    }
}
