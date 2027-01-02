package dev.symo.actualgenerators.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.symo.actualgenerators.world.LightQuads;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Every light we draw into the world: arcs, the storm's bolts and rain, the beam of a collider. Flat translucent quads in full
 * brightness that the world hides like anything else.
 *
 * <p>They are written down once a frame, into one buffer, and drawn from it twice: before the game's translucent layer and after its
 * weather, each at the strength that makes both together what was asked for ({@link LightQuads#eachOfTwo}). Behind stained glass or water only
 * the first is left, tinted by it as a block there is: a white core keeps nearly all of its strength and a faint halo half.
 * With Fabulous graphics it is one draw at full strength, and a second that leaves only its depth, by which the game sorts it between glass and clouds.
 *
 * <p>Not added to what is behind it but laid over it: added light comes out black in the layers of Fabulous graphics, and white on white by day.
 *
 * <p>Cost: nothing while there is no light, one upload and two draw calls while there is. What is written is each light's own.
 */
final class WorldLight implements LightQuads {
    private static final ByteBufferBuilder BYTES = new ByteBufferBuilder(1 << 16);
    private static @Nullable VertexBuffer mesh;
    /** Whether the mesh holds this frame's light. */
    private static boolean lit;

    private final Vec3 camera;
    /** Whether it goes out in one draw, sorted by the game, and not in two halves. */
    private final boolean whole;
    private @Nullable BufferBuilder builder;
    private double x;
    private double y;
    private double z;

    private WorldLight(Vec3 camera, boolean whole) {
        this.camera = camera;
        this.whole = whole;
    }

    static void before(RenderLevelStageEvent event) {
        ProfilerFiller profiler = Minecraft.getInstance().getProfiler();
        profiler.push("actualgenerators_light");
        try {
            WorldLight light = new WorldLight(event.getCamera().getPosition(), Minecraft.useShaderTransparency());
            ArcRenderer.light(light, event);
            TeslaStormRenderer.light(light, event);
            ColliderLights.light(light, event);
            BlackHoleView.light(light, event);
            light.upload();
            if (lit && !light.whole) {
                draw(event, ModRenderTypes.CLOUD);
            }
        } finally {
            profiler.pop();
        }
    }

    static void after(RenderLevelStageEvent event) {
        if (!lit) {
            return;
        }
        ProfilerFiller profiler = Minecraft.getInstance().getProfiler();
        profiler.push("actualgenerators_light");
        try {
            draw(event, ModRenderTypes.CLOUD);
            if (Minecraft.useShaderTransparency()) {
                draw(event, ModRenderTypes.CLOUD_DEPTH);
            }
        } finally {
            lit = false;
            profiler.pop();
        }
    }

    /** Where the corners to come are counted from. */
    WorldLight from(double x, double y, double z) {
        this.x = x - camera.x;
        this.y = y - camera.y;
        this.z = z - camera.z;
        return this;
    }

    Vec3 camera() {
        return camera;
    }

    @Override
    public void corner(float x, float y, float z, float red, float green, float blue, float alpha) {
        if (builder == null) {
            builder = new BufferBuilder(BYTES, VertexFormat.Mode.QUADS, ModRenderTypes.CLOUD.format());
        }
        builder.addVertex((float) (this.x + x), (float) (this.y + y), (float) (this.z + z))
                .setColor(red, green, blue, whole ? alpha : LightQuads.eachOfTwo(alpha));
    }

    private void upload() {
        MeshData data = builder == null ? null : builder.build();
        lit = data != null;
        if (data != null) {
            if (mesh == null) {
                mesh = new VertexBuffer(VertexBuffer.Usage.DYNAMIC);
            }
            mesh.bind();
            mesh.upload(data);
            VertexBuffer.unbind();
        }
    }

    private static void draw(RenderLevelStageEvent event, RenderType type) {
        type.setupRenderState();
        ShaderInstance shader = RenderSystem.getShader();
        if (shader != null && mesh != null) {
            mesh.bind();
            mesh.drawWithShader(event.getModelViewMatrix(), event.getProjectionMatrix(), shader);
            VertexBuffer.unbind();
        }
        type.clearRenderState();
    }
}
