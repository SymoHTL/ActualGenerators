package dev.symo.actualgenerators.gametest;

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
import dev.symo.actualgenerators.machine.UpgradeType;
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
import com.mojang.logging.LogUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.gametest.framework.GameTestSequence;
import net.minecraft.network.chat.Component;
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
import net.minecraft.world.level.block.StandingSignBlock;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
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
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;
import java.util.stream.Stream;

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
     * Eleven by eleven, 19,521 FE a tick at full depth. Set two in from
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

        @Override
        void raise(GameTestHelper helper) {
            ServerLevel level = helper.getLevel();
            watch.start(level.getGameTime());
            LinkNetworkManager manager = LogicPadTests.manager(helper);
            network = manager.create(NETWORK, level.dimension());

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
            take(pad(helper, CRUDE_IN.west(), Direction.EAST), STEEL_CHARGE, TransferKind.ITEM, KEEP);
            send(pad(helper, CRUDE_OUT.east(), Direction.WEST), PRODUCTS, TransferKind.ITEM);
        }

        private void electricBlastFurnace(GameTestHelper helper) {
            lamps.put("Electric Blast Furnace", smelter(helper, ELECTRIC, STOP));
            take(pad(helper, MultiblockRigs.furnaceInlet(ELECTRIC, STOP).west(), Direction.EAST), ALUMINIUM_CHARGE,
                    TransferKind.ITEM, KEEP);
            send(pad(helper, MultiblockRigs.furnaceOutlet(ELECTRIC, STOP).east(), Direction.WEST), PRODUCTS, TransferKind.ITEM);
            take(pad(helper, MultiblockRigs.furnacePower(ELECTRIC, STOP).south(), Direction.NORTH), POWER, TransferKind.ENERGY, 0);
        }

        private void annihilationFurnace(GameTestHelper helper) {
            int height = annihilationHeight();
            lamps.put("Annihilation Furnace", annihilation(helper, ANNIHILATION, ANNIHILATION_WIDTH, height));
            take(pad(helper, annihilationIn(ANNIHILATION, ANNIHILATION_WIDTH, height).west(), Direction.EAST), COBBLE,
                    TransferKind.ITEM, KEEP);
            send(pad(helper, annihilationOut(ANNIHILATION, ANNIHILATION_WIDTH, height).east(), Direction.WEST), POWER,
                    TransferKind.ENERGY);
        }

        private void teslaArray(GameTestHelper helper) {
            ArrayDoors doors = array(helper, TESLA_CENTRE, TESLA_SIZE);
            // Poured in once, as a player pours buckets; seeding is off until the player turns it on.
            HatchBlockEntity tank = EnergyBalanceTests.at(helper, doors.water(), HatchBlockEntity.class);
            tank.tank().fill(new FluidStack(Fluids.WATER, tank.tank().getCapacity()), IFluidHandler.FluidAction.EXECUTE);
            lamps.put("Tesla Array", doors.lamp());
            send(pad(helper, doors.power().east(), Direction.WEST), POWER, TransferKind.ENERGY);
        }

        /** The multiblocks' chests: what the furnaces burn and smelt, and the one that takes every product. */
        private void supplies(GameTestHelper helper) {
            IItemHandler steel = chest(helper, STEEL_SUPPLY);
            stock(steel, 0, 18, () -> new ItemStack(Items.COAL, 64));
            stock(steel, 18, 54, () -> new ItemStack(ModItems.CALCITE_BLEND.get(), 64));
            send(pad(helper, STEEL_SUPPLY.south(), Direction.NORTH), STEEL_CHARGE, TransferKind.ITEM);

            stock(chest(helper, BAUXITE_SUPPLY), 0, 54, () -> new ItemStack(ModOres.BAUXITE.raw().get(), 64));
            send(pad(helper, BAUXITE_SUPPLY.south(), Direction.NORTH), ALUMINIUM_CHARGE, TransferKind.ITEM);

            for (BlockPos cobble : List.of(COBBLE_SUPPLY, MORE_COBBLE)) {
                stock(chest(helper, cobble), 0, 54, () -> new ItemStack(Items.COBBLESTONE, 64));
                send(pad(helper, cobble.south(), Direction.NORTH), COBBLE, TransferKind.ITEM);
            }

            chest(helper, PRODUCT_CHEST);
            take(pad(helper, PRODUCT_CHEST.south(), Direction.NORTH), PRODUCTS, TransferKind.ITEM, 0);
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

            siphon(helper, SIPHON);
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
            send(pad(helper, DYNAMO.west(), Direction.EAST), POWER, TransferKind.ENERGY);
        }

        /**
         * A hydrostatic generator under a column of still water in a glass tube, beside the
         * Energy Injector it pays, and a Surge Bank on the network's power whose front pushes
         * into the injector: the network pays its own way once power flows.
         */
        private void bootstrap(GameTestHelper helper) {
            hydrostatic(helper, HYDROSTATIC);
            EnergyInjectorBlockEntity injector = machine(helper, INJECTOR, ModBlocks.ENERGY_INJECTOR.get(), EnergyInjectorBlockEntity.class);
            if (LogicPadTests.manager(helper).joinInjector(injector, network) == null) {
                throw new GameTestAssertException("the rig: the injector could not join " + network);
            }
            // The tap stands at the bottom of the world and the base at the top: the card, which
            // a player with a tap that far down would fit, is every dimension and every distance.
            injector.linkUpgrades().setStackInSlot(EnergyInjectorBlockEntity.SLOT_CARD, new ItemStack(ModItems.UNBOUND_LINK_CARD.get()));
            helper.setBlock(BANK, ModBlocks.SURGE_BANK.get().defaultBlockState().setValue(MachineBlock.FACING, Direction.WEST));
            take(onTop(helper, BANK), POWER, TransferKind.ENERGY, 0);
        }

        /** A pad on a machine's top face, which takes items both ways from it. Takes the machine's place in the room: {@code GameTestHelper.relativePos} mirrors x and z (gametest-traps). */
        private PadFace onTop(GameTestHelper helper, BlockPos at) {
            if (EnergyBalanceTests.at(helper, at, MachineBlockEntity.class).itemsForSide(null) != null) {
                openTop(helper, at, IoMode.BOTH);
            }
            return pad(helper, at.above(), Direction.DOWN);
        }

        /** A double chest of a machine's supply north of it, a pad behind it sending on the machine's channel. */
        private void supply(GameTestHelper helper, BlockPos machine, int channel, Supplier<ItemStack> stack) {
            BlockPos chest = new BlockPos(machine.getX(), machine.getY(), MACHINE_SUPPLY_ROW);
            stock(chest(helper, chest), 0, 54, stack);
            send(pad(helper, chest.south(), Direction.NORTH), channel, TransferKind.ITEM);
        }

        private PadFace pad(GameTestHelper helper, BlockPos at, Direction towards) {
            PadFace face = ShowroomStations.pad(helper, at, towards, network);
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
            // This array once filled up behind a pad that said 8.4 MFE/t: first the receiving
            // pads' own Amount held every send to 20,480 FE, then, among the pack's mods, the
            // whole network slept after every pass that moved nothing. An array over half full
            // while the bank has room for a second of what it makes is that again.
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

            String away = outOfReach(helper, pads);
            watch.see("every pad of the base in reach", !pads.isEmpty() && away.isEmpty(), now, away);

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
        @Override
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
            pad = ShowroomStations.pad(helper, power.east(), Direction.WEST, network);
            send(pad, POWER, TransferKind.ENERGY);
            // Its brine goes to the Growth Chamber among the plants.
            send(ShowroomStations.pad(helper, brine.west(), Direction.EAST, network), ShowroomPlants.BRINE, TransferKind.FLUID);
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

    /** Every pad of the showroom moves something every tick, so each has the netherite tier. */
    static void netherite(PadFace pad) {
        pad.upgradeHandler().setStackInSlot(PadFace.SLOT_TIER, new ItemStack(ModItems.NETHERITE_TIER_UPGRADE.get()));
    }

    /** A pad on the network, with what a player would have fitted to it. */
    static PadFace pad(GameTestHelper helper, BlockPos at, Direction towards, @Nullable UUID network) {
        LogicPadTests.pad(helper, at, towards);
        PadFace face = EnergyBalanceTests.at(helper, at, LogicPadBlockEntity.class).face(towards);
        if (face == null) {
            throw new GameTestAssertException("the rig: no pad at " + at + " towards " + towards);
        }
        netherite(face);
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

    /** A machine's top face set to let items through, so that a pad on it has something to move. */
    static void openTop(GameTestHelper helper, BlockPos at, IoMode mode) {
        MachineBlockEntity machine = EnergyBalanceTests.at(helper, at, MachineBlockEntity.class);
        machine.sideConfig().set(TransferKind.ITEM, RelativeSide.TOP, mode);
        machine.invalidateCapabilitiesOnSideChange();
    }

    /** So many upgrades of a kind in a machine. */
    static void upgrade(GameTestHelper helper, BlockPos at, UpgradeType type, int count) {
        Item upgrade = switch (type) {
            case SPEED -> ModItems.SPEED_UPGRADE.get();
            case OVERCLOCK -> ModItems.OVERCLOCK_UPGRADE.get();
            case ENERGY -> ModItems.ENERGY_UPGRADE.get();
            case STACK -> ModItems.STACK_UPGRADE.get();
        };
        EnergyBalanceTests.at(helper, at, MachineBlockEntity.class).upgradeInventory()
                .insertItem(type.ordinal(), new ItemStack(upgrade, count), false);
    }

    /** A Hydrostatic Generator under a column of still water in a glass tube. */
    static void hydrostatic(GameTestHelper helper, BlockPos at) {
        machine(helper, at, ModBlocks.HYDROSTATIC_GENERATOR.get(), HydrostaticGeneratorBlockEntity.class);
        for (int y = 1; y <= WATER_ABOVE; y++) {
            for (Direction side : Direction.Plane.HORIZONTAL) {
                helper.setBlock(at.above(y).relative(side), Blocks.GLASS);
            }
        }
        for (int y = 1; y <= WATER_ABOVE; y++) {
            helper.setBlock(at.above(y), Blocks.WATER);
        }
    }

    /** A Spawner Siphon with the spawner it holds shut east of it. */
    static void siphon(GameTestHelper helper, BlockPos at) {
        helper.setBlock(at.east(), Blocks.SPAWNER);
        machine(helper, at, ModBlocks.SPAWNER_SIPHON.get(), SpawnerSiphonBlockEntity.class);
    }

    /** An Electric Blast Furnace with a hatch of every kind it takes and a lamp on its roof; hands back the lamp. */
    static BlockPos smelter(GameTestHelper helper, BlockPos corner, int stop) {
        int side = ElectricBlastFurnaceBlockEntity.side(stop);
        BlockPos roof = corner.offset(side / 2, ElectricBlastFurnaceBlockEntity.tall(stop) - 1, side / 2);
        MultiblockRigs.buildElectricFurnace(helper, corner, stop, ModBlocks.CONSTANTAN_HEATING_COIL.get(), pos -> true);
        helper.setBlock(MultiblockRigs.furnaceInlet(corner, stop), ModBlocks.ITEM_INPUT_HATCH.get());
        helper.setBlock(MultiblockRigs.furnaceOutlet(corner, stop), ModBlocks.ITEM_OUTPUT_HATCH.get());
        helper.setBlock(MultiblockRigs.furnacePower(corner, stop), ModBlocks.ENERGY_INPUT_HATCH.get());
        return signal(helper, roof, roof.above());
    }

    /** An Annihilation Furnace with Corium on its whole floor, a hatch of every kind it takes and a lamp behind it; hands back the lamp. */
    static BlockPos annihilation(GameTestHelper helper, BlockPos corner, int width, int height) {
        MultiblockRigs.buildBox(helper, corner, ModBlocks.ANNIHILATION_FURNACE.get(), width, height, width, pos -> true);
        for (BlockPos at : BlockPos.betweenClosed(corner.offset(1, 1, 1), corner.offset(width - 2, 1, width - 2))) {
            helper.setBlock(at, ModBlocks.CORIUM.get());
        }
        helper.setBlock(annihilationIn(corner, width, height), ModBlocks.ITEM_INPUT_HATCH.get());
        helper.setBlock(annihilationOut(corner, width, height), ModBlocks.ENERGY_OUTPUT_HATCH.get());
        BlockPos signal = corner.offset(width / 2, height / 2, width - 1);
        return signal(helper, signal, signal.south());
    }

    /** Its item hatch, half way up the west wall. */
    static BlockPos annihilationIn(BlockPos corner, int width, int height) {
        return corner.offset(0, height / 2, width / 2);
    }

    /** Its energy hatch, half way up the east wall. */
    static BlockPos annihilationOut(BlockPos corner, int width, int height) {
        return corner.offset(width - 1, height / 2, width / 2);
    }

    /** Where a Tesla Array gives its power, takes its water, and shows that it works. */
    record ArrayDoors(BlockPos power, BlockPos water, BlockPos lamp) {
    }

    /** A Tesla Array with a hatch of every kind it takes; the water's is the netherite grade, since a storm takes more than the plain one holds. */
    static ArrayDoors array(GameTestHelper helper, BlockPos centre, int size) {
        TeslaShape.Layout layout = TeslaShape.layout(size);
        BlockPos power = centre.east(edge(layout, 1, 0));
        BlockPos water = centre.west(edge(layout, -1, 0));
        BlockPos signal = centre.south(edge(layout, 0, 1));
        Set<BlockPos> hatches = Set.of(power, water, signal);
        MultiblockRigs.buildArray(helper, centre, size, pos -> !hatches.contains(pos));
        helper.setBlock(power, ModBlocks.ENERGY_OUTPUT_HATCH.get());
        helper.setBlock(water, ModBlocks.hatch(HatchKind.FLUID, HatchDirection.INPUT, MachineTier.NETHERITE).get());
        return new ArrayDoors(power, water, signal(helper, signal, signal.south()));
    }

    /** A door: the block behind pushes into the pad, and the pad hands it to the channel's receivers. */
    static void door(PadFace pad, int channel, TransferKind kind) {
        PadChannel link = pad.link(channel, kind);
        link.setRole(false, false);
        link.setPush(true);
        if (kind == TransferKind.ENERGY) {
            link.setDistribution(Distribution.EVEN_SPLIT);
        }
    }

    /** A standing sign with four short lines, turned as its block state counts: 0 to be read from the south, 8 from the north. */
    static void sign(GameTestHelper helper, BlockPos at, int turned, String... lines) {
        sign(helper.getLevel(), helper.absolutePos(at), turned, lines);
    }

    /** The same at a place in the world, for the showroom's own ground. */
    public static void sign(ServerLevel level, BlockPos at, int turned, String... lines) {
        level.setBlockAndUpdate(at, Blocks.OAK_SIGN.defaultBlockState().setValue(StandingSignBlock.ROTATION, turned));
        if (level.getBlockEntity(at) instanceof SignBlockEntity sign) {
            SignText text = new SignText();
            for (int line = 0; line < lines.length && line < 4; line++) {
                text = text.setMessage(line, Component.literal(lines[line]));
            }
            sign.setText(text, true);
            sign.setWaxed(true);
        }
    }

    /** The pads that do not reach their network, each with how far it is; empty when all of them do. */
    static String outOfReach(GameTestHelper helper, List<PadFace> pads) {
        List<String> away = new ArrayList<>();
        for (PadFace pad : pads) {
            if (!pad.inReach()) {
                away.add(String.format(Locale.ROOT, "the pad at %s is %.1f from the network's centre, its reach %d",
                        pad.hostPos().subtract(helper.absolutePos(BlockPos.ZERO)).toShortString(),
                        Math.sqrt(Vec3.atCenterOf(pad.hostPos()).distanceToSqr(pad.networkCenter())), pad.range()));
            }
        }
        return String.join(", ", away);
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

        /** Whether a check has not held yet, for one that is dear to ask. */
        boolean waitsFor(String check) {
            return !seen.containsKey(check);
        }

        /** What the check of a multiblock's shape and hatches is called. */
        static String standing(String name) {
            return name + " formed with a hatch of every kind it takes";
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
            String check = standing(name);
            if (missing != null) {
                why.put(check, missing);
            }
            see(check, missing == null, now);
        }

        void lit(String name, GameTestHelper helper, BlockPos lamp, long now) {
            BlockState state = helper.getBlockState(lamp);
            see(name + "'s lamp lit", state.hasProperty(RedstoneLampBlock.LIT) && state.getValue(RedstoneLampBlock.LIT), now);
        }

        /**
         * Drawn from: its buffer holds less than at the look before, or no more although the machine makes power this
         * tick. A pad that takes every tick all a generator makes leaves the same number at every look.
         */
        void drawn(String name, MachineBlockEntity machine, long now) {
            long held = machine.energyStorage().stored();
            Long before = stored.put(name, held);
            see(name + " drawn from", before != null && (held < before || held == before && machine.displayedEnergyRate() > 0), now);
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
     * One site of the showroom on the ground round the base: what {@code /showroom go} calls it, what
     * the log calls it, the station, where its corner goes from the base's, which way a player looks
     * who goes there, what the news say of it (nothing for a hall: one line speaks for the Factory),
     * and whether it stands only among the pack's mods.
     */
    public record Site(String place, String name, BenchStations.Station station, UnaryOperator<BlockPos> beside, float yaw,
                       @Nullable String news, boolean amongMods) {
        static Site hall(ShowroomFactory.Hall hall) {
            return new Site(hall.place(), "the Factory's " + hall.place() + " hall", hall,
                    base -> hall.originIn(ShowroomFactory.originBeside(base)), 0, null, hall.amongMods());
        }
    }

    /** Every site beside the base and the tap, in the order they are built. The gate and the showroom both walk this list. */
    public static List<Site> sites(Base base, ShowroomFactory factory) {
        Vec3i size = base.claim();
        List<Site> sites = new ArrayList<>(List.of(
                new Site("plants", "the plants", new ShowroomPlants(base), at -> ShowroomPlants.originBeside(at, size), 180,
                        "the five plants stand south-east of the base, the Growth Chamber, the Drilling Rig and the Particle"
                                + " Collider among them", false),
                new Site("miner", "the chunk miner", new ShowroomMiner(), ShowroomMiner::originBeside, -90,
                        "east of the stores Block Shifters wait round a chunk; pull the lever and they dig it down to the bedrock", false),
                new Site("world", "the machines that work an area", new ShowroomWorld(base), ShowroomWorld::originBeside, 0,
                        "the Block Shifter, the Harvester and the Arc Pylon stand west of the base; the Pump is among the plants", false),
                new Site("generators", "the generators fed by the mod alone", new ShowroomGenerators(), ShowroomGenerators::originBeside, 0,
                        "south of them every generator that works on the world is fed by blocks of this mod alone; a sign at each says how", false),
                new Site("stores", "the stores", new ShowroomStores(base), at -> ShowroomStores.originBeside(at, size), 0,
                        "the Flux Vault, the Stratum Tank and the Depot stand east of the base", false),
                new Site("mods", "the other mods' rigs", new ShowroomMods(base), at -> ShowroomMods.originBeside(at, size), 180,
                        "the other mods' rigs stand south of the base, on its power and stock; a sign at each says what to look at",
                        true),
                new Site("extreme_farm", "the extreme farm", new ExtremeFarm(), ExtremeFarm::originBeside, 90,
                        "the extreme farm stands west of the base; pull the lever at the top of its stairs", true),
                new Site("extreme_crushers", "the extreme Crushers", new ExtremeCrushers(), ExtremeCrushers::originBeside, 0,
                        "a wall of Resonance Crushers stands west of the extreme farm; pull the lever beside it", false),
                new Site("extreme_mob_farm", "the extreme mob farm", new ExtremeMobFarm(), ExtremeMobFarm::originBeside, 0,
                        "the extreme mob farm stands west of the Crushers; pull its lever and the lamps in it go out", false),
                new Site("extreme_lake", "the extreme lake", new ExtremeLake(), ExtremeLake::originBeside, 0,
                        "a lake of lava stands west of the mob farm; pull its lever and one Pump drains it", false)));
        factory.halls().forEach(hall -> sites.add(Site.hall(hall)));
        return sites;
    }

    // ------------------------------------------------------------------ the power of every place

    /** Ticks the power of the showroom's places is counted over: more than the slowest of them, a Photovore that waits for its next torch, needs for one meal. */
    private static final int COUNTED = 500;
    private static final String BASE_NETWORK = "base, tap, plants, world, stores";
    private static final String FACTORY_NETWORK = "factory";

    /**
     * One book for everything on the base's network, one for the Factory and one for the generators on their own. What an extreme
     * build takes is counted where its lever is pulled ({@link ExtremeBuildTests}).
     */
    private static Map<String, PowerBook> books(ServerLevel level, Base base, Tap tap, List<Site> sites) {
        Map<String, List<BenchStations.Station>> places = new LinkedHashMap<>();
        places.put(BASE_NETWORK, new ArrayList<>(List.of(base, tap)));
        for (Site site : sites) {
            String on = switch (site.station()) {
                case ExtremeBuild own -> null;
                case ShowroomGenerators own -> own.name();
                case ShowroomFactory.Hall hall -> FACTORY_NETWORK;
                default -> BASE_NETWORK;
            };
            if (on != null) {
                places.computeIfAbsent(on, name -> new ArrayList<>()).add(site.station());
            }
        }
        Map<String, PowerBook> books = new LinkedHashMap<>();
        places.forEach((name, stations) -> books.put(name, new PowerBook(name, level, stations)));
        return books;
    }

    /** No Flux Vault of the showroom lives on what it was filled with: a generator or a creative source fills each. */
    private static void assertEveryVaultIsFed(ServerLevel level, Collection<BenchStations.Station> stations) {
        LinkNetworkManager networks = LinkNetworkManager.get(level.getServer());
        List<String> unfed = stations.stream().flatMap(station -> PowerBook.unfed(level, station, networks).stream()).toList();
        if (!unfed.isEmpty()) {
            throw new GameTestAssertException("Flux Vaults of the showroom that nothing fills, so they go empty: " + String.join(", ", unfed));
        }
    }

    /** A visitor reads a Block Shifter by its face: the area of each lies before it, or at least reaches there. */
    private static void assertTheShiftersFaceTheirWork(ServerLevel level, Collection<BenchStations.Station> stations) {
        List<String> wrong = stations.stream().flatMap(station -> PowerBook.turnedAway(level, station).stream()).toList();
        if (!wrong.isEmpty()) {
            throw new GameTestAssertException("Block Shifters of the showroom that turn their back on their area: " + String.join(", ", wrong));
        }
    }

    /**
     * The base and the Factory run for ever. On the base's network what nobody has to bring anything to (the sky, the water, the
     * spawner) makes more than every machine there spends but the two Crystal Chargers, which have a chest of crystals to fill and
     * are done then. In the Factory, which digs its own stone, all that is made is more than all that is spent. What the pads take
     * for carrying is in neither sum, so what lies in the stores may not fall either. What other mods' machines take is in no book
     * of ours, so with them it is the Factory's vault alone that says it.
     */
    private static void assertThePowerLasts(Map<String, PowerBook> books, boolean withMods) {
        if (withMods) {
            return;
        }
        Set<String> lasting = Stream.of(ModBlocks.TESLA_ARRAY, ModBlocks.HYDROSTATIC_GENERATOR, ModBlocks.SPAWNER_SIPHON)
                .map(block -> block.get().getName().getString()).collect(Collectors.toSet());
        Set<String> apart = Stream.of(ModBlocks.CRYSTAL_CHARGER, ModBlocks.PARTICLE_COLLIDER)
                .map(block -> block.get().getName().getString()).collect(Collectors.toSet());
        PowerBook onTheBase = books.get(BASE_NETWORK);
        assertEnough(BASE_NETWORK, onTheBase, onTheBase.made(lasting::contains), onTheBase.spent(name -> !apart.contains(name)));
        PowerBook inTheFactory = books.get(FACTORY_NETWORK);
        assertEnough(FACTORY_NETWORK, inTheFactory, inTheFactory.made(any -> true), inTheFactory.spent(any -> true));
    }

    private static void assertEnough(String place, PowerBook book, long made, long spent) {
        if (spent <= 0 || made < spent || book.lost() > 0) {
            throw new GameTestAssertException(String.format(Locale.ROOT,
                    "the power of %s does not last: %,d FE a tick are made there for ever, %,d are spent, and its stores hold %+,d FE after %d ticks",
                    place, made, spent, -book.lost(), COUNTED));
        }
    }

    /** On ground of their own: the extreme builds reach further west of the base than the next of the bench's stations stands. */
    private static final int FAR_Z = 180_000;

    /**
     * Builds the base far from every test and the tap on the first chunk east of it that has a
     * heat pocket, and waits until every check of both has held once. Nothing is fed: the test
     * only forces the chunks and looks. Whatever happens, both are taken down at the end. The chunk miner
     * needs ground to dig, which this flat world has none of: {@link ShowroomMinerProof} brings it some.
     */
    static void prove(GameTestHelper real) {
        prove(real, BenchStations.all().size() * BenchStations.FAR_STEP, false);
    }

    /**
     * The same, at {@code x}, and with the areas that need other mods when {@code withMods}
     * ({@link ShowroomMods} and the Factory's Workshop, {@code -Pcompat} only): their rigs seen
     * running, then the lever pulled and both AE2 jobs asked for at the terminal, as a player does
     * there first. The last thing in both runs is the lever of the Factory's Tesla Array.
     */
    static void prove(GameTestHelper real, int x, boolean withMods) {
        ServerLevel level = real.getLevel();
        // The Tesla Array is rated under the sky it stands under; the check is that it is drawn from.
        level.setWeatherParameters(6_000, 0, false, false);
        Base base = new Base();
        Tap tap = new Tap(base);
        ShowroomFactory factory = new ShowroomFactory();
        List<Site> sites = sites(base, factory).stream().filter(site -> (withMods || !site.amongMods()) && !site.station().digs()).toList();
        int z = FAR_Z;
        BlockPos baseColumn = new BlockPos(x, 0, z);
        ChunkPos pocket = null;
        int eastEdge = sites.stream().mapToInt(site -> site.beside().apply(baseColumn).getX() + site.station().claim().getX()).max()
                .orElseThrow();
        int firstX = (eastEdge + BenchStations.MARGIN * 2) >> 4;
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
        Set<ChunkPos> chunks = new LinkedHashSet<>(BenchStations.chunksOver(baseColumn, base.claim(), BenchStations.MARGIN));
        chunks.addAll(BenchStations.chunksOver(tapColumn, tap.claim(), BenchStations.MARGIN));
        sites.forEach(site -> chunks.addAll(BenchStations.chunksOver(site.beside().apply(baseColumn), site.station().claim(),
                BenchStations.MARGIN)));
        Map<String, BenchStations.Station> stations = new LinkedHashMap<>();
        stations.put("base", base);
        stations.put("tap", tap);
        sites.forEach(site -> stations.put(site.place(), site.station()));
        Runnable end = () -> {
            // The last built is the first taken down: the others stand on the networks the first ones made.
            List.copyOf(stations.values()).reversed().forEach(BenchStations.Station::remove);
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
                stations.forEach((name, station) -> LOGGER.info("[showroom] at the failure: {}: {}", name, station.did()));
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
                    long started = System.nanoTime();
                    base.build(level, BenchStations.groundOrigin(level, x, z));
                    tap.build(level, BenchStations.groundOrigin(level, tapColumn.getX(), tapColumn.getZ()));
                    BlockPos baseOrigin = base.origin();
                    if (baseOrigin == null) {
                        throw new GameTestAssertException("showroom: the base stands nowhere");
                    }
                    sites.forEach(site -> site.station().build(level, site.beside().apply(baseOrigin)));
                    LOGGER.info("[showroom] {} stations laid in {} ms", stations.size(), (System.nanoTime() - started) / 1_000_000);
                });
        ShowroomMods mods = sites.stream().map(Site::station).filter(ShowroomMods.class::isInstance).map(ShowroomMods.class::cast)
                .findFirst().orElse(null);
        // A store stands a tick after it is laid.
        sequence = sequence.thenIdle(5);
        if (mods != null) {
            sequence = sequence.thenWaitUntil(mods::assertThePadsSentFirst);
        }
        sequence = sequence.thenExecute(() -> sites.stream().map(Site::station).filter(BenchStations.Station::finishes)
                .forEach(BenchStations.Station::finish)).thenWaitUntil(() -> {
            List<String> wrong = new ArrayList<>();
            stations.forEach((name, station) -> {
                String missing = station.wrong();
                if (missing != null) {
                    wrong.add(name + ": " + missing);
                }
            });
            if (!wrong.isEmpty()) {
                throw new GameTestAssertException("showroom: " + String.join(" / ", wrong));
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
        Map<String, PowerBook> books = new LinkedHashMap<>();
        sequence.thenExecute(() -> {
                    assertEveryVaultIsFed(level, stations.values());
                    assertTheShiftersFaceTheirWork(level, stations.values());
                    books.putAll(books(level, base, tap, sites));
                })
                .thenExecuteFor(COUNTED, () -> books.values().forEach(PowerBook::count))
                .thenExecute(() -> {
                    books.values().forEach(PowerBook::row);
                    assertThePowerLasts(books, withMods);
                    sites.stream().map(Site::station).filter(ShowroomGenerators.class::isInstance).map(ShowroomGenerators.class::cast)
                            .forEach(station -> station.assertTheyGoOn(books.get(ShowroomGenerators.GENERATORS)));
                })
                .thenExecute(() -> factory.power().assertItKeepsUp())
                .thenExecute(() -> assertTheWindowsSayIt(level, all))
                .thenExecute(() -> factory.power().pullTheLever())
                .thenWaitUntil(() -> factory.power().assertTheArrayRuns())
                .thenExecute(() -> assertTheWindowsSayIt(level, all))
                .thenExecute(() -> {
                    stations.forEach((name, station) -> LOGGER.info("[showroom] {}: {}", name, station.did()));
                    end.run();
                })
                .thenSucceed();
    }

    /** Every machine here is at work, so its window has something to say: what the machine says. */
    private static void assertTheWindowsSayIt(ServerLevel level, List<ChunkPos> chunks) {
        List<String> wrong = WindowSays.wrong(level, chunks);
        LOGGER.info("[showroom] {} numbers of the windows were something", WindowSays.somethings());
        if (!wrong.isEmpty() || WindowSays.somethings() < 100) {
            throw new GameTestAssertException("showroom: windows that say something else than their machines, of "
                    + WindowSays.somethings() + " numbers that were something: " + wrong.stream().limit(6).toList());
        }
    }

    /**
     * Nothing of ours feeds the showroom: the bench's upkeep runs a station's {@code tick}, and
     * {@code begin} and {@code opened} are where a station primes and stocks; neither station
     * of the showroom may declare one, nor a class it is built on.
     */
    static void assertNothingIsFedByCode() {
        Base base = new Base();
        Set<Class<?>> kinds = new LinkedHashSet<>(List.of(Base.class, Tap.class));
        sites(base, new ShowroomFactory()).forEach(site -> {
            for (Class<?> kind = site.station().getClass(); kind != BenchStations.Station.class; kind = kind.getSuperclass()) {
                kinds.add(kind);
            }
        });
        for (Class<?> kind : kinds) {
            for (Method method : kind.getDeclaredMethods()) {
                if (List.of("tick", "begin", "opened").contains(method.getName())) {
                    throw new GameTestAssertException(kind.getSimpleName() + " declares " + method.getName()
                            + ": a showroom station is built and then left to run as a player's base runs");
                }
            }
        }
    }
}
