package dev.symo.actualgenerators.client;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.item.PadArea;
import dev.symo.actualgenerators.logistics.LogicPadBlock;
import dev.symo.actualgenerators.registry.ModDataComponents;
import dev.symo.actualgenerators.world.AreaMachineBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.util.FastColor;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * The outline of the box a world machine works in, and of the one between the corners of the Config Card in
 * the player's hand: faint through walls and full where it is seen. A card with one corner shows the box to the
 * block the player looks at, red where it would be too big.
 *
 * <p>Cost: nothing while no eye is on and no such card is held; twelve edges twice for each box that is shown.
 */
@EventBusSubscriber(modid = ActualGenerators.MODID, value = Dist.CLIENT)
public final class AreaPreviewRenderer {
    private static final int BLUE = 0x70B8FF;
    private static final int RED = 0xFF4040;
    /** Off the faces of the blocks on the box's edge, so the line does not flicker in them. */
    private static final double CLEAR = 0.01;

    private record Shown(BoundingBox box, int colour) {
    }

    private AreaPreviewRenderer() {
    }

    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        AreaPreview.clear();
    }

    /** The lines themselves, which a wall hides. */
    static void before(RenderLevelStageEvent event) {
        draw(event, RenderType.lines(), 1.0F);
    }

    /** Faint, through walls. */
    static void throughWalls(RenderLevelStageEvent event) {
        draw(event, ModRenderTypes.LINES_SEE_THROUGH, 0.3F);
    }

    private static void draw(RenderLevelStageEvent event, RenderType type, float alpha) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            return;
        }
        Shown card = ofTheCard(level);
        if (card == null && AreaPreview.all().isEmpty()) {
            return;
        }
        ProfilerFiller profiler = Minecraft.getInstance().getProfiler();
        profiler.push("actualgenerators_area_preview");
        try {
            render(event, level, card, type, alpha);
        } finally {
            profiler.pop();
        }
    }

    /** The box of the card in the main hand, if it has a corner in this dimension. */
    private static @Nullable Shown ofTheCard(ClientLevel level) {
        Minecraft minecraft = Minecraft.getInstance();
        PadArea area = minecraft.player == null ? null : minecraft.player.getMainHandItem().get(ModDataComponents.PAD_AREA.get());
        if (area == null || !area.dimension().equals(level.dimension())) {
            return null;
        }
        BlockPos to = area.second().orElse(area.first());
        if (area.second().isEmpty() && minecraft.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK
                && !(level.getBlockState(hit.getBlockPos()).getBlock() instanceof LogicPadBlock)) {
            to = hit.getBlockPos();
        }
        return new Shown(area.boxTo(to), area.blocksTo(to) > PadArea.mostBlocks() ? RED : BLUE);
    }

    private static void render(RenderLevelStageEvent event, ClientLevel level, @Nullable Shown card, RenderType type, float alpha) {
        // A chunk out of sight keeps its box for when the player comes back; a machine that is gone does not.
        AreaPreview.all().keySet().removeIf(pos -> level.isLoaded(pos) && !stands(level, pos));
        List<Shown> shown = new ArrayList<>();
        AreaPreview.all().values().forEach(box -> shown.add(new Shown(box, BLUE)));
        if (card != null) {
            shown.add(card);
        }
        if (shown.isEmpty()) {
            return;
        }
        Vec3 camera = event.getCamera().getPosition();
        PoseStack pose = event.getPoseStack();
        pose.pushPose();
        pose.translate(-camera.x, -camera.y, -camera.z);
        MultiBufferSource.BufferSource buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        for (Shown each : shown) {
            LevelRenderer.renderLineBox(pose, buffers.getBuffer(type), AABB.of(each.box()).inflate(CLEAR),
                    FastColor.ARGB32.red(each.colour()) / 255.0F, FastColor.ARGB32.green(each.colour()) / 255.0F,
                    FastColor.ARGB32.blue(each.colour()) / 255.0F, alpha);
        }
        buffers.endBatch(type);
        pose.popPose();
    }

    private static boolean stands(ClientLevel level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof AreaMachineBlockEntity;
    }
}
