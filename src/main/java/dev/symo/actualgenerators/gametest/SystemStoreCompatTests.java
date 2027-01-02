package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.gametest.ForeignInventories.Tanks;
import dev.symo.actualgenerators.logistics.FilterContents;
import dev.symo.actualgenerators.logistics.PadAction;
import dev.symo.actualgenerators.logistics.PadChannel;
import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.logistics.SystemStore;
import dev.symo.actualgenerators.machine.RedstoneMode;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.machine.multiblock.HatchKind;
import dev.symo.actualgenerators.storage.ShownForms;
import dev.symo.actualgenerators.storage.StorageRing;
import dev.symo.actualgenerators.storage.StoreAddOn;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestSequence;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.BlockCapability;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;

import static dev.symo.actualgenerators.gametest.CompatTests.call;
import static dev.symo.actualgenerators.gametest.CompatTests.held;
import static dev.symo.actualgenerators.gametest.CompatTests.inTheNetwork;
import static dev.symo.actualgenerators.gametest.CompatTests.intoTheNetwork;
import static dev.symo.actualgenerators.gametest.CompatTests.item;
import static dev.symo.actualgenerators.gametest.CompatTests.itemsOf;
import static dev.symo.actualgenerators.gametest.CompatTests.padOn;
import static dev.symo.actualgenerators.gametest.CompatTests.place;
import static dev.symo.actualgenerators.gametest.ForeignInventoryTests.behindAPad;
import static dev.symo.actualgenerators.gametest.ForeignInventoryTests.onTheFloor;
import static dev.symo.actualgenerators.gametest.ForeignInventoryTests.send;
import static dev.symo.actualgenerators.gametest.ForeignInventoryTests.topTier;
import static dev.symo.actualgenerators.gametest.LogicPadTests.ITEMS;
import static dev.symo.actualgenerators.gametest.LogicPadTests.NEAR;
import static dev.symo.actualgenerators.gametest.LogicPadTests.NEAR_PAD;
import static dev.symo.actualgenerators.gametest.LogicPadTests.SOURCE;
import static dev.symo.actualgenerators.gametest.LogicPadTests.SOURCE_PAD;
import static dev.symo.actualgenerators.gametest.LogicPadTests.count;
import static dev.symo.actualgenerators.gametest.LogicPadTests.face;
import static dev.symo.actualgenerators.gametest.SystemStoreTests.filter;
import static dev.symo.actualgenerators.gametest.SystemStoreTests.turn;

/**
 * {@link SystemStoreTests} with AE2 and Refined Storage themselves: a pad on an Interface of either puts into the network and
 * takes out of it. Registered by {@link CompatTests}, so it runs with {@code -Pcompat} only.
 */
@PrefixGameTestTemplate(false)
public final class SystemStoreCompatTests {
    private static final String PLATFORM = "platform";
    private static final String FIELD = "field";
    private static final BlockPos BEHIND = NEAR.north();
    private static final BlockPos BESIDE = NEAR.east();
    private static final BlockPos ABOVE = NEAR.above();
    /** Far enough from a provider at {@code SOURCE} that the two networks do not touch. */
    private static final BlockPos ELSEWHERE = new BlockPos(7, 3, 9);

    private SystemStoreCompatTests() {
    }

    /**
     * The system's own rules decide where things go, priority among them: of two drives the one of the higher
     * priority gets it all.
     */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 600)
    public static void aSendIntoAnAe2InterfaceGoesWhereAe2WantsIt(GameTestHelper helper) {
        fill(LogicPadTests.barrel(helper, SOURCE));
        LogicPadTests.pad(helper, SOURCE_PAD, Direction.NORTH);
        helper.startSequence()
                .thenExecute(() -> {
                    anAe2Network(helper, NEAR);
                    place(helper, ABOVE, "ae2:drive", Direction.SOUTH);
                    LogicPadTests.pad(helper, NEAR_PAD, Direction.NORTH);
                })
                .thenIdle(5)
                .thenExecute(() -> {
                    cell(helper, BESIDE, "ae2:item_storage_cell_1k");
                    cell(helper, ABOVE, "ae2:item_storage_cell_1k");
                    call("appeng.helpers.IPriorityHost", helper.getBlockEntity(ABOVE), "setPriority", 10);
                })
                .thenIdle(80)
                .thenExecute(() -> {
                    topTier(helper, SOURCE_PAD);
                    send(helper, TransferKind.ITEM);
                })
                .thenWaitUntil(() -> {
                    helper.assertValueEqual(held(helper, NEAR, Items.COBBLESTONE), 0L, "cobblestone in the interface's own slots, at any time");
                    helper.assertValueEqual(inTheNetwork(gridOf(helper, NEAR), Items.COBBLESTONE), 192L, "the barrel's cobblestone in the network");
                })
                .thenExecute(() -> itemsOf(helper, BESIDE).extractItem(0, 1, false))
                .thenIdle(10)
                .thenExecute(() -> {
                    helper.assertValueEqual(inTheNetwork(gridOf(helper, NEAR), Items.COBBLESTONE), 192L,
                            "what is left with the cell of the lower priority taken out");
                    helper.assertValueEqual(onTheFloor(helper, Items.COBBLESTONE), 0, "none of it on the floor");
                })
                .thenSucceed();
    }

    /**
     * What AE2's Storage Bus reads a Depot with counts each metal once, though the Depot gives it in several forms,
     * puts every form in and takes ingots out: the reader itself, at the Depot's front.
     */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = "arena")
    public static void whatAStorageBusReadsCountsAMetalInADepotOnce(GameTestHelper helper) {
        StoreRigs.Store rig = StoreRigs.depot(helper, new BlockPos(3, 1, 3), 5).with(StoreAddOn.COMPRESSION);
        StoreRigs.crate(helper, rig.inside(0, 0, 0), new ItemStack(Items.IRON_INGOT), 20);
        rig.lay(HatchKind.ITEM);
        String storage = "appeng.api.storage.MEStorage";
        helper.startSequence()
                .thenExecuteAfter(5, () -> {
                    Object bus = call("appeng.me.storage.ExternalStorageFacade", null, "of",
                            helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, helper.absolutePos(rig.controllerPos()), Direction.NORTH));
                    Object really = Enum.valueOf(CompatTests.foreign("appeng.api.config.Actionable").asSubclass(Enum.class), "MODULATE");
                    Object nobody = call("appeng.api.networking.security.IActionSource", null, "empty");
                    helper.assertValueEqual(call(storage, bus, "insert", key(Items.IRON_BLOCK), 2L, really, nobody), 2L, "blocks of iron it puts in");
                    helper.assertValueEqual(call(storage, bus, "insert", key(Items.IRON_NUGGET), 5L, really, nobody), 5L, "nuggets it puts in");
                    Object counted = call(storage, bus, "getAvailableStacks");
                    helper.assertValueEqual(call("appeng.api.stacks.KeyCounter", counted, "size"), 1, "kinds of thing it counts");
                    helper.assertValueEqual(call("appeng.api.stacks.KeyCounter", counted, "get", key(Items.IRON_INGOT)), 38L, "ingots it counts");
                    helper.assertValueEqual(call(storage, bus, "extract", key(Items.IRON_INGOT), 100L, really, nobody), 38L, "ingots it takes out");
                })
                .thenSucceed();
    }

    /** So many pieces that no slot can say it. */
    private static final long BEYOND_AN_INT = 2L * Integer.MAX_VALUE + 30;

    private static void fillBeyondAnInt(GameTestHelper helper, StoreRigs.Store rig) {
        for (int count : new int[]{Integer.MAX_VALUE, Integer.MAX_VALUE, 30}) {
            helper.assertValueEqual(rig.depot().stock().insert(new ItemStack(Items.COBBLESTONE), count, false), count, "the rig: cobblestone that went in");
        }
        helper.assertValueEqual(rig.depot().stock().insert(new ItemStack(Items.DIRT), 64, false), 64, "the rig: dirt that went in");
    }

    private static StoreRigs.Store aDepotWithRoomBeyondAnInt(GameTestHelper helper, BlockPos corner) {
        StoreRigs.Store rig = StoreRigs.depot(helper, corner, 5).with(StorageRing.EXOTIC_MATTER);
        rig.inside().forEach(pos -> StoreRigs.crate(helper, pos.immutable(), ItemStack.EMPTY, 0));
        return rig.lay(HatchKind.ITEM);
    }

    /** What an ME system is told of a Depot by the storage it asks a block for before its slots: the whole number, in, out and counted. */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = FIELD, timeoutTicks = 200)
    public static void anMeSystemIsToldTheWholeNumberInADepot(GameTestHelper helper) {
        StoreRigs.Store rig = aDepotWithRoomBeyondAnInt(helper, new BlockPos(3, 1, 3));
        String storage = "appeng.api.storage.MEStorage";
        helper.startSequence()
                .thenExecuteAfter(5, () -> {
                    fillBeyondAnInt(helper, rig);
                    Object store = ownStorageAt(helper, rig.controllerPos(), Direction.NORTH);
                    helper.assertTrue(store != null, "the front of a Depot has a storage of its own for an ME system");
                    Object counted = call(storage, store, "getAvailableStacks");
                    helper.assertValueEqual(call("appeng.api.stacks.KeyCounter", counted, "size"), 2, "kinds of thing it is told of");
                    helper.assertValueEqual(call("appeng.api.stacks.KeyCounter", counted, "get", key(Items.COBBLESTONE)), BEYOND_AN_INT, "cobblestone it is told of");
                    helper.assertValueEqual(call("appeng.api.stacks.KeyCounter", counted, "get", key(Items.DIRT)), 64L, "dirt it is told of");
                    Object really = CompatTests.ae2Enum("appeng.api.config.Actionable", "MODULATE");
                    helper.assertValueEqual(call(storage, store, "extract", key(Items.COBBLESTONE), BEYOND_AN_INT - 5, really, CompatTests.nobody()), BEYOND_AN_INT - 5,
                            "cobblestone it takes at once");
                    helper.assertValueEqual(call(storage, store, "insert", key(Items.COBBLESTONE), 100L, really, CompatTests.nobody()), 100L, "cobblestone it puts in");
                    helper.assertValueEqual(rig.depot().stock().held(new ItemStack(Items.COBBLESTONE)), 105L, "cobblestone in the Depot after both");
                })
                .thenSucceed();
    }

    @SuppressWarnings("unchecked")
    private static @Nullable Object ownStorageAt(GameTestHelper helper, BlockPos pos, Direction side) {
        var asked = (BlockCapability<Object, Direction>) CompatTests.ae2Field("appeng.api.AECapabilities", "ME_STORAGE");
        return helper.getLevel().getCapability(asked, helper.absolutePos(pos), side);
    }

    /** A Refined Storage network with an External Storage on the front of a Depot counts all that is in it, and what goes in on the other side too. */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = FIELD, timeoutTicks = 600)
    public static void aRefinedStorageNetworkCountsTheWholeNumberInADepot(GameTestHelper helper) {
        StoreRigs.Store rig = aDepotWithRoomBeyondAnInt(helper, new BlockPos(3, 1, 7));
        BlockPos face = rig.controllerPos().north(3);
        withAnExternalStorage(helper, rig)
                .thenExecute(() -> fillBeyondAnInt(helper, rig))
                .thenExecuteAfter(100, () -> LogicPadTests.pad(helper, face.above(), Direction.DOWN))
                .thenExecuteAfter(5, () -> {
                    SystemStore system = LogicPadTests.face(helper, face.above(), Direction.DOWN).targetSystem();
                    helper.assertTrue(system != null, "the rig: a storage system behind the pad on the interface");
                    helper.assertValueEqual(system.held(new ItemStack(Items.COBBLESTONE)), BEYOND_AN_INT, "cobblestone the network counts in the Depot");
                    helper.assertValueEqual(system.held(new ItemStack(Items.DIRT)), 64L, "dirt the network counts in the Depot");
                    helper.assertValueEqual(rig.depot().stock().insert(new ItemStack(Items.COBBLESTONE), 70, false), 70, "the rig: cobblestone that went in by another door");
                })
                .thenExecuteAfter(100, () -> helper.assertValueEqual(LogicPadTests.face(helper, face.above(), Direction.DOWN).targetSystem().held(new ItemStack(Items.COBBLESTONE)),
                        BEYOND_AN_INT + 70, "cobblestone the network counts once more went in by another door"))
                .thenSucceed();
    }

    /** A hundred ingots in a Depot with a Compression Add-on, and its iron shown in a form. */
    private static StoreRigs.Store aHundredIngots(GameTestHelper helper, BlockPos corner) {
        StoreRigs.Store rig = StoreRigs.depot(helper, corner, 5).with(StoreAddOn.COMPRESSION);
        StoreRigs.crate(helper, rig.inside(0, 0, 0), new ItemStack(Items.IRON_INGOT), 100);
        return rig.lay(HatchKind.ITEM);
    }

    private static void showAs(StoreRigs.Store rig, int form) {
        rig.depot().showAs(rig.depot().stock().holdingOf(new ItemStack(Items.IRON_INGOT)).family(), form);
    }

    /** What is to be counted of a hundred ingots that are shown as nuggets, ingots, blocks or all of them: nuggets, ingots, blocks. */
    private static final Map<Integer, List<Long>> OF_A_HUNDRED = Map.of(0, List.of(900L, 0L, 0L), 1, List.of(0L, 100L, 0L), 2, List.of(0L, 0L, 11L),
            ShownForms.ALL, List.of(0L, 1L, 11L));
    private static final List<Item> IRON = List.of(Items.IRON_NUGGET, Items.IRON_INGOT, Items.IRON_BLOCK);

    /**
     * An ME system sees a metal in the form that was chosen in the Depot's window, all of them as the digits of one number, and takes any form
     * out whichever it sees: of the storage it is given and of a Storage Bus that reads the slots.
     */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = FIELD, timeoutTicks = 200)
    public static void anMeSystemSeesTheFormThatWasChosen(GameTestHelper helper) {
        StoreRigs.Store rig = aHundredIngots(helper, new BlockPos(3, 1, 3));
        String storage = "appeng.api.storage.MEStorage";
        helper.startSequence().thenExecuteAfter(5, () -> {
            Object whole = ownStorageAt(helper, rig.controllerPos(), Direction.NORTH);
            Object bySlots = call("appeng.me.storage.ExternalStorageFacade", null, "of",
                    helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, helper.absolutePos(rig.controllerPos()), Direction.NORTH));
            Object simulate = CompatTests.ae2Enum("appeng.api.config.Actionable", "SIMULATE");
            OF_A_HUNDRED.forEach((form, wanted) -> {
                showAs(rig, form);
                for (Object store : new Object[]{whole, bySlots}) {
                    Object counted = call(storage, store, "getAvailableStacks");
                    helper.assertValueEqual(IRON.stream().map(item -> call("appeng.api.stacks.KeyCounter", counted, "get", key(item))).toList(), wanted,
                            "nuggets, ingots and blocks an ME system counts of iron shown as " + form);
                }
                helper.assertValueEqual(IRON.stream().map(item -> call(storage, whole, "extract", key(item), 5_000L, simulate, CompatTests.nobody())).toList(),
                        List.of(900L, 100L, 11L), "nuggets, ingots and blocks it can take of iron shown as " + form);
            });
        }).thenSucceed();
    }

    /**
     * A Refined Storage network counts the chosen form in the tick it was chosen, though an External Storage reads its block only now and then. Mutation:
     * {@code DepotBlockEntity} tells nobody.
     */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = FIELD, timeoutTicks = 600)
    public static void aRefinedStorageNetworkSeesTheChosenFormAtOnce(GameTestHelper helper) {
        StoreRigs.Store rig = aHundredIngots(helper, new BlockPos(3, 1, 7));
        BlockPos face = rig.controllerPos().north(3);
        withAnExternalStorage(helper, rig)
                .thenExecuteAfter(100, () -> LogicPadTests.pad(helper, face.above(), Direction.DOWN))
                .thenExecuteAfter(5, () -> OF_A_HUNDRED.forEach((form, wanted) -> {
                    showAs(rig, form);
                    SystemStore system = LogicPadTests.face(helper, face.above(), Direction.DOWN).targetSystem();
                    helper.assertTrue(system != null, "the rig: a storage system behind the pad on the interface");
                    helper.assertValueEqual(IRON.stream().map(item -> system.held(new ItemStack(item))).toList(), wanted,
                            "nuggets, ingots and blocks the network counts of iron shown as " + form);
                }))
                .thenSucceed();
    }

    /** An interface, a controller and an External Storage in a row before the front of a store. */
    private static GameTestSequence withAnExternalStorage(GameTestHelper helper, StoreRigs.Store rig) {
        BlockPos external = rig.controllerPos().north();
        return helper.startSequence()
                .thenExecuteAfter(5, () -> place(helper, external.north(2), "refinedstorage:interface", Direction.NORTH))
                .thenExecuteAfter(10, () -> place(helper, external.north(), "refinedstorage:creative_controller", Direction.SOUTH))
                .thenExecuteAfter(10, () -> {
                    place(helper, external, "refinedstorage:external_storage", Direction.SOUTH);
                    BlockState laid = helper.getBlockState(external);
                    EnumProperty<Direction> way = laid.getProperties().stream().filter(property -> property.getName().equals("direction")).map(property -> (EnumProperty<Direction>) property)
                            .findFirst().orElseThrow(() -> new GameTestAssertException("the rig: an External Storage looks somewhere"));
                    helper.setBlock(external, laid.setValue(way, Direction.SOUTH));
                });
    }

    private static Object key(Item item) {
        return call("appeng.api.stacks.AEItemKey", null, "of", new ItemStack(item));
    }

    /** The other half of "their rules": a cell partitioned for dirt takes the dirt and none of the cobblestone, though its drive comes first. */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 600)
    public static void aPartitionedAe2CellTakesOnlyWhatItIsSetTo(GameTestHelper helper) {
        Container barrel = LogicPadTests.barrel(helper, SOURCE);
        barrel.setItem(0, new ItemStack(Items.COBBLESTONE, 64));
        barrel.setItem(1, new ItemStack(Items.DIRT, 64));
        LogicPadTests.pad(helper, SOURCE_PAD, Direction.NORTH);
        helper.startSequence()
                .thenExecute(() -> {
                    anAe2Network(helper, NEAR);
                    place(helper, ABOVE, "ae2:drive", Direction.SOUTH);
                    LogicPadTests.pad(helper, NEAR_PAD, Direction.NORTH);
                })
                .thenIdle(5)
                .thenExecute(() -> {
                    cell(helper, BESIDE, "ae2:item_storage_cell_1k");
                    ItemStack forDirt = new ItemStack(item("ae2:item_storage_cell_1k"));
                    Object partition = call("appeng.api.storage.cells.ICellWorkbenchItem", forDirt.getItem(), "getConfigInventory", forDirt);
                    call("appeng.util.ConfigInventory", partition, "addFilter", Items.DIRT);
                    helper.assertTrue(itemsOf(helper, ABOVE).insertItem(0, forDirt, false).isEmpty(), "the rig: a cell goes into the drive");
                    call("appeng.helpers.IPriorityHost", helper.getBlockEntity(ABOVE), "setPriority", 10);
                })
                .thenIdle(80)
                .thenExecute(() -> {
                    topTier(helper, SOURCE_PAD);
                    send(helper, TransferKind.ITEM);
                })
                .thenWaitUntil(() -> {
                    helper.assertValueEqual(inTheNetwork(gridOf(helper, NEAR), Items.COBBLESTONE), 64L, "the barrel's cobblestone in the network");
                    helper.assertValueEqual(inTheNetwork(gridOf(helper, NEAR), Items.DIRT), 64L, "the barrel's dirt in the network");
                })
                .thenExecute(() -> itemsOf(helper, ABOVE).extractItem(0, 1, false))
                .thenIdle(10)
                .thenExecute(() -> {
                    helper.assertValueEqual(inTheNetwork(gridOf(helper, NEAR), Items.COBBLESTONE), 64L, "cobblestone left with the cell for dirt taken out");
                    helper.assertValueEqual(inTheNetwork(gridOf(helper, NEAR), Items.DIRT), 0L, "dirt left with the cell for dirt taken out");
                })
                .thenSucceed();
    }

    /** Only what the interface is set to stock comes out, and nothing else a filter names. */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 600)
    public static void anAe2InterfaceGivesWhatItStocksAndNothingElseOfItsNetwork(GameTestHelper helper) {
        LogicPadTests.barrel(helper, SOURCE);
        LogicPadTests.pad(helper, SOURCE_PAD, Direction.NORTH);
        helper.startSequence()
                .thenExecute(() -> {
                    anAe2Network(helper, NEAR);
                    LogicPadTests.pad(helper, NEAR_PAD, Direction.NORTH);
                })
                .thenIdle(5)
                .thenExecute(() -> cell(helper, BESIDE, "ae2:item_storage_cell_1k"))
                .thenIdle(80)
                .thenExecute(() -> {
                    Object grid = gridOf(helper, NEAR);
                    helper.assertValueEqual(intoTheNetwork(grid, Items.COBBLESTONE, 192), 192L, "the rig: cobblestone in the network");
                    helper.assertValueEqual(intoTheNetwork(grid, Items.DIAMOND, 5), 5L, "the rig: diamonds in the network");
                    topTier(helper, NEAR_PAD);
                    send(helper, TransferKind.ITEM);
                    turn(helper, TransferKind.ITEM);
                    filter(helper, NEAR_PAD, TransferKind.ITEM, FilterContents.Entry.ofItem(new ItemStack(Items.COBBLESTONE)),
                            FilterContents.Entry.ofItem(new ItemStack(Items.DIAMOND)));
                })
                .thenIdle(40)
                .thenExecute(() -> {
                    helper.assertValueEqual(count(helper, SOURCE, Items.COBBLESTONE) + count(helper, SOURCE, Items.DIAMOND), 0,
                            "what comes out of an interface that stocks nothing");
                    Object stocked = call("appeng.helpers.InterfaceLogicHost", helper.getBlockEntity(NEAR), "getConfig");
                    call("appeng.util.ConfigInventory", stocked, "setStack", 0,
                            call("appeng.api.stacks.GenericStack", null, "fromItemStack", new ItemStack(Items.COBBLESTONE, 64)));
                })
                .thenWaitUntil(() -> helper.assertTrue(count(helper, SOURCE, Items.COBBLESTONE) >= 5, "the cobblestone the interface stocks, one at a time"))
                .thenExecute(() -> {
                    helper.assertValueEqual(count(helper, SOURCE, Items.DIAMOND), 0, "the diamonds it does not stock");
                    helper.assertValueEqual(inTheNetwork(gridOf(helper, NEAR), Items.DIAMOND), 5L, "the diamonds in the network");
                    helper.assertValueEqual(onTheFloor(helper, Items.COBBLESTONE), 0, "none of it on the floor");
                })
                .thenSucceed();
    }

    /** A network that is full takes nothing, and nothing leaves the chest for it: neither lost nor lying in the interface. */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 600)
    public static void aSendIntoAFullAe2NetworkStaysWhereItIs(GameTestHelper helper) {
        fill(LogicPadTests.barrel(helper, SOURCE));
        LogicPadTests.pad(helper, SOURCE_PAD, Direction.NORTH);
        helper.startSequence()
                .thenExecute(() -> {
                    anAe2Network(helper, NEAR);
                    LogicPadTests.pad(helper, NEAR_PAD, Direction.NORTH);
                })
                .thenIdle(5)
                .thenExecute(() -> cell(helper, BESIDE, "ae2:item_storage_cell_1k"))
                .thenIdle(80)
                .thenExecute(() -> {
                    Object grid = gridOf(helper, NEAR);
                    long all = intoTheNetwork(grid, Items.COBBLESTONE, 1_000_000);
                    helper.assertTrue(all > 0 && intoTheNetwork(grid, Items.COBBLESTONE, 1) == 0, "the rig: a cell that is full, of " + all);
                    topTier(helper, SOURCE_PAD);
                    send(helper, TransferKind.ITEM);
                })
                .thenIdle(60)
                .thenExecute(() -> {
                    helper.assertValueEqual(count(helper, SOURCE, Items.COBBLESTONE), 192, "the cobblestone in the barrel");
                    helper.assertValueEqual(held(helper, NEAR, Items.COBBLESTONE), 0L, "cobblestone in the interface's own slots");
                    helper.assertValueEqual(onTheFloor(helper, Items.COBBLESTONE), 0, "cobblestone on the floor");
                })
                .thenSucceed();
    }

    /** The flat Interface on a cable is one like the block. */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 600)
    public static void theFlatInterfaceOnACableIsAWayIntoTheNetworkToo(GameTestHelper helper) {
        fill(LogicPadTests.barrel(helper, SOURCE));
        LogicPadTests.pad(helper, SOURCE_PAD, Direction.NORTH);
        helper.startSequence()
                .thenExecute(() -> {
                    anAe2Network(helper, NEAR);
                    helper.setBlock(NEAR, Blocks.AIR);
                    helper.setBlock(NEAR.below(), Blocks.STONE);
                    ServerPlayer player = CompatTests.aPlayerWhoCanBeToldThings(helper);
                    CompatTests.click(helper, player, new ItemStack(item("ae2:fluix_glass_cable")), NEAR.below(), Direction.UP, true);
                    CompatTests.assertStands(helper, NEAR, CompatTests.block("ae2:cable_bus"));
                    CompatTests.click(helper, player, new ItemStack(item("ae2:cable_interface")), NEAR, Direction.SOUTH, true);
                    LogicPadTests.pad(helper, NEAR_PAD, Direction.NORTH);
                })
                .thenIdle(5)
                .thenExecute(() -> cell(helper, BESIDE, "ae2:item_storage_cell_1k"))
                .thenIdle(80)
                .thenExecute(() -> {
                    topTier(helper, SOURCE_PAD);
                    send(helper, TransferKind.ITEM);
                })
                .thenWaitUntil(() -> {
                    helper.assertValueEqual(held(helper, NEAR, Items.COBBLESTONE), 0L, "cobblestone in the interface's own slots, at any time");
                    helper.assertValueEqual(inTheNetwork(gridOf(helper, BESIDE), Items.COBBLESTONE), 192L, "the barrel's cobblestone in the network");
                })
                .thenSucceed();
    }

    /** A fluid goes in, and stays: a filter that names it takes nothing out of the network. With AE2. */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 900)
    public static void aFluidGoesIntoAnAe2NetworkAndStaysThere(GameTestHelper helper) {
        aFluidStaysThere(helper, () -> {
            anAe2Network(helper, NEAR);
            helper.runAfterDelay(5, () -> cell(helper, BESIDE, "ae2:fluid_storage_cell_1k"));
        });
    }

    /** And with Refined Storage. */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 900)
    public static void aFluidGoesIntoARefinedStorageNetworkAndStaysThere(GameTestHelper helper) {
        aFluidStaysThere(helper, () -> aRefinedStorageNetwork(helper, "refinedstorage:64b_fluid_storage_block"));
    }

    private static void aFluidStaysThere(GameTestHelper helper, Runnable network) {
        Tanks tanks = behindAPad(helper, SOURCE, new Tanks(16_000, new FluidStack(Fluids.WATER, 3_000)));
        helper.startSequence()
                .thenExecute(network)
                .thenIdle(100)
                .thenExecute(() -> {
                    LogicPadTests.pad(helper, NEAR_PAD, Direction.NORTH);
                    topTier(helper, SOURCE_PAD);
                    topTier(helper, NEAR_PAD);
                    send(helper, TransferKind.FLUID);
                })
                .thenWaitUntil(() -> helper.assertValueEqual(tanks.total(), 0L, "the water left in the tank, in mB"))
                .thenIdle(5)
                .thenExecute(() -> {
                    helper.assertValueEqual(systemOn(helper).held(new FluidStack(Fluids.WATER, 1)), 3_000L, "the tank's water in the network, in mB");
                    filter(helper, NEAR_PAD, TransferKind.FLUID, FilterContents.Entry.ofFluid(new FluidStack(Fluids.WATER, 1_000)));
                    turn(helper, TransferKind.FLUID);
                })
                .thenIdle(60)
                .thenExecute(() -> helper.assertValueEqual(tanks.total(), 0L, "what comes out of an interface that stocks none, in mB"))
                .thenSucceed();
    }

    /** The system behind the pad on the interface, for a look at what is in it. */
    private static SystemStore systemOn(GameTestHelper helper) {
        SystemStore system = face(helper, NEAR_PAD).targetSystem();
        if (system == null) {
            throw new GameTestAssertException("the rig: no storage system behind the pad on the interface");
        }
        return system;
    }

    /**
     * A chemical with AE2, whose networks keep them once its add-on for Mekanism is there: out of a tank into the
     * network's chemical cell, and there it stays, for the interface stocks none.
     */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 900)
    public static void aChemicalGoesIntoAnAe2NetworkAndStaysThere(GameTestHelper helper) {
        BlockPos abovePad = ABOVE.south();
        long[] filled = new long[1];
        helper.startSequence()
                .thenExecute(() -> {
                    MekanismChemicalTests.tank(helper, SOURCE, Direction.SOUTH);
                    anAe2Network(helper, NEAR);
                    MekanismChemicalTests.tank(helper, ABOVE, Direction.NORTH);
                })
                .thenIdle(5)
                .thenExecute(() -> {
                    cell(helper, BESIDE, "appmek:chemical_storage_cell_1k");
                    MekanismChemicalTests.fill(helper, SOURCE, Direction.NORTH, MekanismChemicalTests.HYDROGEN);
                    filled[0] = MekanismChemicalTests.held(helper, SOURCE, MekanismChemicalTests.HYDROGEN);
                    helper.assertTrue(filled[0] > 0, "the rig: hydrogen in the tank");
                })
                .thenIdle(100)
                .thenExecute(() -> {
                    LogicPadTests.pad(helper, NEAR_PAD, Direction.NORTH);
                    LogicPadTests.linkAll(helper, SOURCE_PAD, NEAR_PAD, abovePad);
                    sends(helper, SOURCE_PAD);
                    face(helper, NEAR_PAD).link(ITEMS, TransferKind.CHEMICAL).setRole(true, false);
                    face(helper, abovePad).link(ITEMS, TransferKind.CHEMICAL).setRole(false, false);
                })
                .thenWaitUntil(() -> helper.assertValueEqual(MekanismChemicalTests.held(helper, SOURCE, MekanismChemicalTests.HYDROGEN), 0L,
                        "the hydrogen left in the tank, in mB"))
                .thenExecute(() -> {
                    helper.assertValueEqual(systemOn(helper).heldOfChemical(MekanismChemicalTests.HYDROGEN), filled[0],
                            "the tank's hydrogen in the network, in mB");
                    face(helper, SOURCE_PAD).link(ITEMS, TransferKind.CHEMICAL).setRole(false, false);
                    face(helper, abovePad).link(ITEMS, TransferKind.CHEMICAL).setRole(true, false);
                    sends(helper, NEAR_PAD);
                    filter(helper, NEAR_PAD, TransferKind.CHEMICAL, FilterContents.Entry.ofChemical(MekanismChemicalTests.HYDROGEN));
                })
                .thenIdle(60)
                .thenExecute(() -> helper.assertValueEqual(MekanismChemicalTests.held(helper, ABOVE, MekanismChemicalTests.HYDROGEN), 0L,
                        "what comes out of an interface that stocks none, in mB"))
                .thenSucceed();
    }

    private static void sends(GameTestHelper helper, BlockPos pad) {
        face(helper, pad).link(ITEMS, TransferKind.CHEMICAL).setRole(false, true);
        face(helper, pad).link(ITEMS, TransferKind.CHEMICAL).setRedstoneMode(PadAction.OUT, RedstoneMode.ALWAYS);
    }

    /** Refined Storage's Interface the same, with items. */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 900)
    public static void aRefinedStorageNetworkTakesASendAndGivesOnlyWhatIsInStock(GameTestHelper helper) {
        Container barrel = LogicPadTests.barrel(helper, SOURCE);
        fill(barrel);
        barrel.setItem(3, new ItemStack(Items.DIAMOND, 5));
        LogicPadTests.pad(helper, SOURCE_PAD, Direction.NORTH);
        aRefinedStorageNetwork(helper, "refinedstorage:1k_storage_block");
        helper.startSequence()
                .thenIdle(100)
                .thenExecute(() -> {
                    LogicPadTests.pad(helper, NEAR_PAD, Direction.NORTH);
                    topTier(helper, SOURCE_PAD);
                    topTier(helper, NEAR_PAD);
                    send(helper, TransferKind.ITEM);
                })
                .thenWaitUntil(() -> {
                    helper.assertValueEqual(held(helper, NEAR, Items.COBBLESTONE), 0L, "cobblestone in the interface's own slots, at any time");
                    helper.assertTrue(barrel.isEmpty(), "the barrel is emptied into the network");
                })
                .thenExecute(() -> {
                    helper.assertValueEqual(systemOn(helper).held(new ItemStack(Items.COBBLESTONE)) + " and " + systemOn(helper).held(new ItemStack(Items.DIAMOND)),
                            "192 and 5", "the barrel's cobblestone and diamonds in the network");
                    filter(helper, NEAR_PAD, TransferKind.ITEM, FilterContents.Entry.ofItem(new ItemStack(Items.COBBLESTONE)),
                            FilterContents.Entry.ofItem(new ItemStack(Items.DIAMOND)));
                    turn(helper, TransferKind.ITEM);
                })
                .thenIdle(60)
                .thenExecute(() -> {
                    helper.assertTrue(barrel.isEmpty(), "nothing comes out of an interface that stocks nothing");
                    helper.assertValueEqual(onTheFloor(helper, Items.COBBLESTONE), 0, "none of it on the floor");
                })
                .thenSucceed();
    }

    /**
     * A pattern pushed through the pads into another network lies in it whole at once, and AE2's blocking looks into that network:
     * the next pattern waits until the first one's things are gone from it.
     */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = FIELD, timeoutTicks = 600)
    public static void anAe2PatternGoesIntoAnotherNetworkAndBlockingLooksIntoIt(GameTestHelper helper) {
        List<ItemStack> recipe = List.of(new ItemStack(Items.IRON_INGOT, 4), new ItemStack(Items.GOLD_INGOT, 2));
        PadFace[] pad = new PadFace[1];
        Object[] provider = new Object[1];
        Object[] other = new Object[1];
        helper.startSequence()
                .thenExecute(() -> {
                    place(helper, SOURCE, "ae2:pattern_provider", Direction.SOUTH);
                    place(helper, SOURCE.north(), "ae2:creative_energy_cell", Direction.SOUTH);
                    LogicPadTests.pad(helper, SOURCE_PAD, Direction.NORTH);
                    anAe2Network(helper, ELSEWHERE);
                    pad[0] = padOn(helper, ELSEWHERE, Direction.SOUTH);
                    LogicPadTests.linkAll(helper, face(helper, SOURCE_PAD), pad[0]);
                    PadChannel door = face(helper, SOURCE_PAD).link(ITEMS, TransferKind.ITEM);
                    door.setRole(false, false);
                    door.setPush(true);
                    pad[0].link(ITEMS, TransferKind.ITEM).setRole(true, false);
                })
                .thenIdle(5)
                .thenExecute(() -> cell(helper, ELSEWHERE.east(), "ae2:item_storage_cell_1k"))
                .thenIdle(80)
                .thenExecute(() -> {
                    helper.assertTrue(pad[0].inReach(), "the rig: the pad is in the network's reach");
                    provider[0] = CompatTests.providerAt(helper, SOURCE);
                    call(CompatTests.AE2_CONFIG, call(CompatTests.AE2_PROVIDER_LOGIC, provider[0], "getConfigManager"), "putSetting",
                            CompatTests.ae2Field(CompatTests.AE2_SETTINGS, "BLOCKING_MODE"), CompatTests.ae2Enum(CompatTests.AE2_YES_NO, "YES"));
                    helper.assertTrue(CompatTests.pushAPattern(helper, provider[0], CompatTests.ae2Stacks(recipe)), "the pattern goes into the other network");
                    other[0] = gridOf(helper, ELSEWHERE);
                    helper.assertValueEqual(inTheNetwork(other[0], Items.IRON_INGOT), 4L, "its iron in the other network");
                    helper.assertValueEqual(inTheNetwork(other[0], Items.GOLD_INGOT), 2L, "its gold in the other network");
                    helper.assertFalse(CompatTests.pushAPattern(helper, provider[0], CompatTests.ae2Stacks(recipe)),
                            "a blocking provider waits while the other network holds the first pattern's things");
                    takeOut(other[0], Items.IRON_INGOT, 4);
                })
                // All of a tick's pushes come at its end: what a network gives away in one is seen by the pushes of the next.
                .thenIdle(1)
                .thenExecute(() -> {
                    helper.assertFalse(CompatTests.pushAPattern(helper, provider[0], CompatTests.ae2Stacks(recipe)), "and while it holds a part of them");
                    takeOut(other[0], Items.GOLD_INGOT, 2);
                })
                .thenIdle(1)
                .thenExecute(() -> helper.assertTrue(CompatTests.pushAPattern(helper, provider[0], CompatTests.ae2Stacks(recipe)), "the next goes in once they are gone"))
                .thenSucceed();
    }

    // ------------------------------------------------------------------ the rig

    private static void fill(Container barrel) {
        for (int slot = 0; slot < 3; slot++) {
            barrel.setItem(slot, new ItemStack(Items.COBBLESTONE, 64));
        }
    }

    /** An interface with a creative energy cell behind it and a drive beside it, whose cell goes in some ticks later. */
    private static void anAe2Network(GameTestHelper helper, BlockPos at) {
        place(helper, at, "ae2:interface", Direction.SOUTH);
        place(helper, at.north(), "ae2:creative_energy_cell", Direction.SOUTH);
        place(helper, at.east(), "ae2:drive", Direction.SOUTH);
    }

    private static void cell(GameTestHelper helper, BlockPos drive, String id) {
        helper.assertTrue(itemsOf(helper, drive).insertItem(0, new ItemStack(item(id)), false).isEmpty(), "the rig: a cell goes into the drive");
    }

    /** Laid ticks apart, as a player lays them (see {@link CompatTests}). */
    private static void aRefinedStorageNetwork(GameTestHelper helper, String storage) {
        place(helper, NEAR, "refinedstorage:interface", Direction.SOUTH);
        helper.runAfterDelay(10, () -> place(helper, BEHIND, "refinedstorage:creative_controller", Direction.SOUTH));
        helper.runAfterDelay(20, () -> place(helper, BESIDE, storage, Direction.SOUTH));
    }

    private static Object gridOf(GameTestHelper helper, BlockPos on) {
        Object node = call(CompatTests.AE2_ACTION_HOST, helper.getBlockEntity(on), "getActionableNode");
        Object grid = node == null ? null : call("appeng.api.networking.IGridNode", node, "getGrid");
        if (grid == null) {
            throw new GameTestAssertException("the rig: the block at " + on + " is on no network");
        }
        return grid;
    }

    private static void takeOut(Object grid, Item item, long amount) {
        call("appeng.api.storage.MEStorage", CompatTests.storageOf(grid), "extract", CompatTests.key(item), amount,
                CompatTests.ae2Enum("appeng.api.config.Actionable", "MODULATE"), CompatTests.nobody());
    }
}
