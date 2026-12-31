package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.gametest.ForeignInventories.Battery;
import dev.symo.actualgenerators.gametest.ForeignInventories.DeepSlots;
import dev.symo.actualgenerators.gametest.ForeignInventories.Flasks;
import dev.symo.actualgenerators.gametest.ForeignInventories.Pooled;
import dev.symo.actualgenerators.gametest.ForeignInventories.Tanks;
import dev.symo.actualgenerators.item.FilterItem;
import dev.symo.actualgenerators.logistics.Distribution;
import dev.symo.actualgenerators.logistics.FilterContents;
import dev.symo.actualgenerators.logistics.FilterTerms;
import dev.symo.actualgenerators.logistics.LinkTransfer;
import dev.symo.actualgenerators.logistics.LogicPadBlockEntity;
import dev.symo.actualgenerators.logistics.PadAction;
import dev.symo.actualgenerators.logistics.PadChannel;
import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.logistics.SlotList;
import dev.symo.actualgenerators.machine.MachineBlockEntity;
import dev.symo.actualgenerators.machine.MachineTier;
import dev.symo.actualgenerators.machine.RedstoneMode;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModItems;
import com.mojang.logging.LogUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.Container;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.slf4j.Logger;

import java.util.List;

import static dev.symo.actualgenerators.gametest.LogicPadTests.ITEMS;
import static dev.symo.actualgenerators.gametest.LogicPadTests.NEAR;
import static dev.symo.actualgenerators.gametest.LogicPadTests.NEAR_PAD;
import static dev.symo.actualgenerators.gametest.LogicPadTests.SOURCE;
import static dev.symo.actualgenerators.gametest.LogicPadTests.SOURCE_PAD;
import static dev.symo.actualgenerators.gametest.LogicPadTests.face;
import static dev.symo.actualgenerators.gametest.LogicPadTests.items;
import static dev.symo.actualgenerators.gametest.LogicPadTests.linkAll;
import static dev.symo.actualgenerators.gametest.LogicPadTests.manager;

/**
 * The pads against inventories that are not vanilla's: what a pack's storage and machine mods
 * put behind a face. What matters: nothing a pad carries is ever destroyed, whatever the block at
 * either end promises and then does; a send is the pad's Amount whether the goods lie in thirty
 * slots or in one deep one; a receiving pad takes all a send carries; a filter finds its
 * fluid behind another tank; and Keep still counts when a slot holds more than an int.
 *
 * <p>The stand-ins are {@link ForeignInventories}; the real mods are run against the same rigs
 * in the compat run.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class ForeignInventoryTests {
    private static final String PLATFORM = "platform";
    private static final Logger LOGGER = LogUtils.getLogger();
    /** What a top-tier item pad carries in one send, and what an untiered one does. */
    private static final int SEND = (int) MachineTier.ULTIMATE.linkAmount(TransferKind.ITEM);

    private ForeignInventoryTests() {
    }

    /**
     * A machine's output face into a store that is nearly full and answers for the whole of
     * itself on every slot. The ten it has room for go in and the rest never leaves the machine:
     * summed slot by slot the store "had room" for thirty, the twenty it then refused could not
     * go back into a face that only gives, and they were gone.
     */
    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void aStoreThatHasRoomOnEverySlotCostsNoItems(GameTestHelper helper) {
        DeepSlots output = behindAPad(helper, SOURCE, new DeepSlots(1, 64, true).with(0, new ItemStack(Items.TUFF), 64));
        output.givesOnly = true;
        Pooled store = behindAPad(helper, NEAR, new Pooled(3, 10));
        helper.startSequence()
                .thenExecute(() -> send(helper, TransferKind.ITEM))
                .thenIdle(40)
                .thenExecute(() -> {
                    helper.assertValueEqual(store.count(), 10, "the store takes the ten it has room for");
                    helper.assertValueEqual(output.total(), 54L, "and every other item is still in the machine");
                    helper.assertValueEqual(onTheFloor(helper, Items.TUFF), 0, "none of it on the floor");
                })
                .thenSucceed();
    }

    /**
     * The last resort: a block that says yes and then takes nothing, fed from a face that takes
     * nothing back. Neither end will hold the items, so they lie at the sending pad; they are
     * never nowhere.
     */
    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void aBrokenPromiseLeavesTheItemsOnTheFloorNotNowhere(GameTestHelper helper) {
        DeepSlots output = behindAPad(helper, SOURCE, new DeepSlots(1, 64, true).with(0, new ItemStack(Items.CRYING_OBSIDIAN), 64));
        output.givesOnly = true;
        DeepSlots liar = behindAPad(helper, NEAR, new DeepSlots(1, 1_000, true));
        liar.breaksItsPromise = true;
        helper.startSequence()
                .thenExecute(() -> send(helper, TransferKind.ITEM))
                .thenIdle(15)
                .thenExecute(() -> {
                    int dropped = onTheFloor(helper, Items.CRYING_OBSIDIAN);
                    helper.assertValueEqual(liar.total(), 0L, "the block took nothing, as it does");
                    helper.assertTrue(dropped > 0, "what it promised to take and did not lies at the sending pad");
                    helper.assertValueEqual(output.total() + dropped, 64L, "and with what is still in the machine that is all of it");
                })
                .thenSucceed();
    }

    /**
     * One deep slot behind a top-tier pad: 2,048 a send, a send every five ticks. A slot that
     * hands out a stack a call was asked once per send and gave sixty-four of them.
     */
    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void aDeepSlotGivesAWholeSendEverySend(GameTestHelper helper) {
        DeepSlots drawer = behindAPad(helper, SOURCE, new DeepSlots(1, 1_000_000, true).with(0, new ItemStack(Items.COBBLESTONE), 100_000));
        DeepSlots bin = behindAPad(helper, NEAR, new DeepSlots(1, 1_000_000, false));
        helper.startSequence()
                .thenExecute(() -> {
                    topTier(helper, SOURCE_PAD);
                    topTier(helper, NEAR_PAD);
                    send(helper, TransferKind.ITEM);
                    helper.assertValueEqual(items(helper, SOURCE_PAD).amount(), SEND, "a top-tier pad sends " + SEND + " at a time");
                    helper.assertValueEqual(items(helper, SOURCE_PAD).delayTicks(), 5, "every five ticks");
                })
                .thenIdle(40)
                .thenExecute(() -> {
                    helper.assertTrue(bin.total() >= 6L * SEND,
                            "forty ticks are eight sends of " + SEND + ", give or take the first few, but only " + bin.total() + " arrived");
                    helper.assertValueEqual(drawer.total() + bin.total(), 100_000L, "and none went missing on the way");
                })
                .thenSucceed();
    }

    /**
     * The other kind of deep slot, which hands out all that was asked for as one oversized stack:
     * it lands in a chest as stacks, a slot never holding more than its sixty-four.
     */
    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void anOversizedStackLandsInAChestAsStacks(GameTestHelper helper) {
        DeepSlots bin = behindAPad(helper, SOURCE, new DeepSlots(1, 1_000_000, false).with(0, new ItemStack(Items.COBBLESTONE), 10_000));
        Container barrel = LogicPadTests.barrel(helper, NEAR);
        helper.startSequence()
                .thenExecute(() -> {
                    topTier(helper, SOURCE_PAD);
                    topTier(helper, NEAR_PAD);
                    send(helper, TransferKind.ITEM);
                })
                .thenIdle(20)
                .thenExecute(() -> {
                    int inBarrel = 0;
                    for (int slot = 0; slot < barrel.getContainerSize(); slot++) {
                        ItemStack stack = barrel.getItem(slot);
                        helper.assertTrue(stack.getCount() <= stack.getMaxStackSize(), "slot " + slot + " holds " + stack.getCount());
                        inBarrel += stack.getCount();
                    }
                    helper.assertValueEqual(inBarrel, barrel.getContainerSize() * 64, "the barrel is full to the last slot");
                    helper.assertValueEqual(bin.total() + inBarrel, 10_000L, "and the rest is still in the bin");
                })
                .thenSucceed();
    }

    /**
     * Only a pad's Out is held to its tier: a receiving pad takes all a send carries, whatever
     * its own tier and whatever its own Amount says. A receiver's Amount capped what one send
     * gave it until 2026-12-19, so an untiered pad on a Crystal Charger took 10,240 FE a tick
     * out of a diamond sender's 8,388,608 and the Tesla Array behind that sender filled up.
     * In and Passthrough have no limit. Here the sender's Amount is eight times the receiver's
     * own, and one send delivers it.
     */
    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void aReceivingPadTakesAllASendCarriesOfItems(GameTestHelper helper) {
        int sent = eightTimesAnUntieredPadsAmount(TransferKind.ITEM);
        Container source = LogicPadTests.barrel(helper, SOURCE);
        for (int left = sent, slot = 0; left > 0; slot++) {
            source.setItem(slot, new ItemStack(Items.COBBLESTONE, Math.min(left, 64)));
            left -= 64;
        }
        LogicPadTests.barrel(helper, NEAR);
        helper.startSequence()
                .thenExecute(() -> oneSendOf(helper, TransferKind.ITEM, sent))
                .thenIdle(30)
                .thenExecute(() -> helper.assertValueEqual(LogicPadTests.count(helper, NEAR, Items.COBBLESTONE), sent,
                        "one send of " + sent + " items into an untiered pad whose own Amount is "
                                + items(helper, NEAR_PAD).amount() + ": only Out is held to its tier, so all of it arrives"))
                .thenSucceed();
    }

    /** The same for a fluid. */
    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void aReceivingPadTakesAllASendCarriesOfAFluid(GameTestHelper helper) {
        int sent = eightTimesAnUntieredPadsAmount(TransferKind.FLUID);
        Tanks source = behindAPad(helper, SOURCE, new Tanks(Integer.MAX_VALUE, new FluidStack(Fluids.WATER, sent)));
        Tanks tank = behindAPad(helper, NEAR, new Tanks(Integer.MAX_VALUE, FluidStack.EMPTY));
        helper.startSequence()
                .thenExecute(() -> oneSendOf(helper, TransferKind.FLUID, sent))
                .thenIdle(30)
                .thenExecute(() -> {
                    helper.assertValueEqual(tank.amountOf(Fluids.WATER), sent,
                            "one send of " + sent + " mB into an untiered pad whose own Amount is "
                                    + face(helper, NEAR_PAD).link(ITEMS, TransferKind.FLUID).amount()
                                    + ": only Out is held to its tier, so all of it arrives");
                    helper.assertValueEqual(source.total(), 0L, "and none of it is left behind");
                })
                .thenSucceed();
    }

    /** The same for energy, into a store that takes any rate. */
    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void aReceivingPadTakesAllASendCarriesOfEnergy(GameTestHelper helper) {
        int sent = eightTimesAnUntieredPadsAmount(TransferKind.ENERGY);
        Battery source = behindAPad(helper, SOURCE, new Battery(sent, sent, Integer.MAX_VALUE));
        Battery cell = behindAPad(helper, NEAR, new Battery(Integer.MAX_VALUE, 0, Integer.MAX_VALUE));
        helper.startSequence()
                .thenExecute(() -> oneSendOf(helper, TransferKind.ENERGY, sent))
                .thenIdle(30)
                .thenExecute(() -> {
                    helper.assertValueEqual(cell.stored(), (long) sent,
                            "one send of " + sent + " FE into an untiered pad whose own Amount is "
                                    + face(helper, NEAR_PAD).link(ITEMS, TransferKind.ENERGY).amount()
                                    + ": only Out is held to its tier, so all of it arrives");
                    helper.assertValueEqual(source.stored(), 0L, "and none of it is left behind");
                })
                .thenSucceed();
    }

    /**
     * A full Surge Bank pushing through a pad into two stores on the channel, one slow and one
     * nearly full, under each of the four spreads in turn: every FE the bank lost is in one of
     * the two. A push is held to no Amount and no tier, so nothing but the stores bounds it, and
     * what they turn down has to stay in the bank.
     */
    @GameTest(template = PLATFORM, timeoutTicks = 400)
    public static void aChargePushedThroughAPadIsAllSomewhereAfterwards(GameTestHelper helper) {
        BlockPos far = new BlockPos(4, 1, 1);
        helper.setBlock(SOURCE, ModBlocks.SURGE_BANK.get());
        MachineBlockEntity bank = (MachineBlockEntity) helper.getBlockEntity(SOURCE);
        LogicPadTests.openEnergy(bank);
        LogicPadTests.pad(helper, SOURCE_PAD, Direction.NORTH);
        Battery slow = behindAPad(helper, NEAR, new Battery(1_000_000_000L, 0, 700));
        Battery small = behindAPad(helper, far, new Battery(3_333, 0, Integer.MAX_VALUE));
        long[] whole = new long[1];
        var sequence = helper.startSequence().thenExecute(() -> {
            linkAll(helper, SOURCE_PAD, NEAR_PAD, far.south());
            face(helper, SOURCE_PAD).link(ITEMS, TransferKind.ENERGY).setPush(true);
            face(helper, NEAR_PAD).link(ITEMS, TransferKind.ENERGY).setRole(true, false);
            face(helper, far.south()).link(ITEMS, TransferKind.ENERGY).setRole(true, false);
            bank.energyStorage().setEnergy(bank.energyStorage().capacity());
            whole[0] = bank.energyStorage().stored();
        });
        for (Distribution spread : Distribution.values()) {
            long[] before = new long[1];
            sequence = sequence
                    .thenExecute(() -> {
                        face(helper, SOURCE_PAD).link(ITEMS, TransferKind.ENERGY).setDistribution(spread);
                        before[0] = slow.stored();
                    })
                    .thenIdle(40)
                    .thenExecute(() -> {
                        helper.assertTrue(slow.stored() > before[0],
                                "the rig: under " + spread + " the bank's push reaches the slow store through the pad");
                        helper.assertValueEqual(bank.energyStorage().stored() + slow.stored() + small.stored(), whole[0],
                                "under " + spread + " every FE the bank held is in the bank or in one of the two stores");
                    });
        }
        sequence.thenExecute(() -> helper.assertValueEqual(small.stored(), 3_333L, "and the small store is full"))
                .thenSucceed();
    }

    /**
     * What is pushed in through a pad's door is counted by nobody: one push of eight times an
     * untiered pad's Amount, through an untiered pad into an untiered pad, is promised whole and
     * taken whole. The rule had no case of its own until the review of 2026-12-20: the push above
     * stays under a pad's Amount on every call, so it would pass with a count on the receiver.
     * Seen red with the receiving pad's Amount put over what a push offers.
     */
    @GameTest(template = PLATFORM)
    public static void aPushIsHeldToNoPadsAmountOfItems(GameTestHelper helper) {
        int pushed = eightTimesAnUntieredPadsAmount(TransferKind.ITEM);
        DeepSlots store = behindAPad(helper, NEAR, new DeepSlots(1, Integer.MAX_VALUE, false));
        PadFace door = doorFor(helper, TransferKind.ITEM);
        String push = aPushOf(helper, TransferKind.ITEM, pushed, "items");
        ItemStack offered = new ItemStack(Items.COBBLESTONE, pushed);
        helper.assertValueEqual(pushed - door.pushItems(offered, true).getCount(), pushed, push + "is promised");
        helper.assertValueEqual(pushed - door.pushItems(offered.copy(), false).getCount(), pushed, push + "is taken");
        helper.assertValueEqual(store.total(), (long) pushed, push + "is in the store");
        helper.succeed();
    }

    /**
     * Two pads on one empty Decorated Pot, which hands each of them a view of its own and shows nothing the two could be known by: a
     * pipe that pushes 128 is promised the one stack the pot takes, and what it was promised is what goes in.
     */
    @GameTest(template = PLATFORM)
    public static void anEmptyBlockBehindTwoPadsIsPromisedOnce(GameTestHelper helper) {
        helper.setBlock(NEAR, Blocks.DECORATED_POT);
        LogicPadTests.pad(helper, NEAR_PAD, Direction.NORTH);
        LogicPadTests.pad(helper, NEAR.above(), Direction.DOWN);
        PadFace door = doorFor(helper, TransferKind.ITEM);
        PadFace second = face(helper, NEAR.above(), Direction.DOWN);
        manager(helper).join(second, door.networkId());
        second.link(ITEMS, TransferKind.ITEM).setRole(true, false);
        helper.assertTrue(second.targetItems() != null && second.targetItems() != face(helper, NEAR_PAD).targetItems(),
                "the rig: the pot is another object to each of its pads");
        ItemStack offered = new ItemStack(Items.COBBLESTONE, 128);
        int promised = 128 - door.pushItems(offered, true).getCount();
        int taken = 128 - door.pushItems(offered.copy(), false).getCount();
        helper.assertValueEqual(taken, 64, "the rig: cobblestone the pot took");
        helper.assertValueEqual(promised, taken, "cobblestone a pipe was promised, of which the pot took " + taken);
        helper.succeed();
    }

    /** The same for a fluid. */
    @GameTest(template = PLATFORM)
    public static void aPushIsHeldToNoPadsAmountOfAFluid(GameTestHelper helper) {
        int pushed = eightTimesAnUntieredPadsAmount(TransferKind.FLUID);
        Tanks tank = behindAPad(helper, NEAR, new Tanks(Integer.MAX_VALUE, FluidStack.EMPTY));
        PadFace door = doorFor(helper, TransferKind.FLUID);
        String push = aPushOf(helper, TransferKind.FLUID, pushed, "mB");
        FluidStack offered = new FluidStack(Fluids.WATER, pushed);
        helper.assertValueEqual(door.pushFluid(offered, IFluidHandler.FluidAction.SIMULATE), pushed, push + "is promised");
        helper.assertValueEqual(door.pushFluid(offered, IFluidHandler.FluidAction.EXECUTE), pushed, push + "is taken");
        helper.assertValueEqual(tank.amountOf(Fluids.WATER), pushed, push + "is in the tank");
        helper.succeed();
    }

    /** The same for energy, into a store that takes any rate. */
    @GameTest(template = PLATFORM)
    public static void aPushIsHeldToNoPadsAmountOfEnergy(GameTestHelper helper) {
        int pushed = eightTimesAnUntieredPadsAmount(TransferKind.ENERGY);
        Battery cell = behindAPad(helper, NEAR, new Battery(Integer.MAX_VALUE, 0, Integer.MAX_VALUE));
        PadFace door = doorFor(helper, TransferKind.ENERGY);
        String push = aPushOf(helper, TransferKind.ENERGY, pushed, "FE");
        helper.assertValueEqual(door.pushEnergy(pushed, true), pushed, push + "is promised");
        helper.assertValueEqual(door.pushEnergy(pushed, false), pushed, push + "is taken");
        helper.assertValueEqual(cell.stored(), (long) pushed, push + "is in the store");
        helper.succeed();
    }

    /**
     * A block with two tanks, water in the first and lava in the second, and a pad told to send
     * lava. A plain drain offers the water, the filter refuses it, and the lava behind it was
     * never asked for.
     */
    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void aFluidFilterFindsItsFluidBehindAnotherTank(GameTestHelper helper) {
        Tanks machine = behindAPad(helper, SOURCE, new Tanks(8_000,
                new FluidStack(Fluids.WATER, 4_000), new FluidStack(Fluids.LAVA, 4_000)));
        Tanks tank = behindAPad(helper, NEAR, new Tanks(8_000, FluidStack.EMPTY));
        helper.startSequence()
                .thenExecute(() -> {
                    send(helper, TransferKind.FLUID);
                    ItemStack filter = ModItems.FILTER.toStack();
                    FilterItem.setContents(filter, FilterContents.EMPTY.add(
                            FilterContents.Entry.ofFluid(new FluidStack(Fluids.LAVA, 1_000))));
                    face(helper, SOURCE_PAD).filterHandler().setStackInSlot(PadFace.filterSlot(ITEMS, TransferKind.FLUID), filter);
                })
                .thenIdle(40)
                .thenExecute(() -> {
                    helper.assertTrue(tank.amountOf(Fluids.LAVA) > 0, "the lava behind the water is sent");
                    helper.assertValueEqual(tank.amountOf(Fluids.WATER), 0, "the water the filter refuses is not");
                    helper.assertValueEqual(machine.amountOf(Fluids.WATER), 4_000, "and stays where it was");
                    helper.assertValueEqual(machine.amountOf(Fluids.LAVA) + tank.amountOf(Fluids.LAVA), 4_000,
                            "with every millibucket of lava at one end or the other");
                })
                .thenSucceed();
    }

    /**
     * A trickle pays. The fluid toll is priced by the bucket, and what a send owes is rounded UP:
     * it was rounded down, so a sender of fifty millibuckets at a time moved them for nothing for
     * ever.
     */
    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void aSendWorthLessThanOneFeOfTollStillPaysOne(GameTestHelper helper) {
        int perBucket = ServerConfig.valueOr(ServerConfig.LINK_FE_PER_BUCKET, 10);
        behindAPad(helper, SOURCE, new Tanks(8_000, new FluidStack(Fluids.WATER, 50)));
        Tanks tank = behindAPad(helper, NEAR, new Tanks(8_000, FluidStack.EMPTY));
        helper.startSequence()
                .thenExecute(() -> {
                    helper.assertTrue(perBucket > 0 && 50L * perBucket < 1_000,
                            "the rig: fifty millibuckets owe less than one FE on this server");
                    send(helper, TransferKind.FLUID);
                    LogicPadTests.injector(helper).energyStorage().setEnergy(1_000);
                })
                .thenWaitUntil(() -> helper.assertValueEqual(tank.amountOf(Fluids.WATER), 50, "the fifty millibuckets arrive"))
                .thenExecute(() -> helper.assertValueEqual(LogicPadTests.injector(helper).energyStorage().stored(), 999L,
                        "and they cost one FE, not nothing"))
                .thenSucceed();
    }

    /**
     * Moving energy is free: what a send carries arrives whole and the injector pays nothing for
     * it. It once paid a cut in permille.
     */
    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void anEnergySendCostsTheInjectorNothing(GameTestHelper helper) {
        behindAPad(helper, SOURCE, new Battery(100_000, 40_000, 100_000));
        Battery cell = behindAPad(helper, NEAR, new Battery(100_000, 0, 100_000));
        helper.startSequence()
                .thenExecute(() -> {
                    send(helper, TransferKind.ENERGY);
                    LogicPadTests.injector(helper).energyStorage().setEnergy(1_000);
                })
                .thenWaitUntil(() -> helper.assertValueEqual(cell.stored(), 40_000L, "the forty thousand FE arrive"))
                .thenExecute(() -> helper.assertValueEqual(LogicPadTests.injector(helper).energyStorage().stored(), 1_000L,
                        "and the injector paid nothing for them"))
                .thenSucceed();
    }

    /**
     * So a network whose injector is flat still carries energy. Items on it still stop
     * ({@code LogicPadTests.aNetworkWithNothingPayingForItMovesNothing}); it is the injector's
     * reach the pads need, not its charge.
     */
    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void aNetworkWithAFlatInjectorStillCarriesEnergy(GameTestHelper helper) {
        behindAPad(helper, SOURCE, new Battery(100_000, 40_000, 100_000));
        Battery cell = behindAPad(helper, NEAR, new Battery(100_000, 0, 100_000));
        helper.startSequence()
                .thenExecute(() -> {
                    send(helper, TransferKind.ENERGY);
                    LogicPadTests.injector(helper).energyStorage().setEnergy(0);
                })
                .thenWaitUntil(() -> helper.assertValueEqual(cell.stored(), 40_000L,
                        "the forty thousand FE arrive with nothing in the injector"))
                .thenSucceed();
    }

    /**
     * Keep is a stock level at both ends for a fluid as it is for items: a receiving pad stops at
     * what it was told to hold, and a sending pad never takes its tank below what it was told to
     * leave there.
     */
    @GameTest(template = PLATFORM, timeoutTicks = 800)
    public static void aFluidKeepHoldsBackAtBothEnds(GameTestHelper helper) {
        Tanks machine = behindAPad(helper, SOURCE, new Tanks(16_000, new FluidStack(Fluids.WATER, 10_000)));
        Tanks tank = behindAPad(helper, NEAR, new Tanks(16_000, FluidStack.EMPTY));
        helper.startSequence()
                .thenExecute(() -> {
                    send(helper, TransferKind.FLUID);
                    face(helper, SOURCE_PAD).link(ITEMS, TransferKind.FLUID).setKeep(PadAction.OUT, 4_000);
                    face(helper, NEAR_PAD).link(ITEMS, TransferKind.FLUID).setKeep(PadAction.IN, 2_000);
                })
                .thenWaitUntil(() -> helper.assertValueEqual(tank.amountOf(Fluids.WATER), 2_000,
                        "the receiving pad fills to the two buckets it keeps"))
                .thenIdle(60)
                .thenExecute(() -> {
                    helper.assertValueEqual(tank.amountOf(Fluids.WATER), 2_000, "and stops there");
                    helper.assertValueEqual(machine.amountOf(Fluids.WATER), 8_000, "the rest still in the sender's tank");
                    face(helper, NEAR_PAD).link(ITEMS, TransferKind.FLUID).setKeep(PadAction.IN, 0);
                })
                .thenWaitUntil(() -> helper.assertValueEqual(machine.amountOf(Fluids.WATER), 4_000,
                        "the sending pad gives down to the four buckets it keeps"))
                .thenIdle(60)
                .thenExecute(() -> {
                    helper.assertValueEqual(machine.amountOf(Fluids.WATER), 4_000, "and leaves those alone");
                    helper.assertValueEqual(tank.amountOf(Fluids.WATER), 6_000, "everything above them arrived");
                })
                .thenSucceed();
    }

    /**
     * A pipe asks the pad first and then sends what it was promised, and most pipes never look at
     * what comes back from the real insert. So the promise is what ONE slot said: a store that
     * answers for the whole of itself on every slot was promised three times over, and the pipe
     * lost the difference.
     */
    @GameTest(template = PLATFORM)
    public static void aPadPromisesAPusherOnlyWhatTheStoreThenTakes(GameTestHelper helper) {
        Pooled store = behindAPad(helper, NEAR, new Pooled(3, 10));
        LogicPadTests.pad(helper, SOURCE_PAD, Direction.NORTH);
        send(helper, TransferKind.ITEM);
        face(helper, SOURCE_PAD).link(ITEMS, TransferKind.ITEM).setRole(false, false);
        face(helper, SOURCE_PAD).link(ITEMS, TransferKind.ITEM).setPush(true);
        PadFace door = face(helper, SOURCE_PAD);

        ItemStack offered = new ItemStack(Items.TUFF, 64);
        int promised = 64 - door.pushItems(offered, true).getCount();
        helper.assertValueEqual(promised, 10, "the store has room for ten, and ten is what the pad promises");
        helper.assertValueEqual(store.count(), 0, "a promise moves nothing");
        helper.assertTrue(door.pushItems(offered.copyWithCount(promised), false).isEmpty(), "and what was promised is taken");
        helper.assertValueEqual(store.count(), 10, "by the store");
        helper.succeed();
    }

    /**
     * One cell behind two pads of the same channel. Each pad asked the cell what it would take and
     * the two answers were added up, for room that is there once.
     */
    @GameTest(template = PLATFORM)
    public static void aBlockBehindTwoPadsIsPromisedOnce(GameTestHelper helper) {
        Battery cell = behindAPad(helper, NEAR, new Battery(1_000, 0, 1_000));
        BlockPos beside = NEAR.east();
        LogicPadTests.pad(helper, beside, Direction.WEST);
        LogicPadTests.pad(helper, SOURCE_PAD, Direction.NORTH);
        send(helper, TransferKind.ENERGY);
        PadFace second = ((LogicPadBlockEntity) helper.getBlockEntity(beside)).face(Direction.WEST);
        LogicPadTests.manager(helper).join(second, face(helper, SOURCE_PAD).networkId());
        second.link(ITEMS, TransferKind.ENERGY).setRole(true, false);
        face(helper, SOURCE_PAD).link(ITEMS, TransferKind.ENERGY).setRole(false, false);
        face(helper, SOURCE_PAD).link(ITEMS, TransferKind.ENERGY).setPush(true);
        PadFace door = face(helper, SOURCE_PAD);

        helper.assertValueEqual(door.pushEnergy(5_000, true), 1_000, "the cell has room for a thousand, whichever pad asks");
        helper.assertValueEqual(door.pushEnergy(5_000, false), 1_000, "and a thousand is what it takes");
        helper.assertValueEqual(cell.stored(), 1_000L, "into the cell");
        helper.succeed();
    }

    /**
     * A real hopper pointed at a pad, not a call that behaves like one: it finds the pad's door
     * by itself, on the side it looks for it, and empties itself through it an item at a time.
     */
    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void aHopperEmptiesItselfThroughAPad(GameTestHelper helper) {
        helper.setBlock(SOURCE, Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, Direction.SOUTH));
        LogicPadTests.pad(helper, SOURCE_PAD, Direction.NORTH);
        LogicPadTests.barrel(helper, NEAR);
        linkAll(helper, SOURCE_PAD, NEAR_PAD);
        PadChannel door = items(helper, SOURCE_PAD);
        door.setRole(false, false);
        door.setPush(true);
        items(helper, NEAR_PAD).setRole(true, false);
        if (!(helper.getBlockEntity(SOURCE) instanceof HopperBlockEntity hopper)) {
            throw new GameTestAssertException("no hopper at " + SOURCE);
        }
        hopper.setItem(0, new ItemStack(Items.COBBLESTONE, 5));
        helper.startSequence()
                .thenIdle(80)
                .thenExecute(() -> {
                    helper.assertValueEqual(LogicPadTests.count(helper, NEAR, Items.COBBLESTONE), 5,
                            "five items, eight ticks apart, are in the barrel at the other end");
                    helper.assertTrue(hopper.isEmpty(), "and the hopper is empty");
                    helper.assertValueEqual(onTheFloor(helper, Items.COBBLESTONE), 0, "none of it on the floor");
                })
                .thenSucceed();
    }

    /**
     * A store keeps one part-filled stack per item, in whatever order the items come. A pad put
     * every item into the first slot with room after the slot that took the LAST item, of any
     * kind, so two items taking turns into one chest started a new stack each time: the
     * showroom's product chest held Flux Crystals in twos and threes over a dozen slots.
     * Seen red on that code: copper in four slots.
     */
    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void aSendTopsUpTheStackTheStoreHasBeforeStartingAnother(GameTestHelper helper) {
        Container source = LogicPadTests.barrel(helper, SOURCE);
        for (int slot = 0; slot < 8; slot++) {
            source.setItem(slot, new ItemStack(slot % 2 == 0 ? Items.COPPER_INGOT : Items.IRON_INGOT, 3));
        }
        Container store = LogicPadTests.barrel(helper, NEAR);
        helper.startSequence()
                .thenExecute(() -> send(helper, TransferKind.ITEM))
                .thenIdle(80)
                .thenExecute(() -> {
                    helper.assertValueEqual(LogicPadTests.count(helper, NEAR, Items.COPPER_INGOT), 12, "all the copper arrived");
                    helper.assertValueEqual(LogicPadTests.count(helper, NEAR, Items.IRON_INGOT), 12, "all the iron arrived");
                    helper.assertValueEqual(slotsHolding(store, Items.COPPER_INGOT), 1, "slots of the store holding copper");
                    helper.assertValueEqual(slotsHolding(store, Items.IRON_INGOT), 1, "slots of the store holding iron");
                })
                .thenSucceed();
    }

    /**
     * The same through a pad's door, as a pipe pushes into it: asked what it may hand over, then
     * handing that. The promise moved the slot hint onto an empty slot and the push followed it.
     * Seen red on that code: copper in four slots.
     */
    @GameTest(template = PLATFORM)
    public static void aPushTopsUpTheStackTheStoreHasBeforeStartingAnother(GameTestHelper helper) {
        Container store = LogicPadTests.barrel(helper, NEAR);
        LogicPadTests.pad(helper, SOURCE_PAD, Direction.NORTH);
        send(helper, TransferKind.ITEM);
        face(helper, SOURCE_PAD).link(ITEMS, TransferKind.ITEM).setRole(false, false);
        face(helper, SOURCE_PAD).link(ITEMS, TransferKind.ITEM).setPush(true);
        PadFace door = face(helper, SOURCE_PAD);
        for (int turn = 0; turn < 8; turn++) {
            ItemStack offered = new ItemStack(turn % 2 == 0 ? Items.COPPER_INGOT : Items.IRON_INGOT, 3);
            int promised = offered.getCount() - door.pushItems(offered, true).getCount();
            helper.assertValueEqual(promised, 3, "a barrel with room is promised all three");
            helper.assertTrue(door.pushItems(offered.copyWithCount(promised), false).isEmpty(), "and takes them");
        }
        helper.assertValueEqual(slotsHolding(store, Items.COPPER_INGOT), 1, "slots of the store holding copper");
        helper.assertValueEqual(slotsHolding(store, Items.IRON_INGOT), 1, "slots of the store holding iron");
        helper.succeed();
    }

    /** Two slots of a billion and a half: the count is three billion, not an int gone negative. */
    @GameTest(template = PLATFORM)
    public static void aKeepCountsPastTwoBillion(GameTestHelper helper) {
        ItemStack cobble = new ItemStack(Items.COBBLESTONE);
        DeepSlots vault = behindAPad(helper, SOURCE, new DeepSlots(2, Integer.MAX_VALUE, false)
                .with(0, cobble, 1_500_000_000L).with(1, cobble, 1_500_000_000L));
        PadChannel link = items(helper, SOURCE_PAD);
        link.setKeep(100);
        helper.assertValueEqual(link.surplusCount(cobble, vault), Integer.MAX_VALUE,
                "a sending pad that keeps a hundred of three billion has all it can carry to give");
        helper.assertValueEqual(link.acceptableCount(cobble, vault), 0,
                "and a receiving pad that keeps a hundred there takes no more");
        helper.succeed();
    }

    /**
     * A store of five thousand slots with its goods in the last one, which is what a send has to
     * walk past. Logged for the report; the bound is only there to catch a walk that got worse by
     * an order of magnitude.
     */
    @GameTest(template = PLATFORM)
    public static void aSendOutOfFiveThousandSlotsStaysCheap(GameTestHelper helper) {
        int slots = 5_000;
        DeepSlots store = behindAPad(helper, SOURCE, new DeepSlots(slots, 64, true));
        behindAPad(helper, NEAR, new DeepSlots(1, Integer.MAX_VALUE, true));
        // No network: the mover is called by hand, and a pad left sending would walk the store for the rest of the run.
        PadChannel sender = items(helper, SOURCE_PAD);
        // Top-tier pads, so neither end's own Amount is the cap on the 32 asked for.
        topTier(helper, SOURCE_PAD);
        topTier(helper, NEAR_PAD);
        List<PadFace> receivers = List.of(face(helper, NEAR_PAD));
        ItemStack cobble = new ItemStack(Items.COBBLESTONE);
        long best = Long.MAX_VALUE;
        for (int round = 0; round < 50; round++) {
            store.with(slots - 1, cobble, 64);
            long started = System.nanoTime();
            int moved = LinkTransfer.moveItems(sender, Distribution.NEAREST_FIRST, store, receivers, ITEMS, 32);
            best = Math.min(best, System.nanoTime() - started);
            helper.assertValueEqual(moved, 32, "a send out of the last slot");
        }
        LOGGER.info("[perf] a send out of a {}-slot store, its goods in the last slot: {} us", slots, best / 1_000);
        helper.assertTrue(best < 2_000_000, "one send walked " + slots + " slots in " + best / 1_000 + " us");
        helper.succeed();
    }

    /**
     * A store that will not take an item is asked about it once in a send, not once for every
     * slot of the source that holds it. The pipe benchmark's backed-up row found it
     * ({@code knowledge/pipe-benchmark.md}): fifty senders behind 250 full barrels asked nine
     * million slots a pass, a hundred milliseconds in one tick, every two seconds. The source
     * here is a mixed chest, cobblestone and dirt slot about, so the answer has to be kept per
     * item and not only for the slot before. What the store refused is THOSE items and no
     * other: the iron in the source's last slot is still offered, and the one slot with room
     * for it takes it.
     */
    @GameTest(template = PLATFORM)
    public static void aFullStoreIsAskedOnceASendNotOnceASourceSlot(GameTestHelper helper) {
        int stacks = 20;
        int slots = 27;
        ItemStack cobble = new ItemStack(Items.COBBLESTONE);
        ItemStack dirt = new ItemStack(Items.DIRT);
        ItemStack iron = new ItemStack(Items.IRON_INGOT);
        DeepSlots source = behindAPad(helper, SOURCE, new DeepSlots(stacks + 1, 64, true));
        for (int slot = 0; slot < stacks; slot++) {
            source.with(slot, slot % 2 == 0 ? cobble : dirt, 64);
        }
        source.with(stacks, iron, 64);
        DeepSlots full = behindAPad(helper, NEAR, new DeepSlots(slots, 64, true));
        for (int slot = 0; slot < slots - 1; slot++) {
            full.with(slot, slot % 2 == 0 ? cobble : dirt, 64);
        }
        full.with(slots - 1, iron, 1);
        // No network: the mover is called by hand, as one send of the source pad.
        PadChannel sender = items(helper, SOURCE_PAD);
        // Top-tier pads, so neither end's own Amount is the cap on the 32 asked for.
        topTier(helper, SOURCE_PAD);
        topTier(helper, NEAR_PAD);
        List<PadFace> receivers = List.of(face(helper, NEAR_PAD));
        int moved = LinkTransfer.moveItems(sender, Distribution.NEAREST_FIRST, source, receivers, ITEMS, 32);
        helper.assertValueEqual(moved, 32, "the iron behind twenty stacks it has no room for still goes");
        helper.assertValueEqual(full.total(), (slots - 1) * 64L + 33, "into the one slot that had room for it");
        helper.assertValueEqual(source.total(), stacks * 64L + 32, "and nothing else left the source");
        // Once through its slots for cobblestone, once for dirt, once for iron, and the one insert that was real.
        int once = 3 * slots + 1;
        helper.assertTrue(full.asked <= once, "a full store of " + slots + " slots was asked " + full.asked
                + " times in one send of three items; once through its slots for each is " + once);
        helper.succeed();
    }

    /**
     * A full store is asked about an item once in a pass and not once for every pad that sends it: fifty senders behind 250
     * full barrels asked each of them fifty times in the tick they all looked again ({@code knowledge/pipe-benchmark.md}).
     * The next pass asks it again, and what it has room for by then arrives.
     */
    @GameTest(template = PLATFORM)
    public static void aFullStoreIsAskedOnceAPassNotOnceASender(GameTestHelper helper) {
        int slots = 27;
        ItemStack cobble = new ItemStack(Items.COBBLESTONE);
        DeepSlots full = behindAPad(helper, NEAR, new DeepSlots(slots, 64, true));
        for (int slot = 0; slot < slots; slot++) {
            full.with(slot, cobble, 64);
        }
        List<BlockPos> sources = List.of(SOURCE, NEAR.east(), NEAR.east(2));
        for (BlockPos source : sources) {
            behindAPad(helper, source, new DeepSlots(1, 64, true).with(0, cobble, 64));
        }
        linkAll(helper, SOURCE_PAD, NEAR_PAD, NEAR_PAD.east(), NEAR_PAD.east(2));
        items(helper, NEAR_PAD).setRole(true, false);
        for (BlockPos source : sources) {
            PadChannel out = items(helper, source.south());
            out.setRole(false, true);
            out.setRedstoneMode(PadAction.OUT, RedstoneMode.ALWAYS);
        }
        long time = helper.getLevel().getGameTime();
        full.asked = 0;
        helper.assertTrue(!manager(helper).passNow(face(helper, SOURCE_PAD).networkId(), time), "the rig: a full store takes nothing");
        helper.assertTrue(full.asked == slots, "a full store of " + slots + " slots was asked " + full.asked + " times in one pass of "
                + sources.size() + " senders with the same item; once through its slots is " + slots);

        full.with(0, cobble, 0);
        manager(helper).passNow(face(helper, SOURCE_PAD).networkId(), time + 1_000);
        int sent = sources.size() * items(helper, SOURCE_PAD).amount();
        helper.assertValueEqual(full.total(), (slots - 1) * 64L + sent, "what is in the store after the next pass, with room for a stack:"
                + " it is asked again and every sender's " + items(helper, SOURCE_PAD).amount() + " arrive");
        helper.succeed();
    }

    /**
     * What a store refused counts only until something moves: a pad takes a stack out of a full store, and the next sender
     * of the same pass that has the refused item is served, whatever other stores have refused it since.
     */
    @GameTest(template = PLATFORM)
    public static void aStoreThatGotRoomWithinThePassIsAskedAgain(GameTestHelper helper) {
        ItemStack cobble = new ItemStack(Items.COBBLESTONE);
        DeepSlots source = behindAPad(helper, SOURCE, new DeepSlots(1, 64, true).with(0, cobble, 64));
        DeepSlots full = behindAPad(helper, NEAR, new DeepSlots(2, 64, true).with(0, cobble, 64).with(1, cobble, 64));
        DeepSlots elsewhere = behindAPad(helper, NEAR.east(), new DeepSlots(1, 64, true));
        topTier(helper, SOURCE_PAD);
        topTier(helper, NEAR_PAD);
        LinkTransfer.PassRefusals pass = new LinkTransfer.PassRefusals();
        List<PadFace> toTheFull = List.of(face(helper, NEAR_PAD));
        helper.assertValueEqual(send(helper, SOURCE_PAD, source, toTheFull, 64, pass), 0, "the rig: a full store takes nothing");
        helper.assertValueEqual(send(helper, NEAR_PAD, full, List.of(face(helper, NEAR_PAD.east())), 64, pass), 64,
                "the rig: a stack leaves the full store");
        helper.assertValueEqual(send(helper, SOURCE_PAD, source, List.of(face(helper, NEAR_PAD.east())), 64, pass), 0,
                "the rig: that stack fills the third store, which refuses the next");
        helper.assertValueEqual(elsewhere.total(), 64L, "the rig: and holds that one stack");
        helper.assertValueEqual(send(helper, SOURCE_PAD, source, toTheFull, 64, pass), 64,
                "a store that got room for a stack within the pass is asked again, so what arrives of the 64 it refused before");
        helper.succeed();
    }

    /**
     * What a store refused says nothing about another count of the same item: one takes nothing under sixteen, one takes a
     * single thing at a time and nothing of an offer of more.
     */
    @GameTest(template = PLATFORM)
    public static void aStoreIsAskedAgainAboutAnotherCount(GameTestHelper helper) {
        ItemStack cobble = new ItemStack(Items.COBBLESTONE);
        DeepSlots source = behindAPad(helper, SOURCE, new DeepSlots(1, 64, true).with(0, cobble, 64));
        DeepSlots bulk = behindAPad(helper, NEAR, new DeepSlots(1, 64, true));
        bulk.takesAtLeast = 16;
        DeepSlots single = behindAPad(helper, NEAR.east(), new DeepSlots(1, 64, true));
        single.takesAtMost = 1;
        topTier(helper, SOURCE_PAD);
        LinkTransfer.PassRefusals pass = new LinkTransfer.PassRefusals();
        List<PadFace> toBulk = List.of(face(helper, NEAR_PAD));
        for (int sender = 0; sender < 2; sender++) {
            helper.assertValueEqual(send(helper, SOURCE_PAD, source, toBulk, 8, pass), 0, "the rig: 8 are too few for the store");
        }
        helper.assertValueEqual(bulk.asked, 1, "the rig: how often it was asked about the same 8 in one pass");
        helper.assertValueEqual(send(helper, SOURCE_PAD, source, toBulk, 32, pass), 32,
                "a store that takes 16 and more refused 8 and is asked about 32, so what arrives");

        List<PadFace> toSingle = List.of(face(helper, NEAR_PAD.east()));
        helper.assertValueEqual(send(helper, SOURCE_PAD, source, toSingle, 32, pass), 0, "the rig: 32 are too many for the store");
        helper.assertValueEqual(send(helper, SOURCE_PAD, source, toSingle, 1, pass), 1,
                "a store that takes one at a time refused 32 and is asked about 1, so what arrives");
        helper.succeed();
    }

    /** One send of a pass, called by hand. */
    private static int send(GameTestHelper helper, BlockPos pad, DeepSlots source, List<PadFace> receivers, int count,
                            LinkTransfer.PassRefusals pass) {
        return LinkTransfer.moveItems(items(helper, pad), Distribution.NEAREST_FIRST, source, receivers, ITEMS, count, pass, null);
    }

    /**
     * A pad that keeps a stock counts its block once a send, every item at once, sending or
     * receiving. It counted the whole block afresh for every source slot it looked at, so a
     * drawer controller's thousand slots were a million slot reads a send (review, 2026-12-12).
     */
    @GameTest(template = PLATFORM)
    public static void aPadThatKeepsAStockCountsItsBlockOnceASend(GameTestHelper helper) {
        int slots = 100;
        DeepSlots source = behindAPad(helper, SOURCE, new DeepSlots(slots, 64, true));
        for (int slot = 0; slot < slots; slot++) {
            source.with(slot, new ItemStack(Items.COBBLESTONE), 64);
        }
        DeepSlots target = behindAPad(helper, NEAR, new DeepSlots(slots, 64, true));
        topTier(helper, SOURCE_PAD);
        topTier(helper, NEAR_PAD);
        PadChannel sender = items(helper, SOURCE_PAD);
        List<PadFace> receivers = List.of(face(helper, NEAR_PAD));

        sender.setKeep(PadAction.OUT, slots * 64L);
        int moved = LinkTransfer.moveItems(sender, Distribution.NEAREST_FIRST, source, receivers, ITEMS, 64);
        helper.assertValueEqual(moved, 0, "a store at its Keep sends nothing");
        helper.assertTrue(source.looked <= slots, "a sending store of " + slots + " slots was looked at "
                + source.looked + " times in one send; once through is " + slots);

        // Twenty kinds offered to a receiver that already holds its Keep of each.
        sender.setKeep(PadAction.OUT, 0);
        List<Item> kinds = BuiltInRegistries.ITEM.stream().filter(item -> item != Items.AIR).limit(20).toList();
        DeepSlots offered = new DeepSlots(kinds.size(), 64, true);
        for (int kind = 0; kind < kinds.size(); kind++) {
            offered.with(kind, new ItemStack(kinds.get(kind)), 64);
            target.with(kind, new ItemStack(kinds.get(kind)), 1);
        }
        items(helper, NEAR_PAD).setKeep(PadAction.IN, 1);
        target.looked = 0;
        moved = LinkTransfer.moveItems(sender, Distribution.NEAREST_FIRST, offered, receivers, ITEMS, 64);
        helper.assertValueEqual(moved, 0, "a receiver holding its Keep of every kind takes none");
        helper.assertTrue(target.looked <= slots, "a receiving store of " + slots + " slots was looked at "
                + target.looked + " times in one send of " + kinds.size() + " kinds; once through is " + slots);
        helper.succeed();
    }

    /**
     * A block that hands out another inventory when its state changes and tells the world only by
     * the block update that change sends, never by {@code invalidateCapabilities}: Dank Storage's
     * dock hands out nothing until a dank is put in, and the dank's store once it is. A pad that
     * read the block before keeps what it read for as long as nothing invalidates it, so a dank
     * docked under a pad that was already there took nothing. A block update at the block behind
     * a pad makes the pad ask again: the send arrives, and once the block offers nothing again,
     * nothing more goes into the store it handed out before.
     */
    @GameTest(template = PLATFORM, timeoutTicks = 300)
    public static void aBlockThatOffersAnotherStoreAfterABlockUpdateIsAskedAgain(GameTestHelper helper) {
        Container source = LogicPadTests.barrel(helper, SOURCE);
        for (int slot = 0; slot < 3; slot++) {
            source.setItem(slot, new ItemStack(Items.COBBLESTONE, 64));
        }
        behindAPad(helper, NEAR, new DeepSlots(0, 64, false));
        DeepSlots dank = new DeepSlots(4, 1_000_000, false);
        helper.startSequence()
                .thenExecute(() -> {
                    topTier(helper, SOURCE_PAD);
                    topTier(helper, NEAR_PAD);
                    send(helper, TransferKind.ITEM);
                })
                .thenIdle(10)
                .thenExecute(() -> {
                    helper.assertValueEqual(LogicPadTests.count(helper, SOURCE, Items.COBBLESTONE), 192,
                            "the rig: nothing goes into a block that offers no slots");
                    ForeignInventories.swapQuietly(helper, NEAR, dank);
                })
                .thenIdle(30)
                .thenExecute(() -> {
                    helper.assertValueEqual(dank.total(), 192L,
                            "a pad asks again after a block update at its block: all of it is in the store the block offers now");
                    source.setItem(0, new ItemStack(Items.COBBLESTONE, 64));
                    ForeignInventories.swapQuietly(helper, NEAR, new DeepSlots(0, 64, false));
                })
                .thenIdle(30)
                .thenExecute(() -> {
                    helper.assertValueEqual(dank.total(), 192L,
                            "and once the block offers nothing again, nothing more goes into the store it offered before");
                    helper.assertValueEqual(LogicPadTests.count(helper, SOURCE, Items.COBBLESTONE), 64,
                            "the sixty-four stay where they are");
                })
                .thenSucceed();
    }

    /**
     * The same at every machine that goes out itself and at every kind of hatch: a Dank Storage dock beside a crusher that had
     * looked at it while it was empty got nothing, and one whose dank was taken out went on being filled (2026-12-30).
     */
    @GameTest(template = "field", timeoutTicks = 300)
    public static void aNeighbourThatOffersAnotherStoreIsAskedAgainByEveryDoor(GameTestHelper helper) {
        Runnable[] hatches = new Runnable[1];
        helper.startSequence()
                .thenExecute(() -> SideSettingTests.everyMachineAsksItsNeighbourAgain(helper))
                .thenExecuteAfter(1, () -> hatches[0] = SideSettingTests.everyHatchAsksItsNeighbourAgain(helper))
                .thenExecuteAfter(5, () -> hatches[0].run())
                .thenSucceed();
    }

    // ------------------------------------------------------------------ helpers

    private static int slotsHolding(Container container, Item item) {
        int slots = 0;
        for (int slot = 0; slot < container.getContainerSize(); slot++) {
            if (container.getItem(slot).is(item)) {
                slots++;
            }
        }
        return slots;
    }

    /** The stand-in at {@code pos} with this handler behind it and a pad on its south face, as every pad rig is laid. */
    static <T> T behindAPad(GameTestHelper helper, BlockPos pos, T handler) {
        ForeignInventories.install(helper, pos, handler);
        LogicPadTests.pad(helper, pos.south(), Direction.NORTH);
        return handler;
    }

    /** One network, paid for, its first channel carrying this kind from the source pad to the near one. */
    static void send(GameTestHelper helper, TransferKind kind) {
        linkAll(helper, SOURCE_PAD, NEAR_PAD);
        face(helper, SOURCE_PAD).link(ITEMS, kind).setRole(false, true);
        face(helper, SOURCE_PAD).link(ITEMS, kind).setRedstoneMode(PadAction.OUT, RedstoneMode.ALWAYS);
        face(helper, NEAR_PAD).link(ITEMS, kind).setRole(true, false);
    }

    private static int eightTimesAnUntieredPadsAmount(TransferKind kind) {
        return 8 * (int) MachineTier.NONE.linkAmount(kind);
    }

    /** The usual pair, both untiered, the source pad a door for pushes of this kind and nothing else. */
    static PadFace doorFor(GameTestHelper helper, TransferKind kind) {
        LogicPadTests.pad(helper, SOURCE_PAD, Direction.NORTH);
        send(helper, kind);
        PadChannel link = face(helper, SOURCE_PAD).link(ITEMS, kind);
        link.setRole(false, false);
        link.setPush(true);
        helper.assertValueEqual(face(helper, NEAR_PAD).link(ITEMS, kind).amount() * 8,
                eightTimesAnUntieredPadsAmount(kind), "the rig: the push is eight times the receiving pad's own Amount");
        return face(helper, SOURCE_PAD);
    }

    private static String aPushOf(GameTestHelper helper, TransferKind kind, int pushed, String unit) {
        return "one push of " + pushed + " " + unit + " through a pad's door into an untiered pad whose own Amount is "
                + face(helper, NEAR_PAD).link(ITEMS, kind).amount() + ": a push is held to no Amount, so all of it ";
    }

    /**
     * The usual pair with a top-tier sender and an untiered receiver: the sender's Amount is
     * {@code sent}, eight times the receiver's own, and its next send is long after the first.
     */
    private static void oneSendOf(GameTestHelper helper, TransferKind kind, int sent) {
        topTier(helper, SOURCE_PAD);
        send(helper, kind);
        PadChannel out = face(helper, SOURCE_PAD).link(ITEMS, kind);
        out.setDelay(100);
        out.setAmount(sent);
        helper.assertValueEqual(out.amount(), sent, "the rig: a top-tier pad can send " + sent + " at a time");
        helper.assertValueEqual(face(helper, NEAR_PAD).link(ITEMS, kind).amount() * 8, sent,
                "the rig: and that is eight times the untiered receiver's own Amount");
    }

    /** The top tier, ultimate: an item pad sends 2,048 every five ticks. */
    static void topTier(GameTestHelper helper, BlockPos pad) {
        ItemStack left = face(helper, pad).upgradeHandler()
                .insertItem(PadFace.SLOT_TIER, ModItems.ULTIMATE_TIER_UPGRADE.toStack(), false);
        helper.assertTrue(left.isEmpty(), "the tier goes into the pad");
    }

    static int onTheFloor(GameTestHelper helper, Item item) {
        int found = 0;
        for (ItemEntity entity : helper.getEntities(EntityType.ITEM, SOURCE_PAD, 8)) {
            if (entity.getItem().is(item)) {
                found += entity.getItem().getCount();
            }
        }
        return found;
    }

    /**
     * A double chest with a pad on each half is one chest: what it has room for is promised once.
     * Each half answered for the whole of it, and the pusher was told there was room for twice as much.
     */
    @GameTest(template = PLATFORM)
    public static void aDoubleChestBehindTwoPadsIsPromisedOnce(GameTestHelper helper) {
        doubleChest(helper);
        IItemHandler chest = face(helper, NEAR_PAD).targetItems();
        for (int slot = 0; slot < 53; slot++) {
            chest.insertItem(slot, new ItemStack(Items.DIRT, 64), false);
        }
        LogicPadTests.pad(helper, new BlockPos(4, 1, 2), Direction.NORTH);
        PadFace door = face(helper, new BlockPos(4, 1, 2));
        linkAll(helper, SOURCE_PAD, NEAR_PAD, new BlockPos(4, 1, 2));
        items(helper, SOURCE_PAD).setRole(true, false);
        items(helper, NEAR_PAD).setRole(true, false);
        door.link(ITEMS, TransferKind.ITEM).setRole(false, false);
        door.link(ITEMS, TransferKind.ITEM).setPush(true);
        door.link(ITEMS, TransferKind.ITEM).setDistribution(Distribution.EVEN_SPLIT);
        ItemStack offered = new ItemStack(Items.TUFF, 100);
        helper.assertValueEqual(100 - door.pushItems(offered, true).getCount(), 64, "an even split asks the two halves for one slot, and not for one each");
        door.link(ITEMS, TransferKind.ITEM).setDistribution(Distribution.NEAREST_FIRST);
        helper.assertValueEqual(100 - door.pushItems(offered, true).getCount(), 64, "one slot is free, and one slot is promised");
        helper.succeed();
    }

    /** Out on one half of a double chest and In on the other carried the same items round for ever, for a fee. */
    @GameTest(template = PLATFORM)
    public static void aDoubleChestSendsNothingToItself(GameTestHelper helper) {
        doubleChest(helper);
        IItemHandler chest = face(helper, SOURCE_PAD).targetItems();
        chest.insertItem(3, new ItemStack(Items.TUFF, 40), false);
        LogicPadTests.barrel(helper, new BlockPos(4, 1, 1));
        topTier(helper, SOURCE_PAD);
        List<PadFace> itself = List.of(face(helper, NEAR_PAD));
        PadFace other = face(helper, new BlockPos(4, 1, 2));
        helper.assertValueEqual(LinkTransfer.moveItems(items(helper, SOURCE_PAD), Distribution.NEAREST_FIRST, chest, itself, ITEMS, 8), 0,
                "items carried from a chest into itself");
        helper.assertValueEqual(LinkTransfer.moveItems(items(helper, SOURCE_PAD), Distribution.NEAREST_FIRST, chest,
                List.of(face(helper, NEAR_PAD), other), ITEMS, 8), 8, "items carried on to the next receiver");
        helper.assertValueEqual(LogicPadTests.count(helper, new BlockPos(4, 1, 1), Items.TUFF), 8, "in the barrel");
        helper.succeed();
    }

    /** Two pads that keep ten in one barrel keep ten, not ten each; the halves of a double chest the same. */
    @GameTest(template = PLATFORM)
    public static void twoPadsOnOneStoreKeepOneStock(GameTestHelper helper) {
        Container full = LogicPadTests.barrel(helper, new BlockPos(4, 1, 1));
        topTier(helper, new BlockPos(4, 1, 2));
        for (boolean halves : new boolean[]{false, true}) {
            List<PadFace> receivers;
            if (halves) {
                doubleChest(helper);
                receivers = List.of(face(helper, SOURCE_PAD), face(helper, NEAR_PAD));
                receivers.getFirst().targetItems().insertItem(0, new ItemStack(Items.DIRT), false);
            } else {
                LogicPadTests.barrel(helper, NEAR);
                LogicPadTests.pad(helper, NEAR.above(), Direction.DOWN);
                receivers = List.of(face(helper, NEAR_PAD), face(helper, NEAR.above(), Direction.DOWN));
            }
            receivers.forEach(pad -> pad.link(ITEMS, TransferKind.ITEM).setKeep(PadAction.IN, 10));
            full.setItem(0, new ItemStack(Items.TUFF, 64));
            PadFace sender = face(helper, new BlockPos(4, 1, 2));
            int moved = LinkTransfer.moveItems(sender.link(ITEMS, TransferKind.ITEM), Distribution.EVEN_SPLIT, sender.targetItems(), receivers, ITEMS, 12);
            helper.assertValueEqual(moved, 10, (halves ? "the halves of a chest" : "a barrel") + ", two pads that keep ten: items carried");
        }
        helper.succeed();
    }

    /**
     * The same where what the first half is given becomes the first thing the chest shows, in an empty one and in front of what lies
     * in it: by that the halves are known for one chest, and each kept its own ten. Mutation: {@code moveItems} without {@code filled}.
     */
    @GameTest(template = PLATFORM)
    public static void twoPadsOnADoubleChestThatFillsFromTheFrontKeepOneStock(GameTestHelper helper) {
        BlockPos from = new BlockPos(4, 1, 1);
        Container full = LogicPadTests.barrel(helper, from);
        topTier(helper, from.south());
        PadFace sender = face(helper, from.south());
        for (boolean empty : new boolean[]{true, false}) {
            helper.setBlock(SOURCE, Blocks.AIR);
            helper.setBlock(NEAR, Blocks.AIR);
            doubleChest(helper);
            List<PadFace> receivers = List.of(face(helper, SOURCE_PAD), face(helper, NEAR_PAD));
            if (!empty) {
                receivers.getFirst().targetItems().insertItem(20, new ItemStack(Items.DIRT), false);
            }
            receivers.forEach(pad -> pad.link(ITEMS, TransferKind.ITEM).setKeep(PadAction.IN, 10));
            full.setItem(0, new ItemStack(Items.TUFF, 64));
            int moved = LinkTransfer.moveItems(sender.link(ITEMS, TransferKind.ITEM), Distribution.EVEN_SPLIT, sender.targetItems(), receivers, ITEMS, 12);
            helper.assertValueEqual(moved, 10, "two pads that keep ten on the halves of a chest " + (empty ? "with nothing in it" : "with something further back") + ": items carried");
        }
        helper.succeed();
    }

    /** One chest over {@link LogicPadTests#SOURCE} and {@link LogicPadTests#NEAR}, a pad on each half. */
    private static void doubleChest(GameTestHelper helper) {
        BlockState chest = Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH);
        helper.setBlock(SOURCE, chest.setValue(ChestBlock.TYPE, ChestType.LEFT));
        helper.setBlock(NEAR, chest.setValue(ChestBlock.TYPE, ChestType.RIGHT));
        LogicPadTests.pad(helper, SOURCE_PAD, Direction.NORTH);
        LogicPadTests.pad(helper, NEAR_PAD, Direction.NORTH);
        helper.assertValueEqual(face(helper, SOURCE_PAD).targetItems().getSlots(), 54, "the rig: slots of a double chest");
    }

    /**
     * A furnace shows its input on top and its fuel at the side: what one pad found in the one was taken for what
     * lies in the other, and the pad that keeps ten coal sent more of it at every send (2026-12-26).
     */
    @GameTest(template = PLATFORM)
    public static void twoPadsOnOneFurnaceCountEachItsOwnSlot(GameTestHelper helper) {
        helper.setBlock(NEAR, Blocks.FURNACE);
        LogicPadTests.pad(helper, NEAR.above(), Direction.DOWN);
        LogicPadTests.pad(helper, NEAR_PAD, Direction.NORTH);
        PadFace top = face(helper, NEAR.above(), Direction.DOWN);
        PadFace side = face(helper, NEAR_PAD);
        helper.assertValueEqual(side.targetItems().insertItem(0, new ItemStack(Items.COAL, 10), false).getCount(), 0, "the rig: coal that finds no room");
        List<PadFace> receivers = List.of(top, side);
        receivers.forEach(pad -> pad.link(ITEMS, TransferKind.ITEM).setKeep(PadAction.IN, 10));
        Container full = LogicPadTests.barrel(helper, new BlockPos(4, 1, 1));
        full.setItem(0, new ItemStack(Items.RAW_IRON, 64));
        full.setItem(1, new ItemStack(Items.COAL, 64));
        topTier(helper, new BlockPos(4, 1, 2));
        PadFace sender = face(helper, new BlockPos(4, 1, 2));
        LinkTransfer.moveItems(sender.link(ITEMS, TransferKind.ITEM), Distribution.EVEN_SPLIT, sender.targetItems(), receivers, ITEMS, 12);
        helper.assertValueEqual(top.targetItems().getStackInSlot(0).toString(), "10 minecraft:raw_iron", "on top, where a pad keeps ten");
        helper.assertValueEqual(side.targetItems().getStackInSlot(0).toString(), "10 minecraft:coal", "at the side, where ten lay and a pad keeps ten");
        helper.succeed();
    }

    // ------------------------------------------- a block's own pads: a pad also sends to the chest it is on

    /** A pad on the top of the source block, beside the one on its south side. */
    private static final BlockPos TOP_PAD = SOURCE.above();

    static PadFace topPad(GameTestHelper helper) {
        LogicPadTests.pad(helper, TOP_PAD, Direction.DOWN);
        return face(helper, TOP_PAD, Direction.DOWN);
    }

    /**
     * A machine with its input and its output slot behind every face. Nothing goes into the output from
     * outside; a machine of the lax kind only says so when it is tried, and calls the slot fit for anything.
     */
    private static final class Mill extends ItemStackHandler {
        static final int INPUT = 0;
        static final int OUTPUT = 1;
        private final boolean lax;

        Mill(boolean lax, int made) {
            super(2);
            this.lax = lax;
            setStackInSlot(OUTPUT, new ItemStack(Items.GRAVEL, made));
        }

        String holds() {
            return getStackInSlot(INPUT).getCount() + "/" + getStackInSlot(OUTPUT).getCount();
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return lax || slot == INPUT;
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            return slot == OUTPUT ? stack : super.insertItem(slot, stack, simulate);
        }
    }

    /**
     * What a machine made goes on into its own input, over two pads on it, and what lies in the input stays there:
     * for one that names its output slot, for one that does not, and for both with a full output, which says no to everybody.
     */
    @GameTest(template = PLATFORM)
    public static void aMachinesOutputGoesIntoItsOwnInput(GameTestHelper helper) {
        for (boolean lax : new boolean[]{false, true}) {
            for (int made : new int[]{20, 64}) {
                String rig = (lax ? "a lax machine" : "a strict machine") + " that made " + made;
                Mill mill = behindAPad(helper, SOURCE, new Mill(lax, made));
                List<PadFace> itself = List.of(topPad(helper));
                topTier(helper, SOURCE_PAD);
                for (int sent = 1; sent <= 2; sent++) {
                    int moved = LinkTransfer.moveItems(items(helper, SOURCE_PAD), Distribution.NEAREST_FIRST, mill, itself, ITEMS, 8);
                    helper.assertValueEqual(moved + ": " + mill.holds(), "8: " + 8 * sent + "/" + (made - 8 * sent), rig + ", send " + sent + ": items moved, input/output");
                }
                LinkTransfer.moveItems(items(helper, SOURCE_PAD), Distribution.NEAREST_FIRST, mill, itself, ITEMS, 64);
                int rest = LinkTransfer.moveItems(items(helper, SOURCE_PAD), Distribution.NEAREST_FIRST, mill, itself, ITEMS, 64);
                helper.assertValueEqual(rest + ": " + mill.holds(), "0: " + made + "/0", rig + ", when all of it is in the input");
                helper.setBlock(SOURCE_PAD, Blocks.AIR);
                helper.setBlock(TOP_PAD, Blocks.AIR);
            }
        }
        helper.assertValueEqual(onTheFloor(helper, Items.GRAVEL), 0, "gravel on the floor");
        helper.succeed();
    }

    /** A block that pushes gives something away: it does not get it back through a second pad, and keeps it when nobody else takes it. */
    @GameTest(template = PLATFORM)
    public static void aPushNeverLandsInTheBlockThatPushed(GameTestHelper helper) {
        Mill mill = behindAPad(helper, SOURCE, new Mill(true, 0));
        PadFace own = topPad(helper);
        LogicPadTests.barrel(helper, NEAR);
        send(helper, TransferKind.ITEM);
        manager(helper).join(own, face(helper, SOURCE_PAD).networkId());
        own.link(ITEMS, TransferKind.ITEM).setRole(true, false);
        own.link(ITEMS, TransferKind.ITEM).setPriority(1);
        PadChannel door = items(helper, SOURCE_PAD);
        door.setRole(false, false);
        door.setPush(true);
        ItemStack left = face(helper, SOURCE_PAD).pushItems(new ItemStack(Items.GRAVEL, 8), false);
        helper.assertValueEqual(left.getCount() + " and " + LogicPadTests.count(helper, NEAR, Items.GRAVEL) + " and " + mill.holds(), "0 and 8 and 0/0",
                "left of a push, in the barrel, and in the block that pushed");
        items(helper, NEAR_PAD).setRole(false, false);
        left = face(helper, SOURCE_PAD).pushItems(new ItemStack(Items.GRAVEL, 8), false);
        helper.assertValueEqual(left.getCount() + " and " + mill.holds(), "8 and 0/0", "left of a push nobody else takes, and in the block that pushed");
        helper.succeed();
    }

    /** A chest with a pad on each half is sorted by the slots an In filter names, and then rests. */
    @GameTest(template = PLATFORM)
    public static void aChestIsSortedIntoTheSlotsItsOwnPadNames(GameTestHelper helper) {
        doubleChest(helper);
        topTier(helper, SOURCE_PAD);
        IItemHandler chest = face(helper, SOURCE_PAD).targetItems();
        chest.insertItem(3, new ItemStack(Items.TUFF, 40), false);
        chest.insertItem(5, new ItemStack(Items.TUFF, 10), false);
        chest.insertItem(30, new ItemStack(Items.DIRT, 20), false);
        SystemStoreTests.filter(helper, NEAR_PAD, TransferKind.ITEM, FilterContents.Entry.ofItem(new ItemStack(Items.TUFF))
                .withTerms(FilterTerms.NONE.withSlots(SlotList.parse("5-6"))));
        List<PadFace> itself = List.of(face(helper, NEAR_PAD));
        int moved = 0;
        for (int sends = 0; sends < 8; sends++) {
            moved += LinkTransfer.moveItems(items(helper, SOURCE_PAD), Distribution.NEAREST_FIRST, chest, itself, ITEMS, 8);
        }
        helper.assertValueEqual(moved, 40, "tuff that lay in another slot, moved in eight sends of eight");
        helper.assertValueEqual(chest.getStackInSlot(4).getCount() + chest.getStackInSlot(5).getCount(), 50, "tuff in the two slots the filter names");
        helper.assertValueEqual(chest.getStackInSlot(30).getCount(), 20, "dirt where it lay, since the filter does not name it");
        helper.succeed();
    }

    /** A chest of full stacks has nowhere better for any of them: nothing moves, nothing is paid, however often it is asked. */
    @GameTest(template = PLATFORM)
    public static void aFullChestIsNotShuffledByItsOwnPads(GameTestHelper helper) {
        doubleChest(helper);
        topTier(helper, SOURCE_PAD);
        IItemHandler chest = face(helper, SOURCE_PAD).targetItems();
        for (int slot = 0; slot < chest.getSlots(); slot++) {
            if (slot != 7) {
                chest.insertItem(slot, new ItemStack(slot % 2 == 0 ? Items.TUFF : Items.DIRT, 64), false);
            }
        }
        for (int sends = 1; sends <= 3; sends++) {
            helper.assertValueEqual(LinkTransfer.moveItems(items(helper, SOURCE_PAD), Distribution.NEAREST_FIRST, chest, List.of(face(helper, NEAR_PAD)), ITEMS, 512), 0,
                    "items moved in a chest of full stacks with one slot free, send " + sends);
            for (int slot = 0; slot < chest.getSlots(); slot++) {
                helper.assertValueEqual(chest.getStackInSlot(slot).getCount(), slot == 7 ? 0 : 64, "items in slot " + slot + " after send " + sends);
            }
        }
        helper.succeed();
    }

    /** Two tanks in one block: what comes out of the one goes into the other. Out of a tank into the same tank is no send. */
    @GameTest(template = PLATFORM)
    public static void aMachinesFluidGoesIntoItsOwnOtherTank(GameTestHelper helper) {
        int[] tanks = {0, 3_000};
        IFluidHandler still = behindAPad(helper, SOURCE, new IFluidHandler() {
            @Override
            public int getTanks() {
                return 2;
            }

            @Override
            public FluidStack getFluidInTank(int tank) {
                return tanks[tank] == 0 ? FluidStack.EMPTY : new FluidStack(Fluids.WATER, tanks[tank]);
            }

            @Override
            public int getTankCapacity(int tank) {
                return 4_000;
            }

            @Override
            public boolean isFluidValid(int tank, FluidStack stack) {
                return true;
            }

            @Override
            public int fill(FluidStack resource, FluidAction action) {
                int filled = Math.min(4_000 - tanks[0], resource.getAmount());
                tanks[0] += action.execute() ? filled : 0;
                return filled;
            }

            @Override
            public FluidStack drain(FluidStack resource, FluidAction action) {
                return drain(resource.getAmount(), action);
            }

            @Override
            public FluidStack drain(int most, FluidAction action) {
                int drained = Math.min(tanks[1], most);
                tanks[1] -= action.execute() ? drained : 0;
                return drained == 0 ? FluidStack.EMPTY : new FluidStack(Fluids.WATER, drained);
            }
        });
        List<PadFace> itself = List.of(topPad(helper));
        topTier(helper, SOURCE_PAD);
        PadChannel sender = face(helper, SOURCE_PAD).link(ITEMS, TransferKind.FLUID);
        helper.assertValueEqual(LinkTransfer.moveFluid(sender, Distribution.NEAREST_FIRST, still, itself, ITEMS, 1_000, null), 1_000, "water sent from one tank into the other");
        helper.assertValueEqual(tanks[0] + "/" + tanks[1], "1000/2000", "water in the two tanks");
        Tanks plain = ForeignInventories.install(helper, SOURCE, new Tanks(4_000, new FluidStack(Fluids.WATER, 3_000), FluidStack.EMPTY));
        helper.assertValueEqual(LinkTransfer.moveFluid(sender, Distribution.NEAREST_FIRST, plain, itself, ITEMS, 1_000, null), 0, "water sent out of a tank into the same tank");
        helper.assertValueEqual(plain.total(), 3_000L, "and what it holds");
        Flasks flasks = ForeignInventories.install(helper, SOURCE, new Flasks(2, 4_000).with(1, ForeignInventories.GAS, 3_000));
        PadChannel chemicals = face(helper, SOURCE_PAD).link(ITEMS, TransferKind.CHEMICAL);
        helper.assertValueEqual(LinkTransfer.moveChemical(chemicals, Distribution.NEAREST_FIRST, flasks, itself, ITEMS, 1_000, 1, null), 0L,
                "a chemical sent out of a tank into the same tank");
        helper.assertValueEqual(flasks.amountOf(ForeignInventories.GAS), 3_000L, "and what that one holds");
        helper.succeed();
    }
}
