package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.item.FilterItem;
import dev.symo.actualgenerators.logistics.FilterContents;
import dev.symo.actualgenerators.logistics.LinkNetworkManager;
import dev.symo.actualgenerators.logistics.LogicPadBlockEntity;
import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.menu.LogicPadMenu;
import dev.symo.actualgenerators.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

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
import static dev.symo.actualgenerators.gametest.LogicPadTests.testPlayer;

/**
 * A label's filter and the pads that could not be given one (Symo's pick, 2026-12-20:
 * "Remember + count"): the network remembers which pads wearing a label still lack a filter
 * the label has, the banner of every window of that label counts them until each has one, a
 * blank Filter put into such a pad by hand becomes the label's, and a pad that lacks the
 * filter never takes it off the others.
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

        window(helper, player, FAR_PAD).setNumber(LogicPadMenu.FIELD_KEEP, 5);

        helper.assertValueEqual(items(helper, SOURCE_PAD).keepAmount(), 5, "the number typed on the pad without a filter is on the others");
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
        changing.setNumber(LogicPadMenu.FIELD_KEEP, 9);
        helper.assertTrue(filterOf(helper, FAR_PAD).equals(cobblestoneOnly()), "the pad that lacked the filter has it now");
        helper.assertValueEqual(changing.missingFilters(), 0, "and the count is nought in the window that handed it out");
        helper.assertValueEqual(later.missingFilters(), 0, "and in every other window of the label");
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

    // ------------------------------------------------------------------ the rig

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
