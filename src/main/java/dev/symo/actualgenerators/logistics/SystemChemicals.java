package dev.symo.actualgenerators.logistics;

import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/** {@link SystemItems} for the chemicals of a system that keeps them ({@link SystemStore#keepsChemicals}). */
record SystemChemicals(SystemStore system, int ways) implements ChemicalStore, WholeSystem {
    @Override
    public int tanks() {
        return ways;
    }

    @Override
    public @Nullable ResourceLocation chemicalIn(int tank) {
        return null;
    }

    @Override
    public long amountIn(int tank) {
        return 0;
    }

    @Override
    public boolean isFor(int tank, ResourceLocation chemical) {
        return true;
    }

    @Override
    public boolean takes(int tank, ResourceLocation chemical) {
        return true;
    }

    @Override
    public long insert(ResourceLocation chemical, long amount, boolean simulate) {
        return amount <= 0 ? 0 : system.insertChemical(chemical, amount, simulate);
    }

    @Override
    public long extract(ResourceLocation chemical, long amount, boolean simulate) {
        return 0;
    }
}
