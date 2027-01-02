package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.logistics.LogicPadBlock;
import dev.symo.actualgenerators.logistics.LinkNetworkManager;
import dev.symo.actualgenerators.logistics.LogicPadBlockEntity;
import dev.symo.actualgenerators.logistics.PadChannel;
import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.logistics.PadRef;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.logistics.EnergyInjectorBlockEntity;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.UUID;
import java.util.function.Function;

/**
 * A server that stopped without its last save comes back with every chunk and every file of ours of another moment: a chunk is written
 * ten seconds after it changed, the networks with the game's own save every five minutes. Here pads, labels, tiers, injectors and
 * networks are played with at random, and then each block is put back as it was at a moment of its own and the networks as they were
 * at another. What a pad and its network say of each other has to agree again within a few ticks, a start after that has to change
 * nothing any more, and everything has to go on working.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public class KilledServerTests {
    private static final String NETWORKS_FILE = ActualGenerators.MODID + "_link_networks";
    private static final int ROUNDS = 40 * RandomClickTests.ROUNDS;
    /** Ticks of play a server may have lost. */
    private static final int PLAY = 40;
    private static final int SETTLE = 6;
    private static final int ROUND = PLAY + 3 * SETTLE;
    private static final int PADS = 8;
    private static final int INJECTORS = 3;
    private static final List<String> LABELS = List.of("", "feed", "drain");

    private KilledServerTests() {
    }

    @GameTest(template = "field", batch = "killed_server", timeoutTicks = 100_000_000)
    public static void padsAndNetworksOfOtherMomentsFindTogetherAgain(GameTestHelper helper) {
        Rig rig = new Rig(helper);
        List<String> wrong = new ArrayList<>();
        // A sequence and not onEachTick, which lays down one entry for every tick of the timeout and walks them all.
        helper.startSequence().thenExecuteFor(ROUNDS * ROUND, () -> {
            int now = rig.ticks++ % ROUND;
            if (now == 0) {
                rig.wrong = null;
            }
            if (rig.wrong == null) {
                rig.tick(now);
                if (rig.wrong != null) {
                    wrong.add(rig.wrong);
                }
            }
        }).thenExecute(() -> {
            rig.clear();
            wrong.forEach(line -> ActualGenerators.LOGGER.info("[random] {}", line));
            helper.assertTrue(wrong.isEmpty(), wrong.size() + " of " + ROUNDS + " servers that were killed came back wrong, each in the log as [random]; the first: "
                    + (wrong.isEmpty() ? "" : wrong.getFirst().substring(0, Math.min(600, wrong.getFirst().length()))));
        }).thenSucceed();
    }

    /** The picker says what a network has without looking, and a network with anything on it is not deleted. */
    @GameTest(template = "field", batch = "killed_server_injector", timeoutTicks = 200)
    public static void anInjectorBrokenAfterTheLastSaveOfTheNetworksIsCountedNoLonger(GameTestHelper helper) {
        Rig rig = new Rig(helper);
        BlockPos spot = rig.injectors.getFirst();
        UUID network = rig.manager().create("alone", helper.getLevel().dimension(), rig.player);
        EnergyInjectorBlockEntity injector = LogicPadTests.injectorAt(helper, spot);
        injector.setPlacer(rig.player.getUUID());
        rig.manager().joinInjector(injector, network, rig.player);
        helper.startSequence()
                .thenIdle(SETTLE)
                .thenExecute(() -> {
                    Moment before = rig.moment();
                    helper.assertValueEqual(rig.manager().injectorCount(network), 1, "the rig: injectors of the network");
                    helper.destroyBlock(spot);
                    Moment after = rig.moment();
                    rig.putBack(before.networks, at -> after);
                    helper.assertValueEqual(rig.manager().injectorCount(network), 1, "the rig: injectors the older file counts");
                })
                .thenIdle(SETTLE)
                .thenExecute(() -> {
                    helper.assertValueEqual(rig.manager().injectorCount(network), 0, "injectors of a network whose one injector is gone");
                    helper.assertTrue(rig.manager().delete(network, rig.player), "a network with nothing on it is deleted");
                })
                .thenSucceed();
    }

    /** One moment of everything there is in the rig. */
    private record Moment(CompoundTag networks, Map<BlockPos, Stood> blocks) {
    }

    private record Stood(BlockState state, @Nullable CompoundTag saved) {
    }

    private static final class Rig {
        private final GameTestHelper helper;
        private final ServerLevel level;
        private final HolderLookup.Provider registries;
        private final ServerPlayer player;
        private final List<BlockPos> pads = new ArrayList<>();
        private final List<BlockPos> injectors = new ArrayList<>();
        private final List<Moment> moments = new ArrayList<>();
        private final List<String> played = new ArrayList<>();
        /** The networks of this rig: those nobody owns, which other tests left behind, are everybody's. */
        private final List<UUID> made = new ArrayList<>();
        private long seed;
        private RandomSource random = RandomSource.create();
        private int ticks;
        private String settled = "";
        private @Nullable String wrong;

        private Rig(GameTestHelper helper) {
            this.helper = helper;
            this.level = helper.getLevel();
            this.registries = level.registryAccess();
            this.player = LogicPadTests.testPlayer(helper);
            player.moveTo(helper.absoluteVec(new BlockPos(10, 2, 10).getCenter()));
            for (int index = 0; index < PADS; index++) {
                helper.setBlock(new BlockPos(2 + 2 * index, 1, 2), Blocks.BARREL);
                pads.add(new BlockPos(2 + 2 * index, 1, 3));
            }
            for (int index = 0; index < INJECTORS; index++) {
                injectors.add(new BlockPos(2 + 3 * index, 1, 7));
            }
        }

        private LinkNetworkManager manager() {
            return LogicPadTests.manager(helper);
        }

        private void tick(int now) {
            try {
                if (now == 0) {
                    begin();
                }
                if (now < PLAY) {
                    act();
                    moments.add(moment());
                } else if (now == PLAY) {
                    killed();
                } else if (now == PLAY + SETTLE) {
                    agree("after a kill");
                    settled = summary();
                    Moment stop = moment();
                    putBack(stop.networks, at -> stop);
                } else if (now == PLAY + 2 * SETTLE) {
                    agree("after a stop and a start behind that");
                    if (!summary().equals(settled)) {
                        throw new GameTestAssertException("a clean start changed what a kill left\nbefore " + settled + "\nafter  " + summary());
                    }
                    for (int press = 0; press < 20; press++) {
                        act();
                    }
                } else if (now == PLAY + 3 * SETTLE - 1) {
                    agree("after some play behind that");
                }
            } catch (RuntimeException fault) {
                wrong = "seed " + seed + ", tick " + now + ": " + (fault instanceof GameTestAssertException ? fault.getMessage() : fault + " at " + fault.getStackTrace()[0]) + " | " + String.join("; ", played);
            }
        }

        private void begin() {
            clear();
            seed = Long.getLong("actualgenerators.seed", random.nextLong());
            random = RandomSource.create(seed);
            moments.clear();
            played.clear();
            for (int press = 0; press < 40; press++) {
                act();
            }
        }

        /** Nothing of the rig stands, and no network of its player's is left. */
        private void clear() {
            pads.forEach(at -> helper.setBlock(at, Blocks.AIR));
            injectors.forEach(at -> helper.setBlock(at, Blocks.AIR));
            sweep();
            for (UUID id : mine()) {
                manager().delete(id, player);
            }
        }

        private void sweep() {
            Plot.all(helper, ItemEntity.class).forEach(ItemEntity::discard);
        }

        private List<UUID> mine() {
            return made.stream().filter(id -> manager().exists(id)).toList();
        }

        // -------------------------------------------------------------- play

        private void act() {
            int what = random.nextInt(18);
            BlockPos at = pads.get(random.nextInt(pads.size()));
            PadFace face = padAt(at);
            List<UUID> networks = mine();
            UUID network = networks.isEmpty() ? null : networks.get(random.nextInt(networks.size()));
            String did = switch (what) {
                case 0, 1, 2 -> {
                    if (face != null) {
                        yield "";
                    }
                    LogicPadTests.pad(helper, at, Direction.NORTH);
                    LogicPadTests.face(helper, at).setPlacer(player.getUUID());
                    yield "pad " + at.getX();
                }
                case 3 -> {
                    if (face == null) {
                        yield "";
                    }
                    helper.destroyBlock(at);
                    yield "broke " + at.getX();
                }
                case 4, 5, 6 -> {
                    if (face == null || network == null) {
                        yield "";
                    }
                    manager().join(face, network, player);
                    yield at.getX() + " joins " + name(network);
                }
                case 7 -> {
                    if (face == null) {
                        yield "";
                    }
                    manager().leave(face);
                    yield at.getX() + " leaves";
                }
                case 8, 9 -> {
                    if (face == null || face.networkId() == null) {
                        yield "";
                    }
                    String label = LABELS.get(random.nextInt(LABELS.size()));
                    boolean push = random.nextBoolean();
                    manager().relabel(face, label, push, player);
                    yield at.getX() + " is called '" + label + "'" + (push ? ", pushed" : "");
                }
                case 10 -> {
                    if (network == null) {
                        yield "";
                    }
                    String label = LABELS.get(1 + random.nextInt(LABELS.size() - 1));
                    manager().deleteLabel(network, label, player);
                    yield "label '" + label + "' of " + name(network) + " deleted";
                }
                case 11, 12 -> {
                    if (face == null) {
                        yield "";
                    }
                    PadChannel card = face.link(random.nextInt(2), random.nextBoolean() ? TransferKind.ITEM : TransferKind.FLUID);
                    boolean in = random.nextBoolean();
                    boolean out = random.nextBoolean();
                    card.setRole(in, out);
                    card.setAmount(1 + random.nextInt(8));
                    manager().publish(face, player);
                    yield at.getX() + " has a card, in " + in + ", out " + out;
                }
                case 13 -> {
                    if (face == null) {
                        yield "";
                    }
                    ItemStack tier = switch (random.nextInt(3)) {
                        case 0 -> ItemStack.EMPTY;
                        case 1 -> ModItems.IRON_TIER_UPGRADE.toStack();
                        default -> ModItems.GOLD_TIER_UPGRADE.toStack();
                    };
                    face.upgradeHandler().setStackInSlot(PadFace.SLOT_TIER, tier);
                    manager().publishTier(face, player);
                    yield at.getX() + " gets " + tier;
                }
                case 14 -> {
                    if (networks.size() >= 3) {
                        yield "";
                    }
                    made.add(manager().create("net " + random.nextInt(1_000), level.dimension(), player));
                    yield name(made.getLast()) + " made";
                }
                case 15 -> {
                    if (network == null || random.nextInt(3) > 0) {
                        yield "";
                    }
                    String gone = name(network);
                    yield gone + (manager().delete(network, player) ? " deleted" : " can not be deleted");
                }
                case 16 -> {
                    BlockPos spot = injectors.get(random.nextInt(injectors.size()));
                    EnergyInjectorBlockEntity injector = injectorAt(spot);
                    if (injector == null) {
                        LogicPadTests.injectorAt(helper, spot).setPlacer(player.getUUID());
                        yield "injector " + spot.getX();
                    }
                    if (random.nextInt(4) == 0) {
                        helper.destroyBlock(spot);
                        yield "broke injector " + spot.getX();
                    }
                    manager().joinInjector(injector, network, player);
                    yield "injector " + spot.getX() + " joins " + name(network);
                }
                default -> {
                    if (network == null) {
                        yield "";
                    }
                    String name = "named " + random.nextInt(1_000);
                    manager().rename(network, player, name);
                    manager().setChannelName(network, random.nextInt(2), name);
                    yield name;
                }
            };
            if (!did.isEmpty()) {
                played.add(did);
            }
            sweep();
        }

        private String name(@Nullable UUID id) {
            return id == null ? "none" : id.toString().substring(0, 4);
        }

        private @Nullable PadFace padAt(BlockPos at) {
            return level.getBlockEntity(helper.absolutePos(at)) instanceof LogicPadBlockEntity block ? block.face(Direction.NORTH) : null;
        }

        private @Nullable EnergyInjectorBlockEntity injectorAt(BlockPos at) {
            return level.getBlockEntity(helper.absolutePos(at)) instanceof EnergyInjectorBlockEntity injector ? injector : null;
        }

        // -------------------------------------------------------------- the kill

        private Moment moment() {
            Map<BlockPos, Stood> blocks = new HashMap<>();
            for (List<BlockPos> spots : List.of(pads, injectors)) {
                for (BlockPos at : spots) {
                    BlockEntity entity = level.getBlockEntity(helper.absolutePos(at));
                    blocks.put(at, new Stood(helper.getBlockState(at), entity == null ? null : entity.saveWithFullMetadata(registries)));
                }
            }
            return new Moment(manager().save(new CompoundTag(), registries), blocks);
        }

        private void killed() {
            int networks = random.nextInt(moments.size());
            StringBuilder told = new StringBuilder("KILLED, networks of ").append(networks).append(", blocks of");
            Map<BlockPos, Moment> each = new HashMap<>();
            for (List<BlockPos> spots : List.of(pads, injectors)) {
                for (BlockPos at : spots) {
                    int of = random.nextInt(moments.size());
                    each.put(at, moments.get(of));
                    told.append(' ').append(of);
                }
            }
            played.add(told.toString());
            putBack(moments.get(networks).networks, each::get);
        }

        /** Every block and the networks as a start reads them: nothing that stood before says goodbye to the networks that come. */
        private void putBack(CompoundTag networks, Function<BlockPos, Moment> of) {
            Map<BlockPos, Stood> blocks = new HashMap<>();
            for (List<BlockPos> spots : List.of(pads, injectors)) {
                for (BlockPos at : spots) {
                    blocks.put(at, of.apply(at).blocks.get(at));
                    helper.setBlock(at, Blocks.AIR);
                }
            }
            sweep();
            level.getServer().overworld().getDataStorage().set(NETWORKS_FILE, LinkNetworkManager.load(networks.copy(), registries));
            blocks.forEach((at, stood) -> {
                BlockPos pos = helper.absolutePos(at);
                level.setBlock(pos, stood.state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                if (stood.saved != null) {
                    level.removeBlockEntity(pos);
                    BlockEntity back = BlockEntity.loadStatic(pos, stood.state, stood.saved.copy(), registries);
                    if (back == null) {
                        throw new GameTestAssertException("the rig: nothing loads at " + at);
                    }
                    level.setBlockEntity(back);
                }
            });
        }

        // -------------------------------------------------------------- what has to hold

        private void agree(String when) {
            List<String> wrong = new ArrayList<>();
            String late = manager().wrongSchedule();
            if (late != null) {
                wrong.add(late);
            }
            Map<UUID, Set<PadRef>> worn = new HashMap<>();
            Map<String, String> settings = new HashMap<>();
            Map<UUID, int[]> kinds = new HashMap<>();
            for (BlockPos at : pads) {
                PadFace face = padAt(at);
                if (helper.getBlockState(at).is(ModBlocks.LOGIC_PAD.get()) != (face != null)
                        || face != null && !helper.getBlockState(at).getValue(LogicPadBlock.FACE_PROPERTIES.get(Direction.NORTH))) {
                    wrong.add("the block at " + at.getX() + " and its pad do not agree");
                }
                if (face == null || face.networkId() == null || !manager().exists(face.networkId())) {
                    continue;
                }
                UUID id = face.networkId();
                worn.computeIfAbsent(id, none -> new HashSet<>()).add(face.ref());
                for (int channel = 0; channel < 2; channel++) {
                    for (TransferKind kind : List.of(TransferKind.ITEM, TransferKind.FLUID)) {
                        PadChannel card = face.linkIfSet(channel, kind);
                        if (card != null && card.participates()) {
                            kinds.computeIfAbsent(id, none -> new int[2])[channel] |= 1 << kind.ordinal();
                        }
                    }
                }
                String told = settings.putIfAbsent(name(id) + face.label(), saved(face));
                if (!face.label().isEmpty() && told != null && !told.equals(saved(face))) {
                    wrong.add("two pads wear the label '" + face.label() + "' of " + name(id) + ", one set to " + told + " and one to " + saved(face));
                }
                if (!manager().pads(id).contains(face.ref())) {
                    wrong.add("pad " + at.getX() + " says " + name(id) + ", which does not know it");
                }
                if (!face.networkName().equals(manager().networkName(id))) {
                    wrong.add("pad " + at.getX() + " calls its network " + face.networkName() + " and not " + manager().networkName(id));
                }
                if (!face.label().isEmpty() && !manager().knowsLabel(id, face.label())) {
                    wrong.add("pad " + at.getX() + " wears the label '" + face.label() + "' that " + name(id) + " does not know");
                }
            }
            for (UUID id : mine()) {
                for (int channel = 0; channel < 2; channel++) {
                    int carried = kinds.getOrDefault(id, new int[2])[channel];
                    if (manager().channelKinds(id, channel) != carried) {
                        wrong.add(name(id) + " carries the kinds " + manager().channelKinds(id, channel) + " on channel " + channel + ", and its pads' cards say " + carried);
                    }
                }
                for (PadRef ref : manager().pads(id)) {
                    if (!worn.getOrDefault(id, Set.of()).contains(ref)) {
                        wrong.add(name(id) + " counts a pad at " + ref.at().pos().toShortString() + " that is not there");
                    }
                }
                int joined = (int) injectors.stream().map(this::injectorAt).filter(found -> found != null && id.equals(found.networkId())).count();
                if (manager().injectorCount(id) != joined) {
                    wrong.add(name(id) + " counts " + manager().injectorCount(id) + " injectors, and " + joined + " say so");
                }
            }
            if (!wrong.isEmpty()) {
                throw new GameTestAssertException(when + ": " + String.join("; ", wrong));
            }
        }

        /** What pads, injectors and networks say of themselves, in one order. */
        private String summary() {
            Map<String, String> all = new TreeMap<>();
            for (BlockPos at : pads) {
                PadFace face = padAt(at);
                all.put("pad " + at.getX(), face == null ? "none" : name(face.networkId()) + "/" + face.label() + "/" + face.tier() + "/" + cards(face));
            }
            for (BlockPos at : injectors) {
                EnergyInjectorBlockEntity injector = injectorAt(at);
                all.put("injector " + at.getX(), injector == null ? "none" : name(injector.networkId()));
            }
            for (UUID id : mine()) {
                all.put("net " + name(id), manager().networkName(id) + "/" + manager().pads(id).size() + "/" + manager().injectorCount(id) + "/"
                        + new TreeSet<>(manager().labels(id)) + "/" + manager().channelKinds(id, 0) + "/" + manager().channelKinds(id, 1));
            }
            return all.toString();
        }

        /** Its settings as they are set, whatever its tier makes of them. */
        private static String saved(PadFace face) {
            StringBuilder text = new StringBuilder();
            for (int channel = 0; channel < 2; channel++) {
                for (TransferKind kind : List.of(TransferKind.ITEM, TransferKind.FLUID)) {
                    PadChannel card = face.linkIfSet(channel, kind);
                    text.append(card == null || card.isBlank() ? "-" : card.save());
                }
            }
            return text.toString();
        }

        private static String cards(PadFace face) {
            StringBuilder text = new StringBuilder();
            for (int channel = 0; channel < 2; channel++) {
                for (TransferKind kind : List.of(TransferKind.ITEM, TransferKind.FLUID)) {
                    PadChannel card = face.linkIfSet(channel, kind);
                    text.append(card == null || card.isBlank() ? "-" : (card.insertEnabled() ? "i" : "") + (card.extractEnabled() ? "o" : "") + card.amount());
                }
            }
            return text.toString();
        }
    }
}
