package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.logistics.Distribution;
import dev.symo.actualgenerators.logistics.FilterContents;
import dev.symo.actualgenerators.logistics.FilterTerms;
import dev.symo.actualgenerators.logistics.LinkTransfer;
import dev.symo.actualgenerators.logistics.PadAction;
import dev.symo.actualgenerators.logistics.PadChannel;
import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.logistics.PatternParts;
import dev.symo.actualgenerators.logistics.SignalSource;
import dev.symo.actualgenerators.logistics.SlotList;
import dev.symo.actualgenerators.logistics.StandingPads;
import dev.symo.actualgenerators.machine.MachineTier;
import dev.symo.actualgenerators.machine.RedstoneMode;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.machine.multiblock.HatchDirection;
import dev.symo.actualgenerators.machine.multiblock.HatchKind;
import dev.symo.actualgenerators.machine.multiblock.StoreDoor;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModFluids;
import dev.symo.actualgenerators.stats.Ledger;
import dev.symo.actualgenerators.stats.Subject;
import dev.symo.actualgenerators.storage.CrateBlockEntity;
import dev.symo.actualgenerators.storage.DepotStock;
import dev.symo.actualgenerators.storage.ItemFamily;
import dev.symo.actualgenerators.storage.LayeredTank;
import dev.symo.actualgenerators.storage.StoreAddOn;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.jetbrains.annotations.Nullable;

import static dev.symo.actualgenerators.gametest.LogicPadTests.ITEMS;
import static dev.symo.actualgenerators.gametest.LogicPadTests.face;

/**
 * Pads on the doors of a store of ours. However many doors it has and whatever each of them shows, it is one store
 * to every send and every push, and all the parts of a pattern share its one room.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class StoreDoorTests {
    private static final String FIELD = "field";
    private static final BlockPos CORNER = new BlockPos(8, 2, 8);
    /** A pad on nothing in particular, for what is pushed into it. */
    private static final BlockPos PUSHED_INTO = new BlockPos(5, 2, 3);
    /** Two blocks for a pattern to be laid out over, a pad on the south face of each. */
    private static final List<BlockPos> BESIDE = List.of(new BlockPos(3, 2, 8), new BlockPos(5, 2, 8));
    private static final int STANDS = 5;
    private static final ItemStack IRON = new ItemStack(Items.IRON_INGOT);
    private static final ItemStack IRON_BLOCK = new ItemStack(Items.IRON_BLOCK);
    private static final ItemStack GOLD = new ItemStack(Items.GOLD_INGOT);

    private StoreDoorTests() {
    }

    /**
     * What a tank's output hatch gives does not go back in through its input hatch, though the Filter of the one hides the fluid
     * that the other shows first. Every such round was paid for and counted, and with the nearest first no machine got any.
     */
    @GameTest(template = FIELD)
    public static void aFilterMakesNoTwoTanksOfOne(GameTestHelper helper) {
        StoreRigs.Store rig = StoreRigs.tank(helper, CORNER, 3).lay(HatchKind.FLUID);
        helper.startSequence()
                .thenExecuteAfter(STANDS, () -> {
                    LayeredTank tank = rig.tank().tank();
                    tank.fill(new FluidStack(Fluids.LAVA, 5_000), FluidAction.EXECUTE);
                    tank.fill(new FluidStack(Fluids.WATER, 5_000), FluidAction.EXECUTE);
                    rig.hatch(rig.floor()).filter().setStackInSlot(0, StoreRigs.only(new FluidStack(Fluids.WATER, 1)));
                    Ledger ledger = StatisticsTests.look(rig.tank());
                    PadChannel out = out(helper, rig, TransferKind.FLUID);
                    int moved = LinkTransfer.moveFluid(out, Distribution.NEAREST_FIRST, StoreTests.fluids(helper, rig.floor(), Direction.EAST),
                            List.of(into(helper, rig)), ITEMS, 1_000, null);
                    helper.assertValueEqual(moved, 0, "mB a pad sends out of a tank's hatch with a Filter into the same tank");
                    helper.assertValueEqual(tank.stored(), 10_000L, "mB in the tank after it");
                    helper.assertValueEqual(StatisticsTests.sumNow(ledger, Subject.FLUIDS_OUT), 0L, "mB the tank's statistics count as taken out by it");
                })
                .thenSucceed();
    }

    /** The same for a Depot, whose output hatch shows iron as blocks when its Filter lets nothing else out. */
    @GameTest(template = FIELD)
    public static void aFilterMakesNoTwoDepotsOfOne(GameTestHelper helper) {
        StoreRigs.Store rig = depot(helper, 2, StoreAddOn.COMPRESSION);
        helper.startSequence()
                .thenExecuteAfter(STANDS, () -> {
                    DepotStock stock = rig.depot().stock();
                    stock.insert(IRON, 90, false);
                    rig.hatch(rig.floor()).filter().setStackInSlot(0, StoreRigs.only(Items.IRON_BLOCK));
                    IItemHandler hatch = StoreTests.items(helper, rig.floor(), Direction.EAST);
                    helper.assertTrue(hatch.getStackInSlot(0).is(Items.IRON_BLOCK), "the rig: the hatch shows blocks of iron");
                    int moved = LinkTransfer.moveItems(out(helper, rig, TransferKind.ITEM), Distribution.NEAREST_FIRST, hatch,
                            List.of(into(helper, rig)), ITEMS, 4);
                    helper.assertValueEqual(moved, 0, "blocks a pad sends out of a Depot's hatch with a Filter into the same Depot");
                    helper.assertValueEqual(stock.items(), 90L, "ingots in the Depot after it");
                })
                .thenSucceed();
    }

    /** A Flux Vault whose two hatches hang on one channel, as a battery between generators and machines does, does not charge itself. */
    @GameTest(template = FIELD)
    public static void aVaultDoesNotChargeItself(GameTestHelper helper) {
        StoreRigs.Store rig = StoreRigs.vault(helper, CORNER, 3);
        StoreRigs.rack(helper, rig.inside(0, 0, 0), 0);
        rig.lay(HatchKind.ENERGY);
        helper.startSequence()
                .thenExecuteAfter(STANDS, () -> {
                    rig.vault().energyStorage().setEnergy(rig.vault().energyStorage().capacity() / 2);
                    IEnergyStorage hatch = helper.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK, helper.absolutePos(rig.floor()), Direction.EAST);
                    helper.assertTrue(hatch != null && hatch.canExtract(), "the rig: the vault gives FE through its output hatch");
                    out(helper, rig, TransferKind.ENERGY);
                    long moved = LinkTransfer.moveEnergy(Distribution.NEAREST_FIRST, hatch, List.of(into(helper, rig)), ITEMS, 1_000, 1, null);
                    helper.assertValueEqual(moved, 0L, "FE a pad sends out of a vault's hatch into the same vault");
                })
                .thenSucceed();
    }

    /** Two input hatches of an empty Depot are one: a push is promised its room once, and two pads that each keep three keep the same three. */
    @GameTest(template = FIELD)
    public static void twoHatchesOfAnEmptyDepotAreOne(GameTestHelper helper) {
        BlockPos other = CORNER.offset(2, 0, 1);
        StoreRigs.Store rig = StoreRigs.depot(helper, CORNER, 3);
        StoreRigs.crate(helper, rig.inside(0, 0, 0), ItemStack.EMPTY, 0);
        for (BlockPos hatch : List.of(rig.crown(), other)) {
            helper.setBlock(hatch, ModBlocks.hatch(HatchKind.ITEM, HatchDirection.INPUT, MachineTier.NONE).get());
        }
        rig.lay();
        Container barrel = LogicPadTests.barrel(helper, PUSHED_INTO);
        helper.startSequence()
                .thenExecuteAfter(STANDS, () -> {
                    LogicPadTests.pad(helper, other.east(), Direction.WEST);
                    List<PadFace> both = List.of(into(helper, rig), face(helper, other.east(), Direction.WEST));
                    PadChannel out = face(helper, PUSHED_INTO.south()).link(ITEMS, TransferKind.ITEM);
                    out.setPush(true);
                    int over = 1_000;
                    ItemStack refused = LinkTransfer.pushItems(out, null, Distribution.NEAREST_FIRST, IRON.copyWithCount((int) DepotStock.itemsIn(1, null) + over), both, ITEMS, true, null);
                    helper.assertValueEqual(refused.getCount(), over, "ingots a push into two hatches of one Depot is told will not fit");

                    // Two at a time, one for each pad: what both of them hold is known before either is full.
                    both.forEach(pad -> pad.link(ITEMS, TransferKind.ITEM).setKeep(3));
                    for (int slot = 0; slot < barrel.getContainerSize(); slot++) {
                        barrel.setItem(slot, IRON.copyWithCount(2));
                    }
                    LinkTransfer.moveItems(out, Distribution.EVEN_SPLIT, StoreTests.items(helper, PUSHED_INTO, Direction.SOUTH), both, ITEMS, 64);
                    helper.assertValueEqual(rig.depot().stock().items(), 3L, "ingots in a Depot whose two input pads each keep three");
                })
                .thenSucceed();
    }

    /**
     * A Depot with a Compression Add-on shows iron as ingots alone, and its blocks and nuggets go in as well. A Keep of 64 on blocks found
     * none in it, however many had gone in, and let 64 more in with every send. One pattern and the redstone reading count the same way.
     */
    @GameTest(template = FIELD)
    public static void aKeepCountsAMetalInWhicheverFormItComes(GameTestHelper helper) {
        int keep = 64;
        StoreRigs.Store rig = depot(helper, 2, StoreAddOn.COMPRESSION);
        BlockPos alone = BESIDE.getFirst();
        CrateBlockEntity crate = StoreRigs.crate(helper, alone, ItemStack.EMPTY, 0);
        BlockPos front = rig.controllerPos().north();
        LogicPadTests.pad(helper, front, Direction.SOUTH);
        LogicPadTests.pad(helper, alone.south(), Direction.NORTH);
        Container barrel = LogicPadTests.barrel(helper, PUSHED_INTO);
        helper.startSequence()
                .thenExecuteAfter(STANDS, () -> {
                    DepotStock stock = rig.depot().stock();
                    ForeignInventoryTests.topTier(helper, PUSHED_INTO.south());
                    PadChannel out = face(helper, PUSHED_INTO.south()).link(ITEMS, TransferKind.ITEM);
                    out.setRole(false, true);
                    Map<String, PadFace> doors = new LinkedHashMap<>();
                    doors.put("a Crate", face(helper, alone.south()));
                    doors.put("a Depot's front", face(helper, front, Direction.SOUTH));
                    doors.put("a Depot's hatch", into(helper, rig));
                    doors.forEach((name, pad) -> {
                        PadChannel in = pad.link(ITEMS, TransferKind.ITEM);
                        in.setRole(true, false);
                        in.setKeep(PadAction.IN, keep);
                        PadChannel level = pad.link(ITEMS, TransferKind.REDSTONE);
                        level.setSignalSource(SignalSource.STOCK);
                        level.setKeep(PadAction.OUT, 2 * keep);
                    });
                    long inDepot = 0;
                    for (ItemStack form : List.of(new ItemStack(Items.IRON_NUGGET), IRON, IRON_BLOCK)) {
                        long unit = ItemFamily.of(helper.getLevel(), form).unit(ItemFamily.of(helper.getLevel(), form).formOf(form));
                        for (int slot = 0; slot < barrel.getContainerSize(); slot++) {
                            barrel.setItem(slot, form.copyWithCount(64));
                        }
                        for (Map.Entry<String, PadFace> door : doors.entrySet()) {
                            boolean isACrate = door.getKey().equals("a Crate");
                            if (isACrate && form != IRON) {
                                continue;
                            }
                            String what = " of " + form + " behind the pad on " + door.getKey();
                            for (int send = 0; send < 3; send++) {
                                LinkTransfer.moveItems(out, Distribution.NEAREST_FIRST, StoreTests.items(helper, PUSHED_INTO, Direction.SOUTH),
                                        List.of(door.getValue()), ITEMS, 1_000);
                            }
                            DepotStock.Holding holding = held(helper, stock, form);
                            long there = isACrate ? crate.count() : holding == null ? 0 : holding.count() / unit;
                            helper.assertValueEqual(there, (long) keep, "after three sends with a Keep of " + keep + ", how many" + what);
                            IItemHandler items = door.getValue().targetItems();
                            helper.assertValueEqual(door.getValue().link(ITEMS, TransferKind.ITEM).acceptableCount(form, items), 0, "how many more a pattern may bring" + what);
                            door.getValue().filterHandler().setStackInSlot(PadFace.filterSlot(ITEMS, TransferKind.REDSTONE), StoreRigs.only(form));
                            helper.assertValueEqual(door.getValue().readSignal(ITEMS), 8, "the signal of a stock of 64 that is full at 128," + what);
                        }
                        helper.assertTrue(stock.items() > inDepot, "the rig: more iron in the Depot with every form");
                        inDepot = stock.items();
                    }
                })
                .thenSucceed();
    }

    /** What a Depot's output hatch pushes into the pad on it goes to the other receivers and not back in through the input hatch. */
    @GameTest(template = FIELD)
    public static void aDepotsPushStaysOutOfIt(GameTestHelper helper) {
        StoreRigs.Store rig = depot(helper, 2);
        ForeignInventories.DeepSlots other = ForeignInventoryTests.behindAPad(helper, PUSHED_INTO, new ForeignInventories.DeepSlots(1, 4, true));
        helper.startSequence()
                .thenExecuteAfter(STANDS, () -> {
                    rig.depot().stock().insert(IRON, 64, false);
                    PadFace pad = pushesOut(helper, rig, TransferKind.ITEM);
                    for (boolean simulate : new boolean[] {true, false}) {
                        int went = 10 - pad.pushItems(IRON.copyWithCount(10), simulate).getCount();
                        helper.assertValueEqual(went, 4, "ingots a Depot pushes through its pad where the other receiver has room for four, simulated " + simulate);
                    }
                    helper.assertValueEqual(rig.depot().stock().items(), 64L, "ingots in the Depot after a push of its own");
                    helper.assertValueEqual(other.total(), 4L, "ingots in the other receiver");
                })
                .thenSucceed();
    }

    /** The same for a tank. */
    @GameTest(template = FIELD)
    public static void aTanksPushStaysOutOfIt(GameTestHelper helper) {
        StoreRigs.Store rig = StoreRigs.tank(helper, CORNER, 3).lay(HatchKind.FLUID);
        ForeignInventories.Tanks other = ForeignInventoryTests.behindAPad(helper, PUSHED_INTO, new ForeignInventories.Tanks(4_000, FluidStack.EMPTY));
        helper.startSequence()
                .thenExecuteAfter(STANDS, () -> {
                    rig.tank().tank().fill(new FluidStack(Fluids.WATER, 20_000), FluidAction.EXECUTE);
                    PadFace pad = pushesOut(helper, rig, TransferKind.FLUID);
                    for (FluidAction action : List.of(FluidAction.SIMULATE, FluidAction.EXECUTE)) {
                        helper.assertValueEqual(pad.pushFluid(new FluidStack(Fluids.WATER, 10_000), action), 4_000,
                                "mB a tank pushes through its pad where the other receiver has room for 4,000, " + action);
                    }
                    helper.assertValueEqual(rig.tank().tank().stored(), 20_000L, "mB in the tank after a push of its own");
                    helper.assertValueEqual(other.total(), 4_000L, "mB in the other receiver");
                })
                .thenSucceed();
    }

    /** The same for a Flux Vault, whose front is a door as well. */
    @GameTest(template = FIELD)
    public static void aVaultsPushStaysOutOfIt(GameTestHelper helper) {
        StoreRigs.Store rig = StoreRigs.vault(helper, CORNER, 3);
        StoreRigs.rack(helper, rig.inside(0, 0, 0), 0);
        rig.lay(HatchKind.ENERGY);
        ForeignInventories.Battery other = ForeignInventoryTests.behindAPad(helper, PUSHED_INTO, new ForeignInventories.Battery(4_000, 0, 10_000));
        helper.startSequence()
                .thenExecuteAfter(STANDS, () -> {
                    long half = rig.vault().energyStorage().capacity() / 2;
                    rig.vault().energyStorage().setEnergy(half);
                    LogicPadTests.pad(helper, rig.controllerPos().north(), Direction.SOUTH);
                    PadFace front = face(helper, rig.controllerPos().north(), Direction.SOUTH);
                    PadFace pad = pushesOut(helper, rig, TransferKind.ENERGY, front);
                    helper.assertTrue(front.targetEnergy() != null, "the rig: a vault's front takes FE");
                    front.link(ITEMS, TransferKind.ENERGY).setRole(true, false);
                    front.link(ITEMS, TransferKind.ENERGY).setPriority(2);
                    for (boolean simulate : new boolean[] {true, false}) {
                        helper.assertValueEqual(pad.pushEnergy(10_000, simulate), 4_000,
                                "FE a vault pushes through its pad where the other receiver has room for 4,000, simulated " + simulate);
                    }
                    helper.assertValueEqual(rig.vault().energyStorage().stored(), half, "FE in the vault after a push of its own");
                    helper.assertValueEqual(other.stored(), 4_000L, "FE in the other receiver");
                })
                .thenSucceed();
    }

    /** A pad on a store's output hatch whose only receiver is the pad on its input hatch has nobody to send to, and says so. */
    @GameTest(template = FIELD, timeoutTicks = 500)
    public static void aPadWithNoReceiverButItsOwnStoreSaysSo(GameTestHelper helper) {
        StoreRigs.Store rig = depot(helper, 2);
        List<StandingPads> standing = new ArrayList<>();
        helper.startSequence()
                .thenExecuteAfter(STANDS, () -> {
                    rig.depot().stock().insert(IRON, 64, false);
                    PadChannel out = out(helper, rig, TransferKind.ITEM);
                    PadFace from = face(helper, rig.floor().east(), Direction.WEST);
                    PadFace own = into(helper, rig);
                    LogicPadTests.linkAll(helper, from, own);
                    out.setRole(false, true);
                    out.setRedstoneMode(PadAction.OUT, RedstoneMode.ALWAYS);
                    own.link(ITEMS, TransferKind.ITEM).setRole(true, false);
                    standing.add(new StandingPads(LogicPadTests.manager(helper), from.networkId()));
                })
                .thenExecuteFor(270, () -> standing.getFirst().look(LogicPadTests.manager(helper).watch(face(helper, rig.floor().east(), Direction.WEST).networkId())))
                .thenExecute(() -> {
                    BlockPos sender = helper.absolutePos(rig.floor());
                    List<StandingPads.Why> said = standing.getFirst().standing().stream()
                            .filter(pad -> pad.pad().at().pos().equals(sender) || pad.pad().at().pos().equals(helper.absolutePos(rig.floor().east())))
                            .map(StandingPads.Standing::why).toList();
                    helper.assertValueEqual(said, List.of(StandingPads.Why.NO_RECEIVER), "why the pad on the output hatch stands still");
                    helper.assertValueEqual(rig.depot().stock().items(), 64L, "ingots in the Depot meanwhile");
                })
                .thenSucceed();
    }

    /**
     * Many an autocrafter fills an inventory slot after slot and asks each slot once. With one empty slot for everything
     * a Depot has not got yet, two such things in one recipe were refused for ever: every empty Crate has a slot.
     */
    @GameTest(template = FIELD)
    public static void everyEmptyCrateHasASlot(GameTestHelper helper) {
        StoreRigs.Store rig = depot(helper, 3);
        ItemStack dirt = new ItemStack(Items.DIRT);
        ItemStack sand = new ItemStack(Items.SAND);
        helper.startSequence()
                .thenExecuteAfter(STANDS, () -> {
                    DepotStock stock = rig.depot().stock();
                    IItemHandler hatch = StoreTests.items(helper, rig.crown(), Direction.UP);
                    helper.assertTrue(!slotBySlot(hatch, true, IRON, GOLD, dirt, sand), "four new things are not promised three empty Crates");
                    helper.assertTrue(slotBySlot(hatch, true, IRON, GOLD, dirt), "three new things are promised an empty Crate each, a slot for each of them");
                    helper.assertTrue(slotBySlot(hatch, false, IRON, GOLD, dirt), "and they go in, slot after slot");
                    helper.assertValueEqual(stock.holdings().size(), 3, "kinds in the Depot after it");
                    helper.assertTrue(slotBySlot(hatch, false, dirt, IRON, GOLD), "what is there goes on into the slot it has");
                    helper.assertValueEqual(stock.items(), 6L, "things in the Depot after both");

                    stock.extract(held(helper, stock, dirt), 0, 2, false);
                    helper.assertValueEqual(stock.emptyCrates(), 1, "the rig: empty Crates with the dirt out again");
                    helper.assertTrue(!slotBySlot(hatch, true, new ItemStack(Items.STONE), sand), "one empty Crate is not promised to two new things");
                    helper.assertTrue(slotBySlot(hatch, false, sand, IRON), "one new thing goes in beside one that is there");
                })
                .thenSucceed();
    }

    /**
     * Whoever adds up what every slot takes is promised what there is room for. The empty slots all lead into the same
     * Crates, and each of them answered for all of those.
     */
    @GameTest(template = FIELD)
    public static void theSlotsOfADepotPromiseItsRoomOnce(GameTestHelper helper) {
        StoreRigs.Store rig = depot(helper, 3, StoreAddOn.COMPRESSION);
        helper.startSequence()
                .thenExecuteAfter(STANDS, () -> {
                    DepotStock stock = rig.depot().stock();
                    IItemHandler hatch = StoreTests.items(helper, rig.crown(), Direction.UP);
                    int before = ServerConfig.CRATE_ITEMS.get();
                    ServerConfig.CRATE_ITEMS.set(100);
                    try {
                        assertPromisesItsRoomOnce(helper, stock, hatch, IRON, "a thing that is new to it");
                        stock.insert(IRON, 40, false);
                        assertPromisesItsRoomOnce(helper, stock, hatch, IRON, "a thing that is there");
                        assertPromisesItsRoomOnce(helper, stock, hatch, IRON_BLOCK, "another form of a thing that is there");
                        assertPromisesItsRoomOnce(helper, stock, hatch, GOLD, "a new thing beside one that is there");
                    } finally {
                        ServerConfig.CRATE_ITEMS.set(before);
                    }
                })
                .thenSucceed();
    }

    /** A Depot remembers which of its Crates are full and looks at no others when something goes out: what comes back goes into the room it left. */
    @GameTest(template = FIELD)
    public static void aCrateThatWasFullIsFilledAgain(GameTestHelper helper) {
        StoreRigs.Store rig = depot(helper, 3);
        helper.startSequence()
                .thenExecuteAfter(STANDS, () -> {
                    DepotStock stock = rig.depot().stock();
                    int before = ServerConfig.CRATE_ITEMS.get();
                    ServerConfig.CRATE_ITEMS.set(100);
                    try {
                        int all = stock.insert(IRON, 10_000, false);
                        helper.assertTrue(all >= 300 && all < 10_000 && stock.emptyCrates() == 0, "the rig: three full Crates, " + all);
                        helper.assertValueEqual(stock.insert(IRON, 10_000, true), 0, "ingots that go into a full Depot");
                        helper.assertValueEqual(stock.extractItem(0, 10, false).getCount(), 10, "ingots out of it");
                        helper.assertValueEqual(stock.trial().put(IRON, 10_000), 10, "ingots a pattern is told go in where ten went out");
                        helper.assertValueEqual(stock.insert(IRON, 10_000, false), 10, "ingots that go in where ten went out");
                        while (stock.items() > 10) {
                            stock.extractItem(0, (int) Math.min(64, stock.items() - 10), false);
                        }
                        helper.assertValueEqual(stock.emptyCrates(), 2, "empty Crates beside one with ten ingots in it");
                        helper.assertValueEqual(stock.insert(IRON, 10_000, false), all - 10, "ingots that go in beside the last ten");
                        helper.assertValueEqual(stock.emptyCrates(), 0, "empty Crates of a full Depot");
                    } finally {
                        ServerConfig.CRATE_ITEMS.set(before);
                    }
                })
                .thenSucceed();
    }

    /** Whoever asks all slots first and fills them afterwards gets in what they said, though the first of it has a slot of its own by then. */
    @GameTest(template = FIELD)
    public static void whatTheSlotsOfADepotSaidGoesInThroughThem(GameTestHelper helper) {
        StoreRigs.Store rig = depot(helper, 3);
        helper.startSequence()
                .thenExecuteAfter(STANDS, () -> {
                    IItemHandler hatch = StoreTests.items(helper, rig.crown(), Direction.UP);
                    int before = ServerConfig.CRATE_ITEMS.get();
                    ServerConfig.CRATE_ITEMS.set(10);
                    try {
                        int[] said = IntStream.range(0, hatch.getSlots()).map(slot -> 64 - hatch.insertItem(slot, IRON.copyWithCount(64), true).getCount()).toArray();
                        helper.assertValueEqual(Arrays.stream(said).sum(), 30, "the rig: ingots three Crates of ten say they take");
                        int over = IntStream.range(0, said.length).map(slot -> hatch.insertItem(slot, IRON.copyWithCount(said[slot]), false).getCount()).sum();
                        helper.assertValueEqual(over, 0, "ingots that do not go in through the slots that said they would");
                        helper.assertValueEqual(rig.depot().stock().items(), 30L, "ingots in the Depot after it");
                    } finally {
                        ServerConfig.CRATE_ITEMS.set(before);
                    }
                })
                .thenSucceed();
    }

    private static void assertPromisesItsRoomOnce(GameTestHelper helper, DepotStock stock, IItemHandler hatch, ItemStack thing, String what) {
        int many = 10_000;
        int promised = IntStream.range(0, hatch.getSlots()).map(slot -> many - hatch.insertItem(slot, thing.copyWithCount(many), true).getCount()).sum();
        int room = stock.insert(thing, many, true);
        helper.assertTrue(room > 0 && room < many, "the rig: a room that ends, " + room);
        helper.assertValueEqual(promised, room, "how many all slots of a Depot together promise of " + what);
        int first = IntStream.range(0, hatch.getSlots()).filter(slot -> hatch.isItemValid(slot, thing)).findFirst().orElseThrow();
        helper.assertTrue(hatch.insertItem(first, thing, true).isEmpty(), "and its first slot takes one of it");
    }

    /** A block that hands on what a Depot's hatch shows is that Depot: nothing goes round through it. */
    @GameTest(template = FIELD)
    public static void aBlockThatHandsOnADepotIsThatDepot(GameTestHelper helper) {
        StoreRigs.Store rig = depot(helper, 2);
        ForeignInventoryTests.behindAPad(helper, PUSHED_INTO, new HandsOn(() -> StoreTests.items(helper, rig.crown(), Direction.UP)));
        helper.startSequence()
                .thenExecuteAfter(STANDS, () -> {
                    rig.depot().stock().insert(IRON, 64, false);
                    PadChannel out = out(helper, rig, TransferKind.ITEM);
                    int moved = LinkTransfer.moveItems(out, Distribution.NEAREST_FIRST, StoreTests.items(helper, rig.floor(), Direction.EAST),
                            List.of(face(helper, PUSHED_INTO.south())), ITEMS, 4);
                    helper.assertValueEqual(moved, 0, "ingots sent out of a Depot into a block that hands on the same Depot");
                    PadFace pad = pushesOut(helper, rig, TransferKind.ITEM);
                    for (boolean simulate : new boolean[] {true, false}) {
                        helper.assertValueEqual(pad.pushItems(IRON.copyWithCount(10), simulate).getCount(), 10,
                                "ingots left of ten that a Depot pushes into a block that hands on the same Depot, simulated " + simulate);
                    }
                    helper.assertValueEqual(rig.depot().stock().items(), 64L, "ingots in the Depot after it");
                })
                .thenSucceed();
    }

    /** The same for a tank. */
    @GameTest(template = FIELD)
    public static void aBlockThatHandsOnATankIsThatTank(GameTestHelper helper) {
        StoreRigs.Store rig = StoreRigs.tank(helper, CORNER, 3).lay(HatchKind.FLUID);
        ForeignInventoryTests.behindAPad(helper, PUSHED_INTO, new PoursOn(() -> StoreTests.fluids(helper, rig.crown(), Direction.UP)));
        helper.startSequence()
                .thenExecuteAfter(STANDS, () -> {
                    LayeredTank tank = rig.tank().tank();
                    tank.fill(new FluidStack(Fluids.WATER, 5_000), FluidAction.EXECUTE);
                    PadChannel out = out(helper, rig, TransferKind.FLUID);
                    int moved = LinkTransfer.moveFluid(out, Distribution.NEAREST_FIRST, StoreTests.fluids(helper, rig.floor(), Direction.EAST),
                            List.of(face(helper, PUSHED_INTO.south())), ITEMS, 1_000, null);
                    helper.assertValueEqual(moved, 0, "mB sent out of a tank into a block that hands on the same tank");
                    PadFace pad = pushesOut(helper, rig, TransferKind.FLUID);
                    for (FluidAction action : FluidAction.values()) {
                        helper.assertValueEqual(pad.pushFluid(new FluidStack(Fluids.WATER, 1_000), action), 0,
                                "mB a tank pushes into a block that hands on the same tank, " + action);
                    }
                    helper.assertValueEqual(tank.stored(), 5_000L, "mB in the tank after it");
                })
                .thenSucceed();
    }

    /** Another block's tanks as they are, under a name of its own. */
    private record PoursOn(Supplier<IFluidHandler> behind) implements IFluidHandler {
        @Override
        public int getTanks() {
            return behind.get().getTanks();
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            return behind.get().getFluidInTank(tank);
        }

        @Override
        public int getTankCapacity(int tank) {
            return behind.get().getTankCapacity(tank);
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            return behind.get().isFluidValid(tank, stack);
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            return behind.get().fill(resource, action);
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            return behind.get().drain(resource, action);
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            return behind.get().drain(maxDrain, action);
        }
    }

    /** Another inventory as it is, under a name of its own. */
    private record HandsOn(Supplier<IItemHandler> behind) implements IItemHandler {
        @Override
        public int getSlots() {
            return behind.get().getSlots();
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return behind.get().getStackInSlot(slot);
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            return behind.get().insertItem(slot, stack, simulate);
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return behind.get().extractItem(slot, amount, simulate);
        }

        @Override
        public int getSlotLimit(int slot) {
            return behind.get().getSlotLimit(slot);
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return behind.get().isItemValid(slot, stack);
        }
    }

    /**
     * Two pads on one block, and one of them lets less of the gold in. Which of the two the iron came through decides which is
     * asked for the gold first, and so how much of it goes: both have to be tried, whichever pad is which.
     */
    @GameTest(template = FIELD)
    public static void twoPadsWithTwoFiltersAreTwoWays(GameTestHelper helper) {
        ForeignInventories.DeepSlots block = ForeignInventoryTests.behindAPad(helper, BESIDE.getFirst(), new ForeignInventories.DeepSlots(4, 64, true));
        LogicPadTests.pad(helper, BESIDE.getFirst().above(), Direction.DOWN);
        PadFace side = face(helper, BESIDE.getFirst().south());
        PadFace top = face(helper, BESIDE.getFirst().above(), Direction.DOWN);
        PadFace door = door(helper, TransferKind.ITEM, side, top);
        ItemStack less = StoreRigs.filter(inSlot(IRON, "3"), entry(GOLD, FilterTerms.NONE.withSlots(SlotList.parse("2")).withKeep(64)));
        ItemStack all = StoreRigs.filter(inSlot(IRON, "3"), entry(GOLD, FilterTerms.NONE.withSlots(SlotList.parse("1")).withKeep(128)));
        for (boolean sideIsLess : new boolean[] {true, false}) {
            side.filterHandler().setStackInSlot(PadFace.filterSlot(ITEMS, TransferKind.ITEM), (sideIsLess ? less : all).copy());
            top.filterHandler().setStackInSlot(PadFace.filterSlot(ITEMS, TransferKind.ITEM), (sideIsLess ? all : less).copy());
            boolean went = pushes(door, IRON, GOLD.copyWithCount(128));
            helper.assertTrue(went, "iron and two stacks of gold go into a block whose two pads each let one stack in, the lesser pad at the side: " + sideIsLess);
            helper.assertValueEqual(block.total(), 129L, "things in the block after it");
            for (int slot = 0; slot < block.getSlots(); slot++) {
                block.extractItem(slot, 64, false);
            }
            helper.assertValueEqual(block.total(), 0L, "the rig: the block is empty again");
        }
        helper.succeed();
    }

    /**
     * The slots of a Depot come and go with what is in it, so the numbers in a Filter are not about them. Iron and gold that
     * both named slot 1 were planned into it, and once the iron was in the gold had no slot: half a pattern.
     */
    @GameTest(template = FIELD)
    public static void aFiltersSlotNumbersAreNotAboutADepot(GameTestHelper helper) {
        StoreRigs.Store rig = depot(helper, 3);
        helper.startSequence()
                .thenExecuteAfter(STANDS, () -> {
                    DepotStock stock = rig.depot().stock();
                    PadFace receiver = into(helper, rig);
                    PadFace door = door(helper, TransferKind.ITEM, receiver);
                    receiver.filterHandler().setStackInSlot(PadFace.filterSlot(ITEMS, TransferKind.ITEM), StoreRigs.filter(inSlot(IRON, "1"), inSlot(GOLD, "1")));
                    boolean went = pushes(door, IRON, GOLD);
                    helper.assertValueEqual(stock.items(), 2L, "things of a pattern in a Depot whose Filter names the same slot for both");
                    helper.assertTrue(went, "and the pattern counts as gone");

                    PadChannel out = out(helper, rig, TransferKind.ITEM);
                    PadFace from = face(helper, rig.floor().east(), Direction.WEST);
                    from.filterHandler().setStackInSlot(PadFace.filterSlot(ITEMS, TransferKind.ITEM), StoreRigs.filter(inSlot(GOLD, "9")));
                    LogicPadTests.barrel(helper, new BlockPos(5, 2, 6));
                    int moved = LinkTransfer.moveItems(out, Distribution.NEAREST_FIRST, StoreTests.items(helper, rig.floor(), Direction.EAST),
                            List.of(face(helper, new BlockPos(5, 2, 7))), ITEMS, 4);
                    helper.assertValueEqual(moved, 1, "things sent out of a Depot by a Filter that names gold and a slot it does not lie in");
                    helper.assertTrue(held(helper, stock, IRON).count() > 0, "and it was the gold");
                })
                .thenSucceed();
    }

    /**
     * A tank that would take the whole pattern and is short of room is a machine at work: the pattern waits for it, and is not
     * laid out over the basins on another channel.
     */
    @GameTest(template = FIELD)
    public static void aTankShortOfRoomIsWaitedFor(GameTestHelper helper) {
        StoreRigs.Store rig = StoreRigs.tank(helper, CORNER, 3).lay(HatchKind.FLUID);
        List<ForeignInventories.Tanks> basins = BESIDE.stream()
                .map(pos -> ForeignInventoryTests.behindAPad(helper, pos, new ForeignInventories.Tanks(1_000, FluidStack.EMPTY))).toList();
        helper.startSequence()
                .thenExecuteAfter(STANDS, () -> {
                    LayeredTank tank = rig.tank().tank();
                    FluidStack corium = new FluidStack(ModFluids.CORIUM.get(), 1);
                    tank.fill(corium.copyWithAmount((int) tank.room() - 500), FluidAction.EXECUTE);
                    PadFace store = into(helper, rig);
                    PadFace door = doorBeside(helper, TransferKind.FLUID, store);
                    boolean went = pours(door, 1_000);
                    helper.assertValueEqual(basins.stream().mapToLong(ForeignInventories.Tanks::total).sum(), 0L,
                            "mB of a pattern in two basins, while a tank is short of room for it");
                    helper.assertTrue(!went, "the pattern waits for the tank");
                    store.link(ITEMS, TransferKind.FLUID).setRole(false, false);
                    helper.assertTrue(pours(door, 1_000), "the rig: with no tank to wait for the two basins take a fluid each");
                    store.link(ITEMS, TransferKind.FLUID).setRole(true, false);
                    tank.drain(corium.copyWithAmount(2_000), FluidAction.EXECUTE);
                    helper.assertTrue(pours(door, 1_000), "with room in the tank the pattern goes");
                    helper.assertValueEqual(tank.room(), 500L, "mB of room in the tank after it");
                })
                .thenSucceed();
    }

    /** The same for a Depot with one empty Crate and a pattern of two things it has not got. */
    @GameTest(template = FIELD)
    public static void aDepotShortOfCratesIsWaitedFor(GameTestHelper helper) {
        StoreRigs.Store rig = depot(helper, 2);
        List<ForeignInventories.DeepSlots> stands = BESIDE.stream()
                .map(pos -> ForeignInventoryTests.behindAPad(helper, pos, new ForeignInventories.DeepSlots(1, 64, true))).toList();
        helper.startSequence()
                .thenExecuteAfter(STANDS, () -> {
                    DepotStock stock = rig.depot().stock();
                    stock.insert(new ItemStack(Items.DIRT), 64, false);
                    PadFace store = into(helper, rig);
                    PadFace door = doorBeside(helper, TransferKind.ITEM, store);
                    boolean went = pushes(door, IRON, GOLD);
                    helper.assertValueEqual(stands.stream().mapToLong(ForeignInventories.DeepSlots::total).sum(), 0L,
                            "things of a pattern on two stands, while a Depot is short of a Crate for it");
                    helper.assertTrue(!went, "the pattern waits for the Depot");
                    store.link(ITEMS, TransferKind.ITEM).setRole(false, false);
                    helper.assertTrue(pushes(door, IRON, GOLD), "the rig: with no Depot to wait for the two stands take a thing each");
                    helper.assertValueEqual(stock.items(), 64L, "things in the Depot after it");
                })
                .thenSucceed();
    }

    /**
     * A store full of other things takes nothing new, and would once they are out: it is waited for as well. One that could
     * never hold the pattern is not.
     */
    @GameTest(template = FIELD)
    public static void aDepotFullOfOtherThingsIsWaitedFor(GameTestHelper helper) {
        StoreRigs.Store rig = depot(helper, 2);
        List<ForeignInventories.DeepSlots> stands = BESIDE.stream()
                .map(pos -> ForeignInventoryTests.behindAPad(helper, pos, new ForeignInventories.DeepSlots(1, 64, true))).toList();
        helper.startSequence()
                .thenExecuteAfter(STANDS, () -> {
                    DepotStock stock = rig.depot().stock();
                    stock.insert(new ItemStack(Items.DIRT), 64, false);
                    stock.insert(new ItemStack(Items.SAND), 64, false);
                    helper.assertValueEqual(stock.emptyCrates(), 0, "the rig: empty Crates");
                    PadFace door = doorBeside(helper, TransferKind.ITEM, into(helper, rig));
                    boolean went = pushes(door, IRON, GOLD);
                    helper.assertValueEqual(stands.stream().mapToLong(ForeignInventories.DeepSlots::total).sum(), 0L,
                            "things of a pattern on two stands, while every Crate of a Depot is full of other things");
                    helper.assertTrue(!went, "the pattern waits for the Depot");
                    boolean three = pushes(door, IRON, GOLD, new ItemStack(Items.STONE));
                    helper.assertTrue(!three, "the rig: three things have no place on two stands");
                })
                .thenSucceed();
    }

    /** A Depot with one Crate never has room for two things, so nothing waits for it. */
    @GameTest(template = FIELD)
    public static void aDepotThatNeverHoldsAPatternIsNotWaitedFor(GameTestHelper helper) {
        StoreRigs.Store rig = depot(helper, 1);
        List<ForeignInventories.DeepSlots> stands = BESIDE.stream()
                .map(pos -> ForeignInventoryTests.behindAPad(helper, pos, new ForeignInventories.DeepSlots(1, 64, true))).toList();
        helper.startSequence()
                .thenExecuteAfter(STANDS, () -> {
                    rig.depot().stock().insert(new ItemStack(Items.DIRT), 64, false);
                    PadFace door = doorBeside(helper, TransferKind.ITEM, into(helper, rig));
                    helper.assertTrue(pushes(door, IRON, GOLD), "two things go on two stands past a Depot with a single Crate, which never holds both");
                    helper.assertValueEqual(stands.stream().mapToLong(ForeignInventories.DeepSlots::total).sum(), 2L, "things on the stands after it");
                })
                .thenSucceed();
    }

    /**
     * With a Compression Add-on an ingot and its block lie in one Crate, so one Crate is good for a pattern of both. One set to hold
     * fewer than nine ingots never holds the block.
     */
    @GameTest(template = FIELD)
    public static void aPatternOfOneThingInTwoFormsNeedsOneCrate(GameTestHelper helper) {
        StoreRigs.Store rig = depot(helper, 1, StoreAddOn.COMPRESSION);
        List<ForeignInventories.DeepSlots> stands = BESIDE.stream()
                .map(pos -> ForeignInventoryTests.behindAPad(helper, pos, new ForeignInventories.DeepSlots(1, 64, true))).toList();
        helper.startSequence()
                .thenExecuteAfter(STANDS, () -> {
                    rig.depot().stock().insert(new ItemStack(Items.DIRT), 64, false);
                    PadFace door = doorBeside(helper, TransferKind.ITEM, into(helper, rig));
                    boolean went = pushes(door, IRON, IRON_BLOCK);
                    helper.assertValueEqual(stands.stream().mapToLong(ForeignInventories.DeepSlots::total).sum(), 0L,
                            "an ingot and its block on two stands, while the one Crate that holds both is full of dirt");
                    helper.assertTrue(!went, "the pattern waits for the Crate");
                    int before = ServerConfig.CRATE_ITEMS.get();
                    ServerConfig.CRATE_ITEMS.set(8);
                    try {
                        helper.assertTrue(pushes(door, IRON, IRON_BLOCK), "nobody waits for a Crate of eight ingots to take a block of nine");
                    } finally {
                        ServerConfig.CRATE_ITEMS.set(before);
                    }
                })
                .thenSucceed();
    }

    /** The same for a tank that has as many fluids in it as it holds at the most. */
    @GameTest(template = FIELD)
    public static void aTankFullOfOtherFluidsIsWaitedFor(GameTestHelper helper) {
        StoreRigs.Store rig = StoreRigs.tank(helper, CORNER, 3).lay(HatchKind.FLUID);
        List<ForeignInventories.Tanks> basins = BESIDE.stream()
                .map(pos -> ForeignInventoryTests.behindAPad(helper, pos, new ForeignInventories.Tanks(1_000, FluidStack.EMPTY))).toList();
        helper.startSequence()
                .thenExecuteAfter(STANDS, () -> {
                    LayeredTank tank = rig.tank().tank();
                    int before = ServerConfig.TANK_FLUIDS.get();
                    ServerConfig.TANK_FLUIDS.set(2);
                    try {
                        tank.fill(new FluidStack(ModFluids.CORIUM.get(), 1_000), FluidAction.EXECUTE);
                        tank.fill(new FluidStack(Fluids.LAVA, 1_000), FluidAction.EXECUTE);
                        helper.assertValueEqual(tank.fill(new FluidStack(Fluids.WATER, 1_000), FluidAction.SIMULATE), 0, "the rig: mB of a third fluid");
                        PadFace door = doorBeside(helper, TransferKind.FLUID, into(helper, rig));
                        boolean went = pours(door, 1_000);
                        helper.assertValueEqual(basins.stream().mapToLong(ForeignInventories.Tanks::total).sum(), 0L,
                                "mB of a pattern in two basins, while a tank has all the fluids it holds");
                        helper.assertTrue(!went, "the pattern waits for the tank");
                    } finally {
                        ServerConfig.TANK_FLUIDS.set(before);
                    }
                })
                .thenSucceed();
    }

    /** [perf] What a pattern costs that a Depot has no room for, reached through four pads: every way is tried before it is refused. */
    @GameTest(template = FIELD)
    public static void whatAPatternCostsThatAStoreRefuses(GameTestHelper helper) {
        StoreRigs.Store rig = StoreRigs.depot(helper, CORNER, 5);
        for (int crate = 0; crate < 8; crate++) {
            StoreRigs.crate(helper, rig.inside(crate % 3, 0, crate / 3), ItemStack.EMPTY, 0);
        }
        List<BlockPos> hatches = Stream.of(new BlockPos(1, 4, 1), new BlockPos(3, 4, 1), new BlockPos(1, 4, 3), new BlockPos(3, 4, 3)).map(CORNER::offset).toList();
        hatches.forEach(pos -> helper.setBlock(pos, ModBlocks.hatch(HatchKind.ITEM, HatchDirection.INPUT, MachineTier.NONE).get()));
        rig.lay();
        ItemStack[] nine = Stream.of(Items.DIRT, Items.SAND, Items.STONE, Items.IRON_INGOT, Items.GOLD_INGOT, Items.COPPER_INGOT, Items.COAL, Items.DIAMOND, Items.STICK)
                .map(ItemStack::new).toArray(ItemStack[]::new);
        ItemStack[] eight = Arrays.copyOf(nine, 8);
        helper.startSequence()
                .thenExecuteAfter(STANDS, () -> {
                    hatches.forEach(pos -> LogicPadTests.pad(helper, pos.above(), Direction.DOWN));
                    PadFace door = door(helper, TransferKind.ITEM, hatches.stream().map(pos -> face(helper, pos.above(), Direction.DOWN)).toArray(PadFace[]::new));
                    long best = Long.MAX_VALUE;
                    for (int round = 0; round < 300; round++) {
                        long started = System.nanoTime();
                        boolean went = pushes(door, nine);
                        best = Math.min(best, System.nanoTime() - started);
                        helper.assertTrue(!went, "nine new things have no room in eight empty Crates");
                    }
                    DepotStock stock = rig.depot().stock();
                    helper.assertValueEqual(stock.items(), 0L, "things in a Depot that refused every pattern");
                    long goes = Long.MAX_VALUE;
                    for (int round = 0; round < 300; round++) {
                        long started = System.nanoTime();
                        boolean went = pushes(door, eight);
                        goes = Math.min(goes, System.nanoTime() - started);
                        helper.assertTrue(went, "eight of them have");
                        for (ItemStack thing : eight) {
                            stock.take(thing, 1, false);
                        }
                        helper.assertValueEqual(stock.emptyCrates(), 8, "the rig: empty Crates with the eight out again");
                    }
                    ActualGenerators.LOGGER.info("[perf] a pattern at a Depot with four pads, the lowest of 300 rounds: nine things refused {} us, eight taken {} us",
                            best / 1_000.0, goes / 1_000.0);
                })
                .thenSucceed();
    }

    /**
     * A pattern goes into a Depot when all of it has room there at once. The last empty Crate is for one kind and is not
     * promised to two, whatever each part is told when it asks alone.
     */
    @GameTest(template = FIELD)
    public static void allOfAPatternSharesTheRoomOfADepot(GameTestHelper helper) {
        StoreRigs.Store rig = depot(helper, 3, StoreAddOn.COMPRESSION);
        int each = (int) (DepotStock.itemsIn(3, null) / 3);
        helper.startSequence()
                .thenExecuteAfter(STANDS, () -> {
                    DepotStock stock = rig.depot().stock();
                    PadFace door = door(helper, TransferKind.ITEM, into(helper, rig));
                    helper.assertTrue(pushes(door, IRON, GOLD), "a pattern of two things a Depot has never held goes in");
                    helper.assertValueEqual(stock.items(), 2L, "things in the Depot after it");

                    stock.insert(IRON, each - 1, false);
                    stock.insert(GOLD, each - 1, false);
                    helper.assertValueEqual(stock.emptyCrates(), 1, "the rig: empty Crates beside a full one of iron and a full one of gold");
                    helper.assertTrue(!pushes(door, IRON, GOLD), "one empty Crate is not promised to iron and to gold");
                    helper.assertValueEqual(stock.items(), 2L * each, "things in the Depot after a pattern that was refused");
                    helper.assertTrue(pushes(door, IRON, IRON_BLOCK), "iron and a block of it go into the one empty Crate together");
                    helper.assertValueEqual(stock.items(), 2L * each + 10, "things in the Depot with ten ingots more");

                    stock.insert(IRON, each - 19, false);
                    helper.assertTrue(!pushes(door, IRON, IRON_BLOCK), "room for nine ingots is not promised to an ingot and to a block");
                    helper.assertValueEqual(stock.items(), 3L * each - 9, "things in the Depot with room for nine");
                    helper.assertTrue(pushes(door, IRON_BLOCK), "a block goes where nine ingots have room");
                })
                .thenSucceed();
    }

    /** The parts go in one after the other as the pattern names them, and the room is asked about in that order, whichever part is planned first. */
    @GameTest(template = FIELD)
    public static void aPatternIsPlannedInTheOrderItGoesIn(GameTestHelper helper) {
        StoreRigs.Store rig = StoreRigs.depot(helper, CORNER, 5).with(StoreAddOn.COMPRESSION);
        int each = (int) (DepotStock.itemsIn(2, null) / 2);
        crateOfIron(helper, rig.inside(0, 0, 0), each - 9);
        crateOfIron(helper, rig.inside(1, 0, 0), each);
        rig.lay(HatchKind.ITEM);
        BlockPos front = rig.controllerPos().north();
        helper.startSequence()
                .thenExecuteAfter(STANDS, () -> {
                    LogicPadTests.pad(helper, front, Direction.SOUTH);
                    PadFace ingotsOnly = face(helper, front, Direction.SOUTH);
                    PadFace door = door(helper, TransferKind.ITEM, into(helper, rig), ingotsOnly);
                    ingotsOnly.filterHandler().setStackInSlot(PadFace.filterSlot(ITEMS, TransferKind.ITEM), StoreRigs.only(Items.IRON_INGOT));
                    helper.assertValueEqual(rig.depot().stock().insert(IRON, 64, true), 9, "the rig: ingots that have room in the two Crates");
                    boolean went = pushes(door, IRON, IRON_BLOCK);
                    helper.assertValueEqual(rig.depot().stock().items(), 2L * each - 9,
                            "ingots in a Depot where an ingot takes the room of the block that comes after it");
                    helper.assertTrue(!went, "a pattern whose block has no room once its ingot is in is refused");
                })
                .thenSucceed();
    }

    /** The same for a tank: it shows one empty tank for every fluid that is new, and has one room for all of them. */
    @GameTest(template = FIELD)
    public static void allOfAPatternSharesTheRoomOfATank(GameTestHelper helper) {
        StoreRigs.Store rig = StoreRigs.tank(helper, CORNER, 3).lay(HatchKind.FLUID);
        helper.startSequence()
                .thenExecuteAfter(STANDS, () -> {
                    LayeredTank tank = rig.tank().tank();
                    PadFace door = door(helper, TransferKind.FLUID, into(helper, rig));
                    helper.assertTrue(pours(door, 1_000), "a pattern of two fluids a tank has never held goes in");
                    helper.assertValueEqual(tank.stored(), 2_000L, "mB in the tank after it");

                    tank.fill(new FluidStack(Fluids.WATER, (int) tank.room() - 1_000), FluidAction.EXECUTE);
                    helper.assertTrue(!pours(door, 1_000), "room for 1,000 mB is not promised to 1,000 mB of water and to as much lava");
                    helper.assertValueEqual(tank.room(), 1_000L, "mB of room in the tank after a pattern that was refused");
                    helper.assertTrue(pours(door, 500), "500 mB of each go into the same room");
                    helper.assertValueEqual(tank.room(), 0L, "mB of room in the tank after them");
                })
                .thenSucceed();
    }

    /** What a store says would go in beside what is still to come is what does go in, one thing after the other. */
    @GameTest(template = FIELD)
    public static void aStoresTrialComesTrue(GameTestHelper helper) {
        StoreRigs.Store rig = depot(helper, 4, StoreAddOn.COMPRESSION);
        RandomSource random = RandomSource.create(20261229);
        List<ItemStack> things = List.of(IRON, IRON_BLOCK, new ItemStack(Items.IRON_NUGGET), GOLD, new ItemStack(Items.GOLD_BLOCK), new ItemStack(Items.DIRT));
        List<FluidStack> fluids = List.of(new FluidStack(Fluids.WATER, 1), new FluidStack(Fluids.LAVA, 1), new FluidStack(ModFluids.CORIUM.get(), 1));
        helper.startSequence()
                .thenExecuteAfter(STANDS, () -> {
                    DepotStock stock = rig.depot().stock();
                    int cut = 0;
                    for (int round = 0; round < 60; round++) {
                        for (DepotStock.Holding holding : List.copyOf(stock.holdings())) {
                            stock.extract(holding, 0, random.nextInt(4) == 0 ? Integer.MAX_VALUE : random.nextInt(200_000), false);
                        }
                        StoreDoor.Trial<ItemStack> trial = stock.trial();
                        List<ItemStack> parts = new ArrayList<>();
                        List<Integer> said = new ArrayList<>();
                        for (int part = 0; part < 5; part++) {
                            ItemStack thing = things.get(random.nextInt(things.size())).copyWithCount(1 + random.nextInt(60_000));
                            parts.add(thing);
                            said.add(trial.put(thing, thing.getCount()));
                            cut += said.getLast() < thing.getCount() ? 1 : 0;
                        }
                        List<Integer> went = parts.stream().map(part -> stock.insert(part, part.getCount(), false)).toList();
                        helper.assertValueEqual(said, went, "what a Depot says goes in of " + parts + " one after the other, in round " + round);
                    }
                    helper.assertTrue(cut > 20 && cut < 280, "the rig: some of it had no room and some had, " + cut + " of 300");

                    LayeredTank tank = new LayeredTank(() -> 10_000, () -> 2, () -> {
                    });
                    for (int round = 0; round < 60; round++) {
                        tank.set(List.of());
                        tank.fill(fluids.get(random.nextInt(3)).copyWithAmount(1 + random.nextInt(4_000)), FluidAction.EXECUTE);
                        StoreDoor.Trial<FluidStack> trial = tank.trial();
                        List<FluidStack> parts = new ArrayList<>();
                        List<Integer> said = new ArrayList<>();
                        for (int part = 0; part < 4; part++) {
                            FluidStack fluid = fluids.get(random.nextInt(3)).copyWithAmount(1 + random.nextInt(4_000));
                            parts.add(fluid);
                            said.add(trial.put(fluid, fluid.getAmount()));
                        }
                        List<Integer> went = parts.stream().map(part -> tank.fill(part, FluidAction.EXECUTE)).toList();
                        helper.assertValueEqual(said, went, "what a tank for two fluids says goes in of " + parts + ", in round " + round);
                    }
                })
                .thenSucceed();
    }

    // ------------------------------------------------------------------ helpers

    /** A Depot five blocks long with so many empty Crates in it, its two hatches and these add-ons. */
    private static StoreRigs.Store depot(GameTestHelper helper, int crates, StoreAddOn... addOns) {
        StoreRigs.Store rig = StoreRigs.depot(helper, CORNER, 5).with(addOns);
        for (int crate = 0; crate < crates; crate++) {
            StoreRigs.crate(helper, rig.inside(crate % 3, 0, crate / 3), ItemStack.EMPTY, 0);
        }
        return rig.lay(HatchKind.ITEM);
    }

    /** A Crate as it comes out of a save, with more in it than one that stands alone has room for. */
    private static void crateOfIron(GameTestHelper helper, BlockPos pos, int ingots) {
        CrateBlockEntity crate = StoreRigs.crate(helper, pos, IRON, 1);
        CompoundTag saved = crate.saveWithoutMetadata(helper.getLevel().registryAccess());
        saved.putLong("Count", saved.getLong("Count") * ingots);
        crate.loadWithComponents(saved, helper.getLevel().registryAccess());
    }

    /** The pad on a store's input hatch. */
    private static PadFace into(GameTestHelper helper, StoreRigs.Store rig) {
        LogicPadTests.pad(helper, rig.crown().above(), Direction.DOWN);
        return face(helper, rig.crown().above(), Direction.DOWN);
    }

    /** The pad on its output hatch. */
    private static PadChannel out(GameTestHelper helper, StoreRigs.Store rig, TransferKind kind) {
        LogicPadTests.pad(helper, rig.floor().east(), Direction.WEST);
        return face(helper, rig.floor().east(), Direction.WEST).link(ITEMS, kind);
    }

    /** The pad on its output hatch, which hands what the store pushes on: to the pad on its own input hatch first, then to the one behind {@link #PUSHED_INTO}. */
    private static PadFace pushesOut(GameTestHelper helper, StoreRigs.Store rig, TransferKind kind, PadFace... more) {
        PadChannel out = out(helper, rig, kind);
        PadFace pad = face(helper, rig.floor().east(), Direction.WEST);
        PadFace own = into(helper, rig);
        PadFace other = face(helper, PUSHED_INTO.south());
        LogicPadTests.linkAll(helper, Stream.concat(Stream.of(pad, own, other), Arrays.stream(more)).toArray(PadFace[]::new));
        out.setRole(false, false);
        out.setPush(true);
        own.link(ITEMS, kind).setRole(true, false);
        own.link(ITEMS, kind).setPriority(1);
        other.link(ITEMS, kind).setRole(true, false);
        return pad;
    }

    /** What a Depot has of a thing; null for none. */
    private static DepotStock.@Nullable Holding held(GameTestHelper helper, DepotStock stock, ItemStack thing) {
        return stock.holdingOf(thing);
    }

    /** A pad that hands a pattern on to a store, and on another channel to the two blocks of {@link #BESIDE}. */
    private static PadFace doorBeside(GameTestHelper helper, TransferKind kind, PadFace store) {
        int channel = ITEMS + 1;
        PadFace[] beside = BESIDE.stream().map(pos -> face(helper, pos.south())).toArray(PadFace[]::new);
        PadFace door = door(helper, kind, store, beside[0], beside[1]);
        door.link(channel, kind).setRole(false, false);
        door.link(channel, kind).setPush(true);
        for (PadFace pad : beside) {
            pad.link(ITEMS, kind).setRole(false, false);
            pad.link(channel, kind).setRole(true, false);
        }
        return door;
    }

    /** An item's entry that names a slot. */
    private static FilterContents.Entry inSlot(ItemStack item, String slots) {
        return entry(item, FilterTerms.NONE.withSlots(SlotList.parse(slots)));
    }

    private static FilterContents.Entry entry(ItemStack item, FilterTerms terms) {
        return FilterContents.Entry.ofItem(item).withTerms(terms);
    }

    /**
     * Puts one thing after the other into an inventory, each into the first slot that takes some of it, and a slot that took
     * something is not asked again.
     *
     * @return whether every one of them went whole
     */
    private static boolean slotBySlot(IItemHandler into, boolean simulate, ItemStack... things) {
        List<Integer> free = new ArrayList<>(IntStream.range(0, into.getSlots()).boxed().toList());
        for (ItemStack thing : things) {
            ItemStack left = thing.copy();
            while (!left.isEmpty()) {
                ItemStack offer = left;
                Integer taker = free.stream().filter(slot -> into.insertItem(slot, offer.copy(), true).getCount() < offer.getCount()).findFirst().orElse(null);
                if (taker == null) {
                    return false;
                }
                left = into.insertItem(taker, offer.copy(), simulate);
                free.remove(taker);
            }
        }
        return true;
    }

    /** A pad that hands what is pushed into it on to these. */
    private static PadFace door(GameTestHelper helper, TransferKind kind, PadFace... receivers) {
        LogicPadTests.pad(helper, PUSHED_INTO, Direction.NORTH);
        PadFace door = face(helper, PUSHED_INTO);
        LogicPadTests.linkAll(helper, Stream.concat(Stream.of(door), Arrays.stream(receivers)).toArray(PadFace[]::new));
        door.link(ITEMS, kind).setRole(false, false);
        door.link(ITEMS, kind).setPush(true);
        for (PadFace receiver : receivers) {
            receiver.link(ITEMS, kind).setRole(true, false);
        }
        return door;
    }

    private static boolean pushes(PadFace door, ItemStack... parts) {
        return door.pushWhole(new PatternParts(List.of(parts), List.of(), List.of()), EnumSet.of(Direction.NORTH), null);
    }

    private static boolean pours(PadFace door, int each) {
        List<FluidStack> parts = List.of(new FluidStack(Fluids.WATER, each), new FluidStack(Fluids.LAVA, each));
        return door.pushWhole(new PatternParts(List.of(), parts, List.of()), EnumSet.of(Direction.NORTH), null);
    }
}
