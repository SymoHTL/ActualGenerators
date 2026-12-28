package dev.symo.actualgenerators.item.gear;

import dev.symo.actualgenerators.item.FluxCrystalItem;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * A tool or a piece of armour that lives off a Flux Crystal: the Tuning Drill, the Arc Cutter, the
 * Arc Caster and the four pieces of the Arc Suit.
 *
 * <p>The crystal is in the item ({@link GearPower}), and it is the upgrade as well: a better one
 * makes the whole tool better. The game lets no class have two parents, and a piece of the suit
 * has to be an {@code ArmorItem}, so what they share is here and in {@link GearPower}.
 */
public interface Gear {
    /** The key that opens its window, in the controls list. */
    String OPENS = "key.actualgenerators.gear";

    /** A crystal goes into this one. Of the suit only the chestplate has it, for all four pieces. */
    default boolean takesCrystal() {
        return true;
    }

    /** What it is to a module. */
    GearModule.Host host();

    /** The modules it takes, into the slots behind the crystal's ({@link GearModules}). */
    default List<GearModule> modules() {
        return GearModule.of(host());
    }

    /** The least FE it does anything with: a tool with less in it than one block or one shot is empty. */
    default long least(ItemStack gear) {
        return 1;
    }

    /** What it takes out of the crystal and what for, in one line. */
    Component costs(ItemStack gear);

    /** How it is fitted, how it is opened, with the key as the player has it bound, and where to see what goes into it. */
    default List<Component> hints() {
        boolean worn = this instanceof ArcSuitItem;
        return List.of(Component.translatable("gui.actualgenerators.gear.hint." + (takesCrystal() ? "both" : "module")),
                Component.translatable("gui.actualgenerators.gear.opens." + (worn ? "worn" : "held"), Component.keybind(OPENS)), GearWords.hint());
    }

    /** The slot in {@link GearPower#slots} of this one of its kind that the stack goes into now, or -1 for something that does not go in. */
    default int slotFor(ItemStack gear, ItemStack stack) {
        if (stack.getItem() instanceof FluxCrystalItem) {
            return takesCrystal() ? GearPower.SLOT_CRYSTAL : -1;
        }
        return stack.getItem() instanceof GearModuleItem item ? GearModules.slotFor(gear, item.module()) : -1;
    }
}
