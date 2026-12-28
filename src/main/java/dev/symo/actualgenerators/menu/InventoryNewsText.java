package dev.symo.actualgenerators.menu;

import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.menu.PadWindowText.Line;
import dev.symo.actualgenerators.menu.PadWindowText.Tone;
import dev.symo.actualgenerators.network.InventoryNewsPayload;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * The toast that says what was taken out of the inventory and what came back: how large it is, what its lines say and
 * where the pictures stand, measured from its top left corner. {@code client/InventoryToast} draws it. Gate
 * {@code InventoryNewsTests.everyLineOfTheToastFits}.
 */
public final class InventoryNewsText {
    /** Kinds of things shown with their picture, taken and come back each; the rest is a number. */
    public static final int MOST_KINDS = 3;
    /** How long it is seen, before the game's own setting for that. */
    public static final long SHOWN_MILLIS = 4_000;
    /** The game's own are 160 wide: two thousand Netherite Upgrades have to fit, in German. */
    public static final int WIDTH = 192;
    /** What the game gives a toast: five places of 32 pixels down the side of the screen, all toasts together. */
    public static final int PLACE = 32;
    public static final int PLACES = 5;

    private static final int EDGE = 7;
    private static final int TOP = 6;
    private static final int BOTTOM = 4;
    private static final int PICTURE = 16;
    private static final int TEXT_ROW = 10;
    private static final int GAP = 3;

    private InventoryNewsText() {
    }

    /** One thing's picture and where it stands. */
    public record Picture(MachineLayout.Box box, ItemStack stack) {
    }

    public record Toast(int height, List<Line> lines, List<Picture> pictures) {
        /** How many of the game's places it takes up. */
        public int places() {
            return (height + PLACE - 1) / PLACE;
        }
    }

    public static Toast of(InventoryNewsPayload news) {
        List<Line> lines = new ArrayList<>();
        List<Picture> pictures = new ArrayList<>();
        int y = TOP;
        y = section(lines, pictures, y, "taken", news.taken());
        if (!news.taken().kinds().isEmpty() && !news.back().kinds().isEmpty()) {
            y += GAP;
        }
        y = section(lines, pictures, y, "back", news.back());
        if (news.fell() > 0) {
            lines.add(PadWindowText.line(row("on the ground", EDGE, y), Tone.BAD,
                    Component.translatable("gui.actualgenerators.inventory.fell", Numbers.sent(news.fell()))));
            y += TEXT_ROW;
        }
        return new Toast(y + BOTTOM, lines, pictures);
    }

    private static int section(List<Line> lines, List<Picture> pictures, int y, String way, InventoryNewsPayload.Told told) {
        if (told.kinds().isEmpty()) {
            return y;
        }
        lines.add(PadWindowText.line(row(way, EDGE, y), Tone.MUTED, Component.translatable("gui.actualgenerators.inventory." + way)));
        y += TEXT_ROW;
        for (int at = 0; at < told.kinds().size(); at++) {
            InventoryNewsPayload.Kind kind = told.kinds().get(at);
            ItemStack stack = new ItemStack(kind.item());
            if (!kind.name().isEmpty()) {
                stack.set(DataComponents.CUSTOM_NAME, Component.literal(kind.name()));
            }
            pictures.add(new Picture(new MachineLayout.Box(way + " picture " + at, EDGE, y, PICTURE, PICTURE), stack));
            lines.add(PadWindowText.cut(row(way + " " + at, EDGE + PICTURE + GAP, y + 4), Tone.TEXT,
                    Component.translatable("gui.actualgenerators.inventory.kind", Numbers.sent(kind.count()), stack.getHoverName())));
            y += PICTURE;
        }
        if (told.more() > 0) {
            lines.add(PadWindowText.line(row(way + ", more", EDGE + PICTURE + GAP, y + 1), Tone.MUTED,
                    Component.translatable("gui.actualgenerators.inventory.more", Numbers.sent(told.more()))));
            y += TEXT_ROW;
        }
        return y;
    }

    /** A line from there to the edge. */
    private static MachineLayout.Box row(String name, int x, int y) {
        return new MachineLayout.Box(name, x, y, WIDTH - EDGE - x, MachineLayout.LINE_HEIGHT);
    }
}
