package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.gametest.ForeignInventories.Flasks;
import dev.symo.actualgenerators.gametest.ForeignInventories.Tanks;
import dev.symo.actualgenerators.gametest.ForeignInventories.Vat;
import dev.symo.actualgenerators.logistics.ChemicalStore;
import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.logistics.SystemStore;
import dev.symo.actualgenerators.machine.TransferKind;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;
import org.jetbrains.annotations.Nullable;

import static dev.symo.actualgenerators.gametest.CompatTests.call;
import static dev.symo.actualgenerators.gametest.CompatTests.foreign;
import static dev.symo.actualgenerators.gametest.CompatTests.item;
import static dev.symo.actualgenerators.gametest.CompatTests.make;
import static dev.symo.actualgenerators.gametest.CompatTests.padOn;
import static dev.symo.actualgenerators.gametest.CompatTests.place;
import static dev.symo.actualgenerators.gametest.PatternPushTests.PUSHER;

/**
 * Refined Storage's own Autocrafter at a pad with Push: a pattern goes whole into one machine, as one of AE2's does.
 * Registered by {@link CompatTests}, so it runs with {@code -Pcompat} only.
 */
@PrefixGameTestTemplate(false)
public final class RefinedStoragePatternTests {
    private static final String ARENA = "arena";
    private static final String RS = "com.refinedmods.refinedstorage.";
    private static final String CRAFTER = RS + "common.autocrafting.autocrafter.AutocrafterBlockEntity";
    private static final String ACTION = RS + "api.core.Action";
    private static final String COMPONENTS = RS + "common.content.DataComponents";
    private static final String CRAFTING = RS + "api.network.autocrafting.AutocraftingNetworkComponent";
    /** As the Autocrafter saves it: locked until the machine it faces is empty. */
    private static final int UNTIL_THE_MACHINE_IS_EMPTY = 2;
    private static final BlockPos FIRST = new BlockPos(4, 2, 2);
    private static final BlockPos SECOND = new BlockPos(6, 2, 2);
    private static final BlockPos DOOR = PUSHER.south();

    private RefinedStoragePatternTests() {
    }

    /** Two kinds of item and a fluid: a question moves nothing, and a yes brings all of it into one machine, once. */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = ARENA, timeoutTicks = 200)
    public static void anAutocraftersPatternGoesWholeIntoOneMachine(GameTestHelper helper) {
        List<Vat> machines = rig(helper, 3);
        helper.startSequence()
                .thenIdle(5)
                .thenExecute(() -> {
                    for (int pattern = 1; pattern <= 4; pattern++) {
                        String before = held(machines);
                        helper.assertValueEqual(hand(helper, "SIMULATE", pattern()), "ACCEPTED", "what the pad says to pattern " + pattern);
                        helper.assertValueEqual(held(machines), before, "what the machines hold after a question");
                        helper.assertValueEqual(hand(helper, "EXECUTE", pattern()), "ACCEPTED", "pattern " + pattern + " going in");
                        for (Vat machine : machines) {
                            int sets = machine.count(Items.GOLD_INGOT) / 2;
                            helper.assertValueEqual(holds(machine), sets * 4 + " iron, " + sets * 2 + " gold, " + sets * 500 + " mB",
                                    "a machine holds whole patterns only, after pattern " + pattern + ": " + held(machines));
                        }
                        helper.assertValueEqual(machines.stream().mapToInt(machine -> machine.count(Items.GOLD_INGOT)).sum(), pattern * 2,
                                "gold in all machines, each pattern once, after pattern " + pattern);
                    }
                })
                .thenSucceed();
    }

    /** One slot, so the iron has room and the gold has none: the Autocrafter is refused, and nothing has moved. */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = ARENA, timeoutTicks = 200)
    public static void aPatternThatHasNoRoomIsRefusedWhole(GameTestHelper helper) {
        List<Vat> machines = rig(helper, 1);
        helper.startSequence()
                .thenIdle(5)
                .thenExecute(() -> {
                    helper.assertValueEqual(hand(helper, "SIMULATE", pattern()), "REJECTED", "what the pad says to a pattern without room");
                    helper.assertValueEqual(hand(helper, "EXECUTE", pattern()), "REJECTED", "and to one handed over all the same");
                    helper.assertValueEqual(held(machines), held(rigOfNothing()), "what the machines hold of it");
                    helper.assertValueEqual(hand(helper, "SIMULATE", List.of(amount(Items.IRON_INGOT, 4), water(500))), "ACCEPTED",
                            "the same without the gold");
                })
                .thenSucceed();
    }

    /** Set to wait until the machine is empty, it hands each machine one pattern and is locked until one of them is empty again. */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = ARENA, timeoutTicks = 200)
    public static void anAutocrafterThatWaitsForAnEmptyMachineFillsEachOnce(GameTestHelper helper) {
        List<Vat> machines = rig(helper, 3);
        helper.startSequence()
                .thenIdle(5)
                .thenExecute(() -> waitForAnEmptyMachine(helper))
                .thenIdle(3)
                .thenExecute(() -> {
                    helper.assertValueEqual(both(helper), "ACCEPTED, ACCEPTED", "the first pattern");
                    helper.assertValueEqual(both(helper), "ACCEPTED, ACCEPTED", "the second, while the other machine is empty");
                    for (Vat machine : machines) {
                        helper.assertValueEqual(holds(machine), "4 iron, 2 gold, 500 mB", "one pattern in each machine: " + held(machines));
                    }
                    helper.assertValueEqual(both(helper), "LOCKED, LOCKED", "a third while both have something in them");
                })
                .thenIdle(5)
                .thenExecute(() -> {
                    helper.assertValueEqual(both(helper), "LOCKED, LOCKED", "and some ticks later");
                    empty(machines.get(1));
                })
                .thenIdle(3)
                .thenExecute(() -> {
                    helper.assertValueEqual(both(helper), "ACCEPTED, ACCEPTED", "the third once a machine is empty");
                    helper.assertValueEqual(holds(machines.get(0)), "4 iron, 2 gold, 500 mB", "the machine that still had its first");
                    helper.assertValueEqual(holds(machines.get(1)), "4 iron, 2 gold, 500 mB", "the machine that was emptied");
                })
                .thenSucceed();
    }

    /**
     * After a load, and where its chunk is loaded and does not tick, an Autocrafter hands over a pattern without having asked whether a
     * machine is empty. One machine is busy and has room, the other is empty and can never take this pattern.
     */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = ARENA, timeoutTicks = 200)
    public static void anAutocrafterThatHasNotAskedYetWaitsForAnEmptyMachineToo(GameTestHelper helper) {
        Vat busy = new Vat(4, new Tanks(4_000, FluidStack.EMPTY), 0, helper.absolutePos(FIRST));
        Vat tooSmall = new Vat(1, new Tanks(4_000, FluidStack.EMPTY), 0, helper.absolutePos(SECOND));
        rig(helper, List.of(busy, tooSmall));
        busy.slots.setStackInSlot(3, new ItemStack(Items.DIAMOND));
        helper.startSequence()
                .thenIdle(5)
                .thenExecute(() -> {
                    helper.assertValueEqual(both(helper), "ACCEPTED, ACCEPTED", "the rig: a pattern while the Autocrafter waits for nothing");
                    empty(busy);
                    busy.slots.setStackInSlot(3, new ItemStack(Items.DIAMOND));
                    waitForAnEmptyMachine(helper);
                })
                .thenIdle(5)
                .thenExecute(() -> {
                    helper.assertValueEqual(both(helper), "REJECTED, REJECTED", "a pattern while the one machine for it holds a diamond");
                    // As a load does it, and a change of its state: it forgets whom it has asked.
                    crafter(helper).setBlockState(crafter(helper).getBlockState());
                    helper.assertValueEqual(both(helper), "REJECTED, REJECTED", "the first pattern after a load");
                    helper.assertValueEqual(holds(busy), "0 iron, 0 gold, 0 mB", "what went into the machine that was not empty");
                    empty(busy);
                    helper.assertValueEqual(both(helper), "ACCEPTED, ACCEPTED", "the same once that machine is empty");
                })
                .thenSucceed();
    }

    /** An Autocrafter at the machine itself sees no chemical there. One that a pipe keeps full of it would lock the craft for good. */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = ARENA, timeoutTicks = 200)
    public static void aChemicalInAMachineLocksNoAutocrafter(GameTestHelper helper) {
        List<Vat> machines = List.of(new FedVat(helper.absolutePos(FIRST)), new FedVat(helper.absolutePos(SECOND)));
        rig(helper, machines);
        helper.startSequence()
                .thenIdle(5)
                .thenExecute(() -> waitForAnEmptyMachine(helper))
                .thenIdle(3)
                .thenExecute(() -> {
                    helper.assertValueEqual(both(helper), "ACCEPTED, ACCEPTED", "a pattern for a machine with nothing but a chemical in it");
                    helper.assertValueEqual(both(helper), "ACCEPTED, ACCEPTED", "one for the other machine");
                    helper.assertValueEqual(both(helper), "LOCKED, LOCKED", "a third, now that both hold items");
                })
                .thenSucceed();
    }

    /** Or a pattern would go in twice, once by each way, and one of two kinds would be refused. Whoever else stands there has the door. */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = ARENA, timeoutTicks = 200)
    public static void anAutocrafterSeesNoSlotsAndNoTanksAtAPad(GameTestHelper helper) {
        PatternPushTests.mixedRig(helper, List.of(FIRST), TransferKind.ITEM, TransferKind.FLUID);
        helper.assertValueEqual(doors(helper), "items true, fluids true", "what a pad shows a barrel");
        helper.setBlock(PUSHER, facingThePad());
        helper.assertValueEqual(doors(helper), "items false, fluids false", "what it shows an Autocrafter in its place");
        helper.succeed();
    }

    /** The whole way: a network that has the things and the pattern, and a craft somebody asked for. */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = ARENA, timeoutTicks = 900)
    public static void aCraftOfANetworkArrivesInAMachineAndNothingIsLost(GameTestHelper helper) {
        List<Vat> machines = rig(helper, 3);
        BlockPos way = PUSHER.above();
        PadFace[] pad = new PadFace[1];
        helper.runAfterDelay(10, () -> place(helper, way, "refinedstorage:interface", Direction.SOUTH));
        helper.runAfterDelay(20, () -> place(helper, way.above(), "refinedstorage:creative_controller", Direction.SOUTH));
        helper.runAfterDelay(30, () -> place(helper, way.north(), "refinedstorage:1k_storage_block", Direction.SOUTH));
        helper.runAfterDelay(40, () -> pad[0] = padOn(helper, way, Direction.SOUTH));
        helper.startSequence()
                .thenIdle(100)
                .thenExecute(() -> {
                    SystemStore network = pad[0].targetSystem();
                    helper.assertTrue(network != null && network.on(), "the rig: a network that is on");
                    helper.assertValueEqual(network.insert(new ItemStack(Items.IRON_INGOT), 40, false), 40L, "the rig: iron into the network");
                    helper.assertValueEqual(network.insert(new ItemStack(Items.GOLD_INGOT), 40, false), 40L, "the rig: gold into the network");
                    teach(helper);
                })
                .thenIdle(10)
                .thenExecute(() -> {
                    Object grid = call(CRAFTER, crafter(helper), "getNetworkForItem");
                    Object crafting = call(RS + "api.network.Network", grid, "getComponent", foreign(CRAFTING));
                    Object answer = call(CRAFTING, crafting, "ensureTask", amountsKind(Items.DIAMOND), 3L,
                            constant(RS + "api.storage.Actor", "EMPTY"), neverCalledOff());
                    helper.assertValueEqual(String.valueOf(answer), "TASK_CREATED", "the rig: the craft that was asked for");
                })
                .thenWaitUntil(() -> helper.assertValueEqual(machines.stream().mapToInt(machine -> machine.count(Items.GOLD_INGOT)).sum(), 6,
                        "gold of three patterns in the machines"))
                .thenIdle(40)
                .thenExecute(() -> {
                    for (Vat machine : machines) {
                        helper.assertValueEqual(machine.count(Items.IRON_INGOT), machine.count(Items.GOLD_INGOT) * 2,
                                "iron beside the gold in each machine, by whole patterns: " + held(machines));
                    }
                    SystemStore network = pad[0].targetSystem();
                    helper.assertValueEqual(network.held(new ItemStack(Items.IRON_INGOT)) + machines.stream().mapToInt(machine -> machine.count(Items.IRON_INGOT)).sum(),
                            40L, "iron in the network and the machines together");
                    helper.assertValueEqual(network.held(new ItemStack(Items.GOLD_INGOT)) + machines.stream().mapToInt(machine -> machine.count(Items.GOLD_INGOT)).sum(),
                            40L, "gold in the network and the machines together");
                })
                .thenSucceed();
    }

    // ------------------------------------------------------------------ the rig

    /** An Autocrafter that faces a pad with Push, and two machines of another mod behind pads that receive. */
    /** An Autocrafter is called after the block it stands at, and at a pad after the machines the pad leads to. */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = ARENA)
    public static void anAutocrafterGoesByTheMachinesBehindItsPad(GameTestHelper helper) {
        rig(helper, 4);
        helper.assertValueEqual(PatternTargetTests.said((Component) call(CRAFTER, crafter(helper), "getName")),
                "gui.actualgenerators.pattern_targets.pad[" + ForeignInventories.STAND_IN.getDescriptionId() + "]",
                "an Autocrafter at a pad that leads to two of the same block goes by");
        helper.succeed();
    }

    private static List<Vat> rig(GameTestHelper helper, int slots) {
        return rig(helper, Stream.of(FIRST, SECOND)
                .map(at -> new Vat(slots, new Tanks(4_000, FluidStack.EMPTY), 0, helper.absolutePos(at))).toList());
    }

    private static List<Vat> rig(GameTestHelper helper, List<Vat> machines) {
        ForeignInventories.install(helper, FIRST, machines.get(0));
        ForeignInventories.install(helper, SECOND, machines.get(1));
        PatternPushTests.mixedRig(helper, facingThePad(), List.of(FIRST, SECOND), TransferKind.ITEM, TransferKind.FLUID);
        return machines;
    }

    /** As the Autocrafter's window sets it. */
    private static void waitForAnEmptyMachine(GameTestHelper helper) {
        CompoundTag set = new CompoundTag();
        set.putInt("lm", UNTIL_THE_MACHINE_IS_EMPTY);
        call(CRAFTER, crafter(helper), "readConfiguration", set, helper.getLevel().registryAccess());
    }

    /** A machine with a chemical in it that stays, as one has it that a pipe feeds. */
    private static final class FedVat extends Vat implements ChemicalStore {
        private final Flasks gas = new Flasks(1, 1_000).with(0, ForeignInventories.GAS, 1_000);

        FedVat(BlockPos at) {
            super(3, new Tanks(4_000, FluidStack.EMPTY), 0, at);
        }

        @Override
        public int tanks() {
            return gas.tanks();
        }

        @Override
        public @Nullable ResourceLocation chemicalIn(int tank) {
            return gas.chemicalIn(tank);
        }

        @Override
        public long amountIn(int tank) {
            return gas.amountIn(tank);
        }

        @Override
        public boolean isFor(int tank, ResourceLocation chemical) {
            return gas.isFor(tank, chemical);
        }

        @Override
        public boolean takes(int tank, ResourceLocation chemical) {
            return gas.takes(tank, chemical);
        }

        @Override
        public long insert(ResourceLocation chemical, long amount, boolean simulate) {
            return gas.insert(chemical, amount, simulate);
        }

        @Override
        public long extract(ResourceLocation chemical, long amount, boolean simulate) {
            return gas.extract(chemical, amount, simulate);
        }
    }

    private static BlockState facingThePad() {
        Block block = BuiltInRegistries.BLOCK.get(ResourceLocation.parse("refinedstorage:autocrafter"));
        return block.getStateDefinition().getPossibleStates().stream()
                .filter(state -> call(RS + "common.support.AbstractDirectionalBlock", null, "tryExtractDirection", state) == Direction.SOUTH)
                .findFirst().orElseThrow(() -> new GameTestAssertException("the rig: no Autocrafter that faces south"));
    }

    private static List<Vat> rigOfNothing() {
        return List.of(new Vat(1, new Tanks(4_000, FluidStack.EMPTY), 0, null), new Vat(1, new Tanks(4_000, FluidStack.EMPTY), 0, null));
    }

    private static BlockEntity crafter(GameTestHelper helper) {
        BlockEntity crafter = helper.getBlockEntity(PUSHER);
        helper.assertTrue(foreign(CRAFTER).isInstance(crafter), "the rig: an Autocrafter at " + PUSHER);
        return crafter;
    }

    private static List<Object> pattern() {
        return List.of(amount(Items.IRON_INGOT, 4), amount(Items.GOLD_INGOT, 2), water(500));
    }

    private static Object amountsKind(Item item) {
        return make(RS + "common.support.resource.ItemResource", item);
    }

    private static Object amount(Item item, long count) {
        return make(RS + "api.resource.ResourceAmount", amountsKind(item), count);
    }

    private static Object water(long amount) {
        return make(RS + "api.resource.ResourceAmount", make(RS + "common.support.resource.FluidResource", Fluids.WATER), amount);
    }

    private static String hand(GameTestHelper helper, String action, List<Object> pattern) {
        return String.valueOf(call(CRAFTER, crafter(helper), "accept", pattern, CompatTests.ae2Enum(ACTION, action)));
    }

    /** Asked and handed over, as an Autocrafter does it in one go. */
    private static String both(GameTestHelper helper) {
        return hand(helper, "SIMULATE", pattern()) + ", " + hand(helper, "EXECUTE", pattern());
    }

    private static String holds(Vat machine) {
        return machine.count(Items.IRON_INGOT) + " iron, " + machine.count(Items.GOLD_INGOT) + " gold, " + machine.inputs.amountOf(Fluids.WATER) + " mB";
    }

    private static String held(List<Vat> machines) {
        return String.join("; ", machines.stream().map(RefinedStoragePatternTests::holds).toList());
    }

    private static void empty(Vat machine) {
        for (int slot = 0; slot < machine.getSlots(); slot++) {
            machine.slots.setStackInSlot(slot, ItemStack.EMPTY);
        }
        machine.inputs.drain(Integer.MAX_VALUE, IFluidHandler.FluidAction.EXECUTE);
    }

    private static String doors(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pad = helper.absolutePos(DOOR);
        return "items " + (level.getCapability(Capabilities.ItemHandler.BLOCK, pad, Direction.NORTH) != null)
                + ", fluids " + (level.getCapability(Capabilities.FluidHandler.BLOCK, pad, Direction.NORTH) != null);
    }

    /** Puts a pattern into the Autocrafter: four iron and two gold make a diamond. */
    @SuppressWarnings("unchecked")
    private static void teach(GameTestHelper helper) {
        Object components = constant(COMPONENTS, "INSTANCE");
        ItemStack written = new ItemStack(item("refinedstorage:pattern"));
        written.set((DataComponentType<Object>) call(COMPONENTS, components, "getPatternState"),
                make(RS + "common.autocrafting.PatternState", UUID.randomUUID(),
                        CompatTests.ae2Enum(RS + "common.autocrafting.patterngrid.PatternType", "PROCESSING")));
        List<Object> things = new ArrayList<>();
        for (Object each : List.of(amount(Items.IRON_INGOT, 4), amount(Items.GOLD_INGOT, 2))) {
            things.add(Optional.of(make(RS + "common.autocrafting.ProcessingPatternState$ProcessingIngredient", each, List.of())));
        }
        written.set((DataComponentType<Object>) call(COMPONENTS, components, "getProcessingPatternState"),
                make(RS + "common.autocrafting.ProcessingPatternState", things, List.of(Optional.of(amount(Items.DIAMOND, 1)))));
        CompoundTag slots = new CompoundTag();
        slots.put("i0", written.save(helper.getLevel().registryAccess()));
        CompoundTag tag = new CompoundTag();
        tag.put("patterns", slots);
        crafter(helper).loadWithComponents(tag, helper.getLevel().registryAccess());
    }

    /** What {@code ensureTask} asks for last: whether somebody has called the craft off meanwhile. */
    private static Object neverCalledOff() {
        for (Method method : foreign(CRAFTING).getMethods()) {
            if (method.getName().equals("ensureTask")) {
                return constant(method.getParameterTypes()[3].getName(), "NONE");
            }
        }
        throw new GameTestAssertException("no ensureTask: another version of the mod?");
    }

    private static Object constant(String type, String name) {
        try {
            return foreign(type).getField(name).get(null);
        } catch (ReflectiveOperationException thrown) {
            throw new GameTestAssertException("no " + type + "." + name + ": another version of the mod?");
        }
    }
}
