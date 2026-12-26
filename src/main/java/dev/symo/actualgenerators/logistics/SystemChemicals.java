package dev.symo.actualgenerators.logistics;

import net.minecraft.resources.ResourceLocation;

import java.util.List;

/** {@link SystemItems} for the chemicals of a system that keeps them ({@link SystemStore#keepsChemicals}). */
final class SystemChemicals implements ChemicalStore {
    private final SystemStore system;
    private final List<ResourceLocation> out;

    private SystemChemicals(SystemStore system, List<ResourceLocation> out) {
        this.system = system;
        this.out = out;
    }

    static SystemChemicals into(SystemStore system) {
        return new SystemChemicals(system, List.of());
    }

    static SystemChemicals outOf(SystemStore system, List<ResourceLocation> out) {
        return new SystemChemicals(system, out);
    }

    SystemStore system() {
        return system;
    }

    static boolean areOne(ChemicalStore from, ChemicalStore to) {
        return from instanceof SystemChemicals a && to instanceof SystemChemicals b && a.system.identity() == b.system.identity();
    }

    @Override
    public int tanks() {
        return out.size();
    }

    @Override
    public ResourceLocation chemicalIn(int tank) {
        return out.get(tank);
    }

    @Override
    public long amountIn(int tank) {
        return system.heldOfChemical(out.get(tank));
    }

    @Override
    public long insert(ResourceLocation chemical, long amount, boolean simulate) {
        return amount <= 0 ? 0 : system.insertChemical(chemical, amount, simulate);
    }

    @Override
    public long extract(ResourceLocation chemical, long amount, boolean simulate) {
        return out.isEmpty() || amount <= 0 ? 0 : system.extractChemical(chemical, amount, simulate);
    }
}
