package dev.symo.actualgenerators.machine.multiblock;

/**
 * The glass of the stores' walls: clear in the middle, a steel frame round the edge of the whole
 * pane. It joins its own kind only ({@link #SURFACE}), so a window let into a casing wall is
 * framed, and like the rig's girders it draws no face against another of its kind.
 */
public class FluxGlassBlock extends LatticeBlock {
    public static final String SURFACE = "flux_glass";

    public FluxGlassBlock(Properties properties) {
        super(properties, SURFACE);
    }
}
