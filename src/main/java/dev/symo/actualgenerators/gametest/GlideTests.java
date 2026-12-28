package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.menu.Glide;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;

/** The bars move smoothly between two ticks. That every bar is drawn so is {@code checkWindowsShareTheirParts}. */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class GlideTests {
    private static final int TICK = 50;

    private GlideTests() {
    }

    /** What the server tells of a batch of so many ticks, in thousandths as a window has it. */
    private static double told(int tick, int batch) {
        return tick % batch * 1000L / batch / 1000.0;
    }

    /** Two batches on end, drawn at so many frames a second, with ticks that are not on the dot. */
    @GameTest(template = "empty")
    public static void aBarOfWorkRunsBetweenTheTicksAndNeverAhead(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        for (int frames : new int[] {60, 144, 240}) {
            for (int batch : new int[] {8, 20, 100, 700, 4_000}) {
                Glide glide = Glide.ofWork();
                String what = "a batch of " + batch + " ticks at " + frames + " frames: ";
                double step = Math.max(1.0 / batch, 0.001) + 0.001;
                double before = 0;
                double truthBefore = 0;
                double widest = 0;
                double farthest = 0;
                for (int frame = 0; frame * 1000L / frames < 2L * batch * TICK; frame++) {
                    long now = frame * 1000L / frames;
                    // A tick comes up to 8 ms late, and not each as late as the one before it.
                    int tick = (int) (now / TICK);
                    if (now % TICK < tick * 5 % 9) {
                        tick--;
                    }
                    double truth = told(Math.max(0, tick), batch);
                    double shown = glide.at(truth, now);
                    if (shown > truth + 1e-9) {
                        wrong.add(what + shown + " shown of " + truth);
                    }
                    if (truth < truthBefore ? shown != truth : shown < before - 1e-9) {
                        wrong.add(what + "from " + before + " to " + shown + " as " + truthBefore + " went to " + truth);
                    }
                    if (tick > 4 && truth >= truthBefore) {
                        widest = Math.max(widest, shown - before);
                        farthest = Math.max(farthest, truth - shown);
                    }
                    before = shown;
                    truthBefore = truth;
                }
                if (farthest > 2 * step) {
                    wrong.add(what + "up to " + farthest + " behind, and a step is " + step);
                }
                // At 60 frames there are three of them to a tick, at 240 twelve: each takes its part of the step.
                double part = step * Math.max(0.2, 1.6 * 20 / frames);
                if (widest > part) {
                    wrong.add(what + "jumps by " + widest + " in one frame, and a step is " + step);
                }
            }
        }
        PadColourTests.none(wrong);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void aBarStandsWhenItsMachineDoes(GameTestHelper helper) {
        Glide glide = Glide.ofWork();
        helper.assertValueEqual(glide.at(0, 0), 0.0, "a window that has been told nothing yet");
        helper.assertValueEqual(glide.at(0.4, TICK), 0.4, "the first number it is told, which no bar runs up to");
        glide.at(0.5, 2 * TICK);
        double running = glide.at(0.5, 2 * TICK + TICK / 2);
        helper.assertTrue(running > 0.44 && running < 0.46, "half a tick later the bar is at " + running);
        for (int later = 3; later < 200; later++) {
            helper.assertValueEqual(glide.at(0.5, later * TICK), 0.5, "the bar of a machine that stands");
        }
        glide.at(0.6, 200 * TICK);
        helper.assertValueEqual(glide.at(0.6, 201 * TICK), 0.6, "a tick after it goes on, however long it stood");
        helper.assertValueEqual(glide.at(0, 202 * TICK), 0.0, "a new batch");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void aLevelGoesBothWays(GameTestHelper helper) {
        Glide glide = Glide.ofLevel();
        glide.at(0, 0);
        glide.at(0.5, TICK);
        for (int to : new int[] {60, 50}) {
            long now = to == 60 ? 2 * TICK : 3 * TICK;
            double from = glide.at(to == 60 ? 0.5 : 0.6, now - 1);
            glide.at(to / 100.0, now);
            double shown = glide.at(to / 100.0, now + TICK / 2);
            helper.assertTrue(shown > 0.51 && shown < 0.59, "half way from " + from + " to " + to + " the bar is at " + shown);
        }
        helper.assertValueEqual(glide.at(0.5, 5 * TICK), 0.5, "where the level comes to rest");
        helper.assertValueEqual(glide.at(0.05, 6 * TICK), 0.05, "a store whose crystals were pulled out");
        helper.succeed();
    }
}
