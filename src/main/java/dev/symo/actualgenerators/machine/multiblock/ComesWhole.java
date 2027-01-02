package dev.symo.actualgenerators.machine.multiblock;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

/**
 * A block of a structure that is one item. It has every hatch it will ever have, so none goes into it from the hand, and none that is in it
 * comes out ({@link HatchBlockEntity#isBuiltIn}).
 */
public interface ComesWhole {
    /** Whether the block there came with such a structure, its hatches included. */
    static boolean isAt(Level level, BlockPos pos) {
        return level.getBlockState(pos).getBlock() instanceof ComesWhole || level.getBlockEntity(pos) instanceof HatchBlockEntity hatch && hatch.isBuiltIn();
    }
}
