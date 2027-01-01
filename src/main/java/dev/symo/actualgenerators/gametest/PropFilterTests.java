package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.logistics.FilterContents;
import dev.symo.actualgenerators.logistics.FilterRule;
import dev.symo.actualgenerators.logistics.FilterTerms;
import dev.symo.actualgenerators.logistics.NamePattern;
import dev.symo.actualgenerators.logistics.PadAction;
import dev.symo.actualgenerators.logistics.SlotList;
import dev.symo.actualgenerators.machine.TransferKind;
import io.netty.buffer.Unpooled;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.RegistryOps;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Predicate;
import java.util.regex.Pattern;

/**
 * Filters against what their entries say one by one: the kept answers of a Filter, its save, its way over the wire and the two
 * small languages in it (names with stars, lists of slots), at random with a fixed seed.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class PropFilterTests {
    private static final String EMPTY = "empty";
    private static final long SEED = 20261230L;
    private static final int SLOTS = 40;

    private PropFilterTests() {
    }

    private static <T> T one(RandomSource random, List<T> of) {
        return of.get(random.nextInt(of.size()));
    }

    /** The same entry with every switch and every term in some position, as the rows of the Filter window set them. */
    static FilterContents.Entry switched(RandomSource random, FilterContents.Entry entry) {
        FilterTerms terms = entry.terms();
        if (entry.isGroup() && random.nextInt(3) == 0) {
            terms = terms.withMod(one(random, List.of("minecraft", "actualgenerators", "nobody")));
        }
        if (entry.isGroup() && random.nextInt(3) == 0) {
            terms = terms.withName(NamePattern.of(one(random, List.of("iron", "*ore", "eigen*", "log|stone", "unbreak"))));
            terms = terms.withWritten(random.nextBoolean());
        }
        if (random.nextInt(4) == 0) {
            terms = terms.withEnchanted(one(random, List.of(FilterTerms.Enchanted.values())));
        }
        if (random.nextInt(4) == 0) {
            terms = terms.withDurability(random.nextInt(101), random.nextInt(101));
        }
        terms = random.nextInt(3) == 0 ? terms.withKeep(random.nextInt(2_000)) : terms;
        terms = random.nextInt(3) == 0 ? terms.withAmount(1 + random.nextInt(2_000)) : terms;
        terms = random.nextInt(3) == 0 ? terms.withSlots(SlotList.parse(slots(random))) : terms;
        return entry.withTerms(terms).withBlacklist(random.nextInt(3) == 0)
                .withDirections(random.nextInt(4) > 0, random.nextInt(4) > 0, random.nextInt(4) > 0);
    }

    private static String slots(RandomSource random) {
        List<String> parts = new ArrayList<>();
        for (int part = random.nextInt(4); part >= 0; part--) {
            int from = 1 + random.nextInt(SLOTS);
            parts.add(random.nextBoolean() ? "" + from : from + " - " + (from + random.nextInt(12)));
        }
        return String.join(random.nextBoolean() ? "," : " , ", parts);
    }

    private static List<ItemStack> things(RandomSource random, HolderLookup.Provider registries) {
        List<ItemStack> things = new ArrayList<>();
        for (Item item : List.of(Items.STONE, Items.IRON_ORE, Items.OAK_LOG, Items.IRON_PICKAXE, Items.ELYTRA, Items.ENCHANTED_BOOK, Items.BUCKET)) {
            for (int form = 0; form < 5; form++) {
                ItemStack stack = new ItemStack(item);
                if (form > 0 && random.nextBoolean()) {
                    stack.set(DataComponents.CUSTOM_NAME, Component.literal(one(random, List.of("Eigenes Ding", "Iron thing", "nether ore"))));
                }
                if (form > 0 && random.nextBoolean()) {
                    stack.enchant(registries.lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.UNBREAKING), 1 + random.nextInt(2));
                }
                if (form > 0 && stack.isDamageableItem()) {
                    stack.setDamageValue(random.nextInt(stack.getMaxDamage()));
                }
                things.add(stack);
            }
        }
        return things;
    }

    private static FilterContents.Entry entry(RandomSource random, List<ItemStack> things) {
        return switched(random, switch (random.nextInt(8)) {
            case 0 -> FilterContents.Entry.ofFluid(new FluidStack(one(random, PropHandlersTests.fluids()), 1000));
            case 1 -> FilterContents.Entry.ofTag(net.minecraft.resources.ResourceLocation.parse(one(random, List.of("minecraft:logs", "c:ores", "minecraft:water", "c:nothing"))));
            case 2 -> FilterContents.Entry.ofMod(one(random, List.of("minecraft", "actualgenerators")));
            case 3 -> FilterContents.Entry.ofName(NamePattern.of(one(random, List.of("*ore", "iron", "ding", "a*e|e*n", "unbreaking ii", "wat*"))));
            case 4 -> FilterContents.Entry.ofItem(one(random, things)).withKind(one(random, List.of(FilterContents.Kind.DAMAGED, FilterContents.Kind.ENCHANTED)), null);
            default -> FilterContents.Entry.ofItem(one(random, things)).withMatchComponents(random.nextBoolean());
        });
    }

    // ------------------------------------------------------------------ the kept answers

    /**
     * What a Filter says is what its entries say one by one: a Block that fits stops the thing, or keeps an item out of its slots;
     * else one that allows it is enough, in the slots of any of them; the first Keep and the first Amount count. In whatever
     * order the entries lie, the answer to "may it go, and where" is the same.
     */
    @GameTest(template = EMPTY)
    public static void aFilterSaysWhatItsEntriesSayOneByOne(GameTestHelper helper) {
        RandomSource random = RandomSource.create(SEED);
        List<ItemStack> things = things(random, helper.getLevel().registryAccess());
        List<String> wrong = new ArrayList<>();
        int[] said = new int[4];
        for (int round = 0; round < 1_500; round++) {
            List<FilterContents.Entry> entries = new ArrayList<>();
            for (int each = random.nextInt(6); each >= 0; each--) {
                entries.add(entry(random, things));
            }
            FilterContents filter = new FilterContents(entries);
            List<FilterContents.Entry> shuffled = new ArrayList<>(entries);
            for (int at = shuffled.size() - 1; at > 0; at--) {
                Collections.swap(shuffled, at, random.nextInt(at + 1));
            }
            FilterContents other = new FilterContents(shuffled);
            for (PadAction action : PadAction.values()) {
                // Twice through the list: the second time every answer is a kept one.
                for (int asked = 0; asked < 12; asked++) {
                    ItemStack stack = one(random, things);
                    compare(wrong, said, entries, action, TransferKind.ITEM, entry -> entry.matches(stack), filter.itemRule(stack, action), stack.toString() + stack.getComponentsPatch());
                    if (!where(filter.itemRule(stack, action)).equals(where(other.itemRule(stack, action)))) {
                        wrong.add("in another order " + stack + " " + stack.getComponentsPatch() + " goes elsewhere through " + entries);
                    }
                    FluidStack fluid = new FluidStack(one(random, PropHandlersTests.fluids()), 1 + random.nextInt(4000));
                    compare(wrong, said, entries, action, TransferKind.FLUID, entry -> entry.matches(fluid), filter.fluidRule(fluid, action), fluid.toString());
                }
            }
        }
        ActualGenerators.LOGGER.info("[prop] filters: passes {}, stops {}, with a Keep {}, held to slots {}; {} wrong", said[0], said[1], said[2], said[3], wrong.size());
        wrong.stream().limit(10).forEach(what -> ActualGenerators.LOGGER.info("[prop] {}", what));
        helper.assertTrue(wrong.isEmpty(), wrong.size() + " answers are not what the entries say: " + wrong.stream().limit(3).toList());
        helper.assertTrue(said[0] > 5_000 && said[1] > 5_000 && said[2] > 1_000 && said[3] > 1_000, "the rig: answers of every sort");
        helper.succeed();
    }

    private static String where(FilterRule rule) {
        StringBuilder where = new StringBuilder(rule.passes() ? "goes " : "stays ");
        for (int slot = 0; rule.passes() && slot < SLOTS + 14; slot++) {
            where.append(rule.slot(slot) ? '1' : '0');
        }
        return where.toString();
    }

    private static void compare(List<String> wrong, int[] said, List<FilterContents.Entry> entries, PadAction action, TransferKind cargo,
                                Predicate<FilterContents.Entry> matches, FilterRule is, String what) {
        List<FilterContents.Entry> about = entries.stream().filter(entry -> entry.on(action) && entry.isAbout(cargo)).toList();
        List<FilterContents.Entry> fit = about.stream().filter(matches).toList();
        List<FilterContents.Entry> allow = fit.stream().filter(entry -> !entry.blacklist()).toList();
        // Only an item that goes into or out of a block is asked about slot by slot; anywhere else a Block for some slots blocks.
        boolean bySlot = cargo == TransferKind.ITEM && action != PadAction.PUSH;
        boolean stopped = fit.stream().anyMatch(entry -> entry.blacklist() && (!bySlot || entry.terms().slots().isAll()));
        boolean goes = !stopped && (!allow.isEmpty() || about.stream().allMatch(FilterContents.Entry::blacklist));
        int keep = goes ? allow.stream().mapToInt(entry -> entry.terms().keep()).filter(number -> number > 0).findFirst().orElse(0) : 0;
        int amount = goes && action == PadAction.OUT ? allow.stream().mapToInt(entry -> entry.terms().amount()).filter(number -> number > 0).findFirst().orElse(0) : 0;
        boolean same = is.passes() == goes && is.keep() == keep && is.amount() == amount;
        for (int slot = 0; same && goes && slot < SLOTS + 14; slot++) {
            int at = slot;
            boolean may = (allow.isEmpty() || allow.stream().anyMatch(entry -> entry.terms().slots().has(at)))
                    && fit.stream().noneMatch(entry -> entry.blacklist() && entry.terms().slots().has(at));
            same = is.slot(slot) == may;
        }
        said[is.passes() ? 0 : 1]++;
        said[2] += keep > 0 ? 1 : 0;
        said[3] += goes && where(is).contains("0") ? 1 : 0;
        if (!same) {
            wrong.add(what + " by " + action + ": " + is + ", and the entries say goes " + goes + ", Keep " + keep + ", Amount " + amount + " of " + fit + " among " + about.size());
        }
    }

    // ------------------------------------------------------------------ a save and the wire

    /** A Filter is the same out of a save, off the wire and through the gate a client's one goes through, and stacks with itself then. */
    @GameTest(template = EMPTY)
    public static void aFilterComesBackAsItWas(GameTestHelper helper) {
        RegistryAccess registries = helper.getLevel().registryAccess();
        RegistryOps<Tag> ops = registries.createSerializationContext(NbtOps.INSTANCE);
        RandomSource random = RandomSource.create(SEED);
        List<ItemStack> things = things(random, registries);
        List<String> wrong = new ArrayList<>();
        for (int round = 0; round < 1_500; round++) {
            FilterContents filter = FilterContents.EMPTY;
            for (int each = random.nextInt(8); each >= 0; each--) {
                filter = filter.add(entry(random, things));
            }
            FilterContents saved = FilterContents.CODEC.encodeStart(ops, filter).flatMap(tag -> FilterContents.CODEC.parse(ops, tag)).getOrThrow();
            RegistryFriendlyByteBuf wire = new RegistryFriendlyByteBuf(Unpooled.buffer(), registries, net.neoforged.neoforge.network.connection.ConnectionType.NEOFORGE);
            FilterContents.STREAM_CODEC.encode(wire, filter);
            FilterContents sent = FilterContents.STREAM_CODEC.decode(wire);
            FilterContents asSent = filter.asSentByAClient(registries);
            if (!saved.equals(filter) || !sent.equals(filter) || !asSent.equals(filter) || saved.hashCode() != filter.hashCode() || sent.hashCode() != filter.hashCode()) {
                wrong.add(filter.entries() + " is " + saved.entries() + " out of a save, " + sent.entries() + " off the wire and " + asSent.entries() + " from a client");
            }
            if (wire.isReadable()) {
                wrong.add(wire.readableBytes() + " bytes are left on the wire");
            }
            FilterContents twice = filter.withItemsOf(things).withItemsOf(things);
            if (!twice.equals(filter.withItemsOf(things)) || !filter.withEntriesOf(filter).equals(filter)) {
                wrong.add("the same things taken twice are there twice in " + twice.size() + " of " + filter.withItemsOf(things).size());
            }
            for (ItemStack thing : things) {
                if (twice.entries().stream().noneMatch(entry -> entry.kind() == FilterContents.Kind.EXACT && entry.matches(thing))) {
                    wrong.add(thing + " was taken into a Filter and no entry fits it");
                }
            }
            FilterContents.Entry more = entry(random, things);
            if (!filter.add(more).remove(filter.size()).equals(filter)) {
                wrong.add("an entry added and taken off again leaves another Filter");
            }
        }
        wrong.stream().limit(10).forEach(what -> ActualGenerators.LOGGER.info("[prop] {}", what));
        ActualGenerators.LOGGER.info("[prop] filters saved and sent: {} wrong", wrong.size());
        helper.assertTrue(wrong.isEmpty(), wrong.size() + " Filters came back as others: " + wrong.stream().limit(2).toList());
        helper.succeed();
    }

    // ------------------------------------------------------------------ names and slots

    /** A name with stars and bars fits what the same written as an expression fits, and is typed, saved and read as the same. */
    @GameTest(template = EMPTY)
    public static void aNameFitsWhatItsStarsSay(GameTestHelper helper) {
        RandomSource random = RandomSource.create(SEED);
        List<String> wrong = new ArrayList<>();
        int fits = 0;
        int asked = 0;
        List<Item> items = BuiltInRegistries.ITEM.stream().filter(item -> item != Items.AIR).toList();
        for (int round = 0; round < 6_000; round++) {
            ItemStack stack = new ItemStack(one(random, items));
            String id = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
            String path = id.substring(id.indexOf(':') + 1);
            StringBuilder typed = new StringBuilder();
            for (int choice = random.nextInt(2); choice >= 0; choice--) {
                // Pieces cut out of a name there is, in their order or not, with stars about them.
                String from = one(random, List.of(path, path, id, stack.getHoverName().getString(), "zz_top"));
                if (from.isEmpty()) {
                    from = path; // A mod may have an item that has no name.
                }
                for (int piece = random.nextInt(3); piece >= 0; piece--) {
                    int start = random.nextInt(from.length());
                    typed.append(random.nextInt(3) == 0 ? "*" : "").append(random.nextInt(4) == 0 ? from : from.substring(start, Math.min(from.length(), start + 1 + random.nextInt(5))))
                            .append(random.nextInt(3) == 0 ? "*" : "");
                }
                typed.append(choice > 0 ? "|" : "");
            }
            NamePattern name = NamePattern.of(typed.toString());
            if (!NamePattern.of(name.text()).equals(name)) {
                wrong.add("'" + typed + "' is kept as '" + name + "' and read back as '" + NamePattern.of(name.text()) + "'");
            }
            if (name.isBlank()) {
                continue;
            }
            boolean should = false;
            for (String choice : name.text().toLowerCase(java.util.Locale.ROOT).split("\\|")) {
                if (choice.isBlank()) {
                    continue;
                }
                String wanted = choice.strip();
                StringBuilder expression = new StringBuilder();
                for (String piece : wanted.split("\\*", -1)) {
                    expression.append(expression.isEmpty() ? "" : ".*").append(piece.isEmpty() ? "(?:)" : Pattern.quote(piece));
                }
                Pattern pattern = Pattern.compile(wanted.contains("*") ? expression.toString() : ".*" + expression + ".*", Pattern.DOTALL);
                for (String called : List.of(id, path, path.replace('_', ' '), stack.getHoverName().getString().toLowerCase(java.util.Locale.ROOT))) {
                    should |= pattern.matcher(called).matches();
                }
            }
            boolean does = FilterContents.Entry.ofName(name).matches(stack);
            asked++;
            fits += does ? 1 : 0;
            if (does != should) {
                wrong.add("'" + name + "' " + (does ? "fits " : "does not fit ") + id);
            }
        }
        ActualGenerators.LOGGER.info("[prop] names: {} of {} fit, {} wrong", fits, asked, wrong.size());
        wrong.stream().limit(10).forEach(what -> ActualGenerators.LOGGER.info("[prop] {}", what));
        helper.assertTrue(wrong.isEmpty(), wrong.size() + " names fit something else than their stars say: " + wrong.stream().limit(5).toList());
        helper.assertTrue(fits > 1_000 && asked - fits > 500, "the rig: " + fits + " of " + asked + " names fit");
        helper.succeed();
    }

    /** A list of slots typed anyhow has the slots that were typed, is written at its shortest, and read back is the same list. */
    @GameTest(template = EMPTY)
    public static void aListOfSlotsHasTheSlotsThatWereTyped(GameTestHelper helper) {
        RandomSource random = RandomSource.create(SEED);
        List<String> wrong = new ArrayList<>();
        for (int round = 0; round < 5_000; round++) {
            boolean[] should = new boolean[10_050];
            List<String> parts = new ArrayList<>();
            int most = one(random, List.of(30, 300, 9_999));
            for (int part = random.nextInt(12); part >= 0; part--) {
                int from = 1 + random.nextInt(most);
                int to = random.nextBoolean() ? from : Math.min(9_999, from + random.nextInt(20));
                for (int slot = from; slot <= to; slot++) {
                    should[slot - 1] = true;
                }
                parts.add(from == to && random.nextBoolean() ? "" + from : from + one(random, List.of("-", " - ")) + to);
            }
            String typed = String.join(one(random, List.of(",", ", ", " ,, ")), parts);
            SlotList list = SlotList.parse(typed);
            if (list == null) {
                wrong.add("'" + typed + "' is no list");
                continue;
            }
            for (int slot = 0; slot < should.length; slot++) {
                if (list.has(slot) != should[slot]) {
                    wrong.add("'" + typed + "' " + (list.has(slot) ? "has" : "lacks") + " slot " + (slot + 1));
                    break;
                }
            }
            if (!list.equals(SlotList.parse(list.text())) || list.text().length() > SlotList.LONGEST) {
                wrong.add("'" + typed + "' is written '" + list.text() + "'");
            }
        }
        wrong.stream().limit(10).forEach(what -> ActualGenerators.LOGGER.info("[prop] {}", what));
        helper.assertTrue(wrong.isEmpty(), wrong.size() + " lists of slots are others than were typed: " + wrong.stream().limit(5).toList());
        helper.succeed();
    }
}
