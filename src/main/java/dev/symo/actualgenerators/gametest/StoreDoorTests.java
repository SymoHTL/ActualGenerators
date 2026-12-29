package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.logistics.Distribution;
import dev.symo.actualgenerators.logistics.LinkTransfer;
import dev.symo.actualgenerators.logistics.PadChannel;
import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.logistics.PatternParts;
import dev.symo.actualgenerators.machine.MachineTier;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.machine.multiblock.HatchDirection;
import dev.symo.actualgenerators.machine.multiblock.HatchKind;
import dev.symo.actualgenerators.machine.multiblock.StoreDoor;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModFluids;
import dev.symo.actualgenerators.storage.CrateBlockEntity;
import dev.symo.actualgenerators.storage.DepotStock;
import dev.symo.actualgenerators.storage.LayeredTank;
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
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.stream.Stream;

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
                    PadChannel out = out(helper, rig, TransferKind.FLUID);
                    int moved = LinkTransfer.moveFluid(out, Distribution.NEAREST_FIRST, StoreTests.fluids(helper, rig.floor(), Direction.EAST),
                            List.of(into(helper, rig)), ITEMS, 1_000, null);
                    helper.assertValueEqual(moved, 0, "mB a pad sends out of a tank's hatch with a Filter into the same tank");
                    helper.assertValueEqual(tank.stored(), 10_000L, "mB in the tank after it");
                })
                .thenSucceed();
    }

    /** The same for a Depot, whose output hatch shows iron as blocks when its Filter lets nothing else out. */
    @GameTest(template = FIELD)
    public static void aFilterMakesNoTwoDepotsOfOne(GameTestHelper helper) {
        StoreRigs.Store rig = depot(helper, 2);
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
                    ItemStack refused = LinkTransfer.pushItems(out, Distribution.NEAREST_FIRST, IRON.copyWithCount((int) DepotStock.itemsIn(1) + over), both, ITEMS, true, null);
                    helper.assertValueEqual(refused.getCount(), over, "ingots a push into two hatches of one Depot is told will not fit");

                    both.forEach(pad -> pad.link(ITEMS, TransferKind.ITEM).setKeep(3));
                    barrel.setItem(0, IRON.copyWithCount(64));
                    LinkTransfer.moveItems(out, Distribution.EVEN_SPLIT, StoreTests.items(helper, PUSHED_INTO, Direction.SOUTH), both, ITEMS, 64);
                    helper.assertValueEqual(rig.depot().stock().items(), 3L, "ingots in a Depot whose two input pads each keep three");
                })
                .thenSucceed();
    }

    /**
     * A pattern goes into a Depot when all of it has room there at once. Its one empty slot is for everything it has not got yet,
     * so two such things are no reason to refuse; the last empty Crate is for one kind and is not promised to two.
     */
    @GameTest(template = FIELD)
    public static void allOfAPatternSharesTheRoomOfADepot(GameTestHelper helper) {
        StoreRigs.Store rig = depot(helper, 3);
        int each = (int) (DepotStock.itemsIn(3) / 3);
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
        StoreRigs.Store rig = StoreRigs.depot(helper, CORNER, 5);
        int each = (int) (DepotStock.itemsIn(2) / 2);
        crateOfIron(helper, rig.inside(0, 0, 0), each - 9);
        crateOfIron(helper, rig.inside(1, 0, 0), each - 1);
        rig.lay(HatchKind.ITEM);
        BlockPos front = rig.controllerPos().north();
        helper.startSequence()
                .thenExecuteAfter(STANDS, () -> {
                    LogicPadTests.pad(helper, front, Direction.SOUTH);
                    PadFace ingotsOnly = face(helper, front, Direction.SOUTH);
                    PadFace door = door(helper, TransferKind.ITEM, into(helper, rig), ingotsOnly);
                    ingotsOnly.filterHandler().setStackInSlot(PadFace.filterSlot(ITEMS, TransferKind.ITEM), StoreRigs.only(Items.IRON_INGOT));
                    helper.assertValueEqual(rig.depot().stock().insert(IRON, 64, true), 10, "the rig: ingots that have room in the two Crates");
                    boolean went = pushes(door, IRON, IRON_BLOCK);
                    helper.assertValueEqual(rig.depot().stock().items(), 2L * each - 10,
                            "ingots in a Depot where an ingot takes the room of the block that comes after it");
                    helper.assertTrue(!went, "a pattern whose block has no room once its ingot is in is refused");
                })
                .thenSucceed();
    }

    /** The same for a tank: one empty tank for every fluid that is new, and one room for all of them. */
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
        StoreRigs.Store rig = depot(helper, 4);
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

    /** A Depot five blocks long with so many empty Crates in it and its two hatches. */
    private static StoreRigs.Store depot(GameTestHelper helper, int crates) {
        StoreRigs.Store rig = StoreRigs.depot(helper, CORNER, 5);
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
