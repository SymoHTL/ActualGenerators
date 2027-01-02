package dev.symo.actualgenerators.client;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.machine.SoundPlace;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity.Structure;
import dev.symo.actualgenerators.network.BeamPayload;
import dev.symo.actualgenerators.processing.BeamHum;
import dev.symo.actualgenerators.processing.BeamLight;
import dev.symo.actualgenerators.processing.BeamShow;
import dev.symo.actualgenerators.processing.BeamShow.Moment;
import dev.symo.actualgenerators.processing.CollisionLight;
import dev.symo.actualgenerators.processing.ParticleColliderBlockEntity;
import dev.symo.actualgenerators.processing.RingLight;
import dev.symo.actualgenerators.world.LightQuads;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Map;

/**
 * The light of every Particle Collider in sight that runs: one light that races round in the tube, and what is seen of a collision, with
 * the camera's shake. What it looks like is {@link RingLight}'s and {@link CollisionLight}'s, how it moves
 * {@link BeamShow}'s; this knows the rings and draws them, all in the one batch of {@link WorldLight}.
 *
 * <p>No block entity's own renderer, which would be gone with the controller behind one's back while half the ring is still in sight.
 *
 * <p>Cost: a map lookup a tick and a frame for each ring that runs, nothing while none does. A frame of a ring in sight writes 100 to
 * 740 quads, and up to 1,050 right after a collision ({@code knowledge/drawn-in-the-world.md}).
 */
@EventBusSubscriber(modid = ActualGenerators.MODID, value = Dist.CLIENT)
public final class ColliderLights {
    /** Blocks from the box of a ring to the eye. */
    private static final double DRAW_RANGE = 96;
    /** How far a light lies before its face, and what is added to that a block away from the eye: far off the game knows depths less well. */
    private static final float LIFT = 0.02F;
    private static final float LIFT_A_BLOCK = 0.0006F;

    private record Shown(BeamShow show, RingLight ring, int across) {
    }

    private static final Map<BlockPos, Shown> RINGS = new HashMap<>();
    private static final BeamLight.Flashes FLASHES = new BeamLight.Flashes();
    private static @Nullable ClientLevel seenIn;
    private static long ticks;

    private ColliderLights() {
    }

    static void hear(BeamPayload payload) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        seeIn(level);
        ParticleColliderBlockEntity collider = level == null ? null : standing(level, payload.controller());
        if (collider == null) {
            return;
        }
        int across = across(collider.structure());
        Shown shown = RINGS.get(payload.controller());
        if (shown == null || shown.across() != across) {
            RingLight ring = RingLight.of(collider.stop());
            shown = new Shown(new BeamShow(ring.round()), ring, across);
            RINGS.put(payload.controller(), shown);
        }
        // Who has the game's own flashes of lightning hidden gets none of ours.
        shown.show().hear(payload.news(), () -> minecraft.options.hideLightningFlash().get() ? BeamLight.Flashes.FAINT : FLASHES.next(ticks));
    }

    /** The collider with its controller there, or null for one that is gone, does not stand or is not loaded. */
    private static @Nullable ParticleColliderBlockEntity standing(ClientLevel level, BlockPos controller) {
        return level.getBlockEntity(controller) instanceof ParticleColliderBlockEntity collider && collider.structure() != null && collider.stop() > 0
                ? collider : null;
    }

    /**
     * What is heard of the ring whose hum comes from there, at the last tick: null for a ring nothing is seen of, whose hum is as the server says it.
     * A look over the rings in sight, and two dozen places of the one while its light comes by less than once a second.
     */
    static @Nullable Heard heard(SoundPlace place, Vec3 ear) {
        ClientLevel level = seenIn;
        if (level == null || level != Minecraft.getInstance().level) {
            return null;
        }
        for (Map.Entry<BlockPos, Shown> ring : RINGS.entrySet()) {
            BlockPos controller = ring.getKey();
            ParticleColliderBlockEntity collider = standing(level, controller);
            // The game sends a place in floats: millions of blocks out it is a fraction of a block off.
            if (collider == null || collider.soundPlace().at().distanceToSqr(place.at()) >= 1) {
                continue;
            }
            Shown shown = ring.getValue();
            BeamHum hum = BeamHum.of(shown.ring(), shown.show().at(1), RingLight.inShape(within(ear, controller), collider.facing(), shown.across()));
            Vector3f from = RingLight.inWorld(hum.from(), collider.facing(), shown.across());
            return new Heard(hum.pitch(), hum.swell(), from.sub(within(place.at(), controller)));
        }
        return null;
    }

    /** @param swell what is left of the hum's loudness, {@code off} where it comes from, counted from its place */
    record Heard(float pitch, float swell, Vector3f off) {
    }

    /** A place counted from the corner of a block. */
    private static Vector3f within(Vec3 place, BlockPos block) {
        return new Vector3f((float) (place.x - block.getX()), (float) (place.y - block.getY()), (float) (place.z - block.getZ()));
    }

    private static int across(Structure box) {
        return Math.min(box.max().getX() - box.min().getX(), box.max().getZ() - box.min().getZ()) + 1;
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        ClientLevel level = Minecraft.getInstance().level;
        seeIn(level);
        if (level == null || RINGS.isEmpty() || Minecraft.getInstance().isPaused() || !level.tickRateManager().runsNormally()) {
            return;
        }
        ticks++;
        boolean calm = Minecraft.getInstance().options.hideLightningFlash().get();
        RINGS.entrySet().removeIf(entry -> {
            ParticleColliderBlockEntity collider = standing(level, entry.getKey());
            if (collider == null || across(collider.structure()) != entry.getValue().across()) {
                return true;
            }
            entry.getValue().show().tick(calm);
            return entry.getValue().show().over();
        });
    }

    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        seeIn(null);
    }

    /** Another world, or none: nothing of the last one is seen in it. */
    private static void seeIn(@Nullable ClientLevel level) {
        if (level != seenIn) {
            seenIn = level;
            RINGS.clear();
        }
    }

    static void light(WorldLight light, RenderLevelStageEvent event) {
        if (RINGS.isEmpty() || seenIn == null) {
            return;
        }
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        Vec3 camera = light.camera();
        RINGS.forEach((controller, shown) -> {
            ParticleColliderBlockEntity collider = standing(seenIn, controller);
            Moment moment = shown.show().at(partial);
            if (collider == null || moment.dark()) {
                return;
            }
            AABB box = AABB.encapsulatingFullBlocks(collider.structure().min(), collider.structure().max());
            double far = Math.sqrt(box.distanceToSqr(camera));
            if (far > DRAW_RANGE || !event.getFrustum().isVisible(box.inflate(moment.collides() ? CollisionLight.REACH : 1))) {
                return;
            }
            Direction facing = collider.facing();
            Vector3f eye = RingLight.inShape(within(camera, controller), facing, shown.across());
            LightQuads world = RingLight.over(light.from(controller.getX(), controller.getY(), controller.getZ()), facing, shown.across());
            float lift = LIFT + LIFT_A_BLOCK * (float) far;
            shown.ring().write(world, moment, lift);
            CollisionLight.write(world, eye, shown.across(), shown.ring(), moment, lift);
        });
    }

    /**
     * A light shake for who stands near a collision, by the game's own slider for effects of the screen: none at 0. Where one aims is the
     * player's and not the camera's, so it does not move.
     */
    @SubscribeEvent
    public static void onCamera(ViewportEvent.ComputeCameraAngles event) {
        if (RINGS.isEmpty() || seenIn == null) {
            return;
        }
        double slider = Minecraft.getInstance().options.screenEffectScale().get();
        Vec3 camera = event.getCamera().getPosition();
        RINGS.forEach((controller, shown) -> {
            Moment moment = shown.show().at((float) event.getPartialTick());
            ParticleColliderBlockEntity collider = moment.sinceHit() < BeamLight.SHAKE_TICKS ? standing(seenIn, controller) : null;
            if (collider == null) {
                return;
            }
            // The middle of the detector is a block behind the controller and one above it.
            double blocks = camera.distanceTo(controller.relative(collider.facing().getOpposite()).above().getCenter());
            double degrees = BeamLight.shake(moment.sinceHit(), blocks) * moment.shake() * slider;
            if (degrees > 0) {
                event.setPitch(event.getPitch() + (float) (degrees * Math.sin(moment.sinceHit() * 2.9)));
                event.setYaw(event.getYaw() + (float) (0.7 * degrees * Math.sin(moment.sinceHit() * 2.3 + 1)));
                event.setRoll(event.getRoll() + (float) (1.2 * degrees * Math.sin(moment.sinceHit() * 3.7 + 2)));
            }
        });
    }
}
