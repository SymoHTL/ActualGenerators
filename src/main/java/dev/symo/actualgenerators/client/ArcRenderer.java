package dev.symo.actualgenerators.client;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.item.gear.CasterMuzzle;
import dev.symo.actualgenerators.network.ArcPayload.Barrel;
import dev.symo.actualgenerators.network.ArcPayload;
import dev.symo.actualgenerators.world.LightQuads;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * The arcs of an Arc Pylon, from its ball through every mob they struck; of an Arc Cutter, from one mob to the next; and of an Arc Caster, from
 * the tip of its barrel, which they stay on for as long as they are seen ({@link CasterMuzzles}).
 *
 * <p>Cost: nothing while nobody strikes. A flash is at most eight arcs of eight jumps for
 * {@link #LIFE} ticks, two strands of crossed quads a piece, all in the one batch of {@link
 * WorldLight}; a pylon sends one every four ticks at most.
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

    private record Flash(ArcPayload thrown, long born) {
    }

    private static final List<Flash> FLASHES = new ArrayList<>();

    private ArcRenderer() {
    }

    static void show(ArcPayload arcs) {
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

    static void light(WorldLight light, RenderLevelStageEvent event) {
        ClientLevel level = Minecraft.getInstance().level;
        if (FLASHES.isEmpty() || level == null) {
            return;
        }
        long now = level.getGameTime();
        // A flash from before a change of dimension is as old as the other clock makes it: gone either way.
        FLASHES.removeIf(flash -> now - flash.born() >= LIFE || now < flash.born());
        Vec3 camera = light.camera();
        light.from(camera.x, camera.y, camera.z);
        for (Flash flash : FLASHES) {
            float alpha = 1.0F - (now - flash.born()) / (float) LIFE;
            // The way crackles: another one every second tick.
            int seed = (int) (flash.born() * 31 + (now - flash.born()) / 2);
            Barrel barrel = flash.thrown().barrel().orElse(null);
            for (List<Vector3f> arc : flash.thrown().arcs()) {
                if (!arc.isEmpty() && camera.distanceToSqr(new Vec3(arc.getFirst())) < DRAW_RANGE * DRAW_RANGE) {
                    // From the camera on, which the barrel is right before.
                    List<Vector3f> seen = new ArrayList<>(arc.size());
                    arc.forEach(point -> seen.add(new Vector3f((float) (point.x - camera.x), (float) (point.y - camera.y), (float) (point.z - camera.z))));
                    Vector3f tip = barrel == null ? null : CasterMuzzles.of(barrel, event);
                    if (tip != null) {
                        seen.set(0, tip);
                    }
                    seed = draw(light, seen, seed, alpha, barrel != null);
                }
            }
        }
    }

    private static int draw(LightQuads light, List<Vector3f> arc, int seed, float alpha, boolean fromABarrel) {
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
            boolean thin = fromABarrel && jump == 1;
            float wide = thin ? CasterMuzzle.width(0) : 1;
            for (int kink = 1; kink <= kinks; kink++) {
                Vector3f next = new Vector3f(from).lerp(to, kink / (float) kinks);
                float wideThere = thin ? CasterMuzzle.width(length * kink / kinks) : 1;
                if (kink < kinks) {
                    next.add(new Vector3f(side).mul((hash(seed++) * 2 - 1) * WANDER * wideThere));
                    next.add(new Vector3f(up).mul((hash(seed++) * 2 - 1) * WANDER * wideThere));
                }
                strand(light, at, next, side, HALO * wide, HALO * wideThere, 0.35F, 0.62F, 1.0F, alpha * 0.30F);
                strand(light, at, next, up, HALO * wide, HALO * wideThere, 0.35F, 0.62F, 1.0F, alpha * 0.30F);
                strand(light, at, next, side, CORE * wide, CORE * wideThere, 0.88F, 0.95F, 1.0F, alpha);
                strand(light, at, next, up, CORE * wide, CORE * wideThere, 0.88F, 0.95F, 1.0F, alpha);
                at = next;
                wide = wideThere;
            }
        }
        return seed;
    }

    private static void strand(LightQuads light, Vector3f from, Vector3f to, Vector3f side,
                               float wide, float wideThere, float red, float green, float blue, float alpha) {
        light.corner(from.x - side.x * wide, from.y - side.y * wide, from.z - side.z * wide, red, green, blue, alpha);
        light.corner(to.x - side.x * wideThere, to.y - side.y * wideThere, to.z - side.z * wideThere, red, green, blue, alpha);
        light.corner(to.x + side.x * wideThere, to.y + side.y * wideThere, to.z + side.z * wideThere, red, green, blue, alpha);
        light.corner(from.x + side.x * wide, from.y + side.y * wide, from.z + side.z * wide, red, green, blue, alpha);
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
