package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.item.ConfigCardItem;
import dev.symo.actualgenerators.item.FilterItem;
import dev.symo.actualgenerators.logistics.FilterContents;
import dev.symo.actualgenerators.logistics.LinkNetworkManager;
import dev.symo.actualgenerators.logistics.LogicPadBlockEntity;
import dev.symo.actualgenerators.logistics.PadAction;
import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.logistics.PadSnapshot;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.menu.LogicPadMenu;
import dev.symo.actualgenerators.network.Costly;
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
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.UUID;

import static dev.symo.actualgenerators.gametest.LogicPadTests.ITEMS;
import static dev.symo.actualgenerators.gametest.LogicPadTests.NEAR;
import static dev.symo.actualgenerators.gametest.LogicPadTests.NEAR_PAD;
import static dev.symo.actualgenerators.gametest.LogicPadTests.SOURCE;
import static dev.symo.actualgenerators.gametest.LogicPadTests.SOURCE_PAD;
import static dev.symo.actualgenerators.gametest.LogicPadTests.barrel;
import static dev.symo.actualgenerators.gametest.LogicPadTests.carry;
import static dev.symo.actualgenerators.gametest.LogicPadTests.face;
import static dev.symo.actualgenerators.gametest.LogicPadTests.items;
import static dev.symo.actualgenerators.gametest.LogicPadTests.linkAll;
import static dev.symo.actualgenerators.gametest.LogicPadTests.manager;
import static dev.symo.actualgenerators.gametest.LogicPadTests.placePad;
import static dev.symo.actualgenerators.gametest.LogicPadTests.testPlayer;
import static dev.symo.actualgenerators.gametest.PadPlacementTests.padState;

/**
 * A label's filter and the pads that could not be given one: the network remembers which pads
 * wearing a label still lack a filter the label has, the banner of every window of that label
 * counts them until each has one, a blank Filter put into such a pad by hand becomes the
 * label's, and a pad that lacks the filter never takes it off the others. That holds whichever
 * door the label came on by: the window, a pad that joins or loads, a Config Card pasted on one
 * pad, flooded over a wall or held in the off hand as a pad is placed, settings imported off the
 * clipboard, and data put into a pad that stands (a gadget's paste).
 *
 * <p>Until then the count was what the LAST change could not hand out, known to the one window
 * that made it, and a pad without the filter that was changed by hand sent its settings out
 * with no filter in them: every other pad's filter was written blank.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class PadLabelFilterTests {
    private static final String PLATFORM = "platform";
    private static final String LABEL = "feed";
    private static final String OTHER = "other";
    private static final BlockPos MIDDLE = new BlockPos(3, 1, 1);
    private static final BlockPos MIDDLE_PAD = new BlockPos(3, 1, 2);
    private static final BlockPos FAR = new BlockPos(4, 1, 1);
    private static final BlockPos FAR_PAD = new BlockPos(4, 1, 2);
    private static final int SLOT = PadFace.filterSlot(ITEMS, TransferKind.ITEM);

    private PadLabelFilterTests() {
    }

    /** A pad that lacks the label's filter is changed by hand: its number reaches the others and their filter stays. */
    @GameTest(template = PLATFORM)
    public static void aPadThatLacksTheLabelsFilterChangedByHandTakesItOffNoOtherPad(GameTestHelper helper) {
        ServerPlayer player = testPlayer(helper);
        theLabelWithOnePadLacking(helper, player);

        window(helper, player, FAR_PAD).setNumber(LogicPadMenu.FIELD_KEEP_IN, 5);

        helper.assertValueEqual(items(helper, SOURCE_PAD).keep(PadAction.IN), 5, "the number typed on the pad without a filter is on the others");
        helper.assertTrue(filterOf(helper, SOURCE_PAD).equals(cobblestoneOnly()),
                "a pad that lacks the label's filter was changed by hand: the filter is still on the pad it was set on, but that pad holds "
                        + filterOf(helper, SOURCE_PAD));
        helper.assertTrue(filterOf(helper, NEAR_PAD).equals(cobblestoneOnly()),
                "and on the pad that was given a copy, but that pad holds " + filterOf(helper, NEAR_PAD));
        helper.assertValueEqual(window(helper, player, SOURCE_PAD).missingFilters(), 1, "and the pad without one is still counted");
        helper.succeed();
    }

    /** The count is the network's: a window of the label opened later shows it, and it falls when the pad gets its filter. */
    @GameTest(template = PLATFORM)
    public static void everyWindowOfTheLabelCountsThePadsThatStillLackAFilter(GameTestHelper helper) {
        ServerPlayer player = testPlayer(helper);
        theLabelWithOnePadLacking(helper, player);

        LogicPadMenu later = window(helper, player, SOURCE_PAD);
        helper.assertValueEqual(later.missingFilters(), 1,
                "a window of the label opened after the filter went out counts the pad that got none");
        helper.assertValueEqual(window(helper, player, NEAR_PAD).missingFilters(), 1, "and so does a window of another pad wearing it");

        // A blank Filter in the inventory, and a change by hand on any pad of the label: the pad gets its copy.
        player.getInventory().setItem(0, ModItems.FILTER.toStack());
        LogicPadMenu changing = window(helper, player, SOURCE_PAD);
        changing.setNumber(LogicPadMenu.FIELD_KEEP_IN, 9);
        helper.assertTrue(filterOf(helper, FAR_PAD).equals(cobblestoneOnly()), "the pad that lacked the filter has it now");
        helper.assertValueEqual(changing.missingFilters(), 0, "and the count is nought in the window that handed it out");
        helper.assertValueEqual(later.missingFilters(), 0, "and in every other window of the label");
        helper.succeed();
    }

    /**
     * Whoever leaves is saved with what they carry before their window shuts. A change that was still to go out to
     * the label's pads goes out then and is paid with nothing: a Filter taken from them would be there twice.
     */
    @GameTest(template = PLATFORM)
    public static void aLabelTakesNoFilterFromSomebodyWhoIsNotThere(GameTestHelper helper) {
        ServerPlayer player = testPlayer(helper);
        theLabelWithOnePadLacking(helper, player);
        player.getInventory().clearContent();
        player.getInventory().setItem(0, ModItems.FILTER.toStack());
        for (int click = 0; click < Costly.A_TICK; click++) {
            Costly.allows(player);
        }
        window(helper, player, SOURCE_PAD).setNumber(LogicPadMenu.FIELD_PRIORITY, 7);
        helper.assertTrue(items(helper, NEAR_PAD).priority() != 7, "the rig: the change is still to go out");
        player.disconnect();
        player.closeContainer();
        helper.assertValueEqual(items(helper, NEAR_PAD).priority(), 7, "the change of somebody who left goes out to the label's pads");
        helper.assertValueEqual(player.getInventory().countItem(ModItems.FILTER.get()), 1,
                "the blank Filters in the bag of somebody who was saved with one");
        helper.assertTrue(filterOf(helper, FAR_PAD).isBlank(), "and the pad that lacks one got it from them, which makes two of it");

        ServerPlayer next = testPlayer(helper);
        next.getInventory().setItem(0, ModItems.FILTER.toStack());
        LogicPadMenu window = window(helper, next, SOURCE_PAD);
        helper.assertValueEqual(window.missingFilters(), 1, "the pads counted until somebody who is there pays");
        window.setNumber(LogicPadMenu.FIELD_PRIORITY, 8);
        helper.assertTrue(filterOf(helper, FAR_PAD).equals(cobblestoneOnly()), "and the next one who changes the label pays for it");
        helper.succeed();
    }

    /** A blank Filter put by hand into a pad that lacks the label's becomes the label's filter. */
    @GameTest(template = PLATFORM)
    public static void aBlankFilterPutIntoAPadThatLacksTheLabelsBecomesTheLabels(GameTestHelper helper) {
        ServerPlayer player = testPlayer(helper);
        theLabelWithOnePadLacking(helper, player);

        LogicPadMenu far = window(helper, player, FAR_PAD);
        far.setCarried(ModItems.FILTER.toStack());
        far.clicked(SLOT, 0, ClickType.PICKUP, player);
        helper.assertTrue(far.getCarried().isEmpty(), "the rig: the blank filter went into the slot");

        helper.assertTrue(filterOf(helper, FAR_PAD).equals(cobblestoneOnly()),
                "a blank Filter put into a pad that lacked the label's filter is the label's filter now, but it holds " + filterOf(helper, FAR_PAD));
        helper.assertTrue(filterOf(helper, SOURCE_PAD).equals(cobblestoneOnly()),
                "and the pad the filter was set on still has it, but holds " + filterOf(helper, SOURCE_PAD));
        helper.assertValueEqual(far.missingFilters(), 0, "no pad of the label lacks a filter any more");
        helper.succeed();
    }

    /** A pad that comes onto the network wearing the label, with nobody there to give it a filter, is counted. */
    @GameTest(template = PLATFORM)
    public static void aPadThatJoinsWearingTheLabelWithoutItsFilterIsCounted(GameTestHelper helper) {
        ServerPlayer player = testPlayer(helper);
        theLabelOnTwoPads(helper, player);
        barrel(helper, FAR);
        LinkNetworkManager manager = manager(helper);
        face(helper, FAR_PAD).setLabel(LABEL);
        manager.join(face(helper, FAR_PAD), face(helper, SOURCE_PAD).networkId());

        helper.assertTrue(face(helper, FAR_PAD).filter(ITEMS, TransferKind.ITEM).isEmpty(), "the rig: nobody gave the joining pad a filter");
        helper.assertValueEqual(window(helper, player, SOURCE_PAD).missingFilters(), 1,
                "a pad that joined wearing the label and got no filter is counted in the label's windows");
        helper.succeed();
    }

    /** A pad that was not loaded when the label got its filter is counted once its chunk is back. */
    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void aPadThatWasAwayWhenTheLabelGotItsFilterIsCountedWhenItComesBack(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(FAR_PAD);
        ServerPlayer player = testPlayer(helper);
        CompoundTag[] away = new CompoundTag[1];
        helper.startSequence()
                .thenExecute(() -> {
                    barrel(helper, SOURCE);
                    barrel(helper, NEAR);
                    barrel(helper, FAR);
                    linkAll(helper, SOURCE_PAD, NEAR_PAD, FAR_PAD);
                    carry(helper, ITEMS, TransferKind.ITEM);
                    window(helper, player, SOURCE_PAD).setLabel(LABEL, true);
                    window(helper, player, NEAR_PAD).setLabel(LABEL, false);
                    window(helper, player, FAR_PAD).setLabel(LABEL, false);
                    BlockEntity pad = level.getBlockEntity(at);
                    helper.assertTrue(pad instanceof LogicPadBlockEntity, "the rig: a pad at the far barrel");
                    away[0] = pad.saveWithFullMetadata(level.registryAccess());
                    level.removeBlockEntity(at);
                })
                .thenIdle(2)
                .thenExecute(() -> {
                    player.getInventory().setItem(0, ModItems.FILTER.toStack());
                    putIn(helper, player, SOURCE_PAD, cobblestoneFilter());
                    helper.assertTrue(filterOf(helper, NEAR_PAD).equals(cobblestoneOnly()), "the rig: the loaded pad got its copy");
                    helper.assertValueEqual(window(helper, player, SOURCE_PAD).missingFilters(), 0,
                            "the rig: no loaded pad lacks the filter");
                    BlockEntity back = BlockEntity.loadStatic(at, level.getBlockState(at), away[0], level.registryAccess());
                    helper.assertTrue(back != null, "the rig: the pad loads from its save");
                    level.setBlockEntity(back);
                })
                .thenIdle(2)
                .thenExecute(() -> {
                    helper.assertTrue(face(helper, FAR_PAD).filter(ITEMS, TransferKind.ITEM).isEmpty(), "the rig: the pad came back with no filter");
                    helper.assertValueEqual(window(helper, player, SOURCE_PAD).missingFilters(), 1,
                            "a pad that was away when the label got its filter is counted once it is back");
                })
                .thenSucceed();
    }

    /** A pad that takes the label off, or comes off the wall, is not counted any more. */
    @GameTest(template = PLATFORM)
    public static void aPadThatLeavesTheLabelIsNoLongerCounted(GameTestHelper helper) {
        ServerPlayer player = testPlayer(helper);
        theLabelWithOnePadLacking(helper, player);
        LogicPadMenu source = window(helper, player, SOURCE_PAD);
        helper.assertValueEqual(source.missingFilters(), 1, "the rig: one pad lacks the filter");

        window(helper, player, FAR_PAD).setLabel("", true);
        helper.assertValueEqual(source.missingFilters(), 0, "a pad that took the label off is not counted for it");

        window(helper, player, FAR_PAD).setLabel(LABEL, false);
        helper.assertValueEqual(source.missingFilters(), 1, "the rig: it lacks the filter again once it wears the label again");
        helper.setBlock(FAR_PAD, Blocks.AIR);
        helper.assertValueEqual(source.missingFilters(), 0, "a pad that came off the wall is not counted either");
        helper.succeed();
    }

    /** A Config Card puts the label on a pad and there is no blank Filter for it: counted, and its next change takes the filter off nobody. */
    @GameTest(template = PLATFORM)
    public static void aCardPastedWithNoBlankFilterIsCountedAndTakesTheFilterOffNoOtherPad(GameTestHelper helper) {
        ServerPlayer player = testPlayer(helper);
        theLabelOnTwoPads(helper, player);
        barrel(helper, FAR);
        manager(helper).join(face(helper, FAR_PAD), face(helper, SOURCE_PAD).networkId());
        holdACardOf(helper, player, SOURCE_PAD);

        ConfigCardItem.applyPad(player, helper.absolutePos(FAR_PAD), Direction.NORTH, false);
        helper.assertValueEqual(face(helper, FAR_PAD).label(), LABEL, "the rig: the card put the label on");
        helper.assertTrue(face(helper, FAR_PAD).filter(ITEMS, TransferKind.ITEM).isEmpty(), "the rig: there was no blank Filter for it");

        window(helper, player, FAR_PAD).setNumber(LogicPadMenu.FIELD_KEEP_IN, 5);
        helper.assertValueEqual(items(helper, SOURCE_PAD).keep(PadAction.IN), 5, "the number typed on the pad the card set up is on the others");
        theFirstTwoStillHaveTheFilter(helper, "a pad a card put the label on, with no blank Filter for it, was changed by hand");
        helper.assertValueEqual(window(helper, player, SOURCE_PAD).missingFilters(), 1,
                "and the pad the card could give no filter is counted in the label's windows");
        helper.succeed();
    }

    /** A card flooded over more pads than there are blank Filters: every pad that got none is counted and takes the filter off nobody. */
    @GameTest(template = PLATFORM)
    public static void aCardFloodedOverMorePadsThanBlankFiltersCountsThePadsThatGotNone(GameTestHelper helper) {
        ServerPlayer player = testPlayer(helper);
        theLabelOnTwoPads(helper, player);
        barrel(helper, MIDDLE);
        barrel(helper, FAR);
        UUID network = face(helper, SOURCE_PAD).networkId();
        manager(helper).join(face(helper, MIDDLE_PAD), network);
        manager(helper).join(face(helper, FAR_PAD), network);
        holdACardOf(helper, player, SOURCE_PAD);
        player.getInventory().setItem(1, ModItems.FILTER.toStack());

        ConfigCardItem.applyPad(player, helper.absolutePos(FAR_PAD), Direction.NORTH, true);
        helper.assertTrue(LABEL.equals(face(helper, FAR_PAD).label()) && LABEL.equals(face(helper, MIDDLE_PAD).label()),
                "the rig: the flood put the label on both pads");
        helper.assertTrue(filterOf(helper, FAR_PAD).equals(cobblestoneOnly()), "the rig: the pad that was clicked took the one blank Filter");
        helper.assertTrue(face(helper, MIDDLE_PAD).filter(ITEMS, TransferKind.ITEM).isEmpty(), "the rig: the next pad went without");
        helper.assertValueEqual(window(helper, player, SOURCE_PAD).missingFilters(), 1,
                "a pad a flooded card could give no filter is counted in the label's windows");

        window(helper, player, MIDDLE_PAD).setNumber(LogicPadMenu.FIELD_KEEP_IN, 5);
        theFirstTwoStillHaveTheFilter(helper, "a pad a flooded card could give no filter was changed by hand");
        helper.assertTrue(filterOf(helper, FAR_PAD).equals(cobblestoneOnly()),
                "and so does the pad the flood gave one, but it holds " + filterOf(helper, FAR_PAD));
        helper.succeed();
    }

    /** Settings imported off the clipboard with no blank Filter for them: the pad is counted and takes the filter off nobody. */
    @GameTest(template = PLATFORM)
    public static void settingsImportedWithNoBlankFilterAreCountedAndTakeTheFilterOffNoOtherPad(GameTestHelper helper) {
        ServerPlayer player = testPlayer(helper);
        theLabelOnTwoPads(helper, player);
        barrel(helper, FAR);
        manager(helper).join(face(helper, FAR_PAD), face(helper, SOURCE_PAD).networkId());

        window(helper, player, FAR_PAD).importText(PadSnapshot.of(face(helper, SOURCE_PAD)).toText());
        helper.assertValueEqual(face(helper, FAR_PAD).label(), LABEL, "the rig: the import put the label on");
        helper.assertTrue(face(helper, FAR_PAD).filter(ITEMS, TransferKind.ITEM).isEmpty(), "the rig: there was no blank Filter for it");

        theFirstTwoStillHaveTheFilter(helper, "a label's settings were imported into a pad with no blank Filter for it");
        helper.assertValueEqual(window(helper, player, SOURCE_PAD).missingFilters(), 1,
                "and the pad the import could give no filter is counted in the label's windows");
        helper.succeed();
    }

    /** A pad that lacks its label's filter and has another label pasted onto it is not counted for the one it wore. */
    @GameTest(template = PLATFORM)
    public static void aPadPastedOntoAnotherLabelIsNoLongerCountedForTheOneItWore(GameTestHelper helper) {
        ServerPlayer player = testPlayer(helper);
        theLabelWithOnePadLacking(helper, player);
        barrel(helper, MIDDLE);
        manager(helper).join(face(helper, MIDDLE_PAD), face(helper, SOURCE_PAD).networkId());
        window(helper, player, MIDDLE_PAD).setLabel(OTHER, true);
        helper.assertValueEqual(window(helper, player, SOURCE_PAD).missingFilters(), 1, "the rig: one pad lacks the filter");
        holdACardOf(helper, player, MIDDLE_PAD);

        ConfigCardItem.applyPad(player, helper.absolutePos(FAR_PAD), Direction.NORTH, false);
        helper.assertValueEqual(face(helper, FAR_PAD).label(), OTHER, "the rig: the card put the other label on");
        helper.assertValueEqual(window(helper, player, SOURCE_PAD).missingFilters(), 0,
                "a pad a card put another label on is not counted for the label it wore");
        helper.assertValueEqual(window(helper, player, FAR_PAD).missingFilters(), 0, "nor for the one it wears now, which has no filter");
        helper.succeed();
    }

    /** A label its network has not seen, pasted with a filter onto a pad with no blank Filter: the label has the filter and the pad is counted. */
    @GameTest(template = PLATFORM)
    public static void aLabelNewToTheNetworkPastedWithNoBlankFilterKeepsItsFilter(GameTestHelper helper) {
        ServerPlayer player = testPlayer(helper);
        barrel(helper, SOURCE);
        barrel(helper, NEAR);
        barrel(helper, FAR);
        linkAll(helper, SOURCE_PAD, NEAR_PAD);
        carry(helper, ITEMS, TransferKind.ITEM);
        // A pad on no network, set up with a label and a filter, and a card of it.
        face(helper, FAR_PAD).filterHandler().setStackInSlot(SLOT, cobblestoneFilter());
        face(helper, FAR_PAD).setLabel(OTHER);
        holdACardOf(helper, player, FAR_PAD);

        ConfigCardItem.applyPad(player, helper.absolutePos(SOURCE_PAD), Direction.NORTH, false);
        helper.assertValueEqual(face(helper, SOURCE_PAD).label(), OTHER, "the rig: the card put the label on");
        helper.assertTrue(face(helper, SOURCE_PAD).filter(ITEMS, TransferKind.ITEM).isEmpty(), "the rig: there was no blank Filter for it");
        helper.assertValueEqual(window(helper, player, SOURCE_PAD).missingFilters(), 1,
                "a pad a card put a label on that its network had not seen, with no blank Filter for it, is counted");

        player.getInventory().setItem(1, ModItems.FILTER.toStack());
        ConfigCardItem.applyPad(player, helper.absolutePos(NEAR_PAD), Direction.NORTH, false);
        helper.assertTrue(filterOf(helper, NEAR_PAD).equals(cobblestoneOnly()), "the rig: the second pad took the blank Filter");
        window(helper, player, SOURCE_PAD).setNumber(LogicPadMenu.FIELD_KEEP_IN, 5);
        helper.assertValueEqual(items(helper, NEAR_PAD).keep(PadAction.IN), 5, "the number typed on the pad without a filter is on the other");
        helper.assertTrue(filterOf(helper, NEAR_PAD).equals(cobblestoneOnly()),
                "the pad the label came on by was changed by hand: the other pad still has the label's filter, but it holds "
                        + filterOf(helper, NEAR_PAD));
        helper.succeed();
    }

    /** A card brings a pad onto a network under a label that network has not seen, with no blank Filter: the label has the filter, the pad is counted. */
    @GameTest(template = PLATFORM)
    public static void aPadACardBringsOntoANetworkUnderALabelItHasNotSeenIsCounted(GameTestHelper helper) {
        ServerPlayer player = testPlayer(helper);
        barrel(helper, SOURCE);
        barrel(helper, NEAR);
        barrel(helper, FAR);
        linkAll(helper, SOURCE_PAD, NEAR_PAD);
        carry(helper, ITEMS, TransferKind.ITEM);
        // A pad on the network wearing a label the network was never told of, as a card kept
        // from before would name one, and a card of it.
        face(helper, SOURCE_PAD).filterHandler().setStackInSlot(SLOT, cobblestoneFilter());
        face(helper, SOURCE_PAD).setLabel(OTHER);
        holdACardOf(helper, player, SOURCE_PAD);

        ConfigCardItem.applyPad(player, helper.absolutePos(FAR_PAD), Direction.NORTH, false);
        helper.assertTrue(face(helper, SOURCE_PAD).networkId().equals(face(helper, FAR_PAD).networkId())
                && OTHER.equals(face(helper, FAR_PAD).label()), "the rig: the card brought the pad onto the network and put the label on");
        helper.assertTrue(face(helper, FAR_PAD).filter(ITEMS, TransferKind.ITEM).isEmpty(), "the rig: there was no blank Filter for it");
        helper.assertValueEqual(window(helper, player, FAR_PAD).missingFilters(), 1,
                "a pad a card brought onto a network under a label it had not seen, with no blank Filter for it, is counted");

        window(helper, player, FAR_PAD).setNumber(LogicPadMenu.FIELD_KEEP_IN, 5);
        helper.assertValueEqual(items(helper, SOURCE_PAD).keep(PadAction.IN), 5, "the number typed on the pad without a filter is on the other");
        helper.assertTrue(filterOf(helper, SOURCE_PAD).equals(cobblestoneOnly()),
                "the pad the card brought was changed by hand: the pad the card was taken off still has its filter, but it holds "
                        + filterOf(helper, SOURCE_PAD));
        helper.succeed();
    }

    /** A card clicked on a pad on no network brings it onto the card's, under a label that network knows, with no blank Filter: counted, and it takes the filter off nobody. */
    @GameTest(template = PLATFORM)
    public static void aPadACardBringsOntoANetworkUnderALabelItKnowsIsCounted(GameTestHelper helper) {
        ServerPlayer player = testPlayer(helper);
        theLabelOnTwoPads(helper, player);
        barrel(helper, FAR);
        holdACardOf(helper, player, SOURCE_PAD);

        ConfigCardItem.applyPad(player, helper.absolutePos(FAR_PAD), Direction.NORTH, false);
        broughtOnUnderTheLabelItsNetworkKnows(helper, player, FAR_PAD, "a pad a card brought onto a network");
        helper.succeed();
    }

    /** A pad placed with a card in the off hand goes onto the card's network under a label that network knows, with no blank Filter: counted, and it takes the filter off nobody. */
    @GameTest(template = PLATFORM)
    public static void aPadPlacedWithACardInTheOffHandUnderALabelItsNetworkKnowsIsCounted(GameTestHelper helper) {
        ServerPlayer player = testPlayer(helper);
        theLabelOnTwoPads(helper, player);
        ItemStack card = ModItems.CONFIG_CARD.toStack();
        card.set(ModDataComponents.PAD_CONFIG.get(), PadSnapshot.of(face(helper, SOURCE_PAD)));
        player.setItemInHand(InteractionHand.OFF_HAND, card);

        // Placed a layer up: the platform's floor is at y=1, and a pad is placed into air.
        helper.setBlock(FAR.above(), Blocks.BARREL);
        placePad(helper, player, FAR.above(), Direction.SOUTH);
        broughtOnUnderTheLabelItsNetworkKnows(helper, player, FAR_PAD.above(), "a pad placed with a card in the off hand");
        helper.succeed();
    }

    /** Data loaded over a standing pad that lacked its label's filter, of a pad on the same network wearing another label: not counted for the label it wore. */
    @GameTest(template = PLATFORM)
    public static void aPadLoadedOverOneThatLackedItsLabelsFilterIsNoLongerCountedForThatLabel(GameTestHelper helper) {
        ServerPlayer player = testPlayer(helper);
        loadOverThePadThatLacks(helper, player, OTHER);
        helper.assertValueEqual(window(helper, player, SOURCE_PAD).missingFilters(), 0,
                "data of a pad wearing another label was loaded over the pad that lacked the filter: the pads the label still counts");
        helper.assertValueEqual(window(helper, player, FAR_PAD).missingFilters(), 0, "the pads the label it wears now counts, which has no filter");
        theFirstTwoStillHaveTheFilter(helper, "data was loaded over the pad that lacked the filter");
        helper.succeed();
    }

    /** The same with data of a pad wearing no label: the pad that stood there is counted nowhere. */
    @GameTest(template = PLATFORM)
    public static void aPadWithNoLabelLoadedOverOneThatLackedItsLabelsFilterIsNoLongerCounted(GameTestHelper helper) {
        ServerPlayer player = testPlayer(helper);
        loadOverThePadThatLacks(helper, player, "");
        helper.assertValueEqual(window(helper, player, SOURCE_PAD).missingFilters(), 0,
                "data of a pad wearing no label was loaded over the pad that lacked the filter: the pads the label still counts");
        theFirstTwoStillHaveTheFilter(helper, "data was loaded over the pad that lacked the filter");
        helper.succeed();
    }

    /** The control: data of a pad wearing the SAME label and lacking its filter, loaded over the pad that lacked it, is still counted. */
    @GameTest(template = PLATFORM)
    public static void aPadLoadedOverOneThatLackedTheFilterAndStillLacksItIsStillCounted(GameTestHelper helper) {
        ServerPlayer player = testPlayer(helper);
        ServerLevel level = helper.getLevel();
        theLabelWithOnePadLacking(helper, player);
        helper.assertValueEqual(window(helper, player, SOURCE_PAD).missingFilters(), 1, "the rig: one pad lacks the filter");
        BlockEntity standing = level.getBlockEntity(helper.absolutePos(FAR_PAD));
        standing.loadCustomOnly(standing.saveCustomOnly(level.registryAccess()), level.registryAccess());

        helper.assertTrue(LABEL.equals(face(helper, FAR_PAD).label()) && face(helper, FAR_PAD).filter(ITEMS, TransferKind.ITEM).isEmpty(),
                "the rig: the pad the data went into wears the label and has no filter");
        helper.assertValueEqual(window(helper, player, SOURCE_PAD).missingFilters(), 1,
                "data of a pad that wears the label and lacks its filter was loaded over the pad that lacked it: the pads the label counts");
        helper.succeed();
    }

    /**
     * A builder's gadget cuts a pad out of the world with its data, the block entity first and
     * then the block, so the pad never says it left: a pad that lacked the label's filter is
     * counted in no window from then on.
     */
    @GameTest(template = PLATFORM)
    public static void aPadThatLackedTheFilterAndWasCutOutOfTheWorldIsNoLongerCounted(GameTestHelper helper) {
        ServerPlayer player = testPlayer(helper);
        ServerLevel level = helper.getLevel();
        theLabelWithOnePadLacking(helper, player);
        helper.assertValueEqual(window(helper, player, SOURCE_PAD).missingFilters(), 1, "the rig: one pad lacks the filter");
        cutOut(level, helper.absolutePos(FAR_PAD));

        helper.assertValueEqual(window(helper, player, SOURCE_PAD).missingFilters(), 0,
                "the pad that lacked the filter was cut out of the world: the pads the label still counts");
        helper.assertValueEqual(manager(helper).padCount(face(helper, SOURCE_PAD).networkId()), 2, "and the pads its network still has");
        theFirstTwoStillHaveTheFilter(helper, "the pad that lacked the filter was cut out of the world");
        helper.succeed();
    }

    /**
     * The same cut, and the pad's data put into a plate at another block, a gadget's paste: the
     * label counts that pad once, where it stands now, and no longer once it has a Filter.
     */
    @GameTest(template = PLATFORM)
    public static void aPadThatLackedTheFilterCutAndPastedElsewhereIsCountedOnce(GameTestHelper helper) {
        ServerPlayer player = testPlayer(helper);
        ServerLevel level = helper.getLevel();
        CompoundTag[] carried = new CompoundTag[1];
        helper.startSequence()
                .thenExecute(() -> {
                    theLabelWithOnePadLacking(helper, player);
                    helper.assertValueEqual(window(helper, player, SOURCE_PAD).missingFilters(), 1, "the rig: one pad lacks the filter");
                    BlockPos at = helper.absolutePos(FAR_PAD);
                    carried[0] = level.getBlockEntity(at).saveCustomOnly(level.registryAccess());
                    cutOut(level, at);
                    barrel(helper, MIDDLE);
                    level.setBlockAndUpdate(helper.absolutePos(MIDDLE_PAD), padState(Direction.NORTH));
                })
                .thenIdle(5)
                .thenExecute(() -> {
                    BlockEntity standing = level.getBlockEntity(helper.absolutePos(MIDDLE_PAD));
                    helper.assertTrue(standing instanceof LogicPadBlockEntity, "the rig: a pad block stands at the middle barrel");
                    standing.loadCustomOnly(carried[0], level.registryAccess());
                    helper.assertTrue(face(helper, SOURCE_PAD).networkId().equals(face(helper, MIDDLE_PAD).networkId())
                            && LABEL.equals(face(helper, MIDDLE_PAD).label()), "the rig: the pasted pad is on the network and wears the label");
                    helper.assertTrue(face(helper, MIDDLE_PAD).filter(ITEMS, TransferKind.ITEM).isEmpty(), "the rig: the pasted pad has no filter");

                    helper.assertValueEqual(window(helper, player, SOURCE_PAD).missingFilters(), 1,
                            "the pad that lacked the filter was cut out and pasted at another block: the pads the label counts");
                    helper.assertValueEqual(window(helper, player, MIDDLE_PAD).missingFilters(), 1, "and in the pasted pad's own window");
                    helper.assertValueEqual(manager(helper).padCount(face(helper, SOURCE_PAD).networkId()), 3, "and the pads its network has");

                    putIn(helper, player, MIDDLE_PAD, ModItems.FILTER.toStack());
                    helper.assertTrue(filterOf(helper, MIDDLE_PAD).equals(cobblestoneOnly()),
                            "a blank Filter put into the pasted pad is the label's, but that pad holds " + filterOf(helper, MIDDLE_PAD));
                    helper.assertValueEqual(window(helper, player, SOURCE_PAD).missingFilters(), 0,
                            "the pasted pad has its Filter now: the pads the label still counts");
                    theFirstTwoStillHaveTheFilter(helper, "the pad that lacked the filter was cut, pasted and given a Filter");
                })
                .thenSucceed();
    }

    // ------------------------------------------------------------------ the rig

    /** A gadget's cut: the block entity first, then the block, so nothing of the pad's own runs. */
    private static void cutOut(ServerLevel level, BlockPos at) {
        level.removeBlockEntity(at);
        level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
    }

    /**
     * Three pads on one network wearing one label: the first holds a filter that allows
     * cobblestone only, the second was given a copy on a blank Filter out of the player's
     * inventory, and the third went without, there being no second blank.
     */
    private static void theLabelWithOnePadLacking(GameTestHelper helper, ServerPlayer player) {
        theLabelOnTwoPads(helper, player);
        barrel(helper, FAR);
        manager(helper).join(face(helper, FAR_PAD), face(helper, SOURCE_PAD).networkId());
        window(helper, player, FAR_PAD).setLabel(LABEL, false);
        helper.assertTrue(face(helper, FAR_PAD).filter(ITEMS, TransferKind.ITEM).isEmpty(), "the rig: the third pad has no filter");
        helper.assertTrue(filterOf(helper, SOURCE_PAD).equals(cobblestoneOnly()) && filterOf(helper, NEAR_PAD).equals(cobblestoneOnly()),
                "the rig: the other two have the label's");
    }

    /**
     * The pad at {@code pad} came onto the network of {@link #theLabelOnTwoPads} wearing its
     * label, there being no blank Filter for it: it is counted in every window of the label,
     * and a change by hand at it takes the filter off neither of the other two.
     */
    private static void broughtOnUnderTheLabelItsNetworkKnows(GameTestHelper helper, ServerPlayer player, BlockPos pad, String what) {
        helper.assertTrue(face(helper, SOURCE_PAD).networkId().equals(face(helper, pad).networkId()) && LABEL.equals(face(helper, pad).label()),
                "the rig: " + what + " is on the network and wears the label");
        helper.assertTrue(face(helper, pad).filter(ITEMS, TransferKind.ITEM).isEmpty(), "the rig: there was no blank Filter for it");
        helper.assertValueEqual(window(helper, player, pad).missingFilters(), 1,
                what + " under a label that network knows, with no blank Filter for it, is counted");
        helper.assertValueEqual(window(helper, player, SOURCE_PAD).missingFilters(), 1, "and in the window of every pad wearing the label");

        window(helper, player, pad).setNumber(LogicPadMenu.FIELD_KEEP_IN, 5);
        helper.assertValueEqual(items(helper, SOURCE_PAD).keep(PadAction.IN), 5, "the number typed on the pad without a filter is on the others");
        theFirstTwoStillHaveTheFilter(helper, what + " was changed by hand");
    }

    /**
     * {@link #theLabelWithOnePadLacking}, a fourth pad on the same network wearing
     * {@code label} (none where it is empty), and that pad's data put into the block of the pad
     * that lacks the filter: a gadget's paste, a {@code /clone}.
     */
    private static void loadOverThePadThatLacks(GameTestHelper helper, ServerPlayer player, String label) {
        ServerLevel level = helper.getLevel();
        theLabelWithOnePadLacking(helper, player);
        barrel(helper, MIDDLE);
        manager(helper).join(face(helper, MIDDLE_PAD), face(helper, SOURCE_PAD).networkId());
        if (!label.isEmpty()) {
            window(helper, player, MIDDLE_PAD).setLabel(label, true);
        }
        helper.assertValueEqual(window(helper, player, SOURCE_PAD).missingFilters(), 1, "the rig: one pad lacks the filter");
        CompoundTag copied = level.getBlockEntity(helper.absolutePos(MIDDLE_PAD)).saveCustomOnly(level.registryAccess());
        level.getBlockEntity(helper.absolutePos(FAR_PAD)).loadCustomOnly(copied, level.registryAccess());
        helper.assertTrue(face(helper, SOURCE_PAD).networkId().equals(face(helper, FAR_PAD).networkId()) && label.equals(face(helper, FAR_PAD).label()),
                "the rig: the pad the data went into is on the network and wears what the data says");
    }

    /** The first two pads of the row on a network and the label, both holding its filter. */
    private static void theLabelOnTwoPads(GameTestHelper helper, ServerPlayer player) {
        barrel(helper, SOURCE);
        barrel(helper, NEAR);
        linkAll(helper, SOURCE_PAD, NEAR_PAD);
        carry(helper, ITEMS, TransferKind.ITEM);
        window(helper, player, SOURCE_PAD).setLabel(LABEL, true);
        window(helper, player, NEAR_PAD).setLabel(LABEL, false);
        player.getInventory().setItem(0, ModItems.FILTER.toStack());
        putIn(helper, player, SOURCE_PAD, cobblestoneFilter());
        helper.assertTrue(player.getInventory().getItem(0).isEmpty(), "the rig: the second pad's copy came out of the inventory");
    }

    /** A Config Card holding the settings of the pad at {@code pad} in the player's hand, the player standing at the row. */
    private static void holdACardOf(GameTestHelper helper, ServerPlayer player, BlockPos pad) {
        ItemStack card = ModItems.CONFIG_CARD.toStack();
        card.set(ModDataComponents.PAD_CONFIG.get(), PadSnapshot.of(face(helper, pad)));
        player.setItemInHand(InteractionHand.MAIN_HAND, card);
        player.setPos(helper.absoluteVec(new Vec3(2.5, 2.0, 2.5)));
    }

    /** The two pads {@link #theLabelOnTwoPads} gave the label's filter still hold it. */
    private static void theFirstTwoStillHaveTheFilter(GameTestHelper helper, String after) {
        helper.assertTrue(filterOf(helper, SOURCE_PAD).equals(cobblestoneOnly()),
                after + ": the filter is still on the pad it was set on, but that pad holds " + filterOf(helper, SOURCE_PAD));
        helper.assertTrue(filterOf(helper, NEAR_PAD).equals(cobblestoneOnly()),
                after + ": the filter is still on the pad that was given a copy, but that pad holds " + filterOf(helper, NEAR_PAD));
    }

    /** A filter dropped into the pad's item slot of the first channel, by hand through its window. */
    private static void putIn(GameTestHelper helper, ServerPlayer player, BlockPos pad, ItemStack filter) {
        LogicPadMenu menu = window(helper, player, pad);
        menu.setCarried(filter);
        menu.clicked(SLOT, 0, ClickType.PICKUP, player);
        if (!menu.getCarried().isEmpty()) {
            throw new GameTestAssertException("the rig: the filter did not go into the slot of the pad at " + pad);
        }
    }

    private static ItemStack cobblestoneFilter() {
        ItemStack filter = ModItems.FILTER.toStack();
        FilterItem.setContents(filter, cobblestoneOnly());
        return filter;
    }

    private static FilterContents cobblestoneOnly() {
        return FilterContents.EMPTY.add(FilterContents.Entry.ofItem(new ItemStack(Items.COBBLESTONE)));
    }

    /** What the filter in the pad's item slot of the first channel says; blank where there is none. */
    /** Somebody deletes a label while another window still lists it: taking its settings there makes no new label of the name, once. */
    @GameTest(template = PLATFORM)
    public static void aLabelDeletedMeanwhileIsNotMadeAnewByTakingItsSettings(GameTestHelper helper) {
        ServerPlayer player = testPlayer(helper, "ag-late");
        theLabelWithOnePadLacking(helper, player);
        LinkNetworkManager manager = manager(helper);
        UUID network = face(helper, SOURCE_PAD).networkId();
        face(helper, FAR_PAD).setLabel("");
        LogicPadMenu late = window(helper, player, FAR_PAD);
        helper.assertTrue(manager.deleteLabel(network, LABEL, player), "the rig: the label is deleted");
        late.setLabel(LABEL, false);
        helper.assertValueEqual(manager.labels(network) + " and on the pad '" + face(helper, FAR_PAD).label() + "'", "[] and on the pad ''",
                "the network's labels after its settings were asked for");
        // Typed again it is a new label, as any other name.
        late.setLabel(LABEL, false);
        helper.assertValueEqual(manager.labels(network) + " and on the pad '" + face(helper, FAR_PAD).label() + "'",
                List.of(LABEL) + " and on the pad '" + LABEL + "'", "the network's labels after the name was given a second time");
        helper.succeed();
    }

    private static FilterContents filterOf(GameTestHelper helper, BlockPos pad) {
        return FilterItem.contents(face(helper, pad).filter(ITEMS, TransferKind.ITEM));
    }

    private static LogicPadMenu window(GameTestHelper helper, ServerPlayer player, BlockPos pos) {
        if (!(helper.getBlockEntity(pos) instanceof LogicPadBlockEntity padBlock)) {
            throw new GameTestAssertException("no logic pad at " + pos);
        }
        LogicPadMenu menu = new LogicPadMenu(1, player.getInventory(), padBlock, Direction.NORTH);
        player.containerMenu = menu;
        return menu;
    }
}
