package dev.symo.actualgenerators.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Consumer;

/**
 * Whether a block entity, as it stands, survives what the game does to it between two sessions:
 * the chunk save, the packet that sends it to a player, and the chunk load.
 *
 * <p>The chunk load is the game's own, {@link BlockEntity#loadStatic}: a fresh entity with no
 * level yet, the saved tag read into it. That call swallows a failure and returns null, and the
 * chunk then goes on WITHOUT the block entity, so a machine whose load throws loses everything
 * it held without a crash to say so. A save that throws is worse: the chunk does not save, and
 * the update packet is built from the same save, on the server thread.
 *
 * <p>The defect this was written for (2026-12-09): the Electric Blast Furnace saved its lot and
 * its charge through {@code ItemStack.save}, whose codec refuses a count over 99, and a lot at
 * the third stop is 175 steel bare and 1,575 fitted.
 */
final class Saves {
    private Saves() {
    }

    /** Saves, builds the update tag, loads a copy the way a chunk does and saves that: the two saves must match. */
    static void survivesASave(GameTestHelper helper, String name, BlockEntity entity) {
        HolderLookup.Provider registries = helper.getLevel().registryAccess();
        CompoundTag saved;
        try {
            saved = entity.saveWithFullMetadata(registries);
        } catch (RuntimeException e) {
            throw new GameTestAssertException(name + " cannot be saved as it stands (" + e.getMessage()
                    + "): the chunk it is in would not save");
        }
        try {
            entity.getUpdateTag(registries);
        } catch (RuntimeException e) {
            throw new GameTestAssertException(name + " cannot be sent to a player as it stands (" + e.getMessage()
                    + "): the server would crash on the tick it syncs");
        }
        BlockEntity copy = BlockEntity.loadStatic(entity.getBlockPos(), entity.getBlockState(), saved, registries);
        if (copy == null) {
            throw new GameTestAssertException(name + " does not load from its own save (the log has why): a chunk "
                    + "load would drop it and everything it held");
        }
        CompoundTag again = copy.saveWithFullMetadata(registries);
        if (!again.equals(saved)) {
            Set<String> keys = new TreeSet<>(saved.getAllKeys());
            keys.addAll(again.getAllKeys());
            keys.removeIf(key -> Objects.equals(saved.get(key), again.get(key)));
            throw new GameTestAssertException(name + " does not come back from a save as it was: " + keys
                    + " differ after a load");
        }
    }

    /**
     * The block entity at {@code relative} as a chunk unload and load leave it: saved, taken out
     * of the level, a fresh one loaded from the save and put back, its {@code onLoad} and ticker
     * with it. The block stays; what the entity knew only while it stood is gone.
     */
    static BlockEntity reload(GameTestHelper helper, BlockPos relative) {
        return reload(helper, relative, saved -> { });
    }

    /** The same with the save changed on the way, as one put back from an older copy of the chunk is. */
    static BlockEntity reload(GameTestHelper helper, BlockPos relative, Consumer<CompoundTag> change) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(relative);
        BlockEntity entity = level.getBlockEntity(at);
        if (entity == null) {
            throw new GameTestAssertException("the rig: no block entity to reload at " + relative);
        }
        HolderLookup.Provider registries = level.registryAccess();
        CompoundTag saved = entity.saveWithFullMetadata(registries);
        change.accept(saved);
        level.removeBlockEntity(at);
        BlockEntity back = BlockEntity.loadStatic(at, level.getBlockState(at), saved, registries);
        if (back == null) {
            throw new GameTestAssertException(entity.getClass().getSimpleName() + " at " + relative
                    + " does not load from its own save (the log has why)");
        }
        level.setBlockEntity(back);
        return back;
    }
}
