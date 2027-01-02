package dev.symo.actualgenerators.machine;

import dev.symo.actualgenerators.Numbers;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/**
 * Why a machine is not working, one fact a value: what its window, its tooltips and Jade say in
 * place of "Idle". Each names the real cause: a Crude Blast Furnace with coal, dust and blend in
 * it once said only "No fire". Every block with a status line takes its reasons from here.
 *
 * <p>A machine names its reason where its tick gives up ({@code MachineBlockEntity.stop}), so the
 * reason costs nothing a tick: it is worked out on the way to sleep, by the code that already
 * knows it. Never saved: the first tick after a load says it again. The line a value reads as is
 * {@code gui.actualgenerators.halt.<name in lower case>}.
 */
public enum Halt {
    /** Working, or a store with nothing to say (a hatch, an injector, a bank). */
    NONE,
    /** Its redstone mode holds it. */
    REDSTONE,
    /** A controller whose box does not stand. */
    NOT_FORMED,
    /** Nothing in it, or in its input hatches, to work on. */
    NO_INPUT,
    /** Something is in it and no recipe of this machine takes it. */
    NO_RECIPE,
    /** A recipe takes what is in it, and there is not enough of it for one operation. */
    TOO_LITTLE,
    /** What it makes has nowhere to go: its output slot, hatch or tank is full. */
    NO_ROOM,
    /** A consumer whose buffer does not hold the next step's price. */
    NO_POWER,
    /** A generator whose buffer is full. */
    BUFFER_FULL,
    /** A burner with nothing to burn. */
    NO_FUEL,
    NO_ITEM_INPUT_HATCH,
    NO_ITEM_OUTPUT_HATCH,
    NO_FLUID_INPUT_HATCH,
    NO_FLUID_OUTPUT_HATCH,
    NO_ENERGY_HATCH,
    /** A furnace with no coil, or none that heats. */
    NO_HEAT,
    /** A recipe is there and wants more heat than the coils give. */
    TOO_COLD,
    /** A generator the world pays, where the world has nothing for it: each says what. */
    NO_SPAWNER,
    NO_LIGHT,
    NO_WATER,
    NO_POCKET,
    POCKET_SPENT,
    NO_SKY,
    NO_IMPACT,
    NO_CRYSTAL,
    /** A Drilling Rig over a dimension with no ore in the drilling recipes. */
    NO_ORE,
    /** A Drilling Rig whose input hatches hold none of what the drill is washed with. */
    NO_MUD,
    /** What is in the collider wants a faster particle than its ring can give; the number is that beam's, in TeV. */
    RING_TOO_SMALL,
    /** A machine that works an area is still going through it, a slice a tick. */
    LOOKING,
    /** Everything it could work on in its area is in a claim its placer may not touch. */
    CLAIMED,
    /** A Block Shifter with nothing in its area it can break. */
    NOTHING_TO_BREAK,
    /** A Block Shifter with no free spot in its area for the block it would place next. */
    NO_FREE_SPOT,
    /** A Pump with no source of a fluid in its area. */
    NO_SOURCE,
    /** A Pump set to leave the pool as it is, over a pool that would run dry. */
    NOT_ENDLESS,
    /** A Harvester with nothing ripe in its area. */
    NOTHING_RIPE,
    /** An Arc Pylon with nothing in its area it may strike. */
    NO_TARGET,
    /** What it makes is kept in by the Filter in every output hatch there is for it. */
    FILTERED,
    /** An Arc Pylon that is to strike players only, on a server where nobody may hurt another. */
    PVP_OFF,
    /** The one hatch it has for something stands in a wall it shares, and works for the machine on the other side. */
    HATCH_TAKEN,
    /** A Pump that drains, while the block in its slot can not stand in the holes: it goes on, and they stay open. */
    CANNOT_STAND,
    /** A Spawner Siphon in a world set to peaceful, on a spawner of mobs that do not stay there: it makes none, so there is nothing to deny. */
    PEACEFUL,
    /** There is work for a machine that works on the world, and the Filter in it turns all of it down. */
    FILTER_LEAVES_NOTHING,
    /** The tool in a Block Shifter would break at the next block. */
    TOOL_WORN,
    /** What is in it goes into a recipe of this machine, and something else that recipe takes is not there at all. */
    INGREDIENT_MISSING,
    /** What is in the collider collides at a higher speed than its slider is set to; the number is that speed, in TeV. */
    TOO_SLOW,
    /** What is in the collider collides at a lower speed than its slider is set to; the number is that speed, in TeV. */
    TOO_FAST,
    /** What is in the collider would make a black hole, and none may open here. */
    NO_BLACK_HOLE,
    /** A Containment Cell with no black hole in it any more. */
    NO_HOLE,
    /** A Containment Cell whose black hole is larger than it can hold: it is cracking. */
    TOO_LARGE;

    private static final Halt[] VALUES = values();

    public static Halt byOrdinal(int ordinal) {
        return ordinal >= 0 && ordinal < VALUES.length ? VALUES[ordinal] : NONE;
    }

    /**
     * Whether nothing is wrong: the machine waits for something that comes, and goes on by itself. Such a line is amber and
     * not red.
     */
    public boolean isCalm() {
        return switch (this) {
            case NONE, REDSTONE, NO_INPUT, BUFFER_FULL, LOOKING, NOTHING_RIPE, NO_TARGET, NO_IMPACT,
                 FILTER_LEAVES_NOTHING, NO_HOLE -> true;
            default -> false;
        };
    }

    /** The lang key of the line this reason reads as. */
    public String key() {
        return "gui.actualgenerators.halt." + name().toLowerCase(java.util.Locale.ROOT);
    }

    /**
     * The lang key of the sentence that says what to do about it, the status line's tooltip; a window with a sentence
     * of its own for a reason adds a word to it ({@code MachineMenu.haltHelp}).
     */
    public String helpKey() {
        return key() + ".help";
    }

    /** The line itself, with the one number a line may have in it ({@code MachineBlockEntity.haltNumber}). */
    public MutableComponent line(long number) {
        if (this == NOT_ENDLESS && number > 0) {
            return Component.translatable(key() + ".counted", Numbers.sent(number));
        }
        return Component.translatable(key(), Numbers.sent(number));
    }
}
