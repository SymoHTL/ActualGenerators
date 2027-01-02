package dev.symo.actualgenerators.menu;

import dev.symo.actualgenerators.Counted;
import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.logistics.MachineRun;
import dev.symo.actualgenerators.logistics.MachineSurvey;
import dev.symo.actualgenerators.logistics.PadRun;
import dev.symo.actualgenerators.machine.CardPart;
import dev.symo.actualgenerators.machine.MachineConfigSnapshot;
import dev.symo.actualgenerators.menu.PadAreaWindowText.Fact;
import dev.symo.actualgenerators.menu.PadWindowText.Align;
import dev.symo.actualgenerators.menu.PadWindowText.Line;
import dev.symo.actualgenerators.menu.PadWindowText.Tone;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.level.block.Block;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Every line of the window a Config Card opens on a machine, with the place it has, and what the card says over the hotbar of
 * a copy and of a run. A test holds each to its place in every language.
 */
public final class MachineCardWindowText {
    private static final String KEY = "gui.actualgenerators.machine_card.";
    /** The parts of a card that are set in the machine's window, and not put into it or found out. */
    private static final Set<CardPart> SETTINGS = Set.of(CardPart.SIDES, CardPart.REDSTONE, CardPart.WORK);

    private MachineCardWindowText() {
    }

    private static MutableComponent tr(String key, Object... args) {
        return Component.translatable(KEY + key, args);
    }

    /** A line that counts something; {@code key} is {@link Counted#key}'s, for that many. */
    private static MutableComponent counted(String key, int count) {
        return Component.translatable(key, Numbers.sent(count));
    }

    // ------------------------------------------------------------------ the head

    public static Line title(Block target) {
        return PadWindowText.cut(MachineCardMenu.TITLE, Tone.TEXT, target.getName());
    }

    public static Line takes() {
        return PadWindowText.line(MachineCardMenu.TAKES, Tone.TEXT, tr("takes"));
    }

    /** The other machine the card was copied from; the whole of it is in the tooltip. */
    public static Line from(Block from) {
        return PadWindowText.aligned(MachineCardMenu.FROM, Align.RIGHT, 0, Tone.MUTED, tr("from", from.getName()), tr("from.short", from.getName()));
    }

    public static Component fromTip(Block from, Block target) {
        return tr("from.tip", from.getName(), target.getName());
    }

    public static Component partName(CardPart part) {
        return tr("part." + part.getSerializedName());
    }

    public static Component partSays(boolean lit) {
        return tr(lit ? "part.on" : "part.off");
    }

    // ------------------------------------------------------------------ the buttons

    public static Line thisOne() {
        return PadWindowText.onButton(MachineCardMenu.THIS_BUTTON, Tone.LIGHT, tr("this_one"));
    }

    public static Line touching(int machines) {
        return PadWindowText.onButton(MachineCardMenu.TOUCHING_BUTTON, Tone.LIGHT, tr("touching", Numbers.sent(machines)));
    }

    public static Line setUp(int machines) {
        return PadWindowText.onButton(MachineCardMenu.SET_UP_BUTTON, Tone.LIGHT, tr("set_up", Numbers.sent(machines)));
    }

    public static Line cancel() {
        return PadWindowText.onButton(MachineCardMenu.CANCEL_BUTTON, Tone.LIGHT, tr("cancel"));
    }

    // ------------------------------------------------------------------ what it takes, and what there is to say

    public static Line noCosts() {
        return PadWindowText.aligned(MachineCardMenu.NO_COSTS, Align.CENTRE, 0, Tone.MUTED, tr("no_costs"));
    }

    public static Line comesBack() {
        return PadWindowText.line(MachineCardMenu.BACK, Tone.TEXT, tr("back"));
    }

    public static Line back(int index, MachineSurvey.Back back) {
        return PadWindowText.line(PadWindowText.part(MachineCardMenu.back(index), "count", 17, 4, 27, 8), Tone.TEXT,
                Component.literal(PadWindowText.compact(back.count())));
    }

    /** Where that comes from, over the list in the tooltip. */
    public static Component backFrom() {
        return tr("back.from");
    }

    /** One thing that comes back, by its name, as the tooltip lists them. */
    public static Component backTip(MachineSurvey.Back back) {
        return tr("back.tip", Numbers.sent(back.count()), back.item().getHoverName());
    }

    public static Line fact(int index, Fact fact) {
        return PadWindowText.line(MachineCardMenu.fact(index), fact.tone(), fact.forms());
    }

    /** What there is to say, the most telling first; the window shows as many as it has lines. */
    public static List<Fact> facts(MachineCardMenu.Head head, MachineCardMenu.State state) {
        List<Fact> facts = new ArrayList<>();
        if (head.parts().isEmpty()) {
            facts.add(new Fact(tr("nothing"), Tone.BAD));
        } else if (state.lit() == 0) {
            facts.add(new Fact(tr("none_lit"), Tone.BAD));
        }
        if (state.lit(CardPart.NETWORK) && head.network() != MachineCardMenu.CardNetwork.FINE) {
            facts.add(new Fact(head.network() == MachineCardMenu.CardNetwork.GONE ? Component.translatable("gui.actualgenerators.pad_area.network.gone")
                    : tr("network.not_yours"), Tone.BAD));
        }
        head.trouble().ifPresent(trouble -> facts.add(CostText.trouble(trouble)));
        if (state.found().wanting() > 0) {
            facts.add(new Fact(wanting(state.found().wanting()), Tone.BAD));
            facts.addAll(CostText.missing(state.found().costs(), state.found().endless()));
        }
        if (state.all()) {
            facts.addAll(leftOut(head.refused(), head.foreign()));
            if (head.more()) {
                facts.add(new Fact(Component.translatable("item.actualgenerators.config_card.pad.more",
                        Numbers.sent(head.machines().size() + head.others().size())), Tone.TEXT));
            }
        }
        if (!head.left().isEmpty()) {
            facts.add(new Fact(tr("stays", ComponentUtils.formatList(head.left(), ComponentUtils.DEFAULT_NO_STYLE_SEPARATOR, key -> tr("stays." + key))),
                    Tone.MUTED));
        }
        return facts.subList(0, Math.min(facts.size(), MachineCardMenu.FACTS));
    }

    private static Component wanting(int machines) {
        return counted(Counted.key("gui.actualgenerators.machine_card.wanting", machines), machines);
    }

    /** Those that are not the player's to set. */
    private static List<Fact> leftOut(int refused, int foreign) {
        List<Fact> facts = new ArrayList<>();
        if (refused > 0) {
            facts.add(new Fact(Component.translatable(PadAreaWindowText.REFUSED, Numbers.sent(refused)), Tone.BAD));
        }
        if (foreign > 0) {
            facts.add(new Fact(Component.translatable(PadAreaWindowText.FOREIGN, Numbers.sent(foreign)), Tone.BAD));
        }
        return facts;
    }

    // ------------------------------------------------------------------ over the hotbar

    /** A machine that is not the player's to set. */
    public static Component notHere() {
        return tr("not_here").withStyle(ChatFormatting.RED);
    }

    /** What a copy took along, by name: what it did not find there it does not say. */
    public static Component copied(MachineConfigSnapshot card, Set<CardPart> parts) {
        List<Component> things = new ArrayList<>();
        // All that a machine can be set to, said at once: with each by its name the line leaves a narrow screen.
        boolean allSettings = parts.containsAll(SETTINGS);
        if (allSettings) {
            things.add(tr("copied.settings"));
        }
        for (CardPart part : parts) {
            if (allSettings && SETTINGS.contains(part)) {
                continue;
            }
            things.add(switch (part) {
                case LEARNED -> counted(card.knowsBlocks() ? Counted.key("gui.actualgenerators.machine_card.copied.blocks", card.findings())
                        : Counted.key("gui.actualgenerators.machine_card.copied.recipes", card.findings()), card.findings());
                case UPGRADES -> counted(Counted.key("gui.actualgenerators.machine_card.copied.upgrades", card.upgrades()), card.upgrades());
                default -> tr("copied." + part.getSerializedName());
            });
        }
        return things.isEmpty() ? tr("copied.nothing") : tr("copied", ComponentUtils.formatList(things, ComponentUtils.DEFAULT_NO_STYLE_SEPARATOR, thing -> thing));
    }

    /** What a run did, the most telling first. */
    public static List<Component> told(MachineRun.Tally tally) {
        List<Fact> facts = new ArrayList<>();
        if (tally.done() > 0 || tally.refused() + tally.foreign() + tally.passed() == 0) {
            facts.add(new Fact(counted(Counted.key("gui.actualgenerators.machine_card.done", tally.done()), tally.done()), Tone.GOOD));
        }
        if (tally.end() == PadRun.End.LEFT) {
            facts.add(new Fact(Component.translatable("gui.actualgenerators.pad_area.ended.left"), Tone.BAD));
        }
        if (tally.wanting() > 0) {
            facts.add(new Fact(wanting(tally.wanting()), Tone.BAD));
        }
        facts.addAll(leftOut(tally.refused(), tally.foreign()));
        if (tally.passed() > 0) {
            facts.add(new Fact(counted(Counted.key("gui.actualgenerators.machine_card.passed", tally.passed()), tally.passed()), Tone.MUTED));
        }
        return facts.stream().map(Fact::text).toList();
    }
}
