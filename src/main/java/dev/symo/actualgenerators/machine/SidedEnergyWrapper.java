package dev.symo.actualgenerators.machine;

import dev.symo.actualgenerators.machine.multiblock.StoreDoor;
import net.neoforged.neoforge.energy.IEnergyStorage;

/**
 * The view of a machine's energy buffer that a particular face exposes to the outside world.
 *
 * <p>The buffer itself stays fully capable; this wrapper is what enforces the face's
 * {@link IoMode}, so a face set to output cannot be used to push energy in.
 *
 * <p>Every face of a machine and every hatch of a multiblock leads into the one buffer behind it, and says so.
 */
public record SidedEnergyWrapper(MachineEnergyStorage delegate, IoMode mode, boolean unthrottled)
        implements IEnergyStorage, StoreDoor {

    public SidedEnergyWrapper(MachineEnergyStorage delegate, IoMode mode) {
        this(delegate, mode, false);
    }

    /**
     * A view with no rate at all: what a multiblock's hatches hand out.
     *
     * <p>A hatch is a door in a wall the player built, not a machine face with a dial on it. The
     * box's size already decides what it makes and what it holds, and a second limit on the way
     * out is a number nobody asked for -- so the buffer, and whatever is on the other side, are
     * the only limits.
     */
    public static SidedEnergyWrapper unthrottled(MachineEnergyStorage delegate, IoMode mode) {
        return new SidedEnergyWrapper(delegate, mode, true);
    }

    @Override
    public Object storeBehind() {
        return delegate;
    }

    @Override
    public int receiveEnergy(int toReceive, boolean simulate) {
        if (!mode.canInput() || toReceive <= 0 || delegate.isOver()) {
            return 0;
        }
        if (!unthrottled) {
            return delegate.receiveEnergy(toReceive, simulate);
        }
        int accepted = (int) Math.min(toReceive, delegate.room());
        if (accepted > 0 && !simulate) {
            delegate.generate(accepted);
        }
        return accepted;
    }

    @Override
    public int extractEnergy(int toExtract, boolean simulate) {
        if (!mode.canOutput() || toExtract <= 0 || delegate.isOver()) {
            return 0;
        }
        if (!unthrottled) {
            return delegate.extractEnergy(toExtract, simulate);
        }
        int taken = (int) Math.min(toExtract, delegate.stored());
        if (taken > 0 && !simulate) {
            delegate.consume(taken);
        }
        return taken;
    }

    @Override
    public int getEnergyStored() {
        return delegate.getEnergyStored();
    }

    @Override
    public int getMaxEnergyStored() {
        return delegate.getMaxEnergyStored();
    }

    @Override
    public boolean canExtract() {
        return mode.canOutput() && (unthrottled || delegate.canExtract());
    }

    @Override
    public boolean canReceive() {
        return mode.canInput() && (unthrottled || delegate.canReceive());
    }
}
