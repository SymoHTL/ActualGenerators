package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.logistics.ChannelSettings;
import dev.symo.actualgenerators.logistics.LinkNetworkManager;
import dev.symo.actualgenerators.logistics.LogicPadBlockEntity;
import dev.symo.actualgenerators.logistics.PadChannel;
import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.logistics.PadRef;
import dev.symo.actualgenerators.logistics.PadSnapshot;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.menu.LogicPadMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.ByteTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.DimensionDataStorage;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import static dev.symo.actualgenerators.gametest.LogicPadTests.NEAR;
import static dev.symo.actualgenerators.gametest.LogicPadTests.NEAR_PAD;
import static dev.symo.actualgenerators.gametest.LogicPadTests.SOURCE;
import static dev.symo.actualgenerators.gametest.LogicPadTests.SOURCE_PAD;
import static dev.symo.actualgenerators.gametest.LogicPadTests.barrel;
import static dev.symo.actualgenerators.gametest.LogicPadTests.face;
import static dev.symo.actualgenerators.gametest.LogicPadTests.manager;
import static dev.symo.actualgenerators.gametest.LogicPadTests.testPlayer;

/**
 * A kind is on a channel exactly while one of the network's pads has a card on for it there; nothing switches it by
 * itself. The network keeps that as a sum over what it has on record of each pad, so the class of bug here is a
 * change to a pad that its record was never told: a green line nobody can put out, or one that is missing.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class PadKindTests {
    private static final String PLATFORM = "platform";
    private static final String NAME = ActualGenerators.MODID + "_link_networks";
    private static final int ITEMS = ChannelSettings.bit(TransferKind.ITEM);
    private static final int FLUIDS = ChannelSettings.bit(TransferKind.FLUID);
    private static final int ENERGY = ChannelSettings.bit(TransferKind.ENERGY);

    private PadKindTests() {
    }

    /** What is wrong with a network's record of the pads that are loaded, all of them, or null. */
    static @Nullable String wrongSum(ServerLevel level, UUID network) {
        LinkNetworkManager manager = LinkNetworkManager.get(level.getServer());
        int[] kinds = new int[PadFace.CHANNELS];
        for (PadRef ref : manager.pads(network)) {
            if (!(level.getBlockEntity(ref.at().pos()) instanceof LogicPadBlockEntity pads)) {
                return "the record holds a pad at " + ref.at().pos() + " where there is none";
            }
            PadFace face = pads.face(ref.face());
            for (int channel = 0; channel < kinds.length; channel++) {
                kinds[channel] |= face == null ? 0 : face.cardsOn(channel);
            }
        }
        for (int channel = 0; channel < kinds.length; channel++) {
            if (manager.channelKinds(network, channel) != kinds[channel]) {
                return "channel " + channel + " carries " + Integer.toBinaryString(manager.channelKinds(network, channel))
                        + " and its pads' cards are " + Integer.toBinaryString(kinds[channel]);
            }
        }
        return null;
    }

    /** Every way a card comes on or goes off, and a pad comes or goes, each pressed the way a player does it. */
    @GameTest(template = PLATFORM)
    public static void aKindIsOnAChannelExactlyWhileACardIsOn(GameTestHelper helper) {
        barrel(helper, SOURCE);
        barrel(helper, NEAR);
        LinkNetworkManager manager = manager(helper);
        ServerPlayer owner = testPlayer(helper, "kind_owner");
        UUID network = manager.create("Kinds", helper.getLevel().dimension(), owner);
        manager.join(face(helper, SOURCE_PAD), network);
        manager.join(face(helper, NEAR_PAD), network);
        List<String> wrong = new ArrayList<>();
        class Walk {
            void see(String after, int first, int second) {
                String sum = wrongSum(helper.getLevel(), network);
                if (sum != null) {
                    wrong.add(after + ": " + sum);
                }
                if (manager.channelKinds(network, 0) != first || manager.channelKinds(network, 1) != second) {
                    wrong.add(after + ": the first two channels carry " + manager.channelKinds(network, 0) + " and " + manager.channelKinds(network, 1)
                            + ", not " + first + " and " + second);
                }
            }

            void press(BlockPos pad, int channel, TransferKind kind, int button) {
                LogicPadMenu menu = PadWindowTests.window(helper, owner, pad);
                menu.clickMenuButton(owner, LogicPadMenu.BUTTON_CHANNEL_BASE + channel);
                menu.clickMenuButton(owner, LogicPadMenu.BUTTON_TAB_BASE + kind.ordinal());
                menu.clickMenuButton(owner, button);
            }
        }
        Walk walk = new Walk();
        walk.see("two fresh pads", 0, 0);
        for (int button : new int[] {LogicPadMenu.BUTTON_INSERT, LogicPadMenu.BUTTON_EXTRACT, LogicPadMenu.BUTTON_PUSH}) {
            walk.press(SOURCE_PAD, 0, TransferKind.ITEM, button);
            walk.see("card " + button + " on", ITEMS, 0);
            walk.press(NEAR_PAD, 0, TransferKind.ITEM, button);
            walk.press(SOURCE_PAD, 0, TransferKind.ITEM, button);
            walk.see("card " + button + " off again, and on at the other pad", ITEMS, 0);
            walk.press(NEAR_PAD, 0, TransferKind.ITEM, button);
            walk.see("the last card " + button + " off", 0, 0);
        }
        // Copied from pad to pad: a card used on it, a text, a label and what its other pads do.
        walk.press(SOURCE_PAD, 0, TransferKind.ITEM, LogicPadMenu.BUTTON_INSERT);
        walk.press(SOURCE_PAD, 1, TransferKind.FLUID, LogicPadMenu.BUTTON_PUSH);
        walk.press(NEAR_PAD, 1, TransferKind.ENERGY, LogicPadMenu.BUTTON_EXTRACT);
        walk.see("both set", ITEMS, FLUIDS | ENERGY);
        PadSnapshot.of(face(helper, SOURCE_PAD)).applyTo(face(helper, NEAR_PAD), owner, true);
        walk.see("the first pad's settings used on the second", ITEMS, FLUIDS);
        String text = PadSnapshot.of(face(helper, SOURCE_PAD)).toText();
        walk.press(SOURCE_PAD, 1, TransferKind.FLUID, LogicPadMenu.BUTTON_PUSH);
        walk.press(NEAR_PAD, 1, TransferKind.FLUID, LogicPadMenu.BUTTON_PUSH);
        walk.see("fluids off at both", ITEMS, 0);
        PadWindowTests.window(helper, owner, NEAR_PAD).importText(text);
        walk.see("the text of before put into the second", ITEMS, FLUIDS);
        PadWindowTests.window(helper, owner, SOURCE_PAD).setLabel("kinds", true);
        PadWindowTests.window(helper, owner, NEAR_PAD).setLabel("kinds", false);
        walk.see("the first pad's label on the second", ITEMS, 0);
        walk.press(SOURCE_PAD, 0, TransferKind.ITEM, LogicPadMenu.BUTTON_INSERT);
        walk.press(SOURCE_PAD, 1, TransferKind.ENERGY, LogicPadMenu.BUTTON_INSERT);
        walk.see("a change at one goes to the other", 0, ENERGY);
        // Gone and come: off the network, onto it, blank, loaded anew, broken.
        walk.press(NEAR_PAD, 0, TransferKind.ITEM, LogicPadMenu.BUTTON_RESET);
        walk.see("the second pad blank", 0, ENERGY);
        walk.press(NEAR_PAD, 0, TransferKind.FLUID, LogicPadMenu.BUTTON_INSERT);
        manager.leave(face(helper, NEAR_PAD));
        walk.see("the second pad off the network", 0, ENERGY);
        manager.join(face(helper, NEAR_PAD), network);
        walk.see("and on it again", FLUIDS, ENERGY);
        owner.containerMenu = owner.inventoryMenu;
        // A block's data is looked at a tick after it is there.
        helper.startSequence()
                .thenExecute(() -> Saves.reload(helper, NEAR_PAD))
                .thenExecuteAfter(2, () -> walk.see("loaded anew", FLUIDS, ENERGY))
                .thenExecute(() -> Saves.reload(helper, NEAR_PAD, PadKindTests::strip))
                .thenExecuteAfter(2, () -> walk.see("loaded anew from a save in which its cards are off", 0, ENERGY))
                .thenExecute(() -> {
                    helper.getLevel().destroyBlock(helper.absolutePos(SOURCE_PAD), false);
                    walk.see("the first pad broken", 0, 0);
                    helper.assertTrue(wrong.isEmpty(), wrong.size() + " wrong of what the channels carry: " + String.join("; ", wrong));
                })
                .thenSucceed();
    }

    /** Puts every card off, wherever a save keeps one. */
    private static void strip(Tag tag) {
        if (tag instanceof CompoundTag compound) {
            for (String key : compound.getAllKeys()) {
                if (List.of("Insert", "Extract", "Push").contains(key) && compound.get(key) instanceof ByteTag) {
                    compound.putBoolean(key, false);
                } else {
                    strip(compound.get(key));
                }
            }
        } else if (tag instanceof ListTag list) {
            list.forEach(PadKindTests::strip);
        }
    }

    /** A pad nobody has loaded since the server started keeps its kinds on the channel, and only its own. */
    @GameTest(template = PLATFORM)
    public static void aPadThatIsNotLoadedKeepsItsKindsOnTheChannel(GameTestHelper helper) {
        barrel(helper, SOURCE);
        barrel(helper, NEAR);
        LinkNetworkManager manager = manager(helper);
        UUID network = manager.join(face(helper, SOURCE_PAD), null);
        manager.join(face(helper, NEAR_PAD), network);
        face(helper, SOURCE_PAD).link(0, TransferKind.ITEM).setRole(true, false);
        face(helper, NEAR_PAD).link(0, TransferKind.FLUID).setRole(false, true);
        var registries = helper.getLevel().registryAccess();
        // Read from the save and asked before any of its pads is looked at.
        LinkNetworkManager read = LinkNetworkManager.load(manager.save(new CompoundTag(), registries), registries);
        helper.assertValueEqual(read.channelKinds(network, 0), ITEMS | FLUIDS, "what the channel carries with both pads far away");
        face(helper, NEAR_PAD).link(0, TransferKind.FLUID).setRole(false, false);
        read.refresh(face(helper, NEAR_PAD));
        helper.assertValueEqual(read.channelKinds(network, 0), ITEMS, "with the second one near and its card off");
        helper.succeed();
    }

    /**
     * Until 2026-12-28 a channel could be told to stop carrying a kind, and the cards of that kind stood still. A pad of such a
     * save has them off once it is loaded, a label the same, so nothing begins to move that did not; what did move still does,
     * and a pad the save knows nothing of is left as it is.
     */
    @GameTest(template = PLATFORM, batch = "padKindsOfAnOldSave")
    public static void aCardThatStoodStillInAnOlderSaveIsOff(GameTestHelper helper) {
        barrel(helper, SOURCE);
        barrel(helper, NEAR);
        ServerLevel level = helper.getLevel();
        var registries = level.registryAccess();
        LinkNetworkManager real = manager(helper);
        ServerPlayer owner = testPlayer(helper, "kind_old");
        UUID network = real.create("Old", level.dimension(), owner);
        PadFace first = face(helper, SOURCE_PAD);
        PadFace second = face(helper, NEAR_PAD);
        real.join(first, network);
        real.join(second, network);
        for (PadFace pad : List.of(first, second)) {
            pad.link(0, TransferKind.ITEM).setRole(false, true);
            pad.link(0, TransferKind.FLUID).setRole(true, false);
            pad.link(0, TransferKind.FLUID).setPush(true);
        }
        real.relabel(first, "old", true, owner);
        // Off the pad again: one that wears it follows it, and the pads are looked at by themselves here.
        real.relabel(first, "", false, owner);

        CompoundTag saved = real.save(new CompoundTag(), registries);
        CompoundTag old = entry(saved, network);
        helper.assertTrue(old.getList("Pads", Tag.TAG_COMPOUND).size() == 2, "the rig: the network is saved with its two pads");
        for (Tag pad : old.getList("Pads", Tag.TAG_COMPOUND)) {
            helper.assertTrue(((CompoundTag) pad).contains("Cards"), "the rig: a pad is written down with its cards");
            ((CompoundTag) pad).remove("Cards");
        }
        old.getList("Channels", Tag.TAG_COMPOUND).getCompound(0).putByte("Kinds", (byte) ITEMS);

        List<String> wrong = new ArrayList<>();
        DimensionDataStorage storage = level.getServer().overworld().getDataStorage();
        try {
            LinkNetworkManager read = LinkNetworkManager.load(saved, registries);
            storage.set(NAME, read);
            manager(helper);
            see(wrong, "read, with no pad looked at", read, network, ITEMS);
            read.refresh(first);
            cards(wrong, "the first pad loaded", first, ITEMS);
            // The first pad's fluids are switched on while the second one is still away, and the server stops.
            first.link(0, TransferKind.FLUID).setRole(true, false);
            see(wrong, "fluids on at the first", read, network, ITEMS | FLUIDS);
            read = LinkNetworkManager.load(read.save(new CompoundTag(), registries), registries);
            storage.set(NAME, read);
            manager(helper);
            read.refresh(second);
            cards(wrong, "the second pad loaded after another start, though the channel carries fluids by now", second, ITEMS);
            read.refresh(first);
            cards(wrong, "the first pad loaded again", first, ITEMS | FLUIDS);
            see(wrong, "both known", read, network, ITEMS | FLUIDS);
            first.link(0, TransferKind.ITEM).setRole(false, false);
            second.link(0, TransferKind.ITEM).setRole(false, false);
            see(wrong, "with every pad known the last card off takes the kind away", read, network, FLUIDS);
            read.relabel(second, "old", false, owner);
            cards(wrong, "the label of the old save used", second, ITEMS);
            // One the save knows nothing of, set down with everything it holds.
            CompoundTag without = saved.copy();
            entry(without, network).getList("Pads", Tag.TAG_COMPOUND).removeFirst();
            read = LinkNetworkManager.load(without, registries);
            storage.set(NAME, read);
            manager(helper);
            read.refresh(first);
            cards(wrong, "a pad that was not on the network's record", first, FLUIDS);
        } finally {
            storage.set(NAME, real);
            manager(helper);
            real.refresh(first);
            real.refresh(second);
        }
        helper.assertTrue(wrong.isEmpty(), wrong.size() + " wrong of what an older save becomes: " + String.join("; ", wrong));
        helper.succeed();
    }

    private static CompoundTag entry(CompoundTag saved, UUID network) {
        for (Tag entry : saved.getList("Networks", Tag.TAG_COMPOUND)) {
            if (((CompoundTag) entry).getUUID("Id").equals(network)) {
                return (CompoundTag) entry;
            }
        }
        throw new GameTestAssertException("the rig: the network is not in the save");
    }

    private static void see(List<String> wrong, String when, LinkNetworkManager manager, UUID network, int kinds) {
        if (manager.channelKinds(network, 0) != kinds) {
            wrong.add(when + ": the channel carries " + manager.channelKinds(network, 0) + ", not " + kinds);
        }
    }

    private static void cards(List<String> wrong, String when, PadFace pad, int kinds) {
        if (pad.cardsOn(0) != kinds) {
            wrong.add(when + ": it has cards on for " + pad.cardsOn(0) + ", not " + kinds + " ("
                    + Arrays.stream(TransferKind.all()).map(kind -> pad.link(0, kind)).filter(PadChannel::participates).count() + " kinds)");
        }
    }
}
