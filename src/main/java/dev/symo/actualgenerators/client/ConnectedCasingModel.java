package dev.symo.actualgenerators.client;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.machine.multiblock.HatchBlockEntity;
import dev.symo.actualgenerators.machine.multiblock.MultiblockCasingBlock;
import dev.symo.actualgenerators.machine.multiblock.FaceQuads;
import dev.symo.actualgenerators.machine.multiblock.ShellFace;
import dev.symo.actualgenerators.machine.multiblock.ShellPattern;
import dev.symo.actualgenerators.storage.FluxRackBlockEntity;
import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.BlockElementFace;
import net.minecraft.client.renderer.block.model.BlockFaceUV;
import net.minecraft.client.renderer.block.model.FaceBakery;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.block.model.ItemTransforms;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.BlockModelRotation;
import net.minecraft.client.resources.model.Material;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ModelState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.ChunkRenderTypeSet;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.IDynamicBakedModel;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;
import net.neoforged.neoforge.client.model.geometry.IGeometryBakingContext;
import net.neoforged.neoforge.client.model.geometry.IGeometryLoader;
import net.neoforged.neoforge.client.model.geometry.IUnbakedGeometry;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReferenceArray;
import java.util.function.Function;
import java.util.stream.Stream;

/**
 * A formed shell block that joins up with the formed shell blocks round it, so a standing
 * structure reads as one machine rather than a heap of identical cubes.
 *
 * <p>Every face is nine parts: a rim two pixels wide along each edge, four corners, and the
 * middle, drawn with the fewest quads that give the same picture ({@link FaceQuads}). The middle is
 * the block's own {@code frame} texture, so a casing keeps its own face. Where the wall goes on over an edge, that edge's rim and corners are
 * drawn from the {@code panel} texture, the plain plate that runs on into the next block; where it
 * ends, from the frame, the block's own rim. A block with nothing formed round it is therefore drawn
 * exactly as its frame texture, and a rim runs past a joined block's edge in a straight line, without
 * the corner it has where it ends. Where a wall goes on, an inside corner included, and which piece of
 * which picture lies where is {@link ShellFace}'s, where a gametest can read it. Which neighbours are
 * joined is read off the blocks round it when the chunk is built ({@link Baked#getModelData}),
 * the way connected-texture mods do it, so there is no block state to carry and no block entity
 * to ask.
 *
 * <p>{@code variants} names a handful of tiles the middle is drawn from instead of the frame, one
 * picked per block by a hash of its position ({@link ShellPattern#middleFor}), each for about as
 * many blocks in a hundred as {@code shares} gives it, the plain panel's share first; so a wall
 * is a wall and not a grid of one motif: connected-texture mods' random tiles, without the
 * resource pack. A block whose frame is its panel and that stands in no other surface (a coil, a
 * plate: no rim of its own) draws each face as its middle tile whatever stands round it; a detail
 * tile is its panel outside the middle, so the two are the same picture.
 *
 * <p>While the machine it belongs to works ({@link WorkGlow#isLit}), and only then, every block is drawn with what
 * shines of its textures over them, at full light.
 *
 * <p>{@code hot} is for the heating coils, all of which glow then, and for the Storage Rings round a store: a coil draws its four
 * sides from one of four tiles, {@code hot} where the run goes on past both edges of
 * the face, {@code hot_right_end} where it stops at the right edge, {@code hot_left_end} at the
 * left, {@code hot_alone} at both. A run goes on past an edge where the block there is the same
 * coil glowing, or is no formed shell block at all (the course turns the structure's corner, and
 * the glow goes round it onto the same block's next face).
 *
 * <p>Three more things a model may say. {@code front} names a face that is the block's face
 * rather than a casing's: it is built the same way from the {@code front} texture, so a
 * controller keeps its front and joins the wall with everything else. {@code top} puts one
 * texture across the top and the bottom, laid by {@code top_map}: {@code nw}, {@code ne},
 * {@code se} or {@code sw} say which corner of the block the texture's top-left corner lands
 * on, {@code swap} runs its rows the other way; the texture is laid from the block's own
 * corners, so a ring on the tap's plate bends round the plate's centre from above and from
 * below alike. That is for a piece that is laid. Any other block whose ends are not its sides says
 * {@code end_panel} and {@code end_frame}: the plate its top and bottom run on with into the next
 * block's, and the same with the rim where they end; and a hatch's {@code panel_<name>_end} is
 * that plate of a wall it stands in. A hatch's faces are that wall's plain plate with its {@code door} on
 * it, a texture with nothing round the door. And on a hatch, every face wears a marker for what it lets through, read off the
 * hatch's faces: input, output, the two split along the diagonal, or only the corners of the frame on a face that is
 * left to others.
 *
 * <p>{@code see_through} is for a block with holes, the Drilling Rig's girders: it is drawn on the
 * cutout layer, and every face from behind as well, so that through the near side of a leg one
 * sees its far side and not the sky.
 *
 * <p>{@code own_surface} is for a block that joins its own kind and nothing else: the two glasses,
 * the Flux Rack, the Crate. Past an edge where anything else stands it wears its own rim, so a
 * window let into a casing wall is framed, and a loose one joins nothing.
 *
 * <p>{@code cells} is the Flux Rack's: the middle of every face is four cells, each drawn from
 * the same quarter of {@code cell_0} (empty) to {@code cell_5} by the crystal in it, read off the
 * rack when the chunk is built ({@link FluxRackBlockEntity#look}) and off the stack for the item.
 *
 * <p>A block that stands in more than one kind of wall -- a hatch, which goes into a casing box
 * and into the array's deck alike -- names the {@code wall} its {@code panel} and {@code frame}
 * are of and the other surfaces it {@code joins} ({@link MultiblockCasingBlock#surface()}): for
 * each, a {@code panel_<name>} texture, the plate that wall runs on with, and a
 * {@code frame_<name>}, the rim it has where it ends. Which wall it is let into is read off the
 * blocks round it ({@link ShellPattern#wallOf}), and it is rimmed as a block of that wall is on
 * every side: a hatch in the deck runs on in decking and ends in the deck's rim. Every hatch and
 * every multiblock controller has full connected textures with its machine.
 *
 * <p>Model JSON: {@code {"loader": "actualgenerators:connected_casing", "textures": {"panel":
 * ..., "frame": ..., "particle": ..., "top": ..., "end_panel": ..., "end_frame": ..., "front": ...,
 * "variant_1": ..., "panel_polymer_decking": ..., "frame_polymer_decking": ..., "door": ..., "hot": ...}, "top_map": "nw", "front": "north",
 * "variants": 4, "shares": [55, 17, 12, 10, 6], "hot": true, "see_through": true, "own_surface": true,
 * "cells": true, "wall": "machine_casing", "joins": ["polymer_decking"]}}, written by datagen; shares that are not one a tile, each above nought, adding up to a hundred, are
 * refused ({@link ShellPattern#shares}).
 */
public final class ConnectedCasingModel implements IUnbakedGeometry<ConnectedCasingModel> {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID, "connected_casing");
    public static final IGeometryLoader<ConnectedCasingModel> LOADER = ConnectedCasingModel::read;

    /** How each face lies in the walls round it, as {@link ShellFace#ways} says it. */
    private static final ModelProperty<Long> JOINED = new ModelProperty<>();
    /** The wall a block with {@code joins} is let into, by its place among them ({@link ShellPattern#wallOf}). */
    private static final ModelProperty<Integer> WALL = new ModelProperty<>();
    /** The markers of a hatch's faces, as {@link HatchBlockEntity#markers} says them. */
    private static final ModelProperty<Integer> MARKERS = new ModelProperty<>();
    /** Which middle tile this block wears, from its position. */
    private static final ModelProperty<Integer> MIDDLE = new ModelProperty<>();
    /** What is in a rack's cells, as {@link FluxRackBlockEntity#look} says it; absent for every other block. */
    private static final ModelProperty<Integer> CELLS = new ModelProperty<>();
    /** A hot coil's tiles by which of a face's edges the run goes on past: neither, u-min, u-max, both. */
    private static final String[] HOT_TILES = {"hot_alone", "hot_right_end", "hot_left_end", "hot"};
    private static final float RIM = ShellFace.RIM;
    /**
     * The widest tile whose pixels are compared: with a resource pack's bigger ones a face is one quad
     * only where it is one and the same tile, and nine at most, or two more a corner cut off.
     */
    private static final int COMPARED = 64;
    /**
     * The pixels of each tile and what shines over them, read once for all the models it is on. Copied, and read while the
     * models are baked: a resource reload closes the pictures, and a chunk of the world before it may
     * still be being built then.
     */
    private static final Map<SpriteContents, long[]> PIXELS = Collections.synchronizedMap(new WeakHashMap<>());
    private static final Material[] MARKER_MATERIALS = {
            null,
            marker("input"),
            marker("output"),
            marker("both"),
            marker("input_open"),
            marker("output_open"),
    };

    private static Material marker(String mode) {
        return new Material(TextureAtlas.LOCATION_BLOCKS,
                ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID, "block/hatch_marker_" + mode));
    }

    /** How the top texture is laid from the block's corners. */
    enum TopMap {
        NW, NE, SE, SW, SWAP;

        /** Texture coordinates, 0 to 1, for a point of the top face at ({@code x}, {@code z}) in the block. */
        float[] map(float x, float z) {
            return switch (this) {
                case NW -> new float[]{x, z};
                case NE -> new float[]{1 - x, z};
                case SE -> new float[]{1 - x, 1 - z};
                case SW -> new float[]{x, 1 - z};
                case SWAP -> new float[]{z, x};
            };
        }
    }

    private final @Nullable TopMap topMap;
    private final @Nullable Direction front;
    /** Of a hundred blocks, how many wear the plain panel and then each detail tile; empty for none. */
    private final int[] shares;
    private final boolean hot;
    /** The walls a hatch goes into, by name: the one its own panel and frame are of, then those it {@code joins}. Empty for any other block. */
    private final List<String> walls;
    /** Detail tiles on the lowest of the block's courses only ({@link ShellPattern#middleFor(net.minecraft.world.level.BlockGetter, BlockPos, BlockState, int[], boolean)}). */
    private final boolean lowestCourseOnly;
    private final boolean seeThrough;
    private final boolean ownSurface;
    private final boolean cells;

    private ConnectedCasingModel(@Nullable TopMap topMap, @Nullable Direction front, int[] shares, boolean hot, List<String> walls,
                                 boolean lowestCourseOnly, boolean seeThrough, boolean ownSurface, boolean cells) {
        this.topMap = topMap;
        this.front = front;
        this.shares = shares;
        this.hot = hot;
        this.walls = walls;
        this.lowestCourseOnly = lowestCourseOnly;
        this.seeThrough = seeThrough;
        this.ownSurface = ownSurface;
        this.cells = cells;
    }

    private static ConnectedCasingModel read(JsonObject json, JsonDeserializationContext context) {
        TopMap topMap = json.has("top_map") ? TopMap.valueOf(GsonHelper.getAsString(json, "top_map").toUpperCase(Locale.ROOT)) : null;
        Direction front = json.has("front") ? Direction.byName(GsonHelper.getAsString(json, "front")) : null;
        List<String> walls = new ArrayList<>();
        if (json.has("joins")) {
            walls.add(GsonHelper.getAsString(json, "wall"));
            for (var name : GsonHelper.getAsJsonArray(json, "joins")) {
                walls.add(name.getAsString());
            }
        }
        return new ConnectedCasingModel(topMap, front, ShellPattern.shares(json), GsonHelper.getAsBoolean(json, "hot", false),
                List.copyOf(walls), GsonHelper.getAsBoolean(json, "lowest_course_only", false),
                GsonHelper.getAsBoolean(json, "see_through", false), GsonHelper.getAsBoolean(json, "own_surface", false),
                GsonHelper.getAsBoolean(json, "cells", false));
    }

    @Override
    public BakedModel bake(IGeometryBakingContext context,
                           ModelBaker baker,
                           Function<Material, TextureAtlasSprite> sprites,
                           ModelState state,
                           ItemOverrides overrides) {
        TextureAtlasSprite frame = sprites.apply(context.getMaterial("frame"));
        // The plain panel first, then the plate of each surface this block may stand in; and their rims.
        TextureAtlasSprite[] panels = new TextureAtlasSprite[Math.max(walls.size(), 1)];
        TextureAtlasSprite[] frames = new TextureAtlasSprite[panels.length];
        panels[0] = sprites.apply(context.getMaterial("panel"));
        frames[0] = frame;
        for (int i = 1; i < panels.length; i++) {
            panels[i] = sprites.apply(context.getMaterial("panel_" + walls.get(i)));
            frames[i] = sprites.apply(context.getMaterial("frame_" + walls.get(i)));
        }
        // The same for the top and the bottom: another plate where a surface has one for its ends.
        TextureAtlasSprite endFrame = context.hasMaterial("end_frame") ? sprites.apply(context.getMaterial("end_frame")) : null;
        TextureAtlasSprite[] endPanels = panels.clone();
        if (context.hasMaterial("end_panel")) {
            endPanels[0] = sprites.apply(context.getMaterial("end_panel"));
        }
        TextureAtlasSprite[] endFrames = frames.clone();
        if (endFrame != null) {
            endFrames[0] = endFrame;
        }
        for (int i = 1; i < panels.length; i++) {
            String end = walls.get(i) + "_end";
            if (context.hasMaterial("panel_" + end)) {
                endPanels[i] = sprites.apply(context.getMaterial("panel_" + end));
                endFrames[i] = sprites.apply(context.getMaterial("frame_" + end));
            }
        }
        TextureAtlasSprite top = context.hasMaterial("top") ? sprites.apply(context.getMaterial("top")) : null;
        TextureAtlasSprite frontSprite = front != null && context.hasMaterial("front") ? sprites.apply(context.getMaterial("front")) : null;
        TextureAtlasSprite[] markers = new TextureAtlasSprite[MARKER_MATERIALS.length];
        for (int i = 1; i < MARKER_MATERIALS.length; i++) {
            markers[i] = sprites.apply(MARKER_MATERIALS[i]);
        }
        // The middle tiles: the plain panel first, then the detail tiles.
        TextureAtlasSprite[] middles = new TextureAtlasSprite[shares.length];
        if (shares.length > 0) {
            middles[0] = panels[0];
            for (int i = 1; i < shares.length; i++) {
                middles[i] = sprites.apply(context.getMaterial("variant_" + i));
            }
        }
        TextureAtlasSprite[] hotTiles = new TextureAtlasSprite[hot ? HOT_TILES.length : 0];
        for (int i = 0; i < hotTiles.length; i++) {
            hotTiles[i] = sprites.apply(context.getMaterial(HOT_TILES[i]));
        }
        TextureAtlasSprite door = context.hasMaterial("door") ? sprites.apply(context.getMaterial("door")) : null;
        TextureAtlasSprite[] contents = new TextureAtlasSprite[cells ? FluxRackBlockEntity.CONTENTS : 0];
        for (int i = 0; i < contents.length; i++) {
            contents[i] = sprites.apply(context.getMaterial("cell_" + i));
        }
        // No rim of its own and none of another surface: a face is one picture, drawn as one quad.
        boolean seamless = walls.isEmpty() && frontSprite == null && !cells
                && frame.contents().name().equals(panels[0].contents().name());
        // What shines of every texture the block may wear.
        Map<TextureAtlasSprite, WorkGlow> glows = new IdentityHashMap<>();
        Stream.of(panels, frames, endPanels, endFrames, middles, hotTiles, contents, new TextureAtlasSprite[]{frame, top, frontSprite, door})
                .flatMap(Arrays::stream).filter(Objects::nonNull).distinct().forEach(sprite -> {
                    WorkGlow glow = WorkGlow.of(sprite, sprites);
                    if (glow != null) {
                        glows.put(sprite, glow);
                    }
                });
        return new Baked(frame, sprites.apply(context.getMaterial("particle")), glows, panels, frames, endFrame != null, endPanels, endFrames,
                walls, middles, shares, hotTiles, door, seamless, top,
                topMap == null ? TopMap.NW : topMap, frontSprite == null ? null : front, frontSprite, markers,
                context.useAmbientOcclusion(), lowestCourseOnly, seeThrough, ownSurface, contents, context.getTransforms());
    }

    static final class Baked implements IDynamicBakedModel {
        private static final ChunkRenderTypeSet SOLID = ChunkRenderTypeSet.of(RenderType.solid());
        private static final ChunkRenderTypeSet CUTOUT = ChunkRenderTypeSet.of(RenderType.cutout());
        private static final ChunkRenderTypeSet SOLID_AND_CUTOUT = ChunkRenderTypeSet.of(RenderType.solid(), RenderType.cutout());

        private final TextureAtlasSprite frame;
        private final TextureAtlasSprite particle;
        /** What shines of each texture of the block; the textures nothing shines of are not in it. */
        private final Map<TextureAtlasSprite, WorkGlow> glows;
        private final boolean ambientOcclusion;
        /** How many middle tiles there are to pick from; zero when the middle is the block's own. */
        private final int middles;
        private final int[] shares;
        /** Whether a face is one quad of its middle tile, there being no rim to draw. */
        private final boolean seamless;
        private final List<String> walls;
        /** How many ways a face can be laid by its edges: one for a face with no rim. */
        private final int combos;
        /**
         * Per wall a hatch is let into (one for any other block), per middle tile, per face and per
         * way its edges can be, the quads: laid the first time a chunk asks and kept, a wall's
         * whole table too. A hatch may stand in five kinds of wall; a world shows a handful of the
         * ways its faces can be, and laying them all at load kept lists for every one of
         * thirty-seven hatches.
         */
        private final AtomicReferenceArray<AtomicReferenceArray<Face>> quads;
        /** What each entry of {@link #quads} is laid from: the sprites, and the quads they share. */
        private final TextureAtlasSprite[] panels;
        /** The rim each wall has where the structure ends, the block's own first. */
        private final TextureAtlasSprite[] frames;
        /** Whether the block's own top and bottom are not its sides; and every wall's plates and rims there. */
        private final boolean ownEnds;
        private final TextureAtlasSprite[] endPanels;
        private final TextureAtlasSprite[] endFrames;
        private final TextureAtlasSprite[] middleTiles;
        private final @Nullable TextureAtlasSprite top;
        private final TopMap topMap;
        private final @Nullable Direction front;
        private final @Nullable TextureAtlasSprite frontSprite;
        /** What a hatch has on the plate of its wall, with nothing round it. */
        private final @Nullable TextureAtlasSprite door;
        /** Each of those sprites with its pixels, for {@link FaceQuads} to compare. */
        private final Map<TextureAtlasSprite, FaceQuads.Tile<TextureAtlasSprite>> tiles = new IdentityHashMap<>();
        /** The quads the faces are made of, each baked once however many ways of laying a face it is in. */
        private final Map<Cut, BakedQuad> cuts = new ConcurrentHashMap<>();
        private final boolean seeThrough;
        private final boolean ownSurface;
        /** Per face and per marker, its quad; empty where there is nothing to mark. */
        private final List<List<BakedQuad>> markerQuads = new ArrayList<>(Direction.values().length * MARKER_MATERIALS.length);
        /** Per horizontal face (by its 2D value) and per hot tile, a coil's face at work; empty for every other block. */
        private final List<Face> hotFaces = new ArrayList<>();
        private final boolean lowestCourseOnly;
        /** Per face, quarter and what is in it, the quad of a rack's cell; empty for a block without cells. */
        private final List<BakedQuad> cellQuads = new ArrayList<>();
        /** What shines of each of {@link #cellQuads}, always: a crystal shines in a rack that stands, and its texture there says so. */
        private final List<List<BakedQuad>> cellGlows = new ArrayList<>();
        /** A rack as an item by what is in its cells: made on the first look at one and kept. */
        private final Map<Integer, BakedModel> asItems = new ConcurrentHashMap<>();
        private final ItemTransforms transforms;
        private final ItemOverrides overrides;

        Baked(TextureAtlasSprite frame, TextureAtlasSprite particle, Map<TextureAtlasSprite, WorkGlow> glows, TextureAtlasSprite[] panels, TextureAtlasSprite[] frames, boolean ownEnds,
              TextureAtlasSprite[] endPanels, TextureAtlasSprite[] endFrames, List<String> walls,
              TextureAtlasSprite[] middleTiles, int[] shares,
              TextureAtlasSprite[] hotTiles, @Nullable TextureAtlasSprite door, boolean seamless, @Nullable TextureAtlasSprite top, TopMap topMap,
              @Nullable Direction front, @Nullable TextureAtlasSprite frontSprite, TextureAtlasSprite[] markers,
              boolean ambientOcclusion, boolean lowestCourseOnly, boolean seeThrough, boolean ownSurface,
              TextureAtlasSprite[] contents, ItemTransforms transforms) {
            this.frame = frame;
            this.particle = particle;
            this.glows = glows;
            this.door = door;
            this.panels = panels;
            this.frames = frames;
            this.ownEnds = ownEnds;
            this.endPanels = endPanels;
            this.endFrames = endFrames;
            this.middleTiles = middleTiles;
            this.top = top;
            this.topMap = topMap;
            this.front = front;
            this.frontSprite = frontSprite;
            this.seeThrough = seeThrough;
            this.ownSurface = ownSurface;
            this.lowestCourseOnly = lowestCourseOnly;
            this.ambientOcclusion = ambientOcclusion;
            this.middles = middleTiles.length;
            this.shares = shares;
            this.seamless = seamless;
            this.walls = walls;
            this.combos = seamless && !ownEnds ? 1 : ShellFace.ways();
            this.quads = new AtomicReferenceArray<>(panels.length);
            this.transforms = transforms;
            this.overrides = contents.length == 0 ? ItemOverrides.EMPTY : new CellOverrides();
            for (TextureAtlasSprite[] some : List.of(panels, frames, endPanels, endFrames, middleTiles)) {
                for (TextureAtlasSprite sprite : some) {
                    tiles.computeIfAbsent(sprite, this::tile);
                }
            }
            tiles.computeIfAbsent(frame, this::tile);
            if (frontSprite != null) {
                tiles.computeIfAbsent(frontSprite, this::tile);
            }
            if (door != null) {
                tiles.computeIfAbsent(door, this::tile);
            }
            FaceBakery bakery = new FaceBakery();
            if (contents.length > 0) {
                for (Direction face : Direction.values()) {
                    for (int cell = 0; cell < FluxRackBlockEntity.CELLS; cell++) {
                        float u = cell % 2 == 0 ? RIM : 8.0F;
                        float v = cell / 2 == 0 ? RIM : 8.0F;
                        for (TextureAtlasSprite content : contents) {
                            BakedQuad quad = region(bakery, face, content, u, v, u + 8.0F - RIM, v + 8.0F - RIM,
                                    u, v, u + 8.0F - RIM, v + 8.0F - RIM);
                            cellQuads.add(quad);
                            cellGlows.add(shining(List.of(quad)));
                        }
                    }
                }
            }
            for (Direction face : Direction.values()) {
                for (TextureAtlasSprite marker : markers) {
                    // The marker: a see-through decal a hair outside the face, drawn on the cutout layer.
                    markerQuads.add(marker == null ? List.of() : List.of(whole(bakery, face, marker, 0.02F)));
                }
            }
            for (int side = 0; hotTiles.length > 0 && side < 4; side++) {
                for (TextureAtlasSprite tile : hotTiles) {
                    List<BakedQuad> quad = List.of(whole(bakery, Direction.from2DDataValue(side), tile, 0.0F));
                    hotFaces.add(new Face(quad, List.of(), shining(quad)));
                }
            }
        }

        /** What shines of these quads, over them, in their order. */
        private List<BakedQuad> shining(List<BakedQuad> quads) {
            return quads.stream().map(quad -> {
                WorkGlow glow = glows.get(quad.getSprite());
                return glow == null ? null : glow.over(quad);
            }).filter(Objects::nonNull).toList();
        }

        /**
         * A face of a block.
         *
         * @param base what it is drawn with; of a block with holes everything, on the cutout layer
         * @param onIt what lies on that on the cutout layer: a hatch's door
         * @param lit  the same while the machine works, with what shines; of a block with holes the base too
         */
        private record Face(List<BakedQuad> base, List<BakedQuad> onIt, List<BakedQuad> lit) {
        }

        /** The quads of a face, laid on the first ask; two threads that ask at once lay the same list. */
        private Face quads(int wall, int middle, Direction face, int combo) {
            AtomicReferenceArray<Face> inWall = quads.get(wall);
            if (inWall == null) {
                quads.compareAndSet(wall, null, new AtomicReferenceArray<>(Math.max(middles, 1) * Direction.values().length * combos));
                inWall = quads.get(wall);
            }
            int at = (middle * Direction.values().length + face.ordinal()) * combos + combo;
            Face known = inWall.get(at);
            if (known == null) {
                FaceBakery bakery = new FaceBakery();
                boolean end = face.getAxis() == Direction.Axis.Y;
                boolean ownEnd = end && ownEnds;
                boolean inFront = face == front && frontSprite != null;
                TextureAtlasSprite rim = inFront ? frontSprite : (end ? endFrames : frames)[wall];
                TextureAtlasSprite panel = (end ? endPanels : panels)[wall];
                // A controller's front stays its front whatever tiles its other faces draw from; an end wears no detail.
                TextureAtlasSprite centre = inFront ? frontSprite
                        : door != null ? panel
                        : ownEnd ? endPanels[0]
                        : middles == 0 ? frame : middleTiles[middle];
                if (top != null && end || seamless && !ownEnd) {
                    known = face(top != null && end ? laid(bakery, face, top, topMap) : List.of(whole(bakery, face, centre, 0.0F)), List.of());
                } else {
                    List<FaceQuads.Piece<TextureAtlasSprite>> pieces = FaceQuads.lay(combo, tiles.get(panel), tiles.get(rim),
                            cellQuads.isEmpty() ? tiles.get(centre) : null, seeThrough);
                    known = face(bake(bakery, face, pieces), door == null ? List.of() : bake(bakery, face, over(pieces, tiles.get(door))));
                }
                inWall.set(at, known);
            }
            return known;
        }

        private Face face(List<BakedQuad> base, List<BakedQuad> onIt) {
            List<BakedQuad> lit = new ArrayList<>(seeThrough ? base : List.of());
            lit.addAll(shining(base));
            lit.addAll(onIt);
            lit.addAll(shining(onIt));
            return seeThrough ? new Face(andFromBehind(base), onIt, andFromBehind(lit)) : new Face(base, onIt, List.copyOf(lit));
        }

        /**
         * A texture over a face laid in these pieces: cut as they are, so that each lies at the depth of the one under it to the
         * last bit. One quad over a face of several would come and go in stripes.
         */
        private static List<FaceQuads.Piece<TextureAtlasSprite>> over(List<FaceQuads.Piece<TextureAtlasSprite>> pieces, FaceQuads.Tile<TextureAtlasSprite> door) {
            return pieces.stream().filter(piece -> !FaceQuads.isEmpty(door, piece.u0(), piece.v0(), piece.u1(), piece.v1()))
                    .map(piece -> new FaceQuads.Piece<>(piece.u0(), piece.v0(), piece.u1(), piece.v1(), door,
                            piece.u0(), piece.v0(), piece.u1(), piece.v1())).toList();
        }

        /** The same quads and each of them once more with its corners the other way round, which is its back. */
        private static List<BakedQuad> andFromBehind(List<BakedQuad> fronts) {
            List<BakedQuad> both = new ArrayList<>(fronts);
            for (BakedQuad quad : fronts) {
                int[] vertices = quad.getVertices();
                int stride = vertices.length / 4;
                int[] turned = new int[vertices.length];
                for (int vertex = 0; vertex < 4; vertex++) {
                    System.arraycopy(vertices, vertex * stride, turned, (3 - vertex) * stride, stride);
                }
                both.add(new BakedQuad(turned, quad.getTintIndex(), quad.getDirection(), quad.getSprite(), quad.isShade(), quad.hasAmbientOcclusion()));
            }
            return List.copyOf(both);
        }

        /** A sprite with its pixels, where they may be compared. */
        private FaceQuads.Tile<TextureAtlasSprite> tile(TextureAtlasSprite sprite) {
            SpriteContents contents = sprite.contents();
            int size = contents.width();
            WorkGlow glow = glows.get(sprite);
            int[] shining = glow == null ? null : glow.pixels(size);
            boolean compared = size <= COMPARED && size == contents.height() && contents.getUniqueFrames().count() == 1 && (glow == null) == (shining == null);
            return new FaceQuads.Tile<>(sprite, size, compared ? PIXELS.computeIfAbsent(contents, read -> {
                int[] drawn = read.getOriginalImage().getPixelsRGBA();
                long[] pixels = new long[drawn.length];
                for (int at = 0; at < drawn.length; at++) {
                    pixels[at] = FaceQuads.pixel(drawn[at], shining == null ? 0 : shining[at]);
                }
                return pixels;
            }) : null);
        }

        private List<BakedQuad> bake(FaceBakery bakery, Direction face, List<FaceQuads.Piece<TextureAtlasSprite>> pieces) {
            List<BakedQuad> list = new ArrayList<>(pieces.size());
            for (FaceQuads.Piece<TextureAtlasSprite> piece : pieces) {
                list.add(cuts.computeIfAbsent(new Cut(face, piece), cut -> region(bakery, face, piece.tile().sprite(),
                        piece.u0(), piece.v0(), piece.u1(), piece.v1(), piece.fromU(), piece.fromV(), piece.toU(), piece.toV())));
            }
            return List.copyOf(list);
        }

        /** One quad over a part of a face, drawn with the part of {@code sprite} between the last four. */
        private static BakedQuad region(FaceBakery bakery, Direction face, TextureAtlasSprite sprite,
                                        float u0, float v0, float u1, float v1, float fromU, float fromV, float toU, float toV) {
            Vector3f[] box = box(face, u0, u1, v0, v1);
            BlockElementFace element = new BlockElementFace(face, -1, "", new BlockFaceUV(new float[]{fromU, fromV, toU, toV}, 0));
            return bakery.bakeQuad(box[0], box[1], element, sprite, face, BlockModelRotation.X0_Y0, null, true);
        }

        /** A piece on one of the six faces: the key its quad is baked under once. */
        private record Cut(Direction face, FaceQuads.Piece<TextureAtlasSprite> piece) {
        }

        /** One quad across a top or bottom face, its texture laid from the block's corners as {@code map} says. */
        private static List<BakedQuad> laid(FaceBakery bakery, Direction face, TextureAtlasSprite top, TopMap map) {
            Vector3f[] box = box(face, 0, 16, 0, 16);
            BlockElementFace element = new BlockElementFace(face, -1, "", new BlockFaceUV(new float[]{0, 0, 16, 16}, 0));
            BakedQuad quad = bakery.bakeQuad(box[0], box[1], element, top, face, BlockModelRotation.X0_Y0, null, true);
            int[] vertices = quad.getVertices().clone();
            int stride = vertices.length / 4;
            for (int vertex = 0; vertex < 4; vertex++) {
                int at = vertex * stride;
                float x = Float.intBitsToFloat(vertices[at]);
                float z = Float.intBitsToFloat(vertices[at + 2]);
                float[] uv = map.map(x, z);
                vertices[at + 4] = Float.floatToRawIntBits(top.getU(uv[0]));
                vertices[at + 5] = Float.floatToRawIntBits(top.getV(uv[1]));
            }
            return List.of(new BakedQuad(vertices, quad.getTintIndex(), quad.getDirection(), top, quad.isShade(), quad.hasAmbientOcclusion()));
        }

        /** One quad across the whole face, the whole of {@code sprite}, {@code out} sixteenths outside it. */
        private static BakedQuad whole(FaceBakery bakery, Direction face, TextureAtlasSprite sprite, float out) {
            Vector3f[] box = box(face, 0, 16, 0, 16);
            Vector3f step = face.step().mul(out);
            box[0].add(step);
            box[1].add(step);
            BlockElementFace element = new BlockElementFace(face, -1, "", new BlockFaceUV(new float[]{0, 0, 16, 16}, 0));
            return bakery.bakeQuad(box[0], box[1], element, sprite, face, BlockModelRotation.X0_Y0, null, true);
        }

        /** The flat box on this face whose default UVs are exactly this region of the texture (vanilla's uvsByFace, inverted). */
        private static Vector3f[] box(Direction face, float u0, float u1, float v0, float v1) {
            return switch (face) {
                case DOWN -> corners(u0, 0, 16 - v1, u1, 0, 16 - v0);
                case UP -> corners(u0, 16, v0, u1, 16, v1);
                case NORTH -> corners(16 - u1, 16 - v1, 0, 16 - u0, 16 - v0, 0);
                case SOUTH -> corners(u0, 16 - v1, 16, u1, 16 - v0, 16);
                case WEST -> corners(0, 16 - v1, u0, 0, 16 - v0, u1);
                case EAST -> corners(16, 16 - v1, 16 - u1, 16, 16 - v0, 16 - u0);
            };
        }

        private static Vector3f[] corners(float x0, float y0, float z0, float x1, float y1, float z1) {
            return new Vector3f[]{new Vector3f(x0, y0, z0), new Vector3f(x1, y1, z1)};
        }

        /**
         * Read once per block when its chunk section is built: what {@link ShellFace#ways} reads of
         * the blocks round it, whether its machine works, for a glowing coil the same of the up to four beside it that are
         * coils too, and for a hatch with no wall beside it the blocks one further. Nothing per frame.
         */
        @Override
        public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData data) {
            boolean lit = WorkGlow.isLit(level, pos);
            int glow = lit ? 1 : 0;
            for (Direction direction : lit && !hotFaces.isEmpty() ? Direction.Plane.HORIZONTAL : List.<Direction>of()) {
                BlockPos next = pos.relative(direction);
                BlockState beside = level.getBlockState(next);
                boolean formed = beside.hasProperty(MultiblockCasingBlock.FORMED) && beside.getValue(MultiblockCasingBlock.FORMED);
                if (!formed || beside.getBlock() == state.getBlock() && WorkGlow.isLit(level, next)) {
                    glow |= 2 << direction.get2DDataValue();
                }
            }
            int markers = level.getBlockEntity(pos) instanceof HatchBlockEntity hatch ? hatch.markers() : 0;
            if (!cellQuads.isEmpty() && level.getBlockEntity(pos) instanceof FluxRackBlockEntity rack) {
                data = data.derive().with(CELLS, rack.look()).build();
            }
            return data.derive().with(JOINED, combos == 1 ? 0L : ShellFace.ways(level, pos, state, ownSurface, !seeThrough)).with(MARKERS, markers)
                    .with(WALL, walls.isEmpty() ? 0 : ShellPattern.wallOf(level, pos, walls))
                    .with(MIDDLE, ShellPattern.middleFor(level, pos, state, shares, lowestCourseOnly))
                    .with(WorkGlow.LIT, glow).build();
        }

        @Override
        public ChunkRenderTypeSet getRenderTypes(BlockState state, RandomSource random, ModelData data) {
            if (seeThrough) {
                return CUTOUT;
            }
            Integer markers = data.get(MARKERS);
            return door == null && !isLit(data) && (markers == null || markers == 0) && !cellsShine(data.get(CELLS)) ? SOLID : SOLID_AND_CUTOUT;
        }

        private static boolean isLit(ModelData data) {
            Integer lit = data.get(WorkGlow.LIT);
            return lit != null && lit != 0;
        }

        private boolean cellsShine(@Nullable Integer look) {
            for (int cell = 0; look != null && !cellGlows.isEmpty() && cell < FluxRackBlockEntity.CELLS; cell++) {
                if (!cellGlows.get(cell * FluxRackBlockEntity.CONTENTS + FluxRackBlockEntity.content(look, cell)).isEmpty()) {
                    return true;
                }
            }
            return false;
        }

        @Override
        public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource random,
                                        ModelData data, @Nullable RenderType type) {
            if (side == null) {
                return List.of();
            }
            Face face = face(data, side);
            boolean lit = isLit(data);
            if (seeThrough) {
                return lit && type != null ? face.lit : face.base;
            }
            if (type != RenderType.cutout()) {
                return cellQuads.isEmpty() ? face.base : withCells(face.base, side, data.get(CELLS));
            }
            List<BakedQuad> all = new ArrayList<>(lit ? face.lit : face.onIt);
            for (int cell = 0; !cellGlows.isEmpty() && cell < FluxRackBlockEntity.CELLS; cell++) {
                all.addAll(cellGlows.get(cellAt(side, cell, data.get(CELLS))));
            }
            Integer markers = data.get(MARKERS);
            all.addAll(markerQuads.get(side.ordinal() * MARKER_MATERIALS.length + (markers == null ? 0 : HatchBlockEntity.marker(markers, side))));
            return all;
        }

        private Face face(ModelData data, Direction side) {
            if (!hotFaces.isEmpty() && isLit(data) && side.getAxis().isHorizontal()) {
                int glow = data.get(WorkGlow.LIT);
                int tile = (glow >> (1 + ShellFace.edge(side, 0).get2DDataValue()) & 1)
                        | (glow >> (1 + ShellFace.edge(side, 1).get2DDataValue()) & 1) << 1;
                return hotFaces.get(side.get2DDataValue() * HOT_TILES.length + tile);
            }
            Long joined = data.get(JOINED);
            Integer middle = data.get(MIDDLE);
            int tile = middle == null || middles == 0 ? 0 : Math.min(middle, middles - 1);
            Integer wall = data.get(WALL);
            return quads(wall == null ? 0 : wall, tile, side, combos == 1 || seamless && side.getAxis().isHorizontal() || joined == null ? 0 : ShellFace.way(joined, side));
        }

        /** The rim of a rack's face and the four cells in it. */
        private List<BakedQuad> withCells(List<BakedQuad> rim, Direction face, @Nullable Integer look) {
            List<BakedQuad> all = new ArrayList<>(rim);
            for (int cell = 0; cell < FluxRackBlockEntity.CELLS; cell++) {
                all.add(cellQuads.get(cellAt(face, cell, look)));
            }
            return all;
        }

        /** Where a cell of a face, with what this look says is in it, stands in {@link #cellQuads}. */
        private static int cellAt(Direction face, int cell, @Nullable Integer look) {
            return (face.ordinal() * FluxRackBlockEntity.CELLS + cell) * FluxRackBlockEntity.CONTENTS + (look == null ? 0 : FluxRackBlockEntity.content(look, cell));
        }

        @Override
        public boolean useAmbientOcclusion() {
            return ambientOcclusion;
        }

        @Override
        public boolean isGui3d() {
            return true;
        }

        @Override
        public boolean usesBlockLight() {
            return true;
        }

        @Override
        public boolean isCustomRenderer() {
            return false;
        }

        @Override
        public TextureAtlasSprite getParticleIcon() {
            return particle;
        }

        @Override
        public ItemOverrides getOverrides() {
            return overrides;
        }

        @Override
        public ItemTransforms getTransforms() {
            return transforms;
        }

        /** A rack in the hand shows the crystals the stack carries. */
        private final class CellOverrides extends ItemOverrides {
            @Override
            public BakedModel resolve(BakedModel model, ItemStack stack, @Nullable ClientLevel level, @Nullable LivingEntity entity, int seed) {
                int look = FluxRackBlockEntity.lookOf(stack);
                return look == 0 ? model : asItems.computeIfAbsent(look, cells -> new CellsShown(Baked.this, cells));
            }
        }
    }

    /** A rack's model with fixed cells: what an item is drawn with, having no block to read them off. */
    private static final class CellsShown extends BakedModelWrapper<Baked> {
        private final ModelData data;

        CellsShown(Baked rack, int look) {
            super(rack);
            this.data = ModelData.builder().with(CELLS, look).build();
        }

        @Override
        public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource random) {
            return originalModel.getQuads(state, side, random, data, null);
        }

        @Override
        public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource random,
                                        ModelData ignored, @Nullable RenderType type) {
            return originalModel.getQuads(state, side, random, data, type);
        }

        @Override
        public List<BakedModel> getRenderPasses(ItemStack stack, boolean fabulous) {
            return List.of(this);
        }

        @Override
        public BakedModel applyTransform(ItemDisplayContext context, PoseStack pose, boolean leftHand) {
            super.applyTransform(context, pose, leftHand);
            return this;
        }
    }
}
