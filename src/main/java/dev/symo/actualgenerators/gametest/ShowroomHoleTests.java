package dev.symo.actualgenerators.gametest;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.ParseResults;
import com.mojang.logging.LogUtils;
import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.bench.Showroom;
import dev.symo.actualgenerators.hole.BlackHoleEntity;
import dev.symo.actualgenerators.hole.BlackHoles;
import dev.symo.actualgenerators.hole.Hole;
import dev.symo.actualgenerators.hole.ContainmentCellBlockEntity;
import dev.symo.actualgenerators.machine.Halt;
import dev.symo.actualgenerators.machine.multiblock.HatchBlockEntity;
import dev.symo.actualgenerators.processing.ParticleColliderBlockEntity;
import dev.symo.actualgenerators.registry.ModItems;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiPredicate;
import java.util.function.Predicate;

/** The showroom's ring for a black hole, used the way a visitor does. */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class ShowroomHoleTests {
    private static final Logger LOGGER = LogUtils.getLogger();
    /** Past the places of {@link ExtremeBuildTests}. */
    private static final int AT = 26;
    /** What is looked at round the room, for a hole that reaches further than it. */
    private static final int ROUND_IT = 12;
    /** A hole eats eleven blocks far, by the middles of the blocks. */
    private static final int EATS = 12;
    private static final int EATEN = 600;

    private ShowroomHoleTests() {
    }

    /** Every block of the room and round it, from the world's floor up, by its place from the corner. Grass that lies under a block becomes dirt by itself. */
    private static Map<BlockPos, BlockState> seen(ServerLevel level, BlockPos origin, Vec3i claim) {
        Map<BlockPos, BlockState> seen = new LinkedHashMap<>();
        int deepest = Math.max(level.getMinBuildHeight(), origin.getY() - ShowroomHole.ROUND);
        for (BlockPos pos : BlockPos.betweenClosed(origin.getX() - ROUND_IT, deepest, origin.getZ() - ROUND_IT,
                origin.getX() + claim.getX() + ROUND_IT, origin.getY() + claim.getY(), origin.getZ() + claim.getZ() + ROUND_IT)) {
            BlockState state = level.getBlockState(pos);
            seen.put(pos.subtract(origin), state.is(Blocks.GRASS_BLOCK) ? Blocks.DIRT.defaultBlockState() : state);
        }
        return seen;
    }

    private static List<String> changed(Map<BlockPos, BlockState> before, Map<BlockPos, BlockState> now, Predicate<BlockPos> where, BiPredicate<BlockState, BlockState> same) {
        List<String> changed = new ArrayList<>();
        before.forEach((at, state) -> {
            if (where.test(at) && !same.test(state, now.get(at))) {
                changed.add(at.toShortString() + " was " + state + " and is " + now.get(at));
            }
        });
        return changed;
    }

    private static List<Hole> holes(ServerLevel level, Vec3 middle) {
        return BlackHoles.in(level).stream().filter(hole -> hole.middle().distanceTo(middle) < ShowroomHole.ROUND).toList();
    }

    private static int count(IItemHandler slots) {
        int count = 0;
        for (int slot = 0; slot < slots.getSlots(); slot++) {
            count += slots.getStackInSlot(slot).getCount();
        }
        return count;
    }

    /**
     * The whole visit: one pull of the lever, and the ring has its power for every tick of the batch and opens the hole when the recipe says so. The hole
     * eats the ring's front and the ground under it, and nothing further off: the one who waits at the lever is not moved, and lever, chest, button and
     * vault are still there. It is small enough for a Containment Cell for as long as one likes to wait. Then the whole place once more, with the hole
     * caught in the middle of it: no hole is left, and every block is what it was, the eaten ground as well, with both blocks for as many goes.
     */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = "empty", batch = "showroomHole", timeoutTicks = 9_000)
    public static void aVisitorMakesABlackHoleCatchesItAndHasItAllAgain(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ShowroomHole build = new ShowroomHole();
        ShowroomHole[] again = new ShowroomHole[1];
        ServerPlayer[] visitor = new ServerPlayer[1];
        Vec3[] stood = new Vec3[2];
        int[] ticks = new int[3];
        List<Map<BlockPos, BlockState>> first = new ArrayList<>();
        ExtremeBuildTests.standing(helper, build, AT)
                .thenExecute(() -> {
                    first.add(seen(level, build.origin(), build.claim()));
                    stood[1] = Vec3.atCenterOf(build.helper().absolutePos(ShowroomHole.MIDDLE));
                    visitor[0] = HoleRigs.player(helper, "visitor", GameType.SURVIVAL, Vec3.atCenterOf(build.origin().offset(build.viewpoint())));
                    stood[0] = visitor[0].position();
                    ticks[2] = ShowroomHole.recipe(helper).ticks();
                    helper.assertValueEqual(build.ring().lot(), 0, "batches before anybody pulled the lever");
                    ExtremeBuildTests.pull(build);
                })
                .thenWaitUntil(() -> {
                    ticks[0]++;
                    if (holes(level, stood[1]).isEmpty()) {
                        ParticleColliderBlockEntity ring = build.ring();
                        ticks[1] += ticks[0] > 10 && ring.halt() == Halt.NO_POWER ? 1 : 0;
                        helper.assertTrue(ticks[0] < 10 || ring.lot() == 1, "the ring does nothing: " + ring.halt());
                        helper.fail("no black hole after " + ticks[0] + " ticks, the ring has " + ring.particle());
                    }
                })
                .thenExecute(() -> {
                    LOGGER.info("[showroom] the black hole opened {} ticks after the lever was pulled", ticks[0]);
                    helper.assertValueEqual(ticks[1], 0, "ticks without power");
                    helper.assertTrue(ticks[0] >= ticks[2] && ticks[0] <= ticks[2] + 10, "it opened after " + ticks[0] + " ticks, its page says " + ticks[2]);
                })
                .thenIdle(EATEN)
                .thenExecute(() -> {
                    Map<BlockPos, BlockState> now = seen(level, build.origin(), build.claim());
                    List<String> further = changed(first.getFirst(), now, at -> at.distSqr(ShowroomHole.MIDDLE) > EATS * EATS, (was, is) -> was.is(is.getBlock()));
                    List<String> eaten = changed(first.getFirst(), now, at -> at.distSqr(ShowroomHole.MIDDLE) <= EATS * EATS, (was, is) -> was.is(is.getBlock()));
                    LOGGER.info("[showroom] the black hole ate {} blocks and is at {} %", eaten.size(), holes(level, stood[1]).getFirst().mass().size());
                    helper.assertTrue(further.isEmpty() && eaten.size() > 200, "of " + (further.size() + eaten.size()) + " blocks that are gone these lie further off: "
                            + further.stream().limit(5).toList());
                    helper.assertTrue(visitor[0].isAlive() && visitor[0].position().distanceTo(stood[0]) < 0.01, "who waits at the lever is at " + visitor[0].position()
                            + " and was at " + stood[0]);
                    visitor[0].setGameMode(GameType.CREATIVE);
                    visitor[0].moveTo(stood[1].x, stood[1].y - visitor[0].getEyeHeight(), stood[1].z - 20, 0, 0);
                    visitor[0].setItemInHand(InteractionHand.MAIN_HAND, ModItems.CONTAINMENT_CELL.toStack());
                    InteractionResult caught = visitor[0].getMainHandItem().use(level, visitor[0], InteractionHand.MAIN_HAND).getResult();
                    helper.assertValueEqual(caught, InteractionResult.CONSUME, "a Containment Cell used on the hole, which is at " + holes(level, stood[1]).getFirst().mass().size());
                    visitor[0].moveTo(stood[0]);
                })
                .thenExecuteAfter(HoleRigs.CLOSED, () -> {
                    List<Hole> there = holes(level, stood[1]);
                    helper.assertTrue(there.size() == 1 && there.getFirst() instanceof ContainmentCellBlockEntity, "the hole lies in a cell: " + there);
                    again[0] = Showroom.again(level, build.origin());
                })
                .thenWaitUntil(() -> {
                    String wrong = again[0].wrong();
                    helper.assertTrue(wrong == null, "laid again: " + wrong);
                })
                .thenIdle(ExtremeBuildTests.UNDERWAY)
                .thenExecute(() -> {
                    helper.assertTrue(holes(level, stood[1]).isEmpty(), "holes that are left");
                    List<String> other = changed(first.getFirst(), seen(level, build.origin(), build.claim()), at -> true, (was, is) -> was == is);
                    helper.assertTrue(other.isEmpty(), other.size() + " blocks are others than the first time: " + other.stream().limit(5).toList());
                    helper.assertValueEqual(count(hatch(again[0])), 2 * ShowroomHole.GOES, "blocks in the hatch for " + ShowroomHole.GOES + " goes");
                    helper.assertValueEqual(LogicPadTests.manager(helper).summaries().stream().filter(network -> network.name().equals("Black Hole")).count(), 1L, "networks of it");
                    level.getEntitiesOfClass(Entity.class, build.room(), one -> one instanceof BlackHoleEntity).forEach(Entity::discard);
                    level.removePlayerImmediately(visitor[0], Entity.RemovalReason.DISCARDED);
                })
                .thenSucceed();
    }

    private static IItemHandler hatch(ShowroomHole build) {
        return EnergyBalanceTests.at(build.helper(), ShowroomHole.BLOCKS_IN, HatchBlockEntity.class).items();
    }

    /**
     * At least forty blocks lie between where the hole opens and the next thing of the showroom, and what the button is to say to the game is a command
     * of it, whole.
     */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = "empty")
    public static void theRingForABlackHoleStandsApartAndItsButtonSaysACommand(GameTestHelper helper) {
        ShowroomStations.Base base = new ShowroomStations.Base();
        BlockPos hole = ShowroomHole.originBeside(BlockPos.ZERO).offset(ShowroomHole.MIDDLE);
        Map<String, Double> near = new LinkedHashMap<>();
        near.put("the base", away(hole, BlockPos.ZERO, base.claim()));
        for (ShowroomStations.Site site : ShowroomStations.sites(base, new ShowroomFactory())) {
            if (!site.place().equals(ShowroomHole.PLACE)) {
                near.put(site.name(), away(hole, site.beside().apply(BlockPos.ZERO), site.station().claim()));
            }
        }
        helper.assertTrue(near.size() > 12, "the rig: sites of the showroom: " + near.keySet());
        List<String> close = near.entrySet().stream().filter(site -> site.getValue() < 40).map(Object::toString).toList();
        helper.assertTrue(close.isEmpty(), "blocks between the black hole and what stands nearer than forty: " + close);

        CommandDispatcher<CommandSourceStack> commands = new CommandDispatcher<>();
        commands.register(Showroom.command());
        // A command block may do what a player with cheats may.
        ParseResults<CommandSourceStack> said = commands.parse(ShowroomHole.AGAIN, helper.getLevel().getServer().createCommandSourceStack().withPermission(2));
        helper.assertTrue(!said.getReader().canRead() && said.getContext().build(ShowroomHole.AGAIN).getCommand() != null,
                "\"" + ShowroomHole.AGAIN + "\" is no command: left over is \"" + said.getReader().getRemaining() + "\", " + said.getExceptions());
        helper.succeed();
    }

    /** From a column to the nearest one of a room. */
    private static double away(BlockPos from, BlockPos corner, Vec3i claim) {
        int x = Math.max(0, Math.max(corner.getX() - from.getX(), from.getX() - corner.getX() - claim.getX() + 1));
        int z = Math.max(0, Math.max(corner.getZ() - from.getZ(), from.getZ() - corner.getZ() - claim.getZ() + 1));
        return Math.sqrt(x * x + z * z);
    }
}
