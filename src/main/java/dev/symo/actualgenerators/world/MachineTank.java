package dev.symo.actualgenerators.world;

import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;

import java.util.function.IntSupplier;

/** The tank of a one-block machine or a hatch, whose size follows its upgrades, its grade and the config as they are now. */
public class MachineTank extends FluidTank {
    private final IntSupplier size;
    private final Runnable onChange;

    public MachineTank(IntSupplier size, Runnable onChange) {
        super(1);
        this.size = size;
        this.onChange = onChange;
    }

    @Override
    public int getCapacity() {
        return size.getAsInt();
    }

    /**
     * {@code FluidTank.fill} reads its field and never {@link #getCapacity}, so the field is set first.
     * One that holds more than its size (an upgrade out, a config turned down) is never asked: it would
     * cut what it holds down to the size.
     */
    @Override
    public int fill(FluidStack resource, FluidAction action) {
        setCapacity(getCapacity());
        return getFluidAmount() >= getCapacity() ? 0 : super.fill(resource, action);
    }

    /** How much more of a fluid goes in: nothing while another one is in it. */
    public int roomFor(FluidStack resource) {
        return !isEmpty() && !FluidStack.isSameFluidSameComponents(getFluid(), resource) ? 0
                : Math.max(0, getCapacity() - getFluidAmount());
    }

    @Override
    protected void onContentsChanged() {
        onChange.run();
    }
}
