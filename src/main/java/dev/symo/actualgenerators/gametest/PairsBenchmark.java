package dev.symo.actualgenerators.gametest;

import com.google.common.cache.Cache;
import com.mojang.authlib.GameProfile;
import com.mojang.logging.LogUtils;
import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.gametest.FieldRigs.Conduits;
import dev.symo.actualgenerators.gametest.FieldRigs.Nodes;
import dev.symo.actualgenerators.gametest.FieldRigs.Site;
import dev.symo.actualgenerators.item.FilterItem;
import dev.symo.actualgenerators.logistics.EnergyInjectorBlockEntity;
import dev.symo.actualgenerators.logistics.FilterContents;
import dev.symo.actualgenerators.logistics.LinkNetworkManager;
import dev.symo.actualgenerators.logistics.PadAction;
import dev.symo.actualgenerators.logistics.PadChannel;
import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.machine.MachineTier;
import dev.symo.actualgenerators.machine.RedstoneMode;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.registry.ModItems;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.PacketSendListener;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.ChatVisiblity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.function.ToDoubleFunction;
import java.util.function.ToLongFunction;

/**
 * A thousand small builds in one world, each of them two vanilla chests with one block between them and a mover in
 * that block: {@code ./gradlew runGameTestServer -Pbench=pairs}. Five movers have the same thousand builds in turn:
 * our pads, Pipez, EnderIO's item conduits, Translocators and Logistics Network's nodes, each placed by the click a
 * player makes and set as its own window sets it.
 *
 * <p>What the builds do ({@link Load}) is what such builds do in a base: most have nothing to do or nowhere to put
 * it, some get a few things from a machine or a farm now and then. {@link Load#MIX} is that, and the row to quote.
 * The others are the same thousand all doing one of these at once. Things come into a first chest through the chest's
 * own item handler, inside the timed window and in the baseline as well, so a mover that listens to its chest hears it.
 *
 * <p>The builds are laid, set and filled ten a tick: a thousand people do not switch a thousand pipes on in one tick,
 * and a mover whose wait begins when it is placed would do all its work in the same tick for ever.
 *
 * <p>Baseline and mover take turns as {@link FieldRun} says. {@code pairs:<mover>} is one of them on a server of its own with every load at every setting,
 * {@code pairs:padTiers} ours at each of its tiers, {@code pairs} all of them on one server with the loads worth comparing twice, their order turned on by one each
 * round, {@code pairs:backwards} the same in the other order. {@code knowledge/pipe-benchmark.md} says how to read it.
 *
 * <p>Nothing here asserts a time. A row that is no measurement fails instead: builds that moved nothing, something
 * lost or made, a rate that is not the one the mover is set to, anything that moved where nothing can.
 */
@EventBusSubscriber(modid = ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class PairsBenchmark {
    /** The scenario's name, in {@code -Pbench=pairs} and in every row. */
    static final String PAIRS = "pairs";
    private static final String BACKWARDS = PAIRS + ":backwards";
    private static final Logger LOGGER = LogUtils.getLogger();

    private static final int STACK = 64;
    private static final int SLOTS = 27;
    private static final int COUNT = 1_000;

    /** Builds that are laid, set or filled in one tick, and the ticks that takes for all of them. */
    private static final int A_TICK = 10;
    private static final int CHANGE = COUNT / A_TICK;
    /** After the last build was changed: the longest time between two deliveries, and five waits of a mover that found nothing. */
    private static final int SETTLE = 200;
    /** The slowest delivery once, so what arrives in them is one number. */
    private static final int DELIVERY_TICKS = 200;
    /** Three of the longest wait there is, which is forty ticks. */
    private static final int OTHER_TICKS = 120;
    /** How often a build that flows is given a full first chest and an emptied second one again. */
    private static final int REFILL = 10;
    private static final int TIMEOUT = 200_000;

    private PairsBenchmark() {
    }

    @SubscribeEvent
    public static void register(RegisterGameTestsEvent event) {
        String wanted = PipeBenchmark.wanted();
        for (Method test : PairsBenchmark.class.getDeclaredMethods()) {
            if (!test.isAnnotationPresent(GameTest.class)) {
                continue;
            }
            boolean all = test.getName().equals("pairsTogether");
            if (all ? wanted.equals(PAIRS) || wanted.equals(BACKWARDS)
                    : wanted.equalsIgnoreCase(PAIRS + ":" + test.getName().substring(PAIRS.length()))) {
                event.register(test);
            }
        }
    }

    // The name after the word is the one -Pbench=pairs:<name> runs alone.

    @GameTest(templateNamespace = PipeBenchmark.NAMESPACE, template = PipeBenchmark.HALL, timeoutTicks = TIMEOUT)
    public static void pairsPads(GameTestHelper helper) {
        alone(helper, () -> new Pads(1));
    }

    @GameTest(templateNamespace = PipeBenchmark.NAMESPACE, template = PipeBenchmark.HALL, timeoutTicks = TIMEOUT)
    public static void pairsPadsShared(GameTestHelper helper) {
        alone(helper, () -> new Pads(PadFace.CHANNELS));
    }

    /** Ours at every tier, one after the other on one server: a tier upgrade in both pads as somebody clicks it in, no number touched. */
    @GameTest(templateNamespace = PipeBenchmark.NAMESPACE, template = PipeBenchmark.HALL, timeoutTicks = TIMEOUT)
    public static void pairsPadTiers(GameTestHelper helper) {
        List<Supplier<Mover>> movers = new ArrayList<>();
        for (MachineTier tier : MachineTier.values()) {
            movers.add(() -> new Pads(1, tier));
        }
        PipeBenchmark.drive(helper, new Run(Builds.raise(helper), movers, Program.TIERS));
    }

    @GameTest(templateNamespace = PipeBenchmark.NAMESPACE, template = PipeBenchmark.HALL, timeoutTicks = TIMEOUT)
    public static void pairsPipez(GameTestHelper helper) {
        alone(helper, Pipez::new);
    }

    @GameTest(templateNamespace = PipeBenchmark.NAMESPACE, template = PipeBenchmark.HALL, timeoutTicks = TIMEOUT)
    public static void pairsEnderio(GameTestHelper helper) {
        alone(helper, EnderIO::new);
    }

    @GameTest(templateNamespace = PipeBenchmark.NAMESPACE, template = PipeBenchmark.HALL, timeoutTicks = TIMEOUT)
    public static void pairsTranslocators(GameTestHelper helper) {
        alone(helper, Translocators::new);
    }

    @GameTest(templateNamespace = PipeBenchmark.NAMESPACE, template = PipeBenchmark.HALL, timeoutTicks = TIMEOUT)
    public static void pairsLogisticsNetwork(GameTestHelper helper) {
        alone(helper, () -> new LogisticsNetwork(1));
    }

    @GameTest(templateNamespace = PipeBenchmark.NAMESPACE, template = PipeBenchmark.HALL, timeoutTicks = TIMEOUT)
    public static void pairsLogisticsNetworkShared(GameTestHelper helper) {
        alone(helper, () -> new LogisticsNetwork(Nodes.CHANNELS));
    }

    /** The same rounds with nothing between the chests: what these rows say is what the method makes up. */
    @GameTest(templateNamespace = PipeBenchmark.NAMESPACE, template = PipeBenchmark.HALL, timeoutTicks = TIMEOUT)
    public static void pairsNobody(GameTestHelper helper) {
        alone(helper, Nobody::new);
    }

    /** All five on one server, one after the other in every round. */
    @GameTest(templateNamespace = PipeBenchmark.NAMESPACE, template = PipeBenchmark.HALL, timeoutTicks = TIMEOUT)
    public static void pairsTogether(GameTestHelper helper) {
        List<Supplier<Mover>> movers = new ArrayList<>(List.of(() -> new Pads(1), Pipez::new, EnderIO::new, Translocators::new,
                () -> new LogisticsNetwork(1)));
        if (PipeBenchmark.wanted().equals(BACKWARDS)) {
            Collections.reverse(movers);
        }
        PipeBenchmark.drive(helper, new Run(Builds.raise(helper), movers, Program.TOGETHER));
    }

    private static void alone(GameTestHelper helper, Supplier<Mover> mover) {
        PipeBenchmark.drive(helper, new Run(Builds.raise(helper), List.of(mover), Program.ALONE));
    }

    // ------------------------------------------------------------------ what the builds do

    /** What one build does. */
    private enum Role {
        /** Nothing in the first chest that may go: what most such builds in a base do most of the time. */
        IDLE(0, 0),
        /** Both chests full: the store behind it is full, and what fed it has filled the first one too. */
        BACKED_UP(0, 0),
        /** A furnace or a slow machine puts one thing in every ten seconds. */
        MACHINE(1, 200),
        /** A farm or a quarry's sorter brings eight at once every five seconds. */
        FARM(8, 100),
        /** Somebody emptied a backpack into it: the first chest never runs dry, and what arrives is carried off. */
        FLOWING(0, 0);

        private final int brings;
        private final int every;

        Role(int brings, int every) {
            this.brings = brings;
            this.every = every;
        }

        boolean delivered() {
            return brings > 0;
        }
    }

    /** What all thousand do while a row is timed. */
    private enum Load {
        /** Six hundred idle, two hundred and fifty backed up, a hundred at a machine's pace and fifty at a farm's, strewn over the field. */
        MIX(DELIVERY_TICKS),
        WORKING(DELIVERY_TICKS),
        BACKED_UP(OTHER_TICKS),
        IDLE(OTHER_TICKS),
        FLOWING(OTHER_TICKS);

        private static final Role[] MIXED = mixed();
        private final int ticks;

        Load(int ticks) {
            this.ticks = ticks;
        }

        private static Role[] mixed() {
            List<Role> roles = new ArrayList<>();
            roles.addAll(Collections.nCopies(600, Role.IDLE));
            roles.addAll(Collections.nCopies(250, Role.BACKED_UP));
            roles.addAll(Collections.nCopies(100, Role.MACHINE));
            roles.addAll(Collections.nCopies(50, Role.FARM));
            Collections.shuffle(roles, new Random(20_261_231L));
            return roles.toArray(Role[]::new);
        }

        Role role(Pair pair) {
            return switch (this) {
                case MIX -> MIXED[pair.index()];
                case WORKING -> Role.FARM;
                case BACKED_UP -> Role.BACKED_UP;
                case IDLE -> Role.IDLE;
                case FLOWING -> Role.FLOWING;
            };
        }

        /** The load whose baseline this one is held against: only a delivery makes the chests alone do anything. */
        Load alone() {
            return this == MIX || this == WORKING ? this : IDLE;
        }

        String word() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    private enum Setting {
        /** Placed, and told which chest is the first one: no upgrade, no filter, no number touched. */
        PLACED,
        /** What somebody has after some hours: the middle upgrade, and a filter on every fourth build. */
        MIDDLE,
        /** Each set to {@link #SAME_RATE}, by whatever its windows let a player set. */
        SAME;

        String word() {
            return name().toLowerCase(Locale.ROOT);
        }

        boolean filters(Pair pair) {
            return this == MIDDLE && pair.index() % 4 == 0;
        }
    }

    /** Half a stack a second: what EnderIO's first conduit and a pipe with Pipez's second upgrade carry, and neither can be set to another. */
    private static final double SAME_RATE = 1.6;

    /** What a row is of. {@code near}: somebody stands in the middle of the field and their game is told what a client is told. */
    private record Row(Load does, Setting set, boolean near) implements FieldRun.AnyRow {
        @Override
        public String load() {
            return does.word();
        }

        @Override
        public String setting() {
            return set.word();
        }
    }

    private enum Program {
        ALONE(List.of(new Row(Load.MIX, Setting.PLACED, false), new Row(Load.WORKING, Setting.PLACED, false),
                new Row(Load.BACKED_UP, Setting.PLACED, false), new Row(Load.IDLE, Setting.PLACED, false), new Row(Load.FLOWING, Setting.PLACED, false),
                // Before the middle ones: a conduit of EnderIO is only ever stepped up, and its first is the one with this rate.
                new Row(Load.FLOWING, Setting.SAME, false),
                new Row(Load.MIX, Setting.MIDDLE, false), new Row(Load.WORKING, Setting.MIDDLE, false), new Row(Load.BACKED_UP, Setting.MIDDLE, false),
                new Row(Load.IDLE, Setting.MIDDLE, false), new Row(Load.FLOWING, Setting.MIDDLE, false), new Row(Load.MIX, Setting.MIDDLE, true))),
        TOGETHER(List.of(new Row(Load.MIX, Setting.PLACED, false), new Row(Load.MIX, Setting.MIDDLE, false),
                new Row(Load.BACKED_UP, Setting.MIDDLE, false))),
        TIERS(List.of(new Row(Load.MIX, Setting.PLACED, false), new Row(Load.BACKED_UP, Setting.PLACED, false),
                new Row(Load.FLOWING, Setting.PLACED, false)));

        private final List<Row> rows;

        Program(List<Row> rows) {
            this.rows = rows;
        }

        /** The baselines its rows need, those with somebody near last: they take their chunks with them. */
        List<Row> baselines() {
            List<Row> needed = new ArrayList<>();
            for (boolean near : new boolean[]{false, true}) {
                for (Row row : rows) {
                    Row bare = new Row(row.does().alone(), Setting.PLACED, near);
                    if (row.near() == near && !needed.contains(bare)) {
                        needed.add(bare);
                    }
                }
            }
            return needed;
        }
    }

    // ------------------------------------------------------------------ the field

    /** What there is in the chests, nine kinds of it: as many as the smallest filter among the five takes. */
    private static final List<Item> KINDS = List.of(Items.COBBLESTONE, Items.RAW_IRON, Items.RAW_COPPER, Items.COAL, Items.REDSTONE,
            Items.WHEAT, Items.BONE, Items.STRING, Items.GUNPOWDER);
    /** What lies in the first chest of a build with a filter and is not on it. It stays there. */
    private static final List<Item> KEPT = List.of(Items.DIRT, Items.ROTTEN_FLESH, Items.FLINT, Items.GRAVEL, Items.LEATHER, Items.STICK);

    /**
     * One build: a chest, the mover's block and a chest from west to east, and nothing beside them. What it moved is
     * counted by what its chests hold at the two ends of a row, so nobody looks into a chest while the row is timed.
     */
    private static final class Pair {
        private final int index;
        private final BlockPos from;
        private final BlockPos between;
        private final BlockPos to;
        /** Beside none of the three: where an Energy Injector stands. */
        private final BlockPos free;
        private final ChestBlockEntity first;
        private final ChestBlockEntity second;
        private final NonNullList<ItemStack> firstHolds;
        private final NonNullList<ItemStack> secondHolds;
        private long firstBefore;
        private long keptBefore;
        private long secondBefore;
        private long drawn;
        private long arrived;
        private long delivered;
        private long strays;

        Pair(ServerLevel level, int index, BlockPos from, Field items) {
            this.index = index;
            this.from = from;
            between = from.east();
            to = from.east(2);
            free = from.offset(3, 0, 1);
            first = Corridors.chest(level, from, Direction.SOUTH);
            second = Corridors.chest(level, to, Direction.SOUTH);
            firstHolds = TypicalBaseBenchmark.Base.list(items, first);
            secondHolds = TypicalBaseBenchmark.Base.list(items, second);
        }

        int index() {
            return index;
        }

        private static long held(NonNullList<ItemStack> chest, List<Item> of) {
            long held = 0;
            for (ItemStack stack : chest) {
                if (!stack.isEmpty() && of.contains(stack.getItem())) {
                    held += stack.getCount();
                }
            }
            return held;
        }

        /** Both chests as a build with that to do has them, telling nobody. */
        private void fill(Role role, boolean filtered) {
            boolean full = role == Role.BACKED_UP || role == Role.FLOWING;
            for (int slot = 0; slot < SLOTS; slot++) {
                Item kind = KINDS.get(slot % KINDS.size());
                firstHolds.set(slot, filtered && slot < KEPT.size() ? new ItemStack(KEPT.get(slot), STACK)
                        : full ? new ItemStack(kind, STACK) : ItemStack.EMPTY);
                // Half full and every stack of it broken into: what arrives joins its kind, as in a chest in use.
                secondHolds.set(slot, role == Role.BACKED_UP ? new ItemStack(kind, STACK)
                        : slot < SLOTS / 2 ? new ItemStack(kind, STACK / 2) : ItemStack.EMPTY);
            }
        }

        /** Somebody has filled it, or carried off what was in it, and says so. */
        void begin(Role role, boolean filtered) {
            fill(role, filtered);
            first.setChanged();
            second.setChanged();
        }

        void open() {
            drawn = 0;
            arrived = 0;
            delivered = 0;
            strays = 0;
            weigh();
        }

        private void weigh() {
            firstBefore = held(firstHolds, KINDS);
            keptBefore = held(firstHolds, KEPT);
            secondBefore = held(secondHolds, KINDS);
        }

        /** Writes down what moved since the last look. */
        private void settle() {
            drawn += firstBefore + delivered - held(firstHolds, KINDS);
            arrived += held(secondHolds, KINDS) - secondBefore;
            strays += Math.abs(keptBefore - held(firstHolds, KEPT)) + held(secondHolds, KEPT);
        }

        void refill(boolean filtered) {
            settle();
            fill(Role.FLOWING, filtered);
            weigh();
        }
    }

    /** The thousand builds, in a flat world far from the hall the test itself stands in. */
    private static final class Builds {
        private static final int COLUMNS = 25;
        /** Rows of builds in a band: neighbours by number are neighbours in the field, so sixteen of them are in one network's reach. */
        private static final int DEEP = 4;
        private static final int A_BAND = COLUMNS * DEEP;
        private static final int CHUNK = 39;
        /** Every chunk with a build in it and the two rings round it do all a chunk does, as round a player. */
        private static final int HELD = 8;
        private final Site site;
        private final ServerLevel level;
        private final HeldChunks held;
        private final List<Pair> pairs = new ArrayList<>();
        /** Those with a build in them, in no order a place in the field would follow from. */
        private final List<ChunkPos> chunks;
        private final Vec3 middle;

        private Builds(GameTestHelper helper) {
            level = helper.getLevel();
            held = new HeldChunks(helper, CHUNK, CHUNK);
            held.hold(HELD);
            site = Site.of(helper);
            BlockPos centre = new ChunkPos(CHUNK, CHUNK).getMiddleBlockPosition(0);
            int ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING, centre.getX(), centre.getZ());
            middle = new Vec3(centre.getX() + 0.5, ground + 4, centre.getZ() + 0.5);
            Field items = TypicalBaseBenchmark.Base.reach(ChestBlockEntity.class);
            BlockPos corner = new BlockPos(centre.getX() - 2 * COLUMNS, ground, centre.getZ() - COUNT / COLUMNS);
            for (int index = 0; index < COUNT; index++) {
                int inBand = index % A_BAND;
                int column = inBand / DEEP;
                int row = index / A_BAND * DEEP + inBand % DEEP;
                // One free block between two builds in line and one between two side by side: no chest finds another
                // one to be a double chest with, and no pipe another pipe.
                pairs.add(new Pair(level, index, corner.offset(4 * column, 0, 2 * row), items));
            }
            chunks = new ArrayList<>(pairs.stream().map(pair -> new ChunkPos(pair.between)).distinct().toList());
            Collections.shuffle(chunks, new Random(COUNT));
        }

        static Builds raise(GameTestHelper helper) {
            Builds builds = new Builds(helper);
            LOGGER.info("[bench] rig pairs: {} builds in {} chunks on the ground from {} to {}", builds.pairs.size(), builds.chunks.size(),
                    builds.pairs.getFirst().from, builds.pairs.getLast().to);
            return builds;
        }

        /** The first number of the builds that share a network with this one where so many go on one. */
        static int network(Pair pair, int shared) {
            return pair.index - pair.index % A_BAND % shared;
        }

        /** Which of its network's channels that build has to itself. */
        static int channel(Pair pair, int shared) {
            return pair.index % A_BAND % shared;
        }

        static boolean lastOfNetwork(Pair pair, int shared) {
            return pair.index % A_BAND == A_BAND - 1 || channel(pair, shared) == shared - 1;
        }

        void clear() {
            for (Pair pair : pairs) {
                Collections.fill(pair.firstHolds, ItemStack.EMPTY);
                Collections.fill(pair.secondHolds, ItemStack.EMPTY);
                level.removeBlock(pair.from, false);
                level.removeBlock(pair.to, false);
            }
            PipeBenchmark.Watch.sweep(level);
            held.letGo();
        }
    }

    // ------------------------------------------------------------------ somebody near

    /**
     * A player in the middle of what is measured whose game is sent what a game is sent: the chunks, and what changes in them.
     * What a mover shows of itself costs nothing where nobody is near, and in a base somebody mostly is. The packets are
     * made and counted and go nowhere; the thread that would write them to the network is not the server's.
     */
    static final class Watcher {
        /** All of the field, and of the factory of {@link CellsBenchmark}, and no chunk that is not there without them. */
        private static final int SIGHT = 5;
        private static final int STILL_HERE = 20;
        private final ServerLevel level;
        private final int sawBefore;
        private final int ticksBefore;
        private final ServerPlayer player;
        private long packets;
        private int here;

        Watcher(ServerLevel level, Vec3 middle) {
            this.level = level;
            MinecraftServer server = level.getServer();
            sawBefore = server.getPlayerList().getViewDistance();
            ticksBefore = server.getPlayerList().getSimulationDistance();
            server.getPlayerList().setViewDistance(SIGHT);
            server.getPlayerList().setSimulationDistance(SIGHT);
            ClientInformation game = new ClientInformation("en_us", SIGHT, ChatVisiblity.FULL, true, 0, HumanoidArm.RIGHT, false, true);
            player = new ServerPlayer(server, level, new GameProfile(UUID.randomUUID(), "bench-near"), game);
            Connection connection = new Connection(PacketFlow.SERVERBOUND);
            new EmbeddedChannel(connection);
            new ServerGamePacketListenerImpl(server, connection, player, CommonListenerCookie.createInitial(player.getGameProfile(), false)) {
                @Override
                public void send(Packet<?> packet) {
                    packets++;
                }

                @Override
                public void send(Packet<?> packet, @Nullable PacketSendListener listener) {
                    packets++;
                }
            };
            player.moveTo(middle.x, middle.y, middle.z, 0, 0);
            level.addNewPlayer(player);
        }

        /**
         * What the server does for a player in its list: the next chunks go out, and the game says it has them. A game whose
         * player stands still says so every {@link #STILL_HERE} ticks, and only then is it shown what already stood there and
         * is an entity, as a node of Logistics Network is.
         */
        void tick() {
            player.connection.chunkSender.sendNextChunks(player);
            player.connection.chunkSender.onChunkBatchReceivedByClient(64);
            if (++here % STILL_HERE == 0) {
                level.getChunkSource().move(player);
            }
        }

        boolean sees(List<ChunkPos> all) {
            ChunkMap chunks = level.getChunkSource().chunkMap;
            return all.stream().allMatch(chunk -> chunks.getPlayers(chunk, false).contains(player));
        }

        /** What was sent to them so far. */
        long packets() {
            return packets;
        }

        void leave() {
            level.removePlayerImmediately(player, Entity.RemovalReason.UNLOADED_WITH_PLAYER);
            level.getServer().getPlayerList().setViewDistance(sawBefore);
            level.getServer().getPlayerList().setSimulationDistance(ticksBefore);
        }
    }

    // ------------------------------------------------------------------ the run

    /** What all builds together moved in a step. {@code packets}: what was sent to whoever stands near. */
    private record Moved(long drawn, long arrived, long delivered, long packets) {
    }

    private static final class Run extends FieldRun<Mover, Row, Moved> {
        private final Builds builds;
        private @Nullable Watcher near;
        private long packetsBefore;
        private List<Pair> due = List.of();

        Run(Builds builds, List<Supplier<Mover>> movers, Program program) {
            super(builds.level, PAIRS, program.name().toLowerCase(Locale.ROOT), movers, program.rows, program.baselines(), CHANGE, SETTLE);
            this.builds = builds;
        }

        @Override
        public String mover() {
            return String.join(", ", names()) + " between a thousand pairs of chests";
        }

        @Override
        int ticks(Row row) {
            return row.does().ticks;
        }

        @Override
        Row bare(Row row) {
            return new Row(row.does().alone(), Setting.PLACED, row.near());
        }

        @Override
        boolean can(Mover mover, Row row) {
            return mover.can(row);
        }

        @Override
        String cannot(Row row) {
            return row.set() == Setting.SAME ? "it cannot be set to " + SAME_RATE + " a tick" : "one send is more than a chest holds";
        }

        @Override
        List<ChunkPos> chunks() {
            return builds.chunks;
        }

        @Override
        void enter(Step<Row> step) {
            if (near != null && !step.row().near()) {
                near.leave();
                near = null;
            } else if (near == null && step.row().near()) {
                near = new Watcher(builds.level, builds.middle);
            }
        }

        /** The next ten builds: laid if the mover is new, set if its setting is, and filled for what they have to do. */
        @Override
        void change(Step<Row> step, int call) {
            Row row = step.row();
            for (Pair pair : builds.pairs.subList(call * A_TICK, (call + 1) * A_TICK)) {
                boolean filtered = !step.bare() && row.set().filters(pair);
                if (step.build()) {
                    mover.build(builds, pair);
                }
                if (step.refit() && row.set() != Setting.PLACED) {
                    mover.set(builds, pair, row.set(), filtered);
                }
                pair.begin(row.does().role(pair), filtered);
            }
        }

        @Override
        void look(Step<Row> step) {
            if (near != null && !near.sees(builds.chunks)) {
                wrong.add(step.row().named() + ": whoever stands in the middle does not see all of the field");
            }
        }

        @Override
        void open(Step<Row> step) {
            builds.pairs.forEach(Pair::open);
            packetsBefore = near == null ? 0 : near.packets;
        }

        @Override
        void between(Step<Row> step, boolean changed) {
            due = List.of();
            if (changed) {
                Row row = step.row();
                if (!step.bare() && row.does() == Load.FLOWING && mover != null && mover.works()) {
                    for (int pair = (int) (turn % REFILL); pair < COUNT; pair += REFILL) {
                        builds.pairs.get(pair).refill(row.set().filters(builds.pairs.get(pair)));
                    }
                }
                due = builds.pairs.stream().filter(pair -> isDue(pair, row.does().role(pair))).toList();
            }
            if (near != null) {
                near.tick();
            }
        }

        @Override
        void within(Step<Row> step) {
            for (Pair pair : due) {
                deliver(pair, step.row().does().role(pair));
            }
        }

        /** Each build has a tick of its own in the time between two deliveries. */
        private boolean isDue(Pair pair, Role role) {
            return role.delivered() && (turn + pair.index * 37L) % role.every == 0;
        }

        /** As a hopper or a machine puts it in, the chest telling whoever listens. Inside the window, for the chests alone as well. */
        private void deliver(Pair pair, Role role) {
            IItemHandler chest = builds.level.getCapability(Capabilities.ItemHandler.BLOCK, pair.from, Direction.UP);
            Item kind = KINDS.get((int) ((turn / role.every + pair.index) % KINDS.size()));
            ItemStack left = chest == null ? new ItemStack(kind, role.brings)
                    : ItemHandlerHelper.insertItem(chest, new ItemStack(kind, role.brings), false);
            if (!left.isEmpty()) {
                throw new GameTestAssertException("the rig: the first chest of build " + pair.index + " does not take what is brought");
            }
            pair.delivered += role.brings;
        }

        @Override
        Moved close(Step<Row> step, String named) {
            builds.pairs.forEach(Pair::settle);
            if (mover != null && mover.works()) {
                judge(step, named);
            }
            return new Moved(sum(pair -> pair.drawn), sum(pair -> pair.arrived), sum(pair -> pair.delivered),
                    near == null ? 0 : near.packets - packetsBefore);
        }

        private long sum(ToDoubleFunction<Pair> of) {
            return (long) builds.pairs.stream().mapToDouble(of).sum();
        }

        /** Whether the step just closed is a measurement of what its row is named for. */
        private void judge(Step<Row> step, String row) {
            Setting setting = step.row().set();
            double share = mover.perTick(builds, builds.pairs.get(1)) * step.ticks();
            long lost = 0;
            long strays = 0;
            int idle = 0;
            int restless = 0;
            int late = 0;
            for (Pair pair : builds.pairs) {
                Role role = step.row().does().role(pair);
                lost += Math.abs(pair.drawn - pair.arrived);
                strays += pair.strays;
                switch (role) {
                    case IDLE, BACKED_UP -> restless += pair.drawn != 0 || pair.arrived != 0 ? 1 : 0;
                    case MACHINE, FARM -> late += pair.firstBefore + pair.delivered - pair.drawn > role.brings ? 1 : 0;
                    case FLOWING -> idle += pair.arrived < share / 2 ? 1 : 0;
                }
            }
            long arrived = sum(pair -> pair.arrived);
            if (lost > 0) {
                wrong.add(row + ": " + lost + " items left a first chest and did not arrive, or arrived and had not left one");
            }
            if (strays > 0) {
                wrong.add(row + ": " + strays + " items moved that no filter names");
            }
            if (restless > 0) {
                wrong.add(row + ": something moved in " + restless + " builds that have nothing to move or nowhere to put it");
            }
            if (late > 0) {
                wrong.add(row + ": " + late + " builds have more than one delivery waiting: the mover does not keep up");
            }
            if (idle > 0) {
                wrong.add(row + ": " + idle + " builds moved less than half of what the mover is set to");
            }
            if (step.row().does() == Load.FLOWING) {
                double rate = arrived / (share * COUNT);
                if (rate < PipeBenchmark.HELD || rate > 2 - PipeBenchmark.HELD) {
                    wrong.add(String.format(Locale.ROOT, "%s: %.2f items a tick and build arrived where the mover is set to %.2f", row,
                            arrived / (double) (step.ticks() * COUNT), share / step.ticks()));
                }
                if (setting == Setting.SAME && Math.abs(share / step.ticks() - SAME_RATE) > 0.01) {
                    wrong.add(String.format(Locale.ROOT, "%s: set to %.2f a tick, not to the %.2f of the others", row, share / step.ticks(), SAME_RATE));
                }
            }
        }

        // -------------------------------------------------------------- the rows

        @Override
        String rate() {
            return mover.rate(builds, builds.pairs.get(1));
        }

        @Override
        boolean saved(Row row) {
            return row.does() == Load.MIX && !row.near();
        }

        @Override
        int count() {
            return COUNT;
        }

        private static long sum(List<Closed<Row, Moved>> with, ToLongFunction<Moved> of) {
            return with.stream().mapToLong(step -> of.applyAsLong(step.counted())).sum();
        }

        @Override
        long arrived(List<Closed<Row, Moved>> with) {
            return sum(with, Moved::arrived);
        }

        @Override
        String columns(Row row, List<Closed<Row, Moved>> with, long ticks) {
            String moved = String.format(Locale.ROOT, " drawn=%d arrived=%d delivered=%d a_build_a_tick=%.3f", sum(with, Moved::drawn),
                    arrived(with), sum(with, Moved::delivered), arrived(with) / (double) ticks / COUNT);
            return row.near() ? moved + String.format(Locale.ROOT, " packets_a_tick=%.1f", sum(with, Moved::packets) / (double) ticks) : moved;
        }

        @Override
        void remove(Mover mover) {
            mover.remove(builds);
        }

        @Override
        void clear() {
            if (near != null) {
                near.leave();
                near = null;
            }
            builds.clear();
        }
    }

    // ------------------------------------------------------------------ the movers

    private interface Mover extends FieldRun.AnyMover {
        default boolean can(Setting setting) {
            return true;
        }

        default boolean can(Row row) {
            return can(row.set());
        }

        /** What a player places in that build, and what they have to say for it to move anything from the first chest to the second. */
        void build(Builds builds, Pair pair);

        /** The same build at a setting past {@link Setting#PLACED}. */
        void set(Builds builds, Pair pair, Setting setting, boolean filtered);

        /** What that build is set to, read back from what stands there. */
        String rate(Builds builds, Pair pair);

        /** The same as items a tick. */
        double perTick(Builds builds, Pair pair);

        void remove(Builds builds);
    }

    private static final class Nobody implements Mover {
        @Override
        public String name() {
            return "nobody";
        }

        @Override
        public boolean works() {
            return false;
        }

        @Override
        public void build(Builds builds, Pair pair) {
        }

        @Override
        public void set(Builds builds, Pair pair, Setting setting, boolean filtered) {
        }

        @Override
        public String rate(Builds builds, Pair pair) {
            return "nothing";
        }

        @Override
        public double perTick(Builds builds, Pair pair) {
            return 0;
        }

        @Override
        public void remove(Builds builds) {
        }
    }

    /**
     * Ours: a pad on each chest, both in the block between them, the first one's Out and the second one's In switched on.
     * A network of its own for every build and an Energy Injector on it, or as many builds on one network as it has
     * channels. The injector is full when it is placed and lasts the run.
     */
    private static final class Pads implements Mover {
        private final int shared;
        /** What both pads of every build are fitted with as they are placed; null for the settings to say it. */
        private final @Nullable MachineTier tier;
        private final Map<Integer, UUID> networks = new HashMap<>();
        private final List<EnergyInjectorBlockEntity> injectors = new ArrayList<>();

        Pads(int shared) {
            this(shared, null);
        }

        Pads(int shared, @Nullable MachineTier tier) {
            this.shared = shared;
            this.tier = tier;
        }

        @Override
        public String name() {
            return tier != null ? "pads-" + tier.name().toLowerCase(Locale.ROOT) : shared > 1 ? "pads-shared" : "pads";
        }

        /** The last tier's send is more than there is in a first chest or room in a second one, however often they are filled and emptied. */
        @Override
        public boolean can(Row row) {
            return Mover.super.can(row) && (row.does() != Load.FLOWING || tier != MachineTier.ULTIMATE);
        }

        @Override
        public void build(Builds builds, Pair pair) {
            LinkNetworkManager manager = LogicPadTests.manager(builds.site.helper());
            PadFace first = FieldRigs.Pads.lay(builds.site, pair.from, Direction.EAST);
            PadFace second = FieldRigs.Pads.lay(builds.site, pair.to, Direction.WEST);
            int network = Builds.network(pair, shared);
            UUID joined = manager.join(first, networks.get(network), builds.site.player());
            if (joined == null || !joined.equals(manager.join(second, joined, builds.site.player()))) {
                throw new GameTestAssertException("the rig: the pads of build " + pair.index + " are on no network");
            }
            if (networks.put(network, joined) == null) {
                injectors.add(FieldRigs.Pads.injector(builds.site, pair.free, joined, 0));
            }
            PadChannel giving = giving(builds, pair);
            giving.setRole(false, true);
            giving.setRedstoneMode(PadAction.OUT, RedstoneMode.ALWAYS);
            if (tier != null) {
                fit(builds, pair, tier);
            }
            pad(builds, pair, Direction.EAST).link(Builds.channel(pair, shared), TransferKind.ITEM).setRole(true, false);
        }

        private static void fit(Builds builds, Pair pair, MachineTier tier) {
            FieldRigs.Pads.fit(pad(builds, pair, Direction.WEST), tier);
            FieldRigs.Pads.fit(pad(builds, pair, Direction.EAST), tier);
        }

        private static PadFace pad(Builds builds, Pair pair, Direction toChest) {
            return FieldRigs.Pads.at(builds.site, pair.between, toChest);
        }

        private PadChannel giving(Builds builds, Pair pair) {
            return pad(builds, pair, Direction.WEST).link(Builds.channel(pair, shared), TransferKind.ITEM);
        }

        @Override
        public void set(Builds builds, Pair pair, Setting setting, boolean filtered) {
            fit(builds, pair, MachineTier.GOLD);
            ItemStack filter = ItemStack.EMPTY;
            if (filtered) {
                FilterContents contents = FilterContents.EMPTY;
                for (Item kind : KINDS) {
                    contents = contents.add(FilterContents.Entry.ofItem(new ItemStack(kind)));
                }
                filter = ModItems.FILTER.toStack();
                FilterItem.setContents(filter, contents);
            }
            pad(builds, pair, Direction.WEST).filterHandler()
                    .setStackInSlot(PadFace.filterSlot(Builds.channel(pair, shared), TransferKind.ITEM), filter);
            PadChannel giving = giving(builds, pair);
            // Past the most the tier carries is what the window writes as "follows the tier".
            giving.setAmount(setting == Setting.SAME ? Math.round(SAME_RATE * giving.delayTicks()) : Integer.MAX_VALUE);
        }

        @Override
        public String rate(Builds builds, Pair pair) {
            PadChannel giving = giving(builds, pair);
            ItemStack tier = pad(builds, pair, Direction.WEST).upgradeHandler().getStackInSlot(PadFace.SLOT_TIER);
            return giving.amount() + " a send, a send every " + giving.delayTicks() + " ticks, "
                    + (tier.isEmpty() ? "no upgrade" : tier.getItem() + " in both pads") + ", " + networks.size() + " networks and injectors";
        }

        @Override
        public double perTick(Builds builds, Pair pair) {
            PadChannel giving = giving(builds, pair);
            return giving.amount() / (double) giving.delayTicks();
        }

        @Override
        public long paid() {
            return injectors.stream().mapToLong(injector -> injector.energyStorage().capacity() - injector.energyStorage().stored()).sum();
        }

        @Override
        public void remove(Builds builds) {
            for (Pair pair : builds.pairs) {
                builds.level.removeBlock(pair.between, false);
            }
            injectors.forEach(injector -> builds.level.removeBlock(injector.getBlockPos(), false));
            for (UUID network : networks.values()) {
                if (!LogicPadTests.manager(builds.site.helper()).delete(network, builds.site.player())) {
                    throw new GameTestAssertException("the rig: a network of the pads is still there");
                }
            }
        }
    }

    /** Pipez: one item pipe, its side on the first chest set to pull as the mod's wrench sets it, and the upgrade in that side. */
    private static final class Pipez implements Mover {
        private static final String FILTER = "de.maxhenkel.pipez.ItemFilter";
        private static final String TAGS = "de.maxhenkel.pipez.corelib.tag.TagUtils";
        private final Block pipe = CompatTests.block("pipez:item_pipe");
        private final Object itemType = PipeBenchmark.Pipez.itemType();
        private String upgrade = "no upgrade";

        @Override
        public String name() {
            return "pipez";
        }

        @Override
        public void build(Builds builds, Pair pair) {
            FieldRigs.Pipes.lay(builds.site, pipe, pair.from, Direction.EAST);
            FieldRigs.Pipes.pull(builds.level, pipe, pair.between, Direction.WEST);
            if (!FieldRigs.Pipes.joins(builds.level, pipe, pair.between, Direction.EAST)) {
                throw new GameTestAssertException("the rig: the pipe of build " + pair.index + " does not go into its second chest");
            }
        }

        @Override
        public void set(Builds builds, Pair pair, Setting setting, boolean filtered) {
            // The middle one of the five is the first that has a filter; the one before it carries the rate of the others.
            upgrade = setting == Setting.SAME ? "pipez:improved_upgrade" : "pipez:advanced_upgrade";
            // Before the filter, which is kept in the upgrade and gone with it.
            FieldRigs.Pipes.fit(builds.level, pair.between, Direction.WEST, upgrade);
            List<Object> lines = new ArrayList<>();
            if (filtered) {
                for (Item kind : KINDS) {
                    Object line = CompatTests.make(FILTER);
                    CompatTests.call(FILTER, line, "setTag", CompatTests.call(TAGS, null, "getItem", BuiltInRegistries.ITEM.getKey(kind).toString(), true));
                    lines.add(line);
                }
            }
            CompatTests.call(PipeBenchmark.Pipez.UPGRADES, builds.level.getBlockEntity(pair.between), "setFilters", Direction.WEST, itemType, lines);
        }

        private int read(Builds builds, Pair pair, String what) {
            return FieldRigs.Pipes.read(builds.level, pair.between, Direction.WEST, what);
        }

        @Override
        public String rate(Builds builds, Pair pair) {
            return read(builds, pair, "getRate") + " a pull, a pull every " + read(builds, pair, "getSpeed") + " ticks, " + upgrade;
        }

        @Override
        public double perTick(Builds builds, Pair pair) {
            return read(builds, pair, "getRate") / (double) read(builds, pair, "getSpeed");
        }

        @Override
        public void remove(Builds builds) {
            for (Pair pair : builds.pairs) {
                builds.level.removeBlock(pair.between, false);
            }
        }
    }

    /**
     * EnderIO: one item conduit. As placed it takes out of both chests and only on a redstone signal set to never, so it
     * moves nothing: a player opens the window of each side and sets the first to Extract, always active, and the second to
     * Insert. A better conduit is clicked onto the one that is there and keeps that.
     */
    private static final class EnderIO implements Mover {
        private static final String FILTER = "com.enderio.enderio.content.filters.item.general.EnderItemFilter";
        private static final String IGNORE_DAMAGE = "com.enderio.enderio.content.filters.item.general.DamageFilterMode";
        private static final String COMPONENTS = "com.enderio.enderio.init.EIODataComponents";
        private static final int EXTRACT_FILTER = 0;
        private Holder<?> conduit;

        @Override
        public String name() {
            return "enderio";
        }

        @Override
        public void build(Builds builds, Pair pair) {
            conduit = Conduits.of(builds.level, "item");
            BlockEntity bundle = Conduits.lay(builds.site, conduit, pair.from, Direction.EAST);
            Conduits.set(bundle, conduit, Direction.WEST, "withExtractRedstoneControl", Conduits.always());
            Conduits.set(bundle, conduit, Direction.EAST, "withIsInsert", true, "withIsExtract", false);
        }

        @Override
        public void set(Builds builds, Pair pair, Setting setting, boolean filtered) {
            if (setting == Setting.SAME) {
                // The first conduit has that rate already.
                return;
            }
            conduit = Conduits.of(builds.level, "enhanced_item");
            BlockEntity bundle = Conduits.add(builds.site, conduit, pair.between);
            ItemStack filter = ItemStack.EMPTY;
            if (filtered) {
                filter = new ItemStack(CompatTests.item("enderio:basic_item_filter"));
                put(filter, CompatTests.make(FILTER, KINDS.stream().map(ItemStack::new).toList(), false, false, Conduits.constant(IGNORE_DAMAGE, "IGNORE")));
            }
            Conduits.slots(bundle, conduit, Direction.WEST).setStackInSlot(EXTRACT_FILTER, filter);
        }

        @SuppressWarnings("unchecked")
        private static void put(ItemStack filter, Object contents) {
            filter.set((DataComponentType<Object>) Conduits.constant(COMPONENTS, "ITEM_FILTER"), contents);
        }

        @Override
        public String rate(Builds builds, Pair pair) {
            return Conduits.rate(conduit);
        }

        @Override
        public double perTick(Builds builds, Pair pair) {
            return Conduits.read(conduit, "transferRatePerCycle") / (double) Conduits.read(conduit, "networkTickRate");
        }

        @Override
        public void remove(Builds builds) {
            for (Pair pair : builds.pairs) {
                builds.level.removeBlock(pair.between, false);
            }
        }
    }

    /**
     * Translocators: one on each chest, both in the block between them. As placed both take out of their chest; a click with
     * an empty hand on the knob of the second turns it round. Glowstone dust clicked onto the first makes it carry a stack a
     * tick, and there is nothing between one item a tick and that. The filter is nine places in its own window.
     */
    private static final class Translocators implements Mover {
        private static final String TILE = "codechicken.multipart.block.TileMultipart";
        private static final String PART = "codechicken.translocators.part.ItemTranslocatorPart";
        private final Item item = CompatTests.item("translocators:item_translocator");
        /**
         */
        private final Cache<?, ?> shapes = shapes();

        private static Cache<?, ?> shapes() {
            try {
                return (Cache<?, ?>) FieldRun.field(CompatTests.foreign("codechicken.lib.raytracer.VoxelShapeCache"), "mergeShapeCache").get(null);
            } catch (IllegalAccessException thrown) {
                throw new GameTestAssertException("the rig: the shapes of CodeChicken Lib can not be read: " + thrown);
            }
        }

        @Override
        public long kept() {
            return shapes.size();
        }

        @Override
        public void forget() {
            shapes.invalidateAll();
        }

        @Override
        public String name() {
            return "translocators";
        }

        @Override
        public boolean can(Setting setting) {
            return setting != Setting.SAME;
        }

        private static Object part(Builds builds, Pair pair, Direction toChest) {
            BlockEntity tile = builds.level.getBlockEntity(pair.between);
            Object part = tile == null || !CompatTests.foreign(TILE).isInstance(tile) ? null
                    : CompatTests.call(TILE, tile, "getSlottedPart", toChest.ordinal());
            if (!CompatTests.foreign(PART).isInstance(part)) {
                throw new GameTestAssertException("the rig: build " + pair.index + " has no translocator on its chest in the " + toChest);
            }
            return part;
        }

        private static Object read(Object part, String field) {
            try {
                return CompatTests.foreign(PART).getField(field).get(part);
            } catch (ReflectiveOperationException thrown) {
                throw new GameTestAssertException("no " + PART + "." + field + ": another version of the mod?");
            }
        }

        /** A click at that point, from an eye that looks at it: the mod asks where the player looks, not what was clicked. */
        private static void clickAt(Builds builds, Pair pair, Vec3 eye, Vec3 point, ItemStack stack) {
            ServerPlayer player = builds.site.player();
            player.setShiftKeyDown(false);
            player.moveTo(eye.x, eye.y - player.getEyeHeight(), eye.z);
            player.lookAt(EntityAnchorArgument.Anchor.EYES, point);
            player.setItemInHand(InteractionHand.MAIN_HAND, stack);
            player.gameMode.useItemOn(player, builds.level, stack, InteractionHand.MAIN_HAND,
                    new BlockHitResult(point, Direction.UP, pair.between, false));
        }

        @Override
        public void build(Builds builds, Pair pair) {
            builds.site.lay(new ItemStack(item), pair.from, Direction.EAST);
            builds.site.lay(new ItemStack(item), pair.to, Direction.WEST);
            Object second = part(builds, pair, Direction.EAST);
            // Over the first chest and down into the gap, onto the knob in the middle of the second one's plate.
            Vec3 knob = Vec3.atCenterOf(pair.between).add(0.35, 0, 0);
            clickAt(builds, pair, knob.add(-1.2, 1, 0), knob, ItemStack.EMPTY);
            if (Boolean.TRUE.equals(read(second, "invert_redstone")) || !Boolean.TRUE.equals(read(part(builds, pair, Direction.WEST), "invert_redstone"))) {
                throw new GameTestAssertException("the rig: the translocators of build " + pair.index + " do not go from the first chest to the second");
            }
        }

        @Override
        public void set(Builds builds, Pair pair, Setting setting, boolean filtered) {
            Object first = part(builds, pair, Direction.WEST);
            Vec3 plate = Vec3.atCenterOf(pair.between).add(-0.4, 0, 0);
            clickAt(builds, pair, plate.add(1.2, 1, 0), plate, new ItemStack(Items.GLOWSTONE_DUST));
            if (!Boolean.TRUE.equals(read(first, "fast"))) {
                throw new GameTestAssertException("the rig: the first translocator of build " + pair.index + " did not take the glowstone");
            }
            ItemStack[] filters = (ItemStack[]) read(first, "filters");
            for (int slot = 0; slot < KINDS.size(); slot++) {
                // Clicked in with the stacks out of the chest: what lies on the filter is also the most it carries a tick.
                filters[slot] = filtered ? new ItemStack(KINDS.get(slot), STACK) : ItemStack.EMPTY;
            }
        }

        @Override
        public String rate(Builds builds, Pair pair) {
            return (Boolean.TRUE.equals(read(part(builds, pair, Direction.WEST), "fast")) ? "a stack a tick, glowstone in the first" : "1 a tick, as placed")
                    + ", the second turned round";
        }

        @Override
        public double perTick(Builds builds, Pair pair) {
            return Boolean.TRUE.equals(read(part(builds, pair, Direction.WEST), "fast")) ? STACK : 1;
        }

        @Override
        public void remove(Builds builds) {
            for (Pair pair : builds.pairs) {
                builds.level.removeBlock(pair.between, false);
            }
        }
    }

    /**
     * Logistics Network: a node on each chest and the block between them left empty. A node is on no network as it is placed
     * and all its channels are off, so a player opens the window of both. A network of its own for every build, or as many
     * builds on one as a node has channels.
     */
    private static final class LogisticsNetwork implements Mover {
        private final int shared;
        private final Map<Pair, List<Entity>> nodes = new HashMap<>();
        private final Map<Integer, List<Entity>> waiting = new HashMap<>();
        private final Map<Integer, UUID> networks = new HashMap<>();

        LogisticsNetwork(int shared) {
            this.shared = shared;
        }

        @Override
        public String name() {
            return shared > 1 ? "logisticsnetworks-shared" : "logisticsnetworks";
        }

        @Override
        public void build(Builds builds, Pair pair) {
            nodes.put(pair, List.of(Nodes.lay(builds.site, pair.from, Direction.EAST), Nodes.lay(builds.site, pair.to, Direction.WEST)));
            Nodes.open(nodes.get(pair).getFirst(), Builds.channel(pair, shared), "ITEM", true);
            Nodes.open(nodes.get(pair).getLast(), Builds.channel(pair, shared), "ITEM", false);
            int network = Builds.network(pair, shared);
            List<Entity> together = waiting.computeIfAbsent(network, key -> new ArrayList<>());
            together.addAll(nodes.get(pair));
            if (Builds.lastOfNetwork(pair, shared)) {
                networks.put(network, PipeBenchmark.LogisticsNetwork.join(builds.level, builds.site.player().getUUID(), waiting.remove(network)));
                PipeBenchmark.LogisticsNetwork.changed(builds.level, networks.get(network));
            }
        }

        private Object giving(Pair pair) {
            return Nodes.channel(nodes.get(pair).getFirst(), Builds.channel(pair, shared));
        }

        @Override
        public void set(Builds builds, Pair pair, Setting setting, boolean filtered) {
            nodes.get(pair).forEach(node -> Nodes.fit(node, "logisticsnetworks:gold_upgrade"));
            ItemStack filter = ItemStack.EMPTY;
            if (filtered) {
                filter = new ItemStack(CompatTests.item("logisticsnetworks:small_filter"));
                for (Item kind : KINDS) {
                    if (!Boolean.TRUE.equals(CompatTests.call("me.almana.logisticsnetworks.filter.FilterItemData", null, "addItem", filter,
                            new ItemStack(kind), builds.level.registryAccess()))) {
                        throw new GameTestAssertException("the rig: a filter of Logistics Network does not take " + kind);
                    }
                }
            }
            Object giving = giving(pair);
            Nodes.call(giving, "setFilterItem", 0, filter);
            Nodes.call(giving, "setBatchSize", setting == Setting.SAME ? (int) Math.round(SAME_RATE * (Integer) Nodes.call(giving, "getTickDelay"))
                    : Nodes.most(nodes.get(pair).getFirst(), "getItemOperationCap"));
            PipeBenchmark.LogisticsNetwork.changed(builds.level, networks.get(Builds.network(pair, shared)));
        }

        @Override
        public String rate(Builds builds, Pair pair) {
            return Nodes.rate(giving(pair)) + ", upgrade tier "
                    + CompatTests.call(PipeBenchmark.LogisticsNetwork.UPGRADES, null, "getUpgradeTier", nodes.get(pair).getFirst()) + " in both nodes, "
                    + networks.size() + " networks";
        }

        @Override
        public double perTick(Builds builds, Pair pair) {
            return Nodes.perTick(giving(pair));
        }

        @Override
        public void remove(Builds builds) {
            nodes.values().forEach(both -> both.forEach(Entity::discard));
            networks.values().forEach(network -> PipeBenchmark.LogisticsNetwork.takeDown(builds.level, network, List.of()));
        }
    }
}
