package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.logistics.EnergyInjectorBlockEntity;
import dev.symo.actualgenerators.logistics.LinkNetworkManager;
import dev.symo.actualgenerators.logistics.PadAction;
import dev.symo.actualgenerators.logistics.PadChannel;
import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.logistics.SignalSource;
import dev.symo.actualgenerators.machine.IoMode;
import dev.symo.actualgenerators.machine.MachineBlock;
import dev.symo.actualgenerators.machine.MachineTier;
import dev.symo.actualgenerators.machine.RedstoneMode;
import dev.symo.actualgenerators.machine.RelativeSide;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.machine.UpgradeType;
import dev.symo.actualgenerators.machine.multiblock.HatchDirection;
import dev.symo.actualgenerators.machine.multiblock.HatchKind;
import dev.symo.actualgenerators.machine.multiblock.HatchSignal;
import dev.symo.actualgenerators.item.FluxCrystalItem;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.storage.FluxRackBlockEntity;
import dev.symo.actualgenerators.world.AreaMachineBlockEntity;
import dev.symo.actualgenerators.world.BlockShifterBlockEntity;
import dev.symo.actualgenerators.world.PumpBlockEntity;
import dev.symo.actualgenerators.world.WorkArea;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.RedStoneWireBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.RedstoneSide;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * The showroom's chunk miner, started and stopped with a lever: one chunk from the grass to the bedrock, dug by Block
 * Shifters with an Ultimate Tier Upgrade, every upgrade they take and a Fortune III book each.
 *
 * <p><b>Four of them side by side, a quarter of the chunk each,</b> so the hole's ground goes down as one. They dig a floor of up to
 * 32 layers without a stop. No tier reaches from the ground to the bedrock, so four more wait for them at every floor: the machines
 * stand in a shaft beside the hole, at the layers they dig, the front in the hole's wall. On the last tier a book is not used up.
 *
 * <p><b>At one even speed.</b> It was four slices of four layers and eight floors, and at each the pit stood still
 * for two seconds, went on at a crawl while four new machines learned every kind of block, and was fast for the last
 * seconds only, when their Overclock Upgrades were warm. Now they know what is in the chunk, as from a Config Card,
 * and a floor begins while the one above it digs its last layers: a little before their end stands a block of
 * concrete, a colour a floor. One pad at the Depot reads the lever and the Depot's stock: when a floor's colour has
 * arrived, it gives the signal to the next floor, as long as the lever is on.
 *
 * <p>A Block Shifter leaves fluids alone, so a Pump for every 32 layers drains them, on the same lever. The wall round
 * the hole is the world's own rock; where a cave or a lake opens into it stands glass.
 *
 * <p>Built once and left alone, as every station of the showroom: the Flux Vault stands there full, the racks' crystals
 * charged before.
 */
public final class ShowroomMiner extends BenchStations.Station {
    public static final String MINER = "showroom_miner";
    /** What the network is called in the Linking Tool's list. */
    public static final String NETWORK = "Chunk Miner";
    private static final int COLOUR = 0xE8C33A;

    // The channels. The lever's own is the first floor's, and each floor after it has the next one.
    private static final int POWER = 0;
    private static final int STORE = 1;
    private static final int FLUIDS = 2;
    private static final int LEVER_CHANNEL = 3;

    /** A chunk's edge. */
    static final int EDGE = 16;
    /** The most layers a floor has, one less than the last tier's edge, and how many Shifters dig it: each has a quarter of every layer. */
    private static final int LAYERS_A_FLOOR = 32;
    static final int SHIFTERS_A_FLOOR = 4;
    private static final int QUARTER = EDGE / 2;
    /** Blocks between a machine of a floor and the next one down the shaft. */
    private static final int SHIFTERS_APART = 8;
    /** What a Shifter still has to dig when the colour goes: as much as it takes away while that is on its way and the next floor starts. */
    private static final int BLOCKS_AHEAD = 250;
    /** How a Config Card says that a Shifter knows a kind of block. */
    private static final String KNOWS = "kind=";
    /** The world's lowest layers hold bedrock, five of them. */
    static final int BEDROCK = 5;
    /** Neither black nor yellow, which the rim has. A chunk has no concrete of its own. */
    private static final List<Block> COLOURS = List.of(Blocks.RED_CONCRETE, Blocks.ORANGE_CONCRETE, Blocks.LIME_CONCRETE,
            Blocks.GREEN_CONCRETE, Blocks.CYAN_CONCRETE, Blocks.LIGHT_BLUE_CONCRETE, Blocks.BLUE_CONCRETE, Blocks.PURPLE_CONCRETE,
            Blocks.MAGENTA_CONCRETE, Blocks.PINK_CONCRETE, Blocks.WHITE_CONCRETE, Blocks.BROWN_CONCRETE);

    // ------------------------------------------------------------------ the plan, seen from above: x east, z south; y 1 is the
    // top layer of the ground and of the hole

    private static final Vec3i SIZE = new Vec3i(33, 10, 24);
    /** The hole's north-west column. */
    private static final int HOLE_X = 13;
    private static final int HOLE_Z = 4;
    private static final int EAST_WALL = HOLE_X + EDGE;
    private static final int SOUTH_WALL = HOLE_Z + EDGE;
    /** The shaft east of the hole: its machines in the hole's wall, a window beside them, two blocks of room behind. */
    private static final int WINDOW_ROW = SOUTH_WALL - 1;
    private static final int SHIFTER_ROW = SOUTH_WALL - 2;
    private static final int PUMP_ROW = SOUTH_WALL - 3;
    private static final int SHAFT_WALL = EAST_WALL + 3;
    private static final int LADDER = SHAFT_WALL - 1;
    private static final int LAMPS_APART = 8;

    private static final int DEPOT_SIZE = 7;
    private static final BlockPos DEPOT = new BlockPos(1, 2, 1);
    private static final int VAULT_SIZE = 5;
    private static final BlockPos VAULT = new BlockPos(2, 2, 10);
    /** Silver Flux Crystals, as in the Factory's vault. */
    private static final int CRYSTALS = 2;
    private static final BlockPos INJECTOR = VAULT.offset(VAULT_SIZE / 2, 0, VAULT_SIZE);
    /** Range upgrades of the injector: 128 blocks from the middle of the pads, which stand all the way down. */
    private static final int RANGE = 3;
    private static final int TANK_SIZE = 5;
    private static final BlockPos TANK = new BlockPos(2, 2, 18);
    /** A block away from the fence: nobody jumps from its post over that. */
    private static final BlockPos LEVER = new BlockPos(HOLE_X - 3, 3, DEPOT.getZ() + DEPOT_SIZE / 2);

    /** The glass one stands on over the hole. */
    private static final BlockPos LOOKOUT = new BlockPos(HOLE_X, 2, 10);
    private static final int LOOKOUT_LONG = 3;
    private static final int LOOKOUT_WIDE = 4;

    /** Nobody is told: the rock beside a wall that is laid stands as it stood, and no lake begins to run. */
    private static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

    /** One machine in the hole's wall, the layers it works, both ends in, and the columns: from which corner on and how wide. */
    record Digger(BlockPos at, int top, int bottom, int x, int z, int wide) {
    }

    private final ShowroomStations.Watch watch = new ShowroomStations.Watch();
    private final Map<PadFace, String> pads = new LinkedHashMap<>();
    private final List<Digger> shifters = new ArrayList<>();
    private final List<Digger> pumps = new ArrayList<>();
    private int layers;
    private @Nullable UUID network;

    public ShowroomMiner() {
        super(MINER, "running");
    }

    /**
     * Where its corner goes: east of the stores and north of the plants, moved on until the hole is one chunk of the
     * world and not a part of four.
     */
    public static BlockPos originBeside(BlockPos baseOrigin) {
        int chunkX = Math.ceilDiv(baseOrigin.getX() + 71 + HOLE_X, EDGE);
        int chunkZ = Math.floorDiv(baseOrigin.getZ(), EDGE);
        return new BlockPos(chunkX * EDGE - HOLE_X, baseOrigin.getY(), chunkZ * EDGE - HOLE_Z);
    }

    @Override
    public Vec3i claim() {
        return SIZE;
    }

    @Override
    public boolean digs() {
        return true;
    }

    /** Between the Depot and the hole, the lever within reach on the left, looking over the fence into the hole. */
    @Override
    public BlockPos viewpoint() {
        return new BlockPos(LEVER.getX() - 2, 4, LEVER.getZ() + 2);
    }

    @Override
    public float viewPitch() {
        return 35;
    }

    // ------------------------------------------------------------------ what the gate asks

    BlockPos lever() {
        return LEVER;
    }

    int layers() {
        return layers;
    }

    List<Digger> shifters() {
        return List.copyOf(shifters);
    }

    List<Digger> pumps() {
        return List.copyOf(pumps);
    }

    BlockShifterBlockEntity shifter(Digger digger) {
        return EnergyBalanceTests.at(helper(), digger.at(), BlockShifterBlockEntity.class);
    }

    PumpBlockEntity pump(Digger digger) {
        return EnergyBalanceTests.at(helper(), digger.at(), PumpBlockEntity.class);
    }

    StoreRigs.Store depot() {
        return StoreRigs.depot(helper(), DEPOT, DEPOT_SIZE);
    }

    StoreRigs.Store vault() {
        return StoreRigs.vault(helper(), VAULT, VAULT_SIZE);
    }

    StoreRigs.Store tank() {
        return StoreRigs.tank(helper(), TANK, TANK_SIZE);
    }

    /** The hole's lowest column corner and its highest, the layers of both in. */
    BlockPos holeFrom() {
        return new BlockPos(HOLE_X, lowest(), HOLE_Z);
    }

    BlockPos holeTo() {
        return new BlockPos(EAST_WALL - 1, 1, SOUTH_WALL - 1);
    }

    /** Its lowest layer, counted as every place of the station is. */
    private int lowest() {
        return 2 - layers;
    }

    private int floors() {
        return Math.ceilDiv(shifters.size(), SHIFTERS_A_FLOOR);
    }

    /** The colour a floor digs shortly before its end, or null under the last one. */
    @Nullable Item colourOf(int floor) {
        return floor < floors() - 1 ? COLOURS.get(floor).asItem() : null;
    }

    static int floorOf(int shifter) {
        return shifter / SHIFTERS_A_FLOOR;
    }

    // ------------------------------------------------------------------ the build

    @Override
    void raise(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        watch.start(level.getGameTime());
        layers = helper.absolutePos(new BlockPos(0, 1, 0)).getY() - (level.getMinBuildHeight() + BEDROCK) + 1;
        if (layers < 2 * SHIFTERS_A_FLOOR) {
            throw new GameTestAssertException("there are " + layers + " layers between the grass and the bedrock, too few for a chunk miner");
        }
        int most = Math.ceilDiv(layers, LAYERS_A_FLOOR);
        for (int floor = 0; floor < most; floor++) {
            int top = 1 - floor * layers / most;
            int bottom = 2 - (floor + 1) * layers / most;
            int apart = Math.min(SHIFTERS_APART, (top - bottom + 1) / SHIFTERS_A_FLOOR);
            for (int quarter = 0; quarter < SHIFTERS_A_FLOOR; quarter++) {
                shifters.add(new Digger(new BlockPos(EAST_WALL, top - 1 - quarter * apart, SHIFTER_ROW), top, bottom,
                        HOLE_X + quarter % 2 * QUARTER, HOLE_Z + quarter / 2 * QUARTER, QUARTER));
            }
            // Never beside a Shifter at its own height: a block with a signal on it hands that on to the one beside it.
            pumps.add(new Digger(new BlockPos(EAST_WALL, top - 2, PUMP_ROW), top, bottom, HOLE_X, HOLE_Z, EDGE));
        }
        if (floors() - 1 > COLOURS.size() || LEVER_CHANNEL + floors() > PadFace.CHANNELS) {
            throw new GameTestAssertException(layers + " layers are " + floors() + " floors, more than a network has channels for");
        }

        LinkNetworkManager manager = LogicPadTests.manager(helper);
        network = manager.create(NETWORK, level.dimension());
        manager.setColour(network, COLOUR);
        manager.setChannelName(network, POWER, "Power");
        manager.setChannelName(network, STORE, "Into the Depot");
        manager.setChannelName(network, FLUIDS, "Into the Tank");
        manager.setChannelName(network, LEVER_CHANNEL, "Lever, floor 1");
        for (int floor = 1; floor < floors(); floor++) {
            manager.setChannelName(network, LEVER_CHANNEL + floor, "Floor " + (floor + 1));
        }

        ground(helper);
        wall(helper);
        shaft(helper);
        for (int floor = 0; floor < floors() - 1; floor++) {
            quietly(helper, colourAt(helper, floor), COLOURS.get(floor).defaultBlockState());
        }
        List<String> kinds = kinds(helper);
        shifters.forEach(digger -> shifter(helper, digger, kinds));
        pumps.forEach(digger -> pump(helper, digger));
        stores(helper);
        lever(helper);
        rim(helper);
        signs(helper);
        pads.forEach((pad, label) -> manager.relabel(pad, label, true, null));
        manager.wake(network);
    }

    /** Where a floor's colour goes: a little before the end of what the second of its four has to dig that is through. Where caves are, one has less than another. */
    private BlockPos colourAt(GameTestHelper helper, int floor) {
        List<List<BlockPos>> toDig = new ArrayList<>();
        for (Digger digger : shifters.subList(floor * SHIFTERS_A_FLOOR, (floor + 1) * SHIFTERS_A_FLOOR)) {
            List<BlockPos> its = new ArrayList<>();
            for (int y = digger.top(); y >= digger.bottom(); y--) {
                for (int z = digger.z(); z < digger.z() + digger.wide(); z++) {
                    for (int x = digger.x(); x < digger.x() + digger.wide(); x++) {
                        BlockPos at = new BlockPos(x, y, z);
                        if (BlockShifterBlockEntity.mayBreak(helper.getBlockState(at))) {
                            its.add(at);
                        }
                    }
                }
            }
            toDig.add(its);
        }
        toDig.sort(Comparator.comparingInt(List::size));
        List<BlockPos> second = toDig.get(1);
        return second.isEmpty() ? new BlockPos(HOLE_X, shifters.get(floor * SHIFTERS_A_FLOOR).bottom(), HOLE_Z) : second.get(Math.max(0, second.size() - BLOCKS_AHEAD));
    }

    /** Every kind of block in the hole, as a Config Card carries them from a Shifter that has dug there. */
    private List<String> kinds(GameTestHelper helper) {
        Set<Block> kinds = new LinkedHashSet<>();
        for (BlockPos at : BlockPos.betweenClosed(holeFrom(), holeTo())) {
            kinds.add(helper.getBlockState(at).getBlock());
        }
        return kinds.stream().map(kind -> KNOWS + BuiltInRegistries.BLOCK.getKey(kind)).toList();
    }

    private static void quietly(GameTestHelper helper, BlockPos at, BlockState state) {
        helper.getLevel().setBlock(helper.absolutePos(at), state, QUIET);
    }

    private static boolean isHole(int x, int z) {
        return x >= HOLE_X && x < EAST_WALL && z >= HOLE_Z && z < SOUTH_WALL;
    }

    private static boolean isRim(int x, int z) {
        return !isHole(x, z) && x >= HOLE_X - 1 && x <= EAST_WALL && z >= HOLE_Z - 1 && z <= SOUTH_WALL;
    }

    /** A floor of stone round the hole with lamps in it, the hole's rim black and yellow. */
    private void ground(GameTestHelper helper) {
        for (int x = 0; x < SIZE.getX(); x++) {
            for (int z = 0; z < SIZE.getZ(); z++) {
                if (isHole(x, z)) {
                    continue;
                }
                Block block = isRim(x, z) ? ((x + z) / 2 % 2 == 0 ? Blocks.BLACK_CONCRETE : Blocks.YELLOW_CONCRETE)
                        : x % 5 == 4 && z % 5 == 2 ? Blocks.SEA_LANTERN : Blocks.SMOOTH_STONE;
                helper.setBlock(new BlockPos(x, 1, z), block);
            }
        }
    }

    /** The hole's four sides: the rock that is there, glass where there is none or a fluid, and a lamp in the middle of each every few layers. */
    private void wall(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        for (int y = 0; y >= lowest(); y--) {
            for (int x = HOLE_X - 1; x <= EAST_WALL; x++) {
                for (int z = HOLE_Z - 1; z <= SOUTH_WALL; z++) {
                    if (!isRim(x, z)) {
                        continue;
                    }
                    BlockPos at = new BlockPos(x, y, z);
                    BlockPos there = helper.absolutePos(at);
                    BlockState rock = level.getBlockState(there);
                    boolean lamp = (x == HOLE_X + EDGE / 2 || z == HOLE_Z + EDGE / 2) && (y - lowest()) % LAMPS_APART == 1;
                    if (lamp) {
                        quietly(helper, at, Blocks.SEA_LANTERN.defaultBlockState());
                    } else if (!rock.getFluidState().isEmpty() || !rock.isCollisionShapeFullBlock(level, there)) {
                        quietly(helper, at, Blocks.GLASS.defaultBlockState());
                    }
                }
            }
        }
    }

    /** The shaft from the ground to the last machine: bricks, a ladder, lamps, and a window into the hole all the way down. */
    private void shaft(GameTestHelper helper) {
        BlockState bricks = Blocks.STONE_BRICKS.defaultBlockState();
        for (int y = 0; y >= lowest() - 1; y--) {
            boolean floor = y < lowest();
            for (int x = EAST_WALL + 1; x <= SHAFT_WALL; x++) {
                for (int z = PUMP_ROW - 1; z <= SOUTH_WALL; z++) {
                    boolean lamp = x == SHAFT_WALL && z == SHIFTER_ROW && (y - lowest()) % LAMPS_APART == 1;
                    boolean solid = floor || x == SHAFT_WALL || z < PUMP_ROW || z == SOUTH_WALL;
                    quietly(helper, new BlockPos(x, y, z), lamp ? Blocks.SEA_LANTERN.defaultBlockState()
                            : solid ? bricks : Blocks.AIR.defaultBlockState());
                }
            }
            if (!floor) {
                quietly(helper, new BlockPos(EAST_WALL, y, WINDOW_ROW), Blocks.GLASS.defaultBlockState());
                quietly(helper, new BlockPos(EAST_WALL, y, SHIFTER_ROW), bricks);
                quietly(helper, new BlockPos(EAST_WALL, y, PUMP_ROW), bricks);
            }
        }
        // The way in is the ladder's own column; the rest of the shaft has a lid one looks through.
        for (int x = EAST_WALL + 1; x < SHAFT_WALL; x++) {
            for (int z = PUMP_ROW; z <= WINDOW_ROW; z++) {
                quietly(helper, new BlockPos(x, 1, z), Blocks.GLASS.defaultBlockState());
            }
        }
        BlockState rung = Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.SOUTH);
        for (int y = 1; y >= lowest(); y--) {
            quietly(helper, new BlockPos(LADDER, y, PUMP_ROW), rung);
        }
    }

    /** Ultimate, and every upgrade as often as it takes it. */
    static void fit(GameTestHelper helper, BlockPos at, AreaMachineBlockEntity machine) {
        machine.tierSlot().setStackInSlot(0, new ItemStack(ModItems.ULTIMATE_TIER_UPGRADE.get()));
        for (UpgradeType type : UpgradeType.values()) {
            ShowroomStations.upgrade(helper, at, type, machine.upgradeInventory().getSlotLimit(type.ordinal()));
        }
        machine.setRedstoneMode(RedstoneMode.WITH_SIGNAL);
    }

    /** Its layers and columns, as six numbers of its window. */
    private static WorkArea area(Digger digger) {
        int tall = digger.top() - digger.bottom() + 1;
        int wide = digger.wide();
        return new WorkArea(wide, tall, wide, offset(digger.at().getX(), digger.x(), wide), offset(digger.at().getY(), digger.bottom(), tall),
                offset(digger.at().getZ(), digger.z(), wide));
    }

    private static int offset(int machine, int first, int size) {
        return first - machine + (size - 1) / 2;
    }

    private void shifter(GameTestHelper helper, Digger digger, List<String> kinds) {
        helper.setBlock(digger.at(), ModBlocks.BLOCK_SHIFTER.get().defaultBlockState().setValue(MachineBlock.FACING, Direction.WEST));
        BlockShifterBlockEntity shifter = shifter(digger);
        fit(helper, digger.at(), shifter);
        ((IItemHandlerModifiable) shifter.bookHandler()).setStackInSlot(0, EnergyBalanceTests.book(helper, Enchantments.FORTUNE, 3));
        shifter.setArea(area(digger));
        shifter.applyLearned(kinds);
        shifter.sideConfig().set(TransferKind.ITEM, RelativeSide.BACK, IoMode.OUTPUT);
        shifter.sideConfig().setAuto(TransferKind.ITEM, true, true);
        shifter.invalidateCapabilitiesOnSideChange();
        int floor = floorOf(shifters.indexOf(digger));
        PadFace pad = pad("Shifters, floor " + (floor + 1), digger.at(), Direction.EAST);
        ShowroomStations.take(pad, POWER, TransferKind.ENERGY, 0);
        // Push, so that what it digs is in the Depot in the same tick, the colour too.
        pad.link(STORE, TransferKind.ITEM).setPush(true);
        ShowroomStations.take(pad, LEVER_CHANNEL + floor, TransferKind.REDSTONE, 0);
    }

    private void pump(GameTestHelper helper, Digger digger) {
        helper.setBlock(digger.at(), ModBlocks.PUMP.get().defaultBlockState().setValue(MachineBlock.FACING, Direction.WEST));
        PumpBlockEntity pump = pump(digger);
        fit(helper, digger.at(), pump);
        pump.setMode(PumpBlockEntity.DRAIN);
        pump.setArea(area(digger));
        PadFace pad = pad("Pumps", digger.at(), Direction.EAST);
        ShowroomStations.take(pad, POWER, TransferKind.ENERGY, 0);
        ShowroomStations.send(pad, FLUIDS, TransferKind.FLUID);
        ShowroomStations.take(pad, LEVER_CHANNEL, TransferKind.REDSTONE, 0);
    }

    /** Racks on every spot inside a Flux Vault, their crystals charged before. */
    static void fullRacks(GameTestHelper helper, StoreRigs.Store vault, int crystals) {
        for (BlockPos at : vault.inside()) {
            charge(StoreRigs.rack(helper, at, crystals));
        }
    }

    /** Fills every crystal of a rack. */
    static void charge(FluxRackBlockEntity rack) {
        for (int cell = 0; cell < FluxRackBlockEntity.CELLS; cell++) {
            ItemStack crystal = rack.take(cell);
            rack.put(cell, FluxCrystalItem.withEnergy(crystal, 1, FluxCrystalItem.capacity(crystal)));
        }
    }

    private void stores(GameTestHelper helper) {
        StoreRigs.Store depot = depot();
        depot.inside().forEach(at -> helper.setBlock(at, ModBlocks.CRATE.get()));
        ShowroomStores.fill(helper, depot, HatchSignal.ITEMS);
        depot.lay(HatchKind.ITEM);
        ShowroomStations.take(pad("Depot in", depot.crown(), Direction.UP), STORE, TransferKind.ITEM, 0);

        StoreRigs.Store tank = tank();
        ShowroomStores.fill(helper, tank, HatchSignal.ITEMS);
        tank.lay(HatchKind.FLUID);
        ShowroomStations.take(pad("Tank in", tank.crown(), Direction.UP), FLUIDS, TransferKind.FLUID, 0);

        StoreRigs.Store vault = vault();
        fullRacks(helper, vault, CRYSTALS);
        ShowroomStores.fill(helper, vault, HatchSignal.ENERGY);
        vault.lay(HatchKind.ENERGY);
        ShowroomStations.send(pad("Vault out", vault.floor(), Direction.EAST), POWER, TransferKind.ENERGY);
        helper.setBlock(INJECTOR.north(), ModBlocks.hatch(HatchKind.ENERGY, HatchDirection.OUTPUT, MachineTier.NONE).get());
        vault.hatch(INJECTOR.north()).setAuto(true);
        EnergyInjectorBlockEntity injector = ShowroomStations.machine(helper, INJECTOR, ModBlocks.ENERGY_INJECTOR.get(),
                EnergyInjectorBlockEntity.class);
        injector.linkUpgrades().setStackInSlot(EnergyInjectorBlockEntity.SLOT_RANGE, new ItemStack(ModItems.LINK_RANGE_UPGRADE.get(), RANGE));
        if (LogicPadTests.manager(helper).joinInjector(injector, network) == null) {
            throw new GameTestAssertException("the rig: the miner's injector could not join its network");
        }
    }

    /**
     * The lever on its post, dust from there to the pad at the Depot's lower hatch. That pad hands the lever's signal to the
     * first floor and the pumps, and to every other floor while the lever is on and the colour of the floor above lies in the Depot.
     */
    private void lever(GameTestHelper helper) {
        PadFace pad = pad("Lever and floors", depot().floor(), Direction.EAST);
        BlockPos beside = depot().floor().east();
        helper.setBlock(LEVER.below(), Blocks.CHISELED_STONE_BRICKS);
        BlockState dust = Blocks.REDSTONE_WIRE.defaultBlockState().setValue(RedStoneWireBlock.EAST, RedstoneSide.SIDE)
                .setValue(RedStoneWireBlock.WEST, RedstoneSide.SIDE);
        for (int x = beside.getX() + 1; x < LEVER.getX(); x++) {
            helper.setBlock(new BlockPos(x, beside.getY(), beside.getZ()), dust);
        }
        helper.setBlock(LEVER, Blocks.LEVER.defaultBlockState().setValue(LeverBlock.FACE, AttachFace.FLOOR)
                .setValue(LeverBlock.FACING, Direction.WEST));
        ShowroomStations.send(pad, LEVER_CHANNEL, TransferKind.REDSTONE);
        for (int floor = 1; floor < floors(); floor++) {
            int channel = LEVER_CHANNEL + floor;
            ShowroomStations.send(pad, channel, TransferKind.REDSTONE);
            PadChannel link = pad.link(channel, TransferKind.REDSTONE);
            link.setSignalSource(SignalSource.STOCK);
            link.setRedstoneMode(PadAction.OUT, RedstoneMode.WITH_SIGNAL);
            pad.filterHandler().setStackInSlot(PadFace.filterSlot(channel, TransferKind.REDSTONE), StoreRigs.only(new ItemStack(colourOf(floor - 1))));
        }
    }

    /** A fence round the hole and the shaft, and a glass floor over the hole that one stands on, stairs up to it. */
    private void rim(GameTestHelper helper) {
        List<BlockPos> fences = new ArrayList<>();
        for (int x = HOLE_X - 1; x <= EAST_WALL; x++) {
            for (int z = HOLE_Z - 1; z <= SOUTH_WALL; z++) {
                boolean way = x == HOLE_X - 1 && z > LOOKOUT.getZ() && z < LOOKOUT.getZ() + LOOKOUT_WIDE - 1;
                if (way) {
                    helper.setBlock(new BlockPos(x, 2, z), Blocks.SMOOTH_STONE);
                    helper.setBlock(new BlockPos(x - 1, 2, z), Blocks.STONE_BRICK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.EAST));
                } else if (isRim(x, z)) {
                    fences.add(new BlockPos(x, 2, z));
                }
            }
        }
        for (int out = -1; out < LOOKOUT_LONG; out++) {
            for (int along = 0; along < LOOKOUT_WIDE; along++) {
                BlockPos at = LOOKOUT.offset(out, 0, along);
                if (out >= 0) {
                    helper.setBlock(at, Blocks.GLASS);
                }
                if (along == 0 || along == LOOKOUT_WIDE - 1 || out == LOOKOUT_LONG - 1) {
                    fences.add(at.above());
                }
            }
        }
        for (int z = PUMP_ROW; z <= SOUTH_WALL; z++) {
            fences.add(new BlockPos(SHAFT_WALL, 2, z));
        }
        for (int x = EAST_WALL + 1; x < SHAFT_WALL; x++) {
            fences.add(new BlockPos(x, 2, SOUTH_WALL));
        }
        for (BlockPos at : fences) {
            helper.setBlock(at, Blocks.DARK_OAK_FENCE);
        }
        // Each is laid knowing only the ones before it.
        for (BlockPos at : fences) {
            BlockPos there = helper.absolutePos(at);
            helper.setBlock(at, Block.updateFromNeighbourShapes(helper.getBlockState(at), helper.getLevel(), there));
        }
    }

    private static void signs(GameTestHelper helper) {
        // Read by one who looks east, at the hole; the stores' by one who looks west, at them.
        int west = 4;
        int east = 12;
        ShowroomStations.sign(helper, LEVER.offset(0, -1, 1), west, "Chunk miner:", "pull the lever", "to start it,", "again to stop");
        ShowroomStations.sign(helper, LEVER.offset(0, -1, 3), west, "Floor by floor:", "a colour in the", "Depot starts", "the next four");
        ShowroomStations.sign(helper, new BlockPos(LADDER, 2, PUMP_ROW - 2), 8, "Down here:", "the Shifters,", "all upgrades,", "Fortune III");
        ShowroomStations.sign(helper, new BlockPos(DEPOT.getX() + DEPOT_SIZE, 2, DEPOT.getZ() + DEPOT_SIZE - 1), east, "Depot:", "all that was", "dug, 125 kinds", "have room");
        ShowroomStations.sign(helper, new BlockPos(VAULT.getX() + VAULT_SIZE, 2, VAULT.getZ() + VAULT_SIZE - 1), east, "Flux Vault:", "full, more than", "a whole chunk", "takes");
        ShowroomStations.sign(helper, new BlockPos(TANK.getX() + TANK_SIZE, 2, TANK.getZ() + TANK_SIZE / 2), east, "Stratum Tank:", "what the Pumps", "drain out of", "the rock");
    }

    private PadFace pad(String label, BlockPos on, Direction side) {
        PadFace pad = ShowroomStations.pad(helper(), on.relative(side), side.getOpposite(), network);
        pads.put(pad, label);
        return pad;
    }

    // ------------------------------------------------------------------ what it shows

    @Override
    String report() {
        return watch.report() + "; " + layers + " layers, " + shifters.size() + " Block Shifters on " + floors() + " floors, " + pumps.size() + " Pumps";
    }

    /** That it stands whole, the lever off: what it does once somebody pulls that is {@link ShowroomMinerProof}'s. */
    @Override
    @Nullable String fault() {
        GameTestHelper helper = helper();
        long now = helper.getLevel().getGameTime();
        watch.see("every pad of the chunk miner in reach", !pads.isEmpty() && pads.keySet().stream().allMatch(PadFace::inReach), now,
                ShowroomStations.outOfReach(helper, List.copyOf(pads.keySet())));
        List<String> shut = new ArrayList<>();
        pads.forEach((pad, label) -> {
            String nothing = ShowroomMods.nothingBehind(pad);
            if (nothing != null) {
                shut.add(label + ": " + nothing);
            }
        });
        watch.see("a block behind every pad of the chunk miner that takes and gives what the pad moves", shut.isEmpty(), now, String.join(", ", shut));
        watch.stands("the miner's Depot", depot().depot(), now);
        watch.stands("the miner's Stratum Tank", tank().tank(), now);
        watch.stands("the miner's Flux Vault", vault().vault(), now);
        BlockPos dark = darkSpot(helper);
        watch.see("light on every spot of the chunk miner", dark == null, now, dark == null ? "" : "none at " + dark.toShortString());
        return watch.missing(now);
    }

    /** A spot a monster could appear on, round the hole, on its ground and at the foot of the shaft, or null. */
    @Nullable BlockPos darkSpot(GameTestHelper helper) {
        List<BlockPos> spots = new ArrayList<>();
        for (int x = 0; x < SIZE.getX(); x++) {
            for (int z = 0; z < SIZE.getZ(); z++) {
                spots.add(new BlockPos(x, 2, z));
                if (x < SHAFT_WALL && z < SOUTH_WALL && x >= HOLE_X && z >= HOLE_Z) {
                    spots.add(new BlockPos(x, lowest(), z));
                }
            }
        }
        for (BlockPos at : spots) {
            if (helper.getBlockState(at).isAir() && helper.getBlockState(at.below()).isSolidRender(helper.getLevel(), helper.absolutePos(at.below()))
                    && helper.getLevel().getBrightness(LightLayer.BLOCK, helper.absolutePos(at)) == 0) {
                return at;
            }
        }
        return null;
    }

    /** What it built under the ground goes as well; the rock it dug does not come back. */
    @Override
    void clear() {
        GameTestHelper helper = helper();
        for (int y = 1; y >= lowest() - 1; y--) {
            for (int x = HOLE_X - 1; x <= SHAFT_WALL; x++) {
                for (int z = HOLE_Z - 1; z <= SOUTH_WALL; z++) {
                    quietly(helper, new BlockPos(x, y, z), Blocks.AIR.defaultBlockState());
                }
            }
        }
        BlockPos low = helper.absolutePos(new BlockPos(0, lowest() - 1, 0));
        BlockPos high = helper.absolutePos(new BlockPos(SIZE.getX(), SIZE.getY(), SIZE.getZ()));
        helper.getLevel().getEntitiesOfClass(ItemEntity.class, AABB.encapsulatingFullBlocks(low, high)).forEach(ItemEntity::discard);
        pads.clear();
        shifters.clear();
        pumps.clear();
        UUID gone = network;
        network = null;
        if (gone != null) {
            LogicPadTests.manager(helper).delete(gone, LogicPadTests.testPlayer(helper, "showroom", 2));
        }
    }
}
