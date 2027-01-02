package dev.symo.actualgenerators.menu;

import dev.symo.actualgenerators.Counted;
import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.item.PadArea;
import dev.symo.actualgenerators.logistics.PadRun;
import dev.symo.actualgenerators.logistics.PadSurvey;
import dev.symo.actualgenerators.machine.RelativeSide;
import dev.symo.actualgenerators.menu.PadWindowText.Align;
import dev.symo.actualgenerators.menu.PadWindowText.Line;
import dev.symo.actualgenerators.menu.PadWindowText.Tone;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

import java.util.ArrayList;
import java.util.List;

/**
 * Every line of the window a Config Card opens on its box, with the place it has: the screen draws them, and
 * a test holds each to its place in every language.
 */
public final class PadAreaWindowText {
    private static final String KEY = "gui.actualgenerators.pad_area.";
    /** Pads on somebody else's network, as a paste says it too. */
    public static final String FOREIGN = "item.actualgenerators.config_card.pad.refused";
    /** Places that are not the player's to build in, as a paste says it too. */
    public static final String REFUSED = KEY + "refused";

    /**
     * One thing a window has to say, and how it says it.
     *
     * @param shorter the same in fewer letters, for where the first does not fit
     */
    public record Fact(Component text, Tone tone, List<Component> shorter) {
        public Fact(Component text, Tone tone) {
            this(text, tone, List.of());
        }

        Component[] forms() {
            List<Component> forms = new ArrayList<>(shorter);
            forms.addFirst(text);
            return forms.toArray(Component[]::new);
        }
    }

    private PadAreaWindowText() {
    }

    private static MutableComponent tr(String key, Object... args) {
        return Component.translatable(KEY + key, args);
    }

    /** A line that counts something; {@code key} is {@link Counted#key}'s, for that many. */
    private static MutableComponent counted(String key, int count) {
        return Component.translatable(key, Numbers.sent(count));
    }

    // ------------------------------------------------------------------ the head

    public static Component titleOf(int width, int height, int depth) {
        return tr("title", Numbers.sides(width, height, depth));
    }

    public static Line title(PadAreaMenu.Head head) {
        return PadWindowText.line(PadAreaMenu.TITLE, Tone.TEXT, titleOf(head.width(), head.height(), head.depth()));
    }

    /** Whether the network line has a name to put its colour before. */
    public static boolean named(PadAreaMenu.Head head) {
        return !head.gone() && !head.network().isEmpty();
    }

    public static Line network(PadAreaMenu.Head head) {
        if (named(head)) {
            return new Line(PadAreaMenu.NETWORK, Align.LEFT, 11, Tone.MUTED, head.network(), List.of(name -> name));
        }
        return PadWindowText.line(PadAreaMenu.NETWORK, head.gone() ? Tone.BAD : Tone.MUTED,
                head.gone() ? tr("network.gone") : Component.translatable("gui.actualgenerators.link.unlinked"));
    }

    /** What the card's pad is called, where it has a name; every new one is called that too. */
    public static Line label(String label) {
        return new Line(PadAreaMenu.LABEL, Align.RIGHT, 0, Tone.MUTED, label, List.of(name -> tr("label.tip", name)));
    }

    // ------------------------------------------------------------------ the list and what it takes

    /** The name of a kind, cut where the row ends; the whole of it is in the row's tooltip. */
    public static Line kind(int row, PadAreaMenu.Kind kind) {
        return PadWindowText.cut(PadWindowText.part(PadAreaMenu.row(row), "name", 22, 6, 119, 8), Tone.PLAIN, kind.block().getName());
    }

    public static Line count(int row, PadAreaMenu.Kind kind) {
        return PadWindowText.aligned(PadWindowText.part(PadAreaMenu.row(row), "count", 143, 6, 38, 8), Align.RIGHT, 0, Tone.SOFT,
                Component.literal(PadWindowText.count(kind.count())), Component.literal(PadWindowText.compact(kind.count())));
    }

    public static Line sideLetter(RelativeSide side) {
        return WindowText.faceLetter(PadAreaMenu.CROSS, side, false);
    }

    // ------------------------------------------------------------------ the facts under it

    public static Line fact(int index, Fact fact) {
        return PadWindowText.line(PadAreaMenu.fact(index), fact.tone(), fact.forms());
    }

    /** What there is to say, the most telling first; the window shows as many as it has lines. */
    public static List<Fact> facts(PadAreaMenu.Head head, PadAreaMenu.State state) {
        List<Fact> facts = new ArrayList<>();
        state.run().ifPresent(tally -> facts.addAll(told(tally)));
        if (state.running()) {
            return facts;
        }
        PadSurvey.Result found = state.found();
        head.trouble().ifPresent(trouble -> facts.add(CostText.trouble(trouble)));
        if (head.gone()) {
            // Said on the network's own line; there is nothing to place.
            if (found.own() == 0 && facts.isEmpty()) {
                facts.add(new Fact(tr("nothing"), Tone.MUTED));
            }
        } else if (state.sides() == 0) {
            facts.add(new Fact(tr("side"), Tone.TEXT));
        } else if (found.fresh() > 0 || found.jobs() > found.payable()) {
            facts.add(found.payable() < found.jobs()
                    ? new Fact(tr("short", Numbers.sent(found.payable()), Numbers.sent(found.jobs())), Tone.BAD)
                    : new Fact(counted(Counted.key("gui.actualgenerators.pad_area.to_place", found.fresh()), found.fresh()), Tone.TEXT));
            facts.addAll(CostText.missing(found.costs(), found.endless()));
        } else if (found.standing() == 0) {
            facts.add(new Fact(tr("nothing"), Tone.MUTED));
        }
        if (found.later() > 0) {
            facts.add(new Fact(tr("later", Numbers.sent(found.later())), Tone.TEXT));
        }
        if (found.outOfReach() > 0) {
            facts.add(new Fact(counted(Counted.key("gui.actualgenerators.pad_area.out_of_reach", found.outOfReach()), found.outOfReach()), Tone.BAD));
        }
        if (found.standing() > 0) {
            facts.add(new Fact(counted(state.also() ? Counted.key("gui.actualgenerators.pad_area.also", found.standing())
                    : Counted.key("gui.actualgenerators.pad_area.standing", found.standing()), found.standing()), Tone.MUTED));
        }
        if (found.blocked() > 0) {
            facts.add(new Fact(tr("blocked", Numbers.sent(found.blocked())), Tone.MUTED));
        }
        if (found.unloaded() > 0) {
            facts.add(new Fact(counted(Counted.key("gui.actualgenerators.pad_area.unloaded", found.unloaded()), found.unloaded()), Tone.MUTED));
        }
        return facts.subList(0, Math.min(facts.size(), PadAreaMenu.FACTS));
    }

    /** How far a run is, or what it did: the window's lines, and strung together the action bar's. */
    public static List<Fact> told(PadRun.Tally tally) {
        List<Fact> facts = new ArrayList<>();
        boolean placing = tally.job() == PadRun.Job.PLACE;
        if (tally.end() == PadRun.End.RUNNING) {
            facts.add(new Fact(tr(placing ? "placing" : "taking_off", Numbers.sent(tally.through()), Numbers.sent(tally.of())), Tone.TEXT));
        } else {
            if (tally.done() > 0 || tally.setUp() == 0) {
                facts.add(new Fact(counted(placing ? Counted.key("gui.actualgenerators.pad_area.placed", tally.done())
                        : Counted.key("gui.actualgenerators.pad_area.taken_off", tally.done()), tally.done()), tally.done() > 0 ? Tone.GOOD : Tone.TEXT));
            }
            switch (tally.end()) {
                case SHORT -> facts.add(new Fact(tr("ended.short", tally.lacked().getHoverName()), Tone.BAD));
                case STOPPED -> facts.add(new Fact(tr("ended.stopped"), Tone.BAD));
                case LEFT -> facts.add(new Fact(tr("ended.left"), Tone.BAD));
                case DONE, RUNNING -> {
                }
            }
        }
        if (tally.setUp() > 0) {
            facts.add(new Fact(counted(Counted.key("gui.actualgenerators.pad_area.set_up", tally.setUp()), tally.setUp()), Tone.GOOD));
        }
        if (tally.refused() > 0) {
            facts.add(new Fact(Component.translatable(REFUSED, Numbers.sent(tally.refused())), Tone.BAD));
        }
        if (tally.foreign() > 0) {
            facts.add(new Fact(Component.translatable(FOREIGN, Numbers.sent(tally.foreign())), Tone.BAD));
        }
        if (tally.passed() > 0) {
            facts.add(new Fact(tr("passed", Numbers.sent(tally.passed())), Tone.MUTED));
        }
        return facts;
    }

    // ------------------------------------------------------------------ the buttons

    public static Line place() {
        return PadWindowText.onButton(PadAreaMenu.PLACE_BUTTON, Tone.LIGHT, tr("place"));
    }

    public static Line takeOff() {
        return PadWindowText.onButton(PadAreaMenu.TAKE_OFF_BUTTON, Tone.LIGHT, tr("take_off"));
    }

    public static Line stop() {
        return PadWindowText.onButton(PadAreaMenu.STOP_BUTTON, Tone.LIGHT, tr("stop"));
    }

    // ------------------------------------------------------------------ what hovering says

    public static Component placeTip(PadSurvey.Result found) {
        return counted(Counted.key("gui.actualgenerators.pad_area.place.tip", found.payable()), found.payable());
    }

    public static Component takeOffTip(PadSurvey.Result found) {
        int pads = Math.min(found.own(), found.most());
        return counted(Counted.key("gui.actualgenerators.pad_area.take_off.tip", pads), pads);
    }

    public static Component alsoTitle() {
        return tr("also.title");
    }

    public static Component alsoName(boolean also) {
        return tr(also ? "also.on" : "also.off");
    }

    public static Component labelTip(String label) {
        return tr("label.tip", label);
    }

    public static Component sideTip(boolean lit) {
        return tr(lit ? "side.on" : "side.off");
    }

    // ------------------------------------------------------------------ over the hotbar, before the window

    /** How big the box is from its first corner to the block that is aimed at, or that it is too big. */
    public static Component aimedAt(PadArea area, BlockPos to) {
        BoundingBox box = area.boxTo(to);
        long blocks = area.blocksTo(to);
        return blocks > PadArea.mostBlocks()
                ? Component.translatable("item.actualgenerators.config_card.corner.too_big", Numbers.sent(blocks), Numbers.sent(PadArea.mostBlocks()))
                        .withStyle(ChatFormatting.RED)
                : Component.translatable(Counted.key("item.actualgenerators.config_card.corner.aim", blocks),
                        Numbers.sides(box.getXSpan(), box.getYSpan(), box.getZSpan()), Numbers.sent(blocks));
    }
}
