package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.item.FilterItem;
import dev.symo.actualgenerators.logistics.Distribution;
import dev.symo.actualgenerators.logistics.EnergyInjectorBlockEntity;
import dev.symo.actualgenerators.logistics.FilterContents;
import dev.symo.actualgenerators.logistics.LinkNetworkManager;
import dev.symo.actualgenerators.logistics.LinkPortBlock;
import dev.symo.actualgenerators.logistics.LinkPortBlockEntity;
import dev.symo.actualgenerators.logistics.PortChannel;
import dev.symo.actualgenerators.logistics.PortFace;
import dev.symo.actualgenerators.machine.RedstoneMode;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

import static dev.symo.actualgenerators.gametest.LinkPortTests.ITEMS;
import static dev.symo.actualgenerators.gametest.LinkPortTests.NEAR;
import static dev.symo.actualgenerators.gametest.LinkPortTests.NEAR_PORT;
import static dev.symo.actualgenerators.gametest.LinkPortTests.SOURCE;
import static dev.symo.actualgenerators.gametest.LinkPortTests.SOURCE_PORT;
import static dev.symo.actualgenerators.gametest.LinkPortTests.barrel;
import static dev.symo.actualgenerators.gametest.LinkPortTests.carry;
import static dev.symo.actualgenerators.gametest.LinkPortTests.count;
import static dev.symo.actualgenerators.gametest.LinkPortTests.face;
import static dev.symo.actualgenerators.gametest.LinkPortTests.items;
import static dev.symo.actualgenerators.gametest.LinkPortTests.linkAll;
import static dev.symo.actualgenerators.gametest.LinkPortTests.manager;
import static dev.symo.actualgenerators.gametest.LinkPortTests.pad;

/**
 * What happens to a pad over the life of a world, which no test of a send ever sees: the block
 * it is on is broken, the port block is broken, the world is saved and loaded, its chunk goes
 * away and comes back, it stands in water. The rule for all of them is one: a pad, what it
 * holds and what it was told come through, or lie on the floor, and are never simply gone.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class PadLifecycleTests {
    private static final String PLATFORM = "platform";

    /** A port block in a gap, with a barrel on its north side and one on its south. */
    private static final BlockPos GAP = new BlockPos(2, 1, 2);
    private static final BlockPos NORTH_OF_GAP = GAP.north();
    private static final BlockPos SOUTH_OF_GAP = GAP.south();
    /** A second rig that does not touch the first. */
    private static final BlockPos OTHER = new BlockPos(3, 1, 1);
    private static final BlockPos OTHER_PORT = OTHER.south();

    private PadLifecycleTests() {
    }

    // ------------------------------------------------------------------ broken

    /**
     * Breaking a machine is the commonest thing a player does to a pad: the pad comes off with
     * it, and its filter and its upgrade come off with the pad.
     */
    @GameTest(template = PLATFORM)
    public static void breakingTheBlockAPadIsOnDropsThePadAndAllItHeld(GameTestHelper helper) {
        barrel(helper, SOURCE);
        fit(helper, face(helper, SOURCE_PORT));
        helper.getLevel().destroyBlock(helper.absolutePos(SOURCE), false);
        helper.runAfterDelay(2, () -> {
            helper.assertTrue(helper.getBlockState(SOURCE_PORT).isAir(), "the pad goes with its block");
            helper.assertValueEqual(onTheFloor(helper), "1 pad, 1 filter, 1 range upgrade", "what lies on the floor");
            helper.succeed();
        });
    }

    /**
     * One port block in a gap serves the machines on both sides. Breaking one of them takes that
     * pad off and leaves the other where it was, with what it held.
     */
    @GameTest(template = PLATFORM)
    public static void breakingOneOfTwoBlocksAPortBlockServesDropsThatPadAndKeepsTheOther(GameTestHelper helper) {
        inAGap(helper);
        helper.getLevel().destroyBlock(helper.absolutePos(NORTH_OF_GAP), false);
        helper.runAfterDelay(2, () -> {
            LinkPortBlockEntity port = portBlock(helper, GAP);
            helper.assertTrue(port.face(Direction.NORTH) == null, "the pad on the broken block is off");
            PortFace kept = port.face(Direction.SOUTH);
            helper.assertTrue(kept != null && LinkPortBlock.hasFace(helper.getBlockState(GAP), Direction.SOUTH),
                    "the pad on the other block stays");
            helper.assertTrue(!kept.filterHandler().getStackInSlot(PortFace.filterSlot(ITEMS, TransferKind.ITEM)).isEmpty(),
                    "with its filter still in it");
            helper.assertValueEqual(onTheFloor(helper), "1 pad, 1 filter, 1 range upgrade", "what lies on the floor");
            helper.succeed();
        });
    }

    /** A port block is as many pads as it has faces, and breaking it gives every one back. */
    @GameTest(template = PLATFORM)
    public static void breakingAPortBlockDropsAPadForEveryFace(GameTestHelper helper) {
        inAGap(helper);
        helper.getLevel().destroyBlock(helper.absolutePos(GAP), true);
        helper.runAfterDelay(2, () -> {
            helper.assertValueEqual(onTheFloor(helper), "2 pad, 2 filter, 1 range upgrade", "what lies on the floor");
            helper.succeed();
        });
    }

    // ------------------------------------------------------------------ saved

    /**
     * Everything a pad is told is in its save, and comes out of it: a field that is written and
     * not read, or read and not written, is a setting that is gone after the next restart.
     */
    @GameTest(template = PLATFORM)
    public static void aPadComesBackFromItsSaveAsItWas(GameTestHelper helper) {
        barrel(helper, SOURCE);
        barrel(helper, NEAR);
        linkAll(helper, SOURCE_PORT, NEAR_PORT);
        PortFace pad = face(helper, SOURCE_PORT);
        fit(helper, pad);
        pad.setPlacer(UUID.randomUUID());
        pad.setLocalKind(5, TransferKind.FLUID, true);
        PortChannel link = pad.link(5, TransferKind.FLUID);
        link.setRole(true, true);
        link.setPush(true);
        link.setPriority(-5);
        link.setKeep(3_000);
        link.setAmount(1_000);
        link.setDelay(40);
        link.setRedstoneMode(RedstoneMode.WITHOUT_SIGNAL);
        helper.assertTrue(link.priority() == -5 && link.keepAmount() > 0 && link.delayTicks() == 40,
                "the rig: the link took its numbers");

        HolderLookup.Provider registries = helper.getLevel().registryAccess();
        LinkPortBlockEntity original = portBlock(helper, SOURCE_PORT);
        CompoundTag saved = original.saveWithoutMetadata(registries);
        LinkPortBlockEntity copy = new LinkPortBlockEntity(helper.absolutePos(SOURCE_PORT), helper.getBlockState(SOURCE_PORT));
        copy.loadWithComponents(saved, registries);

        PortFace back = copy.face(Direction.NORTH);
        helper.assertTrue(back != null, "the pad is there again");
        PortChannel again = back.link(5, TransferKind.FLUID);
        helper.assertTrue(again.insertEnabled() && again.extractEnabled() && again.pushEnabled(), "IN, EX and PU");
        helper.assertValueEqual(again.priority(), -5, "priority");
        helper.assertValueEqual(again.keepAmount(), link.keepAmount(), "keep");
        helper.assertValueEqual(again.amount(), link.amount(), "amount");
        helper.assertValueEqual(again.delayTicks(), 40, "delay");
        helper.assertValueEqual(again.redstoneMode(), RedstoneMode.WITHOUT_SIGNAL, "redstone mode");
        helper.assertValueEqual(back.networkId(), pad.networkId(), "its network");
        helper.assertValueEqual(back.placer(), pad.placer(), "who placed it");
        helper.assertValueEqual(back.range(), pad.range(), "its reach, the upgrade counted");
        ItemStack filter = back.filterHandler().getStackInSlot(PortFace.filterSlot(ITEMS, TransferKind.ITEM));
        helper.assertTrue(FilterItem.contents(filter).equals(
                        FilterItem.contents(pad.filterHandler().getStackInSlot(PortFace.filterSlot(ITEMS, TransferKind.ITEM)))),
                "its filter with what the filter lists");
        helper.assertValueEqual(copy.saveWithoutMetadata(registries), saved, "and saved again it is the same record");
        helper.succeed();
    }

    /**
     * The network's own record: name, colour, owner, who is invited, what each channel carries
     * and how it spreads, the labels, and every pad and injector on it.
     */
    @GameTest(template = PLATFORM)
    public static void aNetworkComesBackFromItsSaveAsItWas(GameTestHelper helper) {
        barrel(helper, SOURCE);
        barrel(helper, NEAR);
        LinkNetworkManager manager = manager(helper);
        ServerPlayer owner = LinkPortTests.testPlayer(helper, "save_owner");
        // Short: a name is cut at LinkNetworkManager.MAX_NAME_LENGTH, and the network is found by its id.
        String name = "Save test";
        UUID network = manager.create(name, helper.getLevel().dimension(), owner);
        manager.join(face(helper, SOURCE_PORT), network);
        manager.join(face(helper, NEAR_PORT), network);
        BlockPos injectorAt = new BlockPos(2, 2, 4);
        helper.setBlock(injectorAt, ModBlocks.ENERGY_INJECTOR.get());
        if (!(helper.getBlockEntity(injectorAt) instanceof EnergyInjectorBlockEntity injector)) {
            throw new IllegalStateException("no injector at " + injectorAt);
        }
        manager.joinInjector(injector, network);
        manager.setColour(network, 0x123456);
        manager.setChannelKind(network, 3, TransferKind.ITEM, true);
        manager.setChannelKind(network, 3, TransferKind.ENERGY, true);
        manager.setChannelDistribution(network, 3, TransferKind.ITEM, Distribution.ROUND_ROBIN);
        manager.setShared(network, owner, true);
        manager.invite(network, owner, UUID.randomUUID(), "save_member");
        manager.relabel(face(helper, SOURCE_PORT), "smelter in", false, owner);

        HolderLookup.Provider registries = helper.getLevel().registryAccess();
        CompoundTag saved = manager.save(new CompoundTag(), registries);
        LinkNetworkManager back = LinkNetworkManager.load(saved, registries);

        helper.assertValueEqual(back.colour(network), 0x123456, "its colour");
        helper.assertTrue(back.channelCarries(network, 3, TransferKind.ITEM) && back.channelCarries(network, 3, TransferKind.ENERGY),
                "what its fourth channel carries");
        helper.assertTrue(!back.channelCarries(network, 3, TransferKind.FLUID), "and what it does not");
        helper.assertValueEqual(back.channelDistribution(network, 3, TransferKind.ITEM), Distribution.ROUND_ROBIN, "the spread");
        helper.assertTrue(back.labels(network).contains("smelter in"), "its labels, but they are " + back.labels(network));
        helper.assertTrue(back.summaries(owner).stream().anyMatch(summary -> summary.id().equals(network)
                        && summary.name().equals(name) && summary.pads() == 2 && summary.injectors() == 1
                        && summary.access().mine() && summary.access().shared()
                        && summary.access().ownerName().equals(owner.getGameProfile().getName())),
                "and its owner finds it under its name, shared, with two pads and an injector, but finds "
                        + back.summaries(owner).stream().filter(summary -> summary.id().equals(network)).toList());
        CompoundTag before = recordOf(saved, network);
        helper.assertTrue(before.getList("Ports", Tag.TAG_COMPOUND).size() == 2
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
        BlockPos at = helper.absolutePos(NEAR_PORT);
        CompoundTag[] away = new CompoundTag[1];
        int[] arrived = new int[1];
        helper.startSequence()
                .thenExecute(() -> {
                    barrel(helper, SOURCE).setItem(0, new ItemStack(Items.COBBLESTONE, 64));
                    barrel(helper, NEAR);
                    linkAll(helper, SOURCE_PORT, NEAR_PORT);
                    carry(helper, ITEMS, TransferKind.ITEM);
                    PortChannel out = items(helper, SOURCE_PORT);
                    out.setRole(false, true);
                    out.setAmount(4);
                    out.setDelay(10);
                    items(helper, NEAR_PORT).setRole(true, false);
                })
                .thenIdle(25)
                .thenExecute(() -> {
                    arrived[0] = count(helper, NEAR, Items.COBBLESTONE);
                    helper.assertTrue(arrived[0] > 0 && arrived[0] < 64, "the rig: the send is under way, " + arrived[0] + " of 64 there");
                    BlockEntity pad = level.getBlockEntity(at);
                    helper.assertTrue(pad instanceof LinkPortBlockEntity, "the rig: a pad at the near barrel");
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
        fit(helper, face(helper, SOURCE_PORT));
        // The rig stands in the floor layer: closed underneath, and the water over it in a glass
        // box whose only way out is down through the pad's block, so no other test gets wet.
        helper.setBlock(SOURCE_PORT.below(), Blocks.GLASS);
        BlockPos poured = SOURCE_PORT.above();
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
                    BlockState dry = helper.getBlockState(SOURCE_PORT);
                    helper.assertTrue(dry.getBlock() instanceof SimpleWaterloggedBlock holds
                                    && holds.placeLiquid(helper.getLevel(), helper.absolutePos(SOURCE_PORT), dry,
                                    Fluids.WATER.getSource(false)),
                            "a pad's block takes a bucket of water in");
                })
                .thenIdle(30)
                .thenExecute(() -> {
                    standsAsItWas(helper, "a bucket of water was emptied into it");
                    helper.assertTrue(helper.getBlockState(SOURCE_PORT).getValue(LinkPortBlock.WATERLOGGED),
                            "and the water is in the block");
                    linkAll(helper, SOURCE_PORT, OTHER_PORT);
                    carry(helper, ITEMS, TransferKind.ITEM);
                    items(helper, SOURCE_PORT).setRole(false, true);
                    items(helper, OTHER_PORT).setRole(true, false);
                })
                .thenWaitUntil(() -> helper.assertValueEqual(count(helper, OTHER, Items.COBBLESTONE), 5,
                        "and it sends from under water"))
                .thenSucceed();
    }

    /** The pad at the source still on its block, with its filter, and nothing of it on the floor. */
    private static void standsAsItWas(GameTestHelper helper, String after) {
        BlockState state = helper.getBlockState(SOURCE_PORT);
        helper.assertTrue(state.is(ModBlocks.LOGIC_PORT.get()) && LinkPortBlock.hasFace(state, Direction.NORTH),
                "the pad stands after " + after + ", but there is " + state);
        helper.assertTrue(!face(helper, SOURCE_PORT).filterHandler()
                .getStackInSlot(PortFace.filterSlot(ITEMS, TransferKind.ITEM)).isEmpty(), "with its filter in it after " + after);
        helper.assertValueEqual(onTheFloor(helper), "0 pad, 0 filter, 0 range upgrade", "what lies on the floor after " + after);
    }

    // ------------------------------------------------------------------ helpers

    /** A filter that lets cobblestone through on the first channel, and one range upgrade. */
    private static void fit(GameTestHelper helper, PortFace pad) {
        pad.filterHandler().setStackInSlot(PortFace.filterSlot(ITEMS, TransferKind.ITEM), cobblestoneFilter());
        ItemStack left = pad.upgradeHandler().insertItem(PortFace.SLOT_RANGE, ModItems.LINK_RANGE_UPGRADE.toStack(), false);
        helper.assertTrue(left.isEmpty(), "the rig: the range upgrade goes into the pad");
    }

    private static ItemStack cobblestoneFilter() {
        ItemStack filter = ModItems.FILTER.toStack();
        FilterItem.setContents(filter, FilterContents.EMPTY.add(FilterContents.Entry.ofItem(new ItemStack(Items.COBBLESTONE))));
        return filter;
    }

    /**
     * A port block between two barrels with a pad on each: the north one fitted with a filter
     * and a range upgrade, the south one with a filter.
     */
    private static void inAGap(GameTestHelper helper) {
        barrel(helper, NORTH_OF_GAP);
        helper.setBlock(SOUTH_OF_GAP, Blocks.BARREL);
        pad(helper, GAP, Direction.SOUTH);
        LinkPortBlockEntity port = portBlock(helper, GAP);
        fit(helper, port.face(Direction.NORTH));
        port.face(Direction.SOUTH).filterHandler().setStackInSlot(PortFace.filterSlot(ITEMS, TransferKind.ITEM), cobblestoneFilter());
    }

    private static LinkPortBlockEntity portBlock(GameTestHelper helper, BlockPos pos) {
        if (helper.getBlockEntity(pos) instanceof LinkPortBlockEntity port) {
            return port;
        }
        throw new IllegalStateException("no logic port at " + pos);
    }

    /** Pads, filters and range upgrades lying in and under this test's platform, as one line. */
    private static String onTheFloor(GameTestHelper helper) {
        return dropped(helper, ModItems.LOGIC_PORT.get()) + " pad, " + dropped(helper, ModItems.FILTER.get()) + " filter, "
                + dropped(helper, ModItems.LINK_RANGE_UPGRADE.get()) + " range upgrade";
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
        throw new IllegalStateException("network " + network + " is not in the save");
    }
}
