package dev.symo.actualgenerators.gametest;

import com.mojang.logging.LogUtils;
import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.machine.Halt;
import dev.symo.actualgenerators.machine.Movers;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.slf4j.Logger;


/**
 * The gate of {@link ExtremeFarm}, among the pack's mods only: it stands as the showroom lays it and is left alone but for a
 * click on its lever and one more.
 */
@PrefixGameTestTemplate(false)
public final class ExtremeFarmTests {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final int WATCHED = 200;
    /** Nothing else works in the world meanwhile: all machines that do share what a tick may hold ({@code maxWorkPerTickOfAll}). */
    private static final String ALONE = "extremeFarm";
    /** Past the stations of {@link BenchStations}, as the places of {@link ExtremeBuildTests} are. */
    private static final int PLACE = 12;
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
        ExtremeFarm farm = new ExtremeFarm();
        long[] lay = new long[1];
        int[] held = new int[1];
        int[] idle = new int[1];
        PowerBook[] power = new PowerBook[1];
        ExtremeBuildTests.standing(helper, farm, PLACE)
                .thenExecute(() -> {
                    helper.assertValueEqual(ripe(farm), (long) farm.crops().size(), "crops that stand ripe while the lever is off");
                    helper.assertValueEqual(farm.depot().depot().held(), 0L, "what lies in the Depot before anybody pulled the lever");
                    ExtremeBuildTests.pull(farm);
                })
                .thenIdle(ExtremeBuildTests.WARMUP)
                .thenExecute(() -> {
                    lay[0] = farm.depot().depot().held();
                    power[0] = ExtremeBuildTests.book(farm);
                })
                .thenExecuteFor(WATCHED, () -> {
                    power[0].count();
                    held[0] += Movers.isEmpty(farm.harvester().outputHandler()) ? 0 : 1;
                    idle[0] += farm.harvester().displayedEnergyRate() == 0 || farm.harvester().halt() != Halt.NONE ? 1 : 0;
                })
                .thenExecute(() -> {
                    long came = farm.depot().depot().held() - lay[0];
                    LOGGER.info("[showroom] the extreme farm: {} items in {} ticks into the Depot, {} of {} crops ripe", came, WATCHED,
                            ripe(farm), farm.crops().size());
                    power[0].row();
                    power[0].assertTheVaultsAreKeptFull();
                    helper.assertValueEqual(idle[0], 0, "ticks of " + WATCHED + " in which its window said that it does nothing");
                    helper.assertValueEqual(held[0], 0, "ticks of " + WATCHED + " after which something lay in the Harvester's slots and not in the Depot");
                    helper.assertTrue(came > A_TICK * WATCHED * 3 / 4, "in " + WATCHED + " ticks only " + came + " items came into the Depot");
                    helper.assertTrue(ripe(farm) * 5 < farm.crops().size(), ripe(farm) + " of " + farm.crops().size() + " crops stand ripe");
                    helper.assertValueEqual(farm.crops().stream().filter(crop -> farm.ageAt(crop) < 0).count(), 0L, "crops that are gone");
                    ExtremeBuildTests.assertNothingLiesAbout(helper, farm);
                    ExtremeBuildTests.pull(farm);
                })
                .thenIdle(ExtremeBuildTests.UNDERWAY)
                .thenExecute(() -> lay[0] = farm.depot().depot().held())
                .thenIdle(ExtremeBuildTests.UNDERWAY)
                .thenExecute(() -> helper.assertValueEqual(farm.depot().depot().held(), lay[0], "what lies in the Depot a while after the lever was pushed back"))
                .thenSucceed();
    }

    private static long ripe(ExtremeFarm farm) {
        return farm.crops().stream().filter(farm::isRipe).count();
    }
}
