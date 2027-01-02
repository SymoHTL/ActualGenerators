package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.machine.MachineItemHandler;
import dev.symo.actualgenerators.machine.MachineTier;
import dev.symo.actualgenerators.machine.OversizedStacks;
import dev.symo.actualgenerators.machine.multiblock.HatchBlockEntity;
import dev.symo.actualgenerators.machine.multiblock.HatchDirection;
import dev.symo.actualgenerators.machine.multiblock.HatchFluidView;
import dev.symo.actualgenerators.machine.multiblock.HatchItemView;
import dev.symo.actualgenerators.machine.multiblock.HatchKind;
import dev.symo.actualgenerators.machine.multiblock.StoreDoor;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.storage.CrateBlockEntity;
import dev.symo.actualgenerators.storage.DepotStock;
import dev.symo.actualgenerators.storage.ItemFamily;
import dev.symo.actualgenerators.storage.LayeredTank;
import dev.symo.actualgenerators.storage.ShownForms;
import dev.symo.actualgenerators.storage.StoreAddOn;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.IntStream;

/**
 * The stores of ours against a plain count kept beside them: whatever goes in and out in random order and in whichever form,
 * the store holds what the count says, by every number it is asked for. The seeds are fixed.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class PropStoresTests {
    private static final String PLATFORM = "platform";
    private static final long SEED = 20261230L;
    private static final int[] AMOUNTS = {1, 1, 2, 8, 9, 10, 64, 65, 80, 81, 99, 640, 5_000, 70_000, 600_000, Integer.MAX_VALUE};
    private static final BlockPos AT = new BlockPos(2, 2, 2);

    private PropStoresTests() {
    }

    private static int amount(RandomSource random) {
        return AMOUNTS[random.nextInt(AMOUNTS.length)];
    }

    private static List<ItemStack> kinds() {
        ItemStack named = new ItemStack(Items.IRON_INGOT);
        named.set(DataComponents.CUSTOM_NAME, Component.literal("of its own"));
        ItemStack worn = new ItemStack(Items.IRON_PICKAXE);
        worn.setDamageValue(7);
        return List.of(new ItemStack(Items.IRON_NUGGET), new ItemStack(Items.IRON_INGOT), new ItemStack(Items.IRON_BLOCK),
                new ItemStack(Items.GOLD_NUGGET), new ItemStack(Items.GOLD_INGOT), new ItemStack(Items.REDSTONE), new ItemStack(Items.REDSTONE_BLOCK),
                new ItemStack(Items.DIRT), new ItemStack(Items.ENDER_PEARL), named, worn, new ItemStack(Items.IRON_PICKAXE));
    }

    private static void close(GameTestHelper helper, String name, List<String> wrong, int moved, int least) {
        ActualGenerators.LOGGER.info("[prop] {}: moved {} times, {} wrong", name, moved, wrong.size());
        wrong.stream().limit(30).forEach(what -> ActualGenerators.LOGGER.info("[prop] {}", what));
        helper.assertTrue(wrong.isEmpty(), wrong.size() + " wrong in " + name + ": " + wrong.stream().limit(6).toList());
        helper.assertTrue(moved >= least, "the rig: " + name + " moved only " + moved + " times");
    }

    // ------------------------------------------------------------------ a Crate

    /** A Crate on its own, where each form of a metal is a kind of its own: by its door, by hand, through its item and through a save. */
    @GameTest(template = PLATFORM)
    public static void aCrateHoldsWhatTheCountSays(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        RandomSource random = RandomSource.create(SEED);
        List<String> wrong = new ArrayList<>();
        int moved = 0;
        List<ItemStack> kinds = kinds();
        for (int round = 0; round < 40; round++) {
            helper.setBlock(AT, net.minecraft.world.level.block.Blocks.AIR);
            helper.setBlock(AT, ModBlocks.CRATE.get());
            CrateBlockEntity crate = EnergyBalanceTests.at(helper, AT, CrateBlockEntity.class);
            long count = 0;
            ItemFamily family = null;
            for (int step = 0; step < 60; step++) {
                IItemHandler door = StoreTests.items(helper, AT, Direction.UP);
                ItemStack kind = family != null && random.nextInt(4) > 0 ? family.forms().get(random.nextInt(family.forms().size())) : kinds.get(random.nextInt(kinds.size()));
                ItemFamily its = ItemFamily.alone(kind);
                long unit = its.unit(its.formOf(kind));
                int amount = amount(random);
                String what;
                switch (random.nextInt(6)) {
                    case 0, 1, 2 -> {
                        int slot = random.nextInt(door.getSlots());
                        boolean valid = door.isItemValid(slot, kind);
                        int trial = door.insertItem(slot, kind.copyWithCount(amount), true).getCount();
                        int left = door.insertItem(slot, kind.copyWithCount(amount), false).getCount();
                        what = amount + " " + kind + " into slot " + slot;
                        long room = CrateBlockEntity.capacityFor(its) - count;
                        long fits = !valid || family != null && !family.equals(its) ? 0 : Math.min(amount, room / unit);
                        if (trial != left || amount - left != fits) {
                            wrong.add(what + " leaves " + trial + " asked and " + left + " in earnest, and " + fits + " fit");
                        }
                        count += (amount - left) * unit;
                        family = left < amount ? its : family;
                        moved += left < amount ? 1 : 0;
                    }
                    case 3 -> {
                        int slot = random.nextInt(door.getSlots());
                        ItemStack trial = door.extractItem(slot, amount, true);
                        ItemStack out = door.extractItem(slot, amount, false);
                        what = amount + " out of slot " + slot;
                        if (!ItemStack.matches(trial, out)) {
                            wrong.add(what + " gives " + trial + " asked and " + out + " in earnest");
                        }
                        count -= out.isEmpty() ? 0 : out.getCount() * family.unit(family.formOf(out));
                        moved += out.isEmpty() ? 0 : 1;
                    }
                    case 4 -> {
                        ItemStack[] handed = {ItemStack.EMPTY};
                        crate.takeAStack(stack -> handed[0] = stack);
                        ItemStack out = handed[0];
                        what = "a stack by hand";
                        if (out.isEmpty() != (count == 0) || out.getCount() > out.getMaxStackSize()) {
                            wrong.add(what + " is " + out + " with " + count + " in it");
                        }
                        count -= out.isEmpty() ? 0 : out.getCount() * family.unit(family.formOf(out));
                    }
                    default -> {
                        what = "through its item or a save";
                        if (random.nextBoolean()) {
                            ItemStack item = new ItemStack(ModBlocks.CRATE.get());
                            item.applyComponents(crate.collectComponents());
                            CompoundTag carried = (CompoundTag) item.save(level.registryAccess());
                            ItemStack back = OversizedStacks.read(carried, level.registryAccess());
                            helper.setBlock(AT, net.minecraft.world.level.block.Blocks.AIR);
                            helper.setBlock(AT, ModBlocks.CRATE.get());
                            crate = EnergyBalanceTests.at(helper, AT, CrateBlockEntity.class);
                            crate.applyComponentsFromItemStack(back);
                        } else {
                            CompoundTag saved = crate.saveWithFullMetadata(level.registryAccess());
                            crate.loadWithComponents(saved, level.registryAccess());
                        }
                    }
                }
                family = count == 0 ? null : family;
                if (crate.count() != count || count == 0 != (crate.family() == null) || family != null && !family.equals(crate.family())) {
                    wrong.add("round " + round + " step " + step + ": after " + what + " it holds " + crate.count() + " of "
                            + (crate.family() == null ? "nothing" : crate.family().forms()) + " and not " + count + " of " + (family == null ? "nothing" : family.forms()));
                    break;
                }
                IItemHandler now = StoreTests.items(helper, AT, Direction.UP);
                ItemStack shown = now.getStackInSlot(0);
                if (count > 0 && (shown.getCount() != count / family.unit(family.main()) || shown.getCount() > now.getSlotLimit(0))) {
                    wrong.add("round " + round + " step " + step + ": it shows " + shown + " of at most " + now.getSlotLimit(0) + " with " + count + " in it");
                }
            }
        }
        helper.setBlock(AT, net.minecraft.world.level.block.Blocks.AIR);
        close(helper, "a Crate", wrong, moved, 500);
        helper.succeed();
    }

    // ------------------------------------------------------------------ a Depot

    /** Everything a Depot says about itself after every step: the count, the Crates, the slots, the trial. */
    @GameTest(template = "field", timeoutTicks = 200)
    public static void aDepotHoldsWhatTheCountSays(GameTestHelper helper) {
        aDepotHoldsWhatTheCountSays(helper, false);
    }

    /** The same with the forms of a metal as one kind, and another form chosen for what the slots show every now and then. */
    @GameTest(template = "field", timeoutTicks = 200)
    public static void aCompressingDepotHoldsWhatTheCountSays(GameTestHelper helper) {
        aDepotHoldsWhatTheCountSays(helper, true);
    }

    private static void aDepotHoldsWhatTheCountSays(GameTestHelper helper, boolean compresses) {
        StoreRigs.Store rig = StoreRigs.depot(helper, new BlockPos(8, 2, 8), 5);
        if (compresses) {
            rig.with(StoreAddOn.COMPRESSION);
        }
        List<CrateBlockEntity> crates = new ArrayList<>();
        for (int index = 0; index < 5; index++) {
            crates.add(StoreRigs.crate(helper, rig.inside(index % 3, index / 3, 0), ItemStack.EMPTY, 0));
        }
        rig.lay(HatchKind.ITEM);
        helper.startSequence().thenExecuteAfter(5, () -> {
            RandomSource random = RandomSource.create(SEED);
            List<String> wrong = new ArrayList<>();
            int moved = 0;
            ServerLevel level = helper.getLevel();
            DepotStock stock = rig.depot().stock();
            helper.assertValueEqual(stock.compresses(), compresses, "the rig: the forms of a metal are one kind");
            Function<ItemStack, ItemFamily> familyOf = stack -> compresses ? ItemFamily.of(level, stack) : ItemFamily.alone(stack);
            List<ItemStack> kinds = kinds();
            Map<ItemFamily, Long> count = new LinkedHashMap<>();
            IItemHandler in = StoreTests.items(helper, rig.crown(), Direction.UP);
            IItemHandler out = StoreTests.items(helper, rig.floor(), Direction.EAST);
            for (int step = 0; step < 4_000 && wrong.size() < 10; step++) {
                if (step % 50 == 0) {
                    HatchBlockEntity hatch = rig.hatch(random.nextBoolean() ? rig.floor() : rig.crown());
                    hatch.filter().setStackInSlot(0, random.nextInt(3) == 0 ? ItemStack.EMPTY
                            : StoreRigs.only(kinds.get(random.nextInt(kinds.size())).copyWithCount(1)));
                    in = StoreTests.items(helper, rig.crown(), Direction.UP);
                    out = StoreTests.items(helper, rig.floor(), Direction.EAST);
                }
                ItemStack kind = kinds.get(random.nextInt(kinds.size()));
                ItemFamily its = familyOf.apply(kind);
                int amount = amount(random);
                if (step % 20 == 0 && its.forms().size() > 1) {
                    rig.depot().showAs(its, random.nextInt(its.forms().size() + 1) - 1);
                }
                String what;
                if (random.nextInt(20) < 9) {
                    boolean plain = random.nextBoolean();
                    IItemHandler door = plain ? stock : in;
                    if (door.getSlots() == 0) {
                        continue;
                    }
                    int slot = random.nextInt(door.getSlots());
                    what = amount + " " + kind + " into slot " + slot + (plain ? " of the stock" : " of the hatch");
                    StoreDoor.Trial<ItemStack> trial = stock.trial();
                    int may = trial == null ? 0 : trial.put(kind, amount);
                    int asked = amount - door.insertItem(slot, kind.copyWithCount(amount), true).getCount();
                    int went = amount - door.insertItem(slot, kind.copyWithCount(amount), false).getCount();
                    if (asked > went || went > may || went > 0 && went != may) {
                        wrong.add("step " + step + ": " + what + " is " + asked + " asked, " + went + " in earnest and " + may + " tried");
                    }
                    count.merge(its, went * its.unit(its.formOf(kind)), Long::sum);
                    moved += went > 0 ? 1 : 0;
                } else {
                    boolean plain = random.nextBoolean();
                    IItemHandler door = plain ? stock : out;
                    if (door.getSlots() == 0) {
                        continue;
                    }
                    int slot = random.nextInt(door.getSlots());
                    ItemStack shown = door.getStackInSlot(slot).copy();
                    ItemStack asked = door.extractItem(slot, amount, true);
                    ItemStack went = door.extractItem(slot, amount, false);
                    what = amount + " out of slot " + slot + " with " + shown + (plain ? " of the stock" : " of the hatch");
                    // A slot of a kind that is shown in all its forms gives its form while there is enough of the kind, listed there or not.
                    long there = went.isEmpty() ? 0 : count.getOrDefault(familyOf.apply(went), 0L) / familyOf.apply(went).unit(familyOf.apply(went).formOf(went));
                    if (!ItemStack.matches(asked, went) || went.getCount() != Math.min(there, Math.min(amount, went.getMaxStackSize()))
                            || !shown.isEmpty() && amount > 0 && !ItemStack.isSameItemSameComponents(shown, went)
                            || shown.isEmpty() && !went.isEmpty() && rig.depot().stock().holdingOf(went).shownAs() != ShownForms.ALL) {
                        wrong.add("step " + step + ": " + what + " gives " + asked + " asked and " + went + " in earnest");
                    }
                    if (!went.isEmpty()) {
                        ItemFamily gone = familyOf.apply(went);
                        count.merge(gone, -went.getCount() * gone.unit(gone.formOf(went)), Long::sum);
                        moved++;
                    }
                }
                count.values().removeIf(units -> units == 0);
                String after = "step " + step + ", after " + what + ": ";
                long all = 0;
                for (Map.Entry<ItemFamily, Long> entry : count.entrySet()) {
                    ItemFamily family = entry.getKey();
                    long inCrates = crates.stream().filter(crate -> family.equals(crate.family())).mapToLong(CrateBlockEntity::count).sum();
                    if (inCrates != entry.getValue()) {
                        wrong.add(after + inCrates + " of " + family.forms().getFirst() + " lie in the Crates and not " + entry.getValue());
                    }
                    for (int form = 0; form < family.forms().size(); form++) {
                        if (stock.held(family.forms().get(form)) != entry.getValue() / family.unit(form)) {
                            wrong.add(after + "it says it holds " + stock.held(family.forms().get(form)) + " " + family.forms().get(form) + " with " + entry.getValue());
                        }
                    }
                    all += entry.getValue() / family.unit(family.main());
                }
                long filled = crates.stream().filter(crate -> !crate.isEmpty()).count();
                if (stock.items() != all || stock.emptyCrates() != crates.size() - filled || stock.crateCount() != crates.size()) {
                    wrong.add(after + "it says " + stock.items() + " items and " + stock.emptyCrates() + " empty Crates, and there are " + all + " and " + (crates.size() - filled));
                }
                int permille = stock.fillPermille();
                if (permille < 0 || permille > 1_000 || permille == 0 != count.isEmpty()) {
                    wrong.add(after + "it is " + permille + " thousandths full");
                }
                for (ItemStack thing : kinds) {
                    int lets = IntStream.range(0, stock.getSlots()).filter(slot -> stock.isItemValid(slot, thing)).findFirst().orElse(-1);
                    if (lets >= 0 && stock.slotFor(thing) != lets) {
                        wrong.add(after + thing + " goes into slot " + lets + " and it says " + stock.slotFor(thing));
                    }
                }
                Map<ItemFamily, Long> listed = new LinkedHashMap<>();
                for (int slot = 0; slot < stock.getSlots(); slot++) {
                    ItemStack shown = stock.getStackInSlot(slot);
                    if (shown.getCount() > stock.getSlotLimit(slot)) {
                        wrong.add(after + "slot " + slot + " shows " + shown + " of at most " + stock.getSlotLimit(slot));
                    }
                    if (!shown.isEmpty()) {
                        ItemFamily family = familyOf.apply(shown);
                        listed.merge(family, shown.getCount() * family.unit(family.formOf(shown)), Long::sum);
                    }
                }
                count.forEach((family, there) -> {
                    int form = stock.holdingOf(family.forms().getFirst()).shownAs();
                    long whole = form == ShownForms.ALL ? there : there - there % family.unit(form);
                    if (listed.getOrDefault(family, 0L) != whole) {
                        wrong.add(after + "its slots list " + listed.get(family) + " of " + family.forms().getFirst() + " shown as " + form + ", with " + there + " there");
                    }
                });
            }
            close(helper, compresses ? "a Depot that compresses" : "a Depot", wrong, moved, compresses ? 500 : 700);
        }).thenSucceed();
    }

    // ------------------------------------------------------------------ a tank

    /** The fluids of a tank by all its doors, the whole of it and the one that shows a single fluid, and through a save. */
    @GameTest(template = PLATFORM)
    public static void aTankHoldsWhatTheCountSays(GameTestHelper helper) {
        HolderLookup.Provider registries = helper.getLevel().registryAccess();
        RandomSource random = RandomSource.create(SEED);
        List<Fluid> fluids = PropHandlersTests.fluids();
        List<String> wrong = new ArrayList<>();
        int moved = 0;
        for (int round = 0; round < 60 && wrong.size() < 10; round++) {
            long capacity = List.of(1_000L, 64_000L, 3_000_000_000L, 40_000_000_000L, Long.MAX_VALUE).get(random.nextInt(5));
            int most = 1 + random.nextInt(4);
            LayeredTank tank = new LayeredTank(() -> capacity, () -> most, () -> {
            });
            Map<Fluid, Long> count = new LinkedHashMap<>();
            for (int step = 0; step < 120 && wrong.size() < 10; step++) {
                FluidStack kind = new FluidStack(fluids.get(random.nextInt(Math.min(6, fluids.size()))), amount(random));
                IFluidHandler door = random.nextBoolean() ? tank : tank.only(new FluidStack(fluids.get(random.nextInt(Math.min(6, fluids.size()))), 1));
                String what;
                if (random.nextInt(9) < 5) {
                    int trial = tank.trial().put(kind, kind.getAmount());
                    int asked = door.fill(kind, FluidAction.SIMULATE);
                    int went = door.fill(kind, FluidAction.EXECUTE);
                    what = kind + " in";
                    if (asked != went || went != 0 && went != trial || door == tank && went != trial) {
                        wrong.add("step " + step + ": " + what + " is " + asked + " asked, " + went + " in earnest and " + trial + " tried");
                    }
                    count.merge(kind.getFluid(), (long) went, Long::sum);
                    moved += went > 0 ? 1 : 0;
                } else {
                    boolean named = random.nextBoolean();
                    FluidStack asked = named ? door.drain(kind, FluidAction.SIMULATE) : door.drain(kind.getAmount(), FluidAction.SIMULATE);
                    FluidStack went = named ? door.drain(kind, FluidAction.EXECUTE) : door.drain(kind.getAmount(), FluidAction.EXECUTE);
                    what = kind + (named ? " out" : " of anything out");
                    if (!FluidStack.matches(asked, went)) {
                        wrong.add("step " + step + ": " + what + " is " + asked + " asked and " + went + " in earnest");
                    }
                    count.merge(went.getFluid(), (long) -went.getAmount(), Long::sum);
                    moved += went.isEmpty() ? 0 : 1;
                }
                count.values().removeIf(amount -> amount == 0);
                if (random.nextInt(10) == 0) {
                    ListTag saved = tank.save(registries);
                    tank.load(saved, registries);
                    if (!tank.save(registries).equals(saved)) {
                        wrong.add("a save read back is another one: " + saved + " and " + tank.save(registries));
                    }
                }
                Map<Fluid, Long> holds = new LinkedHashMap<>();
                tank.layers().forEach(layer -> holds.merge(layer.fluid().getFluid(), layer.amount(), Long::sum));
                if (!holds.equals(count) || tank.stored() > capacity || tank.layers().size() > most || tank.layers().size() != count.size()) {
                    wrong.add("round " + round + " step " + step + ": after " + what + " it holds " + holds + " and not " + count);
                }
                for (int at = 0; at < tank.getTanks(); at++) {
                    if (tank.getFluidInTank(at).getAmount() > tank.getTankCapacity(at)) {
                        wrong.add("tank " + at + " shows " + tank.getFluidInTank(at) + " of at most " + tank.getTankCapacity(at));
                    }
                }
            }
        }
        close(helper, "a tank", wrong, moved, 2_000);
        helper.succeed();
    }

    // ------------------------------------------------------------------ slots of a machine and of its hatches

    private static List<ItemStack> some(List<ItemStack> kinds, RandomSource random, int most, int count) {
        List<ItemStack> some = new ArrayList<>();
        for (int index = 1 + random.nextInt(most); index > 0; index--) {
            ItemStack kind = kinds.get(random.nextInt(kinds.size()));
            some.add(kind.copyWithCount(1 + random.nextInt(count)));
        }
        return some;
    }

    /** Whether all of a list goes in is asked before what yields it is gone, and then it goes in: no more and no less is promised. */
    @GameTest(template = PLATFORM)
    public static void slotsTakeAllTheySaidTheyWould(GameTestHelper helper) {
        RandomSource random = RandomSource.create(SEED);
        HolderLookup.Provider registries = helper.getLevel().registryAccess();
        List<ItemStack> kinds = kinds();
        List<String> wrong = new ArrayList<>();
        int[] said = new int[2];
        for (int round = 0; round < 6_000 && wrong.size() < 10; round++) {
            int limit = List.of(64, 64, 100, 512, 8_192).get(random.nextInt(5));
            MachineItemHandler slots = new MachineItemHandler(1 + random.nextInt(5), () -> limit, () -> {
            });
            for (ItemStack there : some(kinds, random, 4, limit)) {
                slots.insertItem(random.nextInt(slots.getSlots()), there, false);
            }
            CompoundTag saved = slots.serializeNBT(registries);
            MachineItemHandler again = new MachineItemHandler(1, () -> limit, () -> {
            });
            again.deserializeNBT(registries, saved);
            for (int slot = 0; slot < slots.getSlots(); slot++) {
                if (again.getSlots() != slots.getSlots() || !ItemStack.matches(slots.getStackInSlot(slot), again.getStackInSlot(slot))) {
                    wrong.add("a save read back holds " + again.getStackInSlot(slot) + " and not " + slots.getStackInSlot(slot));
                }
            }
            List<ItemStack> incoming = some(kinds, random, 4, random.nextBoolean() ? 64 : limit);
            boolean all = slots.takesAll(incoming);
            String before = saved.toString();
            boolean went = true;
            for (ItemStack stack : incoming) {
                went &= ItemHandlerHelper.insertItemStacked(slots, stack.copy(), false).isEmpty();
            }
            said[all ? 1 : 0]++;
            if (all != went) {
                wrong.add(incoming + " into " + before + " (at most " + limit + "): said " + all + ", and it " + (went ? "went in" : "did not"));
            }
        }
        close(helper, "slots", wrong, Math.min(said[0], said[1]), 300);
        helper.succeed();
    }

    /** The hatches of a shell as one inventory: so many lots of results as there is said to be room for are laid with nothing left over, and not one more. */
    @GameTest(template = PLATFORM)
    public static void hatchesHaveTheRoomTheySay(GameTestHelper helper) {
        RandomSource random = RandomSource.create(SEED);
        List<ItemStack> kinds = kinds();
        List<HatchBlockEntity> hatches = new ArrayList<>();
        for (int index = 0; index < 3; index++) {
            BlockPos pos = new BlockPos(1 + index, 2, 1);
            Block hatch = ModBlocks.hatch(HatchKind.ITEM, HatchDirection.OUTPUT, index == 0 ? MachineTier.IRON : MachineTier.NONE).get();
            helper.setBlock(pos, hatch);
            hatches.add(EnergyBalanceTests.at(helper, pos, HatchBlockEntity.class));
        }
        List<String> wrong = new ArrayList<>();
        int[] rooms = new int[3];
        for (int round = 0; round < 3_000 && wrong.size() < 10; round++) {
            List<HatchBlockEntity> some = hatches.subList(0, 1 + random.nextInt(3));
            HatchItemView view = new HatchItemView(some);
            int full = random.nextInt(4);
            for (HatchBlockEntity hatch : some) {
                hatch.filter().setStackInSlot(0, random.nextInt(4) == 0 ? StoreRigs.only(kinds.get(random.nextInt(kinds.size())).copyWithCount(1)) : ItemStack.EMPTY);
                for (int slot = 0; slot < hatch.items().getSlots(); slot++) {
                    ItemStack kind = kinds.get(random.nextInt(kinds.size()));
                    hatch.items().setStackInSlot(slot, random.nextInt(4) < full
                            ? kind.copyWithCount(1 + random.nextInt(kind.isStackable() ? hatch.items().getSlotLimit(slot) : 1)) : ItemStack.EMPTY);
                }
            }
            List<ItemStack> results = some(kinds, random, 3, 40);
            int upTo = 1 + random.nextInt(random.nextBoolean() ? 8 : 200);
            int room = view.roomFor(results, upTo);
            long before = view.count();
            boolean oneMore = fits(view, some, results, room + 1);
            boolean fits = lay(view, results, room);
            rooms[room == 0 ? 0 : room == upTo ? 2 : 1]++;
            if (!fits || oneMore && room < upTo || room > upTo) {
                wrong.add("round " + round + ": " + results + " " + upTo + " times into " + before + " items in " + some.size() + " hatches is said to go " + room
                        + " times, and " + (fits ? "one more goes" : "does not"));
            }
        }
        for (int index = 0; index < 3; index++) {
            hatches.get(index).items().deserializeNBT(helper.getLevel().registryAccess(), new CompoundTag());
        }
        close(helper, "hatches with room for " + Arrays.toString(rooms), wrong, Math.min(rooms[0], Math.min(rooms[1], rooms[2])), 100);
        helper.succeed();
    }

    /** Lays so many lots; whether nothing was left over. */
    private static boolean lay(HatchItemView view, List<ItemStack> results, int times) {
        for (ItemStack result : results) {
            if (times > 0 && !view.lay(result.copyWithCount(result.getCount() * times)).isEmpty()) {
                return false;
            }
        }
        return true;
    }

    /** The same, and what was laid is taken out again. */
    private static boolean fits(HatchItemView view, List<HatchBlockEntity> hatches, List<ItemStack> results, int times) {
        List<List<ItemStack>> before = new ArrayList<>();
        for (HatchBlockEntity hatch : hatches) {
            List<ItemStack> held = new ArrayList<>();
            for (int slot = 0; slot < hatch.items().getSlots(); slot++) {
                held.add(hatch.items().getStackInSlot(slot).copy());
            }
            before.add(held);
        }
        boolean fits = lay(view, results, times);
        for (int hatch = 0; hatch < hatches.size(); hatch++) {
            for (int slot = 0; slot < before.get(hatch).size(); slot++) {
                hatches.get(hatch).items().setStackInSlot(slot, before.get(hatch).get(slot));
            }
        }
        return fits;
    }

    /** The tanks of a shell as one: what they say they take or give is what they do. */
    @GameTest(template = PLATFORM)
    public static void tanksOfAShellDoWhatTheySaid(GameTestHelper helper) {
        RandomSource random = RandomSource.create(SEED);
        List<HatchBlockEntity> hatches = new ArrayList<>();
        for (int index = 0; index < 3; index++) {
            BlockPos pos = new BlockPos(1 + index, 2, 1);
            helper.setBlock(pos, ModBlocks.hatch(HatchKind.FLUID, HatchDirection.INPUT, index == 0 ? MachineTier.IRON : MachineTier.NONE).get());
            hatches.add(EnergyBalanceTests.at(helper, pos, HatchBlockEntity.class));
        }
        List<Fluid> fluids = PropHandlersTests.fluids().subList(0, 3);
        HatchFluidView view = new HatchFluidView(hatches);
        List<String> wrong = new ArrayList<>();
        int[] moved = new int[1];
        for (int step = 0; step < 4_000 && wrong.size() < 10; step++) {
            @Nullable String said = PropHandlersTests.moves(view, fluids, random, moved);
            if (said != null) {
                wrong.add("step " + step + ": " + said);
            }
        }
        hatches.forEach(hatch -> hatch.tank().setFluid(FluidStack.EMPTY));
        close(helper, "tanks of a shell", wrong, moved[0], 1_000);
        helper.succeed();
    }
}
