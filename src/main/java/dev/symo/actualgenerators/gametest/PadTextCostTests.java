package dev.symo.actualgenerators.gametest;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.item.ConfigCardItem;
import dev.symo.actualgenerators.item.FilterItem;
import dev.symo.actualgenerators.logistics.FilterContents;
import dev.symo.actualgenerators.logistics.LinkNetworkManager;
import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.logistics.PadSnapshot;
import dev.symo.actualgenerators.menu.LogicPadMenu;
import dev.symo.actualgenerators.menu.WindowAnswer;
import dev.symo.actualgenerators.network.ClientTag;
import dev.symo.actualgenerators.network.FromClient;
import dev.symo.actualgenerators.network.ImportPadConfigPayload;
import dev.symo.actualgenerators.registry.ModDataComponents;
import dev.symo.actualgenerators.registry.ModItems;
import io.netty.buffer.Unpooled;
import io.netty.handler.codec.DecoderException;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.connection.ConnectionType;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * What a pad's settings may cost the server: a client can write any text into its clipboard and any card can hold the dearest
 * Filters there are. They are read once however many pads they go on, and a text past what a pad comes to is not read.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class PadTextCostTests {
    private static final String PLATFORM = "platform";
    /** Five pads side by side on a wall, a paste goes from one to the next. */
    private static final List<BlockPos> WALL = List.of(new BlockPos(0, 2, 2), new BlockPos(1, 2, 2), new BlockPos(2, 2, 2),
            new BlockPos(3, 2, 2), new BlockPos(4, 2, 2));
    /** Out of the reach of that paste. */
    private static final BlockPos ALONE = new BlockPos(2, 1, 4);

    private PadTextCostTests() {
    }

    // ------------------------------------------------------------------ a card over many pads

    /** The Filters on a card are read once a paste: all the pads hold the very same list. Mutation: a pad is handed no {@code Parts}. */
    @GameTest(template = PLATFORM)
    public static void aCardsFiltersAreReadOnceForAllPadsOfAPaste(GameTestHelper helper) {
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        PadFace source = alone(helper, Items.PAPER);
        PadSnapshot card = PadSnapshot.of(source);
        List<PadFace> wall = wall(helper);
        paste(helper, player, card);
        oneList(helper, wall, Items.PAPER, "a card's Filter was read anew for every pad it was pasted on");
        helper.succeed();
    }

    /**
     * And the Filters of a label, where the card brings the pads onto a network that knows it already: there the label's settings
     * go on the pad after the card's. Mutation: {@code adoptLabel} hands on no {@code Parts}.
     */
    @GameTest(template = PLATFORM)
    public static void aLabelsFiltersAreReadOnceForAllPadsAPasteBringsOn(GameTestHelper helper) {
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        LinkNetworkManager manager = LogicPadTests.manager(helper);
        UUID network = manager.create("Pasted", helper.getLevel().dimension(), player);
        PadFace source = alone(helper, Items.PAPER);
        source.setLabel("wall");
        manager.join(source, network, player);
        PadSnapshot card = PadSnapshot.of(source);
        // The label is changed after the card was copied.
        FilterItem.setContents(source.filterHandler().getStackInSlot(0), only(Items.STICK));
        manager.publish(source, null);
        List<PadFace> wall = wall(helper);
        paste(helper, player, card);
        helper.assertTrue(wall.stream().allMatch(pad -> network.equals(pad.networkId()) && pad.label().equals("wall")), "the rig: the paste brought them on");
        oneList(helper, wall, Items.STICK, "a label's Filter was read anew for every pad a paste brought onto its network");
        // Read once is not read for good: the label that changes again is read again.
        FilterItem.setContents(source.filterHandler().getStackInSlot(0), only(Items.BONE));
        manager.publish(source, null);
        for (PadFace pad : wall) {
            manager.leave(pad);
        }
        paste(helper, player, card);
        oneList(helper, wall, Items.BONE, "the label's Filter was read anew the second time");
        for (PadFace pad : wall) {
            manager.leave(pad);
        }
        manager.leave(source);
        manager.delete(network, player);
        helper.succeed();
    }

    /**
     * Whether a pad has its label's settings already is asked of every pad a paste brings on, and its Filters are not written down
     * for that: with the dearest there are, 256 pads took a second. Held against what writing them down takes, here and now, each
     * the best of three, so that a pause of the machine this runs on is nobody's fault.
     * Mutation: {@code adoptLabel} compares with {@code labelOf}.
     */
    @GameTest(template = "field")
    public static void aPasteOntoALabelsNetworkWritesNoFiltersDown(GameTestHelper helper) {
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        LinkNetworkManager manager = LogicPadTests.manager(helper);
        UUID network = manager.create("Dear", helper.getLevel().dimension(), player);
        PadFace source = alone(helper, null);
        FilterContents dear = new FilterContents(BuiltInRegistries.ITEM.stream().filter(item -> item != Items.AIR).limit(270)
                .map(item -> FilterContents.Entry.ofItem(new ItemStack(item))).toList());
        for (int slot = 0; slot < 8; slot++) {
            ItemStack filter = ModItems.FILTER.toStack();
            FilterItem.setContents(filter, dear);
            source.filterHandler().setStackInSlot(slot, filter);
        }
        source.setLabel("dear");
        manager.join(source, network, player);
        List<PadFace> pads = new ArrayList<>();
        BlockPos middle = new BlockPos(10, 10, 9);
        for (BlockPos at : BlockPos.betweenClosed(middle.offset(-4, -4, 0), middle.offset(5, 5, 0))) {
            helper.setBlock(at.north(), Blocks.STONE);
            LogicPadTests.pad(helper, at, Direction.NORTH);
            PadFace pad = LogicPadTests.face(helper, at);
            for (int slot = 0; slot < 8; slot++) {
                pad.filterHandler().setStackInSlot(slot, ModItems.FILTER.toStack());
            }
            pads.add(pad);
        }
        long pasted = Long.MAX_VALUE;
        long written = Long.MAX_VALUE;
        for (int round = 0; round < 3; round++) {
            long before = System.nanoTime();
            paste(helper, player, PadSnapshot.of(source), middle);
            pasted = Math.min(pasted, System.nanoTime() - before);
            helper.assertTrue(pads.stream().allMatch(pad -> network.equals(pad.networkId()) && FilterItem.contents(pad.filterHandler().getStackInSlot(7)).equals(dear)),
                    "the rig: the paste reached all " + pads.size());
            before = System.nanoTime();
            for (PadFace pad : pads) {
                PadSnapshot.labelOf(pad);
            }
            written = Math.min(written, System.nanoTime() - before);
            // Off the network again, so that the next paste asks all of it anew.
            for (PadFace pad : pads) {
                manager.leave(pad);
            }
        }
        manager.leave(source);
        manager.delete(network, player);
        ActualGenerators.LOGGER.info("[perf] a paste of 8 Filters of 270 entries onto {} pads and a network that knows their label: {} us; to write down what they have: {} us",
                pads.size(), pasted / 1000, written / 1000);
        helper.assertTrue(pasted < written / 2, "a paste onto " + pads.size() + " pads took " + pasted / 1_000_000 + " ms, as long as to write all their Filters down: "
                + written / 1_000_000 + " ms");
        helper.succeed();
    }

    // ------------------------------------------------------------------ a text of a client's own making

    /** Longer than any Export gives out, and it is not even read. Mutation: {@code LONGEST_TEXT} is four times as much. */
    @GameTest(template = PLATFORM)
    public static void aTextLongerThanAnyExportIsNotRead(GameTestHelper helper) {
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        PadFace pad = alone(helper, null);
        LogicPadMenu window = window(helper, player);
        window.importText(padded(PadSnapshot.LONGEST_TEXT, "exactly"));
        helper.assertValueEqual(window.answer(), WindowAnswer.IMPORTED, "what the window says to the longest text there is");
        helper.assertValueEqual(pad.label(), "exactly", "the label that text brought");
        String over = padded(1 << 19, "over");
        window.importText(over);
        helper.assertTrue(pad.label().equals("exactly") && window.answer() == WindowAnswer.IMPORT_BAD,
                "a text of " + over.length() + " characters was read: the pad is called " + pad.label() + " and the window says " + window.answer());
        // And as a packet, which a client can fill by hand.
        RegistryFriendlyByteBuf sent = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess(), ConnectionType.NEOFORGE);
        sent.writeVarInt(window.containerId);
        sent.writeUtf(over, over.length());
        String read = "nothing";
        try {
            read = ImportPadConfigPayload.STREAM_CODEC.decode(sent).text().length() + " characters";
        } catch (DecoderException refused) {
            // What is meant to happen: the game lets nobody stay who sends that.
        } finally {
            sent.release();
        }
        helper.assertValueEqual(read, "nothing", "what the server reads out of a packet with a text of " + over.length() + " characters");
        helper.succeed();
    }

    /**
     * A short text can say a great deal: fifteen thousand entries on one Filter, which would be cut to what a Filter holds after
     * each was read. It is weighed before that. Mutation: {@code asSentByAClient} of every text.
     */
    @GameTest(template = PLATFORM)
    public static void aTextThatWeighsTooMuchIsRefusedBeforeItsFiltersAreRead(GameTestHelper helper) {
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        PadFace pad = alone(helper, null);
        StringBuilder text = new StringBuilder("{Channels:[],Label:\"heavy\",Filters:[{Slot:0,Filter:{version:3,entries:[");
        while (text.length() < PadSnapshot.LONGEST_TEXT - 64) {
            text.append("{chemical:\"a:b\"},");
        }
        text.append("{chemical:\"a:b\"}]}}]}");
        helper.assertTrue(text.length() <= PadSnapshot.LONGEST_TEXT && !weighsLittle(text.toString()), "the rig: a text that may be sent and says more than a client reads");
        LogicPadMenu window = window(helper, player);
        window.importText(text.toString());
        helper.assertTrue(pad.label().isEmpty() && window.answer() == WindowAnswer.TOO_BIG,
                "a text of " + text.length() + " characters that says far more than a card holds was read to its end: the pad is called \"" + pad.label()
                        + "\" and the window says " + window.answer());
        helper.succeed();
    }

    /** A text names a Filter for every slot a pad has, and what it says past those is not read. Mutation: every one is. */
    @GameTest(template = PLATFORM)
    public static void aTextsFiltersAreReadUpToAsManyAsAPadHas(GameTestHelper helper) {
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        PadFace pad = alone(helper, null);
        pad.filterHandler().setStackInSlot(0, ModItems.FILTER.toStack());
        pad.filterHandler().setStackInSlot(1, ModItems.FILTER.toStack());
        String filter = "{Slot:%d,Filter:{version:3,entries:[{chemical:\"a:b\"}]}}";
        List<String> filters = new ArrayList<>();
        for (int count = 0; count < PadFace.FILTER_SLOTS; count++) {
            filters.add(filter.formatted(1));
        }
        filters.add(filter.formatted(0));
        LogicPadMenu window = window(helper, player);
        window.importText("{Channels:[],Label:\"many\",Filters:[" + String.join(",", filters) + "]}");
        helper.assertValueEqual(pad.label(), "many", "the label of the pad the text was for");
        helper.assertTrue(!FilterItem.contents(pad.filterHandler().getStackInSlot(1)).isBlank(), "the rig: a Filter such a text names is set");
        helper.assertTrue(FilterItem.contents(pad.filterHandler().getStackInSlot(0)).isBlank(),
                "Filter number " + filters.size() + " of a text was read, and a pad has " + PadFace.FILTER_SLOTS);
        helper.succeed();
    }

    // ------------------------------------------------------------------ the rig

    private static boolean weighsLittle(String text) {
        try {
            return ClientTag.fits(FromClient.read(text));
        } catch (CommandSyntaxException broken) {
            return true;
        }
    }

    /** Settings that say nothing but a label, as long as this. */
    private static String padded(int length, String label) {
        String text = "{Channels:[],Label:\"" + label + "\",More:\"";
        return text + "x".repeat(length - text.length() - 2) + "\"}";
    }

    private static LogicPadMenu window(GameTestHelper helper, ServerPlayer player) {
        player.setPos(Vec3.atCenterOf(helper.absolutePos(ALONE.above())));
        LogicPadTests.rightClick(helper, player, ALONE, false);
        return LogicPadTests.padWindow(helper, player);
    }

    private static FilterContents only(Item item) {
        return FilterContents.EMPTY.add(FilterContents.Entry.ofItem(new ItemStack(item)));
    }

    /** A pad by itself, with a Filter for this in its first slot. */
    private static PadFace alone(GameTestHelper helper, @Nullable Item item) {
        helper.setBlock(ALONE.north(), Blocks.STONE);
        LogicPadTests.pad(helper, ALONE, Direction.NORTH);
        PadFace pad = LogicPadTests.face(helper, ALONE);
        if (item != null) {
            ItemStack filter = ModItems.FILTER.toStack();
            FilterItem.setContents(filter, only(item));
            pad.filterHandler().setStackInSlot(0, filter);
        }
        return pad;
    }

    private static List<PadFace> wall(GameTestHelper helper) {
        List<PadFace> pads = new ArrayList<>();
        for (BlockPos at : WALL) {
            helper.setBlock(at.north(), Blocks.STONE);
            LogicPadTests.pad(helper, at, Direction.NORTH);
            PadFace pad = LogicPadTests.face(helper, at);
            pad.filterHandler().setStackInSlot(0, ModItems.FILTER.toStack());
            pads.add(pad);
        }
        return pads;
    }

    private static void paste(GameTestHelper helper, ServerPlayer player, PadSnapshot settings) {
        paste(helper, player, settings, WALL.get(2));
    }

    private static void paste(GameTestHelper helper, ServerPlayer player, PadSnapshot settings, BlockPos at) {
        player.setPos(Vec3.atCenterOf(helper.absolutePos(at.south())));
        ItemStack card = ModItems.CONFIG_CARD.toStack();
        card.set(ModDataComponents.PAD_CONFIG.get(), settings);
        player.setItemInHand(InteractionHand.MAIN_HAND, card);
        ConfigCardItem.applyPad(player, helper.absolutePos(at), Direction.NORTH, true);
    }

    private static List<FilterContents> contents(List<PadFace> pads) {
        return pads.stream().map(pad -> FilterItem.contents(pad.filterHandler().getStackInSlot(0))).toList();
    }

    /** That all of them have a Filter for this, and one and the same list in it. */
    private static void oneList(GameTestHelper helper, List<PadFace> pads, Item item, String otherwise) {
        List<FilterContents> held = contents(pads);
        helper.assertTrue(held.stream().allMatch(only(item)::equals), "the rig: every pad has a Filter for " + item + ", and they have " + held);
        helper.assertTrue(held.stream().allMatch(each -> each == held.getFirst()), otherwise);
    }
}
