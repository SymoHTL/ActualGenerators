package dev.symo.actualgenerators.client;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.machine.IoMode;
import dev.symo.actualgenerators.machine.multiblock.HatchBlockEntity;
import dev.symo.actualgenerators.machine.multiblock.MultiblockCasingBlock;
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
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReferenceArray;
import java.util.function.Function;

/**
 * A formed shell block that joins up with the formed shell blocks round it, so a standing
 * structure reads as one machine rather than a heap of identical cubes.
 *
 * <p>Every face is nine parts: a rim two pixels wide along each edge, four corners, and the
 * middle, drawn with the fewest quads that give the same picture ({@link ShellFace}). The middle is always the block's own {@code frame} texture, so a hatch keeps its door
 * and a casing its own face. Where a formed shell block stands past an edge, that edge's rim and
 * corners are drawn from the {@code panel} texture, the plain plate that runs on into the next
 * block; where nothing formed stands there, from the frame, the block's own rim. A block with
 * nothing formed round it is therefore drawn exactly as its frame texture, and a rim runs past a
 * joined block's edge in a straight line, without the corner it has where it ends. Which neighbours are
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
 * <p>{@code glows} is for the heating coils: a coil {@link ShellPattern#glows} draws its four
 * sides from one of four glowing tiles, {@code glow} where the run goes on past both edges of
 * the face, {@code glow_right_end} where it stops at the right edge, {@code glow_left_end} at the
 * left, {@code glow_alone} at both. A run goes on past an edge where the block there is the same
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
 * that plate of a wall it stands in. And on a hatch, every face wears a marker for what it lets through, read off the
 * hatch's faces: input, output, or the two split along the diagonal.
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
 * "variant_1": ..., "panel_polymer_decking": ..., "frame_polymer_decking": ..., "glow": ...}, "top_map": "nw", "front": "north",
 * "variants": 4, "shares": [55, 17, 12, 10, 6], "glows": true, "see_through": true, "own_surface": true,
 * "cells": true, "wall": "machine_casing", "joins": ["polymer_decking"]}}, written by datagen; shares that are not one a tile, each above nought, adding up to a hundred, are
 * refused ({@link ShellPattern#shares}).
 */
public final class ConnectedCasingModel implements IUnbakedGeometry<ConnectedCasingModel> {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID, "connected_casing");
    public static final IGeometryLoader<ConnectedCasingModel> LOADER = ConnectedCasingModel::read;

    /** A bit per direction: whether a formed block stands there, so that the block runs on into it. */
    private static final ModelProperty<Integer> JOINED = new ModelProperty<>();
    /** The wall a block with {@code joins} is let into, by its place among them ({@link ShellPattern#wallOf}). */
    private static final ModelProperty<Integer> WALL = new ModelProperty<>();
    /** Two bits per direction: the {@link IoMode} of a hatch's face, for its marker. */
    private static final ModelProperty<Integer> MARKERS = new ModelProperty<>();
    /** Which middle tile this block wears, from its position. */
    private static final ModelProperty<Integer> MIDDLE = new ModelProperty<>();
    /**
     * A glowing coil: bit 0 that it glows, then a bit per horizontal direction (by its 2D value)
     * that the run goes on past that side; 0 for a block that does not glow.
     */
    private static final ModelProperty<Integer> GLOW = new ModelProperty<>();
    /** What is in a rack's cells, as {@link FluxRackBlockEntity#look} says it; absent for every other block. */
    private static final ModelProperty<Integer> CELLS = new ModelProperty<>();
    /** The glowing tiles by which of a face's edges the run goes on past: neither, u-min, u-max, both. */
    private static final String[] GLOW_TILES = {"glow_alone", "glow_right_end", "glow_left_end", "glow"};
    private static final float RIM = 2.0F;
    /** How many ways a face's four edges can be, each with something formed past it or not. */
    private static final int WAYS = 16;
    /**
     * The widest tile whose pixels are compared: with a resource pack's bigger ones a face is one quad
     * only where it is one and the same tile, and nine at most.
     */
    private static final int COMPARED = 64;
    /**
     * The pixels of each tile, read once for all the models it is on. Copied, and read while the
     * models are baked: a resource reload closes the pictures, and a chunk of the world before it may
     * still be being built then.
     */
    private static final Map<SpriteContents, int[]> PIXELS = Collections.synchronizedMap(new WeakHashMap<>());
    /** Per face, the neighbours past the texture's u-min, u-max, v-min and v-max edges. */
    private static final Direction[][] EDGES = new Direction[Direction.values().length][];
    private static final Material[] MARKER_MATERIALS = {
            null,
            marker("input"),
            marker("output"),
            marker("both"),
    };

    static {
        EDGES[Direction.DOWN.ordinal()] = new Direction[]{Direction.WEST, Direction.EAST, Direction.SOUTH, Direction.NORTH};
        EDGES[Direction.UP.ordinal()] = new Direction[]{Direction.WEST, Direction.EAST, Direction.NORTH, Direction.SOUTH};
        EDGES[Direction.NORTH.ordinal()] = new Direction[]{Direction.EAST, Direction.WEST, Direction.UP, Direction.DOWN};
        EDGES[Direction.SOUTH.ordinal()] = new Direction[]{Direction.WEST, Direction.EAST, Direction.UP, Direction.DOWN};
        EDGES[Direction.WEST.ordinal()] = new Direction[]{Direction.NORTH, Direction.SOUTH, Direction.UP, Direction.DOWN};
        EDGES[Direction.EAST.ordinal()] = new Direction[]{Direction.SOUTH, Direction.NORTH, Direction.UP, Direction.DOWN};
    }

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
    private final boolean glows;
    /** The walls a hatch goes into, by name: the one its own panel and frame are of, then those it {@code joins}. Empty for any other block. */
    private final List<String> walls;
    /** Detail tiles on the lowest of the block's courses only ({@link ShellPattern#middleFor(net.minecraft.world.level.BlockGetter, BlockPos, BlockState, int[], boolean)}). */
    private final boolean lowestCourseOnly;
    private final boolean seeThrough;
    private final boolean ownSurface;
    private final boolean cells;

    private ConnectedCasingModel(@Nullable TopMap topMap, @Nullable Direction front, int[] shares, boolean glows, List<String> walls,
                                 boolean lowestCourseOnly, boolean seeThrough, boolean ownSurface, boolean cells) {
        this.topMap = topMap;
        this.front = front;
        this.shares = shares;
        this.glows = glows;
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
        return new ConnectedCasingModel(topMap, front, ShellPattern.shares(json), GsonHelper.getAsBoolean(json, "glows", false),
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
        TextureAtlasSprite[] glowTiles = null;
        if (glows) {
            glowTiles = new TextureAtlasSprite[GLOW_TILES.length];
            for (int i = 0; i < GLOW_TILES.length; i++) {
                glowTiles[i] = sprites.apply(context.getMaterial(GLOW_TILES[i]));
            }
        }
        TextureAtlasSprite[] contents = new TextureAtlasSprite[cells ? FluxRackBlockEntity.CONTENTS : 0];
        for (int i = 0; i < contents.length; i++) {
            contents[i] = sprites.apply(context.getMaterial("cell_" + i));
        }
        // No rim of its own and none of another surface: a face is one picture, drawn as one quad.
        boolean seamless = walls.isEmpty() && frontSprite == null && !cells
                && frame.contents().name().equals(panels[0].contents().name());
        return new Baked(frame, panels, frames, endFrame != null, endPanels, endFrames, walls, middles, shares, glowTiles, seamless, top,
                topMap == null ? TopMap.NW : topMap, frontSprite == null ? null : front, frontSprite, markers,
                context.useAmbientOcclusion(), lowestCourseOnly, seeThrough, ownSurface, contents, context.getTransforms());
    }

    static final class Baked implements IDynamicBakedModel {
        private static final ChunkRenderTypeSet SOLID = ChunkRenderTypeSet.of(RenderType.solid());
        private static final ChunkRenderTypeSet CUTOUT = ChunkRenderTypeSet.of(RenderType.cutout());
        private static final ChunkRenderTypeSet SOLID_AND_CUTOUT = ChunkRenderTypeSet.of(RenderType.solid(), RenderType.cutout());

        private final TextureAtlasSprite frame;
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
        private final AtomicReferenceArray<AtomicReferenceArray<List<BakedQuad>>> quads;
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
        /** Each of those sprites with its pixels, for {@link ShellFace} to compare. */
        private final Map<TextureAtlasSprite, ShellFace.Tile<TextureAtlasSprite>> tiles = new IdentityHashMap<>();
        /** The quads the faces are made of, each baked once however many ways of laying a face it is in. */
        private final Map<Cut, BakedQuad> cuts = new ConcurrentHashMap<>();
        private final boolean seeThrough;
        private final boolean ownSurface;
        /** Per face and per mode, the marker quad; empty where there is nothing to mark. */
        private final List<List<BakedQuad>> markerQuads = new ArrayList<>(Direction.values().length * 4);
        /** Per horizontal face (by its 2D value) and per glowing tile, the quad; null for a block that never glows. */
        private final @Nullable List<List<BakedQuad>> glowQuads;
        private final boolean lowestCourseOnly;
        /** Per face, quarter and what is in it, the quad of a rack's cell; empty for a block without cells. */
        private final List<BakedQuad> cellQuads = new ArrayList<>();
        /** A rack as an item by what is in its cells: made on the first look at one and kept. */
        private final Map<Integer, BakedModel> asItems = new ConcurrentHashMap<>();
        private final ItemTransforms transforms;
        private final ItemOverrides overrides;

        Baked(TextureAtlasSprite frame, TextureAtlasSprite[] panels, TextureAtlasSprite[] frames, boolean ownEnds,
              TextureAtlasSprite[] endPanels, TextureAtlasSprite[] endFrames, List<String> walls,
              TextureAtlasSprite[] middleTiles, int[] shares,
              @Nullable TextureAtlasSprite[] glowTiles, boolean seamless, @Nullable TextureAtlasSprite top, TopMap topMap,
              @Nullable Direction front, @Nullable TextureAtlasSprite frontSprite, TextureAtlasSprite[] markers,
              boolean ambientOcclusion, boolean lowestCourseOnly, boolean seeThrough, boolean ownSurface,
              TextureAtlasSprite[] contents, ItemTransforms transforms) {
            this.frame = frame;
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
            this.combos = seamless && !ownEnds ? 1 : WAYS;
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
            FaceBakery bakery = new FaceBakery();
            if (contents.length > 0) {
                for (Direction face : Direction.values()) {
                    for (int cell = 0; cell < FluxRackBlockEntity.CELLS; cell++) {
                        float u = cell % 2 == 0 ? RIM : 8.0F;
                        float v = cell / 2 == 0 ? RIM : 8.0F;
                        for (TextureAtlasSprite content : contents) {
                            cellQuads.add(region(bakery, face, content, u, v, u + 8.0F - RIM, v + 8.0F - RIM,
                                    u, v, u + 8.0F - RIM, v + 8.0F - RIM));
                        }
                    }
                }
            }
            for (Direction face : Direction.values()) {
                for (int mode = 0; mode < 4; mode++) {
                    // The marker: a see-through decal a hair outside the face, drawn on the cutout layer.
                    markerQuads.add(markers[mode] == null ? List.of() : List.of(whole(bakery, face, markers[mode], 0.02F)));
                }
            }
            if (glowTiles == null) {
                glowQuads = null;
            } else {
                glowQuads = new ArrayList<>(16);
                for (int side = 0; side < 4; side++) {
                    for (TextureAtlasSprite tile : glowTiles) {
                        glowQuads.add(List.of(whole(bakery, Direction.from2DDataValue(side), tile, 0.0F)));
                    }
                }
            }
        }

        /** The quads of a face, laid on the first ask; two threads that ask at once lay the same list. */
        private List<BakedQuad> quads(int wall, int middle, Direction face, int combo) {
            AtomicReferenceArray<List<BakedQuad>> inWall = quads.get(wall);
            if (inWall == null) {
                quads.compareAndSet(wall, null, new AtomicReferenceArray<>(Math.max(middles, 1) * Direction.values().length * combos));
                inWall = quads.get(wall);
            }
            int at = (middle * Direction.values().length + face.ordinal()) * combos + combo;
            List<BakedQuad> laid = inWall.get(at);
            if (laid == null) {
                FaceBakery bakery = new FaceBakery();
                boolean end = face.getAxis() == Direction.Axis.Y;
                boolean ownEnd = end && ownEnds;
                boolean inFront = face == front && frontSprite != null;
                TextureAtlasSprite rim = inFront ? frontSprite : (end ? endFrames : frames)[wall];
                // A controller's front stays its front whatever tiles its other faces draw from; an end wears no detail.
                TextureAtlasSprite centre = inFront ? frontSprite
                        : ownEnd ? endPanels[0]
                        : middles == 0 ? frame : middleTiles[middle];
                laid = top != null && end ? laid(bakery, face, top, topMap)
                        : seamless && !ownEnd ? List.of(whole(bakery, face, centre, 0.0F))
                        : bake(bakery, face, ShellFace.lay(combo, tiles.get((end ? endPanels : panels)[wall]), tiles.get(rim),
                                cellQuads.isEmpty() ? tiles.get(centre) : null, seeThrough));
                if (seeThrough) {
                    laid = andFromBehind(laid);
                }
                inWall.set(at, laid);
            }
            return laid;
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
        private ShellFace.Tile<TextureAtlasSprite> tile(TextureAtlasSprite sprite) {
            SpriteContents contents = sprite.contents();
            int size = contents.width();
            boolean compared = size <= COMPARED && size == contents.height() && contents.getUniqueFrames().count() == 1;
            return new ShellFace.Tile<>(sprite, size, compared ? PIXELS.computeIfAbsent(contents, read -> read.getOriginalImage().getPixelsRGBA()) : null);
        }

        private List<BakedQuad> bake(FaceBakery bakery, Direction face, List<ShellFace.Piece<TextureAtlasSprite>> pieces) {
            List<BakedQuad> list = new ArrayList<>(pieces.size());
            for (ShellFace.Piece<TextureAtlasSprite> piece : pieces) {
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
        private record Cut(Direction face, ShellFace.Piece<TextureAtlasSprite> piece) {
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
         * Read once per block when its chunk section is built: the six neighbours' states, for a
         * glowing coil the hash of the up to four beside it that are coils too, and for a hatch
         * with no wall beside it the blocks one further. Nothing per frame.
         */
        @Override
        public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData data) {
            int joined = 0;
            String own = ownSurface && state.getBlock() instanceof MultiblockCasingBlock casing ? casing.surface() : null;
            boolean loose = ownSurface && !state.getValue(MultiblockCasingBlock.FORMED);
            boolean lit = glowQuads != null && ShellPattern.glows(pos);
            int glow = lit ? 1 : 0;
            for (Direction direction : Direction.values()) {
                BlockPos next = pos.relative(direction);
                BlockState beside = level.getBlockState(next);
                boolean formed = beside.hasProperty(MultiblockCasingBlock.FORMED) && beside.getValue(MultiblockCasingBlock.FORMED);
                if (formed && (!ownSurface || !loose && own != null
                        && beside.getBlock() instanceof MultiblockCasingBlock casing && own.equals(casing.surface()))) {
                    joined |= 1 << direction.ordinal();
                }
                if (lit && direction.getAxis().isHorizontal()
                        && (!formed || beside.getBlock() == state.getBlock() && ShellPattern.glows(next))) {
                    glow |= 2 << direction.get2DDataValue();
                }
            }
            int markers = 0;
            if (level.getBlockEntity(pos) instanceof HatchBlockEntity hatch) {
                for (Direction direction : Direction.values()) {
                    markers |= hatch.mode(direction).ordinal() << (direction.ordinal() * 2);
                }
            }
            if (!cellQuads.isEmpty() && level.getBlockEntity(pos) instanceof FluxRackBlockEntity rack) {
                data = data.derive().with(CELLS, rack.look()).build();
            }
            return data.derive().with(JOINED, joined).with(MARKERS, markers)
                    .with(WALL, walls.isEmpty() ? 0 : ShellPattern.wallOf(level, pos, walls))
                    .with(MIDDLE, ShellPattern.middleFor(level, pos, state, shares, lowestCourseOnly))
                    .with(GLOW, glow).build();
        }

        @Override
        public ChunkRenderTypeSet getRenderTypes(BlockState state, RandomSource random, ModelData data) {
            if (seeThrough) {
                return CUTOUT;
            }
            Integer markers = data.get(MARKERS);
            return markers == null || markers == 0 ? SOLID : SOLID_AND_CUTOUT;
        }

        @Override
        public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource random,
                                        ModelData data, @Nullable RenderType type) {
            if (side == null) {
                return List.of();
            }
            if (type == RenderType.cutout() && !seeThrough) {
                Integer markers = data.get(MARKERS);
                int mode = markers == null ? 0 : (markers >> (side.ordinal() * 2)) & 3;
                return markerQuads.get(side.ordinal() * 4 + mode);
            }
            Integer glow = data.get(GLOW);
            if (glowQuads != null && glow != null && glow != 0 && side.getAxis().isHorizontal()) {
                Direction[] edges = EDGES[side.ordinal()];
                int tile = (glow >> (1 + edges[0].get2DDataValue()) & 1) | (glow >> (1 + edges[1].get2DDataValue()) & 1) << 1;
                return glowQuads.get(side.get2DDataValue() * GLOW_TILES.length + tile);
            }
            Integer joined = data.get(JOINED);
            Integer middle = data.get(MIDDLE);
            int tile = middle == null || middles == 0 ? 0 : Math.min(middle, middles - 1);
            Integer wall = data.get(WALL);
            List<BakedQuad> face = quads(wall == null ? 0 : wall, tile, side, combo(side, joined == null ? 0 : joined));
            return cellQuads.isEmpty() ? face : withCells(face, side, data.get(CELLS));
        }

        /** The rim of a rack's face and the four cells in it. */
        private List<BakedQuad> withCells(List<BakedQuad> rim, Direction face, @Nullable Integer look) {
            List<BakedQuad> all = new ArrayList<>(rim);
            for (int cell = 0; cell < FluxRackBlockEntity.CELLS; cell++) {
                int content = look == null ? 0 : FluxRackBlockEntity.content(look, cell);
                all.add(cellQuads.get((face.ordinal() * FluxRackBlockEntity.CELLS + cell) * FluxRackBlockEntity.CONTENTS + content));
            }
            return all;
        }

        /** Which way a face's four edges are, out of the six directions' bits. */
        private int combo(Direction face, int joined) {
            if (combos == 1 || seamless && face.getAxis().isHorizontal()) {
                return 0;
            }
            Direction[] edges = EDGES[face.ordinal()];
            int index = 0;
            for (int edge = 0; edge < edges.length; edge++) {
                index |= (joined >> edges[edge].ordinal() & 1) << edge;
            }
            return index;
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
            return frame;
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
