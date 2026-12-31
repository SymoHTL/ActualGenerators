package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.machine.EnergyTier;
import dev.symo.actualgenerators.recipe.BlastSmeltingRecipe;
import dev.symo.actualgenerators.recipe.ChemicalRecipe;
import dev.symo.actualgenerators.registry.ModRecipes;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Pattern;

/** What the guide lists as recipes is what the recipes are: a new one is missing from its page until somebody writes it there. */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public class GuideRecipesTests {
    private static final int TICKS_PER_SECOND = 20;

    /** A row has the counts and names of all that goes in and comes out, the time and, for the plants, the FE of one operation. */
    @GameTest(template = "empty")
    public static void theGuideListsEveryRecipeOfAMultiblock(GameTestHelper helper) {
        Map<String, List<String>> pages = new TreeMap<>();
        Map<String, Set<String>> read = new TreeMap<>();
        List<String> wrong = new ArrayList<>();
        int looked = 0;
        for (RecipeHolder<ChemicalRecipe> holder : allOf(helper, ChemicalRecipe.Kind.REFINING, ChemicalRecipe.Kind.REACTING,
                ChemicalRecipe.Kind.GROWING, ChemicalRecipe.Kind.COLLIDING)) {
            ChemicalRecipe recipe = holder.value();
            int tier = switch (recipe.kind()) {
                case GROWING -> 4;
                case COLLIDING -> 5;
                default -> 3;
            };
            String page = switch (recipe.kind()) {
                case GROWING -> "growth-chamber.md";
                case COLLIDING -> "particle-collider.md";
                default -> "refinery-and-reactor.md";
            };
            List<String> wanted = new ArrayList<>();
            recipe.fluidIngredients().forEach(fluid -> wanted.add(String.format(Locale.ROOT, "%,d mB", fluid.amount())));
            for (FluidStack fluid : recipe.fluidResults()) {
                wanted.add(String.format(Locale.ROOT, "%,d mB %s", fluid.getAmount(), fluid.getHoverName().getString()));
            }
            wanted.add(String.format(Locale.ROOT, "| %,d |", (long) recipe.ticks() * EnergyTier.shipped().get(tier - 1)));
            looked++;
            find(holder.id(), page, recipe.ingredients(), recipe.results(), recipe.ticks(), wanted, pages, read, wrong);
        }
        for (RecipeHolder<BlastSmeltingRecipe> holder : helper.getLevel().getRecipeManager().getAllRecipesFor(ModRecipes.BLAST_SMELTING.get())) {
            if (holder.id().getNamespace().equals(ActualGenerators.MODID)) {
                BlastSmeltingRecipe recipe = holder.value();
                looked++;
                find(holder.id(), "electric-blast-furnace.md", recipe.ingredients(), recipe.results(), recipe.ticks(),
                        List.of("| " + recipe.heat() + " |"), pages, read, wrong);
            }
        }
        pages.forEach((page, rows) -> rows.stream().filter(row -> !read.getOrDefault(page, Set.of()).contains(row))
                .forEach(row -> wrong.add(page + " has a row no recipe is behind: " + row)));
        helper.assertTrue(looked >= 27, "only " + looked + " recipes were looked at");
        helper.assertTrue(wrong.isEmpty(), "the guide and the recipes differ: " + wrong);
        helper.succeed();
    }

    private static List<RecipeHolder<ChemicalRecipe>> allOf(GameTestHelper helper, ChemicalRecipe.Kind... kinds) {
        return Arrays.stream(kinds).flatMap(kind -> helper.getLevel().getRecipeManager().getAllRecipesFor(kind.type()).stream())
                .filter(holder -> holder.id().getNamespace().equals(ActualGenerators.MODID)).toList();
    }

    private static void find(ResourceLocation id, String page, List<SizedIngredient> in, List<ItemStack> out, int ticks, List<String> more,
                             Map<String, List<String>> pages, Map<String, Set<String>> read, List<String> wrong) {
        List<String> wanted = new ArrayList<>(more);
        out.forEach(stack -> wanted.add(stack.getCount() + " " + stack.getHoverName().getString()));
        wanted.add("| " + ticks / TICKS_PER_SECOND + " s |");
        List<String> rows = pages.computeIfAbsent(page, GuideRecipesTests::rows);
        for (String row : rows) {
            if (wanted.stream().allMatch(text -> says(row, text)) && in.stream().allMatch(ingredient -> names(row, ingredient))) {
                read.computeIfAbsent(page, ignored -> new HashSet<>()).add(row);
                return;
            }
        }
        wrong.add(page + " has no row for " + id.getPath() + " " + wanted);
    }

    private static boolean names(String row, SizedIngredient ingredient) {
        return Arrays.stream(ingredient.getItems()).map(stack -> stack.getHoverName().getString())
                .anyMatch(name -> says(row, ingredient.count() + " " + name) || ingredient.count() == 1 && row.contains("or " + name));
    }

    private static boolean says(String row, String text) {
        return Pattern.compile("(?<![0-9.,])" + Pattern.quote(text)).matcher(row).find();
    }

    /** The rows of the page's tables that say what goes in and what comes out. */
    private static List<String> rows(String page) {
        List<String> rows = new ArrayList<>();
        boolean recipes = false;
        for (String line : read(page).split("\\R")) {
            if (!line.startsWith("|")) {
                recipes = false;
            } else if (line.contains("| In |")) {
                recipes = true;
            } else if (recipes && !line.startsWith("|---")) {
                rows.add(line);
            }
        }
        return rows;
    }

    private static String read(String page) {
        try {
            return Files.readString(ModList.get().getModFileById(ActualGenerators.MODID).getFile()
                    .findResource("assets", ActualGenerators.MODID, "guides", ActualGenerators.MODID, "guide", page));
        } catch (IOException e) {
            throw new GameTestAssertException("the guide has no page " + page + ": " + e.getMessage());
        }
    }
}
