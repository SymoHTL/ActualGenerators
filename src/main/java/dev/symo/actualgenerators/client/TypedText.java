package dev.symo.actualgenerators.client;

import dev.symo.actualgenerators.ActualGenerators;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.MultiLineEditBox;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ScreenEvent;

import java.util.ArrayList;
import java.util.List;

/**
 * What a player has typed and not sent yet outlives a change of the game window's size and a look at a recipe, both of
 * which make every box of a screen anew ({@code repositionElements}). A box is known again by what it is for, its message.
 */
@EventBusSubscriber(modid = ActualGenerators.MODID, value = Dist.CLIENT)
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

    /**
     * A key pressed while something is typed in a window of ours is the box's. A recipe viewer hears it first and stays out only
     * of boxes of one line it finds in the screen: an R in the middle of an item's data opened recipes over the window. With
     * Ctrl held only what the game does with text is the box's, so the viewer's own search is still a key away.
     */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    static void onKey(ScreenEvent.KeyPressed.Pre event) {
        Screen screen = event.getScreen();
        if (!(screen instanceof TurnedButtons.Window) || !(screen.getFocused() instanceof AbstractWidget box) || textOf(box) == null
                || !screen.children().contains(box)) {
            return;
        }
        int key = event.getKeyCode();
        if (Screen.hasControlDown() && !Screen.isCopy(key) && !Screen.isCut(key) && !Screen.isPaste(key) && !Screen.isSelectAll(key)) {
            return;
        }
        if (screen.keyPressed(key, event.getScanCode(), event.getModifiers())) {
            event.setCanceled(true);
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
