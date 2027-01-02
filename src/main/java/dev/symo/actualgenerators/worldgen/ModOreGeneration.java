package dev.symo.actualgenerators.worldgen;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.registry.ModDamageTypes;
import dev.symo.actualgenerators.registry.ModOres;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.HolderSet;
import net.minecraft.core.RegistrySetBuilder;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.worldgen.BootstrapContext;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.VerticalAnchor;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.configurations.OreConfiguration;
import net.minecraft.world.level.levelgen.placement.BiomeFilter;
import net.minecraft.world.level.levelgen.placement.CountPlacement;
import net.minecraft.world.level.levelgen.placement.HeightRangePlacement;
import net.minecraft.world.level.levelgen.placement.InSquarePlacement;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.world.level.levelgen.structure.templatesystem.RuleTest;
import net.minecraft.world.level.levelgen.structure.templatesystem.TagMatchTest;
import net.neoforged.neoforge.common.world.BiomeModifier;
import net.neoforged.neoforge.common.world.BiomeModifiers;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * Where the ores are, as data: {@code runData} writes every vein here into
 * {@code data/actualgenerators/worldgen/} and one biome modifier an ore into
 * {@code data/actualgenerators/neoforge/biome_modifier/}. Nothing in this class runs in a game;
 * the game reads the JSON, so a datapack moves any number and
 * {@code {"type": "neoforge:none"}} at a modifier's path takes that ore out of the world.
 *
 * <p>Each ore mirrors a vanilla ore that it is found like: the same vein size,
 * the same veins a chunk, the same heights, read off the game's own placements.
 */
public final class ModOreGeneration {

    /**
     * One kind of vein: the game's own ore feature with its numbers.
     *
     * @param deepslate    what it lays in deepslate; null for an ore that is only in stone
     * @param skippedInAir the share of the vein's blocks dropped where they would touch air
     */
    public record Vein(String name, Supplier<? extends Block> stone, @Nullable Supplier<? extends Block> deepslate,
                       int size, float skippedInAir, int perChunk, VerticalAnchor bottom, VerticalAnchor top) {

        public ResourceKey<ConfiguredFeature<?, ?>> configured() {
            return ResourceKey.create(Registries.CONFIGURED_FEATURE, id(name));
        }

        public ResourceKey<PlacedFeature> placed() {
            return ResourceKey.create(Registries.PLACED_FEATURE, id(name));
        }
    }

    /** One ore in the world: its veins, added to every overworld biome by one biome modifier. */
    public record Deposit(String name, List<Vein> veins) {

        public ResourceKey<BiomeModifier> modifier() {
            return ResourceKey.create(NeoForgeRegistries.Keys.BIOME_MODIFIERS, id(name));
        }
    }

    /** Iron's middle band, alone: no mountain band and no small veins, so lead is rarer than iron. */
    public static final Deposit LEAD = new Deposit("lead_ore", List.of(
            vein("lead_ore", ModOres.LEAD, 9, 0.0F, 10, VerticalAnchor.absolute(-24), VerticalAnchor.absolute(56))));
    /** Gold's main band. */
    public static final Deposit NICKEL = new Deposit("nickel_ore", List.of(
            vein("nickel_ore", ModOres.NICKEL, 9, 0.5F, 4, VerticalAnchor.absolute(-64), VerticalAnchor.absolute(32))));
    public static final Deposit SILVER = new Deposit("silver_ore", List.of(
            vein("silver_ore", ModOres.SILVER, 9, 0.5F, 4, VerticalAnchor.absolute(-64), VerticalAnchor.absolute(32))));
    /** Diamond's two: the small vein that shows in a cave wall half the time, and the buried one that never does. */
    public static final Deposit WOLFRAMITE = new Deposit("wolframite_ore", List.of(
            vein("wolframite_ore", ModOres.WOLFRAMITE, 4, 0.5F, 7, VerticalAnchor.aboveBottom(-80), VerticalAnchor.aboveBottom(80)),
            vein("wolframite_ore_buried", ModOres.WOLFRAMITE, 8, 1.0F, 4, VerticalAnchor.aboveBottom(-80), VerticalAnchor.aboveBottom(80))));
    /** Copper. */
    public static final Deposit BAUXITE = new Deposit("bauxite_ore", List.of(
            vein("bauxite_ore", ModOres.BAUXITE, 10, 0.0F, 16, VerticalAnchor.absolute(-16), VerticalAnchor.absolute(112))));
    /** Coal's lower band at a third of its count; a rock of its own, in stone only. */
    public static final Deposit ROCK_SALT = new Deposit("rock_salt", List.of(
            new Vein("rock_salt", ModOres.ROCK_SALT, null, 17, 0.0F, 6, VerticalAnchor.absolute(0), VerticalAnchor.absolute(192))));

    public static final List<Deposit> DEPOSITS = List.of(LEAD, NICKEL, SILVER, WOLFRAMITE, BAUXITE, ROCK_SALT);

    public static final RegistrySetBuilder BUILDER = new RegistrySetBuilder()
            .add(Registries.CONFIGURED_FEATURE, ModOreGeneration::configured)
            .add(Registries.PLACED_FEATURE, ModOreGeneration::placed)
            .add(NeoForgeRegistries.Keys.BIOME_MODIFIERS, ModOreGeneration::modifiers)
            .add(Registries.DAMAGE_TYPE, ModDamageTypes::all);

    private ModOreGeneration() {
    }

    public static List<Vein> veins() {
        List<Vein> out = new ArrayList<>();
        for (Deposit deposit : DEPOSITS) {
            out.addAll(deposit.veins());
        }
        return out;
    }

    private static Vein vein(String name, ModOres.Metal metal, int size, float skippedInAir, int perChunk,
                             VerticalAnchor bottom, VerticalAnchor top) {
        return new Vein(name, metal.ore(), metal.deepslateOre(), size, skippedInAir, perChunk, bottom, top);
    }

    private static ResourceLocation id(String name) {
        return ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID, name);
    }

    private static void configured(BootstrapContext<ConfiguredFeature<?, ?>> context) {
        RuleTest stone = new TagMatchTest(BlockTags.STONE_ORE_REPLACEABLES);
        RuleTest deepslate = new TagMatchTest(BlockTags.DEEPSLATE_ORE_REPLACEABLES);
        for (Vein vein : veins()) {
            List<OreConfiguration.TargetBlockState> targets = new ArrayList<>();
            targets.add(OreConfiguration.target(stone, vein.stone().get().defaultBlockState()));
            if (vein.deepslate() != null) {
                targets.add(OreConfiguration.target(deepslate, vein.deepslate().get().defaultBlockState()));
            }
            context.register(vein.configured(), new ConfiguredFeature<>(Feature.ORE,
                    new OreConfiguration(targets, vein.size(), vein.skippedInAir())));
        }
    }

    /** The game's own {@code commonOrePlacement}: so many a chunk, anywhere in it, most in the middle of the band. */
    private static void placed(BootstrapContext<PlacedFeature> context) {
        HolderGetter<ConfiguredFeature<?, ?>> features = context.lookup(Registries.CONFIGURED_FEATURE);
        for (Vein vein : veins()) {
            context.register(vein.placed(), new PlacedFeature(features.getOrThrow(vein.configured()), List.of(
                    CountPlacement.of(vein.perChunk()),
                    InSquarePlacement.spread(),
                    HeightRangePlacement.triangle(vein.bottom(), vein.top()),
                    BiomeFilter.biome())));
        }
    }

    private static void modifiers(BootstrapContext<BiomeModifier> context) {
        HolderGetter<Biome> biomes = context.lookup(Registries.BIOME);
        HolderGetter<PlacedFeature> placed = context.lookup(Registries.PLACED_FEATURE);
        for (Deposit deposit : DEPOSITS) {
            context.register(deposit.modifier(), new BiomeModifiers.AddFeaturesBiomeModifier(
                    biomes.getOrThrow(BiomeTags.IS_OVERWORLD),
                    HolderSet.direct(deposit.veins().stream().map(vein -> placed.getOrThrow(vein.placed())).toList()),
                    GenerationStep.Decoration.UNDERGROUND_ORES));
        }
    }
}
