package dev.symo.actualgenerators.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.item.gear.DrillReach;
import dev.symo.actualgenerators.item.gear.TuningDrillItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderHighlightEvent;

import java.util.ArrayList;
import java.util.List;

/**
 * The game's own outline round every block a Tuning Drill would take with the one looked at.
 *
 * <p>Cost: nothing without a drill in hand or in its one-block setting. Which blocks go is worked
 * out when the look, the setting or a crouch changes and else every {@link #KEPT} ticks; a frame
 * draws the shapes that were found, at most a whole vein ({@code veinBlocks}) of them.
 */
@EventBusSubscriber(modid = ActualGenerators.MODID, value = Dist.CLIENT)
public final class DrillOutline {
    /** Ticks an answer is kept: a block that went meanwhile stays outlined that long at most. */
    private static final int KEPT = 4;
    /** The game's own outline: black, two fifths of it. */
    private static final float ALPHA = 0.4F;

    private record Asked(BlockPos pos, Direction face, TuningDrillItem.Mode mode, boolean crouching) {
    }

    private record Outlined(BlockPos pos, VoxelShape shape) {
    }

    private static Asked asked;
    private static long askedAt;
    private static List<Outlined> outlined = List.of();

    private DrillOutline() {
    }

    @SubscribeEvent
    public static void onHighlight(RenderHighlightEvent.Block event) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        ClientLevel level = minecraft.level;
        if (player == null || level == null || event.getCamera().getEntity() != player) {
            return;
        }
        ItemStack drill = player.getMainHandItem();
        if (!(drill.getItem() instanceof TuningDrillItem) || TuningDrillItem.mode(drill) == TuningDrillItem.Mode.SINGLE) {
            return;
        }
        look(level, player, drill, event.getTarget());
        if (outlined.isEmpty()) {
            return;
        }
        Vec3 camera = event.getCamera().getPosition();
        VertexConsumer lines = event.getMultiBufferSource().getBuffer(RenderType.lines());
        for (Outlined block : outlined) {
            draw(event.getPoseStack(), lines, block.shape(), block.pos().getX() - camera.x, block.pos().getY() - camera.y,
                    block.pos().getZ() - camera.z);
        }
    }

    private static void look(ClientLevel level, LocalPlayer player, ItemStack drill, BlockHitResult target) {
        Asked now = new Asked(target.getBlockPos(), target.getDirection(), TuningDrillItem.mode(drill), player.isSecondaryUseActive());
        long time = level.getGameTime();
        if (now.equals(asked) && time >= askedAt && time < askedAt + KEPT) {
            return;
        }
        asked = now;
        askedAt = time;
        List<Outlined> found = new ArrayList<>();
        for (BlockPos pos : DrillReach.alongWith(level, player, drill, now.pos(), now.face())) {
            found.add(new Outlined(pos, level.getBlockState(pos).getShape(level, pos, CollisionContext.of(player))));
        }
        outlined = found;
    }

    private static void draw(PoseStack poseStack, VertexConsumer lines, VoxelShape shape, double x, double y, double z) {
        PoseStack.Pose pose = poseStack.last();
        shape.forAllEdges((x1, y1, z1, x2, y2, z2) -> {
            float dx = (float) (x2 - x1);
            float dy = (float) (y2 - y1);
            float dz = (float) (z2 - z1);
            float length = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
            lines.addVertex(pose, (float) (x1 + x), (float) (y1 + y), (float) (z1 + z)).setColor(0.0F, 0.0F, 0.0F, ALPHA)
                    .setNormal(pose, dx / length, dy / length, dz / length);
            lines.addVertex(pose, (float) (x2 + x), (float) (y2 + y), (float) (z2 + z)).setColor(0.0F, 0.0F, 0.0F, ALPHA)
                    .setNormal(pose, dx / length, dy / length, dz / length);
        });
    }
}
