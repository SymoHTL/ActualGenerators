package dev.symo.actualgenerators.logistics;

import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

import java.util.List;

/** {@link SystemItems} for the fluids of a system. */
final class SystemFluids implements IFluidHandler {
    private final SystemStore system;
    private final int ways;
    private final List<FluidStack> out;

    private SystemFluids(SystemStore system, int ways, List<FluidStack> out) {
        this.system = system;
        this.ways = ways;
        this.out = out;
    }

    static SystemFluids into(SystemStore system, int ways) {
        return new SystemFluids(system, ways, List.of());
    }

    static SystemFluids outOf(SystemStore system, List<FluidStack> out) {
        return new SystemFluids(system, out.size(), out);
    }

    SystemStore system() {
        return system;
    }

    static boolean areOne(IFluidHandler from, IFluidHandler to) {
        return from instanceof SystemFluids a && to instanceof SystemFluids b && a.system.identity() == b.system.identity();
    }

    @Override
    public int getTanks() {
        return ways;
    }

    @Override
    public FluidStack getFluidInTank(int tank) {
        if (tank >= out.size()) {
            return FluidStack.EMPTY;
        }
        FluidStack fluid = out.get(tank);
        return fluid.copyWithAmount(LinkTransfer.clampToInt(system.held(fluid)));
    }

    @Override
    public int getTankCapacity(int tank) {
        return Integer.MAX_VALUE;
    }

    @Override
    public boolean isFluidValid(int tank, FluidStack stack) {
        return true;
    }

    @Override
    public int fill(FluidStack resource, FluidAction action) {
        return resource.isEmpty() ? 0 : (int) system.insert(resource, resource.getAmount(), action.simulate());
    }

    @Override
    public FluidStack drain(FluidStack resource, FluidAction action) {
        int came = out.isEmpty() || resource.isEmpty() ? 0 : (int) system.extract(resource, resource.getAmount(), action.simulate());
        return came <= 0 ? FluidStack.EMPTY : resource.copyWithAmount(came);
    }

    /** By name alone: "whatever you have" is no question to ask a system. */
    @Override
    public FluidStack drain(int maxDrain, FluidAction action) {
        return FluidStack.EMPTY;
    }
}
