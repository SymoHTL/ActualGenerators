package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.generator.AnnihilationFurnaceBlockEntity;
import dev.symo.actualgenerators.generator.PhotovoreBlockEntity;
import dev.symo.actualgenerators.logistics.EnergyInjectorBlockEntity;
import dev.symo.actualgenerators.logistics.LinkNetworkManager;
import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.machine.IoMode;
import dev.symo.actualgenerators.machine.MachineBlock;
import dev.symo.actualgenerators.machine.MachineBlockEntity;
import dev.symo.actualgenerators.machine.RelativeSide;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.machine.multiblock.HatchKind;
import dev.symo.actualgenerators.machine.multiblock.HatchSignal;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.storage.CrateBlockEntity;
import dev.symo.actualgenerators.world.BlockShifterBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The showroom's station for the generators that work on the world, each fed and kept going by blocks of this mod alone, south of
 * the machines that work an area. On a network of their own they fill a Flux Vault, which starts empty and has room for days, so
 * none of them ever stops for a full buffer.
 *
 * <p>From the west: a Spawner Siphon beside its spawner; a Photovore and the Block Shifter that sets it a torch out of a Crate
 * whenever the last is eaten; a Corrosion Cell that takes copper out of a chest and lays it back a stage older, until every block
 * went through it three times; an Enchantment Combustor on a Crate of books; an Impact Dynamo under a Block Shifter that drops the
 * sand the pads bring up again. Behind them: a Block Shifter that digs the stone of a lava and water trough for an Annihilation
 * Furnace, the vault, and a Hydrostatic Generator, which starts the network. The Geothermal Tap stands at the bottom of the world
 * and has a sign here.
 */
public final class ShowroomGenerators extends BenchStations.Station {
    public static final String GENERATORS = "showroom_generators";

    public static final String NETWORK = "Showroom Generators";

    private static final int POWER = 0;
    private static final int STONE = 1;
    private static final int SAND = 2;
    private static final int RANGE = 3;

    // ------------------------------------------------------------------ the plan: x east, z south; y 1 is the ground

    private static final int FRONT = 4;
    private static final BlockPos SIPHON = new BlockPos(2, 2, FRONT);

    private static final BlockPos PHOTOVORE = new BlockPos(7, 2, FRONT);
    private static final BlockPos TORCH = PHOTOVORE.east();
    private static final BlockPos TORCH_SHIFTER = TORCH.east();
    private static final BlockPos TORCHES = TORCH_SHIFTER.above();
    private static final int TORCH_STOCK = 10_000;

    private static final BlockPos CELL = new BlockPos(13, 2, FRONT);
    private static final BlockPos COPPER = CELL.above();
    /** Stacks in a chest of 27 slots: the rest is room for the stages between. */
    private static final int COPPER_STACKS = 15;

    private static final BlockPos COMBUSTOR = new BlockPos(17, 2, FRONT);
    private static final BlockPos BOOKS = COMBUSTOR.above();
    private static final BlockPos STRIPPED = COMBUSTOR.south();
    private static final int BOOK_STOCK = 5_000;

    private static final BlockPos DYNAMO = new BlockPos(22, 2, FRONT);
    private static final int DROP = 24;
    private static final BlockPos DROPPED = DYNAMO.above(1 + DROP);
    private static final BlockPos DROP_SHIFTER = DROPPED.south();
    private static final int SAND_STOCK = 32;

    private static final int BACK = 12;
    // The trough, from the west: water, the hole it runs into, the stone, lava.
    private static final BlockPos STONE_AT = new BlockPos(4, 2, BACK);
    private static final int FURNACE_WIDTH = 3;
    private static final int FURNACE_HEIGHT = 7;
    private static final BlockPos FURNACE = new BlockPos(9, 2, BACK - 1);

    private static final int VAULT_SIZE = 5;
    private static final BlockPos VAULT = new BlockPos(15, 2, BACK - 1);
    /** Silver Flux Crystals, empty. */
    private static final int CRYSTALS = 2;
    private static final BlockPos INJECTOR = VAULT.offset(VAULT_SIZE, 0, VAULT_SIZE / 2);
    private static final BlockPos HYDROSTATIC = INJECTOR.east();

    private static final Vec3i SIZE = new Vec3i(27, DROPPED.getY() + 3, 18);
    /** From the base's corner: past the machines that work an area, which reach twenty-one south. */
    private static final int SOUTH = 23;
    private static final int WEST = 2;

    private final ShowroomStations.Watch watch = new ShowroomStations.Watch();
    private final List<PadFace> pads = new ArrayList<>();
    private final Map<String, BlockPos> generators = new LinkedHashMap<>();
    private @Nullable UUID network;
    /** What was eaten and what landed since it stands, counted where a look finds power made that the look before did not. */
    private int meals;
    private int landings;
    private boolean ate;
    private boolean hit;

    public ShowroomGenerators() {
        super(GENERATORS, "running");
    }

    public static BlockPos originBeside(BlockPos baseOrigin) {
        return baseOrigin.offset(-(SIZE.getX() + WEST), 0, SOUTH);
    }

    @Override
    public Vec3i claim() {
        return SIZE;
    }

    // ------------------------------------------------------------------ the build

    @Override
    void raise(GameTestHelper helper) {
        watch.start(helper.getLevel().getGameTime());
        LinkNetworkManager manager = LogicPadTests.manager(helper);
        UUID made = manager.create(NETWORK, helper.getLevel().dimension());
        network = made;
        manager.setChannelName(made, POWER, "Power");
        manager.setChannelName(made, STONE, "Cobblestone");
        manager.setChannelName(made, SAND, "Sand");
        vault(helper);
        ShowroomStations.hydrostatic(helper, HYDROSTATIC);
        gives("Hydrostatic Generator", HYDROSTATIC, Direction.SOUTH);
        ShowroomStations.siphon(helper, SIPHON);
        gives("Spawner Siphon", SIPHON, Direction.UP);
        photovore(helper);
        cell(helper);
        combustor(helper);
        dynamo(helper);
        furnace(helper);
        signs(helper);
        manager.wake(made);
    }

    /** What a generator makes goes out of it through a pad on one of its faces. */
    private PadFace gives(String name, BlockPos generator, Direction side) {
        PadFace pad = pad(generator, side);
        ShowroomStations.send(pad, POWER, TransferKind.ENERGY);
        generators.put(name, generator);
        return pad;
    }

    private PadFace pad(BlockPos on, Direction side) {
        PadFace pad = ShowroomStations.pad(helper(), on.relative(side), side.getOpposite(), network);
        pads.add(pad);
        return pad;
    }

    private void vault(GameTestHelper helper) {
        StoreRigs.Store store = store(helper);
        store.inside().forEach(at -> StoreRigs.rack(helper, at, CRYSTALS));
        ShowroomStores.fill(helper, store, HatchSignal.ENERGY);
        store.lay(HatchKind.ENERGY);
        store.hatch(store.floor()).setAuto(true);
        ShowroomStations.take(pad(store.crown(), Direction.UP), POWER, TransferKind.ENERGY, 0);
        EnergyInjectorBlockEntity injector = ShowroomStations.machine(helper, INJECTOR, ModBlocks.ENERGY_INJECTOR.get(), EnergyInjectorBlockEntity.class);
        injector.linkUpgrades().setStackInSlot(EnergyInjectorBlockEntity.SLOT_RANGE, new ItemStack(ModItems.LINK_RANGE_UPGRADE.get(), RANGE));
        if (LogicPadTests.manager(helper).joinInjector(injector, network) == null) {
            throw new GameTestAssertException("the rig: the generators' injector could not join " + network);
        }
    }

    private static StoreRigs.Store store(GameTestHelper helper) {
        return StoreRigs.vault(helper, VAULT, VAULT_SIZE);
    }

    private void photovore(GameTestHelper helper) {
        ShowroomStations.machine(helper, PHOTOVORE, ModBlocks.PHOTOVORE.get(), PhotovoreBlockEntity.class);
        gives("Photovore", PHOTOVORE, Direction.UP);
        StoreRigs.crate(helper, TORCHES, new ItemStack(Items.TORCH), TORCH_STOCK);
        BlockShifterBlockEntity shifter = placer(helper, TORCH_SHIFTER, Direction.WEST);
        // It takes the next torch out of the Crate on top of it by itself.
        shifter.sideConfig().setAuto(TransferKind.ITEM, false, true);
        shifter.invalidateCapabilitiesOnSideChange();
        ShowroomStations.take(pad(TORCH_SHIFTER, Direction.EAST), POWER, TransferKind.ENERGY, 0);
    }

    /** A Block Shifter that sets a block into the one place in front of it whenever that is free. */
    private static BlockShifterBlockEntity placer(GameTestHelper helper, BlockPos at, Direction front) {
        helper.setBlock(at, ModBlocks.BLOCK_SHIFTER.get().defaultBlockState().setValue(MachineBlock.FACING, front));
        BlockShifterBlockEntity shifter = EnergyBalanceTests.at(helper, at, BlockShifterBlockEntity.class);
        WorldMachineRigs.setMode(shifter, "place");
        return shifter;
    }

    /** Takes its copper out of the chest on top and lays it back there, a stage older: the chest gives every stage but the last again. */
    private void cell(GameTestHelper helper) {
        MachineBlockEntity cell = ShowroomStations.machine(helper, CELL, ModBlocks.CORROSION_CELL.get(), MachineBlockEntity.class);
        cell.sideConfig().set(TransferKind.ITEM, RelativeSide.TOP, IoMode.BOTH);
        cell.sideConfig().setAuto(TransferKind.ITEM, false, true);
        cell.sideConfig().setAuto(TransferKind.ITEM, true, true);
        cell.invalidateCapabilitiesOnSideChange();
        helper.setBlock(COPPER, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH));
        ShowroomStations.stock(chest(helper, COPPER), 0, COPPER_STACKS, () -> new ItemStack(Items.COPPER_BLOCK, 64));
        gives("Corrosion Cell", CELL, Direction.WEST);
    }

    private static IItemHandler chest(GameTestHelper helper, BlockPos at) {
        IItemHandler items = helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, helper.absolutePos(at), null);
        if (items == null) {
            throw new GameTestAssertException("the rig: nothing at " + at + " holds items");
        }
        return items;
    }

    private void combustor(GameTestHelper helper) {
        MachineBlockEntity combustor = ShowroomStations.machine(helper, COMBUSTOR, ModBlocks.ENCHANTMENT_COMBUSTOR.get(), MachineBlockEntity.class);
        combustor.sideConfig().set(TransferKind.ITEM, RelativeSide.BACK, IoMode.OUTPUT);
        combustor.sideConfig().setAuto(TransferKind.ITEM, false, true);
        combustor.sideConfig().setAuto(TransferKind.ITEM, true, true);
        combustor.invalidateCapabilitiesOnSideChange();
        StoreRigs.crate(helper, BOOKS, EnergyBalanceTests.book(helper, Enchantments.SHARPNESS, 5), BOOK_STOCK);
        helper.setBlock(STRIPPED, ModBlocks.CRATE.get());
        gives("Enchantment Combustor", COMBUSTOR, Direction.WEST);
    }

    /** A shaft of glass on the dynamo, at its top a Block Shifter on a pillar, and the pads that bring the fallen sand up to it. */
    private void dynamo(GameTestHelper helper) {
        MachineBlockEntity dynamo = ShowroomStations.machine(helper, DYNAMO, ModBlocks.IMPACT_DYNAMO.get(), MachineBlockEntity.class);
        dynamo.sideConfig().set(TransferKind.ITEM, RelativeSide.BACK, IoMode.OUTPUT);
        dynamo.invalidateCapabilitiesOnSideChange();
        ShowroomStations.send(gives("Impact Dynamo", DYNAMO, Direction.SOUTH), SAND, TransferKind.ITEM);
        for (BlockPos at = DYNAMO.above(); at.getY() <= DROPPED.getY(); at = at.above()) {
            helper.setBlock(at.north(), Blocks.GLASS);
            helper.setBlock(at.west(), Blocks.GLASS);
            helper.setBlock(at.east(), Blocks.GLASS);
            if (at.getY() < DROPPED.getY()) {
                helper.setBlock(at.south(), Blocks.STONE_BRICKS);
            }
        }
        BlockShifterBlockEntity shifter = placer(helper, DROP_SHIFTER, Direction.NORTH);
        PadFace up = pad(DROP_SHIFTER, Direction.UP);
        ShowroomStations.take(up, POWER, TransferKind.ENERGY, 0);
        ShowroomStations.take(up, SAND, TransferKind.ITEM, 0);
        ItemStack rest = ItemHandlerHelper.insertItem(shifter.itemsForSide(Direction.UP), new ItemStack(Items.SAND, SAND_STOCK), false);
        if (!rest.isEmpty()) {
            throw new GameTestAssertException("the rig: the Block Shifter over the shaft did not take " + rest);
        }
    }

    /** Lava that runs up to water turns to cobblestone, for ever; what the Block Shifter digs there goes to the furnace. */
    private void furnace(GameTestHelper helper) {
        BlockPos shifter = ShowroomWorld.trough(helper, STONE_AT);
        ShowroomStations.openTop(helper, shifter, IoMode.OUTPUT);
        PadFace digs = pad(shifter, Direction.UP);
        ShowroomStations.take(digs, POWER, TransferKind.ENERGY, 0);
        ShowroomStations.send(digs, STONE, TransferKind.ITEM);

        ShowroomStations.annihilation(helper, FURNACE, FURNACE_WIDTH, FURNACE_HEIGHT);
        ShowroomStations.take(pad(ShowroomStations.annihilationIn(FURNACE, FURNACE_WIDTH, FURNACE_HEIGHT), Direction.WEST), STONE, TransferKind.ITEM,
                ShowroomStations.KEEP);
        ShowroomStations.send(pad(ShowroomStations.annihilationOut(FURNACE, FURNACE_WIDTH, FURNACE_HEIGHT), Direction.EAST), POWER, TransferKind.ENERGY);
        generators.put("Annihilation Furnace", MultiblockRigs.controllerPos(FURNACE, FURNACE_WIDTH));
    }

    private static void signs(GameTestHelper helper) {
        int north = 8;
        int row = FRONT - 2;
        ShowroomStations.sign(helper, new BlockPos(SIPHON.getX(), 2, row), north, "Spawner Siphon:", "stand it next to", "a spawner, that", "is all");
        ShowroomStations.sign(helper, new BlockPos(TORCH.getX(), 2, row), north, "Photovore: the", "Block Shifter", "sets a torch,", "it eats it");
        ShowroomStations.sign(helper, new BlockPos(CELL.getX(), 2, row), north, "Corrosion Cell:", "the chest's", "copper rusts in", "three rounds");
        ShowroomStations.sign(helper, new BlockPos(COMBUSTOR.getX(), 2, row), north, "Combustor: burns", "these books. No", "machine makes", "new ones yet");
        ShowroomStations.sign(helper, new BlockPos(DYNAMO.getX(), 2, row), north, "Impact Dynamo:", "sand falls down,", "pads bring it", "up again");
        int back = BACK - 3;
        ShowroomStations.sign(helper, new BlockPos(STONE_AT.getX(), 2, back), north, "Lava and water", "make stone, the", "Block Shifter", "digs it up");
        ShowroomStations.sign(helper, new BlockPos(FURNACE.getX() + 1, 2, back), north, "Annihilation", "Furnace: burns", "that stone,", "without end");
        ShowroomStations.sign(helper, new BlockPos(VAULT.getX() + 2, 2, back), north, "Flux Vault:", "fills up with", "what all of", "them make");
        ShowroomStations.sign(helper, new BlockPos(HYDROSTATIC.getX(), 2, back), north, "Hydrostatic", "Generator: the", "water over it", "is enough");
        ShowroomStations.sign(helper, new BlockPos(SIZE.getX() - 2, 2, back), north, "Geothermal Tap:", "needs nothing,", "/showroom go", "tap");
    }

    // ------------------------------------------------------------------ what it shows

    @Override
    String report() {
        return watch.report() + "; " + meals + " torches eaten, " + landings + " blocks landed on the Impact Dynamo";
    }

    @Override
    @Nullable String fault() {
        GameTestHelper helper = helper();
        long now = helper.getLevel().getGameTime();
        watch.see("every pad of the generators in reach", !pads.isEmpty() && pads.stream().allMatch(PadFace::inReach), now,
                ShowroomStations.outOfReach(helper, pads));
        watch.stands("the generators' Annihilation Furnace", EnergyBalanceTests.at(helper, MultiblockRigs.controllerPos(FURNACE, FURNACE_WIDTH),
                AnnihilationFurnaceBlockEntity.class), now);
        watch.stands("the generators' Flux Vault", store(helper).vault(), now);
        generators.forEach((name, at) -> watch.drawn(name + " of the generators", machine(at), now));
        // Each of them goes round: what it was given at the start is used up by now, or gone through once.
        boolean eats = machine(PHOTOVORE).displayedEnergyRate() > 0;
        meals += eats && !ate ? 1 : 0;
        ate = eats;
        watch.see("a second torch for the Photovore", meals > 1, now, meals + " eaten");
        watch.see("copper of the Corrosion Cell back in its chest", ShowroomStations.holds(chest(helper, COPPER), Items.EXPOSED_COPPER), now);
        watch.see("a book without its enchantment behind the Combustor",
                EnergyBalanceTests.at(helper, STRIPPED, CrateBlockEntity.class).count() > 0, now);
        boolean hits = machine(DYNAMO).displayedEnergyRate() > 0;
        landings += hits && !hit ? 1 : 0;
        hit = hits;
        watch.see("every block of sand on the Impact Dynamo twice", landings > 2 * SAND_STOCK, now, landings + " landings");
        watch.see("power in the generators' Flux Vault", store(helper).vault().held() > 0, now);
        return watch.missing(now);
    }

    private MachineBlockEntity machine(BlockPos at) {
        return EnergyBalanceTests.at(helper(), at, MachineBlockEntity.class);
    }

    /** Over the ticks of a book every generator made power, and all of them together more than their Block Shifters spent. */
    void assertTheyGoOn(PowerBook book) {
        List<String> still = new ArrayList<>();
        for (BlockPos at : generators.values()) {
            String name = helper().getBlockState(at).getBlock().getName().getString();
            if (book.made(name::equals) <= 0) {
                still.add(name);
            }
        }
        if (!still.isEmpty()) {
            throw new GameTestAssertException("generators that our own blocks no longer keep going: " + String.join(", ", still));
        }
        long made = book.made(any -> true);
        long spent = book.spent(any -> true);
        if (made <= spent || book.lost() >= 0) {
            throw new GameTestAssertException("the generators make " + made + " FE a tick, what feeds them takes " + spent
                    + ", and their Flux Vault and injector gained " + -book.lost() + " FE");
        }
    }

    @Override
    void clear() {
        pads.clear();
        generators.clear();
        meals = 0;
        landings = 0;
        ate = false;
        hit = false;
        UUID gone = network;
        network = null;
        if (gone != null) {
            LogicPadTests.manager(helper()).delete(gone, LogicPadTests.testPlayer(helper(), "showroom", 2));
        }
    }
}
