package dev.symo.actualgenerators.menu;

import dev.symo.actualgenerators.logistics.PadAction;
import dev.symo.actualgenerators.logistics.SignalSource;
import dev.symo.actualgenerators.machine.TransferKind;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Predicate;

/**
 * The cards on a kind's tab of the pad's window, In, Push and Out: where each stands, and where everything on it stands.
 *
 * <p>A card is a head with its switch and, under it, its settings from the top down, one a row: what it is called at the
 * left, what sets it at the right. A kind has only the settings that mean something for it, so its rows close up, and its
 * cards are laid once a kind. A card that is off has a sentence where its settings were.
 */
public final class PadCards {
    private static final int TOP = 62;
    private static final int LEFT = 5;
    private static final int RIGHT = 150;
    private static final int WIDTH = 141;
    private static final int HEIGHT = 92;
    private static final int IN_HEIGHT = 61;
    private static final int PUSH_Y = 124;
    private static final int HEAD = 16;
    /** A row's keys are this high, and the next row's stand a pixel under them. */
    private static final int KEY = 14;
    private static final int ROW = KEY + 1;
    private static final int INSET = 5;
    private static final int STEPPER = 63;
    private static final int SPREAD = 63;
    private static final int REDSTONE = 74;
    /** From one line of a card's sentence to the next. */
    private static final int LINE = 10;

    /** One card: its glass, the head a click anywhere on switches, and on it the arrow with the word, what the card does right now and the switch. */
    public record Card(MachineLayout.Box box, MachineLayout.Box head, MachineLayout.Box word, MachineLayout.Box note, MachineLayout.Box toggle,
                       MachineLayout.Box sentence) {
        private static Card at(String name, int x, int y, int height, int head) {
            // The sentence starts seven under the head, but on Push's, which has room for one line.
            int says = height < 2 * HEAD ? 2 : 7;
            return new Card(new MachineLayout.Box(name + " card", x, y, WIDTH, height),
                    new MachineLayout.Box(name + " head", x, y, WIDTH, head),
                    new MachineLayout.Box(name + " word", x + 8, y + 4, 36, 8),
                    new MachineLayout.Box(name + " note", x + 45, y + 4, 63, 8),
                    new MachineLayout.Box(name + " switch", x + WIDTH - 28, y + 2, 24, 11),
                    new MachineLayout.Box(name + " sentence", x + 8, y + head + says, 129, height - head - says - 2));
        }

        /** One line of the sentence the card says while it is off. */
        MachineLayout.Box line(int index) {
            return PadCards.line(sentence, index);
        }
    }

    /** A number: what it is called, a minus, the value sunk in a box, a plus. A click on the name or the value types it. */
    public record Stepper(MachineLayout.Box caption, MachineLayout.Box captionText, MachineLayout.Box minus, MachineLayout.Box value,
                          MachineLayout.Box valueText, MachineLayout.Box plus) {
        private static Stepper at(String name, int x, int y) {
            int minus = x + WIDTH - INSET - STEPPER;
            int plus = x + WIDTH - INSET - KEY;
            return new Stepper(captionAt(name, x, y, minus), captionTextAt(name, x, y, minus),
                    new MachineLayout.Box(name + " minus", minus, y, KEY, KEY),
                    new MachineLayout.Box(name + " value", minus + KEY, y, plus - minus - KEY, KEY),
                    new MachineLayout.Box(name + " value text", minus + KEY + 1, y + 3, plus - minus - KEY - 2, 8),
                    new MachineLayout.Box(name + " plus", plus, y, KEY, KEY));
        }

        /** Both keys and the value between them. */
        public MachineLayout.Box whole() {
            return new MachineLayout.Box(value.name() + " and its keys", minus.x(), minus.y(), plus.x() + plus.width() - minus.x(), minus.height());
        }

        /** Where the number is typed: from its name to the end of its value, since a sum needs more than a value's width. */
        public MachineLayout.Box typing() {
            return new MachineLayout.Box(value.name(), caption.x(), value.y(), value.x() + value.width() - caption.x(), value.height());
        }
    }

    /** A setting that is a key with a picture and a word on it; without a name where the card has no room for one. */
    public record Choice(MachineLayout.@Nullable Box caption, MachineLayout.@Nullable Box captionText, MachineLayout.Box key, MachineLayout.Box text) {
        private static Choice at(String name, int x, int y, int width) {
            int key = x + WIDTH - INSET - width;
            return new Choice(captionAt(name, x, y, key), captionTextAt(name, x, y, key), new MachineLayout.Box(name, key, y, width, KEY), text(name, key, y, width));
        }

        private static Choice bare(String name, int x, int y, int width) {
            return new Choice(null, null, new MachineLayout.Box(name, x, y, width, KEY), text(name, x, y, width));
        }

        private static MachineLayout.Box text(String name, int x, int y, int width) {
            return new MachineLayout.Box(name + " text", x + 1, y + 3, width - 2, 8);
        }

        private void addTo(List<MachineLayout.Box> boxes) {
            if (caption != null) {
                boxes.add(caption);
            }
            boxes.add(key);
        }
    }

    private static MachineLayout.Box captionAt(String name, int x, int y, int end) {
        return new MachineLayout.Box(name + " caption", x + INSET, y, end - x - INSET, KEY);
    }

    private static MachineLayout.Box captionTextAt(String name, int x, int y, int end) {
        return new MachineLayout.Box(name + " caption text", x + INSET + 2, y + 4, end - x - INSET - 2, 8);
    }

    private static MachineLayout.Box line(MachineLayout.Box sentence, int index) {
        return PadWindowText.part(sentence, "line " + (index + 1), 0, index * LINE, sentence.width(), 8);
    }

    private static final PadCards[] OF = new PadCards[TransferKind.all().length];

    static {
        for (TransferKind kind : TransferKind.all()) {
            OF[kind.ordinal()] = new PadCards(kind);
        }
    }

    public static PadCards of(TransferKind kind) {
        return OF[kind.ordinal()];
    }

    private final Card[] cards = new Card[PadAction.values().length];
    private final Choice[] redstone = new Choice[PadAction.values().length];
    private final Choice[] spread = new Choice[PadAction.values().length];
    private final Choice[] sources = new Choice[SignalSource.values().length];
    private final Stepper[] numbers = new Stepper[LogicPadMenu.FIELD_COUNT];
    /** Under the one setting In has on the redstone tab, what it does with what the channel carries. */
    private final MachineLayout.@Nullable Box aside;

    private PadCards(TransferKind kind) {
        boolean level = kind == TransferKind.REDSTONE;
        // The redstone tab has no Push: In has its room.
        cards[PadAction.IN.ordinal()] = Card.at("in", LEFT, TOP, level ? HEIGHT : IN_HEIGHT, HEAD);
        cards[PadAction.OUT.ordinal()] = Card.at("out", RIGHT, TOP, HEIGHT, HEAD);
        int y = numbers(kind, LEFT, PadAction.IN, TOP + HEAD);
        redstone[PadAction.IN.ordinal()] = Choice.at("in redstone", LEFT, y, REDSTONE);
        aside = level ? new MachineLayout.Box("in aside", LEFT + 8, y + ROW + 7, 129, 18) : null;
        y = TOP + HEAD;
        if (level) {
            for (SignalSource source : SignalSource.values()) {
                sources[source.ordinal()] = Choice.bare("source " + source.name().toLowerCase(Locale.ROOT), RIGHT + INSET, y, WIDTH - 2 * INSET);
                y += ROW;
            }
        }
        y = numbers(kind, RIGHT, PadAction.OUT, y);
        if (!level) {
            spread[PadAction.OUT.ordinal()] = Choice.at("out spread", RIGHT, y, SPREAD);
            y += ROW;
            cards[PadAction.PUSH.ordinal()] = Card.at("push", LEFT, PUSH_Y, HEIGHT - IN_HEIGHT - 1, HEAD - 1);
            int row = PUSH_Y + HEAD - 1;
            spread[PadAction.PUSH.ordinal()] = Choice.bare("push spread", LEFT + INSET, row, SPREAD);
            redstone[PadAction.PUSH.ordinal()] = Choice.bare("push redstone", LEFT + INSET + SPREAD + 2, row, WIDTH - 2 * INSET - SPREAD - 2);
        }
        redstone[PadAction.OUT.ordinal()] = Choice.at("out redstone", RIGHT, y, REDSTONE);
    }

    /** Lays a card's numbers from {@code y} down and says where the next row is. */
    private int numbers(TransferKind kind, int x, PadAction action, int y) {
        for (int field : LogicPadMenu.fieldsOf(action)) {
            if (LogicPadMenu.fieldApplies(field, kind)) {
                numbers[field] = Stepper.at("field " + field, x, y);
                y += ROW;
            }
        }
        return y;
    }

    /** The card of an action, or null where the kind has none. */
    public @Nullable Card card(PadAction action) {
        return cards[action.ordinal()];
    }

    /** One of the numbers, or null where it means nothing for the kind. */
    public @Nullable Stepper number(int field) {
        return numbers[field];
    }

    /** The key that says, and cycles, the redstone mode an action listens to. */
    public @Nullable Choice redstone(PadAction action) {
        return redstone[action.ordinal()];
    }

    /** The key for how Out or Push spreads what it sends; null on In's card and on the redstone tab. */
    public @Nullable Choice spread(PadAction action) {
        return spread[action.ordinal()];
    }

    /** On the redstone tab: one thing Out can read. */
    public @Nullable Choice source(SignalSource source) {
        return sources[source.ordinal()];
    }

    /** The lines under In's one setting on the redstone tab; none elsewhere. */
    MachineLayout.@Nullable Box asideLine(int index) {
        return aside == null ? null : line(aside, index);
    }

    /** Everything on the cards that is not another's part, for the window's own list: of a card that is off its head and its sentence. */
    void addTo(List<MachineLayout.Box> boxes, Predicate<PadAction> on) {
        for (PadAction action : PadAction.values()) {
            Card card = cards[action.ordinal()];
            if (card == null) {
                continue;
            }
            boxes.add(card.head);
            if (!on.test(action)) {
                boxes.add(card.sentence);
                continue;
            }
            List<Choice> keys = new ArrayList<>();
            keys.add(redstone[action.ordinal()]);
            if (spread[action.ordinal()] != null) {
                keys.add(spread[action.ordinal()]);
            }
            if (action == PadAction.OUT) {
                for (Choice source : sources) {
                    if (source != null) {
                        keys.add(source);
                    }
                }
            }
            keys.forEach(key -> key.addTo(boxes));
            for (int field : LogicPadMenu.fieldsOf(action)) {
                Stepper number = numbers[field];
                if (number != null) {
                    boxes.addAll(List.of(number.caption, number.minus, number.value, number.plus));
                }
            }
            if (action == PadAction.IN && aside != null) {
                boxes.add(aside);
            }
        }
    }
}
