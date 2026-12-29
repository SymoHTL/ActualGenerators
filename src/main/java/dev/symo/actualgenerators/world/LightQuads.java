package dev.symo.actualgenerators.world;

/**
 * Where a light in the world is written to, four corners a quad: the client's buffer, or a gametest's list. Without a class of the
 * client in it, so that what works a light out can be asked by a test.
 */
@FunctionalInterface
public interface LightQuads {
    /** One corner, in blocks from the origin of what is being drawn; colours and alpha from 0 to 1. */
    void corner(float x, float y, float z, float red, float green, float blue, float alpha);

    /**
     * How strong each of two equal layers is that together cover as much as one of {@code alpha}. A light is drawn once before
     * the game's translucent layer and once after it: where glass or water lies in front the second is not seen, and the first is, through it.
     */
    static float eachOfTwo(float alpha) {
        return 1 - (float) Math.sqrt(1 - Math.clamp(alpha, 0.0F, 1.0F));
    }

    /** How strong the second layer is, over a first of {@code first}, for both to cover as much as one of {@code alpha}. */
    static float over(float first, float alpha) {
        return 1 - (1 - alpha) / (1 - first);
    }
}
