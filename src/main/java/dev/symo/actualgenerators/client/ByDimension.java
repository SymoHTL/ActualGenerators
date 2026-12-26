package dev.symo.actualgenerators.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;

/**
 * What the client keeps of blocks by their place, a dimension apart: two dimensions have the same
 * places, and an outline switched on in the one stood round whatever was there in the other.
 *
 * @param <T> what is kept of one dimension
 */
final class ByDimension<T> {
    private final Map<ResourceKey<Level>, T> kept = new HashMap<>();
    private final Supplier<T> empty;

    ByDimension(Supplier<T> empty) {
        this.empty = empty;
    }

    /** What is kept of the dimension the player is in. */
    T here() {
        ClientLevel level = Minecraft.getInstance().level;
        return level == null ? empty.get() : kept.computeIfAbsent(level.dimension(), dimension -> empty.get());
    }

    void clear() {
        kept.clear();
    }
}
