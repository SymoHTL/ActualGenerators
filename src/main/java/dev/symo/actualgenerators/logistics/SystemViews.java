package dev.symo.actualgenerators.logistics;

import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/**
 * What one pad on a system hands the movers: the ways in, which never change, and per channel what its
 * filter lets out of the system.
 */
final class SystemViews {
    /** As many parts as a pattern of either mod has. */
    private static final int PATTERN_PARTS = 81;
    /** How many kinds of thing one send looks at. The next send goes on behind them, so each has its turn. */
    static final int KINDS_A_SEND = 256;

    private final SystemStore system;
    private final SystemItems itemsIn;
    private final SystemItems itemsForAPattern;
    private final SystemFluids fluidsIn;
    private final SystemFluids fluidsForAPattern;
    private final SystemChemicals chemicalsIn;
    private final Out<?>[] itemsOut = new Out<?>[PadFace.CHANNELS];
    private final Out<?>[] fluidsOut = new Out<?>[PadFace.CHANNELS];
    private final Out<?>[] chemicalsOut = new Out<?>[PadFace.CHANNELS];
    private final Stock[] stocks = new Stock[PadFace.CHANNELS];

    SystemViews(SystemStore system) {
        this.system = system;
        this.itemsIn = SystemItems.into(system, 1);
        this.itemsForAPattern = SystemItems.into(system, PATTERN_PARTS);
        this.fluidsIn = SystemFluids.into(system, 1);
        this.fluidsForAPattern = SystemFluids.into(system, PATTERN_PARTS);
        this.chemicalsIn = SystemChemicals.into(system);
    }

    SystemStore system() {
        return system;
    }

    SystemItems itemsIn() {
        return itemsIn;
    }

    SystemItems itemsForAPattern() {
        return itemsForAPattern;
    }

    SystemFluids fluidsIn() {
        return fluidsIn;
    }

    SystemFluids fluidsForAPattern() {
        return fluidsForAPattern;
    }

    SystemChemicals chemicalsIn() {
        return chemicalsIn;
    }

    /** The items of the system a channel's filter names, for one send of it. */
    SystemItems itemsOut(int channel, FilterContents filter) {
        return SystemItems.outOf(system, of(itemsOut, channel, filter, system.listed().items(), filter::namesForOut));
    }

    /** The fluids of the system a channel's filter names, for one send of it. */
    SystemFluids fluidsOut(int channel, FilterContents filter) {
        return SystemFluids.outOf(system, of(fluidsOut, channel, filter, system.listed().fluids(), filter::namesForOut));
    }

    /** The chemicals of the system a channel's filter names, for one send of it. */
    SystemChemicals chemicalsOut(int channel, FilterContents filter) {
        return SystemChemicals.outOf(system, of(chemicalsOut, channel, filter, system.listed().chemicals(), filter::namesForOut));
    }

    /**
     * How many the system holds of all the items a channel's filter names, counted no further than {@code enough}.
     * Up to {@link #KINDS_A_SEND} kinds are asked for as they are now; for more the counts that came with the list are added up,
     * once for each list.
     */
    long holdsOf(int channel, FilterContents filter, long enough) {
        SystemStores.Listing listed = system.listed();
        Stock stock = stocks[channel];
        if (stock == null || stock.filter != filter || stock.listed != listed) {
            stock = Stock.of(filter, listed);
            stocks[channel] = stock;
        }
        if (stock.named.size() > KINDS_A_SEND) {
            return stock.counted;
        }
        long held = 0;
        for (ItemStack item : stock.named) {
            held += system.held(item);
            if (held >= enough) {
                break;
            }
        }
        return held;
    }

    @SuppressWarnings("unchecked")
    private static <T> List<T> of(Out<?>[] perChannel, int channel, FilterContents filter, List<T> listed, Predicate<T> named) {
        Out<T> out = (Out<T>) perChannel[channel];
        if (out == null || out.filter != filter || out.listed != listed) {
            int from = out == null ? 0 : out.from;
            out = new Out<>(filter, listed, listed.stream().filter(named).toList(), from);
            perChannel[channel] = out;
        }
        return out.next();
    }

    /** What a filter's stock reading is about in what a system was last listed to hold, and how many of it there were. */
    private record Stock(FilterContents filter, SystemStores.Listing listed, List<ItemStack> named, long counted) {
        private static Stock of(FilterContents filter, SystemStores.Listing listed) {
            List<ItemStack> named = new ArrayList<>();
            long counted = 0;
            for (int index = 0; index < listed.items().size(); index++) {
                ItemStack item = listed.items().get(index);
                if (filter.namesForOut(item) && filter.allowsItem(item, PadAction.IN)) {
                    named.add(item);
                    counted += listed.counts()[index];
                }
            }
            return new Stock(filter, listed, named, counted);
        }
    }

    /** What a filter names of what a system was last listed to hold: worked out again when either changes. */
    private static final class Out<T> {
        private final FilterContents filter;
        private final List<T> listed;
        private final List<T> named;
        private int from;

        private Out(FilterContents filter, List<T> listed, List<T> named, int from) {
            this.filter = filter;
            this.listed = listed;
            this.named = named;
            this.from = from;
        }

        /**
         * The things one send offers. Each send starts one thing further on, or a send's worth further
         * where there are more than one send looks at: a system does not run out of the first the way a chest
         * does, and the second would never leave it.
         */
        private List<T> next() {
            int size = named.size();
            if (size < 2) {
                return named;
            }
            int start = from % size;
            int count = Math.min(size, KINDS_A_SEND);
            from = (start + (size > KINDS_A_SEND ? KINDS_A_SEND : 1)) % size;
            List<T> turn = new ArrayList<>(count);
            for (int step = 0; step < count; step++) {
                turn.add(named.get((start + step) % size));
            }
            return turn;
        }
    }
}
