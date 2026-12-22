package dev.symo.actualgenerators.machine.multiblock;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.item.WrenchItem;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.ItemInteractionResult;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.player.UseItemOnBlockEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.level.LevelEvent;

/**
 * The two world events a controller cannot hear from its own block, and the click a hatch cannot.
 *
 * <p>A structure may straddle a chunk border. While the far chunk is unloaded nothing in it can
 * change, and a controller that cannot see all of its shell keeps the state it had; when that
 * chunk comes back, this asks every controller whose box reaches into it to look again. That is
 * the whole of it — no chunk scan, no tick.
 */
@EventBusSubscriber(modid = ActualGenerators.MODID)
public final class MultiblockEvents {

    private MultiblockEvents() {
    }

    @SubscribeEvent
    public static void onChunkLoad(ChunkEvent.Load event) {
        if (event.getLevel() instanceof ServerLevel level) {
            MultiblockControllerBlockEntity.chunkLoaded(level, event.getChunk().getPos());
        }
    }

    /**
     * Any item the mods agree is a wrench flips a hatch's toggle with a crouch-click, as our own
     * does. Before the item's own turn, since another mod's wrench may keep the click for itself.
     */
    @SubscribeEvent
    public static void onWrenchClick(UseItemOnBlockEvent event) {
        if (event.getUsePhase() != UseItemOnBlockEvent.UsePhase.ITEM_BEFORE_BLOCK
                || event.getItemStack().getItem() instanceof WrenchItem
                || !event.getItemStack().is(Tags.Items.TOOLS_WRENCH)
                || event.getPlayer() == null || !event.getPlayer().mayBuild()) {
            return;
        }
        if (WrenchItem.clickAHatch(event.getUseOnContext()).consumesAction()) {
            event.cancelWithResult(ItemInteractionResult.sidedSuccess(event.getLevel().isClientSide));
        }
    }

    @SubscribeEvent
    public static void onLevelUnload(LevelEvent.Unload event) {
        MultiblockControllerBlockEntity.levelUnloaded(event.getLevel());
    }
}
