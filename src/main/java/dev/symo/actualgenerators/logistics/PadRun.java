package dev.symo.actualgenerators.logistics;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.item.ConfigCardItem;
import dev.symo.actualgenerators.machine.AsPlayer;
import dev.symo.actualgenerators.machine.LiveChunks;
import dev.symo.actualgenerators.menu.PadAreaMenu;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * One press on Place or Take Off in the window of a Config Card's box: the pads go on, or come off, sixteen a
 * tick, each asked for as a hand's placing or breaking is ({@link AsPlayer}). One a player at a time; it goes
 * on with the window closed, and stops where the player leaves, where the next whole pad cannot be paid, or
 * when it is told to.
 *
 * <p>Cost: {@link #PADS_A_TICK} pads a tick while one runs, and nothing else. The network the pads join works
 * out its middle and tells its pads once a second and at the end ({@link LinkNetworkManager#quietly}).
 */
@EventBusSubscriber(modid = ActualGenerators.MODID)
public final class PadRun {
    /** As many blocks as Build lays a tick. */
    public static final int PADS_A_TICK = 16;

    public enum Job {
        PLACE, TAKE_OFF
    }

    /** What a run is at, or how it ended. */
    public enum End {
        RUNNING,
        DONE,
        /** The next whole pad cannot be paid. */
        SHORT,
        /** The player said so, or the card may not be used any more. */
        STOPPED,
        /** The player went to another dimension, died or logged off. */
        LEFT
    }

    /**
     * How far a run is, as its window and its last word say it.
     *
     * @param done    pads put on, or taken off
     * @param setUp   pads that stood already and were set up like the card's
     * @param refused spots that are not the player's to build in
     * @param foreign pads on a network that is not theirs
     * @param passed  spots that were not any more what they were when the box was looked at
     * @param lacked  what the next pad would have taken and nobody had, for {@link End#SHORT}
     */
    public record Tally(Job job, End end, int of, int done, int setUp, int refused, int foreign, int passed,
                        ItemStack lacked) {
        public static final StreamCodec<RegistryFriendlyByteBuf, Tally> STREAM_CODEC = StreamCodec.of((buffer, tally) -> {
            buffer.writeEnum(tally.job);
            buffer.writeEnum(tally.end);
            buffer.writeVarInt(tally.of).writeVarInt(tally.done).writeVarInt(tally.setUp);
            buffer.writeVarInt(tally.refused).writeVarInt(tally.foreign).writeVarInt(tally.passed);
            ItemStack.OPTIONAL_STREAM_CODEC.encode(buffer, tally.lacked);
        }, buffer -> new Tally(buffer.readEnum(Job.class), buffer.readEnum(End.class), buffer.readVarInt(), buffer.readVarInt(),
                buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt(),
                ItemStack.OPTIONAL_STREAM_CODEC.decode(buffer)));

        /** How many of its spots a run is through with. */
        public int through() {
            return done + setUp + refused + foreign + passed;
        }
    }

    private static final Map<UUID, PadRun> RUNS = new HashMap<>();

    private final ServerPlayer player;
    private final ServerLevel level;
    private final PadSnapshot card;
    private final PadSnapshot.Parts parts;
    private final List<ItemStack> takes;
    private final PadSupply supply;
    private final Job job;
    private final Block kind;
    private final List<PadSites.Site> sites;
    private int next;
    private Tally tally;

    private PadRun(ServerPlayer player, PadSnapshot card, @Nullable CardLink link, Job job, Block kind, List<PadSites.Site> sites) {
        this.player = player;
        this.level = player.serverLevel();
        this.card = card;
        this.parts = card.parts(level.registryAccess());
        this.takes = parts.ofANewPad();
        this.supply = PadSupply.forARun(player, LinkedSystems.payingFor(player, link, manager().systemOf(card.network().orElse(null))));
        this.job = job;
        this.kind = kind;
        this.sites = sites;
        this.tally = new Tally(job, End.RUNNING, sites.size(), 0, 0, 0, 0, 0, ItemStack.EMPTY);
    }

    /**
     * Starts one, unless the player has one going. The spots are done in their order: free ones get a pad, a
     * spot with a pad on it is set up like the card.
     *
     * @param link the storage system the card is linked to, which pays before that of its network
     * @param kind the block the spots are on: one that is another block by now is passed over
     */
    public static @Nullable PadRun start(ServerPlayer player, PadSnapshot card, @Nullable CardLink link, Job job, Block kind, List<PadSites.Site> sites) {
        if (sites.isEmpty() || of(player) != null) {
            return null;
        }
        PadRun run = new PadRun(player, card, link, job, kind, List.copyOf(sites));
        RUNS.put(player.getUUID(), run);
        return run;
    }

    /** The one this player has going. */
    public static @Nullable PadRun of(ServerPlayer player) {
        PadRun run = RUNS.get(player.getUUID());
        return run != null && run.player == player ? run : null;
    }

    public Tally tally() {
        return tally;
    }

    public void stop() {
        if (tally.end() == End.RUNNING) {
            end(End.STOPPED, ItemStack.EMPTY);
        }
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (!RUNS.isEmpty()) {
            new ArrayList<>(RUNS.values()).forEach(PadRun::tick);
        }
    }

    @SubscribeEvent
    public static void onServerStarted(ServerStartedEvent event) {
        LinkNetworkManager.get(event.getServer()).forgetVanished(event.getServer());
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        RUNS.clear();
    }

    private LinkNetworkManager manager() {
        return LinkNetworkManager.get(level.getServer());
    }

    private void tick() {
        if (player.isRemoved() || !player.isAlive() || player.serverLevel() != level) {
            end(End.LEFT, ItemStack.EMPTY);
            return;
        }
        LinkNetworkManager manager = manager();
        if (!card.mayBeUsedBy(player, manager) || card.network().filter(id -> !manager.exists(id)).isPresent()) {
            end(End.STOPPED, ItemStack.EMPTY);
            return;
        }
        int before = tally.done();
        BlockPos last = sites.get(next).pos();
        int until = Math.min(sites.size(), next + PADS_A_TICK);
        BlockPos[] at = {last};
        manager.quietly(() -> {
            while (next < until && tally.end() == End.RUNNING) {
                PadSites.Site site = sites.get(next);
                if (job == Job.PLACE) {
                    place(site);
                } else {
                    takeOff(site);
                }
                at[0] = site.pos();
                next++;
            }
        });
        if (tally.end() != End.RUNNING) {
            // It ended in there, where the network is not told yet.
            manager.settle(card.network().orElse(null));
        }
        if (tally.done() > before) {
            SoundType sound = ModBlocks.LOGIC_PAD.get().defaultBlockState().getSoundType(level, at[0], player);
            level.playSound(null, at[0], job == Job.PLACE ? sound.getPlaceSound() : sound.getBreakSound(),
                    SoundSource.BLOCKS, (sound.getVolume() + 1.0F) / 2.0F, sound.getPitch() * 0.8F);
        }
        if (tally.end() == End.RUNNING && next >= sites.size()) {
            end(End.DONE, ItemStack.EMPTY);
        }
    }

    private void end(End how, ItemStack lacked) {
        tally = new Tally(job, how, tally.of(), tally.done(), tally.setUp(), tally.refused(),
                tally.foreign(), tally.passed(), lacked);
        RUNS.remove(player.getUUID(), this);
        manager().settle(card.network().orElse(null));
        supply.news().tell();
        // The window the run was started in counts it, and the line over the hotbar lies behind that window.
        if (!player.hasDisconnected() && !(player.containerMenu instanceof PadAreaMenu)) {
            ConfigCardItem.say(player, ConfigCardItem.told(tally));
        }
    }

    private enum Went {
        DONE, SET_UP, REFUSED, FOREIGN, PASSED
    }

    private void count(Went went) {
        tally = new Tally(job, tally.end(), tally.of(), tally.done() + (went == Went.DONE ? 1 : 0),
                tally.setUp() + (went == Went.SET_UP ? 1 : 0), tally.refused() + (went == Went.REFUSED ? 1 : 0),
                tally.foreign() + (went == Went.FOREIGN ? 1 : 0), tally.passed() + (went == Went.PASSED ? 1 : 0), tally.lacked());
    }

    /** What of these the player and the system do not have, or nothing. */
    private Optional<ItemStack> lacking(List<ItemStack> wanted) {
        return wanted.stream().filter(each -> !supply.has(each, each.getCount())).findFirst();
    }

    private void place(PadSites.Site site) {
        // No click of the game's own comes before this, and only such a one is held back from a player in adventure mode.
        if (!player.mayBuild()) {
            count(Went.REFUSED);
            return;
        }
        PadSites.Spot spot = site.look(level);
        if (!LiveChunks.isThere(level, site.host()) || !level.getBlockState(site.host()).is(kind)
                || spot != PadSites.Spot.FREE && spot != PadSites.Spot.PAD) {
            count(Went.PASSED);
            return;
        }
        if (spot == PadSites.Spot.PAD) {
            setUp(site);
            return;
        }
        // Whole or not at all: a pad without its filter would move everything.
        Optional<ItemStack> lacked = lacking(takes);
        if (lacked.isPresent()) {
            end(End.SHORT, lacked.get());
            return;
        }
        BlockPos at = site.pos();
        BlockState wanted = ModBlocks.LOGIC_PAD.get().with(level, at, site.face());
        if (!AsPlayer.hasRoom(level, at, wanted)) {
            count(Went.PASSED);
            return;
        }
        if (!AsPlayer.place(level, player, at, wanted)) {
            count(Went.REFUSED);
            return;
        }
        PadFace pad = site.pad(level);
        if (pad == null) {
            // Whoever heard of the placing took it away again.
            count(Went.PASSED);
            return;
        }
        PadSupply.Paid paid = supply.paying(takes);
        if (!paid.lacked().isEmpty()) {
            // A system that said it would and did not: the pad that stands there by now is nobody's.
            off(at, site.face());
            end(End.SHORT, paid.lacked());
            return;
        }
        paid.take(new ItemStack(ModItems.LOGIC_PAD.get()), 1);
        pad.setPlacer(player.getUUID());
        card.applyTo(pad, paid, true, parts);
        paid.giveBackTheRest();
        count(Went.DONE);
    }

    /** The pad first, then its plate: a plate that goes with its pad still there drops it on the floor. */
    private void off(BlockPos at, Direction face) {
        if (level.getBlockEntity(at) instanceof LogicPadBlockEntity block) {
            block.removeFace(face);
        }
        level.setBlock(at, LogicPadBlock.without(level.getBlockState(at), face), Block.UPDATE_ALL);
    }

    /** A pad that stood there: only where its network is the player's to use, and a right-click there is theirs to make. */
    private void setUp(PadSites.Site site) {
        PadFace pad = site.pad(level);
        if (pad == null) {
            count(Went.PASSED);
            return;
        }
        if (!manager().lets(pad, player)) {
            count(Went.FOREIGN);
            return;
        }
        if (!ConfigCardItem.mayTouch(player, site.pos(), site.face())) {
            count(Went.REFUSED);
            return;
        }
        List<ItemStack> wanted = parts.lackedBy(pad);
        Optional<ItemStack> lacked = lacking(wanted);
        if (lacked.isPresent()) {
            end(End.SHORT, lacked.get());
            return;
        }
        PadSupply.Paid paid = supply.paying(wanted);
        if (!paid.lacked().isEmpty()) {
            end(End.SHORT, paid.lacked());
            return;
        }
        manager().forgetTheLost(pad, player);
        card.applyTo(pad, paid, true, parts);
        paid.giveBackTheRest();
        count(Went.SET_UP);
    }

    /**
     * Off comes a pad on the card's network and no other, with all it holds: into the inventory, the rest into
     * the system, the rest of that at the player's feet. A Filter that is still set as the card's comes back
     * blank, as it went in.
     */
    private void takeOff(PadSites.Site site) {
        PadFace pad = site.pad(level);
        if (pad == null || !Objects.equals(pad.networkId(), card.network().orElse(null))) {
            count(Went.PASSED);
            return;
        }
        BlockPos at = site.pos();
        AsPlayer.Break asked = AsPlayer.breaking(level, player, at, level.getBlockState(at));
        pad = site.pad(level);
        if (asked == AsPlayer.Break.REFUSED) {
            count(Went.REFUSED);
            return;
        }
        if (asked == AsPlayer.Break.GONE || pad == null) {
            count(Went.PASSED);
            return;
        }
        for (ItemStack held : pad.blank()) {
            supply.giveBack(parts.asPaid(held));
        }
        if (!supply.endless()) {
            supply.giveBack(new ItemStack(ModItems.LOGIC_PAD.get()));
        }
        off(at, site.face());
        count(Went.DONE);
    }
}
