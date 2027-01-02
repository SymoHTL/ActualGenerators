package dev.symo.actualgenerators.datagen;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.item.gear.GearModule;
import dev.symo.actualgenerators.machine.MachineTier;
import dev.symo.actualgenerators.machine.multiblock.HatchDirection;
import dev.symo.actualgenerators.machine.multiblock.HatchKind;
import dev.symo.actualgenerators.recipe.BlastSmeltingRecipe;
import dev.symo.actualgenerators.recipe.ChemicalRecipe;
import dev.symo.actualgenerators.recipe.CrushingRecipe;
import dev.symo.actualgenerators.recipe.FilterCopyRecipe;
import dev.symo.actualgenerators.recipe.HatchRecipe;
import dev.symo.actualgenerators.recipe.OreMapRecipe;
import dev.symo.actualgenerators.recipe.RackCrystalsRecipe;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModFluids;
import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.registry.ModOres;
import dev.symo.actualgenerators.registry.ModTags;
import com.mojang.logging.LogUtils;
import dev.symo.actualgenerators.storage.StorageRing;
import dev.symo.actualgenerators.storage.StoreAddOn;
import net.minecraft.advancements.Advancement;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.PackOutput;
import net.minecraft.data.recipes.RecipeCategory;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.data.recipes.RecipeProvider;
import net.minecraft.data.recipes.ShapedRecipeBuilder;
import net.minecraft.data.recipes.ShapelessRecipeBuilder;
import net.minecraft.data.recipes.SimpleCookingRecipeBuilder;
import net.minecraft.data.recipes.SpecialRecipeBuilder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.conditions.ICondition;
import net.neoforged.neoforge.common.conditions.ModLoadedCondition;
import net.neoforged.neoforge.common.crafting.CompoundIngredient;
import net.neoforged.neoforge.common.crafting.DataComponentIngredient;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/**
 * What the Resonance Crusher knows how to take apart.
 *
 * <p>Ore recipes are written against the common {@code c:ores/*} tags rather than vanilla blocks,
 * so another mod's iron ore crushes exactly like vanilla's without either mod knowing about the
 * other. The numbers here are the plain yield; the extra a tuned crusher shakes loose is a config
 * value, not a recipe one.
 */
public class ModRecipeProvider extends RecipeProvider {
    private static final Logger LOGGER = LogUtils.getLogger();

    public ModRecipeProvider(PackOutput output, CompletableFuture<HolderLookup.Provider> registries) {
        super(output, registries);
    }

    @Override
    protected void buildRecipes(RecipeOutput output) {
        // Metals go through dust, which is what lets raw ore be worth crushing at all: raw iron
        // into more raw iron would be a duplication bug wearing a machine costume, so it crushes
        // into a dust that smelts back into exactly one ingot.
        crushMetal(output, "iron", Tags.Items.ORES_IRON, 2, Tags.Items.RAW_MATERIALS_IRON, Tags.Items.STORAGE_BLOCKS_RAW_IRON, ModItems.IRON_DUST.get());
        // An ore of it drops two to five raw copper and not one.
        crushMetal(output, "copper", Tags.Items.ORES_COPPER, 5, Tags.Items.RAW_MATERIALS_COPPER, Tags.Items.STORAGE_BLOCKS_RAW_COPPER, ModItems.COPPER_DUST.get());
        crushMetal(output, "gold", Tags.Items.ORES_GOLD, 2, Tags.Items.RAW_MATERIALS_GOLD, Tags.Items.STORAGE_BLOCKS_RAW_GOLD, ModItems.GOLD_DUST.get());
        crushTag(output, "coal_ore", Tags.Items.ORES_COAL, Items.COAL, 2);
        crushTag(output, "redstone_ore", Tags.Items.ORES_REDSTONE, Items.REDSTONE, 8);
        crushTag(output, "lapis_ore", Tags.Items.ORES_LAPIS, Items.LAPIS_LAZULI, 12);
        crushTag(output, "diamond_ore", Tags.Items.ORES_DIAMOND, Items.DIAMOND, 2);
        crushTag(output, "emerald_ore", Tags.Items.ORES_EMERALD, Items.EMERALD, 2);
        crushTag(output, "quartz_ore", Tags.Items.ORES_QUARTZ, Items.QUARTZ, 2);
        crush(output, "coal", Ingredient.of(ItemTags.COALS), 1, new ItemStack(ModItems.COAL_DUST.get()), 0);
        crush(output, "calcite", Ingredient.of(Items.CALCITE), 1, new ItemStack(ModItems.CALCITE_DUST.get()), 0);

        // And the gravel cycle, which is cheap, fast, and the thing a new crusher gets pointed at
        // first because a player always has cobble to spare.
        crush(output, "gravel", Ingredient.of(Items.COBBLESTONE), 1, new ItemStack(Items.GRAVEL), 40);
        crush(output, "sand", Ingredient.of(Items.GRAVEL), 1, new ItemStack(Items.SAND), 40);
        // Three and not the four it is made of: a tuned crusher shakes one more loose now and then, and that has to stay under
        // what went in. Gate RecipeLoopTests.
        crush(output, "sand_from_sandstone", Ingredient.of(Tags.Items.SANDSTONE_UNCOLORED_BLOCKS), 1, new ItemStack(Items.SAND, 3), 40);
        crush(output, "red_sand_from_sandstone", Ingredient.of(Tags.Items.SANDSTONE_RED_BLOCKS), 1, new ItemStack(Items.RED_SAND, 3), 40);

        // What a hand gets less of out of the same thing in a crafting table.
        crush(output, "sugar", Ingredient.of(Items.SUGAR_CANE), 1, new ItemStack(Items.SUGAR, 2), 0);
        crush(output, "bone_meal", Ingredient.of(Tags.Items.BONES), 1, new ItemStack(Items.BONE_MEAL, 5), 0);
        crush(output, "blaze_powder", Ingredient.of(Tags.Items.RODS_BLAZE), 1, new ItemStack(Items.BLAZE_POWDER, 4), 0);
        crush(output, "calcite_dust_from_dripstone", Ingredient.of(Items.DRIPSTONE_BLOCK), 1, new ItemStack(ModItems.CALCITE_DUST.get(), 2), 0);
        // Made of four each: three back, for the same reason.
        crush(output, "string", Ingredient.of(ItemTags.WOOL), 1, new ItemStack(Items.STRING, 3), 0);
        crush(output, "magma_cream", Ingredient.of(Items.MAGMA_BLOCK), 1, new ItemStack(Items.MAGMA_CREAM, 3), 0);
        crush(output, "netherite_scrap", Ingredient.of(Tags.Items.ORES_NETHERITE_SCRAP), 1, new ItemStack(Items.NETHERITE_SCRAP, 2), 200);

        // And the way back: a dust is worth exactly one ingot, in either kind of furnace.
        smelt(output, ModTags.Items.DUSTS_IRON, Items.IRON_INGOT, "iron");
        smelt(output, ModTags.Items.DUSTS_COPPER, Items.COPPER_INGOT, "copper");
        smelt(output, ModTags.Items.DUSTS_GOLD, Items.GOLD_INGOT, "gold");

        ores(output);
        crafting(output);
        blastSmelting(output);
        chemistry(output);
    }

    /**
     * What the blast furnaces make: metals, and steel first, of two iron dust and a calcite blend.
     * The frame, the casing, the magnet and the graded hatches are CRAFTED, from
     * that steel, in the grid, never in a blast furnace; the
     * furnace is the progression's first machine because steel comes from it and nowhere else.
     */
    private void blastSmelting(RecipeOutput output) {
        blast(output, "steel_ingot", List.of(SizedIngredient.of(ModTags.Items.DUSTS_IRON, 2),
                SizedIngredient.of(ModItems.CALCITE_BLEND.get(), 1)), new ItemStack(ModItems.STEEL_INGOT.get()), 400, 1);

        // The Electric Blast Furnace's: heat 2 on
        // copper coils, heat 3 on constantan. Coal dust is the carbon: the reductant for silicon
        // and tungsten, the electrode the aluminium cell eats.
        blast(output, "silicon", List.of(SizedIngredient.of(Tags.Items.GEMS_QUARTZ, 1),
                SizedIngredient.of(ModTags.Items.DUSTS_COAL, 2)), new ItemStack(ModItems.SILICON.get()), 400, 2);
        blast(output, "constantan_ingot", List.of(SizedIngredient.of(Tags.Items.INGOTS_COPPER, 1),
                SizedIngredient.of(ModOres.NICKEL.ingots(), 1)), new ItemStack(ModItems.CONSTANTAN_INGOT.get(), 2), 400, 2);
        for (ModOres.Metal metal : List.of(ModOres.BAUXITE, ModOres.WOLFRAMITE)) {
            int heat = metal == ModOres.WOLFRAMITE ? 3 : 2;
            int ticks = metal == ModOres.WOLFRAMITE ? 1200 : 800;
            ItemStack ingot = new ItemStack(metal.ingot().get());
            blast(output, metal.product() + "_ingot_from_raw", List.of(SizedIngredient.of(metal.raws(), 1),
                    SizedIngredient.of(ModTags.Items.DUSTS_COAL, 1)), ingot, ticks, heat);
            blast(output, metal.product() + "_ingot_from_dust", List.of(SizedIngredient.of(metal.dusts(), 1),
                    SizedIngredient.of(ModTags.Items.DUSTS_COAL, 1)), ingot, ticks, heat);
        }
        // A scrap and two gold less than a crafting table takes.
        blast(output, "netherite_ingot", List.of(SizedIngredient.of(Items.NETHERITE_SCRAP, 3),
                SizedIngredient.of(Tags.Items.INGOTS_GOLD, 2)), new ItemStack(Items.NETHERITE_INGOT), 1200, 3);
    }

    /**
     * The Refinery's and the Chemical Reactor's: sugar or a crop
     * to ethanol to ethylene to Polymer, the thermal brine split into sludge, salt and lithium, the
     * sludge made into Corium, the circuit board, and what the game gives only to those who go out
     * and look for it. Water by the vanilla fluid tag, so any mod's
     * water counts; one operation each, the lot multiplies it.
     */
    private void chemistry(RecipeOutput output) {
        FluidStack ethanol125 = new FluidStack(ModFluids.ETHANOL.source().get(), 125);
        chemical(output, ChemicalRecipe.Kind.REFINING, "ethanol",
                List.of(SizedIngredient.of(Items.SUGAR, 1)), List.of(SizedFluidIngredient.of(FluidTags.WATER, 250)),
                List.of(), List.of(ethanol125), 100);
        chemical(output, ChemicalRecipe.Kind.REFINING, "ethanol_from_crops",
                List.of(new SizedIngredient(CompoundIngredient.of(Ingredient.of(Tags.Items.CROPS_POTATO), Ingredient.of(Tags.Items.CROPS_WHEAT),
                        Ingredient.of(Tags.Items.CROPS_CARROT), Ingredient.of(Tags.Items.CROPS_BEETROOT)), 2)),
                List.of(SizedFluidIngredient.of(FluidTags.WATER, 250)), List.of(), List.of(ethanol125), 100);
        chemical(output, ChemicalRecipe.Kind.REFINING, "dragon_breath",
                List.of(SizedIngredient.of(Items.POPPED_CHORUS_FRUIT, 4), SizedIngredient.of(Items.GLASS_BOTTLE, 4)),
                List.of(SizedFluidIngredient.of(ModTags.Fluids.ETHANOL, 250)),
                List.of(new ItemStack(Items.DRAGON_BREATH, 4)), List.of(), 200);
        chemical(output, ChemicalRecipe.Kind.REFINING, "ethylene",
                List.of(), List.of(SizedFluidIngredient.of(ModTags.Fluids.ETHANOL, 250)),
                List.of(), List.of(new FluidStack(ModFluids.ETHYLENE.source().get(), 125),
                        new FluidStack(Fluids.WATER, 125)), 100);
        // The one way to Corium: our own brine, as for a grown diamond, where other recipes take any mod's.
        chemical(output, ChemicalRecipe.Kind.REFINING, "thermal_brine",
                List.of(), List.of(SizedFluidIngredient.of(ModTags.Fluids.THERMAL_BRINE, 4000)),
                List.of(new ItemStack(ModOres.SALT.get(), 4), new ItemStack(ModItems.LITHIUM_CARBONATE.get())),
                List.of(new FluidStack(ModFluids.THERMAL_SLUDGE.source().get(), 1000)), 400);
        chemical(output, ChemicalRecipe.Kind.REFINING, "salt_from_water",
                List.of(), List.of(SizedFluidIngredient.of(FluidTags.WATER, 1000)),
                List.of(new ItemStack(ModOres.SALT.get())), List.of(), 100);

        chemical(output, ChemicalRecipe.Kind.REACTING, "polymer",
                List.of(), List.of(SizedFluidIngredient.of(ModTags.Fluids.ETHYLENE, 250)),
                List.of(new ItemStack(ModItems.POLYMER.get())), List.of(), 100);
        chemical(output, ChemicalRecipe.Kind.REACTING, "corium",
                List.of(), List.of(SizedFluidIngredient.of(ModFluids.THERMAL_SLUDGE.source().get(), 1000)),
                List.of(), List.of(new FluidStack(ModFluids.CORIUM.get(), 1000)), 400);
        chemical(output, ChemicalRecipe.Kind.REACTING, "circuit_board",
                List.of(SizedIngredient.of(ModItems.POLYMER.get(), 1), SizedIngredient.of(Tags.Items.GLASS_PANES, 1),
                        SizedIngredient.of(Tags.Items.INGOTS_COPPER, 1)), List.of(),
                List.of(new ItemStack(ModItems.CIRCUIT_BOARD.get())), List.of(), 200);
        chemical(output, ChemicalRecipe.Kind.REACTING, "drilling_mud",
                List.of(SizedIngredient.of(Items.CLAY_BALL, 1)), List.of(SizedFluidIngredient.of(FluidTags.WATER, 1000)),
                List.of(), List.of(new FluidStack(ModFluids.DRILLING_MUD.source().get(), 1000)), 100);

        SizedFluidIngredient water250 = SizedFluidIngredient.of(FluidTags.WATER, 250);
        react(output, "obsidian", new ItemStack(Items.OBSIDIAN), 100, List.of(),
                SizedFluidIngredient.of(FluidTags.LAVA, 1000), SizedFluidIngredient.of(FluidTags.WATER, 1000));
        react(output, "magma_block", new ItemStack(Items.MAGMA_BLOCK), 100,
                List.of(SizedIngredient.of(Tags.Items.COBBLESTONES_NORMAL, 1)), SizedFluidIngredient.of(FluidTags.LAVA, 250));
        react(output, "clay_ball", new ItemStack(Items.CLAY_BALL, 8), 100,
                List.of(SizedIngredient.of(Tags.Items.SANDS, 2), SizedIngredient.of(ModTags.Items.DUSTS_CALCITE, 1)), water250);
        react(output, "slime_ball", new ItemStack(Items.SLIME_BALL, 4), 100,
                List.of(SizedIngredient.of(ModItems.POLYMER.get(), 1), SizedIngredient.of(ModOres.SALT_DUSTS, 1)), water250);
        react(output, "gunpowder", new ItemStack(Items.GUNPOWDER, 4), 100,
                List.of(SizedIngredient.of(ModTags.Items.DUSTS_COAL, 1), SizedIngredient.of(ModOres.SALT_DUSTS, 1)),
                SizedFluidIngredient.of(ModFluids.THERMAL_SLUDGE.source().get(), 250));
        react(output, "leather", new ItemStack(Items.LEATHER, 2), 100,
                List.of(SizedIngredient.of(ModItems.POLYMER.get(), 1), SizedIngredient.of(Tags.Items.STRINGS, 1)));
        react(output, "sponge", new ItemStack(Items.SPONGE), 200,
                List.of(SizedIngredient.of(ModItems.POLYMER.get(), 4), SizedIngredient.of(Tags.Items.DYES_YELLOW, 1)), water250);
        // Eleven points' worth, the most a bottle ever gives: no thrown bottle brings back more than it was filled with.
        react(output, "experience_bottle", new ItemStack(Items.EXPERIENCE_BOTTLE), 100,
                List.of(SizedIngredient.of(Items.GLASS_BOTTLE, 1)), SizedFluidIngredient.of(ModTags.Fluids.EXPERIENCE, 220));

        growing(output);
        drilling(output);
        colliding(output);
    }

    /**
     * The Growth Chamber's: each crystal round a seed of its
     * own kind, or of the kind below for a Flux Crystal, in a little hot brine. The first of each
     * is found; from one on they are grown. A diamond or an emerald is the dearest thing in it by
     * far: what is grown must never be the quick way past the ore. These two and lapis lazuli take our
     * own brine, for the same reason: another mod's comes out of a pond.
     */
    private static void growing(RecipeOutput output) {
        grow(output, "diamond", ModTags.Fluids.THERMAL_BRINE, new ItemStack(Items.DIAMOND, 2), 250, 4000,
                SizedIngredient.of(Tags.Items.GEMS_DIAMOND, 1), SizedIngredient.of(Tags.Items.STORAGE_BLOCKS_COAL, 4));
        grow(output, "emerald", ModTags.Fluids.THERMAL_BRINE, new ItemStack(Items.EMERALD, 2), 250, 3000,
                SizedIngredient.of(Tags.Items.GEMS_EMERALD, 1), SizedIngredient.of(Tags.Items.GEMS_QUARTZ, 4),
                SizedIngredient.of(ModOres.BAUXITE.dusts(), 4));
        // The salt lapis is made of comes with the brine.
        grow(output, "lapis_lazuli", ModTags.Fluids.THERMAL_BRINE, new ItemStack(Items.LAPIS_LAZULI, 4), 50, 400,
                SizedIngredient.of(Tags.Items.GEMS_LAPIS, 1), SizedIngredient.of(Tags.Items.GEMS_QUARTZ, 2),
                SizedIngredient.of(ModOres.BAUXITE.dusts(), 1));
        grow(output, "prismarine_crystals", new ItemStack(Items.PRISMARINE_CRYSTALS, 4), 10, 200,
                SizedIngredient.of(Tags.Items.GEMS_PRISMARINE, 1), SizedIngredient.of(Tags.Items.GEMS_QUARTZ, 2));
        grow(output, "calcite", new ItemStack(Items.CALCITE, 3), 100, 400, SizedIngredient.of(Items.CALCITE, 1));
        grow(output, "quartz", new ItemStack(Items.QUARTZ, 4), 10, 200,
                SizedIngredient.of(Tags.Items.GEMS_QUARTZ, 1), SizedIngredient.of(Tags.Items.SANDS, 4));
        grow(output, "amethyst_shard", new ItemStack(Items.AMETHYST_SHARD, 4), 20, 400,
                SizedIngredient.of(Tags.Items.GEMS_AMETHYST, 1), SizedIngredient.of(Tags.Items.GEMS_QUARTZ, 4),
                SizedIngredient.of(ModTags.Items.DUSTS_IRON, 1));
        grow(output, "silicon", new ItemStack(ModItems.SILICON.get(), 6), 20, 400,
                SizedIngredient.of(ModTags.Items.SILICON, 1), SizedIngredient.of(Tags.Items.GEMS_QUARTZ, 3));
        // Two of the kind below still, and the metal; nothing else a table asks for.
        grow(output, "nickel_flux_crystal", new ItemStack(ModItems.NICKEL_FLUX_CRYSTAL.get()), 50, 800,
                SizedIngredient.of(ModItems.LEAD_FLUX_CRYSTAL.get(), 2), SizedIngredient.of(ModOres.NICKEL.dusts(), 4));
        grow(output, "silver_flux_crystal", new ItemStack(ModItems.SILVER_FLUX_CRYSTAL.get()), 50, 800,
                SizedIngredient.of(ModItems.NICKEL_FLUX_CRYSTAL.get(), 2), SizedIngredient.of(ModOres.SILVER.dusts(), 4));
        grow(output, "lithium_flux_crystal", new ItemStack(ModItems.LITHIUM_FLUX_CRYSTAL.get()), 50, 800,
                SizedIngredient.of(ModItems.SILVER_FLUX_CRYSTAL.get(), 2), SizedIngredient.of(ModItems.LITHIUM_CARBONATE.get(), 2));
        grow(output, "darmstadtium_flux_crystal", new ItemStack(ModItems.DARMSTADTIUM_FLUX_CRYSTAL.get()), 50, 800,
                SizedIngredient.of(ModItems.LITHIUM_FLUX_CRYSTAL.get(), 2),
                SizedIngredient.of(ModTags.Items.INGOTS_DARMSTADTIUM, 2));
        grow(output, "scintillator_crystal", new ItemStack(ModItems.SCINTILLATOR_CRYSTAL.get()), 50, 800,
                SizedIngredient.of(Tags.Items.GEMS_QUARTZ, 1), SizedIngredient.of(ModOres.LEAD.dusts(), 1),
                SizedIngredient.of(ModOres.WOLFRAMITE.dusts(), 1));
        // The one that grows out of Corium: what a black hole is made of is the dearest thing there is.
        chemical(output, ChemicalRecipe.Kind.GROWING, "lonsdaleite",
                List.of(SizedIngredient.of(ModTags.Items.TRIPLE_COMPRESSED_DIAMOND, 1), SizedIngredient.of(Tags.Items.NETHER_STARS, 16),
                        SizedIngredient.of(Items.ECHO_SHARD, 64)),
                List.of(SizedFluidIngredient.of(ModFluids.CORIUM.get(), 64_000)),
                List.of(new ItemStack(ModItems.LONSDALEITE.get())), List.of(), 12_000);
    }

    private static void grow(RecipeOutput output, String name, ItemStack crystal, int brine, int ticks, SizedIngredient... from) {
        grow(output, name, ModTags.Fluids.BRINE, crystal, brine, ticks, from);
    }

    private static void grow(RecipeOutput output, String name, TagKey<Fluid> in, ItemStack crystal, int brine, int ticks, SizedIngredient... from) {
        chemical(output, ChemicalRecipe.Kind.GROWING, name, List.of(from),
                List.of(SizedFluidIngredient.of(in, brine)), List.of(crystal), List.of(), ticks);
    }

    /**
     * The Drilling Rig's, one file an ore so a pack adds one or takes one out: how often a chunk
     * has it against the others, and under which dimensions. No diamonds, no emeralds, no ancient
     * debris. Redstone and lapis come up four at a time, as an ore of theirs drops
     * several.
     */
    private static void drilling(RecipeOutput output) {
        ResourceLocation overworld = Level.OVERWORLD.location();
        ResourceLocation nether = Level.NETHER.location();
        drill(output, "iron", new ItemStack(Items.RAW_IRON), 10, overworld);
        drill(output, "copper", new ItemStack(Items.RAW_COPPER), 10, overworld);
        drill(output, "coal", new ItemStack(Items.COAL), 10, overworld);
        drill(output, "bauxite", new ItemStack(ModOres.BAUXITE.raw().get()), 8, overworld);
        drill(output, "lead", new ItemStack(ModOres.LEAD.raw().get()), 7, overworld);
        drill(output, "nickel", new ItemStack(ModOres.NICKEL.raw().get()), 7, overworld);
        drill(output, "redstone", new ItemStack(Items.REDSTONE, 4), 6, overworld);
        drill(output, "gold", new ItemStack(Items.RAW_GOLD), 5, overworld, nether);
        drill(output, "silver", new ItemStack(ModOres.SILVER.raw().get()), 5, overworld);
        drill(output, "lapis", new ItemStack(Items.LAPIS_LAZULI, 4), 4, overworld);
        drill(output, "wolframite", new ItemStack(ModOres.WOLFRAMITE.raw().get()), 4, overworld);
        drill(output, "quartz", new ItemStack(Items.QUARTZ), 10, nether);
    }

    private static void drill(RecipeOutput output, String name, ItemStack ore, int weight, ResourceLocation... under) {
        accept(output, name, new ChemicalRecipe(ChemicalRecipe.Kind.DRILLING, List.of(),
                List.of(SizedFluidIngredient.of(ModFluids.DRILLING_MUD.source().get(), 250)), List.of(ore), List.of(), 400, 0,
                new ChemicalRecipe.Vein(weight, List.of(under))));
    }

    /** Where two particles that meet have the energy a black hole takes, in TeV: the far right of the collider's slider. */
    private static final long FULL_SPEED = 12_200_000_000_000_000L;

    /**
     * The Particle Collider's: two things shot at each other, and the beam it takes, in TeV. Every ring speeds its particle up alike, so the ticks
     * are the speed as well: a beam of ours takes the ticks {@code BeamSpeed} has for it.
     */
    private static void colliding(RecipeOutput output) {
        collide(output, "darmstadtium_ingot", new ItemStack(ModItems.DARMSTADTIUM_INGOT.get()), 2, 625,
                SizedIngredient.of(ModOres.LEAD.ingots(), 1), SizedIngredient.of(ModOres.NICKEL.ingots(), 1));
        collide(output, "gold_block", new ItemStack(Items.GOLD_BLOCK), 1, 400,
                SizedIngredient.of(ModOres.LEAD.storage(), 2));
        // What the world holds few of, a second one for an ingot of Darmstadtium.
        SizedIngredient darmstadtium = SizedIngredient.of(ModTags.Items.INGOTS_DARMSTADTIUM, 1);
        collide(output, "echo_shard", new ItemStack(Items.ECHO_SHARD, 2), 7, 800, SizedIngredient.of(Items.ECHO_SHARD, 1), darmstadtium);
        collide(output, "nether_star", new ItemStack(Items.NETHER_STAR, 2), 14, 1200, SizedIngredient.of(Tags.Items.NETHER_STARS, 1), darmstadtium);
        collide(output, "heavy_core", new ItemStack(Items.HEAVY_CORE, 2), 14, 1200, SizedIngredient.of(Items.HEAVY_CORE, 1), darmstadtium);
        // A worn one goes in and two new ones come out. An enchanted one is left alone: its enchantments would be gone.
        collide(output, "elytra", new ItemStack(Items.ELYTRA, 2), 14, 1200, new SizedIngredient(DataComponentIngredient.of(false,
                DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY, Items.ELYTRA), 1), darmstadtium);
        collide(output, "enchanted_golden_apple", new ItemStack(Items.ENCHANTED_GOLDEN_APPLE, 2), 14, 1200,
                SizedIngredient.of(Items.ENCHANTED_GOLDEN_APPLE, 1), darmstadtium);
        collide(output, "heart_of_the_sea", new ItemStack(Items.HEART_OF_THE_SEA, 2), 7, 800,
                SizedIngredient.of(Items.HEART_OF_THE_SEA, 1), darmstadtium);
        // At the speed a black hole takes everything else breaks up, and takes as long to get there.
        accept(output, "black_hole", new ChemicalRecipe(ChemicalRecipe.Kind.COLLIDING,
                List.of(SizedIngredient.of(ModTags.Items.STORAGE_BLOCKS_DARMSTADTIUM, 1), SizedIngredient.of(ModTags.Items.STORAGE_BLOCKS_LONSDALEITE, 1)),
                List.of(), List.of(), List.of(), 6_000, FULL_SPEED, null, ChemicalRecipe.Outcome.BLACK_HOLE));
        accept(output, "quark_glue", new ChemicalRecipe(ChemicalRecipe.Kind.COLLIDING, List.of(), List.of(),
                List.of(new ItemStack(ModItems.QUARK_GLUE.get(), 64)), List.of(), 6_000, FULL_SPEED, null, ChemicalRecipe.Outcome.BREAK_UP));
    }

    private static void collide(RecipeOutput output, String name, ItemStack result, int beam, int ticks, SizedIngredient... from) {
        accept(output, name, new ChemicalRecipe(ChemicalRecipe.Kind.COLLIDING, List.of(from), List.of(), List.of(result), List.of(),
                ticks, beam, null));
    }

    /** One of the Chemical Reactor's that makes one kind of item. */
    private static void react(RecipeOutput output, String name, ItemStack result, int ticks, List<SizedIngredient> from,
                              SizedFluidIngredient... fluids) {
        chemical(output, ChemicalRecipe.Kind.REACTING, name, from, List.of(fluids), List.of(result), List.of(), ticks);
    }

    private static void chemical(RecipeOutput output, ChemicalRecipe.Kind kind, String name,
                                 List<SizedIngredient> ingredients, List<SizedFluidIngredient> fluids,
                                 List<ItemStack> results, List<FluidStack> fluidResults, int ticks) {
        accept(output, name, new ChemicalRecipe(kind, ingredients, fluids, results, fluidResults, ticks));
    }

    private static void accept(RecipeOutput output, String name, ChemicalRecipe recipe) {
        output.accept(ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID, recipe.kind().path() + "/" + name), recipe, null);
    }

    private static void blast(RecipeOutput output, String name, List<SizedIngredient> ingredients, ItemStack result,
                              int ticks, int heat) {
        output.accept(
                ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID, "blast_smelting/" + name),
                new BlastSmeltingRecipe(ingredients, List.of(), List.of(result), List.of(), ticks, heat),
                null);
    }

    /** The hammer and one of a thing make one dust; the hammer comes back a use older. */
    private static void hammer(RecipeOutput output, String name, ItemLike input, ItemLike dust) {
        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, dust)
                .requires(ModItems.HAMMER.get())
                .requires(input)
                .unlockedBy("has_hammer", has(ModItems.HAMMER.get()))
                .save(output, ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID, "hammer/" + name));
    }

    private static void hammer(RecipeOutput output, String name, TagKey<Item> input, ItemLike dust) {
        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, dust)
                .requires(ModItems.HAMMER.get())
                .requires(input)
                .unlockedBy("has_hammer", has(ModItems.HAMMER.get()))
                .save(output, ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID, "hammer/" + name));
    }

    /**
     * The hatch recipes as {@link HatchRecipe}s: the same shaped or shapeless recipe, written under
     * a type whose result carries everything the hatch that went in carried.
     */
    private static RecipeOutput keepingWhatAHatchCarries(RecipeOutput output) {
        return new RecipeOutput() {
            @Override
            public Advancement.Builder advancement() {
                return output.advancement();
            }

            @Override
            public void accept(ResourceLocation id, Recipe<?> recipe, @Nullable AdvancementHolder advancement,
                               ICondition... conditions) {
                Recipe<?> keeping = switch (recipe) {
                    case ShapedRecipe shaped -> new HatchRecipe.Shaped(shaped);
                    case ShapelessRecipe shapeless -> new HatchRecipe.Shapeless(shapeless);
                    default -> throw new IllegalStateException(id + " is neither shaped nor shapeless");
                };
                output.accept(id, keeping, advancement, conditions);
            }
        };
    }

    /**
     * The Storage Rings, each built round the one below it and the first round a Machine Casing. A band is 8 to 32
     * of them, so each grade is priced by the band: about ten things dug up a ring, then a hundred, then nine hundred.
     */
    private void storageRings(RecipeOutput output) {
        machine(output, ring(StorageRing.STEEL), "SLS", "LFL", "SLS")
                .define('S', ModTags.Items.INGOTS_STEEL)
                .define('L', ModOres.LEAD.ingots())
                .unlockedBy("has_casing", hasCasing())
                .save(output);
        ring(output, StorageRing.TUNGSTEN, "TXT", "PRP", "TBT")
                .define('T', ModOres.WOLFRAMITE.ingots())
                .define('X', ModItems.EXTREME_TEMPERATURE_CASING.get())
                .define('P', ModItems.POLYMER.get())
                .define('B', ModItems.CIRCUIT_BOARD.get())
                .save(output);
        ring(output, StorageRing.DARMSTADTIUM, "DMD", "MRM", "DMD")
                .define('D', ModTags.Items.INGOTS_DARMSTADTIUM)
                .define('M', ModItems.BEAM_MAGNET.get())
                .save(output);
        ring(output, StorageRing.EXOTIC_MATTER, "EDE", "DRD", "EDE")
                .define('E', ModItems.EXOTIC_MATTER.get())
                .define('D', ModTags.Items.INGOTS_DARMSTADTIUM)
                .save(output);
    }

    /**
     * What a store is taught: the wall it is let into and what does the same on a workbench. Presses for Compression, lava
     * in obsidian for Void, a table and a chest for Crafting. All of it is there when the first Depot is.
     */
    private void addOns(RecipeOutput output) {
        machine(output, addOn(StoreAddOn.COMPRESSION), " P ", "SFS", " P ")
                .define('P', Blocks.PISTON)
                .define('S', ModTags.Items.INGOTS_STEEL)
                .unlockedBy("has_casing", hasCasing())
                .save(output);
        machine(output, addOn(StoreAddOn.VOID), " L ", "OFO", " O ")
                .define('L', Items.LAVA_BUCKET)
                .define('O', Tags.Items.OBSIDIANS)
                .unlockedBy("has_casing", hasCasing())
                .save(output);
        machine(output, addOn(StoreAddOn.CRAFTING), " T ", "SFS", " C ")
                .define('T', Blocks.CRAFTING_TABLE)
                .define('C', Tags.Items.CHESTS_WOODEN)
                .define('S', ModTags.Items.INGOTS_STEEL)
                .unlockedBy("has_casing", hasCasing())
                .save(output);
    }

    private static ItemLike addOn(StoreAddOn kind) {
        return ModItems.STORE_ADD_ONS.get(kind).get();
    }

    private static ItemLike ring(StorageRing grade) {
        return ModItems.STORAGE_RINGS.get(grade).get();
    }

    /** A ring round the one below it, which is the R of the pattern. */
    private static ShapedRecipeBuilder ring(RecipeOutput output, StorageRing grade, String top, String middle, String bottom) {
        ItemLike below = ring(StorageRing.values()[grade.ordinal() - 1]);
        return ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, ring(grade)).pattern(top).pattern(middle).pattern(bottom)
                .define('R', below)
                .unlockedBy("has_ring", has(below));
    }

    /** One rung of the hatch ladder: four of the metal round the hatch below, the machine tiers' own shape. */
    private static void ladder(RecipeOutput output, HatchKind kind, HatchDirection direction,
                               MachineTier below, MachineTier tier, TagKey<Item> metal) {
        tier(output, ModItems.hatchItem(kind, direction, tier).get(), metal, ModItems.hatchItem(kind, direction, below).get(),
                hatchGate(kind, tier));
    }

    /**
     * What a hatch grade takes besides its metal: from gold up an energy
     * hatch a Lithium Carbonate and a fluid hatch a Polymer; an item hatch nothing.
     */
    private static @Nullable Ingredient hatchGate(HatchKind kind, MachineTier tier) {
        if (tier.ordinal() < MachineTier.GOLD.ordinal()) {
            return null;
        }
        return switch (kind) {
            case ENERGY -> Ingredient.of(ModItems.LITHIUM_CARBONATE.get());
            case FLUID -> Ingredient.of(ModItems.POLYMER.get());
            default -> null;
        };
    }

    /**
     * The plain hatches of a kind: bricks and iron round the thing they let through and one
     * hopper, the same items either way, only in different places -- the two are interchangeable,
     * so neither may cost more.
     * The hopper goes where a hopper does what the hatch does: above the door to feed in, below
     * it to draw out. Cheap on purpose; the plain grade lends nothing.
     */
    private static void hatches(RecipeOutput output, HatchKind kind, TagKey<Item> door) {
        hatchShape(output, ModItems.hatchItem(kind, HatchDirection.INPUT, MachineTier.NONE).get(), HatchDirection.INPUT).define('D', door).save(output);
        hatchShape(output, ModItems.hatchItem(kind, HatchDirection.OUTPUT, MachineTier.NONE).get(), HatchDirection.OUTPUT).define('D', door).save(output);
    }

    private static void hatches(RecipeOutput output, HatchKind kind, ItemLike door) {
        hatchShape(output, ModItems.hatchItem(kind, HatchDirection.INPUT, MachineTier.NONE).get(), HatchDirection.INPUT).define('D', door).save(output);
        hatchShape(output, ModItems.hatchItem(kind, HatchDirection.OUTPUT, MachineTier.NONE).get(), HatchDirection.OUTPUT).define('D', door).save(output);
    }

    /** The redstone hatch: no direction, no hopper, brick where it would go. */
    private static void hatch(RecipeOutput output, ItemLike result, ItemLike door) {
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, result)
                .pattern("BIB")
                .pattern("IDI")
                .pattern("BBB")
                .define('B', Items.BRICKS)
                .define('I', Tags.Items.INGOTS_IRON)
                .define('D', door)
                .unlockedBy("has_bricks", has(Items.BRICKS))
                .save(output);
    }

    private static ShapedRecipeBuilder hatchShape(RecipeOutput output, ItemLike result, HatchDirection direction) {
        boolean in = direction == HatchDirection.INPUT;
        return ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, result)
                .pattern(in ? "BHB" : "BIB")
                .pattern("IDI")
                .pattern(in ? "BIB" : "BHB")
                .define('B', Items.BRICKS)
                .define('I', Tags.Items.INGOTS_IRON)
                .define('H', Items.HOPPER)
                .unlockedBy("has_bricks", has(Items.BRICKS));
    }

    /** Dust to ingot, in a furnace and in a blast furnace, since a player will try both. */
    private void smelt(RecipeOutput output, TagKey<Item> dust, ItemLike ingot, String metal) {
        cook(output, dust, ingot, metal, "dust");
    }

    /** One of {@code input} into one ingot, in either furnace; {@code from} names what went in ("dust", "raw", "ore"). */
    private static void cook(RecipeOutput output, TagKey<Item> input, ItemLike ingot, String metal, String from) {
        SimpleCookingRecipeBuilder.smelting(Ingredient.of(input), RecipeCategory.MISC, ingot, 0.7F, 200)
                .unlockedBy("has_" + from, has(input))
                .save(output, ResourceLocation.fromNamespaceAndPath(
                        ActualGenerators.MODID, "smelting/" + metal + "_ingot_from_" + from));
        SimpleCookingRecipeBuilder.blasting(Ingredient.of(input), RecipeCategory.MISC, ingot, 0.7F, 100)
                .unlockedBy("has_" + from, has(input))
                .save(output, ResourceLocation.fromNamespaceAndPath(
                        ActualGenerators.MODID, "blasting/" + metal + "_ingot_from_" + from));
    }

    /**
     * The ores of ours, in the shape iron, copper and gold already have: ore, lumps or a block of them into
     * dust in the crusher, lump or ingot into one with the hammer, lump, ore or dust into an
     * ingot in either furnace, nine to a block and back. Wolframite and bauxite get the block of
     * lumps and nothing else: nothing of ours smelts them before the Electric Blast Furnace
     * ({@code OreTests.nothingOfOursSmeltsWhatTheElectricBlastFurnaceIsFor}).
     */
    private void ores(RecipeOutput output) {
        for (ModOres.Metal metal : ModOres.METALS) {
            String name = metal.name();
            packed(output, metal.raws(), metal.rawBlock().get(), metal.raw().get(), "raw_" + name);
            String product = metal.product();
            Item dust = metal.dust().get();
            Item ingot = metal.ingot().get();
            crushMetal(output, name, metal.ores(), 2, metal.raws(), metal.rawStorage(), dust);
            hammer(output, product + "_dust_from_raw", metal.raws(), dust);
            hammer(output, product + "_dust_from_ingot", metal.ingots(), dust);
            packed(output, metal.ingots(), metal.block().get(), ingot, product + "_ingot");
            if (metal.smelts()) {
                cook(output, metal.dusts(), ingot, name, "dust");
                cook(output, metal.raws(), ingot, name, "raw");
                cook(output, metal.ores(), ingot, name, "ore");
            }
        }
        crushTag(output, "rock_salt", ModOres.SALT_ORES, ModOres.SALT.get(), 2);
        packed(output, ModOres.SALT_DUSTS, ModOres.SALT_BLOCK.get(), ModOres.SALT.get(), "salt");
        packed(output, ModTags.Items.INGOTS_DARMSTADTIUM, ModItems.DARMSTADTIUM_BLOCK.get(), ModItems.DARMSTADTIUM_INGOT.get(), "darmstadtium_ingot");
        nuggets(output, ModTags.Items.NUGGETS_DARMSTADTIUM, ModTags.Items.INGOTS_DARMSTADTIUM, ModItems.DARMSTADTIUM_INGOT.get(),
                ModItems.DARMSTADTIUM_NUGGET.get(), "darmstadtium_ingot");
        packed(output, ModTags.Items.GEMS_LONSDALEITE, ModItems.LONSDALEITE_BLOCK.get(), ModItems.LONSDALEITE.get(), "lonsdaleite");
        nuggets(output, ModTags.Items.NUGGETS_LONSDALEITE, ModTags.Items.GEMS_LONSDALEITE, ModItems.LONSDALEITE.get(),
                ModItems.LONSDALEITE_NUGGET.get(), "lonsdaleite");
        compressed(output, ModItems.COMPRESSED_DIAMOND.get(), Tags.Items.STORAGE_BLOCKS_DIAMOND, Items.DIAMOND_BLOCK, "diamond_block_from_compressed_diamond");
        compressed(output, ModItems.DOUBLE_COMPRESSED_DIAMOND.get(), ModTags.Items.COMPRESSED_DIAMOND, ModItems.COMPRESSED_DIAMOND.get(),
                "compressed_diamond_from_double");
        compressed(output, ModItems.TRIPLE_COMPRESSED_DIAMOND.get(), ModTags.Items.DOUBLE_COMPRESSED_DIAMOND, ModItems.DOUBLE_COMPRESSED_DIAMOND.get(),
                "double_compressed_diamond_from_triple");
    }

    /**
     * Nine of a thing make its block, by tag, so another mod's nine do too; our block gives nine
     * of ours back. Which block nine come out as where two mods have this recipe is the pack's.
     */
    private static void packed(RecipeOutput output, TagKey<Item> nine, ItemLike block, ItemLike one, String name) {
        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, block)
                .pattern("###")
                .pattern("###")
                .pattern("###")
                .define('#', nine)
                .unlockedBy("has_nine", has(nine))
                .save(output);
        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, one, 9)
                .requires(block)
                .unlockedBy("has_block", has(block))
                .save(output, ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID, name + "_from_block"));
    }

    /**
     * As {@link #packed}, of a block into a denser one. Nine of whatever counts as {@code from} go in,
     * so that the same step of another mod is worth as much; out of the block comes {@code from} itself.
     */
    private static void compressed(RecipeOutput output, ItemLike block, TagKey<Item> nine, ItemLike from, String back) {
        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, block)
                .pattern("###")
                .pattern("###")
                .pattern("###")
                .define('#', nine)
                .unlockedBy("has_nine", has(nine))
                .save(output);
        ShapelessRecipeBuilder.shapeless(RecipeCategory.BUILDING_BLOCKS, from, 9)
                .requires(block)
                .unlockedBy("has_block", has(block))
                .save(output, ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID, back));
    }

    /** Nine nuggets to one of a thing and back. */
    private static void nuggets(RecipeOutput output, TagKey<Item> nine, TagKey<Item> one, ItemLike whole, ItemLike nugget, String name) {
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, whole)
                .pattern("###")
                .pattern("###")
                .pattern("###")
                .define('#', nine)
                .unlockedBy("has_nine", has(nine))
                .save(output, ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID, name + "_from_nuggets"));
        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, nugget, 9)
                .requires(one)
                .unlockedBy("has_one", has(one))
                .save(output);
    }

    /**
     * How the mod is built in survival.
     *
     * <p>Every machine is built round one Machine Casing, the block its walls are made of too, so
     * what a machine costs is a casing plus the handful of things that say what it does.
     * Ingredients are common tags wherever a tag exists, so another mod's copper works.
     */
    private void crafting(RecipeOutput output) {
        // Steel is made in the Crude Blast Furnace or nowhere: that is the gate (blastSmelting).
        // What comes before it is crafted: the hammer, the dusts it makes, the flux, the bricks.
        // The casing: four steel round a Refractory Brick, by the four because a box needs dozens
        // and every machine one; the magnet is iron dust sintered round redstone.
        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, ModItems.MACHINE_CASING.get(), 4)
                .pattern(" S ")
                .pattern("SBS")
                .pattern(" S ")
                .define('S', ModTags.Items.INGOTS_STEEL)
                .define('B', ModItems.REFRACTORY_BRICKS.get())
                .unlockedBy("has_steel", has(ModTags.Items.INGOTS_STEEL))
                .save(output);
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, ModItems.MAGNET.get())
                .pattern(" D ")
                .pattern("DRD")
                .pattern(" D ")
                .define('D', ModTags.Items.DUSTS_IRON)
                .define('R', Tags.Items.DUSTS_REDSTONE)
                .unlockedBy("has_iron_dust", has(ModTags.Items.DUSTS_IRON))
                .save(output);
        ShapedRecipeBuilder.shaped(RecipeCategory.TOOLS, ModItems.WRENCH.get())
                .pattern("I I")
                .pattern(" I ")
                .pattern(" I ")
                .define('I', Tags.Items.INGOTS_IRON)
                .unlockedBy("has_iron", has(Tags.Items.INGOTS_IRON))
                .save(output);
        ShapedRecipeBuilder.shaped(RecipeCategory.TOOLS, ModItems.HAMMER.get())
                // Not the axe's shape: of two recipes with one pattern the grid offers one, and nobody could craft an iron axe.
                .pattern(" II")
                .pattern(" SI")
                .pattern("S  ")
                .define('I', Tags.Items.INGOTS_IRON)
                .define('S', Tags.Items.RODS_WOODEN)
                .unlockedBy("has_iron", has(Tags.Items.INGOTS_IRON))
                .save(output);
        hammer(output, "iron_dust_from_ingot", Tags.Items.INGOTS_IRON, ModItems.IRON_DUST.get());
        hammer(output, "iron_dust_from_raw", Tags.Items.RAW_MATERIALS_IRON, ModItems.IRON_DUST.get());
        hammer(output, "copper_dust_from_ingot", Tags.Items.INGOTS_COPPER, ModItems.COPPER_DUST.get());
        hammer(output, "gold_dust_from_ingot", Tags.Items.INGOTS_GOLD, ModItems.GOLD_DUST.get());
        hammer(output, "coal_dust", ItemTags.COALS, ModItems.COAL_DUST.get());
        hammer(output, "calcite_dust", Items.CALCITE, ModItems.CALCITE_DUST.get());
        // One coal dust and one calcite dust make eight of the flux: a stack of steel is a few of each.
        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, ModItems.CALCITE_BLEND.get(), 8)
                .requires(ModTags.Items.DUSTS_COAL)
                .requires(ModTags.Items.DUSTS_CALCITE)
                .unlockedBy("has_calcite_dust", has(ModTags.Items.DUSTS_CALCITE))
                .save(output);
        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, ModItems.REFRACTORY_BRICKS.get(), 8)
                .pattern("BBB")
                .pattern("BCB")
                .pattern("BBB")
                .define('B', Items.BRICKS)
                .define('C', ModTags.Items.DUSTS_CALCITE)
                .unlockedBy("has_calcite_dust", has(ModTags.Items.DUSTS_CALCITE))
                .save(output);
        // The big furnace is built round the small one.
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, ModItems.CRUDE_BLAST_FURNACE.get())
                .pattern("BBB")
                .pattern("IFI")
                .pattern("BBB")
                .define('B', ModItems.REFRACTORY_BRICKS.get())
                .define('I', Tags.Items.INGOTS_IRON)
                .define('F', Items.BLAST_FURNACE)
                .unlockedBy("has_bricks", has(ModItems.REFRACTORY_BRICKS.get()))
                .save(output);

        // The Electric Blast Furnace: copper wound on fire brick, the second grade ringed in
        // constantan and silicon, and the controller a casing between coils and brick.
        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, ModItems.COPPER_HEATING_COIL.get(), 2)
                .pattern("CCC")
                .pattern("CBC")
                .pattern("CCC")
                .define('C', Tags.Items.INGOTS_COPPER)
                .define('B', ModItems.REFRACTORY_BRICKS.get())
                .unlockedBy("has_bricks", has(ModItems.REFRACTORY_BRICKS.get()))
                .save(output);
        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, ModItems.CONSTANTAN_HEATING_COIL.get())
                .pattern("KSK")
                .pattern("SCS")
                .pattern("KSK")
                .define('K', ModTags.Items.INGOTS_CONSTANTAN)
                .define('S', ModTags.Items.SILICON)
                .define('C', ModItems.COPPER_HEATING_COIL.get())
                .unlockedBy("has_constantan", has(ModTags.Items.INGOTS_CONSTANTAN))
                .save(output);
        // An electromagnet: the same copper wound round a block of iron.
        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, ModItems.MAGNET_COIL.get(), 2)
                .pattern("CCC")
                .pattern("CIC")
                .pattern("CCC")
                .define('C', Tags.Items.INGOTS_COPPER)
                .define('I', Tags.Items.STORAGE_BLOCKS_IRON)
                .unlockedBy("has_iron_block", has(Tags.Items.STORAGE_BLOCKS_IRON))
                .save(output);
        machine(output, ModItems.ELECTRIC_BLAST_FURNACE.get(), " C ", "BFB", " C ")
                .define('C', ModItems.COPPER_HEATING_COIL.get())
                .define('B', ModItems.REFRACTORY_BRICKS.get())
                .unlockedBy("has_casing", hasCasing())
                .save(output);

        // The chemical plants: their own wall blocks are the cost ladder's second rung, a Machine
        // Casing and what the Electric Blast Furnace makes: the tray constantan and silicon round
        // bars, the glass silicon round glass. The controllers are a casing with what each one is
        // made of.
        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, ModItems.DISTILLATION_TRAY.get(), 2)
                .pattern("KBK")
                .pattern("SCS")
                .pattern("KBK")
                .define('K', ModTags.Items.INGOTS_CONSTANTAN)
                .define('B', Items.IRON_BARS)
                .define('S', ModTags.Items.SILICON)
                .define('C', ModItems.MACHINE_CASING.get())
                .unlockedBy("has_constantan", has(ModTags.Items.INGOTS_CONSTANTAN))
                .save(output);
        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, ModItems.REACTOR_GLASS.get(), 2)
                .pattern("SGS")
                .pattern("GCG")
                .pattern("SGS")
                .define('S', ModTags.Items.SILICON)
                .define('G', Tags.Items.GLASS_BLOCKS)
                .define('C', ModItems.MACHINE_CASING.get())
                .unlockedBy("has_silicon", has(ModTags.Items.SILICON))
                .save(output);
        machine(output, ModItems.REFINERY.get(), " T ", "CFC", " T ")
                .define('T', ModItems.DISTILLATION_TRAY.get())
                .define('C', Tags.Items.INGOTS_COPPER)
                .unlockedBy("has_casing", hasCasing())
                .save(output);
        machine(output, ModItems.CHEMICAL_REACTOR.get(), " G ", "KFK", " G ")
                .define('G', ModItems.REACTOR_GLASS.get())
                .define('K', Items.CAULDRON)
                .unlockedBy("has_casing", hasCasing())
                .save(output);
        // The new machines. The Growth Chamber's wall is the third tier of
        // the cost ladder beside the tap's: a plate of it in steel and silver each.
        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, ModItems.PRESSURE_CASING.get(), 2)
                .pattern("SAS")
                .pattern("GAG")
                .pattern("SAS")
                .define('S', ModTags.Items.INGOTS_STEEL)
                .define('A', ModOres.SILVER.ingots())
                .define('G', ModItems.GEOTHERMAL_CASING.get())
                .unlockedBy("has_geothermal_casing", has(ModItems.GEOTHERMAL_CASING.get()))
                .save(output);
        machine(output, ModItems.GROWTH_CHAMBER.get(), " P ", "BFB", " P ")
                .define('P', ModItems.PRESSURE_CASING.get())
                .define('B', ModItems.CIRCUIT_BOARD.get())
                .unlockedBy("has_casing", hasCasing())
                .save(output);
        // The Drilling Rig is the fourth, on the fourth rung's wall: girders of steel and
        // tungsten round it, the pipe the same wall with tungsten at its ends. A yield of three
        // made the largest rig cheaper than the largest chamber, a tier below it (2026-12-22).
        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, ModItems.DERRICK_FRAME.get())
                .pattern("STS")
                .pattern("TXT")
                .pattern("STS")
                .define('S', ModTags.Items.INGOTS_STEEL)
                .define('T', ModOres.WOLFRAMITE.ingots())
                .define('X', ModItems.EXTREME_TEMPERATURE_CASING.get())
                .unlockedBy("has_extreme_casing", has(ModItems.EXTREME_TEMPERATURE_CASING.get()))
                .save(output);
        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, ModItems.DRILL_PIPE.get())
                .pattern("SWS")
                .pattern("X X")
                .pattern("SWS")
                .define('S', ModTags.Items.INGOTS_STEEL)
                .define('W', ModOres.WOLFRAMITE.storage())
                .define('X', ModItems.EXTREME_TEMPERATURE_CASING.get())
                .unlockedBy("has_tungsten", has(ModOres.WOLFRAMITE.ingots()))
                .save(output);
        machine(output, ModItems.DRILLING_RIG.get(), " W ", "XFX", " P ")
                .define('W', ModOres.WOLFRAMITE.storage())
                .define('X', ModItems.EXTREME_TEMPERATURE_CASING.get())
                .define('P', ModItems.DRILL_PIPE.get())
                .unlockedBy("has_casing", hasCasing())
                .save(output);
        // The Particle Collider is the fifth: magnets on constantan coils in the fourth tier's
        // wall, a tube of the reactor's glass, detectors full of what the Growth Chamber grows,
        // and the End-tier part once, in the controller, as on the Tesla Array.
        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, ModItems.BEAM_MAGNET.get())
                .pattern("MKM")
                .pattern("XTX")
                .pattern("MKM")
                .define('M', ModItems.MAGNET.get())
                .define('K', ModItems.CONSTANTAN_HEATING_COIL.get())
                .define('X', ModItems.EXTREME_TEMPERATURE_CASING.get())
                .define('T', ModItems.BEAM_TUBE.get())
                .unlockedBy("has_extreme_casing", has(ModItems.EXTREME_TEMPERATURE_CASING.get()))
                .save(output);
        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, ModItems.BEAM_TUBE.get(), 2)
                .pattern("SGS")
                .pattern("G G")
                .pattern("SGS")
                .define('S', ModTags.Items.INGOTS_STEEL)
                .define('G', ModItems.REACTOR_GLASS.get())
                .unlockedBy("has_reactor_glass", has(ModItems.REACTOR_GLASS.get()))
                .save(output);
        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, ModItems.DETECTOR.get())
                .pattern("CGC")
                .pattern("GXG")
                .pattern("CGC")
                .define('C', ModItems.SCINTILLATOR_CRYSTAL.get())
                .define('G', ModItems.REACTOR_GLASS.get())
                .define('X', ModItems.EXTREME_TEMPERATURE_CASING.get())
                .unlockedBy("has_scintillator", has(ModItems.SCINTILLATOR_CRYSTAL.get()))
                .save(output);
        machine(output, ModItems.PARTICLE_COLLIDER.get(), " N ", "MFM", "D D")
                .define('N', Tags.Items.NETHER_STARS)
                .define('M', ModItems.BEAM_MAGNET.get())
                .define('D', ModItems.DETECTOR.get())
                .unlockedBy("has_casing", hasCasing())
                .save(output);
        // The Collision Timer has nothing to choose between before the middle ring, whose first recipe takes an Echo Shard.
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, ModItems.COLLISION_TIMER.get())
                .pattern(" C ")
                .pattern("BXB")
                .pattern(" E ")
                .define('C', Items.CLOCK)
                .define('B', ModItems.CIRCUIT_BOARD.get())
                .define('X', ModItems.EXTREME_TEMPERATURE_CASING.get())
                .define('E', Items.ECHO_SHARD)
                .unlockedBy("has_casing", has(ModItems.EXTREME_TEMPERATURE_CASING.get()))
                .save(output);
        // The Tesla Array's deck: Polymer pressed round an Extreme Temperature Casing with
        // aluminium, four at a time.
        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, ModItems.POLYMER_DECKING.get(), 4)
                .pattern("PAP")
                .pattern("AXA")
                .pattern("PAP")
                .define('P', ModItems.POLYMER.get())
                .define('A', ModOres.BAUXITE.ingots())
                .define('X', ModItems.EXTREME_TEMPERATURE_CASING.get())
                .unlockedBy("has_polymer", has(ModItems.POLYMER.get()))
                .save(output);

        // Generators: the casing in the middle, and around it what each one actually works on.
        // Gold the cathode, copper the anode, salt the sealed cell's electrolyte.
        machine(output, ModItems.CORROSION_CELL.get(), " G ", "CFC", " S ")
                .define('G', Tags.Items.INGOTS_GOLD)
                .define('C', Tags.Items.INGOTS_COPPER)
                .define('S', ModOres.SALT_DUSTS)
                .unlockedBy("has_casing", hasCasing())
                .save(output);
        machine(output, ModItems.HYDROSTATIC_GENERATOR.get(), " G ", "MFM", " G ")
                .define('G', Tags.Items.GLASS_BLOCKS)
                .define('M', ModItems.MAGNET.get())
                .unlockedBy("has_casing", hasCasing())
                .save(output);
        // The third rung's one-block machines each take four Geothermal Casings, the rung's own
        // block: with a casing where the frame was the first
        // machines came to 42 to 57 gathered items, and the rung above costs 2.5 times that.
        // The Photovore: Reactor Glass over glowstone, a board under it.
        machine(output, ModItems.PHOTOVORE.get(), "KDK", "XFX", "XBX")
                .define('K', ModItems.REACTOR_GLASS.get())
                .define('D', Items.GLOWSTONE)
                .define('X', ModItems.GEOTHERMAL_CASING.get())
                .define('B', ModItems.CIRCUIT_BOARD.get())
                .unlockedBy("has_casing", hasCasing())
                .save(output);
        // A piezo stack: crystal between copper contacts in a steel yoke. The crystal is amethyst
        // or quartz, both vanilla.
        machine(output, ModItems.IMPACT_DYNAMO.get(), "CQC", "SFS", "CQC")
                .define('Q', CompoundIngredient.of(Ingredient.of(Tags.Items.GEMS_AMETHYST),
                        Ingredient.of(Tags.Items.GEMS_QUARTZ)))
                .define('C', Tags.Items.INGOTS_COPPER)
                .define('S', ModTags.Items.INGOTS_STEEL)
                .unlockedBy("has_casing", hasCasing())
                .save(output);
        machine(output, ModItems.SPAWNER_SIPHON.get(), " H ", "SFS", "PMP")
                .define('H', Items.HOPPER)
                .define('S', ModTags.Items.INGOTS_STEEL)
                .define('P', Tags.Items.ENDER_PEARLS)
                .define('M', ModItems.MAGNET.get())
                .unlockedBy("has_casing", hasCasing())
                .save(output);
        // Nether bricks, an enchanting table and any enchanted book.
        machine(output, ModItems.ENCHANTMENT_COMBUSTOR.get(), " B ", "NFN", " T ")
                .define('B', Items.ENCHANTED_BOOK)
                .define('N', Items.NETHER_BRICKS)
                .define('T', Items.ENCHANTING_TABLE)
                .unlockedBy("has_casing", hasCasing())
                .save(output);

        // Multiblocks. The casing is cast in the blast furnace (blastSmelting); the plain hatch is
        // iron and brick round the thing it lets through, cheap so the first furnace can be
        // automated, and the graded ones are cast; the controller is the late-game casing recipe.
        // The tap's plate, the third rung: two casings, two copper coils for the heat and Polymer
        // for the piping, round a block of magma. The wall of the Drilling Rig, the fourth:
        // two plates and tungsten, in obsidian. No brine item goes into a wall block: a lithium
        // is four buckets of brine, minutes of the largest tap.
        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, ModItems.GEOTHERMAL_CASING.get())
                .pattern("PHP")
                .pattern("CMC")
                .pattern("PHP")
                .define('P', ModItems.POLYMER.get())
                .define('H', ModItems.COPPER_HEATING_COIL.get())
                .define('C', ModItems.MACHINE_CASING.get())
                .define('M', Items.MAGMA_BLOCK)
                .unlockedBy("has_polymer", has(ModItems.POLYMER.get()))
                .save(output);
        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, ModItems.EXTREME_TEMPERATURE_CASING.get())
                .pattern("OTO")
                .pattern("GTG")
                .pattern("OTO")
                .define('O', Tags.Items.OBSIDIANS)
                .define('T', ModOres.WOLFRAMITE.ingots())
                .define('G', ModItems.GEOTHERMAL_CASING.get())
                .unlockedBy("has_geothermal_casing", has(ModItems.GEOTHERMAL_CASING.get()))
                .save(output);
        hatches(output, HatchKind.ITEM, Tags.Items.CHESTS_WOODEN);
        hatches(output, HatchKind.ENERGY, Tags.Items.STORAGE_BLOCKS_REDSTONE);
        hatches(output, HatchKind.FLUID, Items.BUCKET);
        hatch(output, ModItems.REDSTONE_HATCH.get(), Items.REDSTONE_TORCH);
        // A hatch made out of a hatch keeps what that one carried, a fluid hatch's fluid above all.
        RecipeOutput kept = keepingWhatAHatchCarries(output);
        // One hatch is the other with a shapeless craft, the grade kept.
        for (HatchKind kind : List.of(HatchKind.ITEM, HatchKind.ENERGY, HatchKind.FLUID)) {
            for (MachineTier tier : MachineTier.values()) {
                for (HatchDirection direction : HatchDirection.values()) {
                    Item from = ModItems.hatchItem(kind, direction, tier).get();
                    Item to = ModItems.hatchItem(kind, direction.other(), tier).get();
                    ShapelessRecipeBuilder.shapeless(RecipeCategory.REDSTONE, to)
                            .requires(from)
                            .unlockedBy("has_hatch", has(from))
                            .save(kept, ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID,
                                    "hatch/" + ModBlocks.hatchId(kind, direction.other(), tier) + "_from_" + direction.id()));
                }
            }
        }
        // The graded hatches climb the machine tiers' own ladder: four of the metal round the rung below, both directions.
        for (HatchKind kind : List.of(HatchKind.ITEM, HatchKind.ENERGY, HatchKind.FLUID)) {
            for (HatchDirection direction : HatchDirection.values()) {
                ladder(kept, kind, direction, MachineTier.NONE, MachineTier.IRON, Tags.Items.INGOTS_IRON);
                ladder(kept, kind, direction, MachineTier.IRON, MachineTier.GOLD, Tags.Items.INGOTS_GOLD);
                ladder(kept, kind, direction, MachineTier.GOLD, MachineTier.DIAMOND, Tags.Items.GEMS_DIAMOND);
                ladder(kept, kind, direction, MachineTier.DIAMOND, MachineTier.NETHERITE, Tags.Items.INGOTS_NETHERITE);
                ultimate(kept, ModItems.hatchItem(kind, direction, MachineTier.ULTIMATE).get(),
                        ModItems.hatchItem(kind, direction, MachineTier.NETHERITE).get());
            }
        }
        // The array's blocks are the fifth rung: each is the fourth rung's wall and
        // the array's own metal. A rod's winding: copper and four walls round an echo shard,
        // eight at a time, so the shards a rod takes stay where they were. The End-tier gate
        // sits on the controller.
        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, ModItems.TESLA_COIL.get(), 8)
                .pattern("CXC")
                .pattern("XEX")
                .pattern("CXC")
                .define('C', Tags.Items.INGOTS_COPPER)
                .define('X', ModItems.EXTREME_TEMPERATURE_CASING.get())
                .define('E', Items.ECHO_SHARD)
                .unlockedBy("has_echo_shard", has(Items.ECHO_SHARD))
                .save(output);
        // The top load: aluminium and amethyst round a wall, four at a time.
        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, ModItems.CAPACITANCE_CAGE.get(), 4)
                .pattern("BBB")
                .pattern("AXA")
                .pattern("BBB")
                .define('B', ModOres.BAUXITE.ingots())
                .define('A', Tags.Items.GEMS_AMETHYST)
                .define('X', ModItems.EXTREME_TEMPERATURE_CASING.get())
                .unlockedBy("has_amethyst", has(Tags.Items.GEMS_AMETHYST))
                .save(output);
        // A rod with a hot bulb: the probe is what a player makes before the first casing.
        ShapedRecipeBuilder.shaped(RecipeCategory.TOOLS, ModItems.THERMAL_PROBE.get())
                .pattern("R")
                .pattern("C")
                .pattern("I")
                .define('R', Tags.Items.DUSTS_REDSTONE)
                .define('C', Tags.Items.INGOTS_COPPER)
                .define('I', Tags.Items.INGOTS_IRON)
                .unlockedBy("has_copper", has(Tags.Items.INGOTS_COPPER))
                .save(output);
        // A fork and a string: what makes a shot dear is what it shoots.
        ShapedRecipeBuilder.shaped(RecipeCategory.TOOLS, ModItems.SLINGSHOT.get())
                .pattern("ISI")
                .pattern(" I ")
                .pattern(" W ")
                .define('I', Tags.Items.INGOTS_IRON)
                .define('S', Tags.Items.STRINGS)
                .define('W', Tags.Items.RODS_WOODEN)
                .unlockedBy("has_string", has(Tags.Items.STRINGS))
                .save(output);
        // Light and hard on one side, heavy on the other, and what holds the two together until a black hole takes them apart.
        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, ModItems.COMPOUND_PEBBLE.get())
                .requires(ModTags.Items.NUGGETS_LONSDALEITE)
                .requires(ModTags.Items.NUGGETS_DARMSTADTIUM)
                .requires(ModItems.QUARK_GLUE.get())
                .unlockedBy("has_quark_glue", has(ModItems.QUARK_GLUE.get()))
                .save(output);
        // A cell is every part that stands in the world afterwards: eight projectors, magnets round the metal that made the hole, two to a side
        // of the base; in each side its three hatches; and the four sides round the metal.
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, ModItems.CONTAINMENT_PROJECTOR.get(), 2)
                .pattern("MXM")
                .pattern("XDX")
                .pattern("MXM")
                .define('M', ModItems.BEAM_MAGNET.get())
                .define('X', ModItems.EXTREME_TEMPERATURE_CASING.get())
                .define('D', ModTags.Items.INGOTS_DARMSTADTIUM)
                .unlockedBy("has_darmstadtium", has(ModTags.Items.INGOTS_DARMSTADTIUM))
                .save(output);
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, ModItems.CONTAINMENT_BASE.get())
                .pattern("PXP")
                .pattern("XXX")
                .pattern("ERI")
                .define('P', ModItems.CONTAINMENT_PROJECTOR.get())
                .define('X', ModItems.EXTREME_TEMPERATURE_CASING.get())
                .define('E', ModItems.ENERGY_INPUT_HATCH.get())
                .define('R', ModItems.REDSTONE_HATCH.get())
                .define('I', ModItems.ITEM_INPUT_HATCH.get())
                .unlockedBy("has_projector", has(ModItems.CONTAINMENT_PROJECTOR.get()))
                .save(output);
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, ModItems.CONTAINMENT_CELL.get())
                .pattern(" B ")
                .pattern("BDB")
                .pattern(" B ")
                .define('B', ModItems.CONTAINMENT_BASE.get())
                .define('D', ModTags.Items.STORAGE_BLOCKS_DARMSTADTIUM)
                .unlockedBy("has_base", has(ModItems.CONTAINMENT_BASE.get()))
                .save(output);
        // Its plate for the heat, Polymer for the piping: the tap opens with the plants.
        machine(output, ModItems.GEOTHERMAL_TAP.get(), " G ", "CFC", " G ")
                .define('G', ModItems.GEOTHERMAL_CASING.get())
                .define('C', ModItems.POLYMER.get())
                .unlockedBy("has_casing", hasCasing())
                .save(output);
        // A tungsten block (the spark gap) over a casing, a nether star and a bottle of dragon's
        // breath either side of it: the array's one End-tier ingredient, on the one block there is
        // only ever one of. Every other block of it is bulk, and priced as bulk.
        machine(output, ModItems.TESLA_ARRAY.get(), " R ", "NFD", "CCC")
                .define('R', ModOres.WOLFRAMITE.storage())
                .define('N', Items.NETHER_STAR)
                .define('D', Items.DRAGON_BREATH)
                .define('C', ModItems.TESLA_COIL.get())
                .unlockedBy("has_nether_star", has(Items.NETHER_STAR))
                .save(output);

        // Storage and processing cost blocks rather than ingots: they are the step up.
        // Lead plates, a constantan coil and a board among four Geothermal Casings, whose
        // Polymer is the dielectric: the bank costs the third rung.
        machine(output, ModItems.SURGE_BANK.get(), "XBX", "LFL", "XKX")
                .define('B', ModItems.CIRCUIT_BOARD.get())
                .define('X', ModItems.GEOTHERMAL_CASING.get())
                .define('L', ModOres.LEAD.storage())
                .define('K', ModItems.CONSTANTAN_HEATING_COIL.get())
                .unlockedBy("has_casing", hasCasing())
                .save(output);
        machine(output, ModItems.CRYSTAL_CHARGER.get(), " A ", "GFG", " A ")
                .define('A', Tags.Items.GEMS_AMETHYST)
                .define('G', Tags.Items.INGOTS_GOLD)
                .unlockedBy("has_casing", hasCasing())
                .save(output);
        // Steel, copper and sticky pistons, and something for the vibration: the magnet, which is
        // the motor.
        machine(output, ModItems.RESONANCE_CRUSHER.get(), " M ", "PFP", "CSC")
                .define('M', ModItems.MAGNET.get())
                .define('P', Blocks.STICKY_PISTON)
                .define('C', Tags.Items.INGOTS_COPPER)
                .define('S', ModTags.Items.INGOTS_STEEL)
                .unlockedBy("has_casing", hasCasing())
                .save(output);

        // The stores. The rack takes four Polymer and a Capacitance Cage.
        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, ModItems.FLUX_GLASS.get(), 8)
                .pattern("GGG")
                .pattern("GCG")
                .pattern("GGG")
                .define('G', Tags.Items.GLASS_BLOCKS)
                .define('C', ModItems.MACHINE_CASING.get())
                .unlockedBy("has_casing", hasCasing())
                .save(output);
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, ModItems.FLUX_RACK.get())
                .pattern(" P ")
                .pattern("PCP")
                .pattern(" P ")
                .define('P', ModItems.POLYMER.get())
                .define('C', ModItems.CAPACITANCE_CAGE.get())
                .unlockedBy("has_cage", has(ModItems.CAPACITANCE_CAGE.get()))
                .save(output);
        // A Crate and a Depot take nothing that steel does not come before: a Depot can be a base's first store.
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, ModItems.CRATE.get())
                .pattern("SGS")
                .pattern("GCG")
                .pattern("SGS")
                .define('S', ModTags.Items.INGOTS_STEEL)
                .define('G', ModItems.FLUX_GLASS.get())
                .define('C', Tags.Items.CHESTS_WOODEN)
                .unlockedBy("has_steel", has(ModTags.Items.INGOTS_STEEL))
                .save(output);
        machine(output, ModItems.STRATUM_TANK.get(), " T ", "GFG", " T ")
                .define('T', ModItems.DISTILLATION_TRAY.get())
                .define('G', ModItems.FLUX_GLASS.get())
                .unlockedBy("has_casing", hasCasing())
                .save(output);
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, ModItems.FLUX_VAULT.get())
                .pattern(" B ")
                .pattern("PFP")
                .pattern(" L ")
                .define('B', ModItems.CIRCUIT_BOARD.get())
                .define('P', ModItems.PRESSURE_CASING.get())
                .define('F', ModItems.MACHINE_CASING.get())
                .define('L', ModOres.LEAD.storage())
                .unlockedBy("has_casing", hasCasing())
                .save(output);
        machine(output, ModItems.DEPOT.get(), "FHF", "FFF", "FCF")
                .define('H', Blocks.HOPPER)
                .define('C', ModItems.CRATE.get())
                .unlockedBy("has_casing", hasCasing())
                .save(keepingWhatAHatchCarries(output));
        storageRings(output);
        addOns(output);

        // The four that work in a box of the world: what each does
        // with a block, said by the vanilla things that do it.
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, ModItems.BLOCK_SHIFTER.get())
                .pattern(" D ")
                .pattern("PFP")
                .define('F', ModItems.MACHINE_CASING.get())
                .define('D', Blocks.DROPPER)
                .define('P', Blocks.PISTON)
                .unlockedBy("has_casing", hasCasing())
                .save(output);
        machine(output, ModItems.HARVESTER.get(), " O ", "HFH", " O ")
                .define('O', Items.IRON_HOE)
                .define('H', Blocks.HOPPER)
                .unlockedBy("has_casing", hasCasing())
                .save(output);
        machine(output, ModItems.PUMP.get(), " B ", "CFC", " B ")
                .define('B', Tags.Items.BUCKETS_EMPTY)
                .define('C', Tags.Items.STORAGE_BLOCKS_COPPER)
                .unlockedBy("has_casing", hasCasing())
                .save(output);
        machine(output, ModItems.ARC_PYLON.get(), "GRG", "CFC", "GGG")
                .define('G', ModItems.GEOTHERMAL_CASING.get())
                .define('R', Blocks.LIGHTNING_ROD)
                .define('C', ModItems.COPPER_HEATING_COIL.get())
                .unlockedBy("has_casing", hasCasing())
                .save(output);

        // Upgrades are made by the handful, so they stay to a single row.
        row(output, ModItems.ENERGY_UPGRADE.get())
                .define('O', Tags.Items.DUSTS_REDSTONE)
                .define('I', Tags.Items.INGOTS_COPPER)
                .unlockedBy("has_copper", has(Tags.Items.INGOTS_COPPER))
                .save(output);
        row(output, ModItems.SPEED_UPGRADE.get())
                .define('O', Items.SUGAR)
                .define('I', Tags.Items.INGOTS_GOLD)
                .unlockedBy("has_gold", has(Tags.Items.INGOTS_GOLD))
                .save(output);
        row(output, ModItems.OVERCLOCK_UPGRADE.get())
                .define('O', Tags.Items.GEMS_AMETHYST)
                .define('I', Blocks.REDSTONE_BLOCK)
                .unlockedBy("has_amethyst", has(Tags.Items.GEMS_AMETHYST))
                .save(output);
        row(output, ModItems.STACK_UPGRADE.get())
                .define('O', Items.CHEST)
                .define('I', Tags.Items.INGOTS_IRON)
                .unlockedBy("has_iron", has(Tags.Items.INGOTS_IRON))
                .save(output);
        // Tiers: a plus of the material round the rung below, a casing at the bottom of the
        // ladder, so the metal in an iron tier is never lost when a machine goes up to gold.
        // From gold up each rung also takes the gate item of its stage:
        // Polymer, a circuit board, a tungsten ingot.
        tier(output, ModItems.IRON_TIER_UPGRADE.get(), Tags.Items.INGOTS_IRON, ModItems.MACHINE_CASING.get(), null);
        tier(output, ModItems.GOLD_TIER_UPGRADE.get(), Tags.Items.INGOTS_GOLD, ModItems.IRON_TIER_UPGRADE.get(),
                Ingredient.of(ModItems.POLYMER.get()));
        tier(output, ModItems.DIAMOND_TIER_UPGRADE.get(), Tags.Items.GEMS_DIAMOND, ModItems.GOLD_TIER_UPGRADE.get(),
                Ingredient.of(ModItems.CIRCUIT_BOARD.get()));
        tier(output, ModItems.NETHERITE_TIER_UPGRADE.get(), Tags.Items.INGOTS_NETHERITE, ModItems.DIAMOND_TIER_UPGRADE.get(),
                Ingredient.of(ModOres.WOLFRAMITE.ingots()));
        ultimate(output, ModItems.ULTIMATE_TIER_UPGRADE.get(), ModItems.NETHERITE_TIER_UPGRADE.get());
        // Paper and redstone, and no ender pearl.
        row(output, ModItems.CONFIG_CARD.get())
                .define('O', Items.PAPER)
                .define('I', Tags.Items.DUSTS_REDSTONE)
                .unlockedBy("has_redstone", has(Tags.Items.DUSTS_REDSTONE))
                .save(output);
        guide(output);

        // The tool, the filter, and the two items that carry energy around.
        // A copper ingot where the circuit board was in the tool, the injector and the pads: the
        // board is the Chemical Reactor's, a tier 3 machine, and the network is wanted before it.
        // And an ender pearl in each of the three.
        ShapedRecipeBuilder.shaped(RecipeCategory.TOOLS, ModItems.LINKING_TOOL.get())
                .pattern("IEI")
                .pattern(" B ")
                .pattern(" A ")
                .define('I', Tags.Items.INGOTS_IRON)
                .define('E', Tags.Items.ENDER_PEARLS)
                .define('B', Tags.Items.INGOTS_COPPER)
                .define('A', Tags.Items.GEMS_AMETHYST)
                .unlockedBy("has_amethyst", has(Tags.Items.GEMS_AMETHYST))
                .save(output);

        row(output, ModItems.FILTER.get())
                .define('O', Tags.Items.INGOTS_IRON)
                .define('I', Items.PAPER)
                .unlockedBy("has_iron", has(Tags.Items.INGOTS_IRON))
                .save(output);
        // A set filter with a blank one makes two of the set one; a set filter alone comes out blank.
        SpecialRecipeBuilder.special(FilterCopyRecipe::new)
                .save(output, ActualGenerators.MODID + ":filter_copy");
        // A Flux Rack and up to four Flux Crystals: the rack with them in its empty cells.
        SpecialRecipeBuilder.special(RackCrystalsRecipe::new)
                .save(output, ActualGenerators.MODID + ":rack_crystals");
        // An empty map and an ore of the drilling recipes, whichever: the map of that ore.
        SpecialRecipeBuilder.special(category -> new OreMapRecipe(category, Ingredient.of(Items.MAP)))
                .save(output, ActualGenerators.MODID + ":ore_map");

        // The Flux Crystals are a chain of five: the first is
        // amethyst round a redstone block with lead in the corners, and each one above is two of the
        // one below, its own metal and its rung's product. The Silver and the Darmstadtium one
        // take one thing besides: Silicon and a Scintillator Crystal. The crystals that go in are
        // used up with whatever charge they hold.
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, ModItems.LEAD_FLUX_CRYSTAL.get())
                .pattern("LAL")
                .pattern("ARA")
                .pattern("LAL")
                .define('A', Tags.Items.GEMS_AMETHYST)
                .define('R', Blocks.REDSTONE_BLOCK)
                .define('L', ModOres.LEAD.ingots())
                .unlockedBy("has_lead", has(ModOres.LEAD.ingots()))
                .save(output);
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, ModItems.NICKEL_FLUX_CRYSTAL.get())
                .pattern("N N")
                .pattern("CPC")
                .pattern("N N")
                .define('N', ModOres.NICKEL.ingots())
                .define('C', ModItems.LEAD_FLUX_CRYSTAL.get())
                .define('P', ModItems.POLYMER.get())
                .unlockedBy("has_crystal", has(ModItems.LEAD_FLUX_CRYSTAL.get()))
                .save(output);
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, ModItems.SILVER_FLUX_CRYSTAL.get())
                .pattern("A A")
                .pattern("CSC")
                .pattern("A A")
                .define('A', ModOres.SILVER.ingots())
                .define('C', ModItems.NICKEL_FLUX_CRYSTAL.get())
                .define('S', ModTags.Items.SILICON)
                .unlockedBy("has_crystal", has(ModItems.NICKEL_FLUX_CRYSTAL.get()))
                .save(output);
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, ModItems.LITHIUM_FLUX_CRYSTAL.get())
                .pattern(" L ")
                .pattern("CBC")
                .pattern(" L ")
                .define('L', ModItems.LITHIUM_CARBONATE.get())
                .define('C', ModItems.SILVER_FLUX_CRYSTAL.get())
                .define('B', ModItems.CIRCUIT_BOARD.get())
                .unlockedBy("has_crystal", has(ModItems.SILVER_FLUX_CRYSTAL.get()))
                .save(output);
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, ModItems.DARMSTADTIUM_FLUX_CRYSTAL.get())
                .pattern(" D ")
                .pattern("CSC")
                .pattern(" D ")
                .define('D', ModTags.Items.INGOTS_DARMSTADTIUM)
                .define('C', ModItems.LITHIUM_FLUX_CRYSTAL.get())
                .define('S', ModItems.SCINTILLATOR_CRYSTAL.get())
                .unlockedBy("has_crystal", has(ModItems.LITHIUM_FLUX_CRYSTAL.get()))
                .save(output);

        machine(output, ModItems.ENERGY_INJECTOR.get(), "ABA", "RFR", "AEA")
                .define('A', Tags.Items.GEMS_AMETHYST)
                .define('B', Tags.Items.INGOTS_COPPER)
                .define('R', Blocks.REDSTONE_BLOCK)
                .define('E', Tags.Items.ENDER_PEARLS)
                .unlockedBy("has_casing", hasCasing())
                .save(output);

        // Logistics. Pads are made four at a time, because a base needs one per machine face,
        // and a network that costs a lot per end would never get built.
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, ModItems.LOGIC_PAD.get(), 4)
                .pattern(" A ")
                .pattern("IEI")
                .pattern("BRB")
                .define('A', Tags.Items.GEMS_AMETHYST)
                .define('I', Tags.Items.INGOTS_IRON)
                .define('E', Tags.Items.ENDER_PEARLS)
                .define('B', Tags.Items.INGOTS_COPPER)
                .define('R', Tags.Items.DUSTS_REDSTONE)
                .unlockedBy("has_amethyst", has(Tags.Items.GEMS_AMETHYST))
                .save(output);

        row(output, ModItems.LINK_RANGE_UPGRADE.get())
                .define('O', Items.ENDER_PEARL)
                .define('I', ModOres.SILVER.ingots())
                .unlockedBy("has_pearl", has(Items.ENDER_PEARL))
                .save(output);

        // The card is more than a full slot of range upgrades (every dimension, no limit), so it
        // costs more than 21 of them: a Nether Star and the End's shells.
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, ModItems.UNBOUND_LINK_CARD.get())
                .pattern("ESE")
                .pattern("RNR")
                .pattern("ESE")
                .define('E', Items.ENDER_EYE)
                .define('S', Items.SHULKER_SHELL)
                .define('N', Items.NETHER_STAR)
                .define('R', ModItems.LINK_RANGE_UPGRADE.get())
                .unlockedBy("has_range_upgrade", has(ModItems.LINK_RANGE_UPGRADE.get()))
                .save(output);

        // Cost tier 3: a constantan coil, Reactor Glass and a board round
        // the first crystal, and the rung's four Geothermal Casings.
        ShapedRecipeBuilder.shaped(RecipeCategory.TOOLS, ModItems.FLUX_COUPLER.get())
                .pattern("ZCZ")
                .pattern("GXG")
                .pattern("ZBZ")
                .define('C', ModItems.CONSTANTAN_HEATING_COIL.get())
                .define('Z', ModItems.GEOTHERMAL_CASING.get())
                .define('G', ModItems.REACTOR_GLASS.get())
                .define('B', ModItems.CIRCUIT_BOARD.get())
                .define('X', ModItems.LEAD_FLUX_CRYSTAL.get())
                .unlockedBy("has_crystal", has(ModItems.LEAD_FLUX_CRYSTAL.get()))
                .save(output);

        gear(output);
    }

    /**
     * The tools and the suit: the crystal is the dear
     * part and is bought once, so what stands round it is steel, copper and one Circuit Board.
     */
    private static void gear(RecipeOutput output) {
        gear(RecipeCategory.TOOLS, ModItems.TUNING_DRILL.get())
                .pattern("T T")
                .pattern("SMS")
                .pattern(" B ")
                .define('T', ModTags.Items.common("ingots/tungsten"))
                .define('S', ModTags.Items.INGOTS_STEEL)
                .define('M', ModItems.MAGNET.get())
                .define('B', ModItems.CIRCUIT_BOARD.get())
                .save(output);

        gear(RecipeCategory.TOOLS, ModItems.ARC_CUTTER.get())
                .pattern("SSH")
                .pattern("S B")
                .pattern("H P")
                .define('S', ModTags.Items.INGOTS_STEEL)
                .define('H', ModItems.COPPER_HEATING_COIL.get())
                .define('B', ModItems.CIRCUIT_BOARD.get())
                .define('P', ModItems.POLYMER.get())
                .save(output);

        gear(RecipeCategory.COMBAT, ModItems.ARC_CASTER.get())
                .pattern("HHH")
                .pattern("SMS")
                .pattern(" PB")
                .define('H', ModItems.COPPER_HEATING_COIL.get())
                .define('S', ModTags.Items.INGOTS_STEEL)
                .define('M', ModItems.MAGNET.get())
                .define('P', ModItems.POLYMER.get())
                .define('B', ModItems.CIRCUIT_BOARD.get())
                .save(output);

        gear(RecipeCategory.COMBAT, ModItems.ARC_HELMET.get())
                .pattern("SSS")
                .pattern("S S")
                .pattern("PCP")
                .define('S', ModTags.Items.INGOTS_STEEL)
                .define('P', ModItems.POLYMER.get())
                .define('C', Tags.Items.INGOTS_COPPER)
                .save(output);

        gear(RecipeCategory.COMBAT, ModItems.ARC_CHESTPLATE.get())
                .pattern("SBS")
                .pattern("SCS")
                .pattern("PSP")
                .define('S', ModTags.Items.INGOTS_STEEL)
                .define('B', ModItems.CIRCUIT_BOARD.get())
                .define('C', Tags.Items.INGOTS_COPPER)
                .define('P', ModItems.POLYMER.get())
                .save(output);

        gear(RecipeCategory.COMBAT, ModItems.ARC_LEGGINGS.get())
                .pattern("SSS")
                .pattern("SCS")
                .pattern("P P")
                .define('S', ModTags.Items.INGOTS_STEEL)
                .define('C', Tags.Items.INGOTS_COPPER)
                .define('P', ModItems.POLYMER.get())
                .save(output);

        gear(RecipeCategory.COMBAT, ModItems.ARC_BOOTS.get())
                .pattern("S S")
                .pattern("SCS")
                .pattern("P P")
                .define('S', ModTags.Items.INGOTS_STEEL)
                .define('C', Tags.Items.INGOTS_COPPER)
                .define('P', ModItems.POLYMER.get())
                .save(output);

        gear(RecipeCategory.COMBAT, ModItems.gearModule(GearModule.SIGHT).get())
                .pattern("GXG")
                .pattern(" B ")
                .define('G', Tags.Items.GLASS_PANES)
                .define('X', ModItems.SCINTILLATOR_CRYSTAL.get())
                .define('B', ModItems.CIRCUIT_BOARD.get())
                .save(output);

        gear(RecipeCategory.COMBAT, ModItems.gearModule(GearModule.BREATHER).get())
                .pattern("GBG")
                .pattern("P P")
                .define('G', ModItems.REACTOR_GLASS.get())
                .define('B', ModItems.CIRCUIT_BOARD.get())
                .define('P', ModItems.POLYMER.get())
                .save(output);

        gear(RecipeCategory.COMBAT, ModItems.gearModule(GearModule.FLIGHT).get())
                .pattern("DBD")
                .pattern("M M")
                .pattern("DBD")
                .define('D', ModTags.Items.INGOTS_DARMSTADTIUM)
                .define('B', ModItems.CIRCUIT_BOARD.get())
                .define('M', ModItems.MAGNET.get())
                .save(output);

        gear(RecipeCategory.COMBAT, ModItems.gearModule(GearModule.SERVO).get())
                .pattern("MTM")
                .pattern("PBP")
                .define('M', ModItems.MAGNET.get())
                .define('T', Items.PISTON)
                .define('P', ModItems.POLYMER.get())
                .define('B', ModItems.CIRCUIT_BOARD.get())
                .save(output);

        gear(RecipeCategory.COMBAT, ModItems.gearModule(GearModule.DAMPER).get())
                .pattern("PLP")
                .pattern("PBP")
                .define('P', ModItems.POLYMER.get())
                .define('L', Tags.Items.SLIMEBALLS)
                .define('B', ModItems.CIRCUIT_BOARD.get())
                .save(output);

        gear(RecipeCategory.COMBAT, ModItems.gearModule(GearModule.FEEDER).get())
                .pattern("PGP")
                .pattern("PBP")
                .define('P', ModItems.POLYMER.get())
                .define('G', Items.GOLDEN_CARROT)
                .define('B', ModItems.CIRCUIT_BOARD.get())
                .save(output);

        gear(RecipeCategory.COMBAT, ModItems.gearModule(GearModule.PURIFIER).get())
                .pattern("GLG")
                .pattern("PBP")
                .define('G', Tags.Items.GLASS_PANES)
                .define('L', Items.MILK_BUCKET)
                .define('P', ModItems.POLYMER.get())
                .define('B', ModItems.CIRCUIT_BOARD.get())
                .save(output);

        gear(RecipeCategory.COMBAT, ModItems.gearModule(GearModule.SHIELD).get())
                .pattern("TUT")
                .pattern("MBM")
                .define('T', ModTags.Items.common("ingots/tungsten"))
                .define('U', Items.TOTEM_OF_UNDYING)
                .define('M', ModItems.MAGNET.get())
                .define('B', ModItems.CIRCUIT_BOARD.get())
                .save(output);

        gear(RecipeCategory.COMBAT, ModItems.gearModule(GearModule.LONG_REACH).get())
                .pattern("MFM")
                .pattern("SBS")
                .define('M', ModItems.MAGNET.get())
                .define('F', Items.FISHING_ROD)
                .define('S', ModTags.Items.INGOTS_STEEL)
                .define('B', ModItems.CIRCUIT_BOARD.get())
                .save(output);

        gear(RecipeCategory.COMBAT, ModItems.gearModule(GearModule.FINS).get())
                .pattern("PFP")
                .pattern("MBM")
                .define('P', ModItems.POLYMER.get())
                .define('F', Tags.Items.FOODS_RAW_FISH)
                .define('M', ModItems.MAGNET.get())
                .define('B', ModItems.CIRCUIT_BOARD.get())
                .save(output);

        gear(RecipeCategory.COMBAT, ModItems.gearModule(GearModule.HEAT_GUARD).get())
                .pattern("TCT")
                .pattern("PBP")
                .define('T', ModTags.Items.common("ingots/tungsten"))
                .define('C', Items.MAGMA_CREAM)
                .define('P', ModItems.POLYMER.get())
                .define('B', ModItems.CIRCUIT_BOARD.get())
                .save(output);

        gear(RecipeCategory.COMBAT, ModItems.gearModule(GearModule.SPRING).get())
                .pattern("SLS")
                .pattern("PBP")
                .define('S', ModTags.Items.INGOTS_STEEL)
                .define('L', Items.SLIME_BLOCK)
                .define('P', ModItems.POLYMER.get())
                .define('B', ModItems.CIRCUIT_BOARD.get())
                .save(output);

        gear(RecipeCategory.COMBAT, ModItems.gearModule(GearModule.SOFT_SOLES).get())
                .pattern("WWW")
                .pattern("PBP")
                .define('W', ItemTags.WOOL)
                .define('P', ModItems.POLYMER.get())
                .define('B', ModItems.CIRCUIT_BOARD.get())
                .save(output);
        toolModules(output);
    }

    /** The modules of the drill, the cutter and the caster: a Circuit Board each, and what it is for. */
    private static void toolModules(RecipeOutput output) {
        gear(RecipeCategory.TOOLS, ModItems.gearModule(GearModule.BOOSTER).get())
                .pattern("TBT")
                .pattern("M M")
                .define('T', ModTags.Items.common("ingots/tungsten"))
                .define('M', ModItems.MAGNET.get())
                .define('B', ModItems.CIRCUIT_BOARD.get())
                .save(output);

        gear(RecipeCategory.TOOLS, ModItems.gearModule(GearModule.MAGNET).get())
                .pattern("MHM")
                .pattern("PBP")
                .define('M', ModItems.MAGNET.get())
                .define('H', Items.HOPPER)
                .define('P', ModItems.POLYMER.get())
                .define('B', ModItems.CIRCUIT_BOARD.get())
                .save(output);

        gear(RecipeCategory.TOOLS, ModItems.gearModule(GearModule.WIDE_FIELD).get())
                .pattern("SMS")
                .pattern("SBS")
                .define('S', ModOres.SILVER.ingots())
                .define('M', ModItems.MAGNET.get())
                .define('B', ModItems.CIRCUIT_BOARD.get())
                .save(output);

        gear(RecipeCategory.TOOLS, ModItems.gearModule(GearModule.INDUCTION).get())
                .pattern("CFC")
                .pattern("PBP")
                .define('C', ModItems.COPPER_HEATING_COIL.get())
                .define('F', Items.FURNACE)
                .define('P', ModItems.POLYMER.get())
                .define('B', ModItems.CIRCUIT_BOARD.get())
                .save(output);

        gear(RecipeCategory.TOOLS, ModItems.gearModule(GearModule.SEEDER).get())
                .pattern("MDM")
                .pattern("PBP")
                .define('M', Items.BONE_MEAL)
                .define('D', Items.DISPENSER)
                .define('P', ModItems.POLYMER.get())
                .define('B', ModItems.CIRCUIT_BOARD.get())
                .save(output);

        gear(RecipeCategory.COMBAT, ModItems.gearModule(GearModule.LIVE_EDGE).get())
                .pattern("SSS")
                .pattern("IBI")
                .define('S', ModOres.SILVER.ingots())
                .define('I', ModTags.Items.INGOTS_STEEL)
                .define('B', ModItems.CIRCUIT_BOARD.get())
                .save(output);

        gear(RecipeCategory.COMBAT, ModItems.gearModule(GearModule.FOCUS).get())
                .pattern("TBT")
                .pattern("G G")
                .define('T', ModTags.Items.common("ingots/tungsten"))
                .define('G', ModItems.FLUX_GLASS.get())
                .define('B', ModItems.CIRCUIT_BOARD.get())
                .save(output);

        gear(RecipeCategory.COMBAT, ModItems.gearModule(GearModule.STUN).get())
                .pattern("R R")
                .pattern("NBN")
                .define('R', Items.LIGHTNING_ROD)
                .define('N', ModOres.NICKEL.ingots())
                .define('B', ModItems.CIRCUIT_BOARD.get())
                .save(output);

        gear(RecipeCategory.TOOLS, ModItems.gearModule(GearModule.UPLINK).get())
                .pattern("AEA")
                .pattern("PBP")
                .define('A', Tags.Items.GEMS_AMETHYST)
                .define('E', Tags.Items.ENDER_PEARLS)
                .define('P', ModItems.POLYMER.get())
                .define('B', ModItems.CIRCUIT_BOARD.get())
                .save(output);
    }

    private static ShapedRecipeBuilder gear(RecipeCategory category, ItemLike result) {
        return ShapedRecipeBuilder.shaped(category, result)
                .unlockedBy("has_board", has(ModItems.CIRCUIT_BOARD.get()));
    }

    /** A machine: three rows with the Machine Casing already keyed to F in the middle. */
    private static ShapedRecipeBuilder machine(RecipeOutput output, ItemLike result,
                                               String top, String middle, String bottom) {
        return ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, result)
                .pattern(top)
                .pattern(middle)
                .pattern(bottom)
                .define('F', ModItems.MACHINE_CASING.get());
    }

    /** A one-row recipe: two of the outer thing either side of one of the inner. */
    private static ShapedRecipeBuilder row(RecipeOutput output, ItemLike result) {
        return ShapedRecipeBuilder.shaped(RecipeCategory.MISC, result).pattern("OIO");
    }

    /**
     * The in-game guide: GuideME's book pointed at our pages, from a book and a copper ingot.
     *
     * <p>GuideME is a runtime neighbour, never a compile-time one, so the book and its component
     * are looked up by id. Datagen without GuideME on the classpath writes no recipe and says so;
     * a game without GuideME never loads the recipe, which is what the condition is for.
     */
    private static void guide(RecipeOutput output) {
        Optional<Item> book = BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse("guideme:guide"));
        Optional<DataComponentType<?>> guideId =
                BuiltInRegistries.DATA_COMPONENT_TYPE.getOptional(ResourceLocation.parse("guideme:guide_id"));
        if (book.isEmpty() || guideId.isEmpty()) {
            LOGGER.warn("GuideME is not on the datagen classpath, so no recipe for the guide was written");
            return;
        }
        ItemStack result = new ItemStack(book.get());
        @SuppressWarnings("unchecked")
        DataComponentType<ResourceLocation> type = (DataComponentType<ResourceLocation>) guideId.get();
        result.set(type, ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID, "guide"));
        new ShapelessRecipeBuilder(RecipeCategory.MISC, result)
                .requires(Items.BOOK)
                .requires(Tags.Items.INGOTS_COPPER)
                .unlockedBy("has_casing", hasCasing())
                .save(output.withConditions(new ModLoadedCondition("guideme")),
                        ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID, "guide"));
    }

    /**
     * A tier: four of the material round the rung below it, and from gold up the gate item of its
     * stage in a corner (null for none).
     */
    private static void tier(RecipeOutput output, ItemLike result, TagKey<Item> material, ItemLike core,
                             @Nullable Ingredient gate) {
        ShapedRecipeBuilder recipe = ShapedRecipeBuilder.shaped(RecipeCategory.MISC, result)
                .pattern(gate == null ? " M " : "GM ")
                .pattern("MCM")
                .pattern(" M ")
                .define('M', material)
                .define('C', core);
        if (gate != null) {
            recipe.define('G', gate);
        }
        recipe.unlockedBy("has_core", has(core)).save(output);
    }

    /**
     * The rung past netherite: the netherite one, a Nether Star, the first boss's drop, and the
     * Particle Collider's metal.
     */
    private static void ultimate(RecipeOutput output, ItemLike result, ItemLike netherite) {
        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, result)
                .requires(netherite)
                .requires(Tags.Items.NETHER_STARS)
                .requires(ModTags.Items.INGOTS_DARMSTADTIUM)
                .unlockedBy("has_netherite_rung", has(netherite))
                .save(output);
    }

    private static net.minecraft.advancements.Criterion<?> hasCasing() {
        return has(ModItems.MACHINE_CASING.get());
    }


    /**
     * A metal's ore as it is mined whole, and what it drops: three lumps, or a block of nine, which comes to the same. Lumps
     * and blocks take as long for every two dust as an ore does in all, so nobody has to pack them to be quicker.
     */
    private static void crushMetal(RecipeOutput output, String name, TagKey<Item> ores, int ofAnOre, TagKey<Item> raws, TagKey<Item> rawBlocks, ItemLike dust) {
        crush(output, name + "_ore", Ingredient.of(ores), 1, new ItemStack(dust, ofAnOre), 0, true);
        crush(output, "raw_" + name, Ingredient.of(raws), 3, new ItemStack(dust, 4), 200, true);
        crush(output, "raw_" + name + "_block", Ingredient.of(rawBlocks), 1, new ItemStack(dust, 12), 600, true);
    }

    private static void crushTag(RecipeOutput output, String name, TagKey<Item> ore, ItemLike result, int count) {
        crush(output, name, Ingredient.of(ore), 1, new ItemStack(result, count), 0);
    }

    private static void crush(RecipeOutput output,
                              String name,
                              Ingredient input,
                              int inputCount,
                              ItemStack result,
                              int ticks) {
        crush(output, name, input, inputCount, result, ticks, false);
    }

    private static void crush(RecipeOutput output, String name, Ingredient input, int inputCount, ItemStack result, int ticks, boolean ore) {
        output.accept(
                ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID, "crushing/" + name),
                new CrushingRecipe(input, inputCount, result, ticks, ore),
                null);
    }
}
