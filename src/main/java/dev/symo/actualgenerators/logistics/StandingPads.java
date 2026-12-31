package dev.symo.actualgenerators.logistics;

import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.stats.Ledger;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * The pads of a network that move nothing, and why: those with something wrong first, then those that
 * only have nothing to do. For the statistics window, while its page of pads is open.
 *
 * <p>It walks the network {@link #PADS_A_LOOK} pads a tick and begins again a second after it began. What
 * a sender has to give is asked of its block only for a pad that stands still, and {@link #SLOTS_A_LOOK}
 * slots of all of them end a tick's walk.
 */
public final class StandingPads {
    /** Why a pad moves nothing. The order is the list's: what somebody has to see to, then the rest. */
    public enum Why {
        OUT_OF_REACH, SYSTEM_OFF, NO_POWER, NO_RECEIVER, NO_ROOM, NO_SENDER,
        PAUSED, REDSTONE, EMPTY, WAITING, UNSET, UNLOADED,
        /** It holds more slots than one look goes through, and none of those looked at had anything for it to send. */
        UNCLEAR;

        private static final Why[] VALUES = values();

        /** Whether somebody has to see to it. */
        public boolean stuck() {
            return ordinal() < PAUSED.ordinal();
        }

        public static Why byOrdinal(int ordinal) {
            return VALUES[Math.floorMod(ordinal, VALUES.length)];
        }
    }

    public record Standing(PadRef pad, Why why) {
    }

    static final int PADS_A_LOOK = 128;
    static final int SLOTS_A_LOOK = 2048;
    /** Slots of one block that are asked for something to send. */
    static final int SLOTS_A_PAD = 16_384;
    /** A pad stands still that moved nothing for ten seconds, or for two of its own waits where they are longer. */
    static final int STILL_AFTER = 10 * Ledger.SECOND;

    private final LinkNetworkManager manager;
    private final UUID network;

    private List<PadRef> round = List.of();
    private int next;
    /** When this walk began; the first may begin at once. */
    private long roundAt = -Ledger.SECOND;
    private List<Standing> found = new ArrayList<>();
    /** Channels and kinds a block pushes into: a receiver there waits for a machine and not for a pad that sends. */
    private BitSet pushed = new BitSet();
    private BitSet pushedNow = new BitSet();
    /** The longest wait between two sends into each channel and kind: whoever receives there is idle for as long. */
    private int[] slowest = new int[PadFace.CHANNELS * TransferKind.all().length];
    private int[] slowestNow = slowest.clone();
    private boolean walked;

    private @Nullable List<Standing> standing;
    private int slotsLooked;

    public StandingPads(LinkNetworkManager manager, UUID network) {
        this.manager = manager;
        this.network = network;
    }

    /** Every pad the last whole walk found standing still; null while it does not know yet, which is not the same as none. */
    public @Nullable List<Standing> standing() {
        return standing;
    }

    /** Goes on with its walk: once a tick. */
    public void look(NetworkLedger ledger) {
        long time = ledger.time();
        if (next >= round.size()) {
            if (time - roundAt < Ledger.SECOND && time >= roundAt) {
                return;
            }
            roundAt = time;
            round = new ArrayList<>(manager.pads(network));
            next = 0;
            found = new ArrayList<>();
            pushedNow = new BitSet();
            slowestNow = new int[slowest.length];
        }
        slotsLooked = 0;
        long power = manager.power(network);
        int to = Math.min(round.size(), next + PADS_A_LOOK);
        while (next < to && slotsLooked < SLOTS_A_LOOK) {
            PadRef ref = round.get(next++);
            Why why = why(manager.loadedPad(ref), ledger, power);
            if (why != null) {
                found.add(new Standing(ref, why));
            }
        }
        if (next >= round.size()) {
            found.sort(Comparator.comparing(Standing::why));
            pushed = pushedNow;
            slowest = slowestNow;
            // The first walk knows of no pushes yet, so what it says of a receiver could be wrong. And that no
            // pad stands still says nothing before one could have done so for long enough.
            standing = walked && (!found.isEmpty() || time - ledger.began() >= STILL_AFTER) ? found : null;
            walked = true;
        }
    }

    private @Nullable Why why(@Nullable PadFace pad, NetworkLedger ledger, long power) {
        if (pad == null) {
            return Why.UNLOADED;
        }
        List<PadChannel> links = new ArrayList<>(2);
        boolean redstone = false;
        int wait = 0;
        for (int channel = 0; channel < PadFace.CHANNELS; channel++) {
            PadChannel signal = pad.linkIfSet(channel, TransferKind.REDSTONE);
            redstone |= signal != null && signal.participates();
            for (TransferKind kind : TransferKind.moved()) {
                PadChannel link = pad.linkIfSet(channel, kind);
                if (link != null && link.participates()) {
                    links.add(link);
                    wait = Math.max(wait, Math.max(link.delayTicks(), link.insertEnabled() ? slowest[at(link)] : 0));
                    if (link.extractEnabled()) {
                        slowestNow[at(link)] = Math.max(slowestNow[at(link)], link.delayTicks());
                    }
                    if (link.pushEnabled()) {
                        pushedNow.set(at(link));
                    }
                }
            }
        }
        if (links.isEmpty()) {
            // Redstone is a level and not a thing that moves: such a pad does what it is for.
            return redstone ? null : Why.UNSET;
        }
        if (!pad.inReach()) {
            return Why.OUT_OF_REACH;
        }
        if (pad.paused()) {
            return Why.PAUSED;
        }
        if (!pad.hostIsThere()) {
            return Why.UNLOADED;
        }
        SystemStore system = pad.targetSystem();
        if (system != null && !system.on()) {
            return Why.SYSTEM_OFF;
        }
        if (ledger.time() - Math.max(pad.workedAt, ledger.began()) < Math.max(STILL_AFTER, 2 * wait)) {
            return null;
        }
        Why worst = null;
        for (PadChannel link : links) {
            Why why = why(pad, link, power);
            worst = worst == null || why.compareTo(worst) < 0 ? why : worst;
        }
        return worst;
    }

    private Why why(PadFace pad, PadChannel link, long power) {
        TransferKind kind = link.kind();
        boolean gives = link.extractEnabled() || link.pushEnabled();
        PadAction action = link.extractEnabled() ? PadAction.OUT : link.pushEnabled() ? PadAction.PUSH : PadAction.IN;
        if (!link.canRun(action)) {
            return Why.REDSTONE;
        }
        if (!gives) {
            return manager.sends(network, link.index(), kind) || pushed.get(at(link)) ? Why.WAITING : Why.NO_SENDER;
        }
        // The other doors of a store of ours are no receivers of what comes out of it.
        if (manager.receiversSeenFrom(pad, link.index(), kind).stream().allMatch(receiver -> OneStore.leadIntoOneOfOurs(pad, receiver, kind))) {
            return Why.NO_RECEIVER;
        }
        if (!link.extractEnabled()) {
            return Why.WAITING;
        }
        if (!LinkTransfer.pays(kind, power)) {
            return Why.NO_POWER;
        }
        Boolean something = hasSomething(pad, link);
        return something == null ? Why.UNCLEAR : something ? Why.NO_ROOM : Why.EMPTY;
    }

    private static int at(PadChannel link) {
        return link.index() * TransferKind.all().length + link.kind().ordinal();
    }

    /** Whether the block behind a sender has anything its rules let it send; null where one look does not say. */
    private @Nullable Boolean hasSomething(PadFace pad, PadChannel link) {
        slotsLooked++;
        return switch (link.kind()) {
            case ITEM -> {
                IItemHandler items = pad.sourceItems();
                if (items == null) {
                    yield false;
                }
                slotsLooked += Math.min(items.getSlots(), SLOTS_A_PAD);
                yield LinkTransfer.offersItem(link, items, SLOTS_A_PAD);
            }
            case FLUID -> hasFluid(pad.sourceFluids(), link);
            case CHEMICAL -> hasChemical(pad.sourceChemicals(), link);
            case ENERGY -> {
                IEnergyStorage energy = pad.targetEnergy();
                yield energy != null && energy.extractEnergy(LinkTransfer.clampToInt(link.amount()), true) > 0;
            }
            case REDSTONE -> false;
        };
    }

    private static boolean hasFluid(@Nullable IFluidHandler fluids, PadChannel link) {
        if (fluids == null) {
            return false;
        }
        int budget = LinkTransfer.clampToInt(link.amount());
        boolean shown = false;
        for (int tank = 0; tank < fluids.getTanks(); tank++) {
            FluidStack held = fluids.getFluidInTank(tank);
            if (!held.isEmpty()) {
                shown = true;
                if (gives(link, fluids, fluids.drain(held.copyWithAmount(budget), IFluidHandler.FluidAction.SIMULATE))) {
                    return true;
                }
            }
        }
        return !shown && gives(link, fluids, fluids.drain(budget, IFluidHandler.FluidAction.SIMULATE));
    }

    private static boolean gives(PadChannel link, IFluidHandler fluids, FluidStack given) {
        return !given.isEmpty() && link.allowsFluid(given, PadAction.OUT) && link.surplusAmount(given, fluids) > 0;
    }

    private static boolean hasChemical(@Nullable ChemicalStore chemicals, PadChannel link) {
        for (int tank = 0; chemicals != null && tank < chemicals.tanks(); tank++) {
            ResourceLocation held = chemicals.chemicalIn(tank);
            if (held != null && link.allowsChemical(held, PadAction.OUT) && link.surplusAmount(held, chemicals) > 0
                    && chemicals.extract(held, link.amount(), true) > 0) {
                return true;
            }
        }
        return false;
    }
}
