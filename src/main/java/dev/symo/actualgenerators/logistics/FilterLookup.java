package dev.symo.actualgenerators.logistics;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.machine.TransferKind;
import net.minecraft.locale.Language;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.TagsUpdatedEvent;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import org.jetbrains.annotations.Nullable;

/**
 * A filter's entries for one of a pad's actions and what they say about everything they were asked about. The whole
 * list is walked once for a kind of thing and the answer kept, so a filter of 270 entries costs a pad what
 * one of three does; only a thing that carries data of its own (a name, wear, an enchantment) is held
 * against the entries again, and of those only against the few its kind could match. A list that names its items one by
 * one keeps nothing about the others: a wall of filters is asked about every kind that comes by.
 *
 * <p>Both sides of a single-player game ask the same filter, so it is safe to ask from two threads.
 */
@EventBusSubscriber(modid = ActualGenerators.MODID)
public final class FilterLookup {
    /** More kinds than a pack has (FTB Evolution 2: 13,000 items); past it the answers are thrown away and worked out again. */
    private static final int KINDS_KEPT = 1 << 16;
    /** How many answers a table is made for; a list that names fewer items than that never has more answers than items. */
    private static final int USUAL_KINDS = 8;
    /** Counts how often the game's tags were read anew: an answer from before may be wrong. */
    private static volatile int tagsRead;

    private final int builtAt = tagsRead;
    private final Language builtIn = Language.getInstance();
    private final PadAction action;
    private final List<FilterContents.Entry> items;
    private final List<FilterContents.Entry> fluids;
    private final List<FilterContents.Entry> chemicals;
    /** The items this list names one by one, or null when an entry is about more than one item; what is not among them has one answer. */
    private final @Nullable Set<Item> named;
    private final FilterRule unnamed;
    /** Each made with the first answer: a filter is asked about one kind of cargo, and a base has one for every machine. */
    private volatile @Nullable Map<Item, Answer> itemAnswers;
    private volatile @Nullable Map<Fluid, Answer> fluidAnswers;
    private volatile @Nullable Map<ResourceLocation, FilterRule> chemicalAnswers;

    /**
     * What is known about one kind of thing: the rule for one with no data on it, and the entries that one
     * with data has to be held against; none of them when its data changes nothing.
     */
    private record Answer(FilterRule plain, List<FilterContents.Entry> byData) {
        private static final Answer PASS = new Answer(FilterRule.PASS, List.of());
        private static final Answer STOP = new Answer(FilterRule.STOP, List.of());

        private static Answer always(FilterRule rule) {
            return rule == FilterRule.PASS ? PASS : rule == FilterRule.STOP ? STOP : new Answer(rule, List.of());
        }
    }

    FilterLookup(List<FilterContents.Entry> entries, PadAction action) {
        this.action = action;
        items = about(TransferKind.ITEM, entries, action);
        fluids = about(TransferKind.FLUID, entries, action);
        chemicals = about(TransferKind.CHEMICAL, entries, action);
        named = items.stream().allMatch(entry -> entry.kind() == FilterContents.Kind.EXACT)
                ? items.stream().map(entry -> entry.item().getItem()).collect(Collectors.toUnmodifiableSet()) : null;
        unnamed = allowsSome(items) ? FilterRule.STOP : FilterRule.PASS;
    }

    private static List<FilterContents.Entry> about(TransferKind cargo, List<FilterContents.Entry> entries, PadAction action) {
        return entries.stream().filter(entry -> entry.on(action) && entry.isAbout(cargo)).toList();
    }

    /** The game has read its tags, at the start or on a reload; in a single-player world once for each side. */
    @SubscribeEvent
    public static synchronized void onTagsRead(TagsUpdatedEvent event) {
        tagsRead++;
    }

    /** Goes up whenever the game has read its tags again. */
    static int tagsRead() {
        return tagsRead;
    }

    /** Whether a tag or a name may have changed since. */
    boolean isStale() {
        return builtAt != tagsRead || builtIn != Language.getInstance();
    }

    /** Whether an entry lets some of this cargo through by name, rather than none being there to stop it. */
    boolean allowsSome(TransferKind cargo) {
        return allowsSome(cargo == TransferKind.ITEM ? items : cargo == TransferKind.FLUID ? fluids : chemicals);
    }

    private static boolean allowsSome(List<FilterContents.Entry> entries) {
        for (FilterContents.Entry entry : entries) {
            if (!entry.blacklist()) {
                return true;
            }
        }
        return false;
    }

    FilterRule of(ItemStack stack) {
        if (items.isEmpty()) {
            return FilterRule.PASS;
        }
        if (named != null && !named.contains(stack.getItem())) {
            return unnamed;
        }
        Map<Item, Answer> answers = itemAnswers;
        if (answers == null) {
            answers = new ConcurrentHashMap<>(named == null ? USUAL_KINDS : Math.min(named.size(), USUAL_KINDS));
            itemAnswers = answers;
        }
        Answer answer = kept(answers, stack.getItem(), item -> {
            ItemStack plain = new ItemStack(item);
            ThingNames names = ThingNames.of(plain);
            return answer(items, names, entry -> entry.mayMatch(plain, names), entry -> entry.matches(plain, names));
        });
        if (answer.byData.isEmpty() || stack.isComponentsPatchEmpty()) {
            return answer.plain;
        }
        ThingNames names = ThingNames.of(stack);
        return rule(answer.byData, true, allowsSome(items), entry -> entry.matches(stack, names));
    }

    FilterRule of(FluidStack stack) {
        if (fluids.isEmpty()) {
            return FilterRule.PASS;
        }
        Map<Fluid, Answer> answers = fluidAnswers;
        if (answers == null) {
            answers = new ConcurrentHashMap<>();
            fluidAnswers = answers;
        }
        Answer answer = kept(answers, stack.getFluid(), fluid -> {
            FluidStack plain = new FluidStack(fluid, 1);
            ThingNames names = ThingNames.of(plain);
            return answer(fluids, names, entry -> entry.mayMatch(plain, names), entry -> entry.matches(plain, names));
        });
        if (answer.byData.isEmpty() || stack.isComponentsPatchEmpty()) {
            return answer.plain;
        }
        ThingNames names = ThingNames.of(stack);
        return rule(answer.byData, false, allowsSome(fluids), entry -> entry.matches(stack, names));
    }

    /** A chemical has no data: its id says it all. */
    FilterRule of(ResourceLocation chemical) {
        if (chemicals.isEmpty()) {
            return FilterRule.PASS;
        }
        Map<ResourceLocation, FilterRule> answers = chemicalAnswers;
        if (answers == null) {
            answers = new ConcurrentHashMap<>();
            chemicalAnswers = answers;
        }
        return kept(answers, chemical, id -> {
            ThingNames names = ThingNames.of(id);
            return rule(chemicals, false, allowsSome(chemicals), entry -> entry.matchesChemical(names));
        });
    }

    private static <K, V> V kept(Map<K, V> answers, K thing, Function<K, V> workOut) {
        V answer = answers.get(thing);
        if (answer == null) {
            if (answers.size() >= KINDS_KEPT) {
                answers.clear();
            }
            answer = workOut.apply(thing);
            answers.put(thing, answer);
        }
        return answer;
    }

    private Answer answer(List<FilterContents.Entry> entries, ThingNames names, Predicate<FilterContents.Entry> mayMatch,
                          Predicate<FilterContents.Entry> matches) {
        List<FilterContents.Entry> near = new ArrayList<>();
        boolean byData = false;
        for (FilterContents.Entry entry : entries) {
            if (mayMatch.test(entry)) {
                near.add(entry);
                byData |= entry.readsData(names);
            }
        }
        FilterRule plain = rule(near, entries == items, allowsSome(entries), matches);
        return byData ? new Answer(plain, List.copyOf(near)) : Answer.always(plain);
    }

    /**
     * All entries that match, taken together. One that blocks stops it, or keeps it out of the slots it
     * names; of those that allow it the first with a Keep gives the Keep, the first with an Amount the
     * Amount, and it may use the slots of any of them. A Block for some slots is one for all of them where nobody asks for a
     * slot: at a pad's own door, and for a fluid or a chemical.
     *
     * @param ofItems     whether it is an item that is asked about: nothing else lies in slots
     * @param someAllowed whether the list allows anything by name: then what no entry allows is stopped
     */
    private FilterRule rule(List<FilterContents.Entry> entries, boolean ofItems, boolean someAllowed, Predicate<FilterContents.Entry> matches) {
        boolean allowed = !someAllowed;
        boolean bySlot = ofItems && action != PadAction.PUSH;
        int keep = 0;
        int amount = 0;
        SlotList only = null;
        SlotList never = null;
        for (FilterContents.Entry entry : entries) {
            if (!matches.test(entry)) {
                continue;
            }
            FilterTerms terms = entry.terms();
            if (entry.blacklist()) {
                if (!bySlot || terms.slots().isAll()) {
                    return FilterRule.STOP;
                }
                never = never == null ? terms.slots() : never.with(terms.slots());
                continue;
            }
            boolean everySlotAlready = allowed && only == null;
            only = everySlotAlready || terms.slots().isAll() ? null : only == null ? terms.slots() : only.with(terms.slots());
            allowed = true;
            keep = keep > 0 ? keep : terms.keep();
            amount = amount > 0 || action != PadAction.OUT ? amount : terms.amount();
        }
        if (!allowed) {
            return FilterRule.STOP;
        }
        return keep == 0 && amount == 0 && only == null && never == null ? FilterRule.PASS
                : new FilterRule(true, keep, amount, only, never);
    }
}
