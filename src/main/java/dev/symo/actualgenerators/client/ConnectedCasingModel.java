package dev.symo.actualgenerators.client;

import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonObject;
import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.machine.IoMode;
import dev.symo.actualgenerators.machine.multiblock.HatchBlockEntity;
import dev.symo.actualgenerators.machine.multiblock.MultiblockCasingBlock;
import dev.symo.actualgenerators.machine.multiblock.ShellPattern;
import dev.symo.actualgenerators.storage.FluxRackBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.BlockElementFace;
import net.minecraft.client.renderer.block.model.BlockFaceUV;
import net.minecraft.client.renderer.block.model.FaceBakery;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.block.model.ItemTransforms;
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
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.ChunkRenderTypeSet;
import net.neoforged.neoforge.client.model.IDynamicBakedModel;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;
import net.neoforged.neoforge.client.model.geometry.IGeometryBakingContext;
import net.neoforged.neoforge.client.model.geometry.IGeometryLoader;
import net.neoforged.neoforge.client.model.geometry.IUnbakedGeometry;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReferenceArray;
import java.util.function.Function;

/**
 * A formed shell block that joins up with the formed shell blocks round it, so a standing
 * structure reads as one machine rather than a heap of identical cubes.
 *
 * <p>Every face is nine flat quads: a rim two pixels wide along each edge, four corners, and the
 * middle. The middle is always the block's own {@code frame} texture, so a hatch keeps its door
 * and a casing its own face. Where a formed shell block stands past an edge, that edge's rim and
 * corners are drawn from the {@code panel} texture, the plain plate that runs on into the next
 * block; where nothing formed stands there, from the frame, the block's own rim. A block with
 * nothing formed round it is therefore drawn exactly as its frame texture. Which neighbours are
 * joined is read off the blocks round it when the chunk is built ({@link Baked#getModelData}),
 * the way connected-texture mods do it, so there is no block state to carry and no block entity
 * to ask.
 *
 * <p>{@code variants} names a handful of tiles the middle is drawn from instead of the frame, one
 * picked per block by a hash of its position ({@link ShellPattern#middleFor}), each for about as
 * many blocks in a hundred as {@code shares} gives it, the plain panel's share first; so a wall
 * is a wall and not a grid of one motif: connected-texture mods' random tiles, without the
 * resource pack. A block whose frame is its panel and that stands in no other surface (a coil, a
 * plate: no rim of its own) draws each face as ONE quad of its middle tile, not nine; a detail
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
 * below alike. And on a hatch, every face wears a marker for what it lets through, read off the
 * hatch's faces: input, output, or the two split along the diagonal.
 *
 * <p>{@code see_through} is for a block with holes, the Drilling Rig's girders: it is drawn on the
 * cutout layer, and every face from behind as well, so that through the near side of a leg one
 * sees its far side and not the sky.
 *
 * <p>{@code own_surface} is for a block that joins its own kind and nothing else: Flux Glass, the
 * Flux Rack, the Crate. Past an edge where anything else stands it wears its own rim, so a window
 * let into a casing wall is framed, and a loose one joins nothing.
 *
 * <p>{@code cells} is the Flux Rack's: the middle of every face is four cells, each drawn from
 * the same quarter of {@code cell_0} (empty) to {@code cell_5} by the crystal in it, read off the
 * rack when the chunk is built and off the stack for the item ({@link #cellsOf}).
 *
 * <p>A block that stands in more than one kind of wall -- a hatch, which goes into a casing box
 * and into the array's deck alike -- names the other surfaces it {@code joins}: for each, a
 * {@code panel_<name>} texture, drawn along an edge past which a formed block of THAT surface
 * stands ({@link MultiblockCasingBlock#surface()}), so a hatch let into the deck is rimmed with
 * decking and one in a casing wall with casing plate. Symo, 2026-09-09: "always make sure every
 * hatch and the multiblock controller have full connectable textures with their machines".
 *
 * <p>Model JSON: {@code {"loader": "actualgenerators:connected_casing", "textures": {"panel":
 * ..., "frame": ..., "particle": ..., "top": ..., "front": ..., "variant_1": ...,
 * "panel_polymer_decking": ..., "glow": ...}, "top_map": "nw", "front": "north", "variants": 4,
 * "shares": [55, 17, 12, 10, 6], "glows": true, "see_through": true, "own_surface": true, "cells": true,
 * "joins": ["polymer_decking"]}}, written by
 * datagen; shares that are not one a tile, each above nought, adding up to a hundred, are
 * refused ({@link ShellPattern#shares}).
 */
public final class ConnectedCasingModel implements IUnbakedGeometry<ConnectedCasingModel> {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID, "connected_casing");
    public static final IGeometryLoader<ConnectedCasingModel> LOADER = ConnectedCasingModel::read;

    /**
     * Four bits per direction: nothing formed there (0), a formed block rimmed with the plain
     * panel (1), or one of the {@code joins} surfaces (2 and up).
     */
    private static final ModelProperty<Integer> JOINED = new ModelProperty<>();
    /** Two bits per direction: the {@link IoMode} of a hatch's face, for its marker. */
    private static final ModelProperty<Integer> MARKERS = new ModelProperty<>();
    /** Which middle tile this block wears, from its position. */
    private static final ModelProperty<Integer> MIDDLE = new ModelProperty<>();
    /**
     * A glowing coil: bit 0 that it glows, then a bit per horizontal direction (by its 2D value)
     * that the run goes on past that side; 0 for a block that does not glow.
     */
    private static final ModelProperty<Integer> GLOW = new ModelProperty<>();
    /** What is in a rack's cells, {@link FluxRackBlockEntity#CELL_BITS} bits a cell; absent for every other block. */
    static final ModelProperty<Integer> CELLS = new ModelProperty<>();
    /** The glowing tiles by which of a face's edges the run goes on past: neither, u-min, u-max, both. */
    private static final String[] GLOW_TILES = {"glow_alone", "glow_right_end", "glow_left_end", "glow"};
    private static final float RIM = 2.0F;
    private static final float[] BANDS = {0.0F, RIM, 16.0F - RIM, 16.0F};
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
    /** The other surfaces this block is rimmed with when it stands in them, by name. */
    private final List<String> joins;
    /** Detail tiles on the lowest of the block's courses only ({@link ShellPattern#middleFor(net.minecraft.world.level.BlockGetter, BlockPos, BlockState, int[], boolean)}). */
    private final boolean lowestCourseOnly;
    private final boolean seeThrough;
    private final boolean ownSurface;
    private final boolean cells;

    private ConnectedCasingModel(@Nullable TopMap topMap, @Nullable Direction front, int[] shares, boolean glows, List<String> joins,
                                 boolean lowestCourseOnly, boolean seeThrough, boolean ownSurface, boolean cells) {
        this.topMap = topMap;
        this.front = front;
        this.shares = shares;
        this.glows = glows;
        this.joins = joins;
        this.lowestCourseOnly = lowestCourseOnly;
        this.seeThrough = seeThrough;
        this.ownSurface = ownSurface;
        this.cells = cells;
    }

    private static ConnectedCasingModel read(JsonObject json, JsonDeserializationContext context) {
        TopMap topMap = json.has("top_map") ? TopMap.valueOf(GsonHelper.getAsString(json, "top_map").toUpperCase(Locale.ROOT)) : null;
        Direction front = json.has("front") ? Direction.byName(GsonHelper.getAsString(json, "front")) : null;
        List<String> joins = new ArrayList<>();
        if (json.has("joins")) {
            for (var name : GsonHelper.getAsJsonArray(json, "joins")) {
                joins.add(name.getAsString());
            }
        }
        return new ConnectedCasingModel(topMap, front, ShellPattern.shares(json), GsonHelper.getAsBoolean(json, "glows", false),
                List.copyOf(joins), GsonHelper.getAsBoolean(json, "lowest_course_only", false),
                GsonHelper.getAsBoolean(json, "see_through", false),
                GsonHelper.getAsBoolean(json, "own_surface", false), GsonHelper.getAsBoolean(json, "cells", false));
    }

    @Override
    public BakedModel bake(IGeometryBakingContext context,
                           ModelBaker baker,
                           Function<Material, TextureAtlasSprite> sprites,
                           ModelState state,
                           ItemOverrides overrides) {
        TextureAtlasSprite frame = sprites.apply(context.getMaterial("frame"));
        // The plain panel first, then the plate of each surface this block may stand in.
        TextureAtlasSprite[] panels = new TextureAtlasSprite[joins.size() + 1];
        panels[0] = sprites.apply(context.getMaterial("panel"));
        for (int i = 0; i < joins.size(); i++) {
            panels[i + 1] = sprites.apply(context.getMaterial("panel_" + joins.get(i)));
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
        boolean seamless = joins.isEmpty() && frontSprite == null && !cells
                && frame.contents().name().equals(panels[0].contents().name());
        return new Baked(frame, panels, joins, middles, shares, glowTiles, seamless, top, topMap == null ? TopMap.NW : topMap,
                frontSprite == null ? null : front, frontSprite, markers, context.useAmbientOcclusion(), lowestCourseOnly, seeThrough,
                ownSurface, contents, context.getTransforms());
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
        private final List<String> joins;
        /** What an edge can be: the block's own rim, the plain panel, then each joined surface. */
        private final int base;
        /** How many ways a face's four edges can be, {@code base} to the fourth. */
        private final int combos;
        /**
         * Per middle tile, per face and per way its edges can be, the quads: laid the first time a
         * chunk asks and kept. A hatch may stand in five kinds of wall, which is 7,776 ways its
         * faces can be; a world shows a handful of them, and laying them all at load kept lists
         * for every one of thirty-seven hatches.
         */
        private final AtomicReferenceArray<List<BakedQuad>> quads;
        /** What each entry of {@link #quads} is laid from: the sprites, and the quads they share. */
        private final TextureAtlasSprite[] panels;
        private final TextureAtlasSprite[] middleTiles;
        private final @Nullable TextureAtlasSprite top;
        private final TopMap topMap;
        private final @Nullable Direction front;
        private final @Nullable TextureAtlasSprite frontSprite;
        private final Map<Cell, BakedQuad> cells = new ConcurrentHashMap<>();
        private final boolean seeThrough;
        /** Per face and per mode, the marker quad; empty where there is nothing to mark. */
        private final List<List<BakedQuad>> markerQuads = new ArrayList<>(Direction.values().length * 4);
        /** Per horizontal face (by its 2D value) and per glowing tile, the quad; null for a block that never glows. */
        private final @Nullable List<List<BakedQuad>> glowQuads;
        private final boolean lowestCourseOnly;
        private final boolean ownSurface;
        /** Per face, quarter and what is in it, the quad of a rack's cell; empty for a block without cells. */
        private final List<BakedQuad> cellQuads = new ArrayList<>();
        /** A rack as an item by what is in its cells: made on the first look at one and kept. */
        private final Map<Integer, BakedModel> asItems = new ConcurrentHashMap<>();
        private final ItemTransforms transforms;
        private final ItemOverrides overrides;

        Baked(TextureAtlasSprite frame, TextureAtlasSprite[] panels, List<String> joins, TextureAtlasSprite[] middleTiles,
              int[] shares, @Nullable TextureAtlasSprite[] glowTiles, boolean seamless,
              @Nullable TextureAtlasSprite top, TopMap topMap,
              @Nullable Direction front, @Nullable TextureAtlasSprite frontSprite,
              TextureAtlasSprite[] markers, boolean ambientOcclusion, boolean lowestCourseOnly, boolean seeThrough,
              boolean ownSurface, TextureAtlasSprite[] contents, ItemTransforms transforms) {
            this.frame = frame;
            this.panels = panels;
            this.middleTiles = middleTiles;
            this.top = top;
            this.topMap = topMap;
            this.front = front;
            this.frontSprite = frontSprite;
            this.seeThrough = seeThrough;
            this.lowestCourseOnly = lowestCourseOnly;
            this.ambientOcclusion = ambientOcclusion;
            this.middles = middleTiles.length;
            this.shares = shares;
            this.seamless = seamless;
            this.joins = joins;
            this.base = panels.length + 1;
            this.combos = seamless ? 1 : base * base * base * base;
            this.quads = new AtomicReferenceArray<>(Math.max(middles, 1) * Direction.values().length * combos);
            this.ownSurface = ownSurface;
            this.transforms = transforms;
            this.overrides = contents.length == 0 ? ItemOverrides.EMPTY : new CellOverrides();
            FaceBakery bakery = new FaceBakery();
            if (contents.length > 0) {
                for (Direction face : Direction.values()) {
                    for (int cell = 0; cell < FluxRackBlockEntity.CELLS; cell++) {
                        for (TextureAtlasSprite content : contents) {
                            float u = cell % 2 == 0 ? RIM : 8.0F;
                            float v = cell / 2 == 0 ? RIM : 8.0F;
                            cellQuads.add(region(bakery, face, content, u, v, u + 8.0F - RIM, v + 8.0F - RIM));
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
        private List<BakedQuad> quads(int middle, Direction face, int combo) {
            int at = (middle * Direction.values().length + face.ordinal()) * combos + combo;
            List<BakedQuad> laid = quads.get(at);
            if (laid == null) {
                FaceBakery bakery = new FaceBakery();
                TextureAtlasSprite own = face == front && frontSprite != null ? frontSprite : frame;
                // A controller's front stays its front whatever tiles its other faces draw from.
                TextureAtlasSprite centre = face == front && frontSprite != null ? frontSprite
                        : middles == 0 ? own : middleTiles[middle];
                laid = top != null && face.getAxis() == Direction.Axis.Y ? laid(bakery, face, top, topMap)
                        : seamless ? List.of(whole(bakery, face, centre, 0.0F))
                        : bake(bakery, cells, face, combo, base, panels, own, cellQuads.isEmpty() ? centre : null);
                if (seeThrough) {
                    laid = andFromBehind(laid);
                }
                quads.set(at, laid);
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

        /**
         * The nine quads of a face whose edges are as {@code combo} says (u-min, u-max, v-min,
         * v-max, each a digit in {@code base}): the block's own rim along an edge with nothing
         * formed past it, the plate of what stands past it otherwise, a corner taking its u edge's.
         * Eight where {@code centre} is null: the middle is a rack's cells, laid on their own.
         */
        private static List<BakedQuad> bake(FaceBakery bakery, Map<Cell, BakedQuad> cells, Direction face, int combo,
                                            int base, TextureAtlasSprite[] panels, TextureAtlasSprite own,
                                            @Nullable TextureAtlasSprite centre) {
            int[] edge = new int[4];
            for (int i = 0; i < 4; i++) {
                edge[i] = combo % base;
                combo /= base;
            }
            List<BakedQuad> list = new ArrayList<>(9);
            for (int bu = 0; bu < 3; bu++) {
                for (int bv = 0; bv < 3; bv++) {
                    int alongU = bu == 0 ? edge[0] : bu == 2 ? edge[1] : -1;
                    int alongV = bv == 0 ? edge[2] : bv == 2 ? edge[3] : -1;
                    if (alongU < 0 && alongV < 0 && centre == null) {
                        continue;
                    }
                    TextureAtlasSprite sprite = alongU == 0 || alongV == 0 ? own
                            : alongU < 0 && alongV < 0 ? centre
                            : panels[(alongU > 0 ? alongU : alongV) - 1];
                    int u = bu;
                    int v = bv;
                    list.add(cells.computeIfAbsent(new Cell(face, bu, bv, sprite), cell -> {
                        return region(bakery, face, sprite, BANDS[u], BANDS[v], BANDS[u + 1], BANDS[v + 1]);
                    }));
                }
            }
            return List.copyOf(list);
        }

        /** One quad over a part of a face, drawn with the same part of {@code sprite}. */
        private static BakedQuad region(FaceBakery bakery, Direction face, TextureAtlasSprite sprite, float u0, float v0, float u1, float v1) {
            Vector3f[] box = box(face, u0, u1, v0, v1);
            BlockElementFace element = new BlockElementFace(face, -1, "", new BlockFaceUV(new float[]{u0, v0, u1, v1}, 0));
            return bakery.bakeQuad(box[0], box[1], element, sprite, face, BlockModelRotation.X0_Y0, null, true);
        }

        /** A ninth of a face drawn with one sprite: the key its quad is baked under once. */
        private record Cell(Direction face, int u, int v, TextureAtlasSprite sprite) {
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
         * Read once per block when its chunk section is built: the six neighbours' states, and for
         * a glowing coil the hash of the up to four beside it that are coils too. Nothing per frame.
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
                if (formed) {
                    String surface = beside.getBlock() instanceof MultiblockCasingBlock casing ? casing.surface() : null;
                    int value = ownSurface ? !loose && own != null && own.equals(surface) ? 1 : 0
                            : 1 + (surface == null ? 0 : joins.indexOf(surface) + 1);
                    joined |= value << (direction.ordinal() * 4);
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
            List<BakedQuad> face = quads(tile, side, combo(side, joined == null ? 0 : joined));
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

        /** Which way a face's four edges are, out of the six directions' values. */
        private int combo(Direction face, int joined) {
            if (combos == 1) {
                return 0;
            }
            Direction[] edges = EDGES[face.ordinal()];
            int index = 0;
            for (int edge = edges.length - 1; edge >= 0; edge--) {
                index = index * base + Math.min(base - 1, (joined >> (edges[edge].ordinal() * 4)) & 15);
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
