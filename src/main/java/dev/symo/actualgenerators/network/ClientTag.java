package dev.symo.actualgenerators.network;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

/**
 * How big a tag may be that a client is sent. A client reads 2 MiB of one at most, as {@link CompoundTag#sizeInBytes} counts,
 * and throws itself out at more. What a block tells of itself goes with its chunk, so a player who stands near such a block
 * is thrown out again each time they join.
 */
public final class ClientTag {
    /** The most of it, a quarter under what a client reads. */
    public static final int MOST = 3 << 19;

    private ClientTag() {
    }

    public static boolean fits(CompoundTag tag) {
        return tag.sizeInBytes() <= MOST;
    }

    /**
     * What a block tells of itself, cut to what a client can read: the biggest of it is left out until the rest fits. That is what
     * lies in its slots, a book or a box with a great deal in it, and an open window is told of its slots by itself.
     */
    public static CompoundTag fitted(CompoundTag told) {
        while (!fits(told)) {
            String biggest = null;
            int most = -1;
            for (String key : told.getAllKeys()) {
                Tag value = told.get(key);
                int size = value == null ? 0 : value.sizeInBytes();
                if (size > most) {
                    most = size;
                    biggest = key;
                }
            }
            told.remove(biggest);
        }
        return told;
    }
}
