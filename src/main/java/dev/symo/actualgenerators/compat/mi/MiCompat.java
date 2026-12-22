package dev.symo.actualgenerators.compat.mi;

import aztech.modern_industrialization.inventory.ConfigurableFluidStack;
import aztech.modern_industrialization.machines.MachineBlockEntity;
import aztech.modern_industrialization.machines.multiblocks.HatchBlockEntity;
import aztech.modern_industrialization.machines.multiblocks.ShapeMatcher;
import aztech.modern_industrialization.machines.multiblocks.world.ChunkEventListener;
import aztech.modern_industrialization.machines.multiblocks.world.ChunkEventListeners;
import com.mojang.logging.LogUtils;
import dev.symo.actualgenerators.logistics.ForeignMachines;
import dev.symo.actualgenerators.logistics.WholePush;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

import java.util.List;
import java.util.Set;

/**
 * Modern Industrialization's machines, as a pattern pushed through the pads needs to know them:
 * the hatches of one standing multiblock are one machine (Symo's pick of 2026-12-22,
 * {@code design/pads-and-ae2-patterns.md}), and a machine's output tanks take nothing. Loaded
 * only behind {@code ModList.isLoaded("modern_industrialization")}.
 *
 * <p>A hatch there does not know its controller. The controller's shape matcher listens to the
 * chunks its shape spans and knows its hatches, so a hatch's structure is found among the
 * matchers of the hatch's own chunk, a handful at most. None of this is an API of that mod: a
 * version of it that moved something is said in the log once, and its hatches are machines of
 * their own again, as another mod's are.
 */
public final class MiCompat implements ForeignMachines {
    private static final Logger LOGGER = LogUtils.getLogger();
    private boolean moved;

    private MiCompat() {
    }

    public static void init() {
        WholePush.ask(new MiCompat());
    }

    @Override
    public @Nullable BlockPos structureOf(Level level, BlockPos port) {
        if (moved) {
            return null;
        }
        try {
            if (!(level.getBlockEntity(port) instanceof HatchBlockEntity hatch) || !hatch.isMatched()) {
                return null;
            }
            Set<ChunkEventListener> listeners = ChunkEventListeners.listeners.get(level, new ChunkPos(port));
            if (listeners == null) {
                return null;
            }
            for (ChunkEventListener listener : listeners) {
                if (listener instanceof ShapeMatcher shape && shape.isMatchSuccessful()
                        && shape.getMatchedHatches().contains(hatch)) {
                    return lowestOf(shape.getMatchedHatches());
                }
            }
            return null;
        } catch (LinkageError changed) {
            gone(changed);
            return null;
        }
    }

    @Override
    public boolean fillsFromOutside(Level level, BlockPos pos, int tank) {
        if (moved) {
            return true;
        }
        try {
            if (!(level.getBlockEntity(pos) instanceof MachineBlockEntity machine)) {
                return true;
            }
            List<ConfigurableFluidStack> tanks = machine.getInventory().getFluidStacks();
            return tank >= tanks.size() || tanks.get(tank).canPipesInsert();
        } catch (LinkageError changed) {
            gone(changed);
            return true;
        }
    }

    /** One position for a structure, the same whichever of its hatches is asked: no hatch is in two. */
    private static BlockPos lowestOf(List<HatchBlockEntity> hatches) {
        BlockPos lowest = hatches.getFirst().getBlockPos();
        for (HatchBlockEntity hatch : hatches) {
            if (hatch.getBlockPos().compareTo(lowest) < 0) {
                lowest = hatch.getBlockPos();
            }
        }
        return lowest;
    }

    private void gone(LinkageError changed) {
        moved = true;
        LOGGER.warn("This version of Modern Industrialization is not the one the pads know: a pattern pushed through "
                + "a pad sees each hatch of its multiblocks as a machine of its own", changed);
    }
}
