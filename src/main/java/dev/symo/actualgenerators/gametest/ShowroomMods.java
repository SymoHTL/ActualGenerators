package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.logistics.Distribution;
import dev.symo.actualgenerators.logistics.EnergyInjectorBlockEntity;
import dev.symo.actualgenerators.logistics.LinkNetworkManager;
import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.machine.MachineBlock;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.machine.UpgradeType;
import dev.symo.actualgenerators.processing.ResonanceCrusherBlockEntity;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModDataComponents;
import dev.symo.actualgenerators.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.StandingSignBlock;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.SimpleFluidContent;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Future;

import static dev.symo.actualgenerators.gametest.CompatTests.AE2_CONFIG;
import static dev.symo.actualgenerators.gametest.CompatTests.AE2_COUNTER;
import static dev.symo.actualgenerators.gametest.CompatTests.AE2_CRAFTING;
import static dev.symo.actualgenerators.gametest.CompatTests.AE2_DRIVE;
import static dev.symo.actualgenerators.gametest.CompatTests.AE2_GRID;
import static dev.symo.actualgenerators.gametest.CompatTests.AE2_INVENTORY;
import static dev.symo.actualgenerators.gametest.CompatTests.AE2_PLAN;
import static dev.symo.actualgenerators.gametest.CompatTests.AE2_PROVIDER_LOGIC;
import static dev.symo.actualgenerators.gametest.CompatTests.AE2_SETTINGS;
import static dev.symo.actualgenerators.gametest.CompatTests.AE2_STRATEGY;
import static dev.symo.actualgenerators.gametest.CompatTests.AE2_SUBMITTED;
import static dev.symo.actualgenerators.gametest.CompatTests.AE2_YES_NO;
import static dev.symo.actualgenerators.gametest.CompatTests.ae2Enum;
import static dev.symo.actualgenerators.gametest.CompatTests.ae2Field;
import static dev.symo.actualgenerators.gametest.CompatTests.block;
import static dev.symo.actualgenerators.gametest.CompatTests.call;
import static dev.symo.actualgenerators.gametest.CompatTests.energyHeld;
import static dev.symo.actualgenerators.gametest.CompatTests.heldBy;
import static dev.symo.actualgenerators.gametest.CompatTests.inTheNetwork;
import static dev.symo.actualgenerators.gametest.CompatTests.item;
import static dev.symo.actualgenerators.gametest.CompatTests.key;
import static dev.symo.actualgenerators.gametest.CompatTests.listed;
import static dev.symo.actualgenerators.gametest.CompatTests.nobody;
import static dev.symo.actualgenerators.gametest.CompatTests.providerAt;
import static dev.symo.actualgenerators.gametest.CompatTests.stateOf;
import static dev.symo.actualgenerators.gametest.ShowroomStations.POWER;
import static dev.symo.actualgenerators.gametest.ShowroomStations.send;
import static dev.symo.actualgenerators.gametest.ShowroomStations.take;

/**
 * The showroom's third station (Symo, 2026-12-13: "can you also put all these test rigs into
 * the one world?"): beside the base, every rig of the click list's other-mods steps, set up and
 * running, so he walks up and checks each one instead of building it. Mekanism's cable and
 * pipe, Flux Networks, LaserIO, Super Factory Manager, Create's funnel, an AE2 network with two
 * pattern providers (iron dust through a Resonance Crusher, Infused Alloy through four
 * Metallurgic Infusers with two pads each), and pads on other mods' stores. Its power comes off
 * the base's network, out of the base's generators; its items come out of chests a player
 * would have filled. Nothing creative stands in it, and nothing of ours feeds it after the
 * build ({@code noShowroomStationIsFedByCode}).
 *
 * <p>Two networks. The rigs that belong to a base's flow (power, ore, the AE2 stock and the
 * jobs) are on the base's network, on channels the base does not use; the stores and the
 * infusing doors are on a second network, Showroom Mods, so one AE2 pattern crosses two
 * networks the way it does in Symo's own setup ({@code design/pads-and-ae2-patterns.md}).
 *
 * <p>The rig is laid in two steps. {@link #raise} puts every block down; {@link #finish}, a few
 * ticks later, does what needs the other mods' blocks to have ticked once (Flux and LaserIO
 * links, AE2 patterns, the faces of the infusers, the dank in its dock). The AE2 jobs are his:
 * he asks for them at the terminal. The gate asks the same way ({@link #requestBothJobs}).
 */
public final class ShowroomMods extends BenchStations.Station {
    public static final String MODS = "showroom_mods";
    /** What the second network is called in the Linking Tool's list. */
    public static final String NETWORK = "Showroom Mods";
    /** Every mod the station stands on; without one of them it is not built. */
    private static final List<String> NEEDS = List.of("mekanism", "fluxnetworks", "laserio", "sfm", "create", "ae2",
            "sophisticatedstorage", "dankstorage", "functionalstorage", "powah");

    // The base's network: channels it leaves free.
    static final int ORE = 10;
    static final int AE_STOCK = 11;
    static final int CRUSH_JOB = 12;
    static final int ALLOY_JOB = 13;
    static final int RESULTS = 14;
    // The second network.
    static final int INFUSING = 0;
    static final int TO_STORES = 1;
    static final int FROM_STORES = 2;
    /** Ticks between the sends that carry what a rig's last bank holds back to the base. */
    static final int SLOW = 20;

    // ------------------------------------------------------------------ the plan
    // Relative to its origin, as the base's: y 2 is a floor of smooth stone laid over the whole
    // room, the rigs stand on it at y 3. A player looks at it from the south.

    // Row A, power and fluid lines, a sign each at z 4.
    private static final BlockPos MEK_BANK = new BlockPos(1, 3, 2);
    private static final BlockPos MEK_CABLE = MEK_BANK.east();
    private static final BlockPos MEK_CUBE = MEK_CABLE.east();
    private static final BlockPos MEK_DOOR = MEK_CUBE.east();
    private static final BlockPos FLUX_BANK = new BlockPos(7, 3, 2);
    private static final BlockPos FLUX_PLUG = FLUX_BANK.east();
    private static final BlockPos FLUX_POINT = new BlockPos(10, 3, 2);
    private static final BlockPos FLUX_SINK = FLUX_POINT.east();
    private static final BlockPos LASER_BANK = new BlockPos(15, 3, 2);
    private static final BlockPos LASER_FROM = LASER_BANK.east();
    private static final BlockPos LASER_TO = new BlockPos(19, 3, 2);
    private static final BlockPos LASER_SINK = LASER_TO.east();
    private static final BlockPos WATER_OUT = new BlockPos(24, 3, 2);
    private static final BlockPos PIPE = WATER_OUT.east();
    private static final BlockPos WATER_IN = PIPE.east();
    private static final int WATER = 4_000;

    // Row B, two ways another mod runs a crusher of ours, and the ore for both.
    private static final BlockPos SFM_CELL = new BlockPos(3, 3, 6);
    private static final BlockPos SFM_MANAGER = new BlockPos(1, 3, 7);
    private static final BlockPos SFM_ORE = new BlockPos(2, 3, 8);
    private static final BlockPos SFM_CRUSHER = SFM_ORE.east();
    private static final BlockPos SFM_DUST = SFM_CRUSHER.east();
    private static final BlockPos LEVER = new BlockPos(7, 5, 8);
    private static final BlockPos FUNNEL = new BlockPos(8, 5, 8);
    private static final BlockPos CREATE_CRUSHER = FUNNEL.above();
    private static final BlockPos HOPPER = new BlockPos(8, 2, 8);
    private static final BlockPos FUNNEL_CHEST = HOPPER.east();
    private static final BlockPos ORE_CHEST = new BlockPos(12, 3, 7);

    // Row C, the AE2 network along z 13, its jobs south of it.
    private static final BlockPos AE_STOCK_CHEST = new BlockPos(0, 3, 11);
    private static final BlockPos ACCEPTOR = new BlockPos(1, 3, 13);
    private static final BlockPos AE_CELL = new BlockPos(2, 3, 13);
    private static final BlockPos DRIVE = new BlockPos(3, 3, 13);
    private static final BlockPos INTERFACE = new BlockPos(4, 3, 13);
    private static final BlockPos PROVIDER_DUST = new BlockPos(6, 3, 13);
    private static final BlockPos PROVIDER_ALLOY = new BlockPos(10, 3, 13);
    private static final List<BlockPos> CABLES = List.of(new BlockPos(5, 3, 13), new BlockPos(7, 3, 13),
            new BlockPos(8, 3, 13), new BlockPos(9, 3, 13));
    private static final BlockPos TERMINAL_CABLE = INTERFACE.south();
    private static final BlockPos CPU_SMALL = DRIVE.north();
    private static final BlockPos CPU_LARGE = new BlockPos(8, 3, 12);
    private static final BlockPos AE_CRUSHER = new BlockPos(6, 3, 16);
    private static final List<BlockPos> INFUSERS = List.of(new BlockPos(9, 3, 18), new BlockPos(12, 3, 18),
            new BlockPos(15, 3, 18), new BlockPos(18, 3, 18));
    private static final BlockPos BRIDGE_BANK = new BlockPos(13, 3, 13);
    private static final BlockPos INJECTOR = BRIDGE_BANK.east();

    // Row D, the stores along z 22, their pads at z 23.
    private static final BlockPos COBBLE_CHEST = new BlockPos(0, 3, 22);
    private static final BlockPos BARREL = new BlockPos(3, 3, 22);
    private static final BlockPos DOCK = new BlockPos(5, 3, 22);
    private static final BlockPos SMELTER = new BlockPos(8, 3, 22);
    private static final BlockPos DRAWER = new BlockPos(11, 3, 22);
    private static final BlockPos BIN = new BlockPos(13, 3, 22);
    private static final BlockPos GRANITE_HOPPER = new BlockPos(15, 3, 22);
    private static final BlockPos GRANITE_CHEST = GRANITE_HOPPER.above();
    private static final BlockPos POWAH_CELL = new BlockPos(19, 3, 22);
    private static final BlockPos RETURN_BANK = new BlockPos(23, 3, 22);
    private static final BlockPos OUT_CHEST = new BlockPos(25, 3, 22);
    private static final int STORED = 512;
    /** What the full barrel is short of, so that the pads are seen filling it. */
    private static final int LEFT_FOR_THE_PADS = 10;

    private static final List<Direction> SIX = List.of(Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST,
            Direction.UP, Direction.DOWN);

    private final ShowroomStations.Base base;
    private final ShowroomStations.Watch watch = new ShowroomStations.Watch();
    private final List<PadFace> pads = new ArrayList<>();
    private final Object[] jobs = new Object[2];
    private @Nullable UUID network;

    public ShowroomMods(ShowroomStations.Base base) {
        super(MODS, "running");
        this.base = base;
    }

    /** Its corner: beside the base, south of it with a gap of two, the base's own height. */
    public static BlockPos originBeside(BlockPos baseOrigin, Vec3i baseClaim) {
        return baseOrigin.offset(0, 0, baseClaim.getZ() + 2);
    }

    @Override
    public Vec3i claim() {
        return new Vec3i(28, 8, 26);
    }

    /** Where a player gets it in view: south of it, a little up, looking north. */
    public BlockPos viewpoint() {
        return new BlockPos(14, 8, 32);
    }

    @Override
    public @Nullable String unavailable() {
        for (String mod : NEEDS) {
            if (!ModList.get().isLoaded(mod)) {
                return "needs " + mod;
            }
        }
        return null;
    }

    @Override
    void raise(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        CompatTests.aProfileCacheAsOnARealServer(level.getServer());
        UUID showroom = base.network();
        if (showroom == null) {
            throw new GameTestAssertException("the rig: the mods area is built after the base, whose network it shares");
        }
        watch.start(level.getGameTime());
        LinkNetworkManager manager = LogicPadTests.manager(helper);
        for (int channel = ORE; channel <= RESULTS; channel++) {
            manager.setChannelKind(showroom, channel, TransferKind.ITEM, true);
        }
        network = manager.create(NETWORK, level.dimension());
        manager.setChannelKind(network, INFUSING, TransferKind.ITEM, true);
        manager.setChannelKind(network, TO_STORES, TransferKind.ITEM, true);
        manager.setChannelKind(network, FROM_STORES, TransferKind.ITEM, true);
        manager.setChannelKind(network, FROM_STORES, TransferKind.ENERGY, true);

        floor(helper);
        injector(helper, showroom);
        powerLines(helper, showroom);
        crushers(helper, showroom);
        ae2(helper, showroom);
        stores(helper, showroom);
        signs(helper);
        manager.wake(showroom);
        manager.wake(network);
    }

    /** Clears the room above the floor and lays the floor, so the rigs stand level whatever the ground does. */
    private void floor(GameTestHelper helper) {
        Vec3i room = claim();
        for (int y = room.getY(); y >= 3; y--) {
            for (int x = 0; x < room.getX(); x++) {
                for (int z = 0; z < room.getZ(); z++) {
                    if (!helper.getBlockState(new BlockPos(x, y, z)).isAir()) {
                        helper.setBlock(new BlockPos(x, y, z), Blocks.AIR);
                    }
                }
            }
        }
        for (int x = 0; x < room.getX(); x++) {
            for (int z = 0; z < room.getZ(); z++) {
                helper.setBlock(new BlockPos(x, 2, z), Blocks.SMOOTH_STONE);
            }
        }
    }

    /** The second network's injector, fed by a bank on the base's power, with reach for the whole room. */
    private void injector(GameTestHelper helper, UUID showroom) {
        EnergyInjectorBlockEntity injector = ShowroomStations.machine(helper, INJECTOR, ModBlocks.ENERGY_INJECTOR.get(),
                EnergyInjectorBlockEntity.class);
        injector.linkUpgrades().setStackInSlot(EnergyInjectorBlockEntity.SLOT_RANGE,
                new ItemStack(ModItems.LINK_RANGE_UPGRADE.get(), 2));
        if (LogicPadTests.manager(helper).joinInjector(injector, network) == null) {
            throw new GameTestAssertException("the rig: the mods area's injector could not join " + network);
        }
        bank(helper, BRIDGE_BANK, Direction.EAST, showroom);
    }

    /**
     * Mekanism's cable into a cube that pushes through a pad's door onto the second network;
     * a Flux plug and point; two linked laser nodes; a Mekanism pipe between two of our hatches.
     * Every line starts at a Surge Bank on the base's power and ends at something that holds.
     */
    private void powerLines(GameTestHelper helper, UUID showroom) {
        ServerPlayer player = CompatTests.aPlayerWhoCanBeToldThings(helper);
        bank(helper, MEK_BANK, Direction.EAST, showroom);
        Block cable = block("mekanism:basic_universal_cable");
        Block cube = block("mekanism:basic_energy_cube");
        CompatTests.click(helper, player, new ItemStack(cable), MEK_BANK, Direction.EAST, true);
        CompatTests.click(helper, player, new ItemStack(cube), MEK_CABLE, Direction.EAST, true);
        CompatTests.assertStands(helper, MEK_CABLE, cable);
        CompatTests.assertStands(helper, MEK_CUBE, cube);
        door(ShowroomStations.pad(helper, MEK_DOOR, Direction.WEST, network, true), FROM_STORES, TransferKind.ENERGY);

        bank(helper, FLUX_BANK, Direction.EAST, showroom);
        Block plug = block("fluxnetworks:flux_plug");
        Block point = block("fluxnetworks:flux_point");
        CompatTests.click(helper, player, new ItemStack(plug), FLUX_BANK, Direction.EAST, true);
        CompatTests.click(helper, player, new ItemStack(point), FLUX_POINT.below(), Direction.UP, true);
        CompatTests.click(helper, player, new ItemStack(ModBlocks.SURGE_BANK.get()), FLUX_POINT, Direction.EAST, true);
        CompatTests.assertStands(helper, FLUX_PLUG, plug);
        CompatTests.assertStands(helper, FLUX_POINT, point);
        CompatTests.assertStands(helper, FLUX_SINK, ModBlocks.SURGE_BANK.get());
        backHome(ShowroomStations.pad(helper, FLUX_SINK.east(), Direction.WEST, showroom, true));

        bank(helper, LASER_BANK, Direction.EAST, showroom);
        Block node = block("laserio:laser_node");
        CompatTests.click(helper, player, new ItemStack(node), LASER_BANK, Direction.EAST, true);
        CompatTests.click(helper, player, new ItemStack(node), LASER_TO.below(), Direction.UP, true);
        CompatTests.click(helper, player, new ItemStack(ModBlocks.SURGE_BANK.get()), LASER_TO, Direction.EAST, true);
        CompatTests.assertStands(helper, LASER_FROM, node);
        CompatTests.assertStands(helper, LASER_TO, node);
        CompatTests.assertStands(helper, LASER_SINK, ModBlocks.SURGE_BANK.get());
        backHome(ShowroomStations.pad(helper, LASER_SINK.east(), Direction.WEST, showroom, true));

        ItemStack full = new ItemStack(ModBlocks.FLUID_OUTPUT_HATCH.get());
        full.set(ModDataComponents.FLUIDS.get(), List.of(SimpleFluidContent.copyOf(new FluidStack(Fluids.WATER, WATER))));
        Block pipe = block("mekanism:basic_mechanical_pipe");
        CompatTests.click(helper, player, full, WATER_OUT.below(), Direction.UP, true);
        CompatTests.click(helper, player, new ItemStack(pipe), WATER_OUT, Direction.EAST, true);
        CompatTests.click(helper, player, new ItemStack(ModBlocks.FLUID_INPUT_HATCH.get()), PIPE, Direction.EAST, true);
        CompatTests.assertStands(helper, WATER_OUT, ModBlocks.FLUID_OUTPUT_HATCH.get());
        CompatTests.assertStands(helper, PIPE, pipe);
        CompatTests.assertStands(helper, WATER_IN, ModBlocks.FLUID_INPUT_HATCH.get());
        CompatTests.mekanismPullsFrom(helper, PIPE, Direction.WEST, Direction.EAST);
    }

    /**
     * Super Factory Manager runs a crusher with a program that names no side; Create's funnel
     * empties a crusher fitted to the full into a hopper, paused by a lever until a player
     * pulls it. One chest of raw iron feeds both over the base's network.
     */
    private void crushers(GameTestHelper helper, UUID showroom) {
        ServerPlayer player = CompatTests.aPlayerWhoCanBeToldThings(helper);
        Block managerBlock = block("sfm:manager");
        Block sfmCable = block("sfm:cable");
        helper.setBlock(SFM_CELL, ModBlocks.SURGE_BANK.get().defaultBlockState().setValue(MachineBlock.FACING, Direction.NORTH));
        take(ShowroomStations.pad(helper, SFM_CELL.above(), Direction.DOWN, showroom, true), POWER, TransferKind.ENERGY, 0);
        CompatTests.click(helper, player, new ItemStack(managerBlock), SFM_MANAGER.below(), Direction.UP, true);
        for (int x = 2; x <= 4; x++) {
            CompatTests.click(helper, player, new ItemStack(sfmCable), new BlockPos(x, 2, 7), Direction.UP, true);
            CompatTests.assertStands(helper, new BlockPos(x, 3, 7), sfmCable);
        }
        CompatTests.assertStands(helper, SFM_MANAGER, managerBlock);
        helper.setBlock(SFM_ORE, Blocks.BARREL);
        helper.setBlock(SFM_CRUSHER, ModBlocks.RESONANCE_CRUSHER.get());
        helper.setBlock(SFM_DUST, Blocks.BARREL);
        take(ShowroomStations.pad(helper, SFM_ORE.south(), Direction.NORTH, showroom, false), ORE, TransferKind.ITEM,
                ShowroomStations.KEEP);
        String program = String.join("\n",
                "NAME \"showroom\"",
                "EVERY 20 TICKS DO",
                "    INPUT FROM ore",
                "    OUTPUT TO crusher",
                "END",
                "EVERY 20 TICKS DO",
                "    INPUT FROM crusher",
                "    OUTPUT TO dust",
                "END",
                "EVERY TICK DO",
                "    INPUT fe:: FROM cell",
                "    OUTPUT fe:: TO crusher",
                "END");
        ItemStack disk = new ItemStack(item("sfm:disk"));
        Object labels = call(CompatTests.SFM_LABELS, null, "empty");
        for (var label : List.of(java.util.Map.entry("ore", SFM_ORE), java.util.Map.entry("crusher", SFM_CRUSHER),
                java.util.Map.entry("dust", SFM_DUST), java.util.Map.entry("cell", SFM_CELL))) {
            call(CompatTests.SFM_LABELS, labels, "add", label.getKey(), helper.absolutePos(label.getValue()));
        }
        call(CompatTests.SFM_LABELS, labels, "save", disk);
        call("ca.teamdman.sfm.common.item.DiskItem", null, "setProgram", disk, program);
        call(CompatTests.SFM_MANAGER, helper.getBlockEntity(SFM_MANAGER), "setItem", 0, disk);

        helper.setBlock(LEVER.below(2), Blocks.STONE);
        helper.setBlock(LEVER.below(), Blocks.STONE);
        helper.setBlock(LEVER, Blocks.LEVER.defaultBlockState().setValue(LeverBlock.FACE, AttachFace.FLOOR)
                .setValue(LeverBlock.FACING, Direction.EAST).setValue(LeverBlock.POWERED, true));
        ResonanceCrusherBlockEntity crusher = ShowroomStations.machine(helper, CREATE_CRUSHER,
                ModBlocks.RESONANCE_CRUSHER.get(), ResonanceCrusherBlockEntity.class);
        for (UpgradeType type : List.of(UpgradeType.STACK, UpgradeType.SPEED)) {
            Item upgrade = type == UpgradeType.STACK ? ModItems.STACK_UPGRADE.get() : ModItems.SPEED_UPGRADE.get();
            crusher.upgradeInventory().insertItem(type.ordinal(), new ItemStack(upgrade, 64), false);
        }
        PadFace onTop = ShowroomStations.pad(helper, CREATE_CRUSHER.above(), Direction.DOWN, showroom, true);
        take(onTop, ORE, TransferKind.ITEM, 2 * ShowroomStations.KEEP);
        take(onTop, POWER, TransferKind.ENERGY, 0);
        // Set by its state: which way a click turns a funnel is Create's business, and the rig
        // needs this one. Facing down off the crusher's bottom, pulling, held by the lever.
        BlockState funnel = block("create:andesite_funnel").defaultBlockState();
        funnel = with(funnel, "facing", "down");
        funnel = with(funnel, "extracting", "true");
        funnel = with(funnel, "powered", "true");
        helper.setBlock(FUNNEL, funnel);
        helper.setBlock(HOPPER, Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, Direction.EAST));
        helper.setBlock(FUNNEL_CHEST, Blocks.CHEST);

        IItemHandler ore = ShowroomStations.chest(helper, ORE_CHEST);
        ShowroomStations.stock(ore, 0, ore.getSlots(), () -> new ItemStack(Items.RAW_IRON, 64));
        send(ShowroomStations.pad(helper, ORE_CHEST.south(), Direction.NORTH, showroom, true), ORE, TransferKind.ITEM);
    }

    /**
     * An AE2 network as a player lays a first autocrafting line: an energy acceptor on the base's
     * power, a cell, a drive with a 4k cell, an interface the stock comes in through, two
     * crafting CPUs, a terminal, and two pattern providers. The first pushes raw iron through a
     * pad's door to a Resonance Crusher; the second pushes copper through one door and redstone
     * through a door on the second network to four Metallurgic Infusers, one pattern whole to
     * one machine.
     */
    private void ae2(GameTestHelper helper, UUID showroom) {
        IItemHandler stock = ShowroomStations.chest(helper, AE_STOCK_CHEST);
        ShowroomStations.stock(stock, 0, 9, () -> new ItemStack(Items.RAW_IRON, 64));
        ShowroomStations.stock(stock, 9, 18, () -> new ItemStack(Items.COPPER_INGOT, 64));
        ShowroomStations.stock(stock, 18, 27, () -> new ItemStack(Items.REDSTONE, 64));
        send(ShowroomStations.pad(helper, AE_STOCK_CHEST.south(), Direction.NORTH, showroom, true), AE_STOCK, TransferKind.ITEM);

        CompatTests.place(helper, ACCEPTOR, "ae2:energy_acceptor", Direction.SOUTH);
        CompatTests.place(helper, AE_CELL, "ae2:energy_cell", Direction.SOUTH);
        CompatTests.place(helper, DRIVE, "ae2:drive", Direction.SOUTH);
        CompatTests.place(helper, INTERFACE, "ae2:interface", Direction.SOUTH);
        CompatTests.place(helper, PROVIDER_DUST, "ae2:pattern_provider", Direction.SOUTH);
        CompatTests.place(helper, PROVIDER_ALLOY, "ae2:pattern_provider", Direction.SOUTH);
        CompatTests.place(helper, CPU_SMALL, "ae2:1k_crafting_storage", Direction.SOUTH);
        CompatTests.place(helper, CPU_LARGE, "ae2:4k_crafting_storage", Direction.SOUTH);
        Object inventory = call(AE2_DRIVE, helper.getBlockEntity(DRIVE), "getInternalInventory");
        ItemStack left = (ItemStack) call(AE2_INVENTORY, inventory, "addItems", new ItemStack(item("ae2:item_storage_cell_4k")));
        if (left == null || !left.isEmpty()) {
            throw new GameTestAssertException("the rig: the drive did not take the 4k cell");
        }
        // Cables and the terminal are parts: a crouching click, so the block clicked is not used.
        ServerPlayer player = CompatTests.aPlayerWhoCanBeToldThings(helper);
        Block cableBus = block("ae2:cable_bus");
        for (BlockPos cable : CABLES) {
            CompatTests.click(helper, player, new ItemStack(item("ae2:fluix_glass_cable")), cable.below(), Direction.UP, true);
            CompatTests.assertStands(helper, cable, cableBus);
        }
        CompatTests.click(helper, player, new ItemStack(item("ae2:fluix_glass_cable")), TERMINAL_CABLE.below(), Direction.UP, true);
        CompatTests.assertStands(helper, TERMINAL_CABLE, cableBus);
        CompatTests.click(helper, player, new ItemStack(item("ae2:terminal")), TERMINAL_CABLE, Direction.SOUTH, true);
        if (call("appeng.api.parts.PartHelper", null, "getPart", helper.getLevel(), helper.absolutePos(TERMINAL_CABLE),
                Direction.SOUTH) == null) {
            throw new GameTestAssertException("the rig: no terminal on the cable at " + TERMINAL_CABLE);
        }

        take(ShowroomStations.pad(helper, ACCEPTOR.above(), Direction.DOWN, showroom, true), POWER, TransferKind.ENERGY, 0);
        take(ShowroomStations.pad(helper, INTERFACE.above(), Direction.DOWN, showroom, true), AE_STOCK, TransferKind.ITEM, 0);
        PadFace dustDoor = ShowroomStations.pad(helper, PROVIDER_DUST.south(), Direction.NORTH, showroom, true);
        door(dustDoor, CRUSH_JOB, TransferKind.ITEM);
        take(dustDoor, RESULTS, TransferKind.ITEM, 0);
        PadFace alloyDoor = ShowroomStations.pad(helper, PROVIDER_ALLOY.south(), Direction.NORTH, showroom, true);
        door(alloyDoor, ALLOY_JOB, TransferKind.ITEM);
        take(alloyDoor, RESULTS, TransferKind.ITEM, 0);
        door(ShowroomStations.pad(helper, PROVIDER_ALLOY.above(), Direction.DOWN, network, true), INFUSING, TransferKind.ITEM);

        helper.setBlock(AE_CRUSHER, ModBlocks.RESONANCE_CRUSHER.get());
        PadFace crusherTop = ShowroomStations.pad(helper, AE_CRUSHER.above(), Direction.DOWN, showroom, true);
        take(crusherTop, CRUSH_JOB, TransferKind.ITEM, 0);
        take(crusherTop, POWER, TransferKind.ENERGY, 0);
        send(ShowroomStations.pad(helper, AE_CRUSHER.below(), Direction.UP, showroom, true), RESULTS, TransferKind.ITEM);

        for (BlockPos infuser : INFUSERS) {
            CompatTests.place(helper, infuser, "mekanism:metallurgic_infuser", Direction.SOUTH);
        }
    }

    /**
     * Pads on other mods' stores: cobblestone split evenly into a Sophisticated barrel, a dank in
     * its dock and an Energized Smelter; a drawer, a bin, a hopper's door and the smelter giving
     * to one chest; a Powah cell's door and Mekanism's cube giving power to the infusers and to a
     * bank that hands what is left back to the base.
     */
    private void stores(GameTestHelper helper, UUID showroom) {
        IItemHandler cobble = ShowroomStations.chest(helper, COBBLE_CHEST);
        ShowroomStations.stock(cobble, 0, cobble.getSlots(), () -> new ItemStack(Items.COBBLESTONE, 64));
        PadFace cobblePad = ShowroomStations.pad(helper, COBBLE_CHEST.south(), Direction.NORTH, network, true);
        send(cobblePad, TO_STORES, TransferKind.ITEM);
        // The one item sender that shares its sends among the stores; a spread is the sending pad's own.
        cobblePad.link(TO_STORES, TransferKind.ITEM).setDistribution(Distribution.EVEN_SPLIT);

        CompatTests.place(helper, BARREL, "sophisticatedstorage:barrel", Direction.SOUTH);
        take(ShowroomStations.pad(helper, BARREL.south(), Direction.NORTH, network, true), TO_STORES, TransferKind.ITEM, 0);
        CompatTests.place(helper, DOCK, "dankstorage:dock", Direction.SOUTH);
        take(ShowroomStations.pad(helper, DOCK.south(), Direction.NORTH, network, true), TO_STORES, TransferKind.ITEM, 0);
        CompatTests.place(helper, SMELTER, "mekanism:energized_smelter", Direction.SOUTH);

        CompatTests.place(helper, DRAWER, "functionalstorage:oak_1", Direction.SOUTH);
        send(ShowroomStations.pad(helper, DRAWER.south(), Direction.NORTH, network, true), FROM_STORES, TransferKind.ITEM);
        CompatTests.place(helper, BIN, "mekanism:basic_bin", Direction.SOUTH);
        send(ShowroomStations.pad(helper, BIN.south(), Direction.NORTH, network, true), FROM_STORES, TransferKind.ITEM);
        helper.setBlock(GRANITE_HOPPER, Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, Direction.EAST));
        helper.setBlock(GRANITE_CHEST, Blocks.CHEST);
        IItemHandler granite = helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, helper.absolutePos(GRANITE_CHEST), null);
        if (granite == null) {
            throw new GameTestAssertException("the rig: no chest at " + GRANITE_CHEST);
        }
        ShowroomStations.stock(granite, 0, 8, () -> new ItemStack(Items.GRANITE, 64));
        door(ShowroomStations.pad(helper, GRANITE_HOPPER.east(), Direction.WEST, network, true), FROM_STORES, TransferKind.ITEM);

        CompatTests.place(helper, POWAH_CELL, "powah:energy_cell_starter", Direction.SOUTH);
        take(ShowroomStations.pad(helper, POWAH_CELL.above(), Direction.DOWN, showroom, true), POWER, TransferKind.ENERGY, 0);
        door(ShowroomStations.pad(helper, POWAH_CELL.east(), Direction.WEST, network, true), FROM_STORES, TransferKind.ENERGY);
        helper.setBlock(RETURN_BANK, ModBlocks.SURGE_BANK.get().defaultBlockState().setValue(MachineBlock.FACING, Direction.SOUTH));
        take(ShowroomStations.pad(helper, RETURN_BANK.above(), Direction.DOWN, network, true), FROM_STORES, TransferKind.ENERGY, 0);
        backHome(ShowroomStations.pad(helper, RETURN_BANK.south(), Direction.NORTH, showroom, true));

        ShowroomStations.chest(helper, OUT_CHEST);
        take(ShowroomStations.pad(helper, OUT_CHEST.south(), Direction.NORTH, network, true), FROM_STORES, TransferKind.ITEM, 0);
    }

    private void signs(GameTestHelper helper) {
        sign(helper, new BlockPos(2, 3, 4), "Mekanism cable", "bank > cable", "> cube > door", "> infusers");
        sign(helper, new BlockPos(9, 3, 4), "Flux Networks", "bank > plug", "point > bank", "> base");
        sign(helper, new BlockPos(17, 3, 4), "LaserIO", "bank > node", "node > bank", "> base");
        sign(helper, new BlockPos(25, 3, 4), "Mekanism pipe", "full hatch", "> pipe >", "empty hatch");
        sign(helper, new BlockPos(4, 3, 9), "Super Factory", "Manager: ore,", "dust and power", "no side named");
        sign(helper, new BlockPos(10, 3, 9), "Create funnel", "flip the lever:", "dust drops", "into the hopper");
        sign(helper, new BlockPos(13, 3, 8), "raw iron for", "both crushers", "", "");
        sign(helper, new BlockPos(2, 3, 15), "AE2 terminal:", "ask for iron", "dust or", "Infused Alloy");
        sign(helper, new BlockPos(8, 3, 16), "pattern 1:", "raw iron >", "crusher", "> dust back");
        sign(helper, new BlockPos(13, 3, 20), "pattern 2:", "whole, to one", "infuser: 2 pads", "in, 1 pad out");
        sign(helper, new BlockPos(2, 3, 24), "cobble split:", "barrel, dank,", "smelter", "");
        sign(helper, new BlockPos(14, 3, 24), "drawer, bin,", "hopper, smelter", "> out chest", "");
        sign(helper, new BlockPos(21, 3, 24), "Powah + cube", "> infusers", "rest > base", "");
    }

    /**
     * What needs the other mods' blocks to have ticked: Flux's network and its two devices,
     * the laser link and its cards, both patterns, the pads on the infusers (whose faces are read
     * off the machine) and on the smelter, the dank opened and docked, and the stores' first
     * contents. Run once, a few ticks after the build.
     */
    public void finish() {
        GameTestHelper helper = helper();
        UUID showroom = base.network();
        if (showroom == null || network == null) {
            throw new GameTestAssertException("the rig: the mods area is finished on networks that are gone");
        }
        LinkNetworkManager manager = LogicPadTests.manager(helper);
        ServerPlayer player = CompatTests.aPlayerWhoCanBeToldThings(helper);

        Object flux = CompatTests.aFluxNetwork(player, "Showroom");
        CompatTests.joinFlux(helper, FLUX_PLUG, flux);
        CompatTests.joinFlux(helper, FLUX_POINT, flux);
        CompatTests.linkLasers(helper, LASER_FROM, LASER_TO);
        CompatTests.laserCard(helper, LASER_FROM, Direction.WEST, "laserio:card_energy", CompatTests.LASER_EXTRACT);
        CompatTests.laserCard(helper, LASER_TO, Direction.EAST, "laserio:card_energy", CompatTests.LASER_INSERT);

        CompatTests.putAPattern(helper, providerAt(helper, PROVIDER_DUST), List.of(new ItemStack(Items.RAW_IRON)),
                List.of(new ItemStack(ModItems.IRON_DUST.get(), 2)));
        Object alloyProvider = providerAt(helper, PROVIDER_ALLOY);
        CompatTests.putAPattern(helper, alloyProvider, List.of(new ItemStack(Items.COPPER_INGOT), new ItemStack(Items.REDSTONE)),
                List.of(new ItemStack(alloy())));
        call(AE2_CONFIG, call(AE2_PROVIDER_LOGIC, alloyProvider, "getConfigManager"), "putSetting",
                ae2Field(AE2_SETTINGS, "BLOCKING_MODE"), ae2Enum(AE2_YES_NO, "YES"));

        for (BlockPos infuser : INFUSERS) {
            Direction copperFace = CompatTests.faceThatTakes(helper, infuser, List.of(Items.COPPER_INGOT), Items.REDSTONE);
            Direction redstoneFace = CompatTests.faceThatTakes(helper, infuser, List.of(Items.REDSTONE, Items.COAL),
                    Items.COPPER_INGOT);
            Direction resultFace = faceThatOnlyGives(helper, infuser, List.of(Items.COPPER_INGOT, Items.REDSTONE, Items.COAL));
            Direction powerFace = powerFace(helper, infuser, List.of(redstoneFace, copperFace, resultFace), List.of());
            // A pad only where something passes: copper in, redstone in, the alloy out, power through one of the three.
            for (Direction side : new LinkedHashSet<>(List.of(copperFace, redstoneFace, resultFace, powerFace))) {
                PadFace pad = CompatTests.padOn(helper, infuser, side);
                boolean infusing = side == redstoneFace;
                join(manager, pad, infusing ? network : showroom);
                if (infusing) {
                    pad.link(INFUSING, TransferKind.ITEM).setRole(true, false);
                } else if (side == copperFace) {
                    pad.link(ALLOY_JOB, TransferKind.ITEM).setRole(true, false);
                } else if (side == resultFace) {
                    send(pad, RESULTS, TransferKind.ITEM);
                }
                if (side == powerFace) {
                    diamond(pad);
                    take(pad, infusing ? FROM_STORES : POWER, TransferKind.ENERGY, 0);
                }
                pads.add(pad);
            }
        }

        // The smelter the same: cobblestone in, stone out, and power through a face of its own, which is the
        // base's network where the two item pads are the stores'.
        Direction cobbleFace = CompatTests.faceThatTakes(helper, SMELTER, List.of(Items.COBBLESTONE), Items.REDSTONE);
        Direction stoneFace = faceThatOnlyGives(helper, SMELTER, List.of(Items.COBBLESTONE, Items.REDSTONE, Items.COAL));
        Direction smelterPower = powerFace(helper, SMELTER, List.of(Direction.DOWN), List.of(cobbleFace, stoneFace));
        for (Direction side : List.of(cobbleFace, stoneFace, smelterPower)) {
            PadFace pad = CompatTests.padOn(helper, SMELTER, side);
            diamond(pad);
            if (side == smelterPower) {
                join(manager, pad, showroom);
                take(pad, POWER, TransferKind.ENERGY, 0);
            } else {
                join(manager, pad, network);
                if (side == cobbleFace) {
                    take(pad, TO_STORES, TransferKind.ITEM, 0);
                } else {
                    send(pad, FROM_STORES, TransferKind.ITEM);
                }
            }
            pads.add(pad);
        }

        ItemStack dank = new ItemStack(item("dankstorage:dank_1"));
        player.setItemInHand(InteractionHand.MAIN_HAND, dank);
        player.setShiftKeyDown(false);
        player.gameMode.useItem(player, helper.getLevel(), dank, InteractionHand.MAIN_HAND);
        player.closeContainer();
        Object frequency = call("tfar.dankstorage.item.DankItem", null, "getFrequency", dank);
        if (!(frequency instanceof Number number) || number.intValue() < 0) {
            throw new GameTestAssertException("the rig: the dank opened once has no frequency: " + frequency);
        }
        LogicPadTests.rightClick(helper, player, DOCK, false);
        if (!player.getMainHandItem().isEmpty()) {
            throw new GameTestAssertException("the rig: the dank did not go into its dock");
        }

        // The cobblestone pad may have sent before this runs: in his client of 2026-12-17 it had, slot 7 refused a
        // whole stack, and the drawer, the bin and both wakes below never ran. So the barrel is filled by what it
        // takes in all, whatever it holds already, and ten are taken back out for the pads to bring.
        IItemHandler barrel = CompatTests.itemsOf(helper, BARREL);
        for (int stack = 0; stack <= barrel.getSlots()
                && ItemHandlerHelper.insertItem(barrel, new ItemStack(Items.COBBLESTONE, 64), false).isEmpty(); stack++) {
        }
        if (ItemHandlerHelper.insertItem(barrel, new ItemStack(Items.COBBLESTONE), true).isEmpty()) {
            throw new GameTestAssertException("the rig: the barrel is not full after " + (barrel.getSlots() + 1) + " stacks");
        }
        int back = LEFT_FOR_THE_PADS;
        for (int slot = barrel.getSlots() - 1; slot >= 0 && back > 0; slot--) {
            back -= barrel.extractItem(slot, back, false).getCount();
        }
        if (back > 0) {
            throw new GameTestAssertException("the rig: the full barrel gave back " + (LEFT_FOR_THE_PADS - back) + " of "
                    + LEFT_FOR_THE_PADS);
        }
        CompatTests.fill(helper, DRAWER, Items.ANDESITE, STORED);
        CompatTests.fill(helper, BIN, Items.DIORITE, STORED);
        manager.wake(showroom);
        manager.wake(network);
    }

    /**
     * The face of a machine power goes in through: the first of {@code first} that takes it (a face that wears a
     * pad already), else the bottom as Mekanism ships it, else any; never one of {@code never}.
     */
    private static Direction powerFace(GameTestHelper helper, BlockPos machine, List<Direction> first, List<Direction> never) {
        List<Direction> order = new ArrayList<>(first);
        order.addAll(SIX.reversed());
        for (Direction side : order) {
            IEnergyStorage power = never.contains(side) ? null : helper.getLevel().getCapability(
                    Capabilities.EnergyStorage.BLOCK, helper.absolutePos(machine), side);
            if (power != null && power.canReceive()) {
                return side;
            }
        }
        throw new GameTestAssertException("the rig: no face of the machine at " + machine + " takes power");
    }

    /**
     * The face a machine's results leave through, read off the machine: the one that shows slots and takes none
     * of what the machine is fed. An empty machine has nothing to hand out, so this is all that tells that face
     * from the rest; that it is the right one is the proof's alloy and stone arriving.
     */
    private static Direction faceThatOnlyGives(GameTestHelper helper, BlockPos machine, List<Item> fed) {
        StringBuilder seen = new StringBuilder();
        for (Direction side : SIX) {
            IItemHandler items = helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, helper.absolutePos(machine), side);
            int slots = items == null ? 0 : items.getSlots();
            boolean takes = false;
            for (Item item : fed) {
                takes |= slots > 0 && ItemHandlerHelper.insertItem(items, new ItemStack(item), true).isEmpty();
            }
            seen.append(' ').append(side.getName()).append(':').append(slots).append(takes ? "+" : "-");
            if (slots > 0 && !takes) {
                return side;
            }
        }
        throw new GameTestAssertException("the rig: no face of " + machine + " shows slots and takes none of " + fed + ":" + seen);
    }

    /** What a pad is set to move that the block behind it has no door for on that face, or null. */
    private static @Nullable String nothingBehind(PadFace pad) {
        for (int channel = 0; channel < PadFace.CHANNELS; channel++) {
            for (TransferKind kind : List.of(TransferKind.ITEM, TransferKind.FLUID, TransferKind.ENERGY)) {
                var link = pad.link(channel, kind);
                if (!link.participates() && !link.pushEnabled()) {
                    continue;
                }
                IItemHandler items = kind == TransferKind.ITEM ? pad.targetItems() : null;
                boolean door = switch (kind) {
                    case ITEM -> items != null && items.getSlots() > 0;
                    case FLUID -> pad.targetFluids() != null;
                    default -> pad.targetEnergy() != null;
                };
                if (!door) {
                    return kind.name().toLowerCase(Locale.ROOT) + " on channel " + (channel + 1);
                }
            }
        }
        return null;
    }

    // ------------------------------------------------------------------ what it shows

    @Override
    String report() {
        return watch.report();
    }

    @Override
    @Nullable String fault() {
        GameTestHelper helper = helper();
        long now = helper.getLevel().getGameTime();
        Item dust = ModItems.IRON_DUST.get();
        watch.see("Mekanism's cable fills the cube from a Surge Bank", energyHeld(helper, MEK_CUBE) > 0, now);
        watch.see("the Flux point fills the bank behind it", energyHeld(helper, FLUX_SINK) > 0, now);
        watch.see("the second laser node fills the bank behind it", energyHeld(helper, LASER_SINK) > 0, now);
        watch.see("all the water crosses Mekanism's pipe", CompatTests.fluidInside(helper, WATER_IN, Fluids.WATER) == WATER, now);
        Object state = call(CompatTests.SFM_MANAGER, helper.getBlockEntity(SFM_MANAGER), "getState");
        watch.see("Super Factory Manager runs its program", "RUNNING".equals(String.valueOf(state)), now, String.valueOf(state));
        watch.see("iron dust in the manager's barrel", heldBy(helper, SFM_DUST, dust) > 0, now);
        watch.see("the funnel's crusher holds more than a stack of dust", heldBy(helper, CREATE_CRUSHER, dust) > 64, now);

        Object grid = call(AE2_PROVIDER_LOGIC, providerAt(helper, PROVIDER_DUST), "getGrid");
        boolean powered = grid != null && Boolean.TRUE.equals(call("appeng.api.networking.energy.IEnergyService",
                call(AE2_GRID, grid, "getEnergyService"), "isNetworkPowered"));
        watch.see("the AE2 network is powered", powered, now);
        watch.see("the stock is in the AE2 network", powered && inTheNetwork(grid, Items.RAW_IRON) >= 2
                && inTheNetwork(grid, Items.COPPER_INGOT) >= 4 && inTheNetwork(grid, Items.REDSTONE) >= 4, now);
        watch.see("AE2 can craft iron dust and Infused Alloy", powered && craftable(grid, dust) && craftable(grid, alloy()), now);
        List<BlockPos> dark = INFUSERS.stream().filter(infuser -> energyHeld(helper, infuser) <= 0).toList();
        watch.see("every Metallurgic Infuser holds power", dark.isEmpty(), now, "none in " + dark);

        IItemHandler out = CompatTests.itemsOf(helper, OUT_CHEST);
        List<String> notOut = new ArrayList<>();
        for (Item item : List.of(Items.ANDESITE, Items.DIORITE, Items.GRANITE, Items.STONE)) {
            if (!ShowroomStations.holds(out, item)) {
                notOut.add(item.toString());
            }
        }
        watch.see("the drawer's, the bin's, the hopper's and the smelter's goods in the out chest", notOut.isEmpty(), now,
                "no " + String.join(", ", notOut));
        watch.see("the Sophisticated barrel is full of cobblestone",
                !ItemHandlerHelper.insertItem(CompatTests.itemsOf(helper, BARREL), new ItemStack(Items.COBBLESTONE), true).isEmpty(), now);
        watch.see("cobblestone in the dank", CompatTests.held(helper, DOCK, Items.COBBLESTONE) > 0, now);
        watch.see("the Powah cell holds power", energyHeld(helper, POWAH_CELL) > 0, now);
        watch.see("the bank that hands power back holds some", energyHeld(helper, RETURN_BANK) > 0, now);

        List<String> away = new ArrayList<>();
        for (PadFace pad : pads) {
            if (!pad.inReach()) {
                away.add(String.format(Locale.ROOT, "the pad at %s is %.1f from the network's centre, its reach %d",
                        pad.hostPos().subtract(helper.absolutePos(BlockPos.ZERO)).toShortString(),
                        Math.sqrt(Vec3.atCenterOf(pad.hostPos()).distanceToSqr(pad.networkCenter())), pad.range()));
            }
        }
        watch.see("every pad of the mods area in reach", !pads.isEmpty() && away.isEmpty(), now, String.join(", ", away));

        // "why do the metallyric infussers have 5 pads on them in the showroom?" (Symo, 2026-12-17): a pad stands
        // only where the machine has a door for what the pad moves, and a machine wears no more pads than it has slots.
        List<String> idle = new ArrayList<>();
        Map<BlockPos, Integer> worn = new LinkedHashMap<>();
        for (PadFace pad : pads) {
            worn.merge(pad.targetPos(), 1, Integer::sum);
            String nothing = nothingBehind(pad);
            if (nothing != null) {
                idle.add("the pad on the " + pad.direction().getOpposite().getName() + " of "
                        + pad.targetPos().subtract(helper.absolutePos(BlockPos.ZERO)).toShortString() + " moves " + nothing
                        + " and the block has no door for it there");
            }
        }
        worn.forEach((machine, count) -> {
            IItemHandler all = helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, machine, null);
            String where = machine.subtract(helper.absolutePos(BlockPos.ZERO)).toShortString();
            if (all == null) {
                idle.add("the machine at " + where + " shows its slots to no side");
            } else if (count > all.getSlots()) {
                idle.add(count + " pads on the " + all.getSlots() + " slots of the machine at " + where);
            }
        });
        watch.see("no machine wears a pad with nothing to do", !pads.isEmpty() && idle.isEmpty(), now, String.join(", ", idle));
        return watch.missing(now);
    }

    @Override
    void clear() {
        if (network != null) {
            UUID gone = network;
            network = null;
            LogicPadTests.manager(helper()).delete(gone, LogicPadTests.testPlayer(helper(), "showroom", 2));
        }
        pads.clear();
        jobs[0] = null;
        jobs[1] = null;
    }

    // ------------------------------------------------------------------ the gate's hands

    /**
     * Holds the proof until the cobblestone pad has sent into the barrel, so that {@link #finish} runs after the
     * pads have moved, the order his client ran it in on 2026-12-17 and the one a fill slot by slot broke in.
     */
    void assertThePadsSentFirst() {
        if (!ShowroomStations.holds(CompatTests.itemsOf(helper(), BARREL), Items.COBBLESTONE)) {
            throw new GameTestAssertException("showroom: no cobblestone in the barrel yet, so no pad has sent before the finish");
        }
    }

    /** Flips the lever by hand, as he does first at the Create rig: the funnel starts pulling. */
    void pullTheLever() {
        ServerPlayer player = LogicPadTests.testPlayer(helper(), "showroom");
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        LogicPadTests.rightClick(helper(), player, LEVER, false);
        if (helper().getBlockState(LEVER).getValue(LeverBlock.POWERED)) {
            throw new GameTestAssertException("the rig: the lever did not flip");
        }
    }

    void assertFunnelled() {
        Item dust = ModItems.IRON_DUST.get();
        if (heldBy(helper(), FUNNEL_CHEST, dust) <= 0) {
            throw new GameTestAssertException("the funnel drops the crusher's dust into the hopper and on into the chest: "
                    + heldBy(helper(), CREATE_CRUSHER, dust) + " dust in the crusher, the funnel "
                    + helper().getBlockState(FUNNEL));
        }
    }

    /** Four iron dust and four Infused Alloy asked for, as the terminal asks. */
    void requestBothJobs() {
        Object crafting = call(AE2_GRID, CompatTests.gridAt(helper(), PROVIDER_DUST), "getCraftingService");
        Object strategy = ae2Enum(AE2_STRATEGY, "REPORT_MISSING_ITEMS");
        jobs[0] = call(AE2_CRAFTING, crafting, "beginCraftingCalculation", helper().getLevel(),
                CompatTests.aTerminalsRequest(helper(), PROVIDER_DUST), key(ModItems.IRON_DUST.get()), 4L, strategy);
        jobs[1] = call(AE2_CRAFTING, crafting, "beginCraftingCalculation", helper().getLevel(),
                CompatTests.aTerminalsRequest(helper(), PROVIDER_ALLOY), key(alloy()), 4L, strategy);
    }

    void assertCalculated() {
        for (Object job : jobs) {
            if (!(job instanceof Future<?> calculation) || !calculation.isDone()) {
                throw new GameTestAssertException("the rig: AE2 works both jobs out");
            }
        }
    }

    void submitBothJobs() {
        Object crafting = call(AE2_GRID, CompatTests.gridAt(helper(), PROVIDER_DUST), "getCraftingService");
        for (Object job : jobs) {
            Object plan = CompatTests.resultOf((Future<?>) job);
            Object missing = call(AE2_PLAN, plan, "missingItems");
            if (!Boolean.TRUE.equals(call(AE2_COUNTER, missing, "isEmpty"))) {
                throw new GameTestAssertException("the rig: a plan misses " + listed(missing));
            }
            Object submitted = call(AE2_CRAFTING, crafting, "submitJob", plan, null, null, true, nobody());
            if (!Boolean.TRUE.equals(call(AE2_SUBMITTED, submitted, "successful"))) {
                throw new GameTestAssertException("the rig: a job is refused: " + call(AE2_SUBMITTED, submitted, "errorCode")
                        + " " + call(AE2_SUBMITTED, submitted, "errorDetail"));
            }
        }
        if (!CompatTests.aCpuIsBusy(CompatTests.gridAt(helper(), PROVIDER_DUST))) {
            throw new GameTestAssertException("the rig: no crafting CPU took the jobs");
        }
    }

    void assertJobsDone() {
        Object grid = CompatTests.gridAt(helper(), PROVIDER_DUST);
        if (CompatTests.aCpuIsBusy(grid)) {
            throw new GameTestAssertException("both crafting jobs finish: " + inTheNetwork(grid, ModItems.IRON_DUST.get())
                    + " iron dust and " + inTheNetwork(grid, alloy()) + " Infused Alloy in the network, the dust's provider "
                    + stateOf(providerAt(helper(), PROVIDER_DUST)) + ", the alloy's " + stateOf(providerAt(helper(), PROVIDER_ALLOY)));
        }
    }

    void assertJobsDelivered() {
        Object grid = CompatTests.gridAt(helper(), PROVIDER_DUST);
        long dust = inTheNetwork(grid, ModItems.IRON_DUST.get());
        long alloys = inTheNetwork(grid, alloy());
        if (dust < 4 || alloys < 4) {
            throw new GameTestAssertException("both jobs' results are in the network: " + dust + " iron dust and " + alloys
                    + " Infused Alloy, four of each asked for");
        }
    }

    // ------------------------------------------------------------------ building

    /** A Surge Bank facing {@code front}, a pad on its top taking the base's power. */
    private static void bank(GameTestHelper helper, BlockPos at, Direction front, UUID showroom) {
        helper.setBlock(at, ModBlocks.SURGE_BANK.get().defaultBlockState().setValue(MachineBlock.FACING, front));
        take(ShowroomStations.pad(helper, at.above(), Direction.DOWN, showroom, true), POWER, TransferKind.ENERGY, 0);
    }

    /** A door: the block behind pushes into the pad, and the pad hands it to the channel's receivers. */
    private static void door(PadFace pad, int channel, TransferKind kind) {
        var link = pad.link(channel, kind);
        link.setRole(false, false);
        link.setPush(true);
        if (kind == TransferKind.ENERGY) {
            link.setDistribution(Distribution.EVEN_SPLIT);
        }
    }

    /** Sends what a rig's last bank holds back onto the base's power, slowly, so it is seen held. */
    private static void backHome(PadFace pad) {
        send(pad, POWER, TransferKind.ENERGY);
        pad.link(POWER, TransferKind.ENERGY).setDelay(SLOW);
    }

    private static void diamond(PadFace pad) {
        pad.upgradeHandler().setStackInSlot(PadFace.SLOT_TIER, new ItemStack(ModItems.DIAMOND_TIER_UPGRADE.get()));
    }

    private static void join(LinkNetworkManager manager, PadFace pad, UUID network) {
        if (manager.join(pad, network) == null) {
            throw new GameTestAssertException("the rig: the pad at " + pad.hostPos() + " could not join " + network);
        }
    }

    private static boolean craftable(Object grid, Item item) {
        return Boolean.TRUE.equals(call(AE2_CRAFTING, call(AE2_GRID, grid, "getCraftingService"), "isCraftable", key(item)));
    }

    private static Item alloy() {
        return item("mekanism:alloy_infused");
    }

    /** A block state with a property of another mod's set by its name, as {@code /setblock} reads it. */
    private static BlockState with(BlockState state, String name, String value) {
        Property<?> property = state.getBlock().getStateDefinition().getProperty(name);
        if (property == null) {
            throw new GameTestAssertException("the rig: " + state + " has no property " + name);
        }
        return withValue(state, property, value);
    }

    private static <T extends Comparable<T>> BlockState withValue(BlockState state, Property<T> property, String value) {
        T parsed = property.getValue(value).orElseThrow(
                () -> new GameTestAssertException("the rig: " + property.getName() + " cannot be " + value));
        return state.setValue(property, parsed);
    }

    /** A standing sign facing south, four short lines. */
    private static void sign(GameTestHelper helper, BlockPos at, String... lines) {
        helper.setBlock(at, Blocks.OAK_SIGN.defaultBlockState().setValue(StandingSignBlock.ROTATION, 0));
        if (helper.getBlockEntity(at) instanceof SignBlockEntity sign) {
            SignText text = new SignText();
            for (int line = 0; line < lines.length && line < 4; line++) {
                text = text.setMessage(line, Component.literal(lines[line]));
            }
            sign.setText(text, true);
            sign.setWaxed(true);
        }
    }
}
