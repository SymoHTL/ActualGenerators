package dev.symo.actualgenerators.compat.draconicevolution;

import com.brandon3055.draconicevolution.blocks.tileentity.TileFusionCraftingCore;
import com.brandon3055.draconicevolution.blocks.tileentity.TileFusionCraftingInjector;
import dev.symo.actualgenerators.compat.StructurePorts;
import dev.symo.actualgenerators.logistics.WholePush;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;

/**
 * Draconic Evolution's fusion crafting: the core and the injectors that point at it are one
 * machine, the core stands for it, and it is an altar. An injector learns of its core when an
 * item goes into the core or somebody clicks it. Until then it is a block of its own, and a Keep
 * on its pad says that it belongs to an altar ({@link WholePush}). Loaded only behind {@code
 * ModList.isLoaded("draconicevolution")}.
 */
public final class DraconicCompat extends StructurePorts {
    private DraconicCompat() {
        super("Draconic Evolution");
    }

    public static void init() {
        WholePush.ask(new DraconicCompat());
    }

    @Override
    protected @Nullable BlockPos structure(Level level, BlockPos port) {
        BlockEntity block = level.getBlockEntity(port);
        if (block instanceof TileFusionCraftingCore) {
            return port;
        }
        TileFusionCraftingCore core = block instanceof TileFusionCraftingInjector injector ? injector.getCore() : null;
        return core == null ? null : core.getBlockPos();
    }

    @Override
    protected boolean altar(Level level, BlockPos structure) {
        return level.getBlockEntity(structure) instanceof TileFusionCraftingCore;
    }
}
