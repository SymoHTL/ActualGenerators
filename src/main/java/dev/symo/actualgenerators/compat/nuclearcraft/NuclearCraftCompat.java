package dev.symo.actualgenerators.compat.nuclearcraft;

import dev.symo.actualgenerators.compat.StructurePorts;
import dev.symo.actualgenerators.logistics.WholePush;
import igentuman.nc.block_entity.MultiblockControllerBE;
import igentuman.nc.block_entity.MultiblockPortBE;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * NuclearCraft's reactors, accelerators and chambers: a port of a standing one hands on to its
 * controller. Loaded only behind {@code ModList.isLoaded("nuclearcraft")}.
 */
public final class NuclearCraftCompat extends StructurePorts {
    private NuclearCraftCompat() {
        super("NuclearCraft");
    }

    public static void init() {
        WholePush.ask(new NuclearCraftCompat());
    }

    @Override
    protected boolean port(Level level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof MultiblockPortBE;
    }

    @Override
    protected @Nullable BlockPos structure(Level level, BlockPos port) {
        if (!(level.getBlockEntity(port) instanceof MultiblockPortBE entity)) {
            return null;
        }
        MultiblockControllerBE controller = entity.controller();
        return controller != null && controller.structureFormed() ? controller.getBlockPos() : null;
    }
}
