package dev.symo.actualgenerators.gametest;

import com.mojang.authlib.GameProfile;
import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.logistics.EnergyInjectorBlockEntity;
import dev.symo.actualgenerators.logistics.LinkNetworkManager;
import dev.symo.actualgenerators.logistics.LogicPadBlockEntity;
import dev.symo.actualgenerators.logistics.PadAction;
import dev.symo.actualgenerators.logistics.PadChannel;
import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.logistics.PadLook;
import dev.symo.actualgenerators.logistics.Sharing;
import dev.symo.actualgenerators.machine.AsPlayer;
import dev.symo.actualgenerators.machine.RedstoneMode;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.menu.LogicPadMenu;
import dev.symo.actualgenerators.network.OpenPadPayload;
import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.world.LaidByAMachine;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.game.ServerboundSetCreativeModeSlotPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.DirectionalPlaceContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Who is told what of a pad: everybody near it what is seen of it, and whoever has its window open what it is set to.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class PadTellingTests {
    private static final String PLATFORM = "platform";
    private static final BlockPos CHEST = new BlockPos(1, 2, 1);
    private static final BlockPos PAD = CHEST.south();
    private static final BlockPos COPY = new BlockPos(3, 2, 2);
    private static final String LABEL = "Copied";

    private PadTellingTests() {
    }

    /** A pad with a card on every channel and in every tab, a tier and a Filter weighs as much on the way to a player as one nobody has set. */
    @GameTest(template = PLATFORM)
    public static void theWorldIsToldNothingAPadIsSetTo(GameTestHelper helper) {
        PadFace pad = linkedPad(helper);
        LogicPadBlockEntity block = LogicPadTests.padBlock(helper, PAD);
        HolderLookup.Provider registries = helper.getLevel().registryAccess();
        int asPlaced = block.getUpdateTag(registries).sizeInBytes();
        int placedSave = block.saveWithoutMetadata(registries).sizeInBytes();
        setEverything(pad);
        helper.assertTrue(block.saveWithoutMetadata(registries).sizeInBytes() > placedSave + 4096, "the rig: the pad has a great deal to save now");
        CompoundTag told = block.getUpdateTag(registries);
        helper.assertValueEqual(told.sizeInBytes(), asPlaced, "the size of what everybody near is told of a pad with everything set, beside one as placed: " + told);
        helper.succeed();
    }

    /** What is drawn of a pad in the world and by the Linking Tool is told, and is still there when the server refuses the player's break. */
    @GameTest(template = PLATFORM)
    public static void theWorldIsToldWhatIsSeenOfAPad(GameTestHelper helper) {
        PadFace pad = linkedPad(helper);
        setEverything(pad);
        pad.setLabel("Seen from afar");
        pad.setPaused(true);
        HolderLookup.Provider registries = helper.getLevel().registryAccess();
        LogicPadBlockEntity block = LogicPadTests.padBlock(helper, PAD);
        LogicPadBlockEntity theirs = loaded(block, block.getUpdateTag(registries), registries);
        String meant = seen(pad);
        helper.assertTrue(!PadLook.of(pad).equals(PadLook.NONE), "the rig: the pad shows what it does");
        helper.assertValueEqual(seen(Objects.requireNonNull(theirs.face(pad.direction()))), meant, "what a player's game knows of the pad");
        // The player's own game keeps a copy of a block while it breaks it ahead of the server, and lays that when the server says no.
        LogicPadBlockEntity laidAgain = loaded(block, theirs.saveWithoutMetadata(registries), registries);
        helper.assertValueEqual(seen(Objects.requireNonNull(laidAgain.face(pad.direction()))), meant, "what is seen of the pad after a refused break");
        helper.succeed();
    }

    /** The window at a pad is built from its opening packet, and is told again of everything anybody changes. */
    @GameTest(template = PLATFORM)
    public static void aPadsWindowIsToldEverythingThePadIsSetTo(GameTestHelper helper) {
        PadFace pad = linkedPad(helper);
        setEverything(pad);
        LogicPadBlockEntity block = LogicPadTests.padBlock(helper, PAD);
        HolderLookup.Provider registries = helper.getLevel().registryAccess();
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        LogicPadTests.rightClick(helper, player, PAD, false);
        LogicPadMenu window = LogicPadTests.padWindow(helper, player);
        LogicPadMenu theirs = new LogicPadMenu(window.containerId, player.getInventory(), LogicPadTests.openedWith(player));
        helper.assertTrue(!theirs.isFromAfar() && theirs.face().host() != block, "the window is at the pad, and has a pad of its own");
        helper.assertValueEqual(theirs.face().host().tagOf(pad.direction(), registries), block.tagOf(pad.direction(), registries), "the pad in a window that just opened");

        // Not a thing of it is seen in the world.
        pad.link(9, TransferKind.FLUID).setKeep(4321);
        helper.runAfterDelay(2, () -> {
            window.broadcastChanges();
            if (!(LogicPadTests.toldLast(player) instanceof OpenPadPayload told)) {
                throw new GameTestAssertException("the window is not told of a Keep somebody else set");
            }
            theirs.acceptPad(told.pad());
            helper.assertValueEqual(theirs.face().host().tagOf(pad.direction(), registries), block.tagOf(pad.direction(), registries), "the pad in the window after a Keep was set");
            helper.succeed();
        });
    }

    /** A number set in a window goes to that window; everybody near the pad hears of it only when the pad looks another way. */
    @GameTest(template = PLATFORM)
    public static void onlyAChangeThatIsSeenIsToldToEverybodyNear(GameTestHelper helper) {
        PadFace pad = linkedPad(helper);
        PadChannel link = pad.link(2, TransferKind.ITEM);
        link.setRole(true, false);
        BlockPos at = helper.absolutePos(PAD);
        helper.runAfterDelay(3, () -> {
            helper.assertFalse(Told.queued(helper, at), "the rig: nothing about the pad waits to be told");
            int before = pad.host().syncs();
            link.setKeep(PadAction.IN, 64);
            link.setPriority(3);
            pad.upgradeHandler().setStackInSlot(PadFace.SLOT_TIER, ModItems.IRON_TIER_UPGRADE.toStack());
            helper.assertValueEqual(pad.host().syncs() - before, 3, "changes an open window is told of");
            helper.assertFalse(Told.queued(helper, at), "a Keep, a Priority and a tier are told to everybody near");
            pad.setPaused(true);
            helper.assertTrue(Told.queued(helper, at), "a pause is told to everybody near");
            helper.succeed();
        });
    }

    /** The same for each of the others that are seen, one to a tick, since a tick's changes go out as one. */
    @GameTest(template = PLATFORM)
    public static void everyChangeThatIsSeenIsToldToEverybodyNear(GameTestHelper helper) {
        PadFace pad = linkedPad(helper);
        PadChannel link = pad.link(2, TransferKind.ITEM);
        BlockPos at = helper.absolutePos(PAD);
        List<Change> changes = List.of(
                new Change("a role", () -> link.setRole(true, false)),
                new Change("what an action asks of redstone", () -> link.setRedstoneMode(PadAction.IN, RedstoneMode.WITH_SIGNAL)),
                new Change("a pause", () -> pad.setPaused(true)),
                new Change("the end of a pause", () -> pad.setPaused(false)),
                new Change("a pause that looks like nothing new", () -> pad.setPaused(true)),
                new Change("a label", () -> pad.setLabel("Named")),
                new Change("a pad set back to nothing", pad::blank),
                new Change("a label on a pad that does nothing", () -> pad.setLabel("Again")),
                new Change("such a pad set back to nothing", pad::blank),
                new Change("a network left", () -> LogicPadTests.manager(helper).leave(pad)));
        var steps = helper.startSequence().thenIdle(3);
        for (Change change : changes) {
            steps = steps.thenExecuteAfter(2, () -> {
                helper.assertFalse(Told.queued(helper, at), "the rig: before " + change.what + " nothing about the pad waits to be told");
                change.make.run();
                helper.assertTrue(Told.queued(helper, at), change.what + " is not told to everybody near");
            });
        }
        steps.thenSucceed();
    }

    private record Change(String what, Runnable make) {
    }

    // ------------------------------------------------------------------ copies made in creative

    /**
     * A copy knows its pad's label and none of its settings. The first pad to bring a label onto a network is the one all others are
     * set up after, so a copy that came first with the label would set the pad it was made from back to nothing.
     */
    @GameTest(template = PLATFORM)
    public static void aCopyNeverTakesTheSettingsOffThePadItWasMadeFrom(GameTestHelper helper) {
        LogicPadTests.barrel(helper, CHEST);
        LogicPadTests.pad(helper, PAD, Direction.NORTH);
        PadFace pad = LogicPadTests.face(helper, PAD);
        setEverything(pad);
        pad.setLabel(LABEL);
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        PadFace copy = placeACopy(helper, player, false);
        helper.assertTrue(!copy.isLinked() && copy.linkIfSet(0, TransferKind.ITEM) == null, "the rig: the copy came with settings, or on a network");
        helper.assertValueEqual(copy.label(), "", "the label of a copy no network knows the label of");
        LinkNetworkManager manager = LogicPadTests.manager(helper);
        UUID network = manager.create("Copies", helper.getLevel().dimension());
        manager.join(copy, network);
        manager.join(pad, network);
        helper.assertValueEqual(pad.link(4, TransferKind.ITEM).priority(), 5, "the priority of the pad a copy was made of, both on one network");
        helper.assertValueEqual(pad.label(), LABEL, "its label");
        cleared(helper, network, player);
        helper.succeed();
    }

    /** The same of a chunk that a client has saved, as the tools that save a world from outside it do: there the pad is read before it stands anywhere. */
    @GameTest(template = PLATFORM)
    public static void aPadOutOfAClientsSaveBringsNoLabelWithoutItsSettings(GameTestHelper helper) {
        LogicPadTests.barrel(helper, CHEST);
        LogicPadTests.pad(helper, PAD, Direction.NORTH);
        PadFace pad = LogicPadTests.face(helper, PAD);
        pad.setLabel(LABEL);
        Saves.reload(helper, PAD);
        LogicPadBlockEntity clients = (LogicPadBlockEntity) helper.getBlockEntity(PAD);
        helper.startSequence()
                .thenIdle(2)
                .thenExecute(() -> {
                    helper.assertValueEqual(LogicPadTests.face(helper, PAD).label(), LABEL, "the label of a pad out of the server's own save");
                    CompoundTag theirs = loaded(clients, clients.getUpdateTag(helper.getLevel().registryAccess()), helper.getLevel().registryAccess())
                            .saveCustomOnly(helper.getLevel().registryAccess());
                    Saves.reload(helper, PAD, saved -> saved.merge(theirs));
                })
                .thenIdle(2)
                .thenExecute(() -> helper.assertValueEqual(LogicPadTests.face(helper, PAD).label(), "", "the label of a pad out of a client's save"))
                .thenSucceed();
    }

    /** On its pad's network a copy is set up after the label it wears, also when that label was deleted once and given again. */
    @GameTest(template = PLATFORM)
    public static void aCopyIsSetUpAfterTheLabelItsNetworkKnows(GameTestHelper helper) {
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        PadFace pad = linkedPad(helper);
        LinkNetworkManager manager = LogicPadTests.manager(helper);
        manager.relabel(pad, LABEL, true, player);
        helper.assertTrue(manager.deleteLabel(pad.networkId(), LABEL, player), "the rig: the label is deleted");
        setEverything(pad);
        manager.relabel(pad, LABEL, true, player);
        PadFace copy = placeACopy(helper, player, false);
        helper.assertTrue(copy.isLinked() && Objects.equals(copy.networkId(), pad.networkId()), "a copy is on the network of the pad it was made of");
        helper.assertValueEqual(copy.label(), LABEL, "the label of a copy its network knows the label of");
        PadChannel set = copy.linkIfSet(4, TransferKind.ITEM);
        helper.assertTrue(set != null && set.priority() == 5, "a copy that wears a label of its network is set up like it");
        helper.assertValueEqual(pad.link(4, TransferKind.ITEM).priority(), 5, "the priority of the pad it was made of");
        helper.succeed();
    }

    /** The server puts what the pad holds into a copy, so the copy is set up like the pad and is on its network. */
    @GameTest(template = PLATFORM)
    public static void aCopyIsSetUpLikeThePad(GameTestHelper helper) {
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        PadFace pad = linkedPad(helper);
        setEverything(pad);
        PadFace copy = placeACopy(helper, player, true);
        helper.assertTrue(copy.isLinked() && Objects.equals(copy.networkId(), pad.networkId()), "a copy is on the network of the pad it was made of");
        assertSetUp(helper, copy, "a copy");
        helper.succeed();
    }

    /** Six pads stand in one block: a copy laid beside one leaves that one as it is, and brings the pad of its own side and no other. */
    @GameTest(template = PLATFORM)
    public static void aCopyLaidBesideAPadLeavesThatPadAlone(GameTestHelper helper) {
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        LogicPadTests.barrel(helper, CHEST);
        LogicPadTests.pad(helper, PAD, Direction.NORTH);
        helper.setBlock(PAD.below(), Blocks.BARREL);
        LogicPadTests.pad(helper, PAD, Direction.DOWN);
        setEverything(LogicPadTests.face(helper, PAD, Direction.DOWN));
        LogicPadTests.face(helper, PAD, Direction.NORTH).link(0, TransferKind.ITEM).setPriority(33);
        PadFace stands = placeACopy(helper, player, true);
        helper.assertValueEqual(stands.link(0, TransferKind.ITEM).priority(), 33, "the rig: the priority of a copy on the side its pad was on");
        helper.assertTrue(helper.getEntities(EntityType.ITEM).isEmpty(), "a copy of a block with two pads dropped the other one: " + helper.getEntities(EntityType.ITEM));

        stands.link(0, TransferKind.ITEM).setPriority(44);
        helper.setBlock(COPY.below(), Blocks.BARREL);
        LogicPadTests.placePad(helper, player, COPY.below(), Direction.UP, copied(helper, player, PAD, true));
        PadFace second = LogicPadTests.padBlock(helper, COPY).face(Direction.DOWN);
        helper.assertTrue(second != null, "the rig: the second copy is on the block");
        assertSetUp(helper, second, "a copy laid beside a pad");
        PadFace first = LogicPadTests.padBlock(helper, COPY).face(Direction.NORTH);
        helper.assertTrue(first == stands && first.link(0, TransferKind.ITEM).priority() == 44, "a copy laid beside a pad took that pad's settings");
        helper.assertTrue(player.getUUID().equals(second.placer()), "who placed the second copy: " + second.placer());
        helper.succeed();
    }

    /**
     * Whoever places a copy is who placed it. On a network that does not take them it does not stay, and it has nothing that is
     * set there. Laid in survival it keeps the Filters and upgrades that were in the item.
     */
    @GameTest(template = PLATFORM)
    public static void aCopyBelongsToWhoeverPlacesIt(GameTestHelper helper) {
        ServerPlayer owner = LogicPadTests.testPlayer(helper, "CopyOwner");
        ServerPlayer stranger = LogicPadTests.testPlayer(helper, "CopyStranger");
        UUID network = privatePad(helper, owner);
        for (boolean stillThere : new boolean[] {true, false}) {
            String which = stillThere ? "" : ", made of a pad that was gone by then";
            PadFace theirs = placeACopy(helper, stranger, stillThere);
            helper.assertTrue(!theirs.isLinked(), "a stranger's copy of a pad is on the pad's network, which does not take them" + which);
            helper.assertTrue(!theirs.hasAnythingSet(), "a stranger's copy of a pad has what is set on the network" + which);
            helper.assertTrue(helper.getEntities(EntityType.ITEM).isEmpty(), "a copy laid in creative left on the floor " + helper.getEntities(EntityType.ITEM) + which);
            helper.setBlock(COPY, Blocks.AIR);
            PadFace own = placeACopy(helper, owner, stillThere);
            helper.assertTrue(network.equals(own.networkId()), "the owner's copy is on the network of the pad it was made of" + which);
            if (stillThere) {
                assertSetUp(helper, own, "the owner's copy");
            } else {
                // What a label stands for, which hands out no upgrade and no Filter.
                helper.assertValueEqual(own.link(4, TransferKind.ITEM).priority(), 5, "the priority of the owner's copy" + which);
            }
            helper.setBlock(COPY, Blocks.AIR);
            helper.killAllEntitiesOfClass(ItemEntity.class);
        }
        ItemStack given = copied(helper, stranger, PAD, true);
        stranger.setGameMode(GameType.SURVIVAL);
        LogicPadTests.placePad(helper, stranger, COPY.north(), Direction.SOUTH, given);
        PadFace laid = LogicPadTests.face(helper, COPY);
        helper.assertTrue(!laid.isLinked() && laid.link(4, TransferKind.ITEM).priority() == 0 && laid.label().isEmpty(), "a stranger's copy, laid in survival, is set up like the pad");
        helper.assertTrue(laid.upgradeHandler().getStackInSlot(PadFace.SLOT_TIER).is(ModItems.IRON_TIER_UPGRADE.get())
                && laid.filterHandler().getStackInSlot(PadFace.filterSlot(1, TransferKind.ITEM)).is(ModItems.FILTER.get()), "a copy laid in survival lost its upgrade or its Filter");
        cleared(helper, network, owner);
        helper.succeed();
    }

    /** A Block Shifter lays a copy as a hand does: the pad it lays and no other, on the network only for a player it takes. */
    @GameTest(template = PLATFORM)
    public static void aCopyAMachineLaysIsLaidAsByHand(GameTestHelper helper) {
        ServerPlayer owner = LogicPadTests.testPlayer(helper, "CopyOwner");
        ServerPlayer stranger = LogicPadTests.testPlayer(helper, "CopyStranger");
        UUID network = privatePad(helper, owner);
        ServerLevel level = helper.getLevel();
        ItemStack given = copied(helper, owner, PAD, true);
        helper.setBlock(COPY.below(), Blocks.BARREL);
        BlockPos at = helper.absolutePos(COPY);
        for (ServerPlayer whose : List.of(stranger, owner)) {
            FakePlayer placer = FakePlayerFactory.get(level, whose.getGameProfile());
            BlockState wanted = LaidByAMachine.state(level, placer, at, Direction.DOWN, given, true);
            helper.assertTrue(wanted != null && AsPlayer.place(level, placer, at, wanted, () -> LaidByAMachine.rest(level, placer, at, given)),
                    "the rig: the machine lays the pad as " + wanted);
            LogicPadBlockEntity block = (LogicPadBlockEntity) helper.getBlockEntity(COPY);
            helper.assertTrue(block.faces().size() == 1 && block.face(Direction.DOWN) != null, "a machine lays one pad, and there are "
                    + block.faces().stream().map(PadFace::direction).toList());
            PadFace laid = block.face(Direction.DOWN);
            helper.assertTrue(whose == owner ? network.equals(laid.networkId()) : !laid.isLinked(), "the network of a copy that the machine of "
                    + whose.getGameProfile().getName() + " laid: " + laid.networkId());
            if (whose == owner) {
                assertSetUp(helper, laid, "the copy a machine laid");
            }
            helper.setBlock(COPY, Blocks.AIR);
            helper.killAllEntitiesOfClass(ItemEntity.class);
        }
        cleared(helper, network, owner);
        helper.succeed();
    }

    /** An operator counts as every network's owner: what they lay is on it and stays there. */
    @GameTest(template = PLATFORM)
    public static void anOperatorsCopyStaysOnTheNetwork(GameTestHelper helper) {
        ServerPlayer owner = LogicPadTests.testPlayer(helper, "CopyOwner");
        ServerPlayer operator = LogicPadTests.testPlayer(helper, "CopyOperator", 2);
        UUID network = privatePad(helper, owner);
        helper.setBlock(COPY.north(), Blocks.BARREL);
        LogicPadTests.placePad(helper, operator, COPY.north(), Direction.SOUTH, copied(helper, operator, PAD, true));
        PadFace laid = LogicPadTests.face(helper, COPY);
        helper.assertTrue(network.equals(laid.networkId()), "an operator's copy of a pad is not on its network, but on " + laid.networkId());
        assertSetUp(helper, laid, "an operator's copy");
        LinkNetworkManager manager = LogicPadTests.manager(helper);
        helper.setBlock(COPY, Blocks.AIR);
        EnergyInjectorBlockEntity injector = LogicPadTests.injectorAt(helper, COPY);
        injector.setPlacer(owner.getUUID());
        manager.joinInjector(injector, network, owner);
        ItemStack given = copied(helper, operator, COPY, true);
        helper.setBlock(COPY, Blocks.AIR);
        LogicPadTests.placePad(helper, operator, COPY.north(), Direction.SOUTH, given);
        EnergyInjectorBlockEntity copy = (EnergyInjectorBlockEntity) helper.getBlockEntity(COPY);
        helper.assertTrue(network.equals(copy.networkId()), "an operator's copy of an injector is not on its network, but on " + copy.networkId());
        cleared(helper, network, owner);
        helper.succeed();
    }

    /** What others put into a machine an operator set down is not laid at the operator's word: a stranger's copy came on any private network that way. */
    @GameTest(template = PLATFORM)
    public static void anOperatorsMachineLaysNoCopyOntoAForeignNetwork(GameTestHelper helper) {
        ServerPlayer owner = LogicPadTests.testPlayer(helper, "CopyOwner");
        UUID network = privatePad(helper, owner);
        ServerLevel level = helper.getLevel();
        ItemStack given = copied(helper, owner, PAD, true);
        helper.setBlock(COPY.below(), Blocks.BARREL);
        BlockPos at = helper.absolutePos(COPY);
        FakePlayer placer = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "CopyOperator")) {
            @Override
            protected int getPermissionLevel() {
                return 2;
            }
        };
        BlockState wanted = LaidByAMachine.state(level, placer, at, Direction.DOWN, given, true);
        helper.assertTrue(placer.hasPermissions(2) && wanted != null
                && AsPlayer.place(level, placer, at, wanted, () -> LaidByAMachine.rest(level, placer, at, given)), "the rig: an operator's machine lays the pad as " + wanted);
        PadFace laid = LogicPadTests.face(helper, COPY, Direction.DOWN);
        helper.assertTrue(!laid.isLinked(), "an operator's machine laid a copy onto a network that does not take the operator: " + laid.networkId());
        PadChannel set = laid.linkIfSet(4, TransferKind.ITEM);
        helper.assertTrue((set == null || set.isBlank()) && laid.label().isEmpty(), "a copy that came onto no network still has the settings of the pad it was made of");
        // The item is gone, and what was in it was somebody's.
        helper.assertTrue(laid.upgradeHandler().getStackInSlot(PadFace.SLOT_TIER).is(ModItems.IRON_TIER_UPGRADE.get())
                && laid.filterHandler().getStackInSlot(PadFace.filterSlot(1, TransferKind.ITEM)).is(ModItems.FILTER.get()), "a copy a machine laid lost its upgrade or its Filter");
        cleared(helper, network, owner);
        helper.succeed();
    }

    /** What a pad knows of the place it stood in does not come along: a lamp behind the copy stayed dark for the signal the other pad gave. */
    @GameTest(template = PLATFORM)
    public static void aCopyKnowsNothingOfWhereItWasMade(GameTestHelper helper) {
        ServerPlayer owner = LogicPadTests.testPlayer(helper, "CopyOwner");
        UUID network = privatePad(helper, owner);
        ItemStack given = copied(helper, owner, PAD, true);
        CompoundTag there = new CompoundTag();
        there.putByte("SignalOut", (byte) 15);
        there.putBoolean("SignalOwed", true);
        there.putBoolean("Served", true);
        there.putBoolean("Powered", true);
        there.putString("Host", "minecraft:dirt");
        CustomData.update(DataComponents.BLOCK_ENTITY_DATA, given, tag -> tag.getList("Faces", Tag.TAG_COMPOUND).getCompound(0).merge(there));
        // On a barrel it would say of itself that it was served.
        helper.setBlock(COPY.north(), Blocks.STONE);
        LogicPadTests.placePad(helper, owner, COPY.north(), Direction.SOUTH, given);
        assertSetUp(helper, LogicPadTests.face(helper, COPY), "the rig: the copy");
        CompoundTag saved = helper.getBlockEntity(COPY).saveWithoutMetadata(helper.getLevel().registryAccess())
                .getList("Faces", Tag.TAG_COMPOUND).getCompound(0);
        helper.assertValueEqual(saved.getString("Host"), "minecraft:stone", "the block a copy says it is on");
        for (String key : List.of("SignalOut", "SignalOwed", "Served", "Powered")) {
            helper.assertTrue(!saved.contains(key), "a copy has the " + key + " of the pad it was made of: " + saved.get(key));
        }
        cleared(helper, network, owner);
        helper.succeed();
    }

    /** Something that lays blocks and names no player: no network can say whether it takes them, so the copy is on none. */
    @GameTest(template = PLATFORM)
    public static void aCopyLaidByNobodyIsOnNoNetwork(GameTestHelper helper) {
        ServerPlayer owner = LogicPadTests.testPlayer(helper, "CopyOwner");
        UUID network = privatePad(helper, owner);
        ItemStack given = copied(helper, owner, PAD, true);
        helper.setBlock(COPY.below(), Blocks.BARREL);
        InteractionResult laid = ((BlockItem) given.getItem()).place(
                new DirectionalPlaceContext(helper.getLevel(), helper.absolutePos(COPY), Direction.DOWN, given, Direction.UP));
        helper.assertTrue(laid.consumesAction(), "the rig: the pad is laid: " + laid);
        PadFace pad = ((LogicPadBlockEntity) helper.getBlockEntity(COPY)).faces().getFirst();
        helper.assertTrue(!pad.isLinked() && pad.link(4, TransferKind.ITEM).priority() == 0 && pad.label().isEmpty(),
                "a copy nobody laid is on the private network it was made on, or is set up like the pad there: " + pad.networkId());
        helper.assertTrue(pad.filterHandler().getStackInSlot(PadFace.filterSlot(1, TransferKind.ITEM)).is(ModItems.FILTER.get()), "a copy nobody laid lost its Filter");
        cleared(helper, network, owner);
        helper.succeed();
    }

    /** The same of an Energy Injector: a copy feeds the network it was made on only for a player that network takes. */
    @GameTest(template = PLATFORM)
    public static void aCopiedInjectorIsOnlyOnANetworkThatTakesItsPlacer(GameTestHelper helper) {
        ServerPlayer owner = LogicPadTests.testPlayer(helper, "CopyOwner");
        ServerPlayer stranger = LogicPadTests.testPlayer(helper, "CopyStranger");
        EnergyInjectorBlockEntity injector = LogicPadTests.injectorAt(helper, PAD);
        LinkNetworkManager manager = LogicPadTests.manager(helper);
        UUID network = manager.create("Mine alone", helper.getLevel().dimension(), owner);
        manager.share(network, owner, Sharing.PRIVATE);
        injector.setPlacer(owner.getUUID());
        manager.joinInjector(injector, network, owner);
        for (ServerPlayer player : List.of(stranger, owner)) {
            player.setGameMode(GameType.CREATIVE);
            helper.setBlock(COPY.north(), Blocks.STONE);
            LogicPadTests.placePad(helper, player, COPY.north(), Direction.SOUTH, copied(helper, player, PAD, true));
            EnergyInjectorBlockEntity copy = (EnergyInjectorBlockEntity) helper.getBlockEntity(COPY);
            helper.assertTrue(player.getUUID().equals(copy.placer()), "who placed the copy of an injector: " + copy.placer());
            helper.assertTrue(player == owner ? network.equals(copy.networkId()) : !copy.isLinked(), "the network of an injector copied by "
                    + player.getGameProfile().getName() + ": " + copy.networkId());
            helper.setBlock(COPY, Blocks.AIR);
        }
        cleared(helper, network, owner);
        helper.succeed();
    }

    /**
     * What Ctrl and the middle button give a player in creative. Their own game puts what it knows of the block into the item and sends it, and the
     * server puts what the block holds over that. With the block gone by then, it takes the item as it was sent.
     */
    private static ItemStack copied(GameTestHelper helper, ServerPlayer player, BlockPos at, boolean stillThere) {
        HolderLookup.Provider registries = helper.getLevel().registryAccess();
        BlockEntity block = helper.getBlockEntity(at);
        BlockEntity clients = ((EntityBlock) block.getBlockState().getBlock()).newBlockEntity(block.getBlockPos(), block.getBlockState());
        clients.loadWithComponents(block.getUpdateTag(registries), registries);
        CompoundTag known = clients.saveCustomAndMetadata(registries);
        if (!stillThere) {
            known.putInt("y", helper.getLevel().getMinBuildHeight());
        }
        ItemStack copy = new ItemStack(block.getBlockState().getBlock());
        BlockItem.setBlockEntityData(copy, block.getType(), known);
        player.setGameMode(GameType.CREATIVE);
        int hotbar = InventoryMenu.USE_ROW_SLOT_START;
        player.connection.handleSetCreativeModeSlot(new ServerboundSetCreativeModeSlotPacket(hotbar, copy));
        ItemStack taken = player.inventoryMenu.getSlot(hotbar).getItem().copy();
        helper.assertTrue(taken.has(DataComponents.BLOCK_ENTITY_DATA), "the rig: the server took the copy as " + taken);
        return taken;
    }

    /** Takes the pads of a test away and the network they were on. */
    private static void cleared(GameTestHelper helper, UUID network, ServerPlayer owner) {
        helper.setBlock(PAD, Blocks.AIR);
        helper.setBlock(COPY, Blocks.AIR);
        helper.assertTrue(LogicPadTests.manager(helper).delete(network, owner), "the rig: the test's network is left behind");
    }

    /** The pad copies are made of, with everything set, on a network of its owner's alone. */
    private static UUID privatePad(GameTestHelper helper, ServerPlayer owner) {
        LogicPadTests.barrel(helper, CHEST);
        LogicPadTests.pad(helper, PAD, Direction.NORTH);
        PadFace pad = LogicPadTests.face(helper, PAD);
        LinkNetworkManager manager = LogicPadTests.manager(helper);
        UUID network = manager.create("Mine alone", helper.getLevel().dimension(), owner);
        manager.share(network, owner, Sharing.PRIVATE);
        pad.setPlacer(owner.getUUID());
        manager.join(pad, network, owner);
        setEverything(pad);
        manager.relabel(pad, LABEL, true, owner);
        return network;
    }

    private static void assertSetUp(GameTestHelper helper, PadFace pad, String which) {
        PadChannel set = pad.linkIfSet(4, TransferKind.ITEM);
        helper.assertTrue(set != null && set.priority() == 5, which + " has not the priority of the pad it was made of");
        helper.assertTrue(pad.upgradeHandler().getStackInSlot(PadFace.SLOT_TIER).is(ModItems.IRON_TIER_UPGRADE.get()), which + " has not its tier");
        helper.assertTrue(pad.filterHandler().getStackInSlot(PadFace.filterSlot(1, TransferKind.ITEM)).is(ModItems.FILTER.get()), which + " has not its Filter");
    }

    /** A copy of the pad, laid onto a second barrel. */
    private static PadFace placeACopy(GameTestHelper helper, ServerPlayer player, boolean stillThere) {
        helper.setBlock(COPY.north(), Blocks.BARREL);
        LogicPadTests.placePad(helper, player, COPY.north(), Direction.SOUTH, copied(helper, player, PAD, stillThere));
        PadFace placed = LogicPadTests.face(helper, COPY);
        helper.assertTrue(player.getUUID().equals(placed.placer()), "who placed a copy of a pad: " + placed.placer() + ", not " + player.getUUID());
        return placed;
    }

    // ------------------------------------------------------------------ rigs

    private static PadFace linkedPad(GameTestHelper helper) {
        LogicPadTests.barrel(helper, CHEST);
        LogicPadTests.pad(helper, PAD, Direction.NORTH);
        LogicPadTests.linkAll(helper, PAD);
        return LogicPadTests.face(helper, PAD);
    }

    private static void setEverything(PadFace pad) {
        for (int channel = 0; channel < PadFace.CHANNELS; channel++) {
            for (TransferKind kind : TransferKind.all()) {
                PadChannel link = pad.link(channel, kind);
                link.setRole(channel % 2 == 0, channel % 3 == 0);
                link.setPriority(channel + 1);
                link.setKeep(100 + channel);
            }
        }
        pad.upgradeHandler().setStackInSlot(PadFace.SLOT_TIER, ModItems.IRON_TIER_UPGRADE.toStack());
        pad.filterHandler().setStackInSlot(PadFace.filterSlot(1, TransferKind.ITEM), ModItems.FILTER.toStack());
    }

    private static LogicPadBlockEntity loaded(LogicPadBlockEntity like, CompoundTag tag, HolderLookup.Provider registries) {
        LogicPadBlockEntity copy = new LogicPadBlockEntity(like.getBlockPos(), like.getBlockState());
        copy.loadWithComponents(tag, registries);
        return copy;
    }

    /** What the block's tint and the Linking Tool's lines ask of a pad. */
    private static String seen(PadFace pad) {
        return "label " + pad.label() + ", paused " + pad.paused() + ", look " + pad.toldLook() + ", network " + pad.networkId() + " " + pad.networkName()
                + ", colour " + pad.networkColour() + ", centre " + pad.networkCenter() + " in " + pad.networkHome() + ", reach " + pad.reach() + " " + pad.range();
    }
}
