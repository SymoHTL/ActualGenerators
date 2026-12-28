package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.menu.ScrollTrack;
import dev.symo.actualgenerators.menu.TextPick;
import dev.symo.actualgenerators.menu.TextPick.Choice;
import dev.symo.actualgenerators.menu.TextPick.Spot;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;

/**
 * What a mouse that is held does in a window, dragging a scroll bar or selecting text in the NBT
 * editor: the arithmetic of the bar and of the choice. That every window hears the mouse is
 * {@code checkWindowsShareTheirParts}.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class HeldMouseTests {
    private HeldMouseTests() {
    }

    /** As high as the bars of our windows, over lists from one line too many to far more lines than pixels. */
    private static List<ScrollTrack> tracks() {
        List<ScrollTrack> tracks = new ArrayList<>();
        for (int height : new int[] {51, 82, 104, 161}) {
            for (int shown : new int[] {1, 4, 9}) {
                for (int more : new int[] {1, 2, 7, 60, 5_000}) {
                    tracks.add(new ScrollTrack(height, shown + more, shown));
                }
            }
        }
        return tracks;
    }

    @GameTest(template = "empty")
    public static void aPulledBarGoesWhereTheMouseGoes(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        for (ScrollTrack track : tracks()) {
            int room = track.height() - track.thumb();
            if (track.thumb() < 12 || room < 1 || track.top(0) != 0 || track.top(track.last()) != room) {
                wrong.add(track + ": a thumb of " + track.thumb() + " from " + track.top(0) + " to " + track.top(track.last()));
            }
            for (int from : new int[] {0, track.last() / 2, track.last()}) {
                if (track.pulled(from, 0) != from) {
                    wrong.add(track + ": taking hold at " + from + " moves it to " + track.pulled(from, 0));
                }
                if (track.pulled(from, track.height()) != track.last() || track.pulled(from, -track.height()) != 0) {
                    wrong.add(track + ": pulled past its ends from " + from + " it stops at " + track.pulled(from, -track.height())
                            + " and " + track.pulled(from, track.height()) + " of " + track.last());
                }
                if (Math.abs(track.pulledTop(0, room / 2.0) - room / 2.0) > 0.001) {
                    wrong.add(track + ": the thumb is at " + track.pulledTop(0, room / 2.0) + " with the mouse " + room / 2.0 + " down");
                }
            }
            int before = 0;
            for (int by = 0; by <= room; by++) {
                int now = track.pulled(0, by);
                if (now < before || Math.abs(track.top(now) - by) > Math.max(1, room / (double) track.last())) {
                    wrong.add(track + ": " + by + " pixels down it shows line " + now + " after " + before + ", whose place is " + track.top(now));
                }
                before = now;
            }
        }
        PadColourTests.none(wrong);
        helper.assertValueEqual(new ScrollTrack(80, 6, 6).last(), 0, "lines past a list that fits");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void aClickInTheTrackGoesAPageOn(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        for (ScrollTrack track : tracks()) {
            for (int first : new int[] {0, track.last() / 2, track.last()}) {
                double top = track.top(first);
                double under = top + track.thumb();
                if (track.paged(first, top + 0.01) != first || track.paged(first, under - 0.01) != first) {
                    wrong.add(track + ": a click on the thumb at line " + first + " leads to " + track.paged(first, top + 0.01));
                }
                if (top > 1 && track.paged(first, 0) != Math.max(0, first - track.shown())) {
                    wrong.add(track + ": a click over the thumb at line " + first + " leads to " + track.paged(first, 0));
                }
                if (under < track.height() - 1 && track.paged(first, track.height() - 0.5) != Math.min(track.last(), first + track.shown())) {
                    wrong.add(track + ": a click under the thumb at line " + first + " leads to " + track.paged(first, track.height() - 0.5));
                }
            }
        }
        PadColourTests.none(wrong);
        helper.succeed();
    }

    private static final String TEXT = "{Damage: 12b, id:\"mc:stick\"}";

    /** The pointer in the left half of a letter. */
    private static Spot on(int letter) {
        return new Spot(letter, letter);
    }

    private static String chosen(Choice choice) {
        return TEXT.substring(Math.min(choice.anchor(), choice.cursor()), Math.max(choice.anchor(), choice.cursor()));
    }

    @GameTest(template = "empty")
    public static void aHeldMouseChoosesText(GameTestHelper helper) {
        TextPick pick = new TextPick();
        int damage = TEXT.indexOf("Damage");
        int number = TEXT.indexOf("12b");
        helper.assertValueEqual(pick.press(TEXT, on(damage), -1, 1_000), new Choice(damage, damage), "a press sets the cursor");
        helper.assertTrue(pick.pull(TEXT, on(damage)) == null, "a hand that shakes on one letter chooses nothing");
        helper.assertValueEqual(chosen(pick.pull(TEXT, on(number))), "Damage: ", "what is chosen to the right");
        helper.assertValueEqual(chosen(pick.pull(TEXT, on(0))), "{", "what is chosen to the left of the press");
        helper.assertValueEqual(pick.pull(TEXT, on(damage)), new Choice(damage, damage), "back where it began nothing is chosen");

        // With shift what is chosen goes on from where it was begun.
        helper.assertValueEqual(chosen(pick.press(TEXT, on(number + 3), damage, 2_000)), "Damage: 12b", "chosen up to a click with shift");
        helper.assertValueEqual(chosen(pick.pull(TEXT, on(number))), "Damage: ", "and on with the mouse still held");

        // Twice in one place is a word, and then it goes on by words, to both sides of the first.
        pick.press(TEXT, on(number + 1), -1, 5_000);
        helper.assertValueEqual(chosen(pick.press(TEXT, on(number + 1), -1, 5_200)), "12b", "a double click");
        helper.assertValueEqual(chosen(pick.pull(TEXT, on(TEXT.indexOf("id") + 1))), "12b, id", "words to the right");
        helper.assertValueEqual(chosen(pick.pull(TEXT, on(damage + 2))), "Damage: 12b", "words to the left, the first with them");
        helper.assertValueEqual(pick.press(TEXT, on(number + 1), -1, 5_300), new Choice(number + 1, number + 1), "a press after it was pulled is a press");
        helper.assertValueEqual(chosen(pick.press(TEXT, on(number + 1), -1, 9_000)), "", "two slow presses are no double click");
        pick.press(TEXT, on(TEXT.length()), -1, 20_000);
        helper.assertValueEqual(chosen(pick.press(TEXT, on(TEXT.length()), -1, 20_100)), "\"}", "a double click past the end takes what stands last");
        helper.assertValueEqual(new TextPick().press("", on(0), -1, 0), new Choice(0, 0), "a box with nothing in it");
        helper.succeed();
    }
}
