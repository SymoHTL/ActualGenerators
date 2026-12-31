package dev.symo.actualgenerators.client;

import net.minecraft.core.BlockPos;

import java.util.HashSet;
import java.util.Set;

/**
 * Which world machines show the box they work in, and which have their area popover up. Client
 * only, and kept over the closing of a window, as {@link MultiblockPreview} is: a player sets a
 * length, walks to the edge and comes back to the same open popover. A machine that is gone drops
 * out ({@link AreaPreviewRenderer}).
 */
final class AreaPreview {
    private static final ByDimension<Set<BlockPos>> SHOWN = new ByDimension<>(HashSet::new);
    private static final ByDimension<Set<BlockPos>> OPEN = new ByDimension<>(HashSet::new);

    private AreaPreview() {
    }

    static boolean isShown(BlockPos machine) {
        return SHOWN.here().contains(machine);
    }

    static void show(BlockPos machine) {
        SHOWN.here().add(machine.immutable());
    }

    static void hide(BlockPos machine) {
        SHOWN.here().remove(machine);
    }

    /** The ones in the dimension the player is in. Which box each has is asked of the machine as it is drawn. */
    static Set<BlockPos> all() {
        return SHOWN.here();
    }

    static boolean isOpen(BlockPos machine) {
        return OPEN.here().contains(machine);
    }

    static void setOpen(BlockPos machine, boolean open) {
        if (open) {
            OPEN.here().add(machine.immutable());
        } else {
            OPEN.here().remove(machine);
        }
    }

    static void clear() {
        SHOWN.clear();
        OPEN.clear();
    }
}
