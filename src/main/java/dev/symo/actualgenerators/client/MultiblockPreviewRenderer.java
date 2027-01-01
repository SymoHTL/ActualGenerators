package dev.symo.actualgenerators.client;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.machine.multiblock.HatchBlock;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity.Requirement;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.event.level.LevelEvent;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * The hologram of a structure that is not built yet, and the spots a held hatch may go.
 *
 * <p>For every controller with a preview switched on ({@link MultiblockPreview}), a ghost of every
 * block the structure still needs, drawn with the block's own model at half strength: Machine
 * Casing where casing goes, the machine's own casing where that goes; an orange slab on a floor
 * that wants a fluid; and red, through walls, on anything standing where the structure wants
 * something else, because what is in the way is usually behind the wall you are looking at.
 * What is already right is not drawn, so a structure being built empties its own picture as it
 * goes. The whole outline and a label sit over it.
 *
 * <p>With a hatch in either hand, every place a hatch may go wears a green frame: the shell of
 * every preview and of every standing structure the client knows, built or not, since a hatch
 * used on a casing takes its place ({@link dev.symo.actualgenerators.machine.multiblock.HatchBlockItem}).
 *
 * <p><b>Nothing here is worked out per frame.</b> The biggest Tesla Array is eight thousand ghost
 * blocks inside a box of fifty-seven thousand positions; walking that box and rendering that many
 * block models sixty times a second is what took the client to thirty frames. Instead:
 * <ul>
 *   <li>the SHAPE — which positions the structure cares about and what it wants there — is worked
 *       out once per controller and size, and the positions it does not care about (the air around
 *       a hexagonal deck, most of that box) are never looked at again;</li>
 *   <li>the world under it is re-read every {@link #CHECK_INTERVAL} ticks, not every frame, and
 *       only at those positions;</li>
 *   <li>the ghosts are baked ONCE into a {@link VertexBuffer} and drawn in a single call, and are
 *       rebuilt only when what is missing actually changes. A block placed shows up within half a
 *       second, which is what a chunk rebuild costs anyway.</li>
 * </ul>
 * What is left per frame is two draw calls per preview (the ghosts, and the red and amber boxes,
 * baked the same way) plus the outline, the label and the floor slabs. The read every
 * {@link #CHECK_INTERVAL} keeps a verdict per block state, so the geometry behind "is this
 * right" runs only where a block changed; the hatch frames come from a list worked out when the
 * camera is in another block, over a range a hatch is actually placed from.
 *
 * <p>The controller says where the structure stands and what goes where ({@link
 * MultiblockControllerBlockEntity#bounds}, {@link MultiblockControllerBlockEntity#requirementAt}),
 * the same answer the tests build from and the guide draws.
 */
@EventBusSubscriber(modid = ActualGenerators.MODID, value = Dist.CLIENT)
public final class MultiblockPreviewRenderer {
    private static final int FLOOR = 0xE8A24C;
    private static final float WRONG_RED = 0.88F;
    private static final float WRONG_GREEN = 0.25F;
    private static final float WRONG_BLUE = 0.25F;
    /** Amber: a block of the standing structure a rebuild to the shown size takes down. */
    private static final float DOWN_RED = 0.95F;
    private static final float DOWN_GREEN = 0.62F;
    private static final float DOWN_BLUE = 0.12F;
    private static final float ALPHA = 0.35F;
    /** How solid a ghost block is, 0 to 255. */
    private static final int GHOST_ALPHA = 150;
    /** A hair inside the block, so tiles do not fight the block's own faces. */
    private static final double INSET = 0.03;
    /** A hair outside it, so a frame round a block that stands shows on its surface. */
    private static final double OUTSET = 0.01;
    /**
     * How far a hatch's green frames are drawn from the camera; see {@link #worthDrawing}.
     *
     * <p>A hatch goes where the player can reach (four and a half blocks), and the biggest
     * array's deck is thousands of frames: past this they are noise that costs a line box each.
     * Sixteen drew eight hundred boxes a frame on the deck; eight draws two hundred.
     */
    private static final double DRAW_RANGE = 8;
    /** Ticks between re-reads of the world under a preview. */
    private static final int CHECK_INTERVAL = 10;

    /** One picture per previewed controller, kept between frames. */
    private static final Map<BlockPos, Picture> PICTURES = new HashMap<>();
    /** Where a hatch may go in a structure that already stands, worked out once per structure. */
    private static final Map<BlockPos, Shell> SHELLS = new HashMap<>();

    /** The pictures of this frame, for what of them is seen through walls. */
    private static List<Picture> inSight = List.of();

    private MultiblockPreviewRenderer() {
    }

    /**
     * Leaving a world: the pictures' GPU buffers go now. Nothing renders on the title screen, so
     * left to {@link #forget} they lived until the next world's first frame.
     */
    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        forgetAll();
        MultiblockPreview.clear();
    }

    /**
     * Another dimension has the same places: a picture kept over a portal was of the blocks of the
     * one left behind.
     */
    @SubscribeEvent
    public static void onLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel().isClientSide()) {
            forgetAll();
        }
    }

    /**
     * Every picture and shell dropped, on the render thread: the next frame bakes what is still
     * shown from the models as they are then. Called on leaving a world and when the models were
     * baked again (F3+T, a resource pack), whose ghosts were baked from the old sprites.
     */
    static void forgetAll() {
        forget(null);
    }

    /**
     * Switches off each hologram whose box stands, built or rebuilt, or whose controller is gone. Asked every frame, with F1 on too: a
     * hologram switched on and built while none is drawn would never be seen to have begun without its box, and one switched off would be
     * taken for the next one at its place.
     */
    static void putAwayTheBuilt() {
        Level level = Minecraft.getInstance().level;
        if (level != null) {
            forget(MultiblockPreview.all());
            MultiblockPreview.all().keySet().removeIf(at -> {
                if (!level.isLoaded(at) || level.getBlockEntity(at) instanceof MultiblockControllerBlockEntity controller
                        && !PICTURES.computeIfAbsent(at, Picture::new).done(controller)) {
                    return false;
                }
                close(PICTURES.remove(at));
                return true;
            });
        }
    }

    /** Everything but what is in the way: a wall hides it, and glass and water are drawn over it ({@link WorldStages}). */
    static void before(RenderLevelStageEvent event) {
        // Its own slice of the Shift+F3 pie, under gameRenderer > level.
        ProfilerFiller profiler = Minecraft.getInstance().getProfiler();
        profiler.push("actualgenerators_multiblock_preview");
        try {
            inSight = List.of();
            render(event);
        } finally {
            profiler.pop();
        }
    }

    static void throughWalls(RenderLevelStageEvent event) {
        drawMarks(inSight, event.getModelViewMatrix(), event.getCamera().getPosition(), event.getProjectionMatrix());
        inSight = List.of();
    }

    private static void render(RenderLevelStageEvent event) {
        Minecraft minecraft = Minecraft.getInstance();
        Level level = minecraft.level;
        LocalPlayer player = minecraft.player;
        if (level == null || player == null) {
            forget(null);
            return;
        }
        HatchBlock held = heldHatch(player);
        boolean hatchInHand = held != null;
        Map<BlockPos, MultiblockPreview.Size> shown = MultiblockPreview.all();
        if (shown.isEmpty() && !hatchInHand) {
            SHELLS.clear();
            return;
        }
        Camera camera = event.getCamera();
        Vec3 cam = camera.getPosition();
        PoseStack pose = event.getPoseStack();
        MultiBufferSource.BufferSource buffers = minecraft.renderBuffers().bufferSource();
        List<BlockPos> hatchSpots = new ArrayList<>();

        // The world under every preview, re-read on its own clock rather than per frame.
        long now = level.getGameTime();
        List<Picture> pictures = new ArrayList<>();
        for (Map.Entry<BlockPos, MultiblockPreview.Size> entry : shown.entrySet()) {
            BlockPos at = entry.getKey();
            Picture picture = PICTURES.get(at);
            if (picture == null || !level.isLoaded(at) || !(level.getBlockEntity(at) instanceof MultiblockControllerBlockEntity controller)) {
                // Out of sight, not gone: the hologram is there again when the player comes back, and still knows whether its box stood.
                close(picture);
                continue;
            }
            picture.refresh(level, controller, entry.getValue(), now);
            pictures.add(picture);
            if (held != null && controller.acceptsHatch(held.kind(), held.direction())) {
                picture.collectHatchSpots(cam, hatchSpots);
            }
        }

        for (Picture picture : pictures) {
            picture.drawTiles(pose, buffers, camera, cam);
        }
        if (hatchInHand) {
            for (MultiblockControllerBlockEntity controller : MultiblockControllerBlockEntity.clientControllers(level)) {
                MultiblockControllerBlockEntity.Structure box = controller.structure();
                if (box == null) {
                    continue;
                }
                if (!controller.acceptsHatch(held.kind(), held.direction())) {
                    // A frame where this hatch would be a foreign block is a lie.
                    continue;
                }
                shellOf(controller, box).collect(cam, hatchSpots);
            }
        } else if (!SHELLS.isEmpty()) {
            // Only the shells no preview reads: a picture over a standing structure asks for its
            // shell on every re-read, and clearing them all re-walked the whole box (some 57k
            // positions at the biggest array) twice a second (review, 2026-12-12).
            SHELLS.keySet().retainAll(shown.keySet());
        }
        if (!hatchSpots.isEmpty()) {
            // Fetched after the tiles: the shared buffer source ends one render type's buffer when
            // another is asked for, so a lines buffer taken first is "Not building!".
            VertexConsumer lines = buffers.getBuffer(RenderType.lines());
            for (BlockPos spot : hatchSpots) {
                FromTheEye.edges(pose, lines, new AABB(spot).inflate(OUTSET), cam, 0.35F, 0.92F, 0.40F, 0.9F);
            }
        }
        // Ours alone: the game's own batches of entities are still open at this stage, and it ends them in its order.
        buffers.endLastBatch();

        drawGhosts(pictures, event.getModelViewMatrix(), cam, event.getProjectionMatrix());
        inSight = pictures;
    }

    /**
     * What is in the way (red) and what a rebuild takes down (amber), over everything: baked
     * like the ghosts, one buffer per preview rebuilt when the set changes, since a shrink of the
     * biggest array marks eight thousand blocks.
     */
    private static void drawMarks(List<Picture> pictures, Matrix4f view, Vec3 cam, Matrix4f projection) {
        boolean any = false;
        for (Picture picture : pictures) {
            any |= picture.marks != null;
        }
        if (!any) {
            return;
        }
        RenderType type = ModRenderTypes.FILLED_SEE_THROUGH;
        type.setupRenderState();
        ShaderInstance shader = RenderSystem.getShader();
        if (shader != null) {
            for (Picture picture : pictures) {
                picture.drawMarks(view, cam, projection, shader);
            }
        }
        VertexBuffer.unbind();
        type.clearRenderState();
    }

    /**
     * Every baked mesh, in one pass: the render state is set up once and the buffers are drawn
     * where they were baked, each translated from its own corner to the camera.
     */
    private static void drawGhosts(List<Picture> pictures, Matrix4f view, Vec3 cam, Matrix4f projection) {
        boolean any = false;
        for (Picture picture : pictures) {
            any |= picture.mesh != null;
        }
        if (!any) {
            return;
        }
        RenderType type = Sheets.translucentCullBlockSheet();
        type.setupRenderState();
        ShaderInstance shader = RenderSystem.getShader();
        if (shader != null) {
            for (Picture picture : pictures) {
                picture.drawGhosts(view, cam, projection, shader);
            }
        }
        VertexBuffer.unbind();
        type.clearRenderState();
    }

    /** Close and drop every picture whose preview is gone; {@code null} clears the lot. */
    private static void forget(@Nullable Map<BlockPos, MultiblockPreview.Size> shown) {
        if (shown == null) {
            SHELLS.clear();
            inSight = List.of();
        }
        if (PICTURES.isEmpty()) {
            return;
        }
        Iterator<Map.Entry<BlockPos, Picture>> kept = PICTURES.entrySet().iterator();
        while (kept.hasNext()) {
            Map.Entry<BlockPos, Picture> entry = kept.next();
            if (shown == null || !shown.containsKey(entry.getKey())) {
                close(entry.getValue());
                kept.remove();
            }
        }
    }

    private static void close(@Nullable Picture picture) {
        if (picture != null) {
            picture.close();
        }
    }

    /**
     * Whether a spot is close enough to be worth a line box of its own.
     *
     * <p>The green hatch frames are the one thing still drawn a box at a time, and the biggest
     * array's shell is nearly four thousand of them. A player places a hatch in front of them.
     */
    private static boolean worthDrawing(Vec3 cam, BlockPos pos) {
        double dx = pos.getX() + 0.5 - cam.x;
        double dy = pos.getY() + 0.5 - cam.y;
        double dz = pos.getZ() + 0.5 - cam.z;
        return dx * dx + dy * dy + dz * dz <= DRAW_RANGE * DRAW_RANGE;
    }

    /** The hatch in the player's hands, main hand first, or null. */
    private static @Nullable HatchBlock heldHatch(LocalPlayer player) {
        for (ItemStack stack : List.of(player.getMainHandItem(), player.getOffhandItem())) {
            if (stack.getItem() instanceof BlockItem item && item.getBlock() instanceof HatchBlock hatch) {
                return hatch;
            }
        }
        return null;
    }

    /**
     * Every place in a standing structure a hatch may go (the shell, the controller's own spot
     * aside), and every place it is built of (the shell and its special spots: what a rebuild
     * may take down). Worked out when the structure changes and not again — the array's box is
     * fifty-seven thousand positions and this ran on every frame a hatch was in hand.
     */
    private static Shell shellOf(MultiblockControllerBlockEntity controller,
                                 MultiblockControllerBlockEntity.Structure box) {
        Shell cached = SHELLS.get(controller.getBlockPos());
        if (cached != null && cached.min.equals(box.min()) && cached.max.equals(box.max())) {
            return cached;
        }
        BlockPos at = controller.getBlockPos();
        List<BlockPos> spots = new ArrayList<>();
        List<BlockPos> own = new ArrayList<>();
        for (BlockPos pos : BlockPos.betweenClosed(box.min(), box.max())) {
            if (pos.equals(at)) {
                continue;
            }
            Requirement need = controller.requirementAt(box.min(), box.max(), pos);
            if (need == Requirement.SHELL) {
                spots.add(pos.immutable());
            }
            if (need == Requirement.SHELL || need == Requirement.SPECIAL) {
                own.add(pos.immutable());
            }
        }
        Shell shell = new Shell(box.min(), box.max(), spots, own);
        SHELLS.put(at, shell);
        return shell;
    }

    /** A standing structure's shell spots and the spots it is built of, kept until the structure is a different one. */
    private static final class Shell {
        private final BlockPos min;
        private final BlockPos max;
        private final List<BlockPos> spots;
        private final List<BlockPos> own;
        private final Near near;

        private Shell(BlockPos min, BlockPos max, List<BlockPos> spots, List<BlockPos> own) {
            this.min = min;
            this.max = max;
            this.spots = spots;
            this.own = own;
            this.near = new Near(spots);
        }

        private void collect(Vec3 cam, List<BlockPos> into) {
            into.addAll(near.of(cam));
        }
    }

    /**
     * The spots of a list within drawing range of the camera, worked out again only when the
     * camera is in another block: walking a deck of thousands of spots every frame for the two
     * hundred worth a frame was most of what a hatch in hand cost.
     */
    private static final class Near {
        private final List<BlockPos> all;
        private @Nullable BlockPos at;
        private List<BlockPos> found = List.of();

        private Near(List<BlockPos> all) {
            this.all = all;
        }

        private List<BlockPos> of(Vec3 cam) {
            BlockPos here = BlockPos.containing(cam);
            if (!here.equals(at)) {
                at = here;
                List<BlockPos> close = new ArrayList<>();
                for (BlockPos pos : all) {
                    if (worthDrawing(cam, pos)) {
                        close.add(pos);
                    }
                }
                found = close;
            }
            return found;
        }
    }

    /** One position the structure cares about, and what it wants there; {@code null} for interior air. */
    private record Spot(BlockPos pos, Requirement need, @Nullable Block wanted) {
    }

    /**
     * What one preview looks like: its shape, what the world has under it, and the baked ghosts.
     *
     * <p>The shape is worked out when the size changes and the world re-read on a clock; the mesh
     * is rebuilt only when the set of missing blocks changes, which is the expensive part and the
     * one thing a player's own building actually changes.
     */
    private static final class Picture {
        private final BlockPos at;
        private @Nullable MultiblockPreview.Size size;
        private BlockPos min = BlockPos.ZERO;
        private BlockPos max = BlockPos.ZERO;
        private List<Spot> shape = List.of();
        private List<BlockPos> shell = List.of();
        private final List<BlockPos> wrong = new ArrayList<>();
        /** Blocks of the standing structure a rebuild to this size takes down. */
        private final List<BlockPos> down = new ArrayList<>();
        private final List<BlockPos> floor = new ArrayList<>();
        private @Nullable VertexBuffer mesh;
        /** The red and amber boxes, baked; {@code markedHash} is what the last bake was of. */
        private @Nullable VertexBuffer marks;
        private long markedHash;
        /**
         * A verdict per spot, good while the block there is the same state: the geometry behind
         * "is this right" runs only where something changed, not eight thousand times a read.
         */
        private BlockState[] seen = new BlockState[0];
        private byte[] verdict = new byte[0];
        /** The same for the standing structure's own blocks: whether each comes down for this size. */
        private BlockState[] ownSeen = new BlockState[0];
        private boolean[] ownDown = new boolean[0];
        private @Nullable Object standingKey;
        /** The boxes that share a wall with the standing one, as of the last look. */
        private List<MultiblockControllerBlockEntity> beside = List.of();
        /** The controllers of the boxes that stand where the picture is. */
        private List<MultiblockControllerBlockEntity> around = List.of();
        private Near nearShell = new Near(List.of());
        private boolean started;
        private @Nullable MultiblockControllerBlockEntity.Structure startedWith;
        private boolean seenUnformed;
        /** What the last bake was of; a change here is the only thing that pays for another. */
        private long baked;
        private long checkedAt;
        private @Nullable net.minecraft.network.chat.Component label;

        private Picture(BlockPos at) {
            this.at = at;
        }

        /**
         * A picture switched on before the box stood is done when it stands; one switched on over
         * a standing box (the resize popover's) is done once another box stands, or the same one again
         * after it had come apart, and stays up while the rebuild runs.
         */
        private boolean done(MultiblockControllerBlockEntity controller) {
            MultiblockControllerBlockEntity.Structure box = controller.structure();
            if (!started) {
                started = true;
                startedWith = box;
            }
            if (box == null) {
                seenUnformed = true;
                return false;
            }
            return startedWith == null || seenUnformed || !box.spansTheSameAs(startedWith);
        }

        /** Whether a block is the standing structure's own and no other box's: shown amber as coming down, never red as in the way. */
        private boolean standingOwn(MultiblockControllerBlockEntity controller, BlockPos pos, BlockState there) {
            MultiblockControllerBlockEntity.Structure standing = controller.structure();
            return standing != null && standing.contains(pos) && controller.aloneIn(standing, beside, pos, there);
        }

        private void refresh(Level level, MultiblockControllerBlockEntity controller,
                             MultiblockPreview.Size wanted, long now) {
            BlockPos[] corners = controller.bounds(wanted.width(), wanted.height(), wanted.depth());
            if (!wanted.equals(size) || !corners[0].equals(min) || !corners[1].equals(max)) {
                size = wanted;
                min = corners[0];
                max = corners[1];
                label = controller.previewLabel(wanted.width(), wanted.height(), wanted.depth());
                shape = shapeOf(controller, min, max);
                shell = shape.stream().filter(spot -> spot.need() == Requirement.SHELL).map(Spot::pos).toList();
                nearShell = new Near(shell);
                seen = new BlockState[shape.size()];
                verdict = new byte[shape.size()];
                java.util.Arrays.fill(ownSeen, null);
                // Due now. Never a sentinel: game time minus Long.MIN_VALUE wraps, and a wrapped
                // difference is negative, which reads as "checked a moment ago" and never reads at all.
                checkedAt = now - CHECK_INTERVAL;
            }
            if (now - checkedAt < CHECK_INTERVAL) {
                return;
            }
            checkedAt = now;
            read(level, controller);
        }

        /** Which positions the structure cares about, and what it wants at each. Fixed per size. */
        private static List<Spot> shapeOf(MultiblockControllerBlockEntity controller, BlockPos min, BlockPos max) {
            BlockPos at = controller.getBlockPos();
            List<Spot> spots = new ArrayList<>();
            for (BlockPos pos : BlockPos.betweenClosed(min, max)) {
                if (pos.equals(at)) {
                    continue;
                }
                Requirement need = controller.requirementAt(min, max, pos);
                if (need == Requirement.FREE) {
                    continue;
                }
                Block block = need == Requirement.SHELL
                        ? controller.shellCasing()
                        : need == Requirement.SPECIAL ? controller.specialCasing(min, max, pos) : null;
                if (need != Requirement.INTERIOR && block == null) {
                    continue;
                }
                spots.add(new Spot(pos.immutable(), need, block));
            }
            return spots;
        }

        private static final byte RIGHT = 0;
        private static final byte MISSING = 1;
        private static final byte WRONG = 2;
        private static final byte FLOOR = 3;
        private static final byte OWN = 4;

        /**
         * What the world has at those positions now, and a bake if what is missing or marked has
         * changed. A verdict holds while the block at a spot is the same state and is thrown away
         * when the box under the picture or one beside it forms or comes apart, since what is "its own" changes
         * with that.
         */
        private void read(Level level, MultiblockControllerBlockEntity controller) {
            wrong.clear();
            floor.clear();
            down.clear();
            MultiblockControllerBlockEntity.Structure standing = controller.structure();
            beside = standing == null ? List.of() : controller.standingIn(level, standing);
            around = controller.standingIn(level, new MultiblockControllerBlockEntity.Structure(min, max, List.of(), List.of()));
            List<MultiblockControllerBlockEntity.Structure> key = new ArrayList<>();
            key.add(standing);
            beside.forEach(other -> key.add(other.structure()));
            around.forEach(other -> key.add(other.structure()));
            if (!java.util.Objects.equals(key, standingKey)) {
                standingKey = key;
                java.util.Arrays.fill(seen, null);
                java.util.Arrays.fill(ownSeen, null);
            }
            List<Spot> missing = new ArrayList<>();
            long fresh = 1;
            long marked = 1;
            for (int i = 0; i < shape.size(); i++) {
                Spot spot = shape.get(i);
                BlockPos pos = spot.pos();
                BlockState there = level.getBlockState(pos);
                if (there != seen[i]) {
                    seen[i] = there;
                    verdict[i] = judge(controller, spot, there);
                }
                switch (verdict[i]) {
                    case MISSING -> {
                        missing.add(spot);
                        fresh = fresh * 31 + pos.hashCode();
                    }
                    case WRONG -> {
                        wrong.add(pos);
                        marked = marked * 31 + pos.hashCode();
                    }
                    case FLOOR -> floor.add(pos);
                    default -> {
                    }
                }
            }
            // What a rebuild to this size takes down: the standing structure's own blocks the
            // shape does not want where they are, the ones outside its box included (a shrink).
            // The positions are the structure's, cached with it (the array's is eight thousand);
            // the verdict per block state is kept the same way as above.
            // What a smaller box would leave to run out is in the way; what its walls would go over is red already.
            for (BlockPos pos : controller.pouredWhereNoFloorIs(level, min, max)) {
                if (!wrong.contains(pos)) {
                    wrong.add(pos);
                    marked = marked * 31 + pos.hashCode();
                }
            }
            if (standing != null) {
                List<BlockPos> own = shellOf(controller, standing).own;
                if (ownSeen.length != own.size()) {
                    ownSeen = new BlockState[own.size()];
                    ownDown = new boolean[own.size()];
                }
                for (int i = 0; i < own.size(); i++) {
                    BlockPos pos = own.get(i);
                    BlockState there = level.getBlockState(pos);
                    if (there != ownSeen[i]) {
                        ownSeen[i] = there;
                        ownDown[i] = controller.aloneIn(standing, beside, pos, there)
                                && !controller.keepsInRebuild(min, max, pos, there);
                    }
                    if (ownDown[i]) {
                        down.add(pos);
                        marked = marked * 31 + pos.hashCode() * 7L;
                    }
                }
            }
            if (fresh != baked || (mesh == null && !missing.isEmpty())) {
                baked = fresh;
                bake(level, missing);
            }
            if (marked != markedHash || (marks == null && !(wrong.isEmpty() && down.isEmpty()))) {
                markedHash = marked;
                bakeMarks();
            }
        }

        /** One spot's verdict for the block standing there. */
        private byte judge(MultiblockControllerBlockEntity controller, Spot spot, BlockState there) {
            BlockPos pos = spot.pos();
            if (spot.need() == Requirement.INTERIOR) {
                boolean isFloor = pos.getY() == min.getY() + 1;
                if (!controller.interiorAccepts(pos, there, isFloor)) {
                    return standingOwn(controller, pos, there) ? OWN : WRONG;
                }
                return isFloor && there.isAir() && controller.floorTakesFluid() ? FLOOR : RIGHT;
            }
            if (controller.isRight(min, max, pos, there, around)) {
                return RIGHT;
            }
            if (there.isAir()) {
                return MISSING;
            }
            return standingOwn(controller, pos, there) ? OWN : WRONG;
        }

        /** The red and amber boxes into one buffer, relative to the box's corner like the ghosts. */
        private void bakeMarks() {
            if (marks != null) {
                marks.close();
                marks = null;
            }
            if (wrong.isEmpty() && down.isEmpty()) {
                return;
            }
            RenderType type = ModRenderTypes.FILLED_SEE_THROUGH;
            PoseStack pose = new PoseStack();
            try (ByteBufferBuilder bytes = new ByteBufferBuilder(type.bufferSize())) {
                BufferBuilder builder = new BufferBuilder(bytes, VertexFormat.Mode.TRIANGLE_STRIP, type.format());
                for (BlockPos pos : wrong) {
                    mark(pose, builder, pos, WRONG_RED, WRONG_GREEN, WRONG_BLUE);
                }
                for (BlockPos pos : down) {
                    mark(pose, builder, pos, DOWN_RED, DOWN_GREEN, DOWN_BLUE);
                }
                MeshData data = builder.build();
                if (data == null) {
                    return;
                }
                VertexBuffer buffer = new VertexBuffer(VertexBuffer.Usage.STATIC);
                buffer.bind();
                buffer.upload(data);
                VertexBuffer.unbind();
                marks = buffer;
            }
        }

        private void mark(PoseStack pose, VertexConsumer into, BlockPos pos, float red, float green, float blue) {
            double x = pos.getX() - min.getX();
            double y = pos.getY() - min.getY();
            double z = pos.getZ() - min.getZ();
            LevelRenderer.addChainedFilledBoxVertices(pose, into,
                    x + INSET, y + INSET, z + INSET, x + 1 - INSET, y + 1 - INSET, z + 1 - INSET,
                    red, green, blue, ALPHA);
        }

        private void drawMarks(Matrix4f view, Vec3 cam, Matrix4f projection, ShaderInstance shader) {
            if (marks == null) {
                return;
            }
            Matrix4f model = new Matrix4f(view).translate(
                    (float) (min.getX() - cam.x), (float) (min.getY() - cam.y), (float) (min.getZ() - cam.z));
            marks.bind();
            marks.drawWithShader(model, projection, shader);
        }

        /**
         * Every missing block's own model, once, into one buffer.
         *
         * <p>Positions are baked relative to the box's corner, so the mesh outlives the camera
         * moving and the draw is one translation. The light is read where each block would stand,
         * which is as true as a chunk mesh's and as stale.
         */
        private void bake(Level level, List<Spot> missing) {
            if (mesh != null) {
                mesh.close();
                mesh = null;
            }
            if (missing.isEmpty()) {
                return;
            }
            RenderType type = Sheets.translucentCullBlockSheet();
            BlockRenderDispatcher dispatcher = Minecraft.getInstance().getBlockRenderer();
            PoseStack pose = new PoseStack();
            try (ByteBufferBuilder bytes = new ByteBufferBuilder(type.bufferSize())) {
                BufferBuilder builder = new BufferBuilder(bytes, VertexFormat.Mode.QUADS, type.format());
                VertexConsumer ghost = new Ghost(builder, GHOST_ALPHA);
                for (Spot spot : missing) {
                    BlockPos pos = spot.pos();
                    BlockState state = spot.wanted().defaultBlockState();
                    pose.pushPose();
                    pose.translate(pos.getX() - min.getX(), pos.getY() - min.getY(), pos.getZ() - min.getZ());
                    dispatcher.getModelRenderer().renderModel(pose.last(), ghost, state,
                            dispatcher.getBlockModel(state), 1.0F, 1.0F, 1.0F,
                            LevelRenderer.getLightColor(level, pos), OverlayTexture.NO_OVERLAY, ModelData.EMPTY, null);
                    pose.popPose();
                }
                MeshData data = builder.build();
                if (data == null) {
                    return;
                }
                VertexBuffer buffer = new VertexBuffer(VertexBuffer.Usage.STATIC);
                buffer.bind();
                buffer.upload(data);
                VertexBuffer.unbind();
                mesh = buffer;
            }
        }

        /**
         * The mesh where it was baked, in the world.
         *
         * <p>The matrix is the camera's own ({@link RenderLevelStageEvent#getModelViewMatrix()})
         * with the box's corner translated in, which is exactly how vanilla draws a chunk section.
         * The event's {@code PoseStack} is a fresh identity one — geometry drawn against it lands
         * in view space and rides the camera, which is what it did.
         */
        private void drawGhosts(Matrix4f view, Vec3 cam, Matrix4f projection, ShaderInstance shader) {
            if (mesh == null) {
                return;
            }
            Matrix4f model = new Matrix4f(view).translate(
                    (float) (min.getX() - cam.x), (float) (min.getY() - cam.y), (float) (min.getZ() - cam.z));
            mesh.bind();
            mesh.drawWithShader(model, projection, shader);
        }

        /** The floor slabs, the outline and the label: a handful of quads, cheap enough per frame. */
        private void drawTiles(PoseStack pose, MultiBufferSource buffers, Camera camera, Vec3 cam) {
            for (BlockPos pos : floor) {
                FromTheEye.filled(pose, buffers, new AABB(pos.getX() + INSET, pos.getY() + INSET, pos.getZ() + INSET,
                                pos.getX() + 1 - INSET, pos.getY() + 0.2 - INSET, pos.getZ() + 1 - INSET), cam,
                        ((FLOOR >> 16) & 0xFF) / 255.0F, ((FLOOR >> 8) & 0xFF) / 255.0F,
                        (FLOOR & 0xFF) / 255.0F, ALPHA);
            }
            VertexConsumer lines = buffers.getBuffer(RenderType.lines());
            AABB outline = AABB.encapsulatingFullBlocks(min, max).inflate(0.01);
            FromTheEye.edges(pose, lines, outline, cam, 1.0F, 1.0F, 1.0F, 0.8F);
            if (label != null) {
                Vec3 labelAt = new Vec3(outline.getCenter().x, outline.maxY + 0.5, outline.getCenter().z);
                LinkOverlayRenderer.label(pose, buffers, Minecraft.getInstance().font, camera, cam, labelAt,
                        label, 0xFFFFFFFF, net.minecraft.client.gui.Font.DisplayMode.NORMAL);
            }
        }

        private void collectHatchSpots(Vec3 cam, List<BlockPos> into) {
            into.addAll(nearShell.of(cam));
        }

        private void close() {
            if (mesh != null) {
                mesh.close();
                mesh = null;
            }
            if (marks != null) {
                marks.close();
                marks = null;
            }
        }

        @Override
        public String toString() {
            return "preview at " + at;
        }
    }

    /** Hands every vertex on as it is, but for the alpha, which the block renderer hard-codes to full. */
    private record Ghost(VertexConsumer target, int alpha) implements VertexConsumer {
        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            target.addVertex(x, y, z);
            return this;
        }

        @Override
        public VertexConsumer setColor(int red, int green, int blue, int ignored) {
            target.setColor(red, green, blue, alpha);
            return this;
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            target.setUv(u, v);
            return this;
        }

        @Override
        public VertexConsumer setUv1(int u, int v) {
            target.setUv1(u, v);
            return this;
        }

        @Override
        public VertexConsumer setUv2(int u, int v) {
            target.setUv2(u, v);
            return this;
        }

        @Override
        public VertexConsumer setNormal(float x, float y, float z) {
            target.setNormal(x, y, z);
            return this;
        }
    }
}
