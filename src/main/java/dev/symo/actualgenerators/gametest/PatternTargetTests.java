package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.logistics.PadAction;
import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.logistics.PatternTargets;
import dev.symo.actualgenerators.machine.RedstoneMode;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.recipe.ChemicalRecipe;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;

import static dev.symo.actualgenerators.gametest.PatternPushTests.CHANNEL;
import static dev.symo.actualgenerators.gametest.PatternPushTests.PUSHER;

/**
 * What a pattern provider beside a pad is called ({@link PatternTargets}): the machines its patterns end up in.
 *
 * <p>The answers are read here as they are sent, by their language keys. AE2's terminal and Refined Storage's Autocrafter
 * themselves are asked in {@code CompatTests} and {@code RefinedStoragePatternTests}.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class PatternTargetTests {
    private static final String ARENA = "arena";
    private static final String FIELD = "field";
    private static final String SAYS = "gui.actualgenerators.pattern_targets.";
    private static final List<BlockPos> THREE = List.of(new BlockPos(4, 2, 2), new BlockPos(6, 2, 2), new BlockPos(8, 2, 2));
    /** As long as an answer is kept, and one. */
    private static final int KEPT = 101;

    private PatternTargetTests() {
    }

    @GameTest(template = ARENA)
    public static void aPusherIsCalledAfterTheOneKindOfMachineItReaches(GameTestHelper helper) {
        THREE.forEach(at -> helper.setBlock(at, Blocks.FURNACE));
        PadFace door = PatternPushTests.mixedRig(helper, THREE, TransferKind.ITEM);
        assertSays(helper, door, "three furnaces", Items.FURNACE, SAYS + "pad[block.minecraft.furnace]",
                SAYS + "through", SAYS + "network[" + door.networkName() + "]");
        // A Push that waits for its signal still leads there: the name does not come and go with a redstone clock.
        door.link(CHANNEL, TransferKind.ITEM).setRedstoneMode(PadAction.PUSH, RedstoneMode.WITH_SIGNAL);
        assertSays(helper, door, "three furnaces behind a Push that waits for redstone", Items.FURNACE, SAYS + "pad[block.minecraft.furnace]",
                SAYS + "through", SAYS + "network[" + door.networkName() + "]");
        helper.succeed();
    }

    /** Sorted by name, whichever joined first: the list of a terminal is sent anew when an answer is another one. */
    @GameTest(template = ARENA)
    public static void severalKindsOfMachineAreListedUnderTheNetworksName(GameTestHelper helper) {
        List<Block> machines = new ArrayList<>(List.of(Blocks.SMOKER, Blocks.BLAST_FURNACE, Blocks.FURNACE));
        for (int turn = 0; turn < 2; turn++) {
            for (int index = 0; index < 3; index++) {
                helper.setBlock(THREE.get(index).south(), Blocks.AIR);
                helper.setBlock(THREE.get(index), machines.get(index));
            }
            PadFace door = PatternPushTests.mixedRig(helper, THREE, TransferKind.ITEM);
            assertSays(helper, door, "three kinds of furnace", ModItems.LOGIC_PAD.get(), door.networkName(),
                    SAYS + "through.to", "block.minecraft.blast_furnace", "block.minecraft.furnace", "block.minecraft.smoker");
            Collections.reverse(machines);
        }
        helper.succeed();
    }

    @GameTest(template = ARENA)
    public static void moreThanEightKindsAreCountedAtTheEnd(GameTestHelper helper) {
        List<Block> machines = List.of(Blocks.FURNACE, Blocks.BLAST_FURNACE, Blocks.SMOKER, Blocks.BARREL, Blocks.CHEST, Blocks.DROPPER,
                Blocks.DISPENSER, Blocks.BREWING_STAND, Blocks.CRAFTER, Blocks.SHULKER_BOX);
        List<BlockPos> places = new ArrayList<>();
        for (int index = 0; index < machines.size(); index++) {
            BlockPos at = new BlockPos(3 + 2 * (index % 3), 2 + 2 * (index / 3), 4);
            helper.setBlock(at, machines.get(index));
            places.add(at);
        }
        PadFace door = PatternPushTests.mixedRig(helper, places, TransferKind.ITEM);
        List<Component> lines = targets(door).lines();
        helper.assertValueEqual(lines.size(), 10, "lines for ten kinds of machine: " + said(lines));
        helper.assertValueEqual(said(lines.getLast()), "gui.actualgenerators.inventory.more[2]", "the last line for ten kinds of machine");
        helper.succeed();
    }

    /** A player knows a structure by its controller, not by the hatch a pad stands on. */
    @GameTest(template = FIELD)
    public static void aHatchIsCalledAfterItsStructure(GameTestHelper helper) {
        BlockPos corner = new BlockPos(6, 1, 4);
        MultiblockRigs.PlantHatches hatches = MultiblockRigs.PlantHatches.of(corner, ChemicalRecipe.Kind.REFINING, 1);
        MultiblockRigs.buildRefinery(helper, corner, 1, pos -> true);
        helper.setBlock(hatches.itemIn(), ModBlocks.ITEM_INPUT_HATCH.get());
        BlockPos controller = MultiblockRigs.controllerPos(corner, MultiblockRigs.plantSide(ChemicalRecipe.Kind.REFINING, 1));
        helper.startSequence()
                .thenExecuteAfter(2, () -> {
                    LogicPadTests.pad(helper, hatches.itemIn().west(), Direction.EAST);
                    PadFace receiver = LogicPadTests.face(helper, hatches.itemIn().west(), Direction.EAST);
                    PadFace door = PatternPushTests.mixedRig(helper, List.of(), TransferKind.ITEM);
                    LogicPadTests.manager(helper).join(receiver, door.networkId());
                    receiver.link(CHANNEL, TransferKind.ITEM).setRole(true, false);
                    Block refinery = helper.getBlockState(controller).getBlock();
                    assertSays(helper, door, "a refinery's Item Input Hatch", refinery.asItem(), SAYS + "pad[" + refinery.getDescriptionId() + "]",
                            SAYS + "through", SAYS + "network[" + door.networkName() + "]");
                })
                .thenSucceed();
    }

    /** One of the game's and one of ours; what somebody named in an anvil is a machine of its own in the list. */
    @GameTest(template = ARENA)
    public static void aMachineSomebodyNamedGoesByThatName(GameTestHelper helper) {
        for (Block block : List.of(Blocks.FURNACE, ModBlocks.RESONANCE_CRUSHER.get())) {
            for (int index = 0; index < 2; index++) {
                helper.setBlock(THREE.get(index).south(), Blocks.AIR);
                helper.setBlock(THREE.get(index), Blocks.AIR);
                helper.setBlock(THREE.get(index), block);
            }
            name(helper, THREE.get(0), "Aluminium");
            PadFace door = PatternPushTests.mixedRig(helper, THREE.subList(0, 2), TransferKind.ITEM);
            assertSays(helper, door, "two machines, one of them named Aluminium", ModItems.LOGIC_PAD.get(), door.networkName(),
                    SAYS + "through.to", "Aluminium", block.getDescriptionId());
            name(helper, THREE.get(1), "Aluminium");
            door.link(CHANNEL, TransferKind.ITEM).setAmount(3);
            assertSays(helper, door, "two machines named Aluminium", block.asItem(), SAYS + "pad[Aluminium]",
                    SAYS + "through", SAYS + "network[" + door.networkName() + "]");
        }
        helper.succeed();
    }

    /** Asked every tick, worked out once in a while: the same answer until then, and then what is there now. */
    @GameTest(template = ARENA, timeoutTicks = 300)
    public static void anAnswerIsKeptForAWhileAndThenRenewed(GameTestHelper helper) {
        THREE.forEach(at -> helper.setBlock(at, Blocks.FURNACE));
        PadFace door = PatternPushTests.mixedRig(helper, THREE, TransferKind.ITEM);
        String furnaces = said(targets(door).name());
        helper.assertTrue(targets(door) == targets(door), "asked twice in a tick, the machines behind a pad were looked up twice");
        for (BlockPos at : THREE) {
            LogicPadTests.face(helper, at.south()).link(CHANNEL, TransferKind.ITEM).setRole(false, false);
        }
        helper.startSequence()
                .thenIdle(KEPT)
                .thenExecute(() -> {
                    helper.assertTrue(!said(targets(door).name()).equals(furnaces), "no pad takes anything any more, and the pusher is still called " + furnaces);
                    assertSays(helper, door, "nobody that takes anything", ModItems.LOGIC_PAD.get(), door.networkName(), SAYS + "through", SAYS + "none");
                    LogicPadTests.manager(helper).leave(door);
                    assertSays(helper, door, "a pad on no network", ModItems.LOGIC_PAD.get(), ModItems.LOGIC_PAD.get().getDescriptionId(),
                            "gui.actualgenerators.link.unlinked");
                })
                .thenSucceed();
    }

    /** AE2 asks every pad on a provider and lists what they say one below the other: two pads of one provider are one door. */
    @GameTest(template = ARENA)
    public static void everyPadOnAPusherSaysTheSame(GameTestHelper helper) {
        helper.setBlock(THREE.get(0), Blocks.FURNACE);
        helper.setBlock(THREE.get(1), Blocks.SMOKER);
        PadFace south = PatternPushTests.mixedRig(helper, THREE.subList(0, 1), TransferKind.ITEM);
        LogicPadTests.pad(helper, PUSHER.above(), Direction.DOWN);
        LogicPadTests.pad(helper, THREE.get(1).south(), Direction.NORTH);
        PadFace top = LogicPadTests.face(helper, PUSHER.above(), Direction.DOWN);
        PadFace smoker = LogicPadTests.face(helper, THREE.get(1).south());
        LogicPadTests.manager(helper).join(smoker, LogicPadTests.manager(helper).join(top, null));
        smoker.link(CHANNEL, TransferKind.ITEM).setRole(true, false);
        top.link(CHANNEL, TransferKind.ITEM).setRole(false, false);
        top.link(CHANNEL, TransferKind.ITEM).setPush(true);
        EnumSet<Direction> both = EnumSet.of(Direction.SOUTH, Direction.UP);
        PatternTargets fromTheSouth = south.patternTargets(both, PatternTargets.Eye.PLAIN);
        PatternTargets fromTheTop = top.patternTargets(both, PatternTargets.Eye.PLAIN);
        String expected = SAYS + "through.to, block.minecraft.furnace, block.minecraft.smoker";
        helper.assertValueEqual(said(fromTheSouth.lines()), expected, "what the south pad of a pusher with two pads says");
        helper.assertTrue(fromTheSouth.name().equals(fromTheTop.name()) && fromTheSouth.lines().equals(fromTheTop.lines()),
                "two pads of one pusher say " + said(fromTheSouth.name()) + " and " + said(fromTheTop.name()) + ", " + said(fromTheTop.lines()));
        helper.succeed();
    }

    /** A block that hands on what another one offers can lead back to the very pad that asks: that was asked again and again until the stack was full. */
    @GameTest(template = ARENA)
    public static void aPadThatIsAskedWhileItAsksAnswersAsAPad(GameTestHelper helper) {
        helper.setBlock(THREE.get(0), Blocks.FURNACE);
        PadFace door = PatternPushTests.mixedRig(helper, THREE.subList(0, 1), TransferKind.ITEM);
        EnumSet<Direction> south = EnumSet.of(Direction.SOUTH);
        int[] asked = new int[1];
        PatternTargets.Eye round = new PatternTargets.Eye() {
            @Override
            public PatternTargets.Machine look(Level level, BlockPos pos, Direction side) {
                if (++asked[0] > 3) {
                    throw new GameTestAssertException("a pad that is asked while it asks goes on asking itself");
                }
                PatternTargets back = door.patternTargets(south, this);
                return new PatternTargets.Machine(back.picture(), back.name());
            }
        };
        String pad = ModItems.LOGIC_PAD.get().getDescriptionId();
        helper.assertValueEqual(said(door.patternTargets(south, round).name()), SAYS + "pad[" + pad + "]", "a pusher whose pad leads back to itself goes by");
        helper.assertValueEqual(asked[0], 1, "times it was looked at for that");
        // Two pads that lead to each other: what the second one has kept goes into the first one's answer no more than its own does.
        LogicPadTests.pad(helper, PUSHER.above(), Direction.DOWN);
        PadFace second = LogicPadTests.face(helper, PUSHER.above(), Direction.DOWN);
        LogicPadTests.manager(helper).join(second, door.networkId());
        second.link(CHANNEL, TransferKind.ITEM).setRole(false, false);
        second.link(CHANNEL, TransferKind.ITEM).setPush(true);
        EnumSet<Direction> up = EnumSet.of(Direction.UP);
        helper.assertValueEqual(said(second.patternTargets(up, PatternTargets.Eye.PLAIN).name()), SAYS + "pad[block.minecraft.furnace]",
                "the rig: the second pad has an answer of its own");
        PatternTargets.Eye ring = new PatternTargets.Eye() {
            @Override
            public PatternTargets.Machine look(Level level, BlockPos pos, Direction side) {
                PatternTargets back = second.patternTargets(up, PatternTargets.Eye.PLAIN);
                return new PatternTargets.Machine(back.picture(), back.name());
            }
        };
        helper.assertValueEqual(said(door.patternTargets(south, ring).name()), SAYS + "pad[" + pad + "]", "a pusher whose pad leads to another pad goes by");
        PatternTargets.Eye broken = new PatternTargets.Eye() {
            @Override
            public PatternTargets.Machine look(Level level, BlockPos pos, Direction side) {
                throw new GameTestAssertException("another mod throws at the question, as the test wants it");
            }
        };
        helper.assertTrue(Thrown.by(helper, () -> door.patternTargets(south, broken)), "the rig: somebody throws at the question");
        assertSays(helper, door, "a furnace, after somebody threw at the question,", Items.FURNACE, SAYS + "pad[block.minecraft.furnace]",
                SAYS + "through", SAYS + "network[" + door.networkName() + "]");
        helper.succeed();
    }

    /** The pad's block is called what it is by everybody but an Autocrafter. */
    @GameTest(template = ARENA)
    public static void aPadIsStillCalledAPad(GameTestHelper helper) {
        helper.setBlock(THREE.get(0), Blocks.FURNACE);
        PadFace door = PatternPushTests.mixedRig(helper, THREE.subList(0, 1), TransferKind.ITEM);
        helper.assertValueEqual(said(door.host().getName()), ModBlocks.LOGIC_PAD.get().getDescriptionId(), "a Logic Pad beside a barrel is called");
        helper.succeed();
    }

    private static void name(GameTestHelper helper, BlockPos pos, String name) {
        BlockEntity entity = helper.getBlockEntity(pos);
        ItemStack named = new ItemStack(helper.getBlockState(pos).getBlock());
        named.set(DataComponents.CUSTOM_NAME, Component.literal(name));
        entity.applyComponentsFromItemStack(named);
    }

    private static PatternTargets targets(PadFace door) {
        return door.patternTargets(EnumSet.of(Direction.SOUTH), PatternTargets.Eye.PLAIN);
    }

    private static void assertSays(GameTestHelper helper, PadFace door, String behind, Item picture, String name, String... lines) {
        PatternTargets targets = targets(door);
        String says = targets.picture().getItem() + " " + said(targets.name()) + ": " + said(targets.lines());
        helper.assertValueEqual(says, picture + " " + name + ": " + String.join(", ", Arrays.asList(lines)), "a pusher before " + behind + " goes by");
    }

    private static String said(List<Component> lines) {
        return String.join(", ", lines.stream().map(PatternTargetTests::said).toList());
    }

    /** A text by its language key, with what is put into it. */
    static String said(Component text) {
        if (text.getContents() instanceof TranslatableContents says) {
            return says.getKey() + (says.getArgs().length == 0 ? "" : Arrays.stream(says.getArgs())
                    .map(with -> with instanceof Component inner ? said(inner) : String.valueOf(with)).toList().toString());
        }
        return text.getString();
    }
}
