package dev.symo.actualgenerators.machine.multiblock;

/**
 * A block in the wall of a multiblock that adds something to the machine: it stands where a casing would, is put there as a
 * hatch is, and the controller that takes it ({@link MultiblockControllerBlockEntity#acceptsAddOn}) finds it in the same walk
 * that finds the hatches ({@link MultiblockControllerBlockEntity.Structure#addOns}). It has no block entity and never ticks:
 * what it adds is the controller's to do. One of a kind is enough, a second does nothing.
 */
public class AddOnBlock extends MultiblockCasingBlock {
    public AddOnBlock(Properties properties) {
        super(properties);
    }
}
