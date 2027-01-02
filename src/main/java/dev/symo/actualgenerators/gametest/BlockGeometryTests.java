package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.gametest.ConnectedTextureTests.Looks;
import dev.symo.actualgenerators.machine.multiblock.FaceQuads;
import dev.symo.actualgenerators.machine.multiblock.FaceQuads.Piece;
import dev.symo.actualgenerators.machine.multiblock.FaceQuads.Tile;
import dev.symo.actualgenerators.machine.multiblock.MultiblockCasingBlock;
import dev.symo.actualgenerators.machine.multiblock.ShellFace;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.jetbrains.annotations.Nullable;

import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * What a block of ours costs the chunk it stands in: how many quads its faces are, which layer they
 * are drawn on, and that a face nobody can see is not drawn, for a place full of our blocks, such as
 * the showroom, has to stay fast. Every block, every state and every connected model is walked, out of
 * the files datagen wrote; a block added later is in here.
 *
 * <p>Read off the models' JSON: what the client makes of it is client code no gametest loads.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class BlockGeometryTests {
    private static final String EMPTY = "empty";
    /** The faces of a Containment Cell's force field, the only ones light goes half through. */
    private static final String LIGHT = "block/containment_field";
    /** The game's own cubes we build on: six faces of one quad each, all of them culled. */
    private static final Set<String> CUBES = Set.of("minecraft:block/cube_all", "minecraft:block/cube_column",
            "minecraft:block/orientable_with_bottom");
    /** The most quads of a model of ours that stands by the hundred, a Logic Pad: its plate and the parts of its ring. */
    private static final int A_PAD = 24;
    /** The most of one that stands alone: the upper half of an Arc Pylon has 82. */
    private static final int A_MODEL = 96;
    /**
     * How often a side of an ore is drawn, once for any other block: the game's stone and our grains over it, so that
     * no pixel of the game's is in our files and a resource pack's stone is our ores' stone too.
     */
    private static final int AN_ORE = 2;

    private BlockGeometryTests() {
    }

    /**
     * A kind of face a connected block is drawn with: what {@code ConnectedCasingModel} lays from.
     *
     * @param plain whether it is a wall's own face, a casing's or its detail tile's, which joined all round is one picture
     */
    private record Face(String what, String panel, String rim, @Nullable String centre, boolean holes, boolean plain) {
    }

    /** The faces of a connected model, for every wall it stands in, sides and ends, every middle tile and its front. */
    private static List<Face> faces(Looks looks, BlockState state) {
        JsonObject model = looks.of(state);
        String name = looks.nameOf(state);
        boolean holes = is(model, "see_through");
        boolean cells = is(model, "cells");
        boolean front = model.has("front") && looks.texture(state, "front") != null;
        boolean ownEnds = looks.texture(state, "end_frame") != null;
        boolean door = looks.texture(state, "door") != null;
        int variants = model.has("variants") ? model.get("variants").getAsInt() : 0;
        List<String> walls = model.has("joins") ? ConnectedTextureTests.walls(looks, state) : List.of("");
        boolean seamless = !model.has("joins") && !front && !cells && looks.texture(state, "frame").equals(looks.texture(state, "panel"));
        List<Face> faces = new ArrayList<>();
        for (int wall = 0; wall < walls.size(); wall++) {
            for (boolean end : new boolean[]{false, true}) {
                boolean ownEnd = end && ownEnds;
                if (end && looks.texture(state, "top") != null || seamless && !ownEnd) {
                    continue; // One picture, one quad.
                }
                String panel = wall == 0 ? ConnectedTextureTests.ofItself(looks, state, "panel", end) : ConnectedTextureTests.ofWall(looks, state, "panel", wall, end);
                String rim = wall == 0 ? ConnectedTextureTests.ofItself(looks, state, "frame", end) : ConnectedTextureTests.ofWall(looks, state, "frame", wall, end);
                for (int middle = 0; middle <= variants; middle++) {
                    String centre = cells ? null
                            : door ? panel // The door lies on it, in the same pieces.
                            : ownEnd ? looks.texture(state, "end_panel")
                            : variants == 0 ? looks.texture(state, "frame")
                            : middle == 0 ? looks.texture(state, "panel")
                            : looks.texture(state, "variant_" + middle);
                    faces.add(new Face(name + " " + walls.get(wall) + (end ? " end " : " side ") + middle, panel, rim, centre, holes,
                            door || ownEnd || variants > 0));
                }
                if (front && !end) {
                    faces.add(new Face(name + " " + walls.get(wall) + " front", panel, looks.texture(state, "front"), looks.texture(state, "front"), holes, false));
                }
            }
        }
        return faces;
    }

    private static boolean is(JsonObject model, String key) {
        return model.has(key) && model.get(key).getAsBoolean();
    }

    /** Every state with a connected look, one for each model. */
    private static List<BlockState> connected(Looks looks) {
        Map<String, BlockState> byModel = new HashMap<>();
        for (Block block : ours()) {
            for (BlockState state : block.getStateDefinition().getPossibleStates()) {
                if (state.hasProperty(MultiblockCasingBlock.FORMED) && looks.of(state).has("loader")) {
                    byModel.putIfAbsent(looks.nameOf(state), state);
                }
            }
        }
        return List.copyOf(byModel.values());
    }

    private static List<Block> ours() {
        return BuiltInRegistries.BLOCK.stream()
                .filter(block -> BuiltInRegistries.BLOCK.getKey(block).getNamespace().equals(ActualGenerators.MODID)).toList();
    }

    /** A texture as the client compares it. */
    private static Tile<String> tile(Map<String, Tile<String>> tiles, String texture) {
        return tiles.computeIfAbsent(texture, name -> {
            BufferedImage image = picture(name);
            int size = image.getWidth();
            if (size != image.getHeight()) {
                return new Tile<>(name, size, null);
            }
            BufferedImage glow = GlowTests.glowOf(name);
            long[] pixels = new long[size * size];
            for (int at = 0; at < pixels.length; at++) {
                pixels[at] = FaceQuads.pixel(image.getRGB(at % size, at / size), glow == null ? 0 : glow.getRGB(at % size, at / size));
            }
            return new Tile<>(name, size, pixels);
        });
    }

    private static BufferedImage picture(String texture) {
        return PadLookTests.image("textures/" + ResourceLocation.parse(texture).getPath() + ".png");
    }

    /**
     * A connected face is laid with as few quads as give its picture, and it IS its picture: pixel
     * for pixel the nine parts it is made of, for every way the blocks round it can stand. Until
     * 2026-12-28 each was nine quads, eighteen on glass: 52,000 of the 412,000 a frame at the
     * showroom's gate. A plain wall is one quad a block.
     */
    @GameTest(template = EMPTY, timeoutTicks = 200)
    public static void aConnectedFaceIsAFewQuadsAndStillItsPicture(GameTestHelper helper) {
        Looks looks = new Looks();
        Map<String, Tile<String>> tiles = new HashMap<>();
        Set<String> wrong = new TreeSet<>();
        Set<String> many = new TreeSet<>();
        Set<Face> looked = new HashSet<>();
        int joined = 0;
        // Joined past every edge and every corner: the middle of a wall.
        int within = ShellFace.way(0b1111L, Direction.values()[0]);
        for (BlockState state : connected(looks)) {
            for (Face face : faces(looks, state)) {
                if (!looked.add(new Face("", face.panel, face.rim, face.centre, face.holes, face.plain))) {
                    continue;
                }
                Tile<String> panel = tile(tiles, face.panel);
                Tile<String> rim = tile(tiles, face.rim);
                Tile<String> centre = face.centre == null ? null : tile(tiles, face.centre);
                for (int way = 0; way < ShellFace.ways(); way++) {
                    List<Piece<String>> parts = FaceQuads.parts(way, panel, rim, centre);
                    List<Piece<String>> laid = FaceQuads.lay(way, panel, rim, centre, face.holes);
                    if (panel.pixels() != null && rim.pixels() != null
                            && !Arrays.equals(FaceQuads.picture(parts, panel.size()), FaceQuads.picture(laid, panel.size()))) {
                        wrong.add(face.what + " laid the way " + way);
                    }
                    if (laid.size() > parts.size() || way == within && face.plain && laid.size() > 1) {
                        many.add(face.what + " laid the way " + way + " is " + laid.size());
                    }
                }
                joined += face.plain ? 1 : 0;
            }
        }
        helper.assertTrue(looked.size() > 60 && joined > 40, "faces looked at: " + looked.size() + ", of plain walls: " + joined);
        helper.assertTrue(wrong.isEmpty(), wrong.size() + " faces are drawn as something else than their nine parts: " + some(wrong));
        helper.assertTrue(many.isEmpty(), many.size() + " faces are more quads than they need: " + some(many));
        helper.succeed();
    }

    /**
     * Every block of ours, in every state: a full block hides what is behind it, a face against the
     * next block is dropped where that hides it, a side of a block is one quad, only what has holes
     * is drawn with them, and nothing is on the translucent layer, which the client sorts again as
     * one walks, but a {@link #LIGHT force field}: that is light and no matter, and there are 69 of it in a cell. The back of every Logic Pad was drawn against the wall it is on.
     */
    @GameTest(template = EMPTY, timeoutTicks = 200)
    public static void everyBlockDrawsOnlyWhatIsSeen(GameTestHelper helper) {
        Looks looks = new Looks();
        Set<String> wrong = new TreeSet<>();
        Set<String> models = new HashSet<>();
        int states = 0;
        for (Block block : ours()) {
            if (block instanceof LiquidBlock) {
                continue; // Drawn by the game.
            }
            String id = BuiltInRegistries.BLOCK.getKey(block).getPath();
            JsonObject file = PadLookTests.json("blockstates/" + id + ".json");
            Map<String, Boolean> full = new HashMap<>();
            for (String name : named(file, new TreeSet<>())) {
                full.put(name, look(wrong, name));
                models.add(name);
            }
            for (BlockState state : block.getStateDefinition().getPossibleStates()) {
                states++;
                boolean cube = file.has("variants") && full.get("block/" + looks.nameOf(state));
                boolean hides = state.canOcclude() && state.isSolidRender(helper.getLevel(), helper.absolutePos(BlockPos.ZERO));
                if (cube != hides) {
                    wrong.add(id + (cube ? " is a full block and hides nothing" : " is no full block and hides what is behind it"));
                }
            }
        }
        helper.assertTrue(models.size() > 200 && states > 600, "models and states looked at: " + models.size() + " and " + states);
        helper.assertTrue(wrong.isEmpty(), wrong.size() + " blocks draw more than is seen: " + some(wrong));
        helper.succeed();
    }

    /** Every model a block state file names. */
    private static Set<String> named(JsonElement in, Set<String> names) {
        if (in.isJsonArray()) {
            in.getAsJsonArray().forEach(entry -> named(entry, names));
        } else if (in.isJsonObject()) {
            in.getAsJsonObject().entrySet().forEach(entry -> {
                if (entry.getKey().equals("model")) {
                    names.add(ResourceLocation.parse(entry.getValue().getAsString()).getPath());
                } else {
                    named(entry.getValue(), names);
                }
            });
        }
        return names;
    }

    /** Looks at one model of ours, and says whether it is a full cube without holes. */
    private static boolean look(Set<String> wrong, String name) {
        JsonObject model = PadLookTests.json("models/" + name + ".json");
        Map<String, String> textures = new HashMap<>();
        String layer = null;
        while (true) {
            if (model.has("textures")) {
                model.getAsJsonObject("textures").entrySet().forEach(entry -> textures.putIfAbsent(entry.getKey(), entry.getValue().getAsString()));
            }
            layer = layer == null && model.has("render_type") ? model.get("render_type").getAsString() : layer;
            if (model.has("loader") || model.has("elements") || !model.has("parent") || CUBES.contains(model.get("parent").getAsString())) {
                break;
            }
            model = PadLookTests.json("models/" + ResourceLocation.parse(model.get("parent").getAsString()).getPath() + ".json");
        }
        boolean connected = model.has("loader");
        // A hatch's door lies on the wall's plate, on the cutout layer: nothing is seen through where it has nothing.
        textures.remove("door");
        boolean holes = model.has("elements") ? hasHoles(model.getAsJsonArray("elements"), textures)
                : textures.values().stream().anyMatch(texture -> hasHoles(texture, 0, 0, 16, 16));
        boolean drawnWithHoles = connected ? is(model, "see_through") : layer != null;
        boolean light = name.startsWith(LIGHT);
        if (light ? !"minecraft:translucent".equals(layer) : layer != null && !layer.startsWith("minecraft:cutout")) {
            wrong.add(name + " is drawn on " + layer);
        }
        if (holes != drawnWithHoles && !light) {
            wrong.add(name + (holes ? " has holes and is drawn without them" : " has no holes and is drawn on " + (connected ? "cutout" : layer)));
        }
        if (connected || !model.has("elements")) {
            if (!connected && !model.has("parent")) {
                throw new GameTestAssertException(name + " has neither elements nor a parent");
            }
            return !holes;
        }
        return elements(wrong, name, model.getAsJsonArray("elements"));
    }

    /** Looks at a model made of boxes, and says whether one of them is the full cube. */
    private static boolean elements(Set<String> wrong, String name, JsonArray boxes) {
        int quads = 0;
        int[] whole = new int[Direction.values().length];
        for (JsonElement box : boxes) {
            JsonArray from = box.getAsJsonObject().getAsJsonArray("from");
            JsonArray to = box.getAsJsonObject().getAsJsonArray("to");
            for (Map.Entry<String, JsonElement> face : box.getAsJsonObject().getAsJsonObject("faces").entrySet()) {
                quads++;
                Direction side = Direction.byName(face.getKey());
                int axis = side.getAxis().ordinal();
                boolean atTheEdge = side.getAxisDirection() == Direction.AxisDirection.POSITIVE
                        ? to.get(axis).getAsFloat() == 16 : from.get(axis).getAsFloat() == 0;
                if (!atTheEdge) {
                    continue;
                }
                JsonElement culled = face.getValue().getAsJsonObject().get("cullface");
                if (culled == null || Direction.byName(culled.getAsString()) != side) {
                    wrong.add(name + " draws its " + side + " side against a block that hides it");
                }
                boolean all = true;
                for (int other = 0; other < 3; other++) {
                    all &= other == axis || from.get(other).getAsFloat() == 0 && to.get(other).getAsFloat() == 16;
                }
                whole[side.ordinal()] += all ? 1 : 0;
            }
        }
        if (quads > (name.startsWith("block/logic_pad_") ? A_PAD : A_MODEL)) {
            wrong.add(name + " is " + quads + " quads");
        }
        for (Direction side : Direction.values()) {
            if (whole[side.ordinal()] > (name.endsWith("_ore") ? AN_ORE : 1)) {
                wrong.add(name + " draws its " + side + " side " + whole[side.ordinal()] + " times");
            }
        }
        return Arrays.stream(whole).allMatch(count -> count > 0);
    }

    /** Whether a face of these boxes shows a part of its texture that has a hole in it. */
    private static boolean hasHoles(JsonArray boxes, Map<String, String> textures) {
        for (JsonElement box : boxes) {
            float[] from = numbers(box.getAsJsonObject().get("from"));
            float[] to = numbers(box.getAsJsonObject().get("to"));
            for (Map.Entry<String, JsonElement> entry : box.getAsJsonObject().getAsJsonObject("faces").entrySet()) {
                JsonObject face = entry.getValue().getAsJsonObject();
                float[] uv = face.has("uv") ? numbers(face.get("uv")) : switch (Direction.byName(entry.getKey())) {
                    // The pixels a face stands in front of, as the game picks them.
                    case DOWN -> new float[]{from[0], 16 - to[2], to[0], 16 - from[2]};
                    case UP -> new float[]{from[0], from[2], to[0], to[2]};
                    case NORTH -> new float[]{16 - to[0], 16 - to[1], 16 - from[0], 16 - from[1]};
                    case SOUTH -> new float[]{from[0], 16 - to[1], to[0], 16 - from[1]};
                    case WEST -> new float[]{from[2], 16 - to[1], to[2], 16 - from[1]};
                    case EAST -> new float[]{16 - to[2], 16 - to[1], 16 - from[2], 16 - from[1]};
                };
                String texture = face.get("texture").getAsString();
                while (texture.startsWith("#")) {
                    texture = textures.get(texture.substring(1));
                }
                if (hasHoles(texture, uv[0], uv[1], uv[2], uv[3])) {
                    return true;
                }
            }
        }
        return false;
    }

    private static float[] numbers(JsonElement array) {
        float[] numbers = new float[array.getAsJsonArray().size()];
        for (int i = 0; i < numbers.length; i++) {
            numbers[i] = array.getAsJsonArray().get(i).getAsFloat();
        }
        return numbers;
    }

    /** Whether a part of a texture of ours, in sixteenths, has a hole in it. */
    private static boolean hasHoles(String texture, float u0, float v0, float u1, float v1) {
        if (!texture.startsWith(ActualGenerators.MODID + ":")) {
            return false; // The game's own, under an ore.
        }
        BufferedImage image = picture(texture);
        int size = image.getWidth();
        for (int y = (int) (v0 * size / 16); y < v1 * size / 16; y++) {
            for (int x = (int) (u0 * size / 16); x < u1 * size / 16; x++) {
                if (image.getRGB(x, y) >>> 24 == 0) {
                    return true;
                }
            }
        }
        return false;
    }

    private static String some(Set<String> wrong) {
        return String.join("; ", new ArrayList<>(wrong).subList(0, Math.min(wrong.size(), 8)));
    }
}
