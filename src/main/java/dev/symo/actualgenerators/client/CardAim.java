package dev.symo.actualgenerators.client;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.item.PadArea;
import dev.symo.actualgenerators.menu.PadAreaWindowText;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.jetbrains.annotations.Nullable;

/**
 * After the first corner of a Config Card's box: how big it is up to the block the player aims at, over the hotbar. Said when
 * that block is another one, and again before the game takes the line away. Nothing is worked out without such a card in the hand.
 */
@EventBusSubscriber(modid = ActualGenerators.MODID, value = Dist.CLIENT)
public final class CardAim {
    /** The game shows a line for 60 ticks and fades it over the last 20. */
    private static final int SAID_AGAIN_AFTER = 30;

    private static @Nullable PadArea said;
    private static @Nullable BlockPos saidTo;
    private static int since;

    private CardAim() {
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        PadArea area = minecraft.level == null || minecraft.screen != null ? null : AreaPreviewRenderer.areaInHand(minecraft.level);
        // Until they aim somewhere else the card's own line stands there, which says that the corner is set.
        BlockPos to = area == null || area.second().isPresent() ? null : AreaPreviewRenderer.aimedAt(minecraft.level);
        if (to == null || to.equals(area.first())) {
            said = null;
            saidTo = null;
            return;
        }
        if (to.equals(saidTo) && area.equals(said) && ++since < SAID_AGAIN_AFTER) {
            return;
        }
        said = area;
        saidTo = to;
        since = 0;
        minecraft.gui.setOverlayMessage(PadAreaWindowText.aimedAt(area, to), false);
    }
}
