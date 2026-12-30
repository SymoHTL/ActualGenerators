package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.generator.ImpactDynamoBlockEntity;
import dev.symo.actualgenerators.machine.Halt;
import dev.symo.actualgenerators.machine.InOutMachineBlockEntity;
import dev.symo.actualgenerators.machine.MachineBlockEntity;
import dev.symo.actualgenerators.machine.MachineItemHandler;
import dev.symo.actualgenerators.machine.MachineTier;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.machine.multiblock.HatchBlockEntity;
import dev.symo.actualgenerators.machine.multiblock.HatchDirection;
import dev.symo.actualgenerators.machine.multiblock.HatchKind;
import dev.symo.actualgenerators.processing.ChemicalPlantBlockEntity;
import dev.symo.actualgenerators.processing.ElectricBlastFurnaceBlockEntity;
import dev.symo.actualgenerators.recipe.ChemicalRecipe;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModFluids;
import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.world.ArcPylonBlockEntity;
import dev.symo.actualgenerators.world.BlockShifterBlockEntity;
import dev.symo.actualgenerators.world.PumpBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandlerModifiable;

import java.util.function.Supplier;

/**
 * What a machine makes goes past its faces first, and into its own slots only what nobody took there ({@code
 * MachineBlockEntity.handOn}). That every machine does so, and what a store with little room leaves lies in the slot, is read
 * of each of them by {@link OwnPassTests}; here is what may not go wrong with it: a thing lost or made twice, a Filter gone
 * around, a store that breaks its word, a slot full of something else.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class StraightOutTests {
    private static final String EMPTY = "empty";
    private static final String PLATFORM = "platform";
    private static final String ARENA = "arena";
    private static final String FIELD = "field";
    private static final BlockPos MACHINE = new BlockPos(2, 1, 2);
    private static final BlockPos CORNER = new BlockPos(1, 1, 1);
    /** Of what a machine is given to work on. */
    private static final int GIVEN = 10;
    private static final int LARGEST = ElectricBlastFurnaceBlockEntity.MAX_STOP;

    private StraightOutTests() {
    }

    // ------------------------------------------------------------------ a slot full of something else

    @GameTest(template = PLATFORM, timeoutTicks = 1200)
    public static void aCrusherWithAFullSlotCrushesIntoTheStoreBesideIt(GameTestHelper helper) {
        // Not taught: its first run shakes nothing extra out, and the ten are one run.
        pastAFullSlot(helper, EnergyBalanceTests.resonanceCrusher(helper, MACHINE), new ItemStack(Items.COPPER_ORE),
                crushed(helper, Items.COPPER_ORE), true);
    }

    @GameTest(template = PLATFORM, timeoutTicks = 1200)
    public static void aCorrosionCellWithAFullSlotCorrodesIntoTheStoreBesideIt(GameTestHelper helper) {
        pastAFullSlot(helper, EnergyBalanceTests.corrosionCell(helper, MACHINE), new ItemStack(Items.COPPER_BLOCK),
                new ItemStack(Items.EXPOSED_COPPER), false);
    }

    @GameTest(template = PLATFORM, timeoutTicks = 2400)
    public static void aCombustorWithAFullSlotStripsIntoTheStoreBesideIt(GameTestHelper helper) {
        pastAFullSlot(helper, EnergyBalanceTests.enchantmentCombustor(helper, MACHINE),
                EnergyBalanceTests.book(helper, Enchantments.SHARPNESS, 1), new ItemStack(Items.BOOK), false);
    }

    @GameTest(template = PLATFORM, timeoutTicks = 1200)
    public static void aChargerWithAFullSlotChargesIntoTheStoreBesideIt(GameTestHelper helper) {
        ItemStack crystal = new ItemStack(ModItems.LEAD_FLUX_CRYSTAL.get());
        pastAFullSlot(helper, EnergyBalanceTests.crystalCharger(helper, MACHINE), crystal,
                dev.symo.actualgenerators.item.FluxCrystalItem.withEnergy(crystal, 1,
                        dev.symo.actualgenerators.item.FluxCrystalItem.capacity(crystal)), false);
    }

    private static ItemStack crushed(GameTestHelper helper, Item ore) {
        return helper.getLevel().getRecipeManager()
                .getRecipeFor(dev.symo.actualgenerators.registry.ModRecipes.CRUSHING.get(),
                        new net.minecraft.world.item.crafting.SingleRecipeInput(new ItemStack(ore)), helper.getLevel())
                .orElseThrow().value().result().copy();
    }

    /**
     * Its output slot is full of dirt and the store over it takes nothing but the product: it works all the same, and every one of
     * the ten arrives once. First the store takes back its word on the tick of the handing over, for as long as it takes to see
     * that nothing is gone; a machine that holds what it owes waits, and one that holds nothing of the kind lays it on the floor.
     */
    private static void pastAFullSlot(GameTestHelper helper, EnergyBalanceTests.Rig rig, ItemStack input, ItemStack product, boolean lays) {
        ForeignInventories.DeepSlots store = new ForeignInventories.DeepSlots(1, 1_000_000, false).with(0, product, 1);
        Supplier<InOutMachineBlockEntity> machine = () -> (InOutMachineBlockEntity) rig.machine().get();
        long due = (long) GIVEN * product.getCount();
        Runnable hold = () -> OwnPassTests.hold(machine.get());
        helper.startSequence()
                .thenExecute(rig.surround())
                .thenExecute(() -> {
                    ForeignInventories.install(helper, MACHINE.above(), store);
                    store.breaksItsPromise = true;
                    EnergyBalanceTests.start(rig.machine(), rig.place(), true);
                    OwnPassTests.bottomInTopOut(machine.get());
                    machine.get().outputHandler().setStackInSlot(0, new ItemStack(Items.DIRT, 64));
                    machine.get().inputHandler().setStackInSlot(0, input.copyWithCount(GIVEN));
                    EnergyBalanceTests.prime(machine.get());
                })
                .thenWaitUntil(() -> {
                    hold.run();
                    helper.assertTrue(store.asked > 0 && (lays ? lying(helper, product) > 0 : machine.get().halt() == Halt.NO_ROOM),
                            "the store was asked, " + store.asked + " times, and broke its word; the machine says " + machine.get().halt());
                })
                .thenExecuteFor(40, hold)
                .thenExecute(() -> {
                    helper.assertValueEqual(store.total(), 1L, "the rig: what a store has that takes nothing after all");
                    store.breaksItsPromise = false;
                    machine.get().wake();
                })
                .thenWaitUntil(() -> {
                    hold.run();
                    helper.assertTrue(machine.get().inputHandler().getStackInSlot(0).isEmpty(), "all ten are begun");
                    helper.assertValueEqual(store.total() - 1 + lying(helper, product), due,
                            "what became of the ten, in the store and on the floor, with a slot full of dirt");
                })
                .thenExecuteFor(60, hold)
                .thenExecute(() -> {
                    helper.assertValueEqual(store.total() - 1 + lying(helper, product), due, "and it is no more a while later");
                    if (!lays) {
                        helper.assertValueEqual(lying(helper, product), 0, "on the floor, of a machine that holds what it owes");
                    }
                    ItemStack dirt = machine.get().outputHandler().getStackInSlot(0);
                    helper.assertTrue(dirt.is(Items.DIRT) && dirt.getCount() == 64, "the slot is as full of dirt as it was: " + dirt);
                })
                .thenSucceed();
    }

    private static int lying(GameTestHelper helper, ItemStack kind) {
        return helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(MACHINE)).inflate(4)).stream()
                .map(ItemEntity::getItem).filter(stack -> ItemStack.isSameItemSameComponents(stack, kind)).mapToInt(ItemStack::getCount).sum();
    }

    /** What lands on a dynamo whose slots are full goes on into the chest under it, and with that full as well it lies on the lid. */
    @GameTest(template = "tower", timeoutTicks = 400)
    public static void aDynamoWithFullSlotsCatchesForTheChestUnderIt(GameTestHelper helper) {
        ForeignInventories.DeepSlots store = new ForeignInventories.DeepSlots(1, 4, false).with(0, new ItemStack(Items.SAND), 1);
        BlockPos dropFrom = MACHINE.above(8);
        Supplier<ImpactDynamoBlockEntity> dynamo = () -> EnergyBalanceTests.at(helper, MACHINE, ImpactDynamoBlockEntity.class);
        int[] dropped = new int[1];
        helper.startSequence()
                .thenExecute(() -> {
                    ForeignInventories.install(helper, MACHINE.below(), store);
                    helper.setBlock(MACHINE, ModBlocks.IMPACT_DYNAMO.get());
                    dynamo.get().sideConfig().setAuto(TransferKind.ITEM, true, true);
                    dynamo.get().invalidateCapabilitiesOnSideChange();
                    full(dynamo.get().outputHandler());
                })
                .thenExecuteFor(120, () -> {
                    dynamo.get().energyStorage().setEnergy(0);
                    if (dropped[0] < 4 && helper.getLevel().getGameTime() % 25 == 0) {
                        helper.setBlock(dropFrom, Blocks.SAND);
                        dropped[0]++;
                    }
                })
                .thenIdle(30)
                .thenExecute(() -> {
                    helper.assertValueEqual(dropped[0], 4, "the rig: the sand that fell");
                    helper.assertValueEqual(store.total(), 4L, "sand in the chest under a dynamo whose slots are full of dirt");
                    helper.assertBlockPresent(Blocks.SAND, MACHINE.above());
                })
                .thenSucceed();
    }

    // ------------------------------------------------------------------ a lot and its hatches

    /** An Electric Blast Furnace with twenty iron dust and ten blend in it: ten steel, out of a hatch that brings them out itself. */
    private record Furnace(GameTestHelper helper, EnergyBalanceTests.Rig rig, BlockPos outlet, ForeignInventories.DeepSlots store) {
        static Furnace of(GameTestHelper helper) {
            return new Furnace(helper, EnergyBalanceTests.electricBlastFurnace(helper, CORNER, LARGEST, ModBlocks.CONSTANTAN_HEATING_COIL.get()),
                    MultiblockRigs.furnaceOutlet(CORNER, LARGEST),
                    new ForeignInventories.DeepSlots(1, 1_000_000, false).with(0, new ItemStack(ModItems.STEEL_INGOT.get()), 1));
        }

        ElectricBlastFurnaceBlockEntity controller() {
            return (ElectricBlastFurnaceBlockEntity) rig.machine().get();
        }

        BlockPos second() {
            return outlet.north(2);
        }

        HatchBlockEntity hatch(BlockPos at) {
            return EnergyBalanceTests.at(helper, at, HatchBlockEntity.class);
        }

        void build() {
            ForeignInventories.install(helper, outlet.east(), store);
            EnergyBalanceTests.start(rig.machine(), rig.place(), true);
            hatch(outlet).setAuto(true);
        }

        void charge() {
            helper.assertTrue(controller().isFormed(), "the rig: the furnace stands");
            MachineItemHandler slots = hatch(MultiblockRigs.furnaceInlet(CORNER, LARGEST)).items();
            slots.insertItem(0, new ItemStack(ModItems.IRON_DUST.get(), 2 * GIVEN), false);
            slots.insertItem(1, new ItemStack(ModItems.CALCITE_BLEND.get(), GIVEN), false);
            EnergyBalanceTests.prime(controller());
        }

        void hold() {
            OwnPassTests.hold(controller());
        }

        /** The steel past the hatch, without the one that lay there from the start. */
        long given() {
            return store.total() - 1;
        }

        int inHatches() {
            return WorldMachineRigs.count(controller().outputItems(), ModItems.STEEL_INGOT.get());
        }

        void ranOut() {
            hold();
            helper.assertTrue(controller().lot() == 0 && controller().inputItems().count() == 0, "the furnace is through its charge");
        }
    }

    /** The chest has room for three of the ten: seven are in the hatch, and not one is lost or there twice. */
    @GameTest(template = ARENA, timeoutTicks = 900)
    public static void whatAChestHasNoRoomForLiesInTheHatch(GameTestHelper helper) {
        Furnace furnace = Furnace.of(helper);
        furnace.store().room = 3;
        helper.startSequence()
                .thenExecute(furnace::build)
                .thenExecuteAfter(5, furnace::charge)
                .thenWaitUntil(furnace::ranOut)
                .thenExecute(() -> {
                    helper.assertValueEqual(furnace.given(), 3L, "steel in a chest with room for three");
                    helper.assertValueEqual(furnace.inHatches(), GIVEN - 3, "steel in the hatch");
                })
                .thenSucceed();
    }

    /** A hatch full of dirt holds up no steel the chest past it takes; a chest that breaks its word has it owed, not gone. */
    @GameTest(template = ARENA, timeoutTicks = 900)
    public static void aFullHatchHoldsUpNothingTheChestPastItTakes(GameTestHelper helper) {
        Furnace furnace = Furnace.of(helper);
        furnace.store().breaksItsPromise = true;
        helper.startSequence()
                .thenExecute(furnace::build)
                .thenExecuteAfter(5, () -> {
                    full(furnace.hatch(furnace.outlet()).items());
                    furnace.charge();
                })
                .thenWaitUntil(() -> {
                    furnace.hold();
                    helper.assertTrue(furnace.controller().lot() > 0 && furnace.controller().halt() == Halt.NO_ROOM,
                            "the lot is done and waits for the chest that would not take it after all: " + furnace.controller().halt());
                })
                .thenExecute(() -> furnace.store().breaksItsPromise = false)
                .thenWaitUntil(furnace::ranOut)
                .thenExecute(() -> {
                    helper.assertValueEqual(furnace.given(), (long) GIVEN, "steel in the chest past a hatch full of dirt");
                    helper.assertValueEqual(furnace.inHatches(), 0, "steel in the hatch");
                })
                .thenSucceed();
    }

    /** What a hatch's Filter keeps in does not get out past it either: the chest beside that hatch sees none of it. */
    @GameTest(template = ARENA, timeoutTicks = 900)
    public static void aFilterThatKeepsAProductInKeepsItFromTheChestAsWell(GameTestHelper helper) {
        Furnace furnace = Furnace.of(helper);
        helper.startSequence()
                .thenExecute(furnace::build)
                .thenExecuteAfter(5, () -> {
                    furnace.hatch(furnace.outlet()).filter().setStackInSlot(0, StoreRigs.only(new ItemStack(Items.COBBLESTONE)));
                    furnace.charge();
                })
                .thenExecuteFor(60, furnace::hold)
                .thenExecute(() -> {
                    helper.assertValueEqual(furnace.controller().halt(), Halt.FILTERED, "what the furnace says");
                    helper.assertValueEqual(furnace.given(), 0L, "steel in the chest past a hatch that lets only cobblestone through");
                    helper.setBlock(furnace.second(), ModBlocks.hatch(HatchKind.ITEM, HatchDirection.OUTPUT, MachineTier.NETHERITE).get());
                })
                .thenWaitUntil(furnace::ranOut)
                .thenExecute(() -> {
                    helper.assertValueEqual(furnace.given(), 0L, "steel past the shut hatch once another one takes it");
                    helper.assertValueEqual(furnace.inHatches(), GIVEN, "steel in the hatch without a Filter");
                })
                .thenSucceed();
    }

    /**
     * A belt takes its tick's worth of the lot as it is made and refuses the hatch's own pass on that tick: the hatch goes on being
     * served every tick, or what the belt left would go out at a tenth of its rate.
     */
    @GameTest(template = ARENA, timeoutTicks = 900)
    public static void aBeltPastAHatchHasItsTicksWorthEveryTick(GameTestHelper helper) {
        Furnace furnace = Furnace.of(helper);
        int worth = 64;
        int ticks = 200;
        ForeignInventories.Belt belt = new ForeignInventories.Belt(helper.getLevel()::getGameTime, worth, ItemStack.EMPTY);
        long[] before = new long[1];
        Runnable keep = () -> {
            furnace.hold();
            MachineItemHandler charge = furnace.hatch(MultiblockRigs.furnaceInlet(CORNER, LARGEST)).items();
            for (int slot = 0; slot < charge.getSlots(); slot++) {
                charge.setStackInSlot(slot, new ItemStack(slot % 3 == 0 ? ModItems.CALCITE_BLEND.get() : ModItems.IRON_DUST.get(), charge.getSlotLimit(slot)));
            }
        };
        helper.startSequence()
                .thenExecute(() -> {
                    furnace.build();
                    ForeignInventories.install(helper, furnace.outlet().east(), belt);
                })
                .thenExecuteFor(60, keep)
                .thenExecute(() -> {
                    helper.assertTrue(furnace.inHatches() > worth, "the rig: the furnace makes more than the belt takes, and its hatch holds "
                            + furnace.inHatches() + ", lots of " + furnace.controller().lot() + " in " + furnace.controller().duration());
                    before[0] = belt.received;
                })
                .thenExecuteFor(ticks, keep)
                .thenExecute(() -> {
                    long got = belt.received - before[0];
                    helper.assertTrue(got >= PipeBenchmark.HELD * worth * ticks, "a belt of " + worth + " a tick past a furnace's hatch got " + got
                            + " steel in " + ticks + " ticks (PerTickDoors.hasGoneOut)");
                })
                .thenSucceed();
    }

    /** Two hatches: what stands past the one that brings things out goes before the slots of both. */
    @GameTest(template = ARENA, timeoutTicks = 900)
    public static void aChestPastOneHatchGoesBeforeTheSlotsOfAll(GameTestHelper helper) {
        Furnace furnace = Furnace.of(helper);
        ForeignInventories.DeepSlots shut = OwnPassTests.sink();
        helper.startSequence()
                .thenExecute(() -> {
                    furnace.build();
                    ForeignInventories.install(helper, furnace.second().east(), shut);
                    helper.setBlock(furnace.second(), ModBlocks.hatch(HatchKind.ITEM, HatchDirection.OUTPUT, MachineTier.NETHERITE).get());
                })
                .thenExecuteAfter(5, furnace::charge)
                .thenWaitUntil(furnace::ranOut)
                .thenExecute(() -> {
                    helper.assertValueEqual(furnace.given(), (long) GIVEN, "steel in the chest past the hatch that brings it out");
                    helper.assertValueEqual(furnace.inHatches(), 0, "steel in the slots of either hatch");
                    helper.assertValueEqual(shut.total(), 0L, "steel past the hatch that does not");
                })
                .thenSucceed();
    }

    /** And a fluid a hatch's Filter keeps in: the tank past that hatch sees none of it until the Filter is out. */
    @GameTest(template = FIELD, timeoutTicks = 900)
    public static void aFilterThatKeepsAFluidInKeepsItFromTheTankAsWell(GameTestHelper helper) {
        ChemicalRecipe.Kind kind = ChemicalRecipe.Kind.REFINING;
        EnergyBalanceTests.Rig rig = EnergyBalanceTests.chemicalPlant(helper, CORNER, kind, 1);
        MultiblockRigs.PlantHatches hatches = MultiblockRigs.PlantHatches.of(CORNER, kind, 1);
        Supplier<ChemicalPlantBlockEntity> plant = () -> (ChemicalPlantBlockEntity) rig.machine().get();
        Supplier<HatchBlockEntity> outlet = () -> EnergyBalanceTests.at(helper, hatches.fluidOut(), HatchBlockEntity.class);
        ForeignInventories.Tanks past = new ForeignInventories.Tanks(1_000_000, new FluidStack(ModFluids.ETHANOL.source().get(), 1));
        helper.startSequence()
                .thenExecute(() -> {
                    ForeignInventories.install(helper, hatches.fluidOut().east(), past);
                    EnergyBalanceTests.start(rig.machine(), rig.place(), true);
                    outlet.get().setAuto(true);
                    outlet.get().filter().setStackInSlot(0, StoreRigs.only(new FluidStack(Fluids.WATER, 1)));
                })
                .thenExecuteAfter(5, () -> {
                    MachineItemHandler sugar = EnergyBalanceTests.at(helper, hatches.itemIn(), HatchBlockEntity.class).items();
                    sugar.insertItem(0, new ItemStack(Items.SUGAR, 64), false);
                    HatchBlockEntity inlet = EnergyBalanceTests.at(helper, hatches.fluidIn(), HatchBlockEntity.class);
                    inlet.tank().setFluid(new FluidStack(Fluids.WATER, inlet.tank().getCapacity()));
                    EnergyBalanceTests.prime(plant.get());
                })
                .thenExecuteFor(200, () -> OwnPassTests.hold(plant.get()))
                .thenExecute(() -> {
                    helper.assertValueEqual(past.total(), 1L, "ethanol in the tank past a hatch that lets only water through");
                    helper.assertValueEqual(plant.get().halt(), Halt.FILTERED, "what the refinery says");
                    outlet.get().filter().setStackInSlot(0, ItemStack.EMPTY);
                })
                .thenWaitUntil(() -> {
                    OwnPassTests.hold(plant.get());
                    helper.assertTrue(past.total() > 1, "with the Filter out the ethanol goes on, but the refinery says " + plant.get().halt());
                })
                .thenSucceed();
    }

    /** The same for a fluid: a tank full of water beside one that takes the ethanol. */
    @GameTest(template = FIELD, timeoutTicks = 900)
    public static void aFullTankHoldsUpNothingTheTankPastItTakes(GameTestHelper helper) {
        ChemicalRecipe.Kind kind = ChemicalRecipe.Kind.REFINING;
        EnergyBalanceTests.Rig rig = EnergyBalanceTests.chemicalPlant(helper, CORNER, kind, 1);
        MultiblockRigs.PlantHatches hatches = MultiblockRigs.PlantHatches.of(CORNER, kind, 1);
        Supplier<ChemicalPlantBlockEntity> plant = () -> (ChemicalPlantBlockEntity) rig.machine().get();
        ForeignInventories.Tanks past = new ForeignInventories.Tanks(1_000_000, new FluidStack(ModFluids.ETHANOL.source().get(), 1));
        int[] water = new int[1];
        int bucketful = EnergyBalanceTests.plantRecipe(helper, kind, 1).fluidResults().getFirst().getAmount();
        helper.startSequence()
                .thenExecute(() -> {
                    ForeignInventories.install(helper, hatches.fluidOut().east(), past);
                    EnergyBalanceTests.start(rig.machine(), rig.place(), true);
                    HatchBlockEntity outlet = EnergyBalanceTests.at(helper, hatches.fluidOut(), HatchBlockEntity.class);
                    outlet.setAuto(true);
                    outlet.tank().setFluid(new FluidStack(Fluids.WATER, outlet.tank().getCapacity()));
                    water[0] = outlet.tank().getFluidAmount();
                })
                .thenExecuteAfter(5, () -> {
                    MachineItemHandler sugar = EnergyBalanceTests.at(helper, hatches.itemIn(), HatchBlockEntity.class).items();
                    sugar.insertItem(0, new ItemStack(Items.SUGAR, 64), false);
                    HatchBlockEntity inlet = EnergyBalanceTests.at(helper, hatches.fluidIn(), HatchBlockEntity.class);
                    inlet.tank().setFluid(new FluidStack(Fluids.WATER, inlet.tank().getCapacity()));
                    EnergyBalanceTests.prime(plant.get());
                })
                .thenWaitUntil(() -> {
                    OwnPassTests.hold(plant.get());
                    helper.assertTrue(past.total() > 1 && plant.get().lot() == 0, "ethanol past a hatch whose tank is full of water, which says "
                            + plant.get().halt());
                    helper.assertValueEqual((past.total() - 1) % bucketful, 0L, "what is over of whole operations");
                    FluidStack held = EnergyBalanceTests.at(helper, hatches.fluidOut(), HatchBlockEntity.class).tank().getFluid();
                    helper.assertTrue(held.is(Fluids.WATER) && held.getAmount() == water[0], "the water is untouched: " + held);
                })
                .thenSucceed();
    }

    /** A hatch whose own chunk is there and the chest's only in memory: the steel goes into the hatch, or it would be gone after a start. */
    @GameTest(template = EMPTY, timeoutTicks = 1200)
    public static void nothingGoesStraightIntoAChestThatOnlyStaysInMemory(GameTestHelper helper) {
        HeldChunks chunk = new HeldChunks(helper, -71_300, -71_400);
        // Wide enough that the controller is two blocks from the edge: a change to it is told to comparators through a solid block.
        int side = ElectricBlastFurnaceBlockEntity.side(2);
        BlockPos corner = chunk.of(16 - side, 100, 4);
        BlockPos outlet = MultiblockRigs.furnaceOutlet(corner, 2);
        BlockPos inlet = MultiblockRigs.furnaceInlet(corner, 2);
        ElectricBlastFurnaceBlockEntity[] box = new ElectricBlastFurnaceBlockEntity[1];
        BarrelBlockEntity[] barrel = new BarrelBlockEntity[1];
        chunk.hold(HeldChunks.TICKED);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(chunk.isThere() && chunk.isNextThere(), "both chunks are there"))
                .thenExecute(() -> {
                    MultiblockRigs.buildElectricFurnace(helper, corner, 2, ModBlocks.CONSTANTAN_HEATING_COIL.get(), pos -> true);
                    helper.setBlock(outlet, ModBlocks.ITEM_OUTPUT_HATCH.get());
                    helper.setBlock(inlet, ModBlocks.ITEM_INPUT_HATCH.get());
                    helper.setBlock(outlet.east(), Blocks.BARREL);
                    box[0] = EnergyBalanceTests.at(helper, MultiblockRigs.controllerPos(corner, side), ElectricBlastFurnaceBlockEntity.class);
                    barrel[0] = EnergyBalanceTests.at(helper, outlet.east(), BarrelBlockEntity.class);
                    EnergyBalanceTests.at(helper, outlet, HatchBlockEntity.class).setAuto(true);
                })
                .thenWaitUntil(() -> helper.assertTrue(box[0].isFormed(), "the rig: it stands"))
                .thenExecute(() -> {
                    // So that the place past the hatch is known to it already: what it knows goes on answering.
                    EnergyBalanceTests.at(helper, outlet, HatchBlockEntity.class).items().setStackInSlot(0, new ItemStack(Items.IRON_INGOT));
                })
                .thenWaitUntil(() -> helper.assertValueEqual(barrel[0].countItem(Items.IRON_INGOT), 1, "the rig: iron pushed into the barrel"))
                .thenExecute(() -> chunk.hold(HeldChunks.ALONE))
                .thenWaitUntil(() -> helper.assertTrue(chunk.isThere() && !chunk.isNextThere(), "the barrel's chunk is only in memory"))
                .thenExecute(() -> {
                    MachineItemHandler charge = EnergyBalanceTests.at(helper, inlet, HatchBlockEntity.class).items();
                    charge.insertItem(0, new ItemStack(ModItems.IRON_DUST.get(), 2), false);
                    charge.insertItem(1, new ItemStack(ModItems.CALCITE_BLEND.get(), 1), false);
                    for (int tick = 0; tick < 2_000 && box[0].outputItems().count() == 0; tick++) {
                        OwnPassTests.hold(box[0]);
                        box[0].serverTick(helper.getLevel(), box[0].getBlockPos(), box[0].getBlockState());
                    }
                    boolean loaded = chunk.isNextThere();
                    int inHatch = box[0].outputItems().count();
                    int inBarrel = barrel[0].countItem(ModItems.STEEL_INGOT.get());
                    chunk.letGo();
                    helper.assertTrue(!loaded, "handing it over loads nothing");
                    helper.assertValueEqual(inBarrel, 0, "steel in a barrel whose chunk is only in memory");
                    helper.assertValueEqual(inHatch, 1, "steel in the hatch");
                })
                .thenSucceed();
    }

    // ------------------------------------------------------------------ the machines that work an area

    /** A tick takes several stones and hands them on in one: the store has room for three, and every stone is somewhere. */
    @GameTest(template = PLATFORM, timeoutTicks = 600)
    public static void everyStoneAShifterTakesIsInTheStoreOrInItsSlots(GameTestHelper helper) {
        EnergyBalanceTests.Rig rig = WorldMachineRigs.blockShifter(helper, MACHINE);
        ForeignInventories.DeepSlots store = OwnPassTests.sink();
        store.room = 3;
        int[] stones = new int[1];
        Supplier<BlockShifterBlockEntity> shifter = () -> (BlockShifterBlockEntity) rig.machine().get();
        helper.startSequence()
                .thenExecute(() -> {
                    ForeignInventories.install(helper, MACHINE.below(), store);
                    EnergyBalanceTests.start(rig.machine(), rig.place(), true);
                    rig.upkeep().run();
                    shifter.get().sideConfig().setAuto(TransferKind.ITEM, true, true);
                    shifter.get().invalidateCapabilitiesOnSideChange();
                    stones[0] = standing(helper);
                })
                .thenWaitUntil(() -> {
                    OwnPassTests.hold(shifter.get());
                    helper.assertValueEqual(standing(helper), 0, "stones still standing");
                })
                .thenExecute(() -> {
                    helper.assertTrue(stones[0] > 3, "the rig: stones there were: " + stones[0]);
                    helper.assertValueEqual(store.total(), 3L, "cobblestone in the store with room for three");
                    helper.assertValueEqual(WorldMachineRigs.count(shifter.get().outputHandler()), stones[0] - 3, "cobblestone in its slots");
                })
                .thenSucceed();
    }

    private static int standing(GameTestHelper helper) {
        int stones = 0;
        for (BlockPos pos : BlockPos.betweenClosed(MACHINE.offset(-2, 2, -2), MACHINE.offset(2, 2, 2))) {
            stones += helper.getBlockState(pos).is(Blocks.STONE) ? 1 : 0;
        }
        return stones;
    }

    /** Whole buckets come up, and with room for three millibuckets past it the rest of the first one is in the tank. */
    @GameTest(template = PLATFORM, timeoutTicks = 600)
    public static void everyBucketAPumpBringsUpIsPastItOrInItsTank(GameTestHelper helper) {
        EnergyBalanceTests.Rig rig = WorldMachineRigs.pump(helper, MACHINE, false);
        ForeignInventories.Tanks past = OwnPassTests.drain();
        past.room = 3;
        Supplier<PumpBlockEntity> pump = () -> (PumpBlockEntity) rig.machine().get();
        helper.startSequence()
                .thenExecute(rig.surround())
                .thenExecute(() -> {
                    ForeignInventories.install(helper, MACHINE.above(), past);
                    EnergyBalanceTests.start(rig.machine(), rig.place(), true);
                    pump.get().sideConfig().setAuto(TransferKind.FLUID, true, true);
                    pump.get().invalidateCapabilitiesOnSideChange();
                })
                .thenWaitUntil(() -> {
                    rig.upkeep().run();
                    OwnPassTests.hold(pump.get());
                    helper.assertTrue(pump.get().tank().getFluidAmount() > 0, "water in its tank");
                })
                .thenExecute(() -> {
                    helper.assertValueEqual(past.total(), 3L, "water past a face with room for three millibuckets");
                    helper.assertValueEqual((past.total() + pump.get().tank().getFluidAmount()) % 1000, 0L, "millibuckets over of whole buckets");
                })
                .thenSucceed();
    }

    /**
     * A point of experience is never halved: the tank past the pylon takes three millibuckets, and its own, with room for one point and
     * one millibucket, holds the rest of that point and nothing of the next.
     */
    @GameTest(template = PLATFORM, timeoutTicks = 600)
    public static void noPointOfExperienceIsHalvedBetweenTwoTanks(GameTestHelper helper) {
        EnergyBalanceTests.Rig rig = WorldMachineRigs.arcPylonThatKills(helper, MACHINE);
        ForeignInventories.Tanks past = OwnPassTests.drain();
        past.room = 3;
        Supplier<ArcPylonBlockEntity> pylon = () -> (ArcPylonBlockEntity) rig.machine().get();
        int unit = ArcPylonBlockEntity.experienceUnit();
        int[] had = new int[1];
        helper.startSequence()
                .thenExecute(rig.surround())
                .thenExecute(() -> {
                    ForeignInventories.install(helper, MACHINE.north(), past);
                    EnergyBalanceTests.start(rig.machine(), rig.place(), true);
                    pylon.get().sideConfig().setAuto(TransferKind.FLUID, true, true);
                    pylon.get().invalidateCapabilitiesOnSideChange();
                    had[0] = pylon.get().tank().getCapacity() - unit - 1;
                    pylon.get().tank().setFluid(new FluidStack(ModFluids.LIQUID_EXPERIENCE.source().get(), had[0]));
                    past.room = 0;
                })
                .thenExecuteAfter(1, () -> {
                    // From here on, so that what it holds already is not what goes past.
                    past.room = 3;
                })
                .thenWaitUntil(() -> {
                    rig.upkeep().run();
                    OwnPassTests.hold(pylon.get());
                    helper.assertTrue(past.total() == 3 && pylon.get().tank().getFluidAmount() > had[0], "experience past its face and in its tank: "
                            + past.total() + " and " + (pylon.get().tank().getFluidAmount() - had[0]));
                })
                .thenExecute(() -> helper.assertValueEqual((past.total() + pylon.get().tank().getFluidAmount() - had[0]) % unit, 0L,
                        "millibuckets over of whole points"))
                .thenSucceed();
    }

    private static void full(net.neoforged.neoforge.items.IItemHandler slots) {
        for (int slot = 0; slot < slots.getSlots(); slot++) {
            ((IItemHandlerModifiable) slots).setStackInSlot(slot, new ItemStack(Items.DIRT, slots.getSlotLimit(slot)));
        }
    }
}
