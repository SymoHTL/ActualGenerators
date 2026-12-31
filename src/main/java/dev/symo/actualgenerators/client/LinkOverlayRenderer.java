package dev.symo.actualgenerators.client;

import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.core.BlockPos;
import net.minecraft.util.profiling.ProfilerFiller;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.config.ClientConfig;
import dev.symo.actualgenerators.item.LinkingToolItem;
import dev.symo.actualgenerators.logistics.EnergyInjectorBlockEntity;
import dev.symo.actualgenerators.logistics.LogicPadBlock;
import dev.symo.actualgenerators.logistics.LogicPadBlockEntity;
import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.logistics.PadLook;
import dev.symo.actualgenerators.logistics.PadOverlayLayout;
import dev.symo.actualgenerators.menu.WindowColours;
import net.minecraft.Util;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.function.DoubleFunction;
import java.util.stream.IntStream;

/**
 * What a held linking tool shows: a box round every pad and injector in view with the name of its
 * network and the pad's label; the centre of each network and a line from it to each pad; and the
 * network's reach, the sphere a pad has to stand inside, drawn as a globe (none for a network that
 * reaches its whole dimension or every one).
 * Each of the three is a switch in the client config, flipped by crouching with the tool
 * ({@link LinkOverlayOptionsScreen}), and a fourth says whether pads, centres and lines show
 * through walls. The globe never does: a sphere drawn over everything from the inside is a
 * screenful of lines, so the world hides it, and inside a base it is out of the way.
 *
 * <p>One thing is drawn tool or no tool: a block the network overview was asked to find
 * ({@link #highlight}) flashes red through walls until its time is up.
 *
 * <p>Everything drawn comes off the block entities the client already has loaded, which register
 * themselves as they load, so this never scans a chunk.
 *
 * <p>It is written down once a frame and sent at two moments ({@link WorldStages}): what a wall hides
 * before the game's glass and water, what shows through walls after them. Through walls takes more
 * than a see-through render type. NeoForge fires the translucent stage from inside the
 * section-layer pass, before that layer has cleared its state, so the depth test is still on when
 * this runs; and {@code RenderStateShard.NO_DEPTH_TEST}, which the font's see-through types have, is a shard that
 * does nothing in setup (only the other depth shards touch the GL state). The depth test has to
 * be switched off here, by hand, round the see-through text, and switched back on after.
 */
@EventBusSubscriber(modid = ActualGenerators.MODID, value = Dist.CLIENT)
public final class LinkOverlayRenderer {
    /** How far out pads are drawn. Past this a label is unreadable anyway. */
    private static final double DRAW_DISTANCE = 64;
    private static final int UNLINKED = WindowColours.INK_UNLIT;
    private static final int PAD_LABEL = WindowColours.TEXT_NAME;
    private static final int SEGMENTS = 64;
    /** How far the lines beside a pad or an injector stand out of its block at the most: half a name of wide letters, or three lines. */
    private static final double LABEL_REACH = 4;
    /** Of one line of {@link #GLOBE}: its two ends and the way it goes, three numbers each. */
    private static final int LINE = 9;
    /** The lines of a globe of radius one, worked out once. */
    private static final double[] GLOBE = globe();
    /** How long a block found from the overview flashes, and how fast. */
    private static final long HIGHLIGHT_MILLIS = 7_500;
    private static final long FLASH_MILLIS = 250;
    /**
     * Lines and text on buffer sources of their own. The shared source cannot carry them: its one
     * shared buffer holds a single line type at a time, so asking it for the see-through lines ended
     * the solid ones mid-sphere ("Not building!" on the first frame); and the see-through ones wait
     * for the next stage, while the game empties the shared source in between.
     */
    private static final MultiBufferSource.BufferSource SOLID_LINES = MultiBufferSource.immediate(new ByteBufferBuilder(1 << 16));
    private static final MultiBufferSource.BufferSource SOLID_TEXT = MultiBufferSource.immediate(new ByteBufferBuilder(4096));
    private static final MultiBufferSource.BufferSource THROUGH_LINES = MultiBufferSource.immediate(new ByteBufferBuilder(1 << 14));
    private static final MultiBufferSource.BufferSource THROUGH_TEXT = MultiBufferSource.immediate(new ByteBufferBuilder(4096));
    /** The names and triangles of this frame that are seen through walls. */
    private static final List<Tag> THROUGH_LABELS = new ArrayList<>();
    /** Whether anything of this frame waits to be drawn through walls. */
    private static boolean waiting;
    /** Blocks the overview asked to be found, each with the moment it stops flashing. */
    private static final List<Highlight> HIGHLIGHTS = new ArrayList<>();

    private LinkOverlayRenderer() {
    }

    private record Highlight(GlobalPos at, long until) {
    }

    /** Flashes the block red through walls for a while, so a pad or injector picked off the overview can be found. */
    public static void highlight(GlobalPos at) {
        HIGHLIGHTS.removeIf(highlight -> highlight.at.equals(at));
        HIGHLIGHTS.add(new Highlight(at, Util.getMillis() + HIGHLIGHT_MILLIS));
    }

    /** What flashed in the world that is left does not flash in the next one. */
    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        HIGHLIGHTS.clear();
    }

    /** Whether the block is still being flashed. */
    public static boolean isHighlighted(GlobalPos at) {
        long now = Util.getMillis();
        for (Highlight highlight : HIGHLIGHTS) {
            if (highlight.until > now && highlight.at.equals(at)) {
                return true;
            }
        }
        return false;
    }

    /** Whether a flash is in its lit phase right now, so a screen's marker blinks in step with the block. */
    public static boolean flashOn() {
        return (Util.getMillis() / FLASH_MILLIS) % 2 == 0;
    }

    /** A network as seen from here: its name, its colour, its centre, and where its pads in view are. */
    private static final class Seen {
        final String name;
        final Component title;
        final int colour;
        /** The colour its name is written in: a dark one is taken towards white. */
        final int ink;
        final Vec3 center;
        final boolean centerIsHere;
        final List<Vec3> pads = new ArrayList<>();
        /**
         * The network's reach as its pads report it: one radius, two only for the moment a refit is
         * still reaching the client's copies of the pads.
         */
        final Set<Integer> ranges = new TreeSet<>();

        Seen(PadFace face, Level level) {
            name = face.networkName();
            title = Component.literal(name);
            colour = Chrome.networkColour(face.networkColour());
            ink = nameInk(colour);
            center = face.networkCenter();
            centerIsHere = level.dimension().equals(face.networkHome());
        }
    }

    static void before(RenderLevelStageEvent event) {
        ProfilerFiller profiler = Minecraft.getInstance().getProfiler();
        profiler.push("actualgenerators_link_overlay");
        try {
            render(event);
        } finally {
            profiler.pop();
        }
    }

    /** The highlights always, the overlay's lines and names when asked. */
    static void throughWalls(RenderLevelStageEvent event) {
        if (!waiting) {
            return;
        }
        waiting = false;
        THROUGH_LINES.endBatch();
        RenderSystem.disableDepthTest();
        draw(THROUGH_LABELS, THROUGH_TEXT, Font.DisplayMode.SEE_THROUGH);
        THROUGH_TEXT.endBatch();
        RenderSystem.enableDepthTest();
        THROUGH_LABELS.clear();
    }

    private static void render(RenderLevelStageEvent event) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        Level level = minecraft.level;
        if (player == null || level == null) {
            return;
        }
        long now = Util.getMillis();
        HIGHLIGHTS.removeIf(highlight -> highlight.until <= now);
        boolean tool = holdingTool(player);
        boolean showPads = tool && ClientConfig.get(ClientConfig.OVERLAY_PADS);
        boolean showLines = tool && ClientConfig.get(ClientConfig.OVERLAY_LINES);
        boolean showReach = tool && ClientConfig.get(ClientConfig.OVERLAY_REACH);
        boolean throughWalls = ClientConfig.get(ClientConfig.OVERLAY_THROUGH_WALLS);
        boolean overlay = showPads || showLines || showReach;
        if (!overlay && HIGHLIGHTS.isEmpty()) {
            return;
        }

        Camera camera = event.getCamera();
        Vec3 cam = camera.getPosition();
        PoseStack pose = event.getPoseStack();
        // Of a frame that never came to its glass: sent now, or it would pile up here.
        THROUGH_LINES.endBatch();
        THROUGH_LABELS.clear();
        waiting = true;
        VertexConsumer solid = SOLID_LINES.getBuffer(RenderType.lines());
        VertexConsumer lines = throughWalls ? THROUGH_LINES.getBuffer(ModRenderTypes.LINES_SEE_THROUGH) : solid;
        MultiBufferSource.BufferSource text = throughWalls ? THROUGH_TEXT : SOLID_TEXT;
        Font.DisplayMode mode = throughWalls ? Font.DisplayMode.SEE_THROUGH : Font.DisplayMode.NORMAL;
        Map<UUID, Seen> networks = new HashMap<>();
        List<Tag> labels = new ArrayList<>();
        List<Tag> reachLabels = new ArrayList<>();
        Font font = minecraft.font;

        if (overlay) {
            drawOverlay(level, event.getFrustum(), cam, camera, pose, solid, lines, text, mode, font, networks, labels, reachLabels,
                    showPads, showLines, showReach);
        }
        // The overview's finds: a red box, through walls, on for a quarter second and off for the next.
        if (!HIGHLIGHTS.isEmpty() && flashOn()) {
            VertexConsumer through = THROUGH_LINES.getBuffer(ModRenderTypes.LINES_SEE_THROUGH);
            for (Highlight highlight : HIGHLIGHTS) {
                if (highlight.at.dimension().equals(level.dimension())) {
                    FromTheEye.edges(pose, through, new AABB(highlight.at.pos()).inflate(0.03), cam, 1.0F, 0.2F, 0.2F, 1.0F);
                }
            }
        }

        // Hidden by the world: the reach always, the rest when the player asked for that.
        draw(reachLabels, SOLID_TEXT, Font.DisplayMode.NORMAL);
        if (throughWalls) {
            THROUGH_LABELS.addAll(labels);
        } else {
            draw(labels, SOLID_TEXT, Font.DisplayMode.NORMAL);
        }
        SOLID_LINES.endBatch();
        SOLID_TEXT.endBatch();
    }

    /** The held tool's overlay: pads and injectors with names and labels, centres with lines, reach globes. */
    private static void drawOverlay(Level level, Frustum frustum, Vec3 cam, Camera camera, PoseStack pose, VertexConsumer solid,
                                    VertexConsumer lines, MultiBufferSource text, Font.DisplayMode mode, Font font,
                                    Map<UUID, Seen> networks, List<Tag> labels, List<Tag> reachLabels,
                                    boolean showPads, boolean showLines, boolean showReach) {
        List<Tag> arrows = new ArrayList<>();
        for (LogicPadBlockEntity padBlock : LogicPadBlockEntity.clientPads()) {
            if (padBlock.getLevel() != level || !padBlock.getBlockPos().closerToCenterThan(cam, DRAW_DISTANCE)) {
                continue;
            }
            // One behind the player counts for its network's lines and globe and is not drawn itself.
            boolean drawn = showPads && inSight(frustum, padBlock.getBlockPos());
            for (PadFace face : padBlock.faces()) {
                AABB plate = LogicPadBlock.shape(face.direction()).bounds().move(padBlock.getBlockPos()).inflate(0.01);
                UUID id = face.networkId();
                int colour = id == null ? UNLINKED : Chrome.networkColour(face.networkColour());
                Vec3 at = plate.getCenter();
                Seen seen = id == null ? null : networks.computeIfAbsent(id, key -> new Seen(face, level));
                if (seen != null) {
                    seen.pads.add(at);
                    if (!face.reach().wholeDimension()) {
                        seen.ranges.add(face.range());
                    }
                }
                if (!drawn) {
                    continue;
                }
                FromTheEye.edges(pose, lines, plate, cam, red(colour), green(colour), blue(colour), 1.0F);
                // The name, what the pad does (a column a channel) and its label, top to bottom,
                // as a stack clear of the plate: where each line stands is PadOverlayLayout's.
                PadLook look = face.look();
                boolean does = look.channels() != 0;
                String padLabel = face.label();
                int count = (seen != null ? 1 : 0) + (does ? 1 : 0) + (padLabel.isEmpty() ? 0 : 1);
                int line = 0;
                if (seen != null) {
                    Vec3 nameAt = PadOverlayLayout.line(plate, face.direction(), line++, count);
                    labels.add(words(pose, text, font, camera, cam, nameAt, seen.title, seen.ink, mode));
                }
                if (does) {
                    Vec3 arrowsAt = PadOverlayLayout.line(plate, face.direction(), line++, count);
                    boolean dim = id == null || face.paused();
                    arrows.add(plates -> arrows(pose, text, camera, cam, arrowsAt, look, dim, mode, plates));
                }
                if (!padLabel.isEmpty()) {
                    Vec3 labelAt = PadOverlayLayout.line(plate, face.direction(), line, count);
                    labels.add(words(pose, text, font, camera, cam, labelAt, Component.literal(padLabel), PAD_LABEL, mode));
                }
            }
        }
        // Injectors are drawn and named, but they are not pads: they take no part in the centre.
        if (showPads) {
            for (EnergyInjectorBlockEntity injector : EnergyInjectorBlockEntity.clientInjectors()) {
                if (injector.getLevel() != level || !injector.getBlockPos().closerToCenterThan(cam, DRAW_DISTANCE)
                        || !inSight(frustum, injector.getBlockPos())) {
                    continue;
                }
                boolean linked = injector.isLinked();
                int colour = linked ? Chrome.networkColour(injector.networkColour()) : UNLINKED;
                AABB box = new AABB(injector.getBlockPos()).inflate(0.01);
                FromTheEye.edges(pose, lines, box, cam, red(colour), green(colour), blue(colour), 1.0F);
                if (linked) {
                    Vec3 labelAt = box.getCenter().add(0, 0.8, 0);
                    labels.add(words(pose, text, font, camera, cam, labelAt, Component.literal(injector.networkName()), nameInk(colour), mode));
                }
            }
        }
        for (Seen seen : networks.values()) {
            if (!seen.centerIsHere) {
                continue;
            }
            int colour = seen.colour;
            Vec3 center = seen.center;
            if (showLines) {
                FromTheEye.edges(pose, lines, AABB.ofSize(center, 0.3, 0.3, 0.3), cam,
                        red(colour), green(colour), blue(colour), 1.0F);
                for (Vec3 pad : seen.pads) {
                    line(pose, lines, center.subtract(cam), pad.subtract(cam), colour);
                }
                Vec3 labelAt = center.add(0, 0.4, 0);
                labels.add(words(pose, text, font, camera, cam, labelAt,
                        Component.translatable("gui.actualgenerators.link.overlay.center", seen.name), seen.ink, mode));
            }
            if (showReach) {
                for (int range : seen.ranges) {
                    sphere(pose, solid, center.subtract(cam), range, colour);
                    Vec3 reachAt = center.add(0, range, 0);
                    reachLabels.add(words(pose, SOLID_TEXT, font, camera, cam, reachAt,
                            Component.translatable("gui.actualgenerators.link.overlay.reach", seen.name, Numbers.grouped(range)), seen.ink,
                            Font.DisplayMode.NORMAL));
                }
            }
        }
        // After every name, so the words are one batch and the triangles another.
        labels.addAll(arrows);
    }

    /** Whether a pad or an injector here, or a line beside it, can be in the picture: by the frustum the game leaves out its own blocks by. */
    private static boolean inSight(Frustum frustum, BlockPos pos) {
        return frustum.isVisible(new AABB(pos).inflate(LABEL_REACH));
    }

    private static boolean holdingTool(LocalPlayer player) {
        return player.getMainHandItem().getItem() instanceof LinkingToolItem
                || player.getOffhandItem().getItem() instanceof LinkingToolItem;
    }

    /** A line between two places, both counted from the eye. */
    private static void line(PoseStack pose, VertexConsumer buffer, Vec3 from, Vec3 to, int colour) {
        PoseStack.Pose last = pose.last();
        Vec3 along = to.subtract(from).normalize();
        buffer.addVertex(last, (float) from.x, (float) from.y, (float) from.z)
                .setColor(red(colour), green(colour), blue(colour), 1.0F)
                .setNormal(last, (float) along.x, (float) along.y, (float) along.z);
        buffer.addVertex(last, (float) to.x, (float) to.y, (float) to.z)
                .setColor(red(colour), green(colour), blue(colour), 1.0F)
                .setNormal(last, (float) along.x, (float) along.y, (float) along.z);
    }

    /**
     * The reach sphere as a globe: meridians every thirty degrees and parallels at nought, thirty
     * and sixty, so it reads as a sphere from inside as well as from outside. Its middle is counted from the eye.
     */
    private static void sphere(PoseStack pose, VertexConsumer buffer, Vec3 center, double radius, int colour) {
        PoseStack.Pose last = pose.last();
        float red = red(colour);
        float green = green(colour);
        float blue = blue(colour);
        for (int line = 0; line < GLOBE.length; line += LINE) {
            for (int end = line; end < line + 6; end += 3) {
                buffer.addVertex(last, (float) (center.x + GLOBE[end] * radius), (float) (center.y + GLOBE[end + 1] * radius),
                                (float) (center.z + GLOBE[end + 2] * radius))
                        .setColor(red, green, blue, 1.0F)
                        .setNormal(last, (float) GLOBE[line + 6], (float) GLOBE[line + 7], (float) GLOBE[line + 8]);
            }
        }
    }

    private static double[] globe() {
        List<Vec3> ends = new ArrayList<>();
        for (int step = 0; step < 6; step++) {
            double yaw = step * Math.PI / 6;
            ring(ends, angle -> new Vec3(Math.cos(angle) * Math.cos(yaw), Math.sin(angle), Math.cos(angle) * Math.sin(yaw)));
        }
        for (int step = -2; step <= 2; step++) {
            double pitch = step * Math.PI / 6;
            ring(ends, angle -> new Vec3(Math.cos(angle) * Math.cos(pitch), Math.sin(pitch), Math.sin(angle) * Math.cos(pitch)));
        }
        double[] lines = new double[ends.size() / 2 * LINE];
        for (int line = 0; line < lines.length / LINE; line++) {
            Vec3 from = ends.get(line * 2);
            Vec3 to = ends.get(line * 2 + 1);
            Vec3 along = to.subtract(from).normalize();
            int at = line * LINE;
            for (Vec3 three : List.of(from, to, along)) {
                lines[at++] = three.x;
                lines[at++] = three.y;
                lines[at++] = three.z;
            }
        }
        return lines;
    }

    /** One closed ring of the globe, both ends of every line of it, from a function of the angle round it. */
    private static void ring(List<Vec3> ends, DoubleFunction<Vec3> point) {
        Vec3 previous = point.apply(0);
        for (int step = 1; step <= SEGMENTS; step++) {
            Vec3 next = point.apply(step * (Math.PI * 2 / SEGMENTS));
            ends.add(previous);
            ends.add(next);
            previous = next;
        }
    }

    /**
     * A line of the overlay, drawn in two passes: its plate, then what stands on it.
     *
     * <p>The font's own background is a quad in the glyphs' batch, the game sorts a text
     * batch by distance from the camera, and through walls nothing tests depth: the plate
     * came out over every glyph farther from the eye than the plate's own middle, so part of
     * a line went dark as the crosshair moved off it, and the triangles' plate did the same
     * to the triangles. Every plate is drawn and sent before the first glyph or triangle is.
     */
    @FunctionalInterface
    private interface Tag {
        void draw(boolean plates);
    }

    /** Every plate of {@code tags}, sent; then their words and triangles, left for the caller's {@code endBatch}. */
    private static void draw(List<Tag> tags, MultiBufferSource.BufferSource buffers, Font.DisplayMode mode) {
        if (tags.isEmpty()) {
            return;
        }
        tags.forEach(tag -> tag.draw(true));
        buffers.endBatch(plateType(mode));
        tags.forEach(tag -> tag.draw(false));
    }

    private static RenderType plateType(Font.DisplayMode mode) {
        return mode == Font.DisplayMode.SEE_THROUGH ? RenderType.textBackgroundSeeThrough() : RenderType.textBackground();
    }

    /** One line on its own (the hologram's size): its plate, then its words, each its own render type. */
    static void label(PoseStack pose, MultiBufferSource buffers, Font font, Camera camera, Vec3 cam,
                      Vec3 at, Component text, int colour, Font.DisplayMode mode) {
        Tag words = words(pose, buffers, font, camera, cam, at, text, colour, mode);
        words.draw(true);
        words.draw(false);
    }

    /** A line of words for both passes, measured once. */
    private static Tag words(PoseStack pose, MultiBufferSource buffers, Font font, Camera camera, Vec3 cam,
                             Vec3 at, Component text, int colour, Font.DisplayMode mode) {
        float left = -font.width(text) / 2.0F;
        return plates -> words(pose, buffers, font, camera, cam, at, text, left, colour, mode, plates);
    }

    /** Starts a drawing that faces the camera at a place in the world, 50 of its units to a block; the caller pops the pose. */
    private static void faceCamera(PoseStack pose, Camera camera, Vec3 cam, Vec3 at) {
        pose.pushPose();
        pose.translate(at.x - cam.x, at.y - cam.y, at.z - cam.z);
        pose.mulPose(camera.rotation());
        pose.scale(0.02F, -0.02F, 0.02F);
    }

    /** A name tag's way of putting text in the world: faces the camera; through walls or not as asked. */
    private static void words(PoseStack pose, MultiBufferSource buffers, Font font, Camera camera, Vec3 cam,
                              Vec3 at, Component text, float x, int colour, Font.DisplayMode mode, boolean plates) {
        faceCamera(pose, camera, cam, at);
        Matrix4f matrix = pose.last().pose();
        if (plates) {
            // The box the font gives a background: a pixel round the line, behind it by as much.
            quad(matrix, buffers.getBuffer(plateType(mode)), x - 1, -1, -x + 1, 9, 0.01F, plateColour());
        } else {
            font.drawInBatch(text, x, 0, colour, false, matrix, buffers, mode, 0, LightTexture.FULL_BRIGHT);
        }
        pose.popPose();
    }

    /**
     * The dark plate behind a line of the overlay: never fainter than this, whatever the game's
     * text background is set to. A name tag's quarter was too faint to read a name over a pad's
     * ring and a lit machine.
     */
    private static final float PLATE_OPACITY = 0.6F;

    private static int plateColour() {
        float opacity = Math.max(Minecraft.getInstance().options.getBackgroundOpacity(0.25F), PLATE_OPACITY);
        return (int) (opacity * 255.0F) << 24;
    }
    /** A triangle is this wide and {@link #TRIANGLE_ROWS} tall, in a name tag's pixels. */
    private static final int TRIANGLE_WIDTH = 5;
    private static final int TRIANGLE_ROWS = 3;
    /** From one channel's column to the next. */
    private static final int COLUMN_STEP = TRIANGLE_WIDTH + 2;
    /** A channel's colour as it reads on a name tag's dark plate, and a network's as its name is written there. */
    private static final int[] MARKS = IntStream.range(0, PadFace.CHANNELS)
            .map(channel -> WindowColours.markInTheWorld(Chrome.channelColour(channel))).toArray();
    private static final Map<Integer, Integer> NAMES = new HashMap<>();

    private static int nameInk(int colour) {
        return NAMES.computeIfAbsent(colour, WindowColours::nameInTheWorld);
    }

    /** How much of its colour a triangle keeps on a pad that is paused or on no network yet. */
    private static final int DIM_ALPHA = 0x60;

    /**
     * What a pad does, the way a name tag is put in the world: a column a channel in the channel's
     * color, a triangle up where the pad sends on it and one down where it receives. Dim on a pad
     * that is paused, and on one that is on no network yet: what it would do. Drawn as quads, so no
     * font has to have the glyph: a plate in the plates' pass and three strips a triangle in the
     * pass after it.
     */
    private static void arrows(PoseStack pose, MultiBufferSource buffers, Camera camera, Vec3 cam, Vec3 at,
                               PadLook look, boolean dim, Font.DisplayMode mode, boolean plates) {
        int columns = Integer.bitCount(look.channels());
        if (columns == 0) {
            return;
        }
        faceCamera(pose, camera, cam, at);
        Matrix4f matrix = pose.last().pose();
        VertexConsumer quads = buffers.getBuffer(plateType(mode));
        float left = -(columns * COLUMN_STEP - 2) / 2.0F;
        if (plates) {
            // Behind the triangles by as much as a name tag's plate is behind its text.
            quad(matrix, quads, left - 2, -1, left + columns * COLUMN_STEP, TRIANGLE_ROWS * 2 + 2, 0.01F, plateColour());
            pose.popPose();
            return;
        }
        float x = left;
        for (int channel = 0; channel < PadFace.CHANNELS; channel++) {
            if (!look.sends(channel) && !look.receives(channel)) {
                continue;
            }
            int colour = (dim ? DIM_ALPHA : 0xFF) << 24 | WindowColours.rgb(MARKS[channel]);
            for (int row = 0; row < TRIANGLE_ROWS; row++) {
                // Row 0 is a triangle's point: one pixel, then three, then five.
                float inset = TRIANGLE_ROWS - 1 - row;
                if (look.sends(channel)) {
                    quad(matrix, quads, x + inset, row, x + TRIANGLE_WIDTH - inset, row + 1, 0, colour);
                }
                if (look.receives(channel)) {
                    float y = TRIANGLE_ROWS * 2 - row;
                    quad(matrix, quads, x + inset, y, x + TRIANGLE_WIDTH - inset, y + 1, 0, colour);
                }
            }
            x += COLUMN_STEP;
        }
        pose.popPose();
    }

    /** One flat quad of the overlay, its corners in the order a name tag's plate has them. */
    private static void quad(Matrix4f matrix, VertexConsumer quads, float minX, float minY, float maxX, float maxY,
                             float depth, int colour) {
        quads.addVertex(matrix, minX, maxY, depth).setColor(colour).setLight(LightTexture.FULL_BRIGHT);
        quads.addVertex(matrix, maxX, maxY, depth).setColor(colour).setLight(LightTexture.FULL_BRIGHT);
        quads.addVertex(matrix, maxX, minY, depth).setColor(colour).setLight(LightTexture.FULL_BRIGHT);
        quads.addVertex(matrix, minX, minY, depth).setColor(colour).setLight(LightTexture.FULL_BRIGHT);
    }

    private static float red(int colour) {
        return ((colour >> 16) & 0xFF) / 255.0F;
    }

    private static float green(int colour) {
        return ((colour >> 8) & 0xFF) / 255.0F;
    }

    private static float blue(int colour) {
        return (colour & 0xFF) / 255.0F;
    }
}
