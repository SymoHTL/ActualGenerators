package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.menu.PickerWindowText;
import dev.symo.actualgenerators.menu.Windows;
import dev.symo.actualgenerators.logistics.LinkedPlace;
import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.item.ConfigCardItem;
import dev.symo.actualgenerators.item.FilterItem;
import dev.symo.actualgenerators.item.TierUpgradeItem;
import dev.symo.actualgenerators.logistics.AmountExpression;
import dev.symo.actualgenerators.logistics.ChannelSettings;
import dev.symo.actualgenerators.logistics.Distribution;
import dev.symo.actualgenerators.logistics.EnergyInjectorBlockEntity;
import dev.symo.actualgenerators.logistics.FilterContents;
import dev.symo.actualgenerators.logistics.LinkNetworkManager;
import dev.symo.actualgenerators.logistics.LinkReach;
import dev.symo.actualgenerators.logistics.LogicPadBlock;
import dev.symo.actualgenerators.logistics.LogicPadBlockEntity;
import dev.symo.actualgenerators.logistics.NetworkOverview;
import dev.symo.actualgenerators.logistics.PadAction;
import dev.symo.actualgenerators.logistics.PadChannel;
import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.logistics.PadSnapshot;
import dev.symo.actualgenerators.logistics.Sharing;
import dev.symo.actualgenerators.logistics.SignalSource;
import dev.symo.actualgenerators.machine.IoMode;
import dev.symo.actualgenerators.machine.MachineBlockEntity;
import dev.symo.actualgenerators.machine.MachineEnergyStorage;
import dev.symo.actualgenerators.machine.MachineTier;
import dev.symo.actualgenerators.machine.RedstoneMode;
import dev.symo.actualgenerators.machine.RelativeSide;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.menu.EnergyInjectorMenu;
import dev.symo.actualgenerators.menu.LogicPadMenu;
import dev.symo.actualgenerators.menu.NetworkOverviewMenu;
import dev.symo.actualgenerators.menu.NetworkPickerMenu;
import dev.symo.actualgenerators.menu.PadWindowText;
import dev.symo.actualgenerators.network.InventoryNewsPayload;
import dev.symo.actualgenerators.network.ModNetwork;
import dev.symo.actualgenerators.processing.ResonanceCrusherBlockEntity;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModDataComponents;
import dev.symo.actualgenerators.registry.ModItems;
import com.mojang.authlib.GameProfile;
import com.mojang.logging.LogUtils;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.CompressionDecoder;
import net.minecraft.network.Connection;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.PacketSendListener;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.RedStoneWireBlock;
import net.minecraft.world.level.block.RedstoneLampBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.network.connection.ConnectionType;
import net.neoforged.neoforge.network.registration.NetworkRegistry;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * What a Logic Pad network promises: that a channel told what to carry moves it between pads, and
 * that every switch on the pad, and every click of the tool, does exactly what it says.
 *
 * <p>Most of these run the real path — the network's own tick, its capability lookups and its
 * transfer — rather than calling the mover directly, because the interesting failures live in the
 * wiring between those and not in the arithmetic. The tool and the windows are driven through
 * {@code ServerPlayerGameMode} and the menus' own button handlers, which is what a mouse reaches.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class LogicPadTests {
    private static final String EMPTY = "empty";
    private static final String PLATFORM = "platform";
    private static final String ARENA = "arena";
    private static final String FIELD = "field";

    static final BlockPos SOURCE = new BlockPos(1, 1, 1);
    static final BlockPos SOURCE_PAD = new BlockPos(1, 1, 2);
    static final BlockPos NEAR = new BlockPos(2, 1, 1);
    static final BlockPos NEAR_PAD = new BlockPos(2, 1, 2);
    static final BlockPos FAR = new BlockPos(4, 1, 1);
    static final BlockPos FAR_PAD = new BlockPos(4, 1, 2);
    static final BlockPos INJECTOR = new BlockPos(2, 2, 4);

    // The platform template's floor lands on helper-relative y=1, so a rig that is placed rather
    // than set has to stand a layer above the one the set-block tests write straight into.
    private static final BlockPos FROM = new BlockPos(1, 2, 1);
    private static final BlockPos FROM_PAD = new BlockPos(1, 2, 2);
    private static final BlockPos TO = new BlockPos(2, 2, 1);
    private static final BlockPos TO_PAD = new BlockPos(2, 2, 2);

    // Any colour carries anything once told to; these are the ones the rigs here use.
    static final int ITEMS = 0;
    private static final int ENERGY = 4;
    /**
     * What a test of the whole path moves: four sends of an untiered item pad, which carries
     * four a send every ten ticks (eight a second). The path is the point, not the volume.
     */
    static final int LOT = 16;

    private LogicPadTests() {
    }

    // ------------------------------------------------------------------ the whole path

    /** Two pads, one channel told what it carries, one end told to send, and the stuff moves. */
    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void twoPadsMoveItemsOnceAChannelCarriesThem(GameTestHelper helper) {
        helper.startSequence()
                .thenExecute(() -> {
                    barrel(helper, SOURCE).setItem(0, new ItemStack(Items.COBBLESTONE, LOT));
                    barrel(helper, NEAR);
                    linkAll(helper, SOURCE_PAD, NEAR_PAD);
                    items(helper, SOURCE_PAD).setRole(false, true);
                    items(helper, SOURCE_PAD).setRedstoneMode(PadAction.OUT, RedstoneMode.ALWAYS);
                    items(helper, NEAR_PAD).setRole(true, false);
                })
                .thenIdle(60)
                .thenExecute(() -> {
                    helper.assertValueEqual(count(helper, NEAR, Items.COBBLESTONE), LOT,
                            "the receiving pad takes everything the sending pad has");
                    helper.assertValueEqual(count(helper, SOURCE, Items.COBBLESTONE), 0,
                            "and the source is emptied rather than copied");
                })
                .thenSucceed();
    }

    /** A network carries nothing until a pad has a card on. No colour has a job by default, and none has to be given one. */
    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void aFreshNetworkCarriesNothingUntilTold(GameTestHelper helper) {
        helper.startSequence()
                .thenExecute(() -> {
                    barrel(helper, SOURCE).setItem(0, new ItemStack(Items.COBBLESTONE, LOT));
                    barrel(helper, NEAR);
                    linkAll(helper, SOURCE_PAD, NEAR_PAD);

                    LinkNetworkManager manager = manager(helper);
                    UUID network = face(helper, SOURCE_PAD).networkId();
                    for (int channel = 0; channel < PadFace.CHANNELS; channel++) {
                        helper.assertTrue(manager.channelKinds(network, channel) == 0,
                                "a fresh network's channel " + channel + " carries nothing");
                    }
                })
                .thenIdle(40)
                .thenExecute(() -> {
                    helper.assertValueEqual(count(helper, NEAR, Items.COBBLESTONE), 0, "pads with no card on move nothing");
                    items(helper, SOURCE_PAD).setRole(false, true);
                    items(helper, SOURCE_PAD).setRedstoneMode(PadAction.OUT, RedstoneMode.ALWAYS);
                    items(helper, NEAR_PAD).setRole(true, false);
                    helper.assertTrue(manager(helper).channelCarries(face(helper, NEAR_PAD).networkId(), ITEMS, TransferKind.ITEM),
                            "a card on at one pad puts its kind on the channel for the whole network");
                })
                .thenIdle(60)
                .thenExecute(() -> helper.assertValueEqual(count(helper, NEAR, Items.COBBLESTONE), LOT,
                        "and telling the channel what it carries is all that was missing"))
                .thenSucceed();
    }

    /**
     * Energy goes the same way, through the machine's own sided capability — so a face the machine
     * keeps shut stays shut, and the pad never gets to go round it.
     */
    @GameTest(template = PLATFORM, timeoutTicks = 400)
    public static void energyCrossesANetworkAtItsRatedSpeed(GameTestHelper helper) {
        int ticks = 120;

        helper.startSequence()
                .thenExecute(() -> {
                    // Not side by side: two banks that touch share what they hold without a pad.
                    helper.setBlock(SOURCE, ModBlocks.SURGE_BANK.get());
                    helper.setBlock(FAR, ModBlocks.SURGE_BANK.get());
                    openEnergy(machine(helper, SOURCE));
                    openEnergy(machine(helper, FAR));
                    machine(helper, SOURCE).energyStorage()
                            .setEnergy(machine(helper, SOURCE).energyStorage().capacity());

                    pad(helper, SOURCE_PAD, Direction.NORTH);
                    pad(helper, FAR_PAD, Direction.NORTH);
                    linkAll(helper, SOURCE_PAD, FAR_PAD);
                    face(helper, SOURCE_PAD).link(ENERGY, TransferKind.ENERGY).setRole(false, true);
                    face(helper, SOURCE_PAD).link(ENERGY, TransferKind.ENERGY).setRedstoneMode(PadAction.OUT, RedstoneMode.ALWAYS);
                    face(helper, FAR_PAD).link(ENERGY, TransferKind.ENERGY).setRole(true, false);
                })
                .thenIdle(ticks)
                .thenExecute(() -> {
                    long moved = machine(helper, FAR).energyStorage().stored();
                    PadChannel link = face(helper, SOURCE_PAD).link(ENERGY, TransferKind.ENERGY);
                    long perSend = link.amount();
                    int delay = link.delayTicks();
                    long sends = ticks / delay;

                    helper.assertTrue(moved > 0, "a linked pair moves FE at all");
                    // Amount every Delay ticks is the promise, so the window holds about that many
                    // sends' worth; slack only for the clock edges at either end.
                    helper.assertTrue(moved >= perSend * (sends - 2),
                            "an untiered pad sends " + perSend + " FE every " + delay + " ticks, so about "
                                    + perSend * sends + " FE in " + ticks + " ticks, but moved " + moved);
                })
                .thenSucceed();
    }

    /**
     * A send is Amount FE, but a receiver rated below that takes it a tick's worth per capability
     * call. One call per send moved a crusher's 1,000 FE/t into it once per Delay, a tenth of its
     * rate; the two banks above never showed it, their faces taking 20,000 at a time.
     */
    @GameTest(template = PLATFORM, timeoutTicks = 400)
    public static void aReceiverRatedBelowTheSendStillFillsAtItsOwnRate(GameTestHelper helper) {
        int ticks = 80;

        helper.startSequence()
                .thenExecute(() -> {
                    helper.setBlock(SOURCE, ModBlocks.SURGE_BANK.get());
                    helper.setBlock(NEAR, ModBlocks.RESONANCE_CRUSHER.get());
                    openEnergy(machine(helper, SOURCE));
                    openEnergy(machine(helper, NEAR));
                    machine(helper, SOURCE).energyStorage()
                            .setEnergy(machine(helper, SOURCE).energyStorage().capacity());

                    pad(helper, SOURCE_PAD, Direction.NORTH);
                    pad(helper, NEAR_PAD, Direction.NORTH);
                    linkAll(helper, SOURCE_PAD, NEAR_PAD);
                    face(helper, SOURCE_PAD).link(ENERGY, TransferKind.ENERGY).setRole(false, true);
                    face(helper, SOURCE_PAD).link(ENERGY, TransferKind.ENERGY).setRedstoneMode(PadAction.OUT, RedstoneMode.ALWAYS);
                    face(helper, NEAR_PAD).link(ENERGY, TransferKind.ENERGY).setRole(true, false);
                })
                .thenIdle(ticks)
                .thenExecute(() -> {
                    MachineEnergyStorage sink = machine(helper, NEAR).energyStorage();
                    PadChannel link = face(helper, SOURCE_PAD).link(ENERGY, TransferKind.ENERGY);
                    int rate = sink.getMaxReceive();
                    int delay = link.delayTicks();

                    helper.assertTrue(link.amount() > (long) rate * delay,
                            "the send has to be bigger than the receiver takes in a Delay, or the test proves nothing");
                    helper.assertTrue(sink.capacity() > (long) rate * ticks, "and the receiver has to outlast the test");
                    long expected = (long) rate * (ticks - 2 * delay);
                    helper.assertTrue(sink.stored() >= expected,
                            "a " + rate + " FE/t receiver should have taken about " + (long) rate * ticks
                                    + " FE in " + ticks + " ticks, but took " + sink.stored());
                })
                .thenSucceed();
    }

    /**
     * The tool through the game's own interaction order: a click on a pad opens the picker, the
     * picker makes a network or picks one, and both pads end up on the same one.
     */
    @GameTest(template = PLATFORM)
    public static void theToolPutsTwoPadsOnOneNetworkThroughThePicker(GameTestHelper helper) {
        barrel(helper, SOURCE);
        barrel(helper, NEAR);
        ServerPlayer player = testPlayer(helper);
        player.setItemInHand(InteractionHand.MAIN_HAND, ModItems.LINKING_TOOL.toStack());

        // Other tests share this server, so the list is never empty and the name has to be ours.
        String name = "Picker test";
        rightClick(helper, player, SOURCE_PAD, false);
        NetworkPickerMenu picker = picker(helper, player);
        helper.assertTrue(picker.current() == null, "a fresh pad is on no network");
        helper.assertTrue(picker.choices().stream().noneMatch(choice -> choice.name().equals(name)),
                "and the network is not there before it is made");
        picker.create(player, name);
        helper.assertTrue(face(helper, SOURCE_PAD).isLinked(), "creating one puts the pad on it");
        helper.assertValueEqual(face(helper, SOURCE_PAD).networkName(), name, "under the name it was given");
        helper.assertTrue(player.containerMenu == player.inventoryMenu, "and the picker closes");

        rightClick(helper, player, NEAR_PAD, false);
        helper.assertTrue(picker(helper, player).choices().stream().anyMatch(choice -> choice.name().equals(name)),
                "the second pad is offered the network the first made");
        pick(helper, player, name);
        helper.assertValueEqual(face(helper, NEAR_PAD).networkId(), face(helper, SOURCE_PAD).networkId(),
                "and picking it puts both pads on the same network, which is the entire point of the tool");

        // A linked pad hands the tool to its own window; the picker is a click further, on the network line.
        rightClick(helper, player, NEAR_PAD, false);
        padWindow(helper, player).clickMenuButton(player, LogicPadMenu.BUTTON_NETWORK_PICK);
        picker = picker(helper, player);
        helper.assertValueEqual(picker.current(), face(helper, SOURCE_PAD).networkId(),
                "the picker knows which network the pad is on");
        picker.clickMenuButton(player, NetworkPickerMenu.BUTTON_LEAVE);
        helper.assertTrue(!face(helper, NEAR_PAD).isLinked(), "and Leave takes it off");
        helper.assertTrue(player.containerMenu instanceof LogicPadMenu,
                "and goes back to the pad window it came from, but " + player.containerMenu.getClass().getSimpleName());

        helper.succeed();
    }

    /**
     * The tool remembers the network it last put a pad on, and its picker offers that one first,
     * for Enter: a pick and a new network are both remembered; a network the holder
     * may not use, or the one the pad is on already, is not offered first. The screen frames row 0
     * and Enter presses its pick button, which is what the test presses. Seen red with the list
     * left in name order (the remembered network was not first), with a new network not remembered,
     * and with the pad's own network offered too.
     */
    @GameTest(template = PLATFORM)
    public static void theToolRemembersItsLastNetworkAndOffersItFirst(GameTestHelper helper) {
        barrel(helper, SOURCE);
        barrel(helper, NEAR);
        barrel(helper, FAR);
        LinkNetworkManager manager = manager(helper);
        ServerPlayer player = testPlayer(helper, "remember_tool_user");
        ServerPlayer stranger = testPlayer(helper, "remember_tool_stranger");
        UUID first = manager.create("aa Not the tool's", helper.getLevel().dimension(), player);
        UUID theirs = manager.create("zz Someone else's", helper.getLevel().dimension(), stranger);
        player.setItemInHand(InteractionHand.MAIN_HAND, ModItems.LINKING_TOOL.toStack());

        rightClick(helper, player, SOURCE_PAD, false);
        helper.assertTrue(picker(helper, player).remembered() == null, "a new tool remembers nothing");
        picker(helper, player).create(player, "zz The tool's");
        UUID made = face(helper, SOURCE_PAD).networkId();
        helper.assertTrue(made.equals(player.getMainHandItem().get(ModDataComponents.LAST_NETWORK.get())),
                "the tool remembers the network it made");

        rightClick(helper, player, NEAR_PAD, false);
        NetworkPickerMenu picker = picker(helper, player);
        helper.assertValueEqual(picker.remembered(), made, "the next pad's picker knows it");
        helper.assertValueEqual(picker.choices().getFirst().id(), made,
                "and lists it first, though by name it comes after " + manager.networkName(first));
        picker.clickMenuButton(player, picker.pressOf(NetworkPickerMenu.BUTTON_PICK_BASE));
        helper.assertValueEqual(face(helper, NEAR_PAD).networkId(), made, "Enter's button puts the pad on it");

        rightClick(helper, player, FAR_PAD, false);
        pick(helper, player, "aa Not the tool's");
        helper.assertTrue(first.equals(player.getMainHandItem().get(ModDataComponents.LAST_NETWORK.get())),
                "a pick is remembered too");
        // Windows are answered so many a tick, so the hand goes on in the next one.
        helper.startSequence().thenExecuteAfter(1, () -> offersNoneItMayNotPick(helper, player, made, theirs)).thenSucceed();
    }

    private static void offersNoneItMayNotPick(GameTestHelper helper, ServerPlayer player, UUID made, UUID theirs) {
        player.getMainHandItem().set(ModDataComponents.LAST_NETWORK.get(), made);
        rightClick(helper, player, SOURCE_PAD, false);
        padWindow(helper, player).clickMenuButton(player, LogicPadMenu.BUTTON_NETWORK_PICK);
        helper.assertTrue(picker(helper, player).remembered() == null,
                "the network the pad is on already is not offered first");
        player.closeContainer();

        player.getMainHandItem().set(ModDataComponents.LAST_NETWORK.get(), theirs);
        rightClick(helper, player, SOURCE_PAD, false);
        padWindow(helper, player).clickMenuButton(player, LogicPadMenu.BUTTON_NETWORK_PICK);
        helper.assertTrue(picker(helper, player).remembered() == null
                        && picker(helper, player).choices().stream().noneMatch(choice -> choice.id().equals(theirs)),
                "nor one the holder may not use, a tool handed over by its owner");
    }

    /**
     * Moving things is not free, and a network nothing is paying for moves no items.
     *
     * <p>Checked from the empty side: the same rig that works above moves nothing at all once the
     * injector is drained. Energy is the exception and moves free
     * ({@code ForeignInventoryTests.aNetworkWithAFlatInjectorStillCarriesEnergy}).
     */
    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void aNetworkWithNothingPayingForItMovesNothing(GameTestHelper helper) {
        helper.startSequence()
                .thenExecute(() -> {
                    barrel(helper, SOURCE).setItem(0, new ItemStack(Items.COBBLESTONE, LOT));
                    barrel(helper, NEAR);
                    linkAll(helper, SOURCE_PAD, NEAR_PAD);
                    items(helper, SOURCE_PAD).setRole(false, true);
                    items(helper, SOURCE_PAD).setRedstoneMode(PadAction.OUT, RedstoneMode.ALWAYS);
                    items(helper, NEAR_PAD).setRole(true, false);
                    injector(helper).energyStorage().setEnergy(0);
                })
                .thenIdle(60)
                .thenExecute(() -> {
                    helper.assertValueEqual(count(helper, NEAR, Items.COBBLESTONE), 0,
                            "a flat injector means the pads stop, which is what paying for it means");
                    helper.assertValueEqual(count(helper, SOURCE, Items.COBBLESTONE), LOT,
                            "and nothing is lost on the way to not moving");

                    injector(helper).energyStorage()
                            .setEnergy(injector(helper).energyStorage().capacity());
                    face(helper, SOURCE_PAD).wakeNetwork();
                })
                .thenIdle(60)
                .thenExecute(() -> helper.assertValueEqual(count(helper, NEAR, Items.COBBLESTONE), LOT,
                        "and filling it up again starts everything moving"))
                .thenSucceed();
    }

    /**
     * The injector's window says what the network took out of it a tick over the last second,
     * which is twenty ticks: a stack sent is counted to the FE the buffer lost, the window's line
     * is that over twenty, and a second after the last send the reading is zero again.
     */
    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void anInjectorSaysWhatItPaidATickOverTheLastSecond(GameTestHelper helper) {
        long[] before = {0};
        helper.startSequence()
                .thenExecute(() -> {
                    barrel(helper, SOURCE);
                    barrel(helper, NEAR);
                    linkAll(helper, SOURCE_PAD, NEAR_PAD);
                    items(helper, SOURCE_PAD).setRole(false, true);
                    items(helper, SOURCE_PAD).setRedstoneMode(PadAction.OUT, RedstoneMode.ALWAYS);
                    items(helper, NEAR_PAD).setRole(true, false);
                })
                // The pad was tried twice by then and lies quiet, and its Delay is over: the wake makes it send.
                .thenIdle(EnergyInjectorBlockEntity.USAGE_TICKS + 25)
                .thenExecute(() -> {
                    helper.assertValueEqual(injector(helper).paidOverTheLastSecond(), 0L,
                            "a network with nothing to move has paid nothing");
                    before[0] = injector(helper).energyStorage().stored();
                    barrel(helper, SOURCE).setItem(0, new ItemStack(Items.COBBLESTONE, LOT));
                    face(helper, SOURCE_PAD).wakeNetwork();
                })
                .thenIdle(10)
                .thenExecute(() -> {
                    EnergyInjectorBlockEntity injector = injector(helper);
                    long lost = before[0] - injector.energyStorage().stored();
                    helper.assertTrue(count(helper, NEAR, Items.COBBLESTONE) > 0, "the rig: nothing went over in ten ticks");
                    helper.assertTrue(lost > 0, "the rig: moving it cost the injector something");
                    helper.assertValueEqual(injector.paidOverTheLastSecond(), lost,
                            "what the injector says it paid in the last second is what its buffer lost");
                    EnergyInjectorMenu window = new EnergyInjectorMenu(0, testPlayer(helper).getInventory(), injector);
                    helper.assertValueEqual(window.paidOverTheLastSecond(), lost, "and the window is told the same");
                    helper.assertValueEqual(window.networkTooltip().get(2).getString(),
                            Component.translatable("gui.actualgenerators.injector.usage", EnergyInjectorMenu.perTick(lost)).getString(),
                            "which it writes as FE a tick over its network button");
                })
                .thenWaitUntil(() -> helper.assertValueEqual(count(helper, SOURCE, Items.COBBLESTONE), 0,
                        "cobblestone still to send"))
                .thenIdle(EnergyInjectorBlockEntity.USAGE_TICKS + 2)
                .thenExecute(() -> {
                    helper.assertValueEqual(injector(helper).paidOverTheLastSecond(), 0L,
                            "a second after the last send the reading is nought again");
                    helper.assertValueEqual(EnergyInjectorMenu.perTick(0), "0", "nothing reads 0");
                    helper.assertValueEqual(EnergyInjectorMenu.perTick(1), "0.1", "a network that costs something never reads as free");
                    helper.assertValueEqual(EnergyInjectorMenu.perTick(20), "1.0", "20 FE in a second is 1.0 a tick");
                    helper.assertValueEqual(EnergyInjectorMenu.perTick(650), "32.5", "650 FE in a second is 32.5 a tick");
                    helper.assertValueEqual(EnergyInjectorMenu.perTick(1_999), "100", "from a hundred on there is no decimal");
                    helper.assertValueEqual(EnergyInjectorMenu.perTick(20_000_000), "1,000,000", "and the digits are grouped");
                })
                .thenSucceed();
    }

    /**
     * The injector's charge is a budget and not a switch: a network moves what it can pay for and
     * stops there, the rest stays where it was, and what was paid is what was moved.
     */
    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void aNetworkMovesOnlyWhatItsInjectorCanPayFor(GameTestHelper helper) {
        int fee = ServerConfig.valueOr(ServerConfig.LINK_FE_PER_ITEM, 10);
        helper.startSequence()
                .thenExecute(() -> {
                    helper.assertTrue(fee > 0, "the rig: moving an item costs something on this server");
                    barrel(helper, SOURCE).setItem(0, new ItemStack(Items.COBBLESTONE, 64));
                    barrel(helper, NEAR);
                    linkAll(helper, SOURCE_PAD, NEAR_PAD);
                    injector(helper).energyStorage().setEnergy(5L * fee);
                    items(helper, SOURCE_PAD).setRole(false, true);
                    items(helper, SOURCE_PAD).setRedstoneMode(PadAction.OUT, RedstoneMode.ALWAYS);
                    items(helper, NEAR_PAD).setRole(true, false);
                })
                .thenIdle(100)
                .thenExecute(() -> {
                    helper.assertValueEqual(count(helper, NEAR, Items.COBBLESTONE), 5,
                            "five items' worth of charge moves five items");
                    helper.assertValueEqual(count(helper, SOURCE, Items.COBBLESTONE), 59, "the rest stays where it was");
                    helper.assertValueEqual(injector(helper).energyStorage().stored(), 0L,
                            "and the injector is flat to the last FE");
                })
                .thenSucceed();
    }

    /**
     * A network with nothing to move sleeps, and sleeping is not stopping: what turns up in the
     * sender's barrel a long while later still goes, within one idle look and no player near it.
     */
    @GameTest(template = PLATFORM, timeoutTicks = 400)
    public static void anIdleNetworkPicksUpWhatArrivesLater(GameTestHelper helper) {
        int idle = ServerConfig.valueOr(ServerConfig.LINK_IDLE_INTERVAL_TICKS, 40);
        helper.startSequence()
                .thenExecute(() -> {
                    barrel(helper, SOURCE);
                    barrel(helper, NEAR);
                    linkAll(helper, SOURCE_PAD, NEAR_PAD);
                    items(helper, SOURCE_PAD).setRole(false, true);
                    items(helper, SOURCE_PAD).setRedstoneMode(PadAction.OUT, RedstoneMode.ALWAYS);
                    items(helper, NEAR_PAD).setRole(true, false);
                })
                .thenIdle(120)
                .thenExecute(() -> {
                    helper.assertValueEqual(count(helper, NEAR, Items.COBBLESTONE), 0, "the rig: nothing to move yet");
                    // The way a hopper leaves it there: into the barrel, and nobody tells the pad.
                    if (helper.getBlockEntity(SOURCE) instanceof Container barrel) {
                        barrel.setItem(0, new ItemStack(Items.COBBLESTONE, 8));
                    }
                })
                .thenIdle(idle + 20)
                .thenExecute(() -> helper.assertValueEqual(count(helper, NEAR, Items.COBBLESTONE), 8,
                        "what arrived after " + 120 + " quiet ticks is at the other end " + (idle + 20) + " ticks later"))
                .thenSucceed();
    }

    /**
     * A pass that comes while a sender waits out its Delay costs that sender nothing. A sender
     * with plenty to move and plenty of room at the far end sends, and on the tick after it the
     * network is woken, as a neighbor changing beside any pad of it wakes it: the pass that
     * follows finds nobody due, and over the next fifty ticks the sender still sends as often
     * as its Delay allows. A pass that moved nothing put the whole network to sleep for the
     * idle interval, whoever was due next (the showroom's Tesla Array among the pack's mods
     * filled to the top behind a pad set to send every second tick).
     */
    @GameTest(template = PLATFORM, timeoutTicks = 400)
    public static void aPassThatComesBetweenTwoSendsCostsASenderNoSend(GameTestHelper helper) {
        int delay = 5;
        int amount = 1_000;
        int watched = 50;
        ForeignInventoryTests.behindAPad(helper, SOURCE,
                new ForeignInventories.Battery(Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE));
        ForeignInventories.Battery cell = ForeignInventoryTests.behindAPad(helper, NEAR,
                new ForeignInventories.Battery(Integer.MAX_VALUE, 0, Integer.MAX_VALUE));
        // What the cell held a tick ago, and what it held when the network was woken.
        long[] held = {0, 0};
        helper.startSequence()
                .thenExecute(() -> {
                    ForeignInventoryTests.topTier(helper, SOURCE_PAD);
                    ForeignInventoryTests.send(helper, TransferKind.ENERGY);
                    PadChannel out = face(helper, SOURCE_PAD).link(ITEMS, TransferKind.ENERGY);
                    out.setDelay(delay);
                    out.setAmount(amount);
                    helper.assertValueEqual(out.delayTicks(), delay, "the rig: the sender's Delay");
                    helper.assertValueEqual(out.amount(), amount, "the rig: the sender's Amount");
                })
                .thenWaitUntil(() -> {
                    long before = held[0];
                    held[0] = cell.stored();
                    if (held[0] == before) {
                        throw new GameTestAssertException("no send yet");
                    }
                    // It sent on the tick before this one, so on this one it is not due.
                    manager(helper).wake(face(helper, SOURCE_PAD).networkId());
                    held[1] = held[0];
                })
                .thenIdle(watched)
                .thenExecute(() -> {
                    long sends = (cell.stored() - held[1]) / amount;
                    int allowed = watched / delay;
                    helper.assertTrue(sends >= allowed * 9L / 10, "a pass came between two sends and found nobody due: in the "
                            + watched + " ticks after it the sender sent " + sends + " times, its Delay of " + delay
                            + " allows " + allowed);
                })
                .thenSucceed();
    }

    /**
     * A sender with nothing to move holds up no other sender on its network. Two senders on two
     * channels of one network, each on its own clock: one has plenty to move, the other's store
     * is empty. The one with plenty sends as often as its Delay allows. Whenever the empty one
     * was due alone the pass moved nothing and the whole network slept the idle interval.
     */
    @GameTest(template = PLATFORM, timeoutTicks = 400)
    public static void aSenderWithNothingToMoveHoldsUpNoOtherOnItsNetwork(GameTestHelper helper) {
        int delay = 5;
        int emptyDelay = 7;
        int amount = 1_000;
        int watched = 105;
        int other = 1;
        ForeignInventoryTests.behindAPad(helper, SOURCE,
                new ForeignInventories.Battery(Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE));
        ForeignInventories.Battery cell = ForeignInventoryTests.behindAPad(helper, NEAR,
                new ForeignInventories.Battery(Integer.MAX_VALUE, 0, Integer.MAX_VALUE));
        ForeignInventoryTests.behindAPad(helper, FAR, new ForeignInventories.Battery(Integer.MAX_VALUE, 0, Integer.MAX_VALUE));
        long[] held = {0};
        helper.startSequence()
                .thenExecute(() -> {
                    ForeignInventoryTests.topTier(helper, SOURCE_PAD);
                    ForeignInventoryTests.topTier(helper, FAR_PAD);
                    linkAll(helper, SOURCE_PAD, NEAR_PAD, FAR_PAD);
                    PadChannel out = face(helper, SOURCE_PAD).link(ITEMS, TransferKind.ENERGY);
                    out.setRole(false, true);
                    out.setRedstoneMode(PadAction.OUT, RedstoneMode.ALWAYS);
                    out.setDelay(delay);
                    out.setAmount(amount);
                    face(helper, NEAR_PAD).link(ITEMS, TransferKind.ENERGY).setRole(true, false);
                    PadChannel empty = face(helper, FAR_PAD).link(other, TransferKind.ENERGY);
                    empty.setRole(false, true);
                    empty.setRedstoneMode(PadAction.OUT, RedstoneMode.ALWAYS);
                    empty.setDelay(emptyDelay);
                    face(helper, NEAR_PAD).link(other, TransferKind.ENERGY).setRole(true, false);
                    helper.assertValueEqual(out.delayTicks(), delay, "the rig: the sender's Delay");
                    helper.assertValueEqual(out.amount(), amount, "the rig: the sender's Amount");
                    helper.assertValueEqual(empty.delayTicks(), emptyDelay, "the rig: the empty sender's Delay");
                })
                .thenIdle(10)
                .thenExecute(() -> {
                    held[0] = cell.stored();
                    helper.assertTrue(held[0] > 0, "the rig: the sender with plenty has sent");
                })
                .thenIdle(watched)
                .thenExecute(() -> {
                    long sends = (cell.stored() - held[0]) / amount;
                    int allowed = watched / delay;
                    helper.assertTrue(sends >= allowed * 9L / 10, "a sender with an empty store shares the network: in "
                            + watched + " ticks the sender with plenty sent " + sends + " times, its Delay of " + delay
                            + " allows " + allowed);
                })
                .thenSucceed();
    }

    /**
     * One pad, two jobs: the pad on the barrel in the middle receives on one channel and sends on
     * another, so what goes in at one end comes out at the far end through it.
     */
    @GameTest(template = PLATFORM, timeoutTicks = 400)
    public static void onePadTakesOnOneChannelAndGivesOnAnother(GameTestHelper helper) {
        int onward = 1;
        helper.startSequence()
                .thenExecute(() -> {
                    barrel(helper, SOURCE).setItem(0, new ItemStack(Items.COBBLESTONE, 16));
                    barrel(helper, NEAR);
                    barrel(helper, FAR);
                    linkAll(helper, SOURCE_PAD, NEAR_PAD, FAR_PAD);
                    items(helper, SOURCE_PAD).setRole(false, true);
                    items(helper, SOURCE_PAD).setRedstoneMode(PadAction.OUT, RedstoneMode.ALWAYS);
                    items(helper, NEAR_PAD).setRole(true, false);
                    face(helper, NEAR_PAD).link(onward, TransferKind.ITEM).setRole(false, true);
                    face(helper, NEAR_PAD).link(onward, TransferKind.ITEM).setRedstoneMode(PadAction.OUT, RedstoneMode.ALWAYS);
                    face(helper, FAR_PAD).link(onward, TransferKind.ITEM).setRole(true, false);
                })
                .thenWaitUntil(() -> helper.assertValueEqual(count(helper, FAR, Items.COBBLESTONE), 16,
                        "all sixteen come out at the far end"))
                .thenExecute(() -> {
                    helper.assertValueEqual(count(helper, SOURCE, Items.COBBLESTONE), 0, "none is left where it started");
                    helper.assertValueEqual(count(helper, NEAR, Items.COBBLESTONE), 0, "and none is stuck in the middle");
                })
                .thenSucceed();
    }

    /**
     * Reach is the network's: range upgrades go in its Energy Injector, each one
     * doubles the reach of every pad on the network, a pad on another network keeps its own, and
     * taking them out takes the reach back.
     */
    @GameTest(template = PLATFORM)
    public static void anInjectorsRangeUpgradesDoubleTheReachOfEveryPadOnItsNetwork(GameTestHelper helper) {
        barrel(helper, SOURCE);
        barrel(helper, NEAR);
        barrel(helper, FAR);
        linkAll(helper, SOURCE_PAD, NEAR_PAD);
        manager(helper).join(face(helper, FAR_PAD), null);
        PadFace one = face(helper, SOURCE_PAD);
        PadFace other = face(helper, NEAR_PAD);
        PadFace elsewhere = face(helper, FAR_PAD);
        int bare = LinkReach.rangeFor(0);
        helper.assertValueEqual(one.range(), bare, "the rig: a network with a bare injector reaches the base range");

        ItemStack left = injector(helper).linkUpgrades().insertItem(EnergyInjectorBlockEntity.SLOT_RANGE,
                new ItemStack(ModItems.LINK_RANGE_UPGRADE.get(), 3), false);
        helper.assertTrue(left.isEmpty(), "three range upgrades go into the injector");
        helper.assertValueEqual(one.range(), bare * 8, "three doublings are eight times the reach");
        helper.assertValueEqual(other.range(), bare * 8, "on every pad of the network, not only one");
        helper.assertValueEqual(elsewhere.range(), bare, "and a pad on another network reaches what it did");

        injector(helper).linkUpgrades().extractItem(EnergyInjectorBlockEntity.SLOT_RANGE, 3, false);
        helper.assertValueEqual(one.range(), bare, "taking them out takes the reach back");
        helper.succeed();
    }

    /**
     * Whether a pad is in reach is worked out once and kept, so it has to follow the moment either
     * end moves: the injector refitted, or the centre moved by a pad leaving or joining. Three pads
     * on a field, two in one corner and one 17.5 blocks from their centre: out of the base 16, in
     * with one range upgrade, out again without it, in once a corner pad leaves and the centre
     * comes towards it, out when that pad is back.
     */
    @GameTest(template = FIELD)
    public static void aPadsReachFollowsTheInjectorAndTheCentreTheMomentEitherMoves(GameTestHelper helper) {
        BlockPos cornerPad = new BlockPos(1, 1, 2);
        BlockPos besidePad = new BlockPos(2, 1, 2);
        BlockPos farPad = new BlockPos(21, 1, 21);
        barrel(helper, cornerPad.north());
        barrel(helper, besidePad.north());
        barrel(helper, farPad.north());
        linkAll(helper, cornerPad, besidePad, farPad);
        LinkNetworkManager manager = manager(helper);
        UUID network = face(helper, cornerPad).networkId();
        PadFace far = face(helper, farPad);
        helper.assertTrue(face(helper, cornerPad).inReach() && !far.inReach(),
                "the rig: the corner pads are in reach and the far one, 17.5 blocks from the centre, is not");

        injector(helper).linkUpgrades().insertItem(EnergyInjectorBlockEntity.SLOT_RANGE,
                new ItemStack(ModItems.LINK_RANGE_UPGRADE.get()), false);
        helper.assertTrue(far.inReach(), "one range upgrade in the injector, and the far pad is in reach at once");
        injector(helper).linkUpgrades().extractItem(EnergyInjectorBlockEntity.SLOT_RANGE, 1, false);
        helper.assertTrue(!far.inReach(), "taken out, and it is out again");

        manager.leave(face(helper, besidePad));
        helper.assertTrue(far.inReach(), "a corner pad leaves, the centre comes towards the far one, and it is in reach");
        manager.join(face(helper, besidePad), network);
        helper.assertTrue(!far.inReach(), "and back out when that pad joins again");
        helper.succeed();
    }

    /**
     * The ladder: every range upgrade doubles the reach from the base, a full slot reaches the
     * whole home dimension however far, and only the Unbound Link Card reaches another one.
     */
    @GameTest(template = EMPTY)
    public static void everyRangeUpgradeDoublesTheReachAndOnlyTheCardLeavesTheDimension(GameTestHelper helper) {
        int max = LinkReach.maxUpgrades();
        int base = ServerConfig.valueOr(ServerConfig.LINK_BASE_RANGE, 16);
        for (int upgrades = 0; upgrades < max; upgrades++) {
            LinkReach reach = new LinkReach(upgrades, false);
            long expected = Math.min(Integer.MAX_VALUE, (long) base << upgrades);
            helper.assertValueEqual((long) reach.range(), expected, upgrades + " range upgrades");
            helper.assertTrue(!reach.wholeDimension(), upgrades + " range upgrades are not yet the whole dimension");
        }
        ResourceKey<Level> home = Level.OVERWORLD;
        Vec3 far = new Vec3(29_000_000, 0, 29_000_000);
        LinkReach full = new LinkReach(max, false);
        helper.assertTrue(full.wholeDimension() && full.reaches(home, far, home, Vec3.ZERO),
                "a full slot reaches the far corner of the home dimension");
        helper.assertTrue(!full.reaches(Level.NETHER, Vec3.ZERO, home, Vec3.ZERO),
                "but not the centre's own spot in another dimension");
        LinkReach card = new LinkReach(0, true);
        helper.assertTrue(card.reaches(Level.NETHER, far, home, Vec3.ZERO) && card.reaches(home, far, home, Vec3.ZERO),
                "the card reaches every dimension, however far, with no range upgrade beside it");
        helper.assertValueEqual(new LinkReach(3, false).best(new LinkReach(1, true)), new LinkReach(3, true),
                "two injectors: the most range upgrades and the card if either has it");
        helper.succeed();
    }

    /**
     * Six faces in one block space, which is the unit a base actually needs: one gap between two
     * machines, one pad block, both machines served.
     */
    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void oneBlockCarriesAPadOnEachFace(GameTestHelper helper) {
        BlockPos gap = new BlockPos(2, 1, 2);
        BlockPos west = gap.west();
        BlockPos east = gap.east();

        helper.startSequence()
                .thenExecute(() -> {
                    helper.setBlock(west, Blocks.BARREL);
                    helper.setBlock(east, Blocks.BARREL);
                    pad(helper, gap, Direction.WEST);
                    pad(helper, gap, Direction.EAST);

                    LogicPadBlockEntity padBlock = padBlock(helper, gap);
                    helper.assertValueEqual(padBlock.faceCount(), 2, "one block, two pads");

                    PadFace fromWest = padBlock.face(Direction.WEST);
                    PadFace toEast = padBlock.face(Direction.EAST);
                    helper.assertTrue(fromWest != null && toEast != null, "both pads are there to configure");

                    LinkNetworkManager manager = manager(helper);
                    UUID network = manager.join(fromWest, null);
                    manager.join(toEast, network);
                    fromWest.link(ITEMS, TransferKind.ITEM).setRole(false, true);
                    fromWest.link(ITEMS, TransferKind.ITEM).setRedstoneMode(PadAction.OUT, RedstoneMode.ALWAYS);
                    toEast.link(ITEMS, TransferKind.ITEM).setRole(true, false);
                    helper.setBlock(INJECTOR, ModBlocks.ENERGY_INJECTOR.get());
                    injector(helper).energyStorage().setEnergy(injector(helper).energyStorage().capacity());
                    manager.joinInjector(injector(helper), network);

                    if (helper.getBlockEntity(west) instanceof Container barrel) {
                        barrel.setItem(0, new ItemStack(Items.COBBLESTONE, LOT));
                    }
                })
                .thenIdle(60)
                .thenExecute(() -> helper.assertValueEqual(count(helper, east, Items.COBBLESTONE), LOT,
                        "two pads on one block move things between the blocks either side of it"))
                .thenSucceed();
    }

    /**
     * The whole thing the way a player does it, with nothing helped along.
     *
     * <p>Every other test here builds the rig by calling the manager and setting fields. This one
     * places the pads by right-clicking a barrel with the pad item, puts them on a network with
     * the tool and its picker, powers it by clicking the injector, and sets the channel up through
     * the pad's own window buttons — through {@code ServerPlayerGameMode}, the same path a mouse
     * takes. If a player says it does not move anything, this is the test that should have caught it.
     */
    @GameTest(template = PLATFORM, timeoutTicks = 300)
    public static void aPlayerCanBuildAWorkingLinkWithNothingButTheItems(GameTestHelper helper) {
        ServerPlayer player = testPlayer(helper);

        helper.startSequence()
                .thenExecute(() -> {
                    helper.setBlock(FROM, Blocks.BARREL);
                    helper.setBlock(TO, Blocks.BARREL);
                    helper.setBlock(INJECTOR, ModBlocks.ENERGY_INJECTOR.get());

                    // Pads go on by clicking the south face of each barrel with the pad item.
                    placePad(helper, player, FROM, Direction.SOUTH);
                    placePad(helper, player, TO, Direction.SOUTH);
                    helper.assertBlockPresent(ModBlocks.LOGIC_PAD.get(), FROM_PAD);
                    helper.assertBlockPresent(ModBlocks.LOGIC_PAD.get(), TO_PAD);

                    // The tool: name a network on the first pad, pick it on the second and the injector.
                    player.setShiftKeyDown(false);
                    player.setItemInHand(InteractionHand.MAIN_HAND, ModItems.LINKING_TOOL.toStack());
                    rightClick(helper, player, FROM_PAD, false);
                    picker(helper, player).create(player, "Base");
                    rightClick(helper, player, TO_PAD, false);
                    pick(helper, player, "Base");
                    rightClick(helper, player, INJECTOR, false);
                    pick(helper, player, "Base");

                    helper.assertTrue(face(helper, FROM_PAD).isLinked(), "the first pad is on a network");
                    helper.assertTrue(face(helper, TO_PAD).isLinked(), "so is the second");
                    helper.assertTrue(injector(helper).isLinked(), "and so is the injector paying for them");
                    helper.assertValueEqual(injector(helper).networkId(), face(helper, FROM_PAD).networkId(),
                            "all three on the same network, from three clicks of one tool");

                    // The pad windows: one end sends on white, the other receives.
                    player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                    rightClick(helper, player, FROM_PAD, false);
                    LogicPadMenu window = padWindow(helper, player);
                    window.clickMenuButton(player, LogicPadMenu.BUTTON_EXTRACT);
                    player.closeContainer();
                    rightClick(helper, player, TO_PAD, false);
                    padWindow(helper, player).clickMenuButton(player, LogicPadMenu.BUTTON_INSERT);
                    player.closeContainer();

                    injector(helper).energyStorage().setEnergy(injector(helper).energyStorage().capacity());
                    if (helper.getBlockEntity(FROM) instanceof Container barrel) {
                        barrel.setItem(0, new ItemStack(Items.COBBLESTONE, LOT));
                    }
                })
                .thenIdle(80)
                .thenExecute(() -> {
                    // A fresh sender waits for a signal: the player sets Out to Ignored in the window.
                    helper.assertValueEqual(count(helper, TO, Items.COBBLESTONE), 0,
                            "what a fresh link moved with no signal at the sending pad and Out as it starts");
                    rightClick(helper, player, FROM_PAD, false);
                    padWindow(helper, player).clickMenuButton(player, LogicPadMenu.redstonePress(PadAction.OUT, true));
                    player.closeContainer();
                    helper.assertValueEqual(face(helper, FROM_PAD).link(0, TransferKind.ITEM).redstoneMode(PadAction.OUT), RedstoneMode.ALWAYS,
                            "Out's redstone mode after one right click on its button, from Needs a signal");
                })
                .thenIdle(80)
                .thenExecute(() -> helper.assertValueEqual(count(helper, TO, Items.COBBLESTONE), LOT,
                        "and then it moves things, with nothing set up behind the scenes"))
                .thenSucceed();
    }

    /**
     * The injector is the one block that pulls energy in on its own by default, because the
     * network that would carry FE to it is the network it has to pay for first, so an injector
     * that waited to be pushed into would be a buffer nobody could fill.
     */
    @GameTest(template = PLATFORM)
    public static void anInjectorFillsItself(GameTestHelper helper) {
        helper.setBlock(INJECTOR, ModBlocks.ENERGY_INJECTOR.get());
        helper.assertTrue(injector(helper).sideConfig().autoPull(TransferKind.ENERGY),
                "an injector reaches out for power, because nothing else is going to hand it any");
        helper.succeed();
    }

    // ------------------------------------------------------------------ the switches

    /** Every button on the pad's window, pressed the way the screen presses them. */
    @GameTest(template = PLATFORM)
    public static void thePadWindowButtonsDoWhatTheySay(GameTestHelper helper) {
        barrel(helper, SOURCE);
        barrel(helper, NEAR);
        linkAll(helper, SOURCE_PAD, NEAR_PAD);
        ServerPlayer player = testPlayer(helper);
        LogicPadMenu menu = new LogicPadMenu(1, player.getInventory(), padBlock(helper, SOURCE_PAD), Direction.NORTH);
        PadFace pad = face(helper, SOURCE_PAD);
        PadChannel whiteItems = pad.link(0, TransferKind.ITEM);
        PadChannel whiteEnergy = pad.link(0, TransferKind.ENERGY);
        LinkNetworkManager manager = manager(helper);
        UUID network = pad.networkId();

        helper.assertValueEqual(menu.activeKind(), TransferKind.ITEM, "a fresh window opens on the item tab");
        menu.clickMenuButton(player, LogicPadMenu.BUTTON_TAB_BASE + TransferKind.ENERGY.ordinal());
        helper.assertValueEqual(menu.activeKind(), TransferKind.ENERGY, "a tab click opens that kind");
        helper.assertTrue(!manager.channelCarries(network, 0, TransferKind.ENERGY), "and changes nothing by itself");

        // IN, EX and PU toggle the open tab's kind and no other.
        menu.clickMenuButton(player, LogicPadMenu.BUTTON_INSERT);
        helper.assertTrue(whiteEnergy.insertEnabled() && !whiteEnergy.extractEnabled(), "IN turns receiving on");
        helper.assertTrue(!whiteItems.participates(), "for energy, not for items");
        menu.clickMenuButton(player, LogicPadMenu.BUTTON_EXTRACT);
        helper.assertTrue(whiteEnergy.insertEnabled() && whiteEnergy.extractEnabled(), "EX turns sending on beside it");
        menu.clickMenuButton(player, LogicPadMenu.BUTTON_INSERT);
        helper.assertTrue(!whiteEnergy.insertEnabled() && whiteEnergy.extractEnabled(), "IN again: receiving off");
        menu.clickMenuButton(player, LogicPadMenu.BUTTON_PUSH);
        helper.assertTrue(whiteEnergy.pushEnabled() && whiteEnergy.extractEnabled(), "PU opens the door beside EX");
        menu.clickMenuButton(player, LogicPadMenu.BUTTON_PUSH);
        helper.assertTrue(!whiteEnergy.pushEnabled() && whiteEnergy.extractEnabled(), "PU again: door shut, EX untouched");

        // The spread and each action's redstone are the open tab's too: a button each, a left
        // click one on, a right click one back, on this pad and no other.
        menu.clickMenuButton(player, LogicPadMenu.spreadPress(PadAction.OUT, false));
        helper.assertValueEqual(whiteEnergy.distribution(PadAction.OUT), Distribution.NEAREST_FIRST.next(),
                "the spread button puts this pad's energy one on");
        helper.assertValueEqual(whiteEnergy.distribution(PadAction.PUSH), Distribution.NEAREST_FIRST, "and leaves what it pushes nearest-first");
        helper.assertValueEqual(whiteItems.distribution(PadAction.OUT), Distribution.NEAREST_FIRST, "and its items");
        helper.assertValueEqual(face(helper, NEAR_PAD).link(0, TransferKind.ENERGY).distribution(PadAction.OUT), Distribution.NEAREST_FIRST,
                "and the other pad's energy too: a spread is the sending pad's own");
        menu.clickMenuButton(player, LogicPadMenu.spreadPress(PadAction.OUT, true));
        helper.assertValueEqual(whiteEnergy.distribution(PadAction.OUT), Distribution.NEAREST_FIRST, "a right click puts it one back");
        RedstoneMode outWas = whiteEnergy.redstoneMode(PadAction.OUT);
        menu.clickMenuButton(player, LogicPadMenu.redstonePress(PadAction.OUT, false));
        helper.assertValueEqual(whiteEnergy.redstoneMode(PadAction.OUT), outWas.next(), "Out's redstone button puts Out one on");
        helper.assertValueEqual(whiteEnergy.redstoneMode(PadAction.IN), PadAction.IN.startsWith(TransferKind.ENERGY),
                "and leaves In as it was");
        helper.assertValueEqual(whiteEnergy.redstoneMode(PadAction.PUSH), PadAction.PUSH.startsWith(TransferKind.ENERGY),
                "and Push");
        helper.assertValueEqual(whiteItems.redstoneMode(PadAction.OUT), PadAction.OUT.startsWith(TransferKind.ITEM),
                "for this kind alone");
        menu.clickMenuButton(player, LogicPadMenu.redstonePress(PadAction.OUT, true));
        helper.assertValueEqual(whiteEnergy.redstoneMode(PadAction.OUT), outWas, "and a right click puts it back");

        // A role on is what puts a kind on a channel, and the last one off takes it away.
        PadChannel whiteFluid = pad.link(0, TransferKind.FLUID);
        menu.clickMenuButton(player, LogicPadMenu.BUTTON_TAB_BASE + TransferKind.FLUID.ordinal());
        helper.assertTrue(!manager.channelCarries(network, 0, TransferKind.FLUID), "white carries no fluid yet");
        menu.clickMenuButton(player, LogicPadMenu.BUTTON_INSERT);
        helper.assertTrue(whiteFluid.insertEnabled() && manager.channelCarries(network, 0, TransferKind.FLUID),
                "IN on the fluid tab: receiving on, and white carries fluid for the whole network");
        menu.clickMenuButton(player, LogicPadMenu.BUTTON_INSERT);
        helper.assertTrue(!whiteFluid.insertEnabled() && !manager.channelCarries(network, 0, TransferKind.FLUID),
                "IN again: receiving off, and with no other card on the channel carries it no more");
        menu.clickMenuButton(player, LogicPadMenu.BUTTON_TAB_BASE + TransferKind.ENERGY.ordinal());

        // The palette picks a channel and nothing else.
        menu.clickMenuButton(player, LogicPadMenu.BUTTON_CHANNEL_BASE + 5);
        helper.assertValueEqual(menu.activeChannel(), 5, "a palette click selects the channel");
        helper.assertValueEqual(menu.activeKind(), TransferKind.ENERGY, "and keeps the tab");
        helper.assertTrue(!pad.link(5, TransferKind.ENERGY).participates(), "without touching the pad's part in it");

        // The steppers: three step sizes, up and down, and priority goes negative.
        menu.clickMenuButton(player, LogicPadMenu.BUTTON_CHANNEL_BASE);
        menu.clickMenuButton(player, LogicPadMenu.BUTTON_TAB_BASE + TransferKind.ITEM.ordinal());
        menu.clickMenuButton(player, LogicPadMenu.nudgeButton(LogicPadMenu.FIELD_PRIORITY, 1, true));
        helper.assertValueEqual(whiteItems.priority(), 8, "the middle step is eight");
        menu.clickMenuButton(player, LogicPadMenu.nudgeButton(LogicPadMenu.FIELD_PRIORITY, 2, false));
        helper.assertValueEqual(whiteItems.priority(), -56, "the big one is sixty-four, and it goes negative");
        helper.assertValueEqual(whiteEnergy.priority(), 0, "and energy on the same channel keeps its own");
        menu.clickMenuButton(player, LogicPadMenu.nudgeButton(LogicPadMenu.FIELD_KEEP_IN, 0, true));
        helper.assertValueEqual(whiteItems.keep(PadAction.IN), 1, "keep steps by one on the item tab");
        int ceiling = pad.amountCeiling(TransferKind.ITEM);
        helper.assertTrue(whiteItems.amountIsAuto() && whiteItems.amount() == ceiling,
                "amount starts at the tier's limit, which is " + ceiling);
        menu.clickMenuButton(player, LogicPadMenu.nudgeButton(LogicPadMenu.FIELD_AMOUNT, 1, false));
        helper.assertValueEqual(whiteItems.amount(), Math.max(1, ceiling - 8), "down eight from the limit, never under one");
        helper.assertTrue(!whiteItems.amountIsAuto(), "and that is a number the player set");
        menu.clickMenuButton(player, LogicPadMenu.nudgeButton(LogicPadMenu.FIELD_AMOUNT, 2, true));
        helper.assertTrue(whiteItems.amountIsAuto(), "up past the limit is the limit again, the tier's to raise");
        menu.clickMenuButton(player, LogicPadMenu.nudgeButton(LogicPadMenu.FIELD_AMOUNT, 2, false));
        menu.clickMenuButton(player, LogicPadMenu.nudgeButton(LogicPadMenu.FIELD_AMOUNT, 2, false));
        helper.assertValueEqual(whiteItems.amount(), 1, "and down past one is one: zero would be nothing");
        int start = pad.delayStart(TransferKind.ITEM);
        int floor = pad.delayFloor(TransferKind.ITEM);
        helper.assertTrue(whiteItems.delayIsAuto() && whiteItems.delayTicks() == start, "delay starts at the tier's own wait");
        menu.clickMenuButton(player, LogicPadMenu.nudgeButton(LogicPadMenu.FIELD_DELAY, 1, true));
        helper.assertValueEqual(whiteItems.delayTicks(), start + 8, "up eight ticks");
        menu.clickMenuButton(player, LogicPadMenu.nudgeButton(LogicPadMenu.FIELD_DELAY, 2, false));
        helper.assertTrue(whiteItems.delayTicks() == floor && whiteItems.delayIsAuto() == (floor == start),
                "and down past the shortest wait is the shortest wait; it waits " + whiteItems.delayTicks() + " and the shortest is " + floor);
        menu.setNumber(LogicPadMenu.FIELD_DELAY, start + 3);
        helper.assertTrue(!whiteItems.delayIsAuto() && whiteItems.delayTicks() == start + 3, "a longer one is a number the player set");
        menu.setNumber(LogicPadMenu.FIELD_DELAY, start);
        helper.assertTrue(whiteItems.delayIsAuto(), "set back to the tier's own wait, it follows the tier again");

        // A typed number lands where the arrows would have taken it, clamped the same way.
        menu.setNumber(LogicPadMenu.FIELD_KEEP_IN, 640);
        helper.assertValueEqual(whiteItems.keep(PadAction.IN), 640, "keep takes a typed number");
        menu.setNumber(LogicPadMenu.FIELD_PRIORITY, 1_000_000);
        helper.assertValueEqual(whiteItems.priority(), PadChannel.MAX_PRIORITY, "priority stops at its end");
        int typed = Math.max(1, ceiling - 1);
        menu.setNumber(LogicPadMenu.FIELD_AMOUNT, typed);
        helper.assertValueEqual(whiteItems.amount(), typed, "amount takes one");
        menu.setNumber(LogicPadMenu.FIELD_AMOUNT, Long.MAX_VALUE);
        helper.assertTrue(whiteItems.amountIsAuto(), "and past the limit follows the tier again");
        menu.setNumber(LogicPadMenu.FIELD_DELAY, 0);
        helper.assertValueEqual(whiteItems.delayTicks(), floor, "a delay under the shortest wait is the shortest wait");
        menu.setNumber(LogicPadMenu.FIELD_DELAY, start);
        menu.clickMenuButton(player, LogicPadMenu.BUTTON_TAB_BASE + TransferKind.ENERGY.ordinal());
        menu.setNumber(LogicPadMenu.FIELD_KEEP_IN, 5);
        helper.assertValueEqual(whiteEnergy.keep(PadAction.IN), 0, "energy has no keep, typed or not");

        menu.clickMenuButton(player, LogicPadMenu.BUTTON_NETWORK_LEAVE);
        helper.assertTrue(!pad.isLinked(), "a right click on the network line takes the pad off its network");
        helper.assertValueEqual(manager.padCount(network), 1, "and the network is one pad smaller");

        helper.succeed();
    }

    /** Channels split one network into several without needing several networks. */
    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void aChannelOfItsOwnCutsAPadOutOfTheTraffic(GameTestHelper helper) {
        helper.startSequence()
                .thenExecute(() -> {
                    barrel(helper, SOURCE).setItem(0, new ItemStack(Items.COBBLESTONE, 64));
                    barrel(helper, NEAR);
                    linkAll(helper, SOURCE_PAD, NEAR_PAD);
                    items(helper, SOURCE_PAD).setRole(false, true);
                    items(helper, SOURCE_PAD).setRedstoneMode(PadAction.OUT, RedstoneMode.ALWAYS);
                    // The receiver listens on lime instead, which carries items too.
                    face(helper, NEAR_PAD).link(5, TransferKind.ITEM).setRole(true, false);
                })
                .thenIdle(60)
                .thenExecute(() -> {
                    helper.assertValueEqual(count(helper, NEAR, Items.COBBLESTONE), 0,
                            "a pad on another channel is not a receiver, network or no network");
                    helper.assertValueEqual(count(helper, SOURCE, Items.COBBLESTONE), 64,
                            "and nothing leaves the source when there is nowhere for it to go");
                })
                .thenSucceed();
    }

    /**
     * Priority beats distance, which is the only way to say "fill the furnaces first, the overflow
     * chest second" — and the overflow chest is usually the nearer one.
     */
    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void priorityOutranksDistance(GameTestHelper helper) {
        helper.startSequence()
                .thenExecute(() -> {
                    barrel(helper, SOURCE).setItem(0, new ItemStack(Items.COBBLESTONE, LOT));
                    barrel(helper, NEAR);
                    barrel(helper, FAR);
                    linkAll(helper, SOURCE_PAD, NEAR_PAD, FAR_PAD);

                    items(helper, SOURCE_PAD).setRole(false, true);
                    items(helper, SOURCE_PAD).setRedstoneMode(PadAction.OUT, RedstoneMode.ALWAYS);
                    items(helper, NEAR_PAD).setRole(true, false);
                    items(helper, FAR_PAD).setRole(true, false);
                    // Nearest-first is the default spread, so whoever sorts first is handed the lot.
                    items(helper, FAR_PAD).nudgePriority(1);
                })
                .thenIdle(60)
                .thenExecute(() -> {
                    helper.assertValueEqual(count(helper, FAR, Items.COBBLESTONE), LOT,
                            "the higher-priority pad gets it all even though it is three times further");
                    helper.assertValueEqual(count(helper, NEAR, Items.COBBLESTONE), 0,
                            "and the nearer one gets nothing while the other still has room");
                })
                .thenSucceed();
    }

    /** Round-robin exists so a sender with three chests fills three chests, not the first one. */
    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void roundRobinSpreadsALoadAcrossReceivers(GameTestHelper helper) {
        helper.startSequence()
                .thenExecute(() -> {
                    barrel(helper, SOURCE).setItem(0, new ItemStack(Items.COBBLESTONE, LOT));
                    barrel(helper, NEAR);
                    barrel(helper, FAR);
                    linkAll(helper, SOURCE_PAD, NEAR_PAD, FAR_PAD);

                    items(helper, SOURCE_PAD).setRole(false, true);
                    items(helper, SOURCE_PAD).setRedstoneMode(PadAction.OUT, RedstoneMode.ALWAYS);
                    items(helper, NEAR_PAD).setRole(true, false);
                    items(helper, FAR_PAD).setRole(true, false);
                    // The spread is the sending pad's own.
                    items(helper, SOURCE_PAD).setDistribution(PadAction.OUT, Distribution.ROUND_ROBIN);
                })
                .thenIdle(60)
                .thenExecute(() -> {
                    int near = count(helper, NEAR, Items.COBBLESTONE);
                    int far = count(helper, FAR, Items.COBBLESTONE);
                    helper.assertValueEqual(near + far, LOT, "everything still arrives somewhere");
                    helper.assertTrue(near > 0 && far > 0,
                            "and round-robin puts some in each, not all in the nearest: "
                                    + near + " near, " + far + " far");
                })
                .thenSucceed();
    }

    /** Redstone mode belongs to the link, not to the block the pad is stuck to. */
    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void aPadHeldOffByItsRedstoneModeMovesNothing(GameTestHelper helper) {
        helper.startSequence()
                .thenExecute(() -> {
                    barrel(helper, SOURCE).setItem(0, new ItemStack(Items.COBBLESTONE, 64));
                    barrel(helper, NEAR);
                    linkAll(helper, SOURCE_PAD, NEAR_PAD);
                    items(helper, SOURCE_PAD).setRole(false, true);
                    items(helper, SOURCE_PAD).setRedstoneMode(PadAction.OUT, RedstoneMode.ALWAYS);
                    items(helper, NEAR_PAD).setRole(true, false);
                    // Out needs a signal, and there is none.
                    items(helper, SOURCE_PAD).setRedstoneMode(PadAction.OUT, RedstoneMode.WITH_SIGNAL);
                })
                .thenIdle(60)
                .thenExecute(() -> helper.assertValueEqual(count(helper, NEAR, Items.COBBLESTONE), 0,
                        "a pad waiting for a signal it never got must not send"))
                .thenSucceed();
    }

    /**
     * In, Out and Push each have their own redstone mode, not one for all three, and a fresh pad
     * starts with Out waiting for a signal, Push and In taking whatever the signal says. On the
     * redstone kind all three ignore it: a sender that waited for a signal at its block would never
     * send the one it is there to read. With one mode for the whole link a pad set to stop sending
     * on a signal stopped taking on it too.
     */
    @GameTest(template = PLATFORM, timeoutTicks = 600)
    public static void inOutAndPushEachHaveTheirOwnRedstoneModeAndAFreshPadStartsWithThem(GameTestHelper helper) {
        PadFace fresh = detachedPad();
        for (TransferKind kind : TransferKind.all()) {
            PadChannel link = fresh.link(3, kind);
            boolean signals = kind == TransferKind.REDSTONE;
            helper.assertValueEqual(link.redstoneMode(PadAction.IN), RedstoneMode.ALWAYS,
                    "In's redstone mode on a fresh " + kind + " link");
            helper.assertValueEqual(link.redstoneMode(PadAction.OUT), signals ? RedstoneMode.ALWAYS : RedstoneMode.WITH_SIGNAL,
                    "Out's redstone mode on a fresh " + kind + " link");
            helper.assertValueEqual(link.redstoneMode(PadAction.PUSH), RedstoneMode.ALWAYS,
                    "Push's redstone mode on a fresh " + kind + " link");
        }

        Container source = barrel(helper, SOURCE);
        for (int slot = 0; slot < 16; slot++) {
            source.setItem(slot, new ItemStack(Items.COBBLESTONE, 64));
        }
        barrel(helper, NEAR);
        linkAll(helper, SOURCE_PAD, NEAR_PAD);
        PadChannel out = items(helper, SOURCE_PAD);
        PadChannel in = items(helper, NEAR_PAD);
        out.setRole(false, true);
        in.setRole(true, false);
        // Above each pad's block and beside nothing else of the rig: the two pad blocks stand side by side.
        BlockPos besideSender = SOURCE_PAD.above();
        BlockPos besideReceiver = NEAR_PAD.above();
        int[] seen = new int[1];

        helper.startSequence()
                .thenIdle(40)
                .thenExecute(() -> {
                    helper.assertValueEqual(count(helper, NEAR, Items.COBBLESTONE), 0,
                            "cobblestone at the other end of a sender whose Out is as a fresh pad has it, no signal anywhere");
                    helper.setBlock(besideSender, Blocks.REDSTONE_BLOCK);
                })
                .thenWaitUntil(() -> helper.assertTrue(count(helper, NEAR, Items.COBBLESTONE) > 0,
                        "a signal at a sender whose Out is as a fresh pad has it: it sends"))
                .thenExecute(() -> {
                    out.setPush(true);
                    IItemHandler door = helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK,
                            helper.absolutePos(SOURCE_PAD), Direction.NORTH);
                    helper.assertTrue(door != null, "the rig: the pad's own face answers");
                    helper.assertValueEqual(door.insertItem(0, new ItemStack(Items.DIRT, 16), false).getCount(), 0,
                            "dirt handed back by a Push as a fresh pad has it while a signal is on");
                    out.setRedstoneMode(PadAction.PUSH, RedstoneMode.WITHOUT_SIGNAL);
                    helper.assertValueEqual(out.redstoneMode(PadAction.OUT), RedstoneMode.WITH_SIGNAL,
                            "Out's redstone mode after Push's was set");
                    helper.assertValueEqual(out.redstoneMode(PadAction.IN), RedstoneMode.ALWAYS,
                            "In's redstone mode after Push's was set");
                    helper.assertValueEqual(door.insertItem(0, new ItemStack(Items.DIRT, 16), false).getCount(), 16,
                            "dirt handed back by a Push that a signal stops, while one is on");
                    helper.assertValueEqual(count(helper, NEAR, Items.DIRT), 16, "dirt at the other end");
                    out.setPush(false);
                    helper.setBlock(besideSender, Blocks.AIR);
                })
                .thenIdle(2)
                .thenExecute(() -> seen[0] = count(helper, NEAR, Items.COBBLESTONE))
                .thenIdle(40)
                .thenExecute(() -> {
                    helper.assertTrue(count(helper, SOURCE, Items.COBBLESTONE) > 0, "the rig: the sender still holds cobblestone");
                    helper.assertValueEqual(count(helper, NEAR, Items.COBBLESTONE), seen[0],
                            "cobblestone at the other end after the signal went from a sender whose Out is as a fresh pad has it");
                    out.setRedstoneMode(PadAction.OUT, RedstoneMode.ALWAYS);
                    helper.setBlock(besideReceiver, Blocks.REDSTONE_BLOCK);
                })
                .thenWaitUntil(() -> helper.assertTrue(count(helper, NEAR, Items.COBBLESTONE) > seen[0],
                        "a signal at a receiver whose In is as a fresh pad has it: it still takes"))
                .thenExecute(() -> in.setRedstoneMode(PadAction.IN, RedstoneMode.WITHOUT_SIGNAL))
                .thenIdle(2)
                .thenExecute(() -> seen[0] = count(helper, NEAR, Items.COBBLESTONE))
                .thenIdle(40)
                .thenExecute(() -> {
                    helper.assertTrue(count(helper, SOURCE, Items.COBBLESTONE) > 0, "the rig: the sender still holds cobblestone");
                    helper.assertValueEqual(count(helper, NEAR, Items.COBBLESTONE), seen[0],
                            "cobblestone at the other end while a signal is on at a receiver whose In needs none");
                    helper.setBlock(besideReceiver, Blocks.AIR);
                })
                .thenWaitUntil(() -> helper.assertTrue(count(helper, NEAR, Items.COBBLESTONE) > seen[0],
                        "the signal at the receiver is gone: In takes again"))
                .thenSucceed();
    }

    /**
     * The spread is the sending pad's own and not shared by the network: two pads
     * pushing on one channel into the same two stores each go their own way, and neither changes
     * the other's.
     */
    @GameTest(template = PLATFORM)
    public static void twoSendersOnOneChannelEachSpreadTheirOwnWay(GameTestHelper helper) {
        barrel(helper, SOURCE);
        barrel(helper, FROM);
        barrel(helper, NEAR);
        barrel(helper, FAR);
        LinkNetworkManager manager = manager(helper);
        UUID network = manager.join(face(helper, SOURCE_PAD), null);
        manager.join(face(helper, FROM_PAD), network);
        manager.join(face(helper, NEAR_PAD), network);
        manager.join(face(helper, FAR_PAD), network);
        items(helper, SOURCE_PAD).setPush(true);
        items(helper, FROM_PAD).setPush(true);
        items(helper, NEAR_PAD).setRole(true, false);
        items(helper, FAR_PAD).setRole(true, false);
        items(helper, FROM_PAD).setDistribution(Distribution.ROUND_ROBIN);
        helper.assertValueEqual(items(helper, SOURCE_PAD).distribution(PadAction.OUT), Distribution.NEAREST_FIRST,
                "the first pad's spread after the second pad's was set");
        IItemHandler first = helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK,
                helper.absolutePos(SOURCE_PAD), Direction.NORTH);
        IItemHandler second = helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK,
                helper.absolutePos(FROM_PAD), Direction.NORTH);
        helper.assertTrue(first != null && second != null, "the rig: both pads' own faces answer");

        for (int stack = 0; stack < 2; stack++) {
            helper.assertValueEqual(first.insertItem(0, new ItemStack(Items.COBBLESTONE, 64), false).getCount(), 0,
                    "cobblestone handed back by the first pad");
        }
        helper.assertValueEqual(count(helper, NEAR, Items.COBBLESTONE), 128,
                "cobblestone in the nearest store after two stacks through the pad set to nearest first");
        helper.assertValueEqual(count(helper, FAR, Items.COBBLESTONE), 0,
                "cobblestone in the far store after two stacks through the pad set to nearest first");

        for (int stack = 0; stack < 2; stack++) {
            helper.assertValueEqual(second.insertItem(0, new ItemStack(Items.DIRT, 64), false).getCount(), 0,
                    "dirt handed back by the second pad");
        }
        helper.assertValueEqual(count(helper, NEAR, Items.DIRT), 64,
                "dirt in the nearest store after two stacks through the pad set to round robin");
        helper.assertValueEqual(count(helper, FAR, Items.DIRT), 64,
                "dirt in the far store after two stacks through the pad set to round robin");

        helper.assertValueEqual(first.insertItem(0, new ItemStack(Items.COBBLESTONE, 64), false).getCount(), 0,
                "cobblestone handed back by the first pad");
        helper.assertValueEqual(count(helper, FAR, Items.COBBLESTONE), 0,
                "cobblestone in the far store after the second pad took its turns: the first pad is still nearest first");
        helper.succeed();
    }

    // ------------------------------------------------------------------ the network

    /** Reach is measured from the centre of the network's pads, and the centre moves with them. */
    @GameTest(template = PLATFORM)
    public static void reachIsMeasuredFromTheNetworksCentre(GameTestHelper helper) {
        barrel(helper, SOURCE);
        barrel(helper, FAR);
        LinkNetworkManager manager = manager(helper);
        UUID network = manager.join(face(helper, SOURCE_PAD), null);
        manager.join(face(helper, FAR_PAD), network);

        Vec3 source = helper.absolutePos(SOURCE_PAD).getCenter();
        Vec3 far = helper.absolutePos(FAR_PAD).getCenter();
        helper.assertValueEqual(manager.center(network), source.add(far).scale(0.5),
                "two pads: the centre sits halfway between them");
        helper.assertValueEqual(face(helper, SOURCE_PAD).networkCenter(), manager.center(network),
                "and every pad carries a copy of it");
        helper.assertTrue(face(helper, SOURCE_PAD).inReach() && face(helper, FAR_PAD).inReach(),
                "both are within base range of it");

        manager.leave(face(helper, FAR_PAD));
        helper.assertValueEqual(manager.center(network), source,
                "a pad leaving moves the centre onto what is left");

        // The geometry on its own: the range is a radius round the centre.
        int range = ServerConfig.valueOr(ServerConfig.LINK_BASE_RANGE, 16);
        helper.assertTrue(LinkReach.withinReach(new Vec3(range, 0, 0), Vec3.ZERO, range),
                "a pad exactly one range from the centre is in reach");
        helper.assertTrue(!LinkReach.withinReach(new Vec3(range + 1, 0, 0), Vec3.ZERO, range),
                "and one block further is not");

        helper.succeed();
    }

    /**
     * A network is a named thing a player made: it is listed while it exists, and it exists until its
     * owner deletes it, which they can only do once nothing is on it. Its last pad leaving loses
     * nothing.
     */
    @GameTest(template = PLATFORM)
    public static void aNetworkOutlivesItsLastPadUntilItsOwnerDeletesIt(GameTestHelper helper) {
        barrel(helper, SOURCE);
        barrel(helper, NEAR);
        LinkNetworkManager manager = manager(helper);

        UUID network = manager.create("Listing test", helper.getLevel().dimension());
        manager.setChannelName(network, ITEMS, "Ores");
        manager.join(face(helper, SOURCE_PAD), network);
        manager.join(face(helper, NEAR_PAD), network);

        // Other tests share this server, so the list is searched rather than counted.
        LinkNetworkManager.Summary listed = manager.summaries().stream()
                .filter(summary -> summary.id().equals(network)).findFirst().orElse(null);
        helper.assertTrue(listed != null, "the network is listed");
        helper.assertValueEqual(listed.name(), "Listing test", "under its name");
        helper.assertValueEqual(listed.pads(), 2, "with its pads counted");
        helper.assertValueEqual(face(helper, NEAR_PAD).networkName(), "Listing test", "and every pad knows the name");

        ServerPlayer player = testPlayer(helper);
        helper.assertTrue(!manager.delete(network, player), "a network with pads on it cannot be deleted");

        manager.leave(face(helper, SOURCE_PAD));
        manager.leave(face(helper, NEAR_PAD));
        helper.assertTrue(manager.exists(network), "a network with nothing left on it is kept");
        helper.assertValueEqual(manager.channelNames(network).get(ITEMS), "Ores", "what its channel is called");
        helper.assertTrue(manager.summaries().stream().anyMatch(summary -> summary.id().equals(network) && summary.pads() == 0),
                "and stays on the list, empty");

        helper.assertTrue(manager.delete(network, player), "its owner deletes it once it is empty");
        helper.assertTrue(!manager.exists(network), "and then it is gone");
        helper.assertTrue(manager.summaries().stream().noneMatch(summary -> summary.id().equals(network)), "off the list too");

        UUID unnamed = manager.join(face(helper, SOURCE_PAD), null);
        helper.assertTrue(!manager.networkName(unnamed).isBlank(), "a network made without a name still gets one");

        helper.succeed();
    }

    /**
     * The card's hard constraint is one per network, and a card that would do nothing is refused
     * at the slot rather than accepted and ignored: a second injector on the same network hands
     * it back, one on another network takes it.
     */
    @GameTest(template = PLATFORM)
    public static void aNetworkTakesOnlyOneUnboundCard(GameTestHelper helper) {
        barrel(helper, SOURCE);
        barrel(helper, NEAR);
        linkAll(helper, SOURCE_PAD, NEAR_PAD);
        LinkNetworkManager manager = manager(helper);
        UUID network = face(helper, SOURCE_PAD).networkId();
        EnergyInjectorBlockEntity second = injectorAt(helper, new BlockPos(4, 2, 4));
        manager.joinInjector(second, network);
        EnergyInjectorBlockEntity stranger = injectorAt(helper, new BlockPos(0, 2, 4));
        manager.joinInjector(stranger, manager.create("Another network", helper.getLevel().dimension()));

        ItemStack card = new ItemStack(ModItems.UNBOUND_LINK_CARD.get());
        helper.assertTrue(injector(helper).linkUpgrades()
                        .insertItem(EnergyInjectorBlockEntity.SLOT_CARD, card.copy(), false).isEmpty(),
                "the first card goes in");
        helper.assertTrue(face(helper, NEAR_PAD).reach().unbound(), "and every pad of the network is unbound");
        helper.assertTrue(!second.linkUpgrades()
                        .insertItem(EnergyInjectorBlockEntity.SLOT_CARD, card.copy(), false).isEmpty(),
                "a second injector on the network hands the second back");
        helper.assertTrue(stranger.linkUpgrades()
                        .insertItem(EnergyInjectorBlockEntity.SLOT_CARD, card.copy(), false).isEmpty(),
                "an injector on another network takes one of its own");

        injector(helper).linkUpgrades().extractItem(EnergyInjectorBlockEntity.SLOT_CARD, 1, false);
        helper.assertTrue(!face(helper, NEAR_PAD).reach().unbound(), "the card out, the network is bound again");
        helper.assertTrue(second.linkUpgrades()
                        .insertItem(EnergyInjectorBlockEntity.SLOT_CARD, card.copy(), false).isEmpty(),
                "and the second injector takes the card now");
        helper.succeed();
    }

    /** An injector set down where a player would put one, full of power. */
    static EnergyInjectorBlockEntity injectorAt(GameTestHelper helper, BlockPos pos) {
        helper.setBlock(pos, ModBlocks.ENERGY_INJECTOR.get());
        if (!(helper.getBlockEntity(pos) instanceof EnergyInjectorBlockEntity injector)) {
            throw new GameTestAssertException("no energy injector at " + pos);
        }
        injector.energyStorage().setEnergy(injector.energyStorage().capacity());
        return injector;
    }

    // ------------------------------------------------------------------ whose network it is

    /**
     * A network is its maker's: private until shared, and only the owner opens it up, invites or
     * removes. Flux Networks' half of the design, by request.
     */
    @GameTest(template = PLATFORM)
    public static void aNetworkIsItsOwnersUntilSharedOrInvited(GameTestHelper helper) {
        ServerPlayer owner = testPlayer(helper, "ag-owner");
        ServerPlayer guest = testPlayer(helper, "ag-guest");
        LinkNetworkManager manager = manager(helper);
        // A network nobody made is everyone's until somebody claims it, and then it is theirs alone.
        UUID nobodys = manager.create("Nobody's " + UUID.randomUUID(), helper.getLevel().dimension());
        helper.assertTrue(manager.isOwner(nobodys, guest) && manager.canAccess(nobodys, guest), "nobody's is everyone's");
        helper.assertTrue(manager.claim(nobodys, owner), "until claimed");
        helper.assertTrue(!manager.claim(nobodys, guest), "once");
        helper.assertTrue(manager.isOwner(nobodys, owner) && !manager.canAccess(nobodys, guest), "and then it is the claimant's");

        UUID mine = manager.create("Private " + UUID.randomUUID(), helper.getLevel().dimension(), owner);
        helper.assertTrue(manager.isOwner(mine, owner) && !manager.isOwner(mine, guest), "the maker owns it");
        helper.assertTrue(manager.canAccess(mine, owner) && !manager.canAccess(mine, guest), "and nobody else may use it yet");
        helper.assertTrue(manager.summaries(guest).stream().noneMatch(summary -> summary.id().equals(mine)),
                "a guest's picker does not even list it");
        helper.assertTrue(manager.summaries(owner).stream().anyMatch(summary -> summary.id().equals(mine)), "the owner's does");
        ServerPlayer op = testPlayer(helper, "ag-op", 2);
        helper.assertTrue(manager.isOwner(mine, op) && manager.canAccess(mine, op), "an operator runs every network");
        helper.assertTrue(manager.summaries(op).stream().anyMatch(summary -> summary.id().equals(mine)), "and sees every one");
        helper.assertTrue(!manager.share(mine, guest, Sharing.PUBLIC) && manager.sharing(mine) == Sharing.PRIVATE, "a guest cannot open it up");
        helper.assertTrue(!manager.invite(mine, guest, guest.getUUID(), "ag-guest"), "nor let themselves in");
        helper.assertTrue(!manager.invite(mine, owner, owner.getUUID(), "ag-owner"), "and the owner needs no letting in");

        // Through the windows: a pick the guest may not make does nothing, and neither does carry.
        barrel(helper, SOURCE);
        List<LinkNetworkManager.Summary> theirs = manager.summaries(owner);
        NetworkPickerMenu forged = new NetworkPickerMenu(1, guest.getInventory(), helper.absolutePos(SOURCE_PAD),
                Direction.NORTH, new NetworkPickerMenu.Snapshot(theirs, Optional.empty(), false, List.of(), Optional.empty(),
                NetworkPickerMenu.Opening.HARMLESS));
        for (int index = 0; index < theirs.size(); index++) {
            if (theirs.get(index).id().equals(mine)) {
                helper.assertTrue(!forged.clickMenuButton(guest, forged.pressOf(NetworkPickerMenu.BUTTON_PICK_BASE + index)),
                        "a pick of a network the guest may not use is refused");
            }
        }
        helper.assertTrue(!face(helper, SOURCE_PAD).isLinked(), "and the pad stays off it");
        manager.join(face(helper, SOURCE_PAD), mine);
        LogicPadMenu window = new LogicPadMenu(1, guest.getInventory(), padBlock(helper, SOURCE_PAD), Direction.NORTH);
        helper.assertTrue(!window.mayChangeNetwork(), "the guest's window says the network is not theirs");
        helper.assertTrue(!window.clickMenuButton(guest, LogicPadMenu.BUTTON_INSERT), "so a role is refused");
        helper.assertTrue(!manager.channelCarries(mine, 0, TransferKind.ITEM), "and nothing changed");

        // A click on the pad opens nothing for the guest, bare hand or tool; the owner gets the window.
        guest.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        rightClick(helper, guest, SOURCE_PAD, false);
        helper.assertTrue(!(guest.containerMenu instanceof LogicPadMenu), "a guest's click on the pad opens nothing");
        guest.setItemInHand(InteractionHand.MAIN_HAND, ModItems.LINKING_TOOL.toStack());
        rightClick(helper, guest, SOURCE_PAD, false);
        helper.assertTrue(!(guest.containerMenu instanceof LogicPadMenu), "nor does the tool's");
        owner.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        rightClick(helper, owner, SOURCE_PAD, false);
        padWindow(helper, owner);
        owner.closeContainer();

        // The owner invites by id, and the guest is in until taken off again.
        // The name lookup asks who is online or known, and a test server has neither: by id is the rest of it.
        helper.assertTrue(manager.invite(mine, owner, guest.getUUID(), "ag-guest"), "the owner invites");
        helper.assertTrue(manager.canAccess(mine, guest) && !manager.isOwner(mine, guest), "the guest is in, and not the owner");
        helper.assertTrue(manager.members(mine).stream().anyMatch(member -> member.id().equals(guest.getUUID())), "and listed");

        // The network can be handed to one of the invited, and the old owner stays invited.
        helper.assertTrue(!manager.transfer(mine, guest, guest.getUUID()), "a member cannot take the network");
        helper.assertTrue(manager.transfer(mine, owner, guest.getUUID()), "the owner can hand it over");
        helper.assertTrue(manager.isOwner(mine, guest) && !manager.isOwner(mine, owner) && manager.canAccess(mine, owner),
                "and is then a guest on their old network");
        helper.assertTrue(manager.transfer(mine, guest, owner.getUUID()), "which can be handed back");
        helper.assertTrue(manager.isOwner(mine, owner) && !manager.isOwner(mine, guest) && manager.canAccess(mine, guest),
                "as it was");

        // A member's own pad comes off the network with them. Placed a layer up: the platform's
        // floor is at y=1, and a pad is placed into air, not into the floor.
        BlockPos theirBarrel = NEAR.above();
        BlockPos theirPad = NEAR_PAD.above();
        helper.setBlock(theirBarrel, Blocks.BARREL);
        placePad(helper, guest, theirBarrel, Direction.SOUTH);
        helper.assertTrue(guest.getUUID().equals(face(helper, theirPad).placer()), "a placed pad remembers who placed it");
        manager.join(face(helper, theirPad), mine);
        helper.assertTrue(face(helper, theirPad).isLinked(), "and an invited player's pad is on the network");
        helper.assertTrue(manager.summaries(guest).stream().anyMatch(summary -> summary.id().equals(mine)), "the picker shows it now");
        guest.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        rightClick(helper, guest, SOURCE_PAD, false);
        window = padWindow(helper, guest);
        helper.assertTrue(window.mayChangeNetwork()
                        && window.clickMenuButton(guest, LogicPadMenu.BUTTON_INSERT),
                "the pad opens for the guest now, and its roles are theirs to switch");
        guest.closeContainer();
        helper.assertTrue(manager.channelCarries(mine, 0, TransferKind.ITEM), "which it did");
        helper.assertTrue(!manager.removeMember(mine, guest, guest.getUUID()), "a guest cannot remove");
        helper.assertTrue(manager.removeMember(mine, owner, guest.getUUID()) && !manager.canAccess(mine, guest),
                "the owner can, and the guest is out");
        helper.assertTrue(!face(helper, theirPad).isLinked(), "and their pad came off with them");
        helper.assertTrue(face(helper, SOURCE_PAD).isLinked(), "a pad nobody placed stays on regardless");

        // Public: anyone.
        helper.assertTrue(manager.share(mine, owner, Sharing.PUBLIC) && manager.canAccess(mine, guest), "shared, the guest is in again");
        helper.assertTrue(manager.summaries(guest).stream().anyMatch(summary -> summary.id().equals(mine) && summary.access().sharing() == Sharing.PUBLIC),
                "and the picker says so");
        helper.succeed();
    }

    /**
     * A window outlives nothing it was opened on. A guest the owner takes off the network while
     * the picker over the owner's pad is open may not take the pad off, put it on another
     * network or reach the window through a payload, and the overview's Back opens no picker
     * over it. Before, the picker asked only the distance, and Leave took the owner's pad off.
     */
    @GameTest(template = PLATFORM)
    public static void aPickerLeftOpenByAGuestTakenOffTheNetworkChangesNothing(GameTestHelper helper) {
        ServerPlayer owner = testPlayer(helper, "ag-owner");
        ServerPlayer guest = testPlayer(helper, "ag-guest");
        guest.setPos(helper.absoluteVec(new Vec3(2.5, 2.0, 2.5)));
        LinkNetworkManager manager = manager(helper);
        UUID mine = manager.create("Private " + UUID.randomUUID(), helper.getLevel().dimension(), owner);
        helper.assertTrue(manager.invite(mine, owner, guest.getUUID(), "ag-guest"), "the guest is invited");
        barrel(helper, SOURCE);
        manager.join(face(helper, SOURCE_PAD), mine);
        BlockPos pad = helper.absolutePos(SOURCE_PAD);

        NetworkPickerMenu.open(guest, helper.getLevel(), new LinkedPlace(pad, Direction.NORTH));
        helper.assertTrue(guest.containerMenu instanceof NetworkPickerMenu, "the invited guest opens the picker");
        NetworkPickerMenu picker = (NetworkPickerMenu) guest.containerMenu;
        helper.assertTrue(picker.stillValid(guest), "and it is theirs while they are invited");

        helper.assertTrue(manager.removeMember(mine, owner, guest.getUUID()), "the owner takes the guest off");
        helper.assertTrue(!picker.stillValid(guest), "and the window is no longer the guest's");
        helper.assertTrue(ModNetwork.openWindow(guest, picker.containerId, NetworkPickerMenu.class) == null,
                "so no payload reaches it");
        helper.assertTrue(!picker.clickMenuButton(guest, NetworkPickerMenu.BUTTON_LEAVE), "Leave is refused");
        picker.create(guest, "Taken " + UUID.randomUUID());
        helper.assertValueEqual(face(helper, SOURCE_PAD).networkId(), mine, "and the pad stays on the owner's network");

        guest.closeContainer();
        NetworkPickerMenu.open(guest, helper.getLevel(), new LinkedPlace(pad, Direction.NORTH));
        helper.assertTrue(!(guest.containerMenu instanceof NetworkPickerMenu), "the way back from the overview opens no picker over it");
        helper.succeed();
    }

    /**
     * The picker's cross and its Leave are there only while a press does something. The screen
     * draws a row's cross where {@code NetworkPickerMenu.canDelete} says so and Leave where
     * {@code canLeave} does, so what they say is held against what the press does: the owner's
     * empty network, the owner's network with a pad on it, and the owner's empty network seen by
     * a guest invited to it; a row without a cross says why, a claimed network's too; Leave on a pad
     * on no network and on one that is on one.
     */
    @GameTest(template = PLATFORM)
    public static void aPickersCrossAndLeaveAreThereOnlyWhileAPressDoesSomething(GameTestHelper helper) {
        LinkNetworkManager manager = manager(helper);
        ServerPlayer owner = withAConnection(helper, testPlayer(helper, "cross_owner"));
        ServerPlayer guest = withAConnection(helper, testPlayer(helper, "cross_guest"));
        String tag = "!cross " + UUID.randomUUID().toString().substring(0, 6);
        UUID empty = manager.create(tag + " empty", helper.getLevel().dimension(), owner);
        UUID used = manager.create(tag + " used", helper.getLevel().dimension(), owner);
        UUID shared = manager.create(tag + " shared", helper.getLevel().dimension(), owner);
        helper.assertTrue(manager.invite(shared, owner, guest.getUUID(), "cross_guest"), "the rig: the guest is invited");
        barrel(helper, SOURCE);
        barrel(helper, NEAR);
        manager.join(face(helper, NEAR_PAD), used);
        BlockPos pad = helper.absolutePos(SOURCE_PAD);

        record Case(String what, ServerPlayer by, UUID network, boolean cross, String why) {
        }
        List<String> wrong = new ArrayList<>();
        for (Case each : List.of(new Case("the guest's cross on a network they are invited to", guest, shared, false, ".not_yours"),
                new Case("the owner's cross on a network with a pad on it", owner, used, false, ".in_use"),
                new Case("the owner's cross on an empty network", owner, empty, true, ""),
                new Case("the owner's cross on the empty network the guest could not forget", owner, shared, true, ""))) {
            NetworkPickerMenu.open(each.by(), helper.getLevel(), new LinkedPlace(pad, Direction.NORTH));
            NetworkPickerMenu picker = picker(helper, each.by());
            int row = rowOf(picker, each.network());
            helper.assertTrue(row >= 0, "the rig: " + each.what() + " has a row");
            boolean said = NetworkPickerMenu.canDelete(picker.choices().get(row));
            Component why = PickerWindowText.whyNoBin(picker.choices().get(row));
            String told = why != null && why.getContents() instanceof TranslatableContents says ? says.getKey() : "";
            if (each.why().isEmpty() ? why != null : !told.endsWith(each.why())) {
                wrong.add(each.what() + ": the row says \"" + told + "\"");
            }
            picker.clickMenuButton(each.by(), picker.pressOf(NetworkPickerMenu.BUTTON_DELETE_BASE + row));
            boolean gone = !manager.exists(each.network());
            if (said != each.cross() || gone != said) {
                wrong.add(each.what() + ": " + (said ? "drawn" : "not drawn") + ", and the press "
                        + (gone ? "forgot the network" : "left the network standing"));
            }
            each.by().closeContainer();
        }

        NetworkPickerMenu.open(owner, helper.getLevel(), new LinkedPlace(pad, Direction.NORTH));
        NetworkPickerMenu picker = picker(helper, owner);
        boolean taken = picker.clickMenuButton(owner, NetworkPickerMenu.BUTTON_LEAVE);
        if (picker.canLeave() || taken || !(owner.containerMenu instanceof NetworkPickerMenu)) {
            wrong.add("Leave on a pad on no network: " + (picker.canLeave() ? "drawn" : "not drawn") + ", the press was "
                    + (taken ? "taken" : "refused") + " and the window is " + owner.containerMenu.getClass().getSimpleName());
        }
        owner.closeContainer();
        manager.join(face(helper, SOURCE_PAD), used);
        NetworkPickerMenu.open(owner, helper.getLevel(), new LinkedPlace(pad, Direction.NORTH));
        picker = picker(helper, owner);
        boolean said = picker.canLeave();
        picker.clickMenuButton(owner, NetworkPickerMenu.BUTTON_LEAVE);
        if (!said || face(helper, SOURCE_PAD).isLinked()) {
            wrong.add("Leave on a pad on a network: " + (said ? "drawn" : "not drawn") + ", and after the press the pad is "
                    + (face(helper, SOURCE_PAD).isLinked() ? "still on it" : "off it"));
        }
        helper.assertTrue(wrong.isEmpty(), "a button of the picker is drawn dead or hidden alive: " + wrong);
        helper.succeed();
    }

    // ------------------------------------------------------------------ at scale

    private static final Logger LOGGER = LogUtils.getLogger();
    /** Rounds of the stress test: enough for the JIT to have seen the code. */
    private static final int ROUNDS = 20;

    /**
     * Three hundred pads on one network and fifty of them pushed into as a hopper would, then a
     * timed pass with fifty senders, once per spread. The receiver lists are sorted once and
     * kept, so what is left is the sends themselves: even split has each of fifty senders
     * putting one item into each of thirty-two barrels, the worst case; the other three hand
     * each send to one barrel. The numbers go to the log; the bounds are a regression guard,
     * not a target.
     */
    @GameTest(template = ARENA, timeoutTicks = 400)
    public static void threeHundredPadsAndFiftyPushersStayCheap(GameTestHelper helper) {
        stressNetwork(helper, Distribution.EVEN_SPLIT);
    }

    @GameTest(template = ARENA, timeoutTicks = 400)
    public static void threeHundredPadsAndFiftyPushersStayCheapNearestFirst(GameTestHelper helper) {
        stressNetwork(helper, Distribution.NEAREST_FIRST);
    }

    @GameTest(template = ARENA, timeoutTicks = 400)
    public static void threeHundredPadsAndFiftyPushersStayCheapRoundRobin(GameTestHelper helper) {
        stressNetwork(helper, Distribution.ROUND_ROBIN);
    }

    @GameTest(template = ARENA, timeoutTicks = 400)
    public static void threeHundredPadsAndFiftyPushersStayCheapRandom(GameTestHelper helper) {
        stressNetwork(helper, Distribution.RANDOM);
    }

    private static void stressNetwork(GameTestHelper helper, Distribution distribution) {
        // A checkerboard of barrels and pad blocks, so every pad face looks straight at a barrel.
        for (int x = 1; x <= 8; x++) {
            for (int y = 1; y <= 8; y++) {
                for (int z = 1; z <= 8; z++) {
                    if (((x + y + z) & 1) == 0) {
                        helper.setBlock(new BlockPos(x, y, z), Blocks.BARREL);
                    }
                }
            }
        }
        List<PadFace> pads = new ArrayList<>();
        for (int x = 1; x <= 8 && pads.size() < 300; x++) {
            for (int y = 1; y <= 8 && pads.size() < 300; y++) {
                for (int z = 1; z <= 8 && pads.size() < 300; z++) {
                    BlockPos pos = new BlockPos(x, y, z);
                    if (((x + y + z) & 1) == 0) {
                        continue;
                    }
                    for (Direction facing : Direction.values()) {
                        if (pads.size() < 300 && helper.getBlockState(pos.relative(facing)).is(Blocks.BARREL)) {
                            pad(helper, pos, facing);
                            pads.add(padBlock(helper, pos).face(facing));
                        }
                    }
                }
            }
        }
        helper.assertValueEqual(pads.size(), 300, "three hundred pads");

        LinkNetworkManager manager = manager(helper);
        UUID network = null;
        for (PadFace pad : pads) {
            network = manager.join(pad, network);
        }
        List<PadFace> pushers = pads.subList(0, 50);
        for (PadFace pad : pads) {
            pad.link(ITEMS, TransferKind.ITEM).setRole(true, false);
        }
        for (PadFace pusher : pushers) {
            pusher.link(ITEMS, TransferKind.ITEM).setPush(true);
            pusher.link(ITEMS, TransferKind.ITEM).setDistribution(distribution);
        }
        BlockPos spot = new BlockPos(9, 1, 9);
        helper.setBlock(spot, ModBlocks.ENERGY_INJECTOR.get());
        EnergyInjectorBlockEntity injector = (EnergyInjectorBlockEntity) helper.getBlockEntity(spot);
        injector.energyStorage().setEnergy(injector.energyStorage().capacity());
        manager.joinInjector(injector, network);

        // Fifty stacks pushed, each simulated then moved, as a hopper or a pattern provider does it;
        // then fifty single items, four times over, the hopper's own rhythm. Each measured cold on
        // the first round (the test is the first time this code runs) and warm as the best of the
        // rest, so a garbage collection landing in one round does not stand for the code.
        long stackCold = 0;
        long stackWarm = 0;
        long singleCold = 0;
        long singleWarm = 0;
        for (int round = 0; round < ROUNDS; round++) {
            long start = System.nanoTime();
            for (PadFace pusher : pushers) {
                ItemStack stack = new ItemStack(Items.COBBLESTONE, 64);
                pusher.passthrough().insertItem(0, stack, true);
                helper.assertTrue(pusher.passthrough().insertItem(0, stack, false).isEmpty(), "a stack finds room");
            }
            long stackMicros = (System.nanoTime() - start) / 1_000 / pushers.size();
            start = System.nanoTime();
            for (int n = 0; n < 4; n++) {
                for (PadFace pusher : pushers) {
                    ItemStack one = new ItemStack(Items.COBBLESTONE);
                    pusher.passthrough().insertItem(0, one, true);
                    pusher.passthrough().insertItem(0, one, false);
                }
            }
            long singleMicros = (System.nanoTime() - start) / 1_000 / (4 * pushers.size());
            if (round == 0) {
                stackCold = stackMicros;
                singleCold = singleMicros;
                stackWarm = stackMicros;
                singleWarm = singleMicros;
            } else {
                stackWarm = Math.min(stackWarm, stackMicros);
                singleWarm = Math.min(singleWarm, singleMicros);
            }
        }

        // Passes with fifty senders, each due and each with a full barrel to send out of: the
        // first cold, the best of the rest warm. The clock is moved past every Delay between passes.
        for (PadFace pusher : pushers) {
            pusher.link(ITEMS, TransferKind.ITEM).setRole(true, true);
            pusher.link(ITEMS, TransferKind.ITEM).setRedstoneMode(PadAction.OUT, RedstoneMode.ALWAYS);
            Container barrel = (Container) helper.getLevel().getBlockEntity(pusher.targetPos());
            for (int slot = 0; slot < barrel.getContainerSize(); slot++) {
                barrel.setItem(slot, new ItemStack(Items.COBBLESTONE, 64));
            }
        }
        long passCold = 0;
        long passWarm = 0;
        long time = helper.getLevel().getGameTime();
        for (int round = 0; round < ROUNDS; round++) {
            injector.energyStorage().setEnergy(injector.energyStorage().capacity());
            long start = System.nanoTime();
            boolean moved = manager.passNow(network, time);
            long passMicros = (System.nanoTime() - start) / 1_000;
            helper.assertTrue(moved, "pass " + round + " moved something");
            if (round == 0) {
                passCold = passMicros;
                passWarm = passMicros;
            } else {
                passWarm = Math.min(passWarm, passMicros);
            }
            time += 10_000;
        }

        LOGGER.info("300 pads, 50 pushers, {}, cold then best of {} rounds: pushed stack {} / {} us, "
                        + "pushed item {} / {} us, pass of 50 senders {} / {} us",
                distribution, ROUNDS, stackCold, stackWarm, singleCold, singleWarm, passCold, passWarm);
        helper.assertTrue(stackWarm < 5_000, "a pushed stack costs under 5 ms, took " + stackWarm + " us");
        helper.assertTrue(singleWarm < 2_000, "a pushed item costs under 2 ms, took " + singleWarm + " us");
        helper.assertTrue(passWarm < 50_000, "a pass of fifty senders costs under 50 ms, took " + passWarm + " us");
        helper.succeed();
    }

    // ------------------------------------------------------------------ pushed into a pad

    /**
     * The pattern-provider case: the block behind a pad hands it items, and they go straight out
     * on the channels the pad sends on, with no injector on the network and no clock in between.
     */
    @GameTest(template = PLATFORM)
    public static void aBlockPushingIntoAPadSendsThroughTheNetworkForFree(GameTestHelper helper) {
        barrel(helper, SOURCE);
        barrel(helper, NEAR);
        LinkNetworkManager manager = manager(helper);
        UUID network = manager.join(face(helper, SOURCE_PAD), null);
        manager.join(face(helper, NEAR_PAD), network);
        items(helper, NEAR_PAD).setRole(true, false);

        helper.assertTrue(helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK,
                        helper.absolutePos(SOURCE_PAD), Direction.UP) == null,
                "a face with no pad on it is nothing to push into");
        IItemHandler door = helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK,
                helper.absolutePos(SOURCE_PAD), Direction.NORTH);
        helper.assertTrue(door != null, "the pad's own face answers");
        ItemStack cobble = new ItemStack(Items.COBBLESTONE, 64);
        helper.assertValueEqual(door.insertItem(0, cobble, false).getCount(), 64,
                "a pad with PU on no channel hands the whole lot back");
        items(helper, SOURCE_PAD).setRole(false, true);
        items(helper, SOURCE_PAD).setRedstoneMode(PadAction.OUT, RedstoneMode.ALWAYS);
        helper.assertValueEqual(door.insertItem(0, cobble, false).getCount(), 64,
                "EX is the timed pull, not the door: still handed back");
        items(helper, SOURCE_PAD).setRole(false, false);

        items(helper, SOURCE_PAD).setPush(true);
        helper.assertValueEqual(door.insertItem(0, cobble, true).getCount(), 0, "simulated: there is room for all of it");
        helper.assertValueEqual(count(helper, NEAR, Items.COBBLESTONE), 0, "and a simulation moves nothing");
        helper.assertValueEqual(door.insertItem(0, cobble, false).getCount(), 0, "pushed: all of it taken");
        helper.assertValueEqual(count(helper, NEAR, Items.COBBLESTONE), 64,
                "and in the barrel at the other end at once, with no injector paying for it");
        helper.assertValueEqual(count(helper, SOURCE, Items.COBBLESTONE), 0, "the pad's own block is not where it went");
        helper.assertTrue(door.getStackInSlot(0).isEmpty() && door.extractItem(0, 1, false).isEmpty(),
                "the pad holds nothing and hands nothing out");
        helper.succeed();
    }

    /** What a pushed stack still obeys: spread, the receivers' keep, and the filters. */
    @GameTest(template = PLATFORM)
    public static void aPushedStackObeysTheReceiversAndTheSpread(GameTestHelper helper) {
        barrel(helper, SOURCE);
        barrel(helper, NEAR);
        barrel(helper, FAR);
        LinkNetworkManager manager = manager(helper);
        UUID network = manager.join(face(helper, SOURCE_PAD), null);
        manager.join(face(helper, NEAR_PAD), network);
        manager.join(face(helper, FAR_PAD), network);
        items(helper, SOURCE_PAD).setPush(true);
        items(helper, NEAR_PAD).setRole(true, false);
        items(helper, FAR_PAD).setRole(true, false);
        IItemHandler door = helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK,
                helper.absolutePos(SOURCE_PAD), Direction.NORTH);
        helper.assertTrue(door != null, "the pad's own face answers");

        // Even split shares a pushed stack as it shares a send.
        items(helper, SOURCE_PAD).setDistribution(Distribution.EVEN_SPLIT);
        helper.assertValueEqual(door.insertItem(0, new ItemStack(Items.COBBLESTONE, 64), false).getCount(), 0, "all taken");
        helper.assertValueEqual(count(helper, NEAR, Items.COBBLESTONE), 32, "half here");
        helper.assertValueEqual(count(helper, FAR, Items.COBBLESTONE), 32, "half there");

        // A hopper simulates before it moves, and a simulation must not take a turn: singles still alternate.
        for (int n = 0; n < 4; n++) {
            door.insertItem(0, new ItemStack(Items.COBBLESTONE), true);
            door.insertItem(0, new ItemStack(Items.COBBLESTONE), false);
        }
        helper.assertValueEqual(count(helper, NEAR, Items.COBBLESTONE), 34, "two of four singles here");
        helper.assertValueEqual(count(helper, FAR, Items.COBBLESTONE), 34, "and two there");

        // A receiver's keep still stops it, and the rest goes to whoever is next.
        items(helper, SOURCE_PAD).setDistribution(Distribution.NEAREST_FIRST);
        items(helper, NEAR_PAD).setKeep(40);
        helper.assertValueEqual(door.insertItem(0, new ItemStack(Items.COBBLESTONE, 64), false).getCount(), 0, "still all taken");
        helper.assertValueEqual(count(helper, NEAR, Items.COBBLESTONE), 40, "the nearest stops at its keep");
        helper.assertValueEqual(count(helper, FAR, Items.COBBLESTONE), 92, "and the far one takes the rest");

        // A receiver's filter says no, and what it refuses comes back to the pusher.
        ItemStack filter = ModItems.FILTER.toStack();
        FilterItem.setContents(filter, FilterContents.EMPTY.add(FilterContents.Entry.ofItem(new ItemStack(Items.DIRT))));
        face(helper, FAR_PAD).filterHandler().setStackInSlot(PadFace.filterSlot(ITEMS, TransferKind.ITEM), filter);
        items(helper, NEAR_PAD).setRole(false, false);
        helper.assertValueEqual(door.insertItem(0, new ItemStack(Items.COBBLESTONE, 8), false).getCount(), 8,
                "cobble is not on the far pad's list, so it comes back");
        helper.assertValueEqual(door.insertItem(0, new ItemStack(Items.DIRT, 8), false).getCount(), 0, "dirt is");
        helper.assertValueEqual(count(helper, FAR, Items.DIRT), 8, "and lands");
        helper.succeed();
    }

    /**
     * Round robin hands each send whole to the next receiver in line; random to one it rolled.
     * Both roll or step AFTER the real push, so the simulated push a hopper makes first lands
     * where the real one will.
     */
    @GameTest(template = PLATFORM)
    public static void roundRobinAndRandomHandEachSendToOneReceiver(GameTestHelper helper) {
        barrel(helper, SOURCE);
        barrel(helper, NEAR);
        barrel(helper, FAR);
        LinkNetworkManager manager = manager(helper);
        UUID network = manager.join(face(helper, SOURCE_PAD), null);
        manager.join(face(helper, NEAR_PAD), network);
        manager.join(face(helper, FAR_PAD), network);
        items(helper, SOURCE_PAD).setPush(true);
        items(helper, NEAR_PAD).setRole(true, false);
        items(helper, FAR_PAD).setRole(true, false);
        IItemHandler door = helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK,
                helper.absolutePos(SOURCE_PAD), Direction.NORTH);
        helper.assertTrue(door != null, "the pad's own face answers");

        // Round robin: a whole stack to the nearest, the next whole stack to the other. A push has a spread of its own.
        items(helper, SOURCE_PAD).setDistribution(PadAction.PUSH, Distribution.ROUND_ROBIN);
        helper.assertValueEqual(door.insertItem(0, new ItemStack(Items.COBBLESTONE, 64), false).getCount(), 0, "all taken");
        helper.assertValueEqual(count(helper, NEAR, Items.COBBLESTONE), 64, "the first send goes whole to the nearest");
        helper.assertValueEqual(count(helper, FAR, Items.COBBLESTONE), 0, "and nothing to the other");
        helper.assertValueEqual(door.insertItem(0, new ItemStack(Items.COBBLESTONE, 64), false).getCount(), 0, "all taken again");
        helper.assertValueEqual(count(helper, FAR, Items.COBBLESTONE), 64, "the second goes whole to the other");
        helper.assertValueEqual(count(helper, NEAR, Items.COBBLESTONE), 64, "and the nearest gets nothing this time");
        for (int n = 0; n < 4; n++) {
            door.insertItem(0, new ItemStack(Items.COBBLESTONE), true);
            door.insertItem(0, new ItemStack(Items.COBBLESTONE), false);
        }
        helper.assertValueEqual(count(helper, NEAR, Items.COBBLESTONE), 66, "singles take turns, simulations take none");
        helper.assertValueEqual(count(helper, FAR, Items.COBBLESTONE), 66, "two each");
        helper.assertValueEqual(items(helper, SOURCE_PAD).peekTurn(PadAction.OUT), 0, "the turn Out is at, after six pushes");

        // Random: the real push lands where the queue stood, which is where the simulation looked.
        items(helper, SOURCE_PAD).setDistribution(PadAction.PUSH, Distribution.RANDOM);
        PadChannel sender = items(helper, SOURCE_PAD);
        for (int n = 0; n < 40; n++) {
            int at = Math.floorMod(sender.peekTurn(PadAction.PUSH), 2);
            int near = count(helper, NEAR, Items.COBBLESTONE);
            int far = count(helper, FAR, Items.COBBLESTONE);
            door.insertItem(0, new ItemStack(Items.COBBLESTONE), true);
            helper.assertTrue(count(helper, NEAR, Items.COBBLESTONE) == near && count(helper, FAR, Items.COBBLESTONE) == far,
                    "a simulation moves nothing");
            helper.assertValueEqual(door.insertItem(0, new ItemStack(Items.COBBLESTONE), false).getCount(), 0, "taken");
            helper.assertValueEqual(count(helper, at == 0 ? NEAR : FAR, Items.COBBLESTONE), (at == 0 ? near : far) + 1,
                    "and lands on the one the queue stood at");
        }
        helper.assertTrue(count(helper, NEAR, Items.COBBLESTONE) > 66 && count(helper, FAR, Items.COBBLESTONE) > 66,
                "forty rolls picked both at least once");
        helper.succeed();
    }

    /** Fluid pushed into a pad goes the same way, into a tank on the channel. */
    @GameTest(template = PLATFORM)
    public static void aPushedFluidFillsATankOnTheChannel(GameTestHelper helper) {
        barrel(helper, SOURCE);
        helper.setBlock(NEAR, Blocks.CAULDRON);
        pad(helper, NEAR_PAD, Direction.NORTH);
        LinkNetworkManager manager = manager(helper);
        UUID network = manager.join(face(helper, SOURCE_PAD), null);
        manager.join(face(helper, NEAR_PAD), network);
        face(helper, SOURCE_PAD).link(ITEMS, TransferKind.FLUID).setPush(true);
        face(helper, NEAR_PAD).link(ITEMS, TransferKind.FLUID).setRole(true, false);
        IFluidHandler door = helper.getLevel().getCapability(Capabilities.FluidHandler.BLOCK,
                helper.absolutePos(SOURCE_PAD), Direction.NORTH);
        helper.assertTrue(door != null, "the pad's face answers for fluid");

        FluidStack bucket = new FluidStack(Fluids.WATER, 1000);
        helper.assertValueEqual(door.fill(bucket, IFluidHandler.FluidAction.SIMULATE), 1000, "simulated: a bucket fits");
        helper.assertBlock(NEAR, block -> block == Blocks.CAULDRON, "and a simulation fills nothing");
        helper.assertValueEqual(door.fill(bucket, IFluidHandler.FluidAction.EXECUTE), 1000, "pushed: a bucket taken");
        helper.assertBlock(NEAR, block -> block == Blocks.WATER_CAULDRON, "and the cauldron on the channel holds it");
        helper.assertTrue(door.drain(1000, IFluidHandler.FluidAction.EXECUTE).isEmpty(), "nothing drains back out of a pad");
        helper.succeed();
    }

    /** FE pushed into a pad goes the same way, into a bank on the channel. */
    @GameTest(template = PLATFORM)
    public static void aPushedChargeReachesABankOnTheChannel(GameTestHelper helper) {
        barrel(helper, SOURCE);
        helper.setBlock(NEAR, ModBlocks.SURGE_BANK.get());
        openEnergy(machine(helper, NEAR));
        pad(helper, NEAR_PAD, Direction.NORTH);
        LinkNetworkManager manager = manager(helper);
        UUID network = manager.join(face(helper, SOURCE_PAD), null);
        manager.join(face(helper, NEAR_PAD), network);
        face(helper, SOURCE_PAD).link(ITEMS, TransferKind.ENERGY).setPush(true);
        face(helper, NEAR_PAD).link(ITEMS, TransferKind.ENERGY).setRole(true, false);
        IEnergyStorage door = helper.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK,
                helper.absolutePos(SOURCE_PAD), Direction.NORTH);
        helper.assertTrue(door != null && door.canReceive() && !door.canExtract(), "the pad's face takes FE and gives none");

        helper.assertValueEqual(door.receiveEnergy(5000, true), 5000, "simulated: the bank has room");
        helper.assertValueEqual(machine(helper, NEAR).energyStorage().stored(), 0L, "and a simulation moves nothing");
        helper.assertValueEqual(door.receiveEnergy(5000, false), 5000, "pushed: taken");
        helper.assertValueEqual(machine(helper, NEAR).energyStorage().stored(), 5000L, "and in the bank at once");
        helper.assertValueEqual(door.extractEnergy(1000, false), 0, "nothing comes back out");
        helper.succeed();
    }

    // ------------------------------------------------------------------ the pad, in isolation

    @GameTest(template = EMPTY)
    public static void priorityStepsBothWaysAndGoesNegative(GameTestHelper helper) {
        PadChannel link = detachedPad().link(ITEMS, TransferKind.ITEM);

        helper.assertValueEqual(link.priority(), 0, "a fresh pad sits in the middle");
        link.nudgePriority(-1);
        helper.assertValueEqual(link.priority(), -1,
                "and can be told to go last, which a button that only cycles upwards cannot say");
        link.nudgePriority(-8);
        helper.assertValueEqual(link.priority(), -9, "the big step moves eight at a time");
        link.nudgePriority(1000);
        helper.assertValueEqual(link.priority(), PadChannel.MAX_PRIORITY,
                "and it stops at the end rather than wrapping round to the bottom");

        helper.succeed();
    }

    /** The filter a channel obeys is the Filter item in that channel's slot, and only that one. */
    @GameTest(template = EMPTY)
    public static void aPadReadsTheFilterInItsSlotForThatChannel(GameTestHelper helper) {
        PadFace pad = detachedPad();
        PadChannel white = pad.link(0, TransferKind.ITEM);
        ItemStack cobble = new ItemStack(Items.COBBLESTONE);
        ItemStack dirt = new ItemStack(Items.DIRT);

        helper.assertTrue(white.allowsItem(cobble, PadAction.IN) && white.allowsItem(dirt, PadAction.IN), "no filter: anything passes");

        ItemStack filter = ModItems.FILTER.toStack();
        FilterItem.setContents(filter, FilterContents.EMPTY.add(FilterContents.Entry.ofItem(cobble)));
        pad.filterHandler().setStackInSlot(0, filter);
        helper.assertTrue(white.allowsItem(cobble, PadAction.IN), "a filter in white's slot passes what it lists");
        helper.assertTrue(!white.allowsItem(dirt, PadAction.IN), "and stops the rest");
        helper.assertTrue(pad.link(1, TransferKind.ITEM).allowsItem(dirt, PadAction.IN),
                "while the next channel, with no filter of its own, still passes anything");
        helper.assertTrue(!pad.filterHandler().isItemValid(0, cobble), "and the slot takes nothing but a Filter");

        helper.succeed();
    }

    /** A pad is set up before it is on anything; its cards come along onto the network, and leave with it. */
    @GameTest(template = PLATFORM)
    public static void aPadCanBeSetUpBeforeItJoinsAndBringsItsKinds(GameTestHelper helper) {
        barrel(helper, SOURCE);
        barrel(helper, NEAR);
        ServerPlayer player = testPlayer(helper);
        PadFace first = face(helper, SOURCE_PAD);
        PadFace second = face(helper, NEAR_PAD);

        LogicPadMenu menu = new LogicPadMenu(1, player.getInventory(), padBlock(helper, SOURCE_PAD), Direction.NORTH);
        menu.clickMenuButton(player, LogicPadMenu.BUTTON_EXTRACT);
        helper.assertTrue(!first.isLinked(), "no network yet");
        helper.assertTrue(menu.channelCarries(0, TransferKind.ITEM), "but its window shows items on white");
        helper.assertTrue(menu.clickMenuButton(player, LogicPadMenu.spreadPress(PadAction.OUT, false)),
                "the spread is the pad's own, so its button answers before the pad is on anything");
        Distribution picked = first.link(0, TransferKind.ITEM).distribution(PadAction.OUT);
        helper.assertValueEqual(picked, Distribution.NEAREST_FIRST.next(), "and the pad keeps what it was set to");

        second.link(0, TransferKind.FLUID).setRole(true, false);
        LinkNetworkManager manager = manager(helper);
        UUID network = manager.join(first, null);
        helper.assertValueEqual(first.link(0, TransferKind.ITEM).distribution(PadAction.OUT), picked,
                "the spread it was given before it joined is still its own on the network");
        helper.assertValueEqual(manager.channelKinds(network, 0), ChannelSettings.bit(TransferKind.ITEM),
                "the first pad's kinds are the network's");
        manager.join(second, network);
        helper.assertValueEqual(manager.channelKinds(network, 0), ChannelSettings.bit(TransferKind.ITEM) | ChannelSettings.bit(TransferKind.FLUID),
                "a later pad's kinds stand beside them");

        manager.leave(first);
        helper.assertValueEqual(manager.channelKinds(network, 0), ChannelSettings.bit(TransferKind.FLUID), "a pad that leaves takes its own along");
        helper.assertTrue(first.link(0, TransferKind.ITEM).extractEnabled(), "and stays set up as it was");

        helper.succeed();
    }

    /**
     * One channel carries items and energy at once, and a sender on it moves both on its one clock:
     * the items go to the pad on the barrel, the FE to the pad on the bank, each ignoring what it
     * has no capability for. Items, fluid and energy can all share a channel.
     */
    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void oneChannelCarriesItemsAndEnergyAtOnce(GameTestHelper helper) {
        helper.startSequence()
                .thenExecute(() -> {
                    helper.setBlock(SOURCE, ModBlocks.RESONANCE_CRUSHER.get());
                    MachineBlockEntity source = machine(helper, SOURCE);
                    openEnergy(source);
                    for (RelativeSide side : RelativeSide.values()) {
                        source.sideConfig().set(TransferKind.ITEM, side, IoMode.BOTH);
                    }
                    source.invalidateCapabilitiesOnSideChange();
                    source.energyStorage().setEnergy(source.energyStorage().capacity());
                    if (source instanceof ResonanceCrusherBlockEntity crusher) {
                        crusher.outputHandler().insertItem(0, new ItemStack(Items.COBBLESTONE, LOT), false);
                    }
                    barrel(helper, NEAR);
                    helper.setBlock(FAR, ModBlocks.SURGE_BANK.get());
                    openEnergy(machine(helper, FAR));

                    pad(helper, SOURCE_PAD, Direction.NORTH);
                    pad(helper, NEAR_PAD, Direction.NORTH);
                    pad(helper, FAR_PAD, Direction.NORTH);
                    linkAll(helper, SOURCE_PAD, NEAR_PAD, FAR_PAD);
                    face(helper, SOURCE_PAD).link(ITEMS, TransferKind.ITEM).setRole(false, true);
                    face(helper, SOURCE_PAD).link(ITEMS, TransferKind.ITEM).setRedstoneMode(PadAction.OUT, RedstoneMode.ALWAYS);
                    face(helper, NEAR_PAD).link(ITEMS, TransferKind.ITEM).setRole(true, false);
                    face(helper, FAR_PAD).link(ITEMS, TransferKind.ITEM).setRole(true, false);
                    // Roles are per kind: the bank end says so for energy, in its own words.
                    face(helper, SOURCE_PAD).link(ITEMS, TransferKind.ENERGY).setRole(false, true);
                    face(helper, SOURCE_PAD).link(ITEMS, TransferKind.ENERGY).setRedstoneMode(PadAction.OUT, RedstoneMode.ALWAYS);
                    face(helper, FAR_PAD).link(ITEMS, TransferKind.ENERGY).setRole(true, false);
                    helper.assertValueEqual(manager(helper).channelKinds(face(helper, SOURCE_PAD).networkId(), ITEMS),
                            ChannelSettings.bit(TransferKind.ITEM) | ChannelSettings.bit(TransferKind.ENERGY),
                            "white carries both");
                })
                .thenIdle(80)
                .thenExecute(() -> {
                    helper.assertValueEqual(count(helper, NEAR, Items.COBBLESTONE), LOT,
                            "the items reached the barrel");
                    helper.assertTrue(machine(helper, FAR).energyStorage().stored() > 0,
                            "and the FE reached the bank, on the same channel");
                })
                .thenSucceed();
    }

    /** A linked pad or injector hands the tool straight to its own window; the picker is for the unlinked. */
    @GameTest(template = PLATFORM)
    public static void theToolOpensTheWindowOfABlockThatIsAlreadyLinked(GameTestHelper helper) {
        barrel(helper, SOURCE);
        helper.setBlock(INJECTOR, ModBlocks.ENERGY_INJECTOR.get());
        ServerPlayer player = testPlayer(helper);
        player.setItemInHand(InteractionHand.MAIN_HAND, ModItems.LINKING_TOOL.toStack());

        rightClick(helper, player, SOURCE_PAD, false);
        picker(helper, player).create(player, "Tool test");
        rightClick(helper, player, SOURCE_PAD, false);
        padWindow(helper, player);
        player.closeContainer();

        rightClick(helper, player, INJECTOR, false);
        pick(helper, player, "Tool test");
        helper.assertTrue(injector(helper).isLinked(), "the injector took the network from the picker");
        rightClick(helper, player, INJECTOR, false);
        helper.assertTrue(player.containerMenu instanceof EnergyInjectorMenu,
                "and the tool now opens its window rather than the picker, but "
                        + player.containerMenu.getClass().getSimpleName());
        player.containerMenu.clickMenuButton(player, EnergyInjectorMenu.BUTTON_NETWORK_LEAVE);
        helper.assertTrue(!injector(helper).isLinked(), "whose network line takes it off again");

        helper.succeed();
    }

    /** A network has a colour of its own, and the picker paints it any dye. */
    @GameTest(template = PLATFORM)
    public static void aNetworkHasAColourThePlayerCanChange(GameTestHelper helper) {
        barrel(helper, SOURCE);
        helper.setBlock(INJECTOR, ModBlocks.ENERGY_INJECTOR.get());
        ServerPlayer player = testPlayer(helper);
        LinkNetworkManager manager = manager(helper);
        PadFace pad = face(helper, SOURCE_PAD);
        UUID network = manager.join(pad, null);
        manager.joinInjector(injector(helper), network);

        helper.assertValueEqual(manager.colour(network), LinkNetworkManager.defaultColour(network),
                "a fresh network is coloured from its id, so it is told apart before anyone picks");
        helper.assertValueEqual(pad.networkColour(), manager.colour(network), "and the pad carries a copy");

        new LogicPadMenu(1, player.getInventory(), padBlock(helper, SOURCE_PAD), Direction.NORTH)
                .clickMenuButton(player, LogicPadMenu.BUTTON_NETWORK_PICK);
        NetworkPickerMenu picker = picker(helper, player);
        picker.clickMenuButton(player, NetworkPickerMenu.BUTTON_COLOUR_BASE + DyeColor.LIME.getId());
        int lime = NetworkPickerMenu.dyeColour(DyeColor.LIME.getId());
        helper.assertValueEqual(manager.colour(network), lime, "a colour cell paints the network");
        helper.assertValueEqual(pad.networkColour(), lime, "the pad hears about it");
        helper.assertValueEqual(injector(helper).networkColour(), lime, "so does the injector");
        helper.assertTrue(player.containerMenu == picker, "and the picker stays open for another go");

        helper.succeed();
    }

    /** Delay is the other half of the rate: Amount every Delay ticks, and never more often. */
    @GameTest(template = PLATFORM, timeoutTicks = 300)
    public static void aDelayPacesASender(GameTestHelper helper) {
        helper.startSequence()
                .thenExecute(() -> {
                    barrel(helper, SOURCE).setItem(0, new ItemStack(Items.COBBLESTONE, 64));
                    barrel(helper, NEAR);
                    linkAll(helper, SOURCE_PAD, NEAR_PAD);
                    PadChannel sender = items(helper, SOURCE_PAD);
                    sender.setRole(false, true);
                    sender.setRedstoneMode(PadAction.OUT, RedstoneMode.ALWAYS);
                    sender.nudgeAmount(4 - sender.amount());
                    sender.nudgeDelay(40 - sender.delayTicks());
                    items(helper, NEAR_PAD).setRole(true, false);
                    helper.assertValueEqual(sender.amount(), 4, "four a send");
                    helper.assertValueEqual(sender.delayTicks(), 40, "every forty ticks");
                })
                .thenIdle(45)
                .thenExecute(() -> {
                    int moved = count(helper, NEAR, Items.COBBLESTONE);
                    helper.assertTrue(moved > 0 && moved <= 8,
                            "forty-five ticks hold at most two sends of four, but " + moved + " moved");
                })
                .thenIdle(40)
                .thenExecute(() -> {
                    int moved = count(helper, NEAR, Items.COBBLESTONE);
                    helper.assertTrue(moved >= 8 && moved <= 12,
                            "forty more ticks are one more send, so eight to twelve, but " + moved + " moved");
                })
                .thenSucceed();
    }

    /**
     * How often a pad of a tier can send at the most: netherite every tick, diamond every 5, gold
     * every 10, iron every 15 and a pad without a tier every 20. Every tier and kind: set to one
     * tick a pad waits that long, a send there carries the rate over that wait and never more, so
     * what it moves a tick is the tier's at any of them; the wait a pad starts with is the config's
     * and none its window can not set, and its send the rate over it; and a tier's items a tick are
     * a whole number, on the upgrade's tooltip too.
     * Then two pads set to one tick are watched: netherite's barrel gains on eight ticks of ten,
     * diamond's on three at the most.
     *
     * <p>Seen red on 2026-12-16 with the delay list as the floor, and on 2026-12-31 before the tiers had a shortest wait.
     */
    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void aPadSendsNoOftenerThanItsTierAndMovesItsRateAllTheSame(GameTestHelper helper) {
        Map<MachineTier, Integer> shortest = Map.of(MachineTier.NONE, 20, MachineTier.IRON, 15, MachineTier.GOLD, 10,
                MachineTier.DIAMOND, 5, MachineTier.NETHERITE, 1, MachineTier.ULTIMATE, 1);
        barrel(helper, SOURCE).setItem(0, new ItemStack(Items.COBBLESTONE, 64));
        barrel(helper, NEAR);
        linkAll(helper, SOURCE_PAD, NEAR_PAD);
        PadFace pad = face(helper, SOURCE_PAD);
        List<String> wrong = new ArrayList<>();
        Map<MachineTier, ItemStack> upgrades = new EnumMap<>(MachineTier.class);
        upgrades.put(MachineTier.NONE, ItemStack.EMPTY);
        for (Item item : BuiltInRegistries.ITEM) {
            if (item instanceof TierUpgradeItem) {
                upgrades.put(TierUpgradeItem.tierOf(new ItemStack(item)), new ItemStack(item));
            }
        }
        for (MachineTier tier : MachineTier.values()) {
            if (!upgrades.containsKey(tier)) {
                wrong.add(tier + " has no upgrade item");
                continue;
            }
            pad.upgradeHandler().setStackInSlot(PadFace.SLOT_TIER, upgrades.get(tier).copy());
            for (TransferKind kind : List.of(TransferKind.ITEM, TransferKind.FLUID, TransferKind.ENERGY, TransferKind.CHEMICAL)) {
                PadChannel link = pad.link(ITEMS, kind);
                long rate = tier.linkRate(kind);
                long every = kind == TransferKind.ITEM ? 20 : 1;
                int unit = PadChannel.unitFor(kind);
                int floor = shortest.get(tier);
                long lot = Math.clamp(rate * floor / every, unit, PadChannel.ceilingFor(kind));
                String what = tier + " " + kind;
                if (!link.delayIsAuto() || link.delayTicks() != tier.linkDelayTicks(kind)) {
                    wrong.add(what + ": an untouched pad waits " + link.delayTicks() + " ticks for the config's "
                            + tier.linkDelayTicks(kind));
                }
                if (link.amount() != tier.linkAmount(kind)) {
                    wrong.add(what + ": an untouched pad sends " + link.amount() + " for the rate over its wait, "
                            + tier.linkAmount(kind));
                }
                link.setDelay(1);
                if (link.delayTicks() != floor) {
                    wrong.add(what + ": set to 1 tick it waits " + link.delayTicks() + ", and " + floor
                            + " is the tier's shortest");
                }
                if (link.amount() != lot) {
                    wrong.add(what + ": at its shortest wait a send carries " + link.amount() + " for " + lot);
                }
                link.setDelay(tier.linkDelayTicks(kind));
                if (!link.delayIsAuto()) {
                    wrong.add(what + ": set back to the wait it started with, the delay is not the tier's own again");
                }
            }
            if (tier != MachineTier.NONE) {
                String items = PadWindowText.rate(tier.linkRate(TransferKind.ITEM) / 20.0);
                if (items.contains(".")) {
                    wrong.add(tier + ": the upgrade's tooltip says " + items + " items a tick, and a pad moves whole items");
                }
            }
        }
        pad.upgradeHandler().setStackInSlot(PadFace.SLOT_TIER, upgrades.get(MachineTier.NETHERITE).copy());
        PadChannel sender = items(helper, SOURCE_PAD);
        sender.setRole(false, true);
        sender.setRedstoneMode(PadAction.OUT, RedstoneMode.ALWAYS);
        sender.setDelay(1);
        sender.setAmount(2);
        items(helper, NEAR_PAD).setRole(true, false);
        Set<Integer> seen = new HashSet<>();
        Set<Integer> slower = new HashSet<>();
        long from = helper.getTick();
        helper.onEachTick(() -> {
            long now = helper.getTick() - from;
            if (now <= 10) {
                seen.add(count(helper, NEAR, Items.COBBLESTONE));
            } else if (now > 12 && now <= 22) {
                slower.add(count(helper, NEAR, Items.COBBLESTONE));
            }
        });
        helper.runAfterDelay(11, () -> pad.upgradeHandler().setStackInSlot(PadFace.SLOT_TIER, upgrades.get(MachineTier.DIAMOND).copy()));
        helper.runAfterDelay(24, () -> {
            if (seen.size() < 8) {
                wrong.add("a netherite pad set to 1 tick: its barrel held " + seen.size()
                        + " different counts over ten ticks, and a send a tick makes eight at least " + new TreeSet<>(seen));
            }
            if (slower.size() < 2 || slower.size() > 3) {
                wrong.add("the same pad with a Diamond Tier Upgrade: its barrel held " + slower.size()
                        + " different counts over ten ticks, and a send every five makes two or three " + new TreeSet<>(slower));
            }
            if (!wrong.isEmpty()) {
                helper.fail(wrong.size() + " wrong of a pad's shortest wait: " + String.join("; ", wrong));
            }
            helper.succeed();
        });
    }

    /** Amount caps what one pad moves in a send, so a pad can trickle where the network would pour. */
    @GameTest(template = PLATFORM, timeoutTicks = 300)
    public static void anAmountCapsWhatOnePassMoves(GameTestHelper helper) {
        helper.startSequence()
                .thenExecute(() -> {
                    barrel(helper, SOURCE).setItem(0, new ItemStack(Items.COBBLESTONE, 64));
                    barrel(helper, NEAR);
                    linkAll(helper, SOURCE_PAD, NEAR_PAD);
                    PadChannel sender = items(helper, SOURCE_PAD);
                    sender.setRole(false, true);
                    sender.setRedstoneMode(PadAction.OUT, RedstoneMode.ALWAYS);
                    sender.nudgeAmount(4 - sender.amount());
                    items(helper, NEAR_PAD).setRole(true, false);
                })
                .thenIdle(40)
                .thenExecute(() -> {
                    int moved = count(helper, NEAR, Items.COBBLESTONE);
                    helper.assertTrue(moved > 0 && moved < 64 && moved % 4 == 0,
                            "four a send: after forty ticks some have moved, in fours, and not all, but " + moved);
                })
                .thenSucceed();
    }

    /**
     * A tier in the pad raises what one send carries and lowers how few ticks may pass between
     * sends, and at its fastest a pad of every tier moves exactly its tier's rate of every kind:
     * items a second, millibuckets and FE a tick.
     */
    @GameTest(template = PLATFORM)
    public static void aTierRaisesAPadsAmountAndLowersItsDelay(GameTestHelper helper) {
        barrel(helper, SOURCE);
        PadFace pad = face(helper, SOURCE_PAD);
        int base = pad.amountCeiling(TransferKind.ITEM);
        int floor = pad.delayFloor(TransferKind.ITEM);
        for (MachineTier tier : MachineTier.values()) {
            for (TransferKind kind : List.of(TransferKind.ITEM, TransferKind.FLUID, TransferKind.ENERGY)) {
                long perTick = tier.linkAmount(kind) * (kind == TransferKind.ITEM ? 20L : 1L);
                helper.assertValueEqual(perTick, (long) tier.linkRate(kind) * tier.linkDelayTicks(kind),
                        tier + " " + kind + ": one send at the shortest wait is the rate, nothing lost to rounding");
                helper.assertTrue(tier.linkAmount(kind) <= PadChannel.ceilingFor(kind),
                        tier + " " + kind + ": the window can show and set the whole send");
            }
        }

        // Installed with the gesture the other upgrades use: a crouch and a click on the pad.
        ServerPlayer player = testPlayer(helper);
        player.setItemInHand(InteractionHand.MAIN_HAND, ModItems.NETHERITE_TIER_UPGRADE.toStack());
        rightClick(helper, player, SOURCE_PAD, true);

        helper.assertValueEqual(pad.tier(), MachineTier.NETHERITE, "the click puts the tier in the pad");
        helper.assertTrue(player.getMainHandItem().isEmpty(), "and the item is spent");
        helper.assertValueEqual(pad.amountCeiling(TransferKind.ITEM), (int) MachineTier.NETHERITE.linkAmount(TransferKind.ITEM),
                "the amount ceiling is the tier's");
        helper.assertTrue(pad.amountCeiling(TransferKind.ITEM) > base, "which is more than an untiered pad's " + base);
        helper.assertValueEqual(pad.delayStart(TransferKind.ITEM), MachineTier.NETHERITE.linkDelayTicks(TransferKind.ITEM),
                "the wait it starts with is the tier's");
        helper.assertValueEqual(pad.delayFloor(TransferKind.ITEM), MachineTier.NETHERITE.linkDelayFloor(TransferKind.ITEM),
                "and the shortest wait is the tier's");
        helper.assertTrue(pad.delayFloor(TransferKind.ITEM) < floor, "which is lower than an untiered pad's " + floor);
        PadChannel untouched = pad.link(ITEMS, TransferKind.ITEM);
        helper.assertTrue(untouched.amountIsAuto() && untouched.amount() == pad.amountCeiling(TransferKind.ITEM),
                "an untouched channel follows the new limit on its own");

        // One per pad, and only a tier fits the tier slot.
        helper.assertValueEqual(pad.upgradeHandler().insertItem(PadFace.SLOT_TIER, ModItems.IRON_TIER_UPGRADE.toStack(), true).getCount(), 1,
                "a second tier is refused");
        helper.assertTrue(!pad.upgradeHandler().isItemValid(PadFace.SLOT_TIER, ModItems.LINK_RANGE_UPGRADE.toStack()),
                "and a range upgrade is not a tier");
        helper.succeed();
    }

    /** Keep on a sending pad is a stock that never ships: twenty-four in, eight stay behind. */
    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void aSendingPadLeavesItsKeepBehind(GameTestHelper helper) {
        helper.startSequence()
                .thenExecute(() -> {
                    barrel(helper, SOURCE).setItem(0, new ItemStack(Items.COBBLESTONE, LOT + 8));
                    barrel(helper, NEAR);
                    linkAll(helper, SOURCE_PAD, NEAR_PAD);
                    items(helper, SOURCE_PAD).setRole(false, true);
                    items(helper, SOURCE_PAD).setRedstoneMode(PadAction.OUT, RedstoneMode.ALWAYS);
                    items(helper, SOURCE_PAD).nudgeKeep(PadAction.OUT, 8);
                    items(helper, NEAR_PAD).setRole(true, false);
                })
                .thenIdle(60)
                .thenExecute(() -> {
                    helper.assertValueEqual(count(helper, SOURCE, Items.COBBLESTONE), 8, "the stock stays");
                    helper.assertValueEqual(count(helper, NEAR, Items.COBBLESTONE), LOT, "and everything above it goes");
                })
                .thenSucceed();
    }

    /**
     * The mode that makes a catalyst loop work: a crafter that uses a rune without consuming it
     * needs exactly one rune, and a pad that kept shovelling would fill it with runes for ever.
     */
    @GameTest(template = EMPTY)
    public static void keepInTargetStopsAtTheNumberItWasGiven(GameTestHelper helper) {
        PadChannel link = detachedPad().link(ITEMS, TransferKind.ITEM);
        net.neoforged.neoforge.items.ItemStackHandler target = new net.neoforged.neoforge.items.ItemStackHandler(3);
        ItemStack rune = new ItemStack(Items.COBBLESTONE);

        helper.assertValueEqual(link.acceptableCount(rune, target), Integer.MAX_VALUE,
                "with keep-in-target off a pad is not counting anything");

        link.nudgeKeep(PadAction.IN, 1);
        helper.assertValueEqual(link.keep(PadAction.IN), 1, "one step is the catalyst case: one");
        helper.assertValueEqual(link.keep(PadAction.OUT), 0, "what Out leaves is a number of its own");
        helper.assertValueEqual(link.acceptableCount(rune, target), 1,
                "an empty target is one short of its one");

        target.setStackInSlot(0, rune.copy());
        helper.assertValueEqual(link.acceptableCount(rune, target), 0,
                "and once it has its one, no more are sent");

        // The other way round, with the number Out has for itself: a sending pad leaves that many behind.
        net.neoforged.neoforge.items.ItemStackHandler source = new net.neoforged.neoforge.items.ItemStackHandler(2);
        source.setStackInSlot(0, new ItemStack(Items.COBBLESTONE, 10));
        source.setStackInSlot(1, new ItemStack(Items.COBBLESTONE, 5));
        helper.assertValueEqual(link.surplusCount(rune, source), Integer.MAX_VALUE, "with no number of its own Out leaves nothing");
        link.nudgeKeep(PadAction.OUT, 8);
        helper.assertValueEqual(link.surplusCount(rune, source), 7,
                "a sender keeping eight may ship the seven above it, counted across the whole block");
        helper.assertValueEqual(link.acceptableCount(rune, source), 0, "and In still fills to its one");
        link.nudgeKeep(PadAction.OUT, Integer.MAX_VALUE);
        helper.assertValueEqual(link.keep(PadAction.OUT), PadChannel.MAX_KEEP,
                "and the number stops at its ceiling rather than wrapping");

        helper.succeed();
    }

    /** What a player may type into a number: sums, brackets and suffixes, or nothing at all. */
    @GameTest(template = EMPTY)
    public static void aTypedNumberIsWorkedOutBeforeItIsSet(GameTestHelper helper) {
        helper.assertValueEqual(AmountExpression.parse("400k", TransferKind.ENERGY).getAsLong(), 400_000L, "k is a thousand");
        helper.assertValueEqual(AmountExpression.parse("1.5M", TransferKind.ENERGY).getAsLong(), 1_500_000L, "M a million, whatever the case");
        helper.assertValueEqual(AmountExpression.parse("2G", TransferKind.ENERGY).getAsLong(), 2_000_000_000L, "G a billion FE");
        helper.assertValueEqual(AmountExpression.parse("2B", TransferKind.FLUID).getAsLong(), 2_000L, "B two buckets of fluid");
        helper.assertTrue(AmountExpression.parse("2B", TransferKind.ENERGY).isEmpty(),
                "and refused on energy, where it could be either");
        helper.assertTrue(AmountExpression.parse("2B", null).isEmpty(), "or on a plain count");
        helper.assertValueEqual(AmountExpression.parse("2M B", TransferKind.FLUID).getAsLong(), 2_000_000_000L, "2M B two million buckets");
        helper.assertValueEqual(AmountExpression.parse("10kB", TransferKind.FLUID).getAsLong(), 10_000_000L, "10kB ten thousand of them");
        helper.assertValueEqual(AmountExpression.parse("2MB", TransferKind.FLUID).getAsLong(), 2_000_000_000L, "2MB with the capital the same");
        helper.assertValueEqual(AmountExpression.parse("2mb", TransferKind.FLUID).getAsLong(), 2L, "2mb two millibuckets");
        helper.assertTrue(AmountExpression.parse("2M B", TransferKind.ITEM).isEmpty() && AmountExpression.parse("2k B", null).isEmpty(), "no buckets of items");
        helper.assertValueEqual(AmountExpression.parse("64*3", TransferKind.ITEM).getAsLong(), 192L, "a product");
        helper.assertValueEqual(AmountExpression.parse("(2k + 500) / 2", null).getAsLong(), 1_250L, "brackets, spaces and a quotient");
        helper.assertValueEqual(AmountExpression.parse("-3", null).getAsLong(), -3L, "a sign, for priority");
        helper.assertValueEqual(AmountExpression.parse("500 mB", TransferKind.FLUID).getAsLong(), 500L, "the unit is ignored");
        helper.assertValueEqual(AmountExpression.parse("20 FE", TransferKind.ENERGY).getAsLong(), 20L, "so is FE");
        helper.assertValueEqual(AmountExpression.parse("2s", null).getAsLong(), 40L, "seconds are ticks");
        helper.assertTrue(AmountExpression.parse("abc", null).isEmpty(), "words are not a number");
        helper.assertTrue(AmountExpression.parse("1/0", null).isEmpty(), "nor is dividing by zero");
        helper.assertTrue(AmountExpression.parse("(2", null).isEmpty(), "nor a bracket left open");
        helper.assertTrue(AmountExpression.parse("", null).isEmpty(), "nor nothing");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void theRoundRobinCursorWalksTheQueue(GameTestHelper helper) {
        PadChannel link = detachedPad().link(0, TransferKind.ITEM);

        // The turn is a count of sends; where a run of receivers starts for a turn, and that it
        // comes round, is the list's (Receivers.turned, PadPriorityTests).
        helper.assertValueEqual(link.takeTurn(PadAction.OUT), 0, "the first send starts at the front");
        helper.assertValueEqual(link.takeTurn(PadAction.OUT), 1, "the second one place along");
        helper.assertValueEqual(link.peekTurn(PadAction.OUT), 2, "a look says where the third will start");
        helper.assertValueEqual(link.peekTurn(PadAction.OUT), 2, "and moves nothing along");
        helper.assertValueEqual(link.takeTurn(PadAction.OUT), 2, "the third starts where the look said");

        helper.succeed();
    }

    // ------------------------------------------------------------------ a player without a client

    // ------------------------------------------------------------------ redstone over the network

    /** A redstone block behind one pad lights a lamp behind another, and nothing paid for it. */
    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void aSignalCrossesTheNetworkAndNoInjectorIsAsked(GameTestHelper helper) {
        helper.setBlock(SOURCE, Blocks.REDSTONE_BLOCK);
        pad(helper, SOURCE_PAD, Direction.NORTH);
        // A stone block behind the receiving pad, and a lamp on the far side of the stone: the pad
        // has to power the block it is on the way a lever would, or the lamp stays dark.
        helper.setBlock(FAR, Blocks.STONE);
        pad(helper, FAR_PAD, Direction.NORTH);
        BlockPos lamp = FAR.north();
        helper.setBlock(lamp, Blocks.REDSTONE_LAMP);
        LinkNetworkManager manager = manager(helper);
        UUID network = manager.join(face(helper, SOURCE_PAD), null);
        manager.join(face(helper, FAR_PAD), network);
        face(helper, SOURCE_PAD).link(ITEMS, TransferKind.REDSTONE).toggleExtract();
        face(helper, FAR_PAD).link(ITEMS, TransferKind.REDSTONE).toggleInsert();

        helper.startSequence()
                .thenExecuteAfter(5, () -> {
                    helper.assertValueEqual(face(helper, FAR_PAD).signalOut(), 15,
                            "the receiving pad carries the redstone block's fifteen");
                    helper.assertValueEqual(helper.getLevel().getDirectSignalTo(helper.absolutePos(FAR)), 15,
                            "and powers the stone it is on, strongly");
                    helper.assertBlockProperty(lamp, RedstoneLampBlock.LIT, true);
                    helper.assertTrue(!padBlock(helper, FAR_PAD).isPowered(),
                            "without reading its own signal back off the stone");
                    helper.assertValueEqual(manager.injectorCount(network), 0, "and no injector was needed");
                    helper.setBlock(SOURCE, Blocks.STONE);
                })
                .thenExecuteAfter(10, () -> {
                    helper.assertValueEqual(face(helper, FAR_PAD).signalOut(), 0, "stone behind the sender: the level drops");
                    helper.assertBlockProperty(lamp, RedstoneLampBlock.LIT, false);
                })
                .thenSucceed();
    }

    /**
     * What a lamp in the pad's place would see: a lever beside the sending pad's block, not on the
     * block behind it, is read; and a lamp beside the receiving pad's block lights, as one beside
     * a lever would. A lever next to the pad once read nothing.
     */
    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void aLeverBesideThePadIsReadAndALampBesideTheOtherLights(GameTestHelper helper) {
        helper.setBlock(SOURCE, Blocks.STONE);
        pad(helper, SOURCE_PAD, Direction.NORTH);
        BlockPos lever = SOURCE_PAD.south();
        helper.setBlock(lever.south(), Blocks.STONE);
        helper.setBlock(lever, Blocks.LEVER.defaultBlockState()
                .setValue(LeverBlock.FACE, AttachFace.WALL)
                .setValue(LeverBlock.FACING, Direction.NORTH));
        helper.setBlock(FAR, Blocks.STONE);
        pad(helper, FAR_PAD, Direction.NORTH);
        BlockPos lamp = FAR_PAD.south();
        helper.setBlock(lamp, Blocks.REDSTONE_LAMP);
        LinkNetworkManager manager = manager(helper);
        UUID network = manager.join(face(helper, SOURCE_PAD), null);
        manager.join(face(helper, FAR_PAD), network);
        face(helper, SOURCE_PAD).link(ITEMS, TransferKind.REDSTONE).toggleExtract();
        face(helper, FAR_PAD).link(ITEMS, TransferKind.REDSTONE).toggleInsert();

        helper.startSequence()
                .thenExecuteAfter(5, () -> {
                    helper.assertValueEqual(face(helper, FAR_PAD).signalOut(), 0, "the lever is off: nothing yet");
                    helper.pullLever(lever);
                })
                .thenExecuteAfter(5, () -> {
                    helper.assertValueEqual(face(helper, FAR_PAD).signalOut(), 15,
                            "a lever beside the sending pad's block is read, as a lamp there would read it");
                    helper.assertBlockProperty(lamp, RedstoneLampBlock.LIT, true);
                    helper.assertTrue(!padBlock(helper, FAR_PAD).isPowered(), "and the receiving block does not read its own output");
                    helper.pullLever(lever);
                })
                .thenExecuteAfter(10, () -> {
                    helper.assertValueEqual(face(helper, FAR_PAD).signalOut(), 0, "off again");
                    helper.assertBlockProperty(lamp, RedstoneLampBlock.LIT, false);
                })
                .thenSucceed();
    }

    /**
     * A pad hears the redstone that reaches its OWN block and no other, not what reaches the block
     * it faces (from 2026-12-16 to 2026-12-18 a pad also heard a signal into the block it is on).
     * A pad a player places on every face of a block in turn, and a redstone block at
     * each of the five free sides of the pad's own block and at each of the five free sides of
     * the block the pad is on: the pad is powered while one stands beside its own block and not
     * after, and never by one beside the block it is on. Then each of the three actions set to
     * need a signal moves nothing without the redstone block and moves with it, and stops again
     * when it goes; and Out moves nothing with the redstone block beside the block the pad is on.
     */
    @GameTest(template = PLATFORM, timeoutTicks = 600)
    public static void aPadHearsRedstoneAtItsOwnBlockAndNotAtTheBlockItIsOn(GameTestHelper helper) {
        ServerPlayer player = testPlayer(helper);
        BlockPos host = new BlockPos(2, 3, 2);
        helper.setBlock(host, Blocks.STONE);
        List<String> deaf = new ArrayList<>();
        int places = 0;
        for (Direction face : Direction.values()) {
            BlockPos padPos = host.relative(face);
            placePad(helper, player, host, face);
            helper.assertTrue(helper.getBlockState(padPos).is(ModBlocks.LOGIC_PAD.get()),
                    "the rig: a pad placed on the " + face + " face of the block");
            LogicPadBlockEntity padBlock = padBlock(helper, padPos);
            for (boolean behind : new boolean[] {false, true}) {
                String where = behind ? " of the block it is on" : " of its own block";
                for (Direction side : Direction.values()) {
                    BlockPos beside = (behind ? host : padPos).relative(side);
                    if (beside.equals(host) || beside.equals(padPos)) {
                        continue;
                    }
                    places++;
                    BlockState was = helper.getBlockState(beside);
                    helper.setBlock(beside, Blocks.REDSTONE_BLOCK);
                    if (behind && padBlock.isPowered()) {
                        deaf.add("pad on the " + face + " face, redstone block " + side + where
                                + ": heard, and it stands beside no side of the pad's own block");
                    } else if (!behind && !padBlock.isPowered()) {
                        deaf.add("pad on the " + face + " face, redstone block " + side + where + ": not heard");
                    }
                    helper.setBlock(beside, was);
                    if (padBlock.isPowered()) {
                        deaf.add("pad on the " + face + " face, redstone block " + side + where + ": still heard when it is gone");
                    }
                }
            }
            helper.setBlock(padPos, Blocks.AIR);
        }
        helper.setBlock(host, Blocks.AIR);
        helper.assertValueEqual(places, 60, "the rig: six faces, five free sides of the pad's block and five of the block it is on");
        helper.assertTrue(deaf.isEmpty(), deaf.size() + " wrong at the " + places
                + " places a redstone block stands beside a pad or the block it is on: " + String.join("; ", deaf));

        Container source = barrel(helper, SOURCE);
        for (int slot = 0; slot < 8; slot++) {
            source.setItem(slot, new ItemStack(Items.COBBLESTONE, 64));
        }
        barrel(helper, NEAR);
        linkAll(helper, SOURCE_PAD, NEAR_PAD);
        PadChannel out = items(helper, SOURCE_PAD);
        PadChannel in = items(helper, NEAR_PAD);
        out.setRole(false, true);
        out.setRedstoneMode(PadAction.OUT, RedstoneMode.ALWAYS);
        in.setRole(true, false);
        out.setRedstoneMode(PadAction.OUT, RedstoneMode.WITH_SIGNAL);
        // Above each pad's block and beside nothing else of the rig: the two pad blocks stand side by side.
        BlockPos besideSender = SOURCE_PAD.above();
        BlockPos besideReceiver = NEAR_PAD.above();
        // Above the barrel the sending pad is on: beside that barrel and beside no pad.
        BlockPos besideSendersBlock = SOURCE.above();
        int[] seen = new int[1];
        IItemHandler[] door = new IItemHandler[1];

        helper.startSequence()
                .thenIdle(40)
                .thenExecute(() -> {
                    helper.assertValueEqual(count(helper, NEAR, Items.COBBLESTONE), 0,
                            "Out needs a signal and there is none: nothing sent");
                    helper.setBlock(besideSender, Blocks.REDSTONE_BLOCK);
                })
                .thenWaitUntil(() -> helper.assertTrue(count(helper, NEAR, Items.COBBLESTONE) > 0,
                        "Out needs a signal and a redstone block stands beside the pad's block: it sends"))
                .thenExecute(() -> helper.setBlock(besideSender, Blocks.AIR))
                .thenIdle(2)
                .thenExecute(() -> seen[0] = count(helper, NEAR, Items.COBBLESTONE))
                .thenIdle(40)
                .thenExecute(() -> {
                    helper.assertTrue(count(helper, SOURCE, Items.COBBLESTONE) > 0, "the rig: the sender still holds cobblestone");
                    helper.assertValueEqual(count(helper, NEAR, Items.COBBLESTONE), seen[0],
                            "the redstone block is gone: Out stops");
                    helper.setBlock(besideSendersBlock, Blocks.REDSTONE_BLOCK);
                })
                .thenIdle(40)
                .thenExecute(() -> {
                    helper.assertTrue(count(helper, SOURCE, Items.COBBLESTONE) > 0, "the rig: the sender still holds cobblestone");
                    helper.assertValueEqual(count(helper, NEAR, Items.COBBLESTONE), seen[0],
                            "cobblestone at the other end while Out needs a signal and the redstone block stands"
                                    + " beside the block the pad is on, not beside the pad");
                    helper.setBlock(besideSendersBlock, Blocks.AIR);
                    out.setRedstoneMode(PadAction.OUT, RedstoneMode.ALWAYS);
                    in.setRedstoneMode(PadAction.IN, RedstoneMode.WITH_SIGNAL);
                })
                .thenIdle(40)
                .thenExecute(() -> {
                    helper.assertValueEqual(count(helper, NEAR, Items.COBBLESTONE), seen[0],
                            "In needs a signal and there is none: nothing taken");
                    helper.setBlock(besideReceiver, Blocks.REDSTONE_BLOCK);
                })
                .thenWaitUntil(() -> helper.assertTrue(count(helper, NEAR, Items.COBBLESTONE) > seen[0],
                        "In needs a signal and a redstone block stands beside the pad's block: it takes"))
                .thenExecute(() -> helper.setBlock(besideReceiver, Blocks.AIR))
                .thenIdle(2)
                .thenExecute(() -> seen[0] = count(helper, NEAR, Items.COBBLESTONE))
                .thenIdle(40)
                .thenExecute(() -> {
                    helper.assertTrue(count(helper, SOURCE, Items.COBBLESTONE) > 0, "the rig: the sender still holds cobblestone");
                    helper.assertValueEqual(count(helper, NEAR, Items.COBBLESTONE), seen[0],
                            "the redstone block is gone: In stops");
                    in.setRedstoneMode(PadAction.IN, RedstoneMode.ALWAYS);
                    out.setRole(false, false);
                    out.setPush(true);
                    out.setRedstoneMode(PadAction.PUSH, RedstoneMode.WITH_SIGNAL);
                    door[0] = helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK,
                            helper.absolutePos(SOURCE_PAD), Direction.NORTH);
                    helper.assertTrue(door[0] != null, "the rig: the pad's own face answers");
                    helper.assertValueEqual(door[0].insertItem(0, new ItemStack(Items.DIRT, 16), false).getCount(), 16,
                            "Push needs a signal and there is none: the lot is handed back");
                    helper.setBlock(besideSender, Blocks.REDSTONE_BLOCK);
                    helper.assertValueEqual(door[0].insertItem(0, new ItemStack(Items.DIRT, 16), false).getCount(), 0,
                            "Push needs a signal and a redstone block stands beside the pad's block: the lot is taken");
                    helper.assertValueEqual(count(helper, NEAR, Items.DIRT), 16, "and is at the other end");
                    helper.setBlock(besideSender, Blocks.AIR);
                    helper.assertValueEqual(door[0].insertItem(0, new ItemStack(Items.DIRT, 16), false).getCount(), 16,
                            "the redstone block is gone: Push hands the lot back again");
                })
                .thenSucceed();
    }

    /**
     * Pads with no label keep to themselves: a change by hand on one reaches no other pad, a pad
     * joining with no label is set up by nobody, and the network never stores anything under
     * "no label". Labelled pads on the same network replicate among themselves and nowhere else.
     */
    @GameTest(template = PLATFORM)
    public static void padsWithoutALabelKeepToThemselves(GameTestHelper helper) {
        barrel(helper, SOURCE);
        barrel(helper, NEAR);
        barrel(helper, FAR);
        linkAll(helper, SOURCE_PAD, NEAR_PAD);
        LinkNetworkManager manager = manager(helper);
        UUID network = face(helper, SOURCE_PAD).networkId();
        ServerPlayer player = testPlayer(helper);

        // One labelled pad on the network, so a label exists to be wrongly shared.
        rightClick(helper, player, SOURCE_PAD, false);
        LogicPadMenu labelled = padWindow(helper, player);
        labelled.clickMenuButton(player, LogicPadMenu.BUTTON_EXTRACT);
        labelled.setLabel("feed", true);

        // An unlabelled pad is set up by hand: nothing else moves.
        rightClick(helper, player, NEAR_PAD, false);
        LogicPadMenu plain = padWindow(helper, player);
        plain.clickMenuButton(player, LogicPadMenu.BUTTON_INSERT);
        plain.setNumber(LogicPadMenu.FIELD_KEEP_IN, 5);
        helper.assertValueEqual(face(helper, NEAR_PAD).label(), "", "the pad set up by hand has no label");
        helper.assertTrue(!items(helper, NEAR_PAD).extractEnabled(), "and did not take the labelled pad's settings");
        helper.assertTrue(!items(helper, SOURCE_PAD).insertEnabled() && items(helper, SOURCE_PAD).keep(PadAction.IN) == 0,
                "the labelled pad did not take the unlabelled one's");
        helper.assertTrue(manager.labels(network).equals(List.of("feed")), "and nothing is stored under no label");

        // Enter on an empty label box, and a second unlabelled pad joining: still nothing moves.
        plain.setLabel("", true);
        plain.setLabel("", false);
        manager.join(face(helper, FAR_PAD), network);
        helper.assertTrue(items(helper, FAR_PAD).isBlank(), "a pad joining with no label is set up by nobody");
        helper.assertTrue(items(helper, NEAR_PAD).insertEnabled() && items(helper, NEAR_PAD).keep(PadAction.IN) == 5,
                "and the unlabelled pad still has exactly what was set on it");
        helper.assertTrue(manager.labels(network).equals(List.of("feed")), "and the network still knows one label");

        helper.succeed();
    }

    /**
     * The tick the lever moves, the far pad's level moves: the neighbour change wakes the network,
     * the pass runs at the end of that same tick, and dust beside the receiving pad's block reads
     * the new level on the tick after, both on and off. A lamp still takes its own four ticks to go
     * dark, as one wired straight to a lever does; that delay is the lamp's, not the network's.
     */
    @GameTest(template = PLATFORM)
    public static void aSignalChangesOnTheTickItIsMade(GameTestHelper helper) {
        helper.setBlock(SOURCE, Blocks.STONE);
        pad(helper, SOURCE_PAD, Direction.NORTH);
        BlockPos lever = SOURCE_PAD.south();
        helper.setBlock(lever.south(), Blocks.STONE);
        helper.setBlock(lever, Blocks.LEVER.defaultBlockState()
                .setValue(LeverBlock.FACE, AttachFace.WALL)
                .setValue(LeverBlock.FACING, Direction.NORTH));
        helper.setBlock(FAR, Blocks.STONE);
        pad(helper, FAR_PAD, Direction.NORTH);
        BlockPos dust = FAR_PAD.west();
        // The set-block layer is the floor itself: the dust needs something under it, and the floor
        // block between the dust and the sender's block must not conduct, or the dust powers it and
        // it powers the sender, which is vanilla redstone latching the rig, not the network.
        helper.setBlock(dust.below(), Blocks.STONE);
        helper.setBlock(dust.west(), Blocks.GLASS);
        helper.setBlock(dust, Blocks.REDSTONE_WIRE);
        LinkNetworkManager manager = manager(helper);
        UUID network = manager.join(face(helper, SOURCE_PAD), null);
        manager.join(face(helper, FAR_PAD), network);
        face(helper, SOURCE_PAD).link(ITEMS, TransferKind.REDSTONE).toggleExtract();
        face(helper, FAR_PAD).link(ITEMS, TransferKind.REDSTONE).toggleInsert();

        helper.startSequence()
                .thenExecuteAfter(5, () -> helper.pullLever(lever))
                .thenExecuteAfter(1, () -> {
                    helper.assertValueEqual(face(helper, FAR_PAD).signalOut(), 15, "the level is across on the tick after the lever");
                    helper.assertBlockProperty(dust, RedStoneWireBlock.POWER, 15);
                    helper.pullLever(lever);
                })
                .thenExecuteAfter(1, () -> {
                    helper.assertValueEqual(face(helper, FAR_PAD).signalOut(), 0, "and gone on the tick after it goes");
                    helper.assertBlockProperty(dust, RedStoneWireBlock.POWER, 0);
                })
                .thenSucceed();
    }

    /**
     * A tight rig: the sending pad's block touches the lamp the receiving pad lights. The lamp,
     * strongly powered by the receiver, must not be what the sender reads, or a button's pulse
     * would hold the channel high forever. Pads never see pads.
     */
    @GameTest(template = PLATFORM)
    public static void aButtonPulseNextToTheLitLampDoesNotLatchTheChannel(GameTestHelper helper) {
        helper.setBlock(SOURCE, Blocks.STONE);
        pad(helper, SOURCE_PAD, Direction.NORTH);
        BlockPos button = SOURCE.west();
        helper.setBlock(button, Blocks.STONE_BUTTON.defaultBlockState()
                .setValue(ButtonBlock.FACE, AttachFace.WALL)
                .setValue(ButtonBlock.FACING, Direction.WEST));
        BlockPos lamp = SOURCE_PAD.south();
        helper.setBlock(lamp, Blocks.REDSTONE_LAMP);
        BlockPos receiver = lamp.south();
        pad(helper, receiver, Direction.NORTH);
        LinkNetworkManager manager = manager(helper);
        UUID network = manager.join(face(helper, SOURCE_PAD), null);
        manager.join(face(helper, receiver), network);
        face(helper, SOURCE_PAD).link(ITEMS, TransferKind.REDSTONE).toggleExtract();
        face(helper, receiver).link(ITEMS, TransferKind.REDSTONE).toggleInsert();

        helper.startSequence()
                .thenExecuteAfter(5, () -> {
                    helper.assertBlockProperty(lamp, RedstoneLampBlock.LIT, false);
                    helper.pressButton(button);
                })
                .thenExecuteAfter(5, () -> helper.assertBlockProperty(lamp, RedstoneLampBlock.LIT, true))
                .thenWaitUntil(() -> {
                    helper.assertBlockProperty(lamp, RedstoneLampBlock.LIT, false);
                    helper.assertValueEqual(face(helper, receiver).signalOut(), 0, "the pulse is over and the channel is down with it");
                })
                .thenSucceed();
    }

    /** The comparator and stock sources read the barrel behind the pad, the stock one against Full. */
    @GameTest(template = PLATFORM)
    public static void theComparatorAndStockSourcesReadTheBarrelBehindThePad(GameTestHelper helper) {
        Container barrel = barrel(helper, SOURCE);
        helper.setBlock(FAR, Blocks.STONE);
        pad(helper, FAR_PAD, Direction.NORTH);
        LinkNetworkManager manager = manager(helper);
        UUID network = manager.join(face(helper, SOURCE_PAD), null);
        manager.join(face(helper, FAR_PAD), network);
        PadChannel sender = face(helper, SOURCE_PAD).link(ITEMS, TransferKind.REDSTONE);
        PadFace receiver = face(helper, FAR_PAD);
        receiver.link(ITEMS, TransferKind.REDSTONE).toggleInsert();
        sender.toggleExtract();
        sender.setSignalSource(SignalSource.STOCK);
        sender.setKeep(64);
        long time = helper.getLevel().getGameTime();

        manager.passNow(network, time);
        helper.assertValueEqual(receiver.signalOut(), 0, "an empty barrel is level zero");
        barrel.setItem(0, new ItemStack(Items.COBBLESTONE, 32));
        manager.passNow(network, ++time);
        helper.assertValueEqual(receiver.signalOut(), 8, "thirty-two of sixty-four is eight, a comparator's arithmetic");
        barrel.setItem(1, new ItemStack(Items.COBBLESTONE, 32));
        manager.passNow(network, ++time);
        helper.assertValueEqual(receiver.signalOut(), 15, "and sixty-four is full");

        ItemStack filter = ModItems.FILTER.toStack();
        FilterItem.setContents(filter, FilterContents.EMPTY.add(FilterContents.Entry.ofItem(new ItemStack(Items.DIRT))));
        face(helper, SOURCE_PAD).filterHandler().setStackInSlot(PadFace.filterSlot(ITEMS, TransferKind.REDSTONE), filter);
        manager.passNow(network, ++time);
        helper.assertValueEqual(receiver.signalOut(), 0, "a stock filter for dirt counts no cobblestone");

        sender.setSignalSource(SignalSource.COMPARATOR);
        manager.passNow(network, ++time);
        helper.assertValueEqual(receiver.signalOut(), 1, "the comparator reading of a barrel with a stack in it is one");
        for (int slot = 0; slot < barrel.getContainerSize(); slot++) {
            barrel.setItem(slot, new ItemStack(Items.COBBLESTONE, 64));
        }
        manager.passNow(network, ++time);
        helper.assertValueEqual(receiver.signalOut(), 15, "and of a full one fifteen");
        helper.succeed();
    }

    /** The redstone tab through the window: a source where PU would be, Full as its one number, a filter slot of its own. */
    @GameTest(template = PLATFORM)
    public static void theRedstoneTabHasASourceOneNumberAndAFilterSlot(GameTestHelper helper) {
        barrel(helper, SOURCE);
        ServerPlayer player = testPlayer(helper);
        rightClick(helper, player, SOURCE_PAD, false);
        LogicPadMenu menu = padWindow(helper, player);
        PadChannel link = face(helper, SOURCE_PAD).link(0, TransferKind.REDSTONE);

        menu.clickMenuButton(player, LogicPadMenu.BUTTON_TAB_BASE + TransferKind.REDSTONE.ordinal());
        helper.assertValueEqual(menu.activeKind(), TransferKind.REDSTONE, "the fourth tab opens redstone");
        helper.assertTrue(menu.slots.get(PadFace.filterSlot(0, TransferKind.REDSTONE)).isActive(),
                "with a filter slot of its own, for the stock source");
        helper.assertTrue(!menu.slots.get(PadFace.filterSlot(0, TransferKind.ITEM)).isActive(),
                "and the item tab's put away");
        menu.clickMenuButton(player, LogicPadMenu.BUTTON_SOURCE_BASE + SignalSource.COMPARATOR.ordinal());
        helper.assertValueEqual(link.signalSource(), SignalSource.COMPARATOR, "the comparator segment: that reading");
        menu.clickMenuButton(player, LogicPadMenu.BUTTON_SOURCE_BASE + SignalSource.STOCK.ordinal());
        helper.assertValueEqual(link.signalSource(), SignalSource.STOCK, "the stock one: stock");
        menu.clickMenuButton(player, LogicPadMenu.BUTTON_SOURCE_BASE + SignalSource.COMPARATOR.ordinal());
        helper.assertValueEqual(link.signalSource(), SignalSource.COMPARATOR, "and back");
        helper.assertTrue(!menu.clickMenuButton(player, LogicPadMenu.BUTTON_PUSH) && !link.pushEnabled(), "a level has no door");
        menu.clickMenuButton(player, LogicPadMenu.nudgeButton(LogicPadMenu.FIELD_KEEP_OUT, 1, true));
        helper.assertValueEqual(link.keep(PadAction.OUT), 8, "Full steps by one item: eight on the middle step");
        menu.setNumber(LogicPadMenu.FIELD_AMOUNT, 5);
        menu.clickMenuButton(player, LogicPadMenu.nudgeButton(LogicPadMenu.FIELD_DELAY, 0, true));
        helper.assertTrue(link.amountIsAuto() && link.delayIsAuto(), "and the other numbers are not there to set");
        helper.succeed();
    }

    // ------------------------------------------------------------------ filters that stand for more

    /** A tag entry stands for everything in the tag, a mod entry for everything from the mod; the picture is only a picture. */
    @GameTest(template = EMPTY)
    public static void aTagOrModEntryPassesEverythingItStandsFor(GameTestHelper helper) {
        ItemStack iron = new ItemStack(Items.IRON_INGOT);
        FilterContents byTag = FilterContents.EMPTY.add(FilterContents.Entry.ofItem(iron).withTag(Tags.Items.INGOTS.location())
                .withDirections(true, false, false));
        helper.assertTrue(byTag.allowsItem(new ItemStack(Items.GOLD_INGOT), PadAction.IN), "#c:ingots passes a gold ingot");
        helper.assertTrue(!byTag.allowsItem(new ItemStack(Items.COBBLESTONE), PadAction.IN), "and stops cobblestone");
        helper.assertTrue(byTag.allowsItem(new ItemStack(Items.COBBLESTONE), PadAction.OUT),
                "on the receiving list only: the sending list is still blank");

        FilterContents byMod = FilterContents.EMPTY.add(FilterContents.Entry.ofItem(iron).withMod("minecraft"));
        helper.assertTrue(byMod.allowsItem(new ItemStack(Items.COBBLESTONE), PadAction.IN), "a minecraft entry passes cobblestone");
        helper.assertTrue(!byMod.allowsItem(ModItems.MACHINE_CASING.toStack(), PadAction.IN), "and stops a Machine Casing");

        FluidStack water = new FluidStack(Fluids.WATER, 1000);
        FilterContents fluids = FilterContents.EMPTY.add(FilterContents.Entry.ofFluid(water).withTag(Tags.Fluids.WATER.location()));
        helper.assertTrue(fluids.allowsFluid(water, PadAction.IN), "a fluid tag entry reads the fluid's tags");
        helper.assertTrue(!fluids.allowsFluid(new FluidStack(Fluids.LAVA, 1000), PadAction.IN), "and stops lava");
        helper.assertTrue(fluids.allowsItem(new ItemStack(Items.WATER_BUCKET), PadAction.IN),
                "while the item list, with nothing on it, still passes the bucket");

        FilterContents.Entry named = FilterContents.Entry.ofItem(iron).withMatchComponents(true).withTag(Tags.Items.INGOTS.location());
        helper.assertTrue(!named.matchComponents(), "standing for a tag drops the NBT flag");
        helper.assertTrue(named.withMatchComponents(true).equals(named), "and it cannot be put back while it does");
        helper.assertValueEqual(named.itself(), FilterContents.Entry.ofItem(iron), "itself again is the plain ingot");

        RegistryOps<Tag> ops = helper.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE);
        FilterContents both = byTag.add(FilterContents.Entry.ofItem(iron).withMod("minecraft"));
        FilterContents back = FilterContents.CODEC.encodeStart(ops, both)
                .flatMap(tag -> FilterContents.CODEC.parse(ops, tag))
                .getOrThrow();
        helper.assertValueEqual(back, both, "a filter with a tag and a mod entry survives being written and read");
        helper.succeed();
    }

    // ------------------------------------------------------------------ labels, the card and the clipboard

    /**
     * Same label, same network, same settings. A change made by hand on one labelled pad reaches
     * every other pad wearing the label, a pad that takes a label the network knows takes its
     * settings, and a labelled pad joining the network takes them too. Filters come out of the
     * player's inventory, and a pad that could not be given one is counted for the window's banner.
     */
    @GameTest(template = PLATFORM)
    public static void aLabelIsOneSetOfSettingsForEveryPadWearingIt(GameTestHelper helper) {
        barrel(helper, SOURCE);
        barrel(helper, NEAR);
        barrel(helper, FAR);
        linkAll(helper, SOURCE_PAD, NEAR_PAD);
        LinkNetworkManager manager = manager(helper);
        UUID network = face(helper, SOURCE_PAD).networkId();
        ServerPlayer player = testPlayer(helper);

        // The first pad is set up by hand, then labelled through its window.
        rightClick(helper, player, SOURCE_PAD, false);
        LogicPadMenu first = padWindow(helper, player);
        first.clickMenuButton(player, LogicPadMenu.BUTTON_EXTRACT);
        first.setNumber(LogicPadMenu.FIELD_KEEP_IN, 7);
        first.setLabel("feed", true);
        helper.assertValueEqual(face(helper, SOURCE_PAD).label(), "feed", "the label is on the pad");
        helper.assertTrue(manager.labels(network).equals(List.of("feed")), "and the network knows it");

        // The second takes the label, and with it the first's settings.
        rightClick(helper, player, NEAR_PAD, false);
        LogicPadMenu second = padWindow(helper, player);
        second.setLabel("feed", false);
        helper.assertTrue(items(helper, NEAR_PAD).extractEnabled() && items(helper, NEAR_PAD).keep(PadAction.IN) == 7,
                "taking a label takes its settings");

        // From here a change by hand on either reaches the other.
        second.setNumber(LogicPadMenu.FIELD_KEEP_IN, 12);
        helper.assertValueEqual(items(helper, SOURCE_PAD).keep(PadAction.IN), 12, "a number typed on one pad is on the other");
        first.clickMenuButton(player, LogicPadMenu.BUTTON_INSERT);
        helper.assertTrue(items(helper, NEAR_PAD).insertEnabled(), "a switch flipped on one is flipped on the other");

        // A third pad, labelled while on no network, is set up like the label when it joins.
        face(helper, FAR_PAD).setLabel("feed");
        manager.join(face(helper, FAR_PAD), network);
        helper.assertTrue(items(helper, FAR_PAD).extractEnabled() && items(helper, FAR_PAD).keep(PadAction.IN) == 12,
                "a labelled pad joining the network takes the label's settings");

        // A filter dropped into the first pad's slot: the second gets a copy on a blank from the
        // player's inventory, the third goes without and is counted.
        ItemStack filter = ModItems.FILTER.toStack();
        FilterItem.setContents(filter, FilterContents.EMPTY.add(FilterContents.Entry.ofItem(new ItemStack(Items.COBBLESTONE))));
        player.getInventory().setItem(0, ModItems.FILTER.toStack());
        first.setCarried(filter);
        first.clicked(PadFace.filterSlot(ITEMS, TransferKind.ITEM), 0, ClickType.PICKUP, player);
        helper.assertTrue(first.getCarried().isEmpty(), "the filter went into the slot");
        ItemStack nearFilter = face(helper, NEAR_PAD).filter(ITEMS, TransferKind.ITEM);
        ItemStack farFilter = face(helper, FAR_PAD).filter(ITEMS, TransferKind.ITEM);
        ItemStack given = nearFilter.isEmpty() ? farFilter : nearFilter;
        helper.assertTrue(FilterItem.contents(given).equals(FilterItem.contents(face(helper, SOURCE_PAD).filter(ITEMS, TransferKind.ITEM))),
                "one of the other two pads got a copy of the filter");
        helper.assertTrue(nearFilter.isEmpty() != farFilter.isEmpty(), "the other did not: there was one blank");
        helper.assertTrue(player.getInventory().getItem(0).isEmpty(), "which came out of the player's inventory");
        helper.assertValueEqual(first.missingFilters(), 1, "and the pad that went without is counted for the banner");

        // Off the label, a pad hears nothing more.
        second.setLabel("", true);
        first.setNumber(LogicPadMenu.FIELD_KEEP_IN, 3);
        helper.assertValueEqual(items(helper, NEAR_PAD).keep(PadAction.IN), 12, "a pad that took its label off keeps its own settings");
        helper.assertValueEqual(items(helper, FAR_PAD).keep(PadAction.IN), 3, "the one still wearing it follows");
        helper.succeed();
    }

    /**
     * The config card copies a whole pad (crouch-use) and applies it to a pad, or to that pad and
     * every pad block reachable from it face to face with a pad on the same side: never a pad on
     * another face, never across a gap. Used at nothing, it is blank again.
     */
    @GameTest(template = PLATFORM)
    public static void theCardCopiesAPadAndFloodsTheSameFaceAcrossTouchingPadBlocks(GameTestHelper helper) {
        barrel(helper, SOURCE);
        barrel(helper, NEAR);
        barrel(helper, FAR);
        pad(helper, NEAR_PAD, Direction.UP);
        linkAll(helper, SOURCE_PAD);
        UUID network = face(helper, SOURCE_PAD).networkId();
        items(helper, SOURCE_PAD).setRole(false, true);
        items(helper, SOURCE_PAD).setRedstoneMode(PadAction.OUT, RedstoneMode.ALWAYS);
        items(helper, SOURCE_PAD).setKeep(5);
        face(helper, SOURCE_PAD).setLabel("row");
        ItemStack setFilter = ModItems.FILTER.toStack();
        FilterItem.setContents(setFilter, FilterContents.EMPTY.add(FilterContents.Entry.ofItem(new ItemStack(Items.COBBLESTONE))));
        face(helper, SOURCE_PAD).filterHandler().setStackInSlot(PadFace.filterSlot(ITEMS, TransferKind.ITEM), setFilter);

        ServerPlayer player = testPlayer(helper);
        player.setPos(helper.absoluteVec(new Vec3(2.5, 2.0, 2.5)));
        ItemStack card = ModItems.CONFIG_CARD.toStack();
        player.setItemInHand(InteractionHand.MAIN_HAND, card);
        rightClick(helper, player, SOURCE_PAD, true);
        PadSnapshot copied = card.get(ModDataComponents.PAD_CONFIG.get());
        helper.assertTrue(copied != null && copied.label().equals("row") && copied.linkCount() == 1
                && copied.network().equals(Optional.of(network)), "crouch-use copies the pad, label and network included");

        // Slot 9, not 0: the hotbar's first slot is the hand the card is in.
        player.getInventory().setItem(9, ModItems.FILTER.toStack());
        ConfigCardItem.applyPad(player, helper.absolutePos(SOURCE_PAD), Direction.NORTH, true);
        PadChannel near = items(helper, NEAR_PAD);
        helper.assertTrue(near.extractEnabled() && near.keep(PadAction.IN) == 5, "the touching pad on the same face is set up like the source");
        helper.assertTrue(network.equals(face(helper, NEAR_PAD).networkId()), "and put on its network");
        helper.assertValueEqual(face(helper, NEAR_PAD).label(), "row", "with its label");
        helper.assertTrue(FilterItem.contents(face(helper, NEAR_PAD).filter(ITEMS, TransferKind.ITEM)).equals(FilterItem.contents(setFilter)),
                "its filter is a copy, on a blank out of the player's inventory");
        helper.assertTrue(player.getInventory().getItem(9).isEmpty(), "which is gone from there");
        PadFace up = padBlock(helper, NEAR_PAD).face(Direction.UP);
        helper.assertTrue(up != null && !up.link(ITEMS, TransferKind.ITEM).extractEnabled() && up.label().isEmpty(),
                "a pad on another face of the same block is left alone");
        helper.assertTrue(!items(helper, FAR_PAD).extractEnabled() && !face(helper, FAR_PAD).isLinked(),
                "and the flood does not cross a gap");

        ConfigCardItem.applyPad(player, helper.absolutePos(FAR_PAD), Direction.NORTH, false);
        helper.assertTrue(items(helper, FAR_PAD).extractEnabled() && items(helper, FAR_PAD).keep(PadAction.IN) == 5, "this pad only: applied");
        helper.assertTrue(face(helper, FAR_PAD).filter(ITEMS, TransferKind.ITEM).isEmpty(),
                "with no blank filter left, its filter slot stays empty");

        // Used at nothing. The test box is walled in barriers on every side within reach, so the
        // reach is shortened to the air round the player's head instead of looking for a gap.
        player.getAttribute(Attributes.BLOCK_INTERACTION_RANGE).setBaseValue(0.5);
        ModItems.CONFIG_CARD.get().use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        helper.assertTrue(!card.has(ModDataComponents.PAD_CONFIG.get()), "used in the air, the card is blank again");
        helper.succeed();
    }

    /**
     * The card's flood asks every pad it reaches what a right-click there would be told: a pad in
     * somebody's claim (a claim mod cancels {@code RightClickBlock}) is skipped and counted like
     * a pad on a network the player may not use, and so is the clicked one when the payload
     * names a pad there. Before, the walk asked only the networks, and a flood or a made-up
     * position set up and linked pads inside any claim within reach of a pad block.
     */
    @GameTest(template = PLATFORM)
    public static void theCardsFloodAsksTheClaimOfEveryPadItReaches(GameTestHelper helper) {
        barrel(helper, SOURCE);
        barrel(helper, NEAR);
        items(helper, SOURCE_PAD).setRole(false, true);
        items(helper, SOURCE_PAD).setRedstoneMode(PadAction.OUT, RedstoneMode.ALWAYS);
        items(helper, SOURCE_PAD).setKeep(5);

        ServerPlayer player = testPlayer(helper);
        player.setPos(helper.absoluteVec(new Vec3(2.5, 2.0, 2.5)));
        ItemStack card = ModItems.CONFIG_CARD.toStack();
        player.setItemInHand(InteractionHand.MAIN_HAND, card);
        rightClick(helper, player, SOURCE_PAD, true);
        helper.assertTrue(card.has(ModDataComponents.PAD_CONFIG.get()), "the card copied the pad");
        items(helper, SOURCE_PAD).setKeep(0);

        BlockPos claimed = helper.absolutePos(NEAR_PAD);
        Consumer<PlayerInteractEvent.RightClickBlock> claim = event -> {
            if (event.getPos().equals(claimed)) {
                event.setCanceled(true);
            }
        };
        NeoForge.EVENT_BUS.addListener(claim);
        try {
            ConfigCardItem.applyPad(player, helper.absolutePos(SOURCE_PAD), Direction.NORTH, true);
            helper.assertValueEqual(items(helper, SOURCE_PAD).keep(PadAction.IN), 5, "the clicked pad is set up");
            helper.assertTrue(!items(helper, NEAR_PAD).extractEnabled() && items(helper, NEAR_PAD).keep(PadAction.IN) == 0,
                    "the touching pad in the claim is left alone");
            ConfigCardItem.applyPad(player, claimed, Direction.NORTH, false);
            helper.assertTrue(!items(helper, NEAR_PAD).extractEnabled(), "and so it is when the payload names it");
        } finally {
            NeoForge.EVENT_BUS.unregister(claim);
        }
        ConfigCardItem.applyPad(player, claimed, Direction.NORTH, false);
        helper.assertTrue(items(helper, NEAR_PAD).extractEnabled(), "outside the claim the same paste goes on");
        helper.succeed();
    }

    /**
     * A card holding a pad in the OFF hand sets a pad up as it is placed: links,
     * label, network, a filter out of the inventory. Without a card the pad goes on blank, and a
     * card copied off a network the placer may not use gives the settings and not the network.
     * Seen red with the call in {@code LogicPadBlock.setPlacedBy} gone, with the card read from the
     * main hand (where the pads are), and with {@code PadSnapshot.applyTo}'s access check gone (the
     * stranger's network was joined; no other test went red with it).
     */
    @GameTest(template = PLATFORM)
    public static void aCardInTheOffHandSetsUpAPadAsItIsPlaced(GameTestHelper helper) {
        barrel(helper, SOURCE);
        barrel(helper, FAR);
        linkAll(helper, SOURCE_PAD);
        UUID network = face(helper, SOURCE_PAD).networkId();
        items(helper, SOURCE_PAD).setRole(false, true);
        items(helper, SOURCE_PAD).setRedstoneMode(PadAction.OUT, RedstoneMode.ALWAYS);
        items(helper, SOURCE_PAD).setKeep(7);
        face(helper, SOURCE_PAD).setLabel("placed");
        ItemStack setFilter = ModItems.FILTER.toStack();
        FilterItem.setContents(setFilter, FilterContents.EMPTY.add(FilterContents.Entry.ofItem(new ItemStack(Items.COBBLESTONE))));
        face(helper, SOURCE_PAD).filterHandler().setStackInSlot(PadFace.filterSlot(ITEMS, TransferKind.ITEM), setFilter);

        ServerPlayer player = testPlayer(helper, "card_in_off_hand");
        ItemStack card = ModItems.CONFIG_CARD.toStack();
        player.setItemInHand(InteractionHand.MAIN_HAND, card);
        rightClick(helper, player, SOURCE_PAD, true);
        helper.assertTrue(card.has(ModDataComponents.PAD_CONFIG.get()), "the rig: the card holds the pad");
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);

        // Placed a layer up: the platform's floor is at y=1, and a pad is placed into air.
        helper.setBlock(SOURCE.above(), Blocks.BARREL);
        placePad(helper, player, SOURCE.above(), Direction.SOUTH);
        PadFace bare = face(helper, SOURCE_PAD.above());
        helper.assertTrue(!bare.isLinked() && !bare.link(ITEMS, TransferKind.ITEM).extractEnabled(),
                "with nothing in the off hand a pad goes on blank");

        player.setItemInHand(InteractionHand.OFF_HAND, card);
        player.getInventory().setItem(9, ModItems.FILTER.toStack());
        helper.setBlock(NEAR.above(), Blocks.BARREL);
        placePad(helper, player, NEAR.above(), Direction.SOUTH);
        PadFace placed = face(helper, NEAR_PAD.above());
        helper.assertTrue(network.equals(placed.networkId()), "with the card in the off hand the pad goes onto the card's network");
        helper.assertTrue(placed.link(ITEMS, TransferKind.ITEM).extractEnabled()
                && placed.link(ITEMS, TransferKind.ITEM).keep(PadAction.IN) == 7, "set up like the pad the card was copied off");
        helper.assertValueEqual(placed.label(), "placed", "wearing its label");
        helper.assertTrue(FilterItem.contents(placed.filter(ITEMS, TransferKind.ITEM)).equals(FilterItem.contents(setFilter))
                && player.getInventory().getItem(9).isEmpty(), "and its filter, on the blank out of the inventory");

        ServerPlayer stranger = testPlayer(helper, "card_stranger");
        UUID theirs = manager(helper).create("Card stranger's", helper.getLevel().dimension(), stranger);
        manager(helper).join(face(helper, FAR_PAD), theirs);
        face(helper, FAR_PAD).link(ITEMS, TransferKind.ITEM).setKeep(3);
        ItemStack theirCard = ModItems.CONFIG_CARD.toStack();
        theirCard.set(ModDataComponents.PAD_CONFIG.get(), PadSnapshot.of(face(helper, FAR_PAD)));
        player.setItemInHand(InteractionHand.OFF_HAND, theirCard);
        helper.setBlock(FAR.above(), Blocks.BARREL);
        placePad(helper, player, FAR.above(), Direction.SOUTH);
        PadFace refused = face(helper, FAR_PAD.above());
        helper.assertTrue(!refused.isLinked(), "a card off a network the placer may not use does not put the pad on it");
        helper.assertTrue(refused.link(ITEMS, TransferKind.ITEM).keep(PadAction.IN) == 0 && refused.label().isEmpty(),
                "nor any of its settings: the pad goes on blank");
        helper.succeed();
    }

    /**
     * Settings off a network the player may not use go on nowhere, so nobody copies the settings of
     * players whose network they have no access to: a card pasted onto
     * the player's own pads and the same pad's text imported in a window change nothing, and both
     * go on once the owner invites the player. The off-hand gesture is
     * {@link #aCardInTheOffHandSetsUpAPadAsItIsPlaced}.
     */
    @GameTest(template = PLATFORM)
    public static void settingsOffANetworkThePlayerMayNotUseGoOnNowhere(GameTestHelper helper) {
        barrel(helper, SOURCE);
        barrel(helper, NEAR);
        barrel(helper, FAR);
        ServerPlayer stranger = testPlayer(helper, "locked_stranger");
        UUID theirs = manager(helper).create("Locked stranger's", helper.getLevel().dimension(), stranger);
        manager(helper).join(face(helper, FAR_PAD), theirs);
        items(helper, FAR_PAD).setRole(false, true);
        items(helper, FAR_PAD).setRedstoneMode(PadAction.OUT, RedstoneMode.ALWAYS);
        items(helper, FAR_PAD).setKeep(3);
        face(helper, FAR_PAD).setLabel("theirs");
        PadSnapshot snapshot = PadSnapshot.of(face(helper, FAR_PAD));

        ServerPlayer player = testPlayer(helper, "locked_player");
        player.setPos(helper.absoluteVec(new Vec3(2.5, 2.0, 2.5)));
        ItemStack card = ModItems.CONFIG_CARD.toStack();
        card.set(ModDataComponents.PAD_CONFIG.get(), snapshot);
        player.setItemInHand(InteractionHand.MAIN_HAND, card);
        ConfigCardItem.applyPad(player, helper.absolutePos(SOURCE_PAD), Direction.NORTH, true);
        for (BlockPos pos : List.of(SOURCE_PAD, NEAR_PAD)) {
            helper.assertTrue(!face(helper, pos).isLinked() && !items(helper, pos).extractEnabled()
                    && items(helper, pos).keep(PadAction.IN) == 0 && face(helper, pos).label().isEmpty(),
                    "a card off a network the player may not use, pasted, changes nothing at " + pos);
        }

        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        rightClick(helper, player, SOURCE_PAD, false);
        padWindow(helper, player).importText(snapshot.toText());
        helper.assertTrue(!face(helper, SOURCE_PAD).isLinked() && !items(helper, SOURCE_PAD).extractEnabled()
                && face(helper, SOURCE_PAD).label().isEmpty(), "nor does its text, imported");

        helper.assertTrue(manager(helper).invite(theirs, stranger, player.getUUID(), player.getGameProfile().getName()),
                "the rig: the owner invites the player");
        padWindow(helper, player).importText(snapshot.toText());
        helper.assertTrue(theirs.equals(face(helper, SOURCE_PAD).networkId()) && items(helper, SOURCE_PAD).keep(PadAction.IN) == 3,
                "invited, the same text goes on, network and all");
        player.setItemInHand(InteractionHand.MAIN_HAND, card);
        ConfigCardItem.applyPad(player, helper.absolutePos(NEAR_PAD), Direction.NORTH, false);
        helper.assertValueEqual(face(helper, NEAR_PAD).label(), "theirs", "and so does the card");
        helper.succeed();
    }

    /** Export is the pad as text; Import reads it back with every number clamped, and refuses anything that is not a pad. */
    @GameTest(template = PLATFORM)
    public static void theClipboardTextIsThePadAndComesBackClamped(GameTestHelper helper) {
        barrel(helper, SOURCE);
        barrel(helper, NEAR);
        linkAll(helper, SOURCE_PAD);
        UUID network = face(helper, SOURCE_PAD).networkId();
        items(helper, SOURCE_PAD).setRole(true, false);
        items(helper, SOURCE_PAD).setKeep(9);
        items(helper, SOURCE_PAD).setPriority(4);
        String text = PadSnapshot.of(face(helper, SOURCE_PAD)).toText();
        helper.assertTrue(PadSnapshot.parse(text).isPresent(), "the text reads back as a pad");

        ServerPlayer player = testPlayer(helper);
        rightClick(helper, player, NEAR_PAD, false);
        LogicPadMenu window = padWindow(helper, player);
        window.importText(text);
        PadChannel near = items(helper, NEAR_PAD);
        helper.assertTrue(near.insertEnabled() && near.keep(PadAction.IN) == 9 && near.priority() == 4, "imported, switches and numbers");
        helper.assertTrue(network.equals(face(helper, NEAR_PAD).networkId()), "and on the network, which the player may use");

        String wild = text.replace("Priority:4", "Priority:9999");
        helper.assertTrue(!wild.equals(text), "the number is in the text as written");
        window.importText(wild);
        helper.assertValueEqual(items(helper, NEAR_PAD).priority(), PadChannel.MAX_PRIORITY,
                "a number off the clipboard is clamped to what a pad may be set to");
        window.importText(text.replace("Amount:0", "Amount:2000000000").replace("Delay:0", "Delay:-7"));
        CompoundTag held = items(helper, NEAR_PAD).save();
        helper.assertValueEqual(held.getInt("Amount") + " every " + held.getInt("Delay"), PadChannel.MAX_ITEMS + " every 1", "and so are Amount and Delay");
        face(helper, SOURCE_PAD).link(ITEMS, TransferKind.REDSTONE).setRole(true, false);
        String pushes = PadSnapshot.of(face(helper, SOURCE_PAD)).toText().replace("Insert:1b", "Insert:0b").replace("Push:0b", "Push:1b");
        window.importText(pushes);
        helper.assertTrue(items(helper, NEAR_PAD).pushEnabled() && !face(helper, NEAR_PAD).link(ITEMS, TransferKind.REDSTONE).participates(),
                "redstone has no Push, whatever a text says of it");
        window.importText(wild);
        window.importText("this is not a pad");
        helper.assertValueEqual(items(helper, NEAR_PAD).priority(), PadChannel.MAX_PRIORITY, "text that is not a pad changes nothing");
        helper.assertTrue(PadSnapshot.parse("{Label:\"x\"}").isEmpty(), "a compound without links is not a pad either");
        helper.succeed();
    }

    // ------------------------------------------------------------------ the overview

    /**
     * The overview lists every pad with what it does, every injector with what it holds and every
     * channel that carries something; the picker's eye opens it without putting the pad on the
     * network, and Back is the picker again.
     */
    @GameTest(template = PLATFORM)
    public static void theOverviewListsEveryPadInjectorAndChannelAndOpensFromThePickersEye(GameTestHelper helper) {
        barrel(helper, SOURCE);
        barrel(helper, FAR);
        linkAll(helper, SOURCE_PAD, FAR_PAD);
        items(helper, SOURCE_PAD).setRole(false, true);
        items(helper, SOURCE_PAD).setRedstoneMode(PadAction.OUT, RedstoneMode.ALWAYS);
        items(helper, FAR_PAD).setRole(true, false);
        face(helper, SOURCE_PAD).setLabel("in");
        LinkNetworkManager manager = manager(helper);
        UUID network = face(helper, SOURCE_PAD).networkId();

        NetworkOverview overview = manager.overview(network);
        helper.assertTrue(overview != null, "a network has an overview");
        helper.assertValueEqual(overview.pads(), 2, "both pads are on it");
        List<NetworkOverview.Pad> pads = manager.pads(network).stream().map(ref -> manager.overviewPad(network, ref)).toList();
        NetworkOverview.Pad source = pads.get(0);
        helper.assertTrue(source.at().pos().equals(helper.absolutePos(SOURCE_PAD)) && source.face() == Direction.NORTH,
                "a pad is its position and its face");
        helper.assertValueEqual(source.label(), "in", "and its label");
        helper.assertTrue(source.loaded() && source.inReach() && overview.reach().range() > 0, "loaded, in reach, with a reach");
        helper.assertTrue(source.host() == Blocks.BARREL, "and it says what it is on");
        helper.assertValueEqual(source.links().size(), 1, "one link switched on");
        NetworkOverview.Link link = source.links().get(0);
        helper.assertTrue(link.channel() == ITEMS && link.kind() == TransferKind.ITEM && link.send() && !link.receive() && !link.push(),
                "white items, sending");
        helper.assertTrue(pads.get(1).links().get(0).receive(), "and the far one receives");
        helper.assertValueEqual(overview.injectors(), 1, "the injector is counted");
        helper.assertValueEqual(manager.overviewInjectors(network).size(), 1, "and listed");
        NetworkOverview.Injector injector = manager.overviewInjectors(network).get(0);
        helper.assertTrue(injector.loaded() && injector.stored() == injector.capacity() && injector.capacity() > 0,
                "with what it holds, which is everything");
        helper.assertValueEqual(overview.channels().size(), 1, "one channel carries something");
        NetworkOverview.Channel white = overview.channels().get(0);
        helper.assertTrue(white.channel() == ITEMS && white.carries(TransferKind.ITEM) && !white.carries(TransferKind.ENERGY),
                "white carries items and nothing else");
        helper.assertValueEqual(white.users(pads), new NetworkOverview.Users(1, 1), "one sender, one receiver");
        helper.assertTrue(manager.overview(UUID.randomUUID()) == null, "and a network that is not there has none");

        // Through the picker: the tool on a third, unlinked pad, the eye on our network's row.
        barrel(helper, NEAR);
        ServerPlayer player = testPlayer(helper);
        player.setItemInHand(InteractionHand.MAIN_HAND, ModItems.LINKING_TOOL.toStack());
        rightClick(helper, player, NEAR_PAD, false);
        NetworkPickerMenu picker = picker(helper, player);
        int index = -1;
        for (int at = 0; at < picker.choices().size(); at++) {
            if (picker.choices().get(at).id().equals(network)) {
                index = at;
            }
        }
        helper.assertTrue(index >= 0, "the picker lists the network");
        helper.assertTrue(picker.clickMenuButton(player, picker.pressOf(NetworkPickerMenu.BUTTON_VIEW_BASE + index)), "the eye is a button");
        helper.assertTrue(player.containerMenu instanceof NetworkOverviewMenu shown && shown.overview().id().equals(network),
                "that opens the overview of that network");
        helper.assertTrue(!face(helper, NEAR_PAD).isLinked(), "without putting the pad on it");
        Windows.back(player);
        helper.assertTrue(player.containerMenu instanceof NetworkPickerMenu, "and Back is the picker again");
        helper.succeed();
    }

    /**
     * Every button of the picker presses the row it is drawn on, however long the lists are. Its
     * rows are button ids counted from a base, and two of its lists grow with the world: the
     * networks a player may use and the players a network lets on. Each base once sat a few dozen
     * ids past the one before, so with more than 64 networks the eye on row 64 was the delete of
     * row 0, the pick on row 63 painted a colour, and with more than 46 members the hand-over to
     * the first was the removal of the 47th. Found by the overview test's eye in a compat run,
     * whose four hundred tests leave that many networks behind. This one makes 300 networks of a
     * player's own and 50 members on one, and presses the rows past every old edge.
     */
    @GameTest(template = PLATFORM)
    public static void everyPickerButtonPressesItsOwnRowHoweverLongTheListsAre(GameTestHelper helper) {
        LinkNetworkManager manager = manager(helper);
        ServerPlayer player = withAConnection(helper, testPlayer(helper, "many_networks"));
        List<UUID> made = new ArrayList<>();
        for (int n = 0; n < 300; n++) {
            // "!" sorts before every name another test gives, so these are the picker's first rows.
            made.add(manager.create(String.format(java.util.Locale.ROOT, "!rows %03d", n), helper.getLevel().dimension(), player));
        }
        barrel(helper, SOURCE);
        player.setItemInHand(InteractionHand.MAIN_HAND, ModItems.LINKING_TOOL.toStack());
        rightClick(helper, player, SOURCE_PAD, false);
        NetworkPickerMenu picker = picker(helper, player);

        // The eye on row 100: under the old ids that was the delete of row 36.
        int eye = rowOf(picker, made.get(100));
        helper.assertTrue(eye >= 65 && made.contains(picker.choices().get(eye - 64).id()),
                "the rig: the eye's row is past 64, and the row 64 above it is one of the player's own, empty networks");
        UUID above = picker.choices().get(eye - 64).id();
        String aboveName = manager.networkName(above);
        helper.assertTrue(picker.clickMenuButton(player, picker.pressOf(NetworkPickerMenu.BUTTON_VIEW_BASE + eye)), "the eye on row " + eye + " is a button");
        helper.assertTrue(manager.exists(above), "and deletes nothing, but " + aboveName + " on row " + (eye - 64) + " is gone");
        helper.assertTrue(player.containerMenu instanceof NetworkOverviewMenu shown && shown.overview().id().equals(made.get(100)),
                "it opens the overview of the network on its row, but " + player.containerMenu.getClass().getSimpleName());
        Windows.back(player);
        picker = picker(helper, player);

        // The delete on row 200, and only that network goes.
        int delete = rowOf(picker, made.get(200));
        helper.assertTrue(picker.clickMenuButton(player, picker.pressOf(NetworkPickerMenu.BUTTON_DELETE_BASE + delete)), "the delete on row " + delete + " is a button");
        helper.assertTrue(!manager.exists(made.get(200)) && manager.exists(made.get(199)) && manager.exists(made.get(201)),
                "it forgets the network on its row and no other");

        // The pick on row 63: under the old ids that was the first colour.
        int pick = rowOf(picker, made.get(63));
        helper.assertValueEqual(pick, 63, "the rig: the player's networks are the first rows");
        int colour = manager.colour(made.get(63));
        picker.clickMenuButton(player, picker.pressOf(NetworkPickerMenu.BUTTON_PICK_BASE + pick));
        helper.assertValueEqual(face(helper, SOURCE_PAD).networkId(), made.get(63), "the pick on row 63 puts the pad on that network");
        helper.assertValueEqual(manager.colour(made.get(63)), colour, "and paints nothing");
        // Windows are answered so many a tick, so the hand goes on in the next one.
        helper.startSequence().thenExecuteAfter(1, () -> handsOverToTheFirstMember(helper, manager, player, made)).thenSucceed();
    }

    private static void handsOverToTheFirstMember(GameTestHelper helper, LinkNetworkManager manager, ServerPlayer player, List<UUID> made) {
        // Fifty members, the first a player who can take the network; the hand-over to the first.
        ServerPlayer heir = testPlayer(helper, "many_networks_heir");
        UUID network = made.get(63);
        helper.assertTrue(manager.invite(network, player, heir.getUUID(), heir.getGameProfile().getName()), "the heir is let on first");
        for (int n = 1; n < 50; n++) {
            manager.invite(network, player, UUID.randomUUID(), "member_" + n);
        }
        rightClick(helper, player, SOURCE_PAD, false);
        padWindow(helper, player).clickMenuButton(player, LogicPadMenu.BUTTON_NETWORK_PICK);
        NetworkPickerMenu picker = picker(helper, player);
        helper.assertValueEqual(picker.members().size(), 50, "the picker lists the fifty");
        helper.assertValueEqual(picker.members().getFirst().id(), heir.getUUID(), "the heir first");
        helper.assertTrue(picker.clickMenuButton(player, picker.pressOf(NetworkPickerMenu.BUTTON_TRANSFER_BASE)), "the hand-over on member 0 is a button");
        helper.assertTrue(manager.isOwner(network, heir) && !manager.isOwner(network, player),
                "it hands the network to the first member");
        helper.assertValueEqual(manager.members(network).size(), 50, "and takes nobody off it: the old owner is let on in the heir's place");

        manager.leave(face(helper, SOURCE_PAD));
        helper.assertTrue(manager.delete(network, heir), "cleanup: the heir forgets the network");
        for (UUID id : made) {
            if (manager.exists(id)) {
                helper.assertTrue(manager.delete(id, player), "cleanup: " + manager.networkName(id) + " is forgotten");
            }
        }
    }

    /**
     * The picker's opening data has no length of its own: an operator opens it with every network
     * on the server in it. NeoForge 21.1.236 sends a window's opening data as a byte array without
     * a limit ({@code AdvancedOpenScreenPayload}) and splits any packet past what a frame carries
     * ({@code GenericPacketSplitter}), both read from its sources on 2026-12-13. What is ours is
     * the codec: a snapshot of 30,000 networks and 1,000 members, more than a frame's 2 MiB, comes
     * back from it as it went in. A test player's connection drops what it is sent, so the split
     * itself does not run here.
     */
    @GameTest(template = PLATFORM)
    public static void thePickersOpeningDataCarriesMoreNetworksThanOneFrameHolds(GameTestHelper helper) {
        List<LinkNetworkManager.Summary> choices = new ArrayList<>();
        for (int n = 0; n < 30_000; n++) {
            choices.add(new LinkNetworkManager.Summary(new UUID(n, -n),
                    String.format(java.util.Locale.ROOT, "a network with a name as long as a player types %05d", n),
                    n * 31, n % 97, n % 5, new LinkNetworkManager.Access("player_" + n % 50, Sharing.values()[n % 3], n % 3 == 0)));
        }
        List<LinkNetworkManager.Member> members = new ArrayList<>();
        for (int n = 0; n < 1_000; n++) {
            members.add(new LinkNetworkManager.Member(new UUID(-n, n), "member_" + n));
        }
        NetworkPickerMenu.Snapshot sent = new NetworkPickerMenu.Snapshot(choices, Optional.of(choices.get(7).id()), true,
                members, Optional.of(choices.get(0).id()), new NetworkPickerMenu.Opening(true, true, false, true));
        ByteBuf buffer = Unpooled.buffer();
        try {
            try {
                NetworkPickerMenu.Snapshot.STREAM_CODEC.encode(buffer, sent);
            } catch (RuntimeException refused) {
                throw new GameTestAssertException("the picker's codec refuses " + choices.size() + " networks and "
                        + members.size() + " members: " + refused.getMessage());
            }
            int bytes = buffer.readableBytes();
            helper.assertTrue(bytes > CompressionDecoder.MAXIMUM_COMPRESSED_LENGTH, "the rig: the snapshot is " + bytes
                    + " bytes, not more than a frame's " + CompressionDecoder.MAXIMUM_COMPRESSED_LENGTH);
            NetworkPickerMenu.Snapshot read = NetworkPickerMenu.Snapshot.STREAM_CODEC.decode(buffer);
            helper.assertTrue(read.equals(sent), "the snapshot comes back as it went in, but " + read.choices().size()
                    + " networks and " + read.members().size() + " members came back");
            helper.assertValueEqual(buffer.readableBytes(), 0, "bytes left after the snapshot");
        } finally {
            buffer.release();
        }
        helper.succeed();
    }

    /** Where a network is in the picker's list; a rig failure when it is not there. */
    private static int rowOf(NetworkPickerMenu picker, UUID network) {
        for (int at = 0; at < picker.choices().size(); at++) {
            if (picker.choices().get(at).id().equals(network)) {
                return at;
            }
        }
        throw new GameTestAssertException("the picker does not list " + network);
    }

    /**
     * A server player that never joined, which is what a click needs and nothing more.
     *
     * <p>{@code makeMockServerPlayerInLevel} runs the whole join, and a mod's greeting payload
     * kills it. This one skips the join: a window it is asked to open is created and set as its
     * container without a packet, closing one is just the server-side half, and its connection
     * ({@link #withAConnection}) sends nowhere. It has one because a real player always has:
     * among FTB Continuum 2's mods a block broken by a player without one ended the server (the
     * pack's companion mod reads an attachment of whoever broke it, and the attachment is sent
     * to that player; 2026-12-20).
     */
    static ServerPlayer testPlayer(GameTestHelper helper) {
        return testPlayer(helper, "actualgenerators-test");
    }

    /** The keys of every line a {@link #testPlayer} was told on the action bar or in chat, oldest first. */
    private static final Map<UUID, List<String>> HEARD = new HashMap<>();

    /** What a {@link #testPlayer} was told so far: the translation keys, oldest first. */
    static List<String> heard(ServerPlayer player) {
        return List.copyOf(HEARD.getOrDefault(player.getUUID(), List.of()));
    }

    /** Every key in the last line each {@link #testPlayer} was told, for a line that is put together out of several. */
    private static final Map<UUID, List<String>> SAID_LAST = new HashMap<>();

    /** The translation keys in the last line a {@link #testPlayer} was told, as they are read. */
    static List<String> saidLast(ServerPlayer player) {
        return SAID_LAST.getOrDefault(player.getUUID(), List.of());
    }

    /** What the packet that opened a {@link #testPlayer}'s last window carried: what their client builds its own window from. */
    private static final Map<UUID, RegistryFriendlyByteBuf> OPENED_WITH = new HashMap<>();

    static RegistryFriendlyByteBuf openedWith(ServerPlayer player) {
        RegistryFriendlyByteBuf opening = OPENED_WITH.get(player.getUUID());
        if (opening == null) {
            throw new GameTestAssertException("the rig: no window was opened for this player");
        }
        return opening;
    }

    /** Whether a {@link #testPlayer}'s game was told to shut the window it had before the last one opened. */
    private static final Map<UUID, Boolean> SHUT_FIRST = new HashMap<>();

    static boolean shutFirst(ServerPlayer player) {
        return SHUT_FIRST.getOrDefault(player.getUUID(), false);
    }

    /** The last packet of a mod's own a {@link #testPlayer} was sent. */
    private static final Map<UUID, CustomPacketPayload> TOLD_LAST = new HashMap<>();

    static @Nullable CustomPacketPayload toldLast(ServerPlayer player) {
        return TOLD_LAST.get(player.getUUID());
    }

    /** How often a {@link #testPlayer} was sent each kind of them. */
    private static final Map<UUID, Map<Class<?>, Integer>> TIMES_TOLD = new HashMap<>();

    static int timesTold(ServerPlayer player, Class<? extends CustomPacketPayload> what) {
        return TIMES_TOLD.getOrDefault(player.getUUID(), Map.of()).getOrDefault(what, 0);
    }

    /** What a {@link #testPlayer} was told of their inventory, oldest first. */
    private static final Map<UUID, List<InventoryNewsPayload>> INVENTORY_NEWS = new HashMap<>();

    static List<InventoryNewsPayload> inventoryNews(ServerPlayer player) {
        return List.copyOf(INVENTORY_NEWS.getOrDefault(player.getUUID(), List.of()));
    }

    /** How many more of an item all of that says the player has now; less than nothing for fewer. */
    static int newsOf(ServerPlayer player, Item item) {
        int more = 0;
        for (InventoryNewsPayload news : inventoryNews(player)) {
            more += news.back().kinds().stream().filter(kind -> kind.item() == item).mapToInt(InventoryNewsPayload.Kind::count).sum();
            more -= news.taken().kinds().stream().filter(kind -> kind.item() == item).mapToInt(InventoryNewsPayload.Kind::count).sum();
        }
        return more;
    }

    static void forgetNews(ServerPlayer player) {
        INVENTORY_NEWS.remove(player.getUUID());
    }

    /** The slots of a test player's own inventory the server told the client about, outside a window's. */
    private static final Map<UUID, List<Integer>> SLOTS_TOLD = new HashMap<>();

    static List<Integer> slotsTold(ServerPlayer player) {
        return SLOTS_TOLD.getOrDefault(player.getUUID(), List.of());
    }

    static void forgetSlots(ServerPlayer player) {
        SLOTS_TOLD.remove(player.getUUID());
    }

    private static List<String> keysOf(Component message) {
        List<String> keys = new ArrayList<>();
        if (message.getContents() instanceof TranslatableContents told) {
            keys.add(told.getKey());
        }
        message.getSiblings().forEach(sibling -> keys.addAll(keysOf(sibling)));
        return List.copyOf(keys);
    }

    static ServerPlayer testPlayer(GameTestHelper helper, String name) {
        return testPlayer(helper, name, 0);
    }

    /**
     * The name every test player's advancements and statistics are kept under. The server looks them up in the
     * player's constructor and never lets them go: with one set for each of a thousand players the run among
     * the pack's mods ran out of five gigabytes (2026-12-23).
     */
    private static final UUID RECORDS = UUID.randomUUID();

    /** See {@link #RECORDS}: what a run costs in memory does not grow with the number of players its tests make. */
    @GameTest(template = EMPTY)
    public static void testPlayersShareTheirRecords(GameTestHelper helper) {
        ServerPlayer one = testPlayer(helper, "ag-one");
        ServerPlayer other = testPlayer(helper, "ag-other");
        helper.assertTrue(!one.getUUID().equals(other.getUUID()), "two test players are two players");
        helper.assertTrue(one.getAdvancements() == other.getAdvancements() && one.getStats() == other.getStats(),
                "and keep one set of advancements and statistics between them");
        helper.succeed();
    }

    /**
     * A line the server sends says its numbers through {@code Numbers.sent}, which leaves the marks to the client
     * that reads it. One already written ("1,000") has the server's marks, and a German reads it as one.
     */
    private static void assertNoNumberIsWrittenYet(Component message) {
        if (message.getContents() instanceof TranslatableContents told) {
            for (Object part : told.getArgs()) {
                if (part instanceof String text && text.matches("[<+-]?\\d[\\d.,]*[a-zA-Z%]*")) {
                    throw new GameTestAssertException("the message " + told.getKey() + " brings the number " + text
                            + " already written: the server's marks, and not those of whoever reads it (Numbers.sent)");
                }
                if (part instanceof Component nested) {
                    assertNoNumberIsWrittenYet(nested);
                }
            }
        }
        message.getSiblings().forEach(LogicPadTests::assertNoNumberIsWrittenYet);
    }

    /** @param permissionLevel 2 or more makes an operator */
    static ServerPlayer testPlayer(GameTestHelper helper, String name, int permissionLevel) {
        return withAConnection(helper, new ServerPlayer(helper.getLevel().getServer(), helper.getLevel(),
                new GameProfile(UUID.randomUUID(), name), ClientInformation.createDefault()) {
            private int windows;
            private boolean made;

            {
                made = true;
            }

            @Override
            public UUID getUUID() {
                return made ? super.getUUID() : RECORDS;
            }

            @Override
            protected int getPermissionLevel() {
                return permissionLevel;
            }

            @Override
            public void displayClientMessage(Component message, boolean actionBar) {
                assertNoNumberIsWrittenYet(message);
                SAID_LAST.put(getUUID(), keysOf(message));
                if (message.getContents() instanceof TranslatableContents told) {
                    HEARD.computeIfAbsent(getUUID(), id -> new ArrayList<>()).add(told.getKey());
                }
            }

            @Override
            public OptionalInt openMenu(@Nullable MenuProvider provider) {
                return openMenu(provider, buffer -> {
                });
            }

            @Override
            public OptionalInt openMenu(MenuProvider provider, Consumer<RegistryFriendlyByteBuf> extraData) {
                if (provider == null) {
                    return OptionalInt.empty();
                }
                SHUT_FIRST.put(getUUID(), containerMenu != inventoryMenu && provider.shouldTriggerClientSideContainerClosingOnOpen());
                if (containerMenu != inventoryMenu) {
                    closeContainer();
                }
                AbstractContainerMenu menu = provider.createMenu(++windows, getInventory(), this);
                if (menu == null) {
                    return OptionalInt.empty();
                }
                RegistryFriendlyByteBuf opening = new RegistryFriendlyByteBuf(Unpooled.buffer(), registryAccess(), ConnectionType.NEOFORGE);
                provider.writeClientSideData(menu, opening);
                extraData.accept(opening);
                OPENED_WITH.put(getUUID(), opening);
                containerMenu = menu;
                return OptionalInt.of(menu.containerId);
            }

            @Override
            public void closeContainer() {
                doCloseContainer();
            }
        });
    }

    /**
     * Gives a test player a connection that sends nowhere, for a click whose answer is a packet
     * (the picker sends its list again after a delete or a hand-over). A real player always has
     * one, and so has every {@link #testPlayer}; a player a rig makes itself gets it here.
     */
    static ServerPlayer withAConnection(GameTestHelper helper, ServerPlayer player) {
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        // The listener makes itself the player's connection in its constructor.
        new ServerGamePacketListenerImpl(helper.getLevel().getServer(), connection, player,
                CommonListenerCookie.createInitial(player.getGameProfile(), false)) {
            @Override
            public void send(Packet<?> packet) {
                send(packet, null);
            }

            @Override
            public void send(Packet<?> packet, @Nullable PacketSendListener listener) {
                if (packet instanceof ClientboundCustomPayloadPacket(CustomPacketPayload payload)) {
                    TOLD_LAST.put(player.getUUID(), payload);
                    TIMES_TOLD.computeIfAbsent(player.getUUID(), id -> new HashMap<>()).merge(payload.getClass(), 1, Integer::sum);
                    if (payload instanceof InventoryNewsPayload news) {
                        INVENTORY_NEWS.computeIfAbsent(player.getUUID(), id -> new ArrayList<>()).add(news);
                    }
                    assertItCanBeSent(helper, payload);
                }
                if (packet instanceof ClientboundContainerSetSlotPacket slot && slot.getContainerId() == ClientboundContainerSetSlotPacket.PLAYER_INVENTORY) {
                    SLOTS_TOLD.computeIfAbsent(player.getUUID(), id -> new ArrayList<>()).add(slot.getSlot());
                }
            }
        };
        if (player.connection == null) {
            throw new GameTestAssertException("the rig: the test player has no connection");
        }
        return player;
    }

    /**
     * A packet of ours that cannot be written, or is not read whole, cuts the connection of whoever it is for: every one
     * any test makes the server send is written and read as it would be on its way.
     */
    private static void assertItCanBeSent(GameTestHelper helper, CustomPacketPayload payload) {
        if (!payload.type().id().getNamespace().equals(ActualGenerators.MODID)) {
            return;
        }
        RegistryFriendlyByteBuf buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess(), ConnectionType.NEOFORGE);
        try {
            @SuppressWarnings("unchecked")
            StreamCodec<FriendlyByteBuf, CustomPacketPayload> codec = (StreamCodec<FriendlyByteBuf, CustomPacketPayload>) (StreamCodec<?, ?>)
                    NetworkRegistry.getCodec(payload.type().id(), ConnectionProtocol.PLAY, PacketFlow.CLIENTBOUND);
            codec.encode(buffer, payload);
            codec.decode(buffer);
            if (buffer.isReadable()) {
                throw new GameTestAssertException(buffer.readableBytes() + " bytes are left over");
            }
        } catch (RuntimeException broken) {
            throw new GameTestAssertException("the server sends " + payload.type().id().getPath() + ", which no client can read: " + broken);
        } finally {
            buffer.release();
        }
    }

    /** Right-clicks the top of a block with whatever is in the main hand, as the game would. */
    static void rightClick(GameTestHelper helper, ServerPlayer player, BlockPos pos, boolean crouching) {
        player.setShiftKeyDown(crouching);
        BlockPos worldPos = helper.absolutePos(pos);
        BlockHitResult hit = new BlockHitResult(worldPos.getCenter(), Direction.UP, worldPos, false);
        player.gameMode.useItemOn(player, helper.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
    }

    /** Right-clicks the given face of a block with a Logic Pad in hand, as a player would. */
    static void placePad(GameTestHelper helper, ServerPlayer player, BlockPos against, Direction face) {
        placePad(helper, player, against, face, ModItems.LOGIC_PAD.toStack(8));
    }

    static void placePad(GameTestHelper helper, ServerPlayer player, BlockPos against, Direction face, ItemStack stack) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        // Crouching, because a barrel or a machine opens its own window otherwise -- placing a
        // block against anything with a right-click action is a crouch in vanilla too.
        player.setShiftKeyDown(true);
        BlockPos worldPos = helper.absolutePos(against);
        BlockHitResult hit = new BlockHitResult(
                worldPos.getCenter().relative(face, 0.5), face, worldPos, false);
        player.gameMode.useItemOn(player, helper.getLevel(), stack, InteractionHand.MAIN_HAND, hit);
    }

    /** The picker the last click opened. */
    static NetworkPickerMenu picker(GameTestHelper helper, ServerPlayer player) {
        if (player.containerMenu instanceof NetworkPickerMenu picker) {
            return picker;
        }
        throw new GameTestAssertException("the click did not open the network picker, but "
                + player.containerMenu.getClass().getSimpleName());
    }

    /** The pad window the last click opened. */
    static LogicPadMenu padWindow(GameTestHelper helper, ServerPlayer player) {
        if (player.containerMenu instanceof LogicPadMenu menu) {
            return menu;
        }
        throw new GameTestAssertException("the click did not open the pad's window, but "
                + player.containerMenu.getClass().getSimpleName());
    }

    /** Clicks the named network in the open picker. */
    static void pick(GameTestHelper helper, ServerPlayer player, String name) {
        NetworkPickerMenu picker = picker(helper, player);
        List<LinkNetworkManager.Summary> choices = picker.choices();
        for (int index = 0; index < choices.size(); index++) {
            if (choices.get(index).name().equals(name)) {
                picker.clickMenuButton(player, picker.pressOf(NetworkPickerMenu.BUTTON_PICK_BASE + index));
                return;
            }
        }
        throw new GameTestAssertException("the picker does not offer a network called " + name);
    }

    // ------------------------------------------------------------------ helpers

    static LinkNetworkManager manager(GameTestHelper helper) {
        return LinkNetworkManager.get(helper.getLevel().getServer());
    }

    /** A pad with no level: enough for the rules that are about the pad and nothing else. */
    static PadFace detachedPad() {
        BlockState state = ModBlocks.LOGIC_PAD.get().defaultBlockState();
        return new PadFace(new LogicPadBlockEntity(BlockPos.ZERO, state), Direction.NORTH);
    }

    /** Puts a barrel down with a pad on its south face, and hands back the barrel. */
    static Container barrel(GameTestHelper helper, BlockPos pos) {
        helper.setBlock(pos, Blocks.BARREL);
        pad(helper, pos.south(), Direction.NORTH);
        if (helper.getBlockEntity(pos) instanceof Container container) {
            return container;
        }
        throw new GameTestAssertException("no barrel at " + pos);
    }

    /** Puts a pad on one face of a pad block, making the block if it is not there yet. */
    static void pad(GameTestHelper helper, BlockPos pos, Direction facing) {
        BlockState existing = helper.getBlockState(pos);
        BlockState state = existing.is(ModBlocks.LOGIC_PAD.get())
                ? existing
                : ModBlocks.LOGIC_PAD.get().defaultBlockState();
        helper.setBlock(pos, state.setValue(LogicPadBlock.FACE_PROPERTIES.get(facing), true));
        padBlock(helper, pos).addFace(facing);
    }

    static LogicPadBlockEntity padBlock(GameTestHelper helper, BlockPos pos) {
        if (helper.getBlockEntity(pos) instanceof LogicPadBlockEntity padBlock) {
            return padBlock;
        }
        throw new GameTestAssertException("no logic pad at " + pos);
    }

    /** The pad on the north face, which is the one every rig here uses. */
    static PadFace face(GameTestHelper helper, BlockPos pos) {
        return face(helper, pos, Direction.NORTH);
    }

    /** The pad on this face of the pad block, for a rig whose pads are not all on the north. */
    static PadFace face(GameTestHelper helper, BlockPos pos, Direction facing) {
        PadFace face = padBlock(helper, pos).face(facing);
        if (face == null) {
            throw new GameTestAssertException("no pad on the " + facing.getName() + " face at " + pos);
        }
        return face;
    }

    static PadChannel items(GameTestHelper helper, BlockPos pos) {
        return face(helper, pos).link(ITEMS, TransferKind.ITEM);
    }

    static MachineBlockEntity machine(GameTestHelper helper, BlockPos pos) {
        if (helper.getBlockEntity(pos) instanceof MachineBlockEntity machine) {
            return machine;
        }
        throw new GameTestAssertException("no machine at " + pos);
    }

    /**
     * Puts every named pad on one fresh network and gives it an injector, the way a player would.
     *
     * <p>The injector is not optional scenery: wireless transfer is paid for in FE, and a network
     * with nothing paying for it is supposed to move nothing at all.
     */
    static void linkAll(GameTestHelper helper, BlockPos... positions) {
        PadFace[] faces = new PadFace[positions.length];
        for (int index = 0; index < positions.length; index++) {
            faces[index] = face(helper, positions[index]);
        }
        linkAll(helper, faces);
    }

    /** {@link #linkAll(GameTestHelper, BlockPos...)} for pads on any face. */
    static void linkAll(GameTestHelper helper, PadFace... faces) {
        LinkNetworkManager manager = manager(helper);
        UUID network = null;
        for (PadFace face : faces) {
            network = manager.join(face, network);
        }
        helper.setBlock(INJECTOR, ModBlocks.ENERGY_INJECTOR.get());
        EnergyInjectorBlockEntity injector = injector(helper);
        injector.energyStorage().setEnergy(injector.energyStorage().capacity());
        manager.joinInjector(injector, network);
    }

    static EnergyInjectorBlockEntity injector(GameTestHelper helper) {
        if (helper.getBlockEntity(INJECTOR) instanceof EnergyInjectorBlockEntity injector) {
            return injector;
        }
        throw new GameTestAssertException("no energy injector at " + INJECTOR);
    }

    static void openEnergy(MachineBlockEntity machine) {
        for (RelativeSide side : RelativeSide.values()) {
            machine.sideConfig().set(TransferKind.ENERGY, side, IoMode.BOTH);
        }
        machine.invalidateCapabilitiesOnSideChange();
    }

    static int count(GameTestHelper helper, BlockPos pos, Item item) {
        if (!(helper.getBlockEntity(pos) instanceof Container container)) {
            throw new GameTestAssertException("no container at " + pos);
        }
        int found = 0;
        for (int slot = 0; slot < container.getContainerSize(); slot++) {
            ItemStack stack = container.getItem(slot);
            if (stack.is(item)) {
                found += stack.getCount();
            }
        }
        return found;
    }
}
