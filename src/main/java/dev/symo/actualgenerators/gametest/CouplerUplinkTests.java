package dev.symo.actualgenerators.gametest;

import com.mojang.logging.LogUtils;
import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.item.FluxCouplerItem;
import dev.symo.actualgenerators.item.FluxCrystalItem;
import dev.symo.actualgenerators.item.WornCurios;
import dev.symo.actualgenerators.item.gear.GearModule;
import dev.symo.actualgenerators.item.gear.GearStats;
import dev.symo.actualgenerators.item.gear.Uplink;
import dev.symo.actualgenerators.logistics.EnergyInjectorBlockEntity;
import dev.symo.actualgenerators.menu.FluxCouplerMenu;
import dev.symo.actualgenerators.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.SlotItemHandler;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static dev.symo.actualgenerators.gametest.GearRigs.LEAD;
import static dev.symo.actualgenerators.gametest.GearRigs.NICKEL;
import static dev.symo.actualgenerators.gametest.GearRigs.crystal;
import static dev.symo.actualgenerators.gametest.GearRigs.full;
import static dev.symo.actualgenerators.gametest.GearRigs.module;
import static dev.symo.actualgenerators.gametest.LogicPadTests.injectorAt;
import static dev.symo.actualgenerators.gametest.LogicPadTests.manager;
import static dev.symo.actualgenerators.gametest.LogicPadTests.testPlayer;

/**
 * The Flux Coupler with an Uplink Module in it, the same upgrade the tools take, and in its slot of
 * Curios. Without that mod the slots are a stand-in's ({@link ForeignInventories#wears}); among the
 * pack's mods they are the real ones.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class CouplerUplinkTests {
    private static final String ARENA = "arena";
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final BlockPos INJECTOR = new BlockPos(3, 2, 3);
    private static final int BACKPACK = 20;

    private CouplerUplinkTests() {
    }

    /** One with these in hand and in the input slot, and the module or not. */
    private static ItemStack coupler(boolean uplink, ItemStack working, ItemStack input) {
        ItemStack coupler = ModItems.FLUX_COUPLER.toStack();
        var slots = FluxCouplerItem.slots(coupler);
        slots.setStackInSlot(FluxCouplerItem.SLOT_WORKING, working);
        slots.setStackInSlot(FluxCouplerItem.SLOT_INPUT, input);
        if (uplink) {
            slots.setStackInSlot(FluxCouplerItem.SLOT_UPLINK, module(GearModule.UPLINK));
        }
        return coupler;
    }

    private static ItemStack in(ItemStack coupler, int slot) {
        return FluxCouplerItem.slots(coupler).getStackInSlot(slot);
    }

    private static long inHand(ItemStack coupler) {
        return FluxCrystalItem.energyOf(in(coupler, FluxCouplerItem.SLOT_WORKING));
    }

    private static void network(GameTestHelper helper, ServerPlayer owner, EnergyInjectorBlockEntity injector) {
        manager(helper).joinInjector(injector, manager(helper).create("Up " + owner.getUUID().toString().substring(0, 8), helper.getLevel().dimension(), owner));
    }

    private static ServerPlayer above(GameTestHelper helper, BlockPos injector) {
        ServerPlayer player = testPlayer(helper);
        player.setPos(helper.absoluteVec(injector.getCenter().add(0, 1, 0)));
        return player;
    }

    /** Puts it on, in the slot that takes it. */
    static int wear(ServerPlayer player, ItemStack stack) {
        IItemHandler worn = ForeignInventories.wears(player);
        for (int place = 0; place < worn.getSlots(); place++) {
            if (worn.isItemValid(place, stack) && worn.insertItem(place, stack, false).isEmpty()) {
                return place;
            }
        }
        List<String> why = new ArrayList<>();
        for (int place = 0; place < worn.getSlots(); place++) {
            why.add(worn.isItemValid(place, stack) + " " + worn.getStackInSlot(place));
        }
        throw new GameTestAssertException("the rig: no slot of Curios takes " + stack + " " + stack.getTags().toList() + ": " + why);
    }

    /** A tick for what is carried and for what is worn, which Curios gives after the player's own. */
    static void tick(ServerPlayer player) {
        player.doTick();
        if (WornCurios.isThere()) {
            NeoForge.EVENT_BUS.post(new EntityTickEvent.Post(player));
        } else {
            WornCurios.all(player).forEach(stack -> stack.inventoryTick(player.level(), player, -1, false));
        }
    }

    // ---- whose power, and where it goes

    /** The crystal it draws on is charged wherever it is carried or worn, at its own rate and to the FE, out of its player's networks only. */
    @GameTest(template = ARENA, timeoutTicks = 100)
    public static void anUplinkChargesTheCrystalInACoupler(GameTestHelper helper) {
        record One(String how, ServerPlayer player, ItemStack coupler, EnergyInjectorBlockEntity injector, boolean charges) {
        }
        List<One> all = new ArrayList<>();
        for (String how : List.of("in a hand", "in the backpack", "worn", "with four Energy Upgrades", "without the module", "switched off",
                "a spectator's", "beside a stranger's injector")) {
            BlockPos at = INJECTOR.offset(all.size() % 3, all.size() / 3, 0);
            ServerPlayer player = above(helper, at);
            ItemStack coupler = coupler(!how.equals("without the module"), crystal(LEAD, 0), ItemStack.EMPTY);
            boolean charges = !List.of("without the module", "switched off", "a spectator's", "beside a stranger's injector").contains(how);
            switch (how) {
                case "in the backpack" -> player.getInventory().setItem(BACKPACK, coupler);
                case "worn" -> coupler = WornCurios.at(player, wear(player, coupler));
                default -> player.setItemInHand(InteractionHand.MAIN_HAND, coupler);
            }
            if (how.equals("with four Energy Upgrades")) {
                FluxCouplerItem.slots(coupler).setStackInSlot(FluxCouplerItem.SLOT_UPGRADE, ModItems.ENERGY_UPGRADE.toStack(4));
            }
            if (how.equals("switched off")) {
                FluxCouplerItem.setActive(coupler, false);
            }
            if (how.equals("a spectator's")) {
                player.setGameMode(GameType.SPECTATOR);
            }
            EnergyInjectorBlockEntity injector = injectorAt(helper, at);
            network(helper, how.equals("beside a stranger's injector") ? testPlayer(helper, "ag-stranger") : player, injector);
            all.add(new One(how, player, coupler, injector, charges));
        }

        helper.startSequence()
                .thenExecute(() -> all.forEach(one -> one.injector().energyStorage().setEnergy(one.injector().energyStorage().capacity())))
                .thenExecuteFor(FluxCouplerItem.intervalTicks(), () -> all.forEach(one -> tick(one.player())))
                .thenExecute(() -> {
                    Map<String, List<Long>> got = new LinkedHashMap<>();
                    Map<String, List<Long>> right = new LinkedHashMap<>();
                    for (One one : all) {
                        long pass = one.charges() ? Math.min((long) FluxCouplerItem.ratePerTick(one.coupler()) * FluxCouplerItem.intervalTicks(),
                                ModItems.LEAD_FLUX_CRYSTAL.get().capacity()) : 0;
                        got.put(one.how(), List.of(inHand(one.coupler()), one.injector().energyStorage().capacity() - one.injector().energyStorage().stored()));
                        right.put(one.how(), List.of(pass, pass));
                    }
                    helper.assertValueEqual(got, right, "FE a second brings into the crystal and takes out of the injector");
                })
                .thenSucceed();
    }

    /** It hands on what it has just been given: a battery beside it charges with no charged crystal anywhere. */
    @GameTest(template = ARENA, timeoutTicks = 100)
    public static void anEmptyCrystalInACouplerIsEnoughWithAnUplink(GameTestHelper helper) {
        ServerPlayer player = above(helper, INJECTOR);
        ItemStack coupler = coupler(true, ItemStack.EMPTY, ModItems.LEAD_FLUX_CRYSTAL.toStack(3));
        ItemStack battery = ForeignInventories.Cell.of(0, 1);
        player.getInventory().setItem(BACKPACK, coupler);
        player.getInventory().setItem(BACKPACK + 1, battery);
        EnergyInjectorBlockEntity injector = injectorAt(helper, INJECTOR);
        network(helper, player, injector);

        helper.startSequence()
                .thenExecute(() -> injector.energyStorage().setEnergy(injector.energyStorage().capacity()))
                .thenExecuteFor(FluxCouplerItem.intervalTicks(), () -> tick(player))
                .thenExecute(() -> {
                    long held = stored(battery);
                    helper.assertTrue(held > 0, "a battery beside a coupler that began with empty crystals got nothing in a second");
                    helper.assertValueEqual(List.of(in(coupler, FluxCouplerItem.SLOT_WORKING).getCount(), in(coupler, FluxCouplerItem.SLOT_INPUT).getCount(),
                            in(coupler, FluxCouplerItem.SLOT_OUTPUT).getCount()), List.of(1, 2, 0), "crystals in hand, waiting and handed out");
                    helper.assertValueEqual(inHand(coupler) + held, injector.energyStorage().capacity() - injector.energyStorage().stored(),
                            "FE in the crystal and the battery, beside what the injector gave");
                })
                .thenSucceed();
    }

    private static int stored(ItemStack battery) {
        return battery.getCapability(net.neoforged.neoforge.capabilities.Capabilities.EnergyStorage.ITEM).getEnergyStored();
    }

    /** A spent crystal is handed out as ever, but for the last one of a coupler that can charge it again. */
    @GameTest(template = ARENA)
    public static void theLastCrystalStaysWithAnUplink(GameTestHelper helper) {
        Map<String, List<Integer>> got = new LinkedHashMap<>();
        Map<String, List<Integer>> right = new LinkedHashMap<>();
        for (boolean uplink : new boolean[] {false, true}) {
            for (String next : List.of("nothing", "an empty one", "a full one")) {
                ItemStack input = switch (next) {
                    case "an empty one" -> crystal(LEAD, 0);
                    case "a full one" -> full(LEAD);
                    default -> ItemStack.EMPTY;
                };
                ItemStack coupler = coupler(uplink, crystal(LEAD, 500), input);
                FluxCouplerItem.run(coupler, List.of(ForeignInventories.Cell.of(0, 1)));
                String how = (uplink ? "with" : "without") + " an Uplink and " + next + " waiting";
                got.put(how, Arrays.asList(in(coupler, FluxCouplerItem.SLOT_WORKING).getCount(), in(coupler, FluxCouplerItem.SLOT_INPUT).getCount(),
                        in(coupler, FluxCouplerItem.SLOT_OUTPUT).getCount()));
                right.put(how, next.equals("a full one") ? List.of(1, 0, 1)
                        : List.of(uplink ? 1 : 0, next.equals("nothing") ? 0 : 1, uplink ? 0 : 1));
            }
        }
        helper.assertValueEqual(got, right, "crystals in hand, waiting and handed out after the one in hand is spent");
        helper.succeed();
    }

    // ---- its window

    /** The window takes that module and no other, one of it, gives the crystal back only where it stays, and says why nothing charges. */
    @GameTest(template = ARENA)
    public static void theCouplersWindowTakesAnUplinkAndSaysHowItIs(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        ServerPlayer player = above(helper, INJECTOR);
        ItemStack coupler = coupler(false, crystal(LEAD, 10), ItemStack.EMPTY);
        player.setItemInHand(InteractionHand.MAIN_HAND, coupler);
        FluxCouplerMenu window = opens(helper, player);
        Slot place = window.getSlot(FluxCouplerItem.SLOT_UPLINK);
        Slot working = window.getSlot(FluxCouplerItem.SLOT_WORKING);
        for (GearModule module : GearModule.values()) {
            if (place.mayPlace(module(module)) != (module == GearModule.UPLINK)) {
                wrong.add(module + (module == GearModule.UPLINK ? " does not go in" : " goes in"));
            }
        }
        if (place.getMaxStackSize() != 1) {
            wrong.add(place.getMaxStackSize() + " modules go into one slot");
        }
        if (working.mayPickup(player)) {
            wrong.add("the crystal in hand can be taken while it is spent");
        }
        says(player, Uplink.State.NOTHING, "without the module", wrong);
        place.set(module(GearModule.UPLINK));
        window.broadcastChanges();
        if (!FluxCouplerItem.hasUplink(coupler)) {
            wrong.add("the module put into the window is not in the coupler");
        }
        if (!working.mayPickup(player)) {
            wrong.add("the crystal cannot be taken out of a coupler with an Uplink");
        }
        says(player, Uplink.State.OUT_OF_RANGE, "with no network", wrong);
        EnergyInjectorBlockEntity injector = injectorAt(helper, INJECTOR);
        network(helper, player, injector);
        injector.energyStorage().setEnergy(injector.energyStorage().capacity() / 100 * GearStats.uplinkLeaves());
        says(player, Uplink.State.LOW, "with an injector at the pads' share", wrong);
        injector.energyStorage().setEnergy(injector.energyStorage().capacity());
        says(player, Uplink.State.CHARGING, "with a full injector", wrong);
        FluxCouplerItem.setActive(coupler, false);
        says(player, Uplink.State.NOTHING, "switched off", wrong);
        FluxCouplerItem.setActive(coupler, true);
        FluxCouplerItem.slots(coupler).setStackInSlot(FluxCouplerItem.SLOT_WORKING, full(LEAD));
        says(player, Uplink.State.FULL, "with a full crystal", wrong);
        FluxCouplerItem.slots(coupler).setStackInSlot(FluxCouplerItem.SLOT_WORKING, ItemStack.EMPTY);
        says(player, Uplink.State.NO_CRYSTAL, "without a crystal", wrong);
        // A pass tells the window that is open.
        FluxCouplerItem.slots(coupler).setStackInSlot(FluxCouplerItem.SLOT_WORKING, crystal(LEAD, 0));
        Uplink.charge(player, coupler);
        if (((FluxCouplerMenu) player.containerMenu).uplink() != Uplink.State.CHARGING) {
            wrong.add("a pass that charged left the open window saying " + ((FluxCouplerMenu) player.containerMenu).uplink());
        }
        helper.assertTrue(wrong.isEmpty(), wrong.size() + " wrong: " + String.join("; ", wrong));
        helper.succeed();
    }

    /** A crystal a config allows no FE through is not charged, and the injector beside it, full to the brim, is not said to be low. */
    @GameTest(template = ARENA, batch = "crystalsThatMoveNothing")
    public static void aCrystalThatMovesNothingBlamesNoInjector(GameTestHelper helper) {
        ServerPlayer player = above(helper, INJECTOR);
        EnergyInjectorBlockEntity injector = injectorAt(helper, INJECTOR);
        network(helper, player, injector);
        injector.energyStorage().setEnergy(injector.energyStorage().capacity());
        ItemStack coupler = coupler(true, crystal(LEAD, 10), ItemStack.EMPTY);
        int rate = ServerConfig.LEAD_FLUX_CRYSTAL_TRANSFER.get();
        Uplink.State says;
        ServerConfig.LEAD_FLUX_CRYSTAL_TRANSFER.set(0);
        ServerConfig.invalidate();
        try {
            says = Uplink.look(player, coupler);
        } finally {
            ServerConfig.LEAD_FLUX_CRYSTAL_TRANSFER.set(rate);
            ServerConfig.invalidate();
        }
        helper.assertValueEqual(says, Uplink.State.NOTHING, "with a crystal that moves 0 FE a tick the Uplink");
        helper.assertValueEqual(Uplink.look(player, coupler), Uplink.State.CHARGING, "the rig: with the rate put back the Uplink");
        helper.succeed();
    }

    private static FluxCouplerMenu opens(GameTestHelper helper, ServerPlayer player) {
        ModItems.FLUX_COUPLER.get().use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        if (player.containerMenu instanceof FluxCouplerMenu window) {
            return window;
        }
        throw new GameTestAssertException("the rig: the coupler's window did not open");
    }

    /**
     * The window that is open hears of the player's own hand by the next tick: the next pass may be a minute off. And it looks once
     * a tick however often the switch is pressed, since a look walks every network the player is part of.
     */
    @GameTest(template = ARENA)
    public static void theOpenWindowLooksAtAChangeOnceATick(GameTestHelper helper) {
        ServerPlayer player = above(helper, INJECTOR);
        ItemStack coupler = coupler(false, crystal(LEAD, 10), ItemStack.EMPTY);
        FluxCouplerItem.slots(coupler).setStackInSlot(FluxCouplerItem.SLOT_UPLINK, module(GearModule.UPLINK));
        player.setItemInHand(InteractionHand.MAIN_HAND, coupler);
        EnergyInjectorBlockEntity injector = injectorAt(helper, INJECTOR);
        network(helper, player, injector);
        injector.energyStorage().setEnergy(injector.energyStorage().capacity());
        FluxCouplerMenu window = opens(helper, player);
        Slot working = window.getSlot(FluxCouplerItem.SLOT_WORKING);
        helper.assertValueEqual(window.uplink(), Uplink.State.CHARGING, "what the window says as it opens");
        helper.startSequence()
                .thenExecuteAfter(1, () -> {
                    working.set(ItemStack.EMPTY);
                    window.broadcastChanges();
                    helper.assertValueEqual(window.uplink(), Uplink.State.NO_CRYSTAL, "what it says once the crystal was taken out by hand");
                    working.set(crystal(NICKEL, 0));
                    window.broadcastChanges();
                    helper.assertValueEqual(window.uplink(), Uplink.State.NO_CRYSTAL, "what it says after a second change in one tick, not looked at yet");
                })
                .thenExecuteAfter(1, () -> {
                    window.broadcastChanges();
                    helper.assertValueEqual(window.uplink(), Uplink.State.CHARGING, "what it says of the second change a tick later");
                })
                .thenSucceed();
    }

    private static void says(ServerPlayer player, Uplink.State right, String how, List<String> wrong) {
        ModItems.FLUX_COUPLER.get().use(player.level(), player, InteractionHand.MAIN_HAND);
        Uplink.State says = player.containerMenu instanceof FluxCouplerMenu window ? window.uplink() : null;
        if (says != right) {
            wrong.add(how + " it says " + says + ", not " + right);
        }
    }

    // ---- worn

    /** Worn it charges what is carried, and what is worn beside it. */
    @GameTest(template = ARENA, timeoutTicks = 100)
    public static void aWornCouplerChargesWhatIsCarriedAndWorn(GameTestHelper helper) {
        ServerPlayer player = testPlayer(helper);
        ItemStack coupler = WornCurios.at(player, wear(player, coupler(false, full(LEAD), ItemStack.EMPTY)));
        ItemStack carried = ForeignInventories.Cell.of(0, 1);
        player.getInventory().setItem(BACKPACK, carried);
        ItemStack worn = ForeignInventories.Cell.of(0, 1);
        if (WornCurios.isThere()) {
            LOGGER.info("a battery worn beside the coupler: NOT LOOKED AT among the pack's mods, where no slot of Curios takes our stand-in");
        } else {
            worn = WornCurios.at(player, wear(player, worn));
        }
        List<ItemStack> batteries = WornCurios.isThere() ? List.of(carried) : List.of(carried, worn);
        long before = inHand(coupler);
        helper.startSequence()
                .thenExecuteFor(FluxCouplerItem.intervalTicks(), () -> tick(player))
                .thenExecute(() -> {
                    List<Integer> held = batteries.stream().map(CouplerUplinkTests::stored).toList();
                    helper.assertTrue(held.stream().allMatch(fe -> fe > 0), "FE in the carried and the worn battery after a second of a worn coupler: " + held);
                    helper.assertValueEqual(before - inHand(coupler), held.stream().mapToLong(fe -> fe).sum(), "FE the crystal gave, beside what the batteries got");
                })
                .thenSucceed();
    }

    /** A right click on it where it is worn opens its window, once the click is through; what is changed there is changed on what is worn. */
    @GameTest(template = ARENA, timeoutTicks = 60)
    public static void aRightClickOnAWornCouplerOpensIt(GameTestHelper helper) {
        ServerPlayer player = testPlayer(helper);
        ItemStack carried = coupler(false, ItemStack.EMPTY, ItemStack.EMPTY);
        player.getInventory().setItem(BACKPACK, carried);
        IItemHandler places = ForeignInventories.wears(player);
        int place = wear(player, coupler(false, ItemStack.EMPTY, ItemStack.EMPTY));
        ItemStack worn = WornCurios.at(player, place);
        Slot slot = new SlotItemHandler(places, place, 0, 0);
        List<Boolean> others = List.of(
                carried.overrideOtherStackedOnMe(ItemStack.EMPTY, player.inventoryMenu.getSlot(BACKPACK), ClickAction.SECONDARY, player, SlotAccess.NULL),
                worn.overrideOtherStackedOnMe(ItemStack.EMPTY, slot, ClickAction.PRIMARY, player, SlotAccess.NULL),
                worn.overrideOtherStackedOnMe(ModItems.LEAD_FLUX_CRYSTAL.toStack(), slot, ClickAction.SECONDARY, player, SlotAccess.NULL));
        helper.assertValueEqual(others, List.of(false, false, false),
                "whether it takes a right click in the inventory, a left click where it is worn, and a right click with something in the cursor");
        helper.assertTrue(worn.overrideOtherStackedOnMe(ItemStack.EMPTY, slot, ClickAction.SECONDARY, player, SlotAccess.NULL),
                "a right click with an empty cursor on a worn coupler does nothing");
        helper.assertTrue(player.containerMenu == player.inventoryMenu, "the window opened in the middle of the click it was made with");
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(player.containerMenu instanceof FluxCouplerMenu, "the click opened no window of the coupler"))
                .thenExecute(() -> {
                    FluxCouplerMenu window = (FluxCouplerMenu) player.containerMenu;
                    helper.assertTrue(window.coupler() == worn, "the window is of " + window.coupler() + ", not of the worn one");
                    helper.assertValueEqual(ItemWindowTests.untold(player), List.of(), "places of the player's inventory the window of a worn coupler tells nothing of");
                    player.getInventory().setItem(0, ModItems.ENERGY_UPGRADE.toStack(3));
                    window.quickMoveStack(player, FluxCouplerItem.SLOT_COUNT + 27);
                    window.broadcastChanges();
                    helper.assertValueEqual(List.of(in(worn, FluxCouplerItem.SLOT_UPGRADE).getCount(), in(carried, FluxCouplerItem.SLOT_UPGRADE).getCount(),
                            player.getInventory().countItem(ModItems.ENERGY_UPGRADE.get())), List.of(3, 0, 0),
                            "Energy Upgrades in the worn one, in the carried one and left in the inventory after a shift-click in the window");
                    helper.assertTrue(window.stillValid(player), "the window of what is worn does not stay open");
                    places.extractItem(place, 1, false);
                    helper.assertTrue(!window.stillValid(player), "the window stays open on a coupler that is no longer worn");
                })
                .thenSucceed();
    }
}
