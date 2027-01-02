package dev.symo.actualgenerators.hole;

import dev.symo.actualgenerators.machine.multiblock.MultiblockCasingBlock;

/** One of the eight corners of a Containment Cell, which hold its force field up between them; the upper four hang in the air. */
public class ContainmentProjectorBlock extends MultiblockCasingBlock implements CellPart {
    public ContainmentProjectorBlock(Properties properties) {
        super(properties);
    }
}
