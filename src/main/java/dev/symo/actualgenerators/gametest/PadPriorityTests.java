package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.gametest.ForeignInventories.Battery;
import dev.symo.actualgenerators.gametest.ForeignInventories.Flasks;
import dev.symo.actualgenerators.gametest.ForeignInventories.Tanks;
import dev.symo.actualgenerators.logistics.Distribution;
import dev.symo.actualgenerators.logistics.PadAction;
import dev.symo.actualgenerators.logistics.PadChannel;
import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.machine.MachineTier;
import dev.symo.actualgenerators.machine.RedstoneMode;
import dev.symo.actualgenerators.machine.TransferKind;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

import static dev.symo.actualgenerators.gametest.ForeignInventoryTests.behindAPad;
import static dev.symo.actualgenerators.gametest.LogicPadTests.ITEMS;
import static dev.symo.actualgenerators.gametest.LogicPadTests.NEAR;
import static dev.symo.actualgenerators.gametest.LogicPadTests.NEAR_PAD;
import static dev.symo.actualgenerators.gametest.LogicPadTests.SOURCE;
import static dev.symo.actualgenerators.gametest.LogicPadTests.SOURCE_PAD;
import static dev.symo.actualgenerators.gametest.LogicPadTests.barrel;
import static dev.symo.actualgenerators.gametest.LogicPadTests.carry;
import static dev.symo.actualgenerators.gametest.LogicPadTests.count;
import static dev.symo.actualgenerators.gametest.LogicPadTests.face;
import static dev.symo.actualgenerators.gametest.LogicPadTests.linkAll;

/**
 * Priority is the rule under every spread: the receivers of the highest priority are served
 * first, Round robin and Random take their turns among them and Even split shares among them, and
 * a lower priority gets something only once every receiver above it is full. Until 2026-12-20 the
 * three turning spreads walked or shared the whole list, so an overflow chest set one priority
 * down took every third send.
 *
 * <p>The rig is the usual row with one more place: the receiver nearest the sender is the one
 * with the LOWER priority, so distance never gives the answer the priority should.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class PadPriorityTests {
    private static final String PLATFORM = "platform";
    /** The nearest receiver, one priority under the other two. */
    private static final BlockPos LOW = NEAR;
    private static final BlockPos LOW_PAD = NEAR_PAD;
    private static final BlockPos FIRST = new BlockPos(3, 1, 1);
    private static final BlockPos FIRST_PAD = new BlockPos(3, 1, 2);
    private static final BlockPos SECOND = new BlockPos(4, 1, 1);
    private static final BlockPos SECOND_PAD = new BlockPos(4, 1, 2);

    private PadPriorityTests() {
    }

    // ------------------------------------------------------------------ pushed through a pad's door

    /** Round robin hands each pushed stack whole to the next receiver of the highest priority. */
    @GameTest(template = PLATFORM)
    public static void roundRobinTakesItsTurnsAmongTheHighestPriority(GameTestHelper helper) {
        IItemHandler door = itemDoor(helper, Distribution.ROUND_ROBIN);
        for (int push = 1; push <= 4; push++) {
            helper.assertValueEqual(door.insertItem(0, new ItemStack(Items.COBBLESTONE, 64), false).getCount(), 0,
                    "push " + push + " is taken whole");
            helper.assertValueEqual(count(helper, LOW, Items.COBBLESTONE), 0,
                    "round robin, push " + push + ": the lower priority gets nothing while a higher one has room");
        }
        helper.assertValueEqual(count(helper, FIRST, Items.COBBLESTONE), 128, "two of the four stacks went to one of the higher two");
        helper.assertValueEqual(count(helper, SECOND, Items.COBBLESTONE), 128, "and two to the other");

        channel(helper, FIRST_PAD, TransferKind.ITEM).setKeep(PadAction.IN, 128);
        channel(helper, SECOND_PAD, TransferKind.ITEM).setKeep(PadAction.IN, 128);
        helper.assertValueEqual(door.insertItem(0, new ItemStack(Items.COBBLESTONE, 64), false).getCount(), 0,
                "with both of the higher two at their Keep a push is still taken");
        helper.assertValueEqual(count(helper, LOW, Items.COBBLESTONE), 64,
                "round robin: once every receiver above it is full the lower priority is served");
        helper.succeed();
    }

    /** Random rolls among the receivers of the highest priority and never lands on one below. */
    @GameTest(template = PLATFORM)
    public static void randomPicksAmongTheHighestPriority(GameTestHelper helper) {
        IItemHandler door = itemDoor(helper, Distribution.RANDOM);
        for (int push = 1; push <= 40; push++) {
            helper.assertValueEqual(door.insertItem(0, new ItemStack(Items.COBBLESTONE), false).getCount(), 0,
                    "push " + push + " is taken");
        }
        helper.assertValueEqual(count(helper, LOW, Items.COBBLESTONE), 0,
                "random, forty pushes: the lower priority gets nothing while a higher one has room");
        int first = count(helper, FIRST, Items.COBBLESTONE);
        int second = count(helper, SECOND, Items.COBBLESTONE);
        helper.assertTrue(first > 0 && second > 0 && first + second == 40,
                "forty rolls landed on both of the higher two and nowhere else: " + first + " and " + second);

        channel(helper, FIRST_PAD, TransferKind.ITEM).setKeep(PadAction.IN, first);
        channel(helper, SECOND_PAD, TransferKind.ITEM).setKeep(PadAction.IN, second);
        helper.assertValueEqual(door.insertItem(0, new ItemStack(Items.COBBLESTONE, 8), false).getCount(), 0,
                "with both of the higher two at their Keep a push is still taken");
        helper.assertValueEqual(count(helper, LOW, Items.COBBLESTONE), 8,
                "random: once every receiver above it is full the lower priority is served");
        helper.succeed();
    }

    /** Even split shares a pushed stack among the receivers of the highest priority. */
    @GameTest(template = PLATFORM)
    public static void evenSplitSharesAmongTheHighestPriority(GameTestHelper helper) {
        IItemHandler door = itemDoor(helper, Distribution.EVEN_SPLIT);
        helper.assertValueEqual(door.insertItem(0, new ItemStack(Items.COBBLESTONE, 64), false).getCount(), 0, "all taken");
        helper.assertValueEqual(count(helper, LOW, Items.COBBLESTONE), 0,
                "even split: the lower priority gets no share while a higher one has room");
        helper.assertValueEqual(count(helper, FIRST, Items.COBBLESTONE), 32, "half to one of the higher two");
        helper.assertValueEqual(count(helper, SECOND, Items.COBBLESTONE), 32, "and half to the other");

        // One of the two full and the other not: the other takes the full one's share as well.
        channel(helper, FIRST_PAD, TransferKind.ITEM).setKeep(PadAction.IN, 32);
        helper.assertValueEqual(door.insertItem(0, new ItemStack(Items.COBBLESTONE, 64), false).getCount(), 0,
                "nothing comes back to the pusher while one of them has room");
        helper.assertValueEqual(count(helper, SECOND, Items.COBBLESTONE), 96, "the other took the full one's share too");
        helper.assertValueEqual(count(helper, LOW, Items.COBBLESTONE), 0,
                "even split: one of the higher two still has room, so the lower priority still gets nothing");

        channel(helper, SECOND_PAD, TransferKind.ITEM).setKeep(PadAction.IN, 96);
        helper.assertValueEqual(door.insertItem(0, new ItemStack(Items.COBBLESTONE, 64), false).getCount(), 0,
                "with both of the higher two at their Keep a push is still taken");
        helper.assertValueEqual(count(helper, LOW, Items.COBBLESTONE), 64,
                "even split: once every receiver above it is full the lower priority gets the whole of it");
        helper.succeed();
    }

    /** The same share of a pushed fluid. */
    @GameTest(template = PLATFORM)
    public static void evenSplitSharesAPushedFluidAmongTheHighestPriority(GameTestHelper helper) {
        barrel(helper, SOURCE);
        Tanks low = behindAPad(helper, LOW, new Tanks(Integer.MAX_VALUE, FluidStack.EMPTY));
        Tanks first = behindAPad(helper, FIRST, new Tanks(3000, FluidStack.EMPTY));
        Tanks second = behindAPad(helper, SECOND, new Tanks(3000, FluidStack.EMPTY));
        door(helper, TransferKind.FLUID, Distribution.EVEN_SPLIT);
        IFluidHandler door = helper.getLevel().getCapability(Capabilities.FluidHandler.BLOCK,
                helper.absolutePos(SOURCE_PAD), Direction.NORTH);
        helper.assertTrue(door != null, "the pad's face answers for fluid");

        helper.assertValueEqual(door.fill(new FluidStack(Fluids.WATER, 3000), IFluidHandler.FluidAction.EXECUTE), 3000, "all taken");
        helper.assertValueEqual(low.amountOf(Fluids.WATER), 0,
                "even split of a fluid: the lower priority gets no share while a higher one has room");
        helper.assertValueEqual(first.amountOf(Fluids.WATER), 1500, "half to one of the higher two");
        helper.assertValueEqual(second.amountOf(Fluids.WATER), 1500, "and half to the other");

        helper.assertValueEqual(door.fill(new FluidStack(Fluids.WATER, 3000), IFluidHandler.FluidAction.EXECUTE), 3000, "the second fills both");
        helper.assertValueEqual(door.fill(new FluidStack(Fluids.WATER, 2000), IFluidHandler.FluidAction.EXECUTE), 2000,
                "and with both of the higher two full a push is still taken");
        helper.assertValueEqual(low.amountOf(Fluids.WATER), 2000,
                "even split of a fluid: once every receiver above it is full the lower priority gets the whole of it");
        helper.succeed();
    }

    /** And of a pushed chemical. */
    @GameTest(template = PLATFORM)
    public static void evenSplitSharesAPushedChemicalAmongTheHighestPriority(GameTestHelper helper) {
        barrel(helper, SOURCE);
        Flasks low = behindAPad(helper, LOW, new Flasks(1, Long.MAX_VALUE));
        Flasks first = behindAPad(helper, FIRST, new Flasks(1, 3000));
        Flasks second = behindAPad(helper, SECOND, new Flasks(1, 3000));
        door(helper, TransferKind.CHEMICAL, Distribution.EVEN_SPLIT);
        PadFace door = face(helper, SOURCE_PAD);

        helper.assertValueEqual(door.pushChemical(ForeignInventories.GAS, 3000, false), 3000L, "all taken");
        helper.assertValueEqual(low.amountOf(ForeignInventories.GAS), 0L,
                "even split of a chemical: the lower priority gets no share while a higher one has room");
        helper.assertValueEqual(first.amountOf(ForeignInventories.GAS), 1500L, "half to one of the higher two");
        helper.assertValueEqual(second.amountOf(ForeignInventories.GAS), 1500L, "and half to the other");

        helper.assertValueEqual(door.pushChemical(ForeignInventories.GAS, 3000, false), 3000L, "the second fills both");
        helper.assertValueEqual(door.pushChemical(ForeignInventories.GAS, 2000, false), 2000L,
                "and with both of the higher two full a push is still taken");
        helper.assertValueEqual(low.amountOf(ForeignInventories.GAS), 2000L,
                "even split of a chemical: once every receiver above it is full the lower priority gets the whole of it");
        helper.succeed();
    }

    /** And of a pushed charge. */
    @GameTest(template = PLATFORM)
    public static void evenSplitSharesAPushedChargeAmongTheHighestPriority(GameTestHelper helper) {
        barrel(helper, SOURCE);
        Battery low = behindAPad(helper, LOW, new Battery(Integer.MAX_VALUE, 0, Integer.MAX_VALUE));
        Battery first = behindAPad(helper, FIRST, new Battery(6000, 0, Integer.MAX_VALUE));
        Battery second = behindAPad(helper, SECOND, new Battery(6000, 0, Integer.MAX_VALUE));
        door(helper, TransferKind.ENERGY, Distribution.EVEN_SPLIT);
        IEnergyStorage door = helper.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK,
                helper.absolutePos(SOURCE_PAD), Direction.NORTH);
        helper.assertTrue(door != null, "the pad's face answers for FE");

        helper.assertValueEqual(door.receiveEnergy(6000, false), 6000, "all taken");
        helper.assertValueEqual(low.stored(), 0L,
                "even split of a charge: the lower priority gets no share while a higher one has room");
        helper.assertValueEqual(first.stored(), 3000L, "half to one of the higher two");
        helper.assertValueEqual(second.stored(), 3000L, "and half to the other");

        helper.assertValueEqual(door.receiveEnergy(6000, false), 6000, "the second fills both");
        helper.assertValueEqual(door.receiveEnergy(4000, false), 4000,
                "and with both of the higher two full a push is still taken");
        helper.assertValueEqual(low.stored(), 4000L,
                "even split of a charge: once every receiver above it is full the lower priority gets the whole of it");
        helper.succeed();
    }

    // ------------------------------------------------------------------ sent on the pad's own clock

    /** Four sends of items by round robin: two to each of the higher two, none to the one below. */
    @GameTest(template = PLATFORM, timeoutTicks = 600)
    public static void aRoundRobinSenderServesTheHighestPriorityOnly(GameTestHelper helper) {
        itemsSentOnTheClock(helper, Distribution.ROUND_ROBIN, 4);
    }

    /** Twenty sends by random. */
    @GameTest(template = PLATFORM, timeoutTicks = 1200)
    public static void aRandomSenderServesTheHighestPriorityOnly(GameTestHelper helper) {
        itemsSentOnTheClock(helper, Distribution.RANDOM, 20);
    }

    /** Four sends by even split. */
    @GameTest(template = PLATFORM, timeoutTicks = 600)
    public static void anEvenSplitSenderServesTheHighestPriorityOnly(GameTestHelper helper) {
        itemsSentOnTheClock(helper, Distribution.EVEN_SPLIT, 4);
    }

    private static void itemsSentOnTheClock(GameTestHelper helper, Distribution spread, int sends) {
        Container source = barrel(helper, SOURCE);
        barrel(helper, LOW);
        barrel(helper, FIRST);
        barrel(helper, SECOND);
        PadChannel out = sender(helper, TransferKind.ITEM, spread);
        int sent = sends * out.amount();
        stock(source, sent);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertValueEqual(count(helper, SOURCE, Items.COBBLESTONE), 0,
                        "the sender has sent all " + sent))
                .thenExecute(() -> {
                    int first = count(helper, FIRST, Items.COBBLESTONE);
                    int second = count(helper, SECOND, Items.COBBLESTONE);
                    helper.assertValueEqual(count(helper, LOW, Items.COBBLESTONE), 0,
                            spread + ", " + sends + " sends on the clock: the lower priority gets nothing while a higher one"
                                    + " has room (" + first + " and " + second + " above it)");
                    helper.assertValueEqual(first + second, sent, "and all of it is in the higher two");
                    helper.assertTrue(first > 0 && second > 0, "both of them: " + first + " and " + second);
                })
                .thenSucceed();
    }

    /** Even split of items on the clock, the higher two each at a Keep: the rest goes one priority down. */
    @GameTest(template = PLATFORM, timeoutTicks = 600)
    public static void whatTheHighestPriorityHasNoRoomForGoesToTheNextUnderEvenSplit(GameTestHelper helper) {
        itemsPastAKeep(helper, Distribution.EVEN_SPLIT);
    }

    /** The same by round robin. */
    @GameTest(template = PLATFORM, timeoutTicks = 600)
    public static void whatTheHighestPriorityHasNoRoomForGoesToTheNextUnderRoundRobin(GameTestHelper helper) {
        itemsPastAKeep(helper, Distribution.ROUND_ROBIN);
    }

    private static void itemsPastAKeep(GameTestHelper helper, Distribution spread) {
        Container source = barrel(helper, SOURCE);
        barrel(helper, LOW);
        barrel(helper, FIRST);
        barrel(helper, SECOND);
        PadChannel out = sender(helper, TransferKind.ITEM, spread);
        int amount = out.amount();
        channel(helper, FIRST_PAD, TransferKind.ITEM).setKeep(PadAction.IN, amount);
        channel(helper, SECOND_PAD, TransferKind.ITEM).setKeep(PadAction.IN, amount);
        stock(source, 4 * amount);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertValueEqual(count(helper, SOURCE, Items.COBBLESTONE), 0,
                        "the sender has sent all " + 4 * amount))
                .thenExecute(() -> {
                    helper.assertValueEqual(count(helper, FIRST, Items.COBBLESTONE), amount, spread + ": one of the higher two is at its Keep");
                    helper.assertValueEqual(count(helper, SECOND, Items.COBBLESTONE), amount, spread + ": and so is the other");
                    helper.assertValueEqual(count(helper, LOW, Items.COBBLESTONE), 2 * amount,
                            spread + ": what the higher two had no room for is with the lower priority");
                })
                .thenSucceed();
    }

    /** A fluid sent by even split: shared by the higher two, and past what they hold by the one below. */
    @GameTest(template = PLATFORM, timeoutTicks = 600)
    public static void anEvenSplitOfAFluidOnTheClockGoesAPriorityAtATime(GameTestHelper helper) {
        int amount = (int) MachineTier.NONE.linkAmount(TransferKind.FLUID);
        Tanks source = behindAPad(helper, SOURCE, new Tanks(Integer.MAX_VALUE, new FluidStack(Fluids.WATER, 2 * amount)));
        Tanks low = behindAPad(helper, LOW, new Tanks(Integer.MAX_VALUE, FluidStack.EMPTY));
        Tanks first = behindAPad(helper, FIRST, new Tanks(2 * amount, FluidStack.EMPTY));
        Tanks second = behindAPad(helper, SECOND, new Tanks(2 * amount, FluidStack.EMPTY));
        helper.startSequence()
                .thenExecute(() -> helper.assertValueEqual(sender(helper, TransferKind.FLUID, Distribution.EVEN_SPLIT).amount(), amount,
                        "the rig: an untiered pad sends " + amount + " mB at a time"))
                .thenWaitUntil(() -> helper.assertValueEqual(source.total(), 0L, "the sender has sent two sends' worth"))
                .thenExecute(() -> {
                    helper.assertValueEqual(low.amountOf(Fluids.WATER), 0,
                            "even split of a fluid on the clock: the lower priority gets nothing while a higher one has room ("
                                    + first.amountOf(Fluids.WATER) + " and " + second.amountOf(Fluids.WATER) + " above it)");
                    helper.assertValueEqual(first.amountOf(Fluids.WATER), amount, "half of the two sends in one of the higher two");
                    helper.assertValueEqual(second.amountOf(Fluids.WATER), amount, "and half in the other");
                    // Four more sends: two fill the higher two, two find them full.
                    source.fill(new FluidStack(Fluids.WATER, 4 * amount), IFluidHandler.FluidAction.EXECUTE);
                })
                .thenWaitUntil(() -> helper.assertValueEqual(low.amountOf(Fluids.WATER), 2 * amount,
                        "even split of a fluid on the clock: what the higher two had no room for is with the lower priority ("
                                + first.amountOf(Fluids.WATER) + " and " + second.amountOf(Fluids.WATER) + " above it)"))
                .thenExecute(() -> {
                    helper.assertValueEqual(first.amountOf(Fluids.WATER), 2 * amount, "one of the higher two is full");
                    helper.assertValueEqual(second.amountOf(Fluids.WATER), 2 * amount, "and so is the other");
                })
                .thenSucceed();
    }

    /** A chemical. */
    @GameTest(template = PLATFORM, timeoutTicks = 600)
    public static void anEvenSplitOfAChemicalOnTheClockGoesAPriorityAtATime(GameTestHelper helper) {
        int amount = (int) MachineTier.NONE.linkAmount(TransferKind.CHEMICAL);
        Flasks source = behindAPad(helper, SOURCE, new Flasks(1, Long.MAX_VALUE).with(0, ForeignInventories.GAS, 2L * amount));
        Flasks low = behindAPad(helper, LOW, new Flasks(1, Long.MAX_VALUE));
        Flasks first = behindAPad(helper, FIRST, new Flasks(1, 2L * amount));
        Flasks second = behindAPad(helper, SECOND, new Flasks(1, 2L * amount));
        helper.startSequence()
                .thenExecute(() -> sender(helper, TransferKind.CHEMICAL, Distribution.EVEN_SPLIT))
                .thenWaitUntil(() -> helper.assertValueEqual(source.amountOf(ForeignInventories.GAS), 0L, "the sender has sent two sends' worth"))
                .thenExecute(() -> {
                    helper.assertValueEqual(low.amountOf(ForeignInventories.GAS), 0L,
                            "even split of a chemical on the clock: the lower priority gets nothing while a higher one has room");
                    helper.assertValueEqual(first.amountOf(ForeignInventories.GAS), (long) amount, "half of the two sends in one of the higher two");
                    helper.assertValueEqual(second.amountOf(ForeignInventories.GAS), (long) amount, "and half in the other");
                    source.insert(ForeignInventories.GAS, 4L * amount, false);
                })
                .thenWaitUntil(() -> helper.assertValueEqual(low.amountOf(ForeignInventories.GAS), 2L * amount,
                        "even split of a chemical on the clock: what the higher two had no room for is with the lower priority"))
                .thenExecute(() -> {
                    helper.assertValueEqual(first.amountOf(ForeignInventories.GAS), 2L * amount, "one of the higher two is full");
                    helper.assertValueEqual(second.amountOf(ForeignInventories.GAS), 2L * amount, "and so is the other");
                })
                .thenSucceed();
    }

    /** And energy. */
    @GameTest(template = PLATFORM, timeoutTicks = 600)
    public static void anEvenSplitOfEnergyOnTheClockGoesAPriorityAtATime(GameTestHelper helper) {
        int amount = (int) MachineTier.NONE.linkAmount(TransferKind.ENERGY);
        Battery source = behindAPad(helper, SOURCE, new Battery(Integer.MAX_VALUE, 2L * amount, Integer.MAX_VALUE));
        Battery low = behindAPad(helper, LOW, new Battery(Integer.MAX_VALUE, 0, Integer.MAX_VALUE));
        Battery first = behindAPad(helper, FIRST, new Battery(2L * amount, 0, Integer.MAX_VALUE));
        Battery second = behindAPad(helper, SECOND, new Battery(2L * amount, 0, Integer.MAX_VALUE));
        helper.startSequence()
                .thenExecute(() -> helper.assertValueEqual(sender(helper, TransferKind.ENERGY, Distribution.EVEN_SPLIT).amount(), amount,
                        "the rig: an untiered pad sends " + amount + " FE at a time"))
                .thenWaitUntil(() -> helper.assertValueEqual(source.stored(), 0L, "the sender has sent two sends' worth"))
                .thenExecute(() -> {
                    helper.assertValueEqual(low.stored(), 0L,
                            "even split of energy on the clock: the lower priority gets nothing while a higher one has room ("
                                    + first.stored() + " and " + second.stored() + " above it)");
                    helper.assertValueEqual(first.stored(), (long) amount, "half of the two sends in one of the higher two");
                    helper.assertValueEqual(second.stored(), (long) amount, "and half in the other");
                    source.receiveEnergy(4 * amount, false);
                })
                .thenWaitUntil(() -> helper.assertValueEqual(low.stored(), 2L * amount,
                        "even split of energy on the clock: what the higher two had no room for is with the lower priority ("
                                + first.stored() + " and " + second.stored() + " above it)"))
                .thenExecute(() -> {
                    helper.assertValueEqual(first.stored(), 2L * amount, "one of the higher two is full");
                    helper.assertValueEqual(second.stored(), 2L * amount, "and so is the other");
                })
                .thenSucceed();
    }

    // ------------------------------------------------------------------ the rig

    /** Three barrels behind receiving pads, the nearest one priority down, and the source pad a door pushing by this spread. */
    private static IItemHandler itemDoor(GameTestHelper helper, Distribution spread) {
        barrel(helper, SOURCE);
        barrel(helper, LOW);
        barrel(helper, FIRST);
        barrel(helper, SECOND);
        door(helper, TransferKind.ITEM, spread);
        IItemHandler door = helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK,
                helper.absolutePos(SOURCE_PAD), Direction.NORTH);
        if (door == null) {
            throw new GameTestAssertException("the pad's own face does not answer for items");
        }
        return door;
    }

    /** The four pads on one network carrying this kind, the source pad pushing it by this spread. */
    private static void door(GameTestHelper helper, TransferKind kind, Distribution spread) {
        linkAll(helper, SOURCE_PAD, LOW_PAD, FIRST_PAD, SECOND_PAD);
        carry(helper, ITEMS, kind);
        receivers(helper, kind);
        PadChannel pushing = channel(helper, SOURCE_PAD, kind);
        pushing.setRole(false, false);
        pushing.setPush(true);
        pushing.setRedstoneMode(PadAction.PUSH, RedstoneMode.ALWAYS);
        pushing.setDistribution(PadAction.PUSH, spread);
    }

    /** The four pads on one paid network carrying this kind, the source pad sending it by this spread on its clock. */
    private static PadChannel sender(GameTestHelper helper, TransferKind kind, Distribution spread) {
        linkAll(helper, SOURCE_PAD, LOW_PAD, FIRST_PAD, SECOND_PAD);
        carry(helper, ITEMS, kind);
        receivers(helper, kind);
        PadChannel out = channel(helper, SOURCE_PAD, kind);
        out.setRole(false, true);
        out.setRedstoneMode(PadAction.OUT, RedstoneMode.ALWAYS);
        out.setDistribution(PadAction.OUT, spread);
        return out;
    }

    /** The three receivers: the nearest at priority 0, the two beyond it at 1. */
    private static void receivers(GameTestHelper helper, TransferKind kind) {
        channel(helper, LOW_PAD, kind).setRole(true, false);
        channel(helper, FIRST_PAD, kind).setRole(true, false);
        channel(helper, SECOND_PAD, kind).setRole(true, false);
        channel(helper, FIRST_PAD, kind).setPriority(1);
        channel(helper, SECOND_PAD, kind).setPriority(1);
    }

    /** This much cobblestone in a barrel, a stack a slot. */
    private static void stock(Container barrel, int cobblestone) {
        for (int slot = 0, left = cobblestone; left > 0; slot++) {
            int here = Math.min(left, 64);
            barrel.setItem(slot, new ItemStack(Items.COBBLESTONE, here));
            left -= here;
        }
    }

    private static PadChannel channel(GameTestHelper helper, BlockPos pad, TransferKind kind) {
        return face(helper, pad).link(ITEMS, kind);
    }
}
