package dev.symo.actualgenerators.gametest;

import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.phys.AABB;
import net.neoforged.fml.util.ObfuscationReflectionHelper;

import java.util.List;
import java.util.Objects;

/**
 * What lies and stands about in one test. Five blocks lie between two that run side by side: whoever looks or sweeps further finds, and
 * takes away, what is the next one's. Gate: {@code checkTestsStayOnTheirPlot}.
 */
final class Plot {
    /** Less than half of the way to the next test. */
    private static final double MARGIN = 2;
    /** Nothing runs above a test: trees grow out of it. */
    private static final double ABOVE = 64;

    private Plot() {
    }

    static AABB of(GameTestHelper helper) {
        AABB own = helper.getBounds().inflate(MARGIN);
        return own.setMaxY(own.maxY + ABOVE);
    }

    /** By where they stand and not by how wide they are: an Ender Dragon of the next test reaches into this one, and would be swept with it. */
    static <T extends Entity> List<T> all(GameTestHelper helper, Class<T> kind) {
        AABB own = of(helper);
        return helper.getLevel().getEntitiesOfClass(kind, own, one -> own.contains(one.position()));
    }

    /**
     * The points of experience on the ground. Two orbs of the same worth become one that counts for both, now and then and at once, and what an
     * orb says it is worth is for one of them.
     */
    static int points(GameTestHelper helper) {
        return all(helper, ExperienceOrb.class).stream().mapToInt(orb -> orb.getValue()
                * Objects.<Integer>requireNonNull(ObfuscationReflectionHelper.getPrivateValue(ExperienceOrb.class, orb, "count"))).sum();
    }
}
