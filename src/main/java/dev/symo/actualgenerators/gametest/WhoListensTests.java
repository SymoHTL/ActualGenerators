package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.logistics.PadChannel;
import dev.symo.actualgenerators.logistics.SignalSource;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.processing.ResonanceCrusherBlockEntity;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.storage.CrateBlock;
import dev.symo.actualgenerators.storage.CrateBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ComparatorBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.entity.ComparatorBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static dev.symo.actualgenerators.gametest.LogicPadTests.machine;

/**
 * Who is told that the FE in a machine changed, or how far its work is ({@code machine/WhoListens}): whoever listens, and nobody else.
 *
 * <p>No comparator reads the FE of a machine, so what one is told cannot be seen in what it puts out. The rig makes it seen: a
 * lever that is on is laid against the block the comparator reads, without a word to anybody. The comparator puts out nothing
 * until the next time it is told of anything, and then fifteen.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class WhoListensTests {
    private static final String PLATFORM = "platform";
    private static final BlockPos READ = new BlockPos(2, 2, 2);
    private static final BlockPos COMPARATOR = READ.east();
    private static final BlockPos LEVER = READ.north();
    private static final int QUIETLY = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
    /** What {@code WhoListens} says: it looks again who is there after so many ticks. */
    private static final int LOOKS_EVERY = 100;

    private WhoListensTests() {
    }

    @GameTest(template = PLATFORM)
    public static void aComparatorIsToldWhenTheEnergyOfAMachineChanges(GameTestHelper helper) {
        helper.setBlock(READ, ModBlocks.CRYSTAL_CHARGER.get());
        comparator(helper, Block.UPDATE_ALL);
        told(helper, READ);
    }

    /** The game also tells a comparator on the far side of a solid block. */
    @GameTest(template = PLATFORM)
    public static void aComparatorBehindABlockIsToldToo(GameTestHelper helper) {
        helper.setBlock(READ, Blocks.STONE);
        comparator(helper, Block.UPDATE_ALL);
        helper.setBlock(READ.west(), ModBlocks.CRYSTAL_CHARGER.get());
        told(helper, READ.west());
    }

    private static void told(GameTestHelper helper, BlockPos machine) {
        helper.startSequence()
                .thenIdle(5)
                .thenExecute(() -> {
                    change(helper, machine);
                    lever(helper);
                })
                .thenIdle(10)
                .thenExecute(() -> {
                    assertPutsOut(helper, 0, "the rig: nobody told the comparator of the lever, and it");
                    change(helper, machine);
                })
                .thenIdle(5)
                .thenExecute(() -> assertPutsOut(helper, 15, "a comparator beside a machine whose FE changed was not told: it"))
                .thenSucceed();
    }

    /** Where nobody listens nobody is told, and that is found out again every few seconds: a block may be laid without a word. */
    @GameTest(template = PLATFORM, timeoutTicks = 300)
    public static void aComparatorLaidWithoutAWordIsFound(GameTestHelper helper) {
        helper.setBlock(READ, ModBlocks.CRYSTAL_CHARGER.get());
        helper.startSequence()
                .thenIdle(5)
                .thenExecute(() -> {
                    change(helper, READ);
                    comparator(helper, QUIETLY);
                    lever(helper);
                    change(helper, READ);
                })
                .thenIdle(5)
                .thenExecute(() -> assertPutsOut(helper, 0, "with nobody beside a machine its six neighbours were looked up for a change of its FE:"
                        + " the comparator laid there without a word"))
                .thenExecuteFor(LOOKS_EVERY, () -> change(helper, READ))
                .thenIdle(5)
                .thenExecute(() -> assertPutsOut(helper, 15, "a comparator laid beside a machine without a word was not told in " + LOOKS_EVERY + " ticks: it"))
                .thenSucceed();
    }

    /** A pad is there for what it moves. Only one that reads what the machine holds is told of a change in there. */
    @GameTest(template = PLATFORM)
    public static void aPadOnAMachineIsNotToldOfItsEnergy(GameTestHelper helper) {
        besideAPad(helper, false, "with a pad beside a machine that reads nothing of it its six neighbours were looked up for a change of its FE:"
                + " the comparator laid there without a word");
    }

    @GameTest(template = PLATFORM)
    public static void aPadThatReadsAMachineIsTold(GameTestHelper helper) {
        besideAPad(helper, true, "a pad reads what a machine holds and its neighbours were not told of a change in it: the comparator beside it");
    }

    private static void besideAPad(GameTestHelper helper, boolean reading, String said) {
        helper.setBlock(READ, ModBlocks.CRYSTAL_CHARGER.get());
        LogicPadTests.pad(helper, READ.above(), Direction.DOWN);
        PadChannel redstone = LogicPadTests.face(helper, READ.above(), Direction.DOWN).link(0, TransferKind.REDSTONE);
        redstone.setRole(false, reading);
        redstone.setSignalSource(SignalSource.STOCK);
        helper.startSequence()
                .thenIdle(5)
                .thenExecute(() -> {
                    change(helper, READ);
                    comparator(helper, QUIETLY);
                    lever(helper);
                    change(helper, READ);
                })
                .thenIdle(5)
                .thenExecute(() -> assertPutsOut(helper, reading ? 15 : 0, said))
                .thenSucceed();
    }

    /** What lies in the slots of a machine is told as the game does it. How far its work is, every tick of it, only to who listens. */
    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void aMachineAtWorkTellsOfItsSlotsAndNotOfItsProgress(GameTestHelper helper) {
        helper.setBlock(READ, ModBlocks.RESONANCE_CRUSHER.get());
        ResonanceCrusherBlockEntity crusher = EnergyBalanceTests.at(helper, READ, ResonanceCrusherBlockEntity.class);
        crusher.energyStorage().setEnergy(crusher.energyStorage().capacity());
        crusher.inputHandler().setStackInSlot(0, new ItemStack(Items.IRON_ORE));
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(crusher.isWorking(), "the rig: the crusher does not work"))
                .thenExecute(() -> {
                    comparator(helper, QUIETLY);
                    lever(helper);
                })
                .thenIdle(10)
                .thenExecute(() -> {
                    helper.assertTrue(crusher.isWorking() && crusher.outputHandler().getStackInSlot(0).isEmpty(), "the rig: the crusher was done too soon");
                    assertPutsOut(helper, 0, "a machine at work with nobody beside it who listens had its six neighbours looked up:"
                            + " the comparator laid there without a word");
                    crusher.inputHandler().setStackInSlot(0, new ItemStack(Items.IRON_ORE, 2));
                })
                .thenIdle(5)
                .thenExecute(() -> assertPutsOut(helper, 15, "something went into a machine, and a comparator beside it was not told: it"))
                .thenSucceed();
    }

    /**
     * A Crate in a standing Depot tells nobody, as only Crates and walls stand beside it: not even the comparator behind the wall,
     * which is laid with an output it has no reason for and finds that out when it is told of anything. What is in the Crate is saved.
     */
    @GameTest(template = "arena")
    public static void aCrateOfADepotTellsNobodyAndIsSaved(GameTestHelper helper) {
        BlockPos behindTheWall = new BlockPos(0, 2, 2);
        int noReason = 7;
        // Not the glass Build would lay there: the game looks behind a solid block only.
        helper.setBlock(behindTheWall.east(), ModBlocks.POLYMER_DECKING.get());
        ItemStack kind = new ItemStack(Items.COBBLESTONE);
        StoreRigs.Store rig = StoreRigs.depot(helper, new BlockPos(1, 1, 1), 3);
        CrateBlockEntity crate = StoreRigs.crate(helper, rig.inside(0, 0, 0), kind, 1);
        rig.lay();
        helper.startSequence()
                .thenWaitUntil(rig::depot)
                .thenIdle(5)
                .thenExecute(() -> {
                    helper.assertTrue(crate.getBlockState().getValue(CrateBlock.FORMED), "the rig: the Crate belongs to the Depot");
                    helper.setBlock(behindTheWall.below(), Blocks.STONE);
                    lay(helper, behindTheWall, Blocks.COMPARATOR.defaultBlockState().setValue(ComparatorBlock.FACING, Direction.EAST), QUIETLY);
                    EnergyBalanceTests.at(helper, behindTheWall, ComparatorBlockEntity.class).setOutputSignal(noReason);
                    LevelChunk chunk = helper.getLevel().getChunkAt(crate.getBlockPos());
                    chunk.setUnsaved(false);
                    int went = crate.insert(kind, 1, false);
                    boolean after = chunk.isUnsaved();
                    chunk.setUnsaved(true);
                    helper.assertValueEqual(went, 1, "the rig: what went into the Crate");
                    helper.assertTrue(after, "something went into a Crate of a Depot, and its chunk is not going to be saved");
                })
                .thenIdle(5)
                .thenExecute(() -> {
                    assertPutsOut(helper, behindTheWall, noReason, "something went into a Crate of a Depot, and its neighbours were looked up:"
                            + " the comparator behind the wall");
                    helper.getLevel().updateNeighbourForOutputSignal(crate.getBlockPos(), crate.getBlockState().getBlock());
                })
                .thenIdle(5)
                .thenExecute(() -> assertPutsOut(helper, behindTheWall, 0, "the rig: the comparator behind the wall was told, and it"))
                .thenSucceed();
    }

    /** Told or not, what changed is saved. */
    @GameTest(template = PLATFORM)
    public static void aChangeNobodyIsToldOfIsSaved(GameTestHelper helper) {
        helper.setBlock(READ, ModBlocks.CRYSTAL_CHARGER.get());
        helper.startSequence()
                .thenIdle(5)
                .thenExecute(() -> {
                    LevelChunk chunk = helper.getLevel().getChunkAt(helper.absolutePos(READ));
                    change(helper, READ);
                    boolean before = chunk.isUnsaved();
                    chunk.setUnsaved(false);
                    change(helper, READ);
                    boolean after = chunk.isUnsaved();
                    chunk.setUnsaved(true);
                    helper.assertTrue(before && after, "the FE of a machine changed, and its chunk is not going to be saved");
                })
                .thenSucceed();
    }

    /** The FE in the machine is other FE now. */
    private static void change(GameTestHelper helper, BlockPos pos) {
        long before = machine(helper, pos).energyStorage().stored();
        machine(helper, pos).energyStorage().setEnergy(before == 0 ? 100 : 0);
        if (machine(helper, pos).energyStorage().stored() == before) {
            throw new GameTestAssertException("the rig: the FE of the machine at " + pos + " stayed " + before);
        }
    }

    private static void comparator(GameTestHelper helper, int flags) {
        helper.setBlock(COMPARATOR.below(), Blocks.STONE);
        lay(helper, COMPARATOR, Blocks.COMPARATOR.defaultBlockState().setValue(ComparatorBlock.FACING, Direction.WEST), flags);
    }

    /** On, and leaning on the block the comparator reads. */
    private static void lever(GameTestHelper helper) {
        lay(helper, LEVER, Blocks.LEVER.defaultBlockState().setValue(LeverBlock.FACE, AttachFace.WALL).setValue(LeverBlock.FACING, Direction.NORTH)
                .setValue(LeverBlock.POWERED, true), QUIETLY);
    }

    private static void lay(GameTestHelper helper, BlockPos pos, BlockState state, int flags) {
        helper.getLevel().setBlock(helper.absolutePos(pos), state, flags);
    }

    private static void assertPutsOut(GameTestHelper helper, int level, String who) {
        assertPutsOut(helper, COMPARATOR, level, who);
    }

    private static void assertPutsOut(GameTestHelper helper, BlockPos pos, int level, String who) {
        int out = helper.getBlockEntity(pos) instanceof ComparatorBlockEntity comparator ? comparator.getOutputSignal() : -1;
        helper.assertTrue(out == level, who + " puts out " + out + ", not " + level);
    }
}
