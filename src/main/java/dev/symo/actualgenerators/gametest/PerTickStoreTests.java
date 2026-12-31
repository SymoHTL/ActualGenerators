package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.generator.AnnihilationFurnaceBlockEntity;
import dev.symo.actualgenerators.logistics.PadAction;
import dev.symo.actualgenerators.logistics.PadChannel;
import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.machine.IoMode;
import dev.symo.actualgenerators.machine.MachineBlock;
import dev.symo.actualgenerators.machine.MachineBlockEntity;
import dev.symo.actualgenerators.machine.MachineEnergyStorage;
import dev.symo.actualgenerators.machine.MachineItemHandler;
import dev.symo.actualgenerators.machine.RedstoneMode;
import dev.symo.actualgenerators.machine.RelativeSide;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.machine.multiblock.HatchBlockEntity;
import dev.symo.actualgenerators.machine.multiblock.HatchKind;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity;
import dev.symo.actualgenerators.processing.ChemicalPlantBlockEntity;
import dev.symo.actualgenerators.recipe.ChemicalRecipe;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModFluids;
import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.storage.FluxVaultBlockEntity;
import dev.symo.actualgenerators.storage.SurgeBankBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.LongSupplier;
import java.util.function.Supplier;
import java.util.stream.Stream;

/**
 * Power, items and fluids moved by a machine's own pass into, or out of, a store that takes or
 * gives a tick's worth a tick however often it is called: a cable network
 * ({@link ForeignInventories.Cable}), a belt ({@link ForeignInventories.Belt}) or a pipe
 * ({@link ForeignInventories.Pipe}).
 *
 * <p>A pass every {@code autoIoIntervalTicks} carries that many ticks' worth in as many calls,
 * which is the rate a player gets from a neighbour that takes its rate a CALL. A cable takes
 * its rate a TICK and refuses the second call, so the pass carried one tick's worth every tenth
 * tick: a Surge Bank filled a Mekanism cube through a basic cable at 330 of the cable's
 * 3,200 FE/t (2026-12-12, {@code CompatTests}). Every reading here must reach nine tenths of the
 * narrower of the door and the cable. The buffer is held full for a push and empty for a pull,
 * so the buffer is never what is read.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class PerTickStoreTests {
    private static final Logger LOG = LoggerFactory.getLogger(PerTickStoreTests.class);
    private static final String FIELD = "field";
    private static final String ARENA = "arena";
    private static final BlockPos CORNER = new BlockPos(1, 1, 1);
    /** Long enough for the first pass, and for a structure to form. */
    private static final int SETTLE = 40;
    private static final int WINDOW = 100;
    /** Machines a row of the field holds, three blocks apart so no two touch. */
    private static final int PER_ROW = 7;

    private PerTickStoreTests() {
    }

    /**
     * Every machine of ours with faces that can push power, found by a walk over the registry,
     * pushes into a cable under it half as wide as its own face.
     */
    @GameTest(template = FIELD, timeoutTicks = SETTLE + WINDOW + 40)
    public static void everyFaceThatPushesFillsACableAtTheCablesRate(GameTestHelper helper) {
        everyFace(helper, true);
    }

    /** The same for every machine with faces that can pull power, out of a cable under it. */
    @GameTest(template = FIELD, timeoutTicks = SETTLE + WINDOW + 40)
    public static void everyFaceThatPullsDrainsACableAtTheCablesRate(GameTestHelper helper) {
        everyFace(helper, false);
    }

    /**
     * Every one-block machine of ours with a tank, found by the same walk, pushes what is in it
     * into a pipe under it that takes a bucket a tick: the pass that moves a machine's own fluid.
     */
    @GameTest(template = FIELD, timeoutTicks = SETTLE + WINDOW + 40)
    public static void everyTankThatPushesFillsAPipeAtThePipesRate(GameTestHelper helper) {
        everyTank(helper, true);
    }

    /** The same for a face set to pull, its tank held empty. */
    @GameTest(template = FIELD, timeoutTicks = SETTLE + WINDOW + 40)
    public static void everyTankThatPullsDrainsAPipeAtThePipesRate(GameTestHelper helper) {
        everyTank(helper, false);
    }

    /** One-block machines with a tank, as the registry held them on 2026-12-23: the Pump and the Arc Pylon. */
    private static final int TANKS = 2;

    private static void everyTank(GameTestHelper helper, boolean push) {
        Map<String, ForeignInventories.Pipe> pipes = new LinkedHashMap<>();
        Map<String, Long> mark = new HashMap<>();
        List<Runnable> hold = new ArrayList<>();
        helper.startSequence()
                .thenExecute(() -> {
                    for (var entry : ModBlocks.BLOCKS.getEntries()) {
                        if (!(entry.get() instanceof MachineBlock)) {
                            continue;
                        }
                        BlockPos at = new BlockPos(1 + 3 * (pipes.size() % PER_ROW), 2, 2 + 3 * (pipes.size() / PER_ROW));
                        helper.setBlock(at, entry.get());
                        if (!(helper.getBlockEntity(at) instanceof MachineBlockEntity machine)
                                || machine instanceof MultiblockControllerBlockEntity || machine instanceof HatchBlockEntity
                                || machine.fluidsForSide(null) == null) {
                            helper.setBlock(at, Blocks.AIR);
                            continue;
                        }
                        IFluidHandler tank = machine.fluidsForSide(null);
                        FluidStack fluid = Stream.of(Fluids.WATER, ModFluids.LIQUID_EXPERIENCE.source().get())
                                .map(kind -> new FluidStack(kind, 1)).filter(kind -> tank.isFluidValid(0, kind)).findFirst().orElseThrow();
                        pipes.put(entry.getId().getPath(), ForeignInventories.install(helper, at.below(),
                                new ForeignInventories.Pipe(helper.getLevel()::getGameTime, PIPE, push ? FluidStack.EMPTY : fluid)));
                        machine.sideConfig().set(TransferKind.FLUID, RelativeSide.BOTTOM, push ? IoMode.OUTPUT : IoMode.INPUT);
                        machine.sideConfig().setAuto(TransferKind.FLUID, push, true);
                        hold.add(() -> {
                            if (push) {
                                tank.fill(fluid.copyWithAmount(Integer.MAX_VALUE), IFluidHandler.FluidAction.EXECUTE);
                            } else {
                                tank.drain(Integer.MAX_VALUE, IFluidHandler.FluidAction.EXECUTE);
                            }
                        });
                    }
                    hold.forEach(Runnable::run);
                })
                .thenExecuteFor(SETTLE, () -> hold.forEach(Runnable::run))
                .thenExecute(() -> pipes.forEach((name, pipe) -> mark.put(name, pipe.received + pipe.given)))
                .thenExecuteFor(WINDOW, () -> hold.forEach(Runnable::run))
                .thenExecute(() -> {
                    List<String> under = new ArrayList<>();
                    pipes.forEach((name, pipe) -> {
                        double moved = (pipe.received + pipe.given - mark.get(name)) / (double) WINDOW;
                        String row = String.format(Locale.ROOT, "%s by its own %s, a pipe of %,d mB/t: %,.0f mB/t (%.0f %%)",
                                name, push ? "push" : "pull", PIPE, moved, 100 * moved / PIPE);
                        LOG.info("[cable] {}", row);
                        if (moved < PipeBenchmark.HELD * PIPE) {
                            under.add(row);
                        }
                    });
                    helper.assertTrue(pipes.size() >= TANKS, "the walk found " + pipes.size()
                            + " machines with a tank, where there are " + TANKS);
                    helper.assertTrue(under.isEmpty(), "under " + Math.round(PipeBenchmark.HELD * 100)
                            + " % of a pipe that takes a tick's worth a tick, the fluid pass is the cap "
                            + "(MachineBlockEntity.autoIoFluids): " + String.join("; ", under));
                })
                .thenSucceed();
    }

    private static void everyFace(GameTestHelper helper, boolean push) {
        List<Reading> readings = new ArrayList<>();
        helper.startSequence()
                .thenExecute(() -> {
                    int index = 0;
                    for (var entry : ModBlocks.BLOCKS.getEntries()) {
                        if (!(entry.get() instanceof MachineBlock)) {
                            continue;
                        }
                        BlockPos at = new BlockPos(1 + 3 * (index % PER_ROW), 2, 2 + 3 * (index / PER_ROW));
                        helper.setBlock(at, entry.get());
                        BlockEntity entity = helper.getBlockEntity(at);
                        if (!(entity instanceof MachineBlockEntity machine)
                                || entity instanceof MultiblockControllerBlockEntity
                                || entity instanceof HatchBlockEntity
                                || !(push ? machine.energyStorage().canExtract() : machine.energyStorage().canReceive())) {
                            helper.setBlock(at, Blocks.AIR);
                            continue;
                        }
                        index++;
                        MachineEnergyStorage buffer = machine.energyStorage();
                        int door = machine.ownEnergyRate(push);
                        int perTick = (int) Math.max(1, Math.min(door / 2L, buffer.capacity() / 2));
                        ForeignInventories.Cable cable = ForeignInventories.install(helper, at.below(),
                                new ForeignInventories.Cable(helper.getLevel()::getGameTime, perTick));
                        machine.sideConfig().set(TransferKind.ENERGY, RelativeSide.BOTTOM,
                                push ? IoMode.OUTPUT : IoMode.INPUT);
                        machine.sideConfig().setAuto(TransferKind.ENERGY, push, true);
                        readings.add(new Reading(entry.getId().getPath(), door, cable,
                                () -> EnergyBalanceTests.at(helper, at, MachineBlockEntity.class)));
                    }
                    for (Reading reading : readings) {
                        reading.hold(push);
                    }
                })
                .thenExecuteFor(SETTLE, () -> readings.forEach(reading -> reading.hold(push)))
                .thenExecute(() -> readings.forEach(Reading::mark))
                .thenExecuteFor(WINDOW, () -> readings.forEach(reading -> reading.hold(push)))
                .thenExecute(() -> {
                    List<String> under = new ArrayList<>();
                    for (Reading reading : readings) {
                        double moved = reading.moved() / (double) WINDOW;
                        String row = String.format(Locale.ROOT,
                                "%s by its own %s through a %,d FE/t face, a cable of %,d FE/t: %,.0f FE/t (%.0f %%)",
                                reading.name, push ? "push" : "pull", reading.door, reading.cable.perTick, moved,
                                100 * moved / reading.cable.perTick);
                        LOG.info("[cable] {}", row);
                        if (moved < PipeBenchmark.HELD * reading.cable.perTick) {
                            under.add(row);
                        }
                    }
                    helper.assertTrue(readings.size() >= (push ? MOST_PUSHERS : MOST_PULLERS), String.format(Locale.ROOT,
                            "the walk found %d machines that %s power through a face, where there are %d",
                            readings.size(), push ? "push" : "pull", push ? MOST_PUSHERS : MOST_PULLERS));
                    helper.assertTrue(under.isEmpty(), "under " + Math.round(PipeBenchmark.HELD * 100)
                            + " % of a cable that takes a tick's worth a tick, the transfer pass is the cap "
                            + "(MachineBlockEntity, PerTickDoors): " + String.join("; ", under));
                })
                .thenSucceed();
    }

    /** What a machine draws out of a battery is what its buffer gets: with room for a few FE it draws those and leaves the rest where it is. */
    @GameTest(template = FIELD, timeoutTicks = SETTLE + 40)
    public static void aMachineDrawsNoMoreThanItHasRoomFor(GameTestHelper helper) {
        int few = 7;
        long stock = 1_000_000_000L;
        Map<String, ForeignInventories.Battery> batteries = new LinkedHashMap<>();
        Map<String, BlockPos> places = new LinkedHashMap<>();
        helper.startSequence()
                .thenExecute(() -> {
                    for (var entry : ModBlocks.BLOCKS.getEntries()) {
                        if (!(entry.get() instanceof MachineBlock)) {
                            continue;
                        }
                        BlockPos at = new BlockPos(1 + 3 * (places.size() % PER_ROW), 2, 2 + 3 * (places.size() / PER_ROW));
                        helper.setBlock(at, entry.get());
                        if (!(helper.getBlockEntity(at) instanceof MachineBlockEntity machine) || machine instanceof MultiblockControllerBlockEntity
                                || machine instanceof HatchBlockEntity || !machine.energyStorage().canReceive()) {
                            helper.setBlock(at, Blocks.AIR);
                            continue;
                        }
                        String name = entry.getId().getPath();
                        places.put(name, at);
                        batteries.put(name, ForeignInventories.install(helper, at.below(), new ForeignInventories.Battery(2 * stock, stock, Integer.MAX_VALUE)));
                        machine.energyStorage().setEnergy(machine.energyStorage().capacity() - few);
                        machine.sideConfig().set(TransferKind.ENERGY, RelativeSide.BOTTOM, IoMode.INPUT);
                        machine.sideConfig().setAuto(TransferKind.ENERGY, false, true);
                    }
                })
                .thenExecuteAfter(SETTLE, () -> {
                    List<String> wrong = new ArrayList<>();
                    batteries.forEach((name, battery) -> {
                        MachineEnergyStorage buffer = EnergyBalanceTests.at(helper, places.get(name), MachineBlockEntity.class).energyStorage();
                        long got = few - (buffer.capacity() - buffer.stored());
                        if (stock - battery.stored() != got || got <= 0) {
                            wrong.add(name + ": " + (stock - battery.stored()) + " out of the battery and " + got + " in the machine");
                        }
                    });
                    helper.assertTrue(places.size() >= MOST_PULLERS, "the walk found " + places.size() + " machines that pull power, where there are " + MOST_PULLERS);
                    helper.assertTrue(wrong.isEmpty(), "FE drawn by machines with room for " + few + ": " + wrong);
                })
                .thenSucceed();
    }

    /** Machines with faces that push and that pull power, as the registry held them on 2026-12-12. */
    private static final int MOST_PUSHERS = 10;
    private static final int MOST_PULLERS = 10;

    /**
     * An Annihilation Furnace's energy output hatch, its one auto flag on, into a cable past it:
     * a hatch's door is uncapped, so the cable is what it is read against.
     */
    @GameTest(template = ARENA, timeoutTicks = SETTLE + WINDOW + 80)
    public static void anEnergyOutputHatchFillsACableAtTheCablesRate(GameTestHelper helper) {
        BlockPos door = CORNER.offset(2, 4, 1);
        BlockPos controller = MultiblockRigs.controllerPos(CORNER, 3);
        hatch(helper, true, door, Direction.EAST,
                () -> EnergyBalanceTests.at(helper, controller, AnnihilationFurnaceBlockEntity.class),
                () -> {
                    MultiblockRigs.buildBox(helper, CORNER, ModBlocks.ANNIHILATION_FURNACE.get(), 3, 7, 3, pos -> true);
                    helper.setBlock(CORNER.offset(0, 4, 1), ModBlocks.ITEM_INPUT_HATCH.get());
                    helper.setBlock(door, ModBlocks.ENERGY_OUTPUT_HATCH.get());
                    helper.setBlock(CORNER.offset(1, 1, 1), ModBlocks.CORIUM.get());
                });
    }

    /** An Electric Blast Furnace's energy input hatch, out of a cable past it. */
    @GameTest(template = ARENA, timeoutTicks = SETTLE + WINDOW + 80)
    public static void anEnergyInputHatchDrainsACableAtTheCablesRate(GameTestHelper helper) {
        EnergyBalanceTests.Rig rig = EnergyBalanceTests.electricBlastFurnace(helper, CORNER, 1,
                ModBlocks.COPPER_HEATING_COIL.get());
        hatch(helper, false, MultiblockRigs.furnacePower(CORNER, 1), Direction.SOUTH, rig.machine(), rig.place());
    }

    private static void hatch(GameTestHelper helper, boolean push, BlockPos door, Direction away,
                              Supplier<? extends MachineBlockEntity> machine, Runnable build) {
        Reading[] reading = new Reading[1];
        helper.startSequence()
                .thenExecute(build)
                .thenIdle(SETTLE)
                .thenExecute(() -> {
                    MachineBlockEntity controller = machine.get();
                    helper.assertTrue(((MultiblockControllerBlockEntity) controller).structure() != null,
                            "the rig did not form");
                    int perTick = (int) Math.max(1, Math.min(40_000, controller.energyStorage().capacity() / 2));
                    ForeignInventories.Cable cable = ForeignInventories.install(helper, door.relative(away),
                            new ForeignInventories.Cable(helper.getLevel()::getGameTime, perTick));
                    EnergyBalanceTests.at(helper, door, HatchBlockEntity.class).setAuto(true);
                    reading[0] = new Reading(name(controller.getBlockState().getBlock()) + " through its "
                            + name(helper.getBlockState(door).getBlock()), controller.ownEnergyRate(push), cable, machine);
                    reading[0].hold(push);
                })
                .thenExecuteFor(SETTLE, () -> reading[0].hold(push))
                .thenExecute(() -> reading[0].mark())
                .thenExecuteFor(WINDOW, () -> reading[0].hold(push))
                .thenExecute(() -> {
                    double moved = reading[0].moved() / (double) WINDOW;
                    String row = String.format(Locale.ROOT, "%s by its own %s, a cable of %,d FE/t: %,.0f FE/t (%.0f %%)",
                            reading[0].name, push ? "push" : "pull", reading[0].cable.perTick, moved,
                            100 * moved / reading[0].cable.perTick);
                    LOG.info("[cable] {}", row);
                    helper.assertTrue(moved >= PipeBenchmark.HELD * reading[0].cable.perTick, "under "
                            + Math.round(PipeBenchmark.HELD * 100) + " % of a cable that takes a tick's worth a "
                            + "tick, the hatch's pass is the cap (HatchBlockEntity, PerTickDoors): " + row);
                })
                .thenSucceed();
    }

    /** What a belt or a pipe takes or gives a tick: well under what the hatches here hold. */
    private static final int BELT = 32;
    private static final int PIPE = 1_000;

    /** Steel held in an Electric Blast Furnace's item output hatch, out into a belt past it. */
    @GameTest(template = ARENA, timeoutTicks = 2 * SETTLE + WINDOW + 80)
    public static void anItemOutputHatchFillsABeltAtTheBeltsRate(GameTestHelper helper) {
        EnergyBalanceTests.Rig rig = EnergyBalanceTests.electricBlastFurnace(helper, CORNER, 1,
                ModBlocks.COPPER_HEATING_COIL.get());
        ForeignInventories.Belt belt = new ForeignInventories.Belt(helper.getLevel()::getGameTime, BELT, ItemStack.EMPTY);
        goods(helper, true, MultiblockRigs.furnaceOutlet(CORNER, 1), Direction.EAST, rig.machine(), rig.place(),
                belt, BELT, "items", () -> belt.received + belt.given,
                hatch -> {
                    MachineItemHandler items = hatch.items();
                    for (int slot = 0; slot < items.getSlots(); slot++) {
                        items.setStackInSlot(slot, new ItemStack(ModItems.STEEL_INGOT.get(), 64));
                    }
                });
    }

    /** Stone off a belt into an Annihilation Furnace's item input hatch, held empty. */
    @GameTest(template = ARENA, timeoutTicks = 2 * SETTLE + WINDOW + 80)
    public static void anItemInputHatchDrainsABeltAtTheBeltsRate(GameTestHelper helper) {
        BlockPos inlet = CORNER.offset(0, 4, 1);
        BlockPos controller = MultiblockRigs.controllerPos(CORNER, 3);
        ForeignInventories.Belt belt = new ForeignInventories.Belt(helper.getLevel()::getGameTime, BELT,
                new ItemStack(Items.STONE));
        goods(helper, false, inlet, Direction.WEST,
                () -> EnergyBalanceTests.at(helper, controller, AnnihilationFurnaceBlockEntity.class),
                () -> {
                    MultiblockRigs.buildBox(helper, CORNER, ModBlocks.ANNIHILATION_FURNACE.get(), 3, 7, 3, pos -> true);
                    helper.setBlock(inlet, ModBlocks.ITEM_INPUT_HATCH.get());
                    helper.setBlock(CORNER.offset(2, 4, 1), ModBlocks.ENERGY_OUTPUT_HATCH.get());
                    helper.setBlock(CORNER.offset(1, 1, 1), ModBlocks.CORIUM.get());
                },
                belt, BELT, "items", () -> belt.received + belt.given,
                hatch -> {
                    MachineItemHandler items = hatch.items();
                    for (int slot = 0; slot < items.getSlots(); slot++) {
                        items.setStackInSlot(slot, ItemStack.EMPTY);
                    }
                });
    }

    /** Water held in a Refinery's fluid output hatch, out into a pipe past it. */
    @GameTest(template = FIELD, timeoutTicks = 2 * SETTLE + WINDOW + 80)
    public static void aFluidOutputHatchFillsAPipeAtThePipesRate(GameTestHelper helper) {
        ChemicalRecipe.Kind kind = ChemicalRecipe.Kind.REFINING;
        int stop = ChemicalPlantBlockEntity.MIN_STOP;
        EnergyBalanceTests.Rig rig = EnergyBalanceTests.chemicalPlant(helper, CORNER, kind, stop);
        BlockPos door = MultiblockRigs.PlantHatches.of(CORNER, kind, stop).fluidOut();
        ForeignInventories.Pipe pipe = new ForeignInventories.Pipe(helper.getLevel()::getGameTime, PIPE, FluidStack.EMPTY);
        goods(helper, true, door, Direction.EAST, rig.machine(), rig.place(), pipe, PIPE, "mB",
                () -> pipe.received + pipe.given,
                hatch -> hatch.tank().setFluid(new FluidStack(Fluids.WATER, hatch.tank().getCapacity())));
    }

    /** Water off a pipe into the Refinery's fluid input hatch, held empty. */
    @GameTest(template = FIELD, timeoutTicks = 2 * SETTLE + WINDOW + 80)
    public static void aFluidInputHatchDrainsAPipeAtThePipesRate(GameTestHelper helper) {
        ChemicalRecipe.Kind kind = ChemicalRecipe.Kind.REFINING;
        int stop = ChemicalPlantBlockEntity.MIN_STOP;
        EnergyBalanceTests.Rig rig = EnergyBalanceTests.chemicalPlant(helper, CORNER, kind, stop);
        BlockPos door = MultiblockRigs.PlantHatches.of(CORNER, kind, stop).fluidIn();
        ForeignInventories.Pipe pipe = new ForeignInventories.Pipe(helper.getLevel()::getGameTime, PIPE,
                new FluidStack(Fluids.WATER, 1));
        goods(helper, false, door, Direction.WEST, rig.machine(), rig.place(), pipe, PIPE, "mB",
                () -> pipe.received + pipe.given,
                hatch -> hatch.tank().setFluid(FluidStack.EMPTY));
    }

    // A store's hatch holds nothing itself: what it moves is the store's, asked again every tick.

    /** Water out of a Stratum Tank's fluid output hatch into a pipe past it. */
    @GameTest(template = ARENA, timeoutTicks = 2 * SETTLE + WINDOW + 80)
    public static void aTanksOutputHatchFillsAPipeAtThePipesRate(GameTestHelper helper) {
        StoreRigs.Store rig = StoreRigs.tank(helper, CORNER, 5);
        ForeignInventories.Pipe pipe = new ForeignInventories.Pipe(helper.getLevel()::getGameTime, PIPE, FluidStack.EMPTY);
        goods(helper, true, rig.floor(), Direction.EAST, rig::tank, () -> rig.lay(HatchKind.FLUID), pipe, PIPE, "mB",
                () -> pipe.received + pipe.given,
                hatch -> rig.tank().tank().fill(new FluidStack(Fluids.WATER, Math.toIntExact(rig.tank().tankCapacity())), IFluidHandler.FluidAction.EXECUTE));
    }

    /** Water off a pipe into its fluid input hatch. */
    @GameTest(template = ARENA, timeoutTicks = 2 * SETTLE + WINDOW + 80)
    public static void aTanksInputHatchDrainsAPipeAtThePipesRate(GameTestHelper helper) {
        StoreRigs.Store rig = StoreRigs.tank(helper, CORNER, 5);
        ForeignInventories.Pipe pipe = new ForeignInventories.Pipe(helper.getLevel()::getGameTime, PIPE, new FluidStack(Fluids.WATER, 1));
        goods(helper, false, rig.crown(), Direction.UP, rig::tank, () -> rig.lay(HatchKind.FLUID), pipe, PIPE, "mB",
                () -> pipe.received + pipe.given,
                hatch -> rig.tank().tank().drain(Integer.MAX_VALUE, IFluidHandler.FluidAction.EXECUTE));
    }

    /** Stone out of a Depot's item output hatch onto a belt past it. */
    @GameTest(template = ARENA, timeoutTicks = 2 * SETTLE + WINDOW + 80)
    public static void aDepotsOutputHatchFillsABeltAtTheBeltsRate(GameTestHelper helper) {
        StoreRigs.Store rig = StoreRigs.depot(helper, CORNER, 5);
        ForeignInventories.Belt belt = new ForeignInventories.Belt(helper.getLevel()::getGameTime, BELT, ItemStack.EMPTY);
        goods(helper, true, rig.floor(), Direction.EAST, rig::depot, () -> {
            StoreRigs.crate(helper, rig.inside(0, 0, 0), ItemStack.EMPTY, 0);
            rig.lay(HatchKind.ITEM);
        }, belt, BELT, "items", () -> belt.received + belt.given,
                hatch -> rig.depot().stock().insert(new ItemStack(Items.STONE), 1_000, false));
    }

    /** Stone off a belt into its item input hatch. */
    @GameTest(template = ARENA, timeoutTicks = 2 * SETTLE + WINDOW + 80)
    public static void aDepotsInputHatchDrainsABeltAtTheBeltsRate(GameTestHelper helper) {
        StoreRigs.Store rig = StoreRigs.depot(helper, CORNER, 5);
        ForeignInventories.Belt belt = new ForeignInventories.Belt(helper.getLevel()::getGameTime, BELT, new ItemStack(Items.STONE));
        goods(helper, false, rig.crown(), Direction.UP, rig::depot, () -> {
            StoreRigs.crate(helper, rig.inside(0, 0, 0), ItemStack.EMPTY, 0);
            rig.lay(HatchKind.ITEM);
        }, belt, BELT, "items", () -> belt.received + belt.given, hatch -> {
        });
    }

    /**
     * A hatch that moves items or fluids, its one auto flag on, against a store past it that takes
     * or gives {@code perTick} a tick however often it is asked; the hatch is held full for a push
     * and empty for a pull, so what is read is the pass.
     */
    private static void goods(GameTestHelper helper, boolean push, BlockPos door, Direction away,
                              Supplier<? extends MachineBlockEntity> machine, Runnable build, Object store,
                              int perTick, String unit, LongSupplier moved, Consumer<HatchBlockEntity> hold) {
        long[] mark = new long[1];
        Runnable holdIt = () -> hold.accept(EnergyBalanceTests.at(helper, door, HatchBlockEntity.class));
        helper.startSequence()
                .thenExecute(build)
                .thenIdle(SETTLE)
                .thenExecute(() -> {
                    helper.assertTrue(((MultiblockControllerBlockEntity) machine.get()).structure() != null,
                            "the rig did not form");
                    ForeignInventories.install(helper, door.relative(away), store);
                    EnergyBalanceTests.at(helper, door, HatchBlockEntity.class).setAuto(true);
                    holdIt.run();
                })
                .thenExecuteFor(SETTLE, holdIt)
                .thenExecute(() -> mark[0] = moved.getAsLong())
                .thenExecuteFor(WINDOW, holdIt)
                .thenExecute(() -> {
                    double rate = (moved.getAsLong() - mark[0]) / (double) WINDOW;
                    String row = String.format(Locale.ROOT, "%s through its %s by its own %s, a %s of %,d %s/t: %,.1f %s/t (%.0f %%)",
                            name(machine.get().getBlockState().getBlock()), name(helper.getBlockState(door).getBlock()),
                            push ? "push" : "pull", store instanceof ForeignInventories.Pipe ? "pipe" : "belt",
                            perTick, unit, rate, unit, 100 * rate / perTick);
                    LOG.info("[cable] {}", row);
                    helper.assertTrue(rate >= PipeBenchmark.HELD * perTick, "under "
                            + Math.round(PipeBenchmark.HELD * 100) + " % of a store that takes a tick's worth a "
                            + "tick, the hatch's pass is the cap (HatchBlockEntity, PerTickDoors): " + row);
                })
                .thenSucceed();
    }

    /**
     * Why a Flux Vault can show its +/- FE/t on some ticks only: its power comes from pads, and a
     * pad sends once a Delay with that many ticks' worth: a diamond one at most every fifth tick, a
     * netherite one every tick. The vault shows what came in on each tick, true to the tick: every
     * fifth one from the one, every one from the other, and the same FE either way.
     */
    @GameTest(template = ARENA, timeoutTicks = 4 * READ + 80)
    public static void aVaultShowsAPadsSendOnTheTickItComes(GameTestHelper helper) {
        StoreRigs.Store rig = StoreRigs.vault(helper, new BlockPos(5, 1, 1), 3);
        StoreRigs.rack(helper, rig.inside(0, 0, 0), 4);
        rig.lay(HatchKind.ENERGY);
        BlockPos bank = new BlockPos(1, 1, 8);
        helper.setBlock(bank, ModBlocks.SURGE_BANK.get());
        SurgeBankBlockEntity source = EnergyBalanceTests.at(helper, bank, SurgeBankBlockEntity.class);
        LogicPadTests.openEnergy(source);
        LogicPadTests.pad(helper, bank.above(), Direction.DOWN);
        LogicPadTests.pad(helper, rig.crown().above(), Direction.DOWN);
        PadFace from = LogicPadTests.face(helper, bank.above(), Direction.DOWN);
        PadFace to = LogicPadTests.face(helper, rig.crown().above(), Direction.DOWN);
        from.upgradeHandler().setStackInSlot(PadFace.SLOT_TIER, new ItemStack(ModItems.DIAMOND_TIER_UPGRADE.get()));
        to.upgradeHandler().setStackInSlot(PadFace.SLOT_TIER, new ItemStack(ModItems.DIAMOND_TIER_UPGRADE.get()));
        PadChannel sends = from.link(0, TransferKind.ENERGY);
        List<Long> everyFifth = new ArrayList<>();
        List<Long> everyTick = new ArrayList<>();
        List<List<Long>> reading = new ArrayList<>();
        FluxVaultBlockEntity[] vault = new FluxVaultBlockEntity[1];
        // Between two ticks, where a window reads: the pads send at the very end of one, after the tests had their turn.
        Consumer<ServerTickEvent.Pre> window = tick -> reading.stream().filter(figures -> figures.size() < READ)
                .forEach(figures -> figures.add(vault[0].flow()));
        Runnable full = () -> source.energyStorage().setEnergy(source.energyStorage().capacity());
        helper.startSequence()
                .thenExecuteAfter(5, () -> {
                    sends.setRole(false, true);
                    sends.setRedstoneMode(PadAction.OUT, RedstoneMode.ALWAYS);
                    to.link(0, TransferKind.ENERGY).setRole(true, false);
                    LogicPadTests.linkAll(helper, from, to);
                    full.run();
                    vault[0] = rig.vault();
                    NeoForge.EVENT_BUS.addListener(window);
                })
                .thenExecuteFor(20, full)
                .thenExecute(() -> reading.add(everyFifth))
                .thenExecuteFor(READ + 2, full)
                .thenExecute(() -> {
                    helper.assertValueEqual(sends.delayTicks(), 5, "ticks between two sends a diamond pad starts with");
                    from.upgradeHandler().setStackInSlot(PadFace.SLOT_TIER, new ItemStack(ModItems.NETHERITE_TIER_UPGRADE.get()));
                    helper.assertValueEqual(sends.delayTicks(), 1, "and the same pad with a Netherite Upgrade");
                })
                .thenExecuteFor(20, full)
                .thenExecute(() -> reading.add(everyTick))
                .thenExecuteFor(READ + 2, full)
                .thenExecute(() -> {
                    NeoForge.EVENT_BUS.unregister(window);
                    LOG.info("[store] FE into a vault a tick, a diamond pad, every fifth tick: {}", everyFifth);
                    LOG.info("[store] FE into a vault a tick, the same pad with netherite, every tick: {}", everyTick);
                    helper.assertValueEqual(everyFifth.stream().filter(fe -> fe > 0).count(), READ / 5L, "ticks of " + READ + " with FE in them from a diamond pad");
                    helper.assertValueEqual(everyTick.stream().filter(fe -> fe > 0).count(), (long) READ, "ticks of " + READ + " with FE in them from a netherite one");
                    helper.assertValueEqual(sum(everyFifth), sum(everyTick), "FE in " + READ + " ticks, from the one and from the other");
                })
                .thenSucceed();
    }

    /** Ticks a vault's figure is read for. */
    private static final int READ = 40;

    private static long sum(List<Long> figures) {
        return figures.stream().mapToLong(Long::longValue).sum();
    }

    private static String name(net.minecraft.world.level.block.Block block) {
        return BuiltInRegistries.BLOCK.getKey(block).getPath();
    }

    /** One door read against one cable: what it is, and the cable's count at the start of the window. */
    private static final class Reading {
        final String name;
        final int door;
        final ForeignInventories.Cable cable;
        final Supplier<? extends MachineBlockEntity> machine;
        long mark;

        Reading(String name, int door, ForeignInventories.Cable cable, Supplier<? extends MachineBlockEntity> machine) {
            this.name = name;
            this.door = door;
            this.cable = cable;
            this.machine = machine;
        }

        /** The buffer full for a push and empty for a pull: what is read is the pass, never the buffer. */
        void hold(boolean push) {
            MachineEnergyStorage buffer = machine.get().energyStorage();
            buffer.setEnergy(push ? buffer.capacity() : 0);
        }

        void mark() {
            mark = cable.received + cable.given;
        }

        long moved() {
            return cable.received + cable.given - mark;
        }
    }
}
