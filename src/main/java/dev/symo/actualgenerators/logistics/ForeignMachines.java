package dev.symo.actualgenerators.logistics;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 */
public interface ForeignMachines {
    /**
     * The position that stands for the whole structure this block is a port of, the same for
     * every port of it and for no port of another; null for a block that is no port of a
     * standing structure of that mod.
     */
    @Nullable BlockPos structureOf(Level level, BlockPos port);

    /**
     * Whether the block is a port of that mod's multiblocks, its structure standing or not. While
     * it does not, a wall missing or a chunk not loaded, the port is no block of a setup.
     */
    boolean isPort(Level level, BlockPos pos);

    /**
     * Whether a pipe may fill this tank of the block, as the block's fluid handler numbers its
     * tanks: a machine's output tank is empty and valid for everything and takes nothing. True
     * for a block the mod does not know.
     */
    boolean fillsFromOutside(Level level, BlockPos pos, int tank);

    /**
     * The block whose own slots and tanks this port shows, where a port has none of its own:
     * two such ports are two ways into one store. The port itself everywhere else.
     */
    default BlockPos storeAt(Level level, BlockPos port) {
        return port;
    }
}
