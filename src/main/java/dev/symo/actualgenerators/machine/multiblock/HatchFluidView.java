package dev.symo.actualgenerators.machine.multiblock;

import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * The tanks of every fluid hatch of one kind in a shell, as one handler: tank {@code n} is the
 * {@code n}th hatch's. A fill goes into the first tank with room and on to the next; a drain
 * comes out of every tank holding that fluid until the amount is met. The list is the
 * controller's, rebuilt on every validation; a broken hatch is skipped until then.
 */
public final class HatchFluidView implements IFluidHandler {
    private final List<HatchBlockEntity> hatches;

    public HatchFluidView(List<HatchBlockEntity> hatches) {
        this.hatches = hatches;
    }

    private @Nullable FluidTank tank(int index) {
        for (HatchBlockEntity hatch : hatches) {
            if (!hatch.isThere()) {
                continue;
            }
            if (index == 0) {
                return hatch.tank();
            }
            index--;
        }
        return null;
    }

    @Override
    public int getTanks() {
        int total = 0;
        for (HatchBlockEntity hatch : hatches) {
            if (hatch.isThere()) {
                total++;
            }
        }
        return total;
    }

    @Override
    public FluidStack getFluidInTank(int index) {
        FluidTank tank = tank(index);
        return tank == null ? FluidStack.EMPTY : tank.getFluid();
    }

    @Override
    public int getTankCapacity(int index) {
        FluidTank tank = tank(index);
        return tank == null ? 0 : tank.getCapacity();
    }

    @Override
    public boolean isFluidValid(int index, FluidStack stack) {
        FluidTank tank = tank(index);
        return tank != null && tank.isFluidValid(stack);
    }

    @Override
    public int fill(FluidStack resource, FluidAction action) {
        if (resource.isEmpty()) {
            return 0;
        }
        FluidStack left = resource.copy();
        int filled = 0;
        for (int index = 0; index < getTanks() && !left.isEmpty(); index++) {
            FluidTank tank = tank(index);
            if (tank == null) {
                continue;
            }
            int put = tank.fill(left, action);
            filled += put;
            left.shrink(put);
        }
        return filled;
    }

    @Override
    public FluidStack drain(FluidStack resource, FluidAction action) {
        if (resource.isEmpty()) {
            return FluidStack.EMPTY;
        }
        FluidStack drained = FluidStack.EMPTY;
        int want = resource.getAmount();
        for (int index = 0; index < getTanks() && want > 0; index++) {
            FluidTank tank = tank(index);
            if (tank == null || !FluidStack.isSameFluidSameComponents(tank.getFluid(), resource)) {
                continue;
            }
            FluidStack got = tank.drain(resource.copyWithAmount(want), action);
            if (got.isEmpty()) {
                continue;
            }
            if (drained.isEmpty()) {
                drained = got;
            } else {
                drained.grow(got.getAmount());
            }
            want -= got.getAmount();
        }
        return drained;
    }

    @Override
    public FluidStack drain(int maxDrain, FluidAction action) {
        for (int index = 0; index < getTanks(); index++) {
            FluidStack held = getFluidInTank(index);
            if (!held.isEmpty()) {
                return drain(held.copyWithAmount(maxDrain), action);
            }
        }
        return FluidStack.EMPTY;
    }

    /** What {@link #fill} would leave over of these, one after the other, with nothing filled. */
    public List<FluidStack> leftOver(List<FluidStack> stacks) {
        // What each tank would have taken by then: a tank says what it takes of one fluid, not of two.
        FluidStack[] taken = new FluidStack[getTanks()];
        List<FluidStack> over = new ArrayList<>();
        for (FluidStack stack : stacks) {
            FluidStack left = stack.copy();
            for (int index = 0; index < taken.length && !left.isEmpty(); index++) {
                FluidTank tank = tank(index);
                boolean fresh = taken[index] == null;
                if (tank == null || !fresh && !FluidStack.isSameFluidSameComponents(taken[index], left)) {
                    continue;
                }
                int before = fresh ? 0 : taken[index].getAmount();
                int offer = (int) Math.min(Integer.MAX_VALUE, (long) before + left.getAmount());
                int put = tank.fill(left.copyWithAmount(offer), FluidAction.SIMULATE) - before;
                if (put > 0) {
                    taken[index] = left.copyWithAmount(before + put);
                    left.shrink(put);
                }
            }
            if (!left.isEmpty()) {
                over.add(left);
            }
        }
        return over;
    }

    /** Whether any hatch's Filter lets this fluid in. */
    public boolean lets(FluidStack sample) {
        for (HatchBlockEntity hatch : hatches) {
            if (hatch.isThere() && hatch.lets(sample)) {
                return true;
            }
        }
        return false;
    }

    /** Millibuckets of one plain fluid across every tank: with something on it, it is another one, and a drain passes over it too. */
    public int amountOf(Fluid fluid) {
        long total = 0;
        for (int index = 0; index < getTanks(); index++) {
            FluidStack held = getFluidInTank(index);
            if (held.is(fluid) && held.isComponentsPatchEmpty()) {
                total += held.getAmount();
            }
        }
        return (int) Math.min(Integer.MAX_VALUE, total);
    }
}
