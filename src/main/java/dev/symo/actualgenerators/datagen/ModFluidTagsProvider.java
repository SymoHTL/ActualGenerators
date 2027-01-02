package dev.symo.actualgenerators.datagen;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.registry.ModFluids;
import dev.symo.actualgenerators.registry.ModTags;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.minecraft.data.tags.FluidTagsProvider;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.common.data.ExistingFileHelper;

import java.util.concurrent.CompletableFuture;

public class ModFluidTagsProvider extends FluidTagsProvider {

    public ModFluidTagsProvider(PackOutput output,
                                CompletableFuture<HolderLookup.Provider> registries,
                                ExistingFileHelper existingFileHelper) {
        super(output, registries, ActualGenerators.MODID, existingFileHelper);
    }

    @Override
    protected void addTags(HolderLookup.Provider registries) {
        // Corium burns and glows like lava, so it is lava to everything that asks.
        tag(FluidTags.LAVA).add(ModFluids.CORIUM.get(), ModFluids.CORIUM_FLOWING.get());
        // What heats an Annihilation Furnace: corium fully, lava poorly. Packs add their own.
        tag(ModTags.Fluids.ANNIHILATION_HEAT_STRONG).add(ModFluids.CORIUM.get(), ModFluids.CORIUM_FLOWING.get());
        tag(ModTags.Fluids.ANNIHILATION_HEAT_WEAK).addTag(FluidTags.LAVA);
        // The two fluids themselves and not their tags: Corium is in the tag of lava, and other mods put dear ones into that of water.
        tag(ModTags.Fluids.ENDLESS_IN_LARGE_POOLS).add(Fluids.WATER, Fluids.LAVA);
        tag(ModTags.Fluids.ETHANOL).add(ModFluids.ETHANOL.source().get(), ModFluids.ETHANOL.flowing().get());
        tag(ModTags.Fluids.ETHYLENE).add(ModFluids.ETHYLENE.source().get(), ModFluids.ETHYLENE.flowing().get());
        tag(ModTags.Fluids.EXPERIENCE).add(ModFluids.LIQUID_EXPERIENCE.source().get(), ModFluids.LIQUID_EXPERIENCE.flowing().get());
        tag(ModTags.Fluids.BRINE).add(ModFluids.THERMAL_BRINE.source().get(), ModFluids.THERMAL_BRINE.flowing().get());
    }
}
