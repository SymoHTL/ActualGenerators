package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.logistics.AmountExpression;
import dev.symo.actualgenerators.machine.MachineEnergyStorage;
import dev.symo.actualgenerators.menu.EnergyInjectorMenu;
import dev.symo.actualgenerators.menu.PadWindowText;
import dev.symo.actualgenerators.menu.TeslaArrayMenu;
import dev.symo.actualgenerators.menu.TextWidth;
import dev.symo.actualgenerators.recipe.RecipePage;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.util.FormattedCharSequence;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.jetbrains.annotations.Nullable;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.InvokeDynamicInsnNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.LineNumberNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.OptionalLong;
import java.util.Random;
import java.util.Set;
import java.util.function.DoubleFunction;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Numbers in the marks of the language the game is in: "1,234.5" in English, "1.234,5" in German.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class NumberTests {
    private static final String EMPTY = "empty";

    private NumberTests() {
    }

    /** What a game set to one of the languages we ship says. A test runs whole within one tick, so nothing else sees it. */
    static <T> T readIn(String language, Supplier<T> what) {
        Map<String, String> lines = MachineWindowText.languages().get(language);
        if (lines == null) {
            throw new GameTestAssertException("the mod ships no language file " + language);
        }
        return readWith(lines, what);
    }

    /** The same with the lines of a language of a test's own. */
    private static <T> T readWith(Map<String, String> lines, Supplier<T> what) {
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
        says(wrong, "2.5M", "2,5M", () -> PadWindowText.rate(2_500_000));
        says(wrong, "<0.01", "<0,01", () -> PadWindowText.rate(0.001));
        says(wrong, "8.4M", "8,4M", () -> PadWindowText.compact(8_400_000));
        says(wrong, "1.25B", "1,25B", () -> PadWindowText.buckets(1_250));
        if (!wrong.isEmpty()) {
            helper.fail("numbers in the wrong marks: " + String.join("; ", wrong));
        }
        helper.succeed();
    }

    /** A short number at each step of its writing: never rounded up to an amount that is not there. */
    @GameTest(template = EMPTY)
    public static void aShortNumberIsNeverMoreThanThereIs(GameTestHelper helper) {
        Map<Long, String> written = new LinkedHashMap<>();
        written.put(0L, "0");
        written.put(999L, "999");
        written.put(1_000L, "1.0k");
        written.put(1_299L, "1.2k");
        written.put(9_999L, "9.9k");
        written.put(10_000L, "10k");
        written.put(999_999L, "999k");
        written.put(1_000_000L, "1.0M");
        written.put(1_299_999L, "1.2M");
        written.put(9_999_999L, "9.9M");
        written.put(45_900_000L, "45M");
        written.put(999_999_999L, "999M");
        written.put(3_199_999_999L, "3.1G");
        written.put(Long.MAX_VALUE, "9.2E");
        Map<Long, String> are = new LinkedHashMap<>();
        written.keySet().forEach(count -> are.put(count, readIn("en_us", () -> Numbers.compact(count))));
        helper.assertValueEqual(are, written, "short numbers");
        helper.succeed();
    }

    /** A line that writes its number short is measured at the widest that can get, for every rate an {@code int} holds. */
    @GameTest(template = EMPTY)
    public static void aBriefNumberIsNeverWiderThanItIsMeasuredAt(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        for (long unit = 1; unit <= 1_000_000_000L; unit *= 10) {
            for (int times = 1; times <= 888; times++) {
                String text = new Numbers.Brief(Math.min(Integer.MAX_VALUE, unit * times)).toString();
                if (TextWidth.width(text) > TextWidth.width(Numbers.Brief.WIDEST)) {
                    wrong.add(text);
                }
            }
        }
        helper.assertValueEqual(String.join(", ", wrong), "", "short numbers wider than " + Numbers.Brief.WIDEST);
        helper.assertValueEqual(new Numbers.Brief(810).toString(), "810", "a number below a thousand");
        helper.assertValueEqual(new Numbers.Brief(12_345).toString(), "12k", "a number from a thousand on");
        helper.succeed();
    }

    /** One of several is one percent at the least and ninety-nine at the most, and no wider than two digits. */
    @GameTest(template = EMPTY)
    public static void aPartOfAWholeHasTwoDigitsAtTheMost(GameTestHelper helper) {
        for (int permille = 0; permille <= 1_000; permille++) {
            String text = new Numbers.Part(permille / 10.0).toString();
            helper.assertTrue(!text.equals("0") && TextWidth.width(text) <= TextWidth.width(Numbers.Part.WIDEST), permille + " of a thousand is written " + text);
        }
        helper.assertValueEqual(new Numbers.Part(41.7).toString(), "42", "a part rounded");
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
        // What a window writes is read back, and what a box opens with bears a digit more and a digit less.
        for (long value : new long[]{0, 999, 1_000, 1_500, -1_500, 1_500_000, Integer.MAX_VALUE, Integer.MIN_VALUE, 1_000_000_000_000L}) {
            for (String language : List.of("en_us", "de_de")) {
                worksIn(wrong, readIn(language, () -> Numbers.grouped(value)), language, value);
                String box = readIn(language, () -> Numbers.unmarked(value));
                worksIn(wrong, box, language, value);
                worksIn(wrong, box + "0", language, value * 10);
                if (Math.abs(value) >= 10) {
                    worksIn(wrong, box.substring(0, box.length() - 1), language, value / 10);
                }
            }
        }
        // A translation with marks of its own is read the way it writes.
        for (String mark : List.of("'", "\u202f")) {
            Map<String, String> marks = Map.of(Numbers.THOUSANDS, mark, Numbers.DECIMAL, ",");
            String written = readWith(marks, () -> Numbers.grouped(1_234_567));
            OptionalLong read = readWith(marks, () -> AmountExpression.parse(written, null));
            if (!written.equals("1" + mark + "234" + mark + "567") || read.isEmpty() || read.getAsLong() != 1_234_567) {
                wrong.add(written + " with a thousands mark of its own is " + read);
            }
        }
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

    /** What only a developer runs or reads, and the one place that writes numbers. */
    private static final Set<String> NOT_FOR_PLAYERS = Set.of("gametest", "bench", "datagen", "Numbers.class");
    /** Where a method that gives text gives it to a window, a tooltip or a recipe page. */
    private static final Set<String> DRAWN = Set.of("client", "menu", "recipe", "compat");
    private static final String OWN = "dev/symo/actualgenerators/";
    private static final Pattern A_NUMBER_AMONG = Pattern.compile("\\(.*[IJDFSB].*\\).*");

    /**
     * No line a player reads is handed a bare number, or one turned into text by hand. The game writes an int as it
     * is, so an injector's window said "32000000 of 32000000 FE" in both languages (2026-12-24), and no test of the
     * writers in {@link Numbers} sees a line that goes past them. So this reads the compiled classes, the client's
     * too, which a server cannot load: every int, long, float or double among a line's arguments, in a piece of
     * literal text, in the text a method of a window gives back or in a box for typing has come through
     * {@link Numbers}, however small it is today, and a box for typing opens without marks. HAZARD: a number made text and handed on through a variable or a
     * String of one of our own methods is not seen (looked through by hand on 2026-12-24).
     */
    @GameTest(template = EMPTY)
    public static void noLineIsHandedABareNumber(GameTestHelper helper) {
        List<String> bare = new ArrayList<>();
        int[] lines = new int[1];
        Path root = ModList.get().getModFileById(ActualGenerators.MODID).getFile().findResource(OWN);
        try (Stream<Path> files = Files.walk(root)) {
            for (Path file : files.filter(path -> path.toString().endsWith(".class")).sorted().toList()) {
                String part = root.relativize(file).getName(0).toString();
                if (NOT_FOR_PLAYERS.contains(part)) {
                    continue;
                }
                ClassNode read = new ClassNode();
                new ClassReader(Files.readAllBytes(file)).accept(read, 0);
                for (MethodNode method : read.methods) {
                    bareNumbers(read, method, DRAWN.contains(part), bare, lines);
                }
            }
        } catch (IOException failed) {
            throw new GameTestAssertException("cannot read the mod's classes: " + failed);
        }
        helper.assertTrue(lines[0] > 200, "only " + lines[0] + " lines found in the mod's classes; the scan has lost them");
        helper.assertTrue(bare.isEmpty(), bare.size() + " numbers go into a line past Numbers: " + bare);
        helper.succeed();
    }

    private static void bareNumbers(ClassNode read, MethodNode method, boolean drawn, List<String> bare, int[] lines) {
        boolean givesText = drawn && method.desc.endsWith(")Ljava/lang/String;") && !method.name.equals("toString");
        int line = 0;
        for (AbstractInsnNode step : method.instructions) {
            if (step instanceof LineNumberNode number) {
                line = number.line;
            }
            if (step instanceof MethodInsnNode call && isALine(call)) {
                lines[0]++;
            }
            AbstractInsnNode next = following(step);
            if (step instanceof MethodInsnNode call && call.owner.equals(OWN + "Numbers") && !call.name.equals("unmarked") && fillsABox(next)) {
                bare.add(read.sourceFile + ":" + line + " (a box for typing opens with marks in its number)");
            }
            if (!isANumberLeftBare(step)) {
                continue;
            }
            boolean argument = next != null && next.getOpcode() == Opcodes.AASTORE && isALine(consumer(next));
            boolean text = next instanceof MethodInsnNode call && call.desc.endsWith("Ljava/lang/String;)" + returned(call))
                    && isAComponent(call) && !call.name.startsWith("translatable") && !call.name.equals("tr");
            boolean typed = fillsABox(next);
            boolean given = givesText && next != null && next.getOpcode() == Opcodes.ARETURN;
            if (argument || text || typed || given) {
                bare.add(read.sourceFile + ":" + line);
            }
        }
    }

    private static final String COMPONENT = "net/minecraft/network/chat/Component";

    /** A call that makes a line out of a key and what goes into it: the game's own, or one of ours that hands it on. */
    private static boolean isALine(@Nullable MethodInsnNode call) {
        return call != null && call.desc.contains("[Ljava/lang/Object;)") && isAComponent(call);
    }

    private static boolean fillsABox(@Nullable AbstractInsnNode step) {
        return step instanceof MethodInsnNode call && call.name.equals("setValue") && call.desc.equals("(Ljava/lang/String;)V");
    }

    private static boolean isAComponent(MethodInsnNode call) {
        return returned(call).equals("L" + COMPONENT + ";") || returned(call).equals("Lnet/minecraft/network/chat/MutableComponent;");
    }

    private static String returned(MethodInsnNode call) {
        return call.desc.substring(call.desc.indexOf(')') + 1);
    }

    /** A number boxed as it is, turned into text, or put between two pieces of text. */
    private static boolean isANumberLeftBare(AbstractInsnNode step) {
        if (step instanceof InvokeDynamicInsnNode joined) {
            return joined.name.equals("makeConcatWithConstants")
                    && A_NUMBER_AMONG.matcher(joined.desc.replaceAll("L[^;]+;", "")).matches();
        }
        return step instanceof MethodInsnNode call && call.owner.startsWith("java/lang/")
                && (call.name.equals("valueOf") || call.name.equals("toString"))
                && call.desc.matches("\\([IJDFSB]\\)L.*");
    }

    /** What is done next with the value just made, over a jump past the other half of a choice too. */
    private static @Nullable AbstractInsnNode following(AbstractInsnNode step) {
        AbstractInsnNode next = step.getNext();
        while (next != null && (next.getOpcode() < 0 || next.getOpcode() == Opcodes.GOTO)) {
            next = next instanceof JumpInsnNode jump ? jump.label : next.getNext();
        }
        return next;
    }

    /** The call that takes the array an argument was just put into. */
    private static @Nullable MethodInsnNode consumer(AbstractInsnNode stored) {
        for (AbstractInsnNode next = stored.getNext(); next != null; next = next.getNext()) {
            if (next instanceof MethodInsnNode call && call.desc.contains("[Ljava/lang/Object;")) {
                return call;
            }
        }
        return null;
    }

    /**
     * A full buffer says so to a mod that asks in whole numbers, whatever its size: worked out as a share, a full one came to one
     * less for some sizes, and a charger waited for that one for ever. One that is short of a thousandth never says it is full.
     */
    @GameTest(template = EMPTY)
    public static void aFullBufferSaysItIsFull(GameTestHelper helper) {
        Random random = new Random(5);
        List<String> wrong = new ArrayList<>();
        for (int round = 0; round < 20_000; round++) {
            long capacity = round < 100 ? Integer.MAX_VALUE - 50L + round : 1 + (long) (Math.pow(10, 1 + random.nextInt(15)) * random.nextDouble());
            int whole = (int) Math.min(capacity, Integer.MAX_VALUE);
            if (MachineEnergyStorage.inAnInt(capacity, capacity) != whole) {
                wrong.add("full at " + capacity + " says " + MachineEnergyStorage.inAnInt(capacity, capacity));
            }
            if (MachineEnergyStorage.inAnInt(capacity - Math.ceilDiv(capacity, 1000), capacity) >= whole) {
                wrong.add("a thousandth short of " + capacity + " says it is full");
            }
        }
        helper.assertTrue(wrong.isEmpty(), wrong.size() + " buffers of 20,000: " + String.join("; ", wrong.subList(0, Math.min(5, wrong.size()))));
        helper.succeed();
    }
}
