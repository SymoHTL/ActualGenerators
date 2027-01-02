package dev.symo.actualgenerators.logistics;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.machine.LiveChunks;
import dev.symo.actualgenerators.machine.MachineTier;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.menu.WindowAnswer;
import dev.symo.actualgenerators.stats.Counting;
import io.netty.buffer.ByteBuf;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectRBTreeMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectSortedMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.SectionPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.GameProfileCache;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Every Logic Pad network on the server, and the thing that actually moves anything.
 *
 * <p>A network is made by a player, has a name, and is the thing pads and injectors join. Its
 * centre is the mean position of its pads, moved every time one joins or leaves, and a pad has to
 * be within its own reach of that centre to take part. The name and the centre are copied onto
 * every pad on the network as they change, which is what the client draws.
 *
 * <p>Pads do not tick; networks do, and only the ones with something to do. A network with no
 * sending pad never runs at all; a sender that moved nothing is tried more and more seldom
 * until an event wakes its network. Placing, breaking, configuring or powering a pad, or a neighbour of one
 * changing, is such an event.
 *
 * <p>A network is sixteen channels, XNet's way: each channel carries any set of items, fluids,
 * energy and redstone for every pad on the network, and each pad says per channel and kind
 * whether it sends on it, receives on it, or stays out. A fresh network carries nothing on any of
 * them until told. Redstone is the odd one: nothing is moved, a level is read at one end and put
 * out at the other, and it costs no FE ({@link #runSignals}).
 *
 * <p>Every sending pad has its own clock: an Amount it carries per send and a Delay it waits
 * between sends. A pass runs the senders whose wait is over and the network then sleeps until the
 * next one is due, so the rate a player set is the rate a player gets, and the server does the
 * arithmetic exactly as often as the pads asked for and no more.
 *
 * <p>Moving things wirelessly costs FE, and that FE comes from the Energy Injectors on the network.
 * A network with no injector, or with empty ones, moves nothing.
 */
@EventBusSubscriber(modid = ActualGenerators.MODID)
public class LinkNetworkManager extends SavedData {
    private static final String NAME = ActualGenerators.MODID + "_link_networks";
    /** The game writes a chunk no more often than this either. */
    private static final int WRITTEN_AT_MOST_EVERY = 200;

    private static final String KEY_NETWORKS = "Networks";
    private static final String KEY_ID = "Id";
    private static final String KEY_NAME = "Name";
    private static final String KEY_HOME = "Home";
    private static final String KEY_COLOUR = "Colour";
    private static final String KEY_PADS = "Pads";
    private static final String KEY_INJECTORS = "Injectors";
    private static final String KEY_RANGE = "Range";
    private static final String KEY_UNBOUND = "Unbound";
    private static final String KEY_CHANNELS = "Channels";
    private static final String KEY_DIMENSION = "Dim";
    private static final String KEY_X = "X";
    private static final String KEY_Y = "Y";
    private static final String KEY_Z = "Z";
    private static final String KEY_FACE = "Face";
    /** The kinds a pad has a card on for, a byte a channel; not there in a save from before 2026-12-28. */
    private static final String KEY_CARDS = "Cards";
    private static final String KEY_OWNER = "Owner";
    private static final String KEY_OWNER_NAME = "OwnerName";
    /** Public. A network set to a team says so under a key of its own, and this one stays false. */
    private static final String KEY_SHARED = "Shared";
    private static final String KEY_TEAM = "Team";
    private static final String KEY_MEMBERS = "Members";
    private static final String KEY_LABELS = "Labels";
    private static final String KEY_LABEL_TIERS = "LabelTiers";
    private static final String KEY_LABELS_DELETED = "LabelsDeleted";
    /** A label is a word or two on a pad line, not a sentence. */
    public static final int MAX_LABEL_LENGTH = 24;

    public static final int MAX_NAME_LENGTH = 24;
    /** A player's name out of a save. The game's own have 16 signs; one that fits into no packet would throw whoever is shown it off the server. */
    private static final int LONGEST_PLAYER_NAME = 64;

    /** How many labels a network remembers before it forgets one that nothing wears ({@link #keepLabel}). */
    public static final int MOST_LABELS = 256;
    /** What the labels on all of one player's networks may weigh together: a few hundred with the largest Filters there are. */
    public static final int MOST_LABELLED = 16 << 20;
    /** How many networks with nothing on them one player may have. */
    public static final int MOST_EMPTY_NETWORKS = 100;
    /** How many players may be invited to one network. */
    public static final int MOST_INVITED = 256;

    /** A time that does not come: what waits for it waits for nothing. */
    private static final long NEVER_DUE = Long.MAX_VALUE;

    private static final SavedData.Factory<LinkNetworkManager> FACTORY =
            new SavedData.Factory<>(LinkNetworkManager::new, LinkNetworkManager::load, null);

    private final Map<UUID, Network> networks = new HashMap<>();
    /** Networks something stands on that this list does not know: told of once. */
    private final Set<UUID> lost = new HashSet<>();
    /** Whether the list is to be written before the autosave ({@link #changedForThePads}), and when it last was, in the server's ticks. */
    private boolean hasNew;
    private int writtenAt = -WRITTEN_AT_MOST_EVERY;
    /** How many times any network was woken; each waking takes the next number. Never saved. */
    private long wakings;
    /** The networks by the game time of the tick each is next looked at in; see {@link #lookAt}. */
    private final Long2ObjectSortedMap<List<Network>> due = new Long2ObjectRBTreeMap<>();
    /** One on with every tick that looks at networks, and the game time of the last. */
    private long round;
    private long lastTick;
    /** What the settings of labels say that were read in this tick, by the very same settings ({@link #partsOf}). Never saved. */
    private final Map<CompoundTag, PadSnapshot.Parts> labelsRead = new IdentityHashMap<>();
    /** What the pushes of this tick have found out, by who pushes; emptied every tick, which is what ends them. */
    private final Map<Pusher, WholePush.Round> rounds = new HashMap<>();
    /** How often a pad of any network has changed since the game was started: whatever was found before is out of date. */
    private static long touches;

    /** A block that hands patterns to the pads on it, or one side of it. */
    private record Pusher(GlobalPos at, @Nullable Direction through) {
    }
    /** The {@link ServerConfig#generation()} the kept lists were sorted by. Never saved. */
    private int sortedBy = -1;
    /** Whether pads are coming and going in {@link #quietly}. Never saved, and never left on. */
    private boolean quiet;
    /** How often the pads of a network hear of its middle while a run puts pads on it or takes them off. */
    public static final int SETTLE_TICKS = 20;
    /**
     * Pads a network tells of its middle in one tick before it puts the next time off by {@link #SETTLE_TICKS}: a thousand that go in
     * one tick (an explosion, a command) would each have every other one looked up and told.
     */
    public static final int TOLD_A_TICK = 512;
    private @Nullable MinecraftServer server;
    /** Who has a name being looked up on the internet right now ({@link #invite(UUID, Player, String, Runnable)}). */
    private final Set<UUID> lookingUp = new HashSet<>();
    /** The names each of them typed since: looked up one after the other, {@link #MOST_WAITING} of them. */
    private final Map<UUID, Deque<Runnable>> lookUpNext = new HashMap<>();
    private static final int MOST_WAITING = 16;
    /** Somebody changed teams since the last tick ({@link #teamsChanged}). */
    private static volatile boolean teamsMoved;

    /** What the picker shows for one network. */
    public record Summary(UUID id, String name, int colour, int pads, int injectors, Access access) {
        public static final StreamCodec<ByteBuf, Summary> STREAM_CODEC = StreamCodec.composite(
                UUIDUtil.STREAM_CODEC, Summary::id,
                ByteBufCodecs.STRING_UTF8, Summary::name,
                ByteBufCodecs.INT, Summary::colour,
                ByteBufCodecs.VAR_INT, Summary::pads,
                ByteBufCodecs.VAR_INT, Summary::injectors,
                Access.STREAM_CODEC, Summary::access,
                Summary::new);
    }

    /**
     * Whose a network is, as a window shows it. An empty owner name is nobody's; {@code mine} is
     * whether the player asking may run it (its owner, or an operator).
     */
    public record Access(String ownerName, Sharing sharing, boolean mine) {
        public static final StreamCodec<ByteBuf, Access> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, Access::ownerName,
                Sharing.STREAM_CODEC, Access::sharing,
                ByteBufCodecs.BOOL, Access::mine,
                Access::new);
    }

    /** One invited player, by id and the name they had when invited. */
    public record Member(UUID id, String name) {
        public static final StreamCodec<ByteBuf, Member> STREAM_CODEC = StreamCodec.composite(
                UUIDUtil.STREAM_CODEC, Member::id,
                ByteBufCodecs.STRING_UTF8, Member::name,
                Member::new);
    }

    /**
     * What a pad has not of the label it wears: the filter slots it lacks a Filter in ({@link PadSnapshot#lackedBy}),
     * and whether its tier is another one than the label's.
     */
    private record Lacks(long filters, boolean tier) {
        private static final Lacks NOTHING = new Lacks(0, false);
    }

    /** The pads that lack something of one label, and how many lack what: every open window asks every tick. */
    private static final class Lacking {
        private final Map<PadRef, Lacks> pads = new HashMap<>();
        private int filters;
        private int tiers;

        void note(PadRef pad, Lacks lacks) {
            count(lacks.equals(Lacks.NOTHING) ? pads.remove(pad) : pads.put(pad, lacks), -1);
            count(lacks, 1);
        }

        private void count(@Nullable Lacks lacks, int by) {
            if (lacks != null) {
                filters += lacks.filters != 0 ? by : 0;
                tiers += lacks.tier ? by : 0;
            }
        }
    }

    /** One network: its name, who is on it, what its channels carry, where its centre is, and when it last did anything. */
    private static final class Network {
        /** See {@link #pads}. */
        private static final byte[] UNSEEN = new byte[0];
        private final UUID id;
        private String name = "";
        /** RGB without alpha. */
        private int colour;
        /** Who made it; null for one nobody made, which is everyone's. */
        private @Nullable UUID owner;
        private String ownerName = "";
        /** Who else may use it. A network is its maker's alone until they say otherwise. */
        private Sharing sharing = Sharing.PRIVATE;
        /** The players the owner let in, by id, with the name they had at the time. */
        private final Map<UUID, String> members = new LinkedHashMap<>();
        private ResourceKey<Level> home = Level.OVERWORLD;
        private Vec3 center = Vec3.ZERO;
        /**
         * Every pad on it, loaded or not, in the order they joined, with the kinds it has a card on for by channel
         * ({@link PadFace#cardsOn()}): what the network's channels carry is the sum of these. {@link #UNSEEN} for a pad
         * of a save from before they were written down that nobody has loaded since.
         */
        private final Map<PadRef, byte[]> pads = new LinkedHashMap<>();
        /** How many of them are {@link #UNSEEN}. */
        private int unseen;
        /**
         * The pads in loaded chunks, looked up once and kept until one joins, leaves, loads or
         * unloads: a push into a pad asks for them every time, and three hundred chunk lookups
         * per hopper item added up.
         */
        private @Nullable List<PadFace> loaded;
        /**
         * When the pads of a run over many machines ({@link #quietly}) are told where the middle is
         * now; 0 while there is nothing to tell. Never saved: a pad that loads asks for itself.
         */
        private long settleAt;
        /** The tick it last told its pads of its middle in, and how many it has told in it. */
        private long toldAt = -1;
        private int told;
        /**
         * Every link holding a receiver list sorted for this network ({@link PadChannel#receivers()}). They live, as the
         * lists of senders do ({@link ChannelSettings#senders}), until a pad changes, comes or goes, and a pass then
         * costs its senders' sends and nothing else.
         */
        private final List<PadChannel> cachers = new ArrayList<>();
        private final Set<GlobalPos> injectors = new LinkedHashSet<>();
        /**
         * What each injector is fitted with, by where it stands, saved with it: an injector whose
         * chunk is away still lends its range upgrades and its card, so the reach does not shrink
         * every time somebody walks off.
         */
        private final Map<GlobalPos, LinkReach> fittings = new HashMap<>();
        /** The best of {@link #fittings}: the reach of every pad on the network. */
        private LinkReach reach = LinkReach.NONE;
        /** The settings every label stands for, by label: what a pad wearing one takes when it joins or loads. */
        private final Map<String, CompoundTag> labels = new LinkedHashMap<>();
        /** What {@link #labels} weigh together, as the game measures a tag. Never saved: worked out as they are read. */
        private long labelled;
        /**
         * The tier every label stands for, by label; not there for one that says nothing of tiers:
         * every label from before 2026-12-28, and one whose pads never had any. {@link
         * MachineTier#NONE} is a label a hand took the tier out of. Beside the settings and not in
         * them: a tier is moved by a hand on a tier ({@link #publishTier}), and by no other change.
         */
        private final Map<String, MachineTier> tiers = new HashMap<>();
        /**
         * The labels deleted last, the oldest first, each with the number its deletion had. A pad
         * knows how many there were when it took its label ({@link PadFace#labelSince}), so one that
         * was away meanwhile is told from one that took a label of that name afterwards.
         */
        private final Map<String, Integer> deleted = new LinkedHashMap<>();
        private int deletions;
        /**
         * The pads wearing a label that still lack one of its filters or have another tier than it,
         * by label: nobody had a blank Filter or the upgrade for them when it went out. Worked out
         * and never saved: a pad says so again when it joins or its chunk loads ({@link #adoptLabel}).
         */
        private final Map<String, Lacking> lacking = new HashMap<>();
        /** The injectors in loaded chunks, kept like {@link #loaded}. */
        private @Nullable List<EnergyInjectorBlockEntity> loadedInjectors;
        /** The chunks it has something in, and which of them were there; made with the lists above, see {@link #followChunks}. */
        private @Nullable List<ChunkSeen> chunks;
        /** Whether pads or injectors came or went since {@link #chunks} was made. */
        private boolean chunksStale;
        private int chunksSeenAt;
        /** Null for a channel nobody has a card on or gave a name: read through {@link #channel}, written through {@link #used}. */
        private final @Nullable ChannelSettings[] channels = new ChannelSettings[PadFace.CHANNELS];
        private long nextPassAt;
        /** The tick it waits for in {@link #due}: nobody looks at it before that. {@link #NEVER_DUE} while it waits for none. */
        private long waitsFor = NEVER_DUE;
        /** The {@link #round} it was last looked at in. */
        private long lookedAtIn = -1;
        /** The channels that carry anything, and the ones that carry redstone, a bit a channel, while {@link #summedUp}. */
        private int carrying;
        private int signals;
        private boolean summedUp;
        /** The soonest any of its senders is tried again, found during the last pass. */
        private long nextDueAt;
        /** Which waking this network last had: a sender lying quiet since before it is tried again. */
        private long woken;
        /** Whether any pad put a redstone level out last pass, so a pass that finds none still clears them. */
        private boolean signalling;
        /** What it moves, written down while somebody looks and never saved. */
        private final Counting<NetworkLedger> counting = new Counting<>(NetworkLedger::new);

        Network(UUID id) {
            this.id = id;
        }

        /**
         * The pad is on the record with these cards on.
         *
         * @return what the record had of it: null for a pad it did not know
         */
        byte @Nullable [] note(PadRef pad, byte[] cards) {
            byte[] had = pads.put(pad, cards);
            count(cards, 1);
            count(had, -1);
            return had;
        }

        void strike(PadRef pad) {
            count(pads.remove(pad), -1);
        }

        private void count(byte @Nullable [] cards, int by) {
            summedUp = false;
            if (cards == UNSEEN) {
                unseen += by;
                if (unseen == 0) {
                    forgetBefore();
                }
            } else if (cards != null) {
                for (int channel = 0; channel < cards.length; channel++) {
                    if (cards[channel] != 0) {
                        used(channel).count(cards[channel], by);
                    }
                }
            }
        }

        /** What a channel let its pads move in a save of before: as long as a pad of it was not looked at, that save's word. */
        int carried(int channel) {
            return unseen > 0 ? channel(channel).before() : channel(channel).kinds();
        }

        /** The channels that carry anything, a bit a channel: a pass goes over those and not over all of them. */
        int carrying() {
            sumUp();
            return carrying;
        }

        /** The channels that carry redstone, a bit a channel. */
        int signals() {
            sumUp();
            return signals;
        }

        private void sumUp() {
            if (summedUp) {
                return;
            }
            carrying = 0;
            signals = 0;
            for (int index = 0; index < channels.length; index++) {
                carrying |= channel(index).carriesAnything() ? 1 << index : 0;
                signals |= channel(index).carries(TransferKind.REDSTONE) ? 1 << index : 0;
            }
            summedUp = true;
        }

        /** Every pad's cards are known: what an older save let the channels carry says nothing more. */
        void forgetBefore() {
            summedUp = false;
            for (ChannelSettings settings : channels) {
                if (settings != null) {
                    settings.forgetBefore();
                }
            }
        }

        void putLabel(String label, CompoundTag settings) {
            dropLabel(label);
            labels.put(label, settings);
            labelled += settings.sizeInBytes();
        }

        /** @return what it weighed */
        int dropLabel(String label) {
            CompoundTag stood = labels.remove(label);
            int weighed = stood == null ? 0 : stood.sizeInBytes();
            labelled -= weighed;
            return weighed;
        }

        /** The label is no more, with all that was known of it. */
        void forgetLabel(String label) {
            dropLabel(label);
            tiers.remove(label);
            lacking.remove(label);
        }

        void deletedLabel(String label, int number) {
            deleted.remove(label);
            deleted.put(label, number);
            deletions = number;
            if (deleted.size() > MOST_LABELS) {
                deleted.remove(deleted.keySet().iterator().next());
            }
        }

        Lacks lacks(String label, PadRef pad) {
            Lacking lackers = lacking.get(label);
            return lackers == null ? Lacks.NOTHING : lackers.pads.getOrDefault(pad, Lacks.NOTHING);
        }

        void note(String label, PadRef pad, Lacks lacks) {
            Lacking lackers = lacking.get(label);
            if (lackers == null) {
                if (lacks.equals(Lacks.NOTHING)) {
                    return;
                }
                lackers = new Lacking();
                lacking.put(label, lackers);
            }
            lackers.note(pad, lacks);
            if (lackers.pads.isEmpty()) {
                lacking.remove(label);
            }
        }

        boolean hasAnotherTier(String label, PadFace face) {
            MachineTier tier = tiers.get(label);
            return tier != null && tier != face.tier();
        }

        /** A pad came or went: the loaded list is stale, and everything sorted from it. */
        void changed() {
            loaded = null;
            loadedInjectors = null;
            chunksStale = true;
            touch();
        }

        /** A pad's switches, numbers, upgrades or redstone moved: every list sorted from them is stale. */
        void touch() {
            touches++;
            for (ChannelSettings settings : channels) {
                if (settings != null) {
                    settings.forgetPads();
                }
            }
            for (PadChannel link : cachers) {
                link.setReceivers(null);
            }
            cachers.clear();
        }

        /** Whether one pad may send or receive on one channel moved: the lists of that channel and kind are stale, no other. */
        void touch(int channel, TransferKind kind) {
            touches++;
            channel(channel).forgetPads(kind);
            cachers.removeIf(link -> {
                if (link.index() != channel || link.kind() != kind) {
                    return false;
                }
                link.setReceivers(null);
                return true;
            });
        }

        /** A number for every network, channel and kind, the same after every load: in which group of pads those of it rest. */
        int own(int channel, TransferKind kind) {
            return Mth.murmurHash3Mixer((id.hashCode() * 31 + channel) * 31 + kind.ordinal()) / PadChannel.GROUP_TICKS * PadChannel.GROUP_TICKS;
        }

        /** What a channel is set to, to look at. */
        ChannelSettings channel(int index) {
            ChannelSettings settings = channels[Math.floorMod(index, channels.length)];
            return settings == null ? ChannelSettings.BLANK : settings;
        }

        /** The same to change something on. */
        ChannelSettings used(int index) {
            int at = Math.floorMod(index, channels.length);
            ChannelSettings settings = channels[at];
            if (settings == null) {
                settings = new ChannelSettings();
                channels[at] = settings;
            }
            return settings;
        }
    }

    public static LinkNetworkManager get(MinecraftServer server) {
        LinkNetworkManager manager = server.overworld().getDataStorage().computeIfAbsent(FACTORY, NAME);
        manager.server = server;
        return manager;
    }

    // ------------------------------------------------------------------ networks

    /** The network with this id, or null: there is none, or whoever asks is on none. */
    private @Nullable Network of(@Nullable UUID id) {
        return id == null ? null : networks.get(id);
    }

    /** Makes an empty network nobody owns, centred nowhere until something joins. */
    public UUID create(String name, ResourceKey<Level> home) {
        return create(name, home, null);
    }

    /** Makes an empty network owned by the player who named it, and private to them until shared. */
    public UUID create(String name, ResourceKey<Level> home, @Nullable Player owner) {
        UUID id = UUID.randomUUID();
        Network network = new Network(id);
        network.name = cleanName(name, id);
        network.colour = defaultColour(id);
        network.home = home;
        if (owner != null) {
            network.owner = owner.getUUID();
            network.ownerName = owner.getGameProfile().getName();
        }
        networks.put(id, network);
        lookAt(network, 0);
        changedForThePads();
        return id;
    }

    /**
     * What a pad out of a save is measured by was changed: that there is such a network, who is let onto it, which labels it has.
     * A pad loaded with an older list would come off its network for good, or make the label anew after what it has itself.
     */
    private void changedForThePads() {
        setDirty();
        hasNew = true;
    }

    /**
     * Writes the list down soon after such a change, and does not wait for the autosave: a chunk is saved within seconds,
     * and a server that was killed minutes later came back with sixty pads on a network nobody had heard of.
     */
    private void writeDownWhatIsNew(MinecraftServer server) {
        if (hasNew && server.getTickCount() - writtenAt >= WRITTEN_AT_MOST_EVERY && !server.overworld().noSave) {
            hasNew = false;
            writtenAt = server.getTickCount();
            server.overworld().getDataStorage().save();
        }
    }

    /**
     * Whether the player has as many networks with nothing on them as anybody may: a network is kept
     * until its owner deletes it, so without an end to them a client could fill the save.
     */
    public boolean hasTooManyEmpty(UUID owner) {
        int empty = 0;
        for (Network network : networks.values()) {
            if (owner.equals(network.owner) && network.pads.isEmpty() && network.injectors.isEmpty()) {
                empty++;
            }
        }
        return empty >= MOST_EMPTY_NETWORKS;
    }

    private String cleanName(String name, UUID id) {
        String clean = WrittenName.of(name, MAX_NAME_LENGTH);
        return clean.isEmpty() ? "Network " + (networks.size() + 1) : clean;
    }

    public boolean exists(@Nullable UUID id) {
        return id != null && networks.containsKey(id);
    }

    public String networkName(@Nullable UUID id) {
        Network network = of(id);
        return network == null ? "" : network.name;
    }

    public Vec3 center(@Nullable UUID id) {
        Network network = of(id);
        return network == null ? Vec3.ZERO : network.center;
    }

    public ResourceKey<Level> home(@Nullable UUID id) {
        Network network = of(id);
        return network == null ? Level.OVERWORLD : network.home;
    }

    /** The network's colour, RGB without alpha; zero for no such network. */
    public int colour(@Nullable UUID id) {
        Network network = of(id);
        return network == null ? 0 : network.colour;
    }

    /** Paints a network. The colour is what the overlay, the picker and every window show for it. */
    public void setColour(@Nullable UUID id, int rgb) {
        Network network = of(id);
        if (network == null) {
            return;
        }
        network.colour = rgb & 0xFFFFFF;
        setDirty();
        broadcast(network);
    }

    /**
     * Calls a network something else; its owner's call. Everything on it stays as it is: a pad, a
     * card and a tool know a network by its id. A name of nothing but blanks and codes is no name.
     */
    public boolean rename(@Nullable UUID id, Player by, String name) {
        Network network = of(id);
        if (network == null || !owns(network, by) || WrittenName.of(name, MAX_NAME_LENGTH).isEmpty()) {
            return false;
        }
        network.name = cleanName(name, id);
        setDirty();
        broadcast(network);
        return true;
    }

    /** A colour out of the id, so a network is told apart before anyone has picked one for it. */
    public static int defaultColour(UUID id) {
        return Mth.hsvToRgb((id.hashCode() & 0xFFFF) / 65536.0F, 0.65F, 1.0F) & 0xFFFFFF;
    }

    /** Every network there is, by name, for the picker. */
    public List<Summary> summaries() {
        return list(null);
    }

    /** The networks a player may use, by name, for their picker, each saying whether it is theirs to run. */
    public List<Summary> summaries(Player viewer) {
        return list(viewer);
    }

    private List<Summary> list(@Nullable Player viewer) {
        List<Summary> found = new ArrayList<>(networks.size());
        for (Map.Entry<UUID, Network> entry : networks.entrySet()) {
            Network network = entry.getValue();
            if (viewer != null && !admits(network, viewer)) {
                continue;
            }
            found.add(new Summary(entry.getKey(), network.name, network.colour, network.pads.size(), network.injectors.size(),
                    new Access(network.ownerName, shown(network), viewer != null && owns(network, viewer))));
        }
        found.sort(Comparator.comparing((Summary summary) -> summary.name().toLowerCase(Locale.ROOT))
                .thenComparing(summary -> summary.id().toString()));
        return found;
    }

    // ------------------------------------------------------------------ the overview

    /**
     * What the overview window says over its lists, or null for a network that is not there. The
     * pads are asked for one by one ({@link #overviewPad}) and the injectors apart.
     */
    public @Nullable NetworkOverview overview(@Nullable UUID id) {
        Network network = of(id);
        if (network == null) {
            return null;
        }
        // Strikes the pads that are gone from the record, so the count is of what the list shows.
        loadedPads(network);
        List<NetworkOverview.Channel> channels = new ArrayList<>();
        for (int channel = 0; channel < PadFace.CHANNELS; channel++) {
            ChannelSettings settings = network.channel(channel);
            if (settings.carriesAnything()) {
                channels.add(new NetworkOverview.Channel(channel, settings.kinds(), settings.name()));
            }
        }
        return new NetworkOverview(id, network.name, network.colour, new Access(network.ownerName, shown(network), false),
                network.home, network.center, network.reach, network.pads.size(), network.injectors.size(), channels);
    }

    /** Every pad on the network's record, loaded or not, in the order they joined. */
    public Set<PadRef> pads(@Nullable UUID id) {
        Network network = of(id);
        return network == null ? Set.of() : Collections.unmodifiableSet(network.pads.keySet());
    }

    /**
     * One pad as the overview lists it, or null when it is not on the network. What a pad does is
     * read off a loaded one only: an unloaded pad is a position and a face and nothing else.
     */
    public @Nullable NetworkOverview.Pad overviewPad(@Nullable UUID id, PadRef ref) {
        Network network = of(id);
        if (network == null || !network.pads.containsKey(ref)) {
            return null;
        }
        PadFace face = loadedPad(ref);
        if (face == null) {
            return NetworkOverview.Pad.away(ref);
        }
        if (!network.id.equals(face.networkId())) {
            return null;
        }
        List<NetworkOverview.Link> links = new ArrayList<>();
        for (int channel = 0; channel < PadFace.CHANNELS; channel++) {
            for (TransferKind kind : TransferKind.listed()) {
                PadChannel link = face.linkIfSet(channel, kind);
                if (link != null && link.participates()) {
                    links.add(new NetworkOverview.Link(channel, kind,
                            link.extractEnabled(), link.insertEnabled(), link.pushEnabled()));
                }
            }
        }
        SystemStore system = face.targetSystem();
        return new NetworkOverview.Pad(ref.at(), ref.face(), true, face.inReach(), face.paused(), system != null && !system.on(),
                face.standsOn(), links, face.label());
    }

    /** The pad at a place the record names, or null while its chunk is away. */
    public @Nullable PadFace loadedPad(PadRef ref) {
        ServerLevel level = server == null ? null : server.getLevel(ref.at().dimension());
        return level == null ? null : PadFace.at(level, ref.at().pos(), ref.face());
    }

    /** Every injector on the record, with what it holds and pays while it is loaded. */
    public List<NetworkOverview.Injector> overviewInjectors(@Nullable UUID id) {
        Network network = of(id);
        if (network == null) {
            return List.of();
        }
        Map<GlobalPos, EnergyInjectorBlockEntity> loaded = new HashMap<>();
        loadedInjectors(network).forEach(injector -> loaded.put(injector.globalPos(), injector));
        List<NetworkOverview.Injector> injectors = new ArrayList<>(network.injectors.size());
        for (GlobalPos at : network.injectors) {
            EnergyInjectorBlockEntity found = loaded.get(at);
            injectors.add(found == null
                    ? new NetworkOverview.Injector(at, false, 0, 0, 0)
                    : new NetworkOverview.Injector(at, true, found.energyStorage().stored(), found.energyStorage().capacity(),
                            found.paidOverTheLastSecond()));
        }
        return injectors;
    }

    /** What the network's loaded injectors hold between them: nothing but energy and redstone moves without any. */
    public long power(@Nullable UUID id) {
        Network network = of(id);
        return network == null ? 0 : new PowerBank(loadedInjectors(network)).available();
    }

    /** Whether the injectors can pay for the least of a kind that a send may carry: with less they hold something and still move nothing. */
    public boolean pays(@Nullable UUID id, TransferKind kind) {
        return LinkTransfer.pays(kind, power(id));
    }

    /**
     * What the network moves, written down from now on for as long as somebody keeps asking: an open
     * window asks every tick ({@link Counting}). Null for a network that is not there.
     */
    public @Nullable NetworkLedger watch(@Nullable UUID id) {
        Network network = of(id);
        return network == null || server == null ? null : network.counting.watch(server.overworld().getGameTime());
    }

    /** Where a move over the network is written down, or null while nobody watches. */
    @Nullable NetworkLedger ledger(@Nullable UUID id) {
        Network network = of(id);
        return network == null || server == null ? null : network.counting.open(server.overworld().getGameTime());
    }

    // ------------------------------------------------------------------ whose it is

    /** The maker, or an operator: a server's admins run every network, so an owner who left leaves nothing stuck. */
    private static boolean owns(Network network, Player player) {
        return network.owner == null || network.owner.equals(player.getUUID()) || player.hasPermissions(2);
    }

    private static boolean admits(Network network, Player player) {
        return network.sharing == Sharing.PUBLIC || knows(network, player);
    }

    /** Whether somebody let the player in by name or by team. Whoever is only on a Public network is a visitor there. */
    private static boolean knows(Network network, Player player) {
        return owns(network, player) || isLetIn(network, player.getUUID());
    }

    /**
     * Whether this player may take an injector off its network or to another one. What it holds charges the tools of whoever's
     * network it is on ({@link #injectorsFor}), so a visitor on a Public network moves the ones they placed and no other.
     */
    public boolean mayMove(EnergyInjectorBlockEntity injector, Player player) {
        Network network = of(injector.networkId());
        return network == null || knows(network, player) || player.getUUID().equals(injector.placer());
    }

    /** The owner let this player in, by name or with their team. */
    private static boolean isLetIn(Network network, UUID player) {
        return network.members.containsKey(player) || network.sharing == Sharing.TEAM && Teams.together(network.owner, player);
    }

    /**
     * The injectors that charge what this player holds: there, in the player's own dimension, on a network the player made or
     * was let into, and with the player standing where a pad of that network would be in reach. The networks the player made
     * come first. Not somebody else's Public one, nor one nobody made, nor an operator's say over all of them: that would be
     * somebody else's power. A network without a pad has no middle, so there the reach is measured from the injector.
     *
     * <p>A walk over the networks, for whoever asks once a second and not once a tick.
     */
    public List<EnergyInjectorBlockEntity> injectorsFor(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        UUID id = player.getUUID();
        List<EnergyInjectorBlockEntity> found = new ArrayList<>();
        int own = 0;
        for (Network network : networks.values()) {
            boolean made = id.equals(network.owner);
            if (network.injectors.isEmpty() || !made && !isLetIn(network, id)
                    || !network.pads.isEmpty() && !network.reach.reaches(level.dimension(), player.position(), network.home, network.center)) {
                continue;
            }
            for (EnergyInjectorBlockEntity injector : loadedInjectors(network)) {
                BlockPos at = injector.getBlockPos();
                if (injector.getLevel() != level || !LiveChunks.isInside(level, SectionPos.blockToSectionCoord(at.getX()), SectionPos.blockToSectionCoord(at.getZ()))
                        || network.pads.isEmpty() && !network.reach.reaches(level.dimension(), player.position(), level.dimension(), at.getCenter())) {
                    continue;
                }
                found.add(made ? own++ : found.size(), injector);
            }
        }
        return found;
    }

    /**
     * The same question of a player who is not here: whoever placed a pad. Operators are not known
     * by id. While nobody can say who is in whose team, a team's network keeps every pad it has:
     * the mod that knows may be away for one start, and the pads would be gone for good.
     */
    private static boolean admitsId(Network network, @Nullable UUID player) {
        return admitsId(network, network.owner, network.sharing, player);
    }

    /** The same if the network were this one's and shared like this. */
    private static boolean admitsId(Network network, @Nullable UUID owner, Sharing sharing, @Nullable UUID player) {
        return player == null || sharing == Sharing.PUBLIC || owner == null || owner.equals(player)
                || network.members.containsKey(player)
                || sharing == Sharing.TEAM && (Teams.unknown() || Teams.together(owner, player));
    }

    /** What the windows say of it. */
    private static Sharing shown(Network network) {
        return network.sharing.seen(Teams.exist());
    }

    /** Whether the player made the network. One nobody made is everyone's to run. */
    public boolean isOwner(@Nullable UUID id, Player player) {
        Network network = of(id);
        return network != null && owns(network, player);
    }

    /** Whether the player may put a block on the network and change what its channels carry. */
    public boolean canAccess(@Nullable UUID id, Player player) {
        Network network = of(id);
        return network != null && admits(network, player);
    }

    /**
     * Whether a player may use a block on a network at all: open its window, click in it, put it
     * on or off a network. Nothing on an unlinked block is anyone's yet. A refusal tells the
     * player why on the action bar. Breaking the block is never refused here: that is a claim
     * mod's job.
     */
    public static boolean admits(ServerPlayer player, @Nullable UUID networkId) {
        if (networkId == null || get(player.serverLevel().getServer()).canAccess(networkId, player)) {
            return true;
        }
        player.displayClientMessage(Component.translatable("gui.actualgenerators.link.no_access"), true);
        return false;
    }

    /** The same for a pad, and what a player does to one is asked here: see {@link #forgetTheLost(PadFace, Player)}. */
    public static boolean admits(ServerPlayer player, PadFace face) {
        get(player.serverLevel().getServer()).forgetTheLost(face, player);
        return admits(player, face.networkId());
    }

    /** The same for an Energy Injector. */
    public static boolean admits(ServerPlayer player, EnergyInjectorBlockEntity injector) {
        get(player.serverLevel().getServer()).forgetTheLost(injector, player);
        return admits(player, injector.networkId());
    }

    /**
     * Whether the player may use this pad, without a word to them where they may not. It changes nothing, since a window that only
     * counts what stands somewhere asks it too: who then does something to the pad says so ({@link #forgetTheLost(PadFace, Player)}).
     */
    public boolean lets(PadFace face, Player player) {
        return lets(face.networkId(), face.placer(), player);
    }

    /** The same for an Energy Injector. */
    public boolean lets(EnergyInjectorBlockEntity injector, Player player) {
        return lets(injector.networkId(), injector.placer(), player);
    }

    private boolean lets(@Nullable UUID id, @Nullable UUID placer, Player player) {
        return id == null || (isLost(id) ? isTheirs(placer, player) : canAccess(id, player));
    }

    /**
     * A pad on a network that is not in the list (the list was lost, or is older than the chunk) keeps its network, so that all
     * is as it was once the right list is back. It does nothing meanwhile and nobody gets at it, but the player who placed
     * it, their team and an operator: for them it is a pad on no network from the first click on. Gate {@code
     * SavedNetworkTests.aPadWhoseNetworkIsNotInTheListWaitsForIt}.
     */
    public void forgetTheLost(PadFace face, Player player) {
        if (isLost(face.networkId()) && isTheirs(face.placer(), player)) {
            boolean switched = face.leaveSwitchesBehind(null);
            face.setNetworkId(null);
            if (switched) {
                face.changed();
            }
        }
    }

    private void forgetTheLost(EnergyInjectorBlockEntity injector, Player player) {
        if (isLost(injector.networkId()) && isTheirs(injector.placer(), player)) {
            injector.setNetworkId(null);
        }
    }

    private boolean isLost(@Nullable UUID id) {
        return id != null && !networks.containsKey(id);
    }

    private static boolean isTheirs(@Nullable UUID placer, Player player) {
        return placer == null || placer.equals(player.getUUID()) || player.hasPermissions(2) || Teams.together(placer, player.getUUID());
    }

    /** One line a network, and not one a pad. */
    private void tellOfALost(UUID id, String name, GlobalPos at) {
        if (lost.add(id)) {
            ActualGenerators.LOGGER.warn("The network \"{}\" ({}) of what stands at {} is not in this world's list. It waits for it: if the list"
                    + " (data/{}.dat) was lost, put it back from a backup.", name, id, at, NAME);
        }
    }

    /** Makes a network nobody owns the player's, and private to them: the way in for the old ones. */
    public boolean claim(@Nullable UUID id, Player player) {
        Network network = of(id);
        if (network == null || network.owner != null) {
            return false;
        }
        network.owner = player.getUUID();
        network.ownerName = player.getGameProfile().getName();
        // An old one was open to all: whoever is no friend of its new owner goes, and may be asked in again.
        network.sharing = Sharing.PRIVATE;
        evict(network);
        changedForThePads();
        return true;
    }

    /** Who else may use the network, as a window shows it; private for no such network. */
    public Sharing sharing(@Nullable UUID id) {
        Network network = of(id);
        return network == null ? Sharing.PRIVATE : shown(network);
    }

    /**
     * Opens the network to the owner's team or to everyone, or closes it again; the owner's call.
     * The pads of whoever it no longer lets on come off. To a team only where there are teams.
     */
    public boolean share(@Nullable UUID id, Player by, Sharing sharing) {
        Network network = of(id);
        if (network == null || !owns(network, by) || sharing != sharing.seen(Teams.exist())) {
            return false;
        }
        network.sharing = sharing;
        evict(network);
        changedForThePads();
        return true;
    }

    /** Whether pads or injectors would come off the network with this one of {@link #share}'s choices. */
    public boolean sharingTakesOff(@Nullable UUID id, Sharing sharing) {
        Network network = of(id);
        return network != null && network.owner != null && sharing.compareTo(network.sharing) < 0
                && takesOff(network, network.owner, sharing);
    }

    /** The same for a network nobody owns once it is the player's ({@link #claim}). */
    public boolean claimTakesOff(@Nullable UUID id, Player player) {
        Network network = of(id);
        return network != null && network.owner == null && takesOff(network, player.getUUID(), Sharing.PRIVATE);
    }

    /** What {@link #evict} would find. One in a chunk that is away says whose it is once it loads, so it counts as somebody else's. */
    private boolean takesOff(Network network, UUID owner, Sharing sharing) {
        if (sharing == Sharing.PUBLIC) {
            return false;
        }
        List<PadFace> pads = loadedPads(network);
        List<EnergyInjectorBlockEntity> injectors = loadedInjectors(network);
        return pads.size() < network.pads.size() || injectors.size() < network.injectors.size()
                || pads.stream().anyMatch(face -> !admitsId(network, owner, sharing, face.placer()))
                || injectors.stream().anyMatch(injector -> !admitsId(network, owner, sharing, injector.placer()));
    }

    /**
     * Somebody is in another team now, or a team is gone: with the next tick, once the mod that
     * says so is done with it, every team's network looks at whose pads it has.
     */
    public static void teamsChanged() {
        teamsMoved = true;
    }

    private void followTeams() {
        for (Network network : networks.values()) {
            if (network.sharing == Sharing.TEAM) {
                evict(network);
            }
        }
    }

    /** Lets a player onto the network; the owner's call, and the owner needs no letting. */
    public boolean invite(@Nullable UUID id, Player by, UUID member, String memberName) {
        Network network = of(id);
        if (network == null || !owns(network, by) || member.equals(network.owner)
                || !network.members.containsKey(member) && takesNobodyMore(id)) {
            return false;
        }
        network.members.put(member, memberName);
        changedForThePads();
        return true;
    }

    /** Whether as many players are invited to the network as it remembers. */
    public boolean takesNobodyMore(@Nullable UUID id) {
        Network network = of(id);
        return network != null && network.members.size() >= MOST_INVITED;
    }

    /**
     * Lets a player onto the network by name: one who is online, or one the server has met
     * before. A name it has never seen is looked up the way the whitelist would, which asks a server
     * on the internet: only for somebody who may invite, off the server's own thread, and one name a
     * player at a time.
     *
     * @param letIn hears on the server's thread whether somebody was: nobody is of that name, or it is the owner's own
     */
    public void invite(@Nullable UUID id, Player by, String name, Consumer<Boolean> letIn) {
        Network network = of(id);
        String wanted = name.strip();
        if (server == null || wanted.isEmpty() || network == null || !owns(network, by)) {
            return;
        }
        for (ServerPlayer online : server.getPlayerList().getPlayers()) {
            if (online.getGameProfile().getName().equalsIgnoreCase(wanted)) {
                letIn.accept(invite(id, by, online.getUUID(), online.getGameProfile().getName()));
                return;
            }
        }
        GameProfileCache cache = server.getProfileCache();
        if (cache == null) {
            letIn.accept(false);
            return;
        }
        if (!lookingUp.add(by.getUUID())) {
            // The name before this one is looked up still, and its answer comes first.
            Deque<Runnable> waiting = lookUpNext.computeIfAbsent(by.getUUID(), any -> new ArrayDeque<>());
            if (waiting.size() < MOST_WAITING) {
                waiting.add(() -> invite(id, by, name, letIn));
            }
            return;
        }
        cache.getAsync(wanted).whenCompleteAsync((profile, failed) -> {
            lookingUp.remove(by.getUUID());
            letIn.accept(failed == null && profile.isPresent() && invite(id, by, profile.get().getId(), profile.get().getName()));
            // One found among who is online is answered at once, and the one behind it is next.
            Deque<Runnable> waiting = lookUpNext.getOrDefault(by.getUUID(), new ArrayDeque<>());
            while (!waiting.isEmpty() && !lookingUp.contains(by.getUUID())) {
                waiting.poll().run();
            }
            if (waiting.isEmpty()) {
                lookUpNext.remove(by.getUUID());
            }
        }, server);
    }

    /** Takes a player off the network again, and their pads with them; the owner's call. */
    public boolean removeMember(@Nullable UUID id, Player by, UUID member) {
        Network network = of(id);
        if (network == null || !owns(network, by) || network.members.remove(member) == null) {
            return false;
        }
        evict(network);
        changedForThePads();
        return true;
    }

    /**
     * Whether this player can be given the network beside what is theirs: nobody is asked before they are handed one, and
     * the bounds on empty networks and on labels hold for what one was given as for what one made.
     */
    public boolean canBeHanded(@Nullable UUID id, UUID heir) {
        Network network = of(id);
        if (network == null || hasTooManyEmpty(heir)) {
            return false;
        }
        long labelled = network.labelled;
        for (Network each : networks.values()) {
            labelled += heir.equals(each.owner) ? each.labelled : 0;
        }
        return labelled <= MOST_LABELLED;
    }

    /** Hands the network to one of the invited; the owner's call, and the old owner stays invited. */
    public boolean transfer(@Nullable UUID id, Player by, UUID newOwner) {
        Network network = of(id);
        if (network == null || !owns(network, by) || !network.members.containsKey(newOwner) || !canBeHanded(id, newOwner)) {
            return false;
        }
        String newName = network.members.remove(newOwner);
        if (network.owner != null) {
            network.members.put(network.owner, network.ownerName);
        }
        network.owner = newOwner;
        network.ownerName = newName;
        evict(network);
        changedForThePads();
        return true;
    }

    /**
     * Takes every loaded pad and injector placed by someone the network no longer admits off it.
     * The ones in chunks that are away go when they load ({@link #refresh}); one nobody placed
     * (from before pads remembered) stays.
     */
    private void evict(Network network) {
        // Each pad that goes would tell every pad that stays: once, at the end.
        quietly(() -> {
            for (PadFace face : loadedPads(network)) {
                if (!admitsId(network, face.placer())) {
                    leave(face);
                }
            }
            for (EnergyInjectorBlockEntity injector : loadedInjectors(network)) {
                if (!admitsId(network, injector.placer())) {
                    leaveInjector(injector);
                }
            }
        });
        if (network.settleAt != 0) {
            tellOfTheMiddle(network);
        }
    }

    /** Who the owner let onto the network, in the order they were let on. */
    public List<Member> members(@Nullable UUID id) {
        Network network = of(id);
        if (network == null) {
            return List.of();
        }
        List<Member> found = new ArrayList<>(network.members.size());
        for (Map.Entry<UUID, String> entry : network.members.entrySet()) {
            found.add(new Member(entry.getKey(), entry.getValue()));
        }
        return found;
    }

    // ------------------------------------------------------------------ membership

    /**
     * Puts a pad on a network, leaving whatever it was on before.
     *
     * @param id the network to join, or null to make a fresh one
     * @return the network the pad is now on, or null if there is no such network
     */
    public @Nullable UUID join(PadFace face, @Nullable UUID id) {
        if (id != null && !networks.containsKey(id)) {
            return null;
        }
        if (id != null && id.equals(face.networkId())) {
            return id;
        }
        leave(face);
        UUID joined = id != null ? id : create("", dimensionOf(face));
        Network network = networks.get(joined);
        // The pad first: one on the network's record that says it is on another is struck off it.
        face.setNetworkId(joined);
        network.note(face.ref(), face.cardsOn());
        network.changed();
        recenter(network);
        // Told already, unless the others are to hear of it later.
        face.setNetworkInfo(network.name, network.colour, network.home, network.center, network.reach);
        face.setLabelSince(network.deletions);
        adoptLabel(network, face);
        setDirty();
        wake(joined);
        return joined;
    }

    /** {@link #join(PadFace, UUID)} at a player's word, which may make the pad theirs ({@link #whose}). */
    public @Nullable UUID join(PadFace face, @Nullable UUID id, @Nullable Player by) {
        UUID joined = join(face, id);
        if (joined != null && by != null) {
            face.setPlacer(whose(of(joined), face.placer(), by));
        }
        return joined;
    }

    /** {@link #joinInjector(EnergyInjectorBlockEntity, UUID)} at a player's word, as {@link #join(PadFace, UUID, Player)}. */
    public @Nullable UUID joinInjector(EnergyInjectorBlockEntity injector, @Nullable UUID id, @Nullable Player by) {
        UUID joined = joinInjector(injector, id);
        if (joined != null && by != null) {
            injector.setPlacer(whose(of(joined), injector.placer(), by));
        }
        return joined;
    }

    /** Whose a block is that a player lays: theirs. A copy brings its network along, and laying it links it there, at an operator's word too. */
    UUID whoseCopy(@Nullable UUID id, Player layer) {
        Network network = of(id);
        UUID whose = network != null && mayLay(network, layer) ? whose(network, null, layer) : null;
        return whose != null ? whose : layer.getUUID();
    }

    /**
     * Whether a copy that a player lays may be on the network it brings along: where they could link it by hand. What keeps the pads
     * a team's network has ({@link #admitsId}) lets nobody's new ones on. One whose network is not in the list waits for it.
     */
    boolean takesACopy(@Nullable UUID id, Player layer) {
        Network network = of(id);
        return network == null || mayLay(network, layer);
    }

    /** An operator's word is for what they do by hand, and not for what others put into a machine they set down. */
    private static boolean mayLay(Network network, Player layer) {
        return layer.isFakePlayer()
                ? network.sharing == Sharing.PUBLIC || network.owner == null || network.owner.equals(layer.getUUID()) || isLetIn(network, layer.getUUID())
                : admits(network, layer);
    }

    /**
     * Whose a block is from the moment a player links it. It stays its placer's where the network lets them in. One that
     * nobody placed (a builder's gadget or a command set it), or somebody the network does not let in, is the player's who
     * linked it: the network asks whose a block is at every load and drops a stranger's. An operator who was not let in
     * either acts for the owner.
     */
    private static @Nullable UUID whose(Network network, @Nullable UUID placer, Player by) {
        if (placer != null && admitsId(network, placer)) {
            return placer;
        }
        return admitsId(network, by.getUUID()) ? by.getUUID() : network.owner;
    }

    /**
     * A pad that stood where data was loaded over it is gone: it is off its network, unless the
     * pad in its place is on the same one.
     */
    void replaced(PadFace old, @Nullable PadFace by) {
        UUID id = old.networkId();
        Network network = of(id);
        if (network == null || (by != null && id.equals(by.networkId()))) {
            return;
        }
        network.strike(old.ref());
        forgetLacking(network, old.ref());
        network.changed();
        recenter(network);
        setDirty();
    }

    /** The same of an injector that other data was loaded into, with the network it was on before. */
    void replacedInjector(EnergyInjectorBlockEntity injector, @Nullable UUID before) {
        Network network = of(before);
        if (network == null || before.equals(injector.networkId())) {
            return;
        }
        network.injectors.remove(injector.globalPos());
        network.changed();
        fit(network, injector.globalPos(), null);
        setDirty();
    }

    private static ResourceKey<Level> dimensionOf(PadFace face) {
        Level level = face.level();
        return level == null ? Level.OVERWORLD : level.dimension();
    }

    public void leave(PadFace face) {
        UUID id = face.networkId();
        if (id == null) {
            return;
        }
        Network network = networks.get(id);
        face.setNetworkId(null);
        if (network != null) {
            network.strike(face.ref());
            forgetLacking(network, face.ref());
            network.changed();
            recenter(network);
        }
        setDirty();
    }

    /** Same two operations for the block that pays for the traffic. */
    public @Nullable UUID joinInjector(EnergyInjectorBlockEntity injector, @Nullable UUID id) {
        if (id != null && !networks.containsKey(id)) {
            return null;
        }
        leaveInjector(injector);
        UUID joined = id != null ? id : create("", injector.globalPos().dimension());
        Network network = networks.get(joined);
        injector.setNetworkId(joined);
        network.injectors.add(injector.globalPos());
        network.changed();
        injector.setNetworkInfo(network.name, network.colour);
        fit(network, injector.globalPos(), injector.fitting());
        setDirty();
        wake(joined);
        return joined;
    }

    public void leaveInjector(EnergyInjectorBlockEntity injector) {
        UUID id = injector.networkId();
        if (id == null) {
            return;
        }
        Network network = networks.get(id);
        if (network != null) {
            network.injectors.remove(injector.globalPos());
            network.changed();
            fit(network, injector.globalPos(), null);
        }
        injector.setNetworkId(null);
        setDirty();
    }

    /**
     * Forgets a network, with its channels, colour, labels and members: the owner's call from the
     * picker, and only once nothing is on it. Nothing forgets a network on its own: one whose last
     * pad left keeps its setup for the next pad, since a network is a thing a player made and named.
     */
    public boolean delete(@Nullable UUID id, Player player) {
        Network network = of(id);
        if (network == null || !owns(network, player) || !network.pads.isEmpty() || !network.injectors.isEmpty()) {
            return false;
        }
        networks.remove(id);
        network.waitsFor = Long.MIN_VALUE;
        if (networks.isEmpty()) {
            // With no network left nothing ticks, so nobody would come by to pass over this one.
            due.clear();
        }
        setDirty();
        return true;
    }

    /**
     * What stood in a dimension this world no longer has is off its networks: nothing there will ever load
     * and say so, and a network that counts it can not be deleted. Where the dimension comes back, its pads
     * do too ({@link #refresh(PadFace)}).
     */
    public void forgetVanished(MinecraftServer server) {
        for (Network network : networks.values()) {
            boolean gone = false;
            for (PadRef pad : List.copyOf(network.pads.keySet())) {
                if (server.getLevel(pad.at().dimension()) == null) {
                    network.strike(pad);
                    forgetLacking(network, pad);
                    gone = true;
                }
            }
            for (GlobalPos at : List.copyOf(network.injectors)) {
                if (server.getLevel(at.dimension()) == null) {
                    network.injectors.remove(at);
                    fit(network, at, null);
                    gone = true;
                }
            }
            if (gone) {
                network.changed();
                recenter(network);
                setDirty();
            }
        }
    }

    /**
     * A pad that has just been loaded catches up on what its network is called and where its
     * centre is now, in case both moved while its chunk was away.
     */
    public void refresh(PadFace face) {
        UUID id = face.networkId();
        if (id == null) {
            return;
        }
        Network network = networks.get(id);
        if (network == null) {
            // It gives no redstone meanwhile: no pass will ever take its level back. Its cards stay as an older version left them,
            // since what they may do is its network's to say.
            face.setSignalOut(0);
            tellOfALost(id, face.networkName(), face.ref().at());
            return;
        }
        if (face.leaveSwitchesBehind(network::carried)) {
            face.changed();
        }
        // Placed by someone the network stopped admitting while this chunk was away: off it now.
        if (!admitsId(network, face.placer())) {
            leave(face);
            return;
        }
        byte[] cards = face.cardsOn();
        byte[] had = network.note(face.ref(), cards);
        boolean moved = had == null;
        if (!Arrays.equals(had, cards)) {
            setDirty();
        }
        network.changed();
        if (moved) {
            // A pad the network did not know at this spot: one that came here with what it held
            // (a gadget's paste, a clone, a block carried off and set down). It stays on its
            // network, and the network's centre is where its pads are now.
            recenter(network);
            wake(id);
        }
        face.setNetworkInfo(network.name, network.colour, network.home, network.center, network.reach);
        if (network.deleted.getOrDefault(face.label(), 0) > face.labelSince()) {
            face.setLabel("");
        }
        // Of a save that is older than the pad: the next deletion is news to it all the same.
        face.setLabelSince(Math.min(face.labelSince(), network.deletions));
        adoptLabel(network, face);
        if (face.signalOut() > 0) {
            // It went away giving redstone, and the channel may carry none any more: a pass has to look.
            network.signalling = true;
        }
    }

    /** A pad's chunk is going away, or the pad is: its network's loaded list is stale. */
    public void unloaded(PadFace face) {
        Network network = of(face.networkId());
        if (network != null) {
            network.changed();
        }
    }

    /** Same for an injector. */
    public void unloadedInjector(EnergyInjectorBlockEntity injector) {
        Network network = of(injector.networkId());
        if (network != null) {
            network.changed();
        }
    }

    /** Same for an injector coming back into a loaded chunk. */
    public void refreshInjector(EnergyInjectorBlockEntity injector) {
        UUID id = injector.networkId();
        if (id == null) {
            return;
        }
        Network network = networks.get(id);
        if (network == null) {
            tellOfALost(id, injector.networkName(), injector.globalPos());
            return;
        }
        if (!admitsId(network, injector.placer())) {
            leaveInjector(injector);
            return;
        }
        boolean moved = network.injectors.add(injector.globalPos());
        network.changed();
        if (moved) {
            setDirty();
            wakeNow(network);
        }
        injector.setNetworkInfo(network.name, network.colour);
        fit(network, injector.globalPos(), injector.fitting());
    }

    /** An injector's range upgrades or card went in or came out: its network's reach follows. */
    public void refitted(EnergyInjectorBlockEntity injector) {
        Network network = of(injector.networkId());
        if (network != null && network.injectors.contains(injector.globalPos())) {
            fit(network, injector.globalPos(), injector.fitting());
        }
    }

    /** Whether an injector on the network, other than the one standing at {@code except}, holds the card. */
    public boolean hasOtherCard(@Nullable UUID id, GlobalPos except) {
        Network network = of(id);
        if (network == null) {
            return false;
        }
        for (Map.Entry<GlobalPos, LinkReach> entry : network.fittings.entrySet()) {
            if (entry.getValue().unbound() && !entry.getKey().equals(except)) {
                return true;
            }
        }
        return false;
    }

    /** How far the network's pads reach: the best its injectors are fitted with. */
    public LinkReach reach(@Nullable UUID id) {
        Network network = of(id);
        return network == null ? LinkReach.NONE : network.reach;
    }

    /**
     * Writes down what the injector at {@code at} is fitted with (null: it left), and when that
     * changes the network's reach, tells every loaded pad and runs a pass, since a pad that was
     * out of reach may be in it now.
     */
    private void fit(Network network, GlobalPos at, @Nullable LinkReach fitting) {
        LinkReach before = fitting == null ? network.fittings.remove(at) : network.fittings.put(at, fitting);
        if (Objects.equals(before, fitting)) {
            return;
        }
        setDirty();
        LinkReach reach = LinkReach.NONE;
        for (LinkReach each : network.fittings.values()) {
            reach = reach.best(each);
        }
        if (!reach.equals(network.reach)) {
            network.reach = reach;
            network.touch();
            broadcast(network);
            wakeNow(network);
        }
    }

    /** Its pads are others now: its middle is worked out and told, at once or, where many come and go, once for all of them. */
    private void recenter(Network network) {
        if (server != null) {
            long now = server.overworld().getGameTime();
            if (network.toldAt != now) {
                network.toldAt = now;
                network.told = 0;
            }
            if (quiet || network.told >= TOLD_A_TICK) {
                if (network.settleAt == 0) {
                    network.settleAt = now + SETTLE_TICKS;
                    lookAt(network, network.settleAt);
                }
                return;
            }
            network.told += network.pads.size();
        }
        tellOfTheMiddle(network);
    }

    /**
     * Recomputes the centre and tells every loaded pad and injector on the network about it. Who is in reach
     * of it is sorted into the kept lists: they go with the old one, for a pass may have come between the pads
     * and this where it was put off ({@link #recenter}).
     */
    private void tellOfTheMiddle(Network network) {
        network.settleAt = 0;
        ResourceKey<Level> home = network.home;
        Vec3 center = network.center;
        computeCenter(network);
        if (!network.home.equals(home) || !network.center.equals(center)) {
            network.touch();
            wakeNow(network);
        }
        broadcast(network);
    }

    /**
     * Pads that come and go in here do not each make every other pad hear of it: the network works out its
     * middle and tells its pads once in {@link #SETTLE_TICKS}, and at the end when it is asked to
     * ({@link #settle}). Two thousand pads set up one by one would otherwise be told two thousand times.
     */
    public void quietly(Runnable pads) {
        boolean before = quiet;
        quiet = true;
        try {
            pads.run();
        } finally {
            quiet = before;
        }
    }

    /** What {@link #quietly} put off is said now. */
    public void settle(@Nullable UUID id) {
        Network network = of(id);
        if (network != null && network.settleAt != 0) {
            tellOfTheMiddle(network);
        }
    }

    /** Every loaded pad and injector hears the network's name, colour and centre. */
    private void broadcast(Network network) {
        for (PadFace face : loadedPads(network)) {
            face.setNetworkInfo(network.name, network.colour, network.home, network.center, network.reach);
        }
        for (EnergyInjectorBlockEntity injector : loadedInjectors(network)) {
            injector.setNetworkInfo(network.name, network.colour);
        }
    }

    /**
     * The centre is the mean of the pads in the network's home dimension, and home is wherever
     * most of its pads are. Injectors do not pull on it: they pay for the network, they are not
     * part of its reach.
     */
    private static void computeCenter(Network network) {
        Middle middle = middle(network.home, network.pads.keySet().stream().map(PadRef::at).toList());
        network.home = middle.home();
        network.center = middle.center();
    }

    /** Where a network is at home, and the middle of its pads there. */
    private record Middle(ResourceKey<Level> home, Vec3 center) {
    }

    private static Middle middle(ResourceKey<Level> home, List<GlobalPos> pads) {
        Map<ResourceKey<Level>, Integer> counts = new HashMap<>();
        for (GlobalPos pad : pads) {
            counts.merge(pad.dimension(), 1, Integer::sum);
        }
        int best = counts.getOrDefault(home, 0);
        for (Map.Entry<ResourceKey<Level>, Integer> entry : counts.entrySet()) {
            if (entry.getValue() > best) {
                best = entry.getValue();
                home = entry.getKey();
            }
        }
        double x = 0;
        double y = 0;
        double z = 0;
        int counted = 0;
        for (GlobalPos pad : pads) {
            if (pad.dimension().equals(home)) {
                BlockPos pos = pad.pos();
                x += pos.getX() + 0.5;
                y += pos.getY() + 0.5;
                z += pos.getZ() + 0.5;
                counted++;
            }
        }
        return new Middle(home, counted == 0 ? Vec3.ZERO : new Vec3(x / counted, y / counted, z / counted));
    }

    /**
     * How many of a network's pads would be out of reach with these on it as well, old ones and new ones:
     * reach is measured from the middle of all of them, so pads somewhere else move it away from the rest.
     */
    public int outOfReach(@Nullable UUID id, List<GlobalPos> more) {
        Network network = of(id);
        if (network == null) {
            return 0;
        }
        List<GlobalPos> pads = new ArrayList<>(network.pads.size() + more.size());
        network.pads.keySet().forEach(pad -> pads.add(pad.at()));
        pads.addAll(more);
        Middle middle = middle(network.home, pads);
        int out = 0;
        for (GlobalPos pad : pads) {
            if (!network.reach.reaches(pad.dimension(), Vec3.atCenterOf(pad.pos()), middle.home(), middle.center())) {
                out++;
            }
        }
        return out;
    }

    /**
     * The ME or Refined Storage system one of this network's pads stands on a way into, for a run over many
     * machines to be paid out of: looked for once, and asked for anew every time, whether its pad is still on this
     * network too. One that is off is passed over for the next. Never one of a Public network: anybody may hold a
     * card of that one.
     */
    Supplier<@Nullable SystemStore> systemOf(@Nullable UUID id) {
        Network network = of(id);
        if (network == null || !SystemStores.present()) {
            return () -> null;
        }
        for (PadFace face : loadedPads(network)) {
            SystemStore system = face.targetSystem();
            if (system != null && system.on()) {
                return () -> network.sharing != Sharing.PUBLIC && face.stands() && network.id.equals(face.networkId()) ? face.targetSystem() : null;
            }
        }
        return () -> null;
    }

    /** Brings the next pass forward. Cheap enough to call from any event that might matter. */
    public void wake(@Nullable UUID id) {
        Network network = of(id);
        if (network != null) {
            wakeNow(network);
        }
    }

    /**
     * The next tick is a pass, and on it every sender whose Delay is over is tried, the ones lying
     * quiet after a try that moved nothing included: a number of its own for every waking, so a
     * pad that changes networks never takes the old one's for the new one's.
     */
    private void wakeNow(Network network) {
        network.nextPassAt = 0;
        network.woken = ++wakings;
        lookAt(network, 0);
    }

    /**
     * A pad's switches, numbers, filters, upgrades or redstone changed: the lists the network
     * sorted from them are dropped, and a pass is due. A neighbour merely changing wakes the
     * network ({@link #wake}) without that, or a redstone clock next to a pad would have every
     * sender re-sorting three hundred receivers every tick.
     */
    void padChanged(PadFace face) {
        Network network = of(face.networkId());
        if (network != null) {
            // Only of a pad on the record: one that is being taken off it, or was not yet looked at, is not put on it here.
            byte[] cards = face.cardsOn();
            byte[] had = network.pads.get(face.ref());
            if (had != null && had != Network.UNSEEN && !Arrays.equals(had, cards)) {
                network.note(face.ref(), cards);
                setDirty();
            }
            network.touch();
            wakeNow(network);
        }
    }

    /** Redstone let one pad's link run, or stopped it: its channel is sorted again and no other. */
    void linkRuns(@Nullable UUID id, int channel, TransferKind kind) {
        Network network = of(id);
        if (network != null) {
            network.touch(channel, kind);
            wakeNow(network);
        }
    }

    // ------------------------------------------------------------------ labels

    /**
     * Writes a label's settings down. A network that has {@link #MOST_LABELS} of them forgets one no
     * loaded pad wears for a new one; a pad in a chunk that is away brings its label back with it.
     * The same for the {@link #MOST_LABELLED} all the labels of one player may weigh. Where that is
     * full of labels that are worn, nothing changes: this one stands for what it stood for, and no
     * other was forgotten for it.
     *
     * @return whether the label stands for these settings now
     */
    private boolean keepLabel(Network network, String label, CompoundTag settings) {
        CompoundTag stood = network.labels.get(label);
        int weighed = stood == null ? 0 : stood.sizeInBytes();
        long room = MOST_LABELLED + weighed - settings.sizeInBytes();
        for (Network each : networks.values()) {
            room -= Objects.equals(each.owner, network.owner) ? each.labelled : 0;
        }
        int tooMany = network.labels.size() + (stood == null ? 1 : 0) - MOST_LABELS;
        List<String> forgotten = new ArrayList<>();
        if (tooMany > 0 || room < 0) {
            Set<String> worn = new HashSet<>();
            worn.add(label);
            for (PadFace face : loadedPads(network)) {
                worn.add(face.label());
            }
            for (Map.Entry<String, CompoundTag> each : network.labels.entrySet()) {
                if (forgotten.size() >= tooMany && room >= 0) {
                    break;
                }
                if (!worn.contains(each.getKey())) {
                    room += each.getValue().sizeInBytes();
                    forgotten.add(each.getKey());
                }
            }
        }
        if (room < 0 && settings.sizeInBytes() > weighed) {
            return false;
        }
        forgotten.forEach(network::forgetLabel);
        network.putLabel(label, settings);
        if (stood == null) {
            changedForThePads();
        } else {
            setDirty();
        }
        return true;
    }

    /**
     * There is no room for what a pad's label would stand for now: the pad keeps its settings and
     * goes on without the label. Left on, the label would put its old settings back onto the pad
     * the next time its chunk loads.
     */
    private static void leaveLabel(Network network, PadFace face, @Nullable Player source) {
        forgetLacking(network, face.ref());
        face.setLabel("");
        if (source != null) {
            WindowAnswer.tell(source, WindowAnswer.LABELS_FULL);
        }
    }

    /** A label as stored: trimmed, no formatting codes, at most {@link #MAX_LABEL_LENGTH} characters. */
    public static String cleanLabel(@Nullable String label) {
        return WrittenName.of(label, MAX_LABEL_LENGTH);
    }

    /** Whether the network has a label of this name, cleaned. */
    public boolean knowsLabel(@Nullable UUID id, String label) {
        Network network = of(id);
        return network != null && network.labels.containsKey(label);
    }

    /** Every label in use on a network, in alphabetical order. */
    public List<String> labels(@Nullable UUID id) {
        Network network = of(id);
        if (network == null) {
            return List.of();
        }
        List<String> labels = new ArrayList<>(network.labels.keySet());
        labels.sort(String.CASE_INSENSITIVE_ORDER);
        return labels;
    }

    /**
     * Deletes a label for everybody who may use the network, whoever made it. Every pad wearing it
     * loses it and keeps its settings, its Filters and its upgrade: a loaded one now, any other as soon
     * as it loads ({@link #refresh}), whether or not there is a label of that name again by then.
     */
    public boolean deleteLabel(@Nullable UUID id, String label, Player player) {
        Network network = of(id);
        if (network == null || !admits(network, player) || !network.labels.containsKey(label)) {
            return false;
        }
        network.forgetLabel(label);
        network.deletedLabel(label, network.deletions + 1);
        for (PadFace face : new ArrayList<>(loadedPads(network))) {
            if (label.equals(face.label())) {
                face.setLabel("");
            }
        }
        changedForThePads();
        return true;
    }

    /**
     * A labelled pad was changed by hand: its settings become the label's, and every other loaded
     * pad on the network wearing the label takes them, filters out of the player's inventory.
     * Unloaded ones take them when their chunk comes back ({@link #refresh}). What the others
     * could not be given is counted, for the window's banner. The tier is none of these settings:
     * it goes out by itself, when a hand changed it ({@link #publishTier}).
     *
     * <p>A pad that got no Filter stays written down until it has one ({@link #padsLackingAFilter}),
     * and such a pad changed by hand takes no filter off the label: its empty slot is the player's
     * empty inventory, not a choice. Until 2026-12-20 one hand on a pad that lacked the filter
     * blanked it on every pad wearing the label. Settings the label has no room for go nowhere
     * ({@link #leaveLabel}).
     */
    public PadSnapshot.Applied publish(PadFace face, @Nullable Player source) {
        Network network = of(face.networkId());
        String label = face.label();
        if (network == null || label.isEmpty()) {
            return PadSnapshot.Applied.NONE;
        }
        CompoundTag stood = network.labels.get(label);
        long lacked = network.lacks(label, face.ref()).filters;
        PadSnapshot snapshot;
        if (stood != null && lacked != 0) {
            snapshot = PadSnapshot.labelOf(face, new PadSnapshot(stood), lacked);
            if (snapshot.lackedBy(face) != lacked) {
                // A blank Filter put into it took the label's entries: the pad's own news.
                face.changed();
            }
        } else {
            snapshot = PadSnapshot.labelOf(face);
        }
        if (!keepLabel(network, label, snapshot.tag())) {
            leaveLabel(network, face, source);
            return PadSnapshot.Applied.NONE;
        }
        noteLacking(network, label, face, snapshot);
        PadSnapshot.Applied applied = PadSnapshot.Applied.NONE;
        // Read once: every pad wearing it is handed the same Filters.
        PadSnapshot.Parts parts = face.level() == null ? null : snapshot.parts(face.level().registryAccess());
        for (PadFace peer : new ArrayList<>(loadedPads(network))) {
            if (peer != face && label.equals(peer.label())) {
                applied = applied.plus(snapshot.applyAsLabel(peer, source, parts));
                noteLacking(network, label, peer, snapshot);
            }
        }
        return applied;
    }

    /**
     * A hand put a tier into a labelled pad, took it out or put another in: the label stands for
     * what the pad has now, and every loaded pad wearing it gets the same out of what the player
     * carries. What comes out of them goes back to the player, all of it; a pad there is no upgrade
     * for keeps the one it has and is counted. Where nobody is there to pay and to be paid
     * ({@link TierSwap#isThere}) nothing moves, and every pad that has another tier is counted.
     *
     * <p>A visitor on a Public network moves the tiers of a label only while every loaded pad wearing it
     * is one the visitor placed: beside anybody else's, the pad in hand has a tier of its own and is counted.
     * Without that one Copper Upgrade brought a stranger the Netherite ones of a whole base, through every
     * claim (found in review, 2026-12-28, before it was released).
     *
     * <p>Only ever called with the click over, never out of a slot as until 2026-12-16: the game works a
     * drag out from a copy of what is on the cursor and writes that back at the end, so what a label
     * takes off the cursor meanwhile is there twice. Costs one look at each loaded pad of the network,
     * and a save and a word to its watchers for each that changed.
     */
    public void publishTier(PadFace face, @Nullable Player source) {
        Network network = of(face.networkId());
        String label = face.label();
        if (network == null || !network.labels.containsKey(label) || source != null && !admits(network, source)) {
            return;
        }
        List<PadFace> pads = new ArrayList<>(loadedPads(network));
        if (source != null && !knows(network, source)
                && pads.stream().anyMatch(pad -> label.equals(pad.label()) && !source.getUUID().equals(pad.placer()))) {
            network.note(label, face.ref(), new Lacks(network.lacks(label, face.ref()).filters, network.hasAnotherTier(label, face)));
            return;
        }
        network.tiers.put(label, face.tier());
        setDirty();
        settle(network, label, pads, source);
    }

    /** The pad alone gets its label's tier, from the player and back to them: it has just taken the label, or its settings. */
    public void settleTier(PadFace face, @Nullable Player source) {
        Network network = of(face.networkId());
        if (network != null && network.labels.containsKey(face.label()) && (source == null || admits(network, source))) {
            settle(network, face.label(), List.of(face), source);
        }
    }

    private static void settle(Network network, String label, List<PadFace> pads, @Nullable Player source) {
        MachineTier tier = network.tiers.get(label);
        TierSwap swap = tier == null || !TierSwap.isThere(source) ? null : new TierSwap(source, tier);
        try {
            for (PadFace pad : pads) {
                if (label.equals(pad.label())) {
                    if (swap != null) {
                        swap.fit(pad);
                    }
                    network.note(label, pad.ref(), new Lacks(network.lacks(label, pad.ref()).filters, network.hasAnotherTier(label, pad)));
                }
            }
        } finally {
            if (swap != null) {
                swap.giveBack();
            }
        }
    }

    /** The tier this pad's label stands for; null where it says nothing of one, or there is no label. */
    public @Nullable MachineTier labelTier(PadFace face) {
        Network network = of(face.networkId());
        return network == null ? null : network.tiers.get(face.label());
    }

    /** How many pads wearing this pad's label have another tier than the label stands for, counted as {@link #padsLackingAFilter}. */
    public int padsOfAnotherTier(PadFace face) {
        Lacking lackers = lackers(face);
        return lackers == null ? 0 : lackers.tiers;
    }

    /**
     * How many pads wearing this pad's label still lack one of the label's filters, the pad
     * itself included: what the label's banner counts in every window of the label, until each
     * has one. A pad whose chunk has not been loaded since the server started is counted once
     * it loads. The network's pads are looked at first (the list it keeps while nothing
     * changes): a pad cut out of the world with its data is dropped there, and what it lacked
     * with it, so the banner never counts a pad nobody can put a Filter into.
     */
    public int padsLackingAFilter(PadFace face) {
        Lacking lackers = lackers(face);
        return lackers == null ? 0 : lackers.filters;
    }

    private @Nullable Lacking lackers(PadFace face) {
        Network network = of(face.networkId());
        if (network == null) {
            return null;
        }
        loadedPads(network);
        return network.lacking.get(face.label());
    }

    /** Writes down what a pad lacks of the label it wears, as the label stands now. */
    private static void noteLacking(Network network, String label, PadFace face, PadSnapshot labelled) {
        network.note(label, face.ref(), new Lacks(labelled.lackedBy(face), network.hasAnotherTier(label, face)));
    }

    /** A pad that left its network, its label or the world lacks nothing any more. */
    private static void forgetLacking(Network network, PadRef pad) {
        network.lacking.values().removeIf(lackers -> {
            lackers.note(pad, Lacks.NOTHING);
            return lackers.pads.isEmpty();
        });
    }

    /**
     * A pad takes a label. When the network already knows it, {@code push} says which way the
     * settings go: this pad's onto the label and every pad wearing it, or the label's onto this
     * pad. A label the network has not seen takes this pad's settings either way. The tier goes
     * the same way, but a pad that has none hands on none: it gets the label's. Off a network,
     * the label is only written on the pad, and counts when the pad joins one.
     */
    public PadSnapshot.Applied relabel(PadFace face, String label, boolean push, @Nullable Player source) {
        String clean = cleanLabel(label);
        face.setLabel(clean);
        Network network = of(face.networkId());
        if (network != null) {
            forgetLacking(network, face.ref());
            face.setLabelSince(network.deletions);
        }
        if (network == null || clean.isEmpty()) {
            return PadSnapshot.Applied.NONE;
        }
        CompoundTag stored = network.labels.get(clean);
        PadSnapshot.Applied applied;
        if (push || stored == null) {
            applied = publish(face, source);
            if (face.tier() != MachineTier.NONE) {
                publishTier(face, source);
                return applied;
            }
        } else {
            PadSnapshot labelled = new PadSnapshot(stored);
            applied = labelled.applyAsLabel(face, source);
            noteLacking(network, clean, face, labelled);
        }
        settleTier(face, source);
        return applied;
    }

    /**
     * Settings were pasted onto a pad, by a Config Card or off the clipboard, and the pad wears
     * their label now: the third door a label comes on by, beside {@link #relabel} and a pad
     * arriving ({@link #adoptLabel}). The pad is no longer counted for a label it wore. A label
     * its network has not seen is set up like the paste, the filters it names kept whether or
     * not the pad could be given them; a pad the paste brought onto the network is set up like
     * the label it finds there; and a pad that was on it already keeps what was pasted and is
     * written down for every filter of the label it lacks, so that its next change by hand
     * takes none off the label ({@link #publish}). The tier it was given is its own: a new label
     * stands for the paste's, and beside a known one the pad is counted when it has another. Off
     * a network the label is only written on the pad.
     *
     * <p>Until 2026-12-21 a paste wrote the label on the pad and told the network nothing: a pad
     * a card or an import could give no Filter was counted nowhere, and its next change by hand
     * wrote every other pad's Filter blank (found by the acceptance judge of pull request 6
     * reading the code; nobody had reported it).
     *
     * @param joined whether the paste brought the pad onto this network
     */
    void pasted(PadFace face, PadSnapshot pasted, boolean joined, @Nullable Player source) {
        Network network = of(face.networkId());
        if (network == null) {
            return;
        }
        forgetLacking(network, face.ref());
        face.setLabelSince(network.deletions);
        String label = face.label();
        if (label.isEmpty()) {
            return;
        }
        CompoundTag stored = network.labels.get(label);
        if (stored == null) {
            PadSnapshot fresh = PadSnapshot.labelOf(face, pasted, pasted.lackedBy(face));
            if (keepLabel(network, label, fresh.tag())) {
                standsFor(network, label, face.level() == null ? MachineTier.NONE : pasted.tier(face.level().registryAccess()));
                noteLacking(network, label, face, fresh);
            } else {
                leaveLabel(network, face, source);
            }
        } else if (joined) {
            adoptLabel(network, face);
        } else {
            noteLacking(network, label, face, new PadSnapshot(stored));
        }
    }

    /**
     * What a pad copied in creative keeps of its label. Where its network knows the label, it is set up after it like any pad that
     * comes back. Anywhere else the label goes: the first pad to wear one is the one the others are set up after, and a copy has
     * nothing set.
     */
    void settleTheLabelOfACopy(PadFace face) {
        Network network = of(face.networkId());
        if (network != null && network.labels.containsKey(face.label())) {
            face.setLabelSince(network.deletions);
        } else {
            face.setLabel("");
        }
    }

    /**
     * A labelled pad arriving on a network, by joining, by its chunk loading or as data put into
     * a pad that stood there, is set up like its label; a new label is set up like the pad.
     * What the pad at this spot lacked before is forgotten first: data loaded over a pad on the
     * same network ({@link #replaced} leaves that pad on it) may wear another label or none,
     * and the pad that stood there stayed counted for the label it wore.
     */
    private void adoptLabel(Network network, PadFace face) {
        forgetLacking(network, face.ref());
        String label = face.label();
        if (label.isEmpty()) {
            return;
        }
        CompoundTag stored = network.labels.get(label);
        if (stored == null) {
            // No room: it wears a label nobody remembers, and has what it has.
            if (keepLabel(network, label, PadSnapshot.labelOf(face).tag())) {
                standsFor(network, label, face.tier());
            }
        } else {
            PadSnapshot labelled = new PadSnapshot(stored);
            PadSnapshot.Parts parts = partsOf(labelled, face);
            if (!labelled.isOn(face, parts)) {
                labelled.applyAsLabel(face, null, parts);
            }
            noteLacking(network, label, face, labelled);
        }
    }

    /** What a label's settings hold, read once a tick for all the pads that come onto the network one after another: a paste brings hundreds. */
    private @Nullable PadSnapshot.Parts partsOf(PadSnapshot labelled, PadFace face) {
        Level level = face.level();
        // The very same settings: a label that changes gets new ones and never has its old ones written over.
        return level == null ? null : labelsRead.computeIfAbsent(labelled.tag(), settings -> labelled.parts(level.registryAccess()));
    }

    /** A label the network has just heard of stands for the tier it came with, and says nothing where it came with none. */
    private static void standsFor(Network network, String label, MachineTier tier) {
        if (tier != MachineTier.NONE) {
            network.tiers.put(label, tier);
        }
    }

    /** How many pads a network has on record, loaded or not. Zero for a network nobody made. */
    public int padCount(@Nullable UUID id) {
        Network network = of(id);
        return network == null ? 0 : network.pads.size();
    }

    public int injectorCount(@Nullable UUID id) {
        Network network = of(id);
        return network == null ? 0 : network.injectors.size();
    }

    // ------------------------------------------------------------------ channels

    /** The kinds a channel carries, one bit per kind by ordinal: those some pad of the network has a card on for there. */
    public int channelKinds(@Nullable UUID id, int channel) {
        Network network = of(id);
        return network == null ? 0 : network.channel(channel).kinds();
    }

    public boolean channelCarries(@Nullable UUID id, int channel, TransferKind kind) {
        return (channelKinds(id, channel) & ChannelSettings.bit(kind)) != 0;
    }

    /** The sixteen channels' names, empty where nobody named one; {@link #noChannelNames} for no network. */
    public List<String> channelNames(@Nullable UUID id) {
        Network network = of(id);
        if (network == null) {
            return noChannelNames();
        }
        List<String> names = new ArrayList<>(PadFace.CHANNELS);
        for (int channel = 0; channel < PadFace.CHANNELS; channel++) {
            names.add(network.channel(channel).name());
        }
        return names;
    }

    /** Sixteen empty names: what a pad on no network shows. */
    public static List<String> noChannelNames() {
        return Collections.nCopies(PadFace.CHANNELS, "");
    }

    /** Names a channel for every pad on the network; nothing moves, so nothing is woken. */
    public void setChannelName(@Nullable UUID id, int channel, @Nullable String name) {
        Network network = of(id);
        if (network != null) {
            network.used(channel).setName(name);
            setDirty();
        }
    }

    // ------------------------------------------------------------------ ticking

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        LinkNetworkManager manager = get(server);
        if (teamsMoved) {
            teamsMoved = false;
            manager.followTeams();
        }
        manager.writeDownWhatIsNew(server);
        manager.labelsRead.clear();
        manager.rounds.clear();
        // In a frozen world a pad stands still as a hopper does, also where a player's hand has woken it.
        if (!manager.networks.isEmpty() && server.tickRateManager().runsNormally()) {
            manager.tick(server.overworld().getGameTime());
        }
    }

    /** The longest a sender that moves nothing lies quiet, and how often a network with no sender looks. */
    static int idle() {
        return Math.max(1, ServerConfig.valueOr(ServerConfig.LINK_IDLE_INTERVAL_TICKS, 40));
    }

    /** The range a network has without upgrades is the config's: after a change of it everybody is sorted anew. */
    private void followTheConfig() {
        int now = ServerConfig.generation();
        if (sortedBy != now) {
            sortedBy = now;
            for (Network network : networks.values()) {
                network.touch();
                wakeNow(network);
            }
        }
    }

    /**
     * Has a network looked at in the tick of this game time, unless it waits for a sooner one already. One that had its look
     * in the tick that is running, or in the last one, has the next: once a tick, whoever wakes it meanwhile.
     */
    private void lookAt(Network network, long time) {
        long at = network.lookedAtIn == round ? Math.max(time, lastTick + 1) : time;
        if (at < network.waitsFor) {
            network.waitsFor = at;
            due.computeIfAbsent(at, none -> new ArrayList<>()).add(network);
        }
    }

    /**
     * Only the networks whose time has come are looked at: a server has hundreds that wait for the next send, and to ask each
     * of them every tick whether it is due cost more than an idle network's passes. One that was put forward still stands under
     * its old time as well and is passed over there.
     */
    private void tick(long time) {
        followTheConfig();
        round++;
        lastTick = time;
        while (!due.isEmpty() && due.firstLongKey() <= time) {
            long at = due.firstLongKey();
            for (Network network : due.remove(at)) {
                if (network.waitsFor == at) {
                    network.waitsFor = NEVER_DUE;
                    network.lookedAtIn = round;
                    look(network, time);
                    lookAt(network, network.settleAt == 0 ? network.nextPassAt : Math.min(network.settleAt, network.nextPassAt));
                }
            }
        }
    }

    private void look(Network network, long time) {
        if (network.settleAt != 0 && time >= network.settleAt) {
            recenter(network);
        }
        if (time < network.nextPassAt) {
            return;
        }
        network.nextDueAt = Long.MAX_VALUE;
        long woken = network.woken;
        runPass(network, time);
        if (network.woken != woken) {
            // Woken by what the pass itself did, a level it put out beside a pad that reads one: as
            // if somebody else had done it, the next tick is a pass.
            network.nextPassAt = time + 1;
            return;
        }
        // A network comes back when the next of its senders is tried: one that moved something
        // on its clock, one that moved nothing after a longer wait each time, each for itself. The
        // whole network backing off after a pass that moved nothing put a sender with plenty
        // to move to sleep behind one with nothing, and behind every pass a wake brought
        // between two of its sends (the showroom's Tesla Array, 2026-12-19).
        network.nextPassAt = network.nextDueAt == Long.MAX_VALUE
                ? time + idle() : Math.max(time + 1, network.nextDueAt);
    }

    /** The game time of the tick this network is looked at in next, if nothing wakes it before; for tests. */
    public long nextLookAt(@Nullable UUID id) {
        Network network = of(id);
        return network == null ? NEVER_DUE : network.waitsFor;
    }

    /**
     * What is wrong with who waits for which tick, or null; for tests. Every network waits for one tick, no later than there is
     * something for it to do, and nothing else is looked at: one that fell out would never send again. The same of every sender on it.
     */
    public @Nullable String wrongSchedule() {
        // One that was put forward and then waits for its old time again stands there twice, and is looked at once.
        Set<UUID> waiting = new HashSet<>();
        for (Long2ObjectMap.Entry<List<Network>> tick : due.long2ObjectEntrySet()) {
            for (Network network : tick.getValue()) {
                if (network.waitsFor == tick.getLongKey()) {
                    waiting.add(network.id);
                    if (networks.get(network.id) != network) {
                        return "a network that is gone waits for tick " + network.waitsFor;
                    }
                }
            }
        }
        for (Network network : networks.values()) {
            long wanted = Math.max(lastTick + 1, network.settleAt == 0 ? network.nextPassAt : Math.min(network.settleAt, network.nextPassAt));
            if (network.waitsFor > wanted) {
                return "a network waits for tick " + network.waitsFor + ", and has something to do in tick " + wanted;
            }
            for (int channel = 0; channel < PadFace.CHANNELS; channel++) {
                for (TransferKind kind : TransferKind.moved()) {
                    Senders senders = network.channel(channel).senders(kind);
                    String late = senders == null ? null : senders.late(channel, kind, network.woken);
                    if (late != null) {
                        return late;
                    }
                }
            }
        }
        return waiting.size() == networks.size() ? null : waiting.size() + " of " + networks.size() + " networks are due for a look";
    }

    /**
     * Runs a network's pass now, as the tick would; for measuring what one costs.
     *
     * @return whether anything moved
     */
    public boolean passNow(@Nullable UUID id, long time) {
        Network network = of(id);
        return network != null && runPass(network, time);
    }

    private static boolean carriesEnergy(Network network) {
        for (int channel = 0; channel < PadFace.CHANNELS; channel++) {
            if ((network.channel(channel).kinds() & ChannelSettings.bit(TransferKind.ENERGY)) != 0) {
                return true;
            }
        }
        return false;
    }

    private boolean runPass(Network network, long time) {
        followChunks(network);
        List<PadFace> pads = loadedPads(network);
        // Asked for here, with one pad or none too: an injector that is gone without a word is counted until somebody looks.
        List<EnergyInjectorBlockEntity> injectors = loadedInjectors(network);
        runSignals(network, pads, time);
        if (pads.size() < 2) {
            return false;
        }
        NetworkLedger ledger = network.counting.open(time);
        PowerBank power = new PowerBank(injectors);
        // Items, fluids and chemicals pay the injectors; energy moves free, so a network whose injectors
        // are flat still carries energy.
        boolean paid = power.available() > 0;
        if (!paid && !carriesEnergy(network)) {
            return false;
        }

        boolean moved = false;
        int longest = idle();
        for (int channels = network.carrying(); channels != 0; channels &= channels - 1) {
            int channel = Integer.numberOfTrailingZeros(channels);
            int kinds = network.channel(channel).kinds();
            for (TransferKind kind : TransferKind.moved()) {
                if ((kinds & ChannelSettings.bit(kind)) == 0 || !paid && kind != TransferKind.ENERGY) {
                    continue;
                }
                // These sends come one after the other: nothing else of the pass moves anything between two of them.
                LinkTransfer.PassRefusals refused = new LinkTransfer.PassRefusals();
                Senders senders = sendersFor(network, channel, kind, pads);
                for (int place = 0; place < senders.size(); place++) {
                    if (senders.waits(place, time, network.woken)) {
                        network.nextDueAt = Math.min(network.nextDueAt, senders.triedAt(place));
                        continue;
                    }
                    PadFace sender = senders.pads().get(place);
                    PadChannel link = sender.link(channel, kind);
                    // The spread is the sending pad's own: two senders on a channel may each go their way.
                    Distribution distribution = link.distribution(PadAction.OUT);
                    // Each link keeps its own clock: Amount every Delay ticks is what it was
                    // promised, and a pass that comes early for it leaves it alone.
                    if (link.dueAt(time, network.woken)) {
                        link.sentAt(time);
                        List<PadFace> receivers = receiversFor(network, sender, channel, kind, true, false);
                        if (!receivers.isEmpty()
                                && LinkTransfer.run(kind, channel, distribution, sender, receivers, power,
                                        refused, ledger)) {
                            moved = true;
                            link.movedSomething();
                        } else {
                            link.movedNothing(longest, network.woken, network.own(channel, kind));
                        }
                    }
                    senders.triedAt(place, link.nextTryAt(network.woken));
                    network.nextDueAt = Math.min(network.nextDueAt, senders.triedAt(place));
                }
            }
        }
        return moved;
    }

    /**
     * Redstone over the network. A channel's level is the highest any of its senders reads off the
     * block behind it, and every pad receiving on the channel puts that level into the block it is
     * on. Nothing is moved, so nothing is paid for: this runs before the fee is looked at, and a
     * network with no injector still carries a signal.
     *
     * <p>Senders are read on every pass rather than on their clocks: a button's pulse is ten ticks
     * long and a Delay would miss it. A change next to a pad wakes the network the same tick, so a
     * lever reaches the far lamp in one; and while any channel carries redstone the network looks
     * again at least every idle interval, for a block of another mod that changes what it holds
     * without telling anybody (a chest does tell).
     */
    private void runSignals(Network network, List<PadFace> pads, long time) {
        int signals = network.signals();
        boolean any = signals != 0;
        if (!any && !network.signalling) {
            return;
        }
        int[] levels = new int[PadFace.CHANNELS];
        for (int left = signals; left != 0; left &= left - 1) {
            int channel = Integer.numberOfTrailingZeros(left);
            for (PadFace sender : sendersFor(network, channel, TransferKind.REDSTONE, pads).pads()) {
                levels[channel] = Math.max(levels[channel], sender.readSignal(channel));
            }
        }
        boolean signalling = false;
        for (PadFace face : pads) {
            int emit = 0;
            if (any && face.inReach()) {
                for (int channel = 0; channel < PadFace.CHANNELS; channel++) {
                    if (levels[channel] > emit) {
                        PadChannel link = face.linkIfSet(channel, TransferKind.REDSTONE);
                        if (link != null && link.insertEnabled() && link.canRun(PadAction.IN)) {
                            emit = levels[channel];
                        }
                    }
                }
            }
            face.setSignalOut(emit);
            signalling |= emit > 0;
        }
        network.signalling = signalling;
        if (any) {
            network.nextDueAt = Math.min(network.nextDueAt, time + idle());
        }
    }

    /** A chunk a network has something in, and whether it was there when its lists were made. */
    private record ChunkSeen(ServerLevel level, int x, int z, boolean there) {
        boolean moved() {
            return isThere(level, x, z) != there;
        }

        /** As {@link #chunkOf} writes it. */
        GlobalPos at() {
            return GlobalPos.of(level.dimension(), new BlockPos(x, 0, z));
        }
    }

    /**
     * What a pad moved into a chunk that is only in memory would not be written down with what it moved here, and
     * what it moved in the last chunks of what is loaded would load the next.
     */
    private static boolean isThere(ServerLevel level, int x, int z) {
        return LiveChunks.isInside(level, x, z);
    }

    private static boolean isThere(ServerLevel level, BlockPos pos) {
        return isThere(level, SectionPos.blockToSectionCoord(pos.getX()), SectionPos.blockToSectionCoord(pos.getZ()));
    }

    /**
     * Drops the network's lists when one of its chunks went or came back since they were made. Its
     * pads say so themselves when they are unloaded for good ({@link #unloaded}); a chunk that only
     * went out of reach tells them nothing. Once a tick, one lookup for each chunk the network has
     * something in, however many pads stand in it. What stands in a chunk that came back missed what the
     * network was told meanwhile, and catches up like a pad that has just loaded.
     */
    private void followChunks(Network network) {
        if (server == null) {
            return;
        }
        int now = server.getTickCount();
        if (network.chunks == null) {
            // A list made before the first pass (somebody looked at the overview) wrote down nowhere which chunks it lacks.
            network.changed();
            network.chunks = chunksOf(network);
            network.chunksStale = false;
        } else if (network.chunksStale || network.chunksSeenAt != now) {
            // The old list is looked through first even when it is stale: a chunk that came back in the
            // tick a pad was laid was written down as there, and what was in it heard nothing.
            List<ChunkSeen> moved = List.of();
            for (ChunkSeen seen : network.chunks) {
                if (seen.moved()) {
                    moved = network.chunks.stream().filter(ChunkSeen::moved).toList();
                    break;
                }
            }
            if (!moved.isEmpty()) {
                network.changed();
                Set<GlobalPos> back = new HashSet<>();
                for (ChunkSeen seen : moved) {
                    if (!seen.there()) {
                        back.add(seen.at());
                    }
                }
                if (!back.isEmpty()) {
                    loadedPads(network).stream().filter(face -> back.contains(chunkOf(face.ref().at()))).toList().forEach(this::refresh);
                    loadedInjectors(network).stream().filter(injector -> back.contains(chunkOf(injector.globalPos()))).toList()
                            .forEach(this::refreshInjector);
                }
            }
            if (network.chunksStale || !moved.isEmpty()) {
                network.chunks = chunksOf(network);
                network.chunksStale = false;
            }
        }
        network.chunksSeenAt = now;
    }

    /**
     * A list was made without what stands in these chunks. They are written down as away, so one that is
     * back before the next pass, and was there at the last one, is still heard of.
     */
    private static void leftOut(Network network, Set<GlobalPos> away) {
        if (network.chunks != null && !away.isEmpty()) {
            network.chunks.replaceAll(seen -> away.contains(seen.at()) ? new ChunkSeen(seen.level(), seen.x(), seen.z(), false) : seen);
        }
    }

    /** The chunk a place is in, written as a place at its number. */
    private static GlobalPos chunkOf(GlobalPos at) {
        return GlobalPos.of(at.dimension(), new BlockPos(SectionPos.blockToSectionCoord(at.pos().getX()), 0,
                SectionPos.blockToSectionCoord(at.pos().getZ())));
    }

    private List<ChunkSeen> chunksOf(Network network) {
        Set<GlobalPos> chunks = new LinkedHashSet<>();
        network.pads.keySet().forEach(ref -> chunks.add(chunkOf(ref.at())));
        network.injectors.forEach(at -> chunks.add(chunkOf(at)));
        List<ChunkSeen> seen = new ArrayList<>(chunks.size());
        for (GlobalPos chunk : chunks) {
            ServerLevel level = server.getLevel(chunk.dimension());
            if (level != null) {
                int x = chunk.pos().getX();
                int z = chunk.pos().getZ();
                seen.add(new ChunkSeen(level, x, z, isThere(level, x, z)));
            }
        }
        return seen;
    }

    /**
     * The pads of a network that are actually there right now.
     *
     * <p>A pad in an unloaded chunk is skipped and kept; one whose block is gone while the chunk
     * <em>is</em> loaded is dropped from the record, and the centre, which is the mean of the
     * record, is worked out again without it: a pad cut out of the world with its data (a
     * builder's tool) leaves without a word, and it pulled on the reach of every other pad.
     * What such a pad lacked of its label's filters goes with it.
     */
    private List<PadFace> loadedPads(Network network) {
        if (server == null) {
            return List.of();
        }
        if (network.loaded != null) {
            return network.loaded;
        }
        List<PadFace> found = new ArrayList<>(network.pads.size());
        Set<GlobalPos> away = new HashSet<>();
        List<PadRef> gone = new ArrayList<>();
        for (PadRef ref : network.pads.keySet()) {
            ServerLevel level = server.getLevel(ref.at().dimension());
            if (level == null || !isThere(level, ref.at().pos())) {
                away.add(chunkOf(ref.at()));
                continue;
            }
            PadFace face = PadFace.at(level, ref.at().pos(), ref.face());
            // Another network's pad may stand there by now: a chunk put back from a copy says nothing here.
            if (face != null && network.id.equals(face.networkId())) {
                found.add(face);
            } else {
                gone.add(ref);
            }
        }
        for (PadRef ref : gone) {
            network.strike(ref);
            // And it lacks no filter any more: it never said it left.
            forgetLacking(network, ref);
            setDirty();
        }
        network.loaded = found;
        leftOut(network, away);
        if (!gone.isEmpty()) {
            // After the list is kept: the broadcast asks for it again.
            recenter(network);
        }
        return found;
    }

    private List<EnergyInjectorBlockEntity> loadedInjectors(Network network) {
        if (server == null) {
            return List.of();
        }
        if (network.loadedInjectors != null) {
            return network.loadedInjectors;
        }
        List<EnergyInjectorBlockEntity> found = new ArrayList<>(network.injectors.size());
        List<GlobalPos> gone = new ArrayList<>();
        Set<GlobalPos> away = new HashSet<>();
        Iterator<GlobalPos> iterator = network.injectors.iterator();
        while (iterator.hasNext()) {
            GlobalPos at = iterator.next();
            ServerLevel level = server.getLevel(at.dimension());
            if (level == null || !isThere(level, at.pos())) {
                away.add(chunkOf(at));
                continue;
            }
            if (level.getBlockEntity(at.pos()) instanceof EnergyInjectorBlockEntity injector && network.id.equals(injector.networkId())) {
                found.add(injector);
            } else {
                iterator.remove();
                gone.add(at);
                setDirty();
            }
        }
        network.loadedInjectors = found;
        leftOut(network, away);
        // After the list is kept, like the pads': one cut out of the world without a word takes the
        // range and the card it lent with it.
        gone.forEach(at -> fit(network, at, null));
        return found;
    }

    /**
     * The receivers a pad would send to on a channel right now, in the order a send would try
     * them: for a block pushing into the pad, which goes the same way a send does. A simulated
     * push looks at the queue without moving it along, so it lands where the real one will.
     */
    public List<PadFace> receiversFor(PadFace sender, int channel, TransferKind kind, boolean simulate) {
        UUID id = sender.networkId();
        Network network = of(id);
        if (network == null || !network.channel(channel).carries(kind)) {
            return List.of();
        }
        followChunks(network);
        return receiversFor(network, sender, channel, kind, !simulate, true);
    }

    /** Whether any pad sends on a channel by itself right now. */
    boolean sends(@Nullable UUID id, int channel, TransferKind kind) {
        Network network = of(id);
        return network != null && sendersFor(network, channel, kind, loadedPads(network)).size() > 0;
    }

    /** What the pushes of this pusher have found out in this tick, or nothing yet; see {@link WholePush.Round}. */
    WholePush.Round roundOf(Level level, BlockPos pusher, @Nullable Direction through) {
        return rounds.compute(new Pusher(GlobalPos.of(level.dimension(), pusher.immutable()), through),
                (by, round) -> round != null && round.isOf(touches) ? round : new WholePush.Round(touches));
    }

    /** Who a pad's next send would try, for looking at: no turn is taken. */
    List<PadFace> receiversSeenFrom(PadFace sender, int channel, TransferKind kind) {
        Network network = of(sender.networkId());
        return network == null ? List.of()
                : receiversFor(network, sender, channel, kind, false, false);
    }

    /** The pads sending on a channel and kind: Out on, Out's redstone allowing, in reach. Kept until a pad changes. */
    private static Senders sendersFor(Network network, int channel, TransferKind kind, List<PadFace> pads) {
        Senders senders = network.channel(channel).senders(kind);
        if (senders == null) {
            List<PadFace> sending = new ArrayList<>();
            for (PadFace face : pads) {
                PadChannel link = face.linkIfSet(channel, kind);
                if (link != null && link.extractEnabled() && link.canRun(PadAction.OUT) && face.inReach()) {
                    sending.add(face);
                }
            }
            senders = new Senders(sending);
            network.used(channel).setSenders(kind, senders);
        }
        return senders;
    }

    /** The pads taking from a channel and kind: In on, In's redstone allowing, in reach. Kept as the senders are. */
    private List<PadFace> takersFor(Network network, int channel, TransferKind kind) {
        List<PadFace> takers = network.channel(channel).takers(kind);
        if (takers == null) {
            takers = new ArrayList<>();
            for (PadFace face : loadedPads(network)) {
                PadChannel link = face.linkIfSet(channel, kind);
                if (link != null && link.insertEnabled() && link.canRun(PadAction.IN) && face.inReach()) {
                    takers.add(face);
                }
            }
            network.used(channel).setTakers(kind, takers);
        }
        return takers;
    }

    /**
     * The receivers a sender tries on a channel, in order: highest priority first, nearest first
     * within it. Sorted once and kept on the sender's link until a pad on the network changes;
     * the spreads that take turns read it through a view that turns every run of equal priority
     * for itself, so the kept order stays put and no pad is reached before one of a higher
     * priority ({@link Receivers}). Callers read the list and never change it.
     *
     * @param pushed whether the block behind the sender pushes it: what a block gives away does not come back to it
     */
    private List<PadFace> receiversFor(Network network, PadFace sender, int channel, TransferKind kind, boolean advance,
                                        boolean pushed) {
        PadChannel link = sender.link(channel, kind);
        PadAction action = pushed ? PadAction.PUSH : PadAction.OUT;
        Distribution distribution = link.distribution(action);
        Receivers sorted = link.receivers();
        if (sorted == null) {
            sorted = sortReceivers(sender, channel, kind, takersFor(network, channel, kind));
            link.setReceivers(sorted);
            network.cachers.add(link);
        }
        sorted = pushed ? sorted.forPushes() : sorted;
        if (!distribution.rotates() || sorted.size() < 2) {
            return sorted;
        }
        int turn;
        if (!advance) {
            turn = link.peekTurn(action);
        } else if (distribution == Distribution.RANDOM && sender.level() != null) {
            turn = link.takeRandomTurn(action, sender.level().random);
        } else {
            turn = link.takeTurn(action);
        }
        return sorted.turned(turn);
    }

    /** A receiver with what it is sorted by, computed once each rather than once per comparison. */
    private record Ranked(PadFace face, int priority, boolean own, double distance) {
        private static final Comparator<Ranked> ORDER = Comparator
                .comparingInt((Ranked ranked) -> -ranked.priority())
                .thenComparingDouble(Ranked::distance);
    }

    /**
     * Who this sender may offer to on a channel, in the order it should offer.
     *
     * <p>Priority decides first and is not negotiable; the sending pad's spread only
     * settles ties. Round-robin does that by moving the front of the queue along one place every
     * pass, so a sender with more to give than any one receiver can take still spreads it around.
     */
    private static Receivers sortReceivers(PadFace sender, int channel, TransferKind kind, List<PadFace> takers) {
        List<Ranked> ranked = new ArrayList<>(takers.size());
        for (PadFace face : takers) {
            if (face == sender) {
                continue;
            }
            boolean own = OneStore.areOnOneBlock(sender, face);
            // One block's energy is one number, and out of it into itself changes nothing.
            if (!own || kind != TransferKind.ENERGY) {
                ranked.add(new Ranked(face, face.link(channel, kind).priority(), own, distanceBetween(sender, face)));
            }
        }
        ranked.sort(Ranked.ORDER);
        List<Ranked> others = ranked.stream().filter(receiver -> !receiver.own()).toList();
        return inRuns(ranked, others.size() == ranked.size() ? null : inRuns(others, null));
    }

    private static Receivers inRuns(List<Ranked> ranked, @Nullable Receivers forPushes) {
        PadFace[] faces = new PadFace[ranked.size()];
        int[] runs = new int[faces.length];
        for (int index = 0; index < faces.length; index++) {
            Ranked receiver = ranked.get(index);
            faces[index] = receiver.face();
            Ranked before = index == 0 ? receiver : ranked.get(index - 1);
            runs[index] = index == 0 ? 0 : runs[index - 1] + (receiver.priority() == before.priority() ? 0 : 1);
        }
        return new Receivers(faces, runs, forPushes);
    }

    private static double distanceBetween(PadFace from, PadFace to) {
        return from.level() == to.level()
                ? from.hostPos().distSqr(to.hostPos())
                : Double.MAX_VALUE;
    }

    // ------------------------------------------------------------------ persistence

    /** Public for the test that saves a network and reads it back; the game only gets here through {@link #get}. */
    public static LinkNetworkManager load(CompoundTag tag, HolderLookup.Provider registries) {
        LinkNetworkManager manager = new LinkNetworkManager();
        for (Tag entry : tag.getList(KEY_NETWORKS, Tag.TAG_COMPOUND)) {
            CompoundTag networkTag = (CompoundTag) entry;
            if (!networkTag.hasUUID(KEY_ID)) {
                // One damaged network is one network lost and not every network of the world.
                ActualGenerators.LOGGER.error("A Logic Pad network without an id in the save is left out: name \"{}\", {} pads",
                        networkTag.getString(KEY_NAME), networkTag.getList(KEY_PADS, Tag.TAG_COMPOUND).size());
                continue;
            }
            UUID id = networkTag.getUUID(KEY_ID);
            Network network = new Network(id);
            network.name = manager.cleanName(networkTag.getString(KEY_NAME), id);
            network.colour = networkTag.contains(KEY_COLOUR) ? networkTag.getInt(KEY_COLOUR) : defaultColour(id);
            if (networkTag.hasUUID(KEY_OWNER)) {
                network.owner = networkTag.getUUID(KEY_OWNER);
            }
            network.ownerName = WrittenName.of(networkTag.getString(KEY_OWNER_NAME), LONGEST_PLAYER_NAME);
            network.sharing = networkTag.getBoolean(KEY_SHARED) ? Sharing.PUBLIC
                    : networkTag.getBoolean(KEY_TEAM) ? Sharing.TEAM : Sharing.PRIVATE;
            for (Tag memberEntry : networkTag.getList(KEY_MEMBERS, Tag.TAG_COMPOUND)) {
                CompoundTag memberTag = (CompoundTag) memberEntry;
                if (memberTag.hasUUID(KEY_ID)) {
                    network.members.put(memberTag.getUUID(KEY_ID), WrittenName.of(memberTag.getString(KEY_NAME), LONGEST_PLAYER_NAME));
                }
            }
            ListTag channels = networkTag.getList(KEY_CHANNELS, Tag.TAG_COMPOUND);
            for (int index = 0; index < Math.min(channels.size(), PadFace.CHANNELS); index++) {
                network.channels[index] = ChannelSettings.load(channels.getCompound(index)).orNull();
            }
            CompoundTag labels = networkTag.getCompound(KEY_LABELS);
            CompoundTag tiers = networkTag.getCompound(KEY_LABEL_TIERS);
            for (String label : labels.getAllKeys()) {
                // Cleaned as its pads clean theirs when they are read, or they would stand under another one. Of two that
                // are one by now, the one written that way keeps its settings. Nothing is ever stored under no label.
                String clean = cleanLabel(label);
                if (!clean.isEmpty() && (clean.equals(label) || !network.labels.containsKey(clean))) {
                    network.putLabel(clean, PadSnapshot.labelRead(labels.getCompound(label), channel -> network.channel(channel).before()));
                    // A tier this version has not is one the label says nothing of.
                    network.tiers.remove(clean);
                    Arrays.stream(MachineTier.values()).filter(tier -> tier.name().equals(tiers.getString(label)))
                            .forEach(tier -> network.tiers.put(clean, tier));
                }
            }
            CompoundTag deleted = networkTag.getCompound(KEY_LABELS_DELETED);
            deleted.getAllKeys().stream().filter(label -> deleted.getInt(label) > 0).sorted(Comparator.comparingInt(deleted::getInt))
                    .forEach(label -> network.deletedLabel(cleanLabel(label), deleted.getInt(label)));
            ResourceLocation home = ResourceLocation.tryParse(networkTag.getString(KEY_HOME));
            if (home != null) {
                network.home = ResourceKey.create(Registries.DIMENSION, home);
            }
            Map<PadRef, byte[]> pads = new LinkedHashMap<>();
            for (Tag padEntry : networkTag.getList(KEY_PADS, Tag.TAG_COMPOUND)) {
                CompoundTag padTag = (CompoundTag) padEntry;
                GlobalPos at = readPos(padTag);
                if (at != null) {
                    pads.put(new PadRef(at, Direction.from3DDataValue(padTag.getByte(KEY_FACE))), padTag.contains(KEY_CARDS, Tag.TAG_BYTE_ARRAY)
                            ? Arrays.copyOf(padTag.getByteArray(KEY_CARDS), PadFace.CHANNELS) : Network.UNSEEN);
                }
            }
            for (Tag injectorEntry : networkTag.getList(KEY_INJECTORS, Tag.TAG_COMPOUND)) {
                CompoundTag injectorTag = (CompoundTag) injectorEntry;
                GlobalPos at = readPos(injectorTag);
                if (at != null) {
                    network.injectors.add(at);
                    LinkReach fitting = new LinkReach(injectorTag.getInt(KEY_RANGE), injectorTag.getBoolean(KEY_UNBOUND));
                    network.fittings.put(at, fitting);
                    network.reach = network.reach.best(fitting);
                }
            }
            pads.forEach(network::note);
            if (network.unseen == 0) {
                network.forgetBefore();
            }
            computeCenter(network);
            manager.networks.put(id, network);
            manager.lookAt(network, 0);
        }
        return manager;
    }

    private static @Nullable GlobalPos readPos(CompoundTag tag) {
        ResourceLocation dimension = ResourceLocation.tryParse(tag.getString(KEY_DIMENSION));
        return dimension == null ? null : GlobalPos.of(
                ResourceKey.create(Registries.DIMENSION, dimension),
                new BlockPos(tag.getInt(KEY_X), tag.getInt(KEY_Y), tag.getInt(KEY_Z)));
    }

    private static CompoundTag writePos(GlobalPos at) {
        CompoundTag tag = new CompoundTag();
        tag.putString(KEY_DIMENSION, at.dimension().location().toString());
        tag.putInt(KEY_X, at.pos().getX());
        tag.putInt(KEY_Y, at.pos().getY());
        tag.putInt(KEY_Z, at.pos().getZ());
        return tag;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (Map.Entry<UUID, Network> entry : networks.entrySet()) {
            Network network = entry.getValue();
            CompoundTag networkTag = new CompoundTag();
            networkTag.putUUID(KEY_ID, entry.getKey());
            networkTag.putString(KEY_NAME, network.name);
            networkTag.putString(KEY_HOME, network.home.location().toString());
            networkTag.putInt(KEY_COLOUR, network.colour);
            if (network.owner != null) {
                networkTag.putUUID(KEY_OWNER, network.owner);
            }
            networkTag.putString(KEY_OWNER_NAME, network.ownerName);
            networkTag.putBoolean(KEY_SHARED, network.sharing == Sharing.PUBLIC);
            if (network.sharing == Sharing.TEAM) {
                networkTag.putBoolean(KEY_TEAM, true);
            }
            ListTag members = new ListTag();
            for (Map.Entry<UUID, String> member : network.members.entrySet()) {
                CompoundTag memberTag = new CompoundTag();
                memberTag.putUUID(KEY_ID, member.getKey());
                memberTag.putString(KEY_NAME, member.getValue());
                members.add(memberTag);
            }
            networkTag.put(KEY_MEMBERS, members);
            CompoundTag labels = new CompoundTag();
            network.labels.forEach(labels::put);
            networkTag.put(KEY_LABELS, labels);
            CompoundTag tiers = new CompoundTag();
            network.tiers.forEach((label, tier) -> tiers.putString(label, tier.name()));
            networkTag.put(KEY_LABEL_TIERS, tiers);
            CompoundTag deleted = new CompoundTag();
            network.deleted.forEach(deleted::putInt);
            networkTag.put(KEY_LABELS_DELETED, deleted);

            ListTag pads = new ListTag();
            network.pads.forEach((ref, cards) -> {
                CompoundTag padTag = writePos(ref.at());
                padTag.putByte(KEY_FACE, (byte) ref.face().get3DDataValue());
                if (cards != Network.UNSEEN) {
                    padTag.putByteArray(KEY_CARDS, cards);
                }
                pads.add(padTag);
            });
            networkTag.put(KEY_PADS, pads);

            ListTag injectors = new ListTag();
            for (GlobalPos at : network.injectors) {
                CompoundTag injectorTag = writePos(at);
                LinkReach fitting = network.fittings.getOrDefault(at, LinkReach.NONE);
                injectorTag.putInt(KEY_RANGE, fitting.upgrades());
                injectorTag.putBoolean(KEY_UNBOUND, fitting.unbound());
                injectors.add(injectorTag);
            }
            networkTag.put(KEY_INJECTORS, injectors);

            ListTag channels = new ListTag();
            for (int channel = 0; channel < PadFace.CHANNELS; channel++) {
                channels.add(network.channel(channel).save(network.unseen == 0));
            }
            networkTag.put(KEY_CHANNELS, channels);

            list.add(networkTag);
        }
        tag.put(KEY_NETWORKS, list);
        return tag;
    }

    /** Only used by the codec above; {@link Level#OVERWORLD} is where the record lives. */
    private LinkNetworkManager() {
    }

    /**
     * The FE a pass has to spend, pooled across every injector on the network.
     *
     * <p>Wireless is not free. Everything a pass moves is paid for out of this, and a network
     * with no injector on it, or with flat ones, moves nothing at all.
     */
    public static final class PowerBank {
        private final List<EnergyInjectorBlockEntity> injectors;
        private long available;

        PowerBank(List<EnergyInjectorBlockEntity> injectors) {
            this.injectors = injectors;
            long pooled = 0;
            for (EnergyInjectorBlockEntity injector : injectors) {
                pooled += injector.energyStorage().stored();
            }
            this.available = pooled;
        }

        public long available() {
            return available;
        }

        /** How many of a thing this pass can afford at the given price. Free things are unlimited. */
        public long affords(long unitCost) {
            return unitCost <= 0 ? Long.MAX_VALUE : available / unitCost;
        }

        /** The same for a thing that is priced by the thousand: a fluid, a chemical. */
        public long affordsThousandths(long costOfThousand) {
            return thousandths(available, costOfThousand);
        }

        /** Without a number on the way that is past what a long holds: a bank of racks holds more FE than a thousandth of it. */
        public static long thousandths(long available, long costOfThousand) {
            if (costOfThousand <= 0) {
                return Long.MAX_VALUE;
            }
            long thousands = available / costOfThousand;
            return thousands >= Long.MAX_VALUE / 1000 - 1 ? Long.MAX_VALUE : thousands * 1000 + available % costOfThousand * 1000 / costOfThousand;
        }

        /** Takes the FE out of the injectors, nearest the front of the list first. */
        public void spend(long fe) {
            long left = Math.min(fe, available);
            available -= left;
            for (EnergyInjectorBlockEntity injector : injectors) {
                if (left <= 0) {
                    break;
                }
                long took = injector.energyStorage().consume(left);
                // The injector's window says what it paid a tick over the last second.
                injector.paid(took);
                left -= took;
            }
        }
    }
}
