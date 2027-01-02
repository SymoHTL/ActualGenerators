package dev.symo.actualgenerators.logistics;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.item.ConfigCardItem;
import dev.symo.actualgenerators.machine.LiveChunks;
import dev.symo.actualgenerators.machine.MachineBlockEntity;
import dev.symo.actualgenerators.machine.MachineConfigSnapshot;
import dev.symo.actualgenerators.menu.MachineCardWindowText;
import dev.symo.actualgenerators.registry.ModDataComponents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * One press on Set Up in the window of a Config Card: the machines get what is on the card, sixteen a tick, the nearest first,
 * each asked for once more as a right click there is. One a player at a time. What they are fitted with is paid
 * ({@link MachineFitting}); where that runs out the next ones still get every setting.
 *
 * <p>A machine that is placed with its card in the off hand is set up at the end of that tick: what a claim does not allow is
 * taken out of the world again after the block heard that it was placed, and the upgrades in it would be gone with it.
 *
 * <p>Cost: {@link #MACHINES_A_TICK} machines a tick while one runs, and nothing else.
 */
@EventBusSubscriber(modid = ActualGenerators.MODID)
public final class MachineRun {
    public static final int MACHINES_A_TICK = 16;

    /**
     * How far a run is, as its last word says it.
     *
     * @param done    machines that were set up
     * @param wanting those of them that did not get everything
     * @param refused machines where a right click is not the player's to make
     * @param foreign machines on a network that is not theirs
     * @param passed  places that are not any more what they were when the window looked at them
     */
    public record Tally(PadRun.End end, int done, int wanting, int refused, int foreign, int passed) {
        static final Tally START = new Tally(PadRun.End.RUNNING, 0, 0, 0, 0, 0);
    }

    private enum Went {
        DONE, WANTING, REFUSED, FOREIGN, PASSED
    }

    /** A machine that was placed in this tick. */
    private record Placed(ServerPlayer player, GlobalPos at, Block kind) {
    }

    private static final Map<UUID, MachineRun> RUNS = new HashMap<>();
    private static final List<Placed> PLACED = new ArrayList<>();

    private final ServerPlayer player;
    private final ServerLevel level;
    private final MachineConfigSnapshot card;
    private final PadSupply supply;
    private final Block kind;
    private final Direction face;
    private final List<BlockPos> machines;
    private int next;
    private Tally tally = Tally.START;

    private MachineRun(ServerPlayer player, MachineConfigSnapshot card, Supplier<@Nullable SystemStore> system, Block kind, Direction face,
                       List<BlockPos> machines) {
        this.player = player;
        this.level = player.serverLevel();
        this.card = card;
        this.supply = PadSupply.forARun(player, system);
        this.kind = kind;
        this.face = face;
        this.machines = machines;
    }

    /**
     * Starts one, unless the player has one going.
     *
     * @param kind the block the machines are: one that is another block by now is passed over
     * @param face the side the player clicked, for whoever is asked whether they may
     */
    public static boolean start(ServerPlayer player, MachineConfigSnapshot card, Supplier<@Nullable SystemStore> system, Block kind,
                                Direction face, List<BlockPos> machines) {
        if (machines.isEmpty() || isGoing(player)) {
            return false;
        }
        RUNS.put(player.getUUID(), new MachineRun(player, card, system, kind, face, List.copyOf(machines)));
        return true;
    }

    public static boolean isGoing(ServerPlayer player) {
        MachineRun run = RUNS.get(player.getUUID());
        return run != null && run.player == player;
    }

    /**
     * What pays after the player: the storage system the card is linked to, and without one the system of the network whose pad
     * stands on the machine that was copied.
     */
    public static Supplier<@Nullable SystemStore> systemFor(ServerPlayer player, MachineConfigSnapshot card, @Nullable CardLink link) {
        LinkNetworkManager manager = LinkNetworkManager.get(player.server);
        return LinkedSystems.payingFor(player, link, card.payer().filter(id -> manager.canAccess(id, player)).map(manager::systemOf).orElse(() -> null));
    }

    /** The network of a pad on one of the machine's sides, for a player who may use it; null for none. */
    public static @Nullable UUID networkOfAPadOn(MachineBlockEntity machine, Player player) {
        ServerLevel level = LiveChunks.standsIn(machine);
        if (level == null) {
            return null;
        }
        LinkNetworkManager manager = LinkNetworkManager.get(level.getServer());
        for (Direction side : Direction.values()) {
            PadFace pad = new PadSites.Site(machine.getBlockPos(), side).pad(level);
            if (pad != null && manager.canAccess(pad.networkId(), player)) {
                return pad.networkId();
            }
        }
        return null;
    }

    /** One machine there and then, by a player without a window: a machine that holds the card. They pay out of what they carry. */
    public static void now(Player player, MachineConfigSnapshot card, MachineBlockEntity machine) {
        PadSupply supply = PadSupply.of(player);
        card.applySettings(machine, player);
        MachineFitting.apply(card, machine, supply);
    }

    /** A block of ours was placed by this player. Nothing happens without a card of that kind in their off hand. */
    public static void placed(ServerPlayer player, BlockPos pos, Block kind) {
        MachineConfigSnapshot card = inTheOffHand(player);
        if (card != null && card.block() == kind) {
            PLACED.add(new Placed(player, GlobalPos.of(player.level().dimension(), pos.immutable()), kind));
        }
    }

    private static @Nullable MachineConfigSnapshot inTheOffHand(ServerPlayer player) {
        ItemStack card = player.getOffhandItem();
        return card.getItem() instanceof ConfigCardItem ? card.get(ModDataComponents.MACHINE_CONFIG.get()) : null;
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (!PLACED.isEmpty()) {
            List<Placed> placed = List.copyOf(PLACED);
            PLACED.clear();
            placed.forEach(MachineRun::setUp);
        }
        if (!RUNS.isEmpty()) {
            new ArrayList<>(RUNS.values()).forEach(MachineRun::tick);
        }
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        RUNS.clear();
        PLACED.clear();
    }

    private static void setUp(Placed placed) {
        ServerPlayer player = placed.player();
        MachineConfigSnapshot card = inTheOffHand(player);
        if (card == null || card.block() != placed.kind() || !PadSupply.isThere(player)
                || !player.level().dimension().equals(placed.at().dimension())) {
            return;
        }
        if (LiveChunks.entityAt(player.level(), placed.at().pos(), MachineBlockEntity.class) == null) {
            // A claim took it out of the world again, and has said so.
            return;
        }
        MachineRun run = new MachineRun(player, card, systemFor(player, card, LinkedSystems.linkOf(player.getOffhandItem())), placed.kind(), Direction.UP, List.of(placed.at().pos()));
        run.tick();
    }

    private void tick() {
        if (player.isRemoved() || !player.isAlive() || player.serverLevel() != level) {
            end(PadRun.End.LEFT);
            return;
        }
        int until = Math.min(machines.size(), next + MACHINES_A_TICK);
        LinkNetworkManager manager = LinkNetworkManager.get(level.getServer());
        manager.quietly(() -> {
            while (next < until) {
                count(setUp(machines.get(next)));
                next++;
            }
        });
        if (next >= machines.size()) {
            end(PadRun.End.DONE);
        }
    }

    private Went setUp(BlockPos pos) {
        MachineBlockEntity machine = LiveChunks.entityAt(level, pos, MachineBlockEntity.class);
        if (machine == null || !machine.getBlockState().is(kind)) {
            return Went.PASSED;
        }
        switch (MachineSurvey.ask(player, card, machine, face)) {
            case FOREIGN -> {
                return Went.FOREIGN;
            }
            case REFUSED -> {
                return Went.REFUSED;
            }
            case MINE -> {
            }
        }
        if (!machine.letsIn(player)) {
            return Went.FOREIGN;
        }
        card.applySettings(machine, player);
        return MachineFitting.apply(card, machine, supply) ? Went.DONE : Went.WANTING;
    }

    private void count(Went went) {
        tally = new Tally(tally.end(), tally.done() + (went == Went.DONE || went == Went.WANTING ? 1 : 0),
                tally.wanting() + (went == Went.WANTING ? 1 : 0), tally.refused() + (went == Went.REFUSED ? 1 : 0),
                tally.foreign() + (went == Went.FOREIGN ? 1 : 0), tally.passed() + (went == Went.PASSED ? 1 : 0));
    }

    private void end(PadRun.End how) {
        tally = new Tally(how, tally.done(), tally.wanting(), tally.refused(), tally.foreign(), tally.passed());
        RUNS.remove(player.getUUID(), this);
        LinkNetworkManager.get(level.getServer()).settle(card.network().orElse(null));
        supply.news().tell();
        if (!player.hasDisconnected()) {
            ConfigCardItem.say(player, MachineCardWindowText.told(tally));
        }
    }
}
