package dev.symo.actualgenerators.logistics;

import dev.symo.actualgenerators.item.PadArea;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * What a Config Card's pad would do to one kind of block in its box, on the sides that are chosen: how many
 * pads fit and stand there, what the run takes, how much of that there is, and how many pads would be out of
 * reach afterwards. Worked out when its window opens, after a press that changes the choice, and when a run
 * is over; never per tick.
 *
 * @param place   the spots Place goes through: the free ones first, then the pads that are set up too
 * @param takeOff the spots Take Off goes through: pads on the card's network
 */
public record PadSurvey(Result result, List<PadSites.Site> place, List<PadSites.Site> takeOff) {
    /** One thing the run takes, over all its pads, and how many of it there are. */
    public record Cost(ItemStack item, int needed, long carried, long stored) {
        static final StreamCodec<RegistryFriendlyByteBuf, Cost> STREAM_CODEC = StreamCodec.composite(
                ItemStack.STREAM_CODEC, Cost::item,
                ByteBufCodecs.VAR_INT, Cost::needed,
                ByteBufCodecs.VAR_LONG, Cost::carried,
                ByteBufCodecs.VAR_LONG, Cost::stored,
                Cost::new);

        public boolean enough() {
            return carried + stored >= needed;
        }
    }

    /**
     * The numbers of it, as the window shows them.
     *
     * @param jobs       how many spots Place goes through
     * @param fresh      how many of those get a new pad
     * @param payable    how many of the jobs, in their order, what there is pays for
     * @param later      free spots past what one press does
     * @param most       how many pads one press does
     * @param standing   pads on these sides already
     * @param own        those of them on the card's network
     * @param blocked    blocks with no room for a pad on these sides
     * @param unloaded   blocks of the box, and spots beside it, in chunks that are not loaded
     * @param outOfReach pads of the card's network out of its reach with the new ones on it
     * @param endless    whether nothing is paid
     */
    public record Result(int jobs, int fresh, int payable, int later, int most, int standing, int own,
                         int blocked, int unloaded, int outOfReach, boolean endless, List<Cost> costs) {
        public static final Result NOTHING = new Result(0, 0, 0, 0, 0, 0, 0, 0, 0, 0, false, List.of());

        public static final StreamCodec<RegistryFriendlyByteBuf, Result> STREAM_CODEC = StreamCodec.of((buffer, result) -> {
            buffer.writeVarInt(result.jobs).writeVarInt(result.fresh).writeVarInt(result.payable);
            buffer.writeVarInt(result.later).writeVarInt(result.most);
            buffer.writeVarInt(result.standing).writeVarInt(result.own).writeVarInt(result.blocked);
            buffer.writeVarInt(result.unloaded).writeVarInt(result.outOfReach);
            buffer.writeBoolean(result.endless);
            Cost.STREAM_CODEC.apply(ByteBufCodecs.list()).encode(buffer, result.costs);
        }, buffer -> new Result(buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt(),
                buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt(),
                buffer.readVarInt(), buffer.readBoolean(),
                Cost.STREAM_CODEC.apply(ByteBufCodecs.list()).decode(buffer)));
    }

    /**
     * @param kind  the block the pads go on; null for none
     * @param sides a bit for each side, by {@link Direction#get3DDataValue()}
     * @param also  whether pads that stand there are set up like the card's too
     * @param link  the storage system the card is linked to, which pays before that of its network
     */
    public static PadSurvey of(ServerPlayer player, PadSites sites, PadSnapshot card, @Nullable CardLink link, @Nullable Block kind, int sides,
                               boolean also) {
        List<PadSites.Site> free = new ArrayList<>();
        List<PadSites.Site> pads = new ArrayList<>();
        int blocked = 0;
        int unloaded = sites.unloaded();
        for (Direction side : Direction.values()) {
            if (kind == null || (sides & 1 << side.get3DDataValue()) == 0) {
                continue;
            }
            PadSites.Side found = sites.side(kind, side);
            free.addAll(found.free());
            pads.addAll(found.pads());
            blocked += found.blocked();
            unloaded += found.unloaded();
        }
        ServerLevel level = player.serverLevel();
        LinkNetworkManager manager = LinkNetworkManager.get(level.getServer());
        UUID network = card.network().orElse(null);

        int most = PadArea.mostPads();
        List<PadSites.Site> own = pads.stream().filter(site -> {
            PadFace pad = site.pad(level);
            return pad != null && Objects.equals(pad.networkId(), network);
        }).toList();
        List<PadSites.Site> place = new ArrayList<>(free.subList(0, Math.min(free.size(), most)));
        int fresh = place.size();
        if (also) {
            place.addAll(pads.subList(0, Math.min(pads.size(), most - fresh)));
        }

        PadSupply supply = PadSupply.forARun(player, LinkedSystems.payingFor(player, link, manager.systemOf(network)));
        Bill bill = new Bill(card.parts(level.registryAccess()), supply);
        for (int index = 0; index < place.size(); index++) {
            PadFace pad = index < fresh ? null : place.get(index).pad(level);
            // One of somebody else's network is passed over by the run, and takes nothing.
            if (index < fresh || pad != null && manager.lets(pad, player)) {
                bill.add(pad);
            } else {
                bill.addNothing();
            }
        }
        int out = fresh == 0 ? 0 : manager.outOfReach(network, place.subList(0, fresh).stream()
                .map(site -> GlobalPos.of(level.dimension(), site.pos())).toList());
        return new PadSurvey(new Result(place.size(), fresh, bill.payable, free.size() - fresh, most, pads.size(), own.size(),
                blocked, unloaded, out, supply.endless(), bill.costs()), List.copyOf(place), List.copyOf(own.subList(0, Math.min(own.size(), most))));
    }

    /** The jobs of a run added up in their order, up to the first one that what there is does not pay for. */
    private static final class Bill {
        private final PadSnapshot.Parts parts;
        private final PadSupply supply;
        private final List<ItemStack> aNewPad;
        private final int[] needed;
        private final long[] carried;
        private final long[] stored;
        private boolean spent;
        private int payable;

        Bill(PadSnapshot.Parts parts, PadSupply supply) {
            this.parts = parts;
            this.supply = supply;
            // What a pad that stands already lacks is always some of what a new one takes.
            this.aNewPad = parts.ofANewPad();
            this.needed = new int[aNewPad.size()];
            this.carried = aNewPad.stream().mapToLong(supply::carried).toArray();
            this.stored = aNewPad.stream().mapToLong(supply::stored).toArray();
        }

        /** @param standing the pad that is set up, or null for a new one */
        void add(@Nullable PadFace standing) {
            for (ItemStack each : standing == null ? aNewPad : parts.lackedBy(standing)) {
                for (int index = 0; index < needed.length; index++) {
                    if (ItemStack.isSameItemSameComponents(each, aNewPad.get(index))) {
                        needed[index] += each.getCount();
                        spent |= !supply.endless() && needed[index] > carried[index] + stored[index];
                    }
                }
            }
            addNothing();
        }

        void addNothing() {
            if (!spent) {
                payable++;
            }
        }

        List<Cost> costs() {
            List<Cost> costs = new ArrayList<>();
            for (int index = 0; index < needed.length; index++) {
                if (needed[index] > 0) {
                    costs.add(new Cost(aNewPad.get(index).copyWithCount(1), needed[index], carried[index], stored[index]));
                }
            }
            return costs;
        }
    }
}
