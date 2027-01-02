package dev.symo.actualgenerators.world;

import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/**
 * Two tanks behind one door, as a pipe, a pad and a tooltip see them. Every fluid has one of the two it may go into, by the tanks' own
 * say, so what is asked for by its name comes out of one of them.
 */
record TwoTanks(MachineTank first, MachineTank second) implements IFluidHandler {
    private MachineTank at(int index) {
        return index == 0 ? first : second;
    }

    @Override
    public int getTanks() {
        return 2;
    }

    @Override
    public FluidStack getFluidInTank(int index) {
        return at(index).getFluid();
    }

    @Override
    public int getTankCapacity(int index) {
        return at(index).getCapacity();
    }

    @Override
    public boolean isFluidValid(int index, FluidStack stack) {
        return at(index).isFluidValid(stack);
    }

    @Override
    public int fill(FluidStack resource, FluidAction action) {
        return first.isFluidValid(resource) ? first.fill(resource, action) : second.fill(resource, action);
    }

    @Override
    public FluidStack drain(FluidStack resource, FluidAction action) {
        FluidStack gave = first.drain(resource, action);
        return gave.isEmpty() ? second.drain(resource, action) : gave;
    }

    @Override
    public FluidStack drain(int maxDrain, FluidAction action) {
        return first.isEmpty() ? second.drain(maxDrain, action) : first.drain(maxDrain, action);
    }
}
