package dev.symo.actualgenerators.storage;

import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.config.ServerConfig;
import net.minecraft.network.chat.Component;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.List;

/**
 * The four grades of Storage Ring, the weakest first. A closed band of them round a store's walls makes it hold that many
 * times as much ({@code stores.ringFactors}), and the weakest block of the band is the one that counts.
 */
public enum StorageRing implements StringRepresentable {
    STEEL("steel", 3),
    TUNGSTEN("tungsten", 10),
    DARMSTADTIUM("darmstadtium", 40),
    EXOTIC_MATTER("exotic_matter", 1_000_000);

    private static final double[] SHIPPED = Arrays.stream(values()).mapToDouble(ring -> ring.shipped).toArray();

    private final String word;
    private final double shipped;

    StorageRing(String word, double shipped) {
        this.word = word;
        this.shipped = shipped;
    }

    /** What the config starts with. */
    public static List<Number> shippedFactors() {
        return Arrays.stream(values()).<Number>map(ring -> (int) ring.shipped).toList();
    }

    /** How many times as much a store holds with a band of these. */
    public double factor() {
        return Math.max(1, ServerConfig.tierValue(ServerConfig.STORE_RING_FACTORS, ordinal(), SHIPPED));
    }

    /** The same of a band there may be none of. */
    public static double factorOf(@Nullable StorageRing ring) {
        return ring == null ? 1 : ring.factor();
    }

    /** The metal, as a window names it. */
    public Component metal() {
        return Component.translatable("gui.actualgenerators.ring." + word);
    }

    /** The factor as every text writes it. The last one's is beyond counting, and said so. */
    public Component written() {
        double factor = factor();
        return this == EXOTIC_MATTER ? tooMuch() : Numbers.sent(factor, factor == Math.rint(factor) ? 0 : 2);
    }

    /** A name with the factor after it: "Steel ×3". */
    public Component withFactor(Component name) {
        return Component.translatable(this == EXOTIC_MATTER ? "gui.actualgenerators.store.ring.too_much" : "gui.actualgenerators.store.ring", name, written());
    }

    /**
     * A band in a few words: what its grade is worth, the weakest's where they are mixed, or how much of it there is.
     *
     * @param ring    the grade that counts, null for a band with a gap
     * @param rings   how many places of it have a ring, and {@code weakest} how many of those one of the weakest grade
     * @param band    how many places there are
     * @return null where no place has one
     */
    public static @Nullable Component inWords(@Nullable StorageRing ring, int rings, int weakest, int band) {
        if (ring == null) {
            return rings == 0 ? null : Component.translatable("gui.actualgenerators.store.band.gap", Numbers.grouped(rings), Numbers.grouped(band));
        }
        Component words = ring.withFactor(ring.metal());
        return weakest < rings ? Component.translatable("gui.actualgenerators.store.ring.weakest", words) : words;
    }

    /** What stands in place of a number nobody needs: the last ring's factor, and the room of a store that a long cannot count. */
    public static Component tooMuch() {
        return Component.translatable("gui.actualgenerators.too_much");
    }

    /** The better of two bands, either of which there may be none of. */
    public static @Nullable StorageRing better(@Nullable StorageRing one, @Nullable StorageRing other) {
        return numberOf(one) >= numberOf(other) ? one : other;
    }

    /** The grade a block is, or null for any other. */
    public static @Nullable StorageRing of(BlockState state) {
        return state.getBlock() instanceof StorageRingBlock ring ? ring.grade() : null;
    }

    /** The grade a save names, or null for none and for a word there is no ring for. */
    public static @Nullable StorageRing named(String word) {
        for (StorageRing ring : values()) {
            if (ring.word.equals(word)) {
                return ring;
            }
        }
        return null;
    }

    /** By its place from one up, as a window's numbers have it; null for nought. */
    public static @Nullable StorageRing numbered(int number) {
        return number <= 0 || number > values().length ? null : values()[number - 1];
    }

    /** {@link #numbered} the other way. */
    public static int numberOf(@Nullable StorageRing ring) {
        return ring == null ? 0 : ring.ordinal() + 1;
    }

    @Override
    public String getSerializedName() {
        return word;
    }
}
