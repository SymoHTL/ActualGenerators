package dev.symo.actualgenerators.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.symo.actualgenerators.hole.ShotPebble;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;

/** What a Slingshot shot, as the game draws a snowball and half as large; smaller yet while it falls into a hole. */
final class PebbleRenderer extends ThrownItemRenderer<ShotPebble> {
    private static final float SIZE = 0.6F;

    PebbleRenderer(EntityRendererProvider.Context context) {
        super(context, SIZE, false);
    }

    @Override
    public void render(ShotPebble pebble, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        if (pebble.isInvisible()) {
            return;
        }
        float size = pebble.shown(partialTick);
        pose.pushPose();
        pose.scale(size, size, size);
        super.render(pebble, yaw, partialTick, pose, buffers, light);
        pose.popPose();
    }
}
