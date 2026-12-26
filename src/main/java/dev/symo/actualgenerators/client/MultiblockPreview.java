package dev.symo.actualgenerators.client;

import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity;
import net.minecraft.core.BlockPos;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Which controllers are showing a preview of the structure they want, and at what size. Client
 * only: the switch is a picture for the player building the thing; the size is a copy of the
 * controller's own, kept in step by the window while it is open. A controller drops out of the
 * map when its structure forms or it is gone ({@link MultiblockPreviewRenderer}).
 */
public final class MultiblockPreview {
    /** A box's three sizes, in the controller's terms. */
    public record Size(int width, int height, int depth) {
        public int get(MultiblockControllerBlockEntity.Extent extent) {
            return switch (extent) {
                case WIDTH -> width;
                case HEIGHT -> height;
                case DEPTH -> depth;
            };
        }

        public Size with(MultiblockControllerBlockEntity.Extent extent, int value) {
            return switch (extent) {
                case WIDTH -> new Size(value, height, depth);
                case HEIGHT -> new Size(width, value, depth);
                case DEPTH -> new Size(width, height, value);
            };
        }

        /** The smallest box the controller allows: the size a preview starts at. */
        public static Size smallest(MultiblockControllerBlockEntity controller) {
            return new Size(controller.minSize(MultiblockControllerBlockEntity.Extent.WIDTH),
                    controller.minSize(MultiblockControllerBlockEntity.Extent.HEIGHT),
                    controller.minSize(MultiblockControllerBlockEntity.Extent.DEPTH));
        }
    }

    private static final ByDimension<Map<BlockPos, Size>> SHOWN = new ByDimension<>(HashMap::new);
    /**
     * The controllers whose resize popover is up. Kept here, beside the hologram it switches
     * on and for as long: a window closed with the popover up left the hologram standing and
     * came back without the popover, so the outline went only after Resize and then Cancel
     * (Symo, 2026-12-18: "the resize menu should remember that it was open").
     */
    private static final ByDimension<Set<BlockPos>> RESIZING = new ByDimension<>(HashSet::new);

    private MultiblockPreview() {
    }

    public static boolean isShown(BlockPos controller) {
        return SHOWN.here().containsKey(controller);
    }

    public static @Nullable Size shown(BlockPos controller) {
        return SHOWN.here().get(controller);
    }

    public static void show(BlockPos controller, Size size) {
        SHOWN.here().put(controller.immutable(), size);
    }

    public static void hide(BlockPos controller) {
        SHOWN.here().remove(controller);
    }

    /** The ones in the dimension the player is in. */
    static Map<BlockPos, Size> all() {
        return SHOWN.here();
    }

    static void clear() {
        SHOWN.clear();
        RESIZING.clear();
    }

    static boolean isResizing(BlockPos controller) {
        return RESIZING.here().contains(controller);
    }

    static void setResizing(BlockPos controller, boolean resizing) {
        if (resizing) {
            RESIZING.here().add(controller.immutable());
        } else {
            RESIZING.here().remove(controller);
        }
    }
}
