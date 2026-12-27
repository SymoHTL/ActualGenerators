package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.logistics.FilterContents;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.menu.EnergyInjectorMenu;
import dev.symo.actualgenerators.menu.FilterWindowText;
import dev.symo.actualgenerators.menu.LogicPadMenu;
import dev.symo.actualgenerators.menu.MachineLayout;
import dev.symo.actualgenerators.menu.PadAreaMenu;
import dev.symo.actualgenerators.menu.PadWindowText;
import dev.symo.actualgenerators.menu.PadWindowText.Tone;
import dev.symo.actualgenerators.menu.WindowColours;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * What the logistics windows are drawn in, worked out as WCAG counts it: words 4.5 to 1 against what they stand on,
 * pictures 3 to 1, and nothing said by a colour alone.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class PadColourTests {
    /** The tones that are pale on purpose, each with what it may not fall under. */
    private static final Map<Tone, Double> PALE = Map.of(
            // A caption whose number means nothing for the open kind; the number is not there at all.
            Tone.NA, 1.0,
            // The tier's own number, against the white of one the player set.
            Tone.FADED, 3.0);

    private PadColourTests() {
    }

    @GameTest(template = "empty")
    public static void everyToneReadsOnItsGround(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        for (Tone tone : Tone.values()) {
            below(wrong, tone + " on its ground", tone.colour, tone.ground, PALE.getOrDefault(tone, WindowColours.WORDS));
        }
        below(wrong, "what an empty box to type in says", WindowColours.HINT, WindowColours.WELL, WindowColours.WORDS);
        for (int typed : new int[] {WindowColours.INK_LIGHT, WindowColours.TEXT_NAME, WindowColours.TEXT_ALERT}) {
            below(wrong, "what is typed in a box", typed, WindowColours.WELL, WindowColours.WORDS);
        }
        below(wrong, "a line that asks a second time", LogicPadMenu.leaveLine().tone().colour, WindowColours.ground(WindowColours.ARMED), WindowColours.WORDS);
        below(wrong, "a button that asks a second time", WindowColours.inkFor(WindowColours.ARMED), WindowColours.ground(WindowColours.ARMED), WindowColours.WORDS);
        // A box's line has the tone of the ground the box has: grey words for the light panel in a dark box were the defect.
        on(wrong, "the label box with no label", PadWindowText.labelEmpty(LogicPadMenu.LABEL_TEXT), WindowColours.ROW);
        on(wrong, "the label box with a label", PadWindowText.label(LogicPadMenu.LABEL_TEXT, "Smeltery"), WindowColours.ROW);
        on(wrong, "the label box with a banner", PadWindowText.banner(LogicPadMenu.LABEL_TEXT, 3), WindowColours.WELL);
        on(wrong, "the label being typed", PadWindowText.labelHint(), WindowColours.WELL);
        on(wrong, "a channel's own colour name", PadWindowText.band(LogicPadMenu.BAND_TEXT, 5, ""), WindowColours.ROW);
        on(wrong, "an unpicked source", PadWindowText.segment(LogicPadMenu.LABEL_TEXT, "CO", false), WindowColours.WELL);
        none(wrong);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void everyKindPictureReadsOnItsTab(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        for (TransferKind kind : TransferKind.values()) {
            below(wrong, "the picture of " + kind, WindowColours.kindInk(kind), WindowColours.WELL, WindowColours.PICTURES);
        }
        // The dark plate behind it has to find room between the tick and the triangles, on every tab there is.
        for (boolean chemicals : new boolean[] {false, true}) {
            for (TransferKind kind : LogicPadMenu.tabs(chemicals)) {
                MachineLayout.Box tab = LogicPadMenu.tabButton(kind, chemicals);
                MachineLayout.Box plate = LogicPadMenu.tabPicture(kind, chemicals).grow(2);
                MachineLayout.Box carry = LogicPadMenu.carryBox(kind, chemicals);
                if (!PadWindowTests.inside(plate, tab.grow(-1)) || plate.x() < carry.x() + carry.width()
                        || plate.x() + plate.width() > tab.x() + LogicPadMenu.tabArrow(chemicals)) {
                    wrong.add("the plate of " + kind + " at " + plate + " leaves its tab " + tab
                            + ", or meets the tick or the triangles, chemicals " + chemicals);
                }
            }
        }
        none(wrong);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void everyNetworkColourLeavesItsNameReadable(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        for (int colour : networkColours()) {
            for (boolean inReach : new boolean[] {true, false}) {
                PadWindowText.Line pad = PadWindowText.network(LogicPadMenu.NETWORK_BUTTON,
                        new PadWindowText.Network("Main", 12, 1, inReach, colour));
                below(wrong, "a pad's network line, in reach " + inReach, pad.tone().colour,
                        WindowColours.ground(PadWindowText.networkLook(true, inReach, colour).fill()), 4.0);
            }
            below(wrong, "an injector's network line", EnergyInjectorMenu.networkLine(true, "Main", colour).tone().colour,
                    WindowColours.ground(PadWindowText.networkLook(true, true, colour).fill()), 4.0);
        }
        // Not linked looks the same in both windows: red words on the bare panel, in a red frame.
        WindowColours.Look none = PadWindowText.networkLook(false, false, 0);
        for (PadWindowText.Line line : List.of(PadWindowText.network(LogicPadMenu.NETWORK_BUTTON, null),
                EnergyInjectorMenu.networkLine(false, "", 0))) {
            on(wrong, "a line with no network", line, none.fill());
            below(wrong, "a line with no network", line.tone().colour, none.fill(), WindowColours.WORDS);
        }
        none(wrong);
        helper.succeed();
    }

    /**
     * What the Linking Tool writes beside a pad stands on a dark plate, and a network can be any colour: its name is read
     * there as in a window, black and blue ones too, and stays its own colour where that reads.
     */
    @GameTest(template = "empty")
    public static void everyNetworksNameReadsInTheWorld(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        for (int colour : networkColours()) {
            below(wrong, "a network's name in the world", WindowColours.nameInTheWorld(colour), WindowColours.WELL, WindowColours.WORDS);
            if (WindowColours.contrast(colour, WindowColours.WELL) >= WindowColours.WORDS && WindowColours.rgb(WindowColours.nameInTheWorld(colour)) != colour) {
                wrong.add(String.format(Locale.ROOT, "%06X reads as it is and is written as %06X", colour, WindowColours.nameInTheWorld(colour)));
            }
        }
        for (DyeColor channel : DyeColor.values()) {
            below(wrong, "the triangles of the channel " + channel, WindowColours.markInTheWorld(channel.getTextureDiffuseColor()),
                    WindowColours.WELL, WindowColours.PICTURES);
        }
        none(wrong);
        helper.succeed();
    }

    /** Every dye, and every hue a network can start with. */
    private static List<Integer> networkColours() {
        List<Integer> colours = new ArrayList<>();
        for (DyeColor dye : DyeColor.values()) {
            colours.add(dye.getTextureDiffuseColor() & 0xFFFFFF);
        }
        for (int hue = 0; hue < 360; hue++) {
            colours.add(Mth.hsvToRgb(hue / 360.0F, 0.65F, 1.0F) & 0xFFFFFF);
        }
        return colours;
    }

    @GameTest(template = "empty")
    public static void everySwitchSaysOnAndOffWithoutColour(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        told(wrong, "In, Out and Push, and a Filter entry's switches", WindowColours.Look.switched(true), WindowColours.Look.switched(false));
        told(wrong, "a role on a kind the channel does not carry", WindowColours.Look.switched(true, WindowColours.ROW),
                WindowColours.Look.switched(false, WindowColours.ROW));
        told(wrong, "a side in the window for many pads", PadAreaMenu.sideLook(true), PadAreaMenu.sideLook(false));
        rowMarks(wrong);
        none(wrong);
        helper.succeed();
    }

    /** A row of a Filter says In, Out and Push in the same word either way: off is struck out, not only grey. */
    private static void rowMarks(List<String> wrong) {
        FilterContents.Entry entry = FilterContents.Entry.ofItem(new ItemStack(Items.IRON_INGOT));
        List<PadWindowText.Line> on = FilterWindowText.rowMarks(0, entry.withDirections(true, true, true));
        List<PadWindowText.Line> off = FilterWindowText.rowMarks(0, entry.withDirections(false, false, false));
        // The first is Allow or Block, two words.
        for (int mark = 1; mark < on.size(); mark++) {
            Component lit = on.get(mark).forms().getFirst().apply(Component.empty());
            Component dark = off.get(mark).forms().getFirst().apply(Component.empty());
            if (lit.getStyle().isStrikethrough() || !dark.getStyle().isStrikethrough()) {
                wrong.add("the word " + on.get(mark).box().name() + " in a Filter's row: on and off are told apart by nothing but a colour");
            }
        }
    }

    /** On and off have edges that stay apart when all colour is taken away. */
    private static void told(List<String> wrong, String what, WindowColours.Look on, WindowColours.Look off) {
        if (WindowColours.contrast(on.edge(), off.edge()) < WindowColours.PICTURES) {
            wrong.add(what + ": on and off are told apart by nothing but a colour");
        }
    }

    private static void on(List<String> wrong, String what, PadWindowText.Line line, int ground) {
        if (line.tone().ground != ground) {
            wrong.add(what + " is written in " + line.tone() + ", which is for another ground: "
                    + told(WindowColours.contrast(line.tone().colour, ground)) + " to 1 on this one");
        }
    }

    private static void below(List<String> wrong, String what, int ink, int ground, double least) {
        double is = WindowColours.contrast(ink, ground);
        if (is < least) {
            wrong.add(String.format(Locale.ROOT, "%s: %06X on %06X is %s to 1, not %s", what, ink & 0xFFFFFF, ground & 0xFFFFFF,
                    told(is), told(least)));
        }
    }

    private static String told(double contrast) {
        return String.format(Locale.ROOT, "%.2f", contrast);
    }

    static void none(List<String> wrong) {
        if (!wrong.isEmpty()) {
            throw new GameTestAssertException(wrong.size() + " wrong: " + String.join("; ", wrong.subList(0, Math.min(12, wrong.size()))));
        }
    }
}
