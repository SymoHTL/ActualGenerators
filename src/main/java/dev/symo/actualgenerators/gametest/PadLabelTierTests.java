package dev.symo.actualgenerators.gametest;

import com.mojang.authlib.GameProfile;
import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.item.ConfigCardItem;
import dev.symo.actualgenerators.item.TierUpgradeItem;
import dev.symo.actualgenerators.logistics.LinkNetworkManager;
import dev.symo.actualgenerators.logistics.LogicPadBlockEntity;
import dev.symo.actualgenerators.logistics.PadAction;
import dev.symo.actualgenerators.logistics.PadChannel;
import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.logistics.PadSnapshot;
import dev.symo.actualgenerators.logistics.Sharing;
import dev.symo.actualgenerators.machine.MachineTier;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.menu.LogicPadMenu;
import dev.symo.actualgenerators.network.Costly;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModDataComponents;
import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.world.BlockShifterBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.storage.DimensionDataStorage;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.ItemStackHandler;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import static dev.symo.actualgenerators.gametest.PadColourTests.none;

import static dev.symo.actualgenerators.gametest.LogicPadTests.ITEMS;
import static dev.symo.actualgenerators.gametest.LogicPadTests.NEAR;
import static dev.symo.actualgenerators.gametest.LogicPadTests.NEAR_PAD;
import static dev.symo.actualgenerators.gametest.LogicPadTests.SOURCE;
import static dev.symo.actualgenerators.gametest.LogicPadTests.SOURCE_PAD;
import static dev.symo.actualgenerators.gametest.LogicPadTests.barrel;
import static dev.symo.actualgenerators.gametest.LogicPadTests.face;
import static dev.symo.actualgenerators.gametest.LogicPadTests.items;
import static dev.symo.actualgenerators.gametest.LogicPadTests.linkAll;
import static dev.symo.actualgenerators.gametest.LogicPadTests.manager;
import static dev.symo.actualgenerators.gametest.LogicPadTests.rightClick;
import static dev.symo.actualgenerators.gametest.LogicPadTests.testPlayer;
import static dev.symo.actualgenerators.machine.MachineTier.DIAMOND;
import static dev.symo.actualgenerators.machine.MachineTier.GOLD;
import static dev.symo.actualgenerators.machine.MachineTier.IRON;
import static dev.symo.actualgenerators.machine.MachineTier.NONE;

/**
 * A label carries the tier, and a label can be deleted. A tier put into one pad goes into every loaded pad of its
 * label out of the player's inventory; one taken out comes out of all of them, and all of them go back to the player;
 * a pad there is none for keeps what it has and is counted.
 *
 * <p>Until 2026-12-16 a label carried it too and lost tiers: one taken out of a pad was gone from the label's second
 * pad as well, and only one came back. So everything here counts the tiers where a tier can be: in the pads, in the
 * bag and the hands, on the cursor and on the ground, before and after each way a tier goes in or comes out.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class PadLabelTierTests {
    private static final String PLATFORM = "platform";
    /** What is moved in sends of an Amount. */
    private static final List<TransferKind> MOVED = List.of(TransferKind.ITEM, TransferKind.FLUID, TransferKind.ENERGY);
    private static final String LABEL = "feed";
    private static final BlockPos MIDDLE = new BlockPos(3, 1, 1);
    private static final BlockPos MIDDLE_PAD = new BlockPos(3, 1, 2);
    private static final BlockPos FAR = new BlockPos(4, 1, 1);
    private static final BlockPos FAR_PAD = new BlockPos(4, 1, 2);
    private static final List<BlockPos> LABELLED = List.of(SOURCE_PAD, NEAR_PAD, FAR_PAD);
    /** What a click on nothing is sent as. */
    private static final int OUTSIDE = -999;
    private static final int BAG = 9;
    /** What the world keeps its networks under. */
    private static final String NETWORKS_FILE = ActualGenerators.MODID + "_link_networks";

    private PadLabelTierTests() {
    }

    /** The tier that was in a machine or a pad comes back when a higher one goes in, at the player's feet where the inventory is full. */
    @GameTest(template = PLATFORM)
    public static void theTierThatWasThereComesBackToAFullInventoryToo(GameTestHelper helper) {
        BlockPos machine = new BlockPos(2, 1, 4);
        LogicPadTests.pad(helper, SOURCE_PAD, Direction.NORTH);
        WorldMachineRigs.put(helper, machine, ModBlocks.BLOCK_SHIFTER.get());
        ItemStackHandler ofAPad = face(helper, SOURCE_PAD).upgradeHandler();
        ofAPad.setStackInSlot(PadFace.SLOT_TIER, ModItems.IRON_TIER_UPGRADE.toStack());
        BlockShifterBlockEntity shifter = EnergyBalanceTests.at(helper, machine, BlockShifterBlockEntity.class);
        shifter.tierSlot().setStackInSlot(0, ModItems.IRON_TIER_UPGRADE.toStack());
        for (BlockPos at : List.of(SOURCE_PAD, machine)) {
            ServerPlayer player = testPlayer(helper);
            for (int slot = 0; slot < player.getInventory().items.size(); slot++) {
                player.getInventory().setItem(slot, new ItemStack(Items.DIRT, 64));
            }
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.GOLD_TIER_UPGRADE.get(), 2));
            rightClick(helper, player, at, true);
            ItemStack now = at.equals(machine) ? shifter.tierSlot().getStackInSlot(0) : ofAPad.getStackInSlot(PadFace.SLOT_TIER);
            helper.assertTrue(now.is(ModItems.GOLD_TIER_UPGRADE.get()) && player.getMainHandItem().getCount() == 1, "the rig: the gold tier goes in at " + at);
            List<ItemEntity> back = helper.getLevel().getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(3),
                    lies -> lies.getItem().is(ModItems.IRON_TIER_UPGRADE.get()));
            helper.assertValueEqual(back.stream().mapToInt(lies -> lies.getItem().getCount()).sum(), 1,
                    "iron tiers at the feet of a player with a full inventory who put gold in at " + at);
            back.forEach(ItemEntity::discard);
        }
        helper.succeed();
    }

    // ------------------------------------------------------------------ every way in and out

    /**
     * Every way a tier goes into a pad with a label, out of it, and past it: three pads wear the label, a
     * fourth on the same network does not and keeps its diamond tier whatever happens. What stands where
     * afterwards is written out for each way, and nothing is made and nothing lost on any of them.
     */
    @GameTest(template = PLATFORM)
    public static void everyWayATierGoesInOrComesOutCountsTheSameTiersAfterwards(GameTestHelper helper) {
        Rig rig = new Rig(helper);

        // In, where no pad has one and the label says nothing yet.
        rig.way("a left click with five on the cursor", NONE, hand -> {
            hand.cursor(GOLD, 5);
            hand.click(hand.tierSlot(), 0, ClickType.PICKUP);
        }, "GOLD GOLD GOLD", "", "2 GOLD", "");
        rig.way("a right click with five on the cursor", NONE, hand -> {
            hand.cursor(GOLD, 5);
            hand.click(hand.tierSlot(), 1, ClickType.PICKUP);
        }, "GOLD GOLD GOLD", "", "2 GOLD", "");
        rig.way("a left click with the last one on the cursor", NONE, hand -> {
            hand.cursor(GOLD, 1);
            hand.bag(BAG, GOLD, 4);
            hand.click(hand.tierSlot(), 0, ClickType.PICKUP);
        }, "GOLD GOLD GOLD", "2 GOLD", "", "");
        rig.way("a shift-click out of the bag", NONE, hand -> {
            hand.bag(BAG, GOLD, 5);
            hand.click(hand.slotOf(BAG), 0, ClickType.QUICK_MOVE);
        }, "GOLD GOLD GOLD", "2 GOLD", "", "");
        rig.way("a number key over the slot", NONE, hand -> {
            hand.bag(0, GOLD, 5);
            hand.click(hand.tierSlot(), 0, ClickType.SWAP);
        }, "GOLD GOLD GOLD", "2 GOLD", "", "");
        rig.way("the off hand's key over the slot", NONE, hand -> {
            hand.bag(Inventory.SLOT_OFFHAND, GOLD, 5);
            hand.click(hand.tierSlot(), Inventory.SLOT_OFFHAND, ClickType.SWAP);
        }, "GOLD GOLD GOLD", "2 GOLD", "", "");
        rig.way("a drag that ends in the slot it began in", NONE, hand -> {
            hand.cursor(GOLD, 5);
            hand.drag(0, hand.tierSlot());
        }, "GOLD GOLD GOLD", "", "2 GOLD", "");
        rig.way("a drag over the slot and two of the bag's", NONE, hand -> {
            hand.cursor(GOLD, 5);
            hand.drag(0, hand.slotOf(BAG), hand.tierSlot(), hand.slotOf(BAG + 1));
        }, "GOLD GOLD GOLD", "2 GOLD", "", "");
        rig.way("a right drag over the slot and one of the bag's", NONE, hand -> {
            hand.cursor(GOLD, 5);
            hand.drag(1, hand.slotOf(BAG), hand.tierSlot());
        }, "GOLD GOLD GOLD", "1 GOLD", "1 GOLD", "");
        rig.way("five used crouched on a pad", NONE, hand -> hand.crouchUse(GOLD, 5), "GOLD GOLD GOLD", "2 GOLD", "", "");
        rig.way("one with a name of its own used crouched, and plain ones in the bag", NONE, hand -> {
            hand.bag(BAG, GOLD, 5);
            hand.player.getInventory().getItem(BAG).set(DataComponents.CUSTOM_NAME, Component.literal("Mine"));
            hand.crouchUse(GOLD, 1);
        }, "GOLD GOLD GOLD", "3 GOLD", "", "");
        rig.way("two for three pads, out of a hand", NONE, hand -> {
            hand.cursor(GOLD, 1);
            hand.bag(BAG, GOLD, 1);
            hand.click(hand.tierSlot(), 0, ClickType.PICKUP);
        }, "GOLD GOLD NONE", "", "", "");

        // Another one for the one they have.
        rig.way("a click that swaps the pad's for the one on the cursor", IRON, hand -> {
            hand.cursor(GOLD, 1);
            hand.bag(BAG, GOLD, 4);
            hand.click(hand.tierSlot(), 0, ClickType.PICKUP);
        }, "GOLD GOLD GOLD", "2 IRON 2 GOLD", "1 IRON", "");
        rig.way("a number key that swaps the pad's for one", IRON, hand -> {
            hand.bag(0, GOLD, 1);
            hand.bag(BAG, GOLD, 4);
            hand.click(hand.tierSlot(), 0, ClickType.SWAP);
        }, "GOLD GOLD GOLD", "3 IRON 2 GOLD", "", "");
        rig.way("a number key that swaps the pad's for one of five", IRON, hand -> {
            hand.bag(0, GOLD, 5);
            hand.click(hand.tierSlot(), 0, ClickType.SWAP);
        }, "GOLD GOLD GOLD", "3 IRON 2 GOLD", "", "");
        rig.way("the off hand's key that swaps the pad's for one", IRON, hand -> {
            hand.bag(Inventory.SLOT_OFFHAND, GOLD, 1);
            hand.bag(BAG, GOLD, 2);
            hand.click(hand.tierSlot(), Inventory.SLOT_OFFHAND, ClickType.SWAP);
        }, "GOLD GOLD GOLD", "3 IRON", "", "");
        rig.way("the same with no room in the bag", IRON, hand -> {
            hand.fillTheBag();
            hand.bag(0, GOLD, 5);
            hand.click(hand.tierSlot(), 0, ClickType.SWAP);
        }, "GOLD GOLD GOLD", "2 GOLD", "", "3 IRON");
        rig.way("five of a better tier used crouched", IRON, hand -> hand.crouchUse(GOLD, 5), "GOLD GOLD GOLD", "3 IRON 2 GOLD", "", "");
        rig.way("a lower tier used crouched", GOLD, hand -> hand.crouchUse(IRON, 5), "GOLD GOLD GOLD", "5 IRON", "", "");
        rig.way("a lower tier swapped in by a click", GOLD, hand -> {
            hand.cursor(IRON, 1);
            hand.bag(BAG, IRON, 2);
            hand.click(hand.tierSlot(), 0, ClickType.PICKUP);
        }, "IRON IRON IRON", "2 GOLD", "1 GOLD", "");
        rig.way("a better tier for two of three pads", IRON, hand -> {
            hand.bag(BAG, GOLD, 1);
            hand.crouchUse(GOLD, 1);
        }, "GOLD GOLD IRON", "2 IRON", "", "");
        rig.way("a shift-click onto a slot that is taken", IRON, hand -> {
            hand.bag(BAG, GOLD, 5);
            hand.click(hand.slotOf(BAG), 0, ClickType.QUICK_MOVE);
        }, "IRON IRON IRON", "5 GOLD", "", "");
        rig.way("a click with five on the cursor on a slot that is taken", IRON, hand -> {
            hand.cursor(GOLD, 5);
            hand.click(hand.tierSlot(), 0, ClickType.PICKUP);
        }, "IRON IRON IRON", "", "5 GOLD", "");

        // Out.
        rig.way("a left click with nothing on the cursor", GOLD, hand -> hand.click(hand.tierSlot(), 0, ClickType.PICKUP),
                "NONE NONE NONE", "2 GOLD", "1 GOLD", "");
        rig.way("a right click with nothing on the cursor", GOLD, hand -> hand.click(hand.tierSlot(), 1, ClickType.PICKUP),
                "NONE NONE NONE", "2 GOLD", "1 GOLD", "");
        rig.way("a shift-click on the slot", GOLD, hand -> hand.click(hand.tierSlot(), 0, ClickType.QUICK_MOVE),
                "NONE NONE NONE", "3 GOLD", "", "");
        rig.way("a number key of a free slot", GOLD, hand -> hand.click(hand.tierSlot(), 3, ClickType.SWAP), "NONE NONE NONE", "3 GOLD", "", "");
        rig.way("the off hand's key with the hand free", GOLD, hand -> hand.click(hand.tierSlot(), Inventory.SLOT_OFFHAND, ClickType.SWAP),
                "NONE NONE NONE", "3 GOLD", "", "");
        rig.way("a number key of a slot with dirt in it", GOLD, hand -> {
            hand.player.getInventory().setItem(3, new ItemStack(Items.DIRT));
            hand.click(hand.tierSlot(), 3, ClickType.SWAP);
        }, "GOLD GOLD GOLD", "", "", "");
        rig.way("the drop key over the slot", GOLD, hand -> hand.click(hand.tierSlot(), 0, ClickType.THROW), "NONE NONE NONE", "2 GOLD", "", "1 GOLD");
        rig.way("the drop key with control", GOLD, hand -> hand.click(hand.tierSlot(), 1, ClickType.THROW), "NONE NONE NONE", "2 GOLD", "", "1 GOLD");
        rig.way("a double click that gathers what is like the one on the cursor", GOLD, hand -> {
            hand.cursor(GOLD, 1);
            hand.click(hand.slotOf(BAG), 0, ClickType.PICKUP_ALL);
        }, "NONE NONE NONE", "2 GOLD", "2 GOLD", "");
        rig.way("a left click with no room in the bag", GOLD, hand -> {
            hand.fillTheBag();
            hand.click(hand.tierSlot(), 0, ClickType.PICKUP);
        }, "NONE NONE NONE", "", "1 GOLD", "2 GOLD");
        rig.way("the same, and the window shut with it on the cursor", GOLD, hand -> {
            hand.fillTheBag();
            hand.click(hand.tierSlot(), 0, ClickType.PICKUP);
            hand.player.closeContainer();
        }, "NONE NONE NONE", "", "", "3 GOLD");
        rig.way("out, and back in with a click", GOLD, hand -> {
            hand.click(hand.tierSlot(), 0, ClickType.PICKUP);
            hand.click(hand.tierSlot(), 0, ClickType.PICKUP);
        }, "GOLD GOLD GOLD", "", "", "");

        // Settings that name a tier, brought by hand.
        rig.way("settings with a tier imported", IRON, hand -> {
            hand.bag(BAG, GOLD, 5);
            hand.menu.importText(hand.settingsWith(GOLD));
        }, "GOLD GOLD GOLD", "3 IRON 2 GOLD", "", "");
        rig.way("settings with a tier the player has not, imported", IRON, hand -> hand.menu.importText(hand.settingsWith(GOLD)),
                "IRON IRON IRON", "", "", "");
        rig.way("settings without a tier imported", IRON, hand -> hand.menu.importText(hand.settingsWith(NONE)), "IRON IRON IRON", "", "", "");
        rig.way("a Config Card with a tier used on one pad", IRON, hand -> {
            hand.bag(BAG, GOLD, 5);
            hand.card(hand.settings(GOLD), SOURCE_PAD, false);
        }, "GOLD IRON IRON", "1 IRON 4 GOLD", "", "");
        rig.way("a Config Card with a tier used on the whole row", IRON, hand -> {
            hand.bag(BAG, GOLD, 5);
            hand.card(hand.settings(GOLD), SOURCE_PAD, true);
            rig.middle = GOLD;
        }, "GOLD GOLD GOLD", "3 IRON 1 GOLD 1 DIAMOND", "", "");

        // The label itself.
        rig.way("the label taken off a pad", GOLD, hand -> hand.menu.setLabel("", false), "GOLD GOLD GOLD", "", "", "");
        rig.way("the label taken off and taken again by a pad without a tier", GOLD, hand -> {
            hand.menu.setLabel("", false);
            hand.click(hand.tierSlot(), 0, ClickType.QUICK_MOVE);
            hand.expect("a tier out of a pad without a label", "NONE GOLD GOLD", "1 GOLD", "", "");
            hand.menu.setLabel(LABEL, false);
        }, "GOLD GOLD GOLD", "", "", "");
        rig.way("the label taken by a pad with another tier", GOLD, hand -> {
            hand.menu.setLabel("", false);
            hand.crouchUse(DIAMOND, 1);
            hand.open(SOURCE_PAD);
            hand.menu.setLabel(LABEL, false);
        }, "GOLD GOLD GOLD", "1 DIAMOND", "", "");
        rig.way("the label taken by a pad with another tier, and none of the label's in the bag", GOLD, hand -> {
            hand.menu.setLabel("", false);
            hand.click(hand.tierSlot(), 0, ClickType.THROW);
            hand.crouchUse(DIAMOND, 1);
            hand.open(SOURCE_PAD);
            hand.menu.setLabel(LABEL, false);
        }, "DIAMOND GOLD GOLD", "", "", "1 GOLD");
        rig.way("a pad with another tier putting its settings on the label", GOLD, hand -> {
            hand.menu.setLabel("", false);
            hand.crouchUse(DIAMOND, 3);
            hand.open(SOURCE_PAD);
            hand.menu.setLabel(LABEL, true);
        }, "DIAMOND DIAMOND DIAMOND", "3 GOLD", "", "");
        rig.way("a pad without a tier putting its settings on the label", GOLD, hand -> {
            hand.menu.setLabel("", false);
            hand.click(hand.tierSlot(), 0, ClickType.THROW);
            hand.bag(BAG, GOLD, 1);
            hand.menu.setLabel(LABEL, true);
        }, "GOLD GOLD GOLD", "", "", "1 GOLD");
        rig.way("the label deleted", GOLD, hand -> hand.menu.deleteLabel(LABEL), "GOLD GOLD GOLD", "", "", "");
        rig.way("a pad reset", GOLD, hand -> hand.menu.clickMenuButton(hand.player, LogicPadMenu.BUTTON_RESET), "NONE GOLD GOLD", "1 GOLD", "", "");
        rig.way("a pad taken off its network and brought back", GOLD, hand -> {
            UUID network = face(helper, SOURCE_PAD).networkId();
            hand.menu.clickMenuButton(hand.player, LogicPadMenu.BUTTON_NETWORK_LEAVE);
            hand.click(hand.tierSlot(), 0, ClickType.QUICK_MOVE);
            hand.expect("a tier out of a pad off its network", "NONE GOLD GOLD", "1 GOLD", "", "");
            manager(helper).join(face(helper, SOURCE_PAD), network);
            hand.expect("the pad back on its network", "NONE GOLD GOLD", "1 GOLD", "", "");
            hand.click(hand.tierSlot(), 8, ClickType.SWAP);
        }, "GOLD GOLD GOLD", "", "", "");
        rig.way("a pad broken", GOLD, hand -> hand.player.gameMode.destroyBlock(helper.absolutePos(FAR_PAD)), "GOLD GOLD -", "", "", "1 GOLD");

        rig.done(50);
    }

    /** The game itself makes a stack of what a creative player clicks with the middle button: it moves no pad's, and a click with it fills every pad. */
    @GameTest(template = PLATFORM)
    public static void aCreativePlayersMiddleClickMovesNoPadsTier(GameTestHelper helper) {
        Rig rig = new Rig(helper);
        Hand hand = rig.fresh(GOLD);
        hand.player.gameMode.changeGameModeForPlayer(GameType.CREATIVE);
        hand.click(hand.tierSlot(), 2, ClickType.CLONE);
        int cloned = hand.menu.getCarried().getCount();
        helper.assertTrue(cloned > 1 && hand.menu.getCarried().is(ModItems.GOLD_TIER_UPGRADE.get()), "the rig: a stack on the cursor, not " + cloned);
        helper.assertValueEqual(rig.pads(), "GOLD GOLD GOLD", "the pads after a middle click on the tier");
        hand.menu.setCarried(ModItems.DIAMOND_TIER_UPGRADE.toStack());
        hand.bag(BAG, DIAMOND, 2);
        hand.click(hand.tierSlot(), 0, ClickType.PICKUP);
        helper.assertValueEqual(rig.pads(), "DIAMOND DIAMOND DIAMOND", "the pads after a creative player put a diamond tier in");
        helper.assertValueEqual(hand.bag() + ", on the cursor " + hand.cursor(), "2 GOLD, on the cursor 1 GOLD", "what they have of it");
        helper.succeed();
    }

    /**
     * Two players in two pads of one label, clicking in turns: what comes out goes to whoever took it out, what goes in is
     * paid by whoever put it in, and the other's cursor and bag are never touched.
     */
    @GameTest(template = PLATFORM)
    public static void twoPlayersInTwoPadsOfALabelEachPayAndGetTheirOwn(GameTestHelper helper) {
        Rig rig = new Rig(helper);
        Hand one = rig.fresh(GOLD);
        Hand two = rig.another("ag-two", NEAR_PAD);
        two.cursor(DIAMOND, 1);
        two.bag(BAG, DIAMOND, 2);

        one.click(one.tierSlot(), 0, ClickType.PICKUP);
        two.menu.broadcastChanges();
        helper.assertValueEqual(rig.pads(), "NONE NONE NONE", "the pads after the first player took one out");
        helper.assertValueEqual(one.has(), "2 GOLD, on the cursor 1 GOLD", "what the first player has then");
        helper.assertValueEqual(two.has(), "2 DIAMOND, on the cursor 1 DIAMOND", "what the second player has then");

        two.click(two.tierSlot(), 0, ClickType.PICKUP);
        one.menu.broadcastChanges();
        helper.assertValueEqual(rig.pads(), "DIAMOND DIAMOND DIAMOND", "the pads after the second player put one in");
        helper.assertValueEqual(two.has(), ", on the cursor ", "what the second player has then");

        // The first one's click was made while the slot looked empty, and swaps instead.
        one.click(one.tierSlot(), 0, ClickType.PICKUP);
        helper.assertValueEqual(rig.pads(), "GOLD GOLD GOLD", "the pads after the first player clicked again");
        helper.assertValueEqual(one.has(), "2 DIAMOND, on the cursor 1 DIAMOND", "what the first player has then");
        helper.assertValueEqual(two.has(), ", on the cursor ", "what the second player has then");
        helper.succeed();
    }

    /**
     * Two players do anything a player can do to the tiers of two labels and four pads, in an order drawn by chance: after
     * every step there are as many of each tier as before it, and no pad holds more than one.
     */
    @GameTest(template = PLATFORM, timeoutTicks = 100_000_000)
    public static void nothingTwoPlayersDoToLabelledPadsMakesOrLosesATier(GameTestHelper helper) {
        Rig rig = new Rig(helper);
        List<Hand> hands = List.of(rig.fresh(NONE), rig.another("ag-two", NEAR_PAD));
        RandomSource random = RandomSource.create(28_12);
        for (Hand hand : hands) {
            for (int tier = 1; tier < 4; tier++) {
                hand.bag(tier, MachineTier.values()[tier], 5);
                hand.bag(tier + BAG, MachineTier.values()[tier], 5);
            }
        }
        Map<MachineTier, Integer> before = rig.everywhere();
        Deque<String> last = new ArrayDeque<>();
        int[] moved = {0};
        helper.startSequence()
                .thenExecuteFor(150 * RandomClickTests.ROUNDS, () -> {
                    hands.forEach(hand -> hand.player.containerMenu.broadcastChanges());
                    rig.countsAreRight(String.join(" | ", last));
                    for (int step = 0; step < 12; step++) {
                        String pads = rig.pads() + face(helper, MIDDLE_PAD).tier();
                        last.addLast(hands.get(random.nextInt(2)).anything(random));
                        if (last.size() > 8) {
                            last.removeFirst();
                        }
                        moved[0] += pads.equals(rig.pads() + face(helper, MIDDLE_PAD).tier()) ? 0 : 1;
                        Map<MachineTier, Integer> now = rig.everywhere();
                        if (!now.equals(before)) {
                            throw new GameTestAssertException("there were " + before + " and are " + now + " after: " + String.join(" | ", last));
                        }
                    }
                    rig.sweep();
                    hands.get(random.nextInt(2)).pickUp();
                })
                .thenExecute(() -> {
                    ActualGenerators.LOGGER.info("[random] labelled pads: {} steps moved a tier", moved[0]);
                    helper.assertTrue(moved[0] > 150, "the steps move tiers: " + moved[0]);
                })
                .thenSucceed();
    }

    // ------------------------------------------------------------------ what moves none

    /** Only a hand on a tier changes what the label says of it: pads of an older world keep the tiers they have through every other change. */
    @GameTest(template = PLATFORM)
    public static void aLabelSaysNothingOfTiersUntilAHandTouchesOne(GameTestHelper helper) {
        Rig rig = new Rig(helper);
        Hand hand = rig.fresh(NONE);
        rig.set(IRON, GOLD, NONE);
        hand.bag(BAG, IRON, 5);
        hand.bag(BAG + 1, GOLD, 5);
        helper.assertTrue(hand.menu.labelTier() == null, "a label from before says " + hand.menu.labelTier() + " of tiers");
        hand.menu.clickMenuButton(hand.player, LogicPadMenu.BUTTON_CHANNEL_BASE + ITEMS);
        hand.menu.clickMenuButton(hand.player, LogicPadMenu.BUTTON_TAB_BASE + TransferKind.ITEM.ordinal());
        hand.menu.setNumber(LogicPadMenu.FIELD_KEEP_IN, 7);
        helper.assertValueEqual(items(helper, FAR_PAD).keep(PadAction.IN), 7, "a number typed on one pad is on the others");
        hand.menu.clickMenuButton(hand.player, LogicPadMenu.BUTTON_INSERT);
        hand.open(FAR_PAD);
        hand.menu.setLabel("", false);
        hand.menu.setLabel(LABEL, false);
        hand.menu.setLabel(LABEL, true);
        rig.reload(NEAR_PAD);
        rig.inTheWorldReadAgain(() -> {
            LABELLED.forEach(rig::reload);
            helper.assertValueEqual(rig.window(SOURCE_PAD).otherTiers(), 0, "the pads the banner counts in the world read again");
        });
        LABELLED.forEach(rig::reload);
        helper.assertValueEqual(rig.pads(), "IRON GOLD NONE", "the pads of a label that says nothing of tiers, after changes that are none of a tier");
        helper.assertValueEqual(hand.has(), "5 IRON 5 GOLD, on the cursor ", "what the player has");
        helper.assertValueEqual(rig.window(SOURCE_PAD).otherTiers(), 0, "the pads the banner counts");

        hand.open(FAR_PAD);
        hand.click(hand.slotOf(BAG + 1), 0, ClickType.QUICK_MOVE);
        helper.assertValueEqual(rig.pads(), "GOLD GOLD GOLD", "the pads once a hand put a gold one into the third");
        hand.open(SOURCE_PAD);
        hand.menu.setNumber(LogicPadMenu.FIELD_KEEP_IN, 9);
        face(helper, FAR_PAD).upgradeHandler().setStackInSlot(PadFace.SLOT_TIER, ModItems.IRON_TIER_UPGRADE.toStack());
        hand.menu.setNumber(LogicPadMenu.FIELD_KEEP_IN, 11);
        helper.assertValueEqual(items(helper, FAR_PAD).keep(PadAction.IN), 11, "the last number is on the third pad");
        helper.assertValueEqual(rig.pads(), "GOLD GOLD IRON", "a number typed on a label that says gold leaves the pad with another tier alone");
        helper.succeed();
    }

    /**
     * A label stands for the tier of the pad it came with, whichever door it came by; one that came with none says nothing
     * of tiers, so a pad that has one keeps it as it takes the label.
     */
    @GameTest(template = PLATFORM)
    public static void aNewLabelStandsForTheTierItCameWithAndForNoneOnlyByHand(GameTestHelper helper) {
        Rig rig = new Rig(helper);
        LinkNetworkManager manager = manager(helper);
        Map<String, Consumer<Hand>> doors = new TreeMap<>(Map.of(
                "typed in the window", hand -> hand.menu.setLabel("new", false),
                "brought by a pad that joined", hand -> {
                    PadFace pad = face(helper, SOURCE_PAD);
                    UUID network = pad.networkId();
                    manager.leave(pad);
                    pad.setLabel("new");
                    manager.join(pad, network);
                },
                "pasted with a card", hand -> {
                    face(helper, SOURCE_PAD).setLabel("new");
                    PadSnapshot settings = hand.settings(face(helper, SOURCE_PAD).tier());
                    face(helper, SOURCE_PAD).setLabel("");
                    hand.card(settings, SOURCE_PAD, false);
                },
                "imported", hand -> {
                    face(helper, SOURCE_PAD).setLabel("new");
                    String settings = hand.settingsWith(face(helper, SOURCE_PAD).tier());
                    face(helper, SOURCE_PAD).setLabel("");
                    hand.menu.importText(settings);
                }));
        List<String> wrong = new ArrayList<>();
        doors.forEach((door, act) -> {
            for (MachineTier tier : List.of(NONE, IRON)) {
                // Gone before the window opens: one that still lists it would say that it was deleted.
                manager.deleteLabel(face(helper, SOURCE_PAD).networkId(), "new", rig.owner);
                Hand hand = rig.fresh(tier);
                act.accept(hand);
                MachineTier says = manager.labelTier(face(helper, SOURCE_PAD));
                face(helper, NEAR_PAD).upgradeHandler().setStackInSlot(PadFace.SLOT_TIER, stack(GOLD, 1));
                hand.bag(BAG, IRON, 1);
                hand.open(NEAR_PAD);
                hand.menu.setLabel("new", false);
                String is = face(helper, SOURCE_PAD).label() + " says " + says + ", the pads " + rig.pads() + ", bag " + hand.bag();
                String should = tier == NONE ? "new says null, the pads NONE GOLD NONE, bag 1 IRON" : "new says IRON, the pads IRON IRON IRON, bag 1 GOLD";
                if (!is.equals(should)) {
                    wrong.add("a label " + door + " by a pad with " + tier + ": " + is + "; should be " + should);
                }
            }
        });
        helper.assertTrue(wrong.isEmpty(), String.join("; ", wrong));
        helper.succeed();
    }

    // ------------------------------------------------------------------ who is counted

    /** Too few: whoever gets none keeps what it has and is counted in every window of the label, until it has the label's. */
    @GameTest(template = PLATFORM)
    public static void aPadThereWasNoTierForIsCountedUntilItHasTheLabels(GameTestHelper helper) {
        Rig rig = new Rig(helper);
        Hand hand = rig.fresh(IRON);
        hand.bag(BAG, GOLD, 1);
        hand.crouchUse(GOLD, 1);
        helper.assertValueEqual(rig.pads(), "GOLD GOLD IRON", "the rig: gold for two of three pads");
        helper.assertTrue(LogicPadTests.heard(hand.player).contains("item.actualgenerators.tier_upgrade.installed.label.one"),
                "a hand is told that one pad has another tier; it heard " + LogicPadTests.heard(hand.player));
        for (BlockPos pad : LABELLED) {
            LogicPadMenu window = rig.window(pad);
            helper.assertValueEqual(window.otherTiers(), 1, "the pads counted in the window of " + pad);
            helper.assertValueEqual(window.labelTier(), GOLD, "the tier the label stands for, in the window of " + pad);
            helper.assertValueEqual(window.missingFilters(), 0, "the pads without a filter, of which there are none");
        }
        helper.assertValueEqual(rig.window(MIDDLE_PAD).otherTiers(), 0, "the pads counted in the window of a pad without the label");
        // As its chunk loads and as the world does: nobody is there to give it one.
        rig.inTheWorldReadAgain(() -> {
            LABELLED.forEach(rig::reload);
            helper.assertValueEqual(rig.pads(), "GOLD GOLD IRON", "the pads as they are read again");
            helper.assertValueEqual(rig.window(SOURCE_PAD).otherTiers(), 1, "the pads counted after they are read again");
            helper.assertValueEqual(rig.window(SOURCE_PAD).labelTier(), GOLD, "the tier the label stands for after it is read again");
        });
        LABELLED.forEach(rig::reload);

        hand.bag(BAG + 1, GOLD, 1);
        hand.open(FAR_PAD);
        hand.click(hand.tierSlot(), 0, ClickType.QUICK_MOVE);
        helper.assertValueEqual(rig.pads(), "NONE NONE NONE", "the pads after the counted one's was taken out");
        helper.assertValueEqual(hand.bag(), "3 IRON 3 GOLD", "all of them back with the player");
        helper.assertValueEqual(rig.window(SOURCE_PAD).otherTiers(), 0, "the pads counted then");
        helper.succeed();
    }

    /** The counted pad gives up its tier for the label's, brought by a hand; breaking it, resetting it or taking its label off counts it no longer. */
    @GameTest(template = PLATFORM)
    public static void aCountedPadIsCountedNoLongerOnceItIsSettledOrGone(GameTestHelper helper) {
        Map<String, Consumer<Hand>> ways = Map.of(
                "the label's tier was put into it", hand -> {
                    hand.cursor(GOLD, 1);
                    hand.click(hand.tierSlot(), 0, ClickType.PICKUP);
                },
                "it was reset", hand -> hand.menu.clickMenuButton(hand.player, LogicPadMenu.BUTTON_RESET),
                "its label was taken off", hand -> hand.menu.setLabel("", false),
                "it left the network", hand -> hand.menu.clickMenuButton(hand.player, LogicPadMenu.BUTTON_NETWORK_LEAVE),
                "it was broken", hand -> hand.player.gameMode.destroyBlock(helper.absolutePos(FAR_PAD)));
        List<String> wrong = new ArrayList<>();
        ways.forEach((what, act) -> {
            Rig rig = new Rig(helper);
            Hand hand = rig.fresh(IRON);
            hand.bag(BAG, GOLD, 1);
            hand.crouchUse(GOLD, 1);
            helper.assertValueEqual(rig.window(SOURCE_PAD).otherTiers(), 1, "the rig: one pad is counted");
            Hand other = rig.another("ag-settles", FAR_PAD);
            act.accept(other);
            int counted = rig.window(SOURCE_PAD).otherTiers();
            if (counted != 0) {
                wrong.add("after " + what + " the label still counts " + counted);
            }
        });
        helper.assertTrue(wrong.isEmpty(), String.join("; ", wrong));
        helper.succeed();
    }

    /**
     * Four labels, each with a pad here and one in a chunk that goes out of the world: a tier is put in, a better one is put
     * in, one is taken out, and the fourth label is deleted. The pads that were away keep the tiers they have, are counted from
     * the tick their chunk is back, and the fourth has no label any more. Another pad of the network counts nothing meanwhile.
     */
    @GameTest(template = PLATFORM, timeoutTicks = 1200)
    public static void padsInAChunkThatWasAwayKeepTheirTiersAndAreCountedWhenItIsBack(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        LinkNetworkManager manager = manager(helper);
        HeldChunks chunk = new HeldChunks(helper, -71_600, -71_000);
        List<BlockPos> here = List.of(SOURCE_PAD, NEAR_PAD, FAR_PAD, MIDDLE_PAD);
        List<String> labels = List.of("none to gold", "iron to gold", "gold to none", "deleted");
        List<MachineTier> before = List.of(NONE, IRON, GOLD, GOLD);
        PadFace[] away = new PadFace[4];
        Rig rig = new Rig(helper);
        Hand hand = rig.another("ag-stays", SOURCE_PAD);
        UUID network = face(helper, SOURCE_PAD).networkId();
        chunk.hold(HeldChunks.TICKED);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(chunk.isThere(), "the chunk is there"))
                .thenExecute(() -> {
                    for (int each = 0; each < away.length; each++) {
                        BlockPos at = chunk.at(2 + 3 * each, 100, 4);
                        level.setBlock(at.north(), Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
                        away[each] = PadHardeningTests.laidPad(level, at);
                        manager.join(away[each], network);
                        for (PadFace pad : List.of(face(helper, here.get(each)), away[each])) {
                            pad.upgradeHandler().setStackInSlot(PadFace.SLOT_TIER, stack(before.get(each), 1));
                            manager.relabel(pad, labels.get(each), false, null);
                        }
                    }
                    manager.passNow(network, level.getGameTime());
                    chunk.hold(HeldChunks.ONLY_IN_MEMORY);
                })
                .thenWaitUntil(() -> {
                    manager.passNow(network, level.getGameTime());
                    helper.assertTrue(!chunk.isThere(), "the chunk is only in memory");
                })
                .thenIdle(5)
                .thenExecute(() -> {
                    manager.passNow(network, level.getGameTime());
                    hand.crouchUse(GOLD, 5);
                    rightClick(helper, hand.player, NEAR_PAD, true);
                    hand.open(FAR_PAD);
                    hand.click(hand.tierSlot(), 0, ClickType.QUICK_MOVE);
                    hand.menu.deleteLabel("deleted");
                    helper.assertValueEqual(hand.bag(), "1 IRON 4 GOLD", "the player's tiers after two pads were given one and one gave one up");
                    for (BlockPos pad : here) {
                        helper.assertValueEqual(rig.window(pad).otherTiers(), 0, "the pads counted while the chunk is away, at " + pad);
                    }
                    chunk.hold(HeldChunks.TICKED);
                })
                .thenWaitUntil(() -> {
                    manager.passNow(network, level.getGameTime());
                    helper.assertTrue(chunk.isThere(), "the chunk is back");
                })
                .thenWaitUntil(() -> helper.assertTrue(level.isPositionEntityTicking(chunk.at(2, 100, 4)), "the chunk is ticked"))
                .thenIdle(10)
                .thenExecute(() -> {
                    manager.passNow(network, level.getGameTime());
                    List<String> is = new ArrayList<>();
                    for (int each = 0; each < away.length; each++) {
                        is.add(away[each].label() + ": " + away[each].tier() + ", counted " + rig.window(here.get(each)).otherTiers());
                    }
                    List<String> known = manager.labels(network);
                    manager.delete(network, null);
                    for (PadFace pad : away) {
                        manager.leave(pad);
                    }
                    chunk.letGo();
                    helper.assertValueEqual(is, List.of("none to gold: NONE, counted 1", "iron to gold: IRON, counted 1", "gold to none: GOLD, counted 1",
                            ": GOLD, counted 0"), "the pads that were away");
                    helper.assertValueEqual(known.stream().sorted().toList(), List.of("gold to none", "iron to gold", "none to gold"), "the labels of the network");
                })
                .thenSucceed();
    }

    // ------------------------------------------------------------------ nobody to pay or to be paid

    /**
     * With nobody there the label says what it says and no tier moves: whoever has left was saved with what they carried before
     * their window shut, whoever is dead has dropped it, and a machine that plays a player has no bag of its own.
     */
    @GameTest(template = PLATFORM)
    public static void noTierMovesForSomebodyWhoIsNotThere(GameTestHelper helper) {
        Rig rig = new Rig(helper);
        ServerPlayer dead = rig.fresh(IRON).player;
        dead.setHealth(0);
        ServerPlayer gone = rig.fresh(IRON).player;
        gone.disconnect();
        ServerPlayer removed = rig.fresh(IRON).player;
        removed.setRemoved(net.minecraft.world.entity.Entity.RemovalReason.UNLOADED_WITH_PLAYER);
        ServerPlayer machine = FakePlayerFactory.get(helper.getLevel(), new GameProfile(UUID.randomUUID(), "ag-machine"));
        List<String> wrong = new ArrayList<>();
        for (Player player : Arrays.asList(null, dead, gone, removed, machine)) {
            String who = player == null ? "nobody" : player == dead ? "a dead player" : player == gone ? "one who left" : player == removed ? "one taken out of the world" : "a machine";
            for (MachineTier to : List.of(GOLD, NONE)) {
                rig.fresh(IRON);
                if (player != null) {
                    player.getInventory().clearContent();
                    player.getInventory().setItem(BAG, ModItems.GOLD_TIER_UPGRADE.toStack(5));
                }
                face(helper, SOURCE_PAD).upgradeHandler().setStackInSlot(PadFace.SLOT_TIER, stack(to, 1));
                manager(helper).publishTier(face(helper, SOURCE_PAD), player);
                String is = rig.pads() + ", " + (player == null ? "5 GOLD" : count(player.getInventory())) + ", ground " + rig.ground()
                        + ", counted " + manager(helper).padsOfAnotherTier(face(helper, SOURCE_PAD));
                String should = to + " IRON IRON, 5 GOLD, ground , counted 2";
                if (!is.equals(should)) {
                    wrong.add(who + " and " + to + ": " + is + ", should be " + should);
                }
            }
        }
        helper.assertTrue(wrong.isEmpty(), wrong.size() + " of 10 moved a tier for somebody who is not there: " + String.join("; ", wrong));
        helper.succeed();
    }

    /** Whoever the network is not shared with moves no tier of a label and deletes none, whatever way they come. */
    @GameTest(template = PLATFORM)
    public static void aStrangerNeitherMovesALabelsTierNorDeletesIt(GameTestHelper helper) {
        Rig rig = new Rig(helper);
        rig.onTheOwners();
        Hand hers = rig.fresh(IRON);
        UUID network = face(helper, SOURCE_PAD).networkId();
        LinkNetworkManager manager = manager(helper);
        hers.crouchUse(GOLD, 5);
        helper.assertValueEqual(rig.pads() + ", " + hers.bag(), "IRON IRON IRON, 5 GOLD", "the pads and the stranger's bag after a crouch-use");
        face(helper, SOURCE_PAD).upgradeHandler().setStackInSlot(PadFace.SLOT_TIER, ItemStack.EMPTY);
        manager.publishTier(face(helper, SOURCE_PAD), hers.player);
        manager.settleTier(face(helper, SOURCE_PAD), hers.player);
        helper.assertValueEqual(rig.pads() + ", " + hers.bag(), "NONE IRON IRON, 5 GOLD", "the pads and the bag of a stranger who asks for the label's");
        helper.assertFalse(manager.deleteLabel(network, LABEL, hers.player), "a stranger's deletion was answered");
        hers.open(SOURCE_PAD);
        helper.assertFalse(hers.menu.mayDeleteLabels(), "a stranger's window has bins");
        hers.menu.deleteLabel(LABEL);
        helper.assertTrue(manager.labels(network).contains(LABEL) && LABEL.equals(face(helper, NEAR_PAD).label()), "a stranger deleted the label");
        helper.assertTrue(manager.deleteLabel(network, LABEL, rig.owner), "the owner's deletion was not answered");
        helper.succeed();
    }

    /**
     * Everybody may use a Public network, and nobody's upgrades but their own: a visitor's hand on one pad of a label
     * moves the tiers of the others only where every pad wearing it is the visitor's.
     */
    @GameTest(template = PLATFORM)
    public static void aVisitorOnAPublicNetworkTakesNobodysTiers(GameTestHelper helper) {
        Rig rig = new Rig(helper);
        rig.onTheOwners();
        LinkNetworkManager manager = manager(helper);
        UUID network = face(helper, SOURCE_PAD).networkId();
        helper.assertTrue(manager.share(network, rig.owner, Sharing.PUBLIC), "the rig: the owner makes it public");
        Hand hers = rig.fresh(IRON);
        for (BlockPos pad : LABELLED) {
            face(helper, pad).setPlacer(rig.owner.getUUID());
        }
        face(helper, SOURCE_PAD).setPlacer(hers.player.getUUID());
        // One of their own among the owner's: it alone changes, and the label stands for what it stood for.
        hers.crouchUse(GOLD, 5);
        helper.assertValueEqual(rig.pads() + ", " + hers.bag(), "GOLD IRON IRON, 1 IRON 4 GOLD", "the pads and the visitor's bag after a crouch-use");
        helper.assertValueEqual(manager.labelTier(face(helper, NEAR_PAD)), IRON, "what the label stands for");
        helper.assertValueEqual(manager.padsOfAnotherTier(face(helper, NEAR_PAD)), 1, "the pads counted");
        // An old pad is nobody's, so it is not the visitor's either.
        face(helper, SOURCE_PAD).setPlacer(hers.player.getUUID());
        face(helper, NEAR_PAD).setPlacer(null);
        manager.relabel(face(helper, SOURCE_PAD), LABEL, true, hers.player);
        helper.assertValueEqual(rig.pads() + ", " + hers.bag(), "GOLD IRON IRON, 1 IRON 4 GOLD", "the pads and the visitor's bag after their settings went onto the label");

        for (BlockPos pad : LABELLED) {
            face(helper, pad).setPlacer(hers.player.getUUID());
        }
        manager.publishTier(face(helper, SOURCE_PAD), hers.player);
        helper.assertValueEqual(rig.pads() + ", " + hers.bag(), "GOLD GOLD GOLD, 3 IRON 2 GOLD", "the pads and the visitor's bag once all of them are the visitor's");
        // Whoever was invited is no visitor.
        for (BlockPos pad : LABELLED) {
            face(helper, pad).setPlacer(rig.owner.getUUID());
        }
        manager.invite(network, rig.owner, hers.player.getUUID(), "ag-hand");
        hers.player.getInventory().clearContent();
        hers.has.clear();
        hers.crouchUse(DIAMOND, 3);
        helper.assertValueEqual(rig.pads() + ", " + hers.bag(), "DIAMOND DIAMOND DIAMOND, 3 GOLD", "the pads and the bag of somebody who was invited");
        helper.succeed();
    }

    /** A player's ninth change of a tick goes out to the label's pads in the next one, and its tiers are paid then; a window shut before that pays as it shuts. */
    @GameTest(template = PLATFORM)
    public static void aStormOfTierClicksGoesOutATickLater(GameTestHelper helper) {
        Rig rig = new Rig(helper);
        Hand[] hands = new Hand[1];
        helper.startSequence()
                .thenExecute(() -> {
                    hands[0] = rig.fresh(NONE);
                    storm(hands[0]);
                    helper.assertValueEqual(rig.pads() + ", " + hands[0].has(), "GOLD NONE NONE, 4 GOLD, on the cursor ", "the pads in the tick of too many clicks");
                    hands[0].menu.broadcastChanges();
                    helper.assertValueEqual(rig.pads(), "GOLD NONE NONE", "the pads after the game went by in the same tick");
                })
                .thenExecuteAfter(1, () -> {
                    hands[0].menu.broadcastChanges();
                    helper.assertValueEqual(rig.pads() + ", " + hands[0].has(), "GOLD GOLD GOLD, 2 GOLD, on the cursor ", "the pads a tick later");
                    Hand shuts = rig.fresh(NONE);
                    storm(shuts);
                    shuts.player.closeContainer();
                    helper.assertValueEqual(rig.pads() + ", " + shuts.bag(), "GOLD GOLD GOLD, 2 GOLD", "the pads after the window shut with a change owed");
                    Hand leaves = rig.fresh(NONE);
                    storm(leaves);
                    leaves.player.disconnect();
                    leaves.player.closeContainer();
                    helper.assertValueEqual(rig.pads() + ", " + leaves.bag(), "GOLD NONE NONE, 4 GOLD", "the pads after the player left with a change owed");
                    helper.assertValueEqual(rig.window(SOURCE_PAD).otherTiers(), 2, "the pads counted then");
                })
                .thenSucceed();
    }

    private static void storm(Hand hand) {
        for (int click = 0; click < Costly.A_TICK; click++) {
            Costly.allows(hand.player);
        }
        hand.bag(BAG, GOLD, 5);
        hand.click(hand.slotOf(BAG), 0, ClickType.QUICK_MOVE);
    }

    // ------------------------------------------------------------------ deleting a label

    /** A label deleted is off the list and off every pad, and they keep all they have. */
    @GameTest(template = PLATFORM)
    public static void aDeletedLabelComesOffEveryPadAndTheyKeepWhatTheyHave(GameTestHelper helper) {
        Rig rig = new Rig(helper);
        Hand hand = rig.fresh(GOLD);
        LinkNetworkManager manager = manager(helper);
        UUID network = face(helper, SOURCE_PAD).networkId();
        for (BlockPos pad : LABELLED) {
            face(helper, pad).filterHandler().setStackInSlot(PadFace.filterSlot(ITEMS, TransferKind.ITEM), ModItems.FILTER.toStack());
        }
        hand.menu.setNumber(LogicPadMenu.FIELD_KEEP_IN, 5);
        manager.relabel(face(helper, MIDDLE_PAD), "other", true, null);
        hand.open(SOURCE_PAD);
        helper.assertTrue(hand.menu.mayDeleteLabels(), "whoever may use the network has the bins");
        hand.menu.deleteLabel(LABEL);
        helper.assertValueEqual(manager.labels(network), List.of("other"), "the labels the network still has");
        for (BlockPos pad : LABELLED) {
            helper.assertValueEqual(face(helper, pad).label(), "", "the label of the pad at " + pad);
            helper.assertValueEqual(items(helper, pad).keep(PadAction.IN), 5, "the number of the pad at " + pad);
            helper.assertTrue(face(helper, pad).filter(ITEMS, TransferKind.ITEM).is(ModItems.FILTER.get()), "the pad at " + pad + " lost its Filter");
        }
        helper.assertValueEqual(rig.pads(), "GOLD GOLD GOLD", "the pads' tiers");
        helper.assertValueEqual(face(helper, MIDDLE_PAD).label(), "other", "the label of the pad with another one");
        hand.click(hand.tierSlot(), 0, ClickType.QUICK_MOVE);
        helper.assertValueEqual(rig.pads(), "NONE GOLD GOLD", "a tier taken out of a pad that wore the label");
        helper.assertFalse(manager.deleteLabel(network, LABEL, hand.player), "a label that is gone was deleted again");
        helper.assertFalse(manager.deleteLabel(null, LABEL, hand.player), "a label of no network was deleted");
        helper.succeed();
    }

    /**
     * A pad that was away as its label was deleted loses it when it is back, and brings it back to nobody; not even where there
     * is a label of that name again, which is another one. A pad that took that one keeps it through a load.
     */
    @GameTest(template = PLATFORM)
    public static void aPadThatWasAwayAsItsLabelWasDeletedLosesItWhenItIsBack(GameTestHelper helper) {
        for (boolean again : new boolean[] {false, true}) {
            for (boolean saved : new boolean[] {false, true}) {
                Rig rig = new Rig(helper);
                Hand hand = rig.fresh(GOLD);
                UUID network = face(helper, SOURCE_PAD).networkId();
                Runnable back = rig.asItIsSavedNow(FAR_PAD);
                hand.menu.deleteLabel(LABEL);
                if (again) {
                    hand.menu.setNumber(LogicPadMenu.FIELD_KEEP_IN, 3);
                    hand.menu.setLabel(LABEL, true);
                }
                String what = (again ? "with a label of that name again" : "with no label of that name") + (saved ? ", in the world read again" : "");
                Runnable then = () -> {
                    back.run();
                    helper.assertValueEqual(face(helper, FAR_PAD).label(), "", "the label of the pad that was away, " + what);
                    helper.assertValueEqual(manager(helper).labels(network), again ? List.of(LABEL) : List.of(), "the labels the network has, " + what);
                    helper.assertValueEqual(rig.pads(), "GOLD GOLD GOLD", "the pads' tiers, " + what);
                    if (again) {
                        rig.reload(SOURCE_PAD);
                        helper.assertValueEqual(face(helper, SOURCE_PAD).label(), LABEL, "the new label of a pad that took it and was read again, " + what);
                        rig.window(FAR_PAD).setLabel(LABEL, false);
                        rig.reload(FAR_PAD);
                        helper.assertValueEqual(face(helper, FAR_PAD).label(), LABEL, "the label of the pad that took it anew, " + what);
                    }
                };
                if (saved) {
                    rig.inTheWorldReadAgain(then);
                } else {
                    then.run();
                }
            }
        }
        helper.succeed();
    }

    /** A label nobody wears any more is dropped with its tier, and one written in a save this version cannot read says nothing of tiers. */
    @GameTest(template = PLATFORM)
    public static void aLabelsTierIsReadAsFarAsItCanBe(GameTestHelper helper) {
        Rig rig = new Rig(helper);
        rig.fresh(GOLD);
        LinkNetworkManager manager = manager(helper);
        UUID network = face(helper, SOURCE_PAD).networkId();
        manager.deleteLabel(network, "nobody's", testPlayer(helper));
        for (Consumer<CompoundTag> damage : List.<Consumer<CompoundTag>>of(
                tag -> tag.getCompound("LabelTiers").putString(LABEL, "COPPER"),
                tag -> tag.putString("LabelTiers", "gone"),
                tag -> tag.remove("LabelTiers"),
                tag -> tag.getCompound("LabelTiers").putString("a label it has not", "GOLD"),
                tag -> tag.putInt("LabelsDeleted", 7),
                tag -> {
                    CompoundTag deleted = new CompoundTag();
                    deleted.putString(LABEL, "yesterday");
                    deleted.putInt("another", -4);
                    tag.put("LabelsDeleted", deleted);
                })) {
            CompoundTag whole = rig.networkSaved(damage);
            LinkNetworkManager read = LinkNetworkManager.load(whole, helper.getLevel().registryAccess());
            helper.assertTrue(read.labels(network).equals(List.of(LABEL)), "the label is read whatever is wrong with its tier: " + read.labels(network));
            CompoundTag written = Rig.network(read.save(new CompoundTag(), helper.getLevel().registryAccess()), network);
            helper.assertTrue(List.of("GOLD", "").contains(written.getCompound("LabelTiers").getString(LABEL)) && written.getCompound("LabelTiers").size() <= 1,
                    "what is written of the tiers again: " + written.getCompound("LabelTiers"));
            helper.assertValueEqual(written.getCompound("LabelsDeleted").size(), 0, "the deletions written again");
        }
        helper.succeed();
    }

    /**
     * An Amount and a Delay arrive on every pad as they were set, whatever tier it has at that moment, and are what the pad
     * does once it has the tier they were set for. Every pair of tiers, by a paste that brings its upgrade, by one that finds
     * none in the player's pockets, and by a label. They used to be cut to the tier of the moment: 64 a send off a Netherite
     * pad was "as much as I can" on a pad whose upgrade went in a line later, and that was 640.
     */
    @GameTest(template = PLATFORM)
    public static void anAmountAndADelayArriveAsTheyWereSetWhateverTheTier(GameTestHelper helper) {
        barrel(helper, SOURCE);
        barrel(helper, NEAR);
        linkAll(helper, SOURCE_PAD, NEAR_PAD);
        LinkNetworkManager manager = manager(helper);
        List<String> wrong = new ArrayList<>();
        int compared = 0;
        for (MachineTier set : MachineTier.values()) {
            for (MachineTier at : MachineTier.values()) {
                for (int way = 0; way < 3; way++) {
                    PadFace source = face(helper, SOURCE_PAD);
                    PadFace near = face(helper, NEAR_PAD);
                    source.upgradeHandler().setStackInSlot(PadFace.SLOT_TIER, stack(set, 1));
                    near.upgradeHandler().setStackInSlot(PadFace.SLOT_TIER, stack(at, 1));
                    for (TransferKind kind : MOVED) {
                        for (int channel = 0; channel < 3; channel++) {
                            PadChannel link = source.link(channel, kind);
                            link.setRole(false, true);
                            link.setDelay(channel == 0 ? source.delayFloor(kind) : channel == 1 ? source.delayStart(kind) + 7 : PadChannel.MAX_DELAY_TICKS);
                            int most = source.amountCeiling(kind, link.delayTicks());
                            link.setAmount(channel == 0 ? PadChannel.unitFor(kind) : channel == 1 ? most / 2 : most - PadChannel.unitFor(kind));
                        }
                    }
                    String how = switch (way) {
                        case 0 -> "a paste with its upgrade";
                        case 1 -> "a paste without its upgrade";
                        default -> "a label";
                    };
                    if (way < 2) {
                        ServerPlayer player = testPlayer(helper, "tiers_" + set.ordinal() + "_" + at.ordinal() + "_" + way);
                        if (way == 0 && set != NONE) {
                            player.getInventory().add(stack(set, 1));
                        }
                        PadSnapshot.of(source).applyTo(near, player, true);
                    } else {
                        String label = "numbers " + set + " " + at;
                        manager.relabel(source, label, true, null);
                        manager.relabel(near, label, false, null);
                    }
                    for (int then = 0; then < 2; then++) {
                        for (TransferKind kind : MOVED) {
                            for (int channel = 0; channel < 3; channel++) {
                                PadChannel was = source.link(channel, kind);
                                PadChannel is = near.link(channel, kind);
                                compared++;
                                String said = how + " from " + set + " onto " + at + ", " + kind + " on channel " + channel;
                                if (was.save().getInt("Amount") != is.save().getInt("Amount") || was.save().getInt("Delay") != is.save().getInt("Delay")) {
                                    wrong.add(said + ": " + was.save().getInt("Amount") + " every " + was.save().getInt("Delay") + " was written as "
                                            + is.save().getInt("Amount") + " every " + is.save().getInt("Delay"));
                                } else if (near.tier() == set && (was.amount() != is.amount() || was.delayTicks() != is.delayTicks())) {
                                    wrong.add(said + ": sends " + is.amount() + " every " + is.delayTicks() + " and not " + was.amount() + " every " + was.delayTicks());
                                }
                            }
                        }
                        near.upgradeHandler().setStackInSlot(PadFace.SLOT_TIER, stack(set, 1));
                    }
                    manager.relabel(source, "", false, null);
                    manager.relabel(near, "", false, null);
                    near.blank();
                }
            }
        }
        none(wrong);
        helper.assertValueEqual(compared, 6 * 6 * 3 * 2 * MOVED.size() * 3, "numbers compared");
        helper.succeed();
    }

    // ------------------------------------------------------------------ the rig

    static ItemStack stack(MachineTier tier, int count) {
        return switch (tier) {
            case IRON -> ModItems.IRON_TIER_UPGRADE.toStack(count);
            case GOLD -> ModItems.GOLD_TIER_UPGRADE.toStack(count);
            case DIAMOND -> ModItems.DIAMOND_TIER_UPGRADE.toStack(count);
            case NETHERITE -> ModItems.NETHERITE_TIER_UPGRADE.toStack(count);
            case ULTIMATE -> ModItems.ULTIMATE_TIER_UPGRADE.toStack(count);
            case NONE -> ItemStack.EMPTY;
        };
    }

    private static Map<MachineTier, Integer> tally(List<ItemStack> stacks) {
        return stacks.stream().filter(stack -> TierUpgradeItem.tierOf(stack) != NONE)
                .collect(Collectors.groupingBy(TierUpgradeItem::tierOf, TreeMap::new, Collectors.summingInt(ItemStack::getCount)));
    }

    private static String written(List<ItemStack> stacks) {
        return tally(stacks).entrySet().stream().map(each -> each.getValue() + " " + each.getKey()).collect(Collectors.joining(" "));
    }

    private static List<ItemStack> all(Inventory inventory) {
        List<ItemStack> stacks = new ArrayList<>();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            stacks.add(inventory.getItem(slot));
        }
        return stacks;
    }

    private static String count(Inventory inventory) {
        return written(all(inventory));
    }

    /** Three pads with the label in a row and a fourth between them without it, on one network. */
    private static final class Rig {
        private final GameTestHelper helper;
        private final ServerPlayer owner;
        /** What was taken off the ground, for the next one who bends down. */
        private final List<ItemStack> swept = new ArrayList<>();
        /** The pad without the label has this one. */
        private MachineTier middle = DIAMOND;
        private final List<Hand> hands = new ArrayList<>();
        private final List<String> wrong = new ArrayList<>();
        private int ways;

        Rig(GameTestHelper helper) {
            this.helper = helper;
            this.owner = testPlayer(helper, "ag-label-owner");
            for (BlockPos holder : List.of(SOURCE, NEAR, MIDDLE, FAR)) {
                helper.setBlock(holder.south(), Blocks.AIR);
                barrel(helper, holder);
            }
            linkAll(helper, SOURCE_PAD, NEAR_PAD, MIDDLE_PAD, FAR_PAD);
        }

        /** All of them on a network that is the owner's alone. */
        void onTheOwners() {
            UUID network = manager(helper).create("Labels of my own", helper.getLevel().dimension(), owner);
            for (BlockPos pad : List.of(SOURCE_PAD, NEAR_PAD, MIDDLE_PAD, FAR_PAD)) {
                manager(helper).join(face(helper, pad), network);
            }
        }

        /** Every labelled pad with this tier, nothing on the ground, and a player with nothing, who has the first pad's window open. */
        Hand fresh(MachineTier tier) {
            LinkNetworkManager manager = manager(helper);
            for (ItemEntity lies : onTheGround()) {
                lies.discard();
            }
            hands.clear();
            swept.clear();
            middle = DIAMOND;
            for (BlockPos pad : LABELLED) {
                manager.relabel(face(helper, pad), "", false, null);
            }
            // The label is made anew, and says nothing where they have none: as one from an older world.
            manager.deleteLabel(face(helper, SOURCE_PAD).networkId(), LABEL, owner);
            set(tier, tier, tier);
            for (BlockPos pad : LABELLED) {
                manager.relabel(face(helper, pad), LABEL, false, null);
            }
            face(helper, MIDDLE_PAD).upgradeHandler().setStackInSlot(PadFace.SLOT_TIER, stack(DIAMOND, 1));
            helper.assertValueEqual(pads(), tier + " " + tier + " " + tier, "the rig: the pads");
            helper.assertValueEqual(manager.padsOfAnotherTier(face(helper, SOURCE_PAD)), 0, "the rig: pads of another tier");
            return another("ag-hand", SOURCE_PAD);
        }

        Hand another(String name, BlockPos pad) {
            Hand hand = new Hand(this, testPlayer(helper, name));
            hand.player.setPos(helper.absoluteVec(new Vec3(2.5, 2.0, 3.5)));
            hand.open(pad);
            hands.add(hand);
            return hand;
        }

        void set(MachineTier source, MachineTier near, MachineTier far) {
            MachineTier[] tiers = {source, near, far};
            for (int pad = 0; pad < tiers.length; pad++) {
                face(helper, LABELLED.get(pad)).upgradeHandler().setStackInSlot(PadFace.SLOT_TIER, stack(tiers[pad], 1));
            }
        }

        String pads() {
            return LABELLED.stream().map(pad -> PadFace.at(helper.getLevel(), helper.absolutePos(pad), Direction.NORTH) instanceof PadFace face
                    ? face.tier().name() : "-").collect(Collectors.joining(" "));
        }

        private List<ItemEntity> onTheGround() {
            return helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds().inflate(3.0));
        }

        String ground() {
            return written(onTheGround().stream().map(ItemEntity::getItem).toList());
        }

        /** Every tier there is: in all four pads, with every player, and on the ground. */
        Map<MachineTier, Integer> everywhere() {
            List<ItemStack> stacks = new ArrayList<>();
            for (BlockPos pad : List.of(SOURCE_PAD, NEAR_PAD, MIDDLE_PAD, FAR_PAD)) {
                if (PadFace.at(helper.getLevel(), helper.absolutePos(pad), Direction.NORTH) instanceof PadFace face) {
                    ItemStack fitted = face.upgradeHandler().getStackInSlot(PadFace.SLOT_TIER);
                    helper.assertTrue(fitted.getCount() <= 1, "the pad at " + pad + " has " + fitted.getCount() + " tiers in its slot");
                    stacks.add(fitted);
                }
            }
            for (Hand hand : hands) {
                stacks.addAll(all(hand.player.getInventory()));
                stacks.add(hand.player.containerMenu.getCarried());
            }
            onTheGround().forEach(lies -> stacks.add(lies.getItem()));
            stacks.addAll(swept);
            return tally(stacks);
        }

        void way(String name, MachineTier before, Consumer<Hand> act, String pads, String bag, String cursor, String ground) {
            ways++;
            Hand hand = fresh(before);
            hand.has.putAll(everywhere());
            act.accept(hand);
            hand.player.containerMenu.broadcastChanges();
            hand.expect(name, pads, bag, cursor, ground);
        }

        void done(int expected) {
            helper.assertValueEqual(ways, expected, "the ways a tier goes in or comes out that were walked");
            wrong.forEach(line -> ActualGenerators.LOGGER.info("[label tiers] {}", line));
            helper.assertTrue(wrong.isEmpty(), wrong.size() + " of " + ways + " ways leave a tier where it should not be: " + String.join("; ", wrong));
            helper.succeed();
        }

        /** What the window of this pad says, as the game tells it. */
        LogicPadMenu window(BlockPos pad) {
            if (!(helper.getBlockEntity(pad) instanceof LogicPadBlockEntity block)) {
                throw new GameTestAssertException("no logic pad at " + pad);
            }
            return new LogicPadMenu(1, testPlayer(helper, "ag-looks").getInventory(), block, Direction.NORTH);
        }

        /** The pad as it is written now. What is handed back puts it into its place out of that, as the load of its chunk does. */
        Runnable asItIsSavedNow(BlockPos pad) {
            ServerLevel level = helper.getLevel();
            BlockPos at = helper.absolutePos(pad);
            CompoundTag saved = level.getBlockEntity(at).saveWithFullMetadata(level.registryAccess());
            return () -> {
                BlockEntity read = BlockEntity.loadStatic(at, level.getBlockState(at), saved, level.registryAccess());
                level.setBlockEntity(read);
                read.onLoad();
            };
        }

        void reload(BlockPos pad) {
            asItIsSavedNow(pad).run();
        }

        /** With this network alone, written and read again, in the place of the world's; the pads are told by whoever reads them again. */
        void inTheWorldReadAgain(Runnable then) {
            LinkNetworkManager real = manager(helper);
            DimensionDataStorage storage = helper.getLevel().getServer().overworld().getDataStorage();
            storage.set(NETWORKS_FILE, LinkNetworkManager.load(networkSaved(tag -> {
            }), helper.getLevel().registryAccess()));
            try {
                then.run();
            } finally {
                storage.set(NETWORKS_FILE, real);
            }
        }

        /** This network alone as the world writes it, and something done to that. */
        CompoundTag networkSaved(Consumer<CompoundTag> damage) {
            CompoundTag network = network(manager(helper).save(new CompoundTag(), helper.getLevel().registryAccess()), face(helper, SOURCE_PAD).networkId()).copy();
            damage.accept(network);
            ListTag alone = new ListTag();
            alone.add(network);
            CompoundTag whole = new CompoundTag();
            whole.put("Networks", alone);
            return whole;
        }

        private static CompoundTag network(CompoundTag whole, UUID id) {
            for (Tag each : whole.getList("Networks", Tag.TAG_COMPOUND)) {
                if (((CompoundTag) each).getUUID("Id").equals(id)) {
                    return (CompoundTag) each;
                }
            }
            throw new GameTestAssertException("the rig: the network is not saved");
        }

        /** What lies there is taken up, so that none of it falls off the platform or is gone after five minutes. */
        void sweep() {
            for (ItemEntity lies : onTheGround()) {
                if (TierUpgradeItem.tierOf(lies.getItem()) != NONE) {
                    swept.add(lies.getItem().copy());
                }
                lies.discard();
            }
        }

        /** Every label's count is the pads there are that have another tier than it, and every label a pad wears is known. */
        void countsAreRight(String after) {
            LinkNetworkManager manager = manager(helper);
            List<PadFace> linked = Stream.of(SOURCE_PAD, NEAR_PAD, MIDDLE_PAD, FAR_PAD).map(pad -> face(helper, pad))
                    .filter(pad -> pad.isLinked() && !pad.label().isEmpty()).toList();
            for (PadFace pad : linked) {
                MachineTier says = manager.labelTier(pad);
                long others = says == null ? 0 : linked.stream().filter(other -> other.label().equals(pad.label()) && other.tier() != says).count();
                if (manager.padsOfAnotherTier(pad) != others || !manager.labels(pad.networkId()).contains(pad.label())) {
                    throw new GameTestAssertException("the label " + pad.label() + " says " + says + " and counts " + manager.padsOfAnotherTier(pad)
                            + " of another tier, but it is " + others + " after: " + after);
                }
            }
        }
    }

    /** A player at the pads, and the window they have open. */
    private static final class Hand {
        private final Rig rig;
        private final ServerPlayer player;
        /** Every tier there was, and what this player was given since. */
        private final Map<MachineTier, Integer> has = new TreeMap<>();
        private LogicPadMenu menu;

        Hand(Rig rig, ServerPlayer player) {
            this.rig = rig;
            this.player = player;
        }

        void open(BlockPos pad) {
            if (player.containerMenu != player.inventoryMenu) {
                player.closeContainer();
            }
            if (!(rig.helper.getBlockEntity(pad) instanceof LogicPadBlockEntity block)) {
                throw new GameTestAssertException("no logic pad at " + pad);
            }
            menu = new LogicPadMenu(1, player.getInventory(), block, Direction.NORTH);
            player.containerMenu = menu;
        }

        // What is given to them.

        void cursor(MachineTier tier, int count) {
            has.merge(tier, count, Integer::sum);
            menu.setCarried(stack(tier, count));
        }

        void bag(int slot, MachineTier tier, int count) {
            has.merge(tier, count, Integer::sum);
            player.getInventory().setItem(slot, stack(tier, count));
        }

        /** Dirt in every free slot, up to the last stack of it. */
        void fillTheBag() {
            Inventory inventory = player.getInventory();
            for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
                if (inventory.getItem(slot).isEmpty()) {
                    inventory.setItem(slot, new ItemStack(Items.DIRT, 64));
                }
            }
        }

        // What they do.

        int tierSlot() {
            for (Slot slot : menu.slots) {
                if (slot instanceof LogicPadMenu.UpgradeSlot) {
                    return slot.index;
                }
            }
            throw new GameTestAssertException("the pad window has no upgrade slot");
        }

        int slotOf(int inventorySlot) {
            for (Slot slot : menu.slots) {
                if (slot.container == player.getInventory() && slot.getContainerSlot() == inventorySlot) {
                    return slot.index;
                }
            }
            throw new GameTestAssertException("the pad window does not show the inventory's slot " + inventorySlot);
        }

        /** As the game answers a click: the click, and then the window is told what is another now. */
        void click(int slot, int button, ClickType type) {
            menu.clicked(slot, button, type, player);
            menu.broadcastChanges();
        }

        void drag(int kind, int... over) {
            click(OUTSIDE, AbstractContainerMenu.getQuickcraftMask(0, kind), ClickType.QUICK_CRAFT);
            for (int slot : over) {
                click(slot, AbstractContainerMenu.getQuickcraftMask(1, kind), ClickType.QUICK_CRAFT);
            }
            click(OUTSIDE, AbstractContainerMenu.getQuickcraftMask(2, kind), ClickType.QUICK_CRAFT);
        }

        /** So many given into the hand and one of them used crouched on the first pad. */
        void crouchUse(MachineTier tier, int count) {
            player.closeContainer();
            has.merge(tier, count, Integer::sum);
            player.setItemInHand(InteractionHand.MAIN_HAND, stack(tier, count));
            rightClick(rig.helper, player, SOURCE_PAD, true);
            player.setShiftKeyDown(false);
        }

        /** The first pad's settings, naming this tier. */
        PadSnapshot settings(MachineTier tier) {
            PadFace pad = face(rig.helper, SOURCE_PAD);
            ItemStack fitted = pad.upgradeHandler().getStackInSlot(PadFace.SLOT_TIER);
            pad.upgradeHandler().setStackInSlot(PadFace.SLOT_TIER, stack(tier, 1));
            PadSnapshot settings = PadSnapshot.of(pad);
            pad.upgradeHandler().setStackInSlot(PadFace.SLOT_TIER, fitted);
            return settings;
        }

        String settingsWith(MachineTier tier) {
            return settings(tier).toText();
        }

        /** A Config Card with the first pad's settings and this tier, used on the first pad, or on every pad beside it too. */
        void card(PadSnapshot settings, BlockPos pad, boolean flood) {
            if (player.containerMenu != player.inventoryMenu) {
                player.closeContainer();
            }
            ItemStack held = player.getMainHandItem();
            ItemStack card = ModItems.CONFIG_CARD.toStack();
            card.set(ModDataComponents.PAD_CONFIG.get(), settings);
            player.setItemInHand(InteractionHand.MAIN_HAND, card);
            ConfigCardItem.applyPad(player, rig.helper.absolutePos(pad), Direction.NORTH, flood);
            player.setItemInHand(InteractionHand.MAIN_HAND, held);
        }

        void pickUp() {
            for (ItemStack stack : rig.swept) {
                player.getInventory().add(stack);
            }
            rig.swept.removeIf(ItemStack::isEmpty);
        }

        /** Anything a player can do to a pad, its label and its tier. */
        String anything(RandomSource random) {
            GameTestHelper helper = rig.helper;
            BlockPos pad = List.of(SOURCE_PAD, NEAR_PAD, MIDDLE_PAD, FAR_PAD).get(random.nextInt(4));
            String who = player.getGameProfile().getName() + " ";
            // The game shuts a window that is no longer good before it answers a click in it.
            if (player.containerMenu != menu || !menu.stillValid(player) || random.nextInt(12) == 0) {
                open(pad);
            }
            int chance = random.nextInt(100);
            if (chance < 60) {
                int slot = random.nextInt(3) > 0 ? tierSlot() : random.nextInt(menu.slots.size());
                ClickType type = List.of(ClickType.PICKUP, ClickType.PICKUP, ClickType.QUICK_MOVE, ClickType.SWAP, ClickType.THROW, ClickType.PICKUP_ALL,
                        ClickType.QUICK_CRAFT).get(random.nextInt(7));
                int button = type == ClickType.SWAP ? random.nextInt(5) == 0 ? Inventory.SLOT_OFFHAND : random.nextInt(9) : random.nextInt(2);
                if (type == ClickType.QUICK_CRAFT) {
                    drag(button, slot, random.nextInt(menu.slots.size()), tierSlot());
                } else {
                    click(slot, button, type);
                }
                return who + type + " " + button + " on " + slot;
            }
            MachineTier tier = MachineTier.values()[random.nextInt(4)];
            String label = List.of("", LABEL, LABEL, "spare").get(random.nextInt(4));
            boolean push = random.nextBoolean();
            switch (chance / 4) {
                case 15, 16, 17 -> {
                    menu.setLabel(label, push);
                    return who + (push ? "pushes onto '" : "takes '") + label + "'";
                }
                case 18 -> {
                    menu.deleteLabel(label);
                    return who + "deletes '" + label + "'";
                }
                case 19, 20 -> {
                    player.closeContainer();
                    rightClick(helper, player, pad, true);
                    player.setShiftKeyDown(false);
                    return who + "uses " + player.getMainHandItem() + " crouched on " + pad;
                }
                case 21 -> {
                    menu.importText(settingsWith(tier));
                    return who + "imports " + tier;
                }
                case 22 -> {
                    card(settings(tier), pad, push);
                    return who + "uses a card with " + tier + " on " + pad + (push ? " and all beside it" : "");
                }
                case 23 -> {
                    int button = push ? LogicPadMenu.BUTTON_RESET : LogicPadMenu.BUTTON_NETWORK_LEAVE;
                    UUID network = face(helper, SOURCE_PAD).networkId();
                    menu.clickMenuButton(player, button);
                    for (BlockPos each : List.of(SOURCE_PAD, NEAR_PAD, MIDDLE_PAD, FAR_PAD)) {
                        if (network != null && !face(helper, each).isLinked()) {
                            manager(helper).join(face(helper, each), network);
                        }
                    }
                    return who + (push ? "resets a pad" : "takes a pad off the network and brings it back");
                }
                default -> {
                    rig.reload(pad);
                    return "the chunk of " + pad + " is read again";
                }
            }
        }

        // What they have.

        String bag() {
            return count(player.getInventory());
        }

        String cursor() {
            return written(List.of(player.containerMenu.getCarried()));
        }

        String has() {
            return bag() + ", on the cursor " + cursor();
        }

        void expect(String after, String pads, String bag, String cursor, String ground) {
            String should = pads + ", bag " + bag + ", cursor " + cursor + ", ground " + ground + ", the pad without the label " + rig.middle;
            String is = rig.pads() + ", bag " + bag() + ", cursor " + cursor() + ", ground " + rig.ground() + ", the pad without the label "
                    + face(rig.helper, MIDDLE_PAD).tier();
            has.values().removeIf(count -> count == 0);
            if (!is.equals(should)) {
                rig.wrong.add("after " + after + ": " + is + "; should be " + should);
            }
            if (!rig.everywhere().equals(has)) {
                rig.wrong.add("after " + after + " there are " + rig.everywhere() + " and were " + has);
            }
        }
    }
}
