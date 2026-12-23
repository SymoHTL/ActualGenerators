package dev.symo.actualgenerators.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.world.AreaMachineBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/**
 * The outline of the box a world machine works in, faint through walls and full where it is seen.
 *
 * <p>Cost: nothing while no eye is on; twelve edges twice for each box that is shown.
 */
@EventBusSubscriber(modid = ActualGenerators.MODID, value = Dist.CLIENT)
public final class AreaPreviewRenderer {
    private static final float RED = 0.44F;
    private static final float GREEN = 0.72F;
    private static final float BLUE = 1.0F;
    /** Off the faces of the blocks on the box's edge, so the line does not flicker in them. */
    private static final double CLEAR = 0.01;

    private AreaPreviewRenderer() {
    }

    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        AreaPreview.clear();
    }

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        ClientLevel level = Minecraft.getInstance().level;
        if (AreaPreview.all().isEmpty() || level == null
                || event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) {
            return;
        }
        ProfilerFiller profiler = Minecraft.getInstance().getProfiler();
        profiler.push("actualgenerators_area_preview");
        try {
            render(event, level);
        } finally {
            profiler.pop();
        }
    }

    private static void render(RenderLevelStageEvent event, ClientLevel level) {
        // A chunk out of sight keeps its box for when the player comes back; a machine that is gone does not.
        AreaPreview.all().keySet().removeIf(pos -> level.isLoaded(pos) && !stands(level, pos));
        if (AreaPreview.all().isEmpty()) {
            return;
        }
        Vec3 camera = event.getCamera().getPosition();
        PoseStack pose = event.getPoseStack();
        pose.pushPose();
        pose.translate(-camera.x, -camera.y, -camera.z);
        MultiBufferSource.BufferSource buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        for (RenderType type : new RenderType[]{ModRenderTypes.LINES_SEE_THROUGH, RenderType.lines()}) {
            float alpha = type == ModRenderTypes.LINES_SEE_THROUGH ? 0.3F : 1.0F;
            for (BoundingBox box : AreaPreview.all().values()) {
                LevelRenderer.renderLineBox(pose, buffers.getBuffer(type), AABB.of(box).inflate(CLEAR), RED, GREEN, BLUE, alpha);
            }
            buffers.endBatch(type);
        }
        pose.popPose();
    }

    private static boolean stands(ClientLevel level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof AreaMachineBlockEntity;
    }
}
