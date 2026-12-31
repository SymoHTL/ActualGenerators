package dev.symo.actualgenerators.machine;

import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.neoforged.neoforge.energy.IEnergyStorage;

/**
 * A machine's internal FE buffer.
 *
 * <p>Amounts are held as {@code long}. Forge Energy's own interface is {@code int}-based, which
 * tops out a little over two billion FE — fine for a furnace, not for an endgame reactor or the
 * bank that has to catch what it makes. So the buffer counts in longs internally and the
 * capability view clamps to {@link Integer#MAX_VALUE}: another mod asking how full this thing is
 * gets the largest number its API can express, and a single transfer through the capability moves
 * at most that much, which is far more than any real transfer. Nothing outside needs changing,
 * and nothing inside quietly overflows.
 *
 * <p>Use {@link #stored()} and {@link #capacity()} for the real figures; {@code getEnergyStored}
 * and {@code getMaxEnergyStored} exist for the capability and are deliberately lossy.
 *
 * <p>Capacity and transfer rates are mutable because energy upgrades change them at runtime.
 * The {@code receiveEnergy}/{@code extractEnergy} pair is what other mods see and is bound by
 * the transfer rate; {@link #generate(long)} and {@link #consume(long)} are the machine's own
 * unthrottled access to its buffer.
 */
public class MachineEnergyStorage implements IEnergyStorage {
    private static final String KEY_ENERGY = "Energy";

    private final Runnable onChanged;
    private final Runnable onRoomMade;
    private final Runnable onEnough;

    /** Whether the block this belongs to is gone: what it held went with its item, so nobody who still holds this gets any of it. */
    @NotSaved("the machine hands it over in its constructor")
    private BooleanSupplier over = () -> false;
    @NotSaved("the machine hands it over in its constructor")
    private Supplier<Object> pool = () -> this;

    private long energy;
    /**
     * What the machine waits to hold before its next step, 0 when it waits for nothing; see
     * {@link #wakeOnceItHolds}. Never saved: after a load the machine looks for itself.
     */
    @NotSaved("the machine asks again on its first tick and sets it then")
    private long wakeAt;
    /** The same for room: a machine that gives its FE in whole portions stands before a buffer with less than one free. */
    @NotSaved("the machine asks again on its first tick and sets it then")
    private long wakeAtRoom;
    @NotSaved("only ever compared with what it was a tick ago")
    private long passes;
    @NotSaved("worked out from the upgrades and the config by the load (applyUpgrades) before the charge is read")
    private long capacity;
    // Rates stay int: a per-tick figure past two billion FE is not a balance anyone will tune.
    @NotSaved("worked out from the upgrades and the config by the load (applyUpgrades)")
    private int maxReceive;
    @NotSaved("worked out from the upgrades and the config by the load (applyUpgrades)")
    private int maxExtract;

    public MachineEnergyStorage(long capacity, int maxReceive, int maxExtract, Runnable onChanged) {
        this(capacity, maxReceive, maxExtract, onChanged, () -> {
        });
    }

    /**
     * @param onRoomMade run when the buffer was full and something took from it, after
     *                   {@code onChanged}: the one change of a buffer that is an event for a
     *                   machine which stops on a full one. Whoever took it: the capability's
     *                   {@code extractEnergy}, a hatch's view (which goes through
     *                   {@link #consume(long)}), the machine's own push or spend.
     */
    public MachineEnergyStorage(long capacity, int maxReceive, int maxExtract, Runnable onChanged,
                                Runnable onRoomMade) {
        this(capacity, maxReceive, maxExtract, onChanged, onRoomMade, () -> {
        });
    }

    /**
     * @param onEnough run when the buffer comes up to what {@link #wakeOnceItHolds} asked for,
     *                 after {@code onChanged}: the one change of a buffer that is an event for a
     *                 machine which stopped for want of power. Whoever gave it: the capability's
     *                 {@code receiveEnergy}, a hatch's view (which goes through
     *                 {@link #generate(long)}), the machine's own pull.
     */
    public MachineEnergyStorage(long capacity, int maxReceive, int maxExtract, Runnable onChanged,
                                Runnable onRoomMade, Runnable onEnough) {
        this.capacity = Math.max(0, capacity);
        this.maxReceive = Math.max(0, maxReceive);
        this.maxExtract = Math.max(0, maxExtract);
        this.onChanged = onChanged;
        this.onRoomMade = onRoomMade;
        this.onEnough = onEnough;
    }

    /** For a block that shares all it holds with others: what each of them answers alike, asked anew every time. */
    public void isSharedThrough(Supplier<Object> name) {
        pool = name;
    }

    /** Whether FE put into the other is in this one as well: it is this one, or their blocks share what they hold. */
    public boolean isOnePoolWith(MachineEnergyStorage other) {
        return other == this || pool.get() == other.pool.get();
    }

    /** From when on this is a dead block's, for everybody but the block itself. */
    void isOverOnce(BooleanSupplier gone) {
        over = gone;
    }

    boolean isOver() {
        return over.getAsBoolean();
    }

    @Override
    public int receiveEnergy(int toReceive, boolean simulate) {
        if (isOver() || !canReceive() || toReceive <= 0) {
            return 0;
        }
        int accepted = (int) Math.min(room(), Math.min(maxReceive, toReceive));
        if (accepted > 0 && !simulate) {
            raise(energy + accepted);
        }
        return accepted;
    }

    @Override
    public int extractEnergy(int toExtract, boolean simulate) {
        if (isOver() || !canExtract() || toExtract <= 0) {
            return 0;
        }
        int extracted = (int) Math.min(energy, Math.min(maxExtract, toExtract));
        if (extracted > 0 && !simulate) {
            lower(energy - extracted);
        }
        return extracted;
    }

    /**
     * Every way the buffer goes down ends here. Whether it WAS full is asked at the change and
     * never kept in a field: a kept flag goes stale across {@link #load} and {@link #setLimits},
     * which move the edge without a change of the level.
     */
    private void lower(long to) {
        passes++;
        boolean wasFull = isFull();
        energy = to;
        onChanged.run();
        if (wasFull && !isFull() || wakeAtRoom > 0 && room() >= wakeAtRoom) {
            wakeAtRoom = 0;
            onRoomMade.run();
        }
    }

    /** Every way the buffer goes up ends here; a machine waiting for this much is told once. */
    private void raise(long to) {
        passes++;
        energy = to;
        onChanged.run();
        if (wakeAt > 0 && energy >= wakeAt) {
            wakeAt = 0;
            onEnough.run();
        }
    }

    /**
     * Asks to be told (the {@code onEnough} of the constructor) the first time the buffer holds
     * at least {@code amount}: a machine that could not pay its next step says what that step
     * costs, and the power that makes it payable is the event that ends its wait. Told once,
     * then forgotten. A wait the buffer can never meet (a step dearer than the capacity) is
     * never told, and the machine's own recheck is what looks again, as it was before.
     */
    public void wakeOnceItHolds(long amount) {
        wakeAt = Math.max(0, amount);
    }

    /** The same the other way: told once, the first time the buffer has at least this much room. */
    public void wakeOnceItHasRoom(long amount) {
        wakeAtRoom = Math.max(0, amount);
    }

    /**
     * The capability's view, an int. A buffer bigger than an int can hold reports its FRACTION:
     * what is stored scaled down by the same factor as the capacity, so a bar another mod draws
     * from the pair (Jade's, a meter's) reads right. A plain clamp read "full" from two billion
     * up, whatever the buffer held, so ten energy hatches all showed as full.
     * Use {@link #stored()} for the figure this machine works with: a buffer whose
     * capacity shrank still holds what it held.
     */
    @Override
    public int getEnergyStored() {
        return inAnInt(energy, capacity);
    }

    /** What a store holds as the capability tells it: as it is, or the same share of an int for one an int cannot hold. */
    public static int inAnInt(long stored, long capacity) {
        if (stored >= capacity) {
            // Said and not worked out: the share of a full one came to one less for some sizes, and a charger waited for ever.
            return (int) Math.min(capacity, Integer.MAX_VALUE);
        }
        return (int) (capacity <= Integer.MAX_VALUE ? stored : stored * (double) Integer.MAX_VALUE / capacity);
    }

    /** Clamped for the capability. Use {@link #capacity()} for the real buffer size. */
    @Override
    public int getMaxEnergyStored() {
        return (int) Math.min(capacity, Integer.MAX_VALUE);
    }

    /** Another number after every change of what is in it: whether something went in or out since is one compare. */
    public long passes() {
        return passes;
    }

    /** FE actually in the buffer, unclamped. */
    public long stored() {
        return energy;
    }

    /** Buffer size, unclamped. */
    public long capacity() {
        return capacity;
    }

    /** Room left in the buffer. */
    public long room() {
        return Math.max(0, capacity - energy);
    }

    @Override
    public boolean canExtract() {
        return maxExtract > 0;
    }

    @Override
    public boolean canReceive() {
        return maxReceive > 0;
    }

    public int getMaxReceive() {
        return maxReceive;
    }

    public int getMaxExtract() {
        return maxExtract;
    }

    /** Adds energy the machine produced itself, ignoring the transfer rate. Returns what fit. */
    public long generate(long amount) {
        if (amount <= 0) {
            return 0;
        }
        // Through room(): a buffer holding more than its shrunk capacity has none, not a negative amount.
        long accepted = Math.min(room(), amount);
        if (accepted > 0) {
            raise(energy + accepted);
        }
        return accepted;
    }

    /** Spends energy on the machine's own work, ignoring the transfer rate. Returns what was spent. */
    public long consume(long amount) {
        if (amount <= 0) {
            return 0;
        }
        long spent = Math.min(energy, amount);
        if (spent > 0) {
            lower(energy - spent);
        }
        return spent;
    }

    public boolean hasEnergy(long amount) {
        return energy >= amount;
    }

    public boolean isFull() {
        return energy >= capacity;
    }

    /**
     * Applies new limits after an upgrade change, a structure forming or coming apart, or a hatch
     * going. Energy above the new capacity STAYS: nothing more comes in until it is spent down,
     * but what was made is never thrown away. A multiblock that comes apart for a rebuild, or
     * loses the tiered hatch that lent it most of its buffer, would otherwise lose billions of FE
     * on the spot.
     */
    public void setLimits(long capacity, int maxReceive, int maxExtract) {
        this.capacity = Math.max(0, capacity);
        this.maxReceive = Math.max(0, maxReceive);
        this.maxExtract = Math.max(0, maxExtract);
    }

    public void setEnergy(long value) {
        long clamped = Math.clamp(value, 0, capacity);
        if (clamped < energy) {
            lower(clamped);
        } else if (clamped > energy) {
            raise(clamped);
        }
    }

    /**
     * Takes over a charge that came with the block's own item, room or none: the parts that set
     * the capacity (a vault's racks) are counted only after the block stands.
     */
    public void bring(long value) {
        raise(Math.max(0, value));
    }

    public void save(CompoundTag tag) {
        tag.putLong(KEY_ENERGY, energy);
    }

    public void load(CompoundTag tag) {
        // getLong reads zero from a tag written as an int, so a world saved before the buffer
        // counted in longs has to be read back as one.
        long saved = tag.contains(KEY_ENERGY, Tag.TAG_LONG) ? tag.getLong(KEY_ENERGY) : tag.getInt(KEY_ENERGY);
        // Never clamped to the capacity: a controller loads before its hatches lend it theirs.
        energy = Math.max(0, saved);
    }
}
