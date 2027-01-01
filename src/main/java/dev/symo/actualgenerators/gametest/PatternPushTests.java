package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.compat.StructurePorts;
import dev.symo.actualgenerators.logistics.Distribution;
import dev.symo.actualgenerators.logistics.FilterContents;
import dev.symo.actualgenerators.logistics.LinkNetworkManager;
import dev.symo.actualgenerators.logistics.PadAction;
import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.logistics.PatternParts;
import dev.symo.actualgenerators.logistics.WholePush;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.machine.multiblock.HatchBlockEntity;
import dev.symo.actualgenerators.processing.ChemicalPlantBlockEntity;
import dev.symo.actualgenerators.recipe.ChemicalRecipe;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModFluids;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * A pattern pushed into a pad whole ({@code logistics/WholePush}): every part to ONE machine the
 * receivers reach, or nothing at all. AE2 is not on this server, so the push is made as AE2's hook
 * makes it ({@code compat/ae2/PadCraftingMachine} calls {@link PadFace#pushWhole}); the gesture
 * itself, an AE2 crafting job through four Metallurgic Infusers, is {@code CompatTests.anAe2JobOfFour
 * AlloysGoesOnePatternEachToFourInfusersWithTwoPadsEach} in the compat run.
 *
 * <p>The rig: a barrel stands for the pattern provider, with a door pad on its south face and
 * another on its top, and three furnaces each have a pad on the top (the input slot) and one on
 * the south face (the fuel slot). A pattern is raw iron and coal: the iron can go only through
 * a top pad, the coal through either.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class PatternPushTests {
    private static final String ARENA = "arena";
    private static final String FIELD = "field";

    static final BlockPos PUSHER = new BlockPos(1, 2, 1);
    private static final BlockPos SOUTH_DOOR = PUSHER.south();
    private static final BlockPos TOP_DOOR = PUSHER.above();
    private static final List<BlockPos> FURNACES = List.of(new BlockPos(4, 2, 2), new BlockPos(6, 2, 2), new BlockPos(8, 2, 2));
    private static final BlockPos FIRST_INJECTOR = new BlockPos(3, 4, 1);
    private static final BlockPos SECOND_INJECTOR = new BlockPos(5, 4, 1);
    static final int CHANNEL = 0;
    private static final int INPUT = 0;
    private static final int FUEL = 1;
    /** The provider's sides with a door on them. */
    private static final Set<Direction> BOTH_DOORS = EnumSet.of(Direction.SOUTH, Direction.UP);
    /** AE2's blocking switch for this pattern: a furnace holding raw iron or coal is busy. */
    private static final WholePush.Busy BLOCKING = new WholePush.Busy() {
        @Override
        public boolean holds(ItemStack stack) {
            return stack.is(Items.RAW_IRON) || stack.is(Items.COAL);
        }

        @Override
        public boolean holds(FluidStack fluid) {
            return false;
        }
    };

    private PatternPushTests() {
    }

    /**
     * A setup of twenty machines in small, with three furnaces: the south door on a network of
     * the top pads, the top door on a network of the fuel pads. With blocking on, three
     * patterns go to three furnaces, each with its iron AND its coal, and a fourth is refused
     * while all three are busy, with nothing moved.
     */
    @GameTest(template = ARENA, timeoutTicks = 100)
    public static void blockingSendsEachPatternWholeToAMachineOfItsOwnThroughTwoNetworks(GameTestHelper helper) {
        PadFace door = twoNetworks(helper);
        for (int pattern = 0; pattern < FURNACES.size(); pattern++) {
            helper.assertTrue(push(door, BLOCKING), "pattern " + (pattern + 1) + " goes whole to a furnace not yet busy: " + furnaces(helper));
        }
        for (BlockPos furnace : FURNACES) {
            assertHolds(helper, furnace, 1, 1);
        }
        helper.assertTrue(!push(door, BLOCKING), "a fourth pattern waits while every furnace is busy: " + furnaces(helper));
        for (BlockPos furnace : FURNACES) {
            assertHolds(helper, furnace, 1, 1);
        }
        helper.assertValueEqual(stockOf(helper, Items.RAW_IRON) + stockOf(helper, Items.COAL), 0,
                "nothing went back into the provider");
        helper.succeed();
    }

    /** The same rig with blocking off: every pattern goes whole to the nearest furnace, as AE2 does with a chest. */
    @GameTest(template = ARENA, timeoutTicks = 100)
    public static void withoutBlockingEveryPatternGoesWholeToTheNearestMachine(GameTestHelper helper) {
        PadFace door = twoNetworks(helper);
        for (int pattern = 0; pattern < 3; pattern++) {
            helper.assertTrue(push(door, null), "pattern " + (pattern + 1) + " goes: " + furnaces(helper));
        }
        assertHolds(helper, FURNACES.get(0), 3, 3);
        assertHolds(helper, FURNACES.get(1), 0, 0);
        assertHolds(helper, FURNACES.get(2), 0, 0);
        helper.succeed();
    }

    /**
     * One door whose network reaches both pads of every furnace. The coal could go through either
     * pad, the iron only through the top one, and the top pad's block has ONE slot for both: the
     * coal goes through the fuel pad. With every fuel slot full of charcoal there is no room for
     * the pattern anywhere, though a simulated insert into the empty input slot says yes to the
     * iron and yes to the coal: it is refused and nothing moves.
     */
    @GameTest(template = ARENA, timeoutTicks = 100)
    public static void twoPartsThatWouldShareOneSlotAreNotBothPlannedIntoIt(GameTestHelper helper) {
        PadFace door = oneNetwork(helper);
        helper.assertTrue(push(door, BLOCKING), "a pattern goes whole through one door: " + furnaces(helper));
        assertHolds(helper, FURNACES.get(0), 1, 1);
        for (BlockPos furnace : FURNACES) {
            container(helper, furnace).setItem(FUEL, new ItemStack(Items.CHARCOAL, 64));
        }
        helper.assertTrue(!push(door, null), "with every fuel slot full, no furnace takes the pattern whole: " + furnaces(helper));
        assertHolds(helper, FURNACES.get(0), 1, 0);
        assertHolds(helper, FURNACES.get(1), 0, 0);
        assertHolds(helper, FURNACES.get(2), 0, 0);
        helper.assertValueEqual(stockOf(helper, Items.RAW_IRON) + stockOf(helper, Items.COAL), 0,
                "nothing went back into the provider");
        helper.succeed();
    }

    /** Coal that is named first takes the input slot, the only one there is for the iron: it moves over to the fuel slot, and the pattern goes. */
    @GameTest(template = ARENA, timeoutTicks = 100)
    public static void aPartThatLiesInTheOnlyPlaceOfAnotherMovesOver(GameTestHelper helper) {
        PadFace door = oneNetwork(helper);
        FURNACES.forEach(furnace -> LogicPadTests.face(helper, furnace.above(), Direction.DOWN).link(CHANNEL, TransferKind.ITEM).setPriority(1));
        boolean went = door.pushWhole(new PatternParts(List.of(new ItemStack(Items.COAL), new ItemStack(Items.RAW_IRON)), List.of(), List.of()), BOTH_DOORS, null);
        helper.assertTrue(went, "coal and iron go into one furnace, whichever is named first: " + furnaces(helper));
        assertHolds(helper, FURNACES.get(0), 1, 1);
        helper.succeed();
    }

    /**
     * A part goes into one machine or nowhere: two raw iron, and every furnace with room for one
     * more. Before, a push handed one to each.
     */
    @GameTest(template = ARENA, timeoutTicks = 100)
    public static void aPartIsNeverSplitOverMachines(GameTestHelper helper) {
        PadFace door = oneNetwork(helper);
        for (BlockPos furnace : FURNACES) {
            container(helper, furnace).setItem(INPUT, new ItemStack(Items.RAW_IRON, 63));
        }
        helper.assertTrue(!door.pushWhole(new PatternParts(List.of(new ItemStack(Items.RAW_IRON, 2)), List.of(), List.of()), BOTH_DOORS, null),
                "two irons that fit one to a furnace are refused: " + furnaces(helper));
        for (BlockPos furnace : FURNACES) {
            helper.assertValueEqual(container(helper, furnace).getItem(INPUT).getCount(), 63, "nothing went into " + furnace);
        }
        helper.succeed();
    }

    /** Round robin on the door's channel: without blocking, three patterns go to three furnaces in turn. */
    @GameTest(template = ARENA, timeoutTicks = 100)
    public static void aRoundRobinDoorGoesOnFromTheMachineAfterTheLastOneServed(GameTestHelper helper) {
        PadFace door = oneNetwork(helper);
        door.link(CHANNEL, TransferKind.ITEM).setDistribution(PadAction.PUSH, Distribution.ROUND_ROBIN);
        for (int pattern = 0; pattern < FURNACES.size(); pattern++) {
            helper.assertTrue(push(door, null), "pattern " + (pattern + 1) + " goes: " + furnaces(helper));
        }
        for (BlockPos furnace : FURNACES) {
            assertHolds(helper, furnace, 1, 1);
        }
        helper.assertTrue(push(door, null), "and the fourth comes round to a furnace that has one already: " + furnaces(helper));
        int doubled = 0;
        for (BlockPos furnace : FURNACES) {
            doubled += container(helper, furnace).getItem(INPUT).getCount() == 2 ? 1 : 0;
        }
        helper.assertValueEqual(doubled, 1, "one furnace has two patterns: " + furnaces(helper));
        helper.succeed();
    }

    /** A pusher goes round its own sides as it likes: whichever pad a pattern comes in through, the next machine is the one after the last. */
    @GameTest(template = ARENA, timeoutTicks = 100)
    public static void thePadsOfAPusherTakeTheirTurnsTogether(GameTestHelper helper) {
        PadFace south = oneNetwork(helper);
        PadFace top = LogicPadTests.face(helper, TOP_DOOR, Direction.DOWN);
        LogicPadTests.manager(helper).join(top, south.networkId());
        for (PadFace door : List.of(south, top)) {
            door.link(CHANNEL, TransferKind.ITEM).setRole(false, false);
            door.link(CHANNEL, TransferKind.ITEM).setPush(true);
            door.link(CHANNEL, TransferKind.ITEM).setDistribution(PadAction.PUSH, Distribution.ROUND_ROBIN);
        }
        for (PadFace door : List.of(south, top, south)) {
            helper.assertTrue(push(door, null), "a pattern goes in through the " + (door == top ? "top" : "south") + " pad: " + furnaces(helper));
        }
        for (BlockPos furnace : FURNACES) {
            assertHolds(helper, furnace, 1, 1);
        }
        helper.succeed();
    }

    /**
     * Priority comes before the spread: with the far furnace's pads one priority up, a round robin
     * door sends every pattern there and never takes a turn below it.
     */
    @GameTest(template = ARENA, timeoutTicks = 100)
    public static void aRoundRobinDoorServesTheMachineOfTheHighestPriority(GameTestHelper helper) {
        PadFace door = oneNetwork(helper);
        BlockPos far = favourTheFarFurnace(helper);
        door.link(CHANNEL, TransferKind.ITEM).setDistribution(PadAction.PUSH, Distribution.ROUND_ROBIN);
        for (int pattern = 0; pattern < 3; pattern++) {
            helper.assertTrue(push(door, null), "pattern " + (pattern + 1) + " goes: " + furnaces(helper));
        }
        helper.assertValueEqual(countOf(container(helper, far).getItem(INPUT), Items.RAW_IRON), 3,
                "round robin: all three patterns are in the furnace of the higher priority: " + furnaces(helper));
        helper.assertValueEqual(countOf(container(helper, far).getItem(FUEL), Items.COAL), 3,
                "round robin: with their coal: " + furnaces(helper));
        helper.succeed();
    }

    /**
     * An autocrafter tries many patterns in one tick, and what the first found out about the machines is kept for the rest of them. Each goes
     * where it would have gone by itself: with every spread, blocking or not, one furnace nearly full and one a priority above the others.
     */
    @GameTest(template = ARENA, timeoutTicks = 100)
    public static void theManyPushesOfATickGoWhereEachWouldByItself(GameTestHelper helper) {
        PadFace door = oneNetwork(helper);
        List<String> wrong = new ArrayList<>();
        for (boolean favoured : new boolean[]{false, true}) {
            if (favoured) {
                favourTheFarFurnace(helper);
            }
            for (Distribution spread : List.of(Distribution.NEAREST_FIRST, Distribution.ROUND_ROBIN, Distribution.EVEN_SPLIT)) {
                door.link(CHANNEL, TransferKind.ITEM).setDistribution(PadAction.PUSH, spread);
                for (WholePush.Busy busy : Arrays.asList(null, BLOCKING)) {
                    // Each series starts with what the one before it ended with as the last machine served, so both are after the same one.
                    series(helper, door, busy, false);
                    List<String> alone = series(helper, door, busy, false);
                    series(helper, door, busy, false);
                    List<String> together = series(helper, door, busy, true);
                    if (!alone.equals(together)) {
                        wrong.add(spread + (busy == null ? "" : ", blocking") + (favoured ? ", the far one first" : "") + ": alone " + alone + ", in one tick " + together);
                    }
                }
            }
        }
        helper.assertTrue(wrong.isEmpty(), "pushes that go elsewhere for being many: " + wrong);
        helper.succeed();
    }

    /** Six pushes into three furnaces, the nearest with room for one more, and what the furnaces hold after each. */
    private static List<String> series(GameTestHelper helper, PadFace door, WholePush.@Nullable Busy busy, boolean inOneRound) {
        for (BlockPos furnace : FURNACES) {
            container(helper, furnace).clearContent();
        }
        if (busy == null) {
            container(helper, FURNACES.getFirst()).setItem(INPUT, new ItemStack(Items.RAW_IRON, 63));
        }
        WholePush.Round round = WholePush.Round.alone();
        List<String> after = new ArrayList<>();
        for (int pattern = 0; pattern < 6; pattern++) {
            boolean went = push(door, busy, inOneRound ? round : WholePush.Round.alone());
            after.add(went + " " + furnaces(helper));
        }
        return after;
    }

    /** What a machine said no to in a tick it is not asked again in that tick: a thousand crafts for 250 machines looked into every one for each. */
    @GameTest(template = ARENA, timeoutTicks = 100)
    public static void aMachineThatIsBusyOrFullIsAskedOnceATick(GameTestHelper helper) {
        PadFace door = oneNetwork(helper);
        int[] asked = {0};
        ItemStackHandler full = new ItemStackHandler(1) {
            @Override
            public ItemStack getStackInSlot(int slot) {
                asked[0]++;
                return super.getStackInSlot(slot);
            }

            @Override
            public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
                asked[0]++;
                return super.insertItem(slot, stack, simulate);
            }
        };
        full.setStackInSlot(0, new ItemStack(Items.RAW_IRON, 64));
        ForeignInventories.install(helper, FURNACES.getFirst(), full);
        for (WholePush.Busy busy : Arrays.asList(null, BLOCKING)) {
            container(helper, FURNACES.get(1)).clearContent();
            container(helper, FURNACES.get(2)).clearContent();
            String how = busy == null ? "" : ", blocking";
            asked[0] = 0;
            WholePush.Round round = WholePush.Round.alone();
            helper.assertTrue(push(door, busy, round), "the rig: the first pattern goes past the full one" + how);
            int once = asked[0];
            helper.assertTrue(once > 0, "the rig: the full machine is the nearest and is asked" + how);
            helper.assertTrue(push(door, busy, round), "the rig: the second goes past it too" + how);
            helper.assertValueEqual(asked[0], once, "how often the full machine was asked after a second pattern in the same tick" + how);
        }
        helper.succeed();
    }

    /** A machine with no room for one pattern has it for another, also in the same tick: what has no place is the pattern, not the machine. */
    @GameTest(template = ARENA, timeoutTicks = 100)
    public static void aMachineFullForOnePatternGetsAnotherInTheSameTick(GameTestHelper helper) {
        PadFace door = oneNetwork(helper);
        container(helper, FURNACES.getFirst()).setItem(INPUT, new ItemStack(Items.RAW_IRON, 64));
        WholePush.Round round = WholePush.Round.alone();
        helper.assertTrue(push(door, null, round), "the rig: a pattern goes past the furnace that is full of iron");
        helper.assertValueEqual(countOf(container(helper, FURNACES.get(1)).getItem(INPUT), Items.RAW_IRON), 1, "the rig: what the second furnace got");
        helper.assertTrue(door.pushWhole(new PatternParts(List.of(new ItemStack(Items.COAL)), List.of(), List.of()), "coal", BOTH_DOORS, null, round),
                "a pattern of coal alone goes in the same tick");
        helper.assertValueEqual(countOf(container(helper, FURNACES.getFirst()).getItem(FUEL), Items.COAL), 1,
                "coal in the nearest furnace, which had no room for iron: " + furnaces(helper));
        helper.succeed();
    }

    /**
     * What was found out holds for one tick and until a pad changes, and is the same for whichever pad of the pusher is asked. In a batch of
     * its own: a pad that changes in any other test ends it as well.
     */
    @GameTest(template = ARENA, timeoutTicks = 100, batch = "pushes_of_a_tick")
    public static void whatATicksPushesFoundOutEndsWithTheTickAndWithAnyChangeOfAPad(GameTestHelper helper) {
        PadFace south = twoNetworks(helper);
        PadFace top = LogicPadTests.face(helper, TOP_DOOR, Direction.DOWN);
        WholePush.Round round = south.pushesOfThisTick(null);
        helper.assertTrue(top.pushesOfThisTick(null) == round, "two pads on one pusher have one round");
        helper.assertTrue(south.pushesOfThisTick(Direction.UP) != round, "a part on another side of a cable has its own");
        round.refuse("a pattern");
        helper.assertTrue(south.pushesOfThisTick(null).hasRefused("a pattern"), "a refusal holds for the tick");
        helper.assertFalse(south.pushesOfThisTick(null).hasRefused("another"), "and for that pattern alone");
        LogicPadTests.face(helper, FURNACES.getFirst().above(), Direction.DOWN).link(CHANNEL, TransferKind.ITEM).setPriority(3);
        helper.assertFalse(south.pushesOfThisTick(null).hasRefused("a pattern"), "a receiving pad's priority was changed, and the refusal still stands");
        WholePush.Round[] last = new WholePush.Round[1];
        helper.startSequence()
                // Until the pads that were laid just now have been looked at once more, which ends a round as well.
                .thenIdle(10)
                // Twenty ticks: a pad that changes anywhere in the world ends a round too, and hides one that outlives its tick.
                .thenExecuteFor(20, () -> {
                    WholePush.Round now = south.pushesOfThisTick(null);
                    helper.assertTrue(now != last[0], "the next tick goes by what the last one found out");
                    last[0] = now;
                })
                .thenSucceed();
    }

    /** The same with a random door: twelve rolls, none below the highest priority. */
    @GameTest(template = ARENA, timeoutTicks = 100)
    public static void aRandomDoorServesTheMachineOfTheHighestPriority(GameTestHelper helper) {
        PadFace door = oneNetwork(helper);
        BlockPos far = favourTheFarFurnace(helper);
        door.link(CHANNEL, TransferKind.ITEM).setDistribution(PadAction.PUSH, Distribution.RANDOM);
        for (int pattern = 0; pattern < 12; pattern++) {
            helper.assertTrue(push(door, null), "pattern " + (pattern + 1) + " goes: " + furnaces(helper));
        }
        helper.assertValueEqual(countOf(container(helper, far).getItem(INPUT), Items.RAW_IRON), 12,
                "random: all twelve patterns are in the furnace of the higher priority: " + furnaces(helper));
        helper.succeed();
    }

    /** A machine of the highest priority that is busy lets the pattern go one priority down, and gets the next once it is free. */
    @GameTest(template = ARENA, timeoutTicks = 100)
    public static void aPatternGoesOnePriorityDownOnlyWhileEveryMachineAboveIsBusy(GameTestHelper helper) {
        PadFace door = oneNetwork(helper);
        BlockPos far = favourTheFarFurnace(helper);
        door.link(CHANNEL, TransferKind.ITEM).setDistribution(PadAction.PUSH, Distribution.ROUND_ROBIN);
        helper.assertTrue(push(door, BLOCKING), "the first pattern goes: " + furnaces(helper));
        assertHolds(helper, far, 1, 1);
        helper.assertTrue(push(door, BLOCKING), "the second goes while the furnace above is busy: " + furnaces(helper));
        helper.assertTrue(push(door, BLOCKING), "and the third: " + furnaces(helper));
        assertHolds(helper, far, 1, 1);
        assertHolds(helper, FURNACES.get(0), 1, 1);
        assertHolds(helper, FURNACES.get(1), 1, 1);
        helper.assertFalse(push(door, BLOCKING), "a fourth is refused while all three are busy: " + furnaces(helper));
        container(helper, far).clearContent();
        helper.assertTrue(push(door, BLOCKING), "the furnace of the higher priority is free again: " + furnaces(helper));
        helper.assertValueEqual(countOf(container(helper, far).getItem(INPUT), Items.RAW_IRON), 1,
                "blocking: the next pattern goes to the furnace of the higher priority the moment it is free: " + furnaces(helper));
        helper.succeed();
    }

    // ------------------------------------------------------------------ items and fluids in one pattern

    /**
     * Two Refineries wall to wall, each with a pad on its item input hatch and one on its fluid
     * input hatch, and a pattern of sugar and water: two blocks a structure, one machine. With
     * blocking on, the first pattern goes whole into one plant and the second into the other,
     * and a third waits.
     */
    @GameTest(template = FIELD, timeoutTicks = 100)
    public static void aPatternOfAnItemAndAFluidGoesIntoOnePlantThroughItsTwoHatches(GameTestHelper helper) {
        int side = MultiblockRigs.plantSide(ChemicalRecipe.Kind.REFINING, 1);
        // one behind the other, so the west walls with their hatches stay free for the pads
        List<BlockPos> corners = List.of(new BlockPos(6, 1, 4), new BlockPos(6, 1, 4 + side));
        List<MultiblockRigs.PlantHatches> plants = new ArrayList<>();
        helper.startSequence()
                .thenExecute(() -> {
                    for (BlockPos corner : corners) {
                        MultiblockRigs.PlantHatches hatches = MultiblockRigs.PlantHatches.of(corner, ChemicalRecipe.Kind.REFINING, 1);
                        MultiblockRigs.buildRefinery(helper, corner, 1, pos -> true);
                        helper.setBlock(hatches.itemIn(), ModBlocks.ITEM_INPUT_HATCH.get());
                        helper.setBlock(hatches.fluidIn(), ModBlocks.FLUID_INPUT_HATCH.get());
                        plants.add(hatches);
                    }
                })
                .thenExecuteAfter(2, () -> {
                    List<PadFace> pads = new ArrayList<>();
                    for (int plant = 0; plant < plants.size(); plant++) {
                        BlockPos controller = MultiblockRigs.controllerPos(corners.get(plant), side);
                        helper.assertTrue(helper.getBlockEntity(controller) instanceof ChemicalPlantBlockEntity entity && entity.isFormed(),
                                "the rig: the plant at " + controller + " stands with its two hatches");
                        for (BlockPos hatch : List.of(plants.get(plant).itemIn(), plants.get(plant).fluidIn())) {
                            LogicPadTests.pad(helper, hatch.west(), Direction.EAST);
                            pads.add(LogicPadTests.face(helper, hatch.west(), Direction.EAST));
                        }
                    }
                    helper.setBlock(PUSHER, Blocks.BARREL);
                    LogicPadTests.pad(helper, SOUTH_DOOR, Direction.NORTH);
                    PadFace door = LogicPadTests.face(helper, SOUTH_DOOR, Direction.NORTH);
                    network(helper, door, pads, FIRST_INJECTOR, TransferKind.ITEM, TransferKind.FLUID);
                    WholePush.Busy sugarOrWater = busyWith(Items.SUGAR, Fluids.WATER);
                    for (int pattern = 1; pattern <= plants.size(); pattern++) {
                        helper.assertTrue(pushMixed(door, sugarOrWater, new ItemStack(Items.SUGAR, 2), new FluidStack(Fluids.WATER, 500)),
                                "pattern " + pattern + " goes whole into a plant not yet busy: " + plants(helper, plants));
                    }
                    for (MultiblockRigs.PlantHatches hatches : plants) {
                        helper.assertValueEqual(sugarIn(helper, hatches), 2, "sugar in each plant: " + plants(helper, plants));
                        helper.assertValueEqual(waterIn(helper, hatches), 500, "and its water with it: " + plants(helper, plants));
                    }
                    helper.assertTrue(!pushMixed(door, sugarOrWater, new ItemStack(Items.SUGAR, 2), new FluidStack(Fluids.WATER, 500)),
                            "a third pattern waits while both are busy: " + plants(helper, plants));
                })
                .thenSucceed();
    }

    /**
     * A Refinery with a pad for items alone on its item hatch and one for fluids alone on its fluid hatch, and a blocking pusher with two
     * patterns: one of sugar and water, one of sugar alone. Water left of the first keeps the second waiting, though no pad it goes through leads there.
     */
    @GameTest(template = FIELD, timeoutTicks = 100)
    public static void aBlockingPusherSeesTheFluidThatAPatternOfItemsDoesNotBring(GameTestHelper helper) {
        BlockPos corner = new BlockPos(6, 1, 4);
        MultiblockRigs.PlantHatches hatches = MultiblockRigs.PlantHatches.of(corner, ChemicalRecipe.Kind.REFINING, 1);
        helper.startSequence()
                .thenExecute(() -> {
                    MultiblockRigs.buildRefinery(helper, corner, 1, pos -> true);
                    helper.setBlock(hatches.itemIn(), ModBlocks.ITEM_INPUT_HATCH.get());
                    helper.setBlock(hatches.fluidIn(), ModBlocks.FLUID_INPUT_HATCH.get());
                })
                .thenExecuteAfter(2, () -> {
                    LogicPadTests.pad(helper, hatches.itemIn().west(), Direction.EAST);
                    LogicPadTests.pad(helper, hatches.fluidIn().west(), Direction.EAST);
                    PadFace forItems = LogicPadTests.face(helper, hatches.itemIn().west(), Direction.EAST);
                    PadFace forFluids = LogicPadTests.face(helper, hatches.fluidIn().west(), Direction.EAST);
                    helper.setBlock(PUSHER, Blocks.BARREL);
                    LogicPadTests.pad(helper, SOUTH_DOOR, Direction.NORTH);
                    PadFace door = LogicPadTests.face(helper, SOUTH_DOOR, Direction.NORTH);
                    network(helper, door, List.of(forItems, forFluids), FIRST_INJECTOR, TransferKind.ITEM, TransferKind.FLUID);
                    forItems.link(CHANNEL, TransferKind.FLUID).setRole(false, false);
                    forFluids.link(CHANNEL, TransferKind.ITEM).setRole(false, false);
                    WholePush.Busy sugarOrWater = busyWith(Items.SUGAR, Fluids.WATER);
                    List<MultiblockRigs.PlantHatches> plant = List.of(hatches);
                    helper.assertTrue(pushMixed(door, sugarOrWater, new ItemStack(Items.SUGAR, 2), new FluidStack(Fluids.WATER, 500)),
                            "the first pattern goes into the empty plant: " + plants(helper, plant));
                    ((HatchBlockEntity) helper.getBlockEntity(hatches.itemIn())).items().setStackInSlot(0, ItemStack.EMPTY);
                    helper.assertTrue(!pushMixed(door, sugarOrWater, new ItemStack(Items.SUGAR, 2)),
                            "a pattern of sugar alone went in beside the water of the last one: " + plants(helper, plant));
                    helper.assertValueEqual(sugarIn(helper, hatches), 0, "sugar of a pattern that was refused: " + plants(helper, plant));
                    helper.assertTrue(pushMixed(door, busyWith(Items.SUGAR, Fluids.LAVA), new ItemStack(Items.SUGAR, 2)),
                            "water no pattern of the pusher names kept it waiting: " + plants(helper, plant));
                })
                .thenSucceed();
    }

    /**
     * Another mod's multiblocks, an item port and a fluid port each and no port that takes both,
     * whose mod says which ports are one structure: each pattern goes whole into one of them. Where
     * nobody says it, the ports on one channel are one setup: a pattern goes into them, whole and
     * nowhere twice, and the next waits until they are empty.
     */
    @GameTest(template = ARENA, timeoutTicks = 100)
    public static void thePortsOfAnotherModsStructureAreOneMachineToAPattern(GameTestHelper helper) {
        List<BlockPos> itemPorts = List.of(new BlockPos(4, 2, 2), new BlockPos(5, 2, 2));
        List<BlockPos> fluidPorts = List.of(new BlockPos(7, 2, 2), new BlockPos(6, 2, 2));
        List<ForeignInventories.Vat> items = new ArrayList<>();
        List<ForeignInventories.Vat> fluids = new ArrayList<>();
        List<BlockPos> at = new ArrayList<>();
        for (boolean known : new boolean[] {false, true}) {
            items.clear();
            fluids.clear();
            for (int structure = 0; structure < itemPorts.size(); structure++) {
                BlockPos name = known ? helper.absolutePos(itemPorts.get(structure)) : null;
                items.add(ForeignInventories.install(helper, itemPorts.get(structure),
                        new ForeignInventories.Vat(1, new ForeignInventories.Tanks(4_000), 0, name)));
                fluids.add(ForeignInventories.install(helper, fluidPorts.get(structure),
                        new ForeignInventories.Vat(0, new ForeignInventories.Tanks(4_000, FluidStack.EMPTY), 0, name)));
            }
            if (!known) {
                at.addAll(itemPorts);
                at.addAll(fluidPorts);
                mixedRig(helper, at);
            }
            PadFace door = LogicPadTests.face(helper, SOUTH_DOOR, Direction.NORTH);
            WholePush.Busy ironOrWater = busyWith(Items.RAW_IRON, Fluids.WATER);
            for (int pattern = 0; pattern < itemPorts.size(); pattern++) {
                boolean went = pushMixed(door, ironOrWater, new ItemStack(Items.RAW_IRON, 3), new FluidStack(Fluids.WATER, 1_000));
                helper.assertValueEqual(went, known || pattern == 0, known ? "pattern " + (pattern + 1) + " goes whole into a structure of its own"
                        : "of ports nobody knows on one channel, whether pattern " + (pattern + 1) + " goes in");
            }
            if (!known) {
                helper.assertValueEqual(items.stream().mapToInt(port -> port.count(Items.RAW_IRON)).sum(), 3, "raw iron in ports nobody knows");
                helper.assertValueEqual(fluids.stream().mapToInt(port -> port.inputs.amountOf(Fluids.WATER)).sum(), 1_000,
                        "water in ports nobody knows");
                continue;
            }
            for (int structure = 0; structure < itemPorts.size(); structure++) {
                helper.assertValueEqual(items.get(structure).count(Items.RAW_IRON), 3, "raw iron in structure " + structure);
                helper.assertValueEqual(fluids.get(structure).inputs.amountOf(Fluids.WATER), 1_000, "water in structure " + structure);
            }
        }
        helper.succeed();
    }

    /**
     * A pattern of an item and two fluids at a machine with two input tanks, one of them holding
     * a third fluid, and an output tank that is empty and calls every fluid valid: each fluid
     * alone still fits, both do not, and the pattern waits with nothing moved. A second machine
     * with both tanks free takes it whole. So does one whose second tank holds one of the two
     * fluids already, whichever of them the pattern lists first.
     */
    @GameTest(template = ARENA, timeoutTicks = 100)
    public static void twoFluidsOfAPatternAreNotBothPlannedIntoTheOneFreeTank(GameTestHelper helper) {
        Fluid ethanol = ModFluids.ETHANOL.source().get();
        BlockPos near = new BlockPos(4, 2, 2);
        BlockPos far = new BlockPos(7, 2, 2);
        for (int outputs = 0; outputs < 2; outputs++) {
            ForeignInventories.Vat full = ForeignInventories.install(helper, near, new ForeignInventories.Vat(1,
                    new ForeignInventories.Tanks(4_000, new FluidStack(Fluids.LAVA, 1_000), FluidStack.EMPTY), outputs, null));
            helper.setBlock(far, Blocks.STONE);
            if (outputs == 0) {
                mixedRig(helper, List.of(near, far));
            }
            PadFace door = LogicPadTests.face(helper, SOUTH_DOOR, Direction.NORTH);
            FluidStack water = new FluidStack(Fluids.WATER, 1_000);
            FluidStack spirit = new FluidStack(ethanol, 250);
            ItemStack iron = new ItemStack(Items.RAW_IRON);
            String rig = " (" + outputs + " output tanks)";
            helper.assertTrue(!pushMixed(door, null, iron, water, spirit), "two fluids wait while one input tank is free" + rig);
            helper.assertValueEqual(full.inputs.total() + full.count(Items.RAW_IRON), 1_000L, "and nothing of the pattern moved" + rig);

            ForeignInventories.Vat free = ForeignInventories.install(helper, far, new ForeignInventories.Vat(1,
                    new ForeignInventories.Tanks(4_000, FluidStack.EMPTY, FluidStack.EMPTY), outputs, null));
            helper.assertTrue(pushMixed(door, null, iron, water, spirit), "with both tanks free the pattern goes" + rig);
            helper.assertValueEqual(free.inputs.amountOf(Fluids.WATER) + "/" + free.inputs.amountOf(ethanol) + "/"
                    + free.count(Items.RAW_IRON), "1000/250/1", "whole into the machine that has them" + rig);

            for (List<FluidStack> order : List.of(List.of(water, spirit), List.of(spirit, water))) {
                ForeignInventories.Vat half = ForeignInventories.install(helper, far, new ForeignInventories.Vat(1,
                        new ForeignInventories.Tanks(4_000, FluidStack.EMPTY, new FluidStack(Fluids.WATER, 500)), outputs, null));
                helper.assertTrue(pushMixed(door, null, iron, order.toArray(FluidStack[]::new)),
                        "one tank free and one holding a fluid of the pattern take both" + rig);
                helper.assertValueEqual(half.inputs.amountOf(Fluids.WATER) + "/" + half.inputs.amountOf(ethanol), "1500/250",
                        "the held fluid is topped up and the other has the free tank" + rig);
            }
        }
        helper.succeed();
    }

    /**
     * Two pads on two sides of ONE block are two ways into one store: a barrel with a single slot
     * free and a hatch of ours with a single tank take no pattern of two things, whichever sides
     * the two pads are on, and nothing of it moves. A second free slot, and the pattern goes whole.
     */
    @GameTest(template = ARENA, timeoutTicks = 100)
    public static void twoPadsOnOneBlockAreTwoWaysIntoOneStore(GameTestHelper helper) {
        List<BlockPos> blocks = List.of(new BlockPos(4, 2, 2), new BlockPos(6, 2, 2), new BlockPos(8, 2, 2));
        helper.setBlock(blocks.get(0), Blocks.BARREL);
        helper.setBlock(blocks.get(1), ModBlocks.ITEM_INPUT_HATCH.get());
        helper.setBlock(blocks.get(2), ModBlocks.FLUID_INPUT_HATCH.get());
        List<List<PadFace>> pads = new ArrayList<>();
        for (BlockPos block : blocks) {
            LogicPadTests.pad(helper, block.south(), Direction.NORTH);
            LogicPadTests.pad(helper, block.above(), Direction.DOWN);
            pads.add(List.of(LogicPadTests.face(helper, block.south(), Direction.NORTH), LogicPadTests.face(helper, block.above(), Direction.DOWN)));
        }
        helper.setBlock(PUSHER, Blocks.BARREL);
        LogicPadTests.pad(helper, SOUTH_DOOR, Direction.NORTH);
        PadFace door = LogicPadTests.face(helper, SOUTH_DOOR, Direction.NORTH);
        network(helper, door, pads.stream().flatMap(List::stream).toList(), FIRST_INJECTOR, TransferKind.ITEM, TransferKind.FLUID);
        List<ItemStack> ironAndCoal = List.of(new ItemStack(Items.RAW_IRON), new ItemStack(Items.COAL));
        for (int block = 0; block < 2; block++) {
            String name = helper.getBlockState(blocks.get(block)).getBlock().getName().getString();
            // the other blocks take nothing while this one is asked
            for (int other = 0; other < blocks.size(); other++) {
                for (PadFace pad : pads.get(other)) {
                    pad.link(CHANNEL, TransferKind.ITEM).setRole(other == block, false);
                }
            }
            IItemHandler store = storeOf(helper, blocks.get(block));
            for (int slot = 0; slot < store.getSlots() - 1; slot++) {
                helper.assertTrue(store.insertItem(slot, new ItemStack(Items.COBBLESTONE), false).isEmpty(), "the rig: slot " + slot + " of " + name + " is taken");
            }
            helper.assertTrue(!pushAll(door, ironAndCoal, List.of()), "a pattern of two items waits while one slot is free: " + name);
            helper.assertValueEqual(countIn(store, Items.RAW_IRON) + countIn(store, Items.COAL) + stockOf(helper, Items.RAW_IRON) + stockOf(helper, Items.COAL),
                    0, "and nothing of it moved, neither into it nor back into the pusher: " + name);
            emptySlot(helper, blocks.get(block), 0);
            helper.assertTrue(pushAll(door, ironAndCoal, List.of()), "with a second slot free it goes: " + name);
            helper.assertValueEqual(countIn(store, Items.RAW_IRON) + "/" + countIn(store, Items.COAL), "1/1", "whole: " + name);
        }
        FluidStack water = new FluidStack(Fluids.WATER, 1_000);
        FluidStack spirit = new FluidStack(ModFluids.ETHANOL.source().get(), 250);
        HatchBlockEntity tank = helper.getBlockEntity(blocks.get(2));
        helper.assertTrue(!pushAll(door, List.of(), List.of(water, spirit)), "a pattern of two fluids waits at a block of one tank");
        helper.assertValueEqual(tank.tank().getFluidAmount(), 0, "and nothing of it moved");
        helper.assertTrue(pushAll(door, List.of(), List.of(water)), "one fluid goes");
        helper.assertValueEqual(tank.tank().getFluidAmount(), 1_000, "whole");
        helper.succeed();
    }

    /**
     * The two halves of a double chest are two blocks and one store. With a pad on each, one for the iron
     * and one for the coal, and one slot free, both parts of a pattern were promised that slot: the first
     * went in and the second came back.
     */
    @GameTest(template = ARENA, timeoutTicks = 100)
    public static void theHalvesOfADoubleChestAreOneStoreToAPattern(GameTestHelper helper) {
        List<BlockPos> halves = List.of(new BlockPos(4, 2, 2), new BlockPos(5, 2, 2));
        BlockState chest = Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH);
        helper.setBlock(halves.get(0), chest.setValue(ChestBlock.TYPE, ChestType.LEFT));
        helper.setBlock(halves.get(1), chest.setValue(ChestBlock.TYPE, ChestType.RIGHT));
        halves.forEach(half -> LogicPadTests.pad(helper, half.south(), Direction.NORTH));
        helper.setBlock(PUSHER, Blocks.BARREL);
        LogicPadTests.pad(helper, SOUTH_DOOR, Direction.NORTH);
        PadFace door = LogicPadTests.face(helper, SOUTH_DOOR, Direction.NORTH);
        network(helper, door, halves.stream().map(half -> LogicPadTests.face(helper, half.south(), Direction.NORTH)).toList(), FIRST_INJECTOR);
        SystemStoreTests.filter(helper, halves.get(0).south(), TransferKind.ITEM, FilterContents.Entry.ofItem(new ItemStack(Items.RAW_IRON)));
        SystemStoreTests.filter(helper, halves.get(1).south(), TransferKind.ITEM, FilterContents.Entry.ofItem(new ItemStack(Items.COAL)));
        IItemHandler store = storeOf(helper, halves.get(0));
        helper.assertValueEqual(store.getSlots(), 54, "the rig: slots of a double chest");
        for (int slot = 0; slot < store.getSlots() - 1; slot++) {
            helper.assertTrue(store.insertItem(slot, new ItemStack(Items.COBBLESTONE), false).isEmpty(), "the rig: slot " + slot + " is taken");
        }
        List<ItemStack> ironAndCoal = List.of(new ItemStack(Items.RAW_IRON), new ItemStack(Items.COAL));
        boolean went = pushAll(door, ironAndCoal, List.of());
        helper.assertValueEqual(countIn(store, Items.RAW_IRON) + countIn(store, Items.COAL), 0,
                "parts of a pattern of two in a double chest with one slot free");
        helper.assertTrue(!went, "a pattern of two items does not go into one free slot");
        container(helper, halves.get(1)).setItem(0, ItemStack.EMPTY);
        helper.assertTrue(pushAll(door, ironAndCoal, List.of()), "with a second slot free it goes");
        helper.assertValueEqual(countIn(store, Items.RAW_IRON) + "/" + countIn(store, Items.COAL), "1/1", "iron and coal in the chest");
        helper.succeed();
    }

    private static boolean pushAll(PadFace door, List<ItemStack> items, List<FluidStack> fluids) {
        return door.pushWhole(new PatternParts(items.stream().map(ItemStack::copy).toList(), fluids.stream().map(FluidStack::copy).toList(), List.of()),
                EnumSet.of(Direction.SOUTH), null);
    }

    /** What a pipe on the block's south side sees. */
    private static IItemHandler storeOf(GameTestHelper helper, BlockPos pos) {
        IItemHandler store = helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, helper.absolutePos(pos), Direction.SOUTH);
        if (store == null) {
            throw new GameTestAssertException("the rig: nothing takes items at " + pos);
        }
        return store;
    }

    private static int countIn(IItemHandler store, Item item) {
        int found = 0;
        for (int slot = 0; slot < store.getSlots(); slot++) {
            found += countOf(store.getStackInSlot(slot), item);
        }
        return found;
    }

    private static void emptySlot(GameTestHelper helper, BlockPos pos, int slot) {
        if (helper.getBlockEntity(pos) instanceof HatchBlockEntity hatch) {
            hatch.items().setStackInSlot(slot, ItemStack.EMPTY);
        } else {
            container(helper, pos).setItem(slot, ItemStack.EMPTY);
        }
    }

    /**
     * A machine that begins as soon as something lies in it may close its other places: the part planned into one of those goes back
     * to where the pattern came from, and the place is not asked for again. A list asked past its end throws, which ends the server.
     */
    @GameTest(template = ARENA, timeoutTicks = 100)
    public static void aMachineThatClosesAPlaceAsAPartGoesInIsNotAskedForIt(GameTestHelper helper) {
        BlockPos machine = new BlockPos(5, 2, 5);
        Closing closing = ForeignInventories.install(helper, machine, new Closing());
        PadFace door = mixedRig(helper, List.of(machine), TransferKind.ITEM);
        boolean went = door.pushWhole(new PatternParts(List.of(new ItemStack(Items.COAL), new ItemStack(Items.RAW_IRON)), List.of(), List.of()),
                EnumSet.of(Direction.SOUTH), null);
        helper.assertTrue(went, "the rig: the two places take the two parts");
        helper.assertValueEqual(closing.getStackInSlot(0).getItem(), Items.COAL, "the first part is in");
        helper.assertValueEqual(stockOf(helper, Items.RAW_IRON), 1, "raw iron back in the block the pattern came from");
        // The same for a push of one thing that fills the first place and has some left for the second.
        closing.held[0] = new ItemStack(Items.COAL, 60);
        closing.closed = false;
        ItemStack left = door.pushItems(new ItemStack(Items.COAL, 10), false);
        helper.assertValueEqual(left.getCount(), 6, "coal handed back by a store that closed its second place");
        helper.succeed();
    }

    /** Two places, the second gone once something lies in the first: a machine that begins with what it has. Asked for it all the same, it throws. */
    private static final class Closing implements IItemHandler {
        private final ItemStack[] held = {ItemStack.EMPTY, ItemStack.EMPTY};
        private boolean closed;

        @Override
        public int getSlots() {
            return closed ? 1 : 2;
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return held[Objects.checkIndex(slot, getSlots())];
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            ItemStack there = getStackInSlot(slot);
            int taken = there.isEmpty() || ItemStack.isSameItemSameComponents(there, stack) ? Math.min(stack.getCount(), 64 - there.getCount()) : 0;
            if (!simulate && taken > 0) {
                held[slot] = stack.copyWithCount(there.getCount() + taken);
                closed = true;
            }
            return stack.copyWithCount(stack.getCount() - taken);
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return ItemStack.EMPTY;
        }

        @Override
        public int getSlotLimit(int slot) {
            return 64;
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return true;
        }
    }

    /**
     * A mod whose newer version moved what we ask of it: the first question that fails is the
     * last one asked, its ports are blocks of their own, and nothing is thrown at the push.
     */
    @GameTest(template = "empty")
    public static void aModThatMovedWhatWeAskIsNotAskedAgain(GameTestHelper helper) {
        int[] asked = new int[1];
        StructurePorts moved = new StructurePorts("a mod of these tests") {
            @Override
            protected BlockPos structure(Level level, BlockPos port) {
                asked[0]++;
                throw new NoSuchMethodError("a method of the older version");
            }

            @Override
            protected boolean fills(Level level, BlockPos pos, int tank) {
                asked[0]++;
                return false;
            }

            @Override
            protected boolean port(Level level, BlockPos pos) {
                asked[0]++;
                return true;
            }
        };
        BlockPos at = helper.absolutePos(BlockPos.ZERO);
        helper.assertTrue(!moved.fillsFromOutside(helper.getLevel(), at, 0), "a mod that answers is asked");
        for (int time = 0; time < 2; time++) {
            helper.assertTrue(moved.structureOf(helper.getLevel(), at) == null, "a port of a mod that moved is a block of its own");
            helper.assertTrue(moved.fillsFromOutside(helper.getLevel(), at, 0), "and its tanks are what the block says they are");
            helper.assertTrue(!moved.isPort(helper.getLevel(), at), "and it is a block like any other");
        }
        helper.assertValueEqual(asked[0], 2, "questions asked: the one it answered and the one that failed");
        helper.succeed();
    }

    /**
     * A block whose item slots and tanks are one object, as many mods' machines are, is asked for both by
     * a blocking pusher: five millibuckets left of the pattern's fluid keep it waiting though its slots are empty.
     */
    @GameTest(template = ARENA, timeoutTicks = 100)
    public static void aBlockingPusherSeesTheFluidOfABlockThatIsSlotsAndTanksInOne(GameTestHelper helper) {
        BlockPos machine = new BlockPos(4, 2, 2);
        ForeignInventories.Vat vat = ForeignInventories.install(helper, machine, new ForeignInventories.Vat(1,
                new ForeignInventories.Tanks(4_000, new FluidStack(Fluids.WATER, 5)), 0, null));
        mixedRig(helper, List.of(machine));
        PadFace door = LogicPadTests.face(helper, SOUTH_DOOR, Direction.NORTH);
        FluidStack water = new FluidStack(Fluids.WATER, 1_000);
        helper.assertTrue(!pushMixed(door, busyWith(Items.RAW_IRON, Fluids.WATER), new ItemStack(Items.RAW_IRON), water),
                "water of the pattern is left in the machine: the pusher waits");
        helper.assertValueEqual(vat.inputs.total() + vat.count(Items.RAW_IRON), 5L, "and nothing of the pattern moved");
        helper.assertTrue(pushMixed(door, busyWith(Items.RAW_IRON, Fluids.LAVA), new ItemStack(Items.RAW_IRON), water),
                "water no pattern of the pusher names keeps nothing waiting");
        helper.succeed();
    }

    /** A barrel with the south door, and a pad on the south face of each machine, items and fluids on one network. */
    private static void mixedRig(GameTestHelper helper, List<BlockPos> machines) {
        mixedRig(helper, machines, TransferKind.ITEM, TransferKind.FLUID);
    }

    /** The same for these kinds; returns the door. */
    static PadFace mixedRig(GameTestHelper helper, List<BlockPos> machines, TransferKind... kinds) {
        return mixedRig(helper, Blocks.BARREL.defaultBlockState(), machines, kinds);
    }

    /** The same with another block to push out of. It stands from the start: a pad falls off a block that becomes another. */
    static PadFace mixedRig(GameTestHelper helper, BlockState pusher, List<BlockPos> machines, TransferKind... kinds) {
        helper.setBlock(PUSHER, pusher);
        LogicPadTests.pad(helper, SOUTH_DOOR, Direction.NORTH);
        List<PadFace> pads = new ArrayList<>();
        for (BlockPos machine : machines) {
            LogicPadTests.pad(helper, machine.south(), Direction.NORTH);
            pads.add(LogicPadTests.face(helper, machine.south(), Direction.NORTH));
        }
        PadFace door = LogicPadTests.face(helper, SOUTH_DOOR, Direction.NORTH);
        network(helper, door, pads, FIRST_INJECTOR, kinds);
        return door;
    }

    private static boolean pushMixed(PadFace door, WholePush.@Nullable Busy busy, ItemStack item, FluidStack... fluids) {
        List<FluidStack> parts = new ArrayList<>();
        for (FluidStack fluid : fluids) {
            parts.add(fluid.copy());
        }
        return door.pushWhole(new PatternParts(List.of(item.copy()), parts, List.of()), EnumSet.of(Direction.SOUTH), busy);
    }

    private static WholePush.Busy busyWith(Item item, Fluid fluid) {
        return new WholePush.Busy() {
            @Override
            public boolean holds(ItemStack stack) {
                return stack.is(item);
            }

            @Override
            public boolean holds(FluidStack held) {
                return held.is(fluid);
            }
        };
    }

    private static int sugarIn(GameTestHelper helper, MultiblockRigs.PlantHatches hatches) {
        return helper.getBlockEntity(hatches.itemIn()) instanceof HatchBlockEntity hatch
                ? countOf(hatch.items().getStackInSlot(0), Items.SUGAR) : -1;
    }

    private static int waterIn(GameTestHelper helper, MultiblockRigs.PlantHatches hatches) {
        return helper.getBlockEntity(hatches.fluidIn()) instanceof HatchBlockEntity hatch && hatch.tank().getFluid().is(Fluids.WATER)
                ? hatch.tank().getFluidAmount() : 0;
    }

    /** What each plant's input hatches hold, for a failure's message. */
    private static String plants(GameTestHelper helper, List<MultiblockRigs.PlantHatches> plants) {
        StringBuilder seen = new StringBuilder();
        for (MultiblockRigs.PlantHatches hatches : plants) {
            seen.append(' ').append(sugarIn(helper, hatches)).append(" sugar + ").append(waterIn(helper, hatches)).append(" mB");
        }
        return seen.toString().trim();
    }

    // ------------------------------------------------------------------ the rig

    /** Both pads of the furnace farthest from the door one priority up; returns that furnace. */
    private static BlockPos favourTheFarFurnace(GameTestHelper helper) {
        BlockPos far = FURNACES.get(2);
        LogicPadTests.face(helper, far.above(), Direction.DOWN).link(CHANNEL, TransferKind.ITEM).setPriority(1);
        LogicPadTests.face(helper, far.south(), Direction.NORTH).link(CHANNEL, TransferKind.ITEM).setPriority(1);
        return far;
    }

    private static boolean push(PadFace door, WholePush.Busy busy) {
        return push(door, busy, WholePush.Round.alone());
    }

    private static boolean push(PadFace door, WholePush.@Nullable Busy busy, WholePush.Round round) {
        return door.pushWhole(new PatternParts(List.of(new ItemStack(Items.RAW_IRON), new ItemStack(Items.COAL)), List.of(), List.of()), "iron and coal",
                BOTH_DOORS, busy, round);
    }

    /** The barrel and the three furnaces, a pad on each furnace's top and south face; returns the top pads, then the fuel pads. */
    private static List<List<PadFace>> theRig(GameTestHelper helper) {
        helper.setBlock(PUSHER, Blocks.BARREL);
        LogicPadTests.pad(helper, SOUTH_DOOR, Direction.NORTH);
        LogicPadTests.pad(helper, TOP_DOOR, Direction.DOWN);
        List<PadFace> tops = new ArrayList<>();
        List<PadFace> fuels = new ArrayList<>();
        for (BlockPos furnace : FURNACES) {
            helper.setBlock(furnace, Blocks.FURNACE);
            LogicPadTests.pad(helper, furnace.above(), Direction.DOWN);
            LogicPadTests.pad(helper, furnace.south(), Direction.NORTH);
            tops.add(LogicPadTests.face(helper, furnace.above(), Direction.DOWN));
            fuels.add(LogicPadTests.face(helper, furnace.south(), Direction.NORTH));
        }
        return List.of(tops, fuels);
    }

    /** The south door on a network of the top pads, the top door on one of the fuel pads: two pads a machine. */
    private static PadFace twoNetworks(GameTestHelper helper) {
        List<List<PadFace>> pads = theRig(helper);
        PadFace south = LogicPadTests.face(helper, SOUTH_DOOR, Direction.NORTH);
        PadFace top = LogicPadTests.face(helper, TOP_DOOR, Direction.DOWN);
        network(helper, south, pads.get(0), FIRST_INJECTOR);
        network(helper, top, pads.get(1), SECOND_INJECTOR);
        return south;
    }

    /** The south door alone, on one network with both pads of every furnace. */
    private static PadFace oneNetwork(GameTestHelper helper) {
        List<List<PadFace>> pads = theRig(helper);
        PadFace south = LogicPadTests.face(helper, SOUTH_DOOR, Direction.NORTH);
        List<PadFace> all = new ArrayList<>(pads.get(0));
        all.addAll(pads.get(1));
        network(helper, south, all, FIRST_INJECTOR);
        return south;
    }

    /** A door pushing on the channel, its receivers taking in on it, and an injector paying for it. */
    private static void network(GameTestHelper helper, PadFace door, List<PadFace> receivers, BlockPos injector) {
        network(helper, door, receivers, injector, TransferKind.ITEM);
    }

    private static void network(GameTestHelper helper, PadFace door, List<PadFace> receivers, BlockPos injector,
                                TransferKind... kinds) {
        LinkNetworkManager manager = LogicPadTests.manager(helper);
        UUID network = manager.join(door, null);
        for (PadFace receiver : receivers) {
            manager.join(receiver, network);
        }
        manager.joinInjector(LogicPadTests.injectorAt(helper, injector), network);
        for (TransferKind kind : kinds) {
            for (PadFace receiver : receivers) {
                receiver.link(CHANNEL, kind).setRole(true, false);
            }
            door.link(CHANNEL, kind).setRole(false, false);
            door.link(CHANNEL, kind).setPush(true);
        }
    }

    private static Container container(GameTestHelper helper, BlockPos pos) {
        if (helper.getBlockEntity(pos) instanceof Container container) {
            return container;
        }
        throw new GameTestAssertException("no container at " + pos);
    }

    private static void assertHolds(GameTestHelper helper, BlockPos pos, int iron, int coal) {
        Container furnace = container(helper, pos);
        helper.assertValueEqual(countOf(furnace.getItem(INPUT), Items.RAW_IRON), iron, "raw iron in the furnace at " + pos + ": " + furnaces(helper));
        helper.assertValueEqual(countOf(furnace.getItem(FUEL), Items.COAL), coal, "coal in the furnace at " + pos + ": " + furnaces(helper));
    }

    private static int countOf(ItemStack stack, Item item) {
        return stack.is(item) ? stack.getCount() : 0;
    }

    private static int stockOf(GameTestHelper helper, Item item) {
        Container barrel = container(helper, PUSHER);
        int found = 0;
        for (int slot = 0; slot < barrel.getContainerSize(); slot++) {
            found += countOf(barrel.getItem(slot), item);
        }
        return found;
    }

    /** Every furnace's input and fuel, for a failure's message. */
    private static String furnaces(GameTestHelper helper) {
        StringBuilder seen = new StringBuilder();
        for (BlockPos pos : FURNACES) {
            Container furnace = container(helper, pos);
            seen.append(' ').append(furnace.getItem(INPUT)).append(" + ").append(furnace.getItem(FUEL));
        }
        return seen.toString().trim();
    }
}
