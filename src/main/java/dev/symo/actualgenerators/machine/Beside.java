package dev.symo.actualgenerators.machine;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.capabilities.BlockCapability;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.capabilities.ICapabilityInvalidationListener;
import org.jetbrains.annotations.Nullable;

/**
 * What stands past each face of a machine and what it takes or gives there: looked up once and kept, for a machine running flat out
 * asks every tick.
 *
 * <p>Most faces of a machine look at nothing. That is one mark here, and one ear a face for the day it changes, where a lookup of
 * NeoForge's own for every face and kind was a kilobyte a machine. Gate: {@code MachineMemoryTests}.
 */
final class Beside implements ICapabilityInvalidationListener {
    private static final int SIDES = Direction.values().length;
    private static final int KINDS = TransferKind.material().length;

    /** Run when a neighbour that was asked is another one, or is there now; its chunk coming or going counts. */
    private final Runnable changed;
    /** The faces this is told about, a bit each. */
    private int heard;
    /** Where there was nothing at the last look, a bit for each kind and face. */
    private int nothing;
    /** What is there, by kind and face; made for the first neighbour that has something. */
    private @Nullable BlockCapabilityCache<?, @Nullable Direction> @Nullable [] found;

    Beside(Runnable changed) {
        this.changed = changed;
    }

    /** What the block past {@code side} of the machine at {@code pos} offers of this kind, or null. */
    @SuppressWarnings("unchecked")
    <T> @Nullable T ask(TransferKind kind, BlockCapability<T, @Nullable Direction> door, ServerLevel level, BlockPos pos, Direction side) {
        int at = kind.ordinal() * SIDES + side.ordinal();
        if ((nothing & 1 << at) != 0) {
            return null;
        }
        if (found != null && found[at] != null) {
            return ((BlockCapabilityCache<T, @Nullable Direction>) found[at]).getCapability();
        }
        BlockPos there = pos.relative(side);
        // As in NeoForge's own lookup a chunk that is away has nothing, and coming back it says so; so has one that is still being read.
        T theirs = LiveChunks.isThere(level, there) ? level.getCapability(door, there, side.getOpposite()) : null;
        if (theirs == null) {
            nothing |= 1 << at;
            if ((heard & 1 << side.ordinal()) == 0) {
                heard |= 1 << side.ordinal();
                level.registerCapabilityListener(there, this);
            }
            return null;
        }
        if (found == null) {
            found = new BlockCapabilityCache[KINDS * SIDES];
        }
        BlockCapabilityCache<T, @Nullable Direction> cache =
                BlockCapabilityCache.create(door, level, there, side.getOpposite(), () -> true, changed);
        found[at] = cache;
        return cache.getCapability();
    }

    /** Asks the block past this face anew the next time. */
    void forget(Direction side) {
        for (int at = side.ordinal(); at < KINDS * SIDES; at += SIDES) {
            nothing &= ~(1 << at);
            if (found != null) {
                found[at] = null;
            }
        }
    }

    /** Something changed past one of the faces that had nothing. Which one is not said, so all of them are asked again. */
    @Override
    public boolean onInvalidate() {
        if (nothing != 0) {
            nothing = 0;
            changed.run();
        }
        return true;
    }
}
