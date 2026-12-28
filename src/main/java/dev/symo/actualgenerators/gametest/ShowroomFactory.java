package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.logistics.FilterContents;
import dev.symo.actualgenerators.logistics.LinkNetworkManager;
import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The showroom's Factory: one base as a player of a big pack has it, south of everything else, in
 * five halls on two streets, all on one pad network called {@link #NETWORK}. What one hall makes the
 * next one uses: the {@link ShowroomOre Ore Works} and the {@link ShowroomFarm Farm} fill the stores
 * of the {@link ShowroomWarehouse Warehouse}, the {@link ShowroomWorkshop Workshop}'s AE2 network
 * crafts out of them by itself, and the {@link ShowroomPower Power House} burns the cobblestone that
 * is left over and pays for all of it.
 *
 * <p>Built once and left alone, as the base is. What a player would have dug before lies in one
 * chest, the sugar cane of earlier harvests in another, what a mine leaves over in a third to start
 * the Annihilation Furnace with; the cane stands ripe and the oaks are grown.
 */
public final class ShowroomFactory {
    /** What the network is called in the Linking Tool's list. */
    public static final String NETWORK = "Factory";
    private static final int COLOUR = 0xF2A33A;

    // The sixteen channels, each named for a player who opens a pad.
    static final int GENERATORS = 0;
    static final int MACHINES = 1;
    static final int STORE = 2;
    static final int STONE = 3;
    static final int RAW_ORE = 4;
    static final int DUST = 5;
    static final int COAL = 6;
    static final int STEEL_MIX = 7;
    static final int GRAVEL = 8;
    static final int PUMPED = 9;
    static final int DRILLING = 10;
    static final int JOBS = 11;
    static final int RESULTS = 12;
    static final int GOODS = 13;
    static final int ARRAY = 14;
    static final int WATER = 15;

    private record Channel(int number, String name, TransferKind... kinds) {
    }

    private static final List<Channel> CHANNELS = List.of(
            new Channel(GENERATORS, "Generators", TransferKind.ENERGY),
            new Channel(MACHINES, "Machines", TransferKind.ENERGY),
            new Channel(STORE, "Into the store", TransferKind.ITEM, TransferKind.FLUID),
            new Channel(STONE, "Cobblestone", TransferKind.ITEM),
            new Channel(RAW_ORE, "Raw ore", TransferKind.ITEM),
            new Channel(DUST, "Dust", TransferKind.ITEM),
            new Channel(COAL, "Coal", TransferKind.ITEM),
            new Channel(STEEL_MIX, "Steel mix", TransferKind.ITEM),
            new Channel(GRAVEL, "Gravel", TransferKind.ITEM),
            new Channel(PUMPED, "Pump", TransferKind.FLUID),
            new Channel(DRILLING, "Drilling", TransferKind.ITEM, TransferKind.FLUID),
            new Channel(JOBS, "AE2 jobs", TransferKind.ITEM, TransferKind.FLUID),
            new Channel(RESULTS, "AE2 results", TransferKind.ITEM, TransferKind.FLUID),
            new Channel(GOODS, "Goods", TransferKind.ITEM),
            new Channel(ARRAY, "Array lever", TransferKind.REDSTONE),
            new Channel(WATER, "Water", TransferKind.FLUID));

    /** How far south the first hall's street lies from the base's corner, and how far west of it the first hall begins. */
    private static final int SOUTH = 62;
    private static final int WEST = 19;
    /** How deep a hall is, its street in front of it included. */
    static final int DEEP = 26;
    /** How wide the street is. */
    static final int STREET = 4;

    private final ShowroomPower power = new ShowroomPower(this);
    private final ShowroomWarehouse warehouse = new ShowroomWarehouse(this);
    private final List<Hall> halls = List.of(power, warehouse, new ShowroomOre(this), new ShowroomFarm(this), new ShowroomWorkshop(this));
    private @Nullable UUID network;

    /** Every hall in the order they are built: the first one makes the network, and is the last to be taken down. */
    public List<Hall> halls() {
        return halls;
    }

    public ShowroomPower power() {
        return power;
    }

    ShowroomWarehouse warehouse() {
        return warehouse;
    }

    /** Where the Factory's corner goes: south of the mods area and the plants. */
    public static BlockPos originBeside(BlockPos baseOrigin) {
        return baseOrigin.offset(-WEST, 0, SOUTH);
    }

    UUID network() {
        if (network == null) {
            throw new GameTestAssertException("the rig: the Power House is built first, it makes the Factory's network");
        }
        return network;
    }

    void open(GameTestHelper helper) {
        LinkNetworkManager manager = LogicPadTests.manager(helper);
        network = manager.create(NETWORK, helper.getLevel().dimension());
        manager.setColour(network, COLOUR);
        for (Channel channel : CHANNELS) {
            for (TransferKind kind : channel.kinds()) {
                manager.setChannelKind(network, channel.number(), kind, true);
            }
            manager.setChannelName(network, channel.number(), channel.name());
        }
    }

    void close(GameTestHelper helper) {
        UUID gone = network;
        network = null;
        if (gone != null) {
            LogicPadTests.manager(helper).delete(gone, LogicPadTests.testPlayer(helper, "showroom", 2));
        }
    }

    // ------------------------------------------------------------------ a hall

    /** One hall: a street with signs, a floor with lamps in it, and what stands there on the Factory's network. */
    public abstract static class Hall extends BenchStations.Station {
        /** How a sign is turned that a player reads from the street. */
        private static final int FROM_THE_STREET = 8;
        /** The most a line of a sign has room for, at the width of a wide letter. */
        private static final int SIGN_LINE = 15;
        private static final int LAMPS_APART = 6;

        final ShowroomFactory factory;
        final ShowroomStations.Watch watch = new ShowroomStations.Watch();
        private final String place;
        private final Vec3i corner;
        private final Vec3i size;
        private final Map<PadFace, String> pads = new LinkedHashMap<>();
        private final Map<String, BlockPos> lamps = new LinkedHashMap<>();
        private final Map<String, BlockPos> controllers = new LinkedHashMap<>();

        /** {@code place} is what {@code /showroom go} calls it; {@code corner} is where it lies in the Factory. */
        Hall(ShowroomFactory factory, String place, Vec3i corner, Vec3i size) {
            super("showroom_" + place, "running");
            this.factory = factory;
            this.place = place;
            this.corner = corner;
            this.size = size;
        }

        public final String place() {
            return place;
        }

        /** Its corner, from the Factory's. */
        public final BlockPos originIn(BlockPos factoryOrigin) {
            return factoryOrigin.offset(corner);
        }

        @Override
        public final Vec3i claim() {
            return size;
        }

        /** Where a player gets the hall in view: above its street, looking south and down. */
        @Override
        public BlockPos viewpoint() {
            return new BlockPos(size.getX() / 2, 16, -5);
        }

        /** What stands in it, on the floor that is laid already. */
        abstract void furnish(GameTestHelper helper);

        /** The checks of its own, beside those every hall is asked for. */
        abstract void look(GameTestHelper helper, long now);

        /** Whether it stands only among the pack's mods. */
        boolean amongMods() {
            return false;
        }

        /** Whether a spot is dark because it is meant to be. */
        boolean meantDark(BlockPos at) {
            return false;
        }

        @Override
        final void raise(GameTestHelper helper) {
            watch.start(helper.getLevel().getGameTime());
            for (int x = 0; x < size.getX(); x++) {
                for (int z = 0; z < size.getZ(); z++) {
                    helper.setBlock(new BlockPos(x, 1, z), floorAt(z));
                }
            }
            furnish(helper);
            for (int x = LAMPS_APART / 2; x < size.getX(); x += LAMPS_APART) {
                for (int z = 2; z < size.getZ(); z += LAMPS_APART) {
                    BlockPos at = new BlockPos(x, 1, z);
                    if (helper.getBlockState(at).is(floorAt(z)) && helper.getBlockState(at.above()).isAir()) {
                        helper.setBlock(at, Blocks.SEA_LANTERN);
                    }
                }
            }
            label(helper);
        }

        private static Block floorAt(int z) {
            return z < STREET ? Blocks.POLISHED_ANDESITE : Blocks.SMOOTH_STONE;
        }

        /** Every pad gets its label, and the network is woken: what a player does last. */
        final void label(GameTestHelper helper) {
            LinkNetworkManager manager = LogicPadTests.manager(helper);
            pads.forEach((pad, label) -> manager.relabel(pad, label, true, null));
            manager.wake(factory.network());
        }

        /** A pad on one side of a block. Pads that wear the same label are set the same, and stay so. */
        final PadFace pad(String label, BlockPos on, Direction side) {
            PadFace pad = ShowroomStations.pad(helper(), on.relative(side), side.getOpposite(), factory.network(), true);
            pads.put(pad, label);
            return pad;
        }

        /** A pad that brings power, and whatever else it is set to afterwards. */
        final PadFace powered(String label, BlockPos on, Direction side) {
            PadFace pad = pad(label, on, side);
            ShowroomStations.take(pad, MACHINES, TransferKind.ENERGY, 0);
            return pad;
        }

        static void filter(PadFace pad, int channel, TransferKind kind, ItemStack filter) {
            pad.filterHandler().setStackInSlot(PadFace.filterSlot(channel, kind), filter);
        }

        /** A multiblock to watch: its controller, and the lamp on its redstone hatch unless that one stays dark. */
        final void stands(String name, BlockPos controller, @Nullable BlockPos lamp) {
            controllers.put(name, controller);
            if (lamp != null) {
                lamps.put(name, lamp);
            }
        }

        final void sign(int x, int z, String... lines) {
            for (String line : lines) {
                if (line.length() > SIGN_LINE) {
                    throw new GameTestAssertException("the rig: \"" + line + "\" is too long for a line of a sign");
                }
            }
            ShowroomStations.sign(helper(), new BlockPos(x, 2, z), FROM_THE_STREET, lines);
        }

        @Override
        String report() {
            return watch.report();
        }

        @Override
        final @Nullable String fault() {
            GameTestHelper helper = helper();
            long now = helper.getLevel().getGameTime();
            String reach = "every pad of the " + place + " hall in reach";
            if (watch.waitsFor(reach)) {
                String away = ShowroomStations.outOfReach(helper, List.copyOf(pads.keySet()));
                watch.see(reach, !pads.isEmpty() && away.isEmpty(), now, away);
            }
            String doors = "a block behind every pad of the " + place + " hall that takes and gives what the pad moves";
            if (watch.waitsFor(doors)) {
                List<String> shut = new ArrayList<>();
                pads.forEach((pad, label) -> {
                    String nothing = ShowroomMods.nothingBehind(pad);
                    if (nothing != null) {
                        shut.add(label + ": " + nothing);
                    }
                });
                watch.see(doors, shut.isEmpty(), now, String.join(", ", shut));
            }
            controllers.forEach((name, at) -> {
                if (watch.waitsFor(ShowroomStations.Watch.standing(name))) {
                    watch.stands(name, EnergyBalanceTests.at(helper, at, MultiblockControllerBlockEntity.class), now);
                }
            });
            lamps.forEach((name, lamp) -> watch.lit(name, helper, lamp, now));
            String light = "light on every spot of the " + place + " hall";
            if (watch.waitsFor(light)) {
                BlockPos dark = darkSpot(helper);
                watch.see(light, dark == null, now, dark == null ? "" : "none at " + dark.toShortString());
            }
            look(helper, now);
            return watch.missing(now);
        }

        /** A spot on the floor a monster could appear on, or null. */
        private @Nullable BlockPos darkSpot(GameTestHelper helper) {
            for (int x = 0; x < size.getX(); x++) {
                for (int z = 0; z < size.getZ(); z++) {
                    BlockPos at = new BlockPos(x, 2, z);
                    if (helper.getBlockState(at).isAir() && !meantDark(at)
                            && helper.getLevel().getBrightness(LightLayer.BLOCK, helper.absolutePos(at)) == 0) {
                        return at;
                    }
                }
            }
            return null;
        }

        @Override
        final void clear() {
            pads.clear();
            lamps.clear();
            controllers.clear();
            for (int x = 0; x < size.getX(); x++) {
                for (int z = 0; z < size.getZ(); z++) {
                    helper().setBlock(new BlockPos(x, 1, z), Blocks.GRASS_BLOCK);
                }
            }
            takenDown(helper());
        }

        /** What is left to undo when a hall is taken down. */
        void takenDown(GameTestHelper helper) {
        }
    }

    /** A Filter that lets these items through and no others. */
    static ItemStack only(Item... items) {
        return StoreRigs.filter(Arrays.stream(items).map(item -> FilterContents.Entry
                .ofItem(new ItemStack(item))).toArray(FilterContents.Entry[]::new));
    }
}
