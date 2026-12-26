package dev.symo.actualgenerators.client;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity.Structure;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.storage.StratumTankBlockEntity;
import dev.symo.actualgenerators.storage.TankLayers;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The fluids of a Stratum Tank, lying in layers behind its glass.
 *
 * <p>Drawn from here and not by a block entity renderer: that one belongs to the controller in the
 * floor's edge, and is left out when the controller is behind the player.
 *
 * <p>Cost: a face is laid only where the wall in front of it is glass, a block of it at a time.
 * The largest tank is 7 blocks wide inside, which makes 4 x 49 faces and a few more where two
 * layers meet, and 49 for the top: about 250. They are worked out again when what the client
 * knows of the tank changes, at most twice a second, and once in {@link #LOOK_AGAIN} ticks for the
 * light and the glass; a frame only writes them out. A tank out of sight costs a comparison.
 */
@EventBusSubscriber(modid = ActualGenerators.MODID, value = Dist.CLIENT)
public final class StratumTankRenderer {
    private static final double DRAW_RANGE = 96;
    /** Ticks after which the light and the walls are looked at again. */
    private static final int LOOK_AGAIN = 20;
    /** Blocks between the fluid and the glass, so the two are never in one plane. */
    private static final float GAP = 0.02F;
    /** The lowest a layer stands, in blocks. */
    private static final float THINNEST = 0.125F;
    private static final Direction[] SIDES = {Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST};

    /** One face: four corners from the lower left on, seen from outside. */
    private record Face(float[] corners, float u0, float u1, float v0, float v1, int color, int light, Direction side) {
    }

    private record Drawn(int changes, Structure box, long at, List<Face> faces) {
    }

    private static final Map<BlockPos, Drawn> TANKS = new HashMap<>();
    /** The world the faces are of: another one has other tanks in the same places. */
    private static @Nullable ClientLevel drawnIn;

    private StratumTankRenderer() {
    }

    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        TANKS.clear();
        drawnIn = null;
    }

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        ClientLevel level = Minecraft.getInstance().level;
        // Before the world's own translucent blocks: water in front of a tank is drawn over it.
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES || level == null) {
            return;
        }
        ProfilerFiller profiler = level.getProfiler();
        profiler.push("actualgenerators_tanks");
        try {
            render(event, level);
        } finally {
            profiler.pop();
        }
    }

    private static void render(RenderLevelStageEvent event, ClientLevel level) {
        if (level != drawnIn) {
            TANKS.clear();
            drawnIn = level;
        }
        Vec3 camera = event.getCamera().getPosition();
        MultiBufferSource.BufferSource buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        RenderType type = Sheets.translucentCullBlockSheet();
        boolean any = false;
        for (MultiblockControllerBlockEntity controller : MultiblockControllerBlockEntity.clientControllers()) {
            if (!(controller instanceof StratumTankBlockEntity tank) || tank.getLevel() != level) {
                continue;
            }
            Structure box = tank.structure();
            if (box == null || !tank.isFormed() || tank.tank().fluids().isEmpty()) {
                TANKS.remove(tank.getBlockPos());
                continue;
            }
            AABB bounds = AABB.encapsulatingFullBlocks(box.min(), box.max());
            if (bounds.distanceToSqr(camera) > DRAW_RANGE * DRAW_RANGE || !event.getFrustum().isVisible(bounds)) {
                continue;
            }
            List<Face> faces = facesOf(level, tank, box);
            if (!faces.isEmpty()) {
                any = true;
                draw(event.getPoseStack(), buffers.getBuffer(type), camera, box.min(), faces);
            }
        }
        if (any) {
            buffers.endBatch(type);
        }
    }

    private static List<Face> facesOf(ClientLevel level, StratumTankBlockEntity tank, Structure box) {
        long now = level.getGameTime();
        Drawn drawn = TANKS.get(tank.getBlockPos());
        if (drawn == null || drawn.changes() != tank.tank().changes() || !drawn.box().equals(box)
                || now - drawn.at() >= LOOK_AGAIN || now < drawn.at()) {
            if (drawn == null) {
                // A new one is the moment to forget those that were taken down or left behind.
                TANKS.keySet().removeIf(pos -> !(level.getBlockEntity(pos) instanceof StratumTankBlockEntity));
            }
            drawn = new Drawn(tank.tank().changes(), box, now, lay(level, tank, box));
            TANKS.put(tank.getBlockPos().immutable(), drawn);
        }
        return drawn.faces();
    }

    // ------------------------------------------------------------------ the faces

    private static List<Face> lay(ClientLevel level, StratumTankBlockEntity tank, Structure box) {
        List<Face> faces = new ArrayList<>();
        List<FluidStack> fluids = tank.tank().fluids();
        float[] heights = TankLayers.heights(fluids, tank.tankCapacity(), box.sizeY() - 2, THINNEST);
        float bottom = 1;
        for (int layer = 0; layer < heights.length; layer++) {
            FluidStack fluid = fluids.get(layer);
            IClientFluidTypeExtensions look = IClientFluidTypeExtensions.of(fluid.getFluid());
            // Another mod's fluid may have no picture of its own; the atlas crashes on null.
            ResourceLocation still = look.getStillTexture(fluid);
            TextureAtlasSprite sprite = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS)
                    .apply(still == null ? MissingTextureAtlasSprite.getLocation() : still);
            int color = look.getTintColor(fluid);
            int glow = fluid.getFluidType().getLightLevel(fluid);
            float top = bottom + heights[layer];
            for (Direction side : SIDES) {
                laySide(level, faces, box, side, bottom, top, sprite, color, glow);
            }
            if (layer == heights.length - 1) {
                layTop(level, faces, box, top, sprite, color, glow);
            }
            bottom = top;
        }
        return faces;
    }

    /** One layer behind one wall, a piece for every block of glass in front of it. */
    private static void laySide(ClientLevel level, List<Face> faces, Structure box, Direction side, float bottom, float top,
                                TextureAtlasSprite sprite, int color, int glow) {
        boolean alongX = side.getAxis() == Direction.Axis.Z;
        int wide = (alongX ? box.sizeX() : box.sizeZ()) - 1;
        BlockPos.MutableBlockPos wall = new BlockPos.MutableBlockPos();
        for (int course = (int) bottom; course < top && course < box.sizeY() - 1; course++) {
            float from = Math.max(bottom, course);
            float to = Math.min(top, course + 1);
            for (int along = 1; to > from && along < wide; along++) {
                int x = alongX ? along : side == Direction.WEST ? 0 : box.sizeX() - 1;
                int z = !alongX ? along : side == Direction.NORTH ? 0 : box.sizeZ() - 1;
                wall.setWithOffset(box.min(), x, course, z);
                if (!level.getBlockState(wall).is(ModBlocks.FLUX_GLASS.get())) {
                    continue;
                }
                int light = light(level, wall.move(side.getOpposite()), glow);
                float low = along == 1 ? along + GAP : along;
                float high = along == wide - 1 ? along + 1 - GAP : along + 1;
                // The lower left corner as it is seen from outside, and the way to the right from there.
                float[] corners = switch (side) {
                    case NORTH -> corners(high, low, 1 + GAP, 1 + GAP, from, to);
                    case SOUTH -> corners(low, high, box.sizeZ() - 1 - GAP, box.sizeZ() - 1 - GAP, from, to);
                    case WEST -> corners(1 + GAP, 1 + GAP, low, high, from, to);
                    default -> corners(box.sizeX() - 1 - GAP, box.sizeX() - 1 - GAP, high, low, from, to);
                };
                faces.add(new Face(corners, sprite.getU0(), sprite.getU1(), sprite.getV(to == course + 1 ? 0 : 1 - (to - course)),
                        sprite.getV(1 - (from - course)), color, light, side));
            }
        }
    }

    private static float[] corners(float leftX, float rightX, float leftZ, float rightZ, float from, float to) {
        return new float[] {leftX, from, leftZ, rightX, from, rightZ, rightX, to, rightZ, leftX, to, leftZ};
    }

    /** The surface of the highest layer, seen from above through the upper courses of the glass. */
    private static void layTop(ClientLevel level, List<Face> faces, Structure box, float top,
                               TextureAtlasSprite sprite, int color, int glow) {
        float y = Math.min(top, box.sizeY() - 1 - GAP);
        BlockPos.MutableBlockPos inside = new BlockPos.MutableBlockPos();
        for (int x = 1; x < box.sizeX() - 1; x++) {
            for (int z = 1; z < box.sizeZ() - 1; z++) {
                int light = light(level, inside.setWithOffset(box.min(), x, Math.min((int) y, box.sizeY() - 2), z), glow);
                float west = x == 1 ? x + GAP : x;
                float east = x == box.sizeX() - 2 ? x + 1 - GAP : x + 1;
                float north = z == 1 ? z + GAP : z;
                float south = z == box.sizeZ() - 2 ? z + 1 - GAP : z + 1;
                faces.add(new Face(new float[] {west, y, south, east, y, south, east, y, north, west, y, north},
                        sprite.getU0(), sprite.getU1(), sprite.getV0(), sprite.getV1(), color, light, Direction.UP));
            }
        }
    }

    private static int light(ClientLevel level, BlockPos pos, int glow) {
        int light = LevelRenderer.getLightColor(level, pos);
        return LightTexture.pack(Math.max(glow, LightTexture.block(light)), LightTexture.sky(light));
    }

    // ------------------------------------------------------------------ a frame

    private static void draw(PoseStack pose, VertexConsumer buffer, Vec3 camera, BlockPos min, List<Face> faces) {
        pose.pushPose();
        pose.translate(min.getX() - camera.x, min.getY() - camera.y, min.getZ() - camera.z);
        PoseStack.Pose last = pose.last();
        for (Face face : faces) {
            corner(buffer, last, face, 0, face.u0(), face.v1());
            corner(buffer, last, face, 1, face.u1(), face.v1());
            corner(buffer, last, face, 2, face.u1(), face.v0());
            corner(buffer, last, face, 3, face.u0(), face.v0());
        }
        pose.popPose();
    }

    private static void corner(VertexConsumer buffer, PoseStack.Pose pose, Face face, int corner, float u, float v) {
        float[] at = face.corners();
        buffer.addVertex(pose, at[corner * 3], at[corner * 3 + 1], at[corner * 3 + 2]).setColor(face.color()).setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(face.light())
                .setNormal(pose, face.side().getStepX(), face.side().getStepY(), face.side().getStepZ());
    }
}
