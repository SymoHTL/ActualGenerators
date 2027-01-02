package dev.symo.actualgenerators.client;

import dev.symo.actualgenerators.machine.MachineBlockEntity;
import dev.symo.actualgenerators.network.ArcPayload;
import dev.symo.actualgenerators.network.BeamPayload;
import dev.symo.actualgenerators.network.EatenBlocksPayload;
import dev.symo.actualgenerators.network.HoleEventPayload;
import dev.symo.actualgenerators.network.InventoryNewsPayload;
import dev.symo.actualgenerators.network.WorkLightPayload;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.Level;


/**
 * The few things common code asks the client to do. Common code calls in here only behind an
 * {@code isClientSide} check, so this class is never loaded on a dedicated server.
 */
public final class ClientHooks {
    private ClientHooks() {
    }

    /** The held tool's overlay switches. */
    public static void openOverlayOptions() {
        Minecraft.getInstance().setScreen(new LinkOverlayOptionsScreen());
    }

    /** The config card's question on a pad: this one, or this one and its neighbours. */
    public static void openPadApply(BlockPos pos, Direction face) {
        Minecraft.getInstance().setScreen(new PadApplyScreen(pos, face));
    }

    /** Exported text lands on the player's clipboard. */
    public static void setClipboard(String text) {
        Minecraft.getInstance().keyboardHandler.setClipboard(text);
    }

    /** What something of ours took out of the player's inventory, and what came back. */
    public static void tellOfTheInventory(InventoryNewsPayload news) {
        InventoryMessage.show(news);
    }

    /** The arcs a pylon in sight just threw. */
    public static void showArcs(ArcPayload arcs) {
        ArcRenderer.show(arcs);
    }

    /** What a Particle Collider in sight does just now. */
    public static void showBeam(BeamPayload beam) {
        ColliderLights.hear(beam);
    }

    /** A black hole in sight began, broke out or is gone. */
    public static void showHoleEvent(HoleEventPayload event) {
        BlackHoleView.befell(event);
    }

    /** What a black hole in sight just ate. */
    public static void showEatenBlocks(EatenBlocksPayload eaten) {
        BlackHoleView.ate(eaten);
    }

    /** Whether that is the world on the screen: a mod that shows a building in one of its own puts our blocks there too. */
    public static boolean isWhereThePlayerIs(Level level) {
        return level == Minecraft.getInstance().level;
    }

    /** A machine has begun to work, or has stopped. */
    public static void showWorkLight(WorkLightPayload light) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level != null && level.isLoaded(light.machine()) && level.getBlockEntity(light.machine()) instanceof MachineBlockEntity machine) {
            machine.lightsTold(light.on());
        }
    }
}
