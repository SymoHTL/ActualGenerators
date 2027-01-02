package dev.symo.actualgenerators.stats;

import dev.symo.actualgenerators.logistics.PadRef;
import it.unimi.dsi.fastutil.Hash;
import net.minecraft.core.GlobalPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackLinkedSet;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidStackLinkedSet;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.UnaryOperator;

/**
 * What a {@link Book} is about, and what tells one of its lines from another. A pad network writes what
 * moved over it, once; a store writes what came in and what went out.
 */
public final class Subject<K> {
    /** A block or a pad: where it is, and on which face where it is a pad. */
    public record Place(GlobalPos at, @Nullable PadRef pad) {
        public static Place of(PadRef pad) {
            return new Place(pad.at(), pad);
        }

        public static Place of(GlobalPos block) {
            return new Place(block, null);
        }
    }

    private static final List<Subject<?>> ALL = new ArrayList<>();

    private static final Hash.Strategy<Object> PLAIN = new Hash.Strategy<>() {
        @Override
        public int hashCode(Object thing) {
            return thing == null ? 0 : thing.hashCode();
        }

        @Override
        public boolean equals(Object one, Object other) {
            return one == other || one != null && one.equals(other);
        }
    };

    /** A network has more pads than kinds of things, and a pad past the last line would look as if it stood still. */
    private static final int PADS_FOR_A_THING = 8;

    public static final Subject<ItemStack> ITEMS = ofItems();
    public static final Subject<FluidStack> FLUIDS = ofFluids();
    public static final Subject<ResourceLocation> CHEMICALS = new Subject<>(PLAIN, UnaryOperator.identity(), 1);
    public static final Subject<ItemStack> ITEMS_IN = ofItems();
    public static final Subject<ItemStack> ITEMS_OUT = ofItems();
    public static final Subject<FluidStack> FLUIDS_IN = ofFluids();
    public static final Subject<FluidStack> FLUIDS_OUT = ofFluids();
    /** What came into a store and was destroyed: it is in neither of the two above. */
    public static final Subject<ItemStack> ITEMS_VOIDED = ofItems();
    public static final Subject<FluidStack> FLUIDS_VOIDED = ofFluids();
    /** FE, and on a network whose block it came from or went to. */
    public static final Subject<Place> ENERGY_IN = ofPlaces();
    public static final Subject<Place> ENERGY_OUT = ofPlaces();
    /** What each pad gave and took, in thousandths of an item, a bucket or a thousand FE ({@code PadChannel.unitFor}). */
    public static final Subject<Place> PADS = ofPlaces();

    private final int index;
    private final Hash.Strategy<? super K> same;
    private final UnaryOperator<K> copy;
    private final int room;

    private Subject(Hash.Strategy<? super K> same, UnaryOperator<K> copy, int room) {
        this.index = ALL.size();
        this.same = same;
        this.copy = copy;
        this.room = room;
        ALL.add(this);
    }

    private static Subject<ItemStack> ofItems() {
        return new Subject<>(ItemStackLinkedSet.TYPE_AND_TAG, stack -> stack.copyWithCount(1), 1);
    }

    private static Subject<FluidStack> ofFluids() {
        return new Subject<>(FluidStackLinkedSet.TYPE_AND_COMPONENTS, fluid -> fluid.copyWithAmount(1), 1);
    }

    private static Subject<Place> ofPlaces() {
        return new Subject<>(PLAIN, UnaryOperator.identity(), PADS_FOR_A_THING);
    }

    static List<Subject<?>> all() {
        return Collections.unmodifiableList(ALL);
    }

    int index() {
        return index;
    }

    Hash.Strategy<? super K> same() {
        return same;
    }

    /** One of it that is nobody else's to change. */
    K copy(K thing) {
        return copy.apply(thing);
    }

    /** How many lines there is room for, where there is room for this many things. */
    int room(int things) {
        return things * room;
    }
}
