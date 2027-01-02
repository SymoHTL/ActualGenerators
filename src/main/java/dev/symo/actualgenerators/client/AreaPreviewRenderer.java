package dev.symo.actualgenerators.client;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.item.PadArea;
import dev.symo.actualgenerators.logistics.LogicPadBlock;
import dev.symo.actualgenerators.registry.ModDataComponents;
import dev.symo.actualgenerators.world.AreaMachineBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.util.FastColor;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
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
 * block the player looks at, red where it would be too big. While the card's window over machines is open, the ones
 * it is for, and in red the ones that are not the player's to set.
 *
 * <p>Cost: nothing while no eye is on, no such card is held and no such window is open; twelve edges twice for each box that is
 * shown, and the window shows as many as one press sets up (256 as the config comes).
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
        if (card == null && AreaPreview.all().isEmpty() && !(Minecraft.getInstance().screen instanceof MachineCardScreen)) {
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

    /** The corners on the card in the main hand, if they are in this dimension. */
    static @Nullable PadArea areaInHand(ClientLevel level) {
        Minecraft minecraft = Minecraft.getInstance();
        PadArea area = minecraft.player == null ? null : minecraft.player.getMainHandItem().get(ModDataComponents.PAD_AREA.get());
        return area == null || !area.dimension().equals(level.dimension()) ? null : area;
    }

    /** The block a click now would make the last corner; null where it would make none. */
    static @Nullable BlockPos aimedAt(ClientLevel level) {
        return Minecraft.getInstance().hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK
                && !(level.getBlockState(hit.getBlockPos()).getBlock() instanceof LogicPadBlock) ? hit.getBlockPos() : null;
    }

    /** The box of the card in the main hand, if it has a corner in this dimension. */
    private static @Nullable Shown ofTheCard(ClientLevel level) {
        PadArea area = areaInHand(level);
        if (area == null) {
            return null;
        }
        BlockPos aimed = area.second().isPresent() ? null : aimedAt(level);
        BlockPos to = aimed != null ? aimed : area.second().orElse(area.first());
        return new Shown(area.boxTo(to), area.blocksTo(to) > PadArea.mostBlocks() ? RED : BLUE);
    }

    /** The room a machine takes: one block, or two where it has an upper half. */
    private static BoundingBox machineAt(ClientLevel level, BlockPos pos) {
        boolean two = level.getBlockState(pos).hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF);
        return BoundingBox.fromCorners(pos, two ? pos.above() : pos);
    }

    private static void render(RenderLevelStageEvent event, ClientLevel level, @Nullable Shown card, RenderType type, float alpha) {
        // A machine out of sight is drawn again when the player comes back; one that is gone is not.
        AreaPreview.all().removeIf(pos -> level.isLoaded(pos) && !(level.getBlockEntity(pos) instanceof AreaMachineBlockEntity));
        List<Shown> shown = new ArrayList<>();
        for (BlockPos pos : AreaPreview.all()) {
            if (level.getBlockEntity(pos) instanceof AreaMachineBlockEntity machine) {
                shown.add(new Shown(machine.area().around(pos), BLUE));
            }
        }
        if (card != null) {
            shown.add(card);
        }
        if (Minecraft.getInstance().screen instanceof MachineCardScreen window) {
            window.chosen().forEach(pos -> shown.add(new Shown(machineAt(level, pos), BLUE)));
            window.leftOut().forEach(pos -> shown.add(new Shown(machineAt(level, pos), RED)));
        }
        if (shown.isEmpty()) {
            return;
        }
        Vec3 camera = event.getCamera().getPosition();
        PoseStack pose = event.getPoseStack();
        MultiBufferSource.BufferSource buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        for (Shown each : shown) {
            FromTheEye.edges(pose, buffers.getBuffer(type), AABB.of(each.box()).inflate(CLEAR), camera,
                    FastColor.ARGB32.red(each.colour()) / 255.0F, FastColor.ARGB32.green(each.colour()) / 255.0F,
                    FastColor.ARGB32.blue(each.colour()) / 255.0F, alpha);
        }
        buffers.endBatch(type);
    }
}
