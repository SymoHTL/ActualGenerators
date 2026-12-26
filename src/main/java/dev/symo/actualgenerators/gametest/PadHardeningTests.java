package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.logistics.EnergyInjectorBlockEntity;
import dev.symo.actualgenerators.logistics.LinkNetworkManager;
import dev.symo.actualgenerators.logistics.LogicPadBlock;
import dev.symo.actualgenerators.logistics.LogicPadBlockEntity;
import dev.symo.actualgenerators.logistics.PadAction;
import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.machine.MachineConfigSnapshot;
import dev.symo.actualgenerators.machine.RedstoneMode;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.menu.NetworkPickerMenu;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModDataComponents;
import dev.symo.actualgenerators.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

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
    private static final TicketType<ChunkPos> HELD =
            TicketType.create("actualgenerators_gametest", Comparator.comparingLong(ChunkPos::toLong));

    private PadHardeningTests() {
    }

    // ------------------------------------------------------------------ chunks

    /**
     * A chunk nobody is near any more stays in memory for a while and is neither saved with the others
     * nor there for the game: a network moves nothing in it, or a crash would find the items in two
     * places or in none. When somebody comes back it goes on, and knows what it was told meanwhile.
     */
    @GameTest(template = EMPTY, timeoutTicks = 1200)
    public static void aChunkThatOnlyStaysInMemoryIsNotWorkedIn(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerChunkCache chunks = level.getChunkSource();
        ServerPlayer owner = testPlayer(helper);
        LinkNetworkManager manager = manager(helper);
        ChunkPos chunk = new ChunkPos(-70_000, -70_000);
        BlockPos source = chunk.getBlockAt(4, 100, 4);
        BlockPos target = chunk.getBlockAt(10, 100, 4);
        Container[] barrels = new Container[2];
        PadFace[] pads = new PadFace[2];
        UUID[] network = new UUID[1];
        int[] before = new int[1];
        chunks.addRegionTicket(HELD, chunk, 2, chunk);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(isThere(level, chunk), "the chunk is there"))
                .thenExecute(() -> {
                    network[0] = manager.create("Far away", level.dimension(), owner);
                    barrels[0] = far(level, source);
                    barrels[1] = far(level, target);
                    for (int index = 0; index < 2; index++) {
                        pads[index] = farPad(level, index == 0 ? source : target);
                        manager.join(pads[index], network[0]);
                    }
                    manager.setChannelKind(network[0], ITEMS, TransferKind.ITEM, true);
                    pads[0].link(ITEMS, TransferKind.ITEM).setRole(false, true);
                    pads[0].link(ITEMS, TransferKind.ITEM).setRedstoneMode(PadAction.OUT, RedstoneMode.ALWAYS);
                    pads[1].link(ITEMS, TransferKind.ITEM).setRole(true, false);
                    BlockPos at = chunk.getBlockAt(7, 100, 8);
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
                    chunks.addRegionTicket(HELD, chunk, -2, chunk);
                    chunks.removeRegionTicket(HELD, chunk, 2, chunk);
                })
                .thenWaitUntil(() -> helper.assertTrue(!isThere(level, chunk), "the chunk is only in memory"))
                .thenExecute(() -> {
                    before[0] = iron(barrels[1]);
                    helper.assertTrue(before[0] < 128, "the rig: something is left to send, " + before[0] + " went");
                    manager.rename(network[0], owner, "Still far away");
                })
                .thenIdle(60)
                .thenExecute(() -> {
                    helper.assertValueEqual(iron(barrels[1]), before[0], "iron in the far barrel after 60 ticks with nobody near");
                    chunks.addRegionTicket(HELD, chunk, 2, chunk);
                    chunks.removeRegionTicket(HELD, chunk, -2, chunk);
                })
                .thenWaitUntil(() -> helper.assertTrue(iron(barrels[1]) > before[0], "the network goes on when the chunk is back"))
                .thenExecute(() -> {
                    helper.assertValueEqual(pads[0].networkName(), "Still far away", "the name the pad says after it is back");
                    helper.assertValueEqual(iron(barrels[0]) + iron(barrels[1]), 128, "iron in both barrels");
                    manager.delete(network[0], owner);
                    chunks.removeRegionTicket(HELD, chunk, 2, chunk);
                })
                .thenSucceed();
    }

    private static boolean isThere(ServerLevel level, ChunkPos chunk) {
        return level.getChunkSource().getChunkNow(chunk.x, chunk.z) != null;
    }

    private static Container far(ServerLevel level, BlockPos at) {
        level.setBlock(at, Blocks.BARREL.defaultBlockState(), Block.UPDATE_ALL);
        if (level.getBlockEntity(at) instanceof Container barrel) {
            return barrel;
        }
        throw new GameTestAssertException("the rig: no barrel far away");
    }

    private static PadFace farPad(ServerLevel level, BlockPos barrel) {
        level.setBlock(barrel.south(), ModBlocks.LOGIC_PAD.get().defaultBlockState()
                .setValue(LogicPadBlock.FACE_PROPERTIES.get(Direction.NORTH), true), Block.UPDATE_ALL);
        if (level.getBlockEntity(barrel.south()) instanceof LogicPadBlockEntity pad) {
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
            helper.assertTrue(!manager.hasTooManyEmpty(player), "with " + count + " empty networks there is room for one more");
            made.add(manager.create("Empty " + count, helper.getLevel().dimension(), player));
        }
        NetworkPickerMenu.open(player, helper.getLevel(), helper.absolutePos(at.south()), Direction.NORTH, false);
        NetworkPickerMenu picker = LogicPadTests.picker(helper, player);
        picker.create(player, "One too many");
        PadFace pad = face(helper, at.south());
        boolean refused = !pad.isLinked();
        List<String> heard = LogicPadTests.heard(player);
        manager.delete(made.removeFirst(), player);
        picker.create(player, "With room again");
        boolean made2 = pad.isLinked();
        manager.delete(pad.networkId(), player);
        made.forEach(id -> manager.delete(id, player));
        helper.assertTrue(refused, "a network over the " + LinkNetworkManager.MOST_EMPTY_NETWORKS + " empty ones was made");
        helper.assertTrue(heard.contains("message.actualgenerators.network.too_many_empty"), "the player is told why: " + heard);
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
        manager.setChannelKind(sender.networkId(), ITEMS, TransferKind.ITEM, true);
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
        RedstoneMode was = injector.redstoneMode();
        RedstoneMode other = was == RedstoneMode.WITH_SIGNAL ? RedstoneMode.ALWAYS : RedstoneMode.WITH_SIGNAL;
        ItemStack card = new ItemStack(ModItems.CONFIG_CARD.get());
        card.set(ModDataComponents.MACHINE_CONFIG.get(), new MachineConfigSnapshot(injector.sideConfig().toOrdinals(), other.ordinal(), List.of()));
        stranger.setItemInHand(InteractionHand.MAIN_HAND, card.copy());
        LogicPadTests.rightClick(helper, stranger, at, false);
        helper.assertValueEqual(injector.redstoneMode(), was, "the injector's redstone setting after a stranger's card");
        owner.setItemInHand(InteractionHand.MAIN_HAND, card.copy());
        LogicPadTests.rightClick(helper, owner, at, false);
        helper.assertValueEqual(injector.redstoneMode(), other, "the same after its owner's card");
        helper.succeed();
    }
}
