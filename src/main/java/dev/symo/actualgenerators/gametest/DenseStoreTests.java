package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.logistics.Distribution;
import dev.symo.actualgenerators.logistics.LinkTransfer;
import dev.symo.actualgenerators.logistics.PadChannel;
import dev.symo.actualgenerators.machine.MachineSummary;
import dev.symo.actualgenerators.machine.OversizedStacks;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.machine.multiblock.HatchKind;
import dev.symo.actualgenerators.machine.multiblock.HatchSignal;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity.Extent;
import dev.symo.actualgenerators.menu.HatchMenu;
import dev.symo.actualgenerators.menu.StoreMenu;
import dev.symo.actualgenerators.menu.StratumTankMenu;
import dev.symo.actualgenerators.menu.TextWidth;
import dev.symo.actualgenerators.network.TankFluidsPayload;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModDataComponents;
import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.storage.CrateBlockEntity;
import dev.symo.actualgenerators.storage.CrateContents;
import dev.symo.actualgenerators.storage.DepotStock;
import dev.symo.actualgenerators.storage.FluidLayer;
import dev.symo.actualgenerators.storage.FluxRackBlockEntity;
import dev.symo.actualgenerators.storage.FluxVaultBlockEntity;
import dev.symo.actualgenerators.storage.ItemFamily;
import dev.symo.actualgenerators.storage.LayeredTank;
import dev.symo.actualgenerators.storage.StorageRing;
import dev.symo.actualgenerators.storage.StoreAddOn;
import dev.symo.actualgenerators.storage.StoreBlockEntity;
import dev.symo.actualgenerators.storage.StratumTankBlockEntity;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.SimpleFluidContent;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;

/**
 * The Stratum Tank and the Depot hold more a block the bigger they are, and a large one holds more than
 * an int counts, while the game's own handlers answer in ints: nothing may be lost or made on the way.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class DenseStoreTests {
    private static final String PLATFORM = "platform";
    private static final String ARENA = "arena";
    private static final String FIELD = "field";
    private static final BlockPos CORNER = new BlockPos(1, 1, 1);
    /** Ticks a laid structure has had its look at itself after. */
    private static final int STANDS = 5;
    private static final int MB_PER_BUCKET = 1_000;

    private DenseStoreTests() {
    }

    // ------------------------------------------------------------------ how much

    /**
     * What stores of 3, 5, 7 and 9 blocks hold, and that the guide's three tables say the same of them; and how many Storage Rings
     * go round each, as the table of those says it.
     */
    @GameTest(template = PLATFORM)
    public static void theGuidesTablesSayWhatAStoreHolds(GameTestHelper helper) {
        List<Long> buckets = new ArrayList<>();
        List<Long> items = new ArrayList<>();
        List<Double> told = new ArrayList<>();
        List<String> wrong = new ArrayList<>();
        for (int size : new int[] {3, 5, 7, 9}) {
            int inside = (size - 2) * (size - 2) * (size - 2);
            buckets.add(StratumTankBlockEntity.capacityOf(inside, null) / MB_PER_BUCKET);
            items.add(DepotStock.itemsIn(inside, null));
            String row = Numbers.sides(size, size, size);
            told.add(Math.rint(GuideTests.sumsOfRow("storage/stratum-tank.md", row).getFirst()) - buckets.getLast());
            told.add(GuideTests.sumsOfRow("storage/depot.md", row).getFirst() - items.getLast());
            List<Double> charge = GuideTests.sumsOfRow("storage/flux-vault.md", row);
            for (int column = 0; column < 2; column++) {
                int[] crystals = new int[ModItems.fluxCrystals().size()];
                crystals[column == 0 ? 0 : crystals.length - 1] = inside * FluxRackBlockEntity.CELLS;
                long holds = FluxVaultBlockEntity.capacityOf(crystals, null);
                if (Math.abs(charge.get(column) - holds) > 1) {
                    wrong.add("a vault of " + row + " full of crystal " + column + " holds " + holds + " FE and the guide says " + charge.get(column));
                }
            }
            if (!GuideTests.page("storage/storage-rings.md").contains("| " + row + " | " + StoreBlockEntity.bandLength(size) + " |")) {
                wrong.add("the guide does not say that " + StoreBlockEntity.bandLength(size) + " rings go round one of " + row);
            }
        }
        helper.assertValueEqual(buckets, List.of(256L, 8_750L, 95_342L, 1_756_160L), "buckets in a tank 3, 5, 7 and 9 long");
        helper.assertValueEqual(items, List.of(65_536L, 2_240_055L, 24_407_625L, 449_576_960L), "items in a Depot 3, 5, 7 and 9 long");
        helper.assertValueEqual(told, Collections.nCopies(8, 0.0), "how far the guide's two tables are off, a tank's buckets and a Depot's items by size");
        helper.assertTrue(wrong.isEmpty(), String.join("; ", wrong));
        helper.succeed();
    }

    /** At the ends of what the config allows no number turns round: a store holds what a long counts, or what it held without a factor. */
    @GameTest(template = PLATFORM, batch = "store_numbers")
    public static void aStoreAtTheConfigsEndsHoldsWhatALongCounts(GameTestHelper helper) {
        int most = 13 * 13 * 13;
        ItemFamily iron = ItemFamily.of(helper.getLevel(), new ItemStack(Items.IRON_INGOT));
        StorageRing best = StorageRing.EXOTIC_MATTER;
        with(ServerConfig.STORE_LARGEST_SIZE_FACTOR, 1_000_000.0, () -> {
            long room = StratumTankBlockEntity.capacityOf(most, best);
            helper.assertValueEqual(room, Long.MAX_VALUE / MB_PER_BUCKET * MB_PER_BUCKET, "mB in the largest tank with the largest factor and the best ring");
            helper.assertTrue(StratumTankBlockEntity.isBeyondCounting(room), "and that is beyond counting");
            double factor = StoreBlockEntity.together(most) * best.factor();
            long nuggets = CrateBlockEntity.capacityFor(iron, factor);
            helper.assertTrue(CrateBlockEntity.isBeyondCounting(iron, factor) && nuggets % 9 == 0, "one of the Crates of such a Depot ends at whole ingots: " + nuggets);
            helper.assertTrue(nuggets > Long.MAX_VALUE / (most + 1) - 9 && nuggets < Long.MAX_VALUE / most,
                    "the largest Depot full of one kind is a number a long holds, or its table is added up again for every stack: " + nuggets + " a Crate");
            helper.assertTrue(DepotStock.itemsIn(most, best) >= DepotStock.MOST_ITEMS, "and its window says so of all of them");
            int[] crystals = {0, 0, 0, 0, most * 4};
            helper.assertValueEqual(FluxVaultBlockEntity.capacityOf(crystals, best), Long.MAX_VALUE, "FE in the largest vault with them");
        });
        with(ServerConfig.STORE_LARGEST_SIZE_FACTOR, 1.0, () -> {
            helper.assertValueEqual(StratumTankBlockEntity.capacityOf(343, null), 343L * 256 * MB_PER_BUCKET, "mB in a tank of a server that wants none denser");
            helper.assertValueEqual(DepotStock.itemsIn(343, null), 343L * 65_536, "items in such a Depot");
        });
        helper.succeed();
    }

    /** Sets a number of the config for as long as something runs. Nothing else of the server runs meanwhile. */
    private static <T> void with(ModConfigSpec.ConfigValue<T> value, T now, Runnable what) {
        T before = value.get();
        value.set(now);
        try {
            what.run();
        } finally {
            value.set(before);
        }
    }

    // ------------------------------------------------------------------ past an int

    /**
     * A tank with more than an int of a fluid: each of its readers says how much there is, and all of it comes through a save, through
     * the wire and through the item of its controller.
     */
    @GameTest(template = FIELD, timeoutTicks = 200)
    public static void aLargeTankKeepsMoreThanAnIntOfAFluid(GameTestHelper helper) {
        StoreRigs.Store rig = StoreRigs.tank(helper, CORNER, 9).with(StorageRing.TUNGSTEN).lay(HatchKind.FLUID);
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        HolderLookup.Provider registries = helper.getLevel().registryAccess();
        long capacity = 17_561_600L * MB_PER_BUCKET;
        long water = 2L * Integer.MAX_VALUE + 3_000;
        List<List<FluidLayer>> held = new ArrayList<>();
        helper.startSequence()
                .thenExecuteAfter(STANDS, () -> {
                    StratumTankBlockEntity tank = rig.tank();
                    IFluidHandler in = StoreTests.fluids(helper, rig.crown(), Direction.UP);
                    IFluidHandler front = StoreTests.fluids(helper, rig.controllerPos(), Direction.NORTH);
                    FluidStack most = new FluidStack(Fluids.WATER, Integer.MAX_VALUE);
                    helper.assertValueEqual(in.fill(most, FluidAction.EXECUTE), Integer.MAX_VALUE, "mB of water in at the hatch");
                    helper.assertValueEqual(in.fill(most, FluidAction.EXECUTE), Integer.MAX_VALUE, "and as much again");
                    helper.assertValueEqual(in.fill(new FluidStack(Fluids.WATER, 3_000), FluidAction.EXECUTE), 3_000, "and three buckets more");
                    long lava = 0;
                    for (int filled = 1; filled > 0; lava += filled) {
                        filled = front.fill(new FluidStack(Fluids.LAVA, Integer.MAX_VALUE), FluidAction.EXECUTE);
                    }
                    helper.assertValueEqual(lava, capacity - water, "mB of lava in at the front, until the tank is full");
                    held.add(List.copyOf(tank.tank().layers()));
                    helper.assertValueEqual(tank.tank().stored(), capacity, "mB in the full tank");
                    helper.assertValueEqual(tank.report(HatchSignal.ITEMS), 15, "the signal of a hatch that reports the full tank");

                    StratumTankMenu window = open(helper, player, rig.controllerPos(), StratumTankMenu.class);
                    helper.assertValueEqual(List.of(window.stored(), window.tankCapacity()), List.of(capacity, capacity), "mB and room in the tank's window");
                    helper.assertValueEqual(List.of(window.fluidAt(0), window.fluidAt(1)), held.getFirst().reversed(), "the lines of the window, the lightest on top");
                    RegistryFriendlyByteBuf wire = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess());
                    TankFluidsPayload.STREAM_CODEC.encode(wire, new TankFluidsPayload(1, held.getFirst()));
                    helper.assertValueEqual(TankFluidsPayload.STREAM_CODEC.decode(wire).fluids(), held.getFirst(), "what the client hears of them");
                    wire.release();
                    HatchMenu hatch = open(helper, player, rig.crown(), HatchMenu.class);
                    helper.assertValueEqual(List.of(hatch.tankAmount(), hatch.tankCapacity()), List.of(tank.tank().layers().getFirst().amount(), capacity),
                            "mB of the lowest layer and room in the hatch's window");
                    for (BlockPos looked : List.of(rig.controllerPos(), rig.crown())) {
                        helper.assertValueEqual(MachineSummary.fillsOf(helper.getBlockEntity(looked)).stream().map(MachineSummary.Fill::layer).toList(),
                                held.getFirst(), "what a look at the block at " + looked + " shows");
                    }

                    CompoundTag saved = tank.saveWithFullMetadata(registries);
                    if (!(BlockEntity.loadStatic(tank.getBlockPos(), tank.getBlockState(), saved, registries) instanceof StratumTankBlockEntity loaded)) {
                        throw new GameTestAssertException("a tank that was saved loads");
                    }
                    helper.assertValueEqual(loaded.tank().layers(), held.getFirst(), "what a tank that was saved and loaded holds");

                    player.closeContainer();
                    ItemStack controller = StoreTests.takenDown(helper, player, rig.controllerPos());
                    helper.assertValueEqual(FluidLayer.onItem(OversizedStacks.read(OversizedStacks.write(controller, registries), registries)), held.getFirst(),
                            "what the controller's item holds after a chest saved it");
                    player.setItemInHand(InteractionHand.MAIN_HAND, controller);
                    player.setYRot(0);
                    StoreTests.click(helper, player, rig.controllerPos().west(), Direction.EAST, 0.5, 0.5, true);
                })
                .thenExecuteAfter(STANDS, () -> {
                    helper.assertValueEqual(rig.tank().tank().layers(), held.getFirst(), "what the tank holds that was taken down and laid again");
                    IFluidHandler out = StoreTests.fluids(helper, rig.floor(), Direction.EAST);
                    FluidStack most = new FluidStack(Fluids.WATER, Integer.MAX_VALUE);
                    helper.assertValueEqual(out.drain(most, FluidAction.EXECUTE).getAmount(), Integer.MAX_VALUE, "mB of water out at the hatch");
                    helper.assertValueEqual(rig.tank().tank().amountOf(most), water - Integer.MAX_VALUE, "mB of water that are left");
                })
                .thenSucceed();
    }

    private static StoreRigs.Store depotOfEmptyCrates(GameTestHelper helper, BlockPos corner, int size) {
        return ofEmptyCrates(helper, StoreRigs.depot(helper, corner, size));
    }

    private static StoreRigs.Store ofEmptyCrates(GameTestHelper helper, StoreRigs.Store rig) {
        for (BlockPos pos : rig.inside()) {
            StoreRigs.crate(helper, pos.immutable(), ItemStack.EMPTY, 0);
        }
        return rig.lay(HatchKind.ITEM);
    }

    private static <T> T open(GameTestHelper helper, ServerPlayer player, BlockPos pos, Class<T> window) {
        player.closeContainer();
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        LogicPadTests.rightClick(helper, player, pos, false);
        if (!window.isInstance(player.containerMenu)) {
            throw new GameTestAssertException("a click on the block at " + pos + " opens " + window.getSimpleName() + ", not " + player.containerMenu);
        }
        player.containerMenu.broadcastChanges();
        return window.cast(player.containerMenu);
    }

    /**
     * A tank round the end of what an int counts, filled and emptied at random: it keeps the very number, and what it shows says
     * rightly whether something still goes in, which is what a pipe reads from the difference of the two numbers.
     */
    @GameTest(template = PLATFORM)
    public static void aTankNearAnIntsEndIsCountedExactly(GameTestHelper helper) {
        long[] room = {Integer.MAX_VALUE};
        LayeredTank tank = new LayeredTank(() -> room[0], () -> 4, () -> {
        });
        FluidStack water = new FluidStack(Fluids.WATER, 1);
        RandomSource random = RandomSource.create(20261229);
        long held = 0;
        int shownWhole = 0;
        int shownShort = 0;
        for (int step = 0; step < 20_000; step++) {
            if (step % 4_000 == 0) {
                // Just an int, a little more, three of them, a little less than is in it, and what a long counts.
                long end = Integer.MAX_VALUE;
                room[0] = new long[] {end, end + 1_000, 3 * end, end - 5_000, Long.MAX_VALUE}[step / 4_000];
            }
            int amount = switch (random.nextInt(4)) {
                case 0 -> 1 + random.nextInt(4_000);
                case 1 -> 1 + random.nextInt(1 << 24);
                case 2 -> 1 + random.nextInt(Integer.MAX_VALUE - 1);
                default -> Integer.MAX_VALUE;
            };
            boolean in = random.nextInt(5) < 3;
            FluidStack asked = water.copyWithAmount(amount);
            int moved = in ? tank.fill(asked, FluidAction.SIMULATE) : tank.drain(asked, FluidAction.SIMULATE).getAmount();
            helper.assertValueEqual(moved, (int) Math.min(amount, in ? Math.max(0, room[0] - held) : held),
                    "mB that go " + (in ? "in" : "out") + " with " + held + " in it");
            helper.assertValueEqual(in ? tank.fill(asked, FluidAction.EXECUTE) : tank.drain(asked, FluidAction.EXECUTE).getAmount(), moved,
                    "mB moved of those promised");
            held += in ? moved : -moved;
            helper.assertValueEqual(tank.amountOf(water), held, "mB in it after step " + step);
            int shown = tank.getFluidInTank(0).getAmount();
            int space = tank.getTankCapacity(0) - shown;
            long left = Math.max(0, room[0] - held);
            helper.assertTrue(shown >= 0 && shown <= held && (held > 2_000_000_000 || shown == held), "it shows " + shown + " mB of " + held);
            helper.assertTrue(space >= Math.min(left, 1 << 24) && space <= left, "it shows room for " + space + " mB where " + left + " go in");
            shownWhole += shown == held ? 1 : 0;
            shownShort += shown < held ? 1 : 0;
        }
        helper.assertTrue(shownWhole > 1_000 && shownShort > 1_000, "the rig: shown whole " + shownWhole + " times and short " + shownShort + " times");
        helper.succeed();
    }

    /** The same of a Depot of the largest size with a Tungsten ring: four and a half billion ingots go in and come out one for one. */
    @GameTest(template = FIELD, timeoutTicks = 200)
    public static void aDepotCountsPastAnIntAndGivesExactly(GameTestHelper helper) {
        StoreRigs.Store rig = ofEmptyCrates(helper, StoreRigs.depot(helper, CORNER, 9).with(StorageRing.TUNGSTEN).with(StoreAddOn.COMPRESSION));
        helper.startSequence()
                .thenExecuteAfter(STANDS, () -> {
                    DepotStock stock = rig.depot().stock();
                    IItemHandler out = StoreTests.items(helper, rig.floor(), Direction.EAST);
                    ItemStack ingot = new ItemStack(Items.IRON_INGOT);
                    long all = 4_495_769_600L;
                    helper.assertValueEqual(stock.insert(ingot, Integer.MAX_VALUE, false), Integer.MAX_VALUE, "ingots that go in");
                    helper.assertTrue(out.getSlotLimit(0) - out.getStackInSlot(0).getCount() >= 1 << 24, "a hatch shows room for more, but it shows "
                            + out.getStackInSlot(0).getCount() + " of " + out.getSlotLimit(0));
                    helper.assertValueEqual(stock.insert(ingot, Integer.MAX_VALUE, false), Integer.MAX_VALUE, "and as many again");
                    helper.assertValueEqual((long) stock.insert(ingot, Integer.MAX_VALUE, false), all - 2L * Integer.MAX_VALUE, "ingots that go in after two ints of them");
                    helper.assertValueEqual(stock.items(), all, "ingots in the full Depot");
                    helper.assertValueEqual(stock.holdings().iterator().next().count(), all * 9, "nuggets' worth of them");
                    helper.assertValueEqual(stock.insert(new ItemStack(Items.IRON_NUGGET), 1, true), 0, "nuggets that still go in");
                    helper.assertValueEqual(out.getSlotLimit(0) - out.getStackInSlot(0).getCount(), 0, "room a hatch of the full Depot shows");
                    helper.assertValueEqual(rig.depot().report(HatchSignal.ITEMS), 15, "the signal of the full Depot");
                    helper.assertValueEqual(out.extractItem(0, 64, false).getCount(), 64, "ingots out at the hatch");
                    DepotStock.Holding iron = stock.holdings().iterator().next();
                    helper.assertValueEqual(stock.extract(iron, iron.family().main(), Integer.MAX_VALUE, false), Integer.MAX_VALUE, "an int of ingots out");
                    helper.assertValueEqual(stock.items(), all - 64 - Integer.MAX_VALUE, "ingots that are left");
                    long inTheCrates = 0;
                    for (BlockPos pos : rig.inside()) {
                        inTheCrates += EnergyBalanceTests.at(helper, pos, CrateBlockEntity.class).count();
                    }
                    helper.assertValueEqual(inTheCrates, stock.items() * 9, "nuggets' worth in the Crates themselves");
                })
                .thenSucceed();
    }

    // ------------------------------------------------------------------ as Crates come and go

    /**
     * Every Crate laid makes room in the others too, and every one gone takes it: a hatch says so at once. Those that hold more than
     * they now have room for keep it all, give it out and take nothing in until they are below again.
     */
    @GameTest(template = ARENA)
    public static void theRoomFollowsTheCrates(GameTestHelper helper) {
        StoreRigs.Store rig = StoreRigs.depot(helper, CORNER, 5);
        StoreRigs.crate(helper, rig.inside(0, 0, 0), ItemStack.EMPTY, 0);
        StoreRigs.crate(helper, rig.inside(1, 0, 0), ItemStack.EMPTY, 0);
        rig.lay(HatchKind.ITEM);
        BlockPos third = rig.inside(2, 0, 0);
        ItemStack dirt = named();
        helper.startSequence()
                .thenExecuteAfter(STANDS, () -> {
                    IItemHandler in = StoreTests.items(helper, rig.crown(), Direction.UP);
                    helper.assertValueEqual(into(in, dirt), 2 * 66_691, "dirt that goes into two Crates");
                    helper.assertValueEqual(into(in, dirt), 0, "and into two full ones");
                    helper.setBlock(third, ModBlocks.CRATE.get());
                })
                .thenExecuteAfter(STANDS, () -> {
                    helper.assertValueEqual(into(StoreTests.items(helper, rig.crown(), Direction.UP), dirt), 3 * 67_276 - 2 * 66_691,
                            "dirt that goes in once a third Crate stands beside them");
                    helper.assertValueEqual(rig.depot().stock().items(), 3L * 67_276, "dirt in the three");
                    helper.setBlock(third, Blocks.AIR);
                })
                .thenExecuteAfter(STANDS, () -> {
                    DepotStock stock = rig.depot().stock();
                    IItemHandler in = StoreTests.items(helper, rig.crown(), Direction.UP);
                    IItemHandler out = StoreTests.items(helper, rig.floor(), Direction.EAST);
                    long left = 2L * 67_276;
                    helper.assertValueEqual(stock.items(), left, "dirt in the two that are left, which is more than they have room for");
                    int refused = 0;
                    int taken = 0;
                    for (int round = 0; round < 80; round++) {
                        int goesIn = stock.insert(dirt, 1, true);
                        helper.assertValueEqual(in.getSlotLimit(0) > in.getStackInSlot(0).getCount(), goesIn > 0,
                                "whether a hatch shows room with " + stock.items() + " in it");
                        refused += goesIn == 0 ? 1 : 0;
                        taken += goesIn;
                        left -= out.extractItem(0, 32, false).getCount();
                        helper.assertValueEqual(stock.items(), left, "dirt in them after round " + round);
                    }
                    helper.assertTrue(refused > 10 && taken > 10,
                            "two that hold too much take nothing in until one is below again: refused " + refused + " times, taken " + taken);
                })
                .thenSucceed();
    }

    /** Dirt no pack has a packed form of: it has a name. */
    private static ItemStack named() {
        ItemStack dirt = new ItemStack(Items.DIRT);
        dirt.set(DataComponents.CUSTOM_NAME, Component.literal("Dirt"));
        return dirt;
    }

    /** All that goes in of a pile without an end. */
    private static int into(IItemHandler door, ItemStack kind) {
        int before = Integer.MAX_VALUE;
        ItemStack left = kind.copyWithCount(before);
        for (int slot = 0; slot < door.getSlots() && !left.isEmpty(); slot++) {
            left = door.insertItem(slot, left, false);
        }
        return before - left.getCount();
    }

    /**
     * A wall broken out of a full Depot: every Crate stands on its own again and holds more than it has room for. None of it is lost,
     * in the Crate, on the item of one that is carried off, or in the Depot that is closed again; it only gives out meanwhile.
     */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void aDenseDepotOpenedLosesNothing(GameTestHelper helper) {
        StoreRigs.Store rig = depotOfEmptyCrates(helper, CORNER, 5);
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        ItemStack dirt = named();
        int each = 82_965;
        BlockPos wall = rig.corner().offset(1, 1, 0);
        BlockPos behind = rig.inside(0, 0, 0);
        BlockPos apart = rig.corner().offset(6, 1, 0);
        helper.startSequence()
                .thenExecuteAfter(STANDS, () -> {
                    helper.assertValueEqual(rig.depot().stock().insert(dirt, Integer.MAX_VALUE, false), 27 * each, "dirt that goes into 27 Crates");
                    helper.setBlock(wall, Blocks.AIR);
                })
                .thenExecuteAfter(STANDS, () -> {
                    CrateBlockEntity crate = EnergyBalanceTests.at(helper, behind, CrateBlockEntity.class);
                    onItsOwn(helper, crate, dirt, each, "in the opened Depot");
                    ItemStack item = StoreTests.takenDown(helper, player, behind);
                    CrateContents held = item.get(ModDataComponents.CRATE.get());
                    helper.assertTrue(held != null && held.count() == each - 1, "a Crate carried off has all " + (each - 1) + " on its item: " + held);
                    player.setItemInHand(InteractionHand.MAIN_HAND, item);
                    LogicPadTests.rightClick(helper, player, apart.below(), false);
                    onItsOwn(helper, EnergyBalanceTests.at(helper, apart, CrateBlockEntity.class), dirt, each - 1, "laid beside it");
                    // The first Crate is gone for good: 26 make 1.25 times the room, and what is in them is more.
                    helper.setBlock(wall, ModBlocks.FLUX_GLASS.get());
                })
                .thenExecuteAfter(STANDS, () -> {
                    DepotStock stock = rig.depot().stock();
                    helper.assertValueEqual(stock.crateCount(), 26, "Crates in the Depot that is closed again");
                    helper.assertValueEqual(stock.items(), 26L * each, "dirt in them");
                    helper.assertValueEqual(stock.insert(dirt, 1, true), 0, "dirt that goes in while they hold more than they have room for");
                })
                .thenSucceed();
    }

    /** One item of it out, none in, and everything else still there. */
    private static void onItsOwn(GameTestHelper helper, CrateBlockEntity crate, ItemStack kind, int count, String where) {
        IItemHandler drawer = crate.drawer();
        helper.assertTrue(drawer != null, "a Crate " + where + " is a drawer");
        helper.assertValueEqual(crate.count(), (long) count, "dirt in a Crate " + where);
        helper.assertValueEqual(drawer.getStackInSlot(0).getCount(), count, "dirt a Crate shows " + where);
        helper.assertValueEqual(drawer.getSlotLimit(0), count, "the most its slot may show then, " + where);
        helper.assertValueEqual(drawer.extractItem(0, 1, false).getCount(), 1, "dirt out of a Crate " + where);
        helper.assertValueEqual(drawer.insertItem(0, kind.copyWithCount(64), false).getCount(), 64,
                "dirt that a Crate gives back which still holds too much, " + where);
        helper.assertValueEqual(crate.count(), count - 1L, "and what it holds then, " + where);
    }

    /**
     * A tank resized from five blocks to three keeps thirty-four times what it now has room for, gives it out and takes nothing in; the
     * button says before what it will hold.
     */
    @GameTest(template = ARENA, timeoutTicks = 300)
    public static void aDenseTankMadeSmallerKeepsAll(GameTestHelper helper) {
        StoreRigs.Store rig = StoreRigs.tank(helper, CORNER.above(), 5).lay(HatchKind.FLUID);
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        long full = 8_750L * MB_PER_BUCKET;
        helper.startSequence()
                .thenExecuteAfter(STANDS, () -> {
                    StratumTankBlockEntity tank = rig.tank();
                    helper.assertValueEqual((long) tank.tank().fill(new FluidStack(Fluids.WATER, Integer.MAX_VALUE), FluidAction.EXECUTE), full,
                            "mB that go into a tank five blocks long");
                    player.setGameMode(GameType.CREATIVE);
                    player.setPos(helper.absoluteVec(Vec3.atCenterOf(rig.controllerPos().north())));
                    StratumTankMenu window = open(helper, player, rig.controllerPos(), StratumTankMenu.class);
                    helper.assertValueEqual(english(window.rebuildHints()).stream().filter(line -> line.contains("bucket")).toList(), List.of(),
                            "what the button says of room at the size that stands");
                    tank.setPreviewSize(Extent.WIDTH, 3);
                    window.broadcastChanges();
                    helper.assertTrue(english(window.rebuildHints()).stream().anyMatch(line -> line.contains("256")),
                            "the button says what a tank three blocks long holds, but it says " + english(window.rebuildHints()));
                    player.closeContainer();
                    tank.startRebuild(player);
                })
                .thenExecuteAfter(80, () -> {
                    StratumTankBlockEntity tank = rig.tank();
                    helper.assertValueEqual(tank.tankCapacity(), 256L * MB_PER_BUCKET, "mB the tank has room for once it is three blocks long");
                    helper.assertValueEqual(tank.tank().stored(), full, "mB in the smaller tank");
                    helper.assertValueEqual(tank.tank().fill(new FluidStack(Fluids.WATER, 1), FluidAction.EXECUTE), 0, "mB that go in while it holds too much");
                    helper.assertValueEqual(tank.tank().getTankCapacity(0) - tank.tank().getFluidInTank(0).getAmount(), 0, "room it shows");
                    helper.assertValueEqual(tank.tank().drain(1_000, FluidAction.EXECUTE).getAmount(), 1_000, "mB that come out");
                    helper.assertValueEqual(tank.tank().stored(), full - 1_000, "and what is left");
                })
                .thenSucceed();
    }

    /** A neighbour of another mod throws as a Resize takes a block down: the block is gone then, and it is in the bag or on the floor all the same. */
    @GameTest(template = ARENA)
    public static void aBlockAResizeTookDownIsThereWhenANeighbourThrows(GameTestHelper helper) {
        BlockPos corner = CORNER.above();
        StoreRigs.Store rig = StoreRigs.tank(helper, corner, 5).lay(HatchKind.FLUID);
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        AABB box = AABB.encapsulatingFullBlocks(helper.absolutePos(corner), helper.absolutePos(corner.offset(4, 4, 4)));
        helper.startSequence()
                .thenExecuteAfter(STANDS, () -> {
                    StratumTankBlockEntity tank = rig.tank();
                    BlockPos at = tank.getBlockPos();
                    player.setGameMode(GameType.SURVIVAL);
                    player.setPos(helper.absoluteVec(Vec3.atCenterOf(rig.controllerPos().north())));
                    tank.setPreviewSize(Extent.WIDTH, 3);
                    tank.startRebuild(player);
                    long before = blocksIn(helper, corner);
                    int[] heard = new int[1];
                    Consumer<BlockEvent.NeighborNotifyEvent> broken = event -> {
                        if (event.getLevel() == helper.getLevel() && box.contains(event.getPos().getCenter()) && event.getState().isAir() && ++heard[0] == 3) {
                            throw new GameTestAssertException("a neighbour that throws, as the test wants it");
                        }
                    };
                    boolean threw = false;
                    NeoForge.EVENT_BUS.addListener(BlockEvent.NeighborNotifyEvent.class, broken);
                    try {
                        threw = Thrown.by(helper, () -> tank.serverTick(helper.getLevel(), at, tank.getBlockState()));
                    } finally {
                        NeoForge.EVENT_BUS.unregister(broken);
                    }
                    long down = before - blocksIn(helper, corner);
                    helper.assertTrue(threw && down == 3, "the rig: the neighbour throws at the third block, and " + down + " are down");
                    int bag = player.getInventory().items.stream().mapToInt(ItemStack::getCount).sum();
                    helper.assertValueEqual(bag + (long) GearRigs.lying(helper, null), down, "blocks in the bag and on the floor after a neighbour threw");
                    tank.startRebuild(player);
                    helper.assertTrue(!tank.isBuilding(), "the rig: the Resize is stopped");
                    GearRigs.sweep(helper);
                })
                .thenSucceed();
    }

    private static long blocksIn(GameTestHelper helper, BlockPos corner) {
        return BlockPos.betweenClosedStream(corner, corner.offset(4, 4, 4)).filter(pos -> !helper.getBlockState(pos).isAir()).count();
    }

    private static List<String> english(List<Component> lines) {
        return lines.stream().map(NewMachineTests::english).toList();
    }

    /** The config read again while the server runs, with less room in it: what is there stays there, and nothing more goes in. */
    @GameTest(template = FIELD, batch = "store_config", timeoutTicks = 200)
    public static void aConfigWithLessRoomTakesNothingAway(GameTestHelper helper) {
        StoreRigs.Store tanks = StoreRigs.tank(helper, CORNER, 5).lay(HatchKind.FLUID);
        StoreRigs.Store depots = depotOfEmptyCrates(helper, CORNER.offset(0, 0, 7), 5);
        ItemStack dirt = named();
        int inIt = 27 * 82_965 - 1_000;
        double largest = ServerConfig.STORE_LARGEST_SIZE_FACTOR.get();
        helper.startSequence()
                .thenExecuteAfter(STANDS, () -> {
                    tanks.tank().tank().fill(new FluidStack(Fluids.WATER, Integer.MAX_VALUE), FluidAction.EXECUTE);
                    // The last Crate has room for a thousand more, by the config it was filled under.
                    depots.depot().stock().insert(dirt, inIt, false);
                    ServerConfig.STORE_LARGEST_SIZE_FACTOR.set(2.0);
                })
                .thenExecuteAfter(2, () -> {
                    try {
                        LayeredTank tank = tanks.tank().tank();
                        helper.assertValueEqual(tank.capacity(), StratumTankBlockEntity.capacityOf(27, null), "mB the tank has room for by the new config");
                        helper.assertTrue(tank.capacity() < 8_750L * MB_PER_BUCKET, "the rig: that is less than before, " + tank.capacity());
                        helper.assertValueEqual(tank.stored(), 8_750L * MB_PER_BUCKET, "mB in it");
                        helper.assertValueEqual(tank.fill(new FluidStack(Fluids.WATER, 1), FluidAction.SIMULATE), 0, "mB that go in");
                        DepotStock stock = depots.depot().stock();
                        helper.assertValueEqual(stock.items(), (long) inIt, "items in the Depot under the new config");
                        helper.assertValueEqual(stock.getSlotLimit(0) - stock.getStackInSlot(0).getCount(), 0, "room the Depot shows");
                        helper.assertValueEqual(stock.extractItem(0, 64, false).getCount(), 64, "items that come out");
                        // Last, so that it has found every Crate full when the old config is back.
                        helper.assertValueEqual(stock.insert(dirt, 1, true), 0, "items that go in");
                    } finally {
                        ServerConfig.STORE_LARGEST_SIZE_FACTOR.set(largest);
                    }
                })
                .thenExecuteAfter(2, () -> helper.assertValueEqual(depots.depot().stock().insert(dirt, Integer.MAX_VALUE, false), 1_064,
                        "items that go in with the old config back"))
                .thenSucceed();
    }

    // ------------------------------------------------------------------ what was saved before, and what is damaged

    /**
     * Until 2026-12-29 a tank saved an int of each fluid and its item had stacks: both come back whole. A number out of its range is
     * nothing, or as much as a long says.
     */
    @GameTest(template = PLATFORM)
    public static void aTankOfAnOlderVersionComesBackWhole(GameTestHelper helper) {
        HolderLookup.Provider registries = helper.getLevel().registryAccess();
        ItemStack item = ModBlocks.STRATUM_TANK.toStack();
        item.set(ModDataComponents.FLUIDS.get(),
                List.of(SimpleFluidContent.copyOf(new FluidStack(Fluids.WATER, 6_912_000)), SimpleFluidContent.EMPTY));
        helper.assertValueEqual(FluidLayer.onItem(item), List.of(layer(Fluids.WATER, 6_912_000)), "what an old item holds");

        CompoundTag old = new CompoundTag();
        old.put("Fluid", new FluidStack(Fluids.LAVA, 1).save(registries));
        old.putInt("Amount", 2_000_000_000);
        helper.assertValueEqual(loaded(registries, old), List.of(layer(Fluids.LAVA, 2_000_000_000)), "what a tank an older version saved holds");
        for (long odd : new long[] {-5, Long.MIN_VALUE, 0, Long.MAX_VALUE}) {
            CompoundTag damaged = old.copy();
            damaged.put("Amount", LongTag.valueOf(odd));
            helper.assertValueEqual(loaded(registries, damaged, damaged), odd <= 0 ? List.of() : List.of(layer(Fluids.LAVA, Long.MAX_VALUE)),
                    "what a tank holds with " + odd + " saved twice");
        }
        old.remove("Amount");
        helper.assertValueEqual(loaded(registries, old), List.of(), "what a tank holds with no number saved");
        helper.succeed();
    }

    private static FluidLayer layer(Fluid fluid, long amount) {
        return new FluidLayer(new FluidStack(fluid, 1), amount);
    }

    private static List<FluidLayer> loaded(HolderLookup.Provider registries, Tag... saved) {
        ListTag list = new ListTag();
        list.addAll(List.of(saved));
        LayeredTank tank = new LayeredTank(() -> 1_000, () -> 4, () -> {
        });
        tank.load(list, registries);
        return tank.layers();
    }

    // ------------------------------------------------------------------ pads

    /**
     * The front of a tank and its hatch are two doors into one tank: what a pad sends from the one into the other goes nowhere, and
     * is not paid for.
     */
    @GameTest(template = ARENA)
    public static void aTankIsOneStoreToItsOwnHatch(GameTestHelper helper) {
        StoreRigs.Store rig = StoreRigs.tank(helper, CORNER.offset(0, 0, 2), 3).lay(HatchKind.FLUID);
        BlockPos sends = rig.controllerPos().north();
        BlockPos takes = rig.crown().above();
        helper.startSequence()
                .thenExecuteAfter(STANDS, () -> {
                    IFluidHandler front = StoreTests.fluids(helper, rig.controllerPos(), Direction.NORTH);
                    front.fill(new FluidStack(Fluids.WATER, 100_000), FluidAction.EXECUTE);
                    LogicPadTests.pad(helper, sends, Direction.SOUTH);
                    LogicPadTests.pad(helper, takes, Direction.DOWN);
                    PadChannel out = LogicPadTests.face(helper, sends, Direction.SOUTH).link(LogicPadTests.ITEMS, TransferKind.FLUID);
                    int moved = LinkTransfer.moveFluid(out, Distribution.NEAREST_FIRST, front,
                            List.of(LogicPadTests.face(helper, takes, Direction.DOWN)), LogicPadTests.ITEMS, 1_000, null);
                    helper.assertValueEqual(moved, 0, "mB a pad sends from a tank's front into the same tank's hatch");
                    helper.assertValueEqual(rig.tank().tank().stored(), 100_000L, "mB in the tank after it");
                })
                .thenSucceed();
    }

    // ------------------------------------------------------------------ the windows

    /** Both windows say how much denser a store is, where it is, in the words of both languages; the smallest store's says nothing of it. */
    @GameTest(template = FIELD)
    public static void theWindowsSayHowDenseAStoreIs(GameTestHelper helper) {
        StoreRigs.Store large = StoreRigs.tank(helper, CORNER, 5).lay(HatchKind.FLUID);
        StoreRigs.Store small = StoreRigs.tank(helper, CORNER.offset(7, 0, 0), 3).lay(HatchKind.FLUID);
        StoreRigs.Store crates = depotOfEmptyCrates(helper, CORNER.offset(0, 0, 7), 5);
        StoreRigs.Store crate = depotOfEmptyCrates(helper, CORNER.offset(7, 0, 7), 3);
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        helper.startSequence()
                .thenExecuteAfter(STANDS, () -> {
                    helper.assertValueEqual(together(helper, player, large), List.of("27 blocks: room ×1.27", "27 Blöcke: Platz ×1,27"),
                            "what the window of a tank five blocks long says");
                    helper.assertValueEqual(together(helper, player, small), List.of(), "and that of one three blocks long");
                    helper.assertValueEqual(together(helper, player, crates), List.of("0/27 Crates: room ×1.27", "0/27 Kisten: Platz ×1,27"),
                            "what the window of a Depot with 27 empty Crates says");
                    helper.assertValueEqual(together(helper, player, crate), List.of(), "and that of one with a single Crate");
                })
                .thenSucceed();
    }

    /** The lines of a store's window with a factor in them, in English and in German. */
    private static List<String> together(GameTestHelper helper, ServerPlayer player, StoreRigs.Store rig) {
        StoreMenu<?> window = open(helper, player, rig.controllerPos(), StoreMenu.class);
        List<String> said = new ArrayList<>();
        for (String language : List.of("en_us", "de_de")) {
            said.addAll(NumberTests.readIn(language, () -> window.storeLines().stream()
                    .map(line -> line.fit(form -> TextWidth.width(form.getString())).getString()).filter(text -> text.contains("×")).toList()));
        }
        return said;
    }
}
