package dev.symo.actualgenerators.gametest;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.item.ConfigCardItem;
import dev.symo.actualgenerators.logistics.LinkNetworkManager;
import dev.symo.actualgenerators.logistics.LogicPadBlock;
import dev.symo.actualgenerators.logistics.LogicPadBlockEntity;
import dev.symo.actualgenerators.logistics.PadAction;
import dev.symo.actualgenerators.logistics.PadChannel;
import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.logistics.PadLook;
import dev.symo.actualgenerators.logistics.PadLook.Corners;
import dev.symo.actualgenerators.logistics.PadOverlayLayout;
import dev.symo.actualgenerators.machine.RedstoneMode;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.menu.LogicPadMenu;
import dev.symo.actualgenerators.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static dev.symo.actualgenerators.gametest.LogicPadTests.NEAR;
import static dev.symo.actualgenerators.gametest.LogicPadTests.NEAR_PAD;
import static dev.symo.actualgenerators.gametest.LogicPadTests.SOURCE;
import static dev.symo.actualgenerators.gametest.LogicPadTests.SOURCE_PAD;
import static dev.symo.actualgenerators.gametest.LogicPadTests.barrel;
import static dev.symo.actualgenerators.gametest.LogicPadTests.face;
import static dev.symo.actualgenerators.gametest.LogicPadTests.manager;
import static dev.symo.actualgenerators.gametest.LogicPadTests.rightClick;
import static dev.symo.actualgenerators.gametest.LogicPadTests.testPlayer;

/**
 * What a placed pad shows of itself ({@link PadLook}): the channels it does something on share its
 * ring, and its corners say what it asks of redstone.
 *
 * <p>The look is drawn by a client and decided by the server, so the class of bug here is a look
 * a client was never told: every way a pad comes to do something else is pressed the way a player
 * presses it, and after each one every pad of the rig has told its clients what it now is.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class PadLookTests {
    private static final String PLATFORM = "platform";
    private static final BlockPos FAR = new BlockPos(4, 1, 1);
    private static final BlockPos FAR_PAD = new BlockPos(4, 1, 2);
    private static final List<BlockPos> PADS = List.of(SOURCE_PAD, NEAR_PAD, FAR_PAD);
    /** As far past the near pad as the first one is before it: a pad joining between them moves no centre. */
    private static final BlockPos BEYOND = new BlockPos(3, 1, 1);
    private static final BlockPos BEYOND_PAD = new BlockPos(3, 1, 2);
    private static final String ASSETS = "assets/" + ActualGenerators.MODID + "/";

    private PadLookTests() {
    }

    /**
     */
    @GameTest(template = PLATFORM)
    public static void whatAPadDoesIsToldToItsClientsAfterEveryChange(GameTestHelper helper) {
        barrel(helper, SOURCE);
        barrel(helper, NEAR);
        barrel(helper, FAR);
        LinkNetworkManager manager = manager(helper);
        ServerPlayer owner = testPlayer(helper, "look_owner");
        UUID network = manager.create("Looks", helper.getLevel().dimension(), owner);
        PadFace source = face(helper, SOURCE_PAD);
        PadFace near = face(helper, NEAR_PAD);
        PadFace far = face(helper, FAR_PAD);
        manager.join(source, network);
        manager.join(near, network);

        List<String> wrong = new ArrayList<>();
        LogicPadMenu menu = window(helper, owner, SOURCE_PAD);
        int channel = menu.activeChannel();
        TransferKind kind = menu.activeKind();
        int bit = 1 << channel;
        int carry = LogicPadMenu.BUTTON_CARRY_BASE + kind.ordinal();
        PadChannel link = source.link(channel, kind);
        look(wrong, helper, "a fresh pad on a network", source, 0, 0, Corners.NONE);

        // Out, and each thing it can ask of redstone.
        menu.clickMenuButton(owner, LogicPadMenu.BUTTON_EXTRACT);
        mode(menu, owner, link, PadAction.OUT, RedstoneMode.ALWAYS);
        look(wrong, helper, "Out on, ignoring redstone", source, bit, 0, Corners.NONE);
        mode(menu, owner, link, PadAction.OUT, RedstoneMode.WITH_SIGNAL);
        look(wrong, helper, "Out needing a signal", source, bit, 0, Corners.BRIGHT);
        mode(menu, owner, link, PadAction.OUT, RedstoneMode.WITHOUT_SIGNAL);
        look(wrong, helper, "Out needing no signal", source, bit, 0, Corners.DARK);

        // In beside it: the brighter of the two is worn, and an action that is off says nothing.
        menu.clickMenuButton(owner, LogicPadMenu.BUTTON_INSERT);
        mode(menu, owner, link, PadAction.IN, RedstoneMode.ALWAYS);
        look(wrong, helper, "In on too, ignoring redstone", source, bit, bit, Corners.DARK);
        mode(menu, owner, link, PadAction.IN, RedstoneMode.WITH_SIGNAL);
        look(wrong, helper, "In needing a signal beside Out needing none", source, bit, bit, Corners.BRIGHT);
        menu.clickMenuButton(owner, LogicPadMenu.BUTTON_INSERT);
        look(wrong, helper, "In off, still set to need a signal", source, bit, 0, Corners.DARK);
        menu.clickMenuButton(owner, LogicPadMenu.BUTTON_INSERT);
        mode(menu, owner, link, PadAction.IN, RedstoneMode.ALWAYS);
        look(wrong, helper, "In on again, ignoring redstone", source, bit, bit, Corners.DARK);

        // The pause is the corners of a pad that needs a signal, and nothing else about it.
        menu.clickMenuButton(owner, LogicPadMenu.BUTTON_PAUSE);
        look(wrong, helper, "paused", source, bit, bit, Corners.BRIGHT);
        menu.clickMenuButton(owner, LogicPadMenu.BUTTON_PAUSE);
        look(wrong, helper, "running again", source, bit, bit, Corners.DARK);

        // What the channel carries is the network's, switched from ANOTHER pad's window.
        LogicPadMenu other = window(helper, owner, NEAR_PAD);
        helper.assertTrue(other.activeChannel() == channel && other.activeKind() == kind,
                "the rig: the second pad's window opens on the first one's channel and kind");
        other.clickMenuButton(owner, carry);
        helper.assertTrue(!manager.channelCarries(network, channel, kind), "the rig: the carry box switched the kind off");
        look(wrong, helper, "the channel's kind switched off in another pad's window", source, 0, 0, Corners.NONE);
        other.clickMenuButton(owner, carry);
        helper.assertTrue(manager.channelCarries(network, channel, kind), "the rig: the carry box switched the kind on again");
        look(wrong, helper, "the channel's kind switched on again in another pad's window", source, bit, bit, Corners.DARK);

        // A second channel, and Push, which is sending as much as Out is.
        int second = channel == 5 ? 6 : 5;
        menu = window(helper, owner, SOURCE_PAD);
        menu.clickMenuButton(owner, LogicPadMenu.BUTTON_CHANNEL_BASE + second);
        PadChannel secondLink = source.link(second, menu.activeKind());
        menu.clickMenuButton(owner, LogicPadMenu.BUTTON_PUSH);
        mode(menu, owner, secondLink, PadAction.PUSH, RedstoneMode.ALWAYS);
        look(wrong, helper, "Push on a second channel", source, bit | 1 << second, bit, Corners.DARK);

        // A label: the second pad takes the first one's settings, and every later change with it.
        window(helper, owner, SOURCE_PAD).setLabel("looks", true);
        window(helper, owner, NEAR_PAD).setLabel("looks", false);
        look(wrong, helper, "a second pad given the first one's label", near, bit | 1 << second, bit, Corners.DARK);
        menu = window(helper, owner, SOURCE_PAD);
        menu.clickMenuButton(owner, LogicPadMenu.BUTTON_CHANNEL_BASE + channel);
        menu.clickMenuButton(owner, LogicPadMenu.BUTTON_INSERT);
        look(wrong, helper, "In off on the labelled pad", source, bit | 1 << second, 0, Corners.DARK);
        look(wrong, helper, "In off on the pad wearing its label", near, bit | 1 << second, 0, Corners.DARK);

        // A pad on no network yet looks like what it would do.
        LogicPadMenu apart = window(helper, owner, FAR_PAD);
        helper.assertTrue(apart.activeChannel() == channel && apart.activeKind() == kind,
                "the rig: the third pad's window opens on the first one's channel and kind");
        apart.clickMenuButton(owner, LogicPadMenu.BUTTON_INSERT);
        Corners farAsks = asks(far.link(channel, kind).redstoneMode(PadAction.IN));
        look(wrong, helper, "In on a pad on no network", far, 0, bit, farAsks);

        // A pad that joins brings a channel nobody uses its kind, and with it every pad its job there.
        other = window(helper, owner, NEAR_PAD);
        other.clickMenuButton(owner, LogicPadMenu.BUTTON_CHANNEL_BASE + channel);
        other.clickMenuButton(owner, carry);
        helper.assertTrue(!manager.channelCarries(network, channel, kind), "the rig: the kind is off before the third pad joins");
        look(wrong, helper, "the kind switched off under two labelled pads", source, 1 << second, 0, Corners.NONE);
        manager.join(far, network);
        helper.assertTrue(manager.channelCarries(network, channel, kind), "the rig: the joining pad brought its kind");
        look(wrong, helper, "a pad joined and brought the channel its kind", source, bit | 1 << second, 0, Corners.DARK);
        look(wrong, helper, "the pad that joined", far, 0, bit, farAsks);

        // Leaving: the pad keeps its settings and looks like what it would do.
        menu = window(helper, owner, SOURCE_PAD);
        menu.clickMenuButton(owner, LogicPadMenu.BUTTON_NETWORK_LEAVE);
        helper.assertTrue(!source.isLinked(), "the rig: the pad left its network");
        told(wrong, helper, "the first pad left the network");

        // A config card: copied off one pad and pasted on another (the paste is the answer the
        // card's question sends back, which lands in applyPad).
        owner.containerMenu = owner.inventoryMenu;
        // Within reach: a paste from farther off is refused.
        owner.setPos(helper.absoluteVec(new Vec3(2.5, 2.0, 2.5)));
        owner.setItemInHand(InteractionHand.MAIN_HAND, ModItems.CONFIG_CARD.toStack());
        rightClick(helper, owner, NEAR_PAD, true);
        ConfigCardItem.applyPad(owner, helper.absolutePos(SOURCE_PAD), Direction.NORTH, false);
        helper.assertTrue(source.isLinked(), "the rig: the card put the first pad back on the network");
        PadLook worn = PadLook.of(near);
        look(wrong, helper, "a card's settings used on a pad", source, worn.sends(), worn.receives(), worn.corners());

        if (!wrong.isEmpty()) {
            helper.fail(wrong.size() + " wrong of what a pad shows and what its clients were told: " + String.join("; ", wrong));
        }
        helper.succeed();
    }

    /**
     * A pad that joins brings a channel nobody uses its kind, and a pad already there does
     * something it did not do a moment ago, though nobody touched it. The pad that joins stands
     * midway between the two already on the network, so the network's centre stays where it is
     * and nothing else about the join sends the others to their clients.
     */
    @GameTest(template = PLATFORM)
    public static void aPadThatJoinsAndBringsAKindTellsThePadsAlreadyThere(GameTestHelper helper) {
        barrel(helper, SOURCE);
        barrel(helper, NEAR);
        barrel(helper, BEYOND);
        LinkNetworkManager manager = manager(helper);
        ServerPlayer owner = testPlayer(helper, "look_joins");
        UUID network = manager.create("Joins", helper.getLevel().dimension(), owner);
        PadFace first = face(helper, SOURCE_PAD);
        PadFace middle = face(helper, NEAR_PAD);
        PadFace last = face(helper, BEYOND_PAD);
        manager.join(first, network);
        manager.join(last, network);
        Vec3 centre = first.networkCenter();

        List<String> wrong = new ArrayList<>();
        List<PadFace> all = List.of(first, middle, last);
        LogicPadMenu menu = window(helper, owner, SOURCE_PAD);
        int channel = menu.activeChannel();
        TransferKind kind = menu.activeKind();
        menu.clickMenuButton(owner, LogicPadMenu.BUTTON_EXTRACT);
        mode(menu, owner, first.link(channel, kind), PadAction.OUT, RedstoneMode.ALWAYS);
        menu.clickMenuButton(owner, LogicPadMenu.BUTTON_CARRY_BASE + kind.ordinal());
        helper.assertTrue(!manager.channelCarries(network, channel, kind), "the rig: the channel carries nothing before the join");
        looks(wrong, "Out set on a channel that carries nothing", first, new PadLook(0, 0, Corners.NONE), all);

        LogicPadMenu apart = window(helper, owner, NEAR_PAD);
        helper.assertTrue(apart.activeChannel() == channel && apart.activeKind() == kind,
                "the rig: the joining pad's window opens on the first one's channel and kind");
        apart.clickMenuButton(owner, LogicPadMenu.BUTTON_INSERT);
        mode(apart, owner, middle.link(channel, kind), PadAction.IN, RedstoneMode.ALWAYS);
        manager.join(middle, network);
        helper.assertTrue(manager.channelCarries(network, channel, kind), "the rig: the joining pad brought its kind");
        helper.assertTrue(centre.equals(first.networkCenter()),
                "the rig: the join left the network's centre where it was, at " + centre + ", not " + first.networkCenter());
        looks(wrong, "a pad joined and brought the channel its kind", first, new PadLook(1 << channel, 0, Corners.NONE), all);
        looks(wrong, "the pad that joined", middle, new PadLook(0, 1 << channel, Corners.NONE), all);

        owner.containerMenu = owner.inventoryMenu;
        if (!wrong.isEmpty()) {
            helper.fail(wrong.size() + " wrong of what the pads show after one joined: " + String.join("; ", wrong));
        }
        helper.succeed();
    }

    /**
     * Nothing about a pad's look follows a redstone SIGNAL, only what the pad is set to, since a
     * texture that switched with every signal could cause lag: a redstone block set beside the pad
     * and taken away again, under every mode, changes no look and sends the pad's clients nothing.
     */
    @GameTest(template = PLATFORM)
    public static void aRedstoneSignalChangesNothingAboutHowAPadLooks(GameTestHelper helper) {
        barrel(helper, SOURCE);
        LinkNetworkManager manager = manager(helper);
        ServerPlayer owner = testPlayer(helper, "look_signal");
        PadFace source = face(helper, SOURCE_PAD);
        manager.join(source, manager.create("Signals", helper.getLevel().dimension(), owner));
        LogicPadMenu menu = window(helper, owner, SOURCE_PAD);
        PadChannel link = source.link(menu.activeChannel(), menu.activeKind());
        menu.clickMenuButton(owner, LogicPadMenu.BUTTON_EXTRACT);
        menu.clickMenuButton(owner, LogicPadMenu.BUTTON_INSERT);
        if (!(helper.getBlockEntity(SOURCE_PAD) instanceof LogicPadBlockEntity padBlock)) {
            throw new GameTestAssertException("no logic pad at " + SOURCE_PAD);
        }

        List<String> wrong = new ArrayList<>();
        BlockPos beside = SOURCE_PAD.above();
        for (RedstoneMode mode : RedstoneMode.values()) {
            mode(menu, owner, link, PadAction.OUT, mode);
            mode(menu, owner, link, PadAction.IN, mode);
            PadLook before = PadLook.of(source);
            // The very object: telling clients again makes a new one, whatever it says.
            PadLook told = source.toldLook();
            helper.setBlock(beside, Blocks.REDSTONE_BLOCK);
            helper.assertTrue(padBlock.isPowered(), "the rig: the pad hears the redstone block above it");
            signal(wrong, "a signal arriving, both actions set to " + mode, source, before, told);
            helper.setBlock(beside, Blocks.AIR);
            helper.assertTrue(!padBlock.isPowered(), "the rig: the pad hears the redstone block go");
            signal(wrong, "a signal ending, both actions set to " + mode, source, before, told);
        }
        owner.containerMenu = owner.inventoryMenu;
        if (!wrong.isEmpty()) {
            helper.fail(wrong.size() + " wrong of a pad's look under a redstone signal: " + String.join("; ", wrong));
        }
        helper.succeed();
    }

    private static void signal(List<String> wrong, String after, PadFace face, PadLook before, PadLook told) {
        if (!PadLook.of(face).equals(before)) {
            wrong.add(after + ": the pad looked like " + before + " and now like " + PadLook.of(face));
        }
        if (face.toldLook() != told) {
            wrong.add(after + ": the pad's clients were sent it again");
        }
    }

    /**
     * The ring's rule, over every set of channels a pad can be on: the channels share the
     * sixteen pieces, lowest first, clockwise from the top, no channel more than a piece ahead
     * of another; one channel has the whole ring and sixteen a piece each. And every part of
     * every face has a tint index of its own that says whose it is.
     */
    @GameTest(template = PLATFORM)
    public static void theChannelsAPadIsOnShareItsRing(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        for (int on = 1; on < 1 << PadFace.CHANNELS && wrong.size() < 8; on++) {
            PadLook look = new PadLook(on & 0x5555, on & 0xAAAA, Corners.NONE);
            int[] pieces = new int[PadFace.CHANNELS];
            int last = -1;
            boolean ordered = true;
            boolean worn = true;
            for (int wedge = 0; wedge < PadLook.WEDGES && worn; wedge++) {
                int channel = look.wedgeChannel(wedge);
                if (channel < 0 || channel >= PadFace.CHANNELS || (on & 1 << channel) == 0) {
                    wrong.add("channels " + Integer.toBinaryString(on) + ": piece " + wedge + " wears channel " + channel
                            + ", which the pad is not on");
                    worn = false;
                    continue;
                }
                pieces[channel]++;
                ordered &= channel >= last;
                last = channel;
            }
            if (!worn) {
                continue;
            }
            if (!ordered) {
                wrong.add("channels " + Integer.toBinaryString(on) + ": the pieces do not go round from the lowest channel up");
            }
            int least = Integer.MAX_VALUE;
            int most = 0;
            for (int channel = 0; channel < PadFace.CHANNELS; channel++) {
                if ((on & 1 << channel) != 0) {
                    least = Math.min(least, pieces[channel]);
                    most = Math.max(most, pieces[channel]);
                }
            }
            if (least < 1 || most - least > 1) {
                wrong.add("channels " + Integer.toBinaryString(on) + ": one channel has " + least + " pieces of the ring and another " + most);
            }
        }
        PadLook all = new PadLook(0xFFFF, 0, Corners.NONE);
        for (int wedge = 0; wedge < PadLook.WEDGES; wedge++) {
            if (all.wedgeChannel(wedge) != wedge) {
                wrong.add("on all sixteen channels piece " + wedge + " wears channel " + all.wedgeChannel(wedge));
            }
            if (PadLook.NONE.wedgeChannel(wedge) != -1) {
                wrong.add("on no channel piece " + wedge + " wears channel " + PadLook.NONE.wedgeChannel(wedge));
            }
        }
        // A pad that does nothing is the plain plate, and no two channels wear one colour.
        for (int part = 0; part < PadLook.PARTS; part++) {
            if (PadLook.NONE.tint(part) != PadLook.PLATE) {
                wrong.add("part " + part + " of a pad that does nothing is tinted " + Integer.toHexString(PadLook.NONE.tint(part)));
            }
        }
        Set<Integer> colours = new HashSet<>();
        for (int channel = 0; channel < PadFace.CHANNELS; channel++) {
            int colour = new PadLook(1 << channel, 0, Corners.NONE).tint(0);
            if (colour == PadLook.PLATE || !colours.add(colour)) {
                wrong.add("channel " + channel + "'s ring is " + Integer.toHexString(colour) + ", the plate's colour or another channel's");
            }
        }
        if (new PadLook(0, 0, Corners.BRIGHT).tint(PadLook.CORNERS_PART) != PadLook.NEEDS_SIGNAL
                || new PadLook(0, 0, Corners.DARK).tint(PadLook.CORNERS_PART) != PadLook.NEEDS_NONE) {
            wrong.add("the corners are not tinted bright for a pad that needs a signal and dark for one that needs none");
        }
        // The wire, and the tint indexes.
        for (Corners corners : Corners.values()) {
            PadLook look = new PadLook(0x8421, 0x1248, corners);
            if (!PadLook.unpacked(look.packed()).equals(look)) {
                wrong.add(look + " comes off the wire as " + PadLook.unpacked(look.packed()));
            }
        }
        Set<Integer> indexes = new HashSet<>();
        for (Direction facing : Direction.values()) {
            for (int part = 0; part < PadLook.PARTS; part++) {
                int index = PadLook.tintIndex(facing, part);
                if (index == 0 || !indexes.add(index) || PadLook.faceOf(index) != facing || PadLook.partOf(index) != part) {
                    wrong.add("part " + part + " of the " + facing + " pad has tint index " + index + ", read back as part "
                            + PadLook.partOf(index) + " of " + PadLook.faceOf(index));
                }
            }
        }
        for (int index = -2; index < 400; index++) {
            if (!indexes.contains(index) && PadLook.faceOf(index) != null) {
                wrong.add("tint index " + index + " is no part's and is read as the " + PadLook.faceOf(index) + " pad's");
            }
        }
        if (!wrong.isEmpty()) {
            helper.fail(wrong.size() + " wrong of the ring's rule and the tint indexes: "
                    + String.join("; ", wrong.subList(0, Math.min(wrong.size(), 12))));
        }
        helper.succeed();
    }

    /**
     * The files the look is drawn from are the ones it is worked out for: every part has its
     * texture, a grey mask no other part shares a pixel with; tinted the plate's colour a part is
     * the placed pad's own texture underneath, so a pad that does nothing shows no part; and each
     * face's model tints each part with the index that says that face and that part.
     */
    @GameTest(template = PLATFORM)
    public static void thePadsTexturesAndModelsAreTheOnesItsLookTints(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        BufferedImage off = image("textures/block/logic_pad_off.png");
        Map<Integer, String> holder = new HashMap<>();
        for (int part = 0; part < PadLook.PARTS; part++) {
            String name = PadLook.texture(part);
            BufferedImage mask = image("textures/block/" + name + ".png");
            if (mask.getWidth() != off.getWidth() || mask.getHeight() != off.getHeight()) {
                wrong.add(name + " is not the size of the pad's texture");
                continue;
            }
            int pixels = 0;
            for (int y = 0; y < mask.getHeight(); y++) {
                for (int x = 0; x < mask.getWidth(); x++) {
                    int argb = mask.getRGB(x, y);
                    int alpha = argb >>> 24;
                    if (alpha == 0) {
                        continue;
                    }
                    pixels++;
                    int grey = argb & 0xFF;
                    if (alpha != 255 || (argb >> 16 & 0xFF) != grey || (argb >> 8 & 0xFF) != grey) {
                        wrong.add(name + " at " + x + "," + y + " is " + Integer.toHexString(argb) + ", not an opaque grey");
                        continue;
                    }
                    String other = holder.put(y * mask.getWidth() + x, name);
                    if (other != null) {
                        wrong.add(name + " and " + other + " both hold the pixel " + x + "," + y);
                    }
                    int under = off.getRGB(x, y);
                    for (int shift = 0; shift <= 16; shift += 8) {
                        int tinted = Math.round((PadLook.PLATE >> shift & 0xFF) * grey / 255.0F);
                        if (under >>> 24 != 255 || Math.abs((under >> shift & 0xFF) - tinted) > 1) {
                            wrong.add(name + " at " + x + "," + y + " tinted the plate's colour is not the pixel of logic_pad_off under it ("
                                    + Integer.toHexString(under) + ")");
                            break;
                        }
                    }
                }
            }
            if (pixels == 0) {
                wrong.add(name + " holds no pixel");
            }
        }

        JsonObject states = json("blockstates/logic_pad.json");
        Set<Direction> stated = EnumSet.noneOf(Direction.class);
        for (JsonElement each : states.getAsJsonArray("multipart")) {
            JsonObject when = each.getAsJsonObject().getAsJsonObject("when");
            String model = each.getAsJsonObject().getAsJsonObject("apply").get("model").getAsString();
            for (Direction facing : Direction.values()) {
                if (when.has(LogicPadBlock.FACE_PROPERTIES.get(facing).getName())) {
                    stated.add(facing);
                    if (!model.equals(ActualGenerators.MODID + ":block/logic_pad_" + facing.getSerializedName())) {
                        wrong.add("the " + facing + " pad is drawn with the model " + model);
                    }
                }
            }
        }
        if (stated.size() != Direction.values().length) {
            wrong.add("the block state draws a pad on " + stated + " only");
        }
        for (Direction facing : Direction.values()) {
            String name = "logic_pad_" + facing.getSerializedName();
            JsonObject model = json("models/block/" + name + ".json");
            JsonObject textures = model.getAsJsonObject("textures");
            if (!"minecraft:cutout".equals(model.has("render_type") ? model.get("render_type").getAsString() : null)) {
                wrong.add(name + " is not drawn cut out, so a part's empty pixels would cover the plate");
            }
            if (!(ActualGenerators.MODID + ":block/logic_pad_off").equals(textures.get("pad").getAsString())) {
                wrong.add(name + "'s plate is " + textures.get("pad").getAsString());
            }
            Set<Integer> parts = new HashSet<>();
            for (JsonElement each : model.getAsJsonArray("elements")) {
                JsonObject faces = each.getAsJsonObject().getAsJsonObject("faces");
                for (Map.Entry<String, JsonElement> side : faces.entrySet()) {
                    JsonObject drawn = side.getValue().getAsJsonObject();
                    String key = drawn.get("texture").getAsString().substring(1);
                    if (key.equals("pad")) {
                        if (drawn.has("tintindex")) {
                            wrong.add(name + " tints its plate");
                        }
                        continue;
                    }
                    int index = drawn.has("tintindex") ? drawn.get("tintindex").getAsInt() : -1;
                    Direction whose = PadLook.faceOf(index);
                    int part = whose == facing ? PadLook.partOf(index) : -1;
                    String texture = textures.has(key) ? textures.get(key).getAsString() : "";
                    if (part < 0 || !texture.equals(ActualGenerators.MODID + ":block/" + PadLook.texture(part)) || !parts.add(part)) {
                        wrong.add(name + " draws " + texture + " with tint index " + index + ", which is part "
                                + (whose == null ? "of nothing" : PadLook.partOf(index) + " of the " + whose + " pad"));
                    }
                    if (!side.getKey().equals("south")) {
                        wrong.add(name + " draws a part on its " + side.getKey() + " side, which is not the one seen");
                    }
                }
            }
            if (parts.size() != PadLook.PARTS) {
                wrong.add(name + " draws " + parts.size() + " of the " + PadLook.PARTS + " parts");
            }
        }
        if (!wrong.isEmpty()) {
            helper.fail(wrong.size() + " wrong of the pad's textures and models: "
                    + String.join("; ", wrong.subList(0, Math.min(wrong.size(), 12))));
        }
        helper.succeed();
    }

    /**
     * The pad in a hand is the pad on a block: its item wears the placed pad's texture with the
     * ring in the first channel's colour, pixel for pixel what the model's tint makes of the
     * ring's parts, and the item's model lays that texture on the plate. It once wore a ring in
     * the mod's blue, which no placed pad shows.
     */
    @GameTest(template = PLATFORM)
    public static void thePadInAHandLooksLikeAPadOnItsFirstChannel(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        BufferedImage off = image("textures/block/logic_pad_off.png");
        BufferedImage hand = image("textures/block/logic_pad.png");
        if (hand.getWidth() != off.getWidth() || hand.getHeight() != off.getHeight()) {
            throw new GameTestAssertException("the pad in a hand is not the size of the placed pad's texture");
        }
        int ring = PadLook.ringColour(0);
        int[] placed = new int[off.getWidth() * off.getHeight()];
        for (int y = 0; y < off.getHeight(); y++) {
            for (int x = 0; x < off.getWidth(); x++) {
                placed[y * off.getWidth() + x] = off.getRGB(x, y);
            }
        }
        int ringPixels = 0;
        for (int part = 0; part < PadLook.CORNERS_PART; part++) {
            BufferedImage mask = image("textures/block/" + PadLook.texture(part) + ".png");
            for (int y = 0; y < mask.getHeight(); y++) {
                for (int x = 0; x < mask.getWidth(); x++) {
                    int argb = mask.getRGB(x, y);
                    if (argb >>> 24 == 0) {
                        continue;
                    }
                    ringPixels++;
                    int tinted = 0xFF000000;
                    for (int shift = 0; shift <= 16; shift += 8) {
                        tinted |= Math.round((ring >> shift & 0xFF) * (argb & 0xFF) / 255.0F) << shift;
                    }
                    placed[y * off.getWidth() + x] = tinted;
                }
            }
        }
        if (ringPixels == 0) {
            wrong.add("the ring's parts hold no pixel");
        }
        for (int y = 0; y < hand.getHeight(); y++) {
            for (int x = 0; x < hand.getWidth(); x++) {
                int is = hand.getRGB(x, y);
                int shown = placed[y * off.getWidth() + x];
                boolean same = is >>> 24 == shown >>> 24;
                for (int shift = 0; shift <= 16; shift += 8) {
                    same &= Math.abs((is >> shift & 0xFF) - (shown >> shift & 0xFF)) <= 1;
                }
                if (!same) {
                    wrong.add("the pad in a hand is " + Integer.toHexString(is) + " at " + x + "," + y
                            + ", and a placed pad on its first channel is " + Integer.toHexString(shown) + " there");
                }
            }
        }
        JsonObject model = json("models/block/logic_pad_item.json");
        String texture = model.getAsJsonObject("textures").get("pad").getAsString();
        if (!(ActualGenerators.MODID + ":block/logic_pad").equals(texture)) {
            wrong.add("the item's plate wears " + texture);
        }
        // The sides of the plate, two pixels wide, show the plate's rim and nothing of the ring.
        JsonObject faces = model.getAsJsonArray("elements").get(0).getAsJsonObject().getAsJsonObject("faces");
        for (Direction side : List.of(Direction.UP, Direction.DOWN, Direction.EAST, Direction.WEST)) {
            JsonArray uv = faces.getAsJsonObject(side.getSerializedName()).getAsJsonArray("uv");
            if (uv == null || uv.get(2).getAsInt() > 2 && uv.get(3).getAsInt() > 2) {
                wrong.add("the " + side.getSerializedName() + " side of the item reads the ring: " + uv);
            }
        }
        String parent = json("models/item/logic_pad.json").get("parent").getAsString();
        if (!(ActualGenerators.MODID + ":block/logic_pad_item").equals(parent)) {
            wrong.add("the item is drawn with the model " + parent);
        }
        if (!wrong.isEmpty()) {
            helper.fail(wrong.size() + " wrong of the pad in a hand: "
                    + String.join("; ", wrong.subList(0, Math.min(wrong.size(), 6))));
        }
        helper.succeed();
    }

    // ------------------------------------------------------------------ helpers

    /** What the corners show for each thing an action can ask of redstone; written here, not read off the code. */
    private static Corners asks(RedstoneMode mode) {
        return switch (mode) {
            case ALWAYS -> Corners.NONE;
            case WITHOUT_SIGNAL -> Corners.DARK;
            case WITH_SIGNAL -> Corners.BRIGHT;
        };
    }

    /** One reading: the pad looks like this, and every pad of the rig has told its clients what it is. */
    private static void look(List<String> wrong, GameTestHelper helper, String after, PadFace face, int sends, int receives,
                             Corners corners) {
        List<PadFace> all = new ArrayList<>();
        for (BlockPos pad : PADS) {
            all.add(face(helper, pad));
        }
        looks(wrong, after, face, new PadLook(sends, receives, corners), all);
    }

    private static void looks(List<String> wrong, String after, PadFace face, PadLook want, List<PadFace> all) {
        PadLook is = PadLook.of(face);
        if (!want.equals(is)) {
            wrong.add(after + ": the pad looks like " + is + ", not " + want);
        }
        told(wrong, after, all);
    }

    /**
     * Every pad of the rig looks the way its clients were last told. A pad nobody was told about
     * since it was set down is the pad of its first packet: one that does nothing.
     */
    private static void told(List<String> wrong, GameTestHelper helper, String after) {
        List<PadFace> all = new ArrayList<>();
        for (BlockPos pad : PADS) {
            all.add(face(helper, pad));
        }
        told(wrong, after, all);
    }

    private static void told(List<String> wrong, String after, List<PadFace> all) {
        for (PadFace face : all) {
            PadLook is = PadLook.of(face);
            PadLook told = face.toldLook();
            if (!is.equals(told == null ? PadLook.NONE : told)) {
                wrong.add(after + ": the " + face.direction().getName() + " pad at " + face.ref().at().pos().toShortString()
                        + " looks like " + is + " and its clients were told " + told);
            }
        }
    }

    /** Presses an action's redstone button until it is set to this mode, as a player cycles it. */
    private static void mode(LogicPadMenu menu, ServerPlayer player, PadChannel link, PadAction action, RedstoneMode mode) {
        for (int press = 0; press < RedstoneMode.values().length && link.redstoneMode(action) != mode; press++) {
            menu.clickMenuButton(player, LogicPadMenu.BUTTON_REDSTONE_BASE + action.ordinal() * 2);
        }
        if (link.redstoneMode(action) != mode) {
            throw new GameTestAssertException("the rig: " + action + "'s redstone button never reached " + mode);
        }
    }

    private static LogicPadMenu window(GameTestHelper helper, ServerPlayer player, BlockPos pos) {
        return window(helper, player, pos, Direction.NORTH);
    }

    private static LogicPadMenu window(GameTestHelper helper, ServerPlayer player, BlockPos pos, Direction facing) {
        if (!(helper.getBlockEntity(pos) instanceof LogicPadBlockEntity padBlock)) {
            throw new GameTestAssertException("no logic pad at " + pos);
        }
        LogicPadMenu menu = new LogicPadMenu(1, player.getInventory(), padBlock, facing);
        player.containerMenu = menu;
        return menu;
    }

    static BufferedImage image(String path) {
        try (InputStream stream = open(path)) {
            BufferedImage image = ImageIO.read(stream);
            if (image == null) {
                throw new GameTestAssertException(path + " is not a picture");
            }
            return image;
        } catch (IOException failed) {
            throw new GameTestAssertException("cannot read " + path + ": " + failed);
        }
    }

    static JsonObject json(String path) {
        try (InputStream stream = open(path)) {
            return JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (IOException | RuntimeException failed) {
            if (failed instanceof GameTestAssertException own) {
                throw own;
            }
            throw new GameTestAssertException("cannot read " + path + ": " + failed);
        }
    }

    /** A file of the mod's assets, from the mod's own file and else off the classpath. */
    static InputStream open(String path) throws IOException {
        var mod = ModList.get().getModFileById(ActualGenerators.MODID);
        if (mod != null && mod.getFile() != null) {
            Path found = mod.getFile().findResource(ASSETS + path);
            if (Files.isRegularFile(found)) {
                return Files.newInputStream(found);
            }
        }
        InputStream stream = PadLookTests.class.getResourceAsStream("/" + ASSETS + path);
        if (stream == null) {
            throw new GameTestAssertException("the mod has no " + ASSETS + path);
        }
        return stream;
    }

    /**
     * The lines a held Linking Tool writes for a pad (the network's name, the triangles, the
     * label) stand clear of the plate they describe: for every way a pad faces and one to three
     * lines, each line is wholly above the plate or wholly below it, the lines are in their order
     * a line apart, none stands in the block the pad is on, and a wall pad's stand out in front
     * of it. They once stood at the plate's middle, a third of a block out, too close to the pad
     * to be read well.
     */
    @GameTest(template = PLATFORM)
    public static void theLinesTheLinkingToolWritesStandClearOfThePlate(GameTestHelper helper) {
        BlockPos at = helper.absolutePos(SOURCE_PAD);
        double slack = 1.0e-6;
        int measured = 0;
        for (Direction host : Direction.values()) {
            AABB plate = LogicPadBlock.shape(host).bounds().move(at);
            Vec3 middle = plate.getCenter();
            for (int count = 1; count <= 3; count++) {
                Vec3 above = null;
                for (int index = 0; index < count; index++) {
                    Vec3 top = PadOverlayLayout.line(plate, host, index, count);
                    double bottom = top.y - PadOverlayLayout.LINE_HEIGHT;
                    String which = "line " + (index + 1) + " of " + count + " of a pad on the block to its " + host.getName();
                    helper.assertTrue(bottom >= plate.maxY - slack || top.y <= plate.minY + slack,
                            which + " stands across the plate: from " + bottom + " to " + top.y + ", the plate from "
                                    + plate.minY + " to " + plate.maxY);
                    helper.assertTrue(!BlockPos.containing(top).equals(at.relative(host))
                                    && !BlockPos.containing(top.x, bottom, top.z).equals(at.relative(host)),
                            which + " stands in the block the pad is on, at " + top);
                    helper.assertTrue(top.distanceTo(middle) <= 1.5, which + " is " + top.distanceTo(middle)
                            + " from its plate, too far to read as this pad's");
                    if (host.getAxis().isHorizontal()) {
                        double out = (top.x - middle.x) * -host.getStepX() + (top.z - middle.z) * -host.getStepZ();
                        helper.assertTrue(out >= 0.5 - slack, which + " stands " + out
                                + " in front of the plate, under half a block");
                    }
                    if (above != null) {
                        helper.assertTrue(Math.abs(above.y - top.y - PadOverlayLayout.LINE) <= slack
                                        && PadOverlayLayout.LINE >= PadOverlayLayout.LINE_HEIGHT,
                                which + " is " + (above.y - top.y) + " under the line before it, a line being "
                                        + PadOverlayLayout.LINE_HEIGHT + " high");
                    }
                    above = top;
                    measured++;
                }
            }
        }
        helper.assertValueEqual(measured, 36, "lines measured, six facings by one, two and three lines");
        helper.succeed();
    }
}
