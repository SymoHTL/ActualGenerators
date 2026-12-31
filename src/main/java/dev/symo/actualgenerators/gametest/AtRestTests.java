package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.logistics.EnergyInjectorBlockEntity;
import dev.symo.actualgenerators.machine.MachineBlock;
import dev.symo.actualgenerators.machine.RelativeSide;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.machine.UpgradeType;
import dev.symo.actualgenerators.machine.WorkSound;
import dev.symo.actualgenerators.menu.MachineMenu;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * A machine nothing ticks while its tick would do nothing ({@code machine/AtRest}).
 *
 * <p>What could go wrong is a block that sleeps through something: a buffer that is not filled again, lights that stay out, a
 * bigger buffer nobody fills. So the second test plays the same with two of them side by side, one that may rest and one that
 * never does, and nothing a player can see of the two may differ on any tick.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class AtRestTests {
    private static final String PLATFORM = "platform";
    private static final String ARENA = "arena";
    private static final String BIGGER = "at_rest_bigger";
    private static final BlockPos ONE = new BlockPos(2, 2, 2);
    /** Longer than the lights stay on after the last FE, and than a transfer pass is away. */
    private static final int UNTIL_IT_RESTS = 60;
    private static final int PAID_TICKS = 100;

    private AtRestTests() {
    }

    /** An Energy Injector that counts its ticks, and one of them that is ticked all the time. */
    private static final class Counted extends EnergyInjectorBlockEntity {
        private final boolean mayRest;
        private int ticks;

        private Counted(BlockPos pos, BlockState state, boolean mayRest) {
            super(pos, state);
            this.mayRest = mayRest;
        }

        @Override
        protected boolean mayRest() {
            return mayRest && super.mayRest();
        }

        @Override
        public void serverTick(ServerLevel level, BlockPos pos, BlockState state) {
            ticks++;
            super.serverTick(level, pos, state);
        }
    }

    private static Counted stand(GameTestHelper helper, BlockPos pos, boolean mayRest) {
        helper.setBlock(pos, ModBlocks.ENERGY_INJECTOR.get());
        BlockPos at = helper.absolutePos(pos);
        Counted counted = new Counted(at, helper.getBlockState(pos), mayRest);
        helper.getLevel().removeBlockEntity(at);
        helper.getLevel().setBlockEntity(counted);
        return counted;
    }

    /** Also after its chunk was away: one that was read anew from the save counts nothing. */
    private static Counted at(GameTestHelper helper, BlockPos pos) {
        if (helper.getBlockEntity(pos) instanceof Counted counted) {
            return counted;
        }
        throw new GameTestAssertException("the rig: no Energy Injector that counts its ticks at " + pos);
    }

    /** A full Energy Injector is ticked no more, and once more when FE leaves it: its lights go on. */
    @GameTest(template = PLATFORM, timeoutTicks = 400)
    public static void nothingTicksAFullEnergyInjector(GameTestHelper helper) {
        Counted injector = stand(helper, ONE, true);
        injector.energyStorage().setEnergy(injector.energyStorage().capacity());
        int[] before = new int[1];
        helper.startSequence()
                .thenIdle(UNTIL_IT_RESTS)
                .thenExecute(() -> {
                    helper.assertTrue(injector.isAtRest(), "a full Energy Injector is still ticked after " + UNTIL_IT_RESTS + " ticks");
                    before[0] = injector.ticks;
                })
                .thenIdle(30)
                .thenExecute(() -> {
                    helper.assertTrue(injector.ticks == before[0], "a full Energy Injector was ticked " + (injector.ticks - before[0])
                            + " times in 30 ticks: at rest the game leaves it out");
                    injector.energyStorage().extractEnergy(100, false);
                })
                .thenIdle(5)
                .thenExecute(() -> {
                    helper.assertTrue(injector.isLit(), "an Energy Injector 100 FE were just taken from is dark");
                    injector.energyStorage().setEnergy(injector.energyStorage().capacity());
                })
                .thenIdle(UNTIL_IT_RESTS)
                .thenExecute(() -> {
                    helper.assertTrue(injector.isAtRest(), "an Energy Injector filled up again is still ticked");
                    helper.assertTrue(!injector.isLit(), "an Energy Injector went to rest with its lights on");
                })
                .thenSucceed();
    }

    /**
     * One that pays a send every few ticks, as every one on a busy network does, is not ticked for it: its lights stay on without,
     * and go out as long after the last send as those of one that is ticked.
     */
    @GameTest(template = PLATFORM, timeoutTicks = 400)
    public static void anEnergyInjectorThatPaysEveryFewTicksIsNotTickedForIt(GameTestHelper helper) {
        Counted injector = stand(helper, ONE, true);
        injector.energyStorage().setEnergy(injector.energyStorage().capacity() / 2);
        int[] before = new int[1];
        int[] tick = new int[1];
        helper.startSequence()
                .thenIdle(UNTIL_IT_RESTS)
                .thenExecute(() -> injector.energyStorage().consume(160))
                .thenIdle(2)
                .thenExecute(() -> {
                    helper.assertTrue(injector.isAtRest() && injector.isLit(), "two ticks after an Energy Injector paid for a send it "
                            + (injector.isAtRest() ? "rests" : "is ticked") + " and is " + (injector.isLit() ? "lit" : "dark"));
                    before[0] = injector.ticks;
                })
                .thenExecuteFor(PAID_TICKS, () -> {
                    if (++tick[0] % 10 == 0) {
                        injector.energyStorage().consume(160);
                    }
                    helper.assertTrue(injector.isLit(), "an Energy Injector that pays every 10 ticks went dark at tick " + tick[0]);
                })
                .thenExecute(() -> helper.assertTrue(injector.ticks == before[0], "an Energy Injector that pays every 10 ticks was ticked "
                        + (injector.ticks - before[0]) + " times in " + PAID_TICKS + " ticks"))
                .thenIdle(WorkSound.BEAT_TICKS - 2)
                .thenExecute(() -> helper.assertTrue(injector.isLit(), "an Energy Injector went dark too soon after it paid"))
                .thenIdle(4)
                .thenExecute(() -> helper.assertTrue(!injector.isLit() && injector.isAtRest(), "42 ticks after an Energy Injector paid for the last time it is "
                        + (injector.isLit() ? "lit" : "dark") + " and " + (injector.isAtRest() ? "rests" : "is ticked")))
                .thenSucceed();
    }

    /** One that has room asks an empty source beside it itself, so it is ticked: nobody tells it when that one fills up. */
    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void anEnergyInjectorWithRoomGoesOnAskingTheSourceBesideIt(GameTestHelper helper) {
        Counted injector = stand(helper, ONE, true);
        injector.energyStorage().setEnergy(injector.energyStorage().capacity() - 1);
        ForeignInventories.Battery empty = new ForeignInventories.Battery(1_000, 0, 1_000);
        ForeignInventories.install(helper, ONE.above(), empty);
        helper.startSequence()
                .thenIdle(UNTIL_IT_RESTS)
                .thenExecute(() -> {
                    helper.assertTrue(!injector.isAtRest(), "an Energy Injector with room for FE is at rest beside a battery that may fill up");
                    empty.receiveEnergy(500, false);
                })
                .thenIdle(12)
                .thenExecute(() -> helper.assertTrue(injector.energyStorage().isFull(), "an Energy Injector drew nothing from a battery "
                        + "beside it that was filled 12 ticks ago"))
                .thenSucceed();
    }

    /**
     * One with room and nothing to draw from is ticked no more either. A store of FE that is there all at once, by a block
     * that says so to the capability system and changes nothing else, fills it.
     */
    @GameTest(template = PLATFORM, timeoutTicks = 400)
    public static void nothingTicksAnEnergyInjectorWithNothingToDrawFrom(GameTestHelper helper) {
        Counted injector = stand(helper, ONE, true);
        injector.energyStorage().setEnergy(injector.energyStorage().capacity() - 400);
        helper.setBlock(ONE.above(), ForeignInventories.STAND_IN);
        int[] before = new int[1];
        helper.startSequence()
                .thenIdle(UNTIL_IT_RESTS)
                .thenExecute(() -> {
                    helper.assertTrue(injector.isAtRest(), "an Energy Injector with nothing beside it to draw from is still ticked after "
                            + UNTIL_IT_RESTS + " ticks");
                    before[0] = injector.ticks;
                })
                .thenIdle(30)
                .thenExecute(() -> {
                    helper.assertTrue(injector.ticks == before[0], "an Energy Injector with nothing to draw from was ticked "
                            + (injector.ticks - before[0]) + " times in 30 ticks");
                    ForeignInventories.offer(helper, ONE.above(), new ForeignInventories.Battery(1_000, 1_000, 1_000));
                })
                .thenIdle(12)
                .thenExecute(() -> helper.assertTrue(injector.energyStorage().isFull(), "a store of FE came up beside an Energy Injector at "
                        + "rest, and 12 ticks later it still holds " + injector.energyStorage().stored() + " of "
                        + injector.energyStorage().capacity() + " FE: it slept through it"))
                .thenSucceed();
    }

    /** A config read again that gives it a bigger buffer reaches one at rest: it is filled from the source beside it. */
    @GameTest(template = PLATFORM, batch = BIGGER, timeoutTicks = 400)
    public static void aBiggerBufferFromTheConfigEndsTheRest(GameTestHelper helper) {
        Counted injector = stand(helper, ONE, true);
        long bare = injector.energyStorage().capacity();
        injector.energyStorage().setEnergy(bare);
        ForeignInventories.install(helper, ONE.above(), new ForeignInventories.Battery(Long.MAX_VALUE, 4 * bare, Integer.MAX_VALUE));
        helper.startSequence()
                .thenIdle(UNTIL_IT_RESTS)
                .thenExecute(() -> {
                    helper.assertTrue(injector.isAtRest(), "the rig: a full Energy Injector is not at rest");
                    ServerConfig.LINK_INJECTOR_CAPACITY.set(2 * bare);
                    ServerConfig.invalidate();
                })
                .thenIdle(30)
                .thenExecute(() -> helper.assertTrue(injector.energyStorage().stored() == 2 * bare, "the config doubled the buffer of an "
                        + "Energy Injector at rest beside a full source, and 30 ticks later it holds "
                        + injector.energyStorage().stored() + " of " + 2 * bare + " FE"))
                .thenSucceed();
    }

    @AfterBatch(batch = BIGGER)
    public static void afterTheBiggerBuffer(ServerLevel level) {
        ServerConfig.LINK_INJECTOR_CAPACITY.set(ServerConfig.LINK_INJECTOR_CAPACITY.getDefault());
        ServerConfig.invalidate();
    }

    /**
     * A chunk nobody is near stays in memory for a while, and whoever comes back in time finds it as it was: nothing loads that would
     * tick its blocks again. A rest that ended meanwhile, since the lights were to go out or a block beside it said that what it
     * offers is another thing now, left an Energy Injector that nothing ever ticked again (2026-12-31).
     */
    @GameTest(template = PLATFORM, timeoutTicks = 800)
    public static void aRestEndsWhileItsChunkIsOnlyInMemory(GameTestHelper helper) {
        HeldChunks chunk = new HeldChunks(helper, -74_000, -71_200);
        BlockPos shining = chunk.of(4, 100, 4);
        BlockPos dark = chunk.of(4, 100, 10);
        chunk.hold(HeldChunks.TICKED);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(chunk.isThere(), "the chunk is there"))
                .thenExecute(() -> {
                    for (BlockPos pos : List.of(shining, dark)) {
                        Counted injector = stand(helper, pos, true);
                        injector.energyStorage().setEnergy(injector.energyStorage().capacity());
                        ForeignInventories.install(helper, pos.above(), new ForeignInventories.Battery(1_000_000, 1_000_000, 1_000_000));
                    }
                })
                .thenIdle(UNTIL_IT_RESTS)
                .thenExecute(() -> {
                    helper.assertTrue(at(helper, dark).isAtRest() && !at(helper, dark).isLit(), "the rig: a full Energy Injector is dark and at rest");
                    at(helper, shining).energyStorage().consume(1_000);
                })
                .thenWaitUntil(() -> helper.assertTrue(at(helper, shining).isAtRest() && at(helper, shining).isLit(), "the rig: an Energy Injector "
                        + "filled up again is at rest with its lights on"))
                .thenExecute(() -> chunk.hold(HeldChunks.ONLY_IN_MEMORY))
                .thenWaitUntil(() -> helper.assertTrue(!chunk.isThere(), "the chunk is only in memory"))
                .thenExecute(() -> helper.getLevel().invalidateCapabilities(helper.absolutePos(dark.above())))
                .thenIdle(UNTIL_IT_RESTS)
                .thenExecute(() -> chunk.hold(HeldChunks.TICKED))
                .thenWaitUntil(() -> helper.assertTrue(chunk.isThere(), "the chunk is there again"))
                .thenIdle(5)
                .thenExecute(() -> {
                    for (BlockPos pos : List.of(shining, dark)) {
                        at(helper, pos).energyStorage().consume(1_000);
                    }
                })
                .thenIdle(15)
                .thenExecute(() -> {
                    for (BlockPos pos : List.of(shining, dark)) {
                        helper.assertTrue(at(helper, pos).energyStorage().isFull(), "nobody was near for " + UNTIL_IT_RESTS + " ticks, and since then the "
                                + "Energy Injector that was " + (pos == shining ? "lit" : "dark") + " draws nothing from the battery beside it");
                    }
                })
                .thenIdle(UNTIL_IT_RESTS)
                .thenExecute(() -> {
                    for (BlockPos pos : List.of(shining, dark)) {
                        helper.assertTrue(at(helper, pos).isAtRest() && !at(helper, pos).isLit(), "an Energy Injector whose chunk was only in memory "
                                + "for a while goes to rest and dark as before");
                    }
                    chunk.letGo();
                })
                .thenSucceed();
    }

    // ------------------------------------------------------------------ the same with one that never rests

    private static final int PAIRS = 9;
    private static final int PLAYED_TICKS = 700;

    /** One of the two: an Energy Injector, the source beside it and the place of a redstone block over it. */
    private record Half(BlockPos injector, BlockPos source, BlockPos signal, boolean mayRest) {
    }

    private static final class Pair {
        private final int number;
        private final RandomSource random;
        private final List<Half> halves;
        private final List<String> played = new ArrayList<>();
        private int wait;

        private Pair(int number, long seed, List<Half> halves) {
            this.number = number;
            this.random = RandomSource.create(seed);
            this.halves = halves;
        }
    }

    /**
     * FE in and out, upgrades, sides and automatic transfer in the window, a source that comes, fills up, runs dry and goes, a
     * redstone signal, a turn, a save and a load, a block another mod lifts and sets down, a time wand: after each of them the
     * one that rests holds what the one that never rests holds, its source too, and its lights are on when the other's are.
     */
    @GameTest(template = ARENA, timeoutTicks = 1200)
    public static void whatRestsDoesWhatOneThatNeverRestsDoes(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        List<Pair> pairs = new ArrayList<>();
        for (int number = 0; number < PAIRS; number++) {
            List<Half> halves = new ArrayList<>();
            for (int half = 0; half < 2; half++) {
                BlockPos pos = new BlockPos(1 + 3 * (number % 3), 1 + 3 * (number / 3), 2 + 4 * half);
                halves.add(new Half(pos, pos.east(), pos.above(), half == 0));
                stand(helper, pos, half == 0);
            }
            pairs.add(new Pair(number, 20_261_231L + 7 * number, halves));
        }
        int[] tick = {0};
        int[] rested = {0};
        Map<String, Integer> outOfRest = new TreeMap<>();
        List<String> wrong = new ArrayList<>();
        helper.startSequence()
                .thenExecuteFor(PLAYED_TICKS, () -> {
                    tick[0]++;
                    for (Pair pair : pairs) {
                        String here = look(helper, pair.halves.get(0));
                        String there = look(helper, pair.halves.get(1));
                        rested[0] += at(helper, pair.halves.get(0).injector).isAtRest() ? 1 : 0;
                        if (!here.equals(there) && wrong.size() < 3) {
                            wrong.add("pair " + pair.number + ", tick " + tick[0] + ", after " + pair.played.subList(Math.max(0, pair.played.size() - 4),
                                    pair.played.size()) + ": the one that rests " + here + ", the one that never does " + there);
                        }
                        if (--pair.wait <= 0) {
                            play(helper, player, pair, tick[0], outOfRest);
                        }
                    }
                })
                .thenExecute(() -> {
                    helper.assertTrue(wrong.isEmpty(), "a machine at rest slept through something: " + wrong);
                    int ended = outOfRest.values().stream().mapToInt(Integer::intValue).sum();
                    helper.assertTrue(rested[0] > PLAYED_TICKS && outOfRest.size() >= 9, "the rig: only " + rested[0] + " of "
                            + PAIRS * PLAYED_TICKS + " ticks at rest, and " + ended + " rests ended by " + outOfRest);
                    ActualGenerators.LOGGER.info("[at rest] {} of {} ticks at rest, ended by {}", rested[0], PAIRS * PLAYED_TICKS, outOfRest);
                })
                .thenSucceed();
    }

    /** What there is to see of one of the two. */
    private static String look(GameTestHelper helper, Half half) {
        Counted injector = at(helper, half.injector);
        String source = helper.getBlockState(half.source).is(ForeignInventories.STAND_IN)
                ? String.valueOf(ForeignInventories.at(helper, half.source, ForeignInventories.Battery.class).stored()) : "none";
        return "holds " + injector.energyStorage().stored() + " of " + injector.energyStorage().capacity() + " FE, lit " + injector.isLit()
                + ", source " + source;
    }

    /** One thing, done to both halves in the same tick with the same numbers. */
    private static void play(GameTestHelper helper, Player player, Pair pair, int tick, Map<String, Integer> outOfRest) {
        RandomSource random = pair.random;
        boolean atRest = at(helper, pair.halves.getFirst().injector).isAtRest();
        // One at rest gets something that may end it, any other is filled every other time, so that there is a rest to end.
        int what = atRest || random.nextBoolean() ? 1 + random.nextInt(14) : 0;
        long much = 1 + random.nextInt(random.nextBoolean() ? 2_000 : 40_000_000);
        int side = random.nextInt(6);
        boolean flag = random.nextBoolean();
        int times = 1 + random.nextInt(25);
        String name = "";
        for (Half half : pair.halves) {
            name = play(helper, player, half, what, much, side, flag, times);
        }
        if (name.isEmpty()) {
            return;
        }
        pair.played.add(tick + " " + name);
        if (atRest) {
            outOfRest.merge(name, 1, Integer::sum);
        }
        pair.wait = what != 0 || random.nextInt(4) == 0 ? 1 + random.nextInt(24) : UNTIL_IT_RESTS - 10 + random.nextInt(15);
    }

    private static String play(GameTestHelper helper, Player player, Half half, int what, long much, int side, boolean flag, int times) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(half.injector);
        Counted injector = at(helper, half.injector);
        switch (what) {
            case 0 -> {
                injector.energyStorage().setEnergy(injector.energyStorage().capacity());
                return "filled";
            }
            case 1 -> {
                injector.energyStorage().extractEnergy((int) much, false);
                return "FE taken";
            }
            case 2 -> {
                injector.energyStorage().consume(much);
                return "FE paid";
            }
            case 3 -> {
                injector.energyStorage().receiveEnergy((int) much, false);
                return "FE given";
            }
            case 4 -> {
                boolean fitted = injector.upgradeInventory().count(UpgradeType.ENERGY) > 0;
                injector.upgradeInventory().setStackInSlot(UpgradeType.ENERGY.ordinal(),
                        fitted ? ItemStack.EMPTY : new ItemStack(ModItems.ENERGY_UPGRADE.get(), 1 + side));
                return fitted ? "upgrades out" : "upgrades in";
            }
            case 5 -> {
                press(injector, player, MachineMenu.sideButton(TransferKind.ENERGY, RelativeSide.byOrdinal(side), flag));
                return "a side turned";
            }
            case 6 -> {
                press(injector, player, MachineMenu.autoButton(TransferKind.ENERGY, flag));
                return flag ? "automatic push" : "automatic pull";
            }
            case 7 -> {
                // Set quietly: a source that fills up tells nobody.
                boolean there = helper.getBlockState(half.source).is(ForeignInventories.STAND_IN);
                ForeignInventories.Battery battery = new ForeignInventories.Battery(200_000_000L, much, 5_000_000);
                if (there && flag) {
                    helper.setBlock(half.source, Blocks.AIR);
                    return "source gone";
                }
                ForeignInventories.install(helper, half.source, battery);
                return "source there";
            }
            case 8 -> {
                helper.setBlock(half.signal, helper.getBlockState(half.signal).isAir() ? Blocks.REDSTONE_BLOCK : Blocks.AIR);
                return "signal";
            }
            case 9 -> {
                BlockState state = helper.getBlockState(half.injector);
                Direction front = Direction.from2DDataValue(side);
                level.setBlockAndUpdate(at, state.setValue(MachineBlock.FACING, front));
                injector.turned();
                return "turned";
            }
            case 10 -> {
                CompoundTag saved = injector.saveWithFullMetadata(level.registryAccess());
                Counted back = new Counted(at, helper.getBlockState(half.injector), half.mayRest);
                level.removeBlockEntity(at);
                back.loadWithComponents(saved, level.registryAccess());
                level.setBlockEntity(back);
                return "saved and loaded";
            }
            case 11 -> {
                level.removeBlockEntity(at);
                level.setBlockEntity(injector);
                return "lifted and set down";
            }
            case 12 -> {
                // The turn this tick had for the other one is over: one at rest gets it here, so that both had the same.
                Hurried.tick(level, at, times + (injector.isAtRest() ? 1 : 0), () -> { });
                return "time wand";
            }
            case 13 -> {
                CompoundTag saved = injector.saveWithFullMetadata(level.registryAccess());
                saved.getCompound("Energy").putLong("Energy", much);
                injector.loadWithComponents(saved, level.registryAccess());
                return "data changed by a command";
            }
            default -> {
                if (helper.getBlockState(half.source).is(ForeignInventories.STAND_IN)) {
                    ForeignInventories.at(helper, half.source, ForeignInventories.Battery.class).receiveEnergy((int) much, false);
                    return "source filled";
                }
                return "";
            }
        }
    }

    private static void press(Counted injector, Player player, int button) {
        if (injector.createMenu(1, player.getInventory(), player) instanceof MachineMenu menu) {
            menu.clickMenuButton(player, button);
        }
    }
}
