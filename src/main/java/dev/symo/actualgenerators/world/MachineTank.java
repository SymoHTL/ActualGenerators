package dev.symo.actualgenerators.world;

import dev.symo.actualgenerators.registry.ModDataComponents;
import net.minecraft.core.component.DataComponentMap;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.SimpleFluidContent;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;

import java.util.List;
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
        return !isEmpty() && !FluidStack.isSameFluidSameComponents(getFluid(), resource) ? 0 : room();
    }

    /** How much more of what is in it goes in: nothing, and never less, when it holds more than its size. */
    public int room() {
        return Math.max(0, getCapacity() - getFluidAmount());
    }

    /** What is in it, onto the item of the block it belongs to. */
    public void putOnItem(DataComponentMap.Builder item) {
        putOnItem(item, List.of(this));
    }

    /** The same for a block with several tanks, no two of which ever hold the same fluid. */
    static void putOnItem(DataComponentMap.Builder item, List<MachineTank> tanks) {
        List<SimpleFluidContent> held = tanks.stream().filter(tank -> !tank.isEmpty()).map(tank -> SimpleFluidContent.copyOf(tank.getFluid())).toList();
        if (!held.isEmpty()) {
            item.set(ModDataComponents.FLUIDS.get(), held);
        }
    }

    /** What the item carried, past its size if that shrank meanwhile. */
    public void takeOffItem(List<SimpleFluidContent> held) {
        if (!held.isEmpty()) {
            setFluid(held.getFirst().copy());
        }
    }

    @Override
    protected void onContentsChanged() {
        onChange.run();
    }
}
