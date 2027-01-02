package dev.symo.actualgenerators.hole;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/** Where a Particle Collider hands over what it made that is no item: a black hole in the world. */
public final class BlackHoles {
    private BlackHoles() {
    }

    /** Why no black hole may open here for whoever placed the ring, or null where one may. */
    public static @Nullable Component mayOpen(ServerLevel level, Vec3 middle, @Nullable UUID owner) {
        return null;
    }

    /** The particles have collided: a black hole opens where they met, in the middle of this ring. */
    public static void born(ServerLevel level, Vec3 middle, BoundingBox ring, @Nullable UUID owner) {
    }
}
