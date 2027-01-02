package dev.symo.actualgenerators.storage;

import dev.symo.actualgenerators.machine.multiblock.MultiblockCasingBlock;

/**
 * One block of the band round a store's walls at half their height. It does nothing by itself: the store reads the
 * whole band when it looks at its box ({@link StoreBlockEntity}).
 */
public class StorageRingBlock extends MultiblockCasingBlock {
    private final StorageRing grade;

    public StorageRingBlock(Properties properties, StorageRing grade) {
        super(properties);
        this.grade = grade;
    }

    public StorageRing grade() {
        return grade;
    }
}
