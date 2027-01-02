package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.logistics.FilterContents;
import dev.symo.actualgenerators.machine.Halt;
import dev.symo.actualgenerators.machine.IoMode;
import dev.symo.actualgenerators.machine.RelativeSide;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.menu.BlockShifterMenu;
import dev.symo.actualgenerators.menu.MachineMenu;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModDataComponents;
import dev.symo.actualgenerators.registry.ModFluids;
import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.world.AreaMachineBlockEntity;
import dev.symo.actualgenerators.world.ArcPylonBlockEntity;
import dev.symo.actualgenerators.world.BlockShifterBlockEntity;
import dev.symo.actualgenerators.world.MachineTank;
import dev.symo.actualgenerators.world.PumpBlockEntity;
import dev.symo.actualgenerators.world.WorkArea;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestSequence;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.EnchantedBookItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/** The two tanks of the Block Shifter: the experience of what it breaks, and with its Fluids switch on the sources of its area. */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class ShifterTankTests {
    private static final String ARENA = "arena";
    private static final BlockPos FLOOR = new BlockPos(4, 1, 4);
    private static final BlockPos MACHINE = FLOOR.above();
    /** Two over the floor, so the pool lies on it and the machine hangs above. */
    private static final BlockPos RAISED = MACHINE.above(2);
    private static final BlockPos SPOT = MACHINE.above(2);
    private static final List<BlockPos> ROW = List.of(MACHINE.west(), MACHINE, MACHINE.east());
    private static final WorkArea THREE_BELOW = new WorkArea(3, 1, 1, 0, -2, 0);
    private static final WorkArea ONE_BELOW = new WorkArea(1, 1, 1, 0, -2, 0);
    private static final WorkArea ONE_ABOVE = new WorkArea(1, 1, 1, 0, 2, 0);
    private static final WorkArea NORTH = new WorkArea(1, 1, 1, 0, 0, -1);
    /** Long enough for a block of a kind it knows, and the look before it. */
    private static final int ONE_BLOCK = 20;
    /** The same for three sources one after the other, and the edges of a pool after them. */
    private static final int THREE_SOURCES = 110;
    private static final List<String> MODES = List.of("break", "place", "swap");

    private ShifterTankTests() {
    }

    private static BlockShifterBlockEntity shifter(GameTestHelper helper, BlockPos at) {
        return EnergyBalanceTests.at(helper, at, BlockShifterBlockEntity.class);
    }

    /** One that knows the blocks these tests lay, with planks to lay where it lays any. */
    private static BlockShifterBlockEntity stand(GameTestHelper helper, BlockPos at, String mode, WorkArea area, boolean fluids) {
        BlockShifterBlockEntity shifter = WorldMachineRigs.stand(helper, at, ModBlocks.BLOCK_SHIFTER.get(), BlockShifterBlockEntity.class);
        set(shifter, mode, area, fluids);
        return shifter;
    }

    private static void set(BlockShifterBlockEntity shifter, String mode, WorkArea area, boolean fluids) {
        List<String> lines = new ArrayList<>(List.of("mode=" + mode));
        for (Block kind : List.of(Blocks.STONE, Blocks.DIRT, Blocks.OAK_PLANKS, Blocks.STONE_SLAB, Blocks.KELP, Blocks.KELP_PLANT)) {
            lines.add("kind=" + BuiltInRegistries.BLOCK.getKey(kind));
        }
        shifter.applyLearned(lines);
        shifter.setArea(area);
        if (!mode.equals("break")) {
            shifter.inputHandler().insertItem(0, new ItemStack(Items.OAK_PLANKS, 8), false);
        }
        shifter.setTakesFluids(fluids);
    }

    private static int planks(BlockShifterBlockEntity shifter) {
        return WorldMachineRigs.count(shifter.inputHandler(), Items.OAK_PLANKS);
    }

    private static boolean holds(MachineTank tank, Fluid fluid, int amount) {
        return tank.getFluidAmount() == amount && (amount == 0 || tank.getFluid().is(fluid));
    }

    private static void sweep(GameTestHelper helper) {
        GearRigs.sweep(helper);
        Plot.all(helper, ExperienceOrb.class).forEach(ExperienceOrb::discard);
    }

    /** Nothing but the floor in the whole plot, and no neighbour told. */
    private static void clear(GameTestHelper helper) {
        for (BlockPos pos : BlockPos.betweenClosed(new BlockPos(0, 2, 0), new BlockPos(8, 8, 8))) {
            if (!helper.getBlockState(pos).isAir()) {
                helper.getLevel().setBlock(helper.absolutePos(pos), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            }
        }
        sweep(helper);
    }

    private static FluidStack experience(int amount) {
        return new FluidStack(ModFluids.LIQUID_EXPERIENCE.source().get(), amount);
    }

    // ------------------------------------------------------------------ experience

    /** What a block gives a player with a pickaxe, at least and at most; null where it gives none, or the machine leaves it standing. */
    private static int @Nullable [] gives(GameTestHelper helper, BlockState state) {
        if (!BlockShifterBlockEntity.mayBreak(state)) {
            return null;
        }
        int least = Integer.MAX_VALUE;
        int most = 0;
        for (int roll = 0; roll < 400; roll++) {
            int gave = state.getExpDrop(helper.getLevel(), helper.absolutePos(SPOT), null, null, new ItemStack(Items.NETHERITE_PICKAXE));
            least = Math.min(least, gave);
            most = Math.max(most, gave);
            if (roll == 20 && most == 0) {
                return null;
            }
        }
        return new int[]{least, most};
    }

    /**
     * Every block that gives a player experience gives the machine as much, by itself and with a tool in it; with Silk Touch on a book or on the tool it
     * gives none, and its tank stays empty. Nothing of it lies on the ground. Mutations: {@code earned} is not called without a tool; not with one;
     * {@code onBlockDrops} leaves the points to the orbs and {@code onJoin} throws those away; the enchantments of the book are not asked.
     */
    @GameTest(template = ARENA, timeoutTicks = 30_000)
    public static void everyBlockGivesItTheExperienceItGivesAPlayer(GameTestHelper helper) {
        ItemStack silkPick = new ItemStack(Items.NETHERITE_PICKAXE);
        silkPick.enchant(GearRigs.enchantment(helper, Enchantments.SILK_TOUCH), 1);
        ItemStack silkBook = EnchantedBookItem.createForEnchantment(new EnchantmentInstance(GearRigs.enchantment(helper, Enchantments.SILK_TOUCH), 1));
        record Way(String name, ItemStack tool, ItemStack book, boolean silent) {
        }
        List<Way> ways = List.of(new Way("by itself", ItemStack.EMPTY, ItemStack.EMPTY, false),
                new Way("with a pickaxe", new ItemStack(Items.NETHERITE_PICKAXE), ItemStack.EMPTY, false),
                new Way("with a book of Silk Touch", ItemStack.EMPTY, silkBook, true),
                new Way("with a pickaxe of Silk Touch", silkPick, ItemStack.EMPTY, true));
        List<String> wrong = new ArrayList<>();
        int kinds = 0;
        GameTestSequence steps = helper.startSequence();
        for (Block block : BuiltInRegistries.BLOCK) {
            BlockState state = block.defaultBlockState();
            int[] player = gives(helper, state);
            if (player == null) {
                continue;
            }
            kinds++;
            for (Way way : ways) {
                steps.thenExecute(() -> {
                    clear(helper);
                    helper.getLevel().setBlock(helper.absolutePos(SPOT), state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                    BlockShifterBlockEntity shifter = stand(helper, MACHINE, "break", ONE_ABOVE, false);
                    shifter.applyLearned(List.of("kind=" + BuiltInRegistries.BLOCK.getKey(block)));
                    ((IItemHandlerModifiable) shifter.toolHandler()).setStackInSlot(0, way.tool.copy());
                    ((IItemHandlerModifiable) shifter.bookHandler()).setStackInSlot(0, way.book.copy());
                }).thenIdle(ONE_BLOCK).thenExecute(() -> {
                    String what = BuiltInRegistries.BLOCK.getKey(block) + " " + way.name + " ";
                    MachineTank tank = shifter(helper, MACHINE).experienceTank();
                    int got = tank.getFluidAmount() / ArcPylonBlockEntity.experienceUnit();
                    if (helper.getBlockState(SPOT).is(block)) {
                        wrong.add(what + "still stands");
                    } else if (way.silent ? got != 0 : got < player[0] || got > player[1]) {
                        wrong.add(what + "gives " + got + " points, and a player " + (way.silent ? "none" : player[0] + " to " + player[1]));
                    }
                    if (Plot.points(helper) != 0) {
                        wrong.add(what + "leaves " + Plot.points(helper) + " points on the ground");
                    }
                });
            }
        }
        int all = kinds;
        steps.thenExecute(() -> {
            clear(helper);
            ActualGenerators.LOGGER.info("[shifter] {} kinds of block give experience", all);
            helper.assertTrue(all >= 12, "the rig: " + all + " kinds of block give experience");
            helper.assertTrue(wrong.isEmpty(), wrong.size() + " wrong: " + String.join("; ", wrong));
        }).thenSucceed();
    }

    /**
     * With the tank full the blocks go on and the experience falls where they were, as an Arc Pylon's does; with room for a part of it that part goes
     * in, and no point is lost or there twice. Mutations: the orbs are not made; {@code store} takes what it has no room for; a full tank stops the machine.
     */
    @GameTest(template = ARENA, timeoutTicks = 600)
    public static void whatItsTankHasNoRoomForFallsWhereTheBlockWas(GameTestHelper helper) {
        GameTestSequence steps = helper.startSequence();
        int unit = ArcPylonBlockEntity.experienceUnit();
        for (ItemStack tool : List.of(ItemStack.EMPTY, new ItemStack(Items.NETHERITE_PICKAXE))) {
            for (int room : List.of(0, 1, 5)) {
                // Sculk gives a player one point each time.
                steps.thenExecute(() -> {
                    clear(helper);
                    ROW.forEach(pos -> helper.setBlock(pos.above(2), Blocks.SCULK));
                    BlockShifterBlockEntity shifter = WorldMachineRigs.stand(helper, MACHINE, ModBlocks.BLOCK_SHIFTER.get(), BlockShifterBlockEntity.class);
                    shifter.applyLearned(List.of("mode=break", "kind=minecraft:sculk"));
                    shifter.setArea(new WorkArea(3, 1, 1, 0, 2, 0));
                    ((IItemHandlerModifiable) shifter.toolHandler()).setStackInSlot(0, tool.copy());
                    shifter.experienceTank().setFluid(experience(shifter.experienceTank().getCapacity() - room * unit));
                }).thenIdle(3 * ONE_BLOCK).thenExecute(() -> {
                    String when = "with room for " + room + " of three points" + (tool.isEmpty() ? "" : " and a pickaxe");
                    helper.assertTrue(ROW.stream().allMatch(pos -> helper.getBlockState(pos.above(2)).isAir()), when + " a block still stands");
                    MachineTank tank = shifter(helper, MACHINE).experienceTank();
                    helper.assertValueEqual(tank.getFluidAmount(), tank.getCapacity() - Math.max(0, room - 3) * unit, when + ", the mB in the tank");
                    helper.assertValueEqual(Plot.points(helper), Math.max(0, 3 - room), when + ", the points on the ground");
                });
            }
            // One block that gives three to seven at once, and room for one of them.
            steps.thenExecute(() -> {
                clear(helper);
                helper.setBlock(MACHINE.above(2), Blocks.DIAMOND_ORE);
                BlockShifterBlockEntity shifter = WorldMachineRigs.stand(helper, MACHINE, ModBlocks.BLOCK_SHIFTER.get(), BlockShifterBlockEntity.class);
                shifter.applyLearned(List.of("mode=break", "kind=minecraft:diamond_ore"));
                shifter.setArea(new WorkArea(1, 1, 1, 0, 2, 0));
                ((IItemHandlerModifiable) shifter.toolHandler()).setStackInSlot(0, tool.copy());
                shifter.experienceTank().setFluid(experience(shifter.experienceTank().getCapacity() - unit));
            }).thenIdle(3 * ONE_BLOCK).thenExecute(() -> {
                String when = "with room for one point out of an ore" + (tool.isEmpty() ? "" : " and a pickaxe");
                helper.assertTrue(shifter(helper, MACHINE).experienceTank().room() == 0, when + " the tank has room for " + shifter(helper, MACHINE).experienceTank().room());
                helper.assertTrue(Plot.points(helper) >= 2 && Plot.points(helper) <= 6, when + " there are " + Plot.points(helper) + " points on the ground");
            });
        }
        steps.thenSucceed();
    }

    /** A click on its second tank with an empty hand is a drink, as on the Arc Pylon's, and none of it twice. Mutation: {@code drink} leaves the tank as it was. */
    @GameTest(template = ARENA)
    public static void aClickOnThatTankGivesTheExperience(GameTestHelper helper) {
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        BlockShifterBlockEntity shifter = stand(helper, MACHINE, "break", ONE_ABOVE, true);
        int unit = ArcPylonBlockEntity.experienceUnit();
        shifter.experienceTank().setFluid(experience(50 * unit + unit / 2));
        shifter.tank().fill(new FluidStack(Fluids.LAVA, 1_000), IFluidHandler.FluidAction.EXECUTE);
        BlockShifterMenu window = new BlockShifterMenu(1, player.getInventory(), shifter);
        helper.assertTrue(window.clickMenuButton(player, BlockShifterMenu.BUTTON_EXPERIENCE), "the tank takes the click");
        helper.assertValueEqual(player.totalExperience, 50, "the points the player got");
        helper.assertValueEqual(shifter.experienceTank().getFluidAmount(), unit / 2, "the mB left, less than a point");
        window.clickMenuButton(player, BlockShifterMenu.BUTTON_EXPERIENCE);
        window.clickMenuButton(player, MachineMenu.BUTTON_TANK);
        helper.assertValueEqual(player.totalExperience, 50, "the points after another click, and one on the other tank");
        helper.assertTrue(holds(shifter.tank(), Fluids.LAVA, 1_000), "the other tank holds " + shifter.tank().getFluid());
        for (int button : List.of(MachineMenu.BUTTON_TANK, BlockShifterMenu.BUTTON_EXPERIENCE)) {
            shifter.experienceTank().setFluid(experience(1_500));
            window.setCarried(new ItemStack(Items.BUCKET));
            window.clickMenuButton(player, button);
            helper.assertTrue(!window.getCarried().isEmpty() && !window.getCarried().is(Items.BUCKET), "a bucket on tank " + button + " is " + window.getCarried());
        }
        helper.assertTrue(shifter.tank().isEmpty() && shifter.experienceTank().getFluidAmount() == 500 && player.totalExperience == 50,
                "two buckets leave " + shifter.tank().getFluid() + " and " + shifter.experienceTank().getFluid());
        helper.succeed();
    }

    // ------------------------------------------------------------------ fluids

    /** Off at first, and then a source is to it what it always was: broken by nobody, and a place for a block. Mutation: the switch is on at first. */
    @GameTest(template = ARENA, timeoutTicks = 600)
    public static void withTheSwitchOffASourceIsWhatItWas(GameTestHelper helper) {
        GameTestSequence steps = helper.startSequence();
        for (String mode : MODES) {
            steps.thenExecute(() -> {
                clear(helper);
                WorldMachineRigs.pool(helper, RAISED, ROW, Blocks.WATER);
                BlockShifterBlockEntity fresh = WorldMachineRigs.stand(helper, RAISED, ModBlocks.BLOCK_SHIFTER.get(), BlockShifterBlockEntity.class);
                helper.assertFalse(fresh.takesFluids(), "a new one takes fluids");
                set(fresh, mode, THREE_BELOW, fresh.takesFluids());
            }).thenIdle(THREE_SOURCES).thenExecute(() -> {
                BlockShifterBlockEntity shifter = shifter(helper, RAISED);
                helper.assertTrue(shifter.tank().isEmpty(), mode + " holds " + shifter.tank().getFluid());
                Block there = mode.equals("place") ? Blocks.OAK_PLANKS : Blocks.WATER;
                ROW.forEach(pos -> helper.assertTrue(helper.getBlockState(pos).is(there), mode + " leaves " + helper.getBlockState(pos) + " at " + pos));
                WorldMachineRigs.assertHalt(helper, shifter, mode.equals("place") ? Halt.NO_FREE_SPOT : Halt.NOTHING_TO_BREAK, "in mode " + mode);
            });
        }
        steps.thenSucceed();
    }

    /**
     * On, every source goes into the tank in each of the three modes, and where it places or swaps its block stands in the place of it. What ran out
     * of the pool beforehand runs dry. Mutations: {@code wanted} does not ask for sources; the bucket is not collected; the block is not laid after
     * it; {@code sourceWent} is not called.
     */
    @GameTest(template = ARENA, timeoutTicks = 2_000)
    public static void inEveryModeItTakesTheSourcesOfItsArea(GameTestHelper helper) {
        BlockPos gap = MACHINE.east(2);
        GameTestSequence steps = helper.startSequence();
        for (Block fluid : List.of(Blocks.WATER, Blocks.LAVA)) {
            Fluid what = fluid == Blocks.WATER ? Fluids.WATER : Fluids.LAVA;
            for (String mode : MODES) {
                steps.thenExecute(() -> {
                    clear(helper);
                    WorldMachineRigs.pool(helper, RAISED, ROW, fluid);
                    helper.setBlock(gap, Blocks.AIR);
                    for (BlockPos beside : List.of(gap.east(), gap.north(), gap.south())) {
                        helper.setBlock(beside, Blocks.STONE);
                    }
                    BlockShifterBlockEntity shifter = stand(helper, RAISED, mode, THREE_BELOW, true);
                    shifter.energyStorage().setEnergy(0);
                }).thenIdle(fluid == Blocks.WATER ? 15 : 45).thenExecute(() -> {
                    helper.assertTrue(!helper.getBlockState(gap).getFluidState().isEmpty(), "the rig: nothing runs into the gap");
                    WorldMachineRigs.power(shifter(helper, RAISED));
                }).thenIdle(THREE_SOURCES + (fluid == Blocks.WATER ? 0 : 60)).thenExecute(() -> {
                    BlockShifterBlockEntity shifter = shifter(helper, RAISED);
                    String when = mode + " over " + what.getFluidType();
                    helper.assertTrue(holds(shifter.tank(), what, 3_000), when + " holds " + shifter.tank().getFluid());
                    Block there = mode.equals("break") ? Blocks.AIR : Blocks.OAK_PLANKS;
                    ROW.forEach(pos -> helper.assertTrue(helper.getBlockState(pos).is(there), when + " leaves " + helper.getBlockState(pos) + " at " + pos));
                    helper.assertValueEqual(planks(shifter), mode.equals("break") ? 0 : 5, "the planks left, " + when);
                    helper.assertValueEqual(WorldMachineRigs.count(shifter.outputHandler()), 0, "the items out of a pool, " + when);
                    helper.assertTrue(helper.getBlockState(gap).isAir(), "what ran out of the pool is still there after " + when + ": " + helper.getBlockState(gap));
                    WorldMachineRigs.assertHalt(helper, shifter, mode.equals("place") ? Halt.NO_FREE_SPOT : Halt.NOTHING_TO_BREAK, "once the pool is gone, " + when);
                });
            }
        }
        steps.thenSucceed();
    }

    /** Sources as a Pump's Drain takes them, endless or not: each costs what it costs the Pump and takes as long. Mutation: {@code sourceCountsAs} is one. */
    @GameTest(template = ARENA, timeoutTicks = 800)
    public static void aSourceCostsWhatItCostsThePump(GameTestHelper helper) {
        List<BlockPos> four = List.of(MACHINE, MACHINE.east(), MACHINE.south(), MACHINE.south().east());
        long[] spent = new long[2];
        int[] took = new int[2];
        GameTestSequence steps = helper.startSequence();
        for (int which = 0; which < 2; which++) {
            int one = which;
            int[] tick = new int[1];
            steps.thenExecute(() -> {
                clear(helper);
                WorldMachineRigs.pool(helper, RAISED, four, Blocks.WATER);
                AreaMachineBlockEntity machine;
                if (one == 0) {
                    machine = WorldMachineRigs.stand(helper, RAISED, ModBlocks.PUMP.get(), PumpBlockEntity.class);
                    WorldMachineRigs.setMode(machine, "drain");
                } else {
                    machine = stand(helper, RAISED, "break", THREE_BELOW, true);
                }
                // The stone round the pool is outside of it.
                machine.setArea(new WorkArea(2, 1, 2, 0, -2, 0));
                var box = machine.area().around(RAISED);
                helper.assertTrue(four.stream().allMatch(box::isInside), "the rig: the area is " + box);
                spent[one] = machine.energyStorage().stored();
            }).thenExecuteFor(160, () -> {
                AreaMachineBlockEntity machine = EnergyBalanceTests.at(helper, RAISED, AreaMachineBlockEntity.class);
                tick[0]++;
                if (took[one] == 0 && tankOf(machine).getFluidAmount() == 4_000) {
                    took[one] = tick[0];
                    spent[one] -= machine.energyStorage().stored();
                }
            });
        }
        steps.thenExecute(() -> {
            helper.assertTrue(took[0] > 0 && took[1] > 0, "four sources took the Pump " + took[0] + " ticks and the Block Shifter " + took[1]);
            ActualGenerators.LOGGER.info("[shifter] four sources: a Pump {} FE in {} ticks, a Block Shifter {} FE in {} ticks, each as {} blocks",
                    spent[0], took[0], spent[1], took[1], BlockShifterBlockEntity.sourceCountsAs());
            helper.assertTrue(Math.abs(spent[1] - spent[0]) * 100 <= spent[0] * 5, "four sources cost the Pump " + spent[0] + " FE and the Block Shifter " + spent[1]);
            helper.assertTrue(Math.abs(took[1] - took[0]) <= 8, "four sources took the Pump " + took[0] + " ticks and the Block Shifter " + took[1]);
        }).thenSucceed();
    }

    private static MachineTank tankOf(AreaMachineBlockEntity machine) {
        return machine instanceof PumpBlockEntity pump ? pump.tank() : ((BlockShifterBlockEntity) machine).tank();
    }

    /**
     * The claim is asked for every source as the machine's placer, and a no leaves it where it is, with every block in its slot. One that somebody
     * else took while it was asked is not in the tank. And where the claim lets the source go and not the block come, the fluid is in the tank
     * and the block in its slot. Mutations: {@code whyNotTake} is not asked; it is asked after the source went.
     */
    @GameTest(template = ARENA, timeoutTicks = 1_500)
    public static void itTakesNoSourceItsPlacerMayNotTake(GameTestHelper helper) {
        BlockPos source = MACHINE.north();
        GameTestSequence steps = helper.startSequence();
        for (String mode : MODES) {
            for (String claim : List.of("refuses it", "takes it", "refuses the block")) {
                if (mode.equals("break") && claim.equals("refuses the block")) {
                    continue;
                }
                int[] asked = new int[1];
                List<Runnable> over = new ArrayList<>();
                steps.thenExecute(() -> {
                    clear(helper);
                    WorldMachineRigs.pool(helper, MACHINE, List.of(source), Blocks.WATER);
                    ServerPlayer placer = LogicPadTests.testPlayer(helper);
                    set(WorldMachineRigs.placedBy(helper, placer, ModBlocks.BLOCK_SHIFTER.get(), FLOOR, BlockShifterBlockEntity.class), mode, NORTH, true);
                    over.add(WorldMachineRigs.onBreak(helper, placer, source, event -> {
                        asked[0]++;
                        if (claim.equals("refuses it")) {
                            event.setCanceled(true);
                        } else if (claim.equals("takes it")) {
                            helper.getLevel().setBlock(event.getPos(), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                        }
                    }));
                    over.add(WorldMachineRigs.onPlace(helper, placer, source, event -> event.setCanceled(claim.equals("refuses the block"))));
                }).thenIdle(THREE_SOURCES / 2).thenExecute(() -> {
                    over.forEach(Runnable::run);
                    BlockShifterBlockEntity shifter = shifter(helper, MACHINE);
                    String when = mode + " where the claim " + claim;
                    helper.assertValueEqual(asked[0], 1, when + ": how often it was asked");
                    helper.assertTrue(holds(shifter.tank(), Fluids.WATER, claim.equals("refuses the block") ? 1_000 : 0), when + ": it holds " + shifter.tank().getFluid());
                    boolean stands = helper.getBlockState(source).is(Blocks.WATER);
                    helper.assertTrue(stands == claim.equals("refuses it"), when + ": there is " + helper.getBlockState(source));
                    boolean laid = helper.getBlockState(source).is(Blocks.OAK_PLANKS);
                    helper.assertValueEqual(planks(shifter) + (laid ? 1 : 0), mode.equals("break") ? 0 : 8, when + ": the planks there are");
                    if (claim.equals("refuses it")) {
                        WorldMachineRigs.assertHalt(helper, shifter, Halt.CLAIMED, when);
                    }
                });
            }
        }
        steps.thenSucceed();
    }

    /**
     * A tank without room for it, full or with another fluid in it: the source stays, and the blocks go on. With nothing but sources left the machine
     * says that its tank is full, and goes on as soon as there is room. Mutations: {@code sourceAt} does not ask for room; {@code nothingToDo}
     * does not ask whether a source was left; the block is laid over the source all the same.
     */
    @GameTest(template = ARENA, timeoutTicks = 2_500)
    public static void withoutRoomInItsTankTheBlocksGoOn(GameTestHelper helper) {
        GameTestSequence steps = helper.startSequence();
        for (Fluid held : List.of(Fluids.WATER, Fluids.LAVA)) {
            for (String mode : MODES) {
                String when = mode + " with " + held.getFluidType() + " in the tank";
                Block beside = mode.equals("place") ? Blocks.AIR : Blocks.DIRT;
                steps.thenExecute(() -> {
                    clear(helper);
                    // Stone beside the source, or the free spot there would fill with water from it.
                    WorldMachineRigs.pool(helper, RAISED, List.of(ROW.getFirst()), Blocks.WATER);
                    helper.setBlock(ROW.getLast(), beside);
                    BlockShifterBlockEntity shifter = stand(helper, RAISED, mode, THREE_BELOW, true);
                    shifter.tank().setFluid(new FluidStack(held, held == Fluids.WATER ? shifter.tank().getCapacity() : 1_000));
                }).thenIdle(THREE_SOURCES).thenExecute(() -> {
                    BlockShifterBlockEntity shifter = shifter(helper, RAISED);
                    BlockState source = helper.getBlockState(ROW.getFirst());
                    helper.assertTrue(source.is(Blocks.WATER) && source.getFluidState().isSource(), when + ": where the source was is " + source);
                    BlockState other = helper.getBlockState(ROW.getLast());
                    helper.assertTrue(mode.equals("break") ? !other.is(Blocks.DIRT) : other.is(Blocks.OAK_PLANKS), when + ": beside it is " + other);
                    helper.assertValueEqual(shifter.tank().getFluidAmount(), held == Fluids.WATER ? shifter.tank().getCapacity() : 1_000, when + ": the mB in it");
                    WorldMachineRigs.assertHalt(helper, shifter, Halt.NO_ROOM, when);
                    helper.assertTrue(shifter.standsForItsTank(), when + ": it does not say that it is the tank");
                    shifter.tank().drain(Integer.MAX_VALUE, IFluidHandler.FluidAction.EXECUTE);
                }).thenIdle(THREE_SOURCES).thenExecute(() -> {
                    BlockShifterBlockEntity shifter = shifter(helper, RAISED);
                    helper.assertTrue(holds(shifter.tank(), Fluids.WATER, 1_000), when + ": once it was emptied it holds " + shifter.tank().getFluid());
                    helper.assertTrue(!helper.getBlockState(ROW.getFirst()).getFluidState().isSource(), when + ": the source is left");
                });
            }
        }
        steps.thenSucceed();
    }

    /**
     * A door and a bed need two places, and neither is laid with its second part over a source: the fluid would be gone. With the switch off it is laid
     * there, as a hand lays it. Mutation: {@code mayStandAt} does not ask for the second part.
     */
    @GameTest(template = ARENA, timeoutTicks = 500)
    public static void noSecondPartIsLaidOverASource(GameTestHelper helper) {
        GameTestSequence steps = helper.startSequence();
        for (Item laid : List.of(Items.IRON_DOOR, Items.RED_BED)) {
            for (boolean fluids : List.of(true, false)) {
                // The machine looks down, and what it lays looks north.
                BlockPos source = laid == Items.IRON_DOOR ? MACHINE.above() : MACHINE.north();
                steps.thenExecute(() -> {
                    clear(helper);
                    WorldMachineRigs.pool(helper, RAISED, List.of(source), Blocks.LAVA);
                    helper.setBlock(MACHINE, Blocks.AIR);
                    BlockShifterBlockEntity shifter = WorldMachineRigs.stand(helper, RAISED.above(), ModBlocks.BLOCK_SHIFTER.get(), BlockShifterBlockEntity.class);
                    shifter.applyLearned(List.of("mode=place", "kind=minecraft:iron_door", "kind=minecraft:red_bed"));
                    shifter.setArea(new WorkArea(1, 1, 1, 0, -3, 0));
                    shifter.inputHandler().insertItem(0, new ItemStack(laid), false);
                    shifter.setTakesFluids(fluids);
                }).thenIdle(2 * ONE_BLOCK).thenExecute(() -> {
                    BlockShifterBlockEntity shifter = shifter(helper, RAISED.above());
                    String when = laid + " with the switch " + (fluids ? "on" : "off");
                    helper.assertTrue(helper.getBlockState(source).getFluidState().isSource() == fluids, when + ": where the source was is " + helper.getBlockState(source));
                    helper.assertValueEqual(WorldMachineRigs.count(shifter.inputHandler(), laid), fluids ? 1 : 0, when + ": left in its slots");
                });
            }
        }
        steps.thenSucceed();
    }

    /** What flows is no source: nothing of it goes into the tank, and a block is laid over it as ever. Mutation: {@code canBeTaken} asks for any fluid. */
    @GameTest(template = ARENA, timeoutTicks = 500)
    public static void whatFlowsIsNoSource(GameTestHelper helper) {
        GameTestSequence steps = helper.startSequence();
        for (String mode : MODES) {
            steps.thenExecute(() -> {
                clear(helper);
                WorldMachineRigs.pool(helper, RAISED, ROW, Blocks.WATER);
                helper.setBlock(MACHINE, Blocks.AIR);
                helper.setBlock(MACHINE.east(), Blocks.AIR);
            }).thenIdle(20).thenExecute(() -> {
                helper.assertTrue(!helper.getBlockState(MACHINE).getFluidState().isEmpty() && !helper.getBlockState(MACHINE).getFluidState().isSource(),
                        "the rig: it does not flow, " + helper.getBlockState(MACHINE));
                stand(helper, RAISED, mode, ONE_BELOW, true);
            }).thenIdle(2 * ONE_BLOCK).thenExecute(() -> {
                BlockShifterBlockEntity shifter = shifter(helper, RAISED);
                helper.assertTrue(shifter.tank().isEmpty(), mode + " holds " + shifter.tank().getFluid());
                helper.assertTrue(helper.getBlockState(MACHINE).is(mode.equals("place") ? Blocks.OAK_PLANKS : Blocks.WATER), mode + " leaves " + helper.getBlockState(MACHINE));
                WorldMachineRigs.assertHalt(helper, shifter, mode.equals("place") ? Halt.NO_FREE_SPOT : Halt.NOTHING_TO_BREAK, "in mode " + mode);
            });
        }
        steps.thenSucceed();
    }

    // ------------------------------------------------------------------ water in a block, and what its Filter lets in

    /** In place of the mB of water it ends up with: its tank is full of lava. */
    private static final int NO_ROOM = -1;

    private record Held(String name, String mode, Consumer<GameTestHelper> lay, ItemStack filter, Block left, int water, Map<Item, Integer> items) {
    }

    /**
     * Water in a block comes out as it does for the Pump: a block the machine breaks goes and leaves its water, which comes after it; one it leaves
     * standing is dry. A plant that lives in its water comes with it. Where its Filter turns the water down nothing is swapped for what it stands in,
     * or the water would be gone. Mutations: {@code takesTheSource} asks for no mode; {@code isAPlant} is false; {@code lets} swaps a block its
     * Filter lets in and asks for nothing else.
     */
    @GameTest(template = ARENA, timeoutTicks = 1_500)
    public static void theWaterOutOfABlock(GameTestHelper helper) {
        Consumer<GameTestHelper> slab = rig -> rig.setBlock(MACHINE, Blocks.STONE_SLAB.defaultBlockState().setValue(BlockStateProperties.WATERLOGGED, true));
        Consumer<GameTestHelper> kelp = rig -> {
            WorldMachineRigs.pool(rig, RAISED, List.of(MACHINE), Blocks.WATER);
            rig.setBlock(MACHINE, Blocks.KELP);
        };
        FilterContents.Entry asWater = FilterContents.Entry.ofFluid(new FluidStack(Fluids.WATER, 1_000));
        ItemStack water = WorldFilterTests.filter(asWater);
        ItemStack noWater = WorldFilterTests.filter(asWater.withBlacklist(true));
        List<Held> cases = List.of(
                new Held("a slab it breaks", "break", slab, ItemStack.EMPTY, Blocks.AIR, 1_000, Map.of(Items.STONE_SLAB, 1)),
                new Held("a slab it breaks with no room for the water", "break", slab, ItemStack.EMPTY, Blocks.WATER, NO_ROOM, Map.of(Items.STONE_SLAB, 1)),
                new Held("a slab its Filter leaves", "break", slab, water, Blocks.STONE_SLAB, 1_000, Map.of()),
                new Held("a slab where it places", "place", slab, ItemStack.EMPTY, Blocks.STONE_SLAB, 1_000, Map.of()),
                new Held("a slab it swaps", "swap", slab, ItemStack.EMPTY, Blocks.OAK_PLANKS, 1_000, Map.of(Items.STONE_SLAB, 1)),
                new Held("kelp it breaks", "break", kelp, ItemStack.EMPTY, Blocks.AIR, 1_000, Map.of(Items.KELP, 1)),
                new Held("kelp its Filter leaves", "break", kelp, water, Blocks.KELP, 0, Map.of()),
                new Held("kelp where it places", "place", kelp, ItemStack.EMPTY, Blocks.OAK_PLANKS, 1_000, Map.of(Items.KELP, 1)),
                new Held("kelp it swaps", "swap", kelp, ItemStack.EMPTY, Blocks.OAK_PLANKS, 1_000, Map.of(Items.KELP, 1)),
                new Held("a slab it swaps with water blocked", "swap", slab, noWater, Blocks.STONE_SLAB, 0, Map.of()),
                new Held("kelp it swaps with water blocked", "swap", kelp, noWater, Blocks.KELP, 0, Map.of()),
                new Held("kelp it breaks with water blocked", "break", kelp, noWater, Blocks.WATER, 0, Map.of(Items.KELP, 1)));
        List<String> wrong = new ArrayList<>();
        GameTestSequence steps = helper.startSequence();
        for (Held each : cases) {
            steps.thenExecute(() -> {
                clear(helper);
                each.lay.accept(helper);
                BlockShifterBlockEntity shifter = stand(helper, RAISED, each.mode, ONE_BELOW, true);
                ((IItemHandlerModifiable) shifter.filterSlot()).setStackInSlot(0, each.filter.copy());
                if (each.water == NO_ROOM) {
                    shifter.tank().setFluid(new FluidStack(Fluids.LAVA, shifter.tank().getCapacity()));
                }
            }).thenIdle(THREE_SOURCES).thenExecute(() -> {
                BlockShifterBlockEntity shifter = shifter(helper, RAISED);
                BlockState there = helper.getBlockState(MACHINE);
                if (!there.is(each.left) || each.water > 0 && !there.getFluidState().isEmpty()) {
                    wrong.add(each.name + " leaves " + there);
                }
                if (each.water == NO_ROOM ? !holds(shifter.tank(), Fluids.LAVA, shifter.tank().getCapacity()) : !holds(shifter.tank(), Fluids.WATER, each.water)) {
                    wrong.add(each.name + " gives " + shifter.tank().getFluid());
                }
                each.items.forEach((item, count) -> {
                    if (WorldMachineRigs.count(shifter.outputHandler(), item) != count) {
                        wrong.add(each.name + " gives " + WorldMachineRigs.count(shifter.outputHandler(), item) + " " + item);
                    }
                });
                if (WorldMachineRigs.count(shifter.outputHandler()) != each.items.values().stream().mapToInt(Integer::intValue).sum() || GearRigs.lying(helper, null) != 0) {
                    wrong.add(each.name + " gives " + WorldMachineRigs.count(shifter.outputHandler()) + " items, and " + GearRigs.lying(helper, null) + " lie there");
                }
            });
        }
        steps.thenExecute(() -> helper.assertTrue(wrong.isEmpty(), wrong.size() + " wrong: " + String.join("; ", wrong))).thenSucceed();
    }

    /**
     * A Filter with fluids on it picks those alone, and one with none on it says nothing of them but what it blocks. What it turns down stays, and no
     * block is laid over it. Mutations: {@code isLet} is always true; an entry for planks counts as one about fluids.
     */
    @GameTest(template = ARENA, timeoutTicks = 2_000)
    public static void itsFilterPicksTheFluidsToo(GameTestHelper helper) {
        FilterContents.Entry water = FilterContents.Entry.ofFluid(new FluidStack(Fluids.WATER, 1_000));
        FilterContents.Entry lava = FilterContents.Entry.ofFluid(new FluidStack(Fluids.LAVA, 1_000));
        FilterContents.Entry planks = FilterContents.Entry.ofItem(new ItemStack(Items.OAK_PLANKS));
        Map<String, ItemStack> filters = Map.of("water", WorldFilterTests.filter(water, planks), "lava", WorldFilterTests.filter(lava, planks),
                "a bucket of lava", WorldFilterTests.filter(FilterContents.Entry.ofItem(new ItemStack(Items.LAVA_BUCKET)), planks),
                "items alone", WorldFilterTests.filter(planks), "no water", WorldFilterTests.filter(water.withBlacklist(true), planks));
        List<String> wrong = new ArrayList<>();
        GameTestSequence steps = helper.startSequence();
        for (String mode : MODES) {
            filters.forEach((name, filter) -> steps.thenExecute(() -> {
                clear(helper);
                WorldMachineRigs.pool(helper, RAISED, List.of(MACHINE), Blocks.WATER);
                BlockShifterBlockEntity shifter = stand(helper, RAISED, mode, THREE_BELOW, true);
                ((IItemHandlerModifiable) shifter.filterSlot()).setStackInSlot(0, filter.copy());
            }).thenIdle(THREE_SOURCES / 2).thenExecute(() -> {
                BlockShifterBlockEntity shifter = shifter(helper, RAISED);
                boolean takes = name.equals("water") || name.equals("items alone");
                if (!holds(shifter.tank(), Fluids.WATER, takes ? 1_000 : 0)) {
                    wrong.add(mode + " with " + name + " on its Filter holds " + shifter.tank().getFluid());
                }
                Block left = !takes ? Blocks.WATER : mode.equals("break") ? Blocks.AIR : Blocks.OAK_PLANKS;
                if (!helper.getBlockState(MACHINE).is(left)) {
                    wrong.add(mode + " with " + name + " on its Filter leaves " + helper.getBlockState(MACHINE));
                }
                if (!helper.getBlockState(MACHINE.west()).is(Blocks.STONE)) {
                    wrong.add(mode + " with " + name + " on its Filter takes the stone beside it");
                }
            }));
        }
        steps.thenExecute(() -> helper.assertTrue(wrong.isEmpty(), wrong.size() + " wrong: " + String.join("; ", wrong))).thenSucceed();
    }

    // ------------------------------------------------------------------ out of it, and with it

    /**
     * Each of its faces that gives fluids gives both and takes none in, and the question without a face, which is Jade's, is answered with both. A machine saved before
     * it had tanks gives them too. Mutations: {@code fluidTank} is the one tank; the faces of an old save stay shut; the default is none.
     */
    @GameTest(template = ARENA)
    public static void everyFaceGivesBothTanks(GameTestHelper helper) {
        BlockShifterBlockEntity shifter = stand(helper, MACHINE, "break", ONE_ABOVE, true);
        helper.assertValueEqual(faces(helper), List.of(RelativeSide.values()), "the faces that give fluids on a new one");
        shifter.sideConfig().setAll(TransferKind.FLUID, IoMode.NONE);
        Saves.reload(helper, MACHINE);
        helper.assertTrue(faces(helper).isEmpty(), "with its faces shut and saved these are open: " + faces(helper));
        Saves.reload(helper, MACHINE, saved -> List.of("Fluids", "Experience", "Heaviest", "KeptFilter").forEach(key -> {
            if (!saved.contains(key)) {
                throw new GameTestAssertException("the rig: no " + key + " in " + saved.getAllKeys());
            }
            saved.remove(key);
        }));
        helper.assertValueEqual(faces(helper), List.of(RelativeSide.values()), "the faces that give fluids on one saved before it had tanks");
        helper.assertFalse(shifter(helper, MACHINE).takesFluids(), "one saved before it had tanks takes fluids");

        List<Direction> asked = new ArrayList<>(List.of(Direction.values()));
        asked.add(null);
        BlockShifterBlockEntity now = shifter(helper, MACHINE);
        for (Direction side : asked) {
            now.tank().setFluid(new FluidStack(Fluids.WATER, 3_000));
            now.experienceTank().setFluid(experience(200));
            IFluidHandler door = helper.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, helper.absolutePos(MACHINE), side);
            helper.assertTrue(door != null, "no fluids at " + side);
            List<Integer> shown = new ArrayList<>();
            for (int tank = 0; tank < door.getTanks(); tank++) {
                shown.add(door.getFluidInTank(tank).getAmount());
            }
            helper.assertValueEqual(shown, List.of(3_000, 200), "what it shows at " + side);
            helper.assertValueEqual(door.drain(experience(60), IFluidHandler.FluidAction.EXECUTE).getAmount(), 60, "the experience out of " + side);
            helper.assertValueEqual(door.drain(new FluidStack(Fluids.WATER, 1_000), IFluidHandler.FluidAction.EXECUTE).getAmount(), 1_000, "the water out of " + side);
            int all = 0;
            for (FluidStack out = door.drain(5_000, IFluidHandler.FluidAction.EXECUTE); !out.isEmpty(); out = door.drain(5_000, IFluidHandler.FluidAction.EXECUTE)) {
                all += out.getAmount();
            }
            helper.assertValueEqual(all, 2_140, "the rest of both out of " + side);
            helper.assertTrue(side == null || door.fill(new FluidStack(Fluids.WATER, 1_000), IFluidHandler.FluidAction.EXECUTE)
                    + door.fill(experience(1_000), IFluidHandler.FluidAction.EXECUTE) == 0, "something goes in at " + side);
        }
        helper.succeed();
    }

    private static List<RelativeSide> faces(GameTestHelper helper) {
        return Arrays.stream(RelativeSide.values())
                .filter(side -> shifter(helper, MACHINE).sideConfig().get(TransferKind.FLUID, side) == IoMode.OUTPUT).toList();
    }

    /**
     * Broken, taken up and loaded anew it has in its tanks what it had, and a Config Card carries the switch. Mutations: {@code tanks} names one of them;
     * the loot table does not copy the fluids; the switch is not on the card; {@code KEY_EXPERIENCE} is not written.
     */
    @GameTest(template = ARENA)
    public static void whatIsInItsTanksGoesWhereItGoes(GameTestHelper helper) {
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        for (String way : List.of("loaded anew", "broken", "taken up")) {
            clear(helper);
            BlockShifterBlockEntity shifter = stand(helper, MACHINE, "break", ONE_ABOVE, true);
            shifter.tank().setFluid(new FluidStack(Fluids.LAVA, 7_000));
            shifter.experienceTank().setFluid(experience(460));
            if (way.equals("loaded anew")) {
                Saves.reload(helper, MACHINE);
                helper.assertTrue(shifter(helper, MACHINE).takesFluids(), "the switch is off once it is loaded anew");
            } else {
                ItemStack item = itemOf(helper, player, way.equals("taken up"));
                helper.assertTrue(item.has(ModDataComponents.FLUIDS.get()), "the item of one " + way + " holds " + item.getComponentsPatch());
                player.setItemInHand(InteractionHand.MAIN_HAND, item);
                LogicPadTests.rightClick(helper, player, FLOOR, false);
            }
            BlockShifterBlockEntity again = shifter(helper, MACHINE);
            helper.assertTrue(holds(again.tank(), Fluids.LAVA, 7_000) && FluidStack.matches(again.experienceTank().getFluid(), experience(460)),
                    way + " it holds " + again.tank().getFluid() + " and " + again.experienceTank().getFluid());
        }
        clear(helper);
        stand(helper, MACHINE, "break", ONE_ABOVE, true).experienceTank().setFluid(experience(40));
        ItemStack experienceAlone = itemOf(helper, player, false);
        player.setItemInHand(InteractionHand.MAIN_HAND, experienceAlone);
        LogicPadTests.rightClick(helper, player, FLOOR, false);
        helper.assertTrue(shifter(helper, MACHINE).tank().isEmpty() && FluidStack.matches(shifter(helper, MACHINE).experienceTank().getFluid(), experience(40)),
                "one with experience alone holds " + shifter(helper, MACHINE).tank().getFluid() + " and " + shifter(helper, MACHINE).experienceTank().getFluid());

        clear(helper);
        BlockPos other = new BlockPos(7, 2, 7);
        stand(helper, MACHINE, "break", ONE_ABOVE, true);
        BlockShifterBlockEntity next = stand(helper, other, "break", ONE_ABOVE, false);
        player.setItemInHand(InteractionHand.MAIN_HAND, ModItems.CONFIG_CARD.toStack());
        LogicPadTests.rightClick(helper, player, MACHINE, true);
        LogicPadTests.rightClick(helper, player, other, false);
        MachineCardTests.setUpThisOne(helper, player);
        helper.assertTrue(next.takesFluids(), "its switch off the card");
        helper.succeed();
    }

    private static ItemStack itemOf(GameTestHelper helper, ServerPlayer player, boolean wrench) {
        player.getInventory().clearContent();
        player.setItemInHand(InteractionHand.MAIN_HAND, wrench ? ModItems.WRENCH.toStack() : new ItemStack(Items.NETHERITE_PICKAXE));
        ItemStack taken = ItemStack.EMPTY;
        if (wrench) {
            LogicPadTests.rightClick(helper, player, MACHINE, true);
            for (ItemStack stack : player.getInventory().items) {
                taken = stack.is(ModBlocks.BLOCK_SHIFTER.asItem()) ? stack.copy() : taken;
            }
        } else {
            GearRigs.breakBlock(helper, player, MACHINE);
            for (ItemEntity entity : GearRigs.drops(helper)) {
                taken = entity.getItem().is(ModBlocks.BLOCK_SHIFTER.asItem()) ? entity.getItem().copy() : taken;
            }
            GearRigs.sweep(helper);
        }
        player.getInventory().clearContent();
        helper.assertTrue(!taken.isEmpty(), "the rig: it is nowhere");
        return taken;
    }
}
