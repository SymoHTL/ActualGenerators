package dev.symo.actualgenerators.machine;

import net.minecraft.core.Direction;

/**
 * The doors of one block whose other side takes, or gives, a tick's worth at a time, and are
 * served on every tick for it: a machine's faces for power, a hatch's faces for whatever it
 * carries.
 *
 * <p>A transfer pass comes every {@code autoIoIntervalTicks} and carries that many ticks' worth
 * in as many calls. That is the rate a player gets from a neighbour that takes its rate a CALL:
 * our own machines, a cell. A cable network takes its rate a TICK: Mekanism's universal cable
 * fills its buffer on the first call of a tick and refuses every call after it until its own
 * tick has emptied it, so a pass every tenth tick carried a tenth of the cable. A Surge Bank
 * filled a cube through a basic cable at 330 of the cable's 3,200 FE/t (2026-12-12,
 * {@code CompatTests}), and every face and hatch of ours did the same ({@code PerTickStoreTests},
 * all at 10 %). A hatch's items and fluids did it too, against a belt or a pipe that takes a
 * tick's worth a tick; a machine's own item faces are kept up by the slot hurry instead
 * ({@code MachineBlockEntity.hurryTransferIfSlotsAreTight}, {@code OwnPassTests} between belts).
 *
 * <p>Such a neighbour shows itself in one pass: it takes some, then stops while ours could go
 * on. From then on its door gets ONE call of one tick's worth on every tick (for items and
 * fluids, one pass of that door), which is what a
 * cable ticking beside the machine does, and it leaves this set on the first tick it moves
 * nothing (the other side full or empty, ours empty or full); the next pass finds it again if it
 * is still a cable. A neighbour that takes its rate a call is never in it: it takes every call of
 * a pass. A full one is in it for one tick.
 *
 * <p>Not saved: it is what the neighbour is, not what the block does, and the first pass after a
 * load finds it again.
 */
public final class PerTickDoors {
    private int doors;
    /** The sides something made this tick went out through already, and the tick that was. */
    private int straight;
    private long straightAt;

    private static int bit(Direction side, boolean push) {
        return 1 << (side.ordinal() + (push ? 0 : Direction.values().length));
    }

    /** Whether any door is served every tick. */
    public boolean any() {
        return doors != 0;
    }

    public boolean has(Direction side, boolean push) {
        return (doors & bit(side, push)) != 0;
    }

    /** The calls a door gets in a pass that covers {@code ticks}: one for a door served every tick. */
    public int calls(Direction side, boolean push, int ticks) {
        return has(side, push) ? 1 : Math.max(ticks, 1);
    }

    /**
     * What a door's pass came to.
     *
     * @param moved   what went through it
     * @param stopped the other side stopped (took or gave nothing more) while ours could go on
     */
    public void after(Direction side, boolean push, long moved, boolean stopped) {
        int bit = bit(side, push);
        if (moved <= 0) {
            doors &= ~bit;
        } else if (stopped) {
            doors |= bit;
        }
    }

    /** Something went out through this side as it was made ({@code MachineBlockEntity.handOn}), before the tick's own pass. */
    public void wentOut(Direction side, long now) {
        if (straightAt != now) {
            straightAt = now;
            straight = 0;
        }
        straight |= bit(side, true);
    }

    /**
     * Whether something did, this tick. A belt has its tick's worth then and refuses the pass, which is no sign that it stopped:
     * without this the door left the set, and the slots behind it emptied at a tenth of the belt's rate.
     */
    public boolean hasGoneOut(Direction side, long now) {
        return straightAt == now && (straight & bit(side, true)) != 0;
    }

    /** The door is shut, gone or switched off: it is served by the next pass, if at all. */
    public void drop(Direction side, boolean push) {
        doors &= ~bit(side, push);
    }

    public void clear() {
        doors = 0;
    }
}
