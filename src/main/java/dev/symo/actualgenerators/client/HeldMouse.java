package dev.symo.actualgenerators.client;

import dev.symo.actualgenerators.menu.MachineLayout;
import dev.symo.actualgenerators.menu.ScrollTrack;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.events.ContainerEventHandler;
import net.minecraft.client.gui.components.events.GuiEventListener;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;

/**
 * What goes on for as long as the mouse is held, in every window of ours: a scrollbar being pulled, or a text being
 * chosen. A window draws its bars through {@link #scrollbar} and has nothing more to do: {@link WindowScreen},
 * {@link SlotlessScreen} and {@link DialogScreen} bring the clicks here. Gate {@code checkWindowsShareTheirParts}.
 */
final class HeldMouse {
    /** A box to type in that chooses text with the mouse. */
    interface Text {
        /** Whether the press that is still held was on it. */
        boolean isHeld();

        void pull(double mouseX, double mouseY);

        void letGo();
    }

    private record Bar(MachineLayout.Box box, int left, int top, ScrollTrack track, int first, IntConsumer to) {
        double down(double mouseY) {
            return mouseY - top - box.y();
        }
    }

    /**
     * Whether the keys go to another part of the window by this. The game gives them to whatever was clicked, after the click, and
     * takes them from it first when it has them already: a box let go of the text the mouse had just taken hold of.
     */
    static boolean isNew(ContainerEventHandler window, @Nullable GuiEventListener next) {
        return next != window.getFocused() || next != null && !next.isFocused();
    }

    /** A thin bar takes the click this wide. */
    private static final int GRIP = 12;

    /** The bars of the frame that is being drawn, or was drawn last. */
    private final List<Bar> bars = new ArrayList<>();
    /** The bar that is pulled, by its box's name; a list that is redrawn has another bar of the same name. */
    private @Nullable String pulled;
    private int from;
    private double pressedAt;
    private double pointer;
    private int told;

    /** A new frame begins, and its bars with it. */
    void frame() {
        bars.clear();
    }

    /**
     * Where in a list its window stands; nothing for a list that fits.
     *
     * @param first the first line shown, of {@code total} with {@code shown} in sight
     * @param to    hears of every line it is pulled or paged to
     */
    void scrollbar(GuiGraphics graphics, int left, int top, MachineLayout.Box box, int first, int total, int shown, IntConsumer to) {
        ScrollTrack track = new ScrollTrack(box.height(), total, shown);
        if (track.last() == 0) {
            return;
        }
        bars.add(new Bar(box, left, top, track, first, to));
        double down = box.name().equals(pulled) ? track.pulledTop(from, pointer - pressedAt) : track.top(first);
        Paint.well(graphics, left + box.x(), top + box.y(), box.width(), box.height());
        Paint.key(graphics, left + box.x(), top + box.y() + (int) Math.round(down), box.width(), track.thumb(), Chrome.ACCENT, box.name().equals(pulled));
    }

    /** Whether the mouse is on a bar as it is drawn. */
    boolean isOnBar(double mouseX, double mouseY) {
        return barAt(mouseX, mouseY, 0) != null;
    }

    private @Nullable Bar barAt(double mouseX, double mouseY, int margin) {
        for (Bar bar : bars) {
            int wider = Math.min(margin, Math.max(0, GRIP - bar.box.width()) / 2);
            double x = mouseX - bar.left - bar.box.x();
            if (x >= -wider && x < bar.box.width() + wider && bar.down(mouseY) >= 0 && bar.down(mouseY) < bar.box.height()) {
                return bar;
            }
        }
        return null;
    }

    /** A click on a bar, or close beside one: on the thumb it takes hold, in the track it goes a page on and takes hold there. */
    boolean press(double mouseX, double mouseY, int button) {
        Bar bar = button == 0 ? barAt(mouseX, mouseY, GRIP) : null;
        if (bar == null) {
            return false;
        }
        pulled = bar.box.name();
        pressedAt = pointer = mouseY;
        from = told = bar.track.paged(bar.first, bar.down(mouseY));
        if (from != bar.first) {
            bar.to.accept(from);
        }
        return true;
    }

    /** However far beside the bar the mouse is by now. */
    boolean drag(@Nullable GuiEventListener focused, double mouseX, double mouseY, int button) {
        if (button != 0) {
            return false;
        }
        if (pulled != null) {
            pointer = mouseY;
            for (Bar bar : bars) {
                int first = bar.track.pulled(from, pointer - pressedAt);
                if (bar.box.name().equals(pulled) && first != told) {
                    told = first;
                    bar.to.accept(first);
                }
            }
            return true;
        }
        if (focused instanceof Text text && text.isHeld()) {
            text.pull(mouseX, mouseY);
            return true;
        }
        return false;
    }

    /** @return whether something was held, which is all this release was for: nothing the cursor carries is put down by it */
    boolean release(@Nullable GuiEventListener focused, int button) {
        if (button != 0) {
            return false;
        }
        boolean held = pulled != null;
        pulled = null;
        if (focused instanceof Text text && text.isHeld()) {
            text.letGo();
            held = true;
        }
        return held;
    }
}
