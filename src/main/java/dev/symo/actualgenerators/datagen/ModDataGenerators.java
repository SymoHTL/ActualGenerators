package dev.symo.actualgenerators.datagen;

import dev.symo.actualgenerators.ActualGenerators;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.DataGenerator;
import net.minecraft.data.PackOutput;
import net.minecraft.data.loot.LootTableProvider;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import dev.symo.actualgenerators.worldgen.ModOreGeneration;
import net.neoforged.neoforge.common.data.DatapackBuiltinEntriesProvider;
import net.neoforged.neoforge.common.data.ExistingFileHelper;
import net.neoforged.neoforge.data.event.GatherDataEvent;

import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

/**
 * Entry point for {@code ./gradlew runData}. Everything that can be generated is generated —
 * nothing under {@code src/generated/resources} should ever be edited by hand.
 */
@EventBusSubscriber(modid = ActualGenerators.MODID)
public final class ModDataGenerators {

    private ModDataGenerators() {
    }

    @SubscribeEvent
    public static void gatherData(GatherDataEvent event) {
        DataGenerator generator = event.getGenerator();
        PackOutput output = generator.getPackOutput();
        ExistingFileHelper existingFileHelper = event.getExistingFileHelper();
        CompletableFuture<HolderLookup.Provider> registries = event.getLookupProvider();

        generator.addProvider(event.includeClient(), new ModBlockStateProvider(output, existingFileHelper));
        generator.addProvider(event.includeClient(), new ModItemModelProvider(output, existingFileHelper));
        generator.addProvider(event.includeClient(), new ModLanguageProvider(output));
        generator.addProvider(event.includeClient(), new ModGermanLanguageProvider(output));
        generator.addProvider(event.includeClient(), new ModSoundProvider(output, existingFileHelper));
        generator.addProvider(event.includeClient(), new ModGuideStructureProvider(output));

        ModBlockTagsProvider blockTags = new ModBlockTagsProvider(output, registries, existingFileHelper);
        generator.addProvider(event.includeServer(), blockTags);
        generator.addProvider(event.includeServer(),
                new ModItemTagsProvider(output, registries, blockTags.contentsGetter(), existingFileHelper));
        generator.addProvider(event.includeServer(), new ModFluidTagsProvider(output, registries, existingFileHelper));
        generator.addProvider(event.includeServer(), new ModEffectTagsProvider(output, registries, existingFileHelper));
        generator.addProvider(event.includeServer(), new ModRecipeProvider(output, registries));
        generator.addProvider(event.includeServer(), new CuriosSlotProvider(output));
        generator.addProvider(event.includeServer(), new ModGameTestStructureProvider(output));
        // The ores' veins and the biome modifier each is added by, and what a black hole does to whoever falls in: all of that is data.
        DatapackBuiltinEntriesProvider data = new DatapackBuiltinEntriesProvider(
                output, registries, ModOreGeneration.BUILDER, Set.of(ActualGenerators.MODID));
        generator.addProvider(event.includeServer(), data);
        generator.addProvider(event.includeServer(), new ModDamageTagsProvider(output, data.getRegistryProvider(), existingFileHelper));
        generator.addProvider(event.includeServer(), new ModEntityTagsProvider(output, registries, existingFileHelper));
        generator.addProvider(event.includeServer(), new LootTableProvider(
                output,
                Set.of(),
                List.of(new LootTableProvider.SubProviderEntry(ModBlockLootProvider::new, LootContextParamSets.BLOCK)),
                registries));
    }
}
