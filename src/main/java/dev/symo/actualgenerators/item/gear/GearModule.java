package dev.symo.actualgenerators.item.gear;

import dev.symo.actualgenerators.Numbers;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ArmorItem;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * What goes into a piece of the Arc Suit or into a tool.
 *
 * <p>A switch is a bit by the module's place among those of its item ({@link GearModules}), so a new one goes to the end.
 */
public enum GearModule {
    /** Sees in the dark. */
    SIGHT(Host.HELMET),
    /** Breathes under water. */
    BREATHER(Host.HELMET),
    /** Flies. */
    FLIGHT(Host.CHESTPLATE),
    /** Walks faster and steps up a whole block. */
    SERVO(Host.LEGGINGS),
    /** Takes the fall. */
    DAMPER(Host.BOOTS),

    /** Digs and shoots faster for more FE. */
    BOOSTER(Host.DRILL, Host.CUTTER, Host.CASTER),
    /** What drops goes to the player. */
    MAGNET(Host.DRILL, Host.CUTTER, Host.CASTER),
    /** Digs 5x5 and longer veins; the arc jumps on to more monsters, farther away. */
    WIDE_FIELD(Host.DRILL, Host.CASTER),
    /** What drops comes out smelted. */
    INDUCTION(Host.DRILL, Host.CUTTER),
    /** Plants the tree again. */
    SEEDER(Host.CUTTER),
    /** A blow jumps on to more monsters. */
    LIVE_EDGE(Host.CUTTER),
    /** One hard hit instead of the jumps. */
    FOCUS(Host.CASTER),
    /** What is hit stands still. */
    STUN(Host.CASTER);

    /** What a module goes into. */
    public enum Host {
        HELMET(ArmorItem.Type.HELMET), CHESTPLATE(ArmorItem.Type.CHESTPLATE), LEGGINGS(ArmorItem.Type.LEGGINGS), BOOTS(ArmorItem.Type.BOOTS),
        DRILL("tuning_drill"), CUTTER("arc_cutter"), CASTER("arc_caster");

        private final String item;
        private final @Nullable ArmorItem.Type piece;

        Host(ArmorItem.Type piece) {
            this.item = "arc_" + piece.getName();
            this.piece = piece;
        }

        Host(String item) {
            this.item = item;
            this.piece = null;
        }

        /** A piece of the suit has a slot for each of its modules; a tool has slots any of them goes into. */
        public boolean isTool() {
            return piece == null;
        }

        static Host of(ArmorItem.Type piece) {
            return Arrays.stream(values()).filter(host -> host.piece == piece).findFirst().orElseThrow();
        }
    }

    private static final Map<Host, List<GearModule>> BY_HOST = new EnumMap<>(Host.class);

    private final List<Host> hosts;

    GearModule(Host... hosts) {
        this.hosts = List.of(hosts);
    }

    /** Those that go into this one, in the order they are declared in. */
    static List<GearModule> of(Host host) {
        synchronized (BY_HOST) {
            return BY_HOST.computeIfAbsent(host, of -> Arrays.stream(values()).filter(module -> module.hosts.contains(of)).toList());
        }
    }

    /** The ones that go into the Arc Suit. */
    public static GearModule[] forTheSuit() {
        return Arrays.stream(values()).filter(module -> module.piece() != null).toArray(GearModule[]::new);
    }

    /** The one piece of the suit it goes into; nothing for a tool's. */
    public @Nullable ArmorItem.Type piece() {
        return hosts.getFirst().piece;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** The items it goes into, by name. */
    Component goesInto() {
        Component all = Component.translatable("item.actualgenerators." + hosts.getFirst().item);
        for (Host host : hosts.subList(1, hosts.size())) {
            all = all.copy().append(", ").append(Component.translatable("item.actualgenerators." + host.item));
        }
        return all;
    }

    /** What it does, in one line; a tool's with its numbers out of the config. */
    public Component tells() {
        return Component.translatable("gui.actualgenerators.gear.module." + id(), switch (this) {
            case BOOSTER -> new Object[] {trimmed(GearStats.boosterSpeed()), seconds(GearStats.boosterCasterTicks())};
            case WIDE_FIELD -> new Object[] {Numbers.grouped(GearStats.wideFieldWidth()), Numbers.grouped(GearStats.wideFieldVein()),
                    Numbers.grouped(GearStats.wideFieldJumps()), Numbers.grouped(GearStats.wideFieldJumpBlocks())};
            case LIVE_EDGE -> new Object[] {Numbers.grouped(GearStats.liveEdgeJumps()), Numbers.grouped(GearStats.liveEdgeBlocks()),
                    Numbers.trimmed(GearStats.liveEdgeKeeps() * 100, 1)};
            case FOCUS -> new Object[] {trimmed(GearStats.focusDamage())};
            case STUN -> new Object[] {seconds(GearStats.stunTicks())};
            default -> new Object[0];
        });
    }

    private static String trimmed(double value) {
        return Numbers.trimmed(value, 2);
    }

    static String seconds(int ticks) {
        return trimmed(ticks / 20.0);
    }

    /** What a tick of it at work costs, or nothing: a tool's modules and the Damper are paid by what they do. */
    @Nullable GearCost draws() {
        return switch (this) {
            case FLIGHT -> GearCost.FLIGHT;
            case SIGHT, BREATHER, SERVO -> GearCost.MODULE;
            default -> null;
        };
    }

    /** What it costs, for a tool's; null for the suit's, whose window says it for all of them together, and for what costs nothing. */
    public @Nullable Component price() {
        GearCost cost = paidBy();
        if (cost != null) {
            return Component.translatable("gui.actualgenerators.gear.module.costs." + id(),
                    Component.translatable("gui.actualgenerators.gear.price.share", Numbers.trimmed(GearCost.percent(cost.share()), 4)));
        }
        return switch (this) {
            case BOOSTER -> Component.translatable("gui.actualgenerators.gear.module.costs.booster", Numbers.grouped(GearStats.boosterCosts()));
            case WIDE_FIELD -> Component.translatable("gui.actualgenerators.gear.module.costs.wide_field", Numbers.grouped(GearStats.wideFieldCosts()));
            case FOCUS -> Component.translatable("gui.actualgenerators.gear.module.costs.focus", Numbers.grouped(GearStats.focusCosts()));
            default -> null;
        };
    }

    /** The same in the two short lines beside its slot: what it gives this tool, and what that costs where it costs anything. */
    public List<Component> inShort(Host host) {
        boolean caster = host == Host.CASTER;
        Component gives = switch (this) {
            case BOOSTER -> caster ? inShort(".caster", seconds(GearStats.boosterCasterTicks())) : inShort("", trimmed(GearStats.boosterSpeed()));
            case WIDE_FIELD -> caster ? inShort(".caster", Numbers.grouped(GearStats.wideFieldJumps()))
                    : inShort("", Numbers.grouped(GearStats.wideFieldWidth()), Numbers.grouped(GearStats.wideFieldVein()));
            case LIVE_EDGE -> inShort("", Numbers.grouped(GearStats.liveEdgeJumps()));
            case FOCUS -> inShort("", trimmed(GearStats.focusDamage()));
            case STUN -> inShort("", seconds(GearStats.stunTicks()));
            default -> inShort("");
        };
        int more = switch (this) {
            case BOOSTER -> GearStats.boosterCosts();
            case WIDE_FIELD -> caster ? GearStats.wideFieldCosts() : 0;
            case FOCUS -> GearStats.focusCosts();
            default -> 0;
        };
        GearCost each = paidBy();
        if (each != null) {
            return List.of(gives, Component.translatable("gui.actualgenerators.gear.module.each", Numbers.trimmed(GearCost.percent(each.share()), 4)));
        }
        return more == 0 ? List.of(gives) : List.of(gives, Component.translatable("gui.actualgenerators.gear.module.more", Numbers.grouped(more)));
    }

    private Component inShort(String of, Object... numbers) {
        return Component.translatable("gui.actualgenerators.gear.module." + id() + ".short" + of, numbers);
    }

    /** What each thing it does costs, for a tool's module that is paid by the piece; null for one that is not. */
    @Nullable GearCost paidBy() {
        return switch (this) {
            case MAGNET -> GearCost.PULL;
            case INDUCTION -> GearCost.SMELT;
            case SEEDER -> GearCost.SAPLING;
            case LIVE_EDGE -> GearCost.JUMP;
            case STUN -> GearCost.STUN;
            default -> null;
        };
    }
}
