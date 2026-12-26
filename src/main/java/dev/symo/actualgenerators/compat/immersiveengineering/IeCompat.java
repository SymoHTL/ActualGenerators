package dev.symo.actualgenerators.compat.immersiveengineering;

import blusunrize.immersiveengineering.api.multiblocks.blocks.env.IMultiblockBEHelper;
import blusunrize.immersiveengineering.api.multiblocks.blocks.env.IMultiblockContext;
import blusunrize.immersiveengineering.api.multiblocks.blocks.logic.IMultiblockBE;
import dev.symo.actualgenerators.compat.StructurePorts;
import dev.symo.actualgenerators.logistics.WholePush;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * Immersive Engineering's multiblocks: a mixer takes its items and its fluid, an arc furnace its
 * ore and its additives, on blocks of their own. Every block of a formed one knows its place in
 * it, so the structure is its master block. All of it is that mod's API. Loaded only behind
 * {@code ModList.isLoaded("immersiveengineering")}.
 */
public final class IeCompat extends StructurePorts {
    private IeCompat() {
        super("Immersive Engineering");
    }

    public static void init() {
        WholePush.ask(new IeCompat());
    }

    @Override
    protected boolean port(Level level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof IMultiblockBE<?>;
    }

    @Override
    protected @Nullable BlockPos structure(Level level, BlockPos port) {
        if (!(level.getBlockEntity(port) instanceof IMultiblockBE<?> part)) {
            return null;
        }
        IMultiblockBEHelper<?> helper = part.getHelper();
        IMultiblockContext<?> context = helper.getContext();
        return context == null ? null : context.getLevel().toAbsolute(helper.getMultiblock().masterPosInMB());
    }
}
