package dev.symo.actualgenerators.gametest;

import com.brandon3055.draconicevolution.blocks.tileentity.TileFusionCraftingCore;
import com.brandon3055.draconicevolution.blocks.tileentity.TileFusionCraftingInjector;
import com.mojang.logging.LogUtils;
import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.logistics.PadChannel;
import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.machine.TransferKind;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import static dev.symo.actualgenerators.gametest.CompatTests.block;
import static dev.symo.actualgenerators.gametest.CompatTests.item;
import static dev.symo.actualgenerators.gametest.CompatTests.padOn;
import static dev.symo.actualgenerators.gametest.CompatTests.place;
import static dev.symo.actualgenerators.gametest.LogicPadTests.ITEMS;
import static dev.symo.actualgenerators.gametest.LogicPadTests.SOURCE;
import static dev.symo.actualgenerators.gametest.LogicPadTests.SOURCE_PAD;
import static dev.symo.actualgenerators.gametest.LogicPadTests.face;

/**
 * An AE2 pattern into Draconic Evolution's fusion crafting (Symo, 2026-12-23: "i made a draconic
 * evolution crafting setup, 1 network, 21 pads, 18 on injectors with prio -1 and keep 1 item in and
 * energy in, then in the fusion crafter keep 1 and prio 0 but Ae2 doesnt push into it"). No code of ours
 * names that mod: this is the rule of {@link PatternAltarTests} on its real blocks (2026-12-24: "it has
 * to work for everything not just this one thing i tested with").
 * Registered by {@link CompatTests}, so it runs with {@code -Pcompat} only.
 */
@PrefixGameTestTemplate(false)
public final class DraconicEvolutionTests {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String FIELD = "field";
    private static final BlockPos CORE = new BlockPos(7, 6, 9);
    /** Five injectors on either side of the core, three blocks off: where they stand beside its line, up and along. */
    private static final int[][] BESIDE = {{0, 0}, {1, 0}, {-1, 0}, {0, 1}, {0, -1}};

    private DraconicEvolutionTests() {
    }

    /**
     * His setup with ten injectors for his eighteen, and the mod's own recipe for a Draconium
     * Chest: a chest on the core, five furnaces, two cores, two crafting tables and a block of
     * draconium round it. No Keep on any pad, the core's at priority 0 and the injectors' at -1.
     * The provider's pattern goes in, an item an injector and the chest on the core; a second one
     * waits. A signal starts the craft and it finishes. While its chest lies in the core the next
     * pattern waits; taken out, it goes in, now with the Keep 1 he had on every pad.
     */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = FIELD, timeoutTicks = 2400)
    public static void anAe2PatternGoesIntoAFusionCoreAndItsInjectors(GameTestHelper helper) {
        List<BlockPos> injectors = new ArrayList<>();
        List<PadFace> pads = new ArrayList<>();
        Item made = item("draconicevolution:draconium_chest");
        List<ItemStack> recipe = List.of(new ItemStack(Items.CHEST), new ItemStack(Items.FURNACE, 5),
                new ItemStack(item("draconicevolution:draconium_core"), 2), new ItemStack(Items.CRAFTING_TABLE, 2),
                new ItemStack(item("draconicevolution:draconium_block")));
        long[] startedAt = new long[1];
        helper.startSequence()
                .thenExecute(() -> {
                    place(helper, SOURCE, "ae2:pattern_provider", Direction.SOUTH);
                    place(helper, SOURCE.north(), "ae2:creative_energy_cell", Direction.SOUTH);
                    helper.setBlock(CORE, block("draconicevolution:crafting_core"));
                    for (Direction side : List.of(Direction.WEST, Direction.EAST)) {
                        for (int[] beside : BESIDE) {
                            BlockPos injector = CORE.relative(side, 3).offset(0, beside[0], beside[1]);
                            helper.setBlock(injector, block("draconicevolution:basic_crafting_injector").defaultBlockState()
                                    .setValue(BlockStateProperties.FACING, side.getOpposite()));
                            injectors.add(injector);
                            pads.add(padOn(helper, injector, side));
                        }
                    }
                    pads.add(padOn(helper, CORE, Direction.UP));
                    LogicPadTests.pad(helper, SOURCE_PAD, Direction.NORTH);
                    List<PadFace> all = new ArrayList<>(List.of(face(helper, SOURCE_PAD)));
                    all.addAll(pads);
                    LogicPadTests.linkAll(helper, all.toArray(PadFace[]::new));
                    LogicPadTests.carry(helper, ITEMS, TransferKind.ITEM);
                    PadChannel door = face(helper, SOURCE_PAD).link(ITEMS, TransferKind.ITEM);
                    door.setRole(false, false);
                    door.setPush(true);
                    for (PadFace pad : pads) {
                        PadChannel link = pad.link(ITEMS, TransferKind.ITEM);
                        link.setRole(true, false);
                        link.setPriority(pad == pads.getLast() ? 0 : -1);
                    }
                })
                .thenIdle(80)
                .thenExecute(() -> {
                    helper.assertTrue(face(helper, SOURCE_PAD).inReach() && pads.stream().allMatch(PadFace::inReach),
                            "the rig: every pad is in the network's reach");
                    Object provider = CompatTests.providerAt(helper, SOURCE);
                    helper.assertTrue(CompatTests.pushAPattern(helper, provider, CompatTests.ae2Stacks(recipe)),
                            "the provider's pattern goes into the fusion setup: " + CompatTests.stateOf(provider) + ", " + laid(helper, injectors));
                    assertLaid(helper, injectors, recipe);
                    helper.assertFalse(CompatTests.pushAPattern(helper, provider, CompatTests.ae2Stacks(recipe)),
                            "a second waits while the first lies there: " + laid(helper, injectors));
                    assertLaid(helper, injectors, recipe);
                    helper.assertValueEqual(core(helper).getInjectors().size(), injectors.size(), "the rig: injectors the core knows");
                    helper.setBlock(CORE.south(), Blocks.REDSTONE_BLOCK);
                    startedAt[0] = helper.getTick();
                })
                .thenWaitUntil(() -> {
                    power(helper, injectors);
                    helper.assertTrue(core(helper).getOutputStack().is(made), "the craft finishes: "
                            + core(helper).getFusionState() + ", " + laid(helper, injectors));
                })
                .thenExecute(() -> {
                    helper.setBlock(CORE.south(), Blocks.AIR);
                    LOGGER.info("[compat] an ae2 pattern of {} items into a fusion core and {} injectors: laid whole, crafted in {} ticks",
                            recipe.stream().mapToInt(ItemStack::getCount).sum(), injectors.size(), helper.getTick() - startedAt[0]);
                    Object provider = CompatTests.providerAt(helper, SOURCE);
                    pads.forEach(pad -> pad.link(ITEMS, TransferKind.ITEM).setKeep(1));
                    helper.assertFalse(CompatTests.pushAPattern(helper, provider, CompatTests.ae2Stacks(recipe)),
                            "the next waits while the made chest lies in the core: " + laid(helper, injectors));
                    core(helper).setOutputStack(ItemStack.EMPTY);
                    helper.assertTrue(CompatTests.pushAPattern(helper, provider, CompatTests.ae2Stacks(recipe)),
                            "and goes in after it, with a Keep on every pad: " + laid(helper, injectors));
                    assertLaid(helper, injectors, recipe);
                    helper.assertTrue(!CompatTests.busy(provider), "nothing is left to send: " + CompatTests.stateOf(provider));
                })
                .thenSucceed();
    }

    private static TileFusionCraftingCore core(GameTestHelper helper) {
        if (helper.getBlockEntity(CORE) instanceof TileFusionCraftingCore core) {
            return core;
        }
        throw new GameTestAssertException("the rig: no fusion core at " + CORE + ", there is " + helper.getBlockState(CORE));
    }

    private static ItemStack onInjector(GameTestHelper helper, BlockPos pos) {
        if (helper.getBlockEntity(pos) instanceof TileFusionCraftingInjector injector) {
            return injector.getInjectorStack();
        }
        throw new GameTestAssertException("the rig: no injector at " + pos + ", there is " + helper.getBlockState(pos));
    }

    /** Tops up every injector that asks for power, as a pad of a rich network does. */
    private static void power(GameTestHelper helper, List<BlockPos> injectors) {
        for (BlockPos pos : injectors) {
            IEnergyStorage power = helper.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK, helper.absolutePos(pos), Direction.UP);
            helper.assertTrue(power != null, "the rig: the injector at " + pos + " takes power");
            power.receiveEnergy(1_000_000, false);
        }
    }

    /** The chest on the core, and one item on each injector that got any: the recipe's others, all of them. */
    private static void assertLaid(GameTestHelper helper, List<BlockPos> injectors, List<ItemStack> recipe) {
        ItemStack onCore = core(helper).getCatalystStack();
        helper.assertTrue(onCore.is(recipe.getFirst().getItem()) && onCore.getCount() == 1,
                "the pattern's first item lies on the core: " + laid(helper, injectors));
        Map<String, Integer> wanted = new TreeMap<>();
        recipe.subList(1, recipe.size()).forEach(part -> wanted.merge(part.getItem().toString(), part.getCount(), Integer::sum));
        Map<String, Integer> found = new TreeMap<>();
        for (BlockPos pos : injectors) {
            ItemStack held = onInjector(helper, pos);
            helper.assertValueEqual(held.getCount(), 1, "items on the injector at " + pos);
            found.merge(held.getItem().toString(), 1, Integer::sum);
        }
        helper.assertValueEqual(found.toString(), wanted.toString(), "what lies on the injectors");
    }

    private static String laid(GameTestHelper helper, List<BlockPos> injectors) {
        return core(helper).getCatalystStack() + " on the core and " + core(helper).getOutputStack() + " in its output, on the injectors "
                + injectors.stream().map(pos -> onInjector(helper, pos).toString()).toList();
    }
}
