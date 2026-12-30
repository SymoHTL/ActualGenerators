package dev.symo.actualgenerators.logistics;

import com.google.common.math.LongMath;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * What one pad on a system hands the movers: the ways in, which never change, and per channel how much of what
 * its filter names the system holds.
 */
final class SystemViews {
    /** As many parts as a pattern of either mod has. */
    private static final int PATTERN_PARTS = 81;
    /** How many kinds of thing one reading asks for by name. */
    private static final int KINDS_A_READING = 256;

    private final SystemStore system;
    private final SystemItems itemsIn;
    private final SystemItems itemsForAPattern;
    private final SystemFluids fluidsIn;
    private final SystemFluids fluidsForAPattern;
    private final SystemChemicals chemicalsIn;
    private final SystemChemicals chemicalsForAPattern;
    private final Stock[] stocks = new Stock[PadFace.CHANNELS];

    SystemViews(SystemStore system) {
        this.system = system;
        this.itemsIn = new SystemItems(system, 1);
        this.itemsForAPattern = new SystemItems(system, PATTERN_PARTS);
        this.fluidsIn = new SystemFluids(system, 1);
        this.fluidsForAPattern = new SystemFluids(system, PATTERN_PARTS);
        this.chemicalsIn = new SystemChemicals(system, 1);
        this.chemicalsForAPattern = new SystemChemicals(system, PATTERN_PARTS);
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

    SystemChemicals chemicalsForAPattern() {
        return chemicalsForAPattern;
    }

    /**
     * How many the system holds of all the items a channel's filter names, counted no further than {@code enough}.
     * Up to {@link #KINDS_A_READING} kinds are asked for as they are now; for more the counts that came with the list are added up,
     * once for each list.
     */
    long holdsOf(int channel, FilterContents filter, long enough) {
        SystemStores.Listing listed = system.listed();
        Stock stock = stocks[channel];
        if (stock == null || stock.filter != filter || stock.listed != listed) {
            stock = Stock.of(filter, listed);
            stocks[channel] = stock;
        }
        if (stock.named.size() > KINDS_A_READING) {
            return stock.counted;
        }
        long held = 0;
        for (ItemStack item : stock.named) {
            held = LongMath.saturatedAdd(held, system.held(item));
            if (held >= enough) {
                break;
            }
        }
        return held;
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
                    counted = LongMath.saturatedAdd(counted, listed.counts()[index]);
                }
            }
            return new Stock(filter, listed, named, counted);
        }
    }
}
