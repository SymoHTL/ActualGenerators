package dev.symo.actualgenerators.storage;

import com.google.common.math.LongMath;
import dev.symo.actualgenerators.machine.NotSaved;
import dev.symo.actualgenerators.machine.SavedCount;
import dev.symo.actualgenerators.machine.multiblock.StoreDoor;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.IntSupplier;
import java.util.function.LongSupplier;
import java.util.function.ObjIntConsumer;

/**
 * One tank with several fluids in it, which share its room: the heaviest lies lowest, and every
 * one of them can be reached from anywhere, through any face and whatever the height it lies at.
 * From outside it is a tank a fluid, each as large as it could still grow, and an empty one while
 * another kind has a place.
 *
 * <p>It counts in longs. What it says from outside is an int ({@link IntDoor}); whoever wants to know how
 * much there is asks {@link #layers}, {@link #amountOf} or {@link #stored}.
 */
public final class LayeredTank implements StoreDoor.Fluids {
    private static final String KEY_FLUID = "Fluid";
    private static final String KEY_AMOUNT = "Amount";

    private final LongSupplier capacity;
    private final IntSupplier kinds;
    @NotSaved("the block hands it over in its constructor")
    private BooleanSupplier over = () -> false;
    private final Runnable onChanged;
    private final ObjIntConsumer<FluidStack> onMoved;
    /** The heaviest first; none is ever empty. */
    private final List<FluidLayer> layers = new ArrayList<>();
    /** What {@link #getFluidInTank} shows of each of them: one stack for as long as the fluid is there. */
    @NotSaved("made anew with every fluid that comes in")
    private final List<FluidStack> shown = new ArrayList<>();
    @NotSaved("a counter for open windows: starts again with the world")
    private int changes;

    public LayeredTank(LongSupplier capacity, IntSupplier kinds, Runnable onChanged) {
        this(capacity, kinds, onChanged, (fluid, amount) -> {
        });
    }

    /** @param onMoved told of every fluid that went in, and with less than nought of every one that went out; {@link #set} moves none */
    LayeredTank(LongSupplier capacity, IntSupplier kinds, Runnable onChanged, ObjIntConsumer<FluidStack> onMoved) {
        this.capacity = capacity;
        this.kinds = kinds;
        this.onChanged = onChanged;
        this.onMoved = onMoved;
    }

    /** Whether the block this belongs to is gone: its fluids left on its item, so nobody who still holds this gets any of them. */
    void isOverOnce(BooleanSupplier gone) {
        over = gone;
    }

    /** What is in it, the heaviest first. */
    public List<FluidLayer> layers() {
        return Collections.unmodifiableList(layers);
    }

    /** How much of one fluid there is. */
    public long amountOf(FluidStack fluid) {
        int found = find(fluid);
        return found < 0 ? 0 : layers.get(found).amount();
    }

    public long capacity() {
        return capacity.getAsLong();
    }

    /** Another number after every change: what a window compares to know that its list is old. */
    public int changes() {
        return changes;
    }

    private void changed() {
        changes++;
        onChanged.run();
    }

    public long stored() {
        return FluidLayer.sum(layers);
    }

    /** What still goes in: nothing into a tank that got smaller than what it holds. */
    public long room() {
        return Math.max(0, capacity() - stored());
    }

    private int find(FluidStack fluid) {
        for (int index = 0; index < layers.size(); index++) {
            if (layers.get(index).is(fluid)) {
                return index;
            }
        }
        return -1;
    }

    private static int weight(FluidStack fluid) {
        return fluid.getFluidType().getDensity(fluid);
    }

    /** Puts a kind where its weight has its place, below every lighter one and above its equals. */
    private void add(FluidLayer layer) {
        int at = 0;
        while (at < layers.size() && weight(layers.get(at).fluid()) >= weight(layer.fluid())) {
            at++;
        }
        layers.add(at, layer);
        shown.add(at, layer.fluid().copy());
    }

    @Override
    public Object storeBehind() {
        return this;
    }

    @Override
    public Trial<FluidStack> trial() {
        return new Trial<>() {
            private final List<FluidStack> begun = new ArrayList<>();
            private long left = room();

            @Override
            public int put(FluidStack fluid, int amount) {
                int put = (int) Math.min(amount, left);
                if (put <= 0) {
                    return 0;
                }
                if (find(fluid) < 0 && begun.stream().noneMatch(other -> FluidStack.isSameFluidSameComponents(other, fluid))) {
                    if (layers.size() + begun.size() >= kinds.getAsInt()) {
                        return 0;
                    }
                    begun.add(fluid);
                }
                left -= put;
                return put;
            }
        };
    }

    @Override
    public boolean isFor(FluidStack fluid) {
        return true;
    }

    @Override
    public int placesFor(List<FluidStack> fluids) {
        return Math.min(fluids.size(), kinds.getAsInt());
    }

    @Override
    public int getTanks() {
        return layers.size() + (layers.size() < kinds.getAsInt() ? 1 : 0);
    }

    private @Nullable FluidLayer layer(int tank) {
        return tank >= 0 && tank < layers.size() ? layers.get(tank) : null;
    }

    private int told(long amount) {
        return IntDoor.fits(amount) ? (int) amount : IntDoor.held(amount, room());
    }

    /** The very same stack every time, its amount brought up to date: whoever asks every tick makes none anew. */
    @Override
    public FluidStack getFluidInTank(int tank) {
        FluidLayer layer = layer(tank);
        if (layer == null) {
            return FluidStack.EMPTY;
        }
        FluidStack stack = shown.get(tank);
        stack.setAmount(told(layer.amount()));
        return stack;
    }

    @Override
    public int getTankCapacity(int tank) {
        FluidLayer layer = layer(tank);
        return IntDoor.most(layer == null ? 0 : layer.amount(), room());
    }

    @Override
    public boolean isFluidValid(int tank, FluidStack stack) {
        FluidLayer layer = layer(tank);
        return layer == null ? find(stack) < 0 : layer.is(stack);
    }

    @Override
    public int fill(FluidStack resource, FluidAction action) {
        if (resource.isEmpty() || over.getAsBoolean()) {
            return 0;
        }
        int found = find(resource);
        if (found < 0 && layers.size() >= kinds.getAsInt()) {
            return 0;
        }
        int filled = (int) Math.min(resource.getAmount(), room());
        if (filled <= 0 || action.simulate()) {
            return Math.max(0, filled);
        }
        if (found < 0) {
            add(FluidLayer.of(resource.copyWithAmount(filled)));
        } else {
            FluidLayer layer = layers.get(found);
            layers.set(found, layer.with(layer.amount() + filled));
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
        return layers.isEmpty() ? FluidStack.EMPTY : drain(0, maxDrain, action);
    }

    private FluidStack drain(int index, int amount, FluidAction action) {
        FluidLayer held = layers.get(index);
        int drained = (int) Math.min(amount, held.amount());
        if (drained <= 0 || over.getAsBoolean()) {
            return FluidStack.EMPTY;
        }
        FluidStack out = held.fluid().copyWithAmount(drained);
        if (action.execute()) {
            if (drained == held.amount()) {
                layers.remove(index);
                shown.remove(index);
            } else {
                layers.set(index, held.with(held.amount() - drained));
            }
            changed();
            onMoved.accept(out, -drained);
        }
        return out;
    }

    /** The tank as somebody who wants this one fluid of it sees it: the others are not there. */
    public IFluidHandler only(FluidStack kind) {
        return new IFluidHandler() {
            @Override
            public int getTanks() {
                return 1;
            }

            @Override
            public FluidStack getFluidInTank(int tank) {
                long amount = amountOf(kind);
                return amount == 0 ? FluidStack.EMPTY : kind.copyWithAmount(told(amount));
            }

            @Override
            public int getTankCapacity(int tank) {
                return IntDoor.most(amountOf(kind), room());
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
    public void set(List<FluidLayer> held) {
        changes++;
        layers.clear();
        shown.clear();
        for (FluidLayer layer : held) {
            int found = layer.isEmpty() ? -1 : find(layer.fluid());
            if (found >= 0) {
                layers.set(found, layer.with(LongMath.saturatedAdd(layers.get(found).amount(), layer.amount())));
            } else if (!layer.isEmpty()) {
                add(layer);
            }
        }
    }

    public ListTag save(HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (FluidLayer layer : layers) {
            CompoundTag entry = new CompoundTag();
            entry.put(KEY_FLUID, layer.fluid().save(registries));
            entry.putLong(KEY_AMOUNT, layer.amount());
            list.add(entry);
        }
        return list;
    }

    /** A fluid whose mod is gone is dropped, as every tank does. Until 2026-12-29 an amount was an int, which reads as a long. */
    public void load(ListTag list, HolderLookup.Provider registries) {
        List<FluidLayer> held = new ArrayList<>();
        for (Tag tag : list) {
            CompoundTag entry = (CompoundTag) tag;
            FluidStack fluid = FluidStack.parseOptional(registries, entry.getCompound(KEY_FLUID));
            if (!fluid.isEmpty()) {
                held.add(new FluidLayer(fluid.copyWithAmount(1), SavedCount.ofLong(entry, KEY_AMOUNT)));
            }
        }
        set(held);
    }
}
