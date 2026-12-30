package dev.symo.actualgenerators.client;

import dev.symo.actualgenerators.registry.ModBlocks;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockModelShaper;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.ChunkRenderTypeSet;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

/**
 * A single machine's own model, with what shines of its textures ({@link WorkGlow}) over it while it works. The blocks of a
 * structure are {@link ConnectedCasingModel}'s, which does the same for itself.
 */
final class LitModel extends BakedModelWrapper<BakedModel> {
    private static final ChunkRenderTypeSet CUTOUT = ChunkRenderTypeSet.of(RenderType.cutout());
    /** Per face, by its place, and last for what belongs to none: what shines. */
    private final List<List<BakedQuad>> shining;

    private LitModel(BakedModel model, List<List<BakedQuad>> shining) {
        super(model);
        this.shining = shining;
    }

    /** Wraps the model of every block of ours that has something to shine. */
    static void wrap(ModelEvent.ModifyBakingResult event) {
        Map<BakedModel, BakedModel> wrapped = new IdentityHashMap<>();
        Map<TextureAtlasSprite, Optional<WorkGlow>> glows = new IdentityHashMap<>();
        Function<TextureAtlasSprite, Optional<WorkGlow>> glowOf = sprite ->
                glows.computeIfAbsent(sprite, texture -> Optional.ofNullable(WorkGlow.of(texture, event.getTextureGetter())));
        for (var block : ModBlocks.BLOCKS.getEntries()) {
            for (BlockState state : block.get().getStateDefinition().getPossibleStates()) {
                event.getModels().computeIfPresent(BlockModelShaper.stateToModelLocation(state),
                        (id, model) -> model instanceof ConnectedCasingModel.Baked ? model
                                : wrapped.computeIfAbsent(model, plain -> over(plain, state, glowOf)));
            }
        }
    }

    private static BakedModel over(BakedModel model, BlockState state, Function<TextureAtlasSprite, Optional<WorkGlow>> glowOf) {
        List<List<BakedQuad>> shining = new ArrayList<>();
        for (int side = 0; side <= Direction.values().length; side++) {
            List<BakedQuad> faces = model.getQuads(state, side < Direction.values().length ? Direction.values()[side] : null,
                    RandomSource.create(0L), ModelData.EMPTY, null);
            shining.add(faces.stream().flatMap(face -> glowOf.apply(face.getSprite()).map(glow -> glow.over(face)).stream()).toList());
        }
        return shining.stream().allMatch(List::isEmpty) ? model : new LitModel(model, List.copyOf(shining));
    }

    /** Asked once per block when its chunk section is built, never per frame. */
    @Override
    public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData data) {
        ModelData own = super.getModelData(level, pos, state, data);
        return WorkGlow.isLit(level, pos) ? own.derive().with(WorkGlow.LIT, 1).build() : own;
    }

    @Override
    public ChunkRenderTypeSet getRenderTypes(BlockState state, RandomSource random, ModelData data) {
        ChunkRenderTypeSet own = super.getRenderTypes(state, random, data);
        return data.has(WorkGlow.LIT) ? ChunkRenderTypeSet.union(own, CUTOUT) : own;
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource random, ModelData data, @Nullable RenderType type) {
        if (type != RenderType.cutout() || !data.has(WorkGlow.LIT)) {
            return super.getQuads(state, side, random, data, type);
        }
        List<BakedQuad> glow = shining.get(side == null ? Direction.values().length : side.ordinal());
        // A plain model hands out its faces for whatever layer is asked: it is asked only where they are on this one.
        if (state == null || !super.getRenderTypes(state, random, data).contains(RenderType.cutout())) {
            return glow;
        }
        List<BakedQuad> all = new ArrayList<>(super.getQuads(state, side, random, data, type));
        all.addAll(glow);
        return all;
    }
}
