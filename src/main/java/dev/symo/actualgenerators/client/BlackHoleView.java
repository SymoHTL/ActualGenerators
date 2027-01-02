package dev.symo.actualgenerators.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.hole.BlackHoleEntity;
import dev.symo.actualgenerators.hole.BlackHoles;
import dev.symo.actualgenerators.hole.CellShape;
import dev.symo.actualgenerators.hole.Hole;
import dev.symo.actualgenerators.hole.HoleLook;
import dev.symo.actualgenerators.machine.LiveChunks;
import dev.symo.actualgenerators.network.EatenBlocksPayload;
import dev.symo.actualgenerators.network.HoleEventPayload;
import dev.symo.actualgenerators.registry.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * What is seen of the black holes, loose or in a cell: each one itself, bent ({@link HoleShader}) up to {@value #BENT_WITHIN} blocks away and
 * plain beyond that, the blocks that fly into it, the white flash and the shaking ground when something befalls it, and the rings on a force
 * field where something went through. What it looks like in numbers is {@link HoleLook}'s.
 *
 * <p>Cost: a look at an empty list a tick and a frame while there is no hole. For each hole in sight the shader, or 870 faces of the plain
 * form; at most {@value #FALLING_AT_MOST} small blocks; for a cell within {@value #PASSES_SEEN} blocks one look a tick for what flies
 * about it, and up to 500 small faces for each ring while it runs.
 */
@EventBusSubscriber(modid = ActualGenerators.MODID, value = Dist.CLIENT)
public final class BlackHoleView {
    private static final double BENT_WITHIN = 48;
    private static final double DRAWN_WITHIN = 256;
    /** So many at most are bent in one frame, the nearest: each takes a copy of it. */
    private static final int BENT_AT_ONCE = 4;
    private static final int FALLING_AT_MOST = 96;
    private static final double PASSES_SEEN = 48;
    private static final int RIPPLES_AT_MOST = 12;
    private static final double SHAKES_WITHIN = 48;
    private static final int SHAKES_FOR = 40;

    private record Bit(Vec3 middle, double radius, BlockState state, HoleLook.Falling way) {
    }

    private record Ripple(Vec3 middle, Vector3f through, long since) {
    }

    private static final List<Bit> FALLING = new ArrayList<>();
    private static final List<Ripple> RIPPLES = new ArrayList<>();
    /** Those this frame draws in the plain form: their disc is a light and comes after the ball. */
    private static final List<Hole> PLAIN = new ArrayList<>();
    private static @Nullable ClientLevel seenIn;
    private static long ticks;

    /** How white the screen is, and how much of that goes a tick. */
    private static float white;
    private static float whiteBefore;
    private static float fades;
    /** When the ground begins to shake, and how strongly, in degrees. */
    private static long shakesFrom = Long.MIN_VALUE / 2;
    private static double shakes;

    private BlackHoleView() {
    }

    // ------------------------------------------------------------------ what the server tells

    static void befell(HoleEventPayload event) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        seeIn(level);
        if (level == null || minecraft.player == null) {
            return;
        }
        Vec3 at = new Vec3(event.at());
        Vec3 camera = minecraft.gameRenderer.getMainCamera().getPosition();
        double far = at.distanceTo(camera);
        // The boom comes after the silence, and the ground with it.
        float flash = 1;
        int silence = 11;
        double degrees = 1.2;
        switch (event.kind()) {
            case BORN -> {
            }
            case BROKE_OUT -> {
                flash = 0.8F;
                silence = 2;
                degrees = 1;
            }
            case FELL_IN -> {
                flash = 0.6F;
                silence = 14;
                degrees = 0.8;
            }
            case FADED -> {
                flash = 0.25F;
                silence = 14;
                degrees = 0.2;
            }
        }
        double facing = far < 2 ? 1 : 0.5 + 0.5 * Math.max(0, at.subtract(camera).normalize().dot(Vec3.directionFromRotation(minecraft.player.getXRot(), minecraft.player.getYRot())));
        double light = flash * facing * Math.clamp(1 - (far - 24) / (HoleEventPayload.SEEN_FROM - 24), 0, 1);
        if (level.clip(new ClipContext(camera, at, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, minecraft.player)).getType() == HitResult.Type.BLOCK) {
            light *= 0.5;
        }
        if (minecraft.options.hideLightningFlash().get()) {
            light *= 0.15;
        }
        if (light > white) {
            white = (float) light;
            whiteBefore = white;
            fades = event.kind() == HoleEventPayload.Kind.BORN ? 0.022F : 0.03F;
        }
        shakesFrom = ticks + silence;
        shakes = degrees * Math.clamp(1 - far / SHAKES_WITHIN, 0, 1);
    }

    static void ate(EatenBlocksPayload eaten) {
        ClientLevel level = Minecraft.getInstance().level;
        seeIn(level);
        if (level == null || !(level.getEntity(eaten.hole()) instanceof BlackHoleEntity hole)) {
            return;
        }
        Vec3 middle = hole.middle();
        for (EatenBlocksPayload.Eaten block : eaten.blocks()) {
            if (FALLING.size() < FALLING_AT_MOST) {
                FALLING.add(new Bit(middle, hole.radius(1), block.state(), new HoleLook.Falling(block.pos().getCenter().subtract(middle).toVector3f())));
            }
        }
    }

    // ------------------------------------------------------------------ a tick

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        seeIn(level);
        if (level == null || minecraft.isPaused() || !level.tickRateManager().runsNormally()) {
            return;
        }
        ticks++;
        whiteBefore = white;
        white = Math.max(0, white - fades);
        FALLING.removeIf(bit -> !bit.way().tick(bit.radius()));
        RIPPLES.removeIf(ripple -> ticks - ripple.since() > HoleLook.RIPPLES);
        boolean any = false;
        for (Hole hole : BlackHoles.in(level)) {
            any = true;
            if (!hole.isLoose() && isThere(hole)) {
                hole.clientTick();
                seeWhatPasses(level, hole, minecraft.gameRenderer.getMainCamera().getPosition());
            }
        }
        if (!any) {
            HoleShader.letGo();
        }
    }

    /** Whatever went through the force field since the last tick: a ring where it did, and its sound. */
    private static void seeWhatPasses(ClientLevel level, Hole hole, Vec3 camera) {
        Vec3 middle = hole.middle();
        if (middle.distanceToSqr(camera) > PASSES_SEEN * PASSES_SEEN) {
            return;
        }
        AABB about = AABB.ofSize(middle, CellShape.SIZE + 4, CellShape.SIZE + 4, CellShape.SIZE + 4);
        for (Entity entity : level.getEntities((Entity) null, about, thing -> thing instanceof ItemEntity || thing instanceof Projectile || thing instanceof ExperienceOrb)) {
            Vec3 now = entity.getBoundingBox().getCenter();
            Vec3 before = now.subtract(entity.position()).add(entity.xOld, entity.yOld, entity.zOld);
            if (before.distanceToSqr(now) > 64) {
                continue;
            }
            for (Vector3f through : CellShape.passed(before.subtract(middle).toVector3f(), now.subtract(middle).toVector3f())) {
                if (RIPPLES.size() < RIPPLES_AT_MOST) {
                    RIPPLES.add(new Ripple(middle, through, ticks));
                    level.playLocalSound(middle.x + through.x, middle.y + through.y, middle.z + through.z, ModSounds.CELL_PASSES.get(), SoundSource.BLOCKS,
                            0.4F, 0.9F + 0.2F * level.random.nextFloat(), false);
                }
            }
        }
    }

    /** A chunk that went out of sight takes its blocks with it and does not say so. */
    private static boolean isThere(Hole hole) {
        return hole instanceof BlockEntity block ? LiveChunks.stands(block) : !(hole instanceof Entity entity) || !entity.isRemoved();
    }

    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        seeIn(null);
    }

    /** Another world, or none: nothing of the last one is seen in it. */
    private static void seeIn(@Nullable ClientLevel level) {
        if (level != seenIn) {
            seenIn = level;
            FALLING.clear();
            RIPPLES.clear();
            PLAIN.clear();
            HoleShader.letGo();
            white = 0;
            whiteBefore = 0;
            shakes = 0;
        }
    }

    // ------------------------------------------------------------------ a frame

    /** The holes themselves, before the lights and the game's water and glass. */
    static void render(RenderLevelStageEvent event) {
        PLAIN.clear();
        ClientLevel level = seenIn;
        if (level == null || BlackHoles.in(level).isEmpty() && FALLING.isEmpty()) {
            return;
        }
        ProfilerFiller profiler = Minecraft.getInstance().getProfiler();
        profiler.push("actualgenerators_black_hole");
        try {
            float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
            Vec3 camera = event.getCamera().getPosition();
            drawWhatFalls(event, level, camera, partial);
            List<Hole> seen = new ArrayList<>();
            for (Hole hole : BlackHoles.in(level)) {
                double radius = hole.radius(partial);
                double wide = 2 * HoleLook.bends(radius, HoleLook.disc(radius, hole.isLoose()));
                if (radius > 0.004 && isThere(hole) && hole.middle().distanceToSqr(camera) < DRAWN_WITHIN * DRAWN_WITHIN
                        && event.getFrustum().isVisible(AABB.ofSize(hole.middle(), wide, wide, wide))) {
                    seen.add(hole);
                }
            }
            seen.sort(Comparator.comparingDouble(hole -> -hole.middle().distanceToSqr(camera)));
            boolean bent = HoleShader.isUsable();
            for (int at = 0; at < seen.size(); at++) {
                Hole hole = seen.get(at);
                float radius = (float) hole.radius(partial);
                Vector3f middle = hole.middle().subtract(camera).toVector3f();
                if (bent && seen.size() - at <= BENT_AT_ONCE && middle.lengthSquared() < BENT_WITHIN * BENT_WITHIN) {
                    HoleShader.draw(event, middle, radius, HoleLook.disc(radius, hole.isLoose()), (level.getGameTime() % 240 + partial) / 20);
                } else {
                    PLAIN.add(hole);
                    drawBall(middle, radius);
                }
            }
        } finally {
            profiler.pop();
        }
    }

    private static void drawBall(Vector3f middle, float radius) {
        MultiBufferSource.BufferSource buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        VertexConsumer ball = buffers.getBuffer(ModRenderTypes.BLACK_BALL);
        HoleLook.ball((x, y, z, red, green, blue, alpha) -> ball.addVertex(middle.x + x, middle.y + y, middle.z + z).setColor(red, green, blue, alpha), radius);
        buffers.endBatch(ModRenderTypes.BLACK_BALL);
    }

    /** Blocks that were eaten just now, each drawn as the game draws one that somebody holds. */
    private static void drawWhatFalls(RenderLevelStageEvent event, ClientLevel level, Vec3 camera, float partial) {
        if (FALLING.isEmpty()) {
            return;
        }
        MultiBufferSource.BufferSource buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        PoseStack pose = event.getPoseStack();
        for (Bit bit : FALLING) {
            Vec3 at = bit.middle().add(new Vec3(bit.way().at(partial)));
            float size = bit.way().size(partial);
            pose.pushPose();
            pose.translate(at.x - camera.x, at.y - camera.y, at.z - camera.z);
            pose.mulPose(Axis.YP.rotation(bit.way().spin(partial)));
            pose.mulPose(Axis.XP.rotation(bit.way().spin(partial) * 0.7F));
            pose.scale(size, size, size);
            pose.translate(-0.5F, -0.5F, -0.5F);
            Minecraft.getInstance().getBlockRenderer().renderSingleBlock(bit.state(), pose, buffers, LevelRenderer.getLightColor(level, BlockPos.containing(at)),
                    OverlayTexture.NO_OVERLAY, ModelData.EMPTY, null);
            pose.popPose();
        }
        buffers.endBatch();
    }

    /** What of it is a light: the disc of the plain form, and the rings on a field. */
    static void light(WorldLight light, RenderLevelStageEvent event) {
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        for (Hole hole : PLAIN) {
            float radius = (float) hole.radius(partial);
            HoleLook.flatDisc(light.from(hole.middle().x, hole.middle().y, hole.middle().z), radius, HoleLook.disc(radius, hole.isLoose()), ticks % 72_000 + partial);
        }
        for (Ripple ripple : RIPPLES) {
            Vec3 middle = ripple.middle();
            HoleLook.ripple(light.from(middle.x, middle.y, middle.z), ripple.through(), light.camera().subtract(middle).toVector3f(), ticks - ripple.since() + partial);
        }
    }

    /** The white of a flash, over everything but what the player reads. Called with the mod's own bus, by {@link ModClientEvents}. */
    static void register(RegisterGuiLayersEvent event) {
        event.registerBelowAll(ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID, "black_hole_flash"), (graphics, delta) -> {
            float now = Mth.lerp(delta.getGameTimeDeltaPartialTick(false), whiteBefore, white);
            if (now > 0.01F && !Minecraft.getInstance().options.hideGui) {
                int alpha = (int) (255 * Math.min(1, now * now * (3 - 2 * now)));
                graphics.fill(0, 0, graphics.guiWidth(), graphics.guiHeight(), alpha << 24 | 0xFFFFFF);
            }
        });
    }

    /**
     * The ground shakes when one is born or ends, trembles near one that still grows and round a cell that will not hold it for long. By the
     * game's own slider for effects of the screen: none at 0. Where one aims is the player's and not the camera's, so it does not move.
     */
    @SubscribeEvent
    public static void onCamera(ViewportEvent.ComputeCameraAngles event) {
        ClientLevel level = seenIn;
        if (level == null) {
            return;
        }
        double now = ticks + event.getPartialTick();
        double since = now - shakesFrom;
        double degrees = since >= 0 && since < SHAKES_FOR ? shakes * (1 - since / SHAKES_FOR) * (1 - since / SHAKES_FOR) : 0;
        for (Hole hole : BlackHoles.in(level)) {
            double far = hole.middle().distanceTo(event.getCamera().getPosition());
            boolean growing = hole instanceof BlackHoleEntity loose ? loose.reach() < ServerConfig.valueOr(ServerConfig.HOLE_REACH, 11)
                    : hole.mass().size() > ServerConfig.valueOr(ServerConfig.CELL_BREAKS_ABOVE, 90.0);
            if (growing && far < 24) {
                degrees = Math.max(degrees, 0.15 * (1 - far / 24));
            }
        }
        degrees *= Minecraft.getInstance().options.screenEffectScale().get();
        if (degrees > 0) {
            event.setPitch(event.getPitch() + (float) (degrees * Math.sin(now * 2.9)));
            event.setYaw(event.getYaw() + (float) (0.7 * degrees * Math.sin(now * 2.3 + 1)));
            event.setRoll(event.getRoll() + (float) (1.2 * degrees * Math.sin(now * 3.7 + 2)));
        }
    }
}
