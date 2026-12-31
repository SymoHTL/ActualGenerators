package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.logistics.FilterContents.Entry;
import dev.symo.actualgenerators.logistics.FilterContents;
import dev.symo.actualgenerators.logistics.FilterLookup;
import dev.symo.actualgenerators.logistics.FilterRule;
import dev.symo.actualgenerators.logistics.FilterTerms;
import dev.symo.actualgenerators.logistics.FilterThings;
import dev.symo.actualgenerators.logistics.NamePattern;
import dev.symo.actualgenerators.logistics.PadAction;
import dev.symo.actualgenerators.logistics.PadChannel;
import dev.symo.actualgenerators.logistics.SlotList;
import dev.symo.actualgenerators.menu.FilterMenu;
import dev.symo.actualgenerators.menu.FilterTermsLayout.Term;
import dev.symo.actualgenerators.menu.FilterTermsLayout;
import dev.symo.actualgenerators.menu.FilterWindowText;
import dev.symo.actualgenerators.registry.ModItems;
import com.mojang.datafixers.util.Pair;
import com.mojang.logging.LogUtils;
import io.netty.buffer.Unpooled;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.EnchantedBookItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.fml.util.ObfuscationReflectionHelper;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.connection.ConnectionType;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicReferenceArray;

import static dev.symo.actualgenerators.gametest.ForeignInventories.ACID;
import static dev.symo.actualgenerators.gametest.ForeignInventories.GAS;

/**
 * What an entry of a filter can ask for beside the thing itself, a mod, a name, an enchantment, a durability, and what it
 * says about the things it lets through, a Keep, an Amount and slots. Here what
 * the list answers and what its window reads; what a pad does with the answer is {@link FilterMoveTests}.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class FilterTermsTests {
    private static final String EMPTY = "empty";
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final ItemStack IRON = new ItemStack(Items.IRON_INGOT);
    private static final ItemStack GOLD = new ItemStack(Items.GOLD_INGOT);
    private static final ItemStack STONE = new ItemStack(Items.STONE);

    private FilterTermsTests() {
    }

    /** Part of a name or an id, case alike; a star for anything, then the whole name; a bar for either; never a regular expression. */
    @GameTest(template = EMPTY)
    public static void aNameIsFoundByAPartAStarOrAnEither(GameTestHelper helper) {
        ItemStack named = named(STONE, "My Treasure");
        ItemStack iron = named(new ItemStack(Items.STICK), "iron");
        List<String> wrong = new ArrayList<>();
        record Case(String typed, ItemStack item, boolean fits) {
        }
        for (Case each : List.of(new Case("ingot", IRON, true), new Case("IRON ing", IRON, true), new Case("iron_ing", IRON, true),
                new Case("minecraft:iron", IRON, true), new Case("ingot", STONE, false),
                new Case("raw *", new ItemStack(Items.RAW_IRON), true), new Case("raw *", IRON, false),
                new Case("*ingot", IRON, true), new Case("*iron", IRON, false), new Case("iron*", IRON, true), new Case("ingot*", IRON, false),
                new Case("i*n*t", IRON, true), new Case("i*t*n*t", IRON, false), new Case("*", STONE, true),
                new Case("gold | iron", IRON, true), new Case("gold | iron", GOLD, true), new Case("gold | iron", STONE, false),
                new Case("|gold||", GOLD, true), new Case("|gold||", IRON, false),
                new Case("iron.ingot", IRON, false), new Case(".*", IRON, false),
                new Case("treasure", named, true), new Case("treasure", STONE, false), new Case("stone", named, true),
                new Case("iro*ron", iron, false), new Case("ir*on", iron, true))) {
            if (passes(Entry.ofName(NamePattern.of(each.typed)), each.item) != each.fits) {
                wrong.add("\"" + each.typed + "\" on " + each.item.getHoverName().getString() + (each.fits ? " does not fit" : " fits"));
            }
        }
        helper.assertTrue(wrong.isEmpty(), wrong.size() + " names read wrong: " + wrong);
        helper.assertTrue(Entry.ofName(NamePattern.of(" | |")).isEmpty(), "bars alone are no name");
        helper.assertValueEqual(NamePattern.of("x".repeat(500)).text().length(), NamePattern.LONGEST, "the longest name kept");
        helper.succeed();
    }

    /** One entry, several conditions: a thing has to meet all of them. */
    @GameTest(template = EMPTY)
    public static void everyConditionOfAnEntryHasToHold(GameTestHelper helper) {
        ItemStack steel = ModItems.STEEL_INGOT.toStack();
        Entry ingots = Entry.ofTag(Tags.Items.INGOTS.location());
        helper.assertTrue(passes(ingots, IRON) && passes(ingots, steel) && !passes(ingots, STONE), "the tag alone lets both ingots through");
        Entry theirs = ingots.withTerms(FilterTerms.NONE.withMod("minecraft"));
        helper.assertTrue(passes(theirs, IRON) && passes(theirs, GOLD) && !passes(theirs, steel) && !passes(theirs, STONE),
                "the tag and Minecraft: iron and gold, not our steel and not a stone");
        Entry gold = ingots.withTerms(FilterTerms.NONE.withMod("minecraft").withName(NamePattern.of("gold")));
        helper.assertTrue(passes(gold, GOLD) && !passes(gold, IRON) && !passes(gold, new ItemStack(Items.GOLD_BLOCK)),
                "with a name as well: the gold ingot alone");

        ItemStack plain = new ItemStack(Items.IRON_SWORD);
        ItemStack sharp = enchanted(helper, plain);
        ItemStack book = EnchantedBookItem.createForEnchantment(new EnchantmentInstance(sharpness(helper), 3));
        Entry mod = Entry.ofMod("minecraft");
        Entry enchanted = mod.withTerms(FilterTerms.NONE.withEnchanted(FilterTerms.Enchanted.YES));
        Entry unenchanted = mod.withTerms(FilterTerms.NONE.withEnchanted(FilterTerms.Enchanted.NO));
        FilterContents one = FilterContents.EMPTY.add(enchanted);
        helper.assertTrue(!one.allowsItem(plain, PadAction.IN) && one.allowsItem(sharp, PadAction.IN) && !one.allowsItem(plain, PadAction.IN) && one.allowsItem(book, PadAction.IN),
                "enchanted: the enchanted sword and the book, asked in turn with the plain one");
        helper.assertTrue(passes(unenchanted, plain) && !passes(unenchanted, sharp) && !passes(unenchanted, book), "not enchanted: the plain sword alone");
        Entry exact = Entry.ofItem(plain).withTerms(FilterTerms.NONE.withEnchanted(FilterTerms.Enchanted.YES));
        helper.assertTrue(passes(exact, sharp) && !passes(exact, plain) && !passes(exact, book), "on an exact entry: that sword, enchanted");

        ItemStack worn = new ItemStack(Items.IRON_PICKAXE);
        worn.setDamageValue(worn.getMaxDamage() * 4 / 5);
        ItemStack fresh = new ItemStack(Items.IRON_PICKAXE);
        Entry low = mod.withTerms(FilterTerms.NONE.withDurability(0, 50));
        Entry whole = mod.withTerms(FilterTerms.NONE.withDurability(100, 100));
        helper.assertTrue(passes(low, worn) && !passes(low, fresh) && !passes(low, STONE), "up to 50 %: the worn pickaxe, no fresh one and no stone");
        helper.assertTrue(!passes(whole, worn) && passes(whole, fresh) && !passes(whole, STONE), "100 %: the fresh pickaxe, no worn one and no stone");
        helper.succeed();
    }

    /** "Tooltip" on a name: also what the item's own data writes under it, and only then. */
    @GameTest(template = EMPTY)
    public static void aNameIsAlsoLookedForUnderTheItemsNameWhereTheEntrySaysSo(GameTestHelper helper) {
        ItemStack lore = STONE.copy();
        lore.set(DataComponents.LORE, new ItemLore(List.of(Component.literal("For the smelter"))));
        Map<String, ItemStack> written = Map.of("sharpness", enchanted(helper, new ItemStack(Items.IRON_SWORD)),
                "for the sm", lore, "resistance", PotionContents.createItemStack(Items.POTION, Potions.TURTLE_MASTER));
        written.forEach((name, item) -> {
            Entry entry = Entry.ofName(NamePattern.of(name));
            helper.assertTrue(!passes(entry, item), "\"" + name + "\" is no part of the name of " + item);
            helper.assertTrue(passes(entry.withTerms(entry.terms().withWritten(true)), item), "\"" + name + "\" stands under the name of " + item);
            helper.assertTrue(!passes(entry.withTerms(entry.terms().withWritten(true)), item.getItem().getDefaultInstance()),
                    "\"" + name + "\" stands under no new " + item.getItem());
        });
        helper.succeed();
    }

    /** A mod's entry and a name's are about whatever the channel carries; what is no item is never enchanted. */
    @GameTest(template = EMPTY)
    public static void aModAndANameAreAboutFluidsAndChemicalsToo(GameTestHelper helper) {
        FluidStack water = new FluidStack(Fluids.WATER, 1);
        FluidStack lava = new FluidStack(Fluids.LAVA, 1);
        FilterContents ours = FilterContents.EMPTY.add(Entry.ofMod(ActualGenerators.MODID));
        FilterContents theirs = FilterContents.EMPTY.add(Entry.ofMod("minecraft"));
        helper.assertTrue(theirs.allowsFluid(water, PadAction.IN) && !ours.allowsFluid(water, PadAction.IN), "water is Minecraft's");
        FilterContents named = FilterContents.EMPTY.add(Entry.ofName(NamePattern.of("lava")));
        helper.assertTrue(named.allowsFluid(lava, PadAction.IN) && !named.allowsFluid(water, PadAction.IN) && named.allowsItem(new ItemStack(Items.LAVA_BUCKET), PadAction.IN),
                "the name finds the fluid and its bucket");
        FilterContents acid = FilterContents.EMPTY.add(Entry.ofName(NamePattern.of(ACID.getPath())));
        FilterContents gasMod = FilterContents.EMPTY.add(Entry.ofMod(GAS.getNamespace()));
        helper.assertTrue(acid.allowsChemical(ACID, PadAction.IN) && !acid.allowsChemical(GAS, PadAction.IN), "and a chemical");
        helper.assertTrue(gasMod.allowsChemical(GAS, PadAction.IN) && !theirs.allowsChemical(GAS, PadAction.IN), "whose mod counts as well");
        FilterContents enchanted = FilterContents.EMPTY.add(Entry.ofMod("minecraft")
                .withTerms(FilterTerms.NONE.withEnchanted(FilterTerms.Enchanted.YES)));
        helper.assertTrue(!enchanted.allowsFluid(water, PadAction.IN), "no water is enchanted");
        helper.succeed();
    }

    /** All entries that fit a thing speak together: Block wins, the first Keep and the first Amount count, and the slots of all of them. */
    @GameTest(template = EMPTY)
    public static void whatSeveralEntriesSayAboutOneThing(GameTestHelper helper) {
        Entry tag = Entry.ofTag(Tags.Items.INGOTS.location());
        FilterContents list = FilterContents.EMPTY
                .add(Entry.ofItem(IRON).withTerms(FilterTerms.NONE.withKeep(64).withSlots(SlotList.parse("1-3"))))
                .add(tag.withTerms(FilterTerms.NONE.withKeep(32).withAmount(5).withSlots(SlotList.parse("5"))))
                .add(Entry.ofItem(GOLD).withBlacklist(true));
        FilterRule sending = list.itemRule(IRON, PadAction.OUT);
        helper.assertTrue(sending.passes(), "iron goes");
        helper.assertValueEqual(sending.keep(), 64, "its Keep, of the first entry that has one");
        helper.assertValueEqual(sending.amount(), 5, "its Amount, of the first entry that has one");
        helper.assertValueEqual(slots(sending, 7), "0 1 2 4", "its slots, of both entries, counted from nought");
        helper.assertValueEqual(list.itemRule(IRON, PadAction.IN).amount(), 0, "an Amount is about sending alone");
        helper.assertTrue(!list.itemRule(GOLD, PadAction.OUT).passes(), "gold stays, though the tag lets it through");
        helper.assertTrue(!list.itemRule(STONE, PadAction.OUT).passes(), "and so does a stone no entry lets through");

        FilterContents everySlot = FilterContents.EMPTY.add(Entry.ofItem(IRON))
                .add(tag.withTerms(FilterTerms.NONE.withSlots(SlotList.parse("5"))));
        helper.assertValueEqual(slots(everySlot.itemRule(IRON, PadAction.IN), 6), "0 1 2 3 4 5", "one entry for every slot leaves every slot");
        FilterContents notThere = FilterContents.EMPTY
                .add(Entry.ofItem(IRON).withBlacklist(true).withTerms(FilterTerms.NONE.withSlots(SlotList.parse("1, 4"))));
        helper.assertValueEqual(slots(notThere.itemRule(IRON, PadAction.IN), 6), "1 2 4 5", "Block with slots keeps it out of those alone");
        helper.assertTrue(notThere.allowsItem(IRON, PadAction.IN) && notThere.itemRule(STONE, PadAction.IN) == FilterRule.PASS, "and stops nothing else");
        FilterContents never = notThere.add(tag.withBlacklist(true));
        helper.assertTrue(!never.itemRule(IRON, PadAction.IN).passes(), "beside a Block for every slot it stays out");
        FilterContents oneWay = FilterContents.EMPTY.add(Entry.ofItem(IRON).withDirections(true, false, false).withTerms(FilterTerms.NONE.withKeep(9)));
        helper.assertTrue(oneWay.itemRule(IRON, PadAction.IN).keep() == 9 && oneWay.itemRule(IRON, PadAction.OUT) == FilterRule.PASS, "an entry for In says nothing about Out");
        helper.succeed();
    }

    /**
     * A wall of filters is asked about every kind of item that comes by, thousands in a pack, and each filter kept an answer
     * for each of them. One that names its items has one answer for all others and keeps none of it.
     */
    @GameTest(template = EMPTY)
    public static void aListThatNamesItsItemsKeepsNothingAboutTheOthers(GameTestHelper helper) {
        FilterContents allows = FilterContents.EMPTY.add(Entry.ofItem(IRON)).add(Entry.ofItem(STONE));
        FilterContents blocks = FilterContents.EMPTY.add(Entry.ofItem(IRON).withBlacklist(true));
        FilterContents tagged = allows.add(Entry.ofItem(IRON).withTag(Tags.Items.ORES.location()));
        for (Item item : BuiltInRegistries.ITEM) {
            ItemStack asked = new ItemStack(item);
            if (!asked.isEmpty()) {
                boolean named = asked.is(IRON.getItem()) || asked.is(STONE.getItem());
                helper.assertValueEqual(allows.allowsItem(asked, PadAction.IN), named, "a list that allows two items, asked about " + item);
                helper.assertValueEqual(blocks.allowsItem(asked, PadAction.IN), !asked.is(IRON.getItem()), "a list that blocks one, asked about " + item);
                helper.assertValueEqual(tagged.allowsItem(asked, PadAction.IN), named || asked.is(Tags.Items.ORES), "a list with a tag, asked about " + item);
            }
        }
        helper.assertValueEqual(kept(allows) + " and " + kept(blocks), "2 and 1", "answers kept by a list of two items and by a list of one");
        helper.assertTrue(kept(tagged) > 1_000, "the rig: a list with a tag keeps what it worked out, " + kept(tagged) + " answers");
        helper.succeed();
    }

    /** How many kinds of item a list keeps an answer for at a pad's In. */
    private static int kept(FilterContents list) {
        AtomicReferenceArray<FilterLookup> lookups = Objects.requireNonNull(ObfuscationReflectionHelper.getPrivateValue(FilterContents.class, list, "lookups"));
        Map<Item, ?> answers = ObfuscationReflectionHelper.getPrivateValue(FilterLookup.class, lookups.get(PadAction.IN.ordinal()), "itemAnswers");
        return Objects.requireNonNull(answers, "the rig: what a list has worked out").size();
    }

    /** What a list has worked out about a thing holds until the tags are read again. */
    @GameTest(template = EMPTY)
    public static void aReloadOfTheTagsIsLookedAtAgain(GameTestHelper helper) {
        TagKey<Item> tag = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID, "put_there_by_a_test"));
        FilterContents list = FilterContents.EMPTY.add(Entry.ofItem(IRON).withTag(tag.location()));
        FilterThings things = new FilterThings();
        Map<TagKey<Item>, List<Holder<Item>>> before = new HashMap<>();
        BuiltInRegistries.ITEM.getTags().map(pair -> Pair.of(pair.getFirst(), pair.getSecond().stream().toList()))
                .forEach(pair -> before.put(pair.getFirst(), pair.getSecond()));
        helper.assertTrue(!list.allowsItem(STONE, PadAction.IN) && things.under(list.entry(0)).isEmpty(), "nothing is under the tag");
        Map<TagKey<Item>, List<Holder<Item>>> after = new HashMap<>(before);
        after.put(tag, List.of(STONE.getItemHolder()));
        boolean passes;
        int shown;
        try {
            BuiltInRegistries.ITEM.bindTags(after);
            FilterLookup.onTagsRead(null);
            passes = list.allowsItem(STONE, PadAction.IN);
            shown = things.under(list.entry(0)).size();
        } finally {
            BuiltInRegistries.ITEM.bindTags(before);
            FilterLookup.onTagsRead(null);
        }
        helper.assertTrue(passes, "a stone that a reload put under the tag goes through");
        helper.assertValueEqual(shown, 1, "things the window shows under the tag");
        helper.assertTrue(!list.allowsItem(STONE, PadAction.IN), "and stays out once a reload took it off again");
        helper.succeed();
    }

    /** All of it comes back out of a save and off the wire; an entry that asks for nothing more is written as it always was. */
    @GameTest(template = EMPTY)
    public static void whatAnEntryAsksForComesBackFromASaveAndOverTheWire(GameTestHelper helper) {
        HolderLookup.Provider registries = helper.getLevel().registryAccess();
        RegistryOps<Tag> ops = registries.createSerializationContext(NbtOps.INSTANCE);
        FilterTerms all = new FilterTerms("minecraft", NamePattern.of("Raw * | ore"), true, FilterTerms.Enchanted.NO, 10, 90, 640, 12,
                SlotList.parse("1-9, 12"));
        FilterContents list = FilterContents.EMPTY.add(Entry.ofItem(IRON)).add(Entry.ofItem(IRON).withTag(Tags.Items.ORES.location()).withTerms(all))
                .add(Entry.ofMod("minecraft").withBlacklist(true)).add(Entry.ofName(NamePattern.of("dust")));
        Tag saved = FilterContents.CODEC.encodeStart(ops, list).getOrThrow();
        FilterContents loaded = FilterContents.CODEC.parse(ops, saved).getOrThrow();
        helper.assertTrue(loaded.equals(list), "out of a save: " + loaded.entries());
        helper.assertValueEqual(loaded.entry(1).terms(), all, "the second entry's terms out of a save");
        helper.assertTrue(!Entry.CODEC.encodeStart(ops, list.entry(0)).getOrThrow().toString().contains("terms"), "an entry without any writes none");

        RegistryFriendlyByteBuf wire = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess(), ConnectionType.NEOFORGE);
        FilterContents.STREAM_CODEC.encode(wire, list);
        FilterContents read = FilterContents.STREAM_CODEC.decode(wire);
        helper.assertTrue(read.equals(list) && read.entry(1).terms().equals(all) && wire.readableBytes() == 0, "off the wire, to the byte: " + read.entries());

        CompoundTag odd = (CompoundTag) Entry.CODEC.encodeStart(ops, list.entry(1)).getOrThrow();
        odd.getCompound("terms").putString("slots", "9-1");
        odd.getCompound("terms").putInt("keep", -5);
        FilterTerms mended = Entry.CODEC.parse(ops, odd).getOrThrow().terms();
        helper.assertTrue(mended.slots().isAll() && mended.keep() == 0 && mended.amount() == 12, "a save somebody wrote into: " + mended);
        FilterTerms sent = new FilterTerms("Not a mod!", NamePattern.NONE, false, FilterTerms.Enchanted.ANY, -7, 900, Integer.MIN_VALUE,
                Integer.MAX_VALUE, SlotList.ALL);
        helper.assertValueEqual(sent, FilterTerms.NONE.withAmount(FilterTerms.HIGHEST_AMOUNT), "what a modified client could send, held to what can be typed");
        helper.succeed();
    }

    /** What can be typed into each box of an entry's page, and what cannot. */
    @GameTest(template = EMPTY)
    public static void everyBoxOfAnEntrysPageReadsWhatIsTyped(GameTestHelper helper) {
        FilterThings things = new FilterThings();
        Entry ingots = Entry.ofTag(Tags.Items.INGOTS.location());
        Entry water = Entry.ofFluid(new FluidStack(Fluids.WATER, 1));
        record Case(Term term, Entry entry, String typed, String shown) {
        }
        List<String> wrong = new ArrayList<>();
        for (Case each : List.of(new Case(Term.KEEP, ingots, "64", "64"), new Case(Term.KEEP, ingots, "2*64", "128"),
                new Case(Term.KEEP, ingots, "", ""), new Case(Term.KEEP, ingots, "0", ""), new Case(Term.KEEP, ingots, "many", null),
                new Case(Term.KEEP, ingots, "-3", null), new Case(Term.KEEP, water, "4B", "4000"), new Case(Term.KEEP, ingots, "99999999", "99999999"),
                new Case(Term.KEEP, ingots, "9G", "2000000000"), new Case(Term.KEEP, water, "3M B", "2000000000"), new Case(Term.AMOUNT, ingots, "99999999", "999000"),
                new Case(Term.AMOUNT, ingots, "8", "8"), new Case(Term.AMOUNT, ingots, "x", null),
                new Case(Term.SLOTS, ingots, "12, 1-9,3", "1-9, 12"), new Case(Term.SLOTS, ingots, "5-5", "5"), new Case(Term.SLOTS, ingots, "", ""),
                new Case(Term.SLOTS, ingots, "0", null), new Case(Term.SLOTS, ingots, "9-1", null), new Case(Term.SLOTS, ingots, "1-", null),
                new Case(Term.SLOTS, ingots, "10000", null), new Case(Term.SLOTS, ingots, "a", null),
                new Case(Term.MOD, ingots, "minecraft", "Minecraft"), new Case(Term.MOD, ingots, "actual gen", "Actual Generators"),
                new Case(Term.MOD, ingots, "a mod nobody has", null), new Case(Term.MOD, ingots, "", ""),
                new Case(Term.NAME, ingots, " Raw * ", "Raw *"), new Case(Term.NAME, ingots, "", ""),
                new Case(Term.FROM, ingots, "30%", "30"), new Case(Term.FROM, ingots, "300", "100"), new Case(Term.FROM, ingots, "half", null),
                new Case(Term.TO, ingots, "20", "20"), new Case(Term.TO, ingots, "-1", null))) {
            Entry now = FilterTermsLayout.typed(each.term, each.typed, each.entry, things);
            String shown = now == null ? null : FilterTermsLayout.written(each.term, now.terms(), true);
            if (!java.util.Objects.equals(shown, each.shown)) {
                wrong.add(each.term + " \"" + each.typed + "\" is " + shown + " and not " + each.shown);
            }
        }
        helper.assertTrue(wrong.isEmpty(), wrong.size() + " read wrong: " + wrong);

        Entry worn = FilterTermsLayout.typed(Term.TO, "20", FilterTermsLayout.typed(Term.FROM, "30", ingots, things), things);
        helper.assertTrue(worn.terms().from() == 20 && worn.terms().to() == 20, "a highest under the lowest takes it along: " + worn.terms());
        Entry any = FilterTermsLayout.typed(Term.FROM, "", FilterTermsLayout.typed(Term.TO, "", worn, things), things);
        helper.assertTrue(!any.terms().asksForWear(), "both emptied, any durability is right: " + any.terms());
        Entry turned = ingots;
        for (FilterTerms.Enchanted next : List.of(FilterTerms.Enchanted.YES, FilterTerms.Enchanted.NO, FilterTerms.Enchanted.ANY)) {
            helper.assertTrue(FilterTermsLayout.turned(FilterTermsLayout.turned(turned, false), true).equals(turned), "a right click takes a left one back");
            turned = FilterTermsLayout.turned(turned, false);
            helper.assertValueEqual(turned.terms().enchanted(), next, "a click on Enchanted");
        }
        helper.succeed();
    }

    /** What an entry holds at its longest goes through the box it is typed into and comes out as it was, whichever box. */
    @GameTest(template = EMPTY)
    public static void theLongestAnEntryHoldsGoesThroughItsBox(GameTestHelper helper) {
        FilterThings things = new FilterThings();
        Entry entry = Entry.ofTag(Tags.Items.INGOTS.location());
        StringBuilder slots = new StringBuilder();
        for (int slot = 1000; slots.length() + 6 <= SlotList.LONGEST; slot += 2) {
            slots.append(slots.isEmpty() ? "" : ", ").append(slot);
        }
        Map<Term, List<String>> longest = new java.util.EnumMap<>(Map.of(
                Term.KEEP, List.of(Integer.toString(PadChannel.MAX_KEEP)), Term.AMOUNT, List.of(Integer.toString(FilterTerms.HIGHEST_AMOUNT)),
                Term.SLOTS, List.of(slots.toString()), Term.NAME, List.of("n".repeat(NamePattern.LONGEST)),
                Term.MOD, net.neoforged.fml.ModList.get().getMods().stream().map(net.neoforged.neoforgespi.language.IModInfo::getModId).toList(),
                Term.FROM, List.of("100"), Term.TO, List.of("0")));
        List<String> wrong = new ArrayList<>();
        for (Term term : Term.values()) {
            if (!term.isTyped()) {
                continue;
            }
            for (String typed : longest.get(term)) {
                Entry held = FilterTermsLayout.typed(term, typed, entry, things);
                if (held == null) {
                    // A mod without a thing of its own cannot be asked for.
                    if (term != Term.MOD) {
                        wrong.add(term + " does not take " + typed);
                    }
                    continue;
                }
                for (boolean typing : new boolean[]{true, false}) {
                    String shown = FilterTermsLayout.written(term, held.terms(), typing);
                    String kept = shown.substring(0, Math.min(shown.length(), FilterTermsLayout.longest(term)));
                    if (!held.equals(FilterTermsLayout.typed(term, kept, held, things))) {
                        wrong.add(term + " of " + shown.length() + " characters comes back as another");
                    }
                }
            }
        }
        helper.assertTrue(wrong.isEmpty(), wrong.size() + " boxes cut what is in them: " + wrong);
        helper.assertTrue(slots.length() > SlotList.LONGEST - 6, "the rig: a list of slots about as long as one may be, " + slots.length());
        helper.succeed();
    }

    /** A list of slots that takes more to write than one may is no list, typed, saved or sent: 32.767 characters throw a client out. */
    @GameTest(template = EMPTY)
    public static void aListOfSlotsIsNeverTooLongToSend(GameTestHelper helper) {
        StringBuilder every = new StringBuilder();
        for (int slot = 1; slot <= SlotList.HIGHEST; slot += 2) {
            every.append(every.isEmpty() ? "" : ",").append(slot);
        }
        helper.assertTrue(SlotList.parse(every.toString()) == null, "every other slot of 9.999 is refused in its box");
        helper.assertValueEqual(SlotList.parse("1-" + SlotList.HIGHEST).text(), "1-" + SlotList.HIGHEST, "a long list that is short to write");
        Entry entry = Entry.ofTag(Tags.Items.INGOTS.location());
        Tag saved = Entry.CODEC.encodeStart(NbtOps.INSTANCE, entry.withTerms(entry.terms().withSlots(SlotList.parse("1, 3")))).getOrThrow();
        Tag longer = replaced(saved, "1, 3", every.toString());
        helper.assertTrue(!longer.equals(saved), "the rig: the slots are in the save as they are written: " + saved);
        Entry read = Entry.CODEC.parse(NbtOps.INSTANCE, longer).getOrThrow();
        helper.assertTrue(read.terms().slots().isAll(), "a save that says so names no slot");
        helper.succeed();
    }

    private static Tag replaced(Tag tag, String text, String by) {
        if (tag instanceof CompoundTag compound) {
            CompoundTag changed = new CompoundTag();
            compound.getAllKeys().forEach(key -> changed.put(key, replaced(compound.get(key), text, by)));
            return changed;
        }
        return tag.getAsString().equals(text) ? net.minecraft.nbt.StringTag.valueOf(by) : tag;
    }

    /** A box stands on an entry's page only where it says something about that entry. */
    @GameTest(template = EMPTY)
    public static void anEntrysPageHasTheBoxesThatSaySomethingAboutIt(GameTestHelper helper) {
        Entry sword = Entry.ofItem(new ItemStack(Items.IRON_SWORD));
        Entry mod = Entry.ofMod("minecraft");
        Map<Entry, EnumSet<Term>> wanted = new java.util.LinkedHashMap<>();
        wanted.put(Entry.EMPTY, EnumSet.noneOf(Term.class));
        wanted.put(Entry.ofItem(IRON), EnumSet.of(Term.KEEP, Term.AMOUNT, Term.SLOTS, Term.ENCHANTED));
        wanted.put(sword, EnumSet.of(Term.KEEP, Term.AMOUNT, Term.SLOTS, Term.ENCHANTED, Term.FROM, Term.TO));
        wanted.put(sword.withBlacklist(true), EnumSet.of(Term.SLOTS, Term.ENCHANTED, Term.FROM, Term.TO));
        wanted.put(sword.withDirections(true, false, false), EnumSet.of(Term.KEEP, Term.SLOTS, Term.ENCHANTED, Term.FROM, Term.TO));
        wanted.put(sword.withDirections(false, false, true), EnumSet.of(Term.ENCHANTED, Term.FROM, Term.TO));
        wanted.put(Entry.ofFluid(new FluidStack(Fluids.WATER, 1)), EnumSet.of(Term.KEEP, Term.AMOUNT));
        wanted.put(Entry.ofFluid(new FluidStack(Fluids.WATER, 1)).withBlacklist(true), EnumSet.noneOf(Term.class));
        wanted.put(Entry.ofTag(Tags.Items.INGOTS.location()), EnumSet.allOf(Term.class));
        wanted.put(mod, EnumSet.complementOf(EnumSet.of(Term.MOD)));
        wanted.put(Entry.ofName(NamePattern.of("dust")), EnumSet.complementOf(EnumSet.of(Term.NAME)));
        wanted.forEach((entry, terms) -> {
            EnumSet<Term> there = EnumSet.noneOf(Term.class);
            FilterTermsLayout.of(entry).forEach(placed -> there.add(placed.term()));
            helper.assertValueEqual(there, terms, "the boxes of " + entry.kind().getSerializedName() + " " + entry.pictureId()
                    + (entry.blacklist() ? ", blocked" : "") + ", for " + FilterWindowText.counts(entry).getString());
        });
        helper.succeed();
    }

    /** What the window lists under an entry is what the entry lets through, and what it finds for a typed mod or tag. */
    @GameTest(template = EMPTY)
    public static void theWindowShowsWhatAnEntryLetsThrough(GameTestHelper helper) {
        FilterThings things = new FilterThings();
        Entry theirs = Entry.ofTag(Tags.Items.INGOTS.location()).withTerms(FilterTerms.NONE.withMod("minecraft"));
        for (Entry entry : List.of(theirs, Entry.ofName(NamePattern.of("raw *")), Entry.ofMod(ActualGenerators.MODID),
                Entry.ofMod("minecraft").withTerms(FilterTerms.NONE.withDurability(0, 50)))) {
            List<Entry> under = things.under(entry);
            FilterContents list = FilterContents.EMPTY.add(entry);
            List<Item> shown = under.stream().filter(Entry::isItem).map(each -> each.item().getItem()).toList();
            List<Item> through = BuiltInRegistries.ITEM.stream().filter(item -> item != Items.AIR && list.allowsItem(halfWorn(item), PadAction.IN)).toList();
            helper.assertTrue(!through.isEmpty() && shown.equals(through), "under " + entry.terms() + " stand " + shown.size()
                    + " items, and it lets " + through.size() + " through");
        }
        helper.assertTrue(things.under(Entry.ofMod(ActualGenerators.MODID)).stream().anyMatch(Entry::isFluid), "a mod's fluids stand under it as well");
        helper.assertTrue(things.under(Entry.ofMod(GAS.getNamespace())).stream().anyMatch(Entry::isChemical), "and its chemicals");
        helper.assertTrue(things.under(Entry.ofName(NamePattern.of("nothing is called this"))).isEmpty(), "nothing under a name nothing has");
        helper.assertTrue(things.under(theirs) == things.under(theirs.withTerms(theirs.terms().withKeep(5)).withBlacklist(true)),
                "a Keep or a Block changes nothing about what fits, and nothing is looked through again for it");

        helper.assertValueEqual(things.mods("minecraft").getFirst(), "minecraft", "the mod typed out");
        helper.assertValueEqual(things.mods("actual").getFirst(), ActualGenerators.MODID, "the mod whose name begins so");
        helper.assertTrue(things.mods("").size() > 1 && things.mods("a mod nobody has").isEmpty(), "every mod for nothing typed, none for nonsense");
        helper.assertTrue(things.tags("#c:ingots").contains(Tags.Items.INGOTS_IRON.location()) && !things.tags("#c:ingots").contains(Tags.Items.ORES.location()),
                "the tags with that text in them: " + things.tags("#c:ingots"));
        helper.assertValueEqual(things.tag("ingots"), Tags.Items.INGOTS.location(), "a word alone means the tag of that word");
        helper.assertValueEqual(things.tag("#c:not_there_yet"), ResourceLocation.fromNamespaceAndPath("c", "not_there_yet"), "a tag typed out is that tag, there or not");
        helper.assertTrue(things.tag("no tag at all!") == null && things.tag(" # ") == null, "and a text that can be no tag is none");
        helper.succeed();
    }

    /** Another tag, mod or name put into an entry keeps its switches and its numbers, and only what still says something. */
    @GameTest(template = EMPTY)
    public static void anEntryThatIsGivenAnotherGroupKeepsWhatItSaid(GameTestHelper helper) {
        FilterTerms said = FilterTerms.NONE.withKeep(64).withAmount(3).withSlots(SlotList.parse("2")).withEnchanted(FilterTerms.Enchanted.YES)
                .withMod("minecraft").withName(NamePattern.of("iron"));
        Entry from = Entry.ofTag(Tags.Items.INGOTS.location()).withTerms(said).withBlacklist(true).withDirections(false, true, true);
        Entry tag = from.standingFor(Entry.ofTag(Tags.Items.ORES.location()));
        helper.assertTrue(tag.terms().equals(said) && tag.blacklist() && !tag.receive() && tag.send()
                && tag.tag().equals(java.util.Optional.of(Tags.Items.ORES.location())), "another tag: " + tag);
        Entry mod = from.standingFor(Entry.ofMod(ActualGenerators.MODID));
        helper.assertTrue(mod.terms().equals(said.withMod("")) && mod.mod().equals(java.util.Optional.of(ActualGenerators.MODID)),
                "a mod: the one it asked for before is gone: " + mod);
        Entry name = from.standingFor(Entry.ofName(NamePattern.of("dust")));
        helper.assertTrue(name.terms().equals(said.withName(NamePattern.of("dust"))), "a name: the new one: " + name);
        Entry fluid = from.standingFor(Entry.ofTag(Tags.Fluids.WATER.location()));
        helper.assertTrue(fluid.isFluid() && fluid.terms().slots().isAll() && fluid.terms().enchanted() == FilterTerms.Enchanted.ANY
                && fluid.terms().keep() == 64, "a tag of fluids: no slots, no enchantment, its Keep: " + fluid);
        helper.succeed();
    }

    /** Two hundred and seventy entries (six lists of forty-five, as many as Logistics Network has), and the next one is refused. */
    @GameTest(template = EMPTY)
    public static void aFullFilterTakesNoMoreEntriesAndStillChangesTheOnesItHas(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        FilterContents full = FilterContents.EMPTY;
        for (int index = 0; index < 270; index++) {
            full = full.add(Entry.ofName(NamePattern.of("thing " + index)));
        }
        helper.assertValueEqual(full.size(), 270, "entries on one filter");
        player.getInventory().setItem(0, StoreRigs.filter(full.entries().toArray(Entry[]::new)));
        FilterMenu menu = new FilterMenu(1, player.getInventory(), 0);
        helper.assertTrue(menu.isFull(), "the window knows it is full");
        menu.setEntry(270, Entry.ofItem(IRON));
        helper.assertTrue(menu.contents().equals(full), "one more goes nowhere");
        menu.setEntry(3, Entry.ofItem(IRON));
        helper.assertTrue(menu.contents().size() == 270 && menu.contents().entry(3).item().is(Items.IRON_INGOT), "one of them can still be changed");
        helper.succeed();
    }

    /**
     * What a full filter costs a pad: each kind of thing is held against its entries once and then remembered. Every item of
     * the game is asked about twice; the second round reads what the first worked out.
     */
    @GameTest(template = EMPTY, timeoutTicks = 200)
    public static void aFullFilterIsReadOnceForEachKindOfThing(GameTestHelper helper) {
        FilterContents list = FilterContents.EMPTY;
        for (int index = 0; index < FilterContents.MAX_ENTRIES; index++) {
            list = list.add(switch (index % 3) {
                case 0 -> Entry.ofName(NamePattern.of("*thing " + index + "*"));
                case 1 -> Entry.ofTag(Tags.Items.INGOTS.location()).withTerms(FilterTerms.NONE.withMod("a_mod_" + index));
                default -> Entry.ofItem(new ItemStack(BuiltInRegistries.ITEM.byId(index))).withTerms(FilterTerms.NONE.withKeep(index));
            });
        }
        List<ItemStack> items = BuiltInRegistries.ITEM.stream().filter(item -> item != Items.AIR).map(ItemStack::new).toList();
        List<FilterRule> first = new ArrayList<>();
        long start = System.nanoTime();
        for (ItemStack item : items) {
            first.add(list.itemRule(item, PadAction.IN));
        }
        long cold = System.nanoTime() - start;
        int same = 0;
        start = System.nanoTime();
        for (int index = 0; index < items.size(); index++) {
            same += list.itemRule(items.get(index), PadAction.IN) == first.get(index) ? 1 : 0;
        }
        long warm = System.nanoTime() - start;
        LOGGER.info("[perf] a filter of {} entries asked about {} items: {} ns each the first time, {} ns each after that", list.size(), items.size(),
                cold / items.size(), warm / items.size());
        helper.assertValueEqual(same, items.size(), "items whose answer was kept");
        helper.assertTrue(first.stream().anyMatch(FilterRule::passes) && !first.stream().allMatch(FilterRule::passes), "some pass and some do not");
        helper.succeed();
    }

    // ------------------------------------------------------------------ the rig

    private static boolean passes(Entry entry, ItemStack item) {
        return FilterContents.EMPTY.add(entry).allowsItem(item, PadAction.IN);
    }

    private static String slots(FilterRule rule, int count) {
        List<String> slots = new ArrayList<>();
        for (int slot = 0; slot < count; slot++) {
            if (rule.slot(slot)) {
                slots.add(Integer.toString(slot));
            }
        }
        return String.join(" ", slots);
    }

    private static ItemStack named(ItemStack item, String name) {
        ItemStack named = item.copy();
        named.set(DataComponents.CUSTOM_NAME, Component.literal(name));
        return named;
    }

    private static ItemStack enchanted(GameTestHelper helper, ItemStack item) {
        ItemStack enchanted = item.copy();
        enchanted.enchant(sharpness(helper), 2);
        return enchanted;
    }

    private static Holder<Enchantment> sharpness(GameTestHelper helper) {
        return helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SHARPNESS);
    }

    /** One of an item, with half its durability gone where it has any. */
    private static ItemStack halfWorn(Item item) {
        ItemStack stack = new ItemStack(item);
        if (stack.isDamageableItem()) {
            stack.setDamageValue(stack.getMaxDamage() / 2 + 1);
        }
        return stack;
    }
}
