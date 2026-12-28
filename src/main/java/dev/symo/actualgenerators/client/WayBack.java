package dev.symo.actualgenerators.client;

import dev.symo.actualgenerators.menu.Icons;
import dev.symo.actualgenerators.menu.MachineLayout;
import dev.symo.actualgenerators.menu.WindowColours;
import dev.symo.actualgenerators.menu.Windows;
import dev.symo.actualgenerators.network.WindowBackPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * The way back from a window that was opened out of another one: Escape, and the key in the header's first place, where
 * a window opened by itself has its picture. The server knows the way ({@link Windows}).
 */
final class WayBack {
    /** How long a window waits for the one before it: a key pressed in between would close that one unseen. */
    private static final long PATIENCE_MILLIS = 1_000;

    private static int asked = -1;
    private static long askedAt;

    private WayBack() {
    }

    static boolean leads(AbstractContainerMenu menu) {
        Minecraft minecraft = Minecraft.getInstance();
        return Windows.leadsBack(menu) && minecraft.player != null && !minecraft.player.isSpectator();
    }

    /** @return whether there is a window to go back to, and the server has been asked for it */
    static boolean go(AbstractContainerMenu menu) {
        if (!leads(menu)) {
            return false;
        }
        if (!isWaiting(menu)) {
            asked = menu.containerId;
            askedAt = Util.getMillis();
            PacketDistributor.sendToServer(new WindowBackPayload(menu.containerId));
        }
        return true;
    }

    static boolean isWaiting(AbstractContainerMenu menu) {
        return asked == menu.containerId && Util.getMillis() - askedAt < PATIENCE_MILLIS;
    }

    // ------------------------------------------------------------------ the key

    static void draw(GuiGraphics graphics, int left, int top, MachineLayout.Box place, int mouseX, int mouseY) {
        Chrome.iconButton(graphics, left, top, place, WindowColours.KEY, Icons.BACK, mouseX, mouseY);
    }

    static boolean isOver(AbstractContainerMenu menu, int left, int top, MachineLayout.@Nullable Box place, double mouseX, double mouseY) {
        return place != null && leads(menu) && Chrome.isOver(mouseX, mouseY, left, top, place);
    }

    static List<Component> tooltip() {
        return List.of(Component.translatable("gui.actualgenerators.window.back"),
                Component.translatable("gui.actualgenerators.window.back.hint").withStyle(ChatFormatting.GRAY));
    }

    /** A click on the key. */
    static void press(AbstractContainerMenu menu) {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
        go(menu);
    }
}
