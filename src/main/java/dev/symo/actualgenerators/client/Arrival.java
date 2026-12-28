package dev.symo.actualgenerators.client;

import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;

/**
 */
final class Arrival {
    private static final long LASTS_MILLIS = 80;
    private static final int RISES = 8;
    /** A window opened within this of the last one's end takes its place. */
    private static final long CHANGEOVER_MILLIS = 250;

    private static long lastLeft;

    private boolean came;
    private boolean rising;
    private long since = -1;

    /** It is on the screen; again when a dialog over it is gone. */
    void comes() {
        rising = !came && Util.getMillis() - lastLeft > CHANGEOVER_MILLIS;
        came = true;
    }

    static void leaves() {
        lastLeft = Util.getMillis();
    }

    /** How far under its place it is this frame. */
    private float below() {
        if (!rising) {
            return 0;
        }
        long now = Util.getMillis();
        if (since < 0) {
            // From its first frame on, which may take a while.
            since = now;
        }
        float left = 1 - (now - since) / (float) LASTS_MILLIS;
        rising = left > 0;
        return rising ? RISES * left * left : 0;
    }

    void draw(GuiGraphics graphics, Runnable window) {
        float below = below();
        graphics.pose().pushPose();
        graphics.pose().translate(0, below, 0);
        moved = below;
        window.run();
        moved = 0;
        graphics.pose().popPose();
    }

    private float moved;

    /** What fills the screen behind the window does not move with it. */
    void still(GuiGraphics graphics, Runnable background) {
        graphics.pose().pushPose();
        graphics.pose().translate(0, -moved, 0);
        background.run();
        graphics.pose().popPose();
    }
}
