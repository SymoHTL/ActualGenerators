package dev.symo.actualgenerators.guide;

import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.machine.BeamSpeed;
import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.List;

/**
 * A number worked out of the server config, written down as a sum: {@code photovore.energyPerLightLevel * 14 / photovore.grazeTicks}.
 * The pages of the guide write every number a server can change this way ({@code <Number of="...">}), so the guide of a server says
 * what is true on that server, and a number changed in the code is changed in the guide.
 *
 * <p>A name is a key of {@link ServerConfig} with its sections before it; {@code key[2]} is the third entry of a list, and the
 * number of the entry may be a sum itself: {@code energy_tiers.energyPerTick[drilling_rig.energyTier - 1]}. There are
 * {@code + - * / ^ ( )} and {@code min(a, b)}, {@code max(a, b)} and {@code floor(a)}, and {@code speed(a)}, which is how fast a
 * particle of so many TeV is as a share of the speed of light, written with the unit {@code c}. Gate: {@code GuideTests.everySumOfTheGuideComesOut}.
 */
public final class ConfigSum {
    /** From here on a number of FE is written with a letter: 7,000,000,000,000 is counted by nobody. */
    private static final double TOO_LONG = 1_000_000_000;

    private final String sum;
    private int at;

    private ConfigSum(String sum) {
        this.sum = sum;
    }

    /** What the sum comes to. Throws an {@link IllegalArgumentException} that says what is wrong with it. */
    public static double of(String sum) {
        ConfigSum read = new ConfigSum(sum);
        double value = read.sum();
        if (read.next() != 0) {
            throw read.wrong("nothing should follow here");
        }
        if (Double.isNaN(value) || Double.isInfinite(value)) {
            throw new IllegalArgumentException("\"" + sum + "\" comes to no number");
        }
        return value;
    }

    /** The number as the windows write it, with its unit: "36,000 FE", "7.5%", "2.14 GFE/t", "0.990 c". */
    public static String written(double value, String unit) {
        double size = Math.abs(value);
        String letter = "";
        String number;
        if (size >= TOO_LONG && unit.startsWith("FE")) {
            String scaled = Numbers.scaled(Math.round(value));
            number = scaled.substring(0, scaled.length() - 1);
            letter = scaled.substring(scaled.length() - 1);
        } else if (unit.equals("c")) {
            number = Numbers.decimal(value, 3);
        } else if (Math.abs(value - Math.rint(value)) < 1e-6 || size >= 1000) {
            number = Numbers.grouped(Math.round(value));
        } else {
            number = Numbers.trimmed(value, size >= 100 ? 1 : 2);
        }
        return unit.isEmpty() ? number : number + (unit.equals("%") || unit.equals("x") ? "" : " ") + letter + unit;
    }

    private double sum() {
        double value = product();
        while (true) {
            if (take('+')) {
                value += product();
            } else if (take('-')) {
                value -= product();
            } else {
                return value;
            }
        }
    }

    private double product() {
        double value = power();
        while (true) {
            if (take('*')) {
                value *= power();
            } else if (take('/')) {
                value /= power();
            } else {
                return value;
            }
        }
    }

    private double power() {
        double value = single();
        return take('^') ? Math.pow(value, power()) : value;
    }

    private double single() {
        char next = next();
        if (take('-')) {
            return -single();
        }
        if (take('(')) {
            double value = sum();
            need(')');
            return value;
        }
        if (Character.isDigit(next)) {
            return Double.parseDouble(taken("[0-9.]"));
        }
        if (!Character.isLetter(next)) {
            throw wrong(next == 0 ? "the sum ends too early" : "'" + next + "' is not expected here");
        }
        String name = taken("[A-Za-z0-9_.]");
        if (take('(')) {
            return function(name);
        }
        int entry = -1;
        if (take('[')) {
            double index = sum();
            if (index < 0 || index != Math.rint(index)) {
                throw wrong("the entry has to be a whole number, not " + index);
            }
            entry = (int) index;
            need(']');
        }
        return number(setting(name), name, entry);
    }

    private double function(String name) {
        double value = sum();
        if (name.equals("floor")) {
            need(')');
            return Math.floor(value);
        }
        if (name.equals("speed")) {
            need(')');
            return BeamSpeed.reading(BeamSpeed.ofLight(value)) / (double) BeamSpeed.LIGHT;
        }
        if (!name.equals("min") && !name.equals("max")) {
            throw wrong("there is no " + name + "()");
        }
        need(',');
        double other = sum();
        need(')');
        return name.equals("min") ? Math.min(value, other) : Math.max(value, other);
    }

    /** What the server set, as its clients were told of it; what we ship as long as no world is open. */
    private Object setting(String name) {
        Object found = ServerConfig.SPEC.getValues().get(name);
        if (!(found instanceof ModConfigSpec.ConfigValue<?> value)) {
            throw new IllegalArgumentException("the server config has no " + name);
        }
        return ServerConfig.SPEC.isLoaded() ? value.get() : value.getDefault();
    }

    private double number(Object value, String name, int entry) {
        Object found = value;
        if (value instanceof List<?> list) {
            if (entry < 0 || entry >= list.size()) {
                throw new IllegalArgumentException(name + " is a list of " + list.size() + ", so it needs [0] to [" + (list.size() - 1) + "]");
            }
            found = list.get(entry);
        } else if (entry >= 0) {
            throw new IllegalArgumentException(name + " is no list");
        }
        if (found instanceof Number number) {
            return number.doubleValue();
        }
        throw new IllegalArgumentException(name + " is no number");
    }

    /** The next character that is no space, not yet taken; nought at the end. */
    private char next() {
        while (at < sum.length() && Character.isWhitespace(sum.charAt(at))) {
            at++;
        }
        return at < sum.length() ? sum.charAt(at) : 0;
    }

    private boolean take(char wanted) {
        if (next() != wanted) {
            return false;
        }
        at++;
        return true;
    }

    private void need(char wanted) {
        if (!take(wanted)) {
            throw wrong("'" + wanted + "' is missing");
        }
    }

    private String taken(String characters) {
        int from = at;
        while (at < sum.length() && sum.substring(at, at + 1).matches(characters)) {
            at++;
        }
        return sum.substring(from, at);
    }

    private IllegalArgumentException wrong(String what) {
        return new IllegalArgumentException("\"" + sum + "\", after " + at + " characters: " + what);
    }
}
