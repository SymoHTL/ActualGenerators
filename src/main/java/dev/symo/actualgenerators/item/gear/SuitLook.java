package dev.symo.actualgenerators.item.gear;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.registry.ModDataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import java.util.Locale;

/**
 * What a piece of the Arc Suit looks like, worn and as an item. Each piece has its own, free and at any time, picked
 * in the suit window: Bulwark is the base, Vector and Stormcaller are the others. It is written on the piece by its
 * place here, so one is only ever added at the end.
 */
public enum SuitLook {
    BULWARK,
    VECTOR,
    STORMCALLER;

    /** The look an item's picture shows, by its place here. */
    public static final ResourceLocation SHOWN = ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID, "suit_look");

    private static final SuitLook[] VALUES = values();

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public Component label() {
        return Component.translatable("gui.actualgenerators.gear.look." + id());
    }

    public SuitLook next() {
        return VALUES[(ordinal() + 1) % VALUES.length];
    }

    /** The one before: what a right click on a button that cycles gives. */
    public SuitLook previous() {
        return VALUES[(ordinal() + VALUES.length - 1) % VALUES.length];
    }

    /** What this piece looks like: a number no look has is the first. */
    public static SuitLook of(ItemStack piece) {
        int place = piece.getOrDefault(ModDataComponents.SUIT_LOOK.get(), 0);
        return place > 0 && place < VALUES.length ? VALUES[place] : BULWARK;
    }

    /** The first is not written down, so a piece that is set back is as it was made. */
    public void on(ItemStack piece) {
        if (this == BULWARK) {
            piece.remove(ModDataComponents.SUIT_LOOK.get());
        } else {
            piece.set(ModDataComponents.SUIT_LOOK.get(), ordinal());
        }
    }
}
