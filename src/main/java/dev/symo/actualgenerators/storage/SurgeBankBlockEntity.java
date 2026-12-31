package dev.symo.actualgenerators.storage;

import dev.symo.actualgenerators.machine.EnergyMeter;
import dev.symo.actualgenerators.machine.LiveChunks;
import dev.symo.actualgenerators.machine.NotSaved;
import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.machine.IoMode;
import dev.symo.actualgenerators.machine.MachineBlockEntity;
import dev.symo.actualgenerators.machine.RelativeSide;
import dev.symo.actualgenerators.machine.SideConfig;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.machine.UpgradeType;
import dev.symo.actualgenerators.menu.SurgeBankMenu;
import dev.symo.actualgenerators.registry.ModBlockEntities;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.block.state.BlockState;

import org.jetbrains.annotations.Nullable;

/**
 * A burst battery: an enormous buffer with an enormous throughput, and a slow leak for sitting on
 * a charge it is not using.
 *
 * <p>Banks that touch share what they hold. There is no structure to form and no controller to
 * elect — each bank simply hands a neighbour half of whatever that neighbour is short by — so a
 * wall of them behaves as one pool, and breaking one out of the middle can neither duplicate nor
 * lose a charge, because energy is taken out of one block before it is put into the other and
 * anything refused is put straight back. Setting a face to disabled cuts the bank in two there.
 *
 * <p>The leak is the trade. A bank being pushed into or pulled out of loses nothing; one holding
 * a charge with nothing happening bleeds a fraction of it away every second. It is a buffer for a
 * base whose draw spikes, not a vault to keep a week of production in.
 *
 * <p>It stores rather than converts, so speed, overclock and stack upgrades have nothing to act
 * on: it takes energy upgrades only, which is exactly what a battery wants anyway.
 */
public class SurgeBankBlockEntity extends MachineBlockEntity implements MenuProvider {
    /** A second of game time: the bank leaks once a second, and its window shows the leak per tick. */
    private static final int SECOND = 20;

    /** When FE last went into the pool this bank is in, or out of it; what the banks hand one another is no use. */
    @NotSaved("-1 on a load starts the idle clock again: a bank counts idle time while loaded, and an unloaded one does not leak")
    private long usedAt = -1;
    /** Over how many banks it heard of that: each of them says it once a transfer pass, and is that much late. */
    @NotSaved("the idle clock, started again by a load")
    private int heardOver;
    @NotSaved("the idle clock, started again by a load")
    private long nextLeakTick;

    /** What went into the bank less what left it, a count a tick; its own leak is not in it. */
    @NotSaved("a reading of the last tick: counted again from the first FE after a load")
    private final EnergyMeter passed = new EnergyMeter();
    /** The charge as the last change or a load left it: what the next change is measured from. */
    private long countedEnergy;
    @NotSaved("true only while the bank takes its own leak out of the buffer")
    private boolean ownLeak;
    @NotSaved("true only while two banks share out what they hold")
    private boolean sharing;
    /** What every bank of its pool answers alike, and since when ({@link #pool}). */
    @NotSaved("found out anew by the first pad that asks")
    private @Nullable Object pool;
    @NotSaved("found out anew by the first pad that asks")
    private long poolSince;

    public SurgeBankBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.SURGE_BANK.get(),
                pos,
                state,
                () -> ServerConfig.valueOr(ServerConfig.SURGE_BANK_CAPACITY, 4_000_000L),
                () -> ServerConfig.valueOr(ServerConfig.SURGE_BANK_TRANSFER, 20_000),
                defaultSides());
        energy.isSharedThrough(this::pool);
    }

    /**
     * Power in through every face but the front, which is where it comes back out, and the bank
     * goes looking from the first tick: it pulls from whatever is on its input faces and pushes
     * into whatever is at the front. A battery that had to be told to charge was a battery
     * nobody asked for.
     *
     * <p>Two banks that touch share what they hold whichever way they face, and neither pushes to nor pulls from the other
     * ({@link #isOnePoolWith}): they would hand the same energy back and forth for the rest of the game.
     */
    private static SideConfig defaultSides() {
        SideConfig config = SideConfig.power(IoMode.INPUT);
        config.set(TransferKind.ENERGY, RelativeSide.FRONT, IoMode.OUTPUT);
        config.setAuto(TransferKind.ENERGY, false, true);
        config.setAuto(TransferKind.ENERGY, true, true);
        return config;
    }

    // ------------------------------------------------------------------ work

    @Override
    public boolean acceptsUpgrade(UpgradeType type) {
        return type == UpgradeType.ENERGY;
    }

    @Override
    protected int baseEnergyPerTick() {
        // It neither makes power nor spends it. It only holds it.
        return 0;
    }

    /**
     * What PASSED on one tick ({@link #shownTick}): all that went in less all that left,
     * through a face, a pad or a neighboring bank, counted at the buffer as it changes. A
     * bank does no work, so the chassis' figure would be nought for good. Until 2026-12-19 it
     * was the change of the charge between two looks a second apart, which is no figure of a
     * single tick, as FE/t says. The leak is not in it: it has its own line in the window.
     * Gate: {@code SurgeBankTests.theFigureABankShowsIsWhatPassedOnThatTick}.
     */
    @Override
    public int displayedEnergyRate() {
        if (level == null) {
            return 0;
        }
        return (int) Math.clamp(passed.at(level.getGameTime(), shownTick()), Integer.MIN_VALUE, Integer.MAX_VALUE);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        // What the save holds did not pass on the tick of the next FE.
        countedEnergy = energy.stored();
    }

    @Override
    protected void bufferChanged() {
        long stored = energy.stored();
        long moved = stored - countedEnergy;
        countedEnergy = stored;
        if (level != null && !level.isClientSide && !ownLeak) {
            passed.add(level.getGameTime(), moved);
            if (!sharing) {
                usedAt = level.getGameTime();
                heardOver = 0;
            }
        }
    }

    /** Its last use: the leak is none, and what one bank of a pool is used for lights them all. */
    @Override
    protected long traffic() {
        return usedAt;
    }

    /** Nothing of its own to do: it holds, shares and leaks, and no signal stops that. Gate: {@code SurgeBankTests.aBankHeldByRedstoneLeaksLikeAnyOther}. */
    @Override
    public boolean hasWork() {
        return false;
    }

    @Override
    protected boolean tickWork(ServerLevel level, BlockPos pos, BlockState state) {
        leakIfIdle(level.getGameTime());
        // A bank has no work to report. Saying so keeps it in the chassis' idle back-off, which is
        // what a block whose whole job is to sit still ought to be doing.
        return false;
    }

    /**
     * It loses a second's worth at a time, so it looks once a second, on the tick that is due, and not as seldom as the config
     * has a machine without work look: at the 200 ticks that allows it lost a tenth of what its window says.
     */
    @Override
    protected int idleTicks() {
        long wait = level == null ? SECOND : nextLeakTick - level.getGameTime() - 1;
        return wait >= 0 && wait < SECOND ? (int) wait : SECOND - 1;
    }

    /**
     * No: the work above IS the idle interval's, the leak. A full bank with power running through it loses its fullness
     * every tick, and woken on that it would look at its leak every tick instead of once an interval.
     */
    @Override
    protected boolean stopsOnAFullBuffer() {
        return false;
    }

    // ------------------------------------------------------------------ sharing with neighbours

    /**
     * With the transfer and not with the work: redstone holds a machine's work and never what passes through it, and a bank
     * that was held kept what it had from the one beside it. Gate: {@code SurgeBankTests.aBankHeldByRedstoneSharesLikeAnyOther}.
     */
    @Override
    protected void autoIoBeyondFaces(ServerLevel level, int ticks) {
        for (Direction side : Direction.values()) {
            SurgeBankBlockEntity neighbour = pooledAt(level, worldPosition, side);
            if (neighbour != null) {
                share(neighbour);
                if (!neighbour.energyMode(side.getOpposite()).isWorked()) {
                    // It shares nothing itself, so what it has more of is fetched.
                    neighbour.share(this);
                }
                hearFrom(neighbour);
                neighbour.hearFrom(this);
            }
        }
    }

    /**
     * The bank at a side that this one shares with: through a face it uses itself, with one whose own is not shut. A bank whose face
     * is left to others shares nothing of its own accord and lets this one do it; two of them keep what they have.
     */
    private @Nullable SurgeBankBlockEntity pooledAt(ServerLevel level, BlockPos pos, Direction side) {
        return energyMode(side).isWorked() && level.getBlockEntity(pos.relative(side)) instanceof SurgeBankBlockEntity neighbour
                && neighbour.energyMode(side.getOpposite()).isActive() ? neighbour : null;
    }

    private IoMode energyMode(Direction side) {
        return sideConfig.get(TransferKind.ENERGY, facing(getBlockState()), side);
    }

    /**
     * A front that looks at another bank pushed out what the two had just shared: they traded the same FE for good, and a
     * bank that is used does not leak. Gate: {@code SurgeBankTests.twoBanksArePooledHoweverTheyFace}.
     */
    @Override
    protected boolean isOnePoolWith(ServerLevel level, BlockPos pos, Direction side) {
        return pooledAt(level, pos, side) != null;
    }

    /**
     * So that a pad knows every bank of a pool for one store: with one on a bank and one on the next, the pool sent all of itself round
     * to itself and nothing to a machine farther off. Found out for the whole pool at once, at most once a transfer pass, and only
     * where a pad asks. Gate: {@code SurgeBankTests.aPoolSendsNothingToItself}.
     */
    private Object pool() {
        if (!(level instanceof ServerLevel server)) {
            return this;
        }
        long now = server.getGameTime();
        if (pool == null || now < poolSince || now - poolSince >= ServerConfig.autoIoIntervalTicks()) {
            Object name = new Object();
            Deque<SurgeBankBlockEntity> left = new ArrayDeque<>(List.of(this));
            pool = name;
            while (!left.isEmpty()) {
                SurgeBankBlockEntity bank = left.remove();
                bank.poolSince = now;
                for (Direction side : Direction.values()) {
                    SurgeBankBlockEntity next = bank.sharingAt(server, side);
                    if (next != null && next.pool != name) {
                        next.pool = name;
                        left.add(next);
                    }
                }
            }
        }
        return pool;
    }

    /** The bank at a side that has what this one has after a while, whichever of the two hands it over. */
    private @Nullable SurgeBankBlockEntity sharingAt(ServerLevel level, Direction side) {
        BlockPos at = worldPosition.relative(side);
        return LiveChunks.isThere(level, at) && level.getBlockEntity(at) instanceof SurgeBankBlockEntity neighbour
                && (pooledAt(level, worldPosition, side) != null || neighbour.pooledAt(level, at, side.getOpposite()) != null) ? neighbour : null;
    }

    /** Use of one of them is use of all: the later one counts for both, heard over as few banks as there are between. */
    private void hearFrom(SurgeBankBlockEntity other) {
        if (other.usedAt > usedAt || other.usedAt == usedAt && other.heardOver + 1 < heardOver) {
            usedAt = other.usedAt;
            heardOver = other.heardOver + 1;
        }
    }

    /**
     * Hands a poorer neighbour half of what it is short by.
     *
     * <p>Only the fuller of a pair ever moves anything, so the two banks do not fight over the
     * same energy, and half the gap each pass converges on an even split without oscillating.
     */
    private void share(SurgeBankBlockEntity neighbour) {
        long gap = energy.stored() - neighbour.energyStorage().stored();
        if (gap <= 1) {
            return;
        }

        // Unthrottled on purpose: banks in contact are one pool, and the transfer rate governs
        // what the outside world may pull through a face, not how charge moves inside the pool.
        sharing = true;
        neighbour.sharing = true;
        try {
            // Never more than the other has room for: a bank that holds more than its size, its upgrades taken out, can take nothing back.
            neighbour.energyStorage().generate(energy.consume(Math.min(gap / 2, neighbour.energyStorage().room())));
        } finally {
            sharing = false;
            neighbour.sharing = false;
        }
    }

    // ------------------------------------------------------------------ the leak

    /** Permille of the stored charge lost each second once the bank has gone quiet. */
    public int leakPermillePerSecond() {
        return ServerConfig.valueOr(ServerConfig.SURGE_BANK_LEAK_PERMILLE, 2);
    }

    /** How long the bank must go untouched before it starts leaking. */
    public int leakIdleTicks() {
        return ServerConfig.valueOr(ServerConfig.SURGE_BANK_LEAK_IDLE_TICKS, 100);
    }

    /** FE the bank would lose this second at its current charge. Zero when the leak is off. */
    public long leakPerSecond() {
        long stored = energy.stored();
        int permille = leakPermillePerSecond();
        if (stored <= 0 || permille <= 0) {
            return 0;
        }
        return Math.max(1, stored / 1000L * permille + stored % 1000L * permille / 1000L);
    }

    /**
     * The leak as the window shows it: FE a tick, rounded up so a bank that leaks at all never
     * reads 0. The bank loses it in one lump a second ({@link #leakPerSecond}); the window
     * speaks per tick like every other figure in the mod.
     */
    public long leakPerTick() {
        return (leakPerSecond() + SECOND - 1) / SECOND;
    }

    /** Whether it is actually bleeding right now, rather than merely capable of it. */
    public boolean isLeaking() {
        return level != null && leakPerSecond() > 0 && isQuiet(level.getGameTime());
    }

    private boolean isQuiet(long now) {
        return usedAt >= 0 && now - usedAt >= leakIdleTicks() + heardOver * (long) ServerConfig.autoIoIntervalTicks();
    }

    private void leakIfIdle(long now) {
        if (usedAt < 0) {
            usedAt = now;
        }
        if (leakPerSecond() <= 0 || !isQuiet(now) || now < nextLeakTick) {
            return;
        }

        nextLeakTick = now + SECOND;
        ownLeak = true;
        try {
            energy.consume(leakPerSecond());
        } finally {
            ownLeak = false;
        }
        setChanged();
    }

    // ------------------------------------------------------------------ menu

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new SurgeBankMenu(containerId, playerInventory, this);
    }
}
