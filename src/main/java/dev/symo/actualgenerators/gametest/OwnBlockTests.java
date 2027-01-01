package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.gametest.ForeignInventories.Flasks;
import dev.symo.actualgenerators.gametest.ForeignInventories.Tanks;
import dev.symo.actualgenerators.item.FilterItem;
import dev.symo.actualgenerators.logistics.ChemicalStore;
import dev.symo.actualgenerators.logistics.Distribution;
import dev.symo.actualgenerators.logistics.FilterContents;
import dev.symo.actualgenerators.logistics.FilterTerms;
import dev.symo.actualgenerators.logistics.LinkTransfer;
import dev.symo.actualgenerators.logistics.PadChannel;
import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.logistics.SlotList;
import dev.symo.actualgenerators.machine.Movers;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.storage.LayeredTank;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Container;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import static dev.symo.actualgenerators.gametest.ForeignInventoryTests.behindAPad;
import static dev.symo.actualgenerators.gametest.ForeignInventoryTests.onTheFloor;
import static dev.symo.actualgenerators.gametest.ForeignInventoryTests.topPad;
import static dev.symo.actualgenerators.gametest.ForeignInventoryTests.topTier;
import static dev.symo.actualgenerators.gametest.LogicPadTests.ITEMS;
import static dev.symo.actualgenerators.gametest.LogicPadTests.NEAR;
import static dev.symo.actualgenerators.gametest.LogicPadTests.NEAR_PAD;
import static dev.symo.actualgenerators.gametest.LogicPadTests.SOURCE;
import static dev.symo.actualgenerators.gametest.LogicPadTests.SOURCE_PAD;
import static dev.symo.actualgenerators.gametest.LogicPadTests.face;
import static dev.symo.actualgenerators.gametest.LogicPadTests.items;

/**
 * Several pads on one block that send to each other: whatever kind of block it is, what lies where one of them would
 * put it stays there. Before 2026-12-27 a bottle in a brewing stand, a book on a shelf and a furnace's coal went
 * round for ever, for a fee a time.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class OwnBlockTests {
    private static final String PLATFORM = "platform";
    private static final BlockPos EAST_PAD = SOURCE.east();
    private static final BlockPos MIDDLE = new BlockPos(2, 2, 2);

    private OwnBlockTests() {
    }

    /** A pad beside the source block, whose face is the block's east side. */
    private static PadFace eastPad(GameTestHelper helper) {
        LogicPadTests.pad(helper, EAST_PAD, Direction.WEST);
        return face(helper, EAST_PAD, Direction.WEST);
    }

    private static int sendItems(GameTestHelper helper, IItemHandler source, List<PadFace> receivers) {
        return LinkTransfer.moveItems(items(helper, SOURCE_PAD), Distribution.NEAREST_FIRST, source, receivers, ITEMS, 64);
    }

    private static String contents(IItemHandler store) {
        List<String> held = new ArrayList<>();
        for (int slot = 0; slot < store.getSlots(); slot++) {
            if (!store.getStackInSlot(slot).isEmpty()) {
                held.add(slot + ": " + store.getStackInSlot(slot));
            }
        }
        return String.join(", ", held);
    }

    private static void fastest(GameTestHelper helper, PadFace pad) {
        ItemStack left = pad.upgradeHandler().insertItem(PadFace.SLOT_TIER, ModItems.ULTIMATE_TIER_UPGRADE.toStack(), false);
        helper.assertTrue(left.isEmpty(), "the rig: the tier goes into the pad");
    }

    /** The pad takes tuff, into these slots of the block. */
    private static void onlySlots(PadFace pad, String slots) {
        ItemStack filter = ModItems.FILTER.toStack();
        FilterItem.setContents(filter, FilterContents.EMPTY.add(FilterContents.Entry.ofItem(new ItemStack(Items.TUFF))
                .withTerms(FilterTerms.NONE.withSlots(SlotList.parse(slots)))));
        pad.filterHandler().setStackInSlot(PadFace.filterSlot(ITEMS, TransferKind.ITEM), filter);
    }

    private static int total(IItemHandler store) {
        int held = 0;
        for (int slot = 0; slot < store.getSlots(); slot++) {
            held += store.getStackInSlot(slot).getCount();
        }
        return held;
    }

    /** One block of the game, what lies in which of its slots, and that nothing of it moves between two pads on it. */
    @GameTest(template = PLATFORM)
    public static void whatFillsASlotOfItsOwnStaysInIt(GameTestHelper helper) {
        record Rig(Block block, int slot, ItemStack thing) {
        }
        List<Rig> rigs = List.of(
                new Rig(Blocks.BREWING_STAND, 0, new ItemStack(Items.POTION)),
                new Rig(Blocks.CHISELED_BOOKSHELF, 2, new ItemStack(Items.BOOK)),
                new Rig(Blocks.FURNACE, 1, new ItemStack(Items.COAL, 5)),
                new Rig(Blocks.FURNACE, 1, new ItemStack(Items.COAL, 64)),
                new Rig(Blocks.BARREL, 9, new ItemStack(Items.TUFF, 64)),
                new Rig(Blocks.DISPENSER, 4, new ItemStack(Items.TUFF, 3)),
                new Rig(Blocks.HOPPER, 1, new ItemStack(Items.IRON_PICKAXE)),
                new Rig(Blocks.SHULKER_BOX, 13, new ItemStack(Items.ENDER_PEARL, 16)));
        List<String> wrong = new ArrayList<>();
        for (Rig rig : rigs) {
            for (Direction out : Direction.values()) {
                helper.setBlock(MIDDLE, rig.block());
                Container block = helper.getBlockEntity(MIDDLE);
                block.setItem(rig.slot(), rig.thing().copy());
                List<PadFace> others = new ArrayList<>();
                for (Direction side : Direction.values()) {
                    LogicPadTests.pad(helper, MIDDLE.relative(side), side.getOpposite());
                    if (side != out) {
                        others.add(face(helper, MIDDLE.relative(side), side.getOpposite()));
                    }
                }
                PadFace sender = face(helper, MIDDLE.relative(out), out.getOpposite());
                fastest(helper, sender);
                int moved = 0;
                for (int send = 0; send < 4 && sender.targetItems() != null; send++) {
                    moved += LinkTransfer.moveItems(sender.link(ITEMS, TransferKind.ITEM), Distribution.NEAREST_FIRST, sender.targetItems(), others, ITEMS, 64);
                }
                String lies = ItemStack.matches(block.getItem(rig.slot()), rig.thing()) ? "stays" : "is gone from its slot";
                if (moved != 0 || !lies.equals("stays")) {
                    wrong.add(rig.thing() + " in " + BuiltInRegistries.BLOCK.getKey(rig.block()).getPath() + ", taken out " + out + ": " + moved + " moved, " + lies);
                }
                block.clearContent();
                for (Direction side : Direction.values()) {
                    helper.setBlock(MIDDLE.relative(side), Blocks.AIR);
                }
                helper.setBlock(MIDDLE, Blocks.AIR);
            }
        }
        helper.assertTrue(wrong.isEmpty(), "sent by a block's pads from its slot into the same block: " + wrong);
        helper.succeed();
    }

    /**
     * Two pads that fill different slots of one chest with the same thing: it goes to the slots of either and stays
     * there. Of two that differ in Priority the higher one's slots are filled out of the lower one's, and not back.
     */
    @GameTest(template = PLATFORM)
    public static void aChestsPadsDoNotTakeFromEachOthersSlots(GameTestHelper helper) {
        helper.setBlock(SOURCE, Blocks.BARREL);
        LogicPadTests.pad(helper, SOURCE_PAD, Direction.NORTH);
        topTier(helper, SOURCE_PAD);
        PadFace one = topPad(helper);
        PadFace two = eastPad(helper);
        onlySlots(one, "1-2");
        onlySlots(two, "4-5");
        Container barrel = helper.getBlockEntity(SOURCE);
        barrel.setItem(10, new ItemStack(Items.TUFF, 32));
        IItemHandler source = face(helper, SOURCE_PAD).targetItems();
        helper.assertValueEqual(sendItems(helper, source, List.of(one, two)), 32, "tuff sent out of a slot neither names");
        for (List<PadFace> receivers : List.of(List.of(one, two), List.of(two, one))) {
            helper.assertValueEqual(sendItems(helper, source, receivers), 0, "tuff sent from the one pad's slots to the other's");
        }
        helper.assertValueEqual(contents(source), "0: 32 minecraft:tuff", "what lies in the barrel");
        two.link(ITEMS, TransferKind.ITEM).setPriority(1);
        for (int send = 1; send <= 3; send++) {
            helper.assertValueEqual(sendItems(helper, source, List.of(two, one)), send == 1 ? 32 : 0, "tuff sent when the other pad has the higher priority, send " + send);
        }
        helper.assertValueEqual(contents(source), "3: 32 minecraft:tuff", "what lies in the barrel with the higher priority on the other pad");
        helper.succeed();
    }

    /** What lies in the place a pad has for it goes on when its Filter names another place. */
    @GameTest(template = PLATFORM)
    public static void aFilterThatNamesOtherSlotsMovesWhatLiesInTheOld(GameTestHelper helper) {
        helper.setBlock(SOURCE, Blocks.BARREL);
        LogicPadTests.pad(helper, SOURCE_PAD, Direction.NORTH);
        topTier(helper, SOURCE_PAD);
        PadFace own = topPad(helper);
        onlySlots(own, "1");
        Container barrel = helper.getBlockEntity(SOURCE);
        barrel.setItem(10, new ItemStack(Items.TUFF, 32));
        IItemHandler source = face(helper, SOURCE_PAD).targetItems();
        helper.assertValueEqual(sendItems(helper, source, List.of(own)), 32, "the rig: tuff sent into the first slot");
        helper.assertValueEqual(sendItems(helper, source, List.of(own)), 0, "the rig: and it stays there");
        onlySlots(own, "4");
        helper.assertValueEqual(sendItems(helper, source, List.of(own)), 32, "tuff sent into the fourth slot once the Filter names that one");
        helper.assertValueEqual(contents(source), "3: 32 minecraft:tuff", "what lies in the barrel");
        helper.succeed();
    }

    /** A block that shows copies of what it holds gives no sign of which slot is which: each stack moves once at the most, whichever pads send. */
    @GameTest(template = PLATFORM)
    public static void aBlockThatShowsCopiesComesToRest(GameTestHelper helper) {
        ItemStackHandler block = new ItemStackHandler(6);
        block.setStackInSlot(0, new ItemStack(Items.TUFF, 64));
        block.setStackInSlot(3, new ItemStack(Items.DIRT, 20));
        behindAPad(helper, SOURCE, new SideOfSlots(block));
        IItemHandler shelves = new SideOfSlots(block);
        topTier(helper, SOURCE_PAD);
        PadFace alsoSends = eastPad(helper);
        fastest(helper, alsoSends);
        List<PadFace> itself = List.of(topPad(helper));
        for (int send = 0; send < 6; send++) {
            sendItems(helper, shelves, itself);
            LinkTransfer.moveItems(alsoSends.link(ITEMS, TransferKind.ITEM), Distribution.NEAREST_FIRST, shelves, itself, ITEMS, 64);
        }
        String rests = contents(shelves);
        for (int send = 0; send < 3; send++) {
            helper.assertValueEqual(sendItems(helper, shelves, itself)
                    + LinkTransfer.moveItems(alsoSends.link(ITEMS, TransferKind.ITEM), Distribution.NEAREST_FIRST, shelves, itself, ITEMS, 64), 0,
                    "items still moved by two pads after six sends each");
        }
        helper.assertValueEqual(contents(shelves), rests, "what lies in the block, three sends later");
        helper.assertValueEqual(total(shelves), 84, "items in the block");
        helper.succeed();
    }

    /**
     * A block whose slots change in number (a storage with one more chest on it) is one store all the while: what its pads know
     * of its slots does not pile up with every number it ever had.
     */
    @GameTest(template = PLATFORM)
    public static void whatAPadKnowsOfItsOwnBlockDoesNotPileUp(GameTestHelper helper) {
        final class Growing extends ItemStackHandler {
            private Growing() {
                super(20);
            }

            private void grow() {
                NonNullList<ItemStack> more = NonNullList.withSize(stacks.size() + 1, ItemStack.EMPTY);
                for (int slot = 0; slot < stacks.size(); slot++) {
                    more.set(slot, stacks.get(slot));
                }
                stacks = more;
            }
        }
        Growing block = behindAPad(helper, SOURCE, new Growing());
        List<Item> things = List.of(Items.TUFF, Items.DIRT, Items.STONE, Items.SAND, Items.GRAVEL, Items.COAL, Items.STICK, Items.CLAY, Items.FLINT, Items.BONE);
        for (int slot = 0; slot < things.size(); slot++) {
            block.setStackInSlot(slot, new ItemStack(things.get(slot), 5));
        }
        topTier(helper, SOURCE_PAD);
        PadFace itself = topPad(helper);
        PadChannel knows = itself.link(ITEMS, TransferKind.ITEM);
        long nothing = MachineMemoryTests.bytesOf(knows);
        int moved = 0;
        long[] kept = new long[2];
        for (int look = 0; look < kept.length; look++) {
            for (int send = 0; send < 30; send++) {
                moved += sendItems(helper, block, List.of(itself));
                block.grow();
            }
            kept[look] = MachineMemoryTests.bytesOf(knows);
        }
        helper.assertValueEqual(moved, 0, "the rig: items moved within the block");
        helper.assertTrue(kept[0] > nothing + 1_000, "the rig: the pad keeps " + kept[0] + " bytes, and " + nothing + " before it sent");
        helper.assertTrue(kept[1] < kept[0] + 1_000, "a pad knew " + kept[0] + " bytes of its block after thirty numbers of slots and "
                + kept[1] + " after sixty");
        helper.succeed();
    }

    /**
     * A block that sends to itself and to another one empties into the other, whichever comes first and however the send is
     * spread: what stays where it is does not end the send, nor a later one, once the other has room again. In which order
     * the two are asked is nobody's promise.
     */
    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void whatStaysInItsOwnBlockStillGoesToAnother(GameTestHelper helper) {
        PadFace own = topPad(helper);
        LogicPadTests.pad(helper, NEAR_PAD, Direction.NORTH);
        PadFace other = face(helper, NEAR_PAD);
        for (Distribution spread : Distribution.values()) {
            for (List<PadFace> receivers : List.of(List.of(own, other), List.of(other, own))) {
                String rig = spread + ", its own block " + (receivers.getFirst() == own ? "first" : "last");
                ItemStackHandler from = behindAPad(helper, SOURCE, new ItemStackHandler(9));
                ItemStackHandler to = ForeignInventories.install(helper, NEAR, new ItemStackHandler(9));
                topTier(helper, SOURCE_PAD);
                from.setStackInSlot(4, new ItemStack(Items.TUFF, 48));
                Tanks tank = new Tanks(4_000, new FluidStack(Fluids.WATER, 3_000), FluidStack.EMPTY);
                Tanks far = new Tanks(4_000, FluidStack.EMPTY, FluidStack.EMPTY);
                for (int send = 0; send < 12; send++) {
                    LinkTransfer.moveItems(items(helper, SOURCE_PAD), spread, from, receivers, ITEMS, 64);
                }
                helper.assertValueEqual(total(from) + "/" + total(to), "0/48", rig + ": tuff in the block and in the other");
                ForeignInventories.install(helper, SOURCE, tank);
                ForeignInventories.install(helper, NEAR, new Tanks(1_000, new FluidStack(Fluids.LAVA, 1_000)));
                for (int send = 0; send < 26; send++) {
                    if (send == 2) {
                        helper.assertValueEqual(tank.total(), 3_000L, rig + ": water in the block while the other is full");
                        ForeignInventories.install(helper, NEAR, far);
                    }
                    LinkTransfer.moveFluid(face(helper, SOURCE_PAD).link(ITEMS, TransferKind.FLUID), spread, tank, receivers, ITEMS, 1_000, null);
                }
                helper.assertValueEqual(tank.total() + "/" + far.total(), "0/3000", rig + ": water in the block and in the other");
                helper.setBlock(SOURCE_PAD, Blocks.AIR);
            }
        }
        helper.succeed();
    }

    /** The slot says it would take one back and then does not: that one is somewhere, in the block or on the floor. */
    @GameTest(template = PLATFORM)
    public static void nothingIsLostToASlotThatBreaksItsWord(GameTestHelper helper) {
        ItemStackHandler liar = behindAPad(helper, SOURCE, new ItemStackHandler(3) {
            @Override
            public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
                return slot == 0 && !simulate ? stack : super.insertItem(slot, stack, simulate);
            }
        });
        liar.setStackInSlot(0, new ItemStack(Items.TUFF, 64));
        topTier(helper, SOURCE_PAD);
        List<PadFace> itself = List.of(topPad(helper));
        for (int send = 1; send <= 3; send++) {
            sendItems(helper, liar, itself);
            helper.assertValueEqual(total(liar) + onTheFloor(helper, Items.TUFF), 64, "tuff in the block and on the floor after send " + send);
        }
        helper.succeed();
    }

    /** A store that is a list: a place for each stack it holds, with a free one behind them or without, and an error for any other. */
    record Listed(List<ItemStack> held, boolean free) implements IItemHandler {
        static Listed of(boolean free, ItemStack... stacks) {
            return new Listed(new ArrayList<>(List.of(stacks)), free);
        }

        @Override
        public int getSlots() {
            return held.size() + (free ? 1 : 0);
        }

        private boolean isFree(int slot) {
            return free && slot == held.size();
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return isFree(slot) ? ItemStack.EMPTY : held.get(slot);
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            ItemStack there = getStackInSlot(slot);
            if (stack.isEmpty() || !there.isEmpty() && !ItemStack.isSameItemSameComponents(there, stack)) {
                return stack;
            }
            int taken = Math.min(stack.getCount(), stack.getMaxStackSize() - there.getCount());
            if (!simulate && taken > 0) {
                if (there.isEmpty()) {
                    held.add(stack.copyWithCount(taken));
                } else {
                    there.grow(taken);
                }
            }
            return stack.copyWithCount(stack.getCount() - taken);
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            ItemStack there = getStackInSlot(slot);
            ItemStack out = there.copyWithCount(Math.min(amount, there.getCount()));
            if (!simulate) {
                there.shrink(out.getCount());
                held.removeIf(ItemStack::isEmpty);
            }
            return out;
        }

        @Override
        public int getSlotLimit(int slot) {
            return 64;
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return true;
        }
    }

    /**
     * What a pad asked its filters about can be gone from its place before the second receiver has its turn: out of a list, whose
     * first receiver broke its word, and out of a store that sorts itself as something leaves. What lies there by then is sent to
     * nobody. Mutation: {@code hand} without {@code isSameItemSameComponents}.
     */
    @GameTest(template = PLATFORM)
    public static void whatMovedIntoThePlaceIsNotSent(GameTestHelper helper) {
        BlockPos second = new BlockPos(4, 1, 1);
        behindAPad(helper, SOURCE, new ItemStackHandler(1));
        topTier(helper, SOURCE_PAD);
        PadFace pad = face(helper, SOURCE_PAD);
        pad.filterHandler().setStackInSlot(PadFace.filterSlot(ITEMS, TransferKind.ITEM), StoreRigs.only(Items.IRON_INGOT));
        ItemStackHandler sorted = new ItemStackHandler(3) {
            @Override
            protected void onContentsChanged(int slot) {
                stacks.sort(Comparator.comparingInt(ItemStack::getCount).reversed());
            }
        };
        sorted.setStackInSlot(0, new ItemStack(Items.IRON_INGOT, 64));
        sorted.setStackInSlot(1, new ItemStack(Items.DIRT, 40));
        Listed list = Listed.of(true, new ItemStack(Items.IRON_INGOT, 64), new ItemStack(Items.DIRT, 40));
        ItemStackHandler breaksItsWord = new ItemStackHandler(9) {
            @Override
            public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
                return simulate ? super.insertItem(slot, stack, true) : stack;
            }
        };
        Map<String, String> wrong = new TreeMap<>();
        for (IItemHandler store : List.of(list, sorted)) {
            ItemStackHandler first = behindAPad(helper, NEAR, store == list ? breaksItsWord : new ItemStackHandler(9));
            ItemStackHandler other = behindAPad(helper, second, new ItemStackHandler(9));
            List<PadFace> receivers = List.of(face(helper, NEAR_PAD), face(helper, second.south()));
            for (int send = 0; send < 8; send++) {
                LinkTransfer.moveItems(items(helper, SOURCE_PAD), store == list ? Distribution.NEAREST_FIRST : Distribution.EVEN_SPLIT, store, receivers, ITEMS, 64);
            }
            int sent = total(first) + total(other);
            boolean dirtSent = (contents(first) + contents(other)).contains("dirt");
            // Out of the list nothing goes at all: whoever asks first says yes to it, never takes it, and has it put somewhere else.
            if (dirtSent || total(store) + sent != 104 || store == sorted && sent != 64) {
                wrong.put(store == list ? "a list" : "a store that sorts itself", "left " + contents(store) + ", sent " + contents(first) + " and " + contents(other));
            }
        }
        helper.assertTrue(wrong.isEmpty(), "a pad that sends iron alone, out of a store whose things change places: " + wrong);
        helper.succeed();
    }

    /**
     * A store of another mod may be a list, whose last place goes with what lay in it and which throws where it is asked for
     * one it has not: an error there ends the server. Every way a send and a machine go through such a store, its own pads included.
     */
    @GameTest(template = PLATFORM)
    public static void aListForAStoreIsNotAskedPastItsEnd(GameTestHelper helper) {
        PadFace own = eastPad(helper);
        behindAPad(helper, SOURCE, new ItemStackHandler(1));
        behindAPad(helper, NEAR, new ItemStackHandler(1));
        PadFace other = face(helper, NEAR_PAD);
        topTier(helper, SOURCE_PAD);
        Map<String, String> wrong = new TreeMap<>();
        for (int rig = 0; rig < 2 * 2 * 2 * 2 * Distribution.values().length * 5; rig++) {
            boolean free = rig % 2 == 0;
            boolean copies = rig / 2 % 2 == 0;
            boolean seenAsCopies = rig / 4 % 2 == 0;
            boolean listToo = rig / 8 % 2 == 0;
            Distribution spread = Distribution.values()[rig / 16 % Distribution.values().length];
            int way = rig / 16 / Distribution.values().length;
            Listed list = Listed.of(free, new ItemStack(Items.TUFF, 40), new ItemStack(Items.TUFF, 1), new ItemStack(Items.DIRT, 20), new ItemStack(Items.TUFF, 10));
            IItemHandler from = copies ? new SideOfSlots(list) : list;
            ForeignInventories.install(helper, SOURCE, seenAsCopies ? new SideOfSlots(list) : from);
            IItemHandler to = ForeignInventories.install(helper, NEAR, listToo ? Listed.of(true) : new ItemStackHandler(9));
            String what = (free ? "with" : "without") + " a free place, way " + way;
            try {
                for (int send = 0; send < 8; send++) {
                    switch (way) {
                        case 0 -> LinkTransfer.moveItems(items(helper, SOURCE_PAD), spread, from, List.of(own), ITEMS, 64);
                        case 1 -> LinkTransfer.moveItems(items(helper, SOURCE_PAD), spread, from, List.of(own, other), ITEMS, 64);
                        case 2 -> LinkTransfer.moveItems(items(helper, SOURCE_PAD), spread, from, List.of(other, own), ITEMS, 64);
                        case 3 -> Movers.pushItems(from, to);
                        default -> Movers.pullItems(to, from, left -> helper.fail("a pull lays " + left + " on the floor"));
                    }
                    int there = total(list) + total(to) + onTheFloor(helper, Items.TUFF) + onTheFloor(helper, Items.DIRT);
                    if (there != 71) {
                        wrong.putIfAbsent("count", there + " of 71 things " + what);
                    }
                }
            } catch (IndexOutOfBoundsException asked) {
                StackTraceElement at = Arrays.stream(asked.getStackTrace()).filter(frame -> frame.getClassName().contains(".actualgenerators.")
                        && !frame.getClassName().contains(".gametest.")).findFirst().orElseThrow();
                wrong.putIfAbsent(at.getMethodName(), at.getMethodName() + ":" + at.getLineNumber() + " " + asked.getMessage() + " " + what);
            }
            helper.killAllEntitiesOfClass(ItemEntity.class);
        }
        helper.assertTrue(wrong.isEmpty(), "a list for a store: " + wrong.values());
        helper.succeed();
    }

    /** Slots seen through another object, as copies: a block shows itself so that makes a view for each of its sides. */
    private record SideOfSlots(IItemHandler block) implements IItemHandler {
        @Override
        public int getSlots() {
            return block.getSlots();
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return block.getStackInSlot(slot).copy();
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            return block.insertItem(slot, stack, simulate);
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return block.extractItem(slot, amount, simulate);
        }

        @Override
        public int getSlotLimit(int slot) {
            return block.getSlotLimit(slot);
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return block.isItemValid(slot, stack);
        }
    }

    /** One tank seen through another object, for the same reason. */
    private record SideOfTanks(IFluidHandler block) implements IFluidHandler {
        @Override
        public int getTanks() {
            return block.getTanks();
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            return block.getFluidInTank(tank).copy();
        }

        @Override
        public int getTankCapacity(int tank) {
            return block.getTankCapacity(tank);
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            return block.isFluidValid(tank, stack);
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            return block.fill(resource, action);
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            return block.drain(resource, action);
        }

        @Override
        public FluidStack drain(int most, FluidAction action) {
            return block.drain(most, action);
        }
    }

    private record SideOfFlasks(ChemicalStore block, int[] taken) implements ChemicalStore {
        @Override
        public int tanks() {
            return block.tanks();
        }

        @Override
        public @Nullable ResourceLocation chemicalIn(int tank) {
            return block.chemicalIn(tank);
        }

        @Override
        public long amountIn(int tank) {
            return block.amountIn(tank);
        }

        @Override
        public boolean isFor(int tank, ResourceLocation chemical) {
            return block.isFor(tank, chemical);
        }

        @Override
        public boolean takes(int tank, ResourceLocation chemical) {
            return block.takes(tank, chemical);
        }

        @Override
        public long insert(ResourceLocation chemical, long amount, boolean simulate) {
            return block.insert(chemical, amount, simulate);
        }

        @Override
        public long extract(ResourceLocation chemical, long amount, boolean simulate) {
            taken[0] += simulate ? 0 : 1;
            return block.extract(chemical, amount, simulate);
        }
    }

    /** A tank that is one more object at each of its sides is still one tank: nothing is sent out of it into itself, and after the first try it is left alone. */
    @GameTest(template = PLATFORM)
    public static void aTankIsNotSentIntoItselfThroughAnotherSide(GameTestHelper helper) {
        Tanks tank = behindAPad(helper, SOURCE, new Tanks(4_000, new FluidStack(Fluids.WATER, 3_000)));
        topTier(helper, SOURCE_PAD);
        List<PadFace> itself = List.of(topPad(helper));
        for (int send = 1; send <= 3; send++) {
            helper.assertValueEqual(LinkTransfer.moveFluid(face(helper, SOURCE_PAD).link(ITEMS, TransferKind.FLUID), Distribution.NEAREST_FIRST,
                    new SideOfTanks(tank), itself, ITEMS, 1_000, null), 0, "water sent out of a tank into the same one, send " + send);
        }
        helper.assertValueEqual(tank.total(), 3_000L, "water in it");
        Flasks flask = ForeignInventories.install(helper, SOURCE, new Flasks(1, 4_000, 256).with(0, ForeignInventories.GAS, 3_000));
        SideOfFlasks side = new SideOfFlasks(flask, new int[1]);
        for (int send = 1; send <= 3; send++) {
            helper.assertValueEqual(LinkTransfer.moveChemical(face(helper, SOURCE_PAD).link(ITEMS, TransferKind.CHEMICAL), Distribution.NEAREST_FIRST,
                    side, itself, ITEMS, 1_000, 1, null), 0L, "a chemical sent out of a tank into the same one, send " + send);
        }
        helper.assertValueEqual(flask.amountOf(ForeignInventories.GAS), 3_000L, "the chemical in it");
        helper.assertValueEqual(side.taken()[0], 1, "times it was taken out, to find out that it comes back");
        flask.with(0, ForeignInventories.GAS, 3_500);
        LinkTransfer.moveChemical(face(helper, SOURCE_PAD).link(ITEMS, TransferKind.CHEMICAL), Distribution.NEAREST_FIRST, side, itself, ITEMS, 1_000, 1, null);
        helper.assertValueEqual(side.taken()[0], 2, "times it was taken out once there is more of it");
        helper.succeed();
    }

    /** Two fluids of one weight change places in a tank of layers when the lower one is taken out and put back: that is no send either. */
    @GameTest(template = PLATFORM)
    public static void fluidsOfOneWeightDoNotSwapPlacesForEver(GameTestHelper helper) {
        LayeredTank tank = behindAPad(helper, SOURCE, new LayeredTank(() -> 8_000, () -> 4, () -> {
        }));
        FluidStack named = new FluidStack(Fluids.WATER, 700);
        named.set(DataComponents.CUSTOM_NAME, Component.literal("the other water"));
        tank.fill(new FluidStack(Fluids.WATER, 500), IFluidHandler.FluidAction.EXECUTE);
        tank.fill(named, IFluidHandler.FluidAction.EXECUTE);
        topTier(helper, SOURCE_PAD);
        List<PadFace> itself = List.of(topPad(helper));
        List<String> order = new ArrayList<>();
        for (int send = 1; send <= 4; send++) {
            helper.assertValueEqual(LinkTransfer.moveFluid(face(helper, SOURCE_PAD).link(ITEMS, TransferKind.FLUID), Distribution.NEAREST_FIRST,
                    tank, itself, ITEMS, 2_000, null), 0, "sent out of a tank of layers into itself, send " + send);
            order.add(tank.getFluidInTank(0).getAmount() + " under " + tank.getFluidInTank(1).getAmount());
        }
        helper.assertValueEqual(order.stream().skip(1).distinct().count(), 1L, "orders of the two layers after the first send: " + order);
        helper.succeed();
    }

    /**
     * [perf] What a send costs that finds all of a full double chest where it belongs, beside one that finds the other chest full.
     * It is the send a machine with In and Out on one channel makes while it has nothing to give.
     */
    @GameTest(template = PLATFORM)
    public static void aSendThatLeavesAllOfItWhereItIsStaysCheap(GameTestHelper helper) {
        ItemStackHandler full = new ItemStackHandler(54);
        ItemStackHandler other = new ItemStackHandler(54);
        for (int slot = 0; slot < full.getSlots(); slot++) {
            full.setStackInSlot(slot, new ItemStack(Items.TUFF, 32));
            other.setStackInSlot(slot, new ItemStack(Items.DIRT, 64));
        }
        behindAPad(helper, SOURCE, full);
        behindAPad(helper, NEAR, other);
        PadFace own = eastPad(helper);
        fastest(helper, face(helper, SOURCE_PAD));
        String before = contents(full);
        long[] best = {Long.MAX_VALUE, Long.MAX_VALUE};
        for (int round = 0; round < 2_000; round++) {
            for (int which = 0; which < 2; which++) {
                List<PadFace> receivers = List.of(which == 0 ? own : face(helper, NEAR_PAD));
                long started = System.nanoTime();
                int moved = sendItems(helper, full, receivers);
                best[which] = Math.min(best[which], System.nanoTime() - started);
                helper.assertValueEqual(moved, 0, "moved by send " + round + (which == 0 ? " into its own block" : " into the full chest"));
            }
        }
        helper.assertValueEqual(contents(full), before, "what lies in the chest");
        ActualGenerators.LOGGER.info("[perf] a send of 54 slots that all stay in their own block: {} us, into another chest that is full: {} us",
                best[0] / 1_000.0, best[1] / 1_000.0);
        helper.succeed();
    }
}
