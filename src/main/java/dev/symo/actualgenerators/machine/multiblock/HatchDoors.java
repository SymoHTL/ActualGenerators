package dev.symo.actualgenerators.machine.multiblock;

import dev.symo.actualgenerators.machine.Movers;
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
 * and finds nothing while it does not.
 */
final class HatchDoors {
    private HatchDoors() {
    }

    /** Items. What an output hatch may not give is not shown there either. */
    record Items(HatchBlockEntity hatch, @Nullable Direction side) implements IItemHandler {
        private @Nullable StoreItems store() {
            MultiblockControllerBlockEntity controller = hatch.controller();
            return controller == null || !hatch.opensTo(side) ? null : controller.doorItems();
        }

        private boolean takesIn() {
            return hatch.direction() == HatchDirection.INPUT;
        }

        /** Everything another inventory gives that the Filter lets through and the store has room for. */
        boolean pull(IItemHandler theirs) {
            StoreItems store = takesIn() ? store() : null;
            boolean moved = false;
            for (int slot = 0; store != null && slot < theirs.getSlots(); slot++) {
                for (int ask = 0; ask < Movers.ASKS_PER_SLOT; ask++) {
                    ItemStack offered = theirs.extractItem(slot, Integer.MAX_VALUE, true);
                    int room = offered.isEmpty() || !hatch.lets(offered) ? 0 : store.insert(offered, offered.getCount(), true);
                    ItemStack taken = room <= 0 ? ItemStack.EMPTY : theirs.extractItem(slot, room, false);
                    if (taken.isEmpty()) {
                        break;
                    }
                    store.insert(taken, taken.getCount(), false);
                    moved = true;
                    if (room < offered.getCount()) {
                        break;
                    }
                }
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
            IItemHandler store = store();
            ItemStack held = store == null ? ItemStack.EMPTY : store.getStackInSlot(slot);
            return held.isEmpty() || takesIn() || hatch.lets(held) ? held : ItemStack.EMPTY;
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            IItemHandler store = takesIn() ? store() : null;
            return store == null || stack.isEmpty() || !hatch.lets(stack) ? stack : store.insertItem(slot, stack, simulate);
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            IItemHandler store = takesIn() ? null : store();
            return store == null || amount <= 0 || !hatch.lets(store.getStackInSlot(slot))
                    ? ItemStack.EMPTY : store.extractItem(slot, amount, simulate);
        }

        @Override
        public int getSlotLimit(int slot) {
            IItemHandler store = store();
            return store == null ? 0 : store.getSlotLimit(slot);
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            IItemHandler store = takesIn() ? store() : null;
            return store != null && hatch.lets(stack) && store.isItemValid(slot, stack);
        }
    }

    /** Fluids. Asked for no fluid by name, an output hatch gives the first one its Filter allows. */
    record Fluids(HatchBlockEntity hatch, @Nullable Direction side) implements IFluidHandler {
        private @Nullable IFluidHandler store() {
            MultiblockControllerBlockEntity controller = hatch.controller();
            return controller == null || !hatch.opensTo(side) ? null : controller.doorFluids();
        }

        private boolean takesIn() {
            return hatch.direction() == HatchDirection.INPUT;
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
