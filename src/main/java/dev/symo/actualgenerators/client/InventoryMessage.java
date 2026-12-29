package dev.symo.actualgenerators.client;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.menu.InventoryNewsText;
import dev.symo.actualgenerators.menu.PadWindowText;
import dev.symo.actualgenerators.network.InventoryNewsPayload;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

import java.util.List;

/**
 * What was taken out of the player's inventory and what came back, as text over the hotbar; what it says and where is
 * {@link InventoryNewsText}'s. The game's own line there lies behind an open window, so this one is drawn with the hotbar
 * while there is no window and over the window while there is one, at the same place.
 *
 * <p>Cost: nothing while there is no message; for its four seconds two lines a frame, laid out once.
 */
@EventBusSubscriber(modid = ActualGenerators.MODID, value = Dist.CLIENT)
public final class InventoryMessage {
    private static final InventoryNewsText.Shown SHOWN = new InventoryNewsText.Shown();
    private static InventoryNewsPayload laidOut;
    private static int laidOutFor;
    private static List<PadWindowText.Line> lines = List.of();

    private InventoryMessage() {
    }

    static void show(InventoryNewsPayload news) {
        SHOWN.say(news, Util.getMillis());
    }

    /** Called with the mod's own bus, by {@link ModClientEvents}. */
    static void register(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.OVERLAY_MESSAGE, ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID, "inventory_news"),
                (graphics, delta) -> {
                    // The game hides its own layers with the rest of the interface, one of a mod it does not.
                    if (Minecraft.getInstance().screen == null && !Minecraft.getInstance().options.hideGui) {
                        draw(graphics, false);
                    }
                });
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void overAWindow(ScreenEvent.Render.Post event) {
        draw(event.getGuiGraphics(), true);
    }

    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        SHOWN.forget();
    }

    private static void draw(GuiGraphics graphics, boolean overAWindow) {
        Minecraft minecraft = Minecraft.getInstance();
        InventoryNewsPayload news = SHOWN.at(Util.getMillis(), minecraft.options.notificationDisplayTime().get());
        if (news == null || minecraft.player == null) {
            return;
        }
        if (news != laidOut || laidOutFor != graphics.guiWidth()) {
            laidOut = news;
            laidOutFor = graphics.guiWidth();
            lines = InventoryNewsText.lines(news, laidOutFor);
        }
        int hearts = Math.max(minecraft.gui.leftHeight, minecraft.gui.rightHeight);
        Chrome.message(graphics, minecraft.font, InventoryNewsText.top(graphics.guiHeight(), hearts, lines.size()), lines, overAWindow);
    }
}
