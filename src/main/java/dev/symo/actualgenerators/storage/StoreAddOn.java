package dev.symo.actualgenerators.storage;

import dev.symo.actualgenerators.registry.ModBlocks;
import net.minecraft.network.chat.Component;
import net.minecraft.util.StringRepresentable;

/**
 * What a store can be taught by a block in its floor or its crown. One of each kind counts, and each has a tab in
 * the store's window ({@link StoreAddOnBlock}).
 */
public enum StoreAddOn implements StringRepresentable {
    /** A Depot counts the nugget, the ingot and the block of a metal as one. */
    COMPRESSION("compression"),
    /** What a full store has no room for, or has enough of, is destroyed instead of turned away. */
    VOID("void"),
    /** A crafting table over everything that is in a Depot. */
    CRAFTING("crafting");

    private final String word;

    StoreAddOn(String word) {
        this.word = word;
    }

    /** The block's id. */
    public String id() {
        return word + "_add_on";
    }

    public Component title() {
        return ModBlocks.STORE_ADD_ONS.get(this).get().getName();
    }

    @Override
    public String getSerializedName() {
        return word;
    }
}
