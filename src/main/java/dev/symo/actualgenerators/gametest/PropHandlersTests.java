package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.machine.IoMode;
import dev.symo.actualgenerators.machine.MachineBlockEntity;
import dev.symo.actualgenerators.machine.MachineConfigSnapshot;
import dev.symo.actualgenerators.machine.RedstoneMode;
import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.storage.CrateBlockEntity;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.network.connection.ConnectionType;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.LongSupplier;

/**
 * The doors of every block of ours, asked in random order for random amounts: what a door says it would do is what it does,
 * what went through is what there is more or less of behind it, and a save read back is the same save. The seed is fixed.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class PropHandlersTests {
    private static final String ARENA = "arena";
    private static final long SEED = 20261230L;
    private static final int STEPS = 400;
    private static final int[] AMOUNTS = {1, 1, 2, 7, 64, 65, 99, 100, 500, 9_000, Integer.MAX_VALUE};
    private static final BlockPos AT = BlocksOthersMoveTests.FROM;

    private PropHandlersTests() {
    }

    private static int amount(RandomSource random) {
        return AMOUNTS[random.nextInt(AMOUNTS.length)];
    }

    private static @Nullable Direction side(RandomSource random) {
        int side = random.nextInt(Direction.values().length + 1);
        return side == 0 ? null : Direction.values()[side - 1];
    }

    /** Every upgrade it takes, or some of them, and sometimes a grade: a slot of such a machine holds past a stack. */
    private static void fitOut(BlockEntity entity, RandomSource random) {
        if (!(entity instanceof MachineBlockEntity machine)) {
            return;
        }
        for (Item upgrade : List.of(ModItems.ENERGY_UPGRADE.get(), ModItems.SPEED_UPGRADE.get(), ModItems.OVERCLOCK_UPGRADE.get(), ModItems.STACK_UPGRADE.get())) {
            for (int slot = 0; slot < machine.upgradeInventory().getSlots(); slot++) {
                machine.upgradeInventory().insertItem(slot, new ItemStack(upgrade, 1 + random.nextInt(4)), false);
            }
        }
        if (machine.acceptsTier() && random.nextBoolean()) {
            machine.tierSlot().insertItem(0, ModItems.NETHERITE_TIER_UPGRADE.toStack(), false);
        }
    }

    /** What some slot of the door takes, a few of it, and a few things that nothing takes. */
    private static List<ItemStack> kinds(IItemHandler door, RandomSource random) {
        List<ItemStack> takes = new ArrayList<>();
        for (Item item : BuiltInRegistries.ITEM) {
            ItemStack one = new ItemStack(item);
            for (int slot = 0; slot < Math.min(4, door.getSlots()); slot++) {
                if (!one.isEmpty() && door.isItemValid(slot, one)) {
                    takes.add(one);
                    break;
                }
            }
        }
        List<ItemStack> kinds = new ArrayList<>(List.of(new ItemStack(Items.STONE), new ItemStack(Items.IRON_PICKAXE), new ItemStack(Items.COAL)));
        for (int pick = 0; pick < 5 && !takes.isEmpty(); pick++) {
            kinds.add(takes.get(random.nextInt(takes.size())));
        }
        for (ItemStack kind : List.copyOf(kinds)) {
            ItemStack named = kind.copy();
            named.set(DataComponents.CUSTOM_NAME, Component.literal("of its own"));
            kinds.add(named);
        }
        return kinds;
    }

    private static long there(IItemHandler door, ItemStack kind) {
        long there = 0;
        for (int slot = 0; slot < door.getSlots(); slot++) {
            ItemStack held = door.getStackInSlot(slot);
            there += ItemStack.isSameItemSameComponents(held, kind) ? held.getCount() : 0;
        }
        return there;
    }

    private static long all(IItemHandler door) {
        long all = 0;
        for (int slot = 0; slot < door.getSlots(); slot++) {
            all += door.getStackInSlot(slot).getCount();
        }
        return all;
    }

    /** One random call on a door for items, simulated and then in earnest; what was wrong with it, or null. */
    static @Nullable String moves(IItemHandler door, List<ItemStack> kinds, RandomSource random, int[] moved) {
        int slot = random.nextInt(door.getSlots());
        int amount = amount(random);
        long before = all(door);
        if (random.nextInt(5) < 3) {
            ItemStack given = kinds.get(random.nextInt(kinds.size())).copyWithCount(amount);
            ItemStack untouched = given.copy();
            boolean valid = door.isItemValid(slot, given);
            long had = there(door, given);
            int trial = door.insertItem(slot, given, true).getCount();
            if (all(door) != before) {
                return "a simulated insert of " + untouched + " changed what is in it";
            }
            int left = door.insertItem(slot, given, false).getCount();
            moved[0] += left < amount ? 1 : 0;
            String what = untouched + " into slot " + slot;
            return !ItemStack.matches(given, untouched) ? what + " changed the stack handed over to " + given
                    : trial != left ? what + " leaves " + trial + " when it is asked and " + left + " in earnest"
                    : left < amount && !valid ? what + " goes in, and is not valid there"
                    : there(door, untouched) - had != amount - left || all(door) - before != amount - left ? what + " took " + (amount - left) + " and holds " + (there(door, untouched) - had) + " more"
                    : left < amount && door.getStackInSlot(slot).getCount() > door.getSlotLimit(slot) ? what + " holds " + door.getStackInSlot(slot).getCount() + " of at most " + door.getSlotLimit(slot)
                    : null;
        }
        ItemStack shown = door.getStackInSlot(slot).copy();
        ItemStack trial = door.extractItem(slot, amount, true);
        if (all(door) != before) {
            return "a simulated extract of " + amount + " changed what is in it";
        }
        ItemStack out = door.extractItem(slot, amount, false);
        moved[0] += out.isEmpty() ? 0 : 1;
        String what = amount + " out of slot " + slot + " with " + shown;
        return !ItemStack.matches(trial, out) ? what + " gives " + trial + " when it is asked and " + out + " in earnest"
                : out.getCount() > amount || out.getCount() > out.getMaxStackSize() ? what + " gives " + out
                : !out.isEmpty() && !ItemStack.isSameItemSameComponents(out, shown) ? what + " gives " + out
                : before - all(door) != out.getCount() ? what + " gave " + out + " and holds " + (before - all(door)) + " less" : null;
    }

    private static long there(IFluidHandler door, @Nullable FluidStack kind) {
        long there = 0;
        for (int tank = 0; tank < door.getTanks(); tank++) {
            FluidStack held = door.getFluidInTank(tank);
            there += kind == null || FluidStack.isSameFluidSameComponents(held, kind) ? held.getAmount() : 0;
        }
        return there;
    }

    /** One random call on a door for fluids, simulated and then in earnest; what was wrong with it, or null. */
    static @Nullable String moves(IFluidHandler door, List<Fluid> fluids, RandomSource random, int[] moved) {
        int amount = amount(random);
        long before = there(door, null);
        FluidStack asked = new FluidStack(fluids.get(random.nextInt(fluids.size())), amount);
        if (random.nextBoolean()) {
            long had = there(door, asked);
            int trial = door.fill(asked, FluidAction.SIMULATE);
            boolean still = there(door, null) == before;
            int in = door.fill(asked, FluidAction.EXECUTE);
            moved[0] += in > 0 ? 1 : 0;
            String what = asked + " into it";
            return !still ? what + " changed it when it was only asked"
                    : asked.getAmount() != amount ? what + " changed what was handed over"
                    : trial != in ? what + " takes " + trial + " when it is asked and " + in + " in earnest"
                    : in < 0 || in > amount || there(door, asked) - had != in || there(door, null) - before != in ? what + " took " + in + " and holds " + (there(door, asked) - had) + " more" : null;
        }
        boolean named = random.nextBoolean();
        FluidStack trial = named ? door.drain(asked, FluidAction.SIMULATE) : door.drain(amount, FluidAction.SIMULATE);
        boolean still = there(door, null) == before;
        FluidStack out = named ? door.drain(asked, FluidAction.EXECUTE) : door.drain(amount, FluidAction.EXECUTE);
        moved[0] += out.isEmpty() ? 0 : 1;
        String what = (named ? asked.toString() : amount + " of anything") + " out of it";
        return !still ? what + " changed it when it was only asked"
                : !FluidStack.matches(trial, out) ? what + " gives " + trial + " when it is asked and " + out + " in earnest"
                : named && !out.isEmpty() && !FluidStack.isSameFluidSameComponents(out, asked) ? what + " gives " + out
                : out.getAmount() > amount || before - there(door, null) != out.getAmount() ? what + " gave " + out + " and holds " + (before - there(door, null)) + " less" : null;
    }

    /** One random call on a door for FE, simulated and then in earnest; what was wrong with it, or null. */
    static @Nullable String moves(IEnergyStorage door, LongSupplier stored, RandomSource random, int[] moved) {
        int amount = random.nextBoolean() ? amount(random) : random.nextInt(2_000_000);
        long before = stored.getAsLong();
        boolean in = random.nextBoolean();
        int trial = in ? door.receiveEnergy(amount, true) : door.extractEnergy(amount, true);
        boolean still = stored.getAsLong() == before;
        int real = in ? door.receiveEnergy(amount, false) : door.extractEnergy(amount, false);
        moved[0] += real > 0 ? 1 : 0;
        String what = amount + (in ? " FE into it" : " FE out of it");
        long by = in ? stored.getAsLong() - before : before - stored.getAsLong();
        return !still ? what + " changed it when it was only asked"
                : trial != real ? what + " are " + trial + " when it is asked and " + real + " in earnest"
                : real < 0 || real > amount || by != real ? what + " moved " + real + " and it holds " + by + " more or less"
                : real > 0 && !(in ? door.canReceive() : door.canExtract()) ? what + " moved, and it says it does not do that" : null;
    }

    static List<Fluid> fluids() {
        return BuiltInRegistries.FLUID.stream().filter(fluid -> fluid.isSource(fluid.defaultFluidState())).toList();
    }

    /** Every block of ours, by all its sides in turn. A Crate's slots show one iron in several forms and are counted in {@code PropStoresTests}. */
    @GameTest(template = ARENA, timeoutTicks = 800)
    public static void everyDoorDoesWhatItSaidInAnyOrder(GameTestHelper helper) {
        RandomSource random = RandomSource.create(SEED);
        List<Fluid> fluids = fluids();
        List<String> wrong = new ArrayList<>();
        int[] moved = new int[3];
        HolderLookup.Provider registries = helper.getLevel().registryAccess();
        BlocksOthersMoveTests.forEachOfOurs(helper, (block, name) -> {
            BlockEntity entity = helper.getBlockEntity(AT);
            fitOut(entity, random);
            BlockPos at = helper.absolutePos(AT);
            IItemHandler first = helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, at, null);
            List<ItemStack> kinds = first == null || first.getSlots() == 0 ? List.of() : kinds(first, random);
            CompoundTag saved = null;
            for (int step = 0; step < STEPS; step++) {
                if (step == STEPS / 2) {
                    // The second half with something in every slot: an output gives, and an input that is full takes no more.
                    saved = entity.saveWithFullMetadata(registries);
                    BlocksOthersMoveTests.fill(helper, AT);
                }
                Direction side = side(random);
                List<String> said = new ArrayList<>();
                IItemHandler items = helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, at, side);
                if (items != null && items.getSlots() > 0 && !kinds.isEmpty() && !(entity instanceof CrateBlockEntity)) {
                    int[] count = new int[1];
                    said.add(moves(items, kinds, random, count));
                    moved[0] += count[0];
                }
                IFluidHandler tanks = helper.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, at, side);
                if (tanks != null) {
                    int[] count = new int[1];
                    said.add(moves(tanks, fluids, random, count));
                    moved[1] += count[0];
                }
                IEnergyStorage power = helper.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK, at, side);
                if (power != null) {
                    int[] count = new int[1];
                    said.add(moves(power, entity instanceof MachineBlockEntity machine ? () -> machine.energyStorage().stored() : power::getEnergyStored, random, count));
                    moved[2] += count[0];
                }
                said.stream().filter(what -> what != null).forEach(what -> wrong.add(name + " " + side + ": " + what));
            }
            BlockEntity again = BlockEntity.loadStatic(at, entity.getBlockState(), saved, registries);
            CompoundTag twice = again == null ? new CompoundTag() : again.saveWithFullMetadata(registries);
            for (String key : saved.getAllKeys()) {
                if (!saved.get(key).equals(twice.get(key))) {
                    wrong.add(name + " saved " + key + " as " + saved.get(key) + " and once more as " + twice.get(key));
                }
            }
        }, () -> {
            ActualGenerators.LOGGER.info("[prop] doors: items moved {} times, fluids {}, FE {}", moved[0], moved[1], moved[2]);
            wrong.forEach(what -> ActualGenerators.LOGGER.info("[prop] {}", what));
            helper.assertTrue(wrong.isEmpty(), wrong.size() + " doors did something else than they said: " + wrong.stream().limit(8).toList());
            helper.assertTrue(moved[0] > 200 && moved[1] > 100 && moved[2] > 500, "the rig: moved " + Arrays.toString(moved));
        });
    }

    /**
     * What a Config Card copied off a machine and set on another of the same block, however that one points, is what a copy
     * of the second then says, through a save and through the wire; and set twice it says the same as once.
     */
    @GameTest(template = ARENA, timeoutTicks = 800)
    public static void aPasteOfACopyIsTheCopy(GameTestHelper helper) {
        RandomSource random = RandomSource.create(SEED);
        List<String> wrong = new ArrayList<>();
        int[] machines = new int[1];
        BlocksOthersMoveTests.forEachOfOurs(helper, (block, name) -> {
            if (!(helper.getBlockEntity(AT) instanceof MachineBlockEntity)) {
                return;
            }
            machines[0]++;
            for (int round = 0; round < 6; round++) {
                MachineBlockEntity machine = (MachineBlockEntity) helper.getBlockEntity(AT);
                List<Integer> sides = new ArrayList<>(machine.sideConfig().toOrdinals());
                for (int side = 0; side < sides.size() - 1; side++) {
                    sides.set(side, random.nextInt(IoMode.values().length));
                }
                sides.set(sides.size() - 1, random.nextInt(1 << 12));
                RedstoneMode mode = RedstoneMode.values()[random.nextInt(RedstoneMode.values().length)];
                // Set the way the machine's own window does it: set by a paste, a part that a paste forgets would be missing on both.
                if (machine.hasSides()) {
                    machine.takeSides(sides);
                }
                machine.setRedstoneMode(mode);
                MachineConfigSnapshot copy = MachineConfigSnapshot.copyOf(machine);
                if (machine.heedsRedstone() && copy.redstoneMode() != mode.ordinal() || machine.hasSides() && copy.sideModes().size() != sides.size()) {
                    wrong.add(name + ": set to " + mode + " and " + sides + ", the copy says " + copy);
                }
                RegistryFriendlyByteBuf wire = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess(), ConnectionType.NEOFORGE);
                MachineConfigSnapshot.STREAM_CODEC.encode(wire, copy);
                MachineConfigSnapshot sent = MachineConfigSnapshot.STREAM_CODEC.decode(wire);
                MachineConfigSnapshot saved = MachineConfigSnapshot.CODEC.encodeStart(NbtOps.INSTANCE, copy)
                        .flatMap(tag -> MachineConfigSnapshot.CODEC.parse(NbtOps.INSTANCE, tag)).getOrThrow();
                if (!sent.equals(copy) || !saved.equals(copy)) {
                    wrong.add(name + ": " + copy + " is " + sent + " over the wire and " + saved + " out of a save");
                }
                turned(helper, block, random);
                MachineBlockEntity other = (MachineBlockEntity) helper.getBlockEntity(AT);
                if (other == machine) {
                    throw new net.minecraft.gametest.framework.GameTestAssertException("the rig: the same machine again");
                }
                for (int times = 1; times <= 2; times++) {
                    saved.applyTo(other);
                    if (!MachineConfigSnapshot.copyOf(other).equals(copy)) {
                        wrong.add(name + ", set " + times + " times: " + copy + " is " + MachineConfigSnapshot.copyOf(other) + " on the next");
                    }
                }
            }
        }, () -> {
            ActualGenerators.LOGGER.info("[prop] config: {} machines", machines[0]);
            wrong.forEach(what -> ActualGenerators.LOGGER.info("[prop] {}", what));
            helper.assertTrue(wrong.isEmpty(), wrong.size() + " copies are not what was copied: " + wrong.stream().limit(8).toList());
            helper.assertTrue(machines[0] > 40, "the rig: machines looked at, " + machines[0]);
        });
    }

    /** The same block anew, pointing some way it can. */
    private static void turned(GameTestHelper helper, Block block, RandomSource random) {
        helper.setBlock(AT, net.minecraft.world.level.block.Blocks.AIR);
        BlockState state = block.defaultBlockState();
        Direction way = Direction.from2DDataValue(random.nextInt(4));
        if (state.hasProperty(HorizontalDirectionalBlock.FACING)) {
            state = state.setValue(HorizontalDirectionalBlock.FACING, way);
        } else if (state.hasProperty(BlockStateProperties.FACING)) {
            state = state.setValue(BlockStateProperties.FACING, way);
        }
        helper.setBlock(AT, state);
    }
}
