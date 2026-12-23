package dev.symo.actualgenerators.logistics;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * What another mod knows about its machines and a block's capabilities do not say, asked by
 * {@link WholePush} while it looks for the one machine a pattern goes into. A mod's own class
 * under {@code compat/} answers it ({@link WholePush#ask}); without one every block is a machine
 * of its own and every empty tank takes what it calls valid.
 */
public interface ForeignMachines {
    /**
     * The position that stands for the whole structure this block is a port of, the same for
     * every port of it and for no port of another; null for a block that is no port of a
     * standing structure of that mod.
     */
    @Nullable BlockPos structureOf(Level level, BlockPos port);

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

    /**
     * Whether this structure works one recipe at a time out of all its ports together, one item
     * in each: a crafting altar. Such a machine takes a pattern only while it is empty, and no
     * more than one item goes into a port that is not the block that stands for the structure.
     */
    default boolean isAltar(Level level, BlockPos structure) {
        return false;
    }
}
