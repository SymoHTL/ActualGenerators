package dev.symo.actualgenerators.world;

import dev.symo.actualgenerators.machine.LiveChunks;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;

/**
 * The edges of a pool that was taken away source by source ({@link FluidSource#take}): nobody was told of a hole, so once nothing is left
 * of the pool, what still flows in the area and around it looks at itself again, and runs dry. A slice a tick, as the looking goes.
 */
final class DryEdges {
    private int told;
    private boolean drained;

    /** A source went without a word. */
    void sourceWent() {
        drained = true;
    }

    /** A pass begins: whatever it finds goes first. */
    void passBegins() {
        told = 0;
    }

    void forget() {
        drained = false;
    }

    /** @return true while there is somebody left to tell */
    boolean tell(ServerLevel level, BoundingBox box, int budget) {
        if (!drained) {
            return false;
        }
        BoundingBox around = box.inflatedBy(1);
        int all = around.getXSpan() * around.getYSpan() * around.getZSpan();
        for (int looked = 0; looked < budget && told < all; looked++, told++) {
            BlockPos at = new BlockPos(around.minX() + told % around.getXSpan(),
                    around.minY() + told / (around.getXSpan() * around.getZSpan()),
                    around.minZ() + told / around.getXSpan() % around.getZSpan());
            FluidState there = LiveChunks.isThere(level, at) ? level.getFluidState(at) : Fluids.EMPTY.defaultFluidState();
            if (!there.isEmpty() && !there.isSource()) {
                level.scheduleTick(at, there.getType(), 1);
            }
        }
        drained = told < all;
        return drained;
    }
}
