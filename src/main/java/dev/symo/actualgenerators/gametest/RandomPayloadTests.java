package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.network.CraftingRecipePayload;
import dev.symo.actualgenerators.network.SetKeepPayload;
import dev.symo.actualgenerators.network.WindowBackPayload;
import dev.symo.actualgenerators.menu.Windows;
import dev.symo.actualgenerators.logistics.LinkedPlace;
import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.logistics.FilterContents;
import dev.symo.actualgenerators.logistics.LinkNetworkManager;
import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.logistics.PadSnapshot;
import dev.symo.actualgenerators.menu.NetworkPickerMenu;
import dev.symo.actualgenerators.network.ApplyPadConfigPayload;
import dev.symo.actualgenerators.network.CreateNetworkPayload;
import dev.symo.actualgenerators.network.DeletePadLabelPayload;
import dev.symo.actualgenerators.network.ImportPadConfigPayload;
import dev.symo.actualgenerators.network.InviteMemberPayload;
import dev.symo.actualgenerators.network.OpenGearPayload;
import dev.symo.actualgenerators.network.RenameNetworkPayload;
import dev.symo.actualgenerators.network.SetChannelNamePayload;
import dev.symo.actualgenerators.network.SetFilterPayload;
import dev.symo.actualgenerators.network.SetPadLabelPayload;
import dev.symo.actualgenerators.network.SetPadNumberPayload;
import dev.symo.actualgenerators.registry.ModDataComponents;
import dev.symo.actualgenerators.registry.ModItems;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.connection.ConnectionType;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.handling.ServerPayloadContext;
import net.neoforged.neoforge.network.registration.NetworkRegistry;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Supplier;

/**
 * A client that sends whatever it likes: every packet the server takes from one, filled at random and with bytes of it
 * changed, and buttons no window has, from a player who may use one network and not the other. The server goes on, the
 * other's pads and network stay as they are, the player's own can still be saved, read and sent, nothing is made or lost,
 * and no place far away is loaded for the asking.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class RandomPayloadTests {
    private static final BlockPos THEIRS = new BlockPos(1, 1, 1);
    private static final BlockPos THEIRS_TOO = new BlockPos(2, 1, 1);
    private static final BlockPos MINE = new BlockPos(3, 1, 1);
    private static final BlockPos MINE_TOO = new BlockPos(4, 1, 1);
    private static final int TICKS = 100 * RandomClickTests.ROUNDS;
    /** Packets a tick: more than {@code Costly} answers, and enough of those it does not count. */
    private static final int A_TICK = 40;
    private static final List<String> TEXTS = List.of("", " ", "ores", "\u00a7kxx", "{\"translate\":\"%1$s%1$s\"}", "\u0000\n\r\t",
            "\ud83d\ude00".repeat(12), "\ud800", "\u20ac".repeat(64), "*", "[", "\\", "a".repeat(24), "a".repeat(64));

    /** One packet a client may send: how one is filled and what the server does with it. */
    private record Sent<T extends CustomPacketPayload>(CustomPacketPayload.Type<T> type, Supplier<T> filled, BiConsumer<T, IPayloadContext> handler) {
        @SuppressWarnings("unchecked")
        void handle(CustomPacketPayload payload, IPayloadContext context) {
            handler.accept((T) payload, context);
        }
    }

    private RandomPayloadTests() {
    }

    @GameTest(template = "platform", batch = "random_payloads", timeoutTicks = 100_000_000)
    public static void aClientThatSendsAnythingChangesOnlyWhatIsItsOwn(GameTestHelper helper) {
        Rig rig = new Rig(helper);
        helper.startSequence().thenExecuteFor(TICKS, rig::tick).thenExecute(() -> {
            ActualGenerators.LOGGER.info("[random] payloads: {} sent, {} of them read, {} of these changed something, {} buttons, {} of them "
                    + "changed something, {} windows opened in {} tries, the heaviest pad {} bytes",
                    rig.sent, rig.read, rig.heeded, rig.pressed, rig.answered, rig.opened, rig.tried, rig.heaviest);
            helper.assertTrue(rig.opened > TICKS / 4, "windows are open: " + rig.opened + " in " + rig.tried + " tries");
            helper.assertTrue(rig.read * 3 > rig.sent, "most packets are read: " + rig.read + " of " + rig.sent);
            helper.assertTrue(rig.heeded > TICKS, "packets change what is the player's own: " + rig.heeded + " of " + rig.read);
            helper.assertTrue(rig.answered > TICKS / 4, "buttons change what is the player's own: " + rig.answered + " of " + rig.pressed);
        }).thenSucceed();
    }

    /** Every packet of ours the server takes is one the test above sends. */
    @GameTest(template = "empty")
    public static void everyPacketAClientMaySendIsSentAtRandom(GameTestHelper helper) {
        Set<String> played = new TreeSet<>();
        new Rig(helper, false).kinds.forEach(kind -> played.add(kind.type().id().getPath()));
        helper.assertValueEqual(played, Set.copyOf(taken().values()), "the packets sent at random");
        helper.succeed();
    }

    /**
     * A packet that belongs to an open window is heard while that window may be open; any other says no more than that a
     * changed client wants something done somewhere, and the server asks how far away its player stands. Every one of
     * those has its line here, as a pad and a player walked off.
     */
    @GameTest(template = "platform")
    public static void aPacketWithoutAWindowIsHeardOnlyWithinReach(GameTestHelper helper) {
        Set<String> anywhere = new TreeSet<>();
        taken().forEach((packet, id) -> {
            if (Arrays.stream(packet.getRecordComponents()).noneMatch(part -> part.getName().equals("containerId"))) {
                anywhere.add(id);
            }
        });
        helper.assertValueEqual(anywhere, Set.of(ApplyPadConfigPayload.TYPE.id().getPath(), OpenGearPayload.TYPE.id().getPath()),
                "the packets that name no window");
        // open_gear says nothing at all: what it opens is in the hands of whoever sent it, or worn (ArcSuitTests.theKeyOpensWhatIsAtHandWithATabForEachPiece).

        ServerPlayer player = LogicPadTests.testPlayer(helper, "ag-reach");
        LogicPadTests.barrel(helper, MINE);
        LogicPadTests.barrel(helper, THEIRS);
        PadFace from = LogicPadTests.face(helper, MINE.south());
        PadFace to = LogicPadTests.face(helper, THEIRS.south());
        BlockPos at = helper.absolutePos(THEIRS.south());
        from.setLabel("copied");
        ItemStack card = ModItems.CONFIG_CARD.toStack();
        card.set(ModDataComponents.PAD_CONFIG.get(), PadSnapshot.of(from));
        player.setItemInHand(InteractionHand.MAIN_HAND, card);
        Vec3 beside = Vec3.atCenterOf(at);
        ApplyPadConfigPayload paste = new ApplyPadConfigPayload(at, Direction.NORTH, false);
        player.setPos(beside.add(24, 0, 0));
        ApplyPadConfigPayload.handle(paste, new ServerPayloadContext(player.connection, ApplyPadConfigPayload.TYPE.id()));
        helper.assertValueEqual(to.label(), "", "the label of a pad 24 blocks away");
        player.setPos(beside.add(2, 0, 0));
        ApplyPadConfigPayload.handle(paste, new ServerPayloadContext(player.connection, ApplyPadConfigPayload.TYPE.id()));
        helper.assertValueEqual(to.label(), "copied", "the label of a pad beside the player");
        to.setLabel("");
        player.setGameMode(GameType.SPECTATOR);
        player.setPos(beside.add(2, 0, 0));
        ApplyPadConfigPayload.handle(paste, new ServerPayloadContext(player.connection, ApplyPadConfigPayload.TYPE.id()));
        helper.assertValueEqual(to.label(), "", "the label of a pad beside somebody who only looks on");
        helper.succeed();
    }

    /** What the server takes from a client: each packet's class, and its id. */
    private static Map<Class<?>, String> taken() {
        Map<Class<?>, String> taken = new HashMap<>();
        for (var scanned : ModList.get().getModFileById(ActualGenerators.MODID).getFile().getScanResult().getClasses()) {
            if (scanned.interfaces().stream().noneMatch(each -> each.getClassName().equals(CustomPacketPayload.class.getName()))) {
                continue;
            }
            try {
                Class<?> packet = Class.forName(scanned.clazz().getClassName());
                CustomPacketPayload.Type<?> type = (CustomPacketPayload.Type<?>) packet.getField("TYPE").get(null);
                if (NetworkRegistry.getCodec(type.id(), ConnectionProtocol.PLAY, PacketFlow.SERVERBOUND) != null) {
                    taken.put(packet, type.id().getPath());
                }
            } catch (ReflectiveOperationException unreadable) {
                throw new GameTestAssertException("a packet without a TYPE to read: " + scanned.clazz().getClassName());
            }
        }
        if (taken.size() <= 5) {
            throw new GameTestAssertException("the rig: packets are found, " + taken.size());
        }
        return taken;
    }

    private static final class Rig {
        private final GameTestHelper helper;
        private final RandomSource random = RandomSource.create(20261227);
        private final ServerPlayer owner;
        private final ServerPlayer guest;
        private final List<Sent<?>> kinds;
        private final Deque<String> last = new ArrayDeque<>();
        private UUID theirs;
        private String theirsBefore = "";
        private Tally expected = new Tally();
        private List<Tag> own = List.of();
        private String theirText = "";
        private int waited;
        private int sent;
        private int read;
        /** Packets and buttons after which something of the guest's own is another than before. */
        private int heeded;
        private int answered;
        private int pressed;
        private int tried;
        private int opened;
        private int heaviest;

        Rig(GameTestHelper helper) {
            this(helper, true);
            for (BlockPos at : List.of(THEIRS, THEIRS_TOO, MINE, MINE_TOO)) {
                LogicPadTests.barrel(helper, at);
            }
            LinkNetworkManager manager = LogicPadTests.manager(helper);
            theirs = manager.create("Theirs", helper.getLevel().dimension(), owner);
            UUID mine = manager.create("Mine", helper.getLevel().dimension(), guest);
            for (BlockPos at : List.of(THEIRS, THEIRS_TOO)) {
                manager.join(pad(at), theirs);
                pad(at).setLabel("theirs");
            }
            for (BlockPos at : List.of(MINE, MINE_TOO)) {
                manager.join(pad(at), mine);
            }
            theirText = PadSnapshot.of(pad(THEIRS)).toText();
            guest.setPos(helper.absoluteVec(new Vec3(2.5, 2.0, 3.5)));
            guest.getInventory().clearContent();
            guest.getInventory().add(ModItems.FILTER.toStack(16));
            guest.getInventory().add(ModItems.LINKING_TOOL.toStack());
            for (PadSnapshot config : List.of(PadSnapshot.of(pad(THEIRS)), PadSnapshot.of(pad(MINE)))) {
                ItemStack card = ModItems.CONFIG_CARD.toStack();
                card.set(ModDataComponents.PAD_CONFIG.get(), config);
                guest.getInventory().add(card);
            }
            expected = things();
        }

        Rig(GameTestHelper helper, boolean ready) {
            this.helper = helper;
            this.owner = LogicPadTests.testPlayer(helper, "ag-owner");
            this.guest = LogicPadTests.testPlayer(helper, "ag-guest");
            this.kinds = List.of(
                    new Sent<>(SetFilterPayload.TYPE, () -> new SetFilterPayload(window(), number(), entry()), SetFilterPayload::handle),
                    new Sent<>(CreateNetworkPayload.TYPE, () -> new CreateNetworkPayload(window(), text(24)), CreateNetworkPayload::handle),
                    // Read and not answered: a name nobody here has is looked up on the internet.
                    new Sent<>(InviteMemberPayload.TYPE, () -> new InviteMemberPayload(window(), text(16)), (payload, context) -> {
                    }),
                    new Sent<>(RenameNetworkPayload.TYPE, () -> new RenameNetworkPayload(window(), network(), text(24)), RenameNetworkPayload::handle),
                    new Sent<>(SetPadNumberPayload.TYPE, () -> new SetPadNumberPayload(window(), number(), large()), SetPadNumberPayload::handle),
                    new Sent<>(SetPadLabelPayload.TYPE, () -> new SetPadLabelPayload(window(), text(64), random.nextBoolean()), SetPadLabelPayload::handle),
                    new Sent<>(DeletePadLabelPayload.TYPE, () -> new DeletePadLabelPayload(window(), random.nextBoolean() ? "theirs" : text(64)), DeletePadLabelPayload::handle),
                    new Sent<>(ImportPadConfigPayload.TYPE, () -> new ImportPadConfigPayload(window(), config()), ImportPadConfigPayload::handle),
                    new Sent<>(ApplyPadConfigPayload.TYPE, () -> new ApplyPadConfigPayload(place(), Direction.getRandom(random), random.nextBoolean()),
                            ApplyPadConfigPayload::handle),
                    new Sent<>(OpenGearPayload.TYPE, OpenGearPayload::new, OpenGearPayload::handle),
                    new Sent<>(SetChannelNamePayload.TYPE, () -> new SetChannelNamePayload(window(), number(), text(64)), SetChannelNamePayload::handle),
                    // Nothing here has a window for these two: StoreAddOnTests and CraftingAddOnTests send them into their own.
                    new Sent<>(SetKeepPayload.TYPE, () -> new SetKeepPayload(window(), large()), SetKeepPayload::handle),
                    new Sent<>(CraftingRecipePayload.TYPE, () -> new CraftingRecipePayload(window(), ResourceLocation.withDefaultNamespace("chest")),
                            CraftingRecipePayload::handle),
                    new Sent<>(WindowBackPayload.TYPE, () -> new WindowBackPayload(window()), WindowBackPayload::handle));
        }

        private void tick() {
            // The other's network settles first: what a label stands for is noted as its pads are heard of.
            if (waited++ < 10) {
                theirsBefore = theirState();
                return;
            }
            own = ownState();
            for (int act = 0; act < A_TICK; act++) {
                String done = "?";
                try {
                    done = act();
                } catch (RuntimeException | StackOverflowError thrown) {
                    fail("the server throws " + thrown + " at " + (thrown.getStackTrace().length == 0 ? "?" : thrown.getStackTrace()[0]), done);
                }
                last.addLast(done);
                if (last.size() > 4) {
                    last.removeFirst();
                }
            }
            guest.containerMenu.broadcastChanges();
            same("the other's pads or network are not what they were", theirsBefore, theirState());
            if (!things().equals(expected)) {
                fail("things are made or lost: " + things().since(expected), "");
            }
            for (BlockPos at : List.of(MINE, MINE_TOO)) {
                if (theirs.equals(pad(at).networkId())) {
                    fail("a pad is on the other's network", "");
                }
                comesBack(at);
            }
        }

        private String act() {
            int chance = random.nextInt(100);
            if (chance < 8 || guest.containerMenu == guest.inventoryMenu && chance < 60) {
                return open();
            }
            if (chance < 20) {
                int button = number();
                pressed++;
                // As the game's own handler does.
                if (guest.containerMenu.stillValid(guest) && guest.containerMenu.clickMenuButton(guest, button)) {
                    guest.containerMenu.broadcastChanges();
                }
                answered += somethingChanged() ? 1 : 0;
                return "button " + button;
            }
            return send(kinds.get(random.nextInt(kinds.size())));
        }

        private String send(Sent<?> kind) {
            sent++;
            ResourceLocation id = kind.type().id();
            StreamCodec<FriendlyByteBuf, CustomPacketPayload> codec = codec(id);
            RegistryFriendlyByteBuf buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess(), ConnectionType.NEOFORGE);
            CustomPacketPayload got;
            try {
                codec.encode(buffer, kind.filled().get());
                spoil(buffer);
                got = codec.decode(buffer);
            } catch (RuntimeException unread) {
                // The connection of such a client is cut, and nothing else happens.
                return id.getPath() + " unread";
            } finally {
                buffer.release();
            }
            read++;
            BlockPos far = got instanceof ApplyPadConfigPayload apply ? apply.pos() : guest.blockPosition();
            boolean there = isThere(far);
            String what = got.toString();
            what = what.length() > 160 ? what.substring(0, 160) : what;
            last.addLast(what);
            kind.handle(got, new ServerPayloadContext(guest.connection, id));
            heeded += somethingChanged() ? 1 : 0;
            if (!there && isThere(far)) {
                fail("a place far away is loaded for the asking", what);
            }
            return "answered";
        }

        /** One packet in three with a few bytes changed, cut short or drawn out. */
        private void spoil(ByteBuf buffer) {
            if (random.nextInt(3) != 0 || buffer.writerIndex() == 0) {
                return;
            }
            for (int times = 1 + random.nextInt(3); times > 0; times--) {
                buffer.setByte(random.nextInt(buffer.writerIndex()), random.nextInt(256));
            }
            if (random.nextInt(8) == 0) {
                buffer.writerIndex(random.nextInt(buffer.writerIndex()));
            }
        }

        private String open() {
            guest.closeContainer();
            tried++;
            String how = tryToOpen();
            if (guest.containerMenu != guest.inventoryMenu) {
                opened++;
            }
            own = ownState();
            return how;
        }

        private String tryToOpen() {
            BlockPos at = List.of(MINE, MINE_TOO, THEIRS).get(random.nextInt(3));
            switch (random.nextInt(4)) {
                case 0 -> {
                    Windows.openAt(guest, new LinkedPlace(helper.absolutePos((random.nextBoolean() ? MINE : MINE_TOO).south()), Direction.NORTH));
                    return "opens a pad";
                }
                case 1 -> {
                    LinkedPlace place = new LinkedPlace(helper.absolutePos(at.south()), Direction.NORTH);
                    if (random.nextBoolean()) {
                        // As out of the pad's own window.
                        Windows.openAt(guest, place);
                        Windows.openFrom(guest, viewer -> Windows.openAt(viewer, place), viewer -> NetworkPickerMenu.open(viewer, helper.getLevel(), place));
                    } else {
                        NetworkPickerMenu.open(guest, helper.getLevel(), place);
                    }
                    return "opens the picker of " + at.toShortString();
                }
                default -> {
                    guest.getInventory().selected = random.nextInt(5);
                    guest.getMainHandItem().use(helper.getLevel(), guest, InteractionHand.MAIN_HAND);
                    return "uses " + guest.getMainHandItem().getItem();
                }
            }
        }

        // ------------------------------------------------------------------ what a packet is filled with

        private int window() {
            return random.nextInt(12) == 0 ? number() : guest.containerMenu.containerId;
        }

        private int number() {
            return switch (random.nextInt(10)) {
                case 0 -> random.nextInt();
                case 1 -> Integer.MAX_VALUE - random.nextInt(3);
                case 2 -> Integer.MIN_VALUE + random.nextInt(3);
                case 3 -> -1 - random.nextInt(3);
                case 4, 5 -> random.nextInt(2_000);
                default -> random.nextInt(40);
            };
        }

        private long large() {
            return switch (random.nextInt(5)) {
                case 0 -> random.nextLong();
                case 1 -> Long.MAX_VALUE - random.nextInt(3);
                case 2 -> Long.MIN_VALUE + random.nextInt(3);
                default -> number();
            };
        }

        private String text(int most) {
            String text = TEXTS.get(random.nextInt(TEXTS.size()));
            return text.length() > most ? text.substring(0, most) : text;
        }

        private UUID network() {
            List<LinkNetworkManager.Summary> known = LogicPadTests.manager(helper).summaries(guest);
            return switch (random.nextInt(4)) {
                case 0 -> theirs;
                case 1 -> new UUID(random.nextLong(), random.nextLong());
                default -> known.isEmpty() ? theirs : known.get(random.nextInt(known.size())).id();
            };
        }

        private BlockPos place() {
            BlockPos near = helper.absolutePos(List.of(THEIRS, THEIRS_TOO, MINE, MINE_TOO).get(random.nextInt(4)).south());
            return switch (random.nextInt(6)) {
                case 0 -> new BlockPos(random.nextInt(), random.nextInt(), random.nextInt());
                case 1 -> near.offset(random.nextInt(4_000) - 2_000, 0, random.nextInt(4_000) - 2_000);
                case 2 -> near.offset(random.nextInt(5) - 2, random.nextInt(3) - 1, random.nextInt(5) - 2);
                default -> near;
            };
        }

        private FilterContents.Entry entry() {
            return switch (random.nextInt(4)) {
                case 0 -> FilterContents.Entry.ofTag(ResourceLocation.withDefaultNamespace("logs"));
                case 1 -> FilterContents.Entry.ofMod(random.nextBoolean() ? "minecraft" : "nobodys");
                default -> {
                    Item item = BuiltInRegistries.ITEM.byId(random.nextInt(BuiltInRegistries.ITEM.size()));
                    yield FilterContents.Entry.ofItem(new ItemStack(item));
                }
            };
        }

        /** A pad's settings as text: the guest's own or the other's, with a few signs of it changed. */
        private String config() {
            StringBuilder text = new StringBuilder(random.nextInt(3) == 0 ? theirText : PadSnapshot.of(pad(random.nextBoolean() ? MINE : MINE_TOO)).toText());
            if (random.nextInt(3) == 0) {
                return text.toString();
            }
            for (int times = random.nextInt(4); times > 0; times--) {
                int at = random.nextInt(text.length());
                switch (random.nextInt(3)) {
                    case 0 -> text.setCharAt(at, (char) (32 + random.nextInt(95)));
                    case 1 -> text.insert(at, random.nextInt(2) == 0 ? "9" : "-");
                    default -> {
                        // A number many times what it was.
                        if (Character.isDigit(text.charAt(at))) {
                            text.insert(at, "999999999");
                        }
                    }
                }
            }
            return text.toString();
        }

        // ------------------------------------------------------------------ what has to hold

        /** What the guest may change: its two pads, what it carries, and the networks (the other's is watched apart). */
        private List<Tag> ownState() {
            HolderLookup.Provider registries = helper.getLevel().registryAccess();
            return List.of(pad(MINE).host().saveWithoutMetadata(registries), pad(MINE_TOO).host().saveWithoutMetadata(registries),
                    guest.getInventory().save(new ListTag()), LogicPadTests.manager(helper).save(new CompoundTag(), registries));
        }

        private boolean somethingChanged() {
            List<Tag> before = own;
            own = ownState();
            return !own.equals(before);
        }

        private String theirState() {
            HolderLookup.Provider registries = helper.getLevel().registryAccess();
            StringBuilder all = new StringBuilder();
            for (BlockPos at : List.of(THEIRS, THEIRS_TOO)) {
                all.append(pad(at).host().saveWithoutMetadata(registries)).append('\n');
            }
            CompoundTag saved = LogicPadTests.manager(helper).save(new CompoundTag(), registries);
            for (String key : saved.getAllKeys()) {
                for (Tag each : saved.getList(key, Tag.TAG_COMPOUND)) {
                    if (each instanceof CompoundTag network && network.getAllKeys().stream().anyMatch(inside -> network.hasUUID(inside) && network.getUUID(inside).equals(theirs))) {
                        all.append(network).append('\n');
                    }
                }
            }
            return all.toString();
        }

        /** What is in the guest's hands and in every pad; what is written on it is the guest's to change. */
        private Tally things() {
            Tally all = new Tally();
            all.add(plain(guest.containerMenu.getCarried()));
            for (int slot = 0; slot < guest.getInventory().getContainerSize(); slot++) {
                all.add(plain(guest.getInventory().getItem(slot)));
            }
            for (BlockPos at : List.of(THEIRS, THEIRS_TOO, MINE, MINE_TOO)) {
                for (var handler : List.of(pad(at).filterHandler(), pad(at).upgradeHandler())) {
                    for (int slot = 0; slot < handler.getSlots(); slot++) {
                        all.add(plain(handler.getStackInSlot(slot)));
                    }
                }
            }
            return all;
        }

        private static ItemStack plain(ItemStack stack) {
            return stack.isEmpty() ? ItemStack.EMPTY : new ItemStack(stack.getItem(), stack.getCount());
        }

        /** A pad saved, read and saved again is the same pad. */
        private void comesBack(BlockPos at) {
            HolderLookup.Provider registries = helper.getLevel().registryAccess();
            BlockEntity host = pad(at).host();
            CompoundTag saved = host.saveWithFullMetadata(registries);
            heaviest = Math.max(heaviest, saved.sizeInBytes());
            BlockEntity again = BlockEntity.loadStatic(host.getBlockPos(), host.getBlockState(), saved.copy(), registries);
            same("a pad does not come back as it was saved", saved.toString(),
                    again == null ? "nothing" : again.saveWithFullMetadata(registries).toString());
        }

        private void same(String what, String before, String after) {
            int at = 0;
            while (at < Math.min(after.length(), before.length()) && after.charAt(at) == before.charAt(at)) {
                at++;
            }
            if (at < Math.max(after.length(), before.length())) {
                fail(what + ": " + around(before, at) + " -> " + around(after, at), "");
            }
        }

        private static String around(String text, int at) {
            return text.substring(Math.max(0, at - 90), Math.min(text.length(), at + 90));
        }

        private boolean isThere(BlockPos at) {
            return helper.getLevel().getChunkSource().getChunkNow(at.getX() >> 4, at.getZ() >> 4) != null;
        }

        private PadFace pad(BlockPos barrel) {
            return LogicPadTests.face(helper, barrel.south());
        }

        private void fail(String what, String now) {
            String all = (what + "; the last: " + String.join(" | ", last) + " | " + now).replaceAll("[^ -~]", "?");
            ActualGenerators.LOGGER.info("[random] payloads, packet {}: {}", sent, all);
            throw new GameTestAssertException(all.substring(0, Math.min(600, all.length())));
        }

        @SuppressWarnings("unchecked")
        private static StreamCodec<FriendlyByteBuf, CustomPacketPayload> codec(ResourceLocation id) {
            return (StreamCodec<FriendlyByteBuf, CustomPacketPayload>) (StreamCodec<?, ?>)
                    NetworkRegistry.getCodec(id, ConnectionProtocol.PLAY, PacketFlow.SERVERBOUND);
        }
    }
}
