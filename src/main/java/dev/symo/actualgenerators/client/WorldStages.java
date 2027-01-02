package dev.symo.actualgenerators.client;

import dev.symo.actualgenerators.ActualGenerators;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/**
 * When everything we draw into the world is drawn. The one class that knows the stages of a frame.
 *
 * <p>The game draws stained glass and water (its translucent layer) with their depth: whatever is drawn after them and
 * tests depth is gone behind them. That is why the Arc Pylon's arc was not seen through glass, and it was so for all of
 * ours. So a thing the world can hide is drawn BEFORE that layer, which then lies
 * over it as it lies over a block. What does not write its own depth would be painted over by the glass and the clouds BEHIND
 * it as well: a light is therefore drawn twice, half before and half after everything ({@link WorldLight}). Only what is
 * meant to be seen through walls waits for the layer to be done.
 *
 * <p>With Fabulous graphics the game puts its layers together by their depth at the end. There a light and the storm are drawn
 * once, into the weather's layer, with their depth.
 *
 * <p>What is no thing of the world but an overlay, the Linking Tool's names and lines, a machine's area and a
 * hologram, goes with F1 as the rest of the game's overlay does.
 *
 * <p>Gate: {@code checkWhatIsDrawnIsSeenThroughGlass} in {@code ./gradlew build}.
 */
@EventBusSubscriber(modid = ActualGenerators.MODID, value = Dist.CLIENT)
public final class WorldStages {
    private WorldStages() {
    }

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        RenderLevelStageEvent.Stage stage = event.getStage();
        if (stage == RenderLevelStageEvent.Stage.AFTER_SKY) {
            CasterMuzzles.worldBegins();
        } else if (stage == RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES) {
            CasterMuzzles.entitiesAreDrawn();
            beforeTheGlass(event);
        } else if (stage == RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) {
            throughWalls(event);
        } else if (stage == RenderLevelStageEvent.Stage.AFTER_WEATHER) {
            afterTheGlass(event);
        }
    }

    /** Everything the world can hide. The lights first: a tank's fluid and a ghost write their depth, and would hide a light behind them. */
    private static void beforeTheGlass(RenderLevelStageEvent event) {
        // First of all: it bends what it finds, and what is drawn over it lies before it or is hidden by it.
        BlackHoleView.render(event);
        TeslaStormRenderer.before(event);
        WorldLight.before(event);
        StratumTankRenderer.render(event);
        MultiblockPreviewRenderer.putAwayTheBuilt();
        if (overlaysShow()) {
            LinkOverlayRenderer.before(event);
            AreaPreviewRenderer.before(event);
            MultiblockPreviewRenderer.before(event);
        }
    }

    /** What is seen through walls, and so through glass. */
    private static void throughWalls(RenderLevelStageEvent event) {
        if (overlaysShow()) {
            LinkOverlayRenderer.throughWalls(event);
            AreaPreviewRenderer.throughWalls(event);
            MultiblockPreviewRenderer.throughWalls(event);
        }
    }

    /** Not with F1. */
    private static boolean overlaysShow() {
        return !Minecraft.getInstance().options.hideGui;
    }

    /** The other half of the lights and the storm, over the game's clouds and rain, which would else be painted over them. */
    private static void afterTheGlass(RenderLevelStageEvent event) {
        TeslaStormRenderer.after(event);
        WorldLight.after(event);
    }
}
