package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.gametest.ForeignInventories.Flasks;
import dev.symo.actualgenerators.item.FilterItem;
import dev.symo.actualgenerators.logistics.Chemicals;
import dev.symo.actualgenerators.logistics.Distribution;
import dev.symo.actualgenerators.logistics.FilterContents;
import dev.symo.actualgenerators.logistics.LinkNetworkManager;
import dev.symo.actualgenerators.logistics.LogicPadBlockEntity;
import dev.symo.actualgenerators.logistics.NetworkOverview;
import dev.symo.actualgenerators.logistics.PadAction;
import dev.symo.actualgenerators.logistics.PadChannel;
import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.logistics.PadSnapshot;
import dev.symo.actualgenerators.machine.MachineTier;
import dev.symo.actualgenerators.machine.RedstoneMode;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.menu.FilterMenu;
import dev.symo.actualgenerators.menu.LogicPadMenu;
import dev.symo.actualgenerators.menu.MachineLayout;
import dev.symo.actualgenerators.registry.ModItems;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.connection.ConnectionType;

import java.util.List;
import java.util.UUID;

import static dev.symo.actualgenerators.gametest.ForeignInventories.ACID;
import static dev.symo.actualgenerators.gametest.ForeignInventories.ACIDS;
import static dev.symo.actualgenerators.gametest.ForeignInventories.GAS;
import static dev.symo.actualgenerators.gametest.ForeignInventories.STRONG_ACID;
import static dev.symo.actualgenerators.gametest.ForeignInventoryTests.behindAPad;
import static dev.symo.actualgenerators.gametest.ForeignInventoryTests.send;
import static dev.symo.actualgenerators.gametest.LogicPadTests.ITEMS;
import static dev.symo.actualgenerators.gametest.LogicPadTests.NEAR;
import static dev.symo.actualgenerators.gametest.LogicPadTests.NEAR_PAD;
import static dev.symo.actualgenerators.gametest.LogicPadTests.SOURCE;
import static dev.symo.actualgenerators.gametest.LogicPadTests.SOURCE_PAD;
import static dev.symo.actualgenerators.gametest.LogicPadTests.carry;
import static dev.symo.actualgenerators.gametest.LogicPadTests.face;
import static dev.symo.actualgenerators.gametest.LogicPadTests.linkAll;

/**
 * Another mod's chemicals as a kind the pads carry, over the
 * stand-in tanks of {@link ForeignInventories}; Mekanism's own tanks and tubes are in
 * {@link CompatTests}.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class PadChemicalTests {
    private static final String EMPTY = "empty";
    private static final String PLATFORM = "platform";
    /** What an untiered pad sends of a chemical at a time, in millibuckets. */
    private static final int LOT = (int) MachineTier.NONE.linkAmount(TransferKind.CHEMICAL);
    private static final BlockPos FAR = new BlockPos(4, 1, 1);
    private static final BlockPos FAR_PAD = new BlockPos(4, 1, 2);

    private PadChemicalTests() {
    }

    // ------------------------------------------------------------------ sent on the clock

    /** Every millibucket sent arrives, at a fluid's rate and a fluid's price. */
    @GameTest(template = PLATFORM, timeoutTicks = 400)
    public static void aChemicalIsSentAtAFluidsRateAndAFluidsPrice(GameTestHelper helper) {
        int perBucket = ServerConfig.valueOr(ServerConfig.LINK_FE_PER_BUCKET, 10);
        helper.assertValueEqual(LOT, (int) MachineTier.NONE.linkAmount(TransferKind.FLUID), "a chemical's send is a fluid's");
        Flasks source = behindAPad(helper, SOURCE, new Flasks(1, Long.MAX_VALUE).with(0, GAS, 3L * LOT));
        Flasks tank = behindAPad(helper, NEAR, new Flasks(1, Long.MAX_VALUE));
        helper.startSequence()
                .thenExecute(() -> {
                    send(helper, TransferKind.CHEMICAL);
                    LogicPadTests.injector(helper).energyStorage().setEnergy(100_000);
                })
                .thenWaitUntil(() -> helper.assertValueEqual(tank.amountOf(GAS), 3L * LOT, "all three sends arrive"))
                .thenExecute(() -> {
                    helper.assertValueEqual(source.amountOf(GAS), 0L, "and nothing is left behind");
                    helper.assertValueEqual(100_000L - LogicPadTests.injector(helper).energyStorage().stored(),
                            3L * Math.ceilDiv(LOT * perBucket, 1_000), "for " + perBucket + " FE a bucket");
                })
                .thenSucceed();
    }

    /** A network whose injector is flat carries no chemical: like a fluid, it is paid for. */
    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void aFlatInjectorMovesNoChemical(GameTestHelper helper) {
        Flasks source = behindAPad(helper, SOURCE, new Flasks(1, 100_000).with(0, GAS, 10_000));
        behindAPad(helper, NEAR, new Flasks(1, 100_000));
        helper.startSequence()
                .thenExecute(() -> {
                    send(helper, TransferKind.CHEMICAL);
                    LogicPadTests.injector(helper).energyStorage().setEnergy(0);
                })
                .thenIdle(60)
                .thenExecute(() -> {
                    helper.assertValueEqual(source.amountOf(GAS), 10_000L, "nothing has moved");
                    LogicPadTests.injector(helper).energyStorage().setEnergy(ServerConfig.valueOr(ServerConfig.LINK_FE_PER_BUCKET, 10));
                    face(helper, SOURCE_PAD).wakeNetwork();
                })
                .thenIdle(60)
                .thenExecute(() -> {
                    helper.assertValueEqual(source.amountOf(GAS), 9_000L, "and the price of one bucket moves one bucket");
                    helper.assertValueEqual(LogicPadTests.injector(helper).energyStorage().stored(), 0L, "with nothing left to pay for another");
                })
                .thenSucceed();
    }

    /**
     * Tanks that move so much a CALL and no more: a send of ten ticks makes ten
     * calls, so the pad gets the tank's rate and not a tenth of it. Never past the send's Amount.
     */
    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void aTankHeldToARateACallGivesThatRateATick(GameTestHelper helper) {
        int delay = MachineTier.NONE.linkDelayTicks(TransferKind.CHEMICAL);
        long aCall = LOT / delay / 4;
        behindAPad(helper, SOURCE, new Flasks(1, Long.MAX_VALUE, aCall).with(0, GAS, 100L * LOT));
        Flasks tank = behindAPad(helper, NEAR, new Flasks(1, Long.MAX_VALUE));
        helper.startSequence()
                .thenExecute(() -> {
                    helper.assertTrue(delay > 1 && aCall > 0, "the rig: a send covers " + delay + " ticks, a call moves " + aCall + " mB");
                    send(helper, TransferKind.CHEMICAL);
                    face(helper, SOURCE_PAD).link(ITEMS, TransferKind.CHEMICAL).setDelay(PadChannel.MAX_DELAY_TICKS);
                })
                .thenWaitUntil(() -> helper.assertTrue(tank.amountOf(GAS) > 0, "a send goes out"))
                .thenExecute(() -> {
                    long calls = face(helper, SOURCE_PAD).link(ITEMS, TransferKind.CHEMICAL).delayTicks();
                    helper.assertValueEqual(tank.amountOf(GAS), Math.min(LOT, aCall * calls),
                            "one send out of a tank that gives " + aCall + " mB a call, " + calls + " ticks long");
                })
                .thenSucceed();
    }

    /** The second tank's chemical goes although the first tank's may not, by an exact entry and by a tag. */
    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void aFilterFindsItsChemicalBehindAnotherTank(GameTestHelper helper) {
        Flasks machine = behindAPad(helper, SOURCE, new Flasks(3, 8_000)
                .with(0, GAS, 4_000).with(1, ACID, 4_000).with(2, STRONG_ACID, 4_000));
        Flasks tank = behindAPad(helper, NEAR, new Flasks(3, 8_000));
        helper.startSequence()
                .thenExecute(() -> {
                    send(helper, TransferKind.CHEMICAL);
                    filter(helper, SOURCE_PAD, FilterContents.Entry.ofChemical(ACID).withTag(ACIDS));
                    filter(helper, NEAR_PAD, FilterContents.Entry.ofChemical(STRONG_ACID).withBlacklist(true));
                })
                .thenWaitUntil(() -> helper.assertValueEqual(tank.amountOf(ACID), 4_000L, "the acid in the second tank arrives"))
                .thenIdle(40)
                .thenExecute(() -> {
                    helper.assertValueEqual(machine.amountOf(GAS), 4_000L, "the gas, which the sender's tag entry does not let through, stays");
                    helper.assertValueEqual(machine.amountOf(STRONG_ACID), 4_000L, "and so does the acid the receiver blocks");
                    helper.assertValueEqual(tank.amountOf(GAS) + tank.amountOf(STRONG_ACID), 0L, "neither of them arrived");
                })
                .thenSucceed();
    }

    /** Keep holds back at both ends, as it does for a fluid. */
    @GameTest(template = PLATFORM, timeoutTicks = 800)
    public static void aChemicalKeepHoldsBackAtBothEnds(GameTestHelper helper) {
        Flasks machine = behindAPad(helper, SOURCE, new Flasks(1, 16_000).with(0, GAS, 10_000));
        Flasks tank = behindAPad(helper, NEAR, new Flasks(1, 16_000));
        helper.startSequence()
                .thenExecute(() -> {
                    send(helper, TransferKind.CHEMICAL);
                    face(helper, SOURCE_PAD).link(ITEMS, TransferKind.CHEMICAL).setKeep(PadAction.OUT, 4_000);
                    face(helper, NEAR_PAD).link(ITEMS, TransferKind.CHEMICAL).setKeep(PadAction.IN, 2_000);
                })
                .thenWaitUntil(() -> helper.assertValueEqual(tank.amountOf(GAS), 2_000L, "the receiver fills to the two buckets it keeps"))
                .thenIdle(60)
                .thenExecute(() -> {
                    helper.assertValueEqual(tank.amountOf(GAS), 2_000L, "and no further");
                    face(helper, NEAR_PAD).link(ITEMS, TransferKind.CHEMICAL).setKeep(PadAction.IN, 0);
                })
                .thenWaitUntil(() -> helper.assertValueEqual(machine.amountOf(GAS), 4_000L, "the sender gives down to the four it keeps"))
                .thenIdle(60)
                .thenExecute(() -> {
                    helper.assertValueEqual(machine.amountOf(GAS), 4_000L, "and no further");
                    helper.assertValueEqual(tank.amountOf(GAS), 6_000L, "with all the rest at the other end");
                })
                .thenSucceed();
    }

    /** An even split shares what the tank HOLDS, not what its rate could give over the whole send. */
    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void anEvenSplitSharesTheLittleThereIs(GameTestHelper helper) {
        Flasks source = behindAPad(helper, SOURCE, new Flasks(1, 100_000).with(0, GAS, 100));
        Flasks near = behindAPad(helper, NEAR, new Flasks(1, 100_000));
        Flasks far = behindAPad(helper, FAR, new Flasks(1, 100_000));
        helper.startSequence()
                .thenExecute(() -> {
                    linkAll(helper, SOURCE_PAD, NEAR_PAD, FAR_PAD);
                    carry(helper, ITEMS, TransferKind.CHEMICAL);
                    PadChannel out = face(helper, SOURCE_PAD).link(ITEMS, TransferKind.CHEMICAL);
                    out.setRole(false, true);
                    out.setRedstoneMode(PadAction.OUT, RedstoneMode.ALWAYS);
                    out.setDistribution(Distribution.EVEN_SPLIT);
                    face(helper, NEAR_PAD).link(ITEMS, TransferKind.CHEMICAL).setRole(true, false);
                    face(helper, FAR_PAD).link(ITEMS, TransferKind.CHEMICAL).setRole(true, false);
                })
                .thenWaitUntil(() -> helper.assertValueEqual(source.amountOf(GAS), 0L, "the hundred millibuckets are sent"))
                .thenExecute(() -> {
                    helper.assertValueEqual(near.amountOf(GAS), 50L, "half of them to one");
                    helper.assertValueEqual(far.amountOf(GAS), 50L, "and half to the other");
                })
                .thenSucceed();
    }

    // ------------------------------------------------------------------ pushed into a pad

    /** A push of eight times the receiving pad's Amount is promised, taken and arrives whole; and what has no room stays. */
    @GameTest(template = PLATFORM)
    public static void aPushedChemicalIsHeldToNoAmountAndPromisedOnlyWhatFits(GameTestHelper helper) {
        LogicPadTests.barrel(helper, SOURCE);
        Flasks tank = behindAPad(helper, NEAR, new Flasks(1, 10L * LOT));
        send(helper, TransferKind.CHEMICAL);
        PadChannel link = face(helper, SOURCE_PAD).link(ITEMS, TransferKind.CHEMICAL);
        link.setRole(false, false);
        PadFace door = face(helper, SOURCE_PAD);
        helper.assertValueEqual(door.pushChemical(GAS, 8L * LOT, true), 0L, "with Push off the door takes nothing");
        link.setPush(true);
        helper.assertValueEqual(door.pushChemical(GAS, 8L * LOT, true), 8L * LOT, "eight Amounts in one push are promised");
        helper.assertValueEqual(tank.amountOf(GAS), 0L, "a promise moves nothing");
        helper.assertValueEqual(door.pushChemical(GAS, 8L * LOT, false), 8L * LOT, "and taken");
        helper.assertValueEqual(tank.amountOf(GAS), 8L * LOT, "and all of it is in the tank");
        helper.assertValueEqual(door.pushChemical(GAS, 8L * LOT, true), 2L * LOT, "the next is promised the room there is");
        helper.assertValueEqual(door.pushChemical(GAS, 8L * LOT, false), 2L * LOT, "and no more is taken");
        helper.assertValueEqual(door.pushChemical(ACID, LOT, false), 0L, "another chemical finds no tank");
        helper.succeed();
    }

    // ------------------------------------------------------------------ the pad and its block

    /** A tank with nothing but chemicals in it is a block a pad serves: swapped for a stone, the pad comes off with what it held. */
    @GameTest(template = PLATFORM, timeoutTicks = 100)
    public static void aPadOnATankOfChemicalsComesOffTheStoneItBecame(GameTestHelper helper) {
        behindAPad(helper, SOURCE, new Flasks(1, 1_000).with(0, GAS, 500));
        helper.assertTrue(face(helper, SOURCE_PAD).targetChemicals() != null, "the rig: a pad on the tank sees what is in it");
        helper.setBlock(SOURCE, Blocks.STONE);
        helper.runAfterDelay(10, () -> {
            helper.assertTrue(helper.getBlockState(SOURCE_PAD).isAir(), "the pad comes off, but there is " + helper.getBlockState(SOURCE_PAD));
            helper.succeed();
        });
    }

    /** And a barrel that becomes such a tank keeps the pad: the new block has something behind the face, if only chemicals. */
    @GameTest(template = PLATFORM, timeoutTicks = 100)
    public static void aPadStaysOnABarrelThatBecameATankOfChemicals(GameTestHelper helper) {
        LogicPadTests.barrel(helper, SOURCE);
        PadFace pad = face(helper, SOURCE_PAD);
        helper.assertTrue(pad.targetItems() != null, "the rig: a pad on the barrel sees what is in it");
        ForeignInventories.install(helper, SOURCE, new Flasks(1, 1_000).with(0, GAS, 500));
        helper.runAfterDelay(10, () -> {
            helper.assertTrue(helper.getBlockEntity(SOURCE_PAD) instanceof LogicPadBlockEntity, "the pad stays, but there is " + helper.getBlockState(SOURCE_PAD));
            helper.assertTrue(face(helper, SOURCE_PAD).targetChemicals() != null, "and sees the tank");
            helper.succeed();
        });
    }

    /**
     * The chemicals' Filter slots stand after the forty-eight there were. A pad saved with those
     * has every Filter where it was, and none in a chemical's slot; so has one of thirty-two and
     * one of sixteen, from before.
     */
    @GameTest(template = PLATFORM)
    public static void aPadSavedBeforeChemicalsKeepsEveryFilterInItsSlot(GameTestHelper helper) {
        LogicPadTests.barrel(helper, SOURCE);
        PadFace pad = face(helper, SOURCE_PAD);
        HolderLookup.Provider registries = helper.getLevel().registryAccess();
        TransferKind[] columns = {TransferKind.ITEM, TransferKind.FLUID, TransferKind.REDSTONE};
        for (int width = 1; width <= columns.length; width++) {
            CompoundTag saved = pad.save(registries);
            CompoundTag filters = new CompoundTag();
            ListTag items = new ListTag();
            for (int slot = 0; slot < PadFace.CHANNELS * width; slot++) {
                CompoundTag item = new CompoundTag();
                item.putInt("Slot", slot);
                items.add(numbered(slot).save(registries, item));
            }
            filters.put("Items", items);
            filters.putInt("Size", PadFace.CHANNELS * width);
            saved.put("Filters", filters);
            pad.load(saved, registries);
            helper.assertValueEqual(pad.filterHandler().getSlots(), PadFace.FILTER_SLOTS, "a pad of " + width + " Filters a channel gets the rest");
            for (int channel = 0; channel < PadFace.CHANNELS; channel++) {
                for (int column = 0; column < columns.length; column++) {
                    int number = numberOn(pad.filter(channel, columns[column]));
                    helper.assertValueEqual(number, column < width ? channel * width + column : -1,
                            "saved with " + width + " a channel, the Filter on channel " + channel + " for " + columns[column]);
                }
                helper.assertTrue(pad.filter(channel, TransferKind.CHEMICAL).isEmpty(), "and none for chemicals on channel " + channel);
            }
        }
        helper.succeed();
    }

    // ------------------------------------------------------------------ the window

    /** Every set of kinds on every channel is what the window is told, and the two layouts of the tabs hold their pictures. */
    @GameTest(template = PLATFORM)
    public static void theWindowKnowsEveryKindOfEveryChannelAndItsTabsFit(GameTestHelper helper) {
        LogicPadTests.barrel(helper, SOURCE);
        ServerPlayer player = LogicPadTests.testPlayer(helper, "chemical_window");
        LogicPadMenu menu = window(helper, player);
        TransferKind[] all = TransferKind.all();
        for (int round = 0; round < 1 << all.length; round++) {
            for (int channel = 0; channel < PadFace.CHANNELS; channel++) {
                for (TransferKind kind : all) {
                    face(helper, SOURCE_PAD).setLocalKind(channel, kind, ((round + channel) >> kind.ordinal() & 1) != 0);
                }
            }
            for (int channel = 0; channel < PadFace.CHANNELS; channel++) {
                helper.assertValueEqual(menu.channelKinds(channel), (round + channel) % (1 << all.length),
                        "round " + round + ": the kinds of channel " + channel);
            }
        }
        // The most a slot of the container data can hold: every kind on every channel it carries.
        int channelsASlot = Math.ceilDiv(PadFace.CHANNELS, LogicPadMenu.DATA_PADS - LogicPadMenu.DATA_KINDS_BASE);
        helper.assertTrue((1 << channelsASlot * all.length) - 1 <= Short.MAX_VALUE, "a slot of kinds fits the sixteen bits it travels in");

        for (boolean chemicals : new boolean[] {false, true}) {
            List<TransferKind> tabs = LogicPadMenu.tabs(chemicals);
            helper.assertValueEqual(tabs.size(), chemicals ? 5 : 4, "tabs with" + (chemicals ? "" : "out") + " a mod that has chemicals");
            helper.assertValueEqual(tabs.contains(TransferKind.CHEMICAL), chemicals, "the chemicals tab is there");
            for (TransferKind open : tabs) {
                int end = LogicPadMenu.LINK_PANEL.x();
                for (TransferKind kind : tabs) {
                    MachineLayout.Box tab = LogicPadMenu.tabButton(kind, open, chemicals);
                    helper.assertTrue(tab.x() >= end && tab.x() + tab.width() <= LogicPadMenu.LINK_PANEL.x() + LogicPadMenu.LINK_PANEL.width(),
                            kind + "'s tab lies over the panel and beside the one before, " + open + "'s open: " + tab);
                    end = tab.x() + tab.width();
                    MachineLayout.Box lamp = LogicPadMenu.carryBox(kind, open, chemicals);
                    MachineLayout.Box picture = LogicPadMenu.tabPicture(kind, open, chemicals);
                    int words = kind == open ? LogicPadMenu.tabLine(open, chemicals).box().x() : end;
                    helper.assertTrue(lamp.x() > tab.x() && lamp.x() + lamp.width() < picture.x() && picture.x() + picture.width() < words && words <= end,
                            "on a tab " + tab.width() + " wide the lamp, the picture and the word stand clear of one another");
                }
            }
        }
        helper.succeed();
    }

    /** The tab opens, carries, and has a Filter slot of its own that a shift-click fills. */
    @GameTest(template = PLATFORM)
    public static void theChemicalsTabHasItsOwnFilterSlot(GameTestHelper helper) {
        LogicPadTests.barrel(helper, SOURCE);
        ServerPlayer player = LogicPadTests.testPlayer(helper, "chemical_tab");
        LogicPadMenu menu = window(helper, player);
        menu.clickMenuButton(player, LogicPadMenu.BUTTON_CHANNEL_BASE + 7);
        helper.assertTrue(menu.clickMenuButton(player, LogicPadMenu.BUTTON_TAB_BASE + TransferKind.CHEMICAL.ordinal()), "the tab is a button");
        helper.assertValueEqual(menu.activeKind(), TransferKind.CHEMICAL, "the open tab");
        menu.clickMenuButton(player, LogicPadMenu.BUTTON_INSERT);
        helper.assertTrue(menu.activeCarried() && menu.roleOn(PadAction.IN), "In turned on carries the kind too, as on every tab");

        player.getInventory().setItem(9, ModItems.FILTER.toStack());
        int slot = -1;
        for (int index = 0; index < menu.slots.size(); index++) {
            if (menu.slots.get(index).container == player.getInventory() && menu.slots.get(index).getContainerSlot() == 9) {
                slot = index;
            }
        }
        menu.quickMoveStack(player, slot);
        for (int channel = 0; channel < PadFace.CHANNELS; channel++) {
            for (TransferKind kind : TransferKind.all()) {
                boolean here = channel == 7 && kind == TransferKind.CHEMICAL;
                helper.assertValueEqual(!face(helper, SOURCE_PAD).filter(channel, kind).isEmpty(), here,
                        "a Filter for " + kind + " on channel " + channel);
            }
        }
        helper.assertTrue(menu.openFilterSlot() != null && menu.openFilterSlot().hasItem() && menu.openFilterSlot().isActive(),
                "and the slot the window shows is the one it went into");
        menu.addToOpenFilter(FilterContents.Entry.ofChemical(ACID));
        helper.assertValueEqual(FilterItem.contents(face(helper, SOURCE_PAD).filter(7, TransferKind.CHEMICAL)).entry(0).chemical().orElse(null),
                ACID, "a chemical dropped out of the recipe viewer is on it");
        helper.succeed();
    }

    // ------------------------------------------------------------------ the filter

    /**
     * An entry of a chemical comes back from a save and over the wire as it was; read where no
     * mod has the chemical it is kept and lets nothing through that is not it; and a client cannot
     * write one this game does not have.
     */
    @GameTest(template = EMPTY)
    public static void aFiltersChemicalComesBackFromASaveAndOverTheWire(GameTestHelper helper) {
        HolderLookup.Provider registries = helper.getLevel().registryAccess();
        ResourceLocation gone = ResourceLocation.fromNamespaceAndPath("a_mod_taken_out", "its_gas");
        FilterContents contents = FilterContents.EMPTY
                .add(FilterContents.Entry.ofChemical(GAS).withDirections(true, false, false))
                .add(FilterContents.Entry.ofChemical(ACID).withTag(ACIDS).withBlacklist(true))
                .add(FilterContents.Entry.ofChemical(gone));
        Tag saved = FilterContents.CODEC.encodeStart(registries.createSerializationContext(NbtOps.INSTANCE), contents).getOrThrow();
        FilterContents loaded = FilterContents.CODEC.parse(registries.createSerializationContext(NbtOps.INSTANCE), saved).getOrThrow();
        helper.assertTrue(loaded.equals(contents) && loaded.size() == 3, "out of a save: " + loaded);
        RegistryFriendlyByteBuf wire = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess(), ConnectionType.NEOFORGE);
        FilterContents.STREAM_CODEC.encode(wire, contents);
        helper.assertTrue(FilterContents.STREAM_CODEC.decode(wire).equals(contents) && wire.readableBytes() == 0, "off the wire, to the byte");

        helper.assertTrue(loaded.allowsChemical(GAS, PadAction.IN), "receiving, the gas goes through");
        helper.assertTrue(!loaded.allowsChemical(ACID, PadAction.IN) && !loaded.allowsChemical(STRONG_ACID, PadAction.IN), "neither acid does, by their tag");
        helper.assertTrue(!loaded.allowsChemical(GAS, PadAction.OUT), "sending, only the third entry's would");
        helper.assertTrue(loaded.allowsItem(new ItemStack(Items.DIRT), PadAction.IN), "a chemical's entry says nothing about an item");
        helper.assertTrue(Chemicals.name(gone).getString().contains("its_gas"), "a chemical nobody has is named by its id");
        helper.assertTrue(FilterContents.Entry.ofChemical(gone).asSentByAClient(registries).isEmpty(), "and a client writes no such entry");
        helper.assertTrue(!FilterContents.Entry.ofChemical(GAS).asSentByAClient(registries).isEmpty(), "though it does one this game has");
        helper.succeed();
    }

    /** The three ways a chemical gets onto a filter: a right click with something that holds it, the filter used on a tank, a paste. */
    @GameTest(template = PLATFORM)
    public static void aChemicalGetsOntoAFilterByAClickByATankAndByACard(GameTestHelper helper) {
        ItemStack bottle = new ItemStack(ForeignInventories.GAS_BOTTLE);
        helper.assertTrue(FilterMenu.entryFor(bottle, true).chemical().filter(GAS::equals).isPresent(), "a right click writes the chemical inside");
        helper.assertTrue(FilterMenu.entryFor(bottle, false).isItem(), "and a left click the item");

        ServerPlayer player = LogicPadTests.testPlayer(helper, "chemical_filter");
        BlockPos at = new BlockPos(3, 1, 3);
        ForeignInventories.install(helper, at, new Flasks(3, 1_000).with(0, ACID, 10).with(2, GAS, 10));
        player.setItemInHand(InteractionHand.MAIN_HAND, ModItems.FILTER.toStack());
        LogicPadTests.rightClick(helper, player, at, true);
        FilterContents taken = FilterItem.contents(player.getMainHandItem());
        helper.assertValueEqual(taken.entries().stream().map(entry -> entry.chemical().orElse(null)).toList(), List.of(ACID, GAS),
                "a filter used on a tank lists what is in it");
        LogicPadTests.rightClick(helper, player, at, true);
        helper.assertTrue(FilterItem.contents(player.getMainHandItem()).equals(taken), "used again, nothing new goes on");

        LogicPadTests.barrel(helper, SOURCE);
        LogicPadTests.barrel(helper, NEAR);
        PadFace from = face(helper, SOURCE_PAD);
        from.link(5, TransferKind.CHEMICAL).setRole(true, false);
        from.setLocalKind(5, TransferKind.CHEMICAL, true);
        ItemStack set = ModItems.FILTER.toStack();
        FilterItem.setContents(set, taken);
        from.filterHandler().setStackInSlot(PadFace.filterSlot(5, TransferKind.CHEMICAL), set);
        player.getInventory().setItem(3, ModItems.FILTER.toStack());
        PadFace onto = face(helper, NEAR_PAD);
        PadSnapshot.of(from).applyTo(onto, player, true);
        helper.assertTrue(onto.link(5, TransferKind.CHEMICAL).insertEnabled() && onto.carriesLocally(5, TransferKind.CHEMICAL),
                "a pad's settings pasted onto another bring the chemicals' with them");
        helper.assertTrue(FilterItem.contents(onto.filter(5, TransferKind.CHEMICAL)).equals(taken), "its filter too");
        helper.succeed();
    }

    /** A channel that carries chemicals comes back from the network's save, and the overview lists it. */
    @GameTest(template = PLATFORM)
    public static void aNetworksChemicalsComeBackFromItsSave(GameTestHelper helper) {
        LogicPadTests.barrel(helper, SOURCE);
        LogicPadTests.barrel(helper, NEAR);
        send(helper, TransferKind.CHEMICAL);
        LinkNetworkManager manager = LogicPadTests.manager(helper);
        UUID network = face(helper, SOURCE_PAD).networkId();
        HolderLookup.Provider registries = helper.getLevel().registryAccess();
        LinkNetworkManager loaded = LinkNetworkManager.load(manager.save(new CompoundTag(), registries), registries);
        helper.assertTrue(loaded.channelCarries(network, ITEMS, TransferKind.CHEMICAL), "the channel still carries chemicals");
        var overview = manager.overview(network);
        List<NetworkOverview.Pad> pads = manager.pads(network).stream().map(ref -> manager.overviewPad(network, ref)).toList();
        helper.assertTrue(overview != null && overview.channels().getFirst().carries(TransferKind.CHEMICAL)
                        && overview.channels().getFirst().users(pads).equals(new NetworkOverview.Users(1, 1)),
                "and the overview has a sender and a receiver on it");
        helper.assertValueEqual(pads.stream()
                        .filter(pad -> pad.links().stream().anyMatch(link -> link.kind() == TransferKind.CHEMICAL)).count(), 2L,
                "pads whose row in the overview shows the chemicals' link");
        helper.succeed();
    }

    // ------------------------------------------------------------------ helpers

    /** A Filter with this one entry in a pad's slot for chemicals. */
    private static void filter(GameTestHelper helper, BlockPos pad, FilterContents.Entry entry) {
        ItemStack filter = ModItems.FILTER.toStack();
        FilterItem.setContents(filter, FilterContents.EMPTY.add(entry));
        face(helper, pad).filterHandler().setStackInSlot(PadFace.filterSlot(ITEMS, TransferKind.CHEMICAL), filter);
    }

    /** A Filter that says which slot it was in: a tag entry named after it. */
    private static ItemStack numbered(int number) {
        ItemStack filter = ModItems.FILTER.toStack();
        FilterItem.setContents(filter, FilterContents.EMPTY.add(
                FilterContents.Entry.ofTag(ResourceLocation.fromNamespaceAndPath("slot", String.valueOf(number)))));
        return filter;
    }

    private static int numberOn(ItemStack filter) {
        return FilterItem.contents(filter).entry(0).tag().map(tag -> Integer.parseInt(tag.getPath())).orElse(-1);
    }

    private static LogicPadMenu window(GameTestHelper helper, ServerPlayer player) {
        if (!(helper.getBlockEntity(SOURCE_PAD) instanceof LogicPadBlockEntity padBlock)) {
            throw new GameTestAssertException("no logic pad at " + SOURCE_PAD);
        }
        LogicPadMenu menu = new LogicPadMenu(1, player.getInventory(), padBlock, Direction.NORTH);
        player.containerMenu = menu;
        return menu;
    }
}
