package dev.symo.actualgenerators.gametest;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.item.FilterItem;
import dev.symo.actualgenerators.logistics.FilterContents;
import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.logistics.PadSnapshot;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.menu.FilterMenu;
import dev.symo.actualgenerators.network.FromClient;
import dev.symo.actualgenerators.network.SetFilterPayload;
import dev.symo.actualgenerators.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerSynchronizer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.component.WrittenBookContent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static dev.symo.actualgenerators.gametest.LogicPadTests.barrel;
import static dev.symo.actualgenerators.gametest.LogicPadTests.face;
import static dev.symo.actualgenerators.gametest.LogicPadTests.linkAll;
import static dev.symo.actualgenerators.gametest.LogicPadTests.testPlayer;

/**
 * What the server keeps of what a client sends: a filter entry with any item a modified client can
 * make up, and a pad's settings pasted as text. Every honest thing comes through whole.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class FromClientTests {
    private static final String EMPTY = "empty";
    private static final String PLATFORM = "platform";
    private static final int ITEMS = 0;

    private FromClientTests() {
    }

    /** Things that would harm the save or everybody who looks at them stand on the list without their data. */
    @GameTest(template = EMPTY)
    public static void aThingNobodyCouldKeepStandsOnTheListWithoutItsData(GameTestHelper helper) {
        HolderLookup.Provider registries = helper.getLevel().registryAccess();
        Map<String, ItemStack> bad = new LinkedHashMap<>();
        bad.put("data too deep", withData(deep(FromClient.DEEPEST + 20)));
        CompoundTag heavy = new CompoundTag();
        heavy.putByteArray("much", new byte[FromClient.MOST + 1]);
        bad.put("data too heavy", withData(heavy));
        MutableComponent name = Component.literal("x");
        for (int level = 0; level < 20; level++) {
            name = Component.translatable("%1$s%1$s", name);
        }
        bad.put("a name that doubles twenty times", named(name));
        List<String> wrong = new ArrayList<>();
        bad.forEach((what, stack) -> {
            FilterContents.Entry sent = FilterContents.Entry.ofItem(stack).withMatchComponents(true);
            FilterContents.Entry kept = sent.asSentByAClient(registries);
            if (!kept.equals(FilterContents.Entry.ofItem(new ItemStack(stack.getItem())))) {
                wrong.add(what);
            }
        });
        helper.assertTrue(wrong.isEmpty(), "kept as it was sent: " + String.join(", ", wrong));
        helper.succeed();
    }

    /** What players really have comes through as it is, to the last component. */
    @GameTest(template = EMPTY)
    public static void everyHonestThingComesThroughWhole(GameTestHelper helper) {
        HolderLookup.Provider registries = helper.getLevel().registryAccess();
        ItemStack tool = new ItemStack(Items.NETHERITE_SWORD);
        registries.lookupOrThrow(Registries.ENCHANTMENT).listElements().forEach(each -> tool.enchant(each, 5));
        tool.set(DataComponents.CUSTOM_NAME, Component.translatable("item.minecraft.diamond").append(" {[(\"' of many"));
        tool.set(DataComponents.LORE, new ItemLore(List.of(Component.literal("one"), Component.literal("100% {{{"))));
        List<Filterable<Component>> pages = new ArrayList<>();
        for (int page = 0; page < 12; page++) {
            pages.add(Filterable.passThrough(Component.literal("word ".repeat(100))));
        }
        ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
        book.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(Filterable.passThrough("Title"), "Somebody", 0, pages, true));
        List<ItemStack> inside = new ArrayList<>();
        for (int slot = 0; slot < 27; slot++) {
            inside.add(new ItemStack(Items.IRON_INGOT, 64));
        }
        ItemStack box = new ItemStack(Items.SHULKER_BOX);
        box.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(inside));
        ItemStack boxed = new ItemStack(Items.BUNDLE);
        boxed.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(box.copy(), tool.copy())));
        List<String> wrong = new ArrayList<>();
        for (ItemStack stack : List.of(tool, book, box, boxed)) {
            FilterContents.Entry sent = FilterContents.Entry.ofItem(stack).withMatchComponents(true);
            if (!sent.asSentByAClient(registries).equals(sent)) {
                wrong.add(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
            }
        }
        helper.assertTrue(wrong.isEmpty(), "not kept as it was sent: " + String.join(", ", wrong));
        helper.succeed();
    }

    /** A Filter holds as many ordinary entries as it always did, and one too heavy to send to everybody takes no more. */
    @GameTest(template = PLATFORM)
    public static void aFilterTakesEntriesUntilItIsTooHeavy(GameTestHelper helper) {
        HolderLookup.Provider registries = helper.getLevel().registryAccess();
        List<FilterContents.Entry> ordinary = new ArrayList<>();
        for (Item item : BuiltInRegistries.ITEM) {
            FilterContents.Entry entry = FilterContents.Entry.ofItem(new ItemStack(item));
            if (!entry.isEmpty() && ordinary.size() < FilterContents.MAX_ENTRIES) {
                ordinary.add(entry);
            }
        }
        FilterContents full = new FilterContents(ordinary);
        helper.assertValueEqual(full.size(), FilterContents.MAX_ENTRIES, "ordinary entries on a full list");
        helper.assertTrue(full.fits(registries), "a list full of ordinary entries does not fit");
        helper.assertValueEqual(full.asSentByAClient(registries).size(), FilterContents.MAX_ENTRIES, "of them kept when they are pasted");

        ServerPlayer player = testPlayer(helper);
        player.setItemInHand(InteractionHand.MAIN_HAND, ModItems.FILTER.toStack());
        FilterMenu menu = new FilterMenu(1, player.getInventory(), 0);
        int sent = 60;
        for (int index = 0; index < sent; index++) {
            CompoundTag data = new CompoundTag();
            data.putInt("index", index);
            data.putByteArray("much", new byte[FromClient.MOST - 2_000]);
            menu.setEntry(Integer.MAX_VALUE, FilterContents.Entry.ofItem(withData(data)));
        }
        FilterContents kept = FilterItem.contents(player.getMainHandItem());
        helper.assertTrue(kept.size() > 5, "the rig: heavy entries go on, " + kept.size() + " did");
        helper.assertTrue(kept.size() < sent && kept.fits(registries), kept.size() + " of " + sent + " heavy entries stand on one Filter");
        menu.setEntry(0, FilterContents.Entry.EMPTY);
        helper.assertValueEqual(FilterItem.contents(player.getMainHandItem()).size(), kept.size() - 1, "entries after one is taken off");
        helper.succeed();
    }

    /**
     * The Filter's window writes an entry on the client's copy as it is sent. One the server turned down was
     * shown there until the window closed: the client is told what stands, once, however many there were.
     */
    @GameTest(template = PLATFORM)
    public static void anEntryTurnedDownIsNotShownAsKept(GameTestHelper helper) {
        ServerPlayer player = testPlayer(helper);
        player.setItemInHand(InteractionHand.MAIN_HAND, ModItems.FILTER.toStack());
        FilterMenu menu = new FilterMenu(1, player.getInventory(), 0);
        player.containerMenu = menu;
        List<Integer> told = new ArrayList<>();
        menu.setSynchronizer(new ContainerSynchronizer() {
            @Override
            public void sendInitialData(AbstractContainerMenu window, NonNullList<ItemStack> items, ItemStack carried, int[] data) {
                told.addAll(items.stream().filter(item -> item.is(ModItems.FILTER)).map(item -> FilterItem.contents(item).size()).toList());
            }

            @Override
            public void sendSlotChange(AbstractContainerMenu window, int slot, ItemStack stack) {
            }

            @Override
            public void sendCarriedChange(AbstractContainerMenu window, ItemStack stack) {
            }

            @Override
            public void sendDataChange(AbstractContainerMenu window, int slot, int value) {
            }
        });
        told.clear();
        int sent = 20;
        for (int index = 1; index <= sent; index++) {
            SetFilterPayload.apply(new SetFilterPayload(1, -1, FilterContents.Entry.ofItem(new ItemStack(BuiltInRegistries.ITEM.byId(index)))), player);
            menu.broadcastChanges();
        }
        int stands = FilterItem.contents(player.getMainHandItem()).size();
        helper.assertTrue(stands > 0 && stands < sent, "the rig: " + stands + " of " + sent + " entries of one tick are taken");
        helper.runAfterDelay(1, () -> {
            menu.broadcastChanges();
            menu.broadcastChanges();
            player.containerMenu = player.inventoryMenu;
            helper.assertValueEqual(told, List.of(stands), "how many entries the client is told of, each time it is told");
            helper.succeed();
        });
    }

    /** A text of nothing but brackets is no pad, and says so without taking the server along. */
    @GameTest(template = EMPTY)
    public static void aTextOfBracketsIsNoPad(GameTestHelper helper) {
        String open = "[".repeat(200_000);
        for (String text : List.of("{Links:" + open, "{Links:[{a:" + open + "]".repeat(200_000) + "}]}",
                "{a:" + "{a:".repeat(60_000) + "1" + "}".repeat(60_001))) {
            try {
                helper.assertTrue(PadSnapshot.parse(text).isEmpty(), "brackets read as a pad");
            } catch (StackOverflowError tooDeep) {
                throw new GameTestAssertException("a text of brackets goes a call deeper for every one of them");
            }
        }
        helper.succeed();
    }

    /** The same of an entry's data, typed or pasted: it closed the game of whoever pasted it. */
    @GameTest(template = EMPTY)
    public static void aTextOfBracketsIsNoData(GameTestHelper helper) {
        for (String text : List.of("[".repeat(200_000), "{a:".repeat(60_000), "{a:" + "[".repeat(100_000) + "]".repeat(100_000) + "}")) {
            try {
                FromClient.read(text);
                throw new GameTestAssertException("brackets read as an entry's data");
            } catch (CommandSyntaxException refused) {
                helper.assertTrue(refused.getMessage() != null && !refused.getMessage().isBlank(), "it is refused without a reason");
            } catch (StackOverflowError tooDeep) {
                throw new GameTestAssertException("the data of brackets goes a call deeper for every one of them");
            }
        }
        helper.succeed();
    }

    /** What a Filter in the hand takes off a pad's Filter is weighed like what its window writes: every client near it is sent all of it. */
    @GameTest(template = PLATFORM)
    public static void aFilterUsedOnAPadIsWeighed(GameTestHelper helper) {
        HolderLookup.Provider registries = helper.getLevel().registryAccess();
        BlockPos source = new BlockPos(1, 2, 1);
        barrel(helper, source);
        LogicPadTests.pad(helper, source.south(), Direction.NORTH);
        List<FilterContents> heavy = new ArrayList<>();
        for (String whose : List.of("hand", "pad")) {
            FilterContents list = FilterContents.EMPTY;
            for (int index = 0; index < 11; index++) {
                CompoundTag data = new CompoundTag();
                data.putString("whose", whose + index);
                data.putByteArray("much", new byte[FromClient.MOST - 2_000]);
                list = list.add(FilterContents.Entry.ofItem(withData(data)));
            }
            heavy.add(list);
            helper.assertTrue(list.fits(registries), "the rig: one of them fits a Filter");
        }
        ItemStack onPad = ModItems.FILTER.toStack();
        FilterItem.setContents(onPad, heavy.getLast());
        face(helper, source.south()).filterHandler().setStackInSlot(0, onPad);
        ItemStack inHand = ModItems.FILTER.toStack();
        FilterItem.setContents(inHand, heavy.getFirst());
        ServerPlayer player = testPlayer(helper, "ag-heavy-filter");
        player.setItemInHand(InteractionHand.MAIN_HAND, inHand);
        LogicPadTests.rightClick(helper, player, source.south(), true);
        FilterContents after = FilterItem.contents(player.getMainHandItem());
        helper.assertTrue(after.fits(registries), "a Filter used on a pad's holds " + after.size() + " entries and is too heavy");
        helper.assertValueEqual(after.size(), heavy.getFirst().size(), "entries on it: all of them or none");
        helper.assertTrue(LogicPadTests.heard(player).contains("item.actualgenerators.filter.too_heavy"), "nobody was told, they heard " + LogicPadTests.heard(player));
        helper.succeed();
    }

    /** A pad's settings, copied as text and pasted, are the same settings; what no pad has is left out. */
    @GameTest(template = PLATFORM)
    public static void aPadsTextComesBackWholeAndBringsNothingElse(GameTestHelper helper) {
        HolderLookup.Provider registries = helper.getLevel().registryAccess();
        BlockPos source = new BlockPos(1, 2, 1);
        barrel(helper, source);
        linkAll(helper, source.south());
        PadFace pad = face(helper, source.south());
        pad.setLabel("ores [1] \"best\"");
        ItemStack filter = ModItems.FILTER.toStack();
        FilterItem.setContents(filter, new FilterContents(List.of(FilterContents.Entry.ofItem(new ItemStack(Items.RAW_IRON)),
                FilterContents.Entry.ofItem(named(Component.literal("It's {mine}"))).withMatchComponents(true))));
        pad.filterHandler().setStackInSlot(PadFace.filterSlot(ITEMS, TransferKind.ITEM), filter);
        PadSnapshot copied = PadSnapshot.of(pad);
        PadSnapshot pasted = PadSnapshot.parse(copied.toText())
                .orElseThrow(() -> new GameTestAssertException("the text is not read as a pad")).asSentByAClient(registries);
        helper.assertValueEqual(pasted.toText(), copied.toText(), "a pad's settings after a copy and a paste");

        String more = "{Extra:{much:[1,2,3]}," + copied.toText().substring(1);
        helper.assertValueEqual(PadSnapshot.parse(more).orElseThrow(() -> new GameTestAssertException("the rig: more is not read"))
                .asSentByAClient(registries).toText(), copied.toText(), "the same text with something no pad has in it");
        helper.succeed();
    }

    private static ItemStack withData(CompoundTag data) {
        ItemStack stack = new ItemStack(Items.STICK);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(data));
        return stack;
    }

    private static ItemStack named(Component name) {
        ItemStack stack = new ItemStack(Items.STICK);
        stack.set(DataComponents.CUSTOM_NAME, name);
        return stack;
    }

    private static CompoundTag deep(int levels) {
        CompoundTag tag = new CompoundTag();
        for (int level = 1; level < levels; level++) {
            CompoundTag outer = new CompoundTag();
            outer.put("in", (Tag) tag);
            tag = outer;
        }
        return tag;
    }
}
