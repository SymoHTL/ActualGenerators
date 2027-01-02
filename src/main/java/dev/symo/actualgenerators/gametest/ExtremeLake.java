package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.machine.Halt;
import dev.symo.actualgenerators.machine.IoMode;
import dev.symo.actualgenerators.machine.MachineBlock;
import dev.symo.actualgenerators.machine.RelativeSide;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.machine.multiblock.HatchKind;
import dev.symo.actualgenerators.machine.multiblock.HatchSignal;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.world.PumpBlockEntity;
import dev.symo.actualgenerators.world.WorkArea;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Locale;

/**
 * A lake of lava behind glass, as wide as a Pump with the last tier reaches, and one Pump with every upgrade on its rim, set to
 * drain it. Its pad stands on Push: the lava goes straight into the Stratum Tank. One lever starts it. A drained lake stays
 * empty: the showroom has to be built anew for another.
 */
public final class ExtremeLake extends ExtremeBuild {
    public static final String LAKE = "extreme_lake";
    private static final int FLUID = 1;
    private static final int LEVER_CHANNEL = 2;

    // ------------------------------------------------------------------ the plan, seen from above: x east, z south; y 1 is the ground

    /** Inside the glass: the area of a Pump with an Ultimate Tier Upgrade. */
    static final int EDGE = 33;
    static final int DEEP = 16;
    private static final BlockPos BASIN = new BlockPos(0, 2, 4);
    private static final int FAR_WALL = EDGE + 1;
    private static final int MIDDLE = EDGE / 2 + 1;
    private static final BlockPos PUMP = BASIN.offset(MIDDLE, DEEP, 0);

    private static final int STORES = FAR_WALL + 4;
    private static final int STORE_SIZE = 7;
    private static final BlockPos TANK = new BlockPos(STORES, 2, 5);
    private static final int VAULT_SIZE = 5;
    private static final BlockPos VAULT = new BlockPos(STORES, 2, 16);
    private static final Vec3i SIZE = withAnArray(new Vec3i(STORES + STORE_SIZE + 2, DEEP + 5, BASIN.getZ() + FAR_WALL + 1));
    private static final BlockPos LEVER_PAD_ON = BASIN.offset(MIDDLE, 0, 0);
    private static final BlockPos LEVER = LEVER_PAD_ON.offset(1, 0, -1);
    /** What a Pump with everything in it drains in a tick, once its Overclock Upgrades are warm. */
    static final int BUCKETS = 63;
    /** Past the extreme farm, the Crushers and the mob farm. */
    private static final int FROM_THE_BASE = 210;

    public ExtremeLake() {
        super(LAKE, "Extreme Lake", 0xE8742A, "Power", "Into the tank", "Lever");
    }

    public static BlockPos originBeside(BlockPos baseOrigin) {
        return westOf(baseOrigin, FROM_THE_BASE, SIZE);
    }

    @Override
    public Vec3i claim() {
        return SIZE;
    }

    /** Before the glass, the lever within reach. */
    @Override
    public BlockPos viewpoint() {
        return LEVER.north(2);
    }

    @Override
    public float viewPitch() {
        return -20;
    }

    @Override
    BlockPos lever() {
        return LEVER;
    }

    @Override
    StoreRigs.Store vault() {
        return StoreRigs.vault(helper(), VAULT, VAULT_SIZE);
    }

    StoreRigs.Store tank() {
        return StoreRigs.tank(helper(), TANK, STORE_SIZE);
    }

    PumpBlockEntity pump() {
        return EnergyBalanceTests.at(helper(), PUMP, PumpBlockEntity.class);
    }

    /** Every spot of the lake, from the bottom up. */
    static Iterable<BlockPos> lake() {
        return BlockPos.betweenClosed(BASIN.offset(1, 0, 1), BASIN.offset(EDGE, DEEP - 1, EDGE));
    }

    /** How many sources are gone since the last call; each is poured back, and no other hears of it. */
    int pourBack(GameTestHelper helper) {
        int gone = 0;
        for (BlockPos at : lake()) {
            if (!helper.getLevel().getFluidState(helper.absolutePos(at)).isSource()) {
                quietly(helper, at, Blocks.LAVA.defaultBlockState());
                gone++;
            }
        }
        return gone;
    }

    @Override
    void lay(GameTestHelper helper) {
        basin(helper);
        pump(helper);
        StoreRigs.Store tank = tank();
        ShowroomStores.fill(helper, tank, HatchSignal.ITEMS);
        tank.lay(HatchKind.FLUID);
        ShowroomStations.take(pad("Tank in", tank.crown(), Direction.UP), FLUID, TransferKind.FLUID, 0);
        power(helper, DARMSTADTIUM);
        fedByAnArray(helper);
        ShowroomStations.send(pad("Lever", LEVER_PAD_ON, Direction.NORTH), LEVER_CHANNEL, TransferKind.REDSTONE);
        lever(helper, LEVER, Direction.SOUTH, false);
        int north = 8;
        ShowroomStations.sign(helper, LEVER.east(), north, "Extreme lake:", "pull the lever", "and the Pump", "drains it");
        ShowroomStations.sign(helper, LEVER_PAD_ON.offset(-1, 0, -1), north, "Lava,",
                String.format(Locale.ROOT, "%,d buckets,", EDGE * EDGE * DEEP), "one Pump,", "all upgrades");
        ShowroomStations.sign(helper, TANK.offset(STORE_SIZE / 2 + 1, 0, -1), north, "Stratum Tank:", "where the", "lava goes", "");
        lightRoof(helper, tank);
        lightRoof(helper, vault());
        lightGround(helper, at -> true);
    }

    private static void basin(GameTestHelper helper) {
        BlockState glass = Blocks.GLASS.defaultBlockState();
        for (int column = 0; column <= FAR_WALL; column++) {
            for (int row = 0; row <= FAR_WALL; row++) {
                quietly(helper, BASIN.offset(column, -1, row), Blocks.DEEPSLATE_BRICKS.defaultBlockState());
                if (column == 0 || column == FAR_WALL || row == 0 || row == FAR_WALL) {
                    for (int y = 0; y < DEEP; y++) {
                        quietly(helper, BASIN.offset(column, y, row), glass);
                    }
                }
            }
        }
        for (BlockPos at : lake()) {
            quietly(helper, at, Blocks.LAVA.defaultBlockState());
        }
    }

    private void pump(GameTestHelper helper) {
        helper.setBlock(PUMP, ModBlocks.PUMP.get().defaultBlockState().setValue(MachineBlock.FACING, Direction.SOUTH));
        PumpBlockEntity pump = pump();
        ShowroomMiner.fit(helper, PUMP, pump);
        pump.setMode(PumpBlockEntity.DRAIN);
        pump.setArea(new WorkArea(EDGE, DEEP, EDGE, 0, (DEEP - 1) / 2 - DEEP, 1 + (EDGE - 1) / 2));
        pump.sideConfig().set(TransferKind.FLUID, RelativeSide.BACK, IoMode.OUTPUT);
        pump.sideConfig().set(TransferKind.ENERGY, RelativeSide.BACK, IoMode.INPUT);
        pump.sideConfig().setAuto(TransferKind.FLUID, true, true);
        pump.invalidateCapabilitiesOnSideChange();
        PadFace pad = pad("Pump", PUMP, Direction.NORTH);
        ShowroomStations.take(pad, POWER, TransferKind.ENERGY, 0);
        ShowroomStations.door(pad, FLUID, TransferKind.FLUID);
        ShowroomStations.take(pad, LEVER_CHANNEL, TransferKind.REDSTONE, 0);
    }

    @Override
    void look(GameTestHelper helper, long now) {
        watch.stands("the lava's Stratum Tank", tank().tank(), now);
        PumpBlockEntity pump = pump();
        watch.see("the Pump full of power, waiting for the lever", pump.halt() == Halt.REDSTONE
                && pump.energyStorage().stored() == pump.energyStorage().capacity(), now, pump.halt() + ", " + pump.energyStorage().stored()
                + " of " + pump.energyStorage().capacity() + " FE");
        watch.see("nothing in the tank yet", tank().tank().held() == 0, now);
    }
}
