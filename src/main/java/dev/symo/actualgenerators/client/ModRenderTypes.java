package dev.symo.actualgenerators.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.symo.actualgenerators.ActualGenerators;
import net.minecraft.Util;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;

import java.util.OptionalDouble;
import java.util.function.Function;

/** Render types of our own. A subclass only because the state shards are protected. */
public final class ModRenderTypes extends RenderType {

    /**
     * No depth test. The game's own {@code NO_DEPTH_TEST} does nothing at all, it only says that a type sets none up; and where these are drawn,
     * inside the game's translucent layer, the test is on. So the faint lines of an area behind a wall were never seen (2026-12-28).
     */
    private static final DepthTestStateShard THROUGH_WALLS = new DepthTestStateShard(ActualGenerators.MODID + "_through_walls", 519) {
        @Override
        public void setupRenderState() {
            RenderSystem.disableDepthTest();
        }

        @Override
        public void clearRenderState() {
            RenderSystem.enableDepthTest();
        }
    };

    /** Lines drawn over everything: no depth test, so a pad behind a wall still shows. */
    public static final RenderType LINES_SEE_THROUGH = create(ActualGenerators.MODID + "_lines_see_through",
            DefaultVertexFormat.POSITION_COLOR_NORMAL, VertexFormat.Mode.LINES, 1536, false, false,
            CompositeState.builder()
                    .setShaderState(RENDERTYPE_LINES_SHADER)
                    .setLineState(new LineStateShard(OptionalDouble.of(2.0)))
                    .setLayeringState(VIEW_OFFSET_Z_LAYERING)
                    .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                    .setWriteMaskState(COLOR_WRITE)
                    .setDepthTestState(THROUGH_WALLS)
                    .setCullState(NO_CULL)
                    .createCompositeState(false));

    /** Translucent boxes drawn over everything, for what is in a structure's way behind a wall. */
    public static final RenderType FILLED_SEE_THROUGH = create(ActualGenerators.MODID + "_filled_see_through",
            DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.TRIANGLE_STRIP, 1536, false, true,
            CompositeState.builder()
                    .setShaderState(POSITION_COLOR_SHADER)
                    .setLayeringState(VIEW_OFFSET_Z_LAYERING)
                    .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                    .setWriteMaskState(COLOR_WRITE)
                    .setDepthTestState(THROUGH_WALLS)
                    .setCullState(NO_CULL)
                    .createCompositeState(false));

    /**
     * The dark plate behind words and marks in the world, hidden by what stands before it. The game's own writes depth, and the plate lies
     * a hair nearer to the eye than what is on it: the words came out black.
     */
    static final RenderType PLATE = create(ActualGenerators.MODID + "_plate",
            DefaultVertexFormat.POSITION_COLOR_LIGHTMAP, VertexFormat.Mode.QUADS, 1536, false, true,
            CompositeState.builder()
                    .setShaderState(RENDERTYPE_TEXT_BACKGROUND_SHADER)
                    .setTextureState(NO_TEXTURE)
                    .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                    .setLightmapState(LIGHTMAP)
                    .setWriteMaskState(COLOR_WRITE)
                    .createCompositeState(false));

    /**
     * The Tesla Array's storm and every light ({@link WorldLight}): flat translucent quads the world hides like anything
     * else, drawn in one batch. No depth write, so the cloud, the rain and a bolt do not fight each other.
     */
    public static final RenderType CLOUD = create(ActualGenerators.MODID + "_storm",
            DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS, 4096, false, true,
            CompositeState.builder()
                    .setShaderState(POSITION_COLOR_SHADER)
                    .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                    .setWriteMaskState(COLOR_WRITE)
                    .setCullState(NO_CULL)
                    .createCompositeState(false));

    /** The ball of a black hole in its plain form: black, and in the way of whatever is behind it. */
    static final RenderType BLACK_BALL = create(ActualGenerators.MODID + "_black_ball",
            DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS, 1536, false, false,
            CompositeState.builder()
                    .setShaderState(POSITION_COLOR_SHADER)
                    .setCullState(NO_CULL)
                    .createCompositeState(false));

    /** The depth of what {@link #CLOUD} has just drawn, for Fabulous graphics, which sort their layers by it. */
    static final RenderType CLOUD_DEPTH = create(ActualGenerators.MODID + "_storm_depth",
            DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS, 4096, false, true,
            CompositeState.builder()
                    .setShaderState(POSITION_COLOR_SHADER)
                    .setWriteMaskState(DEPTH_WRITE)
                    .setCullState(NO_CULL)
                    .createCompositeState(false));

    /**
     * The lights of a worn Arc Suit, laid over the armour they are part of. It is the game's own type for the eyes of a spider
     * (its shader, so a shader pack takes it for the same thing), but moved towards the eye as armour is: without that every
     * light would lie behind the armour that was drawn there just before.
     */
    public static final Function<ResourceLocation, RenderType> SUIT_GLOW = Util.memoize(texture -> create(ActualGenerators.MODID + "_suit_glow",
            DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, 1536, false, true,
            CompositeState.builder()
                    .setShaderState(RENDERTYPE_EYES_SHADER)
                    .setTextureState(new TextureStateShard(texture, false, false))
                    .setTransparencyState(ADDITIVE_TRANSPARENCY)
                    .setLayeringState(VIEW_OFFSET_Z_LAYERING)
                    .setWriteMaskState(COLOR_WRITE)
                    .createCompositeState(false)));

    private ModRenderTypes(String name, VertexFormat format, VertexFormat.Mode mode, int bufferSize,
                           boolean affectsCrumbling, boolean sortOnUpload, Runnable setupState, Runnable clearState) {
        super(name, format, mode, bufferSize, affectsCrumbling, sortOnUpload, setupState, clearState);
    }
}
