package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.logistics.LinkedPlace;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;
import net.minecraft.world.item.Item;
import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.item.FilterItem;
import dev.symo.actualgenerators.logistics.ChannelSettings;
import dev.symo.actualgenerators.logistics.EnergyInjectorBlockEntity;
import dev.symo.actualgenerators.logistics.FilterContents;
import dev.symo.actualgenerators.logistics.LinkNetworkManager;
import dev.symo.actualgenerators.logistics.LogicPadBlock;
import dev.symo.actualgenerators.logistics.LogicPadBlockEntity;
import dev.symo.actualgenerators.logistics.NamePattern;
import dev.symo.actualgenerators.logistics.PadAction;
import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.machine.IoMode;
import dev.symo.actualgenerators.machine.MachineConfigSnapshot;
import dev.symo.actualgenerators.machine.RedstoneMode;
import dev.symo.actualgenerators.machine.RelativeSide;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.menu.LogicPadMenu;
import dev.symo.actualgenerators.menu.NetworkPickerMenu;
import dev.symo.actualgenerators.menu.WindowAnswer;
import dev.symo.actualgenerators.network.Costly;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModDataComponents;
import dev.symo.actualgenerators.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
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
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.UnaryOperator;

import static dev.symo.actualgenerators.gametest.LogicPadTests.barrel;
import static dev.symo.actualgenerators.gametest.LogicPadTests.face;
import static dev.symo.actualgenerators.gametest.LogicPadTests.linkAll;
import static dev.symo.actualgenerators.gametest.LogicPadTests.manager;
import static dev.symo.actualgenerators.gametest.LogicPadTests.testPlayer;

/** What the bug hunt of 2026-12-26 found in the networks: chunks that go, saves that are damaged, and what a client may fill. */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class PadHardeningTests {
    private static final String EMPTY = "empty";
    private static final String PLATFORM = "platform";
    private static final String ARENA = "arena";
    private static final int ITEMS = 0;

    private PadHardeningTests() {
    }

    // ------------------------------------------------------------------ chunks

    /**
     * A chunk that comes back in the same tick another pad of the network is laid or taken away is heard of like any
     * other: its pads take what their label was given meanwhile. The near pad comes and goes every tick here.
     */
    @GameTest(template = PLATFORM, timeoutTicks = 1200)
    public static void aChunkThatComesBackAsAPadIsLaidIsHeardOf(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer owner = testPlayer(helper);
        LinkNetworkManager manager = manager(helper);
        HeldChunks chunk = new HeldChunks(helper, -71_000, -71_000);
        BlockPos at = new BlockPos(1, 2, 1);
        barrel(helper, at);
        LogicPadTests.pad(helper, at.south(), Direction.NORTH);
        PadFace near = face(helper, at.south());
        PadFace[] far = new PadFace[1];
        UUID[] network = new UUID[1];
        chunk.hold(HeldChunks.TICKED);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(chunk.isThere(), "the chunk is there"))
                .thenExecute(() -> {
                    network[0] = manager.create("Far away", level.dimension(), owner);
                    BlockPos source = chunk.at(4, 100, 4);
                    far(level, source);
                    far[0] = farPad(level, source);
                    manager.join(far[0], network[0]);
                    far[0].link(ITEMS, TransferKind.ITEM).setRole(false, true);
                    far[0].link(ITEMS, TransferKind.ITEM).setRedstoneMode(PadAction.OUT, RedstoneMode.ALWAYS);
                    manager.relabel(far[0], "both", true, owner);
                    manager.passNow(network[0], level.getGameTime());
                    chunk.hold(HeldChunks.ONLY_IN_MEMORY);
                })
                .thenWaitUntil(() -> {
                    manager.passNow(network[0], level.getGameTime());
                    helper.assertTrue(!chunk.isThere(), "the chunk is only in memory");
                })
                .thenIdle(5)
                .thenExecute(() -> {
                    manager.passNow(network[0], level.getGameTime());
                    manager.join(near, network[0]);
                    manager.relabel(near, "both", false, owner);
                    near.link(ITEMS, TransferKind.ITEM).setPriority(7);
                    manager.publish(near, owner);
                    manager.leave(near);
                    helper.assertValueEqual(far[0].link(ITEMS, TransferKind.ITEM).priority(), 0, "the rig: the priority of the pad that is away");
                    chunk.hold(HeldChunks.TICKED);
                })
                .thenWaitUntil(() -> {
                    manager.join(near, network[0]);
                    manager.passNow(network[0], level.getGameTime());
                    manager.leave(near);
                    helper.assertTrue(chunk.isThere(), "the chunk is back");
                })
                .thenExecuteFor(5, () -> {
                    manager.join(near, network[0]);
                    manager.passNow(network[0], level.getGameTime());
                    manager.leave(near);
                })
                .thenExecute(() -> {
                    int priority = far[0].link(ITEMS, TransferKind.ITEM).priority();
                    manager.delete(network[0], owner);
                    chunk.letGo();
                    helper.assertValueEqual(priority, 7, "the priority of the pad after it is back, as its label says");
                })
                .thenSucceed();
    }

    /**
     * A chunk nobody is near any more stays in memory for a while and is neither saved with the others
     * nor there for the game: a network moves nothing in it, or a crash would find the items in two
     * places or in none. When somebody comes back it goes on, and knows what it was told meanwhile.
     */
    @GameTest(template = EMPTY, timeoutTicks = 1200)
    public static void aChunkThatOnlyStaysInMemoryIsNotWorkedIn(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer owner = testPlayer(helper);
        LinkNetworkManager manager = manager(helper);
        HeldChunks chunk = new HeldChunks(helper, -70_000, -70_000);
        BlockPos source = chunk.at(4, 100, 4);
        BlockPos target = chunk.at(10, 100, 4);
        Container[] barrels = new Container[2];
        PadFace[] pads = new PadFace[2];
        UUID[] network = new UUID[1];
        int[] before = new int[1];
        chunk.hold(HeldChunks.TICKED);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(chunk.isThere(), "the chunk is there"))
                .thenExecute(() -> {
                    network[0] = manager.create("Far away", level.dimension(), owner);
                    barrels[0] = far(level, source);
                    barrels[1] = far(level, target);
                    for (int index = 0; index < 2; index++) {
                        pads[index] = farPad(level, index == 0 ? source : target);
                        manager.join(pads[index], network[0]);
                    }
                    pads[0].link(ITEMS, TransferKind.ITEM).setRole(false, true);
                    pads[0].link(ITEMS, TransferKind.ITEM).setRedstoneMode(PadAction.OUT, RedstoneMode.ALWAYS);
                    pads[1].link(ITEMS, TransferKind.ITEM).setRole(true, false);
                    BlockPos at = chunk.at(7, 100, 8);
                    level.setBlock(at, ModBlocks.ENERGY_INJECTOR.get().defaultBlockState(), Block.UPDATE_ALL);
                    if (!(level.getBlockEntity(at) instanceof EnergyInjectorBlockEntity injector)) {
                        throw new GameTestAssertException("the rig: no injector far away");
                    }
                    injector.energyStorage().setEnergy(injector.energyStorage().capacity());
                    manager.joinInjector(injector, network[0]);
                    barrels[0].setItem(0, new ItemStack(Items.IRON_INGOT, 64));
                    barrels[0].setItem(1, new ItemStack(Items.IRON_INGOT, 64));
                })
                .thenWaitUntil(() -> helper.assertTrue(iron(barrels[1]) > 0, "the network works while the chunk is there"))
                .thenExecute(() -> {
                    chunk.hold(HeldChunks.ONLY_IN_MEMORY);
                })
                .thenWaitUntil(() -> helper.assertTrue(!chunk.isThere(), "the chunk is only in memory"))
                .thenExecute(() -> {
                    before[0] = iron(barrels[1]);
                    helper.assertTrue(before[0] < 128, "the rig: something is left to send, " + before[0] + " went");
                    manager.rename(network[0], owner, "Still far away");
                })
                .thenIdle(60)
                .thenExecute(() -> {
                    helper.assertValueEqual(iron(barrels[1]), before[0], "iron in the far barrel after 60 ticks with nobody near");
                    chunk.hold(HeldChunks.TICKED);
                })
                .thenWaitUntil(() -> helper.assertTrue(iron(barrels[1]) > before[0], "the network goes on when the chunk is back"))
                .thenExecute(() -> {
                    helper.assertValueEqual(pads[0].networkName(), "Still far away", "the name the pad says after it is back");
                    helper.assertValueEqual(iron(barrels[0]) + iron(barrels[1]), 128, "iron in both barrels");
                    manager.delete(network[0], owner);
                    chunk.letGo();
                })
                .thenSucceed();
    }

    private static Container far(ServerLevel level, BlockPos at) {
        level.setBlock(at, Blocks.BARREL.defaultBlockState(), Block.UPDATE_ALL);
        if (level.getBlockEntity(at) instanceof Container barrel) {
            return barrel;
        }
        throw new GameTestAssertException("the rig: no barrel far away");
    }

    private static PadFace farPad(ServerLevel level, BlockPos barrel) {
        return laidPad(level, barrel.south());
    }

    /**
     * A pad on the block north of it, which has to stand there. A pad in the air falls off at its block's first tick after its
     * chunk comes back, and whether a test sees that is luck: one was red once in many runs for it (2026-12-28).
     */
    static PadFace laidPad(ServerLevel level, BlockPos at) {
        BlockState pads = ModBlocks.LOGIC_PAD.get().defaultBlockState().setValue(LogicPadBlock.FACE_PROPERTIES.get(Direction.NORTH), true);
        if (!pads.canSurvive(level, at)) {
            throw new GameTestAssertException("the rig: nothing behind the pad far away");
        }
        level.setBlock(at, pads, Block.UPDATE_ALL);
        if (level.getBlockEntity(at) instanceof LogicPadBlockEntity pad) {
            pad.addFace(Direction.NORTH);
            PadFace face = pad.face(Direction.NORTH);
            if (face != null) {
                return face;
            }
        }
        throw new GameTestAssertException("the rig: no pad far away");
    }

    private static int iron(Container barrel) {
        return barrel.countItem(Items.IRON_INGOT);
    }

    /** A pad that comes back giving redstone on a network that carries none any more stops giving it. */
    @GameTest(template = PLATFORM)
    public static void aPadThatComesBackGivingRedstoneIsLookedAt(GameTestHelper helper) {
        BlockPos at = new BlockPos(1, 2, 1);
        barrel(helper, at);
        linkAll(helper, at.south());
        PadFace pad = face(helper, at.south());
        LinkNetworkManager manager = manager(helper);
        manager.passNow(pad.networkId(), helper.getLevel().getGameTime());
        // Saved while its channel carried redstone, and away while that was switched off.
        pad.setSignalOut(15);
        manager.refresh(pad);
        manager.passNow(pad.networkId(), helper.getLevel().getGameTime() + 1);
        helper.assertValueEqual(pad.signalOut(), 0, "the redstone it gives on a network that carries none");
        helper.succeed();
    }

    // ------------------------------------------------------------------ the save

    /** One network the save holds damaged is left out, and every other one is still there. */
    @GameTest(template = EMPTY)
    public static void oneDamagedNetworkCostsNoOther(GameTestHelper helper) {
        HolderLookup.Provider registries = helper.getLevel().registryAccess();
        LinkNetworkManager empty = LinkNetworkManager.load(new CompoundTag(), registries);
        ServerPlayer owner = testPlayer(helper);
        List<UUID> made = new ArrayList<>();
        for (String name : List.of("One", "Two", "Three")) {
            made.add(empty.create(name, helper.getLevel().dimension(), owner));
        }
        CompoundTag saved = empty.save(new CompoundTag(), registries);
        ListTag networks = saved.getList("Networks", Tag.TAG_COMPOUND);
        helper.assertValueEqual(networks.size(), 3, "networks in the save");
        UUID damaged = networks.getCompound(1).getUUID("Id");
        networks.getCompound(1).remove("Id");
        LinkNetworkManager back;
        try {
            back = LinkNetworkManager.load(saved, registries);
        } catch (RuntimeException broken) {
            throw new GameTestAssertException("the whole save is lost with one damaged network: " + broken);
        }
        for (UUID id : made) {
            helper.assertValueEqual(back.canAccess(id, owner), !id.equals(damaged), "whether the network " + made.indexOf(id) + " is back");
        }
        helper.succeed();
    }

    // ------------------------------------------------------------------ what a client may fill

    /** One pad renamed over and over does not fill the save: a label nothing wears makes room for the next. */
    @GameTest(template = PLATFORM)
    public static void aNetworkForgetsLabelsNothingWears(GameTestHelper helper) {
        BlockPos kept = new BlockPos(1, 2, 1);
        BlockPos renamed = new BlockPos(3, 2, 1);
        barrel(helper, kept);
        barrel(helper, renamed);
        linkAll(helper, kept.south(), renamed.south());
        LinkNetworkManager manager = manager(helper);
        PadFace keeper = face(helper, kept.south());
        PadFace pad = face(helper, renamed.south());
        keeper.setLabel("kept");
        manager.publish(keeper, null);
        for (int count = 0; count < LinkNetworkManager.MOST_LABELS + 50; count++) {
            pad.setLabel("label " + count);
            manager.publish(pad, null);
        }
        List<String> labels = manager.labels(pad.networkId());
        helper.assertValueEqual(labels.size(), LinkNetworkManager.MOST_LABELS, "labels the network remembers");
        helper.assertTrue(labels.contains("kept"), "the label a pad wears is still one of them");
        helper.assertTrue(labels.contains("label " + (LinkNetworkManager.MOST_LABELS + 49)), "and so is the newest");
        helper.succeed();
    }

    /**
     * What the labels of one player weigh together is bounded, on all their networks: one pad pasted onto
     * over and over is free, and every label of it is saved. Unworn ones make room first; where there is none
     * the label is not kept and the player hears it.
     */
    @GameTest(template = PLATFORM)
    public static void aPlayersLabelsWeighNoMoreThanASaveCarries(GameTestHelper helper) {
        ServerPlayer player = testPlayer(helper, "ag-heavy");
        LinkNetworkManager manager = manager(helper);
        FilterContents heavy = FilterContents.EMPTY;
        for (int count = 0; count < 60; count++) {
            ItemStack named = new ItemStack(Items.PAPER);
            named.set(DataComponents.CUSTOM_NAME, Component.literal(count + "n".repeat(4_000)));
            heavy = heavy.add(FilterContents.Entry.ofItem(named));
        }
        List<PadFace> pads = new ArrayList<>();
        List<UUID> networks = new ArrayList<>();
        for (int x : new int[] {1, 3}) {
            BlockPos at = new BlockPos(x, 2, 1);
            barrel(helper, at);
            LogicPadTests.pad(helper, at.south(), Direction.NORTH);
            PadFace pad = face(helper, at.south());
            networks.add(manager.create("Heavy " + x, helper.getLevel().dimension(), player));
            manager.join(pad, networks.getLast(), player);
            pads.add(pad);
        }
        for (String light : List.of("spare", "last")) {
            pads.getLast().setLabel(light);
            manager.publish(pads.getLast(), player);
        }
        fillWith(heavy, pads.getFirst());
        for (int count = 0; count < 20; count++) {
            pads.getFirst().setLabel("label " + count);
            manager.publish(pads.getFirst(), player);
        }
        fillWith(heavy, pads.getLast());
        manager.publish(pads.getLast(), player);
        String worn = pads.getLast().label();
        FilterContents still = FilterItem.contents(pads.getLast().filterHandler().getStackInSlot(0));
        List<String> first = manager.labels(networks.getFirst());
        List<String> second = manager.labels(networks.getLast());
        List<String> heard = LogicPadTests.heard(player);
        long weight = 0;
        long light = 0;
        for (Tag each : manager.save(new CompoundTag(), helper.getLevel().registryAccess()).getList("Networks", Tag.TAG_COMPOUND)) {
            UUID id = ((CompoundTag) each).getUUID("Id");
            int labels = ((CompoundTag) each).getCompound("Labels").sizeInBytes();
            weight += networks.contains(id) ? labels : 0;
            light += networks.getLast().equals(id) ? labels : 0;
        }
        // Another player's network with labels of its own: beside what this one has it is too much.
        ServerPlayer giver = testPlayer(helper, "ag-giver");
        UUID gift = manager.create("Gift", helper.getLevel().dimension(), giver);
        manager.join(pads.getLast(), gift, giver);
        pads.getLast().setLabel("gift");
        manager.publish(pads.getLast(), giver);
        boolean labelled = manager.labels(gift).contains("gift");
        manager.invite(gift, giver, player.getUUID(), "ag-heavy");
        boolean handed = manager.transfer(gift, giver, player.getUUID());
        manager.leave(pads.getLast());
        manager.delete(gift, handed ? player : giver);

        for (int index = 0; index < 2; index++) {
            pads.get(index).filterHandler().setStackInSlot(0, ItemStack.EMPTY);
            manager.leave(pads.get(index));
            manager.delete(networks.get(index), player);
        }
        helper.assertTrue(weight > LinkNetworkManager.MOST_LABELLED / 2 && weight < LinkNetworkManager.MOST_LABELLED * 1.01,
                "the labels of one player weigh " + weight + " of " + LinkNetworkManager.MOST_LABELLED + " in the save");
        helper.assertTrue(labelled, "the rig: the other player's network has a label");
        helper.assertTrue(!handed, "a network with labels was handed to a player whose labels weigh all they may");
        helper.assertTrue(first.contains("label 19") && !first.contains("label 0"), "the newest is one of them and the oldest is not: " + first);
        helper.assertValueEqual(second, List.of("last", "spare"), "the labels of the network whose pad got too heavy for its own");
        helper.assertTrue(light < 100_000, "the label took " + light + " bytes there is no room for");
        helper.assertTrue(heard.contains("gui.actualgenerators.link.labels_full"), "nobody was told that the label has no room, they heard " + heard);
        helper.assertTrue(worn.isEmpty() && still.size() == heavy.size(),
                "the pad wears '" + worn + "' and has " + still.size() + " entries: its label would put the old settings back");
        helper.succeed();
    }

    private static void fillWith(FilterContents list, PadFace pad) {
        for (int slot = 0; slot < 3; slot++) {
            ItemStack filter = ModItems.FILTER.toStack();
            FilterItem.setContents(filter, list);
            pad.filterHandler().setStackInSlot(slot, filter);
        }
    }

    /** One click on a labelled pad reads the label's Filters once, however many pads wear it: all of them hold the same one. */
    @GameTest(template = PLATFORM)
    public static void aLabelsFilterIsReadOnceForAllItsPads(GameTestHelper helper) {
        List<PadFace> pads = labelled(helper);
        ItemStack filter = ModItems.FILTER.toStack();
        FilterItem.setContents(filter, FilterContents.EMPTY.add(FilterContents.Entry.ofItem(new ItemStack(Items.PAPER))));
        pads.getFirst().filterHandler().setStackInSlot(0, filter);
        manager(helper).publish(pads.getFirst(), null);
        FilterContents one = FilterItem.contents(pads.get(1).filterHandler().getStackInSlot(0));
        FilterContents other = FilterItem.contents(pads.get(2).filterHandler().getStackInSlot(0));
        helper.assertTrue(!one.isBlank() && !other.isBlank(), "the rig: the label's Filter went out to both");
        helper.assertTrue(one == other, "the label's Filter was read anew for every pad wearing it");
        helper.succeed();
    }

    /** Twenty clicks in one tick go out to the label's pads in the next, and not twenty times over: the game tells a window of changes after every click. */
    @GameTest(template = PLATFORM)
    public static void aStormOfClicksGoesOutOnce(GameTestHelper helper) {
        List<PadFace> pads = labelled(helper);
        ServerPlayer player = testPlayer(helper, "ag-storm");
        LogicPadBlockEntity block = (LogicPadBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(new BlockPos(0, 2, 2)));
        LogicPadMenu window = new LogicPadMenu(1, player.getInventory(), block, Direction.NORTH);
        player.containerMenu = window;
        int[] own = new int[1];
        // A pad just laid takes its label's settings once more in its first tick.
        helper.startSequence()
                .thenIdle(5)
                .thenExecute(() -> {
                    for (int click = 0; click < 20; click++) {
                        window.clickMenuButton(player, LogicPadMenu.nudgeButton(LogicPadMenu.FIELD_PRIORITY, 0, true));
                        window.broadcastChanges();
                    }
                    own[0] = pads.getFirst().link(0, TransferKind.ITEM).priority();
                    int before = pads.getLast().link(0, TransferKind.ITEM).priority();
                    helper.assertTrue(own[0] > 0 && before < own[0], "every one of twenty clicks went out at once: " + before + " of " + own[0]);
                })
                .thenExecuteAfter(1, () -> {
                    window.broadcastChanges();
                    int after = pads.getLast().link(0, TransferKind.ITEM).priority();
                    player.containerMenu = player.inventoryMenu;
                    helper.assertValueEqual(after, own[0], "the priority of the other pad a tick later");
                })
                .thenSucceed();
    }

    /** What a window still owes is the old pad's: where data loaded into the block made another of it meanwhile, that one's settings go to nobody. */
    @GameTest(template = PLATFORM)
    public static void anOldWindowHandsOnNothingOfTheNewPad(GameTestHelper helper) {
        List<PadFace> pads = labelled(helper);
        BlockPos first = new BlockPos(0, 2, 2);
        ServerPlayer player = testPlayer(helper, "ag-old-window");
        helper.startSequence()
                .thenIdle(5)
                .thenExecute(() -> {
                    LogicPadBlockEntity block = (LogicPadBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(first));
                    LogicPadMenu window = new LogicPadMenu(1, player.getInventory(), block, Direction.NORTH);
                    player.containerMenu = window;
                    while (Costly.allows(player)) {
                    }
                    window.clickMenuButton(player, LogicPadMenu.nudgeButton(LogicPadMenu.FIELD_PRIORITY, 0, true));
                    helper.assertTrue(pads.getFirst().link(0, TransferKind.ITEM).priority() > 0, "the rig: the press changed the pad");
                    int others = pads.getLast().link(0, TransferKind.ITEM).priority();
                    HolderLookup.Provider registries = helper.getLevel().registryAccess();
                    block.loadWithComponents(block.saveWithoutMetadata(registries), registries);
                    PadFace anew = face(helper, first);
                    helper.assertTrue(anew != pads.getFirst() && anew.label().equals("storm") && pads.getLast().networkId().equals(anew.networkId()),
                            "the rig: another pad stands there, of the same label and network");
                    anew.link(0, TransferKind.ITEM).setPriority(-7);
                    window.removed(player);
                    player.containerMenu = player.inventoryMenu;
                    helper.assertValueEqual(pads.getLast().link(0, TransferKind.ITEM).priority(), others,
                            "the priority of the label's other pad after the window of the pad there was is closed");
                })
                .thenSucceed();
    }

    /** A label given writes to every pad wearing it, so a tick answers as many as it does other presses that reach far, and no more. */
    @GameTest(template = PLATFORM)
    public static void aStormOfLabelsIsAnsweredNoFasterThanClicks(GameTestHelper helper) {
        List<PadFace> pads = labelled(helper);
        ServerPlayer player = testPlayer(helper, "ag-label-storm");
        LogicPadBlockEntity block = (LogicPadBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(new BlockPos(0, 2, 2)));
        LogicPadMenu window = new LogicPadMenu(1, player.getInventory(), block, Direction.NORTH);
        player.containerMenu = window;
        int answered = 0;
        for (int press = 0; press < 40; press++) {
            String before = pads.getFirst().label();
            window.setLabel(before.equals("one") ? "two" : "one", true);
            answered += pads.getFirst().label().equals(before) ? 0 : 1;
        }
        player.containerMenu = player.inventoryMenu;
        helper.assertValueEqual(answered, Costly.A_TICK, "labels given in one tick and answered");
        helper.succeed();
    }

    /** Three pads of one label, each with a blank Filter in the first slot; the first one stands at (0, 2, 2). */
    private static List<PadFace> labelled(GameTestHelper helper) {
        List<BlockPos> at = List.of(new BlockPos(0, 2, 2), new BlockPos(2, 2, 2), new BlockPos(4, 2, 2));
        at.forEach(pos -> barrel(helper, pos.north()));
        linkAll(helper, at.toArray(BlockPos[]::new));
        List<PadFace> pads = new ArrayList<>();
        for (BlockPos pos : at) {
            PadFace pad = face(helper, pos);
            pad.filterHandler().setStackInSlot(0, ModItems.FILTER.toStack());
            pad.setLabel("storm");
            pads.add(pad);
        }
        manager(helper).publish(pads.getFirst(), null);
        return pads;
    }

    /**
     * Data loaded into a standing block of pads makes each of them anew: the window that was open on one
     * closes, for its slots are the old pad's and would give what is in them a second time.
     */
    @GameTest(template = PLATFORM)
    public static void aWindowClosesOverAPadThatWasMadeAnew(GameTestHelper helper) {
        BlockPos at = new BlockPos(1, 2, 1);
        barrel(helper, at);
        linkAll(helper, at.south());
        ServerPlayer player = testPlayer(helper, "ag-anew");
        player.setPos(net.minecraft.world.phys.Vec3.atCenterOf(helper.absolutePos(at.south(2))));
        LogicPadBlockEntity block = (LogicPadBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(at.south()));
        LogicPadMenu window = new LogicPadMenu(1, player.getInventory(), block, Direction.NORTH);
        helper.assertTrue(window.stillValid(player), "the rig: a window that stays open");
        HolderLookup.Provider registries = helper.getLevel().registryAccess();
        block.loadWithComponents(block.saveWithoutMetadata(registries), registries);
        helper.assertTrue(face(helper, at.south()) != null && !window.stillValid(player), "the window of the pad there was stays open over the new one");
        helper.succeed();
    }

    /**
     * A mod is taken out of the pack and its dimension with it: what stood there is off the network, or the
     * network says for ever that it has a pad nobody can reach, and can not be deleted.
     */
    @GameTest(template = PLATFORM)
    public static void aNetworkForgetsADimensionThatIsGone(GameTestHelper helper) {
        BlockPos at = new BlockPos(1, 2, 1);
        barrel(helper, at);
        linkAll(helper, at.south());
        PadFace here = face(helper, at.south());
        HolderLookup.Provider registries = helper.getLevel().registryAccess();
        CompoundTag saved = manager(helper).save(new CompoundTag(), registries);
        CompoundTag network = null;
        for (Tag each : saved.getList("Networks", Tag.TAG_COMPOUND)) {
            network = ((CompoundTag) each).getUUID("Id").equals(here.networkId()) ? (CompoundTag) each : network;
        }
        CompoundTag away = network.getList("Pads", Tag.TAG_COMPOUND).getCompound(0).copy();
        away.putString("Dim", "a_mod_that_left:its_world");
        network.getList("Pads", Tag.TAG_COMPOUND).add(away);
        CompoundTag injector = away.copy();
        injector.putInt("Range", 4);
        injector.putBoolean("Unbound", true);
        network.getList("Injectors", Tag.TAG_COMPOUND).add(injector);
        LinkNetworkManager back = LinkNetworkManager.load(saved, registries);
        helper.assertTrue(back.padCount(here.networkId()) == 2 && back.injectorCount(here.networkId()) == 2 && back.reach(here.networkId()).unbound(),
                "the rig: a pad and an injector here, and as many in a dimension that is gone");
        back.forgetVanished(helper.getLevel().getServer());
        helper.assertValueEqual(back.padCount(here.networkId()), 1, "pads the network says it has");
        helper.assertValueEqual(back.injectorCount(here.networkId()), 1, "injectors the network says it has");
        helper.assertTrue(!back.reach(here.networkId()).unbound(), "the card in the injector that is gone lends nothing any more");
        helper.succeed();
    }

    /** Nobody is asked before they are handed a network: one with all the empty ones they may have is given none, and whoever gives is told. */
    @GameTest(template = PLATFORM)
    public static void nobodyIsHandedMoreNetworksThanTheyMayHave(GameTestHelper helper) {
        ServerPlayer giver = testPlayer(helper, "ag-gives");
        ServerPlayer heir = testPlayer(helper, "ag-is-given");
        giver.setPos(net.minecraft.world.phys.Vec3.atCenterOf(helper.absolutePos(new BlockPos(2, 2, 2))));
        BlockPos at = new BlockPos(1, 2, 1);
        barrel(helper, at);
        LogicPadTests.pad(helper, at.south(), Direction.NORTH);
        PadFace pad = face(helper, at.south());
        LinkNetworkManager manager = manager(helper);
        List<UUID> theirs = new ArrayList<>();
        for (int count = 0; count < LinkNetworkManager.MOST_EMPTY_NETWORKS; count++) {
            theirs.add(manager.create("Theirs " + count, helper.getLevel().dimension(), heir));
        }
        UUID given = manager.create("Given", helper.getLevel().dimension(), giver);
        manager.join(pad, given, giver);
        manager.invite(given, giver, heir.getUUID(), "ag-is-given");
        List<WindowAnswer> said = new ArrayList<>();
        List<Boolean> handed = new ArrayList<>();
        for (int round = 0; round < 2; round++) {
            NetworkPickerMenu.open(giver, helper.getLevel(), new LinkedPlace(helper.absolutePos(at.south()), Direction.NORTH));
            NetworkPickerMenu picker = LogicPadTests.picker(helper, giver);
            picker.clickMenuButton(giver, picker.pressOf(NetworkPickerMenu.BUTTON_TRANSFER_BASE));
            said.add(picker.answer());
            handed.add(manager.isOwner(given, heir));
            manager.delete(theirs.removeLast(), heir);
        }
        manager.leave(pad);
        manager.delete(given, manager.isOwner(given, heir) ? heir : giver);
        theirs.forEach(id -> manager.delete(id, heir));
        helper.assertValueEqual(handed, List.of(false, true), "whether it was handed over to a player with " + LinkNetworkManager.MOST_EMPTY_NETWORKS + " empty ones, and with one less");
        helper.assertValueEqual(said, List.of(WindowAnswer.HEIR_FULL, WindowAnswer.NONE), "what the window says to it");
        helper.succeed();
    }

    /** An invited name that is nobody's is answered, and the window had said nothing. The test server looks no name up. */
    @GameTest(template = PLATFORM, timeoutTicks = 400)
    public static void whoInvitesANameThatIsNobodysIsToldSo(GameTestHelper helper) {
        ServerPlayer owner = testPlayer(helper, "ag-invites");
        owner.setPos(net.minecraft.world.phys.Vec3.atCenterOf(helper.absolutePos(new BlockPos(2, 2, 2))));
        BlockPos at = new BlockPos(1, 2, 1);
        barrel(helper, at);
        LogicPadTests.pad(helper, at.south(), Direction.NORTH);
        PadFace pad = face(helper, at.south());
        LinkNetworkManager manager = manager(helper);
        UUID mine = manager.create("Mine", helper.getLevel().dimension(), owner);
        manager.join(pad, mine, owner);
        NetworkPickerMenu.open(owner, helper.getLevel(), new LinkedPlace(helper.absolutePos(at.south()), Direction.NORTH));
        NetworkPickerMenu picker = LogicPadTests.picker(helper, owner);
        picker.invite(owner, " ");
        WindowAnswer toNothing = picker.answer();
        picker.invite(owner, "nobody_at_all");
        WindowAnswer[] toNobody = {picker.answer()};
        // Among the pack's mods the server has a list of names, and asks it on another thread.
        helper.startSequence()
                .thenExecuteFor(100, () -> toNobody[0] = toNobody[0] == WindowAnswer.NONE ? picker.answer() : toNobody[0])
                .thenExecute(() -> {
                    manager.leave(pad);
                    manager.delete(mine, owner);
                    helper.assertValueEqual(toNothing, WindowAnswer.NONE, "what the window says to an empty name");
                    helper.assertValueEqual(toNobody[0], WindowAnswer.NO_SUCH_PLAYER, "what the window says to a name that is nobody's");
                })
                .thenSucceed();
    }

    /** Who types the next names while the first is still looked up hears of all. */
    @GameTest(template = PLATFORM, timeoutTicks = 400)
    public static void namesInvitedAtOnceAreAllAnswered(GameTestHelper helper) {
        ServerPlayer owner = testPlayer(helper, "ag-invites-two");
        LinkNetworkManager manager = manager(helper);
        UUID mine = manager.create("Mine", helper.getLevel().dimension(), owner);
        List<String> answered = new ArrayList<>();
        for (String name : List.of("nobody_at_all", "nobody_either", "nor_is_this")) {
            manager.invite(mine, owner, name, letIn -> answered.add(name + " " + letIn));
        }
        helper.startSequence()
                .thenIdle(100)
                .thenExecute(() -> {
                    manager.delete(mine, owner);
                    helper.assertValueEqual(answered, List.of("nobody_at_all false", "nobody_either false", "nor_is_this false"), "the names that were answered");
                })
                .thenSucceed();
    }

    /** An owner invites until the network takes nobody more, and is told so; one removed, and it goes on. */
    @GameTest(template = PLATFORM)
    public static void nobodyFillsTheSaveWithInvitedPlayers(GameTestHelper helper) {
        ServerPlayer owner = testPlayer(helper, "ag-many-guests");
        BlockPos at = new BlockPos(1, 2, 1);
        barrel(helper, at);
        PadFace pad = face(helper, at.south());
        LinkNetworkManager manager = manager(helper);
        UUID mine = manager.create("Mine", helper.getLevel().dimension(), owner);
        manager.join(pad, mine, owner);
        owner.setPos(net.minecraft.world.phys.Vec3.atCenterOf(helper.absolutePos(new BlockPos(2, 2, 2))));
        NetworkPickerMenu.open(owner, helper.getLevel(), new LinkedPlace(helper.absolutePos(at.south()), Direction.NORTH));
        NetworkPickerMenu picker = LogicPadTests.picker(helper, owner);
        UUID first = UUID.randomUUID();
        int let = manager.invite(mine, owner, first, "guest") ? 1 : 0;
        for (int count = 1; count < LinkNetworkManager.MOST_INVITED + 5; count++) {
            let += manager.invite(mine, owner, UUID.randomUUID(), "guest" + count) ? 1 : 0;
        }
        boolean again = manager.invite(mine, owner, first, "renamed");
        picker.invite(owner, "one_more");
        WindowAnswer said = picker.answer();
        boolean removed = manager.removeMember(mine, owner, first);
        boolean after = manager.invite(mine, owner, UUID.randomUUID(), "with room again");
        manager.leave(pad);
        manager.delete(mine, owner);
        helper.assertValueEqual(let, LinkNetworkManager.MOST_INVITED, "the players a network took");
        helper.assertValueEqual(said, WindowAnswer.PLAYERS_FULL, "what the window says to one more");
        helper.assertTrue(again, "somebody who is invited already may be invited again");
        helper.assertTrue(removed && after, "with one removed the next is let in");
        helper.succeed();
    }

    /** A player makes networks until there are too many with nothing on them, and is told so; one deleted, and it goes on. */
    @GameTest(template = PLATFORM)
    public static void nobodyFillsTheSaveWithEmptyNetworks(GameTestHelper helper) {
        ServerPlayer player = testPlayer(helper, "ag-many");
        player.setPos(net.minecraft.world.phys.Vec3.atCenterOf(helper.absolutePos(new BlockPos(2, 2, 2))));
        BlockPos at = new BlockPos(1, 2, 1);
        barrel(helper, at);
        LinkNetworkManager manager = manager(helper);
        List<UUID> made = new ArrayList<>();
        for (int count = 0; count < LinkNetworkManager.MOST_EMPTY_NETWORKS; count++) {
            helper.assertTrue(!manager.hasTooManyEmpty(player.getUUID()), "with " + count + " empty networks there is room for one more");
            made.add(manager.create("Empty " + count, helper.getLevel().dimension(), player));
        }
        NetworkPickerMenu.open(player, helper.getLevel(), new LinkedPlace(helper.absolutePos(at.south()), Direction.NORTH));
        NetworkPickerMenu picker = LogicPadTests.picker(helper, player);
        picker.create(player, "One too many");
        PadFace pad = face(helper, at.south());
        boolean refused = !pad.isLinked();
        WindowAnswer said = picker.answer();
        manager.delete(made.removeFirst(), player);
        picker.create(player, "With room again");
        boolean made2 = pad.isLinked();
        manager.delete(pad.networkId(), player);
        made.forEach(id -> manager.delete(id, player));
        helper.assertTrue(refused, "a network over the " + LinkNetworkManager.MOST_EMPTY_NETWORKS + " empty ones was made");
        helper.assertValueEqual(said, WindowAnswer.TOO_MANY_EMPTY, "what the window says to it");
        helper.assertTrue(made2, "with one deleted the next is made");
        helper.succeed();
    }

    /** Somebody taken off a network takes their pads with them, and a pad that stays is told once and not once for each. */
    @GameTest(template = ARENA)
    public static void aPadThatStaysIsToldOnceWhenManyLeave(GameTestHelper helper) {
        ServerPlayer owner = testPlayer(helper, "ag-owner");
        ServerPlayer guest = testPlayer(helper, "ag-guest");
        LinkNetworkManager manager = manager(helper);
        UUID mine = manager.create("Shared", helper.getLevel().dimension(), owner);
        helper.assertTrue(manager.invite(mine, owner, guest.getUUID(), "ag-guest"), "the guest is invited");
        BlockPos stays = new BlockPos(1, 2, 1);
        barrel(helper, stays);
        PadFace mineToo = face(helper, stays.south());
        mineToo.setPlacer(owner.getUUID());
        manager.join(mineToo, mine);
        List<PadFace> guests = new ArrayList<>();
        for (int count = 0; count < 12; count++) {
            BlockPos at = new BlockPos(1 + count % 4 * 2, 2 + count / 4 * 2, 5);
            barrel(helper, at);
            PadFace pad = face(helper, at.south());
            pad.setPlacer(guest.getUUID());
            manager.join(pad, mine);
            guests.add(pad);
        }
        int before = mineToo.host().syncs();
        helper.assertTrue(manager.removeMember(mine, owner, guest.getUUID()), "the owner takes the guest off");
        int told = mineToo.host().syncs() - before;
        helper.assertTrue(guests.stream().noneMatch(PadFace::isLinked), "the guest's pads are off the network");
        helper.assertTrue(mineToo.isLinked(), "the owner's pad is still on it");
        helper.assertTrue(told <= 1, "the pad that stays was told " + told + " times while 12 left");
        manager.delete(mine, owner);
        helper.succeed();
    }

    /** A redstone clock beside a pad that minds no redstone leaves the network's lists alone. */
    @GameTest(template = PLATFORM)
    public static void aClockBesideAPadThatMindsNoneSortsNothingAgain(GameTestHelper helper) {
        BlockPos from = new BlockPos(1, 2, 1);
        BlockPos to = new BlockPos(3, 2, 1);
        barrel(helper, from);
        barrel(helper, to);
        linkAll(helper, from.south(), to.south());
        PadFace sender = face(helper, from.south());
        PadFace receiver = face(helper, to.south());
        LinkNetworkManager manager = manager(helper);
        sender.link(ITEMS, TransferKind.ITEM).setRole(false, true);
        sender.link(ITEMS, TransferKind.ITEM).setRedstoneMode(PadAction.OUT, RedstoneMode.ALWAYS);
        receiver.link(ITEMS, TransferKind.ITEM).setRole(true, false);
        List<PadFace> sorted = manager.receiversFor(sender, ITEMS, TransferKind.ITEM, true);
        helper.assertTrue(sorted.contains(receiver), "the rig: the sender reaches the receiver");
        helper.setBlock(to.south().south(), Blocks.REDSTONE_BLOCK);
        helper.assertTrue(receiver.isPowered(), "the rig: the pad is powered");
        helper.assertTrue(manager.receiversFor(sender, ITEMS, TransferKind.ITEM, true) == sorted,
                "the receivers were sorted again for a signal nobody minds");
        receiver.link(ITEMS, TransferKind.ITEM).setRedstoneMode(PadAction.IN, RedstoneMode.WITHOUT_SIGNAL);
        helper.assertTrue(!manager.receiversFor(sender, ITEMS, TransferKind.ITEM, true).contains(receiver),
                "a pad that runs without a signal takes nothing while it has one");
        helper.setBlock(to.south().south(), Blocks.AIR);
        helper.assertTrue(manager.receiversFor(sender, ITEMS, TransferKind.ITEM, true).contains(receiver),
                "and takes again the moment the signal stops");
        helper.succeed();
    }

    /** A linked injector's window is its network's, and so is what a Config Card pastes on it. */
    @GameTest(template = PLATFORM)
    public static void aCardSetsNoInjectorOfSomebodyElsesNetwork(GameTestHelper helper) {
        BlockPos at = new BlockPos(2, 2, 2);
        ServerPlayer owner = testPlayer(helper, "card-owner");
        ServerPlayer stranger = testPlayer(helper, "card-stranger");
        helper.setBlock(at, ModBlocks.ENERGY_INJECTOR.get());
        if (!(helper.getBlockEntity(at) instanceof EnergyInjectorBlockEntity injector)) {
            throw new GameTestAssertException("the rig: no injector");
        }
        manager(helper).joinInjector(injector, manager(helper).create("Mine", helper.getLevel().dimension(), owner));
        IoMode was = injector.sideConfig().get(TransferKind.ENERGY, RelativeSide.TOP);
        IoMode other = was == IoMode.DISABLED ? IoMode.INPUT : IoMode.DISABLED;
        injector.sideConfig().set(TransferKind.ENERGY, RelativeSide.TOP, other);
        List<Integer> sides = injector.sideConfig().toOrdinals();
        injector.sideConfig().set(TransferKind.ENERGY, RelativeSide.TOP, was);
        ItemStack card = new ItemStack(ModItems.CONFIG_CARD.get());
        card.set(ModDataComponents.MACHINE_CONFIG.get(), new MachineConfigSnapshot(sides, 0, List.of()));
        stranger.setItemInHand(InteractionHand.MAIN_HAND, card.copy());
        LogicPadTests.rightClick(helper, stranger, at, false);
        helper.assertValueEqual(injector.sideConfig().get(TransferKind.ENERGY, RelativeSide.TOP), was, "the injector's top side after a stranger's card");
        owner.setItemInHand(InteractionHand.MAIN_HAND, card.copy());
        LogicPadTests.rightClick(helper, owner, at, false);
        MachineCardTests.setUpThisOne(helper, owner);
        helper.assertValueEqual(injector.sideConfig().get(TransferKind.ENERGY, RelativeSide.TOP), other, "the same after its owner's card");
        helper.succeed();
    }

    /** What a full bank pays for of a fluid, against the same sum with no limit to its numbers. */
    @GameTest(template = PLATFORM)
    public static void aFullBankPaysForAFluidLikeAnyOther(GameTestHelper helper) {
        long[] banks = {0, 1, 999, 1_000, 123_456_789, Long.MAX_VALUE / 1000 - 1, Long.MAX_VALUE / 1000 + 1, Long.MAX_VALUE / 3, Long.MAX_VALUE};
        for (long bank : banks) {
            for (long price : new long[]{1, 3, 10, 999, 1_000_000}) {
                BigInteger exact = BigInteger.valueOf(bank).multiply(BigInteger.valueOf(1000)).divide(BigInteger.valueOf(price));
                long paid = LinkNetworkManager.PowerBank.thousandths(bank, price);
                boolean over = exact.compareTo(BigInteger.valueOf(Long.MAX_VALUE - 2_000)) >= 0;
                helper.assertTrue(over ? paid == Long.MAX_VALUE : exact.equals(BigInteger.valueOf(paid)),
                        "a bank of " + bank + " at " + price + " a bucket pays for " + paid + " mB, and it is " + exact);
            }
        }
        helper.succeed();
    }

    /**
     * A double chest may lie over the edge of a chunk. When somebody walks away just far enough, the chunk of one half is
     * saved and gone and that of the other is still in memory; when they come back, the half that went is another one, read
     * from the disk. Whatever kept the chest's inventory from before would move things into and out of the half that is
     * no more: gone with it, or there twice.
     */
    @GameTest(template = EMPTY, timeoutTicks = 2400)
    public static void aChestOverTheEdgeOfAChunkIsTheOneInTheWorld(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        HeldChunks chunk = new HeldChunks(helper, -71_500, -71_200);
        BlockPos near = chunk.at(15, 100, 4);
        BlockPos over = chunk.at(16, 100, 4);
        PadFace[] pad = new PadFace[1];
        BlockEntity[] gone = new BlockEntity[1];
        // As every machine and hatch of ours keeps what is beside it.
        List<BlockCapabilityCache<IItemHandler, Direction>> kept = new ArrayList<>();
        chunk.hold(HeldChunks.TICKED);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(chunk.isThere() && chunk.isNextThere(), "both chunks are there"))
                .thenExecute(() -> {
                    BlockState chest = Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.SOUTH);
                    level.setBlock(near, chest.setValue(ChestBlock.TYPE, ChestType.RIGHT), Block.UPDATE_ALL);
                    level.setBlock(over, chest.setValue(ChestBlock.TYPE, ChestType.LEFT), Block.UPDATE_ALL);
                    helper.assertValueEqual(ChestBlock.getConnectedDirection(level.getBlockState(near)), Direction.EAST, "the rig: where the other half is");
                    pad[0] = laidPad(level, near.south());
                    kept.add(BlockCapabilityCache.create(Capabilities.ItemHandler.BLOCK, level, near, Direction.NORTH));
                    gone[0] = level.getBlockEntity(over);
                    ((Container) gone[0]).setItem(0, new ItemStack(Items.FLINT, 10));
                    helper.assertValueEqual(count(pad[0].targetItems(), Items.FLINT), 10, "the rig: flint a pad sees in the other half");
                    helper.assertValueEqual(count(kept.getFirst().getCapability(), Items.FLINT), 10, "the rig: flint a machine sees in the other half");
                    chunk.hold(HeldChunks.NONE_BESIDE_IT);
                })
                .thenWaitUntil(() -> helper.assertTrue(gone[0].isRemoved(), "the chunk of the other half is gone"))
                .thenExecute(() -> {
                    helper.assertTrue(!((BlockEntity) pad[0].host()).isRemoved(), "the rig: the pad's own chunk is still in memory");
                    chunk.hold(HeldChunks.TICKED);
                })
                .thenWaitUntil(() -> helper.assertTrue(chunk.isThere() && chunk.isNextThere(), "both chunks are back"))
                .thenExecute(() -> {
                    helper.assertTrue(!((BlockEntity) pad[0].host()).isRemoved(), "the rig: the pad is the one from before");
                    Container back = (Container) level.getBlockEntity(over);
                    helper.assertTrue(back != gone[0], "the rig: the other half is another one");
                    helper.assertValueEqual(back.getItem(0).getCount(), 10, "flint in the half that came back");
                    back.setItem(0, new ItemStack(Items.FLINT, 7));
                    helper.assertValueEqual(count(pad[0].targetItems(), Items.FLINT), 7, "flint a pad sees in the half that came back");
                    helper.assertValueEqual(count(kept.getFirst().getCapability(), Items.FLINT), 7, "flint a machine sees in the half that came back");
                    chunk.letGo();
                })
                .thenSucceed();
    }

    private static int count(IItemHandler handler, Item item) {
        int all = 0;
        for (int slot = 0; handler != null && slot < handler.getSlots(); slot++) {
            all += handler.getStackInSlot(slot).is(item) ? handler.getStackInSlot(slot).getCount() : 0;
        }
        return all;
    }

    /**
     * What a player writes (a label, a channel's name, a network's, a filter's name) is cleaned once and is the same when
     * it is cleaned again: a load does that. A label of 25 signs was cut right behind a space and lost the space with the
     * next load, so the pad stood under another label than its network knew; and a network's name kept codes that scramble it
     * in everybody's list. A world from before is cleaned as it is read, its labels with its pads', and of two labels that
     * become one the settings of the one written that way are kept.
     */
    @GameTest(template = "empty")
    public static void whatIsWrittenIsTheSameAfterALoad(GameTestHelper helper) {
        LinkNetworkManager manager = LogicPadTests.manager(helper);
        Map<String, UnaryOperator<String>> places = new LinkedHashMap<>();
        places.put("a label", LinkNetworkManager::cleanLabel);
        places.put("a channel's name", ChannelSettings::cleanName);
        places.put("a filter's name", text -> NamePattern.of(text).text());
        places.put("a network's name", text -> manager.networkName(manager.create(text, helper.getLevel().dimension())));
        List<String> wrong = new ArrayList<>();
        places.forEach((place, cleaned) -> {
            String longest = cleaned.apply("a".repeat(200));
            List<String> texts = List.of("ores", "  ores  ", longest.substring(1) + " b", longest.substring(1) + "\ud83d\ude00",
                    "\u00a7kores", "\u00a7\u00a7kkores", "ores\u0000\n\u007f", "ores\u0085\u009bx", "\u00a7", " \u00a7k x");
            for (String text : texts) {
                String once = cleaned.apply(text);
                String shown = place + " of \"" + text.replaceAll("[^ -~]", "?") + "\"";
                if (once.length() > longest.length()) {
                    wrong.add(shown + " is too long");
                }
                if (!once.isEmpty() && !cleaned.apply(once).equals(once)) {
                    wrong.add(shown + " is another after a load");
                }
                if (once.chars().anyMatch(sign -> sign == 0xa7 || Character.isISOControl(sign))) {
                    wrong.add(shown + " keeps a code");
                }
                if (!once.isEmpty() && Character.isHighSurrogate(once.charAt(once.length() - 1))) {
                    wrong.add(shown + " ends in half a sign");
                }
            }
        });
        ServerPlayer player = testPlayer(helper, "ag-names");
        UUID mine = manager.create("Mine", helper.getLevel().dimension(), player);
        if (manager.rename(mine, player, "\u00a7k") || !manager.networkName(mine).equals("Mine")) {
            wrong.add("a code and nothing else calls a network " + manager.networkName(mine));
        }
        CompoundTag old = new CompoundTag();
        old.putUUID("Id", UUID.randomUUID());
        old.putString("Name", "\u00a7kores");
        CompoundTag labels = new CompoundTag();
        for (String label : List.of("iron ", "iron", "gold ", "\u00a7a", " zinc", "zinc ")) {
            CompoundTag settings = new CompoundTag();
            settings.putString("Was", label);
            labels.put(label, settings);
        }
        old.put("Labels", labels);
        ListTag networks = new ListTag();
        networks.add(old);
        CompoundTag world = new CompoundTag();
        world.put("Networks", networks);
        HolderLookup.Provider registries = helper.getLevel().registryAccess();
        CompoundTag back = LinkNetworkManager.load(world, registries).save(new CompoundTag(), registries).getList("Networks", Tag.TAG_COMPOUND).getCompound(0);
        if (!back.getString("Name").equals("ores")) {
            wrong.add("an old network's name is read as it was");
        }
        List<String> kept = back.getCompound("Labels").getAllKeys().stream().sorted().toList();
        if (!kept.equals(List.of("gold", "iron", "zinc"))) {
            wrong.add("an old network's labels are " + kept);
        }
        if (!back.getCompound("Labels").getCompound("iron").getString("Was").equals("iron")) {
            wrong.add("the label written clean lost its settings");
        }
        helper.assertTrue(wrong.isEmpty(), wrong.size() + " wrong: " + String.join(", ", wrong));
        helper.succeed();
    }

    /**
     * Many pads go in one tick, blown up or cleared by a command: each that went had every other one looked up and told of the new
     * middle, a stall of a second and more with a thousand. The tellings of a tick are counted now, and the last one comes later.
     */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void manyPadsThatGoInOneTickAreToldOfOnce(GameTestHelper helper) {
        ServerPlayer owner = testPlayer(helper, "ag-owner");
        LinkNetworkManager manager = manager(helper);
        UUID network = manager.create("Many", helper.getLevel().dimension(), owner);
        List<BlockPos> pads = new ArrayList<>();
        int[] before = new int[1];
        helper.startSequence()
                .thenExecute(() -> {
                    for (int count = 0; count < 80; count++) {
                        BlockPos at = new BlockPos(count % 10, 2 + count / 10 % 4, count < 40 ? 1 : 5);
                        barrel(helper, at);
                        manager.join(face(helper, at.south()), network, owner);
                        pads.add(at.south());
                    }
                })
                .thenIdle(LinkNetworkManager.SETTLE_TICKS + 2)
                .thenExecute(() -> {
                    before[0] = face(helper, pads.getFirst()).host().syncs();
                    pads.subList(40, 80).forEach(at -> helper.setBlock(at, Blocks.AIR));
                    int told = face(helper, pads.getFirst()).host().syncs() - before[0];
                    helper.assertTrue(told <= LinkNetworkManager.TOLD_A_TICK / 40 + 2, "a pad that stays was told " + told + " times while 40 of 80 went in one tick");
                })
                .thenIdle(LinkNetworkManager.SETTLE_TICKS + 2)
                .thenExecute(() -> {
                    Vec3 middle = Vec3.ZERO;
                    for (BlockPos at : pads.subList(0, 40)) {
                        middle = middle.add(Vec3.atCenterOf(helper.absolutePos(at)).scale(1.0 / 40));
                    }
                    Vec3 known = face(helper, pads.getFirst()).networkCenter();
                    helper.assertTrue(known.distanceTo(middle) < 0.01, "a pad takes " + known + " for the middle of the forty left, which is " + middle);
                    manager.delete(network, owner);
                })
                .thenSucceed();
    }
}
