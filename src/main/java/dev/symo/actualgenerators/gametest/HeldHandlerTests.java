package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.machine.MachineBlockEntity;
import dev.symo.actualgenerators.machine.MachineEnergyStorage;
import dev.symo.actualgenerators.machine.SidedEnergyWrapper;
import dev.symo.actualgenerators.machine.multiblock.HatchKind;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity;
import dev.symo.actualgenerators.storage.CrateBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * A mod that holds on to what a block gave it, past the block's own end. What was in the block lies on the floor or went
 * with its item by then, so whatever still comes out of the old handler is there twice, and whatever goes in is nowhere.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class HeldHandlerTests {
    private static final String ARENA = "arena";

    private HeldHandlerTests() {
    }

    @GameTest(template = ARENA, timeoutTicks = 400)
    public static void whatABlockGaveOutIsDeadOnceTheBlockIsBroken(GameTestHelper helper) {
        List<String> alive = new ArrayList<>();
        int[] asked = new int[1];
        BlockPos at = BlocksOthersMoveTests.FROM;
        BlocksOthersMoveTests.forEachOfOurs(helper, (block, name) -> {
            BlocksOthersMoveTests.fill(helper, at);
            BlockEntity entity = helper.getBlockEntity(at);
            if (entity instanceof MachineBlockEntity machine) {
                machine.energyStorage().setEnergy(machine.energyStorage().capacity() / 2);
            }
            Held held = held(helper.getLevel(), helper.absolutePos(at));
            held.fluids.values().forEach(tank -> tank.fill(new FluidStack(Fluids.WATER, 500), IFluidHandler.FluidAction.EXECUTE));
            asked[0] += held.size();
            helper.getLevel().destroyBlock(helper.absolutePos(at), true);
            held.stillDoes().forEach(what -> alive.add(name + " " + what));
        }, () -> {
            helper.assertTrue(asked[0] > 100, "the rig: handlers held, " + asked[0]);
            alive.forEach(what -> ActualGenerators.LOGGER.info("[held] {}", what));
            helper.assertTrue(alive.isEmpty(), alive.size() + " do something after the block is gone: " + alive.stream().limit(12).toList());
        });
    }

    /**
     * The same of a store that stood: its front's and its hatches', once its controller is broken. The fluids and the FE
     * leave with it, and the Crates of a Depot are the next one's to count.
     */
    @GameTest(template = "field", timeoutTicks = 400)
    public static void whatAStoreGaveOutIsDeadOnceItsControllerIsBroken(GameTestHelper helper) {
        List<StoreRigs.Store> stores = threeStores(helper);
        helper.startSequence().thenExecuteAfter(40, () -> {
            fill(stores);
            List<String> alive = new ArrayList<>();
            for (StoreRigs.Store store : stores) {
                Map<String, Held> doors = new LinkedHashMap<>();
                for (BlockPos at : List.of(store.controllerPos(), store.crown(), store.floor())) {
                    doors.put(helper.getBlockState(at).getBlock().getName().getString(), held(helper.getLevel(), helper.absolutePos(at)));
                }
                helper.assertTrue(doors.values().stream().allMatch(held -> held.size() > 0), "the rig: each of " + doors.keySet() + " has a door");
                helper.getLevel().destroyBlock(helper.absolutePos(store.controllerPos()), true);
                doors.forEach((name, held) -> held.stillDoes().forEach(what -> alive.add(name + " " + what)));
            }
            helper.assertTrue(alive.isEmpty(), alive.size() + " doors of a store go on without its controller: " + alive.stream().limit(12).toList());
        }).thenSucceed();
    }

    /**
     * A Crate is a drawer of its own until a Depot stands round it. What it handed out before moves nothing behind the Depot's back:
     * the Depot counts what goes through itself, and with iron gone from a Crate it took nuggets out for an ingot it could not make.
     */
    @GameTest(template = "field", timeoutTicks = 400)
    public static void whatACrateGaveOutIsShutInsideADepot(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        StoreRigs.Store rig = StoreRigs.depot(helper, new BlockPos(8, 2, 8), 3);
        BlockPos at = rig.inside(0, 0, 0);
        CrateBlockEntity crate = StoreRigs.crate(helper, at, new ItemStack(Items.IRON_INGOT), 40);
        IItemHandler before = level.getCapability(Capabilities.ItemHandler.BLOCK, helper.absolutePos(at), Direction.UP);
        helper.assertTrue(before != null && before.extractItem(0, 1, true).getCount() == 1, "the rig: a Crate that stands alone gives an ingot");
        int[] told = new int[1];
        var pipe = BlockCapabilityCache.create(Capabilities.ItemHandler.BLOCK, level, helper.absolutePos(at), Direction.UP, () -> true, () -> told[0]++);
        pipe.getCapability();
        rig.lay();
        helper.startSequence().thenExecuteAfter(40, () -> {
            helper.assertValueEqual(rig.depot().stock().items(), 40L, "ingots the Depot counts");
            helper.assertTrue(before.extractItem(0, 5, false).isEmpty(), "an ingot came out of a Crate inside a Depot, past the Depot");
            helper.assertValueEqual(before.insertItem(0, new ItemStack(Items.IRON_INGOT, 5), false).getCount(), 5, "ingots a Crate inside a Depot hands back");
            helper.assertValueEqual(crate.count(), 40L, "ingots in the Crate");
            helper.assertTrue(told[0] > 0, "a pipe was not told that the Crate's door is shut");
            helper.assertTrue(pipe.getCapability() == null, "a pipe still has a door to a Crate inside a Depot");
            told[0] = 0;
            level.destroyBlock(helper.absolutePos(rig.controllerPos()), true);
        }).thenExecuteAfter(40, () -> {
            helper.assertTrue(told[0] > 0, "a pipe was not told that the Crate stands alone again");
            IItemHandler again = pipe.getCapability();
            helper.assertTrue(again != null && again.extractItem(0, 5, false).getCount() == 5, "a Crate that stands alone again gives five ingots");
        }).thenSucceed();
    }

    /**
     * A hatch broken out of a store that goes on standing: what it handed out leads nowhere, in the same tick and once another
     * hatch stands in its place, with a Filter and settings of its own that the old one would not ask. What is in the store stays.
     */
    @GameTest(template = "field", timeoutTicks = 400)
    public static void whatAHatchGaveOutIsDeadOnceTheHatchIsBroken(GameTestHelper helper) {
        List<StoreRigs.Store> stores = threeStores(helper);
        Map<String, Held> doors = new LinkedHashMap<>();
        List<String> alive = new ArrayList<>();
        List<Long> before = new ArrayList<>();
        helper.startSequence().thenExecuteAfter(40, () -> {
            fill(stores);
            before.addAll(inside(stores));
            for (StoreRigs.Store store : stores) {
                for (BlockPos at : List.of(store.crown(), store.floor())) {
                    BlockState hatch = helper.getBlockState(at);
                    Held held = held(helper.getLevel(), helper.absolutePos(at));
                    helper.assertTrue(held.size() > 0, "the rig: a door in the hatch at " + at);
                    String name = hatch.getBlock().getName().getString();
                    doors.put(name, held);
                    helper.getLevel().destroyBlock(helper.absolutePos(at), true);
                    held.stillDoes().forEach(what -> alive.add(name + " at once " + what));
                    helper.setBlock(at, hatch);
                }
            }
        }).thenExecuteAfter(60, () -> {
            stores.forEach(store -> helper.assertTrue(helper.getBlockEntity(store.controllerPos()) instanceof MultiblockControllerBlockEntity controller
                    && controller.isFormed(), "the rig: the store at " + store.controllerPos() + " stands with its new hatches"));
            doors.forEach((name, held) -> held.stillDoes().forEach(what -> alive.add(name + " beside the new one " + what)));
            alive.forEach(what -> ActualGenerators.LOGGER.info("[held] {}", what));
            helper.assertTrue(alive.isEmpty(), alive.size() + " times a broken hatch went on: " + alive.stream().limit(12).toList());
            helper.assertValueEqual(inside(stores), before, "mB, FE and items in the three stores");
        }).thenSucceed();
    }

    /** A store whose chunk went and came back is another block entity: what the one before handed out leads nowhere, and takes no Crate along. */
    @GameTest(template = "field", timeoutTicks = 400)
    public static void whatAStoreGaveOutIsDeadOnceItWasLoadedAgain(GameTestHelper helper) {
        List<StoreRigs.Store> stores = threeStores(helper);
        List<Held> doors = new ArrayList<>();
        List<Long> before = new ArrayList<>();
        helper.startSequence().thenExecuteAfter(40, () -> {
            fill(stores);
            before.addAll(inside(stores));
            for (StoreRigs.Store store : stores) {
                doors.add(held(helper.getLevel(), helper.absolutePos(store.controllerPos())));
                Saves.reload(helper, store.controllerPos());
            }
        }).thenExecuteAfter(60, () -> {
            List<String> alive = new ArrayList<>();
            doors.forEach(held -> alive.addAll(held.stillDoes()));
            helper.assertTrue(alive.isEmpty(), alive.size() + " times a store from before it was loaded again went on: " + alive.stream().limit(12).toList());
            helper.assertValueEqual(inside(stores), before, "mB, FE and items in the three stores once they were loaded again");
        }).thenSucceed();
    }

    /** A mod that reckons wrong and asks for nothing, or for less than nothing: no door gives, takes or changes anything for that. */
    @GameTest(template = ARENA, timeoutTicks = 400)
    public static void askedForNothingOrLessNoDoorDoesAnything(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        int[] asked = new int[1];
        BlockPos at = BlocksOthersMoveTests.FROM;
        BlocksOthersMoveTests.forEachOfOurs(helper, (block, name) -> {
            Held held = halfFull(helper, at);
            asked[0] += held.size();
            BlockEntity entity = helper.getBlockEntity(at);
            CompoundTag before = entity.saveWithFullMetadata(helper.getLevel().registryAccess());
            held.doesForNothing().forEach(what -> wrong.add(name + " " + what));
            CompoundTag after = entity.saveWithFullMetadata(helper.getLevel().registryAccess());
            for (String key : after.getAllKeys()) {
                if (!after.get(key).equals(before.get(key))) {
                    wrong.add(name + " holds something else, " + key + ": " + after.get(key) + " and not " + before.get(key));
                }
            }
        }, () -> {
            helper.assertTrue(asked[0] > 100, "the rig: doors asked, " + asked[0]);
            wrong.forEach(what -> ActualGenerators.LOGGER.info("[nothing] {}", what));
            helper.assertTrue(wrong.isEmpty(), wrong.size() + " asked for nothing or less do something: " + wrong.stream().limit(12).toList());
        });
    }

    /** A mod that asks for as much as a number can say: what a door gives or takes is what is gone from it or came into it, to the last one. */
    @GameTest(template = ARENA, timeoutTicks = 400)
    public static void askedForWithoutEndEveryDoorCountsRight(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        int[] moved = new int[1];
        BlockPos at = BlocksOthersMoveTests.FROM;
        BlocksOthersMoveTests.forEachOfOurs(helper, (block, name) -> {
            Held held = halfFull(helper, at);
            held.miscounts(moved).forEach(what -> wrong.add(name + " " + what));
        }, () -> {
            helper.assertTrue(moved[0] > 100, "the rig: times something moved, " + moved[0]);
            wrong.forEach(what -> ActualGenerators.LOGGER.info("[endless] {}", what));
            helper.assertTrue(wrong.isEmpty(), wrong.size() + " asked for without end count wrong: " + wrong.stream().limit(12).toList());
        });
    }

    /** A pipe that counted the slots a while ago asks for one that is not there any more: it is empty, takes nothing, and nobody falls over it. */
    @GameTest(template = ARENA, timeoutTicks = 400)
    public static void aSlotThatIsNotThereIsEmpty(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        int[] asked = new int[1];
        BlockPos at = BlocksOthersMoveTests.FROM;
        BlocksOthersMoveTests.forEachOfOurs(helper, (block, name) -> {
            Held held = halfFull(helper, at);
            asked[0] += held.size();
            held.beyond().forEach(what -> wrong.add(name + " " + what));
        }, () -> {
            helper.assertTrue(asked[0] > 100, "the rig: doors asked, " + asked[0]);
            wrong.forEach(what -> ActualGenerators.LOGGER.info("[beyond] {}", what));
            helper.assertTrue(wrong.isEmpty(), wrong.size() + " asked for a slot that is not there go wrong: " + wrong.stream().limit(12).toList());
        });
    }

    /** What a mod hands over it may go on using, and what it was given is its own: neither changes what lies in the slot. */
    @GameTest(template = ARENA, timeoutTicks = 400)
    public static void aStackHandedOverIsNotTheOneInTheSlot(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        int[] moved = new int[1];
        BlockPos at = BlocksOthersMoveTests.FROM;
        BlocksOthersMoveTests.forEachOfOurs(helper, (block, name) -> {
            held(helper.getLevel(), helper.absolutePos(at)).shares(moved).forEach(what -> wrong.add(name + ", empty, " + what));
            halfFull(helper, at).shares(moved).forEach(what -> wrong.add(name + " " + what));
        }, () -> {
            helper.assertTrue(moved[0] > 40, "the rig: stacks that went in, " + moved[0]);
            wrong.forEach(what -> ActualGenerators.LOGGER.info("[shares] {}", what));
            helper.assertTrue(wrong.isEmpty(), wrong.size() + " slots change with a stack that is not theirs: " + wrong.stream().limit(12).toList());
        });
    }

    /** Both of these of the doors of the three stores, front and hatches. */
    @GameTest(template = "field", timeoutTicks = 400)
    public static void askedForNothingOrWithoutEndTheDoorsOfAStoreCountRight(GameTestHelper helper) {
        List<StoreRigs.Store> stores = threeStores(helper);
        helper.startSequence().thenExecuteAfter(40, () -> {
            fill(stores);
            List<String> wrong = new ArrayList<>();
            int[] moved = new int[1];
            List<Long> before = inside(stores);
            Map<String, Held> doors = new LinkedHashMap<>();
            for (StoreRigs.Store store : stores) {
                for (BlockPos at : List.of(store.controllerPos(), store.crown(), store.floor())) {
                    doors.put(helper.getBlockState(at).getBlock().getName().getString() + " at " + at.toShortString(), held(helper.getLevel(), helper.absolutePos(at)));
                }
            }
            doors.forEach((name, held) -> held.doesForNothing().forEach(what -> wrong.add(name + " " + what)));
            helper.assertValueEqual(inside(stores), before, "mB, FE and items in the three stores, asked for nothing or less");
            doors.forEach((name, held) -> held.beyond().forEach(what -> wrong.add(name + " " + what)));
            // A Vault shows the part of it that is full, on a scale a pipe can read: its FE are counted in it.
            MachineEnergyStorage vault = stores.get(1).vault().energyStorage();
            doors.forEach((name, held) -> held.power.forEach((side, store) -> {
                long had = vault.stored();
                int out = store.extractEnergy(Integer.MAX_VALUE, false);
                long has = vault.stored();
                int in = store.receiveEnergy(Integer.MAX_VALUE, false);
                if (had - has != out || vault.stored() - has != in) {
                    wrong.add(name + " " + side + " held " + had + " FE, gave " + out + ", held " + has + ", took " + in + " and holds " + vault.stored());
                }
                moved[0] += (out > 0 ? 1 : 0) + (in > 0 ? 1 : 0);
            }));
            doors.forEach((name, held) -> new Held(held.items, held.fluids, Map.of()).miscounts(moved).forEach(what -> wrong.add(name + " " + what)));
            helper.assertTrue(moved[0] >= 6, "the rig: times something moved, " + moved[0]);
            helper.assertTrue(wrong.isEmpty(), wrong.size() + " doors of a store count wrong: " + wrong.stream().limit(12).toList());
        }).thenSucceed();
    }

    /** The doors of the block there, with something in every slot and tank and half its FE. */
    private static Held halfFull(GameTestHelper helper, BlockPos at) {
        BlocksOthersMoveTests.fill(helper, at);
        if (helper.getBlockEntity(at) instanceof MachineBlockEntity machine) {
            machine.energyStorage().setEnergy(machine.energyStorage().capacity() / 2);
        }
        Held held = held(helper.getLevel(), helper.absolutePos(at));
        held.fluids.values().forEach(tank -> tank.fill(new FluidStack(Fluids.WATER, 500), IFluidHandler.FluidAction.EXECUTE));
        return held;
    }

    private static List<StoreRigs.Store> threeStores(GameTestHelper helper) {
        StoreRigs.Store vault = StoreRigs.vault(helper, new BlockPos(8, 2, 2), 5);
        StoreRigs.rack(helper, vault.inside(0, 0, 0), 4);
        StoreRigs.Store depot = StoreRigs.depot(helper, new BlockPos(15, 2, 2), 5);
        StoreRigs.crate(helper, depot.inside(0, 0, 0), new ItemStack(Items.IRON_INGOT), 500);
        StoreRigs.crate(helper, depot.inside(1, 0, 0), ItemStack.EMPTY, 0);
        return List.of(StoreRigs.tank(helper, new BlockPos(1, 2, 2), 5).lay(HatchKind.FLUID), vault.lay(HatchKind.ENERGY), depot.lay(HatchKind.ITEM));
    }

    private static void fill(List<StoreRigs.Store> stores) {
        stores.get(0).tank().doorFluids().fill(new FluidStack(Fluids.LAVA, 9_000), IFluidHandler.FluidAction.EXECUTE);
        stores.get(1).vault().energyStorage().setEnergy(1_000_000);
    }

    /** mB in the tank, FE in the vault, items in the Depot. */
    private static List<Long> inside(List<StoreRigs.Store> stores) {
        IFluidHandler tank = stores.get(0).tank().doorFluids();
        long fluid = 0;
        for (int layer = 0; layer < tank.getTanks(); layer++) {
            fluid += tank.getFluidInTank(layer).getAmount();
        }
        return List.of(fluid, stores.get(1).vault().energyStorage().stored(), stores.get(2).depot().stock().items());
    }

    /** What a block hands to each side and to none. */
    private record Held(Map<String, IItemHandler> items, Map<String, IFluidHandler> fluids, Map<String, IEnergyStorage> power) {
        int size() {
            return items.size() + fluids.size() + power.size();
        }

        /** Asks every door for nothing and for less, in a trial and in earnest: what one gives or takes all the same. */
        List<String> doesForNothing() {
            List<String> does = new ArrayList<>();
            for (int amount : new int[] {0, -1, -64, Integer.MIN_VALUE}) {
                for (IFluidHandler.FluidAction action : IFluidHandler.FluidAction.values()) {
                    boolean trial = action.simulate();
                    String asked = ", asked for " + amount + (trial ? " in a trial" : "");
                    items.forEach((side, slots) -> {
                        for (int slot = 0; slot < slots.getSlots(); slot++) {
                            ItemStack out = slots.extractItem(slot, amount, trial);
                            ItemStack left = slots.insertItem(slot, new ItemStack(Items.STONE, amount), trial);
                            if (!out.isEmpty() || !left.isEmpty()) {
                                does.add(side + " gives " + out + " and " + left + " out of slot " + slot + asked);
                                return;
                            }
                        }
                    });
                    fluids.forEach((side, tank) -> {
                        FluidStack out = tank.drain(amount, action);
                        FluidStack water = tank.drain(new FluidStack(Fluids.WATER, amount), action);
                        int in = tank.fill(new FluidStack(Fluids.WATER, amount), action);
                        if (!out.isEmpty() || !water.isEmpty() || in != 0) {
                            does.add(side + " gives " + out + " and " + water + " and takes " + in + " mB" + asked);
                        }
                    });
                    power.forEach((side, store) -> {
                        int out = store.extractEnergy(amount, trial);
                        int in = store.receiveEnergy(amount, trial);
                        if (out != 0 || in != 0) {
                            does.add(side + " gives " + out + " FE and takes " + in + " FE" + asked);
                        }
                    });
                }
            }
            return does;
        }

        /** Asks every door for slots and tanks that are not there: what is wrong about the answers. */
        List<String> beyond() {
            List<String> wrong = new ArrayList<>();
            for (int past : new int[] {-1, Integer.MIN_VALUE, 0, 1, 100, Integer.MAX_VALUE}) {
                items.forEach((side, slots) -> {
                    int slot = past < 0 ? past : (int) Math.min(Integer.MAX_VALUE, (long) slots.getSlots() + past);
                    String asked = side + " slot " + slot + " of " + slots.getSlots() + " ";
                    try {
                        ItemStack shown = slots.getStackInSlot(slot);
                        ItemStack out = slots.extractItem(slot, 64, true);
                        ItemStack taken = slots.extractItem(slot, 64, false);
                        ItemStack left = slots.insertItem(slot, new ItemStack(Items.STONE, 5), true);
                        slots.isItemValid(slot, new ItemStack(Items.STONE));
                        if (!shown.isEmpty() || !out.isEmpty() || !taken.isEmpty() || left.getCount() > 5 || slots.getSlotLimit(slot) < 0) {
                            wrong.add(asked + "shows " + shown + ", gives " + out + " and " + taken + ", leaves " + left);
                        }
                    } catch (RuntimeException thrown) {
                        wrong.add(asked + "throws " + thrown);
                    }
                });
                fluids.forEach((side, tank) -> {
                    int index = past < 0 ? past : (int) Math.min(Integer.MAX_VALUE, (long) tank.getTanks() + past);
                    String asked = side + " tank " + index + " of " + tank.getTanks() + " ";
                    try {
                        tank.isFluidValid(index, new FluidStack(Fluids.WATER, 5));
                        if (tank.getTankCapacity(index) < 0) {
                            wrong.add(asked + "holds " + tank.getTankCapacity(index));
                        }
                        tank.getFluidInTank(index).isEmpty();
                    } catch (RuntimeException thrown) {
                        wrong.add(asked + "throws " + thrown);
                    }
                });
            }
            return wrong;
        }

        /** Empties every slot and fills it with a stack that is used up afterwards: where the slot goes with it. */
        List<String> shares(int[] moved) {
            List<String> wrong = new ArrayList<>();
            items.forEach((side, slots) -> {
                for (int slot = 0; slot < slots.getSlots(); slot++) {
                    int before = slots.getStackInSlot(slot).getCount();
                    ItemStack out = slots.extractItem(slot, 1, true);
                    out.grow(5);
                    if (slots.getStackInSlot(slot).getCount() != before) {
                        wrong.add(side + " slot " + slot + " goes with what it only promised");
                    }
                    slots.extractItem(slot, 64, false).grow(5);
                    int empty = slots.getStackInSlot(slot).getCount();
                    for (Item item : BuiltInRegistries.ITEM) {
                        ItemStack mine = new ItemStack(item, 7);
                        if (mine.isEmpty() || !slots.isItemValid(slot, mine)) {
                            continue;
                        }
                        int in = 7 - slots.insertItem(slot, mine, false).getCount();
                        if (mine.getCount() != 7) {
                            wrong.add(side + " slot " + slot + " used up the stack it was handed");
                        }
                        if (in > 0) {
                            moved[0]++;
                            mine.setCount(1);
                            if (slots.getStackInSlot(slot).getCount() != empty + in) {
                                wrong.add(side + " slot " + slot + " holds " + slots.getStackInSlot(slot).getCount() + " and not " + (empty + in)
                                        + " once whoever put it in used theirs up");
                            }
                            break;
                        }
                    }
                }
            });
            return wrong;
        }

        /** Asks every door for all a number can say, out and then in: where what it answers is not what it shows less or more of. */
        List<String> miscounts(int[] moved) {
            List<String> wrong = new ArrayList<>();
            int all = Integer.MAX_VALUE;
            items.forEach((side, slots) -> {
                for (int slot = 0; slot < slots.getSlots(); slot++) {
                    long had = slots.getStackInSlot(slot).getCount();
                    int promised = slots.extractItem(slot, all, true).getCount();
                    ItemStack out = slots.extractItem(slot, all, false);
                    long has = slots.getStackInSlot(slot).getCount();
                    if (promised != out.getCount() || had - has != out.getCount()) {
                        wrong.add(side + " slot " + slot + " held " + had + ", promised " + promised + ", gave " + out.getCount() + " and holds " + has);
                    }
                    ItemStack stone = new ItemStack(Items.STONE, all);
                    int room = all - slots.insertItem(slot, stone, true).getCount();
                    int in = all - slots.insertItem(slot, stone, false).getCount();
                    long now = slots.getStackInSlot(slot).getCount();
                    if (room != in || now - has != in || stone.getCount() != all) {
                        wrong.add(side + " slot " + slot + " held " + has + ", promised room for " + room + ", took " + in + " and holds " + now);
                    }
                    moved[0] += (out.isEmpty() ? 0 : 1) + (in > 0 ? 1 : 0);
                }
            });
            fluids.forEach((side, tank) -> {
                long had = held(tank);
                int promised = tank.drain(all, IFluidHandler.FluidAction.SIMULATE).getAmount();
                int out = tank.drain(all, IFluidHandler.FluidAction.EXECUTE).getAmount();
                long has = held(tank);
                if (promised != out || had - has != out) {
                    wrong.add(side + " held " + had + " mB, promised " + promised + ", gave " + out + " and holds " + has);
                }
                int room = tank.fill(new FluidStack(Fluids.WATER, all), IFluidHandler.FluidAction.SIMULATE);
                int in = tank.fill(new FluidStack(Fluids.WATER, all), IFluidHandler.FluidAction.EXECUTE);
                long now = held(tank);
                if (room != in || now - has != in) {
                    wrong.add(side + " held " + has + " mB, promised room for " + room + ", took " + in + " and holds " + now);
                }
                moved[0] += (out > 0 ? 1 : 0) + (in > 0 ? 1 : 0);
            });
            power.forEach((side, store) -> {
                long had = held(store);
                int promised = store.extractEnergy(all, true);
                int out = store.extractEnergy(all, false);
                long has = held(store);
                if (promised != out || had - has != out) {
                    wrong.add(side + " held " + had + " FE, promised " + promised + ", gave " + out + " and holds " + has);
                }
                int room = store.receiveEnergy(all, true);
                int in = store.receiveEnergy(all, false);
                long now = held(store);
                if (room != in || now - has != in) {
                    wrong.add(side + " held " + has + " FE, promised room for " + room + ", took " + in + " and holds " + now);
                }
                moved[0] += (out > 0 ? 1 : 0) + (in > 0 ? 1 : 0);
            });
            return wrong;
        }

        /** One that holds more than an int can say tells how full it is instead, on a scale: of ours the FE themselves are counted. */
        private static long held(IEnergyStorage store) {
            IEnergyStorage behind = store instanceof SidedEnergyWrapper door ? door.delegate() : store;
            return behind instanceof MachineEnergyStorage ours ? ours.stored() : store.getEnergyStored();
        }

        private static long held(IFluidHandler tank) {
            long held = 0;
            for (int index = 0; index < tank.getTanks(); index++) {
                held += tank.getFluidInTank(index).getAmount();
            }
            return held;
        }

        List<String> stillDoes() {
            List<String> does = new ArrayList<>();
            items.forEach((side, slots) -> {
                for (int slot = 0; slot < slots.getSlots(); slot++) {
                    ItemStack out = slots.extractItem(slot, 64, false);
                    if (!out.isEmpty()) {
                        does.add(side + " gives " + out);
                        break;
                    }
                }
                for (int slot = 0; slot < slots.getSlots(); slot++) {
                    for (var item : List.of(Items.STONE, Items.COAL, Items.IRON_ORE)) {
                        if (slots.insertItem(slot, new ItemStack(item), false).isEmpty()) {
                            does.add(side + " takes " + item);
                            return;
                        }
                    }
                }
            });
            fluids.forEach((side, tank) -> {
                FluidStack out = tank.drain(1000, IFluidHandler.FluidAction.EXECUTE);
                if (!out.isEmpty()) {
                    does.add(side + " gives " + out);
                }
                int in = tank.fill(new FluidStack(Fluids.WATER, 100), IFluidHandler.FluidAction.EXECUTE);
                if (in > 0) {
                    does.add(side + " takes " + in + " mB");
                }
            });
            power.forEach((side, store) -> {
                int out = store.extractEnergy(1000, false);
                if (out > 0) {
                    does.add(side + " gives " + out + " FE");
                }
                int in = store.receiveEnergy(1000, false);
                if (in > 0) {
                    does.add(side + " takes " + in + " FE");
                }
            });
            return does;
        }
    }

    private static Held held(ServerLevel level, BlockPos pos) {
        Held held = new Held(new LinkedHashMap<>(), new LinkedHashMap<>(), new LinkedHashMap<>());
        List<Direction> sides = new ArrayList<>(List.of(Direction.values()));
        sides.add(null);
        for (Direction side : sides) {
            String name = side == null ? "no side" : side.getName();
            IItemHandler items = level.getCapability(Capabilities.ItemHandler.BLOCK, pos, side);
            if (items != null) {
                held.items.put(name, items);
            }
            IFluidHandler fluids = level.getCapability(Capabilities.FluidHandler.BLOCK, pos, side);
            if (fluids != null) {
                held.fluids.put(name, fluids);
            }
            IEnergyStorage power = level.getCapability(Capabilities.EnergyStorage.BLOCK, pos, side);
            if (power != null) {
                held.power.put(name, power);
            }
        }
        return held;
    }
}
