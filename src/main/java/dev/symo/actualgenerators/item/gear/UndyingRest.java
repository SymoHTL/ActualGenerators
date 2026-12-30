package dev.symo.actualgenerators.item.gear;

import dev.symo.actualgenerators.item.CarriedClock;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.IntTag;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.common.util.INBTSerializable;
import org.jetbrains.annotations.Nullable;

/**
 * Until when the Undying Module rests for one player. It is the player's and not the chestplate's, so neither another one nor
 * taking it off makes it shorter. Written down is what is left of it: {@link CarriedClock} starts anew with every server.
 */
public final class UndyingRest implements INBTSerializable<IntTag> {
    private final Player wearer;
    private long until;

    public UndyingRest(Player wearer) {
        this.wearer = wearer;
    }

    static UndyingRest of(Player wearer, int ticks) {
        UndyingRest rest = new UndyingRest(wearer);
        rest.until = CarriedClock.now(wearer) + ticks;
        return rest;
    }

    long ticksLeft() {
        return Math.max(0, until - CarriedClock.now(wearer));
    }

    /** Nothing once it is over. */
    @Override
    public @Nullable IntTag serializeNBT(HolderLookup.Provider provider) {
        long left = ticksLeft();
        return left == 0 ? null : IntTag.valueOf((int) left);
    }

    @Override
    public void deserializeNBT(HolderLookup.Provider provider, IntTag tag) {
        until = CarriedClock.now(wearer) + Math.clamp(tag.getAsInt(), 0, GearStats.undyingRestTicks());
    }
}
