package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.machine.Halt;
import dev.symo.actualgenerators.machine.RedstoneMode;
import dev.symo.actualgenerators.menu.MachineMenu;
import dev.symo.actualgenerators.menu.PumpMenu;
import dev.symo.actualgenerators.menu.TextWidth;
import dev.symo.actualgenerators.processing.BlastFurnace;
import dev.symo.actualgenerators.recipe.ChemicalRecipe;
import dev.symo.actualgenerators.recipe.LotRecipe;
import dev.symo.actualgenerators.recipe.MultiblockRecipeInput;
import dev.symo.actualgenerators.recipe.Shortfall;
import dev.symo.actualgenerators.registry.ModRecipes;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;

/** What a machine that stands still tells its player to do, in every window and both languages. */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public class StatusHelpTests {
    /** A tooltip line of ours goes on in the next after this many pixels; a remedy takes three at most. */
    static final int LONGEST = 3 * 200;
    private static final int LINES_WRITTEN = 40;

    /**
     * Every reason a machine can stand still for has a sentence that says what to do about it, in every machine's
     * window, at every setting of its redstone and its mode button, in both languages; and every sentence in the
     * language files is one some window says.
     */
    @GameTest(template = "platform", timeoutTicks = 100)
    public static void everyReasonSaysWhatToDo(GameTestHelper helper) {
        Map<String, Map<String, String>> languages = MachineWindowText.languages();
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        Map<String, Object[]> said = new TreeMap<>();
        List<String> windows = new ArrayList<>();
        MachineFrameworkTests.everyWindow(helper, player, windows, entity -> {
        }, (entity, name) -> {
            if (!(player.containerMenu instanceof MachineMenu<?> menu)) {
                return 0;
            }
            for (RedstoneMode redstone : RedstoneMode.values()) {
                menu.machine().setRedstoneMode(redstone);
                // The most modes a machine has is four: as many presses go once round.
                for (int press = 0; press < 4; press++) {
                    for (Halt why : Halt.values()) {
                        if (why != Halt.NONE) {
                            TranslatableContents words = (TranslatableContents) menu.haltHelp(why).getContents();
                            // A number in a sentence is the business of the one window that says it.
                            said.merge(words.getKey(), words.getArgs(), (before, now) -> now.length >= before.length ? now : before);
                        }
                    }
                    if (menu.hasModeButton()) {
                        menu.clickMenuButton(player, menu.modePress(false));
                    } else if (menu.machine() instanceof BlastFurnace furnace) {
                        // Its button is there once it stands, which none does in this walk.
                        furnace.setMode(furnace.mode().other());
                    }
                }
            }
            return 1;
        });
        player.closeContainer();
        // Said over a pool it has looked at alone: PumpTests.aPoolThatShrankIsNotEndlessForEver has the window say it.
        TranslatableContents pool = (TranslatableContents) PumpMenu.poolHelp(10_000).getContents();
        said.put(pool.getKey(), pool.getArgs());
        // Said by a machine that holds a part of a recipe alone: whatARecipeLacksIsNamed.
        TranslatableContents lacks = (TranslatableContents) Objects.requireNonNull(Shortfall.line(Shortfall.number(Items.COAL), Shortfall.number(Items.DIAMOND))).getContents();
        said.put(lacks.getKey(), lacks.getArgs());
        List<String> wrong = new ArrayList<>();
        languages.forEach((language, lines) -> {
            said.forEach((key, numbers) -> {
                String line = lines.getOrDefault(key, "");
                for (Object number : numbers) {
                    line = line.replaceFirst("%s", number instanceof Component ? "12,200,000,000,000,000 TeV" : "1,000,000");
                }
                if (line.isBlank()) {
                    wrong.add(language + " has no " + key);
                } else if (!line.endsWith(".") || line.contains("%") || TextWidth.width(line) > LONGEST) {
                    wrong.add(language + " " + key + " is no short sentence: " + line);
                }
            });
            lines.keySet().stream().filter(key -> key.startsWith("gui.actualgenerators.halt.") && key.contains(".help"))
                    .filter(key -> !said.containsKey(key)).forEach(key -> wrong.add(language + " " + key + " is said by no window"));
        });
        helper.assertTrue(languages.size() >= 2 && windows.size() >= 20 && said.size() >= LINES_WRITTEN,
                "the walk: " + languages.size() + " languages, " + windows.size() + " windows, " + said.size() + " sentences");
        helper.assertTrue(wrong.isEmpty(), wrong.size() + " reasons do not say what to do: "
                + wrong.subList(0, Math.min(6, wrong.size())));
        helper.succeed();
    }

    /**
     * Every recipe of every machine that works in batches, with one of its ingredients left out: what is named is missing from a recipe
     * that has all the rest, or the hatches hold a little of everything for another one. Its name and the product's fit the tooltip in
     * both languages.
     */
    @GameTest(template = "platform")
    public static void whatARecipeLacksIsNamed(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        int named = 0;
        List<List<LotRecipe>> machines = new ArrayList<>();
        machines.add(helper.getLevel().getRecipeManager().getAllRecipesFor(ModRecipes.BLAST_SMELTING.get()).stream().<LotRecipe>map(RecipeHolder::value).toList());
        for (ChemicalRecipe.Kind kind : ChemicalRecipe.Kind.values()) {
            machines.add(helper.getLevel().getRecipeManager().getAllRecipesFor(kind.type()).stream().<LotRecipe>map(RecipeHolder::value).toList());
        }
        for (List<LotRecipe> recipes : machines) {
            for (LotRecipe recipe : recipes) {
                int all = recipe.ingredients().size() + recipe.fluidIngredients().size();
                for (int out = 0; all > 1 && out < all; out++) {
                    MultiblockRecipeInput input = without(recipe, out);
                    Shortfall found = Shortfall.of(input, recipes.stream());
                    if (found.someOfEach()) {
                        if (recipes.stream().noneMatch(other -> input.holdsSomeOfEach(other.ingredients(), other.fluidIngredients()))) {
                            wrong.add(input + " has something of everything for no recipe");
                        }
                        continue;
                    }
                    boolean right = recipes.stream().anyMatch(other -> lacks(other, input).equals(List.of(found.missing()))
                            && found.product() == (other.results().isEmpty() ? other.fluidResults().isEmpty() ? 0 : Shortfall.number(other.fluidResults().getFirst().getFluid())
                            : Shortfall.number(other.results().getFirst().getItem())));
                    if (!right) {
                        wrong.add(input + " is said to lack " + Shortfall.name(found.missing()) + " for " + Shortfall.name(found.product()));
                    }
                    Component line = Shortfall.line(found.missing(), found.product());
                    for (Map<String, String> language : MachineWindowText.languages().values()) {
                        String words = line == null ? "" : TextWidth.asWritten(line, language);
                        if (line != null && (words.contains("%") || TextWidth.width(words) > LONGEST)) {
                            wrong.add("too long: " + words);
                        }
                    }
                    named++;
                }
            }
        }
        helper.assertTrue(named > 60, "the rig: recipes with an ingredient left out, " + named);
        helper.assertTrue(wrong.isEmpty(), wrong.size() + " of " + named + " go wrong: " + String.join("; ", wrong.stream().limit(4).toList()));
        helper.assertValueEqual(Shortfall.of(new MultiblockRecipeInput(List.of(new ItemStack(Items.DIRT, 64)), List.of()), machines.getFirst().stream()), Shortfall.NOTHING_FITS,
                "what dirt lacks in a blast furnace");
        helper.succeed();
    }

    /** The hatches with all a recipe takes but for one ingredient, counted through the items and then the fluids. */
    private static MultiblockRecipeInput without(LotRecipe recipe, int out) {
        List<ItemStack> items = new ArrayList<>();
        List<FluidStack> fluids = new ArrayList<>();
        int at = 0;
        for (SizedIngredient ingredient : recipe.ingredients()) {
            if (at++ != out && ingredient.getItems().length > 0) {
                items.add(ingredient.getItems()[0].copy());
            }
        }
        for (SizedFluidIngredient ingredient : recipe.fluidIngredients()) {
            if (at++ != out && ingredient.getFluids().length > 0) {
                fluids.add(ingredient.getFluids()[0].copy());
            }
        }
        return new MultiblockRecipeInput(items, fluids);
    }

    /** What of a recipe is not there, each as the number a window gets. */
    private static List<Integer> lacks(LotRecipe recipe, MultiblockRecipeInput input) {
        List<Integer> lacks = new ArrayList<>();
        for (SizedIngredient ingredient : recipe.ingredients()) {
            if (input.count(ingredient) == 0) {
                lacks.add(Shortfall.number(ingredient.getItems()[0].getItem()));
            }
        }
        for (SizedFluidIngredient ingredient : recipe.fluidIngredients()) {
            if (input.amount(ingredient) == 0) {
                lacks.add(Shortfall.number(ingredient.getFluids()[0].getFluid()));
            }
        }
        return lacks;
    }
}
