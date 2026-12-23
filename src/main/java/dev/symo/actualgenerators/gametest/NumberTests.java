package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.logistics.AmountExpression;
import dev.symo.actualgenerators.menu.EnergyInjectorMenu;
import dev.symo.actualgenerators.menu.PadWindowText;
import dev.symo.actualgenerators.menu.TeslaArrayMenu;
import dev.symo.actualgenerators.recipe.RecipePage;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.util.FormattedCharSequence;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.OptionalLong;
import java.util.function.DoubleFunction;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Numbers in the marks of the language the game is in: "1,234.5" in English, "1.234,5" in German
 * (Symo, 2026-12-21: "German way: 1.000").
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class NumberTests {
    private static final String EMPTY = "empty";

    private NumberTests() {
    }

    /** What a game set to one of the languages we ship says. A test runs whole within one tick, so nothing else sees it. */
    private static <T> T readIn(String language, Supplier<T> what) {
        Map<String, String> lines = MachineWindowText.languages().get(language);
        if (lines == null) {
            throw new GameTestAssertException("the mod ships no language file " + language);
        }
        Language before = Language.getInstance();
        Language.inject(new Language() {
            @Override
            public String getOrDefault(String key, String otherwise) {
                String said = lines.get(key);
                return said != null ? said : before.getOrDefault(key, otherwise);
            }

            @Override
            public boolean has(String key) {
                return lines.containsKey(key) || before.has(key);
            }

            @Override
            public boolean isDefaultRightToLeft() {
                return false;
            }

            @Override
            public FormattedCharSequence getVisualOrder(FormattedText text) {
                return before.getVisualOrder(text);
            }
        });
        try {
            return what.get();
        } finally {
            Language.inject(before);
        }
    }

    /** Everything that writes a number for a window, by its name. */
    private static Map<String, DoubleFunction<String>> writers() {
        Map<String, DoubleFunction<String>> writers = new LinkedHashMap<>();
        writers.put("grouped", value -> Numbers.grouped(Math.round(value)));
        writers.put("scaled", value -> Numbers.scaled(Math.round(value)));
        writers.put("multiplier", Numbers::multiplier);
        writers.put("decimal", value -> Numbers.decimal(value, 2));
        writers.put("trimmed", value -> Numbers.trimmed(value, 1));
        writers.put("tenths", value -> Numbers.tenths(Math.round(value)));
        writers.put("sent", value -> Numbers.sent(Math.round(value)).getString());
        writers.put("sent with decimals", value -> Numbers.sent(value, 1).getString());
        writers.put("a pad's count", value -> PadWindowText.compact(Math.round(value)));
        writers.put("buckets", value -> PadWindowText.buckets(Math.round(value)));
        writers.put("a rate", PadWindowText::rate);
        writers.put("the array's weather", value -> TeslaArrayMenu.weatherFactor((int) Math.min(value, 1_000_000)));
        writers.put("the injector's upkeep", value -> EnergyInjectorMenu.perTick(Math.round(value)));
        writers.put("a recipe's seconds", value -> RecipePage.seconds((int) Math.min(value, 1_000_000)).getString());
        return writers;
    }

    /** The figures as they are read, in both languages, one of every kind of writing. */
    @GameTest(template = EMPTY)
    public static void aNumberWearsTheMarksOfTheLanguage(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        says(wrong, "1,000", "1.000", () -> Numbers.grouped(1_000));
        says(wrong, "-1,234,567", "-1.234.567", () -> Numbers.grouped(-1_234_567));
        says(wrong, "999", "999", () -> Numbers.grouped(999));
        says(wrong, "3.12T", "3,12T", () -> Numbers.scaled(3_120_000_000_000L));
        says(wrong, "1.5", "1,5", () -> Numbers.multiplier(1.5));
        says(wrong, "1,234.50", "1.234,50", () -> Numbers.decimal(1_234.5, 2));
        says(wrong, "100", "100", () -> Numbers.trimmed(100, 2));
        says(wrong, "1,234,567", "1.234.567", () -> Numbers.sent(1_234_567).getString());
        says(wrong, "34.2M", "34,2M", () -> Numbers.sent(34.2, 1).append("M").getString());
        says(wrong, "1,000.5", "1.000,5", () -> PadWindowText.rate(1_000.5));
        says(wrong, "<0.01", "<0,01", () -> PadWindowText.rate(0.001));
        says(wrong, "8.4M", "8,4M", () -> PadWindowText.compact(8_400_000));
        says(wrong, "1.25B", "1,25B", () -> PadWindowText.buckets(1_250));
        if (!wrong.isEmpty()) {
            helper.fail("numbers in the wrong marks: " + String.join("; ", wrong));
        }
        helper.succeed();
    }

    private static void says(List<String> wrong, String english, String german, Supplier<String> number) {
        String inEnglish = readIn("en_us", number);
        String inGerman = readIn("de_de", number);
        if (!inEnglish.equals(english)) {
            wrong.add("English says " + inEnglish + " for " + english);
        }
        if (!inGerman.equals(german)) {
            wrong.add("German says " + inGerman + " for " + german);
        }
    }

    /**
     * Every writer of numbers says the same figure in both languages with the two marks changed over, and what the
     * pad's boxes show typed back in is the same amount in both.
     */
    @GameTest(template = EMPTY)
    public static void everyWriterOfNumbersSpeaksBothLanguages(GameTestHelper helper) {
        double[] values = {0.004, 0.05, 0.75, 1, 1.5, 2.25, 9.96, 12.5, 30, 99.9, 810, 999, 1_000, 1_250, 1_500, 9_999, 10_000,
                12_345, 157_250, 999_999, 1_000_000, 1_500_000, 8_400_000, 2_147_483_647d, 3_120_000_000_000d};
        List<String> wrong = new ArrayList<>();
        int marked = 0;
        for (Map.Entry<String, DoubleFunction<String>> writer : writers().entrySet()) {
            for (double value : values) {
                String english = readIn("en_us", () -> writer.getValue().apply(value));
                String german = readIn("de_de", () -> writer.getValue().apply(value));
                StringBuilder changed = new StringBuilder();
                for (char c : english.toCharArray()) {
                    changed.append(c == ',' ? '.' : c == '.' ? ',' : c);
                }
                if (!german.equals(changed.toString())) {
                    wrong.add(writer.getKey() + " of " + value + " is " + english + " in English and " + german + " in German");
                }
                if (!german.equals(english)) {
                    marked++;
                }
            }
        }
        for (double value : values) {
            long amount = Math.round(value);
            OptionalLong english = readIn("en_us", () -> AmountExpression.parse(PadWindowText.compact(amount), null));
            OptionalLong german = readIn("de_de", () -> AmountExpression.parse(PadWindowText.compact(amount), null));
            if (amount < 1_000_000_000_000L && (english.isEmpty() || !english.equals(german)
                    || Math.abs(english.getAsLong() - amount) > amount / 20)) {
                wrong.add(amount + " as a box writes it is typed back as " + english + " in English and " + german + " in German");
            }
        }
        helper.assertTrue(marked > 100, "the rig: only " + marked + " of the figures have a mark in them");
        if (!wrong.isEmpty()) {
            helper.fail(wrong.size() + " figures read wrong: " + String.join("; ", wrong.subList(0, Math.min(12, wrong.size()))));
        }
        helper.succeed();
    }

    /** What is typed into a number box is read in the marks of the language it is typed in. */
    @GameTest(template = EMPTY)
    public static void aTypedNumberIsReadInTheMarksOfTheLanguage(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        works(wrong, "1,500", 1_500L, 2L);
        works(wrong, "1.500", 2L, 1_500L);
        works(wrong, "1,234,567", 1_234_567L, null);
        works(wrong, "1.234.567", null, 1_234_567L);
        works(wrong, "1,234.5k", 1_234_500L, null);
        works(wrong, "1.234,5k", null, 1_234_500L);
        // A mark that cannot stand between thousands is a decimal, whichever it is.
        works(wrong, "1.5M", 1_500_000L, 1_500_000L);
        works(wrong, "1,5M", 1_500_000L, 1_500_000L);
        works(wrong, "0.125k", 125L, 125L);
        works(wrong, "0,125k", 125L, 125L);
        works(wrong, "1.000*2", 2L, 2_000L);
        works(wrong, "1,2,3", null, null);
        works(wrong, ",", null, null);
        if (!wrong.isEmpty()) {
            helper.fail("typed numbers read wrong: " + String.join("; ", wrong));
        }
        helper.succeed();
    }

    private static void works(List<String> wrong, String typed, Long inEnglish, Long inGerman) {
        worksIn(wrong, typed, "en_us", inEnglish);
        worksIn(wrong, typed, "de_de", inGerman);
    }

    private static void worksIn(List<String> wrong, String typed, String language, Long wanted) {
        OptionalLong read = readIn(language, () -> AmountExpression.parse(typed, null));
        Long value = read.isPresent() ? read.getAsLong() : null;
        if (!Objects.equals(value, wanted)) {
            wrong.add(typed + " in " + language + " is " + value + ", not " + wanted);
        }
    }

    /** A number written out in a line of a language file has that language's marks: "7.5 s", "7,5 s". */
    @GameTest(template = EMPTY)
    public static void theLanguageFilesWriteTheirNumbersInTheirOwnMarks(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        int numbers = 0;
        for (Map.Entry<String, Map<String, String>> language : MachineWindowText.languages().entrySet()) {
            String thousands = language.getValue().get(Numbers.THOUSANDS);
            String decimal = language.getValue().get(Numbers.DECIMAL);
            Pattern written = Pattern.compile("[1-9]\\d{0,2}(" + Pattern.quote(thousands) + "\\d{3})+("
                    + Pattern.quote(decimal) + "\\d+)?|\\d+" + Pattern.quote(decimal) + "\\d{1,2}");
            for (Map.Entry<String, String> line : language.getValue().entrySet()) {
                Matcher number = Pattern.compile("\\d+([.,]\\d+)+").matcher(line.getValue());
                while (number.find()) {
                    numbers++;
                    if (!written.matcher(number.group()).matches()) {
                        wrong.add(language.getKey() + " " + line.getKey() + " writes " + number.group());
                    }
                }
            }
        }
        helper.assertTrue(numbers > 0, "the rig: no line of any language has a number with a mark in it");
        if (!wrong.isEmpty()) {
            helper.fail(wrong.size() + " numbers in another language's marks: " + String.join("; ", wrong));
        }
        helper.succeed();
    }

    /** A message brings its number for the reader's own client to mark: the same message reads right in both languages. */
    @GameTest(template = EMPTY)
    public static void aMessageIsMarkedByWhoeverReadsIt(GameTestHelper helper) {
        Component message = Component.translatable("message.actualgenerators.crate.holds", "Stone",
                Numbers.sent(12_345), Numbers.sent(131_072));
        helper.assertValueEqual(readIn("en_us", message::getString), "Stone: 12,345 of 131,072", "the line in English");
        helper.assertValueEqual(readIn("de_de", message::getString), "Stone: 12.345 von 131.072", "the same line in German");
        helper.succeed();
    }
}
