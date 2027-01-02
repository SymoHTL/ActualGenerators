package dev.symo.actualgenerators.item.gear;

import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.item.Fits;
import dev.symo.actualgenerators.item.FluxCouplerItem;
import dev.symo.actualgenerators.registry.ModItems;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.registries.DeferredItem;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;

/**
 * What goes into a piece of the Arc Suit or into a tool.
 *
 * <p>What it goes into is said here and nowhere else: the slots, the tooltips and the windows all ask {@link Gear#modules()}.
 * A switch is a bit by the module's place among those of its item ({@link GearModules}), so a new one goes to the end, and
 * one that is taken out of an item keeps its place there ({@link #wentInto}).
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
    /** What drops comes out smelted. Trees are left out. */
    INDUCTION(Host.DRILL),
    /** Plants the tree again. */
    SEEDER(Host.CUTTER),
    /**
     * The arc jumps on to more monsters and hits harder. Until 2026-12-29 it went into the cutter,
     * and it is in the caster since.
     */
    LIVE_EDGE(Host.CASTER),
    /** One hard hit instead of the jumps. */
    FOCUS(Host.CASTER),
    /** What is hit stands still. */
    STUN(Host.CASTER),
    /** Charges the tool in a hand out of its player's Energy Injectors, and the crystal in a Flux Coupler, which is no {@link Gear} ({@link FluxCouplerItem#takes(GearModule)}). */
    UPLINK(Host.DRILL, Host.CUTTER, Host.CASTER),

    /** Eats out of the inventory ({@link Feeder}). */
    FEEDER(Host.HELMET),
    /** Keeps bad effects off, and takes off those that are there ({@link Purifier}). */
    PURIFIER(Host.HELMET),
    /** Saves from death ({@link Undying}). Its name is from when it was a shield of yellow hearts, and what a world saves goes by it. */
    SHIELD(Host.CHESTPLATE),
    /** Blocks and mobs farther away are in reach ({@link LongReach}). */
    LONG_REACH(Host.CHESTPLATE),
    /** Nothing slows a step, a stroke or the digging ({@link Fins}). */
    FINS(Host.LEGGINGS),
    /** Takes the fire ({@link HeatGuard}). */
    HEAT_GUARD(Host.LEGGINGS),
    /** Jumps higher ({@link Spring}). */
    SPRING(Host.BOOTS),
    /** Steps nobody hears ({@link SoftSoles}). */
    SOFT_SOLES(Host.BOOTS);

    /** What a module goes into. */
    public enum Host {
        HELMET(ArmorItem.Type.HELMET), CHESTPLATE(ArmorItem.Type.CHESTPLATE), LEGGINGS(ArmorItem.Type.LEGGINGS), BOOTS(ArmorItem.Type.BOOTS),
        DRILL(null), CUTTER(null), CASTER(null);

        private final @Nullable ArmorItem.Type piece;

        Host(@Nullable ArmorItem.Type piece) {
            this.piece = piece;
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
    private static final Map<Host, List<GearModule>> SWITCHES = new EnumMap<>(Host.class);
    /**
     * What an item took only after ones that stand behind it above, in the order it took them: their switches come after all the
     * others, so that nobody's moves. Whatever else goes into that item from now on is one more here.
     */
    private static final Map<Host, List<GearModule>> CAME_LATE = Map.of(Host.CASTER, List.of(LIVE_EDGE));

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

    /** Whether it went into this one in an earlier version, where one may still lie in a slot. */
    private boolean wentInto(Host host) {
        return (this == INDUCTION || this == LIVE_EDGE) && host == Host.CUTTER;
    }

    /** The place of its switch among those of this item, which is what an item saves: one that went into it once keeps its place. */
    int placeOfSwitch(Host host) {
        return switchesOf(host).indexOf(this);
    }

    /** Every module with a switch in this item, each at its place ({@code FrozenIdTests} keeps them there): in the order they are declared in, and after them what came late. */
    public static List<GearModule> switchesOf(Host host) {
        synchronized (SWITCHES) {
            return SWITCHES.computeIfAbsent(host, of -> Arrays.stream(values()).filter(module -> module.hosts.contains(of) || module.wentInto(of))
                    .sorted(Comparator.comparingInt(module -> CAME_LATE.getOrDefault(of, List.of()).indexOf(module))).toList());
        }
    }

    /** The items it goes into. */
    public List<Item> into() {
        Stream<Item> gear = ModItems.gear().stream().<Item>map(DeferredItem::get).filter(item -> ((Gear) item).modules().contains(this));
        return (FluxCouplerItem.takes(this) ? Stream.concat(gear, Stream.of(ModItems.FLUX_COUPLER.get())) : gear).toList();
    }

    /** What it does: one line where that is the same in all it goes into, else a line for each with its name before it. */
    public List<Component> says() {
        Map<Component, List<Item>> does = new LinkedHashMap<>();
        into().forEach(item -> does.computeIfAbsent(item instanceof Gear gear ? tells(gear.host()) : tellsOfTheCoupler(), of -> new ArrayList<>()).add(item));
        return does.size() == 1 ? List.copyOf(does.keySet()) : does.entrySet().stream()
                .<Component>map(line -> Component.translatable("gui.actualgenerators.gear.module.in", Fits.names(line.getValue()), line.getKey())).toList();
    }

    /** What it does in a Flux Coupler. */
    public Component tellsOfTheCoupler() {
        return Component.translatable("gui.actualgenerators.gear.module." + id() + ".coupler");
    }

    /** What it does in this one, in one line; a tool's with its numbers out of the config. */
    public Component tells(Host host) {
        boolean caster = host == Host.CASTER;
        boolean another = caster && (this == BOOSTER || this == WIDE_FIELD);
        return Component.translatable("gui.actualgenerators.gear.module." + id() + (another ? ".caster" : ""), switch (this) {
            case BOOSTER -> new Object[] {caster ? seconds(GearStats.boosterCasterTicks()) : trimmed(GearStats.boosterSpeed())};
            case WIDE_FIELD -> caster ? new Object[] {Numbers.grouped(GearStats.wideFieldJumps()), Numbers.grouped(GearStats.wideFieldJumpBlocks())}
                    : new Object[] {Numbers.grouped(GearStats.wideFieldWidth()), Numbers.grouped(GearStats.wideFieldVein())};
            case FOCUS -> new Object[] {trimmed(GearStats.focusDamage())};
            case LIVE_EDGE -> new Object[] {Numbers.grouped(GearStats.liveEdgeTargets()), trimmed(GearStats.liveEdgeDamage())};
            case STUN -> new Object[] {seconds(GearStats.stunTicks())};
            case SHIELD -> new Object[] {trimmed(GearStats.undyingHealth() / 2.0), seconds(GearStats.undyingRestTicks())};
            case LONG_REACH -> new Object[] {Numbers.grouped(GearStats.longReachBlocks())};
            case SPRING -> new Object[] {Numbers.grouped(GearStats.springBlocks())};
            default -> new Object[0];
        });
    }

    private static String trimmed(double value) {
        return Numbers.trimmed(value, 2);
    }

    static String seconds(int ticks) {
        return trimmed(ticks / 20.0);
    }

    /** What a tick of it at work costs, or nothing: a tool's modules and most of the suit's are paid by what they do ({@link #paidBy}). */
    @Nullable GearCost draws() {
        return switch (this) {
            case FLIGHT -> GearCost.FLIGHT;
            case SIGHT, BREATHER, SERVO, FINS -> GearCost.MODULE;
            default -> null;
        };
    }

    /** What it costs in this one: nothing for what a drill gets out of a Wide Field, since that costs a shot more. */
    public @Nullable Component price(Host host) {
        return this == WIDE_FIELD && host != Host.CASTER ? null : price();
    }

    /** What it costs; null for the suit's that are paid by the tick, whose window says it for all of them together, and for what costs nothing. */
    public @Nullable Component price() {
        GearCost cost = paidBy();
        if (cost != null) {
            return Component.translatable("gui.actualgenerators.gear.module.costs." + id(),
                    Component.translatable("gui.actualgenerators.gear.price.share", Numbers.trimmed(GearCost.percent(cost.share()), 4)));
        }
        return switch (this) {
            case BOOSTER -> Component.translatable("gui.actualgenerators.gear.module.costs.booster", Numbers.grouped(GearStats.boosterCosts()));
            case WIDE_FIELD -> Component.translatable("gui.actualgenerators.gear.module.costs.wide_field", Numbers.grouped(GearStats.wideFieldCosts()));
            case LIVE_EDGE -> Component.translatable("gui.actualgenerators.gear.module.costs.live_edge", Numbers.grouped(GearStats.liveEdgeCosts()));
            case FOCUS -> Component.translatable("gui.actualgenerators.gear.module.costs.focus", Numbers.grouped(GearStats.focusCosts()));
            default -> null;
        };
    }

    /** The same with what it comes to on the crystal in this chestplate; null for a module that is not paid by the piece. */
    public @Nullable Component priceFrom(ItemStack chest) {
        GearCost cost = paidBy();
        return cost == null ? null : Component.translatable("gui.actualgenerators.gear.module.costs." + id(), GearPower.saysPrice(chest, cost));
    }

    /** The same in the two short lines beside its slot: what it gives this one, and what that costs where it costs anything. A row of the suit's window has room for the first. */
    public List<Component> inShort(Host host) {
        boolean caster = host == Host.CASTER;
        Component gives = switch (this) {
            case BOOSTER -> caster ? inShort(".caster", seconds(GearStats.boosterCasterTicks())) : inShort("", trimmed(GearStats.boosterSpeed()));
            case WIDE_FIELD -> caster ? inShort(".caster", Numbers.grouped(GearStats.wideFieldJumps()))
                    : inShort("", Numbers.grouped(GearStats.wideFieldWidth()), Numbers.grouped(GearStats.wideFieldVein()));
            case FOCUS -> inShort("", trimmed(GearStats.focusDamage()));
            case LIVE_EDGE -> inShort("", Numbers.grouped(GearStats.liveEdgeTargets()));
            case STUN -> inShort("", seconds(GearStats.stunTicks()));
            case LONG_REACH -> inShort("", Numbers.grouped(GearStats.longReachBlocks()));
            default -> inShort("");
        };
        int more = switch (this) {
            case BOOSTER -> GearStats.boosterCosts();
            case WIDE_FIELD -> caster ? GearStats.wideFieldCosts() : 0;
            case LIVE_EDGE -> GearStats.liveEdgeCosts();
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

    /** What each thing it does costs, for a module that is paid by the piece; null for one that is not. */
    @Nullable GearCost paidBy() {
        return switch (this) {
            case MAGNET -> GearCost.PULL;
            case INDUCTION -> GearCost.SMELT;
            case SEEDER -> GearCost.SAPLING;
            case STUN -> GearCost.STUN;
            case DAMPER -> GearCost.FALL;
            case FEEDER -> GearCost.FEED;
            case PURIFIER -> GearCost.CURE;
            case SHIELD -> GearCost.UNDYING;
            case LONG_REACH -> GearCost.REACH;
            case HEAT_GUARD -> GearCost.HEAT;
            case SPRING -> GearCost.LEAP;
            case SOFT_SOLES -> GearCost.HUSH;
            default -> null;
        };
    }
}
