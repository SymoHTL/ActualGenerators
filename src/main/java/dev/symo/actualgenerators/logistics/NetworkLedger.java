package dev.symo.actualgenerators.logistics;

import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.stats.Book;
import dev.symo.actualgenerators.stats.Ledger;
import dev.symo.actualgenerators.stats.Series;
import dev.symo.actualgenerators.stats.Subject;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Function;
import java.util.function.ToLongFunction;

/**
 * What a network moves, written down while somebody looks ({@link LinkNetworkManager#watch}): each thing
 * by name and by channel, what each pad gave and took, and the FE that came into the network and left it.
 * Every send and every push writes here what really arrived, once; a simulated one is not handed a ledger.
 *
 * <p>FE that a pad brings to one of the network's own injectors stays in the network: it came in and did
 * not leave. What the injectors pay for the sends does, and what a block beside one takes out of it. So what
 * came in less what went out is always what the injectors hold more than before.
 */
public final class NetworkLedger extends Ledger {
    /** {@link #busiest}'s channel for the whole network. */
    public static final int EVERY_CHANNEL = -1;
    /** Over how many whole seconds the busiest things are counted. */
    public static final int KEPT = Book.LANE_SECONDS;

    /** One thing and how much of it arrived over the kept seconds: items, millibuckets. */
    public record Moved(FilterContents.Entry what, long amount) {
    }

    /** While FE goes from pad to pad: what of it one of our own injectors took, and what of it one of them gave. */
    private boolean carryingEnergy;
    private long intoInjectors;
    private long outOfInjectors;
    /** The one that gives: what it takes back is what the receiver did not want after all. */
    private @Nullable EnergyInjectorBlockEntity giver;

    /** Which ledger this is: a link's rings are of one of them and of no other. */
    private static long made;
    private final long number = ++made;

    NetworkLedger(long time) {
        super(time);
    }

    // ------------------------------------------------------------------ writing it down

    /** All that arrived of one thing on one send ({@link PadAction#OUT}) or push. */
    void sent(PadChannel sender, PadAction way, ItemStack stack, long amount) {
        if (amount > 0) {
            sender.counted = book(Subject.ITEMS).add(sender.counted, stack, sender.index(), amount);
            worked(sender, way, amount);
        }
    }

    void sent(PadChannel sender, PadAction way, FluidStack fluid, long amount) {
        if (amount > 0) {
            sender.counted = book(Subject.FLUIDS).add(sender.counted, fluid, sender.index(), amount);
            worked(sender, way, amount);
        }
    }

    void sent(PadChannel sender, PadAction way, ResourceLocation chemical, long amount) {
        if (amount > 0) {
            sender.counted = book(Subject.CHEMICALS).add(sender.counted, chemical, sender.index(), amount);
            worked(sender, way, amount);
        }
    }

    /** What one pad's link took of a send or a push. */
    void took(PadChannel receiver, long amount) {
        if (amount > 0) {
            worked(receiver, PadAction.IN, amount);
        }
    }

    /** From here to {@link #energySent} what an injector of ours takes in came from a pad, and what one loses went into a pad. */
    void energyLeaves() {
        carryingEnergy = true;
        intoInjectors = 0;
        outOfInjectors = 0;
        giver = null;
    }

    void energyTaken(PadChannel link, long amount) {
        if (amount <= 0) {
            return;
        }
        worked(link, PadAction.IN, amount);
        PadFace receiver = link.pad();
        long out = amount - intoInjectors;
        intoInjectors = 0;
        if (out > 0) {
            Book<Subject.Place> book = book(Subject.ENERGY_OUT);
            receiver.drew = line(book, receiver.drew, receiver);
            book.addTo(receiver.drew, -1, out);
        }
    }

    void energySent(PadChannel sender, PadAction way, long amount) {
        carryingEnergy = false;
        if (amount > 0) {
            PadFace pad = sender.pad();
            worked(sender, way, amount);
            long in = amount - outOfInjectors;
            if (in > 0) {
                Book<Subject.Place> book = book(Subject.ENERGY_IN);
                pad.fed = line(book, pad.fed, pad);
                book.addTo(pad.fed, sender.index(), in);
            }
        }
    }

    /** An injector took FE in: from a cable or a machine beside it, unless a pad of ours just brought it. */
    void injectorFed(EnergyInjectorBlockEntity injector, long amount) {
        if (carryingEnergy && injector == giver) {
            outOfInjectors -= amount;
        } else if (carryingEnergy) {
            intoInjectors += amount;
        } else {
            injector.fed = book(Subject.ENERGY_IN).add(injector.fed, Subject.Place.of(injector.globalPos()), -1, amount);
        }
    }

    /** An injector lost FE: it paid for a send, or a block beside it took some, unless a pad of ours is just taking it on. */
    void injectorGave(EnergyInjectorBlockEntity injector, long amount) {
        if (carryingEnergy) {
            giver = injector;
            outOfInjectors += amount;
        } else {
            injector.spent = book(Subject.ENERGY_OUT).add(injector.spent, Subject.Place.of(injector.globalPos()), -1, amount);
        }
    }

    private void worked(PadChannel link, PadAction way, long amount) {
        PadFace pad = link.pad();
        Book<Subject.Place> book = book(Subject.PADS);
        pad.worked = line(book, pad.worked, pad);
        book.addTo(pad.worked, -1, thousandths(link.kind(), amount));
        pad.workedAt = time();
        if (link.ways == null || link.ways.ledger != number) {
            link.ways = new Ways(number, new Series[PadAction.values().length]);
        }
        Series[] rings = link.ways.rings;
        if (rings[way.ordinal()] == null) {
            rings[way.ordinal()] = Series.brief(KEPT);
        }
        rings[way.ordinal()].add(now(), amount);
    }

    /** What went through a link by In, by Out and by Push, a short ring each, kept at the link; the number is its ledger's. */
    record Ways(long ledger, @Nullable Series[] rings) {
    }

    /** What makes an item, a bucket and a thousand FE the same amount of work. */
    private static long thousandths(TransferKind kind, long amount) {
        return amount * (1000 / PadChannel.unitFor(kind));
    }

    private static @Nullable Book.Line<Subject.Place> line(Book<Subject.Place> book, @Nullable Book.Line<Subject.Place> last, PadFace pad) {
        Book.Line<Subject.Place> line = book.known(last);
        return line != null ? line : book.find(Subject.Place.of(pad.ref()));
    }

    // ------------------------------------------------------------------ the overview's Live tab

    /** How many seconds are over since somebody began to look: a window is told once for each. */
    public int seconds() {
        return (int) Math.min(Integer.MAX_VALUE, now());
    }

    /** How many whole seconds {@link #busiest} is about, at the most {@link #KEPT}. */
    public int kept() {
        return Math.min(KEPT, seconds());
    }

    /**
     * What a link moved one way in a tick, taken over the last whole seconds and at the most {@link #KEPT}: the number in
     * the head of its card in the pad's window. No number ({@code NaN}) while not one second is over.
     */
    public float perTick(PadChannel link, PadAction way) {
        if (kept() == 0) {
            return Float.NaN;
        }
        Series ring = link.ways == null || link.ways.ledger != number ? null : link.ways.rings[way.ordinal()];
        return ring == null ? 0 : ring.last(KEPT, now()) / (float) (kept() * SECOND);
    }

    private static Subject<?> of(TransferKind kind) {
        return switch (kind) {
            case ITEM -> Subject.ITEMS;
            case FLUID -> Subject.FLUIDS;
            case CHEMICAL -> Subject.CHEMICALS;
            case ENERGY, REDSTONE -> Subject.ENERGY_IN;
        };
    }

    /** What arrived over one channel in the last whole second. */
    public long lastSecond(int channel, TransferKind kind) {
        Book<?> book = kind == TransferKind.REDSTONE ? null : written(of(kind));
        return book == null ? 0 : book.lane(channel, 1);
    }

    /**
     * The things of one kind that moved most over the kept seconds, on one channel or on all of
     * them, the most first. Energy has no things to name.
     */
    public List<Moved> busiest(int channel, TransferKind kind, int most) {
        return switch (kind) {
            case ITEM -> busiest(Subject.ITEMS, channel, most, FilterContents.Entry::ofItem);
            case FLUID -> busiest(Subject.FLUIDS, channel, most, FilterContents.Entry::ofFluid);
            case CHEMICAL -> busiest(Subject.CHEMICALS, channel, most, FilterContents.Entry::ofChemical);
            case ENERGY, REDSTONE -> List.of();
        };
    }

    private <K> List<Moved> busiest(Subject<K> subject, int channel, int most, Function<K, FilterContents.Entry> shown) {
        Book<K> book = written(subject);
        if (book == null) {
            return List.of();
        }
        ToLongFunction<Book.Line<K>> amount = line -> channel == EVERY_CHANNEL ? line.flow().last(KEPT, now()) : book.lane(line, channel, KEPT);
        List<Book.Line<K>> lines = new ArrayList<>(book.lines());
        lines.removeIf(line -> amount.applyAsLong(line) <= 0);
        lines.sort(byAmount(amount));
        return lines.stream().limit(most).map(line -> new Moved(shown.apply(line.what()), amount.applyAsLong(line))).toList();
    }

    /** Of two that moved alike the one that came first, so they do not swap places every second. */
    public static <K> Comparator<Book.Line<K>> byAmount(ToLongFunction<Book.Line<K>> amount) {
        return Comparator.comparingLong(amount).reversed().thenComparingInt(Book.Line::id);
    }
}
