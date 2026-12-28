package dev.symo.actualgenerators.client;

import dev.symo.actualgenerators.menu.InventoryNewsText;
import dev.symo.actualgenerators.menu.PadWindowText;
import dev.symo.actualgenerators.network.InventoryNewsPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.toasts.Toast;
import net.minecraft.client.gui.components.toasts.ToastComponent;

/**
 * What was taken out of the player's inventory and what came back, at the top right, over whatever window is open: the
 * action bar lies behind it. What it says and where is {@link InventoryNewsText}'s. The newest is the only one there.
 */
final class InventoryToast implements Toast {
    private InventoryNewsText.Toast shown;
    /** The game gives a toast its places once, as it comes in; none while it still waits for them. */
    private int places;
    private boolean isNew = true;
    private boolean over;
    private long since;

    private InventoryToast(InventoryNewsText.Toast shown) {
        this.shown = shown;
    }

    static void show(InventoryNewsPayload news) {
        InventoryNewsText.Toast next = InventoryNewsText.of(news);
        ToastComponent toasts = Minecraft.getInstance().getToasts();
        InventoryToast before = toasts.getToast(InventoryToast.class, NO_TOKEN);
        if (before != null && !before.over && (before.places == 0 || before.places >= next.places())) {
            before.shown = next;
            before.isNew = true;
            return;
        }
        if (before != null) {
            // Too few places for what is new: that one goes, and this one comes in where there is room.
            before.over = true;
        }
        toasts.addToast(new InventoryToast(next));
    }

    @Override
    public Visibility render(GuiGraphics graphics, ToastComponent toasts, long sinceVisible) {
        if (isNew) {
            isNew = false;
            since = sinceVisible;
        }
        places = Math.max(places, shown.places());
        Chrome.panel(graphics, 0, 0, width(), shown.height());
        for (InventoryNewsText.Picture picture : shown.pictures()) {
            graphics.renderItem(picture.stack(), picture.box().x(), picture.box().y());
        }
        for (PadWindowText.Line line : shown.lines()) {
            Chrome.drawLine(graphics, toasts.getMinecraft().font, 0, 0, line);
        }
        return !over && sinceVisible - since < InventoryNewsText.SHOWN_MILLIS * toasts.getNotificationDisplayTimeMultiplier()
                ? Visibility.SHOW : Visibility.HIDE;
    }

    @Override
    public int width() {
        return InventoryNewsText.WIDTH;
    }

    @Override
    public int height() {
        return shown.height();
    }

    @Override
    public int slotCount() {
        return shown.places();
    }
}
