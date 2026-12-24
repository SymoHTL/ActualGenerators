package dev.symo.actualgenerators.compat.oritech;

import dev.symo.actualgenerators.compat.StructurePorts;
import dev.symo.actualgenerators.logistics.WholePush;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;
import rearth.oritech.block.entity.MachineCoreEntity;

/**
 * Oritech's large machines: the Machine Cores round a controller hand on to it, so a pad on a
 * core is a pad on the controller. A core that is in no machine is a block of its own. Loaded
 * only behind {@code ModList.isLoaded("oritech")}.
 */
public final class OritechCompat extends StructurePorts {
    private OritechCompat() {
        super("Oritech");
    }

    public static void init() {
        WholePush.ask(new OritechCompat());
    }

    @Override
    protected boolean port(Level level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof MachineCoreEntity;
    }

    @Override
    protected @Nullable BlockPos structure(Level level, BlockPos port) {
        return level.getBlockEntity(port) instanceof MachineCoreEntity core && core.isEnabled() ? core.getControllerPos() : null;
    }

    /** A core has no slot and no tank: every one of a machine's cores shows its controller's. */
    @Override
    protected BlockPos store(Level level, BlockPos port) {
        BlockPos controller = structure(level, port);
        return controller == null ? port : controller;
    }
}
