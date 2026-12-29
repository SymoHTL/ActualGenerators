package dev.symo.actualgenerators.storage;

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
    public static float[] heights(List<FluidLayer> layers, long capacity, float height, float thinnest) {
        double all = Math.max(1, Math.max(capacity, FluidLayer.sum(layers)));
        float[] heights = new float[layers.size()];
        float left = height;
        for (int layer = 0; layer < heights.length; layer++) {
            float most = Math.max(thinnest, left - (heights.length - 1 - layer) * thinnest);
            heights[layer] = Math.clamp((float) (height * layers.get(layer).amount() / all), thinnest, most);
            left -= heights[layer];
        }
        return heights;
    }
}
