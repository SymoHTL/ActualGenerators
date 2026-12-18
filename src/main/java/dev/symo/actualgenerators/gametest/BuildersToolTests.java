package dev.symo.actualgenerators.gametest;

import com.mojang.logging.LogUtils;
import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.logistics.EnergyInjectorBlockEntity;
import dev.symo.actualgenerators.logistics.LinkNetworkManager;
import dev.symo.actualgenerators.logistics.LogicPadBlockEntity;
import dev.symo.actualgenerators.logistics.PadAction;
import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.machine.RedstoneMode;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModDataComponents;
import dev.symo.actualgenerators.registry.ModItems;
import java.lang.reflect.Field;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

import static dev.symo.actualgenerators.gametest.CompatTests.call;
import static dev.symo.actualgenerators.gametest.CompatTests.item;
import static dev.symo.actualgenerators.gametest.LogicPadTests.ITEMS;
import static dev.symo.actualgenerators.gametest.LogicPadTests.LOT;
import static dev.symo.actualgenerators.gametest.LogicPadTests.count;
import static dev.symo.actualgenerators.gametest.LogicPadTests.face;
import static dev.symo.actualgenerators.gametest.LogicPadTests.manager;
import static dev.symo.actualgenerators.gametest.LogicPadTests.placePad;
import static dev.symo.actualgenerators.gametest.LogicPadTests.rightClick;
import static dev.symo.actualgenerators.gametest.LogicPadTests.testPlayer;
import static dev.symo.actualgenerators.gametest.LogicPadTests.withAConnection;
import static dev.symo.actualgenerators.gametest.PadPlacementTests.clearTheFloor;
import static dev.symo.actualgenerators.gametest.PadPlacementTests.padState;
import static dev.symo.actualgenerators.gametest.PadPlacementTests.padsOnTheFloor;
import static dev.symo.actualgenerators.gametest.PadPlacementTests.pick;
import static dev.symo.actualgenerators.gametest.PadPlacementTests.picker;
import static dev.symo.actualgenerators.gametest.PadPlacementTests.shown;
import static dev.symo.actualgenerators.gametest.PadPlacementTests.summary;

/**
 * The pack's two builder's tools laying pads along a wall of machines: the stick of Construction
 * Sticks and the building gadget of Building Gadgets 2, each driven through the server half of
 * the gesture a player makes ({@code gameMode.useItemOn} for the stick, {@code gameMode.useItem}
 * with the player's eyes on the block for the gadget, which finds its block by a ray from them).
 * The ways a pad can arrive, with neither mod in the room, are {@code PadPlacementTests}; this
 * is the two mods themselves. Only with {@code -Pcompat}, registered by {@link CompatTests}.
 *
 * <p>The tools are named by registry id and nothing here compiles against them. The gadget's
 * mode and range are set as data components by id: a client sets them in the gadget's own
 * screen, and the server has no gesture for it.
 *
 * <p>Two things a test player lacks and each tool asks for. The stick lays nothing farther
 * than its {@code MaxRange} from where the player STANDS, so the player stands by the rig
 * ({@link #standBy}). The gadget only queues its build on the use and looks its player up in
 * the server's player list on every tick after; one it does not find ends the build with
 * nothing laid, so the player is put where that lookup finds it ({@link #knownToTheServer}).
 */
@PrefixGameTestTemplate(false)
public final class BuildersToolTests {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String PLATFORM = "platform";
    private static final String ARENA = "arena";
    /** How far south of where it was cut a wall is pasted. */
    private static final int MOVED_SOUTH = 4;
    /** A row of machines one above the floor, so the pads in front of it go into air. */
    private static final List<BlockPos> ROW = List.of(new BlockPos(1, 2, 1), new BlockPos(2, 2, 1), new BlockPos(3, 2, 1));
    private static final BlockPos INJECTOR = new BlockPos(2, 2, 4);
    private static final String STICK = "constructionstick:iron_stick";
    private static final String GADGET = "buildinggadgets2:gadget_building";
    private static final String CUTTER = "buildinggadgets2:gadget_cut_paste";

    private BuildersToolTests() {
    }

    /**
     * Pads in the off hand, the stick used on the front of one barrel of a row: a pad on every
     * barrel of the row, each one the player's, each paid for out of the off hand.
     */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 100)
    public static void aConstructionStickLaysAPadOnEveryMachineOfARow(GameTestHelper helper) {
        ROW.forEach(barrel -> helper.setBlock(barrel, Blocks.BARREL));
        ServerPlayer player = withAConnection(helper, testPlayer(helper, "row_by_stick"));
        standBy(helper, player);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item(STICK)));
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(ModItems.LOGIC_PAD.get(), 8));
        clearTheFloor(helper);

        useOn(helper, player, ROW.get(1), Direction.SOUTH);

        List<String> wrong = new ArrayList<>();
        for (BlockPos barrel : ROW) {
            PadFace pad = thePadAt(helper, barrel.south(), "the stick", wrong);
            if (pad != null && !player.getUUID().equals(pad.placer())) {
                wrong.add("the pad the stick laid at " + barrel.south() + " has the placer " + pad.placer() + ", not the player");
            }
        }
        int left = player.getInventory().countItem(ModItems.LOGIC_PAD.get());
        if (left != 8 - ROW.size()) {
            wrong.add("the player has " + left + " pads left of 8 after " + ROW.size() + " were laid");
        }
        if (padsOnTheFloor(helper) != 0) {
            wrong.add(padsOnTheFloor(helper) + " pads lie on the floor");
        }
        helper.assertTrue(wrong.isEmpty(), summary(wrong));
        helper.succeed();
    }

    /**
     * A row of pads on barrels, another machine above each barrel, a Config Card holding one
     * pad's settings in the off hand: the stick used on the top EDGE of one pad lays a pad on
     * every machine of the course above, out of the inventory, each on the card's network.
     */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 100)
    public static void aConstructionStickOnAPadsEdgeLaysTheNextCourseSetUpByTheCard(GameTestHelper helper) {
        ROW.forEach(barrel -> {
            helper.setBlock(barrel, Blocks.BARREL);
            helper.setBlock(barrel.above(), Blocks.DROPPER);
        });
        ServerPlayer player = withAConnection(helper, testPlayer(helper, "course_by_stick"));
        standBy(helper, player);
        ROW.forEach(barrel -> placePad(helper, player, barrel, Direction.SOUTH));
        BlockPos middle = ROW.get(1).south();
        PadFace first = face(helper, middle);
        LinkNetworkManager manager = manager(helper);
        UUID network = manager.create("Course by stick", helper.getLevel().dimension(), player);
        manager.join(first, network);
        first.setLabel("course");
        ItemStack card = ModItems.CONFIG_CARD.toStack();
        player.setItemInHand(InteractionHand.MAIN_HAND, card);
        rightClick(helper, player, middle, true);
        helper.assertTrue(card.has(ModDataComponents.PAD_CONFIG.get()), "the rig: the card holds the middle pad");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item(STICK)));
        player.setItemInHand(InteractionHand.OFF_HAND, card);
        player.getInventory().add(new ItemStack(ModItems.LOGIC_PAD.get(), 8));
        clearTheFloor(helper);

        useOn(helper, player, middle, Direction.UP);

        List<String> wrong = new ArrayList<>();
        for (BlockPos barrel : ROW) {
            BlockPos spot = barrel.above().south();
            PadFace pad = thePadAt(helper, spot, "the stick", wrong);
            if (pad == null) {
                continue;
            }
            if (!player.getUUID().equals(pad.placer())) {
                wrong.add("the pad the stick laid at " + spot + " has the placer " + pad.placer() + ", not the player");
            }
            if (!network.equals(pad.networkId()) || !"course".equals(pad.label())) {
                wrong.add("the pad the stick laid at " + spot + " is on the network " + pad.networkId() + " with the label '"
                        + pad.label() + "', not on the card's");
            }
        }
        int left = player.getInventory().countItem(ModItems.LOGIC_PAD.get());
        if (left != 8 - ROW.size()) {
            wrong.add("the player has " + left + " pads left of 8 after " + ROW.size() + " were laid");
        }
        if (padsOnTheFloor(helper) != 0) {
            wrong.add(padsOnTheFloor(helper) + " pads lie on the floor");
        }
        helper.assertTrue(wrong.isEmpty(), summary(wrong));
        helper.succeed();
    }

    /**
     * A wall of six barrels with one pad on it by hand. The gadget, crouch-used with the eyes
     * on that pad, takes its state; used in its surface mode with the eyes on a bare barrel it
     * lays that state in front of the other five. Each is a pad, paid for with one pad out of
     * the inventory, nobody's until it is linked, the linking player's after, and it carries.
     */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 900)
    public static void aBuildingGadgetLaysThePadItCopiedOnEveryMachineOfAWall(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<BlockPos> wall = new ArrayList<>();
        for (BlockPos barrel : ROW) {
            wall.add(barrel);
            wall.add(barrel.above());
        }
        wall.forEach(barrel -> helper.setBlock(barrel, Blocks.BARREL));
        BlockPos byHand = ROW.get(1);
        BlockPos sender = byHand.south();
        BlockPos receiver = ROW.get(0).south();
        BlockPos linkedFirst = ROW.get(2).south();
        List<BlockPos> bare = wall.stream().filter(barrel -> !barrel.equals(byHand)).toList();
        ServerPlayer player = withAConnection(helper, testPlayer(helper, "wall_by_gadget"));
        knownToTheServer(helper, player);
        placePad(helper, player, byHand, Direction.SOUTH);
        ItemStack pads = player.getMainHandItem().copy();
        helper.assertValueEqual(pads.getCount(), 7, "the rig: the pads left of 8 after one by hand");

        ItemStack gadget = new ItemStack(item(GADGET));
        IEnergyStorage battery = gadget.getCapability(Capabilities.EnergyStorage.ITEM);
        if (battery == null) {
            throw new GameTestAssertException("the rig: the gadget offers no energy store");
        }
        battery.receiveEnergy(battery.getMaxEnergyStored(), false);
        int charged = battery.getEnergyStored();
        helper.assertTrue(charged > 0, "the rig: the gadget took no charge");
        gadget.set(BuildersToolTests.<String>component("buildinggadgets2:gadget_mode"), "buildinggadgets2:surface");
        gadget.set(BuildersToolTests.<Integer>component("buildinggadgets2:gadget_range"), 5);
        player.setItemInHand(InteractionHand.MAIN_HAND, gadget);
        player.getInventory().add(pads);
        clearTheFloor(helper);

        look(helper, player, sender);
        player.setShiftKeyDown(true);
        player.gameMode.useItem(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND);
        BlockState picked = player.getMainHandItem().get(BuildersToolTests.<BlockState>component("buildinggadgets2:gadget_blockstate"));
        helper.assertValueEqual(picked, padState(Direction.NORTH), "the rig: the state the gadget took off the pad it was crouch-used on");

        look(helper, player, ROW.get(0));
        player.setShiftKeyDown(false);
        player.gameMode.useItem(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND);

        UUID[] network = new UUID[1];
        helper.startSequence()
                .thenWaitUntil(() -> bare.forEach(barrel -> helper.assertBlockPresent(ModBlocks.LOGIC_PAD.get(), barrel.south())))
                .thenExecute(() -> {
                    List<String> wrong = new ArrayList<>();
                    for (BlockPos barrel : bare) {
                        PadFace pad = thePadAt(helper, barrel.south(), "the gadget", wrong);
                        if (pad != null && pad.placer() != null) {
                            wrong.add("the pad the gadget laid at " + barrel.south() + " has the placer " + pad.placer()
                                    + ": the gadget tells no block who placed it");
                        }
                    }
                    int left = player.getInventory().countItem(ModItems.LOGIC_PAD.get());
                    if (left != 7 - bare.size()) {
                        wrong.add("the player has " + left + " pads left of 7 after the gadget laid " + bare.size());
                    }
                    if (padsOnTheFloor(helper) != 0) {
                        wrong.add(padsOnTheFloor(helper) + " pads lie on the floor");
                    }
                    IEnergyStorage now = player.getMainHandItem().getCapability(Capabilities.EnergyStorage.ITEM);
                    if (now == null || now.getEnergyStored() >= charged) {
                        wrong.add("the gadget holds " + (now == null ? "no store" : now.getEnergyStored() + " FE") + " of " + charged
                                + " after the build: it was not the survival path that ran");
                    }
                    helper.assertTrue(wrong.isEmpty(), summary(wrong));

                    // The first player to link a pad nobody placed owns it; then the wall carries.
                    player.setItemInHand(InteractionHand.MAIN_HAND, ModItems.LINKING_TOOL.toStack());
                    rightClick(helper, player, linkedFirst, false);
                    picker(player).create(player, "Wall by gadget");
                    network[0] = face(helper, linkedFirst).networkId();
                    helper.assertTrue(network[0] != null, "the picker put a pad the gadget laid on a new network");
                    helper.assertTrue(player.getUUID().equals(face(helper, linkedFirst).placer()),
                            "a pad the gadget laid has the placer " + face(helper, linkedFirst).placer()
                                    + " after the player linked it, not the player");
                    rightClick(helper, player, receiver, false);
                    pick(player, "Wall by gadget");
                    rightClick(helper, player, sender, false);
                    pick(player, "Wall by gadget");
                    helper.assertValueEqual(face(helper, receiver).networkId(), network[0], "the network of a second pad the gadget laid");
                    helper.assertValueEqual(face(helper, sender).networkId(), network[0], "the network of the pad laid by hand");

                    LinkNetworkManager manager = manager(helper);
                    helper.setBlock(INJECTOR, ModBlocks.ENERGY_INJECTOR.get());
                    if (!(level.getBlockEntity(helper.absolutePos(INJECTOR)) instanceof EnergyInjectorBlockEntity injector)) {
                        throw new GameTestAssertException("the rig: no injector at " + INJECTOR);
                    }
                    injector.energyStorage().setEnergy(injector.energyStorage().capacity());
                    manager.joinInjector(injector, network[0]);
                    manager.setChannelKind(network[0], ITEMS, TransferKind.ITEM, true);
                    if (!(level.getBlockEntity(helper.absolutePos(byHand)) instanceof Container stock)) {
                        throw new GameTestAssertException("the rig: no barrel at " + byHand);
                    }
                    stock.setItem(0, new ItemStack(Items.COBBLESTONE, LOT));
                    face(helper, receiver).link(ITEMS, TransferKind.ITEM).setRole(true, false);
                    face(helper, sender).link(ITEMS, TransferKind.ITEM).setRole(false, true);
                    face(helper, sender).link(ITEMS, TransferKind.ITEM).setRedstoneMode(PadAction.OUT, RedstoneMode.ALWAYS);
                })
                .thenWaitUntil(() -> helper.assertValueEqual(count(helper, ROW.get(0), Items.COBBLESTONE), LOT,
                        "the cobblestone that reached the barrel behind a pad the gadget laid"))
                .thenSucceed();
    }

    /**
     * A barrel and the pad on it, on a network that just carried a lot into the barrel, taken
     * by the cut and paste gadget and set down two blocks away. While they are gone the pad is
     * off its network and nothing lies on the floor or came into the inventory; where they
     * stand again the pad is the pad it was (its network, what it does there, whose it is) on
     * a barrel holding the same lot, and the next lot reaches it. The corners are set by the
     * gadget's own two uses; the cut is started by the method its packet calls
     * ({@code cutAndStore}) and the paste mode set as a component: both are a client's key.
     */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 1200)
    public static void aCutAndPasteGadgetMovesABarrelAndItsPadAndThePadStaysWhatItWas(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos source = ROW.get(0);
        BlockPos sourcePad = source.south();
        BlockPos barrel = ROW.get(2);
        BlockPos pad = barrel.south();
        // The paste goes above the block looked at, laid out from where the cut started: the pad.
        BlockPos floor = new BlockPos(2, 1, 3);
        BlockPos padAfter = floor.above();
        BlockPos barrelAfter = padAfter.north();
        helper.setBlock(source, Blocks.BARREL);
        helper.setBlock(barrel, Blocks.BARREL);
        ServerPlayer player = withAConnection(helper, testPlayer(helper, "moved_by_gadget"));
        knownToTheServer(helper, player);
        placePad(helper, player, source, Direction.SOUTH);
        placePad(helper, player, barrel, Direction.SOUTH);
        player.setItemInHand(InteractionHand.MAIN_HAND, ModItems.LINKING_TOOL.toStack());
        rightClick(helper, player, sourcePad, false);
        picker(player).create(player, "Moved by gadget");
        UUID network = face(helper, sourcePad).networkId();
        helper.assertTrue(network != null, "the rig: the picker put the sending pad on a new network");
        rightClick(helper, player, pad, false);
        pick(player, "Moved by gadget");
        helper.assertValueEqual(face(helper, pad).networkId(), network, "the rig: the network of the pad on the barrel");
        LinkNetworkManager manager = manager(helper);
        helper.setBlock(INJECTOR, ModBlocks.ENERGY_INJECTOR.get());
        if (!(level.getBlockEntity(helper.absolutePos(INJECTOR)) instanceof EnergyInjectorBlockEntity injector)) {
            throw new GameTestAssertException("the rig: no injector at " + INJECTOR);
        }
        injector.energyStorage().setEnergy(injector.energyStorage().capacity());
        manager.joinInjector(injector, network);
        manager.setChannelKind(network, ITEMS, TransferKind.ITEM, true);
        stock(helper, source);
        face(helper, pad).link(ITEMS, TransferKind.ITEM).setRole(true, false);
        face(helper, sourcePad).link(ITEMS, TransferKind.ITEM).setRole(false, true);
        face(helper, sourcePad).link(ITEMS, TransferKind.ITEM).setRedstoneMode(PadAction.OUT, RedstoneMode.ALWAYS);
        DataComponentType<String> mode = component("buildinggadgets2:gadget_mode");

        helper.startSequence()
                .thenWaitUntil(() -> helper.assertValueEqual(count(helper, barrel, Items.COBBLESTONE), LOT,
                        "the rig: the cobblestone that reached the barrel before it is cut"))
                .thenExecute(() -> {
                    ItemStack gadget = new ItemStack(item(CUTTER));
                    IEnergyStorage battery = gadget.getCapability(Capabilities.EnergyStorage.ITEM);
                    if (battery == null) {
                        throw new GameTestAssertException("the rig: the cut and paste gadget offers no energy store");
                    }
                    battery.receiveEnergy(battery.getMaxEnergyStored(), false);
                    helper.assertTrue(battery.getEnergyStored() > 0, "the rig: the cut and paste gadget took no charge");
                    gadget.set(mode, "buildinggadgets2:cut");
                    player.setItemInHand(InteractionHand.MAIN_HAND, gadget);
                    clearTheFloor(helper);

                    look(helper, player, pad);
                    player.setShiftKeyDown(false);
                    player.gameMode.useItem(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND);
                    lookDown(helper, player, barrel);
                    player.setShiftKeyDown(true);
                    player.gameMode.useItem(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND);
                    player.setShiftKeyDown(false);
                    ItemStack held = player.getMainHandItem();
                    Object from = held.get(BuildersToolTests.<Object>component("buildinggadgets2:copy_start_pos"));
                    Object to = held.get(BuildersToolTests.<Object>component("buildinggadgets2:copy_end_pos"));
                    helper.assertTrue(helper.absolutePos(pad).equals(from) && helper.absolutePos(barrel).equals(to),
                            "the rig: the gadget's cut goes from " + from + " to " + to + ", not from the pad at "
                                    + helper.absolutePos(pad) + " to the barrel at " + helper.absolutePos(barrel));
                    call("com.direwolf20.buildinggadgets2.common.items.GadgetCutPaste", held.getItem(), "cutAndStore", player, held);
                })
                .thenWaitUntil(() -> {
                    helper.assertBlockPresent(Blocks.AIR, pad);
                    helper.assertBlockPresent(Blocks.AIR, barrel);
                })
                .thenIdle(60)
                .thenExecute(() -> {
                    List<String> wrong = new ArrayList<>();
                    if (manager.padCount(network) != 1) {
                        wrong.add("the network counts " + manager.padCount(network) + " pads with one of its two cut out of the world");
                    }
                    nothingLooseOf(helper, player, "the cut", wrong);
                    helper.assertTrue(wrong.isEmpty(), summary(wrong));

                    player.getMainHandItem().set(mode, "buildinggadgets2:paste");
                    lookDown(helper, player, floor);
                    player.gameMode.useItem(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND);
                    helper.assertValueEqual(player.getMainHandItem().get(mode), "buildinggadgets2:cut",
                            "the rig: the gadget's mode after its paste (it goes back to cut once it pasted)");
                })
                .thenWaitUntil(() -> {
                    helper.assertBlockPresent(ModBlocks.LOGIC_PAD.get(), padAfter);
                    helper.assertBlockPresent(Blocks.BARREL, barrelAfter);
                })
                .thenIdle(60)
                .thenExecute(() -> {
                    List<String> wrong = new ArrayList<>();
                    PadFace moved = thePadAt(helper, padAfter, "the gadget's paste", wrong);
                    if (moved != null) {
                        if (!network.equals(moved.networkId())) {
                            wrong.add("the pad the gadget moved is on the network " + moved.networkId() + ", not on its own");
                        }
                        if (!moved.link(ITEMS, TransferKind.ITEM).insertEnabled() || moved.link(ITEMS, TransferKind.ITEM).extractEnabled()) {
                            wrong.add("the pad the gadget moved no longer only receives items on its channel");
                        }
                        if (!player.getUUID().equals(moved.placer())) {
                            wrong.add("the pad the gadget moved has the placer " + moved.placer() + ", not the player who placed it");
                        }
                    }
                    if (manager.padCount(network) != 2) {
                        wrong.add("the network counts " + manager.padCount(network) + " pads with both standing again");
                    }
                    if (count(helper, barrelAfter, Items.COBBLESTONE) != LOT) {
                        wrong.add("the barrel the gadget moved holds " + count(helper, barrelAfter, Items.COBBLESTONE)
                                + " cobblestone of the " + LOT + " it was cut with");
                    }
                    nothingLooseOf(helper, player, "the paste", wrong);
                    helper.assertTrue(wrong.isEmpty(), summary(wrong));
                    stock(helper, source);
                })
                .thenWaitUntil(() -> helper.assertValueEqual(count(helper, barrelAfter, Items.COBBLESTONE), 2 * LOT,
                        "the cobblestone in the barrel after the next lot was sent to the pad the gadget moved"))
                .thenSucceed();
    }

    /**
     * A row of six barrels, a pad on the south face of each with a tier upgrade in it, taken by
     * the cut and paste gadget and set down four blocks south. The gadget takes a block a tick,
     * a layer at a time and each layer row by row from the north, so every barrel is one of the
     * gadget's shrinking stand-ins before the first pad is taken. Each pad stands again on its
     * barrel with its upgrade in it.
     */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = ARENA, timeoutTicks = 1200)
    public static void aCutAndPasteGadgetMovesARowOfSixBarrelsWithTheirPadsOn(GameTestHelper helper) {
        List<BlockPos> barrels = new ArrayList<>();
        for (int x = 1; x <= 6; x++) {
            barrels.add(new BlockPos(x, 2, 1));
        }
        movedByTheGadget(helper, "row of six, pads south", barrels, Direction.SOUTH, true);
    }

    /**
     * Twenty-four barrels as a floor of eight by three, a pad on top of each with a tier
     * upgrade in it, taken by the cut and paste gadget and set down four blocks south. The
     * gadget lays the upper layer first, so every pad's turn to become real comes before its
     * barrel is there. Nothing a pad held is lost: every pad and every upgrade is on a barrel
     * or lies where a player picks it up.
     */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = ARENA, timeoutTicks = 2400)
    public static void aCutAndPasteGadgetLosesNothingOfTwentyFourPadsOnTopOfTheirBarrels(GameTestHelper helper) {
        List<BlockPos> barrels = new ArrayList<>();
        for (int z = 1; z <= 3; z++) {
            for (int x = 1; x <= 8; x++) {
                barrels.add(new BlockPos(x, 2, z));
            }
        }
        movedByTheGadget(helper, "floor of 24, pads on top", barrels, Direction.UP, false);
    }

    /**
     * Twenty-four barrels as a floor of eight by three, a pad UNDER each with a tier upgrade
     * in it, taken by the cut and paste gadget and set down four blocks south. The gadget
     * takes the barrels' layer first, a block a tick, and a stand-in is air twenty ticks after
     * it was set, so the first barrel has been air for four ticks when the gadget reaches the
     * pad under it. Seen 2026-12-18: all twenty-four pads come off during the cut and the floor
     * arrives bare. Nothing a pad held is lost: every pad and every upgrade lies where a player
     * picks it up. A pad that waits for the gadget would make this "stands again"; that wait
     * is Symo's pick ({@code knowledge/pads-and-builders-tools.md}).
     */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = ARENA, timeoutTicks = 2400)
    public static void aCutAndPasteGadgetLosesNothingOfTwentyFourPadsUnderTheirBarrels(GameTestHelper helper) {
        List<BlockPos> barrels = new ArrayList<>();
        for (int z = 1; z <= 3; z++) {
            for (int x = 1; x <= 8; x++) {
                barrels.add(new BlockPos(x, 3, z));
            }
        }
        movedByTheGadget(helper, "floor of 24, pads underneath", barrels, Direction.DOWN, false);
    }

    /**
     * Barrels listed from their lowest corner to their highest, a pad on the {@code side} of
     * each (south, up or down, so the box runs from a first corner to a far one) holding an iron tier upgrade:
     * cut as one box and pasted {@link #MOVED_SOUTH} blocks south. The corners are set as the
     * gadget's components here; the two uses that set them are the test above. Every pad and
     * every upgrade is counted afterwards, standing or loose, and the count is a row of the log.
     */
    private static void movedByTheGadget(GameTestHelper helper, String name, List<BlockPos> barrels, Direction side,
                                         boolean everyPadStandsAgain) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = withAConnection(helper, testPlayer(helper, "wall_by_gadget"));
        knownToTheServer(helper, player);
        int pads = barrels.size();
        for (BlockPos barrel : barrels) {
            helper.setBlock(barrel, Blocks.BARREL);
            placePad(helper, player, barrel, side);
            PadFace pad = padOn(helper, barrel, side);
            if (pad == null) {
                throw new GameTestAssertException("the rig: no pad on the " + side + " of the barrel at " + barrel);
            }
            helper.assertTrue(pad.upgradeHandler().insertItem(PadFace.SLOT_TIER, ModItems.IRON_TIER_UPGRADE.toStack(), false)
                    .isEmpty(), "the rig: the tier upgrade goes into the pad at " + barrel.relative(side));
        }
        player.setShiftKeyDown(false);
        player.getInventory().clearContent();
        // The paste lays the box out from the cut's first corner, above the block looked at: its lowest one.
        BlockPos first = side == Direction.DOWN ? barrels.get(0).below() : barrels.get(0);
        BlockPos last = side == Direction.DOWN ? barrels.get(pads - 1) : barrels.get(pads - 1).relative(side);
        DataComponentType<String> mode = component("buildinggadgets2:gadget_mode");
        ItemStack gadget = new ItemStack(item(CUTTER));
        IEnergyStorage battery = gadget.getCapability(Capabilities.EnergyStorage.ITEM);
        if (battery == null) {
            throw new GameTestAssertException("the rig: the cut and paste gadget offers no energy store");
        }
        battery.receiveEnergy(battery.getMaxEnergyStored(), false);
        gadget.set(mode, "buildinggadgets2:cut");
        gadget.set(BuildersToolTests.<BlockPos>component("buildinggadgets2:copy_start_pos"), helper.absolutePos(first));
        gadget.set(BuildersToolTests.<BlockPos>component("buildinggadgets2:copy_end_pos"), helper.absolutePos(last));
        player.setItemInHand(InteractionHand.MAIN_HAND, gadget);
        clearTheFloor(helper);
        int[] cameOff = new int[1];

        helper.startSequence()
                .thenExecute(() -> call("com.direwolf20.buildinggadgets2.common.items.GadgetCutPaste",
                        player.getMainHandItem().getItem(), "cutAndStore", player, player.getMainHandItem()))
                .thenWaitUntil(() -> {
                    for (BlockPos barrel : barrels) {
                        helper.assertBlockPresent(Blocks.AIR, barrel);
                        helper.assertBlockPresent(Blocks.AIR, barrel.relative(side));
                    }
                })
                .thenIdle(60)
                .thenExecute(() -> {
                    cameOff[0] = loose(helper, player, ModItems.LOGIC_PAD.get());
                    int upgrades = loose(helper, player, ModItems.IRON_TIER_UPGRADE.get());
                    helper.assertValueEqual(upgrades, cameOff[0], "the upgrades lying about after the cut, one for each of the "
                            + cameOff[0] + " pads that came off while it ran (" + name + ")");
                    player.getMainHandItem().set(mode, "buildinggadgets2:paste");
                    lookDown(helper, player, first.below().offset(0, 0, MOVED_SOUTH));
                    player.gameMode.useItem(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND);
                    helper.assertValueEqual(player.getMainHandItem().get(mode), "buildinggadgets2:cut",
                            "the rig: the gadget's mode after its paste (it goes back to cut once it pasted)");
                    // Out of the way of what is laid: the corner of the arena.
                    BlockPos corner = helper.absolutePos(new BlockPos(9, 2, 9));
                    player.moveTo(corner.getX() + 0.5, corner.getY(), corner.getZ() + 0.5, 180.0F, 0.0F);
                })
                .thenWaitUntil(() -> {
                    for (BlockPos barrel : barrels) {
                        helper.assertBlockPresent(Blocks.BARREL, barrel.offset(0, 0, MOVED_SOUTH));
                    }
                })
                .thenIdle(100)
                .thenExecute(() -> {
                    int standing = 0;
                    int fitted = 0;
                    for (BlockPos barrel : barrels) {
                        PadFace pad = padOn(helper, barrel.offset(0, 0, MOVED_SOUTH), side);
                        if (pad != null) {
                            standing++;
                            if (!pad.upgradeHandler().getStackInSlot(PadFace.SLOT_TIER).isEmpty()) {
                                fitted++;
                            }
                        }
                    }
                    int loosePads = loose(helper, player, ModItems.LOGIC_PAD.get());
                    int looseUpgrades = loose(helper, player, ModItems.IRON_TIER_UPGRADE.get());
                    LOGGER.info("[compat] gadget wall ({}): {} pads; {} came off during the cut; after the paste {} stand with {} "
                            + "upgrades in them, {} pads and {} upgrades lie about or are carried",
                            name, pads, cameOff[0], standing, fitted, loosePads, looseUpgrades);
                    List<String> wrong = new ArrayList<>();
                    if (standing + loosePads != pads) {
                        wrong.add("of " + pads + " pads " + standing + " stand and " + loosePads + " lie about after the paste");
                    }
                    if (fitted + looseUpgrades != pads) {
                        wrong.add("of " + pads + " tier upgrades " + fitted + " are in a pad and " + looseUpgrades
                                + " lie about after the paste");
                    }
                    if (everyPadStandsAgain && (standing != pads || fitted != pads)) {
                        wrong.add("of " + pads + " pads " + standing + " stand on their barrel again, " + fitted
                                + " with the upgrade in");
                    }
                    helper.assertTrue(wrong.isEmpty(), name + ": " + summary(wrong));
                })
                .thenSucceed();
    }

    /** The pad standing on that side of the block, or null. */
    private static @Nullable PadFace padOn(GameTestHelper helper, BlockPos block, Direction side) {
        return helper.getLevel().getBlockEntity(helper.absolutePos(block.relative(side))) instanceof LogicPadBlockEntity padBlock
                ? padBlock.face(side.getOpposite())
                : null;
    }

    /** How many of an item lie on the floor around the rig or are in the player's inventory. */
    private static int loose(GameTestHelper helper, ServerPlayer player, Item item) {
        int found = player.getInventory().countItem(item);
        for (ItemEntity entity : helper.getLevel().getEntities(EntityType.ITEM, helper.getBounds().inflate(2),
                entity -> entity.getItem().is(item))) {
            found += entity.getItem().getCount();
        }
        return found;
    }

    // ------------------------------------------------------------------ helpers

    /** A lot of cobblestone into the first slot of the barrel there. */
    private static void stock(GameTestHelper helper, BlockPos barrel) {
        if (!(helper.getLevel().getBlockEntity(helper.absolutePos(barrel)) instanceof Container stock)) {
            throw new GameTestAssertException("the rig: no barrel at " + barrel);
        }
        stock.setItem(0, new ItemStack(Items.COBBLESTONE, LOT));
    }

    /** No pad, barrel or cobblestone on the floor and no pad in the inventory: a move makes and drops nothing. */
    private static void nothingLooseOf(GameTestHelper helper, ServerPlayer player, String after, List<String> wrong) {
        for (Item loose : List.of(ModItems.LOGIC_PAD.get(), Items.BARREL, Items.COBBLESTONE)) {
            int found = 0;
            for (ItemEntity entity : helper.getLevel().getEntities(EntityType.ITEM, helper.getBounds().inflate(2),
                    entity -> entity.getItem().is(loose))) {
                found += entity.getItem().getCount();
            }
            if (found != 0) {
                wrong.add(found + " " + BuiltInRegistries.ITEM.getKey(loose) + " lie on the floor after " + after);
            }
        }
        int carried = player.getInventory().countItem(ModItems.LOGIC_PAD.get());
        if (carried != 0) {
            wrong.add("the player carries " + carried + " pads after " + after + " and had none");
        }
    }

    /**
     * Stands the player over the block, eyes in the top layer of the platform's room and
     * turned straight down onto it: under the barrier ceiling a test without sky gets (a ray
     * from above it ends on the ceiling) and clear of what a paste lays on the floor.
     */
    private static void lookDown(GameTestHelper helper, ServerPlayer player, BlockPos block) {
        BlockPos at = helper.absolutePos(new BlockPos(block.getX(), 4, block.getZ()));
        player.moveTo(at.getX() + 0.5, at.getY() + 0.8 - player.getEyeHeight(), at.getZ() + 0.5, 180.0F, 90.0F);
        player.setYHeadRot(180.0F);
        player.yHeadRotO = 180.0F;
    }

    /** A crouched use of the main hand's item on that face of the block, as a player aims a stick at a container. */
    private static void useOn(GameTestHelper helper, ServerPlayer player, BlockPos block, Direction face) {
        BlockPos at = helper.absolutePos(block);
        player.setShiftKeyDown(true);
        player.gameMode.useItemOn(player, helper.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND,
                new BlockHitResult(at.getCenter().relative(face, 0.5), face, at, false));
    }

    /**
     * Stands the player on the floor two blocks south of the row, clear of every spot a pad
     * goes: the stick measures its range from the player's feet and lays nothing where an
     * entity stands.
     */
    private static void standBy(GameTestHelper helper, ServerPlayer player) {
        Vec3 at = helper.absoluteVec(new Vec3(2.5, 2.0, 3.5));
        player.moveTo(at.x, at.y, at.z, 180.0F, 0.0F);
    }

    /**
     * Puts the player where {@code PlayerList.getPlayer(uuid)} finds it, and takes it out again
     * when the test ends, passed or failed. No join is run: that greets every mod in the room
     * through a connection that is not there, and makes the player creative, who pays nothing.
     */
    @SuppressWarnings("unchecked")
    private static void knownToTheServer(GameTestHelper helper, ServerPlayer player) {
        Map<UUID, ServerPlayer> known;
        try {
            Field field = PlayerList.class.getDeclaredField("playersByUUID");
            field.setAccessible(true);
            known = (Map<UUID, ServerPlayer>) field.get(helper.getLevel().getServer().getPlayerList());
        } catch (ReflectiveOperationException | RuntimeException e) {
            throw new GameTestAssertException("the rig: the server's players by id cannot be reached: " + e);
        }
        known.put(player.getUUID(), player);
        helper.testInfo.addListener(new GameTestListener() {
            @Override
            public void testStructureLoaded(GameTestInfo info) {
            }

            @Override
            public void testPassed(GameTestInfo info, GameTestRunner runner) {
                known.remove(player.getUUID());
            }

            @Override
            public void testFailed(GameTestInfo info, GameTestRunner runner) {
                known.remove(player.getUUID());
            }

            @Override
            public void testAddedForRerun(GameTestInfo old, GameTestInfo again, GameTestRunner runner) {
            }
        });
    }

    /**
     * Stands the player south of the rig, eyes level with the middle of the block and turned
     * north onto it. The gadget casts its ray with a partial tick of nought, which reads where
     * the player was and looked a tick ago, so both the now and the before are set.
     */
    private static void look(GameTestHelper helper, ServerPlayer player, BlockPos block) {
        BlockPos at = helper.absolutePos(block);
        BlockPos from = helper.absolutePos(new BlockPos(block.getX(), block.getY(), 4));
        player.moveTo(at.getX() + 0.5, at.getY() + 0.5 - player.getEyeHeight(), from.getZ() + 0.5, 180.0F, 0.0F);
        player.setYHeadRot(180.0F);
        player.yHeadRotO = 180.0F;
    }

    /**
     * The pad on the north face of the pad block at the spot, which shows that plate and no
     * other; null, with what is there instead written down, where a tool did not lay that.
     */
    private static @Nullable PadFace thePadAt(GameTestHelper helper, BlockPos spot, String tool, List<String> wrong) {
        BlockState state = helper.getBlockState(spot);
        if (!state.is(ModBlocks.LOGIC_PAD.get())) {
            wrong.add(tool + " laid no pad at " + spot + ": " + BuiltInRegistries.BLOCK.getKey(state.getBlock()) + " is there");
            return null;
        }
        if (!Objects.equals(shown(state), EnumSet.of(Direction.NORTH))) {
            wrong.add("the pad block " + tool + " laid at " + spot + " shows " + shown(state) + ", not its north plate alone");
        }
        PadFace pad = helper.getLevel().getBlockEntity(helper.absolutePos(spot)) instanceof LogicPadBlockEntity padBlock
                ? padBlock.face(Direction.NORTH)
                : null;
        if (pad == null) {
            wrong.add("the pad block " + tool + " laid at " + spot + " shows a plate and holds no pad for it");
        }
        return pad;
    }

    @SuppressWarnings("unchecked")
    private static <T> DataComponentType<T> component(String id) {
        return (DataComponentType<T>) BuiltInRegistries.DATA_COMPONENT_TYPE.getOptional(ResourceLocation.parse(id))
                .orElseThrow(() -> new GameTestAssertException("no data component " + id));
    }
}
