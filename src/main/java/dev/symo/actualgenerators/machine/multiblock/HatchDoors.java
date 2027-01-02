package dev.symo.actualgenerators.machine.multiblock;

import dev.symo.actualgenerators.machine.Movers;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

/**
 * What the world sees through a hatch of a store: the store itself, one way, and of it only what
 * the hatch's Filter lets through. Both look the store up on every call, as the energy hatch does
 * with its controller's buffer: a pipe that kept one is right again when the store stands again,
 * and finds nothing while it does not. Only one that is {@link Items#opened} for a single send has it at hand.
 */
final class HatchDoors {
    private HatchDoors() {
    }

    /**
     * Items. What an output hatch may not give is not shown there either.
     *
     * @param open the store, in a door that is {@link #opened} for one send
     */
    record Items(HatchBlockEntity hatch, @Nullable Direction side, @Nullable StoreItems open) implements StoreDoor.Items {
        Items(HatchBlockEntity hatch, @Nullable Direction side) {
            this(hatch, side, null);
        }

        @Override
        public HatchDoors.Items opened() {
            StoreItems store = open == null ? store() : null;
            return store == null ? this : new HatchDoors.Items(hatch, side, store);
        }

        private @Nullable StoreItems store() {
            if (open != null) {
                return open;
            }
            MultiblockControllerBlockEntity controller = hatch.controller();
            return controller == null || !hatch.opensTo(side) ? null : controller.doorItems();
        }

        private boolean takesIn() {
            return hatch.direction() == HatchDirection.INPUT;
        }

        @Override
        public boolean gives() {
            return !takesIn();
        }

        @Override
        public long take(ItemStack kind, long amount, boolean simulate) {
            StoreItems store = takesIn() ? null : store();
            return store == null || !hatch.lets(kind) ? 0 : store.take(kind, amount, simulate, hatch::lets);
        }

        @Override
        public @Nullable Object storeBehind() {
            return store();
        }

        @Override
        public @Nullable Trial<ItemStack> trial() {
            StoreItems store = takesIn() ? store() : null;
            return store == null ? null : store.trial();
        }

        @Override
        public boolean isFor(ItemStack stack) {
            StoreItems store = takesIn() ? store() : null;
            return store != null && hatch.lets(stack) && store.isFor(stack);
        }

        @Override
        public int placesFor(List<ItemStack> things) {
            StoreItems store = store();
            return store == null ? 0 : store.placesFor(things);
        }

        @Override
        public int slotFor(ItemStack thing) {
            StoreItems store = store();
            return store == null ? 0 : store.slotFor(thing);
        }

        /** Everything another inventory gives that the Filter lets through and the store has room for ({@link Movers#pullSlot}). */
        boolean pull(IItemHandler theirs, Consumer<ItemStack> floor) {
            StoreItems store = takesIn() ? store() : null;
            boolean moved = false;
            for (int slot = 0; store != null && slot < theirs.getSlots(); slot++) {
                moved |= Movers.pullSlot(theirs, slot, Long.MAX_VALUE, (stack, simulate) -> !hatch.lets(stack) ? stack
                        : stack.copyWithCount(stack.getCount() - store.insert(stack, stack.getCount(), simulate)), floor) > 0;
            }
            return moved;
        }

        @Override
        public int getSlots() {
            IItemHandler store = store();
            return store == null ? 0 : store.getSlots();
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            StoreItems store = store();
            return store == null ? ItemStack.EMPTY : takesIn() ? store.getStackInSlot(slot) : store.getStackInSlot(slot, hatch::lets);
        }

        @Override
        public ItemStack getStackInSlot(int slot, Predicate<ItemStack> lets) {
            StoreItems store = store();
            return store == null ? ItemStack.EMPTY : store.getStackInSlot(slot, stack -> (takesIn() || hatch.lets(stack)) && lets.test(stack));
        }

        @Override
        public long listed(int slot, Predicate<ItemStack> lets) {
            StoreItems store = store();
            return store == null ? 0 : store.listed(slot, stack -> (takesIn() || hatch.lets(stack)) && lets.test(stack));
        }

        @Override
        public long held(ItemStack what) {
            StoreItems store = store();
            return store == null || !takesIn() && !hatch.lets(what) ? 0 : store.held(what);
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            IItemHandler store = takesIn() ? store() : null;
            return store == null || stack.isEmpty() || !hatch.lets(stack) ? stack : store.insertItem(slot, stack, simulate);
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            StoreItems store = takesIn() ? null : store();
            return store == null || amount <= 0 ? ItemStack.EMPTY : store.extractItem(slot, amount, simulate, hatch::lets);
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate, Predicate<ItemStack> lets) {
            StoreItems store = takesIn() ? null : store();
            return store == null || amount <= 0 ? ItemStack.EMPTY
                    : store.extractItem(slot, amount, simulate, stack -> hatch.lets(stack) && lets.test(stack));
        }

        @Override
        public int getSlotLimit(int slot) {
            StoreItems store = store();
            return store == null ? 0 : takesIn() ? store.getSlotLimit(slot) : store.getSlotLimit(slot, hatch::lets);
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            IItemHandler store = takesIn() ? store() : null;
            return store != null && hatch.lets(stack) && store.isItemValid(slot, stack);
        }
    }

    /** Fluids. Asked for no fluid by name, an output hatch gives the first one its Filter allows. */
    record Fluids(HatchBlockEntity hatch, @Nullable Direction side) implements StoreDoor.Fluids {
        private @Nullable StoreDoor.Fluids store() {
            MultiblockControllerBlockEntity controller = hatch.controller();
            return controller == null || !hatch.opensTo(side) ? null : controller.doorFluids();
        }

        @Override
        public @Nullable Object storeBehind() {
            return store();
        }

        @Override
        public @Nullable Trial<FluidStack> trial() {
            StoreDoor.Fluids store = takesIn() ? store() : null;
            return store == null ? null : store.trial();
        }

        @Override
        public boolean isFor(FluidStack stack) {
            StoreDoor.Fluids store = takesIn() ? store() : null;
            return store != null && hatch.lets(stack) && store.isFor(stack);
        }

        @Override
        public int placesFor(List<FluidStack> things) {
            StoreDoor.Fluids store = store();
            return store == null ? 0 : store.placesFor(things);
        }

        private boolean takesIn() {
            return hatch.direction() == HatchDirection.INPUT;
        }

        @Override
        public boolean gives() {
            return !takesIn();
        }

        @Override
        public long held(FluidStack what) {
            StoreDoor.Fluids store = store();
            return store == null || !takesIn() && !hatch.lets(what) ? 0 : store.held(what);
        }

        @Override
        public long take(FluidStack kind, long amount, boolean simulate) {
            StoreDoor.Fluids store = takesIn() ? null : store();
            return store == null || !hatch.lets(kind) ? 0 : store.take(kind, amount, simulate);
        }

        @Override
        public int getTanks() {
            IFluidHandler store = store();
            return store == null ? 0 : store.getTanks();
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            IFluidHandler store = store();
            FluidStack held = store == null ? FluidStack.EMPTY : store.getFluidInTank(tank);
            return held.isEmpty() || takesIn() || hatch.lets(held) ? held : FluidStack.EMPTY;
        }

        @Override
        public int getTankCapacity(int tank) {
            IFluidHandler store = store();
            return store == null ? 0 : store.getTankCapacity(tank);
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            IFluidHandler store = takesIn() ? store() : null;
            return store != null && hatch.lets(stack) && store.isFluidValid(tank, stack);
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            IFluidHandler store = takesIn() ? store() : null;
            return store == null || resource.isEmpty() || !hatch.lets(resource) ? 0 : store.fill(resource, action);
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            IFluidHandler store = takesIn() ? null : store();
            return store == null || resource.isEmpty() || !hatch.lets(resource)
                    ? FluidStack.EMPTY : store.drain(resource, action);
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            IFluidHandler store = takesIn() ? null : store();
            FluidStack first = store == null ? FluidStack.EMPTY : hatch.firstLet(store);
            return first.isEmpty() || maxDrain <= 0 ? FluidStack.EMPTY : store.drain(first.copyWithAmount(maxDrain), action);
        }
    }
}
