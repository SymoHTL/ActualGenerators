package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.logistics.Distribution;
import dev.symo.actualgenerators.logistics.LinkTransfer;
import dev.symo.actualgenerators.logistics.PadAction;
import dev.symo.actualgenerators.logistics.PadChannel;
import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.logistics.PatternParts;
import dev.symo.actualgenerators.machine.RedstoneMode;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.processing.ElectricBlastFurnaceBlockEntity;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

import java.util.EnumSet;
import java.util.List;
import java.util.function.IntSupplier;
import java.util.stream.IntStream;

import static dev.symo.actualgenerators.gametest.CompatTests.aPlayerWhoCanBeToldThings;
import static dev.symo.actualgenerators.gametest.CompatTests.block;
import static dev.symo.actualgenerators.gametest.CompatTests.item;
import static dev.symo.actualgenerators.gametest.CompatTests.place;
import static dev.symo.actualgenerators.gametest.ForeignInventoryTests.onTheFloor;
import static dev.symo.actualgenerators.gametest.ForeignInventoryTests.send;
import static dev.symo.actualgenerators.gametest.ForeignInventoryTests.topTier;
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
import static dev.symo.actualgenerators.gametest.LogicPadTests.pad;

/**
 * Entangled's block hands out what the block it is bound to offers, from anywhere: one store with a second
 * way in, a block whose store becomes another one, and a pad that leads to a pad. Ours meets all of
 * that without knowing the mod by name. Registered by {@link CompatTests}, so it runs with {@code -Pcompat} only.
 */
@PrefixGameTestTemplate(false)
public final class EntangledTests {
    private static final String PLATFORM = "platform";
    private static final String ARENA = "arena";
    private static final String ENTANGLED = "entangled:block";
    private static final BlockPos APART = new BlockPos(3, 1, 1);
    private static final BlockPos APART_PAD = APART.south();
    private static final BlockPos OTHER = new BlockPos(4, 1, 1);
    private static final BlockPos OTHER_PAD = OTHER.south();

    private EntangledTests() {
    }

    /** A chest and an entangled block bound to it, a pad on each: the chest sent to itself for ever, for a fee. */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM)
    public static void aStoreSendsNothingToItselfThroughAnEntangledBlock(GameTestHelper helper) {
        Container chest = barrel(helper, SOURCE);
        chest.setItem(3, new ItemStack(Items.TUFF, 40));
        bind(helper, aPlayerWhoCanBeToldThings(helper), NEAR, SOURCE);
        pad(helper, NEAR_PAD, Direction.NORTH);
        barrel(helper, OTHER);
        topTier(helper, SOURCE_PAD);
        PadFace door = face(helper, NEAR_PAD);
        IItemHandler from = targetOf(face(helper, SOURCE_PAD));
        helper.assertTrue(targetOf(door).getStackInSlot(3).is(Items.TUFF), "the rig: the entangled block shows what the chest holds");
        PadChannel sender = items(helper, SOURCE_PAD);
        helper.assertValueEqual(LinkTransfer.moveItems(sender, Distribution.NEAREST_FIRST, from, List.of(door), ITEMS, 8), 0,
                "items carried from a chest into itself");
        helper.assertValueEqual(LinkTransfer.moveItems(sender, Distribution.NEAREST_FIRST, from, List.of(door, face(helper, OTHER_PAD)), ITEMS, 8), 8,
                "items carried on to the next receiver");
        helper.assertValueEqual(count(helper, SOURCE, Items.TUFF), 32, "left in the chest");
        helper.succeed();
    }

    /** One free slot behind a pad and behind an entangled block is one free slot. */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM)
    public static void whatAnEntangledBlockLeadsToIsPromisedOnce(GameTestHelper helper) {
        Container chest = barrel(helper, APART);
        for (int slot = 0; slot < chest.getContainerSize() - 1; slot++) {
            chest.setItem(slot, new ItemStack(Items.DIRT, 64));
        }
        bind(helper, aPlayerWhoCanBeToldThings(helper), NEAR, APART);
        pad(helper, NEAR_PAD, Direction.NORTH);
        PadFace door = aDoorOverTo(helper, NEAR_PAD, APART_PAD);
        for (Distribution spread : new Distribution[]{Distribution.EVEN_SPLIT, Distribution.NEAREST_FIRST}) {
            door.link(ITEMS, TransferKind.ITEM).setDistribution(spread);
            helper.assertValueEqual(100 - door.pushItems(new ItemStack(Items.TUFF, 100), true).getCount(), 64, spread + ": tuff promised for the one free slot");
        }
        helper.assertValueEqual(door.pushItems(new ItemStack(Items.TUFF, 100), false).getCount(), 36, "tuff handed back");
        helper.assertValueEqual(count(helper, APART, Items.TUFF), 64, "tuff in the chest");
        helper.succeed();
    }

    /** Bound to another chest, that one broken, and one put in its place: a send goes where the block leads at the time. */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 400)
    public static void aSendFollowsAnEntangledBlockToWhatItIsBoundTo(GameTestHelper helper) {
        ServerPlayer player = aPlayerWhoCanBeToldThings(helper);
        Container source = barrel(helper, SOURCE);
        for (int slot = 0; slot < source.getContainerSize(); slot++) {
            source.setItem(slot, new ItemStack(Items.TUFF, 64));
        }
        int all = count(helper, SOURCE, Items.TUFF);
        helper.setBlock(APART, Blocks.BARREL);
        helper.setBlock(OTHER, Blocks.BARREL);
        bind(helper, player, NEAR, APART);
        pad(helper, NEAR_PAD, Direction.NORTH);
        int[] mark = new int[2];
        helper.startSequence()
                .thenIdle(3)
                .thenExecute(() -> send(helper, TransferKind.ITEM))
                .thenIdle(40)
                .thenExecute(() -> {
                    mark[0] = count(helper, APART, Items.TUFF);
                    helper.assertTrue(mark[0] > 0, "nothing came into the chest it is bound to");
                    bind(helper, player, NEAR, OTHER);
                })
                .thenIdle(40)
                .thenExecute(() -> {
                    helper.assertValueEqual(count(helper, APART, Items.TUFF), mark[0], "in the first chest, since the block is bound to the second");
                    helper.assertTrue(count(helper, OTHER, Items.TUFF) > 0, "nothing came into the second chest");
                    helper.setBlock(OTHER, Blocks.AIR);
                    mark[1] = count(helper, SOURCE, Items.TUFF);
                    helper.assertValueEqual(mark[0] + mark[1] + onTheFloor(helper, Items.TUFF), all, "tuff there is");
                })
                .thenIdle(40)
                .thenExecute(() -> {
                    helper.assertValueEqual(count(helper, SOURCE, Items.TUFF), mark[1], "left at the source while the block leads nowhere");
                    helper.setBlock(OTHER, Blocks.BARREL);
                })
                .thenIdle(60)
                .thenExecute(() -> {
                    int now = count(helper, OTHER, Items.TUFF);
                    helper.assertTrue(now > 0, "nothing came into the chest that was put back");
                    helper.assertValueEqual(count(helper, SOURCE, Items.TUFF), mark[1] - now, "left at the source");
                })
                .thenSucceed();
    }

    /** A pad's receiver that is another pad's push door, and that one pushes to the first: round once, and nothing twice. */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 200)
    public static void aPadThatLeadsToAPadThatLeadsBackMovesNothingTwice(GameTestHelper helper) {
        BlockPos end = new BlockPos(0, 1, 4);
        BlockPos endPad = end.north();
        barrel(helper, SOURCE).setItem(0, new ItemStack(Items.TUFF, 64));
        pad(helper, OTHER_PAD, Direction.SOUTH);
        bind(helper, aPlayerWhoCanBeToldThings(helper), NEAR, OTHER_PAD);
        pad(helper, NEAR_PAD, Direction.NORTH);
        helper.setBlock(end, Blocks.BARREL);
        pad(helper, endPad, Direction.SOUTH);
        PadFace round = face(helper, OTHER_PAD, Direction.SOUTH);
        PadFace last = face(helper, endPad, Direction.SOUTH);
        linkAll(helper, face(helper, SOURCE_PAD), face(helper, NEAR_PAD), round, last);
        LogicPadTests.carry(helper, ITEMS, TransferKind.ITEM);
        sends(face(helper, SOURCE_PAD));
        topTier(helper, SOURCE_PAD);
        items(helper, NEAR_PAD).setRole(true, false);
        round.link(ITEMS, TransferKind.ITEM).setRole(false, false);
        round.link(ITEMS, TransferKind.ITEM).setPush(true);
        last.link(ITEMS, TransferKind.ITEM).setRole(false, false);
        helper.startSequence()
                .thenIdle(5)
                .thenExecute(() -> {
                    ItemStack left = targetOf(face(helper, NEAR_PAD)).insertItem(0, new ItemStack(Items.TUFF, 5), false);
                    helper.assertValueEqual(left.getCount(), 5, "handed back by a push that leads only to itself");
                })
                .thenIdle(40)
                .thenExecute(() -> {
                    helper.assertValueEqual(count(helper, SOURCE, Items.TUFF), 64, "at the source, with nowhere to go");
                    last.link(ITEMS, TransferKind.ITEM).setRole(true, false);
                })
                .thenIdle(60)
                .thenExecute(() -> {
                    helper.assertValueEqual(count(helper, SOURCE, Items.TUFF) + count(helper, end, Items.TUFF), 64, "tuff there is");
                    helper.assertValueEqual(count(helper, end, Items.TUFF), 64, "at the far end");
                    helper.assertValueEqual(onTheFloor(helper, Items.TUFF), 0, "on the floor");
                })
                .thenSucceed();
    }

    /** A hatch from afar takes what the entangled block is given, and nothing is lost when first its furnace goes and then the hatch. */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = ARENA, timeoutTicks = 400)
    public static void aHatchTakesWhatAnEntangledBlockIsGiven(GameTestHelper helper) {
        BlockPos corner = new BlockPos(5, 1, 5);
        int stop = ElectricBlastFurnaceBlockEntity.MIN_STOP;
        BlockPos inlet = MultiblockRigs.furnaceInlet(corner, stop);
        Item sent = ModItems.COAL_DUST.get();
        barrel(helper, SOURCE).setItem(0, new ItemStack(sent, 64));
        MultiblockRigs.buildElectricFurnace(helper, corner, stop, ModBlocks.COPPER_HEATING_COIL.get(), pos -> true);
        helper.setBlock(inlet, ModBlocks.ITEM_INPUT_HATCH.get());
        // The hatch is in the west wall and open to the west, and the entangled block asks it for the side the pad is on.
        BlockPos from = new BlockPos(3, 1, 4);
        bind(helper, aPlayerWhoCanBeToldThings(helper), from, inlet);
        pad(helper, from.west(), Direction.EAST);
        PadFace door = face(helper, from.west(), Direction.EAST);
        IntSupplier inTheHatch = () -> {
            IItemHandler hatch = targetOf(door);
            return IntStream.range(0, hatch.getSlots()).map(slot -> hatch.getStackInSlot(slot).getCount()).sum();
        };
        helper.startSequence()
                .thenIdle(25)
                .thenExecute(() -> {
                    linkAll(helper, face(helper, SOURCE_PAD), door);
                    LogicPadTests.carry(helper, ITEMS, TransferKind.ITEM);
                    sends(face(helper, SOURCE_PAD));
                    door.link(ITEMS, TransferKind.ITEM).setRole(true, false);
                })
                .thenIdle(30)
                .thenExecute(() -> {
                    helper.assertTrue(inTheHatch.getAsInt() > 0, "nothing came into the furnace");
                    helper.assertValueEqual(inTheHatch.getAsInt() + count(helper, SOURCE, sent), 64, "coal dust there is");
                    BlockPos controller = BlockPos.betweenClosedStream(corner, corner.offset(2, 4, 2)).map(BlockPos::immutable)
                            .filter(pos -> helper.getBlockState(pos).is(ModBlocks.ELECTRIC_BLAST_FURNACE.get())).findFirst()
                            .orElseThrow(() -> new GameTestAssertException("the rig: no controller"));
                    helper.setBlock(controller, Blocks.AIR);
                })
                .thenIdle(20)
                // A hatch has slots of its own and takes on alone.
                .thenExecute(() -> {
                    helper.assertValueEqual(inTheHatch.getAsInt() + count(helper, SOURCE, sent), 64, "coal dust there is without the furnace");
                    helper.setBlock(inlet, Blocks.AIR);
                })
                .thenIdle(20)
                .thenExecute(() -> {
                    helper.assertValueEqual(onTheFloor(helper, sent) + count(helper, SOURCE, sent), 64, "coal dust there is without the hatch");
                })
                .thenSucceed();
    }

    /** Two entangled blocks on two faces of one furnace, a pad on each: a pattern of ore and coal goes whole into that furnace. */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM)
    public static void aPatternGoesIntoOneFurnaceThroughTwoEntangledBlocks(GameTestHelper helper) {
        ServerPlayer player = aPlayerWhoCanBeToldThings(helper);
        barrel(helper, SOURCE);
        helper.setBlock(APART, Blocks.FURNACE);
        bind(helper, player, NEAR, APART);
        bind(helper, player, OTHER, APART);
        BlockPos onTop = NEAR.above();
        pad(helper, onTop, Direction.DOWN);
        pad(helper, OTHER_PAD, Direction.NORTH);
        PadFace door = aDoorOverTo(helper, face(helper, onTop, Direction.DOWN), face(helper, OTHER_PAD));
        List<ItemStack> pattern = List.of(new ItemStack(Items.RAW_IRON, 2), new ItemStack(Items.COAL));
        helper.assertTrue(door.pushWhole(new PatternParts(pattern, List.of(), List.of()), EnumSet.of(Direction.SOUTH), null), "the pattern goes in");
        helper.assertValueEqual(count(helper, APART, Items.RAW_IRON), 2, "raw iron in the furnace");
        helper.assertValueEqual(count(helper, APART, Items.COAL), 1, "coal in the furnace");
        helper.assertValueEqual(count(helper, SOURCE, Items.RAW_IRON) + count(helper, SOURCE, Items.COAL), 0, "come back to the pusher");
        helper.succeed();
    }

    // ------------------------------------------------------------------ rigs

    /** An entangled block at {@code pos}, bound to {@code to} with the two clicks its tooltip names; one that is there is bound anew. */
    private static void bind(GameTestHelper helper, ServerPlayer player, BlockPos pos, BlockPos to) {
        if (!helper.getBlockState(pos).is(block(ENTANGLED))) {
            place(helper, pos, ENTANGLED, Direction.SOUTH);
        }
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item("entangled:item")));
        LogicPadTests.rightClick(helper, player, to, true);
        LogicPadTests.rightClick(helper, player, pos, false);
    }

    private static PadFace aDoorOverTo(GameTestHelper helper, BlockPos... receivers) {
        PadFace[] faces = new PadFace[receivers.length];
        for (int index = 0; index < receivers.length; index++) {
            faces[index] = face(helper, receivers[index]);
        }
        return aDoorOverTo(helper, faces);
    }

    /** The source pad as a push door, and these as what it pushes to. */
    private static PadFace aDoorOverTo(GameTestHelper helper, PadFace... receivers) {
        if (!helper.getBlockState(SOURCE).is(Blocks.BARREL)) {
            barrel(helper, SOURCE);
        }
        PadFace door = face(helper, SOURCE_PAD);
        PadFace[] all = new PadFace[receivers.length + 1];
        all[0] = door;
        System.arraycopy(receivers, 0, all, 1, receivers.length);
        linkAll(helper, all);
        LogicPadTests.carry(helper, ITEMS, TransferKind.ITEM);
        for (PadFace receiver : receivers) {
            receiver.link(ITEMS, TransferKind.ITEM).setRole(true, false);
        }
        door.link(ITEMS, TransferKind.ITEM).setRole(false, false);
        door.link(ITEMS, TransferKind.ITEM).setPush(true);
        return door;
    }

    private static void sends(PadFace pad) {
        pad.link(ITEMS, TransferKind.ITEM).setRole(false, true);
        pad.link(ITEMS, TransferKind.ITEM).setRedstoneMode(PadAction.OUT, RedstoneMode.ALWAYS);
    }

    private static IItemHandler targetOf(PadFace pad) {
        IItemHandler target = pad.targetItems();
        if (target == null) {
            throw new GameTestAssertException("the rig: the pad at " + pad.targetPos() + " finds nothing to serve");
        }
        return target;
    }
}
