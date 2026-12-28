package dev.symo.actualgenerators.machine;

import net.minecraft.nbt.CompoundTag;

/**
 * A count, a rate or a number of ticks out of a save, where less than nothing is damage and reads as nothing. A window cuts its
 * bars and pictures by such figures, and a progress of minus two billion is a machine that works for three years.
 */
public final class SavedCount {
    private SavedCount() {
    }

    public static int of(CompoundTag tag, String key) {
        return Math.max(0, tag.getInt(key));
    }

    public static long ofLong(CompoundTag tag, String key) {
        return Math.max(0, tag.getLong(key));
    }
}
