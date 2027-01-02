package dev.symo.actualgenerators.world;

import dev.symo.actualgenerators.registry.ModFluids;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

import java.util.function.UnaryOperator;

/** Experience as the liquid a machine keeps it as: so many millibuckets a point ({@link ArcPylonBlockEntity#experienceUnit}), and no point is halved. */
public final class Experience {
    private Experience() {
    }

    public static boolean isIt(FluidStack fluid) {
        return fluid.is(ModFluids.LIQUID_EXPERIENCE.source().get());
    }

    /** The whole points in a tank. */
    public static int pointsIn(FluidStack held) {
        return isIt(held) ? held.getAmount() / ArcPylonBlockEntity.experienceUnit() : 0;
    }

    /**
     * Points of experience past the faces and then into the tank, as many as go; how many went. The tank has to have room for one:
     * a neighbour that takes part of a point leaves the rest of it to the tank, and no point is halved.
     *
     * @param handOn brings it out past the machine's faces, and answers what nobody took there
     */
    static int store(MachineTank tank, int points, UnaryOperator<FluidStack> handOn) {
        int unit = ArcPylonBlockEntity.experienceUnit();
        if (points <= 0 || tank.room() < unit) {
            return 0;
        }
        int offered = Math.min(points, Integer.MAX_VALUE / unit) * unit;
        FluidStack left = handOn.apply(new FluidStack(ModFluids.LIQUID_EXPERIENCE.source().get(), offered));
        int gone = offered - left.getAmount();
        int kept = Math.min(left.getAmount(), tank.room());
        kept -= (gone + kept) % unit;
        if (kept > 0) {
            tank.fill(left.copyWithAmount(kept), IFluidHandler.FluidAction.EXECUTE);
        }
        return (gone + kept) / unit;
    }

    /** The whole tank as experience for whoever clicked it; false when there is not a point in it. */
    static boolean drink(MachineTank tank, Player player) {
        int points = pointsIn(tank.getFluid());
        if (points <= 0) {
            return false;
        }
        tank.drain(points * ArcPylonBlockEntity.experienceUnit(), IFluidHandler.FluidAction.EXECUTE);
        player.giveExperiencePoints(points);
        return true;
    }
}
