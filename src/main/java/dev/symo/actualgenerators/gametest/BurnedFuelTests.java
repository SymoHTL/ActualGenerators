package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.generator.CorrosionCellBlockEntity;
import dev.symo.actualgenerators.generator.EnchantmentCombustorBlockEntity;
import dev.symo.actualgenerators.machine.MachineBlockEntity;
import dev.symo.actualgenerators.machine.MachineEnergyStorage;
import dev.symo.actualgenerators.machine.OversizedStacks;
import dev.symo.actualgenerators.registry.ModBlocks;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * A generator that uses something up pays the whole of it, however little of its power is drawn: with room in the
 * buffer for a part of a tick, a part of a tick is burned. The Annihilation Furnace owes what it could not pay
 * ({@code AnnihilationFurnaceTests}); the Geothermal Tap draws no more heat than there is room for.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class BurnedFuelTests {
    private static final String TOWER = "tower";
    private static final BlockPos AT = new BlockPos(2, 1, 2);
    /** Longer than any of them takes for one load, and four times that for the slow consumer. */
    private static final int LONG_ENOUGH = 1_500;

    private BurnedFuelTests() {
    }

    @GameTest(template = TOWER)
    public static void aSlowConsumerGetsAllOfTheCopper(GameTestHelper helper) {
        paysAllOfIt(helper, ModBlocks.CORROSION_CELL.get(), 1_200, () -> EnergyBalanceTests.at(helper, AT, CorrosionCellBlockEntity.class)
                .inputHandler().insertItem(0, new ItemStack(Items.COPPER_BLOCK), false));
    }

    @GameTest(template = TOWER)
    public static void aSlowConsumerGetsAllOfTheEnchantment(GameTestHelper helper) {
        paysAllOfIt(helper, ModBlocks.ENCHANTMENT_COMBUSTOR.get(), 1_000, () -> EnergyBalanceTests.at(helper, AT, EnchantmentCombustorBlockEntity.class)
                .inputHandler().insertItem(0, EnergyBalanceTests.book(helper, Enchantments.SHARPNESS, 1), false));
    }

    @GameTest(template = TOWER)
    public static void aSlowConsumerGetsAllOfTheLight(GameTestHelper helper) {
        paysAllOfIt(helper, ModBlocks.PHOTOVORE.get(), 200, () -> helper.setBlock(AT.above(2), Blocks.GLOWSTONE));
    }

    /**
     * A break hands back what nothing was paid for yet: of a book half burned the other half of its levels, of a batch of copper the
     * blocks that are not through. It all came back whole, however far it was, and one book paid for as long as somebody broke the machine.
     */
    @GameTest(template = TOWER)
    public static void whatAGeneratorIsBrokenOverIsNotPaidTwice(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        var sharpness = helper.getLevel().registryAccess().registryOrThrow(Registries.ENCHANTMENT);
        for (boolean book : new boolean[] {true, false}) {
            for (int percent : new int[] {0, 25, 50, 99, 100}) {
                ItemStack in = new ItemStack(book ? Items.ENCHANTED_BOOK : Items.DIAMOND_SWORD);
                in.enchant(sharpness.getHolderOrThrow(Enchantments.SHARPNESS), 5);
                in.enchant(sharpness.getHolderOrThrow(Enchantments.UNBREAKING), 3);
                in.set(DataComponents.CUSTOM_NAME, Component.literal("Kept"));
                List<ItemStack> back = brokenAt(helper, ModBlocks.ENCHANTMENT_COMBUSTOR.get(), in, percent);
                int left = 8 * (100 - percent) / 100;
                String how = in.getItem() + " broken over at " + percent + " percent";
                if (back.size() != 1 || EnchantmentCombustorBlockEntity.totalEnchantmentLevels(back.getFirst()) != left) {
                    wrong.add(how + " came back as " + back + " with "
                            + back.stream().map(EnchantmentCombustorBlockEntity::totalEnchantmentLevels).toList() + " of its 8 levels, not " + left);
                } else if (!back.getFirst().is(left == 0 && book ? Items.BOOK : in.getItem()) || !back.getFirst().getHoverName().getString().equals("Kept")) {
                    wrong.add(how + " came back as " + back.getFirst() + ", " + back.getFirst().getHoverName().getString());
                }
            }
        }
        for (int percent : new int[] {0, 25, 50, 99, 100}) {
            List<ItemStack> back = brokenAt(helper, ModBlocks.CORROSION_CELL.get(), new ItemStack(Items.COPPER_BLOCK, 9), percent);
            int through = Math.ceilDiv(9 * percent, 100);
            int as = back.stream().filter(stack -> stack.is(Items.COPPER_BLOCK)).mapToInt(ItemStack::getCount).sum();
            int on = back.stream().filter(stack -> stack.is(Items.EXPOSED_COPPER)).mapToInt(ItemStack::getCount).sum();
            if (on != through || as != 9 - through) {
                wrong.add("9 blocks of copper broken over at " + percent + " percent came back as " + back + ", not " + through + " of them a stage on");
            }
        }
        helper.assertTrue(wrong.isEmpty(), String.join("; ", wrong));
        helper.succeed();
    }

    /** What a generator hands over that is broken with this in work, so far on: loaded from a save, as the world loads it. */
    private static List<ItemStack> brokenAt(GameTestHelper helper, Block generator, ItemStack working, int percent) {
        helper.setBlock(AT, Blocks.AIR);
        helper.setBlock(AT, generator);
        MachineBlockEntity machine = EnergyBalanceTests.at(helper, AT, MachineBlockEntity.class);
        CompoundTag saved = machine.saveWithoutMetadata(helper.getLevel().registryAccess());
        saved.put("Processing", OversizedStacks.write(working, helper.getLevel().registryAccess()));
        saved.putInt("Progress", MachineBlockEntity.WHOLE_OPERATION / 100 * percent);
        machine.loadWithComponents(saved, helper.getLevel().registryAccess());
        return MachineBlockEntity.takeOut(helper.getLevel(), helper.absolutePos(AT));
    }

    /**
     * One load of fuel three times: once with every FE drawn at once, and twice behind a full buffer that somebody draws
     * from, a quarter of the machine's pace and nearly all of it.
     *
     * @param ticks what one load takes it
     */
    private static void paysAllOfIt(GameTestHelper helper, Block generator, int ticks, Runnable load) {
        long[] whole = new long[1];
        helper.startSequence()
                .thenExecute(() -> {
                    helper.setBlock(AT, generator);
                    load.run();
                })
                .thenExecuteAfter(2, () -> {
                    whole[0] = drawn(helper, LONG_ENOUGH, Long.MAX_VALUE);
                    helper.assertTrue(whole[0] > ticks, "the rig: one load made " + whole[0] + " FE");
                    behindAFullBuffer(helper, generator, load);
                })
                .thenExecuteAfter(2, () -> {
                    paidSlowly(helper, whole[0], ticks, 25);
                    behindAFullBuffer(helper, generator, load);
                })
                // Its last tick is a small rest here, and was paid in full: 1.98 times the worth of an item a config burns in one tick.
                .thenExecuteAfter(2, () -> paidSlowly(helper, whole[0], ticks, 93))
                .thenSucceed();
    }

    private static void behindAFullBuffer(GameTestHelper helper, Block generator, Runnable load) {
        helper.setBlock(AT, Blocks.AIR);
        helper.setBlock(AT, generator);
        MachineEnergyStorage buffer = buffer(helper);
        buffer.setEnergy(buffer.capacity());
        load.run();
    }

    private static void paidSlowly(GameTestHelper helper, long whole, int ticks, int percent) {
        long pace = whole / ticks;
        long full = buffer(helper).stored();
        long slowly = drawn(helper, 5 * LONG_ENOUGH, Math.max(1, pace * percent / 100)) - full;
        helper.assertTrue(slowly >= whole - pace / 8 && slowly <= whole + pace / 8,
                "a load worth " + whole + " FE paid " + slowly + " FE to somebody who drew " + percent + " percent of its pace, " + pace + " FE a tick");
    }

    /** What came out of it, with what still lies in its buffer at the end. */
    private static long drawn(GameTestHelper helper, int ticks, long aTick) {
        long[] drawn = new long[1];
        Hurried.tick(helper.getLevel(), helper.absolutePos(AT), ticks, () -> {
            MachineEnergyStorage buffer = buffer(helper);
            drawn[0] += buffer.consume(Math.min(aTick, buffer.stored()));
        });
        return drawn[0] + buffer(helper).stored();
    }

    private static MachineEnergyStorage buffer(GameTestHelper helper) {
        return EnergyBalanceTests.at(helper, AT, MachineBlockEntity.class).energyStorage();
    }
}
