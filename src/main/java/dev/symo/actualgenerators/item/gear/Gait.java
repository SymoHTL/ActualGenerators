package dev.symo.actualgenerators.item.gear;

import net.minecraft.world.entity.player.Player;

import java.util.Locale;

/** How the wearer of the Arc Leggings goes. The Servo has a speed for each, sprinting and walking apart. */
public enum Gait {
    WALK, SPRINT;

    public static Gait of(Player wearer) {
        return wearer.isSprinting() ? SPRINT : WALK;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }
}
