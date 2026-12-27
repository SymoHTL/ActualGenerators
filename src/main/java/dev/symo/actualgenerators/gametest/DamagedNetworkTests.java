package dev.symo.actualgenerators.gametest;

import com.mojang.logging.LogUtils;
import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.logistics.EnergyInjectorBlockEntity;
import dev.symo.actualgenerators.logistics.LinkNetworkManager;
import dev.symo.actualgenerators.logistics.NetworkOverview;
import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.logistics.PadRef;
import dev.symo.actualgenerators.logistics.Sharing;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.registry.ModBlocks;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.DimensionDataStorage;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.connection.ConnectionType;
import org.slf4j.Logger;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * All networks of a world are one file: a load that throws there is every network of every player gone, since the game goes on
 * with an empty one. A wrong value in it costs that value, at worst its own network, and the others are as they were.
 *
 * <p>The walk: two networks with all a network can have. Each value of their save is damaged on its own as in
 * {@link DamagedSaveTests}; the manager read from it takes the place of the server's own for a moment, ticks, moves items, is
 * shown to a player as the overview and the pad's window show it, and is saved again.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class DamagedNetworkTests {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String NAME = ActualGenerators.MODID + "_link_networks";
    private static final String NETWORKS = "Networks";
    private static final BlockPos UP = new BlockPos(0, 2, 0);
    private static final BlockPos INJECTOR = new BlockPos(4, 1, 4);

    private DamagedNetworkTests() {
    }

    @GameTest(template = "platform", batch = "damagedNetworks", timeoutTicks = 400)
    public static void aDamagedNetworkTakesNoOtherWithIt(GameTestHelper helper) {
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        LinkNetworkManager real = LogicPadTests.manager(helper);
        UUID one = network(helper, player, BlockPos.ZERO, "one");
        UUID other = network(helper, player, UP, "other");
        helper.startSequence().thenIdle(5).thenExecute(() -> {
            CompoundTag all = real.save(new CompoundTag(), helper.getLevel().registryAccess());
            ListTag two = new ListTag();
            for (Tag entry : all.getList(NETWORKS, Tag.TAG_COMPOUND)) {
                UUID id = ((CompoundTag) entry).getUUID("Id");
                if (id.equals(one) || id.equals(other)) {
                    two.add(entry);
                }
            }
            helper.assertTrue(two.size() == 2, "the rig: both networks are saved, but " + two.size());
            CompoundTag saved = new CompoundTag();
            saved.put(NETWORKS, two);
            Deque<DamagedSaveTests.Damage> damages = new ArrayDeque<>();
            DamagedSaveTests.walk(saved, "networks", save -> save, damages);
            helper.assertTrue(damages.size() > 300, "the rig: only " + damages.size() + " damages");
            Map<String, String> wrong = new LinkedHashMap<>();
            MinecraftServer server = helper.getLevel().getServer();
            DimensionDataStorage storage = server.overworld().getDataStorage();
            for (DamagedSaveTests.Damage damage : damages) {
                CompoundTag damaged = saved.copy();
                damage.done().accept(damaged);
                String fault;
                try {
                    fault = live(helper, player, storage, saved, damaged, damage.what());
                } finally {
                    storage.set(NAME, real);
                }
                if (fault != null && wrong.putIfAbsent(fault, damage.what()) == null) {
                    LOGGER.error("[networks] {}: {}", damage.what(), fault);
                }
            }
            LOGGER.info("[networks] {} damages, {} kinds of fault", damages.size(), wrong.size());
            if (!wrong.isEmpty()) {
                String told = wrong.entrySet().stream().map(it -> it.getValue() + ": " + it.getKey()).collect(Collectors.joining("; "));
                throw new GameTestAssertException(wrong.size() + " faults: " + told.substring(0, Math.min(800, told.length())));
            }
        }).thenSucceed();
    }

    /** A barrel that sends to another, with a label, a name on the channel, a member and an Energy Injector. */
    private static UUID network(GameTestHelper helper, ServerPlayer owner, BlockPos up, String name) {
        LinkNetworkManager manager = LogicPadTests.manager(helper);
        UUID id = manager.create(name, Level.OVERWORLD, owner);
        for (BlockPos chest : List.of(LogicPadTests.SOURCE, LogicPadTests.NEAR)) {
            LogicPadTests.barrel(helper, chest.offset(up));
            BlockPos at = chest.offset(up).south();
            LogicPadTests.pad(helper, at, Direction.NORTH);
            PadFace face = LogicPadTests.face(helper, at);
            manager.join(face, id);
            boolean sends = chest == LogicPadTests.SOURCE;
            face.link(LogicPadTests.ITEMS, TransferKind.ITEM).setRole(!sends, sends);
            face.setLabel(sends ? "from" : "to");
            manager.publish(face, owner);
        }
        helper.setBlock(INJECTOR.offset(up), ModBlocks.ENERGY_INJECTOR.get());
        EnergyInjectorBlockEntity injector = (EnergyInjectorBlockEntity) helper.getBlockEntity(INJECTOR.offset(up));
        injector.energyStorage().setEnergy(injector.energyStorage().capacity());
        manager.joinInjector(injector, id);
        manager.setChannelKind(id, LogicPadTests.ITEMS, TransferKind.ITEM, true);
        manager.setChannelName(id, 0, "ores");
        manager.invite(id, owner, UUID.randomUUID(), "ag-friend");
        manager.share(id, owner, Sharing.PUBLIC);
        manager.setColour(id, 0x336699);
        return id;
    }

    private static String live(GameTestHelper helper, ServerPlayer player, DimensionDataStorage storage, CompoundTag whole,
                               CompoundTag damaged, String what) {
        var registries = helper.getLevel().registryAccess();
        MinecraftServer server = helper.getLevel().getServer();
        String when = "loading, which costs every network of the world";
        try {
            LinkNetworkManager manager = LinkNetworkManager.load(damaged, registries);
            when = "saved";
            ListTag read = manager.save(new CompoundTag(), registries).getList(NETWORKS, Tag.TAG_COMPOUND);
            for (int place = 0; place < 2; place++) {
                if (what.startsWith("networks." + NETWORKS + "[" + (1 - place) + "]")
                        && !read.contains(whole.getList(NETWORKS, Tag.TAG_COMPOUND).getCompound(place))) {
                    return "the other network is not as it was";
                }
            }
            storage.set(NAME, manager);
            when = "ticking";
            for (int tick = 0; tick < 3; tick++) {
                LinkNetworkManager.onServerTick(new ServerTickEvent.Post(() -> true, server));
            }
            when = "shown";
            RegistryFriendlyByteBuf wire = new RegistryFriendlyByteBuf(Unpooled.buffer(), registries, ConnectionType.NEOFORGE);
            for (LinkNetworkManager.Summary summary : manager.summaries(player)) {
                LinkNetworkManager.Summary.STREAM_CODEC.encode(wire, summary);
                UUID id = summary.id();
                manager.passNow(id, helper.getLevel().getGameTime());
                NetworkOverview overview = manager.overview(id);
                if (overview != null) {
                    NetworkOverview.STREAM_CODEC.encode(wire, overview);
                }
                for (PadRef pad : manager.pads(id)) {
                    NetworkOverview.Pad shown = manager.overviewPad(id, pad);
                    if (shown != null) {
                        NetworkOverview.Pad.STREAM_CODEC.encode(wire, shown);
                    }
                }
                manager.overviewInjectors(id).forEach(injector -> NetworkOverview.Injector.STREAM_CODEC.encode(wire, injector));
                manager.members(id).forEach(member -> LinkNetworkManager.Member.STREAM_CODEC.encode(wire, member));
                manager.labels(id);
                manager.channelNames(id);
                manager.outOfReach(id, List.of());
            }
            wire.release();
            when = "opened at a pad";
            LogicPadTests.rightClick(helper, player, LogicPadTests.SOURCE_PAD, false);
            player.containerMenu.broadcastFullState();
            player.closeContainer();
            when = "gone over at the start of a server";
            manager.forgetVanished(server);
            when = "saved and read again";
            LinkNetworkManager.load(manager.save(new CompoundTag(), registries), registries);
        } catch (Throwable thrown) {
            return when + ": " + DamagedSaveTests.told(thrown);
        }
        return null;
    }
}
