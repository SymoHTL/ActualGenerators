package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.logistics.PatternParts;
import dev.symo.actualgenerators.machine.IoMode;
import dev.symo.actualgenerators.machine.MachineBlockEntity;
import dev.symo.actualgenerators.machine.Movers;
import dev.symo.actualgenerators.machine.PerTickDoors;
import dev.symo.actualgenerators.machine.RedstoneMode;
import dev.symo.actualgenerators.machine.RelativeSide;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.machine.multiblock.HatchBlockEntity;
import dev.symo.actualgenerators.machine.multiblock.HatchKind;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.storage.DepotStock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Container;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.EnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;

import static dev.symo.actualgenerators.gametest.LogicPadTests.NEAR;
import static dev.symo.actualgenerators.gametest.LogicPadTests.NEAR_PAD;
import static dev.symo.actualgenerators.gametest.LogicPadTests.SOURCE;
import static dev.symo.actualgenerators.gametest.LogicPadTests.SOURCE_PAD;

/** What our faces and hatches move beside blocks of other mods that say one thing and do another ({@link Liar}). */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class MoverTests {
    private static final int DRAWS = 20_000;
    private static final int MOVES = 6;
    private static final List<Item> THINGS = List.of(Items.FLINT, Items.ENDER_PEARL, Items.DIAMOND_SWORD);
    private static final List<Fluid> FLUIDS = List.of(Fluids.WATER, Fluids.LAVA);
    private static final int DEEP = 5_000;

    private MoverTests() {
    }

    /** Every way {@link Movers} has between a store of ours and another. */
    private enum Way {
        ITEMS_PUSHED, ITEMS_PULLED, ITEMS_HANDED_ON, FLUID_PUSHED, FLUID_PULLED, FLUID_HANDED_ON, FE_PUSHED, FE_PULLED, FE_GIVEN, FE_DRAWN
    }

    /** One store of ours and a liar, both part filled, and what lies on the floor or is still in hand. */
    private static final class Pair {
        private final RandomSource random;
        private final Liar theirs;
        private final ItemStackHandler items;
        private final FluidTank tank = new FluidTank(8_000);
        private final EnergyStorage energy = new EnergyStorage(1_000_000);
        private final Tally kept = new Tally();

        Pair(long seed) {
            random = RandomSource.create(seed);
            theirs = new Liar(random);
            items = new ItemStackHandler(1 + random.nextInt(4));
            for (int slot = 0; slot < items.getSlots(); slot++) {
                items.insertItem(slot, thing(), false);
            }
            for (int things = random.nextInt(6); things > 0; things--) {
                theirs.begin(thing());
            }
            tank.fill(fluid(), IFluidHandler.FluidAction.EXECUTE);
            theirs.fill(fluid(), IFluidHandler.FluidAction.EXECUTE);
            theirs.fill(fluid(), IFluidHandler.FluidAction.EXECUTE);
            energy.receiveEnergy(random.nextInt(1_000_000), false);
            theirs.receiveEnergy(random.nextInt(1_000_000), false);
        }

        private ItemStack thing() {
            ItemStack one = new ItemStack(THINGS.get(random.nextInt(THINGS.size())));
            return one.copyWithCount(random.nextInt(one.getMaxStackSize() + 1));
        }

        private FluidStack fluid() {
            return new FluidStack(FLUIDS.get(random.nextInt(FLUIDS.size())), 1 + random.nextInt(8_000));
        }

        Tally all() {
            Tally all = new Tally(kept);
            for (int slot = 0; slot < items.getSlots(); slot++) {
                all.add(items.getStackInSlot(slot));
            }
            theirs.items().forEach(all::add);
            all.add(tank.getFluid());
            theirs.fluids().forEach(all::add);
            all.add("FE", energy.getEnergyStored() + (long) theirs.stored());
            return all;
        }

        /** @return whether anything moved */
        boolean move(Way way) {
            return switch (way) {
                case ITEMS_PUSHED -> Movers.pushItems(items, theirs);
                case ITEMS_PULLED -> Movers.pullItems(items, theirs, kept::add);
                case ITEMS_HANDED_ON -> {
                    ItemStack made = thing();
                    kept.take(made);
                    ItemStack left = Movers.give(theirs, made);
                    kept.add(left);
                    yield left.getCount() < made.getCount();
                }
                case FLUID_PUSHED -> Movers.moveFluid(tank, theirs, true);
                case FLUID_PULLED -> Movers.moveFluid(theirs, tank, false);
                case FLUID_HANDED_ON -> {
                    FluidStack made = fluid();
                    kept.take(made);
                    FluidStack left = Movers.give(theirs, made);
                    kept.add(left);
                    yield left.getAmount() < made.getAmount();
                }
                case FE_PUSHED -> Movers.moveEnergy(energy, theirs, 1 + random.nextInt(100_000), 1 + random.nextInt(10), new PerTickDoors(),
                        Direction.UP, true) > 0;
                case FE_PULLED -> Movers.moveEnergy(theirs, energy, 1 + random.nextInt(100_000), 1 + random.nextInt(10), new PerTickDoors(),
                        Direction.UP, false) > 0;
                case FE_GIVEN -> {
                    int took = Movers.give(theirs, 1 + random.nextInt(100_000));
                    kept.add("FE", -took);
                    yield took > 0;
                }
                case FE_DRAWN -> {
                    int drawn = Movers.draw(theirs, 1 + random.nextInt(100_000));
                    kept.add("FE", drawn);
                    yield drawn > 0;
                }
            };
        }
    }

    /** Nothing is made and nothing is lost, whatever the other side answers: at the worst it lies on the floor. */
    @GameTest(template = "empty")
    public static void nothingIsMadeOrLostBesideABlockThatBreaksItsWord(GameTestHelper helper) {
        Map<Way, Integer> moved = new EnumMap<>(Way.class);
        Map<Way, String> wrong = new EnumMap<>(Way.class);
        for (int draw = 0; draw < DRAWS; draw++) {
            Pair pair = new Pair(7_919L * draw);
            for (int move = 0; move < MOVES; move++) {
                Way way = Way.values()[pair.random.nextInt(Way.values().length)];
                Tally before = pair.all();
                moved.merge(way, pair.move(way) ? 1 : 0, Integer::sum);
                Tally after = pair.all();
                if (!after.equals(before)) {
                    wrong.putIfAbsent(way, way + " " + after.since(before) + ", draw " + draw + ", beside " + pair.theirs);
                    break;
                }
            }
        }
        ActualGenerators.LOGGER.info("[random] movers beside liars: {}", moved);
        helper.assertTrue(wrong.isEmpty(), String.join("; ", wrong.values().stream().map(one -> one.substring(0, Math.min(200, one.length()))).toList()));
        for (Way way : Way.values()) {
            helper.assertTrue(moved.getOrDefault(way, 0) > DRAWS / 20, way + " moved something " + moved.get(way) + " times");
        }
        helper.succeed();
    }

    /** FE that finds no room goes back where it came from, and what that takes not is counted: the log says it once for each kind of store. */
    @GameTest(template = "empty")
    public static void feThatNobodyTakesBackIsCounted(GameTestHelper helper) {
        for (int room : new int[]{0, 30, 100, 500}) {
            EnergyStorage from = new EnergyStorage(room);
            helper.assertValueEqual(Movers.handBack(from, 100, from), Math.max(0, 100 - room), "FE gone of 100 with room for " + room);
            helper.assertValueEqual(from.getEnergyStored(), Math.min(100, room), "FE back in a store with room for " + room);
        }
        EnergyStorage giver = new EnergyStorage(1_000, 0, 1_000, 1_000);
        helper.assertValueEqual(Movers.handBack(giver, 100, giver), 100, "FE gone beside a store that only gives");
        helper.assertValueEqual(Movers.handBack(giver, 0, giver), 0, "FE gone where all found room");
        helper.succeed();
    }

    private enum Push {
        ITEMS, FLUID, FE, PATTERN
    }

    /**
     * What a pipe or an autocrafter pushes through a pad to blocks that break their word: what the pusher is told went is there,
     * and what it is told did not is not. A pattern's fluid that a block promised to take and then did not has nowhere to go
     * back to beside a barrel, and is the one thing that may be gone.
     */
    @GameTest(template = "platform")
    public static void aPushToBlocksThatBreakTheirWordIsTheOneThePusherIsTold(GameTestHelper helper) {
        List<BlockPos> blocks = List.of(NEAR, NEAR.east(), NEAR.east(2));
        helper.setBlock(SOURCE, Blocks.BARREL);
        LogicPadTests.pad(helper, SOURCE_PAD, Direction.NORTH);
        blocks.forEach(at -> ForeignInventoryTests.behindAPad(helper, at, new Liar(RandomSource.create(0))));
        LogicPadTests.linkAll(helper, SOURCE_PAD, NEAR_PAD, NEAR_PAD.east(), NEAR_PAD.east(2));
        PadFace door = LogicPadTests.face(helper, SOURCE_PAD);
        for (TransferKind kind : List.of(TransferKind.ITEM, TransferKind.FLUID, TransferKind.ENERGY)) {
            door.link(LogicPadTests.ITEMS, kind).setRole(false, false);
            door.link(LogicPadTests.ITEMS, kind).setPush(true);
            blocks.forEach(at -> LogicPadTests.face(helper, at.south()).link(LogicPadTests.ITEMS, kind).setRole(true, false));
        }
        Map<Push, Integer> went = new EnumMap<>(Push.class);
        Map<Push, String> wrong = new EnumMap<>(Push.class);
        for (int round = 0; round < DRAWS / 20; round++) {
            RandomSource random = RandomSource.create(104_729L * round);
            List<Liar> liars = blocks.stream().map(at -> ForeignInventories.install(helper, at, new Liar(random))).toList();
            for (int move = 0; move < MOVES; move++) {
                Push push = Push.values()[random.nextInt(Push.values().length)];
                Tally expected = around(helper, liars);
                boolean some = push(push, door, random, expected);
                went.merge(push, some ? 1 : 0, Integer::sum);
                Tally after = around(helper, liars);
                if (push == Push.PATTERN) {
                    FLUIDS.forEach(fluid -> expected.fallTo(after, fluid));
                }
                if (!after.equals(expected)) {
                    wrong.putIfAbsent(push, push + " " + after.since(expected) + ", round " + round + ", beside " + liars);
                    break;
                }
            }
        }
        ActualGenerators.LOGGER.info("[random] pushes to liars: {}", went);
        helper.assertTrue(wrong.isEmpty(), String.join("; ", wrong.values().stream().map(one -> one.substring(0, Math.min(240, one.length()))).toList()));
        for (Push push : Push.values()) {
            helper.assertTrue(went.getOrDefault(push, 0) > DRAWS / 200, push + " went " + went.get(push) + " times");
        }
        helper.succeed();
    }

    /** One push; what the pusher is told went is added to {@code expected}. */
    private static boolean push(Push push, PadFace door, RandomSource random, Tally expected) {
        List<ItemStack> things = new ArrayList<>();
        List<FluidStack> fluids = new ArrayList<>();
        switch (push) {
            case ITEMS -> {
                ItemStack thing = new ItemStack(THINGS.get(random.nextInt(THINGS.size())), 1 + random.nextInt(64));
                things.add(thing.copyWithCount(thing.getCount() - door.pushItems(thing.copy(), false).getCount()));
            }
            case FLUID -> {
                FluidStack fluid = new FluidStack(FLUIDS.get(random.nextInt(FLUIDS.size())), 1 + random.nextInt(8_000));
                fluids.add(fluid.copyWithAmount(door.pushFluid(fluid.copy(), IFluidHandler.FluidAction.EXECUTE)));
            }
            case FE -> {
                int sent = door.pushEnergy(1 + random.nextInt(100_000), false);
                expected.add("FE", sent);
                return sent > 0;
            }
            case PATTERN -> {
                THINGS.stream().filter(thing -> random.nextBoolean()).forEach(thing -> things.add(new ItemStack(thing, 1 + random.nextInt(20))));
                FLUIDS.stream().filter(fluid -> random.nextInt(3) == 0).forEach(fluid -> fluids.add(new FluidStack(fluid, 1 + random.nextInt(1_000))));
                PatternParts parts = new PatternParts(things.stream().map(ItemStack::copy).toList(), fluids.stream().map(FluidStack::copy).toList(), List.of());
                if (parts.isEmpty() || !door.pushWhole(parts, EnumSet.of(Direction.NORTH), null)) {
                    return false;
                }
            }
        }
        things.forEach(expected::add);
        fluids.forEach(expected::add);
        return things.stream().anyMatch(thing -> !thing.isEmpty()) || fluids.stream().anyMatch(fluid -> !fluid.isEmpty());
    }

    /** What the liars, the pusher and the floor hold. */
    private static Tally around(GameTestHelper helper, List<Liar> liars) {
        Tally all = new Tally();
        for (Liar liar : liars) {
            liar.items().forEach(all::add);
            liar.fluids().forEach(all::add);
            all.add("FE", liar.stored());
        }
        Container pusher = helper.getBlockEntity(SOURCE);
        for (int slot = 0; slot < pusher.getContainerSize(); slot++) {
            all.add(pusher.getItem(slot));
        }
        helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds().inflate(2)).forEach(entity -> all.add(entity.getItem()));
        return all;
    }

    /** A block that hands out five more than it is asked for, a stack a call, and takes nothing back. */
    private static ItemStackHandler generous(Item item) {
        ItemStackHandler store = new ItemStackHandler(1) {
            @Override
            public ItemStack extractItem(int slot, int amount, boolean simulate) {
                ItemStack there = getStackInSlot(slot);
                int given = Math.min(there.getCount(), Math.min(amount, 64) + (simulate ? 0 : 5));
                ItemStack out = there.copyWithCount(given);
                if (!simulate) {
                    setStackInSlot(slot, there.copyWithCount(there.getCount() - given));
                }
                return out;
            }

            @Override
            public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
                return stack;
            }
        };
        store.setStackInSlot(0, new ItemStack(item, DEEP));
        return store;
    }

    /** What a machine, a hatch of a machine and a hatch of a store pull past what they have room for lies on the floor beside them. */
    @GameTest(template = "field", timeoutTicks = 400)
    public static void whatABlockGivesTooMuchOfLiesOnTheFloor(GameTestHelper helper) {
        BlockPos cell = new BlockPos(3, 2, 3);
        BlockPos box = new BlockPos(8, 2, 2);
        BlockPos inlet = box.offset(0, 1, 1);
        StoreRigs.Store rig = StoreRigs.depot(helper, new BlockPos(14, 2, 2), 5);
        ItemStackHandler besideCell = generous(Items.COPPER_BLOCK);
        ItemStackHandler besideBox = generous(ModItems.IRON_DUST.get());
        ItemStackHandler besideDepot = generous(Items.FLINT);
        long[] depot = new long[1];
        helper.startSequence()
                .thenExecute(() -> {
                    helper.setBlock(cell, ModBlocks.CORROSION_CELL.get());
                    ForeignInventories.install(helper, cell.above(), besideCell);
                    MultiblockRigs.buildBox(helper, box, ModBlocks.CRUDE_BLAST_FURNACE.get(), ModBlocks.REFRACTORY_BRICKS.get(), 3, 4, 3, pos -> true);
                    helper.setBlock(inlet, ModBlocks.ITEM_INPUT_HATCH.get());
                    helper.setBlock(box.offset(2, 1, 1), ModBlocks.ITEM_OUTPUT_HATCH.get());
                    ForeignInventories.install(helper, inlet.west(), besideBox);
                    StoreRigs.crate(helper, rig.inside(0, 0, 0), new ItemStack(Items.FLINT), 1);
                    StoreRigs.crate(helper, rig.inside(1, 0, 0), new ItemStack(Items.DIRT), 1);
                    ForeignInventories.install(helper, rig.crown().above(), besideDepot);
                    rig.lay(HatchKind.ITEM);
                })
                .thenExecuteAfter(10, () -> {
                    MachineBlockEntity machine = EnergyBalanceTests.at(helper, cell, MachineBlockEntity.class);
                    // What it works on is in no slot, and this counts the slots.
                    machine.setRedstoneMode(RedstoneMode.WITH_SIGNAL);
                    for (RelativeSide side : RelativeSide.all()) {
                        machine.sideConfig().set(TransferKind.ITEM, side, IoMode.INPUT);
                    }
                    machine.sideConfig().setAuto(TransferKind.ITEM, false, true);
                    DepotStock stock = rig.depot().stock();
                    int room = stock.insert(new ItemStack(Items.FLINT), Integer.MAX_VALUE, true);
                    stock.insert(new ItemStack(Items.FLINT), room - 10, false);
                    depot[0] = flint(rig);
                    EnergyBalanceTests.at(helper, inlet, HatchBlockEntity.class).setAuto(true);
                    rig.hatch(rig.crown()).setAuto(true);
                })
                .thenExecuteAfter(80, () -> {
                    IItemHandler machine = helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, helper.absolutePos(cell), Direction.UP);
                    List<String> wrong = new ArrayList<>();
                    allThere(helper, wrong, "the Corrosion Cell", Items.COPPER_BLOCK, besideCell, in(machine, Items.COPPER_BLOCK));
                    IItemHandler hatch = EnergyBalanceTests.at(helper, inlet, HatchBlockEntity.class).items();
                    allThere(helper, wrong, "the furnace's hatch", ModItems.IRON_DUST.get(), besideBox, in(hatch, ModItems.IRON_DUST.get()));
                    allThere(helper, wrong, "the Depot's hatch", Items.FLINT, besideDepot, flint(rig) - depot[0]);
                    helper.assertTrue(wrong.isEmpty(), String.join("; ", wrong));
                })
                .thenSucceed();
    }

    private static long flint(StoreRigs.Store rig) {
        return rig.depot().stock().holdings().stream().filter(holding -> holding.family().formOf(new ItemStack(Items.FLINT)) >= 0)
                .mapToLong(DepotStock.Holding::count).sum();
    }

    private static long in(IItemHandler slots, Item item) {
        long held = 0;
        for (int slot = 0; slot < slots.getSlots(); slot++) {
            held += slots.getStackInSlot(slot).is(item) ? slots.getStackInSlot(slot).getCount() : 0;
        }
        return held;
    }

    private static void allThere(GameTestHelper helper, List<String> wrong, String who, Item item, ItemStackHandler store, long pulled) {
        int floor = helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds().inflate(2), entity -> entity.getItem().is(item))
                .stream().mapToInt(entity -> entity.getItem().getCount()).sum();
        int left = store.getStackInSlot(0).getCount();
        if (pulled <= 0 || floor <= 0 || left <= 0 || pulled + floor + left != DEEP) {
            wrong.add(who + " pulled " + pulled + " of " + DEEP + ", " + floor + " lie on the floor and " + left + " are left");
        }
    }
}
