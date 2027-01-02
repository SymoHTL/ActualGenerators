package dev.symo.actualgenerators.client;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.shaders.FogShape;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexSorting;
import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.hole.HoleLook;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL11;

/**
 * What the game draws after everything solid, water, stained glass, particles, clouds and rain, and our own lights: drawn ahead of time, and only what of it
 * lies behind a black hole, into the copy of the frame that the hole's picture is bent from ({@link HoleShader}). So a river bends with its banks.
 * The game draws all of it again afterwards. Where the light is bent the hole has left the depth of the plane through its middle by then, and only what
 * lies before that is seen a second time; everywhere else the frame is what it would be without a hole.
 *
 * <p>What lies behind the hole is told from what lies before it by the near plane: the game's own matrix, cut off at the hole's depth
 * ({@link HoleLook#between}). In a cell the force field at its back gets its color and no depth, or the whole country behind it would be bent as if
 * it were painted on the field.
 *
 * <p>Left out, and so not seen behind a hole where the light is bent: tripwires, the cracks and the outline of a block, the world's border, overlays, and what
 * another mod draws at a later stage of the frame. None of them is told of this pass. With Fabulous graphics dropped items that are translucent, too: the
 * game has laid those into a layer of their own before this pass begins.
 *
 * <p>With Fabulous graphics the game gives each of these a layer of its own and puts them together by their depth at the end. Here all goes into the one copy,
 * as with Fancy graphics, and the plane's depth in the frame keeps the layers from being laid over the bent part again.
 *
 * <p>Cost, for each hole that is bent: the game's water and glass, its particles, clouds and rain once more, without what the card cuts off; for a hole in a cell
 * all but clouds and rain twice. Nothing while no hole is in sight.
 */
final class HoleBackdrop {
    /** The depth behind everything: nothing was drawn, and all that comes later is drawn straight over the hole. */
    static final float NOTHING = 1;
    /** It went wrong half way: the copy is not to be used. */
    static final float BROKE_OFF = -1;

    private static boolean works = true;
    private static boolean tried;

    private HoleBackdrop() {
    }

    /**
     * Draws what the entities have left to be drawn later now: what is not in the copy is not seen behind the hole. With Fabulous graphics too it goes into the
     * frame itself.
     */
    static void finishTheEntities() {
        if (!works) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        boolean panorama = minecraft.gameRenderer.isPanoramicMode();
        minecraft.gameRenderer.setPanoramicMode(true);
        try {
            minecraft.renderBuffers().bufferSource().endBatch();
        } finally {
            minecraft.gameRenderer.setPanoramicMode(panorama);
        }
    }

    /**
     * @param copy   everything solid of this frame, color and depth
     * @param middle where the hole is, counted from the camera
     * @return the depth behind which everything is in the copy now, or {@link #NOTHING}, or {@link #BROKE_OFF}
     */
    static float draw(RenderLevelStageEvent event, RenderTarget copy, Matrix4f toScreen, Vector3f middle, boolean loose) {
        float plane = HoleLook.plane(toScreen, middle);
        if (!works || plane >= NOTHING) {
            return NOTHING;
        }
        float back = loose ? plane : HoleLook.planeBehindTheCell(toScreen, middle);
        if (!tried) {
            forgetErrors();
        }
        Minecraft minecraft = Minecraft.getInstance();
        ProfilerFiller profiler = minecraft.getProfiler();
        profiler.push("actualgenerators_behind_a_hole");
        State before = State.now();
        try {
            // The one question by which the game decides whether its layers go into frames of their own. Here all go into the copy.
            minecraft.gameRenderer.setPanoramicMode(true);
            copy.bindWrite(false);
            if (back < NOTHING) {
                slice(event, back, NOTHING, true);
            }
            if (back > plane) {
                slice(event, plane, back, false);
            }
        } catch (RuntimeException | LinkageError failed) {
            giveUp(failed);
        } finally {
            before.putBack();
            profiler.pop();
        }
        if (!tried) {
            tried = true;
            int error = GlStateManager._getError();
            if (error != GL11.GL_NO_ERROR) {
                giveUp(new IllegalStateException("OpenGL error " + error));
            }
        }
        return works ? plane : BROKE_OFF;
    }

    private static void giveUp(Throwable why) {
        works = false;
        ActualGenerators.LOGGER.warn("Water, glass and clouds behind a black hole are not bent until the game is started again: drawing them ahead of time failed", why);
    }

    /** Somebody else's, from before. */
    private static void forgetErrors() {
        for (int i = 0; i < 64 && GlStateManager._getError() != GL11.GL_NO_ERROR; i++) {
            continue;
        }
    }

    /** All that lies between two depths, in the order of a frame. */
    private static void slice(RenderLevelStageEvent event, float from, float to, boolean leavesDepth) {
        Matrix4f projection = HoleLook.between(event.getProjectionMatrix(), from, to);
        RenderSystem.setProjectionMatrix(projection, RenderSystem.getVertexSorting());
        GL11.glDepthRange(from, to);
        WorldStages.behindAHole(event, projection, () -> theGames(event, projection, to == NOTHING, leavesDepth));
    }

    private static void theGames(RenderLevelStageEvent event, Matrix4f projection, boolean toTheEnd, boolean leavesDepth) {
        Minecraft minecraft = Minecraft.getInstance();
        LevelRenderer level = event.getLevelRenderer();
        ParticleEngine particles = minecraft.particleEngine;
        LightTexture light = minecraft.gameRenderer.lightTexture();
        Vec3 eye = event.getCamera().getPosition();
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        particles.render(light, event.getCamera(), partial, event.getFrustum(), type -> !type.isTranslucent());
        // The layer itself leaves this alone.
        RenderSystem.depthMask(leavesDepth);
        WorldStages.untold(RenderType.translucent(), () -> level.renderSectionLayer(RenderType.translucent(), eye.x, eye.y, eye.z, event.getModelViewMatrix(), projection));
        RenderSystem.depthMask(true);
        particles.render(light, event.getCamera(), partial, event.getFrustum(), ParticleRenderType::isTranslucent);
        if (toTheEnd) {
            if (minecraft.options.getCloudsType() != CloudStatus.OFF) {
                level.renderClouds(new PoseStack(), event.getModelViewMatrix(), projection, partial, eye.x, eye.y, eye.z);
            }
            RenderSystem.depthMask(false);
            level.renderSnowAndRain(light, partial, eye.x, eye.y, eye.z);
        }
    }

    /** What the pass changes of the game's own state, as it was. */
    private record State(Matrix4f projection, VertexSorting sorting, float fogStart, float fogEnd, FogShape fogShape, float[] fogColor, float[] color,
                         boolean panorama) {
        static State now() {
            return new State(new Matrix4f(RenderSystem.getProjectionMatrix()), RenderSystem.getVertexSorting(), RenderSystem.getShaderFogStart(), RenderSystem.getShaderFogEnd(),
                    RenderSystem.getShaderFogShape(), RenderSystem.getShaderFogColor().clone(), RenderSystem.getShaderColor().clone(),
                    Minecraft.getInstance().gameRenderer.isPanoramicMode());
        }

        /** With it goes what every stage of a frame finds: the frame itself, its whole depth, and the plain state between two layers. */
        void putBack() {
            Minecraft minecraft = Minecraft.getInstance();
            GameRenderer game = minecraft.gameRenderer;
            game.setPanoramicMode(panorama);
            minecraft.getMainRenderTarget().bindWrite(true);
            GL11.glDepthRange(0, 1);
            RenderSystem.setProjectionMatrix(projection, sorting);
            RenderSystem.setShaderFogStart(fogStart);
            RenderSystem.setShaderFogEnd(fogEnd);
            RenderSystem.setShaderFogShape(fogShape);
            RenderSystem.setShaderFogColor(fogColor[0], fogColor[1], fogColor[2], fogColor[3]);
            RenderSystem.setShaderColor(color[0], color[1], color[2], color[3]);
            RenderSystem.colorMask(true, true, true, true);
            RenderSystem.enableDepthTest();
            RenderSystem.depthFunc(GL11.GL_LEQUAL);
            RenderSystem.depthMask(true);
            RenderSystem.disableBlend();
            RenderSystem.defaultBlendFunc();
            RenderSystem.enableCull();
            RenderSystem.disablePolygonOffset();
            game.lightTexture().turnOffLightLayer();
            VertexBuffer.unbind();
            if (!works) {
                // Something may have been left half written.
                Tesselator.getInstance().clear();
            }
        }
    }
}
