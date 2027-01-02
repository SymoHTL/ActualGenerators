package dev.symo.actualgenerators.client;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.config.ClientConfig;
import dev.symo.actualgenerators.hole.HoleLook;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

import java.io.IOException;

/**
 * The bent picture of a black hole ({@code shaders/core/black_hole.fsh}): what is behind it, as its light comes round it, and the disc that
 * glows. It is drawn before the game's water and glass, from a copy of everything solid, into which what comes after that and lies behind the
 * hole is drawn ahead of time ({@link HoleBackdrop}). It leaves the depth of ball and disc behind and, wherever it bends, that of the plane
 * through its middle: glass before it is drawn over it, and water behind it, which is in the picture already, is not drawn again.
 *
 * <p>Cost, for each hole in sight that is near enough: one copy of the frame with its depth, what {@link HoleBackdrop} says of itself, and for
 * each dot of the part of the screen it bends at most 260 steps with 130 looks at the depth. Nothing, not even the memory for the copy, while none is in sight.
 */
final class HoleShader {
    private static final int ALWAYS = GL11.GL_ALWAYS;
    private static final int AS_THE_GAME = GL11.GL_LEQUAL;

    private static @Nullable ShaderInstance shader;
    private static @Nullable RenderTarget frame;

    private HoleShader() {
    }

    /** Called with the mod's own bus, by {@link ModClientEvents}. Without it there is the plain form. */
    static void register(RegisterShadersEvent event) {
        shader = null;
        try {
            event.registerShader(new ShaderInstance(event.getResourceProvider(), ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID, "black_hole"),
                    DefaultVertexFormat.POSITION), made -> shader = made);
        } catch (IOException | RuntimeException failed) {
            ActualGenerators.LOGGER.warn("A black hole is drawn in its plain form: its shader does not load", failed);
        }
    }

    static boolean isUsable() {
        return shader != null && ClientConfig.get(ClientConfig.BENT_LIGHT) && !ShaderPacks.inUse();
    }

    /** No hole is in sight any more. */
    static void letGo() {
        if (frame != null) {
            frame.destroyBuffers();
            frame = null;
        }
    }

    /**
     * @param middle where it is, counted from the camera
     * @param loose  whether no cell is round it
     * @param clock  seconds, from 0 to 12 and again from 0
     */
    static void draw(RenderLevelStageEvent event, Vector3f middle, float radius, boolean loose, float clock) {
        ShaderInstance holes = shader;
        double disc = HoleLook.disc(radius, loose);
        float bends = (float) HoleLook.bends(radius, disc);
        Matrix4f toScreen = new Matrix4f(event.getProjectionMatrix()).mul(event.getModelViewMatrix());
        float[] area = HoleLook.onScreen(toScreen, middle, bends);
        if (holes == null || area == null) {
            return;
        }
        HoleBackdrop.finishTheEntities();
        RenderTarget copy = copyOfTheFrame();
        float plane = HoleBackdrop.draw(event, copy, toScreen, middle, loose);
        if (plane == HoleBackdrop.BROKE_OFF) {
            copy = copyOfTheFrame();
            plane = HoleBackdrop.NOTHING;
        }
        float[] fog = RenderSystem.getShaderFogColor();
        holes.setSampler("Frame", copy.getColorTextureId());
        holes.setSampler("FrameDepth", copy.getDepthTextureId());
        holes.safeGetUniform("ToScreen").set(toScreen);
        holes.safeGetUniform("ToWorld").set(new Matrix4f(toScreen).invert());
        holes.safeGetUniform("Middle").set(middle.x, middle.y, middle.z);
        holes.safeGetUniform("Ball").set(radius);
        holes.safeGetUniform("DiscEnd").set((float) disc);
        holes.safeGetUniform("Bends").set(bends);
        holes.safeGetUniform("Clock").set(clock);
        holes.safeGetUniform("Beyond").set(fog[0], fog[1], fog[2]);
        holes.safeGetUniform("Plane").set(plane);
        RenderSystem.setShader(() -> holes);
        RenderSystem.disableBlend();
        RenderSystem.disableCull();
        RenderSystem.enableDepthTest();
        RenderSystem.depthFunc(ALWAYS);
        RenderSystem.depthMask(true);
        BufferBuilder screen = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION);
        screen.addVertex(area[0], area[1], 0);
        screen.addVertex(area[2], area[1], 0);
        screen.addVertex(area[2], area[3], 0);
        screen.addVertex(area[0], area[3], 0);
        BufferUploader.drawWithShader(screen.buildOrThrow());
        RenderSystem.depthFunc(AS_THE_GAME);
        RenderSystem.enableCull();
    }

    /** Everything solid that this frame has by now, color and depth. */
    private static RenderTarget copyOfTheFrame() {
        RenderTarget main = Minecraft.getInstance().getMainRenderTarget();
        if (frame == null || frame.width != main.width || frame.height != main.height || frame.isStencilEnabled() != main.isStencilEnabled()) {
            letGo();
            frame = new TextureTarget(main.width, main.height, true, Minecraft.ON_OSX);
            if (main.isStencilEnabled()) {
                // The depth of two frames is only copied between two of the same kind.
                frame.enableStencil();
            }
            // The light comes from between the dots. The depth stays as it is, or there was something between what is near and what is far.
            frame.setFilterMode(GL11.GL_LINEAR);
        }
        GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, main.frameBufferId);
        GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, frame.frameBufferId);
        GlStateManager._glBlitFrameBuffer(0, 0, main.width, main.height, 0, 0, frame.width, frame.height,
                GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT, GL11.GL_NEAREST);
        main.bindWrite(false);
        return frame;
    }
}
