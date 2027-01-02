package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.logistics.FilterContents;
import dev.symo.actualgenerators.logistics.FilterTerms;
import dev.symo.actualgenerators.logistics.SlotList;
import dev.symo.actualgenerators.machine.Halt;
import dev.symo.actualgenerators.machine.MachineBlock;
import dev.symo.actualgenerators.machine.MachineBlockEntity;
import dev.symo.actualgenerators.machine.MachineItemHandler;
import dev.symo.actualgenerators.machine.MachineTier;
import dev.symo.actualgenerators.machine.OversizedStacks;
import dev.symo.actualgenerators.machine.multiblock.HatchBlock;
import dev.symo.actualgenerators.machine.multiblock.HatchBlockEntity;
import dev.symo.actualgenerators.machine.multiblock.HatchDirection;
import dev.symo.actualgenerators.machine.multiblock.HatchIntake;
import dev.symo.actualgenerators.machine.multiblock.HatchKind;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity;
import dev.symo.actualgenerators.processing.BlastFurnace;
import dev.symo.actualgenerators.processing.BlastMode;
import dev.symo.actualgenerators.processing.ChemicalPlantBlockEntity;
import dev.symo.actualgenerators.processing.ElectricBlastFurnaceBlockEntity;
import dev.symo.actualgenerators.processing.ResonanceCrusherBlockEntity;
import dev.symo.actualgenerators.recipe.ChemicalRecipe;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModFluids;
import dev.symo.actualgenerators.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * What an item input hatch pulls by itself: only items that a recipe of its controller uses, and
 * never one it already holds into its last empty slot while the store has another ingredient. From
 * a 2x2 drawer with two ingredients of a recipe it pulls the largest multiple of that recipe it
 * can, and nothing else. Every controller that takes an item input hatch has a test here: its
 * hatch beside ONE store holding what one of its recipes takes and things it does not, read every
 * tick, and the controller has to work off what came in.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class HatchIntakeTests {
    private static final String PLATFORM = "platform";
    private static final String ARENA = "arena";
    private static final String FIELD = "field";
    private static final BlockPos MACHINE = new BlockPos(2, 1, 2);
    private static final BlockPos CORNER = new BlockPos(1, 1, 1);
    private static final String SUFFIX = "PullsOnlyWhatItUses";
    private static final long DEEP = 1_000_000L;
    private static final int TANK = 2_000_000_000;

    private HatchIntakeTests() {
    }

    /** What lies in a slot the hatch has no more of, because the config was changed since, is still in it and falls out with it. */
    @GameTest(template = PLATFORM)
    public static void whatLiesInASlotTheConfigTookAwayIsKept(GameTestHelper helper) {
        helper.setBlock(MACHINE, ModBlocks.hatch(HatchKind.ITEM, HatchDirection.INPUT, MachineTier.IRON).get());
        BlockEntity back = Saves.reload(helper, MACHINE, saved -> {
            CompoundTag last = OversizedStacks.write(new ItemStack(Items.DIAMOND, 7), helper.getLevel().registryAccess());
            last.putInt("Slot", 39);
            ListTag slots = new ListTag();
            slots.add(last);
            CompoundTag items = new CompoundTag();
            items.put("Items", slots);
            items.putInt("Size", 40);
            saved.put("Items", items);
        });
        helper.assertTrue(back instanceof HatchBlockEntity hatch && hatch.items().getSlots() >= 1, "the rig: an item hatch, and it is " + back);
        helper.getLevel().destroyBlock(helper.absolutePos(MACHINE), false);
        int lying = helper.getEntities(EntityType.ITEM, MACHINE, 3).stream().map(ItemEntity::getItem).filter(stack -> stack.is(Items.DIAMOND)).mapToInt(ItemStack::getCount).sum();
        helper.assertValueEqual(lying, 7, "diamonds out of the 40th slot of a hatch that has fewer now");
        helper.succeed();
    }

    /**
     * Every controller that takes an item input hatch says what its hatches pull (not
     * {@link HatchIntake#ANYTHING}) and has its test here, named {@code <its id in camel case>
     * PullsOnlyWhatItUses}.
     */
    @GameTest(template = PLATFORM)
    public static void everyControllerWithAnItemInputHatchHasAnIntakeTest(GameTestHelper helper) {
        List<String> tests = new ArrayList<>();
        for (Method method : HatchIntakeTests.class.getDeclaredMethods()) {
            if (method.isAnnotationPresent(GameTest.class)) {
                tests.add(method.getName());
            }
        }
        int found = 0;
        for (var entry : ModBlocks.BLOCKS.getEntries()) {
            if (!(entry.get() instanceof MachineBlock)) {
                continue;
            }
            helper.setBlock(MACHINE, entry.get());
            BlockEntity entity = helper.getBlockEntity(MACHINE);
            boolean takes = entity instanceof MultiblockControllerBlockEntity controller
                    && controller.acceptsHatch(HatchKind.ITEM, HatchDirection.INPUT);
            HatchIntake intake = takes ? ((MultiblockControllerBlockEntity) entity).hatchIntake(helper.getLevel()) : null;
            helper.setBlock(MACHINE, Blocks.AIR);
            if (!takes) {
                continue;
            }
            found++;
            if (intake == HatchIntake.ANYTHING) {
                throw new GameTestAssertException(entry.getId() + " takes an item input hatch and does not say what "
                        + "its hatches pull: override buildIntake (HatchIntake)");
            }
            String name = MachineFrameworkTests.camel(entry.getId().getPath()) + SUFFIX;
            if (!tests.contains(name)) {
                throw new GameTestAssertException(entry.getId() + " takes an item input hatch and has no intake test: add "
                        + name + " to HatchIntakeTests");
            }
        }
        helper.assertTrue(found >= 7, "the walk found the controllers that take an item input hatch: " + found);
        helper.succeed();
    }

    // ------------------------------------------------------------------ one a controller

    /**
     * The smallest box with the smallest hatch, four slots, beside a 2x2 drawer of dirt, iron
     * dust, calcite blend and coal: dust and blend come in two to one, coal into one slot, the
     * dirt never, and the furnace makes steel of it.
     */
    @GameTest(template = ARENA, timeoutTicks = 600)
    public static void crudeBlastFurnacePullsOnlyWhatItUses(GameTestHelper helper) {
        BlockPos inlet = CORNER.offset(0, 1, 1);
        BlockPos outlet = CORNER.offset(2, 1, 1);
        ForeignInventories.DeepSlots drawer = drawer(new ItemStack(Blocks.DIRT), new ItemStack(ModItems.IRON_DUST.get()),
                new ItemStack(ModItems.CALCITE_BLEND.get()), new ItemStack(Items.COAL));
        pulls(helper, "crude_blast_furnace", () -> EnergyBalanceTests.at(helper,
                        MultiblockRigs.controllerPos(CORNER, 3), MachineBlockEntity.class),
                () -> crudeBox(helper, inlet, outlet),
                inlet, inlet.west(), drawer, List.of(new Door(outlet, outlet.east(), sink())),
                held -> ratio(held, ModItems.IRON_DUST.get(), 2, ModItems.CALCITE_BLEND.get(), 1, "crude_blast_furnace"),
                400);
    }

    /**
     * On copper coils, where raw bauxite is an ingredient too (with coal dust, which the drawer
     * does not hold): the steel's two come in two to one, and neither the bauxite nor the dirt.
     */
    @GameTest(template = ARENA, timeoutTicks = 600)
    public static void electricBlastFurnacePullsOnlyWhatItUses(GameTestHelper helper) {
        int stop = ElectricBlastFurnaceBlockEntity.MIN_STOP;
        EnergyBalanceTests.Rig rig = EnergyBalanceTests.electricBlastFurnace(helper, CORNER, stop,
                ModBlocks.COPPER_HEATING_COIL.get());
        BlockPos inlet = MultiblockRigs.furnaceInlet(CORNER, stop);
        BlockPos outlet = MultiblockRigs.furnaceOutlet(CORNER, stop);
        ForeignInventories.DeepSlots drawer = drawer(new ItemStack(Blocks.DIRT), new ItemStack(item("raw_bauxite")),
                new ItemStack(ModItems.IRON_DUST.get()), new ItemStack(ModItems.CALCITE_BLEND.get()));
        pulls(helper, "electric_blast_furnace", rig.machine(), rig.place(),
                inlet, inlet.west(), drawer, List.of(new Door(outlet, outlet.east(), sink())),
                held -> {
                    String wrong = only(held, "electric_blast_furnace", ModItems.IRON_DUST.get(), ModItems.CALCITE_BLEND.get());
                    return wrong != null ? wrong
                            : ratio(held, ModItems.IRON_DUST.get(), 2, ModItems.CALCITE_BLEND.get(), 1, "electric_blast_furnace");
                },
                300);
    }

    /** Set to smelting, either furnace has its hatch pull what a furnace smelts, all kinds of it, and nothing of what only its alloys take. */
    @GameTest(template = ARENA, timeoutTicks = 600)
    public static void inSmeltingAHatchPullsWhateverAFurnaceSmelts(GameTestHelper helper) {
        int stop = ElectricBlastFurnaceBlockEntity.MIN_STOP;
        Map<BlockPos, BlockPos> doors = Map.of(CORNER.offset(0, 1, 1), MultiblockRigs.controllerPos(CORNER, 3),
                MultiblockRigs.furnaceInlet(CORNER, stop), MultiblockRigs.controllerPos(CORNER, ElectricBlastFurnaceBlockEntity.side(stop)));
        var sequence = helper.startSequence();
        for (boolean crude : List.of(true, false)) {
            BlockPos inlet = crude ? CORNER.offset(0, 1, 1) : MultiblockRigs.furnaceInlet(CORNER, stop);
            ForeignInventories.DeepSlots drawer = drawer(new ItemStack(Blocks.DIRT), new ItemStack(ModItems.CALCITE_BLEND.get()), new ItemStack(Items.COAL),
                    new ItemStack(Items.SAND), new ItemStack(ModItems.IRON_DUST.get()));
            String which = crude ? "the crude furnace" : "the electric furnace";
            sequence.thenExecute(() -> {
                        BlockPos.betweenClosed(CORNER.offset(-1, 0, 0), CORNER.offset(3, 5, 3)).forEach(pos -> helper.setBlock(pos, Blocks.AIR));
                        ForeignInventories.install(helper, inlet.west(), drawer);
                        if (crude) {
                            crudeBox(helper, inlet, CORNER.offset(2, 1, 1));
                        } else {
                            MultiblockRigs.buildElectricFurnace(helper, CORNER, stop, ModBlocks.COPPER_HEATING_COIL.get(), pos -> true);
                            helper.setBlock(inlet, ModBlocks.ITEM_INPUT_HATCH.get());
                        }
                    })
                    .thenExecuteAfter(5, () -> {
                        MultiblockControllerBlockEntity furnace = EnergyBalanceTests.at(helper, doors.get(inlet), MultiblockControllerBlockEntity.class);
                        helper.assertTrue(furnace.isFormed(), "the rig: " + which + " stands");
                        ((BlastFurnace) furnace).setMode(BlastMode.SMELTING);
                        EnergyBalanceTests.at(helper, inlet, HatchBlockEntity.class).setAuto(true);
                    })
                    .thenExecuteAfter(100, () -> {
                        IItemHandler held = EnergyBalanceTests.at(helper, inlet, HatchBlockEntity.class).items();
                        for (Item pulled : List.of(Items.SAND, ModItems.IRON_DUST.get())) {
                            helper.assertTrue(count(held, pulled) > 0, which + " set to smelting pulls no " + pulled + ": " + contents(held));
                        }
                        for (Item left : List.of(Items.DIRT, ModItems.CALCITE_BLEND.get())) {
                            helper.assertValueEqual(count(held, left), 0, which + " set to smelting: " + left + " in its hatch, which no furnace smelts: " + contents(held));
                        }
                        helper.assertValueEqual(count(held, Items.COAL) > 0, crude, which + ": coal in its hatch, which the crude one burns and the electric one has no use for: " + contents(held));
                        EnergyBalanceTests.at(helper, inlet, HatchBlockEntity.class).setAuto(false);
                    });
        }
        sequence.thenSucceed();
    }

    /**
     * A Filter for iron dust and calcite blend in the hatch, and past it, first, raw bauxite and coal
     * dust, another recipe's whole charge: the dust and the blend still come in two to one and
     * steel is made. The hatch picked the aluminium, whose things its own Filter keeps out, and
     * pulled nothing (the judge, 2026-12-23). Mutation: {@code offers} without {@code lets}.
     */
    @GameTest(template = FIELD, timeoutTicks = 600)
    public static void aFilterInAnInputHatchLeavesTheOtherRecipesOut(GameTestHelper helper) {
        int stop = ElectricBlastFurnaceBlockEntity.MIN_STOP;
        EnergyBalanceTests.Rig rig = EnergyBalanceTests.electricBlastFurnace(helper, CORNER, stop,
                ModBlocks.COPPER_HEATING_COIL.get());
        BlockPos inlet = MultiblockRigs.furnaceInlet(CORNER, stop);
        BlockPos outlet = MultiblockRigs.furnaceOutlet(CORNER, stop);
        ForeignInventories.DeepSlots drawer = drawer(new ItemStack(item("raw_bauxite")), new ItemStack(ModItems.COAL_DUST.get()),
                new ItemStack(ModItems.IRON_DUST.get()), new ItemStack(ModItems.CALCITE_BLEND.get()));
        pulls(helper, "electric_blast_furnace", rig.machine(),
                () -> {
                    rig.place().run();
                    EnergyBalanceTests.at(helper, inlet, HatchBlockEntity.class).filter().setStackInSlot(0, StoreRigs.filter(
                            FilterContents.Entry.ofItem(new ItemStack(ModItems.IRON_DUST.get())),
                            FilterContents.Entry.ofItem(new ItemStack(ModItems.CALCITE_BLEND.get()))));
                },
                inlet, inlet.west(), drawer, List.of(new Door(outlet, outlet.east(), sink())),
                held -> {
                    String wrong = only(held, "electric_blast_furnace", ModItems.IRON_DUST.get(), ModItems.CALCITE_BLEND.get());
                    return wrong != null ? wrong
                            : ratio(held, ModItems.IRON_DUST.get(), 2, ModItems.CALCITE_BLEND.get(), 1, "electric_blast_furnace");
                },
                300);
    }

    /**
     * Three of four slots hold iron dust and the drawer has no calcite blend, only more dust and coal: the last slot waits for the
     * blend, and what a pipe brings of it goes in. Mutation: {@code pullLoose} gives the fuel the slots kept for ingredients too.
     */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void theFuelTakesNoSlotAMissingIngredientWaitsFor(GameTestHelper helper) {
        BlockPos inlet = CORNER.offset(0, 1, 1);
        ItemStack dust = new ItemStack(ModItems.IRON_DUST.get());
        helper.startSequence()
                .thenExecute(() -> {
                    ForeignInventories.install(helper, inlet.west(), drawer(dust, new ItemStack(Items.COAL)));
                    crudeBox(helper, inlet, CORNER.offset(2, 1, 1));
                    HatchBlockEntity hatch = EnergyBalanceTests.at(helper, inlet, HatchBlockEntity.class);
                    for (int slot = 0; slot < hatch.items().getSlots() - 1; slot++) {
                        hatch.items().insertItem(slot, dust.copyWithCount(64), false);
                    }
                    helper.assertValueEqual(empty(hatch.items()), 1, "the rig: the slots with nothing in them");
                    hatch.setAuto(true);
                })
                .thenExecuteAfter(60, () -> {
                    IItemHandler held = EnergyBalanceTests.at(helper, inlet, HatchBlockEntity.class).items();
                    helper.assertValueEqual(count(held, Items.COAL), 0, "coal in the one slot the calcite blend has: " + contents(held));
                    ItemStack left = held.insertItem(held.getSlots() - 1, new ItemStack(ModItems.CALCITE_BLEND.get(), 32), false);
                    helper.assertTrue(left.isEmpty(), "the blend a pipe brings goes in: " + contents(held));
                })
                .thenSucceed();
    }

    /**
     * A plain hatch whose Filter names calcite blend alone, beside a drawer of it: every slot fills.
     * One was kept empty for the iron dust its own Filter never lets in. Mutation: {@code couldCome}
     * always true.
     */
    @GameTest(template = FIELD, timeoutTicks = 200)
    public static void aHatchKeepsNoSlotForWhatItsFilterKeepsOut(GameTestHelper helper) {
        ItemStack blend = new ItemStack(ModItems.CALCITE_BLEND.get());
        everySlotFillsWith(helper, blend, StoreRigs.only(blend));
    }

    /** An entry's Keep, Amount and slots are for a pad: a hatch reads what the entry lets through and no more. */
    @GameTest(template = FIELD, timeoutTicks = 200)
    public static void aHatchReadsNoneOfAnEntrysNumbers(GameTestHelper helper) {
        ItemStack blend = new ItemStack(ModItems.CALCITE_BLEND.get());
        FilterTerms numbers = FilterTerms.NONE.withKeep(1).withAmount(1).withSlots(SlotList.parse("40"));
        everySlotFillsWith(helper, blend, StoreRigs.filter(FilterContents.Entry.ofItem(blend).withTerms(numbers),
                FilterContents.Entry.ofItem(blend).withBlacklist(true).withTerms(FilterTerms.NONE.withSlots(SlotList.parse("1-3")))));
    }

    /** A hatch that takes in reads the entries for In: what an entry blocks for Out and Push alone comes in. */
    @GameTest(template = FIELD, timeoutTicks = 200)
    public static void aHatchReadsNoEntryForPush(GameTestHelper helper) {
        ItemStack blend = new ItemStack(ModItems.CALCITE_BLEND.get());
        everySlotFillsWith(helper, blend, StoreRigs.filter(FilterContents.Entry.ofItem(blend).withDirections(true, false, false),
                FilterContents.Entry.ofItem(blend).withBlacklist(true).withDirections(false, true, true)));
    }

    private static void everySlotFillsWith(GameTestHelper helper, ItemStack blend, ItemStack filter) {
        int stop = ElectricBlastFurnaceBlockEntity.MIN_STOP;
        EnergyBalanceTests.Rig rig = EnergyBalanceTests.electricBlastFurnace(helper, CORNER, stop,
                ModBlocks.COPPER_HEATING_COIL.get());
        BlockPos inlet = MultiblockRigs.furnaceInlet(CORNER, stop);
        helper.startSequence()
                .thenExecute(() -> {
                    ForeignInventories.install(helper, inlet.west(), drawer(blend));
                    rig.place().run();
                    helper.setBlock(inlet, ModBlocks.ITEM_INPUT_HATCH.get());
                    HatchBlockEntity hatch = EnergyBalanceTests.at(helper, inlet, HatchBlockEntity.class);
                    hatch.filter().setStackInSlot(0, filter);
                    hatch.setAuto(true);
                })
                .thenExecuteAfter(60, () -> {
                    IItemHandler held = EnergyBalanceTests.at(helper, inlet, HatchBlockEntity.class).items();
                    for (int slot = 0; slot < held.getSlots(); slot++) {
                        helper.assertTrue(held.getStackInSlot(slot).is(blend.getItem()), "slot " + slot + " of " + held.getSlots()
                                + " holds calcite blend, the one thing the hatch's Filter lets in, but it holds " + contents(held));
                    }
                })
                .thenSucceed();
    }

    /**
     * A machine with all it needs and an empty output hatch whose Filter names something else says
     * that the Filter is what stops it, and works on once the Filter is out. It said its output was
     * full (the judge, 2026-12-23). One after the other on the same spot: the Electric Blast
     * Furnace and the four plants that fit the template. Mutation: {@code whyNoRoom} always {@code NO_ROOM}.
     */
    @GameTest(template = FIELD, timeoutTicks = 1200)
    public static void anOutputFilterThatKeepsTheProductInIsNamed(GameTestHelper helper) {
        record Case(String name, EnergyBalanceTests.Rig rig, BlockPos itemOut, BlockPos fluidOut) {
        }
        int least = ElectricBlastFurnaceBlockEntity.MIN_STOP;
        List<Case> cases = new ArrayList<>();
        cases.add(new Case("electric_blast_furnace", EnergyBalanceTests.electricBlastFurnace(helper, CORNER, least,
                ModBlocks.COPPER_HEATING_COIL.get()), MultiblockRigs.furnaceOutlet(CORNER, least), null));
        for (ChemicalRecipe.Kind kind : List.of(ChemicalRecipe.Kind.REFINING, ChemicalRecipe.Kind.REACTING,
                ChemicalRecipe.Kind.GROWING, ChemicalRecipe.Kind.DRILLING)) {
            int stop = ChemicalPlantBlockEntity.MIN_STOP;
            MultiblockRigs.PlantHatches hatches = MultiblockRigs.PlantHatches.of(CORNER, kind, stop);
            cases.add(new Case(kind.name(), EnergyBalanceTests.chemicalPlant(helper, CORNER, kind, stop), hatches.itemOut(), hatches.fluidOut()));
        }
        List<String> wrong = new ArrayList<>();
        var sequence = helper.startSequence();
        for (Case each : cases) {
            Runnable supply = () -> {
                MachineBlockEntity machine = each.rig().machine().get();
                machine.energyStorage().setEnergy(machine.energyStorage().capacity() / 2);
                each.rig().upkeep().run();
            };
            // Of the two, the rig lays the one its recipe has something for.
            Consumer<ItemStack> filter = put -> {
                for (BlockPos pos : new BlockPos[] {each.itemOut(), each.fluidOut()}) {
                    if (pos != null && helper.getBlockState(pos).getBlock() instanceof HatchBlock) {
                        EnergyBalanceTests.at(helper, pos, HatchBlockEntity.class).filter().setStackInSlot(0, put);
                    }
                }
            };
            sequence.thenExecute(() -> {
                        for (BlockPos pos : BlockPos.betweenClosed(CORNER, CORNER.offset(20, 19, 20))) {
                            helper.setBlock(pos, Blocks.AIR);
                        }
                        each.rig().place().run();
                        filter.accept(StoreRigs.filter(FilterContents.Entry.ofItem(new ItemStack(Items.DIRT)),
                                FilterContents.Entry.ofFluid(new FluidStack(Fluids.LAVA, 1))));
                    })
                    // The Furnace's coils take a while to be hot.
                    .thenExecuteFor(60, supply)
                    .thenExecute(() -> {
                        Halt says = each.rig().machine().get().halt();
                        if (says != Halt.FILTERED) {
                            wrong.add(each.name() + " says " + says);
                        }
                        filter.accept(ItemStack.EMPTY);
                    })
                    .thenExecuteFor(20, supply)
                    .thenExecute(() -> {
                        Halt says = each.rig().machine().get().halt();
                        if (says != Halt.NONE) {
                            wrong.add(each.name() + " says " + says + " with the Filter out again");
                        }
                    });
        }
        sequence.thenExecute(() -> helper.assertTrue(wrong.isEmpty(), wrong.size() + " wrong with a Filter for dirt and lava in the way out: " + wrong))
                .thenSucceed();
    }

    /** Iron ore and raw copper beside dirt and iron ingots: the two it crushes come in, and nothing else. */
    @GameTest(template = ARENA, timeoutTicks = 900)
    public static void resonanceCrusherPullsOnlyWhatItUses(GameTestHelper helper) {
        int stop = ResonanceCrusherBlockEntity.MIN_STOP;
        MultiblockRigs.Fork fork = new MultiblockRigs.Fork(CORNER, stop);
        EnergyBalanceTests.Rig rig = EnergyBalanceTests.resonanceCrusher(helper, CORNER, stop);
        ForeignInventories.DeepSlots drawer = drawer(new ItemStack(Blocks.DIRT), new ItemStack(Items.IRON_INGOT),
                new ItemStack(Items.IRON_ORE), new ItemStack(Items.RAW_COPPER));
        pulls(helper, "resonance_crusher", rig.machine(), rig.place(),
                fork.itemIn(), fork.itemIn().west(), drawer,
                List.of(new Door(fork.itemOut(), fork.itemOut().east(), sink())),
                held -> only(held, "resonance_crusher", Items.IRON_ORE, Items.RAW_COPPER),
                600);
    }

    /** Sugar beside a copper ingot (the Reactor's), a glass pane and dirt: only the sugar comes in. */
    @GameTest(template = FIELD, timeoutTicks = 600)
    public static void refineryPullsOnlyWhatItUses(GameTestHelper helper) {
        ChemicalRecipe.Kind kind = ChemicalRecipe.Kind.REFINING;
        int stop = ChemicalPlantBlockEntity.MIN_STOP;
        EnergyBalanceTests.Rig rig = EnergyBalanceTests.chemicalPlant(helper, CORNER, kind, stop);
        MultiblockRigs.PlantHatches hatches = MultiblockRigs.PlantHatches.of(CORNER, kind, stop);
        ForeignInventories.DeepSlots drawer = drawer(new ItemStack(Blocks.DIRT), new ItemStack(Items.COPPER_INGOT),
                new ItemStack(Items.GLASS_PANE), new ItemStack(Items.SUGAR));
        pulls(helper, "refinery", rig.machine(), rig.place(),
                hatches.itemIn(), hatches.itemIn().west(), drawer,
                List.of(new Door(hatches.fluidIn(), hatches.fluidIn().west(),
                                new ForeignInventories.Tanks(TANK, new FluidStack(Fluids.WATER, TANK))),
                        new Door(hatches.fluidOut(), hatches.fluidOut().east(), drain())),
                held -> only(held, "refinery", Items.SUGAR),
                200);
    }

    /**
     * An item input hatch on the Reactor beside Polymer, a glass pane, a copper ingot and dirt:
     * the three come in one to one to one, the dirt never, and it makes circuit boards.
     */
    @GameTest(template = FIELD, timeoutTicks = 600)
    public static void chemicalReactorPullsOnlyWhatItUses(GameTestHelper helper) {
        ChemicalRecipe.Kind kind = ChemicalRecipe.Kind.REACTING;
        int stop = ChemicalPlantBlockEntity.MIN_STOP;
        EnergyBalanceTests.Rig rig = EnergyBalanceTests.chemicalPlant(helper, CORNER, kind, stop);
        MultiblockRigs.PlantHatches hatches = MultiblockRigs.PlantHatches.of(CORNER, kind, stop);
        ForeignInventories.DeepSlots drawer = drawer(new ItemStack(Blocks.DIRT), new ItemStack(ModItems.POLYMER.get()),
                new ItemStack(Items.GLASS_PANE), new ItemStack(Items.COPPER_INGOT));
        pulls(helper, "chemical_reactor", rig.machine(),
                () -> {
                    rig.place().run();
                    helper.setBlock(hatches.itemIn(),
                            ModBlocks.hatch(HatchKind.ITEM, HatchDirection.INPUT, MachineTier.NETHERITE).get());
                },
                hatches.itemIn(), hatches.itemIn().west(), drawer,
                List.of(new Door(hatches.itemOut(), hatches.itemOut().east(), sink())),
                held -> {
                    String wrong = only(held, "chemical_reactor", ModItems.POLYMER.get(), Items.GLASS_PANE, Items.COPPER_INGOT);
                    if (wrong != null) {
                        return wrong;
                    }
                    int polymer = count(held, ModItems.POLYMER.get());
                    int panes = count(held, Items.GLASS_PANE);
                    int copper = count(held, Items.COPPER_INGOT);
                    return polymer == panes && panes == copper ? null : String.format(Locale.ROOT,
                            "chemical_reactor's hatch held %d Polymer, %d glass panes and %d copper ingots: its own "
                                    + "pull broke the circuit board's one to one to one (HatchIntake)", polymer, panes, copper);
                },
                300);
    }

    /**
     * Beside a drawer of dirt, quartz, sand and a copper ingot: one quartz to four sand come in,
     * as its quartz is grown, and nothing else. The brine is there from the start.
     */
    @GameTest(template = FIELD, timeoutTicks = 600)
    public static void growthChamberPullsOnlyWhatItUses(GameTestHelper helper) {
        ChemicalRecipe.Kind kind = ChemicalRecipe.Kind.GROWING;
        int stop = ChemicalPlantBlockEntity.MIN_STOP;
        EnergyBalanceTests.Rig rig = EnergyBalanceTests.chemicalPlant(helper, CORNER, kind, stop);
        MultiblockRigs.PlantHatches hatches = MultiblockRigs.PlantHatches.of(CORNER, kind, stop);
        ForeignInventories.DeepSlots drawer = drawer(new ItemStack(Blocks.DIRT), new ItemStack(Items.QUARTZ),
                new ItemStack(Items.SAND), new ItemStack(Items.COPPER_INGOT));
        pulls(helper, "growth_chamber", rig.machine(), rig.place(),
                hatches.itemIn(), hatches.itemIn().west(), drawer,
                List.of(new Door(hatches.fluidIn(), hatches.fluidIn().west(),
                                new ForeignInventories.Tanks(TANK, new FluidStack(ModFluids.THERMAL_BRINE.source().get(), TANK))),
                        new Door(hatches.itemOut(), hatches.itemOut().east(), sink())),
                held -> ratio(held, Items.QUARTZ, 1, Items.SAND, 4, "growth_chamber"),
                300);
    }

    /** Lead and nickel beside dirt and iron: one to one, as Darmstadtium is made, and neither of the others. */
    @GameTest(template = FIELD, timeoutTicks = 600)
    public static void particleColliderPullsOnlyWhatItUses(GameTestHelper helper) {
        ChemicalRecipe.Kind kind = ChemicalRecipe.Kind.COLLIDING;
        int stop = ChemicalPlantBlockEntity.MIN_STOP;
        EnergyBalanceTests.Rig rig = EnergyBalanceTests.chemicalPlant(helper, CORNER, kind, stop);
        MultiblockRigs.PlantHatches hatches = MultiblockRigs.PlantHatches.of(CORNER, kind, stop);
        Item nickel = item("nickel_ingot");
        ForeignInventories.DeepSlots drawer = drawer(new ItemStack(Blocks.DIRT), new ItemStack(nickel),
                new ItemStack(item("lead_ingot")), new ItemStack(Items.IRON_INGOT));
        pulls(helper, "particle_collider", rig.machine(), rig.place(),
                hatches.itemIn(), hatches.itemIn().north(), drawer,
                List.of(new Door(hatches.itemOut(), hatches.itemOut().north(), sink())),
                held -> only(held, "particle_collider", item("lead_ingot"), nickel),
                300);
    }

    // ------------------------------------------------------------------ the kept slot

    /**
     * The drawer has the iron dust and the coal first and the blend only later: the hatch keeps a
     * slot for the blend while it waits, so the steel starts once the blend is there. Taking
     * whatever came first filled all four slots with dust and the furnace never ran.
     */
    @GameTest(template = ARENA, timeoutTicks = 600)
    public static void aHatchThatMetOneIngredientFirstStillTakesTheOther(GameTestHelper helper) {
        BlockPos inlet = CORNER.offset(0, 1, 1);
        BlockPos outlet = CORNER.offset(2, 1, 1);
        BlockPos controller = MultiblockRigs.controllerPos(CORNER, 3);
        ForeignInventories.DeepSlots drawer = new ForeignInventories.DeepSlots(4, Long.MAX_VALUE / 4, true);
        drawer.with(0, new ItemStack(ModItems.IRON_DUST.get()), DEEP).with(1, new ItemStack(Items.COAL), DEEP);
        drawer.givesOnly = true;
        int[] workedAt = {-1};
        int[] tick = {0};
        helper.startSequence()
                .thenExecute(() -> {
                    ForeignInventories.install(helper, inlet.west(), drawer);
                    ForeignInventories.install(helper, outlet.east(), sink());
                    crudeBox(helper, inlet, outlet);
                })
                .thenExecuteAfter(10, () -> {
                    MultiblockControllerBlockEntity furnace = EnergyBalanceTests.at(helper, controller,
                            MultiblockControllerBlockEntity.class);
                    helper.assertTrue(furnace.structure() != null, "the rig: the furnace did not form");
                    EnergyBalanceTests.at(helper, inlet, HatchBlockEntity.class).setAuto(true);
                    EnergyBalanceTests.at(helper, outlet, HatchBlockEntity.class).setAuto(true);
                })
                .thenIdle(60)
                .thenExecute(() -> {
                    IItemHandler held = EnergyBalanceTests.at(helper, inlet, HatchBlockEntity.class).items();
                    helper.assertTrue(count(held, ModItems.IRON_DUST.get()) > 0, "the hatch took no iron dust: "
                            + contents(held));
                    helper.assertTrue(empty(held) > 0, "the hatch filled its last slot before the blend was there: "
                            + contents(held) + " (HatchIntake keeps one for an ingredient nobody brought yet)");
                    drawer.with(2, new ItemStack(ModItems.CALCITE_BLEND.get()), DEEP);
                })
                .thenExecuteFor(150, () -> {
                    tick[0]++;
                    if (workedAt[0] < 0 && EnergyBalanceTests.at(helper, controller, MachineBlockEntity.class).isWorking()) {
                        workedAt[0] = tick[0];
                    }
                })
                .thenExecute(() -> helper.assertTrue(workedAt[0] >= 0, "the furnace never started once the blend was "
                        + "in the drawer: " + contents(EnergyBalanceTests.at(helper, inlet, HatchBlockEntity.class).items())))
                .thenSucceed();
    }

    // ------------------------------------------------------------------ a recipe that cannot run stops no other

    /**
     * One iron dust left over from the steel, the blend beside it, and a deep store of what tungsten is made of. The steel has as
     * many of its kinds in the chest and comes first by its name, and one dust is not enough for it: it won every pass, brought
     * nothing, and the furnace stood beside a full chest (2026-12-30).
     */
    @GameTest(template = ARENA, timeoutTicks = 600)
    public static void aLeftoverTooSmallForItsRecipeStopsNoOther(GameTestHelper helper) {
        ForeignInventories.DeepSlots chest = drawer(new ItemStack(ModItems.IRON_DUST.get()), new ItemStack(ModItems.CALCITE_BLEND.get()),
                new ItemStack(item("tungsten_dust")), new ItemStack(item("coal_dust")));
        chest.with(0, new ItemStack(ModItems.IRON_DUST.get()), 1).with(1, new ItemStack(ModItems.CALCITE_BLEND.get()), 32);
        tungstenComes(helper, "beside one iron dust too few for steel, electric_blast_furnace", chest, () -> {
        });
    }

    /**
     * The same furnace beside a machine that shows the steel's two in slots nobody can take from, as a face does that a machine's
     * products come out of: what it does give is taken.
     */
    @GameTest(template = ARENA, timeoutTicks = 600)
    public static void whatAStoreShowsAndDoesNotGiveStopsNoRecipe(GameTestHelper helper) {
        ForeignInventories.DeepSlots machine = drawer(new ItemStack(ModItems.IRON_DUST.get()), new ItemStack(ModItems.CALCITE_BLEND.get()),
                new ItemStack(item("tungsten_dust")), new ItemStack(item("coal_dust")));
        machine.onlyShown = java.util.Set.of(0, 1);
        tungstenComes(helper, "beside a store that shows the steel's dusts and keeps them, electric_blast_furnace", machine, () -> {
        });
    }

    /**
     * A plain hatch of four slots, three of them full of tungsten dust, beside iron dust, calcite blend and coal dust. The steel has
     * more of its kinds in the chest and needs two slots, and there is one: the coal dust the tungsten waits for has to come.
     */
    @GameTest(template = ARENA, timeoutTicks = 600)
    public static void aRecipeTheHatchHasNoRoomForStopsNotTheOneItWaitsFor(GameTestHelper helper) {
        ForeignInventories.DeepSlots chest = drawer(new ItemStack(ModItems.IRON_DUST.get()), new ItemStack(ModItems.CALCITE_BLEND.get()),
                new ItemStack(item("coal_dust")));
        BlockPos inlet = MultiblockRigs.furnaceInlet(CORNER, ElectricBlastFurnaceBlockEntity.MIN_STOP);
        tungstenComes(helper, "with one slot free and tungsten dust in the others, electric_blast_furnace", chest, () -> {
            helper.setBlock(inlet, Blocks.AIR);
            helper.setBlock(inlet, ModBlocks.ITEM_INPUT_HATCH.get());
            IItemHandler held = EnergyBalanceTests.at(helper, inlet, HatchBlockEntity.class).items();
            helper.assertValueEqual(held.getSlots(), 4, "the rig: slots of the plain hatch");
            for (int slot = 0; slot < 3; slot++) {
                held.insertItem(slot, new ItemStack(item("tungsten_dust"), 64), false);
            }
        });
    }

    /**
     * A store of another mod may be a list, whose things move up a place when one before them is gone: a hatch goes on pulling
     * what it came for and takes nothing that has moved into its place.
     */
    @GameTest(template = "empty")
    public static void aHatchTakesNothingThatMovedUpInAList(GameTestHelper helper) {
        BlockPos at = new BlockPos(1, 1, 1);
        List<List<SizedIngredient>> recipe = List.of(List.of(SizedIngredient.of(ModItems.IRON_DUST.get(), 2), SizedIngredient.of(item("coal_dust"), 1)));
        Map<String, HatchIntake> intakes = Map.of(
                "a recipe", HatchIntake.recipes(recipe),
                "a recipe and fuel", HatchIntake.recipesAndFuel(recipe, stack -> stack.is(Items.COAL)),
                "fuel alone", HatchIntake.anyOf(stack -> stack.is(Items.COAL)));
        Map<String, String> gets = Map.of("a recipe", "coal_dust 6, iron_dust 12", "a recipe and fuel", "coal 12, coal_dust 6, iron_dust 12", "fuel alone", "coal 12");
        for (boolean free : new boolean[] {true, false}) {
            for (Map.Entry<String, HatchIntake> intake : intakes.entrySet()) {
                helper.setBlock(at, Blocks.AIR);
                helper.setBlock(at, ModBlocks.ITEM_INPUT_HATCH.get());
                MachineItemHandler hatch = EnergyBalanceTests.at(helper, at, HatchBlockEntity.class).items();
                OwnBlockTests.Listed store = OwnBlockTests.Listed.of(free, new ItemStack(Items.COAL, 5), new ItemStack(ModItems.IRON_DUST.get(), 3),
                        new ItemStack(Items.DIRT, 64), new ItemStack(ModItems.IRON_DUST.get(), 9), new ItemStack(item("coal_dust"), 4),
                        new ItemStack(Items.GRAVEL, 10), new ItemStack(item("coal_dust"), 2), new ItemStack(Items.COAL, 7));
                String what = intake.getKey() + " beside a list " + (free ? "with" : "without") + " a free place";
                // What a pass leaves because it moved up a place comes with the next: at least one of the eight stacks in each.
                for (int pass = 0; pass < 8; pass++) {
                    intake.getValue().pull(hatch, store, left -> helper.fail(what + ": " + left + " on the floor"));
                }
                Map<String, Integer> held = new TreeMap<>();
                for (int slot = 0; slot < hatch.getSlots(); slot++) {
                    ItemStack stack = hatch.getStackInSlot(slot);
                    if (!stack.isEmpty()) {
                        held.merge(BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath(), stack.getCount(), Integer::sum);
                    }
                }
                helper.assertValueEqual(held.entrySet().stream().map(one -> one.getKey() + " " + one.getValue()).collect(Collectors.joining(", ")),
                        gets.get(intake.getKey()), "in the hatch for " + what);
            }
        }
        helper.succeed();
    }

    /**
     * An ingredient that lies in the store in several kinds, one each of them before the stacks: the hatch opens its slots for
     * the kinds its plan is made of and no others, and has one left for the other ingredient. One of each kind took them all,
     * and with no stick the machine never got a plank out again. Mutation: {@code run} over the offers as they lie.
     */
    @GameTest(template = "empty")
    public static void theKindsOfOneIngredientLeaveTheOtherItsSlot(GameTestHelper helper) {
        BlockPos at = new BlockPos(1, 1, 1);
        HatchIntake intake = HatchIntake.recipes(List.of(List.of(SizedIngredient.of(ItemTags.PLANKS, 2), SizedIngredient.of(Items.STICK, 1))));
        ItemStack[] lies = {new ItemStack(Items.OAK_PLANKS), new ItemStack(Items.BIRCH_PLANKS), new ItemStack(Items.SPRUCE_PLANKS),
                new ItemStack(Items.JUNGLE_PLANKS), new ItemStack(Items.OAK_PLANKS, 64), new ItemStack(Items.OAK_PLANKS, 64), new ItemStack(Items.STICK, 64)};
        ItemStackHandler chest = new ItemStackHandler(lies.length);
        for (int slot = 0; slot < lies.length; slot++) {
            chest.setStackInSlot(slot, lies[slot].copy());
        }
        for (IItemHandler store : List.of(chest, OwnBlockTests.Listed.of(true, lies))) {
            helper.setBlock(at, Blocks.AIR);
            helper.setBlock(at, ModBlocks.ITEM_INPUT_HATCH.get());
            MachineItemHandler hatch = EnergyBalanceTests.at(helper, at, HatchBlockEntity.class).items();
            String what = store == chest ? "a chest" : "a list";
            for (int pass = 0; pass < 8; pass++) {
                intake.pull(hatch, store, left -> helper.fail(what + ": " + left + " on the floor"));
                if (pass == 0) {
                    // The first of the kind is one, out of a stack the list empties itself: it is known by a copy, and the next stack comes too.
                    helper.assertValueEqual(hatch.getStackInSlot(0).getCount(), 64, "oak planks in the first slot after one pull beside " + what);
                }
            }
            int sticks = 0;
            for (int slot = 0; slot < hatch.getSlots(); slot++) {
                sticks += hatch.getStackInSlot(slot).is(Items.STICK) ? hatch.getStackInSlot(slot).getCount() : 0;
            }
            helper.assertTrue(sticks > 0, "a hatch for two planks and a stick beside " + what + " with four kinds of planks has no stick: " + contents(hatch));
        }
        helper.succeed();
    }

    /** The smallest furnace that makes tungsten: its hatch takes the two dusts of it and, until it has both, nothing else; and it works. */
    private static void tungstenComes(GameTestHelper helper, String name, ForeignInventories.DeepSlots store, Runnable more) {
        int stop = ElectricBlastFurnaceBlockEntity.MIN_STOP;
        EnergyBalanceTests.Rig rig = EnergyBalanceTests.electricBlastFurnace(helper, CORNER, stop, ModBlocks.CONSTANTAN_HEATING_COIL.get());
        BlockPos inlet = MultiblockRigs.furnaceInlet(CORNER, stop);
        BlockPos outlet = MultiblockRigs.furnaceOutlet(CORNER, stop);
        boolean[] gathered = {false};
        pulls(helper, name, rig.machine(), () -> {
                    rig.place().run();
                    more.run();
                },
                inlet, inlet.west(), store, List.of(new Door(outlet, outlet.east(), sink())),
                held -> {
                    // What it takes next is another pick, and the lot it has now is what this one is about.
                    gathered[0] |= rig.machine().get().isWorking();
                    return gathered[0] ? null : only(held, name, item("tungsten_dust"), item("coal_dust"));
                },
                100);
    }

    /**
     * The smallest ring reaches the beam lead asks for, and not the one echo shards are made at: beside shards, amethyst and lead its
     * hatch takes the lead, the one thing it can work on now. It filled with the other two, which nobody but a player got out again.
     */
    @GameTest(template = FIELD, timeoutTicks = 600)
    public static void aSmallRingPullsNothingForALargerOne(GameTestHelper helper) {
        ChemicalRecipe.Kind kind = ChemicalRecipe.Kind.COLLIDING;
        int stop = ChemicalPlantBlockEntity.MIN_STOP;
        EnergyBalanceTests.Rig rig = EnergyBalanceTests.chemicalPlant(helper, CORNER, kind, stop);
        MultiblockRigs.PlantHatches hatches = MultiblockRigs.PlantHatches.of(CORNER, kind, stop);
        ForeignInventories.DeepSlots drawer = drawer(new ItemStack(Items.ECHO_SHARD), new ItemStack(Items.AMETHYST_SHARD),
                new ItemStack(item("lead_ingot")));
        pulls(helper, "the smallest particle_collider", rig.machine(), rig.place(),
                hatches.itemIn(), hatches.itemIn().north(), drawer,
                List.of(new Door(hatches.itemOut(), hatches.itemOut().north(), sink())),
                held -> only(held, "the smallest particle_collider", item("lead_ingot")),
                300);
    }

    /**
     * Beside a drawer of Exotic Matter and dirt the hatch of a Containment Cell pulls the dirt alone: a hole eats anything but its own matter,
     * and what nobody eats would stop the hatch for good.
     */
    @GameTest(template = PLATFORM, timeoutTicks = 300, batch = "cell_pulls")
    public static void containmentCellPullsOnlyWhatItUses(GameTestHelper helper) {
        HoleRigs.Place place = HoleRigs.Place.at(helper, -81_000, -81_600);
        ServerLevel level = helper.getLevel();
        ServerPlayer player = LogicPadTests.testPlayer(helper, "ag-cell-puller");
        BlockPos at = place.middle().offset(1, -2, -2);
        ForeignInventories.DeepSlots drawer = drawer(new ItemStack(ModItems.EXOTIC_MATTER.get()), new ItemStack(Items.DIRT));
        double[] size = new double[1];
        helper.startSequence()
                .thenExecute(() -> HoleRigs.close(helper, place, 30, Direction.NORTH))
                .thenExecuteAfter(HoleRigs.CLOSED, () -> {
                    helper.assertTrue(HoleRigs.letIn(player, at, new ItemStack(ModBlocks.hatch(HatchKind.ITEM, HatchDirection.INPUT, MachineTier.NONE).get())).consumesAction(),
                            "the rig: a hatch goes in");
                    ForeignInventories.install(helper, at.north().subtract(helper.absolutePos(BlockPos.ZERO)), drawer);
                    ((HatchBlockEntity) level.getBlockEntity(at)).setAuto(true);
                    size[0] = HoleRigs.cell(level, place, Direction.NORTH).mass().size();
                })
                .thenExecuteAfter(100, () -> {
                    IItemHandler hatch = ((HatchBlockEntity) level.getBlockEntity(at)).items();
                    for (int slot = 0; slot < hatch.getSlots(); slot++) {
                        helper.assertFalse(hatch.getStackInSlot(slot).is(ModItems.EXOTIC_MATTER.get()), "it pulled Exotic Matter, which no hole eats");
                    }
                    double more = HoleRigs.cell(level, place, Direction.NORTH).mass().size() - size[0];
                    helper.assertTrue(more > 1, "the dirt in the drawer makes the hole larger, but it grew by " + more);
                    place.clear(level);
                })
                .thenSucceed();
    }

    // ------------------------------------------------------------------ the rig

    /**
     * A Depot with two Crates: with a Filter for iron dust in its input hatch it takes the dust and
     * leaves the rest of the drawer, and without one the dirt comes in as well.
     */
    @GameTest(template = ARENA, timeoutTicks = 400)
    public static void depotPullsOnlyWhatItUses(GameTestHelper helper) {
        StoreRigs.Store rig = StoreRigs.depot(helper, CORNER, 5);
        ForeignInventories.DeepSlots drawer = drawer(new ItemStack(Blocks.DIRT), new ItemStack(ModItems.IRON_DUST.get()));
        helper.startSequence()
                .thenExecute(() -> {
                    StoreRigs.crate(helper, rig.inside(0, 0, 0), ItemStack.EMPTY, 0);
                    // Dirt has a Crate from the start: the dust would fill every empty one before the Filter goes.
                    StoreRigs.crate(helper, rig.inside(1, 0, 0), new ItemStack(Items.DIRT), 1);
                    ForeignInventories.install(helper, rig.crown().above(), drawer);
                    rig.lay(HatchKind.ITEM);
                })
                .thenExecuteAfter(10, () -> {
                    rig.depot();
                    HatchBlockEntity hatch = rig.hatch(rig.crown());
                    hatch.filter().setStackInSlot(0, StoreRigs.only(new ItemStack(ModItems.IRON_DUST.get())));
                    hatch.setAuto(true);
                })
                .thenExecuteAfter(60, () -> {
                    helper.assertTrue(held(rig, Items.DIRT) == 1 && held(rig, ModItems.IRON_DUST.get()) > 0,
                            "a Depot whose hatch has a Filter for iron dust takes the dust alone, but it holds "
                                    + held(rig, Items.DIRT) + " dirt and " + held(rig, ModItems.IRON_DUST.get()) + " dust");
                    rig.hatch(rig.crown()).filter().setStackInSlot(0, ItemStack.EMPTY);
                })
                .thenExecuteAfter(60, () -> helper.assertTrue(held(rig, Items.DIRT) > 1,
                        "without the Filter the dirt comes in too, but the Depot holds " + held(rig, Items.DIRT)))
                .thenSucceed();
    }

    /** How many of an item that is a kind of its own, or the smallest form of one, a Depot holds. */
    private static long held(StoreRigs.Store depot, Item item) {
        return depot.depot().stock().holdings().stream()
                .filter(holding -> holding.family().formOf(new ItemStack(item)) >= 0).mapToLong(holding -> holding.count()).sum();
    }

    private record Door(BlockPos hatch, BlockPos past, Object store) {
    }

    /**
     * The controller built, the drawer past {@code hatch} and every other door's store past it,
     * every door pulling or pushing by itself; for {@code window} ticks {@code wrong} reads what
     * the hatch holds (a sentence when it is wrong), and the controller has to have worked.
     */
    private static void pulls(GameTestHelper helper, String name, Supplier<? extends MachineBlockEntity> machine,
                              Runnable build, BlockPos hatch, BlockPos past, ForeignInventories.DeepSlots drawer,
                              List<Door> others, Function<IItemHandler, String> wrong, int window) {
        String[] first = {null};
        boolean[] worked = {false};
        long stocked = drawer.total();
        helper.startSequence()
                .thenExecute(() -> {
                    ForeignInventories.install(helper, past, drawer);
                    for (Door door : others) {
                        ForeignInventories.install(helper, door.past(), door.store());
                    }
                    build.run();
                })
                .thenExecuteAfter(10, () -> {
                    helper.assertTrue(((MultiblockControllerBlockEntity) machine.get()).structure() != null,
                            "the rig: " + name + " did not form");
                    EnergyBalanceTests.at(helper, hatch, HatchBlockEntity.class).setAuto(true);
                    for (Door door : others) {
                        EnergyBalanceTests.at(helper, door.hatch(), HatchBlockEntity.class).setAuto(true);
                    }
                })
                .thenExecuteFor(window, () -> {
                    MachineBlockEntity controller = machine.get();
                    controller.energyStorage().setEnergy(controller.energyStorage().capacity() / 2);
                    worked[0] |= controller.isWorking();
                    if (first[0] == null) {
                        first[0] = wrong.apply(EnergyBalanceTests.at(helper, hatch, HatchBlockEntity.class).items());
                    }
                })
                .thenExecute(() -> {
                    if (first[0] != null) {
                        throw new GameTestAssertException(first[0]);
                    }
                    helper.assertTrue(drawer.total() < stocked, name + "'s hatch took nothing out of the drawer by itself");
                    helper.assertTrue(worked[0], name + " never worked off what its hatch pulled: "
                            + contents(EnergyBalanceTests.at(helper, hatch, HatchBlockEntity.class).items()));
                })
                .thenSucceed();
    }

    private static void crudeBox(GameTestHelper helper, BlockPos inlet, BlockPos outlet) {
        MultiblockRigs.buildBox(helper, CORNER, ModBlocks.CRUDE_BLAST_FURNACE.get(),
                ModBlocks.REFRACTORY_BRICKS.get(), 3, 4, 3, pos -> true);
        helper.setBlock(inlet, ModBlocks.ITEM_INPUT_HATCH.get());
        helper.setBlock(outlet, ModBlocks.ITEM_OUTPUT_HATCH.get());
    }

    /** A drawer of as many slots as kinds, deep, a stack a call, that takes nothing back. */
    private static ForeignInventories.DeepSlots drawer(ItemStack... kinds) {
        ForeignInventories.DeepSlots store = new ForeignInventories.DeepSlots(kinds.length, Long.MAX_VALUE / 4, true);
        for (int slot = 0; slot < kinds.length; slot++) {
            store.with(slot, kinds[slot], DEEP);
        }
        store.givesOnly = true;
        return store;
    }

    private static ForeignInventories.DeepSlots sink() {
        return new ForeignInventories.DeepSlots(27, Long.MAX_VALUE / 4, false);
    }

    private static ForeignInventories.Tanks drain() {
        return new ForeignInventories.Tanks(TANK, FluidStack.EMPTY, FluidStack.EMPTY, FluidStack.EMPTY);
    }

    private static Item item(String path) {
        return BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID, path));
    }

    /** A sentence when the hatch holds anything but {@code allowed}, else null. */
    private static String only(IItemHandler held, String name, Item... allowed) {
        for (int slot = 0; slot < held.getSlots(); slot++) {
            ItemStack stack = held.getStackInSlot(slot);
            if (!stack.isEmpty() && !List.of(allowed).contains(stack.getItem())) {
                return String.format(Locale.ROOT, "%s's hatch pulled %s, which no recipe of it takes now: %s (HatchIntake)",
                        name, BuiltInRegistries.ITEM.getKey(stack.getItem()), contents(held));
            }
        }
        return null;
    }

    /** A sentence when the hatch holds anything but the two, or not {@code a : b} of them, else null. */
    private static String ratio(IItemHandler held, Item first, int a, Item second, int b, String name) {
        String wrong = only(held, name, first, second, Items.COAL);
        if (wrong != null) {
            return wrong;
        }
        int one = count(held, first);
        int two = count(held, second);
        return one * b == two * a ? null : String.format(Locale.ROOT,
                "%s's hatch held %d %s and %d %s: its own pull broke the recipe's %d to %d (HatchIntake): %s",
                name, one, BuiltInRegistries.ITEM.getKey(first), two, BuiltInRegistries.ITEM.getKey(second), a, b,
                contents(held));
    }

    private static int count(IItemHandler held, Item item) {
        int count = 0;
        for (int slot = 0; slot < held.getSlots(); slot++) {
            ItemStack stack = held.getStackInSlot(slot);
            if (stack.is(item)) {
                count += stack.getCount();
            }
        }
        return count;
    }

    private static int empty(IItemHandler held) {
        int empty = 0;
        for (int slot = 0; slot < held.getSlots(); slot++) {
            empty += held.getStackInSlot(slot).isEmpty() ? 1 : 0;
        }
        return empty;
    }

    private static String contents(IItemHandler held) {
        List<String> slots = new ArrayList<>();
        for (int slot = 0; slot < held.getSlots(); slot++) {
            ItemStack stack = held.getStackInSlot(slot);
            slots.add(stack.isEmpty() ? "-" : stack.getCount() + " " + BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath());
        }
        return "[" + String.join(", ", slots) + "]";
    }
}
