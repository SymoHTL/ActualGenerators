package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.compat.guideme.ItemSections;
import dev.symo.actualgenerators.guide.ConfigSum;
import dev.symo.actualgenerators.guide.GuideStatus;
import dev.symo.actualgenerators.machine.Halt;
import dev.symo.actualgenerators.machine.multiblock.MultiblockPlan;
import dev.symo.actualgenerators.recipe.ChemicalRecipe;
import dev.symo.actualgenerators.recipe.LotRecipe;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModRecipes;
import guideme.PageAnchor;
import guideme.compiler.PageCompiler;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * What the guide's own tags ask the game for is there: GuideME reads them only in a client, and one it
 * cannot answer is a red line in the page. That a page is written as GuideME reads it is {@code checkTheGuidePagesParse}.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class GuideTests {
    private static final Pattern TAG = Pattern.compile("<([A-Z][A-Za-z]*)\\b([^>]*)>");
    private static final Pattern ATTRIBUTE = Pattern.compile("\\b([A-Za-z]+)=\"([^\"]*)\"");
    /** The recipes GuideME has a picture for. */
    private static final Set<RecipeType<?>> SHOWN = Set.of(RecipeType.CRAFTING, RecipeType.SMELTING, RecipeType.BLASTING, RecipeType.SMITHING);

    private GuideTests() {
    }

    /** Every number of the guide is a sum over the server's config that comes out. */
    @GameTest(template = "empty")
    public static void everySumOfTheGuideComesOut(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        int sums = 0;
        for (Tag tag : tags("Number", "Fact")) {
            if (!tag.has("of")) {
                if (!tag.name().equals("Fact") || tag.get("text").isEmpty()) {
                    wrong.add(tag + " says nothing");
                }
                continue;
            }
            for (String end : List.of("of", "to")) {
                if (tag.has(end)) {
                    sums++;
                    try {
                        if (!Double.isFinite(ConfigSum.of(tag.get(end)))) {
                            wrong.add(tag + " comes to " + ConfigSum.of(tag.get(end)));
                        }
                    } catch (IllegalArgumentException e) {
                        wrong.add(tag.page() + ": " + e.getMessage());
                    }
                }
            }
        }
        helper.assertValueEqual(wrong, List.of(), "numbers of the guide that do not come out");
        helper.assertTrue(sums >= 300, "only " + sums + " sums were read: this looks at nothing");
        helper.succeed();
    }

    /** The pages for pack makers are read on GitHub too, which shows what stands inside a number's tag: what the config has unless somebody changed it. */
    @GameTest(template = "empty")
    public static void thePackMakersNumbersAreTheConfigsDefaults(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        int numbers = 0;
        for (Map.Entry<String, String> page : files("pack-makers", ".md").entrySet()) {
            for (Tag tag : tags(page.getKey(), page.getValue(), Set.of("Number"))) {
                numbers++;
                String is = ConfigSum.written(ConfigSum.of(tag.get("of")), tag.get("unit"));
                if (!page.getValue().contains("of=\"" + tag.get("of") + "\" unit=\"" + tag.get("unit") + "\">" + is + "</Number>")) {
                    wrong.add(tag + " is " + is);
                }
            }
        }
        helper.assertValueEqual(wrong, List.of(), "numbers a pack maker reads that are not the config's");
        helper.assertTrue(numbers >= 10, "only " + numbers + " numbers were read: this looks at nothing");
        helper.succeed();
    }

    /** The page for pack makers names every machine in the row of the energy tier it is shipped with, and in no other. */
    @GameTest(template = "empty")
    public static void everyMachineStandsInTheRowOfItsEnergyTier(GameTestHelper helper) {
        Map<String, String> english = MachineWindowText.languages().get("en_us");
        Map<String, Integer> tiers = EnergyBalanceTests.shippedTiers();
        Map<Integer, Set<String>> wanted = new TreeMap<>();
        Map<Integer, Set<String>> told = new TreeMap<>();
        tiers.forEach((id, tier) -> wanted.computeIfAbsent(tier, row -> new TreeSet<>()).add(english.get("block.actualgenerators." + id)));
        for (int tier : wanted.keySet()) {
            String row = page("pack-makers/config.md").lines().filter(line -> line.startsWith("| " + tier + " |")).findFirst()
                    .orElseThrow(() -> new GameTestAssertException("no row for the energy tier " + tier));
            told.put(tier, new TreeSet<>(List.of(row.substring(row.indexOf("</Number> |") + "</Number> |".length(), row.lastIndexOf('|')).trim().split(", "))));
        }
        helper.assertTrue(tiers.size() >= 10, "only " + tiers.size() + " machines have an energy tier: this looks at nothing");
        helper.assertValueEqual(told, wanted, "the machines of each energy tier on the page for pack makers");
        helper.succeed();
    }

    /** What the tap's page says of a plate is what the calculator and the recipe viewer's pages say: its FE, and the ticks a bucket of brine takes. */
    @GameTest(template = "empty")
    public static void theTapsPageSaysWhatTheCalculatorSays(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        int rows = 0;
        for (MultiblockPlan plan : MultiblockPlan.of(ModBlocks.GEOTHERMAL_TAP.get()).sizes()) {
            int side = plan.box().sizeX();
            if (side != plan.box().sizeZ() || !List.of(5, 9, 15).contains(side)) {
                continue;
            }
            rows++;
            MultiblockPlan.Figures figures = plan.figures(MultiblockPlan.brine());
            List<Double> is = List.of((double) figures.fe(), Math.rint(1000.0 * figures.ticks() / figures.lot()));
            List<Double> told = sumsOfRow("generators/geothermal-fissure-tap.md", side + "×" + side);
            if (!told.equals(is)) {
                wrong.add(side + "×" + side + " says " + told + " and is " + is);
            }
        }
        helper.assertValueEqual(rows, 3, "rows of the tap's page that were read");
        helper.assertValueEqual(wrong, List.of(), "plates on the tap's page that are not what the calculator says");
        helper.succeed();
    }

    /** What the sums are made of, and that a wrong one says so. */
    @GameTest(template = "empty")
    public static void aSumIsWorkedOutInTheUsualOrder(GameTestHelper helper) {
        Map<String, Double> sums = Map.of("2 + 3 * 4", 14.0, "(2 + 3) * 4", 20.0, "2 * 3 ^ 2", 18.0, "2 ^ 3 ^ 2", 512.0, "7 - 2 - 1", 4.0,
                "24 / 4 / 2", 3.0, "-2 + 5", 3.0, "floor(7 / 2)", 3.0, "min(4, 3) + max(1, 2)", 5.0);
        sums.forEach((sum, value) -> helper.assertValueEqual(ConfigSum.of(sum), value, sum));
        helper.assertValueEqual(ConfigSum.of("energy_tiers.energyPerTick[6 / 2 - 1] + 1"), ConfigSum.of("energy_tiers.energyPerTick[2]") + 1, "an entry reckoned");
        for (String sum : List.of("", "2 +", "2 3", "(2", "photovore", "photovore.radios", "energy_tiers.energyPerTick", "energy_tiers.energyPerTick[5]",
                "photovore.radius[0]", "round(2)", "1 / 0", "min(2)", "energy_tiers.energyPerTick[]", "energy_tiers.energyPerTick[0 - 1]",
                "energy_tiers.energyPerTick[1 / 2]", "energy_tiers.energyPerTick[2")) {
            try {
                throw new GameTestAssertException("\"" + sum + "\" came to " + ConfigSum.of(sum));
            } catch (IllegalArgumentException expected) {
                helper.assertTrue(expected.getMessage() != null && !expected.getMessage().isBlank(), "\"" + sum + "\" is refused without a word");
            }
        }
        Map<String, String> written = Map.of(ConfigSum.written(36_000, "FE"), "36,000 FE", ConfigSum.written(7.5, "%"), "7.5%",
                ConfigSum.written(0.4, "items/t"), "0.4 items/t", ConfigSum.written(2_140_000_000.0, "FE/t"), "2.14 GFE/t", ConfigSum.written(3, ""), "3",
                ConfigSum.written(ConfigSum.of("speed(1 + 1)"), "c"), "0.103 c");
        written.forEach((is, wanted) -> helper.assertValueEqual(is, wanted, "a number as the guide writes it"));
        helper.succeed();
    }

    /** A speed beside a number of the config is worked out from it: one that is typed there stands still when a server sets another. */
    @GameTest(template = "empty")
    public static void noSpeedBesideANumberOfTheConfigIsTyped(GameTestHelper helper) {
        Pattern typed = Pattern.compile("\\d[.,]\\d+ c \\(<Number");
        List<String> wrong = new ArrayList<>();
        files("", ".md").forEach((page, text) -> {
            if (typed.matcher(text).find()) {
                wrong.add(page);
            }
        });
        helper.assertValueEqual(wrong, List.of(), "speeds typed beside the number they come from");
        helper.succeed();
    }

    /** What a page says under "Troubleshooting" are reasons our machines give, and every reason is explained on some page. */
    @GameTest(template = "empty")
    public static void everyReasonOfTheGuideIsOneAMachineGives(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        Set<Halt> explained = EnumSet.of(Halt.NONE);
        for (Tag tag : tags("Status")) {
            try {
                GuideStatus.of(tag.get("ids")).forEach(status -> {
                    explained.add(status.reason());
                    if ((status.title().getString() + status.help().getString()).contains("%")) {
                        wrong.add(tag.page() + " leaves a gap: " + status.help().getString());
                    }
                });
            } catch (IllegalArgumentException e) {
                wrong.add(tag.page() + ": " + e.getMessage());
            }
        }
        helper.assertValueEqual(wrong, List.of(), "reasons of the guide that no machine gives");
        helper.assertValueEqual(EnumSet.complementOf(EnumSet.copyOf(explained)), EnumSet.noneOf(Halt.class), "reasons no page of the guide explains");
        helper.succeed();
    }

    /** What a box of facts, a multiblock to turn, a list of recipes or a single recipe is asked for is there. */
    @GameTest(template = "empty")
    public static void everyPictureOfTheGuideHasSomethingToShow(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        Set<String> structures = files("structures", ".snbt").keySet().stream().map(name -> name.replaceFirst("(_\\d)?\\.snbt$", ""))
                .collect(Collectors.toSet());
        for (Tag tag : tags("Facts")) {
            if (tag.has("id") && block(tag.get("id")) == Blocks.AIR) {
                wrong.add(tag + " names no block");
            }
        }
        for (Tag tag : tags("Multiblock")) {
            if (!structures.contains("structures/" + tag.get("id"))) {
                wrong.add(tag + " has no structure");
            }
        }
        var all = helper.getLevel().getRecipeManager().getRecipes().stream().map(RecipeHolder::value).toList();
        Set<Item> made = all.stream().filter(recipe -> SHOWN.contains(recipe.getType()))
                .map(recipe -> recipe.getResultItem(helper.getLevel().registryAccess()).getItem()).collect(Collectors.toSet());
        for (Tag tag : tags("RecipeFor")) {
            if (!made.contains(BuiltInRegistries.ITEM.get(id(tag.get("id"))))) {
                wrong.add(tag + " is made by no recipe");
            }
        }
        for (Tag tag : tags("Recipes")) {
            if (all.stream().noneMatch(recipe -> recipe instanceof LotRecipe
                    && id(tag.get("type")).equals(BuiltInRegistries.RECIPE_TYPE.getKey(recipe.getType())))) {
                wrong.add(tag + " lists nothing");
            }
        }
        helper.assertValueEqual(wrong, List.of(), "tags of the guide with nothing behind them");
        helper.succeed();
    }

    /** A multiblock's recipes stand on a page, read from the game and not typed: a typed table went stale once a pack changed one. */
    @GameTest(template = "empty")
    public static void everyKindOfRecipeIsOnAPage(GameTestHelper helper) {
        Set<String> shown = tags("Recipes").stream().map(tag -> tag.get("type")).collect(Collectors.toCollection(TreeSet::new));
        Set<String> ours = new TreeSet<>();
        Arrays.stream(ChemicalRecipe.Kind.values()).map(ChemicalRecipe.Kind::type).forEach(type -> ours.add(nameOf(type)));
        ours.add(nameOf(ModRecipes.BLAST_SMELTING.get()));
        helper.assertValueEqual(shown, ours, "the kinds of recipe the guide lists");
        helper.succeed();
    }

    /**
     * The guide opens for an item at the part of the page that is about it, as GuideME itself reads our pages and asks its index
     * of items. Which part shows which item is {@code checkAnItemOpensItsPartOfThePage}. HAZARD: without GuideME there is no
     * index to ask, and this looks at nothing.
     */
    @GameTest(template = "empty")
    public static void anItemOpensThePartOfThePageThatIsAboutIt(GameTestHelper helper) {
        if (!ModList.get().isLoaded("guideme")) {
            ActualGenerators.LOGGER.warn("anItemOpensThePartOfThePageThatIsAboutIt: NOT RUN, GuideME is not in this run");
            helper.succeed();
            return;
        }
        Opened.check(files("", ".md"));
        helper.succeed();
    }

    private static String nameOf(RecipeType<?> type) {
        return Objects.requireNonNull(BuiltInRegistries.RECIPE_TYPE.getKey(type)).getPath();
    }

    private static Block block(String id) {
        return BuiltInRegistries.BLOCK.get(id(id));
    }

    /** An id as a page writes it: ours has no namespace. */
    private static ResourceLocation id(String id) {
        return id.contains(":") ? ResourceLocation.parse(id) : ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID, id);
    }

    /** A page's text; its name is its place in the guide's folder, such as {@code storage/depot.md}. */
    static String page(String name) {
        String text = files("", ".md").get(name);
        if (text == null) {
            throw new GameTestAssertException("the guide has no page " + name);
        }
        return text;
    }

    /** A page as its reader sees it: each number that comes from the config stands where its tag was, in the marks of the page's language. */
    static String asRead(String page) {
        boolean german = page.startsWith("_de_de/");
        return TAG.matcher(page(page)).replaceAll(found -> {
            if (!found.group(1).equals("Number")) {
                return Matcher.quoteReplacement(found.group());
            }
            Tag tag = tags(page, found.group(), Set.of("Number")).getFirst();
            String written = ConfigSum.written(ConfigSum.of(tag.get("of")), tag.get("unit"));
            return Matcher.quoteReplacement(german ? inGermanMarks(written) : written);
        });
    }

    /** A number in English marks, "1,234.5", as a German page shows it: "1.234,5". */
    static String inGermanMarks(String number) {
        return number.replace(',', '\'').replace('.', ',').replace('\'', '.');
    }

    /** The sums in the row of a page's table that begins with {@code first}. */
    static List<Double> sumsOfRow(String page, String first) {
        String row = page(page).lines().filter(line -> line.startsWith("| " + first + " |")).findFirst()
                .orElseThrow(() -> new GameTestAssertException(page + " has no row " + first));
        return tags(page, row, Set.of("Number")).stream().map(tag -> ConfigSum.of(tag.get("of"))).toList();
    }

    private static List<Tag> tags(String... names) {
        Set<String> wanted = new HashSet<>(List.of(names));
        List<Tag> tags = new ArrayList<>();
        files("", ".md").forEach((page, text) -> tags.addAll(tags(page, text, wanted)));
        if (tags.isEmpty()) {
            throw new GameTestAssertException("no page of the guide has one of " + wanted + ": this looks at nothing");
        }
        return tags;
    }

    private static List<Tag> tags(String page, String text, Set<String> names) {
        return TAG.matcher(text).results().filter(found -> names.contains(found.group(1)))
                .map(found -> new Tag(page, found.group(1), ATTRIBUTE.matcher(found.group(2)).results()
                        .collect(Collectors.toMap(pair -> pair.group(1), pair -> pair.group(2))))).toList();
    }

    private static Map<String, String> files(String folder, String ending) {
        Path guide = ModList.get().getModFileById(ActualGenerators.MODID).getFile()
                .findResource("assets", ActualGenerators.MODID, "guides", ActualGenerators.MODID, "guide");
        Map<String, String> texts = new TreeMap<>();
        try (Stream<Path> files = Files.walk(folder.isEmpty() ? guide : guide.resolve(folder))) {
            for (Path file : files.filter(path -> path.toString().endsWith(ending)).toList()) {
                texts.put(guide.relativize(file).toString().replace('\\', '/'), Files.readString(file));
            }
        } catch (IOException e) {
            throw new GameTestAssertException("the guide cannot be read: " + e.getMessage());
        }
        return texts;
    }

    /** Of its own, since it names GuideME's classes, and a game without GuideME has none of them. */
    private static final class Opened {
        static void check(Map<String, String> pages) {
            ItemSections index = new ItemSections();
            index.rebuild(pages.entrySet().stream().filter(page -> !page.getKey().startsWith("_"))
                    .map(page -> PageCompiler.parse(ActualGenerators.MODID, "en_us", id(page.getKey()), page.getValue())).toList());
            Map<String, PageAnchor> wanted = Map.of(
                    "silicon", new PageAnchor(id("materials/components.md"), "silicon"),
                    "slingshot", new PageAnchor(id("materials/exotic-matter.md"), "slingshot"),
                    "ultimate_fluid_output_hatch", new PageAnchor(id("multiblocks/hatches.md"), "tiers"),
                    "exotic_matter", PageAnchor.page(id("materials/exotic-matter.md")),
                    "photovore", PageAnchor.page(id("generators/photovore.md")));
            wanted.forEach((item, place) -> {
                if (!place.equals(index.get(id(item)))) {
                    throw new GameTestAssertException("the guide opens " + index.get(id(item)) + " for " + item + ", and it is told of at " + place);
                }
            });
        }
    }

    private record Tag(String page, String name, Map<String, String> attributes) {
        boolean has(String attribute) {
            return attributes.containsKey(attribute);
        }

        String get(String attribute) {
            return attributes.getOrDefault(attribute, "");
        }

        @Override
        public String toString() {
            return page + ": <" + name + " " + attributes + ">";
        }
    }
}
