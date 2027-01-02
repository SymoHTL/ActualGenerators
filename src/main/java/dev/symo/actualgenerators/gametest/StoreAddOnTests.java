package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.logistics.FilterContents;
import dev.symo.actualgenerators.machine.MachineSummary;
import dev.symo.actualgenerators.machine.MachineTier;
import dev.symo.actualgenerators.machine.multiblock.HatchDirection;
import dev.symo.actualgenerators.machine.multiblock.HatchKind;
import dev.symo.actualgenerators.machine.multiblock.StoreDoor;
import dev.symo.actualgenerators.menu.AddOnMenu;
import dev.symo.actualgenerators.menu.AddOnTabs;
import dev.symo.actualgenerators.menu.CompressionAddOnMenu;
import dev.symo.actualgenerators.menu.CraftingAddOnMenu;
import dev.symo.actualgenerators.menu.DepotMenu;
import dev.symo.actualgenerators.menu.HatchMenu;
import dev.symo.actualgenerators.menu.MachineLayout;
import dev.symo.actualgenerators.menu.PadWindowText;
import dev.symo.actualgenerators.menu.VoidAddOnMenu;
import dev.symo.actualgenerators.network.SetKeepPayload;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.stats.Ledger;
import dev.symo.actualgenerators.stats.Subject;
import dev.symo.actualgenerators.storage.CraftingGrid;
import dev.symo.actualgenerators.storage.CrateBlockEntity;
import dev.symo.actualgenerators.storage.DepotStock;
import dev.symo.actualgenerators.storage.FluidLayer;
import dev.symo.actualgenerators.storage.ItemFamily;
import dev.symo.actualgenerators.storage.LayeredTank;
import dev.symo.actualgenerators.storage.StoreAddOn;
import dev.symo.actualgenerators.storage.StoreAddOnBlockEntity;
import dev.symo.actualgenerators.storage.StoreBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.network.handling.ServerPayloadContext;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalLong;

/**
 * The add-ons of the stores: where one goes, which of two counts, what Compression makes one number, and that a Void
 * Add-on destroys what it is set to and never anything else. The Crafting Add-on has {@link CraftingAddOnTests}.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class StoreAddOnTests {
    private static final String ARENA = "arena";
    private static final String FIELD = "field";
    private static final BlockPos CORNER = new BlockPos(1, 1, 1);
    private static final int STANDS = 5;
    private static final long SEED = 20_270_102L;
    private static final ItemStack DIRT = new ItemStack(Items.DIRT);
    private static final ItemStack COBBLESTONE = new ItemStack(Items.COBBLESTONE);

    private StoreAddOnTests() {
    }

    private static Block block(StoreAddOn kind) {
        return ModBlocks.STORE_ADD_ONS.get(kind).get();
    }

    private static void clear(GameTestHelper helper, BlockPos last) {
        BlockPos.betweenClosed(CORNER, last).forEach(pos -> helper.setBlock(pos, Blocks.AIR));
        Plot.all(helper, ItemEntity.class).forEach(Entity::discard);
    }

    /** The side of a wall's block that looks out of the store. */
    private static Direction outward(StoreRigs.Store rig, BlockPos pos) {
        BlockPos in = pos.subtract(rig.corner());
        int last = rig.size() - 1;
        return in.getY() == last ? Direction.UP : in.getZ() == 0 ? Direction.NORTH : in.getZ() == last ? Direction.SOUTH : in.getX() == 0 ? Direction.WEST
                : in.getX() == last ? Direction.EAST : Direction.DOWN;
    }

    private static ServerPlayer player(GameTestHelper helper) {
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        player.setGameMode(GameType.SURVIVAL);
        // Within reach of what is clicked, and what falls down beside them lies on the test's own floor.
        player.setPos(helper.absolutePos(CORNER.offset(2, 1, 4)).getBottomCenter());
        return player;
    }

    /** What was said over the hotbar since {@code from} lines had been. */
    private static List<String> heardSince(ServerPlayer player, int from) {
        List<String> heard = LogicPadTests.heard(player);
        return List.copyOf(heard.subList(from, heard.size()));
    }

    // ------------------------------------------------------------------ where one goes

    /**
     * Each kind on every casing of the shell of each of the three stores, sneak-clicked in: a place of the floor and of the crown takes
     * it where the store takes that kind, and hands the casing back; anywhere else it stays in the hand and the line over the hotbar
     * says why. Of fifteen that are in there one counts, the others say that they do nothing, the store stands on, and where the one
     * that counts goes, another takes over.
     */
    @GameTest(template = ARENA, timeoutTicks = 400)
    public static void anAddOnGoesIntoFloorAndCrownOfAStoreThatTakesItAndNowhereElse(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        var sequence = helper.startSequence();
        for (StoreAddOn kind : StoreAddOn.values()) {
            List<StoreRigs.Store> rigs = new ArrayList<>();
            Map<StoreRigs.Store, List<BlockPos>> went = new LinkedHashMap<>();
            sequence.thenExecute(() -> {
                        clear(helper, new BlockPos(8, 8, 8));
                        rigs.add(StoreRigs.tank(helper, CORNER, 3).lay(HatchKind.FLUID));
                        StoreRigs.Store vault = StoreRigs.vault(helper, CORNER.east(4), 3);
                        StoreRigs.rack(helper, vault.inside(0, 0, 0), 0);
                        rigs.add(vault.lay(HatchKind.ENERGY));
                        StoreRigs.Store depot = StoreRigs.depot(helper, CORNER.south(5), 3);
                        StoreRigs.crate(helper, depot.inside(0, 0, 0), ItemStack.EMPTY, 0);
                        rigs.add(depot.lay(HatchKind.ITEM));
                    })
                    .thenExecuteAfter(STANDS, () -> rigs.forEach(rig -> went.put(rig, letInto(helper, player, rig, kind))))
                    .thenExecuteAfter(STANDS, () -> went.forEach((rig, places) -> oneOfThemCounts(helper, player, rig, kind, places)))
                    .thenExecuteAfter(STANDS, () -> went.forEach((rig, places) -> {
                        StoreBlockEntity store = rig.at(StoreBlockEntity.class);
                        if (!places.isEmpty()) {
                            helper.assertTrue(store.has(kind) && store.spare(kind) == places.size() - 2, "once the " + kind + " Add-on that counted is gone, another one of "
                                    + rig.controller() + " takes over, and " + (places.size() - 2) + " are spare, not " + store.spare(kind));
                            // And one more into a store that has one: it is told that it is too many.
                            BlockPos pos = places.getFirst();
                            player.getInventory().clearContent();
                            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(block(kind)));
                            int heard = LogicPadTests.heard(player).size();
                            StoreTests.click(helper, player, pos, outward(rig, pos), 0.5, 0.5, true);
                            helper.assertTrue(helper.getBlockState(pos).is(block(kind)), "a " + kind + " Add-on more goes in");
                            helper.assertValueEqual(heardSince(player, heard), List.of("message.actualgenerators.add_on.spare"), "what is said of one too many");
                        }
                    }));
        }
        sequence.thenSucceed();
    }

    private static List<BlockPos> letInto(GameTestHelper helper, ServerPlayer player, StoreRigs.Store rig, StoreAddOn kind) {
        StoreBlockEntity store = rig.at(StoreBlockEntity.class);
        boolean takes = store.acceptsAddOn(kind);
        List<BlockPos> went = new ArrayList<>();
        int refused = 0;
        int last = rig.size() - 1;
        for (BlockPos at : BlockPos.betweenClosed(rig.corner(), rig.corner().offset(last, last, last))) {
            BlockPos pos = at.immutable();
            if (!helper.getBlockState(pos).is(ModBlocks.MACHINE_CASING.get()) && !helper.getBlockState(pos).is(store.shellCasing())) {
                continue;
            }
            Item before = helper.getBlockState(pos).getBlock().asItem();
            int y = pos.getY() - rig.corner().getY();
            boolean fits = takes && (y == 0 || y == last);
            String where = "a " + kind + " Add-on on " + pos.subtract(rig.corner()).toShortString() + " of " + rig.controller();
            player.getInventory().clearContent();
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(block(kind)));
            int heard = LogicPadTests.heard(player).size();
            StoreTests.click(helper, player, pos, outward(rig, pos), 0.5, 0.5, true);
            helper.assertValueEqual(helper.getBlockState(pos).is(block(kind)), fits, where + " is in the wall");
            helper.assertValueEqual(player.getInventory().countItem(block(kind).asItem()), fits ? 0 : 1, where + ": how many are still held");
            helper.assertValueEqual(player.getInventory().countItem(before), fits ? 1 : 0, where + ": how many of the old block are in the bag");
            helper.assertValueEqual(heardSince(player, heard), fits ? List.of() : List.of(takes ? "message.actualgenerators.add_on.not_here"
                    : "message.actualgenerators.hatch.not_this_kind"), where + ": what is said");
            if (fits) {
                went.add(pos);
            } else {
                refused++;
            }
        }
        helper.assertTrue(went.size() == (takes ? 15 : 0) && went.size() + refused >= 15, "the rig: " + went.size() + " places took one and " + refused + " did not");
        return went;
    }

    private static void oneOfThemCounts(GameTestHelper helper, ServerPlayer player, StoreRigs.Store rig, StoreAddOn kind, List<BlockPos> places) {
        StoreBlockEntity store = rig.at(StoreBlockEntity.class);
        helper.assertValueEqual(store.has(kind), !places.isEmpty(), rig.controller() + " has a " + kind + " Add-on");
        if (places.isEmpty()) {
            return;
        }
        helper.assertValueEqual(store.spare(kind), places.size() - 1, "how many " + kind + " Add-ons in " + rig.controller() + " are too many");
        BlockPos counts = null;
        player.getInventory().clearContent();
        for (BlockPos pos : places) {
            StoreAddOnBlockEntity addOn = EnergyBalanceTests.at(helper, pos, StoreAddOnBlockEntity.class);
            int heard = LogicPadTests.heard(player).size();
            StoreTests.click(helper, player, pos, outward(rig, pos), 0.5, 0.5, false);
            boolean opened = player.containerMenu instanceof AddOnMenu window && window.addOn() == addOn;
            player.closeContainer();
            helper.assertValueEqual(opened, addOn.store() == store, "a click on the " + kind + " Add-on at " + pos + " opens its window");
            helper.assertValueEqual(heardSince(player, heard), opened ? List.of() : List.of("message.actualgenerators.add_on.spare"), "what the one at " + pos + " says");
            if (opened) {
                helper.assertTrue(counts == null, "a second " + kind + " Add-on counts as well: " + counts + " and " + pos);
                counts = pos;
            }
        }
        helper.assertTrue(counts != null && helper.absolutePos(counts).equals(store.placeOf(kind)), "the one that opens is the one that counts: " + counts);
        // That one goes, and its place is the first of the list from here on.
        helper.setBlock(counts, ModBlocks.MACHINE_CASING.get());
        places.remove(counts);
        places.addFirst(counts);
    }

    /** One that stands in no store says so and opens nothing, and what lies in it is there when it is taken down, swapped or moved over. */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void whatLiesInAnAddOnIsThereWhateverBecomesOfIt(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        List<BlockPos> alone = new ArrayList<>();
        for (StoreAddOn kind : StoreAddOn.values()) {
            BlockPos pos = new BlockPos(1 + 2 * kind.ordinal(), 1, 9);
            helper.setBlock(pos, block(kind));
            alone.add(pos);
            int heard = LogicPadTests.heard(player).size();
            StoreTests.click(helper, player, pos, Direction.UP, 0.5, 0.5, false);
            helper.assertTrue(player.containerMenu == player.inventoryMenu, "a " + kind + " Add-on with no store round it opens no window");
            helper.assertValueEqual(heardSince(player, heard), List.of("message.actualgenerators.add_on.no_store"), "what a " + kind + " Add-on in no store says");
        }
        ItemStack filter = StoreRigs.only(DIRT);
        StoreRigs.Store rig = StoreRigs.tank(helper, CORNER, 3).with(StoreAddOn.VOID).lay(HatchKind.FLUID);
        BlockPos pos = rig.addOnPos(StoreAddOn.VOID);
        Map<String, Runnable> ends = new LinkedHashMap<>();
        ends.put("broken by hand", () -> {
            player.getInventory().clearContent();
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.NETHERITE_PICKAXE));
            helper.assertTrue(player.gameMode.destroyBlock(helper.absolutePos(pos)), "the rig: it breaks");
        });
        ends.put("swapped for a hatch", () -> {
            player.getInventory().clearContent();
            player.setItemInHand(InteractionHand.MAIN_HAND, ModBlocks.hatch(HatchKind.FLUID, HatchDirection.INPUT, MachineTier.NONE).toStack());
            StoreTests.click(helper, player, pos, outward(rig, pos), 0.5, 0.5, true);
            helper.assertFalse(helper.getBlockState(pos).is(block(StoreAddOn.VOID)), "the rig: a hatch takes its place");
        });
        ends.put("swapped for another add-on", () -> {
            player.getInventory().clearContent();
            StoreAddOn other = StoreAddOn.CRAFTING;
            helper.setBlock(rig.controllerPos(), Blocks.AIR);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(block(other)));
            StoreTests.click(helper, player, pos, outward(rig, pos), 0.5, 0.5, true);
            helper.assertTrue(helper.getBlockState(pos).is(block(other)), "the rig: the other add-on takes its place");
        });
        var sequence = helper.startSequence().thenIdle(STANDS);
        ends.forEach((how, end) -> sequence.thenExecute(() -> {
                    helper.setBlock(pos, block(StoreAddOn.VOID));
                    rig.addOn(StoreAddOn.VOID).filter().setStackInSlot(0, filter.copy());
                })
                .thenExecuteAfter(STANDS, () -> {
                    helper.assertTrue(rig.tank().has(StoreAddOn.VOID), "the rig: the tank counts it");
                    Plot.all(helper, ItemEntity.class).forEach(Entity::discard);
                    end.run();
                })
                .thenExecuteAfter(1, () -> {
                    int there = Plot.all(helper, ItemEntity.class).stream().map(ItemEntity::getItem).filter(stack -> ItemStack.isSameItemSameComponents(stack, filter))
                            .mapToInt(ItemStack::getCount).sum() + player.getInventory().items.stream().filter(stack -> ItemStack.isSameItemSameComponents(stack, filter))
                            .mapToInt(ItemStack::getCount).sum();
                    helper.assertValueEqual(there, 1, "Filters there once the Void Add-on with one in it was " + how);
                    int blocks = Plot.all(helper, ItemEntity.class).stream().map(ItemEntity::getItem).filter(stack -> stack.is(block(StoreAddOn.VOID).asItem()))
                            .mapToInt(ItemStack::getCount).sum() + player.getInventory().countItem(block(StoreAddOn.VOID).asItem());
                    helper.assertValueEqual(blocks, 1, "Void Add-ons there once it was " + how);
                }));
        sequence.thenSucceed();
    }

    // ------------------------------------------------------------------ Compression

    /**
     * Every kind the recipes know in more than one form, put into two Depots that stand side by side: without the add-on each form is a
     * number and a Crate of its own, and with it they are one. Either way each of them gives back what went in, form by form. Of a form
     * that is more by itself than the Depot has room for (a block packed seven times over) none goes in.
     */
    @GameTest(template = FIELD, timeoutTicks = 200)
    public static void theFormsOfAKindAreOneNumberWithACompressionAddOnAlone(GameTestHelper helper) {
        StoreRigs.Store plain = StoreRigs.depot(helper, new BlockPos(2, 1, 2), 5);
        StoreRigs.Store packs = StoreRigs.depot(helper, new BlockPos(12, 1, 2), 5).with(StoreAddOn.COMPRESSION);
        for (StoreRigs.Store rig : List.of(plain, packs)) {
            rig.inside().forEach(pos -> StoreRigs.crate(helper, pos.immutable(), ItemStack.EMPTY, 0));
            rig.lay(HatchKind.ITEM);
        }
        helper.startSequence().thenExecuteAfter(STANDS, () -> {
            var level = helper.getLevel();
            List<ItemFamily> families = ItemFamily.read(level.getRecipeManager(), level.registryAccess()).values().stream().distinct()
                    .filter(family -> family.forms().size() > 1).toList();
            List<String> wrong = new ArrayList<>();
            for (ItemFamily family : families) {
                String name = family.forms().get(family.main()).getItem().toString();
                for (StoreRigs.Store rig : List.of(plain, packs)) {
                    DepotStock stock = rig.depot().stock();
                    String where = name + (rig == packs ? " with the add-on: " : " without the add-on: ");
                    long aCrate = CrateBlockEntity.capacityFor(family, StoreBlockEntity.together(stock.crateCount()));
                    long all = 0;
                    int[] in = new int[family.forms().size()];
                    for (int form = 0; form < in.length; form++) {
                        ItemStack one = family.forms().get(form);
                        int count = 10 + form;
                        in[form] = rig == packs ? (int) Math.min(count, (aCrate * stock.crateCount() - all) / family.unit(form)) : count;
                        all += in[form] * family.unit(form);
                        int went = stock.insert(one, count, false);
                        if (went != in[form]) {
                            wrong.add(where + went + " of " + count + " " + one + " went in and not " + in[form]);
                        }
                    }
                    // One that was emptied in this tick keeps its slot until the next.
                    long kinds = stock.holdings().stream().filter(holding -> holding.count() > 0).count();
                    int filled = stock.crateCount() - stock.emptyCrates();
                    int wanted = rig == packs ? 1 : in.length;
                    long crates = rig == packs ? Math.ceilDiv(all, aCrate) : in.length;
                    if (kinds != wanted || filled != crates) {
                        wrong.add(where + kinds + " numbers in " + filled + " Crates, not " + wanted + " in " + crates);
                    }
                    for (int form = family.forms().size() - 1; form >= 0; form--) {
                        ItemStack one = family.forms().get(form);
                        long held = rig == packs ? all / family.unit(form) : in[form];
                        DepotStock.Holding holding = stock.holdingOf(one);
                        if (stock.held(one) != held || holding == null || holding.count() != (rig == packs ? all : held)) {
                            wrong.add(where + stock.held(one) + " of " + one + " and not " + held);
                            continue;
                        }
                        int out = stock.extract(holding, holding.family().formOf(one), in[form], false);
                        all -= out * family.unit(form);
                        if (out != in[form]) {
                            wrong.add(where + "gives " + out + " of " + one + " back, not " + in[form]);
                        }
                    }
                    if (stock.emptyCrates() != stock.crateCount()) {
                        wrong.add(where + "something is left: " + StandingStores.holds(rig.depot()));
                    }
                    helper.assertTrue(wrong.isEmpty(), "what is wrong of the first kind with anything wrong: " + wrong);
                }
            }
            helper.assertTrue(families.size() > 20, "the rig: only " + families.size() + " kinds with more than one form");
        }).thenSucceed();
    }

    /**
     * The add-on goes in and out of a Depot with iron in all its forms, gold and dirt, over and over, and every time as much is in it as
     * before; no Crate is broken open and nothing lies on the floor. What makes no whole ingot without it is named in the Depot's window,
     * comes out of the Crate last, and counts with the rest again as soon as the add-on is back.
     */
    @GameTest(template = FIELD, timeoutTicks = 400)
    public static void puttingACompressionAddOnInOrTakingItOutChangesNoNumber(GameTestHelper helper) {
        StoreRigs.Store rig = StoreRigs.depot(helper, new BlockPos(2, 1, 2), 5).with(StoreAddOn.COMPRESSION);
        for (int crate = 0; crate < 6; crate++) {
            StoreRigs.crate(helper, rig.inside(crate % 3, crate / 3, 0), ItemStack.EMPTY, 0);
        }
        rig.lay(HatchKind.ITEM);
        ServerPlayer player = player(helper);
        List<Map<String, Long>> held = new ArrayList<>();
        var sequence = helper.startSequence().thenExecuteAfter(STANDS, () -> {
            DepotStock stock = rig.depot().stock();
            put(helper, stock, Items.IRON_NUGGET, 7);
            put(helper, stock, Items.IRON_INGOT, 300);
            put(helper, stock, Items.IRON_BLOCK, 20);
            put(helper, stock, Items.GOLD_NUGGET, 100);
            put(helper, stock, Items.DIRT, 64);
            held.add(StandingStores.holds(rig.depot()));
            helper.assertValueEqual(held.getFirst(), Map.of("minecraft:iron_nugget", 7L + 300 * 9 + 20 * 81, "minecraft:gold_nugget", 100L, "minecraft:dirt", 64L),
                    "what is in the Depot with its add-on, in the smallest forms");
        });
        for (int round = 0; round < 4; round++) {
            boolean goesIn = round % 2 == 1;
            String when = "after the add-on went " + (goesIn ? "in" : "out") + " for the " + (round / 2 + 1) + ". time";
            sequence.thenExecute(() -> helper.setBlock(rig.addOnPos(StoreAddOn.COMPRESSION), goesIn ? block(StoreAddOn.COMPRESSION) : ModBlocks.MACHINE_CASING.get()))
                    .thenExecuteAfter(STANDS, () -> {
                        DepotStock stock = rig.depot().stock();
                        helper.assertValueEqual(stock.compresses(), goesIn, "the rig: it has its add-on " + when);
                        helper.assertValueEqual(StandingStores.holds(rig.depot()), held.getFirst(), "what the Depot holds " + when);
                        helper.assertTrue(Plot.all(helper, ItemEntity.class).isEmpty(), "something lies on the floor " + when);
                        DepotStock.Holding iron = stock.holdingOf(new ItemStack(Items.IRON_INGOT));
                        helper.assertValueEqual(iron.odd(), goesIn ? 0L : 7L, "nuggets that make no whole ingot " + when);
                        helper.assertValueEqual(stock.held(new ItemStack(Items.IRON_INGOT)), 480L, "ingots " + when);
                        helper.assertValueEqual(stock.held(new ItemStack(Items.GOLD_INGOT)), 11L, "gold ingots " + when);
                        rig.depot().setChanged();
                        oddOnesInTheWindow(helper, player, rig, goesIn);
                    });
        }
        sequence.thenExecute(() -> helper.setBlock(rig.addOnPos(StoreAddOn.COMPRESSION), ModBlocks.MACHINE_CASING.get()))
                .thenExecuteAfter(STANDS, () -> {
                    // Nuggets of now are a kind of their own, and go into a Crate of their own.
                    DepotStock stock = rig.depot().stock();
                    int empty = stock.emptyCrates();
                    put(helper, stock, Items.IRON_NUGGET, 5);
                    helper.assertValueEqual(stock.emptyCrates(), empty - 1, "empty Crates after five new nuggets");
                    helper.assertValueEqual(stock.held(new ItemStack(Items.IRON_NUGGET)), 5L, "nuggets, of which there are new ones");
                    helper.assertValueEqual(stock.holdingOf(new ItemStack(Items.IRON_INGOT)).odd(), 7L, "and the odd ones of before");
                    List<Item> order = new ArrayList<>();
                    DepotStock.Holding iron = stock.holdingOf(new ItemStack(Items.IRON_INGOT));
                    while (iron != null && iron.count() > 0) {
                        helper.assertTrue(stock.extract(iron, 0, 64, false) > 0, "an ingot comes out while there is one");
                        order.add(Items.IRON_INGOT);
                        iron = stock.holdingOf(new ItemStack(Items.IRON_INGOT));
                    }
                    helper.assertValueEqual(order.size(), 8, "the rig: stacks of ingots that came out");
                    helper.assertValueEqual(stock.held(new ItemStack(Items.IRON_NUGGET)), 12L, "nuggets once the last ingot is out of their Crate");
                    helper.assertValueEqual(stock.extract(stock.holdingOf(new ItemStack(Items.IRON_NUGGET)), 0, 64, false), 12, "and they come out, last");
                })
                .thenSucceed();
    }

    private static void put(GameTestHelper helper, DepotStock stock, Item item, int count) {
        helper.assertValueEqual(stock.insert(new ItemStack(item), count, false), count, "the rig: " + item + " that went in");
    }

    /** The cell of the ingots in the Depot's own window says how many nuggets lie beside them and make no whole one. */
    private static void oddOnesInTheWindow(GameTestHelper helper, ServerPlayer player, StoreRigs.Store rig, boolean compresses) {
        DepotStock.Holding iron = rig.depot().stock().holdingOf(new ItemStack(Items.IRON_INGOT));
        DepotMenu window = new DepotMenu(1, player.getInventory(), rig.depot());
        window.list().update(List.of(new DepotMenu.Row(0, iron.family().forms(), iron.count(), iron.oddOnes().copyWithCount((int) iron.odd()))));
        DepotMenu.Cell ingots = window.list().cells().stream().filter(cell -> cell.stack().is(Items.IRON_INGOT)).findFirst().orElseThrow();
        ItemStack odd = window.list().oddBeside(ingots);
        helper.assertTrue(compresses ? odd.isEmpty() : odd.is(Items.IRON_NUGGET) && odd.getCount() == 7, "what the window says lies beside the ingots: " + odd);
        helper.assertValueEqual(ingots.count(), 480L, "ingots in the window");
    }

    // ------------------------------------------------------------------ Void

    /** What is to come of so much that is offered: how much stays and how much is destroyed. Worked out here from the words of the window alone. */
    private record Fate(long stays, long gone) {
        static Fate of(long offered, long held, long room, boolean destroys, boolean above, long keep) {
            if (!destroys || held <= 0) {
                return new Fate(Math.min(offered, room), 0);
            }
            if (!above) {
                long stays = Math.min(offered, room);
                return new Fate(stays, offered - stays);
            }
            long missing = Math.min(offered, Math.max(0, keep - held));
            long stays = Math.min(missing, room);
            return new Fate(stays, stays < missing ? 0 : offered - stays);
        }
    }

    private static final int[] AMOUNTS = {1, 2, 9, 64, 99, 640, 5_000, 65_536, 300_000, 5_000_000, Integer.MAX_VALUE};
    private static final long[] KEEPS = {1, 10, 1_000, 65_536, 100_000, 3_000_000, 1_000_000_000_000L};

    /**
     * A Depot with a Void Add-on set to this and that, and some of five kinds offered to its stock, its hatch and its plan for a pattern,
     * at random: what stays, what is gone and what is refused is what the window says it does, what was asked first is what happens, what
     * lies in there never gets less, and the statistics name it as destroyed and not as come in.
     */
    @GameTest(template = FIELD, timeoutTicks = 200)
    public static void aVoidAddOnInADepotDestroysWhatItIsSetToAndNothingElse(GameTestHelper helper) {
        StoreRigs.Store rig = StoreRigs.depot(helper, new BlockPos(2, 1, 2), 5).with(StoreAddOn.VOID);
        List<CrateBlockEntity> crates = new ArrayList<>();
        for (int crate = 0; crate < 4; crate++) {
            crates.add(StoreRigs.crate(helper, rig.inside(crate % 3, crate / 3, 0), ItemStack.EMPTY, 0));
        }
        rig.lay(HatchKind.ITEM);
        List<ItemStack> kinds = List.of(DIRT, COBBLESTONE, new ItemStack(Items.IRON_NUGGET), new ItemStack(Items.IRON_INGOT), new ItemStack(Items.ENDER_PEARL));
        helper.startSequence().thenExecuteAfter(STANDS, () -> {
            RandomSource random = RandomSource.create(SEED);
            StoreAddOnBlockEntity addOn = rig.addOn(StoreAddOn.VOID);
            DepotStock stock = rig.depot().stock();
            Ledger ledger = StatisticsTests.look(rig.depot());
            Map<Item, Long> held = new LinkedHashMap<>();
            List<String> wrong = new ArrayList<>();
            long came = 0;
            long gone = 0;
            int destroying = 0;
            int refused = 0;
            for (int step = 0; step < 4_000 && wrong.size() < 10; step++) {
                if (step % 20 == 0) {
                    addOn.setAbove(random.nextBoolean());
                    addOn.setKeep(KEEPS[random.nextInt(KEEPS.length)]);
                    addOn.filter().setStackInSlot(0, random.nextBoolean() ? ItemStack.EMPTY : StoreRigs.only(kinds.get(random.nextInt(kinds.size()))));
                }
                ItemStack kind = kinds.get(random.nextInt(kinds.size()));
                long there = held.getOrDefault(kind.getItem(), 0L);
                if (random.nextInt(4) == 0) {
                    if (there > 0) {
                        int out = stock.extract(stock.holdingOf(kind), 0, (int) Math.min(there, AMOUNTS[random.nextInt(AMOUNTS.length)]), false);
                        held.compute(kind.getItem(), (item, before) -> before == out ? null : before - out);
                    }
                    continue;
                }
                ItemStack filter = addOn.filter().getStackInSlot(0);
                boolean destroys = filter.isEmpty() || dev.symo.actualgenerators.item.FilterItem.contents(filter).entries().getFirst().pictureName().equals(kind.getHoverName());
                int offered = AMOUNTS[random.nextInt(AMOUNTS.length)];
                long capacity = CrateBlockEntity.capacityFor(ItemFamily.alone(kind), StoreBlockEntity.together(crates.size()));
                long room = crates.stream().filter(crate -> crate.isEmpty() || ItemStack.isSameItem(crate.family().forms().getFirst(), kind))
                        .mapToLong(crate -> capacity - crate.count()).sum();
                Fate fate = Fate.of(offered, there, room, destroys, addOn.isAbove(), addOn.keep(rig.depot()));
                boolean byHatch = random.nextBoolean();
                StoreDoor.Trial<ItemStack> trial = stock.trial();
                long tried = trial.put(kind, offered);
                long asked;
                long taken;
                if (byHatch) {
                    IItemHandler in = StoreTests.items(helper, rig.crown(), Direction.UP);
                    int slot = stock.slotFor(kind);
                    if (slot < 0) {
                        // No slot of the door is for it: that is a refusal too.
                        asked = taken = 0;
                    } else {
                        asked = offered - in.insertItem(slot, kind.copyWithCount(offered), true).getCount();
                        taken = offered - in.insertItem(slot, kind.copyWithCount(offered), false).getCount();
                    }
                } else {
                    asked = stock.insert(kind, offered, true);
                    taken = stock.insert(kind, offered, false);
                }
                long wanted = fate.stays + fate.gone;
                long now = stock.held(kind);
                if (taken != wanted || tried != wanted || asked > wanted || !byHatch && asked != wanted || now != there + fate.stays || !stock.isFor(kind)) {
                    wrong.add("step " + step + ", " + offered + " " + kind + (byHatch ? " by the hatch" : "") + " with " + there + " there, room for " + room + ", "
                            + (addOn.isAbove() ? "above " + addOn.keep(rig.depot()) : "when full") + (destroys ? "" : " and not for it") + ": " + tried + " tried, " + asked + " asked, "
                            + taken + " taken and " + now + " there then, not " + fate);
                    break;
                }
                if (fate.stays > 0) {
                    held.merge(kind.getItem(), fate.stays, Long::sum);
                }
                came += fate.stays;
                gone += fate.gone;
                destroying += fate.gone > 0 ? 1 : 0;
                refused += wanted < offered ? 1 : 0;
            }
            ActualGenerators.LOGGER.info("[prop] a Void Add-on in a Depot destroyed {} times and refused {} times", destroying, refused);
            helper.assertTrue(wrong.isEmpty(), wrong.size() + " wrong: " + wrong);
            helper.assertTrue(destroying > 200 && refused > 200, "the rig: it destroyed " + destroying + " times and refused " + refused);
            rig.depot().counting().watch(helper.getLevel().getGameTime() + Ledger.SECOND);
            helper.assertValueEqual(StatisticsTests.sumNow(ledger, Subject.ITEMS_VOIDED), gone, "what the statistics name as destroyed");
            helper.assertValueEqual(StatisticsTests.sumNow(ledger, Subject.ITEMS_IN), came, "what the statistics name as come in");
        }).thenSucceed();
    }

    /** The same of the fluids of a Stratum Tank, which share one room. */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void aVoidAddOnInATankDestroysWhatItIsSetToAndNothingElse(GameTestHelper helper) {
        StoreRigs.Store rig = StoreRigs.tank(helper, CORNER, 3).with(StoreAddOn.VOID).lay(HatchKind.FLUID);
        List<Fluid> kinds = List.of(Fluids.WATER, Fluids.LAVA);
        helper.startSequence().thenExecuteAfter(STANDS, () -> {
            RandomSource random = RandomSource.create(SEED);
            StoreAddOnBlockEntity addOn = rig.addOn(StoreAddOn.VOID);
            LayeredTank tank = rig.tank().tank();
            Ledger ledger = StatisticsTests.look(rig.tank());
            Map<Fluid, Long> held = new LinkedHashMap<>();
            List<String> wrong = new ArrayList<>();
            long came = 0;
            long gone = 0;
            int destroying = 0;
            int refused = 0;
            for (int step = 0; step < 4_000 && wrong.size() < 10; step++) {
                if (step % 20 == 0) {
                    addOn.setAbove(random.nextBoolean());
                    addOn.setKeep(KEEPS[random.nextInt(KEEPS.length)]);
                    addOn.filter().setStackInSlot(0, random.nextBoolean() ? ItemStack.EMPTY : StoreRigs.only(new FluidStack(kinds.get(random.nextInt(2)), 1)));
                }
                Fluid kind = kinds.get(random.nextInt(2));
                FluidStack offered = new FluidStack(kind, AMOUNTS[random.nextInt(AMOUNTS.length)]);
                long there = held.getOrDefault(kind, 0L);
                if (random.nextInt(4) == 0) {
                    int out = tank.drain(offered, FluidAction.EXECUTE).getAmount();
                    held.computeIfPresent(kind, (fluid, before) -> before == out ? null : before - out);
                    continue;
                }
                ItemStack filter = addOn.filter().getStackInSlot(0);
                boolean destroys = filter.isEmpty() || dev.symo.actualgenerators.item.FilterItem.allowsFluid(filter, offered, dev.symo.actualgenerators.logistics.PadAction.IN);
                long room = tank.capacity() - held.values().stream().mapToLong(Long::longValue).sum();
                Fate fate = Fate.of(offered.getAmount(), there, room, destroys, addOn.isAbove(), addOn.keep(rig.tank()));
                int tried = tank.trial().put(offered, offered.getAmount());
                var door = random.nextBoolean() ? tank : helper.getLevel().getCapability(net.neoforged.neoforge.capabilities.Capabilities.FluidHandler.BLOCK,
                        helper.absolutePos(rig.crown()), Direction.UP);
                int asked = door.fill(offered, FluidAction.SIMULATE);
                int taken = door.fill(offered, FluidAction.EXECUTE);
                long wanted = fate.stays + fate.gone;
                if (taken != wanted || tried != wanted || asked != wanted || tank.amountOf(offered) != there + fate.stays) {
                    wrong.add("step " + step + ", " + offered + (door == tank ? "" : " by the hatch") + " with " + there + " there, room for " + room + ", "
                            + (addOn.isAbove() ? "above " + addOn.keep(rig.tank()) : "when full") + (destroys ? "" : " and not for it") + ": " + tried + " tried, " + asked + " asked, "
                            + taken + " taken and " + tank.amountOf(offered) + " there then, not " + fate);
                    break;
                }
                if (fate.stays > 0) {
                    held.merge(kind, fate.stays, Long::sum);
                }
                came += fate.stays;
                gone += fate.gone;
                destroying += fate.gone > 0 ? 1 : 0;
                refused += wanted < offered.getAmount() ? 1 : 0;
            }
            ActualGenerators.LOGGER.info("[prop] a Void Add-on in a tank destroyed {} times and refused {} times", destroying, refused);
            helper.assertTrue(wrong.isEmpty(), wrong.size() + " wrong: " + wrong);
            helper.assertTrue(destroying > 200 && refused > 200, "the rig: it destroyed " + destroying + " times and refused " + refused);
            rig.tank().counting().watch(helper.getLevel().getGameTime() + Ledger.SECOND);
            helper.assertValueEqual(StatisticsTests.sumNow(ledger, Subject.FLUIDS_VOIDED), gone, "what the statistics name as destroyed");
            helper.assertValueEqual(StatisticsTests.sumNow(ledger, Subject.FLUIDS_IN), came, "what the statistics name as come in");
        }).thenSucceed();
    }

    /**
     * Whatever a player puts in with their own hands stays in them where there is no room: a click and a shift-click in the Depot's two
     * windows and on its front, and a bucket at the tank. And what waited in a hatch for its store to stand is not destroyed as that does.
     */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void nothingPutInByHandIsDestroyed(GameTestHelper helper) {
        StoreRigs.Store depot = StoreRigs.depot(helper, CORNER, 3).with(StoreAddOn.VOID, StoreAddOn.CRAFTING);
        StoreRigs.crate(helper, depot.inside(0, 0, 0), ItemStack.EMPTY, 0);
        depot.lay(HatchKind.ITEM);
        StoreRigs.Store tank = StoreRigs.tank(helper, CORNER.east(4), 3).with(StoreAddOn.VOID).lay(HatchKind.FLUID);
        ServerPlayer player = player(helper);
        helper.startSequence()
                .thenExecuteAfter(STANDS, () -> {
                    DepotStock stock = depot.depot().stock();
                    fillUp(stock, DIRT);
                    LayeredTank fluids = tank.tank().tank();
                    fluids.fill(new FluidStack(Fluids.WATER, (int) fluids.capacity()), FluidAction.EXECUTE);
                    long dirt = stock.held(DIRT);
                    helper.assertValueEqual(stock.insert(DIRT, 5, true), 5, "the rig: a pipe is told that more dirt is taken");
                    helper.assertValueEqual(fluids.fill(new FluidStack(Fluids.WATER, 5), FluidAction.SIMULATE), 5, "the rig: and more water");
                    depot.addOn(StoreAddOn.VOID).setAbove(true);
                    depot.addOn(StoreAddOn.VOID).setKeep(10);
                    for (var window : List.of(new DepotMenu(1, player.getInventory(), depot.depot()), new CraftingAddOnMenu(2, player.getInventory(), depot.addOn(StoreAddOn.CRAFTING)))) {
                        String where = " in the " + window.getClass().getSimpleName();
                        player.getInventory().clearContent();
                        player.containerMenu = window;
                        window.setCarried(DIRT.copyWithCount(64));
                        window.clickMenuButton(player, DepotMenu.BUTTON_PUT);
                        window.clickMenuButton(player, DepotMenu.BUTTON_PUT_ONE);
                        helper.assertValueEqual(window.getCarried().getCount(), 64, "dirt on the cursor after a click on the full list" + where);
                        window.broadcastChanges();
                        helper.assertValueEqual(((dev.symo.actualgenerators.menu.DepotList.Window) window).refused(), DepotMenu.Refusal.NO_ROOM, "what is said of it" + where);
                        window.setCarried(ItemStack.EMPTY);
                        player.getInventory().setItem(9, DIRT.copyWithCount(64));
                        Slot slot = window.slots.stream().filter(one -> one.getItem().is(Items.DIRT)).findFirst().orElseThrow();
                        window.clicked(slot.index, 0, ClickType.QUICK_MOVE, player);
                        helper.assertValueEqual(player.getInventory().countItem(Items.DIRT), 64, "dirt in the bag after a shift-click" + where);
                        player.containerMenu = player.inventoryMenu;
                    }
                    player.getInventory().clearContent();
                    player.setItemInHand(InteractionHand.MAIN_HAND, DIRT.copyWithCount(64));
                    StoreTests.click(helper, player, depot.controllerPos(), Direction.NORTH, 0.5, 0.5, false);
                    player.closeContainer();
                    helper.assertValueEqual(player.getInventory().countItem(Items.DIRT), 64, "dirt held after a click on the front");
                    helper.assertValueEqual(stock.held(DIRT), dirt, "dirt in the Depot after all of it");
                    for (BlockPos pos : List.of(tank.controllerPos(), tank.crown())) {
                        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.WATER_BUCKET));
                        StoreTests.click(helper, player, pos, pos.equals(tank.crown()) ? Direction.UP : Direction.NORTH, 0.5, 0.5, false);
                        player.closeContainer();
                        helper.assertTrue(player.getMainHandItem().is(Items.WATER_BUCKET), "a bucket of water on the full tank at " + pos + " leaves " + player.getMainHandItem());
                    }
                    // The front block goes: its hatch is one of its own, and takes what the store has no room for.
                    helper.setBlock(depot.controllerPos(), Blocks.AIR);
                })
                .thenExecuteAfter(STANDS, () -> {
                    var hatch = depot.hatch(depot.crown());
                    helper.assertTrue(hatch.items() != null && hatch.items().insertItem(0, DIRT.copyWithCount(20), false).isEmpty(), "the rig: a hatch of no store takes dirt");
                    helper.setBlock(depot.controllerPos(), ModBlocks.DEPOT.get().defaultBlockState()
                            .setValue(dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlock.FACING, Direction.NORTH));
                })
                .thenExecuteAfter(30, () -> {
                    helper.assertTrue(depot.depot().has(StoreAddOn.VOID), "the rig: it stands again and has its add-on");
                    helper.assertValueEqual(depot.hatch(depot.crown()).items().getStackInSlot(0).getCount(), 20, "dirt that waits in the hatch of the full Depot");
                })
                .thenSucceed();
    }

    private static void fillUp(DepotStock stock, ItemStack kind) {
        long capacity = CrateBlockEntity.capacityFor(ItemFamily.alone(kind), StoreBlockEntity.together(stock.crateCount())) * stock.crateCount();
        stock.insert(kind, 1, false);
        stock.insert(kind, (int) (capacity - 1), false);
    }

    /**
     * The window of a Void Add-on, in a Depot and in a tank: what is typed is set, whatever is no number from one up is turned down, and
     * the number the window shows means the same when it is typed back. A packet of another window sets nothing.
     */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void aVoidAddOnsWindowSetsWhatIsTyped(GameTestHelper helper) {
        StoreRigs.Store depot = StoreRigs.depot(helper, CORNER, 3).with(StoreAddOn.VOID);
        StoreRigs.crate(helper, depot.inside(0, 0, 0), ItemStack.EMPTY, 0);
        depot.lay(HatchKind.ITEM);
        StoreRigs.Store tank = StoreRigs.tank(helper, CORNER.east(4), 3).with(StoreAddOn.VOID).lay(HatchKind.FLUID);
        ServerPlayer player = player(helper);
        helper.startSequence().thenExecuteAfter(STANDS, () -> {
            Map<StoreRigs.Store, Long> starts = new LinkedHashMap<>(Map.of(depot, 65_536L, tank, 256_000L));
            starts.forEach((rig, start) -> {
                StoreAddOnBlockEntity addOn = rig.addOn(StoreAddOn.VOID);
                String where = " in " + rig.controller();
                StoreTests.click(helper, player, rig.addOnPos(StoreAddOn.VOID), Direction.SOUTH, 0.5, 0.5, false);
                if (!(player.containerMenu instanceof VoidAddOnMenu window)) {
                    throw new net.minecraft.gametest.framework.GameTestAssertException("the rig: a click opens its window, not " + player.containerMenu);
                }
                helper.assertTrue(!window.isAbove() && window.keep() == start, "a new one works when full, and has " + start + " ready" + where + ": " + window.keep());
                window.clickMenuButton(player, VoidAddOnMenu.BUTTON_ABOVE);
                helper.assertTrue(addOn.isAbove() && window.isAbove(), "the second row is lit by a click" + where);
                window.clickMenuButton(player, VoidAddOnMenu.BUTTON_WHEN_FULL);
                helper.assertTrue(!addOn.isAbove() && !window.isAbove(), "and the first" + where);
                for (String bad : List.of("", "0", "-5", "abc", "1/0", "3-3")) {
                    helper.assertValueEqual(window.typed(bad), OptionalLong.empty(), "what \"" + bad + "\" sets" + where);
                }
                helper.assertValueEqual(window.typed("64*4"), OptionalLong.of(256), "what \"64*4\" sets" + where);
                if (rig == tank) {
                    helper.assertValueEqual(window.typed("4B"), OptionalLong.of(4_000), "what \"4B\" sets" + where);
                }
                send(player, window.containerId + 1, 77);
                helper.assertValueEqual(addOn.keep(rig.at(StoreBlockEntity.class)), start, "the number after a packet that names another window" + where);
                for (long keep : new long[]{1, 9, 999, 1_000, 1_001, 65_536, 999_999, 1_234_567, 1_000_000_000, 999_999_999_999_999L, StoreBlockEntity.MOST_KEPT}) {
                    send(player, window.containerId, keep);
                    helper.assertValueEqual(addOn.keep(rig.at(StoreBlockEntity.class)), keep, "the number that was sent" + where);
                    helper.assertTrue(addOn.isAbove(), "whoever sets a number wants it" + where);
                    helper.assertValueEqual(window.keep(), keep, "the number the window has" + where);
                    for (String language : MachineWindowText.languages().keySet()) {
                        NumberTests.readIn(language, () -> {
                            String whole = Numbers.unmarked(window.keep());
                            helper.assertValueEqual(window.typed(whole), OptionalLong.of(keep), "what \"" + whole + "\" sets, which the box opens with" + where);
                            for (var form : window.numberLine().forms()) {
                                String shown = form.apply(Component.empty()).getString();
                                OptionalLong typed = window.typed(shown);
                                helper.assertTrue(typed.isPresent(), "\"" + shown + "\", which the window shows, is a number to type" + where + " in " + language);
                                addOn.setKeep(typed.getAsLong());
                                helper.assertTrue(window.numberLine().forms().stream().anyMatch(again -> again.apply(Component.empty()).getString().equals(shown)),
                                        "\"" + shown + "\" typed back is shown as another number" + where + " in " + language);
                                addOn.setKeep(keep);
                            }
                            return null;
                        });
                    }
                }
                for (long odd : new long[]{0, -1, Long.MIN_VALUE, Long.MAX_VALUE}) {
                    send(player, window.containerId, odd);
                    long now = addOn.keep(rig.at(StoreBlockEntity.class));
                    helper.assertTrue(now >= 1 && now <= StoreBlockEntity.MOST_KEPT, "a packet with " + odd + " sets " + now + where);
                }
                player.closeContainer();
            });
        }).thenSucceed();
    }

    private static void send(ServerPlayer player, int window, long keep) {
        SetKeepPayload.handle(new SetKeepPayload(window, keep), new ServerPayloadContext(player.connection, SetKeepPayload.TYPE.id()));
    }

    // ------------------------------------------------------------------ the windows

    /**
     * Every line of the three windows in every language: whatever a grid can be, every size a number can have, every item a Filter can
     * name alone. And in none of those states does one thing stand on another, hang over the edge or is too small to click, on the
     * smallest screen too.
     */
    @GameTest(template = ARENA, timeoutTicks = 400)
    public static void everyLineOfAnAddOnsWindowFits(GameTestHelper helper) {
        StoreRigs.Store depot = StoreRigs.depot(helper, CORNER, 3).with(StoreAddOn.values());
        StoreRigs.crate(helper, depot.inside(0, 0, 0), ItemStack.EMPTY, 0);
        depot.lay(HatchKind.ITEM);
        StoreRigs.Store tank = StoreRigs.tank(helper, CORNER.east(4), 3).with(StoreAddOn.VOID).lay(HatchKind.FLUID);
        ServerPlayer player = player(helper);
        helper.startSequence().thenExecuteAfter(STANDS, () -> {
            Map<String, String> failures = new LinkedHashMap<>();
            int[] measured = {0};
            List<String> wrong = new ArrayList<>();
            CompressionAddOnMenu compression = new CompressionAddOnMenu(1, player.getInventory(), depot.addOn(StoreAddOn.COMPRESSION));
            CraftingAddOnMenu crafting = new CraftingAddOnMenu(2, player.getInventory(), depot.addOn(StoreAddOn.CRAFTING));
            Map<StoreAddOn, AddOnMenu> windows = new EnumMap<>(Map.of(StoreAddOn.COMPRESSION, compression, StoreAddOn.CRAFTING, crafting,
                    StoreAddOn.VOID, new VoidAddOnMenu(3, player.getInventory(), depot.addOn(StoreAddOn.VOID))));
            windows.forEach((kind, window) -> laidOut(wrong, kind.id(), window));
            for (Map.Entry<String, Map<String, String>> language : MachineWindowText.languages().entrySet()) {
                windows.values().forEach(window -> {
                    drawn(window, language, failures, measured);
                    title(window, language, failures, measured);
                });
                for (int kinds : new int[]{0, 1, 2, 99, 1_000, 9_999, Short.MAX_VALUE}) {
                    compression.setData(3, kinds);
                    helper.assertValueEqual(compression.kinds(), kinds, "the rig: kinds the window tells of");
                    drawn(compression, language, failures, measured);
                }
                compression.setData(3, 0);
                for (StoreRigs.Store rig : List.of(depot, tank)) {
                    StoreAddOnBlockEntity addOn = rig.addOn(StoreAddOn.VOID);
                    VoidAddOnMenu voids = new VoidAddOnMenu(3, player.getInventory(), addOn);
                    for (boolean above : new boolean[]{false, true}) {
                        addOn.setAbove(above);
                        for (long keep : StoreTests.figures(StoreBlockEntity.MOST_KEPT)) {
                            addOn.setKeep(keep);
                            drawn(voids, language, failures, measured);
                        }
                        for (FilterContents.Entry entry : FilterTests.oneOfEveryKind()) {
                            addOn.filter().setStackInSlot(0, StoreRigs.filter(entry));
                            placed(voids, language, failures, measured);
                            laidOut(wrong, "the Void Add-on with a Filter", voids);
                        }
                        addOn.filter().setStackInSlot(0, ItemStack.EMPTY);
                    }
                }
                for (CraftingGrid.State state : CraftingGrid.State.values()) {
                    for (long enough : state == CraftingGrid.State.READY ? StoreTests.figures(Long.MAX_VALUE) : List.of(0L)) {
                        for (int anyOf : new int[]{0, 511}) {
                            for (int results : new int[]{1, CraftingGrid.MOST_RESULTS}) {
                                boolean first = results == 1;
                                crafting.setLook(new CraftingGrid.Look(Collections.nCopies(CraftingGrid.CELLS, DIRT), Collections.nCopies(CraftingGrid.CELLS, 9), anyOf,
                                        Collections.nCopies(results, DIRT), 0, state, enough, first, first));
                                drawn(crafting, language, failures, measured);
                                laidOut(wrong, "the Crafting Add-on " + state + " with " + results + " results", crafting);
                            }
                        }
                    }
                }
            }
            helper.assertTrue(wrong.isEmpty(), wrong.size() + " wrong: " + wrong.stream().distinct().limit(8).toList());
            if (!failures.isEmpty()) {
                helper.fail(PadWindowTests.LineCheck.report("the add-ons' windows", failures));
            }
            helper.assertTrue(measured[0] > 2_000, "the rig: only " + measured[0] + " lines measured");
        }).thenSucceed();
    }

    private static PadWindowTests.LineCheck check(AddOnMenu window, Map.Entry<String, Map<String, String>> language, Map<String, String> failures, int[] measured) {
        return new PadWindowTests.LineCheck(language.getKey(), language.getValue(), window.chrome(), failures, measured);
    }

    private static void drawn(AddOnMenu window, Map.Entry<String, Map<String, String>> language, Map<String, String> failures, int[] measured) {
        PadWindowTests.LineCheck check = check(window, language, failures, measured);
        for (PadWindowText.Line line : window.lines()) {
            check.fitsAsWritten(window.getClass().getSimpleName() + ", " + line.box().name(), line);
        }
    }

    /** With a thing's name in one of its lines, which another mod made as long as it liked: that one is cut. */
    private static void placed(AddOnMenu window, Map.Entry<String, Map<String, String>> language, Map<String, String> failures, int[] measured) {
        PadWindowTests.LineCheck check = check(window, language, failures, measured);
        window.lines().forEach(line -> check.placed(window.getClass().getSimpleName() + ", " + line.box().name(), line));
    }

    private static void title(AddOnMenu window, Map.Entry<String, Map<String, String>> language, Map<String, String> failures, int[] measured) {
        check(window, language, failures, measured).fitsSqueezed(window.getClass().getSimpleName() + ", title", window.titleLine(window.addOn().getDisplayName()));
    }

    /** Names of boxes that lie in another one and belong there. */
    private static final Map<String, String> IN = Map.of("number", "above");

    private static void laidOut(List<String> wrong, String what, AddOnMenu window) {
        List<MachineLayout.Box> boxes = new ArrayList<>(window.chrome());
        // The lines stand in boxes of their own; where one is written on a button it is a part of that.
        List<MachineLayout.Box> lines = window.lines().stream().map(PadWindowText.Line::box).toList();
        boxes.removeAll(lines);
        for (MachineLayout.Box line : lines) {
            List<MachineLayout.Box> under = boxes.stream().filter(box -> overlap(line, box)).toList();
            if (under.stream().anyMatch(box -> !PadWindowTests.inside(line, box))) {
                wrong.add(what + ": " + line + " is written over " + under);
            }
        }
        for (Slot slot : window.slots) {
            if (slot.isActive() && slot.x >= 0) {
                MachineLayout.Box at = new MachineLayout.Box("slot " + slot.index, slot.x - 1, slot.y - 1, 18, 18);
                if (boxes.stream().noneMatch(box -> box.x() == at.x() && box.y() == at.y())) {
                    boxes.add(at);
                }
            }
        }
        int right = window.width() + window.controllerTab().width();
        for (MachineLayout.Box box : boxes) {
            if (box.x() < 0 || box.y() < 0 || box.x() + box.width() > right || box.y() + box.height() > window.height()) {
                wrong.add(what + ": " + box + " hangs over the edge");
            }
            if (!box.name().matches(".*(picture|title|scroll|way down).*") && Math.min(box.width(), box.height()) < 12) {
                wrong.add(what + ": " + box + " is too small to click");
            }
            for (MachineLayout.Box other : boxes) {
                if (other != box && overlap(box, other) && !other.name().equals(IN.get(box.name())) && !box.name().equals(IN.get(other.name()))) {
                    wrong.add(what + ": " + box + " and " + other + " lie in one place");
                }
            }
        }
        if (!MachineLayout.hasRoom(MachineLayout.NARROWEST_SCREEN, window.width(), 0, window.controllerTab().width()) || window.height() > 240) {
            wrong.add(what + " is larger than the smallest screen");
        }
    }

    private static boolean overlap(MachineLayout.Box one, MachineLayout.Box other) {
        return one.x() < other.x() + other.width() && other.x() < one.x() + one.width() && one.y() < other.y() + other.height() && other.y() < one.y() + one.height();
    }

    // ------------------------------------------------------------------ counts in longs

    /**
     * What a store tells of itself past the slots: every kind once and its whole number, beyond what an int holds too, and as much of it
     * at once as is there. The line of a tooltip mod has the largest first, and no more of them than it has room for.
     */
    @GameTest(template = FIELD, timeoutTicks = 200)
    public static void aStoreTellsItsWholeNumbers(GameTestHelper helper) {
        StoreRigs.Store depot = StoreRigs.depot(helper, new BlockPos(2, 1, 2), 5).with(StoreAddOn.COMPRESSION).with(dev.symo.actualgenerators.storage.StorageRing.EXOTIC_MATTER);
        depot.inside().forEach(pos -> StoreRigs.crate(helper, pos.immutable(), ItemStack.EMPTY, 0));
        depot.lay(HatchKind.ITEM);
        StoreRigs.Store tank = StoreRigs.tank(helper, new BlockPos(12, 1, 2), 5).with(dev.symo.actualgenerators.storage.StorageRing.EXOTIC_MATTER).lay(HatchKind.FLUID);
        helper.startSequence().thenExecuteAfter(STANDS, () -> {
            DepotStock stock = depot.depot().stock();
            for (int time = 0; time < 3; time++) {
                put(helper, stock, Items.DIRT, Integer.MAX_VALUE);
            }
            put(helper, stock, Items.IRON_INGOT, 10);
            put(helper, stock, Items.IRON_NUGGET, 4);
            long dirt = 3L * Integer.MAX_VALUE;
            Map<Item, Long> told = new LinkedHashMap<>();
            stock.eachKind((kind, count) -> told.merge(kind.getItem(), count, Long::sum));
            helper.assertValueEqual(told, Map.of(Items.DIRT, dirt, Items.IRON_INGOT, 10L), "every kind once, with its whole number");
            helper.assertValueEqual(stock.take(DIRT, dirt + 5, true), dirt, "as much dirt at once as is there, asked");
            helper.assertValueEqual(stock.take(DIRT, dirt - 7, false), dirt - 7, "as much dirt at once as is asked for");
            helper.assertValueEqual(stock.held(DIRT), 7L, "dirt left");
            helper.assertValueEqual(stock.take(COBBLESTONE, 5, false), 0L, "cobblestone, of which there is none");

            LayeredTank fluids = tank.tank().tank();
            FluidStack water = new FluidStack(Fluids.WATER, Integer.MAX_VALUE);
            for (int time = 0; time < 3; time++) {
                fluids.fill(water, FluidAction.EXECUTE);
            }
            fluids.fill(new FluidStack(Fluids.LAVA, 1_000), FluidAction.EXECUTE);
            Map<Fluid, Long> layers = new LinkedHashMap<>();
            fluids.eachKind((kind, amount) -> layers.merge(kind.getFluid(), amount, Long::sum));
            helper.assertValueEqual(layers, Map.of(Fluids.WATER, dirt, Fluids.LAVA, 1_000L), "every fluid once, with its whole number");
            helper.assertValueEqual(fluids.take(water, dirt + 5, true), dirt, "as much water at once as is there, asked");
            helper.assertValueEqual(fluids.take(water, dirt - 7, false), dirt - 7, "as much water at once as is asked for");
            helper.assertValueEqual(fluids.layers().stream().filter(layer -> layer.is(water)).mapToLong(FluidLayer::amount).sum(), 7L, "water left");

            put(helper, stock, Items.DIRT, Integer.MAX_VALUE);
            put(helper, stock, Items.DIRT, Integer.MAX_VALUE);
            List<Item> others = net.minecraft.core.registries.BuiltInRegistries.ITEM.stream().filter(item -> item.getDefaultMaxStackSize() == 64
                    && ItemFamily.of(helper.getLevel(), new ItemStack(item)).forms().size() == 1 && item != Items.DIRT && !(item.getDefaultInstance().isEmpty())).limit(25).toList();
            others.forEach(item -> put(helper, stock, item, 3));
            List<MachineSummary.Stock> shown = MachineSummary.stocksOf(depot.depot());
            helper.assertValueEqual(shown.getFirst().count(), 7L + 2L * Integer.MAX_VALUE, "the number of the first in a tooltip");
            helper.assertTrue(shown.getFirst().kind().is(Items.DIRT) && shown.size() == 27, "the largest first, and each kind once: " + shown.size());
            for (int place = 1; place < shown.size(); place++) {
                helper.assertTrue(shown.get(place).count() <= shown.get(place - 1).count(), "a tooltip has the larger number first");
            }
        }).thenSucceed();
    }

    /** From the store's window to an add-on's, from there to the next and by the first tab back to the store: each tab opens its own. */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void everyTabOpensItsWindowAndLeadsBack(GameTestHelper helper) {
        StoreRigs.Store rig = StoreRigs.depot(helper, CORNER, 3).with(StoreAddOn.values());
        StoreRigs.crate(helper, rig.inside(0, 0, 0), ItemStack.EMPTY, 0);
        rig.lay(HatchKind.ITEM);
        ServerPlayer player = player(helper);
        var sequence = helper.startSequence().thenIdle(STANDS);
        for (StoreAddOn from : StoreAddOn.values()) {
            for (StoreAddOn to : StoreAddOn.values()) {
                // A tick each: a player is given so many windows in one and no more.
                sequence.thenExecuteAfter(1, () -> {
                    dev.symo.actualgenerators.menu.Windows.open(player, rig.depot());
                    helper.assertTrue(player.containerMenu instanceof DepotMenu window && window.addOns().equals(List.of(StoreAddOn.values())),
                            "the Depot's window has a tab for each: " + player.containerMenu);
                    player.containerMenu.clickMenuButton(player, AddOnTabs.button(from));
                    isOpen(helper, player, from);
                    player.containerMenu.clickMenuButton(player, AddOnTabs.button(to));
                    isOpen(helper, player, to);
                    dev.symo.actualgenerators.menu.Windows.back(player);
                    helper.assertTrue(player.containerMenu instanceof DepotMenu, "one window back from the " + to + " Add-on is the Depot's, however many tabs were open: "
                            + player.containerMenu);
                    player.containerMenu.clickMenuButton(player, AddOnTabs.button(from));
                    player.containerMenu.clickMenuButton(player, HatchMenu.BUTTON_CONTROLLER);
                    helper.assertTrue(player.containerMenu instanceof DepotMenu, "the first tab is the Depot's, from " + from + ": " + player.containerMenu);
                    dev.symo.actualgenerators.menu.Windows.back(player);
                    helper.assertTrue(player.containerMenu == player.inventoryMenu, "and there is no window behind that: " + player.containerMenu);
                }).thenExecuteAfter(1, () -> {
                    // Opened by a click on the block there is nothing behind it, and its neighbors stand beside it. The Depot's is a window on.
                    StoreTests.click(helper, player, rig.addOnPos(from), Direction.SOUTH, 0.5, 0.5, false);
                    isOpen(helper, player, from);
                    var before = player.containerMenu;
                    before.clickMenuButton(player, AddOnTabs.button(to));
                    isOpen(helper, player, to);
                    helper.assertTrue(from != to || player.containerMenu == before, "the tab of the page that is open does nothing");
                    player.containerMenu.clickMenuButton(player, HatchMenu.BUTTON_CONTROLLER);
                    helper.assertTrue(player.containerMenu instanceof DepotMenu, "the first tab is the Depot's, from " + to + ": " + player.containerMenu);
                    dev.symo.actualgenerators.menu.Windows.back(player);
                    isOpen(helper, player, to);
                    dev.symo.actualgenerators.menu.Windows.back(player);
                    helper.assertTrue(player.containerMenu == player.inventoryMenu, "and there is no window behind the one that was clicked: " + player.containerMenu);
                });
            }
        }
        sequence.thenSucceed();
    }

    private static void isOpen(GameTestHelper helper, ServerPlayer player, StoreAddOn kind) {
        helper.assertTrue(player.containerMenu instanceof AddOnMenu window && window.opened() == kind && window.formed(),
                "the tab of the " + kind + " Add-on opens its window, not " + player.containerMenu);
        helper.assertTrue(player.containerMenu.stillValid(player), "the window of the " + kind + " Add-on stays open");
    }
}
