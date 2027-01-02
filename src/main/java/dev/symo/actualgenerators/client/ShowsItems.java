package dev.symo.actualgenerators.client;

import net.minecraft.client.renderer.Rect2i;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/** A window that shows items where it has no slots: a recipe viewer is told what lies under the mouse, and its recipe is a key press away as on any slot. */
public interface ShowsItems {
    @Nullable ItemStack itemAt(double mouseX, double mouseY);

    /** Where on the screen that item is. */
    Rect2i areaAt(double mouseX, double mouseY);

    /** Whether something lies over all of it right now. */
    default boolean isCovered() {
        return false;
    }
}
