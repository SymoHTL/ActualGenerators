package dev.symo.actualgenerators.logistics;

import dev.symo.actualgenerators.machine.TransferKind;
import it.unimi.dsi.fastutil.Hash;
import it.unimi.dsi.fastutil.objects.Object2LongMap;
import it.unimi.dsi.fastutil.objects.Object2LongOpenCustomHashMap;
import it.unimi.dsi.fastutil.objects.Object2LongOpenHashMap;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackLinkedSet;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidStackLinkedSet;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.List;
import java.util.function.Function;
import java.util.function.UnaryOperator;

/**
 * What a network moves, second by second, while somebody has its overview open and at no other
 * time: the network holds one of these only as long as a window keeps asking for it ({@link
 * LinkNetworkManager#watch}), and every mover and push writes down what arrived if there is one.
 * So a network nobody looks at pays one null check a send, and one that is looked at pays a hash
 * addition for each thing a send carried.
 *
 * <p>A second is twenty ticks and is told once it is over; the last {@link #KEPT} are kept, for
 * the busiest things. The two minutes of the chart are the window's own memory, not kept here.
 */
public final class NetworkTraffic {
    public static final int SECOND = 20;
    /** How many whole seconds the busiest things are counted over. */
    public static final int KEPT = 10;
    /** How long it lives past the last time a window asked: a window asks every tick. */
    private static final int LEASE = 2 * SECOND;
    /**
     * How many different things of one kind a channel names in one second. A chest of a thousand
     * enchanted books is a thousand things; past this a thing is in the total and has no name.
     */
    public static final int NAMED = 512;
    /** {@link #busiest}'s channel for the whole network. */
    public static final int EVERY_CHANNEL = -1;

    private static final int KINDS = TransferKind.all().length;

    /** One thing and how much of it arrived over the kept seconds: items, millibuckets. */
    public record Moved(FilterContents.Entry what, long amount) {
    }

    /** What one second moved: a total for every channel and kind, and the things by name. */
    private static final class Second {
        private final long[] totals = new long[PadFace.CHANNELS * KINDS];
        @SuppressWarnings("unchecked")
        private final Object2LongMap<Object>[] things = new Object2LongMap[PadFace.CHANNELS * KINDS];
    }

    private long wantedUntil;
    private long endsAt;
    private Second open = new Second();
    private final Deque<Second> closed = new ArrayDeque<>(KEPT);
    private int seconds;

    NetworkTraffic(long time) {
        endsAt = time + SECOND;
        want(time);
    }

    void want(long time) {
        wantedUntil = time + LEASE;
    }

    /** Closes the second when it is over. @return whether anybody still wants this */
    boolean tick(long time) {
        if (time >= endsAt) {
            endsAt = time + SECOND;
            if (closed.size() == KEPT) {
                closed.removeFirst();
            }
            closed.addLast(open);
            open = new Second();
            seconds++;
        }
        return time <= wantedUntil;
    }

    // ------------------------------------------------------------------ writing it down

    private static int at(int channel, TransferKind kind) {
        return channel * KINDS + kind.ordinal();
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private <T> void count(int channel, TransferKind kind, T thing, long amount, UnaryOperator<T> copy,
                           Hash.@Nullable Strategy<? super T> strategy) {
        if (amount <= 0) {
            return;
        }
        int at = at(channel, kind);
        open.totals[at] += amount;
        Object2LongMap<Object> things = open.things[at];
        if (things == null) {
            things = strategy == null ? new Object2LongOpenHashMap<>() : new Object2LongOpenCustomHashMap<>((Hash.Strategy) strategy);
            open.things[at] = things;
        }
        if (things.containsKey(thing)) {
            things.put(thing, things.getLong(thing) + amount);
        } else if (things.size() < NAMED) {
            things.put(copy.apply(thing), amount);
        }
    }

    void item(int channel, ItemStack stack, long amount) {
        count(channel, TransferKind.ITEM, stack, amount, one -> one.copyWithCount(1), ItemStackLinkedSet.TYPE_AND_TAG);
    }

    void fluid(int channel, FluidStack fluid, long amount) {
        count(channel, TransferKind.FLUID, fluid, amount, one -> one.copyWithAmount(1), FluidStackLinkedSet.TYPE_AND_COMPONENTS);
    }

    void chemical(int channel, ResourceLocation chemical, long amount) {
        count(channel, TransferKind.CHEMICAL, chemical, amount, UnaryOperator.identity(), null);
    }

    void energy(int channel, long amount) {
        if (amount > 0) {
            open.totals[at(channel, TransferKind.ENERGY)] += amount;
        }
    }

    // ------------------------------------------------------------------ reading it

    /** How many seconds have closed since somebody began to look: a window is told once for each. */
    public int seconds() {
        return seconds;
    }

    /** How many whole seconds {@link #busiest} is about, at the most {@link #KEPT}. */
    public int kept() {
        return closed.size();
    }

    /** What arrived over one channel in the last whole second. */
    public long lastSecond(int channel, TransferKind kind) {
        return closed.isEmpty() ? 0 : closed.getLast().totals[at(channel, kind)];
    }

    /**
     * The things of one kind that moved most over the kept seconds, on one channel or on all of
     * them, the most first. Energy has no things to name.
     */
    public List<Moved> busiest(int channel, TransferKind kind, int most) {
        return switch (kind) {
            case ITEM -> busiest(channel, kind, most, ItemStackLinkedSet.TYPE_AND_TAG, FilterContents.Entry::ofItem);
            case FLUID -> busiest(channel, kind, most, FluidStackLinkedSet.TYPE_AND_COMPONENTS, FilterContents.Entry::ofFluid);
            case CHEMICAL -> NetworkTraffic.<ResourceLocation>strongest(sums(channel, kind, new Object2LongOpenHashMap<>()), most,
                    FilterContents.Entry::ofChemical);
            case ENERGY, REDSTONE -> List.of();
        };
    }

    private <T> List<Moved> busiest(int channel, TransferKind kind, int most, Hash.Strategy<? super T> strategy,
                                    Function<T, FilterContents.Entry> shown) {
        return strongest(sums(channel, kind, new Object2LongOpenCustomHashMap<T>(strategy)), most, shown);
    }

    @SuppressWarnings("unchecked")
    private <T> Object2LongMap<T> sums(int channel, TransferKind kind, Object2LongMap<T> into) {
        for (Second second : closed) {
            for (int each = 0; each < PadFace.CHANNELS; each++) {
                Object2LongMap<Object> things = channel == EVERY_CHANNEL || channel == each ? second.things[at(each, kind)] : null;
                if (things != null) {
                    things.object2LongEntrySet().forEach(entry ->
                            into.put((T) entry.getKey(), into.getLong(entry.getKey()) + entry.getLongValue()));
                }
            }
        }
        return into;
    }

    /** Ties go by name, so two things that move alike do not swap places every second. */
    private static <T> List<Moved> strongest(Object2LongMap<T> sums, int most, Function<T, FilterContents.Entry> shown) {
        List<Object2LongMap.Entry<T>> entries = new ArrayList<>(sums.object2LongEntrySet());
        entries.sort(Comparator.comparingLong((Object2LongMap.Entry<T> entry) -> -entry.getLongValue())
                .thenComparing(entry -> entry.getKey().toString()));
        List<Moved> strongest = new ArrayList<>();
        for (Object2LongMap.Entry<T> entry : entries.subList(0, Math.min(most, entries.size()))) {
            strongest.add(new Moved(shown.apply(entry.getKey()), entry.getLongValue()));
        }
        return strongest;
    }
}
