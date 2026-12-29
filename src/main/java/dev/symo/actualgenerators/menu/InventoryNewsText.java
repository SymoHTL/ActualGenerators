package dev.symo.actualgenerators.menu;

import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.menu.PadWindowText.Align;
import dev.symo.actualgenerators.menu.PadWindowText.Line;
import dev.symo.actualgenerators.menu.PadWindowText.Tone;
import dev.symo.actualgenerators.network.InventoryNewsPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/**
 * The text over the hotbar that says what was taken out of the inventory and what came back; it was a toast before.
 * Plain text, there at once, two lines at most, right above the place of the game's own line.
 * {@code client/InventoryMessage} draws it, over an open window too. Gates in {@code InventoryNewsTests}.
 */
public final class InventoryNewsText {
    /** Kinds of things the server names, taken and come back each; the rest is a number, and so is what the screen has no room for. */
    public static final int MOST_KINDS = 6;
    /** How long it is seen, before the game's own setting for that. */
    public static final long SHOWN_MILLIS = 4_000;
    /** The game's strip behind a line: so far past the text on every side. */
    public static final int STRIP = 2;

    /** What stays free at either side of the screen. */
    private static final int MARGIN = 4;
    private static final int ROW = 10;
    private static final int GLYPH = 9;
    /** From the bottom of the screen to the game's own line over the hotbar, and from its hearts to that ({@code Gui.renderOverlayMessage}). */
    private static final int OWN_LINE = 68 + 4;
    private static final int OVER_THE_HEARTS = 9 + 4;

    private InventoryNewsText() {
    }

    /** The one message there is: the newest, for as long as it is seen. */
    public static final class Shown {
        private @Nullable InventoryNewsPayload news;
        private long since;

        public void say(InventoryNewsPayload news, long now) {
            this.news = news;
            since = now;
        }

        public void forget() {
            news = null;
        }

        /** @param longer the game's setting for how long its messages stay */
        public @Nullable InventoryNewsPayload at(long now, double longer) {
            if (news != null && now - since >= SHOWN_MILLIS * longer) {
                forget();
            }
            return news;
        }
    }

    /** Where the first line's letters begin, so that the last line's strip ends where the one of the game's own line begins. */
    public static int top(int screenHeight, int heartsHeight, int lines) {
        return Math.max(STRIP, ownLine(screenHeight, heartsHeight) - STRIP - STRIP - GLYPH - (lines - 1) * ROW);
    }

    /** Where the game writes its own line over the hotbar. */
    public static int ownLine(int screenHeight, int heartsHeight) {
        return screenHeight - Math.max(heartsHeight + OVER_THE_HEARTS, OWN_LINE);
    }

    /** How high the strip behind so many lines is. */
    public static int height(int lines) {
        return (lines - 1) * ROW + GLYPH + 2 * STRIP;
    }

    /**
     * Its lines on a screen this wide, from the top of the first. One thing to say has a line for what it is and one for
     * the names; of two things each has a line, which says it shorter where the screen has no room for all of it; and of
     * all three the ground stands at the end of the second.
     */
    public static List<Line> lines(InventoryNewsPayload news, int screenWidth) {
        boolean taken = !news.taken().kinds().isEmpty();
        boolean back = !news.back().kinds().isEmpty();
        boolean fell = news.fell() > 0;
        List<Line> lines = new ArrayList<>();
        if (taken != back && !fell) {
            lines.add(whole(lines, screenWidth, said(taken ? "taken" : "back").withStyle(ChatFormatting.GRAY)));
            lines.add(kinds(lines, screenWidth, Component.empty(), Component.empty(), taken ? news.taken() : news.back(), Component.empty()));
            return lines;
        }
        if (taken) {
            lines.add(kinds(lines, screenWidth, before("taken"), before("taken.short"), news.taken(), Component.empty()));
        }
        if (back) {
            lines.add(kinds(lines, screenWidth, before("back"), before("back.short"), news.back(), !taken || !fell ? Component.empty()
                    : Component.literal(", ").append(said("on_the_ground", Numbers.sent(news.fell())).withStyle(ChatFormatting.RED))));
        }
        if (fell && !(taken && back)) {
            lines.add(whole(lines, screenWidth, said("fell", Numbers.sent(news.fell())).withStyle(ChatFormatting.RED)));
        }
        return lines;
    }

    private static MutableComponent said(String key, Object... with) {
        return Component.translatable("gui.actualgenerators.inventory." + key, with);
    }

    private static Component before(String way) {
        return Component.empty().append(said(way).withStyle(ChatFormatting.GRAY)).append(" ");
    }

    private static Line whole(List<Line> above, int screenWidth, Component text) {
        return PadWindowText.aligned(row(above, screenWidth), Align.CENTRE, 0, Tone.LIGHT, text);
    }

    /**
     * As many of them as there is room for, the most of it first, and how many kinds more; of the last one left the name is cut.
     *
     * @param inShort what stands before them where not all of them fit behind the longer words
     */
    private static Line kinds(List<Line> above, int screenWidth, Component inFull, Component inShort, InventoryNewsPayload.Told told, Component after) {
        Component all = line(inFull, told, told.kinds().size(), null, after);
        List<Function<Component, Component>> forms = new ArrayList<>(List.of(ignored -> all));
        for (int shown = told.kinds().size(); shown > 0; shown--) {
            Component whole = line(inShort, told, shown, null, after);
            forms.add(ignored -> whole);
        }
        forms.add(cut -> line(inShort, told, 1, cut, after));
        return new Line(row(above, screenWidth), Align.CENTRE, 0, Tone.LIGHT, name(told.kinds().getFirst()).getString(), forms);
    }

    private static Component line(Component before, InventoryNewsPayload.Told told, int shown, @Nullable Component firstName, Component after) {
        MutableComponent line = Component.empty().append(before);
        for (int at = 0; at < shown; at++) {
            InventoryNewsPayload.Kind kind = told.kinds().get(at);
            line.append(at == 0 ? "" : ", ").append(said("kind", Numbers.sent(kind.count()), at == 0 && firstName != null ? firstName : name(kind)));
        }
        int more = told.kinds().size() - shown + told.more();
        if (more > 0) {
            line.append(", ").append(said("more", Numbers.sent(more)));
        }
        return line.append(after);
    }

    /** What an anvil named it, or its own name. */
    private static Component name(InventoryNewsPayload.Kind kind) {
        ItemStack stack = new ItemStack(kind.item());
        if (!kind.name().isEmpty()) {
            stack.set(DataComponents.CUSTOM_NAME, Component.literal(kind.name()));
        }
        return stack.getHoverName();
    }

    private static MachineLayout.Box row(List<Line> above, int screenWidth) {
        return new MachineLayout.Box("line " + (above.size() + 1), MARGIN, above.size() * ROW, screenWidth - 2 * MARGIN, MachineLayout.LINE_HEIGHT);
    }
}
