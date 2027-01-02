package dev.symo.actualgenerators.menu;

import dev.symo.actualgenerators.Counted;
import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.item.FilterItem;
import dev.symo.actualgenerators.logistics.CardLink;
import dev.symo.actualgenerators.logistics.LinkedSystems;
import dev.symo.actualgenerators.logistics.PadSurvey;
import dev.symo.actualgenerators.menu.PadAreaWindowText.Fact;
import dev.symo.actualgenerators.menu.PadWindowText.Line;
import dev.symo.actualgenerators.menu.PadWindowText.Tone;
import dev.symo.actualgenerators.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * What a press of a Config Card takes, one thing a tile: its picture, how many are needed, and under that how many there are,
 * with the player and behind a plus in the storage system. Red where that is not enough. The same words in the window over the
 * pads of a box and in the one over machines.
 */
public final class CostText {
    private static final String KEY = "gui.actualgenerators.card.cost.";
    public static final int TILE_HEIGHT = 22;

    private CostText() {
    }

    public static MachineLayout.Box picture(MachineLayout.Box tile) {
        return PadWindowText.part(tile, "picture", 3, 3, 16, 16);
    }

    private static MachineLayout.Box words(MachineLayout.Box tile, String name, int y) {
        return PadWindowText.part(tile, name, 23, y, tile.width() - 24, 8);
    }

    private static Tone tone(PadSurvey.Cost cost, boolean endless) {
        return endless ? Tone.MUTED : cost.enough() ? Tone.GOOD : Tone.BAD;
    }

    /** Both lines of a tile. */
    public static List<Line> of(MachineLayout.Box tile, PadSurvey.Cost cost, boolean endless) {
        String carried = PadWindowText.compact(cost.carried());
        String stored = PadWindowText.compact(cost.stored());
        Line needs = PadWindowText.line(words(tile, "needed", 3), tone(cost, endless),
                Component.translatable(KEY + "needs", PadWindowText.compact(cost.needed())), Component.literal(PadWindowText.compact(cost.needed())));
        MachineLayout.Box under = words(tile, "there", 12);
        return List.of(needs, endless ? PadWindowText.line(under, Tone.MUTED, Component.translatable(KEY + "free"))
                : cost.stored() > 0 ? PadWindowText.line(under, tone(cost, false), Component.translatable(KEY + "with_stored", carried, stored),
                        Component.literal(carried + " + " + stored))
                : PadWindowText.line(under, tone(cost, false), Component.translatable(KEY + "with_you", carried)));
    }

    // ------------------------------------------------------------------ what is missing

    /** What there is not enough of, in red: pads and Filters by their names in one line, the upgrades together behind them. */
    public static List<Fact> missing(List<PadSurvey.Cost> costs, boolean endless) {
        long pads = 0;
        long filters = 0;
        long upgrades = 0;
        for (PadSurvey.Cost cost : costs) {
            long lacks = endless ? 0 : Math.max(0, cost.needed() - cost.carried() - cost.stored());
            if (cost.item().is(ModItems.LOGIC_PAD.get())) {
                pads += lacks;
            } else if (cost.item().getItem() instanceof FilterItem) {
                filters += lacks;
            } else {
                upgrades += lacks;
            }
        }
        List<Fact> facts = new ArrayList<>();
        if (pads > 0 && filters > 0) {
            facts.add(new Fact(missing(both(named(Counted.key("gui.actualgenerators.card.missing.pads", pads), pads),
                    named(Counted.key("gui.actualgenerators.card.missing.filters", filters), filters))), Tone.BAD,
                    List.of(missing(both(named(Counted.key("gui.actualgenerators.card.missing.pads.short", pads), pads),
                            named(Counted.key("gui.actualgenerators.card.missing.filters", filters), filters))))));
            filters = 0;
        } else if (pads > 0) {
            facts.add(new Fact(missing(named(Counted.key("gui.actualgenerators.card.missing.pads", pads), pads)), Tone.BAD));
        }
        if (upgrades > 0) {
            Component all = named(Counted.key("gui.actualgenerators.card.missing.upgrades", upgrades), upgrades);
            Component some = named(Counted.key("gui.actualgenerators.card.missing.filters", filters), filters);
            facts.add(filters == 0 ? new Fact(missing(all), Tone.BAD) : new Fact(missing(both(some, all)), Tone.BAD,
                    List.of(missing(Component.translatable("gui.actualgenerators.card.missing.both.short",
                            brief(Counted.key("gui.actualgenerators.card.missing.filters", filters), filters),
                            brief(Counted.key("gui.actualgenerators.card.missing.upgrades", upgrades), upgrades))))));
        } else if (filters > 0) {
            facts.add(new Fact(missing(named(Counted.key("gui.actualgenerators.card.missing.filters", filters), filters)), Tone.BAD));
        }
        return facts;
    }

    private static Component missing(Component what) {
        return Component.translatable("gui.actualgenerators.card.missing", what);
    }

    /** The same with a number of five digits written short, where the line has no room for two of them. */
    private static Component brief(String key, long count) {
        return Component.translatable(key, PadWindowText.compact(count));
    }

    private static Component both(Component one, Component other) {
        return Component.translatable("gui.actualgenerators.card.missing.both", one, other);
    }

    private static Component named(String key, long count) {
        return Component.translatable(key, Numbers.sent(count));
    }

    // ------------------------------------------------------------------ the storage system a card is linked to

    private static Component nameOf(String system) {
        return Component.translatable("gui.actualgenerators.card.system." + system);
    }

    /** Why the system on the card pays nothing. */
    public static Fact trouble(LinkedSystems.Trouble trouble) {
        return new Fact(Component.translatable("gui.actualgenerators.card.link." + trouble.why().name().toLowerCase(Locale.ROOT), nameOf(trouble.system())), Tone.BAD);
    }

    public static Component linked(CardLink link) {
        return Component.translatable("item.actualgenerators.config_card.linked", nameOf(link.system()));
    }

    public static Component linkedAt(CardLink link) {
        BlockPos at = link.at().pos();
        return Component.translatable("item.actualgenerators.config_card.tooltip.linked", nameOf(link.system()), Numbers.place(at.getX(), at.getY(), at.getZ()));
    }

    /** How many there are, and where, in whole numbers. */
    public static Component tip(PadSurvey.Cost cost, boolean endless) {
        if (endless) {
            return Component.translatable("gui.actualgenerators.pad_area.cost.endless");
        }
        return cost.stored() > 0
                ? Component.translatable("gui.actualgenerators.pad_area.cost.stored", Numbers.sent(cost.carried()), Numbers.sent(cost.stored()))
                : Component.translatable("gui.actualgenerators.pad_area.cost.carried", Numbers.sent(cost.carried()));
    }
}
