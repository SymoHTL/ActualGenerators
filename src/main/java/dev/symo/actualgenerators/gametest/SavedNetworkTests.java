package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.item.ConfigCardItem;
import dev.symo.actualgenerators.logistics.LinkNetworkManager;
import dev.symo.actualgenerators.logistics.LogicPadBlockEntity;
import dev.symo.actualgenerators.logistics.PadAction;
import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.logistics.PadSummary;
import dev.symo.actualgenerators.logistics.Sharing;
import dev.symo.actualgenerators.machine.MachineConfigSnapshot;
import dev.symo.actualgenerators.machine.RedstoneMode;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.machine.UpgradeType;
import dev.symo.actualgenerators.menu.PadAreaMenu;
import dev.symo.actualgenerators.registry.ModDataComponents;
import dev.symo.actualgenerators.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestSequence;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.DimensionDataStorage;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.IOUtilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

import static dev.symo.actualgenerators.gametest.LogicPadTests.INJECTOR;
import static dev.symo.actualgenerators.gametest.LogicPadTests.ITEMS;
import static dev.symo.actualgenerators.gametest.LogicPadTests.NEAR;
import static dev.symo.actualgenerators.gametest.LogicPadTests.NEAR_PAD;
import static dev.symo.actualgenerators.gametest.LogicPadTests.SOURCE;
import static dev.symo.actualgenerators.gametest.LogicPadTests.SOURCE_PAD;
import static dev.symo.actualgenerators.gametest.LogicPadTests.barrel;
import static dev.symo.actualgenerators.gametest.LogicPadTests.face;
import static dev.symo.actualgenerators.gametest.LogicPadTests.injector;
import static dev.symo.actualgenerators.gametest.LogicPadTests.items;
import static dev.symo.actualgenerators.gametest.LogicPadTests.linkAll;
import static dev.symo.actualgenerators.gametest.LogicPadTests.manager;
import static dev.symo.actualgenerators.gametest.LogicPadTests.pad;
import static dev.symo.actualgenerators.gametest.LogicPadTests.padWindow;
import static dev.symo.actualgenerators.gametest.LogicPadTests.rightClick;
import static dev.symo.actualgenerators.gametest.LogicPadTests.testPlayer;

/**
 * The networks of a world are one file and the pads are in its chunks, and the two are not always of one age: a server that was
 * killed, a backup put back in part, a file that is gone. A pad waits for its network then, and forgot it for good before.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class SavedNetworkTests {
    private static final String PLATFORM = "platform";
    private static final String FILE = ActualGenerators.MODID + "_link_networks";

    private SavedNetworkTests() {
    }

    /**
     * The list comes back without a network: what stood on it stays on it, nobody else gets at it, and with the right list all of
     * it goes on as before. It forgot its network with the load, and stood open for whoever came by.
     */
    @GameTest(template = PLATFORM, batch = "savedNetworks", timeoutTicks = 300)
    public static void aPadWhoseNetworkIsNotInTheListWaitsForIt(GameTestHelper helper) {
        ServerPlayer owner = near(helper, "ag-owner");
        ServerPlayer stranger = near(helper, "ag-stranger");
        Container from = barrel(helper, SOURCE);
        Container to = barrel(helper, NEAR);
        linkAll(helper, SOURCE_PAD, NEAR_PAD);
        LinkNetworkManager real = manager(helper);
        UUID network = face(helper, SOURCE_PAD).networkId();
        helper.assertTrue(real.claim(network, owner), "the rig: the network is the owner's");
        for (BlockPos at : List.of(SOURCE_PAD, NEAR_PAD)) {
            face(helper, at).setPlacer(owner.getUUID());
        }
        injector(helper).setPlacer(owner.getUUID());
        items(helper, SOURCE_PAD).setRole(false, true);
        items(helper, SOURCE_PAD).setRedstoneMode(PadAction.OUT, RedstoneMode.ALWAYS);
        items(helper, NEAR_PAD).setRole(true, false);
        HolderLookup.Provider registries = helper.getLevel().registryAccess();
        CompoundTag older = real.save(new CompoundTag(), registries);
        ListTag networks = older.getList("Networks", Tag.TAG_COMPOUND);
        helper.assertTrue(networks.removeIf(entry -> ((CompoundTag) entry).getUUID("Id").equals(network)), "the rig: the network is in the save");

        DimensionDataStorage storage = helper.getLevel().getServer().overworld().getDataStorage();
        from.setItem(0, new ItemStack(Items.COBBLESTONE, 16));
        storage.set(FILE, LinkNetworkManager.load(older, registries));
        load(helper);
        helper.startSequence()
                // What was loaded hears of it with the next tick.
                .thenIdle(3)
                .thenExecute(() -> {
                    try {
                        waits(helper, network, stranger);
                    } finally {
                        storage.set(FILE, real);
                    }
                    helper.assertValueEqual(to.countItem(Items.COBBLESTONE), 0, "cobblestone sent over a network that is not there");
                    load(helper);
                })
                .thenIdle(120)
                .thenExecute(() -> {
                    helper.assertTrue(real.pads(network).contains(face(helper, SOURCE_PAD).ref()) && real.injectorCount(network) == 1, "the right list has them on their network");
                    helper.assertValueEqual(to.countItem(Items.COBBLESTONE), 16, "cobblestone that arrived once the right list was back");
                })
                .thenSucceed();
    }

    private static void waits(GameTestHelper helper, UUID network, ServerPlayer stranger) {
        helper.assertValueEqual(Arrays.asList(face(helper, SOURCE_PAD).networkId(), injector(helper).networkId()), List.of(network, network),
                "the networks of a pad and an Energy Injector that were loaded while the list did not have theirs");
        for (BlockPos at : List.of(SOURCE_PAD, INJECTOR)) {
            rightClick(helper, stranger, at, false);
            helper.assertTrue(stranger.containerMenu == stranger.inventoryMenu, "a stranger opened the window of what waits for its network at " + at);
        }
        helper.assertTrue(network.equals(face(helper, SOURCE_PAD).networkId()) && network.equals(injector(helper).networkId()),
                "a stranger's click took it off the network it waits for");
    }

    /** The two pads and the injector as a chunk that comes back brings them. */
    private static void load(GameTestHelper helper) {
        for (BlockPos at : List.of(SOURCE_PAD, NEAR_PAD, INJECTOR)) {
            Saves.reload(helper, at);
        }
    }

    /** Whoever placed it gets at it with the first click, and from then on it is on no network. For an injector the same. */
    @GameTest(template = PLATFORM)
    public static void whatWaitsForALostNetworkIsItsPlacersWithTheFirstClick(GameTestHelper helper) {
        ServerPlayer owner = near(helper, "ag-placer");
        ServerPlayer stranger = near(helper, "ag-stranger");
        barrel(helper, SOURCE);
        linkAll(helper, SOURCE_PAD);
        lost(helper, SOURCE_PAD, owner);
        lost(helper, INJECTOR, owner);
        LogicPadBlockEntity block = (LogicPadBlockEntity) helper.getBlockEntity(SOURCE_PAD);
        helper.assertTrue(PadSummary.of(block, stranger).pads().getFirst().foreign(), "a pad that waits for its network is no stranger's on the overlay");
        helper.assertTrue(!PadSummary.of(block, owner).pads().getFirst().foreign(), "the overlay calls a pad that waits for its network foreign to its own placer");

        rightClick(helper, owner, SOURCE_PAD, false);
        helper.assertTrue(owner.containerMenu != owner.inventoryMenu, "the placer's click opened no window on a pad whose network is gone");
        padWindow(helper, owner);
        helper.assertTrue(!face(helper, SOURCE_PAD).isLinked(), "the pad its placer clicked is still on the network that is gone");
        owner.closeContainer();

        helper.assertTrue(!injector(helper).mayBeSetBy(stranger), "a stranger may put settings on an injector whose network is gone");
        helper.assertTrue(injector(helper).mayBeSetBy(owner), "whoever placed an injector may put no settings on it while its network is gone");
        rightClick(helper, owner, INJECTOR, false);
        helper.assertTrue(owner.containerMenu != owner.inventoryMenu && !injector(helper).isLinked(), "the placer's click on an injector whose network is gone did not free it");
        helper.succeed();
    }

    /** A Config Card is a way to do something to a pad as well: the pad it is used on is its placer's again. */
    @GameTest(template = PLATFORM)
    public static void aCardUsedOnAPadThatWaitsForALostNetworkTakesItOff(GameTestHelper helper) {
        ServerPlayer owner = near(helper, "ag-placer");
        ServerPlayer stranger = near(helper, "ag-stranger");
        barrel(helper, SOURCE);
        barrel(helper, NEAR);
        pad(helper, SOURCE_PAD, Direction.NORTH);
        items(helper, SOURCE_PAD).setKeep(5);
        lost(helper, NEAR_PAD, owner);
        UUID gone = face(helper, NEAR_PAD).networkId();
        for (ServerPlayer player : List.of(stranger, owner)) {
            PadLabelFilterTests.holdACardOf(helper, player, SOURCE_PAD);
            ConfigCardItem.applyPad(player, helper.absolutePos(NEAR_PAD), Direction.NORTH, false);
            PadFace pad = face(helper, NEAR_PAD);
            if (player == stranger) {
                helper.assertTrue(gone.equals(pad.networkId()) && items(helper, NEAR_PAD).keep(PadAction.IN) == 0, "a stranger's card changed a pad that waits for its network");
            } else {
                helper.assertValueEqual(items(helper, NEAR_PAD).keep(PadAction.IN), 5, "the Keep of a pad after its placer's card");
                helper.assertTrue(!pad.isLinked(), "a pad its placer's card set up is still on the network that is gone");
            }
        }
        helper.succeed();
    }

    /** Whatever is used on an injector without its window does something to it as well: a card, an upgrade. */
    @GameTest(template = PLATFORM)
    public static void whatIsUsedOnAnInjectorThatWaitsForALostNetworkTakesItOff(GameTestHelper helper) {
        ServerPlayer owner = near(helper, "ag-placer");
        ServerPlayer stranger = near(helper, "ag-stranger");
        barrel(helper, SOURCE);
        linkAll(helper, SOURCE_PAD);
        ItemStack card = ModItems.CONFIG_CARD.toStack();
        card.set(ModDataComponents.MACHINE_CONFIG.get(), MachineConfigSnapshot.copyOf(injector(helper)));
        List<String> wrong = new ArrayList<>();
        for (ItemStack used : List.of(card, ModItems.ENERGY_UPGRADE.toStack())) {
            lost(helper, INJECTOR, owner);
            UUID gone = injector(helper).networkId();
            for (ServerPlayer player : List.of(stranger, owner)) {
                player.setItemInHand(InteractionHand.MAIN_HAND, used.copy());
                rightClick(helper, player, INJECTOR, used != card);
                boolean waits = gone != null && gone.equals(injector(helper).networkId());
                if (waits != (player == stranger)) {
                    wrong.add(used.getItem() + " used by " + player.getGameProfile().getName() + " leaves it " + (waits ? "on the network that is gone" : "on none"));
                }
            }
            helper.assertTrue(used == card || injector(helper).upgradeInventory().count(UpgradeType.ENERGY) == 1, "the rig: the placer's upgrade went in, and no stranger's");
        }
        helper.assertTrue(wrong.isEmpty(), "an injector that waits for its network is its placer's alone: " + wrong);
        helper.succeed();
    }

    /**
     * The window over many machines counts the pads that stand there, and a look changes none of them: whoever only opened it took
     * every pad in the box off the network it was waiting for.
     */
    @GameTest(template = "arena")
    public static void lookingAtPadsThatWaitForALostNetworkLeavesThemOnIt(GameTestHelper helper) {
        ServerPlayer player = overARowThatWaits(helper);
        for (BlockPos machine : PadAreaTests.ROW) {
            helper.assertTrue(face(helper, machine.north(), Direction.SOUTH).isLinked(), "a look at a pad that waits for its network took it off");
        }
        player.closeContainer();
        helper.succeed();
    }

    /** The run that window starts does something to them: they are set up, and off the network that is gone. */
    @GameTest(template = "arena", timeoutTicks = 100)
    public static void aRunOverPadsThatWaitForALostNetworkTakesThemOff(GameTestHelper helper) {
        ServerPlayer player = overARowThatWaits(helper);
        PadAreaTests.press(helper, player, PadAreaMenu.BUTTON_PLACE);
        helper.startSequence()
                .thenIdle(5)
                .thenExecute(() -> {
                    for (BlockPos machine : PadAreaTests.ROW) {
                        PadFace pad = face(helper, machine.north(), Direction.SOUTH);
                        helper.assertValueEqual(pad.link(ITEMS, TransferKind.ITEM).keep(PadAction.IN), 5, "the Keep of a pad the run came to");
                        helper.assertTrue(!pad.isLinked(), "a pad its placer's run set up is still on the network that is gone");
                    }
                })
                .thenSucceed();
    }

    /** The card's window over five pads of this player's whose network is gone, set to change those that stand there too. The card has no network. */
    private static ServerPlayer overARowThatWaits(GameTestHelper helper) {
        PadAreaTests.row(helper);
        ServerPlayer player = PadAreaTests.withACard(helper);
        manager(helper).leave(face(helper, SOURCE_PAD));
        rightClick(helper, player, SOURCE_PAD, true);
        player.setShiftKeyDown(false);
        for (BlockPos machine : PadAreaTests.ROW) {
            pad(helper, machine.north(), Direction.SOUTH);
            lost(helper, machine.north(), player);
        }
        PadAreaTests.give(player, ModItems.FILTER.get(), PadAreaTests.ROW.size());
        PadAreaMenu window = PadAreaTests.overTheRow(helper, player);
        PadAreaTests.press(helper, player, PadAreaMenu.BUTTON_ALSO);
        helper.assertValueEqual(window.state().found().jobs(), PadAreaTests.ROW.size(), "the rig: pads the window would set up");
        return player;
    }

    /** Nothing passes on a network that is gone, so a pad that gave redstone when it was saved gives none: nobody took it back. */
    @GameTest(template = PLATFORM)
    public static void aPadThatWaitsForItsNetworkGivesNoRedstone(GameTestHelper helper) {
        barrel(helper, SOURCE);
        pad(helper, SOURCE_PAD, Direction.NORTH);
        Saves.reload(helper, SOURCE_PAD, saved -> eachPad(saved, pad -> {
            pad.putUUID("Network", UUID.randomUUID());
            pad.putByte("SignalOut", (byte) 15);
        }));
        helper.startSequence()
                .thenIdle(45)
                .thenExecute(() -> {
                    helper.assertTrue(face(helper, SOURCE_PAD).isLinked(), "the rig: the pad waits for its network");
                    helper.assertValueEqual(face(helper, SOURCE_PAD).signalOut(), 0, "the redstone a pad gives whose network is gone");
                })
                .thenSucceed();
    }

    /**
     * A new network is on the disk within seconds. It waited for the autosave, five minutes away, while the chunk with its pads was
     * written at once: a server that was killed in between came back with pads on a network nobody had heard of.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aNewNetworkIsOnTheDiskWithinSeconds(GameTestHelper helper) {
        UUID network = manager(helper).create("New", helper.getLevel().dimension(), testPlayer(helper));
        Path file = helper.getLevel().getServer().getWorldPath(LevelResource.ROOT).resolve("data").resolve(FILE + ".dat");
        helper.startSequence()
                .thenIdle(260)
                .thenExecute(() -> helper.assertTrue(isWritten(file, network), "a network made 13 seconds ago is not in the world's file"))
                .thenSucceed();
    }

    /**
     * So is all that a pad out of a save is measured by: who is let on, and which labels there are. With a list older than the chunks a
     * guest's pads came off the network for good, and a label was made anew after the first pad that wore it, which may have had no Filter.
     */
    @GameTest(template = "platform", batch = "written_soon", timeoutTicks = 3000)
    public static void whoIsLetOnAndWhichLabelsThereAreIsOnTheDiskWithinSeconds(GameTestHelper helper) {
        LinkNetworkManager manager = manager(helper);
        ServerPlayer owner = testPlayer(helper, "owner");
        ServerPlayer heir = testPlayer(helper, "heir");
        UUID guest = UUID.randomUUID();
        barrel(helper, SOURCE);
        PadFace pad = face(helper, SOURCE_PAD);
        UUID network = manager.create("Shared", helper.getLevel().dimension(), owner);
        manager.join(pad, network, owner);
        UUID nobodys = manager.create("Old", helper.getLevel().dimension(), null);
        Path file = helper.getLevel().getServer().getWorldPath(LevelResource.ROOT).resolve("data").resolve(FILE + ".dat");
        Map<String, BooleanSupplier> changes = new LinkedHashMap<>();
        changes.put("a guest is let on", () -> manager.invite(network, owner, guest, "guest"));
        changes.put("a guest goes", () -> manager.removeMember(network, owner, guest));
        changes.put("everybody is let on", () -> manager.share(network, owner, Sharing.PUBLIC));
        changes.put("a label is made", () -> manager.relabel(pad, "feed", false, owner) != null);
        changes.put("a label is deleted", () -> manager.deleteLabel(network, "feed", owner));
        changes.put("an old network gets an owner", () -> manager.claim(nobodys, owner));
        changes.put("the heir is let on", () -> manager.invite(network, owner, heir.getUUID(), "heir"));
        changes.put("the network is the heir's", () -> manager.transfer(network, owner, heir.getUUID()));
        GameTestSequence sequence = helper.startSequence().thenIdle(210);
        changes.forEach((what, change) -> sequence
                .thenExecute(() -> {
                    helper.assertTrue(isWritten(file, network) && isWritten(file, nobodys), "the rig: not on the disk before " + what);
                    helper.assertTrue(change.getAsBoolean(), "the rig: not done: " + what);
                    helper.assertFalse(isWritten(file, network) && isWritten(file, nobodys), "the rig: nothing changes when " + what);
                })
                .thenIdle(210)
                .thenExecute(() -> helper.assertTrue(isWritten(file, network) && isWritten(file, nobodys),
                        "not in the world's file ten seconds after " + what)));
        sequence.thenSucceed();
    }

    /**
     * The list of a server that was killed may have counted fewer deletions than a pad has heard of. The next one is news to that pad all the
     * same: it kept a label that was deleted while its chunk was away, and brought it back into the list.
     */
    @GameTest(template = "platform")
    public static void aLabelDeletedAfterAnOlderListIsDeletedOnAPadThatHeardOfMore(GameTestHelper helper) {
        LinkNetworkManager manager = manager(helper);
        ServerPlayer owner = testPlayer(helper);
        barrel(helper, SOURCE);
        UUID network = manager.create("Older", helper.getLevel().dimension(), owner);
        manager.join(face(helper, SOURCE_PAD), network, owner);
        manager.relabel(face(helper, SOURCE_PAD), "feed", false, owner);
        CompoundTag away = new CompoundTag();
        Saves.reload(helper, SOURCE_PAD, saved -> saved.getList("Faces", Tag.TAG_COMPOUND).forEach(pad -> ((CompoundTag) pad).putInt("LabelSince", 5))).onLoad();
        helper.assertValueEqual(face(helper, SOURCE_PAD).label(), "feed", "the rig: the label of a pad that was loaded");
        Saves.reload(helper, SOURCE_PAD, away::merge).onLoad();
        helper.assertTrue(manager.deleteLabel(network, "feed", owner), "the rig: the label is deleted");
        Saves.reload(helper, SOURCE_PAD, saved -> saved.merge(away)).onLoad();
        helper.assertValueEqual(face(helper, SOURCE_PAD).label(), "", "the label of a pad that was away while it was deleted");
        helper.assertValueEqual(manager.labels(network), List.of(), "the labels of the network");
        helper.succeed();
    }

    /** Whether the world's file says of the network what the list does. */
    private static boolean isWritten(Path file, UUID network) {
        // Written on a thread of its own, and the ticks of a test server take no time.
        IOUtilities.waitUntilIOWorkerComplete();
        if (!Files.exists(file)) {
            return false;
        }
        try {
            MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
            CompoundTag now = LinkNetworkManager.get(server).save(new CompoundTag(), server.registryAccess());
            return entry(NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap()).getCompound("data"), network).equals(entry(now, network));
        } catch (IOException broken) {
            throw new GameTestAssertException("the file of the networks cannot be read: " + broken);
        }
    }

    private static List<Tag> entry(CompoundTag list, UUID network) {
        return list.getList("Networks", Tag.TAG_COMPOUND).stream().filter(entry -> ((CompoundTag) entry).getUUID("Id").equals(network)).toList();
    }

    // ------------------------------------------------------------------ the rig

    private static ServerPlayer near(GameTestHelper helper, String name) {
        ServerPlayer player = testPlayer(helper, name);
        player.setPos(helper.absoluteVec(new Vec3(2.5, 2.0, 2.5)));
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        return player;
    }

    /** Loads what stands there as this player's, on a network that is in no list. */
    private static void lost(GameTestHelper helper, BlockPos pos, ServerPlayer placer) {
        UUID gone = UUID.randomUUID();
        Saves.reload(helper, pos, saved -> {
            if (saved.contains("Faces", Tag.TAG_LIST)) {
                eachPad(saved, pad -> on(pad, gone, placer));
            } else {
                on(saved, gone, placer);
            }
        });
    }

    private static void on(CompoundTag saved, UUID network, ServerPlayer placer) {
        saved.putUUID("Network", network);
        saved.putUUID("Placer", placer.getUUID());
    }

    private static void eachPad(CompoundTag saved, Consumer<CompoundTag> change) {
        for (Tag pad : saved.getList("Faces", Tag.TAG_COMPOUND)) {
            change.accept((CompoundTag) pad);
        }
    }
}
