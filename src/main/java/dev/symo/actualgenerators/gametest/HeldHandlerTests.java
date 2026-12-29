package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.machine.MachineBlockEntity;
import dev.symo.actualgenerators.machine.multiblock.HatchKind;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.material.Fluids;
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
            asked[0] += held.items.size() + held.fluids.size() + held.power.size();
            helper.getLevel().destroyBlock(helper.absolutePos(at), true);
            held.stillDoes().forEach(what -> alive.add(name + " " + what));
        }, () -> {
            helper.assertTrue(asked[0] > 100, "the rig: handlers held, " + asked[0]);
            alive.forEach(what -> ActualGenerators.LOGGER.info("[held] {}", what));
            helper.assertTrue(alive.isEmpty(), alive.size() + " do something after the block is gone: " + alive.stream().limit(12).toList());
        });
    }

    /** The same of a store that stood: its front's and its hatches', once its controller is broken. The fluids and the FE leave with it. */
    @GameTest(template = "field", timeoutTicks = 400)
    public static void whatAStoreGaveOutIsDeadOnceItsControllerIsBroken(GameTestHelper helper) {
        StoreRigs.Store tank = StoreRigs.tank(helper, new BlockPos(1, 2, 2), 5).lay(HatchKind.FLUID);
        StoreRigs.Store vault = StoreRigs.vault(helper, new BlockPos(8, 2, 2), 5);
        StoreRigs.rack(helper, vault.inside(0, 0, 0), 4);
        vault.lay(HatchKind.ENERGY);
        helper.startSequence().thenExecuteAfter(40, () -> {
            tank.tank().doorFluids().fill(new FluidStack(Fluids.LAVA, 9_000), IFluidHandler.FluidAction.EXECUTE);
            vault.vault().energyStorage().setEnergy(1_000_000);
            List<String> alive = new ArrayList<>();
            for (StoreRigs.Store store : List.of(tank, vault)) {
                Map<String, Held> doors = new LinkedHashMap<>();
                for (BlockPos at : List.of(store.controllerPos(), store.crown(), store.floor())) {
                    doors.put(helper.getBlockState(at).getBlock().getName().getString(), held(helper.getLevel(), helper.absolutePos(at)));
                }
                helper.assertTrue(doors.values().stream().allMatch(held -> held.fluids.size() + held.power.size() > 0), "the rig: each of " + doors.keySet() + " has a door");
                helper.getLevel().destroyBlock(helper.absolutePos(store.controllerPos()), true);
                doors.forEach((name, held) -> held.stillDoes().forEach(what -> alive.add(name + " " + what)));
            }
            helper.assertTrue(alive.isEmpty(), alive.size() + " doors of a store go on without its controller: " + alive.stream().limit(12).toList());
        }).thenSucceed();
    }

    /** What a block hands to each side and to none. */
    private record Held(Map<String, IItemHandler> items, Map<String, IFluidHandler> fluids, Map<String, IEnergyStorage> power) {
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
