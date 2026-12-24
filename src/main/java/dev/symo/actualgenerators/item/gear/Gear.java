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
    /** A crystal goes into this one. Of the suit only the chestplate has it, for all four pieces. */
    default boolean takesCrystal() {
        return true;
    }

    /** The modules it takes, each in its own slot behind the crystal's. */
    default List<GearModule> modules() {
        return List.of();
    }

    /** The least FE it does anything with: a tool with less in it than one block or one shot is empty. */
    default long least() {
        return 1;
    }

    /** What it takes out of the crystal and what for, in one line. */
    Component costs();

    /** How it is fitted and opened, in one line. */
    default Component hint() {
        return Component.translatable("gui.actualgenerators.gear.hint."
                + (!takesCrystal() ? "module" : modules().isEmpty() ? "crystal" : "both"));
    }

    /** Its slot in {@link GearPower#slots} for this stack, or -1 for something that does not go in. */
    default int slotFor(ItemStack stack) {
        if (stack.getItem() instanceof FluxCrystalItem) {
            return takesCrystal() ? GearPower.SLOT_CRYSTAL : -1;
        }
        int module = stack.getItem() instanceof GearModuleItem item ? modules().indexOf(item.module()) : -1;
        return module < 0 ? -1 : 1 + module;
    }
}
