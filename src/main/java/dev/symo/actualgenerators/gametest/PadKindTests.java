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
import java.util.function.Consumer;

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
     * save has them off once it is loaded, a label the same, so nothing begins to move that did not; what did move still does.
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

        // A network nobody is on any more keeps its labels.
        UUID deserted = real.create("Deserted", level.dimension(), owner);
        real.join(first, deserted);
        real.relabel(first, "old", true, owner);
        real.relabel(first, "", false, owner);
        real.join(first, network);

        CompoundTag saved = real.save(new CompoundTag(), registries);
        for (UUID id : List.of(network, deserted)) {
            CompoundTag old = entry(saved, id);
            helper.assertTrue(old.getList("Pads", Tag.TAG_COMPOUND).size() == (id == network ? 2 : 0), "the rig: the network is saved with its pads");
            for (Tag pad : old.getList("Pads", Tag.TAG_COMPOUND)) {
                helper.assertTrue(((CompoundTag) pad).contains("Cards"), "the rig: a pad is written down with its cards");
                ((CompoundTag) pad).remove("Cards");
            }
            old.getList("Channels", Tag.TAG_COMPOUND).getCompound(0).putByte("Kinds", (byte) ITEMS);
            CompoundTag label = old.getCompound("Labels").getCompound("old");
            helper.assertTrue(label.getList("Channels", Tag.TAG_COMPOUND).size() == 2, "the rig: the label says two kinds");
            label.putByteArray("KindMasks", switches(ITEMS | FLUIDS));
            label.put("Upgrades", new ListTag());
            for (Tag link : label.getList("Channels", Tag.TAG_COMPOUND)) {
                ((CompoundTag) link).remove("KeepOut");
                ((CompoundTag) link).remove("SpreadPush");
            }
        }

        List<String> wrong = new ArrayList<>();
        DimensionDataStorage storage = level.getServer().overworld().getDataStorage();
        try {
            LinkNetworkManager read = LinkNetworkManager.load(saved, registries);
            storage.set(NAME, read);
            manager(helper);
            see(wrong, "read, with no pad looked at", read, network, ITEMS);
            fromBefore(helper, first, 0, tag -> { });
            read.refresh(first);
            cards(wrong, "the first pad loaded", first, ITEMS);
            // The first pad's fluids are switched on while the second one is still away, a label made of it, and the server stops.
            first.link(0, TransferKind.FLUID).setRole(true, false);
            see(wrong, "fluids on at the first", read, network, ITEMS | FLUIDS);
            read.relabel(first, "new", true, owner);
            read.relabel(first, "", false, owner);
            read = LinkNetworkManager.load(read.save(new CompoundTag(), registries), registries);
            storage.set(NAME, read);
            manager(helper);
            fromBefore(helper, second, 0, tag -> { });
            read.refresh(second);
            cards(wrong, "the second pad loaded after another start, though the channel carries fluids by now", second, ITEMS);
            first.load(first.save(registries), registries);
            read.refresh(first);
            cards(wrong, "the first pad loaded again", first, ITEMS | FLUIDS);
            see(wrong, "both known", read, network, ITEMS | FLUIDS);
            first.link(0, TransferKind.ITEM).setRole(false, false);
            second.link(0, TransferKind.ITEM).setRole(false, false);
            see(wrong, "with every pad known the last card off takes the kind away", read, network, FLUIDS);
            read.relabel(second, "new", false, owner);
            cards(wrong, "a label made between the two starts used", second, ITEMS | FLUIDS);
            read.relabel(second, "old", false, owner);
            cards(wrong, "the label of the old save used", second, ITEMS);
            CompoundTag kept = entry(read.save(new CompoundTag(), registries), network).getCompound("Labels").getCompound("old");
            if (!kept.equals(PadSnapshot.labelOf(second).tag())) {
                wrong.add("a pad set up as the old label says is not what the label says, and would be set up anew by every load of its chunk: "
                        + kept + " beside " + PadSnapshot.labelOf(second).tag());
            }
            read.join(second, deserted);
            read.relabel(second, "old", false, owner);
            cards(wrong, "the label of an old network without a pad used", second, ITEMS);
        } finally {
            storage.set(NAME, real);
            manager(helper);
            real.refresh(first);
            real.refresh(second);
        }
        helper.assertTrue(wrong.isEmpty(), wrong.size() + " wrong of what an older save becomes: " + String.join("; ", wrong));
        helper.succeed();
    }

    /**
     * The same for whatever else an older version wrote: a pad by itself, one its network has no record of, whose network is
     * gone or does not let its owner on, a Config Card, an exported text. And what this version wrote is taken as it is.
     */
    @GameTest(template = PLATFORM)
    public static void nothingAnOlderVersionWroteMovesMoreThanItDid(GameTestHelper helper) {
        barrel(helper, SOURCE);
        barrel(helper, NEAR);
        LinkNetworkManager manager = manager(helper);
        ServerPlayer owner = testPlayer(helper, "kind_owner_of_old");
        UUID network = manager.create("Fluids", helper.getLevel().dimension(), owner);
        manager.join(face(helper, NEAR_PAD), network);
        face(helper, NEAR_PAD).link(0, TransferKind.FLUID).setRole(false, true);
        PadFace pad = face(helper, SOURCE_PAD);
        List<String> wrong = new ArrayList<>();

        both(pad);
        cards(wrong, "the rig: both kinds on", pad, ITEMS | FLUIDS);
        fromBefore(helper, pad, ITEMS, tag -> { });
        cards(wrong, "a pad on no network", pad, ITEMS);
        both(pad);
        fromBefore(helper, pad, 0, tag -> {
            tag.remove("KindMasks");
            byte[] single = new byte[PadFace.CHANNELS];
            Arrays.fill(single, (byte) -1);
            single[0] = (byte) TransferKind.FLUID.ordinal();
            tag.putByteArray("Kinds", single);
        });
        cards(wrong, "a pad on no network, of a version whose channels carried one kind", pad, FLUIDS);

        both(pad);
        CompoundTag card = PadSnapshot.of(pad).tag();
        card.putByteArray("KindMasks", switches(ITEMS));
        new PadSnapshot(card).applyTo(pad, owner, false);
        cards(wrong, "a Config Card", pad, ITEMS);
        both(pad);
        PadWindowTests.window(helper, owner, SOURCE_PAD).importText(new PadSnapshot(card).toText());
        cards(wrong, "an exported text", pad, ITEMS);
        owner.containerMenu = owner.inventoryMenu;

        both(pad);
        fromBefore(helper, pad, 0, tag -> tag.putUUID("Network", network));
        manager.refresh(pad);
        cards(wrong, "a pad its network has no record of", pad, FLUIDS);
        manager.leave(pad);
        both(pad);
        fromBefore(helper, pad, ITEMS, tag -> tag.putUUID("Network", UUID.randomUUID()));
        manager.refresh(pad);
        cards(wrong, "a pad whose network is not in the list, which waits for it", pad, ITEMS | FLUIDS);
        manager.forgetTheLost(pad, owner);
        cards(wrong, "a pad whose network is gone, once a player it belongs to took it off", pad, ITEMS);
        both(pad);
        fromBefore(helper, pad, 0, tag -> tag.putUUID("Network", network));
        LinkNetworkManager.load(new CompoundTag(), helper.getLevel().registryAccess()).refresh(pad);
        manager.refresh(pad);
        cards(wrong, "a pad whose network was out of the list for a while", pad, FLUIDS);
        manager.leave(pad);
        both(pad);
        fromBefore(helper, pad, 0, tag -> {
            tag.putUUID("Network", network);
            tag.putUUID("Placer", UUID.randomUUID());
        });
        manager.refresh(pad);
        cards(wrong, "a pad its network does not let on", pad, FLUIDS);
        if (pad.isLinked()) {
            wrong.add("the rig: a stranger's pad is on a private network");
        }

        // Of this version: a card put on in the data by a command, and data that says nothing of switches.
        var registries = helper.getLevel().registryAccess();
        both(pad);
        pad.link(0, TransferKind.FLUID).setRole(false, false);
        CompoundTag merged = pad.save(registries);
        for (Tag link : merged.getList("Channels", Tag.TAG_COMPOUND)) {
            ((CompoundTag) link).putBoolean("Push", true);
        }
        pad.link(0, TransferKind.ENERGY).setRole(true, false);
        ListTag energy = pad.save(registries).getList("Channels", Tag.TAG_COMPOUND);
        merged.getList("Channels", Tag.TAG_COMPOUND).add(energy.getCompound(energy.size() - 1));
        pad.load(merged, registries);
        cards(wrong, "a card put on in the data", pad, ITEMS | ENERGY);
        merged.remove("KindMasks");
        pad.load(merged, registries);
        cards(wrong, "data without a word on switches", pad, ITEMS | ENERGY);
        helper.assertTrue(wrong.isEmpty(), wrong.size() + " wrong of what older versions wrote: " + String.join("; ", wrong));
        helper.succeed();
    }

    /** Items and fluids both ways on the first channel, and nothing else there. */
    private static void both(PadFace pad) {
        for (TransferKind kind : TransferKind.all()) {
            boolean on = kind == TransferKind.ITEM || kind == TransferKind.FLUID;
            pad.link(0, kind).setRole(on, on);
        }
    }

    /** The bytes a version from before 2026-12-28 wrote for what was switched on, for the first channel only. */
    private static byte[] switches(int kinds) {
        byte[] switches = new byte[PadFace.CHANNELS];
        switches[0] = (byte) kinds;
        return switches;
    }

    /** Loads a pad as a version from before 2026-12-28 would have saved it, with what the pad itself had switched on for the first channel. */
    private static void fromBefore(GameTestHelper helper, PadFace pad, int kinds, Consumer<CompoundTag> more) {
        CompoundTag tag = pad.save(helper.getLevel().registryAccess());
        tag.putByteArray("KindMasks", switches(kinds));
        more.accept(tag);
        pad.load(tag, helper.getLevel().registryAccess());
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
