package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.bench.BenchBridge;
import dev.symo.actualgenerators.bench.Showroom;
import dev.symo.actualgenerators.bench.ShowroomFrames;
import dev.symo.actualgenerators.logistics.LogicPadBlockEntity;
import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.logistics.PadRef;
import dev.symo.actualgenerators.machine.MachineTier;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Sheep;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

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
    /** The height of the showroom's ground where it is laid here: the chunk miner takes ground to dig, which this flat world has none of. */
    private static final int SHOWROOM_GROUND = 64;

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
    public static void theTallestCrudeBlastFurnaceSmeltsAtItsStation(GameTestHelper helper) {
        BenchStations.prove(helper, "crude_blast_furnace");
    }

    @GameTest(template = EMPTY, batch = BenchStations.BATCH, timeoutTicks = 500)
    public static void theLargestElectricBlastFurnaceSmeltsAtItsStation(GameTestHelper helper) {
        BenchStations.prove(helper, "electric_blast_furnace");
    }

    @GameTest(template = EMPTY, batch = BenchStations.BATCH, timeoutTicks = 500)
    public static void theLargestResonanceCrusherCrushesAtItsStation(GameTestHelper helper) {
        BenchStations.prove(helper, "resonance_crusher");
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

    @GameTest(template = EMPTY, batch = BenchStations.BATCH, timeoutTicks = 500)
    public static void theContainmentCellHoldsItsHoleAtItsStation(GameTestHelper helper) {
        BenchStations.prove(helper, "containment_cell");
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
     * tap's room cut, every site built, none of them on another or in the way of the path, wherever in its
     * chunk the spawn lies (the chunk miner moves with that), and the tap not under a site that digs. What a
     * site does once it stands is the test above; the deletion of the last level and the light on
     * a client's screen are nobody's. A site of other mods' blocks may be missing where they are.
     * The animals of the new world are led off the ground first: a sheep stood where a drawer was to
     * be placed by hand, and the whole site of the other mods was missing for it (2026-12-28).
     */
    @GameTest(template = EMPTY, batch = BenchStations.BATCH)
    public static void theShowroomIsLaidWhole(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos spawn = new BlockPos((BenchStations.all().size() + 6) * BenchStations.FAR_STEP,
                helper.absolutePos(BlockPos.ZERO).getY(), BenchStations.FAR_Z);
        List<Sheep> flock = new ArrayList<>();
        for (int step = 0; step < 20; step++) {
            Sheep sheep = EntityType.SHEEP.create(level);
            sheep.moveTo(spawn.getX() + 0.5, SHOWROOM_GROUND + 2, spawn.getZ() + 4 * step + 0.5);
            level.getChunkAt(sheep.blockPosition());
            level.addFreshEntity(sheep);
            flock.add(sheep);
        }
        Showroom.Laid laid = Showroom.lay(level, spawn, SHOWROOM_GROUND);
        long stood = flock.stream().filter(sheep -> laid.room().contains(sheep.position())).count();
        List<String> stand = flock.stream().filter(sheep -> !sheep.isRemoved() && laid.room().contains(sheep.position()))
                .map(sheep -> sheep.blockPosition().toShortString()).toList();
        flock.forEach(Entity::discard);
        List<String> slow = new ArrayList<>();
        Set<PadRef> pads = LogicPadTests.manager(helper).pads(laid.base().network());
        for (PadRef pad : pads) {
            PadFace face = helper.getLevel().getBlockEntity(pad.at().pos()) instanceof LogicPadBlockEntity block ? block.face(pad.face()) : null;
            if (face == null || face.tier() != MachineTier.NETHERITE) {
                slow.add(pad.at().pos().toShortString() + " " + (face == null ? "is not there" : "has " + face.tier()));
            }
        }
        int counted = pads.size();
        laid.sites().reversed().forEach(site -> site.station().remove());
        laid.tap().remove();
        laid.base().remove();
        helper.assertTrue(counted > 20 && slow.isEmpty(), "of the base's " + counted + " pads these are not Netherite: " + slow);
        List<String> allowed = laid.sites().stream().filter(site -> site.station().unavailable() != null)
                .map(site -> site.name() + ": " + site.station().unavailable()).toList();
        helper.assertValueEqual(laid.missing(), allowed, "what of the showroom does not stand");
        helper.assertTrue(stood > 10 && stand.isEmpty(), "of " + stood + " sheep on the showroom's ground these still stand there: " + stand);
        helper.succeed();
    }

    /**
     * The showroom's chunk miner on a hill with a cave, a lake and lava in it: it stands whole and nothing runs before the
     * lever; a click on that starts it, floor after floor, and what it digs arrives in the Depot, with Fortune to the last
     * block; a second click stops it and a third takes it down to the bedrock. Nothing outside of its one chunk is
     * touched, and nobody who walks about there gets into the hole.
     */
    @GameTest(template = EMPTY, batch = BenchStations.BATCH, timeoutTicks = 8000)
    public static void theChunkMinerDigsItsChunkAndNothingElse(GameTestHelper helper) {
        ShowroomMinerProof.prove(helper, (BenchStations.all().size() + 9) * BenchStations.FAR_STEP);
    }

    /**
     * The frames of the showroom's places ({@code /showroom frames}): those of the five seconds after
     * the chunks have come and no others, a row a place; a place one turned away at, and one with a
     * window open, is not run and says so, and after a {@code /showroom go} one walks off freely.
     */
    @GameTest(template = EMPTY, batch = BenchStations.BATCH)
    public static void theFramesOfAPlaceAreThoseOfOneWhoStandsThere(GameTestHelper helper) {
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        List<ShowroomFrames.Stop> stops = List.of(new ShowroomFrames.Stop("gate", 10, 70, 10, 0, 30),
                new ShowroomFrames.Stop("farm", 20, 70, 10, 180, 30), new ShowroomFrames.Stop("tap", 30, 70, 10, 0, 20));
        int[] through = new int[1];
        ShowroomFrames.everywhere(player, stops, (who, name) -> stops.stream().filter(stop -> stop.name().equals(name))
                .forEach(stop -> who.moveTo(stop.x(), stop.y(), stop.z(), stop.yaw(), stop.pitch())), () -> through[0]++);
        List<String> rows = new ArrayList<>();
        int at = 0;
        for (int tick = 0; tick < 3 * (ShowroomFrames.SETTLE + ShowroomFrames.MEASURE) + 10; tick++, at++) {
            String row = ShowroomFrames.tick(player, 12);
            if (row != null) {
                rows.add(row);
                at = -1;
            }
            if (rows.size() == 1 && at == ShowroomFrames.SETTLE + 20) {
                player.setYRot(90);
            }
            // While the chunks come a frame takes 50 ms; then 2 ms, and one in a hundred 12.
            for (int frame = 0; frame < 5; frame++) {
                BenchBridge.frame(at < ShowroomFrames.SETTLE ? 50_000_000L : tick % 20 == 0 && frame == 0 ? 12_000_000L : 2_000_000L,
                        1_000_000L, rows.size() == 2, false, true, 2560, 1440);
            }
        }
        helper.assertTrue(rows.size() == 3, "rows of three places: " + rows);
        helper.assertValueEqual(through[0], 1, "how often it says that every place is through");
        helper.assertTrue(rows.get(0).startsWith("[showroom] frames at=gate fps=476 frame_ms mean=2.10 worst1pct=12.00 max=12.00 render_ms mean=1.00 window=2560x1440 chunks=12"),
                "the frames of a place one stood still at: " + rows.get(0));
        helper.assertValueEqual(rows.get(1), "[showroom] frames at=farm NOT_RUN you moved or turned", "the row of a place one turned away at");
        helper.assertValueEqual(rows.get(2), "[showroom] frames at=tap NOT_RUN a window was open", "the row of a place with a window open");
        ShowroomFrames.at(player, stops.getFirst());
        for (int tick = 0; tick < 2 * (ShowroomFrames.SETTLE + ShowroomFrames.MEASURE); tick++) {
            helper.assertTrue(ShowroomFrames.tick(player, 12) == null, "somebody who walked off after /showroom go is measured");
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY, batch = BenchStations.BATCH)
    public static void noShowroomStationIsFedByCode(GameTestHelper helper) {
        ShowroomStations.assertNothingIsFedByCode();
        helper.succeed();
    }
}
