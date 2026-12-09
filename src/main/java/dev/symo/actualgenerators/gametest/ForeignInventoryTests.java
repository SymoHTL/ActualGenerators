package dev.symo.actualgenerators.gametest;

import com.mojang.logging.LogUtils;
import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.gametest.ForeignInventories.Battery;
import dev.symo.actualgenerators.gametest.ForeignInventories.DeepSlots;
import dev.symo.actualgenerators.gametest.ForeignInventories.Pooled;
import dev.symo.actualgenerators.gametest.ForeignInventories.Tanks;
import dev.symo.actualgenerators.item.FilterItem;
import dev.symo.actualgenerators.logistics.Distribution;
import dev.symo.actualgenerators.logistics.FilterContents;
import dev.symo.actualgenerators.logistics.LinkPortBlockEntity;
import dev.symo.actualgenerators.logistics.LinkTransfer;
import dev.symo.actualgenerators.logistics.PortChannel;
import dev.symo.actualgenerators.logistics.PortFace;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.Container;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.slf4j.Logger;

import java.util.List;

import static dev.symo.actualgenerators.gametest.LinkPortTests.ITEMS;
import static dev.symo.actualgenerators.gametest.LinkPortTests.NEAR;
import static dev.symo.actualgenerators.gametest.LinkPortTests.NEAR_PORT;
import static dev.symo.actualgenerators.gametest.LinkPortTests.SOURCE;
import static dev.symo.actualgenerators.gametest.LinkPortTests.SOURCE_PORT;
import static dev.symo.actualgenerators.gametest.LinkPortTests.carry;
import static dev.symo.actualgenerators.gametest.LinkPortTests.face;
import static dev.symo.actualgenerators.gametest.LinkPortTests.items;
import static dev.symo.actualgenerators.gametest.LinkPortTests.linkAll;

/**
 * The pads against inventories that are not vanilla's: what a pack's storage and machine mods
 * put behind a face. What matters: nothing a pad carries is ever destroyed, whatever the block at
 * either end promises and then does; a send is the pad's Amount whether the goods lie in thirty
 * slots or in one deep one; a receiver's Amount is what one send gives it; a filter finds its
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
     * One deep slot behind a netherite pad: 512 a send, a send a tick. A slot that hands out a
     * stack a call was asked once per send and gave sixty-four of them.
     */
    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void aDeepSlotGivesAWholeSendEverySend(GameTestHelper helper) {
        DeepSlots drawer = behindAPad(helper, SOURCE, new DeepSlots(1, 1_000_000, true).with(0, new ItemStack(Items.COBBLESTONE), 100_000));
        DeepSlots bin = behindAPad(helper, NEAR, new DeepSlots(1, 1_000_000, false));
        helper.startSequence()
                .thenExecute(() -> {
                    netherite(helper, SOURCE_PORT);
                    netherite(helper, NEAR_PORT);
                    send(helper, TransferKind.ITEM);
                    helper.assertValueEqual(items(helper, SOURCE_PORT).amount(), 512, "a netherite pad sends 512 at a time");
                })
                .thenIdle(20)
                .thenExecute(() -> {
                    helper.assertTrue(bin.total() >= 10 * 512,
                            "twenty ticks are twenty sends of 512, give or take the first few, but only " + bin.total() + " arrived");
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
        Container barrel = LinkPortTests.barrel(helper, NEAR);
        helper.startSequence()
                .thenExecute(() -> {
                    netherite(helper, SOURCE_PORT);
                    netherite(helper, NEAR_PORT);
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
     * A receiver's Amount is what ONE send gives it. The cap was applied to every source slot in
     * turn, so eight stacks in a chest put eight times the receiver's Amount into it in one send.
     */
    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void aReceiversAmountCapsOneSendHoweverManySlotsTheSourceHas(GameTestHelper helper) {
        Container source = LinkPortTests.barrel(helper, SOURCE);
        for (int slot = 0; slot < 8; slot++) {
            source.setItem(slot, new ItemStack(Items.COBBLESTONE, 64));
        }
        LinkPortTests.barrel(helper, NEAR);
        helper.startSequence()
                .thenExecute(() -> {
                    netherite(helper, SOURCE_PORT);
                    send(helper, TransferKind.ITEM);
                    // One send inside the wait below, and the next long after it.
                    items(helper, SOURCE_PORT).setDelay(100);
                    helper.assertValueEqual(items(helper, NEAR_PORT).amount(), 32, "an untiered pad takes 32 a send");
                })
                .thenIdle(30)
                .thenExecute(() -> helper.assertValueEqual(LinkPortTests.count(helper, NEAR, Items.COBBLESTONE), 32,
                        "one send of 512 into a pad that takes 32 a send leaves 32 there"))
                .thenSucceed();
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
                    face(helper, SOURCE_PORT).filterHandler().setStackInSlot(PortFace.filterSlot(ITEMS, TransferKind.FLUID), filter);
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
                    face(helper, SOURCE_PORT).link(ITEMS, TransferKind.FLUID).setKeep(4_000);
                    face(helper, NEAR_PORT).link(ITEMS, TransferKind.FLUID).setKeep(2_000);
                })
                .thenWaitUntil(() -> helper.assertValueEqual(tank.amountOf(Fluids.WATER), 2_000,
                        "the receiving pad fills to the two buckets it keeps"))
                .thenIdle(60)
                .thenExecute(() -> {
                    helper.assertValueEqual(tank.amountOf(Fluids.WATER), 2_000, "and stops there");
                    helper.assertValueEqual(machine.amountOf(Fluids.WATER), 8_000, "the rest still in the sender's tank");
                    face(helper, NEAR_PORT).link(ITEMS, TransferKind.FLUID).setKeep(0);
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
        LinkPortTests.pad(helper, SOURCE_PORT, Direction.NORTH);
        send(helper, TransferKind.ITEM);
        face(helper, SOURCE_PORT).link(ITEMS, TransferKind.ITEM).setRole(false, false);
        face(helper, SOURCE_PORT).link(ITEMS, TransferKind.ITEM).setPush(true);
        PortFace door = face(helper, SOURCE_PORT);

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
        LinkPortTests.pad(helper, beside, Direction.WEST);
        LinkPortTests.pad(helper, SOURCE_PORT, Direction.NORTH);
        send(helper, TransferKind.ENERGY);
        PortFace second = ((LinkPortBlockEntity) helper.getBlockEntity(beside)).face(Direction.WEST);
        LinkPortTests.manager(helper).join(second, face(helper, SOURCE_PORT).networkId());
        second.link(ITEMS, TransferKind.ENERGY).setRole(true, false);
        face(helper, SOURCE_PORT).link(ITEMS, TransferKind.ENERGY).setRole(false, false);
        face(helper, SOURCE_PORT).link(ITEMS, TransferKind.ENERGY).setPush(true);
        PortFace door = face(helper, SOURCE_PORT);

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
        LinkPortTests.pad(helper, SOURCE_PORT, Direction.NORTH);
        LinkPortTests.barrel(helper, NEAR);
        linkAll(helper, SOURCE_PORT, NEAR_PORT);
        carry(helper, ITEMS, TransferKind.ITEM);
        PortChannel door = items(helper, SOURCE_PORT);
        door.setRole(false, false);
        door.setPush(true);
        items(helper, NEAR_PORT).setRole(true, false);
        if (!(helper.getBlockEntity(SOURCE) instanceof HopperBlockEntity hopper)) {
            throw new IllegalStateException("no hopper at " + SOURCE);
        }
        hopper.setItem(0, new ItemStack(Items.COBBLESTONE, 5));
        helper.startSequence()
                .thenIdle(80)
                .thenExecute(() -> {
                    helper.assertValueEqual(LinkPortTests.count(helper, NEAR, Items.COBBLESTONE), 5,
                            "five items, eight ticks apart, are in the barrel at the other end");
                    helper.assertTrue(hopper.isEmpty(), "and the hopper is empty");
                    helper.assertValueEqual(onTheFloor(helper, Items.COBBLESTONE), 0, "none of it on the floor");
                })
                .thenSucceed();
    }

    /** Two slots of a billion and a half: the count is three billion, not an int gone negative. */
    @GameTest(template = PLATFORM)
    public static void aKeepCountsPastTwoBillion(GameTestHelper helper) {
        ItemStack cobble = new ItemStack(Items.COBBLESTONE);
        DeepSlots vault = behindAPad(helper, SOURCE, new DeepSlots(2, Integer.MAX_VALUE, false)
                .with(0, cobble, 1_500_000_000L).with(1, cobble, 1_500_000_000L));
        PortChannel link = items(helper, SOURCE_PORT);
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
        PortChannel sender = items(helper, SOURCE_PORT);
        List<PortFace> receivers = List.of(face(helper, NEAR_PORT));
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
        PortChannel sender = items(helper, SOURCE_PORT);
        List<PortFace> receivers = List.of(face(helper, NEAR_PORT));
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

    // ------------------------------------------------------------------ helpers

    /** The stand-in at {@code pos} with this handler behind it and a pad on its south face, as every pad rig is laid. */
    static <T> T behindAPad(GameTestHelper helper, BlockPos pos, T handler) {
        ForeignInventories.install(helper, pos, handler);
        LinkPortTests.pad(helper, pos.south(), Direction.NORTH);
        return handler;
    }

    /** One network, paid for, its first channel carrying this kind from the source pad to the near one. */
    static void send(GameTestHelper helper, TransferKind kind) {
        linkAll(helper, SOURCE_PORT, NEAR_PORT);
        carry(helper, ITEMS, kind);
        face(helper, SOURCE_PORT).link(ITEMS, kind).setRole(false, true);
        face(helper, NEAR_PORT).link(ITEMS, kind).setRole(true, false);
    }

    static void netherite(GameTestHelper helper, BlockPos pad) {
        ItemStack left = face(helper, pad).upgradeHandler()
                .insertItem(PortFace.SLOT_TIER, ModItems.NETHERITE_TIER_UPGRADE.toStack(), false);
        helper.assertTrue(left.isEmpty(), "the tier goes into the pad");
    }

    static int onTheFloor(GameTestHelper helper, Item item) {
        int found = 0;
        for (ItemEntity entity : helper.getEntities(EntityType.ITEM, SOURCE_PORT, 8)) {
            if (entity.getItem().is(item)) {
                found += entity.getItem().getCount();
            }
        }
        return found;
    }
}
