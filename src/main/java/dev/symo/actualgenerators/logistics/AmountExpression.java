package dev.symo.actualgenerators.logistics;

import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.machine.TransferKind;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;
import java.util.OptionalLong;
import java.util.regex.Pattern;

/**
 * What a player types into one of the pad's numbers: {@code 400k}, {@code 1.5M}, {@code 2G},
 * {@code 64*3}, {@code (2k+500)/2}, {@code 2s}, and on a fluid {@code 4B}.
 *
 * <p>The four arithmetic operators, brackets and a unary minus, on numbers with a suffix:
 * {@code k} a thousand, {@code m} a million, {@code g} a billion, {@code b} a bucket (on a fluid
 * only: "2B" of energy could be two billion or two buckets' worth, so it is refused rather than
 * guessed; {@code 2M B} is two million of them), {@code s} seconds in ticks, {@code t} ticks. The window writes numbers with the same
 * letters ({@code PadWindowText.compact}), so what it shows can be typed back. Unit words
 * ({@code FE}, {@code mB}) and spaces are ignored. Anything else is not a number, and the field
 * says so rather than guessing.
 *
 * <p>The marks in a number are read as the game's language writes them ({@link Numbers}): groups of
 * three digits after the mark for thousands are thousands, so "1.500" is one and a half in English
 * and fifteen hundred in German. One mark that cannot be read so is a decimal, whichever of the two
 * it is: "1.5M" and "1,5M" can only mean one thing.
 */
public final class AmountExpression {
    private static final Pattern MILLIONS_OF_BUCKETS = Pattern.compile("M\\s*[bB]|m\\s+[bB]");
    /** Stands for the B of those while "mb" is taken out as a unit. */
    private static final char BUCKETS = '\u0001';

    private final String text;
    private final @Nullable TransferKind kind;
    private int at;

    private AmountExpression(String text, @Nullable TransferKind kind) {
        this.text = text;
        this.kind = kind;
    }

    /** The value the text works out to, or empty when it does not work out at all. */
    public static OptionalLong parse(String raw, @Nullable TransferKind kind) {
        // "2M B" is millions of buckets, "2 mB" two millibuckets: the capital or the gap tells, and both go next.
        String marked = MILLIONS_OF_BUCKETS.matcher(raw).replaceAll("m" + BUCKETS);
        String text = marked.toLowerCase(Locale.ROOT).replaceAll("\\s+", "").replace("fe", "").replace("mb", "").replace(BUCKETS, 'b');
        String thousands = Numbers.thousandsMark();
        if (!thousands.isEmpty() && !thousands.equals(",") && !thousands.equals(".")) {
            // "1'500", or the narrow space a translation may write: it can stand between thousands only.
            text = text.replace(thousands, "");
        }
        if (text.isEmpty()) {
            return OptionalLong.empty();
        }
        AmountExpression parser = new AmountExpression(text, kind);
        try {
            double value = parser.expression();
            if (parser.at != text.length() || !Double.isFinite(value)) {
                return OptionalLong.empty();
            }
            return OptionalLong.of(Math.round(value));
        } catch (IllegalStateException malformed) {
            return OptionalLong.empty();
        }
    }

    private double expression() {
        double value = term();
        while (at < text.length() && (peek() == '+' || peek() == '-')) {
            char operator = text.charAt(at++);
            double right = term();
            value = operator == '+' ? value + right : value - right;
        }
        return value;
    }

    private double term() {
        double value = factor();
        while (at < text.length() && (peek() == '*' || peek() == '/')) {
            char operator = text.charAt(at++);
            double right = factor();
            if (operator == '/' && right == 0) {
                throw new IllegalStateException("divided by zero");
            }
            value = operator == '*' ? value * right : value / right;
        }
        return value;
    }

    private double factor() {
        if (at >= text.length()) {
            throw new IllegalStateException("ran out at " + at);
        }
        char first = peek();
        if (first == '-') {
            at++;
            return -factor();
        }
        if (first == '(') {
            at++;
            double inner = expression();
            if (at >= text.length() || text.charAt(at) != ')') {
                throw new IllegalStateException("no closing bracket");
            }
            at++;
            return inner;
        }
        return number();
    }

    private double number() {
        int start = at;
        while (at < text.length() && (Character.isDigit(peek()) || peek() == '.' || peek() == ',')) {
            at++;
        }
        if (start == at) {
            throw new IllegalStateException("expected a number at " + at);
        }
        double value;
        try {
            value = Double.parseDouble(withoutMarks(text.substring(start, at)));
        } catch (NumberFormatException malformed) {
            throw new IllegalStateException("not a number: " + text.substring(start, at));
        }
        if (at < text.length()) {
            char letter = peek();
            double scale = switch (letter) {
                case 'k' -> 1_000;
                case 'm' -> 1_000_000;
                case 'g' -> 1_000_000_000;
                case 'b' -> aBucket();
                case 's' -> 20;
                case 't' -> 1;
                default -> 0;
            };
            if (scale > 0) {
                at++;
                value *= scale;
            }
            if ("kmg".indexOf(letter) >= 0 && at < text.length() && peek() == 'b') {
                at++;
                value *= aBucket();
            }
        }
        return value;
    }

    private double aBucket() {
        if (kind == null || !kind.inMillibuckets()) {
            throw new IllegalStateException("a bucket is a fluid's unit");
        }
        return 1_000;
    }

    /** The digits as Java reads them: no mark between thousands, a point before the decimals. */
    private static String withoutMarks(String written) {
        char thousands = Numbers.decimalMark().equals(",") ? '.' : ',';
        char decimal = thousands == ',' ? '.' : ',';
        int point = written.indexOf(decimal);
        String whole = point < 0 ? written : written.substring(0, point);
        if (whole.matches("[1-9]\\d{0,2}(\\" + thousands + "\\d{3})+")) {
            return whole.replace(String.valueOf(thousands), "")
                    + (point < 0 ? "" : "." + written.substring(point + 1));
        }
        return written.replace(',', '.');
    }

    private char peek() {
        return text.charAt(at);
    }
}
