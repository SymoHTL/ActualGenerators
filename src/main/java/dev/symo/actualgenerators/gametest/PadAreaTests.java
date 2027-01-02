package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.gametest.StandInSystem.WayIn;
import dev.symo.actualgenerators.item.ConfigCardItem;
import dev.symo.actualgenerators.item.FilterItem;
import dev.symo.actualgenerators.item.LinkUpgradeItem;
import dev.symo.actualgenerators.item.PadArea;
import dev.symo.actualgenerators.logistics.FilterContents;
import dev.symo.actualgenerators.logistics.LinkNetworkManager;
import dev.symo.actualgenerators.logistics.LogicPadBlock;
import dev.symo.actualgenerators.logistics.NamePattern;
import dev.symo.actualgenerators.logistics.PadAction;
import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.logistics.PadRun;
import dev.symo.actualgenerators.logistics.PadSnapshot;
import dev.symo.actualgenerators.logistics.PadSurvey;
import dev.symo.actualgenerators.logistics.Sharing;
import dev.symo.actualgenerators.machine.RedstoneMode;
import dev.symo.actualgenerators.machine.RelativeSide;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.menu.CostText;
import dev.symo.actualgenerators.menu.LogicPadMenu;
import dev.symo.actualgenerators.menu.PadAreaMenu;
import dev.symo.actualgenerators.menu.PadAreaWindowText;
import dev.symo.actualgenerators.menu.WindowAnswer;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModDataComponents;
import dev.symo.actualgenerators.registry.ModItems;
import com.mojang.logging.LogUtils;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.function.Consumer;

import static dev.symo.actualgenerators.gametest.ForeignInventoryTests.behindAPad;
import static dev.symo.actualgenerators.gametest.LogicPadTests.ITEMS;
import static dev.symo.actualgenerators.gametest.LogicPadTests.NEAR;
import static dev.symo.actualgenerators.gametest.LogicPadTests.NEAR_PAD;
import static dev.symo.actualgenerators.gametest.LogicPadTests.SOURCE;
import static dev.symo.actualgenerators.gametest.LogicPadTests.SOURCE_PAD;
import static dev.symo.actualgenerators.gametest.LogicPadTests.barrel;
import static dev.symo.actualgenerators.gametest.LogicPadTests.count;
import static dev.symo.actualgenerators.gametest.LogicPadTests.face;
import static dev.symo.actualgenerators.gametest.LogicPadTests.heard;
import static dev.symo.actualgenerators.gametest.LogicPadTests.items;
import static dev.symo.actualgenerators.gametest.LogicPadTests.linkAll;
import static dev.symo.actualgenerators.gametest.LogicPadTests.manager;
import static dev.symo.actualgenerators.gametest.LogicPadTests.pad;
import static dev.symo.actualgenerators.gametest.LogicPadTests.padWindow;
import static dev.symo.actualgenerators.gametest.LogicPadTests.rightClick;
import static dev.symo.actualgenerators.gametest.LogicPadTests.saidLast;
import static dev.symo.actualgenerators.gametest.LogicPadTests.testPlayer;

/**
 * One pad on many machines: a Config Card used on the first and the last of them, the window that opens, and
 * the run it starts.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class PadAreaTests {
    private static final String ARENA = "arena";
    private static final String FIELD = "field";
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String CARD = "item.actualgenerators.config_card.";
    private static final String WINDOW = "gui.actualgenerators.pad_area.";

    /** Five barrels in a row, their pads to the north. */
    static final List<BlockPos> ROW = List.of(new BlockPos(3, 2, 7), new BlockPos(4, 2, 7), new BlockPos(5, 2, 7),
            new BlockPos(6, 2, 7), new BlockPos(7, 2, 7));
    private static final BlockPos FIRST = ROW.getFirst();
    private static final BlockPos LAST = ROW.getLast();

    private PadAreaTests() {
    }

    // ------------------------------------------------------------------ the rig

    /** A pad that sends, keeps five, has a filter for gold and is called "row", on the card of a player who looks south. */
    static ServerPlayer withACard(GameTestHelper helper) {
        return withACard(helper, ItemStack.EMPTY);
    }

    /** The same with this tier upgrade in the pad the card was used on. */
    private static ServerPlayer withACard(GameTestHelper helper, ItemStack tier) {
        barrel(helper, SOURCE);
        linkAll(helper, SOURCE_PAD);
        PadFace source = face(helper, SOURCE_PAD);
        items(helper, SOURCE_PAD).setRole(true, false);
        items(helper, SOURCE_PAD).setKeep(5);
        source.filterHandler().setStackInSlot(0, goldFilter());
        source.upgradeHandler().setStackInSlot(PadFace.SLOT_TIER, tier);
        source.setLabel("row");
        ServerPlayer player = testPlayer(helper);
        player.setPos(helper.absoluteVec(new Vec3(5.5, 2.0, 3.5)));
        player.setYRot(0.0F);
        player.setItemInHand(InteractionHand.MAIN_HAND, ModItems.CONFIG_CARD.toStack());
        rightClick(helper, player, SOURCE_PAD, true);
        player.setShiftKeyDown(false);
        helper.assertTrue(card(player).has(ModDataComponents.PAD_CONFIG.get()), "the rig: the card holds the pad");
        return player;
    }

    private static FilterContents only(FilterContents.Entry entry) {
        return new FilterContents(List.of(entry));
    }

    private static ItemStack goldFilter() {
        ItemStack filter = ModItems.FILTER.toStack();
        FilterItem.setContents(filter, only(FilterContents.Entry.ofItem(new ItemStack(Items.GOLD_INGOT))));
        return filter;
    }

    static void row(GameTestHelper helper) {
        ROW.forEach(pos -> helper.setBlock(pos, Blocks.BARREL));
    }

    private static ItemStack card(ServerPlayer player) {
        return player.getMainHandItem();
    }

    private static Optional<PadArea> area(ServerPlayer player) {
        return Optional.ofNullable(card(player).get(ModDataComponents.PAD_AREA.get()));
    }

    /** Uses what is in the main hand on this side of a block, as a click does. */
    private static void click(GameTestHelper helper, ServerPlayer player, BlockPos pos, Direction side) {
        BlockPos at = helper.absolutePos(pos);
        player.gameMode.useItemOn(player, helper.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND,
                new BlockHitResult(at.getCenter().relative(side, 0.5), side, at, false));
    }

    private static PadAreaMenu window(ServerPlayer player) {
        if (player.containerMenu instanceof PadAreaMenu window) {
            return window;
        }
        throw new GameTestAssertException("the card's window did not open, there is " + player.containerMenu.getClass().getSimpleName());
    }

    /** The window over the row, by the two clicks that open it. */
    static PadAreaMenu overTheRow(GameTestHelper helper, ServerPlayer player) {
        click(helper, player, FIRST, Direction.NORTH);
        click(helper, player, LAST, Direction.NORTH);
        return window(player);
    }

    static void press(GameTestHelper helper, ServerPlayer player, int button) {
        helper.assertTrue(window(player).clickMenuButton(player, button), "the window takes button " + button + " in " + window(player).state());
    }

    /** A network of this player's, private to them. */
    private static UUID networkOf(GameTestHelper helper, ServerPlayer owner) {
        return manager(helper).create("Theirs", helper.getLevel().dimension(), owner);
    }

    static void give(ServerPlayer player, Item item, int count) {
        for (int left = count; left > 0; left -= 64) {
            player.getInventory().add(new ItemStack(item, Math.min(64, left)));
        }
    }

    private static int carried(ServerPlayer player, Item item) {
        return player.getInventory().countItem(item);
    }

    private static List<BlockPos> padsOf(GameTestHelper helper) {
        return ROW.stream().map(BlockPos::north).filter(at -> helper.getBlockState(at).is(ModBlocks.LOGIC_PAD.get())
                && LogicPadBlock.hasFace(helper.getBlockState(at), Direction.SOUTH)).toList();
    }

    private static PadFace rowPad(GameTestHelper helper, int index) {
        return face(helper, ROW.get(index).north(), Direction.SOUTH);
    }

    /** Things of this test alone: the next one stands five blocks away. */
    private static int onTheFloor(GameTestHelper helper) {
        return helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds().inflate(2)).stream()
                .mapToInt(item -> item.getItem().getCount()).sum();
    }

    /** Runs what is going on to its end, and has the window told of it as the game does every tick. */
    private static void whenOver(GameTestHelper helper, ServerPlayer player) {
        helper.assertTrue(PadRun.of(player) == null, "the run is over");
        player.containerMenu.broadcastChanges();
    }

    private static PadRun.Tally ended(ServerPlayer player) {
        return window(player).state().run().orElseThrow(() -> new GameTestAssertException("the window says nothing of the run"));
    }

    // ------------------------------------------------------------------ the corners

    /**
     * The first machine, then the last one: the window is there, says what is in the box, and has the kind and
     * the side that were clicked chosen. No barrel opened on the way.
     */
    @GameTest(template = ARENA)
    public static void aCardUsedOnTheFirstAndTheLastMachineOpensItsWindow(GameTestHelper helper) {
        row(helper);
        // Stone has nothing a pad moves, so it is no kind to choose.
        helper.setBlock(ROW.get(2), Blocks.STONE);
        ServerPlayer player = withACard(helper);
        click(helper, player, FIRST, Direction.NORTH);
        helper.assertTrue(player.containerMenu == player.inventoryMenu, "one corner opens nothing, the barrel stays shut too");
        helper.assertTrue(heard(player).contains(CARD + "corner"), "the first corner is said, and was " + heard(player));
        click(helper, player, LAST, Direction.NORTH);
        PadAreaMenu window = window(player);
        helper.assertValueEqual(area(player).flatMap(PadArea::box),
                Optional.of(BoundingBox.fromCorners(helper.absolutePos(FIRST), helper.absolutePos(LAST))), "the box on the card");
        helper.assertValueEqual(window.head().kinds(), List.of(new PadAreaMenu.Kind(Blocks.BARREL, 4)), "the kinds of block in the box");
        helper.assertValueEqual(window.head().front(), Direction.NORTH, "the side that looks at the player");
        helper.assertValueEqual(window.state().sides(), 1 << Direction.NORTH.get3DDataValue(), "the sides that are lit");
        helper.assertValueEqual(window.state().found().fresh(), 4, "pads to place");
        helper.assertValueEqual(window.head().label(), "row", "the label the window names");
        helper.assertTrue(!window.head().network().isEmpty(), "the rig: the card's pad is on a network with a name");
        helper.assertValueEqual(String.valueOf(PadAreaWindowText.network(window.head()).name()), window.head().network(), "the network the window names");
        helper.succeed();
    }

    /**
     * The corners stay on the card: used inside the box it opens the window again, used outside it starts a new
     * box, used at nothing it gives up the corners first and only then the pad, and copying a pad starts over.
     */
    @GameTest(template = ARENA)
    public static void theCornersStayOnTheCardUntilItIsUsedElsewhere(GameTestHelper helper) {
        row(helper);
        BlockPos outside = new BlockPos(5, 5, 7);
        helper.setBlock(outside, Blocks.BARREL);
        ServerPlayer player = withACard(helper);
        overTheRow(helper, player);
        player.closeContainer();
        click(helper, player, ROW.get(2), Direction.UP);
        helper.assertValueEqual(window(player).state().sides(), 1 << Direction.UP.get3DDataValue(), "opened again by its top, the sides lit");
        player.closeContainer();

        click(helper, player, outside, Direction.NORTH);
        helper.assertTrue(player.containerMenu == player.inventoryMenu, "a click outside opens nothing");
        helper.assertValueEqual(area(player), Optional.of(new PadArea(helper.getLevel().dimension(), helper.absolutePos(outside),
                Optional.empty())), "a click outside starts a new box");

        // A corner in another dimension is no corner here.
        card(player).set(ModDataComponents.PAD_AREA.get(), new PadArea(Level.NETHER, helper.absolutePos(FIRST), Optional.empty()));
        click(helper, player, LAST, Direction.NORTH);
        helper.assertValueEqual(area(player), Optional.of(new PadArea(helper.getLevel().dimension(), helper.absolutePos(LAST),
                Optional.empty())), "a corner from another dimension is started over");

        player.setPos(helper.absoluteVec(new Vec3(5.5, 8.0, 3.5)));
        player.getAttribute(Attributes.BLOCK_INTERACTION_RANGE).setBaseValue(0.5);
        ModItems.CONFIG_CARD.get().use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        helper.assertTrue(area(player).isEmpty() && card(player).has(ModDataComponents.PAD_CONFIG.get()),
                "used at nothing the card gives up its corners and keeps the pad");
        ModItems.CONFIG_CARD.get().use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        helper.assertTrue(!card(player).has(ModDataComponents.PAD_CONFIG.get()), "and with none it is blank");

        rightClick(helper, player, SOURCE_PAD, true);
        player.setShiftKeyDown(false);
        click(helper, player, FIRST, Direction.NORTH);
        rightClick(helper, player, SOURCE_PAD, true);
        helper.assertTrue(area(player).isEmpty(), "copying a pad starts the corners over");
        helper.succeed();
    }

    /** A box over the server's limit is not made, and the card says how big it would have been. */
    @GameTest(template = ARENA)
    public static void aBoxOverTheLimitIsRefusedAndSaysSo(GameTestHelper helper) {
        row(helper);
        ServerPlayer player = withACard(helper);
        PadArea far = new PadArea(helper.getLevel().dimension(), helper.absolutePos(FIRST).offset(200, 30, 200), Optional.empty());
        helper.assertTrue(far.blocksTo(helper.absolutePos(LAST)) > PadArea.mostBlocks(), "the rig: that box is over the limit");
        card(player).set(ModDataComponents.PAD_AREA.get(), far);
        click(helper, player, LAST, Direction.NORTH);
        helper.assertTrue(player.containerMenu == player.inventoryMenu, "no window opens over it");
        helper.assertValueEqual(area(player), Optional.of(far), "the first corner stays");
        helper.assertTrue(heard(player).contains(CARD + "corner.too_big"), "the card says so, and said " + heard(player));
        helper.succeed();
    }

    /** A finished box is held to the limit as well, each time it is used: a server may have lowered it since. */
    @GameTest(template = ARENA)
    public static void aFinishedBoxOverTheLimitDoesNotOpenAgain(GameTestHelper helper) {
        row(helper);
        ServerPlayer player = withACard(helper);
        BlockPos far = helper.absolutePos(FIRST).offset(200, 30, 200);
        BlockPos last = helper.absolutePos(LAST);
        card(player).set(ModDataComponents.PAD_AREA.get(), new PadArea(helper.getLevel().dimension(), far, Optional.of(last)));
        click(helper, player, LAST, Direction.NORTH);
        helper.assertTrue(player.containerMenu == player.inventoryMenu, "no window opens over it");
        helper.assertTrue(heard(player).contains(CARD + "corner.too_big"), "the card says so, and said " + heard(player));
        helper.assertValueEqual(area(player), Optional.of(new PadArea(helper.getLevel().dimension(), far, Optional.empty())), "the first corner stays");
        helper.succeed();
    }

    /**
     * What a card or the clipboard carries is small enough to be sent: a client that gets 2 MiB of such a tag is thrown out,
     * with everybody who sees the card. A pad over that is not copied, and says so.
     */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void aPadWithTooMuchInItsFiltersIsNotCopied(GameTestHelper helper) {
        ServerPlayer player = withACard(helper);
        PadSnapshot small = card(player).get(ModDataComponents.PAD_CONFIG.get());
        PadFace source = face(helper, SOURCE_PAD);
        List<FilterContents.Entry> entries = new ArrayList<>();
        for (int index = 0; index < FilterContents.MAX_ENTRIES; index++) {
            entries.add(FilterContents.Entry.ofName(NamePattern.of("a long name to look for that nothing in the game will ever have " + index)));
        }
        ItemStack full = ModItems.FILTER.toStack();
        FilterItem.setContents(full, new FilterContents(entries));
        PadSnapshot last = small;
        int filters = 0;
        for (PadSnapshot next = small; next.fitsOnACard() && filters < PadFace.FILTER_SLOTS; next = PadSnapshot.of(source)) {
            last = next;
            source.filterHandler().setStackInSlot(filters++, full.copy());
        }
        helper.assertTrue(!PadSnapshot.of(source).fitsOnACard(), "the rig: " + filters + " filters full of names are too much");
        ByteBuf wire = Unpooled.buffer();
        PadSnapshot.STREAM_CODEC.encode(wire, last);
        LOGGER.info("[size] the most a card takes: {} filters of {} names, {} bytes on the wire", filters - 1, FilterContents.MAX_ENTRIES, wire.readableBytes());
        helper.assertValueEqual(PadSnapshot.STREAM_CODEC.decode(wire), last, "the biggest that is copied, sent and read");

        rightClick(helper, player, SOURCE_PAD, true);
        player.setShiftKeyDown(false);
        helper.assertValueEqual(card(player).get(ModDataComponents.PAD_CONFIG.get()), small, "the card keeps what it had");
        helper.assertTrue(heard(player).contains(PadSnapshot.TOO_BIG_MESSAGE), "it says why, and said " + heard(player));
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        rightClick(helper, player, SOURCE_PAD, false);
        LogicPadMenu window = padWindow(helper, player);
        window.clickMenuButton(player, LogicPadMenu.BUTTON_EXPORT);
        helper.assertValueEqual(window.answer(), WindowAnswer.TOO_BIG, "what the window says to Export");
        helper.assertValueEqual(Collections.frequency(heard(player), PadSnapshot.TOO_BIG_MESSAGE), 1, "how often it was said over the hotbar");
        helper.succeed();
    }

    /** The settings of a pad on a network that is not the player's go on nowhere, one at a time or many at once. */
    @GameTest(template = ARENA)
    public static void aCardOffSomebodyElsesNetworkSetsNoCorner(GameTestHelper helper) {
        row(helper);
        ServerPlayer owner = withACard(helper);
        ServerPlayer stranger = testPlayer(helper, "ag-stranger");
        manager(helper).leave(face(helper, SOURCE_PAD));
        UUID theirs = networkOf(helper, owner);
        manager(helper).join(face(helper, SOURCE_PAD), theirs, owner);
        stranger.setItemInHand(InteractionHand.MAIN_HAND, card(owner).copy());
        card(stranger).set(ModDataComponents.PAD_CONFIG.get(), PadSnapshot.of(face(helper, SOURCE_PAD)));
        helper.assertTrue(!manager(helper).canAccess(theirs, stranger), "the rig: the network is not the stranger's");
        click(helper, stranger, FIRST, Direction.NORTH);
        helper.assertTrue(area(stranger).isEmpty() && heard(stranger).contains(PadSnapshot.LOCKED_MESSAGE),
                "no corner is set and it is said why: " + heard(stranger));
        helper.succeed();
    }

    // ------------------------------------------------------------------ what the window counts

    /** Free spots, pads that stand there, the card's own among them, and spots with no room, each on its own. */
    @GameTest(template = ARENA)
    public static void theWindowCountsWhatStandsBesideTheMachines(GameTestHelper helper) {
        row(helper);
        ServerPlayer player = withACard(helper);
        UUID network = face(helper, SOURCE_PAD).networkId();
        pad(helper, ROW.get(0).north(), Direction.SOUTH);
        manager(helper).join(rowPad(helper, 0), network);
        pad(helper, ROW.get(1).north(), Direction.SOUTH);
        helper.setBlock(ROW.get(2).north(), Blocks.STONE);
        // Grass and water are no obstacle, as for a hand.
        helper.setBlock(ROW.get(3).north(), Blocks.WATER);
        give(player, ModItems.LOGIC_PAD.get(), 64);
        give(player, ModItems.FILTER.get(), 64);
        PadAreaMenu window = overTheRow(helper, player);
        PadSurvey.Result found = window.state().found();
        helper.assertValueEqual(found.fresh(), 2, "pads to place");
        helper.assertValueEqual(found.standing(), 2, "pads that stand there");
        helper.assertValueEqual(found.own(), 1, "of them on the card's network");
        helper.assertValueEqual(found.blocked(), 1, "machines without room");
        helper.assertValueEqual(found.costs().stream().map(PadSurvey.Cost::needed).toList(), List.of(2, 2), "pads and filters it takes");

        press(helper, player, PadAreaMenu.BUTTON_ALSO);
        found = window(player).state().found();
        helper.assertValueEqual(found.jobs(), 4, "what is done with the pads there set up too");
        helper.assertValueEqual(found.costs().stream().map(PadSurvey.Cost::needed).toList(), List.of(2, 4), "pads and filters that takes");

        press(helper, player, PadAreaMenu.BUTTON_SIDE_BASE + Direction.UP.get3DDataValue());
        helper.assertValueEqual(window(player).state().found().fresh(), 7, "pads to place with the tops lit too");
        press(helper, player, PadAreaMenu.BUTTON_SIDE_BASE + Direction.UP.get3DDataValue());
        press(helper, player, PadAreaMenu.BUTTON_SIDE_BASE + Direction.NORTH.get3DDataValue());
        helper.assertTrue(window(player).state().sides() == 0 && !window(player).canPlace() && !window(player).canTakeOff()
                && !window(player).showsAlso(), "with no side lit there is no button to press");
        helper.succeed();
    }

    /** How far the network's middle would move is worked out before anything is placed, over old pads and new ones. */
    @GameTest(template = ARENA)
    public static void padsThatWouldBeOutOfReachAreCountedOldOnesToo(GameTestHelper helper) {
        withACard(helper);
        UUID network = face(helper, SOURCE_PAD).networkId();
        GlobalPos near = GlobalPos.of(helper.getLevel().dimension(), helper.absolutePos(FIRST));
        GlobalPos far = GlobalPos.of(helper.getLevel().dimension(), helper.absolutePos(FIRST).offset(200, 0, 0));
        helper.assertValueEqual(manager(helper).outOfReach(network, List.of(near)), 0, "out of reach with one more beside the rest");
        helper.assertValueEqual(manager(helper).outOfReach(network, List.of(far)), 2, "out of reach with one two hundred blocks away, the old one too");
        helper.succeed();
    }

    /** Two barrels in two corners of the field, the far one full and sending to the other; their network. */
    private static UUID cornerToCorner(GameTestHelper helper, BlockPos corner, BlockPos far) {
        barrel(helper, corner.north());
        Container full = barrel(helper, far.north());
        for (int slot = 0; slot < full.getContainerSize(); slot++) {
            full.setItem(slot, new ItemStack(Items.COBBLESTONE, 64));
        }
        linkAll(helper, corner, far);
        items(helper, corner).setRole(true, false);
        items(helper, far).setRole(false, true);
        items(helper, far).setRedstoneMode(PadAction.OUT, RedstoneMode.ALWAYS);
        return face(helper, corner).networkId();
    }

    /**
     * Where pads come and go many at a time the network's middle follows a moment later
     * ({@code LinkNetworkManager.quietly}), and the lists of who sends and who receives were made before
     * it did: a pad the new middle reaches stood still for good, and one it does not reach went on.
     * Mutation: {@code recenter} tells the pads alone.
     */
    @GameTest(template = FIELD, timeoutTicks = 400)
    public static void whoIsInReachFollowsAMiddleThatMovesLater(GameTestHelper helper) {
        BlockPos corner = new BlockPos(1, 1, 2);
        BlockPos beside = new BlockPos(3, 1, 2);
        BlockPos far = new BlockPos(21, 1, 21);
        barrel(helper, beside.north());
        UUID network = cornerToCorner(helper, corner, far);
        LinkNetworkManager manager = manager(helper);
        int[] sent = {0};
        List<String> wrong = new ArrayList<>();
        helper.startSequence()
                .thenIdle(40)
                .thenExecute(() -> {
                    helper.assertTrue(count(helper, corner.north(), Items.COBBLESTONE) > 0, "the rig: from corner to corner it moves");
                    manager.quietly(() -> manager.join(face(helper, beside), network));
                })
                .thenIdle(40)
                .thenExecute(() -> {
                    helper.assertTrue(!face(helper, far).inReach(), "the rig: with one more in the corner the far pad is out of reach");
                    sent[0] = count(helper, corner.north(), Items.COBBLESTONE);
                })
                .thenIdle(60)
                .thenExecute(() -> {
                    int now = count(helper, corner.north(), Items.COBBLESTONE);
                    if (now != sent[0]) {
                        wrong.add("a pad the new middle does not reach sent " + (now - sent[0]));
                    }
                    sent[0] = now;
                    manager.quietly(() -> manager.leave(face(helper, beside)));
                })
                .thenIdle(80)
                .thenExecute(() -> {
                    helper.assertTrue(face(helper, far).inReach(), "the rig: without it the far pad is in reach again");
                    if (count(helper, corner.north(), Items.COBBLESTONE) == sent[0]) {
                        wrong.add("a pad the new middle reaches sends nothing");
                    }
                    helper.assertTrue(wrong.isEmpty(), "after the middle moved: " + wrong);
                })
                .thenSucceed();
    }

    /** The same after the config's own range changed with the world running. Mutation: {@code followTheConfig} does nothing. */
    @GameTest(template = FIELD, batch = "link_base_range", timeoutTicks = 400)
    public static void whoIsInReachFollowsTheConfig(GameTestHelper helper) {
        BlockPos corner = new BlockPos(1, 1, 2);
        BlockPos far = new BlockPos(21, 1, 21);
        int before = ServerConfig.LINK_BASE_RANGE.get();
        int[] sent = {0, 0, 0};
        cornerToCorner(helper, corner, far);
        baseRange(8);
        helper.startSequence()
                .thenIdle(60)
                .thenExecute(() -> {
                    sent[0] = count(helper, corner.north(), Items.COBBLESTONE);
                    baseRange(16);
                })
                .thenIdle(60)
                .thenExecute(() -> {
                    sent[1] = count(helper, corner.north(), Items.COBBLESTONE);
                    baseRange(8);
                })
                .thenIdle(60)
                .thenExecute(() -> {
                    sent[2] = count(helper, corner.north(), Items.COBBLESTONE);
                    baseRange(before);
                    helper.assertValueEqual(sent[0], 0, "sent with a range of 8, 13.8 blocks from the middle");
                    helper.assertTrue(sent[1] > 0, "with a range of 16 the pads send without another touch");
                    helper.assertTrue(sent[2] <= sent[1] + 8, "and with 8 again they stop: " + sent[1] + ", then " + sent[2]);
                })
                .thenSucceed();
    }

    private static void baseRange(int blocks) {
        ServerConfig.LINK_BASE_RANGE.set(blocks);
        ServerConfig.invalidate();
    }

    // ------------------------------------------------------------------ placing

    /** Every machine gets a pad set up as the card holds it, and each is paid: a pad, a blank Filter. */
    @GameTest(template = ARENA)
    public static void everyMachineInTheBoxGetsThePadOnTheCard(GameTestHelper helper) {
        row(helper);
        ServerPlayer player = withACard(helper);
        give(player, ModItems.LOGIC_PAD.get(), 6);
        give(player, ModItems.FILTER.get(), 7);
        overTheRow(helper, player);
        press(helper, player, PadAreaMenu.BUTTON_PLACE);
        helper.assertTrue(window(player).state().running() && !window(player).canPlace(), "while it runs there is no second Place");
        helper.startSequence()
                .thenIdle(3)
                .thenExecute(() -> {
                    whenOver(helper, player);
                    helper.assertValueEqual(padsOf(helper).size(), 5, "machines with a pad");
                    for (int index = 0; index < ROW.size(); index++) {
                        PadFace pad = rowPad(helper, index);
                        helper.assertValueEqual(pad.networkId(), face(helper, SOURCE_PAD).networkId(), "the network of pad " + index);
                        helper.assertValueEqual(pad.link(ITEMS, TransferKind.ITEM).keep(PadAction.IN), 5, "the Keep of pad " + index);
                        helper.assertValueEqual(pad.label(), "row", "the label of pad " + index);
                        helper.assertValueEqual(FilterItem.contents(pad.filterHandler().getStackInSlot(0)),
                                FilterItem.contents(goldFilter()), "the filter of pad " + index);
                    }
                    helper.assertValueEqual(carried(player, ModItems.LOGIC_PAD.get()), 1, "pads left of six");
                    helper.assertValueEqual(carried(player, ModItems.FILTER.get()), 2, "filters left of seven");
                    helper.assertValueEqual(ended(player).done(), 5, "pads the window says were placed");
                    helper.assertTrue(!saidLast(player).contains(WINDOW + "placed"), "the window says it, and the line over the hotbar behind it says it too");
                    helper.assertValueEqual(window(player).state().found().own(), 5, "pads there afterwards");
                })
                .thenSucceed();
    }

    /**
     * A pad without its filter would move everything: where the filters run out the run ends, and no half pad is
     * left. A filter somebody has set is never taken for a blank one.
     */
    @GameTest(template = ARENA)
    public static void onlyWholePadsArePlaced(GameTestHelper helper) {
        row(helper);
        ServerPlayer player = withACard(helper);
        give(player, ModItems.LOGIC_PAD.get(), 5);
        give(player, ModItems.FILTER.get(), 3);
        ItemStack set = ModItems.FILTER.toStack();
        FilterItem.setContents(set, only(FilterContents.Entry.ofItem(new ItemStack(Items.DIAMOND))));
        player.getInventory().add(set.copy());
        overTheRow(helper, player);
        PadSurvey.Result found = window(player).state().found();
        helper.assertTrue(found.jobs() == 5 && found.payable() == 3, "it says there is enough for three of five, and says " + found);
        press(helper, player, PadAreaMenu.BUTTON_PLACE);
        helper.startSequence()
                .thenIdle(3)
                .thenExecute(() -> {
                    whenOver(helper, player);
                    helper.assertValueEqual(padsOf(helper).size(), 3, "pads placed with three filters");
                    helper.assertValueEqual(carried(player, ModItems.LOGIC_PAD.get()), 2, "pads left");
                    helper.assertTrue(player.getInventory().contains(stack -> ItemStack.matches(stack, set)), "the filter set for diamonds is still there");
                    helper.assertTrue(ended(player).end() == PadRun.End.SHORT && ended(player).lacked().is(ModItems.FILTER.get()),
                            "it says what ran out: " + ended(player));
                    helper.assertTrue(!window(player).canPlace(), "with nothing to pay with there is no Place");
                    List<BlockPos> all = new ArrayList<>(padsOf(helper));
                    all.add(SOURCE_PAD);
                    Vec3 middle = all.stream().map(at -> helper.absolutePos(at).getCenter()).reduce(Vec3.ZERO, Vec3::add).scale(1.0 / all.size());
                    helper.assertTrue(middle.distanceTo(face(helper, SOURCE_PAD).networkCenter()) < 0.01,
                            "a run that ends short leaves the network's middle where its pads are");
                })
                .thenSucceed();
    }

    /** An upgrade on the card is a part of the pad as its filter is: each is paid for and fitted, there is no pad without one, and Take Off gives them back. */
    @GameTest(template = ARENA)
    public static void anUpgradeOnTheCardIsPaidForFittedAndGivenBack(GameTestHelper helper) {
        row(helper);
        Item upgrade = ModItems.GOLD_TIER_UPGRADE.get();
        ServerPlayer player = withACard(helper, new ItemStack(upgrade));
        give(player, ModItems.LOGIC_PAD.get(), 5);
        give(player, ModItems.FILTER.get(), 5);
        for (int one = 0; one < 3; one++) {
            give(player, upgrade, 1);
        }
        overTheRow(helper, player);
        helper.assertValueEqual(window(player).state().found().payable(), 3, "pads there is enough for with three upgrades");
        press(helper, player, PadAreaMenu.BUTTON_PLACE);
        helper.startSequence()
                .thenIdle(3)
                .thenExecute(() -> {
                    whenOver(helper, player);
                    helper.assertValueEqual(padsOf(helper).size(), 3, "pads placed with three upgrades");
                    for (int index = 0; index < ROW.size(); index++) {
                        if (padsOf(helper).contains(ROW.get(index).north())) {
                            helper.assertTrue(rowPad(helper, index).upgradeHandler().getStackInSlot(PadFace.SLOT_TIER).is(upgrade), "pad " + index + " has the upgrade");
                        }
                    }
                    helper.assertValueEqual(carried(player, upgrade), 0, "upgrades left");
                    helper.assertValueEqual(carried(player, ModItems.LOGIC_PAD.get()), 2, "pads left");
                    helper.assertValueEqual(carried(player, ModItems.FILTER.get()), 2, "filters left");
                    helper.assertTrue(ended(player).end() == PadRun.End.SHORT && ended(player).lacked().is(upgrade), "it says what ran out: " + ended(player));
                    press(helper, player, PadAreaMenu.BUTTON_TAKE_OFF);
                })
                .thenIdle(3)
                .thenExecute(() -> {
                    whenOver(helper, player);
                    helper.assertValueEqual(padsOf(helper).size(), 0, "pads left on the machines");
                    helper.assertValueEqual(carried(player, upgrade), 3, "upgrades back in the inventory");
                    helper.assertValueEqual(onTheFloor(helper), 0, "things on the floor");
                })
                .thenSucceed();
    }

    /** Whoever builds in creative pays nothing and gets nothing back, as with every block. */
    @GameTest(template = ARENA)
    public static void creativePaysNothing(GameTestHelper helper) {
        row(helper);
        ServerPlayer player = withACard(helper);
        player.getAbilities().instabuild = true;
        overTheRow(helper, player);
        press(helper, player, PadAreaMenu.BUTTON_PLACE);
        helper.startSequence()
                .thenIdle(3)
                .thenExecute(() -> {
                    whenOver(helper, player);
                    helper.assertValueEqual(padsOf(helper).size(), 5, "pads placed out of an empty inventory");
                    press(helper, player, PadAreaMenu.BUTTON_TAKE_OFF);
                })
                .thenIdle(3)
                .thenExecute(() -> {
                    whenOver(helper, player);
                    helper.assertValueEqual(padsOf(helper).size(), 0, "pads left after Take Off");
                    helper.assertValueEqual(carried(player, ModItems.LOGIC_PAD.get()), 0, "pads in the inventory");
                    helper.assertValueEqual(onTheFloor(helper), 0, "things on the floor");
                })
                .thenSucceed();
    }

    /**
     * What the inventory lacks comes out of the ME or Refined Storage system a pad of the card's network stands
     * on, and not on a Public network: anybody may hold a card of that one.
     */
    @GameTest(template = ARENA)
    public static void whatTheInventoryLacksComesOutOfTheNetworksSystem(GameTestHelper helper) {
        row(helper);
        ServerPlayer player = withACard(helper);
        StandInSystem system = new StandInSystem(10_000).with(ModItems.LOGIC_PAD.toStack(), 3).with(ModItems.FILTER.toStack(), 9);
        behindAPad(helper, NEAR, new WayIn(system));
        UUID network = face(helper, SOURCE_PAD).networkId();
        manager(helper).join(face(helper, NEAR_PAD), network);
        manager(helper).claim(network, player);
        give(player, ModItems.LOGIC_PAD.get(), 2);
        helper.startSequence()
                .thenIdle(5)
                .thenExecute(() -> {
                    helper.assertTrue(manager(helper).share(network, player, Sharing.PUBLIC), "the rig: the network is Public");
                    overTheRow(helper, player);
                    helper.assertValueEqual(window(player).state().found().payable(), 0, "pads a Public network's system pays for");
                    helper.assertTrue(manager(helper).share(network, player, Sharing.PRIVATE), "the rig: the network is private again");
                    click(helper, player, FIRST, Direction.NORTH);
                    PadSurvey.Result found = window(player).state().found();
                    helper.assertValueEqual(found.payable(), 5, "pads there is enough for with the system");
                    helper.assertTrue(found.costs().getFirst().carried() == 2 && found.costs().getFirst().stored() == 3,
                            "the window tells the two apart: " + found.costs());
                    press(helper, player, PadAreaMenu.BUTTON_PLACE);
                })
                .thenIdle(3)
                .thenExecute(() -> {
                    whenOver(helper, player);
                    helper.assertValueEqual(padsOf(helper).size(), 5, "pads placed");
                    helper.assertValueEqual(carried(player, ModItems.LOGIC_PAD.get()), 0, "pads left with the player");
                    helper.assertValueEqual(system.holds(ModItems.LOGIC_PAD.toStack()), 0L, "pads left in the system");
                    helper.assertValueEqual(system.holds(ModItems.FILTER.toStack()), 4L, "filters left in the system of nine");
                })
                .thenSucceed();
    }

    /**
     * A system pays for a run as long as its pad is on the card's network: its owner takes the pad away while the run
     * goes, and nothing more comes out of it.
     */
    @GameTest(template = ARENA)
    public static void aSystemTakenOffTheNetworkPaysNoMore(GameTestHelper helper) {
        row(helper);
        ServerPlayer player = withACard(helper);
        StandInSystem system = new StandInSystem(10_000).with(ModItems.LOGIC_PAD.toStack(), 9).with(ModItems.FILTER.toStack(), 9);
        behindAPad(helper, NEAR, new WayIn(system));
        UUID network = face(helper, SOURCE_PAD).networkId();
        manager(helper).join(face(helper, NEAR_PAD), network);
        manager(helper).claim(network, player);
        give(player, ModItems.LOGIC_PAD.get(), 2);
        give(player, ModItems.FILTER.get(), 5);
        helper.startSequence()
                .thenIdle(5)
                .thenExecute(() -> {
                    overTheRow(helper, player);
                    helper.assertValueEqual(window(player).state().found().payable(), 5, "the rig: pads there is enough for with the system");
                    press(helper, player, PadAreaMenu.BUTTON_PLACE);
                    manager(helper).leave(face(helper, NEAR_PAD));
                })
                .thenIdle(3)
                .thenExecute(() -> {
                    whenOver(helper, player);
                    helper.assertValueEqual(system.holds(ModItems.LOGIC_PAD.toStack()), 9L, "pads in a system that is on the network no more");
                    helper.assertValueEqual(ended(player).end() + " after " + padsOf(helper).size(), PadRun.End.SHORT + " after 2",
                            "how the run ends once the player's own two pads are placed");
                })
                .thenSucceed();
    }

    /** What lies in a system and does not come out of it is not there to pay with, and the window does not say it is. */
    @GameTest(template = ARENA)
    public static void whatASystemOnlyTakesInPaysForNoPad(GameTestHelper helper) {
        paidWithTwoAndASystemThat(helper, system -> system.insertOnly = true, 2);
    }

    /** A system that says it would give and then does not: the run stops short, and the pad nobody paid for is gone again. */
    @GameTest(template = ARENA)
    public static void aSystemThatDoesNotGiveAfterAllPaysForNoPad(GameTestHelper helper) {
        paidWithTwoAndASystemThat(helper, system -> system.breaksItsWord = true, 5);
    }

    /** Five machines, a player with three pads and two filters, and a system with plenty of both that gives none. */
    private static void paidWithTwoAndASystemThat(GameTestHelper helper, Consumer<StandInSystem> keepsAll, int promised) {
        boolean promises = promised > 2;
        row(helper);
        ServerPlayer player = withACard(helper);
        StandInSystem system = new StandInSystem(10_000).with(ModItems.LOGIC_PAD.toStack(), 9).with(ModItems.FILTER.toStack(), 9);
        keepsAll.accept(system);
        behindAPad(helper, NEAR, new WayIn(system));
        UUID network = face(helper, SOURCE_PAD).networkId();
        manager(helper).join(face(helper, NEAR_PAD), network);
        manager(helper).claim(network, player);
        give(player, ModItems.LOGIC_PAD.get(), 3);
        give(player, ModItems.FILTER.get(), 2);
        helper.startSequence()
                .thenIdle(5)
                .thenExecute(() -> {
                    overTheRow(helper, player);
                    helper.assertValueEqual(window(player).state().found().payable(), promised, "pads the window says there is enough for");
                    press(helper, player, PadAreaMenu.BUTTON_PLACE);
                })
                .thenIdle(3)
                .thenExecute(() -> {
                    whenOver(helper, player);
                    PadRun.Tally tally = ended(player);
                    helper.assertTrue(tally.end() == PadRun.End.SHORT && tally.lacked().is(ModItems.FILTER.get()), "the run ends for want of a filter: " + tally);
                    helper.assertValueEqual(padsOf(helper).size(), 2, "pads placed with what the player had");
                    helper.assertValueEqual(tally.done(), 2, "pads the window says were placed");
                    helper.assertValueEqual(carried(player, ModItems.LOGIC_PAD.get()), 1, "pads left with the player");
                    helper.assertValueEqual(carried(player, ModItems.FILTER.get()), 0, "filters left with the player");
                    helper.assertValueEqual(system.holds(ModItems.LOGIC_PAD.toStack()), 9L, "pads in the system");
                    helper.assertValueEqual(onTheFloor(helper), 0, "things on the floor");
                    // Now nothing but pads that stand there: free spots would come first, and end the run before it got to them.
                    for (int index = 2; index < ROW.size(); index++) {
                        pad(helper, ROW.get(index).north(), Direction.SOUTH);
                    }
                    press(helper, player, PadAreaMenu.BUTTON_ALSO);
                    helper.assertValueEqual(window(player).clickMenuButton(player, PadAreaMenu.BUTTON_PLACE), promises, "whether there is anything to place with");
                })
                .thenIdle(3)
                .thenExecute(() -> {
                    whenOver(helper, player);
                    for (int index = 2; index < ROW.size(); index++) {
                        PadFace blank = rowPad(helper, index);
                        helper.assertTrue(blank.networkId() == null && blank.link(ITEMS, TransferKind.ITEM).keep(PadAction.IN) == 0
                                && blank.filterHandler().getStackInSlot(0).isEmpty(), "pad " + index + ", which stands there without a filter, is left as it is");
                    }
                    helper.assertValueEqual(carried(player, ModItems.LOGIC_PAD.get()), 1, "pads left with the player");
                })
                .thenSucceed();
    }

    /** With two systems on the network, one of them off, the other pays. */
    @GameTest(template = ARENA)
    public static void aSystemThatIsOffIsPassedOverForTheNext(GameTestHelper helper) {
        row(helper);
        ServerPlayer player = withACard(helper);
        StandInSystem off = new StandInSystem(10_000);
        off.on = false;
        StandInSystem on = new StandInSystem(10_000).with(ModItems.LOGIC_PAD.toStack(), 9).with(ModItems.FILTER.toStack(), 9);
        BlockPos second = new BlockPos(5, 1, 1);
        behindAPad(helper, NEAR, new WayIn(off));
        behindAPad(helper, second, new WayIn(on));
        UUID network = face(helper, SOURCE_PAD).networkId();
        manager(helper).join(face(helper, NEAR_PAD), network);
        manager(helper).join(face(helper, second.south()), network);
        manager(helper).claim(network, player);
        helper.startSequence()
                .thenIdle(5)
                .thenExecute(() -> {
                    overTheRow(helper, player);
                    helper.assertValueEqual(window(player).state().found().payable(), 5, "pads the system that is on pays for");
                })
                .thenSucceed();
    }

    /**
     * A claim is asked for every spot: one that is refused is counted and costs nothing, and nothing is minted
     * on the floor, on a spot of its own or beside a pad that stands there already.
     */
    @GameTest(template = ARENA)
    public static void aClaimIsAskedForEverySpotAndNothingIsMinted(GameTestHelper helper) {
        row(helper);
        ServerPlayer player = withACard(helper);
        // Behind the pad's place stands another machine with a pad in the same block.
        BlockPos shared = ROW.get(1).north();
        helper.setBlock(shared.north(), Blocks.BARREL);
        pad(helper, shared, Direction.NORTH);
        List<BlockPos> claimed = List.of(helper.absolutePos(shared), helper.absolutePos(ROW.get(3).north()));
        give(player, ModItems.LOGIC_PAD.get(), 5);
        give(player, ModItems.FILTER.get(), 5);
        overTheRow(helper, player);
        press(helper, player, PadAreaMenu.BUTTON_PLACE);
        Consumer<BlockEvent.EntityPlaceEvent> claim = event -> {
            if (claimed.contains(event.getPos())) {
                event.setCanceled(true);
            }
        };
        NeoForge.EVENT_BUS.addListener(claim);
        helper.startSequence()
                .thenIdle(3)
                .thenExecute(() -> {
                    NeoForge.EVENT_BUS.unregister(claim);
                    whenOver(helper, player);
                    helper.assertValueEqual(padsOf(helper).size(), 3, "pads placed beside two claimed spots");
                    helper.assertValueEqual(ended(player).refused(), 2, "spots the window says are not the player's");
                    helper.assertTrue(LogicPadBlock.hasFace(helper.getBlockState(shared), Direction.NORTH), "the pad that shares a claimed block is still there");
                    helper.assertValueEqual(onTheFloor(helper), 0, "things on the floor");
                    helper.assertValueEqual(carried(player, ModItems.LOGIC_PAD.get()), 2, "pads left");
                    helper.assertValueEqual(carried(player, ModItems.FILTER.get()), 2, "filters left");
                })
                .thenSucceed();
    }

    /** The Filters on the card are read once a run: every pad of it, placed or set up, holds the very same list. */
    @GameTest(template = ARENA)
    public static void aRunReadsTheCardsFiltersOnce(GameTestHelper helper) {
        row(helper);
        ServerPlayer player = withACard(helper);
        pad(helper, FIRST.north(), Direction.SOUTH);
        pad(helper, LAST.north(), Direction.SOUTH);
        give(player, ModItems.LOGIC_PAD.get(), 8);
        give(player, ModItems.FILTER.get(), 8);
        overTheRow(helper, player);
        press(helper, player, PadAreaMenu.BUTTON_ALSO);
        press(helper, player, PadAreaMenu.BUTTON_PLACE);
        helper.startSequence()
                .thenIdle(3)
                .thenExecute(() -> {
                    whenOver(helper, player);
                    helper.assertTrue(ended(player).done() == 3 && ended(player).setUp() == 2, "the rig: three were placed and two set up: " + ended(player));
                    List<FilterContents> held = new ArrayList<>();
                    for (int index = 0; index < ROW.size(); index++) {
                        held.add(FilterItem.contents(rowPad(helper, index).filterHandler().getStackInSlot(0)));
                    }
                    helper.assertTrue(held.stream().noneMatch(FilterContents::isBlank), "the rig: every pad has the card's Filter");
                    List<Integer> own = new ArrayList<>();
                    for (int index = 1; index < held.size(); index++) {
                        if (held.get(index) != held.getFirst()) {
                            own.add(index);
                        }
                    }
                    helper.assertTrue(own.isEmpty(), "the card's Filter was read anew for the pads " + own + " of a run");
                })
                .thenSucceed();
    }

    /**
     * A pad whose network was lost is the player's who placed it: counted, paid for and set up as one on no network. Somebody
     * else's is passed over. The window alone leaves both on the network they wait for.
     */
    @GameTest(template = ARENA)
    public static void aPadOnALostNetworkIsSetUpForWhoPlacedIt(GameTestHelper helper) {
        row(helper);
        ServerPlayer player = withACard(helper);
        ServerPlayer other = testPlayer(helper, "ag-other");
        LinkNetworkManager manager = manager(helper);
        for (int index = 0; index < 2; index++) {
            BlockPos at = ROW.get(index).north();
            pad(helper, at, Direction.SOUTH);
            ServerPlayer placer = index == 0 ? player : other;
            rowPad(helper, index).setPlacer(placer.getUUID());
            UUID lost = networkOf(helper, placer);
            manager.join(rowPad(helper, index), lost, placer);
            var saved = helper.getBlockEntity(at).saveWithoutMetadata(helper.getLevel().registryAccess());
            manager.leave(rowPad(helper, index));
            manager.delete(lost, placer);
            helper.getBlockEntity(at).loadWithComponents(saved, helper.getLevel().registryAccess());
        }
        give(player, ModItems.LOGIC_PAD.get(), 8);
        give(player, ModItems.FILTER.get(), 8);
        overTheRow(helper, player);
        press(helper, player, PadAreaMenu.BUTTON_ALSO);
        PadSurvey.Result found = window(player).state().found();
        helper.assertValueEqual(found.costs().stream().map(PadSurvey.Cost::needed).toList(), List.of(3, 4),
                "the pads and Filters for three new ones and the player's own whose network was lost");
        helper.assertTrue(rowPad(helper, 0).isLinked(), "to look at it in the window took the pad off the network it waits for");
        press(helper, player, PadAreaMenu.BUTTON_PLACE);
        helper.startSequence()
                .thenIdle(3)
                .thenExecute(() -> {
                    whenOver(helper, player);
                    PadRun.Tally tally = ended(player);
                    helper.assertTrue(tally.done() == 3 && tally.setUp() == 1 && tally.foreign() == 1, "the player's own is set up and the other's passed over: " + tally);
                    helper.assertValueEqual(rowPad(helper, 0).networkId(), face(helper, SOURCE_PAD).networkId(), "the network of the player's own");
                })
                .thenSucceed();
    }

    /**
     * A pad that stands there is set up only with the switch on, never on a network that is not the player's,
     * and only where they may right-click it; the last two are told apart.
     */
    @GameTest(template = ARENA)
    public static void padsThatStandThereAreSetUpOnlyWhereThePlayerMay(GameTestHelper helper) {
        row(helper);
        ServerPlayer player = withACard(helper);
        ServerPlayer other = testPlayer(helper, "ag-other");
        for (int index = 0; index < 3; index++) {
            pad(helper, ROW.get(index).north(), Direction.SOUTH);
        }
        manager(helper).join(rowPad(helper, 1), networkOf(helper, other), other);
        BlockPos claimed = helper.absolutePos(ROW.get(2).north());
        Consumer<PlayerInteractEvent.RightClickBlock> claim = event -> {
            if (event.getPos().equals(claimed)) {
                event.setCanceled(true);
            }
        };
        give(player, ModItems.LOGIC_PAD.get(), 8);
        give(player, ModItems.FILTER.get(), 8);
        overTheRow(helper, player);
        press(helper, player, PadAreaMenu.BUTTON_PLACE);
        helper.startSequence()
                .thenIdle(3)
                .thenExecute(() -> {
                    whenOver(helper, player);
                    helper.assertTrue(rowPad(helper, 0).networkId() == null && rowPad(helper, 0).link(ITEMS, TransferKind.ITEM).keep(PadAction.IN) == 0,
                            "with the switch off a pad that stands there is left as it is");
                    press(helper, player, PadAreaMenu.BUTTON_ALSO);
                    NeoForge.EVENT_BUS.addListener(claim);
                    press(helper, player, PadAreaMenu.BUTTON_PLACE);
                })
                .thenIdle(3)
                .thenExecute(() -> {
                    NeoForge.EVENT_BUS.unregister(claim);
                    whenOver(helper, player);
                    helper.assertValueEqual(rowPad(helper, 0).link(ITEMS, TransferKind.ITEM).keep(PadAction.IN), 5, "the Keep of the free pad");
                    helper.assertValueEqual(rowPad(helper, 1).link(ITEMS, TransferKind.ITEM).keep(PadAction.IN), 0, "the Keep of the pad on another player's network");
                    helper.assertValueEqual(rowPad(helper, 2).link(ITEMS, TransferKind.ITEM).keep(PadAction.IN), 0, "the Keep of the pad in a claim");
                    PadRun.Tally tally = ended(player);
                    helper.assertTrue(tally.setUp() == 3 && tally.foreign() == 1 && tally.refused() == 1, "each is counted for what it is: " + tally);
                })
                .thenSucceed();
    }

    /** Stop stops it, and so does leaving; what was done stays done. The run goes on with the window closed. */
    @GameTest(template = FIELD, timeoutTicks = 100)
    public static void aRunStopsWhenToldToOrWhenThePlayerLeaves(GameTestHelper helper) {
        for (int x = 2; x < 22; x++) {
            for (int y = 2; y < 8; y++) {
                helper.setBlock(new BlockPos(x, y, 7), Blocks.BARREL);
            }
        }
        ServerPlayer player = withACard(helper);
        player.getAbilities().instabuild = true;
        click(helper, player, new BlockPos(2, 2, 7), Direction.NORTH);
        click(helper, player, new BlockPos(21, 7, 7), Direction.NORTH);
        press(helper, player, PadAreaMenu.BUTTON_PLACE);
        int[] placed = {0};
        helper.startSequence()
                .thenIdle(2)
                .thenExecute(() -> {
                    // The window shows how far it is: a side or a kind picked meanwhile would show the box anew instead.
                    for (int button : new int[] {PadAreaMenu.BUTTON_SIDE_BASE, PadAreaMenu.BUTTON_KIND_BASE, PadAreaMenu.BUTTON_PLACE, PadAreaMenu.BUTTON_ALSO}) {
                        helper.assertFalse(window(player).clickMenuButton(player, button) || !window(player).state().running(),
                                "while the pads are being placed the window takes nothing but Stop, but it took button " + button);
                    }
                    press(helper, player, PadAreaMenu.BUTTON_STOP);
                    placed[0] = ended(player).done();
                    helper.assertTrue(placed[0] > 0 && placed[0] < 120 && ended(player).end() == PadRun.End.STOPPED,
                            "it is stopped on its way: " + ended(player));
                })
                .thenIdle(3)
                .thenExecute(() -> {
                    helper.assertValueEqual(manager(helper).padCount(face(helper, SOURCE_PAD).networkId()), placed[0] + 1, "pads on the network after Stop");
                    press(helper, player, PadAreaMenu.BUTTON_PLACE);
                    player.closeContainer();
                })
                .thenIdle(3)
                .thenExecute(() -> {
                    helper.assertTrue(manager(helper).padCount(face(helper, SOURCE_PAD).networkId()) > placed[0] + 1 && PadRun.of(player) != null,
                            "with the window closed it goes on");
                    player.setHealth(0.0F);
                })
                .thenIdle(2)
                .thenExecute(() -> {
                    helper.assertTrue(PadRun.of(player) == null, "it ends with the player");
                    helper.assertTrue(saidLast(player).contains(WINDOW + "ended.left"), "and says so: " + saidLast(player));
                })
                .thenSucceed();
    }

    /**
     * What hears of a run may change what it is at: a machine that is another block by its turn, a pad that is gone
     * as it is placed, one that is gone as it is taken off. Each is passed over, and every pad and Filter is still there.
     */
    @GameTest(template = ARENA)
    public static void whatChangesUnderARunIsPassedOver(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        row(helper);
        ServerPlayer player = withACard(helper);
        give(player, ModItems.LOGIC_PAD.get(), 5);
        give(player, ModItems.FILTER.get(), 5);
        overTheRow(helper, player);
        BlockPos takenAsPlaced = helper.absolutePos(ROW.get(2).north());
        BlockPos takenAsBroken = helper.absolutePos(ROW.get(3).north());
        Consumer<BlockEvent.EntityPlaceEvent> placing = event -> {
            if (event.getPos().equals(takenAsPlaced)) {
                level.setBlock(takenAsPlaced, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            }
        };
        Consumer<BlockEvent.BreakEvent> breaking = event -> {
            if (event.getPos().equals(takenAsBroken)) {
                level.destroyBlock(takenAsBroken, true);
            }
        };
        press(helper, player, PadAreaMenu.BUTTON_PLACE);
        helper.setBlock(ROW.get(1), Blocks.STONE);
        NeoForge.EVENT_BUS.addListener(BlockEvent.EntityPlaceEvent.class, placing);
        NeoForge.EVENT_BUS.addListener(BlockEvent.BreakEvent.class, breaking);
        helper.startSequence()
                .thenIdle(3)
                .thenExecute(() -> {
                    NeoForge.EVENT_BUS.unregister(placing);
                    whenOver(helper, player);
                    helper.assertValueEqual(padsOf(helper), List.of(ROW.get(0).north(), ROW.get(3).north(), ROW.get(4).north()), "pads after a run with two spots changed under it");
                    helper.assertTrue(ended(player).done() == 3 && ended(player).passed() == 2, "what the window says of the placing: " + ended(player));
                    everyPadAndFilter(helper, player, 3, "after the placing");
                    press(helper, player, PadAreaMenu.BUTTON_TAKE_OFF);
                })
                .thenIdle(3)
                .thenExecute(() -> {
                    NeoForge.EVENT_BUS.unregister(breaking);
                    whenOver(helper, player);
                    helper.assertValueEqual(padsOf(helper), List.of(), "pads after the taking off");
                    helper.assertValueEqual(ended(player).done(), 2, "pads the window says the run took off");
                    everyPadAndFilter(helper, player, 0, "after the taking off");
                    helper.assertValueEqual(onTheFloor(helper), 2, "things on the floor: the pad somebody else broke, and its Filter");
                })
                .thenSucceed();
    }

    /** A hand lays no pad into somebody who stands there, and a run passes the spot over: the pad and its Filter stay in the pockets. */
    @GameTest(template = ARENA)
    public static void whereSomebodyStandsNoPadIsPutIntoThem(GameTestHelper helper) {
        row(helper);
        ServerPlayer player = withACard(helper);
        give(player, ModItems.LOGIC_PAD.get(), 5);
        give(player, ModItems.FILTER.get(), 5);
        overTheRow(helper, player);
        // Close to the machine, where the plate would be.
        Vec3 there = helper.absoluteVec(Vec3.atBottomCenterOf(ROW.get(2).north()).add(0, 0, 0.24));
        ArmorStand inTheWay = new ArmorStand(helper.getLevel(), there.x, there.y, there.z);
        inTheWay.setNoGravity(true);
        helper.getLevel().addFreshEntity(inTheWay);
        press(helper, player, PadAreaMenu.BUTTON_PLACE);
        helper.startSequence()
                .thenIdle(3)
                .thenExecute(() -> {
                    whenOver(helper, player);
                    helper.assertValueEqual(padsOf(helper), List.of(ROW.get(0).north(), ROW.get(1).north(), ROW.get(3).north(), ROW.get(4).north()),
                            "pads after a run with somebody standing at the third machine");
                    helper.assertTrue(ended(player).done() == 4 && ended(player).passed() == 1, "what the window says: " + ended(player));
                    helper.assertValueEqual(carried(player, ModItems.LOGIC_PAD.get()), 1, "pads left of five");
                    helper.assertValueEqual(carried(player, ModItems.FILTER.get()), 1, "Filters left of five");
                    inTheWay.discard();
                })
                .thenSucceed();
    }

    /** Five of each came along: they are carried, on the floor or on a machine. */
    private static void everyPadAndFilter(GameTestHelper helper, ServerPlayer player, int onMachines, String when) {
        for (Item item : List.of(ModItems.LOGIC_PAD.get(), ModItems.FILTER.get())) {
            int lying = helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds().inflate(2)).stream()
                    .filter(drop -> drop.getItem().is(item)).mapToInt(drop -> drop.getItem().getCount()).sum();
            helper.assertValueEqual(carried(player, item) + lying + onMachines, 5, item + " " + when);
        }
    }

    /** The network's owner closes it while somebody else's run puts pads on it: the run stops there, and nothing is lost. */
    @GameTest(template = FIELD, timeoutTicks = 100)
    public static void aRunStopsWhenItsNetworkIsClosedToThePlayer(GameTestHelper helper) {
        for (int x = 2; x < 22; x++) {
            for (int y = 2; y < 8; y++) {
                helper.setBlock(new BlockPos(x, y, 7), Blocks.BARREL);
            }
        }
        ServerPlayer owner = withACard(helper);
        manager(helper).leave(face(helper, SOURCE_PAD));
        UUID theirs = networkOf(helper, owner);
        manager(helper).join(face(helper, SOURCE_PAD), theirs, owner);
        helper.assertTrue(manager(helper).share(theirs, owner, Sharing.PUBLIC), "the rig: the network is open to everyone");
        ServerPlayer guest = testPlayer(helper, "ag-guest");
        guest.setPos(owner.position());
        guest.setYRot(0.0F);
        guest.setItemInHand(InteractionHand.MAIN_HAND, card(owner).copy());
        card(guest).set(ModDataComponents.PAD_CONFIG.get(), PadSnapshot.of(face(helper, SOURCE_PAD)));
        give(guest, ModItems.LOGIC_PAD.get(), 120);
        give(guest, ModItems.FILTER.get(), 120);
        click(helper, guest, new BlockPos(2, 2, 7), Direction.NORTH);
        click(helper, guest, new BlockPos(21, 7, 7), Direction.NORTH);
        press(helper, guest, PadAreaMenu.BUTTON_PLACE);
        int[] placed = {0};
        helper.startSequence()
                .thenIdle(2)
                .thenExecute(() -> {
                    helper.assertTrue(PadRun.of(guest) != null, "the rig: the run is under way");
                    placed[0] = manager(helper).padCount(theirs) - 1;
                    helper.assertTrue(placed[0] > 0, "the rig: it has placed some");
                    helper.assertTrue(manager(helper).share(theirs, owner, Sharing.PRIVATE), "the rig: the network is closed again");
                })
                .thenIdle(3)
                .thenExecute(() -> {
                    helper.assertTrue(PadRun.of(guest) == null, "a run goes on onto a network that is closed to its player");
                    helper.assertValueEqual(manager(helper).padCount(theirs), 1, "pads left on the network that was closed");
                    int standing = 0;
                    for (int x = 2; x < 22; x++) {
                        for (int y = 2; y < 8; y++) {
                            standing += helper.getBlockState(new BlockPos(x, y, 6)).is(ModBlocks.LOGIC_PAD.get()) ? 1 : 0;
                        }
                    }
                    helper.assertValueEqual(standing, placed[0], "pads standing after it was closed");
                    helper.assertValueEqual(carried(guest, ModItems.LOGIC_PAD.get()), 120 - placed[0], "pads the guest still carries");
                    helper.assertValueEqual(carried(guest, ModItems.FILTER.get()), 120 - placed[0], "Filters the guest still carries");
                })
                .thenSucceed();
    }

    /** The window may have been open when the player was set to a mode that lays no blocks: no pad is laid or set up, and the window says why. */
    @GameTest(template = FIELD)
    public static void aPlayerWhoMayNotBuildAnyMoreChangesNoPads(GameTestHelper helper) {
        row(helper);
        ServerPlayer player = withACard(helper);
        give(player, ModItems.LOGIC_PAD.get(), 5);
        give(player, ModItems.FILTER.get(), 5);
        overTheRow(helper, player);
        press(helper, player, PadAreaMenu.BUTTON_PLACE);
        player.setGameMode(GameType.ADVENTURE);
        helper.startSequence()
                .thenIdle(3)
                .thenExecute(() -> {
                    whenOver(helper, player);
                    helper.assertValueEqual(padsOf(helper).size(), 0, "pads a player in adventure mode laid");
                    helper.assertValueEqual(carried(player, ModItems.LOGIC_PAD.get()), 5, "pads the player still carries");
                    helper.assertValueEqual(ended(player).refused(), 5, "spots where a player in adventure mode may not build");
                    player.setGameMode(GameType.SURVIVAL);
                    press(helper, player, PadAreaMenu.BUTTON_PLACE);
                })
                .thenIdle(3)
                .thenExecute(() -> {
                    whenOver(helper, player);
                    helper.assertValueEqual(padsOf(helper).size(), 5, "pads laid once the player may build again");
                    rowPad(helper, 0).link(ITEMS, TransferKind.ITEM).setKeep(3);
                    press(helper, player, PadAreaMenu.BUTTON_ALSO);
                    press(helper, player, PadAreaMenu.BUTTON_PLACE);
                    player.setGameMode(GameType.ADVENTURE);
                })
                .thenIdle(3)
                .thenExecute(() -> {
                    whenOver(helper, player);
                    helper.assertValueEqual(rowPad(helper, 0).link(ITEMS, TransferKind.ITEM).keep(PadAction.IN), 3, "Keep of a pad that was to be set up");
                    helper.assertValueEqual(ended(player).refused(), 5, "standing pads a player in adventure mode may not set up");
                })
                .thenSucceed();
    }

    // ------------------------------------------------------------------ taking off

    /**
     * Take Off is Place undone: every pad of the card's network on these sides comes off with all it holds, the
     * filters blank as they went in, and water stays where it was. A pad on another network stays.
     */
    @GameTest(template = ARENA)
    public static void takeOffGivesBackWhatPlaceTook(GameTestHelper helper) {
        row(helper);
        ServerPlayer player = withACard(helper);
        helper.setBlock(ROW.get(3).north(), Blocks.WATER);
        // One of the pads shares its block with a pad that is not the run's to take.
        BlockPos shared = ROW.get(1).north();
        helper.setBlock(shared.north(), Blocks.BARREL);
        pad(helper, shared, Direction.NORTH);
        pad(helper, ROW.get(4).north(), Direction.SOUTH);
        give(player, ModItems.LOGIC_PAD.get(), 4);
        give(player, ModItems.FILTER.get(), 4);
        overTheRow(helper, player);
        press(helper, player, PadAreaMenu.BUTTON_PLACE);
        helper.startSequence()
                .thenIdle(3)
                .thenExecute(() -> {
                    whenOver(helper, player);
                    helper.assertValueEqual(carried(player, ModItems.LOGIC_PAD.get()), 0, "the rig: pads left");
                    helper.assertValueEqual(window(player).state().found().own(), 4, "pads of the card's network there");
                    press(helper, player, PadAreaMenu.BUTTON_TAKE_OFF);
                })
                .thenIdle(3)
                .thenExecute(() -> {
                    whenOver(helper, player);
                    helper.assertValueEqual(padsOf(helper), List.of(ROW.get(4).north()), "the pad on no network stays, and only that");
                    helper.assertTrue(LogicPadBlock.hasFace(helper.getBlockState(shared), Direction.NORTH)
                            && !LogicPadBlock.hasFace(helper.getBlockState(shared), Direction.SOUTH), "of two pads in a block only the run's comes off");
                    helper.assertTrue(helper.getLevel().getFluidState(helper.absolutePos(ROW.get(3).north())).is(Fluids.WATER), "the water is there again");
                    helper.assertValueEqual(carried(player, ModItems.LOGIC_PAD.get()), 4, "pads back in the inventory");
                    helper.assertValueEqual(player.getInventory().items.stream().filter(stack -> stack.is(ModItems.FILTER.get())
                            && !FilterItem.isConfigured(stack)).mapToInt(ItemStack::getCount).sum(), 4, "blank filters back in the inventory");
                    helper.assertValueEqual(onTheFloor(helper), 0, "things on the floor");
                    helper.assertValueEqual(manager(helper).padCount(face(helper, SOURCE_PAD).networkId()), 1, "pads on the network");
                })
                .thenSucceed();
    }

    /** The window is the card's: it shuts when the card with this pad and these corners leaves the hand. */
    @GameTest(template = ARENA)
    public static void theWindowShutsWithoutTheCardInTheHand(GameTestHelper helper) {
        row(helper);
        ServerPlayer player = withACard(helper);
        give(player, ModItems.LOGIC_PAD.get(), 5);
        give(player, ModItems.FILTER.get(), 5);
        PadAreaMenu window = overTheRow(helper, player);
        ItemStack card = card(player);
        helper.assertTrue(window.stillValid(player), "with the card in the hand it is open");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STICK));
        helper.assertTrue(!window.stillValid(player) && !window.clickMenuButton(player, PadAreaMenu.BUTTON_PLACE), "with a stick it shuts and places nothing");
        player.setItemInHand(InteractionHand.MAIN_HAND, card);
        card.remove(ModDataComponents.PAD_AREA.get());
        helper.assertTrue(!window.stillValid(player), "and so it does without the corners");
        helper.succeed();
    }

    // ------------------------------------------------------------------ what it writes

    /** After the first corner the bar says how big the box is, from whichever corner it is drawn, and in red when it is over the limit. */
    @GameTest(template = ARENA)
    public static void theBarSaysHowBigTheBoxIsWhileYouAim(GameTestHelper helper) {
        PadArea first = new PadArea(helper.getLevel().dimension(), new BlockPos(10, 20, 30), Optional.empty());
        for (BlockPos to : List.of(new BlockPos(13, 22, 30), new BlockPos(7, 18, 30))) {
            Component line = PadAreaWindowText.aimedAt(first, to);
            helper.assertValueEqual(MachineCardTests.inEnglish(line), "4×3×1, 12 blocks. Use the card on the last machine.", "a box to " + to.toShortString());
        }
        helper.assertValueEqual(MachineCardTests.inEnglish(PadAreaWindowText.aimedAt(first, first.first())), "1×1×1, 1 block. Use the card on the last machine.", "a box of one");
        Component big = PadAreaWindowText.aimedAt(first, new BlockPos(109, 119, 129));
        helper.assertValueEqual(MachineCardTests.inEnglish(big), "Too big: 1,000,000 of 32,768 blocks", "a box over the limit");
        helper.assertTrue(big.getStyle().getColor() != null && big.getStyle().getColor().equals(net.minecraft.network.chat.TextColor.fromLegacyFormat(net.minecraft.ChatFormatting.RED)), "it is red");
        helper.succeed();
    }

    /** Every line of the window fits its place in both languages, at the most a box may hold and at the longest names. */
    @GameTest(template = ARENA)
    public static void everyLineOfTheWindowFitsItsPlace(GameTestHelper helper) {
        Map<String, String> failures = new LinkedHashMap<>();
        int[] measured = {0};
        List<ItemStack> lacked = new ArrayList<>(List.of(ModItems.LOGIC_PAD.toStack(), ModItems.FILTER.toStack()));
        BuiltInRegistries.ITEM.stream().filter(LinkUpgradeItem.class::isInstance).forEach(item -> lacked.add(new ItemStack(item)));
        helper.assertTrue(lacked.size() > 3, "the rig: the upgrades a pad takes are " + lacked);
        int[] counts = {1, 2, 2_048, 32_768};
        for (Map.Entry<String, Map<String, String>> language : MachineWindowText.languages().entrySet()) {
            PadWindowTests.LineCheck line = new PadWindowTests.LineCheck(language.getKey(), language.getValue(), PadAreaMenu.chrome(), failures, measured);
            for (String name : PadWindowTests.names(LinkNetworkManager.MAX_NAME_LENGTH)) {
                for (boolean gone : new boolean[]{false, true}) {
                    PadAreaMenu.Head head = new PadAreaMenu.Head(name, 0, gone, Optional.empty(), "", 32_768, 4_064, 32_768, Direction.NORTH, List.of());
                    line.fits(PadAreaWindowText.title(head));
                    line.fits("the network " + (gone ? "that is gone" : name.isEmpty() ? "that is none" : "by its name"), PadAreaWindowText.network(head));
                }
            }
            for (String label : PadWindowTests.names(LinkNetworkManager.MAX_LABEL_LENGTH)) {
                line.fits("the label", PadAreaWindowText.label(label));
            }
            for (int row = 0; row < PadAreaMenu.ROWS; row++) {
                for (int count : counts) {
                    PadAreaMenu.Kind kind = new PadAreaMenu.Kind(Blocks.WAXED_OXIDIZED_CUT_COPPER_STAIRS, count);
                    line.fitsAsWritten("a kind's count", PadAreaWindowText.count(row, kind));
                    line.placed("a kind's name", PadAreaWindowText.kind(row, kind));
                }
            }
            for (int index = 0; index < PadAreaMenu.COSTS; index++) {
                for (int count : counts) {
                    for (long stored : new long[]{0, count, Long.MAX_VALUE >> 1}) {
                        for (boolean endless : new boolean[]{false, true}) {
                            CostText.of(PadAreaMenu.cost(index), new PadSurvey.Cost(ModItems.FILTER.toStack(), count * PadFace.UPGRADE_SLOTS, count, stored), endless)
                                    .forEach(each -> line.fitsAsWritten("what it takes", each));
                        }
                    }
                }
            }
            for (RelativeSide side : RelativeSide.values()) {
                line.fits(PadAreaWindowText.sideLetter(side));
            }
            line.fits("Place", PadAreaWindowText.place());
            line.fits("Take Off", PadAreaWindowText.takeOff());
            line.fits("Stop", PadAreaWindowText.stop());

            List<PadAreaWindowText.Fact> facts = new ArrayList<>();
            PadAreaMenu.Head here = new PadAreaMenu.Head("Base", 0, false, Optional.empty(), "", 5, 1, 1, Direction.NORTH, List.of());
            PadAreaMenu.Head gone = new PadAreaMenu.Head("", 0, true, Optional.empty(), "", 5, 1, 1, Direction.NORTH, List.of());
            MachineCardTests.troubles().forEach(trouble -> facts.addAll(PadAreaWindowText.facts(
                    new PadAreaMenu.Head("Base", 0, false, Optional.of(trouble), "", 5, 1, 1, Direction.NORTH, List.of()), PadAreaMenu.State.EMPTY)));
            for (int count : counts) {
                // So many as they are: two numbers of five digits have no room, and the line writes those short.
                MachineCardTests.shortages(Math.min(count, 2_048)).forEach(costs -> CostText.missing(costs, false)
                        .forEach(fact -> line.fitsAsWritten("what is missing", PadAreaWindowText.fact(0, fact))));
            }
            for (int count : counts) {
                for (boolean also : new boolean[]{false, true}) {
                    for (PadSurvey.Result found : List.of(
                            new PadSurvey.Result(count, count, count, count, 2_048, count, count, count, 0, 0, false, List.of()),
                            new PadSurvey.Result(count, count, 0, count, 2_048, 0, 0, 0, count, count, false, List.of()),
                            PadSurvey.Result.NOTHING)) {
                        facts.addAll(PadAreaWindowText.facts(here, new PadAreaMenu.State(0, 1, also, found, Optional.empty())));
                        facts.addAll(PadAreaWindowText.facts(gone, new PadAreaMenu.State(0, 1, also, found, Optional.empty())));
                        facts.addAll(PadAreaWindowText.facts(here, new PadAreaMenu.State(0, 0, also, found, Optional.empty())));
                    }
                }
                for (PadRun.Job job : PadRun.Job.values()) {
                    for (PadRun.End end : PadRun.End.values()) {
                        lacked.forEach(item -> facts.addAll(PadAreaWindowText.told(new PadRun.Tally(job, end, count, count, count, count, count, count, item))));
                    }
                }
            }
            Set<String> said = new TreeSet<>();
            facts.forEach(fact -> {
                String key = ((TranslatableContents) fact.text().getContents()).getKey();
                said.add(key);
                line.fits(key, PadAreaWindowText.fact(0, fact));
            });
            helper.assertTrue(said.size() > 25, "the sweep saw " + said.size() + " kinds of line, too few to mean anything: " + said);
        }
        helper.assertTrue(failures.isEmpty(), failures.size() + " lines do not fit: " + String.join("; ", failures.values()));
        helper.succeed();
    }

    // ------------------------------------------------------------------ a paste over a wall of pads

    /** A pad in a claim and a pad on somebody else's network are two reasons, and the card says which. */
    @GameTest(template = ARENA)
    public static void aPasteSaysWhyItLeftAPadOut(GameTestHelper helper) {
        ServerPlayer player = withACard(helper);
        ServerPlayer other = testPlayer(helper, "ag-other");
        barrel(helper, NEAR);
        manager(helper).join(face(helper, NEAR_PAD), networkOf(helper, other), other);
        ConfigCardItem.applyPad(player, helper.absolutePos(SOURCE_PAD), Direction.NORTH, true);
        helper.assertTrue(saidLast(player).contains(PadAreaWindowText.FOREIGN) && !saidLast(player).contains(PadAreaWindowText.REFUSED),
                "a pad on another player's network: " + saidLast(player));
        manager(helper).leave(face(helper, NEAR_PAD));
        BlockPos claimed = helper.absolutePos(NEAR_PAD);
        Consumer<PlayerInteractEvent.RightClickBlock> claim = event -> {
            if (event.getPos().equals(claimed)) {
                event.setCanceled(true);
            }
        };
        NeoForge.EVENT_BUS.addListener(claim);
        try {
            ConfigCardItem.applyPad(player, helper.absolutePos(SOURCE_PAD), Direction.NORTH, true);
        } finally {
            NeoForge.EVENT_BUS.unregister(claim);
        }
        helper.assertTrue(saidLast(player).contains(PadAreaWindowText.REFUSED) && !saidLast(player).contains(PadAreaWindowText.FOREIGN),
                "a pad in a claim: " + saidLast(player));
        helper.succeed();
    }

    // ------------------------------------------------------------------ what it costs the server

    /**
     * [perf] Two thousand pads in one run, and what is over the limit waits for the next press. The network
     * tells its pads of their middle once a second and not once a pad.
     */
    @GameTest(template = FIELD, timeoutTicks = 600, batch = "aRunOfTwoThousandPads")
    public static void aRunOfTwoThousandPadsStaysCheap(GameTestHelper helper) {
        ServerPlayer player = withACard(helper);
        player.getAbilities().instabuild = true;
        BlockPos from = new BlockPos(0, 4, 5);
        BlockPos to = new BlockPos(23, 21, 23);
        Block box = Blocks.BARREL;
        for (BlockPos pos : BlockPos.betweenClosed(from, to)) {
            if (pos.getZ() % 2 == 1) {
                helper.getLevel().setBlock(helper.absolutePos(pos), box.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
        click(helper, player, from, Direction.NORTH);
        long start = System.nanoTime();
        click(helper, player, to, Direction.NORTH);
        long opening = System.nanoTime() - start;
        long again = Long.MAX_VALUE;
        // No more often than a player is answered in a tick (Costly), the placing below with it.
        for (int time = 0; time < 5; time++) {
            start = System.nanoTime();
            click(helper, player, to, Direction.NORTH);
            again = Math.min(again, System.nanoTime() - start);
        }
        long warm = again;
        PadSurvey.Result found = window(player).state().found();
        helper.assertTrue(found.fresh() == PadArea.mostPads() && found.later() > 0, "one press does as many as the limit says: " + found);
        press(helper, player, PadAreaMenu.BUTTON_PLACE);
        PadRun run = PadRun.of(player);
        // What every listener to the end of a server tick takes together while it goes, the pads' own passes with it.
        long[] began = {0};
        long[] worst = {0};
        long[] sum = {0};
        int[] ticks = {0};
        Consumer<ServerTickEvent.Post> before = event -> began[0] = System.nanoTime();
        Consumer<ServerTickEvent.Post> after = event -> {
            long spent = System.nanoTime() - began[0];
            worst[0] = Math.max(worst[0], spent);
            sum[0] += spent;
            ticks[0]++;
        };
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, false, ServerTickEvent.Post.class, before);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, ServerTickEvent.Post.class, after);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(PadRun.of(player) == null, "the run ends: " + run.tally()))
                .thenExecute(() -> {
                    NeoForge.EVENT_BUS.unregister(before);
                    NeoForge.EVENT_BUS.unregister(after);
                    helper.assertValueEqual(run.tally().done(), PadArea.mostPads(), "pads placed");
                    helper.assertValueEqual(manager(helper).padCount(face(helper, SOURCE_PAD).networkId()), PadArea.mostPads() + 1, "pads on the network");
                    LOGGER.info("[perf] a box of {} blocks opened in {} ms the first time and {} at best; {} pads placed in {} ticks, {} ms a tick on average, {} at worst",
                            24 * 18 * 19, opening / 1_000_000.0, warm / 1_000_000.0, run.tally().done(), ticks[0], sum[0] / 1_000_000.0 / Math.max(1, ticks[0]), worst[0] / 1_000_000.0);
                })
                .thenSucceed();
    }

    /** A client that sends the same press without end has the box looked through a few times a tick, and gets its answer on the next. */
    @GameTest(template = ARENA)
    public static void pressesWithoutEndAreLookedAtAFewTimesATick(GameTestHelper helper) {
        ServerPlayer player = withACard(helper);
        row(helper);
        PadAreaMenu window = overTheRow(helper, player);
        PadSurvey.Result first = window.state().found();
        helper.assertTrue(first.jobs() > 0, "the rig: the window finds the row, " + first);
        helper.startSequence()
                .thenIdle(1)
                .thenExecute(() -> {
                    for (int press = 0; press < 40; press++) {
                        press(helper, player, PadAreaMenu.BUTTON_SIDE_BASE + Direction.EAST.get3DDataValue());
                    }
                    helper.assertValueEqual(window.state().found(), PadSurvey.Result.NOTHING, "what the window says after 40 presses in a tick");
                })
                .thenIdle(1)
                .thenExecute(() -> {
                    window.broadcastChanges();
                    helper.assertValueEqual(window.state().found().toString(), first.toString(), "what it says a tick later");
                })
                .thenSucceed();
    }

    /** A system without an end answers with the largest number there is: what the player carries on top of it does not make that less than nothing. */
    @GameTest(template = ARENA)
    public static void aSystemWithoutAnEndPaysForEveryPad(GameTestHelper helper) {
        row(helper);
        ServerPlayer player = withACard(helper);
        StandInSystem system = new StandInSystem(Long.MAX_VALUE).with(ModItems.LOGIC_PAD.toStack(), Long.MAX_VALUE)
                .with(ModItems.FILTER.toStack(), Long.MAX_VALUE);
        behindAPad(helper, NEAR, new WayIn(system));
        UUID network = face(helper, SOURCE_PAD).networkId();
        manager(helper).join(face(helper, NEAR_PAD), network);
        manager(helper).claim(network, player);
        give(player, ModItems.LOGIC_PAD.get(), 2);
        give(player, ModItems.FILTER.get(), 1);
        helper.startSequence()
                .thenIdle(5)
                .thenExecute(() -> {
                    overTheRow(helper, player);
                    helper.assertValueEqual(window(player).state().found().payable(), 5, "pads a system without an end pays for");
                    press(helper, player, PadAreaMenu.BUTTON_PLACE);
                })
                .thenIdle(3)
                .thenExecute(() -> {
                    whenOver(helper, player);
                    helper.assertValueEqual(padsOf(helper).size(), 5, "pads placed");
                })
                .thenSucceed();
    }

    /**
     * A click into the air that the pads in one hand have no use for goes on to the other hand, and the card there was wiped by it.
     * In its own hand it is cleared one step a press: a button held down is a click every four ticks.
     */
    @GameTest(template = ARENA)
    public static void aCardIsClearedOnlyByAPressOfItsOwn(GameTestHelper helper) {
        row(helper);
        ServerPlayer player = withACard(helper);
        click(helper, player, FIRST, Direction.NORTH);
        ItemStack card = card(player);
        helper.assertTrue(card.has(ModDataComponents.PAD_AREA.get()) && card.has(ModDataComponents.PAD_CONFIG.get()), "the rig: a pad and a corner on the card");
        player.setPos(helper.absoluteVec(new Vec3(5.5, 8.0, 3.5)));
        player.getAttribute(Attributes.BLOCK_INTERACTION_RANGE).setBaseValue(0.5);
        ItemStack before = card.copy();
        player.setItemInHand(InteractionHand.OFF_HAND, card);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModBlocks.LOGIC_PAD.get(), 8));
        for (int press = 0; press < 3; press++) {
            for (InteractionHand hand : InteractionHand.values()) {
                player.gameMode.useItem(player, helper.getLevel(), player.getItemInHand(hand), hand);
            }
        }
        helper.assertTrue(ItemStack.isSameItemSameComponents(player.getOffhandItem(), before),
                "the card in the off hand after clicks into the air with pads in the other: " + player.getOffhandItem().getComponentsPatch());

        player.setItemInHand(InteractionHand.MAIN_HAND, player.getOffhandItem());
        player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        for (int tick = 0; tick < 2 * ConfigCardItem.REST_TICKS - 1; tick++) {
            if (tick % 4 == 0) {
                player.gameMode.useItem(player, helper.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND);
            }
            player.getCooldowns().tick();
            boolean rested = tick + 1 >= ConfigCardItem.REST_TICKS;
            helper.assertTrue(!card(player).has(ModDataComponents.PAD_AREA.get()), "the first click forgets the corner");
            helper.assertTrue(rested || card(player).has(ModDataComponents.PAD_CONFIG.get()), "the pad went off the card " + tick + " ticks into the same press");
        }
        helper.assertTrue(!card(player).has(ModDataComponents.PAD_CONFIG.get()), "and one after the rest clears it");
        helper.succeed();
    }
}
