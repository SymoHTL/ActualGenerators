package dev.symo.actualgenerators.gametest;

import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

/**
 * A block of another mod that does not keep its word: what it says when it is only asked is not what it does. Each is wrong
 * in its own few ways, drawn when it is made. What it answers to a real call is true, so what goes in and comes out can be counted.
 */
final class Liar implements IItemHandler, IFluidHandler, IEnergyStorage {
    private enum Fault {
        /** Says yes to all of it, whatever room there is. */
        PROMISES_ALL,
        /** Takes less than it said, now and then nothing. */
        TAKES_LESS,
        /** Gives less than it said, now and then nothing. */
        GIVES_LESS,
        /** Gives more than it was asked for. */
        GIVES_MORE,
        /** Takes what it takes off the very stack it is handed, which no handler may. */
        CHANGES_THE_OFFER,
        /** Shows the stacks it keeps and not copies of them, which any handler may. */
        SHOWS_ITS_OWN,
        /** Takes whole dozens, or half buckets. */
        IN_BATCHES,
        /** Takes no items at all, not even its own back. */
        GIVES_ONLY,
        /** Shows a place for each thing it holds, some of them a free one behind those, and throws where it is asked for another: a list, which any handler may be. */
        COMES_AND_GOES
    }

    private final RandomSource random;
    private final List<Fault> faults = new ArrayList<>();
    private final ItemStack[] slots;
    private final FluidStack[] tanks;
    private final int slotLimit;
    private final int tankLimit;
    /** Whether one that comes and goes shows a free place: a machine's list of what it made has none. */
    private final boolean freePlace;
    private int stored;
    /** What it gave last and has not had back: that it takes again, so that no fluid and no FE has to go nowhere. */
    private FluidStack gave = FluidStack.EMPTY;
    private int gaveEnergy;

    Liar(RandomSource random) {
        this.random = random;
        for (Fault fault : Fault.values()) {
            if (random.nextInt(3) == 0) {
                faults.add(fault);
            }
        }
        slots = new ItemStack[1 + random.nextInt(5)];
        Arrays.fill(slots, ItemStack.EMPTY);
        tanks = new FluidStack[1 + random.nextInt(3)];
        Arrays.fill(tanks, FluidStack.EMPTY);
        slotLimit = List.of(1, 16, 64, 1_000, 100_000).get(random.nextInt(5));
        tankLimit = List.of(1_000, 4_000, 100_000).get(random.nextInt(3));
        freePlace = random.nextBoolean();
    }

    /** Holds this from the start, whatever it takes from anybody. */
    boolean begin(ItemStack stack) {
        for (int slot = 0; slot < slots.length && !stack.isEmpty(); slot++) {
            if (slots[slot].isEmpty()) {
                slots[slot] = stack.copyWithCount(Math.min(stack.getCount(), slotLimit));
                return true;
            }
        }
        return false;
    }

    List<ItemStack> items() {
        return List.of(slots);
    }

    List<FluidStack> fluids() {
        return List.of(tanks);
    }

    int stored() {
        return stored;
    }

    private boolean is(Fault fault) {
        return faults.contains(fault);
    }

    /** How many places it shows: of a list, those that hold something and a free one behind them. */
    private int shown(int held, int places) {
        return is(Fault.COMES_AND_GOES) ? Math.min(held + (freePlace ? 1 : 0), places) : places;
    }

    private void asked(int place, int shown) {
        if (place < 0 || place >= shown) {
            throw new IndexOutOfBoundsException("a store with " + shown + " places is asked for place " + place);
        }
    }

    /** What stood behind a place that is empty now moves up. */
    private void closeUp() {
        if (is(Fault.COMES_AND_GOES)) {
            Arrays.sort(slots, Comparator.comparing(ItemStack::isEmpty));
            Arrays.sort(tanks, Comparator.comparing(FluidStack::isEmpty));
        }
    }

    /** What it really moves of so much, when it is not only asked. */
    private int really(int much, Fault less) {
        return is(less) && random.nextInt(3) == 0 ? random.nextInt(much + 1) : much;
    }

    // ------------------------------------------------------------------ items

    @Override
    public int getSlots() {
        return shown((int) Arrays.stream(slots).filter(held -> !held.isEmpty()).count(), slots.length);
    }

    @Override
    public ItemStack getStackInSlot(int slot) {
        asked(slot, getSlots());
        return is(Fault.SHOWS_ITS_OWN) ? slots[slot] : slots[slot].copy();
    }

    @Override
    public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
        asked(slot, getSlots());
        ItemStack there = slots[slot];
        if (stack.isEmpty() || is(Fault.GIVES_ONLY) || !there.isEmpty() && !ItemStack.isSameItemSameComponents(there, stack)) {
            return stack;
        }
        int offered = stack.getCount();
        int taken = Math.min(slotLimit - there.getCount(), offered);
        taken -= is(Fault.IN_BATCHES) ? taken % 12 : 0;
        if (simulate) {
            taken = is(Fault.PROMISES_ALL) ? offered : taken;
            return stack.copyWithCount(offered - taken);
        }
        taken = really(taken, Fault.TAKES_LESS);
        if (taken == 0) {
            return stack;
        }
        slots[slot] = stack.copyWithCount(there.getCount() + taken);
        if (is(Fault.CHANGES_THE_OFFER)) {
            stack.shrink(taken);
            return stack;
        }
        return stack.copyWithCount(offered - taken);
    }

    @Override
    public ItemStack extractItem(int slot, int amount, boolean simulate) {
        asked(slot, getSlots());
        ItemStack there = slots[slot];
        int given = Math.min(amount, there.getCount());
        if (given <= 0) {
            return ItemStack.EMPTY;
        }
        if (simulate) {
            return there.copyWithCount(given);
        }
        given = really(given, Fault.GIVES_LESS);
        if (is(Fault.GIVES_MORE) && random.nextInt(4) == 0) {
            given = Math.min(there.getCount(), given + random.nextInt(16));
        }
        ItemStack out = there.copyWithCount(given);
        slots[slot] = there.copyWithCount(there.getCount() - given);
        closeUp();
        return out;
    }

    @Override
    public int getSlotLimit(int slot) {
        asked(slot, getSlots());
        return slotLimit;
    }

    @Override
    public boolean isItemValid(int slot, ItemStack stack) {
        return true;
    }

    // ------------------------------------------------------------------ fluids

    @Override
    public int getTanks() {
        return shown((int) Arrays.stream(tanks).filter(held -> !held.isEmpty()).count(), tanks.length);
    }

    @Override
    public FluidStack getFluidInTank(int tank) {
        asked(tank, getTanks());
        return is(Fault.SHOWS_ITS_OWN) ? tanks[tank] : tanks[tank].copy();
    }

    @Override
    public int getTankCapacity(int tank) {
        asked(tank, getTanks());
        return tankLimit;
    }

    @Override
    public boolean isFluidValid(int tank, FluidStack stack) {
        return true;
    }

    @Override
    public int fill(FluidStack resource, FluidAction action) {
        int tank = tankFor(resource);
        if (resource.isEmpty() || tank < 0) {
            return 0;
        }
        int offered = resource.getAmount();
        int taken = Math.min(tankLimit - tanks[tank].getAmount(), offered);
        boolean back = FluidStack.isSameFluidSameComponents(gave, resource) && offered <= gave.getAmount();
        taken -= is(Fault.IN_BATCHES) && !back ? taken % 500 : 0;
        if (action.simulate()) {
            return is(Fault.PROMISES_ALL) ? offered : taken;
        }
        taken = back ? taken : really(taken, Fault.TAKES_LESS);
        gave = FluidStack.EMPTY;
        if (taken > 0) {
            tanks[tank] = resource.copyWithAmount(tanks[tank].getAmount() + taken);
            if (is(Fault.CHANGES_THE_OFFER)) {
                resource.shrink(taken);
            }
        }
        return taken;
    }

    /** The tank that holds this, else an empty one, else -1. */
    private int tankFor(FluidStack fluid) {
        int empty = -1;
        for (int tank = tanks.length - 1; tank >= 0; tank--) {
            if (FluidStack.isSameFluidSameComponents(tanks[tank], fluid)) {
                return tank;
            }
            empty = tanks[tank].isEmpty() ? tank : empty;
        }
        return empty;
    }

    @Override
    public FluidStack drain(FluidStack resource, FluidAction action) {
        int tank = resource.isEmpty() ? -1 : tankFor(resource);
        return tank < 0 ? FluidStack.EMPTY : drain(tank, resource.getAmount(), action);
    }

    @Override
    public FluidStack drain(int maxDrain, FluidAction action) {
        for (int tank = 0; tank < tanks.length; tank++) {
            if (!tanks[tank].isEmpty()) {
                return drain(tank, maxDrain, action);
            }
        }
        return FluidStack.EMPTY;
    }

    private FluidStack drain(int tank, int amount, FluidAction action) {
        FluidStack there = tanks[tank];
        int given = Math.min(amount, there.getAmount());
        if (given <= 0) {
            return FluidStack.EMPTY;
        }
        if (action.simulate()) {
            return there.copyWithAmount(given);
        }
        given = really(given, Fault.GIVES_LESS);
        if (is(Fault.GIVES_MORE) && random.nextInt(4) == 0) {
            given = Math.min(there.getAmount(), given + random.nextInt(500));
        }
        FluidStack out = there.copyWithAmount(given);
        tanks[tank] = there.copyWithAmount(there.getAmount() - given);
        closeUp();
        gave = out.copy();
        return out;
    }

    // ------------------------------------------------------------------ FE

    @Override
    public int receiveEnergy(int toReceive, boolean simulate) {
        int taken = Math.min(1_000_000 - stored, Math.max(toReceive, 0));
        if (simulate) {
            return is(Fault.PROMISES_ALL) ? toReceive : taken;
        }
        taken = toReceive <= gaveEnergy ? taken : really(taken, Fault.TAKES_LESS);
        gaveEnergy = 0;
        stored += taken;
        return taken;
    }

    @Override
    public int extractEnergy(int toExtract, boolean simulate) {
        int given = Math.min(stored, Math.max(toExtract, 0));
        if (simulate) {
            return given;
        }
        given = really(given, Fault.GIVES_LESS);
        if (is(Fault.GIVES_MORE) && random.nextInt(4) == 0) {
            given = Math.min(stored, given + random.nextInt(500));
        }
        stored -= given;
        gaveEnergy = given;
        return given;
    }

    @Override
    public int getEnergyStored() {
        return stored;
    }

    @Override
    public int getMaxEnergyStored() {
        return 1_000_000;
    }

    @Override
    public boolean canExtract() {
        return true;
    }

    @Override
    public boolean canReceive() {
        return true;
    }

    @Override
    public String toString() {
        return "a block that lies " + faults + " with " + slots.length + " slots of " + slotLimit + " and " + tanks.length + " tanks of " + tankLimit;
    }
}
