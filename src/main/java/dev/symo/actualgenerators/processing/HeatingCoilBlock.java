package dev.symo.actualgenerators.processing;

import dev.symo.actualgenerators.machine.multiblock.MultiblockCasingBlock;

import java.util.function.IntSupplier;

/**
 * What stands in an Electric Blast Furnace's coil courses. Its grade is the heat it gives, and the
 * furnace runs at its worst coil's: the coil is the furnace's upgrade (Symo, 2026-12-09, call 3).
 * The heat is server config ({@code electric_blast_furnace.copperCoilHeat} and on).
 */
public class HeatingCoilBlock extends MultiblockCasingBlock {
    private final IntSupplier heat;

    public HeatingCoilBlock(Properties properties, IntSupplier heat) {
        super(properties);
        this.heat = heat;
    }

    public int heat() {
        return heat.getAsInt();
    }
}
