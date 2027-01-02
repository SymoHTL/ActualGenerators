package dev.symo.actualgenerators.menu;

import dev.symo.actualgenerators.logistics.FilterContents;
import dev.symo.actualgenerators.logistics.NetworkLedger;
import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.logistics.PadRef;
import dev.symo.actualgenerators.logistics.StandingPads;
import dev.symo.actualgenerators.menu.StatisticsMenu.Name;
import dev.symo.actualgenerators.menu.StatisticsMenu.Page;
import dev.symo.actualgenerators.menu.StatisticsMenu.Row;
import dev.symo.actualgenerators.menu.StatisticsMenu.Told;
import dev.symo.actualgenerators.network.Costly;
import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.stats.Book;
import dev.symo.actualgenerators.stats.Ledger;
import dev.symo.actualgenerators.stats.Range;
import dev.symo.actualgenerators.stats.Series;
import dev.symo.actualgenerators.stats.Subject;
import net.minecraft.core.GlobalPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** The server's side of an open {@link StatisticsMenu}: which page and which lines the player looks at, and what they say. */
final class StatisticsTeller {
    /** Lines put on the graph for a player who has picked none. */
    private static final int BUSIEST = 3;
    private static final long[] NO_LINE = {};

    /** One entry of a list before it is known to be in sight. */
    private record Item(int id, @Nullable Object what, @Nullable Series line, long amount, int why) {
    }

    /** The lines of one page's graph by their colours, 0 for none. */
    private static final class Picks {
        private final @Nullable Integer[] ids = new Integer[StatisticsMenu.PICKS];
        private final long[] since = new long[StatisticsMenu.PICKS];
        private long clicks;
        /** From the first click on the page on: until then the busiest are shown, whichever those are. */
        private boolean byHand;

        int of(int id) {
            return Arrays.asList(ids).indexOf(id);
        }

        private void put(int at, int id) {
            ids[at] = id;
            since[at] = ++clicks;
        }

        /** Shows these. One that was shown keeps its colour. */
        void follow(List<Integer> wanted) {
            keep(wanted);
            for (int id : wanted) {
                if (of(id) < 0) {
                    put(Arrays.asList(ids).indexOf(null), id);
                }
            }
        }

        /** Lets go of whatever is not among these. */
        void keep(List<Integer> there) {
            for (int at = 0; at < ids.length; at++) {
                if (ids[at] != null && !there.contains(ids[at])) {
                    ids[at] = null;
                }
            }
        }

        /** Puts one on the graph or takes it off; where there is no more room the one that is on it longest makes some. */
        void toggle(int id) {
            byHand = true;
            int at = of(id);
            if (at >= 0) {
                ids[at] = null;
                return;
            }
            int free = Arrays.asList(ids).indexOf(null);
            if (free < 0) {
                free = 0;
                for (int one = 1; one < ids.length; one++) {
                    free = since[one] < since[free] ? one : free;
                }
            }
            put(free, id);
        }
    }

    private final StatisticsSource source;
    private final List<Page> pages;
    private final boolean block;
    private Page page;
    private Range range = Range.MINUTE;
    private int scroll;
    private final Map<Page, Picks> picks = new EnumMap<>(Page.class);

    private @Nullable Ledger toldOf;
    private long toldSecond = -1;
    /** Since it was last told: the answer comes at once, or in the next tick to somebody who clicked too often in this one. */
    private boolean clicked;
    private final Map<Integer, Name> toldNames = new HashMap<>();
    /** The ids the open page's lines had when it was last told, the only ones a click can mean. */
    private List<Integer> toldLines = List.of();

    private @Nullable StandingPads standing;
    private final Map<PadRef, Integer> standingIds = new HashMap<>();

    StatisticsTeller(StatisticsSource source, List<Page> pages) {
        this.source = source;
        this.pages = pages;
        this.page = pages.getFirst();
        this.block = source instanceof StatisticsSource.OfBlock;
    }

    boolean isOpenTo(Player player) {
        return source.isOpenTo(player);
    }

    boolean press(int id) {
        if (id >= StatisticsMenu.BUTTON_RANGE_BASE && id < StatisticsMenu.BUTTON_RANGE_BASE + Range.values().length) {
            range = Range.byOrdinal(id - StatisticsMenu.BUTTON_RANGE_BASE);
            scroll = 0;
        } else if (id >= StatisticsMenu.BUTTON_PAGE_BASE && id < StatisticsMenu.BUTTON_PAGE_BASE + Page.values().length) {
            Page picked = Page.byOrdinal(id - StatisticsMenu.BUTTON_PAGE_BASE);
            if (!pages.contains(picked)) {
                return false;
            }
            page = picked;
            scroll = 0;
        } else if (id == StatisticsMenu.BUTTON_SCROLL_UP) {
            scroll = Math.max(0, scroll - 1);
        } else if (id == StatisticsMenu.BUTTON_SCROLL_DOWN) {
            // Held to the list's end when it is told.
            scroll++;
        } else if (id >= StatisticsMenu.BUTTON_SCROLL_TO_BASE) {
            scroll = id - StatisticsMenu.BUTTON_SCROLL_TO_BASE;
        } else if (toldLines.contains(id - StatisticsMenu.BUTTON_LINE_BASE)) {
            picksOf(page).toggle(id - StatisticsMenu.BUTTON_LINE_BASE);
        } else {
            return false;
        }
        clicked = true;
        return true;
    }

    private Picks picksOf(Page page) {
        return picks.computeIfAbsent(page, none -> new Picks());
    }

    Optional<Told> look(ServerPlayer viewer) {
        Ledger ledger = source.watch();
        if (ledger == null) {
            return Optional.empty();
        }
        if (page == Page.PADS && ledger instanceof NetworkLedger network && source instanceof StatisticsSource.OfNetwork of) {
            standing = standing == null ? new StandingPads(of.manager(), of.network()) : standing;
            standing.look(network);
        }
        if (ledger == toldOf && ledger.now() == toldSecond && !(clicked && Costly.allows(viewer))) {
            return Optional.empty();
        }
        clicked = false;
        toldOf = ledger;
        toldSecond = ledger.now();
        return Optional.of(tell(ledger));
    }

    // ------------------------------------------------------------------ the page

    private Told tell(Ledger ledger) {
        boolean two = StatisticsMenu.isTwoLists(page, block);
        List<Item> lines = new ArrayList<>();
        List<List<Item>> lists = lists(ledger, lines);
        toldLines = lines.stream().map(Item::id).toList();
        Picks picked = picksOf(page);
        if (picked.byHand) {
            picked.keep(toldLines);
        } else {
            picked.follow(shownFirst(two, lists));
        }

        // Two lists have their heads on the top row; what is under those scrolls. One list goes on in the other half.
        int step = two ? StatisticsMenu.HALF - 1 : StatisticsMenu.HALF;
        int scrolls = 0;
        for (List<Item> list : lists) {
            scrolls = Math.max(scrolls, Math.ceilDiv(two ? list.size() - 1 : list.size(), step) - (two ? 1 : 2));
        }
        scroll = Math.min(scroll, scrolls);
        int[] places = new int[StatisticsMenu.ROWS];
        List<Row> rows = new ArrayList<>();
        List<Name> names = new ArrayList<>();
        for (int place = 0; place < places.length; place++) {
            List<Item> list = lists.get(two ? place / StatisticsMenu.HALF : 0);
            int row = two ? place % StatisticsMenu.HALF : place;
            int at = two && row == 0 ? 0 : row + scroll * step;
            if (at < list.size()) {
                add(ledger, list.get(at), place, picked, rows, names);
            }
        }
        for (Item line : lines) {
            if (picked.of(line.id()) >= 0 && rows.stream().noneMatch(row -> row.id() == line.id())) {
                add(ledger, line, -1, picked, rows, names);
            }
        }
        return new Told(page, range, scroll, scrolls, (int) Math.min(Integer.MAX_VALUE, ledger.now()),
                page != Page.PADS || standing == null || standing.standing() == null ? -1 : standing.standing().size(), rows, names);
    }

    /** What the graph shows until the player has picked: the two totals of what goes in and out, or the busiest. */
    private List<Integer> shownFirst(boolean two, List<List<Item>> lists) {
        if (two && page != Page.PADS) {
            return List.of(lists.get(0).getFirst().id(), lists.get(1).getFirst().id());
        }
        return lists.getFirst().stream().map(Item::id).filter(id -> id >= 0 || id == StatisticsMenu.STORED).limit(BUSIEST).toList();
    }

    private void add(Ledger ledger, Item item, int place, Picks picked, List<Row> rows, List<Name> names) {
        rows.add(new Row(item.id(), place, picked.of(item.id()), item.why(),
                item.line() == null ? NO_LINE : item.line().columns(range, ledger.now(), Series.COLUMNS)));
        if (item.what() != null) {
            Name name = name(item.id(), item.what());
            if (!name.equals(toldNames.put(item.id(), name))) {
                names.add(name);
            }
        }
    }

    // ------------------------------------------------------------------ the lists

    /** The lists of the open page; and every line there is of it, whether or not anything of it moved in the picked time. */
    private List<List<Item>> lists(Ledger ledger, List<Item> lines) {
        return switch (page) {
            case ITEMS -> block ? ofAStore(ledger, Subject.ITEMS_IN, Subject.ITEMS_OUT, Subject.ITEMS_VOIDED, lines) : one(ledger, Subject.ITEMS, lines);
            case FLUIDS -> block ? ofAStore(ledger, Subject.FLUIDS_IN, Subject.FLUIDS_OUT, Subject.FLUIDS_VOIDED, lines) : one(ledger, Subject.FLUIDS, lines);
            case CHEMICALS -> one(ledger, Subject.CHEMICALS, lines);
            case ENERGY -> both(ledger, Subject.ENERGY_IN, Subject.ENERGY_OUT, lines);
            case PADS -> List.of(under(StatisticsMenu.ALL_PADS, ledger, Subject.PADS, StatisticsMenu.OTHERS_IN, lines), standingStill());
            case STORED -> {
                Item stored = new Item(StatisticsMenu.STORED, null, ledger.stored(), 0, -1);
                lines.add(stored);
                yield List.of(List.of(stored));
            }
        };
    }

    private List<List<Item>> one(Ledger ledger, Subject<?> subject, List<Item> lines) {
        return List.of(busiest(ledger, subject, StatisticsMenu.OTHERS_IN, lines));
    }

    private List<List<Item>> both(Ledger ledger, Subject<?> in, Subject<?> out, List<Item> lines) {
        return List.of(under(StatisticsMenu.TOTAL_IN, ledger, in, StatisticsMenu.OTHERS_IN, lines),
                under(StatisticsMenu.TOTAL_OUT, ledger, out, StatisticsMenu.OTHERS_OUT, lines));
    }

    /** In and out, and under the second total what was destroyed on its way in, where any was. */
    private List<List<Item>> ofAStore(Ledger ledger, Subject<?> in, Subject<?> out, Subject<?> voided, List<Item> lines) {
        List<List<Item>> both = both(ledger, in, out, lines);
        Book<?> book = ledger.written(voided);
        if (book != null) {
            Item destroyed = new Item(StatisticsMenu.DESTROYED, null, book.total(), book.total().sum(range, ledger.now()), -1);
            lines.add(destroyed);
            if (destroyed.amount() > 0) {
                both.get(1).add(1, destroyed);
            }
        }
        return both;
    }

    /** A list with the total of it at its head. */
    private List<Item> under(int total, Ledger ledger, Subject<?> subject, int others, List<Item> lines) {
        Series all = ledger.book(subject).total();
        Item head = new Item(total, null, all, all.sum(range, ledger.now()), -1);
        lines.add(head);
        List<Item> list = new ArrayList<>(List.of(head));
        list.addAll(busiest(ledger, subject, others, lines));
        return list;
    }

    /** What moved in the picked time, the most first; what has no line of its own comes last whatever it adds up to. */
    private <K> List<Item> busiest(Ledger ledger, Subject<K> subject, int others, List<Item> lines) {
        Book<K> book = ledger.written(subject);
        if (book == null) {
            return List.of();
        }
        List<Item> found = new ArrayList<>();
        for (Book.Line<K> line : book.lines()) {
            found.add(new Item(line.id(), line.what(), line.flow(), line.flow().sum(range, ledger.now()), -1));
        }
        // Of two that moved alike the one that came first, so they do not swap places every second.
        found.sort(Comparator.comparingLong(Item::amount).reversed().thenComparingInt(Item::id));
        Series nameless = book.nameless();
        if (nameless != null) {
            found.add(new Item(others, null, nameless, nameless.sum(range, ledger.now()), -1));
        }
        lines.addAll(found);
        found.removeIf(item -> item.amount() <= 0);
        return found;
    }

    private List<Item> standingStill() {
        List<Item> list = new ArrayList<>(List.of(new Item(StatisticsMenu.STANDING, null, null, 0, -1)));
        if (standing != null && standing.standing() != null) {
            for (StandingPads.Standing pad : standing.standing()) {
                int id = standingIds.computeIfAbsent(pad.pad(), none -> StatisticsMenu.STANDING_PADS - standingIds.size());
                list.add(new Item(id, Subject.Place.of(pad.pad()), null, 0, pad.why().ordinal()));
            }
        }
        return list;
    }

    // ------------------------------------------------------------------ names

    private Name name(int id, Object what) {
        return switch (what) {
            case ItemStack stack -> new Name(id, FilterContents.Entry.ofItem(stack), "", Optional.empty());
            case FluidStack fluid -> new Name(id, FilterContents.Entry.ofFluid(fluid), "", Optional.empty());
            case ResourceLocation chemical -> new Name(id, FilterContents.Entry.ofChemical(chemical), "", Optional.empty());
            case Subject.Place place -> name(id, place.at(), place.pad());
            default -> throw new IllegalArgumentException("no name for " + what);
        };
    }

    /** A pad by the block it stands on and its label, an injector by itself. */
    private Name name(int id, GlobalPos at, @Nullable PadRef ref) {
        if (ref == null) {
            return new Name(id, FilterContents.Entry.ofItem(new ItemStack(ModItems.ENERGY_INJECTOR.get())), "", Optional.of(at));
        }
        PadFace pad = source instanceof StatisticsSource.OfNetwork network ? network.manager().loadedPad(ref) : null;
        ItemStack stands = pad == null ? ItemStack.EMPTY : new ItemStack(pad.standsOn());
        return new Name(id, FilterContents.Entry.ofItem(stands.isEmpty() ? new ItemStack(ModItems.LOGIC_PAD.get()) : stands),
                pad == null ? "" : pad.label(), Optional.of(at));
    }
}
