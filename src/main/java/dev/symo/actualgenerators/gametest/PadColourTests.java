package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.logistics.FilterContents;
import dev.symo.actualgenerators.logistics.LinkNetworkManager;
import dev.symo.actualgenerators.logistics.PadAction;
import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.logistics.Sharing;
import dev.symo.actualgenerators.logistics.SignalSource;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.menu.FilterMenu;
import dev.symo.actualgenerators.menu.FilterWindowText;
import dev.symo.actualgenerators.menu.InjectorWindowText;
import dev.symo.actualgenerators.menu.LogicPadMenu;
import dev.symo.actualgenerators.menu.MachineCardMenu;
import dev.symo.actualgenerators.menu.PadAreaMenu;
import dev.symo.actualgenerators.menu.PadCards;
import dev.symo.actualgenerators.menu.NetworkOverviewMenu;
import dev.symo.actualgenerators.menu.OverviewWindowText;
import dev.symo.actualgenerators.menu.PadWindowText;
import dev.symo.actualgenerators.menu.PadWindowText.Tone;
import dev.symo.actualgenerators.menu.PickerWindowText;
import dev.symo.actualgenerators.menu.WindowAnswer;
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
import java.util.UUID;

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
        // The label's box is dark whatever it says: every line of it reads there.
        for (PadWindowText.Line label : List.of(PadWindowText.labelEmpty(LogicPadMenu.LABEL_TEXT), PadWindowText.label(LogicPadMenu.LABEL_TEXT, "Smeltery"),
                PadWindowText.bannerInHeader(LogicPadMenu.LABEL_TEXT, 3, 0), PadWindowText.bannerInHeader(LogicPadMenu.LABEL_TEXT, 0, 3),
                PadWindowText.bannerInHeader(LogicPadMenu.LABEL_TEXT, 3, 3), PadWindowText.labelHint())) {
            below(wrong, "the label box in " + label.tone(), label.tone().colour, WindowColours.WELL, WindowColours.WORDS);
        }
        // A role in its own colour, a source that is picked, and either of them not.
        for (PadAction action : PadAction.values()) {
            for (boolean on : new boolean[] {false, true}) {
                int colour = LogicPadMenu.wayColour(action);
                int head = WindowColours.headGround(colour, on);
                below(wrong, action + " in the head of its card, on " + on, WindowColours.headInk(colour, on), head, WindowColours.WORDS);
                // The light over a lit head is strongest where the word starts.
                int lit = on ? WindowColours.towards(head, colour, WindowColours.HEAD_LIGHT / 255.0F) : head;
                below(wrong, action + " where its head is lightest, on " + on, WindowColours.headInk(colour, on), lit, WindowColours.WORDS);
                for (Tone note : List.of(Tone.GOOD, Tone.QUIET, Tone.WARN)) {
                    below(wrong, "what " + action + " moves, in " + note, note.colour, head, WindowColours.WORDS);
                }
            }
        }
        below(wrong, "a redstone key a signal holds", WindowColours.inkFor(WindowColours.MODE_WITH_SIGNAL), WindowColours.ground(WindowColours.MODE_WITH_SIGNAL),
                WindowColours.WORDS);
        for (WindowAnswer answer : PadWindowTests.answers()) {
            below(wrong, "the answer " + answer, answer.line(LogicPadMenu.NETWORK_TEXT).tone().colour, WindowColours.KEY, WindowColours.WORDS);
        }
        for (boolean picked : new boolean[] {false, true}) {
            below(wrong, "a source, picked " + picked, LogicPadMenu.sourceLine(PadCards.of(TransferKind.REDSTONE).source(SignalSource.STOCK), SignalSource.STOCK, picked).tone().colour,
                    WindowColours.ground(WindowColours.Look.picked(picked).fill()), WindowColours.WORDS);
        }
        none(wrong);
        helper.succeed();
    }

    /** A channel can be any of the sixteen dyes, white and black among them: its number reads on what that colours. */
    @GameTest(template = "empty")
    public static void everyChannelReadsOnItsOwnColour(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        for (int channel = 0; channel < PadFace.CHANNELS; channel++) {
            int colour = WindowColours.opaque(DyeColor.byId(channel).getTextureDiffuseColor());
            for (boolean used : new boolean[] {false, true}) {
                below(wrong, "the number of channel " + channel + ", used " + used, LogicPadMenu.cellLine(channel, used).tone().colour,
                        LogicPadMenu.cellGround(colour, used), WindowColours.WORDS);
            }
            // Its light is the open cell's edge on the glass, whatever the cell is filled with, and the bar before its name.
            for (int ground : new int[] {WindowColours.PANEL, WindowColours.WELL, LogicPadMenu.cellGround(colour, false), LogicPadMenu.cellGround(colour, true)}) {
                below(wrong, "the light of channel " + channel, LogicPadMenu.channelLight(colour), ground, WindowColours.PICTURES);
            }
        }
        // A mark at the dark foot of a cell and on a tab, and one that is off beside it.
        for (PadAction way : LogicPadMenu.ways()) {
            for (int ground : new int[] {WindowColours.WELL, WindowColours.PANEL, LogicPadMenu.markColour(way, false)}) {
                below(wrong, "the mark of " + way, LogicPadMenu.markColour(way, true), ground, WindowColours.PICTURES);
            }
        }
        none(wrong);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void everyKindPictureReadsOnItsTab(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        for (TransferKind kind : TransferKind.values()) {
            below(wrong, "the picture of " + kind, WindowColours.kindInk(kind), WindowColours.WELL, WindowColours.PICTURES);
        }
        // It stands on the tab itself, shut or open.
        for (TransferKind kind : TransferKind.values()) {
            below(wrong, "the picture of " + kind + " on its open tab", LogicPadMenu.tabInk(kind, true), WindowColours.ground(WindowColours.ACCENT), WindowColours.PICTURES);
            below(wrong, "the picture of " + kind + " on its shut tab", LogicPadMenu.tabInk(kind, false), WindowColours.SHUT_TAB, WindowColours.PICTURES);
        }
        none(wrong);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void everyNetworkColourLeavesItsNameReadable(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        for (int colour : networkColours()) {
            for (boolean inReach : new boolean[] {true, false}) {
                PadWindowText.NetworkWords pad = LogicPadMenu.networkWords(new PadWindowText.Network("Main", 12, 1, inReach, colour), text -> 30);
                int fill = PadWindowText.networkLook(true, inReach, colour).fill();
                below(wrong, "a pad's network key, in reach " + inReach, pad.name().tone().colour, WindowColours.ground(fill), 4.0);
                below(wrong, "what is on it, in reach " + inReach, WindowColours.inkFor(fill), WindowColours.ground(fill), 4.0);
            }
            below(wrong, "an injector's network line", InjectorWindowText.network(true, "Main").tone().colour,
                    WindowColours.ground(PadWindowText.networkLook(true, true, colour).fill()), 4.0);
        }
        // Not linked looks the same in both windows: red words on the bare panel, in a red frame.
        WindowColours.Look none = PadWindowText.networkLook(false, false, 0);
        for (PadWindowText.Line line : List.of(LogicPadMenu.networkWords(null, text -> 30).name(),
                InjectorWindowText.network(false, ""))) {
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
        told(wrong, "a part of what a card takes along", MachineCardMenu.partLook(true), MachineCardMenu.partLook(false));
        for (PadAction action : PadAction.values()) {
            told(wrong, "the switch for " + action + " of a Filter's entry", FilterMenu.look(action, true), FilterMenu.look(action, false));
        }
        rowMarks(wrong);
        none(wrong);
        helper.succeed();
    }

    /** A row of a Filter has an arrow for each of In, Out and Push its entry counts for, and none for the others. */
    private static void rowMarks(List<String> wrong) {
        FilterContents.Entry entry = FilterContents.Entry.ofItem(new ItemStack(Items.IRON_INGOT));
        for (PadAction action : PadAction.values()) {
            if (FilterWindowText.rowArrow(0, entry.withDirections(true, true, true), action) == null
                    || FilterWindowText.rowArrow(0, entry.withDirections(false, false, false), action) != null) {
                wrong.add("the arrow for " + action + " in a Filter's row: on and off are told apart by nothing but a colour");
            }
        }
    }

    /** A row of a list is a key, and the one that is open is lit: the words and marks on it are read on both. */
    @GameTest(template = "empty")
    public static void everythingOnARowReadsWhileItsEntryIsOpen(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        FilterContents.Entry entry = FilterContents.Entry.ofItem(new ItemStack(Items.IRON_INGOT));
        for (boolean open : new boolean[] {false, true}) {
            int ground = WindowColours.ground(WindowColours.Look.picked(open).fill());
            for (PadWindowText.Line line : List.of(FilterWindowText.rowLabel(0, Component.literal("Iron")), FilterWindowText.rowMode(0, entry),
                    FilterWindowText.rowMode(0, entry.withBlacklist(true)), FilterWindowText.rowTerms(0, entry), FilterWindowText.tag(0, "c:ingots"))) {
                below(wrong, line.box().name() + " on a Filter's row, open " + open, line.tone().colour, ground, WindowColours.WORDS);
            }
            for (PadAction action : PadAction.values()) {
                below(wrong, "the arrow for " + action + " on a Filter's row, open " + open, FilterMenu.colour(action), ground, WindowColours.PICTURES);
            }
        }
        none(wrong);
        helper.succeed();
    }

    /** The network the block is on is lit in the picker: its name, its owner and what is on it are read there as on the other rows. */
    @GameTest(template = "empty")
    public static void everythingOnARowOfThePickerReads(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        LinkNetworkManager.Summary summary = new LinkNetworkManager.Summary(new UUID(0, 1), "Main", 0, 12, 1,
                new LinkNetworkManager.Access("Alex", Sharing.TEAM, false));
        for (boolean current : new boolean[] {false, true}) {
            int ground = WindowColours.ground(WindowColours.Look.picked(current).fill());
            List<PadWindowText.Line> lines = PickerWindowText.row(0, summary, text -> 6 * text.getString().length()).lines();
            helper.assertValueEqual(lines.size(), 3, "lines on a row of the picker");
            for (PadWindowText.Line line : lines) {
                below(wrong, line.box().name() + ", the block on that network " + current, line.tone().colour, ground, WindowColours.WORDS);
            }
        }
        none(wrong);
        helper.succeed();
    }

    /** What a pad does stands on its channel's dye in the overview, and how it stands beside that: both are read on all sixteen. */
    @GameTest(template = "empty")
    public static void everythingOnARowOfTheOverviewReads(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        for (int channel = 0; channel < 16; channel++) {
            int ground = NetworkOverviewMenu.linkGround(channel);
            for (PadAction action : PadAction.values()) {
                below(wrong, "the arrow for " + action + " on channel " + channel, NetworkOverviewMenu.arrowInk(channel, action), ground,
                        WindowColours.PICTURES);
            }
            below(wrong, "a kind's picture on channel " + channel, WindowColours.pictureInk(OverviewWindowText.channelColour(channel)), ground,
                    WindowColours.PICTURES);
        }
        for (PadWindowText.Tone tone : List.of(PadWindowText.Tone.GOOD, PadWindowText.Tone.ALERT, PadWindowText.Tone.QUIET, PadWindowText.Tone.SOFT)) {
            below(wrong, "how a pad stands, in " + tone, tone.colour, WindowColours.ROW, WindowColours.WORDS);
        }
        none(wrong);
        helper.succeed();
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
