package dev.symo.actualgenerators.storage;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Who keeps what it read of a store and looks again only every so often. A class under {@code compat/} says once at start how
 * its mod is told to look now; whatever reads the slots each time needs none of this, and nothing here names a mod.
 */
public final class StoreReaders {
    /** How one mod's block beside a door of a store is told that the store shows something else. */
    @FunctionalInterface
    public interface Reader {
        void lookAgain(ServerLevel level, BlockPos beside);
    }

    private static final List<Reader> READERS = new CopyOnWriteArrayList<>();

    private StoreReaders() {
    }

    public static void tell(Reader reader) {
        READERS.add(reader);
    }

    /** @param beside a place in a chunk that is there, in front of a door something comes out of */
    static void lookAgain(ServerLevel level, BlockPos beside) {
        for (Reader reader : READERS) {
            reader.lookAgain(level, beside);
        }
    }
}
