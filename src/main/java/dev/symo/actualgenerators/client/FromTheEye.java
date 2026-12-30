package dev.symo.actualgenerators.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.debug.DebugRenderer;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Boxes of the world, their corners counted from the eye before they are drawn.
 *
 * <p>What is drawn is a float, and a float a million blocks out knows a sixteenth of a block at best. A corner handed over as
 * it stands in the world, with the way back to the camera in the pose, jumped by that much with every step a player took there.
 * Gate: {@code checkTheWorldIsDrawnFromTheEye}.
 */
final class FromTheEye {
    private FromTheEye() {
    }

    /** The twelve edges of a box of the world. */
    static void edges(PoseStack pose, VertexConsumer lines, AABB box, Vec3 eye, float red, float green, float blue, float alpha) {
        LevelRenderer.renderLineBox(pose, lines, box.move(-eye.x, -eye.y, -eye.z), red, green, blue, alpha);
    }

    /** A box of the world, filled. */
    static void filled(PoseStack pose, MultiBufferSource buffers, AABB box, Vec3 eye, float red, float green, float blue, float alpha) {
        DebugRenderer.renderFilledBox(pose, buffers, box.move(-eye.x, -eye.y, -eye.z), red, green, blue, alpha);
    }
}
