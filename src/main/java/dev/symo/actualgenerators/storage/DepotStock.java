package dev.symo.actualgenerators.storage;

import com.google.common.math.LongMath;
import dev.symo.actualgenerators.machine.NotSaved;
import dev.symo.actualgenerators.machine.multiblock.StoreItems;
import dev.symo.actualgenerators.stats.Book;
import dev.symo.actualgenerators.stats.Ledger;
import dev.symo.actualgenerators.stats.Subject;
import it.unimi.dsi.fastutil.objects.Reference2LongOpenHashMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.DoubleSupplier;
import java.util.function.LongSupplier;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * Every Crate of a Depot as one inventory: what its hatches, its front and its window work on.
 *
 * <p>One slot for every kind that is in it, in one form: a metal's
 * ingots, or what the Filter of a hatch lets out instead. A slot for the nuggets and one for the
 * blocks beside it would have an AE2 network count the same iron three times. After them comes an empty slot
 * for every empty Crate ({@link #emptySlots}), which take the other forms, and the kinds that are not there
 * yet. A kind fills the Crates it has before it takes another, and gives from the last one first.
 *
 * <p>The table is written once, by a walk over the inside, and kept along from then on: every
 * change goes through here. It is thrown away when a Crate comes or goes (or its chunk does), and
 * when the recipes are reloaded. A kind whose last item is gone keeps its slots until the next
 * tick, so whoever is walking the slots does not have them move under it.
 *
 * <p>The more Crates it counts, the more each of them holds ({@link StoreBlockEntity#together}), and the ring round its
 * walls makes that many times as much. The factor is worked out when they are counted and told to every one of them. A
 * Crate that holds more than that leaves it room for, since others or the ring went, keeps it.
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

        private Holding(ItemFamily family) {
            this.family = family;
            int forms = family.forms().size();
            this.shown = new ItemStack[forms];
            this.in = new Book.Line<?>[forms];
            this.out = new Book.Line<?>[forms];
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

        /** Counts its Crates again: their sum may have been more than a long holds, and what lies over goes down only. */
        private void add(double factor) {
            long capacity = CrateBlockEntity.capacityFor(family, factor);
            count = 0;
            over = 0;
            full = 0;
            for (CrateBlockEntity crate : crates) {
                count = LongMath.saturatedAdd(count, crate.count());
                over = LongMath.saturatedAdd(over, Math.max(0, crate.count() - capacity));
            }
        }

        /** Takes from one of its Crates, and counts what lay over in it down: a walk over hundreds of them for every stack is none. */
        private int takeFrom(CrateBlockEntity crate, int form, int amount, double factor) {
            if (over == 0) {
                return crate.extract(form, amount, false);
            }
            long capacity = CrateBlockEntity.capacityFor(family, factor);
            long before = Math.max(0, crate.count() - capacity);
            int taken = crate.extract(form, amount, false);
            if (over < Long.MAX_VALUE) {
                over -= before - Math.max(0, crate.count() - capacity);
            }
            return taken;
        }
    }

    private final Consumer<Consumer<CrateBlockEntity>> inside;
    private final LongSupplier chunksMissing;
    private final Supplier<@Nullable Level> level;
    private final DoubleSupplier ring;
    private final Runnable onChanged;
    private final Supplier<@Nullable Ledger> ledger;

    private @Nullable Object recipes;
    private final Map<ItemFamily, Holding> holdings = new LinkedHashMap<>();
    private final List<CrateBlockEntity> empties = new ArrayList<>();
    private final List<Holding> slots = new ArrayList<>();
    /** Whether a kind is there in more than one form: an empty slot takes those that no slot shows. */
    @NotSaved("laid with the slots")
    private boolean otherForms;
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
               Runnable onChanged, Supplier<@Nullable Ledger> ledger) {
        this.inside = inside;
        this.chunksMissing = chunksMissing;
        this.level = level;
        this.ring = ring;
        this.onChanged = onChanged;
        this.ledger = ledger;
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
        crate.countedBy(this);
        ItemFamily family = crate.family();
        if (family == null) {
            empties.add(crate);
            return;
        }
        Holding holding = holdings.computeIfAbsent(family, Holding::new);
        holding.crates.add(crate);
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
        holdings.values().forEach(this::laySlot);
    }

    private void laySlot(Holding holding) {
        slots.add(holding);
        otherForms |= holding.family.forms().size() > 1;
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

    /** Puts as many of a stack in as go, wherever its kind lies; how many that are. */
    @Override
    public int insert(ItemStack stack, int amount, boolean simulate) {
        if (stack.isEmpty() || amount <= 0 || !look()) {
            return 0;
        }
        ItemFamily family = ItemFamily.of((ServerLevel) level.get(), stack);
        int form = family.formOf(stack);
        Holding holding = holdings.get(family);
        int left = amount;
        if (holding != null) {
            for (int index = firstWithRoom(holding); index < holding.crates.size() && left > 0; index++) {
                left -= holding.crates.get(index).insert(stack, left, simulate);
            }
        }
        int taking = 0;
        while (left > 0 && taking < empties.size()) {
            CrateBlockEntity crate = empties.get(simulate ? taking++ : 0);
            int put = crate.insert(stack, left, simulate);
            if (put <= 0) {
                break;
            }
            left -= put;
            if (!simulate) {
                empties.removeFirst();
                if (holding == null) {
                    holding = new Holding(family);
                    holdings.put(family, holding);
                    laySlot(holding);
                }
                holding.crates.add(crate);
            }
        }
        int put = amount - left;
        if (put > 0 && !simulate) {
            changeBy(holding, put * family.unit(form));
            onChanged.run();
            count(Subject.ITEMS_IN, holding, holding.in, form, put);
        }
        return put;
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

    /** Everything but what no Crate takes, and a block of nine where a Crate is set to hold fewer than nine. */
    @Override
    public boolean isFor(ItemStack stack) {
        if (!look() || CrateContents.isInside(stack)) {
            return false;
        }
        ItemFamily family = ItemFamily.of((ServerLevel) level.get(), stack);
        return CrateBlockEntity.capacityFor(family, factor) >= family.unit(family.formOf(stack));
    }

    /** A Crate for each kind, and an ingot and its block are one. */
    @Override
    public int placesFor(List<ItemStack> things) {
        if (!look()) {
            return 0;
        }
        long kinds = things.stream().map(thing -> ItemFamily.of((ServerLevel) level.get(), thing)).distinct().count();
        return kinds <= crates ? things.size() : crates;
    }

    /** What {@link #insert} would answer after others had gone in, Crate for Crate as it fills them. */
    private final class Later implements Trial<ItemStack> {
        /** What goes into each Crate beside what is in it, in the smallest form. */
        private final Reference2LongOpenHashMap<CrateBlockEntity> added = new Reference2LongOpenHashMap<>();
        /** The empty Crates a kind would take. */
        private final Map<ItemFamily, List<CrateBlockEntity>> begun = new HashMap<>();
        private int used;

        @Override
        public int put(ItemStack stack, int amount) {
            ItemFamily family = ItemFamily.of((ServerLevel) level.get(), stack);
            long unit = family.unit(family.formOf(stack));
            Holding holding = holdings.get(family);
            List<CrateBlockEntity> taken = begun.computeIfAbsent(family, none -> new ArrayList<>());
            int left = holding == null ? amount : into(holding.crates, firstWithRoom(holding), family, unit, amount);
            left = into(taken, 0, family, unit, left);
            while (left > 0 && used < empties.size() && empties.get(used).insert(stack, 1, true) > 0) {
                CrateBlockEntity crate = empties.get(used++);
                taken.add(crate);
                left = into(List.of(crate), 0, family, unit, left);
            }
            return amount - left;
        }

        /** Fills these one after the other, from the {@code first} on; how many are left over. */
        private int into(List<CrateBlockEntity> crates, int first, ItemFamily family, long unit, int amount) {
            long capacity = CrateBlockEntity.capacityFor(family, factor);
            int left = amount;
            for (int index = first; index < crates.size() && left > 0; index++) {
                CrateBlockEntity crate = crates.get(index);
                long room = capacity - crate.count() - added.getLong(crate);
                int put = (int) Math.clamp(room / unit, 0, left);
                added.addTo(crate, put * unit);
                left -= put;
            }
            return left;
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
        int left = wanted;
        int first = holding.crates.size();
        while (first > 0 && left > 0) {
            left -= holding.takeFrom(holding.crates.get(--first), form, left, factor);
        }
        // What is left lies as single nuggets in several Crates: they are put together for it.
        if (left > 0) {
            left -= gather(holding, form, left);
        }
        int taken = wanted - left;
        changeBy(holding, -taken * unit);
        // Only those that were asked have less in them now.
        for (int index = holding.crates.size() - 1; index >= first; index--) {
            if (holding.crates.get(index).isEmpty()) {
                empties.add(holding.crates.remove(index));
            }
        }
        holding.full = Math.min(holding.full, first);
        if (holding.count <= 0 && level.get() != null) {
            ranOutAt = level.get().getGameTime();
        }
        onChanged.run();
        count(Subject.ITEMS_OUT, holding, holding.out, form, taken);
        return taken;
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

    /** Blocks made of what several Crates hold of a kind, none of which holds a whole one by itself. */
    private int gather(Holding holding, int form, int amount) {
        ItemStack small = holding.family.forms().getFirst();
        long wanted = amount * holding.family.unit(form);
        for (int index = holding.crates.size() - 1; index >= 0 && wanted > 0; index--) {
            CrateBlockEntity crate = holding.crates.get(index);
            wanted -= holding.takeFrom(crate, 0, (int) Math.min(Integer.MAX_VALUE, wanted), factor);
        }
        return small.isEmpty() ? 0 : amount - (int) -Math.floorDiv(-wanted, holding.family.unit(form));
    }

    // ------------------------------------------------------------------ as slots

    /** A door that asks for nothing special: every kind in the form people work with. */
    private static final Predicate<ItemStack> ANY = stack -> true;

    private @Nullable Holding slot(int slot) {
        return look() && slot >= 0 && slot < slots.size() ? slots.get(slot) : null;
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
        Holding at = slot(slot);
        int form = at == null ? -1 : at.family.firstForm(lets);
        if (form < 0) {
            return ItemStack.EMPTY;
        }
        long unit = at.family.unit(form);
        long held = at.count / unit;
        int count = IntDoor.fits(held) ? (int) held : IntDoor.held(held, Math.max(0, mostOf(at) - at.count) / unit);
        if (count <= 0) {
            return ItemStack.EMPTY;
        }
        // The same stack until the number changes: a store asked every tick makes none anew.
        ItemStack shown = at.shown[form];
        if (shown == null || shown.getCount() != count) {
            shown = at.family.forms().get(form).copyWithCount(count);
            at.shown[form] = shown;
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
        ItemFamily family = ItemFamily.of((ServerLevel) level.get(), stack);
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
        ItemFamily family = ItemFamily.of((ServerLevel) level.get(), what);
        Holding holding = holdings.get(family);
        return holding == null ? 0 : holding.count / family.unit(family.formOf(what));
    }

    @Override
    public ItemStack extractItem(int slot, int amount, boolean simulate) {
        return extractItem(slot, amount, simulate, ANY);
    }

    @Override
    public ItemStack extractItem(int slot, int amount, boolean simulate, Predicate<ItemStack> lets) {
        Holding at = slot(slot);
        int form = at == null ? -1 : at.family.firstForm(lets);
        if (form < 0) {
            return ItemStack.EMPTY;
        }
        // A stack at a time, as every inventory gives: what asks may put it into a slot as it is.
        ItemStack one = at.family.forms().get(form);
        int taken = extract(at, form, Math.min(amount, one.getMaxStackSize()), simulate);
        return taken == 0 ? ItemStack.EMPTY : one.copyWithCount(taken);
    }

    @Override
    public int getSlotLimit(int slot) {
        return getSlotLimit(slot, ANY);
    }

    @Override
    public int getSlotLimit(int slot, Predicate<ItemStack> lets) {
        Holding at = slot(slot);
        int form = at == null ? -1 : at.family.firstForm(lets);
        return form < 0 ? (int) CrateBlockEntity.itemsFor(factor, Integer.MAX_VALUE)
                : (int) Math.min(Integer.MAX_VALUE, mostOf(at) / at.family.unit(form));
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
        ItemFamily family = ItemFamily.of((ServerLevel) level.get(), stack);
        Holding holding = family.formOf(stack) == family.main() ? holdings.get(family) : null;
        return holding == null ? slots.size() : slots.indexOf(holding);
    }

    /** A kind's own slot takes the form it shows; the empty ones after them its other forms, and what is not there yet. */
    @Override
    public boolean isItemValid(int slot, ItemStack stack) {
        if (stack.isEmpty() || !look()) {
            return false;
        }
        Holding at = slot(slot);
        if (at != null) {
            return ItemStack.isSameItemSameComponents(at.family.forms().get(at.family.main()), stack);
        }
        if (slot < slots.size() || slot >= slots.size() + emptySlots()) {
            return false;
        }
        ItemFamily family = ItemFamily.of((ServerLevel) level.get(), stack);
        return holdings.containsKey(family) ? family.formOf(stack) != family.main() : !empties.isEmpty();
    }
}
