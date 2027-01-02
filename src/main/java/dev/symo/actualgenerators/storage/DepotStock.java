package dev.symo.actualgenerators.storage;

import com.google.common.math.LongMath;
import dev.symo.actualgenerators.machine.NotSaved;
import dev.symo.actualgenerators.machine.multiblock.StoreItems;
import dev.symo.actualgenerators.stats.Book;
import dev.symo.actualgenerators.stats.Ledger;
import dev.symo.actualgenerators.stats.Subject;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2LongOpenHashMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.DoubleSupplier;
import java.util.function.LongSupplier;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * Every Crate of a Depot as one inventory: what its hatches, its front and its window work on.
 *
 * <p>One slot for every kind that is in it, in one form. An item is a kind of its own; with a Compression Add-on
 * all forms of a metal are one, and its slot shows the ingots, or the form a player chose for it ({@link ShownForms}), or what
 * the Filter of a hatch lets out instead. A slot for each form that says how many there could be of it would have an AE2 network
 * count the same iron three times: where a kind is shown in all of its forms, they are the digits of one number, the largest
 * first, and add up to what is there ({@link #listed}). What may be taken out is any form that gets past the Filter, as
 * long as there is enough of the kind, whatever its slots say. After them comes an empty slot
 * for every empty Crate ({@link #emptySlots}), which take the other forms, and the kinds that are not there
 * yet.
 *
 * <p>A kind fills the Crates it has before it takes another, and gives from the last one first. It goes in and out by the
 * smallest form: one of a large form may be more than a Crate holds, and lies in several of them.
 *
 * <p>The table is written once, by a walk over the inside, and kept along from then on: every
 * change goes through here. It is thrown away when a Crate comes or goes (or its chunk does), and
 * when the recipes are reloaded. A kind whose last item is gone keeps its slots until the next
 * tick, so whoever is walking the slots does not have them move under it.
 *
 * <p>The more Crates it counts, the more each of them holds ({@link StoreBlockEntity#together}), and the ring round its
 * walls makes that many times as much. The factor is worked out when they are counted and told to every one of them. A
 * Crate that holds more than that leaves it room for, since others or the ring went, keeps it.
 *
 * <p>With a Void Add-on what comes in of a kind it has is taken although there is no room for it, or although there is enough of it,
 * and is gone ({@link Surplus}). Nothing that lies in a Crate ever is.
 */
public final class DepotStock implements StoreItems {
    /** One kind and the Crates it is in; {@code count} in its smallest form, over all of them. */
    public static final class Holding {
        private final ItemFamily family;
        private final List<CrateBlockEntity> crates = new ArrayList<>();
        private final ItemStack[] shown;
        private long count;
        /** What lies in its Crates beyond what they have room for now, in the smallest form: some or the ring went, or a config got smaller. */
        @NotSaved("worked out with the factor")
        private long over;
        /**
         * So many of its Crates from the first on have no room, as far as anybody has looked: a Depot has hundreds, and what
         * goes in goes into the first that has some.
         */
        @NotSaved("found again by the next that goes in")
        private int full;
        /** For each form the lines it is counted on, coming in and going out, so no item is looked up by name. */
        @NotSaved("statistics are never saved")
        private final Book.@Nullable Line<?>[] in;
        @NotSaved("statistics are never saved")
        private final Book.@Nullable Line<?>[] out;
        @NotSaved("statistics are never saved")
        private final Book.@Nullable Line<?>[] voided;
        /** What its Crates hold beside it that makes no whole one, of what was counted in a smaller form once; see {@link CrateBlockEntity#odd}. */
        @NotSaved("added up with its Crates")
        private ItemStack oddOnes = ItemStack.EMPTY;
        @NotSaved("added up with its Crates")
        private long odd;
        /** The form it is shown in to whatever reads the slots, or {@link ShownForms#ALL}, and the first of its slots. */
        @NotSaved("laid with the slots")
        private int shownAs;
        @NotSaved("laid with the slots")
        private int firstSlot;

        private Holding(ItemFamily family) {
            this.family = family;
            int forms = family.forms().size();
            this.shown = new ItemStack[forms];
            this.in = new Book.Line<?>[forms];
            this.out = new Book.Line<?>[forms];
            this.voided = new Book.Line<?>[forms];
        }

        /** How many it is in the form everybody counts it in: ingots, not nuggets. */
        private long inMain() {
            return count / family.unit(family.main());
        }

        public ItemFamily family() {
            return family;
        }

        public long count() {
            return count;
        }

        public int crates() {
            return crates.size();
        }

        /** How many smaller ones lie in its Crates beside it, and come out last. */
        public long odd() {
            return odd;
        }

        public ItemStack oddOnes() {
            return oddOnes;
        }

        /** The form pipes and storage systems see it in, or {@link ShownForms#ALL}. */
        public int shownAs() {
            return shownAs;
        }

        private boolean showsAll() {
            return shownAs == ShownForms.ALL;
        }

        /** Counts its Crates again: their sum may have been more than a long holds, and what lies over goes down only. */
        private void add(double factor) {
            long capacity = CrateBlockEntity.capacityFor(family, factor);
            count = 0;
            over = 0;
            full = 0;
            odd = 0;
            oddOnes = ItemStack.EMPTY;
            for (CrateBlockEntity crate : crates) {
                if (crate.odd() > 0 && (odd == 0 || ItemStack.isSameItemSameComponents(oddOnes, crate.oddOnes()))) {
                    odd += crate.odd();
                    oddOnes = crate.oddOnes();
                }
                count = LongMath.saturatedAdd(count, crate.count());
                over = LongMath.saturatedAdd(over, Math.max(0, crate.count() - capacity));
            }
        }

        /** Takes from one of its Crates, and counts what lay over in it down: a walk over hundreds of them for every stack is none. */
        private long takeFrom(CrateBlockEntity crate, long pieces, double factor) {
            if (over == 0) {
                return crate.take(pieces);
            }
            long had = crate.count();
            long capacity = CrateBlockEntity.capacityFor(family, factor);
            long taken = crate.take(pieces);
            if (over < Long.MAX_VALUE) {
                over -= Math.max(0, had - capacity) - Math.max(0, had - taken - capacity);
            }
            return taken;
        }

        /** How many more of its smallest form go into its Crates. */
        private long room(double factor) {
            long capacity = CrateBlockEntity.capacityFor(family, factor);
            if (count < Long.MAX_VALUE && over < Long.MAX_VALUE) {
                return capacity * crates.size() - (count - over);
            }
            return crates.stream().mapToLong(crate -> Math.max(0, capacity - crate.count())).sum();
        }
    }

    /** One slot: a kind, and the form it has there. */
    private record Place(Holding holding, int form) {
    }

    private final Consumer<Consumer<CrateBlockEntity>> inside;
    private final LongSupplier chunksMissing;
    private final Supplier<@Nullable Level> level;
    private final DoubleSupplier ring;
    private final Runnable onChanged;
    private final Supplier<@Nullable Ledger> ledger;
    private final BooleanSupplier compresses;
    private final Supplier<@Nullable Surplus> surplus;
    private final ShownForms shownForms;

    /** Whether the forms of a metal are one kind: what the Compression Add-on said when the Crates were counted. */
    @NotSaved("asked again by the first look at the inside")
    private boolean packs;
    private @Nullable Object recipes;
    private final Map<ItemFamily, Holding> holdings = new LinkedHashMap<>();
    private final List<CrateBlockEntity> empties = new ArrayList<>();
    private final List<Place> slots = new ArrayList<>();
    /** Whether a kind is there in more than one form: an empty slot takes those that no slot shows. */
    @NotSaved("laid with the slots")
    private boolean otherForms;
    /** Whether a Crate has more of something than there is a number for in the smallest form of its kind ({@link CrateBlockEntity}), and is a kind of its own. */
    @NotSaved("laid with the slots")
    private boolean anyApart;
    @NotSaved("counted again by the first look at the inside")
    private int crates;
    /** The Crates that make it as dense as it is: those counted, and while a chunk of it is away those there were before. */
    @NotSaved("counted again by the first look at the inside")
    private int standing;
    /** The config's two numbers and the ring's that a Crate's room was worked out with. */
    @NotSaved("worked out again by the first look at the inside")
    private final double[] measuredBy = new double[3];
    @NotSaved("worked out again by the first look at the inside")
    private double factor = 1;
    @NotSaved("counted again by the first look at the inside")
    private long items;
    /** Game time a kind ran out at, -1 for none: its slots go with the next tick. */
    @NotSaved("a note for the next tick: the first look after a load lists only what there is")
    private long ranOutAt = -1;
    /** Which of the Depot's chunks were away when the Crates were counted, and when that was last asked. */
    @NotSaved("counted again by the first look at the inside")
    private long countedWithout;
    @NotSaved("counted again by the first look at the inside")
    private long askedAt = -1;

    /** {@code inside} hands every Crate that stands in the Depot, in a chunk that is there, to whoever asks. */
    DepotStock(Consumer<Consumer<CrateBlockEntity>> inside, LongSupplier chunksMissing, Supplier<@Nullable Level> level, DoubleSupplier ring,
               Runnable onChanged, Supplier<@Nullable Ledger> ledger, BooleanSupplier compresses, Supplier<@Nullable Surplus> surplus,
               ShownForms shownForms) {
        this.inside = inside;
        this.chunksMissing = chunksMissing;
        this.level = level;
        this.ring = ring;
        this.onChanged = onChanged;
        this.ledger = ledger;
        this.compresses = compresses;
        this.surplus = surplus;
        this.shownForms = shownForms;
    }

    /** Another form was chosen for a kind: its slots are others from now on. */
    void shownAnew() {
        if (recipes != null) {
            laySlots();
        }
        onChanged.run();
    }

    /** The table is no longer true: the next question writes it again. */
    void forget() {
        if (recipes != null) {
            recipes = null;
            onChanged.run();
        }
    }

    private boolean look() {
        if (!(level.get() instanceof ServerLevel server)) {
            return false;
        }
        if (packs != compresses.getAsBoolean()) {
            packs = !packs;
            forget();
        }
        if (askedAt != server.getGameTime()) {
            askedAt = server.getGameTime();
            long missing = chunksMissing.getAsLong();
            if (missing != countedWithout) {
                countedWithout = missing;
                forget();
            }
            if (measuresAnew() && recipes != null) {
                // The config was read again, or the ring is another one.
                tellTheCrates();
            }
        }
        if (recipes == null || !ItemFamily.isCurrent(server, recipes)) {
            recipes = server.getRecipeManager();
            holdings.clear();
            empties.clear();
            crates = 0;
            inside.accept(this::count);
            standing = countedWithout == 0 ? crates : Math.max(crates, standing);
            tellTheCrates();
            laySlots();
        } else if (ranOutAt >= 0 && ranOutAt != server.getGameTime()) {
            holdings.values().removeIf(holding -> holding.count <= 0);
            laySlots();
        }
        return true;
    }

    private void count(CrateBlockEntity crate) {
        crates++;
        crate.countedBy(this, packs);
        ItemFamily family = crate.family();
        if (family == null) {
            empties.add(crate);
            return;
        }
        Holding holding = holdings.computeIfAbsent(family, Holding::new);
        holding.crates.add(crate);
    }

    /** What a stack counts as in here. Only after a {@link #look}. */
    private ItemFamily kindOf(ItemStack stack) {
        return packs && level.get() instanceof ServerLevel server ? ItemFamily.of(server, stack) : ItemFamily.alone(stack);
    }

    /** Reads what a Crate's room comes from; whether any of it is another number than the last time. */
    private boolean measuresAnew() {
        double items = CrateBlockEntity.itemsFor(1, Integer.MAX_VALUE);
        double largest = StoreBlockEntity.sizeFactor(1);
        double round = ring.getAsDouble();
        if (items == measuredBy[0] && largest == measuredBy[1] && round == measuredBy[2]) {
            return false;
        }
        measuredBy[0] = items;
        measuredBy[1] = largest;
        measuredBy[2] = round;
        return true;
    }

    /** From here on a Depot holds more than anybody counts: one Crate alone is as large as any gets. */
    public static final long MOST_ITEMS = CrateBlockEntity.MOST;

    /** Items in a Depot with this many Crates and that ring, all of them full: a metal's in ingots, and up to what a long counts. */
    public static long itemsIn(int crates, @Nullable StorageRing ring) {
        double factor = StoreBlockEntity.together(crates) * StorageRing.factorOf(ring);
        return LongMath.saturatedMultiply(CrateBlockEntity.itemsFor(factor, CrateBlockEntity.MOST), crates);
    }

    /** Works out how much they hold now, and adds up what is in them by it. */
    private void tellTheCrates() {
        measuresAnew();
        factor = StoreBlockEntity.together(standing) * measuredBy[2];
        empties.forEach(crate -> crate.standsWith(factor));
        for (Holding holding : holdings.values()) {
            holding.crates.forEach(crate -> crate.standsWith(factor));
            holding.add(factor);
        }
        addItems();
    }

    private void addItems() {
        items = 0;
        holdings.values().forEach(holding -> items = LongMath.saturatedAdd(items, holding.inMain()));
    }

    private void laySlots() {
        ranOutAt = -1;
        slots.clear();
        otherForms = false;
        anyApart = false;
        holdings.values().forEach(this::laySlot);
    }

    private void laySlot(Holding holding) {
        int forms = holding.family.forms().size();
        holding.firstSlot = slots.size();
        holding.shownAs = forms > 1 ? shownForms.of(holding.family) : 0;
        if (holding.showsAll()) {
            for (int form = forms - 1; form >= 0; form--) {
                slots.add(new Place(holding, form));
            }
        } else {
            slots.add(new Place(holding, holding.shownAs));
            otherForms |= forms > 1;
        }
        anyApart |= packs && !holding.family.equals(kindOf(holding.family.forms().getFirst()));
    }

    // ------------------------------------------------------------------ what the window and a hatch ask

    /** Every kind that is in it. */
    public Collection<Holding> holdings() {
        return look() ? Collections.unmodifiableCollection(holdings.values()) : List.of();
    }

    /** What there is of one kind; null for none. */
    public @Nullable Holding holding(ItemFamily family) {
        return look() ? holdings.get(family) : null;
    }

    /** The same of what a stack counts as in here; null for none. */
    public @Nullable Holding holdingOf(ItemStack stack) {
        if (stack.isEmpty() || !look()) {
            return null;
        }
        Holding holding = holdings.get(kindOf(stack));
        Holding apart = holding == null || holding.count <= 0 ? apartOf(stack) : null;
        return apart == null ? holding : apart;
    }

    /** What there is of an item in Crates that have too many of it to be counted with the rest of its kind; null for none. */
    private @Nullable Holding apartOf(ItemStack stack) {
        Holding apart = anyApart ? holdings.get(ItemFamily.alone(stack)) : null;
        return apart == null || apart.family.equals(kindOf(stack)) ? null : apart;
    }

    /** Whether the forms of a metal are one kind in it. */
    public boolean compresses() {
        return look() && packs;
    }

    /** How many items there are, a metal's in ingots. */
    public long items() {
        return look() ? items : 0;
    }

    public int crateCount() {
        return look() ? crates : 0;
    }

    public int emptyCrates() {
        return look() ? empties.size() : 0;
    }

    /** The Crates the size's factor comes from; see {@link StoreBlockEntity#together}. */
    public int standing() {
        return look() ? standing : 0;
    }

    /** How full it is, in thousandths: a Crate with one item in it is as good as that item. */
    public int fillPermille() {
        if (!look() || crates == 0) {
            return 0;
        }
        double full = 0;
        for (Holding holding : holdings.values()) {
            full += holding.count / (double) CrateBlockEntity.capacityFor(holding.family, factor);
        }
        return full <= 0 ? 0 : (int) Math.clamp(Math.round(full * 1000 / crates), 1, 1000);
    }

    // ------------------------------------------------------------------ in and out

    /** What is destroyed of a kind of which there is so much already; null for nothing: the next one has to find room, or stays outside. */
    private @Nullable Surplus surplusOf(ItemStack stack, long held) {
        // With some of its Crates away nobody knows how much there is.
        Surplus now = held > 0 && countedWithout == 0 ? surplus.get() : null;
        return now != null && now.lets(stack) ? now : null;
    }

    /**
     * Puts as many of a stack in as go, wherever its kind lies; how many that are, those a Void Add-on destroys among them.
     */
    @Override
    public int insert(ItemStack stack, int amount, boolean simulate) {
        if (stack.isEmpty() || amount <= 0 || !look()) {
            return 0;
        }
        ItemFamily family = kindOf(stack);
        int form = family.formOf(stack);
        Holding holding = holdings.get(family);
        Surplus rule = holding == null ? null : surplusOf(stack, holding.count);
        long unit = family.unit(form);
        int wanted = rule == null ? amount : rule.wants(holding.count, family.unit(family.main()), unit, amount);
        // A full Crate lies in none: a Crate in a Crate in a Crate has no end.
        long room = CrateContents.isInside(stack) ? 0 : roomIn(holding) + roomInEmpties(family, empties.size());
        int put = (int) Math.min(wanted, room / unit);
        if (put > 0 && !simulate) {
            if (holding == null) {
                holding = new Holding(family);
                holdings.put(family, holding);
                laySlot(holding);
            }
            fill(holding, put * unit);
            changeBy(holding, put * unit);
            onChanged.run();
            count(Subject.ITEMS_IN, holding, holding.in, form, put);
        }
        int destroyed = rule == null ? 0 : rule.destroys(amount, wanted, put);
        if (destroyed > 0 && !simulate) {
            count(Subject.ITEMS_VOIDED, holding, holding.voided, form, destroyed);
        }
        return put + destroyed;
    }

    /** How many more of its smallest form go into the Crates it has. */
    private long roomIn(@Nullable Holding holding) {
        return holding == null ? 0 : holding.room(factor);
    }

    /** How many of the smallest form of a kind so many empty Crates hold: all there are of them, full, are still a number a long holds. */
    private long roomInEmpties(ItemFamily family, int empty) {
        return empty <= 0 ? 0 : CrateBlockEntity.capacityFor(family, factor) * empty;
    }

    /** Puts so many of its smallest form into the Crates of a kind and then into empty ones. There is room for them. */
    private void fill(Holding holding, long pieces) {
        long left = pieces;
        for (int index = firstWithRoom(holding); index < holding.crates.size() && left > 0; index++) {
            left -= holding.crates.get(index).add(holding.family, left);
        }
        while (left > 0) {
            CrateBlockEntity crate = empties.removeFirst();
            left -= crate.add(holding.family, left);
            holding.crates.add(crate);
        }
    }

    /** The place of its first Crate that has room for more. */
    private int firstWithRoom(Holding holding) {
        long capacity = CrateBlockEntity.capacityFor(holding.family, factor);
        while (holding.full < holding.crates.size() && holding.crates.get(holding.full).count() >= capacity) {
            holding.full++;
        }
        return holding.full;
    }

    @Override
    public Object storeBehind() {
        return this;
    }

    @Override
    public @Nullable Trial<ItemStack> trial() {
        return look() ? new Later() : null;
    }

    /** Everything but what no Crate takes, and something packed so often that one of it is more than all its Crates hold. */
    @Override
    public boolean isFor(ItemStack stack) {
        if (!look() || CrateContents.isInside(stack)) {
            return false;
        }
        ItemFamily family = kindOf(stack);
        return roomInEmpties(family, crates) >= family.unit(family.formOf(stack));
    }

    /** A Crate for each kind, and with a Compression Add-on an ingot and its block are one. */
    @Override
    public int placesFor(List<ItemStack> things) {
        if (!look()) {
            return 0;
        }
        long kinds = things.stream().map(this::kindOf).distinct().count();
        return kinds <= crates ? things.size() : crates;
    }

    /** What {@link #insert} would answer after others had gone in. */
    private final class Later implements Trial<ItemStack> {
        /** How many of the empty Crates each kind would take. */
        private final Object2IntOpenHashMap<ItemFamily> begun = new Object2IntOpenHashMap<>();
        /** How much of each kind would be in beside what is there, in the smallest form. */
        private final Object2LongOpenHashMap<ItemFamily> more = new Object2LongOpenHashMap<>();
        private int used;

        @Override
        public int put(ItemStack stack, int amount) {
            ItemFamily family = kindOf(stack);
            long unit = family.unit(family.formOf(stack));
            Holding holding = holdings.get(family);
            long held = (holding == null ? 0 : holding.count) + more.getLong(family);
            Surplus rule = surplusOf(stack, held);
            int wanted = rule == null ? amount : rule.wants(held, family.unit(family.main()), unit, amount);
            long own = roomIn(holding);
            int taken = begun.getInt(family);
            long room = CrateContents.isInside(stack) ? 0 : own + roomInEmpties(family, taken + empties.size() - used) - more.getLong(family);
            int put = (int) Math.min(wanted, room / unit);
            more.addTo(family, put * unit);
            long inEmpties = more.getLong(family) - own;
            int takes = inEmpties <= 0 ? 0 : (int) Math.ceilDiv(inEmpties, roomInEmpties(family, 1));
            used += takes - taken;
            begun.put(family, takes);
            return put + (rule == null ? 0 : rule.destroys(amount, wanted, put));
        }
    }

    /** Takes up to {@code amount} of one form of a kind out, from the last of its Crates first; how many that are. */
    public int extract(Holding holding, int form, int amount, boolean simulate) {
        long unit = holding.family.unit(form);
        int wanted = (int) Math.min(amount, holding.count / unit);
        if (wanted <= 0) {
            return 0;
        }
        if (simulate) {
            return wanted;
        }
        long left = wanted * unit;
        int first = holding.crates.size();
        while (first > 0 && left > 0) {
            left -= holding.takeFrom(holding.crates.get(--first), left, factor);
        }
        changeBy(holding, -wanted * unit);
        // Only those that were asked have less in them now.
        for (int index = holding.crates.size() - 1; index >= first; index--) {
            CrateBlockEntity crate = holding.crates.get(index);
            if (crate.isEmpty()) {
                empties.add(holding.crates.remove(index));
            } else if (!holding.family.equals(crate.family())) {
                holding.crates.remove(index);
                becameAnother(crate, holding);
            }
        }
        holding.full = Math.min(holding.full, first);
        if (holding.count <= 0 && level.get() != null) {
            ranOutAt = level.get().getGameTime();
        }
        onChanged.run();
        count(Subject.ITEMS_OUT, holding, holding.out, form, wanted);
        return wanted;
    }

    /**
     * The last ingot is out of a Crate, and the few nuggets that made no whole one are what it is a Crate of now; or so much is
     * out of one that had too many of something that it is counted with the rest of its kind.
     */
    private void becameAnother(CrateBlockEntity crate, Holding before) {
        Holding now = holdings.get(crate.family());
        if (now == null) {
            now = new Holding(crate.family());
            holdings.put(now.family, now);
            laySlot(now);
        }
        now.crates.add(crate);
        now.add(factor);
        before.add(factor);
        addItems();
    }

    @Override
    public boolean gives() {
        return true;
    }

    @Override
    public long take(ItemStack kind, long amount, boolean simulate) {
        return take(kind, amount, simulate, ANY);
    }

    /** Any form that may pass, whichever it is shown in. */
    @Override
    public long take(ItemStack kind, long amount, boolean simulate, Predicate<ItemStack> lets) {
        if (kind.isEmpty() || !look() || !lets.test(kind)) {
            return 0;
        }
        long taken = take(holdings.get(kindOf(kind)), kind, amount, simulate);
        return taken < amount && anyApart ? taken + take(apartOf(kind), kind, amount - taken, simulate) : taken;
    }

    /** As often as it takes: what goes in and out is counted in ints. */
    private long take(@Nullable Holding holding, ItemStack kind, long amount, boolean simulate) {
        int form = holding == null ? -1 : holding.family.formOf(kind);
        if (form < 0) {
            return 0;
        }
        long wanted = Math.clamp(amount, 0, holding.count / holding.family.unit(form));
        long left = simulate ? 0 : wanted;
        while (left > 0) {
            int taken = extract(holding, form, (int) Math.min(Integer.MAX_VALUE, left), false);
            if (taken <= 0) {
                break;
            }
            left -= taken;
        }
        return wanted - left;
    }

    private void changeBy(Holding holding, long smallest) {
        long before = holding.inMain();
        if (holding.over == Long.MAX_VALUE || holding.count == Long.MAX_VALUE) {
            // Past the end of a long: only damaged counts add up to that, and then they are added up again.
            holding.add(factor);
        } else {
            holding.count = LongMath.saturatedAdd(holding.count, smallest);
        }
        if (items == Long.MAX_VALUE) {
            addItems();
        } else {
            items = LongMath.saturatedAdd(items - before, holding.inMain());
        }
    }

    /** What went in or out by a door or the window. A Crate that comes or goes with what is in it never passes here. */
    private void count(Subject<ItemStack> which, Holding holding, Book.@Nullable Line<?>[] lines, int form, int amount) {
        Ledger open = ledger.get();
        if (open != null) {
            lines[form] = open.book(which).add(lines[form], holding.family.forms().get(form), -1, amount);
            open.holds(items);
        }
    }

    // ------------------------------------------------------------------ as slots

    /** A door that asks for nothing special: every kind in the form people work with. */
    private static final Predicate<ItemStack> ANY = stack -> true;

    private @Nullable Place slot(int slot) {
        return look() && slot >= 0 && slot < slots.size() ? slots.get(slot) : null;
    }

    /**
     * The form a slot shows to whoever wants only some things, or -1 for none: its own where that may pass. A kind with one slot
     * shows the first other form that may; one with a slot for each form has that form in its own slot.
     */
    private static int formAt(@Nullable Place at, Predicate<ItemStack> lets) {
        if (at == null) {
            return -1;
        }
        ItemFamily family = at.holding.family;
        return lets.test(family.forms().get(at.form)) ? at.form : at.holding.showsAll() ? -1 : family.firstForm(lets);
    }

    /**
     * How many of that form a slot lists. Of a kind with a slot for each form what the next larger one that may pass has not
     * counted already: the slots of a kind add up to what is there of it, whatever Filter somebody looks through.
     */
    private static long listed(Place at, int form, Predicate<ItemStack> lets) {
        ItemFamily family = at.holding.family;
        long pieces = at.holding.count;
        for (int larger = form + 1; at.holding.showsAll() && larger < family.forms().size(); larger++) {
            if (lets.test(family.forms().get(larger))) {
                pieces %= family.unit(larger);
                break;
            }
        }
        return pieces / family.unit(form);
    }

    @Override
    public long listed(int slot, Predicate<ItemStack> lets) {
        Place at = slot(slot);
        int form = formAt(at, lets);
        return form < 0 ? 0 : listed(at, form, lets);
    }

    /** The most empty slots there are: as many as the largest pattern of an autocrafting mod has things. */
    private static final int MOST_EMPTY_SLOTS = 81;

    /**
     * One for every empty Crate. Many an autocrafter fills an inventory slot by slot and each slot once, and
     * with a single empty slot two things that were both new to a Depot were refused for ever.
     */
    private int emptySlots() {
        return Math.clamp(empties.size(), otherForms ? 1 : 0, MOST_EMPTY_SLOTS);
    }

    @Override
    public int getSlots() {
        return look() ? slots.size() + emptySlots() : 0;
    }

    @Override
    public ItemStack getStackInSlot(int slot) {
        return getStackInSlot(slot, ANY);
    }

    @Override
    public ItemStack getStackInSlot(int slot, Predicate<ItemStack> lets) {
        Place at = slot(slot);
        int form = formAt(at, lets);
        if (form < 0) {
            return ItemStack.EMPTY;
        }
        Holding holding = at.holding;
        long held = listed(at, form, lets);
        int count = IntDoor.fits(held) ? (int) held : IntDoor.held(held, roomToldFor(holding, form));
        if (count <= 0) {
            return ItemStack.EMPTY;
        }
        // The same stack until the number changes: a store asked every tick makes none anew.
        ItemStack shown = holding.shown[form];
        if (shown == null || shown.getCount() != count) {
            shown = holding.family.forms().get(form).copyWithCount(count);
            holding.shown[form] = shown;
        }
        return shown;
    }

    /**
     * In earnest the empty slots take whatever there is room for. The first of what they were asked for may have made
     * a slot of its own by then, and what the others promised still goes in through them.
     */
    @Override
    public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
        if (!isItemValid(slot, stack) && (simulate || slot < slots.size())) {
            return stack;
        }
        int put = insert(stack, simulate ? speaksFor(slot, stack) : stack.getCount(), simulate);
        return put == 0 ? stack : stack.copyWithCount(stack.getCount() - put);
    }

    /**
     * How much of a stack a slot answers for when it is only asked. All the empty slots lead into one room, and whoever
     * adds up what each of them says was promised it once for every one: they say a Crate each, and the first of them the rest.
     */
    private int speaksFor(int slot, ItemStack stack) {
        int count = stack.getCount();
        int others = emptySlots() - 1;
        if (slot < slots.size() || others < 1) {
            return count;
        }
        ItemFamily family = kindOf(stack);
        long aCrate = CrateBlockEntity.capacityFor(family, factor) / family.unit(family.formOf(stack));
        if (count <= aCrate) {
            return count;
        }
        return (int) (slot > slots.size() ? aCrate : Math.clamp(insert(stack, Integer.MAX_VALUE, true) - others * aCrate, aCrate, count));
    }

    @Override
    public long held(ItemStack what) {
        if (what.isEmpty() || !look()) {
            return 0;
        }
        ItemFamily family = kindOf(what);
        Holding holding = holdings.get(family);
        Holding apart = apartOf(what);
        return LongMath.saturatedAdd(holding == null ? 0 : holding.count / family.unit(family.formOf(what)), apart == null ? 0 : apart.count);
    }

    @Override
    public ItemStack extractItem(int slot, int amount, boolean simulate) {
        return extractItem(slot, amount, simulate, ANY);
    }

    @Override
    public ItemStack extractItem(int slot, int amount, boolean simulate, Predicate<ItemStack> lets) {
        Place at = slot(slot);
        int form = formAt(at, lets);
        if (form < 0) {
            return ItemStack.EMPTY;
        }
        // A stack at a time, as every inventory gives: what asks may put it into a slot as it is.
        ItemStack one = at.holding.family.forms().get(form);
        int taken = extract(at.holding, form, Math.min(amount, one.getMaxStackSize()), simulate);
        return taken == 0 ? ItemStack.EMPTY : one.copyWithCount(taken);
    }

    @Override
    public int getSlotLimit(int slot) {
        return getSlotLimit(slot, ANY);
    }

    @Override
    public int getSlotLimit(int slot, Predicate<ItemStack> lets) {
        Place at = slot(slot);
        int form = formAt(at, lets);
        if (form < 0) {
            return (int) CrateBlockEntity.itemsFor(factor, Integer.MAX_VALUE);
        }
        Holding holding = at.holding;
        // One digit of a number has beside it what there is room for, and not what the others count.
        return (int) Math.min(Integer.MAX_VALUE, holding.showsAll() ? LongMath.saturatedAdd(listed(at, form, lets), roomToldFor(holding, form))
                : mostOf(holding) / holding.family.unit(form) + spareFor(holding, form));
    }

    /** How many more of a form go into what there is of a kind, as far as whoever looks for room before he sends something is told. */
    private long roomToldFor(Holding holding, int form) {
        return Math.max(0, mostOf(holding) - holding.count) / holding.family.unit(form) + spareFor(holding, form);
    }

    /** Room there is none of, told all the same where more of a kind is taken and destroyed: a hopper looks for it first. */
    private int spareFor(Holding holding, int form) {
        long unit = holding.family.unit(form);
        if (holding.count <= 0 || mostOf(holding) - holding.count >= unit) {
            return 0;
        }
        Surplus now = surplusOf(holding.family.forms().get(form), holding.count);
        return now != null && now.takesAll(holding.count, holding.family.unit(holding.family.main())) ? IntDoor.SPARE : 0;
    }

    /** What there would be of a kind with its Crates and every empty one full of it, what lies over in some of them counted along. */
    private long mostOf(Holding holding) {
        long room = LongMath.saturatedMultiply(CrateBlockEntity.capacityFor(holding.family, factor), holding.crates.size() + empties.size());
        return LongMath.saturatedAdd(room, holding.over);
    }

    @Override
    public int slotFor(ItemStack stack) {
        if (stack.isEmpty() || !look()) {
            return 0;
        }
        ItemFamily family = kindOf(stack);
        Holding holding = holdings.get(family);
        int form = family.formOf(stack);
        return holding == null || !holding.showsAll() && form != holding.shownAs ? slots.size()
                : holding.firstSlot + (holding.showsAll() ? family.forms().size() - 1 - form : 0);
    }

    /** A kind's own slots take the form they show; the empty ones after them its other forms, and what is not there yet. */
    @Override
    public boolean isItemValid(int slot, ItemStack stack) {
        if (stack.isEmpty() || !look()) {
            return false;
        }
        Place at = slot(slot);
        if (at != null) {
            return ItemStack.isSameItemSameComponents(at.holding.family.forms().get(at.form), stack);
        }
        if (slot < slots.size() || slot >= slots.size() + emptySlots()) {
            return false;
        }
        ItemFamily family = kindOf(stack);
        Holding holding = holdings.get(family);
        return holding == null ? !empties.isEmpty() : !holding.showsAll() && family.formOf(stack) != holding.shownAs;
    }
}
