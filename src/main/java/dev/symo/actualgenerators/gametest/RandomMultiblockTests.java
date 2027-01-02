package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.machine.MachineBlockEntity;
import dev.symo.actualgenerators.machine.multiblock.HatchBlockEntity;
import dev.symo.actualgenerators.machine.multiblock.MultiblockCasingBlock;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlock;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity.Structure;
import dev.symo.actualgenerators.machine.multiblock.MultiblockPlan;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModFluids;
import dev.symo.actualgenerators.storage.CrateBlockEntity;
import dev.symo.actualgenerators.storage.StorageRing;
import dev.symo.actualgenerators.storage.StoreBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.jetbrains.annotations.Nullable;

/**
 * Every multiblock built, taken apart, patched, resized, filled, emptied, left half done and unloaded at random. Two things
 * hold whatever happens. Every block, and everything that went into its hatches, is somewhere: in the world, in a block
 * somebody carries, with the player or on the floor. And what a controller
 * believes of its box is what it would find looking at it for the first time: loaded anew, nothing about it changes, not
 * its size, not its hatches and not the look of a single wall. The second is the one a test that knows its own case
 * cannot see: a change nobody told the controller of looks the same as none.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class RandomMultiblockTests {
    private static final String FIELD = "field";
    private static final BlockPos CORNER = new BlockPos(2, 1, 2);
    /** What the field has room for, a ring round the box left free. */
    private static final int WIDE = 20;
    private static final int TALL = 19;
    /** Ticks a box is played with, ticks it gets to finish what it is building, and ticks it is given to look anew. */
    private static final int PLAY = 300;
    private static final int REST = 200;
    private static final int LOOK = 20;
    private static final int ROUND = PLAY + REST + LOOK;
    /** Ticks between two moments a chunk may be from, and how many of them it may be back: what the game writes at most. */
    private static final int MOMENT = 10;
    private static final int MOMENTS = 20;
    /** Ticks before the kill at which most boxes that stand come down. */
    private static final int FALLS = 100;
    /** Ticks a Crate that says that it is in a Depot has to find out that it is not. */
    private static final int FINDS_OUT = 60;
    private static final int KILLED_ROUND = PLAY + LOOK + FINDS_OUT + LOOK + REST + LOOK;

    /** What is piped in: no recipe of ours takes any of it without FE, and a Crate changes one form of a metal into another. */
    private static final List<Item> PIPED = List.of(Items.IRON_NUGGET, Items.IRON_INGOT, Items.IRON_BLOCK, Items.DIAMOND, Items.DIAMOND_BLOCK,
            Items.COBBLESTONE);

    private RandomMultiblockTests() {
    }

    @GameTest(template = FIELD, batch = "random_multiblocks", timeoutTicks = 100_000_000)
    public static void aBoxPlayedAtRandomKeepsEveryBlockAndKnowsItself(GameTestHelper helper) {
        List<MultiblockPlan> all = MultiblockPlan.all();
        List<String> wrong = new ArrayList<>();
        int[] tick = {0};
        int[] stood = {0};
        int[] rings = {0};
        Rig[] rig = {null};
        int rounds = all.size() * RandomClickTests.ROUNDS;
        helper.startSequence().thenExecuteFor(ROUND * rounds, () -> {
            int now = tick[0] % ROUND;
            Reload.once(helper.getLevel(), tick[0], ROUND * rounds);
            int round = tick[0]++ / ROUND;
            if (now == PLAY / 2) {
                Reload.recipes(helper.getLevel());
            }
            if (now == 0) {
                rig[0] = new Rig(helper, all.get(round % all.size()), round);
            } else if (rig[0].wrong == null) {
                rig[0].tick(now);
                if (rig[0].wrong != null) {
                    wrong.add(rig[0].wrong);
                }
            }
            if (now == ROUND - 1) {
                stood[0] += rig[0].stood ? 1 : 0;
                rings[0] += rig[0].rings;
                rig[0].clear();
            }
        }).thenExecute(() -> {
            ActualGenerators.LOGGER.info("[random] multiblocks: {} boxes played, {} stood at one time or another, {} Storage Rings put into walls by hand, {} went wrong",
                    rounds, stood[0], rings[0], wrong.size());
            wrong.forEach(line -> ActualGenerators.LOGGER.info("[random] {}", line));
            helper.assertTrue(wrong.isEmpty(), wrong.size() + " boxes went wrong, each in the log as [random]; the first: "
                    + (wrong.isEmpty() ? "" : wrong.getFirst().substring(0, Math.min(500, wrong.getFirst().length()))));
            helper.assertTrue(ConfigAtItsEdge.inUse() || stood[0] * 2 > rounds, "most boxes stand at one time or another: " + stood[0] + " of " + rounds);
            helper.assertTrue(ConfigAtItsEdge.inUse() || rings[0] > 0, "no Storage Ring was put into a wall by hand");
        }).thenSucceed();
    }

    /**
     * A server that is killed has every chunk from a moment of its own. A box that reached over their borders stands or does not stand
     * afterwards by what is there now, as if it had been laid so, and goes on.
     */
    @GameTest(template = FIELD, batch = "killed_multiblocks", timeoutTicks = 100_000_000)
    public static void aBoxOfOtherMomentsKnowsWhatItIs(GameTestHelper helper) {
        List<MultiblockPlan> all = MultiblockPlan.all();
        List<String> wrong = new ArrayList<>();
        int[] tick = {0};
        int[] stood = {0, 0};
        Rig[] rig = {null};
        int rounds = all.size() * RandomClickTests.ROUNDS;
        helper.startSequence().thenExecuteFor(KILLED_ROUND * rounds, () -> {
            int now = tick[0] % KILLED_ROUND;
            int round = tick[0]++ / KILLED_ROUND;
            if (now == 0) {
                rig[0] = new Rig(helper, all.get(round % all.size()), 1_000 + round);
            } else if (rig[0].wrong == null) {
                rig[0].tickOfAKill(now);
                if (rig[0].wrong != null) {
                    wrong.add(rig[0].wrong);
                }
            }
            if (now == KILLED_ROUND - 1) {
                stood[0] += rig[0].stood ? 1 : 0;
                stood[1] += rig[0].torn ? 1 : 0;
                rig[0].clear();
            }
        }).thenExecute(() -> {
            ActualGenerators.LOGGER.info("[random] killed multiblocks: {} boxes played, {} stood at one time or another, {} were of several moments, {} went wrong",
                    rounds, stood[0], stood[1], wrong.size());
            wrong.forEach(line -> ActualGenerators.LOGGER.info("[random] {}", line));
            helper.assertTrue(wrong.isEmpty(), wrong.size() + " boxes went wrong, each in the log as [random]; the first: "
                    + (wrong.isEmpty() ? "" : wrong.getFirst().substring(0, Math.min(500, wrong.getFirst().length()))));
            helper.assertTrue(ConfigAtItsEdge.inUse() || stood[1] * 4 > rounds, "a quarter of the boxes is torn by the kill: " + stood[1] + " of " + rounds);
        }).thenSucceed();
    }

    /** A block as a chunk has it on the disk. */
    private record Stood(BlockState state, @Nullable CompoundTag saved) {
    }

    /** A place a block was laid or broken at by hand, and what stood there. */
    private record Change(BlockPos at, Block before) {
    }

    /** One controller and what is built round it. */
    private static final class Rig {
        private final ServerLevel level;
        private final ServerPlayer player;
        private final MultiblockPlan plan;
        private final String name;
        private final long seed;
        private final RandomSource random;
        /** What another mod's time wand does, by a random of its own. */
        private final RandomSource hurry;
        /** The sizes the field has room for, smallest first. */
        private final List<MultiblockPlan> sizes = new ArrayList<>();
        private final BlockPos corner;
        private final BlockPos far;
        private final BlockPos controller;
        private final List<Block> walls = new ArrayList<>();
        /** What the player has no room for. */
        private final List<ItemStack> bag = new ArrayList<>();
        private final Deque<String> last = new ArrayDeque<>();
        private Tally expected;
        /** What was done to the box by hand, the newest last; and whether this one ends with all of it taken back, and no Build. */
        private final Deque<Change> changed = new ArrayDeque<>();
        private final boolean backAgain;
        private String before = "";
        private boolean stood;
        /** Storage Rings that took the place of a clicked block. */
        private int rings;
        private String wrong;
        /** The box as it was at some moments before the kill, the newest last; and whether the kill left blocks of different ones. */
        private final Deque<Map<BlockPos, Stood>> moments = new ArrayDeque<>();
        private boolean torn;

        Rig(GameTestHelper helper, MultiblockPlan plan, int round) {
            this.level = helper.getLevel();
            this.plan = plan;
            this.backAgain = round % 2 == 0;
            this.name = BuiltInRegistries.BLOCK.getKey(plan.block()).getPath();
            this.seed = name.hashCode() * 31L + round;
            this.random = RandomSource.create(seed);
            this.hurry = RandomSource.create(seed + 1);
            // The small ones mostly: a large one takes the whole round to go up. Now and then any that fits.
            boolean any = random.nextInt(4) == 0;
            BlockPos min = BlockPos.ZERO;
            BlockPos max = BlockPos.ZERO;
            List<MultiblockPlan> all = new ArrayList<>(plan.sizes());
            while (!all.isEmpty() && sizes.size() < 4) {
                MultiblockPlan size = all.remove(any ? random.nextInt(all.size()) : 0);
                BlockPos low = BlockPos.min(min, size.box().min());
                BlockPos high = BlockPos.max(max, size.box().max());
                if (high.getX() - low.getX() < WIDE && high.getY() - low.getY() < TALL && high.getZ() - low.getZ() < WIDE) {
                    sizes.add(size);
                    min = low;
                    max = high;
                }
            }
            sizes.sort(Comparator.comparingInt(size -> size.blocks().values().stream().mapToInt(Integer::intValue).sum()));
            this.controller = helper.absolutePos(CORNER.subtract(min));
            this.corner = helper.absolutePos(CORNER).offset(-1, 0, -1);
            this.far = helper.absolutePos(CORNER).offset(max.subtract(min)).offset(1, 1, 1);
            this.player = LogicPadTests.testPlayer(helper, "ag-random-builder");
            player.setPos(Vec3.atCenterOf(controller));
            player.getInventory().clearContent();
            clear();
            layController();
            // Enough for the largest and a bit, hatches of every kind and something that belongs nowhere.
            sizes.getLast().blocks().forEach((item, count) -> {
                if (item instanceof BlockItem block && block.getBlock() != plan.block()) {
                    walls.add(block.getBlock());
                    for (int left = count + 20; left > 0; left -= item.getDefaultMaxStackSize()) {
                        give(new ItemStack(item, Math.min(left, item.getDefaultMaxStackSize())));
                    }
                }
            });
            if (plan.block() == ModBlocks.DEPOT.get()) {
                give(ModBlocks.CRATE.toStack(20));
            }
            if (plan.hasRings()) {
                // Enough for a band of a small one or two, and of the better grade for a part of one.
                give(ModBlocks.STORAGE_RINGS.get(StorageRing.STEEL).toStack(30));
                give(ModBlocks.STORAGE_RINGS.get(StorageRing.TUNGSTEN).toStack(10));
            }
            ModBlocks.allHatches().forEach(hatch -> give(new ItemStack(hatch.get(), 2)));
            give(new ItemStack(Items.DIRT, 20));
            expected = count();
            size();
            build();
        }

        private void tick(int now) {
            sweep();
            MultiblockControllerBlockEntity standing = standing();
            stood |= standing != null && standing.isFormed();
            check("tick " + now);
            if (now % WindowSays.EVERY == 0 && wrong == null && WindowSays.wrong(level, controller) instanceof String says) {
                fail("tick " + now, "the window: " + says);
            }
            int times = now < PLAY ? Hurried.timesNow(hurry) : 0;
            if (times > 0) {
                BlockPos at = standing != null && standing.structure() != null && !standing.structure().hatches().isEmpty() && hurry.nextInt(4) == 0
                        ? standing.structure().hatches().getFirst() : controller;
                Hurried.tick(level, at, times, () -> {
                    sweep();
                    check("tick " + now + ", hurried " + times + " times at " + short_(at));
                });
            }
            if (now >= PLAY - 60 && now < PLAY && backAgain && wrong == null) {
                if (now % 2 == 0 && !changed.isEmpty()) {
                    done(now, undo());
                }
            } else if (now < PLAY && wrong == null) {
                // Long enough alone now and then for a box to be finished and looked at.
                if (now % 100 > 60 || random.nextInt(4) != 0) {
                    return;
                }
                done(now, act());
            } else if (now == PLAY && !backAgain && random.nextInt(3) != 0) {
                last.addLast(now + " " + build());
            } else if (now == PLAY + REST) {
                before = looks();
                if (standing != null) {
                    reload();
                }
            } else if (now == ROUND - 1 && !looks().equals(before)) {
                fail("tick " + now, "looked at anew it is another one: " + difference(before, looks()));
            }
        }

        private void tickOfAKill(int now) {
            sweep();
            MultiblockControllerBlockEntity standing = standing();
            stood |= standing != null && standing.isFormed();
            check("tick " + now);
            int since = now - PLAY;
            if (since == -FALLS && standing != null && standing.isFormed() && random.nextInt(3) != 0) {
                // What tears a box most: it came down a moment before, and some of its chunks have not heard of it.
                level.destroyBlock(random.nextInt(3) != 0 ? controller : standing.structure().min(), true);
                done(now, "takes the box down");
            } else if (since < 0 || since > LOOK + FINDS_OUT + LOOK && since < LOOK + FINDS_OUT + LOOK + REST - 60) {
                if (since < 0 && now % MOMENT == 0) {
                    moments.addLast(moment());
                    if (moments.size() > MOMENTS) {
                        moments.removeFirst();
                    }
                }
                // What came down stays down until the kill.
                if (now % 100 <= 60 && random.nextInt(4) == 0 && (since > 0 || since < -FALLS || standing != null)) {
                    done(now, act());
                }
            } else if (since == 0) {
                kill(now);
            } else if (since == LOOK) {
                before = looks();
                askTheDoors();
            } else if (since == LOOK + FINDS_OUT) {
                nothingIsHeldByABoxThatIsNotThere(now);
                before = looks();
                if (standing != null) {
                    reload();
                }
            } else if (since == LOOK + FINDS_OUT + LOOK && !looks().equals(before)) {
                fail("tick " + now, "after the kill it is another one when it is looked at anew: " + difference(before, looks()));
            } else if (now == KILLED_ROUND - 2) {
                nothingIsHeldByABoxThatIsNotThere(now);
            }
        }

        private Map<BlockPos, Stood> moment() {
            Map<BlockPos, Stood> all = new HashMap<>();
            for (BlockPos at : BlockPos.betweenClosed(corner, far)) {
                BlockState there = level.getBlockState(at);
                if (!there.isAir()) {
                    BlockEntity inside = level.getBlockEntity(at);
                    all.put(at.immutable(), new Stood(there, inside == null ? null : inside.saveWithFullMetadata(level.registryAccess())));
                }
            }
            return all;
        }

        /**
         * Every chunk as it was at a moment of its own, read as a start reads it: nobody is told of it, and nothing that stood says goodbye.
         * The borders go through the box: where the field has its own, most boxes are on one side of them.
         */
        private void kill(int now) {
            List<Map<BlockPos, Stood>> of = new ArrayList<>(moments);
            Map<String, Map<BlockPos, Stood>> chosen = new TreeMap<>();
            MultiblockControllerBlockEntity standing = standing();
            BlockPos border = standing != null && standing.structure() != null ? standing.structure().min().offset(1 + random.nextInt(
                    standing.structure().max().getX() - standing.structure().min().getX() + 1), 0, 1 + random.nextInt(standing.structure().max().getZ() - standing.structure().min().getZ() + 1))
                    : controller.offset(random.nextInt(3) - 1, 0, random.nextInt(3) - 1);
            for (BlockPos at : BlockPos.betweenClosed(corner, far)) {
                if (level.getBlockEntity(at) != null) {
                    level.removeBlockEntity(at.immutable());
                }
            }
            int[] changes = {0};
            BlockState air = Blocks.AIR.defaultBlockState();
            List<Runnable> loads = new ArrayList<>();
            for (BlockPos spot : BlockPos.betweenClosed(corner, far)) {
                BlockPos at = spot.immutable();
                String side = (at.getZ() < border.getZ() ? "north" : "south") + (at.getX() < border.getX() ? "west" : "east");
                Stood stands = chosen.computeIfAbsent(side, chunk -> of.get(random.nextInt(of.size()))).get(at);
                BlockState state = stands == null ? air : stands.state();
                LevelChunk chunk = level.getChunkAt(at);
                if (chunk.getBlockState(at) != state) {
                    changes[0]++;
                    chunk.getSection(chunk.getSectionIndex(at.getY())).setBlockState(at.getX() & 15, at.getY() & 15, at.getZ() & 15, state);
                }
                if (stands != null && stands.saved() != null) {
                    loads.add(() -> level.setBlockEntity(BlockEntity.loadStatic(at, state, stands.saved().copy(), level.registryAccess())));
                }
            }
            loads.forEach(Runnable::run);
            torn = chosen.values().stream().distinct().count() > 1 && changes[0] > 0;
            moments.clear();
            changed.clear();
            last.addLast(now + " the server is killed, the chunks meet at " + short_(border) + ": " + chosen.entrySet().stream().map(entry -> entry.getKey() + " from "
                    + (of.size() - of.indexOf(entry.getValue())) * MOMENT + " ticks ago").toList());
            if (standing() == null) {
                give(new ItemStack(plan.block()));
            }
            expected = count();
        }

        /** As a pipe beside it does. */
        private void askTheDoors() {
            for (BlockPos at : BlockPos.betweenClosed(corner, far)) {
                if (level.getBlockEntity(at) instanceof CrateBlockEntity) {
                    level.getCapability(Capabilities.ItemHandler.BLOCK, at, Direction.UP);
                }
            }
        }

        /** What works otherwise in a box that stands does so only where one stands. */
        private void nothingIsHeldByABoxThatIsNotThere(int now) {
            MultiblockControllerBlockEntity standing = standing();
            Structure box = standing == null || !standing.isFormed() ? null : standing.structure();
            for (BlockPos at : BlockPos.betweenClosed(corner, far)) {
                boolean within = box != null && at.getX() >= box.min().getX() && at.getX() <= box.max().getX() && at.getY() >= box.min().getY()
                        && at.getY() <= box.max().getY() && at.getZ() >= box.min().getZ() && at.getZ() <= box.max().getZ();
                if (within) {
                    continue;
                }
                if (level.getBlockEntity(at) instanceof CrateBlockEntity && level.getCapability(Capabilities.ItemHandler.BLOCK, at, Direction.UP) == null) {
                    fail("tick " + now, "a Crate at " + short_(at) + " is shut for a Depot that is not there");
                }
                if (level.getBlockEntity(at) instanceof HatchBlockEntity hatch && level.getBlockState(at).getSignal(level, at, Direction.UP) > 0) {
                    fail("tick " + now, "a hatch at " + short_(at) + " gives a signal for a box that is not there");
                }
            }
        }

        private void done(int now, String what) {
            last.addLast(now + " " + what);
            if (last.size() > 10) {
                last.removeFirst();
            }
            sweep();
            check("tick " + now + ", at once");
        }

        /** The newest change taken back, whatever has become of the place since: a box with one block wrong is one change from whole. */
        private String undo() {
            if (changed.isEmpty()) {
                return "nothing to put back";
            }
            Change newest = changed.removeLast();
            BlockState there = level.getBlockState(newest.at());
            if (there.is(newest.before())) {
                return "already back at " + short_(newest.at());
            }
            if (!there.isAir()) {
                level.destroyBlock(newest.at(), true);
                sweep();
            }
            if (newest.before() == Blocks.AIR) {
                return "takes away " + named(there) + " at " + short_(newest.at());
            }
            ItemStack taken = take(newest.before().asItem());
            if (taken.isEmpty()) {
                return "has nothing to put back";
            }
            level.setBlock(newest.at(), newest.before() == plan.block()
                    ? plan.block().defaultBlockState().setValue(MultiblockControllerBlock.FACING, Direction.NORTH)
                    : newest.before().defaultBlockState(), Block.UPDATE_ALL);
            fill(newest.at(), taken);
            return "puts back " + named(newest.before().defaultBlockState()) + " at " + short_(newest.at());
        }

        /** Something put in at a hatch or a store's front, or taken out there, as a pipe does. */
        private String pipe() {
            List<BlockPos> doors = new ArrayList<>();
            for (BlockPos at : BlockPos.betweenClosed(corner, far)) {
                if (level.getBlockEntity(at) instanceof MachineBlockEntity) {
                    doors.add(at.immutable());
                }
            }
            if (doors.isEmpty()) {
                return "nothing to pipe into";
            }
            BlockPos at = doors.get(random.nextInt(doors.size()));
            Direction side = Direction.getRandom(random);
            if (random.nextInt(3) == 0) {
                IFluidHandler tank = level.getCapability(Capabilities.FluidHandler.BLOCK, at, side);
                if (tank == null) {
                    return "no tank at " + short_(at);
                }
                if (random.nextInt(3) != 0) {
                    FluidStack put = new FluidStack(random.nextInt(4) == 0 ? ModFluids.THERMAL_BRINE.source().get() : Fluids.WATER, 1 + random.nextInt(8_000));
                    put.setAmount(tank.fill(put, IFluidHandler.FluidAction.EXECUTE));
                    expected.add(put);
                    return "pipes " + put + " in at " + short_(at);
                }
                FluidStack out = tank.drain(1 + random.nextInt(8_000), IFluidHandler.FluidAction.EXECUTE);
                expected.take(out);
                return "pipes " + out + " out at " + short_(at);
            }
            IItemHandler slots = level.getCapability(Capabilities.ItemHandler.BLOCK, at, side);
            if (slots == null || slots.getSlots() == 0) {
                return "no slots at " + short_(at);
            }
            if (random.nextInt(3) != 0) {
                ItemStack put = new ItemStack(PIPED.get(random.nextInt(PIPED.size())), 1 + random.nextInt(64));
                ItemStack left = ItemHandlerHelper.insertItem(slots, put.copy(), false);
                expected.add(put.copyWithCount(put.getCount() - left.getCount()));
                return "pipes " + put + " in at " + short_(at) + " but " + left.getCount();
            }
            ItemStack out = slots.extractItem(random.nextInt(slots.getSlots()), 1 + random.nextInt(64), false);
            expected.take(out);
            return "pipes " + out + " out at " + short_(at);
        }

        /** A sneak-click with a Storage Ring, mostly on a place of the band: it takes that block's place, or it is refused. */
        private String ring() {
            Block ring = ModBlocks.STORAGE_RINGS.get(random.nextInt(4) == 0 ? StorageRing.TUNGSTEN : StorageRing.STEEL).get();
            MultiblockControllerBlockEntity standing = standing();
            Structure box = standing == null ? null : standing.structure();
            BlockPos at = somewhere();
            if (box != null && random.nextInt(4) != 0) {
                List<BlockPos> band = List.copyOf(standing.band(box.min(), box.max()).places());
                at = band.get(random.nextInt(band.size()));
            }
            BlockState there = level.getBlockState(at);
            int slot = player.getInventory().findSlotMatchingItem(new ItemStack(ring));
            // Against anything else it is laid as any block is, beside it.
            if (slot < 0 || !(there.getBlock() instanceof MultiblockCasingBlock) || there.is(ring)) {
                return "no ring for " + named(there) + " at " + short_(at);
            }
            ItemStack inHand = player.getMainHandItem();
            player.setItemInHand(InteractionHand.MAIN_HAND, player.getInventory().getItem(slot));
            player.getInventory().setItem(slot, inHand);
            player.setShiftKeyDown(true);
            player.gameMode.useItemOn(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false));
            player.setShiftKeyDown(false);
            if (!level.getBlockState(at).is(ring)) {
                return "is refused a ring at " + short_(at);
            }
            rings++;
            changed.addLast(new Change(at, there.getBlock()));
            return "puts a ring in for " + named(there) + " at " + short_(at);
        }

        private String act() {
            if (plan.hasRings() && random.nextInt(6) == 0) {
                return ring();
            }
            int chance = random.nextInt(155);
            BlockPos at = somewhere();
            if (chance >= 125) {
                return pipe();
            }
            if (chance >= 100) {
                return undo();
            }
            if (chance < 30) {
                BlockState there = level.getBlockState(at);
                if (there.isAir() || at.equals(controller) && random.nextInt(4) != 0) {
                    return "nothing to break at " + short_(at);
                }
                changed.addLast(new Change(at, there.getBlock()));
                level.destroyBlock(at, true);
                return "breaks " + named(there) + " at " + short_(at);
            }
            if (chance < 60) {
                return lay(at, chance < 50 ? walls.get(random.nextInt(walls.size())) : Blocks.DIRT);
            }
            if (chance < 72) {
                BlockState there = level.getBlockState(at);
                if (there.isAir() || at.equals(controller)) {
                    return "no wall for a hatch at " + short_(at);
                }
                changed.addLast(new Change(at, there.getBlock()));
                level.destroyBlock(at, true);
                sweep();
                var hatches = ModBlocks.allHatches();
                return lay(at, hatches.get(random.nextInt(hatches.size())).get());
            }
            if (chance < 92) {
                if (standing() == null) {
                    if (!level.getBlockState(controller).isAir()) {
                        level.destroyBlock(controller, true);
                        sweep();
                    }
                    ItemStack taken = take(plan.block().asItem());
                    if (taken.isEmpty()) {
                        return "has no controller to lay";
                    }
                    layController();
                    fill(controller, taken);
                    return "lays the controller again and " + size();
                }
                return random.nextInt(3) == 0 ? size() : build();
            }
            if (standing() == null) {
                return "no controller to load";
            }
            reload();
            return "loads the controller anew";
        }

        private String lay(BlockPos at, Block block) {
            ItemStack taken = level.getBlockState(at).isAir() ? take(block.asItem()) : ItemStack.EMPTY;
            if (taken.isEmpty()) {
                return "cannot lay " + named(block.defaultBlockState()) + " at " + short_(at);
            }
            changed.addLast(new Change(at, Blocks.AIR));
            level.setBlock(at, block.defaultBlockState(), Block.UPDATE_ALL);
            fill(at, taken);
            return "lays " + named(block.defaultBlockState()) + " at " + short_(at);
        }

        private String size() {
            MultiblockPlan next = sizes.get(random.nextInt(sizes.size()));
            for (var extent : next.sliders()) {
                standing().setPreviewSize(extent, next.size(extent));
            }
            return "sets the size " + sizes.indexOf(next);
        }

        private String build() {
            MultiblockControllerBlockEntity standing = standing();
            if (standing == null) {
                return "no controller to build with";
            }
            boolean resize = standing.isFormed();
            if (resize) {
                standing.startRebuild(player);
            } else {
                standing.startBuild(player);
            }
            return (resize ? "presses Resize, " : "presses Build, ") + (standing.isBuilding() ? "it works" : "it does not work");
        }

        private void layController() {
            level.setBlock(controller, plan.block().defaultBlockState().setValue(MultiblockControllerBlock.FACING, Direction.NORTH), Block.UPDATE_ALL);
        }

        private MultiblockControllerBlockEntity standing() {
            return level.getBlockEntity(controller) instanceof MultiblockControllerBlockEntity standing ? standing : null;
        }

        /** As a chunk that went and came back leaves it. */
        private void reload() {
            var registries = level.registryAccess();
            var saved = standing().saveWithFullMetadata(registries);
            level.removeBlockEntity(controller);
            level.setBlockEntity(BlockEntity.loadStatic(controller, level.getBlockState(controller), saved, registries));
        }

        /** A place of the box as it is or as it is going to be, or right beside it. */
        private BlockPos somewhere() {
            MultiblockControllerBlockEntity standing = standing();
            Structure box = standing == null ? null : standing.structure();
            BlockPos min = box == null ? corner : box.min();
            BlockPos max = box == null ? far : box.max();
            BlockPos at = min.offset(random.nextInt(max.getX() - min.getX() + 1), random.nextInt(max.getY() - min.getY() + 1),
                    random.nextInt(max.getZ() - min.getZ() + 1));
            // Mostly a wall: most of a box is air.
            return switch (random.nextInt(8)) {
                case 0 -> at.atY(min.getY());
                case 1 -> at.atY(max.getY());
                case 2 -> new BlockPos(min.getX(), at.getY(), at.getZ());
                case 3 -> new BlockPos(max.getX(), at.getY(), at.getZ());
                case 4 -> new BlockPos(at.getX(), at.getY(), min.getZ());
                case 5 -> new BlockPos(at.getX(), at.getY(), max.getZ());
                default -> at;
            };
        }

        private void give(ItemStack stack) {
            player.getInventory().add(stack);
            if (!stack.isEmpty()) {
                bag.add(stack);
            }
        }

        private ItemStack take(Item item) {
            for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
                if (player.getInventory().getItem(slot).is(item)) {
                    return player.getInventory().removeItem(slot, 1);
                }
            }
            for (ItemStack stack : bag) {
                if (stack.is(item)) {
                    return stack.split(1);
                }
            }
            return ItemStack.EMPTY;
        }

        /** What was in the block as an item is in it again, as when a player lays it. */
        private void fill(BlockPos at, ItemStack taken) {
            BlockEntity laid = level.getBlockEntity(at);
            if (laid != null) {
                laid.applyComponentsFromItemStack(taken);
                laid.setChanged();
            }
        }

        private void sweep() {
            for (ItemEntity dropped : floor()) {
                give(dropped.getItem().copy());
                dropped.discard();
            }
            bag.removeIf(ItemStack::isEmpty);
            for (ItemStack stack : List.copyOf(bag)) {
                player.getInventory().add(stack);
            }
            bag.removeIf(ItemStack::isEmpty);
        }

        private List<ItemEntity> floor() {
            return level.getEntitiesOfClass(ItemEntity.class, AABB.encapsulatingFullBlocks(corner, far).inflate(3));
        }

        private void clear() {
            for (BlockPos at : BlockPos.betweenClosed(corner, far)) {
                if (!level.getBlockState(at).isAir()) {
                    level.setBlock(at.immutable(), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                }
            }
            floor().forEach(ItemEntity::discard);
        }

        private Tally count() {
            Tally all = Tally.inSmallestPieces(level);
            bag.forEach(all::add);
            for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
                all.add(player.getInventory().getItem(slot));
            }
            for (BlockPos at : BlockPos.betweenClosed(corner, far)) {
                BlockState there = level.getBlockState(at);
                if (!there.isAir()) {
                    BlockEntity inside = level.getBlockEntity(at);
                    all.add(MultiblockControllerBlockEntity.asItem(there, inside));
                    if (inside instanceof HatchBlockEntity hatch) {
                        for (int slot = 0; slot < hatch.items().getSlots(); slot++) {
                            all.add(hatch.items().getStackInSlot(slot));
                        }
                    }
                }
            }
            return all;
        }

        private void check(String when) {
            Tally now = count();
            if (wrong == null && !now.equals(expected)) {
                fail(when, now.since(expected));
            }
        }

        /** The box, its hatches and how every block of it looks. */
        private String looks() {
            MultiblockControllerBlockEntity standing = standing();
            Structure box = standing == null ? null : standing.structure();
            StringBuilder all = new StringBuilder();
            all.append(standing == null ? "no controller" : box == null ? "nothing stands"
                    : "stands from " + short_(box.min()) + " to " + short_(box.max()) + " with "
                    + box.hatches().stream().map(this::short_).sorted().toList() + box.redstoneHatches().stream().map(this::short_).sorted().toList());
            if (box != null && standing instanceof StoreBlockEntity store) {
                all.append("\nholds by ").append(store.ring()).append(" of ").append(store.rings()).append(" rings");
            }
            for (BlockPos at : BlockPos.betweenClosed(corner, far)) {
                BlockState there = level.getBlockState(at);
                if (!there.isAir()) {
                    all.append('\n').append(short_(at)).append(' ').append(there);
                    if (moments.isEmpty() && !torn && standing == null && there.hasProperty(MultiblockCasingBlock.FORMED) && there.getValue(MultiblockCasingBlock.FORMED)) {
                        fail("no controller", "a wall at " + short_(at) + " looks as if it stood");
                    }
                }
            }
            return all.toString();
        }

        private static String difference(String before, String after) {
            List<String> was = List.of(before.split("\n"));
            List<String> is = List.of(after.split("\n"));
            List<String> lines = new ArrayList<>();
            was.stream().filter(line -> !is.contains(line)).limit(4).forEach(line -> lines.add("- " + line));
            is.stream().filter(line -> !was.contains(line)).limit(4).forEach(line -> lines.add("+ " + line));
            return String.join(", ", lines);
        }

        private void fail(String when, String what) {
            wrong = name + ", seed " + seed + ", " + when + ": " + what + "; the last: " + String.join(" | ", last);
        }

        private static String named(BlockState state) {
            return BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
        }

        private String short_(BlockPos at) {
            return (at.getX() - corner.getX()) + "," + (at.getY() - corner.getY()) + "," + (at.getZ() - corner.getZ());
        }
    }
}
