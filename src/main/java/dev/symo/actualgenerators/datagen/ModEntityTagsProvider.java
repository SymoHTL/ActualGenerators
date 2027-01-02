package dev.symo.actualgenerators.datagen;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.registry.ModEntities;
import dev.symo.actualgenerators.registry.ModTags;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.minecraft.data.tags.EntityTypeTagsProvider;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.data.ExistingFileHelper;

import java.util.concurrent.CompletableFuture;

/** What a black hole leaves alone, and that nobody carries one off, in a net or through a portal: what moves such things asks these tags. */
public class ModEntityTagsProvider extends EntityTypeTagsProvider {
    public ModEntityTagsProvider(PackOutput output, CompletableFuture<HolderLookup.Provider> registries, ExistingFileHelper existingFileHelper) {
        super(output, registries, ActualGenerators.MODID, existingFileHelper);
    }

    @Override
    protected void addTags(HolderLookup.Provider registries) {
        tag(Tags.EntityTypes.TELEPORTING_NOT_SUPPORTED).add(ModEntities.BLACK_HOLE.get());
        tag(Tags.EntityTypes.CAPTURING_NOT_SUPPORTED).add(ModEntities.BLACK_HOLE.get());

        // A chest that is another one for every player, and what a player who died leaves behind. Packs add their own.
        tag(ModTags.Entities.BLACK_HOLE_IMMUNE)
                .addOptional(ResourceLocation.fromNamespaceAndPath("lootr", "lootr_minecart"))
                .addOptional(ResourceLocation.fromNamespaceAndPath("corpse", "corpse"));
    }
}
