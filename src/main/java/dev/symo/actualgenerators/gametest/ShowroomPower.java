package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.generator.TeslaArrayBlockEntity;
import dev.symo.actualgenerators.generator.TeslaShape;
import dev.symo.actualgenerators.logistics.EnergyInjectorBlockEntity;
import dev.symo.actualgenerators.logistics.PadChannel;
import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.machine.MachineBlockEntity;
import dev.symo.actualgenerators.machine.RedstoneMode;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.machine.multiblock.HatchKind;
import dev.symo.actualgenerators.machine.multiblock.HatchSignal;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.state.properties.AttachFace;

import java.util.List;

/**
 * The Factory's Power House: two Tesla Arrays of the smallest size under the open sky, and a
 * Hydrostatic Generator and a Spawner Siphon, the first day's generators, feed one Flux Vault, which
 * stands between them and the machines; the Energy Injector beside the vault pays for the network.
 * A third array waits for the lever at the street, whose signal goes over a pad channel. It makes
 * the network, so it is built first.
 */
public final class ShowroomPower extends ShowroomFactory.Hall {
    private static final int VAULT_SIZE = 5;
    private static final BlockPos VAULT = new BlockPos(3, 2, 7);
    private static final BlockPos INJECTOR = VAULT.offset(VAULT_SIZE / 2, 0, VAULT_SIZE);
    /** Silver Flux Crystals in its racks. */
    private static final int CRYSTALS = 2;
    /** What the vault still holds at the end, with every machine of the Factory at work for minutes. */
    private static final long SPARE_FE = 10_000_000;
    /** Range upgrades of the injector: 128 blocks from the middle of the network's pads, the Factory from end to end. */
    private static final int RANGE = 3;

    private static final BlockPos HYDROSTATIC = new BlockPos(9, 2, 7);
    private static final BlockPos SIPHON = new BlockPos(9, 2, 12);

    private static final int ARRAY_SIZE = TeslaShape.MIN_SIZE;
    /** The ones that always run: 56,000 FE a tick each under a clear sky, where the whole Factory with its Workshop takes about as much as one. */
    private static final List<BlockPos> RUNNING = List.of(new BlockPos(17, 2, 15), new BlockPos(28, 2, 15));
    /** The one behind the lever. */
    private static final BlockPos ARRAY = new BlockPos(44, 2, 15);
    /** Water for one storm, which the array takes only when nobody else wants it. */
    private static final int STORM_WATER = 64_000;
    private static final BlockPos LEVER = new BlockPos(30, 3, 5);

    ShowroomPower(ShowroomFactory factory) {
        super(factory, "power", new Vec3i(38, 0, ShowroomFactory.DEEP),
                new Vec3i(59, TeslaShape.layout(ARRAY_SIZE).height() + 4, ShowroomFactory.DEEP));
    }

    @Override
    void furnish(GameTestHelper helper) {
        factory.open(helper);
        vault(helper);
        ShowroomStations.hydrostatic(helper, HYDROSTATIC);
        ShowroomStations.send(pad("Hydrostatic out", HYDROSTATIC, Direction.SOUTH), ShowroomFactory.GENERATORS, TransferKind.ENERGY);
        ShowroomStations.siphon(helper, SIPHON);
        ShowroomStations.send(pad("Siphon out", SIPHON, Direction.UP), ShowroomFactory.GENERATORS, TransferKind.ENERGY);
        running(helper);
        array(helper);
        sign(5, 4, "Flux Vault:", "generators in,", "out to the", "injector first");
        sign(9, 4, "Hydrostatic", "Generator and", "Spawner Siphon:", "> Flux Vault");
        sign(17, 4, "Tesla Arrays:", "power out of", "the open sky", "> Flux Vault");
        sign(32, 4, "One more array:", "it waits. Pull", "the lever", "to start it");
    }

    private static StoreRigs.Store store(GameTestHelper helper) {
        return StoreRigs.vault(helper, VAULT, VAULT_SIZE);
    }

    private void vault(GameTestHelper helper) {
        StoreRigs.Store store = store(helper);
        store.inside().forEach(at -> StoreRigs.rack(helper, at, CRYSTALS));
        stands("Flux Vault", store.controllerPos(), ShowroomStores.fill(helper, store, HatchSignal.ENERGY));
        store.lay(HatchKind.ENERGY);

        ShowroomStations.take(pad("Generators in", store.crown(), Direction.UP), ShowroomFactory.GENERATORS, TransferKind.ENERGY, 0);
        ShowroomStations.send(pad("Machines out", store.floor(), Direction.EAST), ShowroomFactory.MACHINES, TransferKind.ENERGY);

        EnergyInjectorBlockEntity injector = ShowroomStations.machine(helper, INJECTOR, ModBlocks.ENERGY_INJECTOR.get(),
                EnergyInjectorBlockEntity.class);
        injector.linkUpgrades().setStackInSlot(EnergyInjectorBlockEntity.SLOT_RANGE,
                new ItemStack(ModItems.LINK_RANGE_UPGRADE.get(), RANGE));
        if (LogicPadTests.manager(helper).joinInjector(injector, factory.network()) == null) {
            throw new GameTestAssertException("the rig: the Factory's injector could not join its network");
        }
        // Before every machine: they have room for more than the first minutes give, and a network
        // whose injector is empty moves no item.
        powered("Injector first", INJECTOR, Direction.UP).link(ShowroomFactory.MACHINES, TransferKind.ENERGY)
                .setPriority(PadChannel.MAX_PRIORITY);
    }

    private static String name(BlockPos running) {
        return "Tesla Array " + (RUNNING.indexOf(running) + 1) + " of the Power House";
    }

    private void running(GameTestHelper helper) {
        for (BlockPos centre : RUNNING) {
            ShowroomStations.ArrayDoors doors = ShowroomStations.array(helper, centre, ARRAY_SIZE);
            stands(name(centre), MultiblockRigs.arrayPos(centre, ARRAY_SIZE), doors.lamp());
            ShowroomStations.send(pad("Tesla Array out", doors.power(), Direction.EAST), ShowroomFactory.GENERATORS, TransferKind.ENERGY);
        }
    }

    private void array(GameTestHelper helper) {
        ShowroomStations.ArrayDoors doors = ShowroomStations.array(helper, ARRAY, ARRAY_SIZE);
        stands("Tesla Array", MultiblockRigs.arrayPos(ARRAY, ARRAY_SIZE), null);
        BlockPos controller = MultiblockRigs.arrayPos(ARRAY, ARRAY_SIZE);
        EnergyBalanceTests.at(helper, controller, TeslaArrayBlockEntity.class).setRedstoneMode(RedstoneMode.WITH_SIGNAL);
        ShowroomStations.send(pad("Tesla Array out", doors.power(), Direction.EAST), ShowroomFactory.GENERATORS, TransferKind.ENERGY);
        PadFace water = pad("Tesla Array water", doors.water(), Direction.WEST);
        ShowroomStations.take(water, ShowroomFactory.WATER, TransferKind.FLUID, STORM_WATER);
        water.link(ShowroomFactory.WATER, TransferKind.FLUID).setPriority(PadChannel.MIN_PRIORITY);

        // The lever stands on a post at the street; the pad on the post sends its signal, and the one
        // beside the controller hands it to the wall, which the controller hears.
        helper.setBlock(LEVER.below(), Blocks.CHISELED_STONE_BRICKS);
        helper.setBlock(LEVER, Blocks.LEVER.defaultBlockState().setValue(LeverBlock.FACE, AttachFace.FLOOR)
                .setValue(LeverBlock.FACING, Direction.NORTH));
        ShowroomStations.send(pad("Array lever", LEVER.below(), Direction.SOUTH), ShowroomFactory.ARRAY, TransferKind.REDSTONE);
        ShowroomStations.take(pad("Array switch", controller.west(), Direction.NORTH), ShowroomFactory.ARRAY, TransferKind.REDSTONE, 0);
    }

    @Override
    void look(GameTestHelper helper, long now) {
        for (BlockPos at : List.of(HYDROSTATIC, SIPHON)) {
            watch.drawn(helper.getBlockState(at).getBlock().getName().getString() + " of the Power House",
                    EnergyBalanceTests.at(helper, at, MachineBlockEntity.class), now);
        }
        for (BlockPos centre : RUNNING) {
            watch.drawn(name(centre), EnergyBalanceTests.at(helper, MultiblockRigs.arrayPos(centre, ARRAY_SIZE), TeslaArrayBlockEntity.class), now);
        }
    }

    private long vaultHolds() {
        return store(helper()).vault().energyStorage().stored();
    }

    /**
     * The generators keep up: every machine has worked, and the vault is not empty.
     */
    void assertItKeepsUp() {
        if (vaultHolds() < SPARE_FE) {
            throw new GameTestAssertException("the Factory's generators do not keep up: with every machine at work the Flux Vault holds "
                    + vaultHolds() + " FE, less than " + SPARE_FE);
        }
    }

    @Override
    void takenDown(GameTestHelper helper) {
        factory.close(helper);
    }

    // ------------------------------------------------------------------ the lever

    /** The array has made nothing so far, since nobody asked it to; then the lever is pulled as a player pulls it. */
    void pullTheLever() {
        long made = arrayHolds();
        if (made != 0) {
            throw new GameTestAssertException("the Tesla Array made " + made + " FE before anybody pulled its lever");
        }
        LogicPadTests.rightClick(helper(), LogicPadTests.testPlayer(helper(), "showroom", 2), LEVER, false);
    }

    /** Power of its own in the Tesla Array: the lever's signal has come over the pads. */
    void assertTheArrayRuns() {
        if (arrayHolds() <= 0) {
            throw new GameTestAssertException("the Tesla Array still makes nothing with its lever pulled");
        }
    }

    private long arrayHolds() {
        return EnergyBalanceTests.at(helper(), MultiblockRigs.arrayPos(ARRAY, ARRAY_SIZE), TeslaArrayBlockEntity.class)
                .energyStorage().stored();
    }
}
