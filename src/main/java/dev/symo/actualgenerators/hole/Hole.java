package dev.symo.actualgenerators.hole;

import net.minecraft.world.phys.Vec3;

/** A black hole that is there, loose or in a cell, on either side of the game ({@link BlackHoles#in}). */
public interface Hole {
    Vec3 middle();

    HoleMass mass();

    /** Nothing holds it: it eats and pulls. */
    boolean isLoose();

    /** The black ball's radius in blocks, as it is seen just now. */
    double radius(float partialTick);

    /** Something from outside made it larger or smaller: whoever sees it is told. Server only. */
    void sizeChanged();

    /** Once a tick on a client, for one that nothing else ticks there. */
    default void clientTick() {
    }
}
