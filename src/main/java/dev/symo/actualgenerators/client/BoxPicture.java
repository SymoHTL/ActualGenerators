package dev.symo.actualgenerators.client;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity.Structure;
import dev.symo.actualgenerators.machine.multiblock.MultiblockPlan;
import dev.symo.actualgenerators.menu.MachineLayout;
import dev.symo.actualgenerators.recipe.Calculator;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.ColorResolver;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.lighting.LevelLightEngine;
import net.minecraft.world.level.material.FluidState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;

/**
 * The standing box on a calculator page: every block of the plan with the model it wears once the
 * structure stands, seen from the front corner the way an item is in a slot.
 *
 * <p>The blocks are baked ONCE into a {@link VertexBuffer}, the faces between two of them left
 * out, and baked again when the calculator changes ({@link Calculator#revision}); a frame is one
 * draw call. The buffers go when the world is left and when the models are baked again.
 */
@EventBusSubscriber(modid = ActualGenerators.MODID, value = Dist.CLIENT)
public final class BoxPicture {
    /** The angles an item model of a block has in a slot. */
    private static final float PITCH = 30.0F;
    private static final float TURN = 225.0F;
    /** Over the page and the items' depth, under every tooltip. */
    private static final float DEPTH = 150.0F;
    /** How much of the picture box the structure may fill. */
    private static final double FILLS = 0.94;

    /** @param buffer null for a plan with nothing to draw */
    private record Baked(int revision, @Nullable VertexBuffer buffer) {
        void close() {
            if (buffer != null) {
                buffer.close();
            }
        }
    }

    private static final Map<Calculator, Baked> PICTURES = new IdentityHashMap<>();

    private BoxPicture() {
    }

    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        forgetAll();
    }

    /** Every picture dropped, on the render thread: the next frame that shows one bakes it anew. */
    public static void forgetAll() {
        PICTURES.values().forEach(Baked::close);
        PICTURES.clear();
    }

    static void draw(GuiGraphics graphics, Calculator calculator, MachineLayout.Box box) {
        Baked baked = PICTURES.get(calculator);
        if (baked == null || baked.revision() != calculator.revision()) {
            if (baked != null) {
                baked.close();
            }
            baked = new Baked(calculator.revision(), bake(calculator.plan(), box.width(), box.height()));
            PICTURES.put(calculator, baked);
        }
        if (baked.buffer() == null) {
            return;
        }
        // What was drawn before this goes out first: the buffer does not wait for the batch.
        graphics.flush();
        PoseStack pose = graphics.pose();
        pose.pushPose();
        pose.translate(box.x() + box.width() / 2.0F, box.y() + box.height() / 2.0F, DEPTH);
        Lighting.setupFor3DItems();
        RenderType type = Sheets.cutoutBlockSheet();
        type.setupRenderState();
        baked.buffer().bind();
        baked.buffer().drawWithShader(new org.joml.Matrix4f(RenderSystem.getModelViewMatrix()).mul(pose.last().pose()),
                RenderSystem.getProjectionMatrix(), RenderSystem.getShader());
        VertexBuffer.unbind();
        type.clearRenderState();
        pose.popPose();
    }

    /** The blocks round the origin at the size the picture has room for, turned already. */
    private static @Nullable VertexBuffer bake(MultiblockPlan plan, int width, int height) {
        Structure box = plan.box();
        Map<BlockPos, BlockState> states = new HashMap<>();
        for (BlockPos pos : BlockPos.betweenClosed(box.min(), box.max())) {
            BlockState state = plan.stateAt(box, pos);
            if (state != null && !state.isAir()) {
                states.put(pos.immutable(), state);
            }
        }
        OnPaper level = new OnPaper(states);
        double flat = (box.sizeX() + box.sizeZ()) * Math.sqrt(0.5);
        double tall = box.sizeY() * Math.cos(Math.toRadians(PITCH)) + flat * Math.sin(Math.toRadians(PITCH));
        float scale = (float) (Math.min(width / flat, height / tall) * FILLS);

        PoseStack pose = new PoseStack();
        pose.scale(scale, -scale, scale);
        pose.mulPose(Axis.XP.rotationDegrees(PITCH));
        pose.mulPose(Axis.YP.rotationDegrees(TURN));
        pose.translate(-box.sizeX() / 2.0, -box.sizeY() / 2.0, -box.sizeZ() / 2.0);

        BlockRenderDispatcher dispatcher = Minecraft.getInstance().getBlockRenderer();
        RandomSource random = RandomSource.create();
        RenderType type = Sheets.cutoutBlockSheet();
        try (ByteBufferBuilder bytes = new ByteBufferBuilder(type.bufferSize())) {
            BufferBuilder builder = new BufferBuilder(bytes, VertexFormat.Mode.QUADS, type.format());
            states.forEach((pos, state) -> {
                BakedModel model = dispatcher.getBlockModel(state);
                ModelData data = model.getModelData(level, pos, state, ModelData.EMPTY);
                long seed = state.getSeed(pos);
                random.setSeed(seed);
                pose.pushPose();
                pose.translate(pos.getX() - box.min().getX(), pos.getY() - box.min().getY(), pos.getZ() - box.min().getZ());
                for (RenderType layer : model.getRenderTypes(state, random, data)) {
                    dispatcher.getModelRenderer().tesselateWithoutAO(level, model, state, pos, pose, builder, true,
                            random, seed, OverlayTexture.NO_OVERLAY, data, layer);
                }
                pose.popPose();
            });
            MeshData mesh = builder.build();
            if (mesh == null) {
                return null;
            }
            VertexBuffer buffer = new VertexBuffer(VertexBuffer.Usage.STATIC);
            buffer.bind();
            buffer.upload(mesh);
            VertexBuffer.unbind();
            return buffer;
        }
    }

    /** The plan's blocks as a level a model can read its neighbours off: full light, no biome, nothing else. */
    private record OnPaper(Map<BlockPos, BlockState> states) implements BlockAndTintGetter {
        @Override
        public BlockState getBlockState(BlockPos pos) {
            return states.getOrDefault(pos, Blocks.AIR.defaultBlockState());
        }

        @Override
        public FluidState getFluidState(BlockPos pos) {
            return getBlockState(pos).getFluidState();
        }

        @Override
        public @Nullable BlockEntity getBlockEntity(BlockPos pos) {
            return null;
        }

        /** One for every side: the picture is lit by the lights an item in a slot is lit by. */
        @Override
        public float getShade(Direction direction, boolean shade) {
            return 1.0F;
        }

        @Override
        public LevelLightEngine getLightEngine() {
            return Minecraft.getInstance().level.getLightEngine();
        }

        @Override
        public int getBrightness(LightLayer layer, BlockPos pos) {
            return 15;
        }

        @Override
        public int getRawBrightness(BlockPos pos, int darkening) {
            return 15;
        }

        @Override
        public int getBlockTint(BlockPos pos, ColorResolver resolver) {
            return 0xFFFFFFFF;
        }

        @Override
        public int getHeight() {
            return 512;
        }

        @Override
        public int getMinBuildHeight() {
            return -256;
        }
    }
}
