package dev.symo.actualgenerators.gametest;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.machine.multiblock.DrillPipeBlock;
import dev.symo.actualgenerators.machine.multiblock.MultiblockCasingBlock;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity.Structure;
import dev.symo.actualgenerators.machine.multiblock.MultiblockPlan;
import dev.symo.actualgenerators.processing.ChemicalPlantBlockEntity;
import dev.symo.actualgenerators.recipe.ChemicalRecipe;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The Drill Pipe as a pipe with a shape of its own; it was a cube with a pipe painted on. It lies the
 * way it is put down, what one sees is what one bumps into, two of them run on into each other, nothing
 * round it goes missing, and a derrick that stands holds it upright.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class DrillPipeTests {
    private static final String ARENA = "arena";
    private static final BlockPos MIDDLE = new BlockPos(3, 4, 3);

    private DrillPipeTests() {
    }

    /** Put against each side of a block, it goes on from that side; and one put against its end goes on from it. */
    @GameTest(template = ARENA)
    public static void aPipeLiesTheWayItIsPutDown(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        for (Direction side : Direction.values()) {
            BlockPos first = MIDDLE.relative(side);
            helper.setBlock(MIDDLE, Blocks.STONE);
            for (BlockPos against : List.of(MIDDLE, first)) {
                player.setItemInHand(InteractionHand.MAIN_HAND, ModItems.DRILL_PIPE.toStack());
                BlockPos at = helper.absolutePos(against);
                player.getMainHandItem().useOn(new UseOnContext(player, InteractionHand.MAIN_HAND,
                        new BlockHitResult(Vec3.atCenterOf(at).relative(side, 0.5), side, at, false)));
                BlockState laid = helper.getBlockState(against.relative(side));
                helper.assertTrue(laid.is(ModBlocks.DRILL_PIPE.get()) && laid.getValue(DrillPipeBlock.AXIS) == side.getAxis(),
                        "a pipe put against the " + side + " side of " + helper.getBlockState(against) + " is " + laid);
            }
            for (int step = 0; step < 3; step++) {
                helper.setBlock(MIDDLE.relative(side, step), Blocks.AIR);
            }
        }
        helper.succeed();
    }

    /**
     * The boxes one bumps into are the ones the model is made of, with and without the collar: a model
     * changed and its block forgotten is red here. Both reach from end to end, so two pipes have no gap.
     */
    @GameTest(template = ARENA)
    public static void aPipeIsAsWideAsItLooks(GameTestHelper helper) {
        for (boolean collar : new boolean[]{false, true}) {
            BlockState state = ModBlocks.DRILL_PIPE.get().defaultBlockState().setValue(DrillPipeBlock.COLLAR, collar);
            JsonArray boxes = PadLookTests.json("models/block/" + (collar ? "drill_pipe_collared" : "drill_pipe") + ".json").getAsJsonArray("elements");
            VoxelShape drawn = Shapes.empty();
            int sides = 0;
            for (JsonElement entry : boxes) {
                JsonObject box = entry.getAsJsonObject();
                if (box.getAsJsonObject("faces").keySet().stream().noneMatch(side -> Direction.byName(side).getAxis().isHorizontal())) {
                    continue; // An end or a shoulder: it closes what the sides stand round.
                }
                sides += box.getAsJsonObject("faces").size();
                JsonArray from = box.getAsJsonArray("from");
                JsonArray to = box.getAsJsonArray("to");
                // Its two sides are the ones farther out; the other two boxes of the eight sides are this one turned.
                double out = Math.max(to.get(0).getAsDouble(), to.get(2).getAsDouble());
                drawn = Shapes.or(drawn, Block.box(16 - out, from.get(1).getAsDouble(), 16 - out, out, to.get(1).getAsDouble(), out));
            }
            helper.assertTrue(sides >= 3 * 8, "sides the model has: " + sides);
            VoxelShape stands = state.getShape(helper.getLevel(), helper.absolutePos(MIDDLE));
            helper.assertTrue(!Shapes.joinIsNotEmpty(drawn, stands, BooleanOp.NOT_SAME),
                    state + " is drawn in " + drawn.toAabbs() + " and stands in " + stands.toAabbs());
            helper.assertTrue(!Shapes.joinIsNotEmpty(stands, state.getCollisionShape(helper.getLevel(), helper.absolutePos(MIDDLE)), BooleanOp.NOT_SAME),
                    state + ": what one bumps into is not its outline");
            for (Direction.Axis axis : Direction.Axis.values()) {
                VoxelShape turned = state.setValue(DrillPipeBlock.AXIS, axis).getShape(helper.getLevel(), helper.absolutePos(MIDDLE));
                helper.assertTrue(turned.min(axis) == 0 && turned.max(axis) == 1, "a pipe along " + axis + " ends before its block does: " + turned.toAabbs());
            }
        }
        helper.succeed();
    }

    /**
     * What a player sees of it and round it, as the client asks for each side of a block: the ground
     * and the walls beside a pipe are drawn, the ends of two that run on into each other are not, nor
     * is an end against a wall, and a pipe that lies across another keeps its end.
     */
    @GameTest(template = ARENA)
    public static void nothingIsMissingRoundAPipe(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(MIDDLE);
        BlockState upright = ModBlocks.DRILL_PIPE.get().defaultBlockState();
        for (Direction.Axis axis : Direction.Axis.values()) {
            BlockState pipe = upright.setValue(DrillPipeBlock.AXIS, axis);
            for (Direction side : Direction.values()) {
                BlockPos next = MIDDLE.relative(side);
                BlockPos there = helper.absolutePos(next);
                String what = "a pipe along " + axis + ", to the " + side + ": ";
                boolean end = side.getAxis() == axis;
                helper.setBlock(MIDDLE, pipe);
                helper.setBlock(next, Blocks.STONE);
                helper.assertTrue(Block.shouldRenderFace(level.getBlockState(there), level, there, side.getOpposite(), at), what + "the stone has a hole");
                // Its sides are not on the block's border, so only its ends have anything a block beside it could hide.
                helper.assertTrue(!end || !Block.shouldRenderFace(pipe, level, at, side, there), what + "its end is drawn against the stone");
                helper.setBlock(next, pipe);
                helper.assertValueEqual(Block.shouldRenderFace(pipe, level, at, side, there), !end, what + "whether its end is drawn against the next pipe");
                BlockState across = upright.setValue(DrillPipeBlock.AXIS, axis == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X);
                helper.setBlock(next, across);
                helper.assertTrue(Block.shouldRenderFace(pipe, level, at, side, there), what + "its end is missing beside a pipe that lies across");
                helper.setBlock(next, Blocks.AIR);
            }
        }
        helper.assertValueEqual(upright.getLightBlock(level, at), 0, "light a pipe keeps back");
        helper.succeed();
    }

    /**
     * In a derrick of every size the string stands upright whichever way its lengths were put down,
     * and has a collar in the floor and between the beams under the crown, where blocks of the rig
     * stand all round it, and nowhere else. A derrick that stands no more lets go of it.
     */
    @GameTest(template = "field", timeoutTicks = 200)
    public static void aDerrickHoldsItsPipeUpright(GameTestHelper helper) {
        for (int stop = ChemicalPlantBlockEntity.MIN_STOP; stop <= ChemicalPlantBlockEntity.MAX_STOP; stop++) {
            MultiblockPlan plan = MultiblockRigs.plan(ChemicalRecipe.Kind.DRILLING, stop);
            Map<BlockPos, BlockState> laid = new HashMap<>();
            for (BlockPos pos : BlockPos.betweenClosed(plan.box().min(), plan.box().max())) {
                BlockState state = plan.stateAt(plan.box(), pos);
                if (state != null) {
                    laid.put(pos.immutable(), state);
                }
            }
            isHeld(helper, laid, "stop " + stop + " as it is laid");
        }
        MultiblockPlan plan = MultiblockRigs.plan(ChemicalRecipe.Kind.DRILLING, ChemicalPlantBlockEntity.MIN_STOP);
        Structure box = plan.box();
        BlockPos controller = new BlockPos(1, 1, 1).subtract(box.min());
        Map<BlockPos, Block> blocks = new HashMap<>();
        for (BlockPos pos : BlockPos.betweenClosed(box.min(), box.max())) {
            Block block = plan.blockAt(box, pos);
            if (block != null) {
                blocks.put(controller.offset(pos), block);
            }
        }
        helper.startSequence()
                .thenExecute(() -> {
                    blocks.forEach((pos, block) -> helper.setBlock(pos, block == ModBlocks.DRILL_PIPE.get()
                            ? block.defaultBlockState().setValue(DrillPipeBlock.AXIS, Direction.Axis.X) : block.defaultBlockState()));
                    helper.setBlock(controller, plan.stateAt(box, BlockPos.ZERO).setValue(MultiblockCasingBlock.FORMED, false));
                })
                .thenExecuteAfter(2, () -> {
                    helper.assertTrue(NewMachineTests.rig(helper, controller).isFormed(), "the rig stands");
                    Map<BlockPos, BlockState> standing = new HashMap<>();
                    blocks.keySet().forEach(pos -> standing.put(pos, helper.getBlockState(pos)));
                    isHeld(helper, standing, "a rig whose pipes were put down lying");
                    BlockPos leg = blocks.keySet().stream().filter(pos -> blocks.get(pos) == ModBlocks.DERRICK_FRAME.get()).findFirst().orElseThrow();
                    helper.setBlock(leg, Blocks.AIR);
                })
                .thenExecuteAfter(2, () -> {
                    helper.assertTrue(!NewMachineTests.rig(helper, controller).isFormed(), "the rig without a leg stands no more");
                    blocks.forEach((pos, block) -> {
                        if (block == ModBlocks.DRILL_PIPE.get()) {
                            helper.assertTrue(!helper.getBlockState(pos).getValue(DrillPipeBlock.COLLAR), "a rig that fell apart still holds its pipe at " + pos);
                        }
                    });
                })
                .thenSucceed();
    }

    private static void isHeld(GameTestHelper helper, Map<BlockPos, BlockState> laid, String what) {
        int collars = 0;
        int pipes = 0;
        for (Map.Entry<BlockPos, BlockState> spot : laid.entrySet()) {
            BlockState state = spot.getValue();
            if (!state.is(ModBlocks.DRILL_PIPE.get())) {
                continue;
            }
            pipes++;
            helper.assertTrue(state.getValue(DrillPipeBlock.AXIS) == Direction.Axis.Y, what + ": the pipe at " + spot.getKey() + " lies on its side");
            long round = Direction.Plane.HORIZONTAL.stream().filter(side -> laid.containsKey(spot.getKey().relative(side))).count();
            helper.assertValueEqual(state.getValue(DrillPipeBlock.COLLAR), round == 4, what + ": whether the pipe at " + spot.getKey()
                    + " with " + round + " blocks round it has a collar");
            collars += state.getValue(DrillPipeBlock.COLLAR) ? 1 : 0;
        }
        helper.assertTrue(collars == 2 && pipes > 5, what + ": " + collars + " collars on " + pipes + " pipes");
    }
}
