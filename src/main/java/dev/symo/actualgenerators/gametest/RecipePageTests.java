package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.datagen.ModGameTestStructureProvider;
import dev.symo.actualgenerators.machine.BeamSpeed;
import dev.symo.actualgenerators.machine.UpgradeType;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity.Extent;
import dev.symo.actualgenerators.machine.multiblock.MultiblockPlan;
import dev.symo.actualgenerators.menu.Icons;
import dev.symo.actualgenerators.menu.MachineLayout;
import dev.symo.actualgenerators.menu.PadWindowText;
import dev.symo.actualgenerators.processing.CrudeBlastFurnaceBlockEntity;
import dev.symo.actualgenerators.recipe.BlastSmeltingRecipe;
import dev.symo.actualgenerators.recipe.Calculator;
import dev.symo.actualgenerators.recipe.Calculator.Act;
import dev.symo.actualgenerators.recipe.Calculator.Tab;
import dev.symo.actualgenerators.recipe.CalculatorPage;
import dev.symo.actualgenerators.processing.ParticleColliderBlockEntity;
import dev.symo.actualgenerators.recipe.ChemicalRecipe;
import dev.symo.actualgenerators.recipe.CrushingRecipe;
import dev.symo.actualgenerators.recipe.RawBill;
import dev.symo.actualgenerators.recipe.RecipePage;
import dev.symo.actualgenerators.recipe.Worth;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModRecipes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * The recipe viewer's pages, read on a server without the viewer: {@link RecipePage} and
 * {@link CalculatorPage} name no class of it, and the viewer draws what they lay and nothing else.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class RecipePageTests {
    private static final String EMPTY = ModGameTestStructureProvider.EMPTY;

    private RecipePageTests() {
    }

    /**
     * Every page of ours, laid out for every recipe a world has (ours and a pack's) at every size
     * its strip steps through, and every page of what a machine eats: each ingredient and result
     * has the recipe's amount, a fluid's is written in a box it fits, nothing stands in anything
     * else, several outputs included, nothing leaves the page, the page is the size the viewer is
     * told, and every line fits its box in every shipped language.
     *
     * <p>Seen red on 2026-12-16 with the pages laid as they were: "142 wrong on 41 recipe pages".
     */
    @GameTest(template = EMPTY)
    public static void everyRecipePageSaysEveryAmountAndDrawsNothingOverAnything(GameTestHelper helper) {
        Walk walk = new Walk();
        int pages = 0;
        MultiblockPlan crude = MultiblockPlan.of(ModBlocks.CRUDE_BLAST_FURNACE.get());
        MultiblockPlan electric = MultiblockPlan.of(ModBlocks.ELECTRIC_BLAST_FURNACE.get());
        MultiblockPlan crusher = MultiblockPlan.of(ModBlocks.RESONANCE_CRUSHER.get());
        for (RecipeHolder<?> holder : helper.getLevel().getRecipeManager().getRecipes()) {
            String what = holder.id().toString();
            if (holder.value() instanceof ChemicalRecipe chemical) {
                MultiblockPlan plant = MultiblockPlan.of(ModBlocks.plant(chemical.kind()));
                for (MultiblockPlan size : plant.sizes()) {
                    pages++;
                    walk.recipe(what, RecipePage.of(chemical, size), RecipePage.TALL, MultiblockPlan.choice(chemical));
                    if (chemical.vein() != null) {
                        walk.dimensions(what, RecipePage.of(chemical, size), chemical.vein().dimensions().size());
                    }
                }
            } else if (holder.value() instanceof BlastSmeltingRecipe blast) {
                for (MultiblockPlan size : electric.sizes()) {
                    for (MultiblockPlan low : crude.sizes()) {
                        pages++;
                        walk.recipe(what, RecipePage.of(blast, low, size), RecipePage.TALL, MultiblockPlan.choice(blast));
                    }
                    // A pack that took the Crude Blast Furnace out: the same recipe on the electric one.
                    pages++;
                    walk.recipe(what + " with no crude furnace", RecipePage.of(blast, null, size), RecipePage.TALL, MultiblockPlan.choice(blast));
                }
            } else if (holder.value() instanceof CrushingRecipe crushing) {
                for (MultiblockPlan size : crusher.sizes()) {
                    pages++;
                    walk.recipe(what, RecipePage.of(crushing, size), RecipePage.TALL, MultiblockPlan.choice(crushing));
                }
            }
        }
        Map<String, List<Worth>> eaten = new LinkedHashMap<>();
        eaten.put("photovore", Worth.photovore());
        eaten.put("combustor", Worth.combustor(helper.getLevel().registryAccess()));
        eaten.put("blast fuel", Worth.blastFuel());
        eaten.put("brine", Worth.brine());
        for (Map.Entry<String, List<Worth>> machine : eaten.entrySet()) {
            helper.assertTrue(!machine.getValue().isEmpty(), "no page of the " + machine.getKey());
            for (Worth worth : machine.getValue()) {
                pages++;
                walk.page(worth.name(), worth.page(), worth.fluid().isEmpty() ? RecipePage.SHORT : RecipePage.GAUGED);
                int cells = (worth.items().isEmpty() ? 0 : 1) + (worth.left().isEmpty() ? 0 : 1) + (worth.fluid().isEmpty() ? 0 : 1);
                if (worth.page().cells().size() != cells) {
                    walk.wrong("cells", worth.name() + " has " + worth.page().cells().size() + " cells for " + cells + " things");
                }
            }
        }
        helper.assertTrue(pages > 60, "recipe pages of ours to lay out, only " + pages);
        walk.report(helper, pages + " recipe pages");
    }

    /**
     * The page of everything that collides says how fast, what the ring draws a tick and what one collision takes in all, the same on
     * every ring it is shown for.
     */
    @GameTest(template = EMPTY)
    public static void everyColliderPageSaysItsSpeedAndWhatItTakesInAll(GameTestHelper helper) {
        Map<String, List<String>> wanted = new TreeMap<>(Map.of(
                "darmstadtium_ingot", List.of("0.103 c (2 TeV)", "31,250,000 FE"),
                "gold_block", List.of("0.066 c (1 TeV)", "20,000,000 FE"),
                "echo_shard", List.of("0.132 c (7 TeV)", "140,000,000 FE"),
                "nether_star", List.of("0.198 c (14 TeV)", "420,000,000 FE"),
                "heart_of_the_sea", List.of("0.132 c (7 TeV)", "140,000,000 FE"),
                "enchanted_golden_apple", List.of("0.198 c (14 TeV)", "420,000,000 FE"),
                "heavy_core", List.of("0.198 c (14 TeV)", "420,000,000 FE"),
                "elytra", List.of("0.198 c (14 TeV)", "420,000,000 FE"),
                "quark_glue", List.of("0.990 c (12.2P TeV)", "120,000,000,000 FE"),
                "black_hole", List.of("0.990 c (12.2P TeV)", "120,000,000,000 FE")));
        Set<String> seen = new TreeSet<>();
        List<String> wrong = new ArrayList<>();
        for (RecipeHolder<?> holder : helper.getLevel().getRecipeManager().getRecipes()) {
            if (!(holder.value() instanceof ChemicalRecipe recipe) || recipe.kind() != ChemicalRecipe.Kind.COLLIDING
                    || !holder.id().getNamespace().equals(ActualGenerators.MODID)) {
                continue;
            }
            String name = holder.id().getPath().substring(holder.id().getPath().lastIndexOf('/') + 1);
            seen.add(name);
            for (MultiblockPlan size : MultiblockPlan.of(ModBlocks.plant(recipe.kind())).sizes()) {
                RecipePage page = RecipePage.of(recipe, size);
                List<String> lines = page.lines().stream().map(line -> line.forms().getFirst().apply(Component.empty()).getString()).toList();
                List<String> asked = wanted.getOrDefault(name, List.of("a page nobody reckoned", ""));
                MultiblockPlan.Figures figures = figures(recipe, size);
                String draws = Component.translatable("jei.actualgenerators.per_tick", PadWindowText.compact(figures.fe() / figures.lot())).getString();
                if (lines.stream().noneMatch(line -> line.endsWith(asked.getFirst())) || lines.stream().noneMatch(line -> line.startsWith(asked.getLast()))
                        || !lines.contains(draws) || page.total() == null || !page.total().getString().startsWith(asked.getLast())
                        || page.tool() == null || !page.tool().need().getString().endsWith(BeamSpeed.collisionInFull(recipe.beam()).getString())) {
                    wrong.add(name + " on " + size.sizeName().getString() + ": wanted " + asked + " and " + draws + ", said " + lines);
                }
            }
        }
        helper.assertValueEqual(seen, wanted.keySet(), "the recipes that collide");
        helper.assertTrue(wrong.isEmpty(), wrong.size() + " pages say something else: " + String.join("; ", wrong.stream().limit(3).toList()));
        helper.succeed();
    }

    /**
     * What a black hole's pair makes is no item, so its page has a picture of it where a result stands, with a name and a word on what
     * it does; no other page has one. The picture is a black ball in a bright ring, of sixteen pixels a side, in the jar.
     */
    @GameTest(template = EMPTY)
    public static void thePageOfABlackHoleShowsOne(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        int holes = 0;
        for (RecipeHolder<?> holder : helper.getLevel().getRecipeManager().getRecipes()) {
            if (!(holder.value() instanceof ChemicalRecipe recipe)) {
                continue;
            }
            boolean opens = recipe.outcome() == ChemicalRecipe.Outcome.BLACK_HOLE;
            holes += opens ? 1 : 0;
            for (MultiblockPlan size : MultiblockPlan.of(ModBlocks.plant(recipe.kind())).sizes()) {
                RecipePage page = RecipePage.of(recipe, size);
                boolean shown = page.hole() != null && page.hole().x() > page.arrow().x() + page.arrow().width() && page.cells().stream().noneMatch(RecipePage.Cell::output);
                if (shown != opens || page.hole() != null != opens) {
                    wrong.add(holder.id() + " on " + size.sizeName().getString() + " has " + (page.hole() == null ? "no picture of a black hole" : "one at " + page.hole()));
                }
            }
        }
        helper.assertValueEqual(holes, 1, "recipes that make a black hole");
        helper.assertTrue(wrong.isEmpty(), wrong.size() + " pages: " + String.join("; ", wrong.stream().limit(3).toList()));
        for (String language : List.of("en_us", "de_de")) {
            NumberTests.readIn(language, () -> {
                for (Component line : List.of(ChemicalRecipe.blackHole(), ChemicalRecipe.blackHoleHint())) {
                    String key = ((TranslatableContents) line.getContents()).getKey();
                    helper.assertTrue(!line.getString().isBlank() && !line.getString().equals(key), language + " has no words for " + key);
                }
                return null;
            });
        }
        BufferedImage picture;
        try (InputStream in = RecipePageTests.class.getResourceAsStream("/assets/actualgenerators/textures/gui/black_hole.png")) {
            helper.assertTrue(in != null, "the jar has no picture of a black hole");
            picture = ImageIO.read(in);
        } catch (IOException thrown) {
            throw new GameTestAssertException("the picture of a black hole cannot be read: " + thrown);
        }
        helper.assertTrue(picture.getWidth() == 16 && picture.getHeight() == 16, "the picture is " + picture.getWidth() + " by " + picture.getHeight());
        int bright = 0;
        for (int x = 0; x < 16; x++) {
            for (int y = 0; y < 16; y++) {
                int pixel = picture.getRGB(x, y);
                bright += pixel >>> 24 > 200 && (pixel >> 16 & 255) > 200 ? 1 : 0;
            }
        }
        int ball = picture.getRGB(8, 5);
        helper.assertTrue(ball >>> 24 == 255 && (ball >> 16 & 255) < 40 && bright >= 24,
                "a black ball in a bright ring: the ball is " + Integer.toHexString(ball) + " and " + bright + " pixels are bright");
        helper.succeed();
    }

    /** The guide tells how long a black hole takes to make and what that uses, in both languages: as the recipe and the largest ring have it. */
    @GameTest(template = EMPTY)
    public static void theGuideSaysWhatABlackHoleAndAPairThatBreaksUpTake(GameTestHelper helper) {
        ChemicalRecipe recipe = ShowroomHole.recipe(helper);
        List<MultiblockPlan> rings = MultiblockPlan.of(ModBlocks.plant(recipe.kind())).sizes();
        MultiblockPlan.Figures figures = figures(recipe, rings.getLast());
        helper.assertValueEqual(figures.ticks(), recipe.ticks(), "ticks the largest ring without an upgrade takes");
        ChemicalRecipe glue = helper.getLevel().getRecipeManager().getAllRecipesFor(ChemicalRecipe.Kind.COLLIDING.type()).stream().map(RecipeHolder::value)
                .filter(other -> other.outcome() == ChemicalRecipe.Outcome.BREAK_UP).findFirst().orElseThrow();
        MultiblockPlan.Figures pair = figures(glue, rings.getLast());
        for (String language : List.of("en_us", "de_de")) {
            String page = "/assets/actualgenerators/guides/actualgenerators/guide/" + (language.equals("en_us") ? "" : "_" + language + "/") + "multiblocks/collision-speed.md";
            String text;
            try (InputStream in = RecipePageTests.class.getResourceAsStream(page)) {
                helper.assertTrue(in != null, "the jar has no " + page);
                text = new String(in.readAllBytes(), StandardCharsets.UTF_8).replaceAll("\\s+", " ");
            } catch (IOException thrown) {
                throw new GameTestAssertException(page + " cannot be read: " + thrown);
            }
            Locale locale = language.equals("en_us") ? Locale.ENGLISH : Locale.GERMAN;
            boolean english = language.equals("en_us");
            for (String said : List.of(
                    String.format(locale, "%,d", figures.ticks()) + (english ? " ticks" : " Ticks"),
                    String.format(locale, "%,d FE", figures.fe() * figures.ticks()),
                    String.format(locale, english ? "Each pair makes %d Quark Glue and uses %,d FE" : "Jedes Paar ergibt %d Quarkkleber und verbraucht %,d FE",
                            glue.results().getFirst().getCount(), pair.fe() * pair.ticks() / pair.lot()))) {
                helper.assertTrue(text.contains(said), page + " does not say " + said);
            }
        }
        helper.succeed();
    }

    /** The speeds the guide names are the ones the window shows: the fastest of each ring, the slowest there is, and what a pack's maker reads of the TeV. */
    @GameTest(template = EMPTY)
    public static void theGuideNamesTheSpeedsTheWindowShows(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        for (String language : List.of("en_us", "de_de")) {
            boolean english = language.equals("en_us");
            Map<String, List<Long>> pages = Map.of("multiblocks/particle-collider.md", List.of(2L, 7L, ParticleColliderBlockEntity.sliderTop(3)),
                    "multiblocks/collision-speed.md", List.of(1L, 2L, 7L, 14L, ParticleColliderBlockEntity.sliderTop(3)),
                    "pack-makers/recipe-types.md", List.of(1L, 2L, 7L, 14L));
            pages.forEach((name, speeds) -> {
                String page = "/assets/actualgenerators/guides/actualgenerators/guide/" + (english ? "" : "_" + language + "/") + name;
                try (InputStream in = RecipePageTests.class.getResourceAsStream(page)) {
                    String text = new String(in.readAllBytes(), StandardCharsets.UTF_8);
                    Matcher said = Pattern.compile("\\d[.,]\\d{3} c\\b").matcher(text);
                    Set<String> named = new TreeSet<>();
                    while (said.find()) {
                        named.add(said.group());
                    }
                    Set<String> shown = new TreeSet<>();
                    speeds.forEach(tev -> shown.add(String.format(english ? Locale.ENGLISH : Locale.GERMAN, "%.3f c", BeamSpeed.reading(BeamSpeed.ofLight(tev)) / 1000.0)));
                    if (!named.equals(shown)) {
                        wrong.add(page + " names " + named + " and not " + shown);
                    }
                } catch (IOException thrown) {
                    wrong.add(page + " cannot be read: " + thrown);
                }
            });
        }
        helper.assertTrue(wrong.isEmpty(), String.join("; ", wrong));
        helper.succeed();
    }

    private static MultiblockPlan.Figures figures(ChemicalRecipe recipe, MultiblockPlan at) {
        MultiblockPlan plan = at.bare();
        MultiblockPlan.Choice choice = MultiblockPlan.choice(recipe);
        plan.sizeFor(choice);
        return plan.figures(choice);
    }

    /**
     * A bucket of brine has a page for every square plate, and each says the time and the FE of that plate: one page named the FE of a
     * 15x15, and a small tap brings up nine times as much for its FE.
     */
    @GameTest(template = EMPTY)
    public static void everyPlateHasItsPageOfBrine(GameTestHelper helper) {
        Map<String, List<Object>> wanted = new LinkedHashMap<>();
        for (MultiblockPlan plan : MultiblockPlan.of(ModBlocks.GEOTHERMAL_TAP.get()).sizes()) {
            MultiblockPlan.Figures figures = plan.figures(MultiblockPlan.brine());
            double ticks = 1000.0 * figures.ticks() / figures.lot();
            if (plan.box().sizeX() == plan.box().sizeZ()) {
                wanted.put("brine/" + plan.box().sizeX(), List.of((int) Math.round(ticks), plan.sizeName().getString(),
                        Component.translatable("jei.actualgenerators.worth", Numbers.grouped(Math.round(ticks * figures.fe()))).getString()));
            }
        }
        helper.assertTrue(wanted.size() >= 6, "the rig: only " + wanted.keySet());
        Map<String, List<Object>> told = new LinkedHashMap<>();
        for (Worth worth : Worth.brine()) {
            RecipePage page = worth.page();
            String size = page.lines().stream().filter(line -> line.box().name().equals("the size it is for"))
                    .map(line -> line.forms().getFirst().apply(Component.empty()).getString()).findFirst().orElse("no size");
            told.put(worth.name(), List.of(page.arrowTicks(), size, page.total() == null ? "no FE" : page.total().getString()));
        }
        helper.assertValueEqual(told, wanted, "what the pages of a bucket of brine say");
        helper.succeed();
    }

    /**
     * Every page stands on one grid, so a player who leafs through them sees nothing jump: the
     * arrow, the energy bar and the line under them in one place on every page of ours, and on
     * every page, a pack's too, the slots in columns of at most three beside the arrow, the
     * columns and the arrow on one middle line, a gauge outside of the slots, its amount centred
     * under it, what the recipe needs right under the arrow.
     *
     * <p>Seen red on 2026-12-26 with the pages laid as they were.
     */
    @GameTest(template = EMPTY)
    public static void everyRecipePageStandsOnOneGrid(GameTestHelper helper) {
        Walk walk = new Walk();
        Map<String, Map<MachineLayout.Box, String>> places = new TreeMap<>();
        Map<String, RecipePage> pages = pages(helper);
        pages.forEach((what, page) -> {
            grid(walk, what, page);
            if (what.contains(ActualGenerators.MODID + ":")) {
                places.computeIfAbsent("the arrow", kind -> new LinkedHashMap<>()).putIfAbsent(page.arrow(), what);
                if (page.energy() != null) {
                    places.computeIfAbsent("the energy bar", kind -> new LinkedHashMap<>()).putIfAbsent(page.energy(), what);
                }
                if (page.tool() != null) {
                    places.computeIfAbsent("what it needs", kind -> new LinkedHashMap<>()).putIfAbsent(page.tool().icon(), what);
                }
            }
        });
        places.forEach((kind, found) -> {
            if (found.size() != 1) {
                walk.wrong(kind, kind + " stands in " + found.size() + " places: " + found);
            }
        });
        helper.assertTrue(pages.size() > 60 && places.size() == 3, "pages to measure, only " + pages.size() + " with " + places.keySet());
        walk.report(helper, pages.size() + " recipe pages on the grid");
    }

    /** One page of every recipe, at the size it opens with, and of everything a machine eats. */
    private static Map<String, RecipePage> pages(GameTestHelper helper) {
        Map<String, RecipePage> pages = new LinkedHashMap<>();
        MultiblockPlan crude = MultiblockPlan.of(ModBlocks.CRUDE_BLAST_FURNACE.get());
        MultiblockPlan electric = MultiblockPlan.of(ModBlocks.ELECTRIC_BLAST_FURNACE.get());
        MultiblockPlan crusher = MultiblockPlan.of(ModBlocks.RESONANCE_CRUSHER.get());
        for (RecipeHolder<?> holder : helper.getLevel().getRecipeManager().getRecipes()) {
            String what = holder.id().toString();
            if (holder.value() instanceof ChemicalRecipe chemical) {
                pages.put(what, RecipePage.of(chemical, MultiblockPlan.of(ModBlocks.plant(chemical.kind()))));
            } else if (holder.value() instanceof BlastSmeltingRecipe blast) {
                pages.put(what, RecipePage.of(blast, crude, electric));
            } else if (holder.value() instanceof CrushingRecipe crushing) {
                pages.put(what, RecipePage.of(crushing, MultiblockPlan.of(ModBlocks.RESONANCE_CRUSHER.get())));
            }
        }
        List.of(Worth.photovore(), Worth.combustor(helper.getLevel().registryAccess()), Worth.blastFuel(), Worth.brine())
                .forEach(worths -> worths.forEach(worth -> pages.put(ActualGenerators.MODID + ": what " + worth.name() + " is worth", worth.page())));
        return pages;
    }

    private static void grid(Walk walk, String what, RecipePage page) {
        MachineLayout.Box arrow = page.arrow();
        int middle = 2 * arrow.y() + arrow.height();
        for (boolean output : new boolean[] {false, true}) {
            // How far each thing on this side is from the arrow, whichever side it is.
            List<MachineLayout.Box> slots = page.cells().stream().filter(cell -> cell.output() == output && !cell.fluid()).map(RecipePage.Cell::frame).toList();
            List<Integer> columns = slots.stream().map(slot -> away(arrow, slot, output)).distinct().sorted().toList();
            for (int index = 0; index < columns.size(); index++) {
                if (columns.get(index) != 13 + index * 18) {
                    walk.wrong("columns", what + ": slots stand " + columns + " from the arrow, not at 13 and every 18 from there");
                }
            }
            if (!slots.isEmpty()) {
                int top = slots.stream().mapToInt(MachineLayout.Box::y).min().orElseThrow();
                int bottom = slots.stream().mapToInt(slot -> slot.y() + slot.height()).max().orElseThrow();
                if (Math.abs(top + bottom - middle) > 1) {
                    walk.wrong("middle", what + ": slots from " + top + " to " + bottom + " are not on the arrow's middle line, " + middle / 2.0);
                }
                int rows = (bottom - top) / 18;
                if (rows > 3 || slots.stream().anyMatch(slot -> (slot.y() - top) % 18 != 0) || columns.size() != (slots.size() + 2) / 3) {
                    walk.wrong("rows", what + ": " + slots.size() + " slots stand in " + columns.size() + " columns and " + rows + " rows: " + slots);
                }
            }
            int beyond = columns.isEmpty() ? 13 : columns.getLast() + 20;
            List<RecipePage.Cell> gauges = page.cells().stream().filter(cell -> cell.output() == output && cell.fluid()).toList();
            for (RecipePage.Cell gauge : gauges) {
                MachineLayout.Box amount = gauge.label().box();
                if (Math.abs(2 * amount.x() + amount.width() - 2 * gauge.frame().x() - gauge.frame().width()) > 1) {
                    walk.wrong("an amount", what + ": " + amount + " is not centred under " + gauge.frame());
                }
            }
            int nearest = gauges.stream().mapToInt(gauge -> away(arrow, gauge.frame(), output)).min().orElse(beyond);
            if (nearest != beyond) {
                walk.wrong("a gauge", what + ": the first gauge stands " + nearest + " from the arrow and not " + beyond);
            }
        }
        if (page.tool() != null && page.tool().icon().x() != arrow.x()) {
            walk.wrong("a need", what + ": " + page.tool().icon() + " is not right under " + arrow);
        }
        // The amounts of the fluids and the words of what it needs are read as one line.
        List<Integer> under = Stream.concat(page.cells().stream().filter(RecipePage.Cell::fluid).map(cell -> cell.label().box()),
                        page.lines().stream().map(PadWindowText.Line::box).filter(box -> page.tool() != null && box.y() >= page.tool().icon().y()
                                && box.y() < page.tool().icon().y() + page.tool().icon().height()))
                .map(MachineLayout.Box::y).distinct().toList();
        if (under.size() > 1) {
            walk.wrong("the line under the gauges", what + ": what stands under the gauges starts at " + under);
        }
    }

    private static int away(MachineLayout.Box arrow, MachineLayout.Box box, boolean output) {
        return output ? box.x() - arrow.x() - arrow.width() : arrow.x() - box.x() - box.width();
    }

    /**
     * A pack that took the Electric Blast Furnace out: the Crude Blast Furnace's page shows what
     * that furnace makes and nothing hotter.
     */
    @GameTest(template = EMPTY)
    public static void aFurnaceRecipeIsShownOnlyOnAFurnaceThatRunsIt(GameTestHelper helper) {
        MultiblockPlan crude = MultiblockPlan.of(ModBlocks.CRUDE_BLAST_FURNACE.get());
        List<String> wrong = new ArrayList<>();
        int hotter = 0;
        for (RecipeHolder<BlastSmeltingRecipe> holder : helper.getLevel().getRecipeManager().getAllRecipesFor(ModRecipes.BLAST_SMELTING.get())) {
            boolean runs = holder.value().runsAt(CrudeBlastFurnaceBlockEntity.heat());
            hotter += runs ? 0 : 1;
            if (RecipePage.byHand(holder.value(), crude) != runs || RecipePage.hasAPage(holder.value(), crude, null) != runs) {
                wrong.add(holder.id().toString());
            }
        }
        helper.assertTrue(hotter > 0, "furnace recipes too hot for the crude furnace");
        helper.assertTrue(wrong.isEmpty(), wrong.size() + " recipes stand on a page of the Crude Blast Furnace, which does not run them: " + String.join(", ", wrong));
        helper.succeed();
    }

    /**
     * A pack can make a wall out of more kinds of things than the page has slots for: the
     * heading over them says how many it does not show, and nothing where it shows them all.
     */
    @GameTest(template = EMPTY)
    public static void aBillLongerThanThePageSaysHowManyItLeavesOut(GameTestHelper helper) {
        Walk walk = new Walk();
        for (int blocks : new int[]{1, 4, 5, 12}) {
            for (int materials : new int[]{0, 1, 15, 16, 17, 24, 25, 140}) {
                List<CalculatorPage.Slot> slots = new ArrayList<>();
                List<PadWindowText.Line> lines = new ArrayList<>();
                CalculatorPage.bill(things(blocks), things(materials), slots, lines);
                String what = blocks + " blocks of " + materials + " things";
                walk.lines(what, lines, lines.stream().map(PadWindowText.Line::box).toList());
                int leftOut = blocks + materials - slots.size();
                Component said = lines.getFirst().forms().getFirst().apply(Component.empty());
                int says = said.getContents() instanceof TranslatableContents text && text.getArgs().length == 1 ? Integer.parseInt(text.getArgs()[0].toString()) : 0;
                if (says != leftOut || slots.size() > CalculatorPage.MOST_SLOTS) {
                    walk.wrong("left out", what + ": " + leftOut + " have no slot and the heading says " + says);
                }
            }
        }
        walk.report(helper, "32 bills");
    }

    /**
     * The same of what a recipe takes and gives a minute: with four of them the brine of the two grown crystals was left out
     * and nothing said so. Every row of up to nine things and fluids, three numbers large, and every shipped recipe in
     * {@link #everyCalculatorPageFitsInEveryState}.
     */
    @GameTest(template = EMPTY)
    public static void aRowOfIngredientsLongerThanThePageSaysHowManyItLeavesOut(GameTestHelper helper) {
        Walk walk = new Walk();
        int rows = 0;
        for (boolean made : new boolean[]{false, true}) {
            for (int items = 0; items <= 5; items++) {
                for (int fluids = 0; fluids <= 4; fluids++) {
                    List<MultiblockPlan.Stream> streams = new ArrayList<>();
                    for (int index = 0; index < items + fluids; index++) {
                        streams.add(index < items ? new MultiblockPlan.Stream(List.of(new ItemStack(Items.QUARTZ)), List.of(), made)
                                : new MultiblockPlan.Stream(List.of(), List.of(new FluidStack(Fluids.WATER, 20)), made));
                    }
                    for (int rate : new int[]{2, 60, 1152, 120_960}) {
                        List<CalculatorPage.Slot> slots = new ArrayList<>();
                        List<PadWindowText.Line> lines = new ArrayList<>();
                        CalculatorPage.streams(streams, stream -> rate, made, 74, slots, lines);
                        String what = items + " things and " + fluids + " fluids at " + rate;
                        List<MachineLayout.Box> boxes = new ArrayList<>(lines.stream().map(PadWindowText.Line::box).toList());
                        slots.forEach(slot -> {
                            boxes.add(slot.frame());
                            boxes.add(slot.label().box());
                            lines.add(slot.label());
                        });
                        walk.boxes(what, boxes, CalculatorPage.WIDTH, CalculatorPage.HEIGHT);
                        walk.lines(what, lines, boxes);
                        walk.leftOut(what, streams.size(), slots.size(), lines, made);
                        if (items + fluids <= 3 && slots.size() < items + fluids || rate < 10_000 && fluids <= 1 && items <= 3 && slots.size() < items + fluids) {
                            walk.wrong("room", what + ": only " + slots.size() + " of them have a slot");
                        }
                        rows++;
                    }
                }
            }
        }
        walk.report(helper, rows + " rows of ingredients and products");
    }

    private static List<RawBill.Material> things(int count) {
        return BuiltInRegistries.ITEM.stream().skip(1).limit(count)
                .map(item -> new RawBill.Material(List.of(new ItemStack(item)), 64)).toList();
    }

    /**
     * Every multiblock's calculator in every state a player can bring it to by its steppers one
     * at a time (each at every stop with the others at their lowest and at their highest), every
     * recipe at both ends, both tabs: every line in its box in every shipped language, nothing
     * over anything, no more slots than the viewer has made, every block and every material of
     * the box in a slot, a button exactly where a press does something, and a press of it changes
     * the page and its opposite brings the page back.
     */
    @GameTest(template = EMPTY, timeoutTicks = 400)
    public static void everyCalculatorPageFitsInEveryState(GameTestHelper helper) {
        Walk walk = new Walk();
        int[] pages = {0};
        List<Calculator> all = Calculator.all(helper.getLevel().getRecipeManager(), helper.getLevel().registryAccess());
        for (Calculator calculator : all) {
            String name = BuiltInRegistries.BLOCK.getKey(calculator.block()).getPath();
            List<int[]> steppers = new ArrayList<>();
            for (int index = 0; index < calculator.plan().sliders().length; index++) {
                steppers.add(new int[] {Act.SIZE.ordinal(), index});
            }
            if (calculator.plan().hasCoils()) {
                steppers.add(new int[] {Act.COIL.ordinal(), 0});
            }
            if (calculator.plan().hasRings()) {
                steppers.add(new int[] {Act.RING.ordinal(), 0});
            }
            for (UpgradeType type : calculator.plan().upgradesTaken()) {
                steppers.add(new int[] {Act.UPGRADE.ordinal(), type.ordinal()});
            }
            for (int end : new int[] {-1, 1}) {
                steppers.forEach(stepper -> toTheEnd(calculator, stepper, end));
                for (int choice = 0; choice < Math.max(1, calculator.choices().size()); choice++) {
                    pages[0] += tabs(walk, name + ", choice " + choice, calculator);
                    if (calculator.can(Act.CHOICE, 0, 1)) {
                        calculator.press(Act.CHOICE, 0, 1);
                        // A recipe hotter than the coils brings its own: back to the end this walk is at.
                        steppers.forEach(stepper -> toTheEnd(calculator, stepper, end));
                    }
                }
                for (int[] stepper : steppers) {
                    toTheEnd(calculator, stepper, -1);
                    Act act = Act.values()[stepper[0]];
                    while (true) {
                        pages[0] += tabs(walk, name + ", " + act + " " + stepper[1], calculator);
                        if (!calculator.can(act, stepper[1], 1)) {
                            break;
                        }
                        calculator.press(act, stepper[1], 1);
                    }
                    toTheEnd(calculator, stepper, end);
                }
            }
            // A goal past the largest box: the page then says how many.
            calculator.reach(calculator.rate() * 9_998 * 1000);
            pages[0] += tabs(walk, name + ", past the largest", calculator);
        }
        helper.assertTrue(all.size() >= 7 && pages[0] > 400, "calculators and their pages, only " + all.size() + " and " + pages[0]);
        walk.report(helper, pages[0] + " calculator pages");
    }

    private static void toTheEnd(Calculator calculator, int[] stepper, int way) {
        Act act = Act.values()[stepper[0]];
        while (calculator.can(act, stepper[1], way)) {
            calculator.press(act, stepper[1], way);
        }
    }

    private static int tabs(Walk walk, String what, Calculator calculator) {
        for (Tab tab : Tab.values()) {
            if (calculator.tab() != tab) {
                calculator.press(Act.TAB, tab.ordinal(), 1);
            }
            CalculatorPage page = calculator.page();
            walk.boxes(what + ", " + tab, page.boxes(), CalculatorPage.WIDTH, CalculatorPage.HEIGHT);
            walk.lines(what + ", " + tab, page.text(), page.boxes());
            page.slots().forEach(slot -> walk.rates(what + ", " + tab, slot));
            if (page.slots().size() > CalculatorPage.MOST_SLOTS) {
                walk.wrong("slots", what + ": " + page.slots().size() + " slots and the viewer makes " + CalculatorPage.MOST_SLOTS);
            }
            if (tab == Tab.OUTPUT && calculator.choice() != null && calculator.plan().runs(calculator.choice())) {
                for (boolean made : new boolean[]{false, true}) {
                    int streams = (int) calculator.choice().streams().stream().filter(stream -> stream.made() == made).count();
                    int slots = (int) page.slots().stream().filter(slot -> slot.frame().name().startsWith(made ? "product " : "ingredient ")).count();
                    walk.leftOut(what, streams, slots, page.text(), made);
                }
            }
            if (tab == Tab.BLOCKS) {
                int wanted = calculator.plan().blocks().size() + calculator.materials().size();
                int leftOut = wanted - page.slots().size();
                // One more than there is room for is named by the last slot; whoever adds a second one finds it a place.
                boolean named = leftOut == 1 && page.slots().getLast().exact().getString().contains(
                        calculator.materials().getLast().anyOf().getFirst().getHoverName().getString());
                if (leftOut != 0 && !named) {
                    walk.wrong("parts", what + ": " + page.slots().size() + " slots for " + calculator.plan().blocks().size() + " blocks and "
                            + calculator.materials().size() + " materials");
                }
            }
            buttons(walk, what + ", " + tab, calculator);
        }
        return Tab.values().length;
    }

    private static void buttons(Walk walk, String what, Calculator calculator) {
        CalculatorPage page = calculator.page();
        String before = written(page);
        for (CalculatorPage.Button button : page.buttons()) {
            if ((button.line() == null) == (button.picture() == null)) {
                walk.wrong("bare button", what + ": " + button.box().name() + " wears no word and no picture, or both");
            } else if (button.picture() != null) {
                walk.sign(what, button.box(), button.picture());
            }
            if (CalculatorPage.hints(calculator, button).isEmpty()) {
                walk.wrong("unsaid button", what + ": the mouse on " + button.box().name() + " is told nothing");
            }
            for (Component hint : CalculatorPage.hints(calculator, button)) {
                for (Map.Entry<String, Map<String, String>> language : MachineWindowText.languages().entrySet()) {
                    if (!(hint.getContents() instanceof TranslatableContents said) || !language.getValue().containsKey(said.getKey())) {
                        walk.wrong("unsaid button", what + ": the hint on " + button.box().name() + " has no words in " + language.getKey());
                    }
                }
            }
            if (button.act() == Act.RATE || button.act() == Act.TAB) {
                continue;
            }
            if (!calculator.can(button.act(), button.index(), button.by())) {
                walk.wrong("dead button", what + ": " + button.box().name() + " is there and does nothing");
                continue;
            }
            MultiblockPlan was = calculator.plan().copy();
            calculator.press(button.act(), button.index(), button.by());
            if (written(calculator.page()).equals(before)) {
                walk.wrong("silent button", what + ": " + button.box().name() + " changes nothing on the page");
            }
            calculator.press(button.act(), button.index(), -button.by());
            // A recipe that brought its coils leaves them in: the coil is a setting of its own.
            while (calculator.plan().hasCoils() && calculator.plan().coil() != was.coil()) {
                calculator.press(Act.COIL, 0, calculator.plan().coil().heat() > was.coil().heat() ? -1 : 1);
            }
            // And one that brought the ring its beam needs leaves the ring.
            while (calculator.plan().hasBeam() && calculator.plan().size(Extent.WIDTH) != was.size(Extent.WIDTH)) {
                calculator.press(Act.SIZE, 0, calculator.plan().size(Extent.WIDTH) > was.size(Extent.WIDTH) ? -1 : 1);
            }
            if (!written(calculator.page()).equals(before)) {
                walk.wrong("one way button", what + ": " + button.box().name() + " and its opposite do not bring the page back");
            }
        }
    }

    /** Everything a page says and shows, as one string. */
    private static String written(CalculatorPage page) {
        StringBuilder all = new StringBuilder();
        page.text().forEach(line -> all.append(line.box()).append(line.fit(text -> 0).getString()).append('|'));
        page.slots().forEach(slot -> all.append(slot.items().stream().map(ItemStack::toString).toList()).append(slot.exact().getString()).append('|'));
        return all.toString();
    }

    /** What a walk over pages finds wrong, once a kind of it. */
    private static final class Walk {
        private final Map<String, String> failures = new TreeMap<>();
        private final int[] measured = {0};
        private static final Pattern NUMBER = Pattern.compile("([0-9.,]+)([kMG]?) ?(m?B|)");

        void wrong(String kind, String what) {
            failures.putIfAbsent(kind, what);
        }

        void recipe(String what, RecipePage page, int height, MultiblockPlan.Choice choice) {
            page(what, page, height);
            amounts(what, page, choice.streams().stream().map(MultiblockPlan.Stream::amount).toList());
            if (page.strip() == null) {
                wrong("strip", what + ": a multiblock's page has no strip");
                return;
            }
            for (RecipePage.Step step : page.strip().steps()) {
                sign(what, step.box(), step.picture());
            }
        }

        /** What has no slot is counted on the page. */
        void leftOut(String what, int streams, int slots, List<PadWindowText.Line> lines, boolean made) {
            String name = made ? CalculatorPage.LEFT_OUT_PRODUCTS : CalculatorPage.LEFT_OUT_INGREDIENTS;
            int said = lines.stream().filter(line -> line.box().name().equals(name))
                    .mapToInt(line -> Integer.parseInt(line.forms().getFirst().apply(Component.empty()).getString().substring(1))).sum();
            if (slots + said != streams) {
                wrong((made ? "products" : "ingredients") + " left out", what + ": " + streams + ", of which " + slots + " have a slot and "
                        + said + " are counted besides");
            }
        }

        /** Where a vein lies is said with its word, as in "Dimension: Nether", of one or of several. */
        void dimensions(String what, RecipePage page, int count) {
            String word = count == 1 ? "Dimension: " : "Dimensions: ";
            String said = String.join("|", page.lines().stream().map(line -> line.fit(text -> 0).getString()).toList());
            if (!said.contains(word) || page.tool() == null || !page.tool().need().getString().startsWith(word)
                    || page.tool().need().getString().split(",").length != count) {
                wrong("dimension", what + ": the page of a vein in " + count + " dimensions says \"" + said + "\" and the mouse on its pipe \""
                        + (page.tool() == null ? "" : page.tool().need().getString()) + '"');
            }
        }

        /** A sign on a key stands in its middle, by its pixels. */
        void sign(String what, MachineLayout.Box key, Icons.Icon picture) {
            String off = MachineFrameworkTests.offCentre(key, picture);
            if (off != null) {
                wrong("a sign off the middle", what + ": " + off);
            }
        }

        void page(String what, RecipePage page, int height) {
            if (page.width() != RecipePage.WIDTH || page.height() != height) {
                wrong("size", what + ": the page is " + page.width() + "x" + page.height() + " and the viewer is told "
                        + RecipePage.WIDTH + "x" + height);
            }
            boxes(what, page.boxes(), page.width(), page.height());
            lines(what, page.text(), page.boxes());
            for (RecipePage.Cell cell : page.cells()) {
                if (cell.fluid() && (cell.label() == null || cell.label().fit(text -> 0).getString().isEmpty())) {
                    wrong("a fluid's amount", what + ": a fluid says no amount");
                }
            }
        }

        /** The cells carry the recipe's own amounts, in its order. */
        void amounts(String what, RecipePage page, List<Integer> recipe) {
            List<Integer> shown = page.cells().stream().map(RecipePage.Cell::amount).toList();
            if (!shown.equals(recipe)) {
                wrong("amounts", what + ": the page says " + shown + " and the recipe " + recipe);
            }
        }

        /** Every shorter way a slot's number is written is still that number, to a tenth: no "1B" for 810 mB. */
        void rates(String what, CalculatorPage.Slot slot) {
            if (slot.label().box().width() == 0 || !(slot.exact().getContents() instanceof TranslatableContents exact)) {
                return;
            }
            double whole = number(exact.getArgs()[0].toString());
            for (var form : slot.label().forms()) {
                String written = form.apply(Component.empty()).getString();
                if (written.isEmpty() ? whole != 1 : Math.abs(number(written) - whole) > whole / 10) {
                    wrong("a number", what + ": " + slot.frame().name() + " may read \"" + written + "\" and is " + exact.getArgs()[0]);
                }
            }
        }

        /** "1,234", "12.5k", "810 mB", "28k B" as a number, fluids in millibuckets. */
        private static double number(String written) {
            Matcher parts = NUMBER.matcher(written);
            if (!parts.matches()) {
                throw new GameTestAssertException("no number the test can read: " + written);
            }
            double unit = switch (parts.group(2)) {
                case "k" -> 1e3;
                case "M" -> 1e6;
                case "G", "B" -> 1e9;
                default -> 1;
            };
            return Double.parseDouble(parts.group(1).replace(",", "")) * unit * (parts.group(3).equals("B") ? 1000 : 1);
        }

        void boxes(String what, List<MachineLayout.Box> boxes, int width, int height) {
            for (int first = 0; first < boxes.size(); first++) {
                MachineLayout.Box box = boxes.get(first);
                if (!box.fitsInWindow(width, height)) {
                    wrong(box.name() + " leaves", what + ": " + box + " leaves the page");
                }
                for (int second = first + 1; second < boxes.size(); second++) {
                    if (box.overlaps(boxes.get(second))) {
                        wrong(box.name() + " over " + boxes.get(second).name(), what + ": " + box + " stands in " + boxes.get(second));
                    }
                }
            }
        }

        /** Every line as it is written, in every shipped language, in a box of the page. */
        void lines(String what, List<PadWindowText.Line> lines, List<MachineLayout.Box> boxes) {
            List<MachineLayout.Box> places = new ArrayList<>(boxes);
            // A count sits on its slot and hangs over its edge: its own box is its place.
            lines.forEach(line -> places.add(line.box()));
            for (Map.Entry<String, Map<String, String>> language : MachineWindowText.languages().entrySet()) {
                PadWindowTests.LineCheck check = new PadWindowTests.LineCheck(language.getKey(), language.getValue(), places, failures, measured);
                for (PadWindowText.Line line : lines) {
                    if (line.box().width() > 0) {
                        check.fitsAsWritten(line.box().name() + " (" + what.replaceAll(",.*", "") + ")", line);
                    }
                }
            }
        }

        void report(GameTestHelper helper, String over) {
            ActualGenerators.LOGGER.info("[recipe pages] {}, {} lines measured", over, measured[0]);
            if (!failures.isEmpty()) {
                List<String> found = List.copyOf(failures.values());
                found.forEach(failure -> ActualGenerators.LOGGER.info("[recipe pages] wrong: {}", failure));
                helper.fail(found.size() + " kinds of wrong on " + over + ": " + String.join("; ", found.subList(0, Math.min(12, found.size()))));
            }
            helper.succeed();
        }
    }
}
