package dev.symo.actualgenerators.world;

import dev.symo.actualgenerators.machine.LeftAlone;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;

/**
 * The places of an area its placer may not touch. Claims go by the chunk, so a few of them stand for
 * all of theirs, each chunk for as long as its own refusals last.
 */
public final class RefusedPlaces {
    public static final int A_CHUNK = 3;

    private final LeftAlone places = new LeftAlone();
    private final Long2IntOpenHashMap inChunk = new Long2IntOpenHashMap();

    public void add(long now, BlockPos pos) {
        places.add(now, pos.asLong());
        inChunk.addTo(ChunkPos.asLong(pos), 1);
    }

    public boolean has(long now, long pos) {
        return !places.isEmpty() && (places.has(now, pos) || isWhole(ChunkPos.asLong(BlockPos.of(pos))));
    }

    /** Whether that very place was refused, whatever its chunk did. */
    public boolean hasPlace(long now, long pos) {
        return places.has(now, pos);
    }

    /** Whether a chunk refused often enough to be left alone altogether. */
    public boolean isWhole(long chunk) {
        return inChunk.get(chunk) >= A_CHUNK;
    }

    /** Lets go of what is old enough to be asked about again. */
    public void forgetOld(long now) {
        places.forgetOld(now);
        inChunk.clear();
        places.forEach(pos -> inChunk.addTo(ChunkPos.asLong(BlockPos.of(pos)), 1));
    }

    public boolean isEmpty() {
        return places.isEmpty();
    }

    public void clear() {
        places.clear();
        inChunk.clear();
    }
}
