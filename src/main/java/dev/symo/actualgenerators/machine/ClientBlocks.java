package dev.symo.actualgenerators.machine;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.Predicate;

/**
 * The block entities of one kind that a client has, kept as they come and go, so that nothing looks through chunks for
 * them. For the client's thread only.
 *
 * <p>Not each of them says that it goes: a client that is told of a smaller view distance (the render distance, in a world
 * of one's own) drops the chunks beyond it without a word to what stands in them, and once such a chunk is sent again a
 * second one stands at the same place. So one is given out only while it is the one its level has there, and none is
 * kept from being forgotten.
 */
public final class ClientBlocks<T extends BlockEntity> {
    private final Set<T> known = Collections.newSetFromMap(new WeakHashMap<>());

    public void add(T entity) {
        known.add(entity);
    }

    public void remove(T entity) {
        known.remove(entity);
    }

    /** Those that stand in this level now. */
    public List<T> in(Level level) {
        return in(level, pos -> true);
    }

    /** Those of one class. That is asked first: what draws one kind of multiblock in every frame has all the others to pass over. */
    public <K extends T> List<K> in(Level level, Class<K> kind) {
        List<K> found = new ArrayList<>();
        for (T entity : known) {
            if (kind.isInstance(entity) && entity.getLevel() == level && LiveChunks.stands(entity)) {
                found.add(kind.cast(entity));
            }
        }
        return found;
    }

    /** Those of them at the places asked for. The place is asked first: a base has thousands of pads, and most are far away. */
    public List<T> in(Level level, Predicate<BlockPos> where) {
        List<T> found = new ArrayList<>();
        for (T entity : known) {
            if (entity.getLevel() == level && where.test(entity.getBlockPos()) && LiveChunks.stands(entity)) {
                found.add(entity);
            }
        }
        return found;
    }
}
