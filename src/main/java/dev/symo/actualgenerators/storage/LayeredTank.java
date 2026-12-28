package dev.symo.actualgenerators.storage;

import dev.symo.actualgenerators.machine.NotSaved;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.IntSupplier;
import java.util.function.ObjIntConsumer;

/**
 * One tank with several fluids in it, which share its room: the heaviest lies lowest, and every
 * one of them can be reached from anywhere, through any face and whatever the height it lies at.
 * From outside it is a tank a fluid, each as large as it could still grow, and an empty one while
 * another kind has a place.
 */
public final class LayeredTank implements IFluidHandler {
    private static final String KEY_FLUID = "Fluid";
    private static final String KEY_AMOUNT = "Amount";

    private final IntSupplier capacity;
    private final IntSupplier kinds;
    private final Runnable onChanged;
    private final ObjIntConsumer<FluidStack> onMoved;
    /** The heaviest first; none is ever empty. */
    private final List<FluidStack> fluids = new ArrayList<>();
    @NotSaved("a counter for open windows: starts again with the world")
    private int changes;

    public LayeredTank(IntSupplier capacity, IntSupplier kinds, Runnable onChanged) {
        this(capacity, kinds, onChanged, (fluid, amount) -> {
        });
    }

    /** @param onMoved told of every fluid that went in, and with less than nought of every one that went out; {@link #set} moves none */
    LayeredTank(IntSupplier capacity, IntSupplier kinds, Runnable onChanged, ObjIntConsumer<FluidStack> onMoved) {
        this.capacity = capacity;
        this.kinds = kinds;
        this.onChanged = onChanged;
        this.onMoved = onMoved;
    }

    /** What is in it, the heaviest first. */
    public List<FluidStack> fluids() {
        return Collections.unmodifiableList(fluids);
    }

    public int capacity() {
        return capacity.getAsInt();
    }

    /** Another number after every change: what a window compares to know that its list is old. */
    public int changes() {
        return changes;
    }

    private void changed() {
        changes++;
        onChanged.run();
    }

    public int stored() {
        long all = 0;
        for (FluidStack fluid : fluids) {
            all += fluid.getAmount();
        }
        return (int) Math.min(Integer.MAX_VALUE, all);
    }

    /** What still goes in: nothing into a tank that got smaller than what it holds. */
    public int room() {
        return Math.max(0, capacity() - stored());
    }

    private int find(FluidStack fluid) {
        for (int index = 0; index < fluids.size(); index++) {
            if (FluidStack.isSameFluidSameComponents(fluids.get(index), fluid)) {
                return index;
            }
        }
        return -1;
    }

    private static int weight(FluidStack fluid) {
        return fluid.getFluidType().getDensity(fluid);
    }

    /** Puts a kind where its weight has its place, below every lighter one and above its equals. */
    private void add(FluidStack fluid) {
        int at = 0;
        while (at < fluids.size() && weight(fluids.get(at)) >= weight(fluid)) {
            at++;
        }
        fluids.add(at, fluid);
    }

    @Override
    public int getTanks() {
        return fluids.size() + (fluids.size() < kinds.getAsInt() ? 1 : 0);
    }

    @Override
    public FluidStack getFluidInTank(int tank) {
        return tank >= 0 && tank < fluids.size() ? fluids.get(tank) : FluidStack.EMPTY;
    }

    @Override
    public int getTankCapacity(int tank) {
        return (int) Math.min(Integer.MAX_VALUE, (long) getFluidInTank(tank).getAmount() + room());
    }

    @Override
    public boolean isFluidValid(int tank, FluidStack stack) {
        return tank < fluids.size() ? FluidStack.isSameFluidSameComponents(getFluidInTank(tank), stack) : find(stack) < 0;
    }

    @Override
    public int fill(FluidStack resource, FluidAction action) {
        if (resource.isEmpty()) {
            return 0;
        }
        int found = find(resource);
        if (found < 0 && fluids.size() >= kinds.getAsInt()) {
            return 0;
        }
        int filled = Math.min(resource.getAmount(), room());
        if (filled <= 0 || action.simulate()) {
            return Math.max(0, filled);
        }
        if (found < 0) {
            add(resource.copyWithAmount(filled));
        } else {
            fluids.get(found).grow(filled);
        }
        changed();
        onMoved.accept(resource, filled);
        return filled;
    }

    @Override
    public FluidStack drain(FluidStack resource, FluidAction action) {
        int found = resource.isEmpty() ? -1 : find(resource);
        return found < 0 ? FluidStack.EMPTY : drain(found, resource.getAmount(), action);
    }

    /** Of the lowest one, for a caller that does not say what it wants. */
    @Override
    public FluidStack drain(int maxDrain, FluidAction action) {
        return fluids.isEmpty() ? FluidStack.EMPTY : drain(0, maxDrain, action);
    }

    private FluidStack drain(int index, int amount, FluidAction action) {
        FluidStack held = fluids.get(index);
        int drained = Math.min(amount, held.getAmount());
        if (drained <= 0) {
            return FluidStack.EMPTY;
        }
        FluidStack out = held.copyWithAmount(drained);
        if (action.execute()) {
            if (drained == held.getAmount()) {
                fluids.remove(index);
            } else {
                held.shrink(drained);
            }
            changed();
            onMoved.accept(out, -drained);
        }
        return out;
    }

    /** The tank as somebody who wants this one fluid of it sees it: the others are not there. */
    public IFluidHandler only(FluidStack kind) {
        return new IFluidHandler() {
            private int amount() {
                int found = find(kind);
                return found < 0 ? 0 : fluids.get(found).getAmount();
            }

            @Override
            public int getTanks() {
                return 1;
            }

            @Override
            public FluidStack getFluidInTank(int tank) {
                int amount = amount();
                return amount == 0 ? FluidStack.EMPTY : kind.copyWithAmount(amount);
            }

            @Override
            public int getTankCapacity(int tank) {
                return (int) Math.min(Integer.MAX_VALUE, (long) amount() + room());
            }

            @Override
            public boolean isFluidValid(int tank, FluidStack stack) {
                return FluidStack.isSameFluidSameComponents(kind, stack);
            }

            @Override
            public int fill(FluidStack resource, FluidAction action) {
                return isFluidValid(0, resource) ? LayeredTank.this.fill(resource, action) : 0;
            }

            @Override
            public FluidStack drain(FluidStack resource, FluidAction action) {
                return isFluidValid(0, resource) ? LayeredTank.this.drain(resource, action) : FluidStack.EMPTY;
            }

            @Override
            public FluidStack drain(int maxDrain, FluidAction action) {
                return maxDrain <= 0 ? FluidStack.EMPTY : LayeredTank.this.drain(kind.copyWithAmount(maxDrain), action);
            }
        };
    }

    // ------------------------------------------------------------------ persistence

    /** Sets everything at once, more than there is room for included: what an item or a save held is never cut. */
    public void set(List<FluidStack> held) {
        changes++;
        fluids.clear();
        for (FluidStack fluid : held) {
            int found = fluid.isEmpty() ? -1 : find(fluid);
            if (found >= 0) {
                FluidStack same = fluids.get(found);
                same.setAmount((int) Math.min(Integer.MAX_VALUE, (long) same.getAmount() + fluid.getAmount()));
            } else if (!fluid.isEmpty()) {
                add(fluid.copy());
            }
        }
    }

    public ListTag save(HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (FluidStack fluid : fluids) {
            CompoundTag entry = new CompoundTag();
            entry.put(KEY_FLUID, fluid.copyWithAmount(1).save(registries));
            entry.putInt(KEY_AMOUNT, fluid.getAmount());
            list.add(entry);
        }
        return list;
    }

    /** A fluid whose mod is gone is dropped, as every tank does. */
    public void load(ListTag list, HolderLookup.Provider registries) {
        List<FluidStack> held = new ArrayList<>();
        for (Tag tag : list) {
            CompoundTag entry = (CompoundTag) tag;
            FluidStack fluid = FluidStack.parseOptional(registries, entry.getCompound(KEY_FLUID));
            if (!fluid.isEmpty()) {
                held.add(fluid.copyWithAmount(entry.getInt(KEY_AMOUNT)));
            }
        }
        set(held);
    }
}
