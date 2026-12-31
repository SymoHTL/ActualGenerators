package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.logistics.LinkNetworkManager;
import dev.symo.actualgenerators.logistics.PadAction;
import dev.symo.actualgenerators.logistics.PadChannel;
import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.machine.RedstoneMode;
import dev.symo.actualgenerators.machine.TransferKind;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static dev.symo.actualgenerators.gametest.LogicPadTests.manager;
import static dev.symo.actualgenerators.gametest.LogicPadTests.pad;
import static dev.symo.actualgenerators.gametest.LogicPadTests.padBlock;

/**
 * What a field of small sources costs a network: two hundred blocks with a little FE each, solar panels as a player lays them,
 * into five that take it. Every source asks the doors for itself, so the question is how often a door is asked, most of all a full
 * one, which gives the same answer two hundred times.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class PadEnergyFieldTests {
    private static final String ARENA = "arena";
    private static final int SOURCES = 200;
    private static final int DOORS = 5;
    private static final int LITTLE = 1_600;
    private static final int ROUNDS = 40;

    private PadEnergyFieldTests() {
    }

    /** A store of FE that counts how often it is asked. */
    private static final class Asked implements IEnergyStorage {
        private long stored;
        private long capacity;
        private int asked;

        @Override
        public int receiveEnergy(int most, boolean simulate) {
            asked++;
            int taken = (int) Math.max(0, Math.min(capacity - stored, most));
            if (!simulate) {
                stored += taken;
            }
            return taken;
        }

        @Override
        public int extractEnergy(int most, boolean simulate) {
            asked++;
            int given = (int) Math.max(0, Math.min(stored, most));
            if (!simulate) {
                stored -= given;
            }
            return given;
        }

        @Override
        public int getEnergyStored() {
            return (int) Math.min(stored, Integer.MAX_VALUE);
        }

        @Override
        public int getMaxEnergyStored() {
            return (int) Math.min(capacity, Integer.MAX_VALUE);
        }

        @Override
        public boolean canExtract() {
            return true;
        }

        @Override
        public boolean canReceive() {
            return true;
        }
    }

    @GameTest(template = ARENA, timeoutTicks = 400)
    public static void twoHundredSmallSourcesIntoFiveDoorsStayCheap(GameTestHelper helper) {
        LinkNetworkManager manager = manager(helper);
        List<Asked> stores = new ArrayList<>();
        UUID network = null;
        for (int x = 1; x <= 8 && stores.size() < SOURCES + DOORS; x++) {
            for (int z = 1; z <= 8 && stores.size() < SOURCES + DOORS; z++) {
                for (int y = 1; y <= 7 && stores.size() < SOURCES + DOORS; y += 2) {
                    // A store with its pad on top of it, column beside column.
                    Asked store = new Asked();
                    ForeignInventories.install(helper, new BlockPos(x, y, z), store);
                    BlockPos on = new BlockPos(x, y + 1, z);
                    pad(helper, on, Direction.DOWN);
                    PadFace face = padBlock(helper, on).face(Direction.DOWN);
                    network = manager.join(face, network);
                    PadChannel link = face.link(0, TransferKind.ENERGY);
                    boolean door = stores.size() < DOORS;
                    link.setRole(door, !door);
                    link.setRedstoneMode(PadAction.OUT, RedstoneMode.ALWAYS);
                    stores.add(store);
                }
            }
        }
        helper.assertValueEqual(stores.size(), SOURCES + DOORS, "stores in the rig");
        List<Asked> doors = stores.subList(0, DOORS);
        List<Asked> sources = stores.subList(DOORS, stores.size());
        long time = helper.getLevel().getGameTime();
        StringBuilder said = new StringBuilder();
        for (int full = 0; full <= DOORS; full += full == 0 ? DOORS - 1 : 1) {
            long best = Long.MAX_VALUE;
            int asks = 0;
            for (int round = 0; round < ROUNDS; round++) {
                for (Asked source : sources) {
                    source.capacity = LITTLE;
                    source.stored = LITTLE;
                }
                for (int door = 0; door < DOORS; door++) {
                    doors.get(door).stored = 0;
                    doors.get(door).capacity = door < full ? 0 : Long.MAX_VALUE;
                    doors.get(door).asked = 0;
                }
                time += 10_000;
                long start = System.nanoTime();
                boolean moved = manager.passNow(network, time);
                best = Math.min(best, System.nanoTime() - start);
                helper.assertValueEqual(moved, full < DOORS, "whether a pass with " + full + " of " + DOORS + " doors full moved anything");
                asks = doors.stream().mapToInt(door -> door.asked).sum();
                long came = doors.stream().mapToLong(door -> door.stored).sum();
                helper.assertValueEqual(came, full < DOORS ? (long) SOURCES * LITTLE : 0L, "FE that came out of " + SOURCES + " sources of " + LITTLE);
            }
            helper.assertTrue(asks <= SOURCES * (full + 2), "with " + full + " of " + DOORS + " doors full they were asked " + asks + " times by "
                    + SOURCES + " sources: a full one says no once to each, and one with room is asked and then given");
            said.append(full).append(" of ").append(DOORS).append(" full: ").append(best / 1_000).append(" us, the doors asked ").append(asks).append(" times; ");
        }
        ActualGenerators.LOGGER.info("[perf] a pass of {} small sources of FE into {} doors, all due at once: {}", SOURCES, DOORS, said);
        helper.succeed();
    }
}
