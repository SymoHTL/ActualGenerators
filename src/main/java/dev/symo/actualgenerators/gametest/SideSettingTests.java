package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.item.FluxCrystalItem;
import dev.symo.actualgenerators.machine.IoMode;
import dev.symo.actualgenerators.machine.MachineBlockEntity;
import dev.symo.actualgenerators.machine.MachineConfigSnapshot;
import dev.symo.actualgenerators.machine.MachineTier;
import dev.symo.actualgenerators.machine.RelativeSide;
import dev.symo.actualgenerators.machine.SideConfig;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.machine.multiblock.HatchBlockEntity;
import dev.symo.actualgenerators.machine.multiblock.HatchDirection;
import dev.symo.actualgenerators.machine.multiblock.HatchKind;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity;
import dev.symo.actualgenerators.menu.Icons;
import dev.symo.actualgenerators.menu.MachineMenu;
import dev.symo.actualgenerators.processing.BlastMode;
import dev.symo.actualgenerators.processing.CrudeBlastFurnaceBlockEntity;
import dev.symo.actualgenerators.recipe.ChemicalRecipe;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.storage.SurgeBankBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * What the setting of a side does: Disabled prevents everything; None does nothing from our side, while other
 * machines and cables can do what they want; Input lets things in only, Output out only, and Both does both. Measured
 * on every block that has sides, for everything it moves through them, at every setting: somebody puts something in
 * at the side, takes something out there, and beside a neighbour that gives and takes whatever it is asked for the
 * block makes one pass of its own with its automatic input and output on.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class SideSettingTests {
    private static final String PLATFORM = "platform";
    private static final String ARENA = "arena";
    private static final String FIELD = "field";
    private static final BlockPos MACHINE = new BlockPos(2, 1, 2);
    private static final BlockPos CORNER = new BlockPos(1, 1, 1);
    private static final Direction SIDE = Direction.WEST;
    /** Ticks a laid structure has had its look at itself after. */
    private static final int STANDS = 5;

    private SideSettingTests() {
    }

    /** What went through a side: put in and taken out by somebody else, taken in and given out by the block itself. */
    private record Ways(boolean putIn, boolean takenOut, boolean pulls, boolean pushes) {
        /** Written out here, and no method of ours asked. */
        static Ways of(IoMode mode) {
            return switch (mode) {
                case DISABLED -> new Ways(false, false, false, false);
                case NONE -> new Ways(true, true, false, false);
                case INPUT -> new Ways(true, false, true, false);
                case OUTPUT -> new Ways(false, true, false, true);
                case BOTH -> new Ways(true, true, true, true);
            };
        }

        /** As far as the block has a way in and a way out for that kind at all. */
        Ways within(boolean in, boolean out) {
            return new Ways(putIn && in, takenOut && out, pulls && in, pushes && out);
        }

        @Override
        public String toString() {
            return (putIn ? "takes, " : "") + (takenOut ? "gives, " : "") + (pulls ? "pulls, " : "") + (pushes ? "pushes" : "")
                    + (equals(new Ways(false, false, false, false)) ? "nothing" : "");
        }
    }

    /** A neighbour that gives of one thing what it is asked for, takes whatever it is offered, and counts both. */
    private static final class Beside implements IItemHandler, IFluidHandler, IEnergyStorage {
        private static final int MUCH = 1_000_000;
        /** All it ever gives: a store that pulls all it can get is not full of it after one pass. */
        private static final int STOCK = 1000;
        private final ItemStack item;
        private final FluidStack fluid;
        private long gave;
        private long took;
        /** Calls of any kind. */
        private int asked;

        Beside(ItemStack item, FluidStack fluid) {
            this.item = item;
            this.fluid = fluid;
        }

        @Override
        public int getSlots() {
            asked++;
            return 2;
        }

        /** The first slot gives and the second one takes. */
        @Override
        public ItemStack getStackInSlot(int slot) {
            asked++;
            return slot == 0 ? item.copyWithCount((int) Math.min(item.getMaxStackSize(), STOCK - gave)) : ItemStack.EMPTY;
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            asked++;
            if (slot == 0) {
                return stack;
            }
            took += simulate ? 0 : stack.getCount();
            return ItemStack.EMPTY;
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            asked++;
            if (slot != 0 || item.isEmpty()) {
                return ItemStack.EMPTY;
            }
            int given = (int) Math.min(Math.min(amount, item.getMaxStackSize()), STOCK - gave);
            gave += simulate ? 0 : given;
            return item.copyWithCount(given);
        }

        @Override
        public int getSlotLimit(int slot) {
            return 64;
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return slot == 1;
        }

        @Override
        public int getTanks() {
            asked++;
            return 1;
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            asked++;
            return fluid.isEmpty() ? FluidStack.EMPTY : fluid.copyWithAmount((int) (STOCK - gave));
        }

        @Override
        public int getTankCapacity(int tank) {
            return 2 * MUCH;
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            return true;
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            asked++;
            took += action.simulate() ? 0 : resource.getAmount();
            return resource.getAmount();
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            return FluidStack.isSameFluidSameComponents(resource, fluid) ? drain(resource.getAmount(), action) : FluidStack.EMPTY;
        }

        @Override
        public FluidStack drain(int most, FluidAction action) {
            asked++;
            if (fluid.isEmpty() || most <= 0) {
                return FluidStack.EMPTY;
            }
            int given = (int) Math.min(most, STOCK - gave);
            gave += action.simulate() ? 0 : given;
            return fluid.copyWithAmount(given);
        }

        @Override
        public int receiveEnergy(int toReceive, boolean simulate) {
            asked++;
            took += simulate ? 0 : toReceive;
            return toReceive;
        }

        @Override
        public int extractEnergy(int toExtract, boolean simulate) {
            asked++;
            int given = (int) Math.min(toExtract, STOCK - gave);
            gave += simulate ? 0 : given;
            return given;
        }

        @Override
        public int getEnergyStored() {
            return MUCH;
        }

        @Override
        public int getMaxEnergyStored() {
            return 2 * MUCH;
        }

        @Override
        public boolean canExtract() {
            return true;
        }

        @Override
        public boolean canReceive() {
            return true;
        }
    }

    // ------------------------------------------------------------------ what passes

    /** Somebody else at the side of a block, through the view the game hands out there: puts something in, takes something out. */
    private static boolean putIn(ServerLevel level, BlockPos at, Direction side, TransferKind kind, ItemStack item, FluidStack fluid) {
        return switch (kind) {
            case ITEM -> level.getCapability(Capabilities.ItemHandler.BLOCK, at, side) instanceof IItemHandler view && takes(view, item, false);
            case FLUID -> level.getCapability(Capabilities.FluidHandler.BLOCK, at, side) instanceof IFluidHandler view
                    && view.fill(fluid.copyWithAmount(100), IFluidHandler.FluidAction.EXECUTE) > 0;
            default -> level.getCapability(Capabilities.EnergyStorage.BLOCK, at, side) instanceof IEnergyStorage view && view.receiveEnergy(100, false) > 0;
        };
    }

    private static boolean takenOut(ServerLevel level, BlockPos at, Direction side, TransferKind kind) {
        return switch (kind) {
            case ITEM -> level.getCapability(Capabilities.ItemHandler.BLOCK, at, side) instanceof IItemHandler view && gives(view);
            case FLUID -> level.getCapability(Capabilities.FluidHandler.BLOCK, at, side) instanceof IFluidHandler view
                    && !view.drain(100, IFluidHandler.FluidAction.EXECUTE).isEmpty();
            default -> level.getCapability(Capabilities.EnergyStorage.BLOCK, at, side) instanceof IEnergyStorage view && view.extractEnergy(100, false) > 0;
        };
    }

    private static boolean gives(IItemHandler view) {
        for (int slot = 0; slot < view.getSlots(); slot++) {
            if (!view.extractItem(slot, 1, false).isEmpty()) {
                return true;
            }
        }
        return false;
    }

    private static boolean takes(IItemHandler view, ItemStack item, boolean simulate) {
        for (int slot = 0; slot < view.getSlots(); slot++) {
            if (!item.isEmpty() && view.insertItem(slot, item.copyWithCount(1), simulate).isEmpty()) {
                return true;
            }
        }
        return false;
    }

    /** One transfer pass of its own, now. */
    private static void pass(ServerLevel level, MachineBlockEntity machine) {
        machine.requestAutoIo();
        machine.serverTick(level, machine.getBlockPos(), machine.getBlockState());
    }

    /** Hands a thing just made past its sides, as every machine does with what it makes, before any slot of its own sees it. */
    private static void handOn(MachineBlockEntity machine, Object made) {
        call(machine, "handOn", new Class<?>[]{made.getClass()}, made);
    }

    /** What the block keeps to itself, asked for by its name wherever up its line of classes it is. */
    private static @Nullable Object call(Object of, String name, Class<?>[] types, Object... with) {
        for (Class<?> type = of.getClass(); type != null; type = type.getSuperclass()) {
            try {
                Method method = type.getDeclaredMethod(name, types);
                method.setAccessible(true);
                return method.invoke(of, with);
            } catch (NoSuchMethodException elsewhere) {
                // One class further up.
            } catch (IllegalAccessException | InvocationTargetException wrong) {
                throw new GameTestAssertException(name + " of " + of + ": " + (wrong.getCause() == null ? wrong : wrong.getCause()));
            }
        }
        throw new GameTestAssertException("the rig: no " + name + " in " + of.getClass().getSimpleName());
    }

    // ------------------------------------------------------------------ machines

    /**
     * Every machine with sides of its own, every kind it moves, every setting. What a machine has no way in or out for at all (a
     * generator takes no items, a Pump makes none) is not asked of it, and that every machine with a slot or a tank had something
     * to put into it is.
     */
    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void everySideDoesWhatItIsSetToOnEveryMachine(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<String> wrong = new ArrayList<>();
        Set<String> machines = new HashSet<>();
        int cases = 0;
        for (var entry : ModBlocks.BLOCKS.getEntries()) {
            Block block = entry.get();
            if (!(fresh(helper, block) instanceof MachineBlockEntity first) || first instanceof HatchBlockEntity
                    || first instanceof MultiblockControllerBlockEntity) {
                continue;
            }
            String name = entry.getId().getPath();
            IItemHandler inputs = (IItemHandler) call(first, "autoInputHandler", new Class<?>[0]);
            IItemHandler outputs = (IItemHandler) call(first, "autoOutputHandler", new Class<?>[0]);
            IFluidHandler tank = first.fluidsForSide(null);
            ItemStack item = inputs == null || inputs.getSlots() == 0 ? ItemStack.EMPTY : somethingFor(helper, inputs);
            FluidStack fluid = tank == null ? FluidStack.EMPTY : somethingFor(tank);
            for (TransferKind kind : TransferKind.material()) {
                boolean in = switch (kind) {
                    case ITEM -> inputs != null && inputs.getSlots() > 0;
                    case FLUID -> tank != null;
                    default -> true;
                };
                boolean out = switch (kind) {
                    case ITEM -> outputs != null && outputs.getSlots() > 0;
                    case FLUID -> tank != null;
                    default -> true;
                };
                if (!in && !out) {
                    continue;
                }
                machines.add(name + " " + kind.name().toLowerCase(Locale.ROOT));
                for (IoMode mode : IoMode.values()) {
                    cases++;
                    Beside beside = new Beside(item, fluid);
                    MachineBlockEntity machine = set(helper, block, kind, mode);
                    boolean put = in && putIn(level, machine.getBlockPos(), SIDE, kind, item, fluid);
                    machine = set(helper, block, kind, mode);
                    fill(machine, kind, fluid);
                    boolean taken = takenOut(level, machine.getBlockPos(), SIDE, kind);
                    machine = set(helper, block, kind, mode);
                    ForeignInventories.install(helper, MACHINE.relative(SIDE), beside);
                    beside.asked = 0;
                    fill(machine, kind, fluid);
                    pass(level, machine);
                    Ways found = new Ways(put, taken, beside.gave > 0, beside.took > 0);
                    Ways wanted = Ways.of(mode).within(in, out);
                    String what = name + ", " + kind + " at a side set to " + mode;
                    if (!found.equals(wanted)) {
                        wrong.add(what + ": " + found + ", and it should be " + wanted);
                    }
                    if (out && kind != TransferKind.ENERGY) {
                        beside.took = 0;
                        handOn(machine, kind == TransferKind.ITEM ? new ItemStack(Items.COBBLESTONE, 3) : fluid.copyWithAmount(10));
                        if (beside.took > 0 != wanted.pushes()) {
                            wrong.add(what + ": what it has just made " + (beside.took > 0 ? "goes" : "does not go") + " straight out there");
                        }
                    }
                    if (!wanted.pulls() && !wanted.pushes() && beside.asked > 0) {
                        wrong.add(what + ": its own pass asked the neighbour " + beside.asked + " times, for nothing");
                    }
                }
            }
        }
        verdict(helper, wrong, cases, "settings of " + machines.size() + " kinds on machines");
        helper.assertTrue(machines.size() > 20, "the walk found the machines and what they move: " + machines);
        helper.succeed();
    }

    /** The block laid anew with nothing beside it, so nothing of the last case is left in it. */
    private static @Nullable BlockEntity fresh(GameTestHelper helper, Block block) {
        helper.setBlock(MACHINE.relative(SIDE), Blocks.AIR);
        helper.setBlock(MACHINE, Blocks.AIR);
        if (!block.defaultBlockState().hasBlockEntity()) {
            return null;
        }
        helper.setBlock(MACHINE, block);
        return helper.getBlockEntity(MACHINE);
    }

    /** The one side set so and every other one shut, for this kind and for the others, and the machine told to move it both ways itself. */
    private static MachineBlockEntity set(GameTestHelper helper, Block block, TransferKind kind, IoMode mode) {
        if (!(fresh(helper, block) instanceof MachineBlockEntity machine)) {
            throw new GameTestAssertException("the rig: " + block + " is no machine");
        }
        SideConfig sides = machine.sideConfig();
        for (TransferKind each : TransferKind.material()) {
            sides.setAll(each, IoMode.DISABLED);
            sides.setAuto(each, true, true);
            sides.setAuto(each, false, true);
        }
        sides.set(kind, RelativeSide.fromDirection(machine.facing(), SIDE), mode);
        machine.invalidateCapabilitiesOnSideChange();
        return machine;
    }

    /** Something to give out, and room for more. */
    private static void fill(MachineBlockEntity machine, TransferKind kind, FluidStack fluid) {
        machine.energyStorage().setEnergy(machine.energyStorage().capacity() / 2);
        if (kind == TransferKind.ITEM && call(machine, "autoOutputHandler", new Class<?>[0]) instanceof IItemHandlerModifiable outputs) {
            outputs.setStackInSlot(0, new ItemStack(Items.COBBLESTONE, 8));
        }
        if (kind == TransferKind.FLUID) {
            IFluidHandler tank = machine.fluidsForSide(null);
            tank.fill(fluid.copyWithAmount(tank.getTankCapacity(0) / 2), IFluidHandler.FluidAction.EXECUTE);
        }
    }

    private static ItemStack somethingFor(GameTestHelper helper, IItemHandler inputs) {
        List<ItemStack> tried = new ArrayList<>(List.of(EnergyBalanceTests.book(helper, Enchantments.SHARPNESS, 1)));
        ItemStack crystal = ModItems.LEAD_FLUX_CRYSTAL.toStack();
        tried.add(FluxCrystalItem.withEnergy(crystal, 1, FluxCrystalItem.capacity(crystal) / 2));
        BuiltInRegistries.ITEM.forEach(item -> tried.add(new ItemStack(item)));
        return tried.stream().filter(stack -> takes(inputs, stack, true)).findFirst()
                .orElseThrow(() -> new GameTestAssertException("the rig: nothing goes into " + inputs));
    }

    private static FluidStack somethingFor(IFluidHandler tank) {
        return BuiltInRegistries.FLUID.stream().filter(fluid -> fluid != Fluids.EMPTY && fluid.isSource(fluid.defaultFluidState()))
                .map(fluid -> new FluidStack(fluid, 1000)).filter(stack -> tank.fill(stack, IFluidHandler.FluidAction.SIMULATE) > 0).findFirst()
                .orElseThrow(() -> new GameTestAssertException("the rig: nothing goes into the tank of " + tank));
    }

    private static void verdict(GameTestHelper helper, List<String> wrong, int cases, String what) {
        wrong.forEach(line -> ActualGenerators.LOGGER.info("[sides] {}", line));
        ActualGenerators.LOGGER.info("[sides] {} {} looked at, {} wrong", cases, what, wrong.size());
        // A gametest's message goes into a book, which takes 1,024 characters: the list is in the log.
        helper.assertTrue(wrong.isEmpty(), wrong.size() + " things wrong in " + cases + " " + what + ", every one in the log as [sides]; the first: "
                + (wrong.isEmpty() ? "" : wrong.getFirst()));
    }

    // ------------------------------------------------------------------ hatches

    /** A hatch of a structure that stands, and the face of it that looks out. */
    private record Door(BlockPos at, Direction away, HatchKind kind, HatchDirection direction) {
    }

    /**
     * Every hatch with slots or a tank of its own and the one that lets power in, in a Refinery, at every setting a Config Card can
     * bring: a hatch goes one way, so whatever the card says, it is shut, open that way, or left to others that way.
     */
    @GameTest(template = FIELD, timeoutTicks = 200)
    public static void everyFaceOfAHatchDoesWhatItIsSetToInARefinery(GameTestHelper helper) {
        ChemicalRecipe.Kind kind = ChemicalRecipe.Kind.REFINING;
        List<Door> doors = MultiblockRigs.PlantHatches.of(CORNER, kind, 1).doors().stream()
                .map(door -> new Door(door.at(), door.away(), door.kind(), door.direction())).toList();
        MultiblockRigs.buildPlant(helper, CORNER, kind, 1, pos -> doors.stream().noneMatch(door -> door.at().equals(pos)));
        // No recipe there asks for the neighbour's cobblestone, and a hatch pulls nothing else: the furnace below smelts it.
        hatchesDo(helper, MultiblockRigs.plantController(CORNER, kind, 1), doors, true, HatchKind.ITEM);
    }

    /** What the Refinery has not: a hatch that pulls cobblestone, which a blast furnace set to smelting does. */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void everyFaceOfAHatchDoesWhatItIsSetToInAFurnace(GameTestHelper helper) {
        smelter(helper, CORNER);
        hatchesDo(helper, MultiblockRigs.controllerPos(CORNER, 3), List.of(smeltersDoor(CORNER)), false, null);
    }

    /** And one that lets out the power it makes. */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void everyFaceOfAHatchDoesWhatItIsSetToInATap(GameTestHelper helper) {
        MultiblockRigs.buildTap(helper, CORNER, TAP_SIDE, TAP_SIDE, pos -> true);
        hatchesDo(helper, MultiblockRigs.tapPos(CORNER, TAP_SIDE, TAP_SIDE), List.of(tapsDoor(CORNER)), false, null);
    }

    private static final int TAP_SIDE = 5;

    /** A Crude Blast Furnace set to smelting, which wants cobblestone. */
    private static void smelter(GameTestHelper helper, BlockPos corner) {
        MultiblockRigs.buildBox(helper, corner, ModBlocks.CRUDE_BLAST_FURNACE.get(), 3, 3, 3, pos -> true);
        EnergyBalanceTests.at(helper, MultiblockRigs.controllerPos(corner, 3), CrudeBlastFurnaceBlockEntity.class).setMode(BlastMode.SMELTING);
    }

    private static Door smeltersDoor(BlockPos corner) {
        return new Door(corner.offset(0, 1, 1), Direction.WEST, HatchKind.ITEM, HatchDirection.INPUT);
    }

    private static Door tapsDoor(BlockPos corner) {
        return new Door(MultiblockRigs.capCentre(corner, TAP_SIDE, TAP_SIDE).east(), Direction.EAST, HatchKind.ENERGY, HatchDirection.OUTPUT);
    }

    /** The hatches of the three stores hold nothing: they are doors into the store, and into all of it at once. */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void everyFaceOfAHatchDoesWhatItIsSetToInADepot(GameTestHelper helper) {
        StoreRigs.Store store = StoreRigs.depot(helper, CORNER, 3);
        StoreRigs.crate(helper, store.inside(0, 0, 0), new ItemStack(Items.COBBLESTONE), 64);
        hatchesOf(helper, store, HatchKind.ITEM);
    }

    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void everyFaceOfAHatchDoesWhatItIsSetToInAStratumTank(GameTestHelper helper) {
        hatchesOf(helper, StoreRigs.tank(helper, CORNER, 3), HatchKind.FLUID);
    }

    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void everyFaceOfAHatchDoesWhatItIsSetToInAFluxVault(GameTestHelper helper) {
        StoreRigs.Store store = StoreRigs.vault(helper, CORNER, 3);
        StoreRigs.rack(helper, store.inside(0, 0, 0), 0);
        hatchesOf(helper, store, HatchKind.ENERGY);
    }

    private static void hatchesOf(GameTestHelper helper, StoreRigs.Store store, HatchKind kind) {
        store.lay(kind);
        hatchesDo(helper, store.controllerPos(), List.of(new Door(store.crown(), Direction.UP, kind, HatchDirection.INPUT),
                new Door(store.floor(), Direction.EAST, kind, HatchDirection.OUTPUT)), false, null);
    }

    /**
     * @param makes  whether the structure makes things, which its output hatches bring straight out
     * @param noPull the kind whose input hatch pulls nothing there, since no recipe of the structure asks for what the neighbour has
     */
    private static void hatchesDo(GameTestHelper helper, BlockPos controllerPos, List<Door> doors, boolean makes, @Nullable HatchKind noPull) {
        ServerLevel level = helper.getLevel();
        for (Door door : doors) {
            helper.setBlock(door.at(), ModBlocks.hatch(door.kind(), door.direction(), MachineTier.NONE).get());
        }
        helper.startSequence()
                .thenExecuteAfter(STANDS, () -> {
                    MultiblockControllerBlockEntity controller = EnergyBalanceTests.at(helper, controllerPos, MultiblockControllerBlockEntity.class);
                    helper.assertTrue(controller.isFormed(), "the rig: the structure stands");
                    List<String> wrong = new ArrayList<>();
                    int cases = 0;
                    for (Door door : doors) {
                        HatchBlockEntity hatch = EnergyBalanceTests.at(helper, door.at(), HatchBlockEntity.class);
                        boolean in = door.direction() == HatchDirection.INPUT;
                        IoMode own = in ? IoMode.INPUT : IoMode.OUTPUT;
                        for (IoMode mode : IoMode.values()) {
                            cases++;
                            String what = hatch.getBlockState().getBlock().getName().getString() + ", its sides set to " + mode + " by a card";
                            card(mode).applyTo(hatch);
                            IoMode due = mode == IoMode.DISABLED || mode == IoMode.NONE ? mode : own;
                            if (hatch.mode(door.away()) != due || !hatch.auto()) {
                                wrong.add(what + ": it is " + hatch.mode(door.away()) + (hatch.auto() ? "" : ", not automatic")
                                        + ", and it should be " + due);
                            }
                            HatchBlockEntity loaded = new HatchBlockEntity(hatch.getBlockPos(), hatch.getBlockState());
                            loaded.loadWithComponents(hatch.saveWithoutMetadata(level.registryAccess()), level.registryAccess());
                            if (loaded.mode(door.away()) != hatch.mode(door.away())) {
                                wrong.add(what + ": a save makes " + loaded.mode(door.away()) + " of " + hatch.mode(door.away()));
                            }
                            Ways wanted = Ways.of(due).within(in, !in);
                            wanted = new Ways(wanted.putIn(), wanted.takenOut(), wanted.pulls() && door.kind() != noPull, wanted.pushes());
                            Beside beside = new Beside(new ItemStack(Items.COBBLESTONE), new FluidStack(Fluids.WATER, 1000));
                            Ways found = through(helper, controller, door, hatch, beside);
                            if (!found.equals(wanted)) {
                                wrong.add(what + ": " + found + ", and it should be " + wanted);
                            }
                            if (!Ways.of(due).pulls() && !Ways.of(due).pushes() && beside.asked > 0) {
                                wrong.add(what + ": the pass asked the neighbour " + beside.asked + " times, for nothing");
                            }
                            if (makes && !in) {
                                beside.took = 0;
                                handOn(controller, door.kind() == HatchKind.ITEM ? new ItemStack(Items.COBBLESTONE, 3) : beside.fluid.copyWithAmount(10));
                                if (beside.took > 0 != wanted.pushes()) {
                                    wrong.add(what + ": what the structure has just made " + (beside.took > 0 ? "goes" : "does not go")
                                            + " straight out there");
                                }
                            }
                        }
                    }
                    verdict(helper, wrong, cases, "settings of hatches");
                })
                .thenSucceed();
    }

    /**
     * A controller's faces move nothing and no window sets them. A Config Card of a machine opened them all the same until
     * 2026-12-29, for good: neither a card nor a world of then does any more, and a controller's card shuts no machine.
     */
    @GameTest(template = FIELD)
    public static void nothingOpensTheSidesOfAController(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        int controllers = 0;
        for (var entry : ModBlocks.BLOCKS.getEntries()) {
            if (!(fresh(helper, entry.get()) instanceof MultiblockControllerBlockEntity controller)) {
                continue;
            }
            controllers++;
            String name = entry.getId().getPath();
            card(IoMode.BOTH).applyTo(controller);
            if (isOpen(controller)) {
                wrong.add(name + ": a Config Card opened it");
            }
            var registries = helper.getLevel().registryAccess();
            var saved = controller.saveWithoutMetadata(registries);
            SideConfig open = SideConfig.empty();
            open.loadOrdinals(card(IoMode.BOTH).sideModes());
            helper.assertTrue(saved.contains("Sides"), "the rig: the sides are saved under another name");
            saved.put("Sides", open.save());
            controller.loadWithComponents(saved, registries);
            if (isOpen(controller)) {
                wrong.add(name + ": it is open after a load of a world where a card had opened it");
            }
            MachineConfigSnapshot itsCard = MachineConfigSnapshot.copyOf(controller);
            MachineBlockEntity machine = set(helper, ModBlocks.RESONANCE_CRUSHER.get(), TransferKind.ITEM, IoMode.BOTH);
            itsCard.applyTo(machine);
            if (!isOpen(machine)) {
                wrong.add(name + ": its card shut a machine");
            }
        }
        helper.assertTrue(controllers > 10, "the walk found the controllers: " + controllers);
        verdict(helper, wrong, controllers * 3, "ways to set the sides of a controller");
        helper.succeed();
    }

    private static boolean isOpen(MachineBlockEntity machine) {
        for (TransferKind kind : TransferKind.material()) {
            for (RelativeSide side : RelativeSide.all()) {
                if (machine.sideConfig().get(kind, side) != IoMode.DISABLED) {
                    return true;
                }
            }
        }
        return false;
    }

    /** What a Config Card brings that was held to a machine with every side set so and everything automatic. */
    private static MachineConfigSnapshot card(IoMode mode) {
        SideConfig sides = SideConfig.empty();
        for (TransferKind kind : TransferKind.material()) {
            sides.setAll(kind, mode);
            sides.setAuto(kind, true, true);
            sides.setAuto(kind, false, true);
        }
        return new MachineConfigSnapshot(sides.toOrdinals(), 0, List.of());
    }

    /** Empty for what comes in and full for what goes out, each by somebody else and by the pass of the structure. */
    private static Ways through(GameTestHelper helper, MultiblockControllerBlockEntity controller, Door door, HatchBlockEntity hatch, Beside beside) {
        ServerLevel level = helper.getLevel();
        BlockPos at = hatch.getBlockPos();
        TransferKind kind = hatch.transferKind();
        helper.setBlock(door.at().relative(door.away()), Blocks.AIR);
        hold(controller, hatch, false);
        boolean put = putIn(level, at, door.away(), kind, beside.item, beside.fluid);
        hold(controller, hatch, true);
        boolean taken = takenOut(level, at, door.away(), kind);
        ForeignInventories.install(helper, door.at().relative(door.away()), beside);
        beside.asked = 0;
        hold(controller, hatch, false);
        pass(level, controller);
        hold(controller, hatch, true);
        pass(level, controller);
        return new Ways(put, taken, beside.gave > 0, beside.took > 0);
    }

    /** The hatch with something in it to give or with nothing; what is behind it always has something, and room for more. */
    private static void hold(MultiblockControllerBlockEntity controller, HatchBlockEntity hatch, boolean something) {
        controller.energyStorage().setEnergy(controller.energyStorage().capacity() / 2);
        IEnergyStorage power = controller.hatchEnergy();
        if (power != null && power.canReceive() && power.getEnergyStored() < 100_000) {
            power.receiveEnergy(100_000, false);
        }
        if (hatch.kind() == HatchKind.ITEM) {
            for (int slot = 0; slot < hatch.items().getSlots(); slot++) {
                hatch.items().setStackInSlot(slot, slot == 0 && something ? new ItemStack(Items.COBBLESTONE, 8) : ItemStack.EMPTY);
            }
        } else if (hatch.kind() == HatchKind.FLUID) {
            hatch.tank().drain(Integer.MAX_VALUE, IFluidHandler.FluidAction.EXECUTE);
            if (something) {
                hatch.tank().fill(new FluidStack(Fluids.WATER, 1000), IFluidHandler.FluidAction.EXECUTE);
            }
        }
    }

    // ------------------------------------------------------------------ another store behind the same block

    /**
     * What {@link ForeignInventoryTests#aNeighbourThatOffersAnotherStoreIsAskedAgainByEveryDoor} walks: every machine with sides of
     * its own and every kind it moves, beside a block that offered nothing and then a store, and one that offered a store and then
     * nothing, each told by a block update alone.
     */
    static void everyMachineAsksItsNeighbourAgain(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos next = MACHINE.relative(SIDE);
        List<String> wrong = new ArrayList<>();
        Set<String> machines = new HashSet<>();
        for (var entry : ModBlocks.BLOCKS.getEntries()) {
            Block block = entry.get();
            if (!(fresh(helper, block) instanceof MachineBlockEntity first) || first instanceof HatchBlockEntity
                    || first instanceof MultiblockControllerBlockEntity) {
                continue;
            }
            IItemHandler inputs = (IItemHandler) call(first, "autoInputHandler", new Class<?>[0]);
            IItemHandler outputs = (IItemHandler) call(first, "autoOutputHandler", new Class<?>[0]);
            IFluidHandler tank = first.fluidsForSide(null);
            ItemStack item = inputs == null || inputs.getSlots() == 0 ? ItemStack.EMPTY : somethingFor(helper, inputs);
            FluidStack fluid = tank == null ? FluidStack.EMPTY : somethingFor(tank);
            for (TransferKind kind : TransferKind.material()) {
                boolean in = kind == TransferKind.ENERGY || (kind == TransferKind.ITEM ? !item.isEmpty() : tank != null);
                boolean out = kind == TransferKind.ENERGY || (kind == TransferKind.ITEM ? outputs != null && outputs.getSlots() > 0 : tank != null);
                if (!in && !out) {
                    continue;
                }
                String what = entry.getId().getPath() + ", " + kind;
                machines.add(what);
                Beside store = new Beside(item, fluid);
                MachineBlockEntity machine = set(helper, block, kind, IoMode.BOTH);
                ForeignInventories.install(helper, next, NOTHING);
                fill(machine, kind, fluid);
                pass(level, machine);
                ForeignInventories.swapQuietly(helper, next, store);
                fill(machine, kind, fluid);
                pass(level, machine);
                if (in && store.gave == 0 || out && store.took == 0) {
                    wrong.add(what + ": the block beside it offers a store now, and it " + (in && store.gave == 0 ? "pulls nothing out of it" : "pushes nothing into it"));
                }
                Beside gone = new Beside(item, fluid);
                machine = set(helper, block, kind, IoMode.BOTH);
                ForeignInventories.install(helper, next, gone);
                fill(machine, kind, fluid);
                pass(level, machine);
                ForeignInventories.swapQuietly(helper, next, NOTHING);
                long moved = gone.gave + gone.took;
                fill(machine, kind, fluid);
                pass(level, machine);
                if (moved == 0 || gone.gave + gone.took != moved) {
                    wrong.add(what + ": the block beside it offers nothing any more, and it " + (moved == 0 ? "never found what it offered before"
                            : "still works the store it offered before"));
                }
            }
        }
        verdict(helper, wrong, machines.size() * 2, "changes beside a machine");
        helper.assertTrue(machines.size() > 20, "the walk found the machines and what they move: " + machines);
        fresh(helper, Blocks.AIR);
    }

    /** What a block that offers no store has behind it. */
    private static final Object NOTHING = new Object();
    private static final BlockPos FURNACE = new BlockPos(12, 1, 12);
    private static final BlockPos TAP = new BlockPos(12, 1, 2);

    /** Every kind of hatch with a door of its own, both ways, in a Refinery, a blast furnace and a tap: laid here, walked once they stand. */
    static Runnable everyHatchAsksItsNeighbourAgain(GameTestHelper helper) {
        ChemicalRecipe.Kind kind = ChemicalRecipe.Kind.REFINING;
        Map<Door, BlockPos> all = new LinkedHashMap<>();
        // No recipe there asks for the neighbour's cobblestone; the furnace smelts it.
        MultiblockRigs.PlantHatches.of(CORNER, kind, 1).doors().stream()
                .filter(door -> door.kind() != HatchKind.ITEM || door.direction() == HatchDirection.OUTPUT)
                .forEach(door -> all.put(new Door(door.at(), door.away(), door.kind(), door.direction()), MultiblockRigs.plantController(CORNER, kind, 1)));
        all.put(smeltersDoor(FURNACE), MultiblockRigs.controllerPos(FURNACE, 3));
        all.put(tapsDoor(TAP), MultiblockRigs.tapPos(TAP, TAP_SIDE, TAP_SIDE));
        MultiblockRigs.buildPlant(helper, CORNER, kind, 1, pos -> true);
        smelter(helper, FURNACE);
        MultiblockRigs.buildTap(helper, TAP, TAP_SIDE, TAP_SIDE, pos -> true);
        for (Door door : all.keySet()) {
            helper.setBlock(door.at(), ModBlocks.hatch(door.kind(), door.direction(), MachineTier.NONE).get());
        }
        return () -> {
            List<String> wrong = new ArrayList<>();
            for (Door door : all.keySet()) {
                MultiblockControllerBlockEntity controller = EnergyBalanceTests.at(helper, all.get(door), MultiblockControllerBlockEntity.class);
                helper.assertTrue(controller.isFormed(), "the rig: the structure stands");
                HatchBlockEntity hatch = EnergyBalanceTests.at(helper, door.at(), HatchBlockEntity.class);
                card(IoMode.BOTH).applyTo(hatch);
                boolean in = door.direction() == HatchDirection.INPUT;
                BlockPos next = door.at().relative(door.away());
                String what = hatch.getBlockState().getBlock().getName().getString();
                Beside store = new Beside(new ItemStack(Items.COBBLESTONE), new FluidStack(Fluids.WATER, 1000));
                ForeignInventories.install(helper, next, NOTHING);
                hold(controller, hatch, !in);
                pass(helper.getLevel(), controller);
                ForeignInventories.swapQuietly(helper, next, store);
                hold(controller, hatch, !in);
                pass(helper.getLevel(), controller);
                long moved = store.gave + store.took;
                if (moved == 0) {
                    wrong.add(what + ": the block beside it offers a store now, and it " + (in ? "pulls nothing out of it" : "pushes nothing into it"));
                }
                ForeignInventories.install(helper, next, store);
                hold(controller, hatch, !in);
                pass(helper.getLevel(), controller);
                moved = store.gave + store.took;
                ForeignInventories.swapQuietly(helper, next, NOTHING);
                hold(controller, hatch, !in);
                pass(helper.getLevel(), controller);
                if (moved == 0 || store.gave + store.took != moved) {
                    wrong.add(what + ": the block beside it offers nothing any more, and it " + (moved == 0 ? "never found what it offered before"
                            : "still works the store it offered before"));
                }
            }
            verdict(helper, wrong, all.size() * 2, "changes beside a hatch");
        };
    }

    /**
     * The marker a hatch wears on a face tells its settings apart in the world, on every face for itself: a face that is left to
     * others shows the way of the hatch as well, which its block's texture is one with.
     */
    @GameTest(template = PLATFORM)
    public static void everySettingOfAHatchWearsAMarkerOfItsOwn(GameTestHelper helper) {
        Set<Integer> worn = new HashSet<>();
        for (HatchDirection direction : HatchDirection.values()) {
            helper.setBlock(MACHINE, ModBlocks.hatch(HatchKind.FLUID, direction, MachineTier.NONE).get());
            HatchBlockEntity hatch = EnergyBalanceTests.at(helper, MACHINE, HatchBlockEntity.class);
            for (Direction side : Direction.values()) {
                Set<Integer> here = new HashSet<>();
                for (IoMode mode : hatch.sideChoices()) {
                    card(IoMode.DISABLED).applyTo(hatch);
                    hatch.sideConfig().set(TransferKind.FLUID, RelativeSide.fromDirection(hatch.facing(), side), mode);
                    int marker = HatchBlockEntity.marker(hatch.markers(), side);
                    String what = "the " + side + " face of a hatch for " + direction + " set to " + mode;
                    helper.assertTrue(marker >= 0 && marker < HatchBlockEntity.MARKERS, what + " wears marker " + marker + ", of "
                            + HatchBlockEntity.MARKERS);
                    helper.assertTrue(marker == 0 == (mode == IoMode.DISABLED), what + " wears " + (marker == 0 ? "none" : "one, " + marker));
                    helper.assertTrue(here.add(marker), what + " wears marker " + marker + " as another setting does");
                    worn.add(marker);
                    for (Direction other : Direction.values()) {
                        helper.assertTrue(other == side || HatchBlockEntity.marker(hatch.markers(), other) == 0,
                                what + " puts a marker on its " + other + " face, which is shut");
                    }
                }
            }
        }
        helper.assertValueEqual(worn.size(), 5, "no marker, and the two settings of each direction");
        helper.succeed();
    }

    /**
     * A side goes through its five settings in their order, and each pair of marks on its button (in and out) is told
     * from every other by its shape: the colour only says it once more.
     */
    @GameTest(template = PLATFORM)
    public static void theFiveSettingsGoInOneOrderAndLookLikeThemselves(GameTestHelper helper) {
        helper.assertValueEqual(IoMode.IN_ORDER, List.of(IoMode.DISABLED, IoMode.NONE, IoMode.INPUT, IoMode.OUTPUT, IoMode.BOTH),
                "the order of the settings on a side's button");
        Set<List<List<String>>> marks = new HashSet<>();
        for (IoMode mode : IoMode.IN_ORDER) {
            helper.assertTrue(marks.add(List.of(rows(Icons.way(mode, false)), rows(Icons.way(mode, true)))),
                    "a side set to " + mode + " wears the marks of another setting");
        }
        helper.setBlock(MACHINE, ModBlocks.RESONANCE_CRUSHER.get());
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        LogicPadTests.rightClick(helper, player, MACHINE, false);
        helper.assertTrue(player.containerMenu instanceof MachineMenu<?>, "the rig: the machine's window is open");
        MachineMenu<?> menu = (MachineMenu<?>) player.containerMenu;
        RelativeSide side = RelativeSide.TOP;
        for (boolean back : new boolean[]{false, true}) {
            List<IoMode> due = new ArrayList<>(back ? IoMode.IN_ORDER.reversed() : IoMode.IN_ORDER);
            Collections.rotate(due, -1 - due.indexOf(menu.sideMode(TransferKind.ITEM, side)));
            List<IoMode> gone = new ArrayList<>();
            for (int click = 0; click < due.size(); click++) {
                menu.clickMenuButton(player, MachineMenu.sideButton(TransferKind.ITEM, side, back));
                gone.add(menu.sideMode(TransferKind.ITEM, side));
            }
            helper.assertValueEqual(gone, due, (back ? "right" : "left") + " clicks on a side go through");
        }
        helper.succeed();
    }

    private static List<String> rows(@Nullable Icons.Icon icon) {
        return icon == null ? List.of() : List.of(icon.rows());
    }

    /**
     * Two Surge Banks side by side share what they hold, whichever way they look, and that is something a bank does itself: one whose
     * face is left to others lets the other do it, whichever of them has more, and two of those keep what they have. Never by trade:
     * a bank set to both ways that pushed into one left to others and pulled it back kept both from leaking for good.
     */
    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void aBankLeftToOthersSharesNothingItself(GameTestHelper helper) {
        BlockPos far = MACHINE.east();
        int charge = 1_000_000;
        helper.setBlock(MACHINE, ModBlocks.SURGE_BANK.get());
        helper.setBlock(far, ModBlocks.SURGE_BANK.get());
        SurgeBankBlockEntity full = EnergyBalanceTests.at(helper, MACHINE, SurgeBankBlockEntity.class);
        SurgeBankBlockEntity empty = EnergyBalanceTests.at(helper, far, SurgeBankBlockEntity.class);
        List<String> wrong = new ArrayList<>();
        for (IoMode one : IoMode.values()) {
            for (IoMode other : IoMode.values()) {
                for (boolean auto : new boolean[]{false, true}) {
                    for (SurgeBankBlockEntity bank : List.of(full, empty)) {
                        bank.sideConfig().setAll(TransferKind.ENERGY, bank == full ? one : other);
                        bank.sideConfig().setAuto(TransferKind.ENERGY, true, auto);
                        bank.sideConfig().setAuto(TransferKind.ENERGY, false, auto);
                        bank.invalidateCapabilitiesOnSideChange();
                    }
                    full.energyStorage().setEnergy(charge);
                    empty.energyStorage().setEnergy(0);
                    pass(helper.getLevel(), full);
                    pass(helper.getLevel(), empty);
                    boolean shut = one == IoMode.DISABLED || other == IoMode.DISABLED;
                    int due = shut || one == IoMode.NONE && other == IoMode.NONE ? 0 : charge / 2;
                    if (empty.energyStorage().stored() != due) {
                        wrong.add("a full bank set to " + one + " beside an empty one set to " + other + ", both " + (auto ? "" : "not ")
                                + "automatic: " + empty.energyStorage().stored() + " FE went over, and it should be " + due);
                    }
                }
            }
        }
        verdict(helper, wrong, 50, "pairs of Surge Banks");
        helper.succeed();
    }
}
