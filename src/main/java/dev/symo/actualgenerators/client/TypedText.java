package dev.symo.actualgenerators.client;

import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.MultiLineEditBox;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;

import java.util.ArrayList;
import java.util.List;

/**
 * What a player has typed and not sent yet outlives a change of the game window's size, which makes
 * every box of a screen anew. A box is known again by what it is for, its message.
 */
final class TypedText {
    private record Typed(String box, String text, boolean focused) {
    }

    private TypedText() {
    }

    /** @param resize the screen's own, and whatever it opens again after it */
    static void keep(Screen screen, Runnable resize) {
        List<Typed> before = new ArrayList<>();
        for (GuiEventListener child : screen.children()) {
            if (child instanceof AbstractWidget box && textOf(box) != null) {
                before.add(new Typed(box.getMessage().getString(), textOf(box), screen.getFocused() == box));
            }
        }
        resize.run();
        for (GuiEventListener child : List.copyOf(screen.children())) {
            if (!(child instanceof AbstractWidget box) || textOf(box) == null) {
                continue;
            }
            String name = box.getMessage().getString();
            for (Typed typed : before) {
                if (typed.box.equals(name)) {
                    write(box, typed.text);
                    if (typed.focused) {
                        screen.setFocused(box);
                    }
                    before.remove(typed);
                    break;
                }
            }
        }
    }

    private static String textOf(AbstractWidget box) {
        return box instanceof EditBox line ? line.getValue() : box instanceof MultiLineEditBox lines ? lines.getValue() : null;
    }

    private static void write(AbstractWidget box, String text) {
        if (text.equals(textOf(box))) {
            return;
        }
        if (box instanceof EditBox line) {
            line.setValue(text);
        } else if (box instanceof MultiLineEditBox lines) {
            lines.setValue(text);
        }
    }
}
