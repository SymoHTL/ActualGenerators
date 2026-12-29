package dev.symo.actualgenerators.menu;

import dev.symo.actualgenerators.logistics.AmountExpression;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.menu.PadWindowText.Align;
import dev.symo.actualgenerators.menu.PadWindowText.Line;
import dev.symo.actualgenerators.menu.PadWindowText.Tone;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.OptionalLong;
import java.util.function.IntPredicate;

/**
 * The three small windows with nothing behind them on the server: the config card's question, the Linking Tool's
 * overlay switches and the calculator's goal. Where their keys stand and what those say is here, measured from the
 * window's top left corner, and {@code client/DialogScreen} draws them. Gate
 * {@code MachineFrameworkTests.everyWordAWindowPlacesIsALineInItsBox}.
 */
public final class DialogText {
    private static final int EDGE = 6;
    private static final int GAP = 3;
    private static final int KEY_HEIGHT = 18;
    private static final int PITCH = KEY_HEIGHT + GAP;
    private static final int FIRST_Y = 24;

    private DialogText() {
    }

    /** A window: how large it is and what stands in its header. */
    public record Dialog(int width, int height, Component title) {
        /** The picture of the thing it belongs to, or the key that leads back. */
        public MachineLayout.Box firstPlace() {
            return MachineLayout.HEADER_PICTURE;
        }

        public Line titleLine() {
            return PadWindowText.line(new MachineLayout.Box("title", WindowText.TITLE.x(), WindowText.TITLE.y(),
                    width - WindowText.TITLE.x() - EDGE, WindowText.TITLE.height()), Tone.TEXT, title);
        }

        /** Every box in it, for the test that lays them over each other. */
        public List<MachineLayout.Box> chrome(List<Key> keys, MachineLayout.Box... more) {
            List<MachineLayout.Box> boxes = new ArrayList<>(List.of(firstPlace(), titleLine().box()));
            keys.forEach(key -> boxes.add(key.box()));
            boxes.addAll(List.of(more));
            return boxes;
        }
    }

    /**
     * A key: its look, its words, and what the mouse is told on it when the words leave something out.
     *
     * @param lit whether a switch is on; null for a key that does something once
     */
    public record Key(MachineLayout.Box box, WindowColours.Look look, List<Line> words, @Nullable Component hint, @Nullable Boolean lit) {
        private static Key of(MachineLayout.Box box, int fill, Component word) {
            return new Key(box, WindowColours.Look.plain(fill), List.of(PadWindowText.onButton(box, Tone.LIGHT, word)), null, null);
        }

        private Key hinted(Component hint) {
            return new Key(box, look, words, hint, lit);
        }
    }

    /** One above the other from the header down, as wide as the window lets them be. */
    private static MachineLayout.Box row(String name, int index, int width) {
        return new MachineLayout.Box(name, EDGE, FIRST_Y + PITCH * index, width - EDGE * 2, KEY_HEIGHT);
    }

    /** How high a window with that many rows is. */
    private static int height(int rows) {
        return FIRST_Y + PITCH * rows - GAP + EDGE;
    }

    // ------------------------------------------------------------------ the config card's question

    /**
     * As wide as its longest word needs: at 220 "This pad and every touching pad on the same face" was 257 pixels on a
     * button with room for 216. The dialog stands alone on the screen, so it is the button that grew, not the sentence
     * that the guide quotes that shrank.
     */
    public static final Dialog APPLY = new Dialog(276, height(3), Component.translatable("gui.actualgenerators.card.apply.title"));
    public static final int APPLY_THIS = 0;
    public static final int APPLY_FLOOD = 1;

    /** This pad, every touching one, and the way out, in that order. */
    public static List<Key> applyKeys() {
        return List.of(
                Key.of(row("this pad", APPLY_THIS, APPLY.width()), WindowColours.ACCENT, Component.translatable("gui.actualgenerators.card.apply.this"))
                        .hinted(LogicPadMenu.takes(false)),
                Key.of(row("touching pads", APPLY_FLOOD, APPLY.width()), WindowColours.ACCENT, Component.translatable("gui.actualgenerators.card.apply.flood"))
                        .hinted(LogicPadMenu.takes(true)),
                Key.of(row("cancel", 2, APPLY.width()), WindowColours.KEY, CommonComponents.GUI_CANCEL));
    }

    // ------------------------------------------------------------------ the overlay's switches

    /** The switches in the order they stand; each is a key under {@code gui.actualgenerators.link.overlay.}. */
    public static final List<String> OVERLAY_SWITCHES = List.of("pads", "lines", "sphere", "through_walls");
    public static final Dialog OVERLAY = new Dialog(MachineLayout.WIDTH, height(OVERLAY_SWITCHES.size()),
            Component.translatable("gui.actualgenerators.link.overlay.options"));

    /** @param on whether the switch at a place in {@link #OVERLAY_SWITCHES} is on */
    public static List<Key> overlayKeys(IntPredicate on) {
        List<Key> keys = new ArrayList<>();
        for (int index = 0; index < OVERLAY_SWITCHES.size(); index++) {
            String name = OVERLAY_SWITCHES.get(index);
            MachineLayout.Box box = row("switch " + name, index, OVERLAY.width());
            int y = (box.height() - 8) / 2 + 1;
            keys.add(new Key(box, WindowColours.Look.switched(on.test(index)), List.of(
                    PadWindowText.line(PadWindowText.part(box, "switch " + name + " name", 6, y, box.width() - 40, 8), Tone.LIGHT,
                            Component.translatable("gui.actualgenerators.link.overlay." + name)),
                    PadWindowText.aligned(PadWindowText.part(box, "switch " + name + " state", box.width() - 32, y, 26, 8), Align.RIGHT, 0, Tone.LIGHT,
                            on.test(index) ? CommonComponents.OPTION_ON : CommonComponents.OPTION_OFF)),
                    Component.translatable("gui.actualgenerators.link.overlay." + name + ".hint"), on.test(index)));
        }
        return keys;
    }

    // ------------------------------------------------------------------ the calculator's goal

    /** What a goal is counted in, each a key under {@code jei.actualgenerators.calculator.rate.}. */
    public static final List<String> RATE_UNITS = List.of("items", "fluid", "energy");
    public static final MachineLayout.Box RATE_FIELD = row("the rate", 0, MachineLayout.WIDTH);
    /** What the field takes. */
    public static final WhatFits RATE_FITS = WhatFits.NUMBER;

    public static Dialog rate(String unit) {
        return new Dialog(MachineLayout.WIDTH, height(2), Component.translatable("jei.actualgenerators.calculator.rate." + unit));
    }

    public static String rateUnit(TransferKind kind) {
        return kind == TransferKind.ENERGY ? "energy" : kind == TransferKind.FLUID ? "fluid" : "items";
    }

    /** The one key: the way out is the header's, back to the recipe. */
    public static List<Key> rateKeys() {
        return List.of(Key.of(row("find", 1, MachineLayout.WIDTH), WindowColours.ACCENT, Component.translatable("jei.actualgenerators.calculator.find")));
    }

    /** The rate a text asks for; none when it is no number or not above nothing. */
    public static OptionalLong goal(String typed, TransferKind kind) {
        OptionalLong rate = AmountExpression.parse(typed, kind);
        return rate.isPresent() && rate.getAsLong() > 0 ? rate : OptionalLong.empty();
    }
}
