package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.machine.UpgradeType;
import dev.symo.actualgenerators.machine.multiblock.HatchBlockEntity;
import dev.symo.actualgenerators.recipe.ChemicalRecipe.Kind;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModFluids;
import dev.symo.actualgenerators.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;

import static dev.symo.actualgenerators.gametest.CompatTests.AE2_INVENTORY;
import static dev.symo.actualgenerators.gametest.CompatTests.AE2_PATTERNS;
import static dev.symo.actualgenerators.gametest.CompatTests.AE2_PROVIDER_LOGIC;
import static dev.symo.actualgenerators.gametest.CompatTests.AE2_STACK;
import static dev.symo.actualgenerators.gametest.CompatTests.ae2Fluid;
import static dev.symo.actualgenerators.gametest.CompatTests.call;
import static dev.symo.actualgenerators.gametest.CompatTests.item;
import static dev.symo.actualgenerators.gametest.CompatTests.key;
import static dev.symo.actualgenerators.gametest.CompatTests.providerAt;
import static dev.symo.actualgenerators.gametest.ShowroomFactory.only;
import static dev.symo.actualgenerators.gametest.ShowroomStations.door;
import static dev.symo.actualgenerators.gametest.ShowroomStations.send;
import static dev.symo.actualgenerators.gametest.ShowroomStations.take;

/**
 * The Factory's Workshop: an AE2 network that crafts by itself. It has no drive: two Storage Buses
 * at the back of the {@link ShowroomWarehouse Depot} and two at the Stratum Tank are all the
 * storage it knows. An ME Interface with a Crafting Card keeps {@link #BOARDS} Circuit Boards and
 * {@link #CRATES} Crates, a pad takes them from there to the shop, and the Interface has the next
 * ones made: AE2's own way to keep a stock, nobody asks for anything.
 *
 * <p>One Pattern Provider with one pad on it works two Refineries, two Chemical Reactors and
 * Mekanism's Energized Smelter. Which machine a pattern goes to is said by the Filters of their
 * pads, as one chain. A board is seven steps from the
 * cane: sugar, ethanol, ethylene, polymer, and glass and its panes beside them.
 */
public final class ShowroomWorkshop extends ShowroomFactory.Hall {
    private static final List<String> NEEDS = List.of("ae2", "mekanism");
    private static final Vec3i CORNER = new Vec3i(60, 0, 0);
    private static final int WIDE = 34;

    /** What the Interface keeps, and what the shop takes of each. */
    private static final int BOARDS = 16;
    private static final int CRATES = 4;
    private static final int BOARDS_IN_THE_SHOP = 64;
    private static final int CRATES_IN_THE_SHOP = 16;
    /** Laid into the Depot, each worth the glass of two Crates: many more than the shop has room for. */
    private static final int CASINGS = 64;
    /** The glass of the first Crates and of the first boards' panes. */
    private static final int FIRST_GLASS = 32;

    // The AE2 network: a row of cable behind its devices, all of which look at the street.
    private static final int ROW = 9;
    private static final BlockPos CONTROLLER = new BlockPos(6, 2, ROW);
    private static final BlockPos ACCEPTOR = CONTROLLER.above();
    private static final BlockPos TERMINAL_CABLE = new BlockPos(2, 2, ROW);
    private static final BlockPos INTERFACE = new BlockPos(4, 2, ROW - 1);
    private static final List<BlockPos> CPUS = List.of(new BlockPos(8, 2, ROW - 1), new BlockPos(10, 2, ROW - 1));
    private static final BlockPos CRAFTING = new BlockPos(13, 2, ROW - 1);
    private static final BlockPos PROCESSING = new BlockPos(17, 2, ROW - 1);

    // The shop, and the machines behind the row.
    private static final BlockPos BOARD_CRATE = new BlockPos(22, 2, ROW - 1);
    private static final BlockPos CRATE_CRATE = new BlockPos(25, 2, ROW - 1);
    private static final int MACHINES_Z = 15;
    /** The Refineries small and the Reactors one size up: a plant's box holds FE by its size, and that has to fill first. */
    private static final int REFINERY_STOP = 1;
    private static final int REACTOR_STOP = 2;
    private static final int PLANT_SPEED = 4;
    private static final BlockPos ETHANOL = new BlockPos(4, 2, MACHINES_Z);
    private static final BlockPos ETHYLENE = new BlockPos(11, 2, MACHINES_Z);
    private static final BlockPos POLYMER = new BlockPos(17, 2, MACHINES_Z);
    private static final BlockPos BOARD = new BlockPos(24, 2, MACHINES_Z);
    private static final BlockPos SMELTER = new BlockPos(31, 2, MACHINES_Z);

    ShowroomWorkshop(ShowroomFactory factory) {
        super(factory, "workshop", CORNER, new Vec3i(WIDE, 12, ShowroomFactory.DEEP));
    }

    @Override
    public @Nullable String unavailable() {
        return NEEDS.stream().filter(mod -> !ModList.get().isLoaded(mod)).findFirst().map(mod -> "needs " + mod).orElse(null);
    }

    @Override
    boolean amongMods() {
        return true;
    }

    @Override
    void furnish(GameTestHelper helper) {
        ServerPlayer player = CompatTests.aPlayerWhoCanBeToldThings(helper);
        devices(helper, player);
        cables(helper, player);
        machines(helper, player);
        shop(helper);

        sign(2, 7, "ME Terminal:", "it shows what", "is in the", "Warehouse");
        sign(4, 7, "ME Interface:", "keeps 16 boards", "and 4 Crates,", "all by itself");
        sign(9, 7, "Two Crafting", "CPUs, one for", "each of them", "");
        sign(13, 7, "Assemblers:", "sugar, planks,", "chest, panes,", "glass, Crate");
        sign(17, 7, "One pad sends", "5 patterns to", "5 machines, by", "their Filters");
        sign(23, 7, "The shop:", "64 boards and", "16 Crates, then", "all of it rests");
        sign(5, MACHINES_Z - 1, "Refinery:", "sugar + water", "> ethanol", "");
        sign(12, MACHINES_Z - 1, "Refinery:", "ethanol", "> ethylene, and", "water goes back");
        sign(19, MACHINES_Z - 1, "Reactor:", "ethylene", "> polymer", "");
        sign(26, MACHINES_Z - 1, "Reactor:", "polymer, pane,", "copper", "> Circuit Board");
        sign(31, MACHINES_Z - 1, "Mekanism:", "sand > glass", "", "");
    }

    // ------------------------------------------------------------------ the AE2 network

    private void devices(GameTestHelper helper, ServerPlayer player) {
        CompatTests.place(helper, player, CONTROLLER, "ae2:controller", Direction.SOUTH);
        CompatTests.place(helper, player, ACCEPTOR, "ae2:energy_acceptor", Direction.SOUTH);
        CompatTests.place(helper, player, INTERFACE, "ae2:interface", Direction.SOUTH);
        for (BlockPos cpu : CPUS) {
            CompatTests.place(helper, player, cpu, "ae2:4k_crafting_storage", Direction.NORTH);
            CompatTests.place(helper, player, cpu.above(), "ae2:crafting_accelerator", Direction.NORTH);
        }
        CompatTests.place(helper, player, CRAFTING, "ae2:pattern_provider", Direction.SOUTH);
        for (Direction side : List.of(Direction.WEST, Direction.EAST, Direction.UP)) {
            CompatTests.place(helper, player, CRAFTING.relative(side), "ae2:molecular_assembler", Direction.SOUTH);
        }
        CompatTests.place(helper, player, PROCESSING, "ae2:pattern_provider", Direction.SOUTH);

        powered("AE2 power", ACCEPTOR, Direction.UP);
        send(pad("Boards, Crates", INTERFACE, Direction.UP), ShowroomFactory.GOODS, TransferKind.ITEM);
        PadFace jobs = pad("AE2 patterns", PROCESSING, Direction.UP);
        for (TransferKind kind : List.of(TransferKind.ITEM, TransferKind.FLUID)) {
            door(jobs, ShowroomFactory.JOBS, kind);
            take(jobs, ShowroomFactory.RESULTS, kind, 0);
        }
    }

    /** From the backs of the two stores along the wall behind them, and the row; a bus on every hatch, the terminal at the street. */
    private void cables(GameTestHelper helper, ServerPlayer player) {
        List<BlockPos> hatches = ShowroomWarehouse.backDoors().stream().map(hatch -> hatch.offset(ShowroomWarehouse.CORNER)
                .subtract(CORNER)).toList();
        int back = hatches.stream().mapToInt(hatch -> hatch.getZ() + 1).max().orElseThrow();
        LinkedHashSet<BlockPos> cables = new LinkedHashSet<>();
        for (BlockPos hatch : hatches) {
            for (int z = hatch.getZ() + 1; z <= back; z++) {
                cables.add(new BlockPos(hatch.getX(), 2, z));
            }
        }
        for (int x = hatches.stream().mapToInt(Vec3i::getX).min().orElseThrow(); x <= 1; x++) {
            cables.add(new BlockPos(x, 2, back));
        }
        for (int z = back; z >= ROW; z--) {
            cables.add(new BlockPos(1, 2, z));
        }
        for (int x = 1; x <= PROCESSING.getX(); x++) {
            if (x != CONTROLLER.getX()) {
                cables.add(new BlockPos(x, 2, ROW));
            }
        }
        for (BlockPos cable : cables) {
            CompatTests.click(helper, player, new ItemStack(item("ae2:fluix_glass_cable")), cable.below(), Direction.UP, true);
            CompatTests.assertStands(helper, cable, CompatTests.block("ae2:cable_bus"));
        }
        hatches.forEach(hatch -> part(helper, player, "ae2:storage_bus", hatch.south(), Direction.NORTH));
        part(helper, player, "ae2:terminal", TERMINAL_CABLE, Direction.NORTH);
    }

    private static void part(GameTestHelper helper, ServerPlayer player, String id, BlockPos cable, Direction side) {
        CompatTests.click(helper, player, new ItemStack(item(id)), cable, side, true);
        if (call("appeng.api.parts.PartHelper", null, "getPart", helper.getLevel(), helper.absolutePos(cable), side) == null) {
            throw new GameTestAssertException("the rig: no " + id + " on the cable at " + cable);
        }
    }

    // ------------------------------------------------------------------ the machines and the shop

    private void machines(GameTestHelper helper, ServerPlayer player) {
        MultiblockRigs.PlantHatches ethanol = plant(helper, "Refinery for ethanol", Kind.REFINING, ETHANOL);
        job(pad("Sugar", ethanol.itemIn(), ethanol.inAway()), Items.SUGAR);
        job(pad("Water", ethanol.fluidIn(), ethanol.inAway()), Fluids.WATER);
        send(pad("Ethanol", ethanol.fluidOut(), ethanol.outAway()), ShowroomFactory.RESULTS, TransferKind.FLUID);

        MultiblockRigs.PlantHatches ethylene = plant(helper, "Refinery for ethylene", Kind.REFINING, ETHYLENE);
        job(pad("Ethanol in", ethylene.fluidIn(), ethylene.inAway()), ModFluids.ETHANOL.source().get());
        lets(helper, ethylene.fluidOut(), ModFluids.ETHYLENE.source().get());
        send(pad("Ethylene", ethylene.fluidOut(), ethylene.outAway()), ShowroomFactory.RESULTS, TransferKind.FLUID);
        // The water it makes beside it is no part of the pattern: a hatch of its own sends it back to the Stratum Tank.
        BlockPos water = ethylene.power().above();
        helper.setBlock(water, ModBlocks.FLUID_OUTPUT_HATCH.get());
        lets(helper, water, Fluids.WATER);
        send(pad("Water back", water, ethylene.powerAway()), ShowroomFactory.STORE, TransferKind.FLUID);

        MultiblockRigs.PlantHatches polymer = plant(helper, "Reactor for polymer", Kind.REACTING, POLYMER);
        job(pad("Ethylene in", polymer.fluidIn(), polymer.inAway()), ModFluids.ETHYLENE.source().get());
        send(pad("Polymer", polymer.itemOut(), polymer.outAway()), ShowroomFactory.RESULTS, TransferKind.ITEM);

        MultiblockRigs.PlantHatches board = plant(helper, "Reactor for boards", Kind.REACTING, BOARD);
        job(pad("Board parts", board.itemIn(), board.inAway()), ModItems.POLYMER.get(), Items.GLASS_PANE, Items.COPPER_INGOT);
        send(pad("Circuit Boards", board.itemOut(), board.outAway()), ShowroomFactory.RESULTS, TransferKind.ITEM);

        CompatTests.place(helper, player, SMELTER, "mekanism:energized_smelter", Direction.SOUTH);
    }

    private MultiblockRigs.PlantHatches plant(GameTestHelper helper, String name, Kind kind, BlockPos corner) {
        int stop = kind == Kind.REFINING ? REFINERY_STOP : REACTOR_STOP;
        MultiblockRigs.PlantHatches hatches = MultiblockRigs.PlantHatches.of(corner, kind, stop);
        BlockPos controller = MultiblockRigs.plantController(corner, kind, stop);
        stands(name, controller, ShowroomPlants.plant(helper, kind, corner, stop));
        ShowroomStations.upgrade(helper, controller, UpgradeType.SPEED, PLANT_SPEED);
        later(hatches.power(), hatches.powerAway());
        return hatches;
    }

    /** Power once the ore line has its own: without that one the Factory burns no cobblestone and makes no steel. */
    private void later(BlockPos on, Direction side) {
        powered("Workshop power", on, side).link(ShowroomFactory.MACHINES, TransferKind.ENERGY).setPriority(-1);
    }

    /** A pad that takes these out of the patterns and leaves the rest to the other machines. */
    private static void job(PadFace pad, Item... items) {
        take(pad, ShowroomFactory.JOBS, TransferKind.ITEM, 0);
        filter(pad, ShowroomFactory.JOBS, TransferKind.ITEM, only(items));
    }

    private static void job(PadFace pad, Fluid fluid) {
        take(pad, ShowroomFactory.JOBS, TransferKind.FLUID, 0);
        filter(pad, ShowroomFactory.JOBS, TransferKind.FLUID, StoreRigs.only(new FluidStack(fluid, 1)));
    }

    /** A Filter in the hatch itself: only this fluid gets into it. */
    private static void lets(GameTestHelper helper, BlockPos hatch, Fluid fluid) {
        EnergyBalanceTests.at(helper, hatch, HatchBlockEntity.class).filter()
                .setStackInSlot(0, StoreRigs.only(new FluidStack(fluid, 1)));
    }

    private void shop(GameTestHelper helper) {
        shelf(helper, "Shop: boards", BOARD_CRATE, ModItems.CIRCUIT_BOARD.get(), BOARDS_IN_THE_SHOP);
        shelf(helper, "Shop: Crates", CRATE_CRATE, ModBlocks.CRATE.get().asItem(), CRATES_IN_THE_SHOP);
    }

    private void shelf(GameTestHelper helper, String label, BlockPos at, Item goods, int most) {
        helper.setBlock(at, ModBlocks.CRATE.get());
        PadFace pad = pad(label, at, Direction.UP);
        take(pad, ShowroomFactory.GOODS, TransferKind.ITEM, most);
        filter(pad, ShowroomFactory.GOODS, TransferKind.ITEM, only(goods));
    }

    // ------------------------------------------------------------------ what needs the other mods' blocks to have ticked

    @Override
    public boolean finishes() {
        return true;
    }

    /** The patterns, the Interface's stock and its card, and the pads on the smelter, whose faces are read off the machine. */
    @Override
    public void finish() {
        GameTestHelper helper = helper();
        smelter(helper);
        put(helper, PROCESSING, List.of(
                processing(List.of(water(1_000), one(Items.SUGAR, 4)), List.of(fluid(ModFluids.ETHANOL.source().get(), 500))),
                processing(List.of(fluid(ModFluids.ETHANOL.source().get(), 500)), List.of(fluid(ModFluids.ETHYLENE.source().get(), 250))),
                processing(List.of(fluid(ModFluids.ETHYLENE.source().get(), 250)), List.of(one(ModItems.POLYMER.get(), 1))),
                processing(List.of(one(ModItems.POLYMER.get(), 1), one(Items.GLASS_PANE, 1), one(Items.COPPER_INGOT, 1)),
                        List.of(one(ModItems.CIRCUIT_BOARD.get(), 1))),
                processing(List.of(one(Items.SAND, 1)), List.of(one(Items.GLASS, 1)))));
        Item steel = ModItems.STEEL_INGOT.get();
        Item glass = ModBlocks.FLUX_GLASS.get().asItem();
        put(helper, CRAFTING, List.of(
                crafting(helper, Items.SUGAR_CANE),
                crafting(helper, Items.OAK_LOG),
                crafting(helper, Items.OAK_PLANKS, Items.OAK_PLANKS, Items.OAK_PLANKS, Items.OAK_PLANKS, Items.AIR, Items.OAK_PLANKS,
                        Items.OAK_PLANKS, Items.OAK_PLANKS, Items.OAK_PLANKS),
                crafting(helper, Items.GLASS, Items.GLASS, Items.GLASS, Items.GLASS, Items.GLASS, Items.GLASS),
                crafting(helper, Items.GLASS, Items.GLASS, Items.GLASS, Items.GLASS, ModItems.MACHINE_CASING.get(), Items.GLASS, Items.GLASS,
                        Items.GLASS, Items.GLASS),
                crafting(helper, steel, glass, steel, glass, Items.CHEST, glass, steel, glass, steel)));
        // Nothing in the Factory fires bricks, which a casing is made with; and one smelter takes 200 ticks for a glass.
        factory.warehouse().keep(new ItemStack(ModItems.MACHINE_CASING.get(), CASINGS));
        factory.warehouse().keep(new ItemStack(Items.GLASS, FIRST_GLASS));

        Object keeper = call("appeng.blockentity.misc.InterfaceBlockEntity", helper.getBlockEntity(INTERFACE), "getInterfaceLogic");
        ItemStack left = (ItemStack) call(AE2_INVENTORY, call(INTERFACE_LOGIC, keeper, "getUpgrades"), "addItems",
                new ItemStack(item("ae2:crafting_card")));
        if (left == null || !left.isEmpty()) {
            throw new GameTestAssertException("the rig: the Interface did not take the Crafting Card");
        }
        Object kept = call(INTERFACE_LOGIC, keeper, "getConfig");
        call(CONFIG_INVENTORY, kept, "setStack", 0, one(ModItems.CIRCUIT_BOARD.get(), BOARDS));
        call(CONFIG_INVENTORY, kept, "setStack", 1, one(ModBlocks.CRATE.get().asItem(), CRATES));
        label(helper);
    }

    private static final String INTERFACE_LOGIC = "appeng.helpers.InterfaceLogic";
    private static final String CONFIG_INVENTORY = "appeng.util.ConfigInventory";

    private void smelter(GameTestHelper helper) {
        Direction sand = CompatTests.faceThatTakes(helper, SMELTER, List.of(Items.SAND), Items.REDSTONE);
        Direction glass = ShowroomMods.faceThatOnlyGives(helper, SMELTER, List.of(Items.SAND, Items.REDSTONE, Items.COAL));
        Direction power = ShowroomMods.powerFace(helper, SMELTER, List.of(Direction.DOWN), List.of(sand, glass));
        job(pad("Sand", SMELTER, sand), Items.SAND);
        send(pad("Glass", SMELTER, glass), ShowroomFactory.RESULTS, TransferKind.ITEM);
        later(SMELTER, power);
    }

    private static Object one(Item item, int count) {
        return CompatTests.make(AE2_STACK, key(item), (long) count);
    }

    private static Object fluid(Fluid fluid, int amount) {
        return ae2Fluid(new FluidStack(fluid, amount));
    }

    private static Object water(int amount) {
        return fluid(Fluids.WATER, amount);
    }

    private static ItemStack processing(List<Object> in, List<Object> out) {
        return (ItemStack) call(AE2_PATTERNS, null, "encodeProcessingPattern", in, out);
    }

    /** The recipe these make in a crafting grid, read from the top left, as the Pattern Encoding Terminal encodes it. */
    private static ItemStack crafting(GameTestHelper helper, Item... laid) {
        ItemStack[] grid = new ItemStack[9];
        Arrays.setAll(grid, slot -> slot < laid.length ? new ItemStack(laid[slot]) : ItemStack.EMPTY);
        ServerLevel level = helper.getLevel();
        CraftingInput input = CraftingInput.of(3, 3, List.of(grid));
        var recipe = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level)
                .orElseThrow(() -> new GameTestAssertException("the rig: nothing is crafted of " + Arrays.toString(laid)));
        return (ItemStack) call(AE2_PATTERNS, null, "encodeCraftingPattern", recipe, grid,
                recipe.value().assemble(input, level.registryAccess()), false, false);
    }

    private static void put(GameTestHelper helper, BlockPos at, List<ItemStack> patterns) {
        Object provider = providerAt(helper, at);
        Object slots = call(AE2_PROVIDER_LOGIC, provider, "getPatternInv");
        for (int slot = 0; slot < patterns.size(); slot++) {
            call(AE2_INVENTORY, slots, "setItemDirect", slot, patterns.get(slot));
        }
        call(AE2_PROVIDER_LOGIC, provider, "updatePatterns");
        helper.assertValueEqual(((List<?>) call(AE2_PROVIDER_LOGIC, provider, "getAvailablePatterns")).size(), patterns.size(),
                "the rig: the provider at " + at + " knows every pattern in it");
    }

    // ------------------------------------------------------------------ what it shows

    @Override
    void look(GameTestHelper helper, long now) {
        int boards = CompatTests.heldBy(helper, BOARD_CRATE, ModItems.CIRCUIT_BOARD.get());
        int crates = CompatTests.heldBy(helper, CRATE_CRATE, ModBlocks.CRATE.get().asItem());
        watch.see("a full lot of Circuit Boards in the shop, which nobody asked for", boards >= BOARDS, now, boards + " of " + BOARDS);
        watch.see("a full lot of Crates in the shop, which nobody asked for", crates >= CRATES, now, crates + " of " + CRATES
                + "; in the Depot: " + List.of(ModItems.MACHINE_CASING.get(), Items.GLASS, ModBlocks.FLUX_GLASS.get().asItem(), Items.OAK_LOG, Items.OAK_PLANKS,
                Items.CHEST, ModItems.STEEL_INGOT.get(), Items.SAND).stream().map(item -> item + " " + factory.warehouse().stored(item)).toList());
    }
}
