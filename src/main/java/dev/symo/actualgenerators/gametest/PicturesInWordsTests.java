package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.menu.Icons;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * A text that sends somebody to a button by its picture. The redstone button wore a torch and the Build tab a hammer until the
 * pictures were drawn anew; the texts went on naming both, so the help beside a machine that stands still named a button nobody finds.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public class PicturesInWordsTests {
    private static final Pattern ENGLISH = Pattern.compile("(?:button|tab|one) with the (?!most\\b)([a-z]+)\\b(?!')");
    private static final Pattern GERMAN = Pattern.compile("(?:Knopf|Reiter) mit (?:dem|der|den) (\\p{L}+)");
    /** Every line that names JEI. */
    private static final Set<String> NAME_JEI = Set.of("gui.actualgenerators.filter.add.hint.jei", "gui.actualgenerators.filter.entry.new.item.three");
    /** What the pictures are called in the German texts; one that is new there is added here, and its English word is looked up. */
    private static final Map<String, String> IN_ENGLISH = Map.of("Hebel", "lever", "Blöcken", "blocks", "zwei", "two", "Flamme", "flame");

    /** Every picture a text or the guide names is one a button wears. */
    @GameTest(template = "empty")
    public static void aTextNamesAPictureThatIsDrawn(GameTestHelper helper) {
        Set<String> drawn = drawn();
        List<String> wrong = new ArrayList<>();
        int named = 0;
        Map<String, Map<String, String>> languages = MachineWindowText.languages();
        for (Map.Entry<String, String> line : languages.get("en_us").entrySet()) {
            named += look(line.getKey(), ENGLISH, line.getValue(), Map.of(), drawn, wrong);
        }
        for (Map.Entry<String, String> line : languages.get("de_de").entrySet()) {
            named += look(line.getKey() + " (German)", GERMAN, line.getValue(), IN_ENGLISH, drawn, wrong);
        }
        for (Map.Entry<String, String> page : guide().entrySet()) {
            named += look(page.getKey(), ENGLISH, page.getValue(), Map.of(), drawn, wrong);
        }
        helper.assertValueEqual(wrong, List.of(), "texts that name a picture no button wears");
        helper.assertTrue(named >= 8, "only " + named + " texts name a picture: this looks at nothing");
        helper.succeed();
    }

    /**
     * JEI is another mod, and a text that sends somebody to it is shown only where it is installed ({@code RecipeViewer.isThere}). The
     * window of a Filter told everybody to drag from it. A new line that names it is shown behind that question, and added here.
     */
    @GameTest(template = "empty")
    public static void onlyWhatIsAskedForItNamesTheRecipeViewer(GameTestHelper helper) {
        for (Map.Entry<String, Map<String, String>> language : MachineWindowText.languages().entrySet()) {
            Set<String> named = new TreeSet<>();
            language.getValue().forEach((key, text) -> {
                if (text.contains("JEI")) {
                    named.add(key);
                }
            });
            helper.assertValueEqual(named, new TreeSet<>(NAME_JEI), "lines of " + language.getKey() + " that name JEI");
        }
        helper.succeed();
    }

    private static int look(String where, Pattern pattern, String text, Map<String, String> words, Set<String> drawn, List<String> wrong) {
        int named = 0;
        for (Matcher found = pattern.matcher(text.replaceAll("\\s+", " ")); found.find(); named++) {
            String picture = words.getOrDefault(found.group(1), found.group(1));
            if (!drawn.contains(picture)) {
                wrong.add(where + ": \"" + found.group() + "\"");
            }
        }
        return named;
    }

    /** Every word the pictures are described with where they are drawn. */
    private static Set<String> drawn() {
        Set<String> words = new HashSet<>();
        for (Field field : Icons.class.getDeclaredFields()) {
            if (field.getType() == Icons.Icon.class) {
                try {
                    field.setAccessible(true);
                    words.addAll(Arrays.asList(((Icons.Icon) field.get(null)).name().split(" ")));
                } catch (IllegalAccessException e) {
                    throw new GameTestAssertException("cannot read the picture " + field.getName());
                }
            }
        }
        return words;
    }

    /** Every page by its whole path: two pages of one name are two pages, and which of them is met last is the disk's choice. */
    private static Map<String, String> guide() {
        Path pages = ModList.get().getModFileById(ActualGenerators.MODID).getFile()
                .findResource("assets", ActualGenerators.MODID, "guides", ActualGenerators.MODID, "guide");
        Map<String, String> texts = new TreeMap<>();
        try (Stream<Path> files = Files.walk(pages)) {
            for (Path file : files.filter(path -> path.toString().endsWith(".md")).toList()) {
                texts.put("the guide's " + pages.relativize(file), Files.readString(file));
            }
        } catch (IOException e) {
            throw new GameTestAssertException("the guide cannot be read: " + e.getMessage());
        }
        return texts;
    }
}
