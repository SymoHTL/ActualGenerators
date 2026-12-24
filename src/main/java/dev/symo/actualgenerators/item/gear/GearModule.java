package dev.symo.actualgenerators.item.gear;

import dev.symo.actualgenerators.Numbers;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ArmorItem;

import java.util.Locale;

/** What goes into a piece of the Arc Suit (Symo's picks, {@code design/world-storage-tools.md}, section 6). */
public enum GearModule {
    /** Sees in the dark. */
    SIGHT(ArmorItem.Type.HELMET),
    /** Breathes under water. */
    BREATHER(ArmorItem.Type.HELMET),
    /** Flies. */
    FLIGHT(ArmorItem.Type.CHESTPLATE),
    /** Walks faster and steps up a whole block. */
    SERVO(ArmorItem.Type.LEGGINGS),
    /** Takes the fall. */
    DAMPER(ArmorItem.Type.BOOTS);

    private final ArmorItem.Type piece;

    GearModule(ArmorItem.Type piece) {
        this.piece = piece;
    }

    /** The one piece it goes into. */
    public ArmorItem.Type piece() {
        return piece;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** What it does, in one line. */
    public Component tells() {
        return Component.translatable("gui.actualgenerators.gear.module." + id());
    }

    /** What it draws, in one line. */
    public Component costs() {
        return this == DAMPER ? Component.translatable("gui.actualgenerators.gear.costs.damper", Numbers.grouped(GearStats.damperEnergy()))
                : Component.translatable("gui.actualgenerators.gear.costs.module", Numbers.grouped(GearStats.moduleEnergy(this)));
    }
}
