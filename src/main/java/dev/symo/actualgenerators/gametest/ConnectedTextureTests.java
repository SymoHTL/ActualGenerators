package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.datagen.ModGuideStructureProvider;
import dev.symo.actualgenerators.machine.multiblock.CoilPiece;
import dev.symo.actualgenerators.machine.multiblock.HatchBlock;
import dev.symo.actualgenerators.machine.multiblock.MultiblockCasingBlock;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlock;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity.Structure;
import dev.symo.actualgenerators.machine.multiblock.MultiblockPlan;
import dev.symo.actualgenerators.machine.multiblock.ShellPattern;
import dev.symo.actualgenerators.processing.HeatingCoilBlock;
import dev.symo.actualgenerators.registry.ModBlocks;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.jetbrains.annotations.Nullable;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Every multiblock reads as one machine once it stands (Symo, 2026-12-22: "connected texture as
 * always"; 2026-12-23: "everythign needs conencted textures bro"). The models are read as the
 * client reads them, out of the block states and model files datagen wrote, and every multiblock
 * is walked as the calculator lays it: a multiblock, a wall or a hatch added later is in here.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class ConnectedTextureTests {
    private static final String EMPTY = "empty";
    private static final String GUIDE_STRUCTURES = "guides/" + ActualGenerators.MODID + "/guide/structures/";
    private static final String CONNECTED = ActualGenerators.MODID + ":connected_casing";

    /** The outer two pixels of every texture compared, read once. */
    private static final Map<String, List<Integer>> RIMS = new ConcurrentHashMap<>();

    private ConnectedTextureTests() {
    }

    /** The model files, each read once a test. */
    private static final class Looks {
        private final Map<BlockState, String> names = new HashMap<>();
        private final Map<String, JsonObject> models = new HashMap<>();

        /** The name of the model a state is drawn with. */
        String nameOf(BlockState state) {
            return names.computeIfAbsent(state, Looks::read);
        }

        JsonObject of(BlockState state) {
            return models.computeIfAbsent(nameOf(state), name -> PadLookTests.json("models/block/" + name + ".json"));
        }

        /** A texture of a state's model by its key, or null. */
        @Nullable String texture(BlockState state, String key) {
            JsonObject textures = of(state).getAsJsonObject("textures");
            return textures != null && textures.has(key) ? textures.get(key).getAsString() : null;
        }

        private static String read(BlockState state) {
            JsonObject variants = PadLookTests.json("blockstates/" + id(state.getBlock()) + ".json").getAsJsonObject("variants");
            Set<String> wanted = new HashSet<>();
            for (Property<?> property : state.getProperties()) {
                wanted.add(property.getName() + "=" + value(state, property));
            }
            for (Map.Entry<String, JsonElement> variant : variants.entrySet()) {
                if (variant.getKey().isEmpty() || wanted.containsAll(List.of(variant.getKey().split(",")))) {
                    JsonElement model = variant.getValue().isJsonArray() ? variant.getValue().getAsJsonArray().get(0) : variant.getValue();
                    return ResourceLocation.parse(model.getAsJsonObject().get("model").getAsString()).getPath().substring("block/".length());
                }
            }
            throw new GameTestAssertException("no look for " + state);
        }

        private static <V extends Comparable<V>> String value(BlockState state, Property<V> property) {
            return property.getName(state.getValue(property));
        }
    }

    private static String id(Block block) {
        return BuiltInRegistries.BLOCK.getKey(block).getPath();
    }

    /** Every size a multiblock comes in, but of many large ones only the largest. */
    private static List<MultiblockPlan> looked(MultiblockPlan plan) {
        List<MultiblockPlan> sizes = plan.sizes();
        return sizes.stream().filter(size -> {
            Structure box = size.box();
            return sizes.size() <= 3 || size == sizes.getLast() || box.sizeX() * box.sizeY() * box.sizeZ() <= 500;
        }).toList();
    }

    /**
     * No block of a standing multiblock is drawn as a cube of its own: each of ours wears the
     * connected look; where two of a kind lie side by side with their tops or their undersides
     * open, those run on into each other as their sides do, or are a picture laid by the piece
     * (the tap's rings, the beam); and a controller wears, all round its front, the plate of the
     * wall it is let into, whichever way it faces.
     */
    @GameTest(template = EMPTY, timeoutTicks = 200)
    public static void everyBlockOfAStandingMultiblockRunsOnIntoTheNext(GameTestHelper helper) {
        Looks looks = new Looks();
        Set<String> wrong = new TreeSet<>();
        int ends = 0;
        int controllers = 0;
        for (MultiblockPlan plan : MultiblockPlan.all()) {
            for (MultiblockPlan size : looked(plan)) {
                Structure box = size.box();
                Map<BlockPos, BlockState> laid = new HashMap<>();
                for (BlockPos pos : BlockPos.betweenClosed(box.min(), box.max())) {
                    BlockState state = size.stateAt(box, pos);
                    if (state != null) {
                        laid.put(pos.immutable(), state);
                    }
                }
                for (Map.Entry<BlockPos, BlockState> spot : laid.entrySet()) {
                    BlockState state = spot.getValue();
                    Block block = state.getBlock();
                    if (!BuiltInRegistries.BLOCK.getKey(block).getNamespace().equals(ActualGenerators.MODID)) {
                        continue;
                    }
                    String what = id(plan.block()) + ": " + id(block);
                    JsonObject model = looks.of(state);
                    if (!state.hasProperty(MultiblockCasingBlock.FORMED) || !model.has("loader")
                            || !CONNECTED.equals(model.get("loader").getAsString())) {
                        wrong.add(what + " is drawn as a cube of its own");
                        continue;
                    }
                    if (block == plan.block()) {
                        wearsItsWall(looks, wrong, what, spot.getKey(), laid);
                        controllers++;
                    }
                    if (openEndBesideItsLike(spot.getKey(), laid)) {
                        ends++;
                        boolean piece = state.hasProperty(CoilPiece.COIL);
                        if (looks.texture(state, "top") != null && !piece) {
                            wrong.add(what + " has a top that is one picture a block, beside another of its kind");
                        }
                    }
                }
            }
        }
        helper.assertTrue(ends > 1000 && controllers >= 2 * 10, "blocks with an open end beside their like: " + ends + ", controllers: " + controllers);
        helper.assertTrue(wrong.isEmpty(), wrong.size() + " looks are not joined: " + String.join("; ", wrong));
        helper.succeed();
    }

    /** Whether the top or the underside is seen and so is that of a block of the same kind next to it. */
    private static boolean openEndBesideItsLike(BlockPos pos, Map<BlockPos, BlockState> laid) {
        for (Direction end : new Direction[]{Direction.UP, Direction.DOWN}) {
            if (laid.containsKey(pos.relative(end))) {
                continue;
            }
            for (Direction side : Direction.Plane.HORIZONTAL) {
                BlockState beside = laid.get(pos.relative(side));
                if (beside != null && beside.is(laid.get(pos).getBlock()) && !laid.containsKey(pos.relative(side).relative(end))) {
                    return true;
                }
            }
        }
        return false;
    }

    /** The plates a controller is drawn with, facing every way, against those of the block beside it in its wall. */
    private static void wearsItsWall(Looks looks, Set<String> wrong, String what, BlockPos pos, Map<BlockPos, BlockState> laid) {
        // The plan's controller faces north: west and east of it are the rest of its front wall.
        BlockState wall = laid.get(pos.west());
        if (wall == null || !wall.equals(laid.get(pos.east()))) {
            wrong.add(what + " has " + laid.get(pos.west()) + " and " + laid.get(pos.east()) + " beside it, not one wall");
            return;
        }
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            BlockState turned = wall;
            if (wall.hasProperty(CoilPiece.COIL) && facing.getAxis() == Direction.Axis.X) {
                turned = wall.setValue(CoilPiece.COIL, wall.getValue(CoilPiece.COIL) == CoilPiece.RING_X ? CoilPiece.RING_Z : CoilPiece.RING_X);
            }
            BlockState state = laid.get(pos).setValue(MultiblockControllerBlock.FACING, facing);
            for (String key : new String[]{"panel", "frame", "end_panel", "end_frame", "top"}) {
                String worn = looks.texture(state, key);
                String meant = looks.texture(turned, key);
                if (!Objects.equals(worn, meant)) {
                    wrong.add(what + " facing " + facing + " wears " + worn + " for its " + key + " in a wall of " + id(wall.getBlock())
                            + ", which wears " + meant);
                }
            }
            JsonElement laidBy = looks.of(state).get("top_map");
            if (!Objects.equals(laidBy, looks.of(turned).get("top_map"))) {
                wrong.add(what + " facing " + facing + " lays its top " + laidBy + " in a wall that lays it " + looks.of(turned).get("top_map"));
            }
            JsonElement front = looks.of(state).get("front");
            if (front == null || !front.getAsString().equals(facing.getSerializedName()) || looks.texture(state, "front") == null) {
                wrong.add(what + " facing " + facing + " has its front " + front);
            }
        }
    }

    /**
     * Symo, 2026-09-09: "always make sure every hatch and the multiblock controller have full
     * connectable textures with their machines". Every hatch there is, in the wall of every
     * multiblock there is: it has that wall's plate for where the wall runs on and that wall's
     * edge for where it ends, and above and below those the wall has there.
     */
    @GameTest(template = EMPTY)
    public static void everyHatchWearsThePlateOfEveryWallItGoesInto(GameTestHelper helper) {
        Looks looks = new Looks();
        Set<Block> walls = new HashSet<>();
        for (MultiblockPlan plan : MultiblockPlan.all()) {
            walls.add(MultiblockRigs.shellOf(plan.block()));
        }
        List<Block> hatches = new ArrayList<>();
        hatches.add(ModBlocks.REDSTONE_HATCH.get());
        ModBlocks.allHatches().forEach(hatch -> hatches.add(hatch.get()));
        helper.assertTrue(walls.size() >= 5 && hatches.size() >= 30, "walls and hatches looked at: " + walls.size() + " and " + hatches.size());
        Set<String> wrong = new TreeSet<>();
        for (Block wall : walls) {
            BlockState standing = wall.defaultBlockState().setValue(MultiblockCasingBlock.FORMED, true);
            String surface = ((MultiblockCasingBlock) wall).surface();
            for (Block hatch : hatches) {
                BlockState formed = hatch.defaultBlockState().setValue(MultiblockCasingBlock.FORMED, true);
                int index = walls(looks, formed).indexOf(surface);
                if (index < 0) {
                    wrong.add(id(hatch) + " knows no wall of " + id(wall));
                    continue;
                }
                for (boolean end : new boolean[]{false, true}) {
                    for (String part : new String[]{"panel", "frame"}) {
                        String worn = ofWall(looks, formed, part, index, end);
                        String meant = ofItself(looks, standing, part, end);
                        if (!sameRim(worn, meant)) {
                            wrong.add(id(hatch) + " in " + id(wall) + (end ? " is above and below" : " is") + " rimmed with "
                                    + worn + " for its " + part + ", not as " + meant);
                        }
                    }
                }
            }
        }
        helper.assertTrue(wrong.isEmpty(), wrong.size() + " rims are not their wall's: "
                + String.join("; ", new ArrayList<>(wrong).subList(0, Math.min(wrong.size(), 6))));
        helper.succeed();
    }

    /**
     * The same in the standing multiblock (2026-12-23): in every spot of its walls a hatch is
     * rimmed as the wall block was that it stands for, beside a controller, a Detector, another
     * wall and a second hatch too. Until then a hatch at the edge of the collider's brown box had
     * a grey edge.
     */
    @GameTest(template = EMPTY, timeoutTicks = 200)
    public static void aHatchIsRimmedAsTheWallItIsLetInto(GameTestHelper helper) {
        Looks looks = new Looks();
        BlockState hatch = ModBlocks.REDSTONE_HATCH.get().defaultBlockState().setValue(MultiblockCasingBlock.FORMED, true);
        List<String> walls = walls(looks, hatch);
        Set<String> wrong = new TreeSet<>();
        Set<Block> walked = new HashSet<>();
        int spots = 0;
        int pairs = 0;
        for (MultiblockPlan plan : MultiblockPlan.all()) {
            Block wall = MultiblockRigs.shellOf(plan.block());
            for (MultiblockPlan size : looked(plan)) {
                Structure box = size.box();
                Laid laid = new Laid(new HashMap<>());
                for (BlockPos pos : BlockPos.betweenClosed(box.min(), box.max())) {
                    BlockState state = size.stateAt(box, pos);
                    if (state != null) {
                        laid.blocks().put(pos.immutable(), state);
                    }
                }
                for (BlockPos pos : List.copyOf(laid.blocks().keySet())) {
                    BlockState stood = laid.blocks().get(pos);
                    if (!stood.is(wall)) {
                        continue;
                    }
                    walked.add(wall);
                    laid.blocks().put(pos, hatch);
                    String what = id(plan.block()) + ": a hatch";
                    isRimmedAs(stood, looks, wrong, what, laid, pos, hatch, walls);
                    spots++;
                    for (Direction direction : Direction.values()) {
                        BlockPos beside = pos.relative(direction);
                        BlockState there = laid.blocks().get(beside);
                        if (there != null && there.is(wall)) {
                            laid.blocks().put(beside, hatch);
                            isRimmedAs(stood, looks, wrong, what + " beside a hatch", laid, pos, hatch, walls);
                            laid.blocks().put(beside, there);
                            pairs++;
                        }
                    }
                    laid.blocks().put(pos, stood);
                }
            }
        }
        helper.assertTrue(walked.size() >= 5 && spots > 1000 && pairs > 1000, "walls, hatches and pairs of hatches looked at: "
                + walked.size() + ", " + spots + ", " + pairs);
        helper.assertTrue(wrong.isEmpty(), wrong.size() + " rims of hatches are not their wall's: "
                + String.join("; ", new ArrayList<>(wrong).subList(0, Math.min(wrong.size(), 6))));
        helper.succeed();
    }

    /** A structure as it is laid, and nothing round it. */
    private record Laid(Map<BlockPos, BlockState> blocks) implements BlockGetter {
        @Override
        public @Nullable BlockEntity getBlockEntity(BlockPos pos) {
            return null;
        }

        @Override
        public BlockState getBlockState(BlockPos pos) {
            return blocks.getOrDefault(pos, Blocks.AIR.defaultBlockState());
        }

        @Override
        public FluidState getFluidState(BlockPos pos) {
            return Fluids.EMPTY.defaultFluidState();
        }

        @Override
        public int getHeight() {
            return 384;
        }

        @Override
        public int getMinBuildHeight() {
            return -64;
        }
    }

    /** Whether a hatch that stands where {@code stood} did has its plate and its edge, on its sides and on its ends. */
    private static void isRimmedAs(BlockState stood, Looks looks, Set<String> wrong, String what, Laid laid, BlockPos pos,
                                   BlockState hatch, List<String> walls) {
        int wall = ShellPattern.wallOf(laid, pos, walls);
        for (boolean end : new boolean[]{false, true}) {
            for (String part : new String[]{"panel", "frame"}) {
                String worn = ofWall(looks, hatch, part, wall, end);
                String meant = ofItself(looks, stood, part, end);
                if (!sameRim(worn, meant)) {
                    wrong.add(what + " in " + id(stood.getBlock()) + (end ? ", seen from above," : "") + " has " + worn + " for its "
                            + part + ", not " + meant);
                }
            }
        }
    }

    /** The walls a hatch's model has plates and edges for, in the client's order: its own texture's, then the joined ones. */
    private static List<String> walls(Looks looks, BlockState hatch) {
        JsonObject model = looks.of(hatch);
        List<String> walls = new ArrayList<>();
        walls.add(model.get("wall").getAsString());
        model.getAsJsonArray("joins").forEach(join -> walls.add(join.getAsString()));
        return walls;
    }

    /** The {@code panel} or {@code frame} a hatch wears for a wall, by the wall's place in the list, on its sides or its ends. */
    private static @Nullable String ofWall(Looks looks, BlockState hatch, String part, int wall, boolean end) {
        if (wall == 0) {
            return looks.texture(hatch, part);
        }
        String key = part + "_" + walls(looks, hatch).get(wall);
        String above = end ? looks.texture(hatch, key + "_end") : null;
        return above != null ? above : looks.texture(hatch, key);
    }

    /** The {@code panel} or {@code frame} of a wall block itself, on its sides or its ends. */
    private static @Nullable String ofItself(Looks looks, BlockState wall, String part, boolean end) {
        String above = end ? looks.texture(wall, "end_" + part) : null;
        return above != null ? above : looks.texture(wall, part);
    }

    /** Whether two textures are the same along their edges, two pixels deep: what is drawn of a rim. */
    private static boolean sameRim(@Nullable String one, @Nullable String other) {
        if (one == null || other == null || one.equals(other)) {
            return one != null && other != null;
        }
        return RIMS.computeIfAbsent(one, ConnectedTextureTests::rimOf).equals(RIMS.computeIfAbsent(other, ConnectedTextureTests::rimOf));
    }

    private static List<Integer> rimOf(String texture) {
        BufferedImage image = PadLookTests.image("textures/" + ResourceLocation.parse(texture).getPath() + ".png");
        List<Integer> rim = new ArrayList<>();
        for (int x = 0; x < 16; x++) {
            for (int y = 0; y < 16; y++) {
                if (Math.min(Math.min(x, y), Math.min(15 - x, 15 - y)) < 2) {
                    rim.add(image.getRGB(x, y));
                }
            }
        }
        return rim;
    }

    /**
     * What a hatch is rimmed with is read off blocks no more than two from it: Sodium's chunk
     * slice holds no more, and a model that asks further crashes the client there.
     */
    @GameTest(template = EMPTY)
    public static void aHatchLooksNoFurtherThanTwoBlocks(GameTestHelper helper) {
        BlockState hatch = ModBlocks.REDSTONE_HATCH.get().defaultBlockState().setValue(MultiblockCasingBlock.FORMED, true);
        BlockPos pos = new BlockPos(0, 70, 0);
        Set<BlockPos> asked = new HashSet<>();
        Laid hatches = new Laid(new HashMap<>() {
            @Override
            public BlockState getOrDefault(Object at, BlockState otherwise) {
                asked.add(((BlockPos) at).immutable());
                return hatch;
            }
        });
        // Nothing but hatches as far as it looks: the most it ever reads.
        ShellPattern.wallOf(hatches, pos, List.of("machine_casing", "polymer_decking"));
        int furthest = asked.stream().mapToInt(at -> Math.max(Math.abs(at.getX() - pos.getX()),
                Math.max(Math.abs(at.getY() - pos.getY()), Math.abs(at.getZ() - pos.getZ())))).max().orElse(0);
        helper.assertTrue(asked.size() > 6 && furthest == 2, "a hatch among hatches read " + asked.size() + " blocks, up to " + furthest + " away");
        helper.succeed();
    }

    /**
     * The guide's scene of a multiblock is the multiblock as it stands: every block of it in the
     * state the plan lays there, a hatch only where the plan has wall. The tap's plate had no
     * rings of fins in the guide.
     */
    @GameTest(template = EMPTY)
    public static void theGuideShowsWhatBuildLays(GameTestHelper helper) {
        Set<String> wrong = new TreeSet<>();
        int scenes = 0;
        for (MultiblockPlan plan : MultiblockPlan.all()) {
            String name = id(plan.block());
            // One scene a stop, or one for a machine whose size is free.
            boolean stops = plan.sizes().size() == 3 && !name.equals(ModGuideStructureProvider.CRUDE_BLAST_FURNACE);
            for (int stop = 1; stop <= (stops ? 3 : 1); stop++) {
                String file = stops ? name + "_" + stop : name;
                CompoundTag scene = structure(file);
                ListTag extent = scene.getList("size", Tag.TAG_INT);
                MultiblockPlan same = plan.sizes().stream().filter(size -> {
                    Structure box = size.box();
                    return box.sizeX() == extent.getInt(0) && box.sizeY() == extent.getInt(1) && box.sizeZ() == extent.getInt(2);
                }).findFirst().orElse(null);
                if (same == null) {
                    wrong.add(file + " is " + extent + ", which no size of it is");
                    continue;
                }
                scenes++;
                ListTag palette = scene.getList("palette", Tag.TAG_COMPOUND);
                Map<BlockPos, BlockState> shown = new HashMap<>();
                for (Tag entry : scene.getList("blocks", Tag.TAG_COMPOUND)) {
                    CompoundTag block = (CompoundTag) entry;
                    ListTag at = block.getList("pos", Tag.TAG_INT);
                    shown.put(new BlockPos(at.getInt(0), at.getInt(1), at.getInt(2)),
                            NbtUtils.readBlockState(BuiltInRegistries.BLOCK.asLookup(), palette.getCompound(block.getInt("state"))));
                }
                Structure box = same.box();
                Block wall = MultiblockRigs.shellOf(plan.block());
                for (BlockPos pos : BlockPos.betweenClosed(box.min(), box.max())) {
                    BlockState laid = same.stateAt(box, pos);
                    BlockState drawn = shown.get(pos.subtract(box.min()));
                    if (Objects.equals(laid, drawn) || laid == null && (drawn.isAir() || drawn.getBlock() instanceof LiquidBlock)) {
                        continue;
                    }
                    boolean hatch = drawn != null && laid != null && laid.is(wall) && drawn.getBlock() instanceof HatchBlock
                            && drawn.getValue(MultiblockCasingBlock.FORMED);
                    boolean grade = drawn != null && laid != null && laid.getBlock() instanceof HeatingCoilBlock
                            && drawn.getBlock() instanceof HeatingCoilBlock;
                    boolean filled = laid == null && same.fillsTheInside(drawn)
                            && drawn.getValue(MultiblockCasingBlock.FORMED);
                    if (!hatch && !grade && !filled) {
                        wrong.add(file + " has " + drawn + " where Build lays " + laid);
                    }
                }
            }
        }
        helper.assertTrue(wrong.isEmpty(), wrong.size() + " blocks of the guide's scenes are not what stands: "
                + String.join("; ", new ArrayList<>(wrong).subList(0, Math.min(wrong.size(), 6))));
        helper.assertTrue(scenes >= 22, "scenes looked at: " + scenes);
        helper.succeed();
    }

    private static CompoundTag structure(String name) {
        try (InputStream stream = PadLookTests.open(GUIDE_STRUCTURES + name + ".snbt")) {
            return NbtUtils.snbtToStructure(new String(stream.readAllBytes(), StandardCharsets.UTF_8));
        } catch (IOException | CommandSyntaxException failed) {
            throw new GameTestAssertException("cannot read the scene " + name + ": " + failed);
        }
    }

    /**
     * Symo, 2026-12-23: "reactor glass should also be see through". The block hides nothing behind
     * it, its models are drawn with their holes, and of the panes a window is made of at least
     * three pixels in four are holes.
     */
    @GameTest(template = EMPTY)
    public static void reactorGlassIsSeenThrough(GameTestHelper helper) {
        Looks looks = new Looks();
        BlockState loose = ModBlocks.REACTOR_GLASS.get().defaultBlockState();
        BlockState formed = loose.setValue(MultiblockCasingBlock.FORMED, true);
        for (BlockState state : List.of(loose, formed)) {
            helper.assertTrue(!state.canOcclude(), state + " hides the faces of the blocks behind it");
            helper.assertTrue(!state.isViewBlocking(helper.getLevel(), helper.absolutePos(BlockPos.ZERO)), state + " blocks the view of a head in it");
        }
        helper.assertTrue(looks.of(loose).has("render_type"), "the loose block is drawn without its holes");
        JsonObject model = looks.of(formed);
        helper.assertTrue(model.has("see_through") && model.get("see_through").getAsBoolean(), "the standing window is drawn without its holes");
        Set<String> panes = new TreeSet<>();
        panes.add(looks.texture(formed, "panel"));
        for (int tile = 1; tile <= model.get("variants").getAsInt(); tile++) {
            panes.add(looks.texture(formed, "variant_" + tile));
        }
        int holes = 0;
        int pixels = 0;
        for (String pane : panes) {
            BufferedImage image = PadLookTests.image("textures/" + ResourceLocation.parse(pane).getPath() + ".png");
            for (int x = 0; x < image.getWidth(); x++) {
                for (int y = 0; y < image.getHeight(); y++) {
                    holes += image.getRGB(x, y) >>> 24 == 0 ? 1 : 0;
                    pixels++;
                }
            }
        }
        helper.assertTrue(holes * 4 >= pixels * 3, "of " + pixels + " pixels in " + panes.size() + " panes " + holes + " are holes");
        helper.succeed();
    }
}
