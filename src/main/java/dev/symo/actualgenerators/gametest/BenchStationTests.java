package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.bench.Showroom;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

/**
 * The gate of the bench world's stations ({@link BenchStations}): each is built once on this
 * server, far from every test, run through its phases and held to its own account of whether
 * that was a measurement. A station that stands there and does nothing would otherwise put a
 * clean-looking row into a benchmark file.
 *
 * <p>The tests have a batch of their own, so what they build ticks beside no test that times
 * anything. The stations of other mods (Pipez, Logistics Network) are proved in
 * {@link CompatTests}; the client's half of a stop (frames, the hologram on screen, the overlay
 * of a held Linking Tool) cannot be proved on a server and is not.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class BenchStationTests {
    /** The 3x3x3 template with nothing in it: a station is built far away, not in the test's box. */
    private static final String EMPTY = "empty";

    private BenchStationTests() {
    }

    @GameTest(template = EMPTY, batch = BenchStations.BATCH, timeoutTicks = 2600)
    public static void thePadHallMovesItsItemsInEverySpread(GameTestHelper helper) {
        BenchStations.prove(helper, "pads_items");
    }

    @GameTest(template = EMPTY, batch = BenchStations.BATCH, timeoutTicks = 500)
    public static void thePadsMoveFluidAndEnergyAtTheirStation(GameTestHelper helper) {
        BenchStations.prove(helper, "pads_fluid_energy");
    }

    @GameTest(template = EMPTY, batch = BenchStations.BATCH, timeoutTicks = 500)
    public static void theLargestAnnihilationFurnaceBurnsAtItsStation(GameTestHelper helper) {
        BenchStations.prove(helper, "annihilation_furnace");
    }

    @GameTest(template = EMPTY, batch = BenchStations.BATCH, timeoutTicks = 500)
    public static void theTallestCrudeBlastFurnaceSmeltsAtItsStation(GameTestHelper helper) {
        BenchStations.prove(helper, "crude_blast_furnace");
    }

    @GameTest(template = EMPTY, batch = BenchStations.BATCH, timeoutTicks = 500)
    public static void theLargestElectricBlastFurnaceSmeltsAtItsStation(GameTestHelper helper) {
        BenchStations.prove(helper, "electric_blast_furnace");
    }

    @GameTest(template = EMPTY, batch = BenchStations.BATCH, timeoutTicks = 500)
    public static void theLargestRefineryRefinesAtItsStation(GameTestHelper helper) {
        BenchStations.prove(helper, "refinery");
    }

    @GameTest(template = EMPTY, batch = BenchStations.BATCH, timeoutTicks = 500)
    public static void theLargestChemicalReactorReactsAtItsStation(GameTestHelper helper) {
        BenchStations.prove(helper, "chemical_reactor");
    }

    @GameTest(template = EMPTY, batch = BenchStations.BATCH, timeoutTicks = 500)
    public static void theLargestGrowthChamberGrowsAtItsStation(GameTestHelper helper) {
        BenchStations.prove(helper, "growth_chamber");
    }

    @GameTest(template = EMPTY, batch = BenchStations.BATCH, timeoutTicks = 500)
    public static void theLargestDrillingRigDrillsAtItsStation(GameTestHelper helper) {
        BenchStations.prove(helper, "drilling_rig");
    }

    @GameTest(template = EMPTY, batch = BenchStations.BATCH, timeoutTicks = 500)
    public static void theLargestParticleColliderCollidesAtItsStation(GameTestHelper helper) {
        BenchStations.prove(helper, "particle_collider");
    }

    @GameTest(template = EMPTY, batch = BenchStations.BATCH, timeoutTicks = 500)
    public static void theLargestGeothermalTapTapsAtItsStation(GameTestHelper helper) {
        BenchStations.prove(helper, "geothermal_tap");
    }

    /** The clear phase reads the array under a clear sky, so the test says what the sky is. */
    @GameTest(template = EMPTY, batch = BenchStations.BATCH, timeoutTicks = 800)
    public static void theLargestTeslaArrayRunsClearAndUnderItsOwnStorm(GameTestHelper helper) {
        helper.getLevel().setWeatherParameters(6_000, 0, false, false);
        BenchStations.prove(helper, "tesla_array");
    }

    @GameTest(template = EMPTY, batch = BenchStations.BATCH, timeoutTicks = 500)
    public static void theLargestFluxVaultIsChargedAndDrainedAtItsStation(GameTestHelper helper) {
        BenchStations.prove(helper, "flux_vault");
    }

    @GameTest(template = EMPTY, batch = BenchStations.BATCH, timeoutTicks = 500)
    public static void theLargestStratumTankIsFilledAndDrainedAtItsStation(GameTestHelper helper) {
        BenchStations.prove(helper, "stratum_tank");
    }

    @GameTest(template = EMPTY, batch = BenchStations.BATCH, timeoutTicks = 500)
    public static void theLargestDepotIsFilledAndEmptiedAtItsStation(GameTestHelper helper) {
        BenchStations.prove(helper, "depot");
    }

    @GameTest(template = EMPTY, batch = BenchStations.BATCH, timeoutTicks = 700)
    public static void everyMachineOfTheHallRuns(GameTestHelper helper) {
        BenchStations.prove(helper, "machine_hall");
    }

    @GameTest(template = EMPTY, batch = BenchStations.BATCH, timeoutTicks = 500)
    public static void theHologramStationAsksForTheLargestPreview(GameTestHelper helper) {
        BenchStations.prove(helper, "hologram");
    }

    /**
     * The showroom's base and tap, built and then left alone: every multiblock formed with a
     * hatch of every kind it takes, steel, aluminium, oxidised copper and stripped books in the
     * product chest, every generator drawn from, every redstone hatch's lamp lit; and the five plants
     * on its power, a product of each that hands one on in their chest. The collider is the slowest:
     * its beam climbs for a minute first. Then the Factory's four halls that need no other mod, their
     * gold followed from the chest to the ingots in the Depot, and the lever of their Tesla Array.
     */
    @GameTest(template = EMPTY, batch = BenchStations.BATCH, timeoutTicks = 4000)
    public static void theShowroomRunsOnItsOwn(GameTestHelper helper) {
        ShowroomStations.prove(helper);
    }

    /**
     * The showroom laid as a launch lays it, in one go round one spawn: the ground flattened, the
     * tap's room cut, every site built, none of them on another or in the way of the path. What a
     * site does once it stands is the test above; the deletion of the last level and the light on
     * a client's screen are nobody's. A site of other mods' blocks may be missing where they are.
     */
    @GameTest(template = EMPTY, batch = BenchStations.BATCH)
    public static void theShowroomIsLaidWhole(GameTestHelper helper) {
        Showroom.Laid laid = Showroom.lay(helper.getLevel(), new BlockPos((BenchStations.all().size() + 6) * BenchStations.FAR_STEP,
                helper.absolutePos(BlockPos.ZERO).getY(), BenchStations.FAR_Z));
        laid.sites().reversed().forEach(site -> site.station().remove());
        laid.tap().remove();
        laid.base().remove();
        List<String> allowed = laid.sites().stream().filter(site -> site.station().unavailable() != null)
                .map(site -> site.name() + ": " + site.station().unavailable()).toList();
        helper.assertValueEqual(laid.missing(), allowed, "what of the showroom does not stand");
        helper.succeed();
    }

    @GameTest(template = EMPTY, batch = BenchStations.BATCH)
    public static void noShowroomStationIsFedByCode(GameTestHelper helper) {
        ShowroomStations.assertNothingIsFedByCode();
        helper.succeed();
    }
}
