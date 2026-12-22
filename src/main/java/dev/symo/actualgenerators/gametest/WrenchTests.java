package dev.symo.actualgenerators.gametest;

import com.mojang.logging.LogUtils;
import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.machine.MachineBlock;
import dev.symo.actualgenerators.machine.multiblock.HatchBlockEntity;
import dev.symo.actualgenerators.menu.HatchMenu;
import dev.symo.actualgenerators.menu.MachineMenu;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestSequence;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

/**
 * Our Wrench among the pack's machines (Symo, 2026-12-22: "also i think our wrench isnt really
 * compatible with any other mod"): what every other mod's wrench does to a block, ours does. It was
 * in no tag and told nobody that it is a wrench, so it did what a stick does.
 */
@PrefixGameTestTemplate(false)
public final class WrenchTests {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final BlockPos AT = new BlockPos(3, 2, 3);
    /** Wrenches with no mode of their own, each of another mod: where they agree, that is what a wrench does. */
    private static final List<String> WRENCHES = List.of("ae2:certus_quartz_wrench", "create:wrench",
            "modern_industrialization:wrench", "enderio:yeta_wrench");
    /**
     * Blocks these wrenches turn, take down or keep shut where a stick opens a window. Replication's
     * identification chamber is not one of them though it reads the tag: taking it down throws in that
     * mod's own network and ends the server.
     */
    private static final List<String> BLOCKS = List.of(
            "ae2:drive", "ae2:chest", "ae2:interface", "ae2:inscriber", "ae2:molecular_assembler",
            "mekanism:energized_smelter", "mekanism:basic_fluid_tank", "mekanism:basic_energy_cube",
            "mekanism:metallurgic_infuser", "mekanism:basic_mechanical_pipe",
            "create:gearbox", "create:mechanical_press", "create:depot", "create:shaft", "create:chute",
            "enderio:alloy_smelter", "enderio:fluid_tank",
            "modern_industrialization:bronze_macerator", "modern_industrialization:bronze_tank",
            "modern_industrialization:bronze_barrel",
            "pneumaticcraft:air_compressor", "pneumaticcraft:small_tank", "pneumaticcraft:charging_station",
            "advanced_ae:quantum_crafter", "advanced_ae:reaction_chamber", "advanced_ae:small_adv_pattern_provider",
            "rftoolspower:coalgenerator", "xnet:controller", "powah:furnator_starter", "extendedae:ex_drive",
            "tfmg:steel_fluid_tank", "createaddition:alternator");
    private static final String HATCH = "actualgenerators:item_input_hatch";

    private WrenchTests() {
    }

    /**
     * Every block, crouched and plain: with a stick first, which is what a click does without a
     * wrench, then with the others' wrenches, then with ours. Where the others agree on something a
     * stick does not do, ours has to do it too; a block they do nothing to is a line that checks
     * nothing, and red.
     */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = "platform", timeoutTicks = 400)
    public static void ourWrenchDoesToOtherModsBlocksWhatTheirWrenchesDo(GameTestHelper helper) {
        ServerPlayer player = CompatTests.aPlayerWhoCanBeToldThings(helper);
        List<String> wrong = new ArrayList<>();
        GameTestSequence sequence = helper.startSequence().thenIdle(2);
        for (String id : BLOCKS) {
            sequence.thenExecuteAfter(1, () -> {
                if (!BuiltInRegistries.BLOCK.containsKey(ResourceLocation.parse(id))) {
                    wrong.add(id + ": no block of that name");
                    return;
                }
                boolean says = false;
                for (boolean crouching : new boolean[]{true, false}) {
                    String gesture = id + (crouching ? " crouched" : " plain");
                    String stick = after(helper, player, id, new ItemStack(Items.STICK), crouching);
                    Set<String> theirs = new TreeSet<>();
                    for (String wrench : WRENCHES) {
                        theirs.add(after(helper, player, id, new ItemStack(CompatTests.item(wrench)), crouching));
                    }
                    String ours = after(helper, player, id, ModItems.WRENCH.toStack(), crouching);
                    LOGGER.info("[wrench] {}: a stick {}, their wrenches {}, ours {}", gesture, stick, theirs, ours);
                    if (theirs.size() == 1 && !theirs.contains(stick)) {
                        says = true;
                        if (!theirs.contains(ours)) {
                            wrong.add(gesture + ": their wrenches " + theirs + ", ours [" + ours + "]");
                        }
                    }
                }
                if (!says) {
                    wrong.add(id + ": their wrenches do nothing a stick does not, so it checks nothing");
                }
                helper.setBlock(AT, Blocks.AIR);
            });
        }
        sequence.thenExecute(() -> {
            if (!wrong.isEmpty()) {
                throw new GameTestAssertException(wrong.size() + " clicks our Wrench does not do as every other wrench does: "
                        + String.join("; ", wrong));
            }
        }).thenSucceed();
    }

    /**
     * And the other way round: every item any mod in the run calls a wrench does to a hatch of ours
     * what ours does. Crouched, the hatch moves things itself or stops and no window opens; plain, the
     * toggle stays as it is (AE2's network tool opens a window of its own there, which is its job).
     */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = "platform", timeoutTicks = 200)
    public static void everyModsWrenchTogglesAHatchOfOursWithACrouchClick(GameTestHelper helper) {
        ServerPlayer player = CompatTests.aPlayerWhoCanBeToldThings(helper);
        List<String> wrong = new ArrayList<>();
        helper.startSequence().thenExecuteAfter(2, () -> {
            List<Item> wrenches = BuiltInRegistries.ITEM.getOrCreateTag(Tags.Items.TOOLS_WRENCH).stream().map(Holder::value).toList();
            helper.assertTrue(wrenches.size() > WRENCHES.size(), "the pack has more wrenches than " + wrenches);
            for (Item wrench : wrenches) {
                CompatTests.place(helper, player, AT, HATCH, Direction.SOUTH);
                HatchBlockEntity hatch = helper.getBlockEntity(AT);
                List<String> did = new ArrayList<>();
                for (boolean crouching : new boolean[]{false, true, true}) {
                    CompatTests.click(helper, player, new ItemStack(wrench), AT, Direction.EAST, crouching);
                    did.add((helper.getBlockState(AT).is(ModBlocks.ITEM_INPUT_HATCH.get()) ? hatch.auto() ? "on" : "off" : "gone")
                            + (crouching && player.containerMenu instanceof HatchMenu ? " with its window" : ""));
                    player.closeContainer();
                }
                player.getInventory().clearContent();
                helper.setBlock(AT, Blocks.AIR);
                LOGGER.info("[wrench] {} on a hatch of ours, a plain click and two crouched: {}", wrench, did);
                if (!did.equals(List.of("off", "on", "off"))) {
                    wrong.add(wrench + ": " + did);
                }
            }
            if (!wrong.isEmpty()) {
                throw new GameTestAssertException(wrong.size() + " of " + wrenches.size()
                        + " wrenches do not do to a hatch of ours what our Wrench does: " + String.join("; ", wrong));
            }
        }).thenSucceed();
    }

    /**
     * Every wrench of the run on a machine of ours: a click turns it one step round and opens no
     * window, a crouched click hands it over (Symo's pick, 2026-12-22: "Turn + pick up").
     */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = "platform", timeoutTicks = 200)
    public static void everyModsWrenchTurnsAMachineOfOursAndTakesItDown(GameTestHelper helper) {
        ServerPlayer player = CompatTests.aPlayerWhoCanBeToldThings(helper);
        List<String> wrong = new ArrayList<>();
        helper.startSequence().thenExecuteAfter(2, () -> {
            List<Item> wrenches = BuiltInRegistries.ITEM.getOrCreateTag(Tags.Items.TOOLS_WRENCH).stream().map(Holder::value).toList();
            helper.assertTrue(wrenches.size() > WRENCHES.size(), "the pack has more wrenches than " + wrenches);
            Item machine = ModBlocks.SURGE_BANK.get().asItem();
            for (Item wrench : wrenches) {
                player.getInventory().clearContent();
                helper.setBlock(AT, ModBlocks.SURGE_BANK.get().defaultBlockState().setValue(MachineBlock.FACING, Direction.SOUTH));
                CompatTests.click(helper, player, new ItemStack(wrench), AT, Direction.EAST, false);
                BlockState turned = helper.getBlockState(AT);
                List<String> did = new ArrayList<>();
                did.add(turned.is(ModBlocks.SURGE_BANK.get()) ? turned.getValue(MachineBlock.FACING).getName() : "gone");
                did.add(player.containerMenu instanceof MachineMenu ? "its window" : "no window");
                player.closeContainer();
                CompatTests.click(helper, player, new ItemStack(wrench), AT, Direction.EAST, true);
                did.add(helper.getBlockState(AT).isAir() ? "gone" : "still there");
                did.add(player.getInventory().countItem(machine) + " carried");
                player.closeContainer();
                helper.setBlock(AT, Blocks.AIR);
                LOGGER.info("[wrench] {} on a machine of ours, a plain click and a crouched one: {}", wrench, did);
                if (!did.equals(List.of("west", "no window", "gone", "1 carried"))) {
                    wrong.add(wrench + ": " + did);
                }
            }
            if (!wrong.isEmpty()) {
                throw new GameTestAssertException(wrong.size() + " of " + wrenches.size()
                        + " wrenches do not do to a machine of ours what our Wrench does: " + String.join("; ", wrong));
            }
        }).thenSucceed();
    }

    /** What a click leaves of a block just placed: gone, turned or as it was, and whether a window opened. */
    private static String after(GameTestHelper helper, ServerPlayer player, String id, ItemStack held, boolean crouching) {
        helper.setBlock(AT, Blocks.AIR);
        CompatTests.place(helper, player, AT, id, Direction.SOUTH);
        BlockState before = helper.getBlockState(AT);
        CompatTests.click(helper, player, held, AT, Direction.EAST, crouching);
        BlockState after = helper.getBlockState(AT);
        String told = !after.is(before.getBlock()) ? "gone" : after == before ? "as it was" : "turned";
        if (player.containerMenu != player.inventoryMenu) {
            told += " with a window open";
            player.closeContainer();
        }
        player.getInventory().clearContent();
        return told;
    }
}
