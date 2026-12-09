package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.processing.HeatingCoilBlock;
import dev.symo.actualgenerators.recipe.BlastSmeltingRecipe;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.registry.ModRecipes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The mod has to be playable without the creative menu.
 *
 * <p>This is the guardrail for that: every item the mod registers must be within a survival
 * player's reach. It fails the moment somebody adds a block and forgets its recipe, which is
 * exactly the sort of thing nobody notices until a player asks why the new machine is not in JEI.
 *
 * <p>"Within reach" is walked, not looked up. A player starts with everything that is not ours
 * and with the blocks of ours that the ore features lay in the overworld
 * ({@link OreTests#laidInTheOverworld}). From there, round after round until nothing is added:
 * a block that stands can be mined (with and without Silk Touch) and what its loot table gives
 * is had; a block whose item is had can be put down; a recipe whose every ingredient is had
 * gives its results -- on a crafting table or in a furnace at once, in the Resonance Crusher
 * once that can be made, in the Crude Blast Furnace once the furnace, its bricks and its two
 * item hatches can, and a hotter one in the Electric Blast Furnace once that, its casing, its
 * bricks, an energy input hatch and the coil the heat asks for can. So an ingot nothing smelts, a lump no ore drops, an ore no biome holds and a
 * recipe that asks for a tag with nothing in it all leave something out of reach, named in the
 * failure with the recipe that would have made it and what that recipe is waiting for.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class CraftingTests {
    private static final String EMPTY = "empty";

    private CraftingTests() {
    }

    @GameTest(template = EMPTY)
    public static void everythingTheModAddsCanBeMade(GameTestHelper helper) {
        Reach reach = new Reach(helper.getLevel());
        List<String> missing = new ArrayList<>();

        for (var holder : ModItems.ITEMS.getEntries()) {
            Item item = holder.get();
            if (item == ModItems.POLYMER_DECKING.get()) {
                // Symo's call, 2026-09-08: uncraftable until there is a plastic to press it from.
                // Exempt from being reachable, and NOT handed out: a recipe that asks for it is stuck.
                continue;
            }
            if (!reach.has(item)) {
                missing.add(holder.getId() + " (" + reach.why(item) + ")");
            }
        }

        helper.assertTrue(missing.isEmpty(), "a survival player cannot get " + missing);
        helper.succeed();
    }

    /** Everything a survival player can come to hold, and for what he cannot, why not. */
    private static final class Reach {
        private final ServerLevel level;
        private final Set<Item> have = new HashSet<>();
        /** The recipes that make something of ours, of the kinds a player can run without another mod's machine. */
        private final List<RecipeHolder<?>> recipes = new ArrayList<>();
        private final List<ItemStack> pickaxes;

        Reach(ServerLevel level) {
            this.level = level;
            ItemStack silk = new ItemStack(Items.NETHERITE_PICKAXE);
            silk.enchant(level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT)
                    .getOrThrow(Enchantments.SILK_TOUCH), 1);
            pickaxes = List.of(new ItemStack(Items.NETHERITE_PICKAXE), silk);

            for (Item item : BuiltInRegistries.ITEM) {
                // The barrier is what an ingredient over an empty tag shows instead of an item.
                if (!ours(BuiltInRegistries.ITEM.getKey(item)) && item != Items.AIR && item != Items.BARRIER) {
                    have.add(item);
                }
            }
            // The tap fills it; a recipe for corium would be a recipe for the furnace's fuel.
            have.add(ModItems.CORIUM_BUCKET.get());

            for (RecipeHolder<?> recipe : level.getRecipeManager().getRecipes()) {
                String kind = BuiltInRegistries.RECIPE_TYPE.getKey(recipe.value().getType()).getNamespace();
                if (!kind.equals("minecraft") && !kind.equals(ActualGenerators.MODID)) {
                    continue;
                }
                if (results(recipe).stream().anyMatch(result -> ours(BuiltInRegistries.ITEM.getKey(result.getItem())))) {
                    recipes.add(recipe);
                }
            }

            Set<Block> standing = new HashSet<>(OreTests.laidInTheOverworld(level));
            Set<Block> mined = new HashSet<>();
            boolean grew = true;
            while (grew) {
                grew = false;
                for (var block : ModBlocks.BLOCKS.getEntries()) {
                    if (have.contains(block.get().asItem())) {
                        standing.add(block.get());
                    }
                }
                for (Block block : standing) {
                    if (mined.add(block)) {
                        for (ItemStack drop : drops(block)) {
                            grew |= have.add(drop.getItem());
                        }
                    }
                }
                for (RecipeHolder<?> recipe : recipes) {
                    if (waitingFor(recipe) == null) {
                        for (ItemStack result : results(recipe)) {
                            grew |= have.add(result.getItem());
                        }
                    }
                }
            }
        }

        boolean has(Item item) {
            return have.contains(item);
        }

        /** Every recipe that would make the item, each with what it is waiting for. */
        String why(Item item) {
            List<String> ways = new ArrayList<>();
            for (RecipeHolder<?> recipe : recipes) {
                if (results(recipe).stream().anyMatch(result -> result.is(item))) {
                    ways.add(recipe.id() + " " + waitingFor(recipe));
                }
            }
            return ways.isEmpty() ? "no recipe makes it and nothing in the ground drops it" : String.join("; ", ways);
        }

        /** What stops the recipe from being run with what is had, or null when nothing does. */
        private String waitingFor(RecipeHolder<?> holder) {
            Recipe<?> recipe = holder.value();
            RecipeType<?> type = recipe.getType();
            if (type == ModRecipes.CRUSHING.get()) {
                if (!has(ModItems.RESONANCE_CRUSHER.get())) {
                    return "needs the Resonance Crusher, which cannot be had";
                }
            } else if (type == ModRecipes.BLAST_SMELTING.get()) {
                int heat = recipe instanceof BlastSmeltingRecipe blast ? blast.heat() : 1;
                List<ItemLike> parts = new ArrayList<>(List.of(ModItems.REFRACTORY_BRICKS,
                        ModItems.ITEM_INPUT_HATCH, ModItems.ITEM_OUTPUT_HATCH));
                String furnace;
                if (heat <= 1) {
                    furnace = "the Crude Blast Furnace";
                    parts.add(ModItems.CRUDE_BLAST_FURNACE);
                } else {
                    // The furnace's heat is its worst coil, so every coil course of the first grade
                    // (by config) hot enough; a build lays copper, and a better grade is swapped in.
                    furnace = "the Electric Blast Furnace at heat " + heat;
                    parts.addAll(List.of(ModItems.ELECTRIC_BLAST_FURNACE, ModItems.MACHINE_CASING,
                            ModItems.ENERGY_INPUT_HATCH, ModItems.COPPER_HEATING_COIL));
                    HeatingCoilBlock coil = null;
                    for (HeatingCoilBlock grade : List.of(ModBlocks.COPPER_HEATING_COIL.get(),
                            ModBlocks.CONSTANTAN_HEATING_COIL.get())) {
                        if (grade.heat() >= heat) {
                            coil = grade;
                            break;
                        }
                    }
                    if (coil == null) {
                        return "needs heat " + heat + ", and no coil gives that much";
                    }
                    parts.add(coil);
                }
                for (ItemLike part : parts) {
                    if (!has(part.asItem())) {
                        return "needs " + furnace + ", and " + BuiltInRegistries.ITEM.getKey(part.asItem())
                                + " cannot be had";
                    }
                }
                if (recipe instanceof BlastSmeltingRecipe blast && !blast.fluidIngredients().isEmpty()) {
                    return "takes a fluid, which this walk does not follow yet";
                }
            } else if (ours(BuiltInRegistries.RECIPE_TYPE.getKey(type))) {
                return "is of a kind this walk does not know the machine of";
            }
            for (Ingredient ingredient : recipe.getIngredients()) {
                if (ingredient.isEmpty()) {
                    continue;
                }
                boolean had = false;
                List<String> wanted = new ArrayList<>();
                for (ItemStack option : ingredient.getItems()) {
                    had |= has(option.getItem());
                    if (wanted.size() < 3) {
                        wanted.add(option.is(Items.BARRIER)
                                ? option.getHoverName().getString()
                                : BuiltInRegistries.ITEM.getKey(option.getItem()).toString());
                    }
                }
                if (!had) {
                    return "has nothing to be had for " + wanted;
                }
            }
            return null;
        }

        private List<ItemStack> results(RecipeHolder<?> holder) {
            if (holder.value() instanceof BlastSmeltingRecipe blast) {
                return blast.results();
            }
            ItemStack result = holder.value().getResultItem(level.registryAccess());
            return result.isEmpty() ? List.of() : List.of(result);
        }

        private List<ItemStack> drops(Block block) {
            List<ItemStack> out = new ArrayList<>();
            for (ItemStack pickaxe : pickaxes) {
                out.addAll(block.defaultBlockState().getDrops(new LootParams.Builder(level)
                        .withParameter(LootContextParams.ORIGIN, Vec3.ZERO)
                        .withParameter(LootContextParams.TOOL, pickaxe)));
            }
            return out;
        }

        private static boolean ours(ResourceLocation id) {
            return id.getNamespace().equals(ActualGenerators.MODID);
        }
    }
}
