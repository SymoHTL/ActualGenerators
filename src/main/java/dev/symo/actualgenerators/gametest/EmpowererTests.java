package dev.symo.actualgenerators.gametest;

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
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.List;

import static dev.symo.actualgenerators.gametest.CompatTests.block;
import static dev.symo.actualgenerators.gametest.CompatTests.item;
import static dev.symo.actualgenerators.gametest.CompatTests.padOn;
import static dev.symo.actualgenerators.gametest.CompatTests.place;
import static dev.symo.actualgenerators.gametest.LogicPadTests.ITEMS;
import static dev.symo.actualgenerators.gametest.LogicPadTests.SOURCE;
import static dev.symo.actualgenerators.gametest.LogicPadTests.SOURCE_PAD;
import static dev.symo.actualgenerators.gametest.LogicPadTests.face;

/**
 * An AE2 pattern into Actually Additions' Empowerer and the four Display Stands round it: a second
 * mod's altar beside {@link DraconicEvolutionTests}, which no code of ours names and nobody had
 * tried before the rule was written (Symo, 2026-12-24: "it has to work for everything not just this
 * one thing i tested with"). Registered by {@link CompatTests}, so it runs with {@code -Pcompat} only.
 */
@PrefixGameTestTemplate(false)
public final class EmpowererTests {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String FIELD = "field";
    private static final BlockPos CORE = new BlockPos(7, 3, 9);

    private EmpowererTests() {
    }

    /**
     * The mod's own recipe for an empowered restonia crystal, Keep 1 on every pad, the Empowerer one
     * priority up. The crystal lies on the Empowerer and one of the four others on each stand; a
     * second pattern finds no room. With power in the stands the craft finishes, and with the made
     * crystal taken out the next goes in. When that is, AE2 says: set to lock crafting until the
     * result is returned, its provider keeps the next pattern though the altar stands empty.
     */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = FIELD, timeoutTicks = 1200)
    public static void anAe2PatternGoesOverAnEmpowererAndItsStands(GameTestHelper helper) {
        List<BlockPos> stands = Direction.Plane.HORIZONTAL.stream().map(side -> CORE.relative(side, 3)).toList();
        List<PadFace> pads = new ArrayList<>();
        List<ItemStack> recipe = List.of(new ItemStack(item("actuallyadditions:restonia_crystal")), new ItemStack(Items.RED_DYE),
                new ItemStack(Items.NETHER_BRICK), new ItemStack(Items.REDSTONE), new ItemStack(Items.BRICK));
        helper.startSequence()
                .thenExecute(() -> {
                    place(helper, SOURCE, "ae2:pattern_provider", Direction.SOUTH);
                    place(helper, SOURCE.north(), "ae2:creative_energy_cell", Direction.SOUTH);
                    helper.setBlock(CORE, block("actuallyadditions:empowerer"));
                    for (BlockPos stand : stands) {
                        helper.setBlock(stand, block("actuallyadditions:display_stand"));
                        pads.add(padOn(helper, stand, Direction.DOWN));
                    }
                    pads.add(padOn(helper, CORE, Direction.DOWN));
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
                        link.setKeep(1);
                    }
                })
                .thenIdle(80)
                .thenExecute(() -> {
                    helper.assertTrue(face(helper, SOURCE_PAD).inReach() && pads.stream().allMatch(PadFace::inReach),
                            "the rig: every pad is in the network's reach");
                    Object provider = CompatTests.providerAt(helper, SOURCE);
                    helper.assertTrue(CompatTests.pushAPattern(helper, provider, CompatTests.ae2Stacks(recipe)),
                            "the provider's pattern goes over the altar: " + CompatTests.stateOf(provider) + ", " + laid(helper, stands));
                    assertLaid(helper, stands, recipe);
                    helper.assertFalse(CompatTests.pushAPattern(helper, provider, CompatTests.ae2Stacks(recipe)),
                            "there is no room for a second while the first lies there: " + laid(helper, stands));
                    assertLaid(helper, stands, recipe);
                })
                .thenWaitUntil(() -> {
                    stands.forEach(stand -> power(helper, stand));
                    helper.assertTrue(on(helper, CORE).is(item("actuallyadditions:empowered_restonia_crystal")),
                            "the craft finishes: " + laid(helper, stands));
                })
                .thenExecute(() -> {
                    Object provider = CompatTests.providerAt(helper, SOURCE);
                    clear(helper, stands);
                    lockCrafting(provider, "LOCK_UNTIL_RESULT");
                    helper.assertTrue(CompatTests.pushAPattern(helper, provider, CompatTests.ae2Stacks(recipe)),
                            "the next goes in after it: " + laid(helper, stands));
                    assertLaid(helper, stands, recipe);
                    clear(helper, stands);
                    helper.assertFalse(CompatTests.pushAPattern(helper, provider, CompatTests.ae2Stacks(recipe)),
                            "AE2 keeps the next until the result is returned: " + laid(helper, stands));
                    lockCrafting(provider, "NONE");
                    helper.assertTrue(CompatTests.pushAPattern(helper, provider, CompatTests.ae2Stacks(recipe)),
                            "and lets it go with that switched off: " + laid(helper, stands));
                    assertLaid(helper, stands, recipe);
                    LOGGER.info("[compat] an ae2 pattern over an Empowerer and its four stands: laid, crafted, laid again");
                })
                .thenSucceed();
    }

    /** AE2's own "Lock Crafting" button on the provider. */
    private static void lockCrafting(Object provider, String mode) {
        CompatTests.call(CompatTests.AE2_CONFIG, CompatTests.call(CompatTests.AE2_PROVIDER_LOGIC, provider, "getConfigManager"), "putSetting",
                CompatTests.ae2Field(CompatTests.AE2_SETTINGS, "LOCK_CRAFTING_MODE"),
                CompatTests.ae2Enum("appeng.api.config.LockCraftingMode", mode));
    }

    /** Takes what lies on the altar off it, as a hand would: a pipe gets no ingredient out of an Empowerer, only what it made. */
    private static void clear(GameTestHelper helper, List<BlockPos> stands) {
        takeOff(helper, CORE);
        stands.forEach(stand -> takeOff(helper, stand));
        helper.assertTrue(on(helper, CORE).isEmpty() && stands.stream().allMatch(stand -> on(helper, stand).isEmpty()),
                "the rig: the altar is empty: " + laid(helper, stands));
    }

    private static void takeOff(GameTestHelper helper, BlockPos pos) {
        if (!(slots(helper, pos) instanceof IItemHandlerModifiable slots)) {
            throw new GameTestAssertException("the rig: what lies at " + pos + " can not be taken off");
        }
        slots.setStackInSlot(0, ItemStack.EMPTY);
    }

    private static IItemHandler slots(GameTestHelper helper, BlockPos pos) {
        IItemHandler slots = helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, helper.absolutePos(pos), Direction.DOWN);
        if (slots == null) {
            throw new GameTestAssertException("the rig: no slots at " + pos + ", there is " + helper.getBlockState(pos));
        }
        return slots;
    }

    private static ItemStack on(GameTestHelper helper, BlockPos pos) {
        return slots(helper, pos).getStackInSlot(0);
    }

    private static void power(GameTestHelper helper, BlockPos stand) {
        IEnergyStorage power = helper.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK, helper.absolutePos(stand), Direction.DOWN);
        helper.assertTrue(power != null, "the rig: the stand at " + stand + " takes power");
        power.receiveEnergy(10_000, false);
    }

    /** The crystal in the middle and one of each of the others on a stand of its own. */
    private static void assertLaid(GameTestHelper helper, List<BlockPos> stands, List<ItemStack> recipe) {
        helper.assertTrue(ItemStack.matches(on(helper, CORE), recipe.getFirst()), "the pattern's first item lies on the Empowerer: " + laid(helper, stands));
        for (ItemStack part : recipe.subList(1, recipe.size())) {
            helper.assertValueEqual(stands.stream().filter(stand -> ItemStack.matches(on(helper, stand), part)).count(), 1L,
                    "stands with " + part + ": " + laid(helper, stands));
        }
    }

    private static String laid(GameTestHelper helper, List<BlockPos> stands) {
        return on(helper, CORE) + " on the Empowerer, on the stands " + stands.stream().map(stand -> on(helper, stand).toString()).toList();
    }
}
