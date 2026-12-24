package dev.symo.actualgenerators.storage;

import net.neoforged.neoforge.fluids.FluidStack;

import java.util.List;

/**
 * How high every fluid of a Stratum Tank stands: the one answer for the tank in the world and for
 * the gauge in its window.
 */
public final class TankLayers {
    private TankLayers() {
    }

    /**
     * The height of each layer, the lowest first, in whatever unit {@code height} is in. A layer
     * is never lower than {@code thinnest}, so a bucket in a tank of thousands is there to see,
     * and what is still to come keeps that much room: the top ones are never pushed out. A tank
     * that holds more than it has room for stands full to the top.
     */
    public static float[] heights(List<FluidStack> fluids, int capacity, float height, float thinnest) {
        long stored = 0;
        for (FluidStack fluid : fluids) {
            stored += fluid.getAmount();
        }
        double all = Math.max(1, Math.max(capacity, stored));
        float[] heights = new float[fluids.size()];
        float left = height;
        for (int layer = 0; layer < heights.length; layer++) {
            float most = Math.max(thinnest, left - (heights.length - 1 - layer) * thinnest);
            heights[layer] = Math.clamp((float) (height * fluids.get(layer).getAmount() / all), thinnest, most);
            left -= heights[layer];
        }
        return heights;
    }
}
