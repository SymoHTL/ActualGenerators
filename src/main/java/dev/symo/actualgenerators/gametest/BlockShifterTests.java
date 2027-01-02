package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.machine.Halt;
import dev.symo.actualgenerators.machine.UpgradeType;
import dev.symo.actualgenerators.menu.AreaMachineMenu;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModDataComponents;
import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.storage.CrateBlockEntity;
import dev.symo.actualgenerators.storage.CrateContents;
import dev.symo.actualgenerators.world.BlockShifterBlockEntity;
import dev.symo.actualgenerators.world.LaidByAMachine;
import dev.symo.actualgenerators.world.WorkArea;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.EnchantedBookItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.IItemHandlerModifiable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** The Block Shifter: what it takes, sets and swaps, what it knows, and whom it asks. */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class BlockShifterTests {
    private static final String ARENA = "arena";
    private static final BlockPos FLOOR = new BlockPos(4, 1, 4);
    private static final BlockPos MACHINE = FLOOR.above();
    /** Two over the machine: nothing there touches it, or the floor. */
    private static final BlockPos SPOT = MACHINE.above(2);
    /** Longer than the first operation with a kind takes, and the look before it. */
    private static final int ONCE = 60;

    private BlockShifterTests() {
    }

    private static BlockShifterBlockEntity shifter(GameTestHelper helper) {
        return EnergyBalanceTests.at(helper, MACHINE, BlockShifterBlockEntity.class);
    }

    /** One that works a row of blocks along x, two over it, and knows these kinds. */
    private static BlockShifterBlockEntity stand(GameTestHelper helper, String mode, int row, Block... known) {
        BlockShifterBlockEntity shifter =
                WorldMachineRigs.stand(helper, MACHINE, ModBlocks.BLOCK_SHIFTER.get(), BlockShifterBlockEntity.class);
        set(shifter, mode, row, known);
        return shifter;
    }

    private static void set(BlockShifterBlockEntity shifter, String mode, int row, Block... known) {
        List<String> lines = new ArrayList<>();
        lines.add("mode=" + mode);
        for (Block kind : known) {
            lines.add("kind=" + net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(kind));
        }
        shifter.applyLearned(lines);
        shifter.setArea(new WorkArea(row, 1, 1, 0, 2, 0));
    }

    private static List<BlockPos> row(int length) {
        List<BlockPos> row = new ArrayList<>();
        for (int x = 0; x < length; x++) {
            row.add(SPOT.offset(x - (length - 1) / 2, 0, 0));
        }
        return row;
    }

    private static ItemStack book(GameTestHelper helper, ResourceKey<Enchantment> enchantment, int level) {
        return EnchantedBookItem.createForEnchantment(new EnchantmentInstance(
                helper.getLevel().registryAccess().registryOrThrow(Registries.ENCHANTMENT).getHolderOrThrow(enchantment), level));
    }

    // ------------------------------------------------------------------ what it knows

    /** The first block of a kind takes four times as long and costs four times as much; every one after it does not. */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void theFirstBlockOfAKindTakesFourTimesAsLong(GameTestHelper helper) {
        long[] before = new long[1];
        helper.startSequence()
                .thenExecute(() -> {
                    helper.setBlock(SPOT, Blocks.STONE);
                    before[0] = stand(helper, "break", 1).energyStorage().stored();
                })
                .thenIdle(30)
                .thenExecute(() -> {
                    helper.assertBlockPresent(Blocks.STONE, SPOT);
                    helper.assertTrue(shifter(helper).isLearning(), "it is on the first of a kind and says so");
                })
                .thenIdle(20)
                .thenExecute(() -> {
                    helper.assertBlockPresent(Blocks.AIR, SPOT);
                    helper.assertTrue(shifter(helper).knows(Blocks.STONE), "it knows stone now");
                    helper.assertValueEqual(WorldMachineRigs.count(shifter(helper).outputHandler(), Items.COBBLESTONE), 1,
                            "the cobblestone it got out of it");
                    helper.assertValueEqual(before[0] - shifter(helper).energyStorage().stored(), 720L, "the FE the first stone took");
                    before[0] = shifter(helper).energyStorage().stored();
                    helper.setBlock(SPOT, Blocks.STONE);
                })
                .thenIdle(6)
                .thenExecute(() -> helper.assertBlockPresent(Blocks.STONE, SPOT))
                .thenIdle(9)
                .thenExecute(() -> {
                    helper.assertBlockPresent(Blocks.AIR, SPOT);
                    helper.assertValueEqual(before[0] - shifter(helper).energyStorage().stored(), 180L, "the FE the second stone took");
                })
                .thenSucceed();
    }

    /**
     * What it learned leaves on its item, whichever way it comes off, and is there again where it is
     * placed. Two that know the same, learned in another order, are one stack; one that knows
     * nothing is a fresh one.
     */
    @GameTest(template = ARENA)
    public static void aShifterTakenUpStillKnowsItsBlocks(GameTestHelper helper) {
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        List<ItemStack> taken = new ArrayList<>();
        for (boolean wrench : new boolean[]{false, true}) {
            String how = wrench ? "a wrench" : "a pickaxe";
            stand(helper, "break", 1, wrench ? new Block[]{Blocks.DIRT, Blocks.STONE} : new Block[]{Blocks.STONE, Blocks.DIRT});
            ItemStack shifter = takenUp(helper, player, wrench);
            helper.assertTrue(!shifter.isEmpty(), "the rig: " + how + " hands over the machine");
            taken.add(shifter.copy());
            player.setItemInHand(InteractionHand.MAIN_HAND, shifter);
            LogicPadTests.rightClick(helper, player, FLOOR, false);
            helper.assertTrue(shifter(helper).knows(Blocks.STONE) && shifter(helper).knows(Blocks.DIRT)
                    && shifter(helper).kindsKnown() == 2, "taken up with " + how + " and placed back it knows stone and dirt: "
                    + shifter(helper).learned());
            helper.setBlock(MACHINE, Blocks.AIR);
        }
        helper.assertTrue(ItemStack.isSameItemSameComponents(taken.get(0), taken.get(1)),
                "two that know the same are one stack: " + taken.get(0).getComponentsPatch() + " and " + taken.get(1).getComponentsPatch());
        stand(helper, "break", 1);
        helper.assertTrue(ItemStack.isSameItemSameComponents(takenUp(helper, player, false), ModBlocks.BLOCK_SHIFTER.toStack()),
                "one that learned nothing is a fresh one");
        helper.succeed();
    }

    private static ItemStack takenUp(GameTestHelper helper, ServerPlayer player, boolean wrench) {
        player.getInventory().clearContent();
        player.setItemInHand(InteractionHand.MAIN_HAND, wrench ? ModItems.WRENCH.toStack() : new ItemStack(Items.NETHERITE_PICKAXE));
        ItemStack taken = ItemStack.EMPTY;
        if (wrench) {
            LogicPadTests.rightClick(helper, player, MACHINE, true);
            for (ItemStack stack : player.getInventory().items) {
                taken = stack.is(ModBlocks.BLOCK_SHIFTER.asItem()) ? stack.copy() : taken;
            }
        } else {
            player.gameMode.destroyBlock(helper.absolutePos(MACHINE));
            for (ItemEntity entity : helper.getEntities(EntityType.ITEM, MACHINE, 3)) {
                taken = entity.getItem().is(ModBlocks.BLOCK_SHIFTER.asItem()) ? entity.getItem().copy() : taken;
                entity.discard();
            }
        }
        helper.assertBlockPresent(Blocks.AIR, MACHINE);
        return taken;
    }

    /** By hand: a crouched click copies what one knows onto a Config Card, a click hands it to the next, which forgets nothing. */
    @GameTest(template = ARENA)
    public static void aConfigCardCarriesWhatAShifterKnows(GameTestHelper helper) {
        BlockPos other = new BlockPos(7, 2, 7);
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        stand(helper, "swap", 3, Blocks.STONE, Blocks.DIRT);
        BlockShifterBlockEntity next =
                WorldMachineRigs.stand(helper, other, ModBlocks.BLOCK_SHIFTER.get(), BlockShifterBlockEntity.class);
        next.applyLearned(List.of("kind=minecraft:sand"));
        player.setItemInHand(InteractionHand.MAIN_HAND, ModItems.CONFIG_CARD.toStack());
        LogicPadTests.rightClick(helper, player, MACHINE, true);
        LogicPadTests.rightClick(helper, player, other, false);
        MachineCardTests.setUpThisOne(helper, player);
        helper.assertTrue(next.knows(Blocks.STONE) && next.knows(Blocks.DIRT) && next.knows(Blocks.SAND), "it knows all three: " + next.learned());
        helper.assertValueEqual(next.mode(), BlockShifterBlockEntity.SWAP, "its mode off the card");
        helper.assertValueEqual(next.area(), new WorkArea(3, 1, 1, 0, 2, 0), "its area off the card");
        helper.succeed();
    }

    // ------------------------------------------------------------------ the three modes

    /** Place: out of its slots into every free spot, and what it lacks when it stops. */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void itPlacesOutOfItsSlotsAndSaysWhatItLacks(GameTestHelper helper) {
        helper.startSequence()
                .thenExecute(() -> {
                    helper.setBlock(row(4).getFirst(), Blocks.BRICKS);
                    stand(helper, "place", 4, Blocks.STONE).inputHandler().insertItem(0, new ItemStack(Items.STONE, 2), false);
                })
                .thenIdle(ONCE)
                .thenExecute(() -> {
                    helper.assertValueEqual(row(4).stream().filter(pos -> helper.getBlockState(pos).is(Blocks.STONE)).count(), 2L,
                            "the stones it set");
                    WorldMachineRigs.assertHalt(helper, shifter(helper), Halt.NO_INPUT, "with a free spot and nothing to set into it");
                    shifter(helper).inputHandler().insertItem(0, new ItemStack(Items.STONE, 4), false);
                })
                .thenIdle(ONCE)
                .thenExecute(() -> {
                    helper.assertBlockPresent(Blocks.BRICKS, row(4).getFirst());
                    row(4).subList(1, 4).forEach(pos -> helper.assertBlockPresent(Blocks.STONE, pos));
                    helper.assertValueEqual(WorldMachineRigs.count(shifter(helper).inputHandler()), 3, "the stones it has left");
                    WorldMachineRigs.assertHalt(helper, shifter(helper), Halt.NO_FREE_SPOT, "with stones and no spot");
                })
                .thenSucceed();
    }

    /** Swap: the old block into its slots, the new one into its place, and one that is the new one already stays. */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void itSwapsOneBlockForAnother(GameTestHelper helper) {
        helper.startSequence()
                .thenExecute(() -> {
                    row(3).forEach(pos -> helper.setBlock(pos, Blocks.STONE));
                    helper.setBlock(row(3).getLast(), Blocks.OAK_PLANKS);
                    stand(helper, "swap", 3, Blocks.STONE, Blocks.OAK_PLANKS)
                            .inputHandler().insertItem(0, new ItemStack(Items.OAK_PLANKS, 5), false);
                })
                .thenIdle(ONCE)
                .thenExecute(() -> {
                    row(3).forEach(pos -> helper.assertBlockPresent(Blocks.OAK_PLANKS, pos));
                    helper.assertValueEqual(WorldMachineRigs.count(shifter(helper).inputHandler()), 3, "the planks it has left");
                    helper.assertValueEqual(WorldMachineRigs.count(shifter(helper).outputHandler(), Items.COBBLESTONE), 2, "the cobblestone it got");
                    helper.assertValueEqual(WorldMachineRigs.count(shifter(helper).outputHandler()), 2, "everything it got");
                    WorldMachineRigs.assertHalt(helper, shifter(helper), Halt.NOTHING_TO_BREAK, "with nothing left to swap");
                })
                .thenSucceed();
    }

    /** A block set into its area while it sleeps is taken at once: the game tells it, it does not walk its box to find out. */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void aBlockSetIntoItsAreaWakesIt(GameTestHelper helper) {
        helper.startSequence()
                .thenExecute(() -> stand(helper, "break", 5, Blocks.STONE))
                .thenIdle(ONCE)
                .thenExecute(() -> {
                    WorldMachineRigs.assertHalt(helper, shifter(helper), Halt.NOTHING_TO_BREAK, "with nothing there");
                    helper.setBlock(row(5).getLast(), Blocks.STONE);
                })
                .thenIdle(20)
                .thenExecute(() -> helper.assertBlockPresent(Blocks.AIR, row(5).getLast()))
                .thenSucceed();
    }

    /** One that sleeps is still told of its area after another one, whose area shares its chunks, was taken away. */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void aBlockWakesItAfterTheMachineBesideItIsGone(GameTestHelper helper) {
        BlockPos other = MACHINE.offset(0, 0, 1);
        helper.startSequence()
                .thenExecute(() -> {
                    stand(helper, "break", 5, Blocks.STONE);
                    BlockShifterBlockEntity beside = WorldMachineRigs.stand(helper, other, ModBlocks.BLOCK_SHIFTER.get(), BlockShifterBlockEntity.class);
                    set(beside, "break", 1, Blocks.STONE);
                    beside.setArea(new WorkArea(5, 1, 3, 0, 2, 0));
                })
                .thenIdle(ONCE)
                .thenExecute(() -> {
                    WorldMachineRigs.assertHalt(helper, shifter(helper), Halt.NOTHING_TO_BREAK, "with nothing there");
                    helper.setBlock(other, Blocks.AIR);
                    helper.setBlock(row(5).getLast(), Blocks.STONE);
                })
                .thenIdle(20)
                .thenExecute(() -> helper.assertTrue(helper.getBlockState(row(5).getLast()).isAir(),
                        "a block set into its area was not heard of once the machine beside it was gone"))
                .thenSucceed();
    }

    /**
     * A spot its block cannot stand in yet is taken as soon as it can: a floor laid under it, a wall set beside it, the block below
     * it that the machine set itself, and whoever stood in the way gone. Until 2026-12-30 it waited for its next look, half a minute.
     */
    @GameTest(template = ARENA, timeoutTicks = 600)
    public static void aSpotThatBecomesOneIsTakenAtOnce(GameTestHelper helper) {
        ArmorStand[] inTheWay = new ArmorStand[1];
        helper.startSequence()
                .thenExecute(() -> stand(helper, "place", 3, Blocks.TORCH).inputHandler().insertItem(0, new ItemStack(Items.TORCH, 3), false))
                .thenIdle(ONCE)
                .thenExecute(() -> {
                    WorldMachineRigs.assertHalt(helper, shifter(helper), Halt.NO_FREE_SPOT, "with torches and no floor");
                    row(3).forEach(pos -> helper.setBlock(pos.below(), Blocks.STONE));
                })
                .thenIdle(ONCE)
                .thenExecute(() -> row(3).forEach(pos -> helper.assertBlockPresent(Blocks.TORCH, pos)))
                .thenExecute(() -> {
                    clear(helper);
                    helper.setBlock(SPOT, Blocks.STONE);
                    stand(helper, "swap", 1, Blocks.LADDER, Blocks.STONE).inputHandler().insertItem(0, new ItemStack(Items.LADDER, 1), false);
                })
                .thenIdle(ONCE)
                .thenExecute(() -> {
                    WorldMachineRigs.assertHalt(helper, shifter(helper), Halt.NOTHING_TO_BREAK, "with a ladder and no wall for it");
                    helper.setBlock(SPOT.north(), Blocks.BRICKS);
                })
                .thenIdle(ONCE)
                .thenExecute(() -> helper.assertBlockPresent(Blocks.LADDER, SPOT))
                .thenExecute(() -> {
                    clear(helper);
                    helper.setBlock(SPOT.below(), Blocks.STONE);
                    BlockShifterBlockEntity shifter = stand(helper, "place", 1, Blocks.SCAFFOLDING);
                    ShowroomStations.upgrade(helper, MACHINE, UpgradeType.STACK, 4);
                    shifter.setArea(new WorkArea(1, 3, 1, 0, 3, 0));
                    shifter.inputHandler().insertItem(0, new ItemStack(Items.SCAFFOLDING, 3), false);
                })
                .thenIdle(2 * ONCE)
                .thenExecute(() -> {
                    for (int up = 0; up < 3; up++) {
                        helper.assertBlockPresent(Blocks.SCAFFOLDING, SPOT.above(up));
                    }
                })
                .thenExecute(() -> {
                    clear(helper);
                    inTheWay[0] = helper.spawn(EntityType.ARMOR_STAND, SPOT);
                    inTheWay[0].setNoGravity(true);
                    stand(helper, "place", 1, Blocks.STONE).inputHandler().insertItem(0, new ItemStack(Items.STONE, 1), false);
                })
                .thenIdle(ONCE)
                .thenExecute(() -> {
                    WorldMachineRigs.assertHalt(helper, shifter(helper), Halt.NO_FREE_SPOT, "with somebody in its only spot");
                    inTheWay[0].discard();
                })
                .thenIdle(ONCE)
                .thenExecute(() -> helper.assertBlockPresent(Blocks.STONE, SPOT))
                .thenSucceed();
    }

    /** The wall a ladder waits for may be set in the chunk beside its area's: the machine is told of that one too. */
    @GameTest(template = "empty", timeoutTicks = 1_200)
    public static void aWallInTheNextChunkIsHeardOf(GameTestHelper helper) {
        HeldChunks chunk = new HeldChunks(helper, -73_500, -71_100);
        BlockPos machine = chunk.of(13, 100, 8);
        BlockPos spot = chunk.of(15, 100, 8);
        chunk.hold(HeldChunks.TICKED);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(chunk.isThere() && chunk.isNextThere(), "both chunks are there"))
                .thenExecute(() -> {
                    BlockShifterBlockEntity shifter =
                            WorldMachineRigs.stand(helper, machine, ModBlocks.BLOCK_SHIFTER.get(), BlockShifterBlockEntity.class);
                    set(shifter, "place", 1, Blocks.LADDER);
                    shifter.setArea(new WorkArea(1, 1, 1, 2, 0, 0));
                    shifter.inputHandler().insertItem(0, new ItemStack(Items.LADDER, 1), false);
                })
                .thenIdle(ONCE)
                .thenExecute(() -> {
                    WorldMachineRigs.assertHalt(helper, EnergyBalanceTests.at(helper, machine, BlockShifterBlockEntity.class),
                            Halt.NO_FREE_SPOT, "with a ladder and no wall for it");
                    helper.setBlock(spot.east(), Blocks.BRICKS);
                })
                .thenIdle(ONCE)
                .thenExecute(() -> {
                    boolean set = helper.getBlockState(spot).is(Blocks.LADDER);
                    for (BlockPos pos : List.of(spot, machine, spot.east())) {
                        helper.setBlock(pos, Blocks.AIR);
                    }
                    chunk.letGo();
                    helper.assertTrue(set, "a wall in the chunk beside its area's was not heard of");
                })
                .thenSucceed();
    }

    /** With slots that hold more than a stack, a stack in every one of them is no full machine. */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void aStackInEverySlotIsNotFullWhereASlotHoldsMore(GameTestHelper helper) {
        helper.startSequence()
                .thenExecute(() -> {
                    BlockShifterBlockEntity shifter = stand(helper, "break", 1, Blocks.STONE);
                    ShowroomStations.upgrade(helper, MACHINE, UpgradeType.STACK, 4);
                    IItemHandlerModifiable slots = (IItemHandlerModifiable) shifter.outputHandler();
                    for (int slot = 0; slot < slots.getSlots(); slot++) {
                        helper.assertTrue(slots.getSlotLimit(slot) > 64, "the rig: a slot that holds more than a stack");
                        slots.setStackInSlot(slot, new ItemStack(Items.COBBLESTONE, 64));
                    }
                    helper.setBlock(SPOT, Blocks.STONE);
                })
                .thenIdle(ONCE)
                .thenExecute(() -> helper.assertValueEqual(WorldMachineRigs.count(shifter(helper).outputHandler()),
                        64 * shifter(helper).outputHandler().getSlots() + 1, "the cobblestone in its slots, which had room for more than a stack each"))
                .thenSucceed();
    }

    /** Everything over the machine's own layer is air again, and the machine another one. */
    private static void clear(GameTestHelper helper) {
        helper.setBlock(MACHINE, Blocks.AIR);
        for (BlockPos pos : BlockPos.betweenClosed(MACHINE.offset(-2, 1, -2), MACHINE.offset(2, 5, 2))) {
            helper.setBlock(pos.immutable(), Blocks.AIR);
        }
    }

    /** Another block in its slots is another look at once: what was no spot for the last one may be one for this. */
    @GameTest(template = ARENA, timeoutTicks = 300)
    public static void anotherBlockInItsSlotsIsLookedForAtOnce(GameTestHelper helper) {
        var steps = helper.startSequence();
        for (String mode : List.of("place", "swap")) {
            // A torch finds nothing to stand on up there, and stone is there already.
            ItemStack first = new ItemStack(mode.equals("place") ? Items.TORCH : Items.STONE, 3);
            steps.thenExecute(() -> {
                row(3).forEach(pos -> helper.setBlock(pos, mode.equals("place") ? Blocks.AIR : Blocks.STONE));
                stand(helper, mode, 3, Blocks.TORCH, Blocks.STONE, Blocks.BRICKS).inputHandler().insertItem(0, first, false);
            }).thenIdle(ONCE).thenExecute(() -> {
                WorldMachineRigs.assertHalt(helper, shifter(helper), mode.equals("place") ? Halt.NO_FREE_SPOT : Halt.NOTHING_TO_BREAK,
                        "with " + first + ", to " + mode);
                EnergyBalanceTests.empty(shifter(helper).inputHandler());
                shifter(helper).inputHandler().insertItem(0, new ItemStack(Items.BRICKS, 3), false);
            }).thenIdle(ONCE).thenExecute(() -> row(3).forEach(pos -> helper.assertBlockPresent(Blocks.BRICKS, pos)));
        }
        steps.thenSucceed();
    }

    // ------------------------------------------------------------------ the book

    /** A Silk Touch book in its slot is what it breaks with; it wears by a block a block and is gone after the last. */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void aSilkTouchBookIsUsedUpBlockByBlock(GameTestHelper helper) {
        helper.startSequence()
                .thenExecute(() -> {
                    helper.setBlock(SPOT, Blocks.STONE);
                    stand(helper, "break", 1, Blocks.STONE);
                    ((IItemHandlerModifiable) shifter(helper).bookHandler()).setStackInSlot(0, book(helper, Enchantments.SILK_TOUCH, 1));
                })
                .thenIdle(20)
                .thenExecute(() -> {
                    helper.assertValueEqual(WorldMachineRigs.count(shifter(helper).outputHandler(), Items.STONE), 1, "stone, whole");
                    ItemStack worn = shifter(helper).bookHandler().getStackInSlot(0);
                    helper.assertValueEqual(BlockShifterBlockEntity.blocksLeft(worn), 14_335, "the blocks the book is good for");
                    worn.set(ModDataComponents.BLOCKS_LEFT.get(), 1);
                    helper.setBlock(SPOT, Blocks.STONE);
                })
                .thenIdle(20)
                .thenExecute(() -> {
                    helper.assertValueEqual(WorldMachineRigs.count(shifter(helper).outputHandler(), Items.STONE), 2, "the last stone it was good for");
                    helper.assertTrue(shifter(helper).bookHandler().getStackInSlot(0).isEmpty(), "a book that is used up is gone");
                    helper.setBlock(SPOT, Blocks.STONE);
                })
                .thenIdle(20)
                .thenExecute(() -> helper.assertValueEqual(WorldMachineRigs.count(shifter(helper).outputHandler(), Items.COBBLESTONE), 1,
                        "the cobblestone a stone gives without the book"))
                .thenSucceed();
    }

    /**
     * The last tier of the Block Shifter consumes no enchanted books: with the tier before it a block
     * wears the book by one, with the Ultimate Tier Upgrade no block does and it still breaks with it.
     * Mutation: {@code keepsItsBook} is false.
     */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void onTheLastTierABookIsNeverUsedUp(GameTestHelper helper) {
        helper.startSequence()
                .thenExecute(() -> {
                    helper.setBlock(SPOT, Blocks.STONE);
                    BlockShifterBlockEntity shifter = stand(helper, "break", 1, Blocks.STONE);
                    shifter.tierSlot().setStackInSlot(0, new ItemStack(ModItems.NETHERITE_TIER_UPGRADE.get()));
                    ItemStack book = book(helper, Enchantments.SILK_TOUCH, 1);
                    book.set(ModDataComponents.BLOCKS_LEFT.get(), 2);
                    ((IItemHandlerModifiable) shifter.bookHandler()).setStackInSlot(0, book);
                })
                .thenIdle(20)
                .thenExecute(() -> {
                    BlockShifterBlockEntity shifter = shifter(helper);
                    helper.assertValueEqual(BlockShifterBlockEntity.blocksLeft(shifter.bookHandler().getStackInSlot(0)), 1, "blocks left after one with a Netherite Tier Upgrade");
                    shifter.tierSlot().setStackInSlot(0, new ItemStack(ModItems.ULTIMATE_TIER_UPGRADE.get()));
                    helper.setBlock(SPOT, Blocks.STONE);
                })
                .thenIdle(20)
                .thenExecute(() -> {
                    helper.assertValueEqual(WorldMachineRigs.count(shifter(helper).outputHandler(), Items.STONE), 2, "stones broken with the book");
                    helper.assertFalse(shifter(helper).bookHandler().getStackInSlot(0).isEmpty(), "a book is used up on the last tier");
                    helper.setBlock(SPOT, Blocks.STONE);
                })
                .thenIdle(20)
                .thenExecute(() -> {
                    helper.assertValueEqual(WorldMachineRigs.count(shifter(helper).outputHandler(), Items.STONE), 3, "stones broken with the same book");
                    helper.assertValueEqual(BlockShifterBlockEntity.blocksLeft(shifter(helper).bookHandler().getStackInSlot(0)), 1, "blocks left on the last tier");
                })
                .thenSucceed();
    }

    /**
     * A hopper on it keeps it in books, so it runs on when one is used up. Only a book it breaks with goes in, one at a
     * time, and none while it places, when the window does not show the slot. Mutations: {@code autoInputHandler} is the
     * three slots alone, the feed does not ask for the mode.
     */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void aHopperKeepsItInBooks(GameTestHelper helper) {
        BlockPos above = MACHINE.above();
        helper.startSequence()
                .thenExecute(() -> {
                    helper.setBlock(SPOT, Blocks.STONE);
                    BlockShifterBlockEntity shifter = stand(helper, "place", 1, Blocks.STONE);
                    IItemHandler top = shifter.itemsForSide(Direction.UP);
                    helper.assertTrue(offered(top, book(helper, Enchantments.FORTUNE, 3)), "a book goes into a slot nobody sees while it places");
                    set(shifter, "break", 1, Blocks.STONE);
                    helper.assertTrue(offered(top, book(helper, Enchantments.MENDING, 1)), "a book it can not break with goes in");
                    ItemStack worn = book(helper, Enchantments.SILK_TOUCH, 1);
                    worn.set(ModDataComponents.BLOCKS_LEFT.get(), 1);
                    helper.assertFalse(offered(top, worn), "a Silk Touch book does not go in from outside");
                    helper.assertTrue(offered(top, book(helper, Enchantments.SILK_TOUCH, 1)), "a second book goes in beside the first");
                    helper.setBlock(above, Blocks.HOPPER);
                    EnergyBalanceTests.at(helper, above, net.minecraft.world.level.block.entity.HopperBlockEntity.class)
                            .setItem(0, book(helper, Enchantments.SILK_TOUCH, 1));
                })
                .thenIdle(40)
                .thenExecute(() -> {
                    helper.assertValueEqual(WorldMachineRigs.count(shifter(helper).outputHandler(), Items.STONE), 1, "stone out of the first book");
                    helper.setBlock(SPOT, Blocks.STONE);
                })
                .thenIdle(40)
                .thenExecute(() -> {
                    helper.assertValueEqual(WorldMachineRigs.count(shifter(helper).outputHandler(), Items.STONE), 2, "stone out of the hopper's book too");
                    helper.assertValueEqual(BlockShifterBlockEntity.blocksLeft(shifter(helper).bookHandler().getStackInSlot(0)), 14_335,
                            "the blocks the hopper's book is good for");
                })
                .thenSucceed();
    }

    /** Offers one item to a side; whether it was handed back. */
    private static boolean offered(IItemHandler side, ItemStack stack) {
        return !net.neoforged.neoforge.items.ItemHandlerHelper.insertItemStacked(side, stack.copy(), false).isEmpty();
    }

    /** A Fortune book gets more out of an ore: twenty-five coal ores give at least that many with it, and forty is far under their mean of 55. */
    @GameTest(template = ARENA, timeoutTicks = 400)
    public static void aFortuneBookGetsMoreOutOfAnOre(GameTestHelper helper) {
        helper.startSequence()
                .thenExecute(() -> {
                    BlockPos.betweenClosed(SPOT.offset(-2, 0, -2), SPOT.offset(2, 0, 2)).forEach(pos -> helper.setBlock(pos, Blocks.COAL_ORE));
                    stand(helper, "break", 1, Blocks.COAL_ORE).setArea(WorldMachineRigs.sheet(2));
                    ((IItemHandlerModifiable) shifter(helper).bookHandler()).setStackInSlot(0, book(helper, Enchantments.FORTUNE, 3));
                })
                .thenIdle(300)
                .thenExecute(() -> {
                    BlockPos.betweenClosed(SPOT.offset(-2, 0, -2), SPOT.offset(2, 0, 2))
                            .forEach(pos -> helper.assertBlockPresent(Blocks.AIR, pos));
                    int coal = WorldMachineRigs.count(shifter(helper).outputHandler(), Items.COAL);
                    helper.assertTrue(coal >= 40, "25 ores gave " + coal + " coal with Fortune III");
                    helper.assertValueEqual(BlockShifterBlockEntity.blocksLeft(shifter(helper).bookHandler().getStackInSlot(0)), 14_311,
                            "the blocks the book is good for");
                })
                .thenSucceed();
    }

    // ------------------------------------------------------------------ what it leaves alone

    /** What holds something of its own, what nothing breaks, water and what the tag names stay where they are. */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void itLeavesWhatItMayNotTake(GameTestHelper helper) {
        List<Block> kept = List.of(Blocks.CHEST, Blocks.BEDROCK, Blocks.SHULKER_BOX, ModBlocks.PHOTOVORE.get(), Blocks.WATER);
        helper.startSequence()
                .thenExecute(() -> {
                    for (int index = 0; index < kept.size(); index++) {
                        helper.setBlock(row(kept.size()).get(index), kept.get(index));
                    }
                    stand(helper, "break", kept.size(), kept.toArray(Block[]::new));
                })
                .thenIdle(ONCE)
                .thenExecute(() -> {
                    for (int index = 0; index < kept.size(); index++) {
                        helper.assertBlockPresent(kept.get(index), row(kept.size()).get(index));
                    }
                    helper.assertValueEqual(WorldMachineRigs.count(shifter(helper).outputHandler()), 0, "what it took");
                    WorldMachineRigs.assertHalt(helper, shifter(helper), Halt.NOTHING_TO_BREAK, "in front of nothing it may take");
                    // A foot of the pylon taken by a machine would leave its ball behind.
                    helper.assertFalse(BlockShifterBlockEntity.mayBreak(ModBlocks.ARC_PYLON.get().defaultBlockState()
                            .setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER)), "an Arc Pylon's upper half is one it may take");
                    helper.assertFalse(shifter(helper).inputHandler().isItemValid(0, ModBlocks.ARC_PYLON.toStack()), "it takes an Arc Pylon to set");
                })
                .thenSucceed();
    }

    /** A door and a tall flower are one item each, in the slots and not on the ground. */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void whatIsTwoBlocksTallComesOutWhole(GameTestHelper helper) {
        BlockPos door = MACHINE.offset(2, 0, 0);
        BlockPos flower = MACHINE.offset(2, 0, 1);
        helper.startSequence()
                .thenExecute(() -> {
                    helper.setBlock(flower.below(), Blocks.DIRT);
                    BlockState lower = Blocks.OAK_DOOR.defaultBlockState();
                    helper.setBlock(door, lower);
                    helper.setBlock(door.above(), lower.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER));
                    DoublePlantBlock.placeAt(helper.getLevel(), Blocks.SUNFLOWER.defaultBlockState(), helper.absolutePos(flower), Block.UPDATE_ALL);
                    helper.assertBlockPresent(Blocks.SUNFLOWER, flower.above());
                    stand(helper, "break", 1, Blocks.OAK_DOOR, Blocks.SUNFLOWER).setArea(new WorkArea(1, 2, 2, 2, 0, 0));
                })
                .thenIdle(ONCE)
                .thenExecute(() -> {
                    for (BlockPos pos : List.of(door, door.above(), flower, flower.above())) {
                        helper.assertBlockPresent(Blocks.AIR, pos);
                    }
                    helper.assertValueEqual(WorldMachineRigs.count(shifter(helper).outputHandler(), Items.OAK_DOOR), 1, "the doors it got");
                    helper.assertValueEqual(WorldMachineRigs.count(shifter(helper).outputHandler(), Items.SUNFLOWER), 1, "the sunflowers it got");
                    WorldMachineRigs.assertNothingLies(helper, MACHINE, 5, "a door and a sunflower taken");
                })
                .thenSucceed();
    }

    /** Full slots: the block stands until there is room, and then goes. */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void withFullSlotsTheBlockStaysAndGoesOnceThereIsRoom(GameTestHelper helper) {
        helper.startSequence()
                .thenExecute(() -> {
                    helper.setBlock(SPOT, Blocks.STONE);
                    stand(helper, "break", 1, Blocks.STONE);
                    WorldMachineRigs.fullButForDirt(shifter(helper).outputHandler());
                })
                .thenIdle(ONCE)
                .thenExecute(() -> {
                    helper.assertBlockPresent(Blocks.STONE, SPOT);
                    WorldMachineRigs.assertHalt(helper, shifter(helper), Halt.NO_ROOM, "with full slots");
                    EnergyBalanceTests.empty(shifter(helper).outputHandler());
                })
                .thenIdle(20)
                .thenExecute(() -> {
                    helper.assertBlockPresent(Blocks.AIR, SPOT);
                    helper.assertValueEqual(WorldMachineRigs.count(shifter(helper).outputHandler(), Items.COBBLESTONE), 1, "the cobblestone it got");
                })
                .thenSucceed();
    }

    // ------------------------------------------------------------------ whom it asks

    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void itBreaksNothingItsPlacerMayNotBreak(GameTestHelper helper) {
        refused(helper, "break");
    }

    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void itPlacesNothingWhereItsPlacerMayNot(GameTestHelper helper) {
        refused(helper, "place");
    }

    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void itSwapsNothingItsPlacerMayNotBreak(GameTestHelper helper) {
        refused(helper, "swap");
    }

    /** A claim that says no to whoever placed it is asked once and not every tick, and the machine says that this is why. */
    private static void refused(GameTestHelper helper, String mode) {
        int[] asked = new int[1];
        List<Runnable> over = new ArrayList<>();
        Block there = mode.equals("place") ? Blocks.AIR : Blocks.STONE;
        helper.startSequence()
                .thenExecute(() -> {
                    ServerPlayer placer = LogicPadTests.testPlayer(helper, "shifter-" + mode);
                    helper.setBlock(SPOT, there);
                    set(WorldMachineRigs.placedBy(helper, placer, ModBlocks.BLOCK_SHIFTER.get(), FLOOR, BlockShifterBlockEntity.class),
                            mode, 1, Blocks.STONE, Blocks.BRICKS);
                    shifter(helper).inputHandler().insertItem(0, new ItemStack(Items.BRICKS, 4), false);
                    over.add(mode.equals("place") ? WorldMachineRigs.onPlace(helper, placer, SPOT, event -> {
                        asked[0]++;
                        event.setCanceled(true);
                    }) : WorldMachineRigs.onBreak(helper, placer, SPOT, event -> {
                        asked[0]++;
                        event.setCanceled(true);
                    }));
                })
                .thenIdle(ONCE)
                .thenExecute(() -> {
                    over.forEach(Runnable::run);
                    helper.assertBlockPresent(there, SPOT);
                    helper.assertValueEqual(asked[0], 1, "how often the claim was asked");
                    helper.assertValueEqual(WorldMachineRigs.count(shifter(helper).inputHandler()), 4, "the bricks in its slots");
                    helper.assertValueEqual(WorldMachineRigs.count(shifter(helper).outputHandler()), 0, "what it took");
                    WorldMachineRigs.assertHalt(helper, shifter(helper), Halt.CLAIMED, "in front of a block that is claimed");
                })
                .thenSucceed();
    }

    /** What its item brings along stays in the item where the claim says no: the diamond does not lie about too. */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void aFullChestItsPlacerMayNotSetSpillsNothing(GameTestHelper helper) {
        List<Runnable> over = new ArrayList<>();
        helper.startSequence()
                .thenExecute(() -> {
                    ServerPlayer placer = LogicPadTests.testPlayer(helper, "shifter-chest");
                    set(WorldMachineRigs.placedBy(helper, placer, ModBlocks.BLOCK_SHIFTER.get(), FLOOR, BlockShifterBlockEntity.class),
                            "place", 1, Blocks.CHEST);
                    ItemStack chest = new ItemStack(Items.CHEST);
                    chest.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(new ItemStack(Items.DIAMOND))));
                    shifter(helper).inputHandler().insertItem(0, chest, false);
                    over.add(WorldMachineRigs.onPlace(helper, placer, SPOT, event -> event.setCanceled(true)));
                })
                .thenIdle(ONCE)
                .thenExecute(() -> {
                    over.forEach(Runnable::run);
                    helper.assertBlockPresent(Blocks.AIR, SPOT);
                    helper.assertValueEqual(helper.getEntities(net.minecraft.world.entity.EntityType.ITEM, SPOT, 6).stream()
                            .map(item -> item.getItem().toString()).toList(), List.of(), "what lies about");
                    ItemStack chest = shifter(helper).inputHandler().getStackInSlot(0);
                    helper.assertValueEqual(chest.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY).copyOne().getItem(),
                            Items.DIAMOND, "what the chest in its slot holds");
                })
                .thenSucceed();
    }

    /** What a box holds that it sets is in the box that stands there, as when a hand sets it. */
    @GameTest(template = ARENA, timeoutTicks = 300)
    public static void aFullBoxItSetsIsStillFull(GameTestHelper helper) {
        helper.startSequence()
                .thenExecute(() -> {
                    IItemHandler slots = stand(helper, "place", 3, Blocks.CHEST, Blocks.SHULKER_BOX, ModBlocks.CRATE.get()).inputHandler();
                    for (Item box : List.of(Items.CHEST, Items.SHULKER_BOX)) {
                        ItemStack full = new ItemStack(box);
                        full.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(new ItemStack(Items.DIAMOND, 5))));
                        slots.insertItem(box == Items.CHEST ? 0 : 1, full, false);
                    }
                    ItemStack crate = ModBlocks.CRATE.toStack();
                    crate.set(ModDataComponents.CRATE.get(), new CrateContents(new ItemStack(Items.DIRT), 500, new ItemStack(Items.DIRT), 1));
                    slots.insertItem(2, crate, false);
                })
                .thenIdle(3 * ONCE)
                .thenExecute(() -> {
                    Map<String, Long> held = new TreeMap<>();
                    for (BlockPos pos : row(3)) {
                        BlockEntity box = helper.getLevel().getBlockEntity(helper.absolutePos(pos));
                        held.put(helper.getBlockState(pos).getBlock().getDescriptionId(), box instanceof CrateBlockEntity crate ? crate.count()
                                : box instanceof Container container ? (long) container.countItem(Items.DIAMOND) : -1L);
                    }
                    helper.assertValueEqual(held, new TreeMap<>(Map.of(Blocks.CHEST.getDescriptionId(), 5L, Blocks.SHULKER_BOX.getDescriptionId(), 5L,
                            ModBlocks.CRATE.get().getDescriptionId(), 500L)), "what the boxes hold that it set");
                })
                .thenSucceed();
    }

    /** A bed out of its slots is asked about as both its halves, and refused it is in the slots still. */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void aBedItsPlacerMayNotSetWholeStaysInItsSlots(GameTestHelper helper) {
        List<Runnable> over = new ArrayList<>();
        helper.startSequence()
                .thenExecute(() -> {
                    ServerPlayer placer = LogicPadTests.testPlayer(helper, "shifter-bed");
                    set(WorldMachineRigs.placedBy(helper, placer, ModBlocks.BLOCK_SHIFTER.get(), FLOOR, BlockShifterBlockEntity.class),
                            "place", 1, Blocks.RED_BED);
                    shifter(helper).inputHandler().insertItem(0, new ItemStack(Items.RED_BED), false);
                    over.add(WorldMachineRigs.onPlace(helper, placer, SPOT, event -> event.setCanceled(
                            event instanceof net.neoforged.neoforge.event.level.BlockEvent.EntityMultiPlaceEvent)));
                })
                .thenIdle(ONCE)
                .thenExecute(() -> {
                    over.forEach(Runnable::run);
                    helper.assertBlockPresent(Blocks.AIR, SPOT);
                    helper.assertValueEqual(WorldMachineRigs.count(shifter(helper).inputHandler()), 1, "beds in its slots");
                    WorldMachineRigs.assertHalt(helper, shifter(helper), Halt.CLAIMED, "with a bed whose head is claimed");
                })
                .thenSucceed();
    }

    /**
     * Every block this game has can be asked how a machine would lay it, facing any way: one that wants to know where
     * its player looks gets an answer, and the server stays up.
     */
    @GameTest(template = ARENA)
    public static void everyBlockCanBeLaidByAMachine(GameTestHelper helper) {
        helper.setBlock(SPOT.below(), Blocks.STONE);
        FakePlayer placer = FakePlayerFactory.getMinecraft(helper.getLevel());
        List<String> threw = new ArrayList<>();
        int asked = 0;
        for (Item item : BuiltInRegistries.ITEM) {
            ItemStack stack = new ItemStack(item);
            if (!BlockShifterBlockEntity.mayPlace(stack)) {
                continue;
            }
            asked++;
            for (Direction facing : Direction.values()) {
                try {
                    LaidByAMachine.state(helper.getLevel(), placer, helper.absolutePos(SPOT), facing, stack, true);
                } catch (RuntimeException e) {
                    threw.add(BuiltInRegistries.ITEM.getKey(item) + " facing " + facing + ": " + e);
                    break;
                }
            }
        }
        helper.assertTrue(asked > 500, "the rig: only " + asked + " blocks were asked");
        helper.assertTrue(threw.isEmpty(), "blocks no machine can lay: " + threw);
        helper.succeed();
    }

    /** Pointed Dripstone asks where its player looks: laid by the machine it stands there, tip up. */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void aShifterLaysPointedDripstone(GameTestHelper helper) {
        helper.startSequence()
                .thenExecute(() -> {
                    helper.setBlock(SPOT.below(), Blocks.STONE);
                    stand(helper, "place", 1, Blocks.POINTED_DRIPSTONE).inputHandler().insertItem(0, new ItemStack(Items.POINTED_DRIPSTONE, 1), false);
                })
                .thenWaitUntil(() -> helper.assertBlockPresent(Blocks.POINTED_DRIPSTONE, SPOT))
                .thenExecute(() -> helper.assertBlockProperty(SPOT, BlockStateProperties.VERTICAL_DIRECTION, Direction.UP))
                .thenSucceed();
    }

    /** A swap whose old block may go and whose new one may not stand: the old one is in the slots once, the new one was not spent. */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void aSwapThatMayBreakAndNotPlaceSpendsNoBlock(GameTestHelper helper) {
        List<Runnable> over = new ArrayList<>();
        helper.startSequence()
                .thenExecute(() -> {
                    ServerPlayer placer = LogicPadTests.testPlayer(helper, "shifter-half");
                    helper.setBlock(SPOT, Blocks.STONE);
                    set(WorldMachineRigs.placedBy(helper, placer, ModBlocks.BLOCK_SHIFTER.get(), FLOOR, BlockShifterBlockEntity.class),
                            "swap", 1, Blocks.STONE, Blocks.BRICKS);
                    shifter(helper).inputHandler().insertItem(0, new ItemStack(Items.BRICKS, 4), false);
                    over.add(WorldMachineRigs.onPlace(helper, placer, SPOT, event -> event.setCanceled(true)));
                })
                .thenIdle(ONCE)
                .thenExecute(() -> {
                    over.forEach(Runnable::run);
                    once(helper, 4);
                })
                .thenSucceed();
    }

    /**
     * The same when the new block cannot stand once the old one is gone: a torch, whose floor
     * another mod took away on the break event. The old block stayed there and was in the slots
     * as well, every half second another one (found reading the code, 2026-12-23).
     */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void aSwapWhoseBlockCannotStandGivesTheOldOneOnce(GameTestHelper helper) {
        List<Runnable> over = new ArrayList<>();
        helper.startSequence()
                .thenExecute(() -> {
                    ServerPlayer placer = LogicPadTests.testPlayer(helper, "shifter-torch");
                    helper.setBlock(SPOT, Blocks.STONE);
                    set(WorldMachineRigs.placedBy(helper, placer, ModBlocks.BLOCK_SHIFTER.get(), FLOOR, BlockShifterBlockEntity.class),
                            "swap", 1, Blocks.STONE, Blocks.TORCH);
                    helper.setBlock(SPOT.below(), Blocks.BRICKS);
                    shifter(helper).inputHandler().insertItem(0, new ItemStack(Items.TORCH, 4), false);
                    over.add(WorldMachineRigs.onBreak(helper, placer, SPOT, event -> helper.setBlock(SPOT.below(), Blocks.AIR)));
                })
                .thenIdle(ONCE)
                .thenExecute(() -> {
                    over.forEach(Runnable::run);
                    helper.assertBlockPresent(Blocks.AIR, SPOT.below());
                    once(helper, 4);
                })
                .thenSucceed();
    }

    private static void once(GameTestHelper helper, int unspent) {
        helper.assertValueEqual(WorldMachineRigs.count(shifter(helper).outputHandler(), Items.COBBLESTONE), 1, "the cobblestone one stone gave");
        helper.assertBlockPresent(Blocks.AIR, SPOT);
        helper.assertValueEqual(WorldMachineRigs.count(shifter(helper).inputHandler()), unspent, "the blocks it did not set");
    }

    /** A block another mod took down while the claim was asked is not in the slots as well, broken or swapped. */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void aBlockSomebodyElseTookMeanwhileIsNotInItsSlotsToo(GameTestHelper helper) {
        List<Runnable> over = new ArrayList<>();
        var steps = helper.startSequence();
        for (String mode : List.of("break", "swap")) {
            int[] taken = new int[1];
            steps.thenExecute(() -> {
                helper.setBlock(MACHINE, Blocks.AIR);
                ServerPlayer placer = LogicPadTests.testPlayer(helper, "shifter-gone");
                helper.setBlock(SPOT, Blocks.STONE);
                set(WorldMachineRigs.placedBy(helper, placer, ModBlocks.BLOCK_SHIFTER.get(), FLOOR, BlockShifterBlockEntity.class),
                        mode, 1, Blocks.STONE, Blocks.BRICKS);
                shifter(helper).inputHandler().insertItem(0, new ItemStack(Items.BRICKS, 4), false);
                over.add(WorldMachineRigs.onBreak(helper, placer, SPOT, event -> {
                    taken[0]++;
                    helper.setBlock(SPOT, Blocks.AIR);
                }));
            }).thenIdle(40).thenExecute(() -> {
                over.forEach(Runnable::run);
                if (taken[0] != 1) {
                    throw new GameTestAssertException("the rig: the block was taken " + taken[0] + " times");
                }
                helper.assertBlockPresent(Blocks.AIR, SPOT);
                helper.assertValueEqual(WorldMachineRigs.count(shifter(helper).outputHandler()), 0, "what it has of a block somebody else took, to " + mode);
                helper.assertValueEqual(WorldMachineRigs.count(shifter(helper).inputHandler()), 4, "the bricks in its slots, to " + mode);
            });
        }
        steps.thenSucceed();
    }

    /**
     * The button goes through the modes one by one, and so do the arrows of the area through the places: what lies between the
     * old setting and the new one is not worked. A setting that stays is, a second later.
     */
    @GameTest(template = ARENA, timeoutTicks = 300)
    public static void aSettingOnlyPassedThroughBreaksNothing(GameTestHelper helper) {
        AreaMachineMenu<?>[] window = new AreaMachineMenu<?>[1];
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        int back = AreaMachineMenu.BUTTON_MODE_BACK;
        int up = AreaMachineMenu.areaButton(3, true, false);
        // Longer than an operation with a kind it knows, and shorter than a setting has to stand.
        int between = 15;
        helper.startSequence()
                .thenExecute(() -> {
                    helper.setBlock(SPOT, Blocks.STONE);
                    window[0] = (AreaMachineMenu<?>) stand(helper, "place", 1, Blocks.STONE).createMenu(1, player.getInventory(), player);
                    press(helper, window[0], player, back);
                    helper.assertValueEqual(shifter(helper).modes().get(shifter(helper).mode()), "break", "the rig: the mode between");
                })
                .thenIdle(between)
                .thenExecute(() -> press(helper, window[0], player, back))
                .thenIdle(ONCE)
                .thenExecute(() -> {
                    helper.assertTrue(helper.getBlockState(SPOT).is(Blocks.STONE), "it broke the stone in a mode the button only passed");
                    WorldMachineRigs.setMode(shifter(helper), "break");
                    shifter(helper).setArea(new WorkArea(1, 1, 1, -1, 2, 0));
                })
                .thenIdle(between)
                .thenExecute(() -> press(helper, window[0], player, up))
                .thenIdle(between)
                .thenExecute(() -> press(helper, window[0], player, up))
                .thenIdle(ONCE)
                .thenExecute(() -> {
                    helper.assertValueEqual(shifter(helper).area(), new WorkArea(1, 1, 1, 1, 2, 0), "the rig: the area beyond the stone");
                    helper.assertTrue(helper.getBlockState(SPOT).is(Blocks.STONE), "it broke the stone in a place the area only passed");
                    press(helper, window[0], player, AreaMachineMenu.areaButton(3, false, false));
                })
                .thenIdle(ONCE)
                .thenExecute(() -> helper.assertTrue(helper.getBlockState(SPOT).isAir(), "it does not break the stone in a setting that stays"))
                .thenSucceed();
    }

    private static void press(GameTestHelper helper, AreaMachineMenu<?> window, ServerPlayer player, int button) {
        helper.assertTrue(window.clickMenuButton(player, button), "the rig: the window takes no press of button " + button);
    }

    /** A mode or an area set anew ends the operation under way, and with it what it was learning. */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void whatItWasLearningEndsWithTheOperation(GameTestHelper helper) {
        helper.startSequence()
                .thenExecute(() -> {
                    helper.setBlock(SPOT, Blocks.STONE);
                    stand(helper, "break", 1);
                })
                .thenWaitUntil(() -> helper.assertTrue(shifter(helper).isLearning(), "the rig: it learns a kind"))
                .thenExecute(() -> {
                    WorldMachineRigs.setMode(shifter(helper), "place");
                    helper.assertTrue(!shifter(helper).isLearning(), "in another mode it still says that it learns a kind");
                })
                .thenSucceed();
    }

    /** One that another mod picks up with all that is in it and sets down elsewhere went on at the place it had come from. */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void aMachineCarriedElsewhereLeavesItsOldPlaceAlone(GameTestHelper helper) {
        BlockPos elsewhere = new BlockPos(8, 2, 8);
        helper.startSequence()
                .thenExecute(() -> {
                    helper.setBlock(SPOT, Blocks.STONE);
                    stand(helper, "break", 1);
                })
                .thenWaitUntil(() -> helper.assertTrue(shifter(helper).batch() > 0, "the rig: it is at work"))
                .thenExecute(() -> {
                    var level = helper.getLevel();
                    var saved = shifter(helper).saveWithFullMetadata(level.registryAccess());
                    BlockState state = helper.getBlockState(MACHINE);
                    level.removeBlockEntity(helper.absolutePos(MACHINE));
                    helper.setBlock(MACHINE, Blocks.AIR);
                    helper.setBlock(elsewhere, state);
                    level.setBlockEntity(net.minecraft.world.level.block.entity.BlockEntity.loadStatic(
                            helper.absolutePos(elsewhere), state, saved, level.registryAccess()));
                })
                .thenIdle(80)
                .thenExecute(() -> {
                    helper.assertTrue(EnergyBalanceTests.at(helper, elsewhere, BlockShifterBlockEntity.class).energyStorage().stored() > 0,
                            "the rig: it has power where it stands now");
                    helper.assertBlockPresent(Blocks.STONE, SPOT);
                })
                .thenSucceed();
    }

    /**
     * No item is ever lost, the bucket included: a bucket of powder snow lays its block, and the empty
     * bucket comes back as it comes back to a hand, whichever way the block was laid. With no room for the
     * bucket nothing is laid.
     */
    @GameTest(template = ARENA, timeoutTicks = 400)
    public static void aBucketThatLaysABlockComesBackEmpty(GameTestHelper helper) {
        ItemStack bucket = new ItemStack(Items.POWDER_SNOW_BUCKET);
        helper.startSequence()
                .thenExecute(() -> {
                    BlockShifterBlockEntity shifter = stand(helper, "place", 1, Blocks.POWDER_SNOW, Blocks.STONE);
                    helper.assertTrue(shifter.inputHandler().insertItem(0, bucket.copy(), false).isEmpty(), "a Powder Snow Bucket does not go in");
                })
                .thenExecuteFor(ONCE, () -> WorldMachineRigs.power(shifter(helper)))
                .thenExecute(() -> {
                    helper.assertBlockPresent(Blocks.POWDER_SNOW, SPOT);
                    handedBack(helper, "laid into the air", 1);
                    // The same over a block that has to go first.
                    helper.setBlock(SPOT, Blocks.STONE);
                    set(shifter(helper), "swap", 1, Blocks.POWDER_SNOW, Blocks.STONE);
                    shifter(helper).inputHandler().insertItem(0, bucket.copy(), false);
                })
                .thenExecuteFor(ONCE, () -> WorldMachineRigs.power(shifter(helper)))
                .thenExecute(() -> {
                    helper.assertBlockPresent(Blocks.POWDER_SNOW, SPOT);
                    handedBack(helper, "swapped for a stone", 2);
                    // No room for the bucket: the snow waits in its slot.
                    helper.setBlock(SPOT, Blocks.AIR);
                    set(shifter(helper), "place", 1, Blocks.POWDER_SNOW, Blocks.STONE);
                    EnergyBalanceTests.empty(shifter(helper).outputHandler());
                    EnergyBalanceTests.fill(shifter(helper).outputHandler(), Items.DIRT);
                    shifter(helper).inputHandler().insertItem(0, bucket.copy(), false);
                })
                .thenExecuteFor(ONCE, () -> WorldMachineRigs.power(shifter(helper)))
                .thenExecute(() -> {
                    helper.assertBlockPresent(Blocks.AIR, SPOT);
                    helper.assertTrue(shifter(helper).inputHandler().getStackInSlot(0).is(Items.POWDER_SNOW_BUCKET), "the full bucket waits in its slot");
                    WorldMachineRigs.assertHalt(helper, shifter(helper), Halt.NO_ROOM, "with no room for the bucket");
                    EnergyBalanceTests.empty(shifter(helper).outputHandler());
                })
                .thenExecuteFor(ONCE, () -> WorldMachineRigs.power(shifter(helper)))
                .thenExecute(() -> {
                    helper.assertBlockPresent(Blocks.POWDER_SNOW, SPOT);
                    handedBack(helper, "laid once there was room", 1);
                })
                .thenSucceed();
    }

    private static void handedBack(GameTestHelper helper, String when, int buckets) {
        BlockShifterBlockEntity shifter = shifter(helper);
        helper.assertTrue(shifter.inputHandler().getStackInSlot(0).isEmpty(), "the full bucket is used up, " + when);
        helper.assertValueEqual(WorldMachineRigs.count(shifter.outputHandler(), Items.BUCKET), buckets, "empty buckets in its slots, " + when);
    }

    /** The head of a piston that is out is no block of its own: it goes with its piston, into the slots, or stays with one outside the area. */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void aPistonThatIsOutIsTakenWholeOrLeft(GameTestHelper helper) {
        BlockPos inside = MACHINE.offset(2, 0, 0);
        BlockPos below = MACHINE.offset(2, -1, 1);
        BlockState base = Blocks.PISTON.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP)
                .setValue(BlockStateProperties.EXTENDED, true);
        BlockState head = Blocks.PISTON_HEAD.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP);
        helper.startSequence()
                .thenExecute(() -> {
                    for (BlockPos pos : List.of(inside, below)) {
                        helper.setBlock(pos.east(), Blocks.REDSTONE_BLOCK);
                        helper.setBlock(pos, base);
                        helper.setBlock(pos.above(), head);
                    }
                    helper.assertBlockPresent(Blocks.PISTON_HEAD, below.above());
                    stand(helper, "break", 1, Blocks.PISTON, Blocks.PISTON_HEAD).setArea(new WorkArea(1, 2, 2, 2, 0, 0));
                })
                .thenIdle(ONCE * 2)
                .thenExecute(() -> {
                    WorldMachineRigs.assertNothingLies(helper, MACHINE, 6, "one piston in the area and one with its head in it");
                    helper.assertBlockPresent(Blocks.AIR, inside);
                    helper.assertBlockPresent(Blocks.AIR, inside.above());
                    helper.assertValueEqual(WorldMachineRigs.count(shifter(helper).outputHandler(), Items.PISTON), 1, "the pistons in the slots");
                    helper.assertBlockPresent(Blocks.PISTON, below);
                    helper.assertBlockPresent(Blocks.PISTON_HEAD, below.above());
                })
                .thenSucceed();
    }
}
