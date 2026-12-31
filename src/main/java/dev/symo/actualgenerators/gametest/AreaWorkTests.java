package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.gametest.EnergyBalanceTests.Rig;
import dev.symo.actualgenerators.machine.UpgradeType;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.world.AreaMachineBlock;
import dev.symo.actualgenerators.world.AreaMachineBlockEntity;
import dev.symo.actualgenerators.world.BlockShifterBlockEntity;
import dev.symo.actualgenerators.world.HarvesterBlockEntity;
import dev.symo.actualgenerators.world.SearchingMachineBlockEntity;
import dev.symo.actualgenerators.world.WorkArea;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestSequence;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** What the machines that work an area keep to while they work: the area they have now, one seed a plant, and what they are learning. */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class AreaWorkTests {
    private static final String ARENA = "arena";
    private static final BlockPos MACHINE = new BlockPos(4, 2, 4);
    /** Longer than an operation of any of them takes, and the look before it. */
    private static final int ONCE = 60;

    private AreaWorkTests() {
    }

    private static AreaMachineBlockEntity machine(GameTestHelper helper) {
        return EnergyBalanceTests.at(helper, MACHINE, AreaMachineBlockEntity.class);
    }

    private static int holds(AreaMachineBlockEntity machine) {
        return WorldMachineRigs.count(machine.outputHandler()) + (machine.tank() == null ? 0 : machine.tank().getFluidAmount());
    }

    private static void clear(GameTestHelper helper) {
        BlockPos.betweenClosed(MACHINE.offset(-4, 0, -4), MACHINE.offset(4, 4, 4)).forEach(pos -> helper.setBlock(pos, Blocks.AIR));
    }

    /**
     * An operation is for the area it was begun in: whoever sets another one in the middle of it finds nothing taken where the machine
     * works no more. Every machine that looks for its work, by its own rig.
     */
    @GameTest(template = ARENA, timeoutTicks = 1200)
    public static void whatWasBegunInAnotherAreaIsLeft(GameTestHelper helper) {
        Map<Block, Rig> rigs = new LinkedHashMap<>();
        rigs.put(ModBlocks.BLOCK_SHIFTER.get(), WorldMachineRigs.blockShifter(helper, MACHINE));
        rigs.put(ModBlocks.HARVESTER.get(), WorldMachineRigs.harvester(helper, MACHINE, false));
        rigs.put(ModBlocks.PUMP.get(), WorldMachineRigs.pump(helper, MACHINE, false));
        List<Block> without = ModBlocks.BLOCKS.getEntries().stream().<Block>map(entry -> entry.get())
                .filter(block -> block instanceof AreaMachineBlock area
                        && area.newBlockEntity(BlockPos.ZERO, block.defaultBlockState()) instanceof SearchingMachineBlockEntity && !rigs.containsKey(block)).toList();
        helper.assertTrue(without.isEmpty(), "the rig: machines that look for their work and are not tried here, " + without);
        List<String> wrong = new ArrayList<>();
        GameTestSequence steps = helper.startSequence();
        rigs.forEach((block, rig) -> {
            WorkArea[] old = new WorkArea[1];
            String name = block.getName().getString();
            steps.thenExecute(() -> {
                clear(helper);
                rig.surround().run();
                rig.place().run();
                rig.upkeep().run();
                WorldMachineRigs.power(machine(helper));
            }).thenWaitUntil(() -> helper.assertTrue(machine(helper) instanceof SearchingMachineBlockEntity searching && searching.batch() > 0,
                    "the rig: the " + name + " begins an operation")).thenExecute(() -> {
                helper.assertValueEqual(holds(machine(helper)), 0, "the rig: what the " + name + " has before its first operation is through");
                old[0] = machine(helper).area();
                machine(helper).setArea(new WorkArea(1, 1, 1, 0, 4, 0));
            }).thenExecuteAfter(ONCE, () -> {
                int got = holds(machine(helper));
                if (got != 0) {
                    wrong.add(name + ": " + got);
                }
                WorldMachineRigs.power(machine(helper));
                machine(helper).setArea(old[0]);
            }).thenExecuteAfter(ONCE, () -> helper.assertTrue(holds(machine(helper)) > 0, "the rig: the " + name + " works its old area once it has it again"));
        });
        steps.thenExecute(() -> {
            clear(helper);
            helper.assertTrue(wrong.isEmpty(), "taken out of an area the machine does not have any more: " + wrong);
        }).thenSucceed();
    }

    /** An area nobody has set stands before the machine: a turn with the Wrench takes it along, and the machine works there. */
    @GameTest(template = ARENA)
    public static void aTurnTakesTheFirstAreaAlong(GameTestHelper helper) {
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        List<String> wrong = new ArrayList<>();
        int moved = 0;
        for (var entry : ModBlocks.BLOCKS.getEntries()) {
            if (!(entry.get() instanceof AreaMachineBlock)) {
                continue;
            }
            WorldMachineRigs.put(helper, MACHINE, entry.get());
            BoundingBox before = machine(helper).box();
            BlockState stood = helper.getBlockState(MACHINE);
            player.setItemInHand(InteractionHand.MAIN_HAND, ModItems.WRENCH.toStack());
            LogicPadTests.rightClick(helper, player, MACHINE, false);
            helper.assertTrue(helper.getBlockState(MACHINE) != stood, "the rig: a click with the Wrench turns " + entry.getId());
            BoundingBox now = machine(helper).box();
            BoundingBox wanted = machine(helper).area().around(helper.absolutePos(MACHINE));
            moved += wanted.equals(before) ? 0 : 1;
            if (!now.equals(wanted)) {
                wrong.add(entry.getId().getPath() + " works " + now + " and not " + wanted);
            }
            clear(helper);
        }
        helper.assertTrue(moved > 0, "the rig: one of them has its first area on one side");
        helper.assertTrue(wrong.isEmpty(), "after a turn: " + wrong);
        helper.succeed();
    }

    /**
     * A ripe potato drops one and one to four more, in two stacks, and the plant that stands there again costs one of them. Over many
     * plants that is 2.7 each; one out of either stack leaves 1.7.
     */
    @GameTest(template = ARENA, timeoutTicks = 600)
    public static void aPlantSownAgainCostsOneSeed(GameTestHelper helper) {
        BlockState ripe = Blocks.POTATOES.defaultBlockState().setValue(CropBlock.AGE, CropBlock.MAX_AGE);
        List<BlockPos> plants = WorldMachineRigs.around(MACHINE);
        int[] cut = new int[1];
        int[] got = new int[1];
        helper.startSequence()
                .thenExecute(() -> {
                    plants.forEach(pos -> helper.setBlock(pos.below(), Blocks.FARMLAND));
                    plants.forEach(pos -> helper.setBlock(pos, ripe));
                    WorldMachineRigs.stand(helper, MACHINE, ModBlocks.HARVESTER.get(), HarvesterBlockEntity.class);
                    ShowroomStations.upgrade(helper, MACHINE, UpgradeType.STACK, 4);
                })
                .thenExecuteFor(400, () -> {
                    WorldMachineRigs.power(machine(helper));
                    got[0] += WorldMachineRigs.count(machine(helper).outputHandler(), Items.POTATO);
                    EnergyBalanceTests.empty(machine(helper).outputHandler());
                    for (BlockPos pos : plants) {
                        if (!helper.getBlockState(pos).equals(ripe)) {
                            helper.assertBlockPresent(Blocks.POTATOES, pos);
                            cut[0]++;
                            helper.setBlock(pos, ripe);
                        }
                    }
                })
                .thenExecute(() -> {
                    helper.assertTrue(cut[0] > 200, "the rig: plants cut, " + cut[0]);
                    helper.assertTrue(got[0] > 2.2 * cut[0] && got[0] < 3.2 * cut[0], got[0] + " potatoes of " + cut[0] + " plants cut and sown again");
                })
                .thenSucceed();
    }

    /** A batch with the first block of a kind in it is a batch that learns one, whichever of its blocks that is, and the window says so. */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void aBatchLearnsWhicheverOfItsBlocksIsNew(GameTestHelper helper) {
        BlockPos spot = MACHINE.above(2);
        List<Block> row = List.of(Blocks.TUFF, Blocks.STONE);
        GameTestSequence steps = helper.startSequence();
        for (int first = 0; first < 2; first++) {
            int one = first;
            steps.thenExecute(() -> {
                helper.setBlock(spot, row.get(one));
                helper.setBlock(spot.east(), row.get(1 - one));
                BlockShifterBlockEntity shifter = WorldMachineRigs.stand(helper, MACHINE, ModBlocks.BLOCK_SHIFTER.get(), BlockShifterBlockEntity.class);
                ShowroomStations.upgrade(helper, MACHINE, UpgradeType.STACK, 4);
                shifter.applyLearned(List.of("mode=break", "kind=minecraft:stone"));
                shifter.setArea(new WorkArea(2, 1, 1, 0, 2, 0));
                WorldMachineRigs.power(shifter);
            }).thenWaitUntil(() -> helper.assertTrue(EnergyBalanceTests.at(helper, MACHINE, BlockShifterBlockEntity.class).batch() > 1,
                    "the rig: it takes both at once")).thenExecute(() -> {
                helper.assertTrue(EnergyBalanceTests.at(helper, MACHINE, BlockShifterBlockEntity.class).isLearning(),
                        "it learns tuff, the " + (one == 0 ? "first" : "second") + " of two blocks, and does not say so");
                clear(helper);
            });
        }
        steps.thenSucceed();
    }
}
