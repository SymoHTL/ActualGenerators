package dev.symo.actualgenerators.logistics;

import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/**
 * A block's tanks of chemicals behind one face, as the pads see them: a chemical is its id and an
 * amount in millibuckets, and nothing here names the mod it comes from ({@link Chemicals}).
 */
public interface ChemicalStore {
    int tanks();

    /** What this looks into: two stores that look into the same thing are one ({@link OneStore}). */
    default Object handler() {
        return this;
    }

    /** What a tank holds, or null for an empty one. */
    @Nullable ResourceLocation chemicalIn(int tank);

    /** How much a tank holds, in millibuckets. */
    long amountIn(int tank);

    /** Whether a tank is one for this chemical, whatever is in it now. */
    boolean isFor(int tank, ResourceLocation chemical);

    /** Whether a tank takes some of it now, from outside. */
    boolean takes(int tank, ResourceLocation chemical);

    /** Whether a tank takes so much of it now, all of it. */
    default boolean takes(int tank, ResourceLocation chemical, long amount) {
        return takes(tank, chemical);
    }

    /** @return how much of it went in */
    long insert(ResourceLocation chemical, long amount, boolean simulate);

    /** @return how much of it came out */
    long extract(ResourceLocation chemical, long amount, boolean simulate);
}
