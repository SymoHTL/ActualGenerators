package dev.symo.actualgenerators.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.item.gear.Gear;
import dev.symo.actualgenerators.network.OpenGearPayload;
import net.minecraft.client.KeyMapping;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/** The mod's own keys, under its name in the controls list ({@link ModClientEvents} puts them there). */
@EventBusSubscriber(modid = ActualGenerators.MODID, value = Dist.CLIENT)
public final class ModKeys {
    private static final String CATEGORY = "key.categories.actualgenerators";

    /** The window of the tool in the hand or of the suit that is worn. The game has nothing on I. */
    static final KeyMapping GEAR = new KeyMapping(Gear.OPENS, KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_I, CATEGORY);

    private ModKeys() {
    }

    /** The game counts the presses made without a window open; here they are taken off that count. */
    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        while (GEAR.consumeClick()) {
            PacketDistributor.sendToServer(new OpenGearPayload());
        }
    }
}
