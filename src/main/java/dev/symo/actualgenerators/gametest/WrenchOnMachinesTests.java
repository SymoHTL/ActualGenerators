package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.item.WrenchItem;
import dev.symo.actualgenerators.machine.IoMode;
import dev.symo.actualgenerators.machine.MachineBlock;
import dev.symo.actualgenerators.machine.MachineBlockEntity;
import dev.symo.actualgenerators.machine.RelativeSide;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.machine.multiblock.HatchBlockEntity;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModDataComponents;
import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.storage.FluidLayer;
import dev.symo.actualgenerators.world.BlockShifterBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.SimpleFluidContent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.IItemHandlerModifiable;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * A wrench on a machine of ours: a click turns it, a crouched click takes it down into the player's
 * inventory with all it held. Every click goes the way the game sends one, over every machine the
 * registry holds. What other mods' wrenches do to ours is {@code WrenchTests}, among those mods.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class WrenchOnMachinesTests {
    private static final String ARENA = "arena";
    private static final BlockPos SPOT = new BlockPos(3, 2, 3);
    private static final String STANDING = "message.actualgenerators.wrench.standing";
    private static final String REFUSED = "message.actualgenerators.wrench.refused";
    private static final String GONE = "message.actualgenerators.break.gone";

    private WrenchOnMachinesTests() {
    }

    /** Every machine of ours: four clicks bring its front once round, and none of them opens its window. */
    @GameTest(template = ARENA)
    public static void aClickTurnsEveryMachineOneStepAndOpensNoWindow(GameTestHelper helper) {
        ServerPlayer player = wrenchInHand(helper);
        for (MachineBlock block : machines()) {
            helper.setBlock(SPOT, block.defaultBlockState().setValue(MachineBlock.FACING, Direction.NORTH));
            MachineBlockEntity machine = helper.getBlockEntity(SPOT);
            machine.energyStorage().setEnergy(1);
            long energy = machine.energyStorage().stored();
            for (Direction front : List.of(Direction.EAST, Direction.SOUTH, Direction.WEST, Direction.NORTH)) {
                LogicPadTests.rightClick(helper, player, SPOT, false);
                helper.assertTrue(helper.getBlockState(SPOT).is(block), block + " is still there after a click");
                helper.assertValueEqual(helper.getBlockState(SPOT).getValue(MachineBlock.FACING), front,
                        "the front of " + block + " after a click of the wrench");
                helper.assertTrue(player.containerMenu == player.inventoryMenu, "a click of the wrench opened the window of " + block);
            }
            helper.assertTrue(helper.getBlockEntity(SPOT) == machine && machine.energyStorage().stored() == energy,
                    block + " is the machine it was, with its FE in it");
            helper.setBlock(SPOT, Blocks.AIR);
        }
        helper.assertTrue(player.getInventory().countItem(ModItems.WRENCH.get()) == 1, "the wrench stays in hand");
        helper.succeed();
    }

    /**
     * What a machine is told about its sides is told by the front, so a turn moves each of them
     * round with it: a neighbour that looked before the turn (a pipe keeps what it was handed)
     * has to be handed the new face.
     */
    @GameTest(template = ARENA)
    public static void aTurnTakesTheSidesRoundWithTheFront(GameTestHelper helper) {
        ServerPlayer player = wrenchInHand(helper);
        helper.setBlock(SPOT, ModBlocks.CORROSION_CELL.get().defaultBlockState().setValue(MachineBlock.FACING, Direction.NORTH));
        MachineBlockEntity cell = helper.getBlockEntity(SPOT);
        cell.sideConfig().setAll(TransferKind.ITEM, IoMode.DISABLED);
        cell.sideConfig().set(TransferKind.ITEM, RelativeSide.LEFT, IoMode.INPUT);
        cell.invalidateCapabilities();
        Map<Direction, BlockCapabilityCache<IItemHandler, Direction>> pipes = new EnumMap<>(Direction.class);
        for (Direction side : Direction.values()) {
            pipes.put(side, BlockCapabilityCache.create(Capabilities.ItemHandler.BLOCK, helper.getLevel(),
                    helper.absolutePos(SPOT), side));
        }
        for (int turn = 0; turn < 5; turn++) {
            Direction front = helper.getBlockState(SPOT).getValue(MachineBlock.FACING);
            helper.assertValueEqual(taking(pipes), List.of(RelativeSide.LEFT.toDirection(front)),
                    "the sides that take an item with the left side set to input and the front " + front);
            LogicPadTests.rightClick(helper, player, SPOT, false);
        }
        helper.succeed();
    }

    /** The sides at which a pipe that remembers its door gets an item in. */
    private static List<Direction> taking(Map<Direction, BlockCapabilityCache<IItemHandler, Direction>> pipes) {
        List<Direction> taking = new ArrayList<>();
        pipes.forEach((side, pipe) -> {
            IItemHandler door = pipe.getCapability();
            for (int slot = 0; door != null && slot < door.getSlots(); slot++) {
                if (door.insertItem(slot, new ItemStack(Items.COPPER_BLOCK), true).isEmpty()) {
                    taking.add(side);
                    return;
                }
            }
        });
        return taking;
    }

    /**
     * Every machine of ours, with every upgrade it takes and every slot full: a crouched click
     * puts into the player's inventory what a pickaxe drops on the floor, piece for piece, the
     * block with it, and leaves nothing on the floor.
     */
    @GameTest(template = ARENA)
    public static void aCrouchedClickHandsOverEveryMachineAndAllItHeld(GameTestHelper helper) {
        ServerPlayer player = wrenchInHand(helper);
        int held = 0;
        for (MachineBlock block : machines()) {
            if (block == ModBlocks.CONTAINMENT_CELL.get()) {
                continue; // One block of it alone is nothing: ContainmentCellTests.anEmptyCellIsOneItem.
            }
            stand(helper, block);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.NETHERITE_PICKAXE));
            player.gameMode.destroyBlock(helper.absolutePos(SPOT));
            List<ItemStack> pickaxe = floor(helper);
            helper.assertTrue(count(pickaxe, new ItemStack(block)) == 1, "the rig: a pickaxe drops one " + block + ": " + pickaxe);

            stand(helper, block);
            player.getInventory().clearContent();
            player.setItemInHand(InteractionHand.MAIN_HAND, ModItems.WRENCH.toStack());
            LogicPadTests.rightClick(helper, player, SPOT, true);
            helper.assertBlockPresent(Blocks.AIR, SPOT);
            helper.assertTrue(player.containerMenu == player.inventoryMenu, "no window of " + block + " opened");
            List<ItemStack> dropped = floor(helper);
            // A machine may hold more than there are slots in an inventory, and only then does something fall.
            helper.assertTrue(dropped.isEmpty() || player.getInventory().getFreeSlot() < 0, "a wrench left on the floor of " + block + ": " + dropped);
            dropped.addAll(carried(player));
            assertSame(block + " taken down with a wrench", dropped, pickaxe);
            held += pickaxe.size();
        }
        helper.assertTrue(held > 60, "the rig: the machines held things: " + held);
        helper.succeed();
    }

    /**
     * A player with no room gets it at their feet, where the block stood, and a creative player,
     * who gets no block, still gets all it held: with no room the game's own way into an
     * inventory deletes a creative player's stack.
     */
    @GameTest(template = ARENA)
    public static void whatHasNoRoomInTheInventoryFallsWhereTheMachineStood(GameTestHelper helper) {
        ServerPlayer player = wrenchInHand(helper);
        for (boolean creative : new boolean[]{false, true}) {
            player.setGameMode(creative ? GameType.CREATIVE : GameType.SURVIVAL);
            for (int slot = 0; slot < player.getInventory().items.size(); slot++) {
                player.getInventory().items.set(slot, new ItemStack(Items.DIRT, 64));
            }
            player.setItemInHand(InteractionHand.MAIN_HAND, ModItems.WRENCH.toStack());
            MachineBlock block = (MachineBlock) ModBlocks.BLOCK_SHIFTER.get();
            List<ItemStack> held = stand(helper, block);
            if (!creative) {
                held.add(new ItemStack(block));
            }
            LogicPadTests.rightClick(helper, player, SPOT, true);
            helper.assertBlockPresent(Blocks.AIR, SPOT);
            assertSame("a Block Shifter taken down by a " + (creative ? "creative" : "survival") + " player with no room", floor(helper), held);
            helper.assertValueEqual(player.getInventory().countItem(Items.DIRT), 35 * 64, "the dirt the player carried");
        }
        player.setGameMode(GameType.SURVIVAL);
        helper.succeed();
    }

    /**
     * The controller of a standing multiblock is not turned, which would put the multiblock out,
     * and says so. It comes down with a crouched click, and what it was working on comes with it:
     * the dust and the blend, no steel.
     */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void aStandingControllerIsNotTurnedAndHandsOverWhatItWorksOn(GameTestHelper helper) {
        ServerPlayer player = wrenchInHand(helper);
        BlockPos controller = CrudeBlastFurnaceTests.CONTROLLER;
        helper.startSequence()
                .thenExecute(() -> CrudeBlastFurnaceTests.build(helper, 4))
                .thenExecuteAfter(2, () -> {
                    CrudeBlastFurnaceTests.put(helper, new ItemStack(Items.COAL));
                    CrudeBlastFurnaceTests.put(helper, new ItemStack(ModItems.IRON_DUST.get(), 4));
                    CrudeBlastFurnaceTests.put(helper, new ItemStack(ModItems.CALCITE_BLEND.get(), 2));
                })
                .thenExecuteAfter(10, () -> {
                    helper.assertTrue(CrudeBlastFurnaceTests.furnace(helper).isWorking(), "the rig: the furnace works");
                    Direction front = helper.getBlockState(controller).getValue(MachineBlock.FACING);
                    LogicPadTests.rightClick(helper, player, controller, false);
                    helper.assertValueEqual(helper.getBlockState(controller).getValue(MachineBlock.FACING), front,
                            "the front of a standing furnace after a click");
                    helper.assertValueEqual(LogicPadTests.heard(player), List.of(STANDING), "what the player was told");
                })
                .thenExecuteAfter(2, () -> {
                    helper.assertTrue(CrudeBlastFurnaceTests.furnace(helper).isFormed(), "and it still stands");
                    LogicPadTests.rightClick(helper, player, controller, true);
                    helper.assertBlockPresent(Blocks.AIR, controller);
                    assertSame("a furnace taken down while it works", carried(player), List.of(
                            new ItemStack(ModBlocks.CRUDE_BLAST_FURNACE.get()),
                            new ItemStack(ModItems.IRON_DUST.get(), 4), new ItemStack(ModItems.CALCITE_BLEND.get(), 2)));
                    helper.assertTrue(floor(helper).isEmpty(), "and nothing lies on the floor");
                })
                .thenSucceed();
    }

    /** A controller put down facing the wrong way: a click or two of the wrench and its multiblock stands. */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void aControllerFacingTheWrongWayIsTurnedIntoItsMultiblock(GameTestHelper helper) {
        ServerPlayer player = wrenchInHand(helper);
        BlockPos controller = CrudeBlastFurnaceTests.CONTROLLER;
        helper.startSequence()
                .thenExecute(() -> {
                    CrudeBlastFurnaceTests.build(helper, 4);
                    var right = helper.getBlockState(controller);
                    helper.setBlock(controller, Blocks.AIR);
                    helper.setBlock(controller, right.setValue(MachineBlock.FACING,
                            right.getValue(MachineBlock.FACING).getCounterClockWise()));
                })
                .thenExecuteAfter(5, () -> {
                    helper.assertFalse(CrudeBlastFurnaceTests.furnace(helper).isFormed(), "the rig: facing the wrong way it does not stand");
                    LogicPadTests.rightClick(helper, player, controller, false);
                })
                .thenExecuteAfter(5, () -> helper.assertTrue(CrudeBlastFurnaceTests.furnace(helper).isFormed(),
                        "turned to face out of its wall the furnace stands"))
                .thenSucceed();
    }

    /** Where a claim refuses the player neither click changes the machine, and the player is told. */
    @GameTest(template = ARENA)
    public static void aClaimThatRefusesThePlayerKeepsTheMachineAsItIs(GameTestHelper helper) {
        ServerPlayer player = wrenchInHand(helper);
        BlockPos at = helper.absolutePos(SPOT);
        Consumer<BlockEvent.BreakEvent> breaks = event -> {
            if (event.getPos().equals(at) && event.getPlayer() == player) {
                event.setCanceled(true);
            }
        };
        Consumer<BlockEvent.EntityPlaceEvent> places = event -> {
            if (event.getPos().equals(at) && event.getEntity() == player) {
                event.setCanceled(true);
            }
        };
        MachineBlock block = (MachineBlock) ModBlocks.BLOCK_SHIFTER.get();
        List<ItemStack> held = stand(helper, block);
        MachineBlockEntity machine = helper.getBlockEntity(SPOT);
        Direction front = helper.getBlockState(SPOT).getValue(MachineBlock.FACING);
        NeoForge.EVENT_BUS.addListener(breaks);
        NeoForge.EVENT_BUS.addListener(places);
        try {
            for (boolean crouching : new boolean[]{false, true}) {
                LogicPadTests.rightClick(helper, player, SPOT, crouching);
                helper.assertTrue(helper.getBlockState(SPOT).is(block)
                                && helper.getBlockState(SPOT).getValue(MachineBlock.FACING) == front
                                && helper.getBlockEntity(SPOT) == machine,
                        "a refused " + (crouching ? "crouched " : "") + "click leaves the machine as it was: " + helper.getBlockState(SPOT));
                assertSame("the player after a refused click", carried(player), List.of());
            }
            helper.assertValueEqual(LogicPadTests.heard(player), List.of(REFUSED, REFUSED), "what the player was told");
        } finally {
            NeoForge.EVENT_BUS.unregister(breaks);
            NeoForge.EVENT_BUS.unregister(places);
        }
        LogicPadTests.rightClick(helper, player, SPOT, true);
        held.add(new ItemStack(block));
        List<ItemStack> handed = carried(player);
        // More than the player has room for lies at the player's feet.
        handed.addAll(floor(helper));
        assertSame("and once the claim is gone the same click hands over", handed, held);
        helper.succeed();
    }

    /**
     * A turn the claim refuses is told to no neighbour: until 2026-12-23 the machine was turned,
     * told to all six, turned back and told again, so a stranger's click set off an observer and
     * every pipe beside a machine in somebody else's claim. The allowed click that follows tells
     * both, which is what shows the rig hears.
     */
    @GameTest(template = ARENA)
    public static void aRefusedTurnIsToldToNoNeighbour(GameTestHelper helper) {
        ServerPlayer player = wrenchInHand(helper);
        BlockPos at = helper.absolutePos(SPOT);
        BlockPos observer = SPOT.east();
        int[] told = new int[1];
        boolean[] refuse = {true};
        Consumer<BlockEvent.EntityPlaceEvent> claim = event -> {
            if (refuse[0] && event.getPos().equals(at) && event.getEntity() == player) {
                event.setCanceled(true);
            }
        };
        Consumer<BlockEvent.NeighborNotifyEvent> neighbours = event -> {
            if (event.getPos().equals(at)) {
                told[0]++;
            }
        };
        helper.setBlock(SPOT, ModBlocks.CORROSION_CELL.get().defaultBlockState().setValue(MachineBlock.FACING, Direction.NORTH));
        helper.setBlock(observer, Blocks.OBSERVER.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.WEST));
        helper.startSequence()
                // An observer looks once as it is set down.
                .thenExecuteAfter(8, () -> {
                    helper.assertFalse(watched(helper, observer), "the rig: the observer is quiet before the click");
                    NeoForge.EVENT_BUS.addListener(claim);
                    NeoForge.EVENT_BUS.addListener(neighbours);
                    try {
                        LogicPadTests.rightClick(helper, player, SPOT, false);
                        helper.assertValueEqual(helper.getBlockState(SPOT).getValue(MachineBlock.FACING), Direction.NORTH,
                                "the front after a refused click");
                        helper.assertValueEqual(told[0], 0, "times the neighbours were told of a refused turn");
                        helper.assertFalse(watched(helper, observer), "an observer saw a refused turn");
                        refuse[0] = false;
                        LogicPadTests.rightClick(helper, player, SPOT, false);
                        helper.assertValueEqual(helper.getBlockState(SPOT).getValue(MachineBlock.FACING), Direction.EAST,
                                "the front after an allowed click");
                        helper.assertValueEqual(told[0], 1, "times the neighbours were told of an allowed turn");
                        helper.assertTrue(watched(helper, observer), "an observer sees an allowed turn");
                    } finally {
                        NeoForge.EVENT_BUS.unregister(claim);
                        NeoForge.EVENT_BUS.unregister(neighbours);
                    }
                })
                .thenSucceed();
    }

    private static boolean watched(GameTestHelper helper, BlockPos observer) {
        return helper.getLevel().getBlockTicks().hasScheduledTick(helper.absolutePos(observer), Blocks.OBSERVER);
    }

    /**
     * A mod that takes the block down itself while it is asked (a vein miner, a claim that hands it
     * to its owner) and lets the break stand: the player gets no second one, as with a pickaxe.
     */
    @GameTest(template = ARENA)
    public static void aMachineSomebodyElseTookDownMeanwhileIsNotHandedOverAgain(GameTestHelper helper) {
        ServerPlayer player = wrenchInHand(helper);
        BlockPos at = helper.absolutePos(SPOT);
        for (Block left : List.of(Blocks.AIR, Blocks.STONE)) {
            helper.setBlock(SPOT, ModBlocks.SURGE_BANK.get());
            Consumer<BlockEvent.BreakEvent> other = event -> {
                if (event.getPos().equals(at) && event.getPlayer() == player) {
                    helper.setBlock(SPOT, left);
                }
            };
            NeoForge.EVENT_BUS.addListener(other);
            try {
                LogicPadTests.rightClick(helper, player, SPOT, true);
            } finally {
                NeoForge.EVENT_BUS.unregister(other);
            }
            assertSame("the player whose bank another mod replaced with " + left, carried(player), List.of());
            assertSame("the floor there", floor(helper), List.of());
            helper.assertBlockPresent(left, SPOT);
        }
        helper.assertValueEqual(LogicPadTests.heard(player), List.of(GONE, GONE), "what the two clicks said");
        helper.succeed();
    }

    /** In adventure mode a wrench changes no block of ours: no machine, and no hatch's toggle. */
    @GameTest(template = ARENA)
    public static void aWrenchChangesNothingInAdventureMode(GameTestHelper helper) {
        ServerPlayer player = wrenchInHand(helper);
        for (GameType mode : new GameType[]{GameType.ADVENTURE, GameType.SURVIVAL}) {
            boolean may = mode == GameType.SURVIVAL;
            player.setGameMode(mode);
            helper.setBlock(SPOT, ModBlocks.ITEM_INPUT_HATCH.get());
            LogicPadTests.rightClick(helper, player, SPOT, true);
            HatchBlockEntity hatch = helper.getBlockEntity(SPOT);
            helper.assertValueEqual(hatch.auto(), may, "a hatch pulls after a crouched click in " + mode);
            helper.setBlock(SPOT, Blocks.AIR);

            helper.setBlock(SPOT, ModBlocks.SURGE_BANK.get().defaultBlockState().setValue(MachineBlock.FACING, Direction.NORTH));
            LogicPadTests.rightClick(helper, player, SPOT, false);
            player.closeContainer();
            helper.assertValueEqual(helper.getBlockState(SPOT).getValue(MachineBlock.FACING), may ? Direction.EAST : Direction.NORTH,
                    "the front of a bank after a click in " + mode);
            LogicPadTests.rightClick(helper, player, SPOT, true);
            player.closeContainer();
            helper.assertValueEqual(helper.getBlockState(SPOT).isAir(), may, "the bank is gone after a crouched click in " + mode);

            // The game itself holds our item back in adventure mode; another mod's wrench reaches click() by an event it sends in every mode.
            helper.setBlock(SPOT, ModBlocks.SURGE_BANK.get().defaultBlockState().setValue(MachineBlock.FACING, Direction.NORTH));
            BlockPos at = helper.absolutePos(SPOT);
            player.setShiftKeyDown(false);
            WrenchItem.click(new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(at.getCenter(), Direction.UP, at, false)));
            helper.assertValueEqual(helper.getBlockState(SPOT).getValue(MachineBlock.FACING), may ? Direction.EAST : Direction.NORTH,
                    "the front of a bank after a click of another mod's wrench in " + mode);
        }
        helper.succeed();
    }

    private static ServerPlayer wrenchInHand(GameTestHelper helper) {
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        player.setItemInHand(InteractionHand.MAIN_HAND, ModItems.WRENCH.toStack());
        return player;
    }

    private static List<MachineBlock> machines() {
        List<MachineBlock> machines = new ArrayList<>();
        for (var entry : ModBlocks.BLOCKS.getEntries()) {
            if (entry.get() instanceof MachineBlock machine) {
                machines.add(machine);
            }
        }
        if (machines.size() < 20) {
            throw new GameTestAssertException("the walk found " + machines.size() + " machines");
        }
        return machines;
    }

    /** The machine with every upgrade it takes and every slot past a stack; what was put in. */
    private static List<ItemStack> stand(GameTestHelper helper, Block block) {
        helper.setBlock(SPOT, block);
        MachineBlockEntity machine = helper.getBlockEntity(SPOT);
        EnergyBalanceTests.fit(machine, true);
        List<ItemStack> held = new ArrayList<>();
        for (String slots : List.of("autoInputHandler", "autoOutputHandler")) {
            if (MachineFrameworkTests.slotsOf(machine, slots) instanceof IItemHandlerModifiable handler) {
                for (int slot = 0; slot < handler.getSlots(); slot++) {
                    handler.setStackInSlot(slot, new ItemStack(Items.COBBLESTONE, Math.min(100, handler.getSlotLimit(slot))));
                }
            }
        }
        for (String slots : List.of("autoInputHandler", "autoOutputHandler")) {
            IItemHandler handler = MachineFrameworkTests.slotsOf(machine, slots);
            for (int slot = 0; handler instanceof IItemHandlerModifiable && slot < handler.getSlots(); slot++) {
                held.add(handler.getStackInSlot(slot).copy());
            }
        }
        for (int slot = 0; slot < machine.upgradeInventory().getSlots(); slot++) {
            held.add(machine.upgradeInventory().getStackInSlot(slot).copy());
        }
        held.add(machine.tierSlot().getStackInSlot(0).copy());
        held.removeIf(ItemStack::isEmpty);
        return held;
    }

    /** What lies round the spot, taken off the floor. */
    private static List<ItemStack> floor(GameTestHelper helper) {
        List<ItemStack> found = new ArrayList<>();
        for (ItemEntity entity : Plot.all(helper, ItemEntity.class)) {
            found.add(entity.getItem().copy());
            entity.discard();
        }
        return found;
    }

    /** What the player has besides the wrench; a stack past its limit is red. */
    private static List<ItemStack> carried(ServerPlayer player) {
        List<ItemStack> carried = new ArrayList<>();
        for (ItemStack stack : player.getInventory().items) {
            if (stack.getCount() > stack.getMaxStackSize()) {
                throw new GameTestAssertException("the player was handed " + stack + " in one slot");
            }
            if (!stack.isEmpty() && !stack.is(ModItems.WRENCH.get())) {
                carried.add(stack.copy());
            }
        }
        return carried;
    }

    private static int count(List<ItemStack> stacks, ItemStack of) {
        return stacks.stream().filter(stack -> ItemStack.isSameItemSameComponents(stack, of)).mapToInt(ItemStack::getCount).sum();
    }

    /** The same things, however they lie in stacks. */
    private static void assertSame(String what, List<ItemStack> got, List<ItemStack> wanted) {
        for (List<ItemStack> list : List.of(got, wanted)) {
            for (ItemStack stack : list) {
                if (count(got, stack) != count(wanted, stack)) {
                    throw new GameTestAssertException(what + ": " + stack.getItem() + " came to " + count(got, stack)
                            + " and should be " + count(wanted, stack) + "; got " + got + ", wanted " + wanted);
                }
            }
        }
    }

    /** A neighbour of another mod throws as it hears that the machine is gone: what the machine held was in no hand then and in no world. */
    @GameTest(template = ARENA)
    public static void whatAMachineHeldIsThereWhenANeighbourThrows(GameTestHelper helper) {
        List<ItemStack> held = stand(helper, ModBlocks.BLOCK_SHIFTER.get());
        List<ItemStack> left = takenDownBesideOneThatThrows(helper);
        List<ItemStack> itself = left.stream().filter(stack -> stack.is(ModBlocks.BLOCK_SHIFTER.get().asItem())).toList();
        helper.assertValueEqual(itself.stream().mapToInt(ItemStack::getCount).sum(), 1, "Block Shifters there after a neighbour threw");
        left.removeAll(itself);
        assertSame("the floor and the player after a neighbour threw", left, held);
        helper.succeed();
    }

    private static final class NoDrops extends BlockShifterBlockEntity {
        private NoDrops(BlockPos pos, BlockState state) {
            super(pos, state);
        }

        @Override
        public List<FluidStack> fluidsLeavingWithTheBlock() {
            throw new GameTestAssertException("somebody who throws at the drops, as the test wants it");
        }
    }

    /** Another mod has its say about what a block drops: where it throws there, the machine came off the world and was nowhere. */
    @GameTest(template = ARENA)
    public static void aMachineIsThereWhenSomebodyThrowsAtItsDrops(GameTestHelper helper) {
        List<ItemStack> held = stand(helper, ModBlocks.BLOCK_SHIFTER.get());
        BesideOneThatThrowsTests.swap(helper, SPOT, NoDrops::new);
        ServerPlayer player = wrenchInHand(helper);
        player.setGameMode(GameType.SURVIVAL);
        boolean threw = Thrown.by(helper, () -> LogicPadTests.rightClick(helper, player, SPOT, true));
        helper.assertTrue(threw && helper.getBlockState(SPOT).isAir(), "the rig: somebody throws once the machine is off the world");
        List<ItemStack> left = floor(helper);
        left.addAll(carried(player));
        held.add(ModBlocks.BLOCK_SHIFTER.toStack());
        assertSame("the floor and the player after somebody threw at the drops", left, held);
        helper.succeed();
    }

    /** As a Refinery with a batch in hand whose drops another mod throws at: that comes before the fluid is put on the item. */
    private static final class NoDropsAtFirst extends BlockShifterBlockEntity {
        private boolean threw;

        private NoDropsAtFirst(BlockPos pos, BlockState state) {
            super(pos, state);
        }

        @Override
        public List<FluidStack> fluidsLeavingWithTheBlock() {
            if (!threw) {
                threw = true;
                throw new GameTestAssertException("somebody who throws at the drops, as the test wants it");
            }
            return List.of(new FluidStack(Fluids.WATER, 1_250));
        }
    }

    /** The fluid no hatch had room for goes with the item of the block, also where that item is made since somebody threw. */
    @GameTest(template = ARENA)
    public static void theFluidOfABatchIsOnTheItemWhenSomebodyThrowsAtTheDrops(GameTestHelper helper) {
        List<ItemStack> held = stand(helper, ModBlocks.BLOCK_SHIFTER.get());
        BesideOneThatThrowsTests.swap(helper, SPOT, NoDropsAtFirst::new);
        ServerPlayer player = wrenchInHand(helper);
        player.setGameMode(GameType.SURVIVAL);
        helper.assertTrue(Thrown.by(helper, () -> LogicPadTests.rightClick(helper, player, SPOT, true)), "the rig: somebody throws at the drops");
        List<ItemStack> left = floor(helper);
        left.addAll(carried(player));
        ItemStack itself = ModBlocks.BLOCK_SHIFTER.toStack();
        itself.set(ModDataComponents.FLUIDS.get(), List.of(SimpleFluidContent.copyOf(new FluidStack(Fluids.WATER, 1_250))));
        held.add(itself);
        assertSame("the floor and the player after somebody threw at the drops of a block with 1,250 mB in hand", left, held);
        helper.succeed();
    }

    /** A neighbour throws as it hears that a machine turned: it has turned, and a pipe at its side sees the side that is there now. */
    @GameTest(template = ARENA)
    public static void aTurnTakesTheSidesRoundWhenANeighbourThrows(GameTestHelper helper) {
        ServerPlayer player = wrenchInHand(helper);
        helper.setBlock(SPOT, ModBlocks.CORROSION_CELL.get().defaultBlockState().setValue(MachineBlock.FACING, Direction.NORTH));
        MachineBlockEntity cell = helper.getBlockEntity(SPOT);
        cell.sideConfig().setAll(TransferKind.ITEM, IoMode.DISABLED);
        cell.sideConfig().set(TransferKind.ITEM, RelativeSide.LEFT, IoMode.INPUT);
        cell.invalidateCapabilities();
        BlockPos at = helper.absolutePos(SPOT);
        Map<Direction, BlockCapabilityCache<IItemHandler, Direction>> pipes = new EnumMap<>(Direction.class);
        for (Direction side : Direction.values()) {
            pipes.put(side, BlockCapabilityCache.create(Capabilities.ItemHandler.BLOCK, helper.getLevel(), at, side));
        }
        helper.assertValueEqual(taking(pipes), List.of(RelativeSide.LEFT.toDirection(Direction.NORTH)), "the rig: the sides that take an item before the turn");
        Consumer<BlockEvent.NeighborNotifyEvent> broken = event -> {
            if (event.getPos().equals(at)) {
                throw new GameTestAssertException("a neighbour that throws, as the test wants it");
            }
        };
        boolean threw = false;
        NeoForge.EVENT_BUS.addListener(broken);
        try {
            threw = Thrown.by(helper, () -> LogicPadTests.rightClick(helper, player, SPOT, false));
        } finally {
            NeoForge.EVENT_BUS.unregister(broken);
        }
        Direction front = helper.getBlockState(SPOT).getValue(MachineBlock.FACING);
        helper.assertTrue(threw && front == Direction.EAST, "the rig: the neighbour throws and the front is " + front);
        helper.assertValueEqual(taking(pipes), List.of(RelativeSide.LEFT.toDirection(front)), "the sides that take an item once a neighbour threw at the turn");
        helper.succeed();
    }

    /** The same for a block whose fluid is on its own item and nowhere else. */
    @GameTest(template = ARENA)
    public static void aTanksFluidIsThereWhenANeighbourThrows(GameTestHelper helper) {
        ItemStack tank = new ItemStack(ModBlocks.STRATUM_TANK.get());
        tank.set(ModDataComponents.FLUID_LAYERS.get(), List.of(new FluidLayer(new FluidStack(Fluids.LAVA, 1), 5_000)));
        helper.setBlock(SPOT, ModBlocks.STRATUM_TANK.get());
        helper.getBlockEntity(SPOT).applyComponentsFromItemStack(tank);
        List<ItemStack> left = takenDownBesideOneThatThrows(helper);
        helper.assertTrue(left.size() == 1 && ItemStack.matches(left.getFirst(), tank), "a tank with 5,000 mB of lava came to " + left + " after a neighbour threw");
        helper.succeed();
    }

    /** What is on the floor and in the bag of a player whose wrench took the machine down while a neighbour threw. */
    private static List<ItemStack> takenDownBesideOneThatThrows(GameTestHelper helper) {
        ServerPlayer player = wrenchInHand(helper);
        player.setGameMode(GameType.SURVIVAL);
        BlockPos at = helper.absolutePos(SPOT);
        Consumer<BlockEvent.NeighborNotifyEvent> broken = event -> {
            if (event.getPos().equals(at) && event.getLevel().getBlockState(at).isAir()) {
                throw new GameTestAssertException("a neighbour that throws, as the test wants it");
            }
        };
        boolean threw = false;
        NeoForge.EVENT_BUS.addListener(broken);
        try {
            threw = Thrown.by(helper, () -> LogicPadTests.rightClick(helper, player, SPOT, true));
        } finally {
            NeoForge.EVENT_BUS.unregister(broken);
        }
        helper.assertTrue(threw, "the rig: the neighbour throws");
        List<ItemStack> left = floor(helper);
        left.addAll(carried(player));
        return left;
    }
}
