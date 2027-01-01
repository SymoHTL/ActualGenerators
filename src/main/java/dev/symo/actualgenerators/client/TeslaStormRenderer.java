package dev.symo.actualgenerators.client;

import java.util.Map;
import java.util.Iterator;
import java.util.HashMap;
import org.jetbrains.annotations.Nullable;
import net.minecraft.util.Mth;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.RenderType;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.config.ClientConfig;
import dev.symo.actualgenerators.generator.TeslaArrayBlockEntity;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity;
import dev.symo.actualgenerators.world.LightQuads;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * The storm a Tesla Array seeds, which stands over that field and nowhere else.
 *
 * <p>A seeding does not touch the world's weather any more: the array holds its own cell, and
 * everything anyone sees of it is drawn here — a dark slab of cloud over the field with a soft
 * rim, rain inside the cell, and bolts onto the cages. Nobody outside the cell gets rained on,
 * and nobody a hundred blocks away hears the thunder, which is the whole point of it.
 *
 * <p>Nothing is sent for any of this. The client already knows every loaded controller
 * ({@link MultiblockControllerBlockEntity#clientControllers}) and the array's storm rides its
 * update tag, so the cell is a game-time comparison; the bolts are rolled from the game time and
 * the array's position, so they need no state and no packet and every client sees its own.
 *
 * <p>Costs, since a storm that eats frames would be worse than no storm: the slab of the largest
 * cell is about seven hundred tiles, two quads each and a wall at the rim, BAKED into one buffer
 * and baked again every {@link #SLAB_REBAKE} ticks so its shade still drifts -- per frame it is
 * two draw calls; the rain is 260 quads and only while the camera stands inside, a bolt with its
 * halo and forks about a hundred and for six ticks in forty-five. All of it is skipped for cells
 * out of range, and all three parts can be switched off in the client config. It has its own
 * slice of the Shift+F3 pie, under gameRenderer > level.
 */
@EventBusSubscriber(modid = ActualGenerators.MODID, value = Dist.CLIENT)
public final class TeslaStormRenderer {
    /** Blocks between the cages and the underside of the cloud. Weather stands well clear of it. */
    private static final int CLOUD_GAP = 32;
    /** One cloud tile, in blocks. Bigger tiles are fewer quads and a coarser rim. */
    private static final int TILE = 4;
    /** How thick the slab is, so it reads as weather from outside and not as a painted floor. */
    private static final int CLOUD_THICKNESS = 3;
    /** Ticks between strikes on one field, offset per array so two fields do not fire in step. */
    private static final int BOLT_INTERVAL = 45;
    /** Ticks a bolt is drawn for. */
    private static final int BOLT_LIFE = 6;
    /** How wide the bright core of a bolt is, in blocks; the halo round it is three times that. */
    private static final float BOLT_WIDTH = 0.55F;
    /** How far a bolt wanders off the line between the cloud and the cage it hits. */
    private static final float BOLT_WANDER = 3.2F;
    private static final int BOLT_SEGMENTS = 10;
    /** Side branches, which is what makes a line read as lightning rather than as a scratch. */
    private static final int BOLT_FORKS = 3;
    /** Blocks of rain drawn round the camera, the way vanilla draws its own. */
    private static final int RAIN_RADIUS = 12;
    private static final int RAIN_STREAKS = 260;
    /** How far a streak falls before it is reused. */
    private static final float RAIN_FALL = 24.0F;
    /** Beyond this the cell is not drawn at all. */
    private static final double DRAW_RANGE = 224;
    /** Ticks between bakes of a cell's slab: the shade drifts a hundredth of a radian a tick, so this is not seen. */
    private static final int SLAB_REBAKE = 5;
    /** One baked slab per storm cell, kept while the cell is up. */
    private static final Map<BlockPos, Slab> SLABS = new HashMap<>();
    /** The storms near enough to be drawn this frame, and their slabs. */
    private static final List<TeslaArrayBlockEntity> IN_SIGHT = new ArrayList<>();
    private static final List<Slab> SLABS_IN_SIGHT = new ArrayList<>();
    /** How strong a slab is baked. */
    private static final float SLAB_ALPHA = 0.82F;
    /**
     * The shares of a slab's strength it is drawn at before the glass and after the clouds, which come out as the whole. Not two halves, as a light
     * is: a slab is a hundred blocks wide and dark, and the more of it lies under the world's clouds the more they shine through it.
     */
    private static final float FIRST_LAYER = 0.43F;
    private static final float SECOND_LAYER = LightQuads.over(FIRST_LAYER * SLAB_ALPHA, SLAB_ALPHA) / SLAB_ALPHA;
    /** Ticks between the rain sound while the camera stands in a cell. */
    private static final int RAIN_SOUND_INTERVAL = 40;

    private static final float CLOUD_R = 0.20F;
    private static final float CLOUD_G = 0.22F;
    private static final float CLOUD_B = 0.28F;
    private static final float RAIN_R = 0.63F;
    private static final float RAIN_G = 0.75F;
    private static final float RAIN_B = 0.84F;

    private TeslaStormRenderer() {
    }

    /**
     * Leaving a world: the slabs' GPU buffers go now, and the storms last seen, each of which holds its whole world. Nothing
     * renders on the title screen, so left to {@link #look} both lived until the next world's first frame.
     */
    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        forgetSlabs(null);
        IN_SIGHT.clear();
        SLABS_IN_SIGHT.clear();
    }

    /** The storms in sight, looked up once a frame, and a first faint layer of their slabs for whoever looks through glass. */
    static void before(RenderLevelStageEvent event) {
        ProfilerFiller profiler = Minecraft.getInstance().getProfiler();
        profiler.push("actualgenerators_storm");
        try {
            look(event);
            if (!Minecraft.useShaderTransparency()) {
                drawSlabs(event, ModRenderTypes.CLOUD, FIRST_LAYER);
            }
        } finally {
            profiler.pop();
        }
    }

    /**
     * The slabs, after the world's own clouds and rain and not only before them: vanilla draws its cloud layer late and our slab
     * writes no depth (COLOR_WRITE), so the world's clouds would paint straight over a storm that is a hundred blocks below them.
     */
    static void after(RenderLevelStageEvent event) {
        ProfilerFiller profiler = Minecraft.getInstance().getProfiler();
        profiler.push("actualgenerators_storm");
        try {
            if (Minecraft.useShaderTransparency()) {
                drawSlabs(event, ModRenderTypes.CLOUD, 1);
                drawSlabs(event, ModRenderTypes.CLOUD_DEPTH, 1);
            } else {
                drawSlabs(event, ModRenderTypes.CLOUD, SECOND_LAYER);
            }
            SLABS_IN_SIGHT.clear();
        } finally {
            profiler.pop();
        }
    }

    private static void look(RenderLevelStageEvent event) {
        ClientLevel level = Minecraft.getInstance().level;
        IN_SIGHT.clear();
        SLABS_IN_SIGHT.clear();
        List<TeslaArrayBlockEntity> cells = level == null ? null : cells(level);
        forgetSlabs(cells);
        if (cells == null || cells.isEmpty()) {
            return;
        }
        Vec3 cam = event.getCamera().getPosition();
        for (TeslaArrayBlockEntity array : cells) {
            Vec3 centre = centre(array);
            if (centre.distanceToSqr(cam.x, centre.y, cam.z) > DRAW_RANGE * DRAW_RANGE) {
                continue;
            }
            IN_SIGHT.add(array);
            if (ClientConfig.get(ClientConfig.STORM_CLOUD) && event.getFrustum().isVisible(slabBox(centre, array.stormRadius(), cloudFloor(array)))) {
                Slab slab = SLABS.computeIfAbsent(array.getBlockPos(), Slab::new);
                slab.refresh(centre, array.stormRadius(), cloudFloor(array), time(event, level), isLit(array, level), level.getGameTime());
                SLABS_IN_SIGHT.add(slab);
            }
        }
    }

    /** Round everything {@link #cloud} lays, and a tile more: one out of the picture is neither drawn nor laid anew every few ticks. */
    private static AABB slabBox(Vec3 centre, double radius, double floor) {
        return new AABB(centre.x - radius, floor, centre.z - radius, centre.x + radius, floor + CLOUD_THICKNESS, centre.z + radius).inflate(2 * TILE);
    }

    /** A cloud that lights up is a flash over the whole sky: none without bolts, and none for who has the game's own flashes of lightning hidden. */
    private static boolean isLit(TeslaArrayBlockEntity array, ClientLevel level) {
        return boltAge(array, level) >= 0 && ClientConfig.get(ClientConfig.STORM_BOLTS) && !Minecraft.getInstance().options.hideLightningFlash().get();
    }

    private static float time(RenderLevelStageEvent event, ClientLevel level) {
        return level.getGameTime() % 24_000L + event.getPartialTick().getGameTimeDeltaPartialTick(false);
    }

    /** The bolts and the rain of the storms in sight. */
    static void light(WorldLight light, RenderLevelStageEvent event) {
        ClientLevel level = Minecraft.getInstance().level;
        if (IN_SIGHT.isEmpty() || level == null) {
            return;
        }
        Vec3 cam = light.camera();
        for (TeslaArrayBlockEntity array : IN_SIGHT) {
            double floor = cloudFloor(array);
            if (ClientConfig.get(ClientConfig.STORM_BOLTS)) {
                bolt(light, array, level, floor);
            }
            if (ClientConfig.get(ClientConfig.STORM_RAIN) && inside(array, cam) && cam.y < floor) {
                rain(light, level, event.getCamera(), cam, time(event, level), floor);
            }
        }
    }

    /** Every slab in one pass: the render state set up once, each buffer drawn where it was baked, {@code share} as strong as it was baked. */
    private static void drawSlabs(RenderLevelStageEvent event, RenderType type, float share) {
        if (SLABS_IN_SIGHT.isEmpty()) {
            return;
        }
        type.setupRenderState();
        RenderSystem.setShaderColor(1, 1, 1, share);
        ShaderInstance shader = RenderSystem.getShader();
        if (shader != null) {
            for (Slab slab : SLABS_IN_SIGHT) {
                slab.draw(event.getModelViewMatrix(), event.getCamera().getPosition(), event.getProjectionMatrix(), shader);
            }
        }
        VertexBuffer.unbind();
        RenderSystem.setShaderColor(1, 1, 1, 1);
        type.clearRenderState();
    }

    /** Drop the slabs of cells that are over; {@code null} drops the lot. */
    private static void forgetSlabs(@Nullable List<TeslaArrayBlockEntity> cells) {
        if (SLABS.isEmpty()) {
            return;
        }
        Iterator<Map.Entry<BlockPos, Slab>> kept = SLABS.entrySet().iterator();
        while (kept.hasNext()) {
            Map.Entry<BlockPos, Slab> entry = kept.next();
            boolean up = cells != null && cells.stream().anyMatch(array -> array.getBlockPos().equals(entry.getKey()));
            if (!up) {
                entry.getValue().close();
                kept.remove();
            }
        }
    }

    /**
     * One cell's slab, baked relative to the cell's centre: the tiles and the rim, which never
     * move, with the shade of the moment. Baked again when the bolt lights it or goes out, when
     * the cell's size or height changes, and every {@link #SLAB_REBAKE} ticks for the drift.
     */
    private static final class Slab {
        private final BlockPos at;
        private @Nullable VertexBuffer mesh;
        private Vec3 centre = Vec3.ZERO;
        private double radius;
        private double floor;
        private boolean lit;
        private long bakedAt = Long.MIN_VALUE / 2;

        private Slab(BlockPos at) {
            this.at = at;
        }

        private void refresh(Vec3 centre, double radius, double floor, float time, boolean lit, long now) {
            boolean stale = mesh == null || lit != this.lit || radius != this.radius || floor != this.floor
                    || !centre.equals(this.centre) || now - bakedAt >= SLAB_REBAKE;
            if (!stale) {
                return;
            }
            this.centre = centre;
            this.radius = radius;
            this.floor = floor;
            this.lit = lit;
            bakedAt = now;
            bake(time);
        }

        private void bake(float time) {
            if (mesh != null) {
                mesh.close();
                mesh = null;
            }
            RenderType type = ModRenderTypes.CLOUD;
            PoseStack pose = new PoseStack();
            pose.translate(-centre.x, -centre.y, -centre.z);
            try (ByteBufferBuilder bytes = new ByteBufferBuilder(type.bufferSize())) {
                BufferBuilder builder = new BufferBuilder(bytes, VertexFormat.Mode.QUADS, type.format());
                cloud(pose, builder, centre, radius, floor, time, lit);
                MeshData data = builder.build();
                if (data == null) {
                    return;
                }
                VertexBuffer buffer = new VertexBuffer(VertexBuffer.Usage.STATIC);
                buffer.bind();
                buffer.upload(data);
                VertexBuffer.unbind();
                mesh = buffer;
            }
        }

        private void draw(Matrix4f view, Vec3 cam, Matrix4f projection, ShaderInstance shader) {
            if (mesh == null) {
                return;
            }
            Matrix4f model = new Matrix4f(view).translate(
                    (float) (centre.x - cam.x), (float) (centre.y - cam.y), (float) (centre.z - cam.z));
            mesh.bind();
            mesh.drawWithShader(model, projection, shader);
        }

        private void close() {
            if (mesh != null) {
                mesh.close();
                mesh = null;
            }
        }

        @Override
        public String toString() {
            return "storm slab at " + at;
        }
    }

    /**
     * The thunder, the rain and the splashes, none of which reaches past the cell.
     *
     * <p>Vanilla's own {@code LightningBolt} would have done the bolts in one line, but its
     * thunder plays at volume 10000 and its flash rides an entity tracked a quarter of a
     * kilometre: a deliberately local storm would have been heard and seen by everyone.
     */
    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        // In a frozen world the time stands still: a bolt that fell in its last tick would thunder with every one after it.
        if (level == null || minecraft.isPaused() || minecraft.player == null || !level.tickRateManager().runsNormally()) {
            return;
        }
        List<TeslaArrayBlockEntity> cells = cells(level);
        if (cells.isEmpty()) {
            return;
        }
        Vec3 cam = minecraft.gameRenderer.getMainCamera().getPosition();
        for (TeslaArrayBlockEntity array : cells) {
            Vec3 centre = centre(array);
            if (centre.distanceToSqr(cam.x, centre.y, cam.z) > DRAW_RANGE * DRAW_RANGE) {
                continue;
            }
            if (ClientConfig.get(ClientConfig.STORM_BOLTS) && boltAge(array, level) == 0) {
                Vec3 struck = struck(array, level);
                level.playLocalSound(struck.x, struck.y, struck.z, SoundEvents.LIGHTNING_BOLT_IMPACT,
                        SoundSource.WEATHER, 1.4F, 0.8F + hash((int) level.getGameTime()) * 0.4F, false);
                level.playLocalSound(centre.x, cam.y, centre.z, SoundEvents.LIGHTNING_BOLT_THUNDER,
                        SoundSource.WEATHER, 2.5F, 0.7F + hash((int) level.getGameTime() + 7) * 0.4F, false);
            }
            if (!ClientConfig.get(ClientConfig.STORM_RAIN) || !inside(array, cam)) {
                continue;
            }
            // Only when the world is not already raining: vanilla plays its own then. Under a roof it is heard on the roof, as the game's
            // own rain is, and ten blocks under the ground not at all.
            int roof = level.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(cam.x), Mth.floor(cam.z));
            if (!level.isRaining() && level.getGameTime() % RAIN_SOUND_INTERVAL == 0 && roof <= cam.y + 10) {
                boolean above = roof > cam.y + 1;
                level.playLocalSound(cam.x, above ? roof : cam.y, cam.z, above ? SoundEvents.WEATHER_RAIN_ABOVE : SoundEvents.WEATHER_RAIN,
                        SoundSource.WEATHER, above ? 0.1F : 0.22F, above ? 0.5F : 1.0F, false);
            }
            for (int i = 0; i < 4; i++) {
                double x = cam.x + (hash((int) level.getGameTime() * 4 + i) * 2 - 1) * RAIN_RADIUS;
                double z = cam.z + (hash((int) level.getGameTime() * 4 + i + 991) * 2 - 1) * RAIN_RADIUS;
                BlockPos ground = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING,
                        BlockPos.containing(x, cam.y, z));
                if (Math.abs(ground.getY() - cam.y) < 24) {
                    level.addParticle(ParticleTypes.RAIN, x, ground.getY() + 0.1, z, 0, 0, 0);
                }
            }
        }
    }

    // ------------------------------------------------------------------ what is drawn

    /**
     * The slab: tiles inside the cell's radius, faded out over the last few so the rim is soft,
     * shaded by a slow wave so it drifts, and rimmed with a wall where the disc ends.
     */
    private static void cloud(PoseStack pose, VertexConsumer buffer, Vec3 centre, double radius,
                              double floor, float time, boolean lit) {
        Matrix4f matrix = pose.last().pose();
        int tiles = (int) Math.ceil(radius / TILE);
        double fade = Math.max(TILE * 2.0, radius * 0.2);
        double top = floor + CLOUD_THICKNESS;
        for (int i = -tiles; i <= tiles; i++) {
            for (int j = -tiles; j <= tiles; j++) {
                double x = centre.x + i * TILE;
                double z = centre.z + j * TILE;
                double away = Math.sqrt((x - centre.x) * (x - centre.x) + (z - centre.z) * (z - centre.z));
                if (away > radius) {
                    continue;
                }
                float alpha = (float) Math.min(1.0, (radius - away) / fade) * (lit ? 0.92F : SLAB_ALPHA);
                float wave = 0.5F + 0.5F * (float) Math.sin(i * 0.7 + j * 0.5 + time * 0.02);
                float shade = (lit ? 1.9F : 1.0F) + wave * 0.55F;
                quadY(matrix, buffer, x, z, x + TILE, z + TILE, floor, shade * 0.8F, alpha);
                quadY(matrix, buffer, x, z, x + TILE, z + TILE, top, shade, alpha);
                // A wall where the next tile would be outside: the edge is what a cell is read by.
                if (away + TILE > radius) {
                    quadX(matrix, buffer, x, z, z + TILE, floor, top, shade * 0.9F, alpha);
                    quadZ(matrix, buffer, x, x + TILE, z, floor, top, shade * 0.9F, alpha);
                }
            }
        }
    }

    /** Streaks round the camera, falling and reused, billboarded on the camera's own left vector. */
    private static void rain(WorldLight light, ClientLevel level, Camera camera, Vec3 cam, float time, double floor) {
        light.from(cam.x, cam.y, cam.z);
        Vector3f left = camera.getLeftVector();
        float wide = 0.035F;
        float lx = left.x() * wide;
        float lz = left.z() * wide;
        double ceiling = Math.min(floor, cam.y + 12);
        for (int k = 0; k < RAIN_STREAKS; k++) {
            float x = (float) ((hash(k) * 2 - 1) * RAIN_RADIUS);
            float z = (float) ((hash(k + 7919) * 2 - 1) * RAIN_RADIUS);
            float fall = (time * 1.9F + hash(k + 104_729) * RAIN_FALL) % RAIN_FALL;
            float y = (float) (ceiling - fall - cam.y);
            // Rain falls on the first thing in its way: none of it is under a roof, in a cave or below the ground.
            if (cam.y + y < level.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(cam.x + x), Mth.floor(cam.z + z))) {
                continue;
            }
            float length = 0.5F + hash(k + 31) * 0.5F;
            float alpha = 0.30F + hash(k + 57) * 0.25F;
            light.corner(x - lx, y + length, z - lz, RAIN_R, RAIN_G, RAIN_B, alpha);
            light.corner(x - lx, y, z - lz, RAIN_R, RAIN_G, RAIN_B, alpha);
            light.corner(x + lx, y, z + lz, RAIN_R, RAIN_G, RAIN_B, alpha);
            light.corner(x + lx, y + length, z + lz, RAIN_R, RAIN_G, RAIN_B, alpha);
        }
    }

    /** One strike, from the cloud down onto a cage: eight crooked segments, drawn as crossed quads. */
    private static void bolt(WorldLight light, TeslaArrayBlockEntity array, Level level, double floor) {
        int age = boltAge(array, level);
        if (age < 0) {
            return;
        }
        Vec3 struck = struck(array, level);
        int seed = boltSeed(array, level);
        float alpha = 1.0F - age / (float) BOLT_LIFE;
        light.from(struck.x, 0, struck.z);

        // The halo first and the core over it: one thin strand reads as a scratch on the screen,
        // and this thing is meant to look like it is worth ten million FE.
        strand(light, seed, floor, struck.y, BOLT_WIDTH * 3.0F, alpha * 0.22F);
        strand(light, seed, floor, struck.y, BOLT_WIDTH, alpha);
        for (int fork = 0; fork < BOLT_FORKS; fork++) {
            int at = 2 + (int) (hash(seed + 900 + fork * 31) * (BOLT_SEGMENTS - 3));
            Vector3f from = point(seed, floor, struck.y, at);
            fork(light, seed + 1700 + fork * 53, from, struck.y, floor, alpha);
        }
    }

    /** One wandering strand from the cloud floor down to what it hits, as a pair of crossed ribbons. */
    private static void strand(LightQuads light, int seed, double floor, double bottom, float wide, float alpha) {
        for (int s = 0; s < BOLT_SEGMENTS; s++) {
            ribbon(light, point(seed, floor, bottom, s), point(seed, floor, bottom, s + 1), wide, alpha);
        }
    }

    /** A branch off the main strand: out to one side and down, thinner and fading as it goes. */
    private static void fork(LightQuads light, int seed, Vector3f from,
                             double bottom, double floor, float alpha) {
        int segments = 4;
        float reach = 4.0F + hash(seed) * 6.0F;
        float outX = (hash(seed + 11) * 2 - 1) * reach;
        float outZ = (hash(seed + 29) * 2 - 1) * reach;
        float drop = (float) ((from.y - bottom) * (0.3 + 0.4 * hash(seed + 47)));
        for (int s = 0; s < segments; s++) {
            Vector3f a = along(from, outX, outZ, drop, seed, s, segments);
            Vector3f b = along(from, outX, outZ, drop, seed, s + 1, segments);
            ribbon(light, a, b, BOLT_WIDTH * 0.6F, alpha * (1.0F - s / (float) segments));
        }
    }

    private static Vector3f along(Vector3f from, float outX, float outZ, float drop, int seed, int s, int segments) {
        float t = s / (float) segments;
        float jitterX = (hash(seed + s * 7 + 3) * 2 - 1) * 0.8F;
        float jitterZ = (hash(seed + s * 7 + 5) * 2 - 1) * 0.8F;
        return new Vector3f(from.x + outX * t + jitterX * t, from.y - drop * t, from.z + outZ * t + jitterZ * t);
    }

    /** Where a strand stands at one of its joints, counted from the spot it strikes: straight down, wandering most near the cloud. */
    private static Vector3f point(int seed, double floor, double bottom, int s) {
        float t = s / (float) BOLT_SEGMENTS;
        float y = (float) (floor + (bottom - floor) * t);
        return new Vector3f(
                (hash(seed + s) * 2 - 1) * BOLT_WANDER * (1 - t),
                y,
                (hash(seed + s + 313) * 2 - 1) * BOLT_WANDER * (1 - t));
    }

    /** Two quads crossed at right angles, so a strand has no thin side to look at. */
    private static void ribbon(LightQuads light, Vector3f a, Vector3f b, float wide, float alpha) {
        light.corner(a.x - wide, a.y, a.z, 1.0F, 1.0F, 1.0F, alpha);
        light.corner(b.x - wide, b.y, b.z, 0.85F, 0.90F, 1.0F, alpha);
        light.corner(b.x + wide, b.y, b.z, 0.85F, 0.90F, 1.0F, alpha);
        light.corner(a.x + wide, a.y, a.z, 1.0F, 1.0F, 1.0F, alpha);
        light.corner(a.x, a.y, a.z - wide, 1.0F, 1.0F, 1.0F, alpha);
        light.corner(b.x, b.y, b.z - wide, 0.85F, 0.90F, 1.0F, alpha);
        light.corner(b.x, b.y, b.z + wide, 0.85F, 0.90F, 1.0F, alpha);
        light.corner(a.x, a.y, a.z + wide, 1.0F, 1.0F, 1.0F, alpha);
    }

    // ------------------------------------------------------------------ where and when

    /** Every array on this client whose own storm is up. */
    private static List<TeslaArrayBlockEntity> cells(Level level) {
        List<TeslaArrayBlockEntity> found = new ArrayList<>();
        for (MultiblockControllerBlockEntity controller : MultiblockControllerBlockEntity.clientControllers(level)) {
            if (controller instanceof TeslaArrayBlockEntity array
                    && array.hasLocalStorm()
                    && array.structure() != null) {
                found.add(array);
            }
        }
        return found;
    }

    private static Vec3 centre(TeslaArrayBlockEntity array) {
        MultiblockControllerBlockEntity.Structure field = array.structure();
        return new Vec3((field.min().getX() + field.max().getX() + 1) / 2.0,
                field.max().getY() + 1,
                (field.min().getZ() + field.max().getZ() + 1) / 2.0);
    }

    private static double cloudFloor(TeslaArrayBlockEntity array) {
        return array.structure().max().getY() + 1 + CLOUD_GAP;
    }

    private static boolean inside(TeslaArrayBlockEntity array, Vec3 at) {
        Vec3 centre = centre(array);
        double radius = array.stormRadius();
        return centre.distanceToSqr(at.x, centre.y, at.z) <= radius * radius;
    }

    /** Ticks since this array's current bolt started, or -1 when none is up. */
    private static int boltAge(TeslaArrayBlockEntity array, Level level) {
        long tick = level.getGameTime() + Math.floorMod(array.getBlockPos().hashCode(), BOLT_INTERVAL);
        int age = (int) Math.floorMod(tick, BOLT_INTERVAL);
        return age < BOLT_LIFE ? age : -1;
    }

    private static int boltSeed(TeslaArrayBlockEntity array, Level level) {
        long tick = level.getGameTime() + Math.floorMod(array.getBlockPos().hashCode(), BOLT_INTERVAL);
        return array.getBlockPos().hashCode() * 31 + (int) Math.floorDiv(tick, BOLT_INTERVAL);
    }

    /** The cage this bolt lands on: the top of one rod, rolled from the bolt's own seed. */
    private static Vec3 struck(TeslaArrayBlockEntity array, Level level) {
        return array.rodTop((int) (hash(boltSeed(array, level)) * Integer.MAX_VALUE));
    }

    // ------------------------------------------------------------------ small stuff

    private static void quadY(Matrix4f matrix, VertexConsumer buffer, double x0, double z0,
                              double x1, double z1, double y, float shade, float alpha) {
        float r = CLOUD_R * shade;
        float g = CLOUD_G * shade;
        float b = CLOUD_B * shade;
        buffer.addVertex(matrix, (float) x0, (float) y, (float) z0).setColor(r, g, b, alpha);
        buffer.addVertex(matrix, (float) x0, (float) y, (float) z1).setColor(r, g, b, alpha);
        buffer.addVertex(matrix, (float) x1, (float) y, (float) z1).setColor(r, g, b, alpha);
        buffer.addVertex(matrix, (float) x1, (float) y, (float) z0).setColor(r, g, b, alpha);
    }

    private static void quadX(Matrix4f matrix, VertexConsumer buffer, double x, double z0, double z1,
                              double y0, double y1, float shade, float alpha) {
        float r = CLOUD_R * shade;
        float g = CLOUD_G * shade;
        float b = CLOUD_B * shade;
        buffer.addVertex(matrix, (float) x, (float) y0, (float) z0).setColor(r, g, b, alpha);
        buffer.addVertex(matrix, (float) x, (float) y0, (float) z1).setColor(r, g, b, alpha);
        buffer.addVertex(matrix, (float) x, (float) y1, (float) z1).setColor(r, g, b, alpha);
        buffer.addVertex(matrix, (float) x, (float) y1, (float) z0).setColor(r, g, b, alpha);
    }

    private static void quadZ(Matrix4f matrix, VertexConsumer buffer, double x0, double x1, double z,
                              double y0, double y1, float shade, float alpha) {
        float r = CLOUD_R * shade;
        float g = CLOUD_G * shade;
        float b = CLOUD_B * shade;
        buffer.addVertex(matrix, (float) x0, (float) y0, (float) z).setColor(r, g, b, alpha);
        buffer.addVertex(matrix, (float) x1, (float) y0, (float) z).setColor(r, g, b, alpha);
        buffer.addVertex(matrix, (float) x1, (float) y1, (float) z).setColor(r, g, b, alpha);
        buffer.addVertex(matrix, (float) x0, (float) y1, (float) z).setColor(r, g, b, alpha);
    }

    /** A cheap deterministic 0..1 from an int: the rain and the bolts are rolled, never stored. */
    private static float hash(int n) {
        n = (n ^ 61) ^ (n >>> 16);
        n += n << 3;
        n ^= n >>> 4;
        n *= 0x27D4EB2D;
        n ^= n >>> 15;
        return (n & 0xFFFF) / 65_535.0F;
    }
}
