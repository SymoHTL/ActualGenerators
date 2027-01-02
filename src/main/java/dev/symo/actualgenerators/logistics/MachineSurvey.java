package dev.symo.actualgenerators.logistics;

import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.item.ConfigCardItem;
import dev.symo.actualgenerators.machine.LiveChunks;
import dev.symo.actualgenerators.machine.MachineBlock;
import dev.symo.actualgenerators.machine.MachineBlockEntity;
import dev.symo.actualgenerators.machine.MachineConfigSnapshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * What a Config Card would do to a machine, or to all of its kind that touch it side to side: what their upgrades and Filters
 * take, how much of that there is, what comes back, and how many go without. Worked out when the card's window opens and after
 * a press that changes the choice; never per tick.
 */
public final class MachineSurvey {
    /** So many kinds of thing a window is told of that come back. */
    private static final int MOST_BACK = 32;

    /** So many of one thing that come out of the machines. */
    public record Back(ItemStack item, int count) {
        static final StreamCodec<RegistryFriendlyByteBuf, Back> STREAM_CODEC = StreamCodec.composite(
                ItemStack.STREAM_CODEC, Back::item,
                ByteBufCodecs.VAR_INT, Back::count,
                Back::new);
    }

    /**
     * The numbers of it, as the window shows them.
     *
     * @param machines how many are set up
     * @param wanting  how many of those do not get everything that is on the card
     * @param endless  whether nothing is paid
     */
    public record Result(int machines, int wanting, boolean endless, List<PadSurvey.Cost> costs, List<Back> back) {
        public static final Result NOTHING = new Result(0, 0, false, List.of(), List.of());

        public static final StreamCodec<RegistryFriendlyByteBuf, Result> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Result::machines,
                ByteBufCodecs.VAR_INT, Result::wanting,
                ByteBufCodecs.BOOL, Result::endless,
                PadSurvey.Cost.STREAM_CODEC.apply(ByteBufCodecs.list()), Result::costs,
                Back.STREAM_CODEC.apply(ByteBufCodecs.list()), Result::back,
                Result::new);
    }

    /**
     * The machines of one kind that touch each other side to side, never diagonally, the clicked one first and then the nearest.
     *
     * @param machines the ones that are the player's to set
     * @param others   those on a network that is not theirs, and those where a right click is not theirs to make
     * @param foreign  how many of the others are the first
     * @param more     whether there are more of them than one press sets up
     */
    public record Touching(Block kind, List<BlockPos> machines, List<BlockPos> others, int foreign, boolean more) {
        public int refused() {
            return others.size() - foreign;
        }
    }

    private MachineSurvey() {
    }

    /** How many machines one press sets up. */
    public static int most() {
        return ServerConfig.valueOr(ServerConfig.CARD_MACHINES, 256);
    }

    /** Walks from machine to machine and asks for each whether it is this player's to set: once, as the window opens. */
    public static Touching around(ServerPlayer player, MachineConfigSnapshot card, BlockPos clicked, Direction face) {
        ServerLevel level = player.serverLevel();
        Block kind = level.getBlockState(clicked).getBlock();
        int most = most();
        List<BlockPos> machines = new ArrayList<>();
        List<BlockPos> others = new ArrayList<>();
        Set<BlockPos> found = new LinkedHashSet<>();
        Set<BlockPos> seen = new HashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        int foreign = 0;
        seen.add(clicked);
        queue.add(clicked);
        while (!queue.isEmpty()) {
            BlockPos at = queue.poll();
            BlockState state = LiveChunks.isThere(level, at) ? level.getBlockState(at) : null;
            if (state == null || !state.is(kind)) {
                continue;
            }
            BlockPos main = MachineBlock.mainPosOf(state, at);
            MachineBlockEntity machine = found.contains(main) ? null : LiveChunks.entityAt(level, main, MachineBlockEntity.class);
            if (machine != null) {
                if (found.size() >= most) {
                    return new Touching(kind, machines, others, foreign, true);
                }
                found.add(main);
                switch (ask(player, card, machine, face)) {
                    case MINE -> machines.add(main);
                    case FOREIGN -> {
                        foreign++;
                        others.add(main);
                    }
                    case REFUSED -> others.add(main);
                }
            }
            for (Direction side : Direction.values()) {
                BlockPos next = at.relative(side);
                if (seen.add(next)) {
                    queue.add(next);
                }
            }
        }
        return new Touching(kind, machines, others, foreign, false);
    }

    enum Whose {
        MINE, FOREIGN, REFUSED
    }

    /** Whether a machine is the player's to set: its network says so, and a right click there is theirs to make. */
    static Whose ask(ServerPlayer player, MachineConfigSnapshot card, MachineBlockEntity machine, Direction face) {
        if (!machine.mayBeSetBy(player) || machine instanceof EnergyInjectorBlockEntity injector && moves(card, injector)
                && !LinkNetworkManager.get(player.server).mayMove(injector, player)) {
            return Whose.FOREIGN;
        }
        return ConfigCardItem.mayTouch(player, machine.getBlockPos(), face) ? Whose.MINE : Whose.REFUSED;
    }

    private static boolean moves(MachineConfigSnapshot card, EnergyInjectorBlockEntity injector) {
        return card.network().filter(id -> !id.equals(injector.networkId())).isPresent();
    }

    /** One thing added up over the machines in their order. */
    private static final class Entry {
        private final ItemStack sample;
        private final long carried;
        private final long stored;
        /** Whether what comes out of one machine is there for the next. */
        private final boolean keeps;
        /** What the machines before this one left of it, with what came out of them. */
        private long left;
        private long asked;
        private long most;

        private Entry(ItemStack stack, PadSupply supply) {
            sample = stack.copyWithCount(1);
            carried = supply.carried(sample);
            stored = supply.stored(sample);
            keeps = supply.keeps(sample);
            left = carried + stored;
        }
    }

    private static Entry of(List<Entry> bill, ItemStack stack, PadSupply supply) {
        for (Entry entry : bill) {
            if (ItemStack.isSameItemSameComponents(entry.sample, stack)) {
                return entry;
            }
        }
        Entry entry = new Entry(stack, supply);
        bill.add(entry);
        return entry;
    }

    /** What the card takes for these machines, in their order, as they stand now. */
    public static Result of(ServerPlayer player, MachineConfigSnapshot card, List<BlockPos> machines, Supplier<@Nullable SystemStore> system) {
        ServerLevel level = player.serverLevel();
        LinkNetworkManager manager = LinkNetworkManager.get(level.getServer());
        PadSupply supply = PadSupply.forARun(player, system);
        UUID joins = card.network().filter(id -> manager.canAccess(id, player)).orElse(null);
        List<Entry> bill = new ArrayList<>();
        List<Back> back = new ArrayList<>();
        Set<UUID> provided = new HashSet<>();
        int wanting = 0;
        int count = 0;
        for (BlockPos pos : machines) {
            MachineBlockEntity machine = LiveChunks.entityAt(level, pos, MachineBlockEntity.class);
            if (machine == null) {
                continue;
            }
            count++;
            boolean whole = true;
            for (MachineFitting.Change change : MachineFitting.changes(card, machine, slot -> hasRoom(manager, machine, joins, provided))) {
                boolean came = true;
                if (!change.pays().isEmpty()) {
                    Entry entry = of(bill, change.pays(), supply);
                    int wanted = change.pays().getCount();
                    long got = supply.endless() ? wanted : Math.min(entry.left, wanted);
                    entry.asked += wanted;
                    entry.most = Math.max(entry.most, entry.asked);
                    whole &= got == wanted;
                    came = MachineFitting.isWorthIt(change, got);
                    entry.left -= came ? got : 0;
                }
                if (came && !change.back().isEmpty()) {
                    Entry entry = of(bill, change.back(), supply);
                    if (entry.keeps) {
                        entry.left += change.back().getCount();
                        entry.asked -= change.back().getCount();
                    }
                    add(back, change.back());
                }
            }
            if (!whole) {
                wanting++;
            }
        }
        List<PadSurvey.Cost> costs = bill.stream().filter(entry -> entry.most > 0)
                .map(entry -> new PadSurvey.Cost(entry.sample, (int) entry.most, entry.carried, entry.stored)).toList();
        return new Result(count, wanting, supply.endless(), costs, back.subList(0, Math.min(back.size(), MOST_BACK)));
    }

    /** Whether the network this injector will be on has nobody with the Unbound Link Card yet; asking takes the place. */
    private static boolean hasRoom(LinkNetworkManager manager, MachineBlockEntity machine, @Nullable UUID joins, Set<UUID> provided) {
        if (!(machine instanceof EnergyInjectorBlockEntity injector)) {
            return true;
        }
        UUID network = joins != null ? joins : injector.networkId();
        return network == null || !manager.hasOtherCard(network, injector.globalPos()) && provided.add(network);
    }

    private static void add(List<Back> back, ItemStack stack) {
        for (int index = 0; index < back.size(); index++) {
            Back entry = back.get(index);
            if (ItemStack.isSameItemSameComponents(entry.item(), stack)) {
                back.set(index, new Back(entry.item(), entry.count() + stack.getCount()));
                return;
            }
        }
        back.add(new Back(stack.copyWithCount(1), stack.getCount()));
    }
}
