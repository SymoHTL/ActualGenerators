package dev.symo.actualgenerators.client;

import dev.symo.actualgenerators.config.ClientConfig;
import dev.symo.actualgenerators.menu.DialogText;
import dev.symo.actualgenerators.registry.ModItems;
import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.List;

/**
 * What the held tool draws: four switches, saved to the client config as they are flipped.
 * Opened by crouching and using the tool.
 */
public class LinkOverlayOptionsScreen extends DialogScreen {
    /** The switches' values, in {@link DialogText#OVERLAY_SWITCHES}' order. */
    private static final List<ModConfigSpec.BooleanValue> VALUES = List.of(ClientConfig.OVERLAY_PADS,
            ClientConfig.OVERLAY_LINES, ClientConfig.OVERLAY_REACH, ClientConfig.OVERLAY_THROUGH_WALLS);

    public LinkOverlayOptionsScreen() {
        super(DialogText.OVERLAY, ModItems.LINKING_TOOL.toStack());
    }

    @Override
    protected void init() {
        super.init();
        for (int index = 0; index < VALUES.size(); index++) {
            ModConfigSpec.BooleanValue value = VALUES.get(index);
            int place = index;
            addKey(() -> DialogText.overlayKeys(LinkOverlayOptionsScreen::isOn).get(place), () -> ClientConfig.set(value, !ClientConfig.get(value)));
        }
    }

    private static boolean isOn(int index) {
        return ClientConfig.get(VALUES.get(index));
    }
}
