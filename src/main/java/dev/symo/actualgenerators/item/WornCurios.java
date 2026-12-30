package dev.symo.actualgenerators.item;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.capabilities.EntityCapability;
import net.neoforged.neoforge.items.IItemHandler;

import java.util.ArrayList;
import java.util.List;

/**
 * What a player wears in the slots of Curios, where that mod is installed. It hands it out as an item handler on the
 * player, by a capability anybody may ask for by its name, so nothing of its code is used and this stands outside
 * {@code compat/}; without the mod nobody has one and nothing is worn. The slot itself is data
 * ({@code CuriosSlotProvider}), and what is worn in it ticks as in the inventory: that mod sees to it.
 */
public final class WornCurios {
    public static final String MOD = "curios";
    /** The slot for the Flux Coupler, which that mod gives every player, and what goes into it. */
    public static final String COUPLER_SLOT = "flux_coupler";
    public static final TagKey<Item> FITS_COUPLER_SLOT = ItemTags.create(ResourceLocation.fromNamespaceAndPath(MOD, COUPLER_SLOT));

    /** All its slots one after the other, by the name and the type that mod registers it under. */
    public static final EntityCapability<IItemHandler, Void> WORN =
            EntityCapability.createVoid(ResourceLocation.fromNamespaceAndPath(MOD, "item_handler"), IItemHandler.class);

    private WornCurios() {
    }

    public static boolean isThere() {
        return ModList.get().isLoaded(MOD);
    }

    /** The stacks themselves, as the inventory's are: what is changed on one is changed on what is worn. */
    public static List<ItemStack> all(Player player) {
        IItemHandler worn = player.getCapability(WORN);
        if (worn == null) {
            return List.of();
        }
        List<ItemStack> all = new ArrayList<>(worn.getSlots());
        for (int place = 0; place < worn.getSlots(); place++) {
            all.add(worn.getStackInSlot(place));
        }
        return all;
    }

    /** What is worn in this place; empty where there is none. */
    public static ItemStack at(Player player, int place) {
        IItemHandler worn = player.getCapability(WORN);
        return worn == null || place < 0 || place >= worn.getSlots() ? ItemStack.EMPTY : worn.getStackInSlot(place);
    }

    /** The place this very stack is worn in, or -1. */
    public static int placeOf(Player player, ItemStack stack) {
        IItemHandler worn = player.getCapability(WORN);
        for (int place = 0; worn != null && place < worn.getSlots(); place++) {
            if (worn.getStackInSlot(place) == stack) {
                return place;
            }
        }
        return -1;
    }
}
