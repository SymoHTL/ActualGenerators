package dev.symo.actualgenerators.storage;

import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.machine.NotSaved;
import dev.symo.actualgenerators.machine.multiblock.StoreItems;
import dev.symo.actualgenerators.stats.Book;
import dev.symo.actualgenerators.stats.Ledger;
import dev.symo.actualgenerators.stats.Subject;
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
import java.util.function.Consumer;
import java.util.function.LongSupplier;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * Every Crate of a Depot as one inventory: what its hatches, its front and its window work on.
 *
 *
 * <p>The table is written once, by a walk over the inside, and kept along from then on: every
 * change goes through here. It is thrown away when a Crate comes or goes (or its chunk does), and
 * when the recipes are reloaded. A kind whose last item is gone keeps its slots until the next
 * tick, so whoever is walking the slots does not have them move under it.
 */
public final class DepotStock implements StoreItems {
    /** One kind and the Crates it is in; {@code count} in its smallest form, over all of them. */
    public static final class Holding {
        private final ItemFamily family;
        private final List<CrateBlockEntity> crates = new ArrayList<>();
        private final ItemStack[] shown;
        private long count;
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
    }

    private final Consumer<Consumer<CrateBlockEntity>> inside;
    private final LongSupplier chunksThere;
    private final Supplier<@Nullable Level> level;
    private final Runnable onChanged;
    private final Supplier<@Nullable Ledger> ledger;

    private @Nullable Object recipes;
    private final Map<ItemFamily, Holding> holdings = new LinkedHashMap<>();
    private final List<CrateBlockEntity> empties = new ArrayList<>();
    private final List<Holding> slots = new ArrayList<>();
    /** Whether a kind is there in more than one form: the last slot takes those that no slot shows. */
    @NotSaved("laid with the slots")
    private boolean otherForms;
    @NotSaved("counted again by the first look at the inside")
    private int crates;
    @NotSaved("counted again by the first look at the inside")
    private long items;
    /** Game time a kind ran out at, -1 for none: its slots go with the next tick. */
    @NotSaved("a note for the next tick: the first look after a load lists only what there is")
    private long ranOutAt = -1;
    /** Which of the Depot's chunks were there when the Crates were counted, and when that was last asked. */
    @NotSaved("counted again by the first look at the inside")
    private long countedOver;
    @NotSaved("counted again by the first look at the inside")
    private long askedAt = -1;

    /** {@code inside} hands every Crate that stands in the Depot, in a chunk that is there, to whoever asks. */
    DepotStock(Consumer<Consumer<CrateBlockEntity>> inside, LongSupplier chunksThere, Supplier<@Nullable Level> level, Runnable onChanged,
               Supplier<@Nullable Ledger> ledger) {
        this.inside = inside;
        this.chunksThere = chunksThere;
        this.level = level;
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
            long there = chunksThere.getAsLong();
            if (there != countedOver) {
                countedOver = there;
                forget();
            }
        }
        if (recipes == null || !ItemFamily.isCurrent(server, recipes)) {
            recipes = server.getRecipeManager();
            holdings.clear();
            empties.clear();
            crates = 0;
            inside.accept(this::count);
            items = 0;
            holdings.values().forEach(holding -> items += holding.inMain());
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
        holding.count += crate.count();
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

    /** How full it is, in thousandths: a Crate with one item in it is as good as that item. */
    public int fillPermille() {
        if (!look() || crates == 0) {
            return 0;
        }
        double full = 0;
        for (Holding holding : holdings.values()) {
            full += holding.count / (double) CrateBlockEntity.capacityFor(holding.family);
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
            for (int index = 0; index < holding.crates.size() && left > 0; index++) {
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
        for (int index = holding.crates.size() - 1; index >= 0 && left > 0; index--) {
            left -= holding.crates.get(index).extract(form, left, false);
        }
        // What is left lies as single nuggets in several Crates: they are put together for it.
        if (left > 0) {
            left -= gather(holding, form, left);
        }
        int taken = wanted - left;
        changeBy(holding, -taken * unit);
        for (int index = holding.crates.size() - 1; index >= 0; index--) {
            if (holding.crates.get(index).isEmpty()) {
                empties.add(holding.crates.remove(index));
            }
        }
        if (holding.count <= 0 && level.get() != null) {
            ranOutAt = level.get().getGameTime();
        }
        onChanged.run();
        count(Subject.ITEMS_OUT, holding, holding.out, form, taken);
        return taken;
    }

    private void changeBy(Holding holding, long smallest) {
        items -= holding.inMain();
        holding.count += smallest;
        items += holding.inMain();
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
    private static int gather(Holding holding, int form, int amount) {
        ItemStack small = holding.family.forms().getFirst();
        long wanted = amount * holding.family.unit(form);
        for (int index = holding.crates.size() - 1; index >= 0 && wanted > 0; index--) {
            CrateBlockEntity crate = holding.crates.get(index);
            wanted -= crate.extract(0, (int) Math.min(Integer.MAX_VALUE, wanted), false);
        }
        return small.isEmpty() ? 0 : amount - (int) -Math.floorDiv(-wanted, holding.family.unit(form));
    }

    // ------------------------------------------------------------------ as slots

    /** A door that asks for nothing special: every kind in the form people work with. */
    private static final Predicate<ItemStack> ANY = stack -> true;

    private @Nullable Holding slot(int slot) {
        return look() && slot >= 0 && slot < slots.size() ? slots.get(slot) : null;
    }

    /** The one form of a kind that shows at a door: see {@link StoreItems#getStackInSlot(int, Predicate)}. */
    private static int formAt(Holding holding, Predicate<ItemStack> lets) {
        List<ItemStack> forms = holding.family.forms();
        for (int place = 0; place < forms.size(); place++) {
            int form = holding.family.formAt(place);
            if (lets.test(forms.get(form))) {
                return form;
            }
        }
        return -1;
    }

    @Override
    public int getSlots() {
        return look() ? slots.size() + (empties.isEmpty() && !otherForms ? 0 : 1) : 0;
    }

    @Override
    public ItemStack getStackInSlot(int slot) {
        return getStackInSlot(slot, ANY);
    }

    @Override
    public ItemStack getStackInSlot(int slot, Predicate<ItemStack> lets) {
        Holding at = slot(slot);
        int form = at == null ? -1 : formAt(at, lets);
        if (form < 0) {
            return ItemStack.EMPTY;
        }
        int count = (int) Math.min(Integer.MAX_VALUE, at.count / at.family.unit(form));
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

    @Override
    public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
        if (!isItemValid(slot, stack)) {
            return stack;
        }
        int put = insert(stack, stack.getCount(), simulate);
        return put == 0 ? stack : stack.copyWithCount(stack.getCount() - put);
    }

    @Override
    public ItemStack extractItem(int slot, int amount, boolean simulate) {
        return extractItem(slot, amount, simulate, ANY);
    }

    @Override
    public ItemStack extractItem(int slot, int amount, boolean simulate, Predicate<ItemStack> lets) {
        Holding at = slot(slot);
        int form = at == null ? -1 : formAt(at, lets);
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
        int form = at == null ? -1 : formAt(at, lets);
        if (form < 0) {
            return ServerConfig.valueOr(ServerConfig.CRATE_ITEMS, 65_536);
        }
        long each = CrateBlockEntity.capacityFor(at.family) / at.family.unit(form);
        return (int) Math.min(Integer.MAX_VALUE, each * (at.crates.size() + empties.size()));
    }

    /** A kind's own slot takes the form it shows; the empty one at the end its other forms, and what is not there yet. */
    @Override
    public boolean isItemValid(int slot, ItemStack stack) {
        if (stack.isEmpty() || !look()) {
            return false;
        }
        Holding at = slot(slot);
        if (at != null) {
            return ItemStack.isSameItemSameComponents(at.family.forms().get(at.family.main()), stack);
        }
        if (slot != slots.size()) {
            return false;
        }
        ItemFamily family = ItemFamily.of((ServerLevel) level.get(), stack);
        return holdings.containsKey(family) ? family.formOf(stack) != family.main() : !empties.isEmpty();
    }
}
