package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.logistics.PadChannel;
import dev.symo.actualgenerators.machine.MachineTier;
import dev.symo.actualgenerators.machine.MachineTuning;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.logistics.AmountExpression;
import dev.symo.actualgenerators.menu.PadWindowText;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.util.RandomSource;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.OptionalLong;

/** Numbers at random: sums typed into a box, numbers a window writes, and what upgrades and tiers make of a rate. The seed is fixed. */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class PropNumbersTests {
    private static final String EMPTY = "empty";
    private static final long SEED = 20261230L;

    private PropNumbersTests() {
    }

    /** A sum as somebody types it, and what it comes to. */
    private record Typed(String text, double value) {
    }

    private static <T> T one(RandomSource random, List<T> of) {
        return of.get(random.nextInt(of.size()));
    }

    private static String gap(RandomSource random) {
        return random.nextInt(3) == 0 ? " " : "";
    }

    private static Typed number(RandomSource random, @Nullable TransferKind kind, String language) {
        char thousands = language.equals("de_de") ? '.' : ',';
        char decimal = language.equals("de_de") ? ',' : '.';
        long whole = random.nextInt(one(random, List.of(10, 1_000, 2_000_000)));
        String digits = random.nextBoolean() ? "" + whole : String.format(java.util.Locale.ROOT, "%,d", whole).replace(',', thousands);
        double value = whole;
        boolean decimals = random.nextInt(3) == 0;
        if (decimals) {
            int part = random.nextInt(100);
            digits += decimal + (part < 10 ? "0" : "") + part;
            value += part / 100.0;
        }
        boolean fluid = kind != null && kind.inMillibuckets();
        List<String> units = new ArrayList<>(List.of("", "", "", "k", "K", "m", "M", "g", "G", "s", "t", " FE", "kFE"));
        if (fluid) {
            units.addAll(List.of("B", "b", "kB", "k B", "MB", "M B", "m B", "mB", " mB", "G B"));
        }
        String unit = one(random, units);
        value *= switch (unit) {
            case "k", "K", "kFE", "B", "b" -> 1_000d;
            case "m", "M", "kB", "k B" -> 1_000_000d;
            case "g", "G", "MB", "M B", "m B" -> 1_000_000_000d;
            case "G B" -> 1_000_000_000_000d;
            case "s" -> 20d;
            default -> 1d;
        };
        return new Typed(digits + unit, value);
    }

    private static Typed sum(RandomSource random, int deep, @Nullable TransferKind kind, String language) {
        if (deep == 0 || random.nextInt(4) == 0) {
            return number(random, kind, language);
        }
        Typed left = sum(random, deep - 1, kind, language);
        Typed right = sum(random, deep - 1, kind, language);
        String between = gap(random);
        return switch (random.nextInt(5)) {
            case 0 -> new Typed("(" + left.text + between + "+" + between + right.text + ")", left.value + right.value);
            case 1 -> new Typed("(" + left.text + between + "-" + right.text + between + ")", left.value - right.value);
            case 2 -> new Typed("(" + left.text + ")" + between + "*" + between + "(" + right.text + ")", left.value * right.value);
            case 3 -> right.value == 0 ? left : new Typed("(" + left.text + ")/(" + right.text + ")", left.value / right.value);
            default -> new Typed("-" + between + "(" + left.text + ")", -left.value);
        };
    }

    /** Four numbers with an operator between each and no bracket: times and divided first, then from left to right. */
    private static Typed row(RandomSource random, @Nullable TransferKind kind, String language) {
        StringBuilder text = new StringBuilder();
        double all = 0;
        double product = 0;
        char before = '+';
        for (int at = 0; at < 4; at++) {
            Typed next = number(random, kind, language);
            char operator = at == 0 ? '+' : one(random, List.of('+', '-', '*', '/'));
            if (operator == '/' && next.value == 0) {
                operator = '*';
            }
            switch (operator) {
                case '*' -> product *= next.value;
                case '/' -> product /= next.value;
                default -> {
                    all += before == '-' ? -product : product;
                    product = next.value;
                    before = operator;
                }
            }
            text.append(at == 0 ? "" : gap(random) + operator + gap(random)).append(next.text);
        }
        return new Typed(text.toString(), all + (before == '-' ? -product : product));
    }

    /** A sum typed into a pad's box, with the units and the marks of the language, comes to what it comes to. */
    @GameTest(template = EMPTY)
    public static void aSumTypedIsWhatItComesTo(GameTestHelper helper) {
        RandomSource random = RandomSource.create(SEED);
        List<String> wrong = new ArrayList<>();
        int read = 0;
        for (int round = 0; round < 20_000; round++) {
            String language = random.nextBoolean() ? "en_us" : "de_de";
            TransferKind kind = one(random, List.of(TransferKind.ITEM, TransferKind.FLUID, TransferKind.ENERGY));
            Typed typed = random.nextBoolean() ? sum(random, 3, kind, language) : row(random, kind, language);
            OptionalLong is = NumberTests.readIn(language, () -> AmountExpression.parse(typed.text, kind));
            if (Math.abs(typed.value) > 1e15) {
                continue;
            }
            read++;
            if (is.isEmpty() || Math.abs(is.getAsLong() - typed.value) > 0.51 + Math.abs(typed.value) * 1e-9) {
                wrong.add(language + " " + kind + " '" + typed.text + "' is " + is + " and comes to " + typed.value);
            }
        }
        ActualGenerators.LOGGER.info("[prop] sums: {} read, {} wrong", read, wrong.size());
        wrong.stream().limit(10).forEach(what -> ActualGenerators.LOGGER.info("[prop] {}", what));
        helper.assertTrue(wrong.isEmpty(), wrong.size() + " sums come to something else: " + wrong.stream().limit(5).toList());
        helper.assertTrue(read > 15_000, "the rig: sums read, " + read);
        helper.succeed();
    }

    /** What a pad's box shows typed back is that number as near as it was shown, and a number written short is never more than there is. */
    @GameTest(template = EMPTY)
    public static void aNumberShownIsTheNumberThereIs(GameTestHelper helper) {
        RandomSource random = RandomSource.create(SEED);
        List<String> wrong = new ArrayList<>();
        for (int round = 0; round < 20_000; round++) {
            String language = random.nextBoolean() ? "en_us" : "de_de";
            long value = random.nextLong() >>> (1 + random.nextInt(63));
            String full = NumberTests.readIn(language, () -> Numbers.grouped(value));
            if (value < 1L << 50 && NumberTests.readIn(language, () -> AmountExpression.parse(full, null)).orElse(-1) != value) {
                wrong.add(language + " " + full + " is not read as " + value);
            }
            // From a trillion on the letter is the T of ticks: no box of a pad holds so much.
            long small = value % PadChannel.MAX_KEEP;
            String box = NumberTests.readIn(language, () -> PadWindowText.compact(small));
            long back = NumberTests.readIn(language, () -> AmountExpression.parse(box, null)).orElse(-1);
            if (Math.abs(back - small) > small * 0.0501) {
                wrong.add(language + " " + small + " is shown " + box + " and read back as " + back);
            }
            for (String shortly : List.of(NumberTests.readIn(language, () -> Numbers.scaled(value)), NumberTests.readIn(language, () -> Numbers.compact(value)))) {
                String letters = "kMGTPE";
                int unit = letters.indexOf(shortly.charAt(shortly.length() - 1));
                String digits = (unit < 0 ? shortly : shortly.substring(0, shortly.length() - 1)).replace(language.equals("de_de") ? "." : ",", "").replace(',', '.');
                java.math.BigDecimal says = new java.math.BigDecimal(digits).multiply(java.math.BigDecimal.TEN.pow(3 * (unit + 1)));
                java.math.BigDecimal is = java.math.BigDecimal.valueOf(value);
                if (says.compareTo(is) > 0 || says.compareTo(is.multiply(new java.math.BigDecimal("0.899"))) < 0) {
                    wrong.add(language + " " + value + " is written short as " + shortly);
                }
            }
        }
        wrong.stream().limit(10).forEach(what -> ActualGenerators.LOGGER.info("[prop] {}", what));
        helper.assertTrue(wrong.isEmpty(), wrong.size() + " numbers are shown as others: " + wrong.stream().limit(5).toList());
        helper.succeed();
    }

    /**
     * "A pad at any wait from its shortest to the one it starts with moves the tier's rate and no more" ({@code MachineTier.linkAmount}),
     * but for the part of a unit that a send leaves behind; and a longer wait never carries less.
     */
    @GameTest(template = EMPTY)
    public static void aPadAtAnyWaitMovesItsTiersRate(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        for (MachineTier tier : MachineTier.values()) {
            for (TransferKind kind : List.of(TransferKind.ITEM, TransferKind.FLUID, TransferKind.ENERGY)) {
                double rate = tier.linkRate(kind) / (kind == TransferKind.ITEM ? 20.0 : 1.0);
                long before = 0;
                for (int wait = tier.linkDelayFloor(kind); wait <= PadChannel.MAX_DELAY_TICKS; wait++) {
                    long carries = tier.linkAmount(kind, wait);
                    double moves = (double) carries / wait;
                    if (carries < before || moves > rate * 1.0001 || wait <= tier.linkDelayTicks(kind) && carries <= rate * wait - 1) {
                        wrong.add(tier + " " + kind + " at a wait of " + wait + " sends " + carries + ", " + moves + " a tick for a rate of " + rate);
                    }
                    before = carries;
                }
            }
        }
        wrong.forEach(what -> ActualGenerators.LOGGER.info("[prop] {}", what));
        helper.assertTrue(wrong.isEmpty(), wrong.size() + " waits do not move the tier's rate: " + wrong.stream().limit(6).toList());
        helper.succeed();
    }

    /** Whatever a server sets its upgrades to: one more of an upgrade never makes a machine slower, its lot or its buffer smaller, or its work dearer than its speed. */
    @GameTest(template = EMPTY)
    public static void oneMoreUpgradeIsNeverLess(GameTestHelper helper) {
        RandomSource random = RandomSource.create(SEED);
        List<String> wrong = new ArrayList<>();
        for (int round = 0; round < 4_000; round++) {
            MachineTuning tuning = new MachineTuning(random.nextDouble() * 4, random.nextInt(9), random.nextDouble() * 4, random.nextInt(9),
                    1 + random.nextDouble() * 2, random.nextDouble() * 4, random.nextDouble() * 4, random.nextInt(65),
                    random.nextInt(17), random.nextInt(17), random.nextDouble(), random.nextDouble(),
                    1 + random.nextInt(5_000), 1 + random.nextInt(5_000), false, 64);
            int base = 1 + random.nextInt(400);
            int power = 1 + random.nextInt(100_000);
            long holds = 1 + (random.nextLong() >>> (1 + random.nextInt(62)));
            double ramp = random.nextDouble();
            for (int count = 0; count < 20; count++) {
                double slow = tuning.totalSpeedMultiplier(count, count, ramp);
                double fast = tuning.totalSpeedMultiplier(count + 1, count, ramp);
                double hot = tuning.totalSpeedMultiplier(count, count + 1, ramp);
                double hotter = tuning.totalSpeedMultiplier(count, count, Math.min(1, ramp + 0.1));
                for (double more : new double[]{fast, hot, hotter}) {
                    if (more < slow || tuning.ticksForOperation(base, more) > tuning.ticksForOperation(base, slow)
                            || tuning.energyPerTick(power, more) < tuning.energyPerTick(power, slow)
                            || tuning.generatorEnergyPerTick(power, more, 1) < tuning.generatorEnergyPerTick(power, slow, 1)) {
                        wrong.add(tuning + " with " + count + ": " + slow + " and one more " + more);
                    }
                }
                if (tuning.capacity(holds, count + 1) < tuning.capacity(holds, count) || tuning.capacity(holds, count) < holds * 0.9999999
                        || tuning.transferRate(power, count + 1) < tuning.transferRate(power, count) || tuning.maxBatch(count + 1) < tuning.maxBatch(count)) {
                    wrong.add(tuning + " with " + count + " energy or stack upgrades: holds " + tuning.capacity(holds, count) + " of " + holds + " and one more " + tuning.capacity(holds, count + 1));
                }
                int lot = tuning.maxBatch(count);
                long single = tuning.energyPerTick(power, slow, 1);
                if (tuning.energyPerTick(power, slow, lot) > Math.min(Integer.MAX_VALUE, single * lot)
                        || tuning.energyPerTick(power, slow, lot) < Math.min(Integer.MAX_VALUE, (single - 1) * lot)) {
                    wrong.add(tuning + ": a lot of " + lot + " costs " + tuning.energyPerTick(power, slow, lot) + " and one " + single);
                }
            }
        }
        wrong.stream().limit(10).forEach(what -> ActualGenerators.LOGGER.info("[prop] {}", what));
        helper.assertTrue(wrong.isEmpty(), wrong.size() + " upgrades make it less: " + wrong.stream().limit(3).toList());
        helper.succeed();
    }
}
