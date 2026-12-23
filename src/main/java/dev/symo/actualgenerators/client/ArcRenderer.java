package dev.symo.actualgenerators.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.symo.actualgenerators.ActualGenerators;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * The arcs of an Arc Pylon, from its ball through every mob they struck.
 *
 * <p>Cost: nothing while nobody strikes. A flash is at most eight arcs of eight jumps for
 * {@link #LIFE} ticks, two strands of crossed quads a piece, all in one batch; a pylon sends one
 * every four ticks at most.
 */
@EventBusSubscriber(modid = ActualGenerators.MODID, value = Dist.CLIENT)
public final class ArcRenderer {
    /** Ticks an arc is seen. */
    private static final int LIFE = 6;
    /** Flashes kept at once, over all pylons in sight; the oldest goes first. */
    private static final int MOST_FLASHES = 32;
    private static final double DRAW_RANGE = 96;
    private static final float CORE = 0.05F;
    private static final float HALO = 0.16F;
    /** How far a kink leaves the straight line, in blocks. */
    private static final float WANDER = 0.22F;

    private record Flash(List<List<Vector3f>> arcs, long born) {
    }

    private static final List<Flash> FLASHES = new ArrayList<>();

    private ArcRenderer() {
    }

    static void show(List<List<Vector3f>> arcs) {
        if (Minecraft.getInstance().level != null) {
            if (FLASHES.size() >= MOST_FLASHES) {
                FLASHES.removeFirst();
            }
            FLASHES.add(new Flash(arcs, Minecraft.getInstance().level.getGameTime()));
        }
    }

    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        FLASHES.clear();
    }

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (FLASHES.isEmpty() || event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS
                || Minecraft.getInstance().level == null) {
            return;
        }
        ProfilerFiller profiler = Minecraft.getInstance().getProfiler();
        profiler.push("actualgenerators_arcs");
        try {
            render(event, Minecraft.getInstance().level.getGameTime());
        } finally {
            profiler.pop();
        }
    }

    private static void render(RenderLevelStageEvent event, long now) {
        // A flash from before a change of dimension is as old as the other clock makes it: gone either way.
        FLASHES.removeIf(flash -> now - flash.born() >= LIFE || now < flash.born());
        if (FLASHES.isEmpty()) {
            return;
        }
        Vec3 camera = event.getCamera().getPosition();
        PoseStack pose = event.getPoseStack();
        pose.pushPose();
        pose.translate(-camera.x, -camera.y, -camera.z);
        MultiBufferSource.BufferSource buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        VertexConsumer buffer = buffers.getBuffer(ModRenderTypes.CLOUD);
        Matrix4f matrix = pose.last().pose();
        for (Flash flash : FLASHES) {
            float alpha = 1.0F - (now - flash.born()) / (float) LIFE;
            // The way crackles: another one every second tick.
            int seed = (int) (flash.born() * 31 + (now - flash.born()) / 2);
            for (List<Vector3f> arc : flash.arcs()) {
                if (!arc.isEmpty() && camera.distanceToSqr(new Vec3(arc.getFirst())) < DRAW_RANGE * DRAW_RANGE) {
                    seed = draw(matrix, buffer, arc, seed, alpha);
                }
            }
        }
        buffers.endBatch(ModRenderTypes.CLOUD);
        pose.popPose();
    }

    private static int draw(Matrix4f matrix, VertexConsumer buffer, List<Vector3f> arc, int seed, float alpha) {
        for (int jump = 1; jump < arc.size(); jump++) {
            Vector3f from = arc.get(jump - 1);
            Vector3f to = arc.get(jump);
            Vector3f along = new Vector3f(to).sub(from);
            float length = along.length();
            if (length < 1.0E-3F) {
                continue;
            }
            Vector3f side = Math.abs(along.y) > 0.9F * length ? new Vector3f(1, 0, 0) : new Vector3f(0, 1, 0);
            side.cross(along).normalize();
            Vector3f up = new Vector3f(side).cross(along).normalize();
            int kinks = Mth.clamp(Math.round(length * 2), 3, 16);
            Vector3f at = from;
            for (int kink = 1; kink <= kinks; kink++) {
                Vector3f next = new Vector3f(from).lerp(to, kink / (float) kinks);
                if (kink < kinks) {
                    next.add(new Vector3f(side).mul((hash(seed++) * 2 - 1) * WANDER));
                    next.add(new Vector3f(up).mul((hash(seed++) * 2 - 1) * WANDER));
                }
                strand(matrix, buffer, at, next, side, HALO, 0.35F, 0.62F, 1.0F, alpha * 0.30F);
                strand(matrix, buffer, at, next, up, HALO, 0.35F, 0.62F, 1.0F, alpha * 0.30F);
                strand(matrix, buffer, at, next, side, CORE, 0.88F, 0.95F, 1.0F, alpha);
                strand(matrix, buffer, at, next, up, CORE, 0.88F, 0.95F, 1.0F, alpha);
                at = next;
            }
        }
        return seed;
    }

    private static void strand(Matrix4f matrix, VertexConsumer buffer, Vector3f from, Vector3f to, Vector3f side,
                               float wide, float red, float green, float blue, float alpha) {
        float x = side.x * wide;
        float y = side.y * wide;
        float z = side.z * wide;
        buffer.addVertex(matrix, from.x - x, from.y - y, from.z - z).setColor(red, green, blue, alpha);
        buffer.addVertex(matrix, to.x - x, to.y - y, to.z - z).setColor(red, green, blue, alpha);
        buffer.addVertex(matrix, to.x + x, to.y + y, to.z + z).setColor(red, green, blue, alpha);
        buffer.addVertex(matrix, from.x + x, from.y + y, from.z + z).setColor(red, green, blue, alpha);
    }

    /** 0 to 1, the same for the same seed. */
    private static float hash(int seed) {
        int mixed = seed * 0x9E3779B1;
        mixed ^= mixed >>> 15;
        mixed *= 0x85EBCA77;
        mixed ^= mixed >>> 13;
        return (mixed & 0xFFFF) / 65_535.0F;
    }
}
