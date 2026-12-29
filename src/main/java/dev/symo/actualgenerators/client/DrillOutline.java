package dev.symo.actualgenerators.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.item.gear.DrillReach;
import dev.symo.actualgenerators.item.gear.JoinedOutline;
import dev.symo.actualgenerators.item.gear.TuningDrillItem;
import it.unimi.dsi.fastutil.floats.FloatArrayList;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderHighlightEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * One outline round everything a Tuning Drill would take with the block looked at, and fainter where something is before it.
 *
 * <p>Cost: nothing without a drill in hand or in its one-block setting. A frame draws the lines that were found, twice: 28 for
 * nine blocks, 44 for twenty-five, and for the longest vein (128 with a Wide Field) at most 1,536. Which blocks go is worked out
 * when the look, the setting, a crouch, the crystal, a module or what the charge is good for changes, at most 128 x 26 blocks
 * looked at. Once a tick the blocks found are held against the world, one lookup each, and once a second the question is asked anew.
 */
@EventBusSubscriber(modid = ActualGenerators.MODID, value = Dist.CLIENT)
public final class DrillOutline {
    /** Ticks an answer is kept while none of its blocks changes: an ore that was set beside them meanwhile is not seen that long. */
    private static final int KEPT = 20;
    /** The game's own outline: black, two fifths of it. */
    private static final float ALPHA = 0.4F;
    /** Behind something it is light and faint: black on dark stone is no line. */
    private static final float BEHIND_ALPHA = 0.3F;

    private static @Nullable DrillReach.Question asked;
    private static @Nullable ClientLevel askedIn;
    private static long askedAt;
    private static long checkedAt;
    private static List<BlockState> there = List.of();
    private static List<BlockPos> goes = List.of();
    /** From the block that is looked at, {@link JoinedOutline#NUMBERS} a line. */
    private static FloatArrayList lines = new FloatArrayList();

    private DrillOutline() {
    }

    @SubscribeEvent
    public static void onHighlight(RenderHighlightEvent.Block event) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        ClientLevel level = minecraft.level;
        if (player == null || level == null || event.getCamera().getEntity() != player) {
            return;
        }
        ItemStack drill = player.getMainHandItem();
        if (!(drill.getItem() instanceof TuningDrillItem) || TuningDrillItem.mode(drill) == TuningDrillItem.Mode.SINGLE) {
            return;
        }
        look(level, player, drill, event.getTarget());
        if (lines.isEmpty()) {
            return;
        }
        Vec3 from = Vec3.atLowerCornerOf(event.getTarget().getBlockPos()).subtract(event.getCamera().getPosition());
        draw(event.getPoseStack().last(), event.getMultiBufferSource().getBuffer(ModRenderTypes.LINES_SEE_THROUGH), from, 1, BEHIND_ALPHA);
        draw(event.getPoseStack().last(), event.getMultiBufferSource().getBuffer(RenderType.lines()), from, 0, ALPHA);
    }

    /** A world that is left is let go of, with all its chunks. */
    @SubscribeEvent
    public static void onLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel() == askedIn) {
            asked = null;
            askedIn = null;
            there = List.of();
            goes = List.of();
            lines = new FloatArrayList();
        }
    }

    private static void look(ClientLevel level, LocalPlayer player, ItemStack drill, BlockHitResult target) {
        long time = level.getGameTime();
        boolean sameBlock = asked != null && askedIn == level && asked.hit().equals(target.getBlockPos()) && asked.face() == target.getDirection();
        if (sameBlock && time == checkedAt) {
            return;
        }
        checkedAt = time;
        DrillReach.Question now = DrillReach.question(player, drill, target.getBlockPos(), target.getDirection());
        if (sameBlock && now.equals(asked) && time >= askedAt && time < askedAt + KEPT && isAllThere(level)) {
            return;
        }
        asked = now;
        askedIn = level;
        askedAt = time;
        goes = DrillReach.alongWith(level, player, drill, now.hit(), now.face());
        there = goes.stream().map(level::getBlockState).toList();
        lines = goes.isEmpty() ? new FloatArrayList() : linesOf(level, player, now.hit());
    }

    private static boolean isAllThere(ClientLevel level) {
        for (int place = 0; place < goes.size(); place++) {
            if (level.getBlockState(goes.get(place)) != there.get(place)) {
                return false;
            }
        }
        return true;
    }

    /** Whole blocks and the one looked at are one body; a slab or a fence has its own lines. */
    private static FloatArrayList linesOf(ClientLevel level, LocalPlayer player, BlockPos hit) {
        List<BlockPos> whole = new ArrayList<>();
        if (Block.isShapeFullBlock(level.getBlockState(hit).getShape(level, hit, CollisionContext.of(player)))) {
            whole.add(hit);
        }
        FloatArrayList own = new FloatArrayList();
        for (int place = 0; place < goes.size(); place++) {
            BlockPos at = goes.get(place);
            VoxelShape shape = there.get(place).getShape(level, at, CollisionContext.of(player));
            if (Block.isShapeFullBlock(shape)) {
                whole.add(at);
            } else {
                BlockPos off = at.subtract(hit);
                shape.forAllEdges((x1, y1, z1, x2, y2, z2) -> own.addElements(own.size(), new float[] {(float) x1 + off.getX(), (float) y1 + off.getY(),
                        (float) z1 + off.getZ(), (float) x2 + off.getX(), (float) y2 + off.getY(), (float) z2 + off.getZ()}));
            }
        }
        FloatArrayList all = JoinedOutline.of(whole, hit);
        all.addAll(own);
        return all;
    }

    private static void draw(PoseStack.Pose pose, VertexConsumer into, Vec3 from, float light, float alpha) {
        float x = (float) from.x;
        float y = (float) from.y;
        float z = (float) from.z;
        for (int line = 0; line < lines.size(); line += JoinedOutline.NUMBERS) {
            float x1 = lines.getFloat(line);
            float y1 = lines.getFloat(line + 1);
            float z1 = lines.getFloat(line + 2);
            float x2 = lines.getFloat(line + 3);
            float y2 = lines.getFloat(line + 4);
            float z2 = lines.getFloat(line + 5);
            float length = Mth.sqrt(Mth.square(x2 - x1) + Mth.square(y2 - y1) + Mth.square(z2 - z1));
            float dx = (x2 - x1) / length;
            float dy = (y2 - y1) / length;
            float dz = (z2 - z1) / length;
            into.addVertex(pose, x1 + x, y1 + y, z1 + z).setColor(light, light, light, alpha).setNormal(pose, dx, dy, dz);
            into.addVertex(pose, x2 + x, y2 + y, z2 + z).setColor(light, light, light, alpha).setNormal(pose, dx, dy, dz);
        }
    }
}
