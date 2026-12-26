package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.logistics.EnergyInjectorBlockEntity;
import dev.symo.actualgenerators.logistics.LinkNetworkManager;
import dev.symo.actualgenerators.logistics.LogicPadBlock;
import dev.symo.actualgenerators.logistics.LogicPadBlockEntity;
import dev.symo.actualgenerators.logistics.PadAction;
import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.logistics.PadSnapshot;
import dev.symo.actualgenerators.machine.RedstoneMode;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.menu.LogicPadMenu;
import dev.symo.actualgenerators.menu.NetworkPickerMenu;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModDataComponents;
import dev.symo.actualgenerators.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static dev.symo.actualgenerators.gametest.LogicPadTests.ITEMS;
import static dev.symo.actualgenerators.gametest.LogicPadTests.LOT;
import static dev.symo.actualgenerators.gametest.LogicPadTests.NEAR;
import static dev.symo.actualgenerators.gametest.LogicPadTests.NEAR_PAD;
import static dev.symo.actualgenerators.gametest.LogicPadTests.SOURCE;
import static dev.symo.actualgenerators.gametest.LogicPadTests.SOURCE_PAD;
import static dev.symo.actualgenerators.gametest.LogicPadTests.barrel;
import static dev.symo.actualgenerators.gametest.LogicPadTests.carry;
import static dev.symo.actualgenerators.gametest.LogicPadTests.count;
import static dev.symo.actualgenerators.gametest.LogicPadTests.face;
import static dev.symo.actualgenerators.gametest.LogicPadTests.items;
import static dev.symo.actualgenerators.gametest.LogicPadTests.linkAll;
import static dev.symo.actualgenerators.gametest.LogicPadTests.manager;
import static dev.symo.actualgenerators.gametest.LogicPadTests.placePad;
import static dev.symo.actualgenerators.gametest.LogicPadTests.rightClick;
import static dev.symo.actualgenerators.gametest.LogicPadTests.testPlayer;

/**
 * Every way a pad gets into the world other than one right click on a machine: a state another
 * mod sets (Building Gadgets copies the block state and never says who placed it), another mod's
 * own placement order (Construction Sticks asks {@code getStateForPlacement} with the face of the
 * block the player LOOKS at, which along a row of pads is the edge of the pad beside the new
 * one), a block entity's data put into a pad that already stands (a paste, {@code /data merge},
 * {@code /clone}) and a pad nobody placed being linked.
 *
 * <p>Symo, 2026-12-16: "does placing the pads work with like a building gadget/builders stick?
 * like on a big wall of machines or smth?" Until then the rigs of every other test set the state
 * and then called {@code addFace}, which is the half a gadget never does. The real tools are in
 * {@code CompatTests}, {@code -Pcompat} only.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class PadPlacementTests {
    private static final String PLATFORM = "platform";

    private PadPlacementTests() {
    }

    /**
     * A pad block's state set into the world IS a pad on every face it shows, whoever set it:
     * all 63 sets of faces out of air, then 62 changes from one set to another. A plate with no
     * pad behind it opened no window and moved nothing.
     */
    @GameTest(template = PLATFORM)
    public static void aPadStateSetIntoTheWorldIsAPadOnEveryFaceItShows(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos centre = new BlockPos(2, 3, 2);
        for (Direction direction : Direction.values()) {
            helper.setBlock(centre.relative(direction), Blocks.BARREL);
        }
        BlockPos at = helper.absolutePos(centre);
        List<String> wrong = new ArrayList<>();

        for (int mask = 1; mask < 64; mask++) {
            level.setBlockAndUpdate(at, Blocks.AIR.defaultBlockState());
            level.setBlockAndUpdate(at, padState(mask));
            Set<Direction> pads = held(level, at);
            if (!pads.equals(faces(mask))) {
                wrong.add("set out of air with plates " + faces(mask) + " it holds pads " + pads);
                continue;
            }
            LogicPadBlockEntity padBlock = (LogicPadBlockEntity) level.getBlockEntity(at);
            for (Direction direction : faces(mask)) {
                if (padBlock.passthrough(direction) == null) {
                    wrong.add("set with plates " + faces(mask) + " it has no door on the " + direction.getName() + " one");
                }
            }
        }
        helper.assertTrue(wrong.isEmpty(), "a pad block " + summary(wrong));

        level.setBlockAndUpdate(at, padState(1));
        clearTheFloor(helper);
        for (int mask = 2; mask < 64; mask++) {
            level.setBlockAndUpdate(at, padState(mask));
            Set<Direction> pads = held(level, at);
            int gone = Integer.bitCount((mask - 1) & ~mask);
            int popped = padsOnTheFloor(helper);
            clearTheFloor(helper);
            if (!pads.equals(faces(mask))) {
                wrong.add("changed from plates " + faces(mask - 1) + " to " + faces(mask) + " it holds pads " + pads);
            } else if (popped != gone) {
                wrong.add("changed from plates " + faces(mask - 1) + " to " + faces(mask) + " it lost " + gone
                        + " and dropped " + popped);
            }
        }
        helper.assertTrue(wrong.isEmpty(), "a pad block " + summary(wrong));

        level.setBlockAndUpdate(at, Blocks.AIR.defaultBlockState());
        level.setBlockAndUpdate(at, padState(Direction.NORTH));
        ServerPlayer player = testPlayer(helper, "set_into_the_world");
        player.setShiftKeyDown(false);
        player.gameMode.useItemOn(player, level, ItemStack.EMPTY, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(at), Direction.SOUTH, at, false));
        helper.assertTrue(player.containerMenu instanceof LogicPadMenu,
                "an empty hand on a plate that was set into the world opens the pad's window, but "
                        + player.containerMenu.getClass().getSimpleName());
        player.closeContainer();

        clearTheFloor(helper);
        level.setBlockAndUpdate(at, padState(63));
        level.destroyBlock(at, true);
        helper.assertValueEqual(padsOnTheFloor(helper), 6, "the pads a six-plate block set into the world drops");

        helper.assertTrue(padState(63).canSurvive(level, at), "a pad block with a block behind every plate can stay");
        helper.assertTrue(!padState(Direction.NORTH).canSurvive(level, helper.absolutePos(new BlockPos(4, 4, 4))),
                "a pad block with nothing behind its plate cannot stay, so a gadget lays none there and charges none");
        helper.succeed();
    }

    /**
     * A pad aimed BY HAND at the edge of the plate beside its spot goes on the block behind its
     * own spot, facing as that plate does: a row along a wall goes on by clicking along the row.
     */
    @GameTest(template = PLATFORM)
    public static void aPadAimedByHandAtThePlateBesideItGoesOnTheBlockBehindItsOwnSpot(GameTestHelper helper) {
        BlockPos first = new BlockPos(1, 2, 1);
        BlockPos second = new BlockPos(2, 2, 1);
        helper.setBlock(first, Blocks.BARREL);
        helper.setBlock(second, Blocks.BARREL);
        ServerPlayer player = testPlayer(helper, "row_by_hand");
        placePad(helper, player, first, Direction.SOUTH);
        face(helper, first.south());

        placePad(helper, player, first.south(), Direction.EAST);
        BlockState beside = helper.getBlockState(second.south());
        helper.assertTrue(beside.is(ModBlocks.LOGIC_PAD.get()),
                "a pad aimed at the east edge of a plate goes on beside it, but there stands " + beside);
        helper.assertValueEqual(shown(beside), EnumSet.of(Direction.NORTH), "the plates of the pad laid beside the first");
        helper.assertValueEqual(held(helper.getLevel(), helper.absolutePos(second.south())), EnumSet.of(Direction.NORTH),
                "the pads behind them");
        helper.assertTrue(player.getUUID().equals(face(helper, second.south()).placer()),
                "the pad laid by hand beside the first has the placer " + face(helper, second.south()).placer() + ", not the player");
        helper.assertValueEqual(player.getMainHandItem().getCount(), 7, "the pads left in the hand");
        helper.assertValueEqual(shown(helper.getBlockState(first.south())), EnumSet.of(Direction.NORTH),
                "the plates of the pad it was aimed at");
        helper.succeed();
    }

    /**
     * A tool that sets the state and says who placed it only afterwards: the state for the face
     * the player LOOKS at with the new spot as the clicked block, then the state set (in which
     * {@link LogicPadBlock#onPlace} already makes the pad), then {@code setPlacedBy}.
     * Construction Sticks calls the two in that order (its {@code PlaceSnapshot} and
     * {@code StickUtil.placeBlock}); used as an item it runs inside NeoForge's block capture,
     * which holds {@code onPlace} back until the use returns, so the real stick arrives in a
     * hand's order ({@link BuildersToolTests}). A tool that places from a tick or a packet has
     * no capture round it, and this is its order. Along a row of pads the looked-at face is the
     * edge of a pad, and the new pad still goes on the machine behind its own spot, placed by
     * the player and set up by the card in their off hand.
     */
    @GameTest(template = PLATFORM)
    public static void aPadSetFirstAndClaimedAfterGoesOnTheBlockBehindItsOwnSpot(GameTestHelper helper) {
        BlockPos first = new BlockPos(1, 2, 1);
        BlockPos second = new BlockPos(2, 2, 1);
        helper.setBlock(first, Blocks.BARREL);
        helper.setBlock(second, Blocks.BARREL);
        ServerPlayer player = testPlayer(helper, "row_by_stick");
        placePad(helper, player, first, Direction.SOUTH);
        PadFace one = face(helper, first.south());
        LinkNetworkManager manager = manager(helper);
        UUID network = manager.create("Row by stick", helper.getLevel().dimension(), player);
        manager.join(one, network);
        one.setLabel("row");
        ItemStack card = ModItems.CONFIG_CARD.toStack();
        player.setItemInHand(InteractionHand.MAIN_HAND, card);
        rightClick(helper, player, first.south(), true);
        helper.assertTrue(card.has(ModDataComponents.PAD_CONFIG.get()), "the rig: the card holds the first pad");
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        player.setItemInHand(InteractionHand.OFF_HAND, card);

        BlockState laid = theStickPlaces(helper, player, second.south(), Direction.EAST);
        helper.assertTrue(laid != null, "a pad set first and claimed after goes beside the plate it looks at the edge of");
        helper.assertValueEqual(shown(helper.getBlockState(second.south())), EnumSet.of(Direction.NORTH),
                "the plates of the pad set first and claimed after");
        PadFace two = face(helper, second.south());
        helper.assertTrue(player.getUUID().equals(two.placer()),
                "a pad set first and claimed after has the placer " + two.placer() + ", not the player");
        helper.assertValueEqual(two.networkId(), network, "the network the card in the off hand put it on");
        helper.assertValueEqual(two.label(), "row", "the label the card gave it");
        helper.succeed();
    }

    /**
     * A pad stands on a machine, never on a pad, and a click on a plate never puts a pad on the
     * far side of that plate's own block. Each claim is checked whatever the one before did.
     */
    @GameTest(template = PLATFORM)
    public static void aPadGoesOnNoPadAndOnNoFarSide(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos host = new BlockPos(2, 2, 1);
        BlockPos pad = host.south();
        helper.setBlock(host, Blocks.BARREL);
        ServerPlayer player = testPlayer(helper, "no_pad_on_a_pad");
        placePad(helper, player, host, Direction.SOUTH);
        face(helper, pad);
        List<String> wrong = new ArrayList<>();

        placePad(helper, player, pad, Direction.SOUTH);
        if (!helper.getBlockState(pad.south()).isAir() || player.getMainHandItem().getCount() != 8) {
            wrong.add("aimed at the front of a plate a pad went on: in front of it stands " + helper.getBlockState(pad.south())
                    + " and the hand holds " + player.getMainHandItem().getCount() + " of 8");
        }
        helper.setBlock(pad.south(), Blocks.AIR);

        placePad(helper, player, pad, Direction.EAST);
        if (!helper.getBlockState(pad.east()).isAir() || !shown(helper.getBlockState(pad)).equals(EnumSet.of(Direction.NORTH))
                || player.getMainHandItem().getCount() != 8) {
            wrong.add("aimed at a plate's edge with no block behind the next spot a pad went on: beside it stands "
                    + helper.getBlockState(pad.east()) + ", the plate's block shows " + shown(helper.getBlockState(pad)));
        }
        helper.setBlock(pad.east(), Blocks.AIR);
        level.setBlockAndUpdate(helper.absolutePos(pad), padState(Direction.NORTH));

        helper.setBlock(pad.west(), Blocks.BARREL);
        placePad(helper, player, pad, Direction.EAST);
        if (!shown(helper.getBlockState(pad)).equals(EnumSet.of(Direction.NORTH)) || player.getMainHandItem().getCount() != 8) {
            wrong.add("aimed at a plate's east edge a pad went on the far side of that plate's own block, which shows "
                    + shown(helper.getBlockState(pad)));
        }
        helper.setBlock(pad.east(), Blocks.AIR);
        level.setBlockAndUpdate(helper.absolutePos(pad), padState(Direction.NORTH));

        BlockState laid = theStickPlaces(helper, player, pad.south(), Direction.SOUTH);
        if (laid != null) {
            wrong.add("a pad set first and claimed after, in front of a plate, laid " + laid);
        }
        helper.setBlock(pad.south(), Blocks.AIR);

        if (padState(Direction.NORTH).canSurvive(level, helper.absolutePos(pad.south()))) {
            wrong.add("a pad whose plate has a pad block behind it can stay");
        }
        if (padState(Direction.NORTH, Direction.EAST).canSurvive(level, helper.absolutePos(pad))) {
            wrong.add("a pad block with one plate on nothing can stay");
        }
        if (!padState(Direction.NORTH, Direction.WEST).canSurvive(level, helper.absolutePos(pad))) {
            wrong.add("a pad block with a block behind every plate cannot stay");
        }

        // What stays: a pad aimed at a BLOCK's face goes into the pad block already in front of it.
        placePad(helper, player, pad.west(), Direction.EAST);
        Set<Direction> both = EnumSet.of(Direction.NORTH, Direction.WEST);
        if (!shown(helper.getBlockState(pad)).equals(both) || !held(level, helper.absolutePos(pad)).equals(both)
                || player.getMainHandItem().getCount() != 7) {
            wrong.add("aimed at the face of the block west of a pad block a pad did not go into that block: it shows "
                    + shown(helper.getBlockState(pad)) + ", holds " + held(level, helper.absolutePos(pad)) + " and the hand holds "
                    + player.getMainHandItem().getCount() + " of 8");
        }
        helper.assertTrue(wrong.isEmpty(), summary(wrong));
        helper.succeed();
    }

    /**
     * A pad's data put into a pad that already stands (a gadget's paste, {@code /data merge},
     * {@code /clone}) puts that pad on its network at the new place: a pad cut off one barrel
     * and its data loaded into a plate five ticks old on another receives there.
     */
    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void aPadsDataPutIntoAStandingPadPutsItOnItsNetwork(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos far = new BlockPos(4, 1, 1);
        BlockPos farPad = far.south();
        CompoundTag[] carried = new CompoundTag[1];
        UUID[] network = new UUID[1];
        UUID[] stoodOn = new UUID[1];
        helper.startSequence()
                .thenExecute(() -> {
                    barrel(helper, SOURCE).setItem(0, new ItemStack(Items.COBBLESTONE, LOT));
                    barrel(helper, NEAR);
                    linkAll(helper, SOURCE_PAD, NEAR_PAD);
                    carry(helper, ITEMS, TransferKind.ITEM);
                    items(helper, NEAR_PAD).setRole(true, false);
                    face(helper, NEAR_PAD).setLabel("moved");
                    network[0] = face(helper, NEAR_PAD).networkId();
                    BlockPos at = helper.absolutePos(NEAR_PAD);
                    clearTheFloor(helper);
                    carried[0] = level.getBlockEntity(at).saveCustomOnly(level.registryAccess());
                    // A gadget's cut: the block entity first, then the block.
                    level.removeBlockEntity(at);
                    level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
                    helper.assertValueEqual(padsOnTheFloor(helper), 0, "the pads a cut drops");
                    helper.setBlock(far, Blocks.BARREL);
                    level.setBlockAndUpdate(helper.absolutePos(farPad), padState(Direction.NORTH));
                })
                .thenIdle(5)
                .thenExecute(() -> {
                    BlockEntity standing = level.getBlockEntity(helper.absolutePos(farPad));
                    helper.assertTrue(standing instanceof LogicPadBlockEntity, "the rig: a pad block stands at the far barrel");
                    // The plate the data goes into was on a network of its own.
                    stoodOn[0] = manager(helper).create("Stood there", level.dimension());
                    manager(helper).join(face(helper, farPad), stoodOn[0]);
                    helper.assertValueEqual(manager(helper).padCount(stoodOn[0]), 1, "the rig: the pads on the network of the plate that stood there");
                    standing.loadCustomOnly(carried[0], level.registryAccess());
                    items(helper, SOURCE_PAD).setRole(false, true);
                    items(helper, SOURCE_PAD).setRedstoneMode(PadAction.OUT, RedstoneMode.ALWAYS);
                })
                .thenIdle(60)
                .thenExecute(() -> {
                    PadFace moved = face(helper, farPad);
                    helper.assertValueEqual(moved.networkId(), network[0], "the network of the pad the data went into");
                    helper.assertValueEqual(moved.label(), "moved", "its label");
                    helper.assertValueEqual(count(helper, far, Items.COBBLESTONE), LOT,
                            "the cobblestone that reached the barrel behind the pad the data went into");
                    helper.assertValueEqual(count(helper, NEAR, Items.COBBLESTONE), 0,
                            "the cobblestone in the barrel the pad was cut off");
                    helper.assertValueEqual(manager(helper).padCount(network[0]), 2, "the pads the network counts");
                    helper.assertValueEqual(manager(helper).padCount(stoodOn[0]), 0,
                            "the pads the network of the plate that stood there still counts");
                    assertCentre(helper, network[0], "the network's centre after the move", SOURCE_PAD, farPad);
                })
                .thenSucceed();
    }

    /**
     * A pad's data COPIED into a second pad (a gadget's copy and paste, {@code /clone}) puts
     * both on the network, and its centre, which every pad's reach is measured from, moves
     * with the new one.
     */
    @GameTest(template = PLATFORM)
    public static void aPadsDataCopiedIntoASecondPadPutsBothOnTheNetwork(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos far = new BlockPos(4, 1, 1);
        BlockPos farPad = far.south();
        barrel(helper, SOURCE);
        barrel(helper, NEAR);
        linkAll(helper, SOURCE_PAD, NEAR_PAD);
        UUID network = face(helper, NEAR_PAD).networkId();
        assertCentre(helper, network, "the rig: the centre of two pads", SOURCE_PAD, NEAR_PAD);
        CompoundTag copied = level.getBlockEntity(helper.absolutePos(NEAR_PAD)).saveCustomOnly(level.registryAccess());
        helper.setBlock(far, Blocks.BARREL);
        level.setBlockAndUpdate(helper.absolutePos(farPad), padState(Direction.NORTH));
        level.getBlockEntity(helper.absolutePos(farPad)).loadCustomOnly(copied, level.registryAccess());

        helper.assertValueEqual(face(helper, farPad).networkId(), network, "the network of the pad the copy went into");
        helper.assertValueEqual(face(helper, NEAR_PAD).networkId(), network, "the network of the pad that was copied");
        helper.assertValueEqual(manager(helper).padCount(network), 3, "the pads the network counts");
        assertCentre(helper, network, "the network's centre with the copy on it", SOURCE_PAD, NEAR_PAD, farPad);
        helper.succeed();
    }

    /**
     * A pad cut out of the world with its data (a gadget's cut: the block entity first, then
     * the block) leaves its network without a word; the network's next pass counts it no
     * longer and measures its reach from the pads that are left.
     */
    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void aPadCutOutOfTheWorldIsOffItsNetworksCentre(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        UUID[] network = new UUID[1];
        helper.startSequence()
                .thenExecute(() -> {
                    barrel(helper, SOURCE).setItem(0, new ItemStack(Items.COBBLESTONE, LOT));
                    barrel(helper, NEAR);
                    linkAll(helper, SOURCE_PAD, NEAR_PAD);
                    carry(helper, ITEMS, TransferKind.ITEM);
                    items(helper, NEAR_PAD).setRole(true, false);
                    items(helper, SOURCE_PAD).setRole(false, true);
                    items(helper, SOURCE_PAD).setRedstoneMode(PadAction.OUT, RedstoneMode.ALWAYS);
                    network[0] = face(helper, NEAR_PAD).networkId();
                    assertCentre(helper, network[0], "the rig: the centre of two pads", SOURCE_PAD, NEAR_PAD);
                    BlockPos at = helper.absolutePos(NEAR_PAD);
                    level.removeBlockEntity(at);
                    level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
                    helper.assertValueEqual(manager(helper).padCount(network[0]), 2,
                            "the rig: the pads the network counts before its next pass (a cut tells it nothing)");
                })
                .thenIdle(60)
                .thenExecute(() -> {
                    helper.assertValueEqual(manager(helper).padCount(network[0]), 1, "the pads the network counts after the cut");
                    assertCentre(helper, network[0], "the network's centre after the cut", SOURCE_PAD);
                })
                .thenSucceed();
    }

    /**
     * A pad or an Energy Injector nobody placed (a gadget's place event fires before the block
     * exists, so nobody is told to it) is the first player's who puts it on a network; one
     * somebody placed stays theirs. A network takes a pad off when its placer loses access, and a
     * pad with no placer was never taken off.
     */
    @GameTest(template = PLATFORM)
    public static void aPadNobodyPlacedIsTheFirstPlayersWhoLinksIt(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        LinkNetworkManager manager = manager(helper);
        BlockPos far = new BlockPos(4, 1, 1);
        BlockPos injectorAt = new BlockPos(2, 2, 4);
        List<String> wrong = new ArrayList<>();
        ServerPlayer first = testPlayer(helper, "first_linker");
        ServerPlayer second = testPlayer(helper, "second_linker");
        first.setItemInHand(InteractionHand.MAIN_HAND, ModItems.LINKING_TOOL.toStack());

        barrel(helper, SOURCE);
        helper.assertTrue(face(helper, SOURCE_PAD).placer() == null, "the rig: a pad set into the world is nobody's");
        rightClick(helper, first, SOURCE_PAD, false);
        picker(first).create(first, "First linker's");
        UUID firsts = face(helper, SOURCE_PAD).networkId();
        helper.assertTrue(firsts != null, "the rig: the picker put the pad on a new network");
        if (!first.getUUID().equals(face(helper, SOURCE_PAD).placer())) {
            wrong.add("a pad nobody placed, put on a network through the picker, has the placer " + face(helper, SOURCE_PAD).placer());
        }

        helper.setBlock(NEAR.above(), Blocks.BARREL);
        placePad(helper, second, NEAR.above(), Direction.SOUTH);
        PadFace theirs = face(helper, NEAR_PAD.above());
        rightClick(helper, first, NEAR_PAD.above(), false);
        pick(first, "First linker's");
        if (!second.getUUID().equals(theirs.placer())) {
            wrong.add("a pad somebody placed, put on a network by another player, has the placer " + theirs.placer()
                    + " and not its own");
        }

        barrel(helper, far);
        UUID seconds = manager.create("Second linker's", level.dimension(), second);
        manager.join(theirs, seconds);
        PadSnapshot.of(theirs).applyTo(face(helper, far.south()), second, true);
        helper.assertValueEqual(face(helper, far.south()).networkId(), seconds, "the rig: the network the pasted settings carry");
        if (!second.getUUID().equals(face(helper, far.south()).placer())) {
            wrong.add("a pad nobody placed, put on a network by pasted settings, has the placer " + face(helper, far.south()).placer());
        }

        helper.setBlock(injectorAt, ModBlocks.ENERGY_INJECTOR.get());
        rightClick(helper, first, injectorAt, false);
        pick(first, "First linker's");
        if (!(helper.getBlockEntity(injectorAt) instanceof EnergyInjectorBlockEntity injector) || !firsts.equals(injector.networkId())) {
            throw new GameTestAssertException("the rig: the picker did not put the injector on the network");
        } else if (!first.getUUID().equals(injector.placer())) {
            wrong.add("an injector nobody placed, put on a network through the picker, has the placer " + injector.placer());
        }
        helper.assertTrue(wrong.isEmpty(), summary(wrong));
        helper.succeed();
    }

    // ------------------------------------------------------------------ helpers

    /**
     * Places a pad in the order Construction Sticks calls (outside an item use, so with no
     * block capture round it) and hands back the state it laid, or null where it would lay nothing: a place context whose clicked block is the spot itself
     * and whose face is the one the player looks at, {@code canPlace} answering what the
     * constructor worked out; then {@code getStateForPlacement}, {@code canSurvive}, the state
     * set with a block update, and {@code setPlacedBy}.
     */
    static @Nullable BlockState theStickPlaces(GameTestHelper helper, ServerPlayer player, BlockPos spot, Direction lookedAt) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(spot);
        ItemStack pads = ModItems.LOGIC_PAD.toStack();
        class StickContext extends BlockPlaceContext {
            StickContext() {
                super(level, player, InteractionHand.MAIN_HAND, pads, new BlockHitResult(Vec3.atCenterOf(at), lookedAt, at, false));
            }

            @Override
            public boolean canPlace() {
                return replaceClicked;
            }
        }
        StickContext context = new StickContext();
        if (!context.canPlace()) {
            return null;
        }
        BlockState state = ModBlocks.LOGIC_PAD.get().getStateForPlacement(context);
        if (state == null || !state.canSurvive(level, at)) {
            return null;
        }
        level.setBlockAndUpdate(at, state);
        state.getBlock().setPlacedBy(level, at, state, player, pads);
        return state;
    }

    static BlockState padState(Direction... plates) {
        BlockState state = ModBlocks.LOGIC_PAD.get().defaultBlockState();
        for (Direction direction : plates) {
            state = state.setValue(LogicPadBlock.FACE_PROPERTIES.get(direction), true);
        }
        return state;
    }

    private static BlockState padState(int mask) {
        return padState(faces(mask).toArray(Direction[]::new));
    }

    /** The directions whose bit, by ordinal, is set. */
    private static Set<Direction> faces(int mask) {
        Set<Direction> faces = EnumSet.noneOf(Direction.class);
        for (Direction direction : Direction.values()) {
            if ((mask & 1 << direction.ordinal()) != 0) {
                faces.add(direction);
            }
        }
        return faces;
    }

    /** The plates a state shows; none for anything that is not a pad block. */
    static Set<Direction> shown(BlockState state) {
        Set<Direction> shown = EnumSet.noneOf(Direction.class);
        if (state.is(ModBlocks.LOGIC_PAD.get())) {
            for (Direction direction : Direction.values()) {
                if (LogicPadBlock.hasFace(state, direction)) {
                    shown.add(direction);
                }
            }
        }
        return shown;
    }

    /** The faces the pad block at a position holds a pad for; none where there is no pad block. */
    private static Set<Direction> held(ServerLevel level, BlockPos at) {
        Set<Direction> held = EnumSet.noneOf(Direction.class);
        if (level.getBlockEntity(at) instanceof LogicPadBlockEntity padBlock) {
            for (Direction direction : Direction.values()) {
                if (padBlock.hasFace(direction)) {
                    held.add(direction);
                }
            }
        }
        return held;
    }

    /** The network's centre is the middle of these pad blocks. */
    private static void assertCentre(GameTestHelper helper, UUID network, String what, BlockPos... pads) {
        Vec3 middle = Vec3.ZERO;
        for (BlockPos pad : pads) {
            middle = middle.add(Vec3.atCenterOf(helper.absolutePos(pad)));
        }
        middle = middle.scale(1.0 / pads.length);
        Vec3 centre = manager(helper).center(network);
        helper.assertTrue(centre.distanceTo(middle) < 0.01,
                what + " is " + centre + ", and the middle of its " + pads.length + " pads is " + middle);
    }

    static int padsOnTheFloor(GameTestHelper helper) {
        int found = 0;
        for (ItemEntity entity : helper.getLevel().getEntities(EntityType.ITEM, helper.getBounds().inflate(2),
                entity -> entity.getItem().is(ModItems.LOGIC_PAD.get()))) {
            found += entity.getItem().getCount();
        }
        return found;
    }

    static void clearTheFloor(GameTestHelper helper) {
        for (ItemEntity entity : helper.getLevel().getEntities(EntityType.ITEM, helper.getBounds().inflate(2), entity -> true)) {
            entity.discard();
        }
    }

    static NetworkPickerMenu picker(ServerPlayer player) {
        if (player.containerMenu instanceof NetworkPickerMenu picker) {
            return picker;
        }
        throw new GameTestAssertException("the rig: the click did not open the network picker, but "
                + player.containerMenu.getClass().getSimpleName());
    }

    static void pick(ServerPlayer player, String name) {
        NetworkPickerMenu picker = picker(player);
        List<LinkNetworkManager.Summary> choices = picker.choices();
        for (int index = 0; index < choices.size(); index++) {
            if (choices.get(index).name().equals(name)) {
                picker.clickMenuButton(player, picker.pressOf(NetworkPickerMenu.BUTTON_PICK_BASE + index));
                return;
            }
        }
        throw new GameTestAssertException("the rig: the picker does not offer a network called " + name);
    }

    /** The first three of what went wrong and how many there were. */
    static String summary(List<String> wrong) {
        return wrong.isEmpty() ? "" : wrong.size() + " wrong: " + String.join("; ", wrong.subList(0, Math.min(3, wrong.size())));
    }
}
