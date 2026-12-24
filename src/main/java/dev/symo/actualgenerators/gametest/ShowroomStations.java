package dev.symo.actualgenerators.gametest;

import com.mojang.logging.LogUtils;
import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.generator.AnnihilationFurnaceBlockEntity;
import dev.symo.actualgenerators.generator.CorrosionCellBlockEntity;
import dev.symo.actualgenerators.generator.EnchantmentCombustorBlockEntity;
import dev.symo.actualgenerators.generator.GeothermalTapBlockEntity;
import dev.symo.actualgenerators.generator.HeatPockets;
import dev.symo.actualgenerators.generator.HydrostaticGeneratorBlockEntity;
import dev.symo.actualgenerators.generator.PhotovoreBlockEntity;
import dev.symo.actualgenerators.generator.SpawnerSiphonBlockEntity;
import dev.symo.actualgenerators.generator.TeslaArrayBlockEntity;
import dev.symo.actualgenerators.generator.TeslaShape;
import dev.symo.actualgenerators.logistics.Distribution;
import dev.symo.actualgenerators.logistics.EnergyInjectorBlockEntity;
import dev.symo.actualgenerators.logistics.LinkNetworkManager;
import dev.symo.actualgenerators.logistics.LogicPadBlockEntity;
import dev.symo.actualgenerators.logistics.PadAction;
import dev.symo.actualgenerators.logistics.PadChannel;
import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.machine.IoMode;
import dev.symo.actualgenerators.machine.MachineBlock;
import dev.symo.actualgenerators.machine.MachineBlockEntity;
import dev.symo.actualgenerators.machine.MachineTier;
import dev.symo.actualgenerators.machine.RedstoneMode;
import dev.symo.actualgenerators.machine.RelativeSide;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.machine.multiblock.HatchBlock;
import dev.symo.actualgenerators.machine.multiblock.HatchBlockEntity;
import dev.symo.actualgenerators.machine.multiblock.HatchDirection;
import dev.symo.actualgenerators.machine.multiblock.HatchKind;
import dev.symo.actualgenerators.machine.multiblock.HatchSignal;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity;
import dev.symo.actualgenerators.processing.CrudeBlastFurnaceBlockEntity;
import dev.symo.actualgenerators.processing.ElectricBlastFurnaceBlockEntity;
import dev.symo.actualgenerators.processing.ResonanceCrusherBlockEntity;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.registry.ModOres;
import dev.symo.actualgenerators.storage.CrystalChargerBlockEntity;
import dev.symo.actualgenerators.storage.SurgeBankBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.gametest.framework.GameTestSequence;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.RedstoneLampBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * The showroom's first two stations ({@code bench/Showroom}; the plants are {@link ShowroomPlants}, the machines
 * that work an area {@link ShowroomWorld}, the stores {@link ShowroomStores}): a base where every other machine of the mod stands, fed and emptied by ONE pad network the way a player's base is, and the Geothermal Tap
 * on a heat pocket, its power on the same network. Built once; from then on nothing of ours
 * feeds, drains, primes or re-lays anything. Neither station declares {@code tick},
 * {@code begin} or {@code opened}, so the bench's upkeep has nothing to run on them
 * ({@link #assertNothingIsFedByCode}).
 *
 * <p>What a player would have to make or find is put down as a player would: the double chests
 * of supplies, the spawner, the glowstone, the water. Every multiblock wears a hatch of every
 * kind its controller takes, a redstone hatch on WORKING with a lamp behind it included; the
 * machines are bare, as they come off the crafting table.
 *
 * <p>The gate ({@link #prove}) builds both far from every test and watches them: each check
 * (formed with its hatches, a product in the chest, a generator drawn from, a lamp lit) is
 * passed the first tick it holds, and the test ends when all of them have.
 */
public final class ShowroomStations {
    public static final String BASE = "showroom_base";
    public static final String TAP = "showroom_tap";
    /** What the network is called in the Linking Tool's list. */
    public static final String NETWORK = "Showroom";

    private static final Logger LOGGER = LogUtils.getLogger();

    // The channels of the one network: energy on 0, and one item route each after that.
    static final int POWER = 0;
    static final int RAW_IRON = 1;
    static final int STEEL_CHARGE = 2;
    static final int COAL = 3;
    static final int ALUMINIUM_CHARGE = 4;
    static final int COPPER = 5;
    static final int BOOKS = 6;
    static final int CRYSTALS = 7;
    static final int COBBLE = 8;
    static final int PRODUCTS = 9;

    /** What a hatch pad keeps in its hatch of each item it receives: a stack. */
    static final int KEEP = 64;

    // ------------------------------------------------------------------ the base's plan
    // Relative to its origin: y 1 is the top layer of the ground, y 2 the first air. Every
    // controller looks north, out of the front wall.

    private static final BlockPos CRUDE = new BlockPos(2, 2, 2);
    private static final BlockPos CRUDE_IN = CRUDE.offset(0, 1, 1);
    private static final BlockPos CRUDE_OUT = CRUDE.offset(2, 1, 1);
    private static final BlockPos CRUDE_SIGNAL = CRUDE.offset(1, 1, 2);
    private static final int CRUDE_HEIGHT = 4;

    private static final BlockPos ELECTRIC = new BlockPos(9, 2, 2);
    private static final int STOP = ElectricBlastFurnaceBlockEntity.MIN_STOP;

    private static final BlockPos ANNIHILATION = new BlockPos(16, 2, 2);
    private static final int ANNIHILATION_WIDTH = 3;

    private static final BlockPos TESLA_CENTRE = new BlockPos(27, 2, 6);
    private static final int TESLA_SIZE = TeslaShape.MIN_SIZE;

    /** The multiblocks' supply chests, a pad behind each. */
    private static final int SUPPLY_ROW = 8;
    private static final BlockPos STEEL_SUPPLY = new BlockPos(2, 2, SUPPLY_ROW);
    private static final BlockPos BAUXITE_SUPPLY = new BlockPos(9, 2, SUPPLY_ROW);
    private static final BlockPos COBBLE_SUPPLY = new BlockPos(14, 2, SUPPLY_ROW);
    private static final BlockPos MORE_COBBLE = new BlockPos(17, 2, SUPPLY_ROW);
    private static final BlockPos PRODUCT_CHEST = new BlockPos(20, 2, SUPPLY_ROW);

    /** The single-block machines, each with a pad on top and its supply chest north of it. */
    private static final int MACHINE_ROW = 16;
    private static final int MACHINE_SUPPLY_ROW = 13;
    private static final BlockPos IRON_CRUSHER = new BlockPos(2, 2, MACHINE_ROW);
    private static final BlockPos COAL_CRUSHER = new BlockPos(6, 2, MACHINE_ROW);
    private static final BlockPos CELL = new BlockPos(10, 2, MACHINE_ROW);
    private static final BlockPos COMBUSTOR = new BlockPos(14, 2, MACHINE_ROW);
    private static final BlockPos CHARGER = new BlockPos(18, 2, MACHINE_ROW);
    private static final BlockPos SIPHON = new BlockPos(22, 2, MACHINE_ROW);
    private static final BlockPos PHOTOVORE = new BlockPos(28, 2, MACHINE_ROW);
    private static final BlockPos DYNAMO = new BlockPos(33, 2, MACHINE_ROW);
    /** The bootstrap: a hydrostatic generator pays the injector until the network's power arrives through the bank. */
    private static final BlockPos HYDROSTATIC = new BlockPos(36, 2, MACHINE_ROW);
    private static final BlockPos INJECTOR = HYDROSTATIC.east();
    private static final BlockPos BANK = INJECTOR.east();
    private static final int WATER_ABOVE = 16;

    // ------------------------------------------------------------------ the tap's plan

    private static final BlockPos PLATE = new BlockPos(2, 2, 2);
    /**
     * Eleven by eleven (Symo's pick, 2026-12-11), 36,300 FE a tick at full depth. Set two in from
     * the chunk's corner the plate runs from four to fourteen in it, so eleven is the widest that
     * stays in the one pocket chunk; the room around it reaches into the next.
     */
    private static final int PLATE_SIZE = 11;

    private ShowroomStations() {
    }

    private static int annihilationHeight() {
        return ServerConfig.valueOr(ServerConfig.ANNIHILATION_MIN_HEIGHT, 7);
    }

    /** The corner of a tap station's room in a chunk: its plate then lies inside that one chunk. */
    public static BlockPos tapOrigin(ChunkPos chunk, int y) {
        return new BlockPos(chunk.getMinBlockX() + 2, y, chunk.getMinBlockZ() + 2);
    }

    /** Whether the world rolled a heat pocket under a chunk: a tap on one without makes nothing. */
    public static boolean hasPocket(ServerLevel level, ChunkPos chunk) {
        return HeatPockets.get(level).capacity(level, chunk) > 0;
    }

    // ------------------------------------------------------------------ the base

    /** Every machine but the tap, on one network, fed from chests and emptied into one. */
    public static final class Base extends BenchStations.Station {
        private final Watch watch = new Watch();
        private final List<PadFace> pads = new ArrayList<>();
        private final Map<String, BlockPos> lamps = new HashMap<>();
        private @Nullable UUID network;

        public Base() {
            super(BASE, "running");
        }

        @Override
        public Vec3i claim() {
            int tall = Math.max(Math.max(annihilationHeight(), WATER_ABOVE + 1), TeslaShape.layout(TESLA_SIZE).height()) + 3;
            return new Vec3i(BANK.getX() + 3, tall, MACHINE_ROW + 5);
        }

        /** The network everything stands on, or null before it is built. */
        public @Nullable UUID network() {
            return network;
        }

        /** The slots of the chest every product goes into, or null while it is not there. */
        @Nullable IItemHandler products() {
            return helper().getLevel().getCapability(Capabilities.ItemHandler.BLOCK, helper().absolutePos(PRODUCT_CHEST), null);
        }

        /** Where a player gets the whole base in view: north of it, a little up. */
        public BlockPos viewpoint() {
            return new BlockPos(claim().getX() / 2, 8, -8);
        }

        @Override
        void raise(GameTestHelper helper) {
            ServerLevel level = helper.getLevel();
            watch.start(level.getGameTime());
            LinkNetworkManager manager = LogicPadTests.manager(helper);
            network = manager.create(NETWORK, level.dimension());
            manager.setChannelKind(network, POWER, TransferKind.ENERGY, true);
            for (int channel = RAW_IRON; channel <= PRODUCTS; channel++) {
                manager.setChannelKind(network, channel, TransferKind.ITEM, true);
            }
            manager.setChannelKind(network, ShowroomPlants.BRINE, TransferKind.FLUID, true);

            crudeBlastFurnace(helper);
            electricBlastFurnace(helper);
            annihilationFurnace(helper);
            teslaArray(helper);
            supplies(helper);
            machines(helper);
            bootstrap(helper);
            manager.wake(network);
        }

        private void crudeBlastFurnace(GameTestHelper helper) {
            MultiblockRigs.buildBox(helper, CRUDE, ModBlocks.CRUDE_BLAST_FURNACE.get(), ModBlocks.REFRACTORY_BRICKS.get(),
                    3, CRUDE_HEIGHT, 3, pos -> true);
            helper.setBlock(CRUDE_IN, ModBlocks.ITEM_INPUT_HATCH.get());
            helper.setBlock(CRUDE_OUT, ModBlocks.ITEM_OUTPUT_HATCH.get());
            lamps.put("Crude Blast Furnace", signal(helper, CRUDE_SIGNAL, CRUDE_SIGNAL.south()));
            take(pad(helper, CRUDE_IN.west(), Direction.EAST, false), STEEL_CHARGE, TransferKind.ITEM, KEEP);
            send(pad(helper, CRUDE_OUT.east(), Direction.WEST, false), PRODUCTS, TransferKind.ITEM);
        }

        private void electricBlastFurnace(GameTestHelper helper) {
            BlockPos inlet = MultiblockRigs.furnaceInlet(ELECTRIC, STOP);
            BlockPos outlet = MultiblockRigs.furnaceOutlet(ELECTRIC, STOP);
            BlockPos power = MultiblockRigs.furnacePower(ELECTRIC, STOP);
            int side = ElectricBlastFurnaceBlockEntity.side(STOP);
            BlockPos roof = ELECTRIC.offset(side / 2, ElectricBlastFurnaceBlockEntity.tall(STOP) - 1, side / 2);
            MultiblockRigs.buildElectricFurnace(helper, ELECTRIC, STOP, ModBlocks.CONSTANTAN_HEATING_COIL.get(), pos -> true);
            helper.setBlock(inlet, ModBlocks.ITEM_INPUT_HATCH.get());
            helper.setBlock(outlet, ModBlocks.ITEM_OUTPUT_HATCH.get());
            helper.setBlock(power, ModBlocks.ENERGY_INPUT_HATCH.get());
            lamps.put("Electric Blast Furnace", signal(helper, roof, roof.above()));
            take(pad(helper, inlet.west(), Direction.EAST, false), ALUMINIUM_CHARGE, TransferKind.ITEM, KEEP);
            send(pad(helper, outlet.east(), Direction.WEST, false), PRODUCTS, TransferKind.ITEM);
            take(pad(helper, power.south(), Direction.NORTH, true), POWER, TransferKind.ENERGY, 0);
        }

        private void annihilationFurnace(GameTestHelper helper) {
            int height = annihilationHeight();
            int middle = height / 2;
            BlockPos inlet = ANNIHILATION.offset(0, middle, 1);
            BlockPos outlet = ANNIHILATION.offset(ANNIHILATION_WIDTH - 1, middle, 1);
            BlockPos signal = ANNIHILATION.offset(1, middle, ANNIHILATION_WIDTH - 1);
            MultiblockRigs.buildBox(helper, ANNIHILATION, ModBlocks.ANNIHILATION_FURNACE.get(),
                    ANNIHILATION_WIDTH, height, ANNIHILATION_WIDTH, pos -> true);
            helper.setBlock(ANNIHILATION.offset(1, 1, 1), ModBlocks.CORIUM.get());
            helper.setBlock(inlet, ModBlocks.ITEM_INPUT_HATCH.get());
            helper.setBlock(outlet, ModBlocks.ENERGY_OUTPUT_HATCH.get());
            lamps.put("Annihilation Furnace", signal(helper, signal, signal.south()));
            take(pad(helper, inlet.west(), Direction.EAST, false), COBBLE, TransferKind.ITEM, KEEP);
            send(pad(helper, outlet.east(), Direction.WEST, true), POWER, TransferKind.ENERGY);
        }

        private void teslaArray(GameTestHelper helper) {
            TeslaShape.Layout layout = TeslaShape.layout(TESLA_SIZE);
            BlockPos power = TESLA_CENTRE.east(edge(layout, 1, 0));
            BlockPos water = TESLA_CENTRE.west(edge(layout, -1, 0));
            BlockPos signal = TESLA_CENTRE.south(edge(layout, 0, 1));
            Set<BlockPos> hatches = Set.of(power, water, signal);
            MultiblockRigs.buildArray(helper, TESLA_CENTRE, TESLA_SIZE, pos -> !hatches.contains(pos));
            helper.setBlock(power, ModBlocks.ENERGY_OUTPUT_HATCH.get());
            // The netherite grade: a seeding's water is more than the plain hatch holds. Poured in
            // once, as a player pours buckets; seeding is off until the player turns it on.
            helper.setBlock(water, ModBlocks.hatch(HatchKind.FLUID, HatchDirection.INPUT, MachineTier.NETHERITE).get());
            HatchBlockEntity tank = EnergyBalanceTests.at(helper, water, HatchBlockEntity.class);
            tank.tank().fill(new FluidStack(Fluids.WATER, tank.tank().getCapacity()), IFluidHandler.FluidAction.EXECUTE);
            lamps.put("Tesla Array", signal(helper, signal, signal.south()));
            send(pad(helper, power.east(), Direction.WEST, true), POWER, TransferKind.ENERGY);
        }

        /** The multiblocks' chests: what the furnaces burn and smelt, and the one that takes every product. */
        private void supplies(GameTestHelper helper) {
            IItemHandler steel = chest(helper, STEEL_SUPPLY);
            stock(steel, 0, 18, () -> new ItemStack(Items.COAL, 64));
            stock(steel, 18, 54, () -> new ItemStack(ModItems.CALCITE_BLEND.get(), 64));
            send(pad(helper, STEEL_SUPPLY.south(), Direction.NORTH, false), STEEL_CHARGE, TransferKind.ITEM);

            stock(chest(helper, BAUXITE_SUPPLY), 0, 54, () -> new ItemStack(ModOres.BAUXITE.raw().get(), 64));
            send(pad(helper, BAUXITE_SUPPLY.south(), Direction.NORTH, false), ALUMINIUM_CHARGE, TransferKind.ITEM);

            for (BlockPos cobble : List.of(COBBLE_SUPPLY, MORE_COBBLE)) {
                stock(chest(helper, cobble), 0, 54, () -> new ItemStack(Items.COBBLESTONE, 64));
                send(pad(helper, cobble.south(), Direction.NORTH, false), COBBLE, TransferKind.ITEM);
            }

            chest(helper, PRODUCT_CHEST);
            take(pad(helper, PRODUCT_CHEST.south(), Direction.NORTH, false), PRODUCTS, TransferKind.ITEM, 0);
        }

        private void machines(GameTestHelper helper) {
            machine(helper, IRON_CRUSHER, ModBlocks.RESONANCE_CRUSHER.get(), ResonanceCrusherBlockEntity.class);
            PadFace ironPad = onTop(helper, IRON_CRUSHER);
            take(ironPad, POWER, TransferKind.ENERGY, 0);
            take(ironPad, RAW_IRON, TransferKind.ITEM, 0);
            send(ironPad, STEEL_CHARGE, TransferKind.ITEM);
            supply(helper, IRON_CRUSHER, RAW_IRON, () -> new ItemStack(Items.RAW_IRON, 64));

            machine(helper, COAL_CRUSHER, ModBlocks.RESONANCE_CRUSHER.get(), ResonanceCrusherBlockEntity.class);
            PadFace coalPad = onTop(helper, COAL_CRUSHER);
            take(coalPad, POWER, TransferKind.ENERGY, 0);
            take(coalPad, COAL, TransferKind.ITEM, 0);
            send(coalPad, ALUMINIUM_CHARGE, TransferKind.ITEM);
            supply(helper, COAL_CRUSHER, COAL, () -> new ItemStack(Items.COAL, 64));

            machine(helper, CELL, ModBlocks.CORROSION_CELL.get(), CorrosionCellBlockEntity.class);
            PadFace cellPad = onTop(helper, CELL);
            send(cellPad, POWER, TransferKind.ENERGY);
            take(cellPad, COPPER, TransferKind.ITEM, 0);
            send(cellPad, PRODUCTS, TransferKind.ITEM);
            supply(helper, CELL, COPPER, () -> new ItemStack(Items.COPPER_BLOCK, 64));

            machine(helper, COMBUSTOR, ModBlocks.ENCHANTMENT_COMBUSTOR.get(), EnchantmentCombustorBlockEntity.class);
            PadFace combustorPad = onTop(helper, COMBUSTOR);
            send(combustorPad, POWER, TransferKind.ENERGY);
            take(combustorPad, BOOKS, TransferKind.ITEM, 0);
            send(combustorPad, PRODUCTS, TransferKind.ITEM);
            List<ResourceKey<Enchantment>> kinds = List.of(Enchantments.SHARPNESS, Enchantments.EFFICIENCY,
                    Enchantments.PROTECTION, Enchantments.UNBREAKING, Enchantments.FORTUNE, Enchantments.MENDING);
            List<Integer> levels = List.of(5, 5, 4, 3, 3, 1);
            int[] next = new int[1];
            supply(helper, COMBUSTOR, BOOKS, () -> {
                int at = next[0]++ % kinds.size();
                return EnergyBalanceTests.book(helper, kinds.get(at), levels.get(at));
            });

            machine(helper, CHARGER, ModBlocks.CRYSTAL_CHARGER.get(), CrystalChargerBlockEntity.class);
            PadFace chargerPad = onTop(helper, CHARGER);
            take(chargerPad, POWER, TransferKind.ENERGY, 0);
            take(chargerPad, CRYSTALS, TransferKind.ITEM, 0);
            send(chargerPad, PRODUCTS, TransferKind.ITEM);
            supply(helper, CHARGER, CRYSTALS, () -> new ItemStack(ModItems.LEAD_FLUX_CRYSTAL.get()));

            helper.setBlock(SIPHON.east(), Blocks.SPAWNER);
            machine(helper, SIPHON, ModBlocks.SPAWNER_SIPHON.get(), SpawnerSiphonBlockEntity.class);
            send(onTop(helper, SIPHON), POWER, TransferKind.ENERGY);

            // Its larder: everything within two blocks, no lower than its floor, but the pad on top.
            for (int x = -2; x <= 2; x++) {
                for (int y = 0; y <= 2; y++) {
                    for (int z = -2; z <= 2; z++) {
                        if ((x != 0 || z != 0) || y == 2) {
                            helper.setBlock(PHOTOVORE.offset(x, y, z), Blocks.GLOWSTONE);
                        }
                    }
                }
            }
            machine(helper, PHOTOVORE, ModBlocks.PHOTOVORE.get(), PhotovoreBlockEntity.class);
            send(onTop(helper, PHOTOVORE), POWER, TransferKind.ENERGY);

            machine(helper, DYNAMO, ModBlocks.IMPACT_DYNAMO.get(), MachineBlockEntity.class);
            send(pad(helper, DYNAMO.west(), Direction.EAST, false), POWER, TransferKind.ENERGY);
        }

        /**
         * A hydrostatic generator under a column of still water in a glass tube, beside the
         * Energy Injector it pays, and a Surge Bank on the network's power whose front pushes
         * into the injector: the network pays its own way once power flows.
         */
        private void bootstrap(GameTestHelper helper) {
            machine(helper, HYDROSTATIC, ModBlocks.HYDROSTATIC_GENERATOR.get(), HydrostaticGeneratorBlockEntity.class);
            for (int y = 1; y <= WATER_ABOVE; y++) {
                for (Direction side : Direction.Plane.HORIZONTAL) {
                    helper.setBlock(HYDROSTATIC.above(y).relative(side), Blocks.GLASS);
                }
            }
            for (int y = 1; y <= WATER_ABOVE; y++) {
                helper.setBlock(HYDROSTATIC.above(y), Blocks.WATER);
            }
            EnergyInjectorBlockEntity injector = machine(helper, INJECTOR, ModBlocks.ENERGY_INJECTOR.get(), EnergyInjectorBlockEntity.class);
            if (LogicPadTests.manager(helper).joinInjector(injector, network) == null) {
                throw new GameTestAssertException("the rig: the injector could not join " + network);
            }
            // The tap stands at the bottom of the world and the base at the top: the card, which
            // a player with a tap that far down would fit, is every dimension and every distance.
            injector.linkUpgrades().setStackInSlot(EnergyInjectorBlockEntity.SLOT_CARD, new ItemStack(ModItems.UNBOUND_LINK_CARD.get()));
            helper.setBlock(BANK, ModBlocks.SURGE_BANK.get().defaultBlockState().setValue(MachineBlock.FACING, Direction.WEST));
            take(onTop(helper, BANK, true), POWER, TransferKind.ENERGY, 0);
        }

        /** A pad on a machine's top face, which takes items both ways from it. */
        private PadFace onTop(GameTestHelper helper, BlockPos at) {
            return onTop(helper, at, false);
        }

        /** Takes the machine's place in the room: {@code GameTestHelper.relativePos} mirrors x and z (gametest-traps). */
        private PadFace onTop(GameTestHelper helper, BlockPos at, boolean diamond) {
            MachineBlockEntity machine = EnergyBalanceTests.at(helper, at, MachineBlockEntity.class);
            if (machine.itemsForSide(null) != null) {
                machine.sideConfig().set(TransferKind.ITEM, RelativeSide.TOP, IoMode.BOTH);
                machine.invalidateCapabilitiesOnSideChange();
            }
            return pad(helper, at.above(), Direction.DOWN, diamond);
        }

        /** A double chest of a machine's supply north of it, a pad behind it sending on the machine's channel. */
        private void supply(GameTestHelper helper, BlockPos machine, int channel, Supplier<ItemStack> stack) {
            BlockPos chest = new BlockPos(machine.getX(), machine.getY(), MACHINE_SUPPLY_ROW);
            stock(chest(helper, chest), 0, 54, stack);
            send(pad(helper, chest.south(), Direction.NORTH, false), channel, TransferKind.ITEM);
        }

        private PadFace pad(GameTestHelper helper, BlockPos at, Direction towards, boolean diamond) {
            PadFace face = ShowroomStations.pad(helper, at, towards, network, diamond);
            pads.add(face);
            return face;
        }

        private long arrayPeak;
        private long arrayHolds;
        private long arrayNow;
        private long bankRoomNow;
        private int bankHadRoom;

        @Override
        String report() {
            EnergyInjectorBlockEntity injector = EnergyBalanceTests.at(helper(), INJECTOR, EnergyInjectorBlockEntity.class);
            return watch.report() + "; the injector holds " + injector.energyStorage().stored()
                    + String.format(Locale.ROOT, "; the Tesla Array held at most %,d of its %,d FE on the %d ticks the Surge Bank"
                            + " had room for a second of what it makes, and holds %,d now with room for %,d in the bank",
                    arrayPeak, arrayHolds, bankHadRoom, arrayNow, bankRoomNow);
        }

        @Override
        @Nullable String fault() {
            GameTestHelper helper = helper();
            ServerLevel level = helper.getLevel();
            long now = level.getGameTime();

            CrudeBlastFurnaceBlockEntity crude = EnergyBalanceTests.at(helper, MultiblockRigs.controllerPos(CRUDE, 3),
                    CrudeBlastFurnaceBlockEntity.class);
            ElectricBlastFurnaceBlockEntity electric = EnergyBalanceTests.at(helper,
                    MultiblockRigs.controllerPos(ELECTRIC, ElectricBlastFurnaceBlockEntity.side(STOP)), ElectricBlastFurnaceBlockEntity.class);
            AnnihilationFurnaceBlockEntity annihilation = EnergyBalanceTests.at(helper,
                    MultiblockRigs.controllerPos(ANNIHILATION, ANNIHILATION_WIDTH), AnnihilationFurnaceBlockEntity.class);
            TeslaArrayBlockEntity tesla = EnergyBalanceTests.at(helper, MultiblockRigs.arrayPos(TESLA_CENTRE, TESLA_SIZE),
                    TeslaArrayBlockEntity.class);
            watch.stands("Crude Blast Furnace", crude, now);
            watch.stands("Electric Blast Furnace", electric, now);
            watch.stands("Annihilation Furnace", annihilation, now);
            watch.stands("Tesla Array", tesla, now);
            // Symo saw this array fill behind a pad that said 8.4 MFE/t (2026-12-18): first the
            // receiving pads' own Amount held every send to 20,480 FE, then, among the pack's
            // mods, the whole network slept after every pass that moved nothing. An array over
            // half full while the bank has room for a second of what it makes is that again.
            SurgeBankBlockEntity store = EnergyBalanceTests.at(helper, BANK, SurgeBankBlockEntity.class);
            arrayHolds = tesla.energyStorage().capacity();
            arrayNow = tesla.energyStorage().stored();
            bankRoomNow = store.energyStorage().capacity() - store.energyStorage().stored();
            if (bankRoomNow >= 20L * tesla.ratedEnergyPerTick()) {
                bankHadRoom++;
                arrayPeak = Math.max(arrayPeak, arrayNow);
            }
            if (arrayPeak * 2 > arrayHolds) {
                return String.format(Locale.ROOT, "the Tesla Array stood at %,d of its %,d FE while the Surge Bank had room"
                        + " for a second of what it makes: the array's pad does not carry what the array makes",
                        arrayPeak, arrayHolds);
            }
            lamps.forEach((name, lamp) -> watch.lit(name, helper, lamp, now));

            List<String> away = new ArrayList<>();
            for (PadFace pad : pads) {
                if (!pad.inReach()) {
                    away.add(String.format(Locale.ROOT, "the pad at %s is %.1f from the network's centre, its reach %d",
                            pad.hostPos().subtract(helper.absolutePos(BlockPos.ZERO)).toShortString(),
                            Math.sqrt(Vec3.atCenterOf(pad.hostPos()).distanceToSqr(pad.networkCenter())), pad.range()));
                }
            }
            watch.see("every pad of the base in reach", !pads.isEmpty() && away.isEmpty(), now, String.join(", ", away));

            IItemHandler products = products();
            for (Item product : List.of(ModItems.STEEL_INGOT.get(), ModOres.BAUXITE.ingot().get(), Items.EXPOSED_COPPER, Items.BOOK)) {
                watch.see(new ItemStack(product).getHoverName().getString() + " in the product chest",
                        products != null && holds(products, product), now);
            }
            watch.see("the Crystal Charger charging", EnergyBalanceTests.at(helper, CHARGER, CrystalChargerBlockEntity.class).isWorking(), now);
            watch.see("the Surge Bank holding power", EnergyBalanceTests.at(helper, BANK, SurgeBankBlockEntity.class).energyStorage().stored() > 0, now);

            watch.drawn("Annihilation Furnace", annihilation, now);
            watch.drawn("Tesla Array", tesla, now);
            watch.drawn("Corrosion Cell", EnergyBalanceTests.at(helper, CELL, MachineBlockEntity.class), now);
            watch.drawn("Enchantment Combustor", EnergyBalanceTests.at(helper, COMBUSTOR, MachineBlockEntity.class), now);
            watch.drawn("Spawner Siphon", EnergyBalanceTests.at(helper, SIPHON, MachineBlockEntity.class), now);
            watch.drawn("Photovore", EnergyBalanceTests.at(helper, PHOTOVORE, MachineBlockEntity.class), now);
            watch.drawn("Hydrostatic Generator", EnergyBalanceTests.at(helper, HYDROSTATIC, MachineBlockEntity.class), now);
            return watch.missing(now);
        }

        @Override
        void clear() {
            pads.clear();
            lamps.clear();
            UUID gone = network;
            network = null;
            if (gone != null) {
                LogicPadTests.manager(helper()).delete(gone, LogicPadTests.testPlayer(helper(), "showroom", 2));
            }
        }
    }

    // ------------------------------------------------------------------ the tap

    /**
     * The Geothermal Fissure Tap on a chunk's own heat pocket, its plate inside that chunk, the
     * Thermal Brine kept in its fluid output hatch and its power sent to the base's network through a
     * pad: the tap stands at the bottom of the world, the base at the top, and the Unbound Link Card
     * in the base's injector is what lets the two reach.
     */
    public static final class Tap extends BenchStations.Station {
        private final Base base;
        private final Watch watch = new Watch();
        private @Nullable PadFace pad;

        public Tap(Base base) {
            super(TAP, "running");
            this.base = base;
        }

        @Override
        public Vec3i claim() {
            return new Vec3i(PLATE_SIZE + 4, 5, PLATE_SIZE + 4);
        }

        private static BlockPos capCentre() {
            return MultiblockRigs.capCentre(PLATE, PLATE_SIZE, PLATE_SIZE);
        }

        /** Where a player stands to see it: on the plate's south edge, facing the tap. */
        public BlockPos viewpoint() {
            return capCentre().south(3);
        }

        @Override
        void raise(GameTestHelper helper) {
            UUID network = base.network();
            if (network == null) {
                throw new GameTestAssertException("the rig: the tap is built after the base, whose network it joins");
            }
            watch.start(helper.getLevel().getGameTime());
            BlockPos power = capCentre().east();
            BlockPos brine = capCentre().west();
            BlockPos signal = capCentre().south();
            Set<BlockPos> hatches = Set.of(power, brine, signal);
            MultiblockRigs.buildTap(helper, PLATE, PLATE_SIZE, PLATE_SIZE, pos -> !hatches.contains(pos));
            helper.setBlock(power, ModBlocks.ENERGY_OUTPUT_HATCH.get());
            helper.setBlock(brine, ModBlocks.FLUID_OUTPUT_HATCH.get());
            signal(helper, signal, signal.south());
            pad = ShowroomStations.pad(helper, power.east(), Direction.WEST, network, true);
            send(pad, POWER, TransferKind.ENERGY);
            // Its brine goes to the Growth Chamber among the plants.
            send(ShowroomStations.pad(helper, brine.west(), Direction.EAST, network, false), ShowroomPlants.BRINE, TransferKind.FLUID);
        }

        @Override
        String report() {
            return watch.report();
        }

        @Override
        @Nullable String fault() {
            GameTestHelper helper = helper();
            long now = helper.getLevel().getGameTime();
            GeothermalTapBlockEntity tap = EnergyBalanceTests.at(helper, MultiblockRigs.tapPos(PLATE, PLATE_SIZE, PLATE_SIZE),
                    GeothermalTapBlockEntity.class);
            watch.stands("Geothermal Tap", tap, now);
            watch.lit("Geothermal Tap", helper, capCentre().south(2), now);
            watch.see("the tap's pad in reach", pad != null && pad.inReach(), now);
            watch.see("Thermal Brine in the tap's hatch",
                    EnergyBalanceTests.at(helper, capCentre().west(), HatchBlockEntity.class).tank().getFluidAmount() > 0, now);
            watch.drawn("Geothermal Tap", tap, now);
            return watch.missing(now);
        }

        @Override
        void clear() {
            pad = null;
        }
    }

    // ------------------------------------------------------------------ building

    /** A pad on the network, with what a player would have fitted to it. */
    static PadFace pad(GameTestHelper helper, BlockPos at, Direction towards, @Nullable UUID network,
                                boolean diamond) {
        LogicPadTests.pad(helper, at, towards);
        PadFace face = EnergyBalanceTests.at(helper, at, LogicPadBlockEntity.class).face(towards);
        if (face == null) {
            throw new GameTestAssertException("the rig: no pad at " + at + " towards " + towards);
        }
        if (diamond) {
            face.upgradeHandler().setStackInSlot(PadFace.SLOT_TIER, new ItemStack(ModItems.DIAMOND_TIER_UPGRADE.get()));
        }
        if (network == null || LogicPadTests.manager(helper).join(face, network) == null) {
            throw new GameTestAssertException("the rig: the pad at " + at + " could not join " + network);
        }
        return face;
    }

    /** Sends on a channel; power is shared evenly among everything that takes it, each sender's own setting. */
    static void send(PadFace pad, int channel, TransferKind kind) {
        PadChannel link = pad.link(channel, kind);
        link.setRole(false, true);
        link.setRedstoneMode(PadAction.OUT, RedstoneMode.ALWAYS);
        if (kind == TransferKind.ENERGY) {
            link.setDistribution(Distribution.EVEN_SPLIT);
        }
    }

    /** Receives on a channel, keeping at most {@code keep} of each item in the block (none: no limit). */
    static void take(PadFace pad, int channel, TransferKind kind, int keep) {
        PadChannel link = pad.link(channel, kind);
        link.setRole(true, false);
        if (keep > 0) {
            link.setKeep(keep);
        }
    }

    static <T> T machine(GameTestHelper helper, BlockPos at, Block block, Class<T> type) {
        helper.setBlock(at, block);
        return EnergyBalanceTests.at(helper, at, type);
    }

    /** A redstone hatch reporting WORKING, and a lamp behind it; hands back the lamp. */
    static BlockPos signal(GameTestHelper helper, BlockPos hatch, BlockPos lamp) {
        helper.setBlock(hatch, ModBlocks.REDSTONE_HATCH.get());
        EnergyBalanceTests.at(helper, hatch, HatchBlockEntity.class).setMode(HatchSignal.WORKING);
        helper.setBlock(lamp, Blocks.REDSTONE_LAMP);
        return lamp;
    }

    /** A double chest facing north from {@code west} eastwards, its 54 slots. */
    static IItemHandler chest(GameTestHelper helper, BlockPos west) {
        BlockState left = Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH)
                .setValue(ChestBlock.TYPE, ChestType.LEFT);
        helper.setBlock(west, left);
        helper.setBlock(west.east(), left.setValue(ChestBlock.TYPE, ChestType.RIGHT));
        IItemHandler items = helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, helper.absolutePos(west), null);
        if (items == null || items.getSlots() != 54) {
            throw new GameTestAssertException("the rig: the chest at " + west + " is not a double chest: "
                    + (items == null ? "no inventory" : items.getSlots() + " slots"));
        }
        return items;
    }

    static void stock(IItemHandler chest, int from, int to, Supplier<ItemStack> stack) {
        for (int slot = from; slot < to; slot++) {
            ItemStack rest = chest.insertItem(slot, stack.get(), false);
            if (!rest.isEmpty()) {
                throw new GameTestAssertException("the rig: chest slot " + slot + " did not take " + rest);
            }
        }
    }

    static boolean holds(IItemHandler handler, Item item) {
        for (int slot = 0; slot < handler.getSlots(); slot++) {
            if (handler.getStackInSlot(slot).is(item)) {
                return true;
            }
        }
        return false;
    }

    /** How far the Tesla Array's floor reaches from its middle along one axis. */
    private static int edge(TeslaShape.Layout layout, int dx, int dz) {
        for (int step = layout.radius() + 1; step > 0; step--) {
            if (layout.isFloor(step * dx, step * dz)) {
                return step;
            }
        }
        throw new GameTestAssertException("the rig: the array's floor has no edge towards " + dx + ", " + dz);
    }

    /** What every kind of hatch a controller takes lacks in its standing structure, or null when it has them all. */
    static @Nullable String hatchesMissing(MultiblockControllerBlockEntity controller) {
        MultiblockControllerBlockEntity.Structure box = controller.structure();
        if (box == null || controller.getLevel() == null) {
            return "it is not formed";
        }
        Set<String> have = new HashSet<>();
        Set<BlockPos> hatches = new LinkedHashSet<>(box.hatches());
        hatches.addAll(box.redstoneHatches());
        for (BlockPos pos : hatches) {
            if (controller.getLevel().getBlockState(pos).getBlock() instanceof HatchBlock hatch) {
                have.add(hatch.kind() == HatchKind.REDSTONE ? "redstone" : hatch.kind() + " " + hatch.direction());
            }
        }
        List<String> missing = new ArrayList<>();
        for (HatchKind kind : HatchKind.values()) {
            for (HatchDirection direction : HatchDirection.values()) {
                if (!controller.acceptsHatch(kind, direction)) {
                    continue;
                }
                String name = kind == HatchKind.REDSTONE ? "redstone" : kind + " " + direction;
                if (!have.contains(name) && !missing.contains(name)) {
                    missing.add(name);
                }
            }
        }
        return missing.isEmpty() ? null : "no " + String.join(", ", missing).toLowerCase(Locale.ROOT) + " hatch";
    }

    // ------------------------------------------------------------------ watching

    /** Every check of a station, each with the first tick after the build it held on. */
    static final class Watch {
        private final List<String> checks = new ArrayList<>();
        private final Map<String, Long> seen = new HashMap<>();
        private final Map<String, String> why = new HashMap<>();
        private final Map<String, Long> stored = new HashMap<>();
        private long since;

        void start(long now) {
            since = now;
        }

        void see(String check, boolean holds, long now, String why) {
            if (!holds && !why.isEmpty()) {
                this.why.put(check, why);
            }
            see(check, holds, now);
        }

        void see(String check, boolean holds, long now) {
            if (!checks.contains(check)) {
                checks.add(check);
            }
            if (holds) {
                seen.putIfAbsent(check, now - since);
            }
        }

        void stands(String name, MultiblockControllerBlockEntity controller, long now) {
            String missing = hatchesMissing(controller);
            String check = name + " formed with a hatch of every kind it takes";
            if (missing != null) {
                why.put(check, missing);
            }
            see(check, missing == null, now);
        }

        void lit(String name, GameTestHelper helper, BlockPos lamp, long now) {
            BlockState state = helper.getBlockState(lamp);
            see(name + "'s lamp lit", state.hasProperty(RedstoneLampBlock.LIT) && state.getValue(RedstoneLampBlock.LIT), now);
        }

        /** Drawn from: its buffer held less than at the read before, so something took power out of it. */
        void drawn(String name, MachineBlockEntity machine, long now) {
            long held = machine.energyStorage().stored();
            Long before = stored.put(name, held);
            see(name + " drawn from", before != null && held < before, now);
        }

        @Nullable String missing(long now) {
            List<String> open = new ArrayList<>();
            for (String check : checks) {
                if (!seen.containsKey(check)) {
                    open.add(why.containsKey(check) ? check + " (" + why.get(check) + ")" : check);
                }
            }
            return open.isEmpty() ? null : "not yet seen " + (now - since) + " ticks after the build: " + String.join("; ", open);
        }

        String report() {
            List<String> lines = new ArrayList<>();
            for (String check : checks) {
                Long tick = seen.get(check);
                lines.add(check + (tick == null ? ": not seen" : ": tick " + tick));
            }
            return String.join("; ", lines);
        }
    }

    // ------------------------------------------------------------------ the gate

    /**
     * Builds the base far from every test and the tap on the first chunk east of it that has a
     * heat pocket, and waits until every check of both has held once. Nothing is fed: the test
     * only forces the chunks and looks. Whatever happens, both are taken down at the end.
     */
    static void prove(GameTestHelper real) {
        prove(real, BenchStations.all().size() * BenchStations.FAR_STEP, false);
    }

    /**
     * The same, at {@code x}, and with the mods area south of the base when {@code withMods}
     * ({@link ShowroomMods}, {@code -Pcompat} only): its rigs seen running, then the lever pulled
     * and both AE2 jobs asked for at the terminal, as a player does there first.
     */
    static void prove(GameTestHelper real, int x, boolean withMods) {
        ServerLevel level = real.getLevel();
        // The Tesla Array is rated under the sky it stands under; the check is that it is drawn from.
        level.setWeatherParameters(6_000, 0, false, false);
        Base base = new Base();
        Tap tap = new Tap(base);
        ShowroomPlants plants = new ShowroomPlants(base);
        ShowroomWorld world = new ShowroomWorld(base);
        ShowroomStores stores = new ShowroomStores(base);
        ShowroomMods mods = withMods ? new ShowroomMods(base) : null;
        int z = BenchStations.FAR_Z;
        ChunkPos pocket = null;
        BlockPos storesColumn = ShowroomStores.originBeside(new BlockPos(x, 0, z), base.claim());
        int firstX = (storesColumn.getX() + stores.claim().getX() + BenchStations.MARGIN * 2) >> 4;
        for (int step = 0; step < 16 && pocket == null; step++) {
            ChunkPos candidate = new ChunkPos(firstX + step, z >> 4);
            if (hasPocket(level, candidate)) {
                pocket = candidate;
            }
        }
        if (pocket == null) {
            real.fail("no chunk of the sixteen east of the base has a heat pocket; the seed rolled none");
            return;
        }
        BlockPos tapColumn = tapOrigin(pocket, 0);
        Set<ChunkPos> chunks = new LinkedHashSet<>(BenchStations.chunksOver(new BlockPos(x, 0, z), base.claim(), BenchStations.MARGIN));
        chunks.addAll(BenchStations.chunksOver(tapColumn, tap.claim(), BenchStations.MARGIN));
        chunks.addAll(BenchStations.chunksOver(ShowroomPlants.originBeside(new BlockPos(x, 0, z), base.claim()), plants.claim(),
                BenchStations.MARGIN));
        chunks.addAll(BenchStations.chunksOver(ShowroomWorld.originBeside(new BlockPos(x, 0, z)), world.claim(), BenchStations.MARGIN));
        chunks.addAll(BenchStations.chunksOver(storesColumn, stores.claim(), BenchStations.MARGIN));
        if (mods != null) {
            chunks.addAll(BenchStations.chunksOver(ShowroomMods.originBeside(new BlockPos(x, 0, z), base.claim()), mods.claim(),
                    BenchStations.MARGIN));
        }
        Runnable end = () -> {
            if (mods != null) {
                mods.remove();
            }
            stores.remove();
            world.remove();
            plants.remove();
            tap.remove();
            base.remove();
            chunks.forEach(chunk -> level.setChunkForced(chunk.x, chunk.z, false));
        };
        real.testInfo.addListener(new GameTestListener() {
            @Override
            public void testStructureLoaded(GameTestInfo test) {
            }

            @Override
            public void testPassed(GameTestInfo test, GameTestRunner runner) {
            }

            @Override
            public void testFailed(GameTestInfo test, GameTestRunner runner) {
                LOGGER.info("[showroom] at the failure: base: {}; tap: {}; plants: {}; world: {}; stores: {}{}", base.did(), tap.did(), plants.did(),
                        world.did(), stores.did(), mods == null ? "" : "; mods: " + mods.did());
                end.run();
            }

            @Override
            public void testAddedForRerun(GameTestInfo old, GameTestInfo next, GameTestRunner runner) {
            }
        });
        chunks.forEach(chunk -> level.setChunkForced(chunk.x, chunk.z, true));
        List<ChunkPos> all = List.copyOf(chunks);
        GameTestSequence sequence = real.startSequence()
                .thenWaitUntil(() -> {
                    ChunkPos waiting = BenchStations.notTicking(level, all);
                    if (waiting != null) {
                        throw new GameTestAssertException("showroom: chunk " + waiting + " at the far place is not ticking");
                    }
                })
                .thenExecute(() -> {
                    base.build(level, BenchStations.groundOrigin(level, x, z));
                    tap.build(level, BenchStations.groundOrigin(level, tapColumn.getX(), tapColumn.getZ()));
                    BlockPos baseOrigin = base.origin();
                    if (baseOrigin == null) {
                        throw new GameTestAssertException("showroom: the base stands nowhere");
                    }
                    plants.build(level, ShowroomPlants.originBeside(baseOrigin, base.claim()));
                    world.build(level, ShowroomWorld.originBeside(baseOrigin));
                    stores.build(level, ShowroomStores.originBeside(baseOrigin, base.claim()));
                    if (mods != null) {
                        mods.build(level, ShowroomMods.originBeside(baseOrigin, base.claim()));
                    }
                });
        if (mods != null) {
            sequence = sequence.thenIdle(5).thenWaitUntil(mods::assertThePadsSentFirst).thenExecute(mods::finish);
        }
        sequence = sequence.thenWaitUntil(() -> {
            String baseWrong = base.wrong();
            String tapWrong = tap.wrong();
            String plantsWrong = plants.wrong();
            String worldWrong = world.wrong();
            String storesWrong = stores.wrong();
            String modsWrong = mods == null ? null : mods.wrong();
            if (baseWrong != null || tapWrong != null || plantsWrong != null || worldWrong != null || storesWrong != null
                    || modsWrong != null) {
                throw new GameTestAssertException("showroom: base: " + (baseWrong == null ? "all seen" : baseWrong)
                        + " / tap: " + (tapWrong == null ? "all seen" : tapWrong)
                        + " / plants: " + (plantsWrong == null ? "all seen" : plantsWrong)
                        + " / world: " + (worldWrong == null ? "all seen" : worldWrong)
                        + " / stores: " + (storesWrong == null ? "all seen" : storesWrong)
                        + (mods == null ? "" : " / mods: " + (modsWrong == null ? "all seen" : modsWrong)));
            }
        });
        if (mods != null) {
            sequence = sequence
                    .thenExecute(mods::pullTheLever)
                    .thenWaitUntil(mods::assertFunnelled)
                    .thenExecute(mods::requestBothJobs)
                    .thenWaitUntil(mods::assertCalculated)
                    .thenExecute(mods::submitBothJobs)
                    .thenWaitUntil(mods::assertJobsDone)
                    .thenExecute(mods::assertJobsDelivered);
        }
        sequence.thenExecute(() -> {
                    LOGGER.info("[showroom] base: {}", base.did());
                    LOGGER.info("[showroom] tap: {}", tap.did());
                    LOGGER.info("[showroom] plants: {}", plants.did());
                    LOGGER.info("[showroom] world: {}", world.did());
                    LOGGER.info("[showroom] stores: {}", stores.did());
                    if (mods != null) {
                        LOGGER.info("[showroom] mods: {}", mods.did());
                    }
                    end.run();
                })
                .thenSucceed();
    }

    /**
     * Nothing of ours feeds the showroom: the bench's upkeep runs a station's {@code tick}, and
     * {@code begin} and {@code opened} are where a station primes and stocks; neither station
     * of the showroom may declare one.
     */
    static void assertNothingIsFedByCode() {
        for (Class<?> station : List.of(Base.class, Tap.class, ShowroomPlants.class, ShowroomWorld.class, ShowroomStores.class,
                ShowroomMods.class)) {
            for (Method method : station.getDeclaredMethods()) {
                if (List.of("tick", "begin", "opened").contains(method.getName())) {
                    throw new GameTestAssertException(station.getSimpleName() + " declares " + method.getName()
                            + ": a showroom station is built and then left to run as a player's base runs");
                }
            }
        }
    }
}
