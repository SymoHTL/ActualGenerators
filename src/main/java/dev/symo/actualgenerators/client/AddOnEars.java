package dev.symo.actualgenerators.client;

import dev.symo.actualgenerators.menu.AddOnTabs;
import dev.symo.actualgenerators.storage.StoreAddOn;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** The tabs of a store's add-ons beside its own window and beside each of theirs: a picture each, the open one's lit. */
final class AddOnEars {
    private AddOnEars() {
    }

    /** Among the window's grounds. */
    static void draw(GuiGraphics graphics, int left, int top, AddOnTabs menu, int accent, int mouseX, int mouseY) {
        for (StoreAddOn kind : menu.addOns()) {
            Chrome.bayTab(graphics, left, top, menu.addOnTab(kind), AddOnTabs.icon(kind), kind == menu.opened(), accent,
                    Chrome.isOver(mouseX, mouseY, left, top, menu.addOnTab(kind)));
        }
    }

    static @Nullable StoreAddOn at(int left, int top, AddOnTabs menu, double mouseX, double mouseY) {
        return menu.addOnAt(mouseX - left, mouseY - top);
    }

    /** What is under the mouse, or nothing. */
    static List<Component> tooltip(int left, int top, AddOnTabs menu, double mouseX, double mouseY) {
        StoreAddOn kind = at(left, top, menu, mouseX, mouseY);
        return kind == null ? List.of() : kind == menu.opened() ? List.of(kind.title())
                : List.of(kind.title(), Component.translatable("gui.actualgenerators.add_on.tab.hint").withStyle(ChatFormatting.GRAY));
    }

    /** @return whether the click was on one of them */
    static boolean click(Minecraft minecraft, int containerId, int left, int top, AddOnTabs menu, double mouseX, double mouseY) {
        StoreAddOn kind = at(left, top, menu, mouseX, mouseY);
        if (kind != null && kind != menu.opened()) {
            Chrome.press(minecraft, containerId, AddOnTabs.button(kind));
        }
        return kind != null;
    }
}
