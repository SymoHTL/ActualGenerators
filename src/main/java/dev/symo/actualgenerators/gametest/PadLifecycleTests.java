package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.item.FilterItem;
import dev.symo.actualgenerators.logistics.Distribution;
import dev.symo.actualgenerators.logistics.EnergyInjectorBlockEntity;
import dev.symo.actualgenerators.logistics.FilterContents;
import dev.symo.actualgenerators.logistics.LinkNetworkManager;
import dev.symo.actualgenerators.logistics.LinkReach;
import dev.symo.actualgenerators.logistics.LogicPadBlock;
import dev.symo.actualgenerators.logistics.LogicPadBlockEntity;
import dev.symo.actualgenerators.logistics.PadAction;
import dev.symo.actualgenerators.logistics.PadChannel;
import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.logistics.Sharing;
import dev.symo.actualgenerators.logistics.SignalSource;
import dev.symo.actualgenerators.machine.RedstoneMode;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.jetbrains.annotations.Nullable;

import static dev.symo.actualgenerators.gametest.LogicPadTests.ITEMS;
import static dev.symo.actualgenerators.gametest.LogicPadTests.NEAR;
import static dev.symo.actualgenerators.gametest.LogicPadTests.NEAR_PAD;
import static dev.symo.actualgenerators.gametest.LogicPadTests.SOURCE;
import static dev.symo.actualgenerators.gametest.LogicPadTests.SOURCE_PAD;
import static dev.symo.actualgenerators.gametest.LogicPadTests.barrel;
import static dev.symo.actualgenerators.gametest.LogicPadTests.count;
import static dev.symo.actualgenerators.gametest.LogicPadTests.face;
import static dev.symo.actualgenerators.gametest.LogicPadTests.items;
import static dev.symo.actualgenerators.gametest.LogicPadTests.linkAll;
import static dev.symo.actualgenerators.gametest.LogicPadTests.manager;
import static dev.symo.actualgenerators.gametest.LogicPadTests.pad;

/**
 * What happens to a pad over the life of a world, which no test of a send ever sees: the block
 * it is on is broken or becomes another block, the pad block is broken, the world is saved and
 * loaded, its chunk goes away and comes back, it stands in water. The rule for all of them is
 * one: a pad, what it holds and what it was told come through, or lie on the floor, and are
 * never simply gone.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class PadLifecycleTests {
    private static final String PLATFORM = "platform";

    /** A pad block in a gap, with a barrel on its north side and one on its south. */
    private static final BlockPos GAP = new BlockPos(2, 1, 2);
    private static final BlockPos NORTH_OF_GAP = GAP.north();
    private static final BlockPos SOUTH_OF_GAP = GAP.south();
    /** A second rig that does not touch the first. */
    private static final BlockPos OTHER = new BlockPos(3, 1, 1);
    private static final BlockPos OTHER_PAD = OTHER.south();
    /** Longer than a pad waits before it looks at a block that became another one. */
    private static final int SWAP_SETTLED = 10;

    private PadLifecycleTests() {
    }

    // ------------------------------------------------------------------ broken

    /**
     * An Energy Injector holds its network's reach: broken, its range upgrades and card come out
     * with it, and its network reaches what a bare one does.
     */
    @GameTest(template = PLATFORM)
    public static void breakingAnInjectorDropsItsReachAndTheNetworkLosesIt(GameTestHelper helper) {
        barrel(helper, SOURCE);
        LinkNetworkManager manager = manager(helper);
        UUID network = manager.join(face(helper, SOURCE_PAD), null);
        BlockPos injectorAt = new BlockPos(2, 2, 4);
        helper.setBlock(injectorAt, ModBlocks.ENERGY_INJECTOR.get());
        if (!(helper.getBlockEntity(injectorAt) instanceof EnergyInjectorBlockEntity injector)) {
            throw new GameTestAssertException("no injector at " + injectorAt);
        }
        manager.joinInjector(injector, network);
        injector.linkUpgrades().insertItem(EnergyInjectorBlockEntity.SLOT_RANGE, ModItems.LINK_RANGE_UPGRADE.toStack(3), false);
        injector.linkUpgrades().insertItem(EnergyInjectorBlockEntity.SLOT_CARD, ModItems.UNBOUND_LINK_CARD.toStack(), false);
        helper.assertTrue(face(helper, SOURCE_PAD).reach().unbound(), "the rig: the pad is unbound through the injector");
        helper.getLevel().destroyBlock(helper.absolutePos(injectorAt), false);
        helper.runAfterDelay(2, () -> {
            helper.assertValueEqual(dropped(helper, ModItems.LINK_RANGE_UPGRADE.get()), 3, "the three range upgrades lie on the floor");
            helper.assertValueEqual(dropped(helper, ModItems.UNBOUND_LINK_CARD.get()), 1, "and the card");
            helper.assertValueEqual(face(helper, SOURCE_PAD).reach(), LinkReach.NONE, "and the network reaches what a bare one does");
            helper.succeed();
        });
    }

    /**
     * Range upgrades went in a pad until reach became the network's (2026-12-12); a pad that still
     * holds some in its retired slots gives them back when it comes off, card and all.
     */
    @GameTest(template = PLATFORM)
    public static void aPadGivesBackTheRangeUpgradesItHeldBeforeReachWasTheNetworks(GameTestHelper helper) {
        barrel(helper, SOURCE);
        PadFace pad = face(helper, SOURCE_PAD);
        // Straight into the handler: no gesture puts them there any more, an old save does.
        pad.upgradeHandler().setStackInSlot(0, ModItems.LINK_RANGE_UPGRADE.toStack(5));
        pad.upgradeHandler().setStackInSlot(1, ModItems.UNBOUND_LINK_CARD.toStack());
        helper.assertTrue(!pad.reach().unbound() && pad.reach().upgrades() == 0, "what a pad holds is not its reach");
        helper.getLevel().destroyBlock(helper.absolutePos(SOURCE), false);
        helper.runAfterDelay(2, () -> {
            helper.assertValueEqual(dropped(helper, ModItems.LINK_RANGE_UPGRADE.get()), 5, "the five range upgrades lie on the floor");
            helper.assertValueEqual(dropped(helper, ModItems.UNBOUND_LINK_CARD.get()), 1, "and the card");
            helper.succeed();
        });
    }

    /**
     * Breaking a machine is the commonest thing a player does to a pad: the pad comes off with
     * it, and its filter and its upgrade come off with the pad.
     */
    @GameTest(template = PLATFORM)
    public static void breakingTheBlockAPadIsOnDropsThePadAndAllItHeld(GameTestHelper helper) {
        barrel(helper, SOURCE);
        fit(helper, face(helper, SOURCE_PAD));
        helper.getLevel().destroyBlock(helper.absolutePos(SOURCE), false);
        helper.runAfterDelay(2, () -> {
            helper.assertTrue(helper.getBlockState(SOURCE_PAD).isAir(), "the pad goes with its block");
            helper.assertValueEqual(onTheFloor(helper), "1 pad, 1 filter, 1 tier upgrade", "what lies on the floor");
            helper.succeed();
        });
    }

    /**
     * One pad block in a gap serves the machines on both sides. Breaking one of them takes that
     * pad off and leaves the other where it was, with what it held.
     */
    @GameTest(template = PLATFORM)
    public static void breakingOneOfTwoBlocksAPadBlockServesDropsThatPadAndKeepsTheOther(GameTestHelper helper) {
        inAGap(helper);
        helper.getLevel().destroyBlock(helper.absolutePos(NORTH_OF_GAP), false);
        helper.runAfterDelay(2, () -> {
            LogicPadBlockEntity padBlock = padBlock(helper, GAP);
            helper.assertTrue(padBlock.face(Direction.NORTH) == null, "the pad on the broken block is off");
            PadFace kept = padBlock.face(Direction.SOUTH);
            helper.assertTrue(kept != null && LogicPadBlock.hasFace(helper.getBlockState(GAP), Direction.SOUTH),
                    "the pad on the other block stays");
            helper.assertTrue(!kept.filterHandler().getStackInSlot(PadFace.filterSlot(ITEMS, TransferKind.ITEM)).isEmpty(),
                    "with its filter still in it");
            helper.assertValueEqual(onTheFloor(helper), "1 pad, 1 filter, 1 tier upgrade", "what lies on the floor");
            helper.succeed();
        });
    }

    /** A pad block is as many pads as it has faces, and breaking it gives every one back. */
    @GameTest(template = PLATFORM)
    public static void breakingAPadBlockDropsAPadForEveryFace(GameTestHelper helper) {
        inAGap(helper);
        helper.getLevel().destroyBlock(helper.absolutePos(GAP), true);
        helper.runAfterDelay(2, () -> {
            helper.assertValueEqual(onTheFloor(helper), "2 pad, 2 filter, 1 tier upgrade", "what lies on the floor");
            helper.succeed();
        });
    }

    // ------------------------------------------------------------------ saved

    /**
     * Keep and spread were one word for both ways until 2026-12-28, when each got a word of its own. A pad that was
     * set up before goes on as it was: its number In and Out, its spread for what it sends and what it passes on.
     */
    @GameTest(template = PLATFORM)
    public static void aPadFromBeforeHasItsNumberAndSpreadBothWays(GameTestHelper helper) {
        PadChannel link = LogicPadTests.detachedPad().link(ITEMS, TransferKind.ITEM);
        link.setKeep(40);
        link.setDistribution(Distribution.EVEN_SPLIT);
        CompoundTag before = link.save();
        helper.assertTrue(before.contains("KeepOut") && before.contains("SpreadPush"), "the rig: the words a save has now: " + before);
        before.remove("KeepOut");
        before.remove("SpreadPush");
        PadChannel back = LogicPadTests.detachedPad().link(ITEMS, TransferKind.ITEM);
        back.load(before);
        helper.assertTrue(back.keep(PadAction.IN) == 40 && back.keep(PadAction.OUT) == 40, "the number of a pad from before: In "
                + back.keep(PadAction.IN) + ", Out " + back.keep(PadAction.OUT));
        helper.assertTrue(back.distribution(PadAction.OUT) == Distribution.EVEN_SPLIT && back.distribution(PadAction.PUSH) == Distribution.EVEN_SPLIT,
                "the spread of a pad from before: Out " + back.distribution(PadAction.OUT) + ", Push " + back.distribution(PadAction.PUSH));

        // Older still: a number a kind on the channel.
        CompoundTag oldest = new CompoundTag();
        oldest.putIntArray("Keeps", new int[]{7, 0, 0});
        back.load(oldest);
        helper.assertTrue(back.keep(PadAction.IN) == 7 && back.keep(PadAction.OUT) == 7, "the number of a pad from before the kinds: In "
                + back.keep(PadAction.IN) + ", Out " + back.keep(PadAction.OUT));

        // And a number that is only one way's stays that way's.
        link.setKeep(PadAction.OUT, 0);
        back.load(link.save());
        helper.assertTrue(back.keep(PadAction.IN) == 40 && back.keep(PadAction.OUT) == 0, "a Keep for In alone: In "
                + back.keep(PadAction.IN) + ", Out " + back.keep(PadAction.OUT));
        helper.succeed();
    }

    /**
     * Everything a pad is told is in its save, and comes out of it: a field that is written and
     * not read, or read and not written, is a setting that is gone after the next restart.
     */
    /**
     * What a pad keeps worked out of itself, the wait and the most of each card and whether it reads the block behind it, against
     * the same pad read anew from its save, which has nothing to go by but what the pad is; null while they say the same.
     */
    static @Nullable String wrongMemory(PadFace pad, HolderLookup.Provider registries) {
        PadFace anew = LogicPadTests.detachedPad();
        anew.load(pad.save(registries), registries);
        if (pad.sensesContents() != anew.sensesContents()) {
            return "the pad at " + pad.hostPos() + " says " + pad.sensesContents() + " to whether it reads the block behind it";
        }
        for (int channel = 0; channel < PadFace.CHANNELS; channel++) {
            for (TransferKind kind : TransferKind.all()) {
                PadChannel link = pad.link(channel, kind);
                PadChannel should = anew.link(channel, kind);
                if (link.delayTicks() != should.delayTicks() || link.amount() != should.amount()) {
                    return "the pad at " + pad.hostPos() + " sends " + link.amount() + " of " + kind + " every " + link.delayTicks()
                            + " ticks on channel " + channel + " and should send " + should.amount() + " every " + should.delayTicks();
                }
            }
        }
        return null;
    }

    /** A pad does not work its wait, its most and its reading out anew every tick: every way one of them changes is seen all the same. */
    @GameTest(template = PLATFORM)
    public static void whatAPadHasWorkedOutFollowsEveryChange(GameTestHelper helper) {
        barrel(helper, SOURCE);
        PadFace pad = face(helper, SOURCE_PAD);
        HolderLookup.Provider registries = helper.getLevel().registryAccess();
        PadChannel items = pad.link(3, TransferKind.ITEM);
        PadChannel signal = pad.link(3, TransferKind.REDSTONE);
        CompoundTag fresh = pad.save(registries);
        Map<String, Runnable> changes = new LinkedHashMap<>();
        changes.put("a tier goes in", () -> pad.upgradeHandler().setStackInSlot(PadFace.SLOT_TIER, ModItems.NETHERITE_TIER_UPGRADE.toStack()));
        changes.put("a shorter wait", () -> items.setDelay(2));
        changes.put("a smaller lot", () -> items.setAmount(3));
        changes.put("the tier comes out", () -> pad.upgradeHandler().extractItem(PadFace.SLOT_TIER, 1, false));
        changes.put("redstone goes out", () -> signal.setRole(false, true));
        changes.put("it reads what the block holds", () -> signal.setSignalSource(SignalSource.STOCK));
        changes.put("the card goes off", () -> signal.setRole(false, false));
        changes.put("the card comes back", () -> signal.setRole(false, true));
        changes.put("the link is cleared", items::clear);
        changes.put("it is read anew", () -> pad.load(fresh, registries));
        changes.forEach((what, change) -> {
            String before = items.amount() + " every " + items.delayTicks() + ", reads " + pad.sensesContents();
            change.run();
            String wrong = wrongMemory(pad, registries);
            helper.assertTrue(wrong == null, what + " (before: " + before + "): " + wrong);
        });
        helper.succeed();
    }

    @GameTest(template = PLATFORM)
    public static void aPadComesBackFromItsSaveAsItWas(GameTestHelper helper) {
        barrel(helper, SOURCE);
        barrel(helper, NEAR);
        linkAll(helper, SOURCE_PAD, NEAR_PAD);
        PadFace pad = face(helper, SOURCE_PAD);
        fit(helper, pad);
        pad.setPlacer(UUID.randomUUID());
        PadChannel link = pad.link(5, TransferKind.FLUID);
        link.setRole(true, true);
        link.setRedstoneMode(PadAction.OUT, RedstoneMode.ALWAYS);
        link.setPush(true);
        link.setPriority(-5);
        link.setKeep(PadAction.IN, 3_000);
        link.setKeep(PadAction.OUT, 5_000);
        link.setAmount(1_000);
        link.setDelay(40);
        link.setRedstoneMode(PadAction.IN, RedstoneMode.WITHOUT_SIGNAL);
        link.setRedstoneMode(PadAction.OUT, RedstoneMode.WITHOUT_SIGNAL);
        link.setRedstoneMode(PadAction.PUSH, RedstoneMode.WITHOUT_SIGNAL);
        link.setDistribution(PadAction.OUT, Distribution.ROUND_ROBIN);
        link.setDistribution(PadAction.PUSH, Distribution.EVEN_SPLIT);
        pad.setPaused(true);
        for (PadAction action : PadAction.values()) {
            // A mode that is the default comes back "right" out of a save that never held it.
            helper.assertTrue(link.redstoneMode(action) != action.startsWith(TransferKind.FLUID),
                    "the rig: " + action + " is set to something other than a fresh pad's mode");
        }
        helper.assertTrue(link.priority() == -5 && link.keep(PadAction.IN) == 3_000 && link.keep(PadAction.OUT) == 5_000 && link.delayTicks() == 40,
                "the rig: the link took its numbers");

        HolderLookup.Provider registries = helper.getLevel().registryAccess();
        LogicPadBlockEntity original = padBlock(helper, SOURCE_PAD);
        CompoundTag saved = original.saveWithoutMetadata(registries);
        LogicPadBlockEntity copy = new LogicPadBlockEntity(helper.absolutePos(SOURCE_PAD), helper.getBlockState(SOURCE_PAD));
        copy.loadWithComponents(saved, registries);

        PadFace back = copy.face(Direction.NORTH);
        helper.assertTrue(back != null, "the pad is there again");
        PadChannel again = back.link(5, TransferKind.FLUID);
        helper.assertTrue(again.insertEnabled() && again.extractEnabled() && again.pushEnabled(), "IN, EX and PU");
        helper.assertValueEqual(again.priority(), -5, "priority");
        helper.assertValueEqual(again.keep(PadAction.IN), 3_000, "what In fills to");
        helper.assertValueEqual(again.keep(PadAction.OUT), 5_000, "what Out leaves");
        helper.assertValueEqual(again.amount(), link.amount(), "amount");
        helper.assertValueEqual(again.delayTicks(), 40, "delay");
        helper.assertValueEqual(again.redstoneMode(PadAction.IN), RedstoneMode.WITHOUT_SIGNAL, "In's redstone mode");
        helper.assertValueEqual(again.redstoneMode(PadAction.OUT), RedstoneMode.WITHOUT_SIGNAL, "Out's redstone mode");
        helper.assertValueEqual(again.redstoneMode(PadAction.PUSH), RedstoneMode.WITHOUT_SIGNAL, "Push's redstone mode");
        helper.assertValueEqual(again.distribution(PadAction.OUT), Distribution.ROUND_ROBIN, "Out's spread");
        helper.assertValueEqual(again.distribution(PadAction.PUSH), Distribution.EVEN_SPLIT, "Push's spread");
        helper.assertValueEqual(back.networkId(), pad.networkId(), "its network");
        helper.assertValueEqual(back.placer(), pad.placer(), "who placed it");
        helper.assertTrue(back.paused(), "that it is paused");
        helper.assertValueEqual(back.range(), pad.range(), "its reach, the upgrade counted");
        ItemStack filter = back.filterHandler().getStackInSlot(PadFace.filterSlot(ITEMS, TransferKind.ITEM));
        helper.assertTrue(FilterItem.contents(filter).equals(
                        FilterItem.contents(pad.filterHandler().getStackInSlot(PadFace.filterSlot(ITEMS, TransferKind.ITEM)))),
                "its filter with what the filter lists");
        helper.assertValueEqual(copy.saveWithoutMetadata(registries), saved, "and saved again it is the same record");
        helper.succeed();
    }

    /**
     * The network's own record: name, colour, owner, who is invited, what each channel carries,
     * how it spreads and what it is called, the labels, every pad and injector on it, and the reach
     * its injector is fitted with, which counts while that injector's chunk is not loaded.
     */
    @GameTest(template = PLATFORM)
    public static void aNetworkComesBackFromItsSaveAsItWas(GameTestHelper helper) {
        barrel(helper, SOURCE);
        barrel(helper, NEAR);
        LinkNetworkManager manager = manager(helper);
        ServerPlayer owner = LogicPadTests.testPlayer(helper, "save_owner");
        // Short: a name is cut at LinkNetworkManager.MAX_NAME_LENGTH, and the network is found by its id.
        String name = "Save test";
        UUID network = manager.create(name, helper.getLevel().dimension(), owner);
        manager.join(face(helper, SOURCE_PAD), network);
        manager.join(face(helper, NEAR_PAD), network);
        BlockPos injectorAt = new BlockPos(2, 2, 4);
        helper.setBlock(injectorAt, ModBlocks.ENERGY_INJECTOR.get());
        if (!(helper.getBlockEntity(injectorAt) instanceof EnergyInjectorBlockEntity injector)) {
            throw new GameTestAssertException("no injector at " + injectorAt);
        }
        manager.joinInjector(injector, network);
        injector.linkUpgrades().insertItem(EnergyInjectorBlockEntity.SLOT_RANGE, ModItems.LINK_RANGE_UPGRADE.toStack(4), false);
        injector.linkUpgrades().insertItem(EnergyInjectorBlockEntity.SLOT_CARD, ModItems.UNBOUND_LINK_CARD.toStack(), false);
        helper.assertValueEqual(manager.reach(network), new LinkReach(4, true), "the rig: the injector's fitting is the network's reach");
        manager.setColour(network, 0x123456);
        manager.setChannelName(network, 3, "Smelter feed");
        face(helper, SOURCE_PAD).link(3, TransferKind.ITEM).setRole(true, false);
        face(helper, NEAR_PAD).link(3, TransferKind.ENERGY).setRole(false, true);
        manager.share(network, owner, Sharing.PUBLIC);
        manager.invite(network, owner, UUID.randomUUID(), "save_member");
        manager.relabel(face(helper, SOURCE_PAD), "smelter in", false, owner);

        HolderLookup.Provider registries = helper.getLevel().registryAccess();
        CompoundTag saved = manager.save(new CompoundTag(), registries);
        LinkNetworkManager back = LinkNetworkManager.load(saved, registries);

        helper.assertValueEqual(back.colour(network), 0x123456, "its colour");
        helper.assertValueEqual(back.reach(network), new LinkReach(4, true), "its reach, with no injector loaded to ask");
        helper.assertTrue(back.channelCarries(network, 3, TransferKind.ITEM) && back.channelCarries(network, 3, TransferKind.ENERGY),
                "what its fourth channel carries");
        helper.assertTrue(!back.channelCarries(network, 3, TransferKind.FLUID), "and what it does not");
        helper.assertValueEqual(back.channelNames(network).get(3), "Smelter feed", "the channel's name");
        helper.assertTrue(back.labels(network).contains("smelter in"), "its labels, but they are " + back.labels(network));
        helper.assertTrue(back.summaries(owner).stream().anyMatch(summary -> summary.id().equals(network)
                        && summary.name().equals(name) && summary.pads() == 2 && summary.injectors() == 1
                        && summary.access().mine() && summary.access().sharing() == Sharing.PUBLIC
                        && summary.access().ownerName().equals(owner.getGameProfile().getName())),
                "and its owner finds it under its name, shared, with two pads and an injector, but finds "
                        + back.summaries(owner).stream().filter(summary -> summary.id().equals(network)).toList());
        CompoundTag before = recordOf(saved, network);
        helper.assertTrue(before.getList("Pads", Tag.TAG_COMPOUND).size() == 2
                        && before.getList("Injectors", Tag.TAG_COMPOUND).size() == 1,
                "the rig: two pads and an injector are in the record");
        helper.assertValueEqual(recordOf(back.save(new CompoundTag(), registries), network), before,
                "and saved again it is the same record");
        helper.succeed();
    }

    // ------------------------------------------------------------------ its chunk away and back

    /**
     * A chunk going away takes the pad's block entity with it and a chunk coming back makes a new
     * one out of the save. In between nothing is sent to the pad that is not there, nothing is
     * lost, and afterwards the send goes on by itself.
     */
    @GameTest(template = PLATFORM, timeoutTicks = 400)
    public static void aPadWhoseChunkWentAndCameBackSendsAgain(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(NEAR_PAD);
        CompoundTag[] away = new CompoundTag[1];
        int[] arrived = new int[1];
        helper.startSequence()
                .thenExecute(() -> {
                    barrel(helper, SOURCE).setItem(0, new ItemStack(Items.COBBLESTONE, 64));
                    barrel(helper, NEAR);
                    linkAll(helper, SOURCE_PAD, NEAR_PAD);
                    PadChannel out = items(helper, SOURCE_PAD);
                    out.setRole(false, true);
                    out.setRedstoneMode(PadAction.OUT, RedstoneMode.ALWAYS);
                    out.setAmount(4);
                    out.setDelay(10);
                    items(helper, NEAR_PAD).setRole(true, false);
                })
                .thenIdle(25)
                .thenExecute(() -> {
                    arrived[0] = count(helper, NEAR, Items.COBBLESTONE);
                    helper.assertTrue(arrived[0] > 0 && arrived[0] < 64, "the rig: the send is under way, " + arrived[0] + " of 64 there");
                    BlockEntity pad = level.getBlockEntity(at);
                    helper.assertTrue(pad instanceof LogicPadBlockEntity, "the rig: a pad at the near barrel");
                    away[0] = pad.saveWithFullMetadata(level.registryAccess());
                    level.removeBlockEntity(at);
                })
                .thenIdle(40)
                .thenExecute(() -> {
                    helper.assertValueEqual(count(helper, NEAR, Items.COBBLESTONE), arrived[0],
                            "nothing is sent to a pad that is not loaded");
                    helper.assertValueEqual(count(helper, SOURCE, Items.COBBLESTONE) + arrived[0], 64, "and nothing is lost meanwhile");
                    BlockEntity back = BlockEntity.loadStatic(at, level.getBlockState(at), away[0], level.registryAccess());
                    helper.assertTrue(back != null, "the rig: the pad loads from its save");
                    level.setBlockEntity(back);
                })
                .thenWaitUntil(() -> helper.assertValueEqual(count(helper, NEAR, Items.COBBLESTONE), 64,
                        "the rest arrives once the pad is back"))
                .thenExecute(() -> helper.assertValueEqual(count(helper, SOURCE, Items.COBBLESTONE), 0, "and the source is empty"))
                .thenSucceed();
    }

    // ------------------------------------------------------------------ in water

    /**
     * Water that runs onto a pad runs past it, and a bucket emptied into its block stays in the
     * block: either way the pad stands, set up, and goes on sending. A pad is two pixels of
     * plate, and running water takes anything that thin with it unless the block can hold water
     * itself, so the first half is water that really flows at the pad: the first version of this
     * test only put water INTO the block, where nothing flows, and stayed green with the pad made
     * washable.
     */
    @GameTest(template = PLATFORM, timeoutTicks = 300)
    public static void waterNeverWashesAPadOff(GameTestHelper helper) {
        barrel(helper, SOURCE).setItem(0, new ItemStack(Items.COBBLESTONE, 5));
        barrel(helper, OTHER);
        fit(helper, face(helper, SOURCE_PAD));
        // The rig stands in the floor layer: closed underneath, and the water over it in a glass
        // box whose only way out is down through the pad's block, so no other test gets wet.
        helper.setBlock(SOURCE_PAD.below(), Blocks.GLASS);
        BlockPos poured = SOURCE_PAD.above();
        for (Direction side : Direction.values()) {
            if (side != Direction.DOWN) {
                helper.setBlock(poured.relative(side), Blocks.GLASS);
            }
        }
        helper.setBlock(poured, Blocks.WATER);
        helper.startSequence()
                .thenIdle(30)
                .thenExecute(() -> {
                    standsAsItWas(helper, "water ran down onto it");
                    BlockState dry = helper.getBlockState(SOURCE_PAD);
                    helper.assertTrue(dry.getBlock() instanceof SimpleWaterloggedBlock holds
                                    && holds.placeLiquid(helper.getLevel(), helper.absolutePos(SOURCE_PAD), dry,
                                    Fluids.WATER.getSource(false)),
                            "a pad's block takes a bucket of water in");
                })
                .thenIdle(30)
                .thenExecute(() -> {
                    standsAsItWas(helper, "a bucket of water was emptied into it");
                    helper.assertTrue(helper.getBlockState(SOURCE_PAD).getValue(LogicPadBlock.WATERLOGGED),
                            "and the water is in the block");
                    linkAll(helper, SOURCE_PAD, OTHER_PAD);
                    items(helper, SOURCE_PAD).setRole(false, true);
                    items(helper, SOURCE_PAD).setRedstoneMode(PadAction.OUT, RedstoneMode.ALWAYS);
                    items(helper, OTHER_PAD).setRole(true, false);
                })
                .thenWaitUntil(() -> helper.assertValueEqual(count(helper, OTHER, Items.COBBLESTONE), 5,
                        "and it sends from under water"))
                .thenSucceed();
    }

    // ------------------------------------------------------------------ its block became another

    /**
     * A block is not only broken: an exchanger, a tier put into a machine, a hatch swapped into
     * a wall make it ANOTHER block in one step, and the place is never air in between. A pad that
     * had something to move comes off when the new block has nothing behind that face, the same
     * way it comes off a broken one.
     */
    @GameTest(template = PLATFORM)
    public static void aBlockSwappedForOneWithNothingBehindItDropsThePadAndAllItHeld(GameTestHelper helper) {
        barrel(helper, SOURCE);
        fit(helper, face(helper, SOURCE_PAD));
        helper.setBlock(SOURCE, Blocks.STONE);
        helper.runAfterDelay(SWAP_SETTLED, () -> {
            helper.assertTrue(helper.getBlockState(SOURCE_PAD).isAir(),
                    "the pad comes off the stone its barrel became, but there is " + helper.getBlockState(SOURCE_PAD));
            helper.assertValueEqual(onTheFloor(helper), "1 pad, 1 filter, 1 tier upgrade", "what lies on the floor");
            helper.succeed();
        });
    }

    /** And of two blocks one pad block serves, the swapped one loses its pad and the other keeps its own. */
    @GameTest(template = PLATFORM)
    public static void swappingOneOfTwoBlocksAPadBlockServesDropsThatPadAndKeepsTheOther(GameTestHelper helper) {
        inAGap(helper);
        helper.setBlock(NORTH_OF_GAP, Blocks.STONE);
        helper.runAfterDelay(SWAP_SETTLED, () -> {
            LogicPadBlockEntity padBlock = padBlock(helper, GAP);
            helper.assertTrue(padBlock.face(Direction.NORTH) == null && !LogicPadBlock.hasFace(helper.getBlockState(GAP), Direction.NORTH),
                    "the pad on the swapped block is off");
            PadFace kept = padBlock.face(Direction.SOUTH);
            helper.assertTrue(kept != null && LogicPadBlock.hasFace(helper.getBlockState(GAP), Direction.SOUTH),
                    "the pad on the other block stays");
            helper.assertTrue(!kept.filterHandler().getStackInSlot(PadFace.filterSlot(ITEMS, TransferKind.ITEM)).isEmpty(),
                    "with its filter still in it");
            helper.assertValueEqual(onTheFloor(helper), "1 pad, 1 filter, 1 tier upgrade", "what lies on the floor");
            helper.succeed();
        });
    }

    /**
     * A waterlogged chest that is broken leaves its water where it stood, and water is not air.
     * The pad goes with the chest all the same: nobody stands a pad on water.
     */
    @GameTest(template = PLATFORM)
    public static void aPadDoesNotStayOnTheWaterItsBlockLeftBehind(GameTestHelper helper) {
        // Closed underneath, and the water is taken out again before it has run anywhere.
        helper.setBlock(SOURCE.below(), Blocks.GLASS);
        helper.setBlock(SOURCE_PAD.below(), Blocks.GLASS);
        helper.setBlock(SOURCE, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.WATERLOGGED, true));
        pad(helper, SOURCE_PAD, Direction.NORTH);
        fit(helper, face(helper, SOURCE_PAD));
        helper.getLevel().destroyBlock(helper.absolutePos(SOURCE), false);
        helper.assertTrue(helper.getBlockState(SOURCE).is(Blocks.WATER), "the rig: the chest left its water, but there is "
                + helper.getBlockState(SOURCE));
        helper.runAfterDelay(2, () -> {
            BlockState pad = helper.getBlockState(SOURCE_PAD);
            String floor = onTheFloor(helper);
            helper.setBlock(SOURCE, Blocks.AIR);
            helper.assertTrue(pad.isAir(), "the pad goes with its block, but on the water there is " + pad);
            helper.assertValueEqual(floor, "1 pad, 1 filter, 1 tier upgrade", "what lies on the floor");
            helper.succeed();
        });
    }

    /**
     * What the pad knows of its block is in its save: every pad in a world that was ever closed
     * has been through one, and one that forgot would stay on the stone for good.
     */
    @GameTest(template = PLATFORM)
    public static void aPadThatWasSavedAndLoadedStillComesOffASwappedBlock(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(SOURCE_PAD);
        barrel(helper, SOURCE);
        fit(helper, face(helper, SOURCE_PAD));
        CompoundTag saved = padBlock(helper, SOURCE_PAD).saveWithFullMetadata(level.registryAccess());
        level.removeBlockEntity(at);
        BlockEntity back = BlockEntity.loadStatic(at, level.getBlockState(at), saved, level.registryAccess());
        helper.assertTrue(back != null, "the rig: the pad loads from its save");
        level.setBlockEntity(back);
        helper.setBlock(SOURCE, Blocks.STONE);
        helper.runAfterDelay(SWAP_SETTLED, () -> {
            helper.assertTrue(helper.getBlockState(SOURCE_PAD).isAir(),
                    "the pad comes off the stone its barrel became, but there is " + helper.getBlockState(SOURCE_PAD));
            helper.assertValueEqual(onTheFloor(helper), "1 pad, 1 filter, 1 tier upgrade", "what lies on the floor");
            helper.succeed();
        });
    }

    /**
     * A barrel that became a chest is still a block a pad moves things out of: the pad stays, set
     * up as it was, and sends out of the chest (so it looks at the new block, not at a barrel
     * that is no longer there).
     */
    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void aBlockSwappedForAnotherThatHoldsThingsKeepsItsPad(GameTestHelper helper) {
        barrel(helper, SOURCE);
        barrel(helper, OTHER);
        fit(helper, face(helper, SOURCE_PAD));
        helper.setBlock(SOURCE, Blocks.CHEST);
        helper.startSequence()
                .thenIdle(SWAP_SETTLED)
                .thenExecute(() -> {
                    standsAsItWas(helper, "its barrel became a chest");
                    if (!(helper.getBlockEntity(SOURCE) instanceof Container chest)) {
                        throw new GameTestAssertException("no chest at " + SOURCE);
                    }
                    chest.setItem(0, new ItemStack(Items.COBBLESTONE, 5));
                    linkAll(helper, SOURCE_PAD, OTHER_PAD);
                    items(helper, SOURCE_PAD).setRole(false, true);
                    items(helper, SOURCE_PAD).setRedstoneMode(PadAction.OUT, RedstoneMode.ALWAYS);
                    items(helper, OTHER_PAD).setRole(true, false);
                })
                .thenWaitUntil(() -> helper.assertValueEqual(count(helper, OTHER, Items.COBBLESTONE), 5,
                        "and it sends out of the chest"))
                .thenSucceed();
    }

    /**
     * A cauldron is three blocks: empty, of water, of lava. A pad that drains one makes it another
     * block with every bucket, and so does a pad that fills one. Both stay where they are.
     */
    @GameTest(template = PLATFORM, timeoutTicks = 300)
    public static void aCauldronThatEmptiesAndOneThatFillsKeepTheirPads(GameTestHelper helper) {
        helper.setBlock(SOURCE, Blocks.LAVA_CAULDRON);
        pad(helper, SOURCE_PAD, Direction.NORTH);
        helper.setBlock(OTHER, Blocks.CAULDRON);
        pad(helper, OTHER_PAD, Direction.NORTH);
        fit(helper, face(helper, SOURCE_PAD));
        linkAll(helper, SOURCE_PAD, OTHER_PAD);
        face(helper, SOURCE_PAD).link(ITEMS, TransferKind.FLUID).setRole(false, true);
        face(helper, SOURCE_PAD).link(ITEMS, TransferKind.FLUID).setRedstoneMode(PadAction.OUT, RedstoneMode.ALWAYS);
        face(helper, OTHER_PAD).link(ITEMS, TransferKind.FLUID).setRole(true, false);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(helper.getBlockState(SOURCE).is(Blocks.CAULDRON)
                                && helper.getBlockState(OTHER).is(Blocks.LAVA_CAULDRON),
                        "the bucket of lava goes from one cauldron to the other, but they are " + helper.getBlockState(SOURCE)
                                + " and " + helper.getBlockState(OTHER)))
                .thenIdle(SWAP_SETTLED)
                .thenExecute(() -> {
                    standsAsItWas(helper, "its cauldron was drained");
                    BlockState filled = helper.getBlockState(OTHER_PAD);
                    helper.assertTrue(filled.is(ModBlocks.LOGIC_PAD.get()) && LogicPadBlock.hasFace(filled, Direction.NORTH),
                            "the pad stands after its cauldron was filled, but there is " + filled);
                })
                .thenSucceed();
    }

    /**
     * A pad on a block with nothing behind it is there for another reason (a redstone signal into
     * a lamp, a pad set up before its machine), and that block turning into another, copper that
     * weathers, is none of the pad's business.
     */
    @GameTest(template = PLATFORM)
    public static void aPadOnABlockWithNothingBehindItStaysWhenThatBlockBecomesAnother(GameTestHelper helper) {
        helper.setBlock(SOURCE, Blocks.COPPER_BLOCK);
        pad(helper, SOURCE_PAD, Direction.NORTH);
        fit(helper, face(helper, SOURCE_PAD));
        helper.setBlock(SOURCE, Blocks.EXPOSED_COPPER);
        helper.runAfterDelay(SWAP_SETTLED, () -> {
            standsAsItWas(helper, "its copper weathered");
            helper.succeed();
        });
    }

    /**
     * Our own gesture for it: a hatch held and crouch-clicked onto another hatch takes its place.
     * The pad on the hatch stays on the new one.
     */
    @GameTest(template = PLATFORM)
    public static void aHatchSwappedForAnotherHatchKeepsItsPad(GameTestHelper helper) {
        helper.setBlock(SOURCE, ModBlocks.ITEM_INPUT_HATCH.get());
        pad(helper, SOURCE_PAD, Direction.NORTH);
        fit(helper, face(helper, SOURCE_PAD));
        helper.runAfterDelay(2, () -> {
            ServerPlayer player = LogicPadTests.testPlayer(helper, "hatch_swapper");
            player.setItemInHand(InteractionHand.MAIN_HAND, ModItems.ITEM_OUTPUT_HATCH.toStack());
            LogicPadTests.rightClick(helper, player, SOURCE, true);
            helper.assertTrue(helper.getBlockState(SOURCE).is(ModBlocks.ITEM_OUTPUT_HATCH.get()),
                    "the rig: the crouch-click swapped the hatch, but there is " + helper.getBlockState(SOURCE));
            helper.runAfterDelay(SWAP_SETTLED, () -> {
                standsAsItWas(helper, "its hatch was swapped for another");
                helper.succeed();
            });
        });
    }

    /** The pad at the source still on its block, with its filter, and nothing of it on the floor. */
    private static void standsAsItWas(GameTestHelper helper, String after) {
        BlockState state = helper.getBlockState(SOURCE_PAD);
        helper.assertTrue(state.is(ModBlocks.LOGIC_PAD.get()) && LogicPadBlock.hasFace(state, Direction.NORTH),
                "the pad stands after " + after + ", but there is " + state);
        helper.assertTrue(!face(helper, SOURCE_PAD).filterHandler()
                .getStackInSlot(PadFace.filterSlot(ITEMS, TransferKind.ITEM)).isEmpty(), "with its filter in it after " + after);
        helper.assertValueEqual(onTheFloor(helper), "0 pad, 0 filter, 0 tier upgrade", "what lies on the floor after " + after);
    }

    // ------------------------------------------------------------------ helpers

    /** A filter that lets cobblestone through on the first channel, and an iron tier. */
    private static void fit(GameTestHelper helper, PadFace pad) {
        pad.filterHandler().setStackInSlot(PadFace.filterSlot(ITEMS, TransferKind.ITEM), cobblestoneFilter());
        ItemStack left = pad.upgradeHandler().insertItem(PadFace.SLOT_TIER, ModItems.IRON_TIER_UPGRADE.toStack(), false);
        helper.assertTrue(left.isEmpty(), "the rig: the tier upgrade goes into the pad");
    }

    private static ItemStack cobblestoneFilter() {
        ItemStack filter = ModItems.FILTER.toStack();
        FilterItem.setContents(filter, FilterContents.EMPTY.add(FilterContents.Entry.ofItem(new ItemStack(Items.COBBLESTONE))));
        return filter;
    }

    /**
     * A pad block between two barrels with a pad on each: the north one fitted with a filter
     * and a tier upgrade, the south one with a filter.
     */
    private static void inAGap(GameTestHelper helper) {
        barrel(helper, NORTH_OF_GAP);
        helper.setBlock(SOUTH_OF_GAP, Blocks.BARREL);
        pad(helper, GAP, Direction.SOUTH);
        LogicPadBlockEntity padBlock = padBlock(helper, GAP);
        fit(helper, padBlock.face(Direction.NORTH));
        padBlock.face(Direction.SOUTH).filterHandler().setStackInSlot(PadFace.filterSlot(ITEMS, TransferKind.ITEM), cobblestoneFilter());
    }

    private static LogicPadBlockEntity padBlock(GameTestHelper helper, BlockPos pos) {
        if (helper.getBlockEntity(pos) instanceof LogicPadBlockEntity padBlock) {
            return padBlock;
        }
        throw new GameTestAssertException("no logic pad at " + pos);
    }

    /** Pads, filters and tier upgrades lying in and under this test's platform, as one line. */
    private static String onTheFloor(GameTestHelper helper) {
        return dropped(helper, ModItems.LOGIC_PAD.get()) + " pad, " + dropped(helper, ModItems.FILTER.get()) + " filter, "
                + dropped(helper, ModItems.IRON_TIER_UPGRADE.get()) + " tier upgrade";
    }

    private static int dropped(GameTestHelper helper, Item item) {
        int found = 0;
        for (ItemEntity entity : helper.getLevel().getEntities(EntityType.ITEM, helper.getBounds().inflate(2),
                entity -> entity.getItem().is(item))) {
            found += entity.getItem().getCount();
        }
        return found;
    }

    /** One network's entry out of the manager's save. */
    private static CompoundTag recordOf(CompoundTag saved, UUID network) {
        for (Tag entry : saved.getList("Networks", Tag.TAG_COMPOUND)) {
            CompoundTag record = (CompoundTag) entry;
            if (record.hasUUID("Id") && record.getUUID("Id").equals(network)) {
                return record;
            }
        }
        throw new GameTestAssertException("network " + network + " is not in the save");
    }
}
