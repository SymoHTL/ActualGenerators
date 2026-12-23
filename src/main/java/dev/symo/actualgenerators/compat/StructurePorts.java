package dev.symo.actualgenerators.compat;

import com.mojang.logging.LogUtils;
import dev.symo.actualgenerators.logistics.ForeignMachines;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

/**
 * One mod's multiblocks with their ports on blocks of their own: which structure a port is part
 * of, asked of that mod and never guessed by distance or by touching. Most of what a subclass
 * asks is not an API of its mod, so a version that moved it is said in the log once, and that
 * mod's ports are machines of their own from then on, as an unknown mod's are.
 */
public abstract class StructurePorts implements ForeignMachines {
    private static final Logger LOGGER = LogUtils.getLogger();
    private final String mod;
    private boolean moved;

    protected StructurePorts(String mod) {
        this.mod = mod;
    }

    /** {@link ForeignMachines#structureOf}, free to name the mod's classes. */
    protected abstract @Nullable BlockPos structure(Level level, BlockPos port);

    /** {@link ForeignMachines#fillsFromOutside}, free to name the mod's classes. */
    protected boolean fills(Level level, BlockPos pos, int tank) {
        return true;
    }

    /** {@link ForeignMachines#storeAt}, free to name the mod's classes. */
    protected BlockPos store(Level level, BlockPos port) {
        return port;
    }

    /** {@link ForeignMachines#isAltar}, free to name the mod's classes. */
    protected boolean altar(Level level, BlockPos structure) {
        return false;
    }

    @Override
    public final @Nullable BlockPos structureOf(Level level, BlockPos port) {
        if (moved) {
            return null;
        }
        try {
            return structure(level, port);
        } catch (LinkageError changed) {
            gone(changed);
            return null;
        }
    }

    @Override
    public final boolean fillsFromOutside(Level level, BlockPos pos, int tank) {
        if (moved) {
            return true;
        }
        try {
            return fills(level, pos, tank);
        } catch (LinkageError changed) {
            gone(changed);
            return true;
        }
    }

    @Override
    public final BlockPos storeAt(Level level, BlockPos port) {
        if (moved) {
            return port;
        }
        try {
            return store(level, port);
        } catch (LinkageError changed) {
            gone(changed);
            return port;
        }
    }

    @Override
    public final boolean isAltar(Level level, BlockPos structure) {
        if (moved) {
            return false;
        }
        try {
            return altar(level, structure);
        } catch (LinkageError changed) {
            gone(changed);
            return false;
        }
    }

    private void gone(LinkageError changed) {
        moved = true;
        LOGGER.warn("This version of {} is not the one the pads know: a pattern pushed through a pad sees each port of "
                + "its multiblocks as a machine of its own", mod, changed);
    }
}
