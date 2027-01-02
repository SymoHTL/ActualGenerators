package dev.symo.actualgenerators.machine.multiblock;

import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.Predicate;

/**
 * A door of a store as somebody with a Filter of its own takes out of it: of a kind that lies there in several forms it gives one
 * that gets past that Filter as well, whichever the store shows to others. In, it is the door it is made of. For the length of one
 * send, as {@link StoreDoor.Items#opened} is.
 */
record FilteredDoor(StoreDoor.Items door, Predicate<ItemStack> lets) implements StoreDoor.Items {
    private Predicate<ItemStack> and(Predicate<ItemStack> others) {
        return stack -> lets.test(stack) && others.test(stack);
    }

    @Override
    public ItemStack getStackInSlot(int slot) {
        return door.getStackInSlot(slot, lets);
    }

    @Override
    public ItemStack getStackInSlot(int slot, Predicate<ItemStack> others) {
        return door.getStackInSlot(slot, and(others));
    }

    @Override
    public long listed(int slot, Predicate<ItemStack> others) {
        return door.listed(slot, and(others));
    }

    @Override
    public ItemStack extractItem(int slot, int amount, boolean simulate) {
        return door.extractItem(slot, amount, simulate, lets);
    }

    @Override
    public ItemStack extractItem(int slot, int amount, boolean simulate, Predicate<ItemStack> others) {
        return door.extractItem(slot, amount, simulate, and(others));
    }

    @Override
    public long take(ItemStack kind, long amount, boolean simulate) {
        return lets.test(kind) ? door.take(kind, amount, simulate) : 0;
    }

    // ------------------------------------------------------------------ as the door is

    @Override
    public @Nullable Object storeBehind() {
        return door.storeBehind();
    }

    @Override
    public boolean gives() {
        return door.gives();
    }

    @Override
    public long held(ItemStack what) {
        return door.held(what);
    }

    @Override
    public int slotFor(ItemStack thing) {
        return door.slotFor(thing);
    }

    @Override
    public @Nullable Trial<ItemStack> trial() {
        return door.trial();
    }

    @Override
    public boolean isFor(ItemStack thing) {
        return door.isFor(thing);
    }

    @Override
    public int placesFor(List<ItemStack> things) {
        return door.placesFor(things);
    }

    @Override
    public int getSlots() {
        return door.getSlots();
    }

    @Override
    public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
        return door.insertItem(slot, stack, simulate);
    }

    @Override
    public int getSlotLimit(int slot) {
        return door.getSlotLimit(slot);
    }

    @Override
    public boolean isItemValid(int slot, ItemStack stack) {
        return door.isItemValid(slot, stack);
    }
}
