package dev.symo.actualgenerators.gametest;

import com.mojang.logging.LogUtils;
import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.machine.Halt;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.gametest.framework.GameTestSequence;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.slf4j.Logger;

import java.util.List;

/**
 * The gates of the showroom's extreme builds that need no other mod (the farm's: {@link ExtremeFarmTests}): each stands as the
 * showroom lays it and is left alone but for a click on its lever and one more. In a batch each, since all machines that work in
 * the world share what a tick may hold ({@code maxWorkPerTickOfAll}).
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class ExtremeBuildTests {
    private static final Logger LOGGER = LogUtils.getLogger();
    /** Until every Overclock Upgrade is warm, which takes them 1,200 ticks. */
    static final int WARMUP = 1_300;
    /** What a tick's ticks have on their way, and the signal. */
    static final int UNDERWAY = 100;
    private static final int WATCHED = 100;
    /** Places past the stations' of {@link BenchStations} that no other test takes: the farm's is 12. */
    private static final int CRUSHERS_AT = 15;
    private static final int MOBS_AT = 18;
    private static final int LAKE_AT = 21;

    private ExtremeBuildTests() {
    }

    /** Lays a build far from every test and waits until it stands whole. Whatever becomes of the test, it is taken down at the end. */
    static GameTestSequence standing(GameTestHelper helper, ExtremeBuild build, int place) {
        ServerLevel level = helper.getLevel();
        // On the ground, as the showroom and the benchmark lay it: a dark strip of grass beside it is seen here too.
        BlockPos column = new BlockPos((BenchStations.all().size() + place) * BenchStations.FAR_STEP, 0, BenchStations.FAR_Z);
        List<ChunkPos> chunks = BenchStations.chunksOver(column, build.claim(), BenchStations.MARGIN);
        Runnable end = () -> {
            build.remove();
            chunks.forEach(chunk -> level.setChunkForced(chunk.x, chunk.z, false));
        };
        helper.testInfo.addListener(new GameTestListener() {
            @Override
            public void testStructureLoaded(GameTestInfo test) {
            }

            @Override
            public void testPassed(GameTestInfo test, GameTestRunner runner) {
                end.run();
            }

            @Override
            public void testFailed(GameTestInfo test, GameTestRunner runner) {
                LOGGER.info("[showroom] at the failure: {}: {}", build.name(), build.did());
                end.run();
            }

            @Override
            public void testAddedForRerun(GameTestInfo old, GameTestInfo next, GameTestRunner runner) {
            }
        });
        chunks.forEach(chunk -> level.setChunkForced(chunk.x, chunk.z, true));
        return helper.startSequence()
                .thenWaitUntil(() -> {
                    if (BenchStations.notTicking(level, chunks) != null) {
                        throw new GameTestAssertException(build.name() + ": a chunk at the far place is not ticking");
                    }
                })
                .thenExecute(() -> build.build(level, BenchStations.groundOrigin(level, column.getX(), column.getZ())))
                // A store stands a tick after it is laid.
                .thenIdle(5)
                .thenExecute(() -> {
                    if (build.finishes()) {
                        build.finish();
                    }
                })
                .thenWaitUntil(() -> {
                    String wrong = build.wrong();
                    if (wrong != null) {
                        throw new GameTestAssertException(build.name() + ": " + wrong);
                    }
                })
                .thenIdle(UNDERWAY);
    }

    static void pull(ExtremeBuild build) {
        LogicPadTests.rightClick(build.helper(), LogicPadTests.testPlayer(build.helper(), "showroom", 2), build.lever(), false);
    }

    static PowerBook book(ExtremeBuild build) {
        return new PowerBook(build.name(), build.helper().getLevel(), List.of(build));
    }

    static void assertNothingLiesAbout(GameTestHelper helper, ExtremeBuild build) {
        assertNoMoreLiesAbout(helper, build, 0);
    }

    private static void assertNoMoreLiesAbout(GameTestHelper helper, ExtremeBuild build, int most) {
        List<String> lying = helper.getLevel().getEntitiesOfClass(ItemEntity.class, build.room()).stream()
                .map(item -> item.getItem() + " for " + item.getAge() + " ticks at " + helper.relativePos(item.blockPosition()).toShortString()).toList();
        if (!lying.isEmpty()) {
            LOGGER.info("[showroom] {}: {} things lie about, the first is {}", build.name(), lying.size(), lying.getFirst());
        }
        helper.assertTrue(lying.size() <= most, lying.size() + " things lie about on " + build.name() + ", the first is " + (lying.isEmpty() ? "" : lying.getFirst()));
    }

    /** Warm, the largest Crusher never waits: one batch follows the other, and all of the dust arrives. */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = "empty", batch = "extremeCrushers", timeoutTicks = 6000)
    public static void theLargestCrusherNeverWaits(GameTestHelper helper) {
        ExtremeCrushers build = new ExtremeCrushers();
        long[] ore = new long[1];
        long[] dust = new long[1];
        int[] waits = new int[1];
        PowerBook[] power = new PowerBook[1];
        int ticks = 50 * ExtremeCrushers.TICKS;
        int batches = 50 * ExtremeCrushers.BATCH;
        standing(helper, build, CRUSHERS_AT)
                .thenExecute(() -> {
                    helper.assertValueEqual(build.crusher().maxBatch(), ExtremeCrushers.BATCH, "ores the largest takes at once with every upgrade");
                    helper.assertValueEqual(build.dust().depot().held(), 0L, "the dust before anybody pulled the lever");
                    pull(build);
                })
                .thenIdle(WARMUP)
                .thenExecute(() -> {
                    ore[0] = build.ore().depot().held();
                    dust[0] = build.dust().depot().held();
                    power[0] = book(build);
                })
                .thenExecuteFor(ticks, () -> {
                    power[0].count();
                    waits[0] += build.crusher().isWorking() ? 0 : 1;
                })
                .thenExecute(() -> {
                    long took = ore[0] - build.ore().depot().held();
                    long made = build.dust().depot().held() - dust[0];
                    LOGGER.info("[showroom] the extreme Crusher: {} ore and {} dust in {} ticks", took, made, ticks);
                    power[0].row();
                    power[0].assertTheVaultsAreKeptFull();
                    helper.assertValueEqual(waits[0], 0, "ticks of " + ticks + " in which the Crusher waited");
                    // A batch or two may lie on one side of the window or the other, and as much of what a pad sends at once.
                    helper.assertTrue(Math.abs(took - batches) <= batches / 10, took + " ore in " + ticks + " ticks and not " + batches);
                    helper.assertTrue(made >= 2L * batches * 9 / 10, made + " dust in " + ticks + " ticks, less than two for an ore");
                    assertNothingLiesAbout(helper, build);
                    pull(build);
                })
                .thenIdle(UNDERWAY)
                .thenExecute(() -> dust[0] = build.dust().depot().held())
                .thenIdle(UNDERWAY)
                .thenExecute(() -> helper.assertValueEqual(build.dust().depot().held(), dust[0], "the dust a while after the lever was pushed back"))
                .thenSucceed();
    }

    /**
     * With the lamps lit nothing spawns. The lever lets the dark in, and the pylon, cold as it is, keeps the room from filling up,
     * with the loot in the Depot and the experience in the tank. With the lamps lit again no more come. Once in some
     * thousand ticks it has struck the last of them down just before the next ones come: it finds nobody and looks again after
     * {@code idleRecheckTicks}, and the room is crowded until it has caught up. So a crowd that stays is the fault, and not one that was there.
     */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = "empty", batch = "extremeMobs", timeoutTicks = 6000)
    public static void oneArcPylonKeepsADarkRoomEmpty(GameTestHelper helper) {
        ExtremeMobFarm farm = new ExtremeMobFarm();
        PairsBenchmark.Watcher[] near = new PairsBenchmark.Watcher[1];
        int[] dead = new int[1];
        int[] most = new int[1];
        int[] crowded = new int[1];
        PowerBook[] power = new PowerBook[1];
        helper.testInfo.addListener(new GameTestListener() {
            @Override
            public void testStructureLoaded(GameTestInfo test) {
            }

            @Override
            public void testPassed(GameTestInfo test, GameTestRunner runner) {
                leave();
            }

            @Override
            public void testFailed(GameTestInfo test, GameTestRunner runner) {
                leave();
            }

            private void leave() {
                if (near[0] != null) {
                    near[0].leave();
                }
            }

            @Override
            public void testAddedForRerun(GameTestInfo old, GameTestInfo next, GameTestRunner runner) {
            }
        });
        standing(helper, farm, MOBS_AT)
                // A spawner works only with a player near it.
                .thenExecute(() -> near[0] = new PairsBenchmark.Watcher(helper.getLevel(),
                        Vec3.atCenterOf(farm.helper().absolutePos(farm.viewpoint())), false))
                .thenIdle(UNDERWAY)
                .thenExecute(() -> {
                    helper.assertValueEqual(farm.mobs().size(), 0, "mobs in the room while its lamps are lit");
                    pull(farm);
                })
                .thenIdle(UNDERWAY)
                .thenExecute(() -> power[0] = book(farm))
                .thenExecuteFor(WATCHED, () -> {
                    power[0].count();
                    int alive = 0;
                    for (Mob mob : farm.mobs()) {
                        alive += mob.isAlive() ? 1 : 0;
                        dead[0] += mob.deathTime == 1 ? 1 : 0;
                    }
                    most[0] = Math.max(most[0], alive);
                    crowded[0] += alive >= ExtremeMobFarm.ROOM_FOR * 3 / 4 ? 1 : 0;
                })
                .thenExecute(() -> {
                    LOGGER.info("[showroom] the extreme mob farm: {} mobs in {} ticks, at most {} alive, {} ticks crowded, {} things and {} mB of experience", dead[0],
                            WATCHED, most[0], crowded[0], farm.depot().depot().held(), farm.tank().tank().held());
                    power[0].row();
                    power[0].assertTheVaultsAreKeptFull();
                    helper.assertTrue(dead[0] > WATCHED, "only " + dead[0] + " mobs in " + WATCHED + " ticks");
                    helper.assertTrue(crowded[0] < WATCHED / 2, "up to " + most[0] + " mobs stood in the room, crowded for " + crowded[0] + " of " + WATCHED
                            + " ticks, and with " + ExtremeMobFarm.ROOM_FOR + " its spawners stop");
                    helper.assertTrue(farm.depot().depot().held() > 0, "no loot has come into the Depot");
                    helper.assertTrue(farm.tank().tank().held() > 0, "no experience has come into the tank");
                    // Seen once in fifty runs, one thing: a mob in this crowd can also die of something that is no arc, and what it drops is not the pylon's.
                    assertNoMoreLiesAbout(helper, farm, dead[0] / 500);
                    pull(farm);
                })
                .thenIdle(UNDERWAY)
                .thenExecute(() -> farm.mobs().forEach(Mob::discard))
                .thenIdle(UNDERWAY)
                .thenExecute(() -> helper.assertValueEqual(farm.mobs().size(), 0, "mobs that came after the lamps were lit again"))
                .thenSucceed();
    }

    /** One Pump drains all of the lake, and every bucket of it is in the tank; nothing flows on behind it. */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = "empty", batch = "extremeLake", timeoutTicks = 6000)
    public static void onePumpDrainsTheLakeToTheLastBucket(GameTestHelper helper) {
        ExtremeLake lake = new ExtremeLake();
        long all = (long) ExtremeLake.EDGE * ExtremeLake.EDGE * ExtremeLake.DEEP * 1_000;
        int[] ticks = new int[1];
        PowerBook[] power = new PowerBook[1];
        standing(helper, lake, LAKE_AT)
                .thenExecute(() -> {
                    helper.assertValueEqual(lake.tank().tank().held(), 0L, "what is in the tank before anybody pulled the lever");
                    power[0] = book(lake);
                    pull(lake);
                })
                .thenWaitUntil(() -> {
                    ticks[0]++;
                    power[0].count();
                    helper.assertValueEqual(lake.tank().tank().held(), all, "mB of the lake that are in the tank");
                })
                .thenExecute(() -> {
                    LOGGER.info("[showroom] the extreme lake: drained in {} ticks", ticks[0]);
                    power[0].row();
                    power[0].assertTheVaultsAreKeptFull();
                })
                .thenIdle(UNDERWAY)
                .thenExecute(() -> {
                    int wet = 0;
                    for (BlockPos at : ExtremeLake.lake()) {
                        wet += lake.helper().getLevel().getFluidState(lake.helper().absolutePos(at)).isEmpty() ? 0 : 1;
                    }
                    helper.assertValueEqual(wet, 0, "spots of the drained lake with lava in them");
                    helper.assertValueEqual(lake.pump().halt(), Halt.NO_SOURCE, "what the Pump says at the dry lake");
                    helper.assertValueEqual(lake.tank().tank().held(), all, "mB in the tank a while after");
                })
                .thenSucceed();
    }
}
