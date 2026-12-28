package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.world.LightQuads;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** What is drawn into the world as light: the sums behind it, which name no class of the client. */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class WorldLightTests {
    private static final String PLATFORM = "platform";

    private WorldLightTests() {
    }

    /**
     * A light is seen through glass as well, the Arc Pylon's arc for one. It is drawn before the game's glass and
     * again after it, and where no glass is both together are as strong as it was asked to be, whatever is behind
     * them.
     */
    @GameTest(template = PLATFORM)
    public static void twoLayersCoverAsMuchAsOne(GameTestHelper helper) {
        for (int percent = 0; percent <= 100; percent += 5) {
            float alpha = percent / 100F;
            float half = LightQuads.eachOfTwo(alpha);
            float left = (1 - half) * (1 - half);
            helper.assertTrue(Math.abs(1 - left - alpha) < 0.001F, "two layers of " + half + " cover " + (1 - left) + " and not " + alpha);
            helper.assertTrue(percent == 0 || half >= alpha / 2, "what is left behind glass of " + alpha + ": " + half);
            for (float first = 0; first < alpha && first < 1; first += 0.1F) {
                float both = 1 - (1 - first) * (1 - LightQuads.over(first, alpha));
                helper.assertTrue(Math.abs(both - alpha) < 0.001F, first + " and the rest over it cover " + both + " and not " + alpha);
            }
        }
        helper.succeed();
    }
}
