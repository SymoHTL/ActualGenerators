package dev.symo.actualgenerators.gametest;

import com.mojang.logging.LogUtils;
import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.machine.Halt;
import dev.symo.actualgenerators.machine.Movers;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.slf4j.Logger;

import java.util.List;

/**
 * The gate of {@link ExtremeFarm}, among the pack's mods only: it stands as the showroom lays it and is left alone but for a
 * click on its lever and one more.
 */
@PrefixGameTestTemplate(false)
public final class ExtremeFarmTests {
    private static final Logger LOGGER = LogUtils.getLogger();
    /** Until every Overclock Upgrade is warm, which takes them 1,200 ticks; until then an operation is two or three ticks long. */
    private static final int WARMUP = 1_300;
    private static final int WATCHED = 200;
    /** Nothing else works in the world meanwhile: all machines that do share what a tick may hold ({@code maxWorkPerTickOfAll}). */
    private static final String ALONE = "extremeFarm";
    /** What a tick's ticks have on their way, and the signal. */
    private static final int UNDERWAY = 100;
    /** Crops a tick it cut when it was measured (2027-01-01), of 113 that could ripen; a crop gives one thing at least. */
    private static final int A_TICK = 101;

    private ExtremeFarmTests() {
    }

    /**
     * With the lever off every crop ripens and stays; a click and one Harvester keeps up with the field, all of it straight into
     * the Depot, with nothing in its slots after a tick and nothing on the ground, and its window never says "Idle"; a second click
     * and it stands still.
     */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = "empty", batch = ALONE, timeoutTicks = 6000)
    public static void oneHarvesterKeepsUpWithTheExtremeFarm(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ExtremeFarm farm = new ExtremeFarm();
        BlockPos origin = new BlockPos((BenchStations.all().size() + 12) * BenchStations.FAR_STEP, helper.absolutePos(BlockPos.ZERO).getY(),
                BenchStations.FAR_Z);
        List<ChunkPos> chunks = BenchStations.chunksOver(origin, farm.claim(), BenchStations.MARGIN);
        Runnable end = () -> {
            farm.remove();
            chunks.forEach(chunk -> level.setChunkForced(chunk.x, chunk.z, false));
        };
        helper.testInfo.addListener(new GameTestListener() {
            @Override
            public void testStructureLoaded(GameTestInfo test) {
            }

            @Override
            public void testPassed(GameTestInfo test, GameTestRunner runner) {
            }

            @Override
            public void testFailed(GameTestInfo test, GameTestRunner runner) {
                LOGGER.info("[showroom] at the failure: farm: {}", farm.did());
                end.run();
            }

            @Override
            public void testAddedForRerun(GameTestInfo old, GameTestInfo next, GameTestRunner runner) {
            }
        });
        chunks.forEach(chunk -> level.setChunkForced(chunk.x, chunk.z, true));
        long[] lay = new long[1];
        int[] held = new int[1];
        int[] idle = new int[1];
        helper.startSequence()
                .thenWaitUntil(() -> {
                    if (BenchStations.notTicking(level, chunks) != null) {
                        throw new GameTestAssertException("the extreme farm: a chunk at the far place is not ticking");
                    }
                })
                .thenExecute(() -> farm.build(level, origin))
                .thenWaitUntil(() -> {
                    String wrong = farm.wrong();
                    if (wrong != null) {
                        throw new GameTestAssertException("the extreme farm: " + wrong);
                    }
                })
                .thenIdle(UNDERWAY)
                .thenExecute(() -> {
                    helper.assertValueEqual(ripe(farm), (long) farm.crops().size(), "crops that stand ripe while the lever is off");
                    helper.assertValueEqual(farm.depot().depot().held(), 0L, "what lies in the Depot before anybody pulled the lever");
                    pull(farm);
                })
                .thenIdle(WARMUP)
                .thenExecute(() -> lay[0] = farm.depot().depot().held())
                .thenExecuteFor(WATCHED, () -> {
                    held[0] += Movers.isEmpty(farm.harvester().outputHandler()) ? 0 : 1;
                    idle[0] += farm.harvester().displayedEnergyRate() == 0 || farm.harvester().halt() != Halt.NONE ? 1 : 0;
                })
                .thenExecute(() -> {
                    long came = farm.depot().depot().held() - lay[0];
                    LOGGER.info("[showroom] the extreme farm: {} items in {} ticks into the Depot, {} of {} crops ripe", came, WATCHED,
                            ripe(farm), farm.crops().size());
                    helper.assertValueEqual(idle[0], 0, "ticks of " + WATCHED + " in which its window said that it does nothing");
                    helper.assertValueEqual(held[0], 0, "ticks of " + WATCHED + " after which something lay in the Harvester's slots and not in the Depot");
                    helper.assertTrue(came > A_TICK * WATCHED * 3 / 4, "in " + WATCHED + " ticks only " + came + " items came into the Depot");
                    helper.assertTrue(ripe(farm) * 5 < farm.crops().size(), ripe(farm) + " of " + farm.crops().size() + " crops stand ripe");
                    helper.assertValueEqual(farm.crops().stream().filter(crop -> farm.ageAt(crop) < 0).count(), 0L, "crops that are gone");
                    int dropped = level.getEntitiesOfClass(ItemEntity.class, AABB.encapsulatingFullBlocks(origin, origin.offset(farm.claim()))).size();
                    helper.assertValueEqual(dropped, 0, "items that lie about on the farm");
                    pull(farm);
                })
                .thenIdle(UNDERWAY)
                .thenExecute(() -> lay[0] = farm.depot().depot().held())
                .thenIdle(UNDERWAY)
                .thenExecute(() -> {
                    helper.assertValueEqual(farm.depot().depot().held(), lay[0], "what lies in the Depot a while after the lever was pushed back");
                    end.run();
                })
                .thenSucceed();
    }

    private static long ripe(ExtremeFarm farm) {
        return farm.crops().stream().filter(farm::isRipe).count();
    }

    private static void pull(ExtremeFarm farm) {
        LogicPadTests.rightClick(farm.helper(), LogicPadTests.testPlayer(farm.helper(), "showroom", 2), farm.lever(), false);
    }
}
